package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppFeeProperties;
import com.devteria.identity_service.dto.request.ManualLineRequest;
import com.devteria.identity_service.dto.request.PaymentRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.*;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.service.AuditSnapshots.InvoiceSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.PaymentSnapshot;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

/**
 * AD-10 / AD-12 for the Admin: invoices (make, check, adjust, issue, void), payments and receipts, debts and
 * reminders, revenue. Every money change is in the audit log (who, when, before and after).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class InvoiceService {
    static final Set<InvoiceStatus> PAYABLE = EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIAL, InvoiceStatus.OVERDUE);
    /** Issued and not voided: its balance can move to the next month's invoice. */
    private static final Set<InvoiceStatus> PAYABLE_OR_PAID = EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIAL,
            InvoiceStatus.OVERDUE, InvoiceStatus.PAID);

    InvoiceRepository invoiceRepository;
    InvoiceLineRepository invoiceLineRepository;
    PaymentRepository paymentRepository;
    UserRepository userRepository;
    InvoiceGenerator invoiceGenerator;
    InvoiceOverdueTask overdueTask;
    NotificationService notificationService;
    AuditService auditService;
    RowLocks rowLocks;
    CurrentUserProvider currentUserProvider;
    AppFeeProperties properties;
    SettingsService settingsService;
    Clock clock;

    // ----- Lists -----

    @Transactional(readOnly = true)
    public PageDTO<InvoiceDTO> search(String period, InvoiceStatus status, String classId, String q, Pageable pageable) {
        return PageDTO.of(invoiceRepository.findAll(filter(period, status, classId, q), pageable), InvoiceDTO::of);
    }

    @Transactional(readOnly = true)
    public InvoiceDetailDTO get(String id) {
        return detail(findInvoice(id), true);
    }

    // ----- Making and issuing -----

    @Transactional
    public InvoiceGenerationDTO generate(String period) {
        return invoiceGenerator.generate(YearMonth.parse(period));
    }

    /** DRAFT → ISSUED: the previous invoice's balance moves here, and the families are told. */
    @Transactional
    public InvoiceDTO issue(String id) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        Optional<Invoice> previous = invoiceRepository.findOpenBefore(invoice.getStudent().getId(), invoice.getPeriod())
                .stream().findFirst();
        if (previous.isPresent()) {
            Invoice old = previous.get();
            rowLocks.refresh(old); // its balance moves here: no payment on it may slip in between
            if (old.getCarriedToId() != null || !PAYABLE_OR_PAID.contains(old.getStatus())) {
                throw new AppException(ErrorCode.CONCURRENT_UPDATE);
            }
        }
        invoice.setPreviousDebt(previous.map(Invoice::remaining).orElse(0L));
        invoice.recalculate();
        invoice.setIssuedAt(clock.instant());
        invoice.setDueDate(LocalDate.now(clock).plusDays(settingsService.get(com.devteria.identity_service.enums.SettingKey.INVOICE_DUE_DAYS)));
        invoice.setStatus(invoice.remaining() <= 0 ? InvoiceStatus.PAID : InvoiceStatus.ISSUED);
        invoiceRepository.save(invoice);
        previous.ifPresent(old -> {
            InvoiceSnapshot oldBefore = InvoiceSnapshot.of(old);
            old.setCarriedToId(invoice.getId());
            invoiceRepository.save(old);
            auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, old.getId(), oldBefore,
                    InvoiceSnapshot.of(old));
        });
        auditService.record(AuditAction.ISSUE, AuditService.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        notificationService.notifyFamilies(invoice.getStudent().getId(), NotificationType.INVOICE_ISSUED,
                "Phiếu thu tháng %s: %s".formatted(InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                        invoice.getStudent().getFullName()),
                "Phiếu %s, số tiền phải đóng %s, hạn %s.".formatted(invoice.getCode(), money(invoice.getAmountDue()),
                        Schedules.formatDate(invoice.getDueDate())),
                null, invoice.getId());
        return InvoiceDTO.of(invoice);
    }

    /** Issues every DRAFT of the month. Returns how many. */
    @Transactional
    public int issueAll(String period) {
        int issued = 0;
        for (Invoice draft : invoiceRepository.findAll(filter(period, InvoiceStatus.DRAFT, null, null), Sort.by("id"))) {
            rowLocks.refresh(draft);
            if (draft.getStatus() == InvoiceStatus.DRAFT) { // else someone issued or voided it meanwhile
                issue(draft.getId());
                issued++;
            }
        }
        return issued;
    }

    /** BR-13: VOID instead of deleting; not once money was paid, nor after a newer invoice took over the balance. */
    @Transactional
    public InvoiceDTO voidInvoice(String id, String reason) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        if (paymentRepository.existsByInvoiceId(id)) {
            throw new AppException(ErrorCode.INVOICE_HAS_PAYMENTS);
        }
        requireNotCarried(invoice);
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        invoice.setStatus(InvoiceStatus.VOID);
        invoice.setVoidReason(reason.trim());
        invoiceRepository.save(invoice);
        // The balance it took over goes back to the older invoice.
        for (Invoice older : invoiceRepository.findAll((root, q, cb) -> cb.equal(root.get("carriedToId"), id))) {
            rowLocks.refresh(older);
            InvoiceSnapshot olderBefore = InvoiceSnapshot.of(older);
            older.setCarriedToId(null);
            invoiceRepository.save(older);
            auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, older.getId(), olderBefore,
                    InvoiceSnapshot.of(older));
        }
        auditService.record(AuditAction.VOID, AuditService.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return InvoiceDTO.of(invoice);
    }

    // ----- Adjustments (BR-13) -----

    /** A line with a reason: negative lowers the invoice (giảm, hoàn tiền), positive adds to it. */
    @Transactional
    public InvoiceDetailDTO addManualLine(String id, ManualLineRequest request) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        requireNotCarried(invoice);
        if (request.amount() == 0) {
            throw new AppException(ErrorCode.AMOUNT_INVALID);
        }
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        invoice.getLines().add(InvoiceLine.builder()
                .invoice(invoice)
                .kind(InvoiceLineKind.MANUAL)
                .period(invoice.getPeriod())
                .description(request.description().trim())
                .amount(request.amount())
                .reason(request.reason().trim())
                .createdBy(currentUserProvider.getCurrentUser().getId())
                .sortOrder(invoice.getLines().size())
                .build());
        invoice.recalculate();
        refreshStatus(invoice);
        invoiceRepository.save(invoice);
        auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return detail(invoice, true);
    }

    /** Only while the invoice is a DRAFT; afterwards add an opposite line instead. */
    @Transactional
    public InvoiceDetailDTO removeManualLine(String id, String lineId) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        boolean removed = invoice.getLines().removeIf(l -> l.getId().equals(lineId) && l.getKind() == InvoiceLineKind.MANUAL);
        if (!removed) {
            throw new AppException(ErrorCode.INVOICE_NOT_FOUND);
        }
        invoice.recalculate();
        invoiceRepository.save(invoice);
        auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return detail(invoice, true);
    }

    // ----- Payments -----

    /** Cash or transfer, in as many payments as needed; never more than what is left. */
    @Transactional
    public PaymentDTO pay(String id, PaymentRequest request) {
        Invoice invoice = lockInvoice(id);
        if (!PAYABLE.contains(invoice.getStatus())) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        requireNotCarried(invoice);
        if (request.amount() > invoice.remaining()) {
            throw new AppException(ErrorCode.PAYMENT_TOO_LARGE);
        }
        Instant paidAt = request.paidAt() == null ? clock.instant() : request.paidAt();
        if (paidAt.isAfter(clock.instant())) {
            throw new AppException(ErrorCode.TIME_IN_PAST, "The payment time can't be in the future");
        }
        User me = currentUserProvider.getCurrentUser();
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        rowLocks.system(SystemLock.Name.RECEIPT_CODE);
        Payment payment = paymentRepository.save(Payment.builder()
                .code(nextReceiptCode())
                .invoice(invoice)
                .amount(request.amount())
                .method(request.method())
                .paidAt(paidAt)
                .receivedBy(me.getId())
                .note(Texts.trimToNull(request.note()))
                .build());
        invoice.setPaidAmount(invoice.getPaidAmount() + request.amount());
        refreshStatus(invoice);
        invoiceRepository.save(invoice);
        auditService.record(AuditAction.CREATE, AuditService.PAYMENTS_TABLE, payment.getId(), null,
                PaymentSnapshot.of(payment));
        auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return PaymentDTO.of(payment, nameOf(me));
    }

    @Transactional(readOnly = true)
    public PaymentDTO receipt(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
        return PaymentDTO.of(payment, userRepository.findById(payment.getReceivedBy()).map(InvoiceService::nameOf).orElse(null));
    }

    // ----- Debts and reminders -----

    /** Students who still owe, by their newest invoice; filter by its month and by class. */
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE')")
    @Transactional(readOnly = true)
    public DebtReportDTO debts(String period, String classId) {
        List<InvoiceDTO> items = invoiceRepository.findAll(debtFilter(period, classId),
                        Sort.by("period").descending().and(Sort.by("code"))).stream()
                .map(InvoiceDTO::of).toList();
        return new DebtReportDTO(items, items.stream().mapToLong(InvoiceDTO::remaining).sum(), items.size());
    }

    /** Sends a reminder to the families of these invoices (or of everyone who owes). Returns how many invoices. */
    @Transactional
    public int remind(List<String> invoiceIds) {
        List<Invoice> invoices = invoiceIds == null || invoiceIds.isEmpty()
                ? invoiceRepository.findAll(debtFilter(null, null))
                : invoiceRepository.findByIdIn(invoiceIds).stream()
                .filter(i -> PAYABLE.contains(i.getStatus()) && i.getCarriedToId() == null && i.remaining() > 0)
                .toList();
        int reminded = 0;
        for (Invoice invoice : invoices.stream().sorted(Comparator.comparing(Invoice::getId)).toList()) {
            rowLocks.refresh(invoice);
            if (PAYABLE.contains(invoice.getStatus()) && invoice.getCarriedToId() == null && invoice.remaining() > 0) {
                overdueTask.remind(invoice);
                reminded++;
            }
        }
        return reminded;
    }

    // ----- Reports (AD-12) -----

    /** For report-service. */
    @PreAuthorize("hasRole('SERVICE')")
    @Transactional(readOnly = true)
    public RevenueReportDTO revenue(YearMonth month) {
        List<RevenueReportDTO.ClassRow> classes = invoiceLineRepository.sumBilledByClass(month.toString()).stream()
                .map(r -> new RevenueReportDTO.ClassRow((String) r[0], (String) r[1], ((Number) r[2]).longValue()))
                .sorted(Comparator.comparing(RevenueReportDTO.ClassRow::className))
                .toList();
        ZoneId zone = clock.getZone();
        long collected = paymentRepository.sumPaidBetween(month.atDay(1).atStartOfDay(zone).toInstant(),
                month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant());
        long outstanding = invoiceRepository.findAll(debtFilter(null, null)).stream().mapToLong(Invoice::remaining).sum();
        return new RevenueReportDTO(month.toString(), classes.stream().mapToLong(RevenueReportDTO.ClassRow::billed).sum(),
                collected, outstanding, classes);
    }

    // ----- helpers -----

    /** The same detail for a family (FamilyFeeService checks access first): no staff names on payments. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public InvoiceDetailDTO detailForFamily(Invoice invoice) {
        return detail(invoice, false);
    }

    InvoiceDetailDTO detail(Invoice invoice, boolean forAdmin) {
        Map<String, String> names = new HashMap<>();
        List<PaymentDTO> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAsc(invoice.getId()).stream()
                .map(p -> PaymentDTO.of(p, forAdmin ? names.computeIfAbsent(p.getReceivedBy(),
                        uid -> userRepository.findById(uid).map(InvoiceService::nameOf).orElse(null)) : null))
                .toList();
        TransferInfoDTO transfer = PAYABLE.contains(invoice.getStatus()) && invoice.getCarriedToId() == null
                && invoice.remaining() > 0 ? transferInfo(invoice) : null;
        return new InvoiceDetailDTO(InvoiceDTO.of(invoice), invoice.getLines().stream().map(InvoiceLineDTO::of).toList(),
                payments, transfer);
    }

    TransferInfoDTO transferInfo(Invoice invoice) {
        String note = properties.transferNote()
                .replace("{code}", invoice.getCode())
                .replace("{student}", invoice.getStudent().getCode());
        return new TransferInfoDTO(properties.bankName(), properties.bankAccount(), properties.bankHolder(), note);
    }

    /** After a payment or an adjustment: PAID when nothing is left, PARTIAL after some money, OVERDUE stays. */
    private static void refreshStatus(Invoice invoice) {
        if (invoice.getStatus() == InvoiceStatus.DRAFT || invoice.getStatus() == InvoiceStatus.VOID) {
            return;
        }
        if (invoice.remaining() <= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else if (invoice.getStatus() != InvoiceStatus.OVERDUE) {
            invoice.setStatus(invoice.getPaidAmount() > 0 ? InvoiceStatus.PARTIAL : InvoiceStatus.ISSUED);
        }
    }

    private static void requireNotCarried(Invoice invoice) {
        if (invoice.getCarriedToId() != null) {
            throw new AppException(ErrorCode.INVOICE_LOCKED);
        }
    }

    private Specification<Invoice> filter(String period, InvoiceStatus status, String classId, String q) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (Texts.trimToNull(period) != null) p.add(cb.equal(root.get("period"), period));
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (Texts.trimToNull(classId) != null) p.add(inClass(root, query, cb, classId));
            if (Texts.trimToNull(q) != null) {
                String like = "%" + q.trim().toLowerCase() + "%";
                Join<Invoice, Student> s = root.join("student");
                p.add(cb.or(cb.like(cb.lower(s.get("fullName")), like), cb.like(cb.lower(s.get("code")), like),
                        cb.like(cb.lower(root.get("code")), like)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    private Specification<Invoice> debtFilter(String period, String classId) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(root.get("status").in(PAYABLE));
            p.add(cb.isNull(root.get("carriedToId")));
            p.add(cb.greaterThan(root.get("amountDue"), root.get("paidAmount")));
            if (Texts.trimToNull(period) != null) p.add(cb.equal(root.get("period"), period));
            if (Texts.trimToNull(classId) != null) p.add(inClass(root, query, cb, classId));
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    private static Predicate inClass(jakarta.persistence.criteria.Root<Invoice> root,
                                     jakarta.persistence.criteria.CriteriaQuery<?> query,
                                     jakarta.persistence.criteria.CriteriaBuilder cb, String classId) {
        Subquery<String> sub = query.subquery(String.class);
        var line = sub.from(InvoiceLine.class);
        sub.select(line.get("invoice").get("id"))
                .where(cb.equal(line.get("enrollment").get("clazz").get("id"), classId));
        return root.get("id").in(sub);
    }

    /** For changes: payments, adjustments, voiding and the daily job on one invoice take turns. */
    private Invoice lockInvoice(String id) {
        return rowLocks.lock(Invoice.class, id).orElseThrow(() -> new AppException(ErrorCode.INVOICE_NOT_FOUND));
    }

    private Invoice findInvoice(String id) {
        return invoiceRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.INVOICE_NOT_FOUND));
    }

    private String nextReceiptCode() {
        String max = paymentRepository.findMaxCode();
        int next = max == null ? 1 : Integer.parseInt(max.substring(2)) + 1;
        return "BL%05d".formatted(next);
    }

    static String nameOf(User user) {
        return user.getFullName() != null ? user.getFullName() : user.getUsername();
    }

    /** 1250000 → "1.250.000 đ". */
    static String money(long amount) {
        return String.format(Locale.GERMANY, "%,d đ", amount);
    }
}

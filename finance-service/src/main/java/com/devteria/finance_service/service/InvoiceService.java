package com.devteria.finance_service.service;

import com.devteria.finance_service.configuration.AppFeeProperties;
import com.devteria.finance_service.dto.request.ManualLineRequest;
import com.devteria.finance_service.dto.request.PaymentRequest;
import com.devteria.finance_service.dto.response.*;
import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.entity.InvoiceLine;
import com.devteria.finance_service.entity.Payment;
import com.devteria.finance_service.entity.SystemLock;
import com.devteria.finance_service.enums.InvoiceLineKind;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData.Directory;
import com.devteria.finance_service.identity.IdentityData.Student;
import com.devteria.finance_service.outbox.Outbox;
import com.devteria.finance_service.repository.InvoiceLineRepository;
import com.devteria.finance_service.repository.InvoiceRepository;
import com.devteria.finance_service.repository.PaymentRepository;
import com.devteria.finance_service.security.CurrentUser;
import com.devteria.finance_service.service.Snapshots.InvoiceSnapshot;
import com.devteria.finance_service.service.Snapshots.PaymentSnapshot;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * AD-10 / AD-12 for the Admin: invoices (make, check, adjust, issue, void), payments and receipts, debts and
 * reminders, revenue. Every money change is in the audit log (who, when, before and after).
 * <p>
 * What a method needs from the identity service it reads before its transaction, so no lock waits for the network.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InvoiceService {
    static final Set<InvoiceStatus> PAYABLE = EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIAL, InvoiceStatus.OVERDUE);
    /** Issued and not voided: its balance can move to the next month's invoice. */
    private static final Set<InvoiceStatus> PAYABLE_OR_PAID = EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIAL,
            InvoiceStatus.OVERDUE, InvoiceStatus.PAID);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    InvoiceRepository invoiceRepository;
    InvoiceLineRepository invoiceLineRepository;
    PaymentRepository paymentRepository;
    InvoiceGenerator invoiceGenerator;
    InvoiceOverdueTask overdueTask;
    IdentityClient identity;
    Outbox outbox;
    RowLocks rowLocks;
    TransactionTemplate transaction;
    AppFeeProperties properties;
    Clock clock;

    // ----- Lists -----

    public PageDTO<InvoiceDTO> search(String period, InvoiceStatus status, String classId, String q, Pageable pageable) {
        Directory names = identity.directory();
        return PageDTO.of(invoiceRepository.findAll(filter(period, status, classId, q, names), pageable),
                i -> InvoiceDTO.of(i, names));
    }

    public InvoiceDetailDTO get(String id) {
        Directory names = identity.directory();
        return transaction.execute(tx -> detail(findInvoice(id), names, true));
    }

    // ----- Making and issuing -----

    public InvoiceGenerationDTO generate(String period) {
        return invoiceGenerator.generate(YearMonth.parse(period));
    }

    /** DRAFT → ISSUED: the previous invoice's balance moves here, and the families are told. */
    public InvoiceDTO issue(String id) {
        Directory names = identity.directory();
        int dueDays = identity.settings().dueDays();
        return transaction.execute(tx -> issue(id, names, dueDays));
    }

    private InvoiceDTO issue(String id, Directory names, int dueDays) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new AppException(ErrorCode.INVOICE_STATUS_INVALID);
        }
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        Optional<Invoice> previous = invoiceRepository.findOpenBefore(invoice.getStudentId(), invoice.getPeriod())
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
        invoice.setDueDate(LocalDate.now(clock).plusDays(dueDays));
        invoice.setStatus(invoice.remaining() <= 0 ? InvoiceStatus.PAID : InvoiceStatus.ISSUED);
        invoiceRepository.save(invoice);
        previous.ifPresent(old -> {
            InvoiceSnapshot oldBefore = InvoiceSnapshot.of(old);
            old.setCarriedToId(invoice.getId());
            invoiceRepository.save(old);
            outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, old.getId(), oldBefore,
                    InvoiceSnapshot.of(old));
        });
        outbox.audit(Outbox.Action.ISSUE, Outbox.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        outbox.notifyFamilies(invoice.getStudentId(), Outbox.Alert.INVOICE_ISSUED,
                "Phiếu thu tháng %s: %s".formatted(InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                        names.student(invoice.getStudentId()).fullName()),
                "Phiếu %s, số tiền phải đóng %s, hạn %s.".formatted(invoice.getCode(), money(invoice.getAmountDue()),
                        formatDate(invoice.getDueDate())),
                invoice.getId());
        return InvoiceDTO.of(invoice, names);
    }

    /** Issues every DRAFT of the month. Returns how many. */
    public int issueAll(String period) {
        Directory names = identity.directory();
        int dueDays = identity.settings().dueDays();
        return transaction.execute(tx -> {
            int issued = 0;
            for (Invoice draft : invoiceRepository.findAll(filter(period, InvoiceStatus.DRAFT, null, null, names),
                    Sort.by("id"))) {
                rowLocks.refresh(draft);
                if (draft.getStatus() == InvoiceStatus.DRAFT) { // else someone issued or voided it meanwhile
                    issue(draft.getId(), names, dueDays);
                    issued++;
                }
            }
            return issued;
        });
    }

    /** BR-13: VOID instead of deleting; not once money was paid, nor after a newer invoice took over the balance. */
    public InvoiceDTO voidInvoice(String id, String reason) {
        Directory names = identity.directory();
        return transaction.execute(tx -> voidInvoice(id, reason, names));
    }

    private InvoiceDTO voidInvoice(String id, String reason, Directory names) {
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
            outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, older.getId(), olderBefore,
                    InvoiceSnapshot.of(older));
        }
        outbox.audit(Outbox.Action.VOID, Outbox.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return InvoiceDTO.of(invoice, names);
    }

    // ----- Adjustments (BR-13) -----

    /** A line with a reason: negative lowers the invoice (giảm, hoàn tiền), positive adds to it. */
    public InvoiceDetailDTO addManualLine(String id, ManualLineRequest request) {
        Directory names = identity.directory();
        return transaction.execute(tx -> addManualLine(id, request, names));
    }

    private InvoiceDetailDTO addManualLine(String id, ManualLineRequest request, Directory names) {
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
                .createdBy(CurrentUser.require().id())
                .sortOrder(invoice.getLines().size())
                .build());
        invoice.recalculate();
        refreshStatus(invoice);
        invoiceRepository.save(invoice);
        outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return detail(invoice, names, true);
    }

    /** Only while the invoice is a DRAFT; afterwards add an opposite line instead. */
    public InvoiceDetailDTO removeManualLine(String id, String lineId) {
        Directory names = identity.directory();
        return transaction.execute(tx -> removeManualLine(id, lineId, names));
    }

    private InvoiceDetailDTO removeManualLine(String id, String lineId, Directory names) {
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
        outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return detail(invoice, names, true);
    }

    // ----- Payments -----

    /** Cash or transfer, in as many payments as needed; never more than what is left. */
    public PaymentDTO pay(String id, PaymentRequest request) {
        Directory names = identity.directory();
        return transaction.execute(tx -> pay(id, request, names));
    }

    private PaymentDTO pay(String id, PaymentRequest request, Directory names) {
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
        CurrentUser me = CurrentUser.require();
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        rowLocks.system(SystemLock.Name.RECEIPT_CODE);
        Payment payment = paymentRepository.save(Payment.builder()
                .code(nextReceiptCode())
                .invoice(invoice)
                .amount(request.amount())
                .method(request.method())
                .paidAt(paidAt)
                .receivedBy(me.id())
                .note(Texts.trimToNull(request.note()))
                .build());
        invoice.setPaidAmount(invoice.getPaidAmount() + request.amount());
        refreshStatus(invoice);
        invoiceRepository.save(invoice);
        outbox.audit(Outbox.Action.CREATE, Outbox.PAYMENTS_TABLE, payment.getId(), null,
                PaymentSnapshot.of(payment));
        outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, id, before, InvoiceSnapshot.of(invoice));
        return PaymentDTO.of(payment, me.displayName(), names);
    }

    public PaymentDTO receipt(String paymentId) {
        Directory names = identity.directory();
        return transaction.execute(tx -> {
            Payment payment = paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));
            return PaymentDTO.of(payment, names.adminName(payment.getReceivedBy()), names);
        });
    }

    // ----- Debts and reminders -----

    /** Students who still owe, by their newest invoice; filter by its month and by class. */
    public DebtReportDTO debts(String period, String classId) {
        Directory names = identity.directory();
        List<InvoiceDTO> items = invoiceRepository.findAll(debtFilter(period, classId),
                        Sort.by("period").descending().and(Sort.by("code"))).stream()
                .map(i -> InvoiceDTO.of(i, names)).toList();
        return new DebtReportDTO(items, items.stream().mapToLong(InvoiceDTO::remaining).sum(), items.size());
    }

    /** AD-11, for the identity service: students who still owe on their newest invoice. */
    public List<String> studentIdsOwing() {
        return invoiceRepository.findStudentIdsOwing();
    }

    /** Sends a reminder to the families of these invoices (or of everyone who owes). Returns how many invoices. */
    public int remind(List<String> invoiceIds) {
        Directory names = identity.directory();
        return transaction.execute(tx -> {
            List<Invoice> invoices = invoiceIds == null || invoiceIds.isEmpty()
                    ? invoiceRepository.findAll(debtFilter(null, null))
                    : invoiceRepository.findByIdIn(invoiceIds);
            int reminded = 0;
            for (Invoice invoice : invoices.stream().sorted(Comparator.comparing(Invoice::getId)).toList()) {
                rowLocks.refresh(invoice);
                if (PAYABLE.contains(invoice.getStatus()) && invoice.getCarriedToId() == null && invoice.remaining() > 0) {
                    overdueTask.remind(invoice, names);
                    reminded++;
                }
            }
            return reminded;
        });
    }

    // ----- Reports (AD-12) -----

    /** For report-service. */
    public RevenueReportDTO revenue(YearMonth month) {
        Directory names = identity.directory();
        List<RevenueReportDTO.ClassRow> classes = invoiceLineRepository.sumBilledByClass(month.toString()).stream()
                .map(r -> new RevenueReportDTO.ClassRow((String) r[0], names.className((String) r[0]),
                        ((Number) r[1]).longValue()))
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

    /** In a transaction. forAdmin: with the names of the staff who took each payment; families don't see them. */
    InvoiceDetailDTO detail(Invoice invoice, Directory names, boolean forAdmin) {
        List<PaymentDTO> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAsc(invoice.getId()).stream()
                .map(p -> PaymentDTO.of(p, forAdmin ? names.adminName(p.getReceivedBy()) : null, names))
                .toList();
        TransferInfoDTO transfer = PAYABLE.contains(invoice.getStatus()) && invoice.getCarriedToId() == null
                && invoice.remaining() > 0 ? transferInfo(invoice, names) : null;
        return new InvoiceDetailDTO(InvoiceDTO.of(invoice, names),
                invoice.getLines().stream().map(l -> InvoiceLineDTO.of(l, names)).toList(),
                payments, transfer);
    }

    TransferInfoDTO transferInfo(Invoice invoice, Directory names) {
        String note = properties.transferNote()
                .replace("{code}", invoice.getCode())
                .replace("{student}", names.student(invoice.getStudentId()).code());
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

    private Specification<Invoice> filter(String period, InvoiceStatus status, String classId, String q,
                                          Directory names) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (Texts.trimToNull(period) != null) p.add(cb.equal(root.get("period"), period));
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (Texts.trimToNull(classId) != null) p.add(inClass(root, query, cb, classId));
            if (Texts.trimToNull(q) != null) {
                // Names are in the identity service: find the students there, then their invoices here.
                String text = plain(q.trim());
                List<String> students = names.students().stream()
                        .filter(st -> plain(st.fullName()).contains(text) || plain(st.code()).contains(text))
                        .map(Student::id).toList();
                Predicate byCode = cb.like(cb.lower(root.get("code")), "%" + q.trim().toLowerCase() + "%");
                p.add(students.isEmpty() ? byCode : cb.or(byCode, root.get("studentId").in(students)));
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
                .where(cb.equal(line.get("classId"), classId));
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

    /** Lower case, without accents: "Nguyễn Đức" → "nguyen duc", so a search needs no accents. */
    static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase()
                .replace('đ', 'd');
    }

    static String formatDate(LocalDate date) {
        return date.format(DATE);
    }

    /** 1250000 → "1.250.000 đ". */
    static String money(long amount) {
        return String.format(Locale.GERMANY, "%,d đ", amount);
    }
}

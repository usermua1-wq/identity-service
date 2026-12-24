package com.devteria.finance_service.service;

import com.devteria.finance_service.dto.response.InvoiceDTO;
import com.devteria.finance_service.dto.response.InvoiceDetailDTO;
import com.devteria.finance_service.dto.response.PaymentDTO;
import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData.Directory;
import com.devteria.finance_service.identity.IdentityData.Student;
import com.devteria.finance_service.repository.InvoiceRepository;
import com.devteria.finance_service.repository.PaymentRepository;
import com.devteria.finance_service.security.CurrentUser;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** PH-08: a family sees the issued invoices and the payments of its own children only. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FamilyFeeService {
    InvoiceRepository invoiceRepository;
    PaymentRepository paymentRepository;
    InvoiceService invoiceService;
    IdentityClient identity;
    TransactionTemplate transaction;

    public List<InvoiceDTO> getInvoices(String studentId) {
        checkOwnChild(studentId);
        Directory names = identity.directory();
        return invoiceRepository.findVisibleToFamily(studentId).stream().map(i -> InvoiceDTO.of(i, names)).toList();
    }

    /** An invoice of someone else's child, a draft or an unknown id all answer 403 alike. */
    public InvoiceDetailDTO getInvoice(String invoiceId) {
        Set<String> children = ownChildren();
        Directory names = identity.directory();
        return transaction.execute(tx -> {
            Invoice invoice = invoiceRepository.findById(invoiceId)
                    .filter(i -> children.contains(i.getStudentId()))
                    .filter(i -> i.getStatus() != InvoiceStatus.DRAFT && i.getStatus() != InvoiceStatus.VOID)
                    .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
            return invoiceService.detail(invoice, names, false);
        });
    }

    public List<PaymentDTO> getPayments(String studentId) {
        checkOwnChild(studentId);
        Directory names = identity.directory();
        return transaction.execute(tx -> paymentRepository.findByStudentId(studentId).stream()
                .map(p -> PaymentDTO.of(p, null, names)).toList());
    }

    private void checkOwnChild(String studentId) {
        if (!ownChildren().contains(studentId)) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
    }

    private Set<String> ownChildren() {
        return identity.childrenOf(CurrentUser.require()).stream().map(Student::id).collect(Collectors.toSet());
    }
}

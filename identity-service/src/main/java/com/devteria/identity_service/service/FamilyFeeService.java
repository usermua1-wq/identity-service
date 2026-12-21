package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.InvoiceDTO;
import com.devteria.identity_service.dto.response.InvoiceDetailDTO;
import com.devteria.identity_service.dto.response.PaymentDTO;
import com.devteria.identity_service.entity.Invoice;
import com.devteria.identity_service.enums.InvoiceStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.InvoiceRepository;
import com.devteria.identity_service.repository.PaymentRepository;
import com.devteria.identity_service.security.DataScopeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** PH-08: a family sees its children's issued invoices, payment history and transfer details. Never drafts. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('FAMILY')")
public class FamilyFeeService {
    InvoiceRepository invoiceRepository;
    PaymentRepository paymentRepository;
    InvoiceService invoiceService;
    DataScopeService dataScopeService;

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoices(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return invoiceRepository.findVisibleToFamily(studentId).stream().map(InvoiceDTO::of).toList();
    }

    /** An invoice of someone else's child, a draft or an unknown id all answer 403 alike. */
    @Transactional(readOnly = true)
    public InvoiceDetailDTO getInvoice(String invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .filter(i -> i.getStatus() != InvoiceStatus.DRAFT && i.getStatus() != InvoiceStatus.VOID)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        dataScopeService.checkStudentAccess(invoice.getStudent().getId());
        return invoiceService.detailForFamily(invoice);
    }

    @Transactional(readOnly = true)
    public List<PaymentDTO> getPayments(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return paymentRepository.findByStudentId(studentId).stream().map(p -> PaymentDTO.of(p, null)).toList();
    }
}

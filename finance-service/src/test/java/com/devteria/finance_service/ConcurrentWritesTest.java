package com.devteria.finance_service;

import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.entity.Payment;
import com.devteria.finance_service.enums.InvoiceStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Requests that arrive at the same moment (RowLocks, @Version): whatever the order, no money is lost and nobody is
 * billed twice. Runs on H2; {@link FinanceMySqlTest} runs the same tests on a real MySQL.
 */
@DisplayName("Concurrent writes")
class ConcurrentWritesTest extends FinanceTestBase {
    static final int OK = 1000;

    @Autowired TransactionTemplate transactionTemplate;

    @Test
    @DisplayName("8 payments of 200.000 đ at once on an invoice of 1.200.000 đ: 6 are taken, 2 refused, none lost")
    void payments() throws Exception {
        Invoice invoice = issuedInvoice(1_200_000, LocalDate.of(2027, 1, 10));

        List<Integer> codes = atOnce(8, i -> json(pay(invoice.getId(), 200_000)).at("/code").asInt());

        assertThat(codes).filteredOn(c -> c == OK).hasSize(6);
        assertThat(codes).filteredOn(c -> c != OK).hasSize(2).doesNotContain(9999);
        Invoice after = invoiceRepository.findById(invoice.getId()).orElseThrow();
        assertThat(after.getPaidAmount()).isEqualTo(1_200_000);
        assertThat(after.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paymentRepository.findAll()).extracting(Payment::getCode)
                .containsExactlyInAnyOrder("BL00001", "BL00002", "BL00003", "BL00004", "BL00005", "BL00006");
    }

    @Test
    @DisplayName("Payments while the overdue job runs: the job never overwrites the money paid")
    void paymentDuringOverdueJob() throws Exception {
        for (int round = 0; round < 10; round++) {
            Invoice invoice = issuedInvoice(1_000_000, LocalDate.of(2026, 12, 1));

            List<Integer> codes = atOnce(4, i -> {
                if (i == 0) {
                    overdueTask.run();
                    return OK;
                }
                return json(pay(invoice.getId(), 100_000)).at("/code").asInt();
            });

            assertThat(codes).containsOnly(OK);
            assertThat(invoiceRepository.findById(invoice.getId()).orElseThrow().getPaidAmount())
                    .as("round %d", round).isEqualTo(300_000);
        }
    }

    @Test
    @DisplayName("The month's invoices made 4 times at once: one invoice per student")
    void invoiceRuns() throws Exception {
        String clazz = IDENTITY.clazz("Toán 9A", 2);
        feePlan(clazz, "MONTHLY", 1_000_000, "2026-12-01");
        for (int i = 0; i < 5; i++) {
            IDENTITY.enroll(IDENTITY.student("Học sinh " + i), clazz);
        }

        List<Integer> codes = atOnce(4, i -> json(send(post("/admin/invoices/generate"), ADMIN,
                Map.of("period", "2027-01"))).at("/code").asInt());

        assertThat(codes).containsOnly(OK);
        assertThat(invoiceRepository.count()).isEqualTo(5);
    }

    @Test
    @DisplayName("Saving an outdated copy fails instead of overwriting (@Version)")
    void outdatedCopy() {
        Invoice invoice = issuedInvoice(1_000_000, LocalDate.of(2027, 1, 10));

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(tx -> {
            Invoice mine = invoiceRepository.findById(invoice.getId()).orElseThrow();
            CompletableFuture.runAsync(() -> transactionTemplate.executeWithoutResult(other ->
                    invoiceRepository.findById(invoice.getId()).orElseThrow().setPaidAmount(400_000))).join();
            mine.setVoidReason("bản cũ");
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(invoiceRepository.findById(invoice.getId()).orElseThrow().getPaidAmount()).isEqualTo(400_000);
    }

    interface Action {
        int run(int i) throws Exception;
    }

    /** Runs the action n times, all released at the same moment; returns each result code. */
    private static List<Integer> atOnce(int n, Action action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CyclicBarrier barrier = new CyclicBarrier(n);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    return action.run(index);
                }));
            }
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get(60, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }
}

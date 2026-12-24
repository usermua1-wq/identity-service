package com.devteria.finance_service;

import com.devteria.finance_service.entity.Invoice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Audit rows and alerts reach the identity service, whatever happens to it")
class OutboxTest extends FinanceTestBase {

    @Test
    @DisplayName("Identity is down: requests answer 5001 and change nothing")
    void downMeansNoChange() throws Exception {
        Invoice invoice = issuedInvoice(1_000_000, LocalDate.parse("2027-01-10"));
        IDENTITY.down = true;
        pay(invoice.getId(), 100_000).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value(5001));
        IDENTITY.down = false;
        assertThat(paymentRepository.count()).isZero();
        assertThat(outboxRepository.count()).isZero();
    }

    @Test
    @DisplayName("What couldn't be delivered waits, then arrives once")
    void waitsThenArrivesOnce() throws Exception {
        Invoice invoice = issuedInvoice(1_000_000, LocalDate.parse("2027-01-10"));
        pay(invoice.getId(), 100_000).andExpect(status().isOk());
        long waiting = outboxRepository.count();
        assertThat(waiting).isPositive();

        IDENTITY.down = true;
        outboxSender.deliver();
        assertThat(outboxRepository.count()).isEqualTo(waiting);

        IDENTITY.down = false;
        outboxSender.deliver();
        outboxSender.deliver();
        assertThat(outboxRepository.count()).isZero();
        assertThat(IDENTITY.events).hasSize((int) waiting);
    }

    @Test
    @DisplayName("A refused change leaves nothing to deliver")
    void rolledBack() throws Exception {
        Invoice invoice = issuedInvoice(1_000_000, LocalDate.parse("2027-01-10"));
        pay(invoice.getId(), 1_000_001).andExpect(jsonPath("$.code").value(1072));
        assertThat(outboxRepository.count()).isZero();
    }

    @Test
    @DisplayName("One event identity refuses stays behind without holding up the others")
    void oneBadEvent() throws Exception {
        Invoice first = issuedInvoice(1_000_000, LocalDate.parse("2027-01-10"));
        for (String note : new String[]{"một", "HỎNG", "ba"}) {
            send(post("/admin/invoices/" + first.getId() + "/payments"), ADMIN,
                    Map.of("amount", 100_000, "method", "CASH", "note", note)).andExpect(status().isOk());
        }
        long all = outboxRepository.count();
        IDENTITY.refuses = "HỎNG";
        outboxSender.deliver();
        assertThat(IDENTITY.events).hasSize((int) all - 1);
        assertThat(outboxRepository.findAll()).singleElement().satisfies(e -> {
            assertThat(e.getAttempts()).isEqualTo(1);
            assertThat(e.getLastError()).contains("400");
        });
        IDENTITY.refuses = null;
        outboxSender.deliver();
        assertThat(IDENTITY.events).hasSize((int) all);
        send(get("/admin/invoices/" + first.getId()), ADMIN, null)
                .andExpect(jsonPath("$.result.invoice.paidAmount").value(300_000));
    }
}

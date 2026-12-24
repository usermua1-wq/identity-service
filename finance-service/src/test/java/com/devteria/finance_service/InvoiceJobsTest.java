package com.devteria.finance_service;

import com.devteria.finance_service.service.InvoiceJobs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.scheduling.TaskScheduler;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("The daily invoice job")
class InvoiceJobsTest extends FinanceTestBase {
    @Autowired InvoiceJobs jobs;
    @MockBean TaskScheduler taskScheduler;

    @BeforeEach
    void setUp() throws Exception {
        String clazz = IDENTITY.clazz("Toán 9A", 2, 4, 6);
        feePlan(clazz, "MONTHLY", 1_200_000, "2026-12-01");
        IDENTITY.enroll(IDENTITY.student("Nguyễn An"), clazz);
    }

    @Test
    @DisplayName("makes drafts on the invoice day only")
    void onTheInvoiceDay() {
        clock.set("2027-01-02", "02:00");
        jobs.generateInvoices();
        assertThat(invoiceRepository.count()).isZero();
        clock.set("2027-02-01", "02:00");
        jobs.generateInvoices();
        assertThat(invoiceRepository.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getPeriod()).isEqualTo("2027-02"));
    }

    @Test
    @DisplayName("tries again later when the identity service is down, even past midnight")
    void retries() {
        clock.set("2027-02-01", "23:59");
        IDENTITY.down = true;
        jobs.generateInvoices();
        assertThat(invoiceRepository.count()).isZero();
        ArgumentCaptor<Runnable> again = ArgumentCaptor.forClass(Runnable.class);
        verify(taskScheduler).schedule(again.capture(), any(Instant.class));

        IDENTITY.down = false;
        clock.set("2027-02-02", "00:09");
        again.getValue().run();
        assertThat(invoiceRepository.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getPeriod()).isEqualTo("2027-02"));
    }

    @Test
    @DisplayName("gives up after 12 tries")
    void givesUp() {
        clock.set("2027-02-01", "02:00");
        IDENTITY.down = true;
        doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(taskScheduler).schedule(any(Runnable.class), any(Instant.class));
        jobs.generateInvoices();
        verify(taskScheduler, times(11)).schedule(any(Runnable.class), any(Instant.class));
    }
}

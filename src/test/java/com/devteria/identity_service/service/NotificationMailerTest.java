package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppMailProperties;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Phase 6 email: off by default, the same text as the in-web notification, and a failed email never throws. */
class NotificationMailerTest {
    final MailGateway gateway = mock(MailGateway.class);

    @Test
    void sendsOnlyWhenEnabled() {
        new NotificationMailer(gateway, new AppMailProperties(false, "no-reply@x", "[TT] "))
                .onCreated(new NotificationService.Created("a@b.vn", "Điểm thấp", "Toán 4,0/10"));
        verifyNoInteractions(gateway);

        new NotificationMailer(gateway, new AppMailProperties(true, "no-reply@x", "[TT] "))
                .onCreated(new NotificationService.Created("a@b.vn", "Điểm thấp", "Toán 4,0/10"));
        verify(gateway).send("a@b.vn", "[TT] Điểm thấp", "Toán 4,0/10");
    }

    @Test
    void failureIsSwallowed() {
        doThrow(new RuntimeException("SMTP down")).when(gateway).send(any(), any(), any());
        new NotificationMailer(gateway, new AppMailProperties(true, "no-reply@x", ""))
                .onCreated(new NotificationService.Created("a@b.vn", "Tiêu đề", null));
        verify(gateway).send("a@b.vn", "Tiêu đề", "Tiêu đề");
    }
}

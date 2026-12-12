package com.devteria.identity_service.service;

/** Sends one plain-text email. Replaced by a mock in tests. */
public interface MailGateway {
    void send(String to, String subject, String body);
}

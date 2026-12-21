package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppMailProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends through spring.mail.* SMTP; without spring.mail.host there is no JavaMailSender and nothing is sent. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmtpMailGateway implements MailGateway {
    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppMailProperties properties;

    @Override
    public void send(String to, String subject, String body) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("app.mail.enabled is on but spring.mail.host is not set; email to {} not sent", to);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        sender.send(message);
    }
}

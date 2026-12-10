package com.eventplatform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RegistrationEmailService {
    private static final Logger log = LoggerFactory.getLogger(RegistrationEmailService.class);

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;

    RegistrationEmailService(JavaMailSender mailSender,
                             @Value("${app.mail.enabled:false}") boolean enabled,
                             @Value("${app.mail.from:no-reply@gather.local}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void sendConfirmation(RegistrationCreatedEvent registration) {
        if (!enabled) return;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(registration.email());
        message.setSubject("Your registration for " + registration.eventName());
        message.setText("""
                Your registration is confirmed.

                Event: %s
                Date: %s
                Venue: %s
                Ticket: %s
                Registration ID: %s
                """.formatted(registration.eventName(), registration.eventDate(),
                registration.venue(), registration.ticketName(), registration.registrationId()));
        try {
            mailSender.send(message);
        } catch (MailException error) {
            log.error("Confirmation email could not be sent for registration {}.",
                    registration.registrationId(), error);
        }
    }
}

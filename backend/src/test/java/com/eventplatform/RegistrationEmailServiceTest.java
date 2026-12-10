package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RegistrationEmailServiceTest {
    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void sendsConfirmationThroughConfiguredSmtp() {
        RegistrationEmailService service = new RegistrationEmailService(mailSender, true, "events@example.com");
        RegistrationCreatedEvent registration = new RegistrationCreatedEvent(
                "guest@example.com", "Design Day", "General", "registration-1",
                LocalDate.of(2026, 12, 12), "City Hall");

        service.sendConfirmation(registration);

        org.mockito.ArgumentCaptor<SimpleMailMessage> message =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertTrue(message.getValue().getText().contains("registration-1"));
        assertTrue(message.getValue().getText().contains("Design Day"));
    }

    @Test
    void doesNotSendWhenMailIsDisabled() {
        RegistrationEmailService service = new RegistrationEmailService(mailSender, false, "events@example.com");

        service.sendConfirmation(new RegistrationCreatedEvent(
                "guest@example.com", "Design Day", "General", "registration-2",
                LocalDate.of(2026, 12, 12), "City Hall"));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}

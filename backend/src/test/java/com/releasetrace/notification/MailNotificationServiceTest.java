package com.releasetrace.notification;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class MailNotificationServiceTest {

    @Test
    void sendsMessageThroughConfiguredMailSender() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MailNotificationService service =
                new MailNotificationService(sender, "release-trace@example.test", "smtp.example.test");

        assertTrue(service.isConfigured());
        assertEquals(MailNotificationService.MailDeliveryResult.SENT,
                service.sendNotification("dev@example.test", "Release ready", "Pipeline 42 passed."));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertEquals("release-trace@example.test", message.getFrom());
        assertArrayEquals(new String[] {"dev@example.test"}, message.getTo());
        assertEquals("Release ready", message.getSubject());
        assertEquals("Pipeline 42 passed.", message.getText());
    }

    @Test
    void skipsSendWhenSmtpHostIsBlank() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MailNotificationService service = new MailNotificationService(sender, "release-trace@example.test", "   ");

        assertFalse(service.isConfigured());
        assertEquals(MailNotificationService.MailDeliveryResult.SKIPPED_NOT_CONFIGURED,
                service.sendNotification("dev@example.test", "Release ready", "Pipeline 42 passed."));
        verifyNoInteractions(sender);
    }

    @Test
    void rejectsBlankRecipient() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MailNotificationService service =
                new MailNotificationService(sender, "release-trace@example.test", "smtp.example.test");

        assertThrows(IllegalArgumentException.class,
                () -> service.sendNotification(" ", "Release ready", "Pipeline 42 passed."));
        verifyNoInteractions(sender);
    }
}

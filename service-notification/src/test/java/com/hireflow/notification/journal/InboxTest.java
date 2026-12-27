package com.hireflow.notification.journal;

import com.hireflow.contrat.candidatures.CandidatureCreeeEvent;
import com.hireflow.contrat.candidatures.CandidatureConfirmeeEvent;
import com.hireflow.contrat.commun.CandidaturePayload;
import com.hireflow.journal.inbox.ProcessedEventRepository;
import com.hireflow.notification.repository.NotificationRepository;
import com.hireflow.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class InboxTest {
    @Autowired NotificationService service;
    @Autowired ProcessedEventRepository inbox;
    @Autowired NotificationRepository notifications;
    @MockitoBean JavaMailSender smtp;

    @Test
    void echecPuisRejeuEtNouvelIdentifiant() {
        var payload = new CandidaturePayload(301L, 1L, "tp81@example.org", null, null,
                LocalDate.now(), List.of(), "DEPOSEE", 8L, "NOUVEAU", 301L, null);
        var source = new CandidatureCreeeEvent("tp81-email", payload);
        var event = new CandidatureConfirmeeEvent(source, payload);
        doThrow(new org.springframework.mail.MailSendException("SMTP indisponible"))
                .doNothing().when(smtp).send(any(SimpleMailMessage.class));
        assertThrows(org.springframework.mail.MailSendException.class, () -> service.confirmer(event));
        assertFalse(inbox.existsById(event.eventId()));
        assertEquals(0, notifications.count());
        service.confirmer(event);
        service.confirmer(event);
        assertEquals(1, inbox.count());
        service.confirmer(new CandidatureConfirmeeEvent(source, payload));
        assertEquals(2, inbox.count());
        assertEquals(2, notifications.count());
        verify(smtp, times(3)).send(any(SimpleMailMessage.class));
    }
}

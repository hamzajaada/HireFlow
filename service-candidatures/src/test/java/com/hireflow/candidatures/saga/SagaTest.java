package com.hireflow.candidatures.saga;

import com.hireflow.contrat.commun.CandidaturePayload;
import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.offres.*;
import com.hireflow.contrat.talents.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"spring.sql.init.mode=always", "spring.jpa.defer-datasource-initialization=true"})
class SagaTest {
    @MockitoBean SagaPublisher publisher;
    @Autowired com.hireflow.candidatures.application.service.ApplicationService service;
    @Autowired DepotSaga saga;

    @Test
    void replayAndEarlyReservation() {
        var req = new com.hireflow.candidatures.application.dto.ApplicationRequest(
                1L, "tp80@example.org", null, null, List.of());
        var app = service.deposer(req, "tp80");
        assertEquals(app.id(), service.deposer(req, "tp80").id());
        assertEquals("EN_ATTENTE_CANDIDAT", app.statut().name());
        var captor = org.mockito.ArgumentCaptor.forClass(CandidatureCreeeEvent.class);
        verify(publisher).publish(eq(CandidatureCreeeEvent.TOPIC), captor.capture());
        var created = captor.getValue();
        var validated = new CandidatValideEvent(created, created.payload().avecProfil(4L, "NOUVEAU"));
        var reserved = new PlaceReserveeEvent(validated, validated.payload().resultat(
                "EN_ATTENTE_PLACE", app.id(), null));
        saga.receive(reserved);
        saga.receive(validated);
        saga.receive(reserved);
        assertEquals("DEPOSEE", service.findById(app.id()).statut().name());
        verify(publisher).publish(eq(CandidatureConfirmeeEvent.TOPIC), any());
        assertEquals(created.eventId(), validated.causationId());
    }
}

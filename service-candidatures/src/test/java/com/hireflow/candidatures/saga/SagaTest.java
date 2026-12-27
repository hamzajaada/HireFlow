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
    @Autowired com.hireflow.candidatures.lecture.ProjectionDepot projection;
    @Autowired com.hireflow.candidatures.lecture.DetailController detail;
    @Autowired com.hireflow.candidatures.lecture.CandidatureVueRepository vues;
    @Autowired DepotSaga saga;

    @Test
    void replayAndEarlyReservation() {
        var req = new com.hireflow.candidatures.application.dto.ApplicationRequest(
                1L, "tp80@example.org", null, null, List.of(
                        new com.hireflow.candidatures.application.dto.DeclaredSkill("Java", 5)));
        var app = service.deposer(req, "tp80");
        assertEquals(app.id(), service.deposer(req, "tp80").id());
        assertEquals("EN_ATTENTE_CANDIDAT", app.statut().name());
        var captor = org.mockito.ArgumentCaptor.forClass(CandidatureCreeeEvent.class);
        verify(publisher).publish(eq(CandidatureCreeeEvent.TOPIC), captor.capture());
        var created = captor.getValue();
        assertEquals("EN_ATTENTE_CANDIDAT", detail.detail(app.id()).getStatutDepot());
        var validated = new CandidatValideEvent(created, created.payload().avecProfil(4L, "NOUVEAU")
                .enrichi("Ali", null));
        var reserved = new PlaceReserveeEvent(validated, validated.payload().resultat(
                "EN_ATTENTE_PLACE", app.id(), null));
        vues.deleteById(app.id());
        assertThrows(com.hireflow.candidatures.common.ResourceNotFoundException.class,
                () -> detail.detail(app.id()));
        projection.receive(reserved);
        projection.receive(reserved);
        assertEquals(1, detail.detail(app.id()).getCompetences().size());
        projection.receive(validated);
        assertEquals("DEPOSEE", detail.detail(app.id()).getStatutDepot());
        assertEquals("Ali", detail.detail(app.id()).getCandidatNom());
        saga.receive(reserved);
        saga.receive(validated);
        saga.receive(reserved);
        assertEquals("DEPOSEE", service.findById(app.id()).statut().name());
        verify(publisher).publish(eq(CandidatureConfirmeeEvent.TOPIC), any());
        assertEquals(created.eventId(), validated.causationId());
        var cancel = new CandidatureAnnuleeEvent(reserved,
                reserved.payload().resultat("ANNULEE", app.id(), "RETRAIT"));
        projection.receive(cancel);
        projection.receive(reserved);
        assertEquals("ANNULEE", detail.detail(app.id()).getStatutDepot());
        saga.receive(cancel);
        saga.receive(cancel);
        saga.receive(reserved);
        assertEquals("ANNULEE", service.findById(app.id()).statut().name());
        verify(publisher, never()).publish(eq(CandidatureAnnuleeEvent.TOPIC), any());
    }

    @Test
    void profilRefuseEtRejeu() {
        var req = new com.hireflow.candidatures.application.dto.ApplicationRequest(
                3L, "refus8@example.org", null, null, List.of());
        var app = service.deposer(req, "tp8-refus");
        var captor = org.mockito.ArgumentCaptor.forClass(CandidatureCreeeEvent.class);
        verify(publisher).publish(eq(CandidatureCreeeEvent.TOPIC), captor.capture());
        var source = captor.getValue();
        var refusal = new CandidatRefuseEvent(source,
                source.payload().resultat("EN_ATTENTE_CANDIDAT", null, "PROFIL_BLOQUE"));
        saga.receive(refusal);
        saga.receive(refusal);
        saga.receive(new CandidatValideEvent(source, source.payload()));
        assertEquals("ANNULEE", service.findById(app.id()).statut().name());
        assertEquals("PROFIL_BLOQUE", service.findById(app.id()).motif());
        verify(publisher).publish(eq(CandidatureAnnuleeEvent.TOPIC), any());
        verify(publisher, never()).publish(eq(CandidatureConfirmeeEvent.TOPIC), any());
        assertThrows(com.hireflow.candidatures.common.BusinessException.class,
                () -> service.deposer(req, "cle-differente"));
    }
}

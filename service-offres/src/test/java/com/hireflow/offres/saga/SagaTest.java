package com.hireflow.offres.saga;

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
    @Autowired PlacesSaga saga;
    @Autowired com.hireflow.journal.inbox.ProcessedEventRepository inbox;
    @Autowired ReservationRepository reservations;
    @Autowired com.hireflow.offres.repository.JobOfferRepository offers;

    private CandidatValideEvent validation(long id, long offer) {
        var p = new CandidaturePayload(id, offer, "tp8@email.com", null, null, LocalDate.now(),
                List.of(new CandidaturePayload.Competence("Java", 5),
                        new CandidaturePayload.Competence("Spring Boot", 5)),
                "EN_ATTENTE_CANDIDAT", 1L, "NOUVEAU", null, null);
        return new CandidatValideEvent(new CandidatureCreeeEvent("key-" + id, p), p);
    }

    @Test
    void replay() {
        var event = validation(50L, 1L);
        var initial = inbox.count();
        saga.receive(event);
        assertTrue(inbox.existsById(event.eventId()));
        assertEquals(initial + 1, inbox.count());
        saga.receive(event);
        assertEquals(initial + 1, inbox.count());
        saga.receive(new CandidatValideEvent(event, event.payload()));
        assertEquals(initial + 2, inbox.count());
        assertEquals(2, offers.findById(1L).orElseThrow().getPlacesDisponibles());
        assertTrue(reservations.existsById(50L));
        verify(publisher).publish(eq(PlaceReserveeEvent.TOPIC), any());
    }

    @Test
    void compensationEtRejeu() {
        var e = validation(52L, 2L);
        var cancellation = new CandidatureAnnuleeEvent(e, e.payload().resultat("ANNULEE", null, "TEST"));
        saga.receive(cancellation);
        saga.receive(e);
        assertEquals("ANNULEE", reservations.findById(52L).orElseThrow().getEtat());
        assertEquals(3, offers.findById(2L).orElseThrow().getPlacesDisponibles());
    }

    @Test
    void concurrenceDernierePlaceEtLiberationUnique() throws Exception {
        var offer = offers.save(com.hireflow.offres.entite.JobOffer.builder()
                .intitule("Concurrence").placesDisponibles(1).build());
        var first = validation(61L, offer.getId());
        var second = validation(62L, offer.getId());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> saga.receive(first));
            var two = pool.submit(() -> saga.receive(second));
            one.get(15, java.util.concurrent.TimeUnit.SECONDS);
            two.get(15, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(0, offers.findById(offer.getId()).orElseThrow().getPlacesDisponibles());
        verify(publisher).publish(eq(PlaceReserveeEvent.TOPIC), any());
        verify(publisher).publish(eq(PlaceRefuseeEvent.TOPIC), any());
        var winner = reservations.existsById(61L) ? first : second;
        var cancel = new CandidatureAnnuleeEvent(winner, winner.payload().resultat("ANNULEE", null, "TEST"));
        saga.receive(cancel);
        saga.receive(cancel);
        saga.receive(winner);
        assertEquals("LIBEREE", reservations.findById(winner.payload().applicationId()).orElseThrow().getEtat());
        assertEquals(1, offers.findById(offer.getId()).orElseThrow().getPlacesDisponibles());
    }

    @Test
    void troisMotifsDeRefusSansDebit() {
        saga.receive(validation(81L, 3L));
        saga.receive(validation(82L, 4L));
        saga.receive(validation(83L, 2L));
        var results = org.mockito.ArgumentCaptor.forClass(PlaceRefuseeEvent.class);
        verify(publisher, times(3)).publish(eq(PlaceRefuseeEvent.TOPIC), results.capture());
        assertEquals(List.of("OFFRE_FERMEE", "QUOTA_EPUISE", "COMPETENCES_INSUFFISANTES"),
                results.getAllValues().stream().map(e -> e.payload().motif()).toList());
        assertTrue(reservations.findAllById(List.of(81L, 82L, 83L)).isEmpty());
    }
}

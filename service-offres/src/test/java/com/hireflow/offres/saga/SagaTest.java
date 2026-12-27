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
        saga.receive(event);
        saga.receive(event);
        assertEquals(2, offers.findById(1L).orElseThrow().getPlacesDisponibles());
        assertEquals(1, reservations.count());
        verify(publisher).publish(eq(PlaceReserveeEvent.TOPIC), any());
    }
}

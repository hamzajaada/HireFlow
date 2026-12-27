package com.hireflow.candidatures.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.offres.*;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DepotSagaListener {
    private final DepotSaga saga;

    @KafkaListener(topics = CandidatValideEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatValideEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = CandidatRefuseEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatRefuseEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = PlaceReserveeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(PlaceReserveeEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = PlaceRefuseeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(PlaceRefuseeEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = CandidatureAnnuleeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatureAnnuleeEvent event) {
        saga.receive(event);
    }
}

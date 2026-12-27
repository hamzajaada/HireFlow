package com.hireflow.offres.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.offres.*;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PlacesSagaListener {
    private final PlacesSaga saga;

    @KafkaListener(topics = CandidatValideEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatValideEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = CandidatureAnnuleeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatureAnnuleeEvent event) {
        saga.receive(event);
    }
}

package com.hireflow.talents.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.offres.*;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProfilSagaListener {
    private final ProfilSaga saga;

    @KafkaListener(topics = CandidatureCreeeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatureCreeeEvent event) {
        saga.receive(event);
    }

    @KafkaListener(topics = CandidatureConfirmeeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatureConfirmeeEvent event) {
        saga.receive(event);
    }
}

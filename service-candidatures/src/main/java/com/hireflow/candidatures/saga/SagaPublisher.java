package com.hireflow.candidatures.saga;

import com.hireflow.contrat.commun.Evenement;
import com.hireflow.journal.outbox.OutboxWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SagaPublisher {
    private final OutboxWriter writer;

    public void publish(String topic, Evenement event) {
        writer.append(event.eventId(), topic, event.payload().applicationId().toString(), event);
    }
}

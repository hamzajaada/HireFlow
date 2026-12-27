package com.hireflow.candidatures.saga;

import com.hireflow.contrat.commun.Evenement;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@Slf4j
@RequiredArgsConstructor
public class SagaPublisher {
    private final KafkaTemplate<String, Evenement> kafka;

    private final com.hireflow.journal.outbox.OutboxWriter writer;

    public void publish(String topic, Evenement event) {
        writer.append(event.eventId(), topic, event.payload().applicationId().toString(), event);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    kafka.send(topic, event.payload().applicationId().toString(), event)
                            .whenComplete((result, error) -> {
                                if (error != null) {
                                    log.error("Echec {} eventId={}", topic, event.eventId(), error);
                                } else {
                                    var meta = result.getRecordMetadata();
                                    log.info("{} eventId={} partition={} offset={}", topic,
                                            event.eventId(), meta.partition(), meta.offset());
                                }
                            });
                } catch (RuntimeException ex) {
                    log.error("Echec Kafka apres commit {} eventId={}", topic, event.eventId(), ex);
                }
            }
        });
    }
}

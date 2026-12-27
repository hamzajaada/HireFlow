package com.hireflow.candidatures.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventPublisher {
    private final KafkaTemplate<String, String> kafka;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    @Value("${app.kafka.topic}")
    private String topic;

    public void afterCommit(HireFlowEvent event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send(event);
            }
        });
    }

    private void send(HireFlowEvent event) {
        try {
            kafka.send(topic, event.applicationId().toString(), mapper.writeValueAsString(event)).whenComplete((result, error) -> {
                if (error != null) {
                    log.error("Échec Kafka eventId={}", event.eventId(), error);
                    return;
                }
                var metadata = result.getRecordMetadata();
                log.info("Publié {} eventId={} partition={} offset={}", event.eventType(),
                        event.eventId(), metadata.partition(), metadata.offset());
            });
        } catch (RuntimeException | com.fasterxml.jackson.core.JsonProcessingException error) {
            log.error("Échec Kafka après commit eventId={}", event.eventId(), error);
        }
    }
}

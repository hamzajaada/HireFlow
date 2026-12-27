package com.hireflow.journal.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@RequiredArgsConstructor
public class OutboxWriter {
    private final ObjectMapper mapper;
    private final OutboxEventRepository events;
    private final OutboxSender sender;

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent append(UUID id, String topic, String key, Object event) {
        try {
            var row = new OutboxEvent(id, key, topic, mapper.writeValueAsString(event));
            events.saveAndFlush(row);
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sender.send(row);
                        }
                    });
            return row;
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Evenement non serialisable " + id, error);
        }
    }
}

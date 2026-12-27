package com.hireflow.journal.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RequiredArgsConstructor
@Slf4j
public class OutboxSender {
    private final KafkaTemplate<String, String> kafka;
    private final OutboxEventRepository events;
    private final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();

    public void send(OutboxEvent row) {
        UUID id = row.getEventId();
        if (!inFlight.add(id)) {
            return;
        }
        try {
            kafka.send(row.getTopic(), row.getClePartition(), row.getPayload()).whenComplete((result, error) -> {
                try {
                    if (error != null) {
                        log.error("En attente topic={} eventId={}", row.getTopic(), id, error);
                        return;
                    }
                    var meta = result.getRecordMetadata();
                    if (events.acquitter(id, Instant.now()) == 1) {
                        log.info("Acquitte topic={} partition={} offset={} eventId={}",
                                row.getTopic(), meta.partition(), meta.offset(), id);
                    }
                } catch (RuntimeException failure) {
                    log.error("Marquage impossible eventId={}", id, failure);
                } finally {
                    inFlight.remove(id);
                }
            });
        } catch (RuntimeException failure) {
            inFlight.remove(id);
            log.error("Echec apres commit topic={} eventId={}", row.getTopic(), id, failure);
        }
    }
}

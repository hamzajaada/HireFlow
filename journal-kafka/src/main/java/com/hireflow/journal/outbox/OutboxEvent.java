package com.hireflow.journal.outbox;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event", indexes = @Index(columnList = "statut,cree_le"))
@Getter
public class OutboxEvent {
    @Id
    @Column(name = "event_id")
    private UUID eventId;
    @Column(name = "cle_partition", nullable = false)
    private String clePartition;
    @Column(nullable = false)
    private String topic;
    @Lob
    @Column(nullable = false)
    private String payload;
    @Column(nullable = false)
    private int statut;
    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;
    @Column(name = "envoye_le")
    private Instant envoyeLe;

    protected OutboxEvent() {}

    public OutboxEvent(UUID eventId, String key, String topic, String payload) {
        this.eventId = eventId;
        this.clePartition = key;
        this.topic = topic;
        this.payload = payload;
        this.creeLe = Instant.now();
    }
}

package com.hireflow.contrat.offres;

import com.hireflow.contrat.commun.CandidaturePayload;
import com.hireflow.contrat.commun.Evenement;
import java.time.Instant;
import java.util.UUID;

public record PlaceReserveeEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, CandidaturePayload payload) implements Evenement {
    public static final String TOPIC = "candidature.place.reservee";

    public PlaceReserveeEvent(Evenement source, CandidaturePayload payload) {
        this(UUID.randomUUID(), 1, Instant.now().toString(), source.correlationId(), source.eventId(), payload);
    }
}

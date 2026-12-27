package com.hireflow.contrat.talents;

import com.hireflow.contrat.commun.CandidaturePayload;
import com.hireflow.contrat.commun.Evenement;
import java.time.Instant;
import java.util.UUID;

public record CandidatValideEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, CandidaturePayload payload) implements Evenement {
    public static final String TOPIC = "candidature.candidat.valide";

    public CandidatValideEvent(Evenement source, CandidaturePayload payload) {
        this(UUID.randomUUID(), 1, Instant.now().toString(), source.correlationId(), source.eventId(), payload);
    }
}

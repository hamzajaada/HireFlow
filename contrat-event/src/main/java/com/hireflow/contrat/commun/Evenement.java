package com.hireflow.contrat.commun;

import java.util.UUID;

public interface Evenement {
    UUID eventId();
    int eventVersion();
    String occurredAt();
    String correlationId();
    UUID causationId();
    CandidaturePayload payload();
}

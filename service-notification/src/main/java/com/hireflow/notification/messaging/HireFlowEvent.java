package com.hireflow.notification.messaging;

import java.time.LocalDate;
import java.util.UUID;

public record HireFlowEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        String eventType, Long applicationId, Long offerId, String candidatEmail,
        String cvUrl, LocalDate date, Integer note, String avis) {
}

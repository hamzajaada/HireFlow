package com.hireflow.talents.dto;

import java.time.LocalDate;

/** Recu depuis service-candidatures : publie au depot d'une candidature (eventType application.submitted), consomme par service-talents. */
public record ApplicationSubmittedEvent(
        Long applicationId,
        Long offerId,
        String candidatEmail,
        String cvUrl,
        LocalDate date) {
}

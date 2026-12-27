package com.hireflow.contrat.commun;

import java.time.LocalDate;
import java.util.List;

public record CandidaturePayload(Long applicationId, Long offerId, String candidatEmail, String cvUrl,
        String lettreMotivation, LocalDate date, List<Competence> competences, String statut,
        Long candidatId, String profil, Long reservationId, String motif, String candidatNom, String offreIntitule) {
    public CandidaturePayload(Long applicationId, Long offerId, String candidatEmail, String cvUrl,
            String lettreMotivation, LocalDate date, List<Competence> competences, String statut,
            Long candidatId, String profil, Long reservationId, String motif) {
        this(applicationId, offerId, candidatEmail, cvUrl, lettreMotivation, date, competences,
                statut, candidatId, profil, reservationId, motif, null, null);
    }

    public CandidaturePayload enrichi(String nom, String intitule) {
        return new CandidaturePayload(applicationId, offerId, candidatEmail, cvUrl, lettreMotivation,
                date, competences, statut, candidatId, profil, reservationId, motif, nom, intitule);
    }

    public record Competence(String nom, Integer niveau) {}

    public CandidaturePayload {
        competences = List.copyOf(competences);
    }

    public CandidaturePayload avecProfil(Long id, String profil) {
        return new CandidaturePayload(applicationId, offerId, candidatEmail, cvUrl, lettreMotivation,
                date, competences, statut, id, profil, reservationId, motif, candidatNom, offreIntitule);
    }

    public CandidaturePayload resultat(String statut, Long reservationId, String motif) {
        return new CandidaturePayload(applicationId, offerId, candidatEmail, cvUrl, lettreMotivation,
                date, competences, statut, candidatId, profil, reservationId, motif, candidatNom, offreIntitule);
    }
}

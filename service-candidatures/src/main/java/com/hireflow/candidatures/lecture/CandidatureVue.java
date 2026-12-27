package com.hireflow.candidatures.lecture;

import com.hireflow.contrat.commun.CandidaturePayload;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "candidature_vue")
@Getter
@NoArgsConstructor
public class CandidatureVue {
    public void appliquer(CandidaturePayload p, String cible) {
        if (statutDepot != null && rang(cible) < rang(statutDepot)) {
            return;
        }
        applicationId = p.applicationId();
        offerId = p.offerId();
        candidatEmail = p.candidatEmail();
        date = p.date();
        candidatId = p.candidatId();
        if (p.candidatNom() != null) candidatNom = p.candidatNom();
        if (p.offreIntitule() != null) offreIntitule = p.offreIntitule();
        profil = p.profil();
        reservationId = p.reservationId();
        motif = p.motif();
        statutDepot = cible;
        // Le snapshot des competences est immuable pendant le depot.
        // Eviter de recreer les lignes lors d'un doublon Kafka.
        if (!competences.isEmpty()) {
            return;
        }
        for (var c : p.competences()) {
            competences.add(new CompetenceVue(c.nom(), c.niveau()));
        }
    }

    private static int rang(String statut) {
        return switch (statut) {
            case "EN_ATTENTE_CANDIDAT" -> 0;
            case "EN_ATTENTE_PLACE" -> 1;
            case "DEPOSEE" -> 2;
            case "ANNULEE" -> 3;
            default -> throw new IllegalArgumentException(statut);
        };
    }

    @Version
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Long version;

    @Id
    private Long applicationId;
    private Long offerId;
    private String candidatEmail;
    private java.time.LocalDate date;
    private Long candidatId;
    private String profil;
    private String candidatNom;
    private String offreIntitule;
    private Long reservationId;
    private String motif;
    private String statutDepot;

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "application_id", nullable = false)
    @OrderColumn(name = "position_skill")
    private java.util.List<CompetenceVue> competences = new java.util.ArrayList<>();

}

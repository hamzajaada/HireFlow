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
        applicationId = p.applicationId();
        offerId = p.offerId();
        candidatEmail = p.candidatEmail();
        date = p.date();
        candidatId = p.candidatId();
        candidatNom = p.candidatNom();
        offreIntitule = p.offreIntitule();
        profil = p.profil();
        reservationId = p.reservationId();
        motif = p.motif();
        statutDepot = cible;
        competences.clear();
        for (var c : p.competences()) {
            competences.add(new CompetenceVue(c.nom(), c.niveau()));
        }
    }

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

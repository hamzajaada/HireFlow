package com.hireflow.candidatures.lecture;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "candidature_vue")
@Getter
@NoArgsConstructor
public class CandidatureVue {
    @Id
    private Long applicationId;
    private Long offerId;
    private String candidatEmail;
    private java.time.LocalDate date;
    private Long candidatId;
    private String profil;
    private Long reservationId;
    private String motif;
    private String statutDepot;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "application_id", nullable = false)
    @OrderColumn(name = "position_skill")
    private java.util.List<CompetenceVue> competences = new java.util.ArrayList<>();

}

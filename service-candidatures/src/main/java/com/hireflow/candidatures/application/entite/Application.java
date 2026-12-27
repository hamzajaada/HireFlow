package com.hireflow.candidatures.application.entite;

import com.hireflow.candidatures.application.enums.ApplicationStatus;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.*;

/** Candidature : 1 candidat + 1 offre + 1 CV + 1 statut (membre 3). */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"offer_id", "candidat_email"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String idempotencyKey;
    private String empreinte;
    private String motif;

    @Version
    @Column(columnDefinition = "bigint default 0")
    private Long version;

    /** Lien logique vers JobOffer (service-offres), pas de cle etrangere SQL. */
    @Column(nullable = false)
    private Long offerId;

    /** Lien logique vers Candidate (service-talents). */
    @Column(nullable = false)
    private String candidatEmail;

    private String cvUrl;

    @Column(length = 4000)
    private String lettreMotivation;

    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ApplicationStatus statut = ApplicationStatus.DEPOSEE;
}

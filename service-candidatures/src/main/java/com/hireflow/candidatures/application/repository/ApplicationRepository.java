package com.hireflow.candidatures.application.repository;

import com.hireflow.candidatures.application.entite.Application;
import com.hireflow.candidatures.application.enums.ApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    java.util.Optional<Application> findByIdempotencyKey(String key);

    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("""
        update Application a set a.statut = :target, a.motif = :motif, a.version = a.version + 1
        where a.id = :id and a.idempotencyKey = :key and a.statut in :sources
        """)
    int transition(Long id, String key, List<ApplicationStatus> sources, ApplicationStatus target, String motif);

    List<Application> findByOfferId(Long offerId);

    /** RG2 : un candidat ne postule qu'une fois à la même offre. */
    boolean existsByOfferIdAndCandidatEmailIgnoreCase(Long offerId, String candidatEmail);

    /** RG9 : un seul RETENU par offre. */
    boolean existsByOfferIdAndStatut(Long offerId, ApplicationStatus statut);
}

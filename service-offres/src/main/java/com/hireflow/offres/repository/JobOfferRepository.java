package com.hireflow.offres.repository;
import com.hireflow.offres.entite.JobOffer;
import com.hireflow.offres.enums.OfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {
    /** Spring écrit la requête tout seul à partir du nom : WHERE statut = ? */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from JobOffer o where o.id = :id")
    java.util.Optional<JobOffer> lockOffer(Long id);

    List<JobOffer> findByStatut(OfferStatus statut);
}
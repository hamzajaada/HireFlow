package com.hireflow.offres.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.offres.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.commun.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.hireflow.offres.dto.CandidateSkill;
import com.hireflow.offres.dto.EligibilityRequest;
import com.hireflow.offres.repository.JobOfferRepository;
import com.hireflow.offres.service.EligibilityService;

@Component
@RequiredArgsConstructor
@Slf4j
public class PlacesSaga {
    private final JobOfferRepository offers;
    private final ReservationRepository reservations;
    private final EligibilityService eligibility;
    private final SagaPublisher publisher;

    @KafkaListener(topics = CandidatValideEvent.TOPIC, containerFactory = "sagaFactory")
    @Transactional
    public void receive(CandidatValideEvent event) {
        var p = event.payload();
        var offer = offers.lockOffer(p.offerId()).orElse(null);
        if (offer == null) {
            reject(event, "OFFRE_INCONNUE");
            return;
        }
        if (reservations.existsById(p.applicationId())) {
            log.info("Reservation deja traitee eventId={}", event.eventId());
            return;
        }
        var skills = p.competences().stream().map(c -> new CandidateSkill(c.nom(), c.niveau())).toList();
        var result = eligibility.verifier(p.offerId(), new EligibilityRequest(p.candidatEmail(), skills));
        if (!result.ouverte()) {
            reject(event, "OFFRE_FERMEE");
        } else if (!result.eligible()) {
            reject(event, "COMPETENCES_INSUFFISANTES");
        } else if (offer.getPlacesDisponibles() <= 0) {
            reject(event, "QUOTA_EPUISE");
        } else {
            offer.setPlacesDisponibles(offer.getPlacesDisponibles() - 1);
            reservations.save(new Reservation(p.applicationId(), p.offerId(), event.correlationId(), "ACQUISE"));
            publisher.publish(PlaceReserveeEvent.TOPIC, new PlaceReserveeEvent(event,
                    p.resultat("EN_ATTENTE_PLACE", p.applicationId(), null)));
        }
    }

    private void reject(CandidatValideEvent event, String reason) {
        publisher.publish(PlaceRefuseeEvent.TOPIC, new PlaceRefuseeEvent(event,
                event.payload().resultat("EN_ATTENTE_PLACE", null, reason)));
    }

    @KafkaListener(topics = CandidatureAnnuleeEvent.TOPIC, containerFactory = "sagaFactory")
    @Transactional
    public void receive(CandidatureAnnuleeEvent event) {
        var p = event.payload();
        // Meme verrou que la reservation, y compris quand les topics arrivent dans le desordre.
        var offer = offers.lockOffer(p.offerId()).orElse(null);
        if (offer == null) {
            return;
        }
        var reservation = reservations.findById(p.applicationId()).orElse(null);
        if (reservation == null) {
            reservations.save(new Reservation(p.applicationId(), p.offerId(), event.correlationId(), "ANNULEE"));
            return;
        }
        if (reservation.getOfferId().equals(p.offerId())
                && reservation.getCorrelationId().equals(event.correlationId()) && reservation.liberer()) {
            offer.setPlacesDisponibles(offer.getPlacesDisponibles() + 1);
            log.info("Place liberee candidature={} eventId={}", p.applicationId(), event.eventId());
        }
    }
}

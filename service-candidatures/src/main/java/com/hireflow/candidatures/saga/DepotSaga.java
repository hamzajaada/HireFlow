package com.hireflow.candidatures.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.offres.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.commun.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.hireflow.candidatures.application.repository.ApplicationRepository;
import com.hireflow.candidatures.application.enums.ApplicationStatus;
import com.hireflow.candidatures.common.StatusChange;
import org.springframework.context.ApplicationEventPublisher;
import java.time.LocalDateTime;
import java.util.List;
import static com.hireflow.candidatures.application.enums.ApplicationStatus.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class DepotSaga {
    private final com.hireflow.journal.inbox.Inbox inbox;
    private final ApplicationRepository applications;
    private final SagaPublisher publisher;
    private final ApplicationEventPublisher changes;

    private boolean transition(Evenement event, ApplicationStatus target, ApplicationStatus... sources) {
        var p = event.payload();
        var current = applications.findById(p.applicationId()).orElseThrow();
        var before = current.getStatut();
        int count = applications.transition(p.applicationId(), event.correlationId(),
                List.of(sources), target, p.motif());
        if (count == 0) {
            log.info("Transition ignoree eventId={} statut={}", event.eventId(), before);
            return false;
        }
        changes.publishEvent(new StatusChange(p.applicationId(), before, target, LocalDateTime.now()));
        return true;
    }

    @Transactional
    public void receive(CandidatValideEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        if (transition(event, EN_ATTENTE_PLACE, EN_ATTENTE_CANDIDAT)) {
            log.info("En attente de place candidature={}", p.applicationId());
        }
    }

    @Transactional
    public void receive(CandidatRefuseEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        if (transition(event, ANNULEE, EN_ATTENTE_CANDIDAT)) {
            publisher.publish(CandidatureAnnuleeEvent.TOPIC, new CandidatureAnnuleeEvent(event,
                    p.resultat(ANNULEE.name(), p.reservationId(), p.motif())));
        }
    }

    @Transactional
    public void receive(PlaceReserveeEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        if (transition(event, DEPOSEE, EN_ATTENTE_CANDIDAT, EN_ATTENTE_PLACE)) {
            publisher.publish(CandidatureConfirmeeEvent.TOPIC, new CandidatureConfirmeeEvent(event,
                    p.resultat(DEPOSEE.name(), p.reservationId(), p.motif())));
        }
    }

    @Transactional
    public void receive(PlaceRefuseeEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        if (transition(event, ANNULEE, EN_ATTENTE_CANDIDAT, EN_ATTENTE_PLACE)) {
            publisher.publish(CandidatureAnnuleeEvent.TOPIC, new CandidatureAnnuleeEvent(event,
                    p.resultat(ANNULEE.name(), p.reservationId(), p.motif())));
        }
    }


    @Transactional
    public void receive(CandidatureAnnuleeEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        // Fait terminal : ne jamais republier l'annulation.
        transition(event, ANNULEE, EN_ATTENTE_PLACE, DEPOSEE);
    }
}

package com.hireflow.talents.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.offres.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.commun.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.hireflow.talents.service.CandidateService;
import com.hireflow.talents.enums.CandidateStatus;

@Component
@RequiredArgsConstructor
public class ProfilSaga {
    private final com.hireflow.journal.inbox.Inbox inbox;
    private final CandidateService candidates;
    private final SagaPublisher publisher;

    @Transactional
    public void receive(CandidatureCreeeEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        var candidate = candidates.profilDepot(p.candidatEmail());
        var profile = p.avecProfil(candidate.getId(), candidate.getStatut().name());
        if (candidate.getStatut() == CandidateStatus.BLOQUE) {
            publisher.publish(CandidatRefuseEvent.TOPIC, new CandidatRefuseEvent(event,
                    profile.resultat(p.statut(), null, "PROFIL_BLOQUE")));
        } else {
            publisher.publish(CandidatValideEvent.TOPIC, new CandidatValideEvent(event, profile.enrichi(candidate.getNom(), null)));
        }
    }

    @Transactional
    public void receive(CandidatureConfirmeeEvent event) {
        if (!inbox.marquerTraite(event.eventId())) {
            return;
        }
        var p = event.payload();
        candidates.creerOuMettreAJour(p.candidatEmail());
    }
}

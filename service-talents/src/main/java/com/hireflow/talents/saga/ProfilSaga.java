package com.hireflow.talents.saga;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.offres.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.commun.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.hireflow.talents.service.CandidateService;
import com.hireflow.talents.enums.CandidateStatus;

@Component
@RequiredArgsConstructor
public class ProfilSaga {
    private final CandidateService candidates;
    private final SagaPublisher publisher;

    @KafkaListener(topics = CandidatureCreeeEvent.TOPIC, containerFactory = "sagaFactory")
    @Transactional
    public void receive(CandidatureCreeeEvent event) {
        var p = event.payload();
        var candidate = candidates.profilDepot(p.candidatEmail());
        var profile = p.avecProfil(candidate.getId(), candidate.getStatut().name());
        if (candidate.getStatut() == CandidateStatus.BLOQUE) {
            publisher.publish(CandidatRefuseEvent.TOPIC, new CandidatRefuseEvent(event,
                    profile.resultat(p.statut(), null, "PROFIL_BLOQUE")));
        } else {
            publisher.publish(CandidatValideEvent.TOPIC, new CandidatValideEvent(event, profile));
        }
    }

    @KafkaListener(topics = CandidatureConfirmeeEvent.TOPIC, containerFactory = "sagaFactory")
    @Transactional
    public void receive(CandidatureConfirmeeEvent event) {
        var p = event.payload();
        candidates.creerOuMettreAJour(p.candidatEmail());
    }
}

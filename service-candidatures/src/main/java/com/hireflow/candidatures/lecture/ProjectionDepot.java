package com.hireflow.candidatures.lecture;

import com.hireflow.contrat.candidatures.*;
import com.hireflow.contrat.talents.*;
import com.hireflow.contrat.offres.*;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectionDepot {
    private static final String GROUP = "hireflow-candidatures-projection-tp82";
    private final CandidatureVueRepository vues;

    private void projeter(com.hireflow.contrat.commun.Evenement event, String cible) {
        var p = event.payload();
        var vue = vues.findById(p.applicationId()).orElseGet(CandidatureVue::new);
        vue.appliquer(p, cible);
        vues.save(vue);
    }

    @org.springframework.transaction.annotation.Transactional
    @KafkaListener(groupId = GROUP, topics = CandidatValideEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatValideEvent event) {
        projeter(event, "EN_ATTENTE_PLACE");
    }

    @org.springframework.transaction.annotation.Transactional
    @KafkaListener(groupId = GROUP, topics = CandidatRefuseEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatRefuseEvent event) {
        projeter(event, "ANNULEE");
    }

    @org.springframework.transaction.annotation.Transactional
    @KafkaListener(groupId = GROUP, topics = PlaceReserveeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(PlaceReserveeEvent event) {
        projeter(event, "DEPOSEE");
    }

    @org.springframework.transaction.annotation.Transactional
    @KafkaListener(groupId = GROUP, topics = PlaceRefuseeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(PlaceRefuseeEvent event) {
        projeter(event, "ANNULEE");
    }

    @org.springframework.transaction.annotation.Transactional
    @KafkaListener(groupId = GROUP, topics = CandidatureAnnuleeEvent.TOPIC, containerFactory = "sagaFactory")
    public void receive(CandidatureAnnuleeEvent event) {
        projeter(event, "ANNULEE");
    }
}

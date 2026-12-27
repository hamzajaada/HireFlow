package com.hireflow.offres.messaging;

import com.hireflow.offres.dto.ApplicationAcceptedEvent;
import com.hireflow.offres.dto.InterviewCompletedEvent;
import com.hireflow.offres.exception.ResourceNotFoundException;
import com.hireflow.offres.service.JobOfferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OfferEventsListener {

    private final JobOfferService service;

    public void onInterviewCompleted(InterviewCompletedEvent e) {
        log.info("Entretien noté {}/20 pour l'offre {}", e.note(), e.offerId());
        try {
            service.enregistrerEntretien(e.offerId(), e.note());
        } catch (ResourceNotFoundException ex) {
            log.warn("Événement ignoré : {}", ex.getMessage());   // offre supprimée entre-temps
        }
    }

    public void onApplicationAccepted(ApplicationAcceptedEvent e) {
        log.info("Candidature {} retenue : clôture de l'offre {}", e.applicationId(), e.offerId());
        try {
            service.cloturer(e.offerId());
        } catch (ResourceNotFoundException ex) {
            log.warn("Événement ignoré : {}", ex.getMessage());
        }
    }

    @org.springframework.kafka.annotation.KafkaListener(topics = "${app.kafka.topic}")
    public void receive(org.apache.kafka.clients.consumer.ConsumerRecord<String, HireFlowEvent> record) {
        HireFlowEvent e = record.value();
        if (e == null || e.eventVersion() != 1 || e.eventType() == null) {
            log.warn("Message Kafka invalide ou version inconnue, offset={}", record.offset());
            return;
        }
        log.info("Reçu {} eventId={} partition={} offset={}", e.eventType(), e.eventId(),
                record.partition(), record.offset());
        switch (e.eventType()) {
            case "interview.completed" -> onInterviewCompleted(new InterviewCompletedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.note(), e.avis()));
            case "application.accepted" -> onApplicationAccepted(new ApplicationAcceptedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.date()));
            case "application.submitted" -> { return; }
            default -> log.warn("Type inconnu {}", e.eventType());
        }
    }
}

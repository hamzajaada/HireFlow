package com.hireflow.notification.messaging;

import com.hireflow.notification.dto.ApplicationAcceptedEvent;
import com.hireflow.notification.dto.ApplicationSubmittedEvent;
import com.hireflow.notification.dto.InterviewCompletedEvent;
import com.hireflow.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@lombok.extern.slf4j.Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationService service;

    public void onApplicationSubmitted(ApplicationSubmittedEvent e) {
        service.candidatureRecue(e);
    }

    public void onInterviewCompleted(InterviewCompletedEvent e) {
        service.entretienNote(e);
    }

    public void onApplicationAccepted(ApplicationAcceptedEvent e) {
        service.candidatRetenu(e);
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
            case "application.submitted" -> onApplicationSubmitted(new ApplicationSubmittedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.cvUrl(), e.date()));
            case "interview.completed" -> onInterviewCompleted(new InterviewCompletedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.note(), e.avis()));
            case "application.accepted" -> onApplicationAccepted(new ApplicationAcceptedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.date()));
            default -> log.warn("Type inconnu {}", e.eventType());
        }
    }
}

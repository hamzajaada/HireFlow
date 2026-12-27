package com.hireflow.talents.messaging;

import com.hireflow.talents.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TalentEventsListener {
    private final ApplicationAcceptedListener applicationAcceptedListener;
    private final ApplicationSubmittedListener applicationSubmittedListener;
    private final InterviewCompletedListener interviewCompletedListener;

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
            case "application.accepted" -> applicationAcceptedListener.onAccepted(new ApplicationAcceptedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.date()));
            case "application.submitted" -> applicationSubmittedListener.onSubmitted(new ApplicationSubmittedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.cvUrl(), e.date()));
            case "interview.completed" -> interviewCompletedListener.onCompleted(new InterviewCompletedEvent(
                    e.applicationId(), e.offerId(), e.candidatEmail(), e.note(), e.avis()));
            default -> log.warn("Type inconnu {}", e.eventType());
        }
    }
}

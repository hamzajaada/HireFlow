package com.hireflow.candidatures.application.messaging;

import com.hireflow.candidatures.messaging.EventPublisher;
import com.hireflow.candidatures.messaging.HireFlowEvent;
import com.hireflow.candidatures.application.entite.Application;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ApplicationEventProducer {

    private final EventPublisher publisher;

    public void applicationSubmitted(Application a) {
        publisher.afterCommit(new HireFlowEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                a.getId().toString(), "application.submitted", a.getId(), a.getOfferId(),
                a.getCandidatEmail(), a.getCvUrl(), a.getDate(), null, null));
    }

    public void applicationAccepted(Application a) {
        publisher.afterCommit(new HireFlowEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                a.getId().toString(), "application.accepted", a.getId(), a.getOfferId(),
                a.getCandidatEmail(), null, LocalDate.now(), null, null));
    }
}

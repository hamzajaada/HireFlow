package com.hireflow.candidatures.interview.messaging;

import com.hireflow.candidatures.messaging.EventPublisher;
import com.hireflow.candidatures.messaging.HireFlowEvent;
import com.hireflow.candidatures.application.entite.Application;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.time.Instant;
import com.hireflow.candidatures.interview.entite.Interview;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InterviewEventProducer {

    private final EventPublisher publisher;

    public void interviewCompleted(Interview i) {
        Application a = i.getApplication();
        publisher.afterCommit(new HireFlowEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                a.getId().toString(), "interview.completed", a.getId(), a.getOfferId(),
                a.getCandidatEmail(), null, null, i.getNote(), i.getAvis()));
    }
}

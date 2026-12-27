package com.hireflow.candidatures.messaging;

import com.hireflow.candidatures.application.entite.Application;
import com.hireflow.candidatures.application.messaging.ApplicationEventProducer;
import com.hireflow.candidatures.interview.entite.Interview;
import com.hireflow.candidatures.interview.messaging.InterviewEventProducer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class EventPublisherTest {
    @Test
    @SuppressWarnings("unchecked")
    void publishOnlyAfterCommitWithApplicationKey() {
        KafkaTemplate<String, HireFlowEvent> kafka = mock(KafkaTemplate.class);
        var publisher = new EventPublisher(kafka);
        ReflectionTestUtils.setField(publisher, "topic", "hireflow.events");
        var applications = new ApplicationEventProducer(publisher);
        var interviews = new InterviewEventProducer(publisher);
        var application = Application.builder().id(101L).offerId(2L).cvUrl("cv.pdf").build();
        var interview = Interview.builder().application(application).note(16).build();

        TransactionSynchronizationManager.initSynchronization();
        try {
            applications.applicationSubmitted(application);
            interviews.interviewCompleted(interview);
            applications.applicationAccepted(application);
            verifyNoInteractions(kafka);
            when(kafka.send(eq("hireflow.events"), eq("101"), any(HireFlowEvent.class)))
                    .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka indisponible")));
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            var events = org.mockito.ArgumentCaptor.forClass(HireFlowEvent.class);
            verify(kafka, times(3)).send(eq("hireflow.events"), eq("101"), events.capture());
            var values = events.getAllValues();
            assertEquals(java.util.List.of("application.submitted", "interview.completed", "application.accepted"),
                    values.stream().map(HireFlowEvent::eventType).toList());
            assertEquals("cv.pdf", values.get(0).cvUrl());
            assertEquals(16, values.get(1).note());
            assertNotNull(values.get(2).date());
            assertEquals(3, values.stream().map(HireFlowEvent::eventId).distinct().count());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        TransactionSynchronizationManager.initSynchronization();
        try {
            applications.applicationAccepted(application);
            org.springframework.transaction.support.TransactionSynchronizationUtils.triggerAfterCompletion(
                    org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);
            verifyNoMoreInteractions(kafka);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}

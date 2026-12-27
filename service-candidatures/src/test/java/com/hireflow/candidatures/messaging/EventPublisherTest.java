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
    void publishOnlyAfterCommitWithApplicationKey() throws Exception {
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var publisher = new EventPublisher(kafka, new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules());
        ReflectionTestUtils.setField(publisher, "topic", "hireflow.events");
        var applications = new ApplicationEventProducer(publisher);
        var interviews = new InterviewEventProducer(publisher);
        var application = Application.builder().id(101L).offerId(2L).cvUrl("cv.pdf").build();
        var interview = Interview.builder().application(application).note(16).build();

        TransactionSynchronizationManager.initSynchronization();
        try {
            interviews.interviewCompleted(interview);
            applications.applicationAccepted(application);
            verifyNoInteractions(kafka);
            when(kafka.send(eq("hireflow.events"), eq("101"), anyString()))
                    .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka indisponible")));
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            var events = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(kafka, times(2)).send(eq("hireflow.events"), eq("101"), events.capture());
            var values = events.getAllValues();
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            assertEquals("interview.completed", mapper.readTree(values.get(0)).get("eventType").asText());
            assertEquals(16, mapper.readTree(values.get(0)).get("note").asInt());
            assertEquals("application.accepted", mapper.readTree(values.get(1)).get("eventType").asText());
            assertTrue(mapper.readTree(values.get(1)).hasNonNull("date"));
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

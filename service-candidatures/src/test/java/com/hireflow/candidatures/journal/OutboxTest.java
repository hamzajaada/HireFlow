package com.hireflow.candidatures.journal;

import com.hireflow.candidatures.application.dto.ApplicationRequest;
import com.hireflow.candidatures.application.repository.ApplicationRepository;
import com.hireflow.candidatures.application.service.ApplicationService;
import com.hireflow.contrat.candidatures.CandidatureCreeeEvent;
import com.hireflow.journal.outbox.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"app.outbox.min-age-ms=0", "app.outbox.interval-ms=3600000"})
class OutboxTest {
    @Autowired com.hireflow.candidatures.lecture.CandidatureVueRepository vues;
    @Autowired ApplicationService service;
    @Autowired ApplicationRepository applications;
    @Autowired OutboxEventRepository rows;
    @Autowired OutboxRelay relay;
    @Autowired PlatformTransactionManager transactions;
    @MockitoBean KafkaTemplate<String, String> kafka;

    @Test
    void rollbackPuisRepriseDuJsonOriginal() throws Exception {
        var request = new ApplicationRequest(1L, "reprise8@example.org", null, null, List.of());
        var key = "tp81-test";
        var tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> {
            var depot = service.deposer(request, key);
            assertTrue(vues.existsById(depot.id()));
            assertEquals(1, rows.count());
            verify(kafka, never()).send(anyString(), anyString(), anyString());
            status.setRollbackOnly();
        });
        assertTrue(applications.findByIdempotencyKey(key).isEmpty());
        assertEquals(0, vues.count());
        assertEquals(0, rows.count());
        verify(kafka, never()).send(anyString(), anyString(), anyString());

        var pending = new CompletableFuture<SendResult<String, String>>();
        var retry = new CompletableFuture<SendResult<String, String>>();
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(pending).thenReturn(retry);
        var app = service.deposer(request, key);
        var row = rows.findAll().get(0);
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(row.getPayload());
        assertTrue(json.isObject());
        assertEquals(row.getEventId().toString(), json.get("eventId").asText());
        assertEquals(app.id().toString(), row.getClePartition());
        assertEquals(CandidatureCreeeEvent.TOPIC, row.getTopic());
        relay.replay();
        verify(kafka).send(row.getTopic(), row.getClePartition(), row.getPayload());
        pending.completeExceptionally(new RuntimeException("Kafka indisponible"));
        assertEquals(0, rows.findById(row.getEventId()).orElseThrow().getStatut());
        relay.replay();
        var ack = mock(SendResult.class, RETURNS_DEEP_STUBS);
        retry.complete(ack);
        var delivered = rows.findById(row.getEventId()).orElseThrow();
        assertEquals(1, delivered.getStatut());
        assertNotNull(delivered.getEnvoyeLe());
        relay.replay();
        verify(kafka, times(2)).send(row.getTopic(), row.getClePartition(), row.getPayload());
    }
}

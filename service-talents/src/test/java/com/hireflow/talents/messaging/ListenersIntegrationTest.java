package com.hireflow.talents.messaging;

import com.hireflow.talents.entite.Candidate;
import com.hireflow.talents.entite.ScreeningTest;
import com.hireflow.talents.enums.CandidateStatus;
import com.hireflow.talents.repository.CandidateRepository;
import com.hireflow.talents.repository.ScreeningTestRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import static org.awaitility.Awaitility.await;
import java.time.Duration;

@EmbeddedKafka(partitions = 3, topics = {"hireflow.events", "talents.dlq"}, kraft = true)
@DirtiesContext
@SpringBootTest(properties = {
        "spring.kafka.listener.auto-startup=true",
        "spring.kafka.consumer.group-id=service-talents-group",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JsonDeserializer",
        "spring.kafka.consumer.properties.spring.json.value.default.type=com.hireflow.talents.messaging.HireFlowEvent",
        "spring.kafka.consumer.properties.spring.json.use.type.headers=false",
        "spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer"
})
class ListenersIntegrationTest {

    private static final String EMAIL = "karim@email.com";

    @Autowired KafkaTemplate<Object, Object> kafka;
    @Autowired CandidateRepository candidates;
    @Autowired ScreeningTestRepository tests;

    private org.apache.kafka.clients.producer.RecordMetadata send(String type, String json) throws Exception {
        var event = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
                .readValue("{\"eventVersion\":1,\"eventType\":\"" + type + "\"," + json.substring(1),
                        HireFlowEvent.class);
        return kafka.send("hireflow.events", "101", event).get(10, java.util.concurrent.TimeUnit.SECONDS).getRecordMetadata();
    }

    @Autowired org.springframework.kafka.test.EmbeddedKafkaBroker broker;

    @Test
    void emailInvalideVersDlq() throws Exception {
        var props = org.springframework.kafka.test.utils.KafkaTestUtils.consumerProps("dlq-test", "false", broker);
        try (var consumer = new org.apache.kafka.clients.consumer.KafkaConsumer<>(props,
                new org.apache.kafka.common.serialization.StringDeserializer(),
                new org.apache.kafka.common.serialization.StringDeserializer())) {
            broker.consumeFromAnEmbeddedTopic(consumer, "talents.dlq");
            send("application.submitted", "{\"applicationId\":101,\"candidatEmail\":\"karim@\"}");
            var failed = org.springframework.kafka.test.utils.KafkaTestUtils.getSingleRecord(
                    consumer, "talents.dlq", Duration.ofSeconds(25));
            assertEquals("101", failed.key());
            org.junit.jupiter.api.Assertions.assertTrue(failed.value().contains("karim@"));
        }
    }

    private Candidate karim() {
        return candidates.findByEmailIgnoreCase(EMAIL).orElseThrow();
    }

    @Test
    void parcoursComplet_depot_entretien_embauche() throws Exception {
        // 1. application.submitted -> candidat créé, EN_PROCESSUS (RG5)
        send("application.submitted", "{\"applicationId\":101,\"offerId\":1,\"candidatEmail\":\"" + EMAIL + "\","
                        + "\"cvUrl\":\"https://cv.example.com/karim.pdf\",\"date\":\"2026-11-20\"}");

        await().ignoreException(java.util.NoSuchElementException.class).atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(CandidateStatus.EN_PROCESSUS, karim().getStatut()));
        assertEquals("karim", karim().getNom());

        // 2. interview.completed -> test « Entretien » sur 100, EVALUE (RG6)
        String entretien = "{\"applicationId\":101,\"offerId\":1,\"candidatEmail\":\"" + EMAIL + "\","
                + "\"note\":16,\"avis\":\"Très bon profil\"}";
        send("interview.completed", entretien);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(CandidateStatus.EVALUE, karim().getStatut()));
        List<ScreeningTest> historique = tests.findByCandidateIdOrderByDateDescIdDesc(karim().getId());
        assertEquals(1, historique.size());
        assertEquals("Entretien · candidature 101", historique.get(0).getTest());
        assertEquals(80, historique.get(0).getScore());

        // 3. application.accepted -> EMBAUCHE (RG7)
        String acceptee = "{\"applicationId\":101,\"offerId\":1,\"candidatEmail\":\"" + EMAIL + "\","
                + "\"date\":\"2026-11-20\"}";
        send("application.accepted", acceptee);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(CandidateStatus.EMBAUCHE, karim().getStatut()));

        // 4. Les mêmes messages reçus une 2e fois ne changent rien (RG8)
        send("interview.completed", entretien);
        var lastMessage = send("application.accepted", acceptee);

        try (var admin = org.apache.kafka.clients.admin.Admin.create(
                java.util.Map.of("bootstrap.servers", broker.getBrokersAsString()))) {
            await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
                var offsets = admin.listConsumerGroupOffsets("service-talents-group")
                        .partitionsToOffsetAndMetadata().get();
                var partition = new org.apache.kafka.common.TopicPartition("hireflow.events",
                        lastMessage.partition());
                org.junit.jupiter.api.Assertions.assertTrue(offsets.containsKey(partition));
                org.junit.jupiter.api.Assertions.assertTrue(offsets.get(partition).offset() > lastMessage.offset());
            });
        }
        assertEquals(1, tests.findByCandidateIdOrderByDateDescIdDesc(karim().getId()).size());
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(CandidateStatus.EMBAUCHE, karim().getStatut()));
        assertEquals(1, candidates.findAll().stream().filter(c -> c.getEmail().equals(EMAIL)).count());
    }
}

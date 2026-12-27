package com.hireflow.candidatures.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;
import org.springframework.util.backoff.FixedBackOff;

@org.springframework.boot.autoconfigure.AutoConfigurationPackage(basePackageClasses = {
        com.hireflow.journal.inbox.ProcessedEvent.class, com.hireflow.journal.outbox.OutboxEvent.class})
@org.springframework.context.annotation.Import({com.hireflow.journal.inbox.Inbox.class,
        com.hireflow.journal.inbox.KafkaStartup.class,
        com.hireflow.journal.outbox.OutboxWriter.class,
        com.hireflow.journal.outbox.OutboxSender.class,
        com.hireflow.journal.outbox.OutboxRelay.class})
@Configuration
@Slf4j
public class SagaKafka {
    // Le type JSON est fourni par la signature du listener de chaque topic.
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> sagaFactory(
            KafkaProperties properties, ObjectMapper mapper) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(properties.buildConsumerProperties(null),
                new StringDeserializer(), new StringDeserializer()));
        factory.setRecordMessageConverter(new StringJsonMessageConverter(mapper));
        factory.setAutoStartup(properties.getListener().isAutoStartup());
        var handler = new DefaultErrorHandler((record, error) -> {
            String id = "inconnu";
            try {
                id = mapper.readTree(record.value().toString()).path("eventId").asText(id);
            } catch (Exception invalid) {
                log.warn("JSON illisible", invalid);
            }
            log.error("Abandon topic={} partition={} offset={} eventId={}", record.topic(),
                    record.partition(), record.offset(), id, error);
        }, new FixedBackOff(1000L, 2L));
        handler.setClassifications(java.util.Map.of(Exception.class, true), true);
        factory.setCommonErrorHandler(handler);
        return factory;
    }
}

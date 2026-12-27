package com.hireflow.journal.inbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.KafkaException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import java.util.ArrayList;
import java.util.List;

/** Docker retire le nom DNS du broker pendant un arrêt. Le dépôt HTTP doit rester disponible. */
@Slf4j
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.kafka.deferred-start", havingValue = "true")
public class KafkaStartup {
    private final KafkaListenerEndpointRegistry registry;
    private final List<MessageListenerContainer> pending = new ArrayList<>();

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void ready() {
        pending.addAll(registry.getListenerContainers());
        startPending();
    }

    @Scheduled(fixedDelay = 10000, initialDelay = 10000)
    public synchronized void startPending() {
        var it = pending.iterator();
        while (it.hasNext()) {
            var listener = it.next();
            try {
                listener.start();
                it.remove();
            } catch (KafkaException ex) {
                // Le conteneur parent peut etre actif meme si la creation du premier consumer a echoue.
                listener.stop();
                log.warn("Kafka indisponible au demarrage de {}. Nouvel essai dans 10 s : {}",
                        listener.getListenerId(), ex.getMessage());
            }
        }
    }
}

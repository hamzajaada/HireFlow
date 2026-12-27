package com.hireflow.journal.inbox;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
public class Inbox {
    private final ProcessedEventRepository events;
    private final EntityManager manager;

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean marquerTraite(UUID eventId) {
        if (events.existsById(eventId)) {
            log.info("Deja traite eventId={}", eventId);
            return false;
        }
        // persist force un INSERT. La cle primaire tranche deux lectures concurrentes.
        manager.persist(new ProcessedEvent(eventId));
        manager.flush();
        return true;
    }
}

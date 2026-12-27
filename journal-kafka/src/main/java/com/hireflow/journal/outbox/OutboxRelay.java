package com.hireflow.journal.outbox;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import lombok.extern.slf4j.Slf4j;
import java.time.Instant;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Slf4j
public class OutboxRelay {
    private final OutboxEventRepository events;
    private final OutboxSender sender;
    private final long minAge;

    public OutboxRelay(OutboxEventRepository events, OutboxSender sender,
            @Value("${app.outbox.min-age-ms:30000}") long minAge) {
        this.events = events;
        this.sender = sender;
        this.minAge = minAge;
    }

    @Scheduled(fixedDelayString = "${app.outbox.interval-ms:30000}")
    public void replay() {
        var cutoff = Instant.now().minusMillis(minAge);
        var batch = events.findTop100ByStatutAndCreeLeBeforeOrderByCreeLeAscEventIdAsc(0, cutoff);
        for (var row : batch) {
            log.info("Reprise topic={} eventId={}", row.getTopic(), row.getEventId());
            sender.send(row);
        }
    }
}

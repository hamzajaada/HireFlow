package com.hireflow.candidatures.journal;

import com.hireflow.journal.inbox.KafkaStartup;
import org.apache.kafka.common.config.ConfigException;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;

import java.util.List;
import static org.mockito.Mockito.*;

class KafkaStartupTest {
    @Test
    void seulLeListenerEnErreurRedemarre() {
        var registry = mock(KafkaListenerEndpointRegistry.class);
        var available = mock(MessageListenerContainer.class);
        var waiting = mock(MessageListenerContainer.class);
        when(registry.getListenerContainers()).thenReturn(List.of(available, waiting));
        doThrow(new ConfigException("DNS Kafka absent")).doNothing().when(waiting).start();
        var startup = new KafkaStartup(registry);
        startup.ready();
        startup.startPending();
        startup.startPending();
        verify(available).start();
        verify(waiting).stop();
        verify(waiting, times(2)).start();
    }
}

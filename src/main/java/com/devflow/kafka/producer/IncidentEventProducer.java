package com.devflow.kafka.producer;

import com.devflow.kafka.config.KafkaConfig;
import com.devflow.kafka.event.IncidentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncidentEventProducer {

    private final KafkaTemplate<String, IncidentEvent> kafkaTemplate;

    public void publishEvent(IncidentEvent event) {
        String key = event.getIncidentId() != null ? event.getIncidentId().toString() : event.getEventId().toString();
        log.info("Emitting Kafka event [{}] for incidentId: {} with key: {}",
                event.getEventType(), event.getIncidentId(), key);

        try {
            CompletableFuture<SendResult<String, IncidentEvent>> future =
                    kafkaTemplate.send(KafkaConfig.INCIDENT_EVENTS_TOPIC, key, event);

            future.whenComplete((result, ex) -> {
                if (ex == null) {
                    log.info("Kafka event published successfully: eventId={}, partition={}, offset={}",
                            event.getEventId(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                } else {
                    log.error("Failed to publish Kafka event [{}]: {}", event.getEventId(), ex.getMessage());
                }
            });
        } catch (Exception e) {
            log.error("Error sending message to Kafka broker: {}", e.getMessage());
        }
    }
}

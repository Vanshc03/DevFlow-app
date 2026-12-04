package com.devflow.kafka.consumer;

import com.devflow.kafka.config.KafkaConfig;
import com.devflow.kafka.event.IncidentEvent;
import com.devflow.notification.model.Notification;
import com.devflow.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncidentDlqConsumer {

    private final NotificationRepository notificationRepository;

    @KafkaListener(topics = KafkaConfig.INCIDENT_EVENTS_DLQ_TOPIC, groupId = KafkaConfig.DLQ_GROUP_ID)
    public void consumeDlqEvent(
            IncidentEvent failedEvent,
            @Header(value = KafkaHeaders.RECEIVED_TOPIC, required = false) String topic,
            @Header(value = KafkaHeaders.RECEIVED_PARTITION, required = false) Integer partition) {

        log.error("💀 DLQ Message Captured: eventId={}, incidentId={}, title='{}', topic={}, partition={}",
                failedEvent.getEventId(), failedEvent.getIncidentId(), failedEvent.getTitle(), topic, partition);

        Notification dlqAlert = Notification.builder()
                .incidentId(failedEvent.getIncidentId())
                .title("💀 [DLQ POISON PILL] " + failedEvent.getTitle())
                .message("Message was permanently rejected by consumer and routed to Dead-Letter Queue: " +
                        failedEvent.getEventId() + ". Requires manual operator inspection.")
                .channel("DLQ_OPERATIONS")
                .severity("CRITICAL")
                .recipient("ops-team@devflow.local")
                .read(false)
                .build();

        notificationRepository.save(dlqAlert);
    }
}

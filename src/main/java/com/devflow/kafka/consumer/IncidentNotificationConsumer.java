package com.devflow.kafka.consumer;

import com.devflow.kafka.config.KafkaConfig;
import com.devflow.kafka.event.IncidentEvent;
import com.devflow.notification.model.Notification;
import com.devflow.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncidentNotificationConsumer {

    private final NotificationRepository notificationRepository;

    // Idempotency cache to prevent duplicate processing during rebalance or redelivery
    private final Set<UUID> processedEventIds = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @KafkaListener(topics = KafkaConfig.INCIDENT_EVENTS_TOPIC, groupId = KafkaConfig.NOTIFICATION_GROUP_ID)
    public void consumeIncidentEvent(
            IncidentEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        log.info("Kafka consumer received event [{}], eventId={}, incidentId={}, partition={}, offset={}",
                event.getEventType(), event.getEventId(), event.getIncidentId(), partition, offset);

        // Simulation for Dead-Letter Queue (DLQ) verification
        if (event.getTitle() != null && event.getTitle().contains("[SIMULATE_FAILURE]")) {
            log.warn("Encountered simulated failure poison pill in event: {}", event.getEventId());
            throw new RuntimeException("Simulated consumer failure for DLQ verification: " + event.getTitle());
        }

        // Idempotency check
        if (event.getEventId() != null && !processedEventIds.add(event.getEventId())) {
            log.info("Duplicate event ignored due to idempotency check: eventId={}", event.getEventId());
            return;
        }

        // Dispatch notifications based on event severity and status
        createAndSaveNotification(event);
    }

    private void createAndSaveNotification(IncidentEvent event) {
        String channel;
        String recipient;
        String titlePrefix;

        if ("CRITICAL".equalsIgnoreCase(String.valueOf(event.getSeverity()))) {
            channel = "PAGERDUTY";
            recipient = "on-call-sre@devflow.local";
            titlePrefix = "🚨 [PAGERDUTY ESCALATION] ";
        } else if ("HIGH".equalsIgnoreCase(String.valueOf(event.getSeverity()))) {
            channel = "SLACK_ALERTS";
            recipient = "#incidents-prod";
            titlePrefix = "⚠️ [HIGH ALERT] ";
        } else if (event.getStatus() != null && event.getStatus().name().equals("RESOLVED")) {
            channel = "SLACK_ALERTS";
            recipient = "#incidents-resolved";
            titlePrefix = "✅ [RESOLVED] ";
        } else if (event.getStatus() != null && event.getStatus().name().equals("CLOSED")) {
            channel = "SLACK_ALERTS";
            recipient = "#incidents-archive";
            titlePrefix = "📁 [CLOSED] ";
        } else {
            channel = "SLACK_ALERTS";
            recipient = "#engineering-feed";
            titlePrefix = "📢 [DEVFLOW] ";
        }

        String msg = String.format("Incident '%s' for service [%s] is now %s (Owner: %s, Action by: %s).",
                event.getTitle(),
                event.getServiceName() != null ? event.getServiceName() : "core",
                event.getStatus(),
                event.getOwner() != null ? event.getOwner() : "unassigned",
                event.getActor() != null ? event.getActor() : "system");

        Notification notification = Notification.builder()
                .incidentId(event.getIncidentId())
                .title(titlePrefix + event.getTitle())
                .message(msg)
                .channel(channel)
                .severity(event.getSeverity() != null ? event.getSeverity().name() : "MEDIUM")
                .recipient(recipient)
                .read(false)
                .build();

        notificationRepository.save(notification);
        log.info("Dispatched notification [{}] via channel: {} to: {}",
                notification.getTitle(), notification.getChannel(), notification.getRecipient());
    }
}

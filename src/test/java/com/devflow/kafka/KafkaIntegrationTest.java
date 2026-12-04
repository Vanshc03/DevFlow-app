package com.devflow.kafka;

import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.kafka.config.KafkaConfig;
import com.devflow.kafka.event.IncidentEvent;
import com.devflow.kafka.event.IncidentEventType;
import com.devflow.kafka.producer.IncidentEventProducer;
import com.devflow.notification.model.Notification;
import com.devflow.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@DirtiesContext
@EmbeddedKafka(
        partitions = 1,
        topics = {KafkaConfig.INCIDENT_EVENTS_TOPIC, KafkaConfig.INCIDENT_EVENTS_DLQ_TOPIC}
)
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.listener.auto-startup=true"
})
class KafkaIntegrationTest {

    @Autowired
    private IncidentEventProducer eventProducer;

    @Autowired
    private NotificationRepository notificationRepository;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    @Test
    void publishIncidentEvent_ShouldBeReceivedByConsumerAndCreateNotification() {
        UUID incidentId = UUID.randomUUID();
        IncidentEvent event = IncidentEvent.builder()
                .incidentId(incidentId)
                .eventType(IncidentEventType.INCIDENT_CREATED)
                .title("Database Replica Outage")
                .serviceName("database-cluster")
                .severity(IncidentSeverity.CRITICAL)
                .status(IncidentStatus.OPEN)
                .owner("sre-team")
                .actor("alice")
                .comment("Replica fell 10GB behind primary")
                .build();

        eventProducer.publishEvent(event);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<Notification> notifications = notificationRepository.findAll();
            assertThat(notifications).isNotEmpty();
            assertThat(notifications).anyMatch(n ->
                    n.getIncidentId().equals(incidentId) &&
                    n.getChannel().equals("PAGERDUTY") &&
                    n.getSeverity().equals("CRITICAL") &&
                    n.getTitle().contains("Database Replica Outage")
            );
        });
    }

    @Test
    void publishPoisonPillEvent_ShouldTriggerRetriesAndRouteToDlq() {
        UUID incidentId = UUID.randomUUID();
        IncidentEvent poisonPill = IncidentEvent.builder()
                .incidentId(incidentId)
                .eventType(IncidentEventType.INCIDENT_CREATED)
                .title("Poison Pill Test [SIMULATE_FAILURE]")
                .serviceName("test-service")
                .severity(IncidentSeverity.CRITICAL)
                .status(IncidentStatus.OPEN)
                .build();

        eventProducer.publishEvent(poisonPill);

        // Await until DefaultErrorHandler retries and DeadLetterPublishingRecoverer routes to DLQ
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<Notification> dlqNotifications = notificationRepository.findAll().stream()
                    .filter(n -> "DLQ_OPERATIONS".equals(n.getChannel()))
                    .toList();
            assertThat(dlqNotifications).isNotEmpty();
            assertThat(dlqNotifications.get(0).getTitle()).contains("DLQ POISON PILL");
        });
    }

    @Test
    void idempotentConsumer_DuplicateEvent_ShouldOnlyProcessOnce() {
        UUID eventId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();
        IncidentEvent event = IncidentEvent.builder()
                .eventId(eventId)
                .incidentId(incidentId)
                .eventType(IncidentEventType.STATUS_CHANGED)
                .title("High Memory Warning")
                .serviceName("cache-proxy")
                .severity(IncidentSeverity.HIGH)
                .status(IncidentStatus.INVESTIGATING)
                .actor("bob")
                .build();

        // Send first time
        eventProducer.publishEvent(event);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(notificationRepository.findAll()).hasSize(1);
        });

        // Send duplicate event with same eventId
        eventProducer.publishEvent(event);

        // Verify count remains 1 after a short pause
        await().pollDelay(Duration.ofMillis(1000)).atMost(Duration.ofSeconds(3)).untilAsserted(() -> {
            assertThat(notificationRepository.findAll()).hasSize(1);
        });
    }
}

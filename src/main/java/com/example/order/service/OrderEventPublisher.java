package com.example.order.service;

import com.example.order.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OrderRepository orderRepository;
    private final boolean kafkaEnabled;
    private final String topic;

    public OrderEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            OrderRepository orderRepository,
            @Value("${app.kafka.enabled:false}") boolean kafkaEnabled,
            @Value("${app.kafka.topic:order-events}") String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.orderRepository = orderRepository;
        this.kafkaEnabled = kafkaEnabled;
        this.topic = topic;
    }

    public String buildPayload(String eventId, long orderId, String eventType, String fromStatus, String toStatus, String note, String createdAt) {
        try {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("eventId", eventId);
            event.put("orderId", orderId);
            event.put("eventType", eventType);
            event.put("fromStatus", fromStatus);
            event.put("toStatus", toStatus);
            event.put("note", note);
            event.put("createdAt", createdAt);
            return objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    /** Relays pending outbox rows to Kafka when enabled. */
    public Map<String, Object> relayPending(int limit) {
        List<Map<String, Object>> pending = orderRepository.findPendingOutboxEvents(limit);
        int published = 0;
        int failed = 0;
        if (!kafkaEnabled) {
            return Map.of("kafkaEnabled", false, "pendingCount", pending.size(), "published", 0, "failed", 0);
        }
        String now = Instant.now().toString();
        for (Map<String, Object> row : pending) {
            String eventId = String.valueOf(row.get("event_id"));
            String aggregateId = String.valueOf(row.get("aggregate_id"));
            String payload = String.valueOf(row.get("payload_json"));
            try {
                kafkaTemplate.send(topic, aggregateId, payload).get();
                orderRepository.markOutboxPublished(eventId, now);
                published++;
            } catch (Exception e) {
                orderRepository.markOutboxRetry(eventId, now);
                failed++;
                log.warn("[outbox-relay] failed eventId={}: {}", eventId, e.getMessage());
            }
        }
        return Map.of("kafkaEnabled", true, "pendingCount", pending.size(), "published", published, "failed", failed);
    }
}

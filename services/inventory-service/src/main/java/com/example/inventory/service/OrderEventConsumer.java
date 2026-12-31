package com.example.inventory.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.kafka.topic:order-events}", groupId = "inventory-service")
    @Transactional
    public void onOrderEvent(String payload) {
        try {
            JsonNode node = objectMapper.readTree(payload);
            String eventId = node.path("eventId").asText("");
            String eventType = node.path("eventType").asText("UNKNOWN");
            long orderId = node.path("orderId").asLong(-1L);
            if (eventId.isEmpty()) {
                log.warn("[inventory-service] ignored event without eventId: {}", payload);
                return;
            }
            String now = Instant.now().toString();
            jdbcTemplate.update(
                    "INSERT INTO processed_events (event_id, event_type, order_id, processed_at, version, created_at, updated_at) VALUES (?, ?, ?, ?, 0, ?, ?)",
                    eventId, eventType, orderId, now, now, now
            );
            log.info("[inventory-service][idempotent-consumer] processed eventId={} type={} orderId={}", eventId, eventType, orderId);
        } catch (DuplicateKeyException dup) {
            log.info("[inventory-service][idempotent-consumer] skipped duplicate event: {}", payload);
        } catch (Exception e) {
            log.error("[inventory-service][idempotent-consumer] failed handling event: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}

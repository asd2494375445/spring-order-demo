package com.example.order.repository;

import com.example.order.model.Order;
import com.example.order.model.ResolvedOrderItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class OrderRepository {

    private static final RowMapper<Order> ORDER_ROW_MAPPER = (rs, rowNum) -> new Order(
            rs.getLong("id"),
            rs.getString("customer_name"),
            rs.getInt("subtotal_cents"),
            rs.getInt("discount_percent"),
            rs.getInt("coupon_cents"),
            rs.getString("coupon_code"),
            rs.getString("idempotency_key"),
            rs.getInt("payable_cents"),
            rs.getString("status"),
            rs.getInt("version"),
            rs.getString("created_at"),
            rs.getString("updated_at"),
            rs.getString("paid_at"),
            rs.getString("cancelled_at"),
            rs.getString("refunded_at")
    );

    private static final String SELECT_ORDER_SQL =
            "SELECT id, customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, idempotency_key, payable_cents, status, version, created_at, updated_at, paid_at, cancelled_at, refunded_at FROM orders";

    private final JdbcTemplate jdbcTemplate;

    public OrderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Order> findAll() {
        return jdbcTemplate.query(SELECT_ORDER_SQL + " ORDER BY id ASC", ORDER_ROW_MAPPER);
    }

    public Order findById(long id) {
        List<Order> rows = jdbcTemplate.query(SELECT_ORDER_SQL + " WHERE id = ?", ORDER_ROW_MAPPER, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Order findByIdempotencyKey(String idempotencyKey) {
        List<Order> rows = jdbcTemplate.query(SELECT_ORDER_SQL + " WHERE idempotency_key = ?", ORDER_ROW_MAPPER, idempotencyKey);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> queryStats() {
        Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class);
        Integer createdCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'CREATED'", Integer.class);
        Integer paidCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'PAID'", Integer.class);
        Integer cancelledCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED'", Integer.class);
        Integer refundedCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'REFUNDED'", Integer.class);
        Long paidGmv = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(payable_cents), 0) FROM orders WHERE status = 'PAID'", Long.class);
        Long refundedCents = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(payable_cents), 0) FROM orders WHERE status = 'REFUNDED'", Long.class);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalOrders", total == null ? 0 : total);
        out.put("createdCount", createdCount == null ? 0 : createdCount);
        out.put("paidCount", paidCount == null ? 0 : paidCount);
        out.put("cancelledCount", cancelledCount == null ? 0 : cancelledCount);
        out.put("refundedCount", refundedCount == null ? 0 : refundedCount);
        out.put("paidGmvCents", paidGmv == null ? 0L : paidGmv);
        out.put("refundedCents", refundedCents == null ? 0L : refundedCents);
        return out;
    }

    public List<Map<String, Object>> findEventsByOrderId(long orderId) {
        return jdbcTemplate.query(
                "SELECT id, order_id, event_type, from_status, to_status, note, version, created_at, updated_at FROM order_events WHERE order_id = ? ORDER BY id ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("orderId", rs.getLong("order_id"));
                    m.put("eventType", rs.getString("event_type"));
                    m.put("fromStatus", rs.getString("from_status"));
                    m.put("toStatus", rs.getString("to_status"));
                    m.put("note", rs.getString("note"));
                    m.put("version", rs.getInt("version"));
                    m.put("createdAt", rs.getString("created_at"));
                    m.put("updatedAt", rs.getString("updated_at"));
                    return m;
                },
                orderId
        );
    }

    public List<Map<String, Object>> listOutboxEvents() {
        return jdbcTemplate.query(
                "SELECT id, event_id, aggregate_type, aggregate_id, event_type, payload_json, status, retry_count, published_at, version, created_at, updated_at FROM outbox_events ORDER BY id ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("eventId", rs.getString("event_id"));
                    m.put("aggregateType", rs.getString("aggregate_type"));
                    m.put("aggregateId", rs.getLong("aggregate_id"));
                    m.put("eventType", rs.getString("event_type"));
                    m.put("payloadJson", rs.getString("payload_json"));
                    m.put("status", rs.getString("status"));
                    m.put("retryCount", rs.getInt("retry_count"));
                    m.put("publishedAt", rs.getString("published_at"));
                    m.put("version", rs.getInt("version"));
                    m.put("createdAt", rs.getString("created_at"));
                    m.put("updatedAt", rs.getString("updated_at"));
                    return m;
                }
        );
    }

    public List<Map<String, Object>> findPendingOutboxEvents(int limit) {
        return jdbcTemplate.queryForList(
                "SELECT id, event_id, aggregate_id, event_type, payload_json FROM outbox_events WHERE status = 'PENDING' ORDER BY id ASC LIMIT ?",
                limit
        );
    }

    public void insertOutboxEvent(String eventId, String aggregateType, long aggregateId, String eventType, String payloadJson, String now) {
        jdbcTemplate.update(
                "INSERT INTO outbox_events (event_id, aggregate_type, aggregate_id, event_type, payload_json, status, retry_count, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'PENDING', 0, 0, ?, ?)",
                eventId, aggregateType, aggregateId, eventType, payloadJson, now, now
        );
    }

    public void markOutboxPublished(String eventId, String now) {
        jdbcTemplate.update(
                "UPDATE outbox_events SET status = 'PUBLISHED', published_at = ?, updated_at = ?, version = version + 1 WHERE event_id = ?",
                now, now, eventId
        );
    }

    public void markOutboxRetry(String eventId, String now) {
        jdbcTemplate.update(
                "UPDATE outbox_events SET retry_count = retry_count + 1, updated_at = ?, version = version + 1 WHERE event_id = ?",
                now, eventId
        );
    }

    public List<Map<String, Object>> findInventoryBySku(String sku) {
        return jdbcTemplate.queryForList("SELECT sku, stock, unit_price_cents FROM inventory WHERE sku = ?", sku);
    }

    public List<Map<String, Object>> listInventory() {
        return jdbcTemplate.query(
                "SELECT sku, name, stock, unit_price_cents, version, created_at, updated_at FROM inventory ORDER BY sku ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("sku", rs.getString("sku"));
                    m.put("name", rs.getString("name"));
                    m.put("stock", rs.getInt("stock"));
                    m.put("unitPriceCents", rs.getInt("unit_price_cents"));
                    m.put("version", rs.getInt("version"));
                    m.put("createdAt", rs.getString("created_at"));
                    m.put("updatedAt", rs.getString("updated_at"));
                    return m;
                }
        );
    }

    public List<Map<String, Object>> findCouponByCode(String code) {
        return jdbcTemplate.queryForList(
                "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active FROM coupons WHERE code = ?",
                code
        );
    }

    public List<Map<String, Object>> listCoupons() {
        return jdbcTemplate.query(
                "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at FROM coupons ORDER BY code ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("code", rs.getString("code"));
                    m.put("minSubtotalCents", rs.getInt("min_subtotal_cents"));
                    m.put("discountCents", rs.getInt("discount_cents"));
                    m.put("maxUses", rs.getInt("max_uses"));
                    m.put("usedCount", rs.getInt("used_count"));
                    m.put("active", rs.getInt("active") == 1);
                    m.put("version", rs.getInt("version"));
                    m.put("createdAt", rs.getString("created_at"));
                    m.put("updatedAt", rs.getString("updated_at"));
                    return m;
                }
        );
    }

    public long insertOrder(String customerName, int subtotalCents, int discountPercent, int couponCents, String couponCode, String idempotencyKey, int payableCents, String now) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO orders (customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, idempotency_key, payable_cents, status, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'CREATED', 0, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, customerName);
            ps.setInt(2, subtotalCents);
            ps.setInt(3, discountPercent);
            ps.setInt(4, couponCents);
            ps.setString(5, couponCode);
            ps.setString(6, idempotencyKey);
            ps.setInt(7, payableCents);
            ps.setString(8, now);
            ps.setString(9, now);
            return ps;
        }, keyHolder);
        return keyHolder.getKey() != null ? keyHolder.getKey().longValue() : -1L;
    }

    public int tryDeductStock(String sku, int quantity, String now) {
        return jdbcTemplate.update(
                "UPDATE inventory SET stock = stock - ?, version = version + 1, updated_at = ? WHERE sku = ? AND stock >= ?",
                quantity, now, sku, quantity
        );
    }

    public void insertOrderItem(long orderId, ResolvedOrderItem ri, String now) {
        jdbcTemplate.update(
                "INSERT INTO order_items (order_id, sku, quantity, unit_price_cents, line_total_cents, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?)",
                orderId, ri.sku(), ri.quantity(), ri.unitPriceCents(), ri.lineTotalCents(), now, now
        );
    }

    public int tryIncrementCouponUsage(String couponCode, String now) {
        return jdbcTemplate.update(
                "UPDATE coupons SET used_count = used_count + 1, version = version + 1, updated_at = ? WHERE code = ? AND active = 1 AND used_count < max_uses",
                now, couponCode
        );
    }

    public int markPaid(long id, int expectedVersion, String now) {
        return jdbcTemplate.update(
                "UPDATE orders SET status = 'PAID', paid_at = ?, updated_at = ?, version = version + 1 WHERE id = ? AND version = ? AND status = 'CREATED'",
                now, now, id, expectedVersion
        );
    }

    public int markCancelled(long id, int expectedVersion, String now) {
        return jdbcTemplate.update(
                "UPDATE orders SET status = 'CANCELLED', cancelled_at = ?, updated_at = ?, version = version + 1 WHERE id = ? AND version = ? AND status = 'CREATED'",
                now, now, id, expectedVersion
        );
    }

    public int markRefundedAndRestoreStock(long id, int expectedVersion, String now) {
        int updated = jdbcTemplate.update(
                "UPDATE orders SET status = 'REFUNDED', refunded_at = ?, updated_at = ?, version = version + 1 WHERE id = ? AND version = ? AND status = 'PAID'",
                now, now, id, expectedVersion
        );
        if (updated == 0) {
            return 0;
        }
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
                "SELECT sku, quantity FROM order_items WHERE order_id = ?",
                id
        );
        for (Map<String, Object> item : items) {
            jdbcTemplate.update(
                    "UPDATE inventory SET stock = stock + ?, version = version + 1, updated_at = ? WHERE sku = ?",
                    ((Number) item.get("quantity")).intValue(),
                    now,
                    String.valueOf(item.get("sku"))
            );
        }
        return updated;
    }

    public void insertEvent(long orderId, String eventType, String fromStatus, String toStatus, String note, String now) {
        jdbcTemplate.update(
                "INSERT INTO order_events (order_id, event_type, from_status, to_status, note, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?)",
                orderId, eventType, fromStatus, toStatus, note, now, now
        );
    }
}

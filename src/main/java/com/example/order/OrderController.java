package com.example.order;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final RowMapper<Order> ORDER_ROW_MAPPER = (rs, rowNum) -> new Order(
            rs.getLong("id"),
            rs.getString("customer_name"),
            rs.getInt("subtotal_cents"),
            rs.getInt("discount_percent"),
            rs.getInt("coupon_cents"),
            rs.getString("coupon_code"),
            rs.getInt("payable_cents"),
            rs.getString("status"),
            rs.getInt("version"),
            rs.getString("created_at"),
            rs.getString("paid_at"),
            rs.getString("cancelled_at"),
            rs.getString("refunded_at")
    );

    private static final String SELECT_ORDER_SQL =
            "SELECT id, customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, payable_cents, status, version, created_at, paid_at, cancelled_at, refunded_at FROM orders";

    private final JdbcTemplate jdbcTemplate;

    public OrderController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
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

    @GetMapping
    public List<Order> listOrders() {
        return jdbcTemplate.query(SELECT_ORDER_SQL + " ORDER BY id ASC", ORDER_ROW_MAPPER);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable long id) {
        Order order = findOrder(id);
        if (order == null) {
            return notFound("Order not found: " + id);
        }
        return ResponseEntity.ok(order);
    }

    @GetMapping("/{id}/events")
    public ResponseEntity<?> getOrderEvents(@PathVariable long id) {
        Order order = findOrder(id);
        if (order == null) {
            return notFound("Order not found: " + id);
        }
        List<Map<String, Object>> events = jdbcTemplate.query(
                "SELECT id, order_id, event_type, from_status, to_status, note, created_at FROM order_events WHERE order_id = ? ORDER BY id ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("orderId", rs.getLong("order_id"));
                    m.put("eventType", rs.getString("event_type"));
                    m.put("fromStatus", rs.getString("from_status"));
                    m.put("toStatus", rs.getString("to_status"));
                    m.put("note", rs.getString("note"));
                    m.put("createdAt", rs.getString("created_at"));
                    return m;
                },
                id
        );
        return ResponseEntity.ok(events);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createOrder(@RequestBody(required = false) CreateOrderRequest req) {
        if (req == null) {
            return badRequest("Request body is required");
        }
        if (req.customerName() == null || req.customerName().trim().isEmpty()) {
            return badRequest("customerName must not be blank");
        }
        int discountPercent = req.discountPercent() == null ? -1 : req.discountPercent();
        if (discountPercent < 0 || discountPercent > 100) {
            return badRequest("discountPercent must be between 0 and 100");
        }

        // Optional inventory line items: compute subtotal from authoritative SKU prices and reserve stock
        List<ResolvedItem> resolvedItems = new ArrayList<>();
        int subtotalCents;
        if (req.items() != null && !req.items().isEmpty()) {
            int sum = 0;
            for (CreateOrderRequest.OrderItemRequest item : req.items()) {
                if (item.sku() == null || item.sku().trim().isEmpty() || item.quantity() == null || item.quantity() <= 0) {
                    return badRequest("Each item must have non-blank sku and quantity > 0");
                }
                String sku = item.sku().trim();
                List<Map<String, Object>> skuRows = jdbcTemplate.queryForList(
                        "SELECT sku, stock, unit_price_cents FROM inventory WHERE sku = ?",
                        sku
                );
                if (skuRows.isEmpty()) {
                    return badRequest("Unknown SKU: " + sku);
                }
                int stock = ((Number) skuRows.get(0).get("stock")).intValue();
                int unitPrice = ((Number) skuRows.get(0).get("unit_price_cents")).intValue();
                if (stock < item.quantity()) {
                    return conflict("Insufficient stock for SKU " + sku + ": available=" + stock + ", requested=" + item.quantity());
                }
                int lineTotal = unitPrice * item.quantity();
                sum += lineTotal;
                resolvedItems.add(new ResolvedItem(sku, item.quantity(), unitPrice, lineTotal));
            }
            subtotalCents = sum;
        } else {
            if (req.subtotalCents() == null || req.subtotalCents() < 0) {
                return badRequest("subtotalCents must be >= 0");
            }
            subtotalCents = req.subtotalCents();
        }

        // Optional coupon code validation
        String couponCode = (req.couponCode() == null || req.couponCode().trim().isEmpty())
                ? null
                : req.couponCode().trim().toUpperCase();
        int couponCents;
        if (couponCode != null) {
            List<Map<String, Object>> couponRows = jdbcTemplate.queryForList(
                    "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active FROM coupons WHERE code = ?",
                    couponCode
            );
            if (couponRows.isEmpty()) {
                return badRequest("Unknown couponCode: " + couponCode);
            }
            Map<String, Object> c = couponRows.get(0);
            int active = ((Number) c.get("active")).intValue();
            int minSub = ((Number) c.get("min_subtotal_cents")).intValue();
            int maxUses = ((Number) c.get("max_uses")).intValue();
            int usedCount = ((Number) c.get("used_count")).intValue();
            int discountCents = ((Number) c.get("discount_cents")).intValue();
            if (active != 1) {
                return conflict("Coupon is inactive: " + couponCode);
            }
            if (usedCount >= maxUses) {
                return conflict("Coupon usage limit reached: " + couponCode);
            }
            if (subtotalCents < minSub) {
                return badRequest("Order subtotal " + subtotalCents + " is below coupon minimum " + minSub);
            }
            couponCents = discountCents;
        } else {
            if (req.couponCents() == null || req.couponCents() < 0) {
                return badRequest("couponCents must be >= 0");
            }
            couponCents = req.couponCents();
        }

        String customerName = req.customerName().trim();
        long discounted = Math.round(subtotalCents * (100 - discountPercent) / 100.0);
        int payableCents = (int) Math.max(0L, discounted - couponCents);
        String status = "CREATED";
        String createdAt = Instant.now().toString();

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO orders (customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, payable_cents, status, version, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, customerName);
            ps.setInt(2, subtotalCents);
            ps.setInt(3, discountPercent);
            ps.setInt(4, couponCents);
            ps.setString(5, couponCode);
            ps.setInt(6, payableCents);
            ps.setString(7, status);
            ps.setString(8, createdAt);
            return ps;
        }, keyHolder);

        long orderId = keyHolder.getKey() != null ? keyHolder.getKey().longValue() : -1L;

        // Persist order items and deduct stock
        for (ResolvedItem ri : resolvedItems) {
            jdbcTemplate.update(
                    "INSERT INTO order_items (order_id, sku, quantity, unit_price_cents, line_total_cents) VALUES (?, ?, ?, ?, ?)",
                    orderId, ri.sku(), ri.quantity(), ri.unitPriceCents(), ri.lineTotalCents()
            );
            jdbcTemplate.update(
                    "UPDATE inventory SET stock = stock - ? WHERE sku = ?",
                    ri.quantity(), ri.sku()
            );
        }

        // Increment coupon used_count
        if (couponCode != null) {
            jdbcTemplate.update("UPDATE coupons SET used_count = used_count + 1 WHERE code = ?", couponCode);
        }

        appendEvent(orderId, "CREATED", null, "CREATED", couponCode != null ? "coupon=" + couponCode : "order created", createdAt);

        return ResponseEntity.status(HttpStatus.CREATED).body(findOrder(orderId));
    }

    @PostMapping("/{id}/pay")
    @Transactional
    public ResponseEntity<?> payOrder(@PathVariable long id) {
        Order existing = findOrder(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"CREATED".equals(existing.status())) {
            return conflict("Only CREATED orders can be paid, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        int updated = jdbcTemplate.update(
                "UPDATE orders SET status = 'PAID', paid_at = ?, version = version + 1 WHERE id = ? AND version = ?",
                now, id, existing.version()
        );
        if (updated == 0) {
            return conflict("Concurrent modification detected for order: " + id);
        }
        appendEvent(id, "PAID", "CREATED", "PAID", "payment captured", now);
        return ResponseEntity.ok(findOrder(id));
    }

    @PostMapping("/{id}/cancel")
    @Transactional
    public ResponseEntity<?> cancelOrder(@PathVariable long id) {
        Order existing = findOrder(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"CREATED".equals(existing.status())) {
            return conflict("Only CREATED orders can be cancelled, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        jdbcTemplate.update(
                "UPDATE orders SET status = 'CANCELLED', cancelled_at = ?, version = version + 1 WHERE id = ?",
                now, id
        );
        // NOTE (intentional gate defect #1): Missing inventory stock restoration on cancel!
        // Real gate case CX-04 will catch this as FAIL.
        appendEvent(id, "CANCELLED", "CREATED", "CANCELLED", "order cancelled", now);
        return ResponseEntity.ok(findOrder(id));
    }

    @PostMapping("/{id}/refund")
    @Transactional
    public ResponseEntity<?> refundOrder(@PathVariable long id) {
        Order existing = findOrder(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"PAID".equals(existing.status())) {
            return conflict("Only PAID orders can be refunded, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        jdbcTemplate.update(
                "UPDATE orders SET status = 'REFUNDED', refunded_at = ?, version = version + 1 WHERE id = ?",
                now, id
        );
        // Restore inventory stock for refunded order items
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
                "SELECT sku, quantity FROM order_items WHERE order_id = ?",
                id
        );
        for (Map<String, Object> item : items) {
            jdbcTemplate.update(
                    "UPDATE inventory SET stock = stock + ? WHERE sku = ?",
                    ((Number) item.get("quantity")).intValue(),
                    String.valueOf(item.get("sku"))
            );
        }
        // NOTE (intentional gate defect #2): Missing coupons.used_count rollback on refund!
        // Real gate case CX-06 will catch this as FAIL.
        appendEvent(id, "REFUNDED", "PAID", "REFUNDED", "order refunded", now);
        return ResponseEntity.ok(findOrder(id));
    }

    private Order findOrder(long id) {
        List<Order> rows = jdbcTemplate.query(SELECT_ORDER_SQL + " WHERE id = ?", ORDER_ROW_MAPPER, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void appendEvent(long orderId, String eventType, String fromStatus, String toStatus, String note, String createdAt) {
        jdbcTemplate.update(
                "INSERT INTO order_events (order_id, event_type, from_status, to_status, note, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                orderId, eventType, fromStatus, toStatus, note, createdAt
        );
    }

    private ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", message));
    }

    private ResponseEntity<Map<String, String>> notFound(String message) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", message));
    }

    private ResponseEntity<Map<String, String>> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", message));
    }

    private record ResolvedItem(String sku, int quantity, int unitPriceCents, int lineTotalCents) {
    }
}

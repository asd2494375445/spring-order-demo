package com.example.order;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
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
            rs.getInt("payable_cents"),
            rs.getString("status"),
            rs.getString("created_at")
    );

    private final JdbcTemplate jdbcTemplate;

    public OrderController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping
    public List<Order> listOrders() {
        return jdbcTemplate.query(
                "SELECT id, customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at FROM orders ORDER BY id ASC",
                ORDER_ROW_MAPPER
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable long id) {
        List<Order> rows = jdbcTemplate.query(
                "SELECT id, customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at FROM orders WHERE id = ?",
                ORDER_ROW_MAPPER,
                id
        );
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Order not found: " + id));
        }
        return ResponseEntity.ok(rows.get(0));
    }

    @PostMapping
    public ResponseEntity<?> createOrder(@RequestBody(required = false) CreateOrderRequest req) {
        if (req == null) {
            return badRequest("Request body is required");
        }
        if (req.customerName() == null || req.customerName().trim().isEmpty()) {
            return badRequest("customerName must not be blank");
        }
        if (req.subtotalCents() == null || req.subtotalCents() < 0) {
            return badRequest("subtotalCents must be >= 0");
        }
        if (req.discountPercent() == null || req.discountPercent() < 0 || req.discountPercent() > 100) {
            return badRequest("discountPercent must be between 0 and 100");
        }
        if (req.couponCents() == null || req.couponCents() < 0) {
            return badRequest("couponCents must be >= 0");
        }

        String customerName = req.customerName().trim();
        int subtotalCents = req.subtotalCents();
        int discountPercent = req.discountPercent();
        int couponCents = req.couponCents();

        long discounted = Math.round(subtotalCents * (100 - discountPercent) / 100.0);
        int payableCents = (int) Math.max(0L, discounted - couponCents);
        String status = "CREATED";
        String createdAt = Instant.now().toString();

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO orders (customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, customerName);
            ps.setInt(2, subtotalCents);
            ps.setInt(3, discountPercent);
            ps.setInt(4, couponCents);
            ps.setInt(5, payableCents);
            ps.setString(6, status);
            ps.setString(7, createdAt);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        long id = key != null ? key.longValue() : -1L;

        Order created = new Order(id, customerName, subtotalCents, discountPercent, couponCents, payableCents, status, createdAt);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable long id) {
        List<Order> rows = jdbcTemplate.query(
                "SELECT id, customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at FROM orders WHERE id = ?",
                ORDER_ROW_MAPPER,
                id
        );
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Order not found: " + id));
        }

        Order existing = rows.get(0);
        if (!"CREATED".equals(existing.status())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Only CREATED orders can be cancelled, current status: " + existing.status()));
        }

        jdbcTemplate.update("UPDATE orders SET status = 'CANCELLED' WHERE id = ?", id);
        Order updated = new Order(
                existing.id(),
                existing.customerName(),
                existing.subtotalCents(),
                existing.discountPercent(),
                existing.couponCents(),
                existing.payableCents(),
                "CANCELLED",
                existing.createdAt()
        );
        return ResponseEntity.ok(updated);
    }

    private ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", message));
    }
}

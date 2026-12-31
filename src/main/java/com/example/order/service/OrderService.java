package com.example.order.service;

import com.example.order.model.CreateOrderRequest;
import com.example.order.model.Order;
import com.example.order.model.ResolvedOrderItem;
import com.example.order.repository.OrderRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventPublisher eventPublisher;

    public OrderService(OrderRepository orderRepository, OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventPublisher = eventPublisher;
    }

    public Map<String, Object> stats() {
        return orderRepository.queryStats();
    }

    public List<Order> listOrders() {
        return orderRepository.findAll();
    }

    public List<Map<String, Object>> listInventory() {
        return orderRepository.listInventory();
    }

    public List<Map<String, Object>> listCoupons() {
        return orderRepository.listCoupons();
    }

    public List<Map<String, Object>> listOutboxEvents() {
        return orderRepository.listOutboxEvents();
    }

    public Map<String, Object> relayOutbox() {
        return eventPublisher.relayPending(50);
    }

    public ResponseEntity<?> getOrder(Long id) {
        if (id == null) {
            return badRequest("id is required in JSON body");
        }
        Order order = orderRepository.findById(id);
        return order == null ? notFound("Order not found: " + id) : ResponseEntity.ok(order);
    }

    public ResponseEntity<?> getOrderEvents(Long id) {
        if (id == null) {
            return badRequest("id is required in JSON body");
        }
        if (orderRepository.findById(id) == null) {
            return notFound("Order not found: " + id);
        }
        return ResponseEntity.ok(orderRepository.findEventsByOrderId(id));
    }

    @Transactional
    public ResponseEntity<?> createOrder(CreateOrderRequest req) {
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

        // Idempotency key fast-path: return existing order if already created
        String idempotencyKey = (req.idempotencyKey() == null || req.idempotencyKey().trim().isEmpty())
                ? null
                : req.idempotencyKey().trim();
        if (idempotencyKey != null) {
            Order existing = orderRepository.findByIdempotencyKey(idempotencyKey);
            if (existing != null) {
                return ResponseEntity.ok(existing);
            }
        }

        List<ResolvedOrderItem> resolvedItems = new ArrayList<>();
        int subtotalCents;
        if (req.items() != null && !req.items().isEmpty()) {
            int sum = 0;
            for (CreateOrderRequest.OrderItemRequest item : req.items()) {
                if (item.sku() == null || item.sku().trim().isEmpty() || item.quantity() == null || item.quantity() <= 0) {
                    return badRequest("Each item must have non-blank sku and quantity > 0");
                }
                String sku = item.sku().trim();
                List<Map<String, Object>> skuRows = orderRepository.findInventoryBySku(sku);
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
                resolvedItems.add(new ResolvedOrderItem(sku, item.quantity(), unitPrice, lineTotal));
            }
            subtotalCents = sum;
        } else {
            if (req.subtotalCents() == null || req.subtotalCents() < 0) {
                return badRequest("subtotalCents must be >= 0");
            }
            subtotalCents = req.subtotalCents();
        }

        String couponCode = (req.couponCode() == null || req.couponCode().trim().isEmpty())
                ? null
                : req.couponCode().trim().toUpperCase();
        int couponCents;
        if (couponCode != null) {
            List<Map<String, Object>> couponRows = orderRepository.findCouponByCode(couponCode);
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
        String now = Instant.now().toString();

        long orderId;
        try {
            orderId = orderRepository.insertOrder(customerName, subtotalCents, discountPercent, couponCents, couponCode, idempotencyKey, payableCents, now);
        } catch (DuplicateKeyException dup) {
            // Concurrent duplicate idempotencyKey: roll back and return the winning order
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            if (idempotencyKey != null) {
                Order existing = orderRepository.findByIdempotencyKey(idempotencyKey);
                if (existing != null) {
                    return ResponseEntity.ok(existing);
                }
            }
            return conflict("Duplicate idempotencyKey: " + idempotencyKey);
        }

        for (ResolvedOrderItem ri : resolvedItems) {
            if (orderRepository.tryDeductStock(ri.sku(), ri.quantity(), now) == 0) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return conflict("Concurrent oversell prevented for SKU: " + ri.sku());
            }
            orderRepository.insertOrderItem(orderId, ri, now);
        }
        if (couponCode != null) {
            if (orderRepository.tryIncrementCouponUsage(couponCode, now) == 0) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return conflict("Concurrent coupon limit reached for: " + couponCode);
            }
        }
        recordEvent(orderId, "CREATED", null, "CREATED", couponCode != null ? "coupon=" + couponCode : "order created", now);
        return ResponseEntity.status(HttpStatus.CREATED).body(orderRepository.findById(orderId));
    }

    @Transactional
    public ResponseEntity<?> payOrder(Long id) {
        if (id == null) {
            return badRequest("id is required in JSON body");
        }
        Order existing = orderRepository.findById(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"CREATED".equals(existing.status())) {
            return conflict("Only CREATED orders can be paid, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        if (orderRepository.markPaid(id, existing.version(), now) == 0) {
            return conflict("Concurrent modification detected for order: " + id);
        }
        recordEvent(id, "PAID", "CREATED", "PAID", "payment captured", now);
        return ResponseEntity.ok(orderRepository.findById(id));
    }

    @Transactional
    public ResponseEntity<?> cancelOrder(Long id) {
        if (id == null) {
            return badRequest("id is required in JSON body");
        }
        Order existing = orderRepository.findById(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"CREATED".equals(existing.status())) {
            return conflict("Only CREATED orders can be cancelled, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        if (orderRepository.markCancelled(id, existing.version(), now) == 0) {
            return conflict("Concurrent modification detected for order: " + id);
        }
        // NOTE (intentional gate defect #1): Missing inventory stock restoration on cancel (caught by CX-04)
        recordEvent(id, "CANCELLED", "CREATED", "CANCELLED", "order cancelled", now);
        return ResponseEntity.ok(orderRepository.findById(id));
    }

    @Transactional
    public ResponseEntity<?> refundOrder(Long id) {
        if (id == null) {
            return badRequest("id is required in JSON body");
        }
        Order existing = orderRepository.findById(id);
        if (existing == null) {
            return notFound("Order not found: " + id);
        }
        if (!"PAID".equals(existing.status())) {
            return conflict("Only PAID orders can be refunded, current status: " + existing.status());
        }
        String now = Instant.now().toString();
        if (orderRepository.markRefundedAndRestoreStock(id, existing.version(), now) == 0) {
            return conflict("Concurrent modification detected for order: " + id);
        }
        // NOTE (intentional gate defect #2): Missing coupons.used_count rollback on refund (caught by CX-06)
        recordEvent(id, "REFUNDED", "PAID", "REFUNDED", "order refunded", now);
        return ResponseEntity.ok(orderRepository.findById(id));
    }

    private void recordEvent(long orderId, String eventType, String fromStatus, String toStatus, String note, String now) {
        orderRepository.insertEvent(orderId, eventType, fromStatus, toStatus, note, now);
        String eventId = UUID.randomUUID().toString();
        String payload = eventPublisher.buildPayload(eventId, orderId, eventType, fromStatus, toStatus, note, now);
        orderRepository.insertOutboxEvent(eventId, "ORDER", orderId, eventType, payload, now);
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
}

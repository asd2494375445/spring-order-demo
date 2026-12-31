package com.example.order.model;

import java.util.List;

public record CreateOrderRequest(
        String customerName,
        Integer subtotalCents,
        Integer discountPercent,
        Integer couponCents,
        String couponCode,
        String idempotencyKey,
        List<OrderItemRequest> items
) {
    public record OrderItemRequest(String sku, Integer quantity) {
    }
}

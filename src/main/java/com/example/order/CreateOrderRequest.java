package com.example.order;

import java.util.List;

public record CreateOrderRequest(
        String customerName,
        Integer subtotalCents,
        Integer discountPercent,
        Integer couponCents,
        String couponCode,
        List<OrderItemRequest> items
) {
    public record OrderItemRequest(String sku, Integer quantity) {
    }
}

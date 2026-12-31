package com.example.order;

public record CreateOrderRequest(
        String customerName,
        Integer subtotalCents,
        Integer discountPercent,
        Integer couponCents
) {
}

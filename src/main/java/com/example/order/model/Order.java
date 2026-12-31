package com.example.order.model;

public record Order(
        long id,
        String customerName,
        int subtotalCents,
        int discountPercent,
        int couponCents,
        String couponCode,
        String idempotencyKey,
        int payableCents,
        String status,
        int version,
        String createdAt,
        String updatedAt,
        String paidAt,
        String cancelledAt,
        String refundedAt
) {
}

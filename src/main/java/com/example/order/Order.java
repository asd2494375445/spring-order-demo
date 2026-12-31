package com.example.order;

public record Order(
        long id,
        String customerName,
        int subtotalCents,
        int discountPercent,
        int couponCents,
        String couponCode,
        int payableCents,
        String status,
        int version,
        String createdAt,
        String paidAt,
        String cancelledAt,
        String refundedAt
) {
}

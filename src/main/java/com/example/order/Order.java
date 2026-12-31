package com.example.order;

public record Order(
        long id,
        String customerName,
        int subtotalCents,
        int discountPercent,
        int couponCents,
        int payableCents,
        String status,
        String createdAt
) {
}

package com.example.order.model;

public record ResolvedOrderItem(String sku, int quantity, int unitPriceCents, int lineTotalCents) {
}

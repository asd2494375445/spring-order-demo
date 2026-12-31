package com.example.inventory.model;

public final class InventoryRequests {
    private InventoryRequests() {}

    public record SkuRequest(String sku) {}
    public record StockChangeRequest(String sku, Integer quantity) {}
}

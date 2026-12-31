package com.example.inventory.service;

import com.example.inventory.model.InventoryRequests.SkuRequest;
import com.example.inventory.model.InventoryRequests.StockChangeRequest;
import com.example.inventory.repository.InventoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class InventoryService {

    private final InventoryRepository repository;

    public InventoryService(InventoryRepository repository) {
        this.repository = repository;
    }

    public List<Map<String, Object>> list() {
        return repository.findAll();
    }

    public ResponseEntity<?> get(SkuRequest req) {
        if (req == null || req.sku() == null || req.sku().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "sku is required"));
        }
        Map<String, Object> row = repository.findBySku(req.sku().trim());
        return row == null
                ? ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "SKU not found: " + req.sku()))
                : ResponseEntity.ok(row);
    }

    @Transactional
    public ResponseEntity<?> reserve(StockChangeRequest req) {
        if (req == null || req.sku() == null || req.sku().trim().isEmpty() || req.quantity() == null || req.quantity() <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "sku and positive quantity are required"));
        }
        String sku = req.sku().trim();
        Map<String, Object> row = repository.findBySku(sku);
        if (row == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "SKU not found: " + sku));
        }
        int stock = ((Number) row.get("stock")).intValue();
        int version = ((Number) row.get("version")).intValue();
        if (stock < req.quantity()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Insufficient stock for " + sku));
        }
        if (repository.decrementStock(sku, req.quantity(), version, Instant.now().toString()) == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Concurrent modification on " + sku));
        }
        return ResponseEntity.ok(repository.findBySku(sku));
    }

    @Transactional
    public ResponseEntity<?> restore(StockChangeRequest req) {
        if (req == null || req.sku() == null || req.sku().trim().isEmpty() || req.quantity() == null || req.quantity() <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "sku and positive quantity are required"));
        }
        String sku = req.sku().trim();
        if (repository.findBySku(sku) == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "SKU not found: " + sku));
        }
        repository.incrementStock(sku, req.quantity(), Instant.now().toString());
        return ResponseEntity.ok(repository.findBySku(sku));
    }
}

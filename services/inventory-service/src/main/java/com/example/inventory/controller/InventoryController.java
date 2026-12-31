package com.example.inventory.controller;

import com.example.inventory.model.InventoryRequests.SkuRequest;
import com.example.inventory.model.InventoryRequests.StockChangeRequest;
import com.example.inventory.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @PostMapping("/health")
    public Map<String, String> health(@RequestBody(required = false) Map<String, Object> body) {
        return Map.of("status", "ok", "service", "inventory-service");
    }

    @PostMapping("/list")
    public List<Map<String, Object>> list(@RequestBody(required = false) Map<String, Object> body) {
        return service.list();
    }

    @PostMapping("/get")
    public ResponseEntity<?> get(@RequestBody(required = false) SkuRequest req) {
        return service.get(req);
    }

    @PostMapping("/reserve")
    public ResponseEntity<?> reserve(@RequestBody(required = false) StockChangeRequest req) {
        return service.reserve(req);
    }

    @PostMapping("/restore")
    public ResponseEntity<?> restore(@RequestBody(required = false) StockChangeRequest req) {
        return service.restore(req);
    }
}

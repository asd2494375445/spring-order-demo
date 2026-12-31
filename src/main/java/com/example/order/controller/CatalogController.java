package com.example.order.controller;

import com.example.order.service.OrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class CatalogController {

    private final OrderService orderService;

    public CatalogController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/api/inventory/list")
    public List<Map<String, Object>> listInventory(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.listInventory();
    }

    @PostMapping("/api/coupons/list")
    public List<Map<String, Object>> listCoupons(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.listCoupons();
    }
}

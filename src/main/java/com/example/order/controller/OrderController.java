package com.example.order.controller;

import com.example.order.model.CreateOrderRequest;
import com.example.order.model.Order;
import com.example.order.model.OrderIdRequest;
import com.example.order.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/health")
    public Map<String, String> health(@RequestBody(required = false) Map<String, Object> body) {
        return Map.of("status", "ok");
    }

    @PostMapping("/stats")
    public Map<String, Object> stats(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.stats();
    }

    @PostMapping("/list")
    public List<Order> listOrders(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.listOrders();
    }

    @PostMapping("/get")
    public ResponseEntity<?> getOrder(@RequestBody(required = false) OrderIdRequest req) {
        return orderService.getOrder(req == null ? null : req.id());
    }

    @PostMapping("/events")
    public ResponseEntity<?> getOrderEvents(@RequestBody(required = false) OrderIdRequest req) {
        return orderService.getOrderEvents(req == null ? null : req.id());
    }

    @PostMapping({"/create", ""})
    public ResponseEntity<?> createOrder(@RequestBody(required = false) CreateOrderRequest req) {
        return orderService.createOrder(req);
    }

    @PostMapping("/pay")
    public ResponseEntity<?> payOrder(@RequestBody(required = false) OrderIdRequest req) {
        return orderService.payOrder(req == null ? null : req.id());
    }

    @PostMapping("/cancel")
    public ResponseEntity<?> cancelOrder(@RequestBody(required = false) OrderIdRequest req) {
        return orderService.cancelOrder(req == null ? null : req.id());
    }

    @PostMapping("/refund")
    public ResponseEntity<?> refundOrder(@RequestBody(required = false) OrderIdRequest req) {
        return orderService.refundOrder(req == null ? null : req.id());
    }

    @PostMapping("/outbox")
    public List<Map<String, Object>> listOutbox(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.listOutboxEvents();
    }

    @PostMapping("/outbox/relay")
    public Map<String, Object> relayOutbox(@RequestBody(required = false) Map<String, Object> body) {
        return orderService.relayOutbox();
    }
}

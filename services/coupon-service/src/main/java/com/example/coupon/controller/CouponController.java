package com.example.coupon.controller;

import com.example.coupon.model.CouponRequests.CodeRequest;
import com.example.coupon.model.CouponRequests.RedeemRequest;
import com.example.coupon.service.CouponService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    private final CouponService service;

    public CouponController(CouponService service) {
        this.service = service;
    }

    @PostMapping("/health")
    public Map<String, String> health(@RequestBody(required = false) Map<String, Object> body) {
        return Map.of("status", "ok", "service", "coupon-service");
    }

    @PostMapping("/list")
    public List<Map<String, Object>> list(@RequestBody(required = false) Map<String, Object> body) {
        return service.list();
    }

    @PostMapping("/get")
    public ResponseEntity<?> get(@RequestBody(required = false) CodeRequest req) {
        return service.get(req);
    }

    @PostMapping("/redeem")
    public ResponseEntity<?> redeem(@RequestBody(required = false) RedeemRequest req) {
        return service.redeem(req);
    }

    @PostMapping("/release")
    public ResponseEntity<?> release(@RequestBody(required = false) CodeRequest req) {
        return service.release(req);
    }
}

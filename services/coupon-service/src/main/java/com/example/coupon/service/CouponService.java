package com.example.coupon.service;

import com.example.coupon.model.CouponRequests.CodeRequest;
import com.example.coupon.model.CouponRequests.RedeemRequest;
import com.example.coupon.repository.CouponRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class CouponService {

    private final CouponRepository repository;

    public CouponService(CouponRepository repository) {
        this.repository = repository;
    }

    public List<Map<String, Object>> list() {
        return repository.findAll();
    }

    public ResponseEntity<?> get(CodeRequest req) {
        if (req == null || req.code() == null || req.code().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "code is required"));
        }
        Map<String, Object> row = repository.findByCode(req.code().trim().toUpperCase());
        return row == null
                ? ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Coupon not found: " + req.code()))
                : ResponseEntity.ok(row);
    }

    @Transactional
    public ResponseEntity<?> redeem(RedeemRequest req) {
        if (req == null || req.code() == null || req.code().trim().isEmpty() || req.subtotalCents() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "code and subtotalCents are required"));
        }
        String code = req.code().trim().toUpperCase();
        Map<String, Object> row = repository.findByCode(code);
        if (row == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Coupon not found: " + code));
        }
        if (!(Boolean) row.get("active")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Coupon inactive: " + code));
        }
        int minSub = ((Number) row.get("minSubtotalCents")).intValue();
        int maxUses = ((Number) row.get("maxUses")).intValue();
        int usedCount = ((Number) row.get("usedCount")).intValue();
        int version = ((Number) row.get("version")).intValue();
        if (usedCount >= maxUses) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Coupon exhausted: " + code));
        }
        if (req.subtotalCents() < minSub) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Subtotal below coupon minimum: " + minSub));
        }
        if (repository.incrementUsage(code, version, Instant.now().toString()) == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Concurrent modification on " + code));
        }
        return ResponseEntity.ok(repository.findByCode(code));
    }

    @Transactional
    public ResponseEntity<?> release(CodeRequest req) {
        if (req == null || req.code() == null || req.code().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "code is required"));
        }
        String code = req.code().trim().toUpperCase();
        if (repository.findByCode(code) == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Coupon not found: " + code));
        }
        repository.decrementUsage(code, Instant.now().toString());
        return ResponseEntity.ok(repository.findByCode(code));
    }
}

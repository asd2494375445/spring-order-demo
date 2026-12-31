package com.example.coupon.model;

public final class CouponRequests {
    private CouponRequests() {}

    public record CodeRequest(String code) {}
    public record RedeemRequest(String code, Integer subtotalCents) {}
}

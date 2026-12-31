package com.example.coupon.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CouponRepository {

    private final JdbcTemplate jdbcTemplate;

    public CouponRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAll() {
        return jdbcTemplate.query(
                "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at FROM coupons ORDER BY code ASC",
                this::mapRow
        );
    }

    public Map<String, Object> findByCode(String code) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at FROM coupons WHERE code = ?",
                this::mapRow,
                code
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int incrementUsage(String code, int expectedVersion, String now) {
        return jdbcTemplate.update(
                "UPDATE coupons SET used_count = used_count + 1, version = version + 1, updated_at = ? WHERE code = ? AND version = ?",
                now, code, expectedVersion
        );
    }

    public void decrementUsage(String code, String now) {
        jdbcTemplate.update(
                "UPDATE coupons SET used_count = CASE WHEN used_count > 0 THEN used_count - 1 ELSE 0 END, version = version + 1, updated_at = ? WHERE code = ?",
                now, code
        );
    }

    private Map<String, Object> mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", rs.getString("code"));
        m.put("minSubtotalCents", rs.getInt("min_subtotal_cents"));
        m.put("discountCents", rs.getInt("discount_cents"));
        m.put("maxUses", rs.getInt("max_uses"));
        m.put("usedCount", rs.getInt("used_count"));
        m.put("active", rs.getInt("active") == 1);
        m.put("version", rs.getInt("version"));
        m.put("createdAt", rs.getString("created_at"));
        m.put("updatedAt", rs.getString("updated_at"));
        return m;
    }
}

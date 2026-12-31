package com.example.order;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class CatalogController {

    private final JdbcTemplate jdbcTemplate;

    public CatalogController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/api/inventory")
    public List<Map<String, Object>> listInventory() {
        return jdbcTemplate.query(
                "SELECT sku, name, stock, unit_price_cents FROM inventory ORDER BY sku ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("sku", rs.getString("sku"));
                    m.put("name", rs.getString("name"));
                    m.put("stock", rs.getInt("stock"));
                    m.put("unitPriceCents", rs.getInt("unit_price_cents"));
                    return m;
                }
        );
    }

    @GetMapping("/api/coupons")
    public List<Map<String, Object>> listCoupons() {
        return jdbcTemplate.query(
                "SELECT code, min_subtotal_cents, discount_cents, max_uses, used_count, active FROM coupons ORDER BY code ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("code", rs.getString("code"));
                    m.put("minSubtotalCents", rs.getInt("min_subtotal_cents"));
                    m.put("discountCents", rs.getInt("discount_cents"));
                    m.put("maxUses", rs.getInt("max_uses"));
                    m.put("usedCount", rs.getInt("used_count"));
                    m.put("active", rs.getInt("active") == 1);
                    return m;
                }
        );
    }
}

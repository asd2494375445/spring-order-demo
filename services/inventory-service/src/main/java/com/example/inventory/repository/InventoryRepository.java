package com.example.inventory.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class InventoryRepository {

    private final JdbcTemplate jdbcTemplate;

    public InventoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAll() {
        return jdbcTemplate.query(
                "SELECT sku, name, stock, unit_price_cents, version, created_at, updated_at FROM inventory ORDER BY sku ASC",
                this::mapRow
        );
    }

    public Map<String, Object> findBySku(String sku) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT sku, name, stock, unit_price_cents, version, created_at, updated_at FROM inventory WHERE sku = ?",
                this::mapRow,
                sku
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int decrementStock(String sku, int quantity, int expectedVersion, String now) {
        return jdbcTemplate.update(
                "UPDATE inventory SET stock = stock - ?, version = version + 1, updated_at = ? WHERE sku = ? AND version = ?",
                quantity, now, sku, expectedVersion
        );
    }

    public void incrementStock(String sku, int quantity, String now) {
        jdbcTemplate.update(
                "UPDATE inventory SET stock = stock + ?, version = version + 1, updated_at = ? WHERE sku = ?",
                quantity, now, sku
        );
    }

    private Map<String, Object> mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sku", rs.getString("sku"));
        m.put("name", rs.getString("name"));
        m.put("stock", rs.getInt("stock"));
        m.put("unitPriceCents", rs.getInt("unit_price_cents"));
        m.put("version", rs.getInt("version"));
        m.put("createdAt", rs.getString("created_at"));
        m.put("updatedAt", rs.getString("updated_at"));
        return m;
    }
}

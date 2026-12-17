package com.warehouse.inventory.repository;

import com.warehouse.inventory.model.MonthlyInventoryRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class ReportRepository {
    private static final RowMapper<MonthlyInventoryRow> ROW_MAPPER = (rs, rowNum) -> new MonthlyInventoryRow(
            rs.getLong("product_id"),
            rs.getString("product_code"),
            rs.getString("product_name"),
            rs.getString("specification"),
            rs.getString("unit"),
            rs.getBigDecimal("unit_cost"),
            rs.getBigDecimal("opening_quantity"),
            rs.getBigDecimal("inbound_quantity"),
            rs.getBigDecimal("outbound_quantity")
    );

    private final JdbcTemplate jdbcTemplate;

    public ReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MonthlyInventoryRow> monthlyRows(LocalDateTime monthStart, LocalDateTime monthEnd) {
        Timestamp start = Timestamp.valueOf(monthStart);
        Timestamp end = Timestamp.valueOf(monthEnd);
        // 一次扫描同时算出期初、本期入库、本期出库：
        // opening 统计月初前的 IN-OUT 净额；inbound/outbound 只统计 [monthStart, monthEnd) 内的对应方向。
        return jdbcTemplate.query("""
                SELECT p.id AS product_id, p.code AS product_code, p.name AS product_name,
                       p.specification, p.unit, p.unit_cost,
                       COALESCE(SUM(CASE
                           WHEN m.occurred_at < ? THEN
                               CASE WHEN m.direction = 'IN' THEN m.quantity ELSE -m.quantity END
                           ELSE 0 END), 0) AS opening_quantity,
                       COALESCE(SUM(CASE
                           WHEN m.occurred_at >= ? AND m.occurred_at < ? AND m.direction = 'IN'
                           THEN m.quantity ELSE 0 END), 0) AS inbound_quantity,
                       COALESCE(SUM(CASE
                           WHEN m.occurred_at >= ? AND m.occurred_at < ? AND m.direction = 'OUT'
                           THEN m.quantity ELSE 0 END), 0) AS outbound_quantity
                  FROM products p
                  LEFT JOIN stock_movements m
                    ON m.product_id = p.id AND m.occurred_at < ?
                 WHERE p.active = TRUE
                    OR EXISTS (
                        SELECT 1 FROM stock_movements mx
                         WHERE mx.product_id = p.id AND mx.occurred_at < ?
                    )
                 GROUP BY p.id, p.code, p.name, p.specification, p.unit, p.unit_cost
                 ORDER BY p.code ASC
                """, ROW_MAPPER, start, start, end, start, end, end, end);
    }
}

package com.warehouse.inventory.repository;

import com.warehouse.inventory.common.JdbcSupport;
import com.warehouse.inventory.model.InventoryAlert;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class InventoryAlertRepository {
    private static final String SELECT_COLUMNS = """
            SELECT a.id, a.product_id, p.code AS product_code, p.name AS product_name,
                   p.specification, p.unit, a.current_stock, a.safety_stock,
                   a.shortage_quantity, a.suggested_quantity, a.status,
                   a.created_at, a.updated_at, a.resolved_at
              FROM inventory_alerts a
              JOIN products p ON p.id = a.product_id
            """;

    private static final RowMapper<InventoryAlert> ROW_MAPPER = (rs, rowNum) -> new InventoryAlert(
            rs.getLong("id"),
            rs.getLong("product_id"),
            rs.getString("product_code"),
            rs.getString("product_name"),
            rs.getString("specification"),
            rs.getString("unit"),
            rs.getBigDecimal("current_stock"),
            rs.getBigDecimal("safety_stock"),
            rs.getBigDecimal("shortage_quantity"),
            rs.getBigDecimal("suggested_quantity"),
            rs.getString("status"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime(),
            timestamp(rs.getTimestamp("resolved_at"))
    );

    private final JdbcTemplate jdbcTemplate;

    public InventoryAlertRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<InventoryAlert> findAll() {
        return jdbcTemplate.query(SELECT_COLUMNS + " ORDER BY a.updated_at DESC", ROW_MAPPER);
    }

    public List<InventoryAlert> findOpen() {
        return jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE a.status = 'OPEN' ORDER BY a.shortage_quantity DESC, p.code ASC",
                ROW_MAPPER
        );
    }

    public Optional<InventoryAlert> findByProductId(Long productId) {
        return jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE a.product_id = ?",
                ROW_MAPPER, productId
        ).stream().findFirst();
    }

    public long insert(Long productId, BigDecimal currentStock, BigDecimal safetyStock,
                       BigDecimal shortage, BigDecimal suggested, LocalDateTime now) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO inventory_alerts (
                        product_id, current_stock, safety_stock, shortage_quantity,
                        suggested_quantity, status, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, 'OPEN', ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, productId);
            ps.setBigDecimal(2, currentStock);
            ps.setBigDecimal(3, safetyStock);
            ps.setBigDecimal(4, shortage);
            ps.setBigDecimal(5, suggested);
            ps.setTimestamp(6, Timestamp.valueOf(now));
            ps.setTimestamp(7, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);
        return JdbcSupport.generatedId(keyHolder, "inventory_alert");
    }

    public int refreshOpen(Long productId, BigDecimal currentStock, BigDecimal safetyStock,
                           BigDecimal shortage, BigDecimal suggested, LocalDateTime now) {
        return jdbcTemplate.update("""
                UPDATE inventory_alerts
                   SET current_stock = ?, safety_stock = ?, shortage_quantity = ?,
                       suggested_quantity = ?, updated_at = ?, resolved_at = NULL
                 WHERE product_id = ? AND status = 'OPEN'
                """, currentStock, safetyStock, shortage, suggested, Timestamp.valueOf(now), productId);
    }

    public int reopen(Long productId, BigDecimal currentStock, BigDecimal safetyStock,
                      BigDecimal shortage, BigDecimal suggested, LocalDateTime now) {
        return jdbcTemplate.update("""
                UPDATE inventory_alerts
                   SET current_stock = ?, safety_stock = ?, shortage_quantity = ?,
                       suggested_quantity = ?, status = 'OPEN', created_at = ?,
                       updated_at = ?, resolved_at = NULL
                 WHERE product_id = ? AND status = 'RESOLVED'
                """, currentStock, safetyStock, shortage, suggested, Timestamp.valueOf(now),
                Timestamp.valueOf(now), productId);
    }

    public int resolve(Long productId, BigDecimal currentStock, BigDecimal safetyStock,
                       LocalDateTime now) {
        return jdbcTemplate.update("""
                UPDATE inventory_alerts
                   SET current_stock = ?, safety_stock = ?, shortage_quantity = 0,
                       suggested_quantity = 0, status = 'RESOLVED', updated_at = ?, resolved_at = ?
                 WHERE product_id = ? AND status = 'OPEN'
                """, currentStock, safetyStock, Timestamp.valueOf(now), Timestamp.valueOf(now), productId);
    }

    private static LocalDateTime timestamp(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}

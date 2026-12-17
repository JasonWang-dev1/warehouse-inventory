package com.warehouse.inventory.repository;

import com.warehouse.inventory.common.JdbcSupport;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.StocktakeItem;
import com.warehouse.inventory.model.StocktakeOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class StocktakeRepository {
    private static final String HEADER_COLUMNS = """
            id, order_no, count_date, status, remark, created_by, created_at,
            audited_by, audited_at, cancelled_by, cancelled_at, cancel_reason
            """;

    private static final RowMapper<StocktakeOrder> HEADER_MAPPER = (rs, rowNum) -> new StocktakeOrder(
            rs.getLong("id"),
            rs.getString("order_no"),
            rs.getDate("count_date").toLocalDate(),
            DocumentStatus.valueOf(rs.getString("status")),
            rs.getString("remark"),
            rs.getString("created_by"),
            timestamp(rs.getTimestamp("created_at")),
            rs.getString("audited_by"),
            timestamp(rs.getTimestamp("audited_at")),
            rs.getString("cancelled_by"),
            timestamp(rs.getTimestamp("cancelled_at")),
            rs.getString("cancel_reason")
    );

    private static final RowMapper<StocktakeItem> ITEM_MAPPER = (rs, rowNum) -> new StocktakeItem(
            rs.getLong("id"),
            rs.getLong("stocktake_id"),
            rs.getLong("product_id"),
            rs.getString("product_code"),
            rs.getString("product_name"),
            rs.getString("specification"),
            rs.getString("unit"),
            rs.getBigDecimal("book_quantity"),
            rs.getBigDecimal("actual_quantity"),
            rs.getBigDecimal("difference_quantity")
    );

    private final JdbcTemplate jdbcTemplate;

    public StocktakeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<StocktakeOrder> findAll(DocumentStatus status, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + HEADER_COLUMNS + " FROM stocktake_orders WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND LOWER(order_no) LIKE ?");
            args.add("%" + keyword.trim().toLowerCase(Locale.ROOT) + "%");
        }
        sql.append(" ORDER BY created_at DESC, id DESC");
        return jdbcTemplate.query(sql.toString(), HEADER_MAPPER, args.toArray());
    }

    public Optional<StocktakeOrder> findById(Long id) {
        return queryHeader("SELECT " + HEADER_COLUMNS + " FROM stocktake_orders WHERE id = ?", id);
    }

    public Optional<StocktakeOrder> findByIdForUpdate(Long id) {
        return queryHeader("SELECT " + HEADER_COLUMNS + " FROM stocktake_orders WHERE id = ? FOR UPDATE", id);
    }

    private Optional<StocktakeOrder> queryHeader(String sql, Long id) {
        return jdbcTemplate.query(sql, HEADER_MAPPER, id).stream().findFirst();
    }

    public List<StocktakeItem> findItems(Long stocktakeId) {
        return jdbcTemplate.query("""
                SELECT i.id, i.stocktake_id, i.product_id, p.code AS product_code, p.name AS product_name,
                       p.specification, p.unit, i.book_quantity, i.actual_quantity, i.difference_quantity
                  FROM stocktake_items i
                  JOIN products p ON p.id = i.product_id
                 WHERE i.stocktake_id = ?
                 ORDER BY i.id
                """, ITEM_MAPPER, stocktakeId);
    }

    public long insert(StocktakeOrder order) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO stocktake_orders (
                        order_no, count_date, status, remark, created_by, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, order.orderNo());
            ps.setDate(2, Date.valueOf(order.countDate()));
            ps.setString(3, order.status().name());
            ps.setString(4, order.remark());
            ps.setString(5, order.createdBy());
            ps.setTimestamp(6, Timestamp.valueOf(order.createdAt()));
            return ps;
        }, keyHolder);
        return JdbcSupport.generatedId(keyHolder, "stocktake_order");
    }

    public void insertItem(Long stocktakeId, Long productId, BigDecimal bookQuantity,
                           BigDecimal actualQuantity, BigDecimal differenceQuantity) {
        jdbcTemplate.update("""
                INSERT INTO stocktake_items (
                    stocktake_id, product_id, book_quantity, actual_quantity, difference_quantity
                ) VALUES (?, ?, ?, ?, ?)
                """, stocktakeId, productId, bookQuantity, actualQuantity, differenceQuantity);
    }

    public int updateItemQuantities(Long itemId, BigDecimal bookQuantity,
                                    BigDecimal actualQuantity, BigDecimal differenceQuantity) {
        return jdbcTemplate.update("""
                UPDATE stocktake_items
                   SET book_quantity = ?, actual_quantity = ?, difference_quantity = ?
                 WHERE id = ?
                """, bookQuantity, actualQuantity, differenceQuantity, itemId);
    }

    public int markApproved(Long id, String operator, LocalDateTime auditedAt) {
        // 仅待审核盘点单可变为已审核，防止并发重复校准库存。
        return jdbcTemplate.update("""
                UPDATE stocktake_orders
                   SET status = 'APPROVED', audited_by = ?, audited_at = ?
                 WHERE id = ? AND status = 'DRAFT'
                """, operator, Timestamp.valueOf(auditedAt), id);
    }

    public int markCancelled(Long id, String operator, LocalDateTime cancelledAt, String reason) {
        // 已审核盘点单不允许撤销，因此条件只匹配 DRAFT。
        return jdbcTemplate.update("""
                UPDATE stocktake_orders
                   SET status = 'CANCELLED', cancelled_by = ?, cancelled_at = ?, cancel_reason = ?
                 WHERE id = ? AND status = 'DRAFT'
                """, operator, Timestamp.valueOf(cancelledAt), reason, id);
    }

    public long countByStatus(DocumentStatus status) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stocktake_orders WHERE status = ?",
                Long.class, status.name()
        );
        return count == null ? 0 : count;
    }

    public boolean existsDraftByProductId(Long productId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM stocktake_items i
                  JOIN stocktake_orders o ON o.id = i.stocktake_id
                 WHERE i.product_id = ? AND o.status = 'DRAFT'
                """, Integer.class, productId);
        return count != null && count > 0;
    }

    private static LocalDateTime timestamp(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}

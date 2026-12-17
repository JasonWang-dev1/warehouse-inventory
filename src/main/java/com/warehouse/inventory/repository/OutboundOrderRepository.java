package com.warehouse.inventory.repository;

import com.warehouse.inventory.common.JdbcSupport;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.OutboundOrder;
import com.warehouse.inventory.model.OutboundOrderItem;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class OutboundOrderRepository {
    private static final String HEADER_COLUMNS = """
            id, order_no, recipient, status, remark, created_by, created_at,
            audited_by, audited_at, cancelled_by, cancelled_at, cancel_reason
            """;

    private static final RowMapper<OutboundOrder> HEADER_MAPPER = (rs, rowNum) -> new OutboundOrder(
            rs.getLong("id"),
            rs.getString("order_no"),
            rs.getString("recipient"),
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

    private static final RowMapper<OutboundOrderItem> ITEM_MAPPER = (rs, rowNum) -> new OutboundOrderItem(
            rs.getLong("id"),
            rs.getLong("order_id"),
            rs.getLong("product_id"),
            rs.getString("product_code"),
            rs.getString("product_name"),
            rs.getString("specification"),
            rs.getString("unit"),
            rs.getBigDecimal("quantity"),
            rs.getBigDecimal("unit_price"),
            rs.getBigDecimal("amount"),
            rs.getString("remark")
    );

    private final JdbcTemplate jdbcTemplate;

    public OutboundOrderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<OutboundOrder> findAll(DocumentStatus status, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + HEADER_COLUMNS + " FROM outbound_orders WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append(" AND (LOWER(order_no) LIKE ? OR LOWER(recipient) LIKE ?)");
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY created_at DESC, id DESC");
        return jdbcTemplate.query(sql.toString(), HEADER_MAPPER, args.toArray());
    }

    public Optional<OutboundOrder> findById(Long id) {
        return queryHeader("SELECT " + HEADER_COLUMNS + " FROM outbound_orders WHERE id = ?", id);
    }

    public Optional<OutboundOrder> findByIdForUpdate(Long id) {
        return queryHeader("SELECT " + HEADER_COLUMNS + " FROM outbound_orders WHERE id = ? FOR UPDATE", id);
    }

    private Optional<OutboundOrder> queryHeader(String sql, Long id) {
        return jdbcTemplate.query(sql, HEADER_MAPPER, id).stream().findFirst();
    }

    public List<OutboundOrderItem> findItems(Long orderId) {
        return jdbcTemplate.query("""
                SELECT i.id, i.order_id, i.product_id, p.code AS product_code, p.name AS product_name,
                       p.specification, p.unit, i.quantity, i.unit_price, i.amount, i.remark
                  FROM outbound_order_items i
                  JOIN products p ON p.id = i.product_id
                 WHERE i.order_id = ?
                 ORDER BY i.id
                """, ITEM_MAPPER, orderId);
    }

    public long insert(OutboundOrder order) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO outbound_orders (
                        order_no, recipient, status, remark, created_by, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, order.orderNo());
            ps.setString(2, order.recipient());
            ps.setString(3, order.status().name());
            ps.setString(4, order.remark());
            ps.setString(5, order.createdBy());
            ps.setTimestamp(6, Timestamp.valueOf(order.createdAt()));
            return ps;
        }, keyHolder);
        return JdbcSupport.generatedId(keyHolder, "outbound_order");
    }

    public void insertItem(Long orderId, Long productId, BigDecimal quantity,
                           BigDecimal unitPrice, BigDecimal amount, String remark) {
        jdbcTemplate.update("""
                INSERT INTO outbound_order_items (
                    order_id, product_id, quantity, unit_price, amount, remark
                ) VALUES (?, ?, ?, ?, ?, ?)
                """, orderId, productId, quantity, unitPrice, amount, remark);
    }

    public int markApproved(Long id, String operator, LocalDateTime auditedAt) {
        // 条件更新是并发兜底：只有仍处于 DRAFT 的单据才会返回受影响行数 1。
        return jdbcTemplate.update("""
                UPDATE outbound_orders
                   SET status = 'APPROVED', audited_by = ?, audited_at = ?
                 WHERE id = ? AND status = 'DRAFT'
                """, operator, Timestamp.valueOf(auditedAt), id);
    }

    public int markCancelled(Long id, String operator, LocalDateTime cancelledAt, String reason) {
        // 调用方已在同一事务内完成库存反向变更，本方法只负责写入撤销审计字段。
        return jdbcTemplate.update("""
                UPDATE outbound_orders
                   SET status = 'CANCELLED', cancelled_by = ?, cancelled_at = ?, cancel_reason = ?
                 WHERE id = ? AND status IN ('DRAFT', 'APPROVED')
                """, operator, Timestamp.valueOf(cancelledAt), reason, id);
    }

    public long countByStatus(DocumentStatus status) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbound_orders WHERE status = ?",
                Long.class, status.name()
        );
        return count == null ? 0 : count;
    }

    public boolean existsDraftByProductId(Long productId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM outbound_order_items i
                  JOIN outbound_orders o ON o.id = i.order_id
                 WHERE i.product_id = ? AND o.status = 'DRAFT'
                """, Integer.class, productId);
        return count != null && count > 0;
    }

    private static LocalDateTime timestamp(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}

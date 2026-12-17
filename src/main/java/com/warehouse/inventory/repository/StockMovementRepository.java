package com.warehouse.inventory.repository;

import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.StockMovement;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class StockMovementRepository {
    private static final RowMapper<StockMovement> ROW_MAPPER = (rs, rowNum) -> new StockMovement(
            rs.getLong("id"),
            rs.getLong("product_id"),
            rs.getString("product_code"),
            rs.getString("product_name"),
            rs.getString("unit"),
            MovementType.valueOf(rs.getString("business_type")),
            MovementType.Direction.valueOf(rs.getString("direction")),
            rs.getBigDecimal("quantity"),
            rs.getBigDecimal("before_stock"),
            rs.getBigDecimal("after_stock"),
            rs.getBigDecimal("unit_cost"),
            rs.getBigDecimal("amount"),
            rs.getString("reference_type"),
            rs.getString("reference_no"),
            rs.getTimestamp("occurred_at").toLocalDateTime(),
            rs.getString("remark")
    );

    private final JdbcTemplate jdbcTemplate;

    public StockMovementRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(Long productId, MovementType businessType, BigDecimal quantity,
                       BigDecimal beforeStock, BigDecimal afterStock, BigDecimal unitCost,
                       BigDecimal amount, String referenceType, String referenceNo,
                       LocalDateTime occurredAt, String remark) {
        jdbcTemplate.update("""
                INSERT INTO stock_movements (
                    product_id, business_type, direction, quantity, before_stock, after_stock,
                    unit_cost, amount, reference_type, reference_no, occurred_at, remark
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                productId, businessType.name(), businessType.getDirection().name(), quantity,
                beforeStock, afterStock, unitCost, amount, referenceType, referenceNo,
                Timestamp.valueOf(occurredAt), remark
        );
    }

    public List<StockMovement> search(Long productId, MovementType type,
                                      LocalDateTime fromInclusive, LocalDateTime toExclusive,
                                      int offset, int limit) {
        QueryParts parts = queryParts(productId, type, fromInclusive, toExclusive);
        List<Object> args = new ArrayList<>(parts.args());
        // 列表与总数共用同一组 WHERE 条件，保证分页总数和实际查询结果一致。
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(parts.selectSql() + " ORDER BY m.occurred_at DESC, m.id DESC LIMIT ? OFFSET ?",
                ROW_MAPPER, args.toArray());
    }

    public long count(Long productId, MovementType type,
                      LocalDateTime fromInclusive, LocalDateTime toExclusive) {
        QueryParts parts = queryParts(productId, type, fromInclusive, toExclusive);
        Long total = jdbcTemplate.queryForObject(parts.countSql(), Long.class, parts.args().toArray());
        return total == null ? 0 : total;
    }

    public List<StockMovement> findRecent(int limit) {
        return jdbcTemplate.query("""
                SELECT m.id, m.product_id, p.code AS product_code, p.name AS product_name, p.unit,
                       m.business_type, m.direction, m.quantity, m.before_stock, m.after_stock,
                       m.unit_cost, m.amount, m.reference_type, m.reference_no, m.occurred_at, m.remark
                  FROM stock_movements m
                  JOIN products p ON p.id = m.product_id
                 ORDER BY m.occurred_at DESC, m.id DESC
                 LIMIT ?
                """, ROW_MAPPER, limit);
    }

    private QueryParts queryParts(Long productId, MovementType type,
                                  LocalDateTime fromInclusive, LocalDateTime toExclusive) {
        // 复用同一套动态条件生成列表 SQL、计数 SQL 与参数列表，避免两处筛选口径漂移。
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (productId != null) {
            where.append(" AND m.product_id = ?");
            args.add(productId);
        }
        if (type != null) {
            where.append(" AND m.business_type = ?");
            args.add(type.name());
        }
        if (fromInclusive != null) {
            where.append(" AND m.occurred_at >= ?");
            args.add(Timestamp.valueOf(fromInclusive));
        }
        if (toExclusive != null) {
            where.append(" AND m.occurred_at < ?");
            args.add(Timestamp.valueOf(toExclusive));
        }
        String select = """
                SELECT m.id, m.product_id, p.code AS product_code, p.name AS product_name, p.unit,
                       m.business_type, m.direction, m.quantity, m.before_stock, m.after_stock,
                       m.unit_cost, m.amount, m.reference_type, m.reference_no, m.occurred_at, m.remark
                  FROM stock_movements m
                  JOIN products p ON p.id = m.product_id
                """ + where;
        String count = """
                SELECT COUNT(*)
                  FROM stock_movements m
                """ + where;
        return new QueryParts(select, count, args);
    }

    private record QueryParts(String selectSql, String countSql, List<Object> args) {
    }
}

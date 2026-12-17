package com.warehouse.inventory.repository;

import com.warehouse.inventory.common.JdbcSupport;
import com.warehouse.inventory.model.Product;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class ProductRepository {
    private static final String COLUMNS = """
            id, code, name, specification, unit, safety_stock, current_stock, unit_cost,
            active, created_at, updated_at
            """;

    private static final RowMapper<Product> ROW_MAPPER = (rs, rowNum) -> Product.restore(
            rs.getLong("id"),
            rs.getString("code"),
            rs.getString("name"),
            rs.getString("specification"),
            rs.getString("unit"),
            rs.getBigDecimal("safety_stock"),
            rs.getBigDecimal("current_stock"),
            rs.getBigDecimal("unit_cost"),
            rs.getBoolean("active"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    private final JdbcTemplate jdbcTemplate;

    public ProductRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Product> search(String keyword, Boolean active) {
        // 按非空条件动态拼接 SQL；所有用户输入都通过占位符绑定，防止 SQL 注入。
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM products WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append("""
                     AND (
                        LOWER(code) LIKE ? OR LOWER(name) LIKE ?
                        OR LOWER(specification) LIKE ?
                     )
                    """);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (active != null) {
            sql.append(" AND active = ?");
            args.add(active);
        }
        sql.append(" ORDER BY active DESC, code ASC");
        return jdbcTemplate.query(sql.toString(), ROW_MAPPER, args.toArray());
    }

    public List<Product> findActive() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM products WHERE active = TRUE ORDER BY code ASC",
                ROW_MAPPER
        );
    }

    public Optional<Product> findById(Long id) {
        List<Product> rows = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM products WHERE id = ?",
                ROW_MAPPER, id
        );
        return rows.stream().findFirst();
    }

    public Optional<Product> findByIdForUpdate(Long id) {
        // MySQL InnoDB 行级排他锁；必须在调用方事务中执行，锁到事务提交或回滚后释放。
        List<Product> rows = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM products WHERE id = ? FOR UPDATE",
                ROW_MAPPER, id
        );
        return rows.stream().findFirst();
    }

    public boolean existsByCode(String code, Long excludeId) {
        Integer count;
        if (excludeId == null) {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM products WHERE UPPER(code) = UPPER(?)",
                    Integer.class, code
            );
        } else {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM products WHERE UPPER(code) = UPPER(?) AND id <> ?",
                    Integer.class, code, excludeId
            );
        }
        return count != null && count > 0;
    }

    public long insert(Product product) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO products (
                        code, name, specification, unit, safety_stock, current_stock, unit_cost,
                        active, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, product.getCode());
            ps.setString(2, product.getName());
            ps.setString(3, product.getSpecification());
            ps.setString(4, product.getUnit());
            ps.setBigDecimal(5, product.getSafetyStock());
            ps.setBigDecimal(6, product.getCurrentStock());
            ps.setBigDecimal(7, product.getUnitCost());
            ps.setBoolean(8, product.isActive());
            ps.setTimestamp(9, Timestamp.valueOf(product.getCreatedAt()));
            ps.setTimestamp(10, Timestamp.valueOf(product.getUpdatedAt()));
            return ps;
        }, keyHolder);
        long id = JdbcSupport.generatedId(keyHolder, "product");
        product.assignId(id);
        return id;
    }

    public int updateProfile(Product product) {
        return jdbcTemplate.update("""
                UPDATE products
                   SET code = ?, name = ?, specification = ?, unit = ?, safety_stock = ?,
                       updated_at = CURRENT_TIMESTAMP
                 WHERE id = ?
                """,
                product.getCode(), product.getName(), product.getSpecification(), product.getUnit(),
                product.getSafetyStock(), product.getId()
        );
    }

    public int updateInventory(Product product) {
        return jdbcTemplate.update("""
                UPDATE products
                   SET current_stock = ?, unit_cost = ?, updated_at = CURRENT_TIMESTAMP
                 WHERE id = ?
                """,
                product.getCurrentStock(), product.getUnitCost(), product.getId()
        );
    }

    public int updateActive(Long id, boolean active) {
        return jdbcTemplate.update(
                "UPDATE products SET active = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                active, id
        );
    }

    public BigDecimal findTotalStockValue() {
        BigDecimal value = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(current_stock * unit_cost), 0)
                  FROM products
                 WHERE active = TRUE
                """, BigDecimal.class);
        return value == null ? BigDecimal.ZERO : value;
    }
}

package com.warehouse.inventory.repository;

import com.warehouse.inventory.common.JdbcSupport;
import com.warehouse.inventory.model.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

@Repository
public class AppUserRepository {
    private static final RowMapper<AppUser> ROW_MAPPER = (rs, rowNum) -> new AppUser(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("password_salt"),
            rs.getString("display_name"),
            rs.getString("role"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    private final JdbcTemplate jdbcTemplate;

    public AppUserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AppUser> findByUsername(String username) {
        return jdbcTemplate.query("""
                SELECT id, username, password_hash, password_salt, display_name, role, created_at
                  FROM app_users
                 WHERE username = ?
                """, ROW_MAPPER, username).stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_users WHERE username = ?",
                Integer.class, username
        );
        return count != null && count > 0;
    }

    public long count() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM app_users", Long.class);
        return count == null ? 0 : count;
    }

    public long insert(AppUser user) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO app_users (
                        username, password_hash, password_salt, display_name, role, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, user.username());
            ps.setString(2, user.passwordHash());
            ps.setString(3, user.passwordSalt());
            ps.setString(4, user.displayName());
            ps.setString(5, user.role());
            ps.setTimestamp(6, Timestamp.valueOf(user.createdAt()));
            return ps;
        }, keyHolder);
        return JdbcSupport.generatedId(keyHolder, "app_user");
    }
}

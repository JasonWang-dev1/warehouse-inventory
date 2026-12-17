package com.warehouse.inventory.repository;

import com.warehouse.inventory.model.AppUser;
import com.warehouse.inventory.model.UserSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class UserSessionRepository {
    private static final RowMapper<UserSession> ROW_MAPPER = (rs, rowNum) -> new UserSession(
            rs.getString("token_hash"),
            new AppUser(
                    rs.getLong("user_id"),
                    rs.getString("username"),
                    rs.getString("password_hash"),
                    rs.getString("password_salt"),
                    rs.getString("display_name"),
                    rs.getString("role"),
                    rs.getTimestamp("user_created_at").toLocalDateTime()
            ),
            rs.getTimestamp("expires_at").toLocalDateTime(),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    private final JdbcTemplate jdbcTemplate;

    public UserSessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(String tokenHash, Long userId, LocalDateTime expiresAt, LocalDateTime createdAt) {
        jdbcTemplate.update("""
                INSERT INTO user_sessions (token_hash, user_id, expires_at, created_at)
                VALUES (?, ?, ?, ?)
                """, tokenHash, userId, Timestamp.valueOf(expiresAt), Timestamp.valueOf(createdAt));
    }

    public Optional<UserSession> findValid(String tokenHash, LocalDateTime now) {
        return jdbcTemplate.query("""
                SELECT s.token_hash, s.expires_at, s.created_at,
                       u.id AS user_id, u.username, u.password_hash, u.password_salt,
                       u.display_name, u.role, u.created_at AS user_created_at
                  FROM user_sessions s
                  JOIN app_users u ON u.id = s.user_id
                 WHERE s.token_hash = ? AND s.expires_at > ?
                """, ROW_MAPPER, tokenHash, Timestamp.valueOf(now)).stream().findFirst();
    }

    public int deleteByTokenHash(String tokenHash) {
        return jdbcTemplate.update("DELETE FROM user_sessions WHERE token_hash = ?", tokenHash);
    }

    public int deleteExpired(LocalDateTime now) {
        return jdbcTemplate.update(
                "DELETE FROM user_sessions WHERE expires_at <= ?",
                Timestamp.valueOf(now)
        );
    }
}

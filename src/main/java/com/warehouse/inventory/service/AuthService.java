package com.warehouse.inventory.service;

import com.warehouse.inventory.common.PasswordUtil;
import com.warehouse.inventory.dto.AuthDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.AppUser;
import com.warehouse.inventory.repository.AppUserRepository;
import com.warehouse.inventory.repository.UserSessionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9_]{3,30}$");
    private static final int SESSION_DAYS = 7;
    private static final String DUMMY_SALT = Base64.getEncoder()
            .encodeToString("warehouse-dummy!".getBytes(StandardCharsets.UTF_8));
    private static final String DUMMY_HASH = PasswordUtil.hashPassword("invalid-password", DUMMY_SALT);

    private final AppUserRepository userRepository;
    private final UserSessionRepository sessionRepository;

    public AuthService(AppUserRepository userRepository, UserSessionRepository sessionRepository) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        if (request == null) {
            throw new BusinessException("注册信息不能为空");
        }
        String username = normalizeUsername(request.username());
        validateUsername(username);
        validatePassword(request.password(), "密码");
        if (!request.password().equals(request.confirmPassword())) {
            throw new BusinessException("两次输入的密码不一致");
        }
        String displayName = normalizeDisplayName(request.displayName(), username);
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("用户名已存在", HttpStatus.CONFLICT);
        }
        AppUser user;
        try {
            user = createUser(username, request.password(), displayName, "OPERATOR");
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("用户名已存在", HttpStatus.CONFLICT);
        }
        return createSession(user);
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new BusinessException("请输入用户名和密码");
        }
        String username = normalizeUsername(request.username());
        AppUser user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            PasswordUtil.matches(request.password(), DUMMY_SALT, DUMMY_HASH);
            throw new BusinessException("用户名或密码错误", HttpStatus.UNAUTHORIZED);
        }
        if (!PasswordUtil.matches(request.password(), user.passwordSalt(), user.passwordHash())) {
            throw new BusinessException("用户名或密码错误", HttpStatus.UNAUTHORIZED);
        }
        sessionRepository.deleteExpired(LocalDateTime.now());
        return createSession(user);
    }

    @Transactional(readOnly = true)
    public Optional<AuthDtos.UserView> authenticate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String tokenHash = PasswordUtil.sha256Hex(rawToken);
        return sessionRepository.findValid(tokenHash, LocalDateTime.now())
                .map(session -> AuthDtos.UserView.from(session.user()));
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            sessionRepository.deleteByTokenHash(PasswordUtil.sha256Hex(rawToken));
        }
    }

    @Transactional
    public void ensureDemoAccount() {
        if (userRepository.count() > 0) {
            return;
        }
        try {
            createUser("admin", "admin123", "仓库管理员", "ADMIN");
        } catch (DataIntegrityViolationException ignored) {
            // 多实例同时启动时由唯一索引保证只创建一个演示账号。
        }
    }

    private AppUser createUser(String username, String rawPassword, String displayName, String role) {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword(rawPassword, salt);
        LocalDateTime now = LocalDateTime.now();
        AppUser candidate = new AppUser(null, username, hash, salt, displayName, role, now);
        long id = userRepository.insert(candidate);
        return new AppUser(id, username, hash, salt, displayName, role, now);
    }

    private AuthDtos.AuthResponse createSession(AppUser user) {
        String rawToken = PasswordUtil.generateSessionToken();
        String tokenHash = PasswordUtil.sha256Hex(rawToken);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusDays(SESSION_DAYS);
        sessionRepository.insert(tokenHash, user.id(), expiresAt, now);
        return new AuthDtos.AuthResponse(rawToken, expiresAt, AuthDtos.UserView.from(user));
    }

    private String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new BusinessException("用户名不能为空");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private void validateUsername(String username) {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new BusinessException("用户名需为 3-30 位字母、数字或下划线");
        }
    }

    private void validatePassword(String password, String label) {
        if (password == null || password.length() < 6 || password.length() > 64) {
            throw new BusinessException(label + "长度需为 6-64 位");
        }
    }

    private String normalizeDisplayName(String displayName, String username) {
        if (displayName == null || displayName.isBlank()) {
            return username;
        }
        String normalized = displayName.trim();
        if (normalized.length() > 60) {
            throw new BusinessException("显示名称不能超过 60 个字符");
        }
        return normalized;
    }
}

package com.warehouse.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.inventory.common.PasswordUtil;
import com.warehouse.inventory.dto.AuthDtos;
import com.warehouse.inventory.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTestSupport {
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerHashesPasswordAndCreatesPersistentSession() {
        AuthDtos.AuthResponse response = authService.register(new AuthDtos.RegisterRequest(
                "Warehouse_User", "secret123", "secret123", "测试仓管"
        ));

        assertEquals("warehouse_user", response.user().username());
        assertEquals("测试仓管", response.user().displayName());
        assertEquals("OPERATOR", response.user().role());
        assertNotNull(response.token());
        assertTrue(response.expiresAt().isAfter(LocalDateTime.now().plusDays(6)));

        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT password_hash, password_salt, display_name, role
                  FROM app_users
                 WHERE username = 'warehouse_user'
                """);
        String hash = String.valueOf(row.get("password_hash"));
        String salt = String.valueOf(row.get("password_salt"));
        assertNotEquals("secret123", hash);
        assertFalse(salt.isBlank());
        assertTrue(PasswordUtil.matches("secret123", salt, hash));
        assertEquals("测试仓管", row.get("display_name"));
        assertEquals("OPERATOR", row.get("role"));

        String storedTokenHash = jdbcTemplate.queryForObject(
                "SELECT token_hash FROM user_sessions", String.class
        );
        assertEquals(PasswordUtil.sha256Hex(response.token()), storedTokenHash);
        assertNotEquals(response.token(), storedTokenHash);
        assertEquals("测试仓管", authService.authenticate(response.token()).orElseThrow().displayName());
    }

    @Test
    void loginMeAndLogoutFlowThroughProtectedApi() throws Exception {
        authService.register(new AuthDtos.RegisterRequest(
                "api_user", "secret123", "secret123", "接口用户"
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"API_USER","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"API_USER","password":"secret123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.username").value("api_user"))
                .andReturn();
        JsonNode loginBody = objectMapper.readTree(
                loginResult.getResponse().getContentAsString(StandardCharsets.UTF_8)
        );
        String token = loginBody.path("data").path("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("接口用户"));

        mockMvc.perform(get("/api/dashboard")
                        .header("X-Session-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("已退出登录"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("登录已过期，请重新登录"));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void registrationValidatesInputAndUsernameUniqueness() throws Exception {
        authService.register(new AuthDtos.RegisterRequest(
                "unique_user", "secret123", "secret123", null
        ));

        BusinessException duplicate = assertThrows(BusinessException.class, () -> authService.register(
                new AuthDtos.RegisterRequest("UNIQUE_USER", "secret456", "secret456", "另一个用户")
        ));
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatus());
        assertEquals("unique_user", authService.authenticate(
                authService.login(new AuthDtos.LoginRequest("UNIQUE_USER", "secret123")).token()
        ).orElseThrow().username());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"new_user",
                                  "password":"secret123",
                                  "confirmPassword":"different",
                                  "displayName":"新用户"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("两次输入的密码不一致"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"new_user",
                                  "password":"123",
                                  "confirmPassword":"123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("密码长度")));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"a!",
                                  "password":"secret123",
                                  "confirmPassword":"secret123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("用户名需为")));
    }

    @Test
    void demoAccountBootstrapIsIdempotentAndCanLogin() {
        authService.ensureDemoAccount();
        authService.ensureDemoAccount();
        Long users = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM app_users", Long.class);
        assertEquals(1L, users);

        AuthDtos.AuthResponse response = authService.login(
                new AuthDtos.LoginRequest("admin", "admin123")
        );
        assertEquals("仓库管理员", response.user().displayName());
        assertEquals("ADMIN", response.user().role());
    }

    @Test
    void passwordUtilitiesUseRandomSaltAndConstantTimeComparison() {
        String saltA = PasswordUtil.generateSalt();
        String saltB = PasswordUtil.generateSalt();
        assertNotEquals(saltA, saltB);

        String hashA = PasswordUtil.hashPassword("secret123", saltA);
        String hashB = PasswordUtil.hashPassword("secret123", saltB);
        assertNotEquals(hashA, hashB);
        assertTrue(PasswordUtil.matches("secret123", saltA, hashA));
        assertFalse(PasswordUtil.matches("wrong-password", saltA, hashA));
        assertFalse(PasswordUtil.matches("secret123", "not-valid-base64!", hashA));
        assertFalse(PasswordUtil.matches(null, saltA, hashA));

        String token = PasswordUtil.generateSessionToken();
        assertTrue(token.length() >= 40);
        assertEquals(64, PasswordUtil.sha256Hex(token).length());
    }
}

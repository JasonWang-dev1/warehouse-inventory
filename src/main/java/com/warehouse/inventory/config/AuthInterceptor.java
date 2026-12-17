package com.warehouse.inventory.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.inventory.common.AuthTokenUtils;
import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.AuthDtos;
import com.warehouse.inventory.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    public static final String CURRENT_USER_ATTRIBUTE = "currentUser";
    public static final String SESSION_TOKEN_ATTRIBUTE = "sessionToken";

    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(AuthService authService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = AuthTokenUtils.resolve(request);
        Optional<AuthDtos.UserView> currentUser = authService.authenticate(token);
        if (currentUser.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(), Result.fail("登录已过期，请重新登录"));
            return false;
        }
        request.setAttribute(CURRENT_USER_ATTRIBUTE, currentUser.get());
        request.setAttribute(SESSION_TOKEN_ATTRIBUTE, token);
        return true;
    }
}

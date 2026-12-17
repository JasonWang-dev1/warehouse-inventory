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
        // 放行浏览器跨域预检请求；正式接口仍必须通过下方令牌校验。
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // 服务层只接收原始令牌，并在内部转换为摘要查询会话，避免数据库中出现可直接使用的令牌。
        String token = AuthTokenUtils.resolve(request);
        Optional<AuthDtos.UserView> currentUser = authService.authenticate(token);
        if (currentUser.isEmpty()) {
            // 在进入 Controller 前直接返回统一 401 JSON，业务接口无需重复判断登录状态。
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(), Result.fail("登录已过期，请重新登录"));
            return false;
        }
        // 将当前用户和令牌放入请求上下文，供 /me 与 logout 接口直接读取。
        request.setAttribute(CURRENT_USER_ATTRIBUTE, currentUser.get());
        request.setAttribute(SESSION_TOKEN_ATTRIBUTE, token);
        return true;
    }
}

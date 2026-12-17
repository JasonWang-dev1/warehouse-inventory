package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.config.AuthInterceptor;
import com.warehouse.inventory.dto.AuthDtos;
import com.warehouse.inventory.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return Result.ok("注册成功", authService.register(request));
    }

    @PostMapping("/login")
    public Result<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return Result.ok("登录成功", authService.login(request));
    }

    @GetMapping("/me")
    public Result<AuthDtos.UserView> me(
            @RequestAttribute(AuthInterceptor.CURRENT_USER_ATTRIBUTE) AuthDtos.UserView currentUser) {
        return Result.ok(currentUser);
    }

    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestAttribute(AuthInterceptor.SESSION_TOKEN_ATTRIBUTE) String token) {
        authService.logout(token);
        return Result.ok("已退出登录");
    }
}

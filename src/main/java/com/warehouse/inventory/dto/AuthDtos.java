package com.warehouse.inventory.dto;

import com.warehouse.inventory.model.AppUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空")
            @Pattern(regexp = "^[A-Za-z0-9_]{3,30}$", message = "用户名需为 3-30 位字母、数字或下划线")
            String username,
            @NotBlank(message = "密码不能为空")
            @Size(min = 6, max = 64, message = "密码长度需为 6-64 位")
            String password,
            @NotBlank(message = "请再次输入密码")
            String confirmPassword,
            @Size(max = 60, message = "显示名称不能超过 60 个字符")
            String displayName
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空")
            String username,
            @NotBlank(message = "密码不能为空")
            String password
    ) {
    }

    public record UserView(
            Long id,
            String username,
            String displayName,
            String role,
            LocalDateTime createdAt
    ) {
        public static UserView from(AppUser user) {
            return new UserView(
                    user.id(), user.username(), user.displayName(), user.role(), user.createdAt()
            );
        }
    }

    public record AuthResponse(
            String token,
            LocalDateTime expiresAt,
            UserView user
    ) {
    }
}

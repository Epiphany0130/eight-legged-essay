package com.bagu.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {
    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空")
            @Size(min = 3, max = 32, message = "用户名长度需在 3-32 位之间")
            String username,
            @NotBlank(message = "密码不能为空")
            @Size(min = 6, max = 64, message = "密码长度需在 6-64 位之间")
            String password,
            @NotBlank(message = "邀请码不能为空")
            String inviteCode
    ) {}

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空")
            String username,
            @NotBlank(message = "密码不能为空")
            String password
    ) {}

    public record UserInfo(Long id, String username, String role) {}

    public record AuthResponse(String token, UserInfo user) {}
}

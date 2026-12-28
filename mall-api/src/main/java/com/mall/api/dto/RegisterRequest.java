package com.mall.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "用户名不能为空") @Size(min = 3, max = 30, message = "用户名长度 3-30") String username,
        @NotBlank(message = "密码不能为空") @Size(min = 6, max = 32, message = "密码长度 6-32") String password,
        String nickname,
        String phone
) {
}

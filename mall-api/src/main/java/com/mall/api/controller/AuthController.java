package com.mall.api.controller;

import com.mall.api.dto.LoginRequest;
import com.mall.api.dto.RegisterRequest;
import com.mall.api.security.LoginUser;
import com.mall.api.service.AuthService;
import com.mall.api.vo.AuthResult;
import com.mall.api.vo.UserVO;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public R<UserVO> register(@Valid @RequestBody RegisterRequest req) {
        return R.ok(authService.register(req));
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public R<AuthResult> login(@Valid @RequestBody LoginRequest req) {
        return R.ok(authService.login(req));
    }

    @Operation(summary = "当前用户")
    @GetMapping("/me")
    public R<UserVO> me() {
        return R.ok(authService.me(LoginUser.currentUserId()));
    }
}

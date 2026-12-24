package com.example.controller;

import com.example.dto.AuthResponse;
import com.example.dto.LoginRequest;
import com.example.dto.PasswordRequest;
import com.example.dto.ProfileResponse;
import com.example.dto.RegisterRequest;
import com.example.dto.UpdateProfileRequest;
import com.example.security.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 账号认证接口：注册、登录、退出、当前用户信息、个人资料与修改密码。
 */
@Tag(name = "账号认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    /** 注入认证服务 */
    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    /** 注册新账号（STUDENT / WORKER），成功后自动登录并返回令牌 */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "注册账号（角色二选一：STUDENT / WORKER），注册成功自动登录返回令牌")
    AuthResponse register(@Valid @RequestBody RegisterRequest input) {
        return auth.register(input);
    }

    /** 使用用户名和密码登录 */
    @PostMapping("/login")
    @Operation(summary = "登录：用户名 + 密码，返回令牌")
    AuthResponse login(@Valid @RequestBody LoginRequest input) {
        return auth.login(input);
    }

    /** 退出登录：传入的 Authorization 令牌会被置为失效 */
    @PostMapping("/logout")
    @Operation(summary = "退出登录（使当前令牌失效）")
    Map<String, Object> logout(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        auth.logout(token);
        return Map.of("status", 200, "message", "已退出登录");
    }

    /** 返回当前登录用户信息；未登录时由解析器拦截 */
    @GetMapping("/me")
    @Operation(summary = "当前登录用户信息")
    AuthService.Actor me(@Parameter(hidden = true) AuthService.Actor actor) {
        return actor;
    }

    /** 个人中心：修改显示名，维修员可同时更新擅长类别 */
    @PutMapping("/profile")
    @Operation(summary = "个人中心：修改显示名（维修员可同时更新擅长类别）")
    ProfileResponse updateProfile(@Parameter(hidden = true) AuthService.Actor actor,
                                  @Valid @RequestBody UpdateProfileRequest input) {
        return auth.updateProfile(actor, input);
    }

    /** 修改密码：校验原密码，成功后该用户全部会话失效，需要重新登录 */
    @PostMapping("/password")
    @Operation(summary = "修改密码（校验原密码，成功后全部会话失效需重新登录）")
    Map<String, Object> changePassword(@Parameter(hidden = true) AuthService.Actor actor,
                                       @Valid @RequestBody PasswordRequest input) {
        return auth.changePassword(actor, input);
    }
}

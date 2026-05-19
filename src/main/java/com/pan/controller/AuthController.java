package com.pan.controller;

import com.pan.common.Result;
import com.pan.dto.request.LoginRequest;
import com.pan.dto.request.RegisterRequest;
import com.pan.dto.response.LoginResponse;
import com.pan.dto.response.RegisterResponse;
import com.pan.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "认证模块", description = "用户注册、登录、登出相关接口")
public class AuthController {

    private final AuthService authService;

    @Value("${pan.jwt.refresh-token-validity:604800000}")
    private long refreshTokenValidity;

    /**
     * 设置RefreshToken到HttpOnly Cookie
     */
    private void setRefreshTokenCookie(HttpServletResponse response, String refreshToken) {
        Cookie cookie = new Cookie("refreshToken", refreshToken);
        cookie.setHttpOnly(true);  // 防止XSS攻击
        cookie.setSecure(false);   // 生产环境应设置为true（需要HTTPS）
        cookie.setPath("/");       // 所有路径都可访问
        cookie.setMaxAge((int) (refreshTokenValidity / 1000));  // 有效期（秒）
        response.addCookie(cookie);
    }

    /**
     * 清除RefreshToken Cookie
     */
    private void clearRefreshTokenCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie("refreshToken", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(0);  // 立即过期
        response.addCookie(cookie);
    }

    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "注册新用户")
    public Result<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        // 从Cookie中获取设备ID
        String deviceId = getDeviceIdFromCookie(httpRequest);
        return Result.success(authService.register(request, deviceId));
    }
    
    /**
     * 从Cookie中获取设备ID
     */
    private String getDeviceIdFromCookie(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("device_id".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "用户名密码登录，返回JWT令牌")
    public Result<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response) {
        LoginResponse loginResponse = authService.login(request);
        // 将RefreshToken设置到HttpOnly Cookie
        setRefreshTokenCookie(response, loginResponse.getRefreshToken());
        return Result.success(loginResponse);
    }

    @PostMapping("/logout")
    @Operation(summary = "用户登出", description = "使当前Token失效")
    public Result<Void> logout(
            @Parameter(description = "JWT Token", required = false) 
            @RequestHeader(value = "Authorization", required = false) String token,
            HttpServletResponse response) {
        authService.logout(token);
        // 清除RefreshToken Cookie
        clearRefreshTokenCookie(response);
        return Result.success();
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新Token", description = "使用RefreshToken获取新的AccessToken")
    public Result<LoginResponse> refresh(
            HttpServletRequest request,
            HttpServletResponse response) {
        // 从Cookie中获取RefreshToken
        String refreshToken = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("refreshToken".equals(cookie.getName())) {
                    refreshToken = cookie.getValue();
                    break;
                }
            }
        }
        
        if (refreshToken == null || refreshToken.isEmpty()) {
            return Result.error(401, "RefreshToken不存在，请重新登录");
        }
        
        // 调用服务层刷新token（实现单次使用轮换）
        LoginResponse loginResponse = authService.refreshToken(refreshToken);
        
        // 设置新的RefreshToken到Cookie（轮换机制）
        setRefreshTokenCookie(response, loginResponse.getRefreshToken());
        
        return Result.success(loginResponse);
    }
}

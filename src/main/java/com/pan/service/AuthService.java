package com.pan.service;

import com.pan.dto.request.LoginRequest;
import com.pan.dto.request.RefreshTokenRequest;
import com.pan.dto.request.RegisterRequest;
import com.pan.dto.response.LoginResponse;
import com.pan.dto.response.RegisterResponse;

public interface AuthService {

    /**
     * 用户注册
     * @param request 注册请求
     * @param deviceId 设备ID（从Cookie中获取，用于设备注册限制）
     */
    RegisterResponse register(RegisterRequest request, String deviceId);

    /**
     * 用户登录
     */
    LoginResponse login(LoginRequest request);

    /**
     * 用户登出
     */
    void logout(String token);

    /**
     * 刷新Token
     */
    LoginResponse refreshToken(String refreshToken);
}

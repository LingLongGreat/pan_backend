package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.LoginRequest;
import com.pan.dto.request.RefreshTokenRequest;
import com.pan.dto.request.RegisterRequest;
import com.pan.dto.response.LoginResponse;
import com.pan.dto.response.RegisterResponse;
import com.pan.entity.User;
import com.pan.repository.UserRepository;
import com.pan.security.CustomUserDetails;
import com.pan.security.JwtTokenProvider;
import com.pan.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";
    
    // 设备注册限制：每个设备每天最多注册1次
    private static final String REGISTER_DEVICE_LIMIT_PREFIX = "register:device_limit:";
    private static final int REGISTER_DEVICE_LIMIT_SECONDS = 86400; // 24小时

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request, String deviceId) {
        // 检查用户名是否已存在
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException(ErrorCode.USERNAME_EXIST);
        }

        // 检查邮箱是否已被使用
        if (request.getEmail() != null && !request.getEmail().isEmpty()) {
            if (userRepository.existsByEmail(request.getEmail())) {
                throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
            }
        }
        
        // 设备注册限制检查（在注册成功后才计数）
        if (deviceId != null && !deviceId.isEmpty()) {
            checkDeviceRegisterLimit(deviceId);
        }

        // 创建用户
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setNickname(request.getUsername());
        user.setStorageUsed(0L);
        user.setStorageLimit(Constants.DEFAULT_STORAGE_LIMIT);
        user.setStatus(Constants.STATUS_NORMAL);
        user.setLastLoginTime(LocalDateTime.now());

        user = userRepository.save(user);
        log.info("用户注册成功: {}", user.getUsername());
        
        // 注册成功后，记录设备注册限制
        if (deviceId != null && !deviceId.isEmpty()) {
            recordDeviceRegisterLimit(deviceId);
            log.info("设备注册限制已记录: deviceId={}", deviceId);
        }

        return RegisterResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .build();
    }
    
    /**
     * 检查设备注册限制
     * @param deviceId 设备ID
     */
    private void checkDeviceRegisterLimit(String deviceId) {
        String key = REGISTER_DEVICE_LIMIT_PREFIX + deviceId;
        // 使用 StringRedisTemplate 确保命令正常工作
        Boolean exists = stringRedisTemplate.hasKey(key);
        if (Boolean.TRUE.equals(exists)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), 
                "该设备今天已注册过账号，每个设备每天最多注册1次（请24小时后再试或使用其他设备）");
        }
    }
    
    /**
     * 记录设备注册限制
     * @param deviceId 设备ID
     */
    private void recordDeviceRegisterLimit(String deviceId) {
        String key = REGISTER_DEVICE_LIMIT_PREFIX + deviceId;
        // 使用 StringRedisTemplate 确保 INCR/SET 命令正常工作
        stringRedisTemplate.opsForValue().set(key, "1", REGISTER_DEVICE_LIMIT_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        // 验证用户
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

        // 检查账号状态
        if (userDetails.getStatus() != Constants.STATUS_NORMAL) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }

        // 生成Token
        String accessToken = jwtTokenProvider.generateAccessToken(userDetails.getUsername());
        String refreshToken = jwtTokenProvider.generateRefreshToken(userDetails.getUsername());

        // 更新最后登录时间
        User user = userRepository.findById(userDetails.getId()).orElseThrow();
        user.setLastLoginTime(LocalDateTime.now());
        userRepository.save(user);

        // 将RefreshToken存入Redis
        redisTemplate.opsForValue().set(
                "refresh_token:" + userDetails.getId(),
                refreshToken,
                jwtTokenProvider.getRefreshTokenValidity(),
                TimeUnit.MILLISECONDS
        );

        log.info("用户登录成功: {}", userDetails.getUsername());

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(jwtTokenProvider.getAccessTokenValidity() / 1000)
                .user(LoginResponse.UserInfo.builder()
                        .id(userDetails.getId())
                        .username(userDetails.getUsername())
                        .nickname(user.getNickname())
                        .avatar(user.getAvatar())
                        .build())
                .build();
    }

    @Override
    public void logout(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        String username = null;
        try {
            if (token != null) {
                username = jwtTokenProvider.getUsernameFromToken(token);
            }
        } catch (Exception e) {
            log.error("解析token失败: {}", e.getMessage());
        }

        // 无论解析成功与否，都尝试清理（黑名单和refreshToken）
        if (token != null) {
            String finalUsername = username;
            try {
                // 将AccessToken加入黑名单
                redisTemplate.opsForValue().set(
                        TOKEN_BLACKLIST_PREFIX + token,
                        finalUsername,
                        jwtTokenProvider.getAccessTokenValidity(),
                        TimeUnit.MILLISECONDS
                );
            } catch (Exception e) {
                log.error("AccessToken加入黑名单失败: {}", e.getMessage());
            }
        }

        if (username != null) {
            User user = userRepository.findByUsername(username).orElse(null);
            if (user != null) {
                redisTemplate.delete("refresh_token:" + user.getId());
                log.info("用户登出，删除RefreshToken: {}", username);
            }
        }
    }

    @Override
    public LoginResponse refreshToken(String refreshToken) {
        // 验证Token签名
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }

        String username = jwtTokenProvider.getUsernameFromToken(refreshToken);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 检查账号状态
        if (user.getStatus() != Constants.STATUS_NORMAL) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }

        // 【单次使用轮换机制】校验Redis中存储的RefreshToken是否匹配
        String storedToken = (String) redisTemplate.opsForValue().get("refresh_token:" + user.getId());
        if (storedToken == null || !storedToken.equals(refreshToken)) {
            // 如果不匹配，说明该refreshToken已被使用过（重放攻击），立即删除所有相关token
            redisTemplate.delete("refresh_token:" + user.getId());
            log.warn("检测到RefreshToken重放攻击，用户: {}", username);
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }

        // 生成新的Token对
        String newAccessToken = jwtTokenProvider.generateAccessToken(username);
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(username);

        // 【关键】先删除旧的RefreshToken，再设置新的（实现单次使用）
        redisTemplate.delete("refresh_token:" + user.getId());
        
        // 将新RefreshToken存入Redis
        redisTemplate.opsForValue().set(
                "refresh_token:" + user.getId(),
                newRefreshToken,
                jwtTokenProvider.getRefreshTokenValidity(),
                TimeUnit.MILLISECONDS
        );

        log.info("用户刷新Token成功: {}", username);

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .expiresIn(jwtTokenProvider.getAccessTokenValidity() / 1000)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .nickname(user.getNickname())
                        .avatar(user.getAvatar())
                        .build())
                .build();
    }
}

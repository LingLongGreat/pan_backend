package com.pan.config;

import com.pan.common.BusinessException;
import com.pan.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.concurrent.TimeUnit;

/**
 * 请求限流拦截器
 * 基于IP和URI进行限流，防止恶意请求和DDoS攻击
 * 
 * 限流策略：
 * 1. 注册接口：IP短窗口限流 - 5分钟内最多5次请求（防暴力调用）
 *    注意：设备注册限制在Service层处理（注册成功后才计数）
 * 2. 登录接口：每分钟5次（防止暴力破解密码）
 * 3. 分享接口：每分钟30次（防止分享链接被滥用）
 * 4. 分片上传：每分钟1600次请求（支持3GB文件，前端分片5MB）
 * 5. 分片下载：每分钟1600次请求（支持3GB文件，前端分片2MB）
 * 6. 其他API：每分钟100次请求
 */
@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate stringRedisTemplate;

    // 默认限制：每分钟100次请求
    private static final int DEFAULT_MAX_REQUESTS = 100 * 3;
    private static final int TIME_WINDOW_SECONDS = 60;
    
    // 注册接口 - IP短窗口限流：5分钟5次（防暴力调用）
    // 注意：设备注册限制在Service层处理，不在拦截器中计数
    private static final int REGISTER_IP_MAX_REQUESTS = 5;
    private static final int REGISTER_IP_TIME_WINDOW_SECONDS = 120; // 2分钟
    
    // 登录接口限制：每分钟5次（防止暴力破解）
    private static final int LOGIN_MAX_REQUESTS = 5;
    private static final int LOGIN_TIME_WINDOW_SECONDS = 60;
    
    // 分享接口限制：每分钟30次（防止滥用）
    private static final int SHARE_MAX_REQUESTS = 30;
    private static final int SHARE_TIME_WINDOW_SECONDS = 60;
    
    // 分片上传限制：每分钟1600次（支持3GB文件，前端分片5MB）
    // 计算依据：3GB / 5MB = 614个分片 + 并发4个 = 约154批 * 4并发 = 616次/分钟
    // 预留余量：1600次/分钟（支持更大文件或更高并发）
    private static final int CHUNK_UPLOAD_MAX_REQUESTS = 1600 * 3;
    private static final int CHUNK_UPLOAD_TIME_WINDOW_SECONDS = 60;
    
    // 分片下载限制：每分钟1600次（支持3GB文件，前端分片2MB）
    // 计算依据：3GB / 2MB = 1536个Range请求 + 并发3个 = 约512批 * 3并发 = 1536次/分钟
    // 预留余量：1600次/分钟
    private static final int CHUNK_DOWNLOAD_MAX_REQUESTS = 1600 * 3;
    private static final int CHUNK_DOWNLOAD_TIME_WINDOW_SECONDS = 60;

    public RateLimitInterceptor(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 获取客户端IP
        String ip = getClientIp(request);
        String uri = request.getRequestURI();
        
        // 根据URI选择不同的限流策略
        RateLimitConfig config = getRateLimitConfig(uri);
        
        // 构建Redis键：rate_limit:ip:uri_type
        String key = "rate_limit:" + config.keyPrefix + ":" + ip;

        try {
            // 原子尝试：不存在则创建并设值=1、过期时间
            Boolean firstSet = stringRedisTemplate.opsForValue()
                    .setIfAbsent(key, "1", config.timeWindow, TimeUnit.SECONDS);

            if (Boolean.FALSE.equals(firstSet)) {
                // 已经存在，增加计数
                Long count = stringRedisTemplate.opsForValue().increment(key);
                if (count != null && count > config.maxRequests) {
                    throw new BusinessException(ErrorCode.FORBIDDEN.getCode(),
                            buildRateLimitMessage(config, count));
                }
            }
            // firstSet == true 时计数就是1，不需额外操作
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 记录日志，避免静默失效
            log.warn("Rate limit check failed for key={}, fallback to pass", key, e);
            return true; // Redis 异常时放行
        }
    }
    
    /**
     * 根据URI获取限流配置
     */
    private RateLimitConfig getRateLimitConfig(String uri) {
        // 注册接口：IP短窗口限流（2分钟5次，防暴力调用）
        // 注意：设备注册限制在Service层处理，不在拦截器中计数
        if (uri.equals("/api/auth/register")) {
            return new RateLimitConfig("register_ip", REGISTER_IP_MAX_REQUESTS, REGISTER_IP_TIME_WINDOW_SECONDS);
        }
        
        // 登录接口：中等限制（每分钟5次，防止暴力破解）
        if (uri.equals("/api/auth/login")) {
            return new RateLimitConfig("login", LOGIN_MAX_REQUESTS, LOGIN_TIME_WINDOW_SECONDS);
        }
        
        // 分享相关接口：中等限制（每分钟30次）
        if (uri.startsWith("/api/share/")) {
            return new RateLimitConfig("share", SHARE_MAX_REQUESTS, SHARE_TIME_WINDOW_SECONDS);
        }
        
        // 分片上传相关接口：宽松限制（支持3GB大文件）
        if (uri.startsWith("/api/file/init-upload") || 
            uri.startsWith("/api/file/upload-chunk") || 
            uri.startsWith("/api/file/merge") ||
            uri.startsWith("/api/file/upload-status")) {
            return new RateLimitConfig("chunk_upload", CHUNK_UPLOAD_MAX_REQUESTS, CHUNK_UPLOAD_TIME_WINDOW_SECONDS);
        }
        
        // 文件下载接口：中等限制（支持Range断点续传）
        if (uri.startsWith("/api/file/download/")) {
            return new RateLimitConfig("chunk_download", CHUNK_DOWNLOAD_MAX_REQUESTS, CHUNK_DOWNLOAD_TIME_WINDOW_SECONDS);
        }
        
        // 其他API：默认限制
        return new RateLimitConfig("api", DEFAULT_MAX_REQUESTS, TIME_WINDOW_SECONDS);
    }
    
    /**
     * 构建限流提示消息
     */
    private String buildRateLimitMessage(RateLimitConfig config, Long currentCount) {
        if ("register_ip".equals(config.keyPrefix)) {
            return String.format("注册请求过于频繁，该设备在2分钟内已请求%d次，最多%d次（请稍后再试）",
                                currentCount - 1, config.maxRequests);
        } else if ("login".equals(config.keyPrefix)) {
            return String.format("登录尝试过于频繁，该设备已尝试%d次，最多%d次/分钟（请等待60秒或检查账号密码）",
                                currentCount - 1, config.maxRequests);
        } else if ("share".equals(config.keyPrefix)) {
            return String.format("分享操作过于频繁，该设备已操作%d次，最多%d次/分钟（请稍后再试）",
                                currentCount - 1, config.maxRequests);
        } else if ("chunk_upload".equals(config.keyPrefix)) {
            return "上传请求过于频繁，请稍后再试（建议降低并发数或增大分片大小）";
        } else if ("chunk_download".equals(config.keyPrefix)) {
            return "下载请求过于频繁，请稍后再试（可能是网络不稳定导致频繁重连）";
        } else {
            return "请求过于频繁，请稍后再试";
        }
    }
    
    /**
     * 限流配置内部类
     */
    private static class RateLimitConfig {
        String keyPrefix;      // Redis键前缀
        int maxRequests;       // 最大请求数
        int timeWindow;        // 时间窗口（秒）
        
        RateLimitConfig(String keyPrefix, int maxRequests, int timeWindow) {
            this.keyPrefix = keyPrefix;
            this.maxRequests = maxRequests;
            this.timeWindow = timeWindow;
        }
    }

    /**
     * 获取客户端真实IP
     * 
     * 安全策略：
     * 1. 优先使用 Nginx 设置的 X-Real-IP（Nginx 会覆盖客户端伪造的值）
     * 2. 如果没有 Nginx，使用 request.getRemoteAddr()（直连时的真实IP）
     * 3. 绝不信任客户端传来的 X-Forwarded-For（容易被伪造）
     */
    private String getClientIp(HttpServletRequest request) {
        // 方案1：优先使用 Nginx 设置的 X-Real-IP
        // Nginx 配置中会设置：proxy_set_header X-Real-IP $remote_addr;
        // $remote_addr 是 Nginx 直接获取的客户端IP，无法被伪造
        String ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        
        // 方案2：如果没有经过 Nginx，使用直连IP
        // 这是最可靠的方式，直接从 TCP 连接获取
        ip = request.getRemoteAddr();
        if (ip != null && !ip.isEmpty()) {
            // 处理 IPv6 映射地址（如 ::1 或 0:0:0:0:0:0:0:1）
            if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
                return "127.0.0.1";
            }
            return ip;
        }
        
        // 理论上不会到这里，但为了健壮性保留
        return "127.0.0.1";
    }
}

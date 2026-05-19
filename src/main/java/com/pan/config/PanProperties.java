package com.pan.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 网盘应用全局配置属性类，绑定前缀为 "pan" 的配置项
 */
/**
 * JWT 认证配置
 */
/**
 * JWT 签名密钥
 */
/**
 * 访问令牌有效期（毫秒），默认 7200000（2小时）
 */
/**
 * 刷新令牌有效期（毫秒），默认 604800000（7天）
 */
/**
 * 存储空间配置
 */
/**
 * 默认存储空间上限（字节），默认 10737418240（10GB）
 */
@Data
@Component
@ConfigurationProperties(prefix = "pan")
public class PanProperties {

    private JwtConfig jwt = new JwtConfig();
    private StorageConfig storage = new StorageConfig();

    @Data
    public static class JwtConfig {
        private String secret;
        private long accessTokenValidity = 7200000;      // 2小时（与application-dev.yml保持一致）
        private long refreshTokenValidity = 604800000;   // 7天
    }

    @Data
    public static class StorageConfig {
        private long defaultLimit = 10737418240L; // 10GB
    }
}

package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户信息响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoResponse {

    /**
     * 用户ID
     */
    private Long id;

    /**
     * 用户名
     */
    private String username;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 头像URL
     */
    private String avatar;

    /**
     * 已用存储空间（字节）
     */
    private Long storageUsed;

    /**
     * 存储空间上限（字节）
     */
    private Long storageLimit;

    /**
     * 已用存储空间（格式化字符串）
     */
    private String storageUsedStr;

    /**
     * 存储空间上限（格式化字符串）
     */
    private String storageLimitStr;

    /**
     * 存储空间使用百分比
     */
    private Double storagePercent;

    /**
     * 账号状态（1:正常, 0:禁用）
     */
    private Integer status;

    /**
     * 角色（USER / ADMIN）
     */
    private String role;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;
}

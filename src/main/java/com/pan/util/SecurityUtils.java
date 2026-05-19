package com.pan.util;

import com.pan.common.BusinessException;
import com.pan.common.ErrorCode;
import com.pan.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全工具类
 */
public class SecurityUtils {

    /**
     * 获取当前登录用户ID
     */
    public static Long getUserId() {
        CustomUserDetails userDetails = getCurrentUser();
        if (userDetails == null) {
            throw new RuntimeException("用户未登录");
        }
        return userDetails.getId();
    }

    /**
     * 获取当前登录用户名
     */
    public static String getUsername() {
        CustomUserDetails userDetails = getCurrentUser();
        if (userDetails == null) {
            throw new RuntimeException("用户未登录");
        }
        return userDetails.getUsername();
    }

    /**
     * 获取当前登录用户详情
     */
    public static CustomUserDetails getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof CustomUserDetails) {
            return (CustomUserDetails) principal;
        }
        return null;
    }

    /**
     * 判断是否已登录
     */
    public static boolean isAuthenticated() {
        return getCurrentUser() != null;
    }

    /**
     * 判断当前用户是否为管理员
     */
    public static boolean isAdmin() {
        CustomUserDetails user = getCurrentUser();
        if (user == null) return false;
        return user.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    /**
     * 要求管理员权限，否则抛出异常
     */
    public static void requireAdmin() {
        if (!isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}

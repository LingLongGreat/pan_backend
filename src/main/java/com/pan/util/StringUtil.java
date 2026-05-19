package com.pan.util;

import cn.hutool.core.util.IdUtil;

public class StringUtil {

    /**
     * 生成唯一分享码
     */
    public static String generateShareCode() {
        return IdUtil.simpleUUID().substring(0, 8).toUpperCase();
    }

    /**
     * 判断字符串是否为空
     */
    public static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }

    /**
     * 判断字符串是否不为空
     */
    public static boolean isNotEmpty(String str) {
        return !isEmpty(str);
    }

    /**
     * 脱敏用户名
     */
    public static String maskUsername(String username) {
        if (isEmpty(username)) {
            return "";
        }
        if (username.length() <= 2) {
            return "*" + username.substring(username.length() - 1);
        }
        return username.substring(0, 2) + "***" + username.substring(username.length() - 1);
    }

    /**
     * 脱敏邮箱
     */
    public static String maskEmail(String email) {
        if (isEmpty(email) || !email.contains("@")) {
            return email;
        }
        String[] parts = email.split("@");
        String name = parts[0];
        if (name.length() <= 3) {
            return "***@" + parts[1];
        }
        return name.substring(0, 3) + "***@" + parts[1];
    }
}

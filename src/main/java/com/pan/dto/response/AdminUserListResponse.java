package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AdminUserListResponse {
    private long total;
    private List<AdminUserItem> list;

    @Data
    @AllArgsConstructor
    public static class AdminUserItem {
        private Long id;
        private String username;
        private String nickname;
        private String email;
        private String phone;
        private String role;
        private Integer status;
        private Long storageUsed;
        private Long storageLimit;
        private String createdAt;
    }
}

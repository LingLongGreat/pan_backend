package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AdminShareListResponse {
    private long total;
    private List<AdminShareItem> list;

    @Data
    @AllArgsConstructor
    public static class AdminShareItem {
        private Long id;
        private String shareCode;
        private Long ownerId;
        private String ownerUsername;
        private int fileCount;
        private String expireTime;
        private Integer status;
        private String createdAt;
    }
}

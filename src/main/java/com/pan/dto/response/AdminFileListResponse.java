package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AdminFileListResponse {
    private long total;
    private List<AdminFileItem> list;

    @Data
    @AllArgsConstructor
    public static class AdminFileItem {
        private Long id;
        private String fileName;
        private Long fileSize;
        private String fileExt;
        private String fileType;
        private Long ownerId;
        private String ownerUsername;
        private String createdAt;
    }
}

package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件夹列表响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolderListResponse {

    private List<FolderItem> list;
    private Long total;
    private Integer page;
    private Integer size;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FolderItem {
        private Long id;
        private String folderName;
        private String folderPath;
        private Long parentId;
        private Integer isStarred;
        private Integer fileCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}

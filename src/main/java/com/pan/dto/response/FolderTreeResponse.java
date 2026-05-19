package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 文件夹树响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolderTreeResponse {

    private List<FolderTreeNode> tree;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FolderTreeNode {
        private Long id;
        private String folderName;
        private Long parentId;
        private List<FolderTreeNode> children;
    }
}

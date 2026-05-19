package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文件夹详情响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolderDetailResponse {

    private Long id;
    private String folderName;
    private String folderPath;
    private Long parentId;
    private Integer isStarred;
    private Integer fileCount;
    private Integer subFolderCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

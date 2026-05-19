package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 存储信息响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorageInfoResponse {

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
     * 文件数量
     */
    private Integer fileCount;

    /**
     * 文件夹数量
     */
    private Integer folderCount;
}

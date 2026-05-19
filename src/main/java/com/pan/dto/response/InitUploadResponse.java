package com.pan.dto.response;

import lombok.Data;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

/**
 * 初始化上传响应
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class InitUploadResponse {
    
    /**
     * 上传任务ID
     */
    private String uploadId;
    
    /**
     * 已上传的分片索引列表
     */
    private java.util.List<Integer> uploadedChunks;
}

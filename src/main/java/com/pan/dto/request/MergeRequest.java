package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 合并分片请求
 */
@Data
public class MergeRequest {
    
    @NotBlank(message = "上传ID不能为空")
    private String uploadId;
    
    @NotBlank(message = "文件名不能为空")
    private String fileName;
    
    private Long folderId;
}

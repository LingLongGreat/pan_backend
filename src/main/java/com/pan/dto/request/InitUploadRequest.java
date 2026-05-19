package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 初始化分片上传请求
 */
@Data
public class InitUploadRequest {
    
    @NotBlank(message = "文件名不能为空")
    private String fileName;
    
    @NotNull(message = "文件大小不能为空")
    @Positive(message = "文件大小必须大于0")
    private Long fileSize;
    
    @NotNull(message = "分片总数不能为空")
    @Positive(message = "分片总数必须大于0")
    private Integer totalChunks;
    
    @NotBlank(message = "文件MD5不能为空")
    private String fileMd5;
    
    private Long folderId;
}

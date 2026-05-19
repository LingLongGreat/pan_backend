package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 上传分片请求
 */
@Data
public class ChunkUploadRequest {
    
    @NotBlank(message = "上传ID不能为空")
    private String uploadId;
    
    @NotNull(message = "分片索引不能为空")
    @PositiveOrZero(message = "分片索引必须大于等于0")
    private Integer chunkIndex;
}

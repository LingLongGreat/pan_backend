package com.pan.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 恢复文件请求
 */
@Data
public class RecoverFileRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 目标文件夹ID(0表示根目录)
     */
    @NotNull(message = "目标文件夹ID不能为空")
    private Long targetFolderId;
}

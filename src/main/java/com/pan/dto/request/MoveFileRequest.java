package com.pan.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 移动文件请求
 */
@Data
public class MoveFileRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 文件ID数组
     */
    @NotEmpty(message = "文件ID列表不能为空")
    private Long[] fileIds;
    
    /**
     * 目标文件夹ID(0表示根目录)
     */
    @NotNull(message = "目标文件夹ID不能为空")
    private Long targetFolderId;
}

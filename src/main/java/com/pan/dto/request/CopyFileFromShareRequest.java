package com.pan.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 从其他用户复制文件请求（用于分享转存）
 */
@Data
public class CopyFileFromShareRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 源文件ID
     */
    @NotNull(message = "源文件ID不能为空")
    private Long sourceFileId;
    
    /**
     * 目标文件夹ID(0表示根目录)
     */
    @NotNull(message = "目标文件夹ID不能为空")
    private Long targetFolderId;
    
    /**
     * 当前登录用户ID（复制到哪个用户）
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;
}

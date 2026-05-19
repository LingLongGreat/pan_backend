package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 重命名文件请求
 */
@Data
public class RenameFileRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 文件ID
     */
    @NotNull(message = "文件ID不能为空")
    private Long id;
    
    /**
     * 新文件名
     */
    @NotBlank(message = "新文件名不能为空")
    private String newFileName;
}

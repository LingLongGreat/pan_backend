package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 秒传检查请求
 */
@Data
public class CheckFileRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 文件MD5值
     */
    @NotBlank(message = "文件MD5不能为空")
    private String fileMd5;
    
    /**
     * 文件名
     */
    @NotBlank(message = "文件名不能为空")
    private String fileName;
    
    /**
     * 文件大小(字节)
     */
    @NotNull(message = "文件大小不能为空")
    private Long fileSize;
    
    /**
     * 目标文件夹ID，默认为根目录(0)
     */
    private Long folderId = 0L;
}

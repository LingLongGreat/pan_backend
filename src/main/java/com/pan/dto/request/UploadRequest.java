package com.pan.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 上传文件请求（Multipart参数直接接收，不需要包装类）
 */
@Data
public class UploadRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 目标文件夹ID，默认为根目录(0)
     */
    private Long folderId = 0L;
}

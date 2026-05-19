package com.pan.dto.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 文件详情响应
 */
@Data
public class FileDetailResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private Long id;
    
    /**
     * 文件名
     */
    private String fileName;
    
    /**
     * 文件路径
     */
    private String filePath;
    
    /**
     * 文件大小(字节)
     */
    private Long fileSize;
    
    /**
     * 文件大小字符串
     */
    private String fileSizeStr;
    
    /**
     * 文件类型
     */
    private String fileType;
    
    /**
     * 文件扩展名
     */
    private String fileExt;
    
    /**
     * 文件MD5
     */
    private String fileMd5;
    
    /**
     * 所属文件夹ID
     */
    private Long folderId;
    
    /**
     * 所属文件夹名称
     */
    private String folderName;
    
    /**
     * 是否收藏 0-否 1-是
     */
    private Integer isStarred;
    
    /**
     * 秒传标记（仅秒传检查时使用）
     */
    private Boolean isSecondUpload;
    
    /**
     * 创建时间
     */
    private String createdAt;
    
    /**
     * 更新时间
     */
    private String updatedAt;
}

package com.pan.dto.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 回收站详情响应
 */
@Data
public class RecycleBinDetailResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private Long id;
    
    /**
     * 文件ID
     */
    private Long fileId;
    
    /**
     * 文件夹ID
     */
    private Long folderId;
    
    /**
     * 删除类型：1-文件，2-文件夹
     */
    private Integer deleteType;
    
    /**
     * 文件名
     */
    private String fileName;
    
    /**
     * 原路径
     */
    private String originalPath;
    
    /**
     * 文件大小(字节)
     */
    private Long fileSize;
    
    /**
     * 文件大小字符串
     */
    private String fileSizeStr;
    
    /**
     * 原父文件夹ID
     */
    private Long parentFolderId;
    
    /**
     * 原父文件夹名称
     */
    private String parentFolderName;
    
    /**
     * 过期时间
     */
    private String expireTime;
    
    /**
     * 删除时间
     */
    private String deletedAt;
    
    /**
     * 创建时间
     */
    private String createdAt;
}

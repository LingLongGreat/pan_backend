package com.pan.dto.response;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 文件列表响应
 */
@Data
public class FileListResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 文件列表
     */
    private List<FileInfo> list;
    
    /**
     * 总数
     */
    private Long total;
    
    /**
     * 当前页码
     */
    private Integer page;
    
    /**
     * 每页数量
     */
    private Integer size;
    
    @Data
    public static class FileInfo implements Serializable {
        
        private static final long serialVersionUID = 1L;
        
        private Long id;
        private String fileName;
        private Long fileSize;
        private String fileSizeStr;
        private String fileType;
        private String fileExt;
        private Long folderId;
        private Integer isStarred;
        private String createdAt;
        private String updatedAt;
    }
}

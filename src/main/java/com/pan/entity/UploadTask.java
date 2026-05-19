package com.pan.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 上传任务实体类
 * 用于存储分片上传的临时信息
 */
@Data
@Entity
@Table(name = "upload_task")
public class UploadTask {
    
    @Id
    @Column(name = "upload_id", length = 64)
    private String uploadId;
    
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;
    
    @Column(name = "file_size", nullable = false)
    private Long fileSize;
    
    @Column(name = "file_md5", nullable = false, length = 32)
    private String fileMd5;
    
    @Column(name = "file_ext", length = 50)
    private String fileExt;
    
    @Column(name = "total_chunks", nullable = false)
    private Integer totalChunks;
    
    @Column(name = "uploaded_chunks", columnDefinition = "TEXT")
    private String uploadedChunks;  // 存储已上传的分片索引，用逗号分隔
    
    @Column(name = "folder_id")
    private Long folderId;
    
    @Column(name = "status", nullable = false)
    private Integer status;  // 0: 上传中, 1: 已完成, 2: 已取消
    
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;
    
    @Column(name = "update_time")
    private LocalDateTime updateTime;
    
    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
        if (status == null) {
            status = 0;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
    }
}

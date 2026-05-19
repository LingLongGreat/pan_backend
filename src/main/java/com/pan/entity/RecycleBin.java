package com.pan.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "recycle_bin")
public class RecycleBin extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_id")
    private Long fileId;

    @Column(name = "folder_id")
    private Long folderId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "delete_type", nullable = false)
    private Integer deleteType;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "original_path")
    private String originalPath;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "parent_folder_id")
    private Long parentFolderId;

    @Column(name = "expire_time", nullable = false)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;
}

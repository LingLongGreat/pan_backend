package com.pan.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.io.Serializable;

@Data
@Entity
@Table(name = "file")
public class File extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_path", nullable = false)
    private String filePath;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "file_ext")
    private String fileExt;

    @Column(name = "file_md5")
    private String fileMd5;

    @Column(name = "file_type", nullable = false)
    private String fileType = "other";

    @Column(name = "folder_id", nullable = false)
    private Long folderId = 0L;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "is_starred", nullable = false)
    private Integer isStarred = 0;

    @Column(nullable = false)
    private Integer status = 1;
}

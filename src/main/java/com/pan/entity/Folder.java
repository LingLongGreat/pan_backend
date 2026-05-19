package com.pan.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.io.Serializable;

@Data
@Entity
@Table(name = "folder")
public class Folder extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "folder_name", nullable = false)
    private String folderName;

    @Column(name = "folder_path")
    private String folderPath;

    @Column(name = "parent_id", nullable = false)
    private Long parentId = 0L;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "is_starred", nullable = false)
    private Integer isStarred = 0;

    @Column(nullable = false)
    private Integer status = 1;
}

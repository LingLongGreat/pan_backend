package com.pan.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ShareDetailResponse implements Serializable {

    private Long id;

    private String shareCode;

    private Integer shareType;

    private Long fileId;

    private Long folderId;

    private String fileName;

    private Long fileSize;

    private String fileSizeStr;

    private String folderName;

    private Boolean hasPassword;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    private Integer viewCount;

    private Integer downloadCount;

    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}

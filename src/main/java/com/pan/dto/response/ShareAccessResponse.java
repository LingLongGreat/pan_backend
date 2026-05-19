package com.pan.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ShareAccessResponse implements Serializable {

    private String shareCode;

    private Integer shareType;

    private Long fileId;

    private Long folderId;

    private String fileName;

    private Long fileSize;

    private String fileSizeStr;

    private String fileType;

    private String fileExt;

    private Boolean hasPassword;

    private Integer viewCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}

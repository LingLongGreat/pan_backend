package com.pan.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ShareListResponse implements Serializable {

    private List<ShareItem> list;

    private Long total;

    private Integer page;

    private Integer size;

    @Data
    public static class ShareItem implements Serializable {

        private Long id;

        private String shareCode;

        private Integer shareType;

        private String fileName;

        private Long fileSize;

        private String fileSizeStr;

        private Boolean hasPassword;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime expireTime;

        private Integer viewCount;

        private Integer downloadCount;

        private Integer itemCount;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
    }
}

package com.pan.dto.response;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class ShareFilesResponse implements Serializable {

    private ShareInfo shareInfo;

    private List<FileItem> fileList;

    private List<FolderItem> folderList;

    private Long total;

    private Integer page;

    private Integer size;

    @Data
    public static class ShareInfo implements Serializable {
        private String shareCode;
        private Integer shareType;
        private String folderName;
        private Integer viewCount;
    }

    @Data
    public static class FileItem implements Serializable {
        private Long id;
        private String fileName;
        private Long fileSize;
        private String fileSizeStr;
        private String fileType;
        private String fileExt;
    }

    @Data
    public static class FolderItem implements Serializable {
        private Long id;
        private String folderName;
        private Long fileCount;
    }
}

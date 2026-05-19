package com.pan.common;

public class Constants {

    // 文件类型
    public static final String FILE_TYPE_IMAGE = "image";
    public static final String FILE_TYPE_VIDEO = "video";
    public static final String FILE_TYPE_AUDIO = "audio";
    public static final String FILE_TYPE_DOC = "doc";
    public static final String FILE_TYPE_OTHER = "other";

    // 分享类型
    public static final Integer SHARE_TYPE_FILE = 1;
    public static final Integer SHARE_TYPE_FOLDER = 2;
    public static final Integer SHARE_TYPE_MIXED = 3;

    // 分享项类型
    public static final Integer SHARE_ITEM_TYPE_FILE = 1;
    public static final Integer SHARE_ITEM_TYPE_FOLDER = 2;

    // 删除类型
    public static final Integer DELETE_TYPE_FILE = 1;
    public static final Integer DELETE_TYPE_FOLDER = 2;

    // 状态
    public static final Integer STATUS_NORMAL = 1;
    public static final Integer STATUS_DISABLED = 0;

    // 是否收藏
    public static final Integer STARRED_YES = 1;
    public static final Integer STARRED_NO = 0;

    // 根目录ID
    public static final Long ROOT_FOLDER_ID = 0L;

    // 默认存储限制 10GB
    public static final Long DEFAULT_STORAGE_LIMIT = 10737418240L;

    // 回收站保留天数
    public static final Integer RECYCLEBin_DAYS = 30;

    // JWT
    public static final String JWT_TOKEN_HEADER = "Authorization";
    public static final String JWT_TOKEN_PREFIX = "Bearer ";

    // 文件类型映射
    public static final String[] IMAGE_EXTENSIONS = {"jpg", "jpeg", "png", "gif", "bmp", "webp", "svg"};
    public static final String[] VIDEO_EXTENSIONS = {"mp4", "avi", "mov", "wmv", "flv", "mkv", "webm"};
    public static final String[] AUDIO_EXTENSIONS = {"mp3", "wav", "flac", "aac", "ogg", "wma", "m4a"};
    public static final String[] DOC_EXTENSIONS = {"doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf", "txt", "md"};

    // 头像允许的扩展名
    public static final String[] AVATAR_EXTENSIONS = {"jpg", "jpeg", "png", "gif"};
    public static final String AVATAR_ALLOWED_EXTENSIONS = "jpg,jpeg,png,gif";
}

package com.pan.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorCode {

    // 成功
    SUCCESS(200, "操作成功"),

    // 400xx - 参数错误
    PARAM_ERROR(40001, "参数错误"),
    USERNAME_EXIST(40002, "用户名已存在"),
    EMAIL_ALREADY_USED(40003, "邮箱已被使用"),
    PHONE_ALREADY_USED(40004, "手机号已被使用"),
    INVALID_CODE(40005, "验证码错误"),
    FILE_TYPE_NOT_SUPPORTED(40005, "文件类型不支持"),
    FILE_SIZE_EXCEED(40006, "文件大小超过限制"),
    FILE_IS_EMPTY(40007, "文件不能为空"),
    PASSWORD_SAME_AS_OLD(40008, "新密码不能与原密码相同"),

    // 401xx - 认证错误
    UNAUTHORIZED(40101, "未授权"),
    TOKEN_EXPIRED(40102, "Token已过期"),
    TOKEN_INVALID(40103, "Token无效"),
    USERNAME_PASSWORD_ERROR(40104, "用户名或密码错误"),
    ACCOUNT_DISABLED(40105, "账号已被禁用"),

    // 403xx - 权限错误
    FORBIDDEN(40301, "无权限访问"),

    // 404xx - 资源错误
    NOT_FOUND(40401, "资源不存在"),
    USER_NOT_FOUND(40402, "用户不存在"),
    FILE_NOT_FOUND(40403, "文件不存在"),
    FOLDER_NOT_FOUND(40404, "文件夹不存在"),
    SHARE_NOT_FOUND(40405, "分享不存在或已失效"),

    // 500xx - 服务器错误
    INTERNAL_ERROR(50001, "服务器内部错误"),
    STORAGE_FULL(50002, "存储空间不足"),
    FILE_UPLOAD_ERROR(50003, "文件上传失败"),
    FILE_DELETE_ERROR(50005, "文件删除失败"),
    SHARE_CREATE_ERROR(50006, "分享创建失败"),
    PASSWORD_ERROR(50007, "密码错误"),
    SHARE_PASSWORD_ERROR(50008, "分享密码错误"),
    SHARE_EXPIRED(50009, "分享已过期"),
    FOLDER_OPERATION_ERROR(50010, "文件夹操作失败"),
    FOLDER_NAME_EXISTS(50011, "文件夹名称已存在"),
    FOLDER_CANNOT_MOVE_TO_SELF(50012, "不能移动到自身或子文件夹"),
    FILE_NAME_EXISTS(50013, "文件名称已存在"),
    
    // 510xx - 分片上传错误
    UPLOAD_TASK_NOT_FOUND(51001, "上传任务不存在"),
    UPLOAD_TASK_EXPIRED(51002, "上传任务已过期"),
    INVALID_CHUNK_INDEX(51003, "无效的分片索引"),
    CHUNKS_INCOMPLETE(51004, "分片不完整，无法合并"),
    CHUNK_FILE_MISSING(51005, "分片文件缺失"),
    FILE_MD5_MISMATCH(51006, "文件MD5校验失败"),

    // 520xx - 回收站错误
    RECYCLE_BIN_RECORD_NOT_FOUND(52001, "回收站记录不存在"),
    RECYCLE_BIN_FILE_EXPIRED(52002, "文件已过期，无法恢复"),
    RECYCLE_BIN_EMPTY(52003, "回收站为空"),
    RECYCLE_BIN_CLEANUP_FAILED(52004, "回收站清理失败"),
    RECYCLE_BIN_RECOVER_FAILED(52005, "文件恢复失败"),
    RECYCLE_BIN_PERMANENT_DELETE_FAILED(52006, "永久删除失败"),
    RECYCLE_BIN_ORIGINAL_PATH_NOT_FOUND(52007, "原路径不存在，请恢复文件到根目录");

    private final Integer code;
    private final String message;
}

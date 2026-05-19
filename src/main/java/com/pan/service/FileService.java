package com.pan.service;

import com.pan.dto.request.*;
import com.pan.dto.response.FileDetailResponse;
import com.pan.dto.response.FileListResponse;
import com.pan.dto.response.InitUploadResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

/**
 * 文件服务接口
 */
public interface FileService {
    
    /**
     * 上传文件
     *
     * @param file     文件
     * @param folderId 目标文件夹ID
     * @param userId   用户ID
     * @return 文件详情
     */
    FileDetailResponse uploadFile(MultipartFile file, Long folderId, Long userId);
    
    /**
     * 初始化分片上传
     *
     * @param request 初始化请求
     * @param userId  用户ID
     * @return 上传ID和已上传的分片列表
     */
    InitUploadResponse initChunkUpload(InitUploadRequest request, Long userId);
    
    /**
     * 上传单个分片
     *
     * @param uploadId    上传ID
     * @param chunkIndex  分片索引
     * @param chunk        分片文件
     * @param userId      用户ID
     */
    void uploadChunk(String uploadId, Integer chunkIndex, MultipartFile chunk, Long userId);
    
    /**
     * 合并分片
     *
     * @param request 合并请求
     * @param userId  用户ID
     * @return 文件详情
     */
    FileDetailResponse mergeChunks(MergeRequest request, Long userId);
    
    /**
     * 获取上传状态（用于断点续传）
     *
     * @param uploadId 上传ID
     * @param userId   用户ID
     * @return 已上传的分片列表
     */
    InitUploadResponse getUploadStatus(String uploadId, Long userId);
    
    /**
     * 秒传检查
     *
     * @param request  秒传检查请求
     * @param userId   用户ID
     * @return 文件信息（存在则返回文件详情，不存在则返回isSecondUpload=false）
     */
    FileDetailResponse checkFile(CheckFileRequest request, Long userId);
    
    /**
     * 获取文件列表
     *
     * @param folderId 文件夹ID
     * @param userId   用户ID
     * @param page     页码
     * @param size     每页数量
     * @return 文件列表
     */
    FileListResponse listFiles(Long folderId, Long userId, Integer page, Integer size);
    
    /**
     * 获取文件详情
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     * @return 文件详情
     */
    FileDetailResponse getFileDetail(Long fileId, Long userId);
    
    /**
     * 删除文件（移动到回收站）
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     */
    void deleteFile(Long fileId, Long userId);
    
    /**
     * 批量删除文件
     *
     * @param fileIds 文件ID数组
     * @param userId  用户ID
     * @return 删除结果 {successCount, failCount}
     */
    java.util.Map<String, Integer> batchDeleteFiles(Long[] fileIds, Long userId);
    
    /**
     * 移动文件
     *
     * @param request 移动文件请求
     * @param userId  用户ID
     */
    void moveFile(MoveFileRequest request, Long userId);
    
    /**
     * 复制文件
     *
     * @param request 复制文件请求
     * @param userId  用户ID
     * @return 复制结果 {successCount, failCount}
     */
    java.util.Map<String, Integer> copyFile(CopyFileRequest request, Long userId);
    
    /**
     * 重命名文件
     *
     * @param request 重命名请求
     * @param userId  用户ID
     * @return 文件详情
     */
    FileDetailResponse renameFile(RenameFileRequest request, Long userId);
    
    /**
     * 收藏/取消收藏文件
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     * @return 文件详情
     */
    FileDetailResponse toggleStar(Long fileId, Long userId);
    
    /**
     * 获取收藏文件列表
     *
     * @param userId 用户ID
     * @param page   页码
     * @param size   每页数量
     * @return 文件列表
     */
    FileListResponse getStarredFiles(Long userId, Integer page, Integer size);
    
    /**
     * 搜索文件
     *
     * @param keyword  搜索关键词
     * @param userId   用户ID
     * @param folderId 限定文件夹（0或不传表示全部）
     * @param page     页码
     * @param size     每页数量
     * @return 文件列表
     */
    FileListResponse searchFiles(String keyword, Long userId, Long folderId, Integer page, Integer size);

    /**
     * 获取最近文件列表
     *
     * @param userId 用户ID
     * @param size   返回数量
     * @return 文件列表
     */
    FileListResponse getRecentFiles(Long userId, Integer size);

    /**
     * 从分享复制文件到我的云盘
     *
     * @param sourceFileId 源文件ID（来自分享者）
     * @param targetFolderId 目标文件夹ID
     * @param userId 当前登录用户ID
     * @return 复制后的文件ID，null表示失败
     */
    Long copyFileFromShare(Long sourceFileId, Long targetFolderId, Long userId);

    /**
     * 下载单个文件，支持断点续传
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     * @param range Range请求头（可选）
     * @return 文件资源
     */
    ResponseEntity<Resource> downloadFile(Long fileId, Long userId, String range);

    /**
     * 批量下载文件，打包为ZIP（流式写入response）
     *
     * @param fileIds 文件ID数组
     * @param userId 用户ID
     * @param response HttpServletResponse
     */
    void batchDownloadFiles(Long[] fileIds, Long userId, HttpServletResponse response);
}

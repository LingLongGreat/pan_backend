package com.pan.controller;

import com.pan.common.BusinessException;
import com.pan.common.Result;
import com.pan.dto.request.*;
import com.pan.dto.response.FileDetailResponse;
import com.pan.dto.response.FileListResponse;
import com.pan.dto.response.InitUploadResponse;
import com.pan.service.FileService;
import com.pan.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletResponse;

/**
 * 文件控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
@Tag(name = "文件管理", description = "文件上传、下载、管理相关接口")
public class FileController {
    
    private final FileService fileService;
    
    @Operation(summary = "上传文件", description = "上传单个文件到指定文件夹")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "上传成功"),
        @ApiResponse(responseCode = "400", description = "文件为空或大小超限"),
        @ApiResponse(responseCode = "507", description = "存储空间不足")
    })
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileDetailResponse> upload(
            @Parameter(description = "文件", required = true) @RequestPart("file") MultipartFile file,
            @Parameter(description = "文件夹ID，0表示根目录") @RequestParam(value = "folderId", required = false, defaultValue = "0") Long folderId) {
        Objects.requireNonNull(file, "文件不能为空");
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.uploadFile(file, folderId, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "初始化分片上传", description = "开始分片上传前先初始化，获取uploadId")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "初始化成功"),
        @ApiResponse(responseCode = "400", description = "参数错误")
    })
    @PostMapping("/init-upload")
    public Result<InitUploadResponse> initUpload(@Valid @RequestBody InitUploadRequest request) {
        Long userId = SecurityUtils.getUserId();
        InitUploadResponse response = fileService.initChunkUpload(request, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "上传分片", description = "上传单个分片，支持断点续传")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "上传成功"),
        @ApiResponse(responseCode = "404", description = "上传任务不存在")
    })
    @PostMapping(value = "/upload-chunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> uploadChunk(
            @Parameter(description = "上传ID", required = true) @RequestParam("uploadId") String uploadId,
            @Parameter(description = "分片索引", required = true) @RequestParam("chunkIndex") Integer chunkIndex,
            @Parameter(description = "分片文件", required = true) @RequestPart("chunk") MultipartFile chunk) {
        Long userId = SecurityUtils.getUserId();
        fileService.uploadChunk(uploadId, chunkIndex, chunk, userId);
        return Result.success(null);
    }
    
    @Operation(summary = "合并分片", description = "所有分片上传完成后调用此接口合并文件")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "合并成功"),
        @ApiResponse(responseCode = "404", description = "上传任务不存在"),
        @ApiResponse(responseCode = "400", description = "分片不完整")
    })
    @PostMapping("/merge")
    public Result<FileDetailResponse> merge(@Valid @RequestBody MergeRequest request) {
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.mergeChunks(request, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "获取上传状态", description = "查询已上传的分片，用于断点续传")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "404", description = "上传任务不存在")
    })
    @GetMapping("/upload-status")
    public Result<InitUploadResponse> getUploadStatus(
            @Parameter(description = "上传ID", required = true) @RequestParam("uploadId") String uploadId) {
        Long userId = SecurityUtils.getUserId();
        InitUploadResponse response = fileService.getUploadStatus(uploadId, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "秒传检查", description = "通过MD5检查文件是否已存在，实现秒传功能")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "检查成功"),
        @ApiResponse(responseCode = "400", description = "参数错误")
    })
    @PostMapping("/check")
    public Result<FileDetailResponse> checkFile(@Valid @RequestBody CheckFileRequest request) {
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.checkFile(request, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "文件列表", description = "获取指定文件夹下的文件列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/list")
    public Result<FileListResponse> list(
            @Parameter(description = "文件夹ID，0表示根目录") @RequestParam(value = "folderId", required = false, defaultValue = "0") Long folderId,
            @Parameter(description = "页码") @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FileListResponse response = fileService.listFiles(folderId, userId, page, size);
        return Result.success(response);
    }

    @Operation(summary = "最近文件", description = "获取最近操作的文件列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/recent")
    public Result<FileListResponse> recentFiles(
            @Parameter(description = "返回数量") @RequestParam(value = "size", required = false, defaultValue = "10") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FileListResponse response = fileService.getRecentFiles(userId, size);
        return Result.success(response);
    }

    @Operation(summary = "文件详情", description = "获取文件的详细信息")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在")
    })
    @GetMapping("/{id}")
    public Result<FileDetailResponse> detail(@PathVariable("id") Long fileId) {
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.getFileDetail(fileId, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "删除文件", description = "将文件移动到回收站")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在")
    })
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long fileId) {
        Long userId = SecurityUtils.getUserId();
        fileService.deleteFile(fileId, userId);
        return Result.success(null);
    }
    
    @Operation(summary = "批量删除", description = "批量将文件移动到回收站")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除完成")
    })
    @DeleteMapping("/batch")
    public Result<Map<String, Integer>> batchDelete(@RequestBody Map<String, List<Long>> request) {
        Long userId = SecurityUtils.getUserId();
        List<Long> fileIds = request.get("ids");
        Map<String, Integer> result = fileService.batchDeleteFiles(fileIds.toArray(new Long[0]), userId);
        return Result.success(result);
    }
    
    @Operation(summary = "移动文件", description = "将文件移动到指定文件夹")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "移动成功"),
        @ApiResponse(responseCode = "404", description = "文件或目标文件夹不存在")
    })
    @PutMapping("/move")
    public Result<Void> move(@Valid @RequestBody MoveFileRequest request) {
        Long userId = SecurityUtils.getUserId();
        fileService.moveFile(request, userId);
        return Result.success(null);
    }
    
    @Operation(summary = "复制文件", description = "将文件复制到指定文件夹")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "复制成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在"),
        @ApiResponse(responseCode = "507", description = "存储空间不足")
    })
    @PostMapping("/copy")
    public Result<Map<String, Integer>> copy(@Valid @RequestBody CopyFileRequest request) {
        Long userId = SecurityUtils.getUserId();
        Map<String, Integer> result = fileService.copyFile(request, userId);
        return Result.success(result);
    }
    
    @Operation(summary = "重命名文件", description = "修改文件名")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "重命名成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在")
    })
    @PutMapping("/rename")
    public Result<FileDetailResponse> rename(@Valid @RequestBody RenameFileRequest request) {
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.renameFile(request, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "收藏/取消收藏", description = "切换文件的收藏状态")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "操作成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在")
    })
    @PostMapping("/star/{id}")
    public Result<FileDetailResponse> toggleStar(@PathVariable("id") Long fileId) {
        Long userId = SecurityUtils.getUserId();
        FileDetailResponse response = fileService.toggleStar(fileId, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "我的收藏", description = "获取当前用户收藏的文件列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/stars")
    public Result<FileListResponse> starredFiles(
            @Parameter(description = "页码") @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FileListResponse response = fileService.getStarredFiles(userId, page, size);
        return Result.success(response);
    }
    
    @Operation(summary = "文件搜索", description = "根据关键词搜索文件")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "搜索成功")
    })
    @GetMapping("/search")
    public Result<FileListResponse> search(
            @Parameter(description = "搜索关键词", required = true) @RequestParam("keyword") String keyword,
            @Parameter(description = "限定文件夹ID，0表示全部") @RequestParam(value = "folderId", required = false, defaultValue = "0") Long folderId,
            @Parameter(description = "页码") @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FileListResponse response = fileService.searchFiles(keyword, userId, folderId, page, size);
        return Result.success(response);
    }

    @Operation(summary = "下载文件", description = "下载单个文件，支持断点续传")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "下载成功"),
        @ApiResponse(responseCode = "404", description = "文件不存在"),
        @ApiResponse(responseCode = "403", description = "无权限访问")
    })
    @GetMapping("/download/{id}")
    public ResponseEntity<?> download(
            @Parameter(description = "文件ID", required = true) @PathVariable("id") Long fileId,
            @Parameter(description = "Range请求头用于断点续传") @RequestHeader(value = HttpHeaders.RANGE, required = false) String range) {
        try {
            Long userId = SecurityUtils.getUserId();
            // 生产环境：只在DEBUG模式下记录下载日志，避免Range请求产生过多日志
            if (log.isDebugEnabled()) {
                log.debug("用户[{}]下载文件[{}], Range={}", userId, fileId, range != null ? range : "完整文件");
            }
            return fileService.downloadFile(fileId, userId, range);
        } catch (BusinessException e) {
            log.error("文件下载失败: {}", e.getMessage());
            return ResponseEntity.status(e.getCode() == 404 ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST)
                    .body(Result.error(e.getCode(), e.getMessage()));
        }
    }

    @Operation(summary = "批量下载", description = "批量下载文件，打包为ZIP（流式）")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "下载成功"),
        @ApiResponse(responseCode = "400", description = "文件数量超过限制"),
        @ApiResponse(responseCode = "404", description = "部分文件不存在")
    })
    @PostMapping("/batch-download")
    public void batchDownload(
            @Parameter(description = "文件ID列表，最多100个", required = true) @RequestBody Map<String, List<Long>> request,
            HttpServletResponse response) {
        Long userId = SecurityUtils.getUserId();
        List<Long> fileIds = request.get("ids");
        log.info("用户[{}]批量下载文件，数量：{}", userId, fileIds != null ? fileIds.size() : 0);
        fileService.batchDownloadFiles(fileIds.toArray(new Long[0]), userId, response);
    }
}

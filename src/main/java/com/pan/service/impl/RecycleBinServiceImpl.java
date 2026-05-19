package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.RecoverFileRequest;
import com.pan.dto.response.RecycleBinDetailResponse;
import com.pan.dto.response.RecycleBinListResponse;
import com.pan.entity.File;
import com.pan.entity.Folder;
import com.pan.entity.RecycleBin;
import com.pan.repository.FileRepository;
import com.pan.repository.FolderRepository;
import com.pan.repository.RecycleBinRepository;
import com.pan.service.RecycleBinService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 回收站服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecycleBinServiceImpl implements RecycleBinService {
    
    private final RecycleBinRepository recycleBinRepository;
    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final com.pan.repository.UserRepository userRepository;
    
    @Value("${pan.storage.local-path:D:/uploads}")
    private String localPath;
    
    /**
     * 即将过期天数阈值（3天）
     */
    private static final int EXPIRING_SOON_DAYS = 3;
    
    @Override
    public RecycleBinListResponse listRecycleBin(Long userId, Integer page, Integer size) {
        page = page != null && page > 0 ? page : 1;
        size = size != null && size > 0 ? size : 20;
        
        // 获取用户所有回收站记录
        List<RecycleBin> allRecords = recycleBinRepository.findByUserId(userId);
        
        // 按删除时间降序排序
        allRecords.sort((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()));
        
        // 分页
        int start = (page - 1) * size;
        int end = Math.min(start + size, allRecords.size());
        List<RecycleBin> pagedRecords = start < allRecords.size() 
                ? allRecords.subList(start, end) 
                : Collections.emptyList();
        
        // 构建响应
        RecycleBinListResponse response = new RecycleBinListResponse();
        response.setList(pagedRecords.stream()
                .map(this::convertToDetailResponse)
                .collect(Collectors.toList()));
        response.setTotal((long) allRecords.size());
        response.setPage(page);
        response.setSize(size);
        response.setStats(getStats(userId));
        
        return response;
    }
    
    @Override
    public RecycleBinDetailResponse getRecycleBinDetail(Long id, Long userId) {
        RecycleBin record = recycleBinRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RECYCLE_BIN_RECORD_NOT_FOUND));
        
        // 验证用户权限
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        
        return convertToDetailResponse(record);
    }
    
    @Override
    @Transactional
    public Map<String, Object> recoverFile(Long recycleBinId, RecoverFileRequest request, Long userId) {
        RecycleBin record = recycleBinRepository.findById(recycleBinId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RECYCLE_BIN_RECORD_NOT_FOUND));
        
        // 验证用户权限
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        
        // 检查是否过期
        if (record.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.RECYCLE_BIN_FILE_EXPIRED);
        }
        
        Long targetFolderId = request.getTargetFolderId();
        
        // 验证目标文件夹存在
        if (!targetFolderId.equals(Constants.ROOT_FOLDER_ID)) {
            Folder targetFolder = folderRepository.findByIdAndUserId(targetFolderId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
            
            // 如果是文件夹删除记录，验证目标不是自身的子文件夹
            if (Constants.DELETE_TYPE_FOLDER.equals(record.getDeleteType())) {
                if (isDescendantFolder(targetFolderId, record.getFolderId())) {
                    throw new BusinessException(ErrorCode.RECYCLE_BIN_ORIGINAL_PATH_NOT_FOUND);
                }
            }
        }
        
        Map<String, Object> result = new HashMap<>();
        
        if (Constants.DELETE_TYPE_FILE.equals(record.getDeleteType())) {
            // 恢复文件
            File file = fileRepository.findByIdAndUserId(record.getFileId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
            
            // 检查目标位置是否已有同名文件（只检查正常状态的文件）
            List<File> existingFiles = fileRepository.findByUserIdAndFolderIdAndFileNameAndStatus(
                    userId, targetFolderId, file.getFileName(), Constants.STATUS_NORMAL);
            if (!existingFiles.isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_NAME_EXISTS);
            }
            
            // 验证文件物理存在
            String fullPath = localPath + file.getFilePath();
            if (!Files.exists(Paths.get(fullPath))) {
                throw new BusinessException(ErrorCode.RECYCLE_BIN_RECOVER_FAILED);
            }
            
            // 恢复文件
            file.setStatus(Constants.STATUS_NORMAL);
            file.setFolderId(targetFolderId);
            fileRepository.save(file);
            
            result.put("fileId", file.getId());
            result.put("fileName", file.getFileName());
            
        } else if (Constants.DELETE_TYPE_FOLDER.equals(record.getDeleteType())) {
            // 恢复文件夹
            Folder folder = folderRepository.findByIdAndUserId(record.getFolderId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
            
            // 检查目标位置是否已有同名文件夹
            if (folderRepository.existsByFolderNameAndParentIdAndUserIdAndStatus(
                    folder.getFolderName(), targetFolderId, userId, Constants.STATUS_NORMAL)) {
                throw new BusinessException(ErrorCode.FOLDER_NAME_EXISTS);
            }
            
            folder.setStatus(Constants.STATUS_NORMAL);
            folder.setParentId(targetFolderId);
            folderRepository.save(folder);
            
            result.put("folderId", folder.getId());
            result.put("folderName", folder.getFolderName());
        }
        
        // 删除回收站记录
        recycleBinRepository.delete(record);
        
        // 更新用户存储空间（恢复文件后需要重新计算）
        updateUserStorageUsed(userId);
        
        result.put("success", true);
        result.put("message", "恢复成功");
        
        return result;
    }
    
    @Override
    @Transactional
    public void permanentlyDelete(Long recycleBinId, Long userId) {
        RecycleBin record = recycleBinRepository.findById(recycleBinId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RECYCLE_BIN_RECORD_NOT_FOUND));
        
        // 验证用户权限
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        
        try {
            if (Constants.DELETE_TYPE_FILE.equals(record.getDeleteType())) {
                // 删除文件记录和物理文件
                File file = fileRepository.findByIdAndUserId(record.getFileId(), userId)
                        .orElse(null);
                
                if (file != null) {
                    // 检查是否有其他文件记录引用相同的物理文件
                    Integer referenceCount = fileRepository.countByFilePathExcludingId(
                            file.getFilePath(), file.getId(), Constants.STATUS_NORMAL);
                    
                    // 只有当没有其他引用时才删除物理文件
                    if (referenceCount == 0) {
                        deletePhysicalFile(file.getFilePath());
                    } else {
                        log.info("物理文件被其他文件引用，跳过删除: {}, 剩余引用数: {}", 
                                file.getFilePath(), referenceCount);
                    }
                    // 删除数据库记录
                    fileRepository.delete(file);
                }
                
            } else if (Constants.DELETE_TYPE_FOLDER.equals(record.getDeleteType())) {
                // 删除文件夹（包含所有子文件和子文件夹）
                deleteFolderRecursively(record.getFolderId(), userId);
            }
            
            // 删除回收站记录
            recycleBinRepository.delete(record);
            
        } catch (Exception e) {
            log.error("永久删除失败: recycleBinId={}", recycleBinId, e);
            throw new BusinessException(ErrorCode.RECYCLE_BIN_PERMANENT_DELETE_FAILED);
        }
    }
    
    @Override
    @Transactional
    public Map<String, Integer> clearRecycleBin(Long userId) {
        List<RecycleBin> records = recycleBinRepository.findByUserId(userId);
        
        int successCount = 0;
        int failCount = 0;
        
        for (RecycleBin record : records) {
            try {
                permanentlyDelete(record.getId(), userId);
                successCount++;
            } catch (Exception e) {
                log.error("清空回收站失败: recordId={}", record.getId(), e);
                failCount++;
            }
        }
        
        Map<String, Integer> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        return result;
    }
    
    @Override
    @Transactional
    public Map<String, Integer> cleanupExpiredFiles() {
        List<RecycleBin> expiredRecords = recycleBinRepository.findExpiredRecords(LocalDateTime.now());
        
        int successCount = 0;
        int failCount = 0;
        
        for (RecycleBin record : expiredRecords) {
            try {
                // 直接永久删除，不检查权限（因为是系统清理）
                if (Constants.DELETE_TYPE_FILE.equals(record.getDeleteType())) {
                    File file = fileRepository.findByIdAndUserId(record.getFileId(), record.getUserId())
                            .orElse(null);
                    
                    if (file != null) {
                        // 检查是否有其他文件记录引用相同的物理文件
                        Integer referenceCount = fileRepository.countByFilePathExcludingId(
                                file.getFilePath(), file.getId(), Constants.STATUS_NORMAL);
                        
                        if (referenceCount == 0) {
                            deletePhysicalFile(file.getFilePath());
                        }
                        fileRepository.delete(file);
                    }
                    
                } else if (Constants.DELETE_TYPE_FOLDER.equals(record.getDeleteType())) {
                    deleteFolderRecursively(record.getFolderId(), record.getUserId());
                }
                
                recycleBinRepository.delete(record);
                successCount++;
                
            } catch (Exception e) {
                log.error("清理过期文件失败: recordId={}", record.getId(), e);
                failCount++;
            }
        }
        
        Map<String, Integer> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        return result;
    }
    
    @Override
    public RecycleBinListResponse.StatsInfo getStats(Long userId) {
        List<RecycleBin> records = recycleBinRepository.findByUserId(userId);
        
        RecycleBinListResponse.StatsInfo stats = new RecycleBinListResponse.StatsInfo();
        
        // 统计文件数量
        long fileCount = records.stream()
                .filter(r -> Constants.DELETE_TYPE_FILE.equals(r.getDeleteType()))
                .count();
        
        // 统计文件夹数量
        long folderCount = records.stream()
                .filter(r -> Constants.DELETE_TYPE_FOLDER.equals(r.getDeleteType()))
                .count();
        
        // 统计总大小
        long totalSize = records.stream()
                .filter(r -> r.getFileSize() != null)
                .mapToLong(RecycleBin::getFileSize)
                .sum();
        
        // 统计即将过期数量（3天内过期）
        LocalDateTime soon = LocalDateTime.now().plusDays(EXPIRING_SOON_DAYS);
        long expiringSoonCount = records.stream()
                .filter(r -> r.getExpireTime().isAfter(LocalDateTime.now()) 
                        && r.getExpireTime().isBefore(soon))
                .count();
        
        stats.setFileCount(fileCount);
        stats.setFolderCount(folderCount);
        stats.setTotalSize(totalSize);
        stats.setTotalSizeStr(formatFileSize(totalSize));
        stats.setExpiringSoonCount(expiringSoonCount);
        
        return stats;
    }
    
    /**
     * 删除物理文件
     */
    private void deletePhysicalFile(String filePath) {
        if (filePath == null || filePath.isEmpty()) {
            return;
        }
        
        try {
            String fullPath = localPath + filePath;
            Path path = Paths.get(fullPath);
            Files.deleteIfExists(path);
            log.info("删除物理文件成功: {}", fullPath);
        } catch (IOException e) {
            log.warn("删除物理文件失败: {}", filePath, e);
            throw new BusinessException(ErrorCode.FILE_DELETE_ERROR);
        }
    }
    
    /**
     * 递归删除文件夹
     */
    private void deleteFolderRecursively(Long folderId, Long userId) {
        // 先删除该文件夹下的所有文件
        List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(userId, folderId, Constants.STATUS_NORMAL);
        for (File file : files) {
            // 检查是否有其他文件记录引用相同的物理文件
            Integer referenceCount = fileRepository.countByFilePathExcludingId(
                    file.getFilePath(), file.getId(), Constants.STATUS_NORMAL);
            
            if (referenceCount == 0) {
                deletePhysicalFile(file.getFilePath());
            }
            fileRepository.delete(file);
        }
        
        // 删除该文件夹下的所有子文件夹
        List<Folder> subFolders = folderRepository.findByUserIdAndParentId(userId, folderId);
        for (Folder subFolder : subFolders) {
            deleteFolderRecursively(subFolder.getId(), userId);
        }
        
        // 删除当前文件夹记录
        Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                .orElse(null);
        if (folder != null) {
            folderRepository.delete(folder);
        }
    }
    
    /**
     * 检查目标文件夹是否是源文件夹的子文件夹
     */
    private boolean isDescendantFolder(Long targetFolderId, Long sourceFolderId) {
        if (sourceFolderId == null || sourceFolderId.equals(Constants.ROOT_FOLDER_ID)) {
            return false;
        }
        
        Long currentId = targetFolderId;
        while (currentId != null && !currentId.equals(Constants.ROOT_FOLDER_ID)) {
            if (currentId.equals(sourceFolderId)) {
                return true;
            }
            Folder folder = folderRepository.findById(currentId)
                    .orElse(null);
            currentId = folder != null ? folder.getParentId() : Constants.ROOT_FOLDER_ID;
        }
        return false;
    }
    
    /**
     * 格式化文件大小
     */
    private String formatFileSize(Long size) {
        if (size == null || size == 0) {
            return "0 B";
        }
        
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        double fileSize = size.doubleValue();
        
        while (fileSize >= 1024 && unitIndex < units.length - 1) {
            fileSize /= 1024;
            unitIndex++;
        }
        
        return String.format("%.2f %s", fileSize, units[unitIndex]);
    }
    
    /**
     * 转换为详情响应
     */
    private RecycleBinDetailResponse convertToDetailResponse(RecycleBin record) {
        RecycleBinDetailResponse response = new RecycleBinDetailResponse();
        response.setId(record.getId());
        response.setFileId(record.getFileId());
        response.setFolderId(record.getFolderId());
        response.setDeleteType(record.getDeleteType());
        response.setFileName(record.getFileName());
        response.setOriginalPath(record.getOriginalPath());
        response.setFileSize(record.getFileSize());
        response.setFileSizeStr(formatFileSize(record.getFileSize()));
        // 获取父文件夹名称
        Long parentFolderId = record.getParentFolderId();
        response.setParentFolderId(parentFolderId);
        
        if (parentFolderId != null && !parentFolderId.equals(Constants.ROOT_FOLDER_ID)) {
            folderRepository.findByIdAndUserId(parentFolderId, record.getUserId())
                    .ifPresent(folder -> response.setParentFolderName(folder.getFolderName()));
        } else {
            response.setParentFolderName("根目录");
        }
        
        response.setExpireTime(formatDateTime(record.getExpireTime()));
        response.setDeletedAt(formatDateTime(record.getCreateTime()));
        response.setCreatedAt(formatDateTime(record.getCreateTime()));
        
        return response;
    }
    
    /**
     * 格式化日期时间
     */
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
    
    /**
     * 更新用户已用存储空间
     * 动态计算所有正常状态文件的总大小，并更新到 user 表
     */
    private void updateUserStorageUsed(Long userId) {
        try {
            Long totalSize = fileRepository.sumFileSizeByUserId(userId);
            if (totalSize == null) {
                totalSize = 0L;
            }
            
            // 更新 user 表的 storage_used 字段
            userRepository.updateStorageUsed(userId, totalSize);
            
            log.debug("更新用户存储空间: userId={}, storageUsed={}", userId, totalSize);
        } catch (Exception e) {
            log.error("更新用户存储空间失败: userId={}", userId, e);
            // 不抛出异常，避免影响主流程
        }
    }
}

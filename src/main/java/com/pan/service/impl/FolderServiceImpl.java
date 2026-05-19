package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.CreateFolderRequest;
import com.pan.dto.request.MoveFolderRequest;
import com.pan.dto.request.RenameFolderRequest;
import com.pan.dto.response.BreadcrumbResponse;
import com.pan.dto.response.FolderDetailResponse;
import com.pan.dto.response.FolderListResponse;
import com.pan.dto.response.FolderTreeResponse;
import com.pan.entity.File;
import com.pan.entity.Folder;
import com.pan.entity.RecycleBin;
import com.pan.repository.FileRepository;
import com.pan.repository.FolderRepository;
import com.pan.repository.RecycleBinRepository;
import com.pan.service.FolderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 文件夹服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FolderServiceImpl implements FolderService {

    private final FolderRepository folderRepository;
    private final FileRepository fileRepository;
    private final RecycleBinRepository recycleBinRepository;

    @Value("${pan.storage.local-path:D:/uploads}")
    private String localPath;

    @Override
    @Transactional
    public FolderDetailResponse createFolder(CreateFolderRequest request, Long userId) {
        String folderName = request.getFolderName().trim();
        Long parentId = request.getParentId() != null ? request.getParentId() : 0L;

        log.info("创建文件夹 - folderName: {}, parentId: {}, userId: {}", folderName, parentId, userId);

        // 验证父文件夹存在且属于当前用户
        if (!parentId.equals(0L)) {
            Folder parentFolder = folderRepository.findByIdAndUserId(parentId, userId)
                    .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                    .orElse(null);
            if (parentFolder == null) {
                log.warn("父文件夹不存在或无权限 - parentId: {}, userId: {}", parentId, userId);
                throw new BusinessException(ErrorCode.FOLDER_NOT_FOUND);
            }
        }

        // 验证同级目录下是否同名
        boolean exists = folderRepository.existsByFolderNameAndParentIdAndUserIdAndStatus(
                folderName, parentId, userId, Constants.STATUS_NORMAL);
        if (exists) {
            throw new BusinessException(ErrorCode.FOLDER_NAME_EXISTS);
        }

        // 计算文件夹路径
        String folderPath;
        if (parentId.equals(0L)) {
            folderPath = "/" + folderName;
        } else {
            Folder parentFolder = folderRepository.findById(parentId).orElse(null);
            folderPath = (parentFolder != null ? parentFolder.getFolderPath() : "") + "/" + folderName;
        }

        // 创建文件夹
        Folder folder = new Folder();
        folder.setFolderName(folderName);
        folder.setFolderPath(folderPath);
        folder.setParentId(parentId);
        folder.setUserId(userId);
        folder.setIsStarred(Constants.STARRED_NO);
        folder.setStatus(Constants.STATUS_NORMAL);

        folder = folderRepository.save(folder);

        return buildFolderDetailResponse(folder);
    }

    @Override
    public FolderListResponse listFolders(Long parentId, Long userId, Integer page, Integer size) {
        parentId = parentId != null ? parentId : 0L;

        // 验证父文件夹存在
        if (!parentId.equals(0L)) {
            folderRepository.findByIdAndUserId(parentId, userId)
                    .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
        }

        List<Folder> folders = folderRepository.findByUserIdAndParentIdAndStatus(
                userId, parentId, Constants.STATUS_NORMAL);

        List<FolderListResponse.FolderItem> items = folders.stream()
                .map(this::buildFolderItem)
                .collect(Collectors.toList());

        return FolderListResponse.builder()
                .list(items)
                .total((long) items.size())
                .page(page)
                .size(size)
                .build();
    }

    @Override
    public FolderDetailResponse getFolderDetail(Long folderId, Long userId) {
        Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

        return buildFolderDetailResponse(folder);
    }

    @Override
    @Transactional
    public void deleteFolder(Long folderId, Long userId) {
        Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

        // 递归收集所有待删除的文件夹ID
        List<Long> folderIdsToDelete = new ArrayList<>();
        folderIdsToDelete.add(folderId);
        collectSubFolderIds(folderId, userId, folderIdsToDelete);

        // 计算文件夹总大小（包括子文件和子文件夹）
        long totalSize = calculateFolderSize(folderId, userId);

        // 创建回收站记录（只为主文件夹创建一条记录）
        RecycleBin recycleBin = new RecycleBin();
        recycleBin.setFolderId(folderId);
        recycleBin.setFileName(folder.getFolderName());
        recycleBin.setFileSize(totalSize);
        recycleBin.setUserId(userId);
        recycleBin.setDeleteType(Constants.DELETE_TYPE_FOLDER);
        recycleBin.setExpireTime(LocalDateTime.now().plusDays(Constants.RECYCLEBin_DAYS));
        recycleBinRepository.save(recycleBin);

        // 批量移动到回收站
        folderRepository.batchMoveToRecycleBin(folderIdsToDelete, userId);

        log.info("用户 {} 删除文件夹 {} 及其 {} 个子文件夹", userId, folderId, folderIdsToDelete.size() - 1);
    }

    @Override
    @Transactional
    public Map<String, Integer> batchDeleteFolders(Long[] folderIds, Long userId) {
        int successCount = 0;
        int failCount = 0;

        for (Long folderId : folderIds) {
            try {
                deleteFolder(folderId, userId);
                successCount++;
            } catch (Exception e) {
                log.error("删除文件夹 {} 失败", folderId, e);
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
    public void moveFolder(MoveFolderRequest request, Long userId) {
        Long targetParentId = request.getTargetParentId();
        Long[] folderIds = request.getFolderIds();

        // 验证目标文件夹
        if (!targetParentId.equals(0L)) {
            folderRepository.findByIdAndUserId(targetParentId, userId)
                    .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
        }

        // 递归收集所有被移动的文件夹及其子文件夹
        Collection<Long> allMovingFolderIds = new HashSet<>();
        for (Long folderId : folderIds) {
            allMovingFolderIds.add(folderId);
            collectSubFolderIds(folderId, userId, allMovingFolderIds);
        }

        // 检查不能移动到自身或子文件夹
        if (allMovingFolderIds.contains(targetParentId)) {
            throw new BusinessException(ErrorCode.FOLDER_CANNOT_MOVE_TO_SELF);
        }

        for (Long folderId : folderIds) {
            Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                    .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

            // 验证目标位置无同名文件夹
            boolean exists = folderRepository.existsByFolderNameAndParentIdAndUserIdAndStatus(
                    folder.getFolderName(), targetParentId, userId, Constants.STATUS_NORMAL);
            if (exists) {
                throw new BusinessException(ErrorCode.FOLDER_NAME_EXISTS);
            }

            // 更新父文件夹
            folder.setParentId(targetParentId);

            // 更新文件夹路径
            String newPath;
            if (targetParentId.equals(0L)) {
                newPath = "/" + folder.getFolderName();
            } else {
                Folder parentFolder = folderRepository.findById(targetParentId).orElse(null);
                newPath = (parentFolder != null ? parentFolder.getFolderPath() : "") + "/" + folder.getFolderName();
            }
            folder.setFolderPath(newPath);

            folderRepository.save(folder);

            // 递归更新所有子文件夹路径
            updateSubFolderPaths(folderId, newPath, userId);
        }

        log.info("用户 {} 移动 {} 个文件夹到 {}", userId, folderIds.length, targetParentId);
    }

    @Override
    @Transactional
    public FolderDetailResponse renameFolder(RenameFolderRequest request, Long userId) {
        String newFolderName = request.getNewFolderName().trim();

        Folder folder = folderRepository.findByIdAndUserId(request.getId(), userId)
                .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

        // 验证同级目录下是否同名
        boolean exists = folderRepository.existsByFolderNameAndParentIdAndUserIdAndStatus(
                newFolderName, folder.getParentId(), userId, Constants.STATUS_NORMAL);
        if (exists && !folder.getFolderName().equals(newFolderName)) {
            throw new BusinessException(ErrorCode.FOLDER_NAME_EXISTS);
        }

        String oldName = folder.getFolderName();
        String oldPath = folder.getFolderPath();
        folder.setFolderName(newFolderName);

        // 更新路径
        String newPath;
        if (folder.getParentId().equals(0L)) {
            newPath = "/" + newFolderName;
        } else {
            Folder parentFolder = folderRepository.findById(folder.getParentId()).orElse(null);
            newPath = (parentFolder != null ? parentFolder.getFolderPath() : "") + "/" + newFolderName;
        }
        folder.setFolderPath(newPath);

        folder = folderRepository.save(folder);

        // 递归更新所有子文件夹路径
        if (!oldPath.equals(newPath)) {
            updateSubFolderPaths(folder.getId(), newPath, userId);
        }

        log.info("用户 {} 重命名文件夹 {} -> {}", userId, oldName, newFolderName);
        return buildFolderDetailResponse(folder);
    }

    @Override
    @Transactional
    public FolderDetailResponse toggleStar(Long folderId, Long userId) {
        Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

        folder.setIsStarred(folder.getIsStarred().equals(Constants.STARRED_YES)
                ? Constants.STARRED_NO : Constants.STARRED_YES);

        folder = folderRepository.save(folder);
        return buildFolderDetailResponse(folder);
    }

    @Override
    public FolderListResponse getStarredFolders(Long userId, Integer page, Integer size) {
        List<Folder> folders = folderRepository.findByUserIdAndIsStarredAndStatus(
                userId, Constants.STARRED_YES, Constants.STATUS_NORMAL);

        List<FolderListResponse.FolderItem> items = folders.stream()
                .map(this::buildFolderItem)
                .collect(Collectors.toList());

        return FolderListResponse.builder()
                .list(items)
                .total((long) items.size())
                .page(page)
                .size(size)
                .build();
    }

    @Override
    public FolderListResponse searchFolders(String keyword, Long userId, Long parentId, Integer page, Integer size) {
        Page<Folder> folderPage = folderRepository.searchByName(
                userId, keyword.trim(),
                PageRequest.of(page - 1, size));

        List<FolderListResponse.FolderItem> items = folderPage.getContent().stream()
                .filter(f -> parentId == null || parentId == 0L || f.getParentId().equals(parentId))
                .map(this::buildFolderItem)
                .collect(Collectors.toList());

        return FolderListResponse.builder()
                .list(items)
                .total(folderPage.getTotalElements())
                .page(page)
                .size(size)
                .build();
    }

    @Override
    public BreadcrumbResponse getBreadcrumb(Long folderId, Long userId) {
        List<BreadcrumbResponse.BreadcrumbItem> breadcrumbs = new ArrayList<>();

        // 根目录
        breadcrumbs.add(BreadcrumbResponse.BreadcrumbItem.builder()
                .id(0L)
                .folderName("全部文件")
                .build());

        if (folderId != null && !folderId.equals(0L)) {
            List<Long> pathIds = new ArrayList<>();
            Long currentId = folderId;

            // 递归收集路径上的所有文件夹ID
            while (currentId != null && !currentId.equals(0L)) {
                Folder folder = folderRepository.findByIdAndUserId(currentId, userId)
                        .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                        .orElse(null);
                if (folder == null) break;
                pathIds.add(0, folder.getId());
                currentId = folder.getParentId();
            }

            // 查询所有路径文件夹
            List<Folder> folders = folderRepository.findByIds(pathIds);
            Map<Long, Folder> folderMap = folders.stream()
                    .collect(Collectors.toMap(Folder::getId, f -> f));

            for (Long id : pathIds) {
                Folder folder = folderMap.get(id);
                if (folder != null) {
                    breadcrumbs.add(BreadcrumbResponse.BreadcrumbItem.builder()
                            .id(folder.getId())
                            .folderName(folder.getFolderName())
                            .build());
                }
            }
        }

        return BreadcrumbResponse.builder()
                .breadcrumbs(breadcrumbs)
                .build();
    }

    @Override
    public FolderTreeResponse getFolderTree(Long userId) {
        List<Folder> allFolders = folderRepository.findByUserIdAndStatus(userId, Constants.STATUS_NORMAL);

        // 构建树形结构
        Map<Long, List<Folder>> parentIdMap = allFolders.stream()
                .collect(Collectors.groupingBy(Folder::getParentId));

        List<FolderTreeResponse.FolderTreeNode> rootNodes = buildTreeNodes(
                parentIdMap.getOrDefault(0L, Collections.emptyList()),
                parentIdMap);

        return FolderTreeResponse.builder()
                .tree(rootNodes)
                .build();
    }

    /**
     * 计算文件夹总大小（包括所有子文件和子文件夹）
     */
    private long calculateFolderSize(Long folderId, Long userId) {
        long totalSize = 0;
        
        // 累加当前文件夹中所有文件的大小
        List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(userId, folderId, Constants.STATUS_NORMAL);
        for (File file : files) {
            totalSize += file.getFileSize() != null ? file.getFileSize() : 0;
        }
        
        // 递归累加所有子文件夹的大小
        List<Long> subFolderIds = folderRepository.findSubFolderIds(userId, Collections.singletonList(folderId));
        for (Long subFolderId : subFolderIds) {
            totalSize += calculateFolderSize(subFolderId, userId);
        }
        
        return totalSize;
    }

    /**
     * 递归收集所有子文件夹ID
     */
    private void collectSubFolderIds(Long parentId, Long userId, Collection<Long> result) {
        List<Long> subIds = folderRepository.findSubFolderIds(userId, Collections.singletonList(parentId));
        for (Long subId : subIds) {
            result.add(subId);
            collectSubFolderIds(subId, userId, result);
        }
    }


    private void updateSubFolderPaths(Long parentId, String parentPath, Long userId) {
        List<Folder> subFolders = folderRepository.findByUserIdAndParentIdAndStatus(
                userId, parentId, Constants.STATUS_NORMAL);

        for (Folder subFolder : subFolders) {
            String newPath = parentPath + "/" + subFolder.getFolderName();
            subFolder.setFolderPath(newPath);
            folderRepository.save(subFolder);
            updateSubFolderPaths(subFolder.getId(), newPath, userId);
        }
    }

    /**
     * 构建文件夹详情响应
     */
    private FolderDetailResponse buildFolderDetailResponse(Folder folder) {
        Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);
        Integer subFolderCount = folderRepository.countSubFolders(folder.getId());

        return FolderDetailResponse.builder()
                .id(folder.getId())
                .folderName(folder.getFolderName())
                .folderPath(folder.getFolderPath())
                .parentId(folder.getParentId())
                .isStarred(folder.getIsStarred())
                .fileCount(fileCount != null ? fileCount : 0)
                .subFolderCount(subFolderCount != null ? subFolderCount : 0)
                .createdAt(folder.getCreateTime())
                .updatedAt(folder.getUpdateTime())
                .build();
    }

    /**
     * 构建文件夹列表项
     */
    private FolderListResponse.FolderItem buildFolderItem(Folder folder) {
        Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);

        return FolderListResponse.FolderItem.builder()
                .id(folder.getId())
                .folderName(folder.getFolderName())
                .folderPath(folder.getFolderPath())
                .parentId(folder.getParentId())
                .isStarred(folder.getIsStarred())
                .fileCount(fileCount != null ? fileCount : 0)
                .createdAt(folder.getCreateTime())
                .updatedAt(folder.getUpdateTime())
                .build();
    }

    /**
     * 构建树形节点
     */
    private List<FolderTreeResponse.FolderTreeNode> buildTreeNodes(
            List<Folder> folders, Map<Long, List<Folder>> parentIdMap) {
        return folders.stream()
                .map(folder -> FolderTreeResponse.FolderTreeNode.builder()
                        .id(folder.getId())
                        .folderName(folder.getFolderName())
                        .parentId(folder.getParentId())
                        .children(buildTreeNodes(
                                parentIdMap.getOrDefault(folder.getId(), Collections.emptyList()),
                                parentIdMap))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Long copyFolderFromShare(Long sourceFolderId, Long targetParentId, Long userId) {
        // 查询源文件夹
        Folder sourceFolder = folderRepository.findById(sourceFolderId)
                .orElse(null);
        if (sourceFolder == null || !Constants.STATUS_NORMAL.equals(sourceFolder.getStatus())) {
            return null;
        }

        // 防止循环引用：检查目标文件夹是否是源文件夹的子文件夹
        if (targetParentId != null && !targetParentId.equals(Constants.ROOT_FOLDER_ID)) {
            Folder targetFolder = folderRepository.findById(targetParentId).orElse(null);
            if (targetFolder != null) {
                // 检查目标文件夹是否在当前源文件夹的子树中
                if (isDescendantFolder(targetFolder.getId(), sourceFolderId)) {
                    log.warn("检测到循环引用：无法将文件夹 {} 复制到其子文件夹 {} 中", sourceFolderId, targetParentId);
                    return null;
                }
            }
        }

        // 获取父文件夹路径
        String parentPath = "/";
        if (!targetParentId.equals(Constants.ROOT_FOLDER_ID)) {
            Folder parentFolder = folderRepository.findById(targetParentId).orElse(null);
            if (parentFolder != null) {
                parentPath = parentFolder.getFolderPath();
            }
        }

        // 创建目标文件夹
        Folder newFolder = new Folder();
        newFolder.setUserId(userId);
        newFolder.setFolderName(sourceFolder.getFolderName());
        newFolder.setParentId(targetParentId);
        newFolder.setFolderPath(parentPath + "/" + sourceFolder.getFolderName());
        newFolder.setCreateTime(LocalDateTime.now());
        newFolder.setUpdateTime(LocalDateTime.now());
        newFolder.setStatus(Constants.STATUS_NORMAL);

        Folder savedFolder = folderRepository.save(newFolder);
        Long newFolderId = savedFolder.getId();

        // 递归复制子文件夹（使用源文件夹的userId查询）
        List<Folder> childFolders = folderRepository.findByUserIdAndParentIdAndStatus(
                sourceFolder.getUserId(), sourceFolderId, Constants.STATUS_NORMAL);
        for (Folder childFolder : childFolders) {
            // 递归复制子文件夹，保持传递目标userId
            copyFolderFromShare(childFolder.getId(), newFolderId, userId);
        }

        // 复制文件
        List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(
                sourceFolder.getUserId(), sourceFolderId, Constants.STATUS_NORMAL);
        for (File file : files) {
            File newFile = new File();
            newFile.setUserId(userId);
            newFile.setFileName(file.getFileName());
            newFile.setFilePath(file.getFilePath());
            newFile.setFileSize(file.getFileSize());
            newFile.setFileType(file.getFileType());
            newFile.setFileExt(file.getFileExt());
            newFile.setFileMd5(file.getFileMd5());
            newFile.setFolderId(newFolderId);
            newFile.setStatus(Constants.STATUS_NORMAL);
            newFile.setCreateTime(LocalDateTime.now());
            newFile.setUpdateTime(LocalDateTime.now());
            fileRepository.save(newFile);
        }

        return newFolderId;
    }

    @Override
    public void downloadFolder(Long folderId, Long userId, HttpServletResponse response) {
        // 1. 获取文件夹信息并校验
        Folder rootFolder = folderRepository.findByIdAndUserId(folderId, userId)
                .filter(f -> f.getStatus().equals(Constants.STATUS_NORMAL))
                .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));

        // 2. 一次查询所有子孙文件夹（解决 N+1 问题）
        List<Folder> allFolders = folderRepository.findDescendantsByPath(userId, rootFolder.getFolderPath());
        if (allFolders.isEmpty()) {
            allFolders = new ArrayList<>();
            allFolders.add(rootFolder);
        } else if (allFolders.stream().noneMatch(f -> f.getId().equals(folderId))) {
            // 确保根文件夹在列表中
            allFolders.add(0, rootFolder);
        }

        // 3. 一次查询所有相关文件
        List<Long> folderIds = allFolders.stream().map(Folder::getId).collect(Collectors.toList());
        List<File> allFiles = fileRepository.findByFolderIdsAndStatus(folderIds, Constants.STATUS_NORMAL);

        // 4. 内存中建立映射（folderId → 文件列表，parentId → 子文件夹列表）
        Map<Long, List<File>> filesByFolderId = allFiles.stream()
                .collect(Collectors.groupingBy(File::getFolderId));
        Map<Long, List<Folder>> subFoldersByParentId = allFolders.stream()
                .collect(Collectors.groupingBy(Folder::getParentId));

        // 5. 流式写入 response（不落盘）
        try {
            response.setContentType("application/zip");
            response.setCharacterEncoding("UTF-8");
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"" + encodeFileName(rootFolder.getFolderName() + ".zip") + "\"");

            try (ZipOutputStream zos = new ZipOutputStream(response.getOutputStream())) {
                // 从根文件夹开始递归写入，使用 Set 跟踪已添加的 entry
                java.util.Set<String> addedEntries = new java.util.HashSet<>();
                writeFolderToZip(zos, rootFolder, "", filesByFolderId, subFoldersByParentId, addedEntries);
            }
        } catch (java.io.IOException e) {
            // 区分客户端断开和其他 IO 错误
            String errorMsg = e.getMessage();
            if (errorMsg != null && (errorMsg.contains("Connection reset") || 
                                     errorMsg.contains("Broken pipe") ||
                                     errorMsg.contains("断开的管道"))) {
                // 客户端断开连接（正常情况，如用户取消下载）
                log.warn("文件夹下载被客户端中断: folderId={}, userId={}", folderId, userId);
            } else {
                // 其他 IO 错误（文件不存在、磁盘满等）
                log.error("文件夹打包流式写入失败: folderId={}, userId={}", folderId, userId, e);
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "文件夹打包失败，请稍后重试");
            }
        }
    }

    /**
     * 递归写入文件夹到 ZIP（基于内存映射，无数据库查询）
     */
    private void writeFolderToZip(
            ZipOutputStream zos,
            Folder folder,
            String parentPath,
            Map<Long, List<File>> filesByFolderId,
            Map<Long, List<Folder>> subFoldersByParentId,
            java.util.Set<String> addedEntries) throws IOException {

        String currentPath = parentPath.isEmpty() ? folder.getFolderName() : parentPath + "/" + folder.getFolderName();

        // 写入当前文件夹中的文件
        List<File> files = filesByFolderId.getOrDefault(folder.getId(), Collections.emptyList());
        for (File file : files) {
            String fullPath = localPath + file.getFilePath();
            java.io.File physicalFile = new java.io.File(fullPath);

            if (physicalFile.exists() && physicalFile.isFile()) {
                String entryName = currentPath + "/" + file.getFileName();
                
                // 检查是否已经添加过该 entry（防止重复）
                if (addedEntries.contains(entryName)) {
                    log.warn("跳过重复的 ZIP entry: {}", entryName);
                    continue;
                }
                
                ZipEntry entry = new ZipEntry(entryName);
                entry.setSize(physicalFile.length());
                zos.putNextEntry(entry);

                try (FileInputStream fis = new FileInputStream(physicalFile)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = fis.read(buffer)) != -1) {
                        zos.write(buffer, 0, bytesRead);
                    }
                }
                zos.closeEntry();
                addedEntries.add(entryName);  // 标记为已添加
                zos.flush();  // 每写完一个文件刷新到客户端
            }
        }

        // 递归处理子文件夹（从内存映射中获取，无需数据库查询）
        List<Folder> subFolders = subFoldersByParentId.getOrDefault(folder.getId(), Collections.emptyList());
        for (Folder subFolder : subFolders) {
            writeFolderToZip(zos, subFolder, currentPath, filesByFolderId, subFoldersByParentId, addedEntries);
        }
    }

    /**
     * 编码文件名（支持中文）
     */
    private String encodeFileName(String fileName) {
        try {
            return java.net.URLEncoder.encode(fileName, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }

    /**
     * 检查 targetFolderId 是否是 sourceFolderId 的子孙文件夹
     * 用于防止循环引用
     */
    private boolean isDescendantFolder(Long targetFolderId, Long sourceFolderId) {
        if (targetFolderId == null || sourceFolderId == null) {
            return false;
        }
        
        // 如果相等，说明是同一个文件夹
        if (targetFolderId.equals(sourceFolderId)) {
            return true;
        }
        
        // 使用循环向上查找父文件夹，避免递归导致的栈溢出
        Long currentId = targetFolderId;
        int maxDepth = 100; // 最大深度限制
        int depth = 0;
        
        while (currentId != null && depth < maxDepth) {
            Folder folder = folderRepository.findById(currentId).orElse(null);
            if (folder == null) {
                return false;
            }
            
            // 找到源文件夹，说明目标在源的子树中
            if (currentId.equals(sourceFolderId)) {
                return true;
            }

            currentId = folder.getParentId();
            depth++;
        }
        
        return false;
    }
}


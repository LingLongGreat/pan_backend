package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.AccessShareRequest;
import com.pan.dto.request.CreateShareRequest;
import com.pan.dto.request.SaveShareFilesRequest;
import com.pan.dto.request.UpdateShareRequest;
import com.pan.dto.response.*;
import com.pan.entity.File;
import com.pan.entity.Folder;
import com.pan.entity.Share;
import com.pan.entity.ShareItem;
import com.pan.repository.FileRepository;
import com.pan.repository.FolderRepository;
import com.pan.repository.ShareItemRepository;
import com.pan.repository.ShareRepository;
import com.pan.service.FileService;
import com.pan.service.FolderService;
import com.pan.service.ShareService;
import com.pan.util.PanFileUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class ShareServiceImpl implements ShareService {

    private final ShareRepository shareRepository;
    private final ShareItemRepository shareItemRepository;
    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final FileService fileService;
    private final FolderService folderService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${pan.storage.local-path:D:/uploads}")
    private String localPath;

    private static final String SHARE_CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    @Override
    @Transactional
    public CreateShareResponse createShare(CreateShareRequest request, Long userId) {
        // 验证并收集要分享的资源
        List<ShareItem> shareItems = new ArrayList<>();

        if (request.getShareType().equals(Constants.SHARE_TYPE_FILE)) {
            // 单文件分享
            if (request.getFileId() == null) {
                throw new BusinessException(ErrorCode.PARAM_ERROR);
            }
            File file = fileRepository.findByIdAndUserId(request.getFileId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
            if (!file.getStatus().equals(Constants.STATUS_NORMAL)) {
                throw new BusinessException(ErrorCode.PARAM_ERROR);
            }
            shareItems.add(createShareItem(null, request.getFileId(), Constants.SHARE_ITEM_TYPE_FILE));
        } else if (request.getShareType().equals(Constants.SHARE_TYPE_FOLDER)) {
            // 单文件夹分享
            if (request.getFolderId() == null || request.getFolderId().equals(Constants.ROOT_FOLDER_ID)) {
                throw new BusinessException(ErrorCode.PARAM_ERROR);
            }
            Folder folder = folderRepository.findByIdAndUserId(request.getFolderId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
            if (!folder.getStatus().equals(Constants.STATUS_NORMAL)) {
                throw new BusinessException(ErrorCode.PARAM_ERROR);
            }
            shareItems.add(createShareItem(request.getFolderId(), null, Constants.SHARE_ITEM_TYPE_FOLDER));
        } else if (request.getShareType().equals(Constants.SHARE_TYPE_MIXED)) {
            // 混合分享（多个文件/文件夹）
            if ((request.getFileIds() == null || request.getFileIds().isEmpty()) &&
                (request.getFolderIds() == null || request.getFolderIds().isEmpty())) {
                throw new BusinessException(ErrorCode.PARAM_ERROR);
            }

            // 验证文件
            if (request.getFileIds() != null && !request.getFileIds().isEmpty()) {
                for (Long fileId : request.getFileIds()) {
                    File file = fileRepository.findByIdAndUserId(fileId, userId)
                            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
                    if (!file.getStatus().equals(Constants.STATUS_NORMAL)) {
                        throw new BusinessException(ErrorCode.PARAM_ERROR);
                    }
                    shareItems.add(createShareItem(null, fileId, Constants.SHARE_ITEM_TYPE_FILE));
                }
            }

            // 验证文件夹
            if (request.getFolderIds() != null && !request.getFolderIds().isEmpty()) {
                for (Long folderId : request.getFolderIds()) {
                    if (folderId.equals(Constants.ROOT_FOLDER_ID)) {
                        throw new BusinessException(ErrorCode.PARAM_ERROR);
                    }
                    Folder folder = folderRepository.findByIdAndUserId(folderId, userId)
                            .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
                    if (!folder.getStatus().equals(Constants.STATUS_NORMAL)) {
                        throw new BusinessException(ErrorCode.PARAM_ERROR);
                    }
                    shareItems.add(createShareItem(folderId, null, Constants.SHARE_ITEM_TYPE_FOLDER));
                }
            }
        }

        // 生成唯一分享码
        String shareCode = generateUniqueShareCode();

        // 构建分享实体
        Share share = new Share();
        share.setShareCode(shareCode);
        share.setShareType(request.getShareType());
        share.setUserId(userId);
        share.setStatus(Constants.STATUS_NORMAL);

        // 设置密码
        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            share.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        // 设置过期时间
        if (request.getExpireDays() != null && request.getExpireDays() > 0) {
            share.setExpireTime(LocalDateTime.now().plusDays(request.getExpireDays()));
        }

        Share savedShare = shareRepository.save(share);

        // 保存分享项
        for (ShareItem item : shareItems) {
            item.setShareId(savedShare.getId());
            shareItemRepository.save(item);
        }

        // 构建响应
        CreateShareResponse response = new CreateShareResponse();
        response.setId(savedShare.getId());
        response.setShareCode(savedShare.getShareCode());
        response.setShareUrl("/share/" + savedShare.getShareCode());
        response.setShareType(savedShare.getShareType());
        response.setHasPassword(request.getPassword() != null && !request.getPassword().isEmpty());
        response.setExpireTime(savedShare.getExpireTime());
        response.setCreatedAt(savedShare.getCreateTime());
        response.setItemCount(shareItems.size());

        return response;
    }

    private ShareItem createShareItem(Long folderId, Long fileId, Integer itemType) {
        ShareItem item = new ShareItem();
        item.setFolderId(folderId);
        item.setFileId(fileId);
        item.setItemType(itemType);
        return item;
    }

    @Override
    public ShareListResponse getMyShares(Long userId, Integer page, Integer size) {
        page = page == null || page < 1 ? 1 : page;
        size = size == null || size < 1 ? 10 : Math.min(size, 50);

        int offset = (page - 1) * size;

        List<Share> shares = shareRepository.findByUserIdAndStatus(userId, Constants.STATUS_NORMAL);
        int total = shares.size();

        // 分页
        List<Share> pagedShares = shares.stream()
                .skip(offset)
                .limit(size)
                .toList();

        List<ShareListResponse.ShareItem> list = new ArrayList<>();
        for (Share share : pagedShares) {
            ShareListResponse.ShareItem item = new ShareListResponse.ShareItem();
            item.setId(share.getId());
            item.setShareCode(share.getShareCode());
            item.setShareType(share.getShareType());
            item.setHasPassword(share.getPassword() != null && !share.getPassword().isEmpty());
            item.setExpireTime(share.getExpireTime());
            item.setViewCount(share.getViewCount());
            item.setDownloadCount(share.getDownloadCount());
            item.setCreatedAt(share.getCreateTime());

            // 获取分享项数量
            Integer itemCount = shareItemRepository.countByShareId(share.getId());
            item.setItemCount(itemCount);

            // 获取文件/文件夹名称（统一从 share_item 表获取）
            List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
            if (!shareItems.isEmpty()) {
                ShareItem firstItem = shareItems.get(0);
                if (firstItem.getFileId() != null) {
                    fileRepository.findById(firstItem.getFileId()).ifPresent(file -> {
                        item.setFileName(file.getFileName());
                        item.setFileSize(file.getFileSize());
                        item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                    });
                } else if (firstItem.getFolderId() != null) {
                    folderRepository.findById(firstItem.getFolderId()).ifPresent(folder -> {
                        item.setFileName(folder.getFolderName());
                    });
                }
            }

            list.add(item);
        }

        ShareListResponse response = new ShareListResponse();
        response.setList(list);
        response.setTotal((long) total);
        response.setPage(page);
        response.setSize(size);

        return response;
    }

    @Override
    public ShareDetailResponse getShareDetail(Long shareId, Long userId) {
        Share share = shareRepository.findById(shareId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        if (!share.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "无权限查看此分享");
        }

        ShareDetailResponse response = buildShareDetailResponse(share);
        return response;
    }

    @Override
    @Transactional
    public UpdateShareResponse updateShare(Long shareId, UpdateShareRequest request, Long userId) {
        Share share = shareRepository.findById(shareId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        if (!share.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "无权限修改此分享");
        }

        // 更新密码
        if (request.getPassword() != null) {
            if (request.getPassword().isEmpty()) {
                share.setPassword(null);
            } else {
                share.setPassword(passwordEncoder.encode(request.getPassword()));
            }
        }

        // 更新过期时间
        if (request.getExpireDays() != null) {
            if (request.getExpireDays() == 0) {
                share.setExpireTime(null);
            } else {
                share.setExpireTime(LocalDateTime.now().plusDays(request.getExpireDays()));
            }
        }

        Share updatedShare = shareRepository.save(share);

        UpdateShareResponse response = new UpdateShareResponse();
        response.setId(updatedShare.getId());
        response.setShareCode(updatedShare.getShareCode());
        response.setHasPassword(updatedShare.getPassword() != null && !updatedShare.getPassword().isEmpty());
        response.setExpireTime(updatedShare.getExpireTime());
        response.setUpdatedAt(updatedShare.getUpdateTime());

        return response;
    }

    @Override
    @Transactional
    public void deleteShare(Long shareId, Long userId) {
        Share share = shareRepository.findById(shareId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        if (!share.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "无权限删除此分享");
        }

        // 删除分享项
        shareItemRepository.deleteByShareId(shareId);

        share.setStatus(Constants.STATUS_DISABLED);
        shareRepository.save(share);
    }

    @Override
    @Transactional
    public ShareAccessResponse accessShare(AccessShareRequest request) {
        Share share = shareRepository.findByShareCode(request.getShareCode())
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        // 验证状态
        if (!share.getStatus().equals(Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
        }

        // 验证过期时间
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SHARE_EXPIRED);
        }

        // 验证密码
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            if (request.getPassword() == null || request.getPassword().isEmpty()) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR.getCode(), "请输入访问密码");
            }
            if (!passwordEncoder.matches(request.getPassword(), share.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR);
            }
        }

        // 更新浏览次数
        share.setViewCount(share.getViewCount() + 1);
        shareRepository.save(share);

        // 构建响应
        ShareAccessResponse response = new ShareAccessResponse();
        response.setShareCode(share.getShareCode());
        response.setShareType(share.getShareType());
        response.setHasPassword(share.getPassword() != null && !share.getPassword().isEmpty());
        response.setViewCount(share.getViewCount());
        response.setCreatedAt(share.getCreateTime());

        // 从 share_item 获取文件/文件夹信息
        List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
        if (!shareItems.isEmpty()) {
            ShareItem firstItem = shareItems.get(0);
            if (firstItem.getFileId() != null) {
                response.setFileId(firstItem.getFileId());
                fileRepository.findById(firstItem.getFileId()).ifPresent(file -> {
                    response.setFileName(file.getFileName());
                    response.setFileSize(file.getFileSize());
                    response.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                    response.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                    response.setFileExt(file.getFileExt());
                });
            } else if (firstItem.getFolderId() != null) {
                response.setFolderId(firstItem.getFolderId());
            }
        }

        return response;
    }

    @Override
    @Transactional
    public ShareFilesResponse getShareFiles(String shareCode, AccessShareRequest request, Integer page, Integer size) {
        page = page == null || page < 1 ? 1 : page;
        size = size == null || size < 1 ? 20 : Math.min(size, 100);

        Share share = shareRepository.findByShareCode(shareCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        // 验证状态
        if (!share.getStatus().equals(Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
        }

        // 验证过期时间
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SHARE_EXPIRED);
        }

        // 验证密码
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            if (request.getPassword() == null || request.getPassword().isEmpty()) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR.getCode(), "请输入访问密码");
            }
            if (!passwordEncoder.matches(request.getPassword(), share.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR);
            }
        }

        // 注意：不在此处更新浏览次数，避免与 accessShare 重复计数
        // 浏览次数仅在 accessShare 方法中统计

        ShareFilesResponse response = new ShareFilesResponse();

        // 分享信息
        ShareFilesResponse.ShareInfo shareInfo = new ShareFilesResponse.ShareInfo();
        shareInfo.setShareCode(share.getShareCode());
        shareInfo.setShareType(share.getShareType());
        shareInfo.setViewCount(share.getViewCount());
        
        // 从 share_item 获取文件夹名称（如果是单文件夹分享）
        if (share.getShareType().equals(Constants.SHARE_TYPE_FOLDER)) {
            List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
            if (!shareItems.isEmpty() && shareItems.get(0).getFolderId() != null) {
                folderRepository.findById(shareItems.get(0).getFolderId()).ifPresent(folder -> {
                    shareInfo.setFolderName(folder.getFolderName());
                });
            }
        }
        response.setShareInfo(shareInfo);

        // 文件列表
        List<ShareFilesResponse.FileItem> fileItems = new ArrayList<>();
        List<ShareFilesResponse.FolderItem> folderItems = new ArrayList<>();

        // 获取分享项
        List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());

        if (share.getShareType().equals(Constants.SHARE_TYPE_FILE)) {
            // 单文件分享
            if (!shareItems.isEmpty() && shareItems.get(0).getFileId() != null) {
                Long fileId = shareItems.get(0).getFileId();
                fileRepository.findById(fileId).ifPresent(file -> {
                    if (file.getStatus().equals(Constants.STATUS_NORMAL)) {
                        ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                        item.setId(file.getId());
                        item.setFileName(file.getFileName());
                        item.setFileSize(file.getFileSize());
                        item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                        item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                        item.setFileExt(file.getFileExt());
                        fileItems.add(item);
                    }
                });
            }
        } else if (share.getShareType().equals(Constants.SHARE_TYPE_FOLDER)) {
            // 单文件夹分享
            Long folderId = shareItems.get(0).getFolderId();

            // 获取文件列表
            List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(
                    share.getUserId(), folderId, Constants.STATUS_NORMAL);
            for (File file : files) {
                ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                item.setId(file.getId());
                item.setFileName(file.getFileName());
                item.setFileSize(file.getFileSize());
                item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                item.setFileExt(file.getFileExt());
                fileItems.add(item);
            }

            // 获取子文件夹列表
            List<Folder> folders = folderRepository.findByUserIdAndParentIdAndStatus(
                    share.getUserId(), folderId, Constants.STATUS_NORMAL);
            for (Folder folder : folders) {
                ShareFilesResponse.FolderItem item = new ShareFilesResponse.FolderItem();
                item.setId(folder.getId());
                item.setFolderName(folder.getFolderName());
                // 统计文件数量
                Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);
                item.setFileCount(fileCount != null ? fileCount.longValue() : 0L);
                folderItems.add(item);
            }
        } else if (share.getShareType().equals(Constants.SHARE_TYPE_MIXED)) {
            // 混合分享（多个文件/文件夹）
            for (ShareItem shareItem : shareItems) {
                if (shareItem.getItemType().equals(Constants.SHARE_ITEM_TYPE_FILE) && shareItem.getFileId() != null) {
                    // 添加文件
                    fileRepository.findById(shareItem.getFileId()).ifPresent(file -> {
                        if (file.getStatus().equals(Constants.STATUS_NORMAL)) {
                            ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                            item.setId(file.getId());
                            item.setFileName(file.getFileName());
                            item.setFileSize(file.getFileSize());
                            item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                            item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                            item.setFileExt(file.getFileExt());
                            fileItems.add(item);
                        }
                    });
                } else if (shareItem.getItemType().equals(Constants.SHARE_ITEM_TYPE_FOLDER) && shareItem.getFolderId() != null) {
                    // 添加文件夹
                    folderRepository.findById(shareItem.getFolderId()).ifPresent(folder -> {
                        if (folder.getStatus().equals(Constants.STATUS_NORMAL)) {
                            ShareFilesResponse.FolderItem item = new ShareFilesResponse.FolderItem();
                            item.setId(folder.getId());
                            item.setFolderName(folder.getFolderName());
                            // 统计文件数量
                            Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);
                            item.setFileCount(fileCount != null ? fileCount.longValue() : 0L);
                            folderItems.add(item);
                        }
                    });
                }
            }
        }

        int offset = (page - 1) * size;
        int total = fileItems.size() + folderItems.size();

        response.setFileList(fileItems.stream().skip(offset).limit(size).collect(Collectors.toList()));
        if (fileItems.size() > size) {
            response.setFolderList(folderItems);
        } else {
            int remaining = size - fileItems.size();
            response.setFolderList(folderItems.stream().skip(0).limit(remaining).collect(Collectors.toList()));
        }

        response.setTotal((long) total);
        response.setPage(page);
        response.setSize(size);

        return response;
    }

    @Override
    @Transactional
    public ShareFilesResponse getShareFiles(String shareCode, AccessShareRequest request, Integer page, Integer size, Long folderId) {
        page = page == null || page < 1 ? 1 : page;
        size = size == null || size < 1 ? 20 : Math.min(size, 100);

        Share share = shareRepository.findByShareCode(shareCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        // 验证状态
        if (!share.getStatus().equals(Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
        }

        // 验证过期时间
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SHARE_EXPIRED);
        }

        // 验证密码
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            if (request.getPassword() == null || request.getPassword().isEmpty()) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR.getCode(), "请输入访问密码");
            }
            if (!passwordEncoder.matches(request.getPassword(), share.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR);
            }
        }

        // 注意：不在此处更新浏览次数，避免与 accessShare 重复计数
        // 浏览次数仅在 accessShare 方法中统计

        ShareFilesResponse response = new ShareFilesResponse();

        // 分享信息
        ShareFilesResponse.ShareInfo shareInfo = new ShareFilesResponse.ShareInfo();
        shareInfo.setShareCode(share.getShareCode());
        shareInfo.setShareType(share.getShareType());
        shareInfo.setViewCount(share.getViewCount());
        
        // 从 share_item 获取文件夹名称（如果是单文件夹分享）
        if (share.getShareType().equals(Constants.SHARE_TYPE_FOLDER)) {
            List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
            if (!shareItems.isEmpty() && shareItems.get(0).getFolderId() != null) {
                folderRepository.findById(shareItems.get(0).getFolderId()).ifPresent(folder -> {
                    shareInfo.setFolderName(folder.getFolderName());
                });
            }
        }
        response.setShareInfo(shareInfo);

        // 文件列表
        List<ShareFilesResponse.FileItem> fileItems = new ArrayList<>();
        List<ShareFilesResponse.FolderItem> folderItems = new ArrayList<>();

        // 确定目标文件夹ID
        Long targetFolderId = null;
        if (folderId != null) {
            // 验证文件夹存在且属于分享者
            Folder targetFolder = folderRepository.findById(folderId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
            targetFolderId = folderId;
        } else {
            // 根目录
            if (share.getShareType().equals(Constants.SHARE_TYPE_FOLDER)) {
                List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
                if (!shareItems.isEmpty()) {
                    targetFolderId = shareItems.get(0).getFolderId();
                }
            } else if (share.getShareType().equals(Constants.SHARE_TYPE_MIXED)) {
                // 混合分享时，根目录没有文件，只有分享项
            }
        }

        if (targetFolderId != null) {
            // 获取目标文件夹中的文件列表
            List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(
                    share.getUserId(), targetFolderId, Constants.STATUS_NORMAL);
            for (File file : files) {
                ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                item.setId(file.getId());
                item.setFileName(file.getFileName());
                item.setFileSize(file.getFileSize());
                item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                item.setFileExt(file.getFileExt());
                fileItems.add(item);
            }

            // 获取子文件夹列表
            List<Folder> folders = folderRepository.findByUserIdAndParentIdAndStatus(
                    share.getUserId(), targetFolderId, Constants.STATUS_NORMAL);
            for (Folder folder : folders) {
                ShareFilesResponse.FolderItem item = new ShareFilesResponse.FolderItem();
                item.setId(folder.getId());
                item.setFolderName(folder.getFolderName());
                // 统计文件数量
                Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);
                item.setFileCount(fileCount != null ? fileCount.longValue() : 0L);
                folderItems.add(item);
            }
        } else if (share.getShareType().equals(Constants.SHARE_TYPE_FILE)) {
            // 单文件分享
            List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
            if (!shareItems.isEmpty() && shareItems.get(0).getFileId() != null) {
                Long fileId = shareItems.get(0).getFileId();
                fileRepository.findById(fileId).ifPresent(file -> {
                    if (file.getStatus().equals(Constants.STATUS_NORMAL)) {
                        ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                        item.setId(file.getId());
                        item.setFileName(file.getFileName());
                        item.setFileSize(file.getFileSize());
                        item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                        item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                        item.setFileExt(file.getFileExt());
                        fileItems.add(item);
                    }
                });
            }
        } else if (share.getShareType().equals(Constants.SHARE_TYPE_MIXED)) {
            // 混合分享（多个文件/文件夹）- 在根目录显示分享项
            List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
            for (ShareItem shareItem : shareItems) {
                if (shareItem.getItemType().equals(Constants.SHARE_ITEM_TYPE_FILE) && shareItem.getFileId() != null) {
                    fileRepository.findById(shareItem.getFileId()).ifPresent(file -> {
                        if (file.getStatus().equals(Constants.STATUS_NORMAL)) {
                            ShareFilesResponse.FileItem item = new ShareFilesResponse.FileItem();
                            item.setId(file.getId());
                            item.setFileName(file.getFileName());
                            item.setFileSize(file.getFileSize());
                            item.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                            item.setFileType(PanFileUtil.getFileType(file.getFileExt()));
                            item.setFileExt(file.getFileExt());
                            fileItems.add(item);
                        }
                    });
                } else if (shareItem.getItemType().equals(Constants.SHARE_ITEM_TYPE_FOLDER) && shareItem.getFolderId() != null) {
                    folderRepository.findById(shareItem.getFolderId()).ifPresent(folder -> {
                        if (folder.getStatus().equals(Constants.STATUS_NORMAL)) {
                            ShareFilesResponse.FolderItem item = new ShareFilesResponse.FolderItem();
                            item.setId(folder.getId());
                            item.setFolderName(folder.getFolderName());
                            Integer fileCount = fileRepository.countByFolderIdAndStatus(folder.getId(), Constants.STATUS_NORMAL);
                            item.setFileCount(fileCount != null ? fileCount.longValue() : 0L);
                            folderItems.add(item);
                        }
                    });
                }
            }
        }

        int offset = (page - 1) * size;
        int total = fileItems.size() + folderItems.size();

        response.setFileList(fileItems.stream().skip(offset).limit(size).collect(Collectors.toList()));
        if (fileItems.size() > size) {
            response.setFolderList(folderItems);
        } else {
            int remaining = size - fileItems.size();
            response.setFolderList(folderItems.stream().skip(0).limit(remaining).collect(Collectors.toList()));
        }

        response.setTotal((long) total);
        response.setPage(page);
        response.setSize(size);

        return response;
    }

    /**
     * 生成唯一的分享码
     */
    private String generateUniqueShareCode() {
        Random random = new Random();
        String shareCode;
        int maxAttempts = 10;

        for (int i = 0; i < maxAttempts; i++) {
            StringBuilder code = new StringBuilder();
            for (int j = 0; j < 8; j++) {
                code.append(SHARE_CODE_CHARS.charAt(random.nextInt(SHARE_CODE_CHARS.length())));
            }
            shareCode = code.toString();

            if (!shareRepository.findByShareCode(shareCode).isPresent()) {
                return shareCode;
            }
        }

        throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "生成分享码失败，请重试");
    }

    /**
     * 构建分享详情响应
     */
    private ShareDetailResponse buildShareDetailResponse(Share share) {
        ShareDetailResponse response = new ShareDetailResponse();
        response.setId(share.getId());
        response.setShareCode(share.getShareCode());
        response.setShareType(share.getShareType());
        response.setHasPassword(share.getPassword() != null && !share.getPassword().isEmpty());
        response.setExpireTime(share.getExpireTime());
        response.setViewCount(share.getViewCount());
        response.setDownloadCount(share.getDownloadCount());
        response.setStatus(share.getStatus());
        response.setCreatedAt(share.getCreateTime());
        response.setUpdatedAt(share.getUpdateTime());

        // 从 share_item 获取文件/文件夹信息
        List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());
        if (!shareItems.isEmpty()) {
            ShareItem firstItem = shareItems.get(0);
            if (firstItem.getFileId() != null) {
                response.setFileId(firstItem.getFileId());
                fileRepository.findById(firstItem.getFileId()).ifPresent(file -> {
                    response.setFileName(file.getFileName());
                    response.setFileSize(file.getFileSize());
                    response.setFileSizeStr(PanFileUtil.formatFileSize(file.getFileSize()));
                });
            } else if (firstItem.getFolderId() != null) {
                response.setFolderId(firstItem.getFolderId());
                folderRepository.findById(firstItem.getFolderId()).ifPresent(folder -> {
                    response.setFolderName(folder.getFolderName());
                });
            }
        }

        return response;
    }

    @Override
    @Transactional
    public SaveShareFilesResponse saveShareFiles(SaveShareFilesRequest request, Long userId) {
        SaveShareFilesResponse response = new SaveShareFilesResponse();

        // 获取分享
        Share share = shareRepository.findByShareCode(request.getShareCode())
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        // 检查分享状态
        if (!share.getStatus().equals(Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
        }

        // 检查过期
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SHARE_EXPIRED);
        }

        // 验证密码
        String password = request.getPassword();
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            if (password == null || password.isEmpty()) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR.getCode(), "请输入访问密码");
            }
            if (!passwordEncoder.matches(password, share.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR);
            }
        }

        // 获取分享的文件列表
        List<ShareItem> shareItems = shareItemRepository.findByShareId(share.getId());

        int successCount = 0;
        int failCount = 0;
        int skipCount = 0;
        Long targetFolderId = request.getTargetFolderId();

        // 检查目标文件夹是否存在
        if (targetFolderId != null && !targetFolderId.equals(Constants.ROOT_FOLDER_ID)) {
            folderRepository.findByIdAndUserId(targetFolderId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
        }

        for (ShareItem item : shareItems) {
            try {
                if (item.getFileId() != null) {
                    // 保存文件 - 使用 FileService
                    File sourceFile = fileRepository.findById(item.getFileId())
                            .filter(f -> Constants.STATUS_NORMAL.equals(f.getStatus()))
                            .orElse(null);

                    if (sourceFile == null) {
                        failCount++;
                        continue;
                    }

                    // 检查文件是否已存在（只检查正常状态的文件）
                    List<File> existingFiles = fileRepository.findByUserIdAndFolderIdAndStatus(
                            userId, targetFolderId, Constants.STATUS_NORMAL);
                    boolean fileExists = existingFiles.stream()
                            .anyMatch(f -> f.getFileName().equals(sourceFile.getFileName()));
                    if (fileExists) {
                        skipCount++;
                        continue;
                    }

                    // 使用 FileService 复制文件
                    fileService.copyFileFromShare(sourceFile.getId(), targetFolderId, userId);
                    successCount++;

                } else if (item.getFolderId() != null && Boolean.TRUE.equals(request.getSaveAll())) {
                    // 保存文件夹（递归）- 使用 FolderService
                    Folder sourceFolder = folderRepository.findById(item.getFolderId())
                            .filter(f -> Constants.STATUS_NORMAL.equals(f.getStatus()))
                            .orElse(null);

                    if (sourceFolder == null) {
                        failCount++;
                        continue;
                    }

                    // 检查文件夹是否已存在（只检查正常状态的文件夹）
                    List<Folder> existingFolders = folderRepository.findByUserIdAndParentIdAndStatus(
                            userId, targetFolderId, Constants.STATUS_NORMAL);
                    boolean folderExists = existingFolders.stream()
                            .anyMatch(f -> f.getFolderName().equals(sourceFolder.getFolderName()));
                    if (folderExists) {
                        skipCount++;
                        continue;
                    }

                    // 使用 FolderService 递归复制文件夹
                    Long newFolderId = folderService.copyFolderFromShare(sourceFolder.getId(), targetFolderId, userId);
                    if (newFolderId != null) {
                        successCount++;
                    } else {
                        failCount++;
                    }
                }
            } catch (BusinessException e) {
                if (ErrorCode.STORAGE_FULL.getCode().equals(e.getCode())) {
                    throw e; // 存储空间不足，直接抛出
                }
                failCount++;
            } catch (Exception e) {
                failCount++;
            }
        }

        response.setSuccessCount(successCount);
        response.setFailCount(failCount);
        response.setSkipCount(skipCount);

        return response;
    }

    @Override
    public ResponseEntity<Resource> downloadShareFile(String shareCode, Long fileId, AccessShareRequest request) {
        // 1. 验证分享
        Share share = shareRepository.findByShareCode(shareCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));

        // 验证状态
        if (!share.getStatus().equals(Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
        }

        // 验证过期时间
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SHARE_EXPIRED);
        }

        // 验证密码
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            if (request.getPassword() == null || request.getPassword().isEmpty()) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR.getCode(), "请输入访问密码");
            }
            if (!passwordEncoder.matches(request.getPassword(), share.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_ERROR);
            }
        }

        // 更新下载次数
        share.setDownloadCount(share.getDownloadCount() + 1);
        shareRepository.save(share);

        // 2. 判断是文件还是文件夹
        File file = fileRepository.findById(fileId).orElse(null);
        if (file != null && Constants.STATUS_NORMAL.equals(file.getStatus())) {
            // 下载单个文件
            return downloadSingleFile(file);
        }

        Folder folder = folderRepository.findById(fileId).orElse(null);
        if (folder != null && Constants.STATUS_NORMAL.equals(folder.getStatus())) {
            // 下载文件夹
            return downloadFolderFromShare(share, folder);
        }

        throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
    }

    /**
     * 下载单个文件
     */
    private ResponseEntity<Resource> downloadSingleFile(File file) {
        String localPath = this.localPath;
        String fullPath = localPath + file.getFilePath();
        java.io.File physicalFile = new java.io.File(fullPath);

        if (!physicalFile.exists() || !physicalFile.isFile()) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }

        Resource resource = new FileSystemResource(physicalFile);
        String mimeType = getMimeType(file.getFileExt());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodeFileName(file.getFileName()) + "\"")
                .contentLength(physicalFile.length())
                .body(resource);
    }

    /**
     * 从分享下载文件夹
     */
    private ResponseEntity<Resource> downloadFolderFromShare(Share share, Folder folder) {
        // 创建ZIP文件
        String zipFileName = folder.getFolderName() + "_" + System.currentTimeMillis() + ".zip";
        java.io.File zipFile = new java.io.File(localPath + "/temp", zipFileName);

        try {
            zipFile.getParentFile().mkdirs();

            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
                addFolderToZipFromShare(zos, folder, "", share.getUserId());
            }

            Resource resource = new FileSystemResource(zipFile);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodeFileName(zipFileName) + "\"")
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(zipFile.length()))
                    .body(resource);

        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        } finally {
            // 清理临时文件
            new Thread(() -> {
                try {
                    Thread.sleep(60000);
                    if (zipFile.exists()) {
                        zipFile.delete();
                    }
                } catch (InterruptedException ignored) {
                }
            }).start();
        }
    }

    /**
     * 递归添加分享文件夹到ZIP
     */
    private void addFolderToZipFromShare(ZipOutputStream zos, Folder folder, String parentPath, Long ownerUserId) throws IOException {
        String currentPath = parentPath.isEmpty() ? folder.getFolderName() : parentPath + "/" + folder.getFolderName();

        // 添加文件
        List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(ownerUserId, folder.getId(), Constants.STATUS_NORMAL);
        for (File file : files) {
            String fullPath = localPath + file.getFilePath();
            java.io.File physicalFile = new java.io.File(fullPath);

            if (physicalFile.exists() && physicalFile.isFile()) {
                String entryName = currentPath + "/" + file.getFileName();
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
            }
        }

        // 递归处理子文件夹
        List<Folder> subFolders = folderRepository.findByUserIdAndParentIdAndStatus(ownerUserId, folder.getId(), Constants.STATUS_NORMAL);
        for (Folder subFolder : subFolders) {
            addFolderToZipFromShare(zos, subFolder, currentPath, ownerUserId);
        }
    }

    /**
     * 根据扩展名获取MIME类型
     */
    private String getMimeType(String extension) {
        if (extension == null || extension.isEmpty()) {
            return "application/octet-stream";
        }
        extension = extension.toLowerCase();
        switch (extension) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "gif":
                return "image/gif";
            case "pdf":
                return "application/pdf";
            case "txt":
                return "text/plain";
            case "zip":
                return "application/zip";
            default:
                return "application/octet-stream";
        }
    }

    /**
     * 编码文件名
     */
    private String encodeFileName(String fileName) {
        try {
            return java.net.URLEncoder.encode(fileName, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }
}

package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.ErrorCode;
import com.pan.dto.response.*;
import com.pan.entity.File;
import com.pan.entity.Share;
import com.pan.entity.User;
import com.pan.repository.FileRepository;
import com.pan.repository.ShareItemRepository;
import com.pan.repository.ShareRepository;
import com.pan.repository.UserRepository;
import com.pan.service.AdminService;
import com.pan.util.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final ShareRepository shareRepository;
    private final ShareItemRepository shareItemRepository;

    @Override
    public AdminStatsResponse getSystemStats() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus(1);
        long disabledUsers = totalUsers - activeUsers;
        long totalFiles = fileRepository.count();
        long totalStorageUsed = fileRepository.sumFileSize();
        return new AdminStatsResponse(totalUsers, activeUsers, disabledUsers, totalFiles, totalStorageUsed);
    }

    @Override
    public AdminUserListResponse listUsers(int page, int size, String keyword) {
        PageRequest pageable = PageRequest.of(page - 1, size);
        Page<User> userPage;
        if (keyword != null && !keyword.isBlank()) {
            userPage = userRepository.findByUsernameContainingOrEmailContaining(keyword, keyword, pageable);
        } else {
            userPage = userRepository.findAll(pageable);
        }

        var list = userPage.getContent().stream()
                .map(u -> new AdminUserListResponse.AdminUserItem(
                        u.getId(),
                        u.getUsername(),
                        u.getNickname(),
                        u.getEmail(),
                        u.getPhone(),
                        u.getRole(),
                        u.getStatus(),
                        u.getStorageUsed(),
                        u.getStorageLimit(),
                        u.getCreateTime() != null ? u.getCreateTime().format(DTF) : null))
                .collect(Collectors.toList());

        return new AdminUserListResponse(userPage.getTotalElements(), list);
    }

    @Override
    public void updateUserStatus(Long userId, Integer status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (SecurityUtils.getUserId().equals(userId)) {
            throw new BusinessException(400, "不能修改自己的状态");
        }
        user.setStatus(status);
        userRepository.save(user);
        log.info("管理员[{}]修改用户[{}]状态为: {}", SecurityUtils.getUserId(), userId, status);
    }

    @Override
    public void updateUserStorage(Long userId, Long storageLimit) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (storageLimit < user.getStorageUsed()) {
            throw new BusinessException(400, "配额不能低于已用空间");
        }
        user.setStorageLimit(storageLimit);
        userRepository.save(user);
        log.info("管理员[{}]修改用户[{}]存储配额为: {} bytes", SecurityUtils.getUserId(), userId, storageLimit);
    }

    @Override
    public AdminFileListResponse listFiles(int page, int size, String keyword, String fileType) {
        PageRequest pageable = PageRequest.of(page - 1, size);

        // 如果有关键词搜索，先查出匹配的用户ID
        List<Long> matchingUserIds = null;
        if (keyword != null && !keyword.isBlank()) {
            matchingUserIds = userRepository.findByUsernameContainingOrEmailContaining(keyword, keyword,
                    PageRequest.of(0, 500)).stream().map(User::getId).collect(Collectors.toList());
        }

        List<Long> finalUserIds = matchingUserIds;
        Specification<File> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<Predicate>();
            predicates.add(cb.equal(root.get("status"), 1));
            if (fileType != null && !fileType.isBlank()) {
                predicates.add(cb.equal(root.get("fileType"), fileType));
            }
            if (finalUserIds != null) {
                if (finalUserIds.isEmpty()) {
                    // 没有匹配用户，但有关键词，返回空结果
                    predicates.add(cb.isNull(root.get("id")));
                } else {
                    predicates.add(root.get("userId").in(finalUserIds));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<File> filePage = fileRepository.findAll(spec, pageable);

        var list = filePage.getContent().stream()
                .map(f -> {
                    User owner = userRepository.findById(f.getUserId()).orElse(null);
                    return new AdminFileListResponse.AdminFileItem(
                            f.getId(),
                            f.getFileName(),
                            f.getFileSize(),
                            f.getFileExt(),
                            f.getFileType(),
                            f.getUserId(),
                            owner != null ? owner.getUsername() : "unknown",
                            f.getCreateTime() != null ? f.getCreateTime().format(DTF) : null);
                })
                .collect(Collectors.toList());

        return new AdminFileListResponse(filePage.getTotalElements(), list);
    }

    @Override
    @Transactional
    public void deleteFile(Long fileId) {
        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        // 物理删除磁盘文件
        try {
            Path filePath = Paths.get(file.getFilePath());
            Files.deleteIfExists(filePath);
        } catch (Exception e) {
            log.warn("删除物理文件失败: {}", file.getFilePath(), e);
        }

        // 释放用户存储空间
        User owner = userRepository.findById(file.getUserId()).orElse(null);
        if (owner != null && owner.getStorageUsed() >= file.getFileSize()) {
            userRepository.updateStorageUsed(owner.getId(), owner.getStorageUsed() - file.getFileSize());
        }

        fileRepository.delete(file);
        log.info("管理员[{}]物理删除文件[{}]: {}", SecurityUtils.getUserId(), fileId, file.getFileName());
    }

    @Override
    public AdminShareListResponse listShares(int page, int size, String keyword) {
        PageRequest pageable = PageRequest.of(page - 1, size);

        List<Long> matchingUserIds = null;
        if (keyword != null && !keyword.isBlank()) {
            matchingUserIds = userRepository.findByUsernameContainingOrEmailContaining(keyword, keyword,
                    PageRequest.of(0, 500)).stream().map(User::getId).collect(Collectors.toList());
        }

        List<Long> finalUserIds = matchingUserIds;
        Specification<Share> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<Predicate>();
            if (finalUserIds != null) {
                if (finalUserIds.isEmpty()) {
                    predicates.add(cb.isNull(root.get("id")));
                } else {
                    predicates.add(root.get("userId").in(finalUserIds));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Share> sharePage = shareRepository.findAll(spec, pageable);

        var list = sharePage.getContent().stream()
                .map(s -> {
                    User owner = userRepository.findById(s.getUserId()).orElse(null);
                    int fileCount = shareItemRepository.countByShareId(s.getId());
                    return new AdminShareListResponse.AdminShareItem(
                            s.getId(),
                            s.getShareCode(),
                            s.getUserId(),
                            owner != null ? owner.getUsername() : "unknown",
                            fileCount,
                            s.getExpireTime() != null ? s.getExpireTime().format(DTF) : null,
                            s.getStatus(),
                            s.getCreateTime() != null ? s.getCreateTime().format(DTF) : null);
                })
                .collect(Collectors.toList());

        return new AdminShareListResponse(sharePage.getTotalElements(), list);
    }

    @Override
    public AdminChartDataResponse getChartData() {
        // 文件类型分布
        var rawTypes = fileRepository.getFileTypeStatsRaw();
        Map<String, String> typeLabels = new LinkedHashMap<>();
        typeLabels.put("image", "图片");
        typeLabels.put("video", "视频");
        typeLabels.put("audio", "音频");
        typeLabels.put("doc", "文档");
        typeLabels.put("other", "其他");

        var fileTypeStats = rawTypes.stream()
                .map(row -> new AdminChartDataResponse.FileTypeStat(
                        (String) row[0],
                        typeLabels.getOrDefault((String) row[0], (String) row[0]),
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()))
                .collect(Collectors.toList());

        // 存储空间 Top10 用户
        var rawUsers = fileRepository.getStorageTopUsersRaw(PageRequest.of(0, 10));
        var storageTopUsers = rawUsers.stream()
                .map(row -> new AdminChartDataResponse.StorageTopUser(
                        (String) row[0],
                        ((Number) row[1]).longValue()))
                .collect(Collectors.toList());

        // 分享统计
        long totalShares = shareRepository.count();
        long activeShares = shareRepository.countByStatus(1);
        long totalViews = shareRepository.sumViewCount();
        long totalDownloads = shareRepository.sumDownloadCount();
        var shareStats = new AdminChartDataResponse.ShareStats(totalShares, activeShares, totalViews, totalDownloads);

        // 用户注册月度趋势
        var rawReg = userRepository.getMonthlyRegistrationRaw();
        var userRegTrend = rawReg.stream()
                .map(row -> new AdminChartDataResponse.MonthlyTrend(
                        (String) row[0], ((Number) row[1]).longValue(), 0))
                .collect(Collectors.toList());

        // 文件上传月度趋势
        var rawUpload = fileRepository.getMonthlyUploadRaw();
        var fileUploadTrend = rawUpload.stream()
                .map(row -> new AdminChartDataResponse.MonthlyTrend(
                        (String) row[0],
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()))
                .collect(Collectors.toList());

        // 用户登录活跃度
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime weekStart = now.toLocalDate().minusDays(6).atStartOfDay();
        LocalDateTime monthStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay();

        long today = userRepository.countByLastLoginTimeAfter(todayStart);
        long thisWeek = userRepository.countByLastLoginTimeBetween(weekStart, now);
        long thisMonth = userRepository.countByLastLoginTimeBetween(monthStart, now);
        long older = userRepository.count() - thisMonth;
        var loginActivity = new AdminChartDataResponse.LoginActivityStats(today, thisWeek, thisMonth, Math.max(older, 0));

        return new AdminChartDataResponse(fileTypeStats, storageTopUsers, shareStats,
                userRegTrend, fileUploadTrend, loginActivity);
    }

    @Override
    @Transactional
    public void deleteShare(Long shareId) {
        Share share = shareRepository.findById(shareId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
        shareItemRepository.deleteByShareId(shareId);
        shareRepository.delete(share);
        log.info("管理员[{}]撤销分享[{}]: {}", SecurityUtils.getUserId(), shareId, share.getShareCode());
    }
}

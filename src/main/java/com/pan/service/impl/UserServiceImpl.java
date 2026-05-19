package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.ChangePasswordRequest;
import com.pan.dto.request.UpdateUserRequest;
import com.pan.dto.response.StorageInfoResponse;
import com.pan.dto.response.UserInfoResponse;
import com.pan.entity.File;
import com.pan.entity.Folder;
import com.pan.entity.User;
import com.pan.repository.FileRepository;
import com.pan.repository.FolderRepository;
import com.pan.repository.RecycleBinRepository;
import com.pan.repository.UserRepository;
import com.pan.service.UserService;
import com.pan.util.PanFileUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 用户服务实现
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final RecycleBinRepository recycleBinRepository;
    private final PasswordEncoder passwordEncoder;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    @Override
    public UserInfoResponse getUserInfo(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 计算已用存储空间
        Long storageUsed = calculateStorageUsed(userId);

        return buildUserInfoResponse(user, storageUsed);
    }

    @Override
    @Transactional
    public UserInfoResponse updateUserInfo(Long userId, UpdateUserRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 检查邮箱是否被其他用户使用
        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
            if (userRepository.existsByEmailAndIdNot(request.getEmail(), userId)) {
                throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
            }
            user.setEmail(request.getEmail());
        }

        // 检查手机号是否被其他用户使用
        if (request.getPhone() != null && !request.getPhone().equals(user.getPhone())) {
            if (userRepository.existsByPhoneAndIdNot(request.getPhone(), userId)) {
                throw new BusinessException(ErrorCode.PHONE_ALREADY_USED);
            }
            user.setPhone(request.getPhone());
        }

        // 更新昵称
        if (request.getNickname() != null) {
            user.setNickname(request.getNickname());
        }

        userRepository.save(user);

        // 计算已用存储空间
        Long storageUsed = calculateStorageUsed(userId);

        return buildUserInfoResponse(user, storageUsed);
    }

    @Override
    @Transactional
    public String uploadAvatar(Long userId, MultipartFile file) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 验证文件
        validateAvatarFile(file);

        // 生成存储路径
        String datePath = LocalDate.now().format(DATE_FORMATTER);
        String ext = PanFileUtil.getFileExt(file.getOriginalFilename());
        String fileName = UUID.randomUUID().toString().replace("-", "") + (ext.isEmpty() ? "" : "." + ext);
        String storagePath = "avatar/" + userId + "/" + datePath + "/" + fileName;

        try {
            // 保存文件
            PanFileUtil.saveFile(storagePath, file.getBytes());

            // 删除旧头像
            if (user.getAvatar() != null) {
                try {
                    PanFileUtil.deleteFile(user.getAvatar());
                } catch (Exception ignored) {
                    // 忽略删除旧文件的错误
                }
            }

            // 更新用户头像
            String avatarUrl = PanFileUtil.getFileUrl(storagePath);
            user.setAvatar(avatarUrl);
            userRepository.save(user);

            return avatarUrl;
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 验证原密码
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_ERROR);
        }

        // 检查新密码与原密码是否相同
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_SAME_AS_OLD);
        }

        // 更新密码
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Override
    public StorageInfoResponse getStorageInfo(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 计算已用存储空间
        Long storageUsed = calculateStorageUsed(userId);

        // 获取文件数量
        Integer fileCount = fileRepository.countByUserIdAndStatus(userId, Constants.STATUS_NORMAL);

        // 获取文件夹数量
        Integer folderCount = folderRepository.countByUserIdAndStatus(userId, Constants.STATUS_NORMAL);

        // 计算使用百分比
        double percent = 0.0;
        if (user.getStorageLimit() != null && user.getStorageLimit() > 0) {
            percent = Math.round((double) storageUsed / user.getStorageLimit() * 10000) / 100.0;
        }

        return StorageInfoResponse.builder()
                .storageUsed(storageUsed)
                .storageLimit(user.getStorageLimit())
                .storageUsedStr(PanFileUtil.formatFileSize(storageUsed))
                .storageLimitStr(PanFileUtil.formatFileSize(user.getStorageLimit()))
                .storagePercent(percent)
                .fileCount(fileCount)
                .folderCount(folderCount)
                .build();
    }

    /**
     * 计算用户已用存储空间（包含正常文件 + 回收站文件）
     */
    private Long calculateStorageUsed(Long userId) {
        // 1. 计算正常状态的文件大小
        Long normalSize = fileRepository.sumSizeByUserIdAndStatus(userId, Constants.STATUS_NORMAL);
        if (normalSize == null) {
            normalSize = 0L;
        }
        
        // 2. 计算回收站中的文件大小
        Long recycleSize = recycleBinRepository.sumFileSizeByUserId(userId);
        if (recycleSize == null) {
            recycleSize = 0L;
        }
        
        // 3. 返回总和
        return normalSize + recycleSize;
    }

    /**
     * 构建用户信息响应
     */
    private UserInfoResponse buildUserInfoResponse(User user, Long storageUsed) {
        double percent = 0.0;
        if (user.getStorageLimit() != null && user.getStorageLimit() > 0) {
            percent = Math.round((double) storageUsed / user.getStorageLimit() * 10000) / 100.0;
        }

        return UserInfoResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatar(user.getAvatar())
                .storageUsed(storageUsed)
                .storageLimit(user.getStorageLimit())
                .storageUsedStr(PanFileUtil.formatFileSize(storageUsed))
                .storageLimitStr(PanFileUtil.formatFileSize(user.getStorageLimit()))
                .storagePercent(percent)
                .status(user.getStatus())
                .role(user.getRole())
                .createTime(user.getCreateTime())
                .lastLoginTime(user.getLastLoginTime())
                .build();
    }

    /**
     * 验证头像文件
     */
    private void validateAvatarFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_IS_EMPTY);
        }

        // 验证文件大小（最大2MB）
        long maxSize = 2 * 1024 * 1024;
        if (file.getSize() > maxSize) {
            throw new BusinessException(ErrorCode.FILE_SIZE_EXCEED);
        }

        // 验证文件类型
        String ext = PanFileUtil.getFileExt(file.getOriginalFilename()).toLowerCase();
        if (!Constants.AVATAR_ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_SUPPORTED);
        }
    }
}

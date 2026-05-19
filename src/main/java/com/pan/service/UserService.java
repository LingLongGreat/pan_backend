package com.pan.service;

import com.pan.dto.request.ChangePasswordRequest;
import com.pan.dto.request.UpdateUserRequest;
import com.pan.dto.response.StorageInfoResponse;
import com.pan.dto.response.UserInfoResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 用户服务接口
 */
public interface UserService {

    /**
     * 获取当前用户信息
     *
     * @param userId 用户ID
     * @return 用户信息
     */
    UserInfoResponse getUserInfo(Long userId);

    /**
     * 更新用户信息
     *
     * @param userId  用户ID
     * @param request 更新请求
     * @return 更新后的用户信息
     */
    UserInfoResponse updateUserInfo(Long userId, UpdateUserRequest request);

    /**
     * 上传头像
     *
     * @param userId 用户ID
     * @param file   头像文件
     * @return 新头像URL
     */
    String uploadAvatar(Long userId, MultipartFile file);

    /**
     * 修改密码
     *
     * @param userId  用户ID
     * @param request 修改密码请求
     */
    void changePassword(Long userId, ChangePasswordRequest request);

    /**
     * 获取存储信息
     *
     * @param userId 用户ID
     * @return 存储信息
     */
    StorageInfoResponse getStorageInfo(Long userId);
}

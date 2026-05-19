package com.pan.controller;

import com.pan.common.Result;
import com.pan.dto.request.ChangePasswordRequest;
import com.pan.dto.request.UpdateUserRequest;
import com.pan.dto.response.StorageInfoResponse;
import com.pan.dto.response.UserInfoResponse;
import com.pan.service.UserService;
import com.pan.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@Tag(name = "用户模块", description = "用户信息管理相关接口")
public class UserController {

    private final UserService userService;

    /**
     * 获取当前用户信息
     */
    @GetMapping("/info")
    @Operation(summary = "获取用户信息", description = "获取当前登录用户的详细信息")
    public Result<UserInfoResponse> getUserInfo() {
        Long userId = SecurityUtils.getUserId();
        UserInfoResponse response = userService.getUserInfo(userId);
        return Result.success(response);
    }

    /**
     * 更新用户信息
     */
    @PutMapping("/info")
    @Operation(summary = "更新用户信息", description = "修改昵称、邮箱、手机号")
    public Result<UserInfoResponse> updateUserInfo(@Valid @RequestBody UpdateUserRequest request) {
        Long userId = SecurityUtils.getUserId();
        UserInfoResponse response = userService.updateUserInfo(userId, request);
        return Result.success(response);
    }

    /**
     * 上传头像
     */
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传头像", description = "上传用户头像图片，支持 jpg/jpeg/png/gif，最大 2MB")
    public Result<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        Long userId = SecurityUtils.getUserId();
        String avatarUrl = userService.uploadAvatar(userId, file);
        return Result.success(avatarUrl);
    }

    /**
     * 修改密码
     */
    @PostMapping("/password")
    @Operation(summary = "修改密码", description = "修改当前用户的登录密码")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        Long userId = SecurityUtils.getUserId();
        userService.changePassword(userId, request);
        return Result.success();
    }

    /**
     * 获取存储信息
     */
    @GetMapping("/storage")
    @Operation(summary = "获取存储信息", description = "查看已用/总存储空间")
    public Result<StorageInfoResponse> getStorageInfo() {
        Long userId = SecurityUtils.getUserId();
        StorageInfoResponse response = userService.getStorageInfo(userId);
        return Result.success(response);
    }
}

package com.pan.controller;

import com.pan.common.Result;
import com.pan.dto.response.*;
import com.pan.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "管理员", description = "管理员管理接口")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    @Operation(summary = "系统统计")
    public Result<AdminStatsResponse> getStats() {
        return Result.success(adminService.getSystemStats());
    }

    @GetMapping("/users")
    @Operation(summary = "用户列表")
    public Result<AdminUserListResponse> listUsers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword) {
        return Result.success(adminService.listUsers(page, size, keyword));
    }

    @PutMapping("/users/{id}/status")
    @Operation(summary = "启用/禁用用户")
    public Result<Void> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        adminService.updateUserStatus(id, body.get("status"));
        return Result.success();
    }

    @PutMapping("/users/{id}/storage")
    @Operation(summary = "调整存储配额")
    public Result<Void> updateUserStorage(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        adminService.updateUserStorage(id, body.get("storageLimit"));
        return Result.success();
    }

    @GetMapping("/files")
    @Operation(summary = "文件列表（支持按用户名和类型筛选）")
    public Result<AdminFileListResponse> listFiles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String fileType) {
        return Result.success(adminService.listFiles(page, size, keyword, fileType));
    }

    @DeleteMapping("/files/{id}")
    @Operation(summary = "删除文件（物理删除）")
    public Result<Void> deleteFile(@PathVariable Long id) {
        adminService.deleteFile(id);
        return Result.success();
    }

    @GetMapping("/shares")
    @Operation(summary = "分享列表（支持按用户名搜索）")
    public Result<AdminShareListResponse> listShares(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword) {
        return Result.success(adminService.listShares(page, size, keyword));
    }

    @GetMapping("/chart-data")
    @Operation(summary = "图表数据")
    public Result<AdminChartDataResponse> getChartData() {
        return Result.success(adminService.getChartData());
    }

    @DeleteMapping("/shares/{id}")
    @Operation(summary = "撤销分享")
    public Result<Void> deleteShare(@PathVariable Long id) {
        adminService.deleteShare(id);
        return Result.success();
    }
}

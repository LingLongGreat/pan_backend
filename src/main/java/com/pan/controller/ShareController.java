package com.pan.controller;

import com.pan.common.BusinessException;
import com.pan.common.Result;
import com.pan.dto.request.AccessShareRequest;
import com.pan.dto.request.CreateShareRequest;
import com.pan.dto.request.SaveShareFilesRequest;
import com.pan.dto.request.UpdateShareRequest;
import com.pan.dto.response.*;
import com.pan.service.ShareService;
import com.pan.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 分享控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/share")
@RequiredArgsConstructor
@Tag(name = "分享管理", description = "文件/文件夹分享创建、访问、管理相关接口")
public class ShareController {

    private final ShareService shareService;

    /**
     * 创建分享
     */
    @Operation(summary = "创建分享", description = "创建文件、文件夹或批量资源（混合）的分享链接，支持设置密码和过期时间。分享类型：1-单文件，2-单文件夹，3-混合（多个文件/文件夹）")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "创建成功"),
            @ApiResponse(responseCode = "400", description = "参数错误或文件/文件夹不存在"),
            @ApiResponse(responseCode = "404", description = "文件或文件夹不存在"),
            @ApiResponse(responseCode = "403", description = "无权限访问")
    })
    @PostMapping("/create")
    public Result<CreateShareResponse> createShare(
            @Parameter(description = "创建分享请求", required = true)
            @Valid @RequestBody CreateShareRequest request) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]创建分享，类型：{}，文件ID：{}，文件夹ID：{}",
                userId, request.getShareType(), request.getFileId(), request.getFolderId());
        CreateShareResponse response = shareService.createShare(request, userId);
        log.info("用户[{}]创建分享成功，分享码：{}", userId, response.getShareCode());
        return Result.success(response);
    }

    /**
     * 获取我的分享列表
     */
    @Operation(summary = "我的分享列表", description = "获取当前用户创建的所有分享记录")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/list")
    public Result<ShareListResponse> getMyShares(
            @Parameter(description = "页码，从1开始")
            @RequestParam(value = "page", required = false, defaultValue = "1")
            @Min(value = 1, message = "页码最小为1") Integer page,
            @Parameter(description = "每页数量，最大50")
            @RequestParam(value = "size", required = false, defaultValue = "10")
            @Min(value = 1, message = "每页数量最小为1")
            @Max(value = 50, message = "每页数量最大为50") Integer size) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]获取分享列表，页码：{}，每页数量：{}", userId, page, size);
        ShareListResponse response = shareService.getMyShares(userId, page, size);
        return Result.success(response);
    }

    /**
     * 获取分享详情
     */
    @Operation(summary = "分享详情", description = "获取指定分享的详细信息，仅限分享创建者查看")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "查询成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在"),
            @ApiResponse(responseCode = "403", description = "无权限查看")
    })
    @GetMapping("/{id}")
    public Result<ShareDetailResponse> getShareDetail(
            @Parameter(description = "分享ID", required = true)
            @PathVariable("id") Long shareId) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]查看分享[{}]详情", userId, shareId);
        ShareDetailResponse response = shareService.getShareDetail(shareId, userId);
        return Result.success(response);
    }

    /**
     * 更新分享
     */
    @Operation(summary = "更新分享", description = "修改分享的密码和过期时间")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "更新成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在"),
            @ApiResponse(responseCode = "403", description = "无权限修改")
    })
    @PutMapping("/{id}")
    public Result<UpdateShareResponse> updateShare(
            @Parameter(description = "分享ID", required = true)
            @PathVariable("id") Long shareId,
            @Parameter(description = "更新分享请求", required = true)
            @Valid @RequestBody UpdateShareRequest request) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]更新分享[{}]，密码：{}，过期天数：{}",
                userId, shareId,
                request.getPassword() != null ? "已设置" : "未设置",
                request.getExpireDays());
        UpdateShareResponse response = shareService.updateShare(shareId, request, userId);
        log.info("用户[{}]更新分享[{}]成功", userId, shareId);
        return Result.success(response);
    }

    /**
     * 删除分享
     */
    @Operation(summary = "删除分享", description = "删除分享记录，删除后分享链接将失效")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "删除成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在"),
            @ApiResponse(responseCode = "403", description = "无权限删除")
    })
    @DeleteMapping("/{id}")
    public Result<Void> deleteShare(
            @Parameter(description = "分享ID", required = true)
            @PathVariable("id") Long shareId) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]删除分享[{}]", userId, shareId);
        shareService.deleteShare(shareId, userId);
        log.info("用户[{}]删除分享[{}]成功", userId, shareId);
        return Result.success();
    }

    /**
     * 批量删除分享
     */
    @Operation(summary = "批量删除分享", description = "批量删除多个分享记录")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "删除成功")
    })
    @DeleteMapping("/batch")
    public Result<Map<String, Integer>> batchDeleteShare(
            @Parameter(description = "分享ID列表", required = true)
            @RequestBody Map<String, List<Long>> request) {
        Long userId = SecurityUtils.getUserId();
        List<Long> shareIds = request.get("ids");
        log.info("用户[{}]批量删除分享，数量：{}", userId, shareIds != null ? shareIds.size() : 0);

        int successCount = 0;
        int failCount = 0;

        if (shareIds != null) {
            for (Long shareId : shareIds) {
                try {
                    shareService.deleteShare(shareId, userId);
                    successCount++;
                } catch (Exception e) {
                    log.warn("删除分享[{}]失败：{}", shareId, e.getMessage());
                    failCount++;
                }
            }
        }

        log.info("用户[{}]批量删除分享完成，成功：{}，失败：{}", userId, successCount, failCount);
        return Result.success(Map.of("successCount", successCount, "failCount", failCount));
    }

    /**
     * 访问分享（验证分享码和密码）
     */
    @Operation(summary = "访问分享", description = "通过分享码和密码访问分享内容，返回分享的基本信息")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "访问成功"),
            @ApiResponse(responseCode = "400", description = "参数错误"),
            @ApiResponse(responseCode = "404", description = "分享不存在或已失效"),
            @ApiResponse(responseCode = "400", description = "分享已过期"),
            @ApiResponse(responseCode = "401", description = "密码错误")
    })
    @PostMapping("/access")
    public Result<ShareAccessResponse> accessShare(
            @Parameter(description = "访问分享请求", required = true)
            @Valid @RequestBody AccessShareRequest request) {
        log.info("访问分享，分享码：{}，是否需要密码：{}",
                request.getShareCode(),
                request.getPassword() != null && !request.getPassword().isEmpty());
        ShareAccessResponse response = shareService.accessShare(request);
        log.info("访问分享[{}]成功，类型：{}", request.getShareCode(), response.getShareType());
        return Result.success(response);
    }

    /**
     * 获取分享的文件列表
     */
    @Operation(summary = "分享文件列表", description = "获取分享的文件/文件夹列表，无需登录但需要正确的分享码和密码")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "查询成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在"),
            @ApiResponse(responseCode = "400", description = "分享已过期或密码错误")
    })
    @GetMapping("/{shareCode}/files")
    public Result<ShareFilesResponse> getShareFiles(
            @Parameter(description = "分享码", required = true)
            @PathVariable String shareCode,
            @Parameter(description = "访问密码（如果分享设置了密码则必填）")
            @RequestParam(required = false) String password,
            @Parameter(description = "页码，从1开始")
            @RequestParam(value = "page", required = false, defaultValue = "1")
            @Min(value = 1, message = "页码最小为1") Integer page,
            @Parameter(description = "每页数量")
            @RequestParam(value = "size", required = false, defaultValue = "20")
            @Min(value = 1, message = "每页数量最小为1")
            @Max(value = 100, message = "每页数量最大为100") Integer size,
            @Parameter(description = "文件夹ID（为空则获取分享根目录内容）")
            @RequestParam(required = false) Long folderId) {
        log.info("获取分享[{}]的文件列表，文件夹：{}，页码：{}，每页数量：{}", shareCode, folderId, page, size);
        AccessShareRequest request = new AccessShareRequest();
        request.setShareCode(shareCode);
        request.setPassword(password);
        ShareFilesResponse response = shareService.getShareFiles(shareCode, request, page, size, folderId);
        return Result.success(response);
    }

    /**
     * 保存分享文件到云盘
     */
    @Operation(summary = "保存分享文件到云盘", description = "将分享的文件保存到当前用户的云盘中，需要登录")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "保存成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在"),
            @ApiResponse(responseCode = "400", description = "分享已过期或密码错误")
    })
    @PostMapping("/save")
    public Result<SaveShareFilesResponse> saveShareFiles(
            @Parameter(description = "保存分享文件请求", required = true)
            @Valid @RequestBody SaveShareFilesRequest request) {
        Long userId = SecurityUtils.getUserId();
        log.info("用户[{}]保存分享[{}]文件到云盘", userId, request.getShareCode());
        SaveShareFilesResponse response = shareService.saveShareFiles(request, userId);
        log.info("保存分享文件完成，成功：{}，失败：{}，跳过：{}",
                response.getSuccessCount(), response.getFailCount(), response.getSkipCount());
        return Result.success(response);
    }

    /**
     * 下载分享文件
     */
    @Operation(summary = "下载分享文件", description = "下载分享中的文件或文件夹，需要正确的分享码和密码")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "下载成功"),
            @ApiResponse(responseCode = "404", description = "分享不存在或已失效"),
            @ApiResponse(responseCode = "401", description = "密码错误"),
            @ApiResponse(responseCode = "400", description = "分享已过期")
    })
    @GetMapping("/download/{shareCode}/{fileId}")
    public ResponseEntity<?> downloadShareFile(
            @Parameter(description = "分享码", required = true)
            @PathVariable String shareCode,
            @Parameter(description = "文件或文件夹ID", required = true)
            @PathVariable Long fileId,
            @Parameter(description = "访问密码（如果分享设置了密码则必填）")
            @RequestParam(required = false) String password) {
        try {
            log.info("下载分享[{}]中的资源[{}]", shareCode, fileId);
            AccessShareRequest request = new AccessShareRequest();
            request.setShareCode(shareCode);
            request.setPassword(password);
            return shareService.downloadShareFile(shareCode, fileId, request);
        } catch (BusinessException e) {
            log.error("分享下载失败: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Result.error(e.getCode(), e.getMessage()));
        }
    }
}

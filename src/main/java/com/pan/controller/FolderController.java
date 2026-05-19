package com.pan.controller;

import com.pan.common.BusinessException;
import com.pan.common.Result;
import com.pan.dto.request.CreateFolderRequest;
import com.pan.dto.request.MoveFolderRequest;
import com.pan.dto.request.RenameFolderRequest;
import com.pan.dto.response.BreadcrumbResponse;
import com.pan.dto.response.FolderDetailResponse;
import com.pan.dto.response.FolderListResponse;
import com.pan.dto.response.FolderTreeResponse;
import com.pan.service.FolderService;
import com.pan.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

/**
 * 文件夹控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/folder")
@RequiredArgsConstructor
@Tag(name = "文件夹管理", description = "文件夹创建、浏览、删除、移动、重命名等接口")
public class FolderController {

    private final FolderService folderService;

    @Operation(summary = "创建文件夹", description = "在指定目录下创建新文件夹")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "创建成功"),
        @ApiResponse(responseCode = "400", description = "参数错误或文件夹名已存在")
    })
    @PostMapping("/create")
    public Result<FolderDetailResponse> create(@Valid @RequestBody CreateFolderRequest request) {
        Long userId = SecurityUtils.getUserId();
        FolderDetailResponse response = folderService.createFolder(request, userId);
        return Result.success(response);
    }

    @Operation(summary = "文件夹列表", description = "获取指定目录下的文件夹列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/list")
    public Result<FolderListResponse> list(
            @Parameter(description = "父文件夹ID，0表示根目录")
            @RequestParam(value = "parentId", required = false, defaultValue = "0") Long parentId,
            @Parameter(description = "页码")
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量")
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FolderListResponse response = folderService.listFolders(parentId, userId, page, size);
        return Result.success(response);
    }

    @Operation(summary = "文件夹详情", description = "获取文件夹详细信息")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在")
    })
    @GetMapping("/{id}")
    public Result<FolderDetailResponse> detail(@PathVariable("id") Long folderId) {
        Long userId = SecurityUtils.getUserId();
        FolderDetailResponse response = folderService.getFolderDetail(folderId, userId);
        return Result.success(response);
    }

    @Operation(summary = "删除文件夹", description = "将文件夹移动到回收站")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在")
    })
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long folderId) {
        Long userId = SecurityUtils.getUserId();
        folderService.deleteFolder(folderId, userId);
        return Result.success(null);
    }

    @Operation(summary = "批量删除", description = "批量将文件夹移动到回收站")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除完成")
    })
    @DeleteMapping("/batch")
    public Result<Map<String, Integer>> batchDelete(@RequestBody Map<String, List<Long>> request) {
        Long userId = SecurityUtils.getUserId();
        List<Long> folderIds = request.get("ids");
        Map<String, Integer> result = folderService.batchDeleteFolders(
                folderIds.toArray(new Long[0]), userId);
        return Result.success(result);
    }

    @Operation(summary = "移动文件夹", description = "将文件夹移动到指定目录")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "移动成功"),
        @ApiResponse(responseCode = "400", description = "不能移动到自身或子文件夹"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在")
    })
    @PutMapping("/move")
    public Result<Void> move(@Valid @RequestBody MoveFolderRequest request) {
        Long userId = SecurityUtils.getUserId();
        folderService.moveFolder(request, userId);
        return Result.success(null);
    }

    @Operation(summary = "重命名文件夹", description = "修改文件夹名称")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "重命名成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在"),
        @ApiResponse(responseCode = "400", description = "文件夹名已存在")
    })
    @PutMapping("/rename")
    public Result<FolderDetailResponse> rename(@Valid @RequestBody RenameFolderRequest request) {
        Long userId = SecurityUtils.getUserId();
        FolderDetailResponse response = folderService.renameFolder(request, userId);
        return Result.success(response);
    }

    @Operation(summary = "收藏/取消收藏", description = "切换文件夹的收藏状态")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "操作成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在")
    })
    @PostMapping("/star/{id}")
    public Result<FolderDetailResponse> toggleStar(@PathVariable("id") Long folderId) {
        Long userId = SecurityUtils.getUserId();
        FolderDetailResponse response = folderService.toggleStar(folderId, userId);
        return Result.success(response);
    }

    @Operation(summary = "我的收藏", description = "获取当前用户收藏的文件夹列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/stars")
    public Result<FolderListResponse> starredFolders(
            @Parameter(description = "页码")
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量")
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FolderListResponse response = folderService.getStarredFolders(userId, page, size);
        return Result.success(response);
    }

    @Operation(summary = "搜索文件夹", description = "根据关键词搜索文件夹")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "搜索成功")
    })
    @GetMapping("/search")
    public Result<FolderListResponse> search(
            @Parameter(description = "搜索关键词", required = true)
            @RequestParam("keyword") String keyword,
            @Parameter(description = "限定父文件夹ID，0表示全部")
            @RequestParam(value = "parentId", required = false, defaultValue = "0") Long parentId,
            @Parameter(description = "页码")
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量")
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        FolderListResponse response = folderService.searchFolders(keyword, userId, parentId, page, size);
        return Result.success(response);
    }

    @Operation(summary = "获取面包屑", description = "获取文件夹路径导航")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在")
    })
    @GetMapping("/breadcrumb/{id}")
    public Result<BreadcrumbResponse> breadcrumb(
            @Parameter(description = "文件夹ID，0表示根目录")
            @PathVariable("id") Long folderId) {
        Long userId = SecurityUtils.getUserId();
        BreadcrumbResponse response = folderService.getBreadcrumb(folderId, userId);
        return Result.success(response);
    }

    @Operation(summary = "获取文件夹树", description = "获取用户所有文件夹的树形结构")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/tree")
    public Result<FolderTreeResponse> tree() {
        Long userId = SecurityUtils.getUserId();
        FolderTreeResponse response = folderService.getFolderTree(userId);
        return Result.success(response);
    }

    @Operation(summary = "下载文件夹", description = "下载文件夹及其所有内容，打包为ZIP（流式）")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "下载成功"),
        @ApiResponse(responseCode = "404", description = "文件夹不存在"),
        @ApiResponse(responseCode = "403", description = "无权限访问")
    })
    @GetMapping("/download/{id}")
    public void download(
            @Parameter(description = "文件夹ID", required = true) @PathVariable("id") Long folderId,
            HttpServletResponse response) {
        Long userId = SecurityUtils.getUserId();
        // 生产环境：只在DEBUG模式下记录文件夹下载日志
        if (log.isDebugEnabled()) {
            log.debug("用户[{}]下载文件夹[{}]", userId, folderId);
        }
        folderService.downloadFolder(folderId, userId, response);
    }
}

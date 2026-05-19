package com.pan.controller;

import com.pan.common.Result;
import com.pan.dto.request.RecoverFileRequest;
import com.pan.dto.response.RecycleBinDetailResponse;
import com.pan.dto.response.RecycleBinListResponse;
import com.pan.service.RecycleBinService;
import com.pan.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 回收站控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/recycle-bin")
@RequiredArgsConstructor
@Tag(name = "回收站管理", description = "回收站查询、文件恢复、永久删除、清空等接口")
public class RecycleBinController {
    
    private final RecycleBinService recycleBinService;
    
    @Operation(summary = "回收站列表", description = "获取当前用户回收站中的文件列表")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping
    public Result<RecycleBinListResponse> list(
            @Parameter(description = "页码") 
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") 
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size) {
        Long userId = SecurityUtils.getUserId();
        RecycleBinListResponse response = recycleBinService.listRecycleBin(userId, page, size);
        return Result.success(response);
    }
    
    @Operation(summary = "回收站详情", description = "获取回收站中指定记录的详细信息")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "404", description = "回收站记录不存在")
    })
    @GetMapping("/{id}")
    public Result<RecycleBinDetailResponse> detail(@PathVariable("id") Long id) {
        Long userId = SecurityUtils.getUserId();
        RecycleBinDetailResponse response = recycleBinService.getRecycleBinDetail(id, userId);
        return Result.success(response);
    }
    
    @Operation(summary = "恢复文件", description = "将文件/文件夹恢复到指定目录")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "恢复成功"),
        @ApiResponse(responseCode = "404", description = "回收站记录不存在"),
        @ApiResponse(responseCode = "400", description = "文件已过期或恢复失败")
    })
    @PostMapping("/{id}/recover")
    public Result<Map<String, Object>> recover(
            @Parameter(description = "回收站记录ID") @PathVariable("id") Long id,
            @Parameter(description = "恢复请求") @RequestBody RecoverFileRequest request) {
        Long userId = SecurityUtils.getUserId();
        Map<String, Object> result = recycleBinService.recoverFile(id, request, userId);
        return Result.success(result);
    }
    
    @Operation(summary = "永久删除", description = "永久删除文件/文件夹（不可恢复）")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "404", description = "回收站记录不存在")
    })
    @DeleteMapping("/{id}")
    public Result<Void> permanentlyDelete(@PathVariable("id") Long id) {
        Long userId = SecurityUtils.getUserId();
        recycleBinService.permanentlyDelete(id, userId);
        return Result.success(null);
    }
    
    @Operation(summary = "清空回收站", description = "清空当前用户的所有回收站内容")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "清空完成")
    })
    @DeleteMapping("/clear")
    public Result<Map<String, Integer>> clear() {
        Long userId = SecurityUtils.getUserId();
        Map<String, Integer> result = recycleBinService.clearRecycleBin(userId);
        return Result.success(result);
    }
    
    @Operation(summary = "清理过期文件", description = "系统定时清理过期文件（管理员接口）")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "清理完成")
    })
    @DeleteMapping("/cleanup")
    public Result<Map<String, Integer>> cleanup() {
        Map<String, Integer> result = recycleBinService.cleanupExpiredFiles();
        return Result.success(result);
    }
    
    @Operation(summary = "回收站统计", description = "获取回收站统计信息")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功")
    })
    @GetMapping("/stats")
    public Result<RecycleBinListResponse.StatsInfo> stats() {
        Long userId = SecurityUtils.getUserId();
        RecycleBinListResponse.StatsInfo stats = recycleBinService.getStats(userId);
        return Result.success(stats);
    }
}

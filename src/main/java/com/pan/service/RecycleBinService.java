package com.pan.service;

import com.pan.dto.request.RecoverFileRequest;
import com.pan.dto.response.RecycleBinDetailResponse;
import com.pan.dto.response.RecycleBinListResponse;

import java.util.Map;

/**
 * 回收站服务接口
 */
public interface RecycleBinService {
    
    /**
     * 获取回收站列表
     *
     * @param userId 用户ID
     * @param page   页码
     * @param size   每页数量
     * @return 回收站列表响应
     */
    RecycleBinListResponse listRecycleBin(Long userId, Integer page, Integer size);
    
    /**
     * 获取回收站详情
     *
     * @param id     回收站记录ID
     * @param userId 用户ID
     * @return 回收站详情响应
     */
    RecycleBinDetailResponse getRecycleBinDetail(Long id, Long userId);
    
    /**
     * 恢复文件/文件夹
     *
     * @param recycleBinId 回收站记录ID
     * @param request      恢复请求
     * @param userId       用户ID
     * @return 恢复结果
     */
    Map<String, Object> recoverFile(Long recycleBinId, RecoverFileRequest request, Long userId);
    
    /**
     * 永久删除文件/文件夹
     *
     * @param recycleBinId 回收站记录ID
     * @param userId       用户ID
     */
    void permanentlyDelete(Long recycleBinId, Long userId);
    
    /**
     * 清空回收站
     *
     * @param userId 用户ID
     * @return 删除结果 {successCount, failCount}
     */
    Map<String, Integer> clearRecycleBin(Long userId);
    
    /**
     * 清理过期文件（定时任务）
     *
     * @return 清理结果 {successCount, failCount}
     */
    Map<String, Integer> cleanupExpiredFiles();
    
    /**
     * 获取回收站统计信息
     *
     * @param userId 用户ID
     * @return 统计信息
     */
    RecycleBinListResponse.StatsInfo getStats(Long userId);
}

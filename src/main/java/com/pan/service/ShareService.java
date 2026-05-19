package com.pan.service;

import com.pan.dto.request.AccessShareRequest;
import com.pan.dto.request.CreateShareRequest;
import com.pan.dto.request.SaveShareFilesRequest;
import com.pan.dto.request.UpdateShareRequest;
import com.pan.dto.response.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

/**
 * 分享服务接口
 */
public interface ShareService {

    /**
     * 创建分享
     *
     * @param request 创建分享请求
     * @param userId  用户ID
     * @return 创建结果
     */
    CreateShareResponse createShare(CreateShareRequest request, Long userId);

    /**
     * 获取我的分享列表
     *
     * @param userId 用户ID
     * @param page   页码
     * @param size   每页数量
     * @return 分享列表
     */
    ShareListResponse getMyShares(Long userId, Integer page, Integer size);

    /**
     * 获取分享详情
     *
     * @param shareId 分享ID
     * @param userId  用户ID
     * @return 分享详情
     */
    ShareDetailResponse getShareDetail(Long shareId, Long userId);

    /**
     * 更新分享
     *
     * @param shareId 分享ID
     * @param request 更新请求
     * @param userId  用户ID
     * @return 更新结果
     */
    UpdateShareResponse updateShare(Long shareId, UpdateShareRequest request, Long userId);

    /**
     * 删除分享
     *
     * @param shareId 分享ID
     * @param userId  用户ID
     */
    void deleteShare(Long shareId, Long userId);

    /**
     * 访问分享（验证分享码和密码）
     *
     * @param request 访问请求
     * @return 访问结果
     */
    ShareAccessResponse accessShare(AccessShareRequest request);

    /**
     * 获取分享的文件列表
     *
     * @param shareCode 分享码
     * @param request   访问请求（包含密码）
     * @param page      页码
     * @param size      每页数量
     * @return 文件列表
     */
    ShareFilesResponse getShareFiles(String shareCode, AccessShareRequest request, Integer page, Integer size);

    /**
     * 获取分享的文件列表（支持指定文件夹）
     *
     * @param shareCode 分享码
     * @param request   访问请求（包含密码）
     * @param page      页码
     * @param size      每页数量
     * @param folderId  文件夹ID（可选，为空则获取分享根目录）
     * @return 文件列表
     */
    ShareFilesResponse getShareFiles(String shareCode, AccessShareRequest request, Integer page, Integer size, Long folderId);

    /**
     * 保存分享文件到云盘
     *
     * @param request 保存请求
     * @param userId   用户ID
     * @return 保存结果
     */
    SaveShareFilesResponse saveShareFiles(SaveShareFilesRequest request, Long userId);

    /**
     * 下载分享中的文件或文件夹
     *
     * @param shareCode 分享码
     * @param fileId 文件或文件夹ID
     * @param request 访问请求（包含密码）
     * @return 文件资源
     */
    ResponseEntity<Resource> downloadShareFile(String shareCode, Long fileId, AccessShareRequest request);
}

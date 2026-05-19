package com.pan.service;

import com.pan.dto.request.CreateFolderRequest;
import com.pan.dto.request.MoveFolderRequest;
import com.pan.dto.request.RenameFolderRequest;
import com.pan.dto.response.BreadcrumbResponse;
import com.pan.dto.response.FolderDetailResponse;
import com.pan.dto.response.FolderListResponse;
import com.pan.dto.response.FolderTreeResponse;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

/**
 * 文件夹服务接口
 */
public interface FolderService {

    /**
     * 创建文件夹
     *
     * @param request 创建请求
     * @param userId  用户ID
     * @return 文件夹详情
     */
    FolderDetailResponse createFolder(CreateFolderRequest request, Long userId);

    /**
     * 获取文件夹列表
     *
     * @param parentId 父文件夹ID
     * @param userId   用户ID
     * @param page     页码
     * @param size     每页数量
     * @return 文件夹列表
     */
    FolderListResponse listFolders(Long parentId, Long userId, Integer page, Integer size);

    /**
     * 获取文件夹详情
     *
     * @param folderId 文件夹ID
     * @param userId    用户ID
     * @return 文件夹详情
     */
    FolderDetailResponse getFolderDetail(Long folderId, Long userId);

    /**
     * 删除文件夹
     *
     * @param folderId 文件夹ID
     * @param userId   用户ID
     */
    void deleteFolder(Long folderId, Long userId);

    /**
     * 批量删除文件夹
     *
     * @param folderIds 文件夹ID数组
     * @param userId    用户ID
     * @return 删除结果
     */
    java.util.Map<String, Integer> batchDeleteFolders(Long[] folderIds, Long userId);

    /**
     * 移动文件夹
     *
     * @param request 移动请求
     * @param userId  用户ID
     */
    void moveFolder(MoveFolderRequest request, Long userId);

    /**
     * 重命名文件夹
     *
     * @param request 重命名请求
     * @param userId  用户ID
     * @return 文件夹详情
     */
    FolderDetailResponse renameFolder(RenameFolderRequest request, Long userId);

    /**
     * 收藏/取消收藏文件夹
     *
     * @param folderId 文件夹ID
     * @param userId   用户ID
     * @return 文件夹详情
     */
    FolderDetailResponse toggleStar(Long folderId, Long userId);

    /**
     * 获取收藏的文件夹列表
     *
     * @param userId 用户ID
     * @param page   页码
     * @param size   每页数量
     * @return 文件夹列表
     */
    FolderListResponse getStarredFolders(Long userId, Integer page, Integer size);

    /**
     * 搜索文件夹
     *
     * @param keyword  搜索关键词
     * @param userId   用户ID
     * @param parentId 限定父文件夹
     * @param page     页码
     * @param size     每页数量
     * @return 文件夹列表
     */
    FolderListResponse searchFolders(String keyword, Long userId, Long parentId, Integer page, Integer size);

    /**
     * 获取面包屑导航
     *
     * @param folderId 文件夹ID
     * @param userId   用户ID
     * @return 面包屑列表
     */
    BreadcrumbResponse getBreadcrumb(Long folderId, Long userId);

    /**
     * 获取文件夹树
     *
     * @param userId 用户ID
     * @return 文件夹树
     */
    FolderTreeResponse getFolderTree(Long userId);

    /**
     * 从分享复制文件夹到我的云盘（递归复制文件夹及其内容）
     *
     * @param sourceFolderId 源文件夹ID（来自分享者）
     * @param targetParentId 目标父文件夹ID
     * @param userId 当前登录用户ID
     * @return 复制后的文件夹ID，null表示失败
     */
    Long copyFolderFromShare(Long sourceFolderId, Long targetParentId, Long userId);

    /**
     * 下载文件夹及其所有内容，打包为ZIP（流式，一次查询所有子孙文件夹）
     *
     * @param folderId 文件夹ID
     * @param userId 用户ID
     * @param response HttpServletResponse
     */
    void downloadFolder(Long folderId, Long userId, HttpServletResponse response);
}

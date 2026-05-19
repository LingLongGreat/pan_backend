package com.pan.service;

import com.pan.dto.response.*;

public interface AdminService {
    AdminStatsResponse getSystemStats();
    AdminUserListResponse listUsers(int page, int size, String keyword);
    void updateUserStatus(Long userId, Integer status);
    void updateUserStorage(Long userId, Long storageLimit);
    AdminFileListResponse listFiles(int page, int size, String keyword, String fileType);
    void deleteFile(Long fileId);
    AdminShareListResponse listShares(int page, int size, String keyword);
    AdminChartDataResponse getChartData();
    void deleteShare(Long shareId);
}

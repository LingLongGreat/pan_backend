package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AdminChartDataResponse {
    private List<FileTypeStat> fileTypeStats;
    private List<StorageTopUser> storageTopUsers;
    private ShareStats shareStats;
    private List<MonthlyTrend> userRegTrend;
    private List<MonthlyTrend> fileUploadTrend;
    private LoginActivityStats loginActivity;

    @Data
    @AllArgsConstructor
    public static class FileTypeStat {
        private String fileType;
        private String label;
        private long count;
        private long totalSize;
    }

    @Data
    @AllArgsConstructor
    public static class StorageTopUser {
        private String username;
        private long storageUsed;
    }

    @Data
    @AllArgsConstructor
    public static class ShareStats {
        private long totalShares;
        private long activeShares;
        private long totalViews;
        private long totalDownloads;
    }

    @Data
    @AllArgsConstructor
    public static class MonthlyTrend {
        private String month;
        private long count;
        private long totalSize;
    }

    @Data
    @AllArgsConstructor
    public static class LoginActivityStats {
        private long today;
        private long thisWeek;
        private long thisMonth;
        private long older;
    }
}

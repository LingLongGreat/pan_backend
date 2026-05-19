package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminStatsResponse {
    private long totalUsers;
    private long activeUsers;
    private long disabledUsers;
    private long totalFiles;
    private long totalStorageUsed;
}

package com.pan.task;

import com.pan.service.RecycleBinService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 回收站定时清理任务
 * 每天凌晨2点执行，清理过期的回收站文件
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecycleBinCleanupTask {
    
    private final RecycleBinService recycleBinService;
    
    /**
     * 每天凌晨2点执行清理任务
     * Cron表达式: 0 0 2 * * ?
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredFiles() {
        log.info("开始执行回收站过期文件清理任务");
        
        try {
            long startTime = System.currentTimeMillis();
            Map<String, Integer> result = recycleBinService.cleanupExpiredFiles();
            long endTime = System.currentTimeMillis();
            
            log.info("回收站清理任务完成: 成功={}, 失败={}, 耗时={}ms", 
                    result.get("successCount"), 
                    result.get("failCount"),
                    (endTime - startTime));
        } catch (Exception e) {
            log.error("回收站清理任务执行失败", e);
        }
    }
}

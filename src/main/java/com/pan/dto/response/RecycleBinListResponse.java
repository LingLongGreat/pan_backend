package com.pan.dto.response;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 回收站列表响应
 */
@Data
public class RecycleBinListResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 回收站列表
     */
    private List<RecycleBinDetailResponse> list;
    
    /**
     * 总数
     */
    private Long total;
    
    /**
     * 当前页码
     */
    private Integer page;
    
    /**
     * 每页数量
     */
    private Integer size;
    
    /**
     * 统计信息
     */
    private StatsInfo stats;
    
    @Data
    public static class StatsInfo implements Serializable {
        private static final long serialVersionUID = 1L;
        
        /**
         * 文件数量
         */
        private Long fileCount;
        
        /**
         * 文件夹数量
         */
        private Long folderCount;
        
        /**
         * 总大小
         */
        private Long totalSize;
        
        /**
         * 总大小字符串
         */
        private String totalSizeStr;
        
        /**
         * 即将过期数量
         */
        private Long expiringSoonCount;
    }
}

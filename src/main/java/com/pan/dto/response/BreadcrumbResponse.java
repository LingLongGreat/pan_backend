package com.pan.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 面包屑响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BreadcrumbResponse {

    private List<BreadcrumbItem> breadcrumbs;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BreadcrumbItem {
        private Long id;
        private String folderName;
    }
}

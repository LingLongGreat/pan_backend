package com.pan.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 保存分享文件到云盘响应
 */
@Data
@Schema(description = "保存分享文件到云盘响应")
public class SaveShareFilesResponse {

    @Schema(description = "成功保存的文件数量")
    private int successCount;

    @Schema(description = "失败的文件数量")
    private int failCount;

    @Schema(description = "跳过（已存在）的文件数量")
    private int skipCount;

    @Schema(description = "错误信息")
    private String errorMessage;
}

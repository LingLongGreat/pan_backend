package com.pan.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 保存分享文件到云盘请求
 */
@Data
@Schema(description = "保存分享文件到云盘请求")
public class SaveShareFilesRequest {

    @Schema(description = "分享码", required = true)
    @NotBlank(message = "分享码不能为空")
    private String shareCode;

    @Schema(description = "访问密码（如果分享有密码）")
    private String password;

    @Schema(description = "目标文件夹ID，根目录为0")
    private Long targetFolderId = 0L;

    @Schema(description = "是否保存全部（true=全部，false=仅文件）")
    private Boolean saveAll = true;
}

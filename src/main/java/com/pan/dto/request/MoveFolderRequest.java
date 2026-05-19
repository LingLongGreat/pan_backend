package com.pan.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 移动文件夹请求
 */
@Data
public class MoveFolderRequest {

    @NotEmpty(message = "文件夹ID列表不能为空")
    private Long[] folderIds;

    @NotNull(message = "目标文件夹ID不能为空")
    private Long targetParentId;
}

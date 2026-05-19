package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重命名文件夹请求
 */
@Data
public class RenameFolderRequest {

    @NotNull(message = "文件夹ID不能为空")
    private Long id;

    @NotBlank(message = "新文件夹名称不能为空")
    @Size(max = 100, message = "文件夹名称不能超过100个字符")
    private String newFolderName;
}

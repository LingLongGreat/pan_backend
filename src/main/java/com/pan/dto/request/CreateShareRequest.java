package com.pan.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class CreateShareRequest implements Serializable {

    @NotNull(message = "分享类型不能为空")
    @Min(value = 1, message = "分享类型不正确")
    @Max(value = 3, message = "分享类型不正确")
    private Integer shareType;

    private Long fileId;

    private Long folderId;

    private List<Long> fileIds;

    private List<Long> folderIds;

    @Size(min = 4, max = 20, message = "密码长度必须在4-20位之间")
    private String password;

    @Min(value = 0, message = "过期天数不正确")
    @Max(value = 365, message = "过期天数不能超过365天")
    private Integer expireDays = 0;
}

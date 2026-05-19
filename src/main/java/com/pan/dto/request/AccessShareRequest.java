package com.pan.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

@Data
public class AccessShareRequest implements Serializable {

    @NotBlank(message = "分享码不能为空")
    private String shareCode;

    private String password;
}

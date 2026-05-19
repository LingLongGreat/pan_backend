package com.pan.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

@Data
public class UpdateShareRequest implements Serializable {

    @Size(min = 0, max = 20, message = "密码长度不能超过20位")
    private String password;

    @Min(value = 0, message = "过期天数不正确")
    @Max(value = 365, message = "过期天数不能超过365天")
    private Integer expireDays;
}

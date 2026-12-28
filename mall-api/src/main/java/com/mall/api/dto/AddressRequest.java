package com.mall.api.dto;

import jakarta.validation.constraints.NotBlank;

public record AddressRequest(
        @NotBlank(message = "收货人不能为空") String receiverName,
        @NotBlank(message = "手机号不能为空") String phone,
        @NotBlank(message = "省份不能为空") String province,
        @NotBlank(message = "城市不能为空") String city,
        @NotBlank(message = "区县不能为空") String district,
        @NotBlank(message = "详细地址不能为空") String detail,
        Integer isDefault
) {
}

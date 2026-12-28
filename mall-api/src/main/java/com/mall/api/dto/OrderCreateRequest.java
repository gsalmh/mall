package com.mall.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OrderCreateRequest(
        @NotNull(message = "收货地址不能为空") Long addressId,
        List<Long> cartItemIds,
        Long productId,
        Integer quantity
) {
}

package com.mall.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record ProductRequest(
        @NotBlank(message = "商品名称不能为空") String name,
        String subtitle,
        @NotNull(message = "分类不能为空") Long categoryId,
        String mainImage,
        List<String> images,
        @NotNull(message = "价格不能为空") @DecimalMin(value = "0.01", message = "价格必须大于0") BigDecimal price,
        BigDecimal originalPrice,
        @NotNull(message = "库存不能为空") @Min(value = 0, message = "库存不能为负") Integer stock,
        String detail,
        Integer status
) {
}

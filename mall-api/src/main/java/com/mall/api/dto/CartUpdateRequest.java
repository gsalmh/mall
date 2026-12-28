package com.mall.api.dto;

import jakarta.validation.constraints.Min;

public record CartUpdateRequest(
        @Min(value = 1, message = "数量至少为1") Integer quantity,
        Integer checked
) {
}

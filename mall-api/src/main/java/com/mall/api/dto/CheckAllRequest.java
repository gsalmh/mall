package com.mall.api.dto;

import jakarta.validation.constraints.NotNull;

public record CheckAllRequest(
        @NotNull(message = "checked 不能为空") Integer checked
) {
}

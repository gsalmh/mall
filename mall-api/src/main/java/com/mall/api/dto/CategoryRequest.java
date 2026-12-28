package com.mall.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoryRequest(
        @NotBlank(message = "分类名称不能为空") String name,
        Long parentId,
        String icon,
        Integer sort,
        Integer status
) {
}

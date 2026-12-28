package com.mall.api.vo;

import java.math.BigDecimal;

public record CartItemVO(Long id, Long productId, String name, String image, BigDecimal price,
                         Integer stock, Integer productStatus, Integer quantity, Integer checked,
                         BigDecimal subtotal) {
}

package com.mall.api.vo;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.api.entity.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public record ProductVO(Long id, Long categoryId, String name, String subtitle, String mainImage,
                        List<String> images, BigDecimal price, BigDecimal originalPrice,
                        Integer stock, Integer sales, String detail, Integer status,
                        LocalDateTime createTime) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static ProductVO from(Product p) {
        List<String> images = new ArrayList<>();
        if (p.getImages() != null && !p.getImages().isBlank()) {
            try {
                images = MAPPER.readValue(p.getImages(), new TypeReference<List<String>>() {
                });
            } catch (Exception ignored) {
                // 非法 JSON 时忽略
            }
        }
        if (images.isEmpty() && p.getMainImage() != null) {
            images.add(p.getMainImage());
        }
        return new ProductVO(p.getId(), p.getCategoryId(), p.getName(), p.getSubtitle(), p.getMainImage(),
                images, p.getPrice(), p.getOriginalPrice(), p.getStock(), p.getSales(), p.getDetail(),
                p.getStatus(), p.getCreateTime());
    }
}

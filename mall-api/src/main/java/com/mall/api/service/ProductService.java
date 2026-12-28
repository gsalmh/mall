package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.api.dto.ProductRequest;
import com.mall.api.entity.Category;
import com.mall.api.entity.Product;
import com.mall.api.mapper.CategoryMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.vo.ProductVO;
import com.mall.common.exception.BizException;
import com.mall.common.result.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String DETAIL_KEY = "product:detail:";
    private static final Duration DETAIL_TTL = Duration.ofMinutes(30);

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final CategoryService categoryService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProductService(ProductMapper productMapper, CategoryMapper categoryMapper,
                          CategoryService categoryService, StringRedisTemplate redisTemplate,
                          ObjectMapper objectMapper) {
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
        this.categoryService = categoryService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public PageResult<ProductVO> page(Long categoryId, String keyword, String sort, int page, int size) {
        page = Math.max(page, 1);
        size = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1);
        if (categoryId != null) {
            wrapper.in(Product::getCategoryId, categoryService.collectCategoryIds(categoryId));
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Product::getName, kw).or().like(Product::getSubtitle, kw));
        }
        switch (sort == null ? "default" : sort) {
            case "sales_desc" -> wrapper.orderByDesc(Product::getSales);
            case "price_asc" -> wrapper.orderByAsc(Product::getPrice);
            case "price_desc" -> wrapper.orderByDesc(Product::getPrice);
            case "newest" -> wrapper.orderByDesc(Product::getCreateTime);
            default -> wrapper.orderByDesc(Product::getId);
        }
        Page<Product> result = productMapper.selectPage(new Page<>(page, size), wrapper);
        List<ProductVO> list = result.getRecords().stream().map(ProductVO::from).toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public ProductVO detail(Long id) {
        String key = DETAIL_KEY + id;
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, ProductVO.class);
            }
        } catch (Exception e) {
            log.warn("Redis 读取商品缓存失败: {}", e.getMessage());
        }

        Product p = productMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw BizException.notFound("商品不存在或已下架");
        }
        ProductVO vo = ProductVO.from(p);
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(vo), DETAIL_TTL);
        } catch (Exception e) {
            log.warn("Redis 写入商品缓存失败: {}", e.getMessage());
        }
        return vo;
    }

    public List<ProductVO> hot() {
        List<Product> list = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getSales)
                .last("LIMIT 8"));
        return list.stream().map(ProductVO::from).toList();
    }

    public PageResult<ProductVO> adminPage(Long categoryId, String keyword, Integer status, int page, int size) {
        page = Math.max(page, 1);
        size = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        if (categoryId != null) {
            wrapper.in(Product::getCategoryId, categoryService.collectCategoryIds(categoryId));
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Product::getName, kw).or().like(Product::getSubtitle, kw));
        }
        if (status != null) {
            wrapper.eq(Product::getStatus, status);
        }
        wrapper.orderByDesc(Product::getId);
        Page<Product> result = productMapper.selectPage(new Page<>(page, size), wrapper);
        List<ProductVO> list = result.getRecords().stream().map(ProductVO::from).toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public ProductVO create(ProductRequest req) {
        Category category = categoryMapper.selectById(req.categoryId());
        if (category == null) {
            throw BizException.notFound("分类不存在");
        }
        Product p = new Product();
        applyRequest(p, req);
        p.setSales(0);
        p.setVersion(0);
        productMapper.insert(p);
        evictCache(p.getId());
        return ProductVO.from(productMapper.selectById(p.getId()));
    }

    public ProductVO update(Long id, ProductRequest req) {
        Product p = productMapper.selectById(id);
        if (p == null) {
            throw BizException.notFound("商品不存在");
        }
        Category category = categoryMapper.selectById(req.categoryId());
        if (category == null) {
            throw BizException.notFound("分类不存在");
        }
        applyRequest(p, req);
        int rows = productMapper.updateById(p);
        if (rows == 0) {
            throw BizException.conflict("商品已被其他操作修改，请刷新后重试");
        }
        evictCache(id);
        return ProductVO.from(productMapper.selectById(id));
    }

    public void delete(Long id) {
        Product p = productMapper.selectById(id);
        if (p == null) {
            throw BizException.notFound("商品不存在");
        }
        productMapper.deleteById(id);
        evictCache(id);
    }

    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(400, "status 只能为 0 或 1");
        }
        Product p = productMapper.selectById(id);
        if (p == null) {
            throw BizException.notFound("商品不存在");
        }
        p.setStatus(status);
        productMapper.updateById(p);
        evictCache(id);
    }

    public void evictCache(Long id) {
        try {
            redisTemplate.delete(DETAIL_KEY + id);
        } catch (Exception e) {
            log.warn("Redis 删除商品缓存失败: {}", e.getMessage());
        }
    }

    private void applyRequest(Product p, ProductRequest req) {
        p.setCategoryId(req.categoryId());
        p.setName(req.name());
        p.setSubtitle(req.subtitle());
        p.setMainImage(req.mainImage());
        try {
            p.setImages(req.images() == null ? null : objectMapper.writeValueAsString(req.images()));
        } catch (Exception e) {
            throw new BizException(400, "images 格式错误");
        }
        p.setPrice(req.price());
        p.setOriginalPrice(req.originalPrice());
        p.setStock(req.stock());
        p.setDetail(req.detail());
        p.setStatus(req.status() == null ? 1 : req.status());
    }
}

package com.mall.api.controller;

import com.mall.api.service.ProductService;
import com.mall.api.vo.ProductVO;
import com.mall.common.result.PageResult;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "商品")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "商品分页列表")
    @GetMapping
    public R<PageResult<ProductVO>> page(@RequestParam(required = false) Long categoryId,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String sort,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "12") int size) {
        return R.ok(productService.page(categoryId, keyword, sort, page, size));
    }

    @Operation(summary = "热销商品")
    @GetMapping("/hot")
    public R<List<ProductVO>> hot() {
        return R.ok(productService.hot());
    }

    @Operation(summary = "商品详情")
    @GetMapping("/{id}")
    public R<ProductVO> detail(@PathVariable Long id) {
        return R.ok(productService.detail(id));
    }
}

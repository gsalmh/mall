package com.mall.api.controller.admin;

import com.mall.api.dto.ProductRequest;
import com.mall.api.dto.StatusRequest;
import com.mall.api.security.RequireAdmin;
import com.mall.api.service.ProductService;
import com.mall.api.vo.ProductVO;
import com.mall.common.result.PageResult;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "后台-商品管理")
@RestController
@RequestMapping("/api/admin/products")
@RequireAdmin
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "商品分页列表")
    @GetMapping
    public R<PageResult<ProductVO>> page(@RequestParam(required = false) Long categoryId,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Integer status,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "10") int size) {
        return R.ok(productService.adminPage(categoryId, keyword, status, page, size));
    }

    @Operation(summary = "新增商品")
    @PostMapping
    public R<ProductVO> create(@Valid @RequestBody ProductRequest req) {
        return R.ok(productService.create(req));
    }

    @Operation(summary = "修改商品")
    @PutMapping("/{id}")
    public R<ProductVO> update(@PathVariable Long id, @Valid @RequestBody ProductRequest req) {
        return R.ok(productService.update(id, req));
    }

    @Operation(summary = "删除商品")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return R.ok();
    }

    @Operation(summary = "上下架")
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        productService.updateStatus(id, req.status());
        return R.ok();
    }
}

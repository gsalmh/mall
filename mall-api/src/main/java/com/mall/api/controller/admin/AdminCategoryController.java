package com.mall.api.controller.admin;

import com.mall.api.dto.CategoryRequest;
import com.mall.api.entity.Category;
import com.mall.api.security.RequireAdmin;
import com.mall.api.service.CategoryService;
import com.mall.api.vo.CategoryVO;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "后台-分类管理")
@RestController
@RequestMapping("/api/admin/categories")
@RequireAdmin
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "全部分类树")
    @GetMapping
    public R<List<CategoryVO>> list() {
        return R.ok(categoryService.tree(false));
    }

    @Operation(summary = "新增分类")
    @PostMapping
    public R<Category> create(@Valid @RequestBody CategoryRequest req) {
        return R.ok(categoryService.create(req));
    }

    @Operation(summary = "修改分类")
    @PutMapping("/{id}")
    public R<Category> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest req) {
        return R.ok(categoryService.update(id, req));
    }

    @Operation(summary = "删除分类")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return R.ok();
    }
}

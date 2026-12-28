package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.api.dto.CategoryRequest;
import com.mall.api.entity.Category;
import com.mall.api.entity.Product;
import com.mall.api.mapper.CategoryMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.vo.CategoryVO;
import com.mall.common.exception.BizException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    public CategoryService(CategoryMapper categoryMapper, ProductMapper productMapper) {
        this.categoryMapper = categoryMapper;
        this.productMapper = productMapper;
    }

    /**
     * 分类树，onlyEnabled=true 时只返回启用分类（前台）
     */
    public List<CategoryVO> tree(boolean onlyEnabled) {
        LambdaQueryWrapper<Category> wrapper = new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId);
        if (onlyEnabled) {
            wrapper.eq(Category::getStatus, 1);
        }
        List<Category> all = categoryMapper.selectList(wrapper);
        Map<Long, CategoryVO> map = new LinkedHashMap<>();
        for (Category c : all) {
            map.put(c.getId(), CategoryVO.from(c));
        }
        List<CategoryVO> roots = new ArrayList<>();
        for (Category c : all) {
            CategoryVO vo = map.get(c.getId());
            if (c.getParentId() == null || c.getParentId() == 0) {
                roots.add(vo);
            } else {
                CategoryVO parent = map.get(c.getParentId());
                if (parent != null) {
                    parent.getChildren().add(vo);
                }
            }
        }
        return roots;
    }

    /**
     * 返回某分类及其所有子分类的 id 列表
     */
    public List<Long> collectCategoryIds(Long categoryId) {
        List<Category> all = categoryMapper.selectList(null);
        List<Long> ids = new ArrayList<>();
        ids.add(categoryId);
        boolean added = true;
        while (added) {
            added = false;
            for (Category c : all) {
                if (c.getParentId() != null && ids.contains(c.getParentId()) && !ids.contains(c.getId())) {
                    ids.add(c.getId());
                    added = true;
                }
            }
        }
        return ids;
    }

    public Category create(CategoryRequest req) {
        Long parentId = req.parentId() == null ? 0L : req.parentId();
        if (parentId != 0) {
            Category parent = categoryMapper.selectById(parentId);
            if (parent == null) {
                throw BizException.notFound("父分类不存在");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0) {
                throw new BizException(400, "仅支持二级分类");
            }
        }
        Category c = new Category();
        c.setParentId(parentId);
        c.setName(req.name());
        c.setIcon(req.icon());
        c.setSort(req.sort() == null ? 0 : req.sort());
        c.setStatus(req.status() == null ? 1 : req.status());
        categoryMapper.insert(c);
        return c;
    }

    public Category update(Long id, CategoryRequest req) {
        Category c = categoryMapper.selectById(id);
        if (c == null) {
            throw BizException.notFound("分类不存在");
        }
        Long parentId = req.parentId() == null ? c.getParentId() : req.parentId();
        if (parentId != null && parentId.equals(id)) {
            throw new BizException(400, "父分类不能是自身");
        }
        if (parentId != null && parentId != 0) {
            Category parent = categoryMapper.selectById(parentId);
            if (parent == null) {
                throw BizException.notFound("父分类不存在");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0) {
                throw new BizException(400, "仅支持二级分类");
            }
        }
        c.setParentId(parentId);
        c.setName(req.name());
        c.setIcon(req.icon());
        c.setSort(req.sort() == null ? c.getSort() : req.sort());
        c.setStatus(req.status() == null ? c.getStatus() : req.status());
        categoryMapper.updateById(c);
        return c;
    }

    public void delete(Long id) {
        Category c = categoryMapper.selectById(id);
        if (c == null) {
            throw BizException.notFound("分类不存在");
        }
        Long children = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, id));
        if (children > 0) {
            throw BizException.conflict("该分类下存在子分类，无法删除");
        }
        Long products = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getCategoryId, id));
        if (products > 0) {
            throw BizException.conflict("该分类下存在商品，无法删除");
        }
        categoryMapper.deleteById(id);
    }
}

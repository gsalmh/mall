package com.mall.api.vo;

import com.mall.api.entity.Category;

import java.util.ArrayList;
import java.util.List;

public class CategoryVO {
    private Long id;
    private Long parentId;
    private String name;
    private String icon;
    private Integer sort;
    private Integer status;
    private List<CategoryVO> children = new ArrayList<>();

    public static CategoryVO from(Category c) {
        CategoryVO vo = new CategoryVO();
        vo.id = c.getId();
        vo.parentId = c.getParentId();
        vo.name = c.getName();
        vo.icon = c.getIcon();
        vo.sort = c.getSort();
        vo.status = c.getStatus();
        return vo;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public List<CategoryVO> getChildren() { return children; }
    public void setChildren(List<CategoryVO> children) { this.children = children; }
}

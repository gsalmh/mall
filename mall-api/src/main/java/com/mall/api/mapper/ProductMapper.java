package com.mall.api.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.api.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 原子扣减库存，返回影响行数（0 表示库存不足或已下架）
     */
    @Update("UPDATE product SET stock = stock - #{qty}, sales = sales + #{qty}, update_time = NOW() " +
            "WHERE id = #{id} AND status = 1 AND stock >= #{qty}")
    int deductStock(@Param("id") Long id, @Param("qty") int qty);

    /**
     * 回滚库存与销量
     */
    @Update("UPDATE product SET stock = stock + #{qty}, sales = GREATEST(sales - #{qty}, 0), update_time = NOW() " +
            "WHERE id = #{id}")
    int restoreStock(@Param("id") Long id, @Param("qty") int qty);
}

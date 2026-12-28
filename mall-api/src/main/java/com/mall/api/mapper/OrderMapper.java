package com.mall.api.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.api.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM orders WHERE status IN ('PAID','SHIPPED','COMPLETED')")
    BigDecimal sumSalesAmount();

    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM orders WHERE status IN ('PAID','SHIPPED','COMPLETED') AND user_id = #{userId}")
    BigDecimal sumSalesAmountByUser(@Param("userId") Long userId);
}

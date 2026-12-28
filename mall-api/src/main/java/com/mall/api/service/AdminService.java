package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.api.entity.Order;
import com.mall.api.entity.Product;
import com.mall.api.entity.User;
import com.mall.api.mapper.OrderMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.mapper.UserMapper;
import com.mall.api.vo.DashboardVO;
import com.mall.api.vo.UserVO;
import com.mall.common.enums.OrderStatus;
import com.mall.common.exception.BizException;
import com.mall.common.result.PageResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AdminService {

    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;

    public AdminService(ProductMapper productMapper, OrderMapper orderMapper, UserMapper userMapper) {
        this.productMapper = productMapper;
        this.orderMapper = orderMapper;
        this.userMapper = userMapper;
    }

    public DashboardVO dashboard() {
        long productCount = productMapper.selectCount(null);
        long orderCount = orderMapper.selectCount(null);
        BigDecimal sales = orderMapper.sumSalesAmount();
        long pendingShip = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getStatus, OrderStatus.PAID.name()));
        long userCount = userMapper.selectCount(null);
        return new DashboardVO(productCount, orderCount, sales == null ? BigDecimal.ZERO : sales,
                pendingShip, userCount);
    }

    public PageResult<UserVO> users(String keyword, int page, int size) {
        page = Math.max(page, 1);
        size = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>().orderByAsc(User::getId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getNickname, kw));
        }
        Page<User> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        List<UserVO> list = result.getRecords().stream().map(UserVO::from).toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public void updateUserStatus(Long operatorId, Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(400, "status 只能为 0 或 1");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        if ("ADMIN".equals(user.getRole())) {
            throw BizException.forbidden("不能修改管理员状态");
        }
        if (operatorId != null && operatorId.equals(userId)) {
            throw BizException.forbidden("不能修改自己的状态");
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }
}

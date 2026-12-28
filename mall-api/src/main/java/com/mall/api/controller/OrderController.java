package com.mall.api.controller;

import com.mall.api.dto.OrderCreateRequest;
import com.mall.api.security.LoginUser;
import com.mall.api.service.OrderService;
import com.mall.api.vo.OrderVO;
import com.mall.common.result.PageResult;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "订单")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "提交订单")
    @PostMapping
    public R<OrderVO> create(@Valid @RequestBody OrderCreateRequest req) {
        return R.ok(orderService.create(LoginUser.currentUserId(), req));
    }

    @Operation(summary = "我的订单")
    @GetMapping
    public R<PageResult<OrderVO>> list(@RequestParam(required = false) String status,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return R.ok(orderService.myOrders(LoginUser.currentUserId(), status, page, size));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{orderNo}")
    public R<OrderVO> detail(@PathVariable String orderNo) {
        return R.ok(orderService.myOrderDetail(LoginUser.currentUserId(), orderNo));
    }

    @Operation(summary = "模拟支付")
    @PostMapping("/{orderNo}/pay")
    public R<OrderVO> pay(@PathVariable String orderNo) {
        return R.ok(orderService.pay(LoginUser.currentUserId(), orderNo));
    }

    @Operation(summary = "取消订单")
    @PostMapping("/{orderNo}/cancel")
    public R<Void> cancel(@PathVariable String orderNo) {
        orderService.cancel(LoginUser.currentUserId(), orderNo);
        return R.ok();
    }

    @Operation(summary = "确认收货")
    @PostMapping("/{orderNo}/confirm")
    public R<Void> confirm(@PathVariable String orderNo) {
        orderService.confirm(LoginUser.currentUserId(), orderNo);
        return R.ok();
    }
}

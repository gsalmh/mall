package com.mall.api.controller;

import com.mall.api.security.LoginUser;
import com.mall.api.service.OrderService;
import com.mall.api.vo.OrderVO;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "支付")
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final OrderService orderService;

    public PaymentController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "模拟支付成功（幂等）")
    @PostMapping("/{orderNo}/mock-success")
    public R<OrderVO> mockSuccess(@PathVariable String orderNo) {
        return R.ok(orderService.pay(LoginUser.currentUserId(), orderNo));
    }
}

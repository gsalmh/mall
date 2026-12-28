package com.mall.api.controller.admin;

import com.mall.api.security.RequireAdmin;
import com.mall.api.service.OrderService;
import com.mall.api.vo.OrderVO;
import com.mall.common.result.PageResult;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "后台-订单管理")
@RestController
@RequestMapping("/api/admin/orders")
@RequireAdmin
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "订单分页列表")
    @GetMapping
    public R<PageResult<OrderVO>> page(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) String orderNo,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return R.ok(orderService.adminPage(status, orderNo, page, size));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{orderNo}")
    public R<OrderVO> detail(@PathVariable String orderNo) {
        return R.ok(orderService.adminDetail(orderNo));
    }

    @Operation(summary = "发货")
    @PostMapping("/{orderNo}/ship")
    public R<Void> ship(@PathVariable String orderNo) {
        orderService.ship(orderNo);
        return R.ok();
    }
}

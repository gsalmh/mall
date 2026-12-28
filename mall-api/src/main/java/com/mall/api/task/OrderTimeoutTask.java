package com.mall.api.task;

import com.mall.api.entity.Order;
import com.mall.api.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderTimeoutTask {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutTask.class);

    private final OrderService orderService;

    public OrderTimeoutTask(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void cancelTimeoutOrders() {
        List<Order> timeoutOrders = orderService.findTimeoutOrders();
        if (timeoutOrders.isEmpty()) {
            return;
        }
        log.info("发现 {} 个超时未支付订单，开始自动取消", timeoutOrders.size());
        for (Order order : timeoutOrders) {
            try {
                orderService.cancelTimeoutOrder(order.getId());
            } catch (Exception e) {
                log.error("自动取消订单 {} 失败: {}", order.getOrderNo(), e.getMessage());
            }
        }
    }
}

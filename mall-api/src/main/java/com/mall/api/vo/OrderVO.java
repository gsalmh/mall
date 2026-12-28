package com.mall.api.vo;

import com.mall.api.entity.Order;
import com.mall.api.entity.OrderItem;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderVO(Long id, String orderNo, Long userId, String status, BigDecimal totalAmount,
                      BigDecimal payAmount, String receiverName, String receiverPhone,
                      String receiverAddress, LocalDateTime payTime, LocalDateTime shipTime,
                      LocalDateTime completeTime, LocalDateTime cancelTime, LocalDateTime createTime,
                      List<OrderItem> items) {

    public static OrderVO from(Order o, List<OrderItem> items) {
        return new OrderVO(o.getId(), o.getOrderNo(), o.getUserId(), o.getStatus(), o.getTotalAmount(),
                o.getPayAmount(), o.getReceiverName(), o.getReceiverPhone(), o.getReceiverAddress(),
                o.getPayTime(), o.getShipTime(), o.getCompleteTime(), o.getCancelTime(), o.getCreateTime(),
                items);
    }
}

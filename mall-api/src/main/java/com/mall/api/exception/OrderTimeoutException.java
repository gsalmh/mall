package com.mall.api.exception;

import com.mall.common.exception.BizException;

/**
 * 订单超时异常：支付时发现订单已超时，需要提交"取消订单并回滚库存"的变更后再抛出，因此不触发事务回滚。
 */
public class OrderTimeoutException extends BizException {

    public OrderTimeoutException(String message) {
        super(409, message);
    }
}

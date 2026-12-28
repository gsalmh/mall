package com.mall.common.enums;

public enum OrderStatus {
    PENDING_PAY,
    PAID,
    SHIPPED,
    COMPLETED,
    CANCELLED;

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (OrderStatus s : values()) {
            if (s.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}

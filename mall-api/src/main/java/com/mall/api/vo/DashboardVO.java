package com.mall.api.vo;

import java.math.BigDecimal;

public record DashboardVO(long productCount, long orderCount, BigDecimal salesAmount,
                          long pendingShipCount, long userCount) {
}

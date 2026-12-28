# 订单事务与并发控制

实现入口为 [OrderService](../../mall-api/src/main/java/com/mall/api/service/OrderService.java) 和 [ProductMapper](../../mall-api/src/main/java/com/mall/api/mapper/ProductMapper.java)。各状态对应的用户操作见[交易规则](../product/business-rules.md)。

## 提交订单

1. 检查地址归属。立即购买按 `productId`、`quantity` 生成明细。购物车结算按当前用户的条目 ID 查询，未指定条目时使用已勾选项。
2. 从商品表读取价格，计算小计和应付金额。逐项执行条件更新，仅当 `id` 匹配、`status = 1` 且 `stock >= 购买数量` 时扣库存并增加销量。
3. 任一商品更新行数为零时抛出业务异常，整个事务回滚。后台编辑商品使用 `@Version`，下单扣库存的 SQL 不比较 `version`。
4. 写入订单、收货快照和商品明细，删除本次结算的购物车条目。立即购买不影响购物车。库存变化时删除相关商品详情缓存。

## 状态竞争

状态更新同时匹配订单 ID 和预期旧状态。支付和取消都要求 `PENDING_PAY`，只有成功修改状态的事务才能继续写流水或归还库存。重复支付请求读到 `PAID` 时直接返回原订单。并发更新失败时客户端应刷新订单再决定下一步。

取消按快照数量恢复库存，并从销量中扣回对应件数，最低为零。取消不会恢复已删除的购物车条目。发货要求 `PAID`，确认收货要求 `SHIPPED`。

## 两条超时处理路径

- [OrderTimeoutTask](../../mall-api/src/main/java/com/mall/api/task/OrderTimeoutTask.java) 启动约 60 秒后首次扫描，每轮结束 5 分钟后再次扫描。逐单处理创建超过 30 分钟的待支付订单。
- 顾客支付时也会检查时间。超时后先取消再抛出 `OrderTimeoutException`。支付方法通过 `noRollbackFor` 保留这次取消和库存恢复，因此收到超时错误后应能查到已取消订单。

MySQL 事务只覆盖数据库写入。Redis 删除失败或数据库回滚时，缓存状态可能与库内值不同。排查交易结果时优先[核对数据库](../database/schema.md)。

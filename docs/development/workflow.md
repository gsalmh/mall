# 代码导航

## 按页面定位

| 应用 | 页面路径 | 代码入口 |
| --- | --- | --- |
| 商城浏览 | `/`、`/products`、`/product/:id` | [商城页面](../../mall-web/src/views/) |
| 登录与个人中心 | `/login`、`/register`、`/profile` | [商城路由](../../mall-web/src/router/) |
| 交易 | `/cart`、`/checkout`、`/pay/:orderNo`、`/orders`、`/order/:orderNo` | [商城接口封装](../../mall-web/src/api/)、[Pinia 状态](../../mall-web/src/stores/) |
| 后台 | `/login`、`/dashboard`、`/categories`、`/products`、`/orders`、`/users` | [后台路由](../../mall-admin/src/router/)、[后台页面](../../mall-admin/src/views/)、[后台接口封装](../../mall-admin/src/api/) |

## 以订单字段变更为例

1. 在[后端源码](../../mall-api/src/main/java/com/mall/api/)确认字段属于订单、订单明细还是派生展示值。需要持久化时同步检查 `entity`、`mapper` 和建表脚本，已有数据库另行升级。
2. 在 `OrderService` 检查创建、列表和详情的映射。用户端和管理端共用订单数据，关注返回字段是否适合两个角色查看。
3. 对照 `OrderController` 与 `AdminOrderController` 更新 `dto`、`vo` 和接口说明。通过本地 OpenAPI 查看实际返回结构。
4. 分别检查商城订单详情与后台订单详情，运行[对应测试](../testing/verification.md)。若业务语义发生变化，同步更新产品规则和验收场景。

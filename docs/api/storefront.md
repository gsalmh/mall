# 商城接口

路径前缀 `/api`。注册、登录及下表中的商品与分类查询公开，其余请求需要[登录令牌](conventions.md)。

## 浏览商品

| 方法与路径 | 参数和结果 |
| --- | --- |
| `GET /categories` | 启用的分类树，二级分类位于 `children` |
| `GET /products` | `categoryId`、`keyword`、`sort` 可选，默认 `page=1&size=12` |
| `GET /products/hot` | 按销量降序取最多 8 件上架商品 |
| `GET /products/{id}` | 商品详情，下架或不存在时业务码为 404 |

`sort` 支持 `sales_desc`、`price_asc`、`price_desc`、`newest`，省略时使用默认排序。`newest` 按创建时间排序。

## 地址与购物车

| 方法与路径 | 入参或用途 |
| --- | --- |
| `GET /addresses`、`POST /addresses` | 查询或新增地址 |
| `PUT /addresses/{id}`、`DELETE /addresses/{id}` | 更新或删除自己的地址 |
| `GET /cart` | 返回 `items`、`totalQuantity`、`checkedCount`、`checkedAmount` |
| `POST /cart` | `{"productId":1,"quantity":2}`，同款累加并勾选 |
| `PUT /cart/{id}`、`DELETE /cart/{id}` | 修改数量或勾选状态，或删除购物车条目。更新示例 `{"quantity":1,"checked":0}` |
| `PUT /cart/check-all` | `{"checked":1}` 全选，传 `0` 取消全选 |

新增或更新地址的请求体示例：

```json
{
  "receiverName": "测试用户", "phone": "13800000000",
  "province": "上海市", "city": "上海市", "district": "浦东新区",
  "detail": "示例路 1 号", "isDefault": 1
}
```

## 创建与处理订单

调用 `POST /orders` 时从下表选择一种 JSON 请求体。示例 ID 需换成当前账号的实际数据。

| 场景 | 请求体 |
| --- | --- |
| 立即购买 | `{"addressId":4,"productId":1,"quantity":2}` |
| 指定购物车条目 | `{"addressId":4,"cartItemIds":[7,9]}` |
| 当前已勾选条目 | `{"addressId":4}` |

`cartItemIds` 取自 `GET /cart` 的 `items[].id`。空数组会回退到已勾选项，前端无选择时应拦截提交。服务端以商品表价格计算金额，返回 `data.orderNo` 和 `data.payAmount` 等订单信息。

| 方法与路径 | 用途 |
| --- | --- |
| `GET /orders` | 当前用户订单，可按 `status` 筛选，默认 `page=1&size=10` |
| `GET /orders/{orderNo}` | 查看订单和快照明细 |
| `POST /orders/{orderNo}/pay` | 模拟支付。超时返回业务码 409，并关闭订单 |
| `POST /payments/{orderNo}/mock-success` | 同样调用支付逻辑，已处于 `PAID` 时返回原订单 |
| `POST /orders/{orderNo}/cancel` | 取消待支付订单 |
| `POST /orders/{orderNo}/confirm` | [后台发货](admin.md)后确认收货 |

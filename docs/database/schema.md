# 数据模型与初始化

启动时按顺序执行 [schema.sql](../../mall-api/src/main/resources/db/schema.sql) 和 [data.sql](../../mall-api/src/main/resources/db/data.sql)。前者使用 `CREATE TABLE IF NOT EXISTS`，后者用 `INSERT IGNORE` 写入用户、分类和商品。重启不会给已有表补列，也不会覆盖相同主键的商品库存。修改表结构时需为存量库单独执行对应变更。

## 逻辑关系

```mermaid
erDiagram
    user ||--o{ address : owns
    user ||--o{ cart_item : selects
    product ||--o{ cart_item : references
    category ||--o{ product : contains
    category o|--o{ category : parent
    user ||--o{ orders : places
    orders ||--|{ order_item : contains
    orders ||--o{ payment : records
```

图中连线为业务关联。建表脚本没有声明外键，删除和归属检查由应用执行。

| 表 | 主要约束与访问方式 |
| --- | --- |
| `user` | `username` 唯一，`role` 区分用户和管理员，`status` 控制账号启用状态 |
| `category` | `parent_id` 关联上级分类并建索引，用于加载两级分类树 |
| `product` | 按 `category_id`、`status` 分别建索引，`stock` 为可用库存，`sales` 为销量，`version` 用于乐观锁 |
| `cart_item` | `(user_id, product_id)` 联合唯一，重复加购更新数量，`checked` 记录勾选状态 |
| `address` | 按 `user_id` 查询，默认地址由服务层维护 |
| `orders` | `order_no` 唯一，对外查询使用订单号。`user_id`、`status` 分别建索引，收货信息独立保存 |
| `order_item` | 按 `order_id` 关联订单主键，保留下单时的商品名称、价格、数量等快照 |
| `payment` | `pay_no` 唯一，`order_id` 是普通索引，同一订单的重复支付由状态检查拦截 |

## 核对单笔订单

在 `mall` 库中把示例值换成实际订单号。分别查询明细和流水，避免多行商品导致支付金额重复统计。

```sql
SET @order_no = '替换为订单号';
SELECT id, status, total_amount, pay_amount, create_time
FROM orders WHERE order_no = @order_no;

SELECT i.product_id, i.quantity, i.price, i.price * i.quantity AS subtotal
FROM order_item i JOIN orders o ON o.id = i.order_id
WHERE o.order_no = @order_no;

SELECT p.pay_no, p.amount, p.status
FROM payment p JOIN orders o ON o.id = p.order_id
WHERE o.order_no = @order_no;
```

当前无折扣，明细小计之和应与 `total_amount`、`pay_amount` 相同。待支付订单也有应付金额，判断是否已支付还需看订单状态和成功流水。

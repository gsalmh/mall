# 后台接口

以下路径相对 `/api/admin`，均需 `ADMIN` 令牌。列表分页参数为 `page`、`size`，默认第 1 页，每页 10 条。请求字段约束见[请求对象](../../mall-api/src/main/java/com/mall/api/dto/)。

| 方法与路径 | 用途与限制 |
| --- | --- |
| `GET /dashboard` | 返回商品数、订单数、销售额、待发货数和用户数，详见[统计口径](../product/business-rules.md) |
| `GET /categories`、`POST /categories` | 查询含停用项的分类树或新增分类 |
| `PUT /categories/{id}`、`DELETE /categories/{id}` | 修改或删除分类，有子分类或商品关联时不能删除 |
| `GET /products`、`POST /products` | 按 `keyword`、`categoryId`、`status` 分页，或新增商品 |
| `PUT /products/{id}`、`DELETE /products/{id}` | 编辑或删除商品 |
| `PUT /products/{id}/status` | `{"status":1}` 上架，`0` 下架 |
| `GET /orders`、`GET /orders/{orderNo}` | 按 `status`、`orderNo` 筛选列表，或按订单号取详情 |
| `POST /orders/{orderNo}/ship` | 仅 `PAID` 可发货，成功后为 `SHIPPED` |
| `GET /users` | 按 `keyword` 搜索并分页 |
| `PUT /users/{id}/status` | `{"status":0}` 封禁，`1` 启用，禁止封禁自己和管理员 |
| `POST /files/upload` | `multipart/form-data`，文件字段为 `file`，图片上限 5 MB |

上传商品图片时复用[登录示例](conventions.md)的 `BASE`，将 `TOKEN` 换为管理员令牌。

```bash
curl -s "$BASE/admin/files/upload" -H "Authorization: Bearer $TOKEN" \
  -F 'file=@./product.png'
```

成功后将 `data.url` 用作商品图片地址。它以 `/uploads/` 开头，浏览器加载时无需拼接 `/api`。

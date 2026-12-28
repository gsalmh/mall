# 调用约定

本地 API 根地址为 `http://localhost:8080/api`。启动后可在 `http://localhost:8080/doc.html` 查看 Knife4j，或从 `/v3/api-docs` 获取 OpenAPI 定义。以下文档的接口路径均相对 `/api`。

## 登录与身份

`POST /auth/register` 接收 `username`（3–30 字符）、`password`（6–32 字符），可选 `nickname`、`phone`。注册返回用户信息。调用 `POST /auth/login` 获取 `data.token`。

```bash
BASE=http://localhost:8080/api
curl -s "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"user1","password":"123456"}'
```

将返回的令牌填入下方变量。默认有效期为 7 天。后台使用同一登录接口，以管理员身份登录。

```bash
TOKEN='替换为 data.token'
curl -s "$BASE/auth/me" -H "Authorization: Bearer $TOKEN"
```

## 解析响应

成功响应示例为 `{"code":200,"message":"success","data":null}`。分页数据在 `data` 内，字段为 `list`、`total`、`page`、`size`。页码从 1 开始。

| HTTP | `code` | 客户端处理 |
| --- | --- | --- |
| 200 | 200 | 读取 `data`，无返回值的写操作允许为空 |
| 200 | 400、404、409 | 分别检查入参、资源可见性、库存或状态冲突。读取 `message` 提示用户 |
| 401、403 | 401、403 | 检查登录令牌或管理员权限 |
| 404 | 404 | 检查请求路径或静态资源地址 |
| 500 | 500 | 检查后端异常日志 |

处理逻辑见 [GlobalExceptionHandler](../../mall-api/src/main/java/com/mall/api/exception/GlobalExceptionHandler.java)。订单提交后若网络中断，先查询订单列表核实结果，创建接口没有客户端幂等键。

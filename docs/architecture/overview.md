# 系统组成与请求链路

两个 Vue 应用共享一个 Spring Boot 服务。Maven 父工程构建 `mall-common` 和 `mall-api`，两个前端各自安装依赖、构建和发布。

```mermaid
flowchart LR
    Store["mall-web · 5173"] --> API["mall-api · 8080"]
    Admin["mall-admin · 5174"] --> API
    API --> DB[("MySQL · 3307")]
    API --> Cache[("Redis · 6379")]
    API --> Files["本地 uploads"]
    Task["OrderTimeoutTask"] --> Service["OrderService"]
    Service --> DB
    Service --> Cache
```

图中端口为本地开发配置。定时任务和订单服务都在 `mall-api` 进程内运行。

## 一次请求经过哪些代码

1. 商城和后台分别从浏览器本地存储读取 `mall_token` 和 `admin_token`。开发时 Vite 把 `/api`、`/seed`、`/uploads` 代理到后端。
2. `AuthInterceptor` 根据 `@RequireLogin`、`@RequireAdmin` 校验 JWT 和角色。认证通过后把 `LoginUser` 放入当前线程，请求完成时清除。路由守卫负责登录跳转，资源归属由服务层校验。
3. [后端源码](../../mall-api/src/main/java/com/mall/api/)中，`controller` 接收请求，`dto` 描述入参，`service` 编排业务和事务，`mapper` 通过 MyBatis-Plus 访问 MySQL。`entity` 映射数据库，`vo` 组织返回字段。
4. `mall-common` 提供 `R`、`PageResult`、`BizException` 和订单状态枚举。`GlobalExceptionHandler` 负责异常响应，客户端按[接口约定](../api/conventions.md)处理。

## 数据存放位置

| 数据 | 写入与读取方式 |
| --- | --- |
| 账号、地址、购物车、订单与支付流水 | 持久化在 MySQL。`CartService` 和 `OrderService` 都使用 `CartItemMapper`，清空 Redis 不会清空购物车 |
| 商品详情 | `ProductService` 优先读取 `product:detail:{id}`，未命中时查询上架商品并缓存 30 分钟。Redis 读写异常时可继续从数据库获取详情 |
| 图片 | 种子图由 `/seed/` 提供。后台上传文件保存到 `mall.upload.dir`，默认相对后端进程工作目录的 `./uploads`，由 `/uploads/` 提供访问 |

详情缓存可能短暂落后于数据库。订单创建直接读取商品表并校验库存，具体见[订单事务](orders.md)。

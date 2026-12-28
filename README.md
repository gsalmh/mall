# MALL 自营商城 MVP

Java Spring Boot 3 + Vue 3 的单商家电商系统，覆盖「浏览商品 → 加购物车 → 下单 → 模拟支付 → 查看订单 → 后台管理」完整闭环。

## 技术栈

| 层级 | 选型 |
|---|---|
| 后端 | Spring Boot 3.5.16、JDK 21（release=21，本机 JDK 25 可直接运行）、MyBatis-Plus 3.5.19 |
| 数据库 / 缓存 | MySQL 8.0（3307）、Redis 7（6379） |
| 鉴权 / 文档 | JWT（jjwt 0.12.7）+ BCrypt、Knife4j 5.0.0（OpenAPI 3） |
| 前台 mall-web | Vue 3 + TypeScript + Vite 5 + Pinia + Vue Router + Element Plus + Axios（5173） |
| 后台 mall-admin | Vue 3 + TypeScript + Vite 5 + Element Plus + Axios（5174） |

## 目录结构

```
mall/
├── pom.xml                 # 父 POM（modules: mall-common, mall-api）
├── mall-common/            # 统一返回体 R、分页 PageResult、BizException、OrderStatus
├── mall-api/               # 后端主服务
│   └── src/main/resources/
│       ├── application.yml
│       ├── db/schema.sql   # 建表（幂等）
│       ├── db/data.sql     # 种子数据（管理员/测试用户、分类、10 个商品）
│       └── static/seed/    # 商品占位图
├── mall-web/               # 商城前台
├── mall-admin/             # 管理后台
├── scripts/
│   ├── dev-mysql.sh        # 启动 3307 独立 MySQL 实例
│   └── smoke-test.sh       # 端到端冒烟测试（curl）
├── docker-compose.yml      # MySQL 8 + Redis 7（备用）
└── docs/实施计划.md
```

## 环境准备

1. **MySQL（3307 独立实例，root 空密码）**

   ```bash
   ./scripts/dev-mysql.sh
   ```

   > 本机 MySQL 8.0.30 在 APFS 上初始化后立即启动会报 `Can't create UNDO tablespace innodb_undo_001`，
   > 脚本已自动在初始化后删除 `undo_00*` 文件让 mysqld 启动时重建，无需手动处理。
   > 也可用 `docker compose up -d` 启动 MySQL(3307) + Redis(6379)。

2. **Redis**：本机 6379（`brew services start redis` 或 docker）。

3. **Node**：使用 nvm v22（`/Users/gaosai01/.nvm/versions/node/v22.22.0/bin`）。本机 homebrew node 因缺少
   `libsimdjson.29.dylib` 无法启动，请把 nvm node 放到 PATH 前面：

   ```bash
   export PATH="/Users/gaosai01/.nvm/versions/node/v22.22.0/bin:$PATH"
   ```

## 启动

### 后端（8080）

```bash
mvn -DskipTests install
mvn -pl mall-api spring-boot:run
```

- 启动时自动执行 `schema.sql` + `data.sql`（幂等）
- 接口文档：http://localhost:8080/doc.html （Knife4j） / http://localhost:8080/swagger-ui.html

### 商城前台（5173）

```bash
cd mall-web && npm install && npm run dev
```

访问 http://localhost:5173 （`/api`、`/uploads`、`/seed` 已代理到 8080）

### 管理后台（5174）

```bash
cd mall-admin && npm install && npm run dev
```

访问 http://localhost:5174

## 默认账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 管理员 | admin | 123456 |
| 普通用户 | user1 | 123456 |

## 接口清单

### 前台 `/api`

| 模块 | 接口 |
|---|---|
| 认证 | `POST /api/auth/register`、`POST /api/auth/login`、`GET /api/auth/me` |
| 分类 | `GET /api/categories` |
| 商品 | `GET /api/products?categoryId=&keyword=&sort=&page=&size=`、`GET /api/products/{id}`、`GET /api/products/hot` |
| 购物车 | `GET /api/cart`、`POST /api/cart`、`PUT /api/cart/{id}`、`DELETE /api/cart/{id}`、`PUT /api/cart/check-all` |
| 地址 | `GET/POST/PUT/DELETE /api/addresses` |
| 订单 | `POST /api/orders`、`GET /api/orders?status=&page=`、`GET /api/orders/{orderNo}`、`POST /api/orders/{orderNo}/pay`、`POST /api/orders/{orderNo}/cancel`、`POST /api/orders/{orderNo}/confirm` |
| 支付 | `POST /api/payments/{orderNo}/mock-success`（幂等） |

登录后接口需请求头 `Authorization: Bearer <token>`。

### 后台 `/api/admin`（需 ADMIN 角色）

| 模块 | 接口 |
|---|---|
| 仪表盘 | `GET /api/admin/dashboard` |
| 分类 | `GET/POST /api/admin/categories`、`PUT/DELETE /api/admin/categories/{id}` |
| 商品 | `GET/POST /api/admin/products`、`PUT/DELETE /api/admin/products/{id}`、`PUT /api/admin/products/{id}/status` |
| 订单 | `GET /api/admin/orders`、`GET /api/admin/orders/{orderNo}`、`POST /api/admin/orders/{orderNo}/ship` |
| 用户 | `GET /api/admin/users`、`PUT /api/admin/users/{id}/status` |
| 上传 | `POST /api/admin/files/upload`（≤5MB，jpg/jpeg/png/gif/webp/svg，返回 `/uploads/...`） |

## 关键设计

- **统一响应**：`R<T> { code, message, data }`；401/403 同时返回对应 HTTP 状态码，便于前端拦截跳转。
- **防超卖**：下单事务内使用原子 SQL `UPDATE product SET stock=stock-?, sales=sales+? WHERE id=? AND status=1 AND stock>=?`，影响行数为 0 抛 409 并回滚。`product.version` 乐观锁用于后台编辑。
- **订单状态机**：`PENDING_PAY → PAID → SHIPPED → COMPLETED`，`PENDING_PAY → CANCELLED`；非法流转返回 409。
- **超时关闭**：`@Scheduled` 每 5 分钟扫描超过 30 分钟的 `PENDING_PAY` 订单自动取消并回滚库存；支付接口也会校验超时。
- **商品缓存**：详情 Cache-Aside（Redis `product:detail:{id}`，TTL 30min），后台写操作后失效；Redis 异常自动降级直连 DB。
- **金额**：统一 `BigDecimal` / `DECIMAL(10,2)`。

## 测试

```bash
# 后端单测（JWT、鉴权拦截器、下单库存扣减/不足回滚、订单状态流转）
mvn test

# 端到端冒烟（需后端已启动）：注册→加购→地址→下单→支付→发货→收货，
# 以及取消回滚库存、超时自动取消、10 并发抢 3 库存防超卖、401/403 权限校验
./scripts/smoke-test.sh

# 前端构建
cd mall-web && npm run build
cd mall-admin && npm run build
```

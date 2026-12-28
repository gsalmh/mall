# Agents — mall（自营电商 MVP）

> 单商户电商平台，覆盖"浏览商品 → 加入购物车 → 下单 → 模拟支付 → 查看订单 → 后台管理"完整购物链路。

## 技术栈

| 层级 | 选型 |
|---|---|
| **构建工具** | Maven 多模块 |
| **后端框架** | Spring Boot 3.5.16 (JDK 21) |
| **ORM** | MyBatis-Plus 3.5.19 |
| **数据库** | MySQL 8.0（Docker + 本地脚本双模式） |
| **缓存** | Redis 7（商品详情缓存、购物车） |
| **鉴权** | JWT (jjwt 0.12.7) + BCryptPasswordEncoder |
| **API 文档** | Knife4j 4.5.0 (OpenAPI 3 + Swagger UI) |
| **前端** | Vue 3 + TypeScript + Vite 5 + Pinia + Element Plus + Axios（计划中） |
| **基础设施** | Docker Compose（MySQL :3307 + Redis :6379） |

## 模块结构

```
mall/
├── mall-common/          # 共享库：统一响应、业务异常、枚举
├── mall-api/             # 后端 API 服务（Spring Boot 入口）
│   └── src/main/resources/
│       ├── application.yml        # 全局配置
│       └── db/
│           ├── schema.sql         # 7 张业务表
│           └── data.sql           # 种子数据
├── docs/                        # 文档目录（详见下方"文档管理"）
├── .comate/specs/mall-mvp/
│   ├── doc.md                     # MVP 详细规格
│   └── tasks.md                   # 任务清单
├── docker-compose.yml
└── scripts/dev-mysql.sh
```

## 数据库表（7 张业务表）

`user` / `category`(二级分类) / `product`(含乐观锁字段 `version`) / `cart_item`(用户-商品唯一约束) / `address` / `orders`(避 `order` 保留字) / `order_item`(下单快照) / `payment`

## 关键约定

### API 设计
- 统一响应体：`R<T> { code, message, data }`（`com.mall.common.result.R`）
- 分页响应：`PageResult<T> { list, total, page, size }`
- 管理员接口前缀 `/api/admin/**`，需 `@RequireAdmin` 注解
- 用户接口前缀 `/api/**`，需 `@RequireLogin` 注解
- 公开接口：登录、注册、商品列表/详情、分类列表

### 鉴权方式
- JWT Token 放在请求头 `Authorization: Bearer <token>`，通过拦截器解析
- `LoginUser` 持有当前请求用户信息（ThreadLocal）
- 角色分 `USER` / `ADMIN`，`user.role` 字段控制

### 库存扣减
- 使用 **乐观锁**（`product.version` 字段）：`UPDATE ... WHERE id = ? AND version = ?`
- 下单扣库存；支付失败或超时取消则归还库存

### 订单超时
- `@Scheduled` 每 5 分钟扫描 `PENDING_PAY` 状态且创建时间超过 30 分钟的订单，自动取消并归还库存

### 购物车
- 使用 Redis Hash 结构：`cart:user:{userId}`，field 为 `productId`，value 为 `{quantity, checked}`
- 选中的购物车商品生成订单后删除

### 缓存策略
- 商品详情缓存 Redis String，key `product:detail:{id}`，缓存时间 30 分钟
- 管理员操作后手动清理或等待过期

### 数据初始化
- `spring.sql.init.mode=always`，每次启动执行 `schema.sql` + `data.sql`
- `continue-on-error: false`，建表或数据错误直接启动失败

### 文件上传
- 限制 5MB，存储到本地 `./uploads/` 目录
- 通过 `/uploads/**` 静态映射访问（`WebConfig` 配置）

### 其他
- 所有价格字段统一使用 `BigDecimal`
- 日期格式 `yyyy-MM-dd HH:mm:ss`，时区 `Asia/Shanghai`
- Maven 编译 `release=21`
- 自定义异常统一由 `GlobalExceptionHandler` 处理

## 实施状态

参见 `.comate/specs/mall-mvp/tasks.md`，当前处于 Phase 0（项目骨架已搭好，具体业务代码待实现）。

## 文档管理

项目文档统一放在 `docs/` 目录，采用渐进式加载管理方式：

```
docs/
├── index.md                      # 文档索引（仅记录路径 + 摘要）
├── product/                      # 产品需求管理
│   └── 实施计划.md                # MVP 实施计划
├── architecture/                 # 技术架构
├── database/                     # 数据库设计
├── api/                          # 接口文档
├── development/                  # 开发指南
└── testing/                      # 测试文档
```

**管理规则**：

1. **入口即索引**：`docs/index.md` 只记录各子目录/文档的相对路径和摘要信息，不包含文档正文。
2. **子目录复用同一模式**：如果某个二级目录（如 `api/`）下有多个文档，同样用 `api/index.md` 做索引管理。
3. **渐进式加载**：Agent 先读取 `index.md` 了解全貌和摘要，再按需进入对应子目录加载具体文档，避免一次性加载全部文档造成上下文浪费。
4. **按职责分类**：产品需求、技术架构、数据库设计、接口文档、开发指南、测试文档各归其位，方便检索和维护。


# 自营商城 MVP 规格文档（mall-mvp）

> 来源：`docs/实施计划.md`。目标：从空仓库搭建可本地运行的单商家电商系统，跑通「浏览商品 → 加购 → 下单 → 模拟支付 → 查看订单 → 后台管理」闭环。

## 0. 环境与依赖版本决策

| 项 | 决策 |
|---|---|
| JDK | 本机 JDK 25.0.3，Maven 编译 `release=21` |
| Spring Boot | 3.5.16（支持 JDK 25） |
| MyBatis-Plus | 3.5.19（`mybatis-plus-spring-boot3-starter`） |
| JWT | jjwt 0.12.7（api/impl/jackson） |
| 接口文档 | Knife4j 4.5.0 + 显式锁定 springdoc-openapi 2.8.x（若与 Boot 3.5 冲突则降级为纯 springdoc + swagger-ui） |
| 密码加密 | Spring Security Crypto 的 `BCryptPasswordEncoder`（不引入完整 Spring Security 过滤器链） |
| MySQL | 独立开发实例：`/usr/local/mysql/bin/mysqld` 初始化 `./.mysql-data`，端口 3307，root 空密码，库 `mall`。不触碰本机已有 3306 实例 |
| Redis | 本机 6379（已运行），购物车仍落 MySQL；Redis 用于商品详情缓存（Cache-Aside，写操作失效） |
| 前端 Node | nvm v22.22.0（`/Users/gaosai01/.nvm/versions/node/v22.22.0/bin`），前端均 Vite 5 + Vue 3 + TS |
| 端口 | 后端 8080，mall-web 5173，mall-admin 5174（Vite proxy `/api` → 8080，`/uploads` → 8080） |

统一响应体 `R<T>`：`{ code: 200, message: "success", data: ... }`；业务异常抛 `BizException(code,msg)`，由 `GlobalExceptionHandler` 转为 `R`（HTTP 200，业务码区分；401 单独返回 HTTP 401 以触发前端跳登录）。

分页统一 `PageResult<T>`：`{ list, total, page, size }`。

## 1. 仓库结构与文件清单

```
mall/
├── pom.xml                         # 父 POM（packaging=pom, modules: mall-common, mall-api）
├── docker-compose.yml              # MySQL8 + Redis7（备用一键启动）
├── scripts/
│   ├── dev-mysql.sh                # 初始化并启动 3307 独立 MySQL 实例
│   └── smoke-test.sh               # curl 跑通 下单→支付→发货→收货 + 并发超卖验证
├── mall-common/src/main/java/com/mall/common/
│   ├── result/R.java               # 统一返回体
│   ├── result/PageResult.java      # 分页返回
│   ├── exception/BizException.java
│   ├── exception/ErrorCode.java
│   └── enums/OrderStatus.java      # PENDING_PAY/PAID/SHIPPED/COMPLETED/CANCELLED
├── mall-api/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/mall/api/
│       │   ├── MallApiApplication.java
│       │   ├── config/
│       │   │   ├── MybatisPlusConfig.java     # 分页插件 + 乐观锁插件
│       │   │   ├── RedisConfig.java           # StringRedisTemplate/Jackson 序列化
│       │   │   ├── WebConfig.java             # CORS、拦截器注册、/uploads 静态映射
│       │   │   ├── Knife4jConfig.java         # OpenAPI 信息 + Bearer 安全方案
│       │   │   └── PasswordConfig.java        # BCryptPasswordEncoder Bean
│       │   ├── security/
│       │   │   ├── JwtUtil.java               # 生成/解析 token（HS256, 7d）
│       │   │   ├── LoginUser.java             # ThreadLocal 当前用户(id, role)
│       │   │   ├── AuthInterceptor.java       # 解析 Bearer token，@RequireLogin/@RequireAdmin 校验
│       │   │   ├── RequireLogin.java          # 注解
│       │   │   └── RequireAdmin.java          # 注解
│       │   ├── entity/                        # User, Category, Product, CartItem, Address, Order, OrderItem, Payment
│       │   ├── mapper/                        # 对应 Mapper（ProductMapper 含扣减/回滚库存 SQL）
│       │   ├── dto/                           # 请求体
│       │   ├── vo/                            # 响应体（ProductVO, CartItemVO, OrderVO, DashboardVO ...）
│       │   ├── service/ + service/impl/
│       │   ├── controller/
│       │   │   ├── AuthController.java
│       │   │   ├── CategoryController.java
│       │   │   ├── ProductController.java
│       │   │   ├── CartController.java
│       │   │   ├── AddressController.java
│       │   │   ├── OrderController.java
│       │   │   ├── PaymentController.java
│       │   │   └── admin/ (AdminDashboardController, AdminCategoryController, AdminProductController, AdminOrderController, AdminUserController, AdminFileController)
│       │   ├── task/OrderTimeoutTask.java     # 每 5 分钟取消超时未支付订单
│       │   └── exception/GlobalExceptionHandler.java
│       └── resources/
│           ├── application.yml
│           └── db/schema.sql, db/data.sql
├── mall-web/                       # 前台 Vue3（pages: Home, ProductList, ProductDetail, Cart, Checkout, Pay, Orders, OrderDetail, Login, Register, Profile/Address）
├── mall-admin/                     # 后台 Vue3（pages: Login, Dashboard, Categories, Products, Orders, Users）
└── README.md
```

## 2. 数据模型（schema.sql）

库 `mall`，utf8mb4。表名 `orders`（避免 `order` 保留字），实体映射 `@TableName("orders")`。

```sql
user(id PK AI, username UNIQUE, password, nickname, phone, avatar, role DEFAULT 'USER', status TINYINT DEFAULT 1, create_time, update_time)
category(id PK AI, parent_id DEFAULT 0, name, icon, sort DEFAULT 0, status DEFAULT 1, create_time)
product(id PK AI, category_id, name, subtitle, main_image, images JSON/TEXT, price DECIMAL(10,2), original_price DECIMAL(10,2), stock INT, sales INT DEFAULT 0, detail TEXT, status TINYINT DEFAULT 1, version INT DEFAULT 0, create_time, update_time, KEY(category_id), KEY(status))
cart_item(id PK AI, user_id, product_id, quantity, checked TINYINT DEFAULT 1, UNIQUE KEY(user_id, product_id))
address(id PK AI, user_id, receiver_name, phone, province, city, district, detail, is_default TINYINT DEFAULT 0, create_time, update_time)
orders(id PK AI, order_no UNIQUE, user_id, total_amount, pay_amount, status VARCHAR(20), receiver_name, receiver_phone, receiver_address, pay_time, ship_time, complete_time, cancel_time, create_time, update_time, KEY(user_id), KEY(status))
order_item(id PK AI, order_id, product_id, product_name, product_image, price, quantity, subtotal)
payment(id PK AI, order_id, order_no, pay_no UNIQUE, amount, status VARCHAR(20), pay_time, create_time)
```

`data.sql` 种子：管理员 `admin/123456`（BCrypt 哈希，role=ADMIN）、测试用户 `user1/123456`（role=USER）；一级分类 4 个（手机数码、服饰鞋包、家居生活、食品生鲜）及其二级分类；10 个商品（价格/库存/主图用本地占位图或远程占位 URL 均可，优先 `/uploads/seed/*.svg` 本地静态图避免外网依赖）。

初始化策略：`spring.sql.init.mode=always` + `schema.sql` 全部 `CREATE TABLE IF NOT EXISTS`，`data.sql` 使用 `INSERT IGNORE`（幂等）。`spring.sql.init.data-locations` 配合 `continue-on-error` 风险高，改为 `data.sql` 中主键/唯一键显式固定 ID + `INSERT IGNORE`，保证重启不重复。

## 3. 认证与鉴权

- `POST /api/auth/register`：username 唯一、password ≥ 6 位，BCrypt 存储，默认 role=USER,status=1。
- `POST /api/auth/login`：校验密码与 `status==1`（封禁用户返回 403 业务码），签发 JWT（subject=userId，claims: username, role，有效期 7 天）。返回 `{token, user:{id,username,nickname,avatar,role}}`。
- `GET /api/auth/me`：需登录，返回当前用户信息。
- 拦截器：白名单（auth/register、auth/login、GET categories、GET products/**、/uploads/**、/doc.html、/webjars/**、/v3/api-docs/**、/swagger-ui/**、/favicon.ico）；其余路径需 Bearer token → 解析后写入 `LoginUser` ThreadLocal；解析失败抛 401。标 `@RequireAdmin` 的控制器/方法校验 `role==ADMIN`，否则 403。afterCompletion 清理 ThreadLocal。
- 前端 Axios 拦截器：注入 `Authorization`；响应 code=401 或 HTTP 401 清 token 跳 `/login`。

## 4. 接口明细

### 4.1 认证 `/api/auth`
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /register | body: username,password,nickname,phone |
| POST | /login | body: username,password |
| GET | /me | 当前用户 |

### 4.2 分类/商品（公开）
- `GET /api/categories`：返回启用的一级分类，children 为启用的二级分类。
- `GET /api/products?categoryId=&keyword=&sort=&page=1&size=12`：仅 status=1；categoryId 命中一级分类时包含其所有子分类；keyword 模糊匹配 name/subtitle；sort 支持 `default|sales_desc|price_asc|price_desc|newest`。
- `GET /api/products/{id}`：详情（先读 Redis 缓存 `product:detail:{id}`，TTL 30min；不存在则查库并回填；下架商品对前台返回 404 业务码）。
- `GET /api/products/hot`：status=1 按 sales desc 取 8 个。

### 4.3 购物车（需登录）
- `GET /api/cart`：返回 `{items:[{id,productId,name,image,price,stock,status,quantity,checked,subtotal}], totalQuantity, checkedAmount}`；商品已下架/删除的项标记 status=0 不可勾选。
- `POST /api/cart` body `{productId, quantity}`：校验商品上架与库存，已存在则累加（不得超过库存）。
- `PUT /api/cart/{id}` body `{quantity, checked?}`：归属校验；quantity≥1 且 ≤ stock。
- `DELETE /api/cart/{id}`：归属校验。
- `PUT /api/cart/check-all` body `{checked}`：批量勾选/取消。

### 4.4 地址（需登录）
- `GET /api/addresses`；`POST /api/addresses`（isDefault=1 时清空其他默认）；`PUT /api/addresses/{id}`；`DELETE /api/addresses/{id}`。均校验归属。

### 4.5 订单（需登录）
- `POST /api/orders` body `{addressId, cartItemIds?: number[], productId?, quantity?}`：
  - 若传 `productId+quantity`（立即购买）：直接对该商品下单，不依赖购物车；
  - 否则取 `cartItemIds`（为空则取当前用户所有 checked=1 的购物车项）；
  - 校验地址归属、商品上架、库存；事务内：逐项扣库存（`UPDATE product SET stock=stock-?,sales=sales+? WHERE id=? AND stock>=?`，影响行数=0 抛「库存不足」）→ 写 orders + order_item（快照）→ 清空对应购物车项 → 失效商品缓存；
  - 金额：`total_amount = Σ price*qty`，`pay_amount = total_amount`（MVP 无优惠）；
  - 返回 `{orderNo, payAmount}`。
- `GET /api/orders?status=&page=1&size=10`：当前用户订单，倒序，含 items。
- `GET /api/orders/{orderNo}`：归属校验。
- `POST /api/orders/{orderNo}/pay`：仅 PENDING_PAY 可支付且未超时（>30min 自动取消并报错）；事务内：更新 status=PAID、pay_time=now；插入 payment（pay_no=PAY+时间戳+随机，status=SUCCESS）。返回支付结果。
- `POST /api/orders/{orderNo}/cancel`：仅 PENDING_PAY 可取消；事务内：状态→CANCELLED、回滚库存与销量（`stock=stock+qty, sales=GREATEST(sales-qty,0)`）。
- `POST /api/orders/{orderNo}/confirm`：仅 SHIPPED → COMPLETED、complete_time=now。
- 状态流转：PENDING_PAY → PAID → SHIPPED → COMPLETED；PENDING_PAY → CANCELLED。非法流转抛业务异常（409 码）。
- `POST /api/payments/{orderNo}/mock-success`：等价于 pay（幂等：已 PAID 直接返回成功，不重复写流水）。

### 4.6 后台 `/api/admin`（类级 `@RequireAdmin`）
- `GET /api/admin/dashboard`：`{productCount, orderCount, salesAmount(已支付及以后 status in PAID/SHIPPED/COMPLETED 的 pay_amount 之和), pendingShipCount(PAID), userCount}`。
- 分类：`GET /api/admin/categories`（全量树，含停用）、`POST`、`PUT /{id}`、`DELETE /{id}`（有子分类或商品引用时拒绝）。
- 商品：`GET /api/admin/products?keyword=&categoryId=&status=&page=&size=`、`POST`、`PUT /{id}`、`DELETE /{id}`、`PUT /{id}/status` body `{status}`（上下架，失效缓存）。创建/修改校验 categoryId 存在、price>0、stock≥0。
- 订单：`GET /api/admin/orders?status=&orderNo=&page=&size=`、`GET /api/admin/orders/{orderNo}`、`POST /api/admin/orders/{orderNo}/ship`（仅 PAID → SHIPPED，ship_time=now）。
- 用户：`GET /api/admin/users?keyword=&page=&size=`、`PUT /api/admin/users/{id}/status` body `{status}`（0 封禁/1 启用；不能封禁自己或 ADMIN）。
- 文件上传：`POST /api/admin/files/upload` multipart `file`；仅图片后缀（jpg/jpeg/png/gif/webp/svg），≤5MB；存 `./uploads/{yyyyMMdd}/{uuid}.{ext}`，返回 `{url:"/uploads/..."}`；WebConfig 将 `/uploads/**` 映射到 `file:./uploads/`。

## 5. 关键实现要点

### 5.1 库存扣减（防超卖）
`ProductMapper`:
```java
@Update("UPDATE product SET stock = stock - #{qty}, sales = sales + #{qty}, update_time = NOW() " +
        "WHERE id = #{id} AND status = 1 AND stock >= #{qty}")
int deductStock(@Param("id") Long id, @Param("qty") int qty);

@Update("UPDATE product SET stock = stock + #{qty}, sales = GREATEST(sales - #{qty}, 0), update_time = NOW() WHERE id = #{id}")
int restoreStock(@Param("id") Long id, @Param("qty") int qty);
```
影响行数 0 → 抛 `BizException(409,"商品库存不足或已下架")`，事务回滚。

### 5.2 订单超时关闭
`@Scheduled(fixedDelay = 300_000)` 扫描 `status='PENDING_PAY' AND create_time < NOW() - INTERVAL 30 MINUTE`，逐单调用与 cancel 相同的取消逻辑（独立事务 `@Transactional(REQUIRES_NEW)` 或逐单事务，失败不影响其他单）。启动类加 `@EnableScheduling`。

### 5.3 缓存
商品详情 Cache-Aside：读 Redis → miss 查库 → 写 Redis（JSON，TTL 30min）；商品更新/上下架/删除/扣减库存后 `delete product:detail:{id}`。Redis 不可用时降级直连 DB（try/catch 吞异常并 log.warn），避免影响主流程。

### 5.4 乐观锁
`product.version` 字段配置 `@Version` + MyBatis-Plus `OptimisticLockerInnerInterceptor`（后台编辑商品走 updateById 时生效）；扣库存走上述原子 SQL。

### 5.5 统一异常
- `BizException(code, message)` → `R(code, message)`；HTTP 状态：401/403 对应返回 HTTP 401/403，其余 HTTP 200。
- 参数校验 `MethodArgumentNotValidException` → 400。
- 未登录 → 401；无权限 → 403；未知异常 → 500 并打印堆栈。

## 6. 前端页面

### 6.1 mall-web（5173）
- 布局 `Layout.vue`：顶部导航（Logo、搜索框跳列表、分类下拉、购物车角标（Pinia cart store）、我的/登录）。
- 页面：Home（分类入口 + 热销商品）、ProductList（分类/关键词/排序/分页）、ProductDetail（轮播、价格、库存销量、数量、加购/立即购买）、Cart（勾选/改数量/删除/合计/结算）、Checkout（地址选择+新增、商品清单、提交订单）、Pay（订单号/金额，模拟支付成功/取消）、Orders（状态 Tab、取消/支付/确认收货）、OrderDetail、Login、Register、Profile（个人信息 + 地址管理 CRUD）。
- 路由守卫：meta.requiresAuth 未登录跳 /login?redirect=...；已登录访问 /login 跳首页。
- 状态：Pinia `user`（token 持久化 localStorage）、`cart`（角标数量，加购后刷新）。
- 样式：Element Plus + 自写简洁样式，不引入重型模板。

### 6.2 mall-admin（5174）
- 登录页（仅 ADMIN 可进，非 ADMIN 提示无权限并清 token）。
- 布局：左侧菜单 + 顶部栏（用户名、退出）。
- 页面：Dashboard（4 统计卡片）、Categories（树表 + 新增/编辑/删除弹窗）、Products（筛选/分页表格 + 新增编辑弹窗含图片上传、上下架开关、删除）、Orders（筛选/分页 + 详情抽屉 + 发货按钮）、Users（列表 + 封禁/启用）。

## 7. 边界条件与异常处理

- 库存为 0 的商品详情显示「已售罄」，加购/下单拒绝。
- 并发下单同一库存：原子 SQL 保证成功订单数 ≤ 库存，其余返回库存不足。
- 购物车中已下架商品：列表标记失效，结算时拒绝并提示。
- 订单归属：非本人订单访问返回 404/403（统一 404 避免探测）。
- 取消已支付订单：拒绝；确认未发货订单：拒绝；重复支付：幂等。
- 超时未支付订单在支付接口被拦截（自动取消 + 提示）。
- 封禁用户登录：拒绝；已签发 token 的用户被封禁后，`/me` 及后续请求校验用户 status（拦截器每次查缓存/DB？MVP 简化为登录时校验 + 管理端封禁后用户下次登录失败；拦截器不查库）。
- 上传非法后缀/超大文件：拒绝。
- 分页参数越界：page≥1，size 上限 100。

## 8. 验证计划

1. `scripts/dev-mysql.sh` 启动 3307 实例；`mvn -pl mall-api spring-boot:run` 启动成功，`/doc.html` 200。
2. `scripts/smoke-test.sh`：注册→登录→商品列表→加购→地址→下单→支付→后台登录→发货→确认收货；再测取消回滚库存、超时（用 SQL 改 create_time 模拟）、并发下单超卖（10 线程抢 3 库存，成功数=3）。
3. 单测（`mvn test`）：`OrderServiceTest`（下单扣减库存、库存不足回滚、状态流转非法）、`JwtUtilTest`、`AuthInterceptorTest`（无 token 401、USER 访问 admin 403）。
4. 前端 `npm run build` 均通过；浏览器流程走查（构建产物 + dev server 可启动）。
5. `README.md`：启动步骤、账号、接口说明。

## 9. 预期成果

- 后端可独立启动并通过 smoke 脚本全流程验证。
- 两个前端可 dev 启动并 build 成功，页面覆盖第四节全部功能。
- 关键单测通过。

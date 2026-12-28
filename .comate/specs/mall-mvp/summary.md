# 自营商城 MVP 实施总结（mall-mvp）

## 完成情况

按 `docs/实施计划.md` 与确认后的 `doc.md` / `tasks.md`，6 个 Task 全部完成。

| Task | 内容 | 状态 |
|---|---|---|
| 1 | 项目骨架与基础设施（父 POM、mall-common、mall-api、schema/data.sql、MySQL 脚本、配置类、JWT/鉴权、全局异常） | 完成 |
| 2 | 用户与商品模块（注册登录、分类树、商品分页/搜索/排序/详情缓存/热销、后台分类商品 CRUD、文件上传） | 完成 |
| 3 | 交易闭环（购物车、地址、下单事务+原子扣库存、模拟支付、取消/超时关闭、发货、确认收货、后台订单/仪表盘/用户管理） | 完成 |
| 4 | 商城前台 mall-web（11 个页面 + 布局 + 路由守卫 + Axios 拦截器 + Pinia） | 完成 |
| 5 | 管理后台 mall-admin（登录、仪表盘、分类/商品/订单/用户管理） | 完成 |
| 6 | 单测、smoke 测试、README、本总结 | 完成 |

## 验证结果

- 后端启动成功：`/doc.html` 200、`/v3/api-docs` 200；`schema.sql` + `data.sql` 幂等初始化（8 表、2 用户、14 分类、10 商品）。
- `mvn test`：14 个用例全部通过
  - `JwtUtilTest`（4）：签发/解析、非法/篡改 token、角色判断
  - `AuthInterceptorTest`（5）：无 token 401、非法 token 401、登录用户放行、USER 访问后台 403、ADMIN 放行
  - `OrderServiceTest`（5）：下单扣库存+清购物车、库存不足 409 且库存不变、支付→发货→收货流转与非法流转 409、取消回滚库存销量、越权访问订单 404
- `scripts/smoke-test.sh`：27 项断言全部通过，覆盖注册登录、权限校验、加购、地址、下单、支付幂等、后台发货、确认收货、取消回滚、超时自动取消、10 并发抢 3 库存成功数=3。
- `mall-web`、`mall-admin` 均 `npm run build` 通过，dev server 启动后 200 且 `/api` 代理正常。

## 过程中解决的问题

1. **MySQL 8.0.30 APFS 启动报错**：初始化后启动报 `Can't create UNDO tablespace innodb_undo_001`。解决：初始化后删除 `undo_001/undo_002` 让 mysqld 启动时重建，已固化到 `scripts/dev-mysql.sh`。
2. **Knife4j 4.5.0 与 Spring Boot 3.5 不兼容**：`/v3/api-docs` 报 `NoSuchMethodError: SpringDocConfigProperties.getGroupConfigs()`。解决：升级 Knife4j 5.0.0（配套 springdoc 2.10.2），移除 springdoc 版本覆盖。
3. **超时订单取消被事务回滚**：支付接口内先取消再抛异常，同一事务导致取消被回滚。解决：新增 `OrderTimeoutException` 并在 `pay` 上 `@Transactional(noRollbackFor = OrderTimeoutException.class)`，使取消与库存回滚提交后再返回 409。
4. **Node 环境**：homebrew node 因 `libsimdjson.29.dylib` 缺失无法运行，改用 nvm v22.22.0。
5. **与 AGENTS.md 的差异**：AGENTS.md 提到购物车用 Redis Hash、库存用乐观锁；已确认的 `docs/实施计划.md` 与 `doc.md` 明确为购物车落 MySQL `cart_item` 表、库存用原子 SQL 防超卖。按已确认规格实现，`product.version` 乐观锁保留用于后台编辑。

## 已知边界（MVP 未做）

- 购物车落 MySQL（未迁 Redis Hash）；真实支付渠道、退款售后、优惠券/秒杀、SKU 矩阵、ES 搜索、消息推送、分布式部署。
- 封禁用户时已签发 token 在过期前仍可通过拦截器（登录时校验 status）。
- 订单超时定时任务 5 分钟扫描一次，超时取消在支付接口实时兜底。

## 关键文件

- 规格：`.comate/specs/mall-mvp/doc.md`、`tasks.md`、`summary.md`
- 后端：`mall-api/src/main/java/com/mall/api/`（controller / service / mapper / entity / dto / vo / config / security / task / exception）
- 前台：`mall-web/src/`；后台：`mall-admin/src/`
- 脚本：`scripts/dev-mysql.sh`、`scripts/smoke-test.sh`；文档：`README.md`

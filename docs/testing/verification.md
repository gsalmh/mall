# 测试与联调验证

从仓库根目录执行命令。准备环境见[本地运行](../development/getting-started.md)。测试涉及真实数据库写入，请使用独立开发库。

## 后端测试

| 命令 | 主要验证内容 |
| --- | --- |
| `mvn -pl mall-api -am -Dtest=JwtUtilTest,AuthInterceptorTest -Dsurefire.failIfNoSpecifiedTests=false test` | 令牌生成解析、无效及篡改令牌、缺少登录凭据、普通用户与管理员权限 |
| `mvn test` | 上述测试及 `OrderServiceTest` 的创建订单、库存不足、支付发货收货、取消和订单归属 |

`OrderServiceTest` 使用 `@SpringBootTest` 和 `@Transactional`，需要可用的数据库与种子数据。测试事务默认回滚，启动阶段的 SQL 初始化及 Redis 操作不随测试事务回滚。失败详情见 `mall-api/target/surefire-reports/`。

## HTTP 冒烟

先启动后端，准备 Bash、curl、Python 3 和 MySQL 客户端。[冒烟脚本](../../scripts/smoke-test.sh)会创建用户、地址、订单和并发测试商品，修改库存和订单时间，执行后保留业务数据。

```bash
BASE=http://localhost:8080 \
MYSQL="$(command -v mysql)" \
MYSQL_ARGS="-uroot -h127.0.0.1 -P3307 mall" \
bash scripts/smoke-test.sh
```

`BASE` 不包含 `/api`。`MYSQL_ARGS` 指向后端使用的同一个库，否则无法模拟超时。脚本依赖初始商品数据，尤其是商品 1 两件合计 7998 元。检查最终 `FAIL=0`，如失败先定位第一条失败断言。

- 正常链路覆盖注册、加购、下单、支付、重复支付、后台发货和确认收货。
- 取消场景检查库存恢复。超时场景把创建时间调早 40 分钟后尝试支付，验证支付入口拒绝并关闭订单。
- 并发场景向库存为 3 的商品发起 10 次购买，预期成功 3 次，最终库存为 0。
- 单独验证定时任务时，保留一笔超时待支付订单，不触发支付，等待下一轮扫描后核对状态和库存。

## 前端与人工验收

```bash
npm --prefix mall-web run build
npm --prefix mall-admin run build
```

构建通过后，在商城和后台分别登录。按[产品验收场景](../product/acceptance.md)走查，记录订单号、操作前后库存和待发货数。特别检查支付页「取消支付」返回列表后仍可支付，订单页「取消订单」才会释放库存。需要核对流水时使用[订单查询 SQL](../database/schema.md)。

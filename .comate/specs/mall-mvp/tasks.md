# 自营商城 MVP 实施任务计划

- [x] Task 1: 搭建项目骨架与基础设施
    - 1.1: 创建父 pom.xml（modules: mall-common, mall-api，Spring Boot 3.5.16 / MyBatis-Plus 3.5.19 / jjwt 0.12.7 / Knife4j）
    - 1.2: 创建 mall-common 模块：R、PageResult、BizException、ErrorCode、OrderStatus
    - 1.3: 创建 mall-api 骨架：启动类、application.yml、pom.xml
    - 1.4: 编写 db/schema.sql 与 db/data.sql（管理员/测试用户、分类、10 个商品，幂等）
    - 1.5: 编写 scripts/dev-mysql.sh（3307 独立实例）与 docker-compose.yml
    - 1.6: 配置 MyBatis-Plus、Redis、CORS/静态映射、Knife4j、密码加密 Bean
    - 1.7: 实现 JWT、AuthInterceptor、@RequireLogin/@RequireAdmin、GlobalExceptionHandler
    - 1.8: 启动验证：/doc.html 可访问，建表与种子数据成功

- [x] Task 2: 用户与商品模块
    - 2.1: 实体与 Mapper：User、Category、Product
    - 2.2: 认证接口：register/login/me（BCrypt、封禁校验、JWT）
    - 2.3: 前台分类/商品接口：categories 树、商品分页搜索排序、详情（Redis 缓存）、热销
    - 2.4: 后台分类 CRUD 与商品 CRUD/上下架（乐观锁、缓存失效）
    - 2.5: 后台文件上传与 /uploads 静态映射
    - 2.6: curl 验证认证、商品、后台管理接口

- [x] Task 3: 交易闭环
    - 3.1: 购物车接口（列表/加购/改量/删除/全选）
    - 3.2: 地址接口 CRUD 与默认地址处理
    - 3.3: 下单事务：校验、原子扣库存、订单+订单项快照、清购物车、缓存失效
    - 3.4: 模拟支付、取消（回滚库存）、确认收货、mock-success 幂等、订单查询
    - 3.5: 后台订单查询/详情/发货、仪表盘统计、用户列表/封禁
    - 3.6: 订单超时 30 分钟定时取消任务
    - 3.7: scripts/smoke-test.sh 跑通全流程 + 取消回滚 + 并发超卖验证

- [x] Task 4: 商城前台 mall-web
    - 4.1: 初始化 Vite + Vue3 + TS + Pinia + Router + Element Plus + Axios（代理、拦截器、路由守卫）
    - 4.2: 公共布局（导航、搜索、分类、购物车角标）与首页
    - 4.3: 商品列表页与详情页
    - 4.4: 购物车页与确认订单页
    - 4.5: 支付页、我的订单、订单详情
    - 4.6: 登录/注册、个人中心（地址管理）
    - 4.7: npm run build 通过

- [x] Task 5: 管理后台 mall-admin
    - 5.1: 初始化 Vite + Vue3 + TS + Element Plus + Axios（登录拦截、布局菜单）
    - 5.2: 登录页与仪表盘
    - 5.3: 分类管理、商品管理（表单 + 上传 + 上下架）
    - 5.4: 订单管理（详情 + 发货）、用户管理
    - 5.5: npm run build 通过

- [x] Task 6: 测试与收尾
    - 6.1: 单元测试：下单库存扣减/不足回滚、订单状态流转、JWT 与鉴权拦截
    - 6.2: mvn test 通过，smoke-test 复跑通过
    - 6.3: 编写根 README.md（启动步骤、账号、接口说明）
    - 6.4: 生成 summary.md

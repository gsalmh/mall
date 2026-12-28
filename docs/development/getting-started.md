# 本地运行

命令均从仓库根目录执行。准备 JDK 21、Maven、Node.js 22 和 npm。用 `mvn -v` 检查 Maven 实际使用的 JDK，用 `node -v` 确认 Node 可执行。

## 1. 启动依赖

使用 [Docker Compose](../../docker-compose.yml) 启动 MySQL 8 和 Redis 7。

```bash
docker compose up -d mysql redis
docker compose ps
docker compose logs --tail=30 mysql
```

等待 MySQL 就绪。若已安装 `/usr/local/mysql`，也可用 `bash scripts/dev-mysql.sh` 启动独立的 3307 实例，再使用本地 Redis 或 `docker compose up -d redis`。两种 MySQL 方式共用端口，选择其中一种。

默认配置见 [application.yml](../../mall-api/src/main/resources/application.yml)。开发库为 `127.0.0.1:3307/mall`，用户 `root`、空密码，Redis 为 `127.0.0.1:6379`。这些默认凭据和内置 JWT 密钥仅适合隔离的本地环境。启动会[初始化数据库](../database/schema.md)，请先核对目标库。

## 2. 启动后端

```bash
mvn -DskipTests install
mvn -pl mall-api spring-boot:run
```

第一步把共享模块安装到本地 Maven 仓库。另开终端执行 `curl -s http://localhost:8080/api/products/hot`，确认响应 `code` 为 `200`。

## 3. 启动前后台

先安装依赖，再分别在两个终端启动开发服务器。

```bash
npm --prefix mall-web ci
npm --prefix mall-admin ci
```

| 应用 | 启动命令 | 本地地址 | 种子账号 |
| --- | --- | --- | --- |
| 商城 | `npm --prefix mall-web run dev` | `http://localhost:5173` | `user1` |
| 后台 | `npm --prefix mall-admin run dev` | `http://localhost:5174` | `admin` |

两个种子账号初始密码均为 `123456`。已有库中改过的密码不会被启动脚本重置。

## 排查与停止

- 后端连接失败时，核对 3307 监听进程和数据库凭据。Compose 模式查看 `docker compose logs mysql`，脚本模式检查根目录 `.mysql.err`。
- 前端请求失败时，先直接访问后端公开接口，再核对两端 `vite.config.ts` 的代理目标。修改后端端口时需同步更新代理。
- 上传成功却无法显示时，核对 `data.url`、后端进程工作目录下的 `uploads` 和 Vite 的 `/uploads` 代理。
- 在各开发终端按 `Ctrl+C` 停止应用。使用 Compose 启动的依赖可执行 `docker compose stop` 停止并保留数据。

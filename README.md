# starlight-admin

标准 **Java 8 + Spring Boot 2.7 + MyBatis + MySQL** 服务模板，已整合：

- ✅ 统一日志（logback 按天滚动 + 错误日志单独文件 + traceId）
- ✅ FCM 推送（Topic 群发 + Multicast 批量推送）
- ✅ 阿里云 OSS 文件上传
- ✅ 统一返回 Result + 全局异常处理
- ✅ Docker 多阶段构建镜像，可直接部署到阿里云 ECS

## 技术栈

| 组件 | 版本 |
|------|------|
| JDK | 1.8 |
| Spring Boot | 2.7.18 |
| MyBatis Spring Boot Starter | 2.3.1 |
| MySQL | 8.x |
| Firebase Admin SDK | 9.2.0 |
| Aliyun OSS SDK | 3.17.4 |
| Lombok / Hutool | 工具 |

## 目录结构

```
starlight-admin/
├── pom.xml
├── Dockerfile
├── .dockerignore
├── sql/init.sql
└── src/main/
    ├── java/com/starlight/admin/
    │   ├── StarlightAdminApplication.java
    │   ├── common/                # Result / BizException / GlobalExceptionHandler
    │   │   ├── config/            # WebConfig (注册 TraceInterceptor)
    │   │   └── interceptor/       # TraceInterceptor (MDC traceId)
    │   ├── config/                # FirebaseConfig / OssConfig
    │   ├── controller/            # UserController / HealthController
    │   ├── service/ + impl/      # UserService
    │   ├── mapper/                # UserMapper
    │   ├── entity/                # User
    │   ├── dto/                   # UserCreateDTO
    │   ├── fcm/                   # FcmPushService / FcmController / DTO
    │   └── oss/                   # OssService / OssController
    └── resources/
        ├── application.yml
        ├── application-dev.yml
        ├── application-prod.yml
        ├── logback-spring.xml     # 统一日志配置
        └── mapper/UserMapper.xml
```

## 本地启动

```bash
# 1. 启动 MySQL，执行 sql/init.sql

# 2. 把 Firebase 的 serviceAccountKey.json 放到 src/main/resources/
#    （Firebase 控制台 → 项目设置 → 服务账号 → 生成新私钥）

# 3. 修改 application-dev.yml 里的数据库连接、OSS 配置

# 4. 启动
mvn spring-boot:run
```

接口前缀：`http://localhost:8080/api`

## 时间口径（重要）

本项目所有时间统一按 **UTC+0** 处理，不依赖服务器 / 容器 / JVM 默认时区：

| 场景 | 处理方式 |
|------|----------|
| JVM 默认时区 | 启动时 `TimeZone.setDefault(UTC)`，Docker 镜像同时设置 `TZ=UTC` 和 `-Duser.timezone=UTC` |
| 业务代码取当前时间 | 统一用 `com.starlight.admin.common.UtcTime#now/today`，不要用 `LocalDateTime.now()` / `LocalDate.now()` |
| 定时推送匹配时间（`push_time`） | 配置的 `HH:mm` 按 UTC 解释；例如填 `08:00` 表示 UTC 08:00 |
| 数据库连接 | JDBC 使用 `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`，`NOW()` / `CURRENT_TIMESTAMP` 均返回 UTC |
| 接口时间字段 / Jackson | `spring.jackson.time-zone: UTC`，出入参时间均为 UTC |
| 日志时间 | logback 显式指定 UTC，日志与滚动文件按 UTC 切分 |
| OSS 目录日期 | `yyyy/MM/dd` 按 UTC 日期生成 |

> 历史数据如果原来按 UTC+8 写入，需要自行做一次 `-8 小时` 的数据迁移；新逻辑只保证此后写入/查询均为 UTC。

## 接口清单

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/ping` | 健康检查 |
| GET | `/api/users` | 用户列表 |
| POST | `/api/users` | 新增用户 |
| GET | `/api/users/{id}` | 查询用户 |
| PUT | `/api/users/{id}` | 更新用户 |
| DELETE | `/api/users/{id}` | 删除用户 |
| POST | `/api/fcm/push` | FCM 推送测试 |
| POST | `/api/oss/upload` | 上传文件到 OSS |

### FCM 推送示例

```bash
# Topic 群发
curl -X POST http://localhost:8080/api/fcm/push \
  -H "Content-Type: application/json" \
  -d '{
    "type": "topic",
    "topic": "news",
    "title": "公告",
    "body": "新版本上线啦",
    "data": {"page": "home", "id": "1001"}
  }'

# Multicast 批量推送（最多 500 个 token）
curl -X POST http://localhost:8080/api/fcm/push \
  -H "Content-Type: application/json" \
  -d '{
    "type": "multicast",
    "tokens": ["token1", "token2", "token3"],
    "title": "私信",
    "body": "你有一条新消息"
  }'
```

### OSS 上传示例

```bash
curl -X POST http://localhost:8080/api/oss/upload \
  -F "file=@/path/to/test.jpg"
# 返回 {"code":200,"data":{"url":"https://xxx.oss-cn-hangzhou.aliyuncs.com/starlight/2026/10/19/xxx.jpg", ...}}
```

---

## 统一日志说明

**所有环境都同时输出到控制台和文件**，ECS 上无论用 `docker logs` 还是看挂载目录都能拿到日志。

- **格式**：`时间 级别 [线程] [traceId] Logger - 消息`
- **日志目录**：环境变量 `LOG_DIR`
  - Dockerfile 默认 `/opt/starlight/logs`
  - 直接跑 jar 且未设置时为进程工作目录下的 `./logs`
- **日志文件**：
  - `${LOG_DIR}/app.log` — 全量日志（含访问日志）
  - `${LOG_DIR}/error.log` — 仅 ERROR 级别（方便告警采集）
  - `${LOG_DIR}/access.log` — 每个 HTTP 请求一行（方法 / URI / 状态码 / 耗时 / 客户端 IP）
- **滚动策略**：按天 + 单文件 100MB，保留 15 天；历史日志自动 gzip 为 `app-2026-10-19.0.log.gz`
- **traceId**：每个请求自动生成（也支持上游通过 `traceId` / `X-Request-Id` 请求头传入），可通过响应头 `traceId` 拿到
- **启动自检**：启动完成时会打印 `logDir=... writable=...`；如果目录不可写会打 WARN，此时控制台日志仍然正常
- **健康检查降噪**：`/ping` 和 `/actuator/**` 的访问日志为 DEBUG 级别，不会刷屏

业务代码打印日志示例：
```java
private static final Logger log = LoggerFactory.getLogger(XxxService.class);
log.info("开始推送 topic={}", topic);
log.error("FCM 推送失败, token={}", token, e);
```

---

## 打 Docker 镜像

```bash
# 构建
docker build -t starlight-admin:1.0.0 .

# 打标签并推送到阿里云 ACR
docker tag starlight-admin:1.0.0 registry.cn-hangzhou.aliyuncs.com/<命名空间>/starlight-admin:1.0.0
docker push registry.cn-hangzhou.aliyuncs.com/<命名空间>/starlight-admin:1.0.0
```

## 阿里云 ECS 部署

### 1. ECS 上拉取镜像并运行

```bash
docker run -d \
  --name starlight-admin \
  -p 8080:8080 \
  --restart=always \
  -e SPRING_PROFILES_ACTIVE=prod \
  \
  # 数据库（用 RDS 内网地址）
  -e DB_HOST=rm-xxx.mysql.rds.aliyuncs.com \
  -e DB_PORT=3306 \
  -e DB_NAME=starlight_admin \
  -e DB_USER=xxx \
  -e DB_PASS=xxx \
  \
  # Firebase serviceAccountKey.json 挂载到容器 /app/config/
  -v /data/starlight/config/serviceAccountKey.json:/app/config/serviceAccountKey.json \
  -e FIREBASE_SERVICE_ACCOUNT_PATH=/app/config/serviceAccountKey.json \
  \
  # OSS
  -e OSS_ENDPOINT=https://oss-cn-hangzhou.aliyuncs.com \
  -e OSS_ACCESS_KEY_ID=xxx \
  -e OSS_ACCESS_KEY_SECRET=xxx \
  -e OSS_BUCKET_NAME=xxx \
  -e OSS_PUBLIC_DOMAIN=https://xxx.oss-cn-hangzhou.aliyuncs.com \
  \
  # 日志挂载到宿主机
  -v /data/starlight/logs:/opt/starlight/logs \
  \
  -e TZ=UTC \
  -e JAVA_OPTS="-Xms512m -Xmx1024m -Duser.timezone=UTC" \
  registry.cn-hangzhou.aliyuncs.com/<命名空间>/starlight-admin:1.0.0
```

### 2. 验证

```bash
curl http://localhost:8080/api/ping
# {"code":200,"message":"success","data":{"status":"UP","app":"starlight-admin"}}

# 看日志（宿主机）
tail -f /data/starlight/logs/app.log
tail -f /data/starlight/logs/error.log
tail -f /data/starlight/logs/access.log

# 看容器标准输出（不挂载也能看到，推荐配合 SLS / docker logs 采集）
docker logs -f starlight-admin
```

> **日志目录确认**：启动日志里会打印 `logDir=... writable=...`，
> 如果 `writable=false`，请检查 `-v /data/starlight/logs:/opt/starlight/logs` 是否挂载、宿主机目录权限是否正确。
> 未挂载时日志只存在于容器内 `/opt/starlight/logs`，容器重建即丢失（但 `docker logs` 仍可回看）。

### 3. 安全组

阿里云 ECS 控制台 → 安全组 → 入方向，按需放行 8080（或前面挂 Nginx 只放 80/443）。

---

### 4. 日志排查

```bash
# 1) 容器是否在运行、有没有启动日志
docker ps -a | grep starlight-admin
docker logs --tail 200 starlight-admin

# 2) 容器内日志目录是否有文件
docker exec starlight-admin ls -lh /opt/starlight/logs

# 3) 确认生效的 profile 和日志目录
docker logs starlight-admin | grep -E "profiles=|logDir=" | tail
```

常见原因：

| 现象 | 原因 | 处理 |
|------|------|------|
| `docker logs` 完全为空 | 旧版生产配置只写文件、不输出控制台 | 升级到当前版本（控制台 + 文件双输出） |
| 容器内 `/opt/starlight/logs` 为空 | `LOG_DIR` 被覆盖成不可写路径，或启动就失败 | 看 `logback` 打出的 stderr / 启动自检 WARN |
| 宿主机挂载目录为空 | 没有挂载 `/opt/starlight/logs`，或挂载路径写错 | 用 `-v /data/starlight/logs:/opt/starlight/logs` 重新创建容器 |
| 只有启动日志没有业务日志 | 请求未打到该实例 / Nginx 转发路径不对 | 看 `access.log` 是否有请求行 |

### 5. 不走 Docker、直接用 jar 部署

```bash
mkdir -p /data/starlight/logs

export SPRING_PROFILES_ACTIVE=prod
export LOG_DIR=/data/starlight/logs

nohup java -Xms512m -Xmx1024m -Dfile.encoding=UTF-8 -Duser.timezone=UTC \
  -jar starlight-admin.jar \
  > /data/starlight/logs/stdout.log 2>&1 &
```

- 未设置 `LOG_DIR` 时，文件日志写到启动目录下的 `./logs`
- **时区**：直接用 jar 部署时务必带上 `-Duser.timezone=UTC`（代码启动时也会兜底设置 UTC）
- 控制台输出重定向到 `stdout.log`，与 `app.log` 内容基本一致
- 用 systemd 托管时，也可通过 `journalctl -u starlight-admin -f` 看控制台日志

## 更新版本

```bash
docker pull registry.cn-hangzhou.aliyuncs.com/<命名空间>/starlight-admin:新版本
docker rm -f starlight-admin
# 重新 docker run（同上）
```

## 生产建议

1. **数据库**：用阿里云 RDS，不要跑在业务 ECS
2. **OSS**：建议绑 CDN 域名，`OSS_PUBLIC_DOMAIN` 填 CDN 加速域名
3. **密钥**：`serviceAccountKey.json`、OSS AccessKey 不要打进镜像，全部通过 `-v` 挂载或环境变量注入
4. **HTTPS**：前面挂 Nginx + SSL 证书
5. **日志告警**：阿里云 SLS 采集宿主机 `/data/starlight/logs/error.log`，ERROR 突增告警到钉钉
6. **大批量 FCM 推送**：放到 MQ 异步队列，multicast 分批（每批 500）发送，做限流和重试

# yuemanmew-server

阶段 0 后端工程基线：Java 21 / Spring Boot 3.3.13 / MyBatis-Plus 3.5.7 / Flyway 10.22.0。
只提供工程骨架、统一契约与数据库基础，不含任何业务接口。

## 前置条件

- JDK 21、Maven 3.8.8+
- Docker Compose（MySQL 8 / Redis 7 / RabbitMQ 3.12）

## 启动依赖

在仓库根目录执行：

```bash
cp .env.example .env   # 仅在需要覆盖本地默认值时执行，真实密钥只能来自环境变量
docker compose up -d
docker compose ps      # 三个服务均应 healthy
```

MySQL 容器初始化时会创建 `yuemanmew_dev` 与 `yuemanmew_test` 两个库。

## 构建与测试

```bash
cd yuemanmew-server
mvn clean package -DskipTests      # 产物 target/yuemanmew-0.1.0.jar
mvn test                           # 单元测试 + JaCoCo 报告 target/site/jacoco/index.html
mvn verify                         # 含 Checkstyle 与 common 包 60% 行覆盖门禁
mvn flyway:migrate                 # 迁移脚本（需要 DB_PASSWORD 环境变量，dev 库可留空）
```

## 运行与验证

```bash
java -jar target/yuemanmew-0.1.0.jar --spring.profiles.active=dev
curl -i http://localhost:8080/api/v1/actuator/health
curl -i http://localhost:8080/api/v1/debug/biz-error       # code=1002
curl -i http://localhost:8080/api/v1/debug/unknown-error   # code=9001
```

阶段 0 所有响应 HTTP 状态恒为 200，业务成败以 `body.code` 判断，响应头 `X-Trace-Id` 贯穿全链路。
`DebugController` 仅在 `dev` / `test` profile 注册，`prod` 不可访问。

## Profile 与配置

| Profile | 数据库 | 密钥来源 |
| --- | --- | --- |
| dev | `yuemanmew_dev` | `${DB_PASSWORD:}` 等环境变量占位 |
| test | `yuemanmew_test` | 同 dev，连接串不同 |
| prod | `${DB_URL}` | 无默认值，必须注入环境变量 |

`application.yml` 中的 `FLYWAY_ENABLED=false` 可在无数据库时临时关闭迁移以便验证 HTTP 契约；
正常开发请保持默认 `true`。

## 数据库与 ORM约定

- 所有 Schema 变更走 `src/main/resources/db/migration/` 下的 Flyway 版本脚本。
- `t_book` 主键 `BIGINT UNSIGNED`，`uuid` 唯一索引 `uk_book_uuid`，时间字段 `DATETIME(6)` UTC，逻辑删除 `deleted`。
- 枚举用 `TINYINT` + `@EnumValue` 映射；Java 侧统一 `LocalDateTime.now(ZoneOffset.UTC)`。
- `Book.id` 使用字段级 `ToStringSerializer`，避免前端 Long 精度丢失；`PageResult.total` 仍为数字。

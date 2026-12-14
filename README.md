# YueManMew（阅漫喵）

把 Flutter/Dart 阅读器 Cmbok 二次开发为 Web 版。一期目标：**游客上传本地书 → 在线阅读**，全程无登录、无账号体系。

当前状态：**阶段 0 工程基线已交付**（可构建、可测试、契约统一、中间件可编排）；任何上传、书架、阅读器、账号、管理端业务功能均**尚未实现**。

## 技术栈

| 端 | 选型 |
| --- | --- |
| 后端 | Java 21 / Spring Boot 3.3.13 / MyBatis-Plus 3.5.7 / Flyway 10.22 / MySQL 8 / Redis 7 / RabbitMQ 3.12 |
| 前端 | Vue 3.5 / Vite 6 / TypeScript 5 / Ant Design Vue 4 / Pinia 2 / Vue Router 4 / Vitest 2 |
| 工具链 | Maven 3.8+、pnpm 11、Checkstyle 3.3.1、ESLint 9 + Prettier 3、JaCoCo 0.8.12、husky + lint-staged、GitHub Actions |

## 目录结构

```text
.
├── yuemanmew-server/     # 后端 Spring Boot 单模块工程
├── yuemanmew-web/        # 前端 vben 兼容骨架（裁剪账号模块）
├── Docs/                 # 框架设计、阶段计划、PRD、架构分解、错误码表
├── docker-compose.yml    # MySQL 8 / Redis 7 / RabbitMQ 3.12 一键编排
├── docker/               # MySQL 初始化脚本（dev/test 两库）
├── .env.example          # 环境变量键清单，禁止写真实密钥
├── CONTRIBUTING.md       # 分支/提交/接口/分层/裁剪约定
└── .github/workflows/    # CI：backend + frontend + ci-ok 门禁
```

## 快速启动

前置条件：JDK 21、Maven 3.8+、Node 22 + pnpm 11、Docker Compose（若守护进程不可用，后端可用已安装的本地 MySQL 替代）。

```bash
# 1) 依赖服务（可选，需 Docker daemon）
cp .env.example .env        # 本地默认值可留空；真实密钥只能来自环境变量
docker compose up -d
docker compose ps           # mysql/redis/rabbitmq 均 healthy

# 2) 后端
cd yuemanmew-server
mvn -B clean verify                     # Checkstyle + 单测 + JaCoCo
java -jar target/yuemanmew-0.1.0.jar --spring.profiles.active=dev
curl -i http://localhost:8080/api/v1/actuator/health

# 3) 前端（另开终端）
cd yuemanmew-web
pnpm install
pnpm dev
pnpm exec eslint . && pnpm exec prettier --check . && pnpm test:run && pnpm build
```

健康检查返回统一 `Result`：`{"code":0,"message":"成功","data":{...},"traceId":"..."}`；开发profile 另提供 `/api/v1/debug/biz-error`、`/api/v1/debug/unknown-error` 用于验证异常契约。阶段 0 的 HTTP 状态恒为 200，业务成败看 `body.code`。

## 文档索引

| 编号 | 文档 | 用途 |
| --- | --- | --- |
| 01 | [`Docs/01-整体基础框架设计.md`](Docs/01-整体基础框架设计.md) | 模块边界、目录、公共能力、扩展点、规约 |
| 02 | [`Docs/02-开发阶段计划.md`](Docs/02-开发阶段计划.md) | 阶段 0~5 任务与验收标准 |
| 03 | [`Docs/03-阶段0实施PRD.md`](Docs/03-阶段0实施PRD.md) | 阶段 0 范围、四项已确认决策、23 条验收 |
| 04 | [`Docs/04-阶段0架构与任务分解.md`](Docs/04-阶段0架构与任务分解.md) | 系统设计 + 文件清单 + U01~U05 任务分解 |
| 05 | [`Docs/05-错误码表.md`](Docs/05-错误码表.md) | 10 个错误码的中文文案、HTTP 语义与三处同步约定 |

## 分支与协作

`main`（可发布）/ `develop`（集成）/ `master`（历史保留）；功能分支从 `develop` 切出。提交采用 Conventional Commits，CI 全绿 + 至少 1 人评审方可合并。详细操作见 [`CONTRIBUTING.md`](CONTRIBUTING.md)。

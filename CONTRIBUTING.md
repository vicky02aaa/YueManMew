# YueManMew 协作约定

本文是新成员的上手操作手册。所有约定在阶段 0 基线中固化，提交前请逐条自查。

## 1. 分支策略

- `main`：可发布分支，只接受来自 `develop` 的合并；CI 必须全绿。
- `develop`：集成分支，日常合并目标；当前阶段 0 工程基线已建立。
- `master`：历史遗留分支，保留但不再作为集成入口；删除与否由 team-lead 决定。
- 功能开发从 `develop` 切出：`feature/<短描述>`（如 `feature/t1-1-upload-guard`）；修复用 `fix/<短描述>`； chore/docs 用 `chore/<短描述>` / `docs/<短描述>`。
- 合并请求（MR/PR）至少 1 人评审 + CI 通过；禁止直接向 `main` 提交；禁止 force push 到 `main`/`develop`。
- 完成后删除本地与远端 feature 分支，保持分支列表整洁。

## 2. 提交规范（Conventional Commits）

格式：`<type>(<scope>): <中文简述>`。

| type | 用途 |
| --- | --- |
| `feat` | 新功能 |
| `fix` | 缺陷修复 |
| `docs` | 文档变更 |
| `test` | 仅测试变更 |
| `chore` | 工具链/依赖/配置 |
| `refactor` | 不改变行为的代码重构 |

scope 示例：`server`、`web`、`ci`、`docs`。示例：`feat(server): 游客上传接口与魔数校验`、`fix(web): 修复书架分页缓存`。
正文说明动机与影响，破坏性变更在 footer 写 `BREAKING CHANGE: ...`。阶段 0 的基线提交为 `feat(phase0): 后端工程基线与统一契约(T0.1-T0.3)`。

## 3. 接口版本策略

- 所有业务接口以 `/api/v1` 前缀发布；版本体现在 URL，不通过 Header 或参数切换。
- 兼容变更（新增可选字段/新增接口）直接在 v1 内迭代；破坏性变更先新增 `/api/v2`，v1 至少保留一个发布周期后再下线。
- 阶段 0 统一响应体固定为 `{code, message, data, traceId}`；**HTTP 状态恒 200**，业务成败看 `body.code`。
- 错误码三处同步：`ResultCode.java`、`Docs/05-错误码表.md`、`yuemanmew-web/src/api/errorCode.ts`。任何新增码必须同步三处，并补相应单测。
- 所有请求/响应中的时间使用 UTC；Java 侧 `LocalDateTime.now(ZoneOffset.UTC)` / `Instant`，数据库 `DATETIME(6)`，前端按 UTC 解析后本地展示。
- 分页统一返回 `PageResult{list,total,pageNum,pageSize}`，`total` 必须是数字；后端 `Book.id` 用字段级 `ToStringSerializer`，禁止全局 Long→String。

## 4. DTO / VO / Entity 分层

| 层 | 命名 | 允许位置 | 约束 |
| --- | --- | --- | --- |
| Entity | `XxxEntity` / `Book` | `module/<module>/entity` | 仅持久化，禁止直接作为 HTTP 响应；`storagePath`、`traceId` 等内部字段不得外泄 |
| DTO | `XxxDTO` / `XxxQuery` | `module/<module>/dto` | 入参载体，必须带 Jakarta Validation 注解，Controller 层用 `@Valid` |
| VO | `XxxVO` | `module/<module>/vo` | 出参载体，由 MapStruct 从 Entity 转换；不含内部字段 |
| Mapper | `XxxMapper` | `module/<module>/mapper` | 继承 MyBatis-Plus `BaseMapper`，复杂查询写同目录 XML |

调用方向固定为 `Controller → Service → Mapper → Entity`；跨模块只暴露 Service 接口与 VO，禁止跨模块注入 Mapper。阶段 1 的扩展点位置：`components/readers/{types.ts,registry.ts}`、`auth/AuthProvider`、文件存储 `FileStorage`；阶段 0 不注册运行时实现。

## 5. 前端 vben 裁剪清单

采用 vben **v5.7.0 兼容骨架**方案（对齐目录与版本基线，不引入全量 vben 运行时）：

- 不引入 `@vben/access`、登录页、权限指令、多标签 store、`VITE_ENABLE_ACCESS` 类账号开关。
- 一期前端无账号概念；`/admin` 路由只预留、不注册（`VITE_ENABLE_ADMIN=false`）。
- 依赖锁定 Vue 3.5 / Vite 6 / Ant Design Vue 4 / Pinia 2 / Vue Router 4 / TS 5 / Less 4，不得跨主版本升级。
- 环境文件只有 `.env`、`.env.development`、`.env.production`；变量以 `VITE_` 前缀，类型声明写在 `src/env.d.ts`。

## 6. 本地检查与提交钩子

仓库根已安装 `husky@9` + `lint-staged@15` + `prettier@3`，克隆后一次 `pnpm install` 会自动执行 `prepare: husky` 并设置 `core.hooksPath=.husky`。

| 命令 | 位置 | 作用 |
| --- | --- | --- |
| `mvn -B clean verify` | `yuemanmew-server` | Checkstyle + 单测 + JaCoCo common 包行覆盖 ≥ 0.60 |
| `pnpm exec eslint .` | `yuemanmew-web` | ESLint 9 flat config，0 error |
| `pnpm exec prettier --check .` | `yuemanmew-web` | 格式门禁（根 `.prettierrc.json`） |
| `pnpm test:run` | `yuemanmew-web` | Vitest 全量单测 |
| `pnpm build` | `yuemanmew-web` | `vue-tsc --noEmit` + Vite 构建 |

`pre-commit` 对暂存文件分流检查：前端 `.ts/.js/.vue` 跑 ESLint + Prettier（输出 `文件:行号:列号`），前端 `.json/.html/.css/.less` 跑 Prettier，后端 `.java` 跑 Maven Checkstyle（输出 `文件:行号`）。任一项失败即阻断提交；修复后重新 `git add` 再提交。钩子是**检查型**，不会偷偷改写暂存内容。

CI（`.github/workflows/ci.yml`）在 push/PR 到 `main`/`develop` 时触发：`backend`（Java 21 + Maven `clean verify`）与 `frontend`（Node 22 + pnpm：type-check → lint → prettier → test → build）并行，`ci-ok` 汇总两者结果，是分支保护的唯一通过条件。无数据库环境下后端集成测试默认跳过（`-Dym.integration.enabled=true` 开启），保证 CI 稳定。

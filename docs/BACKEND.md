# 后端维护指南

本文面向需要阅读或扩展后端代码的开发者，介绍分层职责、认证上下文和几个跨模块业务流程。接口契约、数据库结构与运行配置分别见[接口文档](./API.md)、[数据库说明](./DATABASE.md)和[安装与运行](./INSTALLATION.md)。

## 技术与入口

后端位于 `learning-program-backend/`，使用 Java 21、Spring Boot、Spring Security、MyBatis-Plus、MySQL 和 Redis。应用入口是 [`LearningProgramBackendApplication`](../learning-program-backend/src/main/java/com/tick/LearningProgramBackendApplication.java)；默认端口为 `1231`，配置集中在 `src/main/resources/application.yaml`，数据库等部署参数通过环境变量注入。

## 代码分层

主代码包为 `com.tick`：

| 包 | 职责 |
| --- | --- |
| `notification` | 站内通知模块。公开入口 `api.NotificationWriter`。 |
| `identity` | 注册、登录、二次验证、资料、头像和账号管理。公开入口 `api.AccountDirectory`、`api.AccountRecipients`。 |
| `incentive` | 签到与积分总账。公开入口 `api.AccountPointsService`。 |
| `assessment` | 词库、词典、测试记录、题库和题集。公开入口 `api.QuestionSetCatalog`、`api.AssessmentQuery`、`api.QuestionValidator`。 |
| `course` | 课程、章节、学习进度、完成奖励和题集绑定。公开入口 `api.CourseCatalog`、`api.CourseProgressQuery`。 |
| `resource` | 学习资源、可见性、上传下载与访问流水。公开入口 `api.ResourceCatalog`、`api.ResourceAccessQuery`。 |
| `discussion` | 讨论区文章与评论；评论后通知文章作者。暂无对外公开接口。 |
| `group` | 小组、成员、消息与概览。任务判定和结算在 `internal.task`，公开入口 `api.GroupMembershipQuery`。 |
| `ranking` | 全站与组内排行。仅读取统计数据，组内排行先调用 `GroupMembershipQuery.isMember`。 |
| `admin` | 编排群发通知与 AI 草稿，依赖 `identity.api`、`notification.api`、`assessment.api` 和 `ai.AiClient`，不持有 Mapper。 |
| `contracts` | 跨模块事件契约，目前为 `LearningActivityRecorded`。 |
| `web` | 通用响应 `RestBean` 和全局异常处理 `ApiExceptionHandler`。 |
| `config`、`filter` | Spring、安全、Web 配置和请求过滤器。 |
| `exception` | 带有明确业务语义的异常类型。 |
| `mail`、`storage` | 邮件投递和学习资源文件存储适配。 |
| `security`、`ratelimit`、`audit`、`monitor` | 密码策略、限流、审计和性能监控等横切能力。 |
| `utils` | JWT 等通用工具。 |

已迁移模块内部统一分为 `api`（跨模块公开接口，只含小接口、ID 和不可变结果）、`web`（控制器及独立请求/响应模型）、`internal`（服务、规则与领域对象）和 `internal/persistence`（实体与 Mapper）；模块外只能引用 `api`，由 [`ModuleArchitectureTest`](../learning-program-backend/src/test/java/com/tick/ModuleArchitectureTest.java) 强制检查。已移除的顶层 `controller`、`service`、`mapper`、`entity` 包由同一测试禁止重新引入。新增接口时应沿用相邻功能的异常处理方式，并同步维护 [API 文档](./API.md)。

## 认证与统一响应

[`SecurityConfiguration`](../learning-program-backend/src/main/java/com/tick/config/SecurityConfiguration.java) 配置无状态 Spring Security：登录及两步验证路由允许匿名访问，管理员路由要求 `admin` 角色，其他路由默认需要认证；游客可读取的接口按 HTTP 方法和路径单独放行。

已携带的 JWT 由 [`JwtAuthorizeFilter`](../learning-program-backend/src/main/java/com/tick/filter/JwtAuthorizeFilter.java) 解析。有效令牌会建立 Spring Security 身份，并将账号 ID 放入 request attribute `id`，控制器通常从该属性取得当前账号。实现新接口时，不要信任客户端提交的账号 ID 来代表当前用户；应使用已验证的认证上下文。

业务异常和请求校验错误由 [`ApiExceptionHandler`](../learning-program-backend/src/main/java/com/tick/web/ApiExceptionHandler.java) 转换成统一的 `RestBean` 响应。安全过滤器产生的未认证和越权结果则由 Spring Security 配置处理。外部可见的响应格式和状态码约定以 [API 文档](./API.md) 为准。

## 小组任务完成与结算

学习记录、资源访问、测试等写入完成后，相关服务发布 `contracts.LearningActivityRecorded`；任务发布会发布 `group.internal.event.GroupTaskPublishedEvent`。[`GroupLearningActivityListener`](../learning-program-backend/src/main/java/com/tick/group/internal/event/GroupLearningActivityListener.java) 只在原业务事务提交后处理这些事件，因此失败或回滚的写入不会产生积分结算副作用，普通查询也不会触发奖励。

结算由 [`GroupTaskSettlementService`](../learning-program-backend/src/main/java/com/tick/group/internal/task/GroupTaskSettlementService.java) 在独立事务中完成。[`GroupTaskCompletionService`](../learning-program-backend/src/main/java/com/tick/group/internal/task/GroupTaskCompletionService.java) 批量加载任务项及学习流水，再按任务项类型分发到 `GroupTaskItemJudge`。绑定项的存在性与标题来自 `assessment.api.QuestionSetCatalog`、`course.api.CourseCatalog`、`resource.api.ResourceCatalog`；单词与题集测试的原始成绩通过 `assessment.api.AssessmentQuery` 批量读取，课程章节覆盖通过 `course.api.CourseProgressQuery` 读取，资源最近访问时间通过 `resource.api.ResourceAccessQuery` 读取，达标与否仍由小组判定。所有任务项完成后，结算服务先插入完成台账，再发积分和通知；台账上的唯一键是防止重复奖励的幂等保障。修改此流程时，应保留“提交后执行”和“台账写入成功后才发奖励”的顺序。

## 排行榜

[LeaderboardController](../learning-program-backend/src/main/java/com/tick/ranking/web/LeaderboardController.java) 同时处理 `/api/leaderboard`、`/api/leaderboard/metrics` 和 `/api/groups/{id}/leaderboard`。组内榜单通过 [GroupMembershipQuery](../learning-program-backend/src/main/java/com/tick/group/api/GroupMembershipQuery.java) 校验当前账号，非成员返回业务码 404。榜单 SQL 集中在 `ranking.internal.persistence.LeaderboardMapper`，跨模块只读，保留窗口函数和榜外个人排名。变更来源表时运行 `LeaderboardContractTest`。

## 站内通知

发送方通过 [NotificationWriter](../learning-program-backend/src/main/java/com/tick/notification/api/NotificationWriter.java) 的 `send` 或 `sendBatch` 传入收件人 ID 和 `NotificationMessage`。发送方决定文案、链接和类型，通知模块设置未读状态及创建时间。管理员群发的收件人筛选由 [`AdminNotificationService`](../learning-program-backend/src/main/java/com/tick/admin/internal/AdminNotificationService.java) 经 `identity.api.AccountRecipients` 完成，再调用 `NotificationWriter.sendBatch` 写入。写入失败会抛出异常，小组结算中的通知与积分、完成台账共用同一事务。完整验证步骤见[模块化方案](./MODULARIZATION.md)。

## 题库与测试

`assessment` 模块负责词库、词典、测试记录、题库与题集，HTTP 路由与原路径保持一致。其他模块只通过以下公开接口使用它：

- 课程保存与小组任务发布使用 `QuestionSetCatalog.titlesByIds` 批量查询题集 ID 和标题。课程详情使用 `findByIds` 获取包含题量的摘要。
- `AssessmentQuery`：按成员集合、词表/题集集合与时间下界批量返回单词测试或题集知识测试的原始成绩，由小组按各自任务的发布时间与及格分判定。
- `QuestionValidator`：解析题型编码并校验、规范化题目内容 JSON；管理端 AI 出题草稿复用同一套题型规则。

## 管理端 AI

[AdminAiController](../learning-program-backend/src/main/java/com/tick/admin/web/AdminAiController.java) 在 `/api/admin/ai` 下提供题目、章节摘要和通知草稿。管理员角色由 Spring Security 校验，控制器保留审计与按管理员限流。[AdminAiServiceImpl](../learning-program-backend/src/main/java/com/tick/admin/internal/AdminAiServiceImpl.java) 调用 `AiClient`，出题时复用 `assessment.api.QuestionValidator`。草稿不会自动保存或群发。

[AdminAiContractTest](../learning-program-backend/src/test/java/com/tick/admin/web/AdminAiContractTest.java) 使用真实安全链、控制器和业务服务，模拟模型与 Redis 限流器。修改接口时核对 401、403、业务码 400、429、503 和三类响应字段。

## 课程、资源与讨论

`course`、`resource`、`discussion` 三个模块已按业务迁入独立包，HTTP 路由与原路径、响应字段保持一致。跨模块只通过以下公开接口使用：

- `CourseCatalog`：按 ID 集合批量返回课程标题，供小组发布任务校验与命名。
- `CourseProgressQuery.coverage`：按成员集合与课程集合返回章节总数、已学章节数和最近学习时间；仅返回有学习进度的成员课程组合，空集合不查库。
- `ResourceCatalog`：按 ID 集合批量返回资源标题，供小组发布任务校验与命名。
- `ResourceAccessQuery.latest`：按成员集合、资源集合与可选时间下界返回每人每资源的最后访问时间；空集合不查库。

课程服务通过 `assessment.api.QuestionSetCatalog` 校验题集并展示题量与绑定顺序，通过 `incentive.api.AccountPointsService` 在首次完成课程时发奖；资源服务通过 `identity.api.AccountDirectory` 解析上传人昵称；讨论模块通过 `identity.api.AccountDirectory` 与 `notification.api.NotificationWriter` 完成作者展示和评论通知。

## 邮件与文件存储

- [`MailDispatcher`](../learning-program-backend/src/main/java/com/tick/mail/MailDispatcher.java) 根据配置尝试通过 RabbitMQ 异步投递；队列不可用或投递失败时会直接发送。邮件传输方式、验证码有效期及队列设置见 `application.yaml` 和[安装配置说明](./INSTALLATION.md)。
- [`ResourceStorageManager`](../learning-program-backend/src/main/java/com/tick/storage/ResourceStorageManager.java) 根据配置选择新文件的默认存储实现。读取和删除使用资源记录中的存储类型，因此启用对象存储后，历史本地文件仍按原位置读取。存储配置见[安装与运行](./INSTALLATION.md)。

## 测试与验证

在后端目录运行完整测试：

```powershell
.\mvnw.cmd test
```

测试位于 `src/test/java`，按功能覆盖控制器与安全、服务流程、邮件、存储、密码策略、限流和审计等模块。修改业务规则时，优先在对应功能的测试中补充成功、失败及边界场景；仅修改文档时无需运行测试。

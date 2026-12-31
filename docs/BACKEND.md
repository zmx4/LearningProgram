# 后端维护指南

本文面向需要阅读或扩展后端代码的开发者，介绍分层职责、认证上下文和几个跨模块业务流程。接口契约、数据库结构与运行配置分别见[接口文档](./API.md)、[数据库说明](./DATABASE.md)和[安装与运行](./INSTALLATION.md)。

## 技术与入口

后端位于 `learning-program-backend/`，使用 Java 21、Spring Boot、Spring Security、MyBatis-Plus、MySQL 和 Redis。应用入口是 [`LearningProgramBackendApplication`](../learning-program-backend/src/main/java/com/tick/LearningProgramBackendApplication.java)；默认端口为 `1231`，配置集中在 `src/main/resources/application.yaml`，数据库等部署参数通过环境变量注入。

## 代码分层

主代码包为 `com.tick`：

| 包 | 职责 |
| --- | --- |
| `notification` | 站内通知模块。其他业务只引用 `api`，HTTP 接口和响应在 `web`，服务和持久化在 `internal`。 |
| `controller` | REST 路由、请求/响应编排；不承载跨实体业务流程。 |
| `service`、`service.impl` | 业务接口与实现；事务边界及业务规则通常在这里。 |
| `mapper` | MyBatis-Plus 数据访问接口。 |
| `entity.dto` | 与持久化数据对应的领域/数据对象。 |
| `entity.vo.request`、`entity.vo.response` | API 请求和响应模型，避免直接暴露持久化对象。 |
| `config`、`filter` | Spring、安全、Web 配置和请求过滤器。 |
| `event` | 事务提交后的跨领域通知。 |
| `exception` | 带有明确业务语义的异常类型。 |
| `mail`、`storage` | 邮件投递和学习资源文件存储适配。 |
| `security`、`ratelimit`、`audit`、`monitor` | 密码策略、限流、审计和性能监控等横切能力。 |
| `utils` | JWT 等通用工具。 |

一般请求沿着 `controller → service → mapper` 完成。控制器通过请求/响应 VO 与客户端交互；业务校验和事务放在服务层；Mapper 负责持久化查询。新增接口时应沿用相邻功能的分层与异常处理方式，并同步维护 [API 文档](./API.md)。

## 认证与统一响应

[`SecurityConfiguration`](../learning-program-backend/src/main/java/com/tick/config/SecurityConfiguration.java) 配置无状态 Spring Security：登录及两步验证路由允许匿名访问，管理员路由要求 `admin` 角色，其他路由默认需要认证；游客可读取的接口按 HTTP 方法和路径单独放行。

已携带的 JWT 由 [`JwtAuthorizeFilter`](../learning-program-backend/src/main/java/com/tick/filter/JwtAuthorizeFilter.java) 解析。有效令牌会建立 Spring Security 身份，并将账号 ID 放入 request attribute `id`，控制器通常从该属性取得当前账号。实现新接口时，不要信任客户端提交的账号 ID 来代表当前用户；应使用已验证的认证上下文。

业务异常和请求校验错误由 [`ApiExceptionHandler`](../learning-program-backend/src/main/java/com/tick/controller/ApiExceptionHandler.java) 转换成统一的 `RestBean` 响应。安全过滤器产生的未认证和越权结果则由 Spring Security 配置处理。外部可见的响应格式和状态码约定以 [API 文档](./API.md) 为准。

## 小组任务完成与结算

学习记录、资源访问、测试等写入完成后，相关服务发布 `GroupLearningActivityEvent`；任务发布会发布 `GroupTaskPublishedEvent`。[`GroupLearningActivityListener`](../learning-program-backend/src/main/java/com/tick/event/GroupLearningActivityListener.java) 只在原业务事务提交后处理这些事件，因此失败或回滚的写入不会产生积分结算副作用，普通查询也不会触发奖励。

结算由 [`GroupTaskSettlementService`](../learning-program-backend/src/main/java/com/tick/service/impl/GroupTaskSettlementService.java) 在独立事务中完成。[`GroupTaskCompletionService`](../learning-program-backend/src/main/java/com/tick/service/impl/GroupTaskCompletionService.java) 批量加载任务项及学习流水，再按任务项类型分发到 `GroupTaskItemJudge`。所有任务项完成后，结算服务先插入完成台账，再发积分和通知；台账上的唯一键是防止重复奖励的幂等保障。修改此流程时，应保留“提交后执行”和“台账写入成功后才发奖励”的顺序。

## 站内通知

发送方通过 [NotificationWriter](../learning-program-backend/src/main/java/com/tick/notification/api/NotificationWriter.java) 的 `send` 或 `sendBatch` 传入收件人 ID 和 `NotificationMessage`。发送方决定文案、链接和类型，通知模块设置未读状态及创建时间。管理员群发的收件人筛选仍由 `AdminServiceImpl` 负责。写入失败会抛出异常，小组结算中的通知与积分、完成台账共用同一事务。完整验证步骤见[模块化方案](./MODULARIZATION.md)。

## 邮件与文件存储

- [`MailDispatcher`](../learning-program-backend/src/main/java/com/tick/mail/MailDispatcher.java) 根据配置尝试通过 RabbitMQ 异步投递；队列不可用或投递失败时会直接发送。邮件传输方式、验证码有效期及队列设置见 `application.yaml` 和[安装配置说明](./INSTALLATION.md)。
- [`ResourceStorageManager`](../learning-program-backend/src/main/java/com/tick/storage/ResourceStorageManager.java) 根据配置选择新文件的默认存储实现。读取和删除使用资源记录中的存储类型，因此启用对象存储后，历史本地文件仍按原位置读取。存储配置见[安装与运行](./INSTALLATION.md)。

## 测试与验证

在后端目录运行完整测试：

```powershell
.\mvnw.cmd test
```

测试位于 `src/test/java`，按功能覆盖控制器与安全、服务流程、邮件、存储、密码策略、限流和审计等模块。修改业务规则时，优先在对应功能的测试中补充成功、失败及边界场景；仅修改文档时无需运行测试。

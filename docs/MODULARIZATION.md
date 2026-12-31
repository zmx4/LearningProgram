# LearningProgram 模块化方案

**A 至 D 批代码迁移已完成。** 后端保留一个 Spring Boot 应用，Web 由根路由组合十个业务模块。Tauri 继续独立构建。参见[后端类图](./CLASS_DIAGRAM.png)与[流程图证据](./architecture/flows/evidence.md)。

后端公开入口包括 [NotificationWriter](../learning-program-backend/src/main/java/com/tick/notification/api/NotificationWriter.java)、[AccountDirectory](../learning-program-backend/src/main/java/com/tick/identity/api/AccountDirectory.java)、[AccountRecipients](../learning-program-backend/src/main/java/com/tick/identity/api/AccountRecipients.java)、[AccountPointsService](../learning-program-backend/src/main/java/com/tick/incentive/api/AccountPointsService.java)、[QuestionSetCatalog](../learning-program-backend/src/main/java/com/tick/assessment/api/QuestionSetCatalog.java)、[AssessmentQuery](../learning-program-backend/src/main/java/com/tick/assessment/api/AssessmentQuery.java)、[QuestionValidator](../learning-program-backend/src/main/java/com/tick/assessment/api/QuestionValidator.java)、[CourseCatalog](../learning-program-backend/src/main/java/com/tick/course/api/CourseCatalog.java)、[CourseProgressQuery](../learning-program-backend/src/main/java/com/tick/course/api/CourseProgressQuery.java)、[ResourceCatalog](../learning-program-backend/src/main/java/com/tick/resource/api/ResourceCatalog.java) 与 [ResourceAccessQuery](../learning-program-backend/src/main/java/com/tick/resource/api/ResourceAccessQuery.java)，以及 [GroupMembershipQuery](../learning-program-backend/src/main/java/com/tick/group/api/GroupMembershipQuery.java)。

### 迁移前后如何验证

| 工作目录 | 命令 | 当前结果 |
| --- | --- | --- |
| `learning-program-backend` | `.\mvnw.cmd clean test` | 通知试点后 188 项；`assessment` 迁移后 223 项；B 批及修复后 250 项，C 批 259 项，D 批 265 项全部通过。可单跑 `-Dtest=AdminAiContractTest`、`-Dtest=LeaderboardContractTest`、`-Dtest=GroupTaskSettlementTransactionTest`、`-Dtest=CourseContractTest`、`-Dtest=ResourceContractTest`、`-Dtest=DiscussionContractTest`、`-Dtest=GroupTaskCompletionServiceTest`、`-Dtest=ModuleArchitectureTest` |
| `learning-program-frontend` | `pnpm run test:modules` | 4 项通过，覆盖模块导入、请求路径、游客导航、管理员路由与重定向 |
| `learning-program-frontend` | `pnpm run test:notifications` | 验证已读与轮询交错返回、并发已读和过期响应处理 |
| `learning-program-frontend` | `pnpm run build` | 类型检查和生产构建通过 |
| `learning-program-frontend` | `pnpm run test:ssr` | 重新构建 SSR 后，28 个用例通过，覆盖小组详情、成员详情、全站及组内排行、两类测试和管理页等 |
| 独立 Tauri 仓库的 `learning-app` | `pnpm run build` | 前端构建通过，Vite 提示存在超过 500 kB 的分块 |

[通知契约测试](../learning-program-backend/src/test/java/com/tick/notification/web/NotificationContractTest.java)通过 MockMvc 调用四条真实路由，对列表严格比对[脱敏 JSON](../learning-program-backend/src/test/resources/notifications/list.json)。测试使用模拟登录身份、实际 Spring Security 规则和独立 H2 内存库，事务逐例回滚。测试省略 JWT 签发、Redis 限流和 MySQL 特有行为。管理员群发覆盖全部、角色和指定用户，核对入库对象与 `sentCount`。

[ArchUnit 测试](../learning-program-backend/src/test/java/com/tick/ModuleArchitectureTest.java)限制其他业务只能引用已迁移模块的 `api`（当前覆盖 `notification`、`identity`、`incentive`、`assessment`、`course`、`resource`、`discussion`、`group`、`ranking`、`admin`），检查公开接口不依赖持久化类型，并核对业务依赖方向与 `contracts` 的独立性。`discussion`、`ranking` 和 `admin` 不对外暴露接口，规则允许其 `api` 包为空。[小组结算测试](../learning-program-backend/src/test/java/com/tick/group/internal/task/GroupTaskSettlementTransactionTest.java)在独立 H2 库中阻止组长收信，验证完成台账与积分一起回滚。解除约束后连续结算两次，只增加一份积分和一条通知。

`assessment` 迁移补充了 [AssessmentContractTest](../learning-program-backend/src/test/java/com/tick/assessment/web/AssessmentContractTest.java)：用真实路由覆盖题集列表/详情与 404、知识测试 typeId 与 setId 两种模式及答题明细清洗、单词测试保存与历史汇总、管理端写题库的角色限制与内容校验、游客可读的词典与词表，并核对写入触发 `LearningActivityRecorded`。另有三个公开接口的单测：[QuestionSetCatalogImplTest](../learning-program-backend/src/test/java/com/tick/assessment/internal/QuestionSetCatalogImplTest.java)、[AssessmentQueryImplTest](../learning-program-backend/src/test/java/com/tick/assessment/internal/AssessmentQueryImplTest.java)、[QuestionValidatorImplTest](../learning-program-backend/src/test/java/com/tick/assessment/internal/QuestionValidatorImplTest.java)。

B 批迁移补充了三组契约测试：[CourseContractTest](../learning-program-backend/src/test/java/com/tick/course/web/CourseContractTest.java)覆盖课程详情的题集绑定顺序与题量、游客总览、章节上报完成课程且只发一次奖励、管理端权限与章节/题集全量覆盖保存；[ResourceContractTest](../learning-program-backend/src/test/java/com/tick/resource/web/ResourceContractTest.java)覆盖上传下载、访问流水与学习事件、可见性切换、隐藏或缺失文件 404、存储状态与管理员权限；[DiscussionContractTest](../learning-program-backend/src/test/java/com/tick/discussion/web/DiscussionContractTest.java)覆盖分页详情、评论通知作者（自评不通知）、文章与评论删除的本人/管理员权限及评论级联。另有四个公开接口单测：[CourseCatalogImplTest](../learning-program-backend/src/test/java/com/tick/course/internal/CourseCatalogImplTest.java)、[CourseProgressQueryImplTest](../learning-program-backend/src/test/java/com/tick/course/internal/CourseProgressQueryImplTest.java)、[ResourceCatalogImplTest](../learning-program-backend/src/test/java/com/tick/resource/internal/ResourceCatalogImplTest.java)、[ResourceAccessQueryImplTest](../learning-program-backend/src/test/java/com/tick/resource/internal/ResourceAccessQueryImplTest.java)。[GroupTaskCompletionServiceTest](../learning-program-backend/src/test/java/com/tick/group/internal/task/GroupTaskCompletionServiceTest.java)用模拟接口核对小组加载完成上下文时改走 `coverage` 与 `latest`，且不再触碰其它学习接口。

[排行契约测试](../learning-program-backend/src/test/java/com/tick/ranking/web/LeaderboardContractTest.java)通过真实路由、成员查询和 H2 窗口函数验证全站榜单、四种组内指标、榜外个人排名、匿名访问和非成员过滤。小组测试补充同时提交两次结算、积分写入失败后重试、发布时间与入组时间相等、发布前学完课程等场景。并发用例验证 H2 上只发一份奖励，MySQL 锁行为仍需单独验证。

[SSR 测试](../learning-program-frontend/tests/ssr-routes.test.mjs)检查目标页面是否参与渲染，以及客户端清单里的页面脚本和样式是否存在。找回密码与题集管理页复用公共样式，分别检查认证布局和管理布局的样式产物。目录迁移时保持页面文件名即可复用。另用同一份列表样例、模拟网络和路由回调检查了 Web 与 Tauri 通知页的空链接、小组跳转和已读操作。本轮用模拟网络运行两端的用户管理和群发流程，14 次请求的方法、路径和参数一致，群发失败时都保留输入内容。真实浏览器水合、桌面原生会话和 MySQL 并发结算仍待联调。

## 1. 决策与范围

采用**按业务划分的模块化单体**。保留一个 Spring Boot 应用、一个 Maven 工程、现有 MySQL 库和 Vue 构建入口。先用公开接口和依赖测试建立边界，从通知试点开始，再按 A/B/C 批推进。小组任务、积分和通知需要同一数据库事务，现阶段拆服务会额外引入跨进程一致性问题。

沿用[小组共学主线](./GROUP_FIRST_REFACTOR.md)和[后端维护指南](./BACKEND.md)中的结算机制。外部 API、权限、路由名称、表结构、安装与启动命令保持兼容。暂缓拆 Maven 子模块、引入新消息队列、合并客户端仓库。若边界稳定后仍有构建隔离需求，再评估 Maven 多模块。

| 迁移前基线（`7a33b0b`） | 迁移重点 |
| --- | --- |
| 后端有 290 个生产 Java 文件，26 个 Controller 和 31 个 Mapper，主要按技术层集中存放 | 让每项业务拥有自己的接口、实现、持久化和测试。已有的邮件、存储、审计等能力保留原有职责 |
| `GroupTaskCompletionService` 直接读取课程章节、进度、资源访问、测试记录，`GroupTaskServiceImpl` 直接校验课程、资源、题集 | 先由数据所属模块提供批量查询，再切换小组调用方，保留现有判定策略 |
| Web 的 45 个 Vue 文件中有 30 个包含 `/api/`，通知列表与铃铛分别发请求 | 按业务集中请求和类型，页面只依赖业务函数。公共网络层继续处理传输和会话 |
| Web 与 Tauri 的 `src` 下有 55 个同路径 Vue 或 TS 文件，忽略换行差异后 26 个内容相同 | 先对齐共用接口样例。两端的小组、后台功能和网络实现已有差异，逐项核对再复用 |

## 2. 业务边界和数据归属

以 [learning.sql](../scripts/learning.sql) 的 30 张表为准。每张表由一个模块负责应用层写入，保留已有外键及级联删除。下表列出允许的直接业务依赖，调用方只引用对方的 `api` 包。公共技术组件和事件契约另计。

| 模块 | 职责与所属表 | 可调用的业务模块 |
| --- | --- | --- |
| `notification` | 站内通知、已读和未读数。`db_notification` | 无 |
| `identity` | 注册、登录、二次验证、资料、头像、账号管理。`db_account` | `notification` |
| `incentive` | 签到和积分总账。`db_check_in`、`db_account_points` | 无 |
| `assessment` | 词库、词典、测试、题库和题集。`db_cet4`、`db_cet6`、`db_dictionary`、`db_test_type`、`db_test_question`、`db_test_record`、`db_question_set`、`db_question_set_item` | 无 |
| `course` | 课程、章节、学习进度、奖励资格和题集绑定。`db_course`、`db_course_chapter`、`db_course_progress`、`db_course_study_log`、`db_course_reward`、`db_course_question_set` | `assessment`、`incentive` |
| `resource` | 资源、可见性、上传下载和访问流水。`db_learning_resource`、`db_resource_access_log` | `identity` |
| `discussion` | 帖子和评论。`db_discussion_post`、`db_discussion_comment` | `identity`、`notification` |
| `group` | 入组、成员、消息、任务、判定、结算和首页概览。`db_study_group`、`db_study_group_member`、`db_study_group_join_request`、`db_study_group_message`、`db_group_member_visit`、`db_group_task_item`、`db_group_task_progress`、`db_group_task_finish` | `identity`、`course`、`resource`、`assessment`、`incentive`、`notification` |
| `admin` | 生成 AI 草稿、编排群发通知，无独立写表 | `identity`、`notification`、`assessment` |
| `ranking` | 全站与组内排行，无独立写表 | `group`，另有下述只读 SQL 例外 |

**管理端按用例归属。** 课程、资源、题库的管理接口随业务迁移。`identity.web.AccountAdminController` 处理改角色、删除账号等操作，保留管理员授权与审计。群发通知由 `admin` 编排层查询收件人 ID 并调用 `notification`，AI 草稿由该层调用 AI 客户端及 `assessment` 的题型校验接口。`admin` 不持有 Mapper，业务模块不反向引用它。

**依赖检查覆盖两类边界。** Java 包引用由测试约束。SQL 另行审核，唯一预留的跨模块查询是 `ranking` 的 `LeaderboardMapper`，限 `SELECT` 读取账号、积分、签到、课程时长、组员和完成台账，保留窗口函数及个人排名。若来源表改字段，须同时回归榜单。其他模块禁止借手写 SQL 绕过公开接口。

## 3. 后端怎么拆

保留 `com.tick.LearningProgramBackendApplication`。模块按需建目录，以下以通知为例。

```text
com.tick/
  notification/
    api/                  NotificationWriter、发件参数
    web/                  NotificationController、列表和单条响应
    internal/             发送、查询、已读实现
    internal/persistence/ NotificationMapper、Notification
  group/
    api/                  GroupMembershipQuery
    internal/task/        任务编排、完成上下文、判定策略、结算
  contracts/              LearningActivityRecorded 等跨模块事件
```

- `api` 是进程内调用入口，使用小接口、ID 和不可变结果。禁止暴露 MyBatis-Plus 的 `IService`、查询包装器、数据库实体或其他模块的内部类型。HTTP 请求和响应放在 `web`，独立保持现有 JSON 字段。
- `config` 负责装配，认证配置通过身份模块的公开接口取用户信息。保留 `RestBean`、通用异常、审计、监控、限流等基础能力。邮件、对象存储和 AI 客户端各自封装供应商细节。共享代码不得导入具体业务实现。
- 迁移时先在原实现上加窄接口，再替换所有调用点，最后连同测试搬包。检查 `@Mapper` 扫描、Spring 代理、方法授权和审计注解。不要同时保留两个相同 URL 的 Controller 或重复注册监听器。

### 已解除的三处耦合

| 原耦合 | 替代接口与迁移约束 | 当前状态 |
| --- | --- | --- |
| `LearningResourceServiceImpl` 直接查 `AccountMapper`，讨论和小组依赖完整账号对象 | `identity.api.AccountDirectory` 批量返回 ID、展示名和允许展示的头像。保留头像开关、缺失用户回退和上传人昵称映射 | 已完成：资源、讨论、小组、结算链路已改走 `AccountDirectory`，旧 `AccountMapper` 已删除 |
| 课程服务直接访问 `QuestionSetMapper`、`QuestionSetItemMapper` | `assessment.api.QuestionSetCatalog` 按 ID 集合返回题集摘要和题量。课程保留绑定关系与排序，继续跳过不存在的题集 | 已完成：课程保存校验与详情、小组任务发布已改走 `QuestionSetCatalog`，题集 Mapper 已迁入 `assessment.internal.persistence` |
| `StudyGroupController` 调用排行，`LeaderboardServiceImpl` 又依赖 `StudyGroupMemberQuery` | 把 `GET /api/groups/{id}/leaderboard` 的处理方法移至 `ranking.web`，由排行调用 `group.api.GroupMembershipQuery`。保留非成员的业务码 404、默认指标和返回结构，消除反向引用 | 已完成。`LeaderboardController` 接管组内排行，`ranking` 只通过 `GroupMembershipQuery.isMember` 判断成员资格。 |

### 小组保留判定权，学习模块提供事实

发布任务时由 `course`、`resource`、`assessment` 提供绑定对象的存在性和标题查询。计算进度时，`GroupTaskCompletionService` 先收集成员、任务项和最早发布时间，再按下表批量取数。由小组组装 `GroupTaskCompletionContext`，继续使用 `GroupTaskItemJudge`。提供方无需引用任何小组类型。

| 拟议接口 | 输入与返回 | 不能改变的行为 |
| --- | --- | --- |
| `CourseProgressQuery.coverage` | 成员 ID 集、课程 ID 集 → 章节总数、已学数和最后更新时间 | 非空课程全部学完即完成，发布前的学习进度也有效 |
| `ResourceAccessQuery.latest` | 成员 ID 集、资源 ID 集、时间下界 → 每人每资源最后访问时间 | 逐项判断访问时间不早于任务发布 |
| `AssessmentQuery.attempts` | 成员 ID 集、词库来源或题集 ID 集、时间下界 → 分数和时间记录 | 按各任务的发布时间和及格分取首次达标时间，不能只取最高分 |

一次 `loadContext` 内按来源查询，空集合跳过。固定任务类型时增加成员和任务项，SQL 次数不得随成员与任务项的组合数增长。文本手动完成、旧版 `member_visit` 和入组时间判断留在小组内部。小组详情 `getDetail` 会写访问记录并发事件，须保留这一行为。任务列表、概览和排行等纯查询不发奖。

`assessment.api.AssessmentQuery` 已提供 `wordAttempts` 与 `questionSetAttempts`：入参为成员 ID 集、词表来源集或题集 ID 集以及可选时间下界，返回 `Attempt(accountId, source, questionSetId, score, createdAt)` 原始记录；空集合不查库。`course.api.CourseProgressQuery.coverage` 返回 `Coverage(accountId, courseId, totalChapters, studiedChapters, lastStudiedAt)`，仅包含有学习进度的成员课程组合；`resource.api.ResourceAccessQuery.latest` 返回 `Access(accountId, resourceId, accessedAt)`，支持可选时间下界；二者空集合均不查库。`GroupTaskCompletionService` 已全部改为调用这些公开接口，不再读取课程或资源的持久化表。

发布任务时，`GroupTaskServiceImpl` 按类型去重 ID，通过 `CourseCatalog.findByIds`、`ResourceCatalog.findByIds` 和 `QuestionSetCatalog.titlesByIds` 分别批量查询。每类最多查一次，保留原始任务项顺序和各自的及格分。

### 事务和事件

1. **已完成。** 将 `GroupLearningActivityEvent(accountId)` 原位替换为中立的 `contracts.LearningActivityRecorded(accountId)`。同步切换课程、资源、两类测试、签到和小组内发布点与监听器。`GroupTaskPublishedEvent` 仅在小组内部使用。
2. **已完成。** 保持 `AFTER_COMMIT`，原写事务回滚时不触发结算。任务发布后仍遍历成员，学习写入后按账号结算。`GroupTaskSettlementService.settleForAccount` 通过 Spring 代理进入 `REQUIRES_NEW`。
3. **已完成。** 在同一结算事务中先插入 `db_group_task_finish`，依靠 `uk_group_task_finish(task_id, account_id)` 去重。首次成功才按任务项数加分，并在完成者不是组长时通知组长。积分和通知加入当前事务，失败时一并回滚。进程内事件没有持久重试保证，若要补偿漏结算，另立可靠性改造任务。

## 4. Web 与桌面端

Web 使用 `src/features/<业务名>/`，按需放置 `api.ts`、`types.ts`、`pages/`、`components/`、`composables/` 和公开入口 `index.ts`。分三步迁移。

1. **通知、课程、资源、讨论已迁移。** `features/notification/api.ts` 封装列表、未读数、单条已读和全部已读。`useNotificationBadge` 在布局实例内共享未读数，已读成功后立即更新铃铛，忽略过期的轮询响应。`MainView.vue` 与通知页共用请求和类型。B 批将课程、资源、讨论的页面、请求、类型和路由记录归入 `features/course`、`features/resource`、`features/discussion`：首页游客课程、小组任务表单的课程/资源选项和资源下载均改走对应模块公开函数；页面文件名保持不变以复用 SSR 测试。保留 `@/net` 的会话、错误处理与跳转约定，不在本次改写请求风格。
2. **小组、排行与测试中心已迁移。** `features/group` 包含小组页面、组件、类型与轮询逻辑。`features/ranking` 只从小组公开入口获取组列表。`features/assessment` 管理测试、词典、题库和题集请求，保留每日一词的游客访问。任务表单通过课程、资源和题集公开函数加载选项。`HomePage.vue` 负责组合小组概览、游客课程和签到卡，避免其他模块依赖首页。
3. **账号、签到与管理端已迁移。** [identity](../learning-program-frontend/src/features/identity/index.ts) 提供认证、资料、设置、用户信息和账号管理页面。[incentive](../learning-program-frontend/src/features/incentive/index.ts) 提供签到卡。[admin](../learning-program-frontend/src/features/admin/index.ts) 负责通知草稿和群发，收件人列表复用 `identity` 的公开请求。题目与章节草稿请求仍随各自编辑页维护。

[根路由](../learning-program-frontend/src/router/index.ts) 统一组装三个布局和管理子路由。主布局默认要求登录，首页允许游客访问，管理子页面继承 `requiresAuth` 和 `adminOnly`。每个 SSR 请求创建独立路由。服务端不读取浏览器登录态，[客户端守卫测试](../learning-program-frontend/tests/client-routes.test.mjs) 用内存历史和模拟会话检验重定向。

Tauri 保留 `src/net/index.ts` 中的原生调用、代理和本地登录态处理。先在两个客户端用同一份脱敏响应样例核对字段、空值、业务码和跳转链接。只有两端都需要同步维护时，才将稳定的类型及纯函数提取为版本化 TS 包。两仓独立安装和构建，不使用跨仓相对路径。

## 5. 首批实施清单

选择通知作为试点。它只有一张表，覆盖多处写入、管理员群发、前端布局和独立页面，适合验证迁移方法。

| 顺序 | 可单独合并的改动 | 完成标准 |
| --- | --- | --- |
| PR 1（已验证） | 为通知补充接口样例、序列化和授权测试，记录当前请求、响应和失败行为 | 两个 GET 和两个 POST 均有基线，列表保留 `items`、`unreadCount`、`read`，铃铛读 `count`，他人的通知无法标记已读 |
| PR 2（已迁移） | 新增 `NotificationWriter.send/sendBatch`，由现有服务实现。替换账号、讨论的 `save`、管理端的 `saveBatch` 和小组的 `create` | 外部调用方不再构造 `Notification`。欢迎、重置密码、评论、入组和任务通知的对象与链接不变。管理员按全部、角色、指定用户群发的 `sentCount` 一致 |
| PR 3（已迁移） | 移动通知 Controller、服务、Mapper、实体和测试。响应改用专用 DTO，加入首条包依赖测试 | 旧包无需转发实现，模块外只引用 `notification.api`。应用能启动，接口样例逐字段一致，结算异常不会留下部分奖励 |
| PR 4（已迁移） | Web 移动通知页、类型和请求，更新路由与铃铛调用，复核 Tauri | 路由 `/notifications` 和名称 `notifications` 不变，列表、已读、未读提示、点击跳转及 SSR 构建通过 |

## 6. 后续批次与验收

| 批次 | 实施顺序 | 放行条件 |
| --- | --- | --- |
| A 基础业务（后端已完成） | 统一学习事件后依次迁移 `identity`、`incentive`、`assessment` | 已完成：`contracts.LearningActivityRecorded` 已替换旧事件；身份、积分、题库模块已迁出旧包；`AccountDirectory`、`AccountRecipients`、`QuestionSetCatalog`、`AssessmentQuery`、`QuestionValidator` 可用；登录、2FA、角色权限、签到积分、测试记录与题集接口由既有测试及 `AssessmentContractTest` 回归 |
| B 学习与互动（后端与 Web 已完成） | 迁移 `course`、`resource`、`discussion`，替换外部 Mapper，提供 `CourseCatalog`、`CourseProgressQuery`、`ResourceCatalog`、`ResourceAccessQuery`，按业务跟进 Web | 已完成：三个模块迁入独立包，小组发布与结算改走公开接口，课程/资源/讨论 Web 页面归入对应 `features`；三组契约测试与四个接口单测回归通过 |
| C 小组与排行（后端与 Web 已迁移） | 先抽成员资格接口并迁移排行入口，再迁移任务、成员、消息、概览和对应页面；任务表单改用课程、资源与题集公开函数，归并 `assessment` 前端 | 小组与排行无循环。重复事件、并发完成、原事务回滚、奖励失败、入组时间边界、发布前已学完课程均有回归用例 |
| D 收尾（代码与文档已完成） | 清理过渡接口和空目录，完成 `admin` AI 与路由组装，更新维护指南、类图和流程图引用 | 旧包清零，管理端权限、模块边界及双端构建通过。真实 MySQL、浏览器水合与桌面原生会话待联调 |

**每批检查**

- 后端用 ArchUnit 检查已迁移模块只能经 `api` 被访问、业务依赖无环、公开签名不含持久化类型。顶层 `controller`、`service`、`mapper`、`entity` 包禁止重新引入。通用响应与异常处理放在 `com.tick.web`。Web 用导入检查限制跨模块深层引用，包含别名、相对路径和动态导入。
- 在后端目录执行 `.\mvnw.cmd test`。优先复用 `NotificationServiceImplTest`、`GroupTaskItemJudgeTest`、`GroupTaskSettlementServiceTest`、`LeaderboardServiceImplTest` 及授权测试。另用隔离 MySQL 验证唯一键并发、事务回滚和榜单 SQL，记录迁移前后的查询次数。
- 在 Web 目录执行 `pnpm run test:modules`、`pnpm run test:notifications`、`pnpm run build` 和 `pnpm run test:ssr`。在 Tauri 的 `learning-app` 目录执行 `pnpm run build`。构建之外，用组长和成员账号走通发布、学习、结算、排行和通知，再用非成员核对访问限制。桌面端另测原生网络和会话恢复。
- 每次合并限定一个可回退步骤，先加接口再切调用，最后删除旧实现。出现响应差异、重复奖励、权限变化或批量查询退化时暂停下一批，按依赖逆序回退对应变更。整个方案不要求数据迁移或双写。

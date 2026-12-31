# 接口文档

## 基础信息

- 默认服务地址：`http://localhost:1231`
- 所有接口使用 `/api` 前缀
- 除特别说明外，请求和响应均使用 JSON
- 登录接口使用 `application/x-www-form-urlencoded`

## 统一响应格式

成功响应：

```json
{
  "code": 200,
  "data": {},
  "message": "success"
}
```

失败响应：

```json
{
  "code": 400,
  "data": null,
  "message": "错误信息"
}
```

常见状态码：

| code | 含义 |
| --- | --- |
| `200` | 请求成功 |
| `400` | 参数错误或业务校验失败 |
| `401` | 未登录或登录状态已失效 |
| `403` | 没有访问权限 |
| `404` | 资源不存在 |
| `409` | 数据冲突 |
| `428` | 需要完成两步验证 |
| `500` | 服务端内部错误 |
| `503` | AI 功能未启用、模型服务调用失败（消息中会说明超时、连接失败或上游 HTTP 状态与原因） |

所有接口 —— 包括框架抛出的参数校验失败、请求体格式错误、路径不存在等 —— 都返回上述统一结构，
业务结果一律看响应体里的 `code`（HTTP 状态通常仍是 `200`，客户端才能拿到 `message`）。
例外是安全过滤器直接拒绝的请求：未登录返回 HTTP `401`，权限不足返回 HTTP `403`。

`@Valid` 校验失败时返回 `400` 与第一条字段校验信息，例如用户名超过长度会得到：

```json
{
  "code": 400,
  "data": null,
  "message": "长度需要在1和10之间"
}
```

## 认证

登录成功后，服务端返回 JWT。访问需要登录的接口时，请在请求头携带：

```http
Authorization: Bearer YOUR_JWT_VALUE
```

前端会将登录信息保存到浏览器的 `authorize` 存储项中，并自动为请求添加认证头。

启用 2FA 的账号在密码正确后会收到 `428` 和短期 `challenge`，随后将验证器应用生成的 6 位验证码提交到
`POST /api/2fa/login`，成功后返回与普通登录相同的 JWT。

## 两步验证

- `GET /api/profile/2fa`：查询当前账号是否启用 2FA，以及后端是否要求邮箱验证。
- `POST /api/profile/2fa/setup`：生成一次性 TOTP 密钥。`spring.security.email.enable=true` 时，
  请求体中的 `emailCode` 必须是通过 `/api/auth/ask-code?type=2fa` 获取的邮箱验证码。
- `POST /api/profile/2fa/enable`：请求体为 `{"code":123456}`，使用验证器应用验证码确认启用。
- `DELETE /api/profile/2fa`：关闭 2FA 并清除密钥。

现有数据库执行：

```sql
ALTER TABLE db_account
  ADD COLUMN totp_secret varchar(64) DEFAULT NULL,
  ADD COLUMN totp_enabled tinyint(1) NOT NULL DEFAULT 0;
```

## 认证接口

### 登录

```http
POST /api/auth/login
Content-Type: application/x-www-form-urlencoded
```

参数：

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `username` | string | 是 | 用户名或邮箱 |
| `password` | string | 是 | 密码 |

成功响应中的 `data` 包含 `token`、`expireTime`、`username` 和 `role`。

### 注册

```http
POST /api/auth/register
Content-Type: application/json
```

请求体包含用户名、密码、重复密码、邮箱和验证码等注册字段，具体校验以 `EmailRegisterVO` 为准。
密码强度要求见下方「密码强度策略」，不满足时返回 `400`，`message` 里会列出所有不满足的项。

`spring.security.email.enable` 为 `true` 时会先校验 `code`（且消费掉它），验证码缺失/有误/过期都会返回 `400`；
为 `false`（默认）时不校验验证码，直接注册。

### 发送邮箱验证码

```http
GET /api/auth/ask-code?email=user@example.com&type=register
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `email` | 是 | 收件邮箱 |
| `type` | 是 | `register`（注册）或 `reset`（重置密码），两者的验证码互不通用 |

成功响应：

```json
{ "code": 200, "data": { "message": "验证码已发送，请查看邮箱" }, "message": "success" }
```

说明：

- **验证码不会出现在响应里**。开发环境默认 `learning.mail.delivery=log`，验证码会写进服务端日志，
  格式为 `[mail:log] to=... code=123456`，本地联调直接看日志即可
- 配置 `delivery=smtp` 与 `spring.mail.*` 后才会真实发信；SMTP 未配置或发送失败会自动降级为写日志，接口不会报错
- 同一邮箱有发送间隔限制（默认 60 秒），期间重复请求返回 `400`
  `验证码发送过于频繁，请 60 秒后再试`
- 前置校验：`type=register` 时邮箱已注册返回 `此email已被其他用户注册.`；
  `type=reset` 时邮箱未注册返回 `该邮箱尚未注册`
- 验证码默认 6 位、有效期 300 秒，存放在 Redis 的 `email::code:<type>:<email>`，
  可按用途隔离，不会出现「用注册码重置别人密码」

### 查询密码强度策略

```http
GET /api/auth/password-policy
```

匿名可访问。返回当前生效的密码要求，供前端展示规则并做即时校验；
规则由后端的 `PasswordPolicy` 责任链决定，改配置后本接口即随之变化，前端无需改动。

```json
{
  "code": 200,
  "data": {
    "minLength": 8,
    "maxLength": 32,
    "requirements": [
      { "code": "length", "message": "长度需在 8 到 32 个字符之间", "min": 8, "max": 32 },
      { "code": "require-uppercase", "message": "至少包含一个大写字母", "characterClass": "uppercase" },
      { "code": "require-lowercase", "message": "至少包含一个小写字母", "characterClass": "lowercase" },
      { "code": "require-digit", "message": "至少包含一个数字", "characterClass": "digit" },
      { "code": "require-special", "message": "至少包含一个特殊字符", "characterClass": "special" },
      { "code": "no-whitespace", "message": "不能包含空格等空白字符" },
      { "code": "no-account-info", "message": "不能包含用户名或邮箱" },
      { "code": "not-common", "message": "不能是常见弱密码" }
    ]
  },
  "message": "success"
}
```

`requirements[].code` 为规则标识，前端按它决定用哪段逻辑做即时校验；未知规则码应视为通过、留给服务端判定
（例如 `not-common` 就用的是服务端词表）。

### 密码强度策略

所有「设置密码」的入口都走同一条 `PasswordPolicy` 责任链，包括注册、忘记密码重置、
修改密码与管理员的批量建号；管理员重置密码时由 `PasswordGenerator` 按同一策略生成随机密码。
默认要求（可在 `application.yaml` 的 `learning.password.policy` 下调整）：

| 规则 | 默认 |
| --- | --- |
| 长度 | 8 到 32 个字符 |
| 大写字母 | 至少 1 个 |
| 小写字母 | 至少 1 个 |
| 数字 | 至少 1 个 |
| 特殊字符 | 至少 1 个（非字母、非数字、非空白，按 Unicode 判断） |
| 空白字符 | 不允许 |
| 账号信息 | 密码中不能出现用户名或邮箱（含 `@` 前的部分，少于 3 个字符时不参与判断） |
| 弱密码词表 | 精确匹配（忽略大小写）即拒绝 |

校验不通过时返回 `400`，`message` 会把所有不满足的项用 `；` 连成一句，便于一次改完。

### 确认重置密码

```http
POST /api/auth/reset-confirm
Content-Type: application/json
```

请求体：

```json
{
  "email": "user@example.com",
  "code": "123456"
}
```

### 重置密码

```http
POST /api/auth/reset-password
Content-Type: application/json
```

```json
{
  "email": "user@example.com",
  "code": "123456",
  "password": "NewPass123!"
}
```

按邮箱重置密码。`spring.security.email.enable` 为 `true` 时先校验验证码
（与 `/reset-confirm` 用的是同一个 `reset` 验证码；缺失返回 `请先获取验证码`，不匹配返回 `验证码有误`）；
新密码需满足「密码强度策略」，不合规返回 `400`；邮箱未注册时返回 `400`（`该邮箱尚未注册`）。
重置成功后验证码立即失效，同一个码不能重复使用。

> 安全提示：`spring.security.email.enable` 为 `false`（默认）时不校验验证码，此时本接口等于
> 「知道邮箱即可改密码」，仅适合本地开发，务必在对外部署前打开该开关并配好 SMTP。

### 退出登录

```http
POST /api/auth/logout
Authorization: Bearer <token>
```

服务端会使当前 JWT 失效。

## 个人资料接口

### 查询当前用户资料

```http
GET /api/profile
Authorization: Bearer <token>
```

响应数据：

```json
{
  "username": "alice",
  "email": "alice@example.com",
  "phone": "",
  "bio": "",
  "role": "user",
  "avatar": null,
  "avatarEnabled": false
}
```

`avatar` 为头像托管文件名（未设置时为 `null`）；`avatarEnabled` 表示头像功能是否可用，
仅当后端启用对象存储（`oss.enable=true`）时为 `true`。

### 更新当前用户资料

```http
PUT /api/profile
Authorization: Bearer <token>
Content-Type: application/json
```

请求体：

```json
{
  "username": "alice",
  "email": "alice@example.com",
  "phone": "13800000000",
  "bio": "学习者"
}
```

角色不接受前端修改，由管理员接口管理。

### 修改密码

```http
PUT /api/profile/password
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "oldPassword": "OldPass123!",
  "newPassword": "NewPass123!"
}
```

新密码需满足「密码强度策略」，校验不通过返回 `400`；旧密码不正确或新密码与当前密码相同时同样返回 `400`。

### 上传头像

```http
POST /api/profile/avatar
Authorization: Bearer <token>
Content-Type: multipart/form-data
```

表单字段 `file` 为头像图片，仅支持 JPG / PNG / GIF / WebP，大小不超过 2MB，
服务端会校验文件头魔数与声明类型一致。成功后返回与 `GET /api/profile` 相同结构的资料
（`avatar` 为新的托管文件名），旧头像文件会被清理。

头像功能仅在启用对象存储（`oss.enable=true`）时可用，未启用时返回 `400`。

### 移除头像

```http
DELETE /api/profile/avatar
Authorization: Bearer <token>
```

清空头像并删除对象存储中的文件，返回更新后的资料。未启用对象存储时只清空数据库记录。

## 通知接口

### 查询当前用户通知

```http
GET /api/notifications
Authorization: Bearer <token>
```

`data.items` 只包含当前账号的通知，按创建时间倒序排列。`data.unreadCount` 为其中未读的条数。空列表返回 `{"items":[],"unreadCount":0}`。以下是单条通知示例，另见[完整响应样例](../learning-program-backend/src/test/resources/notifications/list.json)。

```json
{
  "id": 12,
  "accountId": 7,
  "title": "你的文章有新评论",
  "content": "tick 评论了你的文章《如何学习 Java》：建议先看官方教程",
  "link": "/discussions/3",
  "type": "discussion",
  "read": false,
  "createdAt": "2026-10-01T17:20:00.000Z"
}
```

`link` 为点击通知后前端跳转的路由，管理员群发通知时为 `null`。
小组事件通知的 `type` 包括 `group_task_published`（组长发任务给组员）、`group_task_finished`（成员完成任务给组长）、`group_member_joined`（新成员加入给组长），点击均跳回对应小组。

### 查询未读通知数

```http
GET /api/notifications/unread-count
Authorization: Bearer <token>
```

```json
{ "code": 200, "data": { "count": 3 }, "message": "success" }
```

供顶栏铃铛红点使用；只返回当前账号的未读数量。

### 标记单条通知已读

```http
POST /api/notifications/{id}/read
Authorization: Bearer <token>
```

成功返回 `{"code":200,"data":null,"message":"success"}`。通知不存在或不属于当前账号时，HTTP 状态仍为 200，响应为 `{"code":404,"data":null,"message":"通知不存在"}`。

### 标记全部通知已读

```http
POST /api/notifications/read-all
Authorization: Bearer <token>
```

仅更新当前账号的未读通知。没有未读通知时重复调用也返回 `{"code":200,"data":null,"message":"success"}`。上述四个接口在未登录时均返回 HTTP 401 和业务码 401。

## 用户接口

### 查询用户公开信息

```http
GET /api/user/{id}
Authorization: Bearer <token>
```

返回用户名、个人简介与头像托管文件名（`avatar`，未设置或未启用对象存储时为 `null`）。

### 读取用户头像

```http
GET /api/user/{id}/avatar
```

公开接口（供 `<img>` 标签直接加载，无需 token），以图片流返回头像，
`Content-Type` 按托管文件名的扩展名确定。用户不存在、未设置头像、
未启用对象存储或文件丢失时返回 `404`。

建议以 `?v=<avatar 托管文件名>` 作为版本标识拼 URL：头像更新后文件名变化，
可绕过浏览器缓存（响应带 `Cache-Control: public, max-age=86400`）。

## 单词接口

### 查询单词

```http
GET /api/dictionary?word=hello
Authorization: ******
```

也支持使用路径参数：`GET /api/dictionary/{word}`。

成功响应中的 `data` 包含单词、释义和记录 ID：

```json
{
  "id": 1,
  "word": "hello",
  "translation": "你好"
}
```

单词不存在时返回 `404`，单词为空或超过 255 个字符时返回 `400`。

## 签到接口

### 查询签到日历

```http
GET /api/check-in?year=2026&month=9
Authorization: ******
```

返回指定月份的签到日期、今日签到状态、连续签到天数、累计积分，以及该月的签到次数、积分和每日积分明细。

### 签到

```http
POST /api/check-in
Authorization: ******
```

每天只能签到一次。首次签到获得 1 分，连续签到时获得的积分等于当前连续签到天数；中断后重新从 1 分开始。

### 查询总积分

```http
GET /api/points
Authorization: ******
```

响应：

```json
{
  "totalPoints": 12
}
```

### 查询 CET4/CET6 单词

```http
GET /api/dictionary/cet4?count=10
Authorization: ******
```

## 测试接口

### 保存四六级单词测试结果

```http
POST /api/tests/words/results
Authorization: ******
Content-Type: application/json
```

请求体包含 `source`、`totalCount`、`correctCount` 和 `durationSeconds`，服务端计算错误数和得分。

### 查询测试历史和汇总

```http
GET /api/tests/words/history
Authorization: ******
```

```http
GET /api/dictionary/cet6?count=10
Authorization: ******
```

`count` 可选，默认值为 `1`，取值范围为 `1` 至 `100`。接口每次随机返回指定数量的单词，单个请求和批量请求均返回数组：

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "word": "ability",
      "translation": "能力"
    }
  ],
  "message": "success"
}
```

## 测试题库接口

题库由「测试类型」和「题目」两级组成，题目内容以 JSON 存放在 `db_test_question.content` 列中。
题型用 `kind` 表示，取值为 `single`（单选）、`multiple`（多选）、`blank`（填空）。
以下读取接口登录后即可访问。

### 查询全部测试类型

```http
GET /api/test-types
Authorization: ******
```

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "code": "knowledge-basic",
      "name": "计算机基础",
      "description": "计算机基础知识测试，包含单选、多选与填空三种题型。",
      "createdAt": "2026-10-01T16:30:00"
    }
  ],
  "message": "success"
}
```

### 查询单个测试类型

```http
GET /api/test-types/{id}
Authorization: ******
```

类型不存在时 `code` 为 `404`。

### 查询某个类型的题目

```http
GET /api/test-questions?typeId=1&count=5&kind=single
Authorization: ******
```

参数说明：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `typeId` | 是 | 测试类型 id |
| `kind` | 否 | 题型，取值为 `single` / `multiple` / `blank`；不传表示不限题型 |
| `count` | 否 | 题目数量，取值范围 `1` 至 `100`；**不传返回该类型全部题目**（按 id 升序），传了则随机抽取 |

响应中的 `content` 就是数据库中存放的那段 JSON，按题型含义如下：

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "typeId": 1,
      "kind": "single",
      "content": {
        "stem": "HTTP 协议默认使用的端口号是？",
        "options": [
          { "key": "A", "text": "21" },
          { "key": "B", "text": "80" }
        ],
        "answer": ["B"],
        "analysis": "HTTP 默认端口为 80，HTTPS 默认端口为 443。"
      },
      "createdAt": "2026-10-01T16:30:00"
    }
  ],
  "message": "success"
}
```

`content` 字段约定：

- `stem`：题干，必填
- `options`：选项数组，元素为 `{ "key": "A", "text": "..." }`；**填空题恒为空数组**
- `answer`：答案数组。单选恰好 1 项且为选项 `key`；多选至少 2 项且均为选项 `key`；填空题按空格顺序每空一项
- `analysis`：解析，可选，没有时为 `null`；内容为 Markdown 文本，学员端渲染时内嵌 HTML 会被转义

`typeId` 不存在返回 `404`，其他参数非法返回 `400`。

## 题集接口

题集（`db_question_set`）把若干题目（引用 `db_test_question`）组织为一个集合，包含标题、描述与题目列表，
题目通过关联表 `db_question_set_item` 引用，题目在题集中的顺序即加入顺序。以下读取接口登录后即可访问。

### 查询全部题集

```http
GET /api/question-sets
Authorization: ******
```

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "title": "第一章练习",
      "description": "HTTP 与数据库基础题。",
      "questionCount": 3,
      "createdAt": "2026-10-02T10:00:00"
    }
  ],
  "message": "success"
}
```

### 查询题集详情

```http
GET /api/question-sets/{id}
Authorization: ******
```

`questions` 按题目加入题集的顺序排列，元素结构与「查询某个类型的题目」响应中的题目一致。
题集不存在时 `code` 为 `404`。

## 知识测试接口

知识测试从「测试题库接口」中读取测试类型和题目，交卷后成绩保存在 `db_test_record` 表中（`category = knowledge`）。
判分由前端完成（填空题按忽略大小写、去首尾空格比较），服务端负责校验并计算错误数与得分。

### 保存知识测试结果

```http
POST /api/tests/knowledge/results
Authorization: ******
Content-Type: application/json
```

请求体：

```json
{
  "typeId": 1,
  "setId": null,
  "totalCount": 10,
  "correctCount": 8,
  "durationSeconds": 125,
  "detail": [
    { "questionId": 1, "kind": "single", "userAnswer": ["B"], "correct": true },
    { "questionId": 2, "kind": "multiple", "userAnswer": ["A", "C"], "correct": false },
    { "questionId": 3, "kind": "blank", "userAnswer": ["final", "StringBuilder"], "correct": true }
  ]
}
```

- `typeId` 与 `setId` 二选一：普通模式传 `typeId`（测试类型不存在返回 `400`）；课程题集模式传 `setId`（题集不存在返回 `400`），两者都缺省或同时传入返回 `400`
- `totalCount` 取值范围 1 至 100；`correctCount` 介于 0 与 `totalCount` 之间，否则返回 `400`
- `detail` 为答题明细，可缺省；服务端会清理非法项（缺少题目 id、题型非法）并截断过长答案
- 服务端计算 `wrongCount` 和 `score`（百分制），并记录 `typeName` 快照；题集模式下 `typeName` 为 `题集：{title}`

成功响应：

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "typeId": 1,
    "typeName": "计算机基础",
    "totalCount": 10,
    "correctCount": 8,
    "wrongCount": 2,
    "score": 80,
    "durationSeconds": 125,
    "detail": [
      { "questionId": 1, "kind": "single", "userAnswer": ["B"], "correct": true }
    ],
    "createdAt": "2026-10-01T17:20:00"
  },
  "message": "success"
}
```

### 查询知识测试历史和汇总

```http
GET /api/tests/knowledge/history
Authorization: ******
```

```json
{
  "code": 200,
  "data": {
    "summary": {
      "testCount": 3,
      "averageScore": 76.7,
      "bestScore": 90,
      "totalQuestions": 30,
      "totalCorrect": 23
    },
    "records": [
      {
        "id": 3,
        "typeId": 1,
        "typeName": "计算机基础",
        "totalCount": 10,
        "correctCount": 9,
        "wrongCount": 1,
        "score": 90,
        "durationSeconds": 98,
        "detail": [],
        "createdAt": "2026-10-01T17:20:00"
      }
    ],
    "message": "success"
  }
}
```

## 课程接口

课程由「课程 → 章节 / 题集关联」三级组成，题集复用「题集接口」中的集合。以下读取接口登录后即可访问。

### 查询全部课程

```http
GET /api/courses
Authorization: ******
```

响应按 `sortOrder` 升序，每项含 `chapterCount` 与 `questionSetCount` 两个统计字段。

### 查询课程详情

```http
GET /api/courses/{id}
Authorization: ******
```

课程不存在返回 `404`。响应含全部章节（按 `sortOrder` 升序）与挂载的题集 `questionSets`
（按课程内顺序，每项含 `id`、`title`、`description` 与 `questionCount`），学习页据此渲染练习入口，
点击后以 `/tests/knowledge?set={id}` 进入题集模式的知识测试。

### 课程管理（管理员）

```http
GET    /api/admin/courses                      课程列表（含 chapterCount 与 questionSetIds，不含章节正文）
GET    /api/admin/courses/{id}                 课程详情（含完整章节列表）
POST   /api/admin/courses                      新建课程
PUT    /api/admin/courses/{id}                 修改课程（全量覆盖章节与题集关联）
DELETE /api/admin/courses/{id}                 删除课程（级联删除章节、题集关联与学员进度）
Authorization: Bearer <admin-token>
```

请求体为 `title`（必填，≤100 字符）、`description`（≤500）、`icon`（emoji，≤16）、`sortOrder`（新建缺省排在末尾，
修改缺省保持原值）、`chapters`（章节列表，按数组顺序排序：`title` 必填 ≤150 字符、`content` 为
Markdown 文本（前端渲染，内嵌 HTML 会被转义）、`id` 为已有章节 id 时原位更新以保留学员进度，未带 id 的新增，缺失的旧章节删除）、
`questionSetIds`（课程挂载的题集，去重且必须已存在，按数组顺序展示）。
参数非法返回 `400`；修改/删除不存在的课程返回 `400`，查询不存在返回 `404`。

## 学习资源接口

管理员在管理端上传资料文件（单文件上限 50MB），文件本体保存在后端 `learning.resources.upload-dir`
配置的目录（默认 `./uploads/resources`），也可以改存到对象存储：`oss.enable=true` 时新文件写入
`oss.bucket-name` 指定的桶（S3 兼容协议，MinIO / 阿里云 OSS / 腾讯云 COS 均可）。
元数据存于 `db_learning_resource`，其中 `storage` 字段记录每个文件的实际位置（`local` / `oss`），
所以切换存储方式后，之前上传的文件仍从原位置读取。资源带 `visible` 标记：
**只有 `visible` 为 `true` 的资源出现在学员端列表**；隐藏资源对非管理员一律按不存在处理（列表不返回、下载 `404`）。

### 查询可见资源

```http
GET /api/resources
Authorization: ******
```

按创建时间倒序返回当前登录用户可见（`visible=true`）的资源列表。

### 下载资源

```http
GET /api/resources/{id}/download
Authorization: ******
```

以 `attachment` 方式返回文件本体，文件名取自上传时的原始文件名。资源不存在、不可见或存储中的文件已丢失返回 `404`。
文件无论存放在本地磁盘还是对象存储，都由后端代理输出，前端不需要也不应该拿到对象存储的访问凭证。
每次成功下载会写入一条 `db_resource_access_log` 访问流水，用于小组任务中 resource 类型任务项的完成判定。

### 资源管理（管理员）

```http
GET    /api/admin/resources                    全部资源（含隐藏与上传者）
GET    /api/admin/resources/storage            当前存储方式（本地磁盘 / 对象存储）
POST   /api/admin/resources                    上传资源（multipart/form-data）
PUT    /api/admin/resources/{id}               修改是否在页面上显示
DELETE /api/admin/resources/{id}               删除资源（文件一并删除）
Authorization: Bearer <admin-token>
```

上传请求体为 `multipart/form-data`：`file`（必填，≤50MB）、`title`（必填，≤100 字符）、
`description`（≤255，可缺省）、`visible`（可缺省，默认 `true`）。服务端以 UUID 重命名落盘，
保留原始文件名用于展示与下载。参数非法返回 `400`。返回体中的 `storage`（`local` / `oss`）表示该文件实际存放在哪一侧。

修改显示状态请求体为 `{ "visible": true }`。删除时数据库记录与存储中的文件一并移除，不可恢复。

存储方式接口返回：

```json
{ "type": "oss", "objectStorageEnabled": true, "bucket": "learning-resources" }
```

`type` 是新上传文件的去向（取 `local` / `oss`），`bucket` 仅在启用对象存储时有值。
该状态由后端 `oss.enable` 配置决定，管理端只做展示。

## 讨论区接口

任何登录用户都可以发表文章和评论。文章的评论数由服务端维护；**有人评论你的文章时会收到一条站内通知**
（自己评论自己的文章不通知），通知带 `link`，点击可直接跳到该文章。

### 分页查询文章

```http
GET /api/discussions?page=1&size=20
Authorization: Bearer <token>
```

`page` 从 `1` 开始，缺省 `1`；`size` 缺省 `20`，上限 `50`。按发表时间倒序，返回摘要而非全文：

```json
{
  "code": 200,
  "data": {
    "items": [
      {
        "id": 3,
        "title": "如何学习 Java",
        "summary": "先把语法过一遍，然后动手写小项目……",
        "authorId": 1,
        "authorName": "tick",
        "commentCount": 2,
        "createdAt": "2026-10-01T17:00:00"
      }
    ],
    "total": 1,
    "page": 1,
    "size": 20
  },
  "message": "success"
}
```

### 查询文章详情

```http
GET /api/discussions/{id}
Authorization: Bearer <token>
```

返回同上结构但含 `content` 全文（不含 `summary`）。文章不存在返回 `404`。

### 发表文章

```http
POST /api/discussions
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "title": "如何学习 Java",
  "content": "先把语法过一遍，然后动手写小项目。"
}
```

`title` 必填且不超过 150 字符，`content` 必填且不超过 5000 字符，不满足返回 `400`。

### 删除文章

```http
DELETE /api/discussions/{id}
Authorization: Bearer <token>
```

仅作者本人或管理员可以删除，否则返回 `403`；文章不存在返回 `404`。
文章下的评论由外键级联删除。

### 查询文章的评论

```http
GET /api/discussions/{id}/comments
Authorization: Bearer <token>
```

按发表时间正序返回全部评论（不分页）；文章不存在返回 `404`。

```json
{
  "code": 200,
  "data": [
    {
      "id": 7,
      "postId": 3,
      "authorId": 2,
      "authorName": "someone",
      "content": "建议先看官方教程。",
      "createdAt": "2026-10-01T17:20:00"
    }
  ],
  "message": "success"
}
```

### 发表评论

```http
POST /api/discussions/{id}/comments
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "content": "建议先看官方教程。"
}
```

`content` 必填且不超过 1000 字符。评论成功后给文章作者写入一条站内通知（`type` 为 `discussion`，
`link` 为 `/discussions/{id}`）；评论者就是作者本人时不发通知。文章不存在返回 `404`，内容非法返回 `400`。

### 删除评论

```http
DELETE /api/discussions/{postId}/comments/{commentId}
Authorization: Bearer <token>
```

仅评论作者本人或管理员可以删除，否则返回 `403`；评论不存在返回 `404`。

## 学习小组接口

登录后即可创建小组或用邀请码加入；一个人可以加入或创建多个小组。小组的成员、消息与学习任务**仅成员可见**，
发布学习任务（`tasks`）、移除组员与修改小组设置仅限组长，组长退出即解散小组（成员与消息级联删除）。

组长可以控制两个开关：

| 开关 | 字段 | 含义 |
| --- | --- | --- |
| 公开可见 | `publicVisible` | 小组出现在 `GET /api/groups/discover`，可被搜索与申请加入；详情仍仅成员可见 |
| 加入审核 | `joinApproval` | 邀请码加入与公开申请都先落一条待审核申请，组长同意后才入组 |

### 查询我的小组

```http
GET /api/groups
Authorization: Bearer <token>
```

```json
{
  "code": 200,
  "data": [
    {
      "id": 7,
      "name": "四级冲刺小分队",
      "ownerId": 1,
      "ownerName": "tick",
      "inviteCode": "AB23CD45",
      "memberCount": 3,
      "role": "owner",
      "publicVisible": true,
      "joinApproval": false,
      "createdAt": "2026-10-14T20:00:00"
    }
  ],
  "message": "success"
}
```

`role` 为当前用户在该小组的身份：`owner` / `member`，按小组创建时间倒序。

### 查询首页小组概览

```http
GET /api/groups/overview
Authorization: Bearer <token>
```

一次返回当前用户的小组卡片、跨小组待办和汇总，不包含其他成员的完整进度矩阵：

```json
{
  "code": 200,
  "data": {
    "groups": [
      {
        "id": 7, "name": "四级冲刺小分队", "ownerId": 1, "ownerName": "tick",
        "inviteCode": "AB23CD45", "memberCount": 3, "role": "owner",
        "createdAt": "2026-10-14T20:00:00",
        "ongoingTasks": 1, "overdueTasks": 0, "completedTasks": 2
      }
    ],
    "todos": [
      {
        "key": "7-12-32", "groupId": 7, "groupName": "四级冲刺小分队",
        "taskId": 12, "taskTitle": "本周学习任务", "itemId": 32,
        "itemTitle": "在群里打卡汇报", "dueAt": "2026-11-30T23:59:00"
      }
    ],
    "totalOngoing": 1,
    "totalOverdue": 0,
    "totalCompleted": 2
  },
  "message": "success"
}
```

待办按截止时间升序排列，无截止时间的排在后面；成员在任务发布后加入时，不承担该任务。

### 创建小组

```http
POST /api/groups
Authorization: Bearer <token>
Content-Type: application/json

{ "name": "四级冲刺小分队", "publicVisible": false, "joinApproval": false }
```

创建者成为组长，服务端生成 8 位不重复邀请码并返回同上结构。名称为空或超过 50 字返回 `400`。
`publicVisible` / `joinApproval` 省略时按 `false` 处理。

### 通过邀请码加入小组

```http
POST /api/groups/join
Authorization: Bearer <token>
Content-Type: application/json

{ "inviteCode": "AB23CD45" }
```

```json
{
  "code": 200,
  "data": { "status": "joined", "group": { "id": 7, "name": "四级冲刺小分队", "role": "member" } },
  "message": "success"
}
```

`status = joined` 表示已入组；小组开启了加入审核时返回 `status = pending`（此时 `group.role` 为空），
组长同意后才会入组。邀请码无效返回 `400`「邀请码无效」，已在组内返回 `400`「你已经在该小组中」，
已有待审核申请返回 `400`「你的入组申请正在等待组长审核」。

### 查询公开小组

```http
GET /api/groups/discover?keyword=四级
Authorization: Bearer <token>
```

返回开启了公开可见的小组（按创建时间倒序，最多 100 个），`keyword` 按名称模糊匹配。不含邀请码：

```json
{
  "code": 200,
  "data": [
    {
      "id": 7, "name": "四级冲刺小分队", "ownerId": 1, "ownerName": "tick",
      "memberCount": 3, "joinApproval": true, "createdAt": "2026-10-14T20:00:00",
      "joined": false, "pending": true
    }
  ],
  "message": "success"
}
```

`joined` / `pending` 表示当前用户是否已在组内、是否有待审核申请。

### 申请加入公开小组

```http
POST /api/groups/{id}/apply
Authorization: Bearer <token>
```

返回结构与邀请码加入一致：未开启审核时 `status = joined`，开启时 `status = pending`。
小组不存在或未公开返回 `404`。

### 查询小组详情

```http
GET /api/groups/{id}
Authorization: Bearer <token>
```

返回小组概要与右侧组员列表：

```json
{
  "code": 200,
  "data": {
    "group": { "id": 7, "name": "四级冲刺小分队", "ownerName": "tick", "inviteCode": "AB23CD45", "role": "owner" },
    "members": [
      { "accountId": 1, "username": "tick", "role": "owner", "joinedAt": "2026-10-14T20:00:00" },
      { "accountId": 5, "username": "alice", "role": "member", "joinedAt": "2026-10-14T20:05:00" }
    ]
  },
  "message": "success"
}
```

非成员或小组不存在返回 `404`。

### 查询小组消息

```http
GET /api/groups/{id}/messages
Authorization: Bearer <token>
```

返回最近 200 条，按时间正序。`type` 为 `text`（普通消息）或 `task`（组长发布的学习任务，带 `title`）：

```json
{
  "code": 200,
  "data": [
    { "id": 12, "accountId": 1, "username": "tick", "role": "owner", "type": "task", "title": "本周背完 List 1-3", "content": "周五前打卡", "createdAt": "2026-10-14T20:10:00" },
    { "id": 13, "accountId": 5, "username": "alice", "role": "member", "type": "text", "title": null, "content": "收到！", "createdAt": "2026-10-14T20:11:00" }
  ],
  "message": "success"
}
```

### 发布普通消息

```http
POST /api/groups/{id}/messages
Authorization: Bearer <token>
Content-Type: application/json

{ "content": "收到！" }
```

组长组员均可发布，内容为空或超过 2000 字返回 `400`，非成员返回 `404`。

### 发布学习任务

```http
POST /api/groups/{id}/tasks
Authorization: Bearer <token>
Content-Type: application/json

{
  "title": "本周背完 List 1-3",
  "content": "周五前完成单词测试",
  "dueAt": "2026-11-30T23:59:00",
  "items": [
    { "type": "course", "refId": 2 },
    { "type": "resource", "refId": 5 },
    { "type": "text", "title": "在群里打卡汇报" },
    { "type": "word_test", "source": "cet4", "passScore": 60, "title": "四级核心词测试" },
    { "type": "question_set", "refId": 3, "passScore": 80, "title": "语法专项测试" }
  ]
}
```

仅组长可发布，非组长返回 `403`；标题为空或超过 100 字、内容为空或超过 2000 字返回 `400`。
`dueAt` 可选，不得早于当前时间；旧任务没有截止时间。`items` 为可选的任务绑定项（最多 20 个），类型与完成判定：

| `type` | 含义 | 完成判定 |
| --- | --- | --- |
| `course` | 绑定课程（`refId` 为课程 id，标题自动取课程名） | 学完该课程全部章节，系统自动判定 |
| `resource` | 绑定资源（`refId` 为资源 id，标题自动取资源名） | 任务发布后访问（下载）过该资源，系统自动判定 |
| `member_visit` | 组员必须访问小组（`title` 必填说明） | 任务发布后访问过小组详情页，系统自动判定 |
| `text` | 纯文本事项（`title` 必填说明） | 组员手动标记完成 |
| `word_test` | 绑定 CET-4 / CET-6 单词测试（`source` 为 `cet4` / `cet6`） | 任务发布后的对应词表测试成绩达到 `passScore` |
| `question_set` | 绑定题集（`refId` 为题集 id） | 任务发布后的该题集测试成绩达到 `passScore` |

课程、资源或题集 id 不存在返回 `400`；member_visit/text 缺少说明文字返回 `400`。
两种测试项的 `passScore` 必填且必须为 0–100 的整数。无任务项的任务不会结算完成或发放积分；成员加入前发布的任务不进入其待办范围。
新建任务表单不再提供 `member_visit`；接口保留该类型用于读取和判定历史任务。

### 查询小组任务列表（含完成进度）

```http
GET /api/groups/{id}/tasks
Authorization: Bearer <token>
```

返回小组全部学习任务（按发布时间正序），每项任务含绑定项、当前用户完成状态与全组总进度：

```json
{
  "code": 200,
  "data": [
    {
      "id": 12,
      "title": "本周背完 List 1-3",
      "content": "周五前完成单词测试",
      "dueAt": "2026-11-30T23:59:00",
      "accountId": 1,
      "username": "tick",
      "createdAt": "2026-10-14T20:10:00",
      "items": [
        { "id": 31, "type": "course", "refId": 2, "title": "四级核心词汇", "myCompleted": false, "myCompletedAt": null, "completedCount": 1 },
        { "id": 32, "type": "text", "refId": null, "title": "在群里打卡汇报", "myCompleted": true, "myCompletedAt": "2026-10-15T09:20:00", "completedCount": 2 }
      ],
      "memberCount": 3,
      "myCompleted": 1,
      "totalItems": 2,
      "totalCompletions": 3,
      "progressPercent": 50,
      "myFinished": false,
      "myFinishedAt": null,
      "lateCompleted": false
    }
  ],
  "message": "success"
}
```

`progressPercent` = 全部成员完成项次合计 /（任务项数 × 成员数），无绑定项时为 `null`。
`myCompleted` / `myCompletedAt` 为当前用户的完成状态，`completedCount` 为全组已完成该项的人数。
`myFinished` / `myFinishedAt` 表示当前用户是否已完成整个任务及完成时间，`lateCompleted` 表示是否逾期完成。任务查询保持只读，积分与通知由学习写入事件在事务提交后结算。
非成员返回 `404`。

### 标记任务项完成（纯文本）

```http
POST /api/groups/{id}/tasks/{taskId}/items/{itemId}/complete
Authorization: Bearer <token>
```

组员手动标记 `text` 类型任务项完成，幂等；成功后返回该任务的最新进度（结构同上）。
对 course / resource / member_visit / word_test / question_set 类型调用返回 `400`「该任务项由系统自动判定完成，无需手动标记」。

### 查询任务完成矩阵（组长）

```http
GET /api/groups/{id}/tasks/{taskId}/progress
Authorization: Bearer <token>
```

仅组长可调用，非组长返回 `403`。返回任务项 × 成员的完成矩阵：

```json
{
  "code": 200,
  "data": {
    "taskId": 12,
    "title": "本周背完 List 1-3",
    "items": [
      { "id": 31, "type": "course", "refId": 2, "title": "四级核心词汇", "completedCount": 1 }
    ],
    "members": [
      {
        "accountId": 5,
        "username": "alice",
        "role": "member",
        "completedItems": 1,
        "totalItems": 1,
        "percent": 100,
        "itemStatuses": [
          { "itemId": 31, "completed": true, "completedAt": "2026-10-15T08:00:00" }
        ]
      }
    ]
  },
  "message": "success"
}
```

### 查询小组成员详情

```http
GET /api/groups/{id}/members/{memberId}
Authorization: Bearer <token>
```

返回成员基本信息与其在各学习任务上的完成进度（`tasks` 中 `items` 的 `myCompleted` 表示该成员是否完成该项）。
仅小组成员可见，非成员或目标不在小组中返回 `404`：

```json
{
  "code": 200,
  "data": {
    "accountId": 5,
    "username": "alice",
    "email": "alice@example.com",
    "bio": "",
    "role": "member",
    "joinedAt": "2026-10-14T20:05:00",
    "tasks": [
      {
        "taskId": 12,
        "title": "本周背完 List 1-3",
        "createdAt": "2026-10-14T20:10:00",
        "completedItems": 1,
        "totalItems": 2,
        "percent": 50,
        "items": [
          { "id": 31, "type": "course", "refId": 2, "title": "四级核心词汇", "myCompleted": false, "myCompletedAt": null },
          { "id": 32, "type": "text", "refId": null, "title": "在群里打卡汇报", "myCompleted": true, "myCompletedAt": "2026-10-15T09:20:00" }
        ]
      }
    ]
  },
  "message": "success"
}
```

### 退出 / 解散小组

```http
POST /api/groups/{id}/leave
Authorization: Bearer <token>
```

普通成员退出；组长调用即解散小组（成员与消息级联删除）。非成员返回 `404`。

### 移除组员

```http
DELETE /api/groups/{id}/members/{memberId}
Authorization: Bearer <token>
```

小组不存在或当前用户不是成员返回 `404`，非组长返回 `403`，目标不在组内返回 `404`，移除自己返回 `400`。

### 修改小组设置

```http
PUT /api/groups/{id}/settings
Authorization: Bearer <token>
Content-Type: application/json

{ "publicVisible": true, "joinApproval": true }
```

两个字段都必须显式给出，缺一返回 `400`。仅组长可调用：非成员返回 `404`，非组长返回 `403`。
返回更新后的小组概要。关闭加入审核不会影响已有的待审核申请，组长仍可继续审批。

### 入组申请审批

```http
GET /api/groups/{id}/join-requests
Authorization: Bearer <token>
```

```json
{
  "code": 200,
  "data": [
    { "id": 5, "accountId": 9, "username": "alice", "avatar": null, "createdAt": "2026-12-04T10:00:00" }
  ],
  "message": "success"
}
```

仅组长可调用，返回该组待处理的申请（按申请时间正序）。

```http
POST /api/groups/{id}/join-requests/{requestId}/approve
POST /api/groups/{id}/join-requests/{requestId}/reject
Authorization: Bearer <token>
```

同意时写入成员表并通知申请人；拒绝时只更新申请状态并通知申请人。
申请不存在、已处理或不属于该小组返回 `404`；非成员返回 `404`，非组长返回 `403`。
申请人被拒绝或退组后可以重新申请，同一小组的申请记录会被重置为 `pending`。

## 排行榜接口

登录后即可查看，所有维度都是**累计口径（总榜）**：

| 维度 `metric` | 名称 | 数据来源 | `value` 单位 |
| --- | --- | --- | --- |
| `points` | 积分 | `db_account_points.total_points` | 分 |
| `study` | 学习时长 | `db_course_study_log.duration_seconds` 按用户求和 | **秒** |
| `check-in` | 签到天数 | `db_check_in` 记录数 | 天 |

> 积分账本只保存累计值、没有流水时间字段，所以积分无法按周/月统计；学习时长、签到、
> 完成课程、测试成绩虽然有时间字段，但当前统一按总榜口径返回，避免各维度时间范围不一致。

### 查询可选维度

```http
GET /api/leaderboard/metrics
Authorization: Bearer <token>
```

前端据此渲染切换标签，维度写在后端，新增维度不需要改前端：

```json
{
  "code": 200,
  "data": [
    { "code": "points", "label": "积分", "unit": "分" },
    { "code": "study", "label": "学习时长", "unit": "秒" },
    { "code": "check-in", "label": "签到天数", "unit": "天" }
  ],
  "message": "success"
}
```

### 查询排行榜

```http
GET /api/leaderboard?metric=points&limit=20
Authorization: Bearer <token>
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `metric` | 否 | 维度，缺省 `points`；不支持的取值返回 `400` |
| `limit` | 否 | 榜单条数，缺省 `20`，上限 `100`（超出按 100 截断，小于 1 按缺省处理） |

```json
{
  "code": 200,
  "data": {
    "metric": "points",
    "metricLabel": "积分",
    "unit": "分",
    "limit": 20,
    "rankedUsers": 2,
    "entries": [
      { "rank": 1, "accountId": 1, "username": "test", "value": 16, "rankedUsers": 2 },
      { "rank": 2, "accountId": 21, "username": "alice", "value": 9, "rankedUsers": 2 }
    ],
    "me": { "rank": 2, "accountId": 21, "username": "alice", "value": 9, "rankedUsers": 2 }
  },
  "message": "success"
}
```

说明：

- `entries` 是前 `limit` 名，按名次升序；并列时按 `accountId` 升序错开，所以名次不会重复
- `me` 是**当前用户自己的那一行**，即使排在 `limit` 之外也会返回（一次查询同时取回），
  前端因此能显示「我的排名」而不用额外请求
- 当前用户在该维度还没有任何记录时 `me` 为 `null`；`rankedUsers` 是参与该维度排名的总人数
- `study` 维度的 `value` 是秒，由前端格式化成「x 分钟 / x 小时 y 分钟」

### 查询小组排行榜

```http
GET /api/groups/{groupId}/leaderboard?metric=points&limit=20
Authorization: Bearer <token>
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `groupId` | 是 | 小组 ID |
| `metric` | 否 | 维度，缺省 `points`；支持 `points`、`study`、`check-in`、`tasks` |
| `limit` | 否 | 榜单条数，缺省 `20`，上限 `100` |

返回结构与全站排行榜一致，但 `entries`、`rankedUsers` 和 `me` 只统计该小组成员。
`tasks` 维度按任务完成台账统计完成任务数，单位为 `个`，仅小组榜提供。
小组不存在或当前用户不是成员返回 `404`。

## 管理员接口

以下接口要求当前用户具有 `admin` 角色，否则返回 `403`。

### 查询所有用户

```http
GET /api/admin/users
Authorization: Bearer <admin-token>
```

### 修改用户角色

```http
PUT /api/admin/users/{id}/role
Authorization: Bearer <admin-token>
Content-Type: application/json
```

请求体：

```json
{
  "role": "user"
}
```

角色支持 `user` 和 `admin`。管理员不能移除自己的管理员权限。

### 删除用户

```http
DELETE /api/admin/users/{id}
Authorization: Bearer <admin-token>
```

管理员不能删除当前登录账号。

### 重置用户密码

```http
PUT /api/admin/users/{id}/password
Authorization: Bearer <admin-token>
```

服务端按当前密码强度策略生成随机密码并加密保存，明文只在本次响应中返回一次：

```json
{
  "code": 200,
  "data": {
    "username": "alice",
    "password": "oRewHa2YvHg7K"
  },
  "message": "success"
}
```

生成字符集剔除了 `I/O/l/0/1` 等易混淆字符；长度由 `learning.password.policy.generated-length` 决定（默认 12）。
用户不存在返回 `404`。

### 批量创建账号

```http
POST /api/admin/users/batch
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "accounts": [
    { "username": "alice", "email": "alice@example.com", "password": "Str0ng!Pass1" },
    { "username": "bob", "email": "bob@example.com", "password": "123456" }
  ]
}
```

逐条创建，单条失败不影响其他条目。密码同样受「密码强度策略」约束，不合规的条目会出现在 `errors` 中：

```json
{
  "code": 200,
  "data": {
    "createdCount": 1,
    "failedCount": 1,
    "errors": [
      { "index": 1, "message": "长度需在 8 到 32 个字符之间；至少包含一个大写字母；…；不能是常见弱密码" }
    ]
  },
  "message": "success"
}
```

### 发送通知

```http
POST /api/admin/notifications
Authorization: Bearer <admin-token>
Content-Type: application/json
```

发送给全体用户：

```json
{
  "title": "系统通知",
  "content": "平台将于今晚进行维护。",
  "type": "system",
  "targetType": "all"
}
```

按角色发送：

```json
{
  "title": "管理员通知",
  "content": "请查看最新管理安排。",
  "type": "system",
  "targetType": "role",
  "targetRole": "admin"
}
```

发送给指定用户：

```json
{
  "title": "学习提醒",
  "content": "请完成本周学习任务。",
  "type": "system",
  "targetType": "users",
  "userIds": [2, 5, 8]
}
```

`targetType` 支持：

- `all`：全体用户
- `role`：指定角色用户
- `users`：指定用户 ID

成功响应：

```json
{
  "code": 200,
  "data": {
    "sentCount": 3
  },
  "message": "success"
}
```

### 新增测试类型

```http
POST /api/admin/test-types
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "code": "knowledge-basic",
  "name": "计算机基础",
  "description": "计算机基础知识测试，包含单选、多选与填空三种题型。"
}
```

`code` 只能包含字母、数字、下划线和短横线，长度 1 到 50，且全局唯一；`name` 必填且不超过 100 个字符；
`description` 可选，不超过 255 个字符。编码重复或参数非法时返回 `400`。

### 修改测试类型

```http
PUT /api/admin/test-types/{id}
Authorization: Bearer <admin-token>
Content-Type: application/json
```

请求体与新增一致，校验规则相同（`code` 唯一性检查会排除自身）。类型不存在返回 `400`。

### 删除测试类型

```http
DELETE /api/admin/test-types/{id}
Authorization: Bearer <admin-token>
```

类型下仍有题目，或已有知识测试记录引用该类型时返回 `400` 并给出提示，否则删除成功。

### 新增题目

```http
POST /api/admin/test-questions
Authorization: Bearer <admin-token>
Content-Type: application/json
```

单选题：

```json
{
  "typeId": 1,
  "kind": "single",
  "content": {
    "stem": "HTTP 协议默认使用的端口号是？",
    "options": [
      { "key": "A", "text": "21" },
      { "key": "B", "text": "80" },
      { "key": "C", "text": "443" }
    ],
    "answer": ["B"],
    "analysis": "HTTP 默认端口为 80，HTTPS 默认端口为 443。"
  }
}
```

多选题的 `answer` 至少 2 项：

```json
{
  "typeId": 1,
  "kind": "multiple",
  "content": {
    "stem": "下列哪些属于关系型数据库？",
    "options": [
      { "key": "A", "text": "MySQL" },
      { "key": "B", "text": "Redis" },
      { "key": "C", "text": "MariaDB" }
    ],
    "answer": ["A", "C"]
  }
}
```

填空题不传 `options`，`answer` 按空格顺序每空一项：

```json
{
  "typeId": 1,
  "kind": "blank",
  "content": {
    "stem": "Java 中用于声明常量的关键字是 ____，可变字符串类是 ____。",
    "answer": ["final", "StringBuilder"]
  }
}
```

服务端校验规则：题干不能为空；选择题至少 2 个选项、选项标识不能重复、答案必须是已有选项标识；
单选恰好 1 个答案，多选至少 2 个答案；填空题不能带选项且答案不能为空。任一不满足返回 `400`，
`typeId` 不存在同样返回 `400`。创建成功后返回该题目的完整数据（结构与查询接口一致）。

### 修改题目

```http
PUT /api/admin/test-questions/{id}
Authorization: Bearer <admin-token>
Content-Type: application/json
```

请求体与新增题目一致（`typeId` 必填，可借此转移题目所属类型），校验规则相同。
题目不存在返回 `400`，成功后返回更新后的题目数据。

### 删除题目

```http
DELETE /api/admin/test-questions/{id}
Authorization: Bearer <admin-token>
```

题目被题集引用时返回 `400` 并提示先在题集中移除，否则删除成功。

### 新增题集

```http
POST /api/admin/question-sets
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "title": "第一章练习",
  "description": "HTTP 与数据库基础题。",
  "questionIds": [1, 2, 3]
}
```

`title` 必填且不超过 100 个字符；`description` 可选，不超过 255 个字符；`questionIds` 为题目 id 列表，
可空（先建空题集再补题），重复 id 会自动去重，包含不存在的题目返回 `400`。
创建成功后返回题集数据（结构同「查询全部题集」）。

### 修改题集

```http
PUT /api/admin/question-sets/{id}
Authorization: Bearer <admin-token>
Content-Type: application/json
```

请求体与新增题集一致；`questionIds` 为该题集完整的题目列表，**全量覆盖**现有题目及顺序。
校验规则同新增。题集不存在返回 `400`。

### 删除题集

```http
DELETE /api/admin/question-sets/{id}
Authorization: Bearer <admin-token>
```

删除题集及其题目关联（不影响题目本身）。题集不存在返回 `400`。


## 管理端 AI 辅助接口

以下接口挂在 `/api/admin/ai` 下，仅 `admin` 角色可访问。所有接口**只返回草稿**，不会直接写入题库、课程或通知表，也不触发积分与小组结算；需要管理员核对后通过既有保存/发送接口落库。模型接入默认关闭，未启用时返回业务码 `503`。

通用约束：

- 每个管理员按账号限流：出题接口 10 次 / 60 秒，章节摘要与通知文案各 20 次 / 60 秒；超出返回 `429`。
- 调用会写入审计日志（`ADMIN_AI_GENERATE_QUESTIONS` / `ADMIN_AI_CHAPTER_SUMMARY` / `ADMIN_AI_NOTIFICATION_DRAFT`），只记录操作者与结果，不记录题目正文。
- 参考材料、章节正文等输入在提示词中被明确限定为知识材料，模型输出仍需服务端结构校验。

### AI 生成题目草稿

```http
POST /api/admin/ai/questions/generate
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "kind": "single",
  "material": "HTTP 协议基础：默认端口、请求方法、状态码",
  "count": 3
}
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `kind` | 是 | 题型：`single` / `multiple` / `blank` |
| `material` | 是 | 出题主题或参考材料，2 到 6000 个字符 |
| `count` | 否 | 生成数量，1 到 10，默认 1 |

响应 `data` 为题目草稿数组，结构与题库接口的 `content` 完全一致，且已通过服务端题型校验（单选恰好 1 个答案、多选至少 2 个答案、填空无选项等）；未通过校验或重复的草稿会被丢弃，若全部不可用则返回 `503`：

```json
{
  "code": 200,
  "data": [
    {
      "kind": "single",
      "content": {
        "stem": "HTTP 协议默认使用的端口号是？",
        "options": [
          { "key": "A", "text": "21" },
          { "key": "B", "text": "80" }
        ],
        "answer": ["B"],
        "analysis": "HTTP 默认端口为 80，HTTPS 默认端口为 443。"
      }
    }
  ],
  "message": "success"
}
```

### AI 生成章节摘要

```http
POST /api/admin/ai/courses/chapter-summary
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "title": "HTTP 基础",
  "content": "章节正文 Markdown 内容……"
}
```

`title` 可选，不超过 150 个字符；`content` 必填，10 到 6000 个字符。响应 `data.summary` 为 Markdown 文本，包含“本章摘要 / 学习目标 / 核心知识点 / 复习建议”四个三级标题，供管理员确认后追加到章节正文：

```json
{
  "code": 200,
  "data": {
    "summary": "### 本章摘要\n本章介绍 HTTP 协议的基本概念……"
  },
  "message": "success"
}
```

### AI 生成通知文案

```http
POST /api/admin/ai/notifications/draft
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "purpose": "提醒全体用户本周五晚系统维护，期间暂停服务 2 小时",
  "audience": "全体用户"
}
```

`purpose` 必填，2 到 1000 个字符；`audience` 可选，不超过 100 个字符。响应 `data` 为标题与正文草稿（标题最多 80 个字符、正文最多 500 个字符，超出会被截断，需管理员确认后调用发送通知接口）：

```json
{
  "code": 200,
  "data": {
    "title": "系统维护通知",
    "content": "各位用户，平台将于本周五晚进行系统维护，期间暂停服务 2 小时，请提前安排学习时间。"
  },
  "message": "success"
}
```

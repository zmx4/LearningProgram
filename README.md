# LearningProgram

一个以学习小组共学为主线的 Spring Boot + Vue 在线学习平台：组长发布任务，成员通过课程、资源、单词测试和知识测试推进学习，进度、积分、组内排行与通知回流到小组；同时提供账号认证、讨论区、签到、学习资源和管理员后台等功能。

> 当前项目仍处于开发阶段，功能和接口会持续完善。

## 功能概览

### 账号与鉴权

- 用户注册、用户名或邮箱登录、“记住我”登录状态
- JWT 无状态认证及过期处理，Redis JWT 黑名单
- 找回密码、个人资料管理
- 前端路由鉴权，Vue i18n 中文语言包

### 小组共学主线

- 首页“我的小组”集中展示进行中、逾期和已完成任务，以及跨小组今日待办
- 组长发布带截止时间的任务，可绑定课程、资源、CET-4 / CET-6 单词测试或题集知识测试
- 学习写入事件在事务提交后结算，完成台账唯一键保证积分与通知只发放一次
- 小组任务进度、组内任务榜和真实通知未读数形成反馈闭环

### 学习与互动

- 课程与章节浏览、课程学习进度记录
- CET-4 / CET-6 单词库与单词测试
- 知识测试、题型与题库管理
- 每日单词、词典查询
- 学习资源管理（文件可存本地磁盘，也可切到对象存储）
- 讨论区发帖、评论
- 签到记录、积分体系与全站排行榜
- 用户通知与已读状态

### 管理后台

- 用户管理、定向通知
- 课程、章节、题库、题集管理
- 学习资源管理
- 管理端 AI 辅助（可选，默认关闭）：AI 出题草稿、章节摘要、通知文案生成，结果需管理员核对后保存

## 技术栈

### 后端

- Java 21
- Spring Boot 4.1.1
- Spring Security
- MyBatis-Plus
- MySQL
- Redis
- Auth0 `java-jwt`
- Maven

### 前端

- Vue 3
- TypeScript
- Vite
- Vue Router
- Vue i18n
- Element Plus
- Axios
- `@vueuse/core`、`markdown-it`
- pnpm 或 npm

## 项目结构

```text
LearningProgram/
├── docs/
│   ├── API.md                    # 接口文档
│   ├── CLASS_DIAGRAM.puml        # 后端类图（PlantUML 源文件，附渲染 PNG）
│   ├── DATABASE.md              # 数据库说明文档
│   ├── DEPLOYMENT.md            # 前端部署与 Nginx 配置文档
│   └── INSTALLATION.md          # 安装与运行文档
├── learning-program-backend/    # Spring Boot 后端
│   └── src/main/java/com/tick/
│       ├── admin/               # 管理端编排（如群发通知）
│       ├── assessment/          # 词库、词典、测试、题库与题集模块
│       ├── config/              # 安全及 Web 配置
│       ├── contracts/           # 跨模块事件契约
│       ├── controller/          # 尚未迁移的 REST 接口
│       ├── course/              # 课程、章节、学习进度与奖励模块
│       ├── discussion/          # 讨论区文章与评论模块
│       ├── entity/              # 旧分层实体、DTO、VO
│       ├── exception/           # 业务语义异常（404 / 409 / 503）
│       ├── filter/              # CORS、JWT 等过滤器
│       ├── group/               # 小组内部事件（小组主体仍在旧分层）
│       ├── identity/            # 账号、认证与资料模块
│       ├── incentive/           # 签到与积分模块
│       ├── mapper/              # 旧分层 MyBatis-Plus Mapper
│       ├── notification/        # 站内通知模块及公开发送接口
│       ├── resource/            # 学习资源与访问流水模块
│       ├── security/            # 密码策略、密码生成等安全组件
│       ├── service/             # 旧分层业务逻辑
│       └── utils/               # JWT 等工具类
├── learning-program-frontend/   # Vue 前端
│   ├── src/components/          # 复用组件
│   ├── src/features/            # 按业务组织的前端模块（notification、course、resource、discussion）
│   ├── src/i18n/                # i18n 配置和语言包
│   ├── src/net/                 # Axios 请求及认证状态处理
│   ├── src/router/              # 前端路由和路由守卫
│   ├── src/utils/               # 前端工具函数
│   └── src/views/               # 页面组件（welcome / page / admin）
├── scripts/                     # 一键安装/启动脚本与建表脚本
│   ├── install.sh               # bash 版安装（Git Bash / WSL / Linux / macOS）
│   ├── install.ps1              # PowerShell 版安装（Windows 原生）
│   ├── start.sh                 # bash 版一键启动（后端 + 前端，Ctrl+C 一起停）
│   ├── start.ps1                # PowerShell 版一键启动（Windows 原生）
│   └── learning.sql             # 整库 DDL（30 张表），安装脚本自动导入
├── LICENSE                     # MIT 开源许可证全文
├── THIRD_PARTY_NOTICES.md      # 第三方依赖许可声明
└── README.md
```

## 快速开始

一键安装脚本会检查环境、收集数据库连接信息（未通过环境变量指定时会逐个提示手动输入）、
生成 `.env` 配置、建库并导入 `scripts/learning.sql`（整库 DDL，30 张表），最后打包后端与构建前端：

```bash
# Git Bash / WSL / Linux / macOS
bash scripts/install.sh
```

```powershell
# Windows PowerShell
powershell -ExecutionPolicy Bypass -File scripts\install.ps1
```

已用环境变量注入连接信息时脚本不会再提问：

```bash
MYSQL_USERNAME=root MYSQL_PASSWORD=secret bash scripts/install.sh -y
```

安装完成后，可以用一键启动脚本同时拉起后端与前端（前台运行，Ctrl+C 一起停止）：

```bash
# Git Bash / WSL / Linux / macOS
bash scripts/start.sh             # 后端 + 前端
bash scripts/start.sh --backend   # 只启动后端
bash scripts/start.sh --frontend  # 只启动前端
bash scripts/start.sh --ssr       # 前端以 SSR 模式启动
```

```powershell
# Windows PowerShell
powershell -ExecutionPolicy Bypass -File scripts\start.ps1
```

完整参数说明与手工安装步骤见 [安装与运行](./docs/INSTALLATION.md)。

## 文档

- [安装与运行](./docs/INSTALLATION.md)：一键安装脚本、环境要求、数据库、配置、启动和构建命令。
- [数据库说明](./docs/DATABASE.md)：表结构、表间关系、积分与级联删除约定和建表脚本。
- [接口文档](./docs/API.md)：认证、个人资料、课程、测试、讨论、排行榜、通知、资源和管理员接口。
- [后端维护指南](./docs/BACKEND.md)：后端分层、认证上下文、小组任务结算及扩展和测试约定。
- [模块化方案](./docs/MODULARIZATION.md) 说明业务边界、数据归属、已迁移模块与分批验收计划。
- [部署文档](./docs/DEPLOYMENT.md)：前端构建产物托管与 Nginx 反向代理配置。
- [后端类图](./docs/CLASS_DIAGRAM.puml)：controller / service / mapper / entity 分层与领域实体关系（[渲染 PNG](./docs/CLASS_DIAGRAM.png)）。
- [第三方组件许可声明](./THIRD_PARTY_NOTICES.md)：前后端依赖许可证清单、需特别注意的条款与分发核对清单。

## 开发约定

- 后端接口统一使用 `/api` 前缀。
- 需要登录的后端请求必须经过 JWT 过滤器校验。
- 管理员接口由 Spring Security 强制校验 `admin` 角色。
- 前端认证信息保存在 `localStorage` 或 `sessionStorage` 的 `authorize` 项中。
- 前端统一请求同源相对路径 `/api`，开发时由 Vite 代理转发到后端，地址在 `learning-program-frontend/.env.local` 中配置。
- 修改后端端口、数据库或 Redis 配置后，请同步检查前端 `VITE_DEV_API_TARGET` 和跨域配置。

## 参考资料

- [SpringBoot-Vue-Template-Jwt](https://github.com/itbaima-study/SpringBoot-Vue-Template-Jwt)
- [Spring Boot Documentation](https://docs.spring.io/spring-boot/)
- [Vue.js Documentation](https://cn.vuejs.org/)
- [Vue I18n Documentation](https://vue-i18n.intlify.dev/)
- [Element Plus Documentation](https://element-plus.org/)

## 许可证

本项目采用 [MIT License](./LICENSE) 开源（SPDX: `MIT`）。

> Copyright (c) 2026 Tick Zhong

你可以自由使用、复制、修改、合并、发布、分发、再授权和销售本软件的副本，唯一条件是**在软件的所有副本或实质性部分中保留上述版权声明和许可声明**。软件按“原样”提供，不附带任何明示或暗示的担保，作者不承担由此产生的任何责任。

完整条款见仓库根目录的 [LICENSE](./LICENSE)。项目引用的第三方依赖（Spring Boot、Vue、Element Plus、MyBatis-Plus 等）各自遵循其原有许可证，清单、特殊条款与分发核对事项见 [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)；使用、分发时请一并遵守。

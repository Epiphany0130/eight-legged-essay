# 八股文刷题平台（Eight-Legged Essay）设计文档

- **日期**：2026-12-07
- **状态**：待用户最终确认（已完成 Builder Check 并补充决策）
- **仓库**：`https://github.com/Epiphany0130/eight-legged-essay.git`

---

## 1. 背景与意图（Intent & Why）

用户正在准备 Java 后端实习面试，手头已有两份「小林 coding」整理的 PDF 八股文题库（`Java 面试题.pdf` 296 页、`MySQL+Redis 面试题.pdf` 162 页）。单纯通读数百页 PDF 容易走神、缺乏主动回忆，也无法训练面试时的**口头表达**。

本平台旨在把静态八股文 PDF 转化为可交互、可追踪的主动刷题与教学工具：
1. 通过**顺序/随机抽题 + 语音口述回答 + AI 点评**，模拟真实面试问答，暴露知识盲区和表达漏洞；
2. 支持**直接查看参考答案**，满足快速背诵和查漏补缺；
3. 支持**AI 多轮对话引导教学**，把没懂的题一步步拆解讲透；
4. 支持**多用户注册、个人掌握度标记、管理员端上传解析新 PDF**，既满足个人持续扩充题库，也能分享给同学使用；
5. 后端采用 **Java 21 + Spring Boot 3**，与用户的 Java 后端实习方向一致，既方便维护也可作为实际项目作品。

---

## 2. 目标、非目标与反目标（Goals, Non-Goals, Anti-Goals）

### Goals（必须达成）
- **前后端分离架构**：单仓库 Monorepo（`frontend/` + `backend/` + `deploy/`），移动端响应式适配良好。
- **多用户与双端权限**：支持用户注册/登录（JWT），区分普通用户（`USER`）和管理员（`ADMIN`），各用户独立保存刷题进度、掌握度与历史记录。
- **管理员端 PDF 上传与自动解析（含图文提取）**：
  - 支持上传 Typora 导出的面试题 PDF（最大支持 100MB），异步任务解析防超时与 OOM；
  - 后端自动解析出分类、题目、参考答案（含 Unicode NFKC 规范化修复康熙部首字符）以及**内嵌配图**，按原文位置以 Markdown 图片语法插入答案中；
  - 返回结构化预览列表，管理员可微调/删改后再确认入库；丢弃草稿或删除题目时自动清理关联孤儿图片；
  - 平台部署后通过同一导入链路直接导入用户提供的两份小林 PDF 题库（原始大体积 PDF 不提交至 GitHub）；
  - 支持管理员对分类和题目的基础增删改查。
- **用户端三大核心学习模式**：
  1. **抽题语音自测 + AI 分析**：按分类与掌握度筛选，支持顺序或随机抽题；支持浏览器语音转文字（默认，零额外语音费用）与直接打字输入，界面温和提示优先语音口述以模拟面试；提交后调用小米 MiMo API 结合参考答案给出结构化点评与表达调整建议。
  2. **直接学习**：清晰渲染题目对应的参考答案（Markdown + 代码高亮），随时切换掌握度标记。
  3. **AI 对话引导教学**：选定任意题目进入多轮对话（SSE 流式输出），AI 以苏格拉底式启发提问逐步拆解知识点，并在用户理解后给出精炼总结。
- **掌握度标记与历史**：每道题按用户维度标记 `未刷 / 不会 / 模糊 / 已掌握`，可按掌握度筛选重刷，并可回看历史自测点评与引导对话记录。
- **按量计费成本与公网安全控制**：注册需填写邀请码；小米 MiMo API Key 仅存后端环境变量；精简 Prompt、限制单次参考答案与对话上下文窗口、增加**每用户限流 + 全局每日 AI 调用上限**双重兜底。
- **SDD + TDD + 持续部署**：先定规格再按 TDD 开发（后端 JUnit 5 + MockMvc，前端 Vitest + RTL），代码推送至 GitHub 并部署到指定云服务器（`62.234.18.82`）运行。

### Non-Goals（v1 不做）
- 付费服务端语音识别（MiMo ASR）和语音合成（MiMo TTS）——用户确认浏览器内置语音识别 + 打字即可。
- 扫描版/纯图片 PDF 的 OCR 识别——当前及同类小林题库均为可提取文字的 Typora 导出 PDF。
- 社交功能（排行榜、评论区、答案社区分享、第三方 OAuth 登录）。
- 复杂的间隔重复算法（如 Anki SM-2 自动排期）——v1 通过掌握度标记 + 筛选抽题解决复习需求。

### Anti-Goals（绝对避免）
- 将任何敏感凭据（MiMo API Key、MySQL 密码、服务器 SSH 密码、JWT 密钥）提交到 Git 仓库或暴露在前端代码中。
- 无限制拼接全量历史对话或整篇超长文本导致按量计费 token 暴涨。
- 移动端页面出现代码溢出、按钮难以点击或语音交互完全不可用。

---

## 3. 关键约束与现实条件（Constraints）

1. **数据库与部署环境**：
   - 服务器 IP：`62.234.18.82`，MySQL 已部署在该服务器（账号 `dev`，凭据通过环境变量注入，不入库）。
   - 代码仓库：`https://github.com/Epiphany0130/eight-legged-essay.git`，每次变更需推 Git 并重新部署上线。
2. **AI 接口（按量计费）**：
   - 提供商：小米 MiMo OpenAI 兼容接口（`https://api.xiaomimimo.com/v1`）。
   - Key 通过服务端环境变量 `MIMO_API_KEY` 注入；模型名通过 `MIMO_MODEL` 配置（部署前通过 `/v1/models` 确认可用模型）。
3. **浏览器语音识别（Web Speech API）的 HTTPS 约束**（重要）：
   - 现代浏览器（Chrome / Edge / Safari）仅在 **HTTPS** 或 `localhost` 环境下开放麦克风与 `SpeechRecognition` / `webkitSpeechRecognition` API。
   - 若服务器仅通过裸 IP HTTP（`http://62.234.18.82`）访问，浏览器会拦截麦克风权限；此时前端必须清晰提示并自动降级为打字回答（或由用户后续绑定域名配 HTTPS / 本地访问使用语音）。
4. **PDF 特征**：
   - 现有两份 PDF 分别约 49MB（296 页）和 45MB（162 页），均由 Typora（macOS Quartz PDFContext）导出，文字可直接提取但包含康熙部首兼容字符（如 `⼩林`），必须经 `Normalizer.normalize(text, Normalizer.Form.NFKC)` 规范化。
   - 后端 Spring multipart 上传限制与 Nginx `client_max_body_size` 需放宽至至少 `100M`。

---

## 4. 技术方案对比与选型（Approaches）

在讨论阶段评估了三种可行方案：

| 方案 | 技术栈 | 优势 | 权衡 |
| :--- | :--- | :--- | :--- |
| 方案 A | React + Vite + Node.js/TS (Fastify + Prisma) | 前后端同语言，TDD 最快，服务器内存占用小 | 后端不是 Java，无法与 Java 实习栈复用 |
| **方案 B（已选定）** | **React + Vite (TS) + Spring Boot 3 (Java 21) + MyBatis-Plus + MySQL** | 与用户 Java 后端实习方向完全一致，后续自主维护顺手且可作简历作品；Apache PDFBox + JUnit 5 生态成熟 | 打包与 JVM 内存占用略高于 Node/Python |
| 方案 C | React + Vite + Python FastAPI + PyMuPDF | PyMuPDF 解析大 PDF 体验最好 | 前后端双语言，且与 Java 栈不重合 |

用户最终选定 **方案 B**。

---

## 5. 系统架构与核心设计

### 5.1 仓库结构与部署拓扑（我方提案）

```text
eight-legged-essay/
├── docs/superpowers/specs/       # SDD 设计文档与变更记录
├── frontend/                     # React + TypeScript + Vite + Tailwind CSS
├── backend/                      # Java 21 + Spring Boot 3 + Maven + MyBatis-Plus
└── deploy/                       # Nginx 配置模板、systemd unit、一键部署脚本
```

- **线上拓扑**：Nginx 监听 80（及后续可选 443，部署前确认是否与其他服务共用端口），托管 `frontend/dist` 静态资源与 `/uploads/images/**` 图片静态目录（配置长期浏览器缓存），并将 `/api/**` 反向代理至本地 Spring Boot（`127.0.0.1:8080`）。针对流式对话接口关闭代理缓冲（`proxy_buffering off` / `X-Accel-Buffering: no`）。
- **图片存储方案（我方提案，无需 COS/OSS）**：提取出的 PDF 配图直接存储在服务器本地持久化目录（如 `/var/lib/bagu/uploads/images/{draftId}/...`），由 Nginx 直接静态托管，零额外云费用与密钥维护成本。后端抽象 `ImageStorageService` 接口（v1 使用 `LocalImageStorageService`），后续如需迁移至腾讯云 COS 或阿里云 OSS，只需新增实现类切换即可。
- **数据库**：在服务器 MySQL 中创建独立数据库 `bagu_platform`（字符集 `utf8mb4`），使用 Flyway 管理建表与后续迁移。
- **初始题库交付（我方提案）**：两份共约 94MB 的小林 PDF 不提交至 GitHub，开发期在本地用真实 PDF 验证解析器，部署后直接通过管理员导入链路解析并写入生产 MySQL。

### 5.2 数据模型（核心表设计，我方提案）

1. **`users`**：`id`, `username` (UNIQUE), `password_hash` (BCrypt), `role` (`USER` | `ADMIN`), `created_at`, `updated_at`
   - 启动时读取环境变量 `ADMIN_USERNAME` / `ADMIN_PASSWORD`，若管理员不存在则自动初始化种子管理员账号。
2. **`categories`**：`id`, `name` (UNIQUE), `sort_order`, `created_at`
3. **`questions`**：`id`, `category_id` (FK), `title`, `answer_markdown` (MEDIUMTEXT), `source_file`, `sort_order`, `created_at`, `updated_at`
4. **`user_question_progress`**：`id`, `user_id` (FK), `question_id` (FK), `mastery_status` (`UNPRACTICED` | `UNKNOWN` | `VAGUE` | `MASTERED`), `last_practiced_at`, `updated_at`；唯一索引 `(user_id, question_id)`
5. **`practice_attempts`**：`id`, `user_id`, `question_id`, `user_answer` (TEXT), `input_mode` (`VOICE` | `TEXT`), `ai_score` (INT 0-100), `ai_feedback_json` (JSON/TEXT：包含 `summary`、`coveredPoints`、`missingPoints`、`suggestions`), `created_at`
6. **`tutor_messages`**：`id`, `user_id`, `question_id`, `role` (`USER` | `ASSISTANT`), `content` (TEXT), `created_at`（按 `(user_id, question_id, created_at)` 索引，支持清空重开对话）
7. **`pdf_import_drafts`**：`id` (UUID), `admin_user_id`, `file_name`, `parsed_payload_json` (LONGTEXT), `image_paths_json` (TEXT，记录草稿提取的图片路径用于丢弃时清理), `status` (`PARSING` | `READY` | `FAILED` | `CONFIRMED` | `DISCARDED`), `error_message` (TEXT), `created_at`, `updated_at`

### 5.3 核心接口契约（REST + SSE，我方提案）

统一响应格式：`{ "code": 0, "message": "ok", "data": ... }`，鉴权采用 `Authorization: Bearer <JWT>`。

- **认证模块**
  - `POST /api/auth/register`：注册普通用户（用户名 + 密码 + **邀请码**，邀请码通过服务端环境变量 `REGISTER_INVITE_CODE` 校验）
  - `POST /api/auth/login`：登录返回 JWT 及用户基本信息（含 `role`）
  - `GET /api/auth/me`：获取当前登录用户信息
- **用户端刷题模块（需登录）**
  - `GET /api/categories`：获取分类列表及当前用户在各分类下的掌握统计
  - `GET /api/questions`：分页/筛选题库（支持 `categoryId`、`masteryStatus`、`keyword`）
  - `GET /api/questions/next`：按筛选条件抽取下一题（`mode=SEQUENTIAL|RANDOM`，支持传 `currentQuestionId` 避免顺序重复或随机连续抽到同一题）
  - `GET /api/questions/{id}`：获取题目详情、参考答案及当前用户掌握度
  - `PUT /api/questions/{id}/mastery`：更新当前用户对该题的掌握度标记
  - `POST /api/questions/{id}/evaluate`：提交回答（`answer`, `inputMode`），调用 MiMo 分析并返回结构化点评，落库 `practice_attempts`
  - `GET /api/questions/{id}/attempts`：获取当前用户在该题的历史自测点评记录
  - `GET /api/questions/{id}/tutor/messages`：获取当前用户在该题的 AI 引导对话历史
  - `POST /api/questions/{id}/tutor/chat`：**SSE 流式接口**，发送用户消息（或首轮空消息触发 AI 开场引导），流式返回 AI 回复并持久化
  - `DELETE /api/questions/{id}/tutor/messages`：重置该题的引导对话，重新开始学习
- **管理员端模块（需 `ADMIN` 角色）**
  - `POST /api/admin/pdfs/parse`：`multipart/form-data` 上传 PDF -> 立即创建异步解析任务并返回 `draftId`（`status=PARSING`），防止大文件解析触发 Nginx 超时
  - `GET /api/admin/pdfs/{draftId}`：轮询解析状态；`READY` 时返回解析出的分类/题目/答案（含图片 URL）预览列表；`FAILED` 时返回错误原因
  - `POST /api/admin/pdfs/{draftId}/confirm`：提交管理员确认/微调后的题目列表 -> 批量写入 `categories` 与 `questions`（同名分类复用，同分类同名题目支持跳过或覆盖），自动清理预览阶段被删除题目对应的未引用图片
  - `DELETE /api/admin/pdfs/{draftId}`：丢弃草稿并删除该草稿提取的全部临时图片
  - `GET/POST/PUT/DELETE /api/admin/categories`：分类管理
  - `GET/POST/PUT/DELETE /api/admin/questions`：题目增删改查（删除题目时清理其独占图片）

### 5.4 PDF 自动解析与图文提取策略（Apache PDFBox）

针对 Typora 导出的面试题 PDF（以及同类结构化技术 PDF）：
1. **低内存安全加载**：使用 PDFBox 临时文件缓冲模式加载大 PDF，配合异步解析线程池（并发度限制为 1），避免在小内存 VPS 上触发 OOM；
2. **图文按坐标混排提取**：
   - 继承 `PDFTextStripper` 提取每行文本内容、Y 坐标、主字号（fontSize）与加粗信息；
   - 同步拦截页面内的图片绘制指令（`PDImageXObject`），记录每张图片在当前页的 Y 坐标并过滤掉过小的装饰性图标/二维码，将有效配图压缩保存为 PNG/JPEG 到本地图片目录（通过 `ImageStorageService`）；
   - 在每页内按从上到下的 Y 坐标将文本行与图片占位标记 `![图](/uploads/images/{draftId}/{img}.png)` 合并排序，保证「如下图」的位置与原 PDF 一致；
3. **Unicode 规范化**：全量执行 `NFKC` 规范化，清理页眉/页脚/纯页码行与开篇目录/前言页；
4. **层级识别**：
   - 基于文档字号分布自动识别一级/二级标题（作为分类名，如「Java 基础面试题」「MySQL 索引」）与题目行（如大号/加粗的问句、带 `？`/`?` 或特定标题层级）；
   - 将相邻两道题之间的正文、代码段与图片标记合并为 `answer_markdown`；
   - 若上传的 PDF 无明显字号层级，回退到正则规则（如 `1. ...？`、`Q:`、`### ` 等常见题库格式）；
5. **人工兜底与孤儿清理**：解析结果进入管理员预览页，管理员可编辑标题/答案、删除误识别条目后再确认入库；草稿丢弃或确认时清理未被引用的图片文件。

### 5.5 AI Prompt 与按量计费成本控制

- **自测点评（Evaluate）**：
  - System Prompt 简洁明了，要求严格输出 JSON（`score`, `summary`, `coveredPoints`, `missingPoints`, `suggestions`）；
  - 参考答案超过 3000 字符时做安全截断，防止单次超长输入；`max_tokens` 上限控制在 ~800。
- **引导教学（Tutor）**：
  - System Prompt 设定为「耐心严谨的 Java 面试导师」，每次只推进 1 个小知识点并抛 1 个启发问题，不一次性贴完整答案；
  - 每次请求仅携带系统提示 + 题目与精简参考要点 + 最近 10 条历史消息（滑动窗口），`max_tokens` 上限控制在 ~600。
- **限流与预算兜底（严格隔离，绝不影响非 AI 功能）**：
  - 仅对真正消耗 MiMo Token 的两个接口（`POST /api/questions/{id}/evaluate`、`POST /api/questions/{id}/tutor/chat`）实施双重限流：
    1. **每用户限流**：默认每分钟 10 次、每日 100 次；
    2. **全局每日熔断上限**：默认全站每日最多 500 次 AI 调用（所有阈值均通过环境变量可配）。
  - **优雅降级**：当 AI 额度耗尽、触发限流或 MiMo 服务不可用时，仅提示「今日 AI 模拟额度已用完，可继续直接刷题看解析」，**抽题、直接看参考答案与配图、掌握度标记、历史记录查看、管理员 PDF 解析入库等全部非 AI 功能 100% 正常可用**，零依赖 AI 接口。

### 5.6 前端页面与移动端适配

- **路由划分**：
  - 公共页：`/login`、`/register`
  - 用户端：
    - `/`（**题库刷题页**：左侧可筛选/搜索的题目列表，支持手动点击任意题目或按顺序切题；右侧为当前题目学习区）
    - `/random`（**独立随机抽题页**：可限定抽题范围如分类、掌握度，点击随机抽取一题，沉浸式模拟面试提问）
  - 管理员端（仅 `ADMIN` 可见与进入）：`/admin/import`（PDF 上传 -> 异步解析预览编辑 -> 确认入库）、`/admin/questions`（题库与分类 CRUD）
- **题目展示与交互（防剧透优先）**：
  - 无论是左侧手动选题还是「随机抽题页」抽到的题，**默认都只展示题目本身，隐藏参考解析**；
  - 题目区域提供清晰的掌握度快捷标记（未刷 / 不会 / 模糊 / 已掌握）及三大操作：
    1. **查看解析**（点击后才展开参考答案与内嵌配图，可再次收起，零 AI 消耗）；
    2. **模拟作答 + AI 分析**（醒目的「开始/停止语音回答」按钮，调用浏览器 Web Speech API 实时转写至可编辑文本框，旁附温和提示「建议优先语音口述，更贴近真实面试体验」；不支持语音或非 HTTPS 时自动提示并平滑降级为打字回答；提交后由 MiMo 给出结构化点评与表达建议）；
    3. **AI 引导教学**（围绕当前题开启多轮 SSE 流式苏格拉底式对话，一步步讲透学会）。
  - 随机抽题页额外突出「换一题 / 下一题」与抽题范围筛选（例如专抽「不会 / 模糊」），保持专注无干扰。
- **移动端适配**：窄屏下左侧题目列表收起为顶部抽屉/可滑出列表，底部或顶部提供「题库刷题 / 随机抽题」清晰切换，全宽大号麦克风按钮，代码块与配图自适应防撑破布局。

---

## 6. 开发与测试规范（TDD + SDD）

- **SDD**：所有功能以本设计文档及后续实现计划为准，先明确接口与数据契约再编码。
- **后端 TDD**：
  - 核心领域逻辑（PDF 解析器、抽题筛选器、鉴权与 RBAC、掌握度流转、AI 限流与 Prompt 组装、MiMo 客户端解析）均先写失败测试（JUnit 5 + Mockito + Spring `MockMvc` + H2 MySQL 模式），再写实现直至绿灯。
  - AI 单元测试全部 Mock MiMo HTTP 响应，不消耗真实按量 token。
- **前端 TDD**：
  - 使用 Vitest + React Testing Library 对核心交互（筛选抽题、语音转写与降级提示、点评结果展示、掌握度更新、管理员 PDF 预览编辑提交）先测后写。
- **上线与验证**：每次迭代完成本地全量测试绿灯 -> 提交并 `git push` -> 执行部署脚本发布至 `62.234.18.82` -> 对线上健康检查与核心流程做冒烟验证。

---

## 7. 留给实现者决定的细节（Left to the Builder）

以下工程细节无需再次打扰用户，由实现阶段直接落定：
- 前端 UI 组件细节、配色主题、Markdown 渲染与代码高亮库选型（如 `react-markdown` + `rehype-highlight`）；
- Spring Security 过滤链、JWT 签名库（`jjwt`）、全局异常处理器与字段校验注解；
- MyBatis-Plus 注解与 XML 的具体组织方式、Flyway 初始脚本版本号；
- 通过 MiMo `/v1/models` 实测确认默认 `MIMO_MODEL` 名称；
- 线上端口分配、systemd 服务名及日志轮转配置。

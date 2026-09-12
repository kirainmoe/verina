# Verina Web 控制面板设计

## 目标

为 Verina 增加一个可由用户在设置中启用的局域网 Web 控制面板。控制面板复用 App 的规则数据，支持查看、新建、启停、编辑和删除规则。Web 前端在仓库的 `web/` 目录维护，Android 构建时将其静态产物打包进 APK。

## 范围与约束

- 支持 Android 10（API 29）及以上。
- Web 入口启用后监听所有网络接口。依次尝试端口 `3189、3190、3191……`，选择首个可绑定端口。
- 首版假设局域网可信，不实现登录或令牌认证。设置页必须提示同一网络中的设备可以查看和修改规则。
- Web 服务与现有事件监听服务彼此独立；关闭事件监听不影响已启用的 Web 控制面板。
- Web 前端使用 React、Rsbuild、Tailwind CSS、shadcn/ui 和 TanStack React Router。
- 不改变现有 Room 表结构，避免数据库迁移和既有数据兼容风险。

## Android 架构

### WebControlService

新增独立前台服务 `WebControlService`，负责维持 Web 入口的后台生命周期。设置开关开启时先持久化启用状态，再通过 `ContextCompat.startForegroundService` 启动；关闭时先持久化禁用状态，再停止服务。

服务启动后创建低优先级通知频道，进入前台状态，然后启动 `WebControlServer`。若系统重建服务，服务读取持久化状态：仍启用则重新绑定首个可用端口，否则自行停止。销毁时关闭监听 socket、客户端连接执行器和协程作用域。

### 设置与运行状态

`WebControlPreferences` 使用 DataStore 保存用户是否启用 Web 入口。实际绑定端口是运行时状态，不持久化，由进程内的 `WebControlStatusStore` 以 `StateFlow` 发布 `Stopped`、`Starting`、`Running(port)` 或 `Error(message)`。

设置页增加“Web 控制面板”卡片，包含：

- 开关和当前状态；
- 成功运行时的局域网 URL（根据当前 Wi-Fi/网络接口地址与实际端口生成）；
- 端口发生回退时展示真实端口；
- 可信局域网免认证的风险提示；
- 启动失败时的错误说明和重试入口。

### HTTP 服务器

`WebControlServer` 使用 JDK/Android socket API 实现本功能所需的窄 HTTP/1.1 子集。它只处理 `GET`、`POST`、`PUT`、`PATCH`、`DELETE`，请求体通过 `Content-Length` 读取，响应后关闭连接。固定大小线程池处理客户端，避免单个慢连接阻塞监听循环，并对请求头与请求体设置大小上限。

端口绑定算法从 3189 起逐一创建绑定到 `0.0.0.0` 的 `ServerSocket`。仅地址已占用时尝试下一端口；权限、资源耗尽等其他错误直接报告，防止无限吞掉真实故障。设置合理的最大尝试范围，耗尽后给出明确错误。

服务器将 `/api/` 交给 `RuleApiHandler`，其他路径交给 `StaticAssetHandler`。静态处理器从 Android assets 的 `web/` 目录读取文件，设置正确 MIME 类型；不存在且看起来是前端路由的路径回退至 `index.html`，不存在的带扩展名资源返回 404。路径必须规范化并拒绝 `..`，避免目录穿越。

## 规则 API 与数据流

API 使用同源 JSON，不开启 CORS：

- `GET /api/rules`：返回所有规则及动作。
- `GET /api/rules/{id}`：返回单条规则及动作。
- `POST /api/rules`：创建规则与动作。
- `PUT /api/rules/{id}`：整体更新单条规则与动作，保留原创建时间和启用状态字段的显式值。
- `PATCH /api/rules/{id}/enabled`：只更新开关状态。
- `DELETE /api/rules/{id}`：删除规则及其动作。

请求与响应 DTO 显式包含 `id`、`name`、`eventType`、`enabled`、`createdAt`、`eventConfig` 与动作数组。动作包含 `id`、`type`、`orderIndex`、`url`、`method`、`headers`、`body`。Android 端用平台 `org.json` 做受控映射，枚举值按现有模型校验。

`RuleApiHandler` 只负责 HTTP/DTO 语义，数据读写通过 `RuleRepository`。Repository 增加一次性列表读取接口，同时继续使用现有事务性 `saveRuleWithActions`，确保规则和动作整体保存。所有 Room 操作在 IO 协程中执行，socket 工作线程等待有超时的结果。

输入校验规则与 App 编辑器一致：名称不可为空，事件类型必须有效，至少一个动作，当前动作类型必须为 Webhook，URL 不可为空，HTTP 方法必须有效，headers 和 eventConfig 必须是 JSON 对象。失败返回结构化错误 `{ "error": { "code", "message", "fields" } }`。不存在返回 404，校验失败返回 400，方法不支持返回 405，未处理错误返回 500 且不泄露堆栈。

## Web 前端

### 工程与构建

`web/` 是独立 npm 工程。Rsbuild 输出到 `web/dist`；Tailwind 负责设计 token 和布局样式；shadcn/ui 组件源码直接保存在工程内；TanStack React Router 使用代码路由。

路由：

- `/rules`：规则管理首页。
- `/rules/new`：新建规则。
- `/rules/$ruleId`：编辑单条规则。
- `/` 重定向到 `/rules`。

Android Gradle 注册 Web 构建与静态产物同步任务，并把生成目录注册为 main source set 的 assets。`preBuild` 依赖同步任务，因此常规 `assembleDebug`/`assembleRelease` 会先得到最新 Web 产物；Gradle clean 同时清理生成 assets，不把 `dist` 提交为手工维护源码。

### 界面

桌面布局左侧为固定 sidebar：上部只有“规则管理”入口，下部展示圆形 Verina Logo、名称与“局域网控制面板”副标题。窄屏时 sidebar 收敛为顶部品牌栏和导航，不阻塞手机浏览器使用。

右侧规则页顶部显示标题、说明和“添加规则”按钮。规则以卡片/表格混合样式展示名称、事件类型、动作数量、首个 Webhook 摘要、更新时间/创建时间和启用开关。开关使用乐观更新，API 失败时回滚并提示错误。空状态引导创建第一条规则。

编辑页使用与 Android 编辑器相同的数据语义：规则名称、事件类型、事件配置，以及可增删排序的 Webhook 动作（方法、URL、headers、body）。保存成功后返回列表；离开有未保存改动的表单前提示。删除只在编辑已有规则时出现，并需二次确认。

Web 客户端把 fetch、DTO 和错误转换集中在 `web/src/lib/api.ts`，页面不直接拼接 endpoint。表单校验集中在 schema/helper 中，确保新建与编辑一致。

## 错误处理

- 端口 3189 被占用：自动尝试下一端口，并在设置页展示实际地址。
- 所有候选端口不可用：服务状态进入 Error，前台通知和设置页展示简短原因，用户可关闭后重试。
- 网络地址暂不可用：服务仍监听，设置页展示端口和“等待网络地址”；网络恢复后刷新可访问 URL。
- API 输入无效：保留用户表单内容，在对应字段显示服务端或客户端校验错误。
- 数据库或未知错误：服务记录详细日志，Web 只收到通用错误信息。
- 静态资源缺失：API 不受影响，页面请求返回 404/500 并在 Android 日志中指出缺失资源路径。

## 测试与验证

采用 TDD 实现可隔离逻辑：

- JVM 单元测试覆盖端口选择、HTTP 请求解析与响应编码、路径规范化、静态路由回退、规则 DTO 映射和校验。
- Repository/Room 交互通过小接口隔离，让 API handler 使用内存 fake 验证列表、新建、更新、启停、删除和错误状态码。
- Web 使用 Vitest 与 Testing Library 覆盖规则列表、开关回滚、编辑表单和 API DTO；Rsbuild 生产构建验证静态产物。
- Android 编译验证使用 `./gradlew testDebugUnitTest assembleDebug`，它也会触发前端安装/构建与 assets 同步。
- 最终检查 APK/中间 assets 中存在 `web/index.html` 和带 hash 的静态资源，并确认 Manifest 包含 Web 前台服务及所需权限。

## 非目标

- HTTPS、远程互联网暴露、账号体系和访问令牌。
- Webhook 动作的在线测试执行。
- Web 端管理 App 权限、事件监听服务或电池优化设置。
- 数据库 schema 迁移与新的事件/动作类型。

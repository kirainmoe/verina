# Web 控制面板精简、测试运行与通知合并设计

日期：2026-09-12

## 目标

在现有 Web 控制面板基础上完成四项增量改进：

1. 删除“局域网控制面板”及页面、表单中的说明型二级文案。
2. 为所有 JSON 输入提供语法高亮编辑体验。
3. 支持使用当前未保存规则和可编辑测试变量执行 `testrun`。
4. 保持事件监听与 Web 入口两个开关独立，同时只显示一条前台常驻通知。

## 文案与页面层级

Web 页面只保留导航名称、页面标题、字段标签、按钮、加载状态、校验错误、执行结果和具有操作意义的警告。

需要删除的内容包括：

- 侧栏品牌区的“局域网控制面板”。
- 规则列表页的英文眉题与“查看触发条件、Webhook 动作和每条规则的启用状态。”。
- 规则信息卡片中的“选择触发事件并配置规则名称。”。
- 动作区中的“动作会按照列表顺序执行。”。
- 空状态中解释用途的说明型副文案。

删除确认中的不可恢复警告、接口错误、字段校验信息和测试运行结果属于必要反馈，不在删除范围内。

## JSON 编辑器

使用 CodeMirror 6 封装 `JsonEditor` 组件，替换下列纯文本输入：

- 事件配置。
- Webhook 请求头。
- Webhook 请求体。
- 测试变量。

组件提供 JSON 语法高亮、括号匹配、行号、键盘编辑和与现有表单一致的边框/焦点样式。它继续以字符串作为受控值输出，现有前后端校验仍是最终合法性边界。请求体为空时保留空字符串编辑体验，提交规则时继续归一化为 `null`。

## 测试运行交互

规则编辑页的主操作区增加“测试运行”按钮。测试运行使用当前表单内容，包括尚未保存的新规则或修改，不写入数据库，也不改变启用状态。

点击按钮打开测试面板。面板包含一个可编辑的 JSON 测试变量对象，并按当前事件类型提供默认值：

- `SMS_RECEIVED`：`sender`、`message`、`receiver`。
- `PHONE_CALL`：`number`、`state`、`receiver`。
- `NOTIFICATION_POSTED`：`packageName`、`appName`、`title`、`text`。
- `BATTERY_LEVEL`：`level`、`threshold`。
- 所有事件补充 `timestamp` 与 `formattedTime`。

变量值必须是字符串。面板在本地校验规则与变量 JSON；校验成功后执行规则的全部动作。结果按动作顺序展示请求方法、渲染后的 URL、HTTP 状态、响应头、最多 8 KB 响应体或错误信息。单个动作失败不会中止后续动作。

## 测试运行 API

新增同源接口：

```text
POST /api/testrun
Content-Type: application/json

{
  "rule": { ...RuleDto },
  "variables": { "sender": "10086", "message": "hello" }
}
```

接口复用现有 Host、Origin、Content-Type 和请求大小限制。服务端执行以下流程：

1. 严格解析请求并拒绝显式 `null` 或非字符串变量值。
2. 使用 `RuleValidator` 校验当前规则。
3. 将动作 DTO 转换为临时 `ActionEntity`，不调用 `RuleStore`。
4. 依照 `orderIndex` 调用 `WebhookExecutor.executeForTest`。
5. 为每个动作返回独立结果，包含 `actionIndex`、`method`、`requestUrl`、`statusCode`、`responseHeaders`、`responseBody` 和可空 `error`。

响应结果同样使用显式 `@SerializedName`，保证 release 混淆后契约稳定。即使某项失败，接口仍返回完整结果数组；只有请求或规则本身无效时返回结构化 `400`。

## 单一前台服务

采用一个 `VerinaForegroundService` 承载两个独立运行模块：

- 事件监听模块负责短信、电话和电量广播接收器。
- Web 控制模块负责静态资源、规则 API 和端口监听。

新增持久化运行偏好，分别记录 `eventMonitorEnabled` 与 `webControlEnabled`。设置页不再通过“服务进程是否存在”推断事件监听状态，而是观察这两个独立状态。

服务通过明确命令协调模块：

- 开启事件监听只注册事件接收器。
- 关闭事件监听只注销事件接收器。
- 开启 Web 入口只启动 Web 运行模块。
- 关闭 Web 入口只停止 Web 运行模块。
- 任一模块启用时服务保持前台；两者都关闭时停止服务并移除通知。

`WebControlService` 中的 socket/server 生命周期逻辑提取为普通 `WebControlRuntime`，由统一服务持有；Manifest 不再注册第二个前台服务。应用启动时读取两个偏好，只要任一模块启用便恢复统一服务。

通知始终使用同一个 channel 和 notification ID，内容按组合状态生成：

- 仅事件监听：`事件监听已启用`。
- 仅 Web：`Web 控制已启用 · 端口 <port>`。
- 两者同时：`事件监听与 Web 控制已启用 · 端口 <port>`。
- Web 启动中或失败时，在同一通知中显示对应状态。

## 错误处理

- JSON 编辑器的语法错误在字段下方显示，阻止保存和测试运行。
- 测试变量不是 JSON 对象或包含非字符串值时，在面板内显示字段错误。
- 网络失败、超时和非 2xx HTTP 响应都作为单动作结果展示；非 2xx 不视为传输异常。
- Web 监听启动失败不会关闭事件监听模块；通知和设置页显示 Web 错误，并允许重试。
- 服务命令是幂等的，重复开启或关闭不会重复注册接收器或泄漏 socket。

## 测试与验收

Web 测试覆盖：

- 指定二级文案不再渲染。
- `JsonEditor` 受控输入与 JSON 高亮语言扩展。
- 各事件类型的默认测试变量。
- 非法变量、非法规则不会发送请求。
- `testrun` 请求契约、加载状态、成功、部分失败和错误展示。

Android/JVM 测试覆盖：

- 测试运行 DTO/JSON 契约和混淆字段名。
- 请求与规则校验。
- 动作按 `orderIndex` 顺序全部执行并收集部分失败结果。
- 两个独立开关的四种组合与单通知文案。
- 统一运行协调器的幂等启停和 Web 失败隔离。

最终验收命令：

```bash
npm --prefix web run test:run
npm --prefix web run typecheck
./gradlew clean testDebugUnitTest assembleDebug assembleRelease
```

验收要求为 Web 测试、类型检查、Android 单元测试、debug APK 和 release APK 全部成功，并确认 APK 内包含更新后的 Web 静态资源。

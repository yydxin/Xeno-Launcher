# Changelog

## 1.0.3

同步上游 ZalithLauncher2 2.7.2 → 2.9.1（versionCode 10003）。

### 上游同步（按版本）
- **2.8**：SFPEW 兼容层（按版本单独设置 + 自动选择 EGL Context 模式）、地区限制回滚（XL 本就不带地区限制，与上游一致）、设置系统重构为 Renderer/Game/Control/Launcher/GameUi/Misc 六类。
- **2.8.2**：渲染器配置修复、SFPEW 兼容提示。
- **2.9**：版本级「使用系统 Vulkan 驱动」设置；Addon 快捷下载（搜索 ID 结果、收藏页入口）与 CurseForge/Modrinth API 更新；NoteWeaver（nbs 音乐加载播放、VMActivity 集成、效果台、音符粒子谱面下落）与帮助对话框；启动时游戏信息内显示渲染器；更新检查与赞助名单 Gitee 镜像回退；assets 下载官方源优先 + 镜像回退；MobileGlues 渲染器自定义配置更新；主界面版本管理入口标注式引导；欢迎页适配手表小屏。
- **2.9.1**：SFPEW 版本支持修复、渲染器配置随渲染器加载。

### AI 功能完善
- 长会话上下文裁剪（60 条 / 160,000 字符双限额，从最新向前保留）。
- 会话保存改为临时文件 + rename 原子写，落盘走 NonCancellable + IO 线程；单个会话文件损坏不再拖垮聊天页。
- 流式输出已开始后不再整单重试，避免重复输出。
- 点停止后保留已生成的半截回答并落盘；串话防护（按会话 id 校验）。

### 修复
- AI 工具与整合包更新的 Modrinth/CurseForge 调用按上游 2.9 新 API 改写（searchAddons/getProjectVersions/PlatformVersion 接口方法）。
- 合并后类型错误修复：AnimatedColumn/AnimatedItem 新 API 迁移、微软登录异常导入、重复导入/重复方法清理、Coil3 导入、TransitionAnimationType 恢复。

### 说明
- 上游「用户协议与隐私政策私有化，仅随官方构建分发」是上游官方构建的发行策略，未引入 XL。
- 真机验证（启动、登录、下载、渲染、AI 联网等）需在设备上回归。

## 1.0.2

液态玻璃覆盖修复（versionCode 10002）。

- 统一玻璃入口：GlassSurface/GlassCard、全套按钮与图标按钮、TopAppBar/侧栏/Snackbar/FAB、Chip/SegmentedButton、Dialog/AlertDialog/DropdownMenu/ExposedDropdownMenu/ModalBottomSheet/Tooltip、Toast。
- 首页 CardGrid 注入统一 GlassCard；拖动/缩放位置变化时只重绘玻璃消费者，不重建 backdrop。
- 独立窗口改用纯壁纸快照与窗口本地 backdrop，不再整页 PixelCopy；文件管理补壁纸层。
- 玻璃范围新增“按钮”开关，五项默认全开；栏内项目避免二次折射。
- 版本卡信息去重：名称 + 版本/加载器两级展示。
- 构建：arm64 release、R8、原签名；未做真机视觉验收。

## 1.0.0 (2026-10-28)

首个 XenoLauncher 正式版，基于 ZalithLauncher2 2.7.2 的非官方修改版。

### 新增 / 完善

- AI 助手：服务商单一数据源、保存后回读校验、Keystore 加密失败可见、测试草稿/已保存两条路径、模型列表拉取、思考过程折叠、工具调用与日志诊断。
- AI 协议：Gson 空值安全解析、SSE 注释/`[DONE]`/空 choices/`usage: null`/工具分片、HTTP 错误体摘要、URL 拼接去重。
- DeepSeek：按官方文档使用 `deepseek-flash` / `deepseek-v4-pro`（`deepseek-v4-flash` 仅为旧别名）；思考模式默认开启。
- 自有更新：GitHub Releases API、302 回退、语义化版本比较、预览版开关、SHA-256 与包名/版本/签名校验、镜像前缀。
- 品牌：XenoLauncher 1.0.0（versionCode 10000）、独立包名 `io.github.yydxin.xenolauncher`、新自适应/单色/通知/旧版图标。
- 签名：独立 release keystore 与 GitHub Actions 发布流程；缺少签名配置时 release 构建明确失败。
- 移除 debug 测试版提示卡；“非官方修改版”标注保留。

### 已知限制

- 真机升级安装、AI 联网、MobileGlues 渲染、整合包更新需在设备上回归。
- GitHub Actions 构建使用通用 APK，未在本次环境中实际运行。

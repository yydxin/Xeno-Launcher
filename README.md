# XenoLauncher

基于 [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) 修改的**非官方 Android Minecraft: Java Edition 启动器**，围绕渲染器配置和界面体验进行改进。

> 本项目由社区独立维护，与 ZalithLauncher / ZalithLauncher2 官方及 MovTery 没有隶属、授权或背书关系。保留上游版权、GPL-3.0 及第三方许可声明。

[下载 APK](https://github.com/yydxin/Xeno-Launcher/releases) · [反馈问题](https://github.com/yydxin/Xeno-Launcher/issues) · [上游项目](https://github.com/ZalithLauncher/ZalithLauncher2)

## 当前版本

- **1.0.6 / versionCode 10006**（基于上游 ZalithLauncher2 2.9.3）
- 应用包名：`io.github.yydxin.xenolauncher`
- 本次 APK：**arm64-v8a**，Android 8.0（API 26）及以上
- 安装包和 SHA-256 校验文件放在 [Releases](https://github.com/yydxin/Xeno-Launcher/releases)，不混入源码提交。

## 主要功能

- **MobileGlues 渲染器**：内置 ARM64 渲染库，提供 ANGLE、GL 版本、FSR、GLSL 缓存等设置与诊断入口。
- **液态玻璃界面**：统一卡片、按钮、导航栏、对话框、菜单与弹层，提供独立范围开关及调试工坊。
- **内置 MobileGL（MGL）渲染器（DirectVulkan/DirectGLES、可选 ANGLE、应用内库更新；来自 [MobileGL-Android-Plugin](https://github.com/tfgh6/MobileGL-Android-Plugin)，LGPL-3.0，仅 arm64-v8a/x86_64）。

Dango Music 音乐播放器**：游戏菜单 NoteWeaver 下方入口，网易云音乐 / QQ音乐 / 酷狗音乐扫码登录，另支持 Navidrome、本地音乐库、飞牛音乐（平台接入参考 [Folia](https://github.com/chthollyphile/folia-major)，作者 chthollyphile，AGPL-3.0）、汽水音乐（接口参考 [qishui-api](https://github.com/guowenye/qishui-api)，MIT）与波点音乐（协议移植自 [bodian-music-api](https://github.com/Mintcolour/bodian-music-api)，AGPL-3.0）；搜索、播放、歌单、排行榜与逐字歌词，移植自 [DangoMusic](https://github.com/Sorihiko/DangoMusic)（作者 Sorihiko，GPL-3.0）。
- **整合包管理**：包含来源识别、更新计划、备份和回滚逻辑，保留存档等受保护文件。
- **独立更新检查**：查询本仓库的 GitHub Releases，包含包信息、SHA-256 和签名检查逻辑。

以上为代码中提供的功能，不代表所有设备、驱动、模型或整合包组合都已验证。

## 1.0.5：同步上游 2.9.3、移除 AI 功能并新增 Dango Music

- 合并上游 ZalithLauncher2 2.9.2 + 2.9.3 的修复：高清皮肤/披风纹理、PetLib GPU 人物渲染、启动器初始化时序、RtL 版本图标、SDL OpenGL ES 上下文与 GLFW 解绑、离线账号换皮肤 UUID、PanVK 等自定义 Vulkan 驱动插件、版本配置页 Vulkan 检测、版本内容管理器通用后端重构、内建游戏版本列表更新等。
- **移除 AI 助手功能**：删除 AI 对话/设置入口、服务商配置与 API Key 存储、工具调用与日志诊断等全部 AI 代码；带 AI 的 1.0.4 已备份在 `backup/ai-1.0.4` 分支。升级后旧版保存的 AI 配置与聊天记录不再被读取，可自行清理。
- 保留液态玻璃界面、MobileGlues 渲染器配置、整合包管理与独立更新检查等 XenoLauncher 自有功能。

## 1.0.2：液态玻璃覆盖修复

- 首页可拖拽版本卡/服务器卡、启动和图标按钮统一接入玻璃；拖动/缩放时按位置更新采样。
- 设置、下载、账号、文件管理以及普通对话框、菜单、底部弹层和 Tooltip 共用玻璃入口；独立窗口取纯壁纸快照。
- “玻璃应用范围”五项可独立开关，游戏时关闭，低 API 降级磨砂，列表滚动保持限帧。
- 版本卡去掉重复的版本/加载器行，保留名称 + 版本信息两级。

[1.0.2 完整变更与验收边界](docs/releases/1.0.2.md)。本次已完成静态构建、签名和组件入口审计，**未进行真机逐页截图、安装或运行验收**。

## 1.0.1：GLSL 缓存设置修复

- 滑条位置、数值标签和箭头按钮由同一个 ViewModel / StateFlow 驱动，不再另存一份滑条值。
- 固定 **0–1024 MB**，步长 **1 MB**；`0` 表示关闭缓存，`512 MB` 对应半格。
- 配置加载完成前不显示默认控件；正常加载不会触发保存或“已保存”提示。
- 拖动只预览，松手、箭头点击和手输确认才提交缓存值，不顺便提交其它未保存选项。
- 同目录临时文件、同步落盘、原子替换、立即回读校验；保留未知配置键。
- 提供配置调试日志开关、查看和导出入口，并记录实际 `MG_DIR_PATH`。

详细说明和验收步骤见 [1.0.1 发布说明](docs/releases/1.0.1.md)。

**1.0.1 验证边界：** 已完成该版 APK 构建、签名/版本/清单资源和必需 JNI 的静态检查。该版未安装应用、启动游戏或运行单元/真机测试；新增测试只提供源码，仍需验收滚动、旋转、分栏、重进、杀进程和游戏往返。

## 从源码构建

### 环境

- JDK 17
- Gradle 9.5.0（使用仓库提供的 wrapper）
- Android SDK Platform 37.0 / 37.2、Build Tools 36.0.0
- AGP 9.3.0、Kotlin 2.4.21（版本由工程统一指定）

工程保留对应 ARM64 原生库。只打包 ARM64 且不修改原生代码时，可显式使用预编译模式，避免要求宿主运行 NDK / Rust 编译器：

```sh
bash gradlew --no-daemon -Darch=arm64 \
  -Pzl2UsePrebuiltJni=true \
  :ZalithLauncher:assembleDebug
```

正式包必须使用维护者自己的签名；不要生成新密钥冒充既有版本的覆盖更新：

```sh
export XENO_KEYSTORE_PROPERTIES=/private/path/keystore.properties
bash gradlew --no-daemon -Darch=arm64 \
  -Pzl2UsePrebuiltJni=true \
  :ZalithLauncher:assembleRelease
```

签名配置格式见 [keystore.properties.example](keystore.properties.example)。真实 JKS、口令、Token、本机配置和下载缓存**不属于公开源码**。

如需修改 C/C++ 或 Rust 原生代码，请使用正常 NDK / Rust 构建流程，不要继续复用旧二进制。手机 ARM64 Linux / proot 还需要兼容的宿主资源编译工具；不能直接运行官方 SDK 中的 x86_64 可执行文件。不同宿主的完整重建仍需自行验证。

## 限制与注意事项

- 本次 APK 仅面向 ARM64，不是全 ABI 安装包。
- 当前发布构建未配置 `OAUTH_CLIENT_ID` 和 `CURSEFORGE_API_KEY`，相关登录或下载能力可能受限；不得把私人凭据写进代码。
- 光线追踪页面目前是能力检测与设置入口，不包含光追 Mod 或光影包，也不保证设备支持或实际画面改变。
- 调试时以设置页显示的实际配置目录为准，不要默认检查公共 `/sdcard/MG` 目录。
- 提交反馈前请移除日志中的账号、令牌和其它个人信息。

## Contributors / 贡献者

项目由 [yydxin](https://github.com/yydxin) 维护，并感谢 **OpenAI 编码助手（ChatGPT / OpenAI）** 与 **DeepSeek** 的 AI 辅助协作。

完整说明见 [CONTRIBUTORS.md](CONTRIBUTORS.md)。AI 工具致谢不代表相关公司官方参与或背书；GitHub 侧栏的 Contributors 仍由真实提交账号自动生成。

## 许可证与致谢

- 上游 [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2)、MovTery 及贡献者；启动核心同时承袭 PojavLauncher。
- 本项目遵循 [GPL-3.0](LICENSE)，上游归属与修改说明见 [NOTICE.md](NOTICE.md)，[上游附加条款及第三方归属](docs/UPSTREAM_NOTICES.md)亦保留。
- [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) 使用 LGPL-2.1，相关许可随工程保留。
- 其余第三方许可见源码和应用内“开源许可”。

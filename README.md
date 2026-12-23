# XenoLauncher（XL）

XenoLauncher 是基于 [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) 修改的非官方 Android Minecraft: Java Edition 启动器，主要改进渲染器配置与界面体验。

> 本项目由社区独立维护，与 ZalithLauncher、ZalithLauncher2 官方及 MovTery 不存在隶属、授权或背书关系。项目保留上游版权声明，并遵循 GPL-3.0 及第三方许可。

[下载安装包](https://github.com/yydxin/Xeno-Launcher/releases) · [问题反馈](https://github.com/yydxin/Xeno-Launcher/issues) · [上游项目](https://github.com/ZalithLauncher/ZalithLauncher2)

## 当前版本

- 版本：**1.0.14（versionCode 10014）**，基于上游 ZalithLauncher2 2.9.3
- 应用包名：`io.github.yydxin.xenolauncher`
- 发布包：提供 **arm64-v8a（V8）、armeabi-v7a（V7）与通用版（universal）**，适用于 Android 8.0（API 26）及以上版本；如不确定设备架构，建议安装 universal 版本
- 安装包与 SHA-256 校验文件见 [Releases](https://github.com/yydxin/Xeno-Launcher/releases) 页面，不纳入源码提交。

## 主要功能

- **MobileGlues 渲染器**：内置 ARM64 渲染库，提供 ANGLE、OpenGL 版本、FSR、GLSL 缓存等配置与诊断功能。
- **液态玻璃界面**：统一卡片、按钮、导航栏、对话框、菜单与弹层的视觉样式，并提供独立范围开关与调试工坊。
- **内置 MobileGL（MGL）渲染器**：支持 DirectVulkan / DirectGLES 与可选 ANGLE，提供应用内库更新；来自 [MobileGL-Android-Plugin](https://github.com/tfgh6/MobileGL-Android-Plugin)（LGPL-3.0，仅 arm64-v8a / x86_64）。
- **Dango Music 音乐播放器**：入口位于游戏菜单 NoteWeaver 下方，支持网易云音乐、QQ 音乐与酷狗音乐扫码登录；播放引擎运行于独立的 `:music` 进程，支持搜索、播放、歌单、排行榜与逐字歌词。游戏进程被系统回收时自动暂停并保存队列与进度，通知栏可直接暂停或停止。移植自 [DangoMusic](https://github.com/Sorihiko/DangoMusic)（作者 Sorihiko，GPL-3.0）。
- **整合包管理**：提供来源识别、更新计划、备份与回滚功能，并保护存档等重要文件。
- **独立更新检查**：通过本仓库的 GitHub Releases 检查更新，包含安装包信息、SHA-256 校验与签名检查。

上述功能为当前代码所提供的能力，不代表已在所有设备、驱动、模型或整合包组合上完成验证。

## 更新说明

各版本修改内容见 [CHANGELOG.md](CHANGELOG.md)，安装包与发布说明见 [Releases](https://github.com/yydxin/Xeno-Launcher/releases)。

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

- 渲染增强库（MobileGlues / MobileGL 等）只提供 arm64-v8a 版本，armeabi-v7a 与通用包以基础渲染为主。
- 当前发布构建未配置 `OAUTH_CLIENT_ID` 和 `CURSEFORGE_API_KEY`，相关登录或下载能力可能受限；不得把私人凭据写进代码。
- 光线追踪页面目前是能力检测与设置入口，不包含光追 Mod 或光影包，也不保证设备支持或实际画面改变。
- 调试时以设置页显示的实际配置目录为准，不要默认检查公共 `/sdcard/MG` 目录。
- 提交反馈前请移除日志中的账号、令牌和其它个人信息。

## 开源项目与致谢

本项目基于以下开源项目开发或集成，感谢各项目作者与贡献者。各项目版权归其作者所有，许可证以原项目为准。

| 项目 | 用途 | 地址 |
| --- | --- | --- |
| ZalithLauncher2 | 上游主仓库，本项目的启动器基础 | https://github.com/ZalithLauncher/ZalithLauncher2 |
| PojavLauncher | 启动核心来源 | https://github.com/PojavLauncherTeam/PojavLauncher |
| MobileGlues | ARM64 渲染库 | https://github.com/MobileGL-Dev/MobileGlues |
| MobileGL-Android-Plugin | 内置 MobileGL（MGL）渲染器库与代理 | https://github.com/tfgh6/MobileGL-Android-Plugin |
| DangoMusic | Dango Music 音乐播放器核心移植来源 | https://github.com/Sorihiko/DangoMusic |

以下项目为历史版本的音源接入参考，相关音源已在后续版本中移除，现版本不再提供：

| 项目 | 用途 | 地址 |
| --- | --- | --- |
| Folia | Navidrome、本地音乐库与飞牛音乐音源的平台接入参考（AGPL-3.0） | https://github.com/chthollyphile/folia-major |
| qishui-api | 汽水音乐音源接口参考（MIT） | https://github.com/guowenye/qishui-api |
| bodian-music-api | 波点音乐音源协议移植来源（AGPL-3.0） | https://github.com/Mintcolour/bodian-music-api |

其余第三方库与完整许可说明见[上游许可说明](docs/UPSTREAM_NOTICES.md)，以及应用内「设置 → 关于 → 开源许可」。

## Contributors / 贡献者

项目由 [yydxin](https://github.com/yydxin) 维护，并感谢 **OpenAI 编码助手（ChatGPT / OpenAI）** 与 **DeepSeek** 的 AI 辅助协作。

完整说明见 [CONTRIBUTORS.md](CONTRIBUTORS.md)。AI 工具致谢不代表相关公司官方参与或背书；GitHub 侧栏的 Contributors 仍由真实提交账号自动生成。

## 许可证与致谢

- 上游 [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2)、MovTery 及贡献者；启动核心同时承袭 PojavLauncher。
- 本项目遵循 [GPL-3.0](LICENSE)，上游归属与修改说明见 [NOTICE.md](NOTICE.md)，[上游附加条款及第三方归属](docs/UPSTREAM_NOTICES.md)亦保留。
- [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) 使用 LGPL-2.1，相关许可随工程保留。
- 其余第三方许可见源码和应用内“开源许可”。

Ciallo～(∠・ω< )⌒★

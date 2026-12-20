# Changelog

## 1.0.7

Dango Music 登录入口/图标/切音源闪退修复，并新增汽水、波点两个音源（versionCode 10007）。

### 修复登录入口被挤出屏幕
- 播放器左侧栏整体改为可上下滑动，手机横屏下登录入口与「播放器设置」滑得到、点得到；去掉 Dango Music 标题下那行音源小字并收紧顶部留白，音源按钮上移。
- 扫码登录弹窗新增「保存二维码到相册」：手机同机时保存后用对应 App 扫相册登录（汽水用抖音 App 扫码）。
- 八个音源按钮各带平台图标，登录弹窗音源切换带图标，账号区显示音源图标与内联退出按钮。

### 关于页图标
- 鸣谢列表中 MobileGlues、Dango Music、Folia 三项换上各自项目图标（Dango/Folia 由官方 SVG 转矢量，MobileGlues 按组织头像矢量复刻），不再是通用占位图标；ZalithLauncher2 项不变。

### 修复切音源小概率闪退
- 切音源时旧页面协程取消不再被当成失败写回状态（不再吞 CancellationException），避免与新音源 UI 竞态。
- 歌单/专辑/热门歌曲列表 key 改为下标+id，某些音源返回重复 id 时不再触发 Compose 重复 key 闪退。
- 未配置 Navidrome/飞牛、本地无权限状态下切入切出：本地无权限不查 MediaStore 也不缓存空结果，授权后切回立即生效；未配置服务器的封面地址生成不再抛异常；飞牛空歌词列表不再越界。
- 歌词数据统一排序并钳制异常时间戳/行数，逐字高亮与灵动岛不再被异常歌词带崩；播放器协程加异常兜底，播放准备失败自动跳下一首并提示。

### 新增音源：汽水音乐、波点音乐
- 汽水音乐：抖音 App 扫码登录、发现页推荐歌单、我的歌单、搜索（需登录）、逐字歌词、播放（登录后完整播放含加密音频本地解密，未登录回退 30 秒试听）。接口参考开源项目 [qishui-api](https://github.com/guowenye/qishui-api)（MIT），鸣谢中已注明。
- 波点音乐：扫码登录、搜索、推荐歌单、我的歌单、歌手/专辑、逐字歌词、播放（未登录可搜可播）。协议移植自 [bodian-music-api](https://github.com/Mintcolour/bodian-music-api)（AGPL-3.0，Folia 波点接入使用的协议包），鸣谢中已注明。
- YouTube Music / Spotify / Apple Music 仍依赖桌面端组件、浏览器登录或 DRM，无 Android 可行路径，未接入。

## 1.0.6

Dango Music 修复与多平台扩展（versionCode 10006）。

### 修复切歌/拖动进度闪退
- 切歌改为代次（generation）管理：快速连点、连续切歌时旧的取址/歌词请求结果直接丢弃，不再操作播放器；点正在播放/加载的同一首歌不再重复加载。
- 切歌时不再 `stop()` 释放解码器，改为暂停后一次性替换媒体，避免反复重建解码器在部分机型上原生闪退。
- 播放结束/出错回调不再在播放器回调里直接切歌，投递到主线程并核对代次。
- 拖动进度条：加载中拖动先记下目标位置、媒体就绪后应用；seek 位置钳制在时长范围内，不再对未装载媒体直接 seek。
- 加载期间点暂停/播放只记意图，加载完成后生效。

### 播放器设置与逐字歌词
- 左下角“一起听歌：未配置 Firebase”文字改为「播放器设置」按钮，内含「灵动岛歌词显示」开关（持久化，默认开；关闭后灵动岛只显示歌手）。
- 歌词逐字同步：正在播放页与灵动岛都按字高亮（网易云 yrc / QQ QRC / 酷狗 KRC 逐字时间，词内按字插值；只有整行 LRC 时按行时长均匀估算逐字进度）。

### 新增音源（参考 Folia 多平台播放器）
- 新增 Navidrome（Subsonic API，填自己的服务器地址/账号）、本地音乐库（MediaStore，含同名 .lrc 歌词）、飞牛音乐（fnOS NAS，账号登录）三个音源，与网易云/QQ/酷狗并列切换，搜索/播放/歌词/歌单/队列走同一套界面；凭据只存应用私有目录。
- 平台接入方式参考开源项目 [Folia](https://github.com/chthollyphile/folia-major)（作者 chthollyphile，AGPL-3.0），设置-关于鸣谢中已注明。
- Folia 的波点音乐 / YouTube Music / Spotify / Apple Music 依赖桌面端组件（原生库、浏览器登录、DRM 等），暂无法在 Android 启动器内接入，未包含。

### 关于页调整
- 设置-关于移除独立的「关于本修改版」整节，ZalithLauncher2 / MobileGlues / DangoMusic / Folia 全部移入「鸣谢」列表，每项带右侧链接按钮，许可证说明保留在描述中。

## 1.0.5

同步上游 ZalithLauncher2 2.9.1 → 2.9.3 并移除 AI 功能（versionCode 10005）。

### 上游同步（2.9.2 + 2.9.3，共 18 个提交）
- **2.9.2**：人物模型纹理不再限制高清皮肤/披风加载；PetLib 人物渲染改用 GPU 加速并移除性能诊断代码；修复启动器初始化时序问题；修复 RtL 布局中主界面版本图标显示错误；回滚 PR#2346；调整下载 Addon 页输入框推荐项列表与收藏页快捷下载按钮布局。
- **2.9.3**：修复 SDL OpenGL ES 上下文兼容性；防止 GLFW 解绑 SDL 渲染上下文；修复变更离线账号皮肤后 UUID 重生成；更新内建游戏版本列表；支持 PanVK 等自定义 Vulkan 驱动插件；修复版本配置页内 Vulkan 检测未使用新配置；回滚 Compose BOM 至 2026.09.00；版本内容管理器重构为通用后端（模组/资源包/存档/截图/光影管理页共用）。
- 合并时保留 XenoLauncher 自有改动（液态玻璃、MobileGlues、品牌/包名/独立更新检查、下载源对所有地区开放等）；上游版本号未覆盖 XL 版本。上游 `.github` Issue 模板变更未引入（XL 仓库不含 `.github` 目录）。

### 移除 AI 功能
- 删除 AI 对话页与设置页入口、主界面 AI 按钮、导航键、服务商配置/API Key 加密存储、流式对话与工具调用、联网搜索、模组翻译、启动记录与日志诊断等全部 AI 代码与字符串资源（共 40 个文件），无死引用残留。
- 更新检查依赖的 Gson 安全读取辅助函数已迁至 `utils/json`，功能不受影响。
- 带 AI 的 1.0.4 已备份在远端分支 `backup/ai-1.0.4`；升级后旧版 AI 配置与聊天记录不再被读取。
- 移除首页顶部栏标题旁的标签徽章。

### 新增 Dango Music 音乐播放器
- 游戏菜单 NoteWeaver 下方新增独立入口「Dango Music」（NoteWeaver 的 NBS 功能保持原样），移植自开源项目 [DangoMusic](https://github.com/Sorihiko/DangoMusic)（作者 Sorihiko，GPL-3.0）v1.8.0 的音乐核心，界面按原版适配横屏悬浮窗；设置-关于中已注明项目地址与署名。
- 三音源：网易云音乐 / QQ音乐 / 酷狗音乐（含酷狗概念版双二维码），均支持游戏内扫码登录；登录凭证只存应用私有目录。
- 功能：首页推荐、排行榜、我的歌单与收藏专辑、歌曲搜索、歌单/专辑详情、歌手页（热门歌曲与专辑）、播放队列、顺序/随机/单曲循环、音质切换（标准/高品质/无损）、红心喜欢、逐字滚动歌词（屏幕内显示）、Song card / 灵动岛悬浮显示；关闭悬浮窗后继续播放且不抢占游戏音频焦点。
- 未包含：原版 3D 世界歌词（按需求不移植）；一起听歌需要 Firebase 配置，未配置时不可用。
- 接口为各平台非官方接口，会员歌曲需要对应平台会员。

### 说明
- 本版原生代码（JNI C 代码与 PetLib Rust）随上游变更一并重新构建，不再复用旧预编译二进制。


## 1.0.4

前端迁移 Compose Multiplatform + AI 控制深化 + JVM 启动参数优化（versionCode 10004）。

### Compose Multiplatform 迁移
- 新增 Kotlin Multiplatform 共享 UI 模块 `:XenoUI`（Kotlin Multiplatform + org.jetbrains.compose 1.13.0 + AGP 9.3 的 com.android.kotlin.multiplatform.library 插件），同时声明 Android 与桌面 JVM 两个目标，commonMain 代码双目标编译通过，为将来 Windows 桌面版留好结构。
- 首批迁入 commonMain 的平台无关 UI/逻辑（包名不变，调用点无改动）：跑马灯组件 Marquee、节日特效调色板 FestivalPalette 与 7 个粒子模拟器（蝙蝠/萤火虫/烟花/爱心/粒子/雨/雪）、游戏日志解析器（LogParseCore/Highlighter/LogLevelRule）。
- 液态玻璃核心（依赖 Android 专属 backdrop 渲染与设置存储）等 Android 专属代码保留在主模块平台层，逻辑分层不变；UI 外观与交互与 1.0.3 一致。

### UI 错位修复（全量代码审计，共 12 项）
- 弹窗最大高度只增不减：`rememberDialogMaxHeight` 旧逻辑保留历史最大值，旋转/分屏到小高度窗口后弹窗仍按旧高度溢出；改为始终以当前可用高度为上界（数十处弹窗共用此函数，一并受益）。
- 主界面安全区：多窗口模式下系统栏重新可见且内容可进入挖孔区域、主界面自身无避让，顶栏/底部会被状态栏、导航栏、挖孔遮挡；现仅在多窗口时给主内容补 safeDrawing 安全区（全屏单窗口行为不变，背景层仍可出血）。
- 崩溃页（横屏）Scaffold 非全屏时只保留水平安全区、竖直方向无避让，标题栏会钻到状态栏下；补齐竖直方向。
- 主界面顶栏标题无右端约束：窄屏下标题按固有宽度绘制、压到右侧按钮组上；补 end 约束 + 省略号截断，任务指示行固定宽 120dp 改为上限钳制。
- 任务抽屉写死 30% 屏宽：窄屏下任务项文字/进度挤压；改为 220..360dp 钳制，任务消息单行省略。
- 截图管理网格末行被导出 FAB 遮挡：网格底部 contentPadding 由 12dp 增至 88dp。
- 游戏内菜单/双菜单面板写死 1/3 屏宽：小窗下内容被压窄截断；宽度改为 260..420dp 钳制后再取 1/3。
- 版本下拉菜单固定宽 260dp 在小屏易顶出右边界：改为上限钳制、允许按内容收窄。
- 鼠标热点编辑弹窗写死半屏宽：窄窗下滑杆列不可读；宽度改为 300..560dp 钳制后再取半屏。
- 控件/摇杆样式选择网格无 contentPadding、首尾行贴边且与同类网格不一致：统一为 12dp 边距 + 12dp 间距（去掉条目自带 8dp，避免双重间距）。
- 游戏日志框列表无内边距、日志行贴边：补 8dp/6dp contentPadding。
- 通用列表项（单选/复选）文本列无宽度权重、长名称多行撑高参差：文本列占满剩余宽度，标题单行省略。
- 附带统一：Addon 搜索结果列表底部边距 6dp 改为与全仓一致的 12dp。

### 关闭光线追踪入口
- 设置页移除「光线追踪」分类入口与对应导航页注册，用户无法再从 UI 进入/开启；底层设置项与 RayTracingSupport 实现保留未删，后续可恢复。

### AI 功能加深（可控制软件内大部分功能）
- 新增 `get_launcher_settings` / `set_launcher_setting`：读写全局设置——渲染器（含可用列表校验）、内存分配、全局 JVM 参数、JVM GC 档位、分辨率缩放、游戏/资源平台下载源；游戏目录以只读形式上报（应用内固定路径，无可切换项）。
- 新增 `select_instance`（切换当前实例）、`delete_instance`（删整个版本文件夹，工具层强制 confirm=true 且禁止删当前/唯一实例）、`delete_mod`（删单个模组文件，强制 confirm=true，路径越界校验）。
- 新增 `get_accounts` / `switch_account`：查看账号列表与当前账号、按用户名切换账号；只调既有账号逻辑，绝不输出令牌/密码等凭据。
- 1.0.3 已有的实例配置、启动游戏、模组启停、搜索安装等工具保持不变；上下文裁剪、原子保存、流式守卫、停止保留半截等修复不回退。

### JVM 启动参数优化
- 新增 GC 档位（设置 → 游戏 → JVM 垃圾回收档位，或 AI 工具读写）：自动 / G1 均衡 / 分代 ZGC（Java 21+）/ 省内存。仅在版本级与全局自定义参数都为空时才按档位自动生成参数，用户手填参数永远优先、永不覆盖。
- G1 均衡档为 Aikar flags 的 Android 裁剪版：删去 AlwaysPreTouch（预触摸整堆拖慢冷启动、抬高被系统杀概率）与 PerfDisableSharedMem（桌面取向、Android 无收益）；堆 ≥4GB 时才显式给 G1HeapRegionSize=8M，小堆交给 ergonomics；新增 UseStringDeduplication。
- 分代 ZGC 按版本分支：Java 21–23 带 -XX:+ZGenerational，24+ 该选项已被移除（分代为唯一模式）故不传，避免 JVM 拒绝启动；低版本运行时选 ZGC 档自动回退 G1。
- 省内存档：Serial GC + Metaspace 上限，适合总内存 <3GB 或堆 ≤1GB 的设备（自动档会在此条件下选中它）。
- 默认内存推荐分档现代化：替代 Pojav 时期旧分档（6GB+ 设备一律 2048MB），现按设备总内存约 35%~45% 动态推荐（8GB→3072MB、12GB→4096MB、16GB→6144MB，并受系统预留上限约束）；仍只在用户从未手改时写入，手改值不覆盖。
- CDS 评估结论：内置 JRE（8/17/21/25）镜像均未携带 classes.jsa 基础共享归档，且为 Android bionic 链接、启动器以进程内 JNI 方式拉起 JVM，AppCDS 归档与类路径强绑定而模组加载器会频繁改变类路径，归档会频繁失效——本版不启用 CDS，改以上述档位参数 + 固定堆（-Xms=-Xmx）做等效冷启动优化。
- 性能预设写入的 G1 参数同步更新为上述裁剪版（已写入用户设备的旧值属用户参数，不自动改写）。

### 说明
- 本版未经真机验证：CMP 桌面目标仅编译通过（无桌面入口）；ZGC 档、GC 档位收益、多窗口挖孔修复、AI 新工具均需真机回归。预期收益（GC 停顿、冷启动）为基于参数语义的估算，未实测。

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

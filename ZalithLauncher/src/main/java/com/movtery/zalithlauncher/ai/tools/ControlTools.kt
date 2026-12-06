/*
* XenoLauncher - unofficial community fork of ZalithLauncher2
* Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*/

package com.movtery.zalithlauncher.ai.tools

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.launch.JvmArgsOptimizer
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.setting.enums.JvmGcProfile
import com.movtery.zalithlauncher.setting.enums.MirrorSourceType
import com.movtery.zalithlauncher.utils.platform.getMaxMemoryForSettings
import java.io.File

/** 读取启动器全局设置（只读） */
class GetLauncherSettingsTool(context: Context): AgentTool {
private val appContext = context.applicationContext

override val name: String = "get_launcher_settings"
override val description: String =
"读取启动器全局设置：当前渲染器与可用渲染器列表、内存分配（已保存值/动态推荐值/设备上限）、" +
"全局 JVM 参数、JVM GC 档位、分辨率缩放、下载源与资源平台下载源、游戏目录路径。只读，不修改任何设置。"
override val parametersSchema: JsonObject = objectSchema()
override val riskLevel: RiskLevel = RiskLevel.READ_ONLY

override suspend fun execute(args: JsonObject): ToolResult {
val renderers = runCatching {
Renderers.init()
Renderers.getRenderers()
}.getOrDefault(emptyList())
val savedRam = GameSettings.ramAllocation.getValue()
val body = JsonObject().apply {
put("renderer", RendererSettings.renderer.getValue())
add("availableRenderers", JsonArray().apply {
renderers.forEach { renderer ->
add(JsonObject().apply {
put("id", renderer.getUniqueIdentifier())
put("name", renderer.getRendererName())
})
}
})
put("ramSavedMb", savedRam)
put("ramRecommendedMb", runCatching { JvmArgsOptimizer.recommendedRamMb(appContext)}.getOrNull())
put("ramDeviceMaxMb", runCatching { getMaxMemoryForSettings(appContext)}.getOrNull())
put("jvmArgs", GameSettings.jvmArgs.getValue())
put("jvmGcProfile", GameSettings.jvmGcProfile.getValue().name)
put("resolutionRatio", RendererSettings.resolutionRatio.getValue())
put("resolutionRule", RendererSettings.resolutionRule.getValue().name)
put("gameDownloadSource", LauncherSettings.gameDownloadSource.getValue().name)
put("addonDownloadSource", LauncherSettings.addonPlatformSource.getValue().name)
put("gameDirectory", runCatching { PathManager.DIR_GAME.absolutePath}.getOrNull())
}
return okResult("已读取启动器全局设置", body)
}
}

/** 修改启动器全局设置（白名单键） */
class SetLauncherSettingTool(context: Context): AgentTool {
private val appContext = context.applicationContext

override val name: String = "set_launcher_setting"
override val description: String =
"修改启动器全局设置（仅限白名单项，至少提供一项）：全局渲染器、内存分配 MB、全局 JVM 参数、" +
"JVM GC 档位（AUTO/G1_BALANCED/ZGC_GENERATIONAL/LOW_MEMORY）、分辨率缩放百分比（25..300）、" +
"游戏下载源与资源平台下载源（AUTO/OFFICIAL/MIRROR）。不修改实例独立配置、账号或存档。"
override val parametersSchema: JsonObject = objectSchema(
properties = mapOf(
"renderer" to stringSchema("渲染器唯一 ID（用 get_launcher_settings 查可用列表）；传 default 表示恢复未选择状态"),
"ram_mb" to integerSchema("全局内存分配（MB）", minimum = 256, maximum = 16384),
"jvm_args" to stringSchema("全局 JVM 参数；传空字符串表示清空（启动时改按 GC 档位自动生成）"),
"jvm_gc_profile" to stringSchema("JVM GC 档位：AUTO、G1_BALANCED、ZGC_GENERATIONAL、LOW_MEMORY"),
"resolution_ratio" to integerSchema("分辨率缩放百分比", minimum = 25, maximum = 300),
"game_download_source" to stringSchema("游戏下载源：AUTO、OFFICIAL、MIRROR"),
"addon_download_source" to stringSchema("资源平台下载源：AUTO、OFFICIAL、MIRROR")
)
)
override val riskLevel: RiskLevel = RiskLevel.HIGH_RISK_WRITE

override fun confirmText(args: JsonObject): String {
val changes = mutableListOf<String>()
args.optText("renderer")?.let { changes += "全局渲染器 → $it"}
args.optInt("ram_mb")?.let { changes += "内存分配 → $it MB"}
args.get("jvm_args")?.takeIf {!it.isJsonNull}?.let { changes += "全局 JVM 参数 → ${runCatching { it.asString}.getOrDefault("")}"}
args.optText("jvm_gc_profile")?.let { changes += "JVM GC 档位 → $it"}
args.optInt("resolution_ratio")?.let { changes += "分辨率缩放 → $it%"}
args.optText("game_download_source")?.let { changes += "游戏下载源 → $it"}
args.optText("addon_download_source")?.let { changes += "资源平台下载源 → $it"}
return buildString {
appendLine("将修改启动器全局设置：")
if (changes.isEmpty()) appendLine("- （没有提供任何要修改的字段，执行会失败）")
else changes.forEach { appendLine("- $it")}
appendLine("只写入启动器设置存储；不会触碰实例配置、存档或账号。")
}
}

override suspend fun execute(args: JsonObject): ToolResult {
val rendererRaw = args.optText("renderer")
val ramMb = args.optInt("ram_mb")
val jvmArgsElement = args.get("jvm_args")?.takeIf {!it.isJsonNull}
val gcProfileRaw = args.optText("jvm_gc_profile")
val resolutionRatio = args.optInt("resolution_ratio")
val gameSourceRaw = args.optText("game_download_source")
val addonSourceRaw = args.optText("addon_download_source")

if (rendererRaw == null && ramMb == null && jvmArgsElement == null && gcProfileRaw == null &&
resolutionRatio == null && gameSourceRaw == null && addonSourceRaw == null
) {
return failResult("至少提供一个要修改的设置项。可用项见工具描述。")
}
if (ramMb!= null && ramMb!in 256..16384) return failResult("ram_mb 必须在 256..16384 之间。")
if (resolutionRatio!= null && resolutionRatio!in 25..300) {
return failResult("resolution_ratio 必须在 25..300 之间。")
}
val jvmArgs = jvmArgsElement?.let { runCatching { it.asString}.getOrNull()}
if (jvmArgsElement!= null && jvmArgs == null) return failResult("jvm_args 必须是字符串。")
if (jvmArgs!= null && jvmArgs.length > 4096) {
return failResult("jvm_args 过长（${jvmArgs.length} 字符），上限 4096。")
}
val gcProfile = gcProfileRaw?.let { raw ->
JvmGcProfile.entries.firstOrNull { it.name.equals(raw, ignoreCase = true)}
?: return failResult("jvm_gc_profile「$raw」无效。可选：${JvmGcProfile.entries.joinToString("、") { it.name}}。")
}
val gameSource = gameSourceRaw?.let { raw ->
MirrorSourceType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true)}
?: return failResult("game_download_source「$raw」无效。可选：AUTO、OFFICIAL、MIRROR。")
}
val addonSource = addonSourceRaw?.let { raw ->
MirrorSourceType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true)}
?: return failResult("addon_download_source「$raw」无效。可选：AUTO、OFFICIAL、MIRROR。")
}

var rendererIdToSave: String? = null
if (rendererRaw!= null) {
if (rendererRaw.isBlank() || rendererRaw.equals("default", ignoreCase = true)) {
rendererIdToSave = ""
} else {
val renderers = runCatching {
Renderers.init()
Renderers.getRenderers()
}.getOrDefault(emptyList())
if (renderers.isEmpty()) {
return failResult("启动器渲染器列表尚未初始化，无法校验渲染器。请稍后重试。")
}
val found = renderers.firstOrNull {
it.getUniqueIdentifier().equals(rendererRaw, ignoreCase = true) ||
it.getRendererId().equals(rendererRaw, ignoreCase = true)
}?: return failResult(
"渲染器「$rendererRaw」不存在。可用渲染器：" +
renderers.joinToString("、") { "${it.getUniqueIdentifier()}(${it.getRendererName()})"}
)
rendererIdToSave = found.getUniqueIdentifier()
}
}

val body = JsonObject()
rendererIdToSave?.let {
body.put("oldRenderer", RendererSettings.renderer.getValue())
RendererSettings.renderer.save(it)
body.put("newRenderer", it)
}
if (ramMb!= null) {
body.put("oldRamMb", GameSettings.ramAllocation.getValue())
GameSettings.ramAllocation.save(ramMb)
body.put("newRamMb", ramMb)
val deviceMax = runCatching { getMaxMemoryForSettings(appContext)}.getOrDefault(-1)
if (deviceMax in 1 until ramMb) {
body.put("warning", "设备可用内存上限为 $deviceMax MB，启动时会被限制到该值。")
}
}
if (jvmArgs!= null) {
body.put("oldJvmArgs", GameSettings.jvmArgs.getValue())
GameSettings.jvmArgs.save(jvmArgs)
body.put("newJvmArgs", jvmArgs)
}
if (gcProfile!= null) {
body.put("oldJvmGcProfile", GameSettings.jvmGcProfile.getValue().name)
GameSettings.jvmGcProfile.save(gcProfile)
body.put("newJvmGcProfile", gcProfile.name)
}
if (resolutionRatio!= null) {
body.put("oldResolutionRatio", RendererSettings.resolutionRatio.getValue())
RendererSettings.resolutionRatio.save(resolutionRatio)
body.put("newResolutionRatio", resolutionRatio)
}
if (gameSource!= null) {
body.put("oldGameDownloadSource", LauncherSettings.gameDownloadSource.getValue().name)
LauncherSettings.gameDownloadSource.save(gameSource)
body.put("newGameDownloadSource", gameSource.name)
}
if (addonSource!= null) {
body.put("oldAddonDownloadSource", LauncherSettings.addonPlatformSource.getValue().name)
LauncherSettings.addonPlatformSource.save(addonSource)
body.put("newAddonDownloadSource", addonSource.name)
}
return okResult("启动器全局设置已更新", body)
}
}

/** 切换当前选中的实例（版本） */
object SelectInstanceTool: AgentTool {
override val name: String = "select_instance"
override val description: String = "把指定实例设为当前选中实例（启动器主界面与启动游戏默认使用的实例）。只切换选择，不删除、不修改任何文件。"
override val parametersSchema: JsonObject = objectSchema(
required = listOf("instance"),
properties = mapOf("instance" to stringSchema("实例名称"))
)
override val riskLevel: RiskLevel = RiskLevel.LOW_RISK_WRITE

override suspend fun execute(args: JsonObject): ToolResult {
val requested = args.optText("instance")?: return failResult("缺少必填参数：instance")
val version = resolveVersion(requested)?: return notFoundResult(requested)
if (!VersionsManager.saveVersion(version)) {
return failResult("实例「${version.getVersionName()}」无效，无法设为当前实例。")
}
return okResult("当前实例已切换为「${version.getVersionName()}」", JsonObject().apply {
put("instance", version.getVersionName())
})
}
}

/** 删除实例（版本），危险操作：schema 与执行层双重确认 */
object DeleteInstanceTool: AgentTool {
override val name: String = "delete_instance"
override val description: String =
"永久删除指定实例的整个版本文件夹（含该实例的存档、模组与配置，版本隔离时尤其注意），不可恢复。" +
"必须传 confirm=true，且调用前必须已在对话中得到用户明确确认。不能删除当前选中的实例，也不能删除最后一个实例。"
override val parametersSchema: JsonObject = objectSchema(
required = listOf("instance", "confirm"),
properties = mapOf(
"instance" to stringSchema("要删除的实例名称"),
"confirm" to booleanSchema("必须为 true：表示用户已在对话中明确确认删除", default = false)
)
)
override val riskLevel: RiskLevel = RiskLevel.HIGH_RISK_WRITE

override fun confirmText(args: JsonObject): String {
val instance = args.optText("instance").orEmpty()
return "将永久删除实例「$instance」的整个版本文件夹（存档、模组、配置一并删除），不可恢复！"
}

override fun affectedPaths(args: JsonObject): List<String> {
val version = resolveVersion(args.optText("instance"))?: return emptyList()
return listOf(version.getVersionPath().absolutePath)
}

override suspend fun execute(args: JsonObject): ToolResult {
if (args.optBoolean("confirm")!= true) {
return failResult("删除实例必须传 confirm=true，且调用前必须已在对话中得到用户明确确认。")
}
val requested = args.optText("instance")?: return failResult("缺少必填参数：instance")
val version = resolveVersion(requested)?: return notFoundResult(requested)
val all = allVersions()
if (all.size <= 1) {
return failResult("「${version.getVersionName()}」是唯一已安装的实例，不能删除。")
}
val current = VersionsManager.currentVersion.value
if (current!= null && current.getVersionName() == version.getVersionName()) {
return failResult("「${version.getVersionName()}」是当前选中的实例，请先用 select_instance 切换到其他实例再删除。")
}
val path = version.getVersionPath().absolutePath
VersionsManager.deleteVersion(version)
return okResult("实例「${version.getVersionName()}」已删除", JsonObject().apply {
put("instance", version.getVersionName())
put("deletedPath", path)
})
}
}

/** 删除单个模组文件，危险操作：双重确认 */
object DeleteModTool: AgentTool {
override val name: String = "delete_mod"
override val description: String =
"永久删除指定实例 mods 目录中的一个模组文件（启用或.disabled 状态均可），不可恢复。" +
"必须传 confirm=true，且调用前必须已在对话中得到用户明确确认。只删 mods 目录内文件，不碰存档与其他目录。"
override val parametersSchema: JsonObject = objectSchema(
required = listOf("file", "confirm"),
properties = mapOf(
"instance" to stringSchema("实例名称；省略则使用当前实例"),
"file" to stringSchema("mods 目录中的文件名，例如 sodium.jar 或 sodium.jar.disabled"),
"confirm" to booleanSchema("必须为 true：表示用户已在对话中明确确认删除", default = false)
)
)
override val riskLevel: RiskLevel = RiskLevel.HIGH_RISK_WRITE

override fun confirmText(args: JsonObject): String {
val file = args.optText("file").orEmpty()
val instance = args.optText("instance")?: "当前实例"
return "将永久删除实例「$instance」中的模组文件「$file」，不可恢复！"
}

override suspend fun execute(args: JsonObject): ToolResult {
if (args.optBoolean("confirm")!= true) {
return failResult("删除模组必须传 confirm=true，且调用前必须已在对话中得到用户明确确认。")
}
val version = resolveVersion(args.optText("instance"))?: return notFoundResult(args.optText("instance"))
val raw = args.optText("file")?.trim().orEmpty()
if (raw.isBlank() || raw.contains('/') || raw.contains('\\') || File(raw).isAbsolute) {
return failResult("file 必须是 mods 目录内的纯文件名，不能包含路径。")
}
val dir = modsDir(version).canonicalFile
if (!dir.isDirectory) return failResult("实例 mods 目录不存在：${dir.absolutePath}")
val target = File(dir, raw)
val canonical = runCatching { target.canonicalFile}.getOrNull()
?: return failResult("无法解析目标文件路径。")
if (!canonical.toPath().startsWith(dir.toPath())) return failResult("路径越界，已拒绝。")
if (!canonical.isFile) return failResult("模组文件不存在：$raw（可用 list_mods 查看确切文件名）")
val size = canonical.length()
if (!canonical.delete()) return failResult("删除失败：$raw")
return okResult("模组「$raw」已从实例「${version.getVersionName()}」删除", JsonObject().apply {
put("instance", version.getVersionName())
put("file", raw)
put("sizeBytes", size)
})
}
}

/** 查看账号列表与当前账号（只读，绝不输出任何令牌/凭据） */
object GetAccountsTool: AgentTool {
override val name: String = "get_accounts"
override val description: String =
"列出启动器内已保存的账号（用户名、账号类型、是否为当前账号）。只读；出于安全，永远不会返回访问令牌、刷新令牌或密码等凭据。"
override val parametersSchema: JsonObject = objectSchema()
override val riskLevel: RiskLevel = RiskLevel.READ_ONLY

override suspend fun execute(args: JsonObject): ToolResult {
val accounts = AccountsManager.accountsFlow.value
val current = AccountsManager.currentAccountFlow.value
val body = JsonObject().apply {
add("accounts", JsonArray().apply {
accounts.forEach { account ->
add(JsonObject().apply {
put("username", account.username)
put("accountType", account.accountType?: "unknown")
put("isCurrent", current!= null && account.uniqueUUID == current.uniqueUUID)
})
}
})
put("currentUsername", current?.username)
}
return okResult("共 ${accounts.size} 个账号，当前账号：${current?.username?: "（无）"}", body)
}
}

/** 切换当前账号（只调启动器既有逻辑，不接触凭据存储） */
object SwitchAccountTool: AgentTool {
override val name: String = "switch_account"
override val description: String =
"把当前账号切换为已保存账号中的一个（按用户名匹配）。只调用启动器既有的切换逻辑，不读取、不返回、不修改任何令牌或密码。"
override val parametersSchema: JsonObject = objectSchema(
required = listOf("account"),
properties = mapOf("account" to stringSchema("目标账号的用户名（用 get_accounts 查看）"))
)
override val riskLevel: RiskLevel = RiskLevel.HIGH_RISK_WRITE

override fun confirmText(args: JsonObject): String {
val account = args.optText("account").orEmpty()
return "将把当前账号切换为「$account」，之后启动游戏会使用该账号。"
}

override suspend fun execute(args: JsonObject): ToolResult {
val requested = args.optText("account")?: return failResult("缺少必填参数：account")
val accounts = AccountsManager.accountsFlow.value
if (accounts.isEmpty()) return failResult("启动器内没有已保存的账号。")
val target = accounts.firstOrNull { it.username.equals(requested, ignoreCase = true)}
?: accounts.firstOrNull { it.uniqueUUID == requested}
?: return failResult(
"账号「$requested」不存在。已保存账号：" +
accounts.joinToString("、") { it.username}
)
val old = AccountsManager.currentAccountFlow.value
if (old!= null && old.uniqueUUID == target.uniqueUUID) {
return okResult("「${target.username}」已经是当前账号", JsonObject().apply {
put("username", target.username)
})
}
AccountsManager.setCurrentAccount(target)
return okResult("当前账号已切换为「${target.username}」", JsonObject().apply {
put("oldUsername", old?.username)
put("newUsername", target.username)
put("accountType", target.accountType?: "unknown")
})
}
}

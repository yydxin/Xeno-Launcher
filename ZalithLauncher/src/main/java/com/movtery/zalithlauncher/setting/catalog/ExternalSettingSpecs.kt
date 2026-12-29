/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.setting.catalog

import com.movtery.noteweaver.NoteWeaverPlaybackMode
import com.tencent.mmkv.MMKV
import com.movtery.noteweaver.audio.effects.MasterEffectsConfig

/** 文件管理器（含回收站与内置编辑器）设置。存储：独立 MMKV `zalith_file_manager`。 */
object FileManagerSettingSpecs {
    private val store: () -> MMKV = { SettingStores.fileManager() }
    private const val STORAGE = SettingStorageId.FILE_MANAGER

    /** 是否显示隐藏文件 */
    val showHidden = MmkvBooleanSpec(
        owner = "FmConfig.showHidden", key = "show_hidden", defaultValue = true,
        page = SettingsPage.FILE_MANAGER, description = "文件管理器：是否显示隐藏文件",
        storeProvider = store, storageId = STORAGE
    )

    /** 文件列表排序字段（SortField.name） */
    val sortField = MmkvStringSpec(
        owner = "FmConfig.sortField", key = "sort_field", defaultValue = "NAME",
        page = SettingsPage.FILE_MANAGER, description = "文件管理器：主列表排序字段",
        storeProvider = store, storageId = STORAGE, note = "取值为 FmConfig.SortField 枚举名。"
    )

    /** 文件列表是否升序 */
    val sortAscending = MmkvBooleanSpec(
        owner = "FmConfig.sortAscending", key = "sort_ascending", defaultValue = true,
        page = SettingsPage.FILE_MANAGER, description = "文件管理器：主列表是否升序排序",
        storeProvider = store, storageId = STORAGE
    )

    /** 文件列表是否目录优先 */
    val folderFirst = MmkvBooleanSpec(
        owner = "FmConfig.folderFirst", key = "folder_first", defaultValue = true,
        page = SettingsPage.FILE_MANAGER, description = "文件管理器：主列表是否目录优先",
        storeProvider = store, storageId = STORAGE
    )

    /** 回收站排序字段（TrashSortField.name） */
    val trashSortField = MmkvStringSpec(
        owner = "FmConfig.trashSortField", key = "trash_sort_field", defaultValue = "DELETED",
        page = SettingsPage.FILE_TRASH, description = "文件管理器：回收站列表排序字段",
        storeProvider = store, storageId = STORAGE, note = "取值为 FmConfig.TrashSortField 枚举名。"
    )

    /** 回收站是否升序 */
    val trashSortAscending = MmkvBooleanSpec(
        owner = "FmConfig.trashSortAscending", key = "trash_sort_ascending", defaultValue = false,
        page = SettingsPage.FILE_TRASH, description = "文件管理器：回收站列表是否升序排序",
        storeProvider = store, storageId = STORAGE
    )

    /** 回收站是否目录优先 */
    val trashFolderFirst = MmkvBooleanSpec(
        owner = "FmConfig.trashFolderFirst", key = "trash_folder_first", defaultValue = true,
        page = SettingsPage.FILE_TRASH, description = "文件管理器：回收站列表是否目录优先",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器自动换行 */
    val editorWordwrap = MmkvBooleanSpec(
        owner = "FmConfig.editorWordwrap", key = "editor_wordwrap", defaultValue = true,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：自动换行",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器代码补全 */
    val editorCompletionEnabled = MmkvBooleanSpec(
        owner = "FmConfig.editorCompletionEnabled", key = "editor_completion", defaultValue = true,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：代码补全开关",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器显示行号 */
    val editorLineNumber = MmkvBooleanSpec(
        owner = "FmConfig.editorLineNumber", key = "editor_line_number", defaultValue = true,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：显示行号",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器当前行高亮 */
    val editorHighlightLine = MmkvBooleanSpec(
        owner = "FmConfig.editorHighlightLine", key = "editor_highlight_line", defaultValue = true,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：当前行高亮",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器显示不可见字符 */
    val editorNonPrintable = MmkvBooleanSpec(
        owner = "FmConfig.editorNonPrintable", key = "editor_non_printable", defaultValue = false,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：显示不可见字符",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器字号（px，0 表示未设置使用默认值） */
    val editorFontSize = MmkvFloatSpec(
        owner = "FmConfig.editorFontSize", key = "editor_font_size", defaultValue = 0f,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：字号（px，0 表示使用默认值）",
        storeProvider = store, storageId = STORAGE, note = "0f 表示未设置，由编辑器使用默认字号。"
    )

    /** 编辑器搜索区分大小写 */
    val editorSearchMatchCase = MmkvBooleanSpec(
        owner = "FmConfig.editorSearchMatchCase", key = "editor_search_match_case", defaultValue = false,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：搜索区分大小写",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器搜索全字匹配 */
    val editorSearchWholeWord = MmkvBooleanSpec(
        owner = "FmConfig.editorSearchWholeWord", key = "editor_search_whole_word", defaultValue = false,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：搜索全字匹配",
        storeProvider = store, storageId = STORAGE
    )

    /** 编辑器搜索正则表达式 */
    val editorSearchRegex = MmkvBooleanSpec(
        owner = "FmConfig.editorSearchRegex", key = "editor_search_regex", defaultValue = false,
        page = SettingsPage.FILE_EDITOR, description = "文件管理器编辑器：搜索使用正则表达式",
        storeProvider = store, storageId = STORAGE
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<SettingDescriptor> = listOf(showHidden, sortField, sortAscending, folderFirst, trashSortField, trashSortAscending, trashFolderFirst, editorWordwrap, editorCompletionEnabled, editorLineNumber, editorHighlightLine, editorNonPrintable, editorFontSize, editorSearchMatchCase, editorSearchWholeWord, editorSearchRegex)
}

/** NoteWeaver 音频设置。存储：独立 MMKV `note_weaver`。 */
object NoteWeaverSettingSpecs {
    private val store: () -> MMKV = { SettingStores.noteWeaver() }
    private const val STORAGE = SettingStorageId.NOTE_WEAVER

    /** 效果参数默认值来自 noteweaver 库，保持与库定义一致。 */
    val defaults: MasterEffectsConfig by lazy { MasterEffectsConfig() }

    /** 播放音量（0..1） */
    val volume = MmkvFloatSpec(
        owner = "NoteWeaverConfig.volume", key = "volume", defaultValue = 1f,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：播放音量",
        storeProvider = store, storageId = STORAGE, rangeText = "0.0..1.0",
        note = "读写时均 coerceIn(0f, 1f)。"
    )

    /** 播放模式（NoteWeaverPlaybackMode.name） */
    val playbackMode = MmkvStringSpec(
        owner = "NoteWeaverConfig.playbackMode", key = "playback_mode",
        defaultValue = NoteWeaverPlaybackMode.SEQUENTIAL.name,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：播放模式",
        storeProvider = store, storageId = STORAGE,
        note = "存枚举名；非法值回退 SEQUENTIAL。"
    )

    /** 滤波器开关 */
    val filterEnabled = MmkvBooleanSpec(
        owner = "NoteWeaverConfig.filterEnabled", key = "filter_enabled",
        defaultValue = defaults.filter.enabled,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：滤波器开关",
        storeProvider = store, storageId = STORAGE
    )

    /** 低通截止频率 */
    val lowpassHz = MmkvFloatSpec(
        owner = "NoteWeaverConfig.lowpassHz", key = "lowpass_hz",
        defaultValue = defaults.filter.lowpassHz,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：低通滤波截止频率",
        storeProvider = store, storageId = STORAGE
    )

    /** 高通截止频率 */
    val highpassHz = MmkvFloatSpec(
        owner = "NoteWeaverConfig.highpassHz", key = "highpass_hz",
        defaultValue = defaults.filter.highpassHz,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：高通滤波截止频率",
        storeProvider = store, storageId = STORAGE
    )

    /** 回声开关 */
    val echoEnabled = MmkvBooleanSpec(
        owner = "NoteWeaverConfig.echoEnabled", key = "echo_enabled",
        defaultValue = defaults.echo.enabled,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：回声效果开关",
        storeProvider = store, storageId = STORAGE
    )

    /** 回声延迟（毫秒） */
    val echoDelayMs = MmkvFloatSpec(
        owner = "NoteWeaverConfig.echoDelayMs", key = "echo_delay_ms",
        defaultValue = defaults.echo.delayMs,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：回声延迟（毫秒）",
        storeProvider = store, storageId = STORAGE
    )

    /** 回声反馈 */
    val echoFeedback = MmkvFloatSpec(
        owner = "NoteWeaverConfig.echoFeedback", key = "echo_feedback",
        defaultValue = defaults.echo.feedback,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：回声反馈强度",
        storeProvider = store, storageId = STORAGE
    )

    /** 回声湿声比例 */
    val echoWet = MmkvFloatSpec(
        owner = "NoteWeaverConfig.echoWet", key = "echo_wet",
        defaultValue = defaults.echo.wet,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：回声湿声比例",
        storeProvider = store, storageId = STORAGE
    )

    /** 混响开关 */
    val reverbEnabled = MmkvBooleanSpec(
        owner = "NoteWeaverConfig.reverbEnabled", key = "reverb_enabled",
        defaultValue = defaults.reverb.enabled,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：混响效果开关",
        storeProvider = store, storageId = STORAGE
    )

    /** 混响房间大小 */
    val reverbRoomSize = MmkvFloatSpec(
        owner = "NoteWeaverConfig.reverbRoomSize", key = "reverb_room",
        defaultValue = defaults.reverb.roomSize,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：混响房间大小",
        storeProvider = store, storageId = STORAGE
    )

    /** 混响阻尼 */
    val reverbDamping = MmkvFloatSpec(
        owner = "NoteWeaverConfig.reverbDamping", key = "reverb_damping",
        defaultValue = defaults.reverb.damping,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：混响阻尼",
        storeProvider = store, storageId = STORAGE
    )

    /** 混响湿声比例 */
    val reverbWet = MmkvFloatSpec(
        owner = "NoteWeaverConfig.reverbWet", key = "reverb_wet",
        defaultValue = defaults.reverb.wet,
        page = SettingsPage.NOTE_WEAVER, description = "NoteWeaver：混响湿声比例",
        storeProvider = store, storageId = STORAGE
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<SettingDescriptor> = listOf(volume, playbackMode, filterEnabled, lowpassHz, highpassHz, echoEnabled, echoDelayMs, echoFeedback, echoWet, reverbEnabled, reverbRoomSize, reverbDamping, reverbWet)
}

/** Dango Music 音乐播放器设置。存储：SharedPreferences `dango_music`。 */
object MusicSettingSpecs {
    /** 当前音源（MusicSource.key） */
    val source = PrefsStringSpec(
        owner = "MusicPlayerController.source", key = "source", defaultValue = "netease",
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：当前音源",
        prefsName = SettingStorageId.MUSIC_PREFS,
        note = "取值为 MusicSource.key（netease/qq/kugou）；非法值回退 NETEASE。"
    )

    /** 默认音质（AudioQuality.name） */
    val quality = PrefsStringSpec(
        owner = "MusicPlayerController.quality", key = "quality", defaultValue = "HIGH",
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：默认音质档位",
        prefsName = SettingStorageId.MUSIC_PREFS,
        note = "取值为 AudioQuality.name；非法值回退 HIGH。"
    )

    /** 播放模式（MusicPlayMode.name） */
    val playMode = PrefsStringSpec(
        owner = "MusicPlayerController.playMode", key = "play_mode", defaultValue = "SEQUENCE",
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：播放模式",
        prefsName = SettingStorageId.MUSIC_PREFS,
        note = "取值为 MusicPlayMode.name；非法值回退 SEQUENCE。"
    )

    /** 状态栏胶囊（音乐岛）开关 */
    val islandEnabled = PrefsBooleanSpec(
        owner = "MusicPlayerController.islandEnabled", key = "island_enabled", defaultValue = true,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：状态栏胶囊显示",
        prefsName = SettingStorageId.MUSIC_PREFS
    )

    /** 状态栏胶囊歌词开关 */
    val islandLyricsEnabled = PrefsBooleanSpec(
        owner = "MusicPlayerController.islandLyricsEnabled", key = "island_lyrics", defaultValue = true,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：状态栏胶囊显示歌词",
        prefsName = SettingStorageId.MUSIC_PREFS
    )

    /** 灵动岛胶囊大小（0.2–1.0，1.0 为原始大小） */
    val islandScale = PrefsFloatSpec(
        owner = "MusicPlayerController.islandScale", key = "island_scale", defaultValue = 1f,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：灵动岛胶囊大小",
        prefsName = SettingStorageId.MUSIC_PREFS, rangeText = "0.2..1.0"
    )

    /** 播放器窗口大小（0.6–1.0） */
    val overlayScale = PrefsFloatSpec(
        owner = "MusicPlayerController.overlayScale", key = "overlay_scale", defaultValue = 1f,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：播放器窗口大小",
        prefsName = SettingStorageId.MUSIC_PREFS, rangeText = "0.6..1.0"
    )

    /** 灵动岛长按拖动开关 */
    val islandDragEnabled = PrefsBooleanSpec(
        owner = "MusicPlayerController.islandDragEnabled", key = "island_drag", defaultValue = true,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：灵动岛长按拖动",
        prefsName = SettingStorageId.MUSIC_PREFS
    )

    /** 灵动岛拖动位置横向偏移（dp） */
    val islandOffsetX = PrefsFloatSpec(
        owner = "MusicPlayerController.islandOffsetX", key = "island_offset_x", defaultValue = 0f,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：灵动岛位置横向偏移",
        prefsName = SettingStorageId.MUSIC_PREFS, rangeText = "-400.0..400.0"
    )

    /** 灵动岛拖动位置纵向偏移（dp） */
    val islandOffsetY = PrefsFloatSpec(
        owner = "MusicPlayerController.islandOffsetY", key = "island_offset_y", defaultValue = 0f,
        page = SettingsPage.MUSIC_PLAYER, description = "音乐播放器：灵动岛位置纵向偏移",
        prefsName = SettingStorageId.MUSIC_PREFS, rangeText = "-10.0..340.0"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<SettingDescriptor> = listOf(source, quality, playMode, islandEnabled, islandLyricsEnabled, islandScale, overlayScale, islandDragEnabled, islandOffsetX, islandOffsetY)
}

/** 运行期持久化状态（无用户设置页，但同样属于需要集中登记的数据键）。 */
object RuntimeStateSettingSpecs {
    private val launcherStore: () -> MMKV = { SettingStores.launcher() }

    /** 上次已展示结算报告的上月赞助者月份标识 */
    val lastSponsorReportMonth = MmkvStringSpec(
        owner = "SponsorPrefs.lastReportMonth", key = "lastSponsorReportMonth", defaultValue = "",
        page = SettingsPage.INTERNAL, description = "赞助者结算报告：上次已展示的月份标识",
        storeProvider = launcherStore
    )

    /** 引导进度：主界面引导已播放版本 */
    val guideVersionMain = MmkvIntSpec(
        owner = "GuideProgress.versionMain", key = "version_Main", defaultValue = 0,
        page = SettingsPage.INTERNAL, description = "引导进度：主界面引导已播放版本",
        storeProvider = { SettingStores.guide() }, storageId = SettingStorageId.GUIDE
    )

    /** 引导进度：控制布局编辑器引导已播放版本 */
    val guideVersionEditor = MmkvIntSpec(
        owner = "GuideProgress.versionEditor", key = "version_Editor", defaultValue = 0,
        page = SettingsPage.INTERNAL, description = "引导进度：控制布局编辑器引导已播放版本",
        storeProvider = { SettingStores.guide() }, storageId = SettingStorageId.GUIDE
    )

    /** 引导进度：摇杆事件引导已播放版本 */
    val guideVersionJoystickEvents = MmkvIntSpec(
        owner = "GuideProgress.versionJoystickEvents", key = "version_JoystickEvents", defaultValue = 0,
        page = SettingsPage.INTERNAL, description = "引导进度：摇杆事件引导已播放版本",
        storeProvider = { SettingStores.guide() }, storageId = SettingStorageId.GUIDE
    )

    /** 旧版引导进度：主界面是否播放过 */
    val guideStartedMainLegacy = MmkvBooleanSpec(
        owner = "GuideProgress.startedMainLegacy", key = "started_Main", defaultValue = false,
        page = SettingsPage.INTERNAL, description = "引导进度（旧版兼容）：主界面是否播放过",
        storeProvider = { SettingStores.guide() }, storageId = SettingStorageId.GUIDE,
        note = "旧版布尔键，仅在 version_Main 未写入时读取并折算为版本 1；不再写入。"
    )

    /** 旧版引导进度：控制布局编辑器是否播放过 */
    val guideStartedEditorLegacy = MmkvBooleanSpec(
        owner = "GuideProgress.startedEditorLegacy", key = "started_Editor", defaultValue = false,
        page = SettingsPage.INTERNAL, description = "引导进度（旧版兼容）：控制布局编辑器是否播放过",
        storeProvider = { SettingStores.guide() }, storageId = SettingStorageId.GUIDE,
        note = "旧版布尔键，仅在 version_Editor 未写入时读取并折算为版本 1；不再写入。"
    )

    /** 主页卡片网格布局快照（JSON） */
    val homeCardLayout = MmkvStringSpec(
        owner = "HomeGridStore.layout", key = "homeCardLayout", defaultValue = "",
        page = SettingsPage.INTERNAL, description = "主页卡片网格布局快照（Gson JSON）",
        storeProvider = { SettingStores.homeGrid() }, storageId = SettingStorageId.HOME_GRID
    )

    /** 主页服务器卡片记录（JSON） */
    val homeServerCards = MmkvStringSpec(
        owner = "ServerCardManager.records", key = "serverCards", defaultValue = "",
        page = SettingsPage.INTERNAL, description = "主页服务器卡片记录（JSON）",
        storeProvider = { SettingStores.homeServerCards() }, storageId = SettingStorageId.HOME_SERVER_CARDS
    )

    /** 主页版本卡片记录（JSON） */
    val homeVersionCards = MmkvStringSpec(
        owner = "VersionCardManager.records", key = "versionCards", defaultValue = "",
        page = SettingsPage.INTERNAL, description = "主页版本卡片记录（JSON）",
        storeProvider = { SettingStores.homeVersionCards() }, storageId = SettingStorageId.HOME_VERSION_CARDS
    )

    /** Vulkan 能力检测结果缓存（JSON） */
    val vulkanCheckRecord = MmkvNullableStringSpec(
        owner = "VulkanCheckerViewModel.record", key = "vulkanCheckRecord", defaultValue = null,
        page = SettingsPage.INTERNAL, description = "Vulkan 能力检测结果缓存（JSON）",
        storeProvider = launcherStore
    )

    /** 已同意的用户协议版本 */
    val acceptedAgreementVersion = MmkvNullableStringSpec(
        owner = "SplashActivity.acceptedAgreementVersion", key = "acceptedAgreementVersion", defaultValue = null,
        page = SettingsPage.INTERNAL, description = "已同意的用户协议版本标识",
        storeProvider = launcherStore
    )

    /** 游戏实时更新通知展示的游戏版本标签 */
    val gameLiveUpdateVersionLabel = PrefsNullableStringSpec(
        owner = "GameService.gameVersionLabel", key = "game_version_label", defaultValue = null,
        page = SettingsPage.INTERNAL, description = "游戏实时更新通知展示的游戏版本标签",
        prefsName = SettingStorageId.GAME_LIVE_UPDATE_PREFS
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<SettingDescriptor> = listOf(lastSponsorReportMonth, guideVersionMain, guideVersionEditor, guideVersionJoystickEvents, guideStartedMainLegacy, guideStartedEditorLegacy, homeCardLayout, homeServerCards, homeVersionCards, vulkanCheckRecord, acceptedAgreementVersion, gameLiveUpdateVersionLabel)
}

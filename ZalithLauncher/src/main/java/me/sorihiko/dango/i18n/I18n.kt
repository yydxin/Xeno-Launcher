/*
 * DangoMusic - Copyright (C) Sorihiko and contributors
 * https://github.com/Sorihiko/DangoMusic
 *
 * Android adaptation for XenoLauncher: only the strings the ported music
 * core references are kept, defaulting to Chinese.
 * Licensed under GPL-3.0 (see the DangoMusic project).
 */

package me.sorihiko.dango.i18n

import java.util.Locale

/** DangoMusic 文案的最小适配（移植的音乐核心只引用了极少数文案）。 */
object I18n {
    const val ENGLISH = 0
    const val CHINESE = 1

    @Volatile var language = CHINESE
        set(value) { field = value.coerceIn(ENGLISH, CHINESE) }

    private val chinese = mapOf(
        "Cloud drive" to "云盘",
        "Unknown album" to "未知专辑",
    )

    fun text(source: String): String =
        if (language == CHINESE) chinese[source] ?: source else source

    fun format(source: String, vararg args: Any): String =
        String.format(Locale.ROOT, text(source), *args)
}

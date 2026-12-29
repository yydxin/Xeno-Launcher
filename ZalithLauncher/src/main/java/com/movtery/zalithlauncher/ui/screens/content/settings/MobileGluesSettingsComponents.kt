/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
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

package com.movtery.zalithlauncher.ui.screens.content.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.renderer.mobileglues.MobileGluesConfig
import com.movtery.zalithlauncher.game.renderer.mobileglues.MobileGluesGlslCachePolicy
import com.movtery.zalithlauncher.game.renderer.mobileglues.MobileGluesConfigDebugLog
import com.movtery.zalithlauncher.ui.components.SimpleTextSlider
import com.movtery.zalithlauncher.ui.components.SliderValueEditDialog
import com.movtery.zalithlauncher.game.renderer.mobileglues.MobileGluesDiagnostics
import com.movtery.zalithlauncher.ui.components.TitleAndSummary
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCard
import java.text.DateFormat
import java.util.Date

/** Only dialog visibility is local; every value, including the drag preview, comes from StateFlow. */
@Composable
internal fun MobileGluesCacheSettingsCard(
    value: Int,
    enabled: Boolean,
    onPreview: (Int) -> Unit,
    onCommit: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    val title = stringResource(R.string.mg_max_cache_title)
    val range = MobileGluesGlslCachePolicy.MIN_MB.toFloat()..MobileGluesGlslCachePolicy.MAX_MB.toFloat()
    SettingsCard(modifier = Modifier.fillMaxWidth(), position = CardPosition.Bottom) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TitleAndSummary(title = title, summary = stringResource(R.string.mg_max_cache_fixed_summary))
            SimpleTextSlider(
                modifier = Modifier.fillMaxWidth(),
                value = MobileGluesConfigDebugLog.valueToSlider(value),
                enabled = enabled,
                shorter = true,
                toInt = true,
                suffix = stringResource(R.string.mg_unit_mb),
                valueRange = range,
                steps = MobileGluesGlslCachePolicy.MAX_MB - MobileGluesGlslCachePolicy.MIN_MB - 1,
                fineTuningControl = true,
                fineTuningStep = 1f,
                onValueChange = { onPreview(MobileGluesConfigDebugLog.sliderToValue(it)) },
                onValueChangeFinished = onCommit,
                onTextClick = { editing = true }
            )
        }
    }
    if (editing && enabled) {
        SliderValueEditDialog(
            onDismissRequest = { editing = false },
            title = title,
            valueRange = range,
            value = value.toFloat(),
            intCheck = true,
            onValueChange = { onPreview(MobileGluesConfigDebugLog.sliderToValue(it)) },
            onValueChangeFinished = onCommit
        )
    }
}

/**
 * 下拉选项：value 为写入 config.json 的整数，labelRes 为界面文案。
 * labelArgs 用于 GL 版本这类由两个数字拼接的文案。
 */
internal data class IntOption(
    val value: Int,
    @StringRes val labelRes: Int,
    val labelArgs: List<Int> = emptyList()
)

internal val angleOptions = listOf(
    IntOption(MobileGluesConfig.ANGLE_DISABLE_IF_POSSIBLE, R.string.mg_angle_mode_disable_if_possible),
    IntOption(MobileGluesConfig.ANGLE_ENABLE_IF_POSSIBLE, R.string.mg_angle_mode_enable_if_possible),
    IntOption(MobileGluesConfig.ANGLE_FORCE_DISABLE, R.string.mg_angle_mode_force_disable),
    IntOption(MobileGluesConfig.ANGLE_FORCE_ENABLE, R.string.mg_angle_mode_force_enable)
)

internal val noErrorOptions = listOf(
    IntOption(MobileGluesConfig.NO_ERROR_AUTO, R.string.mg_noerror_auto),
    IntOption(MobileGluesConfig.NO_ERROR_DISABLE, R.string.mg_noerror_disable),
    IntOption(MobileGluesConfig.NO_ERROR_LEVEL_1, R.string.mg_noerror_level1),
    IntOption(MobileGluesConfig.NO_ERROR_LEVEL_2, R.string.mg_noerror_level2)
)

/**
 * MobileGlues 会把 34..39 夹取为 33，因此只列出有效档位。
 */
internal val glVersionOptions = listOf(
    IntOption(MobileGluesConfig.GL_VERSION_DEFAULT, R.string.mg_gl_version_default),
    IntOption(32, R.string.mg_gl_version_value, listOf(3, 2)),
    IntOption(33, R.string.mg_gl_version_value, listOf(3, 3)),
    IntOption(40, R.string.mg_gl_version_value, listOf(4, 0)),
    IntOption(41, R.string.mg_gl_version_value, listOf(4, 1)),
    IntOption(42, R.string.mg_gl_version_value, listOf(4, 2)),
    IntOption(43, R.string.mg_gl_version_value, listOf(4, 3)),
    IntOption(44, R.string.mg_gl_version_value, listOf(4, 4)),
    IntOption(45, R.string.mg_gl_version_value, listOf(4, 5)),
    IntOption(46, R.string.mg_gl_version_value, listOf(4, 6))
)

internal val fsrOptions = listOf(
    IntOption(MobileGluesConfig.FSR_DISABLED, R.string.mg_fsr_disabled),
    IntOption(MobileGluesConfig.FSR_ULTRA_QUALITY, R.string.mg_fsr_ultra_quality),
    IntOption(MobileGluesConfig.FSR_QUALITY, R.string.mg_fsr_quality),
    IntOption(MobileGluesConfig.FSR_BALANCED, R.string.mg_fsr_balanced),
    IntOption(MobileGluesConfig.FSR_PERFORMANCE, R.string.mg_fsr_performance)
)

internal val depthClearOptions = listOf(
    IntOption(MobileGluesConfig.DEPTH_CLEAR_DISABLED, R.string.mg_depth_clear_disabled),
    IntOption(MobileGluesConfig.DEPTH_CLEAR_MODE_1, R.string.mg_depth_clear_mode1),
    IntOption(MobileGluesConfig.DEPTH_CLEAR_MODE_2, R.string.mg_depth_clear_mode2)
)

/**
 * 整数下拉卡片：复用设置页已有的 ListSettingsCard（不依赖设置单元，直接回调值）。
 */
@Composable
internal fun IntOptionSettingsCard(
    value: Int,
    options: List<IntOption>,
    title: String,
    summary: String,
    position: CardPosition,
    onValueChange: (Int) -> Unit,
    enabled: Boolean = true
) {
    ListSettingsCard(
        modifier = Modifier.fillMaxWidth(),
        items = options,
        enabled = enabled,
        currentId = value.toString(),
        defaultId = options.first().value.toString(),
        title = title,
        position = position,
        summary = summary,
        getItemText = { option -> stringResource(option.labelRes, *option.labelArgs.toTypedArray()) },
        getItemId = { option -> option.value.toString() },
        onValueChange = { option -> onValueChange(option.value) }
    )
}

/**
 * 状态卡中的一行：标题 + 值；异常值使用主题的 error 色。
 */
@Composable
internal fun DiagnosticRow(
    title: String,
    value: String,
    isError: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            modifier = if (isError) Modifier else Modifier.alpha(0.7f),
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (isError) MaterialTheme.colorScheme.error else LocalContentColor.current
        )
    }
}

@Composable
internal fun issueText(issue: MobileGluesDiagnostics.Issue): String = when (issue) {
    MobileGluesDiagnostics.Issue.LIBRARY_MISSING -> stringResource(R.string.mg_issue_library_missing)
    MobileGluesDiagnostics.Issue.ABI_UNSUPPORTED -> stringResource(R.string.mg_issue_abi_unsupported)
    MobileGluesDiagnostics.Issue.GLES_UNKNOWN -> stringResource(R.string.mg_issue_gles_unknown)
    MobileGluesDiagnostics.Issue.GLES_TOO_LOW -> stringResource(R.string.mg_issue_gles_low)
    MobileGluesDiagnostics.Issue.CONFIG_MISSING -> stringResource(R.string.mg_issue_config_missing)
    MobileGluesDiagnostics.Issue.CONFIG_INVALID -> stringResource(R.string.mg_issue_config_invalid)
    MobileGluesDiagnostics.Issue.LOG_MISSING -> stringResource(R.string.mg_issue_log_missing)
    MobileGluesDiagnostics.Issue.INSPECTION_FAILED -> stringResource(R.string.mg_issue_inspection_failed)
}

internal fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return ""
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date(millis))
}

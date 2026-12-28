package com.movtery.zalithlauncher.ui.glass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import java.util.WeakHashMap

internal tailrec fun Context.glassActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.glassActivity()
    else -> null
}

private class NativeGlassEntry(val parent: CompositionContext, var enabled: Boolean)
private val nativeGlassHosts = WeakHashMap<Activity, NativeGlassEntry>()

/** Legacy View dialogs inherit live theme/config locals, but create their own window backdrop. */
@Composable
internal fun RegisterNativeGlassBridge() {
    val activity = LocalContext.current.glassActivity()
    val parent = rememberCompositionContext()
    val enabled = isGlassActive(GlassScope.Dialogs)
    val entry = remember(parent) { NativeGlassEntry(parent, enabled) }
    SideEffect { entry.enabled = enabled }
    DisposableEffect(activity, entry) {
        if (activity != null) nativeGlassHosts[activity] = entry
        onDispose { if (nativeGlassHosts[activity] === entry) nativeGlassHosts.remove(activity) }
    }
}

/** Main-thread onShow hook. No active launcher composition means the original native theme wins. */
fun installNativeGlass(dialog: AlertDialog) {
    val activity = dialog.context.glassActivity() ?: dialog.ownerActivity ?: return
    val entry = nativeGlassHosts[activity]?.takeIf { it.enabled } ?: return
    val content = dialog.window?.decorView?.findViewById<FrameLayout>(android.R.id.content) ?: return
    if (content.findViewWithTag<android.view.View>("xeno-native-glass") != null) return
    val backing = ComposeView(dialog.context).apply {
        tag = "xeno-native-glass"
        isClickable = false
        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setParentCompositionContext(entry.parent)
        setContent {
            GlassWindowBackdropHost {
                GlassSurface(
                    modifier = Modifier.fillMaxSize(), shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    scope = GlassScope.Dialogs
                ) {}
            }
        }
    }
    // 背景层不能 MATCH_PARENT：会把原生弹窗窗口撑满屏。先 0 尺寸，
    // 等弹窗内容量好尺寸再贴合内容大小。
    content.addView(backing, 0, FrameLayout.LayoutParams(0, 0))
    content.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
        val w = right - left
        val h = bottom - top
        if (w > 0 && h > 0 && (backing.width != w || backing.height != h)) {
            backing.layoutParams = FrameLayout.LayoutParams(w, h)
        }
    }
    dialog.window?.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
    styleNativeDialogButtons(dialog)
}

/** 原生弹窗按钮改苹果式胶囊：确认=主题按钮色，其余中性玻璃色。 */
private fun styleNativeDialogButtons(dialog: AlertDialog) {
    val context = dialog.context
    val density = context.resources.displayMetrics.density
    fun color(attr: Int, fallback: Int): Int = try {
        com.google.android.material.color.MaterialColors.getColor(context, attr, fallback)
    } catch (_: Exception) { fallback }
    val primaryContainer = color(
        com.google.android.material.R.attr.colorPrimaryContainer, AndroidColor.LTGRAY
    )
    val onPrimaryContainer = color(
        com.google.android.material.R.attr.colorOnPrimaryContainer, AndroidColor.BLACK
    )
    val surfaceVariant = color(
        com.google.android.material.R.attr.colorSurfaceVariant, AndroidColor.LTGRAY
    )
    val onSurface = color(
        com.google.android.material.R.attr.colorOnSurface, AndroidColor.BLACK
    )
    listOf(
        android.content.DialogInterface.BUTTON_POSITIVE to (primaryContainer to onPrimaryContainer),
        android.content.DialogInterface.BUTTON_NEGATIVE to (surfaceVariant to onSurface),
        android.content.DialogInterface.BUTTON_NEUTRAL to (surfaceVariant to onSurface)
    ).forEach { (which, colors) ->
        val button = dialog.getButton(which) ?: return@forEach
        button.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 50f * density
            setColor(colors.first)
        }
        button.setTextColor(colors.second)
        button.isAllCaps = false
        button.setPadding(
            (20 * density).toInt(), (10 * density).toInt(),
            (20 * density).toInt(), (10 * density).toInt()
        )
        (button.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
            params.marginStart = (6 * density).toInt()
            params.marginEnd = (6 * density).toInt()
            button.layoutParams = params
        }
    }
}

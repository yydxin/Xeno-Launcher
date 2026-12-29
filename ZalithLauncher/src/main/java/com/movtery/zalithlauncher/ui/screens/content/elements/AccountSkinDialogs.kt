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

package com.movtery.zalithlauncher.ui.screens.content.elements

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.movtery.zalithlauncher.ui.glass.GlassButton as Button
import androidx.compose.material3.CircularProgressIndicator
import com.movtery.zalithlauncher.ui.glass.GlassFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import com.movtery.zalithlauncher.ui.glass.glassPanelBackground
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.movtery.petlib.ArmModel
import com.movtery.petlib.PetAnimation
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.isLocalAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.wardrobe.EmptyCape
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.capeLocalRes
import com.movtery.zalithlauncher.game.account.wardrobe.toArmModel
import com.movtery.zalithlauncher.game.account.yggdrasil.PlayerProfile
import com.movtery.zalithlauncher.game.account.yggdrasil.findUsing
import com.movtery.zalithlauncher.game.account.yggdrasil.getFile
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.components.AppDialog
import com.movtery.zalithlauncher.ui.components.PetModelView
import com.movtery.zalithlauncher.ui.components.RadioCard
import com.movtery.zalithlauncher.ui.components.SimpleListDialog
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.screens.content.elements.ChangeSkin.SkinModel
import com.movtery.zalithlauncher.ui.screens.main.control_editor.InfoLayoutTextItem
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 更改皮肤流程需要让 uri 与皮肤模型深度绑定
 * 重置或者确认更改时，能更方便的处理数据
 */
sealed interface ChangeSkin {
    data object None : ChangeSkin

    data class ChangeSkinData(
        val cacheFile: File,
        val data: SkinModel
    ) : ChangeSkin

    /**
     * 重置离线皮肤
     */
    data object ResetSkin : ChangeSkin

    sealed interface SkinModel {
        /** 拒绝选择皮肤模型 */
        data object Rejected : SkinModel
        data class Model(val model: SkinModelType): SkinModel
        /** @return 获取模型类型 */
        fun getModelType(): SkinModelType = when (this) {
            is Rejected -> SkinModelType.STEVE
            is Model -> model
        }

        /** @return 获取模型类型 */
        fun getModelTypeNullable(): SkinModelType? = when (this) {
            is Rejected -> null
            is Model -> model
        }
    }
}

/**
 * 更改披风流程
 */
sealed interface ChangeCape {
    data object None : ChangeCape
    data class ChangeCapeData(
        val cape: PlayerProfile.Cape
    ) : ChangeCape
}

@Composable
fun ChangeSkinDialog(
    account: Account,
    availableCapes: List<PlayerProfile.Cape>? = null,
    skinState: ChangeSkin,
    onSkinStateChange: (ChangeSkin) -> Unit,
    capeState: ChangeCape,
    onCapeStateChange: (ChangeCape) -> Unit,
    isImportingSkin: Boolean,
    onSkinPicked: (Uri) -> Unit,
    onDismissRequest: () -> Unit,
    onResetSkin: () -> Unit,
    onApplySkin: (File, SkinModelType) -> Unit,
    onApplyCape: (PlayerProfile.Cape) -> Unit,
    onFetchCapes: () -> Unit
) {
    var showCapeSelector by remember { mutableStateOf(false) }

    var isFetchingCapes by remember { mutableStateOf(false) }

    var currentCapeToLoad by remember { mutableStateOf(EmptyCape) }
    var currentUsingCape by remember { mutableStateOf(EmptyCape) }

    LaunchedEffect(availableCapes) {
        if (account.isMicrosoftAccount()) {
            if (availableCapes != null) {
                isFetchingCapes = false
                val currentUsingCape0 = availableCapes.findUsing() ?: EmptyCape
                currentUsingCape = currentUsingCape0
                currentCapeToLoad = currentUsingCape0
            } else {
                isFetchingCapes = true
                onFetchCapes()
            }
        }
    }

    // 加载披风
    val previewCape by produceState<ByteArray?>(null, currentCapeToLoad, availableCapes) {
        if (!account.isMicrosoftAccount()) return@produceState

        value = withContext(Dispatchers.IO) {
            if (currentCapeToLoad != EmptyCape) {
                // 列表已加载完成才会走到这里
                runCatching {
                    currentCapeToLoad
                        .getFile(PathManager.DIR_ACCOUNT_CAPE)
                        .inputStream()
                        .use { it.readBytes() }
                }.getOrNull()
            } else if (availableCapes == null && account.getCapeFile().exists()) {
                // 列表就绪前若本地有缓存披风则优先显示，列表加载完或切换时更新 ↑
                runCatching {
                    account.getCapeFile()
                        .inputStream()
                        .use { it.readBytes() }
                }.getOrNull()
            } else {
                null
            }
        }
    }

    val skinPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let(onSkinPicked)
        }

    // 皮肤状态变化时重载预览皮肤
    val previewSkin by produceState<ByteArray?>(null, skinState) {
        value = withContext(Dispatchers.IO) {
            when (skinState) {
                ChangeSkin.None -> account.getSkinFile()
                    .takeIf { it.exists() }
                    ?.inputStream()
                    ?.use { it.readBytes() }
                is ChangeSkin.ChangeSkinData -> runCatching {
                    skinState.cacheFile
                        .inputStream()
                        .use { it.readBytes() }
                }.getOrNull()
                ChangeSkin.ResetSkin -> null
            }
        }
    }
    val previewArm = when (skinState) {
        ChangeSkin.None -> account.skinModelType.toArmModel()
        is ChangeSkin.ChangeSkinData -> skinState.data.getModelType().toArmModel()
        ChangeSkin.ResetSkin -> ArmModel.Classic
    }

    AppDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .padding(all = 16.dp)
                .heightIn(max = rememberDialogMaxHeight())
                .fillMaxHeight()
                .fillMaxWidth(0.6f),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(all = 6.dp)
                    .heightIn(max = (maxHeight - 12.dp).coerceAtMost(rememberDialogMaxHeight())),
                shape = MaterialTheme.shapes.extraLarge,
                color = cardColor(false),
                contentColor = onCardColor(),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f)
                                .glassPanelBackground(MaterialTheme.shapes.large, itemColor(false)),
                            contentAlignment = Alignment.Center
                        ) {
                            PetModelView(
                                modifier = Modifier.fillMaxSize(),
                                skin = previewSkin,
                                cape = previewCape,
                                arm = previewArm,
                                animation = PetAnimation.Walking,
                                animationSpeed = 0.8f,
                                gazeEnabled = false
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            //更换皮肤：选择皮肤图片文件
                            when (skinState) {
                                ChangeSkin.None, ChangeSkin.ResetSkin -> {
                                    InfoLayoutTextItem(
                                        modifier = Modifier.fillMaxWidth(),
                                        title = stringResource(R.string.account_change_skin),
                                        icon = {
                                            if (isImportingSkin) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    modifier = Modifier.size(22.dp),
                                                    painter = painterResource(R.drawable.ic_upload),
                                                    contentDescription = null
                                                )
                                            }
                                        },
                                        onClick = {
                                            skinPicker.launch(arrayOf("image/png"))
                                        },
                                        enabled = !isImportingSkin
                                    )
                                }

                                is ChangeSkin.ChangeSkinData -> {
                                    val model = skinState.data.getModelTypeNullable()

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.account_change_skin_arm_style),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        //选择样式
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            //粗臂
                                            RadioCard(
                                                selected = model == SkinModelType.STEVE,
                                                enabled = skinState.data !is SkinModel.Rejected,
                                                text = stringResource(R.string.account_change_skin_arm_wide),
                                                onClick = {
                                                    onSkinStateChange(
                                                        skinState.copy(
                                                            data = SkinModel.Model(SkinModelType.STEVE)
                                                        )
                                                    )
                                                }
                                            )
                                            //细臂
                                            RadioCard(
                                                selected = model == SkinModelType.ALEX,
                                                enabled = skinState.data !is SkinModel.Rejected,
                                                text = stringResource(R.string.account_change_skin_arm_slim),
                                                onClick = {
                                                    onSkinStateChange(
                                                        skinState.copy(
                                                            data = SkinModel.Model(SkinModelType.ALEX)
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            //仅微软账号支持更改披风
                            if (account.isMicrosoftAccount()) {
                                InfoLayoutTextItem(
                                    modifier = Modifier.fillMaxWidth(),
                                    title = if (isFetchingCapes) {
                                        stringResource(R.string.account_change_cape_fetch_all)
                                    } else {
                                        stringResource(R.string.account_change_cape)
                                    },
                                    icon = {
                                        if (isFetchingCapes) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                modifier = Modifier.size(22.dp),
                                                painter = painterResource(R.drawable.ic_styler),
                                                contentDescription = null
                                            )
                                        }
                                    },
                                    onClick = {
                                        showCapeSelector = true
                                    },
                                    enabled = !isFetchingCapes
                                )
                            }

                            //离线账号重置皮肤
                            if (account.isLocalAccount() && account.hasSkinFile && skinState != ChangeSkin.ResetSkin) {
                                InfoLayoutTextItem(
                                    modifier = Modifier.fillMaxWidth(),
                                    title = stringResource(R.string.generic_reset),
                                    icon = {
                                        Icon(
                                            modifier = Modifier.size(22.dp),
                                            painter = painterResource(R.drawable.ic_restart_alt),
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        onSkinStateChange(ChangeSkin.ResetSkin)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = onDismissRequest
                        ) {
                            Text(text = stringResource(R.string.generic_cancel))
                        }

                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = skinState != ChangeSkin.None || capeState != ChangeCape.None,
                            onClick = {
                                when (skinState) {
                                    is ChangeSkin.ChangeSkinData -> {
                                        onApplySkin(skinState.cacheFile, skinState.data.getModelType())
                                    }

                                    is ChangeSkin.ResetSkin -> {
                                        onResetSkin()
                                    }

                                    ChangeSkin.None -> {}
                                }

                                if (capeState is ChangeCape.ChangeCapeData) {
                                    onApplyCape(capeState.cape)
                                }

                                onDismissRequest()
                            }
                        ) {
                            Text(text = stringResource(R.string.generic_confirm))
                        }
                    }
                }
            }
        }
    }

    if (showCapeSelector) {
        //若当前未更改披风，则使用使用中的披风
        val cape = if (capeState is ChangeCape.ChangeCapeData) {
            capeState.cape
        } else {
            currentUsingCape
        }

        SelectCapeDialog(
            capes = buildList {
                add(EmptyCape)
                addAll(availableCapes ?: emptyList())
            },
            selectedCape = cape,
            onSelected = { cape ->
                //检查是否已经为正在使用的披风
                val state = if (cape != currentUsingCape) {
                    ChangeCape.ChangeCapeData(cape)
                } else {
                    ChangeCape.None
                }
                onCapeStateChange(state)
                currentCapeToLoad = cape
                showCapeSelector = false
            },
            onDismiss = {
                showCapeSelector = false
            }
        )
    }
}

@Composable
fun SelectCapeDialog(
    capes: List<PlayerProfile.Cape>,
    selectedCape: PlayerProfile.Cape?,
    onSelected: (PlayerProfile.Cape) -> Unit,
    onDismiss: () -> Unit,
    capeSize: Dp = 32.dp,
) {
    val density = LocalDensity.current

    val capeLocals = remember(capes) {
        buildMap {
            capes.forEach { cape ->
                cape.capeLocalRes()?.let { local ->
                    put(cape, androidText(local))
                }
            }
        }
    }

    SimpleListDialog(
        title = stringResource(R.string.account_change_cape_select_cape),
        items = capes,
        onItemSelected = { cape ->
            onSelected(cape)
        },
        current = selectedCape,
        itemLayout = { cape, isCurrent, onClick ->
            val name = capeLocals[cape] ?: androidText(cape.alias)
            CapeListItem(
                modifier = Modifier.fillMaxWidth(),
                selected = isCurrent,
                cape = cape,
                name = name,
                size = capeSize,
                density = density,
                onClick = onClick,
            )
        },
        onDismissRequest = { selected ->
            if (!selected) {
                onDismiss()
            }
        }
    )
}

@Composable
fun CapeListItem(
    modifier: Modifier = Modifier,
    selected: Boolean,
    cape: PlayerProfile.Cape,
    name: AndroidStringText,
    size: Dp,
    density: Density,
    onClick: () -> Unit,
) {
    val avatar by produceState<ImageBitmap?>(null, cape, density) {
        value = withContext(Dispatchers.IO) {
            if (cape != EmptyCape) {
                getCapeAvatar(
                    cape = cape,
                    size = size,
                    density = density
                )?.asImageBitmap()
            } else null
        }
    }

    Row(
        modifier = modifier
            .clip(shape = MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )

        val avatarBitmap = avatar
        if (avatarBitmap != null) {
            val displayWidth = with(density) { avatarBitmap.width.toDp() }
            val displayHeight = with(density) { avatarBitmap.height.toDp() }
            Image(
                modifier = Modifier
                    .width(displayWidth)
                    .height(displayHeight),
                bitmap = avatarBitmap,
                contentDescription = null
            )

            Spacer(Modifier.width(12.dp))
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AndroidStringText(
                text = name,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

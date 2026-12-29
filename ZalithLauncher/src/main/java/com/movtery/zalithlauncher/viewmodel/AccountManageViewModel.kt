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

package com.movtery.zalithlauncher.viewmodel

import android.content.Context
import android.net.Uri
import com.movtery.zalithlauncher.ui.glass.GlassToast as Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.context.copyLocalFile
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.accountErrorText
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServer
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.SkinType
import com.movtery.zalithlauncher.game.account.wardrobe.isSlimModel
import com.movtery.zalithlauncher.game.account.wardrobe.validateSkinFile
import com.movtery.zalithlauncher.game.account.yggdrasil.PlayerProfile
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.screens.content.elements.AccountOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.AccountSkinOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.ChangeCape
import com.movtery.zalithlauncher.ui.screens.content.elements.ChangeSkin
import com.movtery.zalithlauncher.ui.screens.content.elements.LocalLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.LoginMenuOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.MicrosoftLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.OtherLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.ServerOperation
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.*
import kotlinx.coroutines.flow.combine as kotlinxCombine

/**
 * 账号管理界面用户意图 (MVI Intent)
 * 封装了 UI 层发出的所有操作请求
 */
sealed interface AccountManageIntent {
    /** 呼出账号登录菜单 */
    data class UpdateLoginMenuOp(val operation: LoginMenuOperation) : AccountManageIntent

    data class UpdateMicrosoftLoginOp(val operation: MicrosoftLoginOperation) :
        AccountManageIntent

    data class UpdateLocalLoginOp(val operation: LocalLoginOperation) : AccountManageIntent
    data class UpdateOtherLoginOp(val operation: OtherLoginOperation) : AccountManageIntent
    data class UpdateServerOp(val operation: ServerOperation) : AccountManageIntent
    data class UpdateAccountOp(val operation: AccountOperation) : AccountManageIntent
    data class UpdateAccountSkinOp(val operation: AccountSkinOperation) :
        AccountManageIntent
    data class UpdatePendingSkinData(val skinState: ChangeSkin) :
        AccountManageIntent
    data class UpdatePendingCapeData(val capeState: ChangeCape) :
        AccountManageIntent
    data class OnSkinPicked(val uri: Uri) : AccountManageIntent
    data object ResetAccountSkinDialogState : AccountManageIntent


    /** 执行微软登录流程 */
    data class PerformMicrosoftLogin(
        val useSystemBrowser: Boolean,
        val toWeb: (url: String) -> Unit,
        val toSystemBrowser: (url: String) -> Unit,
        val backToMain: () -> Unit,
        val checkIfInWebScreen: () -> Boolean
    ) : AccountManageIntent

    /** 应用选中的皮肤 */
    data class ApplySkin(val account: Account, val file: File, val model: SkinModelType) : AccountManageIntent

    /** 内部使用的 Intent，用于在文件导入后上传皮肤 */
    data class UploadMicrosoftSkin(
        val account: Account,
        val skinFile: File,
        val skinModel: SkinModelType
    ) : AccountManageIntent

    /** 抓取该账号可用的微软披风列表 */
    data class FetchMicrosoftCapes(
        val account: Account,
    ) : AccountManageIntent

    /** 应用选中的微软披风 */
    data class ApplyMicrosoftCape(
        val account: Account,
        val cape: PlayerProfile.Cape
    ) : AccountManageIntent

    /** 创建新的离线账号 */
    data class CreateLocalAccount(val userName: String, val userUUID: String?) :
        AccountManageIntent

    /** 使用第三方验证服务器进行登录 */
    data class LoginWithOtherServer(
        val server: AuthServer,
        val email: String,
        val pass: String
    ) : AccountManageIntent

    /** 添加新的 Yggdrasil 验证服务器 */
    data class AddServer(val url: String) : AccountManageIntent

    /** 删除指定的验证服务器 */
    data class DeleteServer(val server: AuthServer) : AccountManageIntent

    /** 删除账号及其相关数据 */
    data class DeleteAccount(val account: Account) : AccountManageIntent

    /** 刷新账号的登录凭据（Token） */
    data class RefreshAccount(val account: Account) : AccountManageIntent

    /** 凭据失效后，使用新密码重新登录外置账号 */
    data class ReloginOtherAccount(
        val account: Account,
        val password: String
    ) : AccountManageIntent

    /** 将账号皮肤重置为默认状态 */
    data class ResetSkin(val account: Account) : AccountManageIntent
}

/**
 * 账号管理界面 ViewModel
 * 
 * 核心逻辑处理器，负责将 Intent 转化为状态更新或副作用。
 * 通过 ApplicationContext 避免了 Activity 生命周期导致的内存泄漏。
 * 
 * @property context 全局应用上下文
 */
@HiltViewModel(assistedFactory = AccountManageViewModel.Factory::class)
class AccountManageViewModel @AssistedInject constructor(
    @Assisted private val eventViewModel: EventViewModel,
    @Assisted private val submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
    @param:ApplicationContext internal val context: Context
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(
            eventViewModel: EventViewModel,
            submitError: (ErrorViewModel.ThrowableMessage) -> Unit
        ): AccountManageViewModel
    }
    private val _loginMenuOp = MutableStateFlow<LoginMenuOperation>(LoginMenuOperation.None)

    private val _microsoftLoginOp =
        MutableStateFlow<MicrosoftLoginOperation>(MicrosoftLoginOperation.None)
    private val _localLoginOp = MutableStateFlow<LocalLoginOperation>(LocalLoginOperation.None)
    private val _otherLoginOp = MutableStateFlow<OtherLoginOperation>(OtherLoginOperation.None)
    private val _serverOp = MutableStateFlow<ServerOperation>(ServerOperation.None)
    private val _accountOp = MutableStateFlow<AccountOperation>(AccountOperation.None)
    private val _accountSkinOp = MutableStateFlow<AccountSkinOperation>(AccountSkinOperation.None)
    private val _accountSkinDialogState = MutableStateFlow(AccountSkinDialogState())
    internal val _accountCapeOpMap = MutableStateFlow<Map<String, List<PlayerProfile.Cape>>>(emptyMap())

    /**
     * 登录相关操作状态流统一管理
     */
    val loginUiState: StateFlow<LoginUiState> = kotlinxCombine(
        _loginMenuOp,
        _microsoftLoginOp,
        _localLoginOp,
        _otherLoginOp
    ) { loginMenuOp, microsoftLoginOp, localLoginOp, otherLoginOp ->
        LoginUiState(
            menuOp = loginMenuOp,
            microsoftOp = microsoftLoginOp,
            localOp = localLoginOp,
            otherOp = otherLoginOp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LoginUiState()
    )

    data class LoginUiState(
        val menuOp: LoginMenuOperation = LoginMenuOperation.None,
        val microsoftOp: MicrosoftLoginOperation = MicrosoftLoginOperation.None,
        val localOp: LocalLoginOperation = LocalLoginOperation.None,
        val otherOp: OtherLoginOperation = OtherLoginOperation.None
    )

    /**
     * 账号数据状态流统一管理
     */
    val profileUiState: StateFlow<ProfileUiState> = kotlinxCombine(
        AccountsManager.accountsFlow,
        AccountsManager.currentAccountFlow,
        AccountsManager.authServersFlow,
        _accountCapeOpMap,
    ) { accounts, currentAccount, authServers, accountCapeOpMap ->
        ProfileUiState(
            accounts = accounts,
            currentAccount = currentAccount,
            authServers = authServers,
            accountCapeOpMap = accountCapeOpMap,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    data class ProfileUiState(
        val accounts: List<Account> = emptyList(),
        val currentAccount: Account? = null,
        val authServers: List<AuthServer> = emptyList(),
        val accountCapeOpMap: Map<String, List<PlayerProfile.Cape>> = emptyMap(),
    )

    /**
     * 更改账号皮肤状态流
     * @param pendingSkinData 将要更改的皮肤
     * @param pendingCapeData 将要更改的披风
     * @param importingSkin 是否正在导入皮肤文件，不交给onIntent处理
     */
    data class AccountSkinDialogState(
        val pendingSkinData: ChangeSkin = ChangeSkin.None,
        val pendingCapeData: ChangeCape = ChangeCape.None,
        val importingSkin: Boolean = false
    )

    /**
     * 数据相关操作状态流统一管理
     */
    val operationUiState: StateFlow<OperationUiState> = kotlinxCombine(
        _serverOp,
        _accountOp,
        _accountSkinOp,
        _accountSkinDialogState
    ) { serverOp, accountOp, accountSkinOp, accountSkinDialogState ->
        OperationUiState(serverOp, accountOp, accountSkinOp, accountSkinDialogState)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OperationUiState()
    )

    data class OperationUiState(
        val serverOp: ServerOperation = ServerOperation.None,
        val accountOp: AccountOperation = AccountOperation.None,
        val accountSkinOp: AccountSkinOperation = AccountSkinOperation.None,
        val accountSkinDialogState: AccountSkinDialogState = AccountSkinDialogState()
    )

    /**
     * 处理来自 UI 层的所有 Intent
     */
    fun onIntent(intent: AccountManageIntent) {
        when (intent) {
            is AccountManageIntent.UpdateLoginMenuOp ->
                _loginMenuOp.value = intent.operation

            is AccountManageIntent.UpdateMicrosoftLoginOp ->
                _microsoftLoginOp.value = intent.operation

            is AccountManageIntent.UpdateLocalLoginOp -> _localLoginOp.value = intent.operation
            is AccountManageIntent.UpdateOtherLoginOp -> _otherLoginOp.value = intent.operation
            is AccountManageIntent.UpdateServerOp -> _serverOp.value = intent.operation
            is AccountManageIntent.UpdateAccountOp -> _accountOp.value = intent.operation
            is AccountManageIntent.UpdateAccountSkinOp -> {
                _accountSkinOp.value = intent.operation
            }

            is AccountManageIntent.UpdatePendingSkinData -> {
                _accountSkinDialogState.update {
                    it.copy(
                        pendingSkinData = intent.skinState
                    )
                }
            }

            is AccountManageIntent.UpdatePendingCapeData -> {
                _accountSkinDialogState.update {
                    it.copy(
                        pendingCapeData = intent.capeState
                    )
                }
            }

            is AccountManageIntent.OnSkinPicked -> onSkinPicked(intent)
            is AccountManageIntent.ResetAccountSkinDialogState -> {
                _accountSkinDialogState.update { AccountSkinDialogState() }
            }

            is AccountManageIntent.PerformMicrosoftLogin -> performMicrosoftLogin(intent)
            is AccountManageIntent.ApplySkin ->
                applySkin(intent.account, intent.file, intent.model)

            is AccountManageIntent.UploadMicrosoftSkin -> uploadMicrosoftSkin(intent)
            is AccountManageIntent.FetchMicrosoftCapes -> fetchMicrosoftCapes(intent.account)
            is AccountManageIntent.ApplyMicrosoftCape -> applyMicrosoftCape(intent)
            is AccountManageIntent.CreateLocalAccount -> createLocalAccount(
                intent.userName,
                intent.userUUID
            )

            is AccountManageIntent.LoginWithOtherServer -> loginWithOtherServer(intent)
            is AccountManageIntent.AddServer -> addServer(intent.url)
            is AccountManageIntent.DeleteServer -> deleteServer(intent.server)
            is AccountManageIntent.DeleteAccount -> deleteAccount(intent.account)
            is AccountManageIntent.RefreshAccount -> refreshAccount(intent.account)
            is AccountManageIntent.ReloginOtherAccount -> reloginOtherAccount(intent)
            is AccountManageIntent.ResetSkin -> resetSkin(intent.account)
        }
    }

    /**
     * 选中皮肤后，先在 VM 层做文件合法性校验，再推进后续 Dialog 流程状态
     */
    private fun onSkinPicked(intent: AccountManageIntent.OnSkinPicked) {
        viewModelScope.launch(Dispatchers.IO) {
            _accountSkinDialogState.update {
                it.copy(importingSkin = true)
            }

            val cacheFile = File(
                PathManager.DIR_IMAGE_CACHE,
                "skin_pick_${UUID.randomUUID()}"
            )

            runCatching {
                context.copyLocalFile(intent.uri, cacheFile)
                validateSkinFile(cacheFile)
            }.onSuccess { skinType ->
                val data = when (skinType) {
                    SkinType.DualLayer -> {
                        val type = if (cacheFile.isSlimModel()) {
                            SkinModelType.ALEX
                        } else {
                            SkinModelType.STEVE
                        }
                        ChangeSkin.SkinModel.Model(type)
                    }
                    SkinType.Classic -> ChangeSkin.SkinModel.Rejected
                    SkinType.Invalid -> {
                        emitError(
                            androidText(R.string.generic_warning),
                            androidText(R.string.account_change_skin_invalid)
                        )
                        return@onSuccess
                    }
                }

                _accountSkinDialogState.update {
                    it.copy(
                        pendingSkinData = ChangeSkin.ChangeSkinData(
                            cacheFile = cacheFile,
                            data = data
                        )
                    )
                }
            }.onFailure { th ->
                if (th is CancellationException) {
                    _accountSkinDialogState.update {
                        it.copy(importingSkin = false)
                    }
                    throw th
                }
                emitError(
                    androidText(R.string.account_change_skin_failed_to_import),
                    androidText(th.getMessageOrToString())
                )
            }

            _accountSkinDialogState.update {
                it.copy(importingSkin = false)
            }
        }
    }

    /** 内部方法：发送错误通知 */
    internal fun emitError(title: AndroidStringText, message: AndroidStringText) {
        submitError(ErrorViewModel.ThrowableMessage(title, message))
    }

    /** 内部方法：发送 Toast 消息 */
    internal fun emitToast(
        text: AndroidStringText,
        duration: Int = Toast.LENGTH_SHORT
    ) {
        eventViewModel.sendToast(text, duration)
    }

    /**
     * 将多种异常类型统一转化为用户可读的本地化字符串。
     *
     * @param th 捕获的异常
     * @return 格式化后的错误提示
     */
    fun formatAccountError(th: Throwable): AndroidStringText = accountErrorText(th)
}

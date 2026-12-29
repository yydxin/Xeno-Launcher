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

import com.movtery.zalithlauncher.ui.glass.GlassToast as Toast
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.addOtherServer
import com.movtery.zalithlauncher.game.account.auth_server.AuthServerHelper
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServer
import com.movtery.zalithlauncher.game.account.isLocalAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.isReloginRequired
import com.movtery.zalithlauncher.game.account.localLogin
import com.movtery.zalithlauncher.game.account.microsoft.MINECRAFT_SERVICES_URL
import com.movtery.zalithlauncher.game.account.microsoftLogin
import com.movtery.zalithlauncher.game.account.refreshMicrosoft
import com.movtery.zalithlauncher.game.account.wardrobe.EmptyCape
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.capeLocalRes
import com.movtery.zalithlauncher.game.account.wardrobe.isValid
import com.movtery.zalithlauncher.game.account.wardrobe.validateSkinFile
import com.movtery.zalithlauncher.game.account.yggdrasil.cacheAllCapes
import com.movtery.zalithlauncher.game.account.yggdrasil.changeCape
import com.movtery.zalithlauncher.game.account.yggdrasil.executeWithAuthorization
import com.movtery.zalithlauncher.game.account.yggdrasil.findUsing
import com.movtery.zalithlauncher.game.account.yggdrasil.getFile
import com.movtery.zalithlauncher.game.account.yggdrasil.getPlayerProfile
import com.movtery.zalithlauncher.game.account.yggdrasil.uploadSkin
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.screens.content.elements.AccountOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.AccountSkinOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.LocalLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.MicrosoftLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.OtherLoginOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.ServerOperation
import com.movtery.zalithlauncher.utils.network.toLocal
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import org.apache.commons.io.FileUtils
import java.io.File
import io.ktor.client.plugins.ResponseException as KtorResponseException

/** 执行微软登录流程 */
internal fun AccountManageViewModel.performMicrosoftLogin(intent: AccountManageIntent.PerformMicrosoftLogin) {
    microsoftLogin(
        context,
        useSystemBrowser = intent.useSystemBrowser,
        toWeb = intent.toWeb,
        toSystemBrowser = intent.toSystemBrowser,
        backToMain = intent.backToMain,
        checkIfInWebScreen = intent.checkIfInWebScreen,
        { onIntent(AccountManageIntent.UpdateMicrosoftLoginOp(it)) },
        showToast = ::emitToast,
        { emitError(it.title, it.message) }
    )
    onIntent(AccountManageIntent.UpdateMicrosoftLoginOp(MicrosoftLoginOperation.None))
}

/** 应用选中的皮肤 */
internal fun AccountManageViewModel.applySkin(account: Account, file: File, model: SkinModelType) {
    when {
        account.isLocalAccount() -> saveLocalSkin(account, file, model)
        account.isMicrosoftAccount() -> importSkinFile(account, file, model)
    }
}

/** 处理皮肤文件导入 */
internal fun AccountManageViewModel.importSkinFile(account: Account, file: File, model: SkinModelType) {
    TaskSystem.submitTask(
        Task.runTask(
            id = account.uniqueUUID,
            dispatcher = Dispatchers.IO,
            task = {
                if (validateSkinFile(file).isValid()) {
                    onIntent(
                        AccountManageIntent.UploadMicrosoftSkin(
                            account = account,
                            skinFile = file,
                            skinModel = model
                        )
                    )
                } else {
                    FileUtils.deleteQuietly(file)
                    emitError(
                        androidText(R.string.generic_warning),
                        androidText(R.string.account_change_skin_invalid)
                    )
                }
            },
            onError = { th ->
                FileUtils.deleteQuietly(file)
                emitError(
                    androidText(R.string.account_change_skin_failed_to_import),
                    androidText(th.getMessageOrToString())
                )
            }
        )
    )
}

/** 上传微软皮肤 */
internal fun AccountManageViewModel.uploadMicrosoftSkin(intent: AccountManageIntent.UploadMicrosoftSkin) {
    val account = intent.account
    val skinFile = intent.skinFile
    val skinModel = intent.skinModel

    TaskSystem.submitTask(
        Task.runTask(
            dispatcher = Dispatchers.IO,
            task = { task ->
                executeWithAuthorization(block = {
                    task.updateProgress(-1f)
                    task.updateMessage(androidText(R.string.account_change_skin_uploading))
                    uploadSkin(MINECRAFT_SERVICES_URL, account.accessToken, skinFile, skinModel)
                }, onRefreshRequest = {
                    account.refreshMicrosoft(task)
                    AccountsManager.suspendSaveAccount(account)
                })

                task.updateMessage(androidText(R.string.account_change_skin_update_local))
                runCatching {
                    account.downloadYggdrasil()
                }.onFailure { th ->
                    emitError(
                        androidText(R.string.account_logging_in_failed),
                        formatAccountError(th)
                    )
                }

                emitToast(
                    androidText(R.string.account_change_skin_update_toast),
                    duration = Toast.LENGTH_LONG
                )
            },
            onError = { th ->
                when {
                    th.isReloginRequired() -> {
                        onIntent(
                            AccountManageIntent.UpdateAccountOp(
                                AccountOperation.OnRelogin(account)
                            )
                        )
                    }
                    th is KtorResponseException -> {
                        emitError(
                            androidText(
                                R.string.account_change_skin_failed_to_upload,
                                th.response.status.value
                            ),
                            th.toLocal()
                        )
                    }
                    else -> {
                        emitError(
                            androidText(R.string.generic_error),
                            formatAccountError(th)
                        )
                    }
                }
            }
        )
    )
}

/** 获取微软披风列表 */
internal fun AccountManageViewModel.fetchMicrosoftCapes(account: Account) {
    TaskSystem.submitTask(
        Task.runTask(
            id = account.uniqueUUID,
            dispatcher = Dispatchers.IO,
            task = { task ->
                executeWithAuthorization(block = {
                    task.updateProgress(-1f)
                    task.updateMessage(androidText(R.string.account_change_cape_fetch_all))
                    val profile = getPlayerProfile(MINECRAFT_SERVICES_URL, account.accessToken)
                    task.updateProgress(-1f)
                    task.updateMessage(androidText(R.string.account_change_cape_cache_all))
                    cacheAllCapes(profile)
                    //同时更新本地的皮肤/披风
                    runCatching {
                        account.downloadYggdrasil(refresh = false)
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                    }

                    val activeCape = profile.capes.findUsing()
                    val targetCape = account.getCapeFile()
                    if (activeCape != null) {
                        val activeCapeFile = activeCape.getFile(PathManager.DIR_ACCOUNT_CAPE)
                        if (activeCapeFile.exists()) {
                            runCatching {
                                activeCapeFile.copyTo(targetCape, overwrite = true)
                            }
                        }
                    } else {
                        FileUtils.deleteQuietly(targetCape)
                    }

                    _accountCapeOpMap.update { it + (account.uniqueUUID to profile.capes) }
                    AccountsManager.refreshWardrobe()
                }, onRefreshRequest = {
                    account.refreshMicrosoft(task)
                    AccountsManager.suspendSaveAccount(account)
                })
            },
            onError = { th ->
                if (th.isReloginRequired()) {
                    onIntent(
                        AccountManageIntent.UpdateAccountOp(
                            AccountOperation.OnRelogin(account)
                        )
                    )
                } else {
                    emitError(
                        androidText(R.string.account_change_cape_fetch_all_failed),
                        androidText(th.getMessageOrToString())
                    )
                }
            }
        )
    )
}

/** 更改微软账号披风 */
internal fun AccountManageViewModel.applyMicrosoftCape(intent: AccountManageIntent.ApplyMicrosoftCape) {
    val account = intent.account
    val cape = intent.cape
    val capeId = cape.id
    val isReset = cape == EmptyCape

    TaskSystem.submitTask(
        Task.runTask(
            id = account.uniqueUUID + "_cape",
            dispatcher = Dispatchers.IO,
            task = { task ->
                executeWithAuthorization(block = {
                    task.updateMessage(androidText(R.string.account_change_cape_apply))
                    changeCape(
                        MINECRAFT_SERVICES_URL,
                        account.accessToken,
                        capeId
                    )
                }, onRefreshRequest = {
                    account.refreshMicrosoft(task)
                    AccountsManager.suspendSaveAccount(account)
                })

                val capeFile = cape.getFile(PathManager.DIR_ACCOUNT_CAPE)
                val targetCape = account.getCapeFile()
                FileUtils.deleteQuietly(targetCape)
                if (!isReset && capeFile.exists()) {
                    runCatching {
                        capeFile.copyTo(targetCape)
                    }
                }

                AccountsManager.refreshWardrobe()

                _accountCapeOpMap.update { capesMap ->
                    if (!capesMap.containsKey(account.uniqueUUID)) return@update capesMap
                    buildMap {
                        capesMap.forEach { (accountId, capes) ->
                            if (accountId == account.uniqueUUID) {
                                val newList = capes.map { cape ->
                                    when {
                                        cape.id == capeId -> cape.copy(state = "ACTIVE")
                                        cape.state == "ACTIVE" -> cape.copy(state = "INACTIVE")
                                        else -> cape
                                    }
                                }
                                put(accountId, newList)
                            } else put(accountId, capes)
                        }
                    }
                }

                if (isReset) {
                    emitToast(androidText(R.string.account_change_cape_apply_reset))
                } else {
                    val capeName = cape.capeLocalRes()?.let { localRes ->
                        androidText(localRes)
                    } ?: androidText(cape.alias)
                    emitToast(
                        androidText(
                            R.string.account_change_cape_apply_success,
                            capeName
                        )
                    )
                }
            },
            onError = { th ->
                when {
                    th.isReloginRequired() -> {
                        onIntent(
                            AccountManageIntent.UpdateAccountOp(
                                AccountOperation.OnRelogin(account)
                            )
                        )
                    }
                    th is KtorResponseException -> {
                        emitError(
                            androidText(
                                R.string.account_change_cape_apply_failed,
                                th.response.status.value
                            ),
                            th.toLocal()
                        )
                    }
                    else -> {
                        emitError(
                            androidText(R.string.generic_error),
                            formatAccountError(th)
                        )
                    }
                }
            }
        )
    )
}

/** 创建离线账号 */
internal fun AccountManageViewModel.createLocalAccount(userName: String, userUUID: String?) {
    localLogin(userName, userUUID)
    onIntent(AccountManageIntent.UpdateLocalLoginOp(LocalLoginOperation.None))
}

/** 第三方 Yggdrasil 服务器登录 */
internal fun AccountManageViewModel.loginWithOtherServer(intent: AccountManageIntent.LoginWithOtherServer) {
    AuthServerHelper(intent.server, intent.email, intent.pass, onSuccess = { account, task ->
        task.updateMessage(androidText(R.string.account_logging_in_saving))
        account.downloadYggdrasil()
        AccountsManager.suspendSaveAccount(account)
    }, onFailed = {
        onIntent(AccountManageIntent.UpdateOtherLoginOp(OtherLoginOperation.OnFailed(it)))
    }).createNewAccount(context) { profiles, select ->
        onIntent(
            AccountManageIntent.UpdateOtherLoginOp(
                OtherLoginOperation.SelectRole(profiles, select)
            )
        )
    }
}

/** 添加自定义验证服务器 */
internal fun AccountManageViewModel.addServer(url: String) {
    addOtherServer(url) {
        onIntent(AccountManageIntent.UpdateServerOp(ServerOperation.OnThrowable(it)))
    }
    onIntent(AccountManageIntent.UpdateServerOp(ServerOperation.None))
}

internal fun AccountManageViewModel.deleteServer(server: AuthServer) {
    AccountsManager.deleteAuthServer(server)
    onIntent(AccountManageIntent.UpdateServerOp(ServerOperation.None))
}

internal fun AccountManageViewModel.deleteAccount(account: Account) {
    AccountsManager.deleteAccount(account)
    onIntent(AccountManageIntent.UpdateAccountOp(AccountOperation.None))
}

/** 强制刷新账号凭据 */
internal fun AccountManageViewModel.refreshAccount(account: Account) {
    AccountsManager.refreshAccount(context, account) { th ->
        onIntent(
            AccountManageIntent.UpdateAccountOp(
                if (th.isReloginRequired()) {
                    AccountOperation.OnRelogin(account)
                } else {
                    AccountOperation.OnFailed(th)
                }
            )
        )
    }
}

/** 凭据失效后，使用新密码重新登录外置账号 */
internal fun AccountManageViewModel.reloginOtherAccount(intent: AccountManageIntent.ReloginOtherAccount) {
    val account = intent.account
    AuthServerHelper(
        baseUrl = account.otherBaseUrl!!,
        serverName = account.accountType!!,
        email = account.otherAccount!!,
        password = intent.password,
        onSuccess = { acc, task ->
            task.updateMessage(androidText(R.string.account_logging_in_saving))
            acc.downloadYggdrasil()
            AccountsManager.markSessionValidated(acc)
            AccountsManager.suspendSaveAccount(acc)
            onIntent(AccountManageIntent.UpdateAccountOp(AccountOperation.None))
        },
        onFailed = { th ->
            onIntent(
                AccountManageIntent.UpdateAccountOp(
                    AccountOperation.OnRelogin(account, error = th)
                )
            )
        }
    ).let { helper ->
        TaskSystem.submitTask(helper.justLogin(context, account))
    }
}

/** 保存离线账号皮肤到本地存储 */
internal fun AccountManageViewModel.saveLocalSkin(account: Account, file: File, model: SkinModelType) {
    val skinFile = account.getSkinFile()

    TaskSystem.submitTask(Task.runTask(dispatcher = Dispatchers.IO, task = {
        if (validateSkinFile(file).isValid()) {
            account.skinModelType = model
            file.copyTo(skinFile, true)
            FileUtils.deleteQuietly(file)
            AccountsManager.suspendSaveAccount(account)
            AccountsManager.refreshWardrobe()
            onIntent(
                AccountManageIntent.UpdateAccountSkinOp(
                    AccountSkinOperation.None
                )
            )
        } else {
            emitError(
                androidText(R.string.generic_warning),
                androidText(R.string.account_change_skin_invalid)
            )
            onIntent(
                AccountManageIntent.UpdateAccountSkinOp(
                    AccountSkinOperation.None
                )
            )
        }
    }, onError = { th ->
        FileUtils.deleteQuietly(file)
        emitError(androidText(R.string.error_import_image), androidText(th.getMessageOrToString()))
        AccountsManager.refreshWardrobe()
        onIntent(
            AccountManageIntent.UpdateAccountSkinOp(
                AccountSkinOperation.None
            )
        )
    }))
}

/** 重置皮肤数据 */
internal fun AccountManageViewModel.resetSkin(account: Account) {
    TaskSystem.submitTask(Task.runTask(dispatcher = Dispatchers.IO, task = {
        account.apply {
            FileUtils.deleteQuietly(getSkinFile())
            skinModelType = SkinModelType.NONE
            AccountsManager.suspendSaveAccount(this)
            AccountsManager.refreshWardrobe()
        }
    }))
    onIntent(
        AccountManageIntent.UpdateAccountSkinOp(
            AccountSkinOperation.None
        )
    )
}

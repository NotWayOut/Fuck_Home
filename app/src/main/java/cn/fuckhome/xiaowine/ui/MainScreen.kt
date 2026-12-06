package cn.fuckhome.xiaowine.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import cn.fuckhome.xiaowine.R
import cn.fuckhome.xiaowine.config.KEY_DEBUG
import cn.fuckhome.xiaowine.config.KEY_HIDE_LAUNCHER_ICON
import cn.fuckhome.xiaowine.config.KEY_MAIN_SWITCH
import cn.fuckhome.xiaowine.utils.ActivityUtils
import cn.fuckhome.xiaowine.utils.BackupUtils
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.ArrowPreference

/**
 * 主页：框架状态卡 + 总开关 + 功能入口 + 模块操作（结构与 MIUINavBar 主页一致）。
 */
@Composable
fun MainScreen(
    onNavigate: (SettingsScreen) -> Unit,
    actions: SettingsActions,
) {
    val context = LocalContext.current
    val prefs = rememberSharedPreferences()
    val resetSuccess = stringResource(R.string.ResetSuccess)
    var masterEnabled by remember(prefs) {
        mutableStateOf(prefs.getBoolean(KEY_MAIN_SWITCH, false))
    }
    var showRestartDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    SettingsScaffold(
        title = stringResource(R.string.Menu),
        showModuleName = true,
        overlay = {
            if (showRestartDialog) {
                ConfirmDialog(
                    title = stringResource(R.string.ReStartHome),
                    summary = stringResource(R.string.ReStartHomeConfirm),
                    show = true,
                    onDismiss = { showRestartDialog = false },
                    onConfirm = { actions.onRestartHome() },
                )
            }
            if (showResetDialog) {
                ConfirmDialog(
                    title = stringResource(R.string.ResetModuleDialog),
                    summary = stringResource(R.string.ResetModuleDialogTips),
                    show = true,
                    onDismiss = { showResetDialog = false },
                    onConfirm = {
                        actions.onReset()
                        ActivityUtils.showToast(context, resetSuccess)
                    },
                )
            }
        },
    ) {
        // 主页顶部：框架状态卡片
        item {
            FrameworkStatusCard()
        }
        // 总开关
        item {
            Card {
                SwitchRow(
                    key = KEY_MAIN_SWITCH,
                    title = stringResource(R.string.MainSwitch),
                    onCheckedChange = { masterEnabled = it },
                )
            }
        }
        // 主要功能菜单（总开关关闭时不可用）
        item {
            Card {
                ArrowPreference(
                    title = stringResource(R.string.AddInformation),
                    enabled = masterEnabled,
                    onClick = { onNavigate(SettingsScreen.AddInfo) },
                )
                ArrowPreference(
                    title = stringResource(R.string.AddInformationStyle),
                    enabled = masterEnabled,
                    onClick = { onNavigate(SettingsScreen.Style) },
                )
            }
        }
        // 模块操作
        item {
            Card {
                SwitchRow(
                    key = KEY_HIDE_LAUNCHER_ICON,
                    title = stringResource(R.string.HideDeskIcon),
                    defaultValue = false,
                    onCheckedChange = { actions.onHideIconChange(it) },
                )
                SwitchRow(
                    key = KEY_DEBUG,
                    title = stringResource(R.string.DebugMode),
                )
                ArrowPreference(
                    title = stringResource(R.string.ReStartHome),
                    onClick = { showRestartDialog = true },
                )
                ArrowPreference(
                    title = stringResource(R.string.ResetModule),
                    onClick = { showResetDialog = true },
                )
                ArrowPreference(
                    title = stringResource(R.string.Backup),
                    onClick = {
                        actions.createBackupDocument(BackupUtils.backupFileName()) { uri ->
                            BackupUtils.handleCreateDocument(context, prefs, uri)
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.Recovery),
                    onClick = {
                        actions.pickDocument { uri ->
                            BackupUtils.handleReadDocument(context, prefs, uri)
                            actions.onRefresh()
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.About),
                    onClick = { onNavigate(SettingsScreen.About) },
                )
            }
        }
    }
}

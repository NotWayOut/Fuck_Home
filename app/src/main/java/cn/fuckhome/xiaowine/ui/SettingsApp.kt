package cn.fuckhome.xiaowine.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import cn.fuckhome.xiaowine.R
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** 设置界面需要由 Activity 提供的能力 */
data class SettingsActions(
    val pickDocument: (((android.net.Uri?) -> Unit)) -> Unit,
    val createBackupDocument: (String, (android.net.Uri?) -> Unit) -> Unit,
    val onHideIconChange: (Boolean) -> Unit,
    val onReset: () -> Unit,
    val onRestartHome: () -> Unit,
    val onRefresh: () -> Unit,
)

enum class SettingsScreen { Main, AddInfo, Style, About }

@Composable
fun SettingsApp(actions: SettingsActions) {
    val isDark = isSystemInDarkTheme()
    val controller = remember(isDark) {
        ThemeController(colorSchemeMode = ColorSchemeMode.System, isDark = isDark)
    }

    // 状态栏图标颜色随明暗主题切换
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
        }
    }

    MiuixTheme(controller = controller) {
        // miuix 的 overlay 组件依赖 NavigationEventDispatcher；当前 navigationevent 版本
        // 不会自动从 Activity 解析，这里显式提供（无父级时创建根 dispatcher）
        val activityOwner = LocalNavigationEventDispatcherOwner.current
        val dispatcherOwner = rememberNavigationEventDispatcherOwner(parent = activityOwner)
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides dispatcherOwner) {
            AppContent(actions)
        }
    }
}

@Composable
private fun AppContent(actions: SettingsActions) {
    var screen by remember { mutableStateOf(SettingsScreen.Main) }
    val onBack: (() -> Unit)? =
        if (screen == SettingsScreen.Main) null else ({ screen = SettingsScreen.Main })
    BackHandler(enabled = screen != SettingsScreen.Main || DialogDismissRegistry.hasOpenDialog) {
        // 返回键优先关闭已打开的弹窗，其次才返回主页
        if (DialogDismissRegistry.hasOpenDialog) {
            DialogDismissRegistry.dismissTop()
        } else {
            screen = SettingsScreen.Main
        }
    }
    AnimatedContent(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
        targetState = screen,
        transitionSpec = {
            if (targetState.ordinal > initialState.ordinal) {
                (slideInHorizontally { width -> width / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { width -> -width / 4 } + fadeOut())
            } else {
                (slideInHorizontally { width -> -width / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { width -> width / 4 } + fadeOut())
            }
        },
        label = "settings-page-transition",
    ) { current ->
        // 动画期间退场页面仍处于组合中，需阻断其触摸，避免点到上一个页面的控件
        val interactive = current == screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (interactive) {
                        Modifier
                    } else {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                        .changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                ),
        ) {
            when (current) {
                SettingsScreen.Main -> MainScreen(onNavigate = { screen = it }, actions = actions)
                SettingsScreen.AddInfo -> AddInfoScreen(onBack = onBack)
                SettingsScreen.Style -> StyleScreen(onBack = onBack, actions = actions)
                SettingsScreen.About -> AboutScreen(onBack = onBack)
            }
        }
    }
}

/**
 * 通用页面骨架：顶部标题栏 + 可滚动内容。
 *
 * [showModuleName] 为 true 时左上角显示放大的模块名（HyperEars / InstallerX 风格），
 * 否则显示带返回键的页面标题。
 *
 * [overlay] 用于放置 OverlayDialog 等弹窗组件——miuix 的弹窗依赖 Scaffold 的 popupHost，
 * 必须声明在 Scaffold 内部（即本槽位中）才能正常弹出。
 */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    showModuleName: Boolean = false,
    overlay: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    // 大标题折叠行为：与滚动列表共享同一个 scrollBehavior 才会产生联动
    val scrollBehavior = if (showModuleName) MiuixScrollBehavior() else null
    Scaffold(
        topBar = {
            if (showModuleName) {
                // 大标题顶栏：滚动后折叠为小标题（miuix 原生行为）
                TopAppBar(
                    title = stringResource(R.string.AppName),
                    scrollBehavior = scrollBehavior,
                )
            } else {
                SmallTopAppBar(
                    title = title,
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = MiuixIcons.Back,
                                    contentDescription = stringResource(R.string.Cancel),
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .then(
                        scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) }
                            ?: Modifier
                    ),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
            overlay()
        }
    }
}

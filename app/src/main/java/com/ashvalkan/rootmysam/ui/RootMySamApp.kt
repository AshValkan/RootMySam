package com.ashvalkan.rootmysam.ui

import android.content.pm.PackageManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashvalkan.rootmysam.AppLang
import com.ashvalkan.rootmysam.RootMySamViewModel
import com.ashvalkan.rootmysam.RootTab
import com.ashvalkan.rootmysam.SubPage
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.screen.HomeScreen
import com.ashvalkan.rootmysam.ui.screen.LogsScreen
import com.ashvalkan.rootmysam.ui.screen.SettingsScreen
import com.ashvalkan.rootmysam.ui.screen.SystemToolsScreen
import com.ashvalkan.rootmysam.ui.screen.TerminalScreen
import com.ashvalkan.rootmysam.ui.screen.ThemeSettingsScreen
import com.ashvalkan.rootmysam.ui.theme.Rm
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

private const val SHIZUKU_PERMISSION_REQUEST = 4601

private data class BarItem(val tab: RootTab, val icon: ImageVector)

private val BAR_ITEMS = listOf(
    BarItem(RootTab.HOME, Icons.Rounded.Home),
    BarItem(RootTab.LOGS, Icons.Rounded.History),
    BarItem(RootTab.SETTINGS, Icons.Rounded.Settings),
)

@Composable
fun RootMySamApp(vm: RootMySamViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val baseDensity = LocalDensity.current
    val scale = state.settings.pageScale.coerceIn(0.8f, 1.1f)

    // Top-level pages (Home / Logs / Settings) live in a horizontal pager so they can be
    // swiped between; bottom-bar clicks animate the pager (420 ms tween).
    val initialTabIndex = RootTab.entries.indexOf(state.tab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialTabIndex) { RootTab.entries.size }
    val currentTab by rememberUpdatedState(state.tab)
    LaunchedEffect(state.tab) {
        val target = RootTab.entries.indexOf(state.tab)
        if (target >= 0 && pagerState.settledPage != target) {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val tab = RootTab.entries.getOrNull(page) ?: return@collect
            if (tab != currentTab) vm.selectTab(tab)
        }
    }

    fun requestShizuku() {
        runCatching {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val owner = lifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runCatching {
                    if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                        Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
                    }
                }
                vm.shizukuGranted()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    PredictiveBackHandler(
        enabled = state.askInstallManager || state.showAbout || state.subPage != null ||
            state.runLogText != null || state.tab != RootTab.HOME,
    ) { progress ->
        progress.collect { }
        when {
            state.askInstallManager -> vm.dismissInstallManager()
            state.showAbout -> vm.toggleAbout()
            state.subPage == SubPage.TOOLS_MORE -> vm.openSubPage(SubPage.TOOLS)
            state.subPage != null -> vm.closeSubPage()
            state.runLogText != null -> vm.closeRunLog()
            state.tab != RootTab.HOME -> vm.selectTab(RootTab.HOME)
        }
    }

    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density * scale, baseDensity.fontScale),
    ) {
        Box(Modifier.fillMaxSize().background(Rm.background)) {
            AnimatedContent(
                targetState = state.subPage,
                modifier = Modifier.fillMaxSize().clipToBounds(),
                transitionSpec = { rootNavTransition() },
                label = "rootNav",
            ) { sub ->
                Box(Modifier.fillMaxSize()) {
                    if (sub != null) {
                        when (sub) {
                            SubPage.THEME -> ThemeSettingsScreen(
                                state = state,
                                onBack = vm::closeSubPage,
                                onUpdateSettings = vm::updateSettings,
                            )
                            SubPage.TOOLS -> SystemToolsScreen(
                                channel = vm.channel,
                                legacy = false,
                                shizukuReady = state.shizukuReady,
                                onBack = vm::closeSubPage,
                                onOpenMore = { vm.openSubPage(SubPage.TOOLS_MORE) },
                                onOpenTerminal = { vm.openSubPage(SubPage.TERMINAL) },
                            )
                            SubPage.TOOLS_MORE -> SystemToolsScreen(
                                channel = vm.channel,
                                legacy = true,
                                shizukuReady = state.shizukuReady,
                                onBack = { vm.openSubPage(SubPage.TOOLS) },
                                onOpenMore = null,
                                onOpenTerminal = { vm.openSubPage(SubPage.TERMINAL) },
                            )
                            SubPage.TERMINAL -> TerminalScreen(channel = vm.channel, onBack = vm::closeSubPage)
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            key = { RootTab.entries[it].name },
                        ) { page ->
                            when (RootTab.entries[page]) {
                                RootTab.HOME -> HomeScreen(
                                    state = state,
                                    onRun = {
                                        if (!state.shizukuReady) requestShizuku()
                                        vm.start()
                                    },
                                    onOpenManager = vm::openManager,
                                    onRequestShizuku = { requestShizuku() },
                                    onToggleSelinux = vm::toggleSelinux,
                                    onTab = vm::selectTab,
                                    onOpenSubPage = vm::openSubPage,
                                )
                                RootTab.LOGS -> LogsScreen(
                                    state = state,
                                    onOpenRunLog = vm::openRunLog,
                                    onOpenLiveLog = vm::openLiveLog,
                                    onCloseRunLog = vm::closeRunLog,
                                    onClearHistory = vm::clearHistory,
                                )
                                RootTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onSelectExploit = vm::selectExploit,
                                    onSelectKsu = vm::selectKsu,
                                    onShowAbout = vm::toggleAbout,
                                    onOpenManager = vm::openManager,
                                    onOpenSubPage = vm::openSubPage,
                                )
                            }
                        }
                    }
                }
            }

            if (state.subPage == null) {
                BottomBar(
                    selected = state.tab,
                    floating = state.settings.floatingBar,
                    onSelect = vm::selectTab,
                )
            }
        }
    }

    if (state.askInstallManager) {
        val ksu = state.ksu
        val need = ksu.managerExpectedVersion ?: "-"
        AlertDialog(
            onDismissRequest = vm::dismissInstallManager,
            containerColor = Rm.cardAlt,
            title = {
                Text(
                    tr("安装 ${ksu.managerLabel} 管理器", "Install ${ksu.managerLabel} manager"),
                    color = Rm.onBackground,
                    fontSize = 17.sp,
                )
            },
            text = {
                Column {
                    Text(
                        tr(
                            "当前：${state.managerVersion ?: "未安装"}\n需要：$need（${ksu.managerPackage}）",
                            "Current: ${state.managerVersion ?: "not installed"}\nRequired: $need (${ksu.managerPackage})",
                        ),
                        color = Rm.muted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    if (ksu.managerApk != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(
                                "将使用内置 APK 调起系统安装器；与 ${ksu.shortLabel} 驱动配套。" +
                                    if (state.managerVersion != null && !state.managerCompatible) {
                                        "\n同一包名不同签名无法覆盖安装，若系统提示签名冲突，请先卸载旧管理器再安装。"
                                    } else "",
                                "The bundled APK will be handed to the system installer; it matches ${ksu.shortLabel}." +
                                    if (state.managerVersion != null && !state.managerCompatible) {
                                        "\nInstalling over a differently-signed package fails — uninstall the old manager first."
                                    } else "",
                            ),
                            color = Rm.muted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("该实现没有内置管理器 APK，请自行安装对应版本。", "No bundled manager APK — install the matching one manually."),
                            color = Rm.muted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            },
            confirmButton = {
                if (ksu.managerApk != null) {
                    TextButton(onClick = vm::confirmInstallManager) {
                        Text(tr("安装", "Install"), color = Rm.accent)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissInstallManager) {
                    Text(tr("取消", "Cancel"), color = Rm.muted)
                }
            },
        )
    }
}

private fun navDepth(sub: SubPage?): Int = when (sub) {
    null -> 0
    SubPage.THEME, SubPage.TOOLS, SubPage.TERMINAL -> 1
    SubPage.TOOLS_MORE -> 2
}

/**
 * AOSP/Material shared-axis X for root <-> sub-page navigation (forward enters from the end,
 * back from the start). Tab switching is handled by the horizontal pager; all fade durations
 * here are doubled relative to the earlier values (-30% of 180/420/600 ms -> 126/294/420 ms).
 */
private fun AnimatedContentTransitionScope<SubPage?>.rootNavTransition(): ContentTransform {
    val forward = navDepth(targetState) > navDepth(initialState)
    val enter: (Int) -> Int = { if (forward) it / 12 else -it / 12 }
    val exit: (Int) -> Int = { if (forward) -it / 12 else it / 12 }
    return (fadeIn(tween(durationMillis = 294, delayMillis = 126, easing = LinearOutSlowInEasing)) +
        slideInHorizontally(tween(durationMillis = 420, easing = FastOutSlowInEasing), initialOffsetX = enter))
        .togetherWith(
            fadeOut(tween(durationMillis = 126, easing = LinearEasing)) +
                slideOutHorizontally(tween(durationMillis = 420, easing = FastOutSlowInEasing), targetOffsetX = exit),
        )
        .using(SizeTransform(clip = false))
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.BottomBar(
    selected: RootTab,
    floating: Boolean,
    onSelect: (RootTab) -> Unit,
) {
    val container = Rm.card
    val accent = Rm.accent
    if (!floating) {
        // GhostSam non-floating bottom bar: docked edge-to-edge strip.
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            color = container,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BAR_ITEMS.forEach { item ->
                    val active = item.tab == selected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(item.tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = if (active) accent else Rm.muted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.size(2.dp))
                        Text(
                            if (AppLang.zh) item.tab.zh else item.tab.en,
                            color = if (active) accent else Rm.muted,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .fillMaxWidth(),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val barHeight = 64.dp
            val inset = 4.dp
            val tabWidth = (maxWidth - inset * 2) / BAR_ITEMS.size
            val index = BAR_ITEMS.indexOfFirst { it.tab == selected }.coerceAtLeast(0)
            val pillOffset by animateDpAsState(targetValue = inset + tabWidth * index, label = "pill")
            Surface(
                modifier = Modifier.fillMaxWidth().height(barHeight),
                shape = CircleShape,
                color = container,
                tonalElevation = 0.dp,
                shadowElevation = 6.dp,
            ) {
                Box {
                    Box(
                        Modifier
                            .offset(x = pillOffset)
                            .padding(vertical = inset)
                            .width(tabWidth)
                            .height(56.dp)
                            .background(accent.copy(alpha = 0.15f), CircleShape),
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = inset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BAR_ITEMS.forEach { item ->
                            val active = item.tab == selected
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onSelect(item.tab) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    tint = if (active) Rm.onBackground else Rm.muted,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.size(2.dp))
                                Text(
                                    if (AppLang.zh) item.tab.zh else item.tab.en,
                                    color = if (active) Rm.onBackground else Rm.muted,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

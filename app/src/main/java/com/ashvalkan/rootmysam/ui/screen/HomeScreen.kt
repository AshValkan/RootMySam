@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.RootTab
import com.ashvalkan.rootmysam.RootUiState
import com.ashvalkan.rootmysam.SubPage
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.component.InfoRowIcon
import com.ashvalkan.rootmysam.ui.component.RmCard
import com.ashvalkan.rootmysam.ui.theme.errorColors
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors
import com.ashvalkan.rootmysam.ui.theme.successColors
import com.ashvalkan.rootmysam.ui.theme.warningColors

private enum class HeroState { READY, RUNNING, ROOTED, MANAGER_MISSING, DISCONNECTED, FAILED }

@Composable
fun HomeScreen(
    state: RootUiState,
    onRun: () -> Unit,
    onOpenManager: () -> Unit,
    onRequestShizuku: () -> Unit,
    onToggleSelinux: () -> Unit,
    onTab: (RootTab) -> Unit,
    onOpenSubPage: (SubPage) -> Unit,
) {
    val hero = when {
        state.running -> HeroState.RUNNING
        state.rootAchieved -> HeroState.ROOTED
        !state.managerCompatible -> HeroState.MANAGER_MISSING
        !state.shizukuReady -> HeroState.DISCONNECTED
        state.finished -> HeroState.FAILED
        else -> HeroState.READY
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirmSelinux by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text("RootMySam", fontWeight = FontWeight.Bold) },
                expandedHeight = 104.dp,
                collapsedHeight = 64.dp,
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Rm.background,
                    scrolledContainerColor = Rm.background,
                    titleContentColor = Rm.onBackground,
                ),
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp,
                top = inner.calculateTopPadding(),
                bottom = 128.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HeroCard(
                    state = state,
                    hero = hero,
                    onClick = {
                        when (hero) {
                            HeroState.ROOTED -> onOpenManager()
                            HeroState.MANAGER_MISSING -> onRun()
                            HeroState.DISCONNECTED -> onRequestShizuku()
                            HeroState.RUNNING -> Unit
                            HeroState.READY, HeroState.FAILED -> onRun()
                        }
                    },
                )
            }

            item {
                RmCard(color = Rm.card) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoRowIcon(Icons.Rounded.Smartphone, tr("设备型号", "Device model"), state.device.displayModel())
                        InfoRowIcon(Icons.Rounded.Code, tr("设备代号", "Codename"), state.device.device)
                        InfoRowIcon(
                            Icons.Rounded.Layers, tr("设备系列", "Device series"),
                            state.device.model.ifBlank { state.device.device }
                                .ifBlank { tr("未知", "Unknown") },
                            badge = if (state.device.profileId == "unprofiled") {
                                tr("未识别", "none")
                            } else {
                                tr("内置包", "bundled")
                            },
                        )
                        InfoRowIcon(Icons.Rounded.Palette, tr("One UI 版本", "One UI version"), state.device.oneUi.ifBlank { tr("未知", "Unknown") })
                        InfoRowIcon(Icons.Rounded.SettingsInputAntenna, tr("基带版本", "Baseband"), state.device.baseband.ifBlank { tr("未知", "Unknown") })
                        InfoRowIcon(Icons.Rounded.Terminal, tr("内核版本", "Kernel"), state.device.kernel)
                        InfoRowIcon(Icons.Rounded.Fingerprint, tr("系统指纹", "Fingerprint"), state.device.fingerprint)
                        InfoRowIcon(Icons.Rounded.Security, tr("系统 ABI", "System ABI"), state.device.abi)
                    }
                }
            }

            item { SelinuxCard(state.device.selinux) { confirmSelinux = true } }

            item {
                RmCard(
                    color = Rm.card,
                    onClick = { onOpenSubPage(SubPage.TOOLS) },
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        Icon(Icons.Rounded.Apps, null, tint = RmColors.NatsumeGray, modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tr("系统工具", "System tools"),
                                color = Rm.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            )
                            Text(
                                tr("三星隐藏菜单 · Shell · 终端", "Samsung hidden menus · Shell · Terminal"),
                                color = Rm.muted, fontSize = 13.sp,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = Rm.muted, modifier = Modifier.size(20.dp))
                    }
                }
            }

            item {
                Text(
                    tr("仅限安全研究", "Research use only"),
                    color = RmColors.NatsumeGray,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                )
            }
        }
    }

    if (confirmSelinux) {
        val from = state.device.selinux
        val to = if (from == "Enforcing") "Permissive" else "Enforcing"
        AlertDialog(
            onDismissRequest = { confirmSelinux = false },
            containerColor = Rm.cardAlt,
            title = { Text(tr("切换 SELinux 状态", "Switch SELinux"), color = Rm.onBackground, fontSize = 17.sp) },
            text = {
                Text(
                    tr("从 $from 切换到 $to？", "Switch from $from to $to?"),
                    color = Rm.muted, fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSelinux = false
                    onToggleSelinux()
                }) { Text(tr("切换", "Switch"), color = Rm.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSelinux = false }) { Text(tr("取消", "Cancel"), color = Rm.muted) }
            },
        )
    }
}

private data class HeroUi(
    val title: String,
    val detail: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color,
    val decoration: Color,
)

@Composable
private fun HeroCard(state: RootUiState, hero: HeroState, onClick: () -> Unit) {
    // The settings page only selects the NEXT run; show the implementation that is
    // actually loaded in the kernel right now.
    val activeKsu = state.activeKsu ?: state.ksu
    val managerLabel = activeKsu.managerLabel
    val success = successColors()
    val warning = warningColors()
    val error = errorColors()
    val runningPair = if (Rm.isDark) {
        Pair(Color(0xFF1F2F3E), Color(0xFFCFE6FF))
    } else {
        Pair(Color(0xFFD6E7FF), Color(0xFF0D2C4A))
    }
    val ui = when (hero) {
        HeroState.READY -> HeroUi(
            tr("就绪", "Ready"),
            tr("点击执行以获取临时 root 权限", "Tap to run the exploit and gain temporary root"),
            Icons.Rounded.Bolt,
            success.container, success.content, Rm.accent,
        )
        HeroState.RUNNING -> HeroUi(
            tr("执行中", "Running"),
            tr("竞态进行中，请保持等待…", "Race in progress, please hold on…"),
            Icons.Rounded.AutoAwesome,
            runningPair.first, runningPair.second, Rm.accent,
        )
        HeroState.ROOTED -> HeroUi(
            tr("$managerLabel 已启用", "$managerLabel enabled"),
            tr("点击打开管理器", "Tap to open the manager"),
            Icons.Rounded.CheckCircleOutline,
            success.container, success.content, Rm.accent,
        )
        HeroState.MANAGER_MISSING -> HeroUi(
            tr("需要 ${state.ksu.managerLabel} Manager", "${state.ksu.managerLabel} Manager required"),
            tr(
                "执行 exploit 前请先安装 ${state.ksu.managerLabel} Manager",
                "Install ${state.ksu.managerLabel} Manager before running the exploit",
            ),
            Icons.Rounded.Info,
            warning.container, warning.content, RmColors.WarningAccent,
        )
        HeroState.DISCONNECTED -> HeroUi(
            tr("未连接", "Not connected"),
            tr("Shizuku 未连接，点击授权", "Shizuku is not connected — tap to grant"),
            Icons.Rounded.LinkOff,
            warning.container, warning.content, RmColors.WarningAccent,
        )
        HeroState.FAILED -> HeroUi(
            tr("执行失败", "Failed"),
            state.lastError ?: tr("查看日志了解详情", "See logs for details"),
            Icons.Rounded.Info,
            error.container, error.content, RmColors.ErrorContent,
        )
    }

    RmCard(color = ui.container, onClick = onClick, contentPadding = PaddingValues(0.dp)) {
        Box(Modifier.fillMaxWidth().height(105.dp)) {
            Box(
                modifier = Modifier.fillMaxSize().padding(end = 12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = ui.icon,
                    contentDescription = null,
                    tint = ui.decoration,
                    modifier = Modifier.size(130.dp),
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Column {
                    Text(ui.title, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, color = ui.content)
                    Spacer(Modifier.height(1.dp))
                    Text(
                        ui.detail,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = ui.content.copy(alpha = 0.7f),
                    )
                }
            }
            if (hero == HeroState.ROOTED) {
                val info = buildString {
                    append(tr("su · u:r:ksu:s0", "su · u:r:ksu:s0"))
                    append(" · ").append(activeKsu.shortLabel)
                    state.managerVersion?.let { append(" · " + tr("管理器 ", "manager ") + it) }
                }
                Box(
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(info, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ui.content.copy(alpha = 0.8f))
                }
            } else if (hero == HeroState.READY || hero == HeroState.DISCONNECTED) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val connected = state.shizukuReady
                        Icon(
                            imageVector = if (connected) Icons.Rounded.Wifi else Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = ui.content.copy(alpha = if (connected) 1f else 0.7f),
                        )
                        Text(
                            "Shizuku · " + if (connected) tr("已连接", "connected") else tr("未连接", "disconnected"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = ui.content.copy(alpha = if (connected) 1f else 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelinuxCard(selinux: String, onClick: () -> Unit) {
    val stateColor = when (selinux) {
        "Enforcing" -> RmColors.SuccessAccent
        "Permissive" -> RmColors.WarningAccent
        else -> Rm.muted
    }
    RmCard(color = Rm.card, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Icon(Icons.Rounded.Security, null, tint = RmColors.NatsumeGray, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text("SELinux", color = Rm.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    tr("点击切换 Enforcing/Permissive", "Tap to toggle Enforcing/Permissive"),
                    color = Rm.muted, fontSize = 13.sp,
                )
            }
            Text(
                when (selinux) {
                    "Enforcing" -> "Enforcing"
                    "Permissive" -> "Permissive"
                    else -> tr("未知", "Unknown")
                },
                color = stateColor, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

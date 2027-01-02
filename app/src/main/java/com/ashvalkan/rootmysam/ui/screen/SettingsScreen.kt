@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.AppLang
import com.ashvalkan.rootmysam.BuildConfig
import com.ashvalkan.rootmysam.R
import com.ashvalkan.rootmysam.RootUiState
import com.ashvalkan.rootmysam.SubPage
import com.ashvalkan.rootmysam.exploit.ExploitId
import com.ashvalkan.rootmysam.exploit.KsuFlavor
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.component.DropdownSettingRow
import com.ashvalkan.rootmysam.ui.component.PrefRow
import com.ashvalkan.rootmysam.ui.component.RmCard
import com.ashvalkan.rootmysam.ui.component.SectionLabel
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors

@Composable
fun SettingsScreen(
    state: RootUiState,
    onSelectExploit: (ExploitId) -> Unit,
    onSelectKsu: (KsuFlavor) -> Unit,
    onShowAbout: () -> Unit,
    onOpenManager: () -> Unit,
    onOpenSubPage: (SubPage) -> Unit,
) {
    val uri = LocalUriHandler.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val themeLabel = when (state.settings.themeMode) {
        0 -> tr("跟随系统", "Follow system")
        1 -> tr("浅色", "Light")
        else -> tr("深色", "Dark")
    }
    val ksu = state.ksu

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text(tr("设置", "Settings"), fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionLabel(tr("主题", "Theme")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(0.dp)) {
                    PrefRow(
                        title = tr("主题与语言", "Theme & language"),
                        summary = tr("外观、强调色、语言", "Appearance, accent colour, language"),
                        onClick = { onOpenSubPage(SubPage.THEME) },
                        trailing = {
                            Text(themeLabel, color = Rm.muted, fontSize = 13.sp)
                        },
                    )
                }
            }

            item { SectionLabel(tr("提权", "Exploit")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(0.dp)) {
                    Column {
                        DropdownSettingRow(
                            title = tr("漏洞链", "Exploit chain"),
                            summary = tr("首页直接执行；切换后立即生效", "Runs from Home; switching takes effect immediately"),
                            options = ExploitId.entries.toList(),
                            selected = state.exploit,
                            label = { it.cve },
                            optionSummary = { if (AppLang.zh) it.titleZh else it.titleEn },
                            onSelect = onSelectExploit,
                        )
                        PrefDivider()
                        DropdownSettingRow(
                            title = tr("KernelSU 实现", "KernelSU implementation"),
                            summary = tr("下次执行生效，更换内核需重启", "Applies to the next run; swapping kernels requires a reboot"),
                            options = KsuFlavor.entries.toList(),
                            selected = ksu,
                            label = { it.shortLabel },
                            optionSummary = { "uapi ${it.uapi} · ${it.managerLabel}" },
                            onSelect = onSelectKsu,
                        )
                        PrefDivider()
                        PrefRow(
                            title = tr("${ksu.managerLabel} 管理器", "${ksu.managerLabel} manager"),
                            summary = when {
                                state.managerVersion == null ->
                                    tr("未安装 ${ksu.managerPackage}", "${ksu.managerPackage} not installed") +
                                        tr(" · 点击前往 GitHub Releases 下载", " · tap to download from GitHub Releases")
                                !state.managerCompatible ->
                                    tr(
                                        "已装 ${state.managerVersion}，需要 ${ksu.managerExpectedVersion ?: "对应版本"}",
                                        "installed ${state.managerVersion}, need ${ksu.managerExpectedVersion ?: "matching version"}",
                                    )
                                else -> tr("已安装 ${state.managerVersion} · ${ksu.managerPackage}", "installed ${state.managerVersion} · ${ksu.managerPackage}")
                            },
                            onClick = onOpenManager,
                            trailing = {
                                Text(
                                    if (state.managerVersion == null || !state.managerCompatible) tr("安装", "Install") else tr("打开", "Open"),
                                    color = Rm.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            },
                        )
                    }
                }
            }

            item { SectionLabel(tr("实现详情", "Implementation")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailLine("uapi", "${ksu.uapi}")
                        DetailLine(tr("管理器包名", "Manager pkg"), ksu.managerPackage)
                        DetailLine(
                            tr("驱动载荷", "Driver payload"),
                            if (ksu.payloadAssets != null) ksu.payloadAssets else tr("无内置，需自行编译/放置", "not bundled — build & place it"),
                        )
                    }
                }
            }

            item { SectionLabel(tr("关于", "About")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(0.dp)) {
                    PrefRow(
                        title = tr("关于", "About"),
                        summary = "RootMySam v${BuildConfig.VERSION_NAME} · Ash Valkan",
                        onClick = onShowAbout,
                    )
                }
            }
        }
    }

    if (state.showAbout) {
        AlertDialog(
            onDismissRequest = onShowAbout,
            containerColor = Rm.cardAlt,
            confirmButton = {
                TextButton(onClick = onShowAbout) { Text(tr("关闭", "Close"), color = Rm.accent) }
            },
            title = { Text("RootMySam v${BuildConfig.VERSION_NAME}", color = Rm.onBackground) },
            text = {
                Column {
                    Image(
                        painter = painterResource(R.drawable.logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(tr("作者：Ash Valkan", "Author: Ash Valkan"), color = Rm.onBackground, fontSize = 14.sp)
                    Text(
                        "fpsfuxi@icloud.com",
                        color = Rm.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .clickable { runCatching { uri.openUri("mailto:fpsfuxi@icloud.com") } },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(vertical = 6.dp)
                            .clickable {
                                runCatching { uri.openUri("https://github.com/AshValkan/RootMySam") }
                            },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_github),
                            contentDescription = "GitHub",
                            tint = Rm.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "github.com/AshValkan/RootMySam",
                            color = Rm.accent,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(tr("致谢", "Credits"), fontSize = 13.sp, color = Rm.muted)
                    Text(
                        "GhostSam · diabl0w/DFRoot · V4bel/UAR · xplicit-dev/RebirthRoot · " +
                            "tiann/KernelSU · Baka-SU/BakaSU · snothin/KernelSU",
                        fontSize = 12.sp, lineHeight = 17.sp, color = Rm.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "仅用于你拥有或被授权测试的设备。临时 root，重启失效；漏洞链可能导致 panic 或重启。",
                            "Only for devices you own or are authorised to test. Temporary root, lost on reboot; " +
                                "an exploit may panic or reboot the device.",
                        ),
                        fontSize = 11.sp, lineHeight = 16.sp, color = Rm.muted,
                    )
                }
            },
        )
    }
}

@Composable
private fun DetailLine(key: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            key,
            color = RmColors.NatsumeGray,
            fontSize = 12.sp,
            modifier = Modifier.width(76.dp),
        )
        Text(
            value,
            color = Rm.onBackground.copy(alpha = 0.85f),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f),
        )
    }
}

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.KEY_COLOR_OPTIONS
import com.ashvalkan.rootmysam.RootUiState
import com.ashvalkan.rootmysam.SettingsState
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.component.DropdownSettingRow
import com.ashvalkan.rootmysam.ui.component.PrefRow
import com.ashvalkan.rootmysam.ui.component.PrefSwitch
import com.ashvalkan.rootmysam.ui.component.RmCard
import com.ashvalkan.rootmysam.ui.component.SectionLabel
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors

/** GhostSam ThemeSettingsScreen replica: language, colour mode, Monet, key colour, floating bar, page scale. */
@Composable
fun ThemeSettingsScreen(
    state: RootUiState,
    onBack: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
) {
    val s = state.settings
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val languageLabels = listOf(
        tr("跟随系统", "Follow system"),
        tr("简体中文", "简体中文"),
        "English",
    )
    val modeLabels = listOf(
        tr("跟随系统", "Follow system"),
        tr("浅色", "Light"),
        tr("深色", "Dark"),
    )

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text(tr("主题与语言", "Theme & language"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("返回", "Back"),
                            tint = Rm.onBackground,
                        )
                    }
                },
                expandedHeight = 104.dp,
                collapsedHeight = 64.dp,
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Rm.background,
                    scrolledContainerColor = Rm.background,
                    titleContentColor = Rm.onBackground,
                    navigationIconContentColor = Rm.onBackground,
                ),
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp,
                top = inner.calculateTopPadding(),
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionLabel(tr("语言", "Language")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(0.dp)) {
                    DropdownSettingRow(
                        title = tr("语言", "Language"),
                        summary = tr("界面显示语言", "Display language"),
                        icon = Icons.Rounded.Language,
                        options = listOf(0, 1, 2),
                        selected = s.language,
                        label = { languageLabels[it] },
                        onSelect = { v -> onUpdateSettings { it.copy(language = v) } },
                        trailingLabel = languageLabels[s.language.coerceIn(0, 2)],
                    )
                }
            }

            item { SectionLabel(tr("主题", "Theme")) }
            item {
                RmCard(color = Rm.card, contentPadding = PaddingValues(0.dp)) {
                    Column {
                        DropdownSettingRow(
                            title = tr("颜色风格", "Colour mode"),
                            summary = null,
                            icon = Icons.Rounded.BrightnessAuto,
                            options = listOf(0, 1, 2),
                            selected = s.themeMode,
                            label = { modeLabels[it] },
                            onSelect = { v -> onUpdateSettings { it.copy(themeMode = v) } },
                            trailingLabel = modeLabels[s.themeMode.coerceIn(0, 2)],
                        )
                        PrefDivider()
                        PrefSwitch(
                            title = tr("Monet 颜色", "Monet colours"),
                            summary = tr("使用系统壁纸取色，关闭则使用默认配色", "Use wallpaper-derived colours; off = built-in palette"),
                            checked = s.monet,
                            onChecked = { v -> onUpdateSettings { it.copy(monet = v) } },
                        )
                        AnimatedVisibility(
                            visible = s.monet,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column {
                                PrefDivider()
                                val selectedIndex = KEY_COLOR_OPTIONS.indexOfFirst { it.value == s.keyColor }.coerceAtLeast(0)
                                DropdownSettingRow(
                                    title = tr("强调色", "Accent colour"),
                                    summary = null,
                                    icon = Icons.Rounded.Colorize,
                                    options = KEY_COLOR_OPTIONS.indices.toList(),
                                    selected = selectedIndex,
                                    label = { i -> if (com.ashvalkan.rootmysam.AppLang.zh) KEY_COLOR_OPTIONS[i].zh else KEY_COLOR_OPTIONS[i].en },
                                    onSelect = { i -> onUpdateSettings { it.copy(keyColor = KEY_COLOR_OPTIONS[i].value) } },
                                    trailingLabel = if (com.ashvalkan.rootmysam.AppLang.zh) {
                                        KEY_COLOR_OPTIONS[selectedIndex].zh
                                    } else {
                                        KEY_COLOR_OPTIONS[selectedIndex].en
                                    },
                                )
                            }
                        }
                        PrefDivider()
                        PrefSwitch(
                            title = tr("悬浮底栏", "Floating bottom bar"),
                            summary = tr("底部导航悬浮显示", "Show the bottom navigation as a floating pill"),
                            checked = s.floatingBar,
                            onChecked = { v -> onUpdateSettings { it.copy(floatingBar = v) } },
                        )
                        PrefDivider()
                        ScaleSlider(s.pageScale) { v -> onUpdateSettings { it.copy(pageScale = v) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleSlider(pageScale: Float, onCommit: (Float) -> Unit) {
    var value by remember(pageScale) { mutableFloatStateOf(pageScale) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.ZoomOutMap,
                contentDescription = null,
                tint = Rm.onBackground,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                tr("界面缩放", "Interface scale"),
                color = Rm.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text("${(value * 100).toInt()}%", color = Rm.muted, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onCommit(value) },
            valueRange = 0.8f .. 1.1f,
            steps = 2,
            colors = SliderDefaults.colors(
                thumbColor = Rm.accent,
                activeTrackColor = Rm.accent,
                inactiveTrackColor = Rm.border,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("80%", color = Rm.muted, fontSize = 11.sp)
            Text("100%", color = Rm.muted, fontSize = 11.sp)
            Text("110%", color = Rm.muted, fontSize = 11.sp)
        }
    }
}

@Composable
internal fun PrefDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp)
            .height(0.5.dp)
            .background(RmColors.NatsumeGray.copy(alpha = 0.25f)),
    )
}

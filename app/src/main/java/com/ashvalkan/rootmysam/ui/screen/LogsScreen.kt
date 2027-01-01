@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.RootUiState
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.component.HistoryRow
import com.ashvalkan.rootmysam.ui.component.LogText
import com.ashvalkan.rootmysam.ui.component.RmCard
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    state: RootUiState,
    onOpenRunLog: (Int) -> Unit,
    onOpenLiveLog: () -> Unit,
    onCloseRunLog: () -> Unit,
    onClearHistory: () -> Unit,
) {
    val viewText = state.runLogText
    if (viewText != null) {
        RunLogViewer(viewText, onCloseRunLog)
        return
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text(tr("日志", "Logs"), fontWeight = FontWeight.Bold) },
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
            if (state.logs.isNotEmpty()) {
                item {
                    RmCard(
                        color = Rm.card,
                        onClick = onOpenLiveLog,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Icon(Icons.Rounded.Terminal, null, tint = RmColors.NatsumeGray, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tr("查看本次实时日志", "View live log"),
                                    color = Rm.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    tr("共 ${state.logs.size} 行", "${state.logs.size} lines"),
                                    color = Rm.muted, fontSize = 13.sp,
                                )
                            }
                            Text(tr("打开", "Open"), color = Rm.accent, fontSize = 13.sp)
                        }
                    }
                }
            }

            if (state.history.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(tr("暂无执行历史", "No runs yet"), color = RmColors.NatsumeGray, fontSize = 13.sp)
                    }
                }
            } else {
                itemsIndexed(state.history) { index, entry ->
                    val fmt = SimpleDateFormat("M月d日 HH:mm:ss", Locale.CHINA)
                    HistoryRow(
                        success = entry.success,
                        title = if (entry.success) tr("成功", "Succeeded") else tr("失败", "Failed"),
                        subtitle = "${fmt.format(Date(entry.timeMs))} · " +
                            "${"%.1f".format(entry.durationMs / 1000.0)}s · ${entry.cve} · ${entry.ksu}",
                        onClick = { onOpenRunLog(index) },
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Rounded.DeleteSweep, null, tint = Rm.muted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(tr("清空记录", "Clear history"), color = Rm.muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunLogViewer(text: String, onCloseRunLog: () -> Unit) {
    val listState = rememberLazyListState()
    val lines = text.lines()
    LaunchedEffect(lines.size) { runCatching { listState.scrollToItem(lines.size) } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        tr("执行详情", "Run details"),
                        fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCloseRunLog) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("返回", "Back"), tint = Rm.onBackground)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Rm.background,
                    titleContentColor = Rm.onBackground,
                ),
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding())
                .padding(horizontal = 12.dp),
        ) {
            RmCard(
                color = Rm.card,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
            ) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(lines) { _, line -> LogText(line) }
                }
            }
            Spacer(Modifier.height(110.dp))
        }
    }
}

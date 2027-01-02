@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.AppLang
import com.ashvalkan.rootmysam.data.SYSTEM_TOOLS
import com.ashvalkan.rootmysam.data.SYSTEM_TOOLS_MORE
import com.ashvalkan.rootmysam.data.SystemTool
import com.ashvalkan.rootmysam.data.SystemToolKind
import com.ashvalkan.rootmysam.exploit.ShellChannel
import com.ashvalkan.rootmysam.exploit.ShellResult
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.component.RmCard
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val DEBOUNCE_MILLIS = 3_000L

private val TOOL_ICONS: Map<String, ImageVector> = mapOf(
    "terminal" to Icons.Rounded.Terminal,
    "shell_identity" to Icons.Rounded.Fingerprint,
    "band_selection" to Icons.Rounded.SettingsInputAntenna,
    "service_mode" to Icons.Rounded.Radio,
    "band_priority" to Icons.AutoMirrored.Rounded.Sort,
    "preconfig" to Icons.Rounded.Tune,
    "global_hidden" to Icons.Rounded.Visibility,
    "field_test" to Icons.Rounded.Science,
    "debug_menu" to Icons.Rounded.BugReport,
    "usb_settings" to Icons.Rounded.Usb,
    "ims_settings" to Icons.Rounded.Call,
    "dm_mode" to Icons.Rounded.AdminPanelSettings,
    "regional_mode" to Icons.Rounded.Public,
    "parser_secret_code" to Icons.Rounded.Dialpad,
    "sideload" to Icons.Rounded.SystemUpdate,
)

/**
 * System tools screen, following GhostSam's implementation:
 *  - availability probes run with a 4-way concurrency gate and a 60 s cache
 *  - channel failures / timeouts / empty output are never treated as available or cached
 *  - tapping a tool without a channel requests Shizuku permission instead of doing nothing
 *  - short debounce for toasts and the shell-identity snackbar
 */
@Composable
fun SystemToolsScreen(
    channel: ShellChannel,
    legacy: Boolean,
    shizukuReady: Boolean,
    onBack: () -> Unit,
    onOpenMore: (() -> Unit)?,
    onOpenTerminal: () -> Unit,
    onRequestShizuku: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val tools = if (legacy) SYSTEM_TOOLS_MORE else SYSTEM_TOOLS
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var channelOk by remember { mutableStateOf(false) }
    val availability = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(shizukuReady) {
        channelOk = withContext(Dispatchers.IO) {
            shizukuReady || channel.suAvailable() || channel.shizukuReady()
        }
    }

    LaunchedEffect(channelOk, legacy) {
        availability.clear()
        if (!channelOk) return@LaunchedEffect
        val gate = Semaphore(2)
        coroutineScope {
            tools.map { tool ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val check = tool.checkCommand
                        val available = if (check == null) {
                            true
                        } else {
                            val cached = ToolAvailabilityCache.get(tool.id)
                            if (cached != null) {
                                cached
                            } else {
                                // Retry a couple of times: Shizuku remote-process starts can transiently
                                // fail/time out, and an app-uid fallback rejects `cmd package`.
                                var ok = false
                                var lastOut = ""
                                for (attempt in 0 until 3) {
                                    lastOut = channel.execPrivileged(check, 8_000)
                                    ok = !ShellResult.isChannelFailure(lastOut) && isToolAvailable(lastOut)
                                    if (ok) break
                                    Thread.sleep(250L * (attempt + 1))
                                }
                                val transient = ShellResult.isChannelFailure(lastOut) ||
                                    lastOut.contains("Exception occurred while executing", ignoreCase = true)
                                if (!transient) ToolAvailabilityCache.put(tool.id, ok)
                                ok
                            }
                        }
                        tool.id to available
                    }
                }
            }.awaitAll().forEach { (id, ok) -> availability[id] = ok }
        }
    }

    var lastActionAt by remember { mutableLongStateOf(0L) }
    fun debounced(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionAt < DEBOUNCE_MILLIS) return false
        lastActionAt = now
        return true
    }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun showSnackbar(text: String) {
        scope.launch {
            snackbarHost.showSnackbar(message = text, duration = SnackbarDuration.Short)
        }
    }

    fun gateNoChannel() {
        if (!debounced()) return
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (running) {
            onRequestShizuku()
            toast(tr("请授予 Shizuku 权限", "Grant Shizuku permission"))
        } else {
            toast(
                tr(
                    "Shizuku 服务未运行，请先启动 Shizuku 或开启无线调试",
                    "Shizuku is not running — start Shizuku or enable wireless debugging",
                ),
            )
        }
    }

    fun runTool(tool: SystemTool) {
        scope.launch {
            if (tool.id == "shell_identity" && !debounced()) return@launch
            if (!channelOk) {
                gateNoChannel()
                return@launch
            }
            val result = withContext(Dispatchers.IO) { channel.execPrivileged(tool.command, 20_000) }
            if (tool.id == "shell_identity") {
                showSnackbar(result.trim().ifBlank { "(no output)" })
            } else if (
                ShellResult.isChannelFailure(result) ||
                result.startsWith("Error") ||
                result.startsWith("No activity") ||
                result.contains("does not exist", ignoreCase = true)
            ) {
                if (result.contains("Permission Denial", ignoreCase = true) ||
                    result.contains("not exported", ignoreCase = true)
                ) {
                    // uid 2000 / app-uid cannot start these Samsung components: root required.
                    toast(
                        tr(
                            "该入口需要 root：请在 KernelSU 管理器中授予 RootMySam su 权限后重试",
                            "This entry needs root — grant RootMySam su in the KernelSU manager and retry",
                        ),
                    )
                } else {
                    toast(result.lineSequence().firstOrNull { it.isNotBlank() } ?: result)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Rm.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        if (legacy) tr("更多工具", "More tools") else tr("系统工具", "System tools"),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("返回", "Back"), tint = Rm.onBackground)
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!legacy && !channelOk) {
                item {
                    RmCard(color = com.ashvalkan.rootmysam.ui.theme.beanYellowColors().container) {
                        Text(
                            tr(
                                "请连接无线调试或授权 Shizuku 后重试（点击任一工具可重新请求 Shizuku 权限）",
                                "Connect wireless debugging or grant Shizuku to run these tools (tap any tool to request permission)",
                            ),
                            color = com.ashvalkan.rootmysam.ui.theme.beanYellowColors().content,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            items(tools, key = { it.id }) { tool ->
                val available = availability[tool.id] ?: true
                val dimmed = !channelOk || !available
                val title = if (AppLang.zh) tool.titleZh else tool.titleEn
                val summary = (if (AppLang.zh) tool.summaryZh else tool.summaryEn) +
                    if (!available) tr("（当前固件不可用）", " (unavailable on this firmware)") else ""
                RmCard(
                    color = Rm.card,
                    onClick = {
                        when {
                            !channelOk -> gateNoChannel()
                            !available -> if (debounced()) {
                                toast(
                                    tr(
                                        "当前固件中不存在该功能所需的三星组件，可能已被三星移除",
                                        "The Samsung component this tool needs is missing on this firmware",
                                    ),
                                )
                            }
                            tool.kind == SystemToolKind.TERMINAL -> onOpenTerminal()
                            else -> runTool(tool)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            TOOL_ICONS[tool.id] ?: Icons.Rounded.MoreHoriz,
                            contentDescription = null,
                            tint = if (dimmed) RmColors.NatsumeGray.copy(alpha = 0.4f) else RmColors.NatsumeGray,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.size(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Rm.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(summary, color = Rm.muted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = Rm.muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (!legacy && onOpenMore != null) {
                item(key = "more_entry") {
                    RmCard(color = Rm.card, onClick = onOpenMore, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MoreHoriz, null, tint = RmColors.NatsumeGray, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.size(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("更多工具", "More tools"), color = Rm.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    tr("部分固件不一定可用", "Not every tool is available on every firmware"),
                                    color = Rm.muted, fontSize = 12.sp,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = Rm.muted, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Availability verdict for the two probe shapes used by SYSTEM_TOOLS:
 *  - `pm path <pkg>` succeeds with a `package:` line
 *  - `cmd package resolve-activity --brief -n <component>` succeeds with a `<pkg>/<.Activity>` line
 * Positive evidence wins so harmless warnings on stderr never dim a working tool; missing/error
 * output (e.g. "No activity found", SecurityException under the app uid) never counts.
 */
private fun isToolAvailable(out: String): Boolean {
    if (ShellResult.isChannelFailure(out) || out == ShellResult.NO_OUTPUT_MARKER) return false
    val lines = out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    if (lines.any { it.startsWith("No activity found", ignoreCase = true) }) return false
    if (lines.any { it.startsWith("package:") }) return true
    val component = Regex("^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+$")
    return lines.any { component.matches(it) }
}

private object ToolAvailabilityCache {
    private const val TTL_MILLIS = 60_000L

    private data class Entry(val available: Boolean, val atMillis: Long)

    private val cache = HashMap<String, Entry>()

    @Synchronized
    fun get(key: String): Boolean? {
        val entry = cache[key] ?: return null
        if (SystemClock.elapsedRealtime() - entry.atMillis > TTL_MILLIS) {
            cache.remove(key)
            return null
        }
        return entry.available
    }

    @Synchronized
    fun put(key: String, available: Boolean) {
        cache[key] = Entry(available, SystemClock.elapsedRealtime())
    }
}

package com.ashvalkan.rootmysam

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ashvalkan.rootmysam.data.DeviceInfo
import com.ashvalkan.rootmysam.data.DeviceProbe
import com.ashvalkan.rootmysam.exploit.ExploitEngine
import com.ashvalkan.rootmysam.exploit.ExploitId
import com.ashvalkan.rootmysam.exploit.HistoryEntry
import com.ashvalkan.rootmysam.exploit.HistoryStore
import com.ashvalkan.rootmysam.exploit.KsuFlavor
import com.ashvalkan.rootmysam.exploit.ManagerHelper
import com.ashvalkan.rootmysam.exploit.RunOptions
import com.ashvalkan.rootmysam.exploit.ShellChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RootTab(val zh: String, val en: String) { HOME("首页", "Home"), LOGS("日志", "Logs"), SETTINGS("设置", "Settings") }

/** Pushed pages above the tab scaffold (GhostSam routes). */
enum class SubPage { THEME, TOOLS, TOOLS_MORE, TERMINAL }

@Immutable
data class SettingsState(
    /** 0 follow system / 1 light / 2 dark (GhostSam numbering). */
    val themeMode: Int = 2,
    /** 0 follow system / 1 zh-CN / 2 en. */
    val language: Int = 0,
    val monet: Boolean = false,
    /** ARGB accent override (0 = default/dynamic). */
    val keyColor: Int = 0,
    val floatingBar: Boolean = true,
    /** UI scale 0.8 .. 1.1 (GhostSam 界面缩放). */
    val pageScale: Float = 1f,
)

@Immutable
data class RootUiState(
    val tab: RootTab = RootTab.HOME,
    val subPage: SubPage? = null,
    val exploit: ExploitId = ExploitId.CVE_2026_99491,
    val ksu: KsuFlavor = KsuFlavor.WEISHU,
    val device: DeviceInfo = DeviceInfo(),
    val shizukuReady: Boolean = false,
    val running: Boolean = false,
    val phase: String = "idle",
    val logs: List<String> = emptyList(),
    val rootAchieved: Boolean = false,
    val finished: Boolean = false,
    val lastError: String? = null,
    val settings: SettingsState = SettingsState(),
    val history: List<HistoryEntry> = emptyList(),
    val runLogText: String? = null,
    val showAbout: Boolean = false,
    /** Manager of [ksu] installed on device (null = missing). */
    val managerVersion: String? = null,
    val ksuLoaded: Boolean = false,
    /** KSU implementation actually loaded in the kernel (null when not rooted). */
    val activeKsu: KsuFlavor? = null,
    val askInstallManager: Boolean = false,
) {
    val managerInstalled: Boolean get() = managerVersion != null

    val managerCompatible: Boolean
        get() {
            val v = managerVersion ?: return false
            val expected = ksu.managerExpectedVersion ?: return true
            return v == expected
        }
}

class RootMySamViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("rootmysam", 0)
    private val shell = ShellChannel(app)
    private val engine = ExploitEngine(app, shell)

    /** Exposed for the system-tools / terminal pages (privileged shell + su). */
    val channel: ShellChannel get() = shell

    private val _state = MutableStateFlow(
        RootUiState(
            exploit = ExploitId.fromKey(prefs.getString("exploit", null)),
            ksu = KsuFlavor.fromKey(prefs.getString("ksu", null)),
            settings = SettingsState(
                themeMode = prefs.getInt("themeMode2", 2),
                language = prefs.getInt("language", 0),
                monet = prefs.getBoolean("monet", false),
                keyColor = prefs.getInt("keyColor", 0),
                floatingBar = prefs.getBoolean("floatingBar", true),
                pageScale = prefs.getFloat("pageScale", 1f),
            ),
            history = HistoryStore.load(app),
        )
    )
    val state: StateFlow<RootUiState> = _state.asStateFlow()

    private var lastRunStart = 0L
    private val logBuffer = StringBuilder()

    init {
        AppLang.apply(_state.value.settings.language)
        refresh()
    }

    private fun managerVersionOf(flavor: KsuFlavor): String? =
        ManagerHelper.installedVersion(getApplication(), flavor.managerPackage)

    fun refresh() {
        val app = getApplication<Application>()
        val ksu = _state.value.ksu
        val ksuLoaded = shell.execCapture("grep -q '^kernelsu ' /proc/modules 2>/dev/null && echo __KSU__ || echo __NO__")
            .contains("__KSU__")
        val activeKsu = if (ksuLoaded) detectActiveKsu() else null
        _state.update {
            it.copy(
                device = DeviceProbe.snapshot(app) { cmd -> shell.execCapture(cmd).trim() },
                shizukuReady = shell.shizukuReady(),
                rootAchieved = it.rootAchieved || shell.isDeviceRooted() || shell.isRoot(),
                managerVersion = managerVersionOf(ksu),
                ksuLoaded = ksuLoaded,
                activeKsu = activeKsu,
            )
        }
    }

    /**
     * Which KernelSU implementation is actually loaded in the kernel. The settings page only
     * selects the next run; the hero card must reflect what the last exploit really installed.
     *
     * The BakaSU kernel prints "full_version: ...@BakaSU" during init; the weishu/official one
     * does not. Fallback: the staged ksud banner ("ksud 1.0.0" = BakaSU, "ksud 3.3.2" = weishu).
     */
    private fun detectActiveKsu(): KsuFlavor? {
        val dmesg = runCatching {
            shell.execPrivileged("su -c 'dmesg 2>/dev/null | grep -i kernelsu | tail -100'")
        }.getOrDefault("")
        if (dmesg.contains("BakaSU", ignoreCase = true)) return KsuFlavor.BAKASU
        if (dmesg.contains("Initialized with driver version", ignoreCase = true) ||
            dmesg.contains("KernelSU:", ignoreCase = true)
        ) {
            return KsuFlavor.WEISHU
        }
        val ksud = runCatching {
            shell.execPrivileged("su -c '/data/adb/ksud --version 2>/dev/null'")
        }.getOrDefault("")
        return when {
            ksud.contains("1.0.0") -> KsuFlavor.BAKASU
            ksud.contains("3.3.2") -> KsuFlavor.WEISHU
            else -> null
        }
    }

    fun selectTab(tab: RootTab) = _state.update {
        it.copy(tab = tab, subPage = null, runLogText = if (tab == RootTab.LOGS) null else it.runLogText)
    }

    fun openSubPage(page: SubPage) = _state.update { it.copy(subPage = page) }

    fun closeSubPage() = _state.update { it.copy(subPage = null) }

    fun selectExploit(id: ExploitId) {
        prefs.edit().putString("exploit", id.key).apply()
        _state.update { it.copy(exploit = id, lastError = null) }
    }

    fun selectKsu(flavor: KsuFlavor) {
        prefs.edit().putString("ksu", flavor.key).apply()
        _state.update { it.copy(ksu = flavor) }
        refresh()
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        val next = transform(_state.value.settings)
        prefs.edit()
            .putInt("themeMode2", next.themeMode)
            .putInt("language", next.language)
            .putBoolean("monet", next.monet)
            .putInt("keyColor", next.keyColor)
            .putBoolean("floatingBar", next.floatingBar)
            .putFloat("pageScale", next.pageScale)
            .apply()
        AppLang.apply(next.language)
        _state.update { it.copy(settings = next) }
    }

    fun clearHistory() {
        HistoryStore.save(getApplication(), emptyList())
        _state.update { it.copy(history = emptyList(), runLogText = null) }
    }

    fun openRunLog(index: Int) {
        val entry = _state.value.history.getOrNull(index) ?: return
        val text = runCatching { entry.logFile(getApplication()).readText() }.getOrDefault("(日志文件缺失)")
        _state.update { it.copy(runLogText = text) }
    }

    fun openLiveLog() = _state.update { it.copy(runLogText = it.logs.joinToString("\n").ifBlank { "(尚无输出)" }) }

    fun closeRunLog() = _state.update { it.copy(runLogText = null) }

    fun toggleAbout() = _state.update { it.copy(showAbout = !it.showAbout) }

    fun clearLogs() = _state.update { it.copy(logs = emptyList(), lastError = null, finished = false) }

    fun toggleSelinux() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val current = _state.value.device.selinux
            val target = if (current == "Enforcing") "0" else "1"
            append(">>> setenforce $target")
            val inner = "setenforce $target 2>&1"
            val rc = shell.execStreaming(if (shell.hasSu()) "su -c \"$inner\"" else inner, 15) { append(">>> $it") }
            append(">>> setenforce rc=$rc")
            refresh()
        }
    }

    // ---- manager ---------------------------------------------------------

    fun requestInstallManager() = _state.update { it.copy(askInstallManager = true) }

    fun dismissInstallManager() = _state.update { it.copy(askInstallManager = false) }

    fun confirmInstallManager() {
        val flavor = _state.value.ksu
        val app = getApplication<Application>()
        _state.update { it.copy(askInstallManager = false) }
        val ok = ManagerHelper.openReleases(app, flavor.managerReleasesUrl)
        append(
            if (ok) ">>> 已打开浏览器前往 ${flavor.managerLabel} GitHub Releases 下载管理器: ${flavor.managerReleasesUrl}"
            else "!! 无法打开浏览器: ${flavor.managerReleasesUrl}"
        )
    }

    fun openManager() {
        val current = _state.value
        val flavor = current.ksu
        val app = getApplication<Application>()
        if (!current.managerCompatible) {
            requestInstallManager()
            return
        }
        val ok = ManagerHelper.open(app, flavor.managerPackage)
        if (!ok) append("!! 无法打开 ${flavor.managerLabel} (${flavor.managerPackage})")
    }

    private fun append(line: String) {
        logBuffer.appendLine(line)
        _state.update { st ->
            val next = if (st.logs.size >= 2000) st.logs.drop(500) + line else st.logs + line
            st.copy(logs = next)
        }
    }

    fun start() {
        if (_state.value.running) return
        // Already rooted: ignore the trigger, never re-run the exploit chain.
        if (_state.value.rootAchieved || shell.isDeviceRooted()) {
            _state.update { it.copy(rootAchieved = true, phase = "rooted") }
            return
        }
        val current = _state.value
        if (!current.managerCompatible) {
            _state.update { it.copy(askInstallManager = true) }
            return
        }
        val exploit = current.exploit
        val ksu = current.ksu
        val opts = RunOptions()
        lastRunStart = System.currentTimeMillis()
        logBuffer.setLength(0)
        _state.update {
            it.copy(
                running = true, finished = false, rootAchieved = false, lastError = null,
                phase = "starting", logs = emptyList(),
            )
        }
        append(">>> 目标实现: ${if (AppLang.zh) ksu.labelZh else ksu.labelEn}")
        viewModelScope.launch {
            engine.run(exploit, ksu, opts) { event ->
                when (event) {
                    is ExploitEngine.Event.Log -> append(event.line)
                    is ExploitEngine.Event.Phase -> _state.update { it.copy(phase = event.phase) }
                    is ExploitEngine.Event.Finished -> {
                        val duration = System.currentTimeMillis() - lastRunStart
                        val entry = HistoryEntry(
                            timeMs = lastRunStart,
                            success = event.success,
                            durationMs = duration,
                            cve = exploit.cve,
                            ksu = ksu.shortLabel,
                        )
                        HistoryStore.append(getApplication(), entry)
                        HistoryStore.saveRunLog(getApplication(), lastRunStart, logBuffer.toString())
                        val err = when {
                            event.success -> null
                            event.rootEvidence && !event.ksuLoaded ->
                                tr("已拿到 root，但 ${ksu.shortLabel} 驱动未加载（见日志）",
                                    "Root obtained, but the ${ksu.shortLabel} driver did not load (see logs)")
                            !event.rootEvidence -> tr("漏洞链未产出 root 标记", "No root marker from the exploit chain")
                            else -> null
                        }
                        _state.update {
                            it.copy(
                                running = false,
                                finished = true,
                                rootAchieved = event.success,
                                phase = if (event.success) "rooted" else "failed",
                                lastError = err,
                                history = HistoryStore.load(getApplication()),
                            )
                        }
                        refresh()
                    }
                }
            }
        }
    }

    fun shizukuGranted() = refresh()
}

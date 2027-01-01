package com.ashvalkan.rootmysam.data

enum class SystemToolKind { COMMAND, TERMINAL }

data class SystemTool(
    val id: String,
    val titleZh: String,
    val titleEn: String,
    val summaryZh: String,
    val summaryEn: String,
    val kind: SystemToolKind,
    val command: String = "",
    /** Availability probe: usable when output is non-blank and not an error. */
    val checkCommand: String? = null,
)

private const val HIDDEN_EXTRA = " -e 7267864872 72678647376477466"

private fun checkActivity(component: String) =
    "cmd package resolve-activity --brief -n $component"

private fun checkPackage(pkg: String) = "pm path $pkg"

/** Same list as GhostSam's `SystemTools` (Samsung hidden menus + shell identity + terminal). */
val SYSTEM_TOOLS: List<SystemTool> = listOf(
    SystemTool(
        "terminal", "终端", "Terminal",
        "交互式 Shell(su / Shizuku)", "Interactive shell (su / Shizuku)",
        SystemToolKind.TERMINAL,
    ),
    SystemTool(
        "shell_identity", "Shell 身份", "Shell identity",
        "确认 uid、SELinux 上下文与内核信息", "Show uid, SELinux context and kernel info",
        SystemToolKind.COMMAND,
        command = "id && uname -a",
    ),
    SystemTool(
        "band_selection", "频段选择", "Band selection",
        "打开隐藏的网络频段选择", "Open the hidden network band selection",
        SystemToolKind.COMMAND,
        command = "am start com.samsung.android.app.telephonyui/.hiddennetworksetting.MainActivity",
        checkCommand = checkActivity("com.samsung.android.app.telephonyui/.hiddennetworksetting.MainActivity"),
    ),
    SystemTool(
        "service_mode", "服务模式", "Service mode",
        "触发三星服务模式广播（等效拨号 *#2263#）", "Trigger the Samsung service mode broadcast (*#2263#)",
        SystemToolKind.COMMAND,
        command = "am broadcast -a com.samsung.android.action.SECRET_CODE " +
            "-d android_secret_code://2263 " +
            "-n com.sec.android.RilServiceModeApp/.SecKeyStringBroadcastReceiver",
        checkCommand = checkPackage("com.sec.android.RilServiceModeApp"),
    ),
    SystemTool(
        "preconfig", "预配置菜单", "Preconfig menu",
        "打开三星预配置页面", "Open the Samsung pre-configuration screen",
        SystemToolKind.COMMAND,
        command = "am start -n com.samsung.android.cidmanager/.modules.preconfig.PreconfigActivity " +
            "-a com.samsung.android.action.SECRET_CODE -d secret_code://27262826 --ei type 2",
        checkCommand = checkActivity("com.samsung.android.cidmanager/.modules.preconfig.PreconfigActivity"),
    ),
    SystemTool(
        "usb_settings", "USB 设置", "USB settings",
        "打开 USB 模式配置", "Open the USB mode configuration",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.usbsettings/.USBSettings",
        checkCommand = checkActivity("com.sec.usbsettings/.USBSettings"),
    ),
    SystemTool(
        "ims_settings", "IMS 设置", "IMS settings",
        "打开 IMS 设置，请谨慎操作", "Open IMS settings — use with care",
        SystemToolKind.COMMAND,
        command = "am start -n com.samsung.advp.imssettings/.MainActivity",
        checkCommand = checkActivity("com.samsung.advp.imssettings/.MainActivity"),
    ),
    SystemTool(
        "parser_secret_code", "秘码解析器", "Secret code parser",
        "打开三星秘码输入页面", "Open the Samsung secret-code input screen",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.android.app.parser/.SecretCodeIME",
        checkCommand = checkActivity("com.sec.android.app.parser/.SecretCodeIME"),
    ),
    SystemTool(
        "sideload", "侧载菜单", "Sideload menu",
        "触发 FOTA SecretCodeReceiver 广播", "Fire the FOTA SecretCodeReceiver broadcast",
        SystemToolKind.COMMAND,
        command = "am broadcast -n com.wssyncmldm/com.idm.fotaagent.receiver.SecretCodeReceiver",
        checkCommand = checkPackage("com.wssyncmldm"),
    ),
)

/** GhostSam's `SystemToolsLegacy` — shown under 更多工具. */
val SYSTEM_TOOLS_MORE: List<SystemTool> = listOf(
    SystemTool(
        "band_priority", "频段优先级", "Band priority",
        "打开隐藏的频段优先级编辑器", "Open the hidden band priority editor",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.BandPriorityEdit$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.BandPriorityEdit"),
    ),
    SystemTool(
        "global_hidden", "全局隐藏菜单", "Global hidden menu",
        "启用全局隐藏菜单开关", "Enable the global hidden menu",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.GlobalHiddenMenuEnable$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.GlobalHiddenMenuEnable"),
    ),
    SystemTool(
        "field_test", "场测模式", "Field test mode",
        "打开三星场测信息", "Open the Samsung field-test screen",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.FIELDTESTMODE$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.FIELDTESTMODE"),
    ),
    SystemTool(
        "debug_menu", "调试菜单", "Debug menu",
        "打开三星调试菜单", "Open the Samsung debug menu",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.DEBUGMENU$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.DEBUGMENU"),
    ),
    SystemTool(
        "dm_mode", "设备管理模式（DM）", "Device management (DM)",
        "打开隐藏的设备管理模式", "Open the hidden device management mode",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.DmMode$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.DmMode"),
    ),
    SystemTool(
        "regional_mode", "区域模式", "Regional mode",
        "打开韩版 / 印度 / Sprint 隐藏模式", "Open the Korea / India / Sprint hidden mode",
        SystemToolKind.COMMAND,
        command = "am start -n com.sec.hiddenmenu/.KOREA_Mode$HIDDEN_EXTRA",
        checkCommand = checkActivity("com.sec.hiddenmenu/.KOREA_Mode"),
    ),
)

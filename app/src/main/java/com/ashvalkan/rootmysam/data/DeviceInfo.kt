package com.ashvalkan.rootmysam.data

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class DeviceInfo(
    val manufacturer: String = "",
    val model: String = "",
    val device: String = "",
    val fingerprint: String = "",
    val androidRelease: String = "",
    val sdk: Int = 0,
    val kernel: String = "",
    val abi: String = "",
    val oneUi: String = "",
    val baseband: String = "",
    val selinux: String = "",
    val ksuLoaded: Boolean = false,
    val ksuModuleVersion: String = "",
    val rootProcess: Boolean = false,
    val shizukuInstalled: Boolean = false,
    val managerPackages: List<String> = emptyList(),
    val profileId: String = "unprofiled",
) {
    fun displayModel(): String = listOf(manufacturer, model).filter { it.isNotBlank() }.joinToString(" ")

    /** Known firmware profiles shipped in assets/profiles (kernel-release substring -> id). */
    fun matchProfile(kernelRelease: String): String {
        val hints = mapOf(
            "S9370ZCUCDZL4" to "sm9370-s9370zcucdzl4",
        )
        return hints.entries.firstOrNull { kernelRelease.contains(it.key) }?.value ?: "unprofiled"
    }

    /** Rough KMI tag used to pick a payload profile. */
    fun kmiTag(): String {
        val v = kernel.substringBefore("-").trim()
        val parts = v.split(".")
        if (parts.size < 2) return "unknown"
        return when {
            v.startsWith("6.6") -> "android15-6.6"
            v.startsWith("6.12") -> "android16-6.12"
            v.startsWith("6.18") -> "android17-6.18"
            v.startsWith("6.1") -> "android14-6.1"
            v.startsWith("5.15") -> "android13-5.15"
            v.startsWith("5.10") -> "android12-5.10"
            else -> "linux-${parts[0]}.${parts[1]}"
        }
    }
}

object DeviceProbe {
    private val MANAGER_CANDIDATES = listOf(
        "me.weishu.kernelsu" to "KernelSU",
        "com.resukisu.resukisu" to "BakaSU",
        "com.kowx712.kernelsu" to "KowSU",
        "com.sukisu.ultra" to "SukiSU Ultra",
        "com.resukisu.resukisu" to "ReSukiSU",
        "com.rifsxd.ksunext" to "KernelSU Next",
        "com.dark.ksu.manager" to "KSU Manager (dark)",
        "com.derq31.kernelsu" to "KernelSU (derq31)",
    )

    private fun readText(path: String): String = runCatching { File(path).readText().trim() }.getOrDefault("")

    private fun getprop(name: String): String = runCatching {
        ProcessBuilder("getprop", name).start().inputStream.bufferedReader().readText().trim()
    }.getOrDefault("")

    private fun oneUiString(raw: String): String {
        val v = raw.toIntOrNull() ?: return raw
        if (v <= 0) return ""
        val major = v / 10000
        val minor = (v / 100) % 100
        return "$major.$minor"
    }

    fun snapshot(context: Context, shellCapture: ((String) -> String)? = null): DeviceInfo {
        val pm = context.packageManager
        val installed = MANAGER_CANDIDATES.mapNotNull { (pkg, label) ->
            runCatching { pm.getPackageInfo(pkg, 0) }.fold(onSuccess = { label }, onFailure = { null })
        }
        val ksuLoaded = readText("/sys/module/kernelsu/version").isNotEmpty() ||
            runCatching { File("/proc/modules").readText().lines().any { it.startsWith("kernelsu ") } }.getOrDefault(false)
        val selinux = when (readText("/sys/fs/selinux/enforce")) {
            "1" -> "Enforcing"
            "0" -> "Permissive"
            else -> (shellCapture?.invoke("getenforce") ?: runCatching {
                ProcessBuilder("getenforce").start().inputStream.bufferedReader().readLine()?.trim() ?: ""
            }.getOrDefault("")).ifBlank { "Unknown" }
        }
        val kernel = System.getProperty("os.version").orEmpty()
        val baseband = listOf("gsm.version.baseband", "ro.build.expect.baseband", "ro.baseband.version")
            .map { getprop(it) }.firstOrNull { it.isNotBlank() }?.split(",").run {
                (this ?: emptyList()).firstOrNull { it.isNotBlank() }
            } ?: ""
        return DeviceInfo(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            fingerprint = getprop("ro.build.fingerprint").ifBlank { Build.FINGERPRINT.orEmpty() },
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdk = Build.VERSION.SDK_INT,
            kernel = kernel,
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            oneUi = oneUiString(getprop("ro.build.version.oneui")),
            baseband = baseband.ifBlank { getprop("ro.build.display.id") },
            selinux = selinux,
            ksuLoaded = ksuLoaded,
            ksuModuleVersion = readText("/sys/module/kernelsu/version"),
            rootProcess = runCatching { ProcessBuilder("sh", "-c", "id -u").start().inputStream.bufferedReader().readText().trim() == "0" }.getOrDefault(false),
            shizukuInstalled = runCatching { pm.getPackageInfo("moe.shizuku.privileged.api", 0); true }.getOrDefault(false),
            managerPackages = installed,
            profileId = DeviceInfo().matchProfile(kernel),
        )
    }
}

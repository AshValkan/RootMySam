package com.ashvalkan.rootmysam

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

/** Runtime language selection (0 follow system, 1 zh-CN, 2 en). Backed by Compose state. */
object AppLang {
    private val _zh = mutableStateOf(true)
    var zh: Boolean
        get() = _zh.value
        set(value) { _zh.value = value }

    fun resolve(mode: Int): Boolean = when (mode) {
        1 -> true
        2 -> false
        else -> Locale.getDefault().language.startsWith("zh")
    }

    fun apply(mode: Int) {
        zh = resolve(mode)
    }
}

/** Mirrors GhostSam's `tr()`: pick the string for the active language. */
fun tr(zh: String, en: String): String = if (AppLang.zh) zh else en

data class KeyColorOption(val value: Int, val zh: String, val en: String)

/** Same 16 key colours as GhostSam (ui/theme/Colors.kt keyColorOptions). */
val KEY_COLOR_OPTIONS: List<KeyColorOption> = listOf(
    KeyColorOption(0, "跟随系统", "System default"),
    KeyColorOption(Color(0xFFF44336).toArgb(), "红", "Red"),
    KeyColorOption(Color(0xFFE91E63).toArgb(), "粉", "Pink"),
    KeyColorOption(Color(0xFF9C27B0).toArgb(), "紫", "Purple"),
    KeyColorOption(Color(0xFF673AB7).toArgb(), "深紫", "Deep purple"),
    KeyColorOption(Color(0xFF3F51B5).toArgb(), "靛蓝", "Indigo"),
    KeyColorOption(Color(0xFF2196F3).toArgb(), "蓝", "Blue"),
    KeyColorOption(Color(0xFF00BCD4).toArgb(), "青", "Cyan"),
    KeyColorOption(Color(0xFF009688).toArgb(), "蓝绿", "Teal"),
    KeyColorOption(Color(0xFF4FAF50).toArgb(), "绿", "Green"),
    KeyColorOption(Color(0xFFFFEB3B).toArgb(), "黄", "Yellow"),
    KeyColorOption(Color(0xFFFFC107).toArgb(), "琥珀", "Amber"),
    KeyColorOption(Color(0xFFFF9800).toArgb(), "橙", "Orange"),
    KeyColorOption(Color(0xFF795548).toArgb(), "棕", "Brown"),
    KeyColorOption(Color(0xFF607D8F).toArgb(), "蓝灰", "Blue grey"),
    KeyColorOption(Color(0xFFFF9CA8).toArgb(), "樱粉", "Sakura"),
)

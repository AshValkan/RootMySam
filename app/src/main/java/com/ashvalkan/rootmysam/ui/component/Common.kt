@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.ui.theme.Rm
import com.ashvalkan.rootmysam.ui.theme.RmColors

/** Miuix-style rounded card (GhostSam `Card`), Material 3 Surface underneath. */
@Composable
fun RmCard(
    modifier: Modifier = Modifier,
    color: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = color ?: Rm.card,
        tonalElevation = 0.dp,
    ) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

/** GhostSam SectionLabel: 14sp medium, NatsumeGray, 4dp leading inset. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = RmColors.NatsumeGray,
        modifier = modifier.padding(start = 4.dp),
    )
}

/** GhostSam InfoRow: 22dp gray icon, 14sp medium label, 13sp muted value under it. */
@Composable
fun InfoRowIcon(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = RmColors.NatsumeGray, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = Rm.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (badge != null) {
                    Box(
                        Modifier
                            .background(Rm.cardAlt, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(badge, color = Rm.muted, fontSize = 11.sp)
                    }
                }
            }
            Text(value, color = Rm.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

/**
 * GhostSam/Miuix preference row: title + summary on the left, optional trailing content.
 * Leading icons are intentionally absent, exactly like GhostSam's SwitchPreference rows.
 */
@Composable
fun PrefRow(
    title: String,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    titleColor: Color = Rm.onBackground,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Rm.onBackground, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(summary, color = Rm.muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        } else if (onClick != null) {
            Icon(Icons.Rounded.ChevronRight, null, tint = Rm.muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun PrefSwitch(
    title: String,
    summary: String?,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    PrefRow(title = title, summary = summary, trailing = {
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Rm.background,
                checkedTrackColor = Rm.accent,
                uncheckedThumbColor = Rm.muted,
                uncheckedTrackColor = Rm.cardAlt,
                uncheckedBorderColor = Rm.border,
            ),
        )
    })
}

/** Trailing-value dropdown: tapping anywhere on the row opens the menu. */
@Composable
fun <T> DropdownSettingRow(
    title: String,
    summary: String?,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    optionSummary: ((T) -> String?)? = null,
    trailingLabel: String? = null,
    icon: ImageVector? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        PrefRow(
            title = title,
            summary = summary,
            icon = icon,
            onClick = { expanded = true },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trailingLabel ?: label(selected),
                        color = Rm.muted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp),
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        null,
                        tint = Rm.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Rm.cardAlt,
            shape = RoundedCornerShape(14.dp),
        ) {
            options.forEach { opt ->
                val sub = optionSummary?.invoke(opt)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                label(opt),
                                fontSize = 14.sp,
                                fontWeight = if (opt == selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (opt == selected) Rm.accent else Rm.onBackground,
                            )
                            if (!sub.isNullOrBlank()) {
                                Text(sub, fontSize = 11.sp, color = Rm.muted)
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    },
                )
            }
        }
    }
}

/** Log line (GhostSam LogText: 10sp monospace, muted, semantic colors on top). */
@Composable
fun LogText(text: String, modifier: Modifier = Modifier) {
    val accent = Rm.accent
    val success = RmColors.SuccessAccent
    val color = when {
        text.startsWith(">>>") -> accent
        text.startsWith("!!") -> RmColors.ErrorContent
        text.contains("PWN_SUCCESS") || text.contains("ROOT DONE") || text.contains("uid=0(root)") -> success
        else -> Rm.onBackground.copy(alpha = 0.6f)
    }
    Text(
        text = text,
        modifier = modifier,
        fontFamily = FontFamily.Monospace,
        fontSize = 10.sp,
        lineHeight = 15.sp,
        color = color,
    )
}

/** History entry row for the 日志 tab. */
@Composable
fun HistoryRow(
    success: Boolean,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
) {
    RmCard(
        color = Rm.card,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                contentDescription = null,
                tint = if (success) RmColors.SuccessAccent else RmColors.ErrorContent,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Rm.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = Rm.muted, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Rm.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun StatusDot(color: Color) {
    Box(Modifier.size(8.dp).background(color, CircleShape))
}

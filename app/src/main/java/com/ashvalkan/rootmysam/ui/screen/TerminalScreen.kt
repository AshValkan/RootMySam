@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ashvalkan.rootmysam.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashvalkan.rootmysam.exploit.ShellChannel
import com.ashvalkan.rootmysam.tr
import com.ashvalkan.rootmysam.ui.theme.Rm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.lang.Process

private const val TERMINAL_BUFFER_LIMIT = 200_000

/** GhostSam SystemTerminalScreen replica: persistent shell (su → Shizuku sh → local sh). */
@Composable
fun TerminalScreen(channel: ShellChannel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var output by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("$ ") }
    val process = remember { mutableStateOf<Process?>(null) }
    var finished by remember { mutableStateOf(false) }

    fun append(text: String) {
        output = (output + text).takeLast(TERMINAL_BUFFER_LIMIT)
    }

    LaunchedEffect(Unit) {
        val proc = withContext(Dispatchers.IO) { channel.spawnShell() }
        if (proc == null) {
            append(tr("无法创建 Shell（su / Shizuku 均不可用）\n", "Failed to spawn a shell (neither su nor Shizuku is available)\n"))
            finished = true
            return@LaunchedEffect
        }
        process.value = proc
        val isRoot = withContext(Dispatchers.IO) { channel.hasDirectSu() }
        prompt = if (isRoot) "# " else "$ "
        append(
            tr("RootMySam Shell · ", "RootMySam Shell · ") +
                if (isRoot) "su (root)\n" else tr("sh (uid 2000) · root 需在管理器授权本应用\n", "sh (uid 2000) · grant this app su in the manager for root\n"),
        )
        fun readLoop(reader: () -> BufferedReader) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val r = reader()
                        while (isActive) {
                            val line = r.readLine() ?: break
                            append(line + "\n")
                        }
                    }
                }
            }
        }
        readLoop { proc.inputStream.bufferedReader() }
        readLoop { proc.errorStream.bufferedReader() }
        runCatching {
            proc.outputStream.write("pwd\nid\n".toByteArray())
            proc.outputStream.flush()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { process.value?.destroy() }
            process.value = null
        }
    }

    LaunchedEffect(output) {
        runCatching { scroll.animateScrollTo(scroll.maxValue) }
    }

    fun send() {
        val cmd = input.trim()
        if (cmd.isEmpty()) return
        input = ""
        append("$prompt$cmd\n")
        val proc = process.value
        if (proc == null) {
            append(tr("Shell 未运行\n", "Shell is not running\n"))
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                proc.outputStream.write((cmd + "\n").toByteArray())
                proc.outputStream.flush()
            }.onFailure { append("!! ${it.message}\n") }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Rm.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(tr("终端", "Terminal"), fontWeight = FontWeight.SemiBold, fontSize = 17.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding())
                .padding(horizontal = 12.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    output,
                    color = Rm.onBackground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp)
                    .background(Rm.card, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(prompt, color = Rm.accent, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f)) {
                    if (input.isEmpty()) {
                        Text(
                            tr("输入命令…", "Type a command…"),
                            color = Rm.muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        textStyle = TextStyle(
                            color = Rm.onBackground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                        ),
                        cursorBrush = SolidColor(Rm.accent),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                IconButton(onClick = { send() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Send, tr("发送", "Send"), tint = Rm.accent)
                }
            }
        }
    }
}

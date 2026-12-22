package com.htp.gamebooster.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htp.gamebooster.adb.HtpAdbManager
import com.htp.gamebooster.macro.MacroActionType
import com.htp.gamebooster.macro.MacroProfile
import com.htp.gamebooster.macro.MacroRepository
import com.htp.gamebooster.macro.MacroRunner
import com.htp.gamebooster.macro.MacroStep
import com.htp.gamebooster.ui.theme.*

@Composable
fun MacroScreen(adbManager: HtpAdbManager) {
    val context = LocalContext.current
    val adbState by adbManager.connectionState.collectAsState()
    val isRunning by MacroRunner.isRunning.collectAsState()
    val activeName by MacroRunner.activeMacroName.collectAsState()

    var macros by remember { mutableStateOf(MacroRepository.loadMacros(context)) }

    // Create Macro Builder State
    var showBuilder by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf(MacroActionType.SWIPE) }
    var x1Text by remember { mutableStateOf("850") }
    var y1Text by remember { mutableStateOf("820") }
    var x2Text by remember { mutableStateOf("850") }
    var y2Text by remember { mutableStateOf("420") }
    var durationText by remember { mutableStateOf("95") }
    var delayText by remember { mutableStateOf("100") }
    var repeatText by remember { mutableStateOf("1") }
    var pendingSteps by remember { mutableStateOf<List<MacroStep>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MACRO CHẠM & VUỐT (ADB)",
                    color = NeonCyan,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Chạy chuỗi Tap/Swipe qua ADB (dùng luyện tập & thao tác nhanh)",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
            FilledTonalButton(
                onClick = { showBuilder = !showBuilder },
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonCyan.copy(alpha = 0.16f))
            ) {
                Icon(Icons.Default.Add, null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showBuilder) "Đóng" else "Tạo mới", color = NeonCyan, fontSize = 12.sp)
            }
        }

        if (adbState != HtpAdbManager.AdbState.CONNECTED) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AmberWarn.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, AmberWarn),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Lưu ý: Hãy kết nối ADB ở tab 'ADB' để có thể chạy các Macro chạm/vuốt trên màn hình.",
                    color = AmberWarn,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (isRunning) {
            Card(
                colors = CardDefaults.cardColors(containerColor = FireOrange.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, FireOrange),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Đang chạy: ${activeName ?: "Macro"}",
                        color = FireOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = { MacroRunner.stop() },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Icon(Icons.Default.Stop, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dừng", color = Color.White)
                    }
                }
            }
        }

        if (showBuilder) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tạo Macro mới", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Tên Macro (vd: Kéo tâm nhanh)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroActionType.entries.forEach { t ->
                            FilterChip(
                                selected = actionType == t,
                                onClick = { actionType = t },
                                label = { Text(t.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = x1Text,
                            onValueChange = { x1Text = it.filter(Char::isDigit) },
                            label = { Text("X1") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = y1Text,
                            onValueChange = { y1Text = it.filter(Char::isDigit) },
                            label = { Text("Y1") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (actionType == MacroActionType.SWIPE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = x2Text,
                                onValueChange = { x2Text = it.filter(Char::isDigit) },
                                label = { Text("X2") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = y2Text,
                                onValueChange = { y2Text = it.filter(Char::isDigit) },
                                label = { Text("Y2") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (actionType == MacroActionType.SWIPE) {
                            OutlinedTextField(
                                value = durationText,
                                onValueChange = { durationText = it.filter(Char::isDigit) },
                                label = { Text("Thời gian vuốt (ms)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = delayText,
                            onValueChange = { delayText = it.filter(Char::isDigit) },
                            label = { Text("Chờ sau bước (ms)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val step = MacroStep(
                                type = actionType,
                                x1 = x1Text.toIntOrNull() ?: 500,
                                y1 = y1Text.toIntOrNull() ?: 500,
                                x2 = x2Text.toIntOrNull() ?: 500,
                                y2 = y2Text.toIntOrNull() ?: 300,
                                durationMs = durationText.toIntOrNull() ?: 100,
                                delayAfterMs = delayText.toLongOrNull() ?: 100L
                            )
                            pendingSteps = pendingSteps + step
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, NeonCyan)
                    ) {
                        Text("+ Thêm bước (${pendingSteps.size} bước)", color = NeonCyan)
                    }

                    if (pendingSteps.isNotEmpty()) {
                        pendingSteps.forEachIndexed { idx, s ->
                            Text(
                                text = "${idx + 1}. ${s.type.label} (${s.x1},${s.y1})" +
                                    if (s.type == MacroActionType.SWIPE) " -> (${s.x2},${s.y2}) [${s.durationMs}ms]" else "",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = repeatText,
                        onValueChange = { repeatText = it.filter(Char::isDigit) },
                        label = { Text("Số lần lặp (1 - 50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (pendingSteps.isEmpty()) {
                                Toast.makeText(context, "Hãy thêm ít nhất 1 bước!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val profile = MacroProfile(
                                id = "macro_${System.currentTimeMillis()}",
                                name = newName.ifBlank { "Macro tùy chỉnh" },
                                description = "${pendingSteps.size} bước • Lặp ${repeatText.toIntOrNull() ?: 1} lần",
                                steps = pendingSteps,
                                repeatCount = (repeatText.toIntOrNull() ?: 1).coerceIn(1, 50)
                            )
                            MacroRepository.saveMacro(context, profile)
                            macros = MacroRepository.loadMacros(context)
                            pendingSteps = emptyList()
                            newName = ""
                            showBuilder = false
                            Toast.makeText(context, "Đã lưu Macro!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                    ) {
                        Text("Lưu Macro", color = Color(0xFF001F24), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Macro List
        macros.forEach { macro ->
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(macro.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "${macro.description} • ${macro.steps.size} bước (Lặp ${macro.repeatCount}x)",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = {
                            MacroRepository.deleteMacro(context, macro.id)
                            macros = MacroRepository.loadMacros(context)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = DangerRed)
                        }
                    }

                    macro.steps.forEachIndexed { idx, s ->
                        Text(
                            text = "Bước ${idx + 1}: ${s.type.label} (${s.x1}, ${s.y1})" +
                                (if (s.type == MacroActionType.SWIPE) " → (${s.x2}, ${s.y2}) trong ${s.durationMs}ms" else "") +
                                " • Chờ ${s.delayAfterMs}ms",
                            color = NeonCyan,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = {
                            MacroRunner.runMacro(
                                adbManager = adbManager,
                                profile = macro,
                                onError = { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chạy thử Macro", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

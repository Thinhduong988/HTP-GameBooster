package com.htp.gamebooster.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htp.gamebooster.adb.HtpAdbManager
import com.htp.gamebooster.adb.NsdDiscoveryHelper
import com.htp.gamebooster.adb.PairingReplyReceiver
import com.htp.gamebooster.system.DeviceMonitor
import com.htp.gamebooster.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AdbTweaksScreen(adbManager: HtpAdbManager) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adbState by adbManager.connectionState.collectAsState()
    val logs by adbManager.adbLogs.collectAsState()

    val nsdHelper = remember { NsdDiscoveryHelper(context) }
    val discoveredPair by nsdHelper.pairingEndpoint.collectAsState()
    val discoveredConnect by nsdHelper.connectEndpoint.collectAsState()

    DisposableEffect(Unit) {
        nsdHelper.startDiscovery()
        onDispose { nsdHelper.stopDiscovery() }
    }

    var hostInput by remember { mutableStateOf("127.0.0.1") }
    var pairPortInput by remember { mutableStateOf("") }
    var pairCodeInput by remember { mutableStateOf("") }
    var connectPortInput by remember { mutableStateOf("") }

    LaunchedEffect(discoveredPair) {
        discoveredPair?.let { ep ->
            hostInput = ep.host
            pairPortInput = ep.port.toString()
        }
    }
    LaunchedEffect(discoveredConnect) {
        discoveredConnect?.let { ep ->
            if (hostInput.isBlank()) hostInput = ep.host
            connectPortInput = ep.port.toString()
        }
    }

    // Tweak states
    var dpiValue by remember { mutableFloatStateOf(480f) }
    var pointerSpeed by remember { mutableFloatStateOf(2f) } // -7..7
    var fixedPerfMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "GỠ LỖI KHÔNG DÂY & TINH CHỈNH",
            color = NeonCyan,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        // Wireless Debugging Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(
                1.dp,
                if (adbState == HtpAdbManager.AdbState.CONNECTED) EmeraldOk.copy(alpha = 0.6f)
                else BorderSubtle
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "1. Ghép đôi & Kết nối ADB (Android 11+)",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = when (adbState) {
                            HtpAdbManager.AdbState.CONNECTED -> "ĐÃ KẾT NỐI"
                            HtpAdbManager.AdbState.PAIRING -> "ĐANG GHÉP..."
                            HtpAdbManager.AdbState.CONNECTING -> "ĐANG NỐI..."
                            HtpAdbManager.AdbState.DISCONNECTED -> "CHƯA NỐI"
                        },
                        color = when (adbState) {
                            HtpAdbManager.AdbState.CONNECTED -> EmeraldOk
                            HtpAdbManager.AdbState.DISCONNECTED -> AmberWarn
                            else -> NeonCyan
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    "Bước 1: Bật 'Gỡ lỗi không dây' trong Tùy chọn nhà phát triển.\n" +
                        "Bước 2: Bấm 'Thông báo nhập mã' hoặc chia đôi màn hình -> chọn 'Ghép đôi thiết bị bằng mã ghép đôi'.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { DeviceMonitor.openDeveloperSettings(context) },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Settings, null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mở Nhà phát triển", color = NeonCyan, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            PairingReplyReceiver.showPairingNotification(
                                context = context,
                                host = hostInput.ifBlank { "127.0.0.1" },
                                port = discoveredPair?.port ?: pairPortInput.toIntOrNull()
                            )
                            Toast.makeText(
                                context,
                                "Đã hiện thông báo nhập mã! Hãy kéo thanh thông báo xuống khi thấy mã 6 số.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, FireOrange.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, null, tint = FireOrange, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thông báo nhập mã", color = FireOrange, fontSize = 12.sp)
                    }
                }

                if (discoveredPair != null || discoveredConnect != null) {
                    Text(
                        text = buildString {
                            discoveredPair?.let { append("• Tìm thấy cổng ghép đôi: ${it.host}:${it.port}\n") }
                            discoveredConnect?.let { append("• Tìm thấy cổng kết nối: ${it.host}:${it.port}") }
                        }.trim(),
                        color = EmeraldOk,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pairPortInput,
                        onValueChange = { pairPortInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cổng ghép đôi", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pairCodeInput,
                        onValueChange = { if (it.length <= 6) pairCodeInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Mã 6 số", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val port = pairPortInput.toIntOrNull()
                        if (port == null || pairCodeInput.length != 6) {
                            Toast.makeText(context, "Nhập đúng cổng ghép đôi và mã 6 số", Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                val res = adbManager.pairDevice(hostInput.ifBlank { "127.0.0.1" }, port, pairCodeInput)
                                if (res.getOrDefault(false)) {
                                    adbManager.autoConnectTls(4000L)
                                }
                            }
                        }
                    },
                    enabled = adbState != HtpAdbManager.AdbState.PAIRING,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Ghép đôi (Pair)", color = Color.White, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = BorderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = connectPortInput,
                        onValueChange = { connectPortInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cổng kết nối", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val port = connectPortInput.toIntOrNull()
                                if (port != null) {
                                    adbManager.connectToDevice(hostInput.ifBlank { "127.0.0.1" }, port)
                                } else {
                                    adbManager.autoConnectTls(5000L)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Kết nối", color = Color(0xFF001F24), fontWeight = FontWeight.Bold)
                    }
                    if (adbState == HtpAdbManager.AdbState.CONNECTED) {
                        OutlinedButton(
                            onClick = { scope.launch { adbManager.disconnectAdb() } },
                            border = BorderStroke(1.dp, DangerRed),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Ngắt", color = DangerRed)
                        }
                    }
                }
            }
        }

        // System Tweaks Card (ADB)
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "2. Tinh chỉnh DPI & Tốc độ chạm (qua ADB)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                // DPI
                Text("Mật độ hiển thị (DPI): ${dpiValue.roundToInt()}", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = dpiValue,
                    onValueChange = { dpiValue = it },
                    valueRange = 320f..720f,
                    colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(420, 480, 540, 600, 680).forEach { preset ->
                        FilterChip(
                            selected = dpiValue.roundToInt() == preset,
                            onClick = { dpiValue = preset.toFloat() },
                            label = { Text("$preset") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                adbManager.execShell("wm density ${dpiValue.roundToInt()}")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Áp dụng DPI", color = Color(0xFF001F24), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { scope.launch { adbManager.execShell("wm density reset") } },
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("DPI gốc", color = TextPrimary)
                    }
                }

                HorizontalDivider(color = BorderSubtle)

                // Pointer Speed
                Text("Tốc độ con trỏ hệ thống: ${pointerSpeed.roundToInt()} (-7 đến +7)", color = TextPrimary, fontSize = 13.sp)
                Slider(
                    value = pointerSpeed,
                    onValueChange = { pointerSpeed = it },
                    valueRange = -7f..7f,
                    steps = 13,
                    colors = SliderDefaults.colors(thumbColor = FireOrange, activeTrackColor = FireOrange)
                )
                Button(
                    onClick = {
                        scope.launch {
                            adbManager.execShell("settings put system pointer_speed ${pointerSpeed.roundToInt()}")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lưu tốc độ con trỏ", color = Color.White, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = BorderSubtle)

                // Long press timeout & Animation
                Text("Độ trễ chạm giữ & Hoạt ảnh:", color = TextPrimary, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { scope.launch { adbManager.execShell("settings put secure long_press_timeout 200") } },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) { Text("Chạm 200ms", fontSize = 12.sp, color = NeonCyan) }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                adbManager.execShell("settings put global window_animation_scale 0")
                                adbManager.execShell("settings put global transition_animation_scale 0")
                                adbManager.execShell("settings put global animator_duration_scale 0")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) { Text("Tắt hoạt ảnh", fontSize = 12.sp, color = NeonCyan) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chế độ hiệu năng cố định", color = TextPrimary, fontSize = 13.sp)
                        Text("Giữ xung nhịp ổn định (Android 12+)", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = fixedPerfMode,
                        onCheckedChange = { enabled ->
                            fixedPerfMode = enabled
                            scope.launch {
                                adbManager.execShell("cmd power set-fixed-performance-mode-enabled $enabled")
                            }
                        }
                    )
                }
            }
        }

        // ADB Console Log
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF07090D)),
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("NHẬT KÝ LỆNH ADB", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (logs.isEmpty()) {
                    Text("Chưa có lệnh nào được thực thi.", color = TextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                } else {
                    logs.takeLast(8).forEach { line ->
                        Text(
                            text = line,
                            color = if (line.startsWith("✓")) EmeraldOk else if (line.startsWith("✗")) DangerRed else TextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

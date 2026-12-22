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
    val isConnected = adbState == HtpAdbManager.AdbState.CONNECTED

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
            hostInput = ep.host
            connectPortInput = ep.port.toString()
        }
    }

    var dpiValue by remember { mutableFloatStateOf(480f) }
    var pointerSpeed by remember { mutableFloatStateOf(3f) }
    var fixedPerfMode by remember { mutableStateOf(false) }

    fun runAdbCmd(cmd: String, successToast: String? = null) {
        if (!isConnected) {
            Toast.makeText(context, "Bạn chưa kết nối ADB ở Bước 2!", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val res = adbManager.execShell(cmd)
            res.onSuccess { out ->
                if (out.contains("SecurityException", true) || out.contains("Permission denial", true)) {
                    Toast.makeText(
                        context,
                        "Máy chặn quyền Settings: hãy bật 'Gỡ lỗi USB (Cài đặt bảo mật)' trong Nhà phát triển",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (successToast != null) {
                    Toast.makeText(context, successToast, Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                Toast.makeText(context, "Lỗi ADB: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Prominent Status Banner
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isConnected) EmeraldOk.copy(alpha = 0.14f) else AmberWarn.copy(alpha = 0.12f)
            ),
            border = BorderStroke(1.5.dp, if (isConnected) EmeraldOk else AmberWarn),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Default.CheckCircle else Icons.Default.WifiTethering,
                        contentDescription = null,
                        tint = if (isConnected) EmeraldOk else AmberWarn,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = when (adbState) {
                                HtpAdbManager.AdbState.CONNECTED -> "ADB ĐÃ KẾT NỐI"
                                HtpAdbManager.AdbState.PAIRING -> "ĐANG GHÉP ĐÔI..."
                                HtpAdbManager.AdbState.CONNECTING -> "ĐANG KẾT NỐI..."
                                HtpAdbManager.AdbState.DISCONNECTED -> "CHƯA KẾT NỐI ADB"
                            },
                            color = if (isConnected) EmeraldOk else AmberWarn,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isConnected)
                                "Sẵn sàng chỉnh DPI, Tốc độ chạm & chạy Macro"
                            else
                                "Làm theo 2 bước dưới đây để kết nối không cần root",
                            color = TextPrimary,
                            fontSize = 11.sp
                        )
                    }
                }
                if (isConnected) {
                    TextButton(
                        onClick = {
                            runAdbCmd("id && wm density", "ADB hoạt động bình thường!")
                        }
                    ) {
                        Text("Test", color = EmeraldOk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Step 1: Pair
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "BƯỚC 1: GHÉP ĐÔI (CHỈ CẦN LÀM 1 LẦN)",
                    color = NeonCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
                Text(
                    "1) Bấm 'Mở Nhà phát triển' → bật 'Gỡ lỗi không dây'.\n" +
                        "2) Bấm 'Thông báo nhập mã' để hiện khung nhập trên thanh thông báo.\n" +
                        "3) Chọn 'Ghép đôi thiết bị bằng mã ghép đôi' và nhập mã 6 số.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { DeviceMonitor.openDeveloperSettings(context) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                        border = BorderStroke(1.dp, NeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Settings, null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mở Nhà phát triển", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            PairingReplyReceiver.showPairingNotification(
                                context = context,
                                host = hostInput.ifBlank { "127.0.0.1" },
                                port = discoveredPair?.port ?: pairPortInput.toIntOrNull()
                            )
                            Toast.makeText(
                                context,
                                "Đã hiện thông báo! Kéo thanh thông báo xuống để nhập mã 6 số.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                        border = BorderStroke(1.dp, FireOrange),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, null, tint = FireOrange, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thông báo nhập mã", color = FireOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (discoveredPair != null) {
                    Text(
                        "✓ Tự tìm thấy cổng ghép đôi: ${discoveredPair!!.port}",
                        color = EmeraldOk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pairPortInput,
                        onValueChange = { pairPortInput = it.filter(Char::isDigit) },
                        label = { Text("Cổng (5 số)", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pairCodeInput,
                        onValueChange = { if (it.length <= 6) pairCodeInput = it.filter(Char::isDigit) },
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
                            Toast.makeText(context, "Nhập đủ cổng (5 số) và mã 6 số!", Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                val res = adbManager.pairDevice(hostInput, port, pairCodeInput)
                                if (res.getOrDefault(false)) {
                                    Toast.makeText(context, "Ghép đôi thành công! Đang tự kết nối...", Toast.LENGTH_SHORT).show()
                                    val cPort = discoveredConnect?.port ?: connectPortInput.toIntOrNull()
                                    if (cPort != null) {
                                        adbManager.connectToDevice(hostInput, cPort)
                                    } else {
                                        adbManager.autoConnectTls(5000L)
                                    }
                                }
                            }
                        }
                    },
                    enabled = adbState != HtpAdbManager.AdbState.PAIRING,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("GHÉP ĐÔI NGAY", color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Step 2: Connect
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "BƯỚC 2: KẾT NỐI ADB",
                    color = NeonCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
                Text(
                    if (discoveredConnect != null)
                        "✓ Đã tự phát hiện cổng kết nối: ${discoveredConnect!!.port} (bấm nút xanh bên dưới)"
                    else
                        "Bấm 'Tự động kết nối', hoặc nhập cổng 5 số hiển thị ở màn hình Gỡ lỗi không dây.",
                    color = if (discoveredConnect != null) EmeraldOk else TextMuted,
                    fontSize = 12.sp
                )

                Button(
                    onClick = {
                        scope.launch {
                            val dPort = discoveredConnect?.port
                            if (dPort != null) {
                                adbManager.connectToDevice(discoveredConnect!!.host, dPort)
                            } else {
                                adbManager.autoConnectTls(5000L)
                            }
                        }
                    },
                    enabled = adbState != HtpAdbManager.AdbState.CONNECTING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Bolt, null, tint = Color(0xFF001F24))
                    Spacer(Modifier.width(6.dp))
                    Text("TỰ ĐỘNG KẾT NỐI (1 CHẠM)", color = Color(0xFF001F24), fontWeight = FontWeight.ExtraBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = connectPortInput,
                        onValueChange = { connectPortInput = it.filter(Char::isDigit) },
                        label = { Text("Cổng kết nối thủ công", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val p = connectPortInput.toIntOrNull()
                            if (p == null) {
                                Toast.makeText(context, "Nhập cổng 5 số", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch { adbManager.connectToDevice(hostInput, p) }
                            }
                        },
                        border = BorderStroke(1.dp, NeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Kết nối", color = NeonCyan)
                    }
                    if (isConnected) {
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

        // System Tweaks Card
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
                    "TINH CHỈNH HỆ THỐNG (ADB)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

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
                        onClick = { runAdbCmd("wm density ${dpiValue.roundToInt()}", "Đã đổi DPI thành ${dpiValue.roundToInt()}") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Áp dụng DPI", color = Color(0xFF001F24), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { runAdbCmd("wm density reset", "Đã khôi phục DPI gốc") },
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("DPI gốc", color = TextPrimary)
                    }
                }

                HorizontalDivider(color = BorderSubtle)

                Text("Tốc độ con trỏ hệ thống: ${pointerSpeed.roundToInt()} (-7 đến +7)", color = TextPrimary, fontSize = 13.sp)
                Slider(
                    value = pointerSpeed,
                    onValueChange = { pointerSpeed = it },
                    valueRange = -7f..7f,
                    steps = 13,
                    colors = SliderDefaults.colors(thumbColor = FireOrange, activeTrackColor = FireOrange)
                )
                Button(
                    onClick = { runAdbCmd("settings put system pointer_speed ${pointerSpeed.roundToInt()}", "Đã lưu tốc độ con trỏ!") },
                    colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lưu tốc độ con trỏ", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { runAdbCmd("settings put secure long_press_timeout 200", "Đã giảm độ trễ chạm 200ms") },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) { Text("Chạm 200ms", fontSize = 12.sp, color = NeonCyan) }
                    OutlinedButton(
                        onClick = {
                            runAdbCmd(
                                "settings put global window_animation_scale 0 && settings put global transition_animation_scale 0 && settings put global animator_duration_scale 0",
                                "Đã tắt hoạt ảnh!"
                            )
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
                            runAdbCmd("cmd power set-fixed-performance-mode-enabled $enabled", "Đã cập nhật chế độ hiệu năng!")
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
                            color = when {
                                line.startsWith("✓") -> EmeraldOk
                                line.startsWith("✗") -> DangerRed
                                line.startsWith("⚠") -> AmberWarn
                                else -> TextPrimary
                            },
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

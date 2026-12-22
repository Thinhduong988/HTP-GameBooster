package com.htp.gamebooster.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htp.gamebooster.adb.HtpAdbManager
import com.htp.gamebooster.overlay.CrosshairOverlayService
import com.htp.gamebooster.overlay.GameSidebarService
import com.htp.gamebooster.system.DeviceMonitor
import com.htp.gamebooster.system.DeviceTelemetry
import com.htp.gamebooster.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    adbManager: HtpAdbManager,
    onNavigateToAdb: () -> Unit,
    onNavigateToCrosshair: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adbState by adbManager.connectionState.collectAsState()
    val overlayRunning by CrosshairOverlayService.isRunning.collectAsState()
    val sidebarRunning by GameSidebarService.isRunning.collectAsState()

    var telemetry by remember { mutableStateOf(DeviceMonitor.readTelemetry(context)) }
    var pingMs by remember { mutableStateOf<Int?>(null) }
    var isBoosting by remember { mutableStateOf(false) }
    var boostStatusText by remember { mutableStateOf<String?>(null) }
    val ffPackage = remember { DeviceMonitor.findFreeFirePackage(context) }

    LaunchedEffect(Unit) {
        pingMs = DeviceMonitor.measurePingMs()
        while (true) {
            telemetry = DeviceMonitor.readTelemetry(context)
            delay(2500L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "HTP BOOSTER",
                    color = NeonCyan,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "${telemetry.deviceModel} • ${telemetry.androidVersion}",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
            Surface(
                onClick = onNavigateToAdb,
                shape = RoundedCornerShape(20.dp),
                color = if (adbState == HtpAdbManager.AdbState.CONNECTED)
                    EmeraldOk.copy(alpha = 0.16f) else AmberWarn.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    if (adbState == HtpAdbManager.AdbState.CONNECTED) EmeraldOk else AmberWarn
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (adbState == HtpAdbManager.AdbState.CONNECTED)
                            Icons.Default.CheckCircle else Icons.Default.WifiTethering,
                        contentDescription = null,
                        tint = if (adbState == HtpAdbManager.AdbState.CONNECTED) EmeraldOk else AmberWarn,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (adbState == HtpAdbManager.AdbState.CONNECTED) "ADB Đã kết nối" else "Chưa bật ADB",
                        color = if (adbState == HtpAdbManager.AdbState.CONNECTED) EmeraldOk else AmberWarn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Telemetry Card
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
                    text = "TRẠNG THÁI THIẾT BỊ",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                val ramProgress = if (telemetry.totalRamMb > 0)
                    telemetry.usedRamMb.toFloat() / telemetry.totalRamMb.toFloat() else 0f

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("RAM Đang dùng", color = TextPrimary, fontSize = 13.sp)
                        Text(
                            "${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB (Trống ${telemetry.availableRamMb} MB)",
                            color = NeonCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ramProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = if (ramProgress > 0.85f) FireOrange else NeonCyan,
                        trackColor = BorderSubtle
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricChip(
                        label = "Pin & Nhiệt độ",
                        value = "${telemetry.batteryLevel}% • ${telemetry.batteryTempC}°C",
                        accent = if (telemetry.batteryTempC >= 41f) FireOrange else EmeraldOk,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    MetricChip(
                        label = "DPI / Width",
                        value = "${telemetry.currentDensityDpi} dpi / ${telemetry.currentSmallestWidthDp}dp",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Ping mạng: ${pingMs?.let { "${it} ms" } ?: "Đang đo..."}",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                pingMs = null
                                pingMs = DeviceMonitor.measurePingMs()
                            }
                        }
                    ) {
                        Text("Đo lại", color = NeonCyan, fontSize = 12.sp)
                    }
                }
            }
        }

        // One-Tap Game Boost Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.RocketLaunch,
                        contentDescription = null,
                        tint = FireOrange,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            "CHẾ ĐỘ CHIẾN FREE FIRE",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (adbState == HtpAdbManager.AdbState.CONNECTED)
                                "ADB đã sẵn sàng: Tối ưu hoạt ảnh 0.5x, dọn RAM nền, hiệu năng cao"
                            else
                                "Kết nối ADB Gỡ lỗi không dây để mở khóa chỉnh DPI & tốc độ chạm",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                if (boostStatusText != null) {
                    Text(
                        text = boostStatusText!!,
                        color = EmeraldOk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                isBoosting = true
                                if (adbState == HtpAdbManager.AdbState.CONNECTED) {
                                    adbManager.execShell("settings put global window_animation_scale 0.5")
                                    adbManager.execShell("settings put global transition_animation_scale 0.5")
                                    adbManager.execShell("settings put global animator_duration_scale 0.5")
                                    adbManager.execShell("cmd power set-fixed-performance-mode-enabled true")
                                    adbManager.execShell("am kill-all")
                                    boostStatusText = "✓ Đã tối ưu ADB (Animation 0.5x, Performance Mode, Dọn nền)!"
                                } else {
                                    boostStatusText = "✓ Đã làm mới bộ nhớ đệm app. Hãy bật ADB để tối ưu sâu hơn."
                                }
                                telemetry = DeviceMonitor.readTelemetry(context)
                                isBoosting = false
                            }
                        },
                        enabled = !isBoosting,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (isBoosting) "Đang tối ưu..." else "Kích hoạt Boost",
                            color = Color(0xFF001F24),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                if (adbState == HtpAdbManager.AdbState.CONNECTED) {
                                    adbManager.execShell("wm density reset")
                                    adbManager.execShell("settings put global window_animation_scale 1.0")
                                    adbManager.execShell("settings put global transition_animation_scale 1.0")
                                    adbManager.execShell("settings put global animator_duration_scale 1.0")
                                    adbManager.execShell("cmd power set-fixed-performance-mode-enabled false")
                                    boostStatusText = "✓ Đã khôi phục DPI & hoạt ảnh mặc định."
                                } else {
                                    Toast.makeText(context, "Cần kết nối ADB để khôi phục thông số hệ thống", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Khôi phục", color = TextPrimary)
                    }
                }
            }
        }

        // iQOO-style Game Sidebar Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(
                1.dp,
                if (sidebarRunning) NeonCyan.copy(alpha = 0.7f) else BorderSubtle
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Game Sidebar nổi (kiểu iQOO)",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Hiện thanh HTP ở mép màn hình để chỉnh Monster Mode, Tâm ngắm & Macro ngay trong game",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = sidebarRunning,
                    onCheckedChange = { enable ->
                        if (enable) {
                            if (!Settings.canDrawOverlays(context)) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } else {
                                GameSidebarService.start(context)
                            }
                        } else {
                            GameSidebarService.stop(context)
                        }
                    }
                )
            }
        }

        // Launch Free Fire VN Button
        Button(
            onClick = {
                if (Settings.canDrawOverlays(context) && !sidebarRunning) {
                    GameSidebarService.start(context)
                }
                val ok = DeviceMonitor.launchFreeFire(context)
                if (!ok) {
                    Toast.makeText(
                        context,
                        "Không tìm thấy Free Fire VN / Free Fire MAX trên máy",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FireOrange),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(
                text = when (ffPackage) {
                    "com.dts.freefiremax" -> "VÀO FREE FIRE VN (MAX) NGAY"
                    "com.dts.freefirevn", "com.dts.freefireth" -> "VÀO FREE FIRE VN NGAY"
                    else -> "MỞ FREE FIRE VN (CHƯA CÀI)"
                },
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
        }

        // Quick Shortcuts Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickShortcutCard(
                title = if (overlayRunning) "Tâm ngắm: BẬT" else "Tâm ngắm: TẮT",
                subtitle = "Chỉnh Crosshair",
                icon = Icons.Default.MyLocation,
                accent = if (overlayRunning) EmeraldOk else TextMuted,
                onClick = {
                    if (!Settings.canDrawOverlays(context)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    } else {
                        onNavigateToCrosshair()
                    }
                },
                modifier = Modifier.weight(1f)
            )
            QuickShortcutCard(
                title = "Không làm phiền",
                subtitle = "Chặn thông báo",
                icon = Icons.Default.DoNotDisturbOn,
                accent = NeonCyan,
                onClick = { DeviceMonitor.openDndSettings(context) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CardElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(2.dp))
            Text(value, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun QuickShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = CardDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

package com.htp.gamebooster.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import com.htp.gamebooster.sensitivity.SensitivityProfile
import com.htp.gamebooster.sensitivity.SensitivityRepository
import com.htp.gamebooster.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SensitivityScreen(adbManager: HtpAdbManager) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adbState by adbManager.connectionState.collectAsState()

    var profiles by remember { mutableStateOf(SensitivityRepository.loadAllProfiles(context)) }
    var ramGb by remember { mutableFloatStateOf(6f) }
    var screenInches by remember { mutableFloatStateOf(6.6f) }
    var swipeLevel by remember { mutableIntStateOf(2) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "ĐỘ NHẠY FREE FIRE",
            color = NeonCyan,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        // Smart Calculator Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Tính độ nhạy gợi ý theo máy",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text("RAM máy: ${ramGb.roundToInt()} GB", color = TextMuted, fontSize = 12.sp)
                Slider(
                    value = ramGb,
                    onValueChange = { ramGb = it },
                    valueRange = 2f..16f,
                    steps = 6
                )
                Text("Màn hình: ${String.format("%.1f", screenInches)} inch", color = TextMuted, fontSize = 12.sp)
                Slider(
                    value = screenInches,
                    onValueChange = { screenInches = it },
                    valueRange = 5.5f..7.0f
                )
                Text("Lực vuốt tay của bạn:", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "Vuốt nhẹ", 2 to "Vừa tay", 3 to "Vuốt mạnh").forEach { (lvl, lbl) ->
                        FilterChip(
                            selected = swipeLevel == lvl,
                            onClick = { swipeLevel = lvl },
                            label = { Text(lbl, fontSize = 12.sp) }
                        )
                    }
                }
                Button(
                    onClick = {
                        val calc = SensitivityRepository.calculateRecommended(
                            ramGb = ramGb.roundToInt(),
                            screenInches = screenInches,
                            swipeSpeedLevel = swipeLevel
                        )
                        SensitivityRepository.saveCustomProfile(context, calc)
                        profiles = SensitivityRepository.loadAllProfiles(context)
                        Toast.makeText(context, "Đã tạo và lưu cấu hình gợi ý!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Tính & Lưu cấu hình", color = Color(0xFF001F24), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Profiles List
        profiles.forEach { profile ->
            SensitivityProfileCard(
                profile = profile,
                adbConnected = adbState == HtpAdbManager.AdbState.CONNECTED,
                onApplyDpi = { dpi ->
                    scope.launch {
                        adbManager.execShell("wm density $dpi")
                        Toast.makeText(context, "Đã áp dụng DPI $dpi qua ADB!", Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = {
                    SensitivityRepository.deleteCustomProfile(context, profile.id)
                    profiles = SensitivityRepository.loadAllProfiles(context)
                }
            )
        }
    }
}

@Composable
private fun SensitivityProfileCard(
    profile: SensitivityProfile,
    adbConnected: Boolean,
    onApplyDpi: (Int) -> Unit,
    onDelete: () -> Unit
) {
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
                    Text(profile.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(profile.playstyle, color = TextMuted, fontSize = 12.sp)
                }
                if (!profile.isBuiltIn) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = DangerRed)
                    }
                }
            }

            SensitivityRow("Nhìn xung quanh", profile.general)
            SensitivityRow("Red Dot", profile.redDot)
            SensitivityRow("Ống ngắm 2x", profile.scope2x)
            SensitivityRow("Ống ngắm 4x", profile.scope4x)
            SensitivityRow("Ống ngắm AWM", profile.sniperScope)
            SensitivityRow("Nhìn tự do", profile.freeLook)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "DPI khuyến nghị: ${profile.recommendedDpi}",
                    color = FireOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (adbConnected) {
                    TextButton(onClick = { onApplyDpi(profile.recommendedDpi) }) {
                        Text("Áp dụng DPI này", color = NeonCyan, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SensitivityRow(label: String, value: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = TextPrimary, fontSize = 12.sp)
            Text("$value / 200", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (value / 200f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = NeonCyan,
            trackColor = BorderSubtle
        )
    }
}

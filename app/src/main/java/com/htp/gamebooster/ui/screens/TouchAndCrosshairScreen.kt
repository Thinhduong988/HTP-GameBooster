package com.htp.gamebooster.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htp.gamebooster.overlay.CrosshairConfig
import com.htp.gamebooster.overlay.CrosshairOverlayService
import com.htp.gamebooster.overlay.CrosshairStyle
import com.htp.gamebooster.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun TouchAndCrosshairScreen() {
    val context = LocalContext.current
    val overlayRunning by CrosshairOverlayService.isRunning.collectAsState()
    val config by CrosshairOverlayService.currentConfig.collectAsState()

    val colorOptions = listOf(
        AndroidColor.CYAN to Color(0xFF00E5FF),
        AndroidColor.GREEN to Color(0xFF00E676),
        AndroidColor.RED to Color(0xFFFF5252),
        AndroidColor.YELLOW to Color(0xFFFFEA00),
        AndroidColor.WHITE to Color.White
    )

    // Touch Lab States
    var labMode by remember { mutableIntStateOf(0) } // 0 = Drag Swipe, 1 = Reaction Time
    var swipePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var peakVelocityPx by remember { mutableStateOf(0f) }
    var straightnessPct by remember { mutableStateOf(0) }
    var estimatedHz by remember { mutableStateOf(0) }

    // Reaction Test States
    var reactionState by remember { mutableIntStateOf(0) } // 0=idle, 1=waiting, 2=ready, 3=result
    var reactionStartNs by remember { mutableLongStateOf(0L) }
    var reactionResultMs by remember { mutableStateOf<Long?>(null) }
    var bestReactionMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(reactionState) {
        if (reactionState == 1) {
            delay(Random.nextLong(1200L, 3200L))
            if (reactionState == 1) {
                reactionStartNs = System.nanoTime()
                reactionState = 2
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
        Text(
            text = "TÂM NGẮM NỔI & LUYỆN VUỐT",
            color = NeonCyan,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        // Crosshair Overlay Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, if (overlayRunning) EmeraldOk.copy(alpha = 0.6f) else BorderSubtle),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Tâm ngắm nổi (Overlay)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Hiển thị đè lên màn hình Free Fire", color = TextMuted, fontSize = 12.sp)
                    }
                    Switch(
                        checked = overlayRunning,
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
                                    CrosshairOverlayService.start(context)
                                }
                            } else {
                                CrosshairOverlayService.stop(context)
                            }
                        }
                    )
                }

                // Style chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CrosshairStyle.entries.forEach { style ->
                        FilterChip(
                            selected = config.style == style,
                            onClick = {
                                CrosshairOverlayService.updateConfig(context, config.copy(style = style))
                            },
                            label = { Text(style.label, fontSize = 12.sp) }
                        )
                    }
                }

                // Color selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Màu tâm:", color = TextPrimary, fontSize = 13.sp)
                    colorOptions.forEach { (androidColor, composeColor) ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(composeColor)
                                .border(
                                    width = if (config.colorHex == androidColor) 3.dp else 1.dp,
                                    color = if (config.colorHex == androidColor) Color.White else BorderSubtle,
                                    shape = CircleShape
                                )
                                .clickable {
                                    CrosshairOverlayService.updateConfig(
                                        context,
                                        config.copy(colorHex = androidColor)
                                    )
                                }
                        )
                    }
                }

                // Size & Thickness
                Text("Kích thước: ${config.sizeDp.roundToInt()} dp", color = TextMuted, fontSize = 12.sp)
                Slider(
                    value = config.sizeDp,
                    onValueChange = {
                        CrosshairOverlayService.updateConfig(context, config.copy(sizeDp = it))
                    },
                    valueRange = 10f..48f
                )

                Text("Độ dày nét: ${String.format("%.1f", config.strokeWidthDp)} dp", color = TextMuted, fontSize = 12.sp)
                Slider(
                    value = config.strokeWidthDp,
                    onValueChange = {
                        CrosshairOverlayService.updateConfig(context, config.copy(strokeWidthDp = it))
                    },
                    valueRange = 1f..5f
                )

                Text("Độ mờ: ${(config.alpha * 100).roundToInt()}%", color = TextMuted, fontSize = 12.sp)
                Slider(
                    value = config.alpha,
                    onValueChange = {
                        CrosshairOverlayService.updateConfig(context, config.copy(alpha = it))
                    },
                    valueRange = 0.2f..1f
                )
            }
        }

        // Touch & Drag Lab Card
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
                    "PHÒNG TẬP VUỐT CHẠM (TOUCH LAB)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = labMode == 0,
                        onClick = { labMode = 0 },
                        label = { Text("Đo kéo tâm (Swipe)") }
                    )
                    FilterChip(
                        selected = labMode == 1,
                        onClick = { labMode = 1 },
                        label = { Text("Đo phản xạ (ms)") }
                    )
                }

                if (labMode == 0) {
                    Text(
                        "Vuốt nhanh từ dưới lên trong khung để đo tốc độ kéo tâm & độ thẳng đường vuốt.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tốc độ: ${peakVelocityPx.roundToInt()} px/s", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Độ thẳng: $straightnessPct%", color = EmeraldOk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Tần số: ~$estimatedHz Hz", color = FireOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF07090D))
                            .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitPointerEvent()
                                        val first = down.changes.firstOrNull { it.pressed } ?: continue
                                        val pts = mutableListOf(first.position)
                                        val times = mutableListOf(first.uptimeMillis)
                                        swipePoints = pts.toList()
                                        var maxVel = 0f

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull() ?: break
                                            if (!change.pressed) break
                                            val prevPt = pts.last()
                                            val prevT = times.last()
                                            val dt = (change.uptimeMillis - prevT).coerceAtLeast(1L)
                                            val dist = hypot(change.position.x - prevPt.x, change.position.y - prevPt.y)
                                            val vel = dist / (dt / 1000f)
                                            if (vel > maxVel) maxVel = vel
                                            pts.add(change.position)
                                            times.add(change.uptimeMillis)
                                            swipePoints = pts.toList()
                                        }

                                        if (pts.size >= 2) {
                                            peakVelocityPx = maxVel
                                            val totalDt = (times.last() - times.first()).coerceAtLeast(1L)
                                            estimatedHz = (((pts.size - 1) * 1000f) / totalDt).roundToInt().coerceIn(30, 480)
                                            val start = pts.first()
                                            val end = pts.last()
                                            val dy = abs(end.y - start.y).coerceAtLeast(1f)
                                            val dx = abs(end.x - start.x)
                                            straightnessPct = ((1f - (dx / (dy + dx))) * 100f).roundToInt().coerceIn(0, 100)
                                        }
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (swipePoints.size >= 2) {
                                val path = Path().apply {
                                    moveTo(swipePoints.first().x, swipePoints.first().y)
                                    for (i in 1 until swipePoints.size) {
                                        lineTo(swipePoints[i].x, swipePoints[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = NeonCyan,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )
                                drawCircle(FireOrange, radius = 10f, center = swipePoints.first())
                                drawCircle(EmeraldOk, radius = 10f, center = swipePoints.last())
                            }
                        }
                        if (swipePoints.isEmpty()) {
                            Text(
                                "VUỐT KÉO TÂM TẠI ĐÂY",
                                color = TextMuted.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                } else {
                    val boxColor = when (reactionState) {
                        1 -> FireOrange
                        2 -> EmeraldOk
                        else -> Color(0xFF07090D)
                    }
                    val boxText = when (reactionState) {
                        0 -> "CHẠM ĐỂ BẮT ĐẦU TEST PHẢN XẠ"
                        1 -> "CHỜ MÀU XANH LÁ..."
                        2 -> "CHẠM NGAY!"
                        else -> "Phản xạ: ${reactionResultMs} ms\n(Tốt nhất: ${bestReactionMs ?: reactionResultMs} ms)\nChạm để thử lại"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(boxColor)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                            .clickable {
                                when (reactionState) {
                                    0, 3 -> reactionState = 1
                                    1 -> {
                                        reactionResultMs = null
                                        reactionState = 0
                                    }
                                    2 -> {
                                        val ms = (System.nanoTime() - reactionStartNs) / 1_000_000L
                                        reactionResultMs = ms
                                        if (bestReactionMs == null || ms < bestReactionMs!!) {
                                            bestReactionMs = ms
                                        }
                                        reactionState = 3
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = boxText,
                            color = if (reactionState == 2) Color.Black else Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

package com.htp.gamebooster.overlay

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.htp.gamebooster.HtpApplication
import com.htp.gamebooster.MainActivity
import com.htp.gamebooster.adb.HtpAdbManager
import com.htp.gamebooster.macro.MacroRepository
import com.htp.gamebooster.macro.MacroRunner
import com.htp.gamebooster.system.DeviceMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

enum class GamePerfMode(val label: String) {
    ECO("Tiết kiệm"),
    BALANCED("Cân bằng"),
    MONSTER("MONSTER")
}

class GameSidebarService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var telemetryJob: Job? = null

    private var isExpanded = false
    private var currentMode = GamePerfMode.BALANCED

    private var telemetryText: TextView? = null
    private var modeEcoBtn: TextView? = null
    private var modeBalBtn: TextView? = null
    private var modeMonsterBtn: TextView? = null
    private var crosshairBtn: TextView? = null
    private var macroBtn: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showCollapsedHandle()
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        telemetryJob?.cancel()
        serviceScope.cancel()
        removeCurrentView()
        _isRunning.value = false
    }

    private fun removeCurrentView() {
        rootView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        rootView = null
    }

    private fun createWindowParams(yOffset: Int = 0): WindowManager.LayoutParams {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = yOffset
        }
    }

    private fun showCollapsedHandle() {
        telemetryJob?.cancel()
        val prevY = layoutParams?.y ?: 0
        removeCurrentView()
        isExpanded = false

        val density = resources.displayMetrics.density
        val handle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((6 * density).toInt(), (14 * density).toInt(), (8 * density).toInt(), (14 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0D111A"))
                cornerRadii = floatArrayOf(0f, 0f, 16 * density, 16 * density, 16 * density, 16 * density, 0f, 0f)
                setStroke((1.5f * density).toInt(), Color.parseColor(if (currentMode == GamePerfMode.MONSTER) "#FF5722" else "#00E5FF"))
            }

            val bar = View(context).apply {
                layoutParams = LinearLayout.LayoutParams((4 * density).toInt(), (28 * density).toInt())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (currentMode == GamePerfMode.MONSTER) "#FF5722" else "#00E5FF"))
                    cornerRadius = 4 * density
                }
            }
            val label = TextView(context).apply {
                text = "HTP"
                setTextColor(Color.WHITE)
                textSize = 9f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, (4 * density).toInt(), 0, 0)
            }
            addView(bar)
            addView(label)
        }

        val lp = createWindowParams(prevY)
        var initialY = 0
        var initialTouchY = 0f
        var moved = false

        handle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = lp.y
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dy) > 10) moved = true
                    lp.y = initialY + dy
                    runCatching { windowManager?.updateViewLayout(handle, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) showExpandedPanel()
                    true
                }
                else -> false
            }
        }

        rootView = handle
        layoutParams = lp
        runCatching { windowManager?.addView(handle, lp) }
    }

    private fun showExpandedPanel() {
        val prevY = layoutParams?.y ?: 0
        removeCurrentView()
        isExpanded = true

        val density = resources.displayMetrics.density
        val pad = (12 * density).toInt()
        val adbManager = HtpAdbManager.getInstance(applicationContext)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams((255 * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E80B0E14"))
                cornerRadius = 16 * density
                setStroke((1.5f * density).toInt(), Color.parseColor(if (currentMode == GamePerfMode.MONSTER) "#FF5722" else "#00E5FF"))
            }
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val title = TextView(context).apply {
                text = "HTP • GAME SPACE"
                setTextColor(Color.parseColor("#00E5FF"))
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val closeBtn = TextView(context).apply {
                text = "  ✕  "
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setOnClickListener { showCollapsedHandle() }
            }
            addView(title)
            addView(closeBtn)
        }
        panel.addView(header)

        // Telemetry
        val telemView = TextView(this).apply {
            text = "Đang đọc thông số..."
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11f
            setPadding(0, (6 * density).toInt(), 0, (10 * density).toInt())
        }
        telemetryText = telemView
        panel.addView(telemView)

        // Mode Title
        panel.addView(TextView(this).apply {
            text = "CHẾ ĐỘ HIỆU NĂNG"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
        })

        // 3 Modes Row
        val modesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (6 * density).toInt(), 0, (10 * density).toInt())
        }

        fun makeModeBtn(mode: GamePerfMode, weight: Float = 1f): TextView {
            return TextView(this).apply {
                text = mode.label
                gravity = Gravity.CENTER
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setPadding((4 * density).toInt(), (7 * density).toInt(), (4 * density).toInt(), (7 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
                    marginEnd = (4 * density).toInt()
                }
                setOnClickListener {
                    currentMode = mode
                    updateModeButtons()
                    serviceScope.launch {
                        applyPerformanceMode(adbManager, mode)
                    }
                }
            }
        }

        modeEcoBtn = makeModeBtn(GamePerfMode.ECO)
        modeBalBtn = makeModeBtn(GamePerfMode.BALANCED)
        modeMonsterBtn = makeModeBtn(GamePerfMode.MONSTER)
        modesRow.addView(modeEcoBtn)
        modesRow.addView(modeBalBtn)
        modesRow.addView(modeMonsterBtn)
        panel.addView(modesRow)
        updateModeButtons()

        // Quick Actions
        fun makeActionBtn(label: String, accentHex: String = "#00E5FF", onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (6 * density).toInt()
                }
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1B2230"))
                    cornerRadius = 10 * density
                    setStroke((1 * density).toInt(), Color.parseColor(accentHex))
                }
                setOnClickListener { onClick() }
            }
        }

        crosshairBtn = makeActionBtn(
            label = if (CrosshairOverlayService.isRunning.value) "Tâm ngắm: ĐANG BẬT" else "Bật Tâm ngắm nổi",
            accentHex = "#00E676"
        ) {
            if (CrosshairOverlayService.isRunning.value) {
                CrosshairOverlayService.stop(this)
                crosshairBtn?.text = "Bật Tâm ngắm nổi"
            } else {
                CrosshairOverlayService.start(this)
                crosshairBtn?.text = "Tâm ngắm: ĐANG BẬT"
            }
        }
        panel.addView(crosshairBtn)

        macroBtn = makeActionBtn(
            label = if (MacroRunner.isRunning.value) "Dừng Macro" else "Chạy Macro đầu tiên",
            accentHex = "#FF5722"
        ) {
            if (MacroRunner.isRunning.value) {
                MacroRunner.stop()
                macroBtn?.text = "Chạy Macro đầu tiên"
            } else {
                val firstMacro = MacroRepository.loadMacros(this).firstOrNull()
                if (firstMacro == null) {
                    Toast.makeText(this, "Chưa có Macro nào", Toast.LENGTH_SHORT).show()
                } else {
                    macroBtn?.text = "Đang chạy: ${firstMacro.name}..."
                    MacroRunner.runMacro(
                        adbManager = adbManager,
                        profile = firstMacro,
                        onError = { msg ->
                            serviceScope.launch {
                                Toast.makeText(this@GameSidebarService, msg, Toast.LENGTH_SHORT).show()
                                macroBtn?.text = "Chạy Macro đầu tiên"
                            }
                        },
                        onComplete = {
                            serviceScope.launch {
                                macroBtn?.text = "Chạy Macro đầu tiên"
                            }
                        }
                    )
                }
            }
        }
        panel.addView(macroBtn)

        panel.addView(makeActionBtn("Dọn RAM nền (ADB)", "#00E5FF") {
            serviceScope.launch {
                if (adbManager.isConnected) {
                    adbManager.execShell("am kill-all")
                    Toast.makeText(this@GameSidebarService, "Đã dọn app nền!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@GameSidebarService, "Cần kết nối ADB trong tab ADB", Toast.LENGTH_SHORT).show()
                }
            }
        })

        panel.addView(makeActionBtn("Tắt Game Sidebar", "#FF5252") {
            stopSelf()
        })

        val lp = createWindowParams(prevY)
        rootView = panel
        layoutParams = lp
        runCatching { windowManager?.addView(panel, lp) }

        startTelemetryUpdates()
    }

    private fun updateModeButtons() {
        val density = resources.displayMetrics.density
        fun style(btn: TextView?, active: Boolean, activeColor: String) {
            btn ?: return
            btn.setTextColor(if (active) Color.BLACK else Color.WHITE)
            btn.background = GradientDrawable().apply {
                setColor(Color.parseColor(if (active) activeColor else "#1B2230"))
                cornerRadius = 8 * density
            }
        }
        style(modeEcoBtn, currentMode == GamePerfMode.ECO, "#00E676")
        style(modeBalBtn, currentMode == GamePerfMode.BALANCED, "#00E5FF")
        style(modeMonsterBtn, currentMode == GamePerfMode.MONSTER, "#FF5722")
    }

    private suspend fun applyPerformanceMode(adbManager: HtpAdbManager, mode: GamePerfMode) {
        if (!adbManager.isConnected) {
            Toast.makeText(this, "Đã chọn ${mode.label} (kết nối ADB để ép thông số hệ thống)", Toast.LENGTH_SHORT).show()
            return
        }
        when (mode) {
            GamePerfMode.ECO -> {
                adbManager.execShell("settings put global window_animation_scale 1.0")
                adbManager.execShell("settings put global transition_animation_scale 1.0")
                adbManager.execShell("cmd power set-fixed-performance-mode-enabled false")
            }
            GamePerfMode.BALANCED -> {
                adbManager.execShell("settings put global window_animation_scale 0.5")
                adbManager.execShell("settings put global transition_animation_scale 0.5")
                adbManager.execShell("settings put system pointer_speed 2")
            }
            GamePerfMode.MONSTER -> {
                adbManager.execShell("settings put global window_animation_scale 0")
                adbManager.execShell("settings put global transition_animation_scale 0")
                adbManager.execShell("settings put global animator_duration_scale 0")
                adbManager.execShell("settings put secure long_press_timeout 200")
                adbManager.execShell("settings put system pointer_speed 5")
                adbManager.execShell("cmd power set-fixed-performance-mode-enabled true")
                adbManager.execShell("am kill-all")
            }
        }
        Toast.makeText(this, "Đã kích hoạt chế độ ${mode.label}!", Toast.LENGTH_SHORT).show()
    }

    private fun startTelemetryUpdates() {
        telemetryJob?.cancel()
        telemetryJob = serviceScope.launch {
            while (isExpanded) {
                val t = withContext(Dispatchers.IO) { DeviceMonitor.readTelemetry(this@GameSidebarService) }
                val ping = DeviceMonitor.measurePingMs()
                telemetryText?.text = "Pin: ${t.batteryLevel}% (${t.batteryTempC}°C) • RAM trống: ${t.availableRamMb}MB\nPing: ${ping?.let { "${it}ms" } ?: "--"}"
                delay(2500L)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, GameSidebarService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, HtpApplication.CHANNEL_OVERLAY)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("HTP Game Sidebar đang chạy")
            .setContentText("Vuốt/chạm thanh HTP ở mép màn hình khi chơi Free Fire VN")
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Tắt", stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 1002
        const val ACTION_STOP = "com.htp.gamebooster.ACTION_STOP_SIDEBAR"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, GameSidebarService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GameSidebarService::class.java))
        }
    }
}

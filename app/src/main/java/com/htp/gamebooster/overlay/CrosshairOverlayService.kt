package com.htp.gamebooster.overlay

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.htp.gamebooster.HtpApplication
import com.htp.gamebooster.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CrosshairStyle(val label: String) {
    DOT("Chấm tròn"),
    CROSS("Chữ thập"),
    CIRCLE_DOT("Vòng + Chấm"),
    TACTICAL("Góc ngắm")
}

data class CrosshairConfig(
    val style: CrosshairStyle = CrosshairStyle.CIRCLE_DOT,
    val colorHex: Int = Color.CYAN,
    val sizeDp: Float = 24f,
    val strokeWidthDp: Float = 2.2f,
    val alpha: Float = 0.9f,
    val offsetX: Int = 0,
    val offsetY: Int = 0
)

class CrosshairOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var crosshairView: CrosshairView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        crosshairView = CrosshairView(this).apply {
            config = currentConfig.value
        }

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            x = currentConfig.value.offsetX
            y = currentConfig.value.offsetY
        }

        runCatching {
            windowManager?.addView(crosshairView, layoutParams)
            _isRunning.value = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        crosshairView?.let { view ->
            view.config = currentConfig.value
            view.invalidate()
        }
        layoutParams?.let { lp ->
            lp.x = currentConfig.value.offsetX
            lp.y = currentConfig.value.offsetY
            runCatching { windowManager?.updateViewLayout(crosshairView, lp) }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        crosshairView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        crosshairView = null
        _isRunning.value = false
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
            1,
            Intent(this, CrosshairOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, HtpApplication.CHANNEL_OVERLAY)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("HTP Tâm ngắm đang bật")
            .setContentText("Chạm để mở HTP hoặc tắt tâm ngắm")
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Tắt", stopIntent)
            .setOngoing(true)
            .build()
    }

    private class CrosshairView(context: Context) : View(context) {
        var config: CrosshairConfig = CrosshairConfig()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val density = resources.displayMetrics.density
            val boxPx = ((config.sizeDp + 24f) * density).toInt().coerceAtLeast(120)
            setMeasuredDimension(boxPx, boxPx)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val density = resources.displayMetrics.density
            val cx = width / 2f
            val cy = height / 2f
            val radius = (config.sizeDp / 2f) * density
            val stroke = config.strokeWidthDp * density
            val alphaInt = (config.alpha.coerceIn(0.1f, 1f) * 255).toInt()

            paint.color = config.colorHex
            paint.alpha = alphaInt
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND

            outlinePaint.alpha = (alphaInt * 0.65f).toInt()
            outlinePaint.strokeWidth = stroke + 2f

            when (config.style) {
                CrosshairStyle.DOT -> {
                    paint.style = Paint.Style.FILL
                    val dotR = (stroke * 1.4f).coerceAtLeast(3f)
                    canvas.drawCircle(cx, cy, dotR + 1f, outlinePaint)
                    canvas.drawCircle(cx, cy, dotR, paint)
                }

                CrosshairStyle.CROSS -> {
                    paint.style = Paint.Style.STROKE
                    val gap = radius * 0.28f
                    // Horizontal & vertical lines with center gap
                    drawLineWithOutline(canvas, cx - radius, cy, cx - gap, cy)
                    drawLineWithOutline(canvas, cx + gap, cy, cx + radius, cy)
                    drawLineWithOutline(canvas, cx, cy - radius, cx, cy - gap)
                    drawLineWithOutline(canvas, cx, cy + gap, cx, cy + radius)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 0.8f).coerceAtLeast(2f), paint)
                }

                CrosshairStyle.CIRCLE_DOT -> {
                    paint.style = Paint.Style.STROKE
                    canvas.drawCircle(cx, cy, radius * 0.7f, outlinePaint)
                    canvas.drawCircle(cx, cy, radius * 0.7f, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 1.15f).coerceAtLeast(2.5f), paint)
                }

                CrosshairStyle.TACTICAL -> {
                    paint.style = Paint.Style.STROKE
                    val gap = radius * 0.35f
                    drawLineWithOutline(canvas, cx - radius, cy, cx - gap, cy)
                    drawLineWithOutline(canvas, cx + gap, cy, cx + radius, cy)
                    drawLineWithOutline(canvas, cx, cy - radius, cx, cy - gap)
                    drawLineWithOutline(canvas, cx, cy + gap, cx, cy + radius)
                    // Corner ticks
                    val corner = radius * 0.85f
                    val tick = radius * 0.25f
                    drawLineWithOutline(canvas, cx - corner, cy - corner, cx - corner + tick, cy - corner)
                    drawLineWithOutline(canvas, cx - corner, cy - corner, cx - corner, cy - corner + tick)
                    drawLineWithOutline(canvas, cx + corner, cy - corner, cx + corner - tick, cy - corner)
                    drawLineWithOutline(canvas, cx + corner, cy - corner, cx + corner, cy - corner + tick)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 0.9f).coerceAtLeast(2f), paint)
                }
            }
        }

        private fun drawLineWithOutline(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
            canvas.drawLine(x1, y1, x2, y2, outlinePaint)
            canvas.drawLine(x1, y1, x2, y2, paint)
        }
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.htp.gamebooster.ACTION_STOP_CROSSHAIR"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _currentConfig = MutableStateFlow(CrosshairConfig())
        val currentConfig: StateFlow<CrosshairConfig> = _currentConfig.asStateFlow()

        fun updateConfig(context: Context, newConfig: CrosshairConfig) {
            _currentConfig.value = newConfig
            if (_isRunning.value) {
                val intent = Intent(context, CrosshairOverlayService::class.java)
                context.startService(intent)
            }
        }

        fun start(context: Context) {
            val intent = Intent(context, CrosshairOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CrosshairOverlayService::class.java))
        }
    }
}

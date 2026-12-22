package com.htp.gamebooster.macro

import android.content.Context
import com.htp.gamebooster.adb.HtpAdbManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class MacroActionType(val label: String) {
    TAP("Chạm (Tap)"),
    SWIPE("Vuốt (Swipe)")
}

data class MacroStep(
    val type: MacroActionType,
    val x1: Int,
    val y1: Int,
    val x2: Int = x1,
    val y2: Int = y1,
    val durationMs: Int = 120,
    val delayAfterMs: Long = 100L
)

data class MacroProfile(
    val id: String,
    val name: String,
    val description: String,
    val steps: List<MacroStep>,
    val repeatCount: Int = 1
)

object MacroRepository {
    private const val PREF_NAME = "htp_macro_prefs"
    private const val KEY_MACROS = "saved_macros"

    val defaultMacros = listOf(
        MacroProfile(
            id = "macro_swipe_up",
            name = "Mẫu Kéo Tâm Lên",
            description = "Vuốt dọc nhanh từ vùng nút bắn lên giữa màn hình",
            steps = listOf(
                MacroStep(
                    type = MacroActionType.SWIPE,
                    x1 = 850,
                    y1 = 820,
                    x2 = 850,
                    y2 = 420,
                    durationMs = 95,
                    delayAfterMs = 150L
                )
            ),
            repeatCount = 1
        ),
        MacroProfile(
            id = "macro_double_tap",
            name = "Mẫu Tap Nhanh 2 Điểm",
            description = "Chạm liên tiếp 2 tọa độ (đổi vũ khí / thao tác nhanh)",
            steps = listOf(
                MacroStep(MacroActionType.TAP, x1 = 920, y1 = 240, delayAfterMs = 80L),
                MacroStep(MacroActionType.TAP, x1 = 850, y1 = 820, delayAfterMs = 100L)
            ),
            repeatCount = 1
        )
    )

    fun loadMacros(context: Context): List<MacroProfile> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MACROS, null) ?: return defaultMacros
        val list = mutableListOf<MacroProfile>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val stepsArr = obj.getJSONArray("steps")
                val steps = mutableListOf<MacroStep>()
                for (j in 0 until stepsArr.length()) {
                    val s = stepsArr.getJSONObject(j)
                    steps.add(
                        MacroStep(
                            type = MacroActionType.valueOf(s.getString("type")),
                            x1 = s.getInt("x1"),
                            y1 = s.getInt("y1"),
                            x2 = s.optInt("x2", s.getInt("x1")),
                            y2 = s.optInt("y2", s.getInt("y1")),
                            durationMs = s.optInt("durationMs", 120),
                            delayAfterMs = s.optLong("delayAfterMs", 100L)
                        )
                    )
                }
                list.add(
                    MacroProfile(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        description = obj.optString("description", ""),
                        steps = steps,
                        repeatCount = obj.optInt("repeatCount", 1).coerceIn(1, 50)
                    )
                )
            }
        }
        return if (list.isEmpty()) defaultMacros else list
    }

    fun saveMacro(context: Context, profile: MacroProfile) {
        val current = loadMacros(context).toMutableList()
        current.removeAll { it.id == profile.id }
        current.add(0, profile)
        persist(context, current)
    }

    fun deleteMacro(context: Context, id: String) {
        val current = loadMacros(context).filter { it.id != id }
        persist(context, current)
    }

    private fun persist(context: Context, list: List<MacroProfile>) {
        val arr = JSONArray()
        list.forEach { m ->
            val stepsArr = JSONArray()
            m.steps.forEach { s ->
                stepsArr.put(
                    JSONObject().apply {
                        put("type", s.type.name)
                        put("x1", s.x1)
                        put("y1", s.y1)
                        put("x2", s.x2)
                        put("y2", s.y2)
                        put("durationMs", s.durationMs)
                        put("delayAfterMs", s.delayAfterMs)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("description", m.description)
                    put("repeatCount", m.repeatCount)
                    put("steps", stepsArr)
                }
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MACROS, arr.toString())
            .apply()
    }
}

object MacroRunner {
    private val scope = CoroutineScope(Dispatchers.IO)
    private var currentJob: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _activeMacroName = MutableStateFlow<String?>(null)
    val activeMacroName: StateFlow<String?> = _activeMacroName.asStateFlow()

    fun runMacro(
        adbManager: HtpAdbManager,
        profile: MacroProfile,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        if (!adbManager.isConnected) {
            onError("Cần kết nối ADB Gỡ lỗi không dây để chạy Macro!")
            return
        }
        stop()
        _isRunning.value = true
        _activeMacroName.value = profile.name

        currentJob = scope.launch {
            try {
                for (loop in 1..profile.repeatCount.coerceIn(1, 50)) {
                    for (step in profile.steps) {
                        val cmd = when (step.type) {
                            MacroActionType.TAP -> "input tap ${step.x1} ${step.y1}"
                            MacroActionType.SWIPE ->
                                "input swipe ${step.x1} ${step.y1} ${step.x2} ${step.y2} ${step.durationMs.coerceAtLeast(20)}"
                        }
                        adbManager.execShell(cmd)
                        if (step.delayAfterMs > 0L) {
                            delay(step.delayAfterMs)
                        }
                    }
                }
                onComplete()
            } catch (_: CancellationException) {
                // Stopped by user
            } finally {
                _isRunning.value = false
                _activeMacroName.value = null
            }
        }
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        _isRunning.value = false
        _activeMacroName.value = null
    }
}

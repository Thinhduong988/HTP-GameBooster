package com.htp.gamebooster.sensitivity

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SensitivityProfile(
    val id: String,
    val name: String,
    val playstyle: String,
    val general: Int,      // Nhìn xung quanh (0 - 200)
    val redDot: Int,       // Red Dot (0 - 200)
    val scope2x: Int,      // Ống ngắm 2x (0 - 200)
    val scope4x: Int,      // Ống ngắm 4x (0 - 200)
    val sniperScope: Int,  // Ống ngắm AWM (0 - 200)
    val freeLook: Int,     // Nhìn tự do (0 - 200)
    val recommendedDpi: Int,
    val isBuiltIn: Boolean = false
)

object SensitivityRepository {

    private const val PREF_NAME = "htp_sensitivity_prefs"
    private const val KEY_PROFILES = "custom_profiles"

    val defaultPresets = listOf(
        SensitivityProfile(
            id = "preset_onetap",
            name = "One-Tap / Kéo Tâm Nhẹ",
            playstyle = "Kéo tâm Shotgun, Desert Eagle, Woodpecker",
            general = 192,
            redDot = 185,
            scope2x = 165,
            scope4x = 152,
            sniperScope = 110,
            freeLook = 140,
            recommendedDpi = 580,
            isBuiltIn = true
        ),
        SensitivityProfile(
            id = "preset_rusher",
            name = "Cận Chiến / Rusher (MP40)",
            playstyle = "Xoay tâm nhanh, bám đầu tầm gần",
            general = 198,
            redDot = 190,
            scope2x = 175,
            scope4x = 160,
            sniperScope = 95,
            freeLook = 160,
            recommendedDpi = 600,
            isBuiltIn = true
        ),
        SensitivityProfile(
            id = "preset_sniper",
            name = "AWM / Sniper Chuyên Dụng",
            playstyle = "Ổn định tâm ngắm xa, vẩy nhanh không rung",
            general = 170,
            redDot = 160,
            scope2x = 145,
            scope4x = 135,
            sniperScope = 128,
            freeLook = 120,
            recommendedDpi = 480,
            isBuiltIn = true
        ),
        SensitivityProfile(
            id = "preset_balanced",
            name = "Cân Bằng (All-Round)",
            playstyle = "Leo rank ổn định mọi loại súng",
            general = 182,
            redDot = 174,
            scope2x = 158,
            scope4x = 144,
            sniperScope = 105,
            freeLook = 135,
            recommendedDpi = 500,
            isBuiltIn = true
        )
    )

    fun loadAllProfiles(context: Context): List<SensitivityProfile> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PROFILES, null) ?: return defaultPresets
        val customList = mutableListOf<SensitivityProfile>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                customList.add(
                    SensitivityProfile(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        playstyle = obj.optString("playstyle", "Cấu hình cá nhân"),
                        general = obj.getInt("general"),
                        redDot = obj.getInt("redDot"),
                        scope2x = obj.getInt("scope2x"),
                        scope4x = obj.getInt("scope4x"),
                        sniperScope = obj.getInt("sniperScope"),
                        freeLook = obj.getInt("freeLook"),
                        recommendedDpi = obj.optInt("recommendedDpi", 500),
                        isBuiltIn = false
                    )
                )
            }
        }
        return customList + defaultPresets
    }

    fun saveCustomProfile(context: Context, profile: SensitivityProfile) {
        val currentCustom = loadAllProfiles(context).filter { !it.isBuiltIn }.toMutableList()
        currentCustom.removeAll { it.id == profile.id }
        currentCustom.add(0, profile.copy(isBuiltIn = false))
        persistCustomList(context, currentCustom)
    }

    fun deleteCustomProfile(context: Context, id: String) {
        val currentCustom = loadAllProfiles(context).filter { !it.isBuiltIn && it.id != id }
        persistCustomList(context, currentCustom)
    }

    private fun persistCustomList(context: Context, list: List<SensitivityProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("playstyle", p.playstyle)
                    put("general", p.general)
                    put("redDot", p.redDot)
                    put("scope2x", p.scope2x)
                    put("scope4x", p.scope4x)
                    put("sniperScope", p.sniperScope)
                    put("freeLook", p.freeLook)
                    put("recommendedDpi", p.recommendedDpi)
                }
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, arr.toString())
            .apply()
    }

    fun calculateRecommended(
        ramGb: Int,
        screenInches: Float,
        swipeSpeedLevel: Int // 1 = chậm/chắc, 2 = trung bình, 3 = vuốt cực nhanh
    ): SensitivityProfile {
        val ramBonus = if (ramGb <= 4) 12 else if (ramGb <= 6) 6 else 0
        val screenBonus = if (screenInches >= 6.6f) 6 else 0
        val speedAdjust = when (swipeSpeedLevel) {
            1 -> 12
            3 -> -8
            else -> 0
        }
        val base = (176 + ramBonus + screenBonus + speedAdjust).coerceIn(130, 200)
        val dpi = when {
            swipeSpeedLevel == 1 -> 580
            swipeSpeedLevel == 3 -> 460
            else -> 520
        }
        return SensitivityProfile(
            id = "calc_${System.currentTimeMillis()}",
            name = "Gợi ý cho máy ${ramGb}GB",
            playstyle = "Tự động tính theo màn hình ${screenInches}\" & lực vuốt",
            general = base,
            redDot = (base - 6).coerceIn(100, 200),
            scope2x = (base - 22).coerceIn(90, 200),
            scope4x = (base - 34).coerceIn(85, 200),
            sniperScope = (base - 68).coerceIn(60, 180),
            freeLook = (base - 40).coerceIn(80, 200),
            recommendedDpi = dpi,
            isBuiltIn = false
        )
    }
}

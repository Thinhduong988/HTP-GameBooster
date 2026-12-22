package com.htp.gamebooster

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class HtpApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)

            val overlayChannel = NotificationChannel(
                CHANNEL_OVERLAY,
                "HTP Tâm ngắm nổi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị khi tâm ngắm HTP đang bật trên màn hình"
            }

            val pairingChannel = NotificationChannel(
                CHANNEL_ADB_PAIRING,
                "Ghép đôi Gỡ lỗi không dây",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo nhập nhanh mã ghép đôi 6 số ADB"
            }

            nm.createNotificationChannel(overlayChannel)
            nm.createNotificationChannel(pairingChannel)
        }
    }

    companion object {
        const val CHANNEL_OVERLAY = "htp_overlay_channel"
        const val CHANNEL_ADB_PAIRING = "htp_adb_pairing_channel"
    }
}

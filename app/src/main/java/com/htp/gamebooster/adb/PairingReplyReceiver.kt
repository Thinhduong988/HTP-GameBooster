package com.htp.gamebooster.adb

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.htp.gamebooster.HtpApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PairingReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val rawInput = remoteInput.getCharSequence(KEY_PAIRING_REPLY)?.toString()?.trim() ?: return

        // User can type "CODE" (if port was auto-discovered) or "PORT CODE" e.g. "38451 123456"
        val parts = rawInput.split(Regex("\\s+"))
        val savedPort = intent.getIntExtra(EXTRA_DISCOVERED_PORT, -1)
        val savedHost = intent.getStringExtra(EXTRA_DISCOVERED_HOST) ?: "127.0.0.1"

        val port: Int
        val code: String
        if (parts.size >= 2 && parts[0].toIntOrNull() != null) {
            port = parts[0].toInt()
            code = parts[1]
        } else {
            port = savedPort
            code = parts[0]
        }

        val pendingResult = goAsync()
        val adbManager = HtpAdbManager.getInstance(context)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (port > 0 && code.length == 6) {
                    val res = adbManager.pairDevice(savedHost, port, code)
                    if (res.getOrDefault(false)) {
                        adbManager.autoConnectTls(4000L)
                    }
                    updateNotificationResult(
                        context,
                        if (res.getOrDefault(false)) "Ghép đôi thành công! Quay lại app HTP để dùng."
                        else "Ghép đôi thất bại. Kiểm tra lại mã 6 số hoặc cổng."
                    )
                } else {
                    updateNotificationResult(
                        context,
                        "Cú pháp: nhập 'MÃ_6_SỐ' (hoặc 'CỔNG MÃ_6_SỐ' nếu chưa tự tìm được cổng)."
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun updateNotificationResult(context: Context, message: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(context, HtpApplication.CHANNEL_ADB_PAIRING)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("HTP - Gỡ lỗi không dây")
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val KEY_PAIRING_REPLY = "key_pairing_reply"
        const val EXTRA_DISCOVERED_PORT = "extra_port"
        const val EXTRA_DISCOVERED_HOST = "extra_host"
        const val NOTIFICATION_ID = 2002

        fun showPairingNotification(context: Context, host: String, port: Int?) {
            val nm = context.getSystemService(NotificationManager::class.java)

            val remoteInput = RemoteInput.Builder(KEY_PAIRING_REPLY)
                .setLabel(
                    if (port != null && port > 0) "Nhập mã 6 số (cổng $port)"
                    else "Nhập: CỔNG MÃ_6_SỐ (vd: 38451 123456)"
                )
                .build()

            val replyIntent = Intent(context, PairingReplyReceiver::class.java).apply {
                putExtra(EXTRA_DISCOVERED_PORT, port ?: -1)
                putExtra(EXTRA_DISCOVERED_HOST, host)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

            val replyPendingIntent = PendingIntent.getBroadcast(context, 0, replyIntent, flags)

            val action = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Nhập mã ghép đôi",
                replyPendingIntent
            )
                .addRemoteInput(remoteInput)
                .build()

            val contentText = if (port != null && port > 0) {
                "Đã tìm thấy cổng ghép đôi $port. Kéo xuống và nhập mã 6 số!"
            } else {
                "Bấm 'Ghép đôi thiết bị bằng mã' rồi nhập 'CỔNG MÃ_6_SỐ' vào đây."
            }

            val notification = NotificationCompat.Builder(context, HtpApplication.CHANNEL_ADB_PAIRING)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("HTP: Nhập mã Gỡ lỗi không dây")
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                .addAction(action)
                .setOngoing(false)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            nm.notify(NOTIFICATION_ID, notification)
        }
    }
}

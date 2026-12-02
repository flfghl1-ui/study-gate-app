package com.appraiser.studygate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat

class GateMonitorService : Service() {

    companion object {
        private const val CHANNEL_ID = "studygate_monitor_ch"
        private const val NOTIF_ID = 1001

        @Volatile
        var unlockedPkg: String? = null
        @Volatile
        var lastLeftUnlockedAt: Long = 0L
        @Volatile
        var isGateShowing: Boolean = false

        fun unlockPackage(pkg: String?) {
            unlockedPkg = pkg
            lastLeftUnlockedAt = 0L
            isGateShowing = false
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val pollIntervalMs = 1100L

    private val pollRunnable = object : Runnable {
        override fun run() {
            try {
                checkForegroundApp()
            } catch (_: Exception) {
            }
            handler.postDelayed(this, pollIntervalMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification())
        handler.post(pollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun checkForegroundApp() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return
        if (isGateShowing) return

        val topPkg = queryForegroundPackage() ?: return
        if (topPkg == packageName) return

        val blocked = Prefs.getBlockedApps(this)

        // If user is still in the unlocked app, keep it unlocked
        if (topPkg == unlockedPkg) {
            lastLeftUnlockedAt = 0L
            return
        }

        // If user left the unlocked app for more than 6 seconds, re-lock it for the next visit
        if (unlockedPkg != null && topPkg != unlockedPkg) {
            if (lastLeftUnlockedAt == 0L) {
                lastLeftUnlockedAt = System.currentTimeMillis()
            } else if (System.currentTimeMillis() - lastLeftUnlockedAt > 6000L) {
                unlockedPkg = null
                lastLeftUnlockedAt = 0L
            }
        }

        if (blocked.contains(topPkg) && topPkg != unlockedPkg) {
            isGateShowing = true
            val i = Intent(this, GateActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(GateActivity.EXTRA_TARGET_PKG, topPkg)
            }
            startActivity(i)
        }
    }

    private fun queryForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 15000, now)
        if (stats.isNullOrEmpty()) return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "공부 잠금 감시", NotificationManager.IMPORTANCE_LOW)
            ch.description = "선택한 앱 실행 시 퀴즈 화면을 띄웁니다."
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("감평 공부잠금 실행 중")
            .setContentText("유튜브·웹툰 실행 시 먼저 문제를 풀고 넘어갑니다.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }
}

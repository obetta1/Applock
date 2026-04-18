package com.example.applock.service

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.applock.data.PreferenceManager
import com.example.applock.ui.UnlockActivity

class AppLockerService : Service() {
    private lateinit var preferenceManager: PreferenceManager
    private lateinit var activityManager: ActivityManager
    private val handler = Handler(Looper.getMainLooper())
    private var isMonitoring = false
    private var lastForegroundPackage: String? = null

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "applock_service_channel"
        private const val NOTIFICATION_ID = 1
        
        @Volatile
        private var unlockedPackage: String? = null
        private var lastUnlockedTime: Long = 0
        private const val UNLOCK_TIMEOUT = 30000L // 30 seconds

        fun setUnlockedApp(packageName: String?) {
            unlockedPackage = packageName
            lastUnlockedTime = System.currentTimeMillis()
        }

        fun setCancelledApp(packageName: String?) {
            // When cancelled, we don't grant grace period
            // Just clear any existing unlocked state for this app
            if (unlockedPackage == packageName) {
                unlockedPackage = null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("AppLockerService", "onCreate called")
        try {
            preferenceManager = PreferenceManager(this)
            activityManager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: throw IllegalStateException("ActivityManager not available")

            startForegroundService()
        } catch (e: Exception) {
            Log.e("AppLockerService", "Error in onCreate", e)
            stopSelf()
        }
    }

    private fun startForegroundService() {
        createNotificationChannel()
        val notification = createNotification()
        if (notification != null) {
            startForeground(NOTIFICATION_ID, notification)
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        android.util.Log.d("AppLockerService", "onStartCommand called, isMonitoring=$isMonitoring, initialized=${::preferenceManager.isInitialized}")
        if (!isMonitoring && ::preferenceManager.isInitialized) {
            android.util.Log.d("AppLockerService", "Starting monitoring...")
            isMonitoring = true
//            startMonitoring()
            android.util.Log.d("AppLockerService", "Monitoring started!")
        } else {
            if (isMonitoring) {
                android.util.Log.d("AppLockerService", "Already monitoring")
            }
            if (!::preferenceManager.isInitialized) {
                android.util.Log.e("AppLockerService", "PreferenceManager not initialized yet!")
            }
        }
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "App Lock Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors app launches for security"
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification? {
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("AppLock Active")
            .setContentText("Monitoring app launches")
            .setSmallIcon(android.R.drawable.ic_secure)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startMonitoring() {
        // Start the initial monitoring loop
        android.util.Log.d("AppLockerService", "startMonitoring called")
        scheduleNextCheck()
    }

    private fun scheduleNextCheck() {
        handler.postDelayed({
            if (isMonitoring) {
                android.util.Log.d("AppLockerService", "Checking foreground app...")
                try {
                    checkForegroundApp()
                } catch (e: Exception) {
                    android.util.Log.e("AppLockerService", "Error during monitoring", e)
                }
                // Schedule next check
                scheduleNextCheck()
            } else {
                android.util.Log.d("AppLockerService", "Monitoring stopped")
            }
        }, 500)
    }

    private fun checkForegroundApp() {
        try {
            var packageName: String? = null

            val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usageStatsManager != null) {
                val currentTime = System.currentTimeMillis()
                val usageStats = usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_BEST,
                    currentTime - 2000,
                    currentTime
                )

                if (!usageStats.isNullOrEmpty()) {
                    val recentStats = usageStats
                        .filter { it.lastTimeUsed > 0 }
                        .maxByOrNull { it.lastTimeUsed }
                    packageName = recentStats?.packageName
                    android.util.Log.d("AppLockerService", "UsageStats found: $packageName")
                }
            } else {
                android.util.Log.d("AppLockerService", "UsageStatsManager is null, using fallback")
            }

            if (packageName.isNullOrEmpty()) {
                @Suppress("DEPRECATION")
                val currentTask = activityManager.getRunningTasks(1).firstOrNull()
                packageName = currentTask?.topActivity?.packageName
                android.util.Log.d("AppLockerService", "Fallback detected: $packageName")
            }

            if (packageName.isNullOrEmpty() || packageName.startsWith("com.example.applock")) {
                return
            }

            // Check if this is the launcher (home screen)
            if (isLauncherApp(packageName)) {
                unlockedPackage = null
                lastForegroundPackage = packageName
                android.util.Log.d("AppLockerService", "Launcher app detected: $packageName")
                return
            }

            if (packageName == lastForegroundPackage) {
                // Same app, don't process again
                return
            }

            android.util.Log.d("AppLockerService", "Foreground changed to: $packageName")
            lastForegroundPackage = packageName

            // Check if it's the currently unlocked app and within timeout (and it IS locked)
            if (packageName == unlockedPackage &&
                preferenceManager.isAppLocked(packageName) &&
                (System.currentTimeMillis() - lastUnlockedTime < UNLOCK_TIMEOUT)) {
                android.util.Log.d("AppLockerService", "App $packageName is currently unlocked (grace period)")
                return
            }

            if (preferenceManager.isAppLocked(packageName)) {
                android.util.Log.d("AppLockerService", "App $packageName is locked, showing unlock screen")
                
                // Show unlock screen - its window flags ensure it shows on top
                val unlockIntent = Intent(this, UnlockActivity::class.java).apply {
                    putExtra("package_name", packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                           Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(unlockIntent)
            } else {
                android.util.Log.d("AppLockerService", "App $packageName is not locked")
            }
        } catch (e: Exception) {
            android.util.Log.e("AppLockerService", "Error in checkForegroundApp", e)
        }
    }

    private fun isLauncherApp(packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = packageManager.resolveActivity(intent, 0)
        return resolveInfo?.activityInfo?.packageName == packageName
    }

    override fun onDestroy() {
        super.onDestroy()
        isMonitoring = false
        handler.removeCallbacksAndMessages(null)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

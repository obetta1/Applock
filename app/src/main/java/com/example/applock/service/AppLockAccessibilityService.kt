package com.example.applock.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.example.applock.data.PreferenceManager
import com.example.applock.ui.UnlockActivity

class AppLockAccessibilityService : AccessibilityService() {

    private lateinit var preferenceManager: PreferenceManager
    private var lastPackageName: String? = null
    
    // For volume key detection
    private var volumeUpClickCount = 0
    private var volumeDownClickCount = 0
    private var lastVolumeKeyTime: Long = 0
    private val CLICK_TIMEOUT = 1000L // 1 second to complete 3 clicks

    companion object {
        private const val TAG = "AppLockAccessibility"
        private var unlockedPackage: String? = null
        fun setUnlockedApp(packageName: String?) {
            unlockedPackage = packageName
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "AccessibilityService created")
        preferenceManager = PreferenceManager(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "AccessibilityService connected")

        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        serviceInfo = info
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        
        val keyCode = event.keyCode
        val action = event.action

        if (action == KeyEvent.ACTION_DOWN) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                val currentTime = System.currentTimeMillis()
                
                if (currentTime - lastVolumeKeyTime > CLICK_TIMEOUT) {
                    volumeUpClickCount = 0
                    volumeDownClickCount = 0
                }
                
                lastVolumeKeyTime = currentTime
                
                if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    volumeUpClickCount++
                    Log.d(TAG, "Volume Up clicked: $volumeUpClickCount")
                    if (volumeUpClickCount >= 3) {
                        volumeUpClickCount = 0
                        showUnlockScreen()
                        return true // Consume event
                    }
                } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                    volumeDownClickCount++
                    Log.d(TAG, "Volume Down clicked: $volumeDownClickCount")
                    if (volumeDownClickCount >= 3) {
                        volumeDownClickCount = 0
                        showUnlockScreen()
                        return true // Consume event
                    }
                }
            }
        }
        
        return super.onKeyEvent(event)
    }

    private fun showUnlockScreen() {
        Log.d(TAG, "Triggering unlock screen via volume keys")
        val unlockIntent = Intent(this, UnlockActivity::class.java).apply {
            // Triggering manually usually means we want to unlock the service itself or current app
            putExtra("package_name", "com.example.applock")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(unlockIntent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString()
            val className = event.className?.toString()

            if (packageName != null && !packageName.startsWith("com.example.applock")) {
                Log.d(TAG, "Window state changed: $packageName / $className")

                // Check if this is a new app
                if (packageName != lastPackageName) {
                    Log.d(TAG, "App switched to: $packageName")
                    lastPackageName = packageName

                    checkIfAppShouldBeLocked(packageName)
                }
            }
        }
    }

    private fun checkIfAppShouldBeLocked(packageName: String) {
        if (preferenceManager.isAppLocked(packageName)) {
            Log.d(TAG, "App $packageName is locked, showing unlock screen")

            // Show unlock screen
            val unlockIntent = Intent(this, UnlockActivity::class.java).apply {
                putExtra("package_name", packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(unlockIntent)
        } else {
            Log.d(TAG, "App $packageName is not locked")
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "AccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "AccessibilityService destroyed")
    }
}

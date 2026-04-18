package com.example.applock.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.security.MessageDigest

class PreferenceManager(context: Context) {
    private val sharedPreferences: SharedPreferences = context.getSharedPreferences(
        "app_locker_prefs",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val PIN_HASH_KEY = "pin_hash"
        private const val LOCKED_APPS_KEY = "locked_apps"
        private const val PIN_SETUP_COMPLETE_KEY = "pin_setup_complete"
    }

    fun setPinHash(pin: String) {
        val hash = hashPin(pin)
        sharedPreferences.edit {
            putString(PIN_HASH_KEY, hash)
            putBoolean(PIN_SETUP_COMPLETE_KEY, true)
        }
    }

    fun verifyPin(pin: String): Boolean {
        val storedHash = sharedPreferences.getString(PIN_HASH_KEY, null) ?: return false
        return storedHash == hashPin(pin)
    }

    fun isPinSetup(): Boolean {
        return sharedPreferences.getBoolean(PIN_SETUP_COMPLETE_KEY, false)
    }

    fun addLockedApp(packageName: String) {
        val lockedApps = getLockedApps().toMutableSet()
        lockedApps.add(packageName)
        sharedPreferences.edit {
            putStringSet(LOCKED_APPS_KEY, lockedApps)
        }
        android.util.Log.d("PreferenceManager", "Added locked app: $packageName, total locked: ${lockedApps.size}")
    }

    fun removeLockedApp(packageName: String) {
        val lockedApps = getLockedApps().toMutableSet()
        lockedApps.remove(packageName)
        sharedPreferences.edit {
            putStringSet(LOCKED_APPS_KEY, lockedApps)
        }
        android.util.Log.d("PreferenceManager", "Removed locked app: $packageName")
    }

    fun getLockedApps(): Set<String> {
        val apps = sharedPreferences.getStringSet(LOCKED_APPS_KEY, emptySet()) ?: emptySet()
        android.util.Log.d("PreferenceManager", "getLockedApps() returned: $apps (${apps.size} apps)")
        return apps
    }

    fun isAppLocked(packageName: String): Boolean {
        val lockedApps = getLockedApps()
        val isLocked = lockedApps.contains(packageName)
        android.util.Log.d("PreferenceManager", "isAppLocked($packageName) = $isLocked, list: $lockedApps")
        return isLocked
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(pin.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }
}



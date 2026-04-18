package com.example.applock

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.applock.data.PreferenceManager
import com.example.applock.service.AppLockerService
import com.example.applock.ui.AppSelectionActivity
import com.example.applock.ui.PinSetupActivity
import com.example.applock.ui.theme.AppLockTheme

class MainActivity : ComponentActivity() {
    private lateinit var preferenceManager: PreferenceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        preferenceManager = PreferenceManager(this)
        setContent {
            CheckPermissionsAndProceed()
        }
    }

    @Composable
    private fun CheckPermissionsAndProceed() {
        val hasUsageAccess = hasUsageStatsPermission()
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAccessibility = isAccessibilityServiceEnabled()

        when {
            !hasAccessibility -> {
                ShowPermissionScreen(
                    title = "Accessibility Service Required",
                    description = "AppLock needs accessibility service to detect when apps are opened. Please enable 'AppLock' in accessibility settings.",
                    buttonText = "Enable Accessibility"
                ) {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivity(intent)
                }
            }
            !hasUsageAccess -> {
                ShowPermissionScreen(
                    title = "Usage Access Required",
                    description = "AppLock needs to see which apps are being opened to protect them. Please find 'AppLock' in the settings and enable 'Permit usage access'.",
                    buttonText = "Grant Usage Access"
                ) {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
            }
            !hasOverlay -> {
                ShowPermissionScreen(
                    title = "Display Over Other Apps",
                    description = "This permission is required to show the lock screen over other apps. Please enable 'Allow display over other apps' for AppLock.",
                    buttonText = "Grant Overlay Permission"
                ) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            }
            !preferenceManager.isPinSetup() -> {
                startActivity(Intent(this, PinSetupActivity::class.java))
                finish()
            }
            else -> {
                // All permissions granted and PIN setup done
//                startService(Intent(this, AppLockerService::class.java))
                startActivity(Intent(this, AppSelectionActivity::class.java))
                finish()
            }
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityEnabled = try {
            Settings.Secure.getInt(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED)
        } catch (e: Settings.SettingNotFoundException) {
            0
        }

        if (accessibilityEnabled == 1) {
            val enabledServices = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            if (!TextUtils.isEmpty(enabledServices)) {
                val serviceComponentName = "$packageName/com.example.applock.service.AppLockAccessibilityService"
                return enabledServices.contains(serviceComponentName)
            }
        }
        return false
    }

    @Composable
    private fun ShowPermissionScreen(
        title: String,
        description: String,
        buttonText: String,
        onGrant: () -> Unit
    ) {
        setContent {
            AppLockTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        Text(
                            text = description,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 32.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onGrant,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text(buttonText)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setContent {
            CheckPermissionsAndProceed()
        }

    }
}

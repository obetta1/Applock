package com.example.applock.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.applock.data.PreferenceManager
import com.example.applock.service.AppLockAccessibilityService.Companion.setUnlockedApp
import com.example.applock.service.AppLockerService
import com.example.applock.ui.theme.AppLockTheme

class UnlockActivity : ComponentActivity() {
    private lateinit var preferenceManager: PreferenceManager
    private var lockedPackage: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferenceManager = PreferenceManager(this)
        lockedPackage = intent.getStringExtra("package_name")

        enableEdgeToEdge()

        // Configure window to show over lock screen and always on top
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Disable back button by intercepting back press
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Do nothing - prevent back button from closing unlock screen
            }
        })

        setContent {
            AppLockTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    UnlockScreen(
                        onUnlock = { pin ->
                            if (preferenceManager.verifyPin(pin)) {
                                android.util.Log.d("UnlockActivity", "PIN correct for $lockedPackage")
//                                AppLockerService.setUnlockedApp(lockedPackage)
                                setUnlockedApp(lockedPackage)
                                handleUnlock()
                            } else {
                                android.util.Log.d("UnlockActivity", "PIN incorrect")
                            }
                        },
                        onCancel = {
                            handleCancel()
                        }
                    )
                }
            }
        }
    }

    private fun handleUnlock() {
        // Move to home to reset window state and prevent duplicate unlock screen
//        goHome()
//        finish()
        val intent = Intent(Intent.ACTION_MAIN).apply {
//            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)

    }

    private fun handleCancel() {
        // Notify service of cancellation
//        AppLockerService.setCancelledApp(lockedPackage)
        goHome()
        finish()
    }

    private fun goHome() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }

}

@Composable
fun UnlockScreen(onUnlock: (String) -> Unit, onCancel: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var attemptCount by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(64.dp).padding(bottom = 32.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Text("App is Locked", fontSize = 24.sp, modifier = Modifier.padding(bottom = 32.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = { 
                pin = it
                errorMessage = "" 
            },
            label = { Text("Enter PIN") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            enabled = attemptCount < 5 // Disable after 5 failed attempts
        )

        if (errorMessage.isNotEmpty()) {
            Text(errorMessage, color = Color.Red, modifier = Modifier.padding(bottom = 16.dp))
        }

        Button(
            onClick = {
                when {
                    pin.length < 4 -> {
                        errorMessage = "PIN must be at least 4 digits"
                    }
                    attemptCount >= 5 -> {
                        errorMessage = "Too many failed attempts. Try again later."
                    }
                    else -> {
                        onUnlock(pin)
                        attemptCount++
                        if (attemptCount > 0) {
                            // PIN was wrong (would have finished if correct)
                            errorMessage = "Invalid PIN (Attempt ${attemptCount}/5)"
                            pin = ""
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(8.dp),
            enabled = attemptCount < 5
        ) {
            Text("Unlock")
        }

        TextButton(onClick = onCancel, modifier = Modifier.padding(top = 16.dp)) {
            Text("Cancel")
        }
    }
}

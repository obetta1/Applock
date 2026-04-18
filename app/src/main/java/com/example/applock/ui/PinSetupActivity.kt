package com.example.applock.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.applock.service.AppLockerService
import com.example.applock.ui.theme.AppLockTheme

class PinSetupActivity : ComponentActivity() {
    private lateinit var preferenceManager: PreferenceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferenceManager = PreferenceManager(this)
        enableEdgeToEdge()

        setContent {
            AppLockTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PinSetupScreen(
                        onPinSetup = {
                            preferenceManager.setPinHash(it)
                            android.util.Log.d("PinSetupActivity", "PIN setup completed, starting service")
                            // Start the service after PIN setup
//                            startService(Intent(this@PinSetupActivity, AppLockerService::class.java))
                            startActivity(Intent(this@PinSetupActivity, AppSelectionActivity::class.java))
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PinSetupScreen(onPinSetup: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showConfirmField by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (showConfirmField) "Confirm PIN" else "Create PIN",
            fontSize = 28.sp,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        OutlinedTextField(
            value = if (showConfirmField) confirmPin else pin,
            onValueChange = {
                if (showConfirmField) {
                    confirmPin = it
                } else {
                    pin = it
                }
                errorMessage = ""
            },
            label = { Text(if (showConfirmField) "Confirm PIN" else "Enter PIN") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword
            )
        )

        if (errorMessage.isNotEmpty()) {
            Text(
                text = errorMessage,
                color = Color.Red,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .fillMaxWidth(),
                fontSize = 14.sp
            )
        }

        Button(
            onClick = {
                when {
                    pin.isEmpty() && !showConfirmField -> {
                        errorMessage = "PIN cannot be empty"
                    }
                    pin.length < 4 && !showConfirmField -> {
                        errorMessage = "PIN must be at least 4 digits"
                    }
                    !showConfirmField -> {
                        showConfirmField = true
                    }
                    confirmPin != pin -> {
                        errorMessage = "PINs do not match"
                    }
                    else -> {
                        onPinSetup(pin)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(if (showConfirmField) "Confirm" else "Next", fontSize = 16.sp)
        }

        if (showConfirmField) {
            TextButton(
                onClick = {
                    showConfirmField = false
                    pin = ""
                    confirmPin = ""
                    errorMessage = ""
                },
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text("Back", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

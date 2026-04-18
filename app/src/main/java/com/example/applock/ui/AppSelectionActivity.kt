package com.example.applock.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.applock.data.PreferenceManager
import com.example.applock.service.AppLockerService
import com.example.applock.ui.theme.AppLockTheme

data class AppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val drawable: Drawable
)

class AppSelectionActivity : ComponentActivity() {
    private lateinit var preferenceManager: PreferenceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferenceManager = PreferenceManager(this)
        enableEdgeToEdge()

        // Start service if not already running
        android.util.Log.d("AppSelectionActivity", "Starting service from AppSelectionActivity")
//        startService(Intent(this, AppLockerService::class.java))

        setContent {
            AppLockTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppSelectionScreen(
                        packageManager = packageManager,
                        preferenceManager = preferenceManager,
                        context = this@AppSelectionActivity
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelectionScreen(
    packageManager: PackageManager,
    preferenceManager: PreferenceManager,
    context: Context
) {
    var apps by remember { mutableStateOf(emptyList<AppInfo>()) }
    var selectedApps by remember { mutableStateOf(preferenceManager.getLockedApps()) }
    var showSystemApps by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps = getInstalledApps(packageManager)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top App Bar
        CenterAlignedTopAppBar(
            title = { Text("Select Apps to Lock") },
            actions = {
                IconButton(onClick = {
                    context.startActivity(Intent(context, FileLockActivity::class.java))
                }) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "File Vault",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // Toggle System Apps
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clickable { showSystemApps = !showSystemApps }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = showSystemApps,
                onCheckedChange = { showSystemApps = it }
            )
            Text(
                text = "Show System Apps",
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        // App List
        val filteredApps = if (showSystemApps) apps else apps.filter { !it.isSystemApp }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filteredApps) { app ->
                AppSelectItem(
                    app = app,
                    isSelected = selectedApps.contains(app.packageName),
                    onSelect = { isSelected ->
                        selectedApps = if (isSelected) {
                            selectedApps + app.packageName
                        } else {
                            selectedApps - app.packageName
                        }

                        if (isSelected) {
                            preferenceManager.addLockedApp(app.packageName)
                            android.util.Log.d("AppSelectionActivity", "Added locked app: ${app.packageName}")
                        } else {
                            preferenceManager.removeLockedApp(app.packageName)
                            android.util.Log.d("AppSelectionActivity", "Removed locked app: ${app.packageName}")
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun AppSelectItem(
    app: AppInfo,
    isSelected: Boolean,
    onSelect: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(!isSelected) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Draw app icon using Image composable instead
        Icon(
            painter = painterResource(android.R.drawable.ic_menu_info_details),
            contentDescription = app.appName,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        ) {
            Text(
                text = app.appName,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
    HorizontalDivider(modifier = Modifier.fillMaxWidth())
}

fun getInstalledApps(packageManager: PackageManager): List<AppInfo> {
    val apps = mutableListOf<AppInfo>()
    val intent = android.content.Intent(android.content.Intent.ACTION_MAIN, null).apply {
        addCategory(android.content.Intent.CATEGORY_LAUNCHER)
    }

    val appPackages = packageManager.queryIntentActivities(intent, 0)
    val appPackageNames = appPackages.map { it.activityInfo.packageName }.toSet()

    val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)

    for (app in installedApps) {
        if (appPackageNames.contains(app.packageName)) {
            try {
                val appName = app.loadLabel(packageManager).toString()
                val isSystemApp = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
                val drawable = app.loadIcon(packageManager)

                apps.add(
                    AppInfo(
                        packageName = app.packageName,
                        appName = appName,
                        isSystemApp = isSystemApp,
                        drawable = drawable
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    return apps.sortedBy { it.appName }
}

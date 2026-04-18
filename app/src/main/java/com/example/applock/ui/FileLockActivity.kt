package com.example.applock.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.applock.data.FileEncryptionManager
import com.example.applock.ui.theme.AppLockTheme
import java.io.File
import java.io.FileOutputStream

class FileLockActivity : ComponentActivity() {
    private lateinit var encryptionManager: FileEncryptionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        encryptionManager = FileEncryptionManager(this)
        enableEdgeToEdge()

        setContent {
            AppLockTheme {
                FileLockScreen(encryptionManager)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileLockScreen(encryptionManager: FileEncryptionManager) {
    val context = LocalContext.current
    var lockedFiles by remember { mutableStateOf(encryptionManager.getLockedFiles()) }
    var hasPermission by remember { mutableStateOf(checkStoragePermission(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermission = permissions.values.all { it }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val file = copyUriToTempFile(context, it)
            if (file != null) {
                val locked = encryptionManager.lockFile(file)
                if (locked != null) {
                    // Try to delete the original file using multiple methods
                    var originalDeleted = false
                    var deletionMethod = "none"

                    // Method 1: Try DocumentsContract (preferred for SAF URIs from OpenDocument)
                    try {
                        if (DocumentsContract.isDocumentUri(context, it)) {
                            if (DocumentsContract.deleteDocument(context.contentResolver, it)) {
                                originalDeleted = true
                                deletionMethod = "documents_contract"
                                android.util.Log.d("FileLockActivity", "Original file deleted via DocumentsContract")
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("FileLockActivity", "DocumentsContract delete failed", e)
                    }

                    // Method 2: Try ContentResolver delete (fallback for MediaStore or other providers)
                    if (!originalDeleted) {
                        try {
                            val deletedRows = context.contentResolver.delete(it, null, null)
                            if (deletedRows > 0) {
                                originalDeleted = true
                                deletionMethod = "content_resolver"
                                android.util.Log.d("FileLockActivity", "Original file deleted via ContentResolver: $deletedRows rows")
                            }
                        } catch (e: Exception) {
                            // Log the error. This is where UnsupportedOperationException was occurring.
                            android.util.Log.w("FileLockActivity", "ContentResolver delete failed", e)
                        }
                    }

                    // Method 3: If still not deleted and it's a file:// URI, try direct file deletion
                    if (!originalDeleted && it.scheme == "file") {
                        try {
                            val filePath = it.path
                            if (filePath != null) {
                                val originalFile = File(filePath)
                                if (originalFile.exists() && originalFile.delete()) {
                                    originalDeleted = true
                                    deletionMethod = "direct_file"
                                    android.util.Log.d("FileLockActivity", "Original file deleted directly: $filePath")
                                }
                            }
                        } catch (e: Exception) {
                            android.util.Log.w("FileLockActivity", "Direct file delete failed", e)
                        }
                    }

                    // Method 4: Specific translation for media document URIs
                    if (!originalDeleted && it.authority == "com.android.providers.media.documents") {
                        try {
                            // For media documents, try to get the actual file path and delete via MediaStore
                            val docId = DocumentsContract.getDocumentId(it)
                            val split = docId.split(":")
                            if (split.size >= 2) {
                                val type = split[0]
                                val id = split[1]

                                val contentUri = when (type) {
                                    "image" -> android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                                    "video" -> android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                                    "audio" -> android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                                    else -> null
                                }

                                if (contentUri != null) {
                                    val deletedRows = context.contentResolver.delete(
                                        contentUri,
                                        "${android.provider.MediaStore.MediaColumns._ID}=?",
                                        arrayOf(id)
                                    )
                                    if (deletedRows > 0) {
                                        originalDeleted = true
                                        deletionMethod = "media_store_translation"
                                        android.util.Log.d("FileLockActivity", "Original file deleted via MediaStore translation: $deletedRows rows")
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            android.util.Log.w("FileLockActivity", "MediaStore translation delete failed", e)
                        }
                    }

                    val message = when {
                        originalDeleted -> "File locked and original removed from device"
                        else -> "File encrypted in vault (original could not be auto-deleted due to system restrictions)"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    android.util.Log.d("FileLockActivity", "File locking result: deleted=$originalDeleted, method=$deletionMethod, uri=$it")
                    lockedFiles = encryptionManager.getLockedFiles()
                } else {
                    Toast.makeText(context, "Failed to encrypt file", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Failed to copy file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Secure File Vault") },
                actions = {
                    IconButton(onClick = {
                        // Show info about what file vault does
                        Toast.makeText(
                            context,
                            "File Vault encrypts and secures your files. Original files may still be accessible through other apps.",
                            Toast.LENGTH_LONG
                        ).show()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Info",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (hasPermission) {
                    filePickerLauncher.launch(arrayOf("*/*"))
                } else {
                    requestStoragePermission(permissionLauncher)
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "Lock File")
            }
        }
    ) { padding ->
        if (!hasPermission) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Button(onClick = { requestStoragePermission(permissionLauncher) }) {
                    Text("Grant Storage Permission")
                }
            }
        } else if (lockedFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Vault is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(lockedFiles) { file ->
                    FileItem(
                        file = file,
                        onUnlock = {
                            try {
                                val dest = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                                if (dest != null && (dest.exists() || dest.mkdirs())) {
                                    val unlocked = encryptionManager.unlockFile(file, dest)
                                    if (unlocked != null) {
                                        Toast.makeText(context, "Restored to: ${unlocked.absolutePath}", Toast.LENGTH_LONG).show()
                                        lockedFiles = encryptionManager.getLockedFiles()
                                    } else {
                                        Toast.makeText(context, "Failed to decrypt file", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    // Fallback to app's external files directory
                                    val fallbackDest = context.getExternalFilesDir(null) ?: context.filesDir
                                    val unlocked = encryptionManager.unlockFile(file, fallbackDest)
                                    if (unlocked != null) {
                                        Toast.makeText(context, "Restored to: ${unlocked.absolutePath}", Toast.LENGTH_LONG).show()
                                        lockedFiles = encryptionManager.getLockedFiles()
                                    } else {
                                        Toast.makeText(context, "Failed to decrypt file", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } catch (e: Exception) {
                                Log.d("FileLockActivity", "Error unlocking file", e)
                                Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FileItem(file: File, onUnlock: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(file.name.removeSuffix(".enc"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${file.length() / 1024} KB", fontSize = 12.sp, color = Color.Gray)
        }
        IconButton(onClick = onUnlock) {
            Icon(Icons.Default.Refresh, contentDescription = "Unlock", tint = Color.Green)
        }
    }
    HorizontalDivider()
}

private fun checkStoragePermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        // Check all media permissions for API 33+
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
}

private fun requestStoragePermission(launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        launcher.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO))
    } else {
        launcher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }
}

private fun copyUriToTempFile(context: android.content.Context, uri: Uri): File? {
    val returnCursor = context.contentResolver.query(uri, null, null, null, null)
    val nameIndex = returnCursor?.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    returnCursor?.moveToFirst()
    val rawName = returnCursor?.getString(nameIndex ?: 0)
    returnCursor?.close()

    // Sanitize filename to prevent path traversal and other issues
    val sanitizedName = rawName?.replace(Regex("[^a-zA-Z0-9._-]"), "_")?.take(100) ?: "temp_file"

    val file = File(context.cacheDir, sanitizedName)
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output)
            }
        }
        return file
    } catch (e: Exception) {
        android.util.Log.e("FileLockActivity", "Failed to copy file", e)
    }
    return null
}

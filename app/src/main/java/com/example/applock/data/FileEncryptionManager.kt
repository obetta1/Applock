package com.example.applock.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class FileEncryptionManager(private val context: Context) {

    companion object {
        private const val KEY_ALIAS = "FileLockKey"
        private const val ALGORITHM = KeyProperties.KEY_ALGORITHM_AES
        private const val BLOCK_MODE = KeyProperties.BLOCK_MODE_GCM
        private const val PADDING = KeyProperties.ENCRYPTION_PADDING_NONE
        private const val TRANSFORMATION = "$ALGORITHM/$BLOCK_MODE/$PADDING"
        private const val VAULT_DIR = "vault"
    }

    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply {
        load(null)
    }

    private fun getSecretKey(): SecretKey {
        val existingKey = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        return existingKey?.secretKey ?: createKey()
    }

    private fun createKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(ALGORITHM, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(BLOCK_MODE)
            .setEncryptionPaddings(PADDING)
            .setUserAuthenticationRequired(false)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun lockFile(sourceFile: File): File? {
        try {
            val vaultDir = File(context.filesDir, VAULT_DIR)
            if (!vaultDir.exists()) vaultDir.mkdirs()

            val encryptedFile = File(vaultDir, "${sourceFile.name}.enc")

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())

            val iv = cipher.iv

            FileOutputStream(encryptedFile).use { fos ->
                fos.write(iv.size)
                fos.write(iv)

                CipherOutputStream(fos, cipher).use { cos ->
                    FileInputStream(sourceFile).use { fis ->
                        fis.copyTo(cos)
                    }
                }
            }

            // Delete original file after successful encryption
            if (encryptedFile.exists() && encryptedFile.length() > 0) {
                val deleted = sourceFile.delete()
                android.util.Log.d("FileEncryptionManager", "Original file deleted: $deleted, encrypted file size: ${encryptedFile.length()}")
                return encryptedFile
            }
        } catch (e: Exception) {
            android.util.Log.e("FileEncryptionManager", "Error encrypting file", e)
        }
        return null
    }

    fun unlockFile(encryptedFile: File, destinationDir: File): File? {
        try {
            val originalName = encryptedFile.name.removeSuffix(".enc")
            val decryptedFile = File(destinationDir, originalName)

            FileOutputStream(decryptedFile).use { fos ->
                if (unlockFileToStream(encryptedFile, fos)) {
                    val deleted = encryptedFile.delete()
                    android.util.Log.d("FileEncryptionManager", "Encrypted file deleted: $deleted, decrypted file size: ${decryptedFile.length()}")
                    return decryptedFile
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("FileEncryptionManager", "Error decrypting file", e)
        }
        return null
    }

    fun unlockFileToStream(encryptedFile: File, outputStream: OutputStream): Boolean {
        return try {
            FileInputStream(encryptedFile).use { fis ->
                val ivSize = fis.read()
                if (ivSize == -1) return false
                
                val iv = ByteArray(ivSize)
                fis.read(iv)

                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(128, iv)
                cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)

                CipherInputStream(fis, cipher).use { cis ->
                    cis.copyTo(outputStream)
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("FileEncryptionManager", "Error decrypting file to stream", e)
            false
        }
    }

    fun getLockedFiles(): List<File> {
        val vaultDir = File(context.filesDir, VAULT_DIR)
        return vaultDir.listFiles()?.toList() ?: emptyList()
    }
}

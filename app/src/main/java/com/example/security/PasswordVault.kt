package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultCredential(
    val id: String = UUID.randomUUID().toString(),
    val service: String,
    val username: String,
    val secret: String,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Hardware-backed Android Keystore AES/GCM/NoPadding Password Vault.
 * Data is encrypted at rest inside app-private storage (allowBackup=false) and NEVER
 * sent to cloud LLMs, included in memory exports, or logged.
 */
class PasswordVault(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return ivB64 to dataB64
    }

    private fun decrypt(ivB64: String, dataB64: String): String {
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(dataB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun loadAll(): List<VaultCredential> {
        val iv = prefs.getString(KEY_IV, null) ?: return emptyList()
        val data = prefs.getString(KEY_DATA, null) ?: return emptyList()
        return try {
            val json = decrypt(iv, data)
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        VaultCredential(
                            id = obj.getString("id"),
                            service = obj.getString("service"),
                            username = obj.getString("username"),
                            secret = obj.getString("secret"),
                            notes = obj.optString("notes", ""),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAll(items: List<VaultCredential>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("service", item.service)
                    put("username", item.username)
                    put("secret", item.secret)
                    put("notes", item.notes)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        val (iv, data) = encrypt(arr.toString())
        prefs.edit()
            .putString(KEY_IV, iv)
            .putString(KEY_DATA, data)
            .apply()
    }

    fun addOrUpdate(entry: VaultCredential): List<VaultCredential> {
        val current = loadAll().toMutableList()
        val idx = current.indexOfFirst { it.id == entry.id }
        if (idx >= 0) current[idx] = entry.copy(updatedAt = System.currentTimeMillis())
        else current.add(0, entry.copy(updatedAt = System.currentTimeMillis()))
        saveAll(current)
        return current
    }

    fun delete(id: String): List<VaultCredential> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "arthur_vault_aes_256_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "arthur_encrypted_vault"
        private const val KEY_IV = "vault_iv"
        private const val KEY_DATA = "vault_ciphertext"
    }
}

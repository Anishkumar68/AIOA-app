package com.aioa.finance.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists Import History (`ImportSessionRecord`) and Android Keystore-encrypted
 * per-bank PDF password cache (`Map<BankId, EncryptedPassword>`).
 * Passwords are NEVER sent to the backend.
 */
class ImportStorage(context: Context) {
  private val prefs = context.getSharedPreferences("aioa_import_prefs", Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true }

  fun getHistory(): List<ImportSessionRecord> {
    val raw = prefs.getString(KEY_HISTORY, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching { json.decodeFromString<List<ImportSessionRecord>>(raw) }.getOrDefault(emptyList())
  }

  fun addSession(session: ImportSessionRecord) {
    val updated = listOf(session) + getHistory()
    prefs.edit().putString(KEY_HISTORY, json.encodeToString(updated)).apply()
  }

  fun deleteSession(sessionId: String) {
    val updated = getHistory().filterNot { it.sessionId == sessionId }
    prefs.edit().putString(KEY_HISTORY, json.encodeToString(updated)).apply()
  }

  fun findByFileHash(fileHash: String): ImportSessionRecord? =
    getHistory().firstOrNull { it.fileHash == fileHash && it.status == "COMPLETED" }

  fun getKnownTxHashes(): Set<String> {
    val raw = prefs.getString(KEY_TX_HASHES, null).orEmpty()
    if (raw.isBlank()) return emptySet()
    return runCatching { json.decodeFromString<Set<String>>(raw) }.getOrDefault(emptySet())
  }

  fun addKnownTxHashes(hashes: Collection<String>) {
    if (hashes.isEmpty()) return
    val merged = getKnownTxHashes() + hashes
    prefs.edit().putString(KEY_TX_HASHES, json.encodeToString(merged)).apply()
  }

  // --- Keystore-encrypted per-bank PDF password cache ---

  fun saveBankPassword(bankId: String, password: String) {
    val map = loadEncryptedPasswordMap().toMutableMap()
    map[bankId.uppercase()] = encrypt(password)
    prefs.edit().putString(KEY_PASSWORD_CACHE, json.encodeToString(map)).apply()
  }

  fun getBankPassword(bankId: String): String? {
    val enc = loadEncryptedPasswordMap()[bankId.uppercase()] ?: return null
    return runCatching { decrypt(enc) }.getOrNull()
  }

  fun clearBankPassword(bankId: String) {
    val map = loadEncryptedPasswordMap().toMutableMap()
    map.remove(bankId.uppercase())
    prefs.edit().putString(KEY_PASSWORD_CACHE, json.encodeToString(map)).apply()
  }

  fun listCachedBankIds(): List<String> = loadEncryptedPasswordMap().keys.sorted()

  private fun loadEncryptedPasswordMap(): Map<String, String> {
    val raw = prefs.getString(KEY_PASSWORD_CACHE, null).orEmpty()
    if (raw.isBlank()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val existing = ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) return existing.secretKey

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    val spec = KeyGenParameterSpec.Builder(
      KEYSTORE_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  private fun encrypt(plain: String): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(iv.size + ct.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(ct, 0, combined, iv.size, ct.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  private fun decrypt(encoded: String): String {
    val combined = Base64.decode(encoded, Base64.NO_WRAP)
    val iv = combined.copyOfRange(0, 12)
    val ct = combined.copyOfRange(12, combined.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
    return String(cipher.doFinal(ct), Charsets.UTF_8)
  }

  companion object {
    private const val KEYSTORE_ALIAS = "aioa_pdf_password_key"
    private const val KEY_HISTORY = "import_history"
    private const val KEY_TX_HASHES = "known_tx_hashes"
    private const val KEY_PASSWORD_CACHE = "bank_password_cache"
  }
}

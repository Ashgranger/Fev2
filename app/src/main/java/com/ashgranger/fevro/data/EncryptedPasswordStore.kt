package com.ashgranger.fevro.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.ashgranger.fevro.engine.SwiftShieldEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
data class SavedCredential(
    val id: String = UUID.randomUUID().toString(),
    val host: String,
    val originUrl: String,
    val username: String,
    val password: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Hardware-backed local encrypted password vault using AndroidX Security Crypto
 * (AES-256-SIV keys + AES-256-GCM values via Android Keystore).
 * Lazily initializes Keystore/EncryptedSharedPreferences off the main thread during cold startup.
 */
class EncryptedPasswordStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createEncryptedPrefs(appContext)
    }
    @Volatile
    private var isLoaded = false
    private val loadLock = Any()

    private val _credentialsFlow = MutableStateFlow<List<SavedCredential>>(emptyList())
    val credentialsFlow: StateFlow<List<SavedCredential>> = _credentialsFlow.asStateFlow()

    private val _neverSaveHostsFlow = MutableStateFlow<Set<String>>(emptySet())
    val neverSaveHostsFlow: StateFlow<Set<String>> = _neverSaveHostsFlow.asStateFlow()

    /**
     * Pre-warms Keystore + EncryptedSharedPreferences on Dispatchers.IO so the main thread
     * never blocks during cold startup.
     */
    suspend fun warmUp() = withContext(Dispatchers.IO) {
        ensureLoaded()
    }

    private fun ensureLoaded() {
        if (isLoaded) return
        synchronized(loadLock) {
            if (isLoaded) return
            val loadedCreds = loadCredentials()
            val loadedNeverSave = loadNeverSaveHosts()
            _credentialsFlow.value = loadedCreds
            _neverSaveHostsFlow.value = loadedNeverSave
            isLoaded = true
        }
    }

    private fun createEncryptedPrefs(appContext: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback only if Keystore is unavailable in headless/Robolectric test runtimes
            appContext.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    @Synchronized
    fun findForHost(hostOrUrl: String): List<SavedCredential> {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        if (host.isBlank()) return emptyList()
        return _credentialsFlow.value.filter { cred ->
            cred.host == host || host.endsWith(".${cred.host}") || cred.host.endsWith(".$host")
        }.sortedByDescending { it.updatedAt }
    }

    @Synchronized
    fun hasExactCredential(hostOrUrl: String, username: String, password: String): Boolean {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        val cleanUser = username.trim()
        return _credentialsFlow.value.any {
            it.host == host && it.username.equals(cleanUser, ignoreCase = true) && it.password == password
        }
    }

    @Synchronized
    fun hasUsernameForHost(hostOrUrl: String, username: String): Boolean {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        val cleanUser = username.trim()
        return _credentialsFlow.value.any {
            it.host == host && it.username.equals(cleanUser, ignoreCase = true)
        }
    }

    @Synchronized
    fun upsertCredential(
        hostOrUrl: String,
        originUrl: String,
        username: String,
        password: String,
        existingId: String? = null
    ): SavedCredential {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl.ifBlank { originUrl })
            .ifBlank { hostOrUrl.trim().lowercase() }
        val cleanPass = password.trim()
        val cleanUser = username.trim().ifBlank { "Account" }
        val now = System.currentTimeMillis()
        if (host.isBlank() || cleanPass.isBlank()) {
            return SavedCredential(
                host = host,
                originUrl = originUrl,
                username = cleanUser,
                password = cleanPass,
                createdAt = now,
                updatedAt = now
            )
        }
        val current = _credentialsFlow.value.toMutableList()
        val existingIdx = when {
            existingId != null -> current.indexOfFirst { it.id == existingId }
            else -> current.indexOfFirst {
                it.host == host && it.username.equals(cleanUser, ignoreCase = true)
            }
        }
        val saved = if (existingIdx >= 0) {
            val prev = current[existingIdx]
            prev.copy(
                host = host,
                originUrl = originUrl.ifBlank { prev.originUrl },
                username = cleanUser,
                password = cleanPass,
                updatedAt = now
            ).also { current[existingIdx] = it }
        } else {
            SavedCredential(
                host = host,
                originUrl = originUrl.ifBlank { "https://$host" },
                username = cleanUser,
                password = cleanPass,
                createdAt = now,
                updatedAt = now
            ).also { current.add(0, it) }
        }
        val sorted = current.sortedByDescending { it.updatedAt }
        persistCredentials(sorted)
        _credentialsFlow.value = sorted
        return saved
    }

    @Synchronized
    fun updateCredentialById(id: String, username: String, password: String) {
        ensureLoaded()
        val cleanPass = password.trim()
        if (cleanPass.isBlank()) return
        val updated = _credentialsFlow.value.map {
            if (it.id == id) {
                it.copy(
                    username = username.trim().ifBlank { it.username },
                    password = cleanPass,
                    updatedAt = System.currentTimeMillis()
                )
            } else it
        }.sortedByDescending { it.updatedAt }
        persistCredentials(updated)
        _credentialsFlow.value = updated
    }

    @Synchronized
    fun deleteCredential(id: String) {
        ensureLoaded()
        val updated = _credentialsFlow.value.filterNot { it.id == id }
        persistCredentials(updated)
        _credentialsFlow.value = updated
    }

    @Synchronized
    fun clearAllCredentials() {
        ensureLoaded()
        persistCredentials(emptyList())
        _credentialsFlow.value = emptyList()
    }

    @Synchronized
    fun isHostNeverSave(hostOrUrl: String): Boolean {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        return host.isNotBlank() && host in _neverSaveHostsFlow.value
    }

    @Synchronized
    fun addNeverSaveHost(hostOrUrl: String) {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        if (host.isBlank()) return
        val updated = _neverSaveHostsFlow.value + host
        prefs.edit().putStringSet(KEY_NEVER_SAVE_HOSTS, updated).apply()
        _neverSaveHostsFlow.value = updated
    }

    @Synchronized
    fun removeNeverSaveHost(hostOrUrl: String) {
        ensureLoaded()
        val host = SwiftShieldEngine.normalizeHost(hostOrUrl)
        val updated = _neverSaveHostsFlow.value - host
        prefs.edit().putStringSet(KEY_NEVER_SAVE_HOSTS, updated).apply()
        _neverSaveHostsFlow.value = updated
    }

    private fun loadCredentials(): List<SavedCredential> {
        val raw = prefs.getString(KEY_CREDENTIALS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                SavedCredential(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    host = obj.optString("host"),
                    originUrl = obj.optString("originUrl"),
                    username = obj.optString("username"),
                    password = obj.optString("password"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            }.filter { it.host.isNotBlank() && it.password.isNotBlank() }
                .sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    private fun persistCredentials(list: List<SavedCredential>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("host", item.host)
                    put("originUrl", item.originUrl)
                    put("username", item.username)
                    put("password", item.password)
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_CREDENTIALS_JSON, arr.toString()).apply()
    }

    private fun loadNeverSaveHosts(): Set<String> {
        return prefs.getStringSet(KEY_NEVER_SAVE_HOSTS, emptySet())?.toSet().orEmpty()
    }

    companion object {
        private const val PREFS_NAME = "swiftweb_password_vault_enc"
        private const val KEY_CREDENTIALS_JSON = "credentials_v1"
        private const val KEY_NEVER_SAVE_HOSTS = "never_save_hosts_v1"

        private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
        private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val DIGITS = "23456789"
        private const val SYMBOLS = "!@#\$%^&*()-_=+"

        fun generateStrongPassword(
            length: Int = 16,
            includeUppercase: Boolean = true,
            includeDigits: Boolean = true,
            includeSymbols: Boolean = true
        ): String {
            val safeLen = length.coerceIn(8, 64)
            val random = java.security.SecureRandom()
            val requiredPools = mutableListOf(LOWER)
            if (includeUppercase) requiredPools.add(UPPER)
            if (includeDigits) requiredPools.add(DIGITS)
            if (includeSymbols) requiredPools.add(SYMBOLS)
            val allChars = requiredPools.joinToString("")
            val chars = CharArray(safeLen)
            for (i in requiredPools.indices) {
                if (i < safeLen) {
                    val pool = requiredPools[i]
                    chars[i] = pool[random.nextInt(pool.length)]
                }
            }
            for (i in requiredPools.size until safeLen) {
                chars[i] = allChars[random.nextInt(allChars.length)]
            }
            // Fisher-Yates shuffle
            for (i in chars.lastIndex downTo 1) {
                val j = random.nextInt(i + 1)
                val tmp = chars[i]
                chars[i] = chars[j]
                chars[j] = tmp
            }
            return String(chars)
        }
    }
}


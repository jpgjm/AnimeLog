package com.example.animelog.platform

/**
 * Small key-value store for secrets (the access token).
 * Android: AES-GCM with a key in the Android Keystore. iOS: the Keychain (implemented in Swift).
 * Method parameter names avoid `id` because the interface is implemented from Swift.
 */
interface SecureStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
}

/** For tests. */
class InMemorySecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    override fun read(key: String): String? = map[key]
    override fun write(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
}

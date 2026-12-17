package com.iksan.sann.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.iksan.sann.core.AiConfig
import com.iksan.sann.core.Provider
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** API key disimpan terenkripsi dengan kunci di Android Keystore, tidak pernah ditanam di APK. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("sann", Context.MODE_PRIVATE)

    var provider: Provider
        get() = Provider.entries.firstOrNull { it.name == prefs.getString("provider", null) } ?: Provider.GEMINI
        set(v) = prefs.edit().putString("provider", v.name).apply()

    fun baseUrl(p: Provider) = prefs.getString("base_${p.name}", null) ?: p.defaultBase
    fun model(p: Provider) = prefs.getString("model_${p.name}", null) ?: p.defaultModel
    fun apiKey(p: Provider): String = prefs.getString("key_${p.name}", null)?.let { runCatching { decrypt(it) }.getOrNull() } ?: ""

    fun save(p: Provider, base: String, model: String, key: String) {
        prefs.edit()
            .putString("provider", p.name)
            .putString("base_${p.name}", base.trim())
            .putString("model_${p.name}", model.trim())
            .putString("key_${p.name}", if (key.isBlank()) null else encrypt(key.trim()))
            .apply()
    }

    var speakReplies: Boolean
        get() = prefs.getBoolean("speak", true)
        set(v) = prefs.edit().putBoolean("speak", v).apply()
    var speechRate: Float
        get() = prefs.getFloat("rate", 1f)
        set(v) = prefs.edit().putFloat("rate", v).apply()

    fun aiConfig() = provider.let { AiConfig(it, baseUrl(it), model(it), apiKey(it)) }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("sann_api", null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder("sann_api", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(data: String): String {
        val bytes = Base64.decode(data, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, 12))
        return String(c.doFinal(bytes, 12, bytes.size - 12))
    }
}

package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

/** Encrypt remembered screen credentials with an installation-specific Android Keystore key. */
internal class SavedScreens(context: Context) {
    private val preferences = context.getSharedPreferences("screens", Context.MODE_PRIVATE)
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()

    fun load(): List<SavedScreen> {
        val encoded = preferences.getString("screens", null) ?: return emptyList()
        val bytes = decoder.decode(encoded)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, IV_BYTES)))
        val rows = JSONArray(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString())
        return List(rows.length()) { index ->
            val screen = rows.getJSONObject(index)
            SavedScreen(screen.getString("pin"), screen.getString("key"),
                Endpoint(screen.getString("host"), screen.getInt("port")), screen.getString("name"),
                screen.optString("boot", "").takeIf { it.isNotBlank() && it != "null" },
                screen.optString("networkName", "").takeIf { it.isNotBlank() }?.let { WifiCode(it, screen.optString("networkPassword")) },
                screen.optString("mosque"), screen.optString("label"), screen.optString("mosqueName"), screen.optString("place"))
        }
    }

    fun save(items: List<SavedScreen>) {
        val rows = JSONArray()
        items.forEach { screen ->
            rows.put(JSONObject().put("pin", screen.pin).put("key", screen.key).put("host", screen.endpoint.host)
                .put("port", screen.endpoint.port).put("name", screen.name).put("boot", screen.bootBeforeTest)
                .put("networkName", screen.network?.ssid).put("networkPassword", screen.network?.password)
                .put("mosque", screen.mosque).put("label", screen.label).put("mosqueName", screen.mosqueName).put("place", screen.place))
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == IV_BYTES)
        val bytes = cipher.iv + cipher.doFinal(rows.toString().encodeToByteArray())
        check(preferences.edit().putString("screens", encoder.encodeToString(bytes)).commit())
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(KEY, null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            generateKey()
        }
    }

    private companion object {
        const val KEY = "paired-mosque-screens"
        const val IV_BYTES = 12
    }
}

package com.gbz.os.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupFavorite(val packageName: String, val area: String, val position: Int)
data class BackupFolder(val name: String, val apps: List<String>)
data class BackupNote(val title: String, val body: String, val pinned: Boolean, val updatedAt: Long)
data class BackupReminder(val title: String, val triggerAt: Long, val done: Boolean)

data class BackupPayload(
    val settings: JSONArray,
    val favorites: List<BackupFavorite>,
    val hidden: List<String>,
    val folders: List<BackupFolder>,
    val notes: List<BackupNote>?,
    val reminders: List<BackupReminder>?,
    val createdAt: Long,
    val appVersion: String,
)

data class BackupPreview(
    val schemaVersion: Int, val createdAt: Long, val appVersion: String, val settingsCount: Int, val favorites: Int,
    val hidden: Int, val folders: Int, val notes: Int?, val reminders: Int?,
)

sealed interface DecodeResult {
    data class Ok(val payload: BackupPayload, val preview: BackupPreview) : DecodeResult
    data class Error(val message: String) : DecodeResult
    data object NeedsPassword : DecodeResult
}

/** Versioned JSON backup format with strict validation, plus optional password-based AES-256-GCM encryption. */
object BackupCodec {
    const val FORMAT = "gbz-os-backup"
    const val FORMAT_ENCRYPTED = "gbz-os-backup-encrypted"
    const val SCHEMA = 1
    private const val MAX_ITEMS = 10_000
    private const val ITERATIONS = 120_000

    fun encode(p: BackupPayload): String {
        val o = JSONObject()
        o.put("format", FORMAT).put("schemaVersion", SCHEMA).put("createdAt", p.createdAt).put("appVersion", p.appVersion)
        o.put("settings", p.settings)
        o.put("favorites", JSONArray().also { a -> p.favorites.forEach { a.put(JSONObject().put("packageName", it.packageName).put("area", it.area).put("position", it.position)) } })
        o.put("hidden", JSONArray(p.hidden))
        o.put("folders", JSONArray().also { a -> p.folders.forEach { a.put(JSONObject().put("name", it.name).put("apps", JSONArray(it.apps))) } })
        p.notes?.let { list -> o.put("notes", JSONArray().also { a -> list.forEach { a.put(JSONObject().put("title", it.title).put("body", it.body).put("pinned", it.pinned).put("updatedAt", it.updatedAt)) } }) }
        p.reminders?.let { list -> o.put("reminders", JSONArray().also { a -> list.forEach { a.put(JSONObject().put("title", it.title).put("triggerAt", it.triggerAt).put("done", it.done)) } }) }
        return o.toString(2)
    }

    fun isEncrypted(text: String): Boolean = try {
        JSONObject(text).optString("format") == FORMAT_ENCRYPTED
    } catch (e: JSONException) { false }

    fun decode(text: String, password: CharArray? = null): DecodeResult {
        var plain = text
        try {
            if (isEncrypted(text)) {
                if (password == null || password.isEmpty()) return DecodeResult.NeedsPassword
                plain = decrypt(text, password) ?: return DecodeResult.Error("Wrong password, or the backup file is damaged.")
            }
            val o = JSONObject(plain)
            if (o.optString("format") != FORMAT) return DecodeResult.Error("This file is not a GBZ OS backup.")
            val schema = o.optInt("schemaVersion", -1)
            if (schema < 1) return DecodeResult.Error("The backup has no valid schema version.")
            if (schema > SCHEMA) return DecodeResult.Error("This backup was made by a newer version of GBZ OS (schema $schema). Update the app to restore it.")

            val settings = o.optJSONArray("settings") ?: JSONArray()
            val favs = mutableListOf<BackupFavorite>()
            o.optJSONArray("favorites")?.let { a ->
                if (a.length() > MAX_ITEMS) return DecodeResult.Error("The backup contains too many items.")
                for (i in 0 until a.length()) {
                    val f = a.getJSONObject(i)
                    val pkg = f.getString("packageName")
                    val area = f.getString("area")
                    if (pkg.isBlank() || area !in setOf("home", "dock")) return DecodeResult.Error("The backup contains an invalid favorite entry.")
                    favs += BackupFavorite(pkg, area, f.optInt("position", i))
                }
            }
            val hidden = o.optJSONArray("hidden")?.let { a -> (0 until a.length()).map { a.getString(it) }.filter { it.isNotBlank() } } ?: emptyList()
            val folders = mutableListOf<BackupFolder>()
            o.optJSONArray("folders")?.let { a ->
                for (i in 0 until minOf(a.length(), MAX_ITEMS)) {
                    val f = a.getJSONObject(i)
                    val apps = f.optJSONArray("apps")?.let { x -> (0 until x.length()).map { x.getString(it) } } ?: emptyList()
                    folders += BackupFolder(f.getString("name"), apps)
                }
            }
            val notes = o.optJSONArray("notes")?.let { a ->
                if (a.length() > MAX_ITEMS) return DecodeResult.Error("The backup contains too many notes.")
                (0 until a.length()).map {
                    val n = a.getJSONObject(it)
                    BackupNote(n.optString("title"), n.optString("body"), n.optBoolean("pinned", false), n.optLong("updatedAt", 0L))
                }
            }
            val reminders = o.optJSONArray("reminders")?.let { a ->
                if (a.length() > MAX_ITEMS) return DecodeResult.Error("The backup contains too many reminders.")
                (0 until a.length()).map {
                    val r = a.getJSONObject(it)
                    BackupReminder(r.getString("title"), r.getLong("triggerAt"), r.optBoolean("done", false))
                }
            }
            val payload = BackupPayload(settings, favs, hidden, folders, notes, reminders, o.optLong("createdAt", 0L), o.optString("appVersion"))
            return DecodeResult.Ok(
                payload,
                BackupPreview(schema, payload.createdAt, payload.appVersion, settings.length(), favs.size, hidden.size, folders.size, notes?.size, reminders?.size),
            )
        } catch (e: JSONException) {
            return DecodeResult.Error("The backup file is damaged or incomplete.")
        } catch (e: Exception) {
            return DecodeResult.Error("The backup could not be read.")
        }
    }

    fun encrypt(plain: String, password: CharArray): String {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, ITERATIONS), GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JSONObject()
            .put("format", FORMAT_ENCRYPTED).put("schemaVersion", SCHEMA)
            .put("kdf", "PBKDF2WithHmacSHA256").put("iterations", ITERATIONS)
            .put("salt", b64.encodeToString(salt)).put("iv", b64.encodeToString(iv)).put("data", b64.encodeToString(enc))
            .toString()
    }

    /** Returns null on wrong password / tampering (GCM authentication failure). */
    fun decrypt(text: String, password: CharArray): String? = try {
        val o = JSONObject(text)
        val d = Base64.getDecoder()
        val iterations = o.getInt("iterations").also { require(it in 10_000..2_000_000) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, d.decode(o.getString("salt")), iterations), GCMParameterSpec(128, d.decode(o.getString("iv"))))
        String(cipher.doFinal(d.decode(o.getString("data"))), Charsets.UTF_8)
    } catch (e: GeneralSecurityException) {
        null
    } catch (e: Exception) {
        null
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }
}

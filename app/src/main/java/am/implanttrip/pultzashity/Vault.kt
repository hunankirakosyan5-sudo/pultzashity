package am.implanttrip.pultzashity

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class Note(val title: String, val text: String)

/** Зашифрованное хранилище заметок: пароль -> PBKDF2 -> AES-GCM. Файл лежит только в памяти приложения. */
object Vault {
    private const val FILE = "vault.bin"

    fun exists(ctx: Context): Boolean = File(ctx.filesDir, FILE).exists()

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, 120_000, 256)
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(f.generateSecret(spec).encoded, "AES")
    }

    /** Список заметок или null, если пароль неверный. */
    fun open(ctx: Context, password: CharArray): List<Note>? {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return emptyList()
        val data = f.readBytes()
        if (data.size < 29) return null
        val salt = data.copyOfRange(0, 16)
        val iv = data.copyOfRange(16, 28)
        val ct = data.copyOfRange(28, data.size)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
            parse(String(c.doFinal(ct), Charsets.UTF_8))
        } catch (e: Exception) {
            null
        }
    }

    fun save(ctx: Context, password: CharArray, notes: List<Note>) {
        val rnd = SecureRandom()
        val salt = ByteArray(16)
        val iv = ByteArray(12)
        rnd.nextBytes(salt)
        rnd.nextBytes(iv)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val ct = c.doFinal(serialize(notes).toByteArray(Charsets.UTF_8))
        File(ctx.filesDir, FILE).writeBytes(salt + iv + ct)
    }

    private fun serialize(notes: List<Note>): String {
        val arr = JSONArray()
        for (n in notes) {
            arr.put(JSONObject().put("t", n.title).put("x", n.text))
        }
        return arr.toString()
    }

    private fun parse(json: String): List<Note> {
        val arr = JSONArray(json)
        val out = ArrayList<Note>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Note(o.optString("t"), o.optString("x")))
        }
        return out
    }
}

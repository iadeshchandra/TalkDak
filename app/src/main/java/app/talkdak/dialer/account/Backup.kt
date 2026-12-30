package app.talkdak.dialer.account

import app.talkdak.dialer.core.SipAccountConfig
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Encrypted backup: PBKDF2-HMAC-SHA256 -> AES-256-GCM.
 *  Format: TALKDak2.<b64 salt>.<b64 iv>.<b64 ciphertext> (600k iterations,
 *  OWASP 2023). Legacy TALKDak1 (150k) still decrypts; new backups are v2.
 *  Plaintext inside the envelope is JSON with account passwords, that is
 *  the point of a backup, so the envelope password is the only key and
 *  the UI says so plainly. Pure JVM crypto: unit-tested roundtrip. */
object BackupCrypto {
    private const val PREFIX = "TALKDak2"
    private const val LEGACY_PREFIX = "TALKDak1"
    private const val ITERATIONS = 600_000
    private const val LEGACY_ITERATIONS = 150_000

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(plain: String, password: String): String {
        require(password.length >= 8) { "backup password too short" }
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password.toCharArray(), salt, ITERATIONS),
            GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val enc = Base64.getEncoder()
        return listOf(PREFIX, enc.encodeToString(salt), enc.encodeToString(iv),
            enc.encodeToString(ct)).joinToString(".")
    }

    /** null on wrong password / corrupt file, never partial data. */
    fun decrypt(envelope: String, password: String): String? = runCatching {
        val parts = envelope.trim().split(".")
        require(parts.size == 4 && (parts[0] == PREFIX || parts[0] == LEGACY_PREFIX))
        val iterations = if (parts[0] == PREFIX) ITERATIONS else LEGACY_ITERATIONS
        val dec = Base64.getDecoder()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,
            key(password.toCharArray(), dec.decode(parts[1]), iterations),
            GCMParameterSpec(128, dec.decode(parts[2])))
        String(cipher.doFinal(dec.decode(parts[3])), Charsets.UTF_8)
    }.getOrNull()
}

data class BackupData(
    val accounts: List<SipAccountConfig>,
    val selectedId: String?,
    val routeMemory: Map<String, String>,
    val language: String,
    val elderMode: Boolean,
)

object BackupJson {
    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("selected_id", data.selectedId ?: JSONObject.NULL)
        root.put("language", data.language)
        root.put("elder_mode", data.elderMode)
        root.put("route_memory", JSONObject(data.routeMemory))
        val arr = JSONArray()
        data.accounts.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id); put("provider_id", c.providerId)
                put("provider_name", c.providerName); put("username", c.username)
                put("password", c.password)
                put("domain", c.domain); put("server", c.server)
                put("port", c.port ?: JSONObject.NULL); put("transport", c.transport)
                put("recharge_url", c.rechargeUrl ?: JSONObject.NULL)
            })
        }
        root.put("accounts", arr)
        return root.toString()
    }

    fun decode(json: String): BackupData? = runCatching {
        val root = JSONObject(json)
        val arr = root.optJSONArray("accounts") ?: JSONArray()
        val accounts = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SipAccountConfig(
                id = o.optString("id"), providerId = o.optString("provider_id"),
                providerName = o.optString("provider_name"),
                username = o.optString("username"), password = o.optString("password"),
                domain = o.optString("domain"), server = o.optString("server"),
                port = if (o.isNull("port")) null else o.optInt("port").takeIf { it > 0 },
                transport = o.optString("transport", "udp"),
                rechargeUrl = if (o.isNull("recharge_url")) null
                    else o.optString("recharge_url").takeIf { it.startsWith("https://") },
            )
        }.filter { it.id.isNotBlank() && it.username.isNotBlank() }
        val rm = root.optJSONObject("route_memory")
        val routes = mutableMapOf<String, String>()
        rm?.keys()?.forEach { k -> routes[k] = rm.optString(k) }
        BackupData(
            accounts = accounts,
            selectedId = if (root.isNull("selected_id")) null
                else root.optString("selected_id").takeIf { it.isNotBlank() },
            routeMemory = routes,
            language = root.optString("language", "en"),
            elderMode = root.optBoolean("elder_mode", false),
        )
    }.getOrNull()
}

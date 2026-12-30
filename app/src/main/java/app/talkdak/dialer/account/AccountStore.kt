package app.talkdak.dialer.account

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import app.talkdak.dialer.core.SipAccountConfig
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Android Keystore AES-256-GCM. The key never leaves the Keystore;
 *  only IV+ciphertext (Base64) is stored. No plaintext password at rest. */
object KeystoreCrypto {
    private const val ALIAS = "talkdak_account_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String? = runCatching {
        val (ivB64, ctB64) = stored.split(":", limit = 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE, key(),
            GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)),
        )
        String(cipher.doFinal(Base64.decode(ctB64, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()
}

/** JSON shape for one stored account. Password field holds only the
 *  Keystore-encrypted blob. Pure encode/decode, unit-tested. */
object AccountJson {
    fun encode(accounts: List<Pair<SipAccountConfig, String>>): String {
        val arr = JSONArray()
        accounts.forEach { (c, encryptedPassword) ->
            arr.put(JSONObject().apply {
                put("id", c.id); put("provider_id", c.providerId)
                put("provider_name", c.providerName); put("username", c.username)
                put("password_enc", encryptedPassword)
                put("domain", c.domain); put("server", c.server)
                put("port", c.port ?: JSONObject.NULL); put("transport", c.transport)
                put("recharge_url", c.rechargeUrl ?: JSONObject.NULL)
            })
        }
        return arr.toString()
    }

    /** Returns configs with password still encrypted in [SipAccountConfig.password];
     *  caller decrypts via KeystoreCrypto. Keeps this layer pure/testable. */
    fun decode(json: String): List<SipAccountConfig> {
        if (json.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SipAccountConfig(
                id = o.optString("id"),
                providerId = o.optString("provider_id"),
                providerName = o.optString("provider_name"),
                username = o.optString("username"),
                password = o.optString("password_enc"),
                domain = o.optString("domain"),
                server = o.optString("server"),
                port = if (o.isNull("port")) null else o.optInt("port").takeIf { it > 0 },
                transport = o.optString("transport", "udp"),
                rechargeUrl = if (o.isNull("recharge_url")) null
                    else o.optString("recharge_url").takeIf { it.isNotBlank() },
            )
        }.filter { it.id.isNotBlank() && it.username.isNotBlank() }
    }
}

/** Multi-account persistence beside SIM1/SIM2. SharedPreferences holds
 *  only metadata + encrypted password blobs; allowBackup=false in manifest. */
class AccountStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("talkdak_accounts", Context.MODE_PRIVATE)

    fun loadAccounts(): List<SipAccountConfig> =
        AccountJson.decode(prefs.getString(KEY_ACCOUNTS, "") ?: "")
            .map { it.copy(password = KeystoreCrypto.decrypt(it.password) ?: "") }

    fun saveAccounts(accounts: List<SipAccountConfig>) {
        val encoded = AccountJson.encode(
            accounts.map { it to KeystoreCrypto.encrypt(it.password) }
        )
        prefs.edit().putString(KEY_ACCOUNTS, encoded).apply()
    }

    fun upsert(account: SipAccountConfig) {
        val all = loadAccounts().filter { it.id != account.id } + account
        saveAccounts(all)
        if (selectedId() == null) setSelectedId(account.id)
    }

    fun delete(accountId: String) {
        saveAccounts(loadAccounts().filter { it.id != accountId })
        if (selectedId() == accountId) {
            setSelectedId(loadAccounts().firstOrNull()?.id)
        }
    }

    fun selectedId(): String? = prefs.getString(KEY_SELECTED, null)
    fun setSelectedId(id: String?) {
        prefs.edit().apply {
            if (id == null) remove(KEY_SELECTED) else putString(KEY_SELECTED, id)
        }.apply()
    }

    companion object {
        private const val KEY_ACCOUNTS = "accounts_json"
        private const val KEY_SELECTED = "selected_account_id"
    }
}

data class CallLogEntry(
    val atMs: Long,
    val remoteNumber: String,
    val accountLabel: String,
    val incoming: Boolean,
    val status: String, // answered | missed | declined | failed | outgoing
    val durationSec: Int,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val callbackAtMs: Long = 0L,
)

/** Own SIP call log only, no READ_CALL_LOG permission, ever. */
class CallLogStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("talkdak_calllog", Context.MODE_PRIVATE)

    fun load(): List<CallLogEntry> {
        val json = prefs.getString(KEY, "") ?: ""
        if (json.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            CallLogEntry(
                atMs = o.optLong("at"), remoteNumber = o.optString("number"),
                accountLabel = o.optString("account"), incoming = o.optBoolean("incoming"),
                status = o.optString("status"), durationSec = o.optInt("duration"),
                note = o.optString("note"),
                tags = o.optJSONArray("tags")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList(),
                callbackAtMs = o.optLong("callbackAt"),
            )
        }.sortedByDescending { it.atMs }
    }

    fun add(entry: CallLogEntry) = saveAll((listOf(entry) + load()).take(200))

    /** Edit note/tags/callback of one entry (matched by timestamp+number). */
    fun update(entry: CallLogEntry) = saveAll(load().map {
        if (it.atMs == entry.atMs && it.remoteNumber == entry.remoteNumber) entry else it
    })

    private fun saveAll(all: List<CallLogEntry>) {
        val arr = JSONArray()
        all.forEach { e ->
            arr.put(JSONObject().apply {
                put("at", e.atMs); put("number", e.remoteNumber)
                put("account", e.accountLabel); put("incoming", e.incoming)
                put("status", e.status); put("duration", e.durationSec)
                put("note", e.note); put("callbackAt", e.callbackAtMs)
                put("tags", JSONArray(e.tags))
            })
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object { private const val KEY = "entries_json" }
}

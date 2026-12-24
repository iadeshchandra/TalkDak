package app.talkdak.dialer.contacts

import android.content.Context
import android.provider.ContactsContract

data class ContactEntry(val name: String, val number: String)

/** Optional contacts: core dialer works without READ_CONTACTS.
 *  Only called after the user grants the permission in-app. */
object ContactsRepository {
    fun load(context: Context): List<ContactEntry> = runCatching {
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val out = mutableListOf<ContactEntry>()
        context.contentResolver.query(uri, projection, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")?.use { c ->
            val nameIdx = c.getColumnIndex(projection[0])
            val numIdx = c.getColumnIndex(projection[1])
            while (c.moveToNext()) {
                val name = c.getString(nameIdx)?.trim().orEmpty()
                val number = c.getString(numIdx)?.trim().orEmpty()
                if (number.isNotBlank()) out += ContactEntry(name.ifBlank { number }, number)
            }
        }
        out.distinctBy { it.number.filter { ch -> ch.isDigit() } }
    }.getOrDefault(emptyList())

    fun search(all: List<ContactEntry>, query: String): List<ContactEntry> {
        if (query.isBlank()) return all
        val q = query.lowercase()
        val digits = query.filter { it.isDigit() }
        return all.filter {
            it.name.lowercase().contains(q) ||
                (digits.isNotEmpty() && it.number.filter { c -> c.isDigit() }.contains(digits))
        }
    }
}

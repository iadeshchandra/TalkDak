package app.talkdak.dialer.core

/** Pure mapping from raw SIP/SDK messages to plain English first, Bangla second.
 *  Never show a raw SIP code alone. Unit-tested (MessagesTest). */
object PlainMessages {

    fun registrationFailed(raw: String): String {
        val m = raw.lowercase()
        return when {
            "401" in m || "403" in m || "unauthorized" in m || "forbidden" in m ||
                "authentication" in m ->
                "Password or number is wrong. Check and try again. / পাসওয়ার্ড বা নম্বর ভুল। যাচাই করে আবার চেষ্টা করুন।"
            "408" in m || "timeout" in m || "timed out" in m ->
                "Server is not answering. Check internet, or the server/port may be wrong. / সার্ভার সাড়া দিচ্ছে না। ইন্টারনেট দেখুন, অথবা সার্ভার/পোর্ট ভুল হতে পারে।"
            "404" in m || "not found" in m ->
                "This number was not found on the provider. / এই নম্বরটি প্রোভাইডারে পাওয়া যায়নি।"
            "503" in m || "service unavailable" in m ->
                "Provider server is busy or down. Try again in a few minutes. / প্রোভাইডারের সার্ভার ব্যস্ত বা বন্ধ। কয়েক মিনিট পর চেষ্টা করুন।"
            "dns" in m || "resolve" in m || "unknown host" in m ->
                "Server address could not be found. Check the server name. / সার্ভারের ঠিকানা পাওয়া যায়নি। সার্ভারের নাম যাচাই করুন।"
            "tls" in m || "certificate" in m || "ssl" in m ->
                "Secure connection failed. The provider may not support TLS on this port. / নিরাপদ সংযোগ ব্যর্থ। এই পোর্টে প্রোভাইডার TLS সমর্থন নাও করতে পারে।"
            else ->
                "Could not connect. Check number, password and internet. / সংযোগ করা যায়নি। নম্বর, পাসওয়ার্ড ও ইন্টারনেট যাচাই করুন।"
        }
    }

    fun registrationOnline(providerName: String): String =
        "Online — $providerName is ready to call. / অনলাইন — $providerName কল করার জন্য প্রস্তুত।"

    fun registering(providerName: String): String =
        "Connecting to $providerName… / $providerName-এ সংযোগ হচ্ছে…"

    fun callFailed(raw: String): String {
        val m = raw.lowercase()
        return when {
            "486" in m || "busy" in m ->
                "Number is busy. / নম্বরটি ব্যস্ত আছে।"
            "404" in m || "not found" in m ->
                "Number not found. / নম্বরটি পাওয়া যায়নি।"
            "403" in m || "forbidden" in m ->
                "Provider refused this call. Balance or permission may be the reason. / প্রোভাইডার কলটি নেয়নি। ব্যালেন্স বা অনুমতি কারণ হতে পারে।"
            "408" in m || "timeout" in m ->
                "No answer from the network. / নেটওয়ার্ক থেকে সাড়া মেলেনি।"
            "603" in m || "decline" in m ->
                "Call was declined. / কলটি প্রত্যাখ্যান করা হয়েছে।"
            else -> "Call failed. Try again. / কল ব্যর্থ হয়েছে। আবার চেষ্টা করুন।"
        }
    }

    fun encryptionLabel(encrypted: Boolean?, cleartextTransport: Boolean): String = when {
        encrypted == true -> "Encrypted call (SRTP) / এনক্রিপ্ট করা কল"
        encrypted == false && cleartextTransport ->
            "Not encrypted — provider uses UDP / এনক্রিপ্ট নয় — প্রোভাইডার UDP ব্যবহার করে"
        encrypted == false -> "Not encrypted / এনক্রিপ্ট নয়"
        else -> "Encryption: checking… / এনক্রিপশন: যাচাই হচ্ছে…"
    }
}

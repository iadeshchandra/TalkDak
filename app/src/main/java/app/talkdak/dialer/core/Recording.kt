package app.talkdak.dialer.core

/** Consent-first call recording policy (pure, unit-tested).
 *  Recording is OFF by default in Settings. Even when enabled, every call
 *  needs explicit per-call confirmation that BOTH sides agreed — the UI
 *  shows the legal notice before start, and a red REC indicator while on.
 *  Files stay in app-private storage on this phone only; TalkDak has no
 *  server to upload to. Laws differ by country: user responsibility. */
object RecordingPolicy {
    fun canStart(enabledInSettings: Boolean, bothSidesConsented: Boolean,
                 phase: CallPhase, alreadyRecording: Boolean): Boolean =
        enabledInSettings && bothSidesConsented && !alreadyRecording &&
            phase == CallPhase.CONNECTED

    /** talkdak-20261228-193045-09649xxxx.wav — digits only from number. */
    fun fileName(epochMs: Long, remoteNumber: String): String {
        val digits = remoteNumber.filter { it.isDigit() }.takeLast(15)
            .ifBlank { "unknown" }
        return "talkdak-$epochMs-$digits.wav"
    }

    const val NOTICE_EN =
        "Recording is off unless you start it. Tell the other person first " +
        "and only record if you both agree. Laws differ by country — " +
        "recording without consent may be illegal. The file stays only " +
        "on this phone."
    const val NOTICE_BN =
        "আপনি শুরু না করলে রেকর্ডিং বন্ধ থাকে। আগে অপরজনকে জানান এবং " +
        "দুজনেই রাজি হলেই রেকর্ড করুন। দেশভেদে আইন আলাদা — অনুমতি ছাড়া " +
        "রেকর্ড করা বেআইনি হতে পারে। ফাইল শুধু এই ফোনেই থাকে।"
}

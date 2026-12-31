package app.talkdak.dialer.core

/** Incoming-ring reliability rules, pure and testable. No credential
 *  custody, no push server: the phone itself stays registered honestly
 *  (foreground service + re-register on network change), and Diagnostics
 *  names every OS switch that can still silence a ring. */
object RingReliability {
    /** Network callbacks fire in bursts (Wi-Fi to mobile handover);
     *  one re-register per window is enough and provider-friendly. */
    const val REFRESH_DEBOUNCE_MS = 8_000L

    fun shouldRefresh(lastRefreshMs: Long, nowMs: Long): Boolean =
        lastRefreshMs <= 0L || nowMs - lastRefreshMs >= REFRESH_DEBOUNCE_MS

    /** Backoff if a refresh still fails: 30s, 1m, 2m, 5m cap. Never a
     *  tight loop against the provider (account-lock risk). */
    fun retryDelayMs(attempt: Int): Long = when {
        attempt <= 0 -> 30_000L
        attempt == 1 -> 60_000L
        attempt == 2 -> 120_000L
        else -> 300_000L
    }

    enum class Issue {
        NO_ACCOUNT, NOT_ONLINE, NOTIFICATIONS_OFF, FULL_SCREEN_OFF,
        BATTERY_RESTRICTED, NO_NETWORK
    }

    /** Every switch that can stop a screen-off ring, in fix order.
     *  Empty list = ring path is as ready as this phone allows. */
    fun issues(
        hasAccount: Boolean,
        anyOnline: Boolean,
        notificationsAllowed: Boolean,
        fullScreenAllowed: Boolean,
        batteryExempt: Boolean,
        networkOnline: Boolean,
    ): List<Issue> {
        val out = mutableListOf<Issue>()
        if (!hasAccount) out += Issue.NO_ACCOUNT
        else if (!anyOnline) out += Issue.NOT_ONLINE
        if (!networkOnline) out += Issue.NO_NETWORK
        if (!notificationsAllowed) out += Issue.NOTIFICATIONS_OFF
        if (!fullScreenAllowed) out += Issue.FULL_SCREEN_OFF
        if (!batteryExempt) out += Issue.BATTERY_RESTRICTED
        return out
    }
}

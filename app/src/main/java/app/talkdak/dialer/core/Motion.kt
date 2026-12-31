package app.talkdak.dialer.core

/** Premium micro-transitions, floor-proof. Motion is a policy, not scattered
 *  constants: mid/high phones get the full feel, 2GB/elder/reduced-motion
 *  phones get calm fades or stillness. Nothing here needs a server. */

enum class MotionMode {
    AUTO, FULL, REDUCED, OFF;
    fun labelEn(): String = when (this) {
        AUTO -> "Auto"; FULL -> "Full"; REDUCED -> "Reduced"; OFF -> "Off"
    }
    fun labelBn(): String = when (this) {
        AUTO -> "অটো"; FULL -> "পুরো"; REDUCED -> "কম"; OFF -> "বন্ধ"
    }
    companion object {
        fun fromStorage(v: String?): MotionMode =
            entries.firstOrNull { it.name == v } ?: AUTO
    }
}

enum class MotionTier { FULL, REDUCED, OFF }

data class MotionPolicy(
    val tier: MotionTier,
    /** Screen/tab transition length. 0 = instant swap. */
    val screenMs: Int,
    val fadeMs: Int,
    /** Press feedback scale target (1f = no scale). */
    val pressScale: Float,
    val pressMs: Int,
    /** Per-item list entrance stagger; 0 = items appear together. */
    val staggerMs: Int,
    /** Looping animations (pulse rings, call backdrop). Full tier only. */
    val infiniteAllowed: Boolean,
    /** Horizontal slide as a fraction of width (direction-aware tabs). */
    val slideFraction: Float,
) {
    val enabled: Boolean get() = tier != MotionTier.OFF
    companion object {
        val FULL = MotionPolicy(MotionTier.FULL, screenMs = 260, fadeMs = 200,
            pressScale = 0.92f, pressMs = 120, staggerMs = 35,
            infiniteAllowed = true, slideFraction = 0.08f)
        val REDUCED = MotionPolicy(MotionTier.REDUCED, screenMs = 140, fadeMs = 140,
            pressScale = 0.97f, pressMs = 90, staggerMs = 0,
            infiniteAllowed = false, slideFraction = 0f)
        val OFF = MotionPolicy(MotionTier.OFF, screenMs = 0, fadeMs = 0,
            pressScale = 1f, pressMs = 0, staggerMs = 0,
            infiniteAllowed = false, slideFraction = 0f)
    }
}

object MotionPolicyResolver {
    /**
     * Precedence, most protective first:
     * 1. System animator scale 0 (user turned animations off in Android
     *    settings / reduced motion) always wins, even over Full.
     * 2. User Off wins. 3. Elder mode is calm: Reduced at most.
     * 4. Floor hardware (low-RAM flag or <=2GB) and battery saver cap at
     *    Reduced even if the user picked Full, so the dialer never janks
     *    or drains on the phones that need it most.
     * 5. Otherwise the user's mode; Auto = Full on capable phones.
     */
    fun resolve(
        mode: MotionMode,
        elder: Boolean,
        animatorDurationScale: Float,
        lowRamDevice: Boolean,
        totalRamMb: Long,
        powerSaveMode: Boolean,
    ): MotionPolicy {
        if (animatorDurationScale == 0f) return MotionPolicy.OFF
        if (mode == MotionMode.OFF) return MotionPolicy.OFF
        if (elder) return MotionPolicy.REDUCED
        val floor = lowRamDevice || (totalRamMb in 1..2048) || powerSaveMode
        if (floor) return MotionPolicy.REDUCED
        return when (mode) {
            MotionMode.FULL, MotionMode.AUTO -> MotionPolicy.FULL
            MotionMode.REDUCED -> MotionPolicy.REDUCED
            MotionMode.OFF -> MotionPolicy.OFF
        }
    }
}

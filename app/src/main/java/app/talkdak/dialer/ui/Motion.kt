package app.talkdak.dialer.ui

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import app.talkdak.dialer.core.MotionMode
import app.talkdak.dialer.core.MotionPolicy
import app.talkdak.dialer.core.MotionPolicyResolver
import app.talkdak.dialer.core.MotionTier

/** Active motion policy for the whole tree. Default Reduced: a screen
 *  composed outside the provider (preview, dialog) stays calm. */
val LocalMotionPolicy = staticCompositionLocalOf { MotionPolicy.REDUCED }

/** Resolve the policy from the user's mode + this phone's reality:
 *  system reduced-motion, elder mode, low-RAM/2GB floor, battery saver. */
@Composable
fun rememberMotionPolicy(mode: MotionMode, elder: Boolean): MotionPolicy {
    val context = LocalContext.current
    return remember(mode, elder) {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mem) }
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        MotionPolicyResolver.resolve(
            mode = mode,
            elder = elder,
            animatorDurationScale = scale,
            lowRamDevice = am?.isLowRamDevice == true,
            totalRamMb = if (mem.totalMem > 0) mem.totalMem / (1024 * 1024) else 0L,
            powerSaveMode = context.getSystemService(PowerManager::class.java)
                ?.isPowerSaveMode == true,
        )
    }
}

/** List-item entrance: full tier fades + rises with a short stagger
 *  (first 9 items only, so long lists never crawl), reduced fades in
 *  place, off shows instantly. Alpha/translation only: cheap on floor. */
@Composable
fun Modifier.itemEntrance(index: Int): Modifier {
    val policy = LocalMotionPolicy.current
    if (policy.tier == MotionTier.OFF) return this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val delay = if (policy.tier == MotionTier.FULL)
        policy.staggerMs * index.coerceIn(0, 8) else 0
    val alpha by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(policy.fadeMs, delayMillis = delay), label = "itemAlpha")
    val rise by animateFloatAsState(
        if (shown) 0f else 1f,
        tween(policy.screenMs, delayMillis = delay), label = "itemRise")
    return this.graphicsLayer {
        this.alpha = alpha
        translationY = if (policy.tier == MotionTier.FULL) rise * 36f else 0f
    }
}

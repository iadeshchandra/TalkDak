package app.talkdak.dialer.telecom

import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.VideoProfile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talkdak.dialer.ui.*
import kotlinx.coroutines.delay

/** SIM in-call UI: answer/decline/mute/speaker+Bluetooth route/hold/DTMF/
 *  hangup. Shown over lock screen; finishing when call ends. */
class SimCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        setContent { TalkDakTheme { SimCallScreen { finish() } } }
    }
}

@Composable
private fun SimCallScreen(onDone: () -> Unit) {
    var snap by remember { mutableStateOf(SimCallStore.snapshot) }
    var showKeypad by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    DisposableEffect(Unit) {
        val l: (SimCallSnapshot?) -> Unit = { snap = it }
        SimCallStore.addListener(l)
        onDispose { SimCallStore.removeListener(l) }
    }
    LaunchedEffect(snap?.state) {
        if (snap == null || snap?.phase == SimCallLogic.Phase.DISCONNECTED) {
            delay(900); onDone()
        }
    }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }

    val s = snap
    Surface(Modifier.fillMaxSize(), color = Navy950) {
        Column(Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
                Text("SIM call / সিম কল", color = Ink50, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            Spacer(Modifier.height(20.dp))
            AvatarInitial(s?.number?.ifBlank { "?" } ?: "?", 96.dp, ring = true)
            Spacer(Modifier.height(12.dp))
            Text(s?.number?.ifBlank { "Unknown / অজানা" } ?: "Call ended / কল শেষ",
                fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Ink50,
                textAlign = TextAlign.Center)
            Text(when (s?.phase) {
                SimCallLogic.Phase.RINGING -> "Incoming call / ইনকামিং কল"
                SimCallLogic.Phase.DIALING -> "Calling… / কল হচ্ছে…"
                SimCallLogic.Phase.CONNECTING -> "Connecting… / যুক্ত হচ্ছে…"
                SimCallLogic.Phase.ACTIVE -> "Connected / সংযুক্ত"
                SimCallLogic.Phase.HOLDING -> "On hold / হোল্ডে আছে"
                else -> "Call ended / কল শেষ"
            }, color = Ink400, fontSize = 17.sp)
            if (s != null && s.connectTimeMs > 0 && s.phase == SimCallLogic.Phase.ACTIVE) {
                val sec = ((now - s.connectTimeMs) / 1000).toInt().coerceAtLeast(0)
                Text("%d:%02d".format(sec / 60, sec % 60), color = Ink400, fontSize = 18.sp)
            }
            Spacer(Modifier.height(22.dp))

            if (s != null && SimCallLogic.canAnswer(s.state)) {
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(onClick = { SimCallStore.call?.reject(false, null) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
                            modifier = Modifier.size(88.dp)
                                .semantics { contentDescription = "Decline SIM call" }) {
                            Text("✕", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Decline / কাটুন", color = Ink400)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(onClick = {
                                SimCallStore.call?.answer(VideoProfile.STATE_AUDIO_ONLY)
                            }, shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
                            modifier = Modifier.size(88.dp)
                                .semantics { contentDescription = "Answer SIM call" }) {
                            Text("☎", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Answer / ধরুন", color = Ink400)
                    }
                }
                Spacer(Modifier.height(36.dp))
            } else if (s != null) {
                Button(onClick = { showRoutes = true }, shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Ink50),
                    modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Text("Audio: ${SimCallLogic.routeLabel(s.audioRoute)}  ▾", fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = s.muted,
                        onClick = { SimCallStore.service?.setMuted(!s.muted) },
                        label = { Text(if (s.muted) "Unmute" else "Mute / শব্দ বন্ধ") },
                        modifier = Modifier.height(52.dp))
                    FilterChip(selected = s.audioRoute == CallAudioState.ROUTE_SPEAKER,
                        onClick = {
                            SimCallStore.service?.setAudioRoute(
                                if (s.audioRoute == CallAudioState.ROUTE_SPEAKER)
                                    CallAudioState.ROUTE_EARPIECE
                                else CallAudioState.ROUTE_SPEAKER)
                        },
                        label = { Text("Speaker / স্পিকার") }, modifier = Modifier.height(52.dp))
                    FilterChip(selected = showKeypad, onClick = { showKeypad = !showKeypad },
                        label = { Text("Keypad") }, modifier = Modifier.height(52.dp))
                }
                if (SimCallLogic.canHold(s.capabilities)) {
                    FilterChip(selected = s.phase == SimCallLogic.Phase.HOLDING,
                        onClick = {
                            if (s.phase == SimCallLogic.Phase.HOLDING) SimCallStore.call?.unhold()
                            else SimCallStore.call?.hold()
                        },
                        label = { Text(if (s.phase == SimCallLogic.Phase.HOLDING)
                            "Resume / আবার" else "Hold / হোল্ড") },
                        modifier = Modifier.height(52.dp))
                }
                if (showKeypad) {
                    Spacer(Modifier.height(12.dp))
                    listOf("123", "456", "789", "*0#").forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { k ->
                                Surface(onClick = {
                                        SimCallStore.call?.playDtmfTone(k)
                                        SimCallStore.call?.stopDtmfTone()
                                    }, shape = CircleShape, color = Navy800,
                                    modifier = Modifier.size(60.dp)) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(k.toString(), fontSize = 23.sp,
                                            fontWeight = FontWeight.Bold, color = Ink50)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { SimCallStore.call?.disconnect() },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
                    modifier = Modifier.fillMaxWidth().height(68.dp)) {
                    Text("End call / কল শেষ করুন", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (showRoutes && s != null) {
        AlertDialog(onDismissRequest = { showRoutes = false },
            title = { Text("Audio route / শব্দ কোথায় যাবে") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(CallAudioState.ROUTE_BLUETOOTH, CallAudioState.ROUTE_WIRED_HEADSET,
                        CallAudioState.ROUTE_EARPIECE, CallAudioState.ROUTE_SPEAKER)
                        .filter { s.supportedRoutes and it != 0 }
                        .forEach { route ->
                            Button(onClick = {
                                    SimCallStore.service?.setAudioRoute(route); showRoutes = false
                                }, shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (route == s.audioRoute) Emerald600 else Navy800,
                                    contentColor = Ink50),
                                modifier = Modifier.fillMaxWidth().height(58.dp)) {
                                Text(SimCallLogic.routeLabel(route) +
                                    if (route == s.audioRoute) "  ✓" else "", fontSize = 17.sp)
                            }
                        }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showRoutes = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close / বন্ধ") } })
    }
}

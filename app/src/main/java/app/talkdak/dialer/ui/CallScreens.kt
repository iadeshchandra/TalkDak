package app.talkdak.dialer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talkdak.dialer.account.CallLogEntry
import app.talkdak.dialer.core.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** In-call screen: account identity always, Bluetooth by name (P0),
 *  mute/hold/keypad/hangup, honest encryption state. */
@Composable
fun InCallScreen(
    state: CallUiState,
    cleartextTransport: Boolean,
    routes: List<AudioRoute>,
    onRefreshRoutes: () -> Unit,
    onPickRoute: (String) -> Unit,
    onMute: (Boolean) -> Unit,
    onHold: (Boolean) -> Unit,
    onDtmf: (Char) -> Unit,
    onHangUp: () -> Unit,
) {
    var showKeypad by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    LaunchedEffect(state.phase) { onRefreshRoutes() }

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        // Account identity: which provider+number this call belongs to.
        Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
            Text(state.accountLabel, color = Ink50,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(state.remoteNumber, fontSize = 40.sp, fontWeight = FontWeight.Bold,
            color = Ink50, textAlign = TextAlign.Center)
        Text(state.plainMessage, color = Ink400, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            PlainMessages.encryptionLabel(state.encrypted, cleartextTransport),
            color = if (state.encrypted == true) Emerald400 else Amber400,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(24.dp))

        val currentRoute = routes.firstOrNull { it.isCurrent }
        Button(
            onClick = { onRefreshRoutes(); showRoutes = !showRoutes },
            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50),
            modifier = Modifier.fillMaxWidth().height(60.dp),
        ) {
            Text("🎧 ${currentRoute?.displayName ?: "Audio / অডিও"} ▾", fontSize = 18.sp)
        }
        if (showRoutes) {
            routes.forEach { route ->
                Button(
                    onClick = { onPickRoute(route.id); showRoutes = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (route.isCurrent) Emerald600 else Navy800,
                        contentColor = Ink50,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(56.dp),
                ) {
                    Text(
                        (when (route.kind) {
                            AudioRouteKind.BLUETOOTH -> "Bluetooth · "
                            AudioRouteKind.SPEAKER -> "Speaker / স্পিকার · "
                            AudioRouteKind.EARPIECE -> "Earpiece / কান · "
                            AudioRouteKind.WIRED -> "Wired / তার · "
                            AudioRouteKind.OTHER -> ""
                        }) + route.displayName,
                        fontSize = 17.sp,
                    )
                }
            }
            if (routes.none { it.kind == AudioRouteKind.BLUETOOTH }) {
                Text("No Bluetooth headset connected. / কোনো ব্লুটুথ হেডসেট সংযুক্ত নেই।",
                    color = Amber400, modifier = Modifier.padding(top = 8.dp))
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(selected = state.muted, onClick = { onMute(!state.muted) },
                label = { Text(if (state.muted) "Unmute / শব্দ চালু" else "Mute / শব্দ বন্ধ") })
            FilterChip(selected = state.held, onClick = { onHold(!state.held) },
                label = { Text(if (state.held) "Resume / আবার" else "Hold / হোল্ড") })
            FilterChip(selected = showKeypad, onClick = { showKeypad = !showKeypad },
                label = { Text("Keypad / কিপ্যাড") })
        }

        if (showKeypad) {
            Spacer(Modifier.height(16.dp))
            listOf("123", "456", "789", "*0#").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { k ->
                        Button(
                            onClick = { onDtmf(k) }, shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Navy800, contentColor = Ink50),
                            modifier = Modifier.size(64.dp),
                        ) { Text(k.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = onHangUp, shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
            modifier = Modifier.fillMaxWidth().height(68.dp),
        ) { Text("End call / কল শেষ করুন", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Incoming screen: caller + account identity, big answer/decline. */
@Composable
fun IncomingCallScreen(
    state: CallUiState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
            Text(state.accountLabel, color = Ink50,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Incoming call / ইনকামিং কল", color = Emerald400, fontSize = 20.sp)
        Text(state.remoteNumber, fontSize = 44.sp, fontWeight = FontWeight.Bold,
            color = Ink50, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Button(
                onClick = onDecline, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
                modifier = Modifier.size(84.dp),
            ) { Text("✕", fontSize = 30.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = onAnswer, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950),
                modifier = Modifier.size(84.dp),
            ) { Text("📞", fontSize = 30.sp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("Decline / কাটুন", color = Ink400)
            Text("Answer / ধরুন", color = Ink400)
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** Own SIP call log with account identity on every row. */
@Composable
fun CallLogScreen(entries: List<CallLogEntry>, onBack: () -> Unit, onCallBack: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back / পেছনে") }
            Text("Call log / কল লগ", fontSize = 24.sp,
                fontWeight = FontWeight.Bold, color = Ink50)
        }
        if (entries.isEmpty()) {
            Text("No calls yet. / এখনো কোনো কল নেই।", color = Ink400,
                modifier = Modifier.padding(top = 24.dp))
        }
        val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
        LazyColumn {
            items(entries) { e ->
                Button(
                    onClick = { onCallBack(e.remoteNumber) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Navy800, contentColor = Ink50),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            (if (e.incoming) "↓ " else "↑ ") + e.remoteNumber,
                            fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${e.accountLabel} · ${e.status}" +
                                (if (e.durationSec > 0) " · ${e.durationSec}s" else "") +
                                " · ${fmt.format(Date(e.atMs))}",
                            color = Ink400, fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

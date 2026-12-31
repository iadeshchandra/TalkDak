package app.talkdak.dialer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talkdak.dialer.account.CallLogEntry
import app.talkdak.dialer.core.*
import app.talkdak.dialer.settings.L
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
private fun CallTimer(state: CallUiState) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.phase) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val sec = when {
        state.durationSec > 0 -> state.durationSec
        state.startedAtMs > 0 -> ((now - state.startedAtMs) / 1000).toInt().coerceAtLeast(0)
        else -> 0
    }
    Text("%d:%02d".format(sec / 60, sec % 60), color = Ink400, fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold)
}

/** In-call: identity, avatar ring, timer, Bluetooth by name, honest encryption. */
@Composable
fun InCallScreen(
    state: CallUiState,
    cleartextTransport: Boolean,
    routes: List<AudioRoute>,
    onRefreshRoutes: () -> Unit,
    onPollRoutes: () -> Unit = onRefreshRoutes,
    onPickRoute: (String) -> Unit,
    onMute: (Boolean) -> Unit,
    onHold: (Boolean) -> Unit,
    onDtmf: (Char) -> Unit,
    onHangUp: () -> Unit,
    onTransfer: (String) -> Boolean = { false },
    onConference: () -> Boolean = { false },
    recordingEnabled: Boolean = false,
    onStartRecording: () -> Boolean = { false },
    onStopRecording: () -> Unit = {},
    callTheme: CallTheme = CallTheme.EMERALD_PULSE,
    elder: Boolean = false,
    callPhotoUri: String = "",
) {
    var showKeypad by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var transferNumber by remember { mutableStateOf("") }
    var actionNotice by remember { mutableStateOf("") }
    var showRecordConsent by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    // Poll while in call so a headset connecting mid-call appears and
    // auto-routes. Poll never re-asks Bluetooth permission.
    LaunchedEffect(state.phase) {
        onRefreshRoutes()
        while (true) { delay(3000); onPollRoutes() }
    }

    CallThemeBackground(callTheme, elder) {
    CallPhotoBackdrop(callPhotoUri)
    Column(Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
            Text(state.accountLabel, color = Ink50, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(18.dp))
        // Connect moment: avatar settles with a spring, status crossfades.
        // Reduced/off policy = plain swap, no spring.
        val policy = LocalMotionPolicy.current
        val avatarScale by animateFloatAsState(
            if (state.phase == CallPhase.CONNECTED) 1f else 0.92f,
            if (policy.enabled) spring(dampingRatio = 0.55f, stiffness = 220f)
            else tween(0), label = "connectScale")
        Box(Modifier.graphicsLayer { scaleX = avatarScale; scaleY = avatarScale }) {
            AvatarInitial(state.remoteNumber, 96.dp, ring = true)
        }
        Spacer(Modifier.height(10.dp))
        Text(state.remoteNumber, fontSize = 40.sp, fontWeight = FontWeight.Bold,
            color = Ink50, textAlign = TextAlign.Center)
        AnimatedContent(targetState = state.plainMessage, label = "phase",
            transitionSpec = {
                (fadeIn(tween(policy.fadeMs)) +
                    slideInVertically(tween(policy.screenMs)) { it / 2 })
                    .togetherWith(fadeOut(tween(policy.fadeMs)))
            }) { msg -> Text(msg, color = Ink400, fontSize = 17.sp) }
        AnimatedVisibility(visible = state.phase == CallPhase.CONNECTED,
            enter = fadeIn(tween(policy.fadeMs)) +
                scaleIn(tween(policy.screenMs), initialScale = 0.8f),
            exit = fadeOut(tween(policy.fadeMs))) {
            StatusPill("✓ Connected / সংযুক্ত", Emerald400)
        }
        CallTimer(state)
        Spacer(Modifier.height(10.dp))
        StatusPill(
            PlainMessages.encryptionLabel(state.encrypted, cleartextTransport),
            if (state.encrypted == true) Emerald400 else Amber400)
        Spacer(Modifier.height(8.dp))
        StatusPill(
            Quality.ratingLabel(state.quality.rating) +
                (if (state.quality.codec.isNotBlank())
                    " · " + state.quality.codec.uppercase() else "") +
                (if (state.quality.lossPercent >= 0)
                    " · loss %.0f%%".format(state.quality.lossPercent) else "") +
                (if (state.quality.jitterMs >= 0)
                    " · jitter %.0fms".format(state.quality.jitterMs) else ""),
            when (state.quality.rating) {
                Quality.Rating.EXCELLENT, Quality.Rating.GOOD -> Emerald400
                Quality.Rating.WEAK -> Amber400
                Quality.Rating.UNKNOWN -> Ink400
            })
        Spacer(Modifier.height(22.dp))

        val currentRoute = routes.firstOrNull { it.isCurrent }
        Button(onClick = { onRefreshRoutes(); showRoutes = true },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Ink50),
            modifier = Modifier.fillMaxWidth().height(64.dp)
                .semantics { contentDescription = "Audio route. Tap to change." }) {
            Text("Audio: ${currentRoute?.displayName ?: "Audio / অডিও"}  ▾", fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = state.muted, onClick = { onMute(!state.muted) },
                label = { Text(if (state.muted) "Unmute / শব্দ চালু" else "Mute / শব্দ বন্ধ") },
                modifier = Modifier.height(52.dp))
            FilterChip(selected = state.held, onClick = { onHold(!state.held) },
                label = { Text(if (state.held) "Resume / আবার" else "Hold / হোল্ড") },
                modifier = Modifier.height(52.dp))
            FilterChip(selected = showKeypad, onClick = { showKeypad = !showKeypad },
                label = { Text("Keypad / কিপ্যাড") }, modifier = Modifier.height(52.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = false, onClick = { showTransfer = true },
                label = { Text("Transfer / পাঠান") }, modifier = Modifier.height(52.dp))
            if (recordingEnabled) FilterChip(selected = state.recording,
                onClick = {
                    if (state.recording) onStopRecording()
                    else showRecordConsent = true
                },
                label = { Text(if (state.recording) "● REC, stop" else "Record / রেকর্ড") },
                modifier = Modifier.height(52.dp))
            FilterChip(selected = false, onClick = {
                    actionNotice = if (onConference()) "Conference started / কনফারেন্স শুরু"
                        else "Conference needs 2 calls / কনফারেন্সে ২টি কল লাগবে"
                },
                label = { Text("Conference / কনফারেন্স") }, modifier = Modifier.height(52.dp))
        }
        if (actionNotice.isNotBlank()) Text(actionNotice, color = Amber400)
        if (showKeypad) {
            Spacer(Modifier.height(14.dp))
            listOf("123", "456", "789", "*0#").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { k ->
                        val source = rememberPressSource()
                        Surface(onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDtmf(k)
                            }, shape = CircleShape, color = Navy800, interactionSource = source,
                            modifier = Modifier.size(64.dp).pressScale(source)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(k.toString(), fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold, color = Ink50)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress); onHangUp()
            }, shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
            modifier = Modifier.fillMaxWidth().height(68.dp)) {
            Text("End call / কল শেষ করুন", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    }

    if (showRecordConsent) {
        AlertDialog(
            onDismissRequest = { showRecordConsent = false },
            title = { Text("Record this call? / কল রেকর্ড করবেন?") },
            text = { Text(RecordingPolicy.NOTICE_EN + "\n\n" + RecordingPolicy.NOTICE_BN,
                color = Ink400) },
            confirmButton = {
                Button(onClick = {
                    showRecordConsent = false
                    actionNotice = if (onStartRecording())
                        "● Recording, both sides agreed / রেকর্ড হচ্ছে"
                        else "Recording could not start / রেকর্ড শুরু হয়নি"
                }) { Text("Both agreed, start / দুজনেই রাজি") }
            },
            dismissButton = {
                TextButton(onClick = { showRecordConsent = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel / বাতিল") }
            },
        )
    }
    if (showTransfer) {
        AlertDialog(
            onDismissRequest = { showTransfer = false },
            title = { Text("Transfer call / কল পাঠান") },
            text = {
                Column {
                    Text("The other person will be connected to this number. / অপরজন এই নম্বরে যুক্ত হবেন।",
                        color = Ink400)
                    OutlinedTextField(transferNumber, { transferNumber = it },
                        label = { Text("Number / নম্বর") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    actionNotice = if (onTransfer(transferNumber.filter { it.isDigit() || it == '+' }))
                        "Transferring… / পাঠানো হচ্ছে…"
                        else "Transfer failed, provider may not allow it. / পাঠানো যায়নি।"
                    showTransfer = false
                }, enabled = transferNumber.isNotBlank()) { Text("Transfer") }
            },
            dismissButton = {
                TextButton(onClick = { showTransfer = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel / বাতিল") }
            },
        )
    }
    if (showRoutes) {
        AlertDialog(
            onDismissRequest = { showRoutes = false },
            title = { Text("Audio route / শব্দ কোথায় যাবে") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    routes.forEach { route ->
                        Button(onClick = { onPickRoute(route.id); showRoutes = false },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (route.isCurrent) Emerald600 else Navy800,
                                contentColor = Ink50),
                            modifier = Modifier.fillMaxWidth().height(58.dp)) {
                            Text((when (route.kind) {
                                AudioRouteKind.BLUETOOTH -> "Bluetooth · "
                                AudioRouteKind.SPEAKER -> "Speaker / স্পিকার · "
                                AudioRouteKind.EARPIECE -> "Earpiece / কান · "
                                AudioRouteKind.WIRED -> "Wired / তার · "
                                AudioRouteKind.OTHER -> ""
                            }) + route.displayName +
                                if (route.isCurrent) "  ✓" else "", fontSize = 17.sp)
                        }
                    }
                    if (routes.none { it.kind == AudioRouteKind.BLUETOOTH }) {
                        Text("No Bluetooth headset connected. / কোনো ব্লুটুথ হেডসেট সংযুক্ত নেই।",
                            color = Amber400)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showRoutes = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close / বন্ধ") }
            },
        )
    }
}

/** Incoming: pulsing avatar, identity, big answer/decline. */
@Composable
fun IncomingCallScreen(state: CallUiState, onAnswer: () -> Unit, onDecline: () -> Unit,
    callTheme: CallTheme = CallTheme.EMERALD_PULSE, elder: Boolean = false,
    callPhotoUri: String = "") {
    val haptics = LocalHapticFeedback.current
    CallThemeBackground(callTheme, elder) {
    CallPhotoBackdrop(callPhotoUri)
    Column(Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
            Text(state.accountLabel, color = Ink50, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(28.dp))
        AvatarInitial(state.remoteNumber, 110.dp, ring = true)
        Spacer(Modifier.height(14.dp))
        Text("Incoming call / ইনকামিং কল", color = Emerald400, fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold)
        Text(state.remoteNumber, fontSize = 44.sp, fontWeight = FontWeight.Bold,
            color = Ink50, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val s1 = rememberPressSource()
                Button(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress); onDecline()
                    }, shape = CircleShape, interactionSource = s1,
                    colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = Ink50),
                    modifier = Modifier.size(88.dp).pressScale(s1)
                        .semantics { contentDescription = "Decline call" }) {
                    Text("✕", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("Decline / কাটুন", color = Ink400)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val s2 = rememberPressSource()
                Button(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress); onAnswer()
                    }, shape = CircleShape, interactionSource = s2,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
                    modifier = Modifier.size(88.dp).pressScale(s2)
                        .semantics { contentDescription = "Answer call" }) {
                    Text("☎", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("Answer / ধরুন", color = Ink400)
            }
        }
        Spacer(Modifier.height(36.dp))
    }
    }
}

/** Own SIP call log: cards, identity every row, warm empty state. */
@Composable
fun CallLogScreen(lang: String = "en", entries: List<CallLogEntry>, onBack: () -> Unit, onCallBack: (String) -> Unit,
    onUpdateEntry: (CallLogEntry) -> Unit = {}) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(Parity.LogFilter.ALL) }
    var editing by remember { mutableStateOf<CallLogEntry?>(null) }
    val shown = entries.filter {
        Parity.logMatches(it.status, it.incoming, filter) &&
            (query.isBlank() || it.remoteNumber.contains(query) ||
                it.accountLabel.contains(query, ignoreCase = true) ||
                it.note.contains(query, ignoreCase = true) ||
                it.tags.any { t -> t.contains(query, ignoreCase = true) })
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← Back / পেছনে") }
            Text("Call log / কল লগ", fontSize = 24.sp,
                fontWeight = FontWeight.Bold, color = Ink50)
        }
        OutlinedTextField(query, { query = it },
            label = { Text("Search log / লগ খুঁজুন") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)) {
            listOf(Parity.LogFilter.ALL to L.t(lang, "সব", "All"),
                Parity.LogFilter.MISSED to L.t(lang, "মিসড", "Missed"),
                Parity.LogFilter.INCOMING to L.t(lang, "ইনকামিং", "Incoming"),
                Parity.LogFilter.OUTGOING to L.t(lang, "আউটগোয়িং", "Outgoing")).forEach { (f, label) ->
                FilterChip(selected = filter == f, onClick = { filter = f },
                    label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        if (shown.isEmpty()) {
            EmptyState("No calls yet / এখনো কোনো কল নেই",
                "Your TalkDak calls will live here, each with its account. / আপনার কল এখানে থাকবে, অ্যাকাউন্টসহ।")
        }
        val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(shown, key = { _, e -> "${e.atMs}-${e.remoteNumber}" }) { index, e ->
                Surface(onClick = { onCallBack(e.remoteNumber) },
                    shape = RoundedCornerShape(16.dp), color = Navy900,
                    modifier = Modifier.fillMaxWidth().itemEntrance(index)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AvatarInitial(e.remoteNumber, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text((if (e.incoming) "↓ " else "↑ ") + e.remoteNumber,
                                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink50)
                            Text("${e.accountLabel} · ${e.status}" +
                                (if (e.durationSec > 0) " · ${e.durationSec}s" else "") +
                                " · ${fmt.format(Date(e.atMs))}",
                                color = if (e.status == "missed" || e.status == "failed")
                                    Red500 else Ink400, fontSize = 13.sp)
                            if (e.note.isNotBlank()) Text(e.note, color = Ink50, fontSize = 13.sp, maxLines = 2)
                            if (e.tags.isNotEmpty()) Text(e.tags.joinToString("  ") { "#$it" },
                                color = Emerald400, fontSize = 12.sp)
                            if (e.callbackAtMs > System.currentTimeMillis())
                                Text(L.t(lang, "কলব্যাক: ", "Call back: ") + fmt.format(Date(e.callbackAtMs)),
                                    color = Emerald400, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("☎", color = Emerald400, fontSize = 20.sp)
                            TextButton(onClick = { editing = e }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (e.note.isBlank() && e.tags.isEmpty())
                                    L.t(lang, "নোট", "Note") else L.t(lang, "সম্পাদনা", "Edit"),
                                    color = Emerald400, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { e ->
        CallNoteDialog(lang, e, onDismiss = { editing = null },
            onSave = { updated -> onUpdateEntry(updated); editing = null })
    }

}

/** Note/tags/callback editor for one log entry. Local only. */
@Composable
private fun CallNoteDialog(lang: String, e: CallLogEntry,
    onDismiss: () -> Unit, onSave: (CallLogEntry) -> Unit) {
    var note by remember(e.atMs, e.remoteNumber) { mutableStateOf(e.note) }
    var tags by remember(e.atMs, e.remoteNumber) { mutableStateOf(e.tags) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(L.t(lang, "নোট: ${e.remoteNumber}", "Note for ${e.remoteNumber}")) },
        text = { Column {
            OutlinedTextField(note, { note = it },
                label = { Text(L.t(lang, "নোট (শুধু এই ফোনে)", "Note (only on this phone)")) },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            CallNotes.SUGGESTED_TAGS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { t -> FilterChip(selected = t in tags,
                        onClick = { tags = CallNotes.toggleTag(tags, t) },
                        label = { Text(t, fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = 48.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(L.t(lang, "কলব্যাক মনে করিয়ে দিন:", "Remind me to call back:"),
                color = Ink400, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CallNotes.REMINDER_MINUTES.forEach { m ->
                    FilterChip(selected = false, onClick = {
                        onSave(e.copy(note = note.trim(), tags = tags,
                            callbackAtMs = CallNotes.callbackAt(System.currentTimeMillis(), m)))
                    }, label = { Text(if (m < 60) "${m}m" else "${m / 60}h", fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = 48.dp))
                }
                if (e.callbackAtMs > 0) FilterChip(selected = true, onClick = {
                    onSave(e.copy(note = note.trim(), tags = tags, callbackAtMs = 0L))
                }, label = { Text(L.t(lang, "মুছুন", "Clear"), fontSize = 12.sp) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        } },
        confirmButton = { TextButton(onClick = {
            onSave(e.copy(note = note.trim(), tags = tags))
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text(L.t(lang, "রাখুন", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(L.t(lang, "বাতিল", "Cancel")) } })
}

package app.talkdak.dialer

import app.talkdak.dialer.core.CallTheme
import app.talkdak.dialer.core.CallbackReminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.talkdak.dialer.account.AccountStore
import app.talkdak.dialer.account.CallLogEntry
import app.talkdak.dialer.account.CallLogStore
import app.talkdak.dialer.core.*
import app.talkdak.dialer.account.BackupCrypto
import app.talkdak.dialer.account.BackupData
import app.talkdak.dialer.account.BackupJson
import app.talkdak.dialer.preset.*
import app.talkdak.dialer.settings.L
import app.talkdak.dialer.settings.SettingsStore
import app.talkdak.dialer.ui.*
import java.util.UUID

private enum class Screen { WELCOME, DIALPAD, COUNTRIES, PROVIDERS, LOGIN, ACCOUNTS, CALLLOG, CONTACTS, SETTINGS, DIAGNOSTICS, IMPORT }

class MainActivity : ComponentActivity() {
    private lateinit var engine: LinphoneSipEngine
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Incoming call must show over lock screen.
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        }
        // Engine lives in TalkDakApplication: activity death must not
        // kill SIP registration or screen-off incoming stops ringing.
        engine = (application as TalkDakApplication).engine
        val initialProvisioning = intent?.dataString?.let { ProvisioningParser.parse(it) }
        val initialNumber = intent?.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart
        setContent { TalkDakTheme { TalkDakApp(engine, initialProvisioning, initialNumber) } }
    }

    // Permissions are requested in context, one at a time (see TalkDakApp):
    // mic on first SIP call / add-account, notifications on account setup,
    // Bluetooth when opening the audio-route picker. Never stacked at launch.

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        // Deep link while running: restart composition with the code.
        val prov = intent.dataString?.let { ProvisioningParser.parse(it) }
        val number = intent.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart
        setContent { TalkDakTheme { TalkDakApp(engine, prov, number) } }
    }

    // No engine.stop() here on purpose: registration outlives the UI.
}

/** Full-screen incoming notification (USE_FULL_SCREEN_INTENT).
 *  TODO(device-proof): OEM behaviour varies; per-OEM guidance owed. */
object IncomingCallNotifier {
    private const val CHANNEL = "incoming_calls_v2"
    private const val ID = 1001

    fun show(context: Context, caller: String, accountLabel: String,
             ringtoneUri: String = "") {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Incoming calls / ইনকামিং কল",
                NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming SIP calls, full screen over the lock screen"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                val sound = if (ringtoneUri.isNotBlank()) Uri.parse(ringtoneUri)
                    else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                runCatching {
                    setSound(sound, android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                }
            }
        )
        // Brief wake lock so the ring survives doze long enough to show.
        runCatching {
            val pm = context.getSystemService(android.os.PowerManager::class.java)
            pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,
                "TalkDak:incoming")?.acquire(15_000L)
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("incoming", true)
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun actionPending(action: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code,
                Intent(context, IncomingActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Incoming call / ইনকামিং কল")
            .setContentText("$caller · $accountLabel")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setFullScreenIntent(pending, true)
            .setContentIntent(pending)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(longArrayOf(0, 400, 200, 400))
            .setTimeoutAfter(60_000L)
            .addAction(android.R.drawable.sym_call_outgoing, "Answer / ধরুন",
                actionPending(IncomingActionReceiver.ACTION_ANSWER, 1))
            .addAction(android.R.drawable.sym_call_missed, "Decline / কাটুন",
                actionPending(IncomingActionReceiver.ACTION_DECLINE, 2))
            .build()
        runCatching { nm.notify(ID, notification) }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }
}

@Composable
private fun TalkDakApp(
    engine: LinphoneSipEngine,
    initialProvisioning: Provisioning? = null,
    initialNumber: String? = null,
) {
    val context = LocalContext.current
    val packs = remember { PresetRepository(context).loadPacks() }
    val accountStore = remember { AccountStore(context) }
    val callLogStore = remember { CallLogStore(context) }
    val settings = remember { SettingsStore(context) }

    var lang by remember { mutableStateOf(settings.language) }
    var light by remember { mutableStateOf(settings.lightTheme) }
    var elder by remember { mutableStateOf(settings.elderMode) }
    var routeMemory by remember { mutableStateOf(settings.routeMemory()) }
    var screen by remember {
        mutableStateOf(when {
            initialProvisioning != null -> Screen.IMPORT
            accountStore.loadAccounts().isEmpty() && !settings.welcomed -> Screen.WELCOME
            else -> Screen.DIALPAD
        })
    }
    var pack by remember { mutableStateOf<CountryPack?>(null) }
    var provider by remember { mutableStateOf<ProviderPreset?>(null) }
    var manualMode by remember { mutableStateOf(false) }
    var provisioning by remember { mutableStateOf(initialProvisioning) }
    var accounts by remember { mutableStateOf(accountStore.loadAccounts()) }
    var selectedId by remember { mutableStateOf(accountStore.selectedId()) }
    var regStates by remember { mutableStateOf<Map<String, ConnectResult>>(emptyMap()) }
    var callState by remember { mutableStateOf(CallUiState()) }
    var routes by remember { mutableStateOf<List<AudioRoute>>(emptyList()) }
    var logEntries by remember { mutableStateOf(callLogStore.load()) }
    var favourites by remember { mutableStateOf(settings.favourites()) }
    var blocked by remember { mutableStateOf(settings.blockedNumbers()) }
    var dnd by remember { mutableStateOf(settings.dnd) }
    var callWaiting by remember { mutableStateOf(settings.callWaiting) }
    var qualityMode by remember { mutableStateOf(settings.qualityMode) }
    var callTheme by remember { mutableStateOf(settings.callTheme) }
    var accentTheme by remember { mutableStateOf(settings.accentTheme) }
    var dialpadStyle by remember { mutableStateOf(settings.dialpadStyle) }
    var avatarStyle by remember { mutableStateOf(settings.avatarStyle) }
    var homeTabOrder by remember { mutableStateOf(settings.homeTabOrder) }
    var callPhotoUri by remember { mutableStateOf(settings.callPhotoUri) }
    var motionMode by remember { mutableStateOf(settings.motionMode) }
    var networkKind by remember { mutableStateOf(NetworkQuality.detect(context)) }
    var voicemailCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var lastLoggedKey by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()

    val callPhoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notice = L.t(lang,
            "SIM কলের অনুমতি দেওয়া হয়নি। SIP কল অনুমতি ছাড়াই চলবে।",
            "SIM calling permission denied. SIP calling still works.")
    }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { }

    // Sequential, in-context permissions (owner defect: 3 dialogs stacked
    // at launch). Each is asked only when its feature is first used, and
    // denial never blocks the rest of the app.
    var pendingCall by remember { mutableStateOf<Pair<String, CallRoute>?>(null) }
    var pendingAnswer by remember { mutableStateOf(false) }
    // placeCall is declared below; the mic callback reaches it via this
    // holder (Kotlin local functions cannot be forward-referenced).
    var placeCallRef by remember {
        mutableStateOf<((String, CallRoute) -> Unit)?>(null) }
    fun hasPerm(perm: String) = ContextCompat.checkSelfPermission(
        context, perm) == PackageManager.PERMISSION_GRANTED
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notice = L.t(lang,
            "নোটিফিকেশন বন্ধ, স্ক্রিন বন্ধ থাকলে ইনকামিং কল নাও বাজতে পারে।",
            "Notifications off, incoming calls may not ring with screen off.")
    }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        val call = pendingCall; pendingCall = null
        when {
            granted && pendingAnswer -> { pendingAnswer = false; engine.answer() }
            granted && call != null -> placeCallRef?.invoke(call.first, call.second)
            else -> {
                pendingAnswer = false
                notice = L.t(lang,
                    "মাইক্রোফোনের অনুমতি ছাড়া SIP কলে কথা শোনা যাবে না।",
                    "Without microphone permission, SIP calls have no voice.")
            }
        }
    }
    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) routes = engine.audioRoutes()
        else notice = L.t(lang,
            "ব্লুটুথ অনুমতি ছাড়া হেডসেটের নাম দেখা যাবে না।",
            "Without Bluetooth permission, headset names stay hidden.")
    }
    fun startAddAccount() {
        // No permission here: adding an account needs none. Mic is asked
        // at first SIP call/answer, notifications after the account is
        // saved (incoming-ring moment), Bluetooth at the route picker.
        screen = Screen.COUNTRIES
    }
    fun ensureBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 &&
            !hasPerm(Manifest.permission.BLUETOOTH_CONNECT)) {
            btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    fun placeCall(number: String, route: CallRoute, rememberIt: Boolean = true) {
        val normalised = DialRules.normalise(number)
        if (EmergencyNumbers.isEmergency(number)) {
            SimCaller.dialEmergency(context, number); return
        }
        if (rememberIt) {
            settings.rememberRoute(number, route)
            routeMemory = settings.routeMemory()
        }
        when (route) {
            CallRoute.Sim1, CallRoute.Sim2 -> {
                if (!SimCaller.hasCallPhone(context)) {
                    callPhoneLauncher.launch(Manifest.permission.CALL_PHONE)
                    notice = L.t(lang, "SIM কলের অনুমতি দিন, তারপর আবার কল করুন।",
                        "Allow SIM calling, then tap call again.")
                } else if (!SimCaller.callViaSim(context, normalised,
                        if (route == CallRoute.Sim1) 0 else 1)) {
                    notice = L.t(lang, "SIM কল শুরু করা যায়নি।",
                        "Could not start the SIM call.")
                }
            }
            is CallRoute.Sip -> {
                networkKind = NetworkQuality.detect(context)
                if (networkKind == NetworkKind.OFFLINE) {
                    notice = L.t(lang,
                        "ইন্টারনেট নেই, SIP কল হবে না। SIM কল চলবে।",
                        "No internet, so SIP cannot call. SIM calling still works.")
                    return
                }
                if (!hasPerm(Manifest.permission.RECORD_AUDIO)) {
                    pendingCall = number to route
                    notice = L.t(lang, "কলের জন্য মাইক্রোফোনের অনুমতি দিন।",
                        "Allow the microphone to make this call.")
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return
                }
                engine.setQualityMode(qualityMode, networkKind)
                if (Quality.isSlow(networkKind) &&
                    qualityMode != QualityMode.DATA_SAVER &&
                    qualityMode != QualityMode.AUTO) {
                    notice = L.t(lang,
                        "নেটওয়ার্ক ধীর (${Quality.networkLabel(networkKind)}), সেটিংসে Data-saver মোড ভালো হবে। কল চলছে…",
                        "Slow network (${Quality.networkLabel(networkKind)}), Data-saver mode in Settings will help. Calling…")
                }
                if (!engine.call(route.accountId, normalised)) {
                    notice = L.t(lang, "SIP কল শুরু করা যায়নি। অ্যাকাউন্ট অনলাইন আছে তো?",
                        "Could not start SIP call. Is the account online?")
                }
            }
        }
    }

    placeCallRef = { n, r -> placeCall(n, r) }

    DisposableEffect(engine) {
        engine.setListener(object : SipEngineListener {
            override fun onRegistration(result: ConnectResult) {
                regStates = regStates + (result.accountId to result)
            }
            override fun onVoicemail(accountId: String, newMessages: Int) {
                voicemailCounts = voicemailCounts + (accountId to newMessages)
            }
            override fun onCallState(state: CallUiState) {
                // Ring guard in TalkDakApplication owns DND/block, the
                // full-screen notification and the call log, so they work
                // with no UI alive. Here we only mirror state + routes.
                val previous = callState
                callState = state
                routes = engine.audioRoutes()
                if ((state.phase == CallPhase.ENDED || state.phase == CallPhase.FAILED) &&
                    previous.isActive) {
                    logEntries = callLogStore.load()
                }
            }
        })
        logEntries.filter { it.callbackAtMs > System.currentTimeMillis() }
            .forEach { CallbackReminder.schedule(
                context, it.remoteNumber, it.atMs, it.callbackAtMs) }
        engine.setCallWaiting(settings.callWaiting)
        engine.setQualityMode(settings.qualityMode, NetworkQuality.detect(context))
        // Accounts are connected once by TalkDakApplication; reconnecting
        // on every composition would churn registration.
        onDispose { engine.setListener(null) }
    }

    // Network hint must not go stale while the app sits open.
    LaunchedEffect(screen) { networkKind = NetworkQuality.detect(context) }
    val baseDensity = LocalDensity.current
    val density = remember(elder, baseDensity) {
        Density(baseDensity.density,
            (baseDensity.fontScale * if (elder) 1.3f else 1f).coerceAtMost(1.75f))
    }
    val motionPolicy = rememberMotionPolicy(motionMode, elder)
    CompositionLocalProvider(LocalDensity provides density,
        LocalMotionPolicy provides motionPolicy) {
    TalkDakTheme(light, accentTheme, avatarStyle) {
    Surface(Modifier.fillMaxSize(), color = Navy950) {
        when {
            callState.phase == CallPhase.INCOMING -> IncomingCallScreen(
                state = callState,
                onAnswer = {
                    if (hasPerm(Manifest.permission.RECORD_AUDIO)) engine.answer()
                    else {
                        pendingAnswer = true
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onDecline = { engine.decline() },
                callTheme = callTheme, elder = elder, callPhotoUri = callPhotoUri,
            )
            callState.isActive -> InCallScreen(
                state = callState,
                cleartextTransport = accounts
                    .firstOrNull { it.id == callState.accountId }?.isCleartext == true,
                routes = routes,
                onRefreshRoutes = { ensureBluetooth(); routes = engine.audioRoutes() },
                onPollRoutes = { routes = engine.audioRoutes() },
                onPickRoute = { engine.setAudioRoute(it); routes = engine.audioRoutes() },
                onMute = { engine.setMuted(it) },
                onHold = { engine.setHeld(it) },
                onDtmf = { engine.sendDtmf(it) },
                onHangUp = { engine.hangUp() },
                onTransfer = { engine.transfer(it) },
                onConference = { engine.conferenceAll() },
                recordingEnabled = settings.recordingEnabled,
                onStartRecording = { engine.startRecording() },
                onStopRecording = { engine.stopRecording() },
                callTheme = callTheme, elder = elder, callPhotoUri = callPhotoUri,
            )
            else -> Column(Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = notice.isNotBlank(),
                    enter = fadeIn(tween(motionPolicy.fadeMs)) +
                        expandVertically(tween(motionPolicy.screenMs)),
                    exit = fadeOut(tween(motionPolicy.fadeMs)) +
                        shrinkVertically(tween(motionPolicy.screenMs))) {
                    Text(notice, color = Amber400,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
                Box(Modifier.weight(1f)) {
                AnimatedContent(targetState = screen, label = "screen",
                    transitionSpec = {
                        // Direction follows tab order; reduced = fade only,
                        // off = instant. Slide is a fraction of width.
                        val order = homeTabOrder.tabs
                        val from = order.indexOf(initialState.name)
                        val to = order.indexOf(targetState.name)
                        val dir = if (from >= 0 && to >= 0 && to < from) -1 else 1
                        val frac = motionPolicy.slideFraction
                        (fadeIn(tween(motionPolicy.fadeMs)) +
                            slideInHorizontally(tween(motionPolicy.screenMs)) {
                                (it * frac * dir).toInt() } +
                            scaleIn(tween(motionPolicy.screenMs), initialScale = 0.985f))
                            .togetherWith(fadeOut(tween(motionPolicy.fadeMs)) +
                                slideOutHorizontally(tween(motionPolicy.screenMs)) {
                                    (-it * frac * dir).toInt() })
                    }) { currentScreen ->
                when (currentScreen) {
                Screen.WELCOME -> WelcomeScreen(lang,
                    onLanguage = { settings.language = it; lang = it },
                    onAdd = { settings.welcomed = true; startAddAccount() },
                    onSkip = { settings.welcomed = true; screen = Screen.DIALPAD })
                Screen.DIALPAD -> DialpadScreen(
                    packs = packs, lang = lang, initialNumber = initialNumber ?: "",
                    selected = selected, accounts = accounts,
                    regState = selected?.let { regStates[it.id] },
                    defaultRoute = settings.defaultRoute,
                    lastNumber = logEntries.firstOrNull()?.remoteNumber,
                    voicemailNumber = settings.voicemailNumber,
                    voicemailCount = selected?.let { voicemailCounts[it.id] } ?: 0,
                    speedDial = settings.speedDial(),
                    dialpadStyle = dialpadStyle,
                    networkHint = Quality.networkLabel(networkKind) +
                        if (Quality.isSlow(networkKind)) ", slow, Data-saver helps" else "",
                    onAccounts = { screen = Screen.ACCOUNTS },
                    onCall = { number, route -> placeCall(number, route) },
                )
                Screen.COUNTRIES -> CountryScreen(packs, lang,
                    onBack = { screen = Screen.DIALPAD },
                    onManual = { provider = null; manualMode = true; provisioning = null; screen = Screen.LOGIN },
                    onPick = { pack = it; screen = Screen.PROVIDERS })
                Screen.PROVIDERS -> ProviderScreen(
                    pack = pack, lang = lang,
                    onBack = { screen = Screen.COUNTRIES },
                    onPick = { provider = it; manualMode = false; provisioning = null; screen = Screen.LOGIN },
                    onManual = { provider = null; manualMode = true; provisioning = null; screen = Screen.LOGIN },
                )
                Screen.LOGIN -> LoginScreen(
                    provider = provider, manualMode = manualMode,
                    provisioning = provisioning, regStates = regStates,
                    onSaveAndConnect = { config ->
                        accountStore.upsert(config)
                        accounts = accountStore.loadAccounts()
                        selectedId = config.id
                        accountStore.setSelectedId(config.id)
                        engine.connectAccount(config)
                        SipForegroundService.start(context,
                            accounts.joinToString(" · ") { it.identityLabel })
                        // Incoming-call setup moment: ask notifications now,
                        // alone, so screen-off ringing can work.
                        if (Build.VERSION.SDK_INT >= 33 &&
                            !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onDone = { screen = Screen.DIALPAD },
                    onBack = { screen = Screen.PROVIDERS },
                )
                Screen.ACCOUNTS -> AccountsScreen(
                    accounts = accounts, selectedId = selected?.id, regStates = regStates,
                    onSelect = {
                        selectedId = it; accountStore.setSelectedId(it)
                        screen = Screen.DIALPAD
                    },
                    onReconnect = { config -> engine.connectAccount(config) },
                    onDelete = { id ->
                        engine.disconnectAccount(id)
                        accountStore.delete(id)
                        accounts = accountStore.loadAccounts()
                        selectedId = accountStore.selectedId()
                        if (accounts.isEmpty()) SipForegroundService.stop(context)
                    },
                    onAdd = { startAddAccount() },
                    onBack = { screen = Screen.DIALPAD },
                )
                Screen.CALLLOG -> CallLogScreen(
                    lang = lang, entries = logEntries,
                    onBack = { screen = Screen.DIALPAD },
                    onCallBack = { number ->
                        val fallback = selected?.let { CallRoute.Sip(it.id) } ?: CallRoute.Sim1
                        placeCall(number, RouteMemory.effective(routeMemory, number, fallback))
                    },
                    onUpdateEntry = { entry ->
                        callLogStore.update(entry)
                        if (entry.callbackAtMs > System.currentTimeMillis()) {
                            val willShow = CallbackReminder.schedule(
                                context, entry.remoteNumber, entry.atMs, entry.callbackAtMs)
                            if (!willShow) {
                                notice = L.t(lang,
                                    "রিমাইন্ডার রাখা হয়েছে, তবে নোটিফিকেশন বন্ধ থাকলে দেখা যাবে না।",
                                    "Reminder saved, but it cannot show while notifications are off.")
                                if (Build.VERSION.SDK_INT >= 33 &&
                                    !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
                                    notifLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        } else CallbackReminder.cancel(
                            context, entry.remoteNumber, entry.atMs)
                        logEntries = callLogStore.load()
                    },
                )
                Screen.CONTACTS -> ContactsScreen(
                    lang = lang, accounts = accounts, routeMemory = routeMemory,
                    favourites = favourites,
                    onToggleFavourite = { fav ->
                        favourites = Parity.toggleFavourite(favourites, fav)
                        settings.saveFavourites(favourites)
                        // Favourites double as speed dial 2..9 in order.
                        settings.saveSpeedDial(favourites.take(8)
                            .mapIndexed { i, f -> (i + 2).toString() to f.number }.toMap())
                    },
                    onBack = { screen = Screen.DIALPAD },
                    onCall = { number, route -> placeCall(number, route) },
                )
                Screen.DIAGNOSTICS -> DiagnosticsScreen(
                    lang = lang, accounts = accounts, regStates = regStates,
                    onBack = { screen = Screen.SETTINGS },
                    onOpenBatterySettings = {
                        // Direct exemption prompt first (one tap), the
                        // full settings list as fallback.
                        val direct = Intent(
                            android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (runCatching { context.startActivity(direct) }.isFailure) {
                            runCatching {
                                context.startActivity(Intent(
                                    android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    },
                )
                Screen.IMPORT -> ImportScreen(
                    lang = lang, packs = packs, initial = provisioning,
                    onBack = { screen = Screen.SETTINGS },
                    onProvisioning = { prov, matched ->
                        provisioning = prov; provider = matched
                        manualMode = matched == null; screen = Screen.LOGIN
                    },
                    onBackupRestored = { data ->
                        accountStore.saveAccounts(data.accounts)
                        data.selectedId?.let { accountStore.setSelectedId(it) }
                        settings.restoreRoutes(data.routeMemory)
                        settings.language = data.language; lang = data.language
                        settings.elderMode = data.elderMode; elder = data.elderMode
                        accounts = accountStore.loadAccounts()
                        selectedId = accountStore.selectedId()
                        routeMemory = settings.routeMemory()
                        accounts.forEach { engine.connectAccount(it) }
                        if (accounts.isNotEmpty()) SipForegroundService.start(
                            context, accounts.joinToString(" · ") { it.identityLabel })
                        notice = L.t(lang, "ব্যাকআপ ফিরিয়ে আনা হয়েছে।", "Backup restored.")
                        screen = Screen.DIALPAD
                    },
                )
                Screen.SETTINGS -> SettingsScreen(
                    lang = lang, elder = elder, light = light,
                    onLight = { settings.lightTheme = it; light = it },
                    isDefaultDialer = SimCaller.isDefaultDialer(context),
                    onBack = { screen = Screen.DIALPAD },
                    onLanguage = { settings.language = it; lang = it },
                    defaultRoute = settings.defaultRoute,
                    onDefaultRoute = { settings.defaultRoute = it },
                    onElder = { settings.elderMode = it; elder = it },
                    onDefaultDialer = {
                        SimCaller.roleRequestIntent(context)?.let { roleLauncher.launch(it) }
                            ?: run { notice = L.t(lang,
                                "TalkDak ইতিমধ্যে ডিফল্ট ডায়ালার, অথবা এই ফোনে ভূমিকা পাওয়া যাচ্ছে না।",
                                "TalkDak is already default dialer, or the role is unavailable.") }
                    },
                    onDiagnostics = { screen = Screen.DIAGNOSTICS },
                    dnd = dnd, onDnd = { settings.dnd = it; dnd = it },
                    callWaiting = callWaiting,
                    onCallWaiting = {
                        settings.callWaiting = it; callWaiting = it
                        engine.setCallWaiting(it)
                    },
                    blocked = blocked,
                    onBlocked = { settings.saveBlocked(it); blocked = it },
                    voicemailNumber = settings.voicemailNumber,
                    onVoicemailNumber = { settings.voicemailNumber = it },
                    ringtoneLabel = settings.ringtoneLabel,
                    recordingEnabled = settings.recordingEnabled,
                    onRecordingEnabled = { settings.recordingEnabled = it },
                    qualityMode = qualityMode,
                    onQualityMode = { mode ->
                        settings.qualityMode = mode; qualityMode = mode
                        networkKind = NetworkQuality.detect(context)
                        engine.setQualityMode(mode, networkKind)
                    },
                    callTheme = callTheme,
                    onCallTheme = { theme ->
                        settings.callTheme = theme; callTheme = theme
                    },
                    accentTheme = accentTheme,
                    onAccentTheme = { settings.accentTheme = it; accentTheme = it },
                    dialpadStyle = dialpadStyle,
                    onDialpadStyle = { settings.dialpadStyle = it; dialpadStyle = it },
                    avatarStyle = avatarStyle,
                    onAvatarStyle = { settings.avatarStyle = it; avatarStyle = it },
                    homeTabOrder = homeTabOrder,
                    onHomeTabOrder = { settings.homeTabOrder = it; homeTabOrder = it },
                    callPhotoUri = callPhotoUri,
                    onCallPhotoUri = { settings.callPhotoUri = it; callPhotoUri = it },
                    motionMode = motionMode,
                    onMotionMode = { settings.motionMode = it; motionMode = it },
                    onRingtone = { uri, label ->
                        settings.ringtoneUri = uri; settings.ringtoneLabel = label
                    },
                    onImport = { provisioning = null; screen = Screen.IMPORT },
                    backupData = {
                        BackupData(accounts, selected?.id, routeMemory, lang, elder)
                    },
                )
                }
                }
                }
                // Bottom navigation: every tab works.
                NavigationBar(containerColor = Navy900) {
                    homeTabOrder.tabs.map { name ->
                        val target = Screen.valueOf(name)
                        target to when (target) {
                            Screen.DIALPAD -> L.t(lang, "ডায়াল", "Dial")
                            Screen.CONTACTS -> L.t(lang, "যোগাযোগ", "Contacts")
                            Screen.CALLLOG -> L.t(lang, "লগ", "Log")
                            Screen.ACCOUNTS -> L.t(lang, "অ্যাকাউন্ট", "Accounts")
                            else -> L.t(lang, "সেটিংস", "Settings")
                        }
                    }.forEach { (target, label) ->
                        NavigationBarItem(
                            selected = screen == target,
                            onClick = {
                                if (target == Screen.CALLLOG) logEntries = callLogStore.load()
                                screen = target
                            },
                            icon = { NavGlyph(when (target) {
                                Screen.DIALPAD -> 0; Screen.CONTACTS -> 1
                                Screen.CALLLOG -> 2; Screen.ACCOUNTS -> 3
                                else -> 4
                            }, screen == target) },
                            label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                        )
                    }
                }
            }
        }
    }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    lang: String, elder: Boolean, light: Boolean, onLight: (Boolean) -> Unit, isDefaultDialer: Boolean,
    onBack: () -> Unit, onLanguage: (String) -> Unit,
    defaultRoute: String, onDefaultRoute: (String) -> Unit, onElder: (Boolean) -> Unit,
    onDefaultDialer: () -> Unit, onDiagnostics: () -> Unit, onImport: () -> Unit,
    backupData: () -> BackupData,
    dnd: Boolean = false, onDnd: (Boolean) -> Unit = {},
    callWaiting: Boolean = true, onCallWaiting: (Boolean) -> Unit = {},
    blocked: List<String> = emptyList(), onBlocked: (List<String>) -> Unit = {},
    voicemailNumber: String = "", onVoicemailNumber: (String) -> Unit = {},
    ringtoneLabel: String = "", onRingtone: (String, String) -> Unit = { _, _ -> },
    qualityMode: QualityMode = QualityMode.AUTO,
    onQualityMode: (QualityMode) -> Unit = {},
    recordingEnabled: Boolean = false,
    onRecordingEnabled: (Boolean) -> Unit = {},
    callTheme: CallTheme = CallTheme.EMERALD_PULSE,
    onCallTheme: (CallTheme) -> Unit = {},
    accentTheme: AccentTheme = AccentTheme.EMERALD,
    onAccentTheme: (AccentTheme) -> Unit = {},
    dialpadStyle: DialpadStyle = DialpadStyle.CLASSIC,
    onDialpadStyle: (DialpadStyle) -> Unit = {},
    avatarStyle: AvatarStyle = AvatarStyle.CLASSIC,
    onAvatarStyle: (AvatarStyle) -> Unit = {},
    homeTabOrder: HomeTabOrder = HomeTabOrder.CLASSIC,
    onHomeTabOrder: (HomeTabOrder) -> Unit = {},
    callPhotoUri: String = "",
    onCallPhotoUri: (String) -> Unit = {},
    motionMode: MotionMode = MotionMode.AUTO,
    onMotionMode: (MotionMode) -> Unit = {},
) {
    var blockInput by remember { mutableStateOf("") }
    var vmInput by remember { mutableStateOf(voicemailNumber) }
    var ringLabel by remember { mutableStateOf(ringtoneLabel) }
    val context = LocalContext.current
    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (uri != null) {
            val label = runCatching {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context)
            }.getOrNull() ?: "Custom"
            ringLabel = label; onRingtone(uri.toString(), label)
        }
    }
    // Call photo picker: OpenDocument gives a persistable grant, image
    // stays on this phone, never uploaded.
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onCallPhotoUri(uri.toString())
        }
    }
    var backupPassword by remember { mutableStateOf("") }
    var backupNotice by remember { mutableStateOf("") }
    var pendingEnvelope by remember { mutableStateOf<String?>(null) }
    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val envelope = pendingEnvelope
        if (uri != null && envelope != null) {
            val ok = runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: return@runCatching false
                stream.use { it.write(envelope.toByteArray(Charsets.UTF_8)) }
                true
            }.getOrDefault(false)
            backupNotice = if (ok) L.t(lang, "ব্যাকআপ সংরক্ষিত। পাসওয়ার্ড মনে রাখুন, ছাড়া খুলবে না।",
                "Backup saved. Remember the password, it cannot open without it.")
            else L.t(lang, "ব্যাকআপ সংরক্ষণ ব্যর্থ।", "Backup save failed.")
        }
        pendingEnvelope = null
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        ScreenHeader(L.t(lang, "সেটিংস", "Settings"), onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                SectionHeader(L.t(lang, "চেহারা", "Appearance"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t(lang, "হালকা থিম", "Light theme"),
                            fontWeight = FontWeight.Bold, color = Ink50)
                        Text(L.t(lang, "ডার্কই TalkDak-এর আসল রূপ; হালকা থিম দিনের আলোয় ভালো।",
                            "Dark is the flagship look; light suits bright daylight."), color = Ink400)
                    }
                    Switch(checked = light, onCheckedChange = onLight)
                }
            }
            item {
                SectionHeader(L.t(lang, "নড়াচড়া (অ্যানিমেশন)", "Motion"))
                Text(L.t(lang,
                    "Auto ফোন বুঝে ঠিক করে। বড়দের মোড, কম র‍্যামের ফোন ও ব্যাটারি সেভারে নড়াচড়া নিজে থেকেই কমে যায়।",
                    "Auto lets the phone decide. Elder mode, low-RAM phones and battery saver calm it automatically."),
                    color = Ink400)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotionMode.entries.forEach { mode ->
                        FilterChip(selected = motionMode == mode,
                            onClick = { onMotionMode(mode) },
                            label = { Text(L.t(lang, mode.labelBn(), mode.labelEn())) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            item {
                SectionHeader(L.t(lang, "ভাষা", "Language"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = lang == "en", onClick = { onLanguage("en") },
                        label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = lang == "bn", onClick = { onLanguage("bn") },
                        label = { Text("বাংলা") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                Spacer(Modifier.height(14.dp))
                SectionHeader(L.t(lang, "ডিফল্ট কল রুট", "Default calling route"))
                Text(L.t(lang, "ডায়ালার খুললে কোন লাইন আগে থাকবে।",
                    "Which line is selected when the dialer opens."), color = Ink400)
                var routeChoice by remember { mutableStateOf(defaultRoute) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ask" to L.t(lang, "প্রতিবার জিজ্ঞাসা", "Ask"),
                        "sim1" to "SIM1", "sim2" to "SIM2", "sip" to "SIP").forEach { (v, label) ->
                        FilterChip(selected = routeChoice == v,
                            onClick = { routeChoice = v; onDefaultRoute(v) },
                            label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t(lang, "বড় লেখা (এল্ডার মোড)", "Elder mode (130% type)"),
                            fontWeight = FontWeight.Bold, color = Ink50)
                        Text(L.t(lang, "সব লেখা ৩০% বড় হবে।", "All text 30% bigger."),
                            color = Ink400)
                    }
                    Switch(checked = elder, onCheckedChange = onElder)
                }
            }
            item {
                SectionHeader(L.t(lang, "ডিফল্ট ডায়ালার", "Default dialer"))
                Text(if (isDefaultDialer) L.t(lang, "✓ TalkDak ডিফল্ট ডায়ালার।",
                        "✓ TalkDak is the default dialer.")
                    else L.t(lang, "ঐচ্ছিক। SIM1/SIM2/SIP এক জায়গায় পেতে চালু করুন।",
                        "Optional. Enable for SIM1/SIM2/SIP in one place."), color = Ink400)
                if (!isDefaultDialer) Button(onClick = onDefaultDialer,
                    modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(L.t(lang, "ডিফল্ট ডায়ালার করুন", "Make default dialer"))
                }
            }
            item {
                SectionHeader(L.t(lang, "কলের মান", "Call quality"))
                Text(L.t(lang,
                    "Auto নেটওয়ার্ক বুঝে মান ঠিক করে। ধীর নেটে Data-saver সবচেয়ে পরিষ্কার।",
                    "Auto adapts to your network. On slow networks Data-saver is clearest."),
                    color = Ink400)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(QualityMode.AUTO to "Auto", QualityMode.BEST to "Best",
                        QualityMode.BALANCED to "Balanced",
                        QualityMode.DATA_SAVER to "Data-saver").forEach { (mode, label) ->
                        FilterChip(selected = qualityMode == mode,
                            onClick = { onQualityMode(mode) },
                            label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                SectionHeader(L.t(lang, "কল স্ক্রিন থিম", "Call screen theme"))
                Text(L.t(lang,
                    "ইনকামিং ও চলমান কলের পেছনের দৃশ্য। বড়দের মোডে থিম থাকবে, নড়াচড়া বন্ধ থাকবে।",
                    "Backdrop for incoming and in-call screens. Elder mode keeps the theme, stops the motion."),
                    color = Ink400)
                Spacer(Modifier.height(8.dp))
                CallTheme.entries.chunked(2).forEach { rowThemes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowThemes.forEach { theme ->
                            FilterChip(selected = callTheme == theme,
                                onClick = { onCallTheme(theme) },
                                label = { Text(L.t(lang, theme.labelBn(), theme.labelEn())) },
                                modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                SectionHeader(L.t(lang, "নিজের মতো সাজান", "Make it yours"))
                Text(L.t(lang, "রঙ", "Accent colour"), fontWeight = FontWeight.Bold, color = Ink50)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentTheme.entries.forEach { accent ->
                        Box(Modifier.size(48.dp)
                            .clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Color(
                                if (light) accent.lightArgb else accent.darkArgb))
                            .border(if (accentTheme == accent) 3.dp else 1.dp,
                                if (accentTheme == accent) Ink50 else Ink400, CircleShape)
                            .clickable { onAccentTheme(accent) }
                            .semantics { contentDescription =
                                L.t(lang, accent.labelBn(), accent.labelEn()) },
                            contentAlignment = Alignment.Center) {
                            if (accentTheme == accent)
                                Text("✓", color = OnEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(L.t(lang, accentTheme.labelBn(), accentTheme.labelEn()), color = Ink400)
                Spacer(Modifier.height(10.dp))
                Text(L.t(lang, "ডায়ালপ্যাড স্টাইল", "Dialpad style"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialpadStyle.entries.forEach { style ->
                        FilterChip(selected = dialpadStyle == style,
                            onClick = { onDialpadStyle(style) },
                            label = { Text(L.t(lang, style.labelBn(), style.labelEn())) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(L.t(lang, "অ্যাভাটার স্টাইল", "Avatar style"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarInitial("T", 44.dp)
                    AvatarStyle.entries.forEach { style ->
                        FilterChip(selected = avatarStyle == style,
                            onClick = { onAvatarStyle(style) },
                            label = { Text(L.t(lang, style.labelBn(), style.labelEn())) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(L.t(lang, "হোম ট্যাবের ক্রম", "Home tab order"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                HomeTabOrder.entries.chunked(2).forEach { rowOrders ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOrders.forEach { order ->
                            FilterChip(selected = homeTabOrder == order,
                                onClick = { onHomeTabOrder(order) },
                                label = { Text(L.t(lang, order.labelBn(), order.labelEn())) },
                                modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(L.t(lang, "কলের পেছনে নিজের ছবি", "Your photo behind calls"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                Text(L.t(lang,
                    "ছবি শুধু এই ফোনেই থাকে, কোথাও পাঠানো হয় না।",
                    "The photo stays only on this phone, it is never sent anywhere."),
                    color = Ink400)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { photoLauncher.launch(arrayOf("image/*")) },
                        modifier = Modifier.height(52.dp)) {
                        Text(L.t(lang,
                            if (callPhotoUri.isBlank()) "ছবি বেছে নিন" else "ছবি বদলান",
                            if (callPhotoUri.isBlank()) "Choose photo" else "Change photo"))
                    }
                    if (callPhotoUri.isNotBlank()) {
                        OutlinedButton(onClick = { onCallPhotoUri("") },
                            modifier = Modifier.height(52.dp)) {
                            Text(L.t(lang, "ছবি সরান", "Remove photo"))
                        }
                    }
                }
                SectionHeader(L.t(lang, "কল নিয়ন্ত্রণ", "Call controls"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t(lang, "বিরক্ত করবেন না (DND)", "Do not disturb"),
                            fontWeight = FontWeight.Bold, color = Ink50)
                        Text(L.t(lang, "SIP ইনকামিং নীরবে কাটা হবে; জরুরি নম্বর সবসময় বাজবে।",
                            "SIP incoming is declined silently; emergency always rings."),
                            color = Ink400)
                    }
                    Switch(checked = dnd, onCheckedChange = onDnd)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t(lang, "কল ওয়েটিং", "Call waiting"),
                            fontWeight = FontWeight.Bold, color = Ink50)
                        Text(L.t(lang, "বন্ধ থাকলে দ্বিতীয় কল ব্যস্ত শুনবে।",
                            "Off: a second caller hears busy."), color = Ink400)
                    }
                    Switch(checked = callWaiting, onCheckedChange = onCallWaiting)
                }
                Spacer(Modifier.height(8.dp))
                Text(L.t(lang, "ব্লক করা নম্বর", "Blocked numbers"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                blocked.forEach { num ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(num, color = Ink50, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onBlocked(blocked - num) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(L.t(lang, "খুলুন", "Unblock"))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(blockInput, { blockInput = it },
                        label = { Text(L.t(lang, "ব্লক করার নম্বর", "Number to block")) },
                        modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (blockInput.isNotBlank()) {
                            onBlocked(blocked + blockInput.trim()); blockInput = ""
                        }
                    }) { Text(L.t(lang, "ব্লক", "Block")) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(vmInput, { vmInput = it },
                        label = { Text(L.t(lang, "ভয়েসমেইল নম্বর", "Voicemail number")) },
                        modifier = Modifier.weight(1f))
                    Button(onClick = { onVoicemailNumber(vmInput.trim()) }) {
                        Text(L.t(lang, "রাখুন", "Save"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    ringtoneLauncher.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "TalkDak ringtone")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    })
                }, modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Text(L.t(lang, "রিংটোন", "Ringtone") +
                        if (ringLabel.isNotBlank()) ": $ringLabel" else "")
                }
            }
            item {
                SectionHeader(L.t(lang, "কল রেকর্ডিং", "Call recording"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t(lang, "রেকর্ড বোতাম দেখান", "Show record button"),
                            fontWeight = FontWeight.Bold, color = Ink50)
                        Text(L.t(lang, RecordingPolicy.NOTICE_BN, RecordingPolicy.NOTICE_EN),
                            color = Ink400)
                    }
                    var recOn by remember { mutableStateOf(recordingEnabled) }
                    Switch(checked = recOn, onCheckedChange = {
                        recOn = it; onRecordingEnabled(it) })
                }
            }
            item {
                Button(onClick = onDiagnostics, modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Text(L.t(lang, "সমস্যা নির্ণয়, কল কেন বাজল না?", "Diagnostics, why didn't it ring?"))
                }
            }
            item {
                SectionHeader(L.t(lang, "এনক্রিপ্ট করা ব্যাকআপ", "Encrypted backup"))
                Text(L.t(lang,
                    "অ্যাকাউন্ট ও পাসওয়ার্ড আপনার পাসওয়ার্ডে এনক্রিপ্ট হয়ে সংরক্ষিত হবে। আমরা কিছু রাখি না।",
                    "Accounts and passwords are encrypted with your password. We store nothing."),
                    color = Ink400)
                OutlinedTextField(backupPassword, { backupPassword = it },
                    label = { Text(L.t(lang, "ব্যাকআপ পাসওয়ার্ড (কমপক্ষে ৮ অক্ষর)",
                        "Backup password (min 8 chars)")) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        runCatching {
                            BackupCrypto.encrypt(BackupJson.encode(backupData()), backupPassword)
                        }.onSuccess { envelope ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, envelope)
                                putExtra(Intent.EXTRA_SUBJECT, "TalkDak backup")
                            }
                            context.startActivity(Intent.createChooser(share, "TalkDak backup"))
                        }.onFailure {
                            backupNotice = L.t(lang, "পাসওয়ার্ড কমপক্ষে ৮ অক্ষর দিন।",
                                "Use a password of at least 8 characters.")
                        }
                    }, enabled = backupPassword.length >= 8, modifier = Modifier.weight(1f)) {
                        Text(L.t(lang, "শেয়ার করুন", "Share"))
                    }
                    Button(onClick = {
                        runCatching {
                            BackupCrypto.encrypt(BackupJson.encode(backupData()), backupPassword)
                        }.onSuccess { envelope ->
                            pendingEnvelope = envelope
                            createDoc.launch("talkdak-backup.txt")
                        }.onFailure {
                            backupNotice = L.t(lang, "পাসওয়ার্ড কমপক্ষে ৮ অক্ষর দিন।",
                                "Use a password of at least 8 characters.")
                        }
                    }, enabled = backupPassword.length >= 8, modifier = Modifier.weight(1f)) {
                        Text(L.t(lang, "ফাইলে রাখুন", "Save file"))
                    }
                }
                if (backupNotice.isNotBlank()) Text(backupNotice, color = Emerald400)
                Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Text(L.t(lang, "ব্যাকআপ / সেটআপ কোড আমদানি", "Import backup / setup code"))
                }
            }
            item {
                SectionHeader(L.t(lang, "সম্পর্কে", "About"))
                Text("TalkDak টকডাক, " + L.t(lang,
                    "সবার জন্য ফ্রি, ওপেন-সোর্স SIP ডায়ালার। কোনো বিজ্ঞাপন নেই, পেওয়াল নেই। আপনার পাসওয়ার্ড কখনো আমাদের সার্ভারে যায় না, সার্ভারই নেই।",
                    "free, open-source SIP dialer for every provider. No ads, no paywall. Your password never reaches our server, there is no server."),
                    color = Ink400)
                Text(L.t(lang, "লাইসেন্স: AGPL-3.0 · SyncOps Studio-এর তৈরি।",
                    "Licence: AGPL-3.0 · By SyncOps Studio."), color = Ink400)
                // Anti-clone proof: compare with docs/OFFICIAL.md in the repo.
                Text(L.t(lang, "অফিসিয়াল বিল্ড যাচাই, প্যাকেজ: ",
                    "Official-build proof, package: ") + context.packageName, color = Ink400)
                Text("SHA-256: " + (app.talkdak.dialer.core.OfficialProof
                    .signingSha256(context) ?: "unknown"), color = Ink400)
                if (app.talkdak.dialer.core.OfficialProof.isDebugSigned(context)) {
                    Text(L.t(lang,
                        "এটি টেস্ট বিল্ড (পাবলিক ডিবাগ কী), অফিসিয়াল রিলিজ নয়।",
                        "This is a test build (public debug key), not an official release."),
                        color = Amber400, fontWeight = FontWeight.Bold)
                }
                Text(app.talkdak.dialer.core.OfficialProof.OFFICIAL_REPO, color = Emerald400)
                Text(L.t(lang,
                    "TalkDak চিরকাল ফ্রি, শুধু দানে চলে। কোনো বিজ্ঞাপন নেই, পেওয়াল নেই।",
                    "TalkDak is free forever, donations only. No ads, no paywall."),
                    color = Ink400)
            }
        }
    }
}

@Composable
private fun ImportScreen(
    lang: String, packs: List<CountryPack>, initial: Provisioning?,
    onBack: () -> Unit,
    onProvisioning: (Provisioning, ProviderPreset?) -> Unit,
    onBackupRestored: (BackupData) -> Unit,
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var fileText by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    val openDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileText = runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: ""
            }.getOrDefault("")
            if (fileText.isBlank()) error = L.t(lang, "ফাইল পড়া যায়নি।", "Could not read file.")
        }
    }

    fun applyCode(raw: String) {
        val prov = ProvisioningParser.parse(raw)
        if (prov == null) {
            error = L.t(lang, "এটি TalkDak সেটআপ কোড নয়। talkdak://add দিয়ে শুরু হতে হবে।",
                "Not a TalkDak setup code. It must start with talkdak://add")
            return
        }
        val matched = prov.providerRef?.let { ref ->
            val id = ref.substringAfter('/')
            packs.flatMap { it.providers }.firstOrNull { it.id == id }
        }
        onProvisioning(prov, matched)
    }

    if (scanning) {
        QrScanScreen(lang, onBack = { scanning = false },
            onScanned = { prov -> scanning = false
                val matched = prov.providerRef?.let { ref ->
                    packs.flatMap { it.providers }
                        .firstOrNull { it.id == ref.substringAfter('/') } }
                onProvisioning(prov, matched) })
        return
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        ScreenHeader(L.t(lang, "আমদানি", "Import"), onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (initial != null) item {
                Text(L.t(lang, "একটি সেটআপ লিংক পাওয়া গেছে।", "A setup link was received."),
                    color = Emerald400, fontWeight = FontWeight.Bold)
                Button(onClick = {
                    val matched = initial.providerRef?.let { ref ->
                        packs.flatMap { it.providers }
                            .firstOrNull { it.id == ref.substringAfter('/') }
                    }
                    onProvisioning(initial, matched)
                }, modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald)) {
                    Text(L.t(lang, "এই সেটআপ ব্যবহার করুন", "Use this setup"), fontWeight = FontWeight.Bold)
                }
            }
            item {
                Text(L.t(lang, "সেটআপ কোড বসান (QR থেকে কপি করা)", "Paste setup code (copied from QR)"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                Text(L.t(lang,
                    "কোডে পাসওয়ার্ড থাকে না, লগইন পর্দায় নিজে দেবেন। QR স্ক্যান করুন বা কোড বসান।",
                    "Codes never carry your password, you type it at login. Scan the QR or paste the code."),
                    color = Ink400)
                Button(onClick = { scanning = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald)) {
                    Text(L.t(lang, "QR স্ক্যান করুন", "Scan setup QR"),
                        fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(code, { code = it },
                    label = { Text("talkdak://add?…") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { applyCode(code) }, enabled = code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(L.t(lang, "কোড ব্যবহার করুন", "Use code"))
                }
            }
            item {
                Text(L.t(lang, "ব্যাকআপ ফিরিয়ে আনুন", "Restore backup"),
                    fontWeight = FontWeight.Bold, color = Ink50)
                Button(onClick = { openDoc.launch(arrayOf("text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Text(L.t(lang, "ব্যাকআপ ফাইল বাছুন", "Choose backup file"))
                }
                OutlinedTextField(fileText, { fileText = it },
                    label = { Text(L.t(lang, "অথবা ব্যাকআপ লেখা বসান", "Or paste backup text")) },
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it },
                    label = { Text(L.t(lang, "ব্যাকআপ পাসওয়ার্ড", "Backup password")) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    val plain = BackupCrypto.decrypt(fileText, password)
                    val data = plain?.let { BackupJson.decode(it) }
                    if (data == null) error = L.t(lang,
                        "ব্যাকআপ খোলা যায়নি। পাসওয়ার্ড বা ফাইল ভুল।",
                        "Backup could not be opened. Wrong password or file.")
                    else onBackupRestored(data)
                }, enabled = fileText.isNotBlank() && password.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald)) {
                    Text(L.t(lang, "ফিরিয়ে আনুন", "Restore"), fontWeight = FontWeight.Bold)
                }
            }
            if (error.isNotBlank()) item { Text(error, color = Red500) }
        }
    }
}


/** First impression: brand hero, promise, 3 steps, trust chips. */
@Composable
private fun WelcomeScreen(lang: String, onLanguage: (String) -> Unit,
    onAdd: () -> Unit, onSkip: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = lang == "en", onClick = { onLanguage("en") },
                label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = lang == "bn", onClick = { onLanguage("bn") },
                label = { Text("বাংলা") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        Spacer(Modifier.height(18.dp))
        TDMark(120.dp)
        Spacer(Modifier.height(18.dp))
        Text("TalkDak টকডাক", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Ink50)
        Spacer(Modifier.height(6.dp))
        // English first, Bangla smaller second (owner law 2026-12-24).
        Text("Your call, your provider, your phone.",
            color = Emerald400, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center)
        Text("আপনার কল, আপনার প্রোভাইডার, আপনার ফোন।",
            color = Ink400, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp))
        Text(L.t(lang, "SIM-এর পাশে সব IP-কল অ্যাকাউন্ট, এক ডায়ালারে।",
                "Every IP-call account beside your SIM, one dialer."),
            color = Ink400, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(22.dp))
        listOf(
            "1" to L.t(lang, "দেশ ও প্রোভাইডার বাছুন", "Pick country & provider"),
            "2" to L.t(lang, "নম্বর + পাসওয়ার্ড দিন", "Enter number + password"),
            "3" to L.t(lang, "কল করুন, ব্লুটুথ হেডসেট নাম ধরে", "Call, Bluetooth headset by name"),
        ).forEach { (n, label) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Emerald400),
                    contentAlignment = Alignment.Center) {
                    Text(n, color = OnEmerald, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text(label, color = Ink50, fontSize = 17.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrustChip(L.t(lang, "চিরকাল ফ্রি", "Free forever"))
            TrustChip(L.t(lang, "পাসওয়ার্ড আপনার কাছেই", "No credential custody"))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrustChip("Bluetooth ✓")
            TrustChip(L.t(lang, "কোনো বিজ্ঞাপন নেই", "No ads"))
        }
        Spacer(Modifier.height(26.dp))
        Button(onClick = onAdd, shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
            modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Text(L.t(lang, "অ্যাকাউন্ট যোগ করুন", "Add my account"),
                fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onSkip, modifier = Modifier.height(52.dp)) {
            Text(L.t(lang, "আগে SIM দিয়ে ডায়াল করুন", "Dial with SIM first"), color = Ink400)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DialpadScreen(
    packs: List<CountryPack>,
    lang: String,
    initialNumber: String,
    selected: SipAccountConfig?,
    accounts: List<SipAccountConfig>,
    regState: ConnectResult?,
    defaultRoute: String = "ask",
    lastNumber: String? = null,
    voicemailNumber: String = "",
    voicemailCount: Int = 0,
    speedDial: Map<String, String> = emptyMap(),
    dialpadStyle: DialpadStyle = DialpadStyle.CLASSIC,
    networkHint: String = "",
    onAccounts: () -> Unit,
    onCall: (String, CallRoute) -> Unit,
) {
    var number by remember { mutableStateOf(initialNumber) }
    var route by remember(selected?.id, defaultRoute) {
        mutableStateOf<CallRoute>(when (defaultRoute) {
            "sim1" -> CallRoute.Sim1
            "sim2" -> CallRoute.Sim2
            else -> selected?.let { CallRoute.Sip(it.id) } ?: CallRoute.Sim1
        })
    }
    val haptics = LocalHapticFeedback.current
    val detected = remember(number) { PresetParser.detectByNumber(number, packs) }
    val emergency = EmergencyNumbers.isEmergency(number)
    // Responsive dialpad (owner defect: *,0,# + Call clipped on Pixel 7).
    // Short screens get smaller keys; the middle scrolls; Call/backspace
    // live in a sticky bottom bar that is always visible.
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxHeight < 800.dp
    val veryCompact = maxHeight < 700.dp
    val keySize = when { veryCompact -> 56.dp; compact -> 64.dp; else -> 76.dp }
    val keyFont = when { veryCompact -> 24.sp; compact -> 26.sp; else -> 30.sp }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp,
        vertical = if (compact) 10.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()) {
            TDMark(if (compact) 32.dp else 40.dp)
            Spacer(Modifier.width(10.dp))
            Text("TalkDak টকডাক", fontSize = if (compact) 20.sp else 24.sp,
                fontWeight = FontWeight.Bold, color = Ink50, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            if (networkHint.isNotBlank()) {
                Text(networkHint, color = Amber400, fontSize = 12.sp, maxLines = 1,
                    softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
        // Account identity card: who will place this call, live state honest.
        Surface(onClick = onAccounts, shape = RoundedCornerShape(16.dp), color = Navy900,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "Calling account. Tap to manage accounts." }) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                AvatarInitial(when (val r = route) {
                    CallRoute.Sim1 -> "1"; CallRoute.Sim2 -> "2"
                    is CallRoute.Sip -> accounts.firstOrNull { it.id == r.accountId }
                        ?.providerName ?: selected?.providerName ?: "T"
                }, if (compact) 38.dp else 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(when (val r = route) {
                        CallRoute.Sim1 -> "SIM1"; CallRoute.Sim2 -> "SIM2"
                        is CallRoute.Sip -> accounts.firstOrNull { it.id == r.accountId }
                            ?.identityLabel ?: selected?.identityLabel
                            ?: stringResource(R.string.no_account_yet)
                    }, color = Ink50, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(L.t(lang, "এই অ্যাকাউন্ট থেকে কল যাবে", "Calls go from this account"),
                        color = Ink400, fontSize = 13.sp)
                }
                if (route is CallRoute.Sip) when (regState?.state) {
                    RegistrationState.ONLINE -> StatusPill("Online", Emerald400, pulsing = true)
                    RegistrationState.REGISTERING -> StatusPill("Connecting…", Amber400)
                    RegistrationState.FAILED -> StatusPill("Failed", Red500)
                    else -> StatusPill("Offline", Ink400)
                }
            }
        }
        // Fixed-height notice area: typing must never shift the keypad.
        Box(Modifier.fillMaxWidth().height(if (compact) 34.dp else 48.dp), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (detected != null && number.isNotEmpty()) {
            Text("${detected.nameEn} · ${detected.nameLocal} ${detected.prefixes.firstOrNull() ?: ""}",
                color = Ink400, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
        regState?.takeIf { it.state == RegistrationState.FAILED && route is CallRoute.Sip }?.let {
            Text(it.plainMessage, color = Red500, fontSize = 14.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        }
        }
        FlowRow(Modifier.padding(vertical = if (compact) 4.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            FilterChip(selected = route == CallRoute.Sim1,
                onClick = { route = CallRoute.Sim1 }, label = { Text("SIM1") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = route == CallRoute.Sim2,
                onClick = { route = CallRoute.Sim2 }, label = { Text("SIM2") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = route is CallRoute.Sip,
                onClick = { selected?.let { route = CallRoute.Sip(it.id) } },
                label = { Text(selected?.identityLabel ?: "SIP") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        if (accounts.size > 1 && route is CallRoute.Sip) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                accounts.forEach { account ->
                    FilterChip(
                        selected = (route as? CallRoute.Sip)?.accountId == account.id,
                        onClick = { route = CallRoute.Sip(account.id) },
                        label = { Text(account.identityLabel) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(if (compact) 40.dp else 56.dp), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (emergency) {
            Text(L.t(lang, "জরুরি নম্বর, SIM দিয়ে যাবে, কখনো SIP নয়।",
                "Emergency number, goes via SIM, never SIP."),
                color = Amber400, textAlign = TextAlign.Center)
        }
        if (number.isEmpty() && (lastNumber != null || voicemailNumber.isNotBlank())) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lastNumber != null) FilterChip(selected = false,
                    onClick = { number = lastNumber },
                    label = { Text(L.t(lang, "আবার কল: ", "Redial: ") + lastNumber) }, modifier = Modifier.heightIn(min = 48.dp))
                if (voicemailNumber.isNotBlank()) FilterChip(selected = false,
                    onClick = { onCall(voicemailNumber, route) },
                    label = { Text(L.t(lang, "ভয়েসমেইল", "Voicemail") +
                        if (voicemailCount > 0) " ($voicemailCount)" else "") }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        val clipboard = LocalClipboardManager.current
        if (number.isEmpty()) {
            TextButton(onClick = {
                clipboard.getText()?.text?.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                    ?.let { if (it.isNotBlank()) number = it }
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text(L.t(lang, "নম্বর বসান (পেস্ট)", "Paste number"), color = Emerald400) }
        }
        }
        }
        Text(number.ifEmpty { L.t(lang, "নম্বর", "Number") },
            fontSize = if (compact) 34.sp else 44.sp, fontWeight = FontWeight.Bold,
            color = if (number.isEmpty()) Ink400 else Ink50,
            textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (compact) 6.dp else 14.dp)
                .semantics { contentDescription = "Number to call: $number" })
        val keys = listOf(
            "1" to "", "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
            "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
            "*" to "", "0" to "+", "#" to "")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)) {
                row.forEach { (k, sub) ->
                    DialKey(k, sub, keySize, keyFont, dialpadStyle,
                        onPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            number += k
                        },
                        onLongPress = {
                            // Speed dial 2-9 = favourites in order; 1 = voicemail.
                            val target = when {
                                k == "1" && voicemailNumber.isNotBlank() -> voicemailNumber
                                else -> Parity.speedDialNumber(speedDial, k)
                            }
                            if (target != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCall(target, route)
                            }
                        })
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        }
        } // scrollable middle ends; sticky call bar below always visible
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)) {
            Box(Modifier.size(if (compact) 56.dp else 64.dp).clip(CircleShape)
                .combinedClickable(
                    onClick = { number = number.dropLast(1) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        number = ""
                    })
                .semantics { contentDescription = "Delete digit. Long press clears all." },
                contentAlignment = Alignment.Center) {
                Text("⌫", fontSize = 26.sp, color = Ink50)
            }
            val callSource = rememberPressSource()
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (DialRules.isCallable(number) || emergency) onCall(number, route)
                },
                enabled = number.isNotBlank() &&
                    (route !is CallRoute.Sip || selected != null || emergency),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
                interactionSource = callSource,
                modifier = Modifier.height(if (compact) 60.dp else 68.dp).width(200.dp).pressScale(callSource),
            ) {
                Text("☎  " + L.t(lang, "কল করুন", "Call"), fontSize = 21.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        if (selected == null && route is CallRoute.Sip) {
            Text(L.t(lang, "SIP কলের জন্য আগে অ্যাকাউন্ট যোগ করুন (অ্যাকাউন্ট ট্যাব)। SIM কল এখনই চলবে।",
                "Add an account first for SIP calls (Accounts tab). SIM calls work now."),
                color = Amber400, textAlign = TextAlign.Center, maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp))
        }
    }
    }
}

/** One dialpad key. Own @Composable so press-scale/Surface never sit
 *  inside a destructuring forEach lambda (CI #16 compile failure). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialKey(key: String, sub: String, size: androidx.compose.ui.unit.Dp = 76.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 30.sp,
    style: DialpadStyle = DialpadStyle.CLASSIC,
    onPress: () -> Unit, onLongPress: () -> Unit) {
    val source = rememberPressSource()
    val shape = when (style) {
        DialpadStyle.CLASSIC -> CircleShape
        DialpadStyle.ROUND -> RoundedCornerShape(size * 0.32f)
        DialpadStyle.GLASS -> RoundedCornerShape(size * 0.5f)
    }
    val fill = when (style) {
        DialpadStyle.CLASSIC -> Navy800
        DialpadStyle.ROUND -> Navy900
        DialpadStyle.GLASS -> Ink50.copy(alpha = 0.10f)
    }
    Surface(shape = shape, color = fill,
        modifier = Modifier.size(size).pressScale(source)
            .then(if (style == DialpadStyle.CLASSIC) Modifier
                else Modifier.border(1.dp, Emerald400.copy(alpha = 0.45f), shape))
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = onPress,
                onLongClick = onLongPress)
            .semantics { contentDescription = "Key $key" }) {
        Column(Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(key, fontSize = fontSize, fontWeight = FontWeight.Bold, color = Ink50)
            if (sub.isNotEmpty()) Text(sub, fontSize = 10.sp, color = Ink400,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CountryScreen(packs: List<CountryPack>, lang: String,
    onBack: () -> Unit, onManual: () -> Unit, onPick: (CountryPack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← " + L.t(lang, "পেছনে", "Back")) }
            Text(stringResource(R.string.choose_country), fontSize = 22.sp,
                fontWeight = FontWeight.Bold, color = Ink50, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(packs.filter { it.providers.isNotEmpty() },
                key = { _, p -> p.code }) { index, p ->
                val empty = p.providers.isEmpty()
                Button(onClick = { onPick(p) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .itemEntrance(index),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Ink50)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("${p.nameEn} · ${p.nameLocal}", fontSize = 17.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (empty)
                            L.t(lang, "শীঘ্রই আসছে, এখন ম্যানুয়াল সেটআপ ব্যবহার করুন",
                                "Coming soon, use manual setup for now")
                            else "${p.providers.size} " +
                                L.t(lang, "প্রোভাইডার", "providers"),
                            color = if (empty) Amber400 else Ink400, fontSize = 13.sp)
                    }
                }
            }
        }
        // Manual door always visible: no country is a dead end.
        OutlinedButton(onClick = onManual,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)) {
            Text(L.t(lang, "ম্যানুয়াল সেটআপ, যেকোনো প্রোভাইডার",
                "Manual setup, any provider"), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProviderScreen(
    pack: CountryPack?,
    lang: String,
    onBack: () -> Unit,
    onPick: (ProviderPreset) -> Unit,
    onManual: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← " + L.t(lang, "পেছনে", "Back")) }
            Text(stringResource(R.string.choose_provider), fontSize = 22.sp,
                fontWeight = FontWeight.Bold, color = Ink50, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
        }
        pack?.let {
            Text("${it.nameEn} · ${it.nameLocal}", color = Ink400, fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        }
        val providers = pack?.providers ?: emptyList()
        if (providers.isEmpty()) {
            EmptyState(
                L.t(lang, "এই দেশের প্রোভাইডার শীঘ্রই আসছে",
                    "Providers for this country are coming soon"),
                L.t(lang, "অপেক্ষা করতে হবে না, ম্যানুয়াল সেটআপে যেকোনো SIP অ্যাকাউন্ট এখনই যোগ করুন।",
                    "No need to wait, add any SIP account now with manual setup."))
            Button(onClick = onManual, shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
                modifier = Modifier.fillMaxWidth().height(60.dp)) {
                Text(L.t(lang, "ম্যানুয়াল সেটআপ শুরু করুন", "Start manual setup"),
                    fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(providers, key = { _, p -> p.id }) { index, p ->
                    Button(onClick = { onPick(p) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .itemEntrance(index),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                        Column(Modifier.fillMaxWidth()) {
                            Text("${p.nameEn} · ${p.nameLocal}", fontSize = 18.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.prefixes.joinToString(" ") +
                                if (p.verification != Verification.VERIFIED)
                                    " · " + stringResource(R.string.settings_unconfirmed) else "",
                                color = if (p.verification == Verification.VERIFIED) Emerald400 else Amber400)
                        }
                    }
                }
            }
            OutlinedButton(onClick = onManual,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)) {
                Text(stringResource(R.string.not_listed), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Verified preset: number+password only. Candidate/listed/manual:
 *  server/port/transport/domain fields prefilled from candidate evidence
 *  and editable, candidate can never one-tap, owner confirms settings. */
@Composable
private fun LoginScreen(
    provider: ProviderPreset?,
    manualMode: Boolean,
    provisioning: Provisioning? = null,
    regStates: Map<String, ConnectResult>,
    onSaveAndConnect: (SipAccountConfig) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit = onDone,
) {
    val context = LocalContext.current
    val oneTap = provider?.canOneTapLogin == true && !manualMode
    var username by remember { mutableStateOf(provisioning?.username ?: "") }
    var password by remember { mutableStateOf("") }
    var providerName by remember {
        mutableStateOf(provisioning?.providerName ?: provider?.let { "${it.nameEn} ${it.nameLocal}" } ?: "")
    }
    var server by remember {
        mutableStateOf(provisioning?.server ?: provider?.sipServer ?: provider?.candidateServer ?: "")
    }
    var domain by remember {
        mutableStateOf(provisioning?.domain ?: provider?.sipDomain ?: provider?.candidateServer ?: "")
    }
    var port by remember {
        mutableStateOf((provisioning?.port ?: provider?.port ?: provider?.candidatePort)?.toString() ?: "")
    }
    var transport by remember {
        mutableStateOf(provisioning?.transport ?: provider?.transport ?: provider?.candidateTransport ?: "udp")
    }
    var rechargeUrl by remember { mutableStateOf(provisioning?.rechargeUrl ?: provider?.rechargeUrl ?: "") }
    var savedId by remember { mutableStateOf<String?>(null) }
    val result = savedId?.let { regStates[it] }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← Back / পেছনে") }
            Text(
                if (manualMode) "Manual setup / ম্যানুয়াল সেটআপ"
                else provider?.let { "${it.nameEn} · ${it.nameLocal}" } ?: "",
                fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink50,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        if (!oneTap) {
            Text(
                if (server.isBlank())
                    "Settings are not confirmed yet, fields below are blank. " +
                        "Enter them exactly from your provider app. / " +
                        "সেটিংস এখনো নিশ্চিত নয়, ঘরগুলো খালি। প্রোভাইডার অ্যাপ থেকে হুবহু বসান।"
                else
                    "Settings are prefilled from public evidence and editable. " +
                        "Confirm them from your provider app before connecting. / " +
                        "সেটিংস আগে থেকে দেওয়া, বদলানো যাবে। সংযোগের আগে প্রোভাইডার অ্যাপ থেকে যাচাই করুন।",
                color = Amber400, modifier = Modifier.padding(vertical = 10.dp),
            )
        }
        if (transport.lowercase() == "udp") {
            Text(if (server.isBlank())
                "Transport is UDP by default, which is unencrypted. " +
                    "Confirm with your provider, if they give TLS, choose TLS below. / " +
                    "UDP ডিফল্ট, এনক্রিপশন নেই। প্রোভাইডার TLS দিলে নিচে TLS বাছুন।"
                else stringResource(R.string.unencrypted_warning),
                color = Amber400, modifier = Modifier.padding(vertical = 6.dp))
        }
        OutlinedTextField(username, { username = it },
            label = { Text(stringResource(R.string.login_number)) },
            supportingText = {
                provider?.usernameFormat?.let { fmt ->
                    Text("Format / ফরম্যাট: $fmt")
                }
            },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(password, { password = it },
            label = { Text(stringResource(R.string.login_password)) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth())

        if (!oneTap) {
            Spacer(Modifier.height(10.dp))
            if (manualMode) {
                OutlinedTextField(providerName, { providerName = it },
                    label = { Text("Provider name / প্রোভাইডারের নাম") },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(server, { server = it },
                label = { Text("SIP server / SIP সার্ভার") },
                placeholder = { Text("e.g. sip.provider.com") },
                supportingText = { Text("From your provider app. / প্রোভাইডার অ্যাপ থেকে নিন।") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(domain, { domain = it },
                label = { Text("Domain (optional) / ডোমেইন (ঐচ্ছিক)") },
                supportingText = { Text("Leave blank to use the SIP server above. " +
                    "Only fill if your provider gives a separate domain. / " +
                    "খালি রাখলে উপরের সার্ভারই ব্যবহার হবে।") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(port, { port = it.filter { c -> c.isDigit() } },
                label = { Text("Port / পোর্ট") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("udp", "tcp", "tls").forEach { t ->
                    FilterChip(selected = transport == t, onClick = { transport = t },
                        label = { Text(t.uppercase()) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(rechargeUrl, { rechargeUrl = it },
            label = { Text("Balance / recharge link (optional) / ব্যালেন্স লিংক (ঐচ্ছিক)") },
            modifier = Modifier.fillMaxWidth())
        Text("Link opens the provider page. TalkDak never holds money. / লিংক প্রোভাইডারের পেজ খুলবে। TalkDak টাকা রাখে না।",
            color = Ink400, fontSize = 13.sp)
        provider?.helpUrl?.takeIf { it.startsWith("https://") }?.let { help ->
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(help))) }
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Provider setup help / প্রোভাইডারের সেটআপ সাহায্য") }
        }
        Spacer(Modifier.height(16.dp))
        } // scrollable fields end; connect stays visible below
        Button(
            onClick = {
                val config = SipAccountConfig(
                    id = savedId ?: UUID.randomUUID().toString(),
                    providerId = provider?.id ?: "manual",
                    providerName = providerName.ifBlank { provider?.nameEn ?: "SIP" },
                    username = username.trim(),
                    password = password,
                    domain = (if (oneTap) provider?.sipDomain
                        else domain.trim().ifBlank { server.trim() })
                        ?: server.trim(),
                    server = (if (oneTap) provider?.sipServer else server.trim()) ?: "",
                    port = if (oneTap) provider?.port else port.toIntOrNull(),
                    transport = if (oneTap) provider?.transport ?: "tls" else transport,
                    rechargeUrl = rechargeUrl.trim().takeIf {
                        it.startsWith("https://") },
                )
                savedId = config.id
                onSaveAndConnect(config)
            },
            enabled = username.isNotBlank() && password.isNotBlank() &&
                (oneTap || server.isNotBlank()),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
            modifier = Modifier.fillMaxWidth().height(60.dp),
        ) {
            Text(stringResource(R.string.connect), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        result?.let {
            Text(it.plainMessage, modifier = Modifier.padding(top = 16.dp),
                color = when (it.state) {
                    RegistrationState.ONLINE -> Emerald400
                    RegistrationState.FAILED -> Red500
                    else -> Ink400
                })
            if (it.state == RegistrationState.ONLINE) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Done / হয়ে গেছে", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AccountsScreen(
    accounts: List<SipAccountConfig>,
    selectedId: String?,
    regStates: Map<String, ConnectResult>,
    onSelect: (String) -> Unit,
    onReconnect: (SipAccountConfig) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← Back / পেছনে") }
            Text("SIP accounts / SIP অ্যাকাউন্ট", fontSize = 22.sp,
                fontWeight = FontWeight.Bold, color = Ink50, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
        }
        Text("Beside SIM1 / SIM2. Tap a card to make it active. / SIM1/SIM2-এর পাশে। সক্রিয় করতে কার্ডে ট্যাপ করুন।",
            color = Ink400, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        if (accounts.isEmpty()) {
            EmptyState("No SIP account yet / এখনো SIP অ্যাকাউন্ট নেই",
                "Add your provider account, number + password. It sits beside SIM1/SIM2, always visible. / প্রোভাইডার অ্যাকাউন্ট যোগ করুন, নম্বর + পাসওয়ার্ড।")
            Button(onClick = onAdd, shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = OnEmerald),
                modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text(stringResource(R.string.add_account), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(accounts, key = { _, a -> a.id }) { index, account ->
                val state = regStates[account.id]
                val active = account.id == selectedId
                Surface(onClick = { onSelect(account.id) },
                    shape = RoundedCornerShape(16.dp), color = Navy900,
                    modifier = Modifier.fillMaxWidth().itemEntrance(index).semantics {
                        contentDescription = "Account ${account.identityLabel}" }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarInitial(account.providerName, 52.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(account.identityLabel, fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold, color = Ink50)
                                Text("${account.server} · ${account.transport.uppercase()}",
                                    color = Ink400, fontSize = 13.sp)
                            }
                            when (state?.state) {
                                RegistrationState.ONLINE -> StatusPill("Online", Emerald400, pulsing = true)
                                RegistrationState.REGISTERING -> StatusPill("Connecting…", Amber400)
                                RegistrationState.FAILED -> StatusPill("Failed", Red500)
                                else -> StatusPill("Offline", Ink400)
                            }
                        }
                        if (active) Text("✓ Active / সক্রিয়", color = Emerald400,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp))
                        state?.takeIf { it.state == RegistrationState.FAILED }?.let {
                            Text(it.plainMessage, color = Red500, fontSize = 13.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                        Row {
                            account.rechargeUrl?.let { url ->
                                TextButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url))) }
                                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Balance / ব্যালেন্স") }
                            }
                            TextButton(onClick = { onReconnect(account) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Reconnect / আবার সংযোগ")
                            }
                            TextButton(onClick = { onDelete(account.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Delete / মুছুন", color = Red500)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(84.dp)) }
        }
    }
    if (accounts.isNotEmpty()) {
        FloatingActionButton(onClick = onAdd, containerColor = Emerald400, contentColor = OnEmerald,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).size(64.dp)
                .semantics { contentDescription = "Add account" }) {
            Text("+", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
    }
}

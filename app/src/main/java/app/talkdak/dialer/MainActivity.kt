package app.talkdak.dialer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.talkdak.dialer.account.AccountStore
import app.talkdak.dialer.account.CallLogEntry
import app.talkdak.dialer.account.CallLogStore
import app.talkdak.dialer.core.*
import app.talkdak.dialer.preset.*
import app.talkdak.dialer.ui.*
import java.util.UUID

private enum class Screen { DIALPAD, COUNTRIES, PROVIDERS, LOGIN, ACCOUNTS, CALLLOG }

class MainActivity : ComponentActivity() {
    private lateinit var engine: LinphoneSipEngine
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Incoming call must show over lock screen.
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        }
        requestCallPermissions()
        engine = LinphoneSipEngine(this)
        engine.start()
        setContent { TalkDakTheme { TalkDakApp(engine) } }
    }

    private fun requestCallPermissions() {
        val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 31) wanted += Manifest.permission.BLUETOOTH_CONNECT
        if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
        val missing = wanted.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
    }

    override fun onDestroy() { engine.stop(); super.onDestroy() }
}

/** Full-screen incoming notification (USE_FULL_SCREEN_INTENT).
 *  TODO(device-proof): OEM behaviour varies; per-OEM guidance owed. */
object IncomingCallNotifier {
    private const val CHANNEL = "incoming_calls"
    private const val ID = 1001

    fun show(context: Context, caller: String, accountLabel: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Incoming calls / ইনকামিং কল",
                NotificationManager.IMPORTANCE_HIGH)
        )
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("incoming", true)
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Incoming call / ইনকামিং কল")
            .setContentText("$caller · $accountLabel")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setFullScreenIntent(pending, true)
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
        runCatching { nm.notify(ID, notification) }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }
}

@Composable
private fun TalkDakApp(engine: LinphoneSipEngine) {
    val context = LocalContext.current
    val packs = remember { PresetRepository(context).loadPacks() }
    val accountStore = remember { AccountStore(context) }
    val callLogStore = remember { CallLogStore(context) }

    var screen by remember { mutableStateOf(Screen.DIALPAD) }
    var pack by remember { mutableStateOf<CountryPack?>(null) }
    var provider by remember { mutableStateOf<ProviderPreset?>(null) }
    var manualMode by remember { mutableStateOf(false) }
    var accounts by remember { mutableStateOf(accountStore.loadAccounts()) }
    var selectedId by remember { mutableStateOf(accountStore.selectedId()) }
    var regStates by remember { mutableStateOf<Map<String, ConnectResult>>(emptyMap()) }
    var callState by remember { mutableStateOf(CallUiState()) }
    var routes by remember { mutableStateOf<List<AudioRoute>>(emptyList()) }
    var logEntries by remember { mutableStateOf(callLogStore.load()) }
    var lastLoggedKey by remember { mutableStateOf("") }

    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()

    DisposableEffect(engine) {
        engine.setListener(object : SipEngineListener {
            override fun onRegistration(result: ConnectResult) {
                regStates = regStates + (result.accountId to result)
            }
            override fun onCallState(state: CallUiState) {
                val previous = callState
                callState = state
                routes = engine.audioRoutes()
                if (state.phase == CallPhase.INCOMING) {
                    IncomingCallNotifier.show(context, state.remoteNumber, state.accountLabel)
                } else {
                    IncomingCallNotifier.cancel(context)
                }
                if ((state.phase == CallPhase.ENDED || state.phase == CallPhase.FAILED) &&
                    previous.isActive
                ) {
                    val key = "${state.startedAtMs}-${state.remoteNumber}"
                    if (key != lastLoggedKey) {
                        lastLoggedKey = key
                        val status = when {
                            state.phase == CallPhase.FAILED -> "failed"
                            state.incoming && previous.phase == CallPhase.INCOMING -> "missed"
                            state.incoming -> "answered"
                            else -> "outgoing"
                        }
                        callLogStore.add(CallLogEntry(
                            atMs = if (state.startedAtMs > 0) state.startedAtMs
                                else System.currentTimeMillis(),
                            remoteNumber = state.remoteNumber,
                            accountLabel = state.accountLabel,
                            incoming = state.incoming,
                            status = status,
                            durationSec = state.durationSec,
                        ))
                        logEntries = callLogStore.load()
                    }
                }
            }
        })
        // Re-register saved accounts beside SIM on launch.
        accounts.forEach { engine.connectAccount(it) }
        onDispose { engine.setListener(null) }
    }

    Surface(Modifier.fillMaxSize(), color = Navy950) {
        when {
            callState.phase == CallPhase.INCOMING -> IncomingCallScreen(
                state = callState,
                onAnswer = { engine.answer() },
                onDecline = { engine.decline() },
            )
            callState.isActive -> InCallScreen(
                state = callState,
                cleartextTransport = accounts
                    .firstOrNull { it.id == callState.accountId }?.isCleartext == true,
                routes = routes,
                onRefreshRoutes = { routes = engine.audioRoutes() },
                onPickRoute = { engine.setAudioRoute(it); routes = engine.audioRoutes() },
                onMute = { engine.setMuted(it) },
                onHold = { engine.setHeld(it) },
                onDtmf = { engine.sendDtmf(it) },
                onHangUp = { engine.hangUp() },
            )
            else -> when (screen) {
                Screen.DIALPAD -> DialpadScreen(
                    packs = packs,
                    selected = selected,
                    regState = selected?.let { regStates[it.id] },
                    onAccounts = { screen = Screen.ACCOUNTS },
                    onAddAccount = { screen = Screen.COUNTRIES },
                    onCallLog = { logEntries = callLogStore.load(); screen = Screen.CALLLOG },
                    onCall = { number ->
                        selected?.let { engine.call(it.id, DialRules.normalise(number)) }
                    },
                )
                Screen.COUNTRIES -> CountryScreen(packs) { pack = it; screen = Screen.PROVIDERS }
                Screen.PROVIDERS -> ProviderScreen(
                    pack = pack,
                    onPick = { provider = it; manualMode = false; screen = Screen.LOGIN },
                    onManual = { provider = null; manualMode = true; screen = Screen.LOGIN },
                )
                Screen.LOGIN -> LoginScreen(
                    provider = provider,
                    manualMode = manualMode,
                    regStates = regStates,
                    onSaveAndConnect = { config ->
                        accountStore.upsert(config)
                        accounts = accountStore.loadAccounts()
                        selectedId = config.id
                        accountStore.setSelectedId(config.id)
                        engine.connectAccount(config)
                    },
                    onDone = { screen = Screen.DIALPAD },
                )
                Screen.ACCOUNTS -> AccountsScreen(
                    accounts = accounts,
                    selectedId = selected?.id,
                    regStates = regStates,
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
                    },
                    onAdd = { screen = Screen.COUNTRIES },
                    onBack = { screen = Screen.DIALPAD },
                )
                Screen.CALLLOG -> CallLogScreen(
                    entries = logEntries,
                    onBack = { screen = Screen.DIALPAD },
                    onCallBack = { number ->
                        selected?.let { engine.call(it.id, DialRules.normalise(number)) }
                    },
                )
            }
        }
    }
}

@Composable
private fun DialpadScreen(
    packs: List<CountryPack>,
    selected: SipAccountConfig?,
    regState: ConnectResult?,
    onAccounts: () -> Unit,
    onAddAccount: () -> Unit,
    onCallLog: () -> Unit,
    onCall: (String) -> Unit,
) {
    var number by remember { mutableStateOf("") }
    var route by remember { mutableStateOf("SIP") }
    val detected = remember(number) { PresetParser.detectByNumber(number, packs) }
    Column(Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("TalkDak টকডাক", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink50)
        Spacer(Modifier.height(12.dp))
        // Account identity chip: provider + number + honest state.
        AssistChip(onClick = onAccounts, label = {
            Text(
                when {
                    selected != null -> selected.identityLabel + when (regState?.state) {
                        RegistrationState.ONLINE -> " · Online"
                        RegistrationState.REGISTERING -> " · Connecting…"
                        RegistrationState.FAILED -> " · Failed"
                        else -> ""
                    }
                    detected != null -> "${detected.nameLocal} ${detected.prefixes.firstOrNull() ?: ""}"
                    else -> stringResource(R.string.no_account_yet)
                }
            )
        })
        regState?.takeIf { it.state == RegistrationState.FAILED }?.let {
            Text(it.plainMessage, color = Red500, fontSize = 14.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        // SIM1 / SIM2 / SIP chooser: SIP account sits beside SIM.
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SIM1", "SIM2", "SIP").forEach { r ->
                FilterChip(selected = route == r, onClick = { route = r }, label = { Text(r) })
            }
        }
        if (route != "SIP") {
            Text("SIM calling needs default-dialer role (later phase). SIP is ready now. / SIM কল পরে আসবে। SIP এখনই প্রস্তুত।",
                color = Amber400, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Text(number.ifEmpty { stringResource(R.string.dial_hint) },
            fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink50,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
        val keys = listOf("1","2","3","4","5","6","7","8","9","*","0","#")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { k ->
                    Button(onClick = { number += k }, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50),
                        modifier = Modifier.size(72.dp)) {
                        Text(k, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { number = number.dropLast(1) }) { Text("⌫", fontSize = 20.sp) }
            Button(
                onClick = { if (DialRules.isCallable(number)) onCall(number) },
                enabled = selected != null && route == "SIP",
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950),
                modifier = Modifier.height(64.dp).width(180.dp),
            ) {
                Text(stringResource(R.string.call), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onAddAccount) { Text(stringResource(R.string.add_account)) }
            TextButton(onClick = onCallLog) { Text("Call log / কল লগ") }
        }
    }
}

@Composable
private fun CountryScreen(packs: List<CountryPack>, onPick: (CountryPack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(stringResource(R.string.choose_country), fontSize = 24.sp,
            fontWeight = FontWeight.Bold, color = Ink50)
        LazyColumn {
            items(packs) { p ->
                Button(onClick = { onPick(p) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Text("${p.nameLocal} / ${p.nameEn} · ${p.providers.size} providers")
                }
            }
        }
    }
}

@Composable
private fun ProviderScreen(
    pack: CountryPack?,
    onPick: (ProviderPreset) -> Unit,
    onManual: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(stringResource(R.string.choose_provider), fontSize = 24.sp,
            fontWeight = FontWeight.Bold, color = Ink50)
        LazyColumn {
            items(pack?.providers ?: emptyList()) { p ->
                Button(onClick = { onPick(p) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = Ink50)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("${p.nameLocal} · ${p.nameEn}", fontSize = 18.sp)
                        Text(p.prefixes.joinToString(" ") +
                            if (p.verification != Verification.VERIFIED)
                                " · " + stringResource(R.string.settings_unconfirmed) else "",
                            color = if (p.verification == Verification.VERIFIED) Emerald400 else Amber400)
                    }
                }
            }
        }
        TextButton(onClick = onManual) { Text(stringResource(R.string.not_listed)) }
    }
}

/** Verified preset: number+password only. Candidate/listed/manual:
 *  server/port/transport/domain fields prefilled from candidate evidence
 *  and editable — candidate can never one-tap, owner confirms settings. */
@Composable
private fun LoginScreen(
    provider: ProviderPreset?,
    manualMode: Boolean,
    regStates: Map<String, ConnectResult>,
    onSaveAndConnect: (SipAccountConfig) -> Unit,
    onDone: () -> Unit,
) {
    val oneTap = provider?.canOneTapLogin == true && !manualMode
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var providerName by remember {
        mutableStateOf(provider?.let { "${it.nameLocal} ${it.nameEn}" } ?: "")
    }
    var server by remember {
        mutableStateOf(provider?.sipServer ?: provider?.candidateServer ?: "")
    }
    var domain by remember {
        mutableStateOf(provider?.sipDomain ?: provider?.candidateServer ?: "")
    }
    var port by remember {
        mutableStateOf((provider?.port ?: provider?.candidatePort)?.toString() ?: "")
    }
    var transport by remember {
        mutableStateOf(provider?.transport ?: provider?.candidateTransport ?: "udp")
    }
    var savedId by remember { mutableStateOf<String?>(null) }
    val result = savedId?.let { regStates[it] }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(
            if (manualMode) "Manual setup / ম্যানুয়াল সেটআপ"
            else provider?.let { "${it.nameLocal} · ${it.nameEn}" } ?: "",
            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink50,
        )
        if (!oneTap) {
            Text(
                "Settings are prefilled from public evidence and editable. " +
                    "Confirm them from your provider app before connecting. / " +
                    "সেটিংস আগে থেকে দেওয়া, বদলানো যাবে। সংযোগের আগে প্রোভাইডার অ্যাপ থেকে যাচাই করুন।",
                color = Amber400, modifier = Modifier.padding(vertical = 10.dp),
            )
        }
        if (transport.lowercase() == "udp") {
            Text(stringResource(R.string.unencrypted_warning), color = Amber400,
                modifier = Modifier.padding(vertical = 6.dp))
        }
        OutlinedTextField(username, { username = it },
            label = { Text(stringResource(R.string.login_number)) },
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
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(domain, { domain = it },
                label = { Text("Domain / ডোমেইন") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(port, { port = it.filter { c -> c.isDigit() } },
                label = { Text("Port / পোর্ট") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("udp", "tcp", "tls").forEach { t ->
                    FilterChip(selected = transport == t, onClick = { transport = t },
                        label = { Text(t.uppercase()) })
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                val config = SipAccountConfig(
                    id = savedId ?: UUID.randomUUID().toString(),
                    providerId = provider?.id ?: "manual",
                    providerName = providerName.ifBlank { provider?.nameEn ?: "SIP" },
                    username = username.trim(),
                    password = password,
                    domain = (if (oneTap) provider?.sipDomain else domain.trim())
                        ?: server.trim(),
                    server = (if (oneTap) provider?.sipServer else server.trim()) ?: "",
                    port = if (oneTap) provider?.port else port.toIntOrNull(),
                    transport = if (oneTap) provider?.transport ?: "tls" else transport,
                )
                savedId = config.id
                onSaveAndConnect(config)
            },
            enabled = username.isNotBlank() && password.isNotBlank() &&
                (oneTap || server.isNotBlank()),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950),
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
        TextButton(onClick = onDone) { Text("Back / পেছনে") }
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
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back / পেছনে") }
            Text("SIP accounts / SIP অ্যাকাউন্ট", fontSize = 22.sp,
                fontWeight = FontWeight.Bold, color = Ink50)
        }
        Text("Beside SIM1 / SIM2. Tap to make active. / SIM1/SIM2-এর পাশে। সক্রিয় করতে ট্যাপ করুন।",
            color = Ink400, fontSize = 14.sp)
        LazyColumn {
            items(accounts) { account ->
                val state = regStates[account.id]
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                ) {
                    Button(
                        onClick = { onSelect(account.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (account.id == selectedId) Emerald600 else Navy800,
                            contentColor = Ink50,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(account.identityLabel, fontSize = 18.sp,
                                fontWeight = FontWeight.Bold)
                            Text(
                                "${account.server} · ${account.transport.uppercase()}" +
                                    when (state?.state) {
                                        RegistrationState.ONLINE -> " · Online"
                                        RegistrationState.REGISTERING -> " · Connecting…"
                                        RegistrationState.FAILED -> " · Failed"
                                        else -> ""
                                    },
                                color = Ink400, fontSize = 14.sp,
                            )
                        }
                    }
                    Row {
                        TextButton(onClick = { onReconnect(account) }) {
                            Text("Reconnect / আবার সংযোগ")
                        }
                        TextButton(onClick = { onDelete(account.id) }) {
                            Text("Delete / মুছুন", color = Red500)
                        }
                    }
                }
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(stringResource(R.string.add_account), fontWeight = FontWeight.Bold)
        }
    }
}

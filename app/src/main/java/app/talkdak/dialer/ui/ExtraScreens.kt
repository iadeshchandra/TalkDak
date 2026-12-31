package app.talkdak.dialer.ui

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.talkdak.dialer.contacts.ContactEntry
import app.talkdak.dialer.contacts.ContactsRepository
import app.talkdak.dialer.core.*
import app.talkdak.dialer.settings.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← Back") }
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink50,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(12.dp))
}

/** Contacts: optional permission, search, tap = route chooser with identity. */
@Composable
fun ContactsScreen(
    lang: String,
    accounts: List<SipAccountConfig>,
    routeMemory: Map<String, String>,
    favourites: List<Favourite> = emptyList(),
    onToggleFavourite: (Favourite) -> Unit = {},
    onBack: () -> Unit,
    onCall: (String, CallRoute) -> Unit,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var chooserFor by remember { mutableStateOf<ContactEntry?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }
    LaunchedEffect(granted) {
        if (granted) contacts = withContext(Dispatchers.IO) {
            ContactsRepository.load(context)
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        ScreenHeader(L.t(lang, "যোগাযোগ", "Contacts"), onBack)
        if (!granted) {
            Text(L.t(lang,
                "যোগাযোগ দেখতে অনুমতি লাগবে। অনুমতি ছাড়াও ডায়ালার পুরোপুরি কাজ করে।",
                "Contacts need permission. The dialer works fully without it."),
                color = Ink400)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { launcher.launch(Manifest.permission.READ_CONTACTS) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950)) {
                Text(L.t(lang, "যোগাযোগের অনুমতি দিন", "Allow contacts"), fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedTextField(query, { query = it },
                label = { Text(L.t(lang, "খুঁজুন (নাম বা নম্বর)", "Search name or number")) },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            if (favourites.isNotEmpty() && query.isBlank()) {
                SectionHeader(L.t(lang, "পছন্দের", "Favourites"))
                favourites.forEach { fav ->
                    Surface(onClick = { chooserFor = ContactEntry(fav.name, fav.number) },
                        shape = RoundedCornerShape(16.dp), color = Navy800,
                        modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("★", color = Amber400, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(fav.name, fontWeight = FontWeight.Bold, color = Ink50)
                                Text(fav.number, color = Ink400, fontSize = 14.sp)
                            }
                            Text("☎", color = Emerald400, fontSize = 20.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                SectionHeader(L.t(lang, "সব যোগাযোগ", "All contacts"))
            }
            val shown = ContactsRepository.search(contacts, query)
            if (shown.isEmpty()) {
                EmptyState(L.t(lang, "কোনো যোগাযোগ পাওয়া যায়নি", "No contacts found"),
                    L.t(lang, "নাম বা নম্বর দিয়ে খুঁজুন।", "Search by name or number."))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(shown, key = { _, c -> c.number + c.name }) { index, contact ->
                    val remembered = RouteMemory.recall(routeMemory, contact.number)
                    Surface(onClick = { chooserFor = contact },
                        shape = RoundedCornerShape(16.dp), color = Navy900,
                        modifier = Modifier.fillMaxWidth().itemEntrance(index)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarInitial(contact.name, 50.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(contact.name, fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold, color = Ink50)
                                Text(contact.number + when (remembered) {
                                    CallRoute.Sim1 -> " · SIM1"
                                    CallRoute.Sim2 -> " · SIM2"
                                    is CallRoute.Sip -> " · " + (accounts
                                        .firstOrNull { it.id == remembered.accountId }
                                        ?.identityLabel ?: "SIP")
                                    null -> ""
                                }, color = Ink400, fontSize = 14.sp)
                            }
                            TextButton(onClick = {
                                onToggleFavourite(Favourite(contact.name, contact.number))
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (Parity.isFavourite(favourites, contact.number)) "★" else "☆",
                                    color = Amber400, fontSize = 22.sp)
                            }
                            Text("☎", color = Emerald400, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }

    chooserFor?.let { contact ->
        AlertDialog(
            onDismissRequest = { chooserFor = null },
            title = { Text("${contact.name}\n${contact.number}") },
            text = {
                Column {
                    if (EmergencyNumbers.isEmergency(contact.number)) {
                        Text(L.t(lang, "জরুরি নম্বর, সবসময় SIM দিয়ে যাবে।",
                            "Emergency number, always goes via SIM."), color = Amber400)
                    }
                    RouteButtons(lang, accounts) { route ->
                        chooserFor = null; onCall(contact.number, route)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { chooserFor = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(L.t(lang, "বাতিল", "Cancel"))
                }
            },
        )
    }
}

@Composable
fun RouteButtons(lang: String, accounts: List<SipAccountConfig>, onPick: (CallRoute) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onPick(CallRoute.Sim1) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("SIM1")
        }
        Button(onClick = { onPick(CallRoute.Sim2) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("SIM2")
        }
        accounts.forEach { account ->
            Button(onClick = { onPick(CallRoute.Sip(account.id)) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Ink50)) {
                Text("SIP · ${account.identityLabel}")
            }
        }
        if (accounts.isEmpty()) {
            Text(L.t(lang, "কোনো SIP অ্যাকাউন্ট নেই।", "No SIP account yet."), color = Ink400)
        }
    }
}

/** Diagnostics: why didn't it ring, registration, network, battery, BT. */
@Composable
fun DiagnosticsScreen(
    lang: String,
    accounts: List<SipAccountConfig>,
    regStates: Map<String, ConnectResult>,
    onBack: () -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val network = remember(refresh) { networkLabel(context) }
    val batteryOk = remember(refresh) {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val btDevices = remember(refresh) { bluetoothNames(context) }
    var btGranted by remember(refresh) { mutableStateOf(
        Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED) }
    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { ok ->
        btGranted = ok; if (ok) refresh++
    }
    val oem = Build.MANUFACTURER.lowercase()
    val notifOk = remember(refresh) {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        nm?.areNotificationsEnabled() == true &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED)
    }
    val fullScreenOk = remember(refresh) {
        if (Build.VERSION.SDK_INT >= 34) {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.canUseFullScreenIntent() == true
        } else true
    }
    val ringIssues = RingReliability.issues(
        hasAccount = accounts.isNotEmpty(),
        anyOnline = regStates.values.any { it.state == RegistrationState.ONLINE },
        notificationsAllowed = notifOk,
        fullScreenAllowed = fullScreenOk,
        batteryExempt = batteryOk,
        networkOnline = networkLabel(context) != "No internet / ইন্টারনেট নেই")

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        ScreenHeader(L.t(lang, "সমস্যা নির্ণয়", "Diagnostics"), onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                DiagCard(L.t(lang, "অ্যাকাউন্ট অবস্থা", "Account state")) {
                    if (accounts.isEmpty()) Text(
                        L.t(lang, "কোনো SIP অ্যাকাউন্ট নেই।", "No SIP account yet."), color = Ink400)
                    accounts.forEach { account ->
                        val state = regStates[account.id]
                        Text(account.identityLabel, fontWeight = FontWeight.Bold, color = Ink50)
                        Text(state?.plainMessage ?: L.t(lang, "অবস্থা অজানা", "State unknown"),
                            color = when (state?.state) {
                                RegistrationState.ONLINE -> Emerald400
                                RegistrationState.FAILED -> Red500
                                else -> Amber400
                            })
                    }
                }
            }
            item {
                DiagCard(L.t(lang, "স্ক্রিন বন্ধ থাকলে কল বাজবে তো?",
                    "Will it ring with the screen off?")) {
                    if (ringIssues.isEmpty()) {
                        Text(L.t(lang,
                            "✓ সব ঠিক আছে। TalkDak নিবন্ধিত থাকে, স্ক্রিন বন্ধ থাকলেও কল বাজা উচিত।",
                            "✓ All ready. TalkDak stays registered, calls should ring with the screen off."),
                            color = Emerald400)
                    } else {
                        ringIssues.forEach { issue ->
                            Text("⚠ " + when (issue) {
                                RingReliability.Issue.NO_ACCOUNT -> L.t(lang,
                                    "কোনো SIP অ্যাকাউন্ট যোগ করা নেই।",
                                    "No SIP account added yet.")
                                RingReliability.Issue.NOT_ONLINE -> L.t(lang,
                                    "অ্যাকাউন্ট অনলাইন নয়, নিচে কারণ দেখুন।",
                                    "Account is not online, see the reason below.")
                                RingReliability.Issue.NO_NETWORK -> L.t(lang,
                                    "ইন্টারনেট নেই।",
                                    "No internet connection.")
                                RingReliability.Issue.NOTIFICATIONS_OFF -> L.t(lang,
                                    "নোটিফিকেশন বন্ধ, ইনকামিং কল দেখা যাবে না। সেটিংসে TalkDak-এর নোটিফিকেশন চালু করুন।",
                                    "Notifications are off, incoming calls cannot show. Allow TalkDak notifications in Settings.")
                                RingReliability.Issue.FULL_SCREEN_OFF -> L.t(lang,
                                    "পূর্ণ-স্ক্রিন কলের অনুমতি বন্ধ। নিচের বোতামে চালু করুন।",
                                    "Full-screen call permission is off. Turn it on with the button below.")
                                RingReliability.Issue.BATTERY_RESTRICTED -> L.t(lang,
                                    "ব্যাটারি সীমা চালু আছে, নিচের ব্যাটারি অংশ দেখুন।",
                                    "Battery restriction is on, see the battery section below.")
                            }, color = Amber400)
                        }
                        if (!fullScreenOk && Build.VERSION.SDK_INT >= 34) {
                            Button(onClick = {
                                runCatching {
                                    context.startActivity(Intent(
                                        android.provider.Settings
                                            .ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                        android.net.Uri.parse(
                                            "package:" + context.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                Text(L.t(lang, "পূর্ণ-স্ক্রিন কল চালু করুন",
                                    "Allow full-screen calls"))
                            }
                        }
                        if (!notifOk) {
                            Button(onClick = {
                                runCatching {
                                    context.startActivity(Intent(
                                        android.provider.Settings
                                            .ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(android.provider.Settings
                                            .EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                Text(L.t(lang, "নোটিফিকেশন চালু করুন",
                                    "Allow notifications"))
                            }
                        }
                    }
                }
            }
            item {
                DiagCard(L.t(lang, "নেটওয়ার্ক", "Network")) {
                    Text(network, color = Ink50)
                }
            }
            item {
                DiagCard(L.t(lang, "ব্যাটারি, কল না বাজার প্রধান কারণ", "Battery, top reason calls don't ring")) {
                    Text(if (batteryOk)
                        L.t(lang, "✓ TalkDak ব্যাটারি সীমা থেকে মুক্ত। ইনকামিং কল বাজা উচিত।",
                            "✓ TalkDak is exempt from battery limits. Incoming should ring.")
                    else L.t(lang,
                        "⚠ ব্যাটারি অপ্টিমাইজেশন চালু, স্ক্রিন বন্ধ থাকলে কল নাও বাজতে পারে।",
                        "⚠ Battery optimisation is on, calls may not ring with screen off."),
                        color = if (batteryOk) Emerald400 else Amber400)
                    Text(oemGuidance(lang, oem), color = Ink400)
                    if (!batteryOk) {
                        Button(onClick = onOpenBatterySettings,
                            modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Text(L.t(lang, "ব্যাটারি সেটিংস খুলুন", "Open battery settings"))
                        }
                    }
                }
            }
            item {
                DiagCard("Bluetooth") {
                    if (!btGranted) {
                        Text(L.t(lang,
                            "হেডসেটের নাম দেখতে ব্লুটুথ অনুমতি লাগবে।",
                            "Bluetooth permission is needed to show headset names."),
                            color = Amber400)
                        Button(onClick = {
                            btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Text(L.t(lang, "ব্লুটুথ অনুমতি দিন", "Allow Bluetooth"))
                        }
                    } else if (btDevices.isEmpty()) Text(L.t(lang,
                        "কোনো ব্লুটুথ ডিভাইস দেখা যাচ্ছে না। হেডসেট জোড়া (pair) করা আছে তো?",
                        "No Bluetooth devices seen. Is the headset paired?"), color = Amber400)
                    btDevices.forEach { Text("Bluetooth: $it", color = Ink50) }
                }
            }
            item {
                Button(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(L.t(lang, "আবার পরীক্ষা করুন", "Check again"))
                }
            }
        }
    }
}

@Composable
private fun DiagCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Navy900,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title)
            content()
        }
    }
}

private fun networkLabel(context: Context): String {
    val cm = context.getSystemService(ConnectivityManager::class.java)
        ?: return "Unknown / অজানা"
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        ?: return "No internet / ইন্টারনেট নেই"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data / মোবাইল ডেটা"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Connected / সংযুক্ত"
    }
}

private fun bluetoothNames(context: Context): List<String> = runCatching {
    if (Build.VERSION.SDK_INT >= 31 && ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        ?: return emptyList()
    adapter.bondedDevices?.mapNotNull { it.name }?.sorted() ?: emptyList()
}.getOrDefault(emptyList())

private fun oemGuidance(lang: String, oem: String): String = when {
    "xiaomi" in oem || "redmi" in oem || "poco" in oem -> L.t(lang,
        "Xiaomi: Settings → Apps → TalkDak → Battery saver → No restrictions; Autostart চালু করুন।",
        "Xiaomi: Settings → Apps → TalkDak → Battery saver → No restrictions; enable Autostart.")
    "samsung" in oem -> L.t(lang,
        "Samsung: Settings → Apps → TalkDak → Battery → Unrestricted; Sleeping apps থেকে সরান।",
        "Samsung: Settings → Apps → TalkDak → Battery → Unrestricted; remove from Sleeping apps.")
    "oppo" in oem || "realme" in oem || "oneplus" in oem || "vivo" in oem -> L.t(lang,
        "Oppo/Realme/Vivo/OnePlus: Settings → Battery → TalkDak → Allow background activity; Auto-start চালু করুন।",
        "Oppo/Realme/Vivo/OnePlus: Settings → Battery → TalkDak → Allow background activity; enable Auto-start.")
    "huawei" in oem || "honor" in oem -> L.t(lang,
        "Huawei/Honor: Settings → Apps → TalkDak → Battery → Manage manually → সব চালু করুন।",
        "Huawei/Honor: Settings → Apps → TalkDak → Battery → Manage manually → enable all.")
    else -> L.t(lang,
        "Settings → Apps → TalkDak → Battery → Unrestricted বাছুন, যাতে স্ক্রিন বন্ধ থাকলেও কল বাজে।",
        "Settings → Apps → TalkDak → Battery → Unrestricted, so calls ring with screen off.")
}

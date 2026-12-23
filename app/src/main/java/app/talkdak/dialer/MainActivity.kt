package app.talkdak.dialer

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
import app.talkdak.dialer.core.ConnectResult
import app.talkdak.dialer.core.LinphoneSipEngine
import app.talkdak.dialer.core.RegistrationState
import app.talkdak.dialer.preset.CountryPack
import app.talkdak.dialer.preset.DialRules
import app.talkdak.dialer.preset.PresetParser
import app.talkdak.dialer.preset.PresetRepository
import app.talkdak.dialer.preset.ProviderPreset
import app.talkdak.dialer.preset.Verification
import app.talkdak.dialer.ui.*

private enum class Screen { DIALPAD, COUNTRIES, PROVIDERS, LOGIN }

class MainActivity : ComponentActivity() {
    private lateinit var engine: LinphoneSipEngine
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = LinphoneSipEngine(this)
        engine.start()
        setContent { TalkDakTheme { TalkDakApp(engine) } }
    }
    override fun onDestroy() { engine.stop(); super.onDestroy() }
}

@Composable
private fun TalkDakApp(engine: LinphoneSipEngine) {
    val context = LocalContext.current
    val packs = remember { PresetRepository(context).loadPacks() }
    var screen by remember { mutableStateOf(Screen.DIALPAD) }
    var pack by remember { mutableStateOf<CountryPack?>(null) }
    var provider by remember { mutableStateOf<ProviderPreset?>(null) }
    var accountLabel by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = Navy950) {
        when (screen) {
            Screen.DIALPAD -> DialpadScreen(packs, accountLabel,
                onAddAccount = { screen = Screen.COUNTRIES },
                onCall = { number -> engine.call(DialRules.normalise(number)) })
            Screen.COUNTRIES -> CountryScreen(packs) { pack = it; screen = Screen.PROVIDERS }
            Screen.PROVIDERS -> ProviderScreen(pack) { provider = it; screen = Screen.LOGIN }
            Screen.LOGIN -> LoginScreen(engine, provider) { label ->
                accountLabel = label; screen = Screen.DIALPAD
            }
        }
    }
}

@Composable
private fun DialpadScreen(packs: List<CountryPack>, accountLabel: String?,
                          onAddAccount: () -> Unit, onCall: (String) -> Unit) {
    var number by remember { mutableStateOf("") }
    var route by remember { mutableStateOf("SIP") }
    val detected = remember(number) { PresetParser.detectByNumber(number, packs) }
    Column(Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("TalkDak টকডাক", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink50)
        Spacer(Modifier.height(12.dp))
        // Provider chip: which account will call
        AssistChip(onClick = onAddAccount, label = {
            Text(accountLabel ?: detected?.let { "${it.nameLocal} ${it.prefixes.firstOrNull() ?: ""}" }
                ?: stringResource(R.string.no_account_yet))
        })
        // SIM1 / SIM2 / SIP chooser (placeholder UI; default-dialer role later)
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SIM1", "SIM2", "SIP").forEach { r ->
                FilterChip(selected = route == r, onClick = { route = r }, label = { Text(r) })
            }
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
                        modifier = Modifier.size(76.dp)) {
                        Text(k, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { number = number.dropLast(1) }) { Text("⌫", fontSize = 20.sp) }
            Button(onClick = { if (DialRules.isCallable(number)) onCall(number) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950),
                modifier = Modifier.height(64.dp).width(180.dp)) {
                Text(stringResource(R.string.call), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onAddAccount) { Text(stringResource(R.string.add_account)) }
    }
}

@Composable
private fun CountryScreen(packs: List<CountryPack>, onPick: (CountryPack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(stringResource(R.string.choose_country), fontSize = 24.sp,
            fontWeight = FontWeight.Bold, color = Ink50)
        LazyColumn {
            items(packs) { p ->
                ListItem(headlineContent = { Text("${p.nameLocal} · ${p.nameEn}") },
                    supportingContent = { Text("${p.providers.size} providers") },
                    modifier = Modifier.fillMaxWidth())
                Button(onClick = { onPick(p) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${p.nameLocal} / ${p.nameEn}")
                }
            }
        }
    }
}

@Composable
private fun ProviderScreen(pack: CountryPack?, onPick: (ProviderPreset) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(stringResource(R.string.choose_provider), fontSize = 24.sp,
            fontWeight = FontWeight.Bold, color = Ink50)
        LazyColumn {
            items(pack?.providers ?: emptyList()) { p ->
                Button(onClick = { onPick(p) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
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
        TextButton(onClick = { /* manual setup screen: next step */ }) {
            Text(stringResource(R.string.not_listed))
        }
    }
}

@Composable
private fun LoginScreen(engine: LinphoneSipEngine, provider: ProviderPreset?,
                        onConnected: (String) -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ConnectResult?>(null) }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(provider?.let { "${it.nameLocal} · ${it.nameEn}" } ?: "",
            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink50)
        if (provider?.isCleartext == true) {
            Text(stringResource(R.string.unencrypted_warning), color = Amber400,
                modifier = Modifier.padding(vertical = 12.dp))
        }
        OutlinedTextField(username, { username = it },
            label = { Text(stringResource(R.string.login_number)) },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it },
            label = { Text(stringResource(R.string.login_password)) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            if (provider != null) engine.connect(provider, username, password) { r ->
                result = r
                if (r.state == RegistrationState.ONLINE) {
                    onConnected("${provider.nameLocal} $username")
                }
            }
        }, enabled = username.isNotBlank() && password.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald400, contentColor = Navy950),
            modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text(stringResource(R.string.connect), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        result?.let {
            Text(it.plainMessage, modifier = Modifier.padding(top = 16.dp),
                color = when (it.state) {
                    RegistrationState.ONLINE -> Emerald400
                    RegistrationState.FAILED -> Red500
                    else -> Ink400
                })
        }
    }
}

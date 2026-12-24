# TalkDak Phase 1 — Android scaffold (started 2026-12-24)

Owner approved Phase 1 start 2026-12-24 00:04 +06. This is a
compile-plausible scaffold, **not a compiled or device-proven app**: the
build VM has no Java/Android SDK, so nothing here is claimed compiled.
First proof = CI assemble + owner phone test (real Bangla Call call,
mid-call Bluetooth switch by name, screen-off ring).

## Versions and evidence

| Piece | Version | Why / evidence |
|---|---|---|
| Linphone SDK | `org.linphone.no-video:linphone-sdk-android:5.5.46` | Official Maven repo https://download.linphone.org/maven_repository ; no-video flavour per Linphone wiki (smaller AAR, voice-first); 5.5.46 directory dated 2026-12-03 on download.linphone.org. Wiki: https://wiki.linphone.org/xwiki/wiki/public/view/Lib/Getting%20started/Android/ |
| minSdk | 28 | Linphone AAR needs Android 9+ (msAAudio plugin) |
| compile/target SDK | 35 | Recent stable platform; Play target requirement era |
| AGP / Kotlin / Compose BOM | 8.7.3 / 2.0.21 / 2024.12.01 | Known-stable matched set; bump only with CI green |
| Package | `app.talkdak.dialer` | Provisional until Play listing |
| Flavours | `play` (FCM later), `foss` (.foss suffix, F-Droid-clean) | Architecture law |

Linphone API shapes used (official docs): `Factory.instance().createCore(null,null,context)`,
`core.start()`, `createAuthInfo` + `createAccountParams` + `addAccount`,
`core.extendedAudioDevices` (complete list, Bluetooth by name),
`call.outputAudioDevice/inputAudioDevice`, CoreService foreground service
`org.linphone.core.tools.service.CoreService` (phoneCall type),
`androidx.media` for audio focus.

## What is real vs stub

Real:
- Gradle project, flavours, manifest with justified minimal permissions
  (no SMS, no READ_CALL_LOG, no CAMERA)
- Preset model/parser over the repo's own `data/providers/*.json`,
  bundled via sourceSets assets (single source of truth, no copy drift)
- Prefix auto-detect, dial rules, verification tiers, candidate-vs-verified
  honesty (candidate presets cannot one-tap login, UDP warning shown)
- Compose UI: dialpad (huge numerals, provider chip, SIM1/SIM2/SIP chooser
  placeholder), country → provider → number+password login, connect-test
  state UI that never fakes ONLINE
- Linphone engine wrapper behind `SipEngine` interface: start/stop,
  registration attempt for verified presets, call/hangup, audio-route
  list + set by device id/name
- Unit tests: preset parsing, tiers, prefix detect, dial rules

Stub / owed (named, not hidden):
- Registration state callback (`AccountListener`) not wired: state stays
  REGISTERING until device proof; error→plain-Bangla mapping owed
- No verified provider yet: Bangla Call is candidate
  (sip.sarkercommunication.com UDP 5060) until owner confirms settings
- In-call screen, incoming-call UI/full-screen intent, contacts, call log,
  default-dialer role, Keystore credential storage, QR provisioning,
  manual-provider form, elder mode, light theme: not built
- No gradle wrapper jar (needs Gradle to generate): CI must use
  gradle/actions/setup-gradle or wrapper is generated on first dev machine
- App icon: locked TD + calling handset adaptive icon (2026-12-24)

## CI workflow change needed (browser/owner upload)

Connector cannot push `.github/workflows/*`. Replace ci.yml with:

```yaml
name: CI
on:
  push:
    branches: [main]
  pull_request:
jobs:
  validate:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Validate provider presets JSON
        run: |
          for f in data/providers/*.json data/design-tokens.json; do
            python3 -m json.tool "$f" > /dev/null || exit 1
          done
      - name: Check required foundation files
        run: |
          for f in README.md LICENSE CONTRIBUTING.md SECURITY.md docs/ARCHITECTURE.md docs/ROADMAP.md; do
            test -s "$f" || { echo "missing $f"; exit 1; }
          done
  android:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: 8.9
      - name: Unit tests
        run: gradle :app:testPlayDebugUnitTest --stacktrace
      - name: Assemble debug APKs (play + foss)
        run: gradle :app:assemblePlayDebug :app:assembleFossDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: talkdak-debug-apks
          path: app/build/outputs/apk/**/debug/*.apk
```

## Phase 1 finish batch (2026-12-24, code-complete, device proof open)

Implemented locally, NOT pushed in this batch, compile proof = next CI:
- Registration wiring: CoreListenerStub.onAccountRegistrationStateChanged
  + per-account AccountListenerStub; ONLINE only on SDK Ok; failures mapped
  to plain Bangla+English (401 password, 408 server silent, DNS, TLS...)
  in core/Messages.kt, unit-tested. Never fakes ONLINE.
- Manual/custom account path: candidate/listed/manual providers get
  editable server/domain/port/transport fields prefilled from candidate
  evidence (Bangla Call sip.sarkercommunication.com:5060 UDP) — candidate
  still cannot one-tap; owner confirms settings, then connects. Verified
  presets stay number+password only.
- Multi-account: AccountStore persistence beside SIM1/SIM2, selected
  account, reconnect/delete, re-register on launch. Passwords only as
  Android Keystore AES-256-GCM ciphertext (account/AccountStore.kt);
  no plaintext at rest, allowBackup=false.
- In-call screen (ui/CallScreens.kt): account identity (provider+number)
  always, audio route picker by headset name (Bluetooth/wired/earpiece/
  speaker), auto-route to connected Bluetooth unless user picked,
  mute/hold/DTMF keypad/hangup, honest encryption label (SRTP on/off/
  checking; UDP amber). TLS accounts request SRTP; UDP stays cleartext
  and says so.
- Incoming: full-screen notification (USE_FULL_SCREEN_INTENT) +
  showWhenLocked/turnScreenOn activity, answer/decline screen with
  caller number + account identity.
- Own SIP call log (no READ_CALL_LOG): answered/missed/failed/outgoing
  with account identity, tap to call back.
- Runtime permissions requested: RECORD_AUDIO, BLUETOOTH_CONNECT,
  POST_NOTIFICATIONS.

Still stub / device-proof owed:
- Everything above needs owner phone proof: real Bangla Call registration
  + call, mid-call Bluetooth switch by name, screen-off incoming ring,
  SRTP negotiation, OEM battery behaviour.
- No verified provider yet (Bangla Call candidate until owner confirms).
- Contacts, default-dialer SIM calling, QR provisioning, encrypted
  backup/restore, elder mode, light theme: not built.
- Compile risks for CI: Linphone listener override signatures
  (nullable state params), Call.microphoneMuted/duration/params.account
  property shapes, Reason.Declined, inviteAddressWithParams — all from
  official docs/tutorials but uncompiled locally (no Java in VM).

## Next steps to first APK on owner's phone

1. Push scaffold (approval card), upload CI yaml via browser, CI green.
2. Fix first-compile errors honestly from CI log (expected: Linphone API
   drift, Compose imports) until APK artifact exists.
3. Owner confirms Bangla Call server/port/transport from NoxSIP settings
   (never password) → first verified preset → real registration test.
4. Wire AccountListener + in-call screen + Bluetooth route picker UI.
5. Owner device proof: real call, mid-call Bluetooth switch, screen-off ring.

## Finish-the-app batch (2026-12-24, code-complete, device proof open)

Owner order: finish the app first, then test. Implemented locally, NOT
pushed in this batch, compile proof = next CI. No new dependencies.

- Contacts (ui/ExtraScreens.kt, contacts/ContactsRepository.kt): optional
  READ_CONTACTS asked in-app only; core works without. Search name/number,
  tap opens SIM1/SIM2/SIP-account chooser with account identity, choice
  remembered per contact (settings/SettingsStore.kt + core/Routes.kt).
- Default-dialer role (core/SimCaller.kt): RoleManager ROLE_DIALER request
  from Settings, ACTION_DIAL tel: intent in manifest, SIM1/SIM2 calls via
  TelecomManager.placeCall with the SIM's PhoneAccountHandle (CALL_PHONE
  asked in-app). Emergency numbers (999/112/911/…) ALWAYS hand to the
  system dialer — never SIP, overriding any remembered route; unit-tested.
  Honest scope: full InCallService UI for SIM calls is not built; the role
  request may be refused by Android until that lands — device proof owed.
- Provisioning: talkdak://add deep link handled on cold + warm start,
  paste-code import (QR scan NOT built — no camera dep added; paste is the
  honest path, stated in-app). Codes never carry passwords.
- Encrypted backup (account/Backup.kt): PBKDF2-HMAC-SHA256 150k ->
  AES-256-GCM, export via share sheet or file picker, import via file or
  paste + password. Wrong password = null, never partial. Unit-tested.
- Elder mode: persisted toggle, 130% font scale via LocalDensity.
- Diagnostics: per-account registration state, network type,
  battery-optimisation status + per-OEM guidance (Xiaomi/Samsung/
  Oppo-family/Huawei/generic) BN+EN, paired Bluetooth names, re-check.
- Settings: BN/EN language toggle (persisted; nav/settings/diagnostics/
  contacts honour it, older screens remain bilingual), elder mode,
  default-dialer, diagnostics, backup, import, about/AGPL/donations
  placeholder stated honestly (no fake button).
- Balance/recharge link-out: user-entered URL per account (login field +
  provisioning param), shown on account card, opens provider page.
  Link-out only, never custody.
- Polish: bottom navigation (Dial/Contacts/Log/Accounts/Settings, all
  working), empty states, notice bar, no dead controls.

Compile risks (uncompiled locally, no Java in VM): RoleManager/Telecom
APIs (minSdk 28 guards present), ActivityResultContracts.CreateDocument,
NavigationBar/AlertDialog Material3 shapes, LocalDensity override,
ContactsContract query. Pure logic (backup crypto, route memory,
emergency, provisioning) is unit-tested in FinishBatchTest.

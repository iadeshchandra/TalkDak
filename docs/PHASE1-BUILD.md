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
- App icon: none yet (wordmark direction in docs/DESIGN.md)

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

## Next steps to first APK on owner's phone

1. Push scaffold (approval card), upload CI yaml via browser, CI green.
2. Fix first-compile errors honestly from CI log (expected: Linphone API
   drift, Compose imports) until APK artifact exists.
3. Owner confirms Bangla Call server/port/transport from NoxSIP settings
   (never password) → first verified preset → real registration test.
4. Wire AccountListener + in-call screen + Bluetooth route picker UI.
5. Owner device proof: real call, mid-call Bluetooth switch, screen-off ring.

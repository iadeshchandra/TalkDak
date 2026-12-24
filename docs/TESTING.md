# TalkDak easy APK testing

Same system as Message Alarm Pro (spec:
`apk-testing-system/APK-TESTING-SYSTEM-SPEC.md`). Cost $0.
Every push to `main` produces three ways to test:

1. **Browser test link (Appetize)** — tap link, app runs in virtual
   Android phone, no download. Link never changes; each build updates
   the app behind it. UI/flow only — Bluetooth, real SIP call, and
   screen-off ring need a real phone.
2. **Installable debug APK artifact** — real phone test. Pinned debug
   signing, updates install in place.
3. **Signed release APK artifact** — production key, same every time,
   installs over previous version.

Unit tests run first; failure = no APK. Green run = tests passed +
APKs built + browser link updated (verify Appetize step returned a
public key — green step alone is not proof).

## Flavours

TalkDak has `play` + `foss` flavours. CI builds:
`assemblePlayDebug`, `assembleFossDebug`, and signed
`assemblePlayRelease` (release APK:
`app/build/outputs/apk/play/release/app-play-release.apk`).
Appetize uploads the play debug APK. Debug and release keys differ —
switching between them on one phone needs uninstall first. Bump
`versionCode`/`versionName` on release-worthy builds.

## One-tap phone test

1. Latest green CI run: https://github.com/iadeshchandra/TalkDak/actions
2. Download artifact, unzip, tap APK, Install.
3. Updates install in place after first pinned build.

## Repository secrets (Settings → Secrets and variables → Actions)

| Secret | Value |
|---|---|
| `TD_KEYSTORE_BASE64` | release keystore file, base64 |
| `TD_KEYSTORE_PASSWORD` | keystore password |
| `TD_KEY_ALIAS` | `talkdak-release` |
| `TD_KEY_PASSWORD` | key password (same as store) |
| `APPETIZE_API_TOKEN` | Appetize API token (Developer role) |
| `APPETIZE_PUBLIC_KEY` | after first upload; keeps link permanent |

Secret values never in chat, code, or logs. Release signing config
reads `TD_KEYSTORE_PATH` (decoded by CI) + `TD_KEYSTORE_PASSWORD` /
`TD_KEY_ALIAS` / `TD_KEY_PASSWORD`, or local gitignored
`keystore.properties`. No keystore = loud `TD WARNING` + debug-key
fallback; never distribute that APK. Proof real key used: release
log shows keystore decoded and no `TD WARNING`.

Keystore generated once, owner keeps file in two places + password in
password manager. Losing it = app can never update under same
identity. `.gitignore` covers `*.keystore`, `*.jks`, `*.p12`,
`keystore.properties`; only exception is tracked public
`debug.keystore.b64` (debug-only).

## Appetize notes

POST multipart + `X-API-KEY` header for create and update
(update URL adds `/<publicKey>`). Never print full response
(contains privateKey) — redact with `jq 'del(.privateKey)'`.
Free plan 30 streaming minutes/month shared across apps, resets 1st.
Browser link: `https://appetize.io/app/<publicKey>` once first
upload lands; save key as `APPETIZE_PUBLIC_KEY` secret.

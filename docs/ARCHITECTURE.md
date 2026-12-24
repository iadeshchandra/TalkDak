# TalkDak — Architecture (Phase 0 decisions)

Status: decisions locked 2026-12-23, before first code. Changes need a
recorded reason in this file.

## Core

- **Own build on Linphone SDK** (Belledonne), AGPL-3.0-or-later for the whole
  app. No proprietary edition, ever.
- Kotlin + Jetpack Compose, Material 3. minSdk 26, targetSdk current.
- Proposed package id: `app.talkdak.dialer` (provisional until Play listing).
- Flavours from the start: `play` (FCM) and `foss` (UnifiedPush / background
  registration, F-Droid-clean). No proprietary analytics or ads in either.

## Non-negotiable laws

1. **No server holds user SIP credentials.** Push designs that need our
   server to log in as the user are rejected permanently.
2. **TLS + SRTP mandatory**, no silent cleartext fallback. UDP only behind an
   explicit "my provider requires it" warning.
3. **No minutes, no wallet, no balance custody.** Recharge = deep link out.
4. **No SMS permission, ever.** Core dialer works without READ_CALL_LOG;
   the optional default-dialer role unlocks unified SIM+SIP log.
5. **Never hijack emergency calls.**
6. **Recording consent-first**: off by default, on-screen notice, per-country
   setting. (Phase 3.)

## Layers

- `sip/` — thin wrapper over Linphone SDK: accounts, registration, calls,
  media encryption policy. Nothing UI-shaped leaks in.
- `telecom/` — Android Telecom integration: ConnectionService,
  CallRedirectionService (optional default-dialer role), audio routing.
  **Bluetooth P0 lives here**: route picker (earpiece / speaker / wired /
  each Bluetooth device by name), auto-route to connected headset, route
  survives hold/swap and Wi-Fi↔mobile switch. APIs: Telecom
  `setAudioRoute(ROUTE_BLUETOOTH)`, `CallEndpoint` (API 34+),
  `AudioManager.setCommunicationDevice`.
- `data/` — accounts and presets. SIP/TURN passwords AES-256-GCM with
  Android Keystore key, decrypted in memory only. `allowBackup=false`.
  Encrypted export/import with PBKDF2-derived key.
- `ui/` — Compose screens, English-first strings (en default, bn second, hi next),
  elder-mode tokens, TalkBack-complete.

## Provider presets

Preset = data, not code: `data/providers.json`. A preset carries display
name (bn/en), number prefix, SIP domain/server, transport, codec order, and
setup help link. **Server values are verified per provider before shipping —
never guessed.** See PROVIDER-PRESETS.md for the verification matrix.

## Testing law

CI from commit one: build + unit tests + lint. No zero-test start.
Phase 1 is done only when the owner makes a real Bangla Call IP call,
switches to a Bluetooth headset mid-call by name, and incoming rings with
the screen off, on his own phone.

## Desktop (owner decision 2026-12-23)

PC users get TalkDak too — Windows, macOS, Linux. Design for it from Phase 0
so Android work is never thrown away:

- Shared core boundary: SIP accounts, provider presets, call state, and
  security policy live behind the `sip/` wrapper, UI-free. Android Telecom
  and desktop audio/tray code are platform shells around the same core.
- Route: Linphone SDK exists for desktop as well as Android, so the desktop
  app is a native shell on the same engine — not a web wrapper. A pure
  browser/Electron SIP client would need a WebRTC gateway server between the
  user and BD providers, which breaks the no-server, no-custody law.
- Desktop shell candidates, decided at Phase 5 with evidence: Kotlin
  Multiplatform + Compose Desktop (shares UI/logic with Android) first
  choice; Tauri + native core as fallback. Electron rejected unless evidence
  overturns it (weight, audio routing control).
- Desktop features: system tray, global hotkey to answer/dial, click-to-call
  `tel:`/`sip:` links, headset/Bluetooth device picker by name, same Bangla
  provider presets, same TLS+SRTP mandatory policy, credentials in OS
  keychain (Windows Credential Manager / macOS Keychain / Secret Service).
- Sequence: Android MVP first (owner's Bluetooth pain is on phone), desktop
  companion after Phase 3 parity. Architecture keeps the door open; the
  roadmap does not let desktop delay the phone release.

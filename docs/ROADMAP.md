# TalkDak — Roadmap

## Phase 0 — Foundations (started 2026-12-23)

- [x] Name locked: TalkDak টকডাক; availability screen (domain/GitHub/Play/web)
- [ ] Domain registration (owner money decision): talkdak.app, then .com
- [ ] Trademark formal searches: BD DPDT + India IP India, classes 9 + 38
- [x] Public repo, AGPL-3.0, README (bn+en), architecture, preset model
- [ ] CI: build + unit tests + lint on every push
- [x] Design system: warm SyncOps emerald/navy, Bangla typography, elder mode (docs/DESIGN.md + data/design-tokens.json)
- [ ] Provider preset verification: Bangla Call candidate sip.sarkercommunication.com UDP 5060 from public evidence, owner confirmation owed
- [ ] Credit/collaboration conversation with NoxSIP author (no code copied)

## Phase 1 — MVP dialer (the Bluetooth release) — STARTED 2026-12-24

Scaffold + Phase 1 finish + finish-the-app batches code-complete locally
2026-12-24 (contacts/route memory, default-dialer request + SIM chooser,
emergency-to-SIM law, deep-link/paste provisioning, encrypted backup,
elder mode, diagnostics, settings BN/EN, balance link-out):
registration listener with plain-language states, manual/custom account
path (candidate prefilled+editable), multi-account Keystore storage,
in-call screen with Bluetooth-by-name picker + auto-route, incoming
full-screen screen, own call log (docs/PHASE1-BUILD.md). Device proof
still open — checkboxes below stay open until owner phone proof.

P0 in order:

1. Bluetooth call audio: route picker by device name, auto-route, hold/swap-safe
2. Audio routing honesty: proximity, network-switch survival, AEC, per-route volume
3. Multi-account, TLS+SRTP mandatory, Opus/G.722/G.711
4. English-first onboarding (Bangla second): country → provider → number + password → done
   (full preset system: docs/PRESET-SYSTEM.md); QR provisioning, prefix
   auto-detect, connect test in plain language, accounts beside SIM1/SIM2
   (QR camera scan not built — paste-code/deep-link provisioning shipped)
5. Contacts + call log; optional default-dialer role with SIM1/SIM2/SIP chooser
6. Incoming that rings: background registration, per-OEM battery guidance,
   "why didn't it ring" diagnostics
7. Encrypted backup/restore; Keystore-encrypted credentials

Done = owner-verified real call + mid-call Bluetooth switch + screen-off ring.

## Phase 2 — Reliability

OEM ring engineering, FCM + UnifiedPush flavours, NAT diagnostics
(STUN/TURN/ICE), elder mode, accessibility pass.

## Phase 3 — Parity

Whole-app audit: docs/WHOLE-APP-PARITY.md (2026-12-24). Built early:
favourites, speed dial, T9, redial, DND/block, ringtone, voicemail
shortcut + MWI, blind transfer, conference merge, log filter,
call-waiting toggle. Remaining: attended transfer depth, BLF/presence,
consent-first call recording, spam/scam shield for unknown 096 callers,
per-account ringtone (Phase 2), CardDAV/LDAP contacts (office).

## Phase 4 — Distribution

Play Store (permissions declaration), F-Droid, website, Bangla provider
setup guides as the content engine.

## Phase 5 — Ecosystem

Non-exclusive provider partnerships (preset + guides, disclosed, never
per-minute revenue), iOS evaluation (PushKit credential question decided
honestly then).

## Phase 6 — Desktop (owner decision 2026-12-23)

TalkDak for PC: Windows, macOS, Linux. Native shell on the same Linphone
core (not a web wrapper — no gateway server, no custody), shared provider
presets and security policy, tray + global hotkey + click-to-call,
headset/Bluetooth picker by name, credentials in OS keychain. Shell
choice (Compose Desktop first candidate) decided with evidence at build
time. Android MVP ships first; desktop never delays it.

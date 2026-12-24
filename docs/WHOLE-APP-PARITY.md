# TalkDak — Whole-app competitor parity + beat audit

Date: 2026-12-24. Owner direction: whole app, not only language;
English first, Bangla second. Evidence: `COMPETITOR-TEARDOWN.md`,
`COMPETITOR-UI.md`, fresh public sources 2026-12-24 (below). No
competitor installed/call-tested; TalkDak code-complete locally,
**not device-proven** — every TalkDak "win" is design/code evidence
until owner phone proof.

Verdict per cell is TalkDak vs that competitor:
**W** win · **T** tie · **L** lose · **NB** not built in TalkDak
(and competitor has it). TalkDak law bounds: free forever, no
credential custody, no SMS permission, voice-first, no minutes.

| Dimension | TalkDak now | Zoiper | Groundwire | Linphone | CallerX | NoxSIP | MizuDroid | Grandstream Wave |
|---|---|---|---|---|---|---|---|---|
| Onboarding | Welcome EN-BN, country→provider→number+password | W | W | W | W | W | W | T |
| Account setup | Presets + manual, candidate honesty | W | W | T | W | W | W | T |
| Dialpad | Home, 76dp, paste, redial, speed-dial long-press | T | T | W | T | T | W | T |
| Contacts | Optional perm, search+T9, route memory | T | T | L | T | T | T | L |
| Recents/log | Own log, identity, search+filter | T | T | T | W | T | T | T |
| Favourites | Star in contacts, section on top | T | T | T | T | T | T | T |
| In-call hold/DTMF | Hold/mute/keypad | T | T | T | T | T | T | T |
| Transfer | Blind transfer built (REFER) | T | L | L | T | T | T | L |
| Conference | Merge-all built, needs 2 calls | T | L | L | L | T | T | L |
| Recording | NB consent-first Phase 3 | NB | NB | NB | NB | NB | NB | NB |
| Incoming screen | Full-screen, identity, 88dp | T | T | T | W | T | W | T |
| Voicemail/MWI | Number shortcut + MWI count wired | T | L | T | T | T | T | L |
| BLF/presence | NB Phase 3 (PBX feature) | NB | NB | NB | T | T | NB | NB |
| Messaging/chat | NB voice-first law; SIP chat Phase 5 eval | NB | NB | NB | T | T | NB | NB |
| Video | NB voice-only SDK flavour | NB | NB | NB | NB | T | NB | NB |
| Codecs | Opus>G.722>G.711 preference set | T | L | T | T | T | L | T |
| Encryption | TLS+SRTP mandatory-or-amber, free | W | T | T | T | W | T | T |
| Push/incoming reliability | Background reg + OEM guidance, no custody | T | L | W | T | T | T | T |
| Multi-account | Free, identity everywhere | W | T | T | W | T | T | T |
| SIM integration | SIM1/SIM2/SIP chooser, emergency law | W | W | W | T | T | W | W |
| Bluetooth/audio routes | By headset name in-call, auto-route | T | T | T | W | W | W | T |
| Ringtones | System picker, per-app | T | L | T | T | T | T | L |
| DND/blocking | DND + local block list, emergency exempt | T | T | T | T | T | T | L |
| Speed dial | Long-press 2–9 favourites, 1 voicemail | T | T | T | T | T | T | L |
| Call waiting | Toggle, busy when off | T | T | T | T | T | T | L |
| Redial | Last-number chip on dialpad | T | T | T | T | T | T | T |
| Search T9 | Contacts T9 + name/number | T | T | T | T | T | T | T |
| Backup/sync | Encrypted file/share, no cloud | T | T | L | T | T | T | L |
| Accessibility | Elder 130%, 48dp+, descriptions | W | T | T | T | T | W | T |
| Themes | Dark flagship + light | T | T | T | T | T | W | T |
| Languages | English first, Bangla second full | T | W | T | T | T | T | T |
| Desktop | NB Phase 6 native shell | NB | T | NB | T | T | T | NB |
| Price/licence | Free forever AGPL | W | W | T | T | T | W | T |
| Support/docs | Repo docs, diagnostics in-app | L | L | L | T | T | L | L |
| Store presence | NB Play/F-Droid Phase 4 | NB | NB | NB | T | T | NB | NB |

## Built this pass (feasible gaps, law-fitting)

Favourites (star + section), speed dial (long-press 2–9, 1 =
voicemail), T9 contact search, redial chip, call-waiting toggle
(busy decline), DND + local block list (emergency exempt, logged
as blocked), system ringtone picker applied to incoming
notification, voicemail number shortcut + MWI count from provider
NOTIFY (`AccountListener.onMessageWaitingIndicationChanged`),
blind transfer (`Call.transferTo`), conference merge
(`Core.addAllToConference`, honest notice under 2 calls), recents
search + All/Missed/Incoming/Outgoing filter, codec preference
Opus > G.722 > G.711 via `audioPayloadTypes`. Pure logic in
`core/Parity.kt`, unit tests `ParityTest.kt`.

## Remaining loses — why, and phase

- **Recording (NB, all rivals):** consent-first design is law;
  auto-record rivals are a legal risk we refuse. Phase 3 with
  consent prompt + audible notice.
- **BLF/presence, attended transfer depth, group conference
  management:** PBX/office features, need server to prove.
  Phase 3 parity.
- **Video/chat:** voice-first law + no-video SDK keeps APK
  floor-proof on 2GB phones. Re-evaluate Phase 5; chat needs
  server/custody decision, never SMS permission.
- **Push reliability vs Groundwire:** their SIPIS holds user SIP
  credentials — permanently rejected. Our ceiling is Android
  background registration + OEM guidance + provider push.
  Honest trade, stated in-app diagnostics.
- **Desktop vs Zoiper/Linphone/Wave:** Phase 6 native shell,
  Android proof first.
- **Store presence/support scale:** Phase 4 Play/F-Droid +
  provider setup guides; until then GitHub APK + repo docs.
- **Contacts sync (CardDAV/LDAP) vs Linphone/Wave:** office
  phase; phone contacts + route memory cover ordinary users.
- **Per-account ringtone vs Groundwire/Wave:** per-app now;
  per-account is a small Phase 2 addition.

## Sources (fresh, checked 2026-12-24)

- Linphone Call API transfer/conference:
  https://download.linphone.org/releases/docs/liblinphone/5.0/java/org/linphone/core/Call.html
- Linphone MWI listener:
  https://download.linphone.org/snapshots/docs/liblinphone/5.3/5.4/java/org/linphone/core/AccountListenerStub.html
- Linphone codecs:
  https://wiki.linphone.org/xwiki/wiki/public/view/Lib/Features/Codecs/
- Zoiper/Groundwire feature + paywall comparison:
  https://www.itechguides.com/10-best-voip-and-sip-apps-for-android-in-2026/
- Groundwire listing:
  https://apps.apple.com/sk/app/groundwire-voip-sip-softphone/id378503081
- Grandstream Wave guide/features:
  https://documentation.grandstream.com/knowledge-base/wave-mobile-application-android-ios-user-guide/
- Earlier evidence + URLs: `COMPETITOR-TEARDOWN.md`,
  `COMPETITOR-UI.md` (same date).

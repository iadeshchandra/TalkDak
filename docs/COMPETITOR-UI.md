# TalkDak — Competitor UI patterns

Date: 2026-12-24. Fresh public-source pass (listings, official docs,
setup guides, author walkthroughs). Evidence labels: **Observed** /
**User report** / **Inferred** / **Unknown**. No competitor app was
installed, no assets or code copied — mechanics only, rebuilt in our
design language.

Owner law applied with this pass (2026-12-24): **English first,
Bangla second.** Most people do not want Bangla first; Bangla stays a
full one-tap option for those who do.

## Pattern table

| Pattern | Zoiper | Groundwire | Linphone | CallerX | NoxSIP | MizuDroid | TalkDak |
|---|---|---|---|---|---|---|---|
| Account status placement | Observed: keypad header shows VoIP account + status ("account is ready", green check) | Observed: registration colour on SIP-service icon, main screen | Inferred: account state in drawer/profile area | Observed: "SIP Online" + balance on Calls tab and route popup | Observed: status at top of app → Online | Unknown: buried in settings menus | Account identity card at top of dialpad: avatar, provider+number, pulsing Online pill |
| Navigation | Observed: bottom navigation + drawer for accounts/settings | Observed: 5 tabs (quick dial, history, keypad, contacts, chat) + tab dots | Observed: contacts/history/conversations/meetings lists, dialer as start-call input (6.0 rework) | Observed: Calls / Messages / dialpad / settings tabs | Observed: Recents/Contacts/Favourites/Keypad/Settings bottom bar | Inferred: menu-button settings tree | 5 bottom tabs with titles: Dial/Contacts/Log/Accounts/Settings |
| Dialpad | Observed: familiar keypad, call button, QR-scan entry on keypad | Observed: keypad tab, T9 contact search optional, GSM button optional | Observed: letters under digits, dialpad auto-open option | Observed: T9 suggestions above pad, route pills, gradient call pill | Observed: large number, route badge, green call + SIP call buttons | Observed: plain dial pad, green phone icon | 76dp keys + T9 letters, paste-number, route chips SIM1/SIM2/SIP, hero call button |
| Onboarding | Observed: username@provider + password, Providers list, QR login | Observed: permissions → new SIP account → advanced codecs | Inferred: account wizard, technical options exposed | Observed: Add SIP form username/password/domain/port/UDP | Observed: Settings → SIP Account, then dialer-integration toggles | Observed: Settings → More → Advanced → Advanced Settings | Welcome (language chips first) → country → provider → number+password; manual fields only when unverified |
| In-call controls | Observed: number+duration, keypad, speaker, hold, end, call stats | Observed: account-in-use title option, BLF, tap actions | Observed: full-screen call view, sliding answer/decline when locked | Observed: Transfer/Add/Keypad/Hold/Record/Video/Note/Audio grid | Inferred: standard Material in-call | Unknown | Route-by-name sheet first-class, mute/hold/keypad, encryption pill, timer, 88dp answer/decline |
| Colour / type | Observed: orange header, green login, functional | Inferred: neutral business, icon-colour status | Inferred: clean minimal, light/dark | Observed: theme colours, dark/AMOLED, EN/বাংলা | Observed: light purple Material, English UI | User report: dated, UI bugs | Navy #020617 + emerald #34D399, English-first type, Bangla second, elder 130% |
| Language order | English-first product | English-first product | English-first, i18n | Observed: EN / বাংলা shown | Observed: English UI, Bangla README line second | English | **English first, Bangla second** (owner 2026-12-24) |

## Per competitor: borrow / beat

- **Zoiper** — Borrow: account + status pinned on the keypad; QR entry
  point on keypad (ours: paste/deep-link until camera scan ships).
  Beat: encryption + multi-account free, provider presets instead of
  username@domain forms, SIM beside SIP.
- **Groundwire** — Borrow: familiar 5-tab layout with titles, T9
  contact search idea, account-in-use shown on call screen.
  Beat: no credential-custody push, free, Bluetooth by name, presets.
- **Linphone** — Borrow: letters under digits, simplicity, return to
  familiar screen, sliding answer/decline awareness.
  Beat: dialpad is home (not buried as input option), BD presets,
  SIM chooser, English-first with Bangla second.
- **CallerX** — Borrow: route pills + balance visible at call moment,
  T9 suggestions, EN/বাংলা toggle. Beat: account identity on every
  incoming/missed/log row (their 4-account user complaint), Bluetooth
  in-call by name, no SMS permission, open source.
- **NoxSIP** — Borrow: Online status at top, routing mode
  (Ask / Always SIP / SIM Only → ours: Ask/SIM1/SIM2/SIP default route
  in Settings, applied this pass). Beat: Bluetooth on call, SRTP
  honest-by-default, tests/CI, presets.
- **MizuDroid** — Anti-lesson: advanced settings tree overwhelms;
  user-reported Bluetooth not recognised. Beat: advanced buried,
  ordinary path is number+password, headset by name.

## Applied this pass

1. English default everywhere; welcome language chips English | বাংলা;
   promise English large, Bangla smaller second; settings order
   English/বাংলা; provider/country names English first; errors already
   EN→BN, kept and documented.
2. Default calling route setting (Ask/SIM1/SIM2/SIP) — NoxSIP routing
   mode mechanic, our wording.
3. Paste-number on empty dialpad — Zoiper QR-entry mechanic adapted
   without camera dependency.
4. Account-status-at-top and 5 titled tabs confirmed against
   Zoiper/Groundwire/NoxSIP; kept.

## Unknowns

- Exact current screenshot pixels for Zoiper/Groundwire/MizuDroid
  (listings/guides text only); CallerX licence/push model; NoxSIP
  Beta in-call layout. None block the mechanics above.

## Sources (checked 2026-12-24)

- Zoiper setup/keypad layout: https://doorvaani.com/blog/install-and-configure-zoiper-on-android/ · https://manuals.plus/m/698af2d8295a118ec51f6d1bc795481306e5c2e33c892011147abd3098ebe48a
- Groundwire main screen/tabs: https://acrobits.net/support/groundwire/using-groundwire/main-screen/ · contacts/T9: https://acrobits.net/support/groundwire/settings/contacts-settings/ · controls: https://acrobits.net/support/groundwire/settings/controls-settings/
- Linphone 6.0 UI rework: https://gitlab.linphone.org/BC/public/linphone-android/-/raw/faac4111d9592a9e43404aebeaba18c5543c3e45/CHANGELOG.md · Play: https://play.google.com/store/apps/details?id=org.linphone&hl=en_US
- CallerX walkthroughs: https://www.facebook.com/groups/AppDevelopersBd/permalink/4039195016230229/ · release notes: https://github.com/mdreanislam01-ai/REAN-SIP/releases/tag/callerx-v1.5.44
- NoxSIP install guide/status/routing: https://sip.noxbrain.com/install-guide.html · repo: https://github.com/mehedycse/sipdialer
- MizuDroid Play listing/reviews: https://play.google.com/store/apps/details?id=com.mizuvoip.mizudroid.app&hl=en_SG · guide: https://www.telair.net/resources/knowledge-base/how-to/mobile/a-step-by-step-guide-on-using-the-mizudroid-app-for-android/

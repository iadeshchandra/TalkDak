# TalkDak — Competitor Teardown

Date: 2026-12-24. Sources checked 2026-12-24 unless a source date is given.
Base evidence: `sipdialer-audit-2026-12-23.md` (static audit of NoxSIP Lite
at commit 067de1c) and `sip-dialer-flagship-research-2026-12-23.md`.

## Method and honest limit

Evidence discipline per the REA competitor-teardown skill: every finding is
labelled **Observed** (public source states/shows it), **User report**
(review/comment claim, not verified by us), **Inferred** (our reasoning), or
**Unknown**.

**REA limit, plainly:** the REA CLI in this workspace analyses shipped
JavaScript bundles. These competitors are native Android/iOS apps. APK
decompilation needs Java/JADX, which is not available here. **No REA run and
no APK teardown ran for this document.** This is a public-source teardown:
official sites/docs, Play/App Store listings, public GitHub repos, pricing
pages, and labelled user reviews. No competitor app was installed, no SIP
account was used, no code was copied.

## 1. Feature matrix

Legend: ✅ observed present · 💰 paid · ⚠️ partial/weak · ❌ observed absent
or paywalled in free tier · ? unknown. TalkDak column = planned Phase 1–3
design (scaffold exists; not device-proven — see ROADMAP.md).

| Feature | TalkDak (planned) | NoxSIP Lite | CallerX | Zoiper | Groundwire | Linphone | MizuDroid | Grandstream Wave | BD provider apps |
|---|---|---|---|---|---|---|---|---|---|
| Bluetooth route picker **by headset name** | ✅ P0 design | ❌ owner report: no Bluetooth on call | ⚠️ settings exist; user reports missing in-call Bluetooth | ? generic BT support claimed | ⚠️ Bluetooth claimed, by-name picker ? | ? | ❌ user report: headsets not recognised | ⚠️ channel switching claimed, by-name ? | ? |
| Multi-account | ✅ | ✅ | ✅ (4-account user report) | 💰 paid on Android | ✅ | ✅ | ✅ | ✅ up to 6 | ❌ one provider |
| SIM+SIP chooser (SIM1/SIM2/SIP) | ✅ optional default-dialer | ✅ core feature | ✅ core feature | ❌ | ❌ | ❌ | ⚠️ native dialer integration claimed | ❌ | ❌ |
| TLS/SRTP | ✅ mandatory, no silent fallback; amber UDP warning | ⚠️ TLS verify on, **SRTP off by default**, fallback allowed (audit) | ⚠️ TLS/SRTP toggles shown; defaults ? | 💰 encryption paid | ✅ TLS/SRTP/ZRTP listed | ✅ SRTP/ZRTP/DTLS free | ⚠️ optional/automatic | ✅ TLS + 128/256 SRTP | ⚠️ "encrypted in transit" claims; protocol ? |
| Incoming reliability / push model | Background registration + OEM guidance; FCM/UnifiedPush flavours; **no credential server** | Foreground service + wake locks, no server | Background/battery settings; model ? | 💰 push subscription $0.99/mo–$9.99/yr | ✅ best-in-class push via SIPIS cloud registration | ⚠️ push only for Linphone accounts, not third-party SIP | Push direct-to-server or FCM claimed | Push claimed; model ? | ⚠️ user reports missed/dropped incoming |
| Credential custody | **Never** — Keystore only | Never — Keystore, no server (audit) | ? | Push proxy model; custody terms ? | ⚠️ credentials transferred to Acrobits push server (their privacy page) | Own-account push only | ? | ? | Provider holds account (it is their service) |
| Provider presets by country | ✅ BD 16 listed, verified tiers, signed bundles | ❌ manual server entry | ⚠️ manual domain/port/UDP form shown | ⚠️ setup wizard, provider favourites | ❌ generic account form | ⚠️ wizard for own/third-party | ❌ expert manual | ⚠️ QR only via Grandstream UCM PBX | ✅ own provider only, one-tap recharge |
| Bangla UI | ✅ Bangla-first + English, Bangla numerals option | ? | ✅ EN/বাংলা shown | ? | ❌ business/English-first | ? generic i18n | ? | ? | ✅ Alaap/Brilliant Bangla support |
| Recording consent | ✅ consent-first, off by default (Phase 3) | ⚠️ automatic recording feature | ⚠️ recording + auto-record requests; consent ? | 💰 recording paid | ? | Recording listed; consent ? | Recording listed; consent ? | Recording via UCM; consent ? | ⚠️ Alaap user praises recording; consent ? |
| Desktop | Phase 6 native Win/macOS/Linux | ❌ Android only | ❌ | ✅ all platforms | ❌ mobile only | ✅ Win/macOS/Linux | ❌ Android (desktop siblings exist) | ❌ mobile | ❌ |
| Price / paywall | **Free forever, donations only** | Free, sideload | Free (APK/GitHub) | Freemium; Premium €7.99 Android, push extra, desktop Pro | $9.99 one-time | Free | Free non-commercial; commercial licence | Free | Free app, paid minutes |
| Licence / open source | AGPL-3.0, public day one | GPL-3.0-or-later public Lite; private Beta shadow | ? GitHub APK releases; source licence ? | Proprietary | Proprietary | GPLv3 + paid proprietary dual | Proprietary | Proprietary | Proprietary |
| Tests / CI | ✅ CI + unit tests from scaffold | ❌ zero tests, zero CI (audit) | ? rapid releases, crash-fix notes | ? | ? | ✅ mature project | ? | ? | ? |

Key sources: NoxSIP repo + audit (below); CallerX walkthroughs/releases;
Zoiper pricing comparisons + App Store listing; Acrobits official site +
privacy page; Linphone official site + FAQ-derived comparison; MizuDroid
Play listing; Grandstream Wave datasheet; Alaap/Brilliant Play listings.
Full URLs in Sources.

## 2. Per competitor

### NoxSIP Lite (mehedycse/sipdialer) — closest local reference
- **Does well (borrow mechanic):** SIM1/SIM2/SIP chooser in the phone's own
  dialer, default-dialer role, foreground-service incoming ring, Keystore
  AES-256-GCM credentials, encrypted backup (PBKDF2 150k), TLS verification
  on, no analytics, no SMS in Lite. Observed: audit + repo README.
- **Gap evidence:** SRTP off by default with silent fallback (audit,
  `SecurityPrefs.kt:17`); zero tests/CI; automatic call recording;
  broad permissions, sideload-only distribution; owner report: no Bluetooth
  connection system on call. Public Lite is a shadow of a private Beta.
- **TalkDak better:** Bluetooth-by-name P0, SRTP mandatory-or-warned,
  consent-first recording, CI/tests from day one, Play+F-Droid flavours,
  provider presets so setup is number+password, not server fields.
  Credit/collaboration conversation still owed; no code copied.

### CallerX (BD SIM+SIP dialer) — closest local rival
- **Does well:** true dual-SIM+SIP in one dialer with "Choose Calling Line"
  (SIP balance shown, SIM1/SIM2 named), Bangla+English, T9, balance via
  amarip.net, smart routing/minute budget, encrypted backups, fast
  iteration (v1.5.44→v1.5.80 within days, Dec 2026). Observed: author
  walkthroughs + GitHub release notes.
- **Gap evidence (user reports, Dec 2026):** 4-account user cannot tell
  which SIP account an incoming/missed call belongs to; manual account
  switching per call; calls not going through; missing Bluetooth during
  calls (author says Bluetooth options exist in settings). Release notes
  show repeated mid-call crash/headset fixes — inferred: stability still
  being earned. Manual setup form exposes domain/port/UDP. Licence/source
  openness unknown; distribution via APK/GitHub, not Play (observed).
- **TalkDak better:** account identity everywhere (incoming, missed, log
  always labelled with provider+number), per-contact route memory so no
  manual switching, preset login hiding domain/port/transport, Bluetooth
  picker in-call by name (not buried in settings), AGPL + CI discipline.
  Borrow: balance display beside SIP line and smart-routing/minute-budget
  ideas — via provider deep links/API only where public, never custody.

### Zoiper — global default, paywall wedge
- **Does well:** every platform, setup wizard, IAX, provider familiarity;
  "the softphone most SIP providers hand new customers" (comparison).
- **Gap evidence:** encryption (TLS/SRTP/ZRTP), multi-account, recording,
  transfer/conference paid on mobile; push is a separate subscription
  ($0.99/mo, $9.99/yr); free desktop non-commercial only. Observed:
  Dec 2026 pricing comparisons + App Store IAP list. User reports of paid
  push still not ringing exist (labelled, unverified).
- **TalkDak better:** everything Zoiper paywalls that matters here —
  encryption, multi-account, incoming engineering — free forever, with
  Bangla presets Zoiper will never ship. Borrow: setup-wizard smoothness
  and provider-favourite concept, rebuilt as country preset bundles.

### Groundwire / Acrobits — reliability benchmark
- **Does well:** best paid incoming reliability (SIPIS cloud registration +
  push), transfer/conference/BLF/voicemail, TLS/SRTP/ZRTP, multi-account,
  one-time $9.99, lifetime updates. Observed: Acrobits official site.
- **Gap evidence:** paid per person; mobile only; English/business-first;
  **push requires SIP credentials transferred to Acrobits' push server**,
  which then processes SIP signalling (their own privacy page, observed).
  That custody model is permanently rejected for TalkDak.
- **TalkDak better:** free, Bangla-first, SIM+SIP, presets, desktop later,
  no credential custody. Honest trade: Groundwire will likely out-ring us
  on locked iPhones; our answer is Android background registration + OEM
  guidance + provider-supported push, stated honestly in-app. Borrow:
  BLF/voicemail/transfer parity list for Phase 3, per-account settings depth.

### Linphone app — open-source parent, generic product
- **Does well:** free GPLv3, SRTP/ZRTP/DTLS + LIME, video/conference/chat,
  all platforms incl. desktop, mature SDK (our core). Observed: official site.
- **Gap evidence:** push only for sip.linphone.org accounts — third-party
  SIP (i.e. every BD IPTSP account) gets no Linphone push; technical setup;
  generic UI; no BD presets, no SIM chooser, no Bangla-first onboarding.
  User/comparison reports: not ringing when closed is the top complaint.
- **TalkDak better:** same engine, opposite product: provider presets,
  SIM beside SIP, Bangla-first, incoming-ring engineering for third-party
  accounts, elder mode. Borrow: remote provisioning + LDAP/CardDAV ideas
  for office phase; ZRTP as optional Phase 3.

### MizuDroid — expert toolbox
- **Does well:** tiny (<10MB), deep SIP controls, many codecs/transports,
  push direct-to-server/FCM, BLF/presence, balance display, 1.6M installs.
  Observed: Play listing.
- **Gap evidence:** free only for non-commercial use; expert-only UX;
  user report: ringing only on loudspeaker, Bluetooth headsets not
  recognised (labelled user report on Play listing). Updated Jul 2026.
- **TalkDak better:** ordinary-user UX, Bluetooth P0, free for everyone
  including commercial, open source. Borrow: low-bandwidth codec tuning
  and number-rewrite rules inside presets (hidden from users).

### Grandstream Wave — vendor freebie
- **Does well:** free, 6 accounts, 6-way conference, 24 BLF keys,
  TLS/SRTP, QR provisioning, Bluetooth channel switching. Observed:
  Grandstream datasheet (note: datasheet is old; current app state partly
  unknown).
- **Gap evidence:** QR provisioning tied to Grandstream UCM PBX; vendor/
  business flavour; no SIM chooser, no Bangla, no BD presets; proprietary.
- **TalkDak better:** provider-neutral QR/deep-link provisioning for any
  provider/office, Bangla-first, SIM+SIP. Borrow: 6-account/BLF ceiling
  as parity target, AES-encrypted config file idea for office import.

### BD provider-locked apps (Alaap/BTCL, Brilliant Connect, Bangla Call, Kothon)
- **Does well:** Bangla UI, number included, one-tap recharge/bill pay,
  huge install bases (Alaap 3.9★/45.6K reviews, Brilliant 4.4★/127K,
  Play listings Dec 2026), app-to-app free calling.
- **Gap evidence (user reports):** Alaap — calls don't connect/drop,
  incoming missing in evening, contacts/dialer weak; Brilliant — ringtone
  heard but call never reaches recipient, IP numbers unavailable, balance
  check broken on Wi-Fi. Locked to one provider; numbers not portable, so
  multi-provider users juggle apps. Privacy/data-sharing opaque
  (Brilliant listing: may share personal/financial data).
- **TalkDak better:** one dialer for every provider beside SIM, honest
  diagnostics instead of silent failure, no ads/upsell, open source.
  Borrow: recharge/balance deep links per provider (outbound only),
  Bangla support content as setup guides. Never compete on minutes.

## 3. Ranked build implications for Phase 1 finish

1. **Bluetooth by name, in-call, first-class** (Roadmap P0-1). Every local
   rival fails or buries this (NoxSIP absent, CallerX settings-only per
   user reports, MizuDroid user-reported broken). This is the wedge;
   device-proof on owner's phone is the Phase 1 done gate.
2. **Account identity everywhere** (new explicit requirement). CallerX's
   4-account confusion is the clearest local complaint: incoming, missed,
   log, and dialpad chip must always show provider + number. Add to
   Roadmap P0-4/5 acceptance criteria.
3. **Incoming-ring honesty system** (P0-6): background registration,
   per-OEM battery guidance, "why didn't it ring" diagnostics in Bangla.
   Groundwire/Zoiper charge for this; Linphone doesn't do it for
   third-party accounts; provider apps fail silently. We win by
   engineering + honesty, without credential custody.
4. **Secure-by-default with visible state** (P0-3): TLS+SRTP mandatory
   where supported, amber plain-language warning on UDP presets
   (Bangla Call candidate is UDP — expect this path to be the common one).
   Zoiper paywalls encryption; NoxSIP defaults it off. Free + on + honest
   is a headline.
5. **Preset login + connect test** (P0-4): country→provider→number+
   password, plain-language failure + fix. CallerX/NoxSIP expose
   domain/port/UDP; that form is where ordinary users die.
6. **Per-contact route memory + default route** (P0-4/5): kills CallerX's
   manual-switching complaint; SIM1/SIM2/SIP chooser one tap, never modal
   friction on every call.
7. **Balance/recharge deep link per provider** (new, small): CallerX shows
   balance beside the SIP line; provider apps own recharge. TalkDak shows
   balance only via public provider page/API link-out — never custody,
   never in-app wallet. Phase 2 candidate, preset field already reserved.
8. **Consent-first recording** (Phase 3, keep): rivals record
   automatically or paywall it; consent + audible notice is both legal
   safety and a trust headline.
9. **CI/tests + signed preset bundles as marketing**: NoxSIP/CallerX ship
   crash-fix churn; our release discipline is a feature for providers
   considering preset partnership.

## 4. Honest unknowns

- CallerX: licence/source openness, credential storage, push model,
  TLS/SRTP defaults, Play presence, user count. Evidence is author posts,
  GitHub APK releases, APKPure — no independent audit.
- NoxSIP Beta (private) feature set vs public Lite; whether Bluetooth
  exists there. Author conversation owed.
- Zoiper/Groundwire/Linphone/MizuDroid/Grandstream: Bluetooth picker
  behaviour by headset name — not observed; would need device testing.
- Grandstream Wave current version/state; datasheet evidence is old.
- BD provider apps: actual signalling/media encryption protocols behind
  "encrypted" claims; Bangla Call/Kothon app feature depth (thin public
  evidence); whether any provider offers a public balance API.
- Prices are Dec 2026 public listings, vary by country/store; Zoiper
  desktop Pro price reports conflict ($11.11 vs €59.95 across sources).
- No competitor was installed or call-tested for this document; all
  behaviour claims are public-source or labelled user reports.

## Sources (checked 2026-12-24)

- NoxSIP: https://github.com/mehedycse/sipdialer ·
  https://sip.noxbrain.com/ · https://sip.noxbrain.com/privacy.html ·
  local audit `sipdialer-audit-2026-12-23.md`
- CallerX: https://www.facebook.com/groups/AppDevelopersBd/permalink/4039195016230229/ ·
  https://github.com/mdreanislam01-ai/REAN-SIP/releases/tag/callerx-v1.5.44 ·
  https://apkpure.com/callerx/com.callerx.app
- Zoiper: https://simvala.com/en/guides/best-sip-apps ·
  https://www.ipcomms.net/blog/free-softphone-download/ ·
  https://apps.apple.com/do/app/zoiper-premium-voip-soft-phone/id787863350?l=en-GB
- Groundwire/Acrobits: https://acrobits.net/sip-client-ios-android/ ·
  https://acrobits.net/legal/
- Linphone: https://www.linphone.org/en/linphone-softphone/ ·
  https://sipdia.com/compare/sipdia-vs-linphone/
- MizuDroid: https://play.google.com/store/apps/details?id=com.mizuvoip.mizudroid.app&hl=en_SG
- Grandstream Wave: https://grandstream.in/product/grandstream-wave/ ·
  https://www.grandstreamindia.com/marketing-materials/grandstream/datasheet/datasheet_gs_wave_english.pdf
- BD provider apps:
  https://play.google.com/store/apps/details?id=com.alaap.app&hl=en_ZA ·
  https://play.google.com/store/apps/details?id=com.brilliant.connect.com.bd&hl=en_CA

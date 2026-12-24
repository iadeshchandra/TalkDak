<p align="center"><img src="brand/logo.svg" width="160" alt="TalkDak logo — TD with calling handset"></p>

# TalkDak টকডাক

**Your call, your provider, your phone.**
**আপনার কল, আপনার প্রোভাইডার, আপনার ফোন।**

TalkDak is a free, open-source SIP dialer for Android — English-first
with Bangla second,
provider-neutral, and privacy-honest. It works with the IP-calling provider
you already pay for (Bangla Call, Alaap, Brilliant, and others) instead of
locking you into one provider's app.

TalkDak একটি ফ্রি, ওপেন-সোর্স SIP ডায়ালার — ইংরেজি আগে, বাংলা দ্বিতীয়,
সব প্রোভাইডারের সঙ্গে কাজ করে, কোনো এক প্রোভাইডারে আটকে রাখে না।

> **Status: Phase 1 — Android MVP building.** Debug APKs in Actions artifacts; no store release yet. This repository is public
> from day one because the promise is public from day one: free forever.
> অবস্থা: Phase 1 — অ্যান্ড্রয়েড MVP তৈরি হচ্ছে। এখনো স্টোর রিলিজ নেই।

## The promise

- **Free forever.** No paywall, no ads, no paid features. Donations only.
- **Open source forever.** AGPL-3.0, source public, no proprietary edition.
- **A dialer, not a calling service.** TalkDak sells no minutes, holds no
  licence, and never touches your balance. Your provider is your provider.
- **Your credentials stay on your phone.** We never run a server that holds
  your SIP password. Ever.
- **Secure by default.** TLS signalling and SRTP voice encryption are
  mandatory, with no silent fallback to cleartext.
- **Bluetooth done right.** In-call route picker — earpiece, speaker, wired,
  and each Bluetooth headset by name — is a headline feature, not an afterthought.
- **English first, Bangla second.** Full Bangla UI one tap away,
  designed for dual-SIM and
  2GB-RAM phones.
- **Provider presets by country.** Pick your country, pick your provider,
  enter number + password — done. Accounts sit beside your SIMs in the
  call chooser. Bangladesh complete first, then India, then global.

## Why

Bangladeshi IP-call users (096 numbers) get a choice between a provider-locked
app with weak dialer features and a generic foreign softphone with technical
setup, and paywalled encryption. TalkDak is the third option: every
provider, one dialer, English first with Bangla second, Bluetooth that works.

## Roadmap

- **Phase 0 — Foundations** (now): repo, licence, CI, design system,
  provider-preset model, architecture.
- **Phase 1 — MVP dialer**: Linphone SDK core, Bluetooth route picker,
  TLS+SRTP mandatory, English-first onboarding (Bangla second) with provider presets,
  contacts/call log, optional SIM1/SIM2/SIP chooser.
- **Phase 2 — Reliability**: incoming-call ringing on OEM phones, NAT
  diagnostics, elder mode.
- **Phase 3 — Parity**: transfer, conference, voicemail, consent-first recording.
- **Phase 4 — Distribution**: Play Store, F-Droid, English + Bangla setup guides.
- **Desktop**: TalkDak for Windows, macOS, and Linux on the same core —
  tray, hotkey, click-to-call, headset picker. Android first, PC follows.

Detail: [docs/ROADMAP.md](docs/ROADMAP.md) ·
Architecture: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) ·
Providers: [docs/PROVIDER-PRESETS.md](docs/PROVIDER-PRESETS.md)

## Built on

TalkDak will be an own build on the [Linphone SDK](https://www.linphone.org/)
by Belledonne Communications, under AGPL-3.0. No code is copied from other
dialers; where another open-source project inspired a pattern, it is credited.

## Licence

AGPL-3.0-or-later. See [LICENSE](LICENSE).

## Maker

TalkDak is a flagship open-source product by
[SyncOps Studio](https://syncopsstudio.web.app), beside
[TypeMova](https://github.com/iadeshchandra/TypeMova), the free open-source
keyboard. Same law for both: free forever, open forever.

Easy testing: see docs/TESTING.md

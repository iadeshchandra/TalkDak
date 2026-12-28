# Changelog

## 1.0.0 (versionCode 10000) — 2026-12-28
First v1: code-complete, pending owner device proof before store release.
- SIM InCallService + in-call UI (answer/decline/mute/speaker/Bluetooth
  route/hold/DTMF/hangup) so TalkDak can hold the default-dialer role.
  Emergency calls always stay with the preloaded dialer.
- QR setup scan (CameraX + ZXing, camera asked in-context). Codes never
  carry a password.
- Consent-first SIP call recording: off by default, per-call both-sides
  consent notice, red REC indicator, local files only.
- Slow-network call quality: Auto/Best/Balanced/Data-saver, adaptive
  Opus/FEC/jitter, live quality pill.
- English-first, Bangla second; elder mode; provider presets by country
  (Bangladesh 16); Bluetooth headset by name; encrypted backup.
- Privacy policy + Play/F-Droid metadata.

## 0.1.0-phase1 — 2026-12-24
Phase 1 MVP scaffold through whole-app parity, CI/Appetize tested.

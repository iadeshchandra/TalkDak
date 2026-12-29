# Contributing to TalkDak

TalkDak is free and open-source forever (AGPL-3.0). Contributions are welcome
under the same licence.

Ground rules that never bend:

- No feature that stores user SIP credentials on a server.
- No silent downgrade from TLS/SRTP. Security warnings stay honest and explicit.
- No ads, no paywalls, no analytics SDKs, no proprietary dependencies in the
  `foss` flavour.
- Provider presets need verification evidence (provider docs or a real test
  account) — guessed server values are rejected.
- Bangla strings are first-class, not an afterthought translation.

Before a pull request: build passes, unit tests pass, and the change is
described in plain words — what, why, and how it was verified.

- Forks must rename and re-icon: the TalkDak name/logo are not part of
  the AGPL grant (see TRADEMARK.md). "Based on TalkDak" credit is welcome.

# Provider presets — verification matrix

Presets are data (`data/providers.json`). A preset ships only when every
field is verified against a real account or the provider's own documentation.
**Server hostnames are never guessed.** Unverified fields stay `null`.

| Provider | Prefix | SIP domain/server | Transport | Codecs | Verified how | Status |
|---|---|---|---|---|---|---|
| Bangla Call (Sarkar Communication) | 09649 | — | — | — | Owner account (current NoxSIP user) | First to verify |
| Alaap (BTCL) | 09696 / 09697 | — | — | — | Provider docs / test account | Queued |
| Brilliant Connect (Intercloud) | 09638 | — | — | — | Provider docs / test account | Queued |
| Kotha (BDCOM) | 09666 | — | — | — | Provider docs / test account | Queued |
| Dial (Link3) | 09678 | — | — | — | Provider docs / test account | Queued |
| AmberIT | 09611 | — | — | — | Provider docs / test account | Queued |

Notes:

- Numbers are prefix-bound and not portable across providers, so multi-account
  in one dialer is a real user need, not a feature checkbox.
- If a provider only supports UDP/cleartext, the preset must say so honestly
  and onboarding shows the explicit warning — TalkDak never silently downgrades.
- Recharge/balance: deep link to the provider only. TalkDak holds no money.
- Copy never markets bypass or grey routes. IPTSP licence rules belong to the
  provider; TalkDak copy must not encourage violating them.

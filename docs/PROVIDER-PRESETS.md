# Provider presets — verification matrix

Presets are data (`data/providers.json`). A preset ships only when every
field is verified against a real account or the provider's own documentation.
**Server hostnames are never guessed.** Unverified fields stay `null`.

| Provider | Prefix | SIP domain/server | Transport | Codecs | Verified how | Status |
|---|---|---|---|---|---|---|
| Bangla Call (Sarker Communication) | 09649 | candidate: sip.sarkercommunication.com | candidate: UDP 5060 | — | Public screenshot evidence 2026-12-04 (CallerX walkthrough showing that SIP account online; community setup post showing port 5060/UDP) — NOT yet verified | Candidate only; owner NoxSIP settings confirm next |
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

## Candidate evidence log

- 2026-12-23: public Facebook walkthrough of another dialer (2026-12-04)
  shows a Bangla Call SIP account `sip.sarkercommunication.com` online, and a
  community setup post (2026-06-14) shows port 5060 with UDP transport.
  Recorded as **candidate, unverified**: `providers.json` stays null until
  the owner's own NoxSIP account settings (server/domain, port, transport —
  never the password) confirm it. Note the provider spells it **Sarker**
  Communication in its domain/privacy policy.
- If UDP-only is confirmed, the preset ships with the explicit
  unencrypted-signalling warning; TalkDak never silently downgrades, and
  TLS availability gets asked of the provider directly.

## India (2026-12-30)

- **BSNL Wings — candidate.** Official BSNL NGN portal config help: SIP
  domain/proxy are telecom-circle specific (e.g. `ktk.voip.ims.bsnl.in`,
  proxy `ktk.voip.ims.bsnl.in:80`), username is the +91 Wings number, exact
  values shown only after activation. No single server is preset; manual
  entry from the portal. Source: https://ngn.bsnl.co.in/index.php?r=site/confighelp
- **Listed (settings unverified, manual setup):** Tata Tele Smartflo, Airtel
  Business SIP, Jio Business SIP, Vi Business, Exotel, Knowlarity, Ozonetel,
  MyOperator, TeleCMI/PIOPIY. Business/cloud trunks issue settings per
  account; TalkDak never guesses them.
- India note: consumer internet telephony is narrow (BSNL Wings is the main
  retail SIP offer); most other SIP is business trunking. Copy must never
  market bypass/grey routes.

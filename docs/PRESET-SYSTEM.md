# TalkDak — Provider preset system (owner decision 2026-12-23)

Goal in owner's words: presets for most SIP/IP-call providers, organised by
country, so beside their SIMs a user can easily add login info, connect SIP
accounts, and just use them. No technical fields for ordinary people.

## The user experience (the best system)

1. **Add account** → country list (Bangladesh first, flag + name in local
   language + English, search in any script).
2. **Provider list for that country** — searchable, Bangla/English names,
   number prefix shown (09649…). Popular first, alphabetical after.
   "My provider is not listed" is always visible, never buried.
3. **Login only**: IP number/username + password. That's it. Server, port,
   transport, codecs, STUN, dial-plan rules all come from the preset.
4. **Connect test** runs immediately: registering → online, or a plain-
   language failure ("password wrong", "server not answering", "this
   provider needs UDP — calls will not be encrypted, continue?") with the
   fix beside it. Never a raw SIP error code alone.
5. Account appears **beside SIM1/SIM2** in the call chooser with provider
   name and number; per-contact route memory; default route per account.
6. Multi-account is normal: Bangla Call + Alaap + office PBX side by side,
   each with own ringtone, caller ID, and online state.

Faster doors, same system:
- **Prefix auto-detect**: typing a 09649… number suggests Bangla Call.
- **QR provisioning**: provider/office QR fills everything except password.
- **Deep link**: `talkdak://add?provider=bd/bangla-call` from provider guides.
- **Manual/custom**: full fields for PBX and unlisted providers, with the
  same connect test and honesty warnings.
- **Import/export**: encrypted backup moves accounts to a new phone/PC.

## Data model

Presets are open data in this repo, one file per country:
`data/providers/<country>.json`, index in `data/providers/index.json`.
The app bundles them and can update the preset bundle separately from app
releases (signed bundle, version-checked) so a new provider never waits
for a store review. Desktop uses the identical bundle.

Each provider entry:
- `id`, `country`, names (`en`, local script), `prefixes[]`
- `sip_domain`, `sip_server`, `port`, `transport` (tls/tcp/udp),
  `codecs[]`, `stun`, `outbound_proxy`, `register_expires`
- `username_format` (full number / short / email), `dial_rules`
  (strip +, add country code, IP-to-IP format)
- `help_url`, `recharge_url` (deep link out only, never custody)
- `verification`: `verified` | `candidate` | `listed`, with evidence note
  and date. **Server values are never guessed.**

## Verification tiers (honesty law)

- **Verified**: tested with a real account or provider's own documentation.
  Ships as one-tap login.
- **Candidate**: public evidence exists (screenshot, community guide) but
  unconfirmed. Shown with "settings being confirmed" and manual fields
  prefilled for the user to check — never presented as proven.
- **Listed**: provider known to exist (name + prefix), settings unknown.
  Shown so users find their provider; opens manual setup with guidance.
- A preset can only move up a tier with recorded evidence in
  PROVIDER-PRESETS.md. Community contributions follow the same rule.

## Coverage plan

1. **Bangladesh complete first**: every licensed IPTSP prefix we can
   evidence (096xx), Bangla Call verified first from owner's account.
2. **India next**: major SIP/IP providers, Hindi + English names.
3. **Global SIP**: well-known provider-neutral services and PBX patterns
   (office Asterisk/FreePBX/3CX-style templates).
4. **Country packs by demand**: preset bundle updates make adding a country
   a data contribution, not an app release. Contribution guide + issue
   template already in repo.

Regulation honesty: presets help users log into *their own* provider
account. TalkDak sells no minutes, holds no licence, and never markets
bypass/grey routes; country copy respects local IPTSP rules.

## Security

- Presets contain **no credentials, ever** — only public server settings.
- Signed preset bundles; a tampered bundle that redirects logins to a fake
  server is the attack this prevents. Bundle signing key stays with owner.
- TLS+SRTP mandatory where the provider supports it; UDP/cleartext presets
  carry the explicit amber warning before first login.
- Passwords go to Android Keystore / OS keychain only, never to any server
  of ours. There is no server of ours in the login path.

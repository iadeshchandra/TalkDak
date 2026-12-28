# TalkDak Privacy Policy

Last updated: 2026-12-28 · TalkDak টকডাক by SyncOps Studio

**Short version: TalkDak has no server. We collect nothing, sell nothing,
and cannot see your calls, contacts, or passwords.**

## What stays on your phone

- **SIP accounts and passwords** — stored on-device, password encrypted
  with Android Keystore (AES-256-GCM). Your password is sent only to your
  own provider's server when registering, exactly as any dialer must.
  TalkDak never runs a server that holds credentials.
- **Contacts** — read on-device only if you grant permission, to show
  names and favourites. Never uploaded.
- **Call log** — TalkDak keeps its own SIP log on-device. It does not
  request READ_CALL_LOG.
- **Call recordings** — off by default; only with the Settings switch on
  AND per-call confirmation that both sides agreed. Files stay in
  app-private storage on your phone. Never uploaded.
- **Settings, favourites, blocked numbers, backups** — on-device.
  Backups are encrypted with a password you choose; we cannot open them.

## Permissions, honestly

| Permission | Why | When asked |
|---|---|---|
| Microphone | Call voice | First SIP call / add account |
| Notifications | Incoming-call ringing | Account setup |
| Bluetooth | Headset names + routing | Opening audio-route picker |
| Contacts (optional) | Contact list | Opening Contacts |
| Phone / SIM (optional) | SIM calling, default-dialer role | Choosing SIM route / role |
| Camera (optional) | Scan setup QR only | Opening QR scan |
| Internet / network state | SIP to your provider, quality mode | — |

Never requested: SMS. No ads, no analytics, no trackers, no account with us.

## Your provider

Calls go through the IP-calling provider you already pay for. Their
privacy policy and call records apply to the call itself. If your provider
only offers unencrypted UDP, TalkDak warns you in amber — it never hides it.

## Children, changes, contact

TalkDak is a general-audience dialer, not directed at children. Policy
changes will be published in this file in the public repository with a new
date. Questions: GitHub issues at github.com/iadeshchandra/TalkDak.

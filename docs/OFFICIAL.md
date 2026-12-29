# Is this build official? (anti-clone proof)

TalkDak's code is AGPL open source — anyone may fork it. A fork is
welcome; a clone pretending to be TalkDak is not. Code can be copied
perfectly, so official identity rests on things a cloner cannot copy:
the signing key, the store listing, and this page in the official repo.

## Official channels (only these)

- Source: https://github.com/iadeshchandra/TalkDak
- Maker: SyncOps Studio — https://syncopsstudio.web.app
- Package ids: `app.talkdak.dialer` (Play flavour),
  `app.talkdak.dialer.foss` (FOSS flavour). Any other package id using
  the TalkDak name/logo is not official.
- Store listings: none yet (v1 pending device proof). When Play/F-Droid
  listings go live, their exact URLs will be added here first — a listing
  not linked from this page is not official.

## Signing fingerprint — the decisive check

Every official release APK/AAB is signed with the TalkDak release key.
Android only lets an update install over an existing app when the
signing certificate matches, so a clone can never silently update over
the official app.

- Release certificate SHA-256: **to be published here when the TD_*
  signing secrets are installed in CI** (owner step). Until then, no
  release APK is official — CI release builds without the key now fail
  closed instead of falling back to the public debug key.
- The debug key in this repo (`debug.keystore.b64`, password "android")
  is public on purpose so test builds update in place. **A debug-signed
  build is a test build, never an official release** — anyone can sign
  with it, which is exactly why it must never ship to users.
- In the app: Settings → About shows this build's package id and its
  actual signing-certificate SHA-256, computed on-device. Compare it
  with the fingerprint published here; mismatch = not official.

## Preset data

Provider presets ship bundled inside the signed APK (assets from
`data/providers/`), so preset integrity = APK signing integrity. There
is no remote preset download today. Any future preset-bundle update must
be signature-verified against a pinned TalkDak key before use; unsigned
or unverifiable bundles must be rejected, never applied — a tampered
preset could redirect logins to a fake server.

## If you found a clone

A same-name app that is not linked above, or whose About fingerprint
does not match: do not enter your SIP password. Report it via a GitHub
security advisory on the official repo.

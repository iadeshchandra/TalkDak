# Security policy

TalkDak handles SIP credentials and call audio, so security reports are taken
seriously and answered honestly.

- Report privately to the maintainer via GitHub (security advisory) — please
  do not open a public issue for a vulnerability.
- Credentials are stored AES-256-GCM encrypted with an Android Keystore key
  and decrypted in memory only. TalkDak runs no server that holds user
  credentials; any design needing one is out of scope permanently.
- TLS signalling and SRTP media encryption are mandatory by default with no
  silent cleartext fallback.

- Clone reports (same-name app, wrong signing fingerprint — see
  docs/OFFICIAL.md) also go via GitHub security advisory.
- Release builds fail closed without the official signing key; the
  public debug key must never sign a distributed release.

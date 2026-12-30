# Mobile-reality audit, 2026-12-31

Scope: app source, staged India presets, website landing, call
notes/tags/callback batch. Local fixes only, no push in this audit.
No Java in the build VM, so CI is the compile proof and the owner's
phone is the device proof. Static checks run: JSON and XML parse,
brace/paren balance, em-dash grep zero in shipped copy, every
FilterChip/TextButton carries a 48dp minimum height.

| # | Fix | Verdict | Evidence / change |
|---|-----|---------|-------------------|
| 1 | No em dashes in copy | Fixed | 89 in app, site, fastlane copy replaced; grep now zero; regression test pins message copy |
| 2 | English first, Bangla second | Fixed | Default language en, Bangla one tap; call-log notes dialog was English-only, now bilingual |
| 3 | Offline, no fake success | Fixed | SIP call blocked honestly when offline (SIM still works); backup save no longer reports success on a null stream; unknown mobile generation no longer shown as 4G; network hint refreshes per screen |
| 4 | Permission in-context | Fixed | Mic and notifications were asked at add-account; now mic at first SIP call/answer, notifications after account save or callback reminder, Bluetooth at route picker, contacts and camera on their screens |
| 5 | No unfinished sections | Fixed | Empty Global pack hidden (manual setup covers PBX); donation-coming text removed; India login now surfaces provider help link and username format |
| 6 | Floor-proof 2GB | Pass with fix | No-video Linphone, arm ABIs only, R8 release, lazy lists; contacts load moved off the main thread |
| 7 | Honest empty states | Pass | Accounts, log, contacts, diagnostics, provider list all explain the next step; unknown registration now reads Offline, not a dash |
| 8 | Premium UI | Fixed | Emoji icons removed from app and site, replaced with text and monogram tiles; emerald on navy canon kept |
| 9 | Accessibility 48dp | Fixed | 40 chips/buttons raised to 48dp minimum height; dial keys 56dp-plus, call buttons 60dp-plus, content descriptions on key surfaces |
| 10 | Elder mode | Pass with fix | 130 percent type persisted; total font scale capped at 1.75 so system-large plus elder cannot break layout; nav label 12sp |
| 11 | Deterministic | Pass | Pure logic for quality, routes, notes, presets; no invented scores, settings, or states |
| 12 | Account identity | Fixed | Identity on dialpad card, route chip (was generic SIP), in-call, incoming, notification, log rows, contacts chooser, diagnostics |
| 13 | Bluetooth P0 | Fixed | Headset by name, auto-route at connect; now also polls in-call so a headset connecting mid-call appears and auto-routes unless the user picked a route |
| 14 | Quality on slow network | Pass | Auto/Best/Balanced/Data-saver, Opus FEC and DTX caps, adaptive rate and jitter, EC/NS/AGC, live loss and jitter pill, provider codec honesty in docs/CALL-QUALITY.md |
| 15 | Anti-clone signing | Fixed | Release fails closed without TD secrets, R8 on; About now names a public-debug-key build as a test build, not an official release; release fingerprint still publishes after TD secrets land |
| 16 | Privacy, no custody | Fixed | No server, no analytics, Keystore passwords, encrypted backup (PBKDF2 600k, min 8, copy corrected), allowBackup false, cleartext off, recharge and provisioning links https-only, no SMS or call-log permission |

Callback reminder integrity (staged batch): one alarm per log entry
so same-number reminders cannot overwrite each other, future
reminders rescheduled on launch (alarms die on reboot), and the UI
warns plus asks notification permission in-context when a reminder
cannot show.

Still owed, unchanged by this audit: TD signing secrets, owner phone
proof (real Bangla Call call, Bluetooth switch, screen-off ring),
Bangla Call preset verification, R8 device smoke, domain and
trademark parked by owner decision.

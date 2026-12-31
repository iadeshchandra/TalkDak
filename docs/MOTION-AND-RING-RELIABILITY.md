# Motion and ring reliability

## Motion policy
Settings, Motion: Auto / Full / Reduced / Off (English first, Bangla second).
Precedence, most protective first: Android animator scale 0 (system
reduced motion) = Off; user Off = Off; elder mode caps at Reduced;
low-RAM flag, 2GB or less RAM, or battery saver caps at Reduced even
when Full is picked. Otherwise Auto = Full on capable phones.

Full: direction-aware tab/screen slide (tab order decides direction)
plus fade and 0.985 scale, 260ms; press scale 0.92; list items fade and
rise with 35ms stagger (first 9 only); looping pulses and animated call
backdrop allowed; call-connect avatar spring and status crossfade.
Reduced: fade only, press 0.97, no stagger, no loops, still backdrop.
Off: instant swaps, no press scale.

## Incoming ring reliability (no credential custody, no push server)
- The SIP engine lives in TalkDakApplication, not MainActivity.
  Destroying or swiping the activity no longer kills registration.
- A phoneCall foreground service (ongoing "TalkDak ready" notification
  naming the account) keeps registration alive screen-off. It starts
  only when a SIP account exists and stops when the last is deleted.
- A permanent ring-guard listener owns DND/block decline, the
  full-screen incoming notification and the call log, so they work
  with no UI alive. Notification has Answer/Decline actions, ringtone
  channel sound, vibration, public lock-screen visibility, 60s timeout
  and a brief wake lock.
- Network callback: Wi-Fi/mobile handover calls
  Core.setNetworkReachable + refreshRegisters (8s debounce), quality
  re-applied for the new network. Registration expiry 900s keeps the
  NAT route fresh. Deleted accounts are forgotten, never resurrected.
- Boot receiver re-registers after reboot (foreground service start is
  best-effort under Android background-start rules).
- Diagnostics opens with "Will it ring with the screen off?" naming
  every blocker: no account, not online, no network, notifications
  off, Android 14 full-screen permission off, battery restricted,
  each with its fix button. Battery button fires the direct exemption
  prompt first, settings list as fallback.

Honest limits: OEM battery killers can still stop any app; per-OEM
guidance in Diagnostics remains the fix. Device proof owed: screen-off
ring, swipe-away ring, reboot ring, Wi-Fi to mobile handover ring,
Android 14 full-screen permission flow.

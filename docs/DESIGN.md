# TalkDak — Design system (Phase 0)

Warm SyncOps, English-first (Bangla second), elder-honest. A dialer people trust with their
mother's number: premium feel, floor-proof on 2GB Android, dignity in every
screen. Honest UI only — no fake scores, no invented status. If a call is
not encrypted, the screen says so plainly.

## Colour

House canon adapted warm for voice:

| Token | Value | Job |
|---|---|---|
| navy-950 | #020617 | App background, deep surfaces |
| navy-900 | #0B1226 | Cards, sheets |
| navy-800 | #131C38 | Raised controls, dialpad keys |
| emerald-400 | #34D399 | Primary action, call button, live/online |
| emerald-600 | #059669 | Pressed states, light-mode primary |
| amber-400 | #FBBF24 | Warnings that must be seen (unencrypted, UDP) |
| red-500 | #EF4444 | End call, destructive, blocked |
| ink-50 | #F8FAFC | Primary text on navy |
| ink-400 | #94A3B8 | Secondary text on navy |

Rules: emerald means go/live/done, never decoration. Amber is reserved for
honesty warnings. Call button is always emerald; end-call always red; the
two never swap or blend. Contrast AA minimum, AAA for dialpad numerals.

Light theme mirrors the same tokens on warm off-white (#FAF9F6), navy text,
emerald-600 primary. Both themes ship; dark is the flagship look.

## Type

- **Language law (owner 2026-12-24): English first, Bangla second.**
  Most people do not want Bangla first. Default UI language is English;
  Bangla is a full one-tap option (welcome chips + Settings, order
  English | বাংলা). Bilingual labels read EN primary, BN secondary;
  welcome promise English large, Bangla smaller beneath. Provider and
  country names English first, local name second. Errors English first,
  Bangla second. Elder/Bangla users are never more than one tap away.
- Latin: Inter. Bangla: Noto Sans Bengali (system), tested at elder sizes. Numbers and SIP addresses: JetBrains Mono where alignment
  matters (dialpad uses Inter tabular figures, large).
- Bangla numerals (০১২৩৪৫৬৭৮৯) as a user option, never forced.
- Minimum body 16sp, dialpad numerals 28sp+, elder mode scales to 130%
  without breaking layout. TalkBack labels in the user's language.

## Shape and motion

- Radius: 16dp cards, 999dp call controls, 12dp inputs. One rhythm everywhere.
- Touch targets 56dp minimum on call controls, 48dp elsewhere. Gloves-and-
  grandmother test: if an elder cannot hit it first try, it is too small.
- Motion: 150–250ms, ease-out, only to explain state (route switch, ring).
  No decorative animation on the call screen. Reduced-motion honoured.
- Sheets and pickers render through a body-level portal equivalent —
  never trapped inside a header or card (house law from SyncOps/Sanatani).

## Signature screens (Phase 1 targets)

1. **Dialpad**: huge numerals, provider chip showing which account will
   call (Bangla Call 09649…), SIM1/SIM2/SIP chooser one tap away, emerald
   call button. T9 search in Bangla and English.
2. **In-call**: caller name huge, route picker as first-class row —
   earpiece / speaker / wired / each Bluetooth headset **by name** —
   encryption state stated in plain words, mute/hold/keypad in reach.
3. **Onboarding**: language chips (English | বাংলা), pick provider (English name first, local second),
   enter number + password, done. No account creation with us, ever.
4. **Diagnostics**: "why didn't it ring" in plain English (Bangla second) — registration
   state, battery-optimisation status per OEM, last error translated.

## Icon direction

Wordmark টকডাক with a call-arc mark: the ড carries a sound arc, emerald on
navy. No generic green phone glyph borrowed from stock dialers. Vector
master first, then adaptive icon + monochrome themed variant.

## Attraction pass (2026-12-24, owner: daily-use app must attract + retain)

- **First impression:** welcome hero — drawn TD+handset mark, promise
  "Your call, your provider, your phone." (Bangla smaller second), 3-step add-account visual,
  trust chips (free forever, no custody, Bluetooth, no ads). Skip door
  to SIM dialling always visible; never trap a new user.
- **Dialpad is the home people live in:** account identity card with
  pulsing ONLINE dot (honest states only), 44sp number, 76dp keys with
  T9 letters, press-scale + haptics, backspace long-press clears,
  hero emerald call button. Route chips SIM1/SIM2/SIP always visible.
- **Cards everywhere:** 16dp radius, provider/contact avatar initials,
  status pills, warm empty states with the TD mark — never a blank void.
- **Call screens feel alive, stay honest:** pulsing avatar ring, live
  timer, encryption pill (amber when cleartext), route picker sheet
  with headset names + icons, 88dp answer/decline.
- **Motion explains state:** 150–250ms screen fade/slide, press scale,
  status pulse. No decorative animation that delays a call action.
- **Light theme** mirrors tokens on warm paper (#FAF9F6), emerald-600
  primary; dark remains flagship default. Elder 130% intact in both.
- **Accessibility:** 48dp+ targets (56–88dp call controls), content
  descriptions on keys/routes/answer/decline, AA contrast both themes.
- Icon law updated: TD + calling handset + sound arcs (owner-locked
  2026-12-24) supersedes the ড mark direction above.

- **Competitor UI pass (2026-12-24):** see docs/COMPETITOR-UI.md.
  Account status pinned atop dialpad (Zoiper/NoxSIP), five titled tabs
  (Groundwire), letters under digits (Linphone), route pills + balance
  at call moment (CallerX), default-route setting Ask/SIM1/SIM2/SIP
  (NoxSIP routing mode), paste-number entry (Zoiper QR mechanic,
  no camera dep), advanced settings buried (MizuDroid anti-lesson).

# Call quality on slow networks

Owner law (2026-12-25): best call quality even on slow network.

## Modes (Settings → Call quality, persisted)
- **Auto** (default): Wi-Fi/5G → Best caps, 4G → Balanced, 3G/2G → Data-saver.
- **Best**: Opus cap 64 kbps, bandwidth cap 512 kbps, jitter buffer 60 ms.
- **Balanced**: Opus 32 kbps, 128 kbps, 80 ms.
- **Data-saver**: Opus 16 kbps, 64 kbps, 120 ms (more delay, fewer dropouts).

## What the engine sets (Linphone SDK 5.5 API)
- Adaptive rate control ON, algorithm `advanced`
  (`setAdaptiveRateControlEnabled`, `setAdaptiveRateAlgorithm`).
- Opus first; fmtp `useinbandfec=1;usedtx=1;maxaveragebitrate=<cap>`
  (in-band FEC repairs lost packets; DTX saves data in silence),
  `PayloadType.setNormalBitrate/setRecvFmtp/setSendFmtp`.
- Codec order Opus → G.722 → G.729 → G.711 (PCMU/PCMA);
  Data-saver puts G.729 second. Others keep SDK order as fallback.
- Adaptive jitter compensation ON + nominal buffer per mode
  (`setAudioAdaptiveJittcompEnabled`, `setAudioJittcomp`).
- Echo cancellation, noise suppression, AGC ON
  (`setEchoCancellationEnabled`, `setNoiseSuppressionEnabled`,
  `setAgcEnabled` — SDK documents AGC as experimental).
- Flexible FEC (RFC 8627) ON (`setFecEnabled`).
- Upload/download bandwidth caps per mode
  (`setUploadBandwidth`/`setDownloadBandwidth`, kbit/s IP bandwidth).

## Live indicator
In-call pill from `onCallStatsUpdated` CallStats: Excellent/Good/Weak
from worst of local/receiver loss % and jitter ms, plus negotiated codec.
No MOS is shown — SDK stats do not provide a trustworthy MOS here, and
we never fake a score.

## Pre-call hint
Dialpad shows Wi-Fi/5G/4G/3G/2G (transport + telephony type, bandwidth
fallback; no location permission). Slow network + non-Auto/Data-saver
mode shows a plain suggestion before the SIP call; call still proceeds.

## Honest limits
- **Provider codec support decides.** Most BD IPTSP providers negotiate
  G.711/G.729 only; if the provider refuses Opus, Opus tuning does
  nothing and quality is bounded by that codec + provider network.
- **G.729 may not be in the Maven AAR.** Linphone wiki: G729 is not
  built in by default (`-DENABLE_G729=ON`, licence extension for
  proprietary mode). We enable the payload if present; if the codec
  binary is absent, negotiation falls back — never a broken call.
  A self-built SDK is the route to guaranteed G.729 (Phase 2 decision).
- Adaptive rate control is core-global in SDK 5.5 (no per-codec switch);
  on G.711-only providers it can change packetisation — device proof on
  Bangla Call owed before claiming improvement.
- Nothing here is device-proven yet: real slow-network call on owner's
  phone is the proof. CI compile is not quality proof.

Sources (2026-12-25): Linphone Java API docs (Core, PayloadType,
CoreListenerStub, CallParams), Linphone wiki Codecs page.

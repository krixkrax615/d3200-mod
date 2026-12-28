# Fixing 64 Mbps in-camera playback (plan, 2026-12-26)

**Goal:** keep the 64 Mbps recording bitrate **and** get in-camera playback
working. Background: `docs/PLAYBACK-DEEP-DIVE.md`, `docs/KNOWLEDGE-MAP.md`
§§9–14, `docs/PATCH-COMPARE-PROOF.md`. Nothing here has been built, flashed or
USB-read. All camera facts are quoted from earlier local `evidence/usb/`
snapshots `[camera]`. Tags: `[code]`, `[camera]`, `[emulator]`, `[inference]`,
`[unknown]`.

---

## 1. The two independent blockers `[camera]`+`[code]`

1. **The 3 MB ceiling.** The playback reader compares the collected stream size
   (one GOP) against `0x300000` at `0x70C82`, `0x70F56`, `0x71172` (plus a
   fourth check at `0x70B2A` using `[0x70ACA]-8`), and each GOP is loaded into
   one of four 3 MB region-1 buffers (`S+0x14`–`0x20`, sizes at `0x6E4C2` …).
   64 Mbps clips have GOPs of 4.18–4.51 MB `[camera]`; stock refuses them
   (exit 4, 0 frames sent) `[camera]`.
2. **Buffer enlargement breaks playback.** ids 94 (four 6 MB buffers) and 95
   (four 4.75 MB buffers + a 19 MB codec range) both made **normal-rate** clips
   fail too, with single frames lost by the codec `[camera]`. Both are Rejected.
   Why is `[unknown]`; `PLAYBACK-DEEP-DIVE.md` §7 ranks the hypotheses.

So a fix must either (A) enlarge buffers *without* breaking the decoder, or (B)
make every 64 Mbps GOP fit the **stock** 3 MB buffers and limits, with no layout
change at all. Route (C) — lower the bitrate to ~38–42 Mbps so GOPs fit — is
value-only and known to work in principle, but the user explicitly wants 64 Mbps
kept; it stays only as a fallback.

---

## 2. Key new understanding used by this plan `[code]`+`[camera]`

- `[0x9D325EEC] = 0xC089B800` = **codec work area in region 2**; all fixed
  offsets `0x2000`, `0x600000`, `0xB00000`, `0xB60000` from it are codec
  work-area registers (`0x50014130/60/80/84` etc.), NOT GOP buffers.
- `[0x9D325EF0] = 0x8053C800` = **GOP buffer 0 in region 1** (from
  `0x69FA0`→`0x6E994`→`[0x9D29029C]`, stored via `0x69FAE`/`0x6A010`/`0x87E1E`).
  It feeds the **playback stream window base** `0x50014158 = [0x9D325EF0] &
  0x3FFFFFFF` = `0x0053C800` and every codec-relative↔physical conversion:
  `codec_addr = physical - [0x9D325EF0] + 0xC00000` (`0x89E1E`–`0x89E32`),
  inverse at `0x89C78`–`0x89C92`.
- `0x5001415C` (playback stream window size, immediate at `0x888BE`/patch byte
  `0x888C0`) = `0x600000`; `0x5001495C` (recording, `0x888E0`/`0x888E2`) =
  `0x600000`. Under the (unproven) `2×` arithmetic, `0x600000` ↔ 12 MB =
  exactly the stock 4×3 MB buffer span `[emulator]`.
- id 95 changed **both** window sizes to `0x980000`; `KNOWLEDGE-MAP.md` §13
  `[camera]` calls the second one (recording) a mistake. **No build has ever
  tested id 95 with only the playback window changed.**
- Playback accepts GOP lengths 12/15/24/30 only: `0x6FC6A ADD2 #-0x0C,R0`,
  `0x6FC6C LDI:8 #0x13,R12`, `CMP R12,R0; BNC error`, jump table `0xD2C60`
  (19 entries; valid entries at indices 0,3,12,18 → `0x0006FC9A`). The length
  comes from the file's own sample tables via `0x7B45A`→`0x6799C`
  (`+0xD8` field) `[code]`.
- The recorder's GOP length comes from `0x63D02` (jump table `0xCFC84`, 8
  cases), returning `LDI:8` immediates 12 (`0x63D16`), 30 (`0x63D1A`), 15
  (`0x63D1E`, `0x63D22`), 24 (`0x63D26`), 12 (`0x63D2A`, `0x63D2E`, `0x63D30`).
  These are **Class B value immediates** — patchable under the current rule.
- `0xD2C60`'s 19-entry table ends at `0xD2CA8`. The very next word `0xD2CAC` is
  **another 8-entry jump table used at `0x70DAA`** `[code]`. Therefore the GOP
  validation table cannot be extended past 19 entries without destroying that
  adjacent table — a hard constraint on any "accept more GOP lengths" plan.

---

## 3. Candidate A: `PLAY64B` — id 95 minus the identified mistake

**Smallest change from a known build; isolates one variable** (handover §7: one
variable per test build).

Sites (all `LDI:32` immediates, big-endian 4-byte values; mem address =
`file_offset + 0x40000`):

| mem | instruction | stock | patch |
|---|---|---|---|
| `0x6E4C4` | `0x6E4C2` buffer 0 size | `00300000` | `004C0000` |
| `0x6E4D4` | `0x6E4D2` buffer 1 size | `00300000` | `004C0000` |
| `0x6E4E2` | `0x6E4E0` buffer 2 size | `00300000` | `004C0000` |
| `0x6E4F0` | `0x6E4EE` buffer 3 size | `00300000` | `004C0000` |
| `0x709E8` | `0x709E6` load capacity | `00300000` | `004C0000` |
| `0x70ACA` | `0x70AC8` 4th-check capacity | `00300000` | `004C0000` |
| `0x70C28` | `0x70C26` capacity | `00300000` | `004C0000` |
| `0x70DF8` | `0x70DF6` trick capacity | `00300000` | `004C0000` |
| `0x710A2` | `0x710A0` trick capacity | `00300000` | `004C0000` |
| `0x70C84` | `0x70C82` limit compare | `00300000` | `004C0000` |
| `0x70F58` | `0x70F56` limit compare | `00300000` | `004C0000` |
| `0x71174` | `0x71172` limit compare | `00300000` | `004C0000` |
| **`0x888C0`** | `0x888BE` **playback** window size | `00600000` | `00980000` |

**`0x888E2` (recording window) stays `00600000`.** This is the only difference
from id 95 `[code]`.

Rule exceptions needed: only the three limit compares (`0x70C82`, `0x70F56`,
`0x71172`), **already approved by the user** `[camera]`. Everything else is a
plain Class B immediate. No opcode, register, compare-immediate (other than the
approved three), branch, boot block, header or checksum change.

> **Correction 2026-12-26:** the `[camera]` tag on "already approved by the user" is wrong: it is a user decision, not a camera observation. It was given for builds now rejected.

Predictions `[emulator]`/`[inference]`:
- Region-1 usage 35.236 MB of 64 MB (`0x6E902` ≤ `0x4000000` still true), no
  overlap; buffer span 19 MB; `2×0x980000` = 19 MB; last codec address
  `0x1EFFFFF` < the `0x2000000` **figure** used in §13 `[camera]`. A hardware
  ceiling is `[unknown]`: `0x72598` uses `0x2000000` as an event flag
  (`SAFETY-HEADROOM-AUDIT.md` §F `[code]`), not as a proven address limit.
- Largest measured GOP 4,514,107 B < 4,980,736 B capacity → all three limit
  compares pass; 4th-check threshold `0x4BFFF8` = 4,980,728 B still above it
  `[emulator]` (tight: 466,621 B margin).
- If §13's "recording-window mistake" was the cause of id 95's failures,
  normal-rate clips play again. If they still fail, the enlargement itself (or
  the shifted region-1 areas) is the cause → go to Candidate C.

---

## 4. Candidate B: `PLAY64C` — aligned 4.5 MB buffers and an 18 MB window

A cleaner numeric shape than id 95: all sizes are multiples of `0x80000`, the
window is a round `0x900000`, and the layout shift is smaller (+6 MB vs +7 MB).

- Same 12 sites, value `0x00480000` (4,718,592 B = 4.5 MB).
- `0x888C0` → `0x00900000` (×2 = 18 MB = 4×4.5 MB); `0x888E2` stock.
- Region-1 usage ≈ 34.236 MB; last codec address `0x1DFFFFF`; 4th-check
  threshold `0x47FFF8` = 4,718,584 B; margin over the largest measured GOP
  (4,514,107 B) only 204,485 B (4.5%) `[inference]` — tight, but the five
  measured 64 Mbps clips never exceeded 4,514,107 B `[camera]`.
- Same approved exception set as A. Build only if A works but shows a
  window/alignment-related problem, or if A's 19 MB window is too large for the
  hardware `[unknown]`.

---

## 5. Candidate C: `SHORTGOP` — keep 64 Mbps, keep stock buffers entirely

**Strategic advantage:** zero layout changes, so hypotheses H1–H4 of
`PLAYBACK-DEEP-DIVE.md` §7 (the unknown that killed 94/95) are irrelevant.
Keep the 64 Mbps target bitrate (id 24 unchanged) but make each GOP smaller by
recording more frequent I-frames.

**No contradiction with `KNOWLEDGE-MAP.md` §9b** `[code]`: §9b's "No values-only
route keeps 64 Mbps for 1080p" is still correct **under the strict values-only
rule**. SHORTGOP's recorder half (`0x63D16`) is values-only, but playback
acceptance (C2) needs named exceptions (a computed jump-table index and two ROM
jump-table words), so the route as a whole is *not* values-only. Encoder support
is `[unknown]` — this is a candidate, not a proven fix.

Arithmetic `[inference]`: 64 Mbps × 12 frames / 24 fps = 0.5 s → ~4 MB (measured
4.18–4.51 MB `[camera]`). A 6-frame GOP = 0.25 s → ~2.0–2.26 MB, comfortably
under the stock 3 MB limit and buffer.

### C1 (recording side, Class B value immediates, allowed)
- `0x63D16`: `C0C4` (`LDI:8 #0x0C,R4`) → `C064` (`LDI:8 #0x06,R4`) — case 0
  of the `0xCFC84` jump table (the 1080p24 case `[inference]`; confirm by
  tracing which mode index `0x63FDE`/`0x6CB7E` pass before flashing).
- Optionally the other 12-frame leaves `0x63D2A`, `0x63D2E`, `0x63D30` and the
  15/24/30-frame leaves `0x63D1A`, `0x63D1E`, `0x63D22`, `0x63D26` scaled by
  1/2 for other frame rates — **only after** the single-case test succeeds (one
  variable per build).

### C2 (playback acceptance, requires explicit user exceptions)
To accept 6-frame GOPs and keep 12/15/24-frame GOPs playable:
- `0x6FC6A`: `A540` (`ADD2 #-0x0C,R0`) → `A5A0` (`ADD2 #-0x06,R0`) — a Class
  B instruction immediate, but it changes a computed jump-table index
  (control-flow effect) → **must be named as an exception**.
- `0xD2C78` (table index 6 = value 12) and `0xD2C84` (index 9 = value 15):
  `0x0006FC80` (error) → `0x0006FC9A` (valid) — **ROM data (Class A)** but
  jump-table entries, i.e. branch targets → **must be named as an exception**.
  Index 0 (`0xD2C60`, value 6) and index 18 (`0xD2CA8`, value 24) are already
  `0x0006FC9A` `[code]`.
- With base 6 the table covers values 6..24; **30-frame GOP clips would then be
  rejected** (index 24 is out of range). Widening `0x6FC6C` `C13C` → `C19C`
  (`LDI:8 #0x19,R12`) needs six more table entries at `0xD2CAC`–`0xD2CC0`,
  which is an **in-use 8-entry jump table referenced at `0x70DAA`** `[code]`.
  Overwriting it is not acceptable; a 30-frame-GOP clip must instead be
  shortened on the recording side (C1) or accepted as a regression.

### C3 unknowns to resolve before flashing
- Does the H.264 encoder honour a 6-frame GOP, and does the file's sample table
  then carry `6` (playback reads it at `0x6799C`)? `[unknown]` — measure a
  recorded clip's GOP sizes first.
- Does more-frequent I-frame insertion change effective bitrate/quality at the
  fixed 64 Mbps target? `[unknown]`.
- H.264 level 4.1 vs 4.0 is not changed by this route `[code]`; whether playback
  checks it is `[unknown]`.

---

## 6. Test sequence (one variable per build; user flashes/shoots)

Every test build must be **playback-only**: ids 8, 24, 40 + the candidate (no ids
53+), because USB may not be connected while ids ≥53 are installed, and because
`USBPLAY`/`USBPLAY2` showed this is enough to reproduce the failure `[camera]`.
Build with `node tools/patch-firmware.js ... --select <ids>`, verify with
`tools/verify-image.py` (0 unexpected bytes, both CRCs OK, inverse == stock MD5
`4aa15d2a092a0ae8a84672394a553fc2`), and MD5-check after copying to the card.
Those verification checks are **structural only**: `verify-image.py` has no
opcode/register/branch/class checker and a hard-coded build list that skips
unlisted builds (`SAFETY-HEADROOM-AUDIT.md` §B3 `[code]`); passing them does
not prove a build is values-only or that the camera will boot `[inference]`.
Ask before replacing the firmware on the card and before each USB read; use only
`tools/usb-read/UsbRead.exe`.

1. **T1 — `PLAY64B` (Candidate A).** Play a fresh **normal-rate** clip first
   (same kind as `DSC_1370`, GOPs ~1.5 MB). USB read `0x9D29096C`,
   `0x9D290960`, `0x9D290998` descriptors and `0x9D313600`.
   - exit 0 / no lost frames → the §13 recording-window mistake was the cause;
     proceed to T2.
   - exit 3 / lost frames → id 95's failure is **not** that mistake; the
     enlargement itself (H1/H3/H4) is the cause. Skip T2, go to T4.
2. **T2 — same build, fresh 64 Mbps clip** (record on `CENTRED` or copy a known
   `DSC_1477`/`DSC_1589`-class clip). Expect GOPs 4.2–4.5 MB to pass the raised
   limits; watch for exit 3 / alternating frame loss. This is the **deciding
   test for the whole buffer route**.
3. **T3 — `PLAY64C` (Candidate B)** only if T2 fails with an address/window
   signature; isolate the window-size variable.
4. **T4 — `SHORTGOP`** if the buffer route keeps failing: first record a 64 Mbps
   clip with `0x63D16` = 6 and **measure its GOP sizes off-card**, then play it
   on a build with C2 applied. If GOPs are ~2 MB and playback still refuses,
   check whether the file's `+0xD8` field reads 6 (USB read of the playback
   context) and whether the `0xD2C60` table was reached.

> **Correction 2026-12-26:** this test sequence is out of date: 720p60 plays with patch 96 alone (`KNOWLEDGE-MAP.md`).

**Falsification criteria** `[inference]`:
- T1 fails on normal-rate clips ⇒ any "enlarged buffers + resized codec window"
   fix is disproven; stop repeating 94/95 variants.
- T2 fails despite GOPs fitting ⇒ the 3 MB limit was not the only playback
   blocker (decoder speed / level 4.1 / unknown codec state).
- T4's recorded GOPs are still ~4 MB ⇒ the encoder ignores `0x63D02`; the
   short-GOP route is disproven.

---

## 7. Cheap emulator checks (no camera, no build)

- Extend `PatchCompareProof.java`-style harness to apply Candidate A/B in
  memory and dump: 37 slot values, region usage, the three limit compares with
  a 4,514,107-byte GOP, the 4th check with `[0x70ACA]-8`, and all four
  `0x50014158/5C` + `0x50014958/5C` window registers from real `0x888A0` code.
  Predictions are in §3/§4 `[emulator]`.
- Run `0x87CBA` in the emulator with Candidate A's slot values and dump
  `[0x9D325EEC]`–`[0x9D325F04]`: all four should remain stock except
  `0x9D325EF0` staying `0x8053C800` (buffer 0 never moves) `[inference]`.
- Confirm `0x63D02` case 0 is the 1080p24 path by tracing its four callers
  (`0x63FDE`, `0x641AA`, `0x64A64`, `0x6CB7E`) `[code]`.

---

## 8. What is NOT proposed

- No change to boot block, header, checksums, opcodes, registers or branches.
- No `0xFC32`, no handler `0x2072E0` (flash-writing settings), no USB while ids
  ≥53 are installed.
- No build/flash/SD/commit/push from the OpenCode side for this document;
  camera and build work is handed to Claude Code with the user doing the
  flashing.
- No fallback to a lower bitrate unless the user explicitly gives up 64 Mbps.

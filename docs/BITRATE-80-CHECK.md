# 80 Mbps test build: static check on stock 1.04 (2026-12-26)

**Requested by Claude Code (paper study, read-only).** Patch 99 = id 24's 72
sites with `80,000,000` (`0x04C4B400`) instead of `64,000,000`
(`0x03D09000`), on top of `MAIN24` (ids 8, 24→99, 40, 53, 54, 56, 57, 58,
59, 60, 61, 68, 70, 90, 93, 96). Claude Code builds and verifies; this
document does **not** duplicate that. No build, SD write, flash, commit/push or
USB was performed.

**Sources:** `d3200-b1-full.asm` (100% disassembly), decoded stock image
`b830104a.bin` (mem = image offset + `0x40000`, big-endian), patch DB,
`docs/FIRMWARE-FULL-MAP.md`, `docs/RECORDING-FLOW.md`,
`docs/USB-FILESYSTEM-MAP.md`, `docs/KERNEL-MAP.md`, `docs/KNOWLEDGE-MAP.md`,
`docs/PARKED-OPTIONS.md`, `docs/PLAYBACK-DEEP-DIVE.md`,
`docs/FIX-64MBPS-PLAYBACK.md`, `tools/fr-harness/SensorProof.java`.
**Tags:** `[code]` disassembly/image/patch DB; `[camera]` camera-observed;
`[emulator]` harness result; `[unknown]` not established. **Strict rule from
the user: no guessing, no assuming; only proven statements are answers.
Reasoning/predictions are not presented as answers anywhere in this document;
where a cause, effect or prediction is unproven it is marked `[unknown]` with
a trace.** Formulas are given **only** where the stock values prove them.
Some earlier paragraphs were written before that rule and retain
`[inference]` / arithmetic tags: read them as **unproven observations, not
answers**; §1.4 and §5 state the current status.

---

## 1. Function `0x63940`: what derives from the bitrate, and clamps

### 1.1 What the function actually does `[code]`

`0x63940` (`STM1`, `ST RP`, `ENTER #4` at `0x63944`; ends `0x63D00`) is a
**pure selector**. It:
- takes `R4` (mode/quality index), `R5`, `R6`, `R7`, `[R14+0x018]`;
- selects one of five ROM jump tables (`0xCFC04`, `0xCFC14`, `0xCFC30`,
  `0xCFC4C`, `0xCFC68`) on the indices;
- in the leaves, loads **two `LDI:32` immediates**: `R9` (HQ bitrate) and `R8`
  (NQ bitrate). These are the 72 sites of id 24 / patch 99
  (`0x6398C`–`0x63CD6`);
- at `0x63CE0` checks only that both are **non-zero**; if either is zero it logs
  `"ERROR## encode: bitrate get error"` (`0xCFBC0`) through the logger
  `0x197C28` (an empty stub);
- at `0x63CF6`/`0x63CF8` **stores `R9` to `[R11]`** and **`R8` to `[R10]`** —
  two caller-provided pointers (`R11 = R7 = R14−0x08`,
  `R10 = [R14+0x018] = R14−0x04` in all five callers).

**Inside `0x63940` there is no rate-control calculation, QP limit, buffer-size
derivation, level field, clamp or saturation** `[code]`. `0x04C4B400`
(80,000,000) fits in a 32-bit signed/unsigned word and is non-zero, so the
function's only check passes. No `CMP`/`BNC` against a bitrate value exists
anywhere in `0x63940`–`0x63D00` `[code]`.

### 1.2 Downstream consumers (five direct callers) `[code]`

| call site | enclosing function | what happens to the HQ/NQ outputs |
|---|---|---|
| `0x64084` | `0x63F9E` | `HQ` (`[R14−8]`) → `LSR #3` = **bytes/s**; added to audio/overhead terms; divided into free space → remaining time (§3) |
| `0x64254` | `0x64184` | same `HQ/8` bytes/s; multiplied by duration → **estimated file size** (§3) |
| `0x64D4E` | `0x64D0C` | checks both outputs non-zero then passes HQ/NQ as stack args to `0x6A16E` |
| `0x6617A` | `0x66150` | `HQ/8` plus a per-mode multiplier table `0xCFD48` (8 cases) → division helper `0x26BB6A` |
| `0x6C9AA` | `0x6C890` | stores HQ to `[R8+0x14C]` |

`0x26BB6A`/`0x26BC82` are unsigned 32-bit **division helpers**
(`DIV0U` + 16×`DIV1`, quotient from `MDL`) `[code]`. All five callers use
`LSR #3` on the HQ value, i.e. `bytes_per_second = bitrate_bps / 8`
`[code]`+`[inference]`.

**Proven arithmetic** `[code]`: at `0x63F9E` the remaining-time estimate is
`free_bytes / bytes_per_second` (via `0x26BB6A`), then `× 1000` (`MULU #0x3E8`)
→ milliseconds, minus `0x7D0` (2000 ms), clamped to `0x124F80`
(1,200,000 ms = 20 min). At `0x64184` the size estimate is
`bytes_per_second × seconds` (`MULU`, `MOV MDL`). These are the only exact
bitrate-derived formulas found.

### 1.3 Clamps and overflow `[code]` + `[inference]`

- **No clamp on the bitrate value itself** was found in `0x63940` or its five
  callers `[code]`. The only near-bitrate checks are: non-zero check
  (`0x63CE0`), `bytes_per_second ≥ 1000` sanity (`0x640A8` `CMP #0x3E8,R5`),
  and `0x63FB0`/`0x64A8C` clamps of a **free-space/file-size** value to
  `0xFFF7FFFF` (§3).
- **32-bit product overflow is possible in the size estimate**: `0x642AA`
  `MULU R4,R10` with `R10 ≈ bytes/s` and `R4 ≈ seconds`, `MOV MDL,R9` keeps
  only the low 32 bits. At 80 Mbps (10,000,000 B/s) × 1202 s ≈ 1.2×10¹⁰ >
  2³²; at 64 Mbps × 1202 s ≈ 9.6×10⁹ > 2³² as well, so this is **not new at
  80 Mbps** `[code]`+`[inference]`. Which of the two `MULU` results actually
  feeds the display, and whether an overflow is visible, is `[unknown]`.
- **QP limits / rate-control / level field**: no code was found that derives a
  QP bound, rate-control parameter, encoder buffer size or H.264 level from
  these immediates. The MP4/avcC writer (`0x75618`–`0x83976`, `avcC` at
  `0x81346`/`0x825B4`/`0x837EC`) builds boxes from stored fields and hardware
  config; no `0x29` (level 4.1) literal or bitrate-derived level write was
  found `[code]`. Where the SPS level byte comes from is `[unknown]`.
- **§1.4 gives the code-proven path** from `0x63940` to the codec config block
  and the width of the halfword written there. Whether that halfword is the
  encoder's rate target, and whether there is a resulting ceiling on the
  bitrate, is `[unknown]` (traced in §1.4). No clamp on the bitrate value was
  found in FR code `[code]`.
- **Other bitrate-looking constants** (not part of `0x63940`): `0xAC75E`
  ladder (`25M/17.5M/12.5M` vs `20M/~14M/10M`) noted in `TESTING.md` as
  "unaccounted for; consumer unidentified", plus `0xABD20`/`0xABD36`
  (`0x007A1200`/`0x003D0900`), `0xAC786`, `0x192EBC` (`0x00989680`),
  `0x56D232`/`0x56D24A` (`0x005B8D80`). Patch 99 does not touch them; whether
  any is a second encoder target is `[unknown]`. **No clamp above which
  80,000,000 is cut was found** `[code]`, but the encoder hardware's own
  internal limit is `[unknown]` (the codec program `0xB1400`–`0xCD224` looks
  encrypted `[guess]`).

### 1.4 Where the bitrate reaches the codec config — code proof, cause `[unknown]`

**Camera result (Claude Code, 2026-12-26)** `[camera]`: `MAIN24_80` recorded at
**14.3–14.5 Mbps** instead of 80 (64 Mbps builds give 61–65). Claude Code's
hypothesis: the target is truncated to 26 bits,
`80,000,000 mod 2^26 = 12,891,136` (12.89 Mbps). **The hypothesis is neither
proven nor disproven as the cause: `[unknown]`.** What the code proves is the
path and the field width below; no causal claim about the camera result is
made.

#### The proven chain

1. `0x63940` produces HQ (`R9`) and NQ (`R8`) in **bps**, stored to the caller's
   locals `[R14−0x008]` (HQ) and `[R14−0x004]` (NQ) `[code]` (§1.1).
2. `0x64D0C` passes those locals as register args `R6` (HQ) and `R7` (NQ) to
   `0x6A16E` (`0x64D7E`, `0x64D84`) `[code]`.
3. `0x6A16E` divides **both by 1000** with `0x26BB6A` (`0x6A1BA`–`0x6A1C8`,
   `0x6A1CA`–`0x6A1D8`), giving **kbps**: HQ/1000 into `[R14−0x008]`,
   NQ/1000 into `R7`. At `0x6A284` it reloads HQ/1000 into `R6` and calls
   `0x89F9E` at `0x6A28C` with `R6 = HQ/1000`, `R7 = NQ/1000` `[code]`.
4. `0x89F9E` is the **codec config writer**: it takes `[0x9D325EEC]` (the codec
   work-area base, `0xC089B800` `[camera]`) and writes 16-bit `STH` fields at
   `+0x1804`…`+0x183C`, `+0x1B88`…`+0x1B8C` `[code]`. Using the FR frame
   layout from the emulator's own `ENTER`/`STM0`/`STM1` implementations
   (`FrInstructionSet.java`: `ENTER` stores R14 at `[R15−4]`, `R14=R15−4`,
   then `R15−=imm*4`; `STM0` stores descending `R7,R6,R4`; `STM1` stores
   `R11,R10,R9,R8`), at `0x89F9E` `[R14,0x01C]` = **saved `R6`** and
   `[R14,0x020]` = **saved `R7`**, i.e. the two kbps values `[code]`.
5. The writes that consume them `[code]`:
   - `0x8A056 LD @(R14,0x01C),R4` → `0x8A05E EXTSH R4` →
     `0x8A064 STH R4,@(0x1806,codec_base)` — **HQ kbps as a 16-bit halfword**;
   - `0x8A066 LD @(R14,0x020),R1` → `EXTSH R1` →
     `0x8A070 STH R1,@(0x1808,codec_base)` — NQ kbps as 16-bit;
   - `0x8A082 STH R4,@(0x1822,codec_base)` — HQ kbps again
     (this and `+0x1808`/`+0x1820` only when `R11==1`, `0x8A060`).
   Offsets `0x1806`, `0x1808`, `0x1822` are referenced **only** by `0x89F9E`
   in the whole disassembly `[code]`, so this is the sole FR-side path for the
   bitrate target into the codec config block.
6. `0x89F9E` then calls `0x89EC4` (clears the config area via `0x26C1D2`), and
   `0x6A16E` finishes with `INT #0x40` and `0x69E50` (codec event dispatcher)
   `[code]`. What reads the config block after that, and what `+0x1806` means
   to the encoder, is `[unknown]` (traced separately in
   `docs/ENCODER-PROGRAM.md`). The **field width of the `STH` + `EXTSH` pair is
   16 bits** `[code]`.

#### Arithmetic `[code]` + `[inference]`

| target | `/1000` (kbps) | `EXTSH`/`STH` → 16-bit | resulting rate |
|---|---|---|---|
| `0x03D09000` = 64,000,000 | 64,000 (`0xFA00`) | `0xFA00` = 64,000 | 64 Mbps ✓ `[camera]` |
| `0x04C4B400` = 80,000,000 | 80,000 (`0x13880`) | **`0x3880` = 14,464** | **14.464 Mbps** ✓ matches 14.3–14.5 `[camera]` |
| 26-bit hypothesis | — | 12,891,136 bps | 12.89 Mbps video (+ ~1.5 Mbps audio ≈ 14.4 Mbps container) |

`80,000 − 65,536 = 14,464` (or `0x04C4B400 / 1000 mod 2^16`). `EXTSH`
sign-extends the low halfword, but `0x3880 < 0x8000`, so it stays positive;
`STH` writes the low 16 bits regardless `[code]`.

**Status of the 26-bit hypothesis:** `[unknown]` — neither proven nor
disproven as the cause of the camera result. Code proves the following absence
facts `[code]`: no `0x03FFFFFF` mask on this path (the only four occurrences
are **read** accessors for `0x40190108`–`0x40190114`, a display/graphics
register block, `0x1A6F7A`–`0x1A6FB0`); no `LSL/LSR #6` on the bitrate path;
no bitrate-derived 26-bit field. Code also proves a **16-bit kbps halfword**
on the path (`§1.4` step 5). Whether either fact explains 14.3–14.5 Mbps is
`[unknown]`; the numerical agreement in the table above is arithmetic, not a
proven cause.

**Remaining unknowns and traces**:
- Whether `+0x1806` is the rate target or a rate-control parameter →
  `[unknown]`; trace: the codec's own program and its config-block reader
  (`docs/ENCODER-PROGRAM.md`).
- Whether the codec reads the halfword as unsigned, and whether another config
  field sets or caps the rate → `[unknown]`; same trace.
- Whether there is any ceiling on the reachable bitrate, and whether 80 Mbps
  could be reached by values-only changes → `[unknown]`; no ceiling is
  asserted here.
- Whether Claude Code's 14.3–14.5 Mbps is a video-only or container rate →
  `[unknown]`; the answer affects which arithmetic applies, not the code proof.

---

## 2. Recording side: buffers vs 80 Mbps, and "recording interrupted"

### 2.1 Buffer chain and sizes `[code]` (docs: `[code]`)

```
sensor → chip 2 → picture stage (slots of 0x3F0000 B)
  → recording picture task 0x240FF8 → resize → queue of 9 frames
  → encode_cc 0x64E64–0x6508C → H.264 hardware → 10 stream buffers
  → encode_ent 0x64828–0x66426 (the writer) → MP4 box writer → SD
```
(`FIRMWARE-FULL-MAP.md` lines 125–150; `RECORDING-FLOW.md` lines 22–40;
`USB-FILESYSTEM-MAP.md` lines 245–260.)

The **memory-manager layout** `0x6DDCC` calls the slot helper `0x6E338`
(1 KB-align, `ST R4,@R5`, advance cursor by `R7`) 32 times `[code]`. The
first group is **8 consecutive slots of `0x1A0000` = 1,703,936 B (1.625 MB)**
at `0x6DDF6`–`0x6DE6A`, starting at `[0x9D290128]+0x8C`; the camera
snapshot's `0x9D2901B4`–`0x9D2901D0` array holds 8 pointers spaced
`0x1A0000` starting at `0x80000000` `[camera]`. Total ~13.6 MB of buffering
`[code]`+`[camera]`; the docs say "10 stream buffers", so the exact buffer
count is `[unknown]` (likely 8 layout slots + 2 elsewhere).

**Against 80 Mbps**: 10,000,000 B/s; 13.6 MB ≈ **1.36 s** of stream in those
slots, versus ≈1.70 s at 64 Mbps `[inference]`. There is **no bitrate-dependent
size in the layout** — the stream-buffer sizes are fixed `0x1A0000` values,
not derived from `0x63940` `[code]`. So patch 99 changes the *fill rate*, not
the buffer geometry. Whether the card/encoder sustains 10 MB/s is `[unknown]`;
`PARKED-OPTIONS.md` lists "card or encoder may not keep up" as the risk.

### 2.2 What triggers "Recording interrupted" on a slow card `[code]` + `[camera]`

The UI text `"Recording interrupted.\nPlease wait."` exists at `0x72DB4D`
(and `"Recording interrupted."` at `0x72EB24`) in the message-string table
`[code]`; how the UI selects it is `[unknown]`. The firmware's own named stop
paths are:

| Path | Address | Trigger |
|---|---|---|
| `"WARNING## encode_ent: buffer full detect (slow media)"` | string `0xCF438`, used at `0x660E4` in `0x660D4` | `0x6DD9A` (`INT #0x40`, R12=`0xB4`, R5=3) returns a free-buffer count in `R4`; `CMP #2,R4` at `0x660E0` → **if ≤ 2, log and return `0xFF`** `[code]` |
| `"buffer full detect (audio buffer full)"` | `RECORDING-FLOW.md` line 60 | `[code]` (doc quote; exact address `[unknown]`) |
| `"movie: buffer over end"` | `0xCE5F8`, handlers `0x62C30` and `0x6363C` | call `0x62034` with `R4=3`, return 3 `[code]` |
| `"movie: media full end"` | `0xCE610`, handler `0x62C12` | call `0x62034` with `R4=2`, return 2 `[code]` |
| `"movie: fatal error end"` | `0xCE5E0`, handler `0x62C4E` | call `0x62034` with `R4=4` `[code]` |
| `"ERROR## encode: mbox write error call back %d"` | `0xCFAD8` at `0x63F70` | mailbox write failure `[code]` |
| watchdog / "encode skip sync" / "frame missing" | `RECORDING-FLOW.md` lines 62–64 | sync or stream events missing `[code]` |

`0x62034` is the stop dispatcher: jump table `0xCE534` (5 entries →
`0x6204C`/`0x62054`/`0x62054`/`0x62050`/`0x62054`) sets `R5` = 0/3/3/1/3,
calls `0x5E5BE`, then raises event flag `0x200000` (`INT #0xD0`,
R4=`0x3A`) `[code]`.

**`[unknown]`: what triggers `"Recording interrupted."` on a slow card on the
camera.** Code proves the individual paths in the table above (`0x660D4`,
`0x62C30`, `0x62034`, the UI string at `0x72DB4D`) and that `0x660E0` logs
"buffer full detect (slow media)" when the free-buffer count is ≤2 `[code]`.
It does **not** prove that this chain is what the camera took for any given
clip, nor that raising the bitrate would trigger it. Trace: read the camera's
event/log state after a slow-card stop; link the stop reason (`0x62034`
argument) to the observed message. The 1.70 s / 1.36 s headroom figures in
§2.1 are arithmetic, not a camera result.

---

## 3. Clip stop limits and the remaining-time estimate

| Limit | Address / value | Evidence |
|---|---|---|
| **20-minute time limit** | `0x124F80` = 1,200,000 ms, at `0x640DC`, `0x640E6`, `0x6427C`, `0x6428C`, `0x653B4` | `[code]`; `KERNEL-MAP.md` lines 144–150 describes the (disabled-upstream) branch tweaks |
| **4 GB / FAT32 file limit** | `0xFFF7FFFF` = 4,293,918,719 = `0x100000000 − 0x80000` (4 GB − 512 KB); clamps at `0x63FB0` (remaining-time calc), `0x64A8C`/`0x64A98` (recording setup), also `0x5E9A4`, `0x169622`, `0x16B7E6`, `0x191A4C`, `0x191BDA`, `0x191C80`, `0x2045A4` | `[code]` + `[inference]` (the constant's meaning as a FAT32 cap is inferred from its value and the camera note below) |
| **~2 MB reserve** | `0x200800` (2,101,248) or `0x200400` (2,098,176), subtracted from free space at `0x63FC8`/`0x63FD0`, `0x64198`/`0x641A0`, `0x64AAE`/`0x64AB6` | `[code]`; purpose `[unknown]` |
| **2-second reserve** | `0x7D0` = 2000 ms subtracted at `0x640C6`–`0x640D6` | `[code]` |
| **Free space / media full** | `0x6999E` (calls `0x6D412` with `0xD133C`); `"movie: media full end"` `0xCE610` → stop reason 2 | `[code]` |
| **FAT32 4 GB timing** | at 64 Mbps ≈ 8.5 min to 4 GB, before the 20 min limit binds; stock ~24 Mbps ≈ 22 min | `KERNEL-MAP.md` lines 152–154 `[code]` |

Arithmetic only (not a camera prediction): 4,293,918,719 B ÷ 10,000,000 B/s ≈
**429.4 s ≈ 7.2 min** at 80 Mbps and ÷ 8,000,000 B/s ≈ 536.7 s ≈ 8.9 min at
64 Mbps. Whether a clip actually stops at the 4 GB cap, and what the camera
does at 80 Mbps, is `[unknown]`. No code was found that stops on a
**free-space** threshold other than via `0x6999E` and the media-full handler;
the exact free-space test is `[unknown]`.

### Does the remaining-time display use a fixed bitrate table?

**No fixed bitrate table was found** `[code]`. The estimate `0x63F9E`
("remaining time") derives its divisor from the **patched bitrate itself**:
`0x63940` → `HQ` → `LSR #3` (bytes/s) → `0x26BB6A(free_bytes,
bytes_per_second)` → `×1000` → ms, minus 2000 ms, clamped to 20 min
(`0x640DC`/`0x640E6`). `0x64184` ("size estimate") likewise multiplies the
bitrate-derived bytes/s by seconds. Whether the displayed remaining time
actually changes with patch 99 is `[unknown]`; no camera or emulator result
for that display was produced in this study.

There **are** two fixed tables in the same functions, but neither is a bitrate
table `[code]`:
- `0xCFCBC` / `0xCFCD8` (8 entries each, keyed by `[R8+0x14]`): constants
  `0x1680` (5760), `0x3840` (14400), `0x1C20` (7200), `0xE10` (3600),
  `0x2EE0` (12000), `0x1770` (6000), `0x1680`, `0x1680`, divided by the
  **GOP length** from `0x63D02` (12/15/24/30) via `0x26BB6A`. Meaning
  `[unknown]` (looks like audio/frame-timing terms).
- `0xCFD48` (8 cases, used in `0x66150`): multipliers `0x17`, `0x3B`,
  `0x1D`, `0x0E`, `0x32`, `0x19`, `0x18` — meaning `[unknown]`.

Both are independent of the bitrate value; no `0x03D09000`/`0x04C4B400`
constant exists outside the 72 id-24 sites `[code]`.

---

## 4. Playback: 720p60 30-frame group at 80 Mbps vs the 3 MB buffers

### 4.1 The fixed surfaces `[code]` + `[camera]`

- Four GOP buffers, sizes `0x300000` = **3,145,728 B**, at `0x6E4C2`,
  `0x6E4D2`, `0x6E4E0`, `0x6E4EE` (addresses `0x8053C800`,
  `0x8083C800`, `0x80B3C800`, `0x80E3C800` `[camera]`).
- Three limit compares `0x70C82`, `0x70F56`, `0x71172` (`CMP #0x300000`);
  fourth check `0x70B2A` using `[0x70ACA]−8` = `0x2FFFF8` = **3,145,720 B**
  `[emulator]`.
- Above the limit: log `0xD2790`/`0xD2768`/`0xD2740` ("decode_read: stream
  size over"), `0x9D29096C = 4`, event flag `0x200`; stock firmware refused a
  64 Mbps clip with a 3,953,857-byte GOP: **exit 4, 0 frames sent**
  (`KNOWLEDGE-MAP.md` §13 `[camera]`).

### 4.2 Arithmetic on a 30-frame 720p60 group at 80 Mbps (not a camera answer)

Computed values from the constants above; the strict rule means these are
**arithmetic observations, not a claim about what the camera does**:

- 30 frames at 60 fps = 0.5 s. Video: `80,000,000 / 8 × 0.5` =
  **5,000,000 B**. Audio: PCM (container-rate measurements in
  `TESTING.md`/§9: ~1.5–1.8 Mbps including audio) ≈ **0.1 MB** per 0.5 s.
  Total ≈ **5.1 MB**, which is ~1.9 MB over the 3,145,728 B limit.
- `GOP720` at 64.7 Mbps with **15** frames per group had largest group
  2,095,842 B (`KNOWLEDGE-MAP.md` line 295 `[camera]`). Scaling that measured
  group by bitrate gives ≈2.59 MB for 15 frames and ≈5.18 MB for 30 frames;
  linear scaling is **not proven** (`[unknown]`).
- `MAIN24` includes patch 96 (`0x63D1A`, `LDI:8 #30→#15`), and `GOP720`'s
  64 Mbps playback works with sound (`KNOWLEDGE-MAP.md` lines 295, 302
  `[camera]`).

**`[unknown]`**: whether any 720p60 group at 80 Mbps fits the 3 MB buffers,
whether an 80 Mbps 15-frame group keeps sound, and what the camera does with
such clips. Trace: measure an actual clip's `stsz` and run `PlayProof`'s three
checks on the measured size; then a camera playback test (Claude Code's side).

### 4.3 Audio-per-chunk logic `[code]` + `[camera]` + `[unknown]`

`0x67736`–`0x67860` (inside function `0x67084`) sets **`[R8+0xF0]` = audio
samples per chunk**, chosen from the **timescale** fields, not from the
bitrate:
- outer branch on `R0 == 0xBB80` (48,000) then `[R8+0xCC]` compared against
  `0x61A8` (25,000) → `0x5A00` (23,040); `0x7530`/`0x5DC0`/`0xEA60`
  (30,000/24,000/60,000) → `0x5DD8` (24,024); `0x3A98` (15,000) → `0xBBB0`
  (48,048); `0x960` (2,400) → `0x5DC0` (24,000); `0xC350` (50,000) →
  `0x5A00`; else log `"ERROR## format: not support media time scale"`
  (`0xD0B78`) and return `0xFF`.
- inner branch on `[R8+0xE0] == 0x5DC0` (24,000): timescale 25,000 →
  `0x2D00` (11,520), 30,000/24,000/60,000 → `0x2EEC` (12,012), 15,000 →
  `0x5DD8`, 2,400 → `0x2EE0` (12,000), 50,000 → `0x2D00`;
  `0xAC44` (44,100) → `0x5622` (22,050); else log `0xD0B48`, return `0xFF`.

So the audio chunk count is **frame-rate/timescale driven**, not bitrate
driven: patch 99 does not change it. Its relationship to the **group length**
is `[unknown]` — `KNOWLEDGE-MAP.md` line 300 says "Playback also expects a
fixed number of audio samples per chunk (`0x67736`–`0x67860`) and discards
others", but line 302 `[camera]` records that the predicted silent sound for
15-frame `GOP720` clips was **wrong** (the clip played **with** sound), so
"the audio-count reading is not reliable". Whether a different group length
changes audio, and whether an 80 Mbps 15-frame 720p60 clip keeps sound, is
`[unknown]` and must be tested on camera (Claude Code's build).

---

## 5. Summary of unknowns / what the camera test must decide

1. **Why `MAIN24_80` recorded 14.3–14.5 Mbps** → `[unknown]` (camera fact is
   `[camera]`; the cause is not proven). Code proves a 16-bit kbps halfword on
   the path (§1.4) and no clamp in FR code; whether that field is the rate
   target, whether the halfword is unsigned, and whether another codec config
   field caps the rate are `[unknown]`, traced in `docs/ENCODER-PROGRAM.md`.
   No ceiling is asserted.
2. Whether the SD card / `encode_ent` sustains 10 MB/s without the ≤2-free-buffer
   slow-media stop; static sizes are fixed, the outcome is `[unknown]`.
3. Whether the 4 GB cap is reached in ~7.2 min (predicted) and whether the
   remaining-time display shows a sensible (possibly 32-bit-overflowed) value.
4. Whether a 15-frame 720p60 group at 80 Mbps stays under 3,145,720 B with
   sound; scaling says yes with ~17% margin, camera proof is needed.
5. Where the H.264 level byte comes from, and whether playback checks level 4.1
   `[unknown]`.

**Recovery caveat for any build**: the updater is part of the main program; if
a build stops it before the menu, there is no proven recovery
(`BRICK-SAFETY.md` correction 2026-12-26) `[code]`+`[unknown]`.
Nothing here was built or flashed.

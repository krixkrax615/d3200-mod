# Video Pipeline — reverse-engineering notes

Reverse-engineering map of the D3200 1.04 video record path. Every address below was
confirmed against the firmware bytes (not inferred). Address convention:
`mem = block1_file_offset + 0x40000`.

> **Correction 2026-12-26:** "not inferred" covers addresses at most. Several meanings below were disproved. In particular `0x40050100/02` is HDMI output and does not set the field of view; the "complete mechanism" section failed on camera. 1:1 was reached through sensor and picture tables, without the window-struct or validator changes proposed here.

These notes are not a declaration that any proposed patch is safe or effective. Firmware
addresses may be confirmed while runtime path identity and behavior remain unproven. See
[BRICK-SAFETY.md](BRICK-SAFETY.md).
## Superseded in part (2026-12-25)
This is the working log, kept as written. Attempts 41-51 all failed on camera, so its later claims
that a register or table "is" the FOV or the readout window are disproven or unproven. The
`0x40050000` block and the table `0x30B11C` are HDMI output, not the ISP or the kernel. Current
status: [FIRMWARE-MAP.md](FIRMWARE-MAP.md) §4-5.

## Current evidence (2026-12-23)
- Window-constant builds have produced no observed FOV change. The last reported camera
  test used ids 8, 22, 24, 29; it did not isolate a single window patch.
- Ids 30 and 31 were not camera-confirmed. Treat path identity and “all setters” claims
  below as static hypotheses, not as a working 1:1 implementation.
- The sensor readout programming path was found on 2026-12-25 (`FIRMWARE-MAP.md` §6). It does not
  use the window tables described below. Do not build another window-table variant.
---
## The pipeline

```
sensor readout window  →  scaler  →  RASTER SETUP  →  output crop (ROI)  →  bitrate  →  H.264
   0x1DB1A8/0x1DB1BC        —        0x6D6D4 (THIS)      0x610A4-0x6114E      0x63900-
   6016x3384                             ↓                                      0x63D00
                                  encoded raster size
```

### 1. Sensor readout window — `FUN_5019b142`, jump table `0x320EF8`
`FUN_5019b142(selector, *w, *h, *x, *y)` returns a 4-value window via an indirect jump
through `0x320EF8`, indexed by hw reg `0x680065CC`. Caller `FUN_5019b1ea` writes it to hw
regs `0x68006254/58`. Default (selector ≥ 9) = `6016×4000`, x=96, y=64.

**All 9 cases (decoded from the case bodies at `0x1DB158`–`0x1DB1D0`):**

| case | body | w × h | x/y (=aspect) | meaning |
|---|---|---|---|---|
| 0, 1, 3, 6 | `0x1DB158` `0x1DB16C` `0x1DB194` `0x1DB1D0` | 6016×**4000** | 96/64 = 3:2 | **photo sensor (24 MP)** |
| 2 | `0x1DB180` | 6016×**4000** | 80/64 = 3:2 | photo sensor |
| 4, 5 | `0x1DB1A8` | 6016×**3384** | 96/54 = 16:9 | video / Live View |
| 7, 8 | `0x1DB1BC` | 6016×**3384** | 96/54 = 16:9 | video / Live View |

`x/y` are **aspect parameters** (96/54 = 1.778 = 16:9; 96/64 = 1.5 = 3:2), not offsets.

**How the case is chosen (verified at `0x1D72A6`–`0x1D72FC`):**
```
R4 = 0x90 ; call SUB_001c4438 ; R4 += R8
STB R4 -> 0x680065CC          ; and the same value -> 0x680065CD
```
The selector is **computed at runtime** (`SUB_001c4438(0x90) + mode-offset R8`), not a
fixed constant. So which of the 9 cases runs depends on live camera state — which is why
patching a subset of cases cannot be assumed to hit the video path.

**Window is written straight to hw:** each case body ends in `STH R0,@R6` with
`R6 = 0x68006254` (and `0x68006256/58`) — so if a case executes, the window register
definitely changes. A no-FOV-change result therefore means the case was not executed.

Patch **id 22** changes only the two 16:9 bodies (cases 4/5/7/8) to 1920×1080 — the correct
video target. **Cases 0,1,2,3,6 are the stills path and must not be touched** (see id 26).

⚠️ **On-camera result:** id 22 produced **no FOV change at all**. Since it covers every 16:9
case, either (a) the camera was not running that build, or (b) `FUN_5019b142` is the
display/Live-View path and the video *encoder* readout is configured elsewhere — best
candidates now the 16:9 zoom ladder at `0x2906E8` and the mode table at `0x28A052`.

### 2. Raster setup — `0x6D6D4` (and twin `0x6D794`)  ← **this is where output size is set**
Four modes, dispatched by `CMP #4,R5` (bound check — **code, cannot touch**) through a
**data** jump table at `0xD205C` (twin `0xD206C`). Each case sets a buffer size and three
dimension immediates. All are `LDI:20`/`LDI:32` immediates = **Class B, data-only**.

| mode | buffer imm | `R10` stride | `R9` width | `R8` height | raster | Y bytes needed |
|---|---|---|---|---|---|---|
| 0 | `0x1FE000` | 1920 | 1920 | 1080 | 1920×1080 | 2,088,960 |
| 1 | `0xE1000` | 1280 | 1280 | 720 | 1280×720 | 921,600 |
| 2 | `0x4B000` | 640 | 640 | 424 | 640×424 | 307,200 |
| 3 | `0x4B000` | 640 | 320 | 216 | 320×216 | 307,200 |

Addresses (mode 0/1/2/3): buffer at `0x6D6EC`/`0x6D700`/`0x6D712`/`0x6D724`;
dims at `+0x6`/`+0xA`/`+0xE` from each buffer. Twin function repeats the same four at
`0x6D7AC`/`0x6D7C0`/`0x6D7D2`/`0x6D7E4`.

**This is why crop patches failed.** Ids 13–20 edited the *output crop* function
(`0x610A4-0x6114E`), which only changes the ROI inside an already-fixed raster. The raster
itself is decided here. To change output resolution you must change these immediates.

### 3. Output crop (ROI) — `0x610A4-0x6114E`
Selects an `(x,y,w,h)` window in the raster space. Changing it crops the frame but does
**not** change the encoded dimensions. (Disproven on camera — see [TESTING.md](TESTING.md).)

### 4. Bitrate — `0x63900-0x63D00`
72 `LDI:32` bitrate immediates. Patch **id 24** sets all to 64,000,000 (Class A).

> **Correction 2026-12-26:** these are instruction immediates (Class B), not Class A.

### 5. Encoder / audio
H.264 video; audio is uncompressed PCM (no audio bitrate constants to change).

---

## ROOT CAUSE: the window is set in TWO independent paths

This is why id 22 and id 27 both produced **no field-of-view change**.

| path | selector | case bodies | destination | covers |
|---|---|---|---|---|
| **1** | `0x320EF8` | `0x1DB158`-`0x1DB1D0` | hw `0x68006254` | capture / record (16:9 cases 4,5,7,8) |
| **2** | `0x2962E0` | `0x18E7C4`-`0x18E816` | DSP block `0x99675D00` (buf `0x995DFD00`, size `0x96000`) | **Live View preview** |

Both use the same 9-case selector (`DAT_680065CC`), and both map cases
0,1,2,3,6 -> 3:2 (height 4000) and 4,5,7,8 -> 16:9 (height 3384), with width 6016
hardcoded (path 1 in each case body; path 2 once at `0x18E816`, shared by all cases).

- **id 22** patched path 1's 16:9 cases only -> video capture, not preview.
- **Live View is 3:2**, so it uses path 2's 3:2 cases (height 4000) -> id 22 could not
  move LV at all. That is exactly the observed result.
- **id 27** targeted a third, unrelated zoom switch (`0x1FC044`).

**id 29** retargets path 2 to 1:1 (width `0x18E816` 6016->1920; 3:2 heights
4000->1280; 16:9 heights 3384->1080). Combined with id 22 (path 1) this covers both.

⚠️ **Stills check required:** if NEFs shrink after flashing, path 2's 3:2 cases are
shared with the still-capture path and id 29 must be reverted.

## Where the video window is actually set — status

**Disproved:** `FUN_5019b142` / jump table `0x320EF8` is *not* the video readout. Id 22
patched every 16:9 case (4/5/7/8) and the camera confirmed ABSOLUTE is flashed (stock menu
labels `720`/`424`, plus 64 Mbps in `DSC_1497`) — yet the field of view did not change at
all. Since each case body writes hw reg `0x68006254` directly, a running case *would*
have changed the window. Therefore video configures its window elsewhere.

**Window validator `0x14C1FA`** (callers `0x14BEFA`, `0x14C0AA`): a chain of
`CMP (w,h)` that returns 0 if `(w,h)` is one of exactly **six legal windows**, else 1:

| aspect | windows (w × h) | zoom |
|---|---|---|
| 3:2 | 6016×4000, 4512×3000, 3008×2000 | 1.0, 0.75, 0.5 |
| 16:9 | 6016×3384, 4512×2538, 3008×1692 | 1.0, 0.75, 0.5 |

The window is a **parameter** — the caller chooses it and this only validates. Changing the
validator does not set the window.

**Lookup table `0x28A054`** (12-byte records, `0x28A000` for the 8-byte variant, found via
`0x141FA6`): keyed by packed `(w<<16)|h` → payload `[id, aspect_flag, val, 0]` where
`aspect_flag` is 0 for 3:2 and 1 for 16:9. So it maps a window to a format descriptor.

**Key constraint for true 1:1:** the tightest legal 16:9 window is **3008×1692**, which is
still a 1.58× downsample to 1920×1080. There is **no 1920×1080 window** anywhere — so 1:1
cannot be reached by selecting a zoom level. It requires changing a window *value* (and the
caller that supplies it), not just picking a different case.

**Next step (now precise):** the window comes from a config struct — at `0x14BEF4`
and `0x14C0A4` the callers do `w = LDUH *(R8+0x38)`, `h = LDUH *(R8+0x3A)`, then call
`is_valid_window`. So `object+0x38/0x3A` is the true video window source.

A true 1:1 therefore needs **two coordinated Class-B changes**:
1. make `*(R8+0x38)/(*(R8+0x3A))` = `1920×1080` (find who writes that struct field);
2. let `1920×1080` pass `is_valid_window` — e.g. repurpose one CMP pair in the
   whitelist at `0x14C212`–`0x14C31A` (change `3008,1692` → `1920,1080`).

Changing only one of the two fails: a non-whitelisted window is rejected by the
validator, and a whitelisted-but-unchanged field keeps the old size. The second setter
block at `0x17C46A`–`0x17C57C` is the other place these dimensions are assembled.

**16:9 zoom ladder at `0x2906E8`** (6 copies, `0x790` apart). Each record is a run of
`(w, h, 16, 0)` quads — progressively tighter crops:

```
2560×1440  3200×1800  3840×2160  4480×2520  5120×2880  5760×3240  6016×3384
480×480    720×720    960×960
```

The tightest 16:9 step is 2560×1440 — there is **no 1920×1080 step**, which is why a 1:1
option doesn't exist natively. The square runs (480²/720²/960²) look like a 1:1 aspect
ladder. If this is the movie zoom table, adding/changing a step to 1920×1080 is a pure
data change.

**Mode table at `0x28A052`** (6 records, `0x24` apart, u16 fields):
`{0, w, h, idx, flag, 256/0, 0, 4512, 3000|2538}` — pairs like `6016×4000` +
`4512×3000` (3:2) and `6016×3384` + `4512×2538` (16:9), with an index 0–3.

---

## Custom rasters — what it takes

Goal: 1080×1080 (square) and 1920×804 (2.39:1) as selectable output sizes.

Because only 4 modes exist and the bound check `CMP #4` is code, **a mode must be
redefined, not added**. Natural plan: repurpose mode 2 (the 640×424 slot) → 1080×1080,
and mode 1 (the 720p slot) → 1920×804.

| target | change in mode case | Y bytes needed | current buffer | fits? |
|---|---|---|---|---|
| 1080×1080 in mode 2 | `R10,R9,R8` → 1080/1080/1080 | 1,166,400 | `0x4B000` (307,200) | **no — enlarge** |
| 1920×804 in mode 1 | `R10,R9,R8` → 1920/1920/804 | 1,543,680 | `0xE1000` (921,600) | **no — enlarge** |

Everything above is a Class B immediate change — **no control flow**. The only real
constraint is **buffer RAM**: the buffers come from fixed pools of 9 slots each (see below),
so enlarging a slot's stride/size must stay within its pool.

### Frame-buffer pools (boot carve at `0x2DDCE` / `0x2E466`)
All pool sizes and slot counts are `LDI` immediates; because pools are
`prev_base + prev_size`, shrinking one pulls the rest down — also data-only.

| pool ptr | size | contents |
|---|---|---|
| `0x9D2902E8` | `0x1AE5000` (27.1 MB) | 9 × `0x2FD000` NV12 1920×1088×1.5 (video frame buffers) |
| `0x9D290130` | `0x19E6000` (27.0 MB) | 9 × `0x1FE000` (1080p Y), 9 × `0xE1000` (720p), 9 × `0x4B000` (VGA) |
| `0x9D29020C` | `0xCF3000` | 9 × `0xFF000` / 9 × `0x73000` / 9 × `0x25800` sets |
| `0x9D29038C` | `0x200000` | raster scratch |

Two static bump allocators (`0x2E338`, `0x2E96A`); no dynamic malloc in block1.

**Hard walls (not data):** the `CMP #4` mode bound (code) and the per-region size asserts
(≤ 64 MB; region D has only ~3.3 MB headroom). Everything else in the geometry is an
immediate.

### Reclaimable ROM/RAM dead weight
| range | size | note |
|---|---|---|
| `0x76E656-0x9A6BC8` | 2.27 MB | localized help text (~97 KB/language) |
| `0x6DE892-0x76E64E` | 586 KB | font metrics + per-language menu strings |
| `0xA00D6C-0xA5D81E` | 372 KB | only 7 refs — dead-weight candidate |
| `0x65C666-0x694410` | 229 KB | only 2 refs — dead-weight candidate |

Dropping a language would free ~3.2 MB but touches language-select logic unless the list
is a pure data table (unverified).

---

## Status

| Mechanism | Verified | Safe (Class A/B) | Works on camera |
|---|---|---|---|
| Sensor window → 1:1 (ids 22/29 bundle tested) | static edits verified | byte-safe, but path effect unknown | **no observed FOV change** |
| Raster geometry immediates (`0x6D6EC+`) | yes | yes | **not yet tested** |
| Output crop ROI (ids 13-20) | yes | yes | **disproven** (doesn't change raster) |
| Bitrate constants (id 24) | yes | yes | **yes** (61-63 Mbps) |
| Frame-buffer pool sizes | yes | yes | not tested |

## Implementation completeness: 60 window setters, not 18

A full scan for window-dimension setters (value loaded then stored) finds **60 sites**.
The earlier patches covered only 18. The two real gaps:

- **function `0x1C3B02`** (jump table `0x30C230`) returns a `(w,h)` window from 6 cases
  (4x 6016x4000, 2x 6016x3384). It is reached **indirectly** (no direct callers), which
  is why it was missed. Output goes to the caller buffer at `R14-4`/`R14-2`.
- the zoom switch `0x1FC044`'s **3:2** cases.

Other window-value sites are pan/clamp bounds (`0x3DB454` clamps to 6016/4000) or
unrelated constants. With ids 22/29/30/31 all identified setters are covered.


## 2026-12-24 session: the window is a SETTINGS value (lossless model applies)

Comprehensive RE result. The record window is **not** any ROM-shaped constant
(attempts 41-44 ruled out every one). It is a **settings/EEPROM value**, exactly
like the NEF lossless flag at 0x9D264599.

### Proof chain
- Settings-item map at 0x356680: (key, ptr, len) records whose ptrs are
  contiguous fragments of the settings block at 0x9D264xxx. The lossless flag
  region 0x9D264585..0x9D2645A0 sits inside the same block (key-5 fragment ends
  at 0x9D264585). Walkers 0x20A482/0x20A518 sync template <-> settings
  (0x26C1A0 = memcpy(dst=R4, src=R5)).
- Window pair semantics corrected: the pair is **(w,h) adjacent halfwords**,
  not (w,w2)+(h,h2). Evidence: 0x04495C computes (w<<8)/h from
  obj+0xBB6/0xBB8 - an aspect ratio. So template+0x46/+0x48 = (w,h) of window 0
  and +0x4E/+0x50 = (w,h) of window 1.

### Full chain (instruction-level)
settings/template +0x46/+0x48 (w,h)
  -> RAM window table 0x9D24ABC8  (writer A: handler 0x209306, template fields)
                                  (writer B: 0x1892DC in encoder-init 0x189258,
                                             from session+0xBC6/0xBC8 = same pair)
  -> obj+0xBB6/0xBB8  (0x185C60, slot = (mode&7)*0x32 or cached +0x8C0)
  -> obj+0x14/+0x16   (0x04495C/0x044C48 scale config; selector obj+0xEC hi-nibble)
  -> 0x17910C -> FUN_501398fc -> INT #0x40  (kernel ISP call; descriptor holds w,h)

### Output-size fields (the forcing target)
0x187478-0x1874A6 writes the output struct for 1080p (R10=0):
  session+0x28=1920 +0x2A=960 +0x2C=1920 +0x2E=1080 +0x30=960 +0x32=1080
(0x1874C2 variant: 1280 at +0x2E/+0x32 for the 720p-ish quality.)

### Why attempts 41-43 broke playback (now explained)
They changed DISPLAY-path window copies while the live settings window stayed
(6016,3384). The 0x28A054 sensor-mode table is keyed by (w<<16|h); a key miss
zeroes the sensor config -> broken playback. Attempt 44 changed the 0x28A078
key to (1920,1080) while the live window stayed (6016,3384) -> same miss.

### Correct 1:1 design (patch 45 plan) - lossless model, force CONSUMERS
1. Encoder-init 0x1892D8 LDI:20 #0x00BC6 -> #0x0002C and 0x1892E8 #0x00BC8 ->
   #0x0002E: window table slot gets (1920,1080) at record start.
2. Handler 0x209340/0x209344 (+0x48/+0x50 siblings): retarget field offsets to
   template offsets holding (1920,1080) - pending template layout check.
3. Whitelist 0x14C1FA: retarget one DUPLICATE LDI:20 pair (e.g. 0x14C26A/0x14C272)
   to (1920,1080) - adds acceptance without removing any stock window.
4. Sensor-mode table 0x28A078 key -> (1920,1080): lookup stays consistent with
   the forced window (keeps the same sensor config params).

All changes are Class-B value immediates (LDI data), same class as patch 40's
18 changes. No opcode, register, compare or boot bytes.

### Open items before any flash
- Verify the template's own output-size offsets (for step 2).
- Emulator proof: run the chain on the patched image and show 1920x1080 in the
  INT #0x40 descriptor (the hardware boundary) - the standard from the
  lossless investigation.


## Emulator proof (ChainProof harness) - 2026-12-24

tools/fr-harness/ChainProof.java runs the real firmware code on the decoded image.

**Part A (the forcing proof)** - runs the video-encoder window-table write
(0x1892D4-0x189326) with a crafted session object (session+0xBC6/0xBC8 =
(6016,3384), session+0x2C/+0x2E = (1920,1080)):

    stock b830104a.bin     -> window table slot0: w=6016 h=3384
    patched b830104a-p45   -> window table slot0: w=1920 h=1080

Patch 45's retarget is proven: the live window table receives (1920,1080).

**Part B (the hardware boundary)** - runs the ISP wrapper 0x17910C ->
FUN_501398fc and stops just before INT #0x40 (the emulator cannot execute INT;
INT-issuing callees 0x1A087E/0x1A1060 are stubbed). Descriptor halfwords at
R14-0x54..-0x44:

    1920 1920 1080 | 0 6016 3384
    objA+0x10/0x14/0x16   objB+0x10/0x14/0x16
    (session+0x28/2C/2E)  (session+0x44/48/4A)

Empirically confirmed mapping:
- descriptor -0x54/-0x52/-0x50 = objA window = session+0x28/+0x2C/+0x2E = the
  output/encode struct (0x187478 writes 1920/1920/1080 for 1080p).
- descriptor -0x48/-0x46/-0x44 = objB window = session+0x44/+0x48/+0x4A = the
  sensor readout rect (0, 6016, 3384).

### The remaining link (open)
The readout rect (session+0x44/+0x48/+0x4A) is filled by the geometry chain
0x05B1FE -> 0x577EC -> 0x103144/0x1035D2 (0x05B29A stores +0x14/+0x16), keyed
by mode-record objects reached via the RAM pointer table 0x9D3138C4
(index = *( *(view+8)+0x10 )+4 & 0xFFFF1FFF). Whether the window-table value
(patch 45) feeds those key objects is not yet closed.

### Decision
Patch 45 alone is SAFE (it changes neither the settings value, the 0x28A054
lookup keys, nor any display path -> playback cannot break from key-miss) and
is proven to change the live window table. Whether that alone moves the FOV
depends on the open link. The complete 1:1 patch must force the readout rect
to (0/2048, 1920, 1080) as well. Next: identify the geometry key-object source
and force it (or retarget 0x17910C's objB reads), then rerun ChainProof until
the descriptor's readout side shows 1920x1080 - then flash.


## The sensor readout chain (2026-12-25 night hunt) - complete mechanism

THE FOV IS THE SENSOR READOUT WINDOW, programmed through this chain:

  mode classify (0x1C5D08) -> mode records at 0x9D9E585C (RAM, stride 0x16: (w,h) at +0/+2)
    -> 0x1C5D28: writes the ISP hardware registers 0x40050100/02  = THE READOUT WINDOW
    -> the sensor/ISP reads that window = the recorded FOV

Supporting layers mapped:
- syscall dispatch table at 0x30B11C (BE pointers):
    cmd 0x1A (ISP window)  -> 0x1BD7CA
    cmd 0x33 (scaler/crop) -> 0x1BD974
    cmd 0xCB/0xE5/0xEB     -> 0x1BFD6A (mutex/sync family)
- cmd 0x1A handler (0x1BD7CA) passes the descriptor's window (obj+0x60/+0x80) to
  0x1C5DB8, which writes the ISP registers 0x40050050-0x5A from the 0x9D9E589E
  records (stride 0x18) - the second register group.
- 0x1C4E20 writes the object fields from the 0x9D9E57C2 records (stride 0x0E) - third group.
- The mode records are RAM (runtime-built; the boot constructor slot 0x301138 is
  NULL in the ROM image). Their fill is the only remaining unknown.

WHY ATTEMPTS 41-47 FAILED: every one changed software-side window values (the
display tables, the size ladders, the window table, the wrapper's args) - none
of which program the ISP registers 0x40050100/02. The video readout is binned
(user-visible binning artefacts + moire), and the window registers live in the
mode records - the runtime-built 0x9D9E585C family.

> **Correction 2026-12-26:** this explanation is **not proven** (the registers it names are HDMI output), and "binned" readout is not shown.

THE FORCING POINT (attempt 8 design):
  0x1C5D28: LDI:32 #0x9D9E585C,R1  ->  #0x9D24ABC8 (the window table)
  Combined with patch 45 (the encoder-init forces the table to (1920,1080) at
  record start), the ISP window registers 0x40050100/02 would receive
  (1920,1080) = the physical 1:1 readout. Caveat: the record read uses
  idx*0x16; the video mode's idx must be 0 for the table's +0/+2 to land.
  1 Class-B pointer immediate; display paths untouched.


## Attempt 8 emulator proof (2026-12-25 night) - THE HARDWARE REGISTERS

> **Outcome: failed on camera, no FOV change.** Mode K seeds both the record and the table by
> hand, so the numbers below show a copy, not what recording does.

ChainProof mode K runs the real record-read + register-write code (0x1C5D22):

    stock:  readout-window registers 0x40050100/02 = 6016 x 3384
    p50:    readout-window registers 0x40050100/02 = 1920 x 1080   <- the physical 1:1

The patched instruction sends (1920,1080) to the ISP readout-window registers -
the hardware registers that determine the FOV. This is the first attempt to
reach them: attempts 41-47 changed software-side window values, which is why
the FOV never moved once.

Build ONEONONE8 (ids 8,24,40,45,50) md5 0179de1a: patch 45 forces the window
table to (1920,1080) at record start (emulator-proven); patch 50 retargets the
window-register read: the stride 0x16 -> 0 (all modes read record 0) and the
record base 0x9D9E585C -> 0x9D24ABC8 (the forced table).

OPEN RISK (the scope): the window-register writer (0x1C5CD0) is shared - the
classify (0x1C5D08) maps the mode to records 0/1/2 (the video = record 0
(6016,3384), the stills = record 1 (6016,4000)). With the stride forced to 0,
ALL modes read record 0 = (1920,1080): the video crops (the goal) but the
STILLS would also crop to 1920x1080 (the NEF would shrink). TEST ORDER:
1) the video FOV (the goal), 2) the stills' NEF size (if the NEF is 1920x1080,
the scope fix is needed: revert the stride patch and keep the base retarget
only if the video's mode idx is 0), 3) the playback (the bitrate issue is
separate and known).

TEST PROCEDURE: flash -> screen check -> record 20-30s -> play back ->
take a still -> check the NEF size -> card back.

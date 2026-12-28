# AE / AWB algorithm — decision math (D3200, firmware b830104a)

*Written 2026-12-26 from the complete disassembly `d3200-b1-full.asm` (mem =
file offset + 0x40000, image 0x40000–0xCBFFFD) and the decoded image
`b830104a.bin`. Supersedes the AE/AWB sections of `AE-AWB-MAP.md` where they
conflict.*

**Evidence marks** (per project rules): `[code]` = read instruction-by-instruction
in the disassembly this session; `[camera]` = only from a real camera test quoted
from the docs; `[unknown]` = not determined; `[guess]` = labelled as such.
Nothing that is only `[emulator]` or `[inference]` is upgraded.

## 0. Retractions (claims this file replaces)

These older claims are **wrong** and must not be used:

| Old claim | Correction |
|---|---|
| `0x4000C020–0x4000C028` = WB / white-balance gains ("ISP param bank") | `0x4000C020–0x4000C028` = **exposure metering grid geometry** (first row, first column, block height, block width, block count), loaded from the 30-byte records at `0x310306` [code + premise]. WB gains do **not** live here. |
| Records at `0x310432` / `0x3104E6` / `0x3102E8` = "per-mode ISP parameter sets" | Same record layout (grid geometry), selected per capture mode [code]. |
| `0x129762–0x1299F4` = sensor driver | RAW-capture / `0x6F00xxxx` driver [premise]. |
| `LDATA00–23` printed by `0x1CCA5E` = live 24-cell metering grid | The dumper copies those values **out of ROM** `0x3149F4` (and `0x314918`); they are static tables, not live metering output [code]. Their meaning is `[unknown]`. |
| `0x282000–0x287000` / `0x2815A8` = "AE programs / AE ladder" without qualification | Sensor programming is serial-port based; per premise the relevant tables are `0x320ED0` (capture mode → readout state) and `0x281330` (state → register code). I did not re-verify `0x2815A8` this pass: **[unknown]** status. |

Also, per the corrected foundations: a constant inside `0x40000–0xCBFFFD` is a
code/data address or a size (e.g. `0x04000000` = 64 MB, `0x00600000` = 6 MB),
not a hardware register. Hardware register claims in this file are only those
the premises establish (`0x4000C020` grid, `0x4000D800` grid output).

---

## 1. Exposure measurement surface (what the AE sees)

| Address | What is read there | Evidence |
|---|---|---|
| `0x4000C020`, `+2`, `+4`, `+6`, `+8` | grid first row, first column, block height, block width, block count | [code] writer `0x1289D0–0x1289FE` (also mirrored to AE context `+0x4FA0…+0x4FA8`), [camera] grid counts the incoming sensor row (PROBE9) |
| `0x4000C050…0x4000C06A` | remaining halves of the same 30-byte record (`+0x0A…+0x14`) | [code] writer `0x1DB902–0x1DB95A` |
| `0x4000D800` + `0x68`/`0x6C`/`0x7C`/`0x80`/`0x84` | frame-record pointers written by `0x1DB81A–0x1DB85C` (grid output destination) | [code] |
| source records | ROM `0x310306`, stride `0x1E` per capture mode: `+0` row, `+2` col, `+4` blkH, `+6` blkW, `+8` blocks, `+0xA/+0xC` = 0, `+0xE/+0x10` = blkH/blkW again (dumped values e.g. row=21 col=47 blkH=60 blkW=80 blocks=5656; row=71 col=13 blkH=124 blkW=188 blocks=8224) | [code] |
| LV-path variant | `0x3102E8` (row=1, col=15, blkH=4, blkW=124, blocks=4120) written to `0x4000C020…28` by `0x1D8F16` | [code] |
| `0x310432`, `0x3104E6` | further rows of the same table (record +10, +14…) — used by the branch at `0x128964` / `0x1289C6` | [code] |

This is a **side measurement**: the picture does not pass through `0x4000C020`.
The loop is: grid measures blocks → `0x4000D800` writes them to the frame record
→ interrupt `0x129A78` / task `0x127B9C` → LVAE (below). Which hardware
ultimately produces the block numbers and over which window is **[unknown]**
(the `0x6F00xxxx` region that LVAE reads is the RAW-capture driver's data
[premise], not proven to be the metering source).

---

## 2. LVAE — the AE decision module

Per premise and confirmed in the disassembly: LVAE = `0x1CC71E–0x1D3598`,
working area `0x1CC000–0x1D4000`, state block `0x68006060–0x680060A8`.

### 2.1 Brightness path (SRAM state)

| Address | Size | Role | Evidence |
|---|---|---|---|
| `0x68006074`, `0x68006078`, `0x68006080` | s16 ×3 | three zone brightness values (written at `0x1CE314`, `0x1CE99C`/`0x1CEC24`, read at `0x1CD8B0`, `0x1CDA16`, `0x1CF78A`) | [code] |
| `0x68006070` | s16 | fourth brightness / limit (read `0x1CD82E`, `0x1CF8DC`…) | [code] |
| `0x68006084`, `0x68006088`, `0x6800608C` | u32 ×3 | three candidate target values ("ramp" outputs of `0x1CC80A`) | [code] |
| `0x68006064` | s16 | **selected Bv-style result** (units: 1/60 of the ramp unit; see below) | [code] |
| `0x68006062`, `0x68006066`, `0x68006072`, `0x6800607A…7E` | s16 | intermediates / copies | [code] |
| `0x680060B8` | u32 | compared against `0x6800607E` in `0x1D26EE–0x1D270C` | [code] |
| `0x68006044` | u32 | shutter command value (name per premise; filled along `0x1D263E` → `0x1D7D1E`/`0x1D9D54` chain) | premise + [code] for the call sites |
| `0x68006030` | u32 | gain/ISO command value (name per premise) | premise |
| `0x68006012` | u8 | readout/mode byte (`& 0x0F` compared to 1 in the AE paths); produced by `0x1DAC52` from table `0x320ED0` | [code] for the AE reads, premise for the producer |
| `0x680065DC…0x680065E2`, `0x680065F3`, `0x680065F4`, `0x68006608`, `0x68006613` | u16/u8 | LVAE working state (indices, table selectors) | [code] |

### 2.2 Zone combination — `0x1CF4BA` (the weighted average)

Called from `0x1CE304` as `f(in0..in3, out_ptr)` with the four already
clamped zone values in R4–R7 (each clamped to byte limits at params-struct
`+4…+7` and halfword limits `+0x0A/+0x0E` just before, at `0x1CE284–0x1CE2F6`);
returns the combined value in R4 (stored to `0x68006074`) plus two more outputs
(stored to `0x68005F88/5F8A/5F8C`). [code]

Math visible inside (`0x1CF4BA–0x1CF5C0`):

- ROM table `0x3148F0` (8 rows × 2 u16; e.g. row0 = 80, 60; row1 = 52, 48;
  row2 = 84, 88) indexed by `LDUB(0x680065F3)` — a per-mode coefficient pair.
- ROM table `0x3148C8` (8 u32: `0x00F800D8`, `0x00A40090`, `0x00FC0088`, …).
- Products via `MULU` + unsigned division (`0x26BB6A` = 32-step `DIV0U/DIV1`
  unsigned divide), i.e. a **normalised weighted sum** of the zone values:
  `result = (w0*v0 + w1*v1 + …) / scale` with the scale also from the tables.
- One branch is chosen by a bitfield of the params struct (`LDUB(+0x52)`
  shifted `LSL2 #10 / LSR2 #13` compared to 1), selecting two different
  multiply orders (the `0x1CF4E0` and `0x1CF52C` paths).
- A second loop (`0x1CF576–0x1CF618`) walks an array through the params
  struct pointer at `+0x60`, doing `MULU weight, value` + divide per entry and
  accumulating — the per-block weighting over the measured blocks.

**Which physical window/hardware produced these numbers: [unknown]** (see §0).
The exact numeric formula (weights = the `0x3148F0` pair? which entry) is
**[inference]** — the division helpers are identified, the operand meanings
are not.

### 2.3 Convergence ramps — `0x1CC80A` (the AE decision function)

`0x1CC80A(new_value, prev_value, outA*, outB*, outC*)` [code]. This is the
function that turns the metered brightness into the three candidate targets
that the state machine selects from. Everything below is read from
`0x1CC80A–0x1CC93C`:

```
delta = new - prev                                    ; 0x1CC82E

; --- fast path (no smoothing): all three outputs = new
outA = outB = outC = new                               ; 0x1CC928–0x1CC934

; --- smoothing path (gated by (0x68006012 & 0x0F)==1,
;     or 0x23F1C2()==1 with ucLVMode ∈ {3,4}, see 0x1CC830–0x1CC85A):
if (0x68006012 & 0x0F) == 1:
    delta = delta / 3                                 ; 0x26B6A4(delta, 3), 0x1CC842
else if 0x23F1C2() == 1:
    k = 0.0845…   ; double 0x3FB5532617C1BDA5, 0x1CC866
    ; or k = 0.1705… ; double 0x3FC5532617C1BDA5, 0x1CC8B6
    ;   (0x1CC866/0x1CC8B6; 0x26B8A4 int→double, 0x26B97E double mul,
    ;    0x26B790 double→int)
    ; then scaled by LUT 0x314348[mode] (float32: 1.0, 0.96, 0.8, 1.44, 1.2)
    ;    index = 0x1D329A() → 0..4, 0x1CC87E–0x1CC8A2
    delta = (int)(k * (double)delta * LUT[mode])

outA = prev + delta/3                                  ; 0x1CC8F8–0x1CC8F8
outC = prev + 2*delta/3                                ; 0x1CC904–0x1CC91E
outB = prev + delta                                    ; 0x1CC920–0x1CC926
```

`0x26B6A4` is **signed division** (`DIV0S` + 32×`DIV1` + `DIV2/DIV3/DIV4S`,
returns `MDL`), not a shift — so `/3` above is exact integer division [code].
The "fast" path and the "slow" paths therefore give three **convergence
speeds** (1/3, 2/3, 1 of the error per iteration), not three metering modes.

### 2.4 Selection among the three candidates

`0x1CDAF8–0x1CDE66` [code]:

```
if (0x68006012 & 0x0F) != 1 and 0x23F1C2() == 1 and ucLVMode ∈ {3,4}:
    if 0x9D320E69 == 1: pick 0x68006088 (outB)          ; 0x1CDB28
    elif 0x9D320E69 == 2: pick 0x6800608C (outC)        ; 0x1CDB9E
    else:               pick 0x68006084 (outA)
else:
    pick 0x68006084 (outA)                              ; 0x1CDBE4
```

`ucLVMode` comes from the call at `0x41D34E` (0 = LV(VGA), 1 = VGA(LV),
2 = LV, 3 = 1080, 4 = 720) [code]. `0x9D320E69` is a settings byte written by
this same module (`0x9D320E68` family at `0x1CCD20–0x1CCD3C`) [code].

The picked word is then divided by `0x3C` (60) — `0x26B6A4(value, 0x3C)` — and
stored as the s16 **`0x68006064`** [code]. Its companion `0x68006066` is
filled by `value/12` (`0x1CD910`). A `×60` scaling appears in the other
direction at `0x1CDAA4` (`0x68005E90 = 0x68006064 * 60 / 4`), so `0x68006064`
is in 1/60 units of the ramp unit and the ramp unit itself is 1/4 of the
`0x6800608x` word unit (`LSL #2` / `ASR #2` pairs at `0x1CD870`, `0x1CDAA0`) —
exact APEX quantisation is **[inference]**.

### 2.5 Smoothing / filtering around the decision

| Function | Math | Evidence |
|---|---|---|
| `0x1CC940` | 4-frame moving average: counter `0x9D29624C` (0..3), states `0x9D296250`/`0x9D296254`; `out = ((4-n)*old + n*cur + approx/4)`, snap (`replace`) if `abs(cur-old) >= 4` | [code] |
| `0x1CD82E–0x1CD938` | `0x68006064` → `0x680060A4/0xA6/0xA8/0xAA` with `×4` and `/4` moves (fixed-point bookkeeping) | [code] |
| `0x1D26EE–0x1D270C` | `if ((0x680060B8 + (0x680060B8>>15)) >> 2) == 0x6800607E: skip` (a `/4` approximation test) | [code] |

### 2.6 What becomes the printed Bv/Tv/Av/Sv

- `0x1D263E` (called from `0x1D7D1E` and `0x1D9D54`) is the routine the
  premises name as writing **`0x68006044` (shutter)** and **`0x68006030`
  (gain)**. I verified its gating logic (`0x9D26441E`, `0x6800600A` bitfield,
  `0x68006608`, `0x68006613`) and the 15-byte copy from `0x68006028` at its
  tail (`0x1D2752–`), but **not** the individual field stores: names are
  [premise], stores [unknown] this pass.
- The AE context object (obtained by `0x13A8FE`, an acquire helper on the
  `0x9D764EA0` / `0x9D76EEE4` / `0x9D746E3C` handle family) is filled from the
  `0x680060xx` state by `0x1D79E6–0x1D7B9A` [code]:
  - `0x68006024` (u32) → ctx`+0x4FCC` (4 bytes covering the **Tv** byte at
    `+0x4FCD`),
  - `0x9D29DBEC` (u32) → ctx`+0x4FD4` (4 bytes covering the **Sv pair**
    `+0x4FD4/+0x4FD6`),
  - `0x68005FC8` (u32) → ctx`+0x4FE0`,
  - `0x68006046` (u16) → ctx`+0x4FE4`, `0x68006064` (u16) → ctx`+0x4FE6`
    (the word the debug dumper labels `Bv[24LSB]`),
  - `0x68006622` (u16) → ctx`+0x4FEA`.
- `0x186D44` then publishes ctx → **`0x68005FD0`** [code]: `+0` = AF word
  (ctx`+0x4FDC`), `+4` = Bv s16 (ctx`+0x4FF6`), `+6` = Tv s8 (ctx`+0x4FCD`),
  `+7` = Ev s8 (ctx`+0x4FD0`), `+8` = Av s16 (ctx`+0x4FFA`), `+0xA` = s16
  (ctx`+0x4FD2`), `+0xC/+0xE` = Sv pair (ctx`+0x4FD4/6`).
- `0x3DA6A0` prints `Bv:%5d Tv:%2d Av:%3d Sv:%4d/%4d Ev:%d` from that block
  when EEPROM `0x9D26459D` bit 3 is set [code].

**Not found:** any writer of ctx`+0x4FF6` (Bv) or ctx`+0x4FFA` (Av) — an
exhaustive raw-byte scan of every `LDI:20 #0x4Fxx/0x50xx` immediate in the
image finds those two offsets only at the reader `0x186FFC/0x187016` [code].
So where Bv/Av are separated out of the packed word is **[unknown]**.

---

## 3. AWB — what exists and what is unknown

### 3.1 The only AWB-shaped machinery found: "TmpMatchTask"

| Item | Address | Evidence |
|---|---|---|
| Task strings `TmpMatchTask: Start` / `: End` | `0x2962CC` / `0x2962B8`, printed from `0x18E730` / `0x18E74E` by `0x197C28` | [code] |
| Task body | `0x18E72C` → calls `0x18E9EA` (main step), then `0x1A1F9E` with `0x995DFCD4` | [code] |
| Engine config block | `0x99675D00` (+4/+0xA/+0x10/+0x16 halfwords = window geometry, `0x18E892–0x18E8C6`), `0x99675D48`, `0x99675D5C`, `0x99675D64–0x99675D68` | [code] |
| Result block | `0x995DFC80`, `0x995DFC84`, `0x995DFC88`, `0x995DFCB8`, `0x995DFCD0`, `0x995DFCD4`, `0x995DFD00` | [code] |
| Mode dispatch | `0x18E7B0`: jump table `0x2962E0` (9 cases) selected by `LDUB(0x68006008+0x5C4)`; per case a window (`0x60×0x40` = 96×64, `0x50×0x40`, `0x60×0x36` = 96×54) and a stride (`0xFA0` = 4000 or `0xD38` = 3384) are loaded into R5/R9/R10 and stored into `0x99675D64/66/68` | [code] |
| Step function | `0x18EAAE` → `0x18D388`; `0x18EAC0` copies a result record (4 halfwords at `+4/+0xA/+0x10/+0x16`, 2 words at `+0x1C/+0x20`, 1 s16 at `+0x2C` ← src `+0x44`) | [code] |
| Core `0x18D228` | copies two 16-byte blocks from ROM `0x29624C` / `0x29623C`, sets `0x9D25B3F0` = `0x60/0x40/0x36/0x50` per mode, `0x9D25B3EC` = `0x18C382()`, then midpoint/box maths on four halfwords: `x = (a>>1) + b` and `x = (c>>1) + b` (`0x18D2F0–0x18D316`) | [code] |
| Debug YUV dump | `A:\%08d\TM%04d.YUV` (string `0x296275`) — "TM" = temp match frames | [code] |
| EXIF surface | `WB_` token builder `0x194080–0x1941C0`: copies a 5-char token (digits `0x30–0x39`, `K` terminator) from a source pointer into `0x9D26358C`, matching against 8-byte records at `0x9D31E95C`; preset label strings (`Fluores_0…6`, `SODIUM LAMP`…`MERCURY LAMP`, `Shade`, `Cloudy`, `Flash`, `Sunlight`, `Incandes`, `Auto`, `PRESET0…4`) live at `0x296814–0x2969BC` and are **labels only** | [code] |

### 3.2 AWB math — **[unknown]**

I did **not** find the function that computes white-balance gains from sensor
RGB data (no grey-world / white-patch accumulation, no RGB-gain division, no
Kelvin→gain table was positively identified). Specifically:

- The results in `0x995DFCxx` are consumed only inside `0x18E7xx–0x18F4xx`
  (non-zero tests at `0x18F476`, copies at `0x18EAC0`); **no consumer applies
  them to a gain register that I could find** [code].
- `0x4000C020` is the metering grid — it is **not** an AWB destination
  (retraction, §0).
- The "5-char token ending in K" is a colour-temperature string for EXIF; its
  numeric source (the Kelvin value the AWB estimates) was not traced.

So: **AWB function = [unknown]; AWB math = [unknown].** What is established is
the task shell (TmpMatchTask), its window/geometry configuration, its result
record shapes, and the EXIF label surface.

---

## 4. Tables (addresses + structure)

| Address | Structure | Meaning | Evidence |
|---|---|---|---|
| `0x310306` | 30-byte records, stride `0x1E`, per capture mode | grid geometry: `+0` first row, `+2` first col, `+4` blkH, `+6` blkW, `+8` blocks, `+0xA/+0xC` = 0, `+0xE/+0x10` = blkH/blkW again | [code] + premise |
| `0x3102E8`, `0x310432`, `0x3104E6` | same layout, further rows | LV / alternate-mode grid geometry | [code] |
| `0x314348` | 5 × float32: `1.0, 0.96, 0.8, 1.44, 1.2` | smoothing-scale LUT for `0x1CC80A`, indexed by `0x1D329A()` | [code] |
| `0x3148F0` | 8 rows × 2 u16 (`80/60`, `52/48`, `84/88`, `84/72`, `80/60`, `80/36`, `80/60`, `80/60`) | per-mode coefficient pair for `0x1CF4BA` | [code] |
| `0x3148C8` | 8 × u32 (`0x00F800D8`, `0x00A40090`, `0x00FC0088`, `0x00FC0070`, …) | second coefficient table for `0x1CF4BA` | [code] |
| `0x3149F4` | 6 rows × 24 u16, U-shaped (e.g. `385,321,…,1,1,…,384`; row5 alternates `1984/1328`) | read **only** by the debug dumper `0x1CCA5E` (row = `ctx+0x4FBA` index). Meaning [unknown] — not the live grid | [code] |
| `0x314918` | 6 rows × 22 u16, same shape (some rows have 18 entries + zeros) | same, second array in the dumper | [code] |
| `0x4A4F6C` | 10 rows × 2 u16 (`1279/1384`, `1204/1331` ×6, `1133/1279` ×3) | dumper lookup (stride 4) | [code] |
| `0x4A536C` | 10 rows × 4 u16: `0x7F,0x6F,0x5F,0x4F, 0x3F,0x2F,0x1F,0x0F, …` | bit-clear patterns, dumper | [code] |
| `0x48DBB4`, `0x48D5B4` | 10-word signed coefficient structs | dot-product coefficients in the dumper (`SzKz`/`theta`/`VigCalc` terms) | [code] |
| `0x320ED0` | capture mode → readout state | sensor programming chain input | premise |
| `0x281330` | readout state → register code | sensor programming chain | premise |
| `0x29623C`, `0x29624C` | 16-byte blocks | copied into the AWB core stack frame by `0x18D228` | [code] |
| `0x2962E0` | 9-entry jump table | TmpMatchTask mode dispatch | [code] |
| `0x296814–0x2969BC` | WB preset name strings | menu / EXIF labels only | [code] |

---

## 5. How user settings reach the math (partial)

| Setting surface | Reaches the math via | Evidence |
|---|---|---|
| Capture / readout mode | `0x1DAC52` (table `0x320ED0`) → `0x68006012`; LVAE tests `0x68006012 & 0x0F` (`== 1` selects the `/3` ramp) | premise + [code] for the tests |
| Ramp / convergence selection | settings byte `0x9D320E69` (`==1` → outB, `==2` → outC) at `0x1CDB1C` / `0x1CDB92` | [code] |
| Live-view mode | `ucLVMode` from `0x41D34E` (`3/4` = 1080/720 enable the ramps) at `0x1CC8F0` | [code] |
| Scene/mode byte | `0x68006608` (0..4) drives `0x1D329A` → LUT index for the smoothing scale | [code] |
| AWB mode | `LDUB(0x68006008+0x5C4)` selects one of 9 TmpMatch windows at `0x18E7B0` | [code] |
| P/S/A/M, metering mode (matrix/centre/spot), ISO | **[unknown]** — I did not trace `0x304D0C` descriptor ids to LVAE inputs this pass. Only indirect candidates: `0x9D26441E`, `0x6800600A` bitfield (`LSL2 #9/LSR2 #14`), `0x9D26459B` bits 2/4 | [unknown] |
| Exposure mode dispatch (`0x68006008` flags) | state machine `0x186D44` polls bits 2/8 of `0x68006008` and the `0x4FCA` byte to decide publish/lock behaviour — it does **not** contain the APEX math | [code] |

---

## 6. Ranked remaining unknowns

1. **The input hardware/window of LVAE.** LVAE reads `0x6F0007C0–0x6F000B70`
   (max-of-three groups at `0x1D4A98–0x1D4B1A`) and the `0x6800607x` zone
   values, but which device produces those numbers and over which window is
   **[unknown]** (premise: `0x6F00xxxx` is the RAW-capture driver region; do
   not assume it is the metering sensor). The face-position input mentioned in
   the premises was not located in code this pass.
2. **AWB gain computation and application.** TmpMatchTask exists
   (`0x18E72C`, `0x18D228`), but the RGB→gain math and the register/RAM the
   gains are written to are **[unknown]**. The Kelvin value behind the EXIF
   `WB_nnnnK` token is likewise untraced.
3. **Writers of ctx `+0x4FF6` (Bv) and `+0x4FFA` (Av).** No `LDI:20` writer
   exists in the image; they must be filled through a computed offset or a
   block copy that I could not pin down. Until then the Bv/Av bit-slice
   interpretation of `0x68006044/0x68006046/0x68006064` is **[inference]**.
4. **Exact APEX quantisation of the ramp unit.** The `/60`, `/12`, `×4`, `×60`
   and `×3` scalings are proven; whether `0x68006064` is Bv in 1/60 EV, 1/4 EV
   steps or a proprietary unit is **[inference]**.
5. **Meaning of the dumper LUTs** `0x3149F4` / `0x314918` / `0x4A4F6C` /
   `0x4A536C` and the coefficient structs `0x48DBB4` / `0x48D5B4`
   (the `SzKz`, `VigCalc(12/18)`, `theta(12/18)` terms printed by
   `0x1CCA5E`). Likely lens/shading geometry, **[unknown]**.
6. **P/S/A/M, metering-mode and ISO plumbing** into the LVAE numbers; the
   descriptor table at `0x304D0C` was not decoded this pass.
7. **`0x1CF4BA` operand semantics** (which zone goes with which weight; what
   the `+0x52` bitfield selects; what the `+0x60` pointer array contains).
8. **`0x2815A8` "AE ladder"** (from the old map) — not re-verified against the
   corrected serial-port sensor programming chain (`0x19F326`/`0x19F498`/
   `0x19F3E0`, ports `0x80`/`0x70`): **[unknown]** whether it is a sensor
   table at all.

---

## 7. Method notes

- All addresses are ROM mem addresses (file offset + `0x40000`).
- The disassembler in `d3200-b1-full.asm` prints `CALL:D` as 2 bytes but
  advances 4: the 2 hidden bytes are the delay-slot instruction. Reads that
  depend on a "value in R4 at a call" must include those hidden bytes; some
  listings in the file are therefore misleading at call boundaries.
- `0x26BB6A` = unsigned 32-bit divide (`DIV0U`/32×`DIV1`), `0x26B6A4` =
  **signed** divide (`DIV0S`/32×`DIV1`/`DIV2`/`DIV3`/`DIV4S`), `0x26BC82` =
  unsigned modulo-style sibling. Several "approximate /4" idioms
  (`ASR #1; LSR2 #14; ADD; ASR #2`) appear as rounding adjustments around
  these divides.
- Ghidra's decompilation (`ghidra/b830104a.c`) is misaligned in the
  `0x1CCxxx` region (functions split wrongly, `halt_baddata`); the raw
  disassembly was used instead.

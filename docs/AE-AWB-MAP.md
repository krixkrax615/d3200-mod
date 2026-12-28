# AE / AF / AWB map — Nikon D3200 firmware 1.04 (imaging core 0x100000–0x19FFFF)

*Written 2026-12-26 from the complete disassembly `d3200-b1-full.asm` (49.8 MB,
100% of code) and the decoded image `b830104a.bin` (mem address = file offset +
0x40000). Evidence marks: **[D]** = traced instruction-by-instruction in the
disassembly, **[T]** = table/structure decoded from ROM bytes, **[I]** =
inferred from structure but not yet traced end-to-end, **[?]** = unknown.*

This document covers the auto-exposure (AE), auto-focus (AF) and auto-white-balance
(AWB) machinery as it lives in code region `0x100000–0x19FFFF` (~2,175 traced
function prologues in this range; the parent map `FIRMWARE-FULL-MAP.md` counted
~4,080 with looser prologue variants), plus the immediately adjacent code
(`0x1A0000–0x1DFFFF`, `0x3DAxxx`) that reads and prints the AE/AF results.

Nothing in this document proposes code patches. The only patchable surfaces
identified are data tables and settings bytes (Class A) and 32-bit immediates
(Class B), per the project patch model.

---

## 0. Executive summary

1. **Exposure is computed in APEX fields.** A result block in on-chip shared
   SRAM at **`0x68005FD0`** holds Bv / Tv / Av / Sv / Ev as packed fields
   (`Bv[24LSB]`, `Av[6LSB]`, `Tv[6LSB]`, `Sv[12LSB]` per the debug dumper's own
   field names). The debug print `Bv:%5d Tv:%2d Av:%3d Sv:%4d/%4d Ev:%d` at
   `0x3DA756` reads this block. **[D]**
2. **Metering is a 24-cell luminance grid.** The AE debug dumper prints
   `LDATA00`–`LDATA23` (a 2-D `[v][h]` luminance array, 24 halfwords) plus
   position tables `AEAreaPositionY[v]` / `AEAreaPositionX[h]`, vignetting
   terms `VigCalc(12/18)`, `theta(12/18)`, and `LUT2bAE_Num`. **[D]**
3. **Sensor exposure programming goes through the "AE ladder" at `0x2815A8`**
   (I2C reg/value pairs 0x0002→0x00C6, one entry per stop), consumed by
   `0x1297B2`, right next to the I2C sensor driver `0x129762`. **[D+T]**
4. **ISP parameter bank `0x4000C020–0x4000C06A`** is the register surface the
   firmware drives per mode: written at init from 30-byte per-mode ROM records
   (`0x310432` / `0x3104E6`) by `0x12884E`, and refreshed from a default set at
   `0x3102E8` by the LV path (`0x1D8EAC`). Exact register semantics are not yet
   proven. **[D for writes, ? for meaning]**
5. **White balance results carry a Kelvin-style name** (the EXIF composer at
   `0x194080` appends `"WB_"` then a 5-char token ending in `'K'`), but the AWB
   *algorithm* function has **not** been positively identified in this pass. **[D
   for the EXIF side, ? for the algorithm]**
6. **AF mode names** (`AF-S / AF-C / AF-A / AF-F / MANUAL`) live at `0x28C62C`
   with a 4-entry jump table at `0x28CA1C`, formatted by `0x15E212`. The focus
   evaluation value (`AF:%10d`) is printed at `0x3DA712`; its producing
   algorithm is **not** yet pinned down. **[D for the formatter, ? for the CDAF]**
7. **Debug infrastructure is real and gated by EEPROM**: byte `0x9D26459D`
   bit 2 = exposure print, bit 3 = (part of the same dump), bit 4 = `AF:%10d`
   print. The AE debug dumper (`0x1CCA5E`) writes `A:\AEAFT%03d.BIN`,
   `A:\DBGAE%03d.BIN`, `A:\AEBFR%03d.BIN`. **[D]**

> **Correction 2026-12-26:** in this file, `0x4000C020`-`0x4000C028` is the **exposure metering grid** (`AE-AWB-ALGORITHM.md`), not a general ISP parameter bank. `0x129762` writes `0x6F00xxxx` registers (raw-capture driver), so it is not shown to be the sensor I2C driver. `0x30B11C` is a jump table used at `0x1BD536` (identified as HDMI in other docs), not a syscall table.

---

## 1. (a) Address-range map of the imaging core

Function-prologue distribution (strict `STM1 (R8,R9)` + `ST RP,@-R15` + `ENTER`
pattern), and dominant data/settings references per 8 KB block. The
sub-division below is by behaviour, not by the older module names.

| Range | Funcs | Dominant ROM data | Dominant settings | Role |
|---|---|---|---|---|
| `0x100000–0x10DFFF` | ~153 | 0x37xxxx/0x3Axxxx/0x3B9K | `0x9D31xxxx` (event flags), `0x9D26xxxx` | Utility, init, flag/event API (e.g. `0x100000` sets bits in `0x9D1F5344` + mailbox `0x5000010C`) **[D]** |
| `0x10E000–0x121FFF` | ~68 | 0x39DK/0x3BDK/0x41C–41EK (calibration) | `0x9D1Cxxxx`, `0x9D26xxxx`, `0x9D1Bxxxx` | Lens/exposure parameter configuration; consumers of the 0x41Exxx calibration blobs **[I]** |
| `0x122000–0x129FFF` | ~45 | **0x281K** (AE ladder area), 0x30E/0x30F | `0x9D1Exxxx`, `0x9D26xxxx` | **Sensor exposure programming**: AE ladder consumption (`0x1297B2`), I2C driver (`0x129762`), ISP parameter init (`0x12884E`, `0x1283A8`, `0x12933A`) **[D]** |
| `0x12A000–0x135FFF` | ~80 | 0x282K–0x287K (big tables), 0x2BFK | `0x9D20xxxx`, `0x9D31xxxx` | Table-driven pipeline command layer; `0x5C001000` coprocessor mailbox users (`0x132086` etc.) **[I]** |
| `0x136000–0x13DFFF` | ~65 | 0x287K/0x288K | `0x9D76xxxx`, `0x9D74xxxx`, `0x9D3Dxxxx` | Exposure state machine / task timers (`0x13B830` decrements the `0x9D1B8C1x` counters; `0x13B484` polls `0x9D764E94`) **[D for structure]** |
| `0x13E000–0x15BFFF` | ~235 | 0x288K–0x28CK (incl. 0x28A460, 0x28BF10) | `0x9D21xxxx`, `0x9D24xxxx`, `0x9D26xxxx` | Scene-mode / AE-program tables, EXIF name formatters (AF-mode formatter `0x15E212`) **[D for formatter]** |
| `0x15C000–0x163FFF` | ~145 | 0x28C–0x28DK, 0x30CK | `0x9D82xxxx`, `0x9D94xxxx` | Menu/param mapping, Picture Control file paths (`A:\NIKON\CUSTOMPC\PICCON%02d.NCP` at `0x28D7B8`) **[T]** |
| `0x164000–0x16BFFF` | ~100 | — | — | **IPC wrappers** (`0x164214`, `0x1642D6`, `0x1643EC`: lock `0x24D522` → request `0x25Axxx` → `INT #0x40` syscall 0xC9) + math helpers **[D]** |
| `0x16C000–0x171FFF` | ~86 | 0x28D–0x28EK | `0x9D21xxxx`, `0x9D22xxxx` | Picture Control / custom PC file handling **[T]** |
| `0x172000–0x17FFFF` | ~103 | 0x287K/0x288K/0x28FK, 0x3E3K/0x3E9K | `0x9D24xxxx` | Display-window / LV geometry (e.g. `0x173012` builds a 0x280×0x1E0 = 640×480 block) **[I]** |
| `0x180000–0x189FFF` | ~83 | 0x292K–0x296K | `0x9D24xxxx`–`0x9D26xxxx` | Scene params + `0x295830` parameter lookup (`0x186C40`) **[D for lookup]** |
| `0x18A000–0x193FFF` | ~73 | 0x296K, 0x41DK | **`0x9D25xxxx` (288 refs at 0x18C000)** | Settings-heavy behaviour module; exposure-control state machine `0x186D44` **[D]** |
| `0x194000–0x19BFFF` | ~64 | 0x296K/0x301K | `0x9D26xxxx`, `0x9D28xxxx` | **EXIF/metadata composer** (`0x194080`: WB_/ISO_/Shutter_/Aperture_/Rotation_ strings) **[D]** |
| `0x19C000–0x19FFFF` | ~15 | 0x301K/0x302K | `0x9D28xxxx` | Trailing utilities **[I]** |

Cross-boundary code that belongs to the AE/AF story but sits outside the range:

| Address | Role |
|---|---|
| `0x1CCA5E` | **AE debug dumper** — prints the full AE state (see §2.1) **[D]** |
| `0x3DA6A0` | **AE/AF result printer** — `Bv/Tv/Av/Sv/Ev`, `AF:%10d`, `Temp SZ/DG` **[D]** |
| `0x1D8EAC` | LV path: default ISP parameter set apply (0x3102E8 → 0x4000C020) **[D]** |
| `0x3FC850–0x400DC8` | Shooting-info screen (uses labels `MTR,SPD,AP.`, `AF / VR`, `WHITE BALANCE`) — UI, not the algorithm **[D]** |

---

## 2. (b) Key functions

### 2.1 The AE state, as proven by its own debug dumper (`0x1CCA5E`)

The dumper prints (via string helpers `0x1CD6BC` = print-string, `0x1CD626` =
print-value) the following state. This is the best single description of the AE
module's data model:

| Printed item | Source in the dump | Meaning |
|---|---|---|
| `LDATA00`…`LDATA23` | two halfword arrays on frame (base `R14-0x4DE` / `R14-0x4AE`, 24 entries, loop bound `R8 < 0x18` at `0x1CD1D2`) | **24-cell metering luminance grid**, indexed `[v][h]` |
| `AEAreaPositionY[v] =` (`0x314063`) | halfword array, loop over `*(R14-0x24)` | metering-area Y positions |
| `AEAreaPositionX[h] =` (`0x314083`) | same array family | metering-area X positions |
| `Sv[12LSB]`, `Av[6LSB]`, `Tv[6LSB]`, `Bv[24LSB]` (`0x31409C`–`0x3140AC`) | struct at `R9+0x4FBD..0x4FBF`, `R9+0x4FE6` | **packed APEX exposure fields** (bit-slices of the exposure word) |
| `VigCalc(12)`, `VigCalc(18)`, `theta(12)`, `theta(18)` | locals | vignetting correction terms for 12- and 18-mm positions |
| `SzKz =`, `SzKz_gain = 1.0/0.8/0.0`, `r =`, `v =`, `h =`, `a =`, `b =`, `c =` | locals | scene-size coefficient + its gain switches, and 3-term fit coefficients |
| `LUT2bAE_Num =` (`0x313FFF`) | byte local | index into a 2-byte-per-entry AE LUT |
| `ucLVMode = 0..4` (`0x314152`) | call to `0x41D34E` result | live-view mode: 0 = LV(VGA), 1 = VGA(LV), 2 = LV, 3 = 1080, 4 = 720 |
| `A:\AEAFT%03d.BIN`, `A:\DBGAE%03d.BIN`, `A:\AEBFR%03d.BIN` | `0x313F40`, `0x313F54`, `0x3141F8` | debug dump files the dumper can write to card |

The dumper also calls three core accessors: `0x151A1C` / `0x151AE6` (event-flag
setters in the `0x9D31E354` bitmap), `0x1643EC`, `0x1642D6`, `0x164214` (IPC
getters — see below).

### 2.2 Function index (address → one-line purpose)

| Address | Purpose | Evidence |
|---|---|---|
| `0x100000` | Flag/bit setter: computes a bit index from its argument, ORs it into `0x9D31E354`-style bitmap, signals mailbox `0x5000010C` | [D] |
| `0x126206` | Writes ISP `0x4000D012` (single-register poke) | [D] |
| `0x127B9C` | Touches AE-ladder neighborhood (`0x281C0B`) | [D] |
| `0x1283A8` | ISP window/init writer: `0x4000D006/00A/010`, `0x40000102/104/106`, `0x40001400/1600`; called only from `0x128164` | [D] |
| `0x12884E` | **ISP parameter bank init**: writes `0x40000012/18–28`, `0x4000D004`, `0x4000C030–C04E`, then selects a 30-byte mode record (`0x310432` or `0x3104E6`, index `mode*0x1E + sub*0xB4`) and copies fields into `0x4000C020–C028`, `0x4000C050–C06A`; also caches the first field at struct `+0x4FA0` | [D] |
| `0x12933A` | Partial re-init of the same register bank (`0x40000012/18–28`, `0x4000D004`, `0x4000D100–D106`, `0x4000D200`, `0x4000D800`) | [D] |
| `0x129762` | Sensor I2C write path (already known in `FIRMWARE-FULL-MAP.md`) | [D] |
| `0x1297B2` | **AE ladder consumer**: reads the register chains at `0x2813C0`, `0x281488`, **`0x2815A8`** and programs sensor registers; also touches `0x4000D800` | [D] |
| `0x12A888` | Writes `0x40000000`-block + `0x4000D800` (x4) | [D] |
| `0x131E24` | Context-object getter (376 callers, all from `0x1Cxxxx`); takes a data descriptor (`0x284210`, `0x284234`) and returns a RAM object (`0x9D20CDAC` family) | [D] |
| `0x132086` | Builds a parameter block and pokes the coprocessor mailbox `0x5C001000` | [D] |
| `0x13B484` | Poll/limit function over `0x9D764E94` / `0x9D746E10` with EEPROM gate `0x9D26459B` bit 2 | [D] |
| `0x13B830` | Task watchdog: decrements counters `0x9D1B8C10–0x9D1B8C1A`, timestamps `0x9D1B8BF8`; ends with syscall `INT #0x40` (0xD0) passing `0x04000820` | [D] |
| `0x13F84C` | Scene/mode dispatcher: reads a parameter byte from `0x28A460+idx`, calls the IPC trio `0x1643EC`/`0x1642D6`/`0x164214`, on success sets a bit at `0x9D264478+idx` | [D] |
| `0x151A1C`, `0x151AE6` | Event-flag setters (bit math into `0x9D31E354`, mailbox `0x5000010C`, EEPROM `0x9D26447B` bit 8 first-time gate) | [D] |
| `0x15E212` | **AF-mode name formatter**: jump table `0x28CA1C` (4 cases) → strcpy `AF-S/AF-C/AF-A/AF-F` or `MANUAL` (0x28C62C–0x28C64C) | [D] |
| `0x164214` | IPC get: lock `0x24D522` → request `0x25ACEA` → `INT #0x40` (0xC9/0x38) | [D] |
| `0x1642D6` | IPC loop-get: repeated `0x25AC04` requests accumulating values (retry logic on sentinel `0xFFFFFCCD`) | [D] |
| `0x1643EC` | IPC single-get via `0x25A828` / `0x25B44C` / `0x25B434` | [D] |
| `0x173012` | Builds a 640×480 (`0x280`×`0x1E0`) descriptor block from RAM `0x9D24AA78` and table `0x287F60` | [D] |
| `0x186C40` | **2-D parameter lookup**: jump table `0x295D6C` (10 cases) selects an offset formula, reads table `0x295830` (rows `0x30` bytes, sub-rows `0x18`), applies rounding/saturation (`+0x7FFF`, ASR/LSL-15 quantize) | [D] |
| `0x186D44` | **Exposure-control state machine**: zeroes object `0x9D30B020`, writes `0x9D24B0C8/CC/D0`, `0x9D25B0F6`, then loop: `0x13A8FE` → dispatch on `0x68006008` flags to `0x1870F4` / `0x187048`; holds SRAM `0x68005FD0` (AE result) in R11 | [D] |
| `0x18ECEE` | Mailbox task over `0x995DFCE0–0x995DFCF8`; builds a decimal-style value (`b0*100000 + b1*10000 + b2*100 + b3`), formats with `0x2962B0` (near `TmpMatchTask` strings) | [D] |
| `0x19A29E` | Coprocessor command writer: `0x5C002000` (+`0x5C002009`), commands `0x00/0x25/0x52`, `INT #0x40` (0xD1) | [D] |
| `0x194080` | **EXIF tag composer**: appends `Rotation_0/1/2`, `WB_` + Kelvin-style token, `ISO_`, `Shutter_`, `Aperture_F/`, `UserComment_` strings to a buffer at `0x9D26358C` | [D] |
| `0x1CCA5E` | AE debug dumper (see §2.1); print helpers `0x1CD6BC` / `0x1CD626` are used only by it and its variants (`0x1CD3BE`, `0x1CD544`) | [D] |
| `0x3DA6A0` | AE/AF result printer into a local buffer (helper `0x26C9A6` = sprintf-like): `AF:%10d`, `Bv:%5d Tv:%2d Av:%3d Sv:%4d/%4d Ev:%d`, `Temp SZ:%4d/%3d DG:%4d/%3d` | [D] |

---

## 3. (c) Tables found in ROM

| Address | Structure | Meaning | Evidence |
|---|---|---|---|
| **`0x2815A8`** | 9 records of (u16 I2C-reg, u16 value): regs `0x0002, 0x0002, 0x0003, 0x0006, 0x000C, 0x0019, 0x0032, 0x0063, 0x00C6` (doubling = one stop per step) with values `0x070B, 0x070B, 0x070B, 0x0810, 0x0B15, 0x0E1B, 0x1124, 0x1630, 0x1D42`; followed by a u16 chain `0x0017 … 0x009F` | **Sensor AE register ladder** — exposure step → I2C register payload. Consumer: `0x1297B2` | [D+T] (matches prior `[E]` finding in `FIRMWARE-FULL-MAP.md`) |
| `0x28129A`–`0x281CC8` | register chains | Related sensor/ISP parameter chains, consumed by `0x1234D2`, `0x123D76`, `0x124A42`, `0x1254D2`, `0x126206`, `0x1283A8`, `0x12884E`, `0x12933A`, `0x1297B2`, `0x129F02`, `0x12A0EE`, `0x12A382`, `0x12A888`, `0x18A680` | [D] |
| **`0x310432` / `0x3104E6`** | 30-byte (0x1E) records of u16 BE fields; index = `mode*0x1E + sub*0xB4`; first fields of the 0x310432 variant: `0x0047, 0x000D, 0x007C, 0x00BC, 0x2020`; 0x3104E6 variant: `0x0047, 0x002D, 0x007C, 0x00F8, 0x2018` | **Per-mode ISP parameter records** → `0x4000C020–C028` (fields 0–4) and `0x4000C050–C06A`. Semantics of the fields unknown | [D+T] |
| **`0x3102E8`** | 7 u16 BE values applied as `C020=0x0001, C022=0x000F, C024=0x0004, C026=0x007C, C028=0x1018, C054=0x0000, C056=0x0000` | **Default ISP parameter set** applied by LV path `0x1D8EAC` on mode change | [D+T] |
| **`0x295830`** | rows of 0x30 bytes; 3 u32-be columns repeat (e.g. `0x003ED000` ×4, zeros ×4, `0x0053C000` ×4; next row `0x003FA800` / `0x0054E000`) | Parameter LUT for `0x186C40` (10-way jump table `0x295D6C` selects the index formula). Values look like 20.12-fixed magnitudes (0x3ED000>>12 = 1005, 0x3FA800>>12 = 1018, 0x53C000>>12 = 1340) — plausibly exposure/flash program values | [D+T] |
| `0x28CA1C` | 4 × u32 code pointers (`0x15E262…0x15E298`) | AF-mode name dispatch (AF-S/AF-C/AF-A/AF-F) | [D] |
| `0x28C62C–0x28C64C` | C strings | `AF-F`, `AF-A`, `AF-C`, `AF-S`, `MANUAL` | [D] |
| `0x28A460` | magic `AB`, then byte params + u32 pointers into `0x150DF4…` and data `0x28B290…` | Scene/mode parameter table (25 consumer functions `0x13F84C`–`0x1412B8`) | [D for refs; ? for record layout] |
| `0x28BF10` | u32 pointers `0x9D93AD7C`, `0x9D92B05C`, then a bitmask column (`0x40, 0x20, 0x04, 0x08, 0x10, 0x01, 0x02 …`) | Flag/enum table used by 42 functions (`0x152382`–`0x153696`) | [T] |
| `0x282DE4` | records of (u16 index, u16 0, ptr `0x9D20CA6C + n*4`) | Indirection table into the `0x9D20CAxx` RAM object array (10 consumers `0x12ADD2`–`0x130508`) | [D+T] |
| `0x27E600–0x27E82C` | pointer table + label strings | Shooting-info screen labels: `WHITE BALANCE :`, `AF / VR       :`, `LENS          :`, `FOCAL LENGTH  :`, `EXP.TUNING :`, `EXP.MODE,ISO  :`, `MTR,SPD,AP.` | [D] |
| `0x27B0FC–0x27B140` | format strings | `Temp SZ:%4d/%3d DG:%4d/%3d`, `Bv:%5d Tv:%2d Av:%3d Sv:%4d/%4d Ev:%d`, `AF:%10d` | [D] |
| `0x313F40–0x3141F8` | format strings | The AE debug field names listed in §2.1 and the `A:\AE*.BIN` dump filenames | [D] |
| `0x41D000–0x41EFFF`, `0x3B9F44`, `0x3BD168` | calibration blobs | Referenced widely from `0x10E000–0x122000` (lens/exposure calibration). Contents not decoded | [D for refs] |
| `0x296304–0x29638C` | C strings | EXIF builders: `UserComment_`, `Aperture_F/`, `Shutter_`, `ISO_`, `WB_`, `Rotation_0/1/2` | [D] |

---

## 4. (d) Hardware registers driven

All statically-resolved ISP writes in `0x100000–0x19FFFF` (from the
disassembler's resolved-address comments). Every one is `STH` (16-bit) unless
noted. Note: many other accesses are computed at runtime and cannot be
statically resolved; also, most `0x04000000` immediates in this region are
**comparison constants or syscall arguments**, not DSP MMIO (see below).

### ISP parameter bank (block `0x4000C000`)

| Register | Written by | Value source |
|---|---|---|
| `0x4000C010` | `0x1291AA`, `0x1295A0`, `0x129746` (+ display path) | mode-dependent |
| `0x4000C020–C028` (5 words) | `0x12884E` (`0x1289DA`–`0x128A28`), LV path `0x1D8EAC` | 30-byte mode record `0x310432`/`0x3104E6`, or default `0x3102E8` |
| `0x4000C030–C036` (4 words) | `0x12884E` | constants `0x0074, 0x0038, 0x0038, 0x001C` |
| `0x4000C040–C04E` (8 words) | `0x12884E` (two variants selected by bit 4 of struct+0x1A8) | variant A: `0x3E80, 0x1DF6, 0x3E80, 0x27E6, 0x80 ×4`; variant B: `0x36B0 ×4, 0x13D, 0x27, 0x13D, 0x27` |
| `0x4000C050–C056`, `0x4000C062–C06A` | `0x12884E` + LV path `0x1DB8B8`/`0x1DBC98` | mode record fields |

Semantics of this bank are **unproven**. The double-buffered writers in the LV
path (`0x1D8F1E`/`0x1D8F96`) make `C020–C028` a plausible per-frame color/WB or
shading coefficient set, but this is inference, not trace. **[?]**

### Sensor timing / exposure block (block `0x40000000`)

| Register | Written by | Notes |
|---|---|---|
| `0x40000010` | `0x1291DC/EA`, `0x1295B4`, `0x129752` | row/sensor control |
| `0x40000012` | `0x12887A` (=0x4303), `0x12935E` | |
| `0x40000018–0x1E` | `0x1288B2–CA`, `0x129396–AE` | zeroed at init |
| `0x40000020–0x26` | `0x128890–A8`, `0x129374–8C` | each = 0x0800 at init |
| `0x40000028` | `0x128884`, `0x129368` | zeroed at init |
| `0x40000100–0x106` | `0x1283A8`, `0x128838`, `0x128CEC` | window registers (see video-pipeline map) |
| `0x4000D004` | `0x12886E` (=0x3000), `0x129352`, LV `0x1D8EDC` | |
| `0x4000D006/00A/010/012` | `0x1287E2/EC/D8`, `0x126B26` | |
| `0x4000D100–D106` | `0x128F4E–0x128FA6`, `0x1294E6–FC` | |
| `0x4000D200` | `0x12884E` (x3), `0x12933A` (x2) | |
| `0x4000D800` | `0x129714`, `0x1297B2`, `0x12A888` (x4), LV `0x1D745C`, `0x1D84D8`, `0x1D86C8` | |
| `0x40060000/08/10` | `0x19A852` (x9), `0x19E49E`, `0x19E56E` | not resolved statically to W/R |
| `0x400A0000/02/08` | `0x18ECEE`, `0x18F324` | |
| `0x40110000` | `0x1826B2`, `0x182BA2` | |
| `0x40300000`, `0x40360000`, `0x403C2000`, `0x40590000`, `0x4064D555`, `0x40C38800`, `0x40400000` | various | **careful**: `0x4064D555` / `0x40C38800` in `0x14A770`/`0x14A97E` are almost certainly floating-point constants, not MMIO |

### Other blocks

| Block | Where | What |
|---|---|---|
| **`0x5C001000`** (15 refs `0x1320AA`–`0x133BAA`) | new, not in the old register map | coprocessor/ISP command mailbox (parameter blocks built by `0x132086`) **[I]** |
| **`0x5C002000`** (+`0x5C002009`) | `0x19A2A4`, `0x1C20xx` | second coprocessor command port (commands `0x00`, `0x25`, `0x52`) |
| **`0x5C00xxxx`-adjacent `0x54000000/10000/20000`** | `0x10EF40`, `0x10F764` | yet another block; untouched elsewhere |
| **`0x68005FD0`** | writer `0x186D44`, reader `0x3DA6A0` | **AE result block** (Bv/Tv/Av/Sv/Ev/AF) in shared SRAM |
| **`0x68006008`** | `0x186D44` (`BTSTL/BTSTH #2`), `0x13B484` | hardware status/flags used by the exposure state machine |
| **`0x68006012/13`** | `0x1D8EAC` | mode/ID bytes compared to decide the ISP parameter reload |
| **`0x68005FC4`** | 36 refs `0x113xxx`–`0x117xxx` | busy/status flag polled across the core |
| **`0x5000010C`** | `0x151A1C` (`BORH #8`) | mailbox/doorbell in trap SRAM (same area as the boot trap block) |
| **`0x5C000000`-region writes via `INT #0x40`** | many | kernel syscalls (e.g. `R12=0xC9/0xD0/0xD1/0x96`, `R4=0x1D/0x33/0x35/0x38`) — the real device access path for anything not directly MMIO'd |

**About the "DSP block 0x04000000":** within `0x100000–0x19FFFF` the immediates
`0x04000000` / `0x04000003` / `0x04000820` / `0x04200000` are used as
**comparison constants** (e.g. `0x117A66` compares a mode word against
`0x04000000`) or as **syscall parameters** (e.g. `0x13B956` passes `0x04000820`
in R5 to `INT #0x40` 0xD0; `0x18F77E` passes `0x04000000` in R6 to syscall
0x96). No statically-resolved store to `0x04xxxxxx` exists anywhere in the
disassembly. The AF-motor / shutter / aperture DSP surface, if it is MMIO at all,
is reached through the kernel syscall layer (dispatch table `0x30B11C`) and has
not been traced to its driver in `0x040000–0x08FFFF`. **[?]**

---

## 5. (e) Settings values consumed (0x9D264xxx EEPROM and RAM state)

Hottest absolute addresses in `0x100000–0x19FFFF` (reference counts):

| Address | Refs | What it does (traced uses) |
|---|---|---|
| `0x9D1B8C2C` | 88 | RAM counter/state (family `0x9D1B8C10–0x1A` decremented by `0x13B830`) |
| **`0x9D264485`** | 85 | settings byte, not yet decoded |
| **`0x9D264479`** | 75 | settings byte (neighbor of the 0x4478 group) |
| **`0x9D26447B`** | 71 | bit 8 = first-time-init latch (seen at `0x151A58`) |
| `0x9D218D5C` | 69 | RAM state |
| **`0x9D264478`** | 67 | per-scene success flags (`BORL #8` at `0x13F8F2` = `0x9D264478+idx`) |
| `0x9D1C2CF4` | 65 | RAM state |
| `0x9D1BC66A` | 63 | RAM state |
| `0x9D1BBCD0` | 58 | RAM state |
| `0x9D24AA78` | 52 | RAM object used by the 640×480 block builder `0x173012` |
| `0x9D9E4294` | 48 | mode-record area (matches the known `0x9D9E585C` family) |
| `0x9D31E308` | 48 | event-flag bitmap family (see `0x151A1C`) |
| `0x9D1C6368` | 42 | compared against `0x20/0x40/0x80` (a 3-value mode word) in `0x117A66` |
| **`0x9D26448D` / `0x9D26448C` / `0x9D264493` / `0x9D264494`** | 38/30/24/34 | settings cluster, semantics unknown |
| **`0x9D264599`** | 38 | byte, bit-extracted (`LSL2 #10; LSR2 #15`) in `0x186C4C` |
| **`0x9D26459D`** | several | **debug enable bits**: bit 2 (0x4) = `AF:%10d` print; bit 3 (0x8) = Bv/Tv/Av/Sv/Ev print; bit 4 (0x10) gates the AF print block at `0x3DA728` **[D]** |
| **`0x9D264431–0x9D264434`** | 4 | read as two BE u16s, printed as `Temp SZ:%4d/%3d DG:%4d/%3d` — temperature/gain values **[D]** |
| **`0x9D26459B`** | several | bit 0 and bit 2 gate behaviour (`0x18A6B6`, `0x13B4BC`) |
| `0x9D2640C7`, `0x9D26443E`, `0x9D26445B`, `0x9D264542`, `0x9D2645BB` | 26–34 | settings, undecoded |
| **`0x9D2644D9`** | 23 | the known **window-mode setting** (4/5/6 vs 7) |
| `0x9D20CA6C` | 27 | RAM object array targeted by table `0x282DE4` |
| `0x9D76EF54/EF74/EEE4/EEDC`, `0x9D764E94`, `0x9D746E10` | 20–24 | task/timer state polled by `0x13B484`, `0x186D44` |
| `0x9D25xxxx` (esp. `0x9D25CE84`) | 288 refs at 0x18C000 | large settings block consumed by `0x18A000–0x194000` |
| `0x9D31xxxx` (`0x9D31E354`, `0x9D31DF68`, `0x9D31946C`, `0x9D31421C`) | many | event/flag bitmaps |

---

## 6. Debug surfaces (usable without patching code)

1. **Set EEPROM byte `0x9D26459D` bit 2 (0x4)** → the routine at `0x3DA6A0`
   prints `AF:%10d`.
2. **Set bit 3 (0x8)** → prints `Bv:%5d Tv:%2d Av:%3d Sv:%4d/%4d Ev:%d` from the
   result block at `0x68005FD0`.
3. **Bit 2 also enables** the `Temp SZ/DG` print fed by `0x9D264431–4434`.
4. The dumper at `0x1CCA5E` can write `A:\AEAFT%03d.BIN`, `A:\DBGAE%03d.BIN`,
   `A:\AEBFR%03d.BIN` — the exact trigger (menu, command, or power-on flag) is
   not yet identified.
5. The shooting-info screen (label table `0x27E600`) displays `MTR,SPD,AP.`,
   `AF / VR`, `WHITE BALANCE` live — a camera-side window into the same state.

---

## 7. (f) What remains unknown — ranked

1. **The AE decision function itself.** We have the state shape (24-cell LDATA
   grid, Bv/Tv/Av/Sv packed fields, SzKz, VigCalc, LUT2bAE) and its publisher
   (`0x186D44` holds `0x68005FD0`), but not the function that turns the LDATA
   grid into Bv/Tv/Av/Sv. Highest-value next step: trace who *stores* the LDATA
   array (the dumper only reads it) and follow that writer backwards.
2. **The AF algorithm.** The focus value (`AF:%10d`) and the AF-mode enum are
   visible; the contrast-detect evaluation (image statistics → focus value) and
   the lens-drive path (VCM / focus motor) are not traced. The `0x5C001000` /
   `0x5C002000` coprocessor mailboxes are candidates for the motor command
   channel but unproven.
3. **The AWB algorithm.** WB results exist (Kelvin-style EXIF token, `WB_`
   builder at `0x194106`), and ISP bank `0x4000C020–C028` is a plausible gain
   surface, but no function has been positively identified as the AWB
   computation. Note the per-frame double-buffered writers `0x1D8F1E`/`0x1D8F96`
   — trace where their source values are computed.
4. **Semantics of ISP bank `0x4000C020–0x4000C06A`.** Values are captured, the
   register meanings are not. If this bank is WB gains / shading / metering
   weights, it is the single most patch-relevant surface in the module.
5. **The 30-byte mode records at `0x310432/0x3104E6`** — field-by-field meaning
   (only the copy destinations are known).
6. **Table `0x295830` + jump table `0x295D6C`** (the 10-case lookup in
   `0x186C40`) — what quantity is being looked up (flash program line? exposure
   compensation curve?).
7. **The `0x282000–0x287000` table region** (hundreds of KB referenced by
   `0x12A000–0x136000`) — likely scene AE programs / tone curves, not decoded.
8. **Settings bytes `0x9D264485`, `0x9D264479`, `0x9D26448C–0x9D264494`,
   `0x9D264542`, `0x9D2645BB`, `0x9D2640C7`, `0x9D26443E`, `0x9D26445B`** —
   consumed heavily but not decoded. Each is a candidate for user-visible
   behaviour (metering mode, AE lock, ISO auto limits).
9. **Frame-boundary entry.** No vsync/frame ISR in this range has been tied to
   the AE update; the update is probably triggered from the kernel interrupt
   layer (`0x040000–0x08FFFF`) or via the `0x68006008` flags polled by
   `0x186D44`. Which of the two is the real per-frame driver is unknown.
10. **`0x5C001000` / `0x5C002000` / `0x54xxxxxx` blocks** — absent from the old
    hardware map; function unknown (coprocessor? lens MCU? DMA engine?).
11. **Calibration blobs `0x41Dxxx–0x41Exxx`, `0x3B9F44`, `0x3BD168`** — read by
    the exposure-config module; format unknown.

---

## 8. Method notes (how to reproduce / extend)

- Slice the asm to `0x100000–0x1A0000` (262,001 lines in this build) and parse
  `LDI:32` immediates per function (prologue = `STM1` + `ST RP,@-R15` + `ENTER`).
- String hunting works via the **bin**, not the asm: extract ASCII from
  `b830104a.bin` with `mem = file offset + 0x40000`, then find `LDI:32`
  references to those addresses. Debug strings are the fastest landmarks
  (`0x313F40–0x3141F8` is the AE debug block).
- Data pointers are stored big-endian (FR); search the bin for `struct.pack('>I', addr)`.
- Resolved-address comments (`; 0x40...`) exist only for the ISP range — DSP
  `0x04xxxxxx` accesses are never statically resolved; follow the `INT #0x40`
  syscall pattern instead.
- Beware 0x40xxxxxx immediates: several are IEEE-754 float constants
  (e.g. `0x4064D555`), not registers.

---

*Next session should start from open question #1 (the LDATA producer) and #3
(the source values of the double-buffered `0x4000C020` writers).*

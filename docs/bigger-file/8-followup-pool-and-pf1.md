# 8 — Follow-up: recording-job destination, PF-1 cave design, block-copier search

2026-12-28, parent. Read-only static/emulator work: no firmware build, SD card,
flash, USB, commit of firmware. Harnesses under
`%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\8\`
(`JobDump.java`, `JobDump2.java`, `PF1Proof.java`, `PF1Stock.java`).
`[emulator]` = facts about bytes under synthetic state only. `mem = file + 0x40000`.

## 1. Recording job builder: the destination comes from the saved R5/R6 slots

### 1.1 What the emulator shows `[emulator]` (JobDump, stock PLAY6B, path 2, size 0)

The job structs handed to `0x1ACB48` sit at `fp-0xC4` (brightness) and
`fp-0x74` (colour); `fp = R4(call) + 0x104` as in `WideProof`. Byte dump with
seeds R5=0x8E100000, R6=0x8E200000 (stock picture 1984x1116, output 1920x1080):

| job offset | brightness | colour | meaning |
|---:|---:|---:|---|
| +0x00 | `0000` | `0000` | — |
| +0x02 | `0006` | `0007` | job type (6 = brightness, 7 = colour) |
| +0x04 | `07C0` | `07C0` | source pitch 1984 |
| +0x06 | `07C0` | `03E0` | source width (1984 / 992) |
| +0x08 | `045C` | `022E` | source height (1116 / 558) |
| +0x0C | `8D000001` | `8D21E801` | source address |
| +0x10 | `0780` | `0780` | destination pitch 1920 |
| +0x12 | `0780` | `03C0` | destination width (1920 / 960) |
| +0x14 | `0438` | `021C` | destination height (1080 / 540) |
| +0x18 | **`8E100000`** | **`8E200000`** | **destination address = R5 / R6 seed** |
| +0x40 | `00000001` | `00000001` | precomputed-ratio flag (32-bit) |
| +0x44/+0x46 | `0084`/`00A4` | `0004`/`0094` | phase X / Y |
| +0x48/+0x4A | `0108`/`0108` | `0108`/`0108` | ratio X / Y |

With the `WideProof` seeds (R5=0x8E000000, R6=0x8E1FE000) the +0x18 fields are
exactly `8E000000` / `8E1FE000` (first dump). `[code]` The hardware writer
`0x1A2258` reads job+0x0C as the source address (`base+0x30`) and job+0x18 as
the destination address (`base+0x40`) — the two addresses above.

### 1.2 Where R5/R6 come from `[code]`

- `0x2413A8` prologue: `STM0 (R5,R6)`, `STM1 (R8..R11)`, `ST RP,@-R15`,
  `ENTER #0x108`. The body reads the destination addresses with
  `LD @(R14,0x18),R0` (0x241470 → job+0x18) and `LD @(R14,0x1C),R0`
  (0x2414F4 → colour job+0x18). Those stack offsets are the **saved R5 and R6**
  from `STM0` (verified: the seeded R5/R6 appear there). So the builder's
  argument 2 and 3 are the two destination buffer addresses.
- Only caller: `0x2412A0 MOV R8,R4` (R4 = picture object); `0x2412A2
  LD @(R14,-0xC),R5`; `0x2412A4 CALL:D 0x2413A8`. R6 is **not** set before this
  call (it is whatever the previous call left; the `LD @(R14,-0x8),R6` at
  0x2412A6 is loaded after the return for the next call).
- The record task `0x240FF8` (direct call from `0x240EDA`) clears 16 bytes at
  `[R14-0xC]` with `memset 0x26C1D2` at `0x24107E`-`0x24108A` (R6=0x10). No
  store to `[R14-0xC]` or `[R14-0x8]` exists anywhere in `0x240FF8`-`0x2413A6`
  (only the memset). No other branch reaches `0x2412A0`-`0x2412A4`.
- The task does issue RTOS kernel calls via `INT #0x40` (e.g. at `0x2410BE`
  with R12=0xD1, R4=0x1D, R5=[R14-4], R7=2, after the wrapper `0x24D452` whose
  body itself does `INT #0x40` with R12=0xD2 and writes through its R4 argument
  = `[R14-4]`). `0x5EEC0` (→ `0x5F234`) is called twice in the task with
  R4=R14 and its return is used as a status (`R11 = ret-0xC`; the job is built
  when the ret equals 0xC). The emulator skips all `INT #0x40`.

**Conclusion `[unknown]`:** the destination pointers come from the record
task's stack local `[R14-0xC]` (R5) and R6, but nothing in the traced normal
code writes them after the initial memset; the most likely writer is an RTOS
call or a callee writing through a pointer not yet identified. It is **not**
proven that they come from the `0x6DFAA`/`0x6E12E` Y/UV slot pool, nor which
pool entry is used. `WideProof`'s destination addresses are only the harness
seeds. Settling trace: emulator run of the real task `0x240FF8` with kernel /
helper stubs that report writes to `[R14-0xC]`, or a camera watchpoint on the
stack slot (or on job+0x18 at `0x241544`) during the first recorded frame.

## 2. PF-1 — concrete design for the `0x6E12E` UV slot-1 obstruction

### 2.1 Why it is needed `[code]`

`0x6E12C`-`0x6E136` (inside the pool builder `0x6DDCC`, called from `0x649E8`):

```
6E12C 0081          LD @(R13,R8),R1        ; R1 = UV base pointer ([R8+0xE4])
6E12E 9BF2 F000     LDI:20 #0xFF000,R2     ; 20-bit immediate, max 0xFFFFF
6E132 A621          ADD R2,R1
6E134 C04D          LDI:8 #0x04,R13
6E136 1001          ST R1,@(R13,R0)        ; slot 1 = base + offset
6E138 CE4D          LDI:8 #0xE4,R13       ; next slot
```

1984x1088 UV plane = `0x107800` (P1A), 1984x1120 UV = `0x10F400` (P1B), both
> `0xFFFFF`; no 4-byte `LDI:20`/`LDI:8`+shift sequence can form them (lowest
set bit is bit 11; `0x107800>>11 = 0x20F` needs >8 bits). The other 7 UV slots
and 8 Y slots are `LDI:32` and hold the larger values.

### 2.2 PF-1 bytes (named program-flow change; 8-byte site + 12-byte cave)

**PF-1a — replace 8 bytes at mem `0x6E12E` (file `0x2E12E`):**

| | bytes |
|---|---|
| stock | `9B F2 F0 00 A6 21 C0 4D` (`LDI:20 #0xFF000,R2; ADD R2,R1; LDI:8 #4,R13`) |
| PF-1 | `9F 8C 00 55 74 00 97 1C` (`LDI:32 #0x00557400,R12; CALL @R12`) |

**PF-1b — new 12-byte routine at mem `0x557400` (file `0x517400`, all `FF`
in stock and PLAY6B):**

```
9F 82 00 10 78 00   LDI:32 #0x00107800,R2
A6 21               ADD R2,R1
C0 4D               LDI:8 #0x04,R13
97 20               RET
```

Execution: at `0x6E12E` the task loads R12=cave, `CALL @R12` sets RP=0x6E136
and jumps; the cave sets R2=0x107800, adds it to R1, sets R13=4 and `RET`s to
`0x6E136` (`ST R1,@(R13,R0)`), then the stock code continues at `0x6E138`.
Same instruction count at the site (8 bytes → 8 bytes), no branch displacement
or address shifts; R13/R1/R2 end values match the original at the join; flags
after the cave's `ADD R2,R1` are the same kind as the original `ADD` at
`0x6E132` (LDI/RET do not change flags). `CALL @R12` stores the return in RP
(SP is unchanged — verified); the pool builder already saves RP at entry
(`ST RP,@-R15`) and makes many calls, so RP is scratch inside it. R12 is
scratch (only used for `LDI:32 #addr,R12; CALL @R12` pairs in the surrounding
code).

### 2.3 Emulator proof `[emulator]` (stock control first)

`PF1Stock.java` runs the stock 8 bytes at `0x6E12E` from a synthetic R1 base
`0x9D100000`: stops at `0x6E136` with R1=`9D1FF000` (=base+`0xFF000`),
R2=`000FF000`, R13=4, SP unchanged, 3 ticks → `RESULT OK`.
`PF1Proof.java` runs PF-1a/PF-1b in RAM (cave bytes at `0x557400`): stops at
`0x6E136` with R1=`9D207800` (=base+`0x107800`), R2=`00107800`, R13=4, RP=0x6E136,
SP unchanged, 10 ticks → `RESULT OK`. Both runs are isolated (the rest of the
pool builder is not executed); no other code path was simulated.

### 2.4 Variants and constraints `[code]`

- P1B: same cave with `9F 82 00 10 F4 00` (`#0x0010F400`). Step 2 2240x1116:
  `9F 82 00 13 24 00` (`#0x00132400`). Keep one cave per build or the value for
  the profile in use.
- The cave region `0x557280`-`0x55C727` is the all-`FF` run already vetted for
  the playback-fix table (`docs/PLAYBACK-FIX-DESIGN.md` §4.1: 0 references,
  outside protected ranges, in the sector written before the startup sector by
  the R830 loader and updater). The cave at `0x557400` is 0x9C bytes after the
  100-byte playback table (`0x557300`-`0x557363`) and does not overlap it.
- New patch DB ids are needed (e.g. `PF1a` = 8 bytes at file `0x2E12E`,
  `PF1b` = 12 bytes at file `0x517400`; no existing id touches either). The
  value-only IDs in `7-p1a-patchid-draft.md` are unaffected.
- Risk: this is new code (a CALL/RET pair and a new routine in a formerly
  blank flash area) — a named program-flow change; it must be audited in the
  same way as patch 101. It is only needed if the UV pointer group is the
  encoder frame store (still `[unknown]`, §1); B2's other 7 sites (ids 105) are
  value edits.

## 3. Block-copier search for `0xAB000`-`0xB1400` (encoder driver module) `[code]`

Checks made, all negative:
- 84 `LDI:32` immediates `0x82A8xxxx` in the whole disassembly — **all 84 are
  inside the block itself** (0 outside); the 40 distinct targets map to the
  block with delta `0x829D7000` (see `6-followup-encoder-module.md`).
- No 4-byte word `0x82A82000`, `0x82A80000`, `0x829D7000`, `0x000AB000`,
  `0x000AB046`, `0x000B1400`, `0x000B1444` exists anywhere in the main image
  or the resident dump (the apparent `0x000AB000` hits in the 0x2A20xx region
  are 0x0A-xxxxxx numeric table values, not pointers; the 0x000AD000 hit at
  0xD34C1 is a 16-bit `0x0AD0` field inside a codec-download record table, not a
  pointer).
- No `#0x000Axxxx`/`#0x000Bxxxx` immediate points into the block; the only
  direct branches into it are from `0xB1404`/`0xB1438` (next region, backwards
  to `0xB130C`/`0xB1236`).
- The boundary table `0x4490FC`-`0x44913C` is the codec-download segment list
  (sizes `0x60, 0x10000, 0x10B0, 0x400, 0x528, 0x8000, 0x23EC` match the
  `0xD31EC` download table and the blocks `0xB1400`-`0xCD224`); it is not a
  copy list for `0xAB000`.
- No `0x6400`/`0x6440`/`0x6444` copy-size immediate was found.
- The codec download routine `0x88D7E` copies from RAM pointers at
  `0x9D325EA0`/`0x9D325EC4` to `0x67030000+` (codec hardware); no writer of
  those pointer slots to a block address was found (only the download routine
  reads them).

**Result `[unknown]`:** no copier, loader, table or caller for the encoder
block was found. Whether the camera executes it (RAM copy at `0x82A82000+`,
another core, or not at all) is open; the `0xAD334` edit is relevant only if it
does. Settling traces are unchanged (runtime read/breakpoint at the RAM copy,
or a dump of `0x82A82000`-`0x82A88400`), plus a search of the RAM copy's
contents after boot.

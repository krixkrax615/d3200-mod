# 9 — Follow-up: destination-buffer writer found, P1B patch ids, USB read feasibility

2026-12-28, parent. Read-only static/emulator work (no firmware build, SD card,
flash, USB, commit of firmware). Harnesses under
`%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\8\`: `TaskRun.java`,
`TaskRun2.java`, `PoolDump.java` (plus `JobDump*.java`, `PF1*.java` from the
previous turn). `[emulator]` = facts about bytes under synthetic state only.
`mem = file + 0x40000`.

## 1. Who fills `[R14-0xC]` / `[R14-0x8]` (the destination pointers) `[emulator]`+`[code]`

### 1.1 TaskRun — the real record task 0x240FF8 with helper stubs

Setup: PLAY6B loaded; RAM as in `WideProof` plus `0x9D290000`; helper calls
stubbed (0x24D452, 0x13B20A, 0x13B2B2, 0x13B35A, 0x13AF88→OBJ, 0x13AFE2,
0x13B082, 0x13AE66, 0x2416A2, 0x23F80A …); `INT #0x40` at 0x2410BE skipped;
at the first arrival at the loop head 0x24108E the harness seeds
`[0x9D305094]=1, [0x9D30509C]=0, [0x9D305098]=0` (the globals were zeroed at
task start).

- The task reaches the `CALL:D 0x5EEC0` at `0x241296` with **R4 = R14−0xC**
  (the `ADD2 #-0xC,R4` at `0x241298` is the delay slot) — i.e. 0x5EEC0 is given
  the address of the 16-byte local. `0x5EEC0` → `0x5F234`.
- `0x5F234` saves its argument in R8, clears two locals, calls
  `0x62CDA(R4=&local1, R5=&local2)` and, **on R4==0**, copies local1 → `[R8]`
  and local2 → `[R8+4]` (`0x5F25A`, `0x5F278` with R13=4) and returns 0; on
  error (`0x5F260`-`0x5F272`) it writes 0 to `[R8]` and `[R8+4]` and returns
  -1.
- `0x62CDA` is a null-check wrapper around `0x63D52(R4=ptr1, R5=ptr2)` (returns
  `0x63D52`'s result with `EXTSB`).
- `0x63D52`:
  - **not-ready path** (`[0x9D28A4FC] != 1` or `[0x9D28A560] != 1`,
    `0x63D90`-`0x63DB2`): calls `0x6E376` → `[R4]=[TBL+4]`,
    `[R5]=[TBL+0xE0]`, returns −1;
  - **ready path** (`0x63DB6` onward): `0x6A340` then
    `0x6E38A(R4=[R14-4], R5=[0x9D28A658], R6=out1, R7=out2)` (`0x63E20`),
    then `ST out1,@R11; ST out2,@R10` (`0x63E88`/`0x63E8C`); return value
    follows from the 0x63E78 path.
- With the real `0x5EEC0` in the emulator the task reached `0x63D52` in the
  **not-ready** state (0x9D28A4FC/0x9D28A560 are 0; they are set by
  kernel/state code not modelled), got −1 and looped at `0x241322` — the job
  is only built when `0x63D52` returns 0. A first run that stubbed `0x5EEC0` as
  returning `0xC` was wrong: the task checks `R11 = R4` and wants **0**.
- The two destination pointers therefore come from `0x5EEC0(R4=R14−0xC)`, which
  writes `[R14-0xC]` (brightness dest) and `[R14-0x8]` (colour dest); the task
  then calls `0x2413A8` with `R5=[R14-0xC]` and `R6=[R14-0x8]` (delay slot at
  `0x2412A6`).

### 1.2 The pointer table is built by the pool builder 0x6DDCC `[emulator]`

`0x6E376` and `0x6E38A` read the table at **`0x9D290128`** (only 3 code
references in the image: `0x6DDD2`, `0x6E376`, `0x6E38A`). `[code]` The pool
builder `0x6DDCC` (the function containing the Y/UV slot offsets `0x6DFAA`/
`0x6E12E`; called from `0x649E8`) fills that table through the trivial helper
`0x6E338` (`R4 = arena base/offset`, `ST R4,@R5` with `R5=&field`, `R7` size,
`RET:D; ADD R7,R4` accumulates).

`[emulator]` `PoolDump` runs `0x6DDCC` with synthetic arena bases
`[0x9D31EECC]=0x9DA00000`, `[0x9D31EEC8]=0x9DA80000` (the two globals the
builder reads) and exits via `RET` in 939 ticks; fields written (offset from
`0x9D290128`, value − synthetic base):

| field offset | contents (emulator, synthetic base) | what it is |
|---|---|---|
| `+0x00` | `+0` | arena base |
| `+0x04` | `+0xD00000` | single pointer (0x6E376 out1) |
| `+0x08` | `+0xEFE000` | = first Y slot |
| `+0x0C`…`+0x2C` | 9 values step **`0x1FE000`** (0xEFE000 … 0x1EEE000) | nine 1920×1088 Y slots |
| `+0x30`…`+0x50` | 9 values step **`0xFF000`** | nine UV slots |
| `+0x54`…`+0x74` | 9 values step `0x4B000` | 9 small slots (640-type) |
| `+0x8C`…`+0xA8` | 8 values step `0x1A0000` | 8 stream buffers |
| `+0xE0`, `+0xE4` | `+0x2268800`, `+0x2367800` | two pointers |
| `+0xE8`…`+0x108` | 9 values step `0xFF000` (0x2367800 … 0x2B5F800) | nine UV slots (kind-0 out2) |
| `+0x10C`…`+0x12C` | 9 values step `0x73000` | 9 slots |
| `+0x130`…`+0x150` | 9 values step `0x25800` | 9 slots |

`[code]` `0x6E38A(R4=index, R5=kind)` returns two pointers (the `LDI:8 #0xE8` at
`0x6E39A` gives R1 = TBL+0xE8): kind 0 → `[TBL+0x0C + R4*4]` and
`[TBL+0xE8 + R4*4]` (Y slots and UV slots); kind 1 → `[TBL+0x30 + R4]` and
`[TBL+0x10C + R4]`; other → `[TBL+0x54 + R4]` and `[TBL+0x130 + R4]`.
`0x64B80`-`0x64BBE` reads the same `[0x9D28A658]` as a mode index (0 → sizes
`0x1F6800/0xF7800/0x7800`, 1 → `0xDC000/0x6B800/0x5000`, …), so it is a
runtime mode value, not a constant.

**Answer:** the recording resize destinations are filled by
`0x5EEC0(R4=R14−0xC)` = `0x5F234`→`0x62CDA`→`0x63D52`→`0x6E376`/`0x6E38A`
reading the pointer table at `0x9D290128` built by **the same pool builder
`0x6DDCC`** that holds the Y/UV slot offsets (B1/B2). The ready-state run
below confirms the pair is **(Y slot, UV slot)** of that table.

### 1.3 Ready-state run `[emulator]` (TaskRun3) — destination = Y slot + UV slot

Setup: same image/RAM; first run the real pool builder `0x6DDCC` with the
synthetic arena bases `0x9DA00000`/`0x9DA80000` (fills the table: `TBL+0x0C =
0x9E8FE000`, `TBL+0xE8 = 0x9FD67800`); clear the task stack area; seed the
state so `0x63D52` takes the ready path: `[0x9D28A4FC]=1`, `[0x9D28A560]=0`,
`[0x9D28A530]=-1` (skip ring update), `[0x9D28A52C]=0`, `[0x9D28A658]=0`
(kind 0); stub `0x6A340` to write index 0 at its out pointer and return 0;
stub `0x24D522`, `0x24D452`, `0x13B20A/B2B2/B35A`, `0x13AF88`→OBJ,
`0x13AFE2`, `0x13B082`, `0x13AE66`, `0x23F80A`; skip `INT #0x40` at
`0x2410BE` and `0x63E82`; seed `[0x9D305094]=1` at the first `0x24108E` as
before.

Trace: loop → `0x13AF88` → `0x24D522` stub → `0x6A340` stub (R4=0) →
`0x63E82` → **`0x2412A4`**: `R4=9D3A0000` (object), **`R5=9E8FE000`**
(= `TBL+0x0C`, Y slot 0), **`[R14-0xC]=9E8FE000`**, **`[R14-0x8]=9FD67800`**
(= `TBL+0xE8`, UV slot 0); `R6` is loaded from `[R14-0x8]` by the delay slot
`0x2412A6` at call entry. `TBL+0x10 − TBL+0x0C = 0x1FE000` and
`TBL+0xEC − TBL+0xE8 = 0xFF000` (the stock strides).

`[code]` `0x6E38A` kind 0 reads `[TBL+0x0C + 4i]` and `[TBL+0xE8 + 4i]`:
`TBL+0x0C..0x2C` is the nine-slot Y array and `TBL+0xE8..0x108` the nine-slot
UV array (step `0xFF000`); `0x6E124`-`0x6E12A` (`LDI:8 #0xE8,R0; ADD R8,R0;
ST R1,@R0`) store the UV base to `[R8+0xE8]` — the exact array B2 (0x6E13C…
slots 2..8, PF-1 slot 1) fills;
B1 (0x6DFAA…) fills `TBL+0x0C..`. So **B1 and B2 patch the real destination
strides** (slot i, index from `0x6A340`; kind 0 for the 1080p mode family per
`0x64B80`). Other runtime values of `[0x9D28A658]` (1, 2) select other table
pairs (kind 1: `TBL+0x30+i`, `TBL+0x10C+i`), `[unknown]` on the camera but not
needed for kind 0.

**Residual `[unknown]`:** the per-frame index from `0x6A340` and the camera's
`[0x9D28A658]` value; the table layout is proven for kind 0.


### 1.4 End-to-end pool proof: the B1/B2 + PF-1 edits change the job pointers `[emulator]` (TaskRun4)

Same harness as TaskRun3 (real pool builder `0x6DDCC`, then the real record
task with the ready path modelled, `0x6A340` stub returns **index 1**), run
twice: stock control, then with the P1A pool edits applied **in RAM only**:
id 104 (Y slots `i×0x20F000`), id 105 (UV slots 2..8 `i×0x107800`), id 108
(PF-1a 8 bytes at `0x6E12E`) and id 109 (PF-1b cave 12 bytes at `0x557400`).

| | stock | P1A pool edits in RAM |
|---|---|---|
| builder exit | `pc=9D380020` (RET) | `pc=9D380020` (RET) |
| Y slots `TBL+0x0C..` | `9E8FE000, 9EAFC000, 9ECFA000, …` step **`0x1FE000`** | `9E8FE000, 9EB0D000, 9ED1C000, …` step **`0x20F000`** |
| UV slots `TBL+0xE8..` | `9FD67800, 9FE66800, 9FF65800, …` step **`0xFF000`** | `9FD67800, 9FE6F000, 9FF76800, …` step **`0x107800`** |
| at `0x2412A4` (index 1) `R5` | `9EAFC000` = Y slot 1 | **`9EB0D000`** = Y slot 1 (patched) |
| at `0x2412A4` `[R14-0x8]` | `9FE66800` = UV slot 1 | **`9FE6F000`** = UV slot 1 (patched) |

`[emulator]` PF-1 executed **inside the real pool builder**: UV slot 1 =
`0x9FD67800 + 0x107800 = 0x9FE6F000` (the cave at `0x557400` ran from the
patched `CALL @R12` at `0x6E12E`; 0 exceptions/0 tick limit, 8 stub hits).
So the pool edits (ids 104/105 + PF-1 108/109) change the destination
addresses the recorder hands to the `0x2413A8` resize job; slot 0 is the
array base and does not move, slots 1..8 shift by the new strides.
(Index 0 was also run: destinations = `TBL+0x0C` / `TBL+0xE8` in both modes.)


## 2. P1B (1984×1116) patch-id draft — ids 110–115 `[code]`

Added to `docs/bigger-file/7-p1a-patchid-draft.md` ("Addendum 2"). Same base
**P** (PLAY6B); P1B ids replace P1A ids 103–107 (same sites, different values;
they overlap 292 bytes by design and are never combined). Id 108 (PF-1a) is
shared; **id 115** is the P1B cave variant of id 109 at the same site
(`#0x10F400`).

| id | changes | content |
|---|---:|---|
| 110 | 8 | output `07C0 045C`; recompute `C010→C000` ×2; MOV `07C0 045C`; encoder `07C0 0460` |
| 111 | 8 | Y slot strides `i×0x21E800` |
| 112 | 7 | UV slot strides 2..8 `i×0x10F400` (slot 1 via PF-1a 108 + cave 115) |
| 113 | 24 | codec geometry: NV12 `0x32DC00` (6), Y `0x21E800` (8), pitch `0x7C0` (12); includes shared `0x8867A/88/96` |
| 114 | 27 | playback: `tkhd` 1984×1116 accepted (2 compares), visible/coded `1984×1116`/`1984×1120` geometry, luma spans `0x21E800`, nine-picture total `0x1C9BC00`, offsets `i×0x32DC00` |
| 115 | 1 | cave at file `0x517400`: `9F 82 00 10 F4 00 A6 21 C0 4D 97 20` |

Verified in memory: every `orig` matches stock and PLAY6B; **0** overlap with
the 102 existing ids; simulated apply on PLAY6B clean; 75 changes, 338 bytes
covered, 125 bytes changed vs PLAY6B. Recipes: `BF1B-rec` = P + 108,110–113,115;
`BF1B-play` = + 114. `[emulator]` the recompute values give 256/256 at
1984×1116 (WideProof/agent 4); the P1B cave value is a value-only variant of
the emulator-proven PF-1 cave; nothing was built.

## 3. USB read feasibility (ask-first rule) — not feasible under current rules

- `[code]` `tools/usb-read/UsbRead.exe` has `dump <folder> <hexAddress>
  <hexLength>` (0x1000 bytes at a time) and can send only `0xFC01`, `0xFE34`,
  `0xFC02`; it has returned bytes before for `0xE0000`-`0xFFFFF` (resident
  dump) and for port bytes `0x50000118`-`0x5000011B` (button watch), so the
  command itself accepts flash and I/O addresses.
- `[code]` `0xF56DC`-`0xF571F` lies in the resident flash range that was
  already dumped (`local/decoded/resident.bin`): it is `FF` there. A new read
  would only matter if the camera's running main program changes those bytes —
  they are in flash; a write cannot change them, so a re-read is not expected
  to differ (if it still reads `FF`, the mode table is not in that flash
  location).
- `[code]` `0x82A82000` is not in the flash image range (`0x40000`-`0xCBFFFF`);
  whether `0xFE34` returns bytes for that RAM-like address is `[unknown]`
  (never tried). Its usefulness: if the block is copied to RAM at boot, a dump
  of `0x82A82000`-`0x82A88400` in a stock idle state would show it.
- **Rule block:** USB reads are allowed only on **stock firmware without patch
  ids ≥ 53** (except 94/95) and the README forbids flashing an official/older
  file. The camera currently runs `PLAY6B`, which includes ids 100/101/102 and
  older ids ≥53; any current build also contains the recovery hook (id 100 ≥
  53). So there is **no compliant camera state for a USB read today**: making
  one would require flashing official stock (forbidden; removes the hook) or
  an explicit owner waiver. No USB was touched and none is proposed.

## 4. Status

- Destination-buffer link: from `[unknown]` pool to **the `0x6DDCC` pointer
  table at `0x9D290128`** (writers `0x5EEC0`→`0x5F234`→`0x62CDA`→`0x63D52`→
  `0x6E376`/`0x6E38A`); final array selection needs the camera's runtime state
  values.
- P1B ids 110–115 drafted and verified in memory (not applied, not built).
- USB route blocked by the stock-only + hook rules; nothing to gain from
  re-reading `0xF56EC` (already `FF`).

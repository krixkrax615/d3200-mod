# 6 — Follow-up traces: the encoder module, its dispatch, and the recording-job destination

2026-12-28, parent follow-up to `docs/BIGGER-FILE-DESIGN.md` §2.2–2.3 and §3.5.
Read-only static work: no firmware build, SD card, flash, USB, commit or push.
`[code]` = disassembly/bytes; `[emulator]` = quoted harness fact;
`[unknown]` + settling trace otherwise. `mem = file + 0x40000`.

## 1. The encoder driver is part of a RAM-relocated module with no static entry

### 1.1 Module and link base `[code]`

- The block starts at `0xAB000` (zeros until code at `0xAB046`; boundary table
  `0x4490FC`-`0x44913C` lists `0xB1400`, then `0xB1460`, `0xC1460`, ...,
  `0xCD224` — `ENCODER-PROGRAM.md` §1.3). Code continues to `0xB1444`.
- **84 `LDI:32` references to `0x82A8xxxx` (40 distinct targets) inside `0xAB000`-`0xB1400` point into the block's own RAM addresses.**
  Every target maps to a flash address inside the same block with the fixed
  delta `0x829D7000` (RAM = flash + `0x829D7000`; flash `0xAB000` ↔ RAM
  `0x82A82000`):

| flash instruction | RAM target printed | flash body it matches (`target − 0x829D7000`) |
|---|---|---|
| `0xAD302` `JMP @R12` | `0x82A84938` | `0xAD938` |
| `0xAD582` `JMP:D @R12` | `0x82A84548` | `0xAD548` |
| `0xAD5FA`, `0xAD724`, `0xAD890` | `0x82A848C0` | `0xAD8C0` |
| `0xAD73E`, `0xAD74E` | `0x82A846B4` | `0xAD6B4` |
| `0xADE8E` / `0xADEA4` | `0x82A851FE` / `0x82A84DDC` | `0xAE1FE` / `0xADDDC` |

- The module also reads ROM/table addresses `0xF51CC` (`0xAB1FA`, 12-entry
  jump table), `0xF56DC` (`0xAD2E4`, 16 words copied to stack), **`0xF56EC`**
  (`0xAD318`/`0xAD322`, 13-word mode table), `0xF57E4` (`0xADEAE`, 12-entry
  table of the twin driver), and calls resident helpers (`0xE2C34`, `0xE60E0`,
  `0xE58C4` ...) and writes config addresses `0x82001B88`, `0xC745C`, `0xC74A0`,
  `0xC7514`, `0xC7538` ...
- **All those `0xF5xxx` tables are `FF` in the main image and in both resident
  dumps** (`local/decoded/resident.bin`, MD5 `90cb9d799dea84670fadee1299a4812a`):
  `0xF51CC`, `0xF56DC`-`0xF571F` (52 B), `0xF57E4` region are all `FF`. No
  word `0xAD324`/`0xAD332` exists in either dump.
- **No static entry from outside the block exists.** No 4-byte word or `LDI`
  immediate in the main image or resident dump points to any address in
  `0xAB000`-`0xB1400`; the only direct branches into the block come from
  `0xB1404`/`0xB1438` (the next region, branching back to `0xB130C`/`0xB1236`);
  all `0x82A8xxxx` references are inside the block itself. (Raw aligned-word
  scans match random instruction bytes, not pointers.)
- A **twin driver** at `0xADE96`-`0xADFC2` repeats the same case structure
  (width `0x5A0/0x780/0x500/...`, height `0x440/0x200/0x240/0x2D0/...`) but
  writes config `0xC7514`/`0xC7516` and uses table `0xF57E4`; it jumps to RAM
  `0x82A851FE`/`0x82A84DDC`. Same unresolved status.

### 1.2 What this means for the design `[unknown]`

- Whether the camera ever executes this block — copied to `0x82A82000+` or not —
  is **not proven**. Its code is written for a relocated home at `0x82A82000`,
  but nothing in the main image or resident dump copies it there or calls it.
  (Earlier `RESIDENT-CODE.md` §4 already recorded the related "263 computed
  CALL sites / block mystery": the block calls resident helpers whose runtime
  targets did not match the resident image.)
- Therefore **the `0xAD334`/`0xAD33A` edits are proven only as words in this
  block**; whether a camera recording reads them is `[unknown]`. A camera test
  showing "MOV header 1984×1080 but the picture is still 1920-wide scaled" would
  point at this encoder stage (or at a different size setter). The settling
  trace is unchanged: runtime read of `0xF56DC`-`0xF571F` plus a breakpoint at
  `0xAD322`/`0xAD332` (or at the RAM copy `0x82A842C8`/`0x82A84332`) with the
  real dispatch word, or disassembly/RAM dump of `0x82A82000`-`0x82A88400`.
- Consequence for builds: a P1A build including A7/A8 could be a no-op on the
  encoder side; it is still the only size path found in code. Keep A7/A8 in the
  build but treat encoder acceptance as a separately attributed stage (§7.1 of
  the design).

## 2. The recording job builder: where the destination comes from

- `0x240FF8` is the record task function (called once directly from
  `0x240EDA`). Its prologue clears 16 bytes at `0x9D30505C`
  (`0x241068`-`0x241076`, `memset 0x26C1D2`) and 16 bytes at `[R14-0xC]`
  (`0x24107E`-`0x24108A`, same routine, length `0x10`).
- At `0x2412A2`-`0x2412A4` the task does `LD @(R14,-0xC),R5; CALL:D 0x2413A8`.
  The following `LD @(R14,-0x8),R6` at `0x2412A6` is for the next call, not the
  job builder. **`[R14-0xC]` and `[R14-0x8]` are not written anywhere in the
  task function** (no store to those slots in `0x240FF8`-`0x2413A6`; the only
  write is the zeroing memset). The 16-byte area at `[R14-0xC]` is used as an
  output area by helper calls earlier in the task, but the writer of `-0xC`/
  `-0x8` was not identified.
- Inside `0x2413A8`, R5/R6 are pushed by `STM0 (R5,R6)` at entry and then
  immediately overwritten; no load of a destination pointer from R5/R6 appears
  in the body (`0x2413A8`-`0x2415A0`). The source addresses come from the
  picture object: `object+0x18` base, `object+0x1C` = `0x21E800` colour offset,
  `object+0x20` (brightness/colour bases stored at `[R14-0x14]`/`[R14-0x18]`).
  Stack arguments are read at `[R14+0x18]` and `[R14+0x1C]`.
- **Correction to the emulator reading:** the destination addresses
  `0x8E000000` (brightness) and `0x8E1FE000` (colour) printed by `WideProof`
  are the harness's own call seeds (R5/R6 set in `WideProof.java`); they are
  not firmware constants and the job builder's use of R5/R6 is not visible in
  its body. The real destination buffer(s) and the link to the recording frame
  pool (`0x6DFAA`/`0x6E12E` Y/UV slots or elsewhere) remain `[unknown]`.
- Settling trace: emulator run of the real record task `0x240FF8` with helper
  stubs that report the call that writes `[R14-0xC]` (watchpoint on the stack
  slot) and a breakpoint at `0x2412A2`; then trace the pointer back to its pool
  getter. On camera: read the job buffer after the first recording frame.

## 3. Status of the design-document statements

- §2.3 "mode jump table `0xF56EC` is `FF` in the main image and the resident
  dump": confirmed, plus `0xF51CC`/`0xF57E4` and the RAM-relocated base
  `0x82A82000` are new.
- §2.2 "destinations are the harness's seeds": confirmed; the builder body does
  not read R5/R6 as a destination pointer.
- No candidate site or value changes. A7/A8 (`0xAD334`/`0xAD33A`) stay in the
  bank with their `[unknown]` execution status.

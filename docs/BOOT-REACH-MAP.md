# Boot reach map (checkable against patches) — 2026-12-26

Companion to `docs/BOOT-AND-RECOVERY.md`. Full evidence tables:
`docs/boot-study/4-reach-map.md` (item 4) and the other four `docs/boot-study/`
files. All claims tagged `[code]` (disassembly / decoded image / repo tools /
patch DB), `[emulator]` (harness on decoded stock image), `[camera]` (quoted
camera observation), `[doc claim]` (quoted project note, not code proof) or
`[unknown]`. **Strict rule**: no guessing, no assuming; computed calls are not
proof of absence, so this map never says "not reached" — only "reached
[code]" with an exact site, or `[unknown]`.

**Method**: five parallel agents produced the five item files; I re-checked
their key claims against the disassembly, decoded image and patch DB before
merging (corrections in `BOOT-AND-RECOVERY.md` §6). Read-only: no builds, SD
writes, flash, commit/push or USB. Emulator limits `[emulator]`: no kernel,
DMA, external interrupts, real flash/SD or peripherals; partial boot only.

---

## 0. Frame numbers `[code]`

| item | value |
|---|---|
| decoded container | u32 block count at file `0x20` = 2; record 0 at `0x30` (name `a830m0103000.bin`, offset `0x70`, len `0xC0002`), record 1 at `0x50` (`b830104a.bin`, `0xC0072`, len `0xC80000`) |
| CRCs | block0 `CF15` at `0xC0070`, block1 `AD8B` at `0xD40070`; 16 trailing bytes at `0xD40072`–`0xD40081` |
| decoded image | `b830104a.bin` = 13,107,198 B (`0xC7FFFE`) = decoded block1 minus 2 CRC bytes; mem `0x40000`–`0xCBFFFD`; `mem = image_offset + 0x40000 = patch file_offset + 0x40000`; big-endian |
| patch DB | 99 patch sets, 976 changes, all `file_idx=1`, `0x610DA`–`0x995E21`; 0 sites in header/block table, block0, block1 CRC bytes, or `0x40000`–`0x40DFD` |
| MAIN24 | 16 ids (8,24,40,53,54,56,57,58,59,60,61,68,70,90,93,96), 130 sites, all `file_idx=1`, all `orig` byte strings match decoded image (0 mismatches) |
| vector table | `0xDFC00`–`0xDFFFF`, 256 u32, 51 distinct values, 204 = `0x40B4C` (→ `0x40AD6`, endless toggle of `0x5000010C`); `0xDFFFC` = `0x00040000`; `0xDFF80` = `0x42F78`; `0xDFBF0` = `0x3015B8`, `0xDFBF4` = `0x0000042C` |
| task table | `0xD3468`–`0xD3CD3` (77 × 28 B); task 27 word `0xD3754` = `0x00100108`; task 28 `0xD3770` = `0x001230A2`; task 29 `0xD378C` = `0x00126E5A` |
| settings | default copy `0x296C00`–`0x2AF2EF` (`0x186F0` B); RAM `0x9D979D64`, pointer `0x9D9E4294`; flash `0xD40000` / mirror `0xD60000`, "ENDM" at `+0x186EC`; settings RAM `0x9D264000`–`0x9D265FFF` (4,046 static refs, 434 distinct addresses); descriptor table `0x304D0C`–`0x30531B` (97 × 16 B, 8 readers) |
| updater | `0x197C32`–`0x199FFF`; writer source `0x455AC4`–`0x456C23` (`0x1160` B) copied at boot to `0x9DA8EE74`–`0x9DA8FFD3`; CRC routine `0x1A09C8`, table `0x303EA0`–`0x30409F` |
| PTP | `0x356968`–`0x356FE3` (83 × 20 B), dispatcher `0x20C294` stride `0x14`; gate `0x20B714` (72 static calls) |
| UI | MenuText index `0x71DB68`, strings `0x71F4E8`–`0x731F32`, gate `0x357710`; display-tree ROM copy `0x436A94`–`0x449248` → RAM `0x9D313838` |
| card/FAT | `0x164DEC`–`0x16E500`; SD registers `0x64000000` (253 refs); FAT strings `0x28CD94`/`0x28CDB8`/`0x28CDC4` |
| `0xFF` run | `0xD4A38`–`0xDFBEF` (45,496 B, all `FF`); preceding tables `0xD4A2C`/`0xD4A30` |
| resident | `0xE0000`–`0xFFFFF` (131,072 B, all `FF` in the update file); 263 computed CALLs into it (43 targets), 18 resident-table JMPs, pointer word `0xFFBC0` |

---

## 1. Range × context table (condensed; full cells in item 4 §1)

"R" = reached, with exact site in §2. `[unknown]` cells are unanswered, with a
settling test in §4. Context labels (what counts as "updater", "card", "menu")
are `[doc claim]` (`BRICK-SAFETY.md:236-239`,
`USB-FILESYSTEM-MAP.md:196-205`, `switch-study/3-code-space-risk.md:39`);
the instructions inside cells are `[code]`/`[emulator]`.

| # | Range | power-on | menu usable | card handling | update |
|---|---|---|---|---|---|
| 1 | header + block table `0x00`–`0x6F` (container) | `[unknown]` U1 | `[unknown]` U1 | `[unknown]` U1 | `[unknown]` U1; host-tool readers only (`patch-firmware.js:44-54`, `verify-image.py`) `[code]` |
| 2 | block0 `0x70`–`0xC0071` | `[unknown]` U2 | `[unknown]` U2 | `[unknown]` U2 | `[unknown]` U2; `[doc claim]` BRICK-SAFETY:238 MIPS second processor |
| 3 | block1 start `0x40000`–`0x40DFD` | R `[code]` `0x40000`, `0x40060`, `0x40066`, `0x40DFE`, `0x40E2C`, `0x40F02` | R `[code]` `0x1998BC`/`0x1998E4` call boot-range getter `0x40A88` | `[unknown]` | R `[code]` `0x1998BC`/`0x1998E4` |
| 4 | vector/task tables `0xD3468`, `0xDFC00`, `0xDFBF0/4` | R `[code]` `0x40060`, `0x40F02`; `[emulator]` Boot4Reach PC trace | `[unknown]` | `[unknown]` | R `[code]` `0x197E0E`, `0x197E16`, `0x197ECA`, `0x197F2E`, `0x19804E`, `0x198C8E`, `0x198E86`, `0x1996A2`, `0x1996FC` read `0xDFBF0`/`0xDFBF4` |
| 5 | resident `0xE0000`–`0xFFFFF` | `[unknown]` U3; static refs exist (`0xAB046`–`0xB1444`) `[code]` | `[unknown]` U3 | `[unknown]` U3 | `[unknown]` U3; updater steps stop at `0xDFFFF` `[code]` |
| 6 | settings default copy `0x296C00`–`0x2AF2EF` | R `[code]` `0x100230`→`0x1977F8`→`0x1977FE`/`0x1978CA`/`0x1978EA`; `[emulator]` SensorProof | `[unknown]` | `[unknown]` | `[unknown]` |
| 7 | settings RAM `0x9D264000`–`0x9D265FFF` | `[unknown]` U4; no static ref from boot code (computed call not excluded) | R `[code]` 42 refs in `0x212000`–`0x214000`, gate `0x357710` at `0x212ECE`/`0x212F02` | R `[code]` `0x165260` (`0x9D264478`) | R `[code]` 111 refs in updater (`0x197C38`, `0x197C86`, `0x198268`, …) |
| 8 | descriptor table `0x304D0C`–`0x30531B` | `[unknown]` U8/U12 | R `[code]` 8 `LDI:32 #0x00304D0C` sites (`0x1B4E44`…`0x1B5016`); `[emulator]` Boot4Probe | `[unknown]` | R `[code]` `0x1998E4`→`0x1B4FB0`, `0x1B4FBC` |
| 9 | sensor/capture lists `0x9D979D64`, `0x9D9E4294`, flash `0xD40000`/`0xD60000`, ENDM | R `[code]` `0x100230`→`0x1977F8`→`0x197804`/`0x19780A`; `[emulator]` SensorProof | `[unknown]` | `[unknown]` | `[unknown]` |
| 10 | PTP command table `0x356968`–`0x356FE3` | `[unknown]` U7 | `[unknown]` U7 | `[unknown]` U7 | `[unknown]` U7; sole static reader `0x206A18`, called at `0x20C692`/`0x20C69A` `[code]` (context not one of four) |
| 11 | updater `0x197C32`–`0x199FFF` | `[unknown]` U5 | R `[code]` `0x389678`/`0x38967E`; pointer word `0x438DFC` = `0x389676` | `[unknown]` | R `[code]` (self) |
| 12 | writer source `0x455AC4`–`0x456C23` | R `[code]` `0x40A00`/`0x40A0A` (0x1160-byte boot copy) | `[unknown]` | `[unknown]` | R `[code]` `0x4565EC`–`0x4565FA`, `0x45660C` |
| 13 | CRC table `0x303EA0`, routine `0x1A09C8` | `[unknown]` U11 | `[unknown]` U11 | R `[code]` `0x16F0A6`/`0x16F0AC` | R `[code]` 6 pairs in `0x198262`–`0x1984E2`; `[emulator]` Boot4Probe |
| 14 | UI/menu strings/tables (§0) | R `[code]` `0x4099E` copies `0x436A94`→`0x9D313838` | R `[code]` `0x101F56`, `0x3BC4A2`, `0x212ECE`/`0x212F02`, `0x1C3A9A`/`0x1C3ABC` | `[unknown]` | R `[code]` 52 refs into `0x9D264xxx` from `0x389000`–`0x38B000` |
| 15 | card/FAT `0x164DEC`–`0x16E500`, file API `0x1641DC` etc. | `[unknown]` | `[unknown]` | R `[code]` 253 SD-register refs, FAT strings `0x16DBD8`/`0x16DBE8`/`0x16E270` | R `[code]` `0x1988B8`/`0x1988BE`, `0x1988DA`, `0x1988EC`, `0x198B9A`, `0x198BC2`, `0x198C54` |
| 16 | `0xFF` run `0xD4A38`–`0xDFBEF` | `[unknown]` U10 | `[unknown]` | `[unknown]` | `[unknown]`; words `0xDFBF0`/`0xDFBF4` read by updater `[code]` |
| 17 | patch-DB span `0x610DA`–`0x995E21` | `[unknown]` per-site | `[unknown]` per-site | `[unknown]` per-site | `[unknown]` per-site; check rows 1–16 and §2 |

**Totals supporting §2** `[code]`: 4,046 `LDI:32` constants into
`0x9D264000`–`0x9D265FFF` (65 into `0x9D264599`, 104 into `0x9D26459B`, 92
into `0x9D2645BB`, 48 into `0x9D2644D9`, 10 into `0x9D26459A`); 8 into
`0x304D0C`; 13 into `0x1A09C8`; 12 into `0xD3468`; 17 into `0xDFBF0` plus 2
into `0xDFBF4`.

---

## 2. Exact addresses with proven readers — the patch check list `[code]` / `[emulator]`

### 2.1 Power-on / reset path
`0x40000` (first instruction `LDI:32 #0x50000000,R0`; `[emulator]` Boot4Reach:
430 distinct PCs in `0x40000`–`0x40B53`); `0x40060`/`0x40066` (TBR);
`0x405EE`/`0x405F4` (`CALL 0x1E13C0` after status polls `0x40404`, `0x405D6`,
`0x405E6`); `0x40906`/`0x40918` (`0x301138`, `0x15AC44`);
`0x40994`–`0x409B6` (copy `0x436A94`→`0x9D313838`, len `0x127B8`);
`0x409C2`–`0x409DA` (`0x456C24`→`0x680008F0`, 0x20 bytes);
`0x40A00`–`0x40A1C` (0x1160-byte copy `0x455AC4`→`0x9DA8EE74`);
`0x40A3C`/`0x40A42` (`JMP 0x40D46`); `0x40B4C`/`0x40B52`
(`0x40AD6` endless toggle); `0x40F02`–`0x40F20` (task table `0xD3468`,
`CALL @R8` = `0x41BBA`); `0x10022A`/`0x100230` (`0x1977F8`);
`0x1977FE`, `0x197804`, `0x19780A`, `0x197816`, `0x197820`, `0x197822`,
`0x197824`, `0x197830`, `0x197846`, `0x197B00` (loader constants and
`0x243D8C` DMA-queue calls, callback `0x197C22`); `0x40B54`–`0x40CB3`
(syscall table 176 × u16, DFR `DATA:W`; `INT #0x40` gate `0x40CBC`).

### 2.2 Menu usable / settings & UI API
`0x212ECE`/`0x212F02` (gate `0x357710`; function `0x212EC8` also loads
`0x9D26448B`/`0x9D26441E`/`0x9D264419`); `0x212116`, `0x2122F0`, `0x2122FE`,
`0x212B52`, `0x212B60` (`0x9D26447B`, `0x9D2645BB`, `0x9D2645BD`);
`0x101F56`, `0x101FCA`, `0x3BC4A2`, `0x3BC4AA` (MenuText `0x71DB68`);
`0x1C3A9A`/`0x1C3ABC` (`0x30C210`/`0x30C220`);
`0x1B4E44`…`0x1B5016` (8 descriptor readers; `[emulator]` Boot4Probe:
`R32 @0x00304D44 = 0x00000001` at `0x1B4FCA`);
`0x194FBA`/`0x194FC0`, `0x1954A2`/`0x1954A8`, `0x1954EA`/`0x1954F0`,
`0x19582A`/`0x195830` (settings service `0x194E00`–`0x195B40`);
`0x389008`, `0x389044`, `0x389072`, `0x38907C`, `0x38908C` (update-UI refs
into settings RAM); `0x389676`/`0x389678`/`0x38967E` (updater core call;
trigger `[unknown]` U5).

### 2.3 Card handling / FAT + file API
`0x164DEC`, `0x165426`, `0x165442`, `0x1655B8`, `0x1655D4`, `0x16562C`,
`0x1656F4`, `0x1658FE` (SD registers `0x64000000`, 250 such refs; plus
`0x64000280` ×2, `0x64000110` ×1); `0x16DBD8`, `0x16DBE8`, `0x16E270`
(FAT12/16/32 strings); `0x16CF28`, `0x16CE0C`, `0x16D08E`, `0x165CEE`,
`0x165D9C`, `0x165DF6` (computed CALLs to `0x1650AA`, `0x1651FE`, `0x1653A2`,
`0x1653B0`; 167 distinct computed-call targets in the region); `0x165260`
(`0x9D264478`); `0x16EFCE`, `0x16F0A6`/`0x16F0AC` (CRC routine; table read at
`0x1A09D4`/`0x1A09DE`); `0x4104C`, `0x41054`, `0x41072`, `0x4107A`
(`0xD4A2C`/`0xD4A30` count words = 0).

### 2.4 Update / updater & writer
`0x38967E`, `0x38A8EA`, `0x389C4A`, `0x389CD0`, `0x389CE2`, `0x73EEE`,
`0x73F22`, `0x22B276`, `0x2523CE`, `0x185160`, `0x1960F4` (15 distinct
updater targets called from outside the updater); `0x197C52`–`0x197CF8`
(internal dispatcher constants); `0x197E0E`, `0x197E16`, `0x197ECA`,
`0x197F2E`, `0x19804E`, `0x198C8E`, `0x198E86`, `0x1996A2`, `0x1996FC`
(`0xDFBF0`/`0xDFBF4`); `0x198304`/`0x19830A`, `0x1983EA`, `0x198422`,
`0x19844E`, `0x198488`, `0x1984CE` (6 CRC-call pairs in `0x198262`);
`0x1998BC`/`0x1998C2`, `0x19991A`/`0x199920`, `0x199A30`, `0x199A88`
(boot-range getter `0x40A88`); `0x1998DE`/`0x1998E4` (`0x1B4FB0`);
`0x197C38`, `0x197C40`, `0x197C86`, `0x197D78`, `0x197D80`, `0x198268`,
`0x19826E`, `0x198274` (`0x9D265044`, `0x9D265040`, `0x9D264E24`,
`0x9D264E20`); `0x1988B8`/`0x1988BE`, `0x1988DA`, `0x1988EC`, `0x198B9A`,
`0x198BC2`, `0x198C54` (file API `0x1641DC`, `0x164214`, `0x164278`,
`0x164360`); `0x4565D2`–`0x4565FA` (programming steps; `0x40000`, len
`0xA0000`, `CALL 0x45628A`); `0x45660C` (`JMP 0x9DA8F8B4`, RAM writer).

### 2.5 Proven outside the four contexts (kept separate)
`0x206A18` (PTP table getter, called at `0x20C692`/`0x20C69A`);
`0x206A5C`/`0x206A62` (`0x195D5A` inside `0xFC01` handler);
`0x2072DA`/`0x2072E0` → `0x195F62`; `0x2073F4`/`0x2073FA` → `0x19600C`;
`0x1259F8`, `0x125C50`/`0x125C62`, `0x1016A4`, `0x101A86`, `0x1246BA`,
`0x1246C2` (sensor/capture-list pointer readers); 295 `LDI`→computed-call
pairings with constants in `0xE0000`–`0xFFFFF` from `0xAB046`–`0xB1444`
(`0xAC0A2`/`0xAC0A8`→`0xE2C34`, `0xABF1A`/`0xABF20`→`0xE5968`,
`0xABFE8`/`0xABFEE`→`0xE5744`, `0xAD032`→`0xE91D0`,
`0xAD092`→`0xE1E14`, `0xB062E`→`0xEC708`) `[code]`.
`[camera]` `FIRMWARE-FULL-MAP.md:685-687` (USB read checks bytes at `0x63D16`);
`SENSOR-COPY-TEST.md:91-96` (chip 1 sensor, list 8 = 1080p 30 fps).
`[emulator]` `SensorProof <stock> default` ("block at 9D979D64, equal to this
image's default copy: true"), `PlayProof <stock>` (layout `0x6E464`, region 1
used 28.2 MB, three stream-size checks).

---

## 3. "No static reference found (computed call not excluded)" `[code]`

- No static reference from any PTP handler to updater `0x197C32` (sole
  reference `0x389678`) or to a firmware-image write.
- No static reference from boot code `0x40000`–`0x40DFD` into settings RAM
  `0x9D264xxx`, descriptor table `0x304D0C`, or card/FAT code.
- No key / card-file reads in boot region `0x40000`–`0x40820`; no key-combo,
  service/test/factory, UART/serial or debug-port string or driver found;
  560 debug calls go to empty stub `0x197C28`.
- No CRC call in boot region `0x40000`–`0x40DFD`.
- No patch byte inside (traced readers): header/block table, block0, boot code,
  vector/task tables, resident `0xE0000`–`0xFFFFF`, updater, loaders, writer,
  CRC routine/table, descriptor table, PTP command table, codec setup,
  boot-copied UI block `0x436A94`–`0x44924C` (for MAIN24; whole DB has 101
  sites in the settings copy, 16 in English strings, 1 in the PTP table).
- **Heuristic caveat** `[code]`: computed-call pairings come from pairing a
  nearby `LDI:32`/`LDI:20` constant with a later `CALL @Rn`; a register
  reloaded between them can break the pairing. A computed `CALL @Rn` /
  `JMP @Rn`, base+offset address, pointer word in a register, or
  hardware-driven vector fetch is not excluded by any absence of a static
  constant. Watchpoints with 0 accesses are non-observations `[emulator]`.

---

## 4. What would settle each `[unknown]` (U1–U13, from item 4 §4)

U1 header/table boot & update reads: trace `0x199C4C`/`0x199DD6` callers and
their buffer arguments. U2 block0 power-on role: identify the second CPU and
the boot path. U3 resident code: camera USB read of `0xE0000`–`0xFFFFF` and
`0xFFBC0` (not performed). U4 settings RAM pre-menu: camera USB read of
`0x9D264000`–`0x9D265FFF` after power-on without the menu (never with ids ≥53
installed). U5 updater trigger: trace consumers of pointer word `0x438DFC`
and branch conditions in `0x389676`. U6 loader DMA: camera USB read of
`0x9D979D64` after power-on, or DMA-capable emulator. U7 PTP table boot
read: camera USB read of `0x356968` after power-on. U8 descriptor pre-menu:
follow the branch conditions from task 27. U9 menu gate: read `0x357710`
state with/without menu. U10 `0xFF` run runtime use: `[emulator]` Boot4Reach
saw no accesses (non-observation); settle with a card/update camera trace.
U11 boot CRC verification: camera USB read of flash state after a modified
CRC (not performed). U12 task creation order: kernel-capable emulator or
camera USB read of TCB state. U13 `0x438DFC`→`0x389676` conditions: code
trace plus camera state. Camera USB reads are named as **future tests only** —
none was performed in this study.

---

## 5. Doc claims versus disassembly `[doc claim]` / `[code]`

| claim | source | status |
|---|---|---|
| "Firmware version > Update" code and flash writer are part of main program | `BRICK-SAFETY.md:236` | `[doc claim]`; addresses `0x197C32`–`0x199FFF`, writer `0x455AC4` verified `[code]` |
| "Block0 is MIPS code for the second processor" | `BRICK-SAFETY.md:238` | `[doc claim]`; MIPS prefix `3C1ABFC0…` and 597,552 non-FF bytes `[code]` |
| "the start-up area is erased first and written last" | `BRICK-SAFETY.md:240` | `[doc claim]`; code proves `0x40000`–`0xDFFFF` written last at `0x4565EC` `[code]`; "start-up area" definition `[unknown]` |
| "assume the camera cannot be recovered without hardware tools" | `BRICK-SAFETY.md:239` | `[doc claim]` safety convention; unrecoverability and absence of alternatives `[unknown]` |
| "Update button is hidden while USB is connected" | `TESTING.md:59` | `[doc claim]` |
| task 28 waits for event flag `0x1C` bit 4; `0x12692A` sets it from ISR `0x42F78` | `switch-study/3-code-space-risk.md:98-108` | `[doc claim]` plus `[code]` call sites; whether it happens at power-on/menu/card/update `[unknown]` |
| 77 tasks; task table `0xD3468` | `KERNEL-MAP.md` §4, `UI-MENU.md:27` | `[doc claim]`; 77 records × 28 B verified `[code]` |

---

## 6. Patch-check result for MAIN24 (verified `[code]`)

130 sites; 23 inside the settings default copy `0x296C00`–`0x2AF2F0` (ids
54/56/57/59/68) — these are in a range with a proven boot reader (task 27 word
`0xD3754` → `0x100230` → `0x1977F8`). 1 menu collision: id 40 `0x1B2110` via
descriptor record 4 (`0x304D58` = `0x1B489C`) → `0x1B20FA`. No card/update
collision among traced readers — not proof of absence. 72 id-24 sites in
`0x63940`–`0x63D00`; id 96 at `0x63D1A`; 8 id-40 sites in the PTP-handler /
gate region; 4 id-60 menu immediates. Whether the branch conditions along any
of these chains are ever true is `[unknown]`.

**Rules honored**: read-only; no builds, SD writes, flash, commit/push or USB;
emulator harnesses compiled only into `%LOCALAPPDATA%\Temp\opencode\`; every
statement tagged or `[unknown]` with a settling trace.

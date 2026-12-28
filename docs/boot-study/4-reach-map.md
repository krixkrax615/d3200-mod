# Boot-and-recovery study, item 4 — THE MAP: which address ranges are reached

Read-only static study, 2026-12-26. No build, no SD-card write, no flash, no commit/push, no USB.
Only `docs/boot-study/4-reach-map.md` was created in the repo. Emulator harnesses were
compiled **only** into `%USERPROFILE%\AppData\Local\Temp\opencode\boot4-classes\` (sources in
`...\boot4-src\`), never into the repo `[code]`.

## 0. Rules, tags and conventions

**Tags used on every claim below:**

| Tag | Meaning |
|---|---|
| `[code]` | read from `d3200-b1-full.asm`, `decoded-d3200/b830104a.bin`, `tools/d3200-0104-patches.json`, `tools/patch-firmware.js`, `tools/verify-image.py`, `tools/d3200-0104.dfr.txt`, or the decoded stock container |
| `[emulator]` | a harness run on the **decoded stock image** only |
| `[camera]` | camera-observed, quoted from project docs with file + line |
| `[doc claim]` | quoted project docs with file + line; **not a code proof** (see §5) |
| `[unknown]` | not established; §4 names what would settle it |

**Never assert non-reach; never assert absence of callers.** Where a static reference is absent this document
says **"no static reference found (computed call not excluded)"** `[code]`. A computed
`CALL @Rn`/`JMP @Rn`, a base+offset address, a pointer word loaded into a register, or a
hardware-driven vector fetch is **not** excluded by any absence of a static constant `[code]`.

**What "reached [code]" in a table cell means:** there is an exact instruction address — a
call site, an `LDI:32` constant + `LD`/`LDUH`/`ST` reader, or a `CALL`/`JMP` target — that
statically references bytes in that range `[code]`. It does **not** assert that the branch
conditions along the path are ever true `[unknown]`. Cells are `[unknown]` where no such
instruction is attributed to that context. "reached [emulator]" cells quote an actual harness
result on the stock image.

**Context labels are doc conventions, not code proof:** the identification of
`0x197C32`–`0x199FFF` as the updater, of `0x195D5A`/`0x1977F8` as settings loaders, of
`0x164DEC`–`0x16E500` as SD/FAT code, and the existence of the four contexts themselves are
`[doc claim]` (`BRICK-SAFETY.md:236-239`, `USB-FILESYSTEM-MAP.md:196-205`,
`switch-study/3-code-space-risk.md:39`, §5). The addresses and instructions cited inside the
cells are `[code]`/`[emulator]`.

**Address arithmetic** `[code]`: `mem = image_offset + 0x40000 = patch file_offset + 0x40000`;
container file offset = `0xC0072 + file_offset`; ROM data is big-endian. Decoded container:
u32 block count at file `0x20` = 2; record 0 at `0x30` (name `a830m0103000.bin`,
offset `0x70`, length `0xC0002`), record 1 at `0x50` (name `b830104a.bin`,
offset `0xC0072`, length `0xC80000`); block0 CRC `CF15` at `0xC0070`, block1 CRC `AD8B`
at `0xD40070`; 16 trailing bytes `42 4D` + 14 zeros at `0xD40072`–`0xD40081` `[code]`.
`b830104a.bin` = 13,107,198 B (`0xC7FFFE`) = decoded block1 minus its 2 CRC bytes, byte-for-byte
`[code]`; hence the image covers mem `0x40000`–`0xCBFFFD` `[code]`.
`d3200-0104.dfr.txt` declares CODE/DATA ranges; the disassembly has 13 section headers,
e.g. `0x00040000-0x00040B53 (file 0x00000000) as CODE:16`,
`0x00040B54-0x00040CB3 DATA:W`, `0x00040CB4-0x00040D91 CODE:16`,
`0x00040D92-0x00040DFD DATA:L`, `0x00040DFE-0x0008C645 CODE:16`,
`0x000AB046-0x000B1444 CODE:16`, `0x00100000-0x0026D6E5 CODE:16`,
`0x0036DCD2-0x00435E65 CODE:16`, `0x00455A66-0x00456C64 CODE:16` `[code]`.

**Patch-DB frame used in §1/§2** `[code]`: 99 patch sets, 976 changes, all `file_idx=1`,
lowest `file_offset 0x210DA` (`mem 0x610DA`), highest `0x955E21` (`mem 0x995E21`);
0 sites in container header/table, 0 in container block0, 0 in the block1 CRC bytes, 0 below
`mem 0x610DA`, 0 in `0x40000`–`0x40DFD` `[code]`.

**Emulator limits** `[emulator]`: no kernel (µITRON tasks/events/`INT #0x40`), no DMA, no
external interrupts, no real flash/SD card, no sensor/codec/serial peripherals; `INT #0x40`
opcodes are replaced by `NOP` in RAM (2,251 in `WatchProof`, 2,753 in `Boot4Probe`) and
hardware-status polls are crafted. Partial boot only: it cannot prove power-on behaviour
beyond the point reached, and a watchpoint with 0 accesses is **a non-observation**, not
proof of absence `[emulator]`. Results below are `[emulator]` facts about the stock image
under synthetic state, not camera behaviour.

---

## 1. (a) Range × context reach table

"R" is shorthand for **reached**; every R cell carries the exact site. `[unknown]` means the
cell is unanswered; §4 (U1–U13) names the test that would settle it. File offsets in the
first column are decoded-image offsets = patch `file_offset` (mem − `0x40000`); container
offsets are explicit where given.

| # | Range (mem / file / block) | power-on | menu usable | card handling | update |
|---|---|---|---|---|---|
| 1 | **Header + block table**, container file `0x00`–`0x6F` (decoded count `@0x20`, records `@0x30`/`@0x50`) | `[unknown]` (U1) | `[unknown]` (U1) | `[unknown]` (U1) | `[unknown]` (U1). Only *host-tool* readers: `patch-firmware.js:44-54`, `verify-image.py:55-61`, `:184` `[code]`; no firmware reader found `[code]` |
| 2 | **block0**, container file `0x70`–`0xC0071`, len `0xC0002`, CRC bytes `0xC0070/1` | `[unknown]` (U2) | `[unknown]` (U2) | `[unknown]` (U2) | `[unknown]` (U2). `[doc claim]` `BRICK-SAFETY.md:238`: MIPS code for second processor |
| 3 | **block1 start `0x40000`–`0x40DFD`**, image file `0x0`–`0xDFD`; DFR CODE `0x40000-40B53`, DATA:W `40B54-40CB3`, CODE `40CB4-40D91`, DATA:L `40D92-40DFD` | R `[code]` reset path starts at `0x40000` (`9F80 5000 0000 LDI:32 #0x50000000,R0`); `0x40060`, `0x40066`, `0x4099E`, `0x40A0A`, `0x40A3C`. R `[emulator]` `Boot4Reach`: 430 distinct executed PCs here from reset; `WatchProof BOOT` pc `0x40404` after 400000 steps, `BOOT3` pc `0x1E15E2` | `[unknown]` (U12) | `[unknown]` (U12) | R `[code]` `0x1998BC`/`0x1998C2` (`LDI:32 #0x00040A88,R12; CALL @R12`) and `0x19991A`/`0x199920`, inside updater range, call boot-range getter `0x40A88` |
| 4 | **Vector / task tables**: `0xD3468` (77×28 B = `0xD3468`–`0xD3CD3`); vector table `0xDFC00`–`0xDFFFF`; vector word `0xDFF80` = `0x42F78`; `0xDFBF0` = `0x3015B8`, `0xDFBF4` = `0x0000042C` | R `[code]` `0x40060` (`LDI:32 #0x000DFC00,R0`) + `0x40066` (`MOV R0,TBR`); `0x40F02` (`LDI:32 #0x000D3468,R2`) + `0x40F0A` (`LDUH @(R14,0x00),R0`); lookup `0x41E94` called at `0x4160E`, `0x41666`, `0x416BE`, `0x4178E`, `0x417CE` `[code]` | `[unknown]` (U12) | `[unknown]` (U12) | R `[code]` updater reads the two words at `0x197E0E`/`0x197E16` (`LDI:32 #0x000DFBF0,R12`; `LD @R12,R4`), `0x197ECA`, `0x197F2E`, `0x19804E`, `0x198C8E` (`#0x000DFBF4`), `0x198E86`, `0x1996A2`, `0x1996FC`. R `[code]` other readers of `0xDFC00`: `0x1C87F4`, `0x1C8CDE`; of `0xD3468`: `0x1C87E4` (context `[unknown]`) |
| 5 | **Resident range `0xE0000`–`0xFFFFF`**, image file `0xA0000`–`0xBFFFF`; **all 131072 bytes `0xFF`** in decoded image `[code]` | `[unknown]` (U3) | `[unknown]` (U3) | `[unknown]` (U3) | `[unknown]` (U3). Static references **do exist** but their context is unassigned: see §3 |
| 6 | **Settings default copy `0x296C00`**, first block `0x600 + 0x180F0 = 0x186F0` B → `0x296C00`–`0x2AF2EF` (image file `0x256C00`–`0x26F2EF`); next blocks `0x2AF2F0`, `0x2C8DF0`, `0x2E24C0` `[doc claim]` `3-code-space-risk.md:42` | R `[code]` `0x10022A`/`0x100230` (`LDI:32 #0x001977F8,R12; CALL @R12` → start-up loader) → `0x1977FE` (`LDI:32 #0x00296C00,R10`), `0x197B00` (`#0x00296C00,R9`), `0x197830`/`0x19784E` (`#0x00D40000,R5`); attribution of `0x1977F8` to start-up is `[doc claim]` §5 | `[unknown]` (U4/U6) | `[unknown]` (U4/U6) | `[unknown]` (U4/U6). Twin loader proof: R `[emulator]` `SensorProof <stock> default`: "block at 9D979D64, equal to this image's default copy: true"; `Boot4Probe` from `0x195D5A` watching `0x296C00-0x2AF2F0`: 74,983 reads, e.g. `R8 @0x002971FF pc=0x26C1A8` |
| 7 | **Settings RAM block `0x9D264000`–`0x9D265FFF`** (lossless flag `0x9D264599`; `[doc claim]` 51 items `FIRMWARE-FULL-MAP.md:345`) | `[unknown]` (U4); no static reference found from boot code `0x40000`–`0x40DFD` (computed call not excluded) `[code]` | R `[code]` `0x212ECE`/`0x212F02` (`LDI:32 #0x00357710,R9`; `LDUH @(R13,R9),R4`) in the gate function `0x212EC8` which loads `0x9D26448B`, `0x9D26441E`, `0x9D264419` at `0x212ED4`–`0x212EE0`; 42 static refs inside `0x212000`–`0x214000` (e.g. `0x212116`, `0x2122F0`, `0x2122FE`) `[code]` | R `[code]` one static ref in the SD/FAT region: `0x165260` (`LDI:32` into `0x9D264478`); whether the containing function runs during card handling `[unknown]` (U9) | R `[code]` 111 static refs inside `0x197C32`–`0x199FFF`: `0x197C38` (`#0x9D265044`), `0x197C40` (`#0x9D265040`), `0x198268` (`#0x9D264E24`), `0x19826E` (`#0x9D265044`), `0x198274` (`#0x9D264E20`) |
| 8 | **Settings descriptor table `0x304D0C`–`0x30531B`** (97 records × 16 B) | `[unknown]` (U8/U12) | R `[code]` 8 `LDI:32 #0x00304D0C` sites: `0x1B4E44`, `0x1B4E8A`, `0x1B4EE4`, `0x1B4F12`, `0x1B4F54`, `0x1B4FBC`, `0x1B4FEC`, `0x1B5016`; accessor `0x1B4E2A` called at `0x194FC0`, `0x1B4F02` at `0x1954A8` and `0x1954F0`, `0x1B4E82` at `0x195830`; `0x1B4E44`+`0x1B4E4E` (`ADD R0,R8`) index the records. R `[emulator]` `Boot4Probe` start `0x1B4FB0`, R4=3: `R32 @0x00304D44 = 0x00000001 pc=0x1B4FCA` | `[unknown]` (U9) | R `[code]` `0x1998DE`/`0x1998E4` (`LDI:32 #0x001B4FB0,R12; CALL:D @R12`, inside updater) → `0x1B4FBC` (`LDI:32 #0x00304D0C,R6`), `0x1B4FCA` (`LD @(R13,R6),R0`); 5 updater callers of `0x1B4FB0` |
| 9 | **Sensor/capture lists**: RAM `0x9D979D64`, pointer cell `0x9D9E4294`, flash `0xD40000` / mirror `0xD60000`, "ENDM" `0x454E444D` at `+0x186EC` | R `[code]` `0x100230` → `0x1977F8` → `0x197804` (`#0x9D979D64,R8`), `0x19780A` (`#0x9D9E4294,R9`), `0x197816` (`#0x00D40000,R0`), `0x197820` (`ST R8,@R9`), `0x197822` (`LD @(R13,R0),R0`), `0x197824` (`#0x454E444D,R1`), `0x197830`/`0x19784E` (`0x243D8C` copy-queue calls). R `[code]` twin `0x195D5A`: `0x195D5C`, `0x195D62`, `0x195D68`, `0x195D6E`, `0x195D7C`, `0x195D90` (`#0x600,R6`), `0x195DAE` (`#0x180F0,R6`), `0x195E0E`–`0x195E26` (ROM-default fallback) | `[unknown]` (U6) | `[unknown]` (U6) | `[unknown]` (U6). R `[code]` list readers `0x1259F8`, `0x125C50` (`LDI:32 #0x9D9E4294,R8`), `0x125C62` (`LD @R8,R0`), `0x1016A4`/`0x101740` etc.; context `[unknown]` (U6) |
| 10 | **PTP command table `0x356968`–`0x356FE4`** (83 × 20 B = 1660 B) | `[unknown]` (U7) | `[unknown]` (U7) | `[unknown]` (U7) | `[unknown]` (U7). R `[code]` sole static reader `0x206A18` (`LDI:32 #0x00356968,R4; RET`), called at `0x20C692` and `0x20C69A` (USB/PTP region, context `[unknown]`). 1 patch site (id 28) in this range `[code]` |
| 11 | **Updater `0x197C32`–`0x199FFF`** (image file `0x157C32`–`0x159FFF`) | `[unknown]` (U5) | R `[code]` `0x389678`/`0x38967E` (`LDI:32 #0x00197C32,R12; CALL @R12`) inside function `0x389676`; the pointer word `0x438DFC` holds `0x389676` `[code]`; what triggers that entry `[unknown]` (U5) | `[unknown]` (U9) | R `[code]` same call site `0x38967E`; 15 distinct updater functions called from outside (e.g. `0x38A8EA` → `0x198262`, `0x389C4A` → `0x197DE8`, `0x73EEE` → `0x197E26`); 173 `LDI` constants pointing into the range `[code]` |
| 12 | **Flash-writer source `0x455AC4`–`0x456C23`** (`0x1160` B, inside DFR CODE `0x455A66`–`0x456C64`); last programming step `0x4565EC`–`0x4565FA` | R `[code]` `0x40A00` (`LDI:32 #0x00001160,R13` length), `0x40A0A` (`LDI:32 #0x00455AC4,R1` source), `0x40A10` (`#0x9DA8EE74,R0` dest), `0x40A18` (`LDUH @(R13,R1),R12`), `0x40A1C` (`STH R12,@(R13,R0)`); identical reload loop `0x40A94`/`0x40A9E`/`0x40AAC`/`0x40AB0` | `[unknown]` (U12) | `[unknown]` (U12) | `[unknown]` for the ROM bytes themselves (no static reference found from updater code; computed call not excluded) `[code]`. R `[code]` the copied writer's last step: `0x4565EC` (`LDI:20 #0x40000,R4`), `0x4565F0` (`#0x90000000,R5`), `0x4565F6` (`#0xA0000,R6`), `0x4565FA` (`CALL 0x0045628A`); `0x45660C` jumps to RAM `0x9DA8F8B4` |
| 13 | **CRC table `0x303EA0`–`0x30409F`** (512 B; first words `0000 1021 2042 3063`) and **routine `0x1A09C8`–`0x1A09F0`** | `[unknown]` (U11) | `[unknown]` (U11) | R `[code]` `0x16F0A6`/`0x16F0AC` (`LDI:32 #0x001A09C8,R12; CALL:D @R12`) inside `0x16EFCE`, in the file-API region `[doc claim]` `USB-FILESYSTEM-MAP.md:215-227`; → `0x1A09D4` (`LDI:32 #0x00303EA0,R13`), `0x1A09DE` (`LDUH @(R13,R0),R0`) | R `[code]` 6 call sites of `0x1A09C8` inside updater: `0x19830A`, `0x1983F0`, `0x198428`, `0x198454`, `0x19848E`, `0x1984D4`, with the matching `LDI:32 #0x001A09C8,R12` at `0x198304`, `0x1983EA`, `0x198422`, `0x19844E`, `0x198488`, `0x1984CE`; function `0x198262` called at `0x38A8EA`. R `[emulator]` `Boot4Probe` start `0x1A09C8`, R4=8, R5=`0x9D381000`: 8 reads `R16 @0x00303EA0 pc=0x1A09DE`. Settings callers `0x196356`/`0x19635C`, `0x196364`/`0x19636A`, `0x1974F2`, `0x197500`, `0x19756E`, `0x1975A6` `[code]` (context `[unknown]`) |
| 14 | **UI/menu strings and tables**: MenuText index `0x71DB68`, strings `0x71F4E8`–`0x731F32`, DialText `0x71D724`, TableText `0x71CB0C`; gate `0x357710`; display-tree ROM copy `0x436A94`–`0x449248` → RAM `0x9D313838`; BFT `0x437478`; tables `0x30C210`/`0x30C220` | R `[code]` `0x40994` (`LDI:32 #0x000127B8,R13` length), `0x4099E` (`#0x00436A94,R1` ROM source), `0x409A4` (`#0x9D313838,R0` RAM dest), `0x409AC` (`LD @(R13,R1),R12`), `0x409AE` (`ST R12,@(R13,R0)`) in the reset path; also `0x409C2` (`#0x00456C24,R1`) → `0x680008F0` | R `[code]` gate reader `0x212ECE`/`0x212F02`; MenuText index readers `0x101F56`/`0x101FCA`, `0x3BC4A2`/`0x3BC4AA`; tables `0x1C3A9A` (`#0x0030C210`), `0x1C3ABC` (`#0x0030C220`). 16 patch sites in English strings (`0x71F4E8`–`0x731F32`), ids 18/19/20 `[code]` | `[unknown]` (U8/U9) | `[unknown]` (U8) |
| 15 | **Card/FAT driver region `0x164DEC`–`0x16E500`** (SD host `0x164DEC`–`0x16C75C`; FAT detect `0x16C75C`–`0x16E500`; neighbouring file API `0x1641DC`, `0x164214`, `0x164278`, `0x164360`, `0x16C9E6`–`0x17E072` `[doc claim]` §5) | `[unknown]` (U9) | `[unknown]` (U9) | R `[code]` `0x164DEC` (`LDI:32 #0x64000000,R6`) and 252 further `LDI:32` refs to `0x64000000`/`0x64000110`/`0x64000280` (253 total); FAT-type string readers `0x16DBD8` (`#0x0028CDC4`), `0x16DBE8` (`#0x0028CDB8`), `0x16E270` (`#0x0028CD94`); 167 distinct computed-call targets inside the region, e.g. `0x16CF28` → `0x1650AA`, `0x16CE0C` → `0x1651FE`, `0x165CEE` → `0x1653A2` | R `[code]` updater calls the neighbouring file-API entries at `0x1988B8`/`0x1988BE` (`#0x001641DC,R12; CALL:D @R12`), `0x1988EC` → `0x164214`, `0x1988DA` → `0x164278`, `0x198B9A` → `0x164360`. **Into `0x164DEC`–`0x16E500` itself: no static reference found (computed call not excluded), 0 `LDI` constants and 0 direct `CALL`s from updater code** `[code]` (U9) |
| 16 | **`0xFF` run `0xD4A38`–`0xDFBEF`**, 45,496 B, every byte `0xFF` `[code]` (image file `0x94A38`–`0x9FBEF`); preceding tables `0xD4A2C`/`0xD4A30`; following words `0xDFBF0`/`0xDFBF4`, vector table `0xDFC00` | `[unknown]` (U10); `[emulator]` `Boot4Probe` from reset, 1M steps crafted: 0 accesses (non-observation) | `[unknown]` (U10) | `[unknown]` (U10) | R `[code]` `0x4565EC`–`0x4565FA` programming step with `0x40000` + length `0xA0000` (covers `0x40000`–`0xDFFFF`, hence this run); R `[code]` `0x4104C` (`LDI:32 #0x000D4A2C,R2`; `0x41054` `LDUH @(R14,0x00),R0`) and `0x41072` (`#0x000D4A30,R2`; count word `0x0000` → loop returns at `0x4105C`/`0x41082`). Runtime read/checksum/instruction fetch of the run `[unknown]` (U10) |
| 17 | **Patch-DB span `0x610DA`–`0x995E21`** (image file `0x210DA`–`0x955E21`), 976 sites in 94 distinct 4 KiB buckets `[code]` | `[unknown]` (U4/U11) for arbitrary site; per-site reach must be checked against rows 1–16 and §2 | `[unknown]` | `[unknown]` | `[unknown]`. Proven-relevant sub-ranges: 101 sites in `0x296C00`–`0x2AF2EF` (ids 9, 52, 54, 55, 56, 57, 59, 63, 65, 68, 72, 73 …), 16 in English strings, 1 (`id 28`) in PTP table; 0 in boot code, task/vector tables, resident range, descriptor table, updater, writer source, CRC table/routine, menu gate, card/FAT region, `0xFF` run `[code]` |

**Totals supporting §2** `[code]`: 4,046 `LDI:32` constants into `0x9D264000`–`0x9D265FFF`
(434 distinct target addresses); 65 into `0x9D264599`, 104 into `0x9D26459B`, 92 into
`0x9D2645BB`, 48 into `0x9D2644D9`, 10 into `0x9D26459A`; 8 into `0x304D0C` (§2);
13 into `0x1A09C8`; 12 into `0xD3468`; 17 into `0xDFBF0` plus 2 into `0xDFBF4` `[code]`.
The vector table `0xDFC00`–`0xDFFFF` has 256 u32 words, 51 distinct values, 204 equal to
the default `0x00040B4C` (others e.g. `0x00040CBC`, `0x00040D3A`, `0x00041386`,
`0x0004370A`) `[code]`.

---

## 2. (b) Exact addresses with proven readers or callers — the patch check list

Grouped by context. Every line is `[code]` unless tagged `[emulator]` or `[camera]`+doc quote.
"site" = the instruction address that reads/calls; "target" = the address reached.

### 2.1 Power-on / reset path

| Site | Instruction / proof | Reaches |
|---|---|---|
| `0x40000` | `9F80 5000 0000 LDI:32 #0x50000000,R0` — first instruction of decoded block1; `[emulator]` `Boot4Reach` starts here, 430 distinct PCs in `0x40000`–`0x40B53` | reset code region |
| `0x40060`, `0x40066` | `LDI:32 #0x000DFC00,R0`; `MOV R0,TBR` — vector table base | `0xDFC00` |
| `0x405EE`, `0x405F4` | `LDI:32 #0x001E13C0,R12`; `CALL @R12` (after hardware-status polls `0x40404`, `0x405D6`, `0x405E6`) `[emulator]` `Boot4Reach` first PC in `0x100000-0x26D6E5` = `0x1E13C0` | `0x1E13C0` |
| `0x40906`, `0x40918` | `LDI:32 #0x00301138,R0`; `#0x0015AC44,R1` | `0x301138`, `0x15AC44` |
| `0x40994`–`0x409B6` | length `0x127B8`, ROM `0x436A94`, RAM `0x9D313838`, `LD @(R13,R1),R12` at `0x409AC`, `ST` at `0x409AE` | `0x436A94`–`0x449248` UI/menu data |
| `0x409C2`–`0x409DA` | `0x456C24` → `0x680008F0`, `0x20` bytes | `0x456C24` |
| `0x40A00`–`0x40A1C` | `0x1160`-byte copy `0x455AC4` → `0x9DA8EE74` (`0x40A0A`, `0x40A18`, `0x40A1C`); reload twin `0x40A94`–`0x40AB0` (`0x40A9E`, `0x40AAC`) | `0x455AC4`–`0x456C23` writer source |
| `0x40A3C`, `0x40A42` | `LDI:32 #0x00040D46,R0`; `JMP @R0` | `0x40D46` |
| `0x40B4C`, `0x40B52` | `LDI:32 #0x00040AD6,R13`; `JMP @R13` — watchdog vector word, `0x40AD6` loops on `0x5000010C` | `0x40AD6` |
| `0x40F02`–`0x40F20` | `LDI:32 #0x000D3468,R2`; `LDUH @(R14,0x00),R0` at `0x40F0A`; `CALL @R8` at `0x40F1E` (`0x41BBA`) | task table `0xD3468` |
| `0x10022A`, `0x100230` | `LDI:32 #0x001977F8,R12`; `CALL @R12` — start-up loader chain `[doc claim]` `3-code-space-risk.md:39`, `switch-study/3-code-space-risk.md:133` | `0x1977F8` → `0x296C00`, `0x9D979D64`, `0xD40000` |
| `0x1977FE`, `0x197804`, `0x19780A`, `0x197816`, `0x197820`, `0x197822`, `0x197824`, `0x197830`, `0x197846`, `0x197B00` | loader constants and copy-queue calls `0x243D8C` with callback `0x197C22` | `0x296C00`, `0x9D979D64`, `0x9D9E4294`, `0xD40000`, `0x454E444D` |
| `0x40B54`–`0x40CB3` | syscall table (176 × u16 offsets) declared `DATA:W` in DFR; `INT #0x40` gate vector `0x40CBC` `[doc claim]` `FIRMWARE-FULL-MAP.md:259-267`; `[code]` `[emulator]` harnesses NOP 2,251–2,753 `0x1F40` opcodes because the emulator cannot execute `INT #0x40` | kernel syscall path |

### 2.2 Menu usable / settings & UI API

| Site | Instruction / proof | Reaches |
|---|---|---|
| `0x212ECE`, `0x212F02` | `LDI:32 #0x00357710,R9`; `LDUH @(R13,R9),R4`; function `0x212EC8` also loads `0x9D26448B`/`0x9D26441E`/`0x9D264419` | gate `0x357710` + settings RAM |
| `0x212116`, `0x2122F0`, `0x2122FE`, `0x212B52`, `0x212B60` | `LDI:32` constants into `0x9D26447B`, `0x9D2645BB`, `0x9D2645BD` (42 refs in `0x212000`–`0x214000`) | settings RAM |
| `0x101F56`, `0x101FCA`, `0x3BC4A2`, `0x3BC4AA` | `LDI:32 #0x0071DB68,R7/R12`; `LD @R7,R0` / `LD @R12,R0` | MenuText index `0x71DB68` |
| `0x1C3A9A`, `0x1C3ABC` | `LDI:32 #0x0030C210,R12`; `#0x0030C220,R12` inside `0x1C3A7E` (callers `0x15B968`, `0x184A10`, `0x184AD4`, `0x1C4486`, `0x1DAC98` `[doc claim]` `3-code-space-risk.md:133`) | tables `0x30C210`/`0x30C220` |
| `0x1B4E44`, `0x1B4E4A`, `0x1B4E4E`, `0x1B4E8A`, `0x1B4EE4`, `0x1B4F12`, `0x1B4F54`, `0x1B4FBC`, `0x1B4FCA`, `0x1B4FEC`, `0x1B5016` | `LDI:32 #0x00304D0C` + `LSL #4` index + `LD @(R13,R6),R0`; get/set/commit accessors `0x1B4E2A`, `0x1B4F02`, `0x1B4E82` | `0x304D0C`–`0x30531B` |
| `0x194FBA`/`0x194FC0`, `0x1954A2`/`0x1954A8`, `0x1954EA`/`0x1954F0`, `0x19582A`/`0x195830` | `LDI:32` + `CALL` into the three accessors, from settings service `0x194E00`–`0x195B40` `[doc claim]` `FIRMWARE-FULL-MAP.md:351-354` | `0x304D0C` indirectly |
| `0x1B4FCA` | `[emulator]` `Boot4Probe` start `0x1B4FB0`, R4=3: `R32 @0x00304D44 = 0x00000001 pc=0x1B4FCA` | descriptor record |
| `0x389008`, `0x389044`, `0x389072`, `0x38907C`, `0x38908C` | 52 static refs into `0x9D264xxx` in the update-UI region `0x389000`–`0x38B000` (e.g. `0x9D26415F`, `0x9D264120`, `0x9D2645BB`) | settings RAM |
| `0x389676`/`0x389678`/`0x38967E` | `LDI:32 #0x00197C32,R12`; `CALL @R12` — pointer word `0x438DFC` holds `0x389676` `[code]`; trigger `[unknown]` (U5) | updater `0x197C32` |

### 2.3 Card handling / FAT + file API

| Site | Instruction / proof | Reaches |
|---|---|---|
| `0x164DEC`, `0x165426`, `0x165442`, `0x1655B8`, `0x1655D4`, `0x16562C`, `0x1656F4`, `0x1658FE` | `LDI:32 #0x64000000` (250 such refs), plus `0x64000280` (2), `0x64000110` (1) = 253 total | SD host registers |
| `0x16DBD8`, `0x16DBE8`, `0x16E270` | `LDI:32 #0x0028CDC4` / `#0x0028CDB8` / `#0x0028CD94` ("FAT12   ", "FAT16   ", "FAT32   " strings at `0x28CDC4`, `0x28CDB8`, `0x28CD94`) | FAT type strings |
| `0x16CF28`, `0x16CE0C`, `0x16D08E`, `0x165CEE`, `0x165D9C`, `0x165DF6` | computed `CALL` sites to `0x1650AA`, `0x1651FE`, `0x1653A2`, `0x1653B0`; 167 distinct computed-call targets inside `0x164DEC`–`0x16E500` | card/FAT code |
| `0x165260` | single static `LDI:32` ref into `0x9D264478` from the card/FAT region | settings RAM |
| `0x16EFCE`, `0x16F0A6`, `0x16F0AC` | function + `LDI:32 #0x001A09C8,R12`; `CALL:D @R12`; CRC table read at `0x1A09D4`/`0x1A09DE` | CRC routine + table |
| `0x4104C`, `0x41054`, `0x41072`, `0x4107A` | `LDI:32 #0x000D4A2C,R2` / `#0x000D4A30,R2`, `LDUH` count words = `0x0000` at `0xD4A2C`/`0xD4A30`; `BN:D` returns at `0x4105C`/`0x41082` | tables preceding the `0xFF` run |

### 2.4 Update / updater & writer

| Site | Instruction / proof | Reaches |
|---|---|---|
| `0x38967E`, `0x38A8EA`, `0x389C4A`, `0x389CD0`, `0x389CE2`, `0x73EEE`, `0x73F22`, `0x22B276`, `0x2523CE`, `0x185160`, `0x1960F4` | 15 distinct updater targets called from outside `0x197C32`–`0x199FFF`: `0x197C32`, `0x198262`, `0x197DE8`, `0x197E26`, `0x1986D6`, `0x199F7A`, `0x199F8C` etc. | updater range |
| `0x197C52`, `0x197C5E`, `0x197C68`, `0x197C8C`, `0x197CA0`, `0x197CAE`, `0x197CC2`, `0x197CD6`, `0x197CE4`, `0x197CF8` | dispatcher `LDI:32` constants to internal updater functions (`0x1986E0`, `0x197D6C`, `0x199C34`, `0x1987F8`, `0x198F30`, `0x198DC6`, …) | updater internals |
| `0x197E0E`, `0x197E16`, `0x197ECA`, `0x197F2E`, `0x19804E`, `0x198C8E`, `0x198E86`, `0x1996A2`, `0x1996FC` | `LDI:32 #0x000DFBF0` / `#0x000DFBF4` and `LD @R12,R4` | words `0xDFBF0`/`0xDFBF4` |
| `0x198304`/`0x19830A`, `0x1983EA`, `0x198422`, `0x19844E`, `0x198488`, `0x1984CE` | six `LDI:32 #0x001A09C8,R12` + `CALL:D @R12` pairs inside `0x198262` | CRC routine `0x1A09C8`, table `0x303EA0` |
| `0x1998BC`/`0x1998C2`, `0x19991A`/`0x199920`, `0x199A30`, `0x199A88` | `LDI:32 #0x00040A88,R12`; `CALL @R12` (4 updater callers) | boot-range getter `0x40A88` |
| `0x1998DE`/`0x1998E4` | `LDI:32 #0x001B4FB0,R12`; `CALL:D @R12` | descriptor accessor → `0x304D0C` |
| `0x197C38`, `0x197C40`, `0x197C86`, `0x197D78`, `0x197D80`, `0x198268`, `0x19826E`, `0x198274` | `LDI:32` into `0x9D265044`, `0x9D265040`, `0x9D264E24`, `0x9D264E20` (111 refs in updater) | settings RAM |
| `0x1988B8`/`0x1988BE`, `0x1988DA`, `0x1988EC`, `0x198B9A`, `0x198BC2`, `0x198C54` | `LDI:32 #0x001641DC` etc. + `CALL:D @R12` | file-API entries `0x1641DC`, `0x164214`, `0x164278`, `0x164360` |
| `0x4565D2`–`0x4565FA` | programming steps `0x4565D2`/`0x4565E4` (`0x100000`, `0x900C0000`, `0xBC0000`) and `0x4565EC`/`0x4565F6`/`0x4565FA` (`0x40000`, `0xA0000`, `CALL 0x45628A`) | flash program `0x40000`–`0xDFFFF` (incl. the `0xFF` run) |
| `0x45660C` | `LDI:32 #0x9DA8F8B4,R12`; `JMP @R12` — RAM copy of the writer | RAM execution (no real flash in emulator) |

### 2.5 Context not one of the four (kept separate, still [code]/[emulator]/[camera])

- `[code]` `0x206A18` → `0x356968` (PTP table getter), called at `0x20C692`/`0x20C69A`;
  `[camera]` `FIRMWARE-FULL-MAP.md:685-687`: "Read-only USB read via
  `tools/usb-read/UsbRead.exe` (only `0xFC01`/`0xFE34`/`0xFC02`) … check bytes at
  `0x00063D16` = `C0-C4-F0-0C-C1-E4-F0-0A` exact"; `[doc claim]`
  `FIRMWARE-FULL-MAP.md:372-384` names `0xFC01` → `0x206A2A`, `0xFC02` → `0x206AFA`,
  `0xFE34` → `0x20ADEA`, `0xFC32`/`0x2072E0` "write settings to flash — never send".
- `[code]` `0x206A5C`/`0x206A62` (`LDI:32 #0x00195D5A,R12; CALL @R12`) inside the `0xFC01`
  handler; `0x2072DA`/`0x2072E0` → `0x195F62`; `0x2073F4`/`0x2073FA` → `0x19600C`.
- `[emulator]` `SensorProof <stock> default`: settings loader `0x195D5A` produced "block at
  9D979D64, equal to this image's default copy: true", and capture modes 0/4/5/6 gave
  chip-1 lists `rows 2..4019`, `314..3707`, `304..3719`, `2..4019`; `[camera]`
  `SENSOR-COPY-TEST.md:91-96`: "Camera-confirmed: chip 1 is the sensor (or controls its
  readout), registers 0x16-0x18 are the first and last row, list 8 is used for 1080p 30 fps,
  and value-only changes can control it."
- `[emulator]` `PlayProof <stock>` ran layout routine `0x6E464`: "region 1 used 1C3C800 of
  4000000 (28.2 MB of 64.0), fits: true"; the three stream-size checks accepted 1,519,088 and
  3,145,728 B groups, rejected 4,514,107+ `[emulator]`.
- `[code]` `0x1259F8`, `0x125C50` (`LDI:32 #0x9D9E4294,R8`), `0x125C62` (`LD @R8,R0`),
  `0x1016A4`, `0x101A86`, `0x1246BA`, `0x1246C2` — sensor/capture list pointer readers.
- `[code]` 295 `LDI`→computed-call pairings with constants in `0xE0000`–`0xFFFFF`
  from `0xAB046`–`0xB1444` (211 `CALL:D`, 63 `CALL`, 21 `JMP`; 84 without `CALL:D`),
  61 distinct pairing targets, 116 distinct `LDI` constants in the resident range plus
  `0xC727C`–`0xC7AAC` (69 + 47); e.g. `0xAC0A2`/`0xAC0A8` → `0xE2C34` (79 such pairings),
  `0xABF1A`/`0xABF20` → `0xE5968`, `0xABFE8`/`0xABFEE` → `0xE5744`,
  `0xAD032` → `0xE91D0`, `0xAD092` → `0xE1E14`, `0xB062E` → `0xEC708`; 69 distinct
  constants in the resident range and 47 constants in `0xC727C`–`0xC7AAC` from that region.

**Heuristic caveat** `[code]`: the "computed-call pairings" above come from pairing a nearby
`LDI:32/LDI:20` constant in the same register with a later `CALL @Rn`; they were verified by
window dumps for the sites quoted in §2.4, but a register reloaded between the two can
produce a false pairing (example: `0x197E0E` loads `0xDFBF0` into R12, `0x197E18` reloads R12
with `0x19942E`, `0x197E1E` calls `0x19942E`; the real `0xDFBF0` read is `0x197E16`).
Window-verified sites are preferred.

---

## 3. (c) "No static reference found / computed call not excluded" — absence cannot be proven

Every line here is `[code]` plus `[unknown]`; none is a claim of absence of execution.

1. **Container header/block table** `[code]`: no static reference found in the FR disassembly
   (it is an update-*file* structure, read by `patch-firmware.js:44-54` and
   `verify-image.py:55-61`, `:184` on the host). Whether camera firmware parses it during an
   update `[unknown]` (U1). Computed/file-offset access not excluded.
2. **block0** `[code]`: no static reference found in the FR disassembly; `[doc claim]`
   `BRICK-SAFETY.md:238` says MIPS code for the second processor. Its reach and role on the
   camera `[unknown]` (U2).
3. **Updater trigger** `[code]`: pointer word at `0x438DFC` = `0x389676`, and `0x38967E`
   calls `0x197C32`; **no static reference found** to `0x438DFC` or to the constant
   `0x389676` anywhere in `d3200-b1-full.asm` (only the label line at `0x389676` itself), and
   no `LDI` constant into the surrounding `0x438000`–`0x439FFF` region. Computed
   base+offset table access not excluded. What triggers the entry `[unknown]` (U5).
4. **`0xD4A38`–`0xDFBEF` `0xFF` run** `[code]`: 45,496 bytes all `0xFF`; no `LDI:32`
   constant into the run other than the boundary `0xDFBF0` (17 sites); the first 512 bytes
   `0xD4A38`–`0xD4C37` have **no** aligned u32 word in the image pointing into them.
   However `[code]` `LDI:20` constants numerically inside the run **do exist**: `0xDC000`
   (`0x64BA8`), `0xD5000` (`0x1EE05C`, `0x1EE440`, `0x1EEA70`, `0x1F231C`), `0xD5001`
   (`0x1EE124`), `0xD6012` (`0x3EB118`, `0x3EB17A`, `0x3EB2DA`), `0xD7813`
   (`0x3EB148`, `0x3EB2AE`), `0xD8552` (`0x36E49E`); 119 aligned u32 words at even image
   offsets also have values numerically inside the run (e.g. `0x2941A8` → `0xD8680`,
   `0x294498` → `0xD7280`, `0x356712` → `0xD9D26`, `0xA8E26A` high end). Their role as
   addresses, sizes or data is `[unknown]` (U10); a runtime read, checksum or instruction
   fetch of the run `[unknown]` (U10). `[emulator]` `Boot4Probe` from reset, 1M steps with
   crafted polls: 0 accesses in `0xD4A38`–`0xDFBEF` (non-observation, partial boot).
5. **Resident `0xE0000`–`0xFFFFF`** `[code]`: 631 `LDI` constants numerically inside it
   (many are sizes such as `0x00100000` and `0xF4240`), 295 `LDI`→computed
   `CALL`/`CALL:D`/`JMP` pairings with a target inside it (84 if `CALL:D` is excluded),
   61 distinct pairing targets, and 69 distinct `LDI` constants referenced from
   `0xAB046`–`0xB1444`. So the range **is** statically referenced; which of the four contexts
   reaches it `[unknown]` (U3), and the bytes are all `0xFF` in the update file so the
   emulator cannot execute them `[emulator]`. `[emulator]` `Boot4Probe` from reset, 1M steps
   crafted: 0 reads/writes/instruction fetches in `0xE0000`–`0xFFFFF` (non-observation).
6. **Updater → card/FAT driver region** `[code]`: 0 `LDI` constants and 0 direct `CALL`
   targets in `0x164DEC`–`0x16E500` from `0x197C32`–`0x199FFF`; conversely 0 `LDI`
   constants from the card/FAT region into the updater. Computed calls not excluded; whether
   the update's file read reaches the SD/FAT driver `[unknown]` (U9).
7. **Card/FAT region → updater / vector tables / menu tables** `[code]`: no static reference
   found into `0x197C32`–`0x199FFF`, `0x304D0C`, `0x356968` or `0x71DB68` from
   `0x164DEC`–`0x16E500`; computed calls not excluded (U9, U12).
8. **Boot code → settings RAM / descriptor / PTP / updater / writer-RAM** `[code]`: 0
   `LDI:32` constants into `0x9D264000`–`0x9D265FFF` from `0x40000`–`0x40DFD`; from outside
   the boot range, 690 `LDI` constants numerically in `0x40000`–`0x40DFD` (23 distinct
   targets), most `LDI:20 #0x40000`-style values whose role is `[unknown]`. The verified
   functional one is `0x40A88` (`LDI:32 #0x68000A24,R12; RET:D`), called at `0x74304`,
   `0x74312`, `0x1004F8`, `0x100902`, `0x100950`, `0x1998C2`, `0x199920` etc. (U12).
9. **Runtime integrity check** `[code]`: the CRC-16 routine `0x1A09C8` and table `0x303EA0`
   have proven call sites (§2.3/§2.4), but what data each call covers (`R4` length, `R5`
   source) is not traced here; whether anything checks the program in flash at runtime
   `[unknown]` (U11). `[doc claim]` `3-code-space-risk.md:148` states the same.
10. **Emulator non-observations** `[emulator]` (not proof of absence): `Boot4Reach` 1M steps
    from reset with crafted polls reached `pc=0x1E1C08` with 1,149 distinct PCs total
    (430 in `0x40000`–`0x40B53`, 719 in `0x100000`–`0x26D6E5`); sites `0x40A0A`, `0x40F02`,
    `0x42F78`, `0x195D5A`, `0x1977F8`, `0x197C32`, `0x198262`, `0x19634A`, `0x16EFCE`,
    `0x1A09C8`, `0x206A18`, `0x212ECE`, `0x4565EC`, `0x6E464`, `0x41E94` were **not hit**
    in that partial run. `Boot4Probe` from reset, 1M steps crafted, watching
    `0xD3468`–`0xDFFFF`: 0 accesses; `WatchProof BOOT`: "LIMIT after 400000 steps
    pc=0x040404"; `WatchProof BOOT3`: "LIMIT after 400000 steps pc=0x1E15E2", both with
    "reads=0 writes=0 instruction-fetches=0" for the watched event-table range. These are
    bounded by hardware-status polls the emulator cannot satisfy and by the NOP-ed
    `INT #0x40` `[emulator]`, so they cannot establish that any range is unused.

---

## 4. (d) What would settle each [unknown]

Camera USB reads below are **named as future tests subject to approval only — not performed**.
Emulator runs on the decoded stock image are allowed; their limits are in §0.

| ID | Unknown | What would settle it |
|---|---|---|
| U1 | Header/block table read by firmware (row 1) | `[code]` static trace of the update-file parser through `0x1641DC`/`0x164214`/`0x164278`/`0x164360` → `0x197C32`; `[emulator]` updater harness with synthetic card data and a watchpoint on the file-API functions (no real flash/DMA in emulator); future camera USB read of the card file structure while stock firmware is idle, subject to approval — quoted as `[doc claim]` `SAFETY-HEADROOM-AUDIT.md:156`: "whether the updater checks the CRCs, the 0x20 header bytes, or anything else is [unknown]" |
| U2 | block0 role/reach (row 2) | `[code]` disassemble decoded container bytes `0x70`–`0xC0071` as MIPS and search for FR-side handshakes; future camera USB read of second-processor state, subject to approval. `[doc claim]` `BRICK-SAFETY.md:238` is not code proof |
| U3 | resident `0xE0000`–`0xFFFFF` (row 5) | `[camera]` future approved USB read of `0xE0000`–`0xFFFFF` **on stock firmware only** to obtain the resident code, then `[code]` disassemble it; `[doc claim]` `INFERENCE-AUDIT.md:98` (B4) names "Trace the resident code at `0xE0000`-`0xFFFFF` or a second updater path". `[emulator]` cannot settle it: region blank, no real flash |
| U4 | power-on attribution of `0x100230` → `0x1977F8` and start-up copies (rows 6, 7, 9) | `[emulator]` full boot harness past `0x1E1C08` (needs hardware-poll models + kernel stub, not present); `[code]` follow the branch conditions from task 27 entry `0x100108` (`[doc claim]` `3-code-space-risk.md:133`); future approved camera USB read of `0x9D979D64`/`0x9D9E4294`/`0x9D264xxx` right after power-on. `[doc claim]` `SENSOR-COPY-TEST.md:104-105`: the loader "runs at every start-up and copies by DMA, which the emulator cannot run" |
| U5 | updater trigger via `0x438DFC` → `0x389676` → `0x197C32` (row 11) | `[code]` find the reader of the `0x438Dxx` pointer table (computed base+offset not excluded); `[emulator]` synthetic event-state harness calling `0x389676`; `[camera]` future approved observation of Setup → Firmware version → Update on stock firmware only. `[doc claim]` `3-code-space-risk.md:140`: "what triggers that entry was not traced" |
| U6 | sensor/capture lists at power-on / menu / card / update (row 9) | `[doc claim]` `3-code-space-risk.md:119-126` gives the exact read-only test: after power on without live view, connect USB and read `0x9D1E5935`–`0x9D1E5937`, repeat after opening the menu and after writing to the card; any nonzero byte = task 28 woke. Named as a **future test subject to approval**; the update screen cannot be open with USB connected, and the emulator cannot settle it (no kernel/external interrupts). `[camera]` `SENSOR-COPY-TEST.md:91-96` already proves the lists are used in live view/video |
| U7 | PTP table in the four contexts (row 10) | `[code]` trace callers of `0x206A18` / `0x20C692`; `[camera]` future approved USB command trace on stock firmware. `[camera]` `FIRMWARE-FULL-MAP.md:685-687` proves `0xFC01`/`0xFE34`/`0xFC02` ran on the camera during a USB read, but that is a USB session, not menu/card/update |
| U8 | UI/menu strings and descriptor table execution conditions (rows 8, 14) | `[emulator]` `MenuProof.java` / `DescMatchProof.java` with synthetic menu state (`[doc claim]` `FIRMWARE-FULL-MAP.md:355-358`: "Menu/MenuEl array base for 1.04 is not pinned"); future approved camera observation after a same-length menu-label change; `[code]` branch-condition audit along the `0x1C3A74` chains (`[doc claim]` `3-code-space-risk.md:133-138`) |
| U9 | card/FAT region during an update; file-API → driver link (rows 7, 8, 15) | `[code]` static trace from `0x1641DC`/`0x164214`/`0x164278`/`0x164360` into `0x164DEC`–`0x16E500`, allowing computed calls; `[emulator]` updater harness with synthetic card state (no real flash/DMA); `[doc claim]` `3-code-space-risk.md:141`: "Card code was not identified or traced" |
| U10 | `0xFF` run runtime read/checksum/instruction fetch (row 16) | `[doc claim]` `INFERENCE-AUDIT.md:105` (B11): "Its staged ladder; emulator alone cannot prove instruction fetch"; `[doc claim]` `3-code-space-risk.md:171-180` staged ladder steps 0–4; `[code]` role audit of the `LDI:20` constants and u32 words listed in §3.4; future approved camera step-ladder test. `[emulator]` cannot prove instruction fetch from this range |
| U11 | runtime CRC / flash verification (row 13) | `[code]` argument audit of `R4`/`R5` at each `0x1A09C8` call site (`0x16F0AC`, `0x19635C`, `0x19636A`, `0x19830A`, …); `[emulator]` watchpoint run with crafted arguments; future approved camera test of a build with recomputed CRCs. `[doc claim]` `SAFETY-HEADROOM-AUDIT.md:155-158` |
| U12 | vector/task tables and boot-range getters at menu/card/update (rows 3, 4, 12) | `[code]` caller-chain audit of `0x41E94`, `0x1C87E4`, `0x1C87F4`, `0x1C8CDE`, `0x40A88` (computed calls not excluded); `[emulator]` synthetic kernel-state harness (kernel not emulated) |
| U13 | "Update button hidden while USB connected" | `[doc claim]` `BRICK-SAFETY.md:149`: "no camera record or code address was found … Not proven"; `TESTING.md:65` same. Would need a `[camera]` future approved observation on stock firmware, or `[code]` a static USB-state gate trace. Rule stays: unplug USB first `[doc claim]` `BRICK-SAFETY.md:147` |

---

## 5. (e) Doc claims versus disassembly

**Disassembly/decoded-image/tool facts (`[code]`, `[emulator]`) used as answers above:**
all addresses, instruction bytes, constants, copy loops, call sites, counts and patch-DB
statistics in §1–§3, plus the emulator results in §0/§1/§2/§3.

**The following are `[doc claim]` (quoted doc + line), NOT code proof:**

| Doc + line | Quote / claim | Status here |
|---|---|---|
| `BRICK-SAFETY.md:34-41` | "Header + block table \| file `0x00`–`0x6F`"; "**block0 (BOOT)** \| file `0x70`, length `0xC0002` → ends `0xC0072`"; "**block1 (main)** \| file `0xC0072`, length `0xC80000`"; "`mem = block_offset + 0x40000`" | verified byte-for-byte by `[code]` (§0), but the doc is a claim, not the proof |
| `BRICK-SAFETY.md:23` | "**Correction 2026-12-26:** … It is not proven for data read at start-up, by the menu, the card driver or the updater … Treat such a change as able to make the camera unrecoverable." | project convention `[doc claim]`; motivates this map |
| `BRICK-SAFETY.md:236-240` | "The 'Firmware version > Update' code and the flash writer are part of the main program (block1: `0x197C32`-`0x199FFF`, writer copied to RAM from `0x455AC4`)"; "The update file leaves `0xE0000`-`0xFFFFF` blank, and main code calls into that range"; "Block0 is MIPS code for the second processor"; "assume the camera cannot be recovered without hardware tools" | the **context labels** and the resident-code existence are `[doc claim]`; the call sites, blank bytes and copy loop are `[code]` (§1 rows 5, 11, 12) |
| `BRICK-SAFETY.md:149`, `TESTING.md:65` | "no camera record or code address was found for 'the Update button is hidden while USB connected'. Not proven" / "'Update button is hidden while USB connected' is not proven (no record found)" | `[doc claim]`; U13 |
| `BRICK-SAFETY.md:151`, `TESTING.md:77-79` | "Recovery is **not** proven if a flash leaves the main program unable to reach the Update menu"; "No value patch on this camera has left it unrecoverable so far" | `[doc claim]`; no camera read performed here |
| `KERNEL-MAP.md:186` | "`0xD3468` \| **Tasks** \| `0xE1`, `0xE7`, `0xE9` \| `LDI:32 #0xD3468; CALL 0x41E94` (id lookup)" | `[doc claim]`, supported by `[code]` `0x40F02`, `0x41834`, `0x418B8`, `0x41940`, `0x41A5A`, `0x41AD2`, `0x41B20`, `0x41BF8`, `0x41CEA`, `0x41DA0`, `0x41E5C`, `0x1C87E4` and lookup `0x41E94` |
| `UI-MENU.md:103-106` | "### (d) Menu visibility gate — `0x357710` … Read by gate function `FUN_501d2ec8` @ `0x1D2EC8` (conditional on RAM flags `0x9D26448C&0x40`, `0x9D264420==0xE1`, `0x9D26441E==3 && 0x9D264419&2`, …)" | `[doc claim]`. `[code]` finds **no** static reference to `0x357710` at `0x1D2EC8`; the one reader is `0x212ECE`/`0x212F02` in function `0x212EC8`, which loads `0x9D26448B`, `0x9D26441E`, `0x9D264419`. Address discrepancy recorded, not resolved `[unknown]` (U8) |
| `UI-MENU.md:64` | "RAM-copied data block: **ROM `0x436A8C` → RAM `0x9D313830`, size `0x127B8`**" | `[doc claim]`; `[code]` boot loop uses `0x436A94` → `0x9D313838`, length `0x127B8` (`0x40994`, `0x4099E`, `0x409A4`) |
| `UI-MENU.md:92-101` | English MenuText/HelpText/DialText/TableText tables and blobs | `[doc claim]`; `[code]` readers `0x101F56`, `0x3BC4A2` of `0x71DB68`, 16 patch sites in `0x71F4E8`–`0x731F32` |
| `FIRMWARE-FULL-MAP.md:372-384` | "**PTP command table `0x356968`–`0x356FE4`**: 83 Nikon service commands × 20 B … `0xFC01` enter service mode (`0x206A2A`): reloads settings block (`0x195D5A`)"; "`0xFC32` and handler `0x2072E0` write settings to flash — never send" | `[doc claim]`; `[code]` verifies 1660 B, `0x206A18` getter, `0x206A62` → `0x195D5A`, `0x2072E0` → `0x195F62`, `0x2073FA` → `0x19600C` |
| `FIRMWARE-FULL-MAP.md:685-690` | "Read-only USB read via `tools/usb-read/UsbRead.exe` (only `0xFC01`/`0xFE34`/`0xFC02`) … check bytes at `0x00063D16` = `C0-C4-F0-0C-C1-E4-F0-0A` exact `[camera]`. **Camera was idle**" | `[camera]` quoted (doc-reported camera observation); used only in §2.5, not as a power-on/menu/card/update answer |
| `FIRMWARE-FULL-MAP.md:745-750`, `:771-779` | "`WatchProof` `BOOT`/`BOOT2`/`BOOT3` ran from reset `0x40000` … Boot is blocked by **hardware-status polls** the emulator cannot satisfy" | `[emulator]` doc-quoted; re-run here as `[emulator]` `WatchProof BOOT`/`BOOT3` and `Boot4Reach` |
| `FIRMWARE-FULL-MAP.md:291-302` | kernel object tables `0xD3468` (77×28), `0xD3CF4`, `0xD42C8`, `0xD480C`, `0xD4968`; "Interrupt vector table `0x000DFC00` (256 entries, default `0x00040B4C`)" | `[doc claim]`; `[code]` `0x40B4C` holds `LDI:32 #0x00040AD6,R13` (immediate `0004 0AD6`), `0xDFC00` has 204/256 words `00040B4C`, `0xDFF80` = `00042F78` |
| `USB-FILESYSTEM-MAP.md:196-227` | "Register block `0x64000000` … — 253 accesses, exclusively from code `0x00164DEC–0x0016C75C`"; "Card-mount / FAT-type detection … `0x0016C75C–0x0016E500`"; "The FS layer is a **message-box server**" | `[doc claim]`; `[code]` verifies 253 `LDI:32` refs, FAT string readers `0x16DBD8`/`0x16DBE8`/`0x16E270`, `INT #0x40` at `0x164352` |
| `USB-FILESYSTEM-MAP.md:186` | "**Correction 2026-12-26:** an operation table for the vendor commands **is** in ROM: at `0x356968`, entries `fc01` (handler `0x206A2A`), `fc02` (handler `0x206AFA`)" | `[doc claim]`; `[code]` `0x356968` bytes `fc01 0000 … 00206a2a`, `fc02 … 00206afa` |
| `ISP-EEPROM-MAP.md:292-303` | "Boot load \| `0x195D5A` \| if flash `0xD40000+0x186EC` == `0x454E444D` ('ENDM') → `memcpy` … else fall back to the ROM default at `0x296C00` (size `0x6A530`)"; "**For the 97 menu settings (`0x9D264xxx`): [unknown]**" | `[doc claim]`; `[code]` verifies `0x195D6E`, `0x195D7C`, `0x195D7E`, `0x195D90` (`0x600`), `0x195DAE` (`0x180F0`); different block-size figures across docs are not reconciled `[unknown]` |
| `SENSOR-COPY-TEST.md:9-13`, `:91-96`, `:104-105` | "`tools/fr-harness/SensorProof.java` … With a stored copy in flash, mode 4 sends the stock rows 314 to 3707"; "Camera-confirmed: chip 1 is the sensor …"; "that code runs at every start-up and copies by DMA, which the emulator cannot run" | `[emulator]`/`[camera]` and `[doc claim]` quoted; re-run here `[emulator]` `SensorProof <stock> default` |
| `switch-study/3-code-space-risk.md:10`, `:21-32`, `:25-27`, `:39-46`, `:111-126`, `:140-149` | "a run of 45,496 bytes of `0xFF` at `0xD4A38`-`0xDFBF0` with no reference found"; "No `LDI:32` constant into the rest of the run was found"; "two words at `0xDFBF0` (read by code, including the updater)"; "`0x1977F8` and `0x195D5A` copy `0x296C00`"; "No other root was found for any of them"; "Card code was not identified or traced"; "a CRC-16 routine at `0x1A09C8` (table `0x303EA0`) is called from `0x16EFCE` … (`0x19634A`) … (`0x198262`)" | `[doc claim]`/study-reported `[code]`; each re-checked `[code]` here. **One addition** `[code]`: `LDI:20` constants numerically inside the `0xFF` run do exist (§3.4), so "no reference found" must be read as "no `LDI:32` constant", with computed access still not excluded |
| `SAFETY-HEADROOM-AUDIT.md:130-160`, `:144-149`, `:241-244` | "XOR-decrypting … gives a 13,893,762 B (`0xD40082`) plaintext"; "`decoded-d3200/b830104a.bin` … is **exactly block1 minus its 2 CRC bytes**"; "no DB patch reaches below `mem 0x610DA`"; "whether the updater checks the CRCs … is `[unknown]`" | `[doc claim]` verified by `[code]` in §0/§1; the CRC-check question is U11 |
| `INFERENCE-AUDIT.md:98`, `:105`, `:106`, `:107` | B4 "Trace the resident code at `0xE0000`-`0xFFFFF` or a second updater path"; B11 "Its staged ladder; emulator alone cannot prove instruction fetch"; B12 "Trace USB paths to `0x19600C`/`0x195F62`"; B13 "Trace whether `0x9D26459A` is saved to flash" | `[doc claim]`; adopted as U3, U10, U12, U11 respectively |
| `CROP-SWITCH-STUDY.md:23` | "45,496 bytes of `0xFF` at `0xD4A38`-`0xDFBF0` \| disassembly, reported" | `[doc claim]`; `[code]` confirms all-`0xFF` for `0xD4A38`–`0xDFBEF` (45,496 B) |
| `TESTING.md:62`, `:77-79` | "Menu → Setup → Firmware version → Update"; "No value patch on this camera has left it unrecoverable so far" | `[doc claim]` procedure/report; not a code proof of any range |

---

## 6. Summary (key proven facts and key unknowns)

**Proven** `[code]`: block1 is file `0xC0072`, len `0xC80000`; `b830104a.bin` = block1
minus its 2 CRC bytes at `0x40000`. All 976
patch sites are `file_idx=1`, `0x610DA`–`0x995E21`; 0 in header/block0/boot code, 101 in
`0x296C00`–`0x2AF2EF`, 16 in English strings, 1 in the PTP table `[code]`.
Reset code `0x40000` sets TBR to `0xDFC00` (`0x40060`), reads the task table `0xD3468`
(`0x40F02`), copies `0x436A94`→`0x9D313838` (`0x4099E`) and `0x455AC4`→`0x9DA8EE74`
(`0x40A0A`) `[code]`. `0x100230` calls start-up loader `0x1977F8`, which reads `0x296C00`,
`0x9D979D64`, `0xD40000` `[code]`. Menu gate `0x357710` is read at `0x212F02`; descriptor
table `0x304D0C` has 8 readers and is reached from updater at `0x1998E4`; settings RAM
`0x9D264xxx` has 4,046 static refs (111 in updater, 42 in UI, 1 in card/FAT) `[code]`.
Updater core `0x197C32` is called at `0x38967E`; it reads `0xDFBF0`/`0xDFBF4`, calls CRC
routine `0x1A09C8` 6 times, and calls file API `0x1641DC` etc. `[code]`. The writer's last
programming step is `0x4565EC`–`0x4565FA` (`0x40000`, len `0xA0000`) `[code]`.
Card/FAT region has 253 SD-register refs and 3 FAT-string readers `[code]`.
`[emulator]`: `SensorProof` proved `0x195D5A` loads `0x296C00` into `0x9D979D64`;
`Boot4Probe` proved `0x303EA0` reads at `0x1A09DE` and `0x304D44` at `0x1B4FCA`;
`PlayProof` ran `0x6E464`; `WatchProof`/`Boot4Reach` ran partial boot from `0x40000`.
`[camera]` quoted (`FIRMWARE-FULL-MAP.md:685-687`, `SENSOR-COPY-TEST.md:91-96`) proves USB
service commands and sensor list 8 on the camera, not in these four contexts.

**Unknown** `[unknown]`: updater trigger (no static reference found to `0x438DFC`/`0x389676`;
computed call not excluded, U5); resident `0xE0000`–`0xFFFFF` contents/role (U3); runtime
read/checksum/instruction fetch of the `0xFF` run (U10); whether the update's file read
reaches `0x164DEC`–`0x16E500` (U9); runtime CRC coverage over flash (U11); power-on
attribution of the task-27 chain (U4); menu/card/update use of vector/task tables (U12).
Emulator limits: no kernel, no DMA, no external interrupts, no real flash; partial boot only.
Camera USB reads are named as future tests subject to approval, not performed.

# Item 5 — Start-up reachability proof for the playback fix (2026-12-27)

**Assignment**: prove that every changed code byte (and any new code) for the
1080p24 64 Mbps playback fix is unreachable at start-up and does not run at
power-on, in the menu, in card handling or in the updater; prove it runs only
during playback. Read-only reachability study: no firmware build, no SD card,
no flash, no USB, no commit/push. Only this file was created in the repo;
harnesses and logs live only in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent5\`.

**Tags**: `[code]` = disassembly / decoded image / patch DB / repo tool;
`[emulator]` = harness run on real bytes; `[camera]` = quoted camera observation
(none new in this study); `[doc claim]` = quoted project note; `[unknown]` =
unproven, with a settling test; `[guess]` = explicitly a guess (not used as an
answer). `[inference]` is never used as an answer here. **Strict rule**: no
guessing or assuming; computed calls are not proof of absence, so every absence
statement below is "no static reference found (computed call not excluded)".
Never promote `[emulator]` or `[doc claim]` to `[camera]`.

**Sources read**: `docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`,
`docs/RECOVERY-HOOK-DESIGN.md` §§1.3/1.4, `docs/PLAYBACK-1080-GROUP6.md`,
`docs/FIX-64MBPS-PLAYBACK.md`, `docs/PLAYBACK-CODEC-MAP.md` §1,
`docs/FIRMWARE-FULL-MAP.md`, `docs/PATCHES.md`, `docs/BRICK-SAFETY.md`,
`docs/RECOVERY-DEEP.md` §7; `d3200-b1-full.asm` (1,132,808 lines;
mem = file offset + `0x40000`, address column 8 hex digits, fixed columns:
address 0–7, bytes 10–23, text from 25); decoded stock
`b830104a.bin`; BASE build `firmware/recovery/main24-hook-main-program.bin`;
`tools/d3200-0104-patches.json`; `local/disasm/resident.asm`.

---

## 0. Frame numbers, verified `[code]`

| item | value |
|---|---|
| decoded stock image | 13,107,198 B (`0xC7FFFE`), MD5 `55b8abee663ea747d254bff270ee95b1`; mem `0x40000`–`0xCBFFFD` |
| BASE `MAIN24_HOOK` image | 13,107,200 B (`0xC80000`), MD5 `a16c0fcc6224b3322467eaaaa1429702`; last 2 bytes `60 AD` |
| BASE-vs-stock diff | 2,496 bytes in 931 runs, file `0x023D1A`–`0x3E9A97` (mem `0x063D1A`–`0x429A97`); full list `agent5/base-diff.txt` |
| hook (patch 100) | file `0x95C00`–`0x95C2B` (mem `0xD5C00`–`0xD5C2B`): 44 bytes `9F82 5000 0219 ... 9701`; all 44 differ from stock `FF` |
| vector (patch 100) | file `0x9FFFC` (mem `0xDFFFC`): stock `00 04 00 00`, BASE `00 0D 5C 00` (2 bytes changed: `0x9FFFD`, `0x9FFFE`) |
| patch 96 | file `0x023D1A`: `C1 E4` → `C0 F4`, i.e. mem `0x63D1A` `LDI:8 #0x1E,R4` → `#0x0F,R4`; already in BASE `[code]` |
| recorder leaf | BASE file `0x023D16` = `C0 C4` (`LDI:8 #0x0C,R4`), unchanged from stock `[code]` |
| parsed disassembly | 1,083,826 instruction/data lines at fixed columns; 13 `Disassembly of` section headers; 48,922 blank-line basic blocks; 99,631 direct branch/call refs, 102,684 `; 0x` annotations, 398,723 `#imm` constants |
| forbidden regions | boot code mem `0x40000`–`0x40DFD` (file `0`–`0xDFD`); hook `0xD5C00`–`0xD5C2B` (file `0x95C00`–`0x95C2B`); vector word `0xDFFFC` (file `0x9FFFC`); `0xE0000` and up (file `0xA0000` up) |

**The fix's changed bytes**: all candidate sites below are stock bytes in the
BASE image (diff intersection 0 for every candidate except `0x63D1A`, which is
patch 96 already present, and patch 100's own hook/vector) `[code]`. So this
study proves the scope of *new* changes relative to BASE; agent C may extend the
exact byte set. No candidate range overlaps any forbidden region `[code]`
(checked pair-wise; 14/14 disjoint).

**Census definition `[code]`**: for each byte range `R` (mem coordinates) we
enumerate (1) direct `CALL`/`CALL:D`/`JMP`/`BRA`/`Bcc` targets in the
disassembly text, (2) `; 0xADDR` annotations on `CALL @Rn`/`JMP @Rn` lines
(computed calls with a statically known target), (3) `LDI:8/20/32 #imm`
constants (includes the `LDI:32 #addr,Rn` + `CALL @Rn` pairings), (4) aligned
32-bit big-endian words anywhere in the decoded image whose *value* falls in
`R` (data/vector/task/jump tables), and (5) the same word census at every byte
offset (unaligned). Caller class = the region the caller site lies in
(`[doc claim]` boundaries from `BOOT-REACH-MAP.md` §2, `BRICK-SAFETY.md`,
`FIX-64MBPS-PLAYBACK.md`, `PLAYBACK-CODEC-MAP.md`) plus the reconstructed
containing function start from blank-line blocks (`func_start`, `[code]`).
Full logs: `census.log`, `ref-callers.log`, `context-census.log`,
`callers.log`, `freespace.log`, `freegaps.log`, `emulator-boot-reach*.log`.

---

## 1. (a) Static scope proof

### 1.1 Reverse census: FROM each context INTO all candidate ranges `[code]`

Every disassembly line in each context code region was checked for a direct
target, `; 0x` annotation, `#imm` constant **and** the aligned BE32 word at its
own file offset pointing into any candidate range:

| context code region (mem) | lines | static refs into candidate ranges |
|---|---|---|
| boot code `0x40000`–`0x40DFD` | 1,162 | **0** |
| kernel/task start `0x40DFE`–`0x40FFF` | 206 | **0** |
| start-up loader `0x1977F8`–`0x197C31` | 327 | **0** |
| task-27 entry `0x100000`–`0x101000` | 1,511 | **0** |
| updater `0x197C32`–`0x199FFF` | 3,552 | **0** |
| writer source `0x455AC4`–`0x456C23` | 1,802 | **0** |
| update-UI `0x389000`–`0x38B000` | 3,108 | **0** |
| card/FAT `0x164DEC`–`0x16E500` | 14,672 | **0** |
| file API `0x1641DC`–`0x1644FF` | 351 | **0** |
| menu API `0x212000`–`0x214000` | 3,093 | **0** |
| settings service `0x194E00`–`0x195B40` | 1,348 | **0** |
| descriptor readers `0x1B4E00`–`0x1B5100` | 335 | **0** |
| MenuText refs `0x101F00`–`0x102000`, `0x3BC400`–`0x3BC500`, `0x1C3A00`–`0x1C3B00` | 299 | **0** |

**No static reference found (computed call not excluded)** from any of the four
forbidden contexts into any candidate changed byte range `[code]`.

A wider control: into the whole playback core `0x65000`–`0x90000`, those same
context regions contain **0 direct branch/call refs and 0 `; 0x` computed-call
annotations**; only 15 `LDI:20` numeric immediates (`#0x80000`/`#0x90000`
etc., e.g. `0x10090E`, `0x456528`, `0x166D9C`–`0x16BC20`) and 3 word values
that are really two adjacent halfword opcodes at `0x2138AC`/`0x213A0A`/
`0x213A2C` were counted; none is a call or a reference into a candidate range
`[code]`.

### 1.2 Per-range census and caller classification `[code]`

Counts are (direct / annotation / immediate / aligned BE32 word / every-offset
BE32 word). "caller regions" uses the labels in §0; the full site-by-site list
with `func_start` is Appendix A.

| candidate changed byte range (mem) | direct | ann | imm | word32 | all-offset | caller classification |
|---|---|---|---|---|---|---|
| recorder leaf `0x63D16`–`0x63D17` (`C0C4`→`C064`) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| patch-96 site `0x63D1A`–`0x63D1B` (already `C0F4` in BASE) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| validator `0x6FC62`–`0x6FC9A` | 1 | 0 | 0 | 19 | 19 | 1 direct `0x6FC70 BNC:D 0x6FC80` (playback-core); 19 words = jump table `0xD2C60`–`0xD2CA8` (tables region) |
| acceptance `0x6FC6A` (`A540`) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| acceptance `0x6FC6C` (`C13C`) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| jump table `0xD2C60`–`0xD2CA8` | 0 | 0 | 1 | 0 | 1 | `0x6FC74 LDI:32 #0x000D2C60,R12` (playback-core, validator dispatch block `0x6FC5E`) |
| word `0xD2C78` (index 6) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| word `0xD2C84` (index 9) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| neighbour `0xD2CAC`–`0xD2CCB` | 0 | 0 | 2 | 1 | 2 | `0x70DAA`/`0x71054 LDI:32` (playback-core); 1 word at file `0x31056` |
| audio `0x67736`–`0x67860` | 24 | 0 | 1 | 0 | 3 | 24 intra-function branches in `0x67084`-area playback-core; 1 immediate (other) and 3 additional unaligned word coincidences |
| buffers `0x6E4C2`–`0x6E4F0` | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** |
| size-check span `0x70C82`–`0x71174` | 37 | 13 | 13 | 19 | 94 | 71/82 refs playback-core, 8 tables, 3 other (`ref-callers.log`) |
| capacity span `0x709E6`–`0x710A0` | 57 | 19 | 19 | 29 | 117 | 107/124 playback-core, 8 tables, 9 other |
| window `0x888BE`–`0x888E4` | 1 | 0 | 0 | 0 | 2 | `0x888AA BNE 0x888CE` (playback-core, function `0x88886`) |
| reader `0x7185A` | 1 | 0 | 0 | 0 | 0 | `0x7173A CALL:D 0x7185A` (decode_ent inner loop, playback-core) |
| decode_cc `0x71A18` | 0 | 1 | 1 | 0 | 1 | `0x692B4 LDI:32 #0x71A18,R12` + `0x692BA CALL @R12` (movie-ctl task bootstrap `0x69290`) |
| getter `0x89E54` | 0 | 1 | 1 | 1 | 1 | `0x6A842`/`0x6A848` (playback-core, `0x6A81C` chain) |
| layout `0x6E464` | 0 | 1 | 1 | 1 | 1 | `0x6F782`/`0x6F788` (playback-core, function `0x6F780`) |
| hook `0xD5C00`–`0xD5C2B` (must not be touched) | 0 | 0 | 0 | 0 | 0 | **no static reference found (computed call not excluded)** in the stock-image census; in BASE the *only* aligned BE32 word whose value is in the hook range is the vector `0xDFFFC = 0x000D5C00` (file `0x9FFFC`); reached by the resident `JMP @R1` (`[emulator]` tick 340), see §2 |
| vector `0xDFFFC` | 0 | 0 | 0 | 0 | 2 | only 2 unaligned word coincidences (`0x23F2AA`, `0x45B31E`); proven consumers §2 |

**Exact-site census `[code]`** for the 4-byte immediate operands that the fix
would actually change — `0x6E4C4`, `0x6E4D4`, `0x6E4E2`, `0x6E4F0`,
`0x709E8`, `0x70ACA`, `0x70C28`, `0x70DF8`, `0x710A2`, `0x70C84`, `0x70F58`,
`0x71174`, `0x888C0`, `0x888E2`, and the 2-byte operands `0x70C82`, `0x70F56`,
`0x71172`, `0x888BE`, `0x888E0` — each has **0 direct, 0 annotation,
0 immediate, 0 aligned-word, 0 any-offset-word references**; "no static
reference found (computed call not excluded)" `[code]`. These bytes are reached
only by instruction execution falling through from their containing playback
functions, whose own entry references are listed in §3 and Appendix A.

**Function ownership of the referencing callers `[code]`**:
- `0x6FC74` (`LDI:32 #0xD2C60,R12`), `0x6FC7A LSL #2,R13`, `0x6FC7C LD @(R13,R12),R12`, `0x6FC7E JMP @R12` are the validator's dispatch inside `0x6FC5E` (function `0x6FB5C`, entered by `0x6FB40 BNE 0x6FB5C`); the 19 table words are `0x0006FC80`/`0x0006FC9A` entries at `0xD2C60`–`0xD2CA8`.
- `0x70DAA LDI:32 #0x000D2CAC,R12` (function `0x70D42`) and `0x71054 LDI:32 #0x000D2CBC,R12` are the trick-play dispatcher; table `0xD2CAC`–`0xD2CC8` holds 8 targets `0x70DB6`…`0x7106C`.
- `0x7173A CALL:D 0x7185A` is in decode_ent's inner frame loop `0x716B6`–`0x7179A` (`PLAYBACK-CODEC-MAP.md` §2).
- `0x692BA`, `0x69302`, `0x69340` are the three movie-ctl task bootstraps (§3).
- `0x6A848 CALL:D @R12 ; 0x00089E54` is in `0x6A81C` (decode_cc result chain); `0x6F788 CALL @R12 ; 0x0006E464` in `0x6F780` (layout call chain `0x6F4FE CALL 0x6F780`).
- Recorder leaf `0x63D16` is reached through the *containing function* `0x63D02`: `0x63D08 LDI:32 #0xCFC84,R12`; `0x63D10 LD @(R13,R12),R12`; `0x63D12 JMP @R12`; jump-table word `0xCFC84 = 0x00063D14` → `0x63D14 BRA:D 0x63D32` → `0x63D16 LDI:8 #0x0C,R4`. Its 4 callers `0x63FDE`, `0x641AA`, `0x64A6A` (`CALL:D @R12 ; 0x63D02`), `0x6CB84` are recorder-side (`PLAYBACK-1080-GROUP6.md` §1.2 `[doc claim]` + `[code]` call sites); none is in a boot/menu/card/updater region `[code]`.

---

## 2. (b) Start-up chain, from reset to the first possible playback entry

`[code]` exact chain (resident bytes from `local/disasm/resident.asm`, main from
`d3200-b1-full.asm`, hook/vector from the BASE image):

1. `[doc claim]` `BRICK-SAFETY.md:248`/`RECOVERY-HOOK-DESIGN.md` §0: reset word `0xFFFFC = 0x000E0000`. `[unknown]` whether the FR hardware actually fetches that word (settling test: SoC boot-ROM docs / DMA-kernel-capable emulator / camera TCB read; `BOOT-AND-RECOVERY.md` §1.1).
2. Resident setup `0xE0000` (`LDI:32 #0x50000000,R0`), `0xE000C` (`SP=0x80095B80`), `0xE026A`–`0xE028C`: `LDI:32 #0x50000119,R1`; `LDUB @R1,R0`; `AND #0x4`; `BEQ 0xE02A0`. With bit 2 set (`0xA4`), continue `[code]`.
3. `0xE027E` writes `0x80` to `0x50000102`; `0xE028E LDI:20 #0xDFFFC,R0`; `0xE0292 LD @R0,R1 ; 0x000DFFFC`; `0xE0294 LDI:32 #0xFFFFFFFF,R0`; `0xE029A CMP R0,R1`; `0xE029C BEQ 0xE02A0`; `0xE029E JMP @R1` `[code]`. `[0xDFFFC]` is also the INT#0 word of main's vector table `0xDFC00` (TBR set at `0x40060`/`0x40066`) `[doc claim]`+`[code]`.
4. **The hook's own bytes** `[code]`: BASE `0xD5C00`–`0xD5C2B` = `9F82 5000 0219 C791 1621 9F80 5000 0119 0600 C801 8210 CF81 1621 E204 9F81 0004 0000 9701 9F81 000E 02A0 9701`; `0xD5C1A BEQ 0xD5C24`; normal path `0xD5C1C LDI:32 #0x40000,R1`, `0xD5C22 JMP @R1`; held path `0xD5C24` → `0xE02A0`. They are **reached at power-on** (`0xE029E JMP @R1`, `[emulator]` tick 340 BASE) and **must NOT be touched**. The vector word BASE `0xDFFFC = 00 0D 5C 00` is read at `0xE0292` and by loader `0x80081948`–`0x8008194C` `[code]`; it too must not be touched. No `INT #0` instruction exists in main/resident/ramcode; whether hardware INT#0 can occur is `[unknown]` (SoC manual / interrupt-capable emulator).
5. Normal path: `0x40000 LDI:32 #0x50000000,R0`; `0x40060 LDI:32 #0x000DFC00,R0`; `0x40066 MOV R0,TBR`; `0x40994`–`0x409B6` copies `0x436A94`→`0x9D313838` (`0x127B8` B); `0x40A00`–`0x40A1C` copies `0x455AC4`→`0x9DA8EE74` (`0x1160` B); `0x405EE`/`0x405F4 CALL 0x1E13C0` (init routine); `0x40DFE` loads `0xD3CD8`; `0x40E2C RETI`; `0x40F02 LDI:32 #0x000D3468,R2` (task table); `0x40F1E CALL @R8 ; 0x00041BBA` `[code]`.
6. **Where playback code could first be reached** `[code]`: the only static data link from boot/kernel code to playback code is the task table `0xD3468`–`0xD3CD3` (77 × 28 B, read at `0x40F02`), whose entry words at `0xD3B7C` = `0x000692D8`, `0xD3B98` = `0x00069320`, `0xD3BB4` = `0x00069290` are the three movie-ctl task bootstraps (0-based records 64/65/66 = 1-based tasks 65/66/67). The boot code `0x40000`–`0x40DFD` and kernel/task-start `0x40DFE`–`0x40FFF` have **0 static refs into any candidate range** and **0 into the whole playback core** (§1.1). `[unknown]` whether the kernel creates/starts tasks 65–67 at power-on — `BOOT-AND-RECOVERY.md` §1.5 and `BOOT-REACH-MAP.md` U12 call task creation order unproven; settle with a kernel-capable emulator or a camera USB read of TCB state (never with ids ≥53 installed) — no such test performed.

**Computed-call caveat `[code]`**: annotated computed calls are covered by the census; unannotated `CALL @Rn` sites in the four contexts are: boot 3 (`0x40914`, `0x40B44`, `0x40D06`, all `CALL @R0/@R13/@R12`), task-27 entry 2, update-UI 3, menu API 7, settings service 2, descriptor readers 2 (17 total unannotated `CALL @Rn`); plus `JMP @Rn` sites (boot 3 annotated, card/FAT 143, updater 43, menu 36, …). **No static reference found (computed call not excluded)** is therefore the correct form of every absence claim; a register-loaded or runtime-written target, base+offset address or hardware vector fetch is not excluded `[unknown]`.

---

## 3. (c) Task / playback ownership

`[code]` from `d3200-b1-full.asm` (`PLAYBACK-CODEC-MAP.md` §1 `[doc claim]` for the names):

| task bootstrap | entry word in task table | condition | body it calls | syscall at end |
|---|---|---|---|---|
| `0x69290` "movie_ctl: cc task start" | `0xD3BB4 = 0x00069290` (rec 66 / task 67) | `R8==0` → `0x64E30` encode_cc; else `0x692B4 LDI:32 #0x71A18,R12`, `0x692BA CALL @R12` → **decode_cc** | `0x71A18` | `0x692CA LDI:8 #0xEB,R12`; `0x692CE INT #0x40` |
| `0x692D8` "movie_ctl: ent task start" | `0xD3B7C = 0x000692D8` (rec 64 / task 65) | `R8!=0` → `0x692FC LDI:32 #0x71574,R12`, `0x69302 CALL @R12` → **decode_ent** | `0x71574` | `0x69312`/`0x69316 INT #0x40` |
| `0x69320` "movie_ctl: disp task start" | `0xD3B98 = 0x00069320` (rec 65 / task 66) | `R8!=0` → `0x6933A`/`0x69340` → **decode_disp** `0x71C90` | `0x71C90` | `0x69350`/`0x69354 INT #0x40` |

`[code]` Reader/validator/decode chain proven by static refs:
`0x71574` (decode_ent) → `0x7165E`–`0x7179A` → `0x7173A CALL:D 0x7185A` (per-frame NAL submit) → `0x7197C`–`0x71984 CALL @R12 ; 0x0006A74E` → `0x89DBE`/`0x892CE`/`0x69E50` → `0x89660` (codec doorbell). `0x71A18` (decode_cc) → `0x71AC4`–`0x71AD4 CALL:D 0x71C2C` → `0x6A81C` → `0x6A842`/`0x6A848 CALL:D @R12 ; 0x00089E54` (returned-picture getter). Layout `0x6E464` is entered from `0x6F782`/`0x6F788` (`0x6F780` function, itself `0x6F4FE CALL 0x6F780`). Validator `0x6FC62`–`0x6FC9A` is in the playback setup chain `0x6FB5C` → `0x6FC0E`/`0x6FBDC` → `0x6FC28`…`0x6FC40 BRA:D 0x6FC5E`. Group-length fill `0x678AE`/`0x6799C` is reached from `0x6F9DA`→`0x6F9B8`→`0x6F986`→`0x6F528` (`PLAYBACK-1080-GROUP6.md` §2.1 `[doc claim]` + `[code]` sites).

**"Not started at boot" status**: `[unknown]`. Proven `[code]`: the boot/kernel code has no static reference to any of `0x69290`, `0x692D8`, `0x69320` or to the decode/reader/validator functions — each bootstrap appears as exactly **one** word (its task-table entry), and the task table itself is read at `0x40F02`. `[unknown]`: whether `INT #0x40` with R12=`0xEB` is a task-exit syscall, what the kernel's `0x41BBA` routine does with the 77 records, and the creation/start order of tasks (`BOOT-REACH-MAP.md` U12/U8). Settling tests: run the kernel in an emulator with the real dispatch interrupt (`SchedulerGapProof` shows the kernel-capable boundary), or a camera USB read of TCB/task-state RAM after power-on without using the menu. `[emulator]` Our harness (§5) has no kernel, so it stops at a hardware poll before task creation; it does not prove task start-up.

---

## 4. (d) Free-space / new-code scope

> **SUPERSEDED FOR PLACEMENT (parent review)** `[code]`: this section's blank ranges are all below file `0xA0000`, i.e. inside `tools/preflash.py` `PROTECTED` ranges, so **no new code may live here**. It is retained as a static-reference census of those blanks. The FINAL new-table range is file `0x517300`–`0x517363` / mem `0x557300`–`0x557363`, analysed in **§7**; the withdrawn `0xD7300` candidate is excluded by §7.5.

`[code]` BASE image, all-`0xFF` runs ≥ 64 B below file `0xA0000`: exactly **2** — file `0x94A38`–`0x95BFF` (mem `0xD4A38`–`0xD5BFF`, 4,552 B) and file `0x95C2C`–`0x9FBEF` (mem `0xD5C2C`–`0xDFBEF`, 40,900 B); split by the 44 hook bytes at `0x95C00`–`0x95C2B`. This matches `RECOVERY-HOOK-DESIGN.md` §1.3 `[doc claim]` (`0x94A38`–`0x9FBEF`, `0xB1B8` B) for the stock image. A whole-image census found **86** static references into the union of these spans (12 `LDI:20` immediates, 74 aligned BE32 words, 290 any-offset BE32 words; details `freespace.log`, `ref-callers.log`). Note `[code]` vs `[doc claim]`: §1.3 says "187 words pointing into that run"; our measured counts are 74 aligned words under mem-address semantics, 290 at every byte offset, 114 aligned under file-offset semantics, 510 at every byte offset — the 187 figure is not reproduced by any of these censuses `[unknown]` (settling: re-run the parent's exact census definition).

**Zero-reference blank sub-ranges `[code]`** (census: direct branch, `; 0x`
annotation, `#imm` constant, aligned BE32 word anywhere in the image and
any-offset BE32 word, in *both* mem- and file-offset semantics; plus all
context-code regions and the 256 vector-table words `0xDFC00`–`0xDFFFF`):

| file offsets | mem | len | instr refs | aligned BE32 | any-offset BE32 | context refs | vector-table words |
|---|---|---|---|---|---|---|---|
| `0x94CC0`–`0x94FFF` | `0xD4CC0`–`0xD4FFF` | 832 B | 0 | 0 | 0 | 0 | 0 |
| `0x95C2C`–`0x95DA9` | `0xD5C2C`–`0xD5DA9` | 382 B | 0 | 0 | 0 | 0 | 0 |
| `0x95DAB`–`0x95FFF` | `0xD5DAB`–`0xD5FFF` | 597 B | 0 | 0 | 0 | 0 | 0 |
| `0x972C1`–`0x97727` | `0xD72C1`–`0xD7727` | 1,127 B | 0 | 0 | 0 | 0 | 0 |
| `0x9BD40`–`0x9BFFF` | `0xDBD40`–`0xDBFFF` | 704 B | 0 | 0 | 0 | 0 | 0 |
| `0x9F328`–`0x9F5EA` | `0xDF328`–`0xDF5EA` | 707 B | 0 | 0 | 0 | 0 | 0 |

42 such ≥256 B zero-reference sub-ranges exist in total (`freegaps.log`). Each is outside every forbidden region (`file < 0xA0000` ⇒ mem `< 0xE0000`; disjoint from `0x95C00`–`0x95C2B`, `0x9FFFC`, file `0`–`0xDFD`) `[code]`, and inside the range written by the normal updater / R830 (`0x4565EC`–`0x4565FA`: `0x40000`, len `0xA0000`, written last) `[code]`. The vector table `0xDFC00`–`0xDFFFF` (file `0x9FC00`–`0x9FFFF`) and task table `0xD3468`–`0xD3CD3` are outside these six ranges `[code]`.

(i) **[code]** No boot/menu/card/updater static reference points into any of the six ranges (0 out of 31,766 context disassembly lines × 6 ranges); **no static reference found (computed call not excluded)**. `[unknown]` computed references, runtime-written data, reserved calibration/settings use (settle: control-flow reconstruction of all 86 refs into the blank spans, or a camera/runtime read of those addresses).

(ii) **[code]** With the BASE image there is **no route at all** into these ranges (0 direct refs, 0 annotations, 0 immediates, 0 word refs). Therefore new playback-only code placed there can only be reached if a **playback function's control flow is changed to enter it** — e.g. replacing/redirecting a `LDI:32`+`CALL @R12` pair in the validator (`0x6FC74`) or the decode_ent loop (`0x7173A`) — which is a program-flow change that must be named with its brick risk (recovery hook covers a bad main program only while the hook and vector word are intact `[doc claim]` `BRICK-SAFETY.md` 2026-12-27). That such a route would be the *only* route is `[unknown]` until the exact new bytes and the changed playback site are fixed; settling test: re-run this census on the final byte set, plus a kernel-capable emulator run with playback-mode state. Computed `CALL @Rn`/`JMP @Rn` and vector-driven entry are not excluded `[unknown]`.

(iii) `[code]` proven above **for the four task-forbidden regions only**; these six ranges are **inside** `preflash.py` `PROTECTED` ranges and cannot hold new code (§7.2, §7.5). `[emulator]` run used these ranges only as blank memory, no new code was placed.

---

## 5. (e) Emulator proof (stock control first)

`[emulator]` Harness `agent5/StartupPlaybackReach.java` (compiled to
`agent5/classes`, `NikonEmulator.jar` classes), built on the parent's
`RecoveryHookProof` pattern: `DebuggableMemory(false)` = plain RAM, pages mapped
at `0x00000000` (16 MB), `0x40000000`, `0x50000000`, `0x64000000`,
`0x68000000`, `0x80000000`, `0x80200000`, `0x80800000`, `0x9D380000`;
`FrCPUState`, `Platform`, `MasterClock`, `FrEmulator`,
`FrInterruptController`, `emu.onClockTick()`. Loaded **real bytes**: whole
firmware image at `0x40000`, real `resident.bin` (131,072 B) at `0xE0000`, real
hook bytes (from the image at file `0x95C00`) and real vector word (file
`0x9FFFC`). Seeds/stubs: port `0x50000119 = 0xA4`, `0x50000219 = 0xF8`,
`0x50000102 = 0`, 12 (+6) hardware-status poll halfwords `0x8000`,
`STOP = 0x9D380020` with `E0 FE`, `SP=SSP=0x80095B80`, `TBR=0xFFC00`,
`PC=0xE0000`. Stop-before set = all 18 candidate playback ranges (exact
address check each tick). **Limits**: no kernel/task scheduling, no DMA, no
external interrupts, no I/O-port model, no real flash/SD, no camera; no
firmware file produced; all seeds are synthetic RAM only.

| run | image | stop reason | tick | distinct PCs | boot-range PCs | candidate PC hits |
|---|---|---|---|---|---|---|
| STOCK control (12 polls seeded) | decoded stock | `HARDWARE_POLL_BOUNDARY` at `0x1E1C54` | 3,348 | 1,373 | `0x40000`–`0x405F4` | **NONE** |
| BASE MAIN24_HOOK (12 polls seeded) | base build | `HARDWARE_POLL_BOUNDARY` at `0x1E1C54` | 3,367 | 1,385 | `0x40000`–`0x405F4` | **NONE** |
| STOCK control (18 polls seeded) | decoded stock | `HARDWARE_POLL_BOUNDARY` at `0x1E1D16` | 3,508 | 1,460 | `0x40000`–`0x40AC2` | **NONE** |
| BASE MAIN24_HOOK (18 polls seeded) | base build | `HARDWARE_POLL_BOUNDARY` at `0x1E1D16` | 3,527 | 1,472 | `0x40000`–`0x40AC2` | **NONE** |

`[emulator]` Milestones: stock `0xE0000`(0), `0xE026A`(313), `0xE028C`(330),
`0xE029E`(339), `0x40000`(340), `0x40060`(387), `0x40066`(390); BASE adds
hook `0xD5C00`(340), `0x40000`(359), `0x40060`(406), `0x40066`(409).
`[emulator]` The stall loop is the real init routine called from boot
`0x405EE`/`0x405F4`: `0x1E1C4C LDI:20 #0x09018,R13`; `0x1E1C50 LDUH @(R13,R4),R0`;
`0x1E1C52 LSR #15,R0`; `0x1E1C54 CMP #0x1,R0`; `0x1E1C56 BNE 0x1E1C4C`
(12-poll case) / `0x1E1D0A`–`0x1E1D16` (18-poll case) `[code]` for the
instructions, `[emulator]` for the trace. Neither run reached `0x40DFE`,
`0x40E2C RETI`, `0x40F02` or any menu/card/updater code.

`[unknown]` **Emulator boundary**: the run must stop at the hardware-status
poll (peripheral bit 15 never set by a model); everything between that poll and
the menu — kernel init, `RETI` at `0x40E2C`, task table walk at `0x40F02`,
task creation, menu/card/updater entry — is **not covered** by `[emulator]`.
Settle with a D3200 peripheral model plus a kernel-capable emulator, or a
camera USB read of task/flag state (flash risk; not performed). Static census
(§1–§4) is the only evidence for that uncovered window, and it is of the
"no static reference found (computed call not excluded)" form.

---

## 6. (f) Explicit `[unknown]` list by address, with the settling test

1. `0xFFFFC`, `0xE029E`, `0x40E2C` — hardware reset-vector semantics and what `RETI` starts. Settle: SoC boot-ROM documentation / DMA-kernel emulator / camera TCB read (`BOOT-AND-RECOVERY.md` §1.1).
2. `0xD3468` task table, `0x40F02`, `0x41BBA`, task records 64/65/66 (`0xD3B68`, `0xD3B84`, `0xD3BA0`) — creation/start order of the 77 tasks, whether movie-ctl tasks 65–67 run at power-on, and what `INT #0x40` R12=`0xEB` does. Settle: kernel-capable emulator (the `SchedulerGapProof` dispatch interrupt) or camera USB read of TCB state (never with ids ≥53 installed).
3. `0x40000`–`0x40DFD` unannotated `CALL @Rn` at `0x40914`, `0x40B44`, `0x40D06`, and the 17 unannotated computed calls + all `JMP @Rn` in contexts (§2) — their runtime targets. Settle: control-flow reconstruction of register values along the boot chain, or runtime reads of `R0/R12/R13/R14` at those sites.
4. `0x6FC7E`, `0x70DAA`, `0x63D12` — computed jump-table dispatches; whether the branch conditions along the playback chains are ever true at power-on/menu/card/update. Settle: control-flow reconstruction of `[INFO+0xD8]`, the mode index at `[R8+0x14]` (`0x63FF4`, `0x641C2`, `0x64A3A`, `0x6CA28`), and the `0x70D42` dispatcher's 8 cases.
5. `0xD4A38`–`0xDFBEF` blank flash — runtime/reserved use, computed references and the "187 words" census discrepancy. Settle: control-flow reconstruction of all 86 word/immediate refs plus a camera/runtime read of those addresses.
6. `0x1E1C4C`–`0x1E1D16` hardware poll — everything after the emulator boundary (kernel init → menu → card → updater). Settle: D3200 peripheral model + kernel emulator, or camera USB read of flags/task state.
7. All candidate sites — actual camera behaviour after the fix (do old 30/15/12-frame clips keep playing, does 1080p24 64 Mbps play). Settle: camera test with a flashed build; **flash risk, not performed** here. Camera facts quoted in this study come only from earlier notes (`[camera]` in `PLAYBACK-1080-GROUP6.md` §2.3, `FIX-64MBPS-PLAYBACK.md`); none was newly observed.
8. `0xE0000`–`0xFFFFF` resident code on the camera: `[unknown]` whether any resident routine or hardware INT#0 can jump into the candidate ranges; settle with a resident-code control-flow reconstruction (`RESIDENT-CODE.md`) and the SoC interrupt-controller manual.

### Tagged summary (≤300 words)

`[code]` BASE vs stock: 2,496 changed bytes in 931 runs; hook `0xD5C00`–`0xD5C2B`, vector `0xDFFFC`, patch 96 `0x63D1A` already present; every other candidate fix site is still stock. `[code]` Census of 1,083,826 disassembly lines: 0 static refs from boot (`0x40000`–`0x40DFD`), kernel/task start, updater, writer, update-UI, card/FAT, file API, menu API, settings service, descriptor readers and MenuText regions into any candidate range; 0 direct calls and 0 computed-call annotations from those regions into the whole playback core `0x65000`–`0x90000`. `[code]` Exact changed-byte sites have 0 direct, 0 annotation, 0 immediate and 0 word references — "no static reference found (computed call not excluded)". `[code]` Start-up chain: `0xFFFFC`→resident `0xE0000`–`0xE029E`→`[0xDFFFC]`→hook→`0x40000`→`0x40F02` task table; the only static link to playback code is task-table words `0xD3B7C`/`0xD3B98`/`0xD3BB4` → bootstraps `0x692D8`/`0x69320`/`0x69290` → decode_ent/decode_disp/decode_cc. `[code]` Six hook-sector blank ranges (e.g. file `0x972C1`–`0x97727`) have a zero reference census but are inside `preflash.py` `PROTECTED` ranges and are **excluded**; the FINAL new-table range is file `0x517300`–`0x517363` (mem `0x557300`–`0x557363`), with a 0/0/0/0 static census from all 13 contexts (§7). `[emulator]` Real-byte reset runs (stock and BASE, 12/18 poll seeds) stop at the hardware-poll boundary (`0x1E1C54`/`0x1E1D16`); with the final watch set (19 candidate ranges + 106 watched bytes, §7.4) **NONE** is reached or written. `[unknown]` kernel task creation, unannotated computed calls, runtime/reserved blank-flash use, all behaviour after the emulator boundary, and camera confirmation; settling tests listed in §6. `[doc claim]` context boundaries and hook design quoted, never promoted to `[camera]`.

---

## 7. Follow-up (parent review): the FINAL new-table range file `0x517300`–`0x517363`

**Correction to §4 `[code]`**: §4 only analysed all-`0xFF` runs **below file `0xA0000`**; those are the hook-sector blanks now forbidden by `tools/preflash.py` `PROTECTED` ranges. **No new code lives in the hook-sector blanks.** The FINAL new-table range is elsewhere: **file `0x517300`–`0x517363` = mem `0x557300`–`0x557363`** (100 bytes / 25 words). Only this file was modified for the follow-up; same strict rule, no build/SD/flash/USB/commit/push. Logs: `agent5/final-range-census.log` (generated below in this text), `agent5/emulator-final-12polls.log`, `agent5/emulator-final-18polls.log`; harness `agent5/StartupPlaybackReach2.java`.

### 7.0 Parent's claims re-verified `[code]`

| claim | verification |
|---|---|
| all-FF run file `0x517280`–`0x51C727` (mem `0x557280`–`0x55C727`) | `[code]` exact in both stock and BASE: 21,672 B; preceding `02 40 10 20 C0 3B 40 00`, following `C0 00 00 00 BF C7 AE 14` (file `0x517278`/`0x51C728`) |
| final range all `0xFF` | `[code]` 100 bytes all `FF` in stock and BASE |
| 0 32-bit BE word refs anywhere in BASE point inside | `[code]` **0** aligned words (mem semantics), **0** any-byte-offset words (mem semantics), **0** aligned/any-offset words under file-offset semantics; in stock also 0/0/0/0 |
| nearest `0x55708B` / `0x557BDD` | `[code]` any-offset word values nearest below/above are `0x55708B` at file `0x2C379E` (unaligned) and `0x557BDD` at file `0x4FC222` (unaligned); distances `0x275` below `0x557300`, `0x87A` above `0x557363`. Nearest **aligned** values `0x556FF4` / `0x558402` |
| 0 static `LDI:32` constants | `[code]` 0 `#imm` constants of any `LDI` width in mem range `0x557300`–`0x557363` and in file range `0x517300`–`0x517363`; 0 direct branch targets, 0 `; 0x` annotations |
| 0 `Dfr` sections | `[code]` none of the 13 `Disassembly of` sections covers mem `0x557300`–`0x557363`; nearest sections are `0x435E66`–`0x436C64` and `0x455A66`–`0x456C64` below, `0x5665BC`–`0x5737E9` above |
| R830 third erase / first write / startup last write | `[code]` verified by disassembly in §7.3 |

### 7.1 (a) Reverse static census FROM the contexts INTO the final range `[code]`

Method identical to §1.1: each disassembly line in each context code region checked for (i) direct `CALL`/`JMP`/`BRA`/`Bcc` target, (ii) `; 0xADDR` computed-call annotation, (iii) `LDI:8/20/32 #imm` constant, (iv) aligned BE32 word at that line's own file offset, with target range mem `0x557300`–`0x557363`; plus a file-semantics census of all static keys.

| context code region (mem) | lines | direct CALL/JMP/BRA | `LDI:32`/`LDI:20` immediates | `; 0x` annotations | BE32 word refs (image-wide, aligned / any-offset) |
|---|---|---|---|---|---|
| boot code `0x40000`–`0x40DFD` | 1,162 | 0 | 0 | 0 | 0 / 0 |
| kernel/task start `0x40DFE`–`0x40FFF` | 206 | 0 | 0 | 0 | 0 / 0 |
| start-up loader `0x1977F8`–`0x197C31` | 327 | 0 | 0 | 0 | 0 / 0 |
| task-27 entry `0x100000`–`0x101000` | 1,511 | 0 | 0 | 0 | 0 / 0 |
| updater `0x197C32`–`0x199FFF` | 3,552 | 0 | 0 | 0 | 0 / 0 |
| writer source `0x455AC4`–`0x456C23` | 1,802 | 0 | 0 | 0 | 0 / 0 |
| update-UI `0x389000`–`0x38B000` | 3,108 | 0 | 0 | 0 | 0 / 0 |
| card/FAT `0x164DEC`–`0x16E500` | 14,672 | 0 | 0 | 0 | 0 / 0 |
| file API `0x1641DC`–`0x1644FF` | 351 | 0 | 0 | 0 | 0 / 0 |
| menu API `0x212000`–`0x214000` | 3,093 | 0 | 0 | 0 | 0 / 0 |
| settings service `0x194E00`–`0x195B40` | 1,348 | 0 | 0 | 0 | 0 / 0 |
| descriptor readers `0x1B4E00`–`0x1B5100` | 335 | 0 | 0 | 0 | 0 / 0 |
| MenuText refs `0x101F00`–`0x102000`, `0x3BC400`–`0x3BC500`, `0x1C3A00`–`0x1C3B00` | 299 | 0 | 0 | 0 | 0 / 0 |
| **TOTAL (31,766 lines)** | **31,766** | **0** | **0** | **0** | **0 / 0** |

Caller classification: **no callers exist to classify**. **No static reference found (computed call not excluded)** from boot/start-up, menu, card handling, updater or any of the other context regions into the final range `[code]`. `[unknown]` computed `CALL @Rn` / `JMP @Rn`, register-loaded or runtime-written targets, base+offset addresses and hardware vector fetches; 17 unannotated `CALL @Rn` sites exist in the 13 contexts (§2), including boot `0x40914`, `0x40B44`, `0x40D06`. Settle with control-flow reconstruction of those register values, or a runtime read at the sites.

**Appendix-B-style listing (site, kind → target, caller region, containing function, instruction/word)** for mem `0x557300`–`0x557363` / file `0x517300`–`0x517363`:

| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| *(no rows)* | — | — | — | — |

**No static reference found (computed call not excluded)** `[code]`. The only route into the final range after the fix is from the playback validator's computed dispatch: the candidate changes `0x6FC77`–`0x6FC79` (immediate of `0x6FC74 LDI:32 #0x000D2C60,R12`) to `0x00557300`, so `0x6FC7C LD @(R13,R12),R12` and `0x6FC7E JMP @R12` read one of the 25 new words — `[code]` for the sites and immediates (`docs/playback-fix-study/0-parent-candidate-proof.md` §3 for the candidate byte set `[doc claim]`); whether that is the *only* route on the camera is `[unknown]` (settle: control-flow reconstruction of all computed jumps + camera playback trace).

### 7.2 (b) Disjointness from protected and forbidden regions `[code]`

`tools/preflash.py` `PROTECTED` (mem, end **exclusive**) and their file-offset equivalents (`preflash.py:19-21`, `preflash.py:52-54`):

| PROTECTED (mem) | file | final range (mem `0x557300`–`0x557363`, file `0x517300`–`0x517363`) |
|---|---|---|
| `(0x40000,0x40E00)` start-up code | `0x0`–`0xDFF` | disjoint: `0x517300 > 0xDFF` |
| `(0xD4A38,0xD5C00)` space below hook | `0x94A38`–`0x95BFF` | disjoint: `0x517300 > 0x95BFF` |
| `(0xD5C2C,0xDFFFC)` space above hook + vector table | `0x95C2C`–`0x9FFFB` | disjoint: `0x517300 > 0x9FFFB` |

Other named forbidden regions: hook `0xD5C00`–`0xD5C2B` (file `0x95C00`–`0x95C2B`) — disjoint; vector word `0xDFFFC` (file `0x9FFFC`) — disjoint; boot code `0x40000`–`0x40DFD` (file `0`–`0xDFD`) — disjoint. `[code]` `preflash.py` enforces only those 3 PROTECTED ranges, the 44 hook bytes, the vector value `0xD5C00`, the block1 CRC and the header/block0; it has no check on file `0x517300` (`preflash.py:43-54`).

**"0xE0000 and up (file 0xA0000 up)"** `[code]`+`[doc claim]`: the documented forbidden area is the **resident-flash / "read but not written" hole** mem `0xE0000`–`0xFFFFF` = decoded-image file `0xA0000`–`0xBFFFF`, 131,072 B all `FF` in the update file (`BOOT-REACH-MAP.md` §0 "resident"; `RECOVERY-HOOK-DESIGN.md` §1.3 rejects copying hook code into `0xE0000`–`0xFFFFF` or decoded-image offsets `0xA0000`–`0xBFFFF` because "neither is written by the normal updater/R830"). The final range mem `0x557300`–`0x557363` (file `0x517300`–`0x517363`) is **above** that hole (`0x557300 > 0xFFFFF`; `0x517300 > 0xBFFFF`) and lies in the main-program flash that **is** written by both writers (§7.3). `[code]` Under a strictly literal reading of "0xE0000 and up" as *every* address ≥ `0xE0000`, `0x557300` would be inside it; the parent's follow-up explicitly designates this range as outside all forbidden regions, so that literal reading cannot be the operative one. `[unknown]` which reading the brief intends — a wording decision for the parent, not settleable by code; what code settles is listed in this table and in §7.3.

### 7.3 (c) Flash sector and erase/write passes `[code]`

**Sector** `[code]`: R830 erase loop `0x80081C04` (`rcode-wa.asm:927-956`) uses `0x80081C18 LDI:32 #0xFFFE0000,R1`; `0x80081C1C AND R1,R0` and `0x80081C22 LDI:20 #0x20000,R0` — sector size `0x20000` (128 KB), aligned to `0x20000`. `0x557300 & 0xFFFE0000 = 0x540000`, so the final range is in **sector mem `0x540000`–`0x55FFFF` = file `0x500000`–`0x51FFFF`**. (Main-updater erase loop uses `0x10000`-sized steps at `0x45650E`/`0x456514`; its sector granularity `[unknown]`.)

**R830 loader** `[code]` (`rcode-wa.asm:268-339`, kernel ramcode copied from resident `0xE254C`; `RECOVERY-DEEP.md` §1.4):

| step | first `LDI` site | arguments (from disassembly) | covers | final range? |
|---|---|---|---|---|
| erase 1 | `0x80081660` | `0x80081660`–`0x80081674`: `R4 = 0x40000 + 0xA0000 − 0x20000 = 0xC0000`, `R5 = 0x20000`, `CALL @R12 ; 0x80081C04` | `0xC0000`–`0xDFFFF` (the sector with hook and `[0xDFFFC]`) | **no** |
| erase 2 | `0x80081686` | `R4=0x40000`, `R5=0x80000`, `CALL @R12 ; 0x80081C04` | `0x40000`–`0xBFFFF` | no |
| **erase 3** | `0x800816A0` | `0x800816A0 LDI:32 #0x00100000,R4`; `0x800816A6 LDI:32 #0x00BC0000,R5`; `0x800816B2 CALL @R12 ; 0x80081C04` | `0x100000`–`0xCBFFFF` | **yes** (`0x540000`–`0x55FFFF`) |
| **write 1 (first write)** | `0x800816BE` | `0x800816BE R4=0x100000`; `0x800816C4 R5=0x80800000`, `+0x100000` (`0x800816CA`/`0x800816D0`), `−0x40000` (`0x800816D2`/`0x800816D6`) ⇒ source `0x808C0000`; `0x800816D8 R6=0xBC0000`; `0x800816E4 CALL @R12 ; 0x80081C5E` | dest `0x100000`–`0xCBFFFF` = file `0xC0000`–`0xC7FFFF` | **yes** (file `0x517300` is `0x457300` into that block) |
| write 2 (last, startup sector) | `0x800816F0` | `0x800816F0 R4=0x40000`, `0x800816F4 R5=0x80800000`, `0x800816FA R6=0xA0000`, `0x80081704 CALL @R12 ; 0x80081C5E` | `0x40000`–`0xDFFFF` | **no** |

`0x8008171A`–`0x80081724` is the 3-attempt retry loop (`0x80081724 BGT 0x80081660`) `[code]`.

**Main updater / RAM writer** `[code]` (`d3200-b1-full.asm`, `0x4564F8`–`0x45660E`; writer source `0x455AC4`–`0x456C23` copied at boot by `0x40A00`/`0x40A0A`):

| step | site | arguments | covers | final range? |
|---|---|---|---|---|
| erase 1 | `0x456504` | `R4 = 0x40000 + 0xA0000 − 0x10000 = 0xD0000`, `R5=0x10000`, `CALL @R12 ; 0x9DA8F022` (`0x45651E`) | `0xD0000`–`0xDFFFF` | **no** |
| erase 2 | `0x456524` | `R4=0x40000`, `R5=0x90000` | `0x40000`–`0xCFFFF` | no |
| erase 3 | `0x456538` | `R4=0x100000`, `R5=0xBC0000`, `CALL:D 0x45619C` | `0x100000`–`0xCBFFFF` | **yes** |
| bulk write (first) | `0x4565D2` | `R4=0x100000`, `R5=0x900C0000`, `R6=0xBC0000`, `CALL 0x45628A` (`0x4565E4`) | `0x100000`–`0xCBFFFF` | **yes** |
| **last write** | `0x4565EC` | `R4=0x40000`, `R5=0x90000000`, `R6=0xA0000`, `CALL 0x45628A` (`0x4565FA`) | `0x40000`–`0xDFFFF` | **no** |

`0x456502` (`R9=3`) and `0x456600`–`0x45660C` are the retry loop `[code]`; `BRICK-SAFETY.md:240` `[doc claim]` "the start-up area is erased first and written last".

**Meaning for an interrupted flash / R830 restore — `[code]` facts only**: the final table's sector is erased in the **third** erase pass and written in the **first** write pass; the sector containing the hook and `[0xDFFFC]` is erased in the **first** erase pass (`0x80081660`, one `0x20000` sector `0xC0000`–`0xDFFFF`) and written in the **last** write pass (`0x800816F0`). Therefore the hook/vector write happens *after* the table's write, and the hook/vector sector is erased *before* the table's sector is erased. `[code]`+`[emulator]` `RECOVERY-DEEP.md` §1.1 four reset cases: with `[0xDFFFC] = 0xFFFFFFFF` (`0xE0294`/`0xE029A`/`0xE029C BEQ 0xE02A0`) the resident loader stays in control, so a blank vector leaves the loader reachable. `[camera]` quoted `BRICK-SAFETY.md` 2026-12-27: "With the hook (patch 100) installed, a full restore through the resident loader worked, including after an interrupted attempt". `[unknown]` The actual flash state after a power cut at each individual erase/write step, whether a partially written table can be read by playback, and any codec/hardware consequence of writing into that blank region; settle with a flash model / kernel-capable emulator plus a camera test (flash risk; **not performed**). `[unknown]` Whether a partially completed last write can leave a bootable main program with a blank or half-written vector; same settling tests. No `[emulator]` claim is made here about flash state — our harness has no flash model.

### 7.4 (d) Emulator boot/reset proof with the FINAL watch set `[emulator]`

Harness `agent5/StartupPlaybackReach2.java`; same construction as `StartupPlaybackReach` (§5): `DebuggableMemory(false)`, `FrCPUState`, `Platform`, `MasterClock`, `FrEmulator`, `FrInterruptController`, `emu.onClockTick()`, pages at `0x00000000` (16 MB), `0x40000000`, `0x50000000`, `0x64000000`, `0x68000000`, `0x80000000`, `0x80200000`, `0x80800000`, `0x9D380000`. **Real bytes**: whole image at `0x40000` (stock decoded / BASE), real `resident.bin` (131,072 B) at `0xE0000`, real hook bytes and real `[0xDFFFC]` from each image. **Seeds/stubs**: `0x50000119=0xA4`, `0x50000219=0xF8`, `0x50000102=0`, 12 or 18 hardware-status poll halfwords `0x8000`, `STOP=0x9D380020` with `E0 FE`, `SP=SSP=0x80095B80`, `TBR=0xFFC00`, `PC=0xE0000`. **Limits**: no kernel/tasks, no DMA, no external interrupts, no I/O-port model, no real flash/SD, no camera, no flash model; no firmware file produced; seeds are synthetic RAM only.

**Stop-before/watch set**: 19 candidate PC ranges (the 18 of §5 plus `0x557300`–`0x557363`), plus an explicit **106-byte watch set** = `0x557300`–`0x557363` (100 B), `0x63D17`, `0x6FC6B`, `0x6FC6D`, `0x6FC77`–`0x6FC79`. Each tick checks PC against all 19 ranges and the watch set, and compares every watched byte's memory value to its real-image baseline (so a write to any of the 106 bytes is reported).

| run | seeds | stop reason | tick | distinct PCs | boot-range PCs | candidate PC hits | WATCH PC hits (ticks checked) | WATCH byte writes |
|---|---|---|---|---|---|---|---|---|
| STOCK control | 12 polls | `HARDWARE_POLL_BOUNDARY` `0x1E1C54` | 3,348 | 1,373 | `0x40000`–`0x405F4` | **NONE** | **NONE** (3,349) | **NONE** |
| BASE MAIN24_HOOK | 12 polls | `HARDWARE_POLL_BOUNDARY` `0x1E1C54` | 3,367 | 1,385 | `0x40000`–`0x405F4` | **NONE** | **NONE** (3,368) | **NONE** |
| STOCK control | 18 polls | `HARDWARE_POLL_BOUNDARY` `0x1E1D16` | 3,508 | 1,460 | `0x40000`–`0x40AC2` | **NONE** | **NONE** (3,509) | **NONE** |
| BASE MAIN24_HOOK | 18 polls | `HARDWARE_POLL_BOUNDARY` `0x1E1D16` | 3,527 | 1,472 | `0x40000`–`0x40AC2` | **NONE** | **NONE** (3,528) | **NONE** |

`[emulator]` Milestones: stock `0xE0000`(0), `0xE026A`(313), `0xE028C`(330), `0xE029E`(339), `0x40000`(340), `0x40060`(387), `0x40066`(390); BASE adds hook `0xD5C00`(340), `0x40000`(359), `0x40060`(406), `0x40066`(409); milestone `0x557300` **never reached** in any run. `[emulator]` **None of the 19 candidate ranges and none of the 106 watched bytes is reached or written before the hardware-poll boundary** in stock control or BASE, with either seed set. `[unknown]` same boundary as §5: the run stops at the hardware poll (`0x1E1C4C`–`0x1E1C56` / `0x1E1D0A`–`0x1E1D16`), so kernel init, `RETI` at `0x40E2C`, task-table walk at `0x40F02`, task creation and menu/card/updater entry remain uncovered by `[emulator]`; settle with a D3200 peripheral model + kernel-capable emulator or a camera USB read of task/flag state (flash risk; not performed).

### 7.5 (e) Withdrawn `0xD7300` candidate and corrected statements `[code]`

`[code]` The withdrawn `0xD7300` table candidate lies in mem `0xD5C2C`–`0xDFFFC` (file `0x95C2C`–`0x9FFFB`), i.e. the third `preflash.py` `PROTECTED` range ("space above the hook and the vector table"); `preflash.py:52-54` refuses any non-stock byte there. **It is excluded.** `[code]` All six zero-reference blank sub-ranges listed in §4 are inside `PROTECTED` ranges and are likewise excluded as new-code locations: file `0x94CC0`–`0x94FFF` (mem `0xD4CC0`–`0xD4FFF`) in `(0xD4A38,0xD5C00)`; file `0x95C2C`–`0x95DA9`, `0x95DAB`–`0x95FFF`, `0x972C1`–`0x97727` (contains `0xD7300`), `0x9BD40`–`0x9BFFF`, `0x9F328`–`0x9F5EA` in `(0xD5C2C,0xDFFFC)`. The 42 zero-reference sub-ranges of `freegaps.log` and the two all-FF runs of §4 therefore remain a **static-reference census only**, not a placement proposal. `[doc claim]` `docs/playback-fix-study/0-parent-candidate-proof.md` §2/§3 names file `0x517300`–`0x517363` as the final new-table range and the 25 words as the new jump table; §7.0–§7.4 above verify its scope.

**Corrected statements in this file**: §4's (ii) "new playback-only code placed there" and (iii) "each is outside every forbidden region" apply to the withdrawn hook-sector blanks only; §4 is superseded for placement by §7. The §6 tagged summary has been updated to state that the six blank ranges are inside `preflash.py`'s PROTECTED ranges and are excluded; the FINAL new-code range is file `0x517300`–`0x517363` / mem `0x557300`–`0x557363`, whose census is §7.1 (0/0/0/0), whose disjointness is §7.2, whose erase/write passes are §7.3 and whose emulator proof is §7.4. §6 unknown item 5 (`0xD4A38`–`0xDFBEF` blank flash) is likewise about the protected hook-sector blanks; the corresponding `[unknown]` for the final range is runtime/reserved use of file `0x517300`–`0x517363` and computed references into it, settled by control-flow reconstruction of all computed jumps plus a camera/runtime read of those addresses.

---

### Appendix A — full static-reference census (site, kind, caller region, containing function)

Generated from `agent5/ref-callers.log`; `func` is the blank-line-block
reconstructed function start (`[code]` reconstruction, not a hardware proof of
a call). `dataword` = aligned BE32 word anywhere in the decoded image whose
value falls in the range.

**recorder leaf 0x63D16 063D16-063D17: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**patch96 leaf 0x63D1A 063D1A-063D1B: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**validator 0x6FC62-0x6FC9A 06FC62-06FC9A: 20 static refs; caller regions {'playback-core': 1, 'tables': 19}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006FC70` | direct → `0x0006FC80` | playback-core | `0x06FC28` | `BNC:D   0x0006FC80` |
| `0x000D2C60` | dataword → `0x0006FC9A` | tables | `0xnone` | `BE32 word 00 06 FC 9A at file 092C60` |
| `0x000D2C64` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C64` |
| `0x000D2C68` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C68` |
| `0x000D2C6C` | dataword → `0x0006FC9A` | tables | `0xnone` | `BE32 word 00 06 FC 9A at file 092C6C` |
| `0x000D2C70` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C70` |
| `0x000D2C74` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C74` |
| `0x000D2C78` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C78` |
| `0x000D2C7C` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C7C` |
| `0x000D2C80` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C80` |
| `0x000D2C84` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C84` |
| `0x000D2C88` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C88` |
| `0x000D2C8C` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C8C` |
| `0x000D2C90` | dataword → `0x0006FC9A` | tables | `0xnone` | `BE32 word 00 06 FC 9A at file 092C90` |
| `0x000D2C94` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C94` |
| `0x000D2C98` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C98` |
| `0x000D2C9C` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092C9C` |
| `0x000D2CA0` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092CA0` |
| `0x000D2CA4` | dataword → `0x0006FC80` | tables | `0xnone` | `BE32 word 00 06 FC 80 at file 092CA4` |
| `0x000D2CA8` | dataword → `0x0006FC9A` | tables | `0xnone` | `BE32 word 00 06 FC 9A at file 092CA8` |
**acceptance 0x6FC6A 06FC6A-06FC6B: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**acceptance 0x6FC6C 06FC6C-06FC6D: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**jump table 0xD2C60-0xD2CA8 0D2C60-0D2CAB: 1 static refs; caller regions {'playback-core': 1}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006FC74` | immediate → `0x000D2C60` | playback-core | `0x06FC28` | `LDI:32  #0x000D2C60,R12` |
**word 0xD2C78 0D2C78-0D2C7B: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**word 0xD2C84 0D2C84-0D2C87: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**neighbour 0xD2CAC-0xD2CCB 0D2CAC-0D2CCB: 3 static refs; caller regions {'playback-core': 3}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x00070DAA` | immediate → `0x000D2CAC` | playback-core | `0x070D42` | `LDI:32  #0x000D2CAC,R12` |
| `0x00070DAC` | dataword → `0x000D2CAC` | playback-core | `0x070D42` | `BE32 word 00 0D 2C AC at file 030DAC` |
| `0x00071054` | immediate → `0x000D2CBC` | playback-core | `0x071006` | `LDI:32  #0x000D2CBC,R12` |
**audio 0x67736-0x67860 067736-067860: 25 static refs; caller regions {'playback-core': 24, 'unclassified': 1}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006773C` | direct → `0x000677C0` | playback-core | `0x0676E0` | `BNE:D   0x000677C0` |
| `0x00067748` | direct → `0x00067798` | playback-core | `0x0676E0` | `BEQ     0x00067798` |
| `0x00067750` | direct → `0x0006776C` | playback-core | `0x0676E0` | `BHI     0x0006776C` |
| `0x00067758` | direct → `0x000677A2` | playback-core | `0x0676E0` | `BEQ     0x000677A2` |
| `0x00067760` | direct → `0x0006778E` | playback-core | `0x0676E0` | `BEQ     0x0006778E` |
| `0x00067768` | direct → `0x00067784` | playback-core | `0x0676E0` | `BEQ     0x00067784` |
| `0x0006776A` | direct → `0x000677AC` | playback-core | `0x0676E0` | `BRA     0x000677AC` |
| `0x00067772` | direct → `0x00067784` | playback-core | `0x06776C` | `BEQ     0x00067784` |
| `0x0006777A` | direct → `0x00067798` | playback-core | `0x06776C` | `BEQ     0x00067798` |
| `0x00067782` | direct → `0x000677AC` | playback-core | `0x06776C` | `BNE     0x000677AC` |
| `0x0006778A` | direct → `0x000677C0` | playback-core | `0x06776C` | `BRA:D   0x000677C0` |
| `0x00067794` | direct → `0x000677C0` | playback-core | `0x06776C` | `BRA:D   0x000677C0` |
| `0x0006779E` | direct → `0x000677C0` | playback-core | `0x06776C` | `BRA:D   0x000677C0` |
| `0x000677A8` | direct → `0x000677C0` | playback-core | `0x06776C` | `BRA:D   0x000677C0` |
| `0x000677CA` | direct → `0x0006784E` | playback-core | `0x06776C` | `BNE:D   0x0006784E` |
| `0x000677D6` | direct → `0x00067826` | playback-core | `0x06776C` | `BEQ     0x00067826` |
| `0x000677DE` | direct → `0x000677FA` | playback-core | `0x06776C` | `BHI     0x000677FA` |
| `0x000677E6` | direct → `0x00067830` | playback-core | `0x06776C` | `BEQ     0x00067830` |
| `0x000677EE` | direct → `0x0006781C` | playback-core | `0x06776C` | `BEQ     0x0006781C` |
| `0x000677F6` | direct → `0x00067812` | playback-core | `0x06776C` | `BEQ     0x00067812` |
| `0x000677F8` | direct → `0x0006783A` | playback-core | `0x06776C` | `BRA     0x0006783A` |
| `0x00067800` | direct → `0x00067812` | playback-core | `0x0677FA` | `BEQ     0x00067812` |
| `0x00067808` | direct → `0x00067826` | playback-core | `0x0677FA` | `BEQ     0x00067826` |
| `0x00067810` | direct → `0x0006783A` | playback-core | `0x0677FA` | `BNE     0x0006783A` |
| `0x001F6F64` | immediate → `0x00067800` | unclassified | `0x1F6B58` | `LDI:20  #0x67800,R11` |
**buffers 0x6E4C2-0x6E4F0 06E4C2-06E4F0: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**size checks 0x70C82..0x71174 070C82-071174: 82 static refs; caller regions {'playback-core': 71, 'tables': 8, 'unclassified': 3}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x000702A2` | immediate → `0x00070CF8` | playback-core | `0x07021A` | `LDI:32  #0x00070CF8,R12` |
| `0x000702A4` | dataword → `0x00070CF8` | playback-core | `0x07021A` | `BE32 word 00 07 0C F8 at file 0302A4` |
| `0x000702A8` | annotation → `0x00070CF8` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070CF8` |
| `0x000702AC` | immediate → `0x00070FD4` | playback-core | `0x07021A` | `LDI:32  #0x00070FD4,R12` |
| `0x000702B2` | annotation → `0x00070FD4` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x00070368` | immediate → `0x00070CF8` | playback-core | `0x07021A` | `LDI:32  #0x00070CF8,R12` |
| `0x0007036E` | annotation → `0x00070CF8` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070CF8` |
| `0x00070372` | immediate → `0x00070FD4` | playback-core | `0x07021A` | `LDI:32  #0x00070FD4,R12` |
| `0x00070374` | dataword → `0x00070FD4` | playback-core | `0x07021A` | `BE32 word 00 07 0F D4 at file 030374` |
| `0x00070378` | annotation → `0x00070FD4` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x0007074E` | immediate → `0x00070FD4` | playback-core | `0x0706F0` | `LDI:32  #0x00070FD4,R12` |
| `0x00070750` | dataword → `0x00070FD4` | playback-core | `0x0706F0` | `BE32 word 00 07 0F D4 at file 030750` |
| `0x00070754` | annotation → `0x00070FD4` | playback-core | `0x0706F0` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x0007076A` | immediate → `0x00070FD4` | playback-core | `0x07075C` | `LDI:32  #0x00070FD4,R12` |
| `0x0007076C` | dataword → `0x00070FD4` | playback-core | `0x07075C` | `BE32 word 00 07 0F D4 at file 03076C` |
| `0x00070770` | annotation → `0x00070FD4` | playback-core | `0x07075C` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x00070C00` | direct → `0x00070CEE` | playback-core | `0x070BD2` | `BNC     0x00070CEE` |
| `0x00070C7C` | direct → `0x00070CEE` | playback-core | `0x070C58` | `BRA     0x00070CEE` |
| `0x00070C8A` | direct → `0x00070CB4` | playback-core | `0x070C7E` | `BLS     0x00070CB4` |
| `0x00070CB2` | direct → `0x00070CEE` | playback-core | `0x070C7E` | `BRA     0x00070CEE` |
| `0x00070CBC` | direct → `0x00070CD0` | playback-core | `0x070CB4` | `BNE     0x00070CD0` |
| `0x00070CCE` | direct → `0x00070CEE` | playback-core | `0x070CB4` | `BRA     0x00070CEE` |
| `0x00070D10` | direct → `0x00070D1E` | playback-core | `0x070CF8` | `BEQ     0x00070D1E` |
| `0x00070D1A` | direct → `0x00070D0A` | playback-core | `0x070CF8` | `BC:D    0x00070D0A` |
| `0x00070D20` | direct → `0x00070D42` | playback-core | `0x070CF8` | `BC      0x00070D42` |
| `0x00070D3A` | immediate → `0x00070FCA` | playback-core | `0x070CF8` | `LDI:32  #0x00070FCA,R12` |
| `0x00070D3C` | dataword → `0x00070FCA` | playback-core | `0x070CF8` | `BE32 word 00 07 0F CA at file 030D3C` |
| `0x00070D40` | annotation → `0x00070FCA` | playback-core | `0x070CF8` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070DA6` | direct → `0x00070DC6` | playback-core | `0x070D42` | `BNC:D   0x00070DC6` |
| `0x00070DB6` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DBA` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DBE` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DC2` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070E20` | direct → `0x00070E2E` | playback-core | `0x070DB6` | `BNE:D   0x00070E2E` |
| `0x00070E2C` | direct → `0x00070E36` | playback-core | `0x070DB6` | `BRA     0x00070E36` |
| `0x00070E38` | direct → `0x00070E5A` | playback-core | `0x070E2E` | `BEQ     0x00070E5A` |
| `0x00070E52` | immediate → `0x00070FCA` | playback-core | `0x070E2E` | `LDI:32  #0x00070FCA,R12` |
| `0x00070E54` | dataword → `0x00070FCA` | playback-core | `0x070E2E` | `BE32 word 00 07 0F CA at file 030E54` |
| `0x00070E58` | annotation → `0x00070FCA` | playback-core | `0x070E2E` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070E62` | direct → `0x00070E8A` | playback-core | `0x070E5A` | `BNE:D   0x00070E8A` |
| `0x00070E68` | direct → `0x00070E72` | playback-core | `0x070E5A` | `BEQ     0x00070E72` |
| `0x00070E6A` | immediate → `0x00070FAA` | playback-core | `0x070E5A` | `LDI:32  #0x00070FAA,R12` |
| `0x00070E6C` | dataword → `0x00070FAA` | playback-core | `0x070E5A` | `BE32 word 00 07 0F AA at file 030E6C` |
| `0x00070E70` | annotation → `0x00070FAA` | playback-core | `0x070E5A` | `JMP     @R12          ; 0x00070FAA` |
| `0x00070E82` | immediate → `0x00070FCA` | playback-core | `0x070E72` | `LDI:32  #0x00070FCA,R12` |
| `0x00070E84` | dataword → `0x00070FCA` | playback-core | `0x070E72` | `BE32 word 00 07 0F CA at file 030E84` |
| `0x00070E88` | annotation → `0x00070FCA` | playback-core | `0x070E72` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070E8C` | direct → `0x00070F04` | playback-core | `0x070E8A` | `BNE     0x00070F04` |
| `0x00070E96` | direct → `0x00070EB8` | playback-core | `0x070E8A` | `BEQ     0x00070EB8` |
| `0x00070EB0` | immediate → `0x00070FCA` | playback-core | `0x070E8A` | `LDI:32  #0x00070FCA,R12` |
| `0x00070EB6` | annotation → `0x00070FCA` | playback-core | `0x070E8A` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070F00` | direct → `0x00070F52` | playback-core | `0x070EB8` | `BRA:D   0x00070F52` |
| `0x00070F5E` | direct → `0x00070F88` | playback-core | `0x070EB8` | `BLS     0x00070F88` |
| `0x00070F86` | direct → `0x00070FCA` | playback-core | `0x070EB8` | `BRA     0x00070FCA` |
| `0x00070F9E` | direct → `0x00070FA8` | playback-core | `0x070F88` | `BNC     0x00070FA8` |
| `0x00070FA0` | immediate → `0x00070DD0` | playback-core | `0x070F88` | `LDI:32  #0x00070DD0,R12` |
| `0x00070FA6` | annotation → `0x00070DD0` | playback-core | `0x070F88` | `JMP:D   @R12          ; 0x00070DD0` |
| `0x00070FEC` | direct → `0x00070FFA` | playback-core | `0x070FD4` | `BEQ     0x00070FFA` |
| `0x00070FF6` | direct → `0x00070FE6` | playback-core | `0x070FD4` | `BC:D    0x00070FE6` |
| `0x00070FFC` | direct → `0x00071006` | playback-core | `0x070FD4` | `BC      0x00071006` |
| `0x00071050` | direct → `0x00071070` | playback-core | `0x071006` | `BNC:D   0x00071070` |
| `0x00071060` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x00071064` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x00071068` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x0007106C` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x000710CA` | direct → `0x000710D8` | playback-core | `0x071060` | `BNE:D   0x000710D8` |
| `0x000710D6` | direct → `0x000710E0` | playback-core | `0x071060` | `BRA     0x000710E0` |
| `0x000710E2` | direct → `0x000710FE` | playback-core | `0x0710D8` | `BEQ     0x000710FE` |
| `0x00071106` | direct → `0x00071120` | playback-core | `0x0710FE` | `BNE     0x00071120` |
| `0x000711BC` | immediate → `0x0007107A` | playback-core | `0x0711A4` | `LDI:32  #0x0007107A,R12` |
| `0x000711C2` | annotation → `0x0007107A` | playback-core | `0x0711A4` | `JMP:D   @R12          ; 0x0007107A` |
| `0x000D2CAC` | dataword → `0x00070DB6` | tables | `0xnone` | `BE32 word 00 07 0D B6 at file 092CAC` |
| `0x000D2CB0` | dataword → `0x00070DBA` | tables | `0xnone` | `BE32 word 00 07 0D BA at file 092CB0` |
| `0x000D2CB4` | dataword → `0x00070DBE` | tables | `0xnone` | `BE32 word 00 07 0D BE at file 092CB4` |
| `0x000D2CB8` | dataword → `0x00070DC2` | tables | `0xnone` | `BE32 word 00 07 0D C2 at file 092CB8` |
| `0x000D2CBC` | dataword → `0x00071060` | tables | `0xnone` | `BE32 word 00 07 10 60 at file 092CBC` |
| `0x000D2CC0` | dataword → `0x00071064` | tables | `0xnone` | `BE32 word 00 07 10 64 at file 092CC0` |
| `0x000D2CC4` | dataword → `0x00071068` | tables | `0xnone` | `BE32 word 00 07 10 68 at file 092CC4` |
| `0x000D2CC8` | dataword → `0x0007106C` | tables | `0xnone` | `BE32 word 00 07 10 6C at file 092CC8` |
| `0x005D85FC` | dataword → `0x00070F97` | unclassified | `0xnone` | `BE32 word 00 07 0F 97 at file 5985FC` |
| `0x0066D590` | dataword → `0x00070E1C` | unclassified | `0xnone` | `BE32 word 00 07 0E 1C at file 62D590` |
| `0x006827F0` | dataword → `0x00070F78` | unclassified | `0xnone` | `BE32 word 00 07 0F 78 at file 6427F0` |
**capacities 0x709E6..0x710A0 0709E6-0710A0: 124 static refs; caller regions {'playback-core': 107, 'tables': 8, 'unclassified': 9}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006FFB6` | immediate → `0x00070A30` | playback-core | `0x06FF90` | `LDI:32  #0x00070A30,R12` |
| `0x0006FFB8` | dataword → `0x00070A30` | playback-core | `0x06FF90` | `BE32 word 00 07 0A 30 at file 02FFB8` |
| `0x0006FFBC` | annotation → `0x00070A30` | playback-core | `0x06FF90` | `CALL    @R12          ; 0x00070A30` |
| `0x0006FFC0` | immediate → `0x00070BD2` | playback-core | `0x06FFC0` | `LDI:32  #0x00070BD2,R12` |
| `0x0006FFC6` | annotation → `0x00070BD2` | playback-core | `0x06FFC0` | `CALL    @R12          ; 0x00070BD2` |
| `0x000701B6` | immediate → `0x00070A30` | playback-core | `0x0701A4` | `LDI:32  #0x00070A30,R12` |
| `0x000701B8` | dataword → `0x00070A30` | playback-core | `0x0701A4` | `BE32 word 00 07 0A 30 at file 0301B8` |
| `0x000701BC` | annotation → `0x00070A30` | playback-core | `0x0701A4` | `CALL    @R12          ; 0x00070A30` |
| `0x000701C0` | immediate → `0x00070BD2` | playback-core | `0x0701C0` | `LDI:32  #0x00070BD2,R12` |
| `0x000701C6` | annotation → `0x00070BD2` | playback-core | `0x0701C0` | `CALL    @R12          ; 0x00070BD2` |
| `0x000702A2` | immediate → `0x00070CF8` | playback-core | `0x07021A` | `LDI:32  #0x00070CF8,R12` |
| `0x000702A4` | dataword → `0x00070CF8` | playback-core | `0x07021A` | `BE32 word 00 07 0C F8 at file 0302A4` |
| `0x000702A8` | annotation → `0x00070CF8` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070CF8` |
| `0x000702AC` | immediate → `0x00070FD4` | playback-core | `0x07021A` | `LDI:32  #0x00070FD4,R12` |
| `0x000702B2` | annotation → `0x00070FD4` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x00070368` | immediate → `0x00070CF8` | playback-core | `0x07021A` | `LDI:32  #0x00070CF8,R12` |
| `0x0007036E` | annotation → `0x00070CF8` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070CF8` |
| `0x00070372` | immediate → `0x00070FD4` | playback-core | `0x07021A` | `LDI:32  #0x00070FD4,R12` |
| `0x00070374` | dataword → `0x00070FD4` | playback-core | `0x07021A` | `BE32 word 00 07 0F D4 at file 030374` |
| `0x00070378` | annotation → `0x00070FD4` | playback-core | `0x07021A` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x00070490` | direct → `0x00070A30` | playback-core | `0x07048A` | `CALL:D  0x00070A30` |
| `0x000705A2` | direct → `0x00070A30` | playback-core | `0x07059C` | `CALL:D  0x00070A30` |
| `0x0007066E` | direct → `0x00070A30` | playback-core | `0x07066A` | `CALL:D  0x00070A30` |
| `0x00070718` | direct → `0x00070BD2` | playback-core | `0x0706F0` | `CALL:D  0x00070BD2` |
| `0x0007074E` | immediate → `0x00070FD4` | playback-core | `0x0706F0` | `LDI:32  #0x00070FD4,R12` |
| `0x00070750` | dataword → `0x00070FD4` | playback-core | `0x0706F0` | `BE32 word 00 07 0F D4 at file 030750` |
| `0x00070754` | annotation → `0x00070FD4` | playback-core | `0x0706F0` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x0007076A` | immediate → `0x00070FD4` | playback-core | `0x07075C` | `LDI:32  #0x00070FD4,R12` |
| `0x0007076C` | dataword → `0x00070FD4` | playback-core | `0x07075C` | `BE32 word 00 07 0F D4 at file 03076C` |
| `0x00070770` | annotation → `0x00070FD4` | playback-core | `0x07075C` | `CALL:D  @R12          ; 0x00070FD4` |
| `0x000709CA` | direct → `0x00070A26` | playback-core | `0x070980` | `BRA     0x00070A26` |
| `0x00070A10` | direct → `0x00070A26` | playback-core | `0x0709CC` | `BEQ     0x00070A26` |
| `0x00070A48` | direct → `0x00070A56` | playback-core | `0x070A30` | `BEQ     0x00070A56` |
| `0x00070A52` | direct → `0x00070A42` | playback-core | `0x070A30` | `BC:D    0x00070A42` |
| `0x00070A58` | direct → `0x00070A7A` | playback-core | `0x070A30` | `BC      0x00070A7A` |
| `0x00070A72` | immediate → `0x00070BC8` | playback-core | `0x070A30` | `LDI:32  #0x00070BC8,R12` |
| `0x00070A74` | dataword → `0x00070BC8` | playback-core | `0x070A30` | `BE32 word 00 07 0B C8 at file 030A74` |
| `0x00070A78` | annotation → `0x00070BC8` | playback-core | `0x070A30` | `JMP     @R12          ; 0x00070BC8` |
| `0x00070AEC` | direct → `0x00070AFA` | playback-core | `0x070A7A` | `BNE:D   0x00070AFA` |
| `0x00070AF8` | direct → `0x00070B02` | playback-core | `0x070A7A` | `BRA     0x00070B02` |
| `0x00070B04` | direct → `0x00070B20` | playback-core | `0x070AFA` | `BEQ     0x00070B20` |
| `0x00070B1E` | direct → `0x00070BC8` | playback-core | `0x070AFA` | `BRA     0x00070BC8` |
| `0x00070B28` | direct → `0x00070B52` | playback-core | `0x070B20` | `BLS     0x00070B52` |
| `0x00070B50` | direct → `0x00070BC8` | playback-core | `0x070B20` | `BRA     0x00070BC8` |
| `0x00070B5A` | direct → `0x00070B6E` | playback-core | `0x070B52` | `BNE     0x00070B6E` |
| `0x00070B6C` | direct → `0x00070BC8` | playback-core | `0x070B52` | `BRA     0x00070BC8` |
| `0x00070B76` | direct → `0x00070B92` | playback-core | `0x070B6E` | `BEQ     0x00070B92` |
| `0x00070B90` | direct → `0x00070BC8` | playback-core | `0x070B6E` | `BRA     0x00070BC8` |
| `0x00070BF0` | direct → `0x00070BFE` | playback-core | `0x070BD2` | `BEQ     0x00070BFE` |
| `0x00070BFA` | direct → `0x00070BEA` | playback-core | `0x070BD2` | `BC:D    0x00070BEA` |
| `0x00070C00` | direct → `0x00070CEE` | playback-core | `0x070BD2` | `BNC     0x00070CEE` |
| `0x00070C4A` | direct → `0x00070C58` | playback-core | `0x070BD2` | `BNE:D   0x00070C58` |
| `0x00070C56` | direct → `0x00070C60` | playback-core | `0x070BD2` | `BRA     0x00070C60` |
| `0x00070C62` | direct → `0x00070C7E` | playback-core | `0x070C58` | `BEQ     0x00070C7E` |
| `0x00070C7C` | direct → `0x00070CEE` | playback-core | `0x070C58` | `BRA     0x00070CEE` |
| `0x00070C8A` | direct → `0x00070CB4` | playback-core | `0x070C7E` | `BLS     0x00070CB4` |
| `0x00070CB2` | direct → `0x00070CEE` | playback-core | `0x070C7E` | `BRA     0x00070CEE` |
| `0x00070CBC` | direct → `0x00070CD0` | playback-core | `0x070CB4` | `BNE     0x00070CD0` |
| `0x00070CCE` | direct → `0x00070CEE` | playback-core | `0x070CB4` | `BRA     0x00070CEE` |
| `0x00070D10` | direct → `0x00070D1E` | playback-core | `0x070CF8` | `BEQ     0x00070D1E` |
| `0x00070D1A` | direct → `0x00070D0A` | playback-core | `0x070CF8` | `BC:D    0x00070D0A` |
| `0x00070D20` | direct → `0x00070D42` | playback-core | `0x070CF8` | `BC      0x00070D42` |
| `0x00070D3A` | immediate → `0x00070FCA` | playback-core | `0x070CF8` | `LDI:32  #0x00070FCA,R12` |
| `0x00070D3C` | dataword → `0x00070FCA` | playback-core | `0x070CF8` | `BE32 word 00 07 0F CA at file 030D3C` |
| `0x00070D40` | annotation → `0x00070FCA` | playback-core | `0x070CF8` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070DA6` | direct → `0x00070DC6` | playback-core | `0x070D42` | `BNC:D   0x00070DC6` |
| `0x00070DB6` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DBA` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DBE` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070DC2` | direct → `0x00070DC8` | playback-core | `0x070DB6` | `BRA:D   0x00070DC8` |
| `0x00070E20` | direct → `0x00070E2E` | playback-core | `0x070DB6` | `BNE:D   0x00070E2E` |
| `0x00070E2C` | direct → `0x00070E36` | playback-core | `0x070DB6` | `BRA     0x00070E36` |
| `0x00070E38` | direct → `0x00070E5A` | playback-core | `0x070E2E` | `BEQ     0x00070E5A` |
| `0x00070E52` | immediate → `0x00070FCA` | playback-core | `0x070E2E` | `LDI:32  #0x00070FCA,R12` |
| `0x00070E54` | dataword → `0x00070FCA` | playback-core | `0x070E2E` | `BE32 word 00 07 0F CA at file 030E54` |
| `0x00070E58` | annotation → `0x00070FCA` | playback-core | `0x070E2E` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070E62` | direct → `0x00070E8A` | playback-core | `0x070E5A` | `BNE:D   0x00070E8A` |
| `0x00070E68` | direct → `0x00070E72` | playback-core | `0x070E5A` | `BEQ     0x00070E72` |
| `0x00070E6A` | immediate → `0x00070FAA` | playback-core | `0x070E5A` | `LDI:32  #0x00070FAA,R12` |
| `0x00070E6C` | dataword → `0x00070FAA` | playback-core | `0x070E5A` | `BE32 word 00 07 0F AA at file 030E6C` |
| `0x00070E70` | annotation → `0x00070FAA` | playback-core | `0x070E5A` | `JMP     @R12          ; 0x00070FAA` |
| `0x00070E82` | immediate → `0x00070FCA` | playback-core | `0x070E72` | `LDI:32  #0x00070FCA,R12` |
| `0x00070E84` | dataword → `0x00070FCA` | playback-core | `0x070E72` | `BE32 word 00 07 0F CA at file 030E84` |
| `0x00070E88` | annotation → `0x00070FCA` | playback-core | `0x070E72` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070E8C` | direct → `0x00070F04` | playback-core | `0x070E8A` | `BNE     0x00070F04` |
| `0x00070E96` | direct → `0x00070EB8` | playback-core | `0x070E8A` | `BEQ     0x00070EB8` |
| `0x00070EB0` | immediate → `0x00070FCA` | playback-core | `0x070E8A` | `LDI:32  #0x00070FCA,R12` |
| `0x00070EB6` | annotation → `0x00070FCA` | playback-core | `0x070E8A` | `JMP     @R12          ; 0x00070FCA` |
| `0x00070F00` | direct → `0x00070F52` | playback-core | `0x070EB8` | `BRA:D   0x00070F52` |
| `0x00070F5E` | direct → `0x00070F88` | playback-core | `0x070EB8` | `BLS     0x00070F88` |
| `0x00070F86` | direct → `0x00070FCA` | playback-core | `0x070EB8` | `BRA     0x00070FCA` |
| `0x00070F9E` | direct → `0x00070FA8` | playback-core | `0x070F88` | `BNC     0x00070FA8` |
| `0x00070FA0` | immediate → `0x00070DD0` | playback-core | `0x070F88` | `LDI:32  #0x00070DD0,R12` |
| `0x00070FA6` | annotation → `0x00070DD0` | playback-core | `0x070F88` | `JMP:D   @R12          ; 0x00070DD0` |
| `0x00070FEC` | direct → `0x00070FFA` | playback-core | `0x070FD4` | `BEQ     0x00070FFA` |
| `0x00070FF6` | direct → `0x00070FE6` | playback-core | `0x070FD4` | `BC:D    0x00070FE6` |
| `0x00070FFC` | direct → `0x00071006` | playback-core | `0x070FD4` | `BC      0x00071006` |
| `0x00071050` | direct → `0x00071070` | playback-core | `0x071006` | `BNC:D   0x00071070` |
| `0x00071060` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x00071064` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x00071068` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x0007106C` | direct → `0x00071072` | playback-core | `0x071060` | `BRA:D   0x00071072` |
| `0x000711BC` | immediate → `0x0007107A` | playback-core | `0x0711A4` | `LDI:32  #0x0007107A,R12` |
| `0x000711C2` | annotation → `0x0007107A` | playback-core | `0x0711A4` | `JMP:D   @R12          ; 0x0007107A` |
| `0x00072E2A` | immediate → `0x00070A30` | playback-core | `0x072E1E` | `LDI:32  #0x00070A30,R12` |
| `0x00072E2C` | dataword → `0x00070A30` | playback-core | `0x072E1E` | `BE32 word 00 07 0A 30 at file 032E2C` |
| `0x00072E30` | annotation → `0x00070A30` | playback-core | `0x072E1E` | `CALL:D  @R12          ; 0x00070A30` |
| `0x000D2CAC` | dataword → `0x00070DB6` | tables | `0xnone` | `BE32 word 00 07 0D B6 at file 092CAC` |
| `0x000D2CB0` | dataword → `0x00070DBA` | tables | `0xnone` | `BE32 word 00 07 0D BA at file 092CB0` |
| `0x000D2CB4` | dataword → `0x00070DBE` | tables | `0xnone` | `BE32 word 00 07 0D BE at file 092CB4` |
| `0x000D2CB8` | dataword → `0x00070DC2` | tables | `0xnone` | `BE32 word 00 07 0D C2 at file 092CB8` |
| `0x000D2CBC` | dataword → `0x00071060` | tables | `0xnone` | `BE32 word 00 07 10 60 at file 092CBC` |
| `0x000D2CC0` | dataword → `0x00071064` | tables | `0xnone` | `BE32 word 00 07 10 64 at file 092CC0` |
| `0x000D2CC4` | dataword → `0x00071068` | tables | `0xnone` | `BE32 word 00 07 10 68 at file 092CC4` |
| `0x000D2CC8` | dataword → `0x0007106C` | tables | `0xnone` | `BE32 word 00 07 10 6C at file 092CC8` |
| `0x0034ED78` | dataword → `0x00070C0F` | unclassified | `0xnone` | `BE32 word 00 07 0C 0F at file 30ED78` |
| `0x0034EF78` | dataword → `0x00070C0F` | unclassified | `0xnone` | `BE32 word 00 07 0C 0F at file 30EF78` |
| `0x0034F178` | dataword → `0x00070C0F` | unclassified | `0xnone` | `BE32 word 00 07 0C 0F at file 30F178` |
| `0x0057686C` | dataword → `0x000709EE` | unclassified | `0xnone` | `BE32 word 00 07 09 EE at file 53686C` |
| `0x005D85FC` | dataword → `0x00070F97` | unclassified | `0xnone` | `BE32 word 00 07 0F 97 at file 5985FC` |
| `0x006186D0` | dataword → `0x00070C00` | unclassified | `0xnone` | `BE32 word 00 07 0C 00 at file 5D86D0` |
| `0x0064B264` | dataword → `0x00070A00` | unclassified | `0xnone` | `BE32 word 00 07 0A 00 at file 60B264` |
| `0x0066D590` | dataword → `0x00070E1C` | unclassified | `0xnone` | `BE32 word 00 07 0E 1C at file 62D590` |
| `0x006827F0` | dataword → `0x00070F78` | unclassified | `0xnone` | `BE32 word 00 07 0F 78 at file 6427F0` |
**window 0x888BE-0x888E4 0888BE-0888E4: 1 static refs; caller regions {'playback-core': 1}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x000888AA` | direct → `0x000888CE` | playback-core | `0x088886` | `BNE     0x000888CE` |
**reader 0x7185A 07185A-07185B: 1 static refs; caller regions {'playback-core': 1}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0007173A` | direct → `0x0007185A` | playback-core | `0x071678` | `CALL:D  0x0007185A` |
**decode_cc 0x71A18 071A18-071A19: 2 static refs; caller regions {'movie-ctl': 2}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x000692B4` | immediate → `0x00071A18` | movie-ctl | `0x0692B4` | `LDI:32  #0x00071A18,R12` |
| `0x000692BA` | annotation → `0x00071A18` | movie-ctl | `0x0692B4` | `CALL    @R12          ; 0x00071A18` |
**getter 0x89E54 089E54-089E55: 3 static refs; caller regions {'playback-core': 3}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006A842` | immediate → `0x00089E54` | playback-core | `0x06A74E` | `LDI:32  #0x00089E54,R12` |
| `0x0006A844` | dataword → `0x00089E54` | playback-core | `0x06A74E` | `BE32 word 00 08 9E 54 at file 02A844` |
| `0x0006A848` | annotation → `0x00089E54` | playback-core | `0x06A74E` | `CALL:D  @R12          ; 0x00089E54` |
**layout 0x6E464 06E464-06E465: 3 static refs; caller regions {'playback-core': 3}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x0006F782` | immediate → `0x0006E464` | playback-core | `0x06F780` | `LDI:32  #0x0006E464,R12` |
| `0x0006F784` | dataword → `0x0006E464` | playback-core | `0x06F780` | `BE32 word 00 06 E4 64 at file 02F784` |
| `0x0006F788` | annotation → `0x0006E464` | playback-core | `0x06F780` | `CALL    @R12          ; 0x0006E464` |
**hook 0xD5C00-0xD5C2B 0D5C00-0D5C2B: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**vector 0xDFFFC 0DFFFC-0DFFFF: 0 static refs; caller regions {}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
**FF run 0xD4A38-0xDFBEF 0D4A38-0DFBEF: 86 static refs; caller regions {'unclassified': 86}**
| site | kind → target | caller region | func | instruction / word |
|---|---|---|---|---|
| `0x00064BA8` | immediate → `0x000DC000` | unclassified | `0x064BA4` | `LDI:20  #0xDC000,R0` |
| `0x000A5AFC` | dataword → `0x000D8F5F` | unclassified | `0xnone` | `BE32 word 00 0D 8F 5F at file 065AFC` |
| `0x001EE05C` | immediate → `0x000D5000` | unclassified | `0x1EDEE2` | `LDI:20  #0xD5000,R0` |
| `0x001EE124` | immediate → `0x000D5001` | unclassified | `0x1EDEE2` | `LDI:20  #0xD5001,R1` |
| `0x001EE440` | immediate → `0x000D5000` | unclassified | `0x1EE420` | `LDI:20  #0xD5000,R0` |
| `0x001EEA70` | immediate → `0x000D5000` | unclassified | `0x1EE9FA` | `LDI:20  #0xD5000,R5` |
| `0x001F231C` | immediate → `0x000D5000` | unclassified | `0x1F21D2` | `LDI:20  #0xD5000,R1` |
| `0x002941A8` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541A8` |
| `0x002941AC` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541AC` |
| `0x002941B0` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541B0` |
| `0x002941B4` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541B4` |
| `0x002941B8` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541B8` |
| `0x002941BC` | dataword → `0x000D8680` | unclassified | `0xnone` | `BE32 word 00 0D 86 80 at file 2541BC` |
| `0x00294498` | dataword → `0x000D7280` | unclassified | `0xnone` | `BE32 word 00 0D 72 80 at file 254498` |
| `0x0029449C` | dataword → `0x000D7280` | unclassified | `0xnone` | `BE32 word 00 0D 72 80 at file 25449C` |
| `0x002944A0` | dataword → `0x000D7280` | unclassified | `0xnone` | `BE32 word 00 0D 72 80 at file 2544A0` |
| `0x002944A4` | dataword → `0x000D7280` | unclassified | `0xnone` | `BE32 word 00 0D 72 80 at file 2544A4` |
| `0x003461D4` | dataword → `0x000DEB98` | unclassified | `0xnone` | `BE32 word 00 0D EB 98 at file 3061D4` |
| `0x0036E49E` | immediate → `0x000D8552` | unclassified | `0x26DED6` | `LDI:20  #0xD8552,R13` |
| `0x003EB118` | immediate → `0x000D6012` | unclassified | `0x3EB0F8` | `LDI:20  #0xD6012,R1` |
| `0x003EB148` | immediate → `0x000D7813` | unclassified | `0x3EB12E` | `LDI:20  #0xD7813,R1` |
| `0x003EB17A` | immediate → `0x000D6012` | unclassified | `0x3EB12E` | `LDI:20  #0xD6012,R1` |
| `0x003EB2AE` | immediate → `0x000D7813` | unclassified | `0x3EB25C` | `LDI:20  #0xD7813,R1` |
| `0x003EB2DA` | immediate → `0x000D6012` | unclassified | `0x3EB25C` | `LDI:20  #0xD6012,R1` |
| `0x0046D904` | dataword → `0x000DF8AB` | unclassified | `0xnone` | `BE32 word 00 0D F8 AB at file 42D904` |
| `0x004FA2D4` | dataword → `0x000DB692` | unclassified | `0xnone` | `BE32 word 00 0D B6 92 at file 4BA2D4` |
| `0x00519D80` | dataword → `0x000DC555` | unclassified | `0xnone` | `BE32 word 00 0D C5 55 at file 4D9D80` |
| `0x0051A7B0` | dataword → `0x000DC377` | unclassified | `0xnone` | `BE32 word 00 0D C3 77 at file 4DA7B0` |
| `0x00523540` | dataword → `0x000D8FB3` | unclassified | `0xnone` | `BE32 word 00 0D 8F B3 at file 4E3540` |
| `0x0052377C` | dataword → `0x000D999C` | unclassified | `0xnone` | `BE32 word 00 0D 99 9C at file 4E377C` |
| `0x0052C568` | dataword → `0x000D9D25` | unclassified | `0xnone` | `BE32 word 00 0D 9D 25 at file 4EC568` |
| `0x00544554` | dataword → `0x000D5B58` | unclassified | `0xnone` | `BE32 word 00 0D 5B 58 at file 504554` |
| `0x0057681C` | dataword → `0x000DEBF6` | unclassified | `0xnone` | `BE32 word 00 0D EB F6 at file 53681C` |
| `0x00576820` | dataword → `0x000D93DC` | unclassified | `0xnone` | `BE32 word 00 0D 93 DC at file 536820` |
| `0x00576C6C` | dataword → `0x000D9196` | unclassified | `0xnone` | `BE32 word 00 0D 91 96 at file 536C6C` |
| `0x00577104` | dataword → `0x000D50EF` | unclassified | `0xnone` | `BE32 word 00 0D 50 EF at file 537104` |
| `0x00577108` | dataword → `0x000D58A6` | unclassified | `0xnone` | `BE32 word 00 0D 58 A6 at file 537108` |
| `0x0057710C` | dataword → `0x000D6053` | unclassified | `0xnone` | `BE32 word 00 0D 60 53 at file 53710C` |
| `0x00577110` | dataword → `0x000D67F8` | unclassified | `0xnone` | `BE32 word 00 0D 67 F8 at file 537110` |
| `0x00577114` | dataword → `0x000D6F94` | unclassified | `0xnone` | `BE32 word 00 0D 6F 94 at file 537114` |
| `0x00577118` | dataword → `0x000D7728` | unclassified | `0xnone` | `BE32 word 00 0D 77 28 at file 537118` |
| `0x0057711C` | dataword → `0x000D7EB3` | unclassified | `0xnone` | `BE32 word 00 0D 7E B3 at file 53711C` |
| `0x00577120` | dataword → `0x000D8635` | unclassified | `0xnone` | `BE32 word 00 0D 86 35 at file 537120` |
| `0x00577124` | dataword → `0x000D8DB0` | unclassified | `0xnone` | `BE32 word 00 0D 8D B0 at file 537124` |
| `0x00577128` | dataword → `0x000D9522` | unclassified | `0xnone` | `BE32 word 00 0D 95 22 at file 537128` |
| `0x0057712C` | dataword → `0x000D9C8C` | unclassified | `0xnone` | `BE32 word 00 0D 9C 8C at file 53712C` |
| `0x00577130` | dataword → `0x000DA3EE` | unclassified | `0xnone` | `BE32 word 00 0D A3 EE at file 537130` |
| `0x00577134` | dataword → `0x000DAB48` | unclassified | `0xnone` | `BE32 word 00 0D AB 48 at file 537134` |
| `0x00577138` | dataword → `0x000DB29A` | unclassified | `0xnone` | `BE32 word 00 0D B2 9A at file 537138` |
| `0x0057713C` | dataword → `0x000DB9E4` | unclassified | `0xnone` | `BE32 word 00 0D B9 E4 at file 53713C` |
| `0x00577140` | dataword → `0x000DC127` | unclassified | `0xnone` | `BE32 word 00 0D C1 27 at file 537140` |
| `0x00577144` | dataword → `0x000DC862` | unclassified | `0xnone` | `BE32 word 00 0D C8 62 at file 537144` |
| `0x00577148` | dataword → `0x000DCF95` | unclassified | `0xnone` | `BE32 word 00 0D CF 95 at file 537148` |
| `0x0057714C` | dataword → `0x000DD6C1` | unclassified | `0xnone` | `BE32 word 00 0D D6 C1 at file 53714C` |
| `0x00577150` | dataword → `0x000DDDE5` | unclassified | `0xnone` | `BE32 word 00 0D DD E5 at file 537150` |
| `0x00577154` | dataword → `0x000DE503` | unclassified | `0xnone` | `BE32 word 00 0D E5 03 at file 537154` |
| `0x00577158` | dataword → `0x000DEC19` | unclassified | `0xnone` | `BE32 word 00 0D EC 19 at file 537158` |
| `0x0057715C` | dataword → `0x000DF327` | unclassified | `0xnone` | `BE32 word 00 0D F3 27 at file 53715C` |
| `0x00577160` | dataword → `0x000DFA2F` | unclassified | `0xnone` | `BE32 word 00 0D FA 2F at file 537160` |
| `0x00584250` | dataword → `0x000DC3D5` | unclassified | `0xnone` | `BE32 word 00 0D C3 D5 at file 544250` |
| `0x005CC2A4` | dataword → `0x000DC4E7` | unclassified | `0xnone` | `BE32 word 00 0D C4 E7 at file 58C2A4` |
| `0x005FCF64` | dataword → `0x000D7C00` | unclassified | `0xnone` | `BE32 word 00 0D 7C 00 at file 5BCF64` |
| `0x005FE3B0` | dataword → `0x000D66E8` | unclassified | `0xnone` | `BE32 word 00 0D 66 E8 at file 5BE3B0` |
| `0x00601BE0` | dataword → `0x000DF2DF` | unclassified | `0xnone` | `BE32 word 00 0D F2 DF at file 5C1BE0` |
| `0x006074C0` | dataword → `0x000DE00F` | unclassified | `0xnone` | `BE32 word 00 0D E0 0F at file 5C74C0` |
| `0x00611438` | dataword → `0x000D7800` | unclassified | `0xnone` | `BE32 word 00 0D 78 00 at file 5D1438` |
| `0x006188F4` | dataword → `0x000D883F` | unclassified | `0xnone` | `BE32 word 00 0D 88 3F at file 5D88F4` |
| `0x0061E6F8` | dataword → `0x000D97FE` | unclassified | `0xnone` | `BE32 word 00 0D 97 FE at file 5DE6F8` |
| `0x0063A7D4` | dataword → `0x000D88AF` | unclassified | `0xnone` | `BE32 word 00 0D 88 AF at file 5FA7D4` |
| `0x0063D878` | dataword → `0x000D7FC4` | unclassified | `0xnone` | `BE32 word 00 0D 7F C4 at file 5FD878` |
| `0x0064FEDC` | dataword → `0x000DFA00` | unclassified | `0xnone` | `BE32 word 00 0D FA 00 at file 60FEDC` |
| `0x00657B28` | dataword → `0x000D8080` | unclassified | `0xnone` | `BE32 word 00 0D 80 80 at file 617B28` |
| `0x00657BBC` | dataword → `0x000D8080` | unclassified | `0xnone` | `BE32 word 00 0D 80 80 at file 617BBC` |
| `0x0065FC34` | dataword → `0x000D80FE` | unclassified | `0xnone` | `BE32 word 00 0D 80 FE at file 61FC34` |
| `0x0065FE84` | dataword → `0x000D8007` | unclassified | `0xnone` | `BE32 word 00 0D 80 07 at file 61FE84` |
| `0x006714BC` | dataword → `0x000D8002` | unclassified | `0xnone` | `BE32 word 00 0D 80 02 at file 6314BC` |
| `0x00697108` | dataword → `0x000DF810` | unclassified | `0xnone` | `BE32 word 00 0D F8 10 at file 657108` |
| `0x006D39A8` | dataword → `0x000D8080` | unclassified | `0xnone` | `BE32 word 00 0D 80 80 at file 6939A8` |
| `0x006E2870` | dataword → `0x000DF807` | unclassified | `0xnone` | `BE32 word 00 0D F8 07 at file 6A2870` |
| `0x008A8488` | dataword → `0x000D9305` | unclassified | `0xnone` | `BE32 word 00 0D 93 05 at file 868488` |
| `0x008AAC1C` | dataword → `0x000D8C05` | unclassified | `0xnone` | `BE32 word 00 0D 8C 05 at file 86AC1C` |
| `0x008AD190` | dataword → `0x000D8C05` | unclassified | `0xnone` | `BE32 word 00 0D 8C 05 at file 86D190` |
| `0x008B4F9C` | dataword → `0x000DE305` | unclassified | `0xnone` | `BE32 word 00 0D E3 05 at file 874F9C` |
| `0x008FE214` | dataword → `0x000DA806` | unclassified | `0xnone` | `BE32 word 00 0D A8 06 at file 8BE214` |
| `0x009F09F8` | dataword → `0x000DFB56` | unclassified | `0xnone` | `BE32 word 00 0D FB 56 at file 9B09F8` |
| `0x00A1C428` | dataword → `0x000DAF1C` | unclassified | `0xnone` | `BE32 word 00 0D AF 1C at file 9DC428` |


# Boot and recovery deep dive (2026-12-26)

**Assignment (Claude Code, from the user):** what runs from power-on, and whether a
bad patch can be recovered from. Read first: `docs/BRICK-SAFETY.md` (correction at
end), `docs/switch-study/3-code-space-risk.md` §4, `docs/CROP-SWITCH-STUDY.md`.
Five items: (1) full start-up chain, (2) the update path, (3) other ways in,
(4) a reach map, (5) MAIN24 patch overlap. Use the emulator where it can prove
something; computed calls are not proof of absence.

**Strict rule from the user:** DO NOT GUESS AND DO NOT ASSUME. Only `[code]`
(disassembly / decoded image / repo tools / patch DB), `[emulator]` (harness run)
and `[camera]` (camera-observed, quoted from project docs) are answers;
otherwise `[unknown]` plus what would settle it. No inferred causes or
predictions presented as answers. `[doc claim]` quotes a project note with
file + line and is **not** a code proof. Read-only: no builds, no SD-card
writes, no flash, no commit/push, no USB.

**Method:** five parallel agents, one per item, each with the same strict rule
and limits, each writing its own file under `docs/boot-study/`
(`1-startup-chain.md`, `2-update-path.md`, `3-other-ways-in.md`,
`4-reach-map.md`, `5-patch-overlap.md`). I then re-checked their key claims
myself against the disassembly, decoded image and patch DB before merging here;
§6 lists the corrections. The detailed evidence stays in those five files;
this document is the merged answer. The checkable map is in
`docs/BOOT-REACH-MAP.md`.

**Sources / conventions** `[code]`: full disassembly `d3200-b1-full.asm`;
decoded stock image `b830104a.bin` (13,107,198 B = decoded block1 minus its 2
CRC bytes, loaded at mem `0x40000`, covers `0x40000`–`0xCBFFFD`);
`mem = image_offset + 0x40000 = patch file_offset + 0x40000`; ROM data
big-endian; container XOR already applied; patch DB
`tools/d3200-0104-patches.json` (99 patch sets, 976 changes, all
`file_idx=1`); `tools/patch-firmware.js`, `tools/verify-image.py`,
`tools/xor-tables.json`, `tools/d3200-0104.dfr.txt`; emulator harnesses in
`tools/fr-harness/` with classes/jar at
`tools/nikon-firmware-tools/Java/Emulator/batch_build/`. Emulator limits
`[emulator]`: no kernel (µITRON tasks, events, `INT #0x40`), no DMA, no
external interrupts, no real flash/SD, no sensor/codec/serial peripherals;
partial boot only; a zero-access watchpoint is a non-observation, not proof.

---

## 1. Full start-up chain

### 1.1 Reset vector and the first instructions `[code]`

- Vector table `0xDFC00`–`0xDFFFF`: 256 big-endian u32 handler pointers
  (`d3200-b1-full.asm`); word at `0xDFFFC` (slot 255) = **`0x00040000`** →
  points at mem `0x40000` `[code]`.
- First instruction at `0x40000`: `9F80 5000 0000 LDI:32 #0x50000000,R0`;
  boot code sets `TBR = 0xDFC00` at `0x40060` (`LDI:32 #0x000DFC00,R0`) and
  `0x40066` (`MOV R0,TBR`) `[code]`. Kernel µITRON string at `0x40D92`; kernel
  setup at `0x40D46` calls 12 init routines; `0x40DFE` loads `0xD3CD8`, then
  `0x40E2C` is `RETI` `[code]`. `0x40F02` loads `#0x000D3468,R2` (task table)
  `[code]`.
- `[unknown]`: whether the FR hardware reset actually fetches the word at
  `0xDFFFC`; what `RETI` at `0x40E2C` starts; reset-vector hardware semantics.
  Settle: hardware/boot-ROM documentation or a DMA/kernel-capable emulator;
  camera USB read of TCB state after power-on (not performed).

### 1.2 Resident code `0xE0000`–`0xFFFFF` `[code]` + `[unknown]`

- The decoded image has **131,072 bytes, all `0xFF`** there `[code]`.
- Yet the disassembly contains **263 computed `CALL` sites into that range (43
  annotated targets)**, 18 computed `JMP`s via resident jump tables from
  `0xAB046`–`0xB1444`, and reads of pointer word `0xFFBC0`
  (`0x197EEA LDI:20 #0xFFBC0,R0`, plus three others) `[code]`. The updater's
  programming steps stop at `0xDFFFF` `[code]` (§2.2).
- `[unknown]`: what runs there, who writes it, whether it can load firmware
  from the card, and the value of `0xFFBC0` on the camera. `BRICK-SAFETY.md:237`
  `[doc claim]`: "The update file leaves `0xE0000`-`0xFFFFF` blank, and main
  code calls into that range: resident code is on the camera that we do not
  have. Whether it can load firmware from the card is unknown." Settle: camera
  USB read of `0xE0000`–`0xFFFFF` and `0xFFBC0` (not performed); resident-code
  dump via hardware tools.

### 1.3 block0 `[code]` + `[doc claim]` + `[unknown]`

- Container header: u32 block count at file `0x20` = 2; record 0 at `0x30`
  (name `a830m0103000.bin`, offset `0x70`, length `0xC0002`), record 1 at
  `0x50` (`b830104a.bin`, offset `0xC0072`, length `0xC80000`); block0 CRC
  `CF15` at `0xC0070`, block1 CRC `AD8B` at `0xD40070`; 16 trailing bytes at
  `0xD40072`–`0xD40081` `[code]`.
- Decoded block0: 597,552 non-`FF` bytes of 786,434 (188,882 `FF`); prefix
  `3C1ABFC0 275A0500 03400008 00000000`, which is MIPS
  `lui k0,0xBFC0; addiu; jr k0; nop` `[code]`; last two bytes `CF15` `[code]`.
- `[doc claim]` `BRICK-SAFETY.md:238`: "Block0 is MIPS code for the second
  processor, not the main processor's boot block as section 3 and others say."
- `[unknown]`: block0's role at power-on, which CPU executes it, and its
  relationship to the codec CPU (`docs/ENCODER-PROGRAM.md` §2.3). Settle:
  identify that CPU and the second-processor boot path from hardware docs or a
  decoded block0 dump.

### 1.4 Start of block1, loaders, copy mechanism `[code]` + `[emulator]`

- Task table `0xD3468` (77 records × 28 B, `0xD3468`–`0xD3CD3`); task 27
  (priority 1, attrs `0xC0000000`, entry `0x100108`, task-table word
  `0xD3754` = `0x00100108`) calls the **start-up loader `0x1977F8`** at
  `0x100230` (`CALL @R12 ; 0x001977F8`) `[code]`.
- `0x1977F8` checks "ENDM" (`0x454E444D`) at flash `0xD40000` /
  mirror `0xD60000` + `0x186EC`; sets pointer word `0x9D9E4294` =
  `0x9D979D64` (`0x197820 ST R8,@R9`); enqueues **DMA copies** via `0x243D8C`
  (descriptor `0xD00`, completion ISR vector 201 → `0x4362E`) `[code]`. Its
  twin `0x195D5A` uses `memcpy 0x26C1A0` `[code]`; `0x195D5A` is loaded at
  `0x206A5C` and called at `0x206A62` inside the USB `0xFC01` handler
  `0x206A2A` `[code]`.
- `[emulator]` `SensorProof` on the stock image: with blank flash, the block at
  `0x9D979D64` equals the ROM default copy `0x296C00` (0x186F0 bytes).
  `WatchProof` partial boot reached `0x1E15E2`; item 5's harness showed the
  loader requests `0x297200`+`0x180F0` (no ENDM) or `0xD40600`+`0x180F0`
  (ENDM) `[emulator]`.
- `[unknown]`: whether the DMA copies actually complete on the camera before
  the menu, and whether task 27 is started by `RETI` at `0x40E2C`. Settle:
  camera USB read of `0x9D979D64` after power-on (not performed); a
  DMA/kernel-capable emulator.

### 1.5 Task creation order `[code]` + `[unknown]`

Proven: 77 task records in `0xD3468`; task 28 entry `0x1230A2` (word
`0xD3770`), task 29 `0x126E5A` (word `0xD378C`), task 27 `0x100108` (word
`0xD3754`) `[code]`. `switch-study/3-code-space-risk.md` §4.1 `[doc claim]`
says task 28 waits for event flag `0x1C` bit `0x4` before doing anything; the
only setter found is `0x126A02` in `0x12692A`, reached from interrupt handler
`0x42F78` (vector word `0xDFF80`) and a stub `0x1A0296` (pointer word
`0x441EBC`) `[code]`/`[unknown]` for who uses the stub.
`[unknown]`: the creation order of the 77 tasks, which are created at
start-up, and whether the branch conditions along any static chain are ever
true. Settle: run the kernel in an emulator (not possible with present
harnesses), or a camera USB read of task-state RAM after power-on.

### 1.6 Tables / settings read before the menu — proven vs `[unknown]`

Proven `[code]`:
- Task table `0xD3468` read at `0x40F02`; vector table `0xDFC00` set as TBR at
  `0x40066`; `0x4099E` copies UI/display-tree data from `0x436A94` to RAM
  `0x9D313838`; `0x40A0A` copies writer source `0x455AC4` (§2.2).
- Settings default copy `0x296C00`–`0x2AF2EF` (`0x186F0` bytes) is the loader's
  ROM fallback; settings RAM base `0x9D979D64`, pointer `0x9D9E4294`,
  flash `0xD40000` / mirror `0xD60000`, "ENDM" at `+0x186EC` `[code]`.
- Settings descriptor table `0x304D0C`–`0x30531B` (97 records × 16 B) has 8
  `LDI:32 #0x00304D0C` readers (`0x1B4E44`, `0x1B4E8A`, `0x1B4EE4`,
  `0x1B4F12`, `0x1B4F54`, `0x1B4FBC`, `0x1B4FEC`, `0x1B5016`) `[code]`.
- Settings RAM `0x9D264000`–`0x9D265FFF` has 4,046 static `LDI:32` references
  (434 distinct addresses; 65 into `0x9D264599`) `[code]`.
- `[emulator]` `PlayProof` runs layout `0x6E464` on the stock image and prints
  the four GOP-buffer addresses; `Boot4Probe` proved reads of `0x303EA0` at
  `0x1A09DE` and `0x304D44` at `0x1B4FCA` `[emulator]`.

`[unknown]`: which of the above are actually reached **before the menu** on
the camera; every table/setting read before the menu as a complete list;
whether the descriptor table, `0x9D264xxx` bytes, vector/task tables or updater
core are reached in that window. Settle: camera USB reads of named RAM addresses
after power-on without using the menu (not performed; never with ids ≥53
installed), or a kernel-capable emulator. Static call chains prove only that
paths exist, not that conditions are true `[code]`.

---

## 2. The update path

### 2.1 Proven chain `[code]`

`0x438DFC` (pointer word = `0x389676`) → `0x38967E` `CALL @R12 ; 0x197C32`
→ updater core `0x197C32`–`0x199FFF` `[code]`. Within it:

| step | address | proven role |
|---|---|---|
| filename patterns | `0x301170`–`0x3011E0`, matched by `0x1987F8` | `D3200???.BIN` pattern → `0x198952` validation `[code]` |
| header/table load, parse | `0x199C4C`, `0x199DD6` | header + block-table load/parse `[code]` |
| XOR decode | `0x199EC2` | uses ROM tables `0x3012B8`/`0x3013B8`/`0x3014B8` (+`0x000`, `+0x100`, `+0x200` byte indexing) `[code]` |
| card → `0x90000000` staging | `0x19889A` | reads `[code]` |
| CRC state machine | `0x198262` | 6 calls to `0x1A09C8` (table `0x303EA0`), zero residual required `[code]` |
| second state machine | `0x1984E2` | tables `0x301260`/`0x301280`/`0x30129C` `[code]` |
| handoff | `0x19A018` | → RAM writer `0x9DA8F806` (= ROM `0x456456`) `[code]` |

**XOR table nuance (verified by me)** `[code]`: the three ROM tables are
`tools/xor-tables.json`'s `Xor_Ord1/2/3` XOR a per-table constant
(`0x40`, `0xCB`, `0x8B`); the constants XOR to `0`, so the combined decode is
identical. Applying the ROM-table algorithm to the encoded stock container
puts the decoded block1 first 16 bytes at offset `0xC0072` `[code]`.
`[emulator]` `0x199EC2` reproduces the stock header and block1 bytes.

**Writer** `[code]`: copied at boot by `0x40A00` (`LDI:32 #0x1160,R13`) and
`0x40A0A` (`LDI:32 #0x455AC4,R1`), `0x1160` bytes, to RAM
`0x9DA8EE74`–`0x9DA8FFD3`. `0x456456` is the RAM-writer's ROM image.

### 2.2 Erase and write order `[code]`

| step | site | range |
|---|---|---|
| erase 1 | `0x456504` | `0xC0000`–`0xDFFFF` |
| erase 2 | `0x456524` | `0x40000`–`0xDFFFF` |
| erase 3 | `0x456538` | `0x100000`–`0xCA0000` |
| optional erase | `0x456556` | `0xCC0000`–`0xD3FFFF` + markers |
| bulk write | `0x4565D2` | `0x100000`–`0xCBFFFF` |
| **written last** | `0x4565EC`–`0x4565FA` | `0x40000`–`0xDFFFF` (`0x40000`, len `0xA0000`) |
| retries | `0x456600` | 3 retries `[code]` |

`BRICK-SAFETY.md:240` `[doc claim]`: "Interrupted update (battery, power): the
start-up area is erased first and written last; keep the battery full." The
code proves a `0x40000`–`0xDFFFF` range is written last; its "start-up area"
definition is `[unknown]`.

### 2.3 Checksums `[code]` + `[unknown]`

- CRC routine `0x1A09C8` (table `0x303EA0`–`0x30409F`, 512 B) has **13 call
  sites** total (verified); 10 in `0x197000`–`0x199FFF`, 3 inside
  `0x197C32`–`0x199FFF`, **none** in boot region `0x40000`–`0x40DFD`
  `[code]`. `[emulator]` it returns `0xAD8B` on block1 data and `0x0000` with
  its CRC appended.
- Container block CRCs: CRC-16/CCITT init 0, poly `0x1021`, over decoded
  block minus last 2 bytes, big-endian (`patch-firmware.js`,
  `verify-image.py`) `[code]`.
- `[unknown]`: the exact data covered by each CRC call, whether the camera
  checks CRCs at update time or boot, whether anything verifies the program in
  flash at boot, and power-loss behaviour mid-update. Settle: trace each
  caller's buffer arguments; camera test with a deliberately bad CRC (not
  performed); hardware-trace of the erase/write sequence.

### 2.4 Dependencies and unknowns `[code]` + `[unknown]`

Declared dependencies `[code]`: card driver / FAT file API (`0x1641DC` etc.),
`0x90000000` staging, RAM writer region, XOR tables, CRC table, header/block
table. `BRICK-SAFETY.md:236` `[doc claim]`: "The 'Firmware version > Update'
code and the flash writer are part of the main program (block1:
`0x197C32`-`0x199FFF`, writer copied to RAM from `0x455AC4`). No other way
into the updater [was found]".
`[unknown]`: the menu trigger for `0x438DFC`→`0x389676`; battery-gate
identity; FAT long-file-name mapping; the updater→FAT link; boot-time
verification of the flashed image. Settle: trace `0x438DFC`'s consumers and the
branch conditions along `0x389676`; instrument the card driver in an
emulator with real flash (not available).

---

## 3. Is there any other way in?

### 3.1 What is proven `[code]` + `[emulator]`

- PTP/service command table `0x356968`–`0x356FE3` (83 × 20 B, 83 distinct
  opcodes); dispatcher `0x20C294` uses stride `0x14`; record fields
  opcode/check/flag/two handlers `[code]`. 80/83 handlers call the service
  gate `0x20B714` (72 static call sites) `[code]`. `0xFC01` (`0x206A2A`)
  reloads settings via `0x195D5A` `[code]`. Six commands have static
  flash-write chains: `FC31`, `FC32`, `FCC1`, `FC94`, `FD63`, `FD80`
  `[code]`; `FE34` (`0x20ADEA`) reads memory with no write `[code]`.
- `[emulator]` `GateProof` on the real `0x20ADEA` handler: state
  `[0x9D321598]=1` and `*(R5)==0x18` → read path `0x20AE7A`; state 0 →
  `0x20B736`; param 0 → `0x20B7EC` `[emulator]`.
- **No static reference found** from any PTP handler to the updater
  `0x197C32` (sole reference `0x389678`) or to a firmware-image write
  `[code]` — computed calls not excluded.
- Boot region `0x40000`–`0x40820`: 4 loads (status polls), one call
  (`0x1E13C0`), no key or card-file reads `[code]`. No key-combo /
  service / test / factory string or driver found; 560 debug calls go to the
  empty stub `0x197C28` (`STM0`, `ENTER`, `LEAVE`, `RET`); no UART/serial/debug
  port strings or drivers `[code]` — computed calls not excluded.
- Vector table `0xDFC00`: 204 entries = `0x40B4C`, which loads `0x40AD6`, an
  endless `0x00`/`0x80` toggle of `0x5000010C`; no recovery vector found
  `[code]`.
- Container has exactly 2 blocks `[code]`; `0xD40000`/`0xD60000` is a
  settings/capture-list mirror with an "ENDM" marker, not a second firmware
  copy `[code]`; `0xE0000`–`0xFFFFF` is blank yet has 263 static calls from
  `0xAB000`–`0xB1FFF` `[code]`.
- `[code]` + `[camera]`: the only proven recovery is the menu-driven SD
  reflash on a working main program (one `[camera]`-supported stock reflash in
  `KNOWLEDGE-MAP.md` §13); USB reads are diagnostic.

### 3.2 What is `[unknown]` (each with its settling trace in item 3's U1–U9)

power-on key combos; a card file checked at boot; USB service mode without a
working main program; USB firmware-image writes via unnamed commands; a
watchdog hardware fallback; a serial/service connector; a second firmware
copy; and whether resident code in `0xE0000`–`0xFFFFF` can load firmware from
the card `[unknown]`. Also `[doc claim]` rather than code proof: "Unplug USB
first (Update button is hidden while USB is connected)"
(`TESTING.md:59`) and the USB-safety rule for ids ≥53
(`HANDOVER-TO-OPENCODE.md`) `[doc claim]`.

### 3.3 What `BRICK-SAFETY`'s correction actually says

`BRICK-SAFETY.md:234-240` `[doc claim]`, quoted: "if a flash leaves the main
program unable to start as far as the menu, **assume the camera cannot be
recovered without hardware tools**. This applies to code changes and also to
data values read [at start-up, by the menu, the card driver or the updater]".
That is a **safety convention plus static findings**, not proof of
unrecoverability and not proof of an alternative way in. Code proves the
static findings in §3.1; the absence of another entry path is `[unknown]`
because computed calls and resident code cannot be excluded.

---

## 4. Reach map

Full map: `docs/BOOT-REACH-MAP.md`. Summary of what the map contains `[code]`:
17 address ranges × four contexts (power-on / menu usable / card handling /
update), with every "reached" cell carrying the exact call site or reader, and
`[unknown]` elsewhere — **never "not reached"**. Checkable address lists, a
"no static reference found (computed call not excluded)" section, U1–U13
settling tests, and a `[doc claim]` vs disassembly table.

Key proven entries `[code]`: `0x40060` TBR=`0xDFC00`; `0x40F02` reads task
table `0xD3468`; `0x4099E` (`0x436A94`) and `0x40A0A` (`0x455AC4`) boot
copies; `0x100230`→`0x1977F8`→`0x296C00`; `0x212F02` reads gate `0x357710`
(base set at `0x212ECE`); `0x1998E4`→`0x1B4FBC` reads `0x304D0C`;
`0x38967E` calls updater `0x197C32`; writer step `0x4565EC`–`0x4565FA`;
patch-DB span `0x610DA`–`0x995E21` with 0 sites in header/block0/boot code.

---

## 5. MAIN24 patch overlap

MAIN24 ids: 8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96.

Verified by me `[code]`: **130 sites**, all `file_idx=1`,
`mem = file_offset + 0x40000`, all 130 `orig` byte strings match the decoded
stock image (0 mismatches); 101 at/near instruction boundaries, 29 ROM-data
sites.

**Proven address collisions with a boot reader** `[code]`: 23 sites (ids
54/56/57/59/68) lie **inside the settings default copy
`0x296C00`–`0x2AF2F0`**, which the start-up loader `0x1977F8` reads
(chain: task 27 word `0xD3754` = `0x00100108` → `0x100230` → `0x1977F8` →
`0x1977FE`/`0x1978CA`/`0x1978EA`). These are the patch bytes on a proven
start-up-read range; whether the branch conditions along that chain are ever
true is `[unknown]`.
**Proven menu collision** `[code]`: id 40 `0x1B2110` via descriptor record 4
(`0x304D58` = `0x1B489C`) → `0x1B20FA`. No card/update collision among the
traced readers `[code]` — not proof of absence.

**Ranges with patch bytes inside** `[code]`: bitrate function `0x63940`–`0x63D00`
(72 id-24 sites); GOP getter `0x63D1A` (id 96); PTP-handler region
(`0x208284`, `0x20829A`, `0x2082A8`, `0x20B770`, `0x20B7C6`, `0x20B7E2`,
`0x20B826`, `0x20B842`, 8 id-40 sites) including service-gate code; menu
immediates `0x39B142`, `0x39B284`, `0x429954`, `0x429A96` (4 id-60 sites);
the sensor/frame/row/exposure/anti-flicker/chip-2 lists in the settings copy.

**Ranges with no patch byte inside (traced readers)** `[code]`: settings
descriptor table `0x304D0C`, PTP command table `0x356968`–`0x356FE4`, codec
setup `0x87CBA`/`0x89F9E`, start-up loaders `0x1977F8`/`0x195D5A`, updater
`0x197C32`–`0x199FFF`, flash writer `0x455AC4`, CRC routine/table, task/vector
tables, resident `0xE0000`–`0xFFFFF`, boot-copied UI block
`0x436A94`–`0x44924C`, header/block table, block0. Computed calls and CRC/DMA
coverage remain `[unknown]`.

`[emulator]` item 5's harnesses: GOP getter returns 30→15 for input 1; menu
immediate 30→24; loader DMA requests on both ENDM branches.
`[unknown]`: chain conditions, computed calls, resident code, card-chain
identity and recovery.

---

## 6. Verification notes (corrections applied to the agent reports)

1. **CRC call count**: item 2/4 said "6× in the updater". Verified: 13 `CALL`
   sites to `0x1A09C8` in the whole disassembly; 10 in `0x197000`–`0x199FFF`;
   6 in `0x198262`–`0x1984E2` (the state machine); 3 in `0x197C32`–`0x199FFF`;
   0 in boot region. This document uses the range-qualified numbers `[code]`.
2. **ROM XOR tables**: they are not byte-equal to `tools/xor-tables.json`; each
   differs by a constant (`0x40`, `0xCB`, `0x8B`, triple XOR = 0), so the
   combined decode is identical. Verified `[code]`.
3. **Vector defaults**: 204 entries equal `0x40B4C`, which loads `0x40AD6`
   (endless toggle); no vector entry equals `0x40AD6` directly `[code]`.
4. **Gate `0x357710`**: set as `R9` at `0x212ECE`, read at `0x212F02`
   (`LDUH @(R13,R9),R4`), not a literal at `0x212F02` `[code]`.
5. **block0 non-`FF` count** 597,552 refers to the **decoded** block0; the
   still-encoded container gives 783,322 `[code]`.
6. All five agents' headline claims (reset word `0xDFFFC` = `0x00040000`,
   writer copy `0x1160` bytes from `0x455AC4`, 976 DB sites, 130 MAIN24 sites,
   23 settings-copy collisions, 72 gate calls, 560 debug calls to stub
   `0x197C28`, 2 blocks) were independently re-checked and hold `[code]`.

---

## 7. Bottom line: what is actually settled

**Proven** `[code]`/`[emulator]`/`[camera]`: the reset path starts at mem
`0x40000` with vector word `0xDFFFC`; boot code sets TBR, reads the task table
and copies UI data and the flash writer into RAM; task 27 calls a loader that
reads the settings default copy `0x296C00` (or the flash mirror); the updater
is part of the main program (`0x197C32`–`0x199FFF`) and writes
`0x40000`–`0xDFFFF` last; one stock reflash from a patched state worked on the
camera `[camera]`; 23 MAIN24 patch bytes sit in a start-up-read range.

**`[unknown]` — the question that matters**: whether a bad patch that stops the
main program before the menu can be recovered from; what resident code
`0xE0000`–`0xFFFFF` does and whether it can load firmware from the card;
whether any key combo, boot-time card file, USB service command, serial path,
watchdog fallback or second copy provides another way in; whether the camera
checks CRCs at update or boot; and whether the branch conditions on every
static chain are ever true. Computed calls are not proof of absence, so no
"there is no other way" claim is made. Each unknown has a settling trace in the
five item files and in `docs/BOOT-REACH-MAP.md` §U1–U13; none of those tests
was performed here.

**Safety conclusion**: the strict-rule answer is `[unknown]`. The project's
convention (`BRICK-SAFETY.md:239` `[doc claim]`) is to assume no recovery
without hardware tools; the code proves static findings consistent with that
convention but does not prove unrecoverability or an alternative path.

---

## 8. Rules honored

Read-only: no build, SD-card write, flash, commit/push or USB. Emulator runs
used the decoded stock image and in-memory bytes only; new harnesses were
compiled into `%LOCALAPPDATA%\Temp\opencode\` by the agents, never into the
repo; only the five `docs/boot-study/` files plus this document and
`docs/BOOT-REACH-MAP.md` were created. Every answer is tagged `[code]`,
`[emulator]`, `[camera]`, `[doc claim]` or `[unknown]` with a trace; no guess
or assumption is presented as an answer.

## Update 2026-12-26: resident code read from the camera

The 128 KB at `0xE0000`-`0xFFFFF` was read over USB (two identical copies). Full trace: [RESIDENT-CODE.md](RESIDENT-CODE.md). From disassembly only, nothing tested by a flash:

- The reset word at `0xFFFFC` is `0xE0000`. The resident code stays in control if port `0x50000119` bit 2 is 0, or the word at `0xDFFFC` is `FFFFFFFF`; otherwise it jumps to the main program.
- It can then flash a card file `R830????.BIN` of exactly 13,107,200 bytes (decoded main program). It does not accept the official update file.
- `L830????.BIN` overwrites the resident code itself. **Never put an L830 or R830 file on a card.**
- With nothing held, port `0x50000119` read `0xA4` (bit 2 set) on the running camera. Which control clears it is unknown.

So recovery from a complete but broken main program is **not proven**. Earlier statements that reset starts at `0x40000` are wrong.

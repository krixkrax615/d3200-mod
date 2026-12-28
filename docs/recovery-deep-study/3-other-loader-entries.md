# Item 3 — every way to reach the loader other than bit 2 / blank `[0xDFFFC]`

Agent C, read-only static trace, 2026-12-27. No USB, SD, flash, build (in the repo), commit or push.
Harness `AgentC_VectorFetch.java` was created/compiled only in
`%USERPROFILE%\AppData\Local\Temp\opencode\`; large scans used `ctx_execute`/python.

**Tags**: `[code]` (disassembly, decoded image, resident.bin/ramdata.bin, emulator Java source),
`[emulator]` (run of the project's emulator classes), `[camera]` (quoted camera observation),
`[doc claim]` (quoted project note, not code proof), `[unknown]` (not settled; a settling test is
given). Computed calls are not proof of absence: every absence is stated as
"no static reference found (computed call not excluded)".

**Sources used**: `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`, `docs/BOOT-AND-RECOVERY.md`,
`docs/BOOT-REACH-MAP.md`, `docs/recovery-pin-study/*.md`, `docs/boot-study/3-other-ways-in.md`,
`docs/BRICK-SAFETY.md` [doc claim]; `resident.asm` / `resident.bin`, `ramcode.asm` /
`ramdata.bin`, `d3200-b1-full.asm`, `decoded-d3200/b830104a.bin`, `FrInstructionSet.java`,
`FrCPUState.java`, `FrEmulator.java`, `FrInterruptController.java`, `AutoAllocatingMemory.java`
[code].

**Method** [code]: byte offsets are `mem - 0xE0000` in `resident.bin` (131072 B = 0x20000,
0xE0000–0xFFFFF), `mem - 0x8008BCD8` in `ramdata.bin` (1320 B = 0x528), and
`mem - 0x40000` in `decoded-d3200/b830104a.bin` (13107198 B; mem 0x40000–0xCBFFFD).
`ramcode.asm` is a linear CODE:16 disassembly of 0x800813D0–0x8008BCD7; `resident.asm` is a
linear CODE:16 disassembly of 0xE0000–0xFFFFF, so regions of it are data. `d3200-b1-full.asm`
has 1,132,808 lines / 1,083,826 disassembly lines, 26 sections, all `CODE:16` or `DATA:W`.

## 0. Context facts re-verified before use [code]

* `0xE028C BEQ 0xE02A0` on `0x50000119` bit mask `0x04`; `0xE029C BEQ 0xE02A0` on
  `[0xDFFFC] == 0xFFFFFFFF`; `0xE029E JMP @R1` to `[0xDFFFC]` (stock `0x00040000`) — `resident.asm`
  0xE026A–0xE029E. `0xE027E` writes `(([0x50000119] & 0x04) << 5)` to `0x50000102`, i.e. 0x80 or
  0x00 [code].
* Kernel copy blocks `0xE0AEA`–`0xE0BEA`, TBR set to `0x8008C200` at `0xE0018` and `0xE0BF2`,
  `JMP @R0` to `0x800802EE` at `0xE0BFA` [code].
* Kernel table image `0xE0C54`–`0xE0D34`: `0xE0C74 = 0x800813D0`, `0xE0C90 = 0x80081968`,
  `0xE0CAC = 0x80082898` (three task entries) [code].
* `[0xFFFFC]` in `resident.bin` is the 4 bytes `00 0E 00 00`; read little-endian as u32 that is
  `0x00000E00`, read with the FR big-endian `Memory.load32` it is `0x000E0000` [code]/
  [emulator]. `AutoAllocatingMemory.load32` is
  `(loadSigned8(a)<<24)|(loadUnsigned8(a+1)<<16)|(loadUnsigned8(a+2)<<8)|loadUnsigned8(a+3)`,
  i.e. big-endian [code].
* `BRICK-SAFETY.md:234-240` [doc claim]: "recovery from a bad main program is NOT proven";
  `RESIDENT-CODE.md` [doc claim] describes the two known entries, the serial task and the absence
  of USB strings/descriptors/driver. `docs/recovery-pin-study/*.md` [doc claim]/[code] list the
  port values `0x50000219 = 0xF8` (resident) / `0x79` (main), `0x50000319 = 0x00` and the
  `BTSTL #0x2` sites in main (mask 0x02, not the gate's 0x04) [code].
* `[camera]` (context, quoted from `RESIDENT-CODE.md`): third pass 2026-12-27 — full shutter,
  every mode dial position, lens release, flash pop-up, button pairs, none cleared bit 2; no-card
  power-on with every control held did not leave the camera dead. These are observations, not
  code paths [camera].

---

## (a) Resident vector table at 0xFFC00

### Full 256-word dump, big-endian decode [code]/[emulator]

`processInterrupt` in `FrInterruptController.java:354-364` does
`pc = memory.load32(TBR + 0x3FC - interruptNumber*4)`; `INT #u8` calls it at
`FrInstructionSet.java:708-717` [code]. Therefore word at table index `i` belongs to
interrupt number `255-i`, and the table address for `INT#n` is `0xFFC00 + 0x3FC - 4n` [code].
With TBR = `0x8008C200` (the copy destination), the same words are fetched at
`0x8008C5FC - 4n` [emulator].

Raw little-endian u32 values from `resident.bin` (offset 0x1FC00), and the FR `load32`
(big-endian) decode [code]:

| raw LE u32 | count | big-endian `load32` value |
|---|---|---|
| `0xF4000880` | 244 | `0x800800F4` |
| `0xE2020880` | 3 | `0x800802E2` |
| `0x64020880` | 1 | `0x80080264` |
| `0x20080880` | 1 | `0x80080820` |
| `0x7E420880` | 1 | `0x8008427E` |
| `0xE21B0880` | 1 | `0x80081BE2` |
| `0xC01B0880` | 1 | `0x80081BC0` |
| `0x5A340880` | 1 | `0x8008345A` |
| `0x687D0880` | 1 | `0x80087D68` |
| `0x50350880` | 1 | `0x80083550` |
| `0x00000E00` | 1 | `0x000E0000` (at 0xFFFFC) |

All 12 non-default words (all others are `0x800800F4`) [code]:

| addr | index | INT# | vector word (big-endian) | where it lands |
|---|---|---|---|---|
| `0xFFEFC` | 191 | 64 | `0x80080264` | kernel code image (flash `0xE0EB8`): `ST R14,@-R15`, `CALL @R14 ; 0x800800E0`, then ILM/PS handling [code] |
| `0xFFF00` | 192 | 63 | `0x80080820` | kernel code image (`0xE1474`): `ANDCCR #0xEF`, `ORCCR #0x20`, dispatcher using `[0x80095650]` [code] |
| `0xFFF0C` | 195 | 60 | `0x8008427E` | RAM ISR (`ramcode.asm` 0x8008427E): `STM0`, reads `[0x100+0xC00+0xC0]` [code] |
| `0xFFF44` | 209 | 46 | `0x80081BE2` | RAM ISR: `STM0`/`STM1`, `CALL @R12 ; 0x80083594` (0x80081BF4), then `LEAVE`/restore/`RETI` [code] |
| `0xFFF48` | 210 | 45 | `0x80081BC0` | RAM ISR: `CALL @R12 ; 0x80083EA8` (0x80081BD2) [code] |
| `0xFFF90` | 228 | 27 | `0x8008345A` | RAM ISR: `LDI:20 #0xB0,R4`, `BTSTL #0x8,@R0` on peripheral 0xB0+2 [code] |
| `0xFFF9C` | 231 | 24 | `0x80087D68` | RAM ISR: `DMOVH R13,@0x04E`, `CALL @R12 ; 0x80080640`, `EORB R1,@0x50000100` [code] |
| `0xFFFAC` | 235 | 20 | `0x80083550` | RAM ISR: tests `[0x80200100]`, sets it to 1 [code] |
| `0xFFFC4` | 241 | 14 | `0x800802E2` | kernel shim (flash `0xE0F36`): `JMP:D @R14` to `0x800800F4` (default) [code] |
| `0xFFFDC` | 247 | 8 | `0x800802E2` | same default shim [code] |
| `0xFFFE0` | 248 | 7 | `0x800802E2` | same default shim [code] |
| `0xFFFFC` | 255 | 0 | `0x000E0000` | resident flash reset entry [code]/[emulator] |

`0x800800F4` (flash-image `0xE0D48`) is `LDI:32 #0x80087DA2,R13; JMP @R13`; `0x80087DA2` is
the endless loop `0x80087DA4`–`0x80087DF0` writing `0x5000010C` = 0x00, 0x40, 0x00, 0x80 with
delay counters (`0x00989680`, `0xF4240`) and `BRA 0x80087DA4` — no exit, no call into the loader
[code].

**Answer to (a)** [code]: no resident vector word points into `0xE0AEA`–`0xE0BEA` (the copy
blocks), to any address in `0xE0000`–`0xFFFFF` other than `0x000E0000`, or to `0x800813D0`
(card/flash task), `0x80081968` (LED task), `0x80082898` (serial task), `0x8008158A`,
`0x8008173C`, `0x80081944`, `0x80081E46`, `0x80081E60`. Some vector targets
(`0x80081BC0`, `0x80081BE2`, `0x8008345A`, `0x80083550`, `0x8008427E`, `0x80087D68`) do lie
inside the RAM code image range `0x800813D0`–`0x8008BCD8`, but they are ISRs; a static call
graph from those 10 vector entries reaches 479 instructions, 12 resolved computed `CALL`/`JMP`
targets (`0x80080640`, `0x80083594`, `0x80083602`, `0x80083648`, `0x800836B4`, `0x800836FA`,
`0x80083746`, `0x80083EA8`, `0x80087470`, `0x80087486`, `0x8008749A`, `0x800874B4`) and **zero**
instructions inside the card-task range `0x800813D0`–`0x80081968` or the flash-routine range
`0x80081E00`–`0x80081F00` [code]. No static reference found (computed call not excluded).

**Hardware reset sources of the FR CPU**: **[unknown]**. [code] The emulator's
`FrInterruptController.request()` accepts only `0x0F` (NMI) and `0x10`–`0x3F` (external IR);
its `interruptDescriptions` map names `EXTERNAL0` (0x10), `TIMER0/1/2` (0x18/0x19/0x1A),
`DELAY` (0x3F), `RESERVED_REALOS_SYSCALL` (0x40), `RESERVED_REALOS` (0x41), `SW_INT0` (0x42);
it contains no reset source and no watchdog source. `FrCPUState.RESET_ADDRESS = 0x00040000`,
`FrCPUState.reset()` sets `TBR=0x000FFC00` and `pc=0x40000`; that is the emulator's (D5100-based)
model, not a D3200 hardware proof [code]/[emulator]. No disassembly or emulator code enumerates
hardware reset sources [code]. **What would settle it**: the Fujitsu FR / Expeed SoC hardware
manual (reset sources, reset-vector address, watchdog-to-reset wiring) or a hardware observation
of the reset pins/boot behaviour; an emulator with a D3200 reset-source model would only prove
the model, not the camera.

---

## (b) Watchdog

* **Main** [code]: 204 of the 256 words in `0xDFC00` equal `0x40B4C`; `0x40B4C` is
  `LDI:32 #0x00040AD6,R13`, `0x40B52 JMP @R13 ; 0x00040AD6`. `0x40AD6` (after `BORH #0x8,@R13`,
  `0x481=1`, two NOPs) loops `0x40AE8`–`0x40B34`: `0x5000010C` = 0x00 / 0x80 / 0x00 / 0x80
  with delay counters `0x00989680` and `0xF4240` and `BRA 0x00040AE8`. No exit, no reference to
  0xE0000–0xFFFFF.
* **Resident** [code]: the 244 default words go to `0x800800F4` → `0x80087DA2`, an equivalent
  endless `0x5000010C` toggle loop (§a). `0x5000010C` mentions: 38 lines in `resident.asm`,
  36 in `ramcode.asm`, mostly `BORH/BANDH` bit toggles and the two endless loops. No static
  reference found (computed call not excluded) from those loops or from any resident vector/ISR
  to the loader copy blocks `0xE0AEA`–`0xE0BEA` or to `0x800813D0` [code].
* **Is `0x5000010C` a watchdog?** [doc claim] `FIRMWARE-FULL-MAP.md:101` and
  `FIRMWARE-MAP.md:21` call it "Watchdog"; `POWER-MANAGEMENT-MAP.md:346` explicitly says the
  `[camera]` tag is not backed by any cited observation and "That `0x5000010C` is a watchdog is
  **not proven**"; `INPUT-CONTROLS-MAP.md:325` lists "watchdog kick vs LED/flash trigger" as
  [unknown]; `INFERENCE-AUDIT.md:127` flags the same. No "watchdog"/"WDT" identifier exists in
  any emulator Java source [code].
* **Any watchdog-triggered path to the loader**: **[unknown]** [code]/[unknown]. The code proves
  two endless toggle loops (main and resident) and no static link from them to the loader; it does
  not prove or disprove a hardware watchdog timeout resetting the CPU, nor whether such a reset
  would re-enter `0xE0000` (which is where `0xFFFFC` points) [unknown]. **What would settle it**:
  the SoC watchdog/reset register manual plus a camera/hardware observation of a watchdog timeout
  (with the reset vector and pin state captured), or an emulator run with a watchdog/reset model
  attached to `FrCPUState.reset()`.

---

## (c) Main's other vectors (0xDFC00)

Full 256-word big-endian dump from `decoded-d3200/b830104a.bin` at file offset 0x9FC00 [code]:
**51 distinct values**; `0x00040B4C` ×204, with the 52 non-default indices being
191–192, 194–239, 241, 247–248 and 255, `0x00040D3A` ×3 (INT#14, 8, 7),
`0x00040000` ×1 (INT#0, at 0xDFFFC), and 48 unique values all in `0x00040A64`–`0x0004370A`
(`0x40CBC` INT#64, `0x41386` INT#63, `0x4370A` INT#61, `0x436EC` INT#60, `0x436CC` INT#59,
`0x436AC` INT#58, `0x4368C` INT#57, `0x4366C` INT#56, `0x4364C` INT#55, `0x4362E` INT#54,
`0x4362C` INT#53, `0x4360E` INT#52, `0x435EE` INT#51, `0x43594` INT#50, `0x43574` INT#49,
`0x4352E` INT#48, `0x434AC` INT#47, `0x4339E` INT#46, `0x43344` INT#45, `0x432AE` INT#44,
`0x43268` INT#43, `0x431E6` INT#42, `0x43150` INT#41, `0x430A6` INT#40, `0x43086` INT#39,
`0x43084` INT#38, `0x43082` INT#37, `0x43064` INT#36, `0x4303A` INT#35, `0x4301C` INT#34,
`0x42FE6` INT#33, `0x42FAE` INT#32, `0x42F78` INT#31, `0x42E38` INT#30, `0x42E18` INT#29,
`0x42DF8` INT#28, `0x42DDA` INT#27, `0x42DBA` INT#26, `0x42D9A` INT#25, `0x40A64` INT#24,
`0x42D5A` INT#23, `0x42D3A` INT#22, `0x42D1A` INT#21, `0x42CFC` INT#20, `0x42CDC` INT#19,
`0x42CBC` INT#18, `0x42C9C` INT#17, `0x42C7C` INT#16) [code]. No word equals `0x40AD6`
directly [code].

**Every computed vector target in range 0xE0000–0xFFFFF: none.** [code] No word in
`0xDFC00`–`0xDFFFF` lies in `0xE0000`–`0xFFFFF`, nor in `0x80000000`–`0x8FFFFFFF`. No static
reference found (computed call not excluded) [code].

[emulator] With TBR = `0xDFC00`, `processInterrupt` gives: INT#0 (vector `0xDFFFC`) → PC
`0x00040000` (main boot restart, **not** resident); INT#64 (vector `0xDFEFC`, i.e. the
`INT #0x40` syscall slot) → PC `0x00040CBC`; INT#100 and INT#255 → `0x00040B4C`; INT#7/8/14 →
`0x00040D3A`; INT#63 → `0x00041386`.

**Other TBR in main** [code]: `0x40060`/`0x40066` set TBR=`0x000DFC00`. Routine `0x1C8C96`
calls `0x1C87F4` (returns `0xDFC00` in R4), then at `0x1C8CB4`–`0x1C8CBE` calls
`CALL @R12 ; 0x0026C1A0` with R4=`0x9D295554`, R5=`0xDFC00`, R6=`0x400`; at `0x1C8CC0`–
`0x1C8CCA` it writes `0x001C8C0E` at offset `0x2FC` of that RAM table, i.e. replaces the INT#64
slot; `0x1C8CD6` sets TBR=`0x9D295554`; `0x1C8CE4` restores TBR=`0x000DFC00`. The overwritten
slot is a main-program address (`0x1C8C0E`), not resident [code]. The remaining RAM-table
contents are not in the decoded image, so whether a hardware vector fetch under that TBR could
ever reach `0xE0000`–`0xFFFFF` is **[unknown]**; what would settle it is a runtime memory read of
`0x9D295554`–`0x9D295954` or an emulator run of `0x1C8C96` with RAM model [unknown].

---

## (d) Anything the main program can trigger

All results are from a full pass over `d3200-b1-full.asm` [code].

**Writes to 0x50000000–0x5000010F** [code]: 43 `ST*` stores with a resolved `; 0x50000xxx`
target (23 `STH`, 20 `STB`), 36 distinct addresses; 79 bit-modify writes (`BANDL` 21, `BORL` 17,
`BANDH` 25, `BORH` 16) and 11 tests (`BTSTL` 6, `BTSTH` 5) with resolved targets (37 distinct
addresses). Exact `ST*` sites: `0x40008` (0x50000000), `0x40160` (0x50000004),
`0x4016C`/`0x1BFD3A`/`0x1BFD4A`/`0x1BFD68` (0x50000006), `0x40176`, `0x40180`, `0x4018A`,
`0x40194`, `0x4019E`, `0x401AA`, `0x401B6`, `0x401C2`, `0x401CE`, `0x401DA`, `0x401E6`,
`0x401F2`, `0x401FE`, `0x4020A`, `0x40216`, `0x40222`, `0x4022E` (0x50000008–0x5000002C),
`0x405FE`–`0x407A2` (one store each to `0x50000100`–`0x5000010F`, all value 0 except
`0x40612` = 0x02, `0x406DA` = 0x40, `0x40748` = 0x10), and `0x40AF0`, `0x40B04`, `0x40B18`,
`0x40B2A` (watchdog loop to
`0x5000010C`). 242 `LDI` constants name 37 addresses in this range (e.g. `0x50000100` ×60,
`0x5000010C` ×44, `0x50000000` ×67). Which (if any) of these registers is a reset/control
register is **[unknown]**; no code proof of a "software reset" register was found [code].

**`0x50000102` bit 7** [code]: the only main-program write is `0x40630 STB R1,@R0 ; 0x50000102`
with `R1 = 0` (`0x4062E LDI:8 #0x00,R1`), inside boot port-init `0x405F6`–`0x407A2`; there is no
read of `0x50000102` in main (2 lines total mention it). No code in main sets bit 7 [code];
no static reference found (computed call not excluded). Resident sets it only at `0xE027E` (and
clears it at `0xE0254`, `0xE08BA`) [code].

**`[0xDFFFC]`** [code]: zero lines in the main disassembly contain `0x000DFFFC` as an operand or
comment. The only code that reads it is resident `0xE028E LDI:20 #0xDFFFC,R0`,
`0xE0292 LD @R0,R1` (`; 0x000DFFFC`). No static reference found (computed call not excluded).

**`JMP`/`CALL` into 0xE0000–0xFFFFF** [code]: of all 101,249 instructions in the main
disassembly with a direct `0xADDR` flow operand (34 distinct mnemonics: `CALL`/`CALL:D`,
`BRA`/`BRA:D`, all `BEQ`/`BNE`/`BC`/`BNC`/`BGE`/`BGT`/`BHI`/`BLE`/`BLS`/`BLT`/`BN`/`BP`/`BV`/
`BNV`/`BNO` variants and `DL`), **zero** have a target in `0xE0000`–`0xFFFFF`. 631 `LDI:8/20/32` constants (105 distinct) fall in that numeric range; 43
of them are the computed-`CALL` targets of §(g), the other 62 are small constants/masks
(`0xE0002`–`0xE0009`, `0xE1000`, `0xF0000`, `0xF0001`, `0xF4240`, …). `0xE0000` itself appears
once, at `0x15BCDC LDI:20 #0xE0000,R5`, followed by `0x15BCE0 CALL 0x15BA1E`; `0x15BA1E`
stores R5's low half as a 16-bit field (`LDUH @(R14,0x04),R0; STH R0,@(R13,R4)`), so it is a
parameter, not a jump target [code]. No `CALL`/`JMP` with a resolved comment target in
`0x80080000`–`0x8008FFFF` (0 of 63,957 resolved `@R` flow ops) [code].

**`INT` immediates** [code]: 2,343 `INT` instructions, 4 distinct immediates: `#0x40` ×2,340
(first `0x40B4A`), `#0x26` ×1 at `0xB1412` (`1F26`), `#0x54` ×1 at `0x36E448` (`1F54`),
`#0xBD` ×1 at `0x36DD6C` (`1FBD`). The three unusual ones are byte patterns inside linear
CODE:16 sections that also contain data (`0xAB046`–`0xB1444`, `0x36DCD2`–`0x435E65`); whether
they are executed as instructions is **[unknown]**; what would settle it is a control-flow
reconstruction or emulator run reaching those addresses. There is **no `INT #0`** in main,
resident or ramcode [code]. `ramcode.asm` has 89 `INT #0x40`; `resident.asm` has 90 `INT #0x40`
plus one `INT #0xA0` at `0xE2182` inside a data region [code]. `INTE` (opcode 0x9F30) uses
`TBR + 0x3D8` (`FrInstructionSet.java:1290-1303`), i.e. INT#9 slot; no `INTE` instruction was
identified in the three disassemblies [code].

**Suspected reset/wait routines** [code]: `0x4563F0` and `0x456430` are called only from
`0x456620`/`0x456622`; `0x456430` ends in `0x456452 CALL 0x456AAC; 0x456454 BRA 0x456452`
(endless wait), `0x456958` is called only from `0x45644C`. `docs/boot-study/2-update-path.md:221`
[doc claim] calls their nature (CPU reset / power-off / watchdog wait) [unknown]. Zero static
references from any PTP handler span (§f) to these three addresses [code]; no static reference
found (computed call not excluded).

**Software reset with some state: [unknown]** [code]/[unknown]. The code proves port writes,
TBR switching and port-init values, but no instruction that resets the CPU and no state that a
reset would consume on the way into `0xE0000`. **What would settle it**: the SoC reset-register
manual plus a hardware/camera reset observation; a full emulator run with an I/O-port model
covering the 37 port addresses above.

---

## (e) Serial task 0x80082898 — commands, checksum, handlers

**Task loop** [code] `0x80082898`: `CALL 0x800828F0` (init), then loop at `0x800828A0`:
`CALL 0x800829E6`; `LDI:8 #0x43,R0; MOV R0,R13; DMOVB R13,@0xB0` (write 0x43 to peripheral
0xB0); `CALL 0x80082A64` → if R4==0 goto `0x8008285E` (`CALL 0x8008284E`, `DMOVB #0x40,@0xB0`)
then `CALL 0x80082FEE` with R4=0; else `CALL 0x80082BE8`, `CALL 0x80082C5E`,
`CALL 0x80082EF0`, and on all four returning nonzero `CALL 0x8008285E`, `CALL 0x80083258`,
R4=1, `CALL 0x80082FEE`. `BRA 0x800828A0` repeats forever [code]. `0x800828F0` sets
`0x50000100`-based registers, calls `0x800831B0`, writes `[0xB0]=0`, `[0xB0+0xD]=0x0C`,
`BORH #0x8,@0xB0`, `[0xB0+1]=0x45`, `[0xB0+3]=0`, then `INT #0x40` with R4=0x0A and
service code 0xAB (at `0x80082950`), and further `INT #0x40` calls with service codes `0xD1`
(R5=0xFD), `0xD2`, `0xD1` (R5=0xFE), `0xD0` [code]. Handshake on
`0x50000107` / `0x5000010C` is a [doc claim] in `RESIDENT-CODE.md` §3; what is on the other end
of the link is [unknown] [doc claim].

**Command numbers** [code]: `0x80082A64` checks `[0x8020030B]`: `0x80082ACC CMP #0x3,R0;
0x80082ACE BGE 0x80082AD6` and `0x80082AD2 CMP #0x0,R0; 0x80082AD4 BNE 0x80082AE0` — only
1 or 2 proceeds to `0x80082AE0`; 0 or ≥3 zeroes `[0x80200308]` and `[0x80200307]`.
`0x80082BE8` does the same check on `[0x8020030A]` (set by ISR `0x8008335C` at `0x8008337E`
from `LDUH @(4,0xB0)`): `0x80082C14 CMP #0x3`, `0x80082C1A CMP #0x0`. So command numbers are
1 and 2 (nonzero, below 3) [code].

**Command table** [code] `ramdata.bin` at `0x8008BDAC`, 16-byte records indexed `cmd<<4`
(`0x80082AE8` `LSL #4,R0`, `0x80082AEE ADD #0x8008BDAC`, stored to `[0x802000F8]`;
`0x80082C30`–`0x80082C3E` same for `[0x802000FC]`). Four big-endian u32 words per record:

| cmd | word0 (dest buffer) | word1 (length) | word2 | word3 (record handler) |
|---|---|---|---|---|
| 0 | `0x00000000` | 0 | 2 | `0x800835C6` |
| 1 | `0x8008BE00` | 3 | 1 | `0x800835C6` |
| 2 | `0x802000C0` | 8 | 1 | `0x800835C6` |

`0x80082B00`–`0x80082B06` loads word1 (`LD @(4,R0),R0; EXTUH R0; STB`) into `[0x80200307]`
(payload length); `0x80082B12`–`0x80082B1E` sets `[0x80200303] = cmd_byte + length` (initial
checksum seed) [code].

**One-byte checksum** [code]: `0x80082CEE`–`0x80082D0A` accumulates
`[0x80200303] += buffer[i]` for `i < length`; `0x80082D14`–`0x80082D1E` computes
`0xFF - [0x80200303]` (`LDI:8 #0xFF,R2; SUB R1,R12`) and stores that single byte at
`buffer[length]` (`STB R1,@(R13,R9)`). On the receive side `0x80082F2C`–`0x80082F42`
accumulates `[0x80200304] += received[i]`, and `0x80082F5A`–`0x80082F76` compares
`received[length]` with `0xFF - sum`: on match it sends `[0x80200309]` (the accepted command
number) as ACK, else `0xFF` as NAK (`STH R0,@(4,0xB0)`) [code].

**What each command does** [code]: command 1 or 2 selects its 16-byte record; `0x80082C5E`
zeroes the two 0x100-byte buffers `0x80200203` and `0x80200103` (via `0x8008BC76` memset),
copies `0x8008BE00` into `0x80200203` (via `0x8008BC66`, 0x80082CD4), appends the checksum,
sends a chunk over peripheral 0xB0 (`STB` to `0xB0+0xE`, `STH` to `0xB0+4`), waits via
`INT #0x40` service `0xFFFFFF56`, reads the reply into `0x80200103`, then `0x80082EF0`
verifies the checksum. On success `0x80082FCA`–`0x80082FDE` loads word0 of the record into R4,
sets R5=`0x80200103`, R6=length `[0x80200306]` and calls `CALL @R12 ; 0x8008BC66`, a
backward byte-copy that stops on a zero byte. So command 1 can write up to 3 bytes to
`0x8008BE00` (a delay-constant area of the copied ramdata), command 2 up to 8 bytes to
`0x802000C0` (a flag byte: `0x80082310 BANDH #0xE,@0x802000C0`,
`0x800846AA BTSTH #0x1,@0x802000C0`) [code]. The record handler is invoked by the computed
call `0x8008327C CALL @R0` with R0 loaded from `[0x802000FC]+0xC` (word3), guarded by
`[0x80200309] != 0`; a second such call is at `0x800832CE` from `[0x802000F8]+0xC` [code].

**`0x800835C6` is an empty record handler — verified** [code]: `0x800835C6 ST RP,@-R15`,
`0x800835C8 ENTER #0x004`, `0x800835CA LEAVE`, `0x800835CC LD @R15+,RP`,
`0x800835CE RET` — no body. (The neighbouring `0x80083594` ISR *does* do work: clears
`0x10E`, `BORH #0x1,@0x5000010C`, `INT #0x40` service 0xD0/0x40.)

**Does any command reach card/flash routines or jump to 0xE0000 / loader code?** [code]:
* No static `CALL`/`JMP`/branch in `ramcode.asm` has a target in `0xE0000`–`0xFFFFF`; no
  resolved computed `CALL`/`JMP` comment target (1368 total in `ramcode.asm`) falls in
  `0xE0000`–`0xFFFFF` [code]. No static reference found (computed call not excluded).
* A static call graph from the serial task `0x80082898` (fallthrough + direct targets +
  resolved computed targets) reaches 273 instructions, 4 resolved computed `CALL` targets
  (`0x800831B0`, `0x80083258`, `0x80087C6E`, `0x80087D08`) and **zero** instructions in the
  card-task range `0x800813D0`–`0x80081968` or flash-routine range `0x80081E00`–`0x80081F00`
  [code].
* The only static references to `0x80081E46`/`0x80081E60` (the two flash-write helpers used by
  the L830 path) are their `LDI:32` + `CALL @R12` pairs inside the card task at `0x80081804`,
  `0x8008180A`, `0x80081824`, `0x8008182A`; `0x8008158A`/`0x8008173C`/`0x80081944` are called
  only from `0x80081566`, `0x8008157A`, `0x800814AC`, `0x8008157E` (card-task addresses) [code].
  `0xE0000` appears in `ramcode.asm` only as `LDI:20 #0xE0000,R4` at `0x800817FC` and
  `0x80081816` (the L830 flash destination address passed to those helpers) [code].
* The computed `JMP @R12` at `0x80087244` uses a jump table in RAM `0x8008BE64`–`0x8008BE9C`
  (15 words, `ramdata.bin`); neither serial write destination (`0x8008BE00`+3,
  `0x802000C0`+8) overlaps it [code]. No static reference found (computed call not excluded).
* [unknown] Whether an unmodelled computed call (e.g. a pointer word in RAM changed at runtime)
  reaches the flash routines. **What would settle it**: an emulator run of the serial task with a
  modelled 0xB0 peripheral and a watchpoint on every `CALL @Rn`/`JMP @Rn`, plus a real card/flash
  stub.

---

## (f) PTP/USB service-mode commands (0x356968 table)

**Table decode** [code]: `0x356968`–`0x356FE3` = 83 × 20 B, 5 big-endian u32 words each.
FC01 word0 = `0xFC010000`, word4 = `0x000206A2A`; FC32 word0 = `0xFC320000`,
word4 = `0x00020736A`. All 83 word4 (main handler) values are in `0x206A2A`–`0x20B672`; none
of the 415 table words is in `0xE0000`–`0xFFFFF`, `0x80080000`–`0x8008FFFF`, or equals
`0x40000`/`0xE0000`/`0x8008C200`/`0x800813D0` [code]. [doc claim] `boot-study/3-other-ways-in.md`
§(c) decodes the dispatcher `0x20C294`, the 20-byte stride, the `0x20B714` service gate (80/83
handlers), the read commands (22 of 23 `FE*` via `0x213988`/`0x215088`), and 6 static flash-write
chains (`FC31`, `FC32`, `FCC1`, `FC94`, `FD63`, `FD80`); `0x206A18` returns the table base and
`0x20C68C` calls the dispatcher.

**Correction to the context string** [code]: "0xFC32/handler 0x2072E0" — the FC32 handler is
`0x20736A` (table word4). `0x2072E0` is `CALL @R12 ; 0x00195F62` inside the **FC31** handler
(`0x207250`), at `0x2072DA`–`0x2072E0` (the 0x195F62 chain of the [doc claim] table).

**FC01** [code]: handler `0x206A2A` calls the gate `0x20B714` with arg 0 at `0x206A3E`, then
`0x206A5C LDI:32 #0x00195D5A,R12` + `0x206A62 CALL @R12 ; 0x00195D5A` (the settings-block boot
load), `0x206A64`→`0x1A015A`, bit ops on `[0x9D2FF400]`. The 228 disassembly lines of
`0x195D5A`–`0x196010` contain zero references to `0xE0000`–`0xFFFFF` constants, `0x8008xxxx`,
`INT` instructions, `0x40000`, `0xFFFFC` or `0xDFFFC` [code]. No reset proven [code].
[doc claim] `0x19600C` (the settings save reached by FC31/FC32) programs flash destinations
`0xD40000`/`0xD60000`/`0xDC0000`/`0xDE0000` and two destinations from the table at `0x296BF0`;
that table decodes to `0xE00000`, `0xE20000`, `0x9D9ABF54`, `0x196D0` [code] — both destinations
are `>= 0xD40000`, outside `0xE0000`–`0xFFFFF` [code].

**Census of the entire handler span** [code]: 9,230 disassembly lines in
`0x206A2A`–`0x20C672` (all 83 handler ranges plus the dispatcher) contain:
0 constants in `0xE0000`–`0xFFFFF`, 0 constants in `0x8008xxxx`, 0 `INT` with an immediate
other than `0x40`, 0 static branches into `0xE0000`–`0xFFFFF`, 0 references to
`0x456430`/`0x4563F0`/`0x456958`, 0 references to `0x50000119`, 0 operands `0x000DFFFC` or
`0x000FFFFC`. No static reference found (computed call not excluded).

**Could any PTP command reset the CPU or start resident code?** **[unknown]** [code]/[unknown].
The code proves the 83 handlers, their gate, the settings-reload path of FC01 and the settings
flash-write chains (destinations ≥ `0xD40000`); it does not prove or disprove a CPU reset or a
jump into `0xE0000`–`0xFFFFF` / `0x8008C200` / `0x800813D0` by a computed call, by a hardware
effect of a flash write, or by an unmodelled handler phase [unknown]. [doc claim]
`boot-study/3-other-ways-in.md` §(c) already records "[unknown] Whether USB can start an update
or write the firmware image" and "Do not claim USB as a recovery path" because the gate state is
set by the main program itself. **What would settle it**: classify the 49 unnamed handlers and
their transitive computed callees, emulate `0x20C3F4`–`0x20C5A8` with a PTP packet on a working
camera, and attach a watchpoint/CPU-reset trace to a service command; plus the SoC manual for any
reset-producing register. [camera] `UsbRead.exe` sending `FC01`/`FE34`/`FC02` on a working camera
proves memory reads, not a recovery path [doc claim]/[camera].

---

## (g) Proven other entry paths, unknowns, computed-call census

### Proven other entry paths

**Empty list.** [code]/[emulator] No exception, trap, interrupt, watchdog path, main-program
software action, serial command or PTP command was proven to reach the resident loader by any
route other than bit 2 of `0x50000119` at reset or a blank `[0xDFFFC]`. Every negative is a
"no static reference found (computed call not excluded)"; hardware-driven vector fetches are not
excluded [code].

**Proven mechanism, not a proven path** [emulator]/[code]: the resident table's INT#0 word
(`0xFFFFC` = `0x000E0000`, copied to `0x8008C5FC`) makes a vector fetch with `n=0` and
TBR=`0x8008C200` set PC to `0x000E0000`, i.e. the resident reset entry. But there is no
`INT #0` instruction in main, resident or ramcode, and the emulator's
`FrInterruptController.request()` rejects interrupt number 0 [code]. No static reference found
(computed call not excluded) [code].

### Unknown / what would settle it

| unknown | what would settle it |
|---|---|
| FR/Expeed hardware reset sources; whether any reset re-enters `0xE0000` [unknown] | SoC hardware manual (reset sources, reset vector, watchdog wiring); hardware/camera reset observation with pin/boot state captured |
| Whether a hardware watchdog timeout gives a fallback into the loader [unknown] | watchdog/reset register manual + camera watchdog-timeout observation; emulator with watchdog/reset model |
| Whether `0x5000010C` is a watchdog kick or an LED/handshake line [unknown]/[doc claim] | runtime read-only observation of the line while the toggle loop runs; SoC pin-mux manual |
| Meaning of the 37 port addresses written by main; whether any is a reset control register [unknown] | SoC I/O register manual; emulator with a D3200 port model |
| Whether the main program's RAM vector table `0x9D295554`–`0x9D295954` has any resident target [unknown] | runtime memory read of that range, or emulator run of `0x1C8C96` |
| Whether `INT #0x26` at `0xB1412`, `#0x54` at `0x36E448`, `#0xBD` at `0x36DD6C` are real instructions (they sit in linearly disassembled data regions) [unknown] | control-flow reconstruction or emulator execution reaching those addresses |
| Whether the three "reset/power-off/wait" routines `0x4563F0`, `0x456430`, `0x456958` ever reset the CPU [unknown]/[doc claim] | SoC register manual + emulator run of `0x456620` with a reset model |
| Whether any of the 83 PTP handlers resets the CPU or starts resident code via a computed call or hardware effect [unknown] | classify 49 unnamed handlers + transitive computed callees; PTP packet emulator run + CPU-reset watchpoint |
| Whether an unmodelled computed call in the serial task reaches the card/flash routines [unknown] | emulator run of `0x80082898` with a modelled 0xB0 peripheral and watchpoints on `CALL @Rn`/`JMP @Rn` |
| Whether any computed-call target in the 43-target census is real code that ever runs [unknown] | emulator execution of `0xAB246`–`0xB13D6` with the resident image loaded at `0xE0000` |
| Which control, if any, drives bit 2 (`0x04`) of `0x50000119` [unknown]/[camera] | clean USB memory read of `0x50000119` during every control hold and at power-on, first proving the read command accepts I/O addresses and has no side effects |

### Static call-graph census: 43 computed-CALL targets in 0xE0000–0xFFFFF from main code [code]

Reproduces the "263 computed CALLs into it (43 targets)" figures [doc claim]/[code]. Parsing
`CALL(:D)? @Rn ; 0xADDR` (the disassembler's resolved constant annotation) over all 1,132,808
lines: 63,957 resolved `@R` flow ops (54,301 `CALL`, 9,656 `JMP`), 11,022 distinct resolved
targets. Exactly **263 `CALL` sites** (min `0xAB246`, max `0xB13D6`) have a target in
`0xE0000`–`0xFFFFF`, and exactly **43 distinct targets**; there are **0** `JMP` sites with such
a target [code]. Full census (target, number of call sites, first sites):

```
0xE005C 1  [0xAB550]               0xE0160 3  [0xAB58C,0xAB7E8,0xAB818]
0xE0176 10 [0xAB5AA,0xAB5D8,...]   0xE0A7A 2  [0xAB7F6,0xAB824]
0xE104E 8  [0xAE6E6,0xB02A0,...]   0xE1E14 1  [0xAD092]
0xE1E1E 2  [0xAD04A,0xAD076]       0xE1E34 2  [0xAFCF6,0xAFD2A]
0xE1F22 2  [0xAFCDE,0xAFD14]       0xE1FA6 1  [0xAB990]
0xE2128 1  [0xB0A82]               0xE21E6 1  [0xABADA]
0xE228A 2  [0xAD03C,0xAD068]       0xE2C34 76 [0xAB246,0xAB5BA,...]
0xE4AC8 2  [0xABCEA,0xABD06]       0xE5744 1  [0xABFEE]
0xE58C4 67 [0xAC042,0xAC05A,...]   0xE58CC 6  [0xAD0A8,...]
0xE5968 1  [0xABF20]               0xE60E0 4  [0xAD136,0xAD2B2,...]
0xE612A 2  [0xADADE,0xADAF0]       0xE6172 2  [0xADAFA,0xADB0C]
0xE7508 3  [0xADB84,0xADE54,...]   0xE7528 1  [0xAE3A0]
0xE7548 1  [0xAE3AA]               0xE755E 2  [0xAE3B2,0xAE3C8]
0xE91D0 1  [0xAD032]               0xEC708 1  [0xB062E]
0xEDD68 1  [0xB09FA]               0xEEAE6 1  [0xB0140]
0xF1F34 1  [0xB10C2]               0xF1FE4 1  [0xB10CA]
0xF2DD0 3  [0xB1120,0xB112C,...]   0xF3EB4 1  [0xB1144]
0xF3EC8 1  [0xB114E]               0xF4674 4  [0xB041A,0xB04D0,...]
0xF46D2 1  [0xAB8F6]               0xF4962 1  [0xAB8AC]
0xF4E70 4  [0xAB882,0xAB8A2,...]   0xF5062 17 [0xAE110,...]
0xF50B0 3  [0xAD614,0xAD8DA,...]   0xF50FE 15 [0xAC668,...]
0xF5146 3  [0xAC58A,0xAFC20,...]
```

**Which fall in resident vs data** [code] (`resident.bin` byte check at each target; the file's
single long `FF` run of ≥0x100 B is `0xECE52`–`0xFFBBF`, length `0x12D6E`):

| classification of the 43 | count |
|---|---|
| blank / erased flash (`FF FF FF FF`), all inside `0xECE52`–`0xFFBBF` | 15 |
| non-blank bytes, inside reset/init code `0xE0000`–`0xE0AEA` | 4 |
| non-blank, inside kernel-code image `0xE0D34`–`0xE2024` (copied to `0x800800E0`) | 6 |
| non-blank, inside ramdata image `0xE2024`–`0xE254C` (copied to `0x8008BCD8`) | 3 |
| non-blank, inside ramcode image `0xE254C`–`0xE2E54` (copied to `0x800813D0`) | 1 |
| non-blank, elsewhere in the populated resident image | 14 |
| **exact instruction start in `resident.asm`'s linear disassembly** | 36 (21 non-blank + 15 blank `BHI:D self`) |
| **not an instruction start** (middle of a word / data) | 7 (`0xE0160`, `0xE0176`, `0xE104E`, `0xE58CC`, `0xE60E0`, `0xE7548`, `0xEC708`) |

None of the 43 equals the loader gate `0xE028C`/`0xE029C`/`0xE029E`, the copy blocks
`0xE0AEA`–`0xE0BEA`, `0xE0000`, `0xFFC00` or `0xFFFFC` [code]. The 15 erased targets are
`0xEDD68`, `0xEEAE6`, `0xF1F34`, `0xF1FE4`, `0xF2DD0`, `0xF3EB4`, `0xF3EC8`, `0xF4674`,
`0xF46D2`, `0xF4962`, `0xF4E70`, `0xF5062`, `0xF50B0`, `0xF50FE`, `0xF5146` [code].
Heuristic caveat [code]/[doc claim]: these pairings come from a nearby `LDI:32`/`LDI:20`
constant plus a later `CALL @Rn`; a register reloaded in between breaks the pairing, and a
base+offset address, pointer word in a register or hardware-driven vector fetch is not excluded
by any absence of a static constant [doc claim] `BOOT-REACH-MAP.md` §3.

---

## (h) Emulator run and its limits [emulator]

Harness `AgentC_VectorFetch.java` (source + class only in
`%USERPROFILE%\AppData\Local\Temp\opencode\`), compiled with `javac 21` against
`tools/nikon-firmware-tools/Java/Emulator/batch_build/NikonEmulator.jar` and `commons-lang3-3.1.jar`.
It loaded `resident.bin` at `0xE0000` and the 0x400-byte main vector table at `0xDFC00` into an
`AutoAllocatingMemory`, reproduced the resident copy of `0xFFC00`→`0x8008C200`, set
`FrCPUState.TBR`, and called the project's own
`FrInterruptController.processInterrupt(n, pc, StatementContext)` — i.e. an actual vector-fetch
simulation with real emulator code, not a re-implementation [emulator].

Results [emulator] (TBR=`0x8008C200`): INT#0 `0x8008C5FC` → PC `0x000E0000`; INT#1/100/255 →
`0x800800F4`; INT#7/8/14 → `0x800802E2`; INT#20 → `0x80083550`; INT#24 → `0x80087D68`;
INT#27 → `0x8008345A`; INT#45 → `0x80081BC0`; INT#46 → `0x80081BE2`; INT#60 → `0x8008427E`;
INT#63 → `0x80080820`; INT#64 → `0x80080264`. `memory.load32(0x000FFFFC) = 0x000E0000`.
With TBR=`0xDFC00`: INT#0 `0xDFFFC` → PC `0x00040000`; INT#64 `0xDFEFC` → `0x00040CBC`;
INT#100/255 → `0x00040B4C`; INT#7/8/14 → `0x00040D3A`; INT#63 → `0x00041386`.

**Limits** [emulator]/[code]: no CPU instruction execution loop (only `processInterrupt` was
called), no REALOS kernel, no tasks, no DMA, no external interrupt requests (the `Platform` was
null and `ExpeedIoListener` was not attached), no real flash model (writes go into an
auto-allocating RAM), no I/O port model (so `0x50000119`, `0x5000010C`, `0xB0` are unmodelled),
no camera hardware, no kernel boot (`FrCPUState.RESET_ADDRESS = 0x40000` would not model the
resident gate at `0xE0000`). Therefore this run proves only vector-fetch arithmetic and the byte
order/contents of the two tables; it proves nothing about which interrupt is raised in hardware,
what a hardware reset does, or whether the loader is ever entered [emulator]/[unknown].

---

## Summary (key proven facts and key unknowns)

[code] The resident table `0xFFC00`–`0xFFFFF` has 256 big-endian words: 244 defaults to
`0x800800F4` (→ endless `0x5000010C` toggle at `0x80087DA2`), 11 distinct RAM ISR/kernel
shims, and `0xFFFFC = 0x000E0000` for INT#0. [emulator] `processInterrupt` confirms
`TBR + 0x3FC - 4n` and every target, including INT#0 → `0xE0000` and main INT#0x40 →
`0x40CBC`. [code] No resident or main vector word lands in `0xE0000`–`0xFFFFF` (except
`0xFFFFC`), in the copy blocks `0xE0AEA`–`0xE0BEA`, or on `0x800813D0`; main's 51 distinct
vectors are all `0x40000`–`0x4370A`. [code] Main's watchdog default `0x40B4C`→`0x40AD6` loops
forever; resident's equivalent loops forever too. [code] 43 computed-`CALL` targets / 263 sites
(0xAB246–0xB13D6) hit resident: 15 blank flash, 28 non-blank (3 in ramdata image, 7 not
instruction starts); none is the loader. [code] Serial commands 1 and 2 use a 16-byte record
table at `0x8008BDAC`, a one-byte checksum `0xFF - sum`, write ≤3 bytes to `0x8008BE00` or ≤8 to
`0x802000C0`, and call the empty handler `0x800835C6`; its static call graph reaches 273
instructions and zero card/flash code. [code] The 83 PTP handlers (`0x206A2A`–`0x20B672`)
contain zero resident-range constants, unusual `INT`s or static jumps to resident; FC01 calls
`0x195D5A` (settings reload), no reset proven; FC32's handler is `0x20736A`, not `0x2072E0`.

[unknown] Hardware reset sources, watchdog-triggered fallback, `0x5000010C` watchdog-vs-LED,
RAM vector table contents, the three odd `INT` byte patterns, the `0x456xxx` wait routines,
computed calls in the serial/PTP chains, and the identity of the bit-2 control. Each unknown's
settling test is in §(g). [camera] No control cleared bit 2 in the third pass; no-card power-on
did not leave the camera dead. Proven other entry paths: none; no static reference found
(computed call not excluded).

# 1 — Emulator: run the loader's decision code (Agent A, "recovery explored deeper")

**Assignment (parent, from the user):** ITEM 1 — EMULATOR: RUN THE LOADER'S DECISION CODE; deliver
(a) the four reset decisions, (b) the five card cases, (c) a critical proof that a wrong-size
R830 reaches no erase/write call, (d) exact erase/write routine entry addresses stopped before,
(e) explicit unknowns + settling traces, (f) a statement that results are [emulator] facts under
synthetic state, not camera behaviour. Read `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`,
`docs/BOOT-AND-RECOVERY.md`, `docs/recovery-pin-study/*.md` first.

**Strict rule from the user:** DO NOT GUESS AND DO NOT ASSUME. Prove by disassembly or emulator,
otherwise `[unknown]` PLUS what would settle it. Every claim is tagged `[code]` (disassembly /
bytes / repo tools / emulator Java sources), `[emulator]` (harness run), `[camera]` (quoted camera
fact), `[doc claim]` (quoted project note, not code proof). No inferred causes or predictions as
answers. Computed calls are not proof of absence.

**Limits honored:** `[emulator]` no USB, no SD card, no builds, no flash, no commit/push, no
existing file modified. `[emulator]` "Run the loader" means running its bytes in the FR emulator
with stubbed hardware; nothing was flashed and no card was written. `[emulator]` For the right-size
R830 case the harness stops at the first erase/write routine entry and never executes it.
`[emulator]` Only this output file was created in the repo; all new Java harness sources, classes
and logs are in `%USERPROFILE%\AppData\Local\Temp\opencode\agent-a-recovery\`.

---

## 0. Provenance, harness and exact stub/seed state

### 0.1 Bytes loaded (all [code])

| item | fact |
|---|---|
| `[code]` | `resident.bin` = 131,072 B (`0x20000`), loaded at `0xE0000`; `res.dfr.txt` declares `-m 0x000E0000-0x000FFFFF=CODE`. |
| `[code]` | `ramcode.bin` = 43,272 B (`0xA908`), loaded at run address `0x800813D0`; `ramdata.bin` = 1,320 B (`0x528`), loaded at run address `0x8008BCD8`; `ram.dfr.txt` declares `-m 0x800813D0-0x8008BCD7=CODE`. |
| `[code]` | Byte-for-byte: `resident.bin[0x254C .. 0x254C+0xA908) == ramcode.bin` and `resident.bin[0x2024 .. 0x2024+0x528) == ramdata.bin`, i.e. the two files are exactly the copy blocks named in `docs/RESIDENT-CODE.md` (from `0xE254C` and `0xE2024`). The copy loops were **not** run; the files were loaded directly at the run addresses. |
| `[code]` | Big-endian word at `0xFFFFC` (file offset `0x1FFFC`) = `0x000E0000`. |
| `[code]` | `decoded-d3200/b830104a.bin` = `0xC7FFFE` B; word at mem `0xDFFFC` (file offset `0x9FFFC`) = `0x00040000`; first instruction at `0x40000` in `d3200-b1-full.asm` is `9F80 5000 0000 LDI:32 #0x50000000,R0`. |
| `[code]` | `ramdata.bin` at run `0x8008BCF4` = `R830????.BIN\0\0\0\0`; at `0x8008BCE4` = `L830????.BIN\0\0\0\0`; at `0x8008BCD8` = `A:\0`; the upper-case table read by the name matcher at `0x8008C0FC` is inside `ramdata.bin` (offset `0x424`): `table[0x62]` (for `'a'`) = `0x50` (has `0x40`), `table[0x42]` (for `'A'`) = `0x90` (no `0x40`). |
| `[code]` | `resident.bin` bytes at `0xE026A`-`0xE029E`: `9F81 50000119`, `0610`, `C041`, `8210`, `B450`, `9F81 50000102`, `1610`, `9F81 50000119`, `0610`, `C041`, `8210`, `E209`, `9BD0 FFFC`, `0401`, `9F80 FFFFFFFF`, `AA01`, `E201`, `9701` — matching `resident.asm` and `docs/RECOVERY-PIN.md` §3.1. |

### 0.2 Emulator sources used ([code] / [emulator])

`[code]` `FrInstructionSet.java` (in `tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/`):
`LDI:32` `:1330`; `LDUB @Rj,Ri` `:501-506`; `STB` `:639-644`; `AND Rj,Ri` `:801-811`;
`ANDCCR #u8` `:813`/`:2232`; `CMP2 #n,Ri` `:1487`; `ADD Rj,Ri` `:1431-1448` (destination =
**second** operand `Ri`, result `Ri+Rj`); `SUB Rj,Ri` `:1536-1552` (destination = `Ri`, result
`Ri-Rj`); `LSL #d,Ri` `:1634`; `CALL label12` `:1736-1745`; `CALL @Ri` `:988-997`; `RET` `:999`;
`JMP @Ri` `:979-986`; `BEQ` `:1777-1790` (uses `Z`); `BNE` `:1792`; `BGE` `:1912`; `BGT` `:1942`;
`INT #u8` `:708-717` (calls `FrInterruptController.processInterrupt`); `RETI` `:1008-1015`.
`[code]` `FrEmulator.java:68-151`: `onClockTick()` FETCH / DECODE / `simulate()` then
`processConditions()`; `getTotalCycles()` (`Emulator.java:68`) advances only when an instruction
actually executed (used by the harness to ignore multi-cycle skip ticks).
`[code]` `FrInterruptController.java:354-364`: `processInterrupt(n, pcToStore, ctx)` pushes PS and
PC to SSP and sets `pc = load32(TBR + 0x3FC - n*4)`; `0x40` is labelled
`RESERVED_REALOS_SYSCALL` (`:100`). `[code]` `FrCPUState.java`: `reset()` sets `TBR=0x000FFC00`;
`regValue[15]` aliases `regValue[SSP]` (`:305`), `setS` (`:206-214`); `getCCR` (`:176`).
`[code]` `AbstractMemory.java:383-406` `loadFile()` maps pages as needed (big-endian).
`[code]` `BreakPointCondition.java:15-17` matches `cpuState.pc` after execution;
`Emulator.java:257-275` `processConditions()` is called after `simulate()`.
`[code]` Harness pattern taken from `tools/fr-harness/PlayProof.java` and `WatchProof.java`
(`DebuggableMemory(false)`, `loadFile`, `FrCPUState`, `Platform`/`MasterClock`, `FrEmulator`,
`FrInterruptController`, `emu.onClockTick()` loop).

`[emulator]` Harness: `%USERPROFILE%\AppData\Local\Temp\opencode\agent-a-recovery\AgentA_RecoveryDecisions.java`,
compiled with `javac` into `...\agent-a-recovery\classes` and run from there against
`tools/nikon-firmware-tools/Java/Emulator/batch_build/classes` + `NikonEmulator.jar`. Logs:
`...\agent-a-recovery\log-*.txt`. `[emulator]` The harness steps `emu.onClockTick()`, records the
PC **before** each executed instruction (skipping multi-cycle no-op ticks using
`getTotalCycles()`), and checks a `stopBefore` set **before** calling `onClockTick()`, so an
instruction at a stop address is never fetched or executed. `[emulator]` Break conditions at
`0x9D380020` (STOP trampoline) are backstops only.

### 0.3 Exact stub set (all [emulator], entries verified [code])

`[emulator]` A stub at entry `E` writes 8 bytes into emulator memory:
`9F84 <imm32>` (`LDI:32 #imm,R4`) at `E` and `9720` (`RET`) at `E+6`. The `imm32` is set by the
harness from a per-case script of successive R4 return values **before** each call. The stubs
(model of the kernel / card driver / FAT / file API, all returning R4) are:

| stub entry | default return script | where called from ([code]) |
|---|---|---|
| `[emulator]` `0x80081E7C` | `0` | `[code]` `0x8008148E` |
| `[emulator]` `0x80082026` | `0` (twice) | `[code]` `0x800814A2`, `0x80081512` |
| `[emulator]` `0x800895C0` | `0` (twice) | `[code]` `0x800814BE`, `0x80081526` |
| `[emulator]` `0x8008B3AA` | `0` (up to twice) | `[code]` `0x800814D0`, `0x80081540` |
| `[emulator]` `0x8008B48C` | `0` | `[code]` `0x800814E6` |
| `[emulator]` `0x8008963A` | `0` | `[code]` `0x800814EE` |
| `[emulator]` `0x800820A4` | `0` | `[code]` `0x800814FE` |
| `[emulator]` `0x80089198` | `0` (up to twice) | `[code]` `0x80081878` |
| `[emulator]` `0x800893E4` | `0` (up to twice) | `[code]` `0x8008188E` |
| `[emulator]` `0x8008955C` | `0` (up to twice) | `[code]` `0x8008189C`, `0x8008191C` |
| `[emulator]` `0x800889F4` | `0` | `[code]` `0x800815EC`, `0x80081796` |
| `[emulator]` `0x80088AFE` | `0` | `[code]` `0x8008161E`, `0x800817C0` |
| `[emulator]` `0x80088BAA` | `0` | `[code]` `0x8008162A`, `0x800817CC` |

`[emulator]` `0x8008BC98` (strcpy, `[code]` `0x8008BC98`-`0x8008BCA4`) is **not** stubbed: its
real instructions (including the `BNE:D` delay slot) execute in the runs.
`[emulator]` `INT #0x40` is stubbed without modifying any loaded code byte: `TBR` register is
seeded `0x8008C200`, the vector word at `TBR+0x3FC-0x40*4 = 0x8008C4FC` is seeded `0x8008C500`,
and `0x8008C500` holds `9730` (`RETI`). `[code]` `ramcode.asm` has 89 `INT` instructions, 6 of
them in `0x8008146A`-`0x80081860` (`0x80081656`, `0x80081712`, `0x8008172C`, `0x800817F2`,
`0x80081838`, `0x80081852`). `[emulator]` This models a kernel syscall returning immediately with
no side effect; it is not a REALOS/µITRON implementation.

### 0.4 Exact memory/register seeds (all [emulator])

`[emulator]` Common card-task state: `SP=SSP=0x9D390000`, `RP=0x9D380020` (STOP),
`pc=0x8008146A` (or the isolated start), `TBR=0x8008C200`; pages mapped at `0x50000000`,
`0x80200000`, `0x80080000`, `0x8008C000`, `0x80800000`, `0xD0000`, `0x9D380000`,
`0x9D390000`, `0x00040000` (plus pages auto-mapped by `loadFile`); all mapped pages zeroed by
`loadFile`/mapping except the two loaded files; `[0xDFFFC]=0x00040000`;
`[0x80200054]=0x80200200`, `[0x80200058]=0x80200100`, `[0x80200038]=0`;
`mem.store16(0x9D380020, 0xE0FE)` (self-branch; never executed).
`[emulator]` Per case: filename bytes + NUL at `0x8020003C` (`R11` value set by real
`0x80081482 LDI:32 #0x8020003C,R11`), synthetic file-size word at `0x80200050`
(= `0x8020003C + 0x14`, read by real `0x800815A2 LD @(R13,R0),R0` with `R13=0x14`).
`[emulator]` Synthetic "bytes read" out-param: when the stub at `0x80088AFE` is entered, the
harness writes `syntheticBytesRead` to `[R7]` (`= [R14-0x004] = 0x9D38FFCC` of the `0x8008158A`
frame, probed from the real run: `R14=0x9D38FFD0`); this models the stubbed read function's
out-parameter and is applied **after** the name-match routine has finished using that stack slot.
`[emulator]` Isolated runs additionally seed `R4`/`R5` (name-match args), `R4` (flash-routine
arg) or `R8`-`R11` (mount run) as stated in each mode's `[SETUP]` log line.

### 0.5 Stop-before set (all [emulator]; roles verified [code])

`[emulator]` `stopBefore` = `{0x9D380020, 0x8008192E}` plus the nine flash-path routine entries
`0x80081C04, 0x80081C5E, 0x80081D46, 0x80081D02, 0x80081D96, 0x80081CC0, 0x80081E34,
0x80081E46, 0x80081E60`. `[code]` Their first instructions are respectively `8E0C STM0 (R4,R5)`,
`8E0E STM0 (R4,R5,R6)`, `1704 ST R4,@-R15`, `8E0C`, `8E0C`, `8E0E`, `1781 ST RP,@-R15`,
`8E0C`, `8E0E`. `[emulator]` No byte of any of these nine routines was replaced by a stub, and
none of the 13 stub byte-ranges (`E .. E+7`) overlaps any of the critical routines
`0x8008146A`-`0x80081588` (card task), `0x8008158A`-`0x8008173A` (R830 flash),
`0x8008173C`-`0x80081860` (L830 flash), `0x80081862`-`0x8008192C` (name match),
`0x80081944`-`0x80081966` (jump), or `ramdata.bin` (`0x8008BCD8`-`0x8008C200`).

### 0.6 Emulator limits ([emulator] / [code] / [unknown])

`[emulator]` `DebuggableMemory(false)` = plain RAM; no `ExpeedPinIoListener`, no `FrIoPort`, no
front panel, no DMA, no external interrupts, no real flash, no SD host, no USB, no camera, no
REALOS/µITRON kernel and no task switching (`INT #0x40` is the `RETI` stub above).
`[code]` `ExpeedPinIoListener.java` defines `PORT_VALUE_ADDRESS=0x50000100`,
`PORT_CONFIG_ADDRESS=0x50000200`, `NUM_PORT=14`, "D5100 specific"; port index `0x19` is
unmodelled (`docs/RECOVERY-PIN.md` §2.4, §4.1 `[doc claim]` from `[code]`).
`[doc claim]` `docs/BOOT-AND-RECOVERY.md` "Sources / conventions": "Emulator limits `[emulator]`:
no kernel (µITRON tasks, events, `INT #0x40`), no DMA, no external interrupts, no real flash/SD,
no sensor/codec/serial peripherals; partial boot only".

---

## 1. (a) The four reset decisions — real instructions `0xE026A`-`0xE029E`

`[emulator]` Setup for each case: fresh `DebuggableMemory(false)`, `resident.bin` loaded at
`0xE0000`, page `0x50000000` and `0xD0000` mapped, byte `0x50000119` seeded (`0xA0`/`0xA4`),
word `[0xDFFFC]` seeded, `SP=0x9D390000`, `RP=STOP`, `pc=0xE026A`,
`stopBefore={0x00040000, 0x000E02A0}`. `[emulator]` The counts below are **executed
instructions** (PC before each executed instruction, multi-cycle skip ticks excluded by
`getTotalCycles()`); the final PC is the decision target, **not executed** (stop-before), so it
is not in the trace.

| # | `[emulator]` port byte | `[emulator]` `[0xDFFFC]` | `[emulator]` `0x50000102` after `STB` | `[emulator]` branch proven taken | `[emulator]` decision PCs executed | `[emulator]` final PC / stop reason | `[emulator]` erase/write entered |
|---|---|---|---|---|---|---|---|
| 1 | `0xA0` (bit2=0) | `0x00040000` | `0x00` | `[emulator]` `0xE028C BEQ 0xE02A0` taken (`0xE028E`-`0xE029E` absent from trace) | `0xE026A,0xE0270,0xE0272,0xE0274,0xE0276,0xE0278,0xE027E,0xE0280,0xE0286,0xE0288,0xE028A,0xE028C` (12 executed instructions, 12 distinct PCs) | `0x000E02A0` / `STOP_BEFORE 0x000E02A0` | `[emulator]` no |
| 2 | `0xA4` (bit2=1) | `0x00040000` | `0x80` | `[emulator]` `0xE028C BEQ` **not** taken; `0xE029C BEQ` **not** taken (`CMP` `Z=0`); `0xE029E JMP @R1` taken | `0xE026A..0xE028C` plus `0xE028E,0xE0292,0xE0294,0xE029A,0xE029C,0xE029E` (18 executed instructions, 18 distinct PCs) | `0x00040000` / `STOP_BEFORE 0x00040000` | `[emulator]` no |
| 3 | `0xA4` (bit2=1) | `0xFFFFFFFF` | `0x80` | `[emulator]` `0xE029C BEQ 0xE02A0` taken (`CMP` `Z=1`); `0xE029E` absent from trace | `0xE026A..0xE028C`, `0xE028E,0xE0292,0xE0294,0xE029A,0xE029C` (17 executed instructions, 17 distinct PCs) | `0x000E02A0` / `STOP_BEFORE 0x000E02A0` | `[emulator]` no |
| 4 | `0xA0` (bit2=0) | `0xFFFFFFFF` | `0x00` | `[emulator]` `0xE028C BEQ 0xE02A0` taken; `[0xDFFFC]` never read | same 12 executed instructions as case 1 | `0x000E02A0` / `STOP_BEFORE 0x000E02A0` | `[emulator]` no |

`[emulator]` Register/flag details at the stop: case 1 `R0=0`, `R1=0x04`, `Z=1`; case 2
`R0=0xFFFFFFFF`, `R1=0x00040000`, `Z=0`; case 3 `R0=0xFFFFFFFF`, `R1=0xFFFFFFFF`, `Z=1`;
case 4 `R0=0`, `R1=0x04`, `Z=1`. `[emulator]` At `0xE0274` the byte `& 0x04` is isolated,
`0xE0276 LSL #5` makes `0x80` or `0x00`, and `0xE027E STB` writes the **whole** byte
`0x50000102` (`0x80`/`0x00`), matching `docs/RECOVERY-PIN.md` §3.1 `[doc claim]` from `[code]`.
`[code]` No `CALL` or `JMP` to any flash routine exists in `0xE026A`-`0xE029E`; the erase/write
routines live in ramcode at `0x80081C04` etc. (§4), so "no erase/write routine entered" is also
a `[code]` fact for this block.

**What the synthetic memory-mapped port byte proves and does not prove** `[emulator]`:
it proves **FR instruction semantics and control flow** of the real resident bytes: that
`LDUB @R1,R0` reads the seeded byte, `AND #0x04` isolates bit 2, `LSL #5` maps it to `0x80`,
`STB` writes `0x50000102`, and that the two `BEQ`s / `JMP @R1` select exactly the four outcomes
above. `[emulator]` It does **not** prove what the hardware port `0x50000119` returns at
power-on, that bit 2 is an input on the D3200, what drives it, what `0x50000102` bit 7 drives,
that the CPU takes its reset vector from `0xFFFFC`, or any camera behaviour.
`[doc claim]` `docs/RESIDENT-CODE.md:25-26`: "That the FR CPU takes its reset vector from
`0xFFFFC` is architecture knowledge, not proven here." `[camera]` `docs/RESIDENT-CODE.md`
"Button watch over USB": `0x50000119` read `0xA4` with nothing held; bit 2 was never seen
cleared; which control drives bit 2 is `[unknown]`.

---

## 2. (b) Card task `0x8008146A` with stubbed kernel/card driver, and isolated decision routines

### 2.1 Can the full kernel run? ([emulator] / [unknown])

`[emulator]` **No**: no µITRON/REALOS, no `INT #0x40` semantics (stubbed as `RETI`), no DMA, no
external interrupts, no real SD/flash, no sensor/codec/serial peripherals. `[emulator]` What was
run instead is the **real card-task code** `0x8008146A`-`0x80081588` plus the real R830/L830
flash routines, real name matcher `0x80081862` and real jump routine `0x80081944`, with the
kernel/card-driver/FAT/file-API functions replaced by the documented return-value stubs (§0.3)
and the REALOS syscall replaced by the `RETI` stub. `[emulator]` In addition, the individual
decision routines were run in isolation with synthetic inputs (§2.4-§2.6).

### 2.2 Proof the stub cannot bypass the size check

`[code]` The R830 size check is at `0x800815A4 LDI:32 #0x00C80000,R1`,
`0x800815AA CMP R1,R0`, `0x800815AC BEQ 0x800815B8`; the wrong-size exit is
`0x800815AE LDI:8 #0,R4`, `0x800815B0 LDI:32 #0x80081732,R12`,
`0x800815B6 JMP @R12 ; 0x80081732`. `[code]` `0x8008159E LD @(R14,0x010),R0` and
`0x800815A2 LD @(R13,R0),R0` (`R13=0x14`) load the file-size word from the argument
(`0x8020003C + 0x14 = 0x80200050`). `[code]` The L830 size check is `0x80081756 LDI:20
#0x20000,R1`, `0x8008175A CMP R1,R0`, `0x8008175C BEQ 0x80081762`, wrong-size exit
`0x8008175E LDI:8 #0,R4`, `0x80081760 BRA 0x80081858`.
`[emulator]` No stub entry lies in `0x8008158A`-`0x8008173A` or `0x8008173C`-`0x80081860`
(§0.5), and the harness never patches bytes in those ranges: the only **code** bytes written by
the harness are the 13 stub sites listed in §0.3, the `RETI` stub at `0x8008C500` and the STOP
self-branch at `0x9D380020`; the remaining writes are seeds of data/stack words (§0.4). `[emulator]` The size-check PCs
`0x800815A4, 0x800815AA, 0x800815AC` appear in the wrong-size and right-size traces,
`0x80081756, 0x8008175A, 0x8008175C` appear in the wrong-size L830 trace.
`[emulator]` Isolated matrix (§2.5): only size `0xC80000` passes `0x8008158A`, only `0x20000`
passes `0x8008173C`; all other tested sizes return immediately. `[emulator]` Therefore the stub
set cannot bypass the size check: the check instructions are real, executed instructions whose
operands come from seeded memory, not from a stub return value.
`[unknown]` Whether a *computed* call or an unmodelled kernel path could reach the flash
routines by another route; settle with a full kernel-capable emulator (§6).

### 2.3 Full card-task runs — exact results (all [emulator])

Column "stub override" is the only difference from the default stub set (§0.3). "final PC /
stop reason": `STOP_BEFORE 0x8008192E` = reached `0x80081944`'s `CALL 0x8008192E` (jump-to-main
trampoline) and stopped before executing it; `BREAKCONDITION pc=0x9D380020` = the card task's
`RET` at `0x80081588` returned to the STOP trampoline; `STOP_BEFORE 0x80081C04` = stopped at the
first erase/write routine entry.

| case | stub override / seeds | key decisions (PCs) and branch taken | instructions (distinct PCs) | final PC / stop reason | erase/write entered |
|---|---|---|---|---|---|
| **no card, variant A** (`NOCARD_INIT_ERR`) | `[emulator]` `0x80082026` returns `0x80001006`; filename `R8301234.BIN`, size `0xC80000` | `[emulator]` `0x800814A4 CMP #0,R4` → `0x800814A6 BEQ` **not** taken; `0x800814AA BANDH #7,@R9` (LED off); `0x800814AC CALL 0x80081944`; inside `0x80081944`: `0x80081952 CMP2 #-1,R0`, `0x80081954 BNE 0x80081958`, `0x80081958 ANDCCR #0xEF`, `0x8008195E LD @(R14,-4),R4`, `0x80081960 CALL 0x8008192E` | `[emulator]` 37 (37) | `[emulator]` `0x8008192E` / `STOP_BEFORE 0x8008192E`; `R4=0x00040000` | `[emulator]` no |
| **no card, variant B** (`NOCARD_MOUNT_ERR`) | `[emulator]` `0x8008B3AA` returns `0x80001006` on both calls | `[emulator]` `0x800814D6 CMP #0,R0` → `0x800814D8 BEQ` not taken; error path `0x800814DA`-`0x8008151C`; `0x8008151C CMP #0x80001006,R0` → `0x8008151E BNE 0x80081552` **not** taken (retry); `0x8008152E STB R1,@(R13,R0)` writes `0x0B`; second mount at `0x80081540`; `0x80081546 CMP #0,R0` → `0x80081548 BEQ 0x80081552` **not** taken; `0x8008154A-0x80081550` LED off, `R4=0`, `BRA 0x80081582` | `[emulator]` 93 (87) | `[emulator]` `0x9D380020` / `BREAKCONDITION pc=0x9D380020` (task ends, **no** `0x80081944` call) | `[emulator]` no |
| **no card, variant C** (`NOCARD_MOUNT_OTHER`) | `[emulator]` `0x8008B3AA` returns `0x80001005`; `0x800893E4` script `1/1`; filename `D3200_0104.BIN` | `[emulator]` `0x8008151E BNE 0x80081552` **taken** → file search; `0x8008155E`/`0x80081572 CALL 0x80081862` both return 0 → `0x80081562 BEQ 0x8008156A` taken, `0x80081576 BEQ 0x8008157E` taken; `0x8008157E CALL 0x80081944` | `[emulator]` 158 (123) | `[emulator]` `0x8008192E` / `STOP_BEFORE 0x8008192E` | `[emulator]` no |
| **card with no matching file** (`NO_MATCH`) | `[emulator]` mount `0`; `0x800893E4` script `1/1` (directory ends before any entry); filename `D3200_0104.BIN` | `[emulator]` `0x800814D8 BEQ 0x80081552` taken; `0x80081552`-`0x8008157E` search chain as above, both name matches return 0, `0x80081944` entered | `[emulator]` 131 (98) | `[emulator]` `0x8008192E` / `STOP_BEFORE 0x8008192E` | `[emulator]` no |
| **wrong-size R830** (`WRONG_R830`, size `0xC7FFFE`) | `[emulator]` filename `R8301234.BIN`; `[0x80200050]=0xC7FFFE` | `[emulator]` name match returns 1 (`0x80081914-0x80081920`); `0x80081562 BEQ` not taken; `0x80081566 CALL 0x8008158A`; `0x800815AC BEQ` **not** taken; `0x800815B6 JMP @R12` → `0x80081732 LEAVE` → `RET` → `0x80081568 BRA 0x80081582` → `RET` | `[emulator]` 553 (154) | `[emulator]` `0x9D380020` / `BREAKCONDITION pc=0x9D380020` | `[emulator]` no |
| **wrong-size R830** (`WRONG_R830_ZERO`, size `0`) | `[emulator]` same, size `0` | `[emulator]` same path; `R0=0` at `0x800815AA` | `[emulator]` 553 (154) | `[emulator]` `0x9D380020` / `BREAKCONDITION` | `[emulator]` no |
| **wrong-size R830** (`WRONG_R830_PLUS1`, size `0xC80001`) | `[emulator]` same, size `0xC80001` | `[emulator]` same path; `R0=0xC80001` at `0x800815AA` | `[emulator]` 553 (154) | `[emulator]` `0x9D380020` / `BREAKCONDITION` | `[emulator]` no |
| **right-size R830** (`RIGHT_R830`, size `0xC80000`) | `[emulator]` filename `R8301234.BIN`; synthetic bytes-read out-param `0xC80000` | `[emulator]` name match 1; size check `0x800815AC BEQ 0x800815B8` **taken**; `0x800815CA`/`0x800815DA` real strcpy; `0x800815EC` open; `0x80081604 BORH #8` (LED on); `0x8008161E` read (stub writes `0xC80000` to `[R7]`); `0x8008162A` close; `0x8008162E BANDH #7` (LED off); `0x80081634 BEQ 0x8008163A` taken; `0x80081644 BEQ 0x8008164A` taken; `0x8008164C ST R0,@R8` sets `[0x80200038]=6`; `0x80081656 INT #0x40` → `0x8008C500 RETI`; `0x8008165A` retry counter 3; `0x80081724 BGT 0x80081660` taken; `0x80081660`-`0x8008167A` real argument block; `0x8008167A CALL @R12` (`R12=0x80081C04`) | `[emulator]` 704 (223) | `[emulator]` `0x80081C04` / `STOP_BEFORE 0x80081C04`; at stop `R4=0x000C0000`, `R5=0x00020000`, `R12=0x80081C04`, `RP=0x8008167C`, `R14=0x9D38FFD0`, `[0x80200038]=6` | `[emulator]` no (stopped before first entry) |
| **wrong-size L830** (`WRONG_L830`, size `0xC80000`) | `[emulator]` filename `L8301234.BIN`; `0x800893E4` script `1/0` | `[emulator]` R830 name match returns 0 (`0x80081562 BEQ 0x8008156A` taken); L830 name match returns 1; `0x8008157A CALL 0x8008173C`; `0x8008175C BEQ 0x80081762` **not** taken; `0x80081760 BRA 0x80081858` → `RET` → `0x8008157C BRA 0x80081582` → `RET` | `[emulator]` 590 (163) | `[emulator]` `0x9D380020` / `BREAKCONDITION` | `[emulator]` no |

`[emulator]` In every case `[0x5000010C]` ended `0x00` (LED off); `[0x50000119]=0x00`,
`[0x50000102]=0x00` in card-task runs (the reset block was not run in those cases).
`[emulator]` With `[0xDFFFC]=0x00040000`, the `0x80081944` path reached `0x80081960
CALL 0x8008192E` with `R4=0x00040000` and stopped; `0x8008193A JMP @R4` was never executed.
`[unknown]` Which error code the real card driver returns with no card, hence which of variants
A/B/C is the camera's "no card" case; settle in §6. `[doc claim]`
`docs/RESIDENT-CODE.md:143`: "the mount error handling continues for errors other than
`0x80001006`; which error no card gives is unknown".

### 2.4 Isolated name-match routine `0x80081862` ([emulator])

`[emulator]` Setup: `R4` = pattern address (`0x8008BCF4` = `R830????.BIN` or `0x8008BCE4` =
`L830????.BIN`), `R5=0x8020003C` (directory-entry name), `0x800893E4` stubbed with the given
successive return values (`0` = entry available, `nonzero` = end of directory), `pc=0x80081862`,
`SP=0x9D390000`, `RP=STOP`. Result is `R4` at the `RET` (`1` = match, `0` = no match).

| `[emulator]` pattern / name / find-next script | `[emulator]` result R4 | `[emulator]` instructions | `[emulator]` notable PCs |
|---|---|---|---|
| R / `R8301234.BIN` / `0` | `1` | 480 | `[emulator]` `0x800818D0 BNE`, `0x800818F2 BEQ`, `0x80081908 BEQ`, `0x80081912 BNE` char loop; `0x80081914-0x80081920` close-and-return-1 |
| R / `R830abcd.BIN` / `0` | `1` | 480 | `[emulator]` uppercase path `0x800818F4-0x80081900` (`R4 = c - 0x61 + 0x41`) executed; lower-case name matches |
| R / `D3200_0104.BIN` / `0/1` | `0` | 82 | `[emulator]` `0x8008190A BRA 0x80081924` (mismatch → next entry) then `0x80081892 BEQ` not taken → `0x8008189C` close, `R4=0` |
| R / `R8301234.BIN` / `1` | `0` | 33 | `[emulator]` end-of-directory before any comparison |
| R / `R830123.BIN` / `0/1` | `0` | 334 | `[emulator]` wildcard/length mismatch path |
| R / `R83012345.BIN` / `0/1` | `0` | 334 | `[emulator]` wildcard/length mismatch path |
| L / `L8301234.BIN` / `0` | `1` | 480 | `[emulator]` L pattern matches |
| R / `L8301234.BIN` / `0/1` | `0` | 82 | `[emulator]` first character mismatch |

`[code]` The comparison routine: `0x800818AC`-`0x80081922` walks two pointers (arg R4 pattern,
arg R5 name), `0x800818CC CMP #0x3F,R0` = `'?'` wildcard, `0x800818E6 LDI:32 #0x8008C0FC,R13`
+ `0x800818EC LDUB @(R13,R0),R0` + `0x800818EE AND #0x40,R1` = upper-case table lookup on the
name byte, `0x80081906 CMP R4,R5` = equality, `0x80081910 CMP #0,R0` = end of pattern,
`0x8008191C CALL 0x8008955C` = close, `0x8008191E LDI:8 #1,R4` = success.
`[emulator]` With a find-next script of only `0`, a non-matching name loops forever (the synthetic
directory never ends); the harness hit its step `LIMIT` in those runs (observed at
`pc=0x800818DE`), which is a property of the synthetic stub, **not** a firmware result. The
`0/1` scripts above avoid that artifact.
`[unknown]` Whether the real FAT directory enumeration ever returns "end of directory" or how
many entries exist on a real card; settle with a real FAT/card model (§6).

### 2.5 Isolated size checks `0x8008158A` (R830) and `0x8008173C` (L830) ([emulator])

`[emulator]` Setup: `R4=0x8020003C` (argument), `[0x80200050]` = test size, `SP=0x9D390000`,
`RP=STOP`, `pc` = routine entry, stub set as §0.3, and the synthetic bytes-read out-param
enabled for the passing size. `20` instructions = immediate wrong-size return.

| `[emulator]` size | `[emulator]` `0x8008158A` (R830, needs `0xC80000`) | `[emulator]` `0x8008173C` (L830, needs `0x20000`) |
|---|---|---|
| `0` | `RET` to STOP, `R4=0`, 20 instr. | `RET` to STOP, `R4=0`, 19 instr. |
| `1` | `RET` to STOP, `R4=0`, 20 instr. | `RET` to STOP, `R4=0`, 19 instr. |
| `0x20000` | `RET` to STOP, `R4=0`, 20 instr. | `STOP_BEFORE 0x80081E46`, `R4=0x000E0000`, 112 instr. |
| `0xC7FFFE` | `RET` to STOP, `R4=0`, 20 instr. | `RET` to STOP, `R4=0`, 19 instr. |
| `0xC80000` | `STOP_BEFORE 0x80081C04`, `R4=0x000C0000`, 116 instr. | `RET` to STOP, `R4=0`, 19 instr. |
| `0xC80001` | `RET` to STOP, `R4=0`, 20 instr. | `RET` to STOP, `R4=0`, 19 instr. |
| `0xFFFFFFFF` | `RET` to STOP, `R4=0`, 20 instr. | `RET` to STOP, `R4=0`, 19 instr. |

`[emulator]` In both passing cases the stop was **before** executing the erase/write routine
entry (`0x80081C04` for R830, `0x80081E46` for L830); no erase/write instruction executed.
`[emulator]` With the wrong-size exits, the trace ends `... 0x800815A4, 0x800815AA,
0x800815AC, 0x800815AE, 0x800815B0, 0x800815B6, 0x80081732, 0x80081734, 0x80081736,
0x80081738, 0x8008173A` (R830) and analogously `... 0x8008175A, 0x8008175C, 0x8008175E,
0x80081760, 0x80081858, 0x8008185A, 0x8008185C, 0x8008185E, 0x80081860` (L830).

### 2.6 Isolated mount-error handling ([emulator], with a stated limitation)

`[emulator]` An isolated run starting at `0x800814B2` (after the card-task prologue) with synthetic
`R8=0x80200058, R9=0x50000100, R10=0x80200054, R11=0x8020003C` reproduced the decisions
`0x800814D8`, `0x8008151E`, `0x80081548`, `0x80081552`, `0x8008155E`, `0x80081572`,
`0x8008157E`, `0x80081944` for mount errors `0`, `0x80001005`, `1`. `[emulator]` With error
`0x80001006` (retry-fails), that isolated run hit a **harness artifact**: without the real
prologue, the epilogue `0x80081584 LD @R15+,RP` popped a garbage RP and the CPU ended at
`0x00010000` with `EXC NoClassDefFoundError`. `[emulator]` That artifact is not a firmware
result; the correct `0x80001006` twice-retry outcome is the full card-task run
`NOCARD_MOUNT_ERR` in §2.3, whose prologue/epilogue ran. `[emulator]` These isolated runs are
not used as proof of anything in §3.

---

## 3. (c) CRITICAL: wrong-size R830 reaches NO erase or write call

### 3.1 Emulator proof (the executed path, all [emulator])

`[emulator]` Run `WRONG_R830` (`[0x80200050]=0xC7FFFE`, filename `R8301234.BIN`,
`[0xDFFFC]=0x00040000`): 553 executed instructions / 154 distinct PCs, starting `0x8008146A`,
ending `0x9D380020` (STOP). The complete distinct-PC trace (in execution order) is:

```
8008146A 8008146C 8008146E 80081470 80081476 8008147C 80081482 80081488
8008148E 80081E7C 80081E82 80081490 80081496 80081498 8008149A 8008149C
800814A2 80082026 8008202C 800814A4 800814A6 800814B2 800814B4 800814B6
800814B8 800814BE 800895C0 800895C6 800814C0 800814C2 800814C4 800814CA
800814D0 8008B3AA 8008B3B0 800814D2 800814D4 800814D6 800814D8 80081552
80081554 80081556 8008155C 8008155E 80081862 80081864 80081866 80081868
8008186E 80081870 80081872 80081878 80089198 8008919E 8008187A 8008187C
80081882 80081924 80081884 80081886 80081888 8008188E 800893E4 800893EA
80081890 80081892 800818A2 800818A4 800818A6 800818A8 800818AA 80081922
800818AC 800818AE 800818B0 800818B2 800818B4 800818B6 800818B8 800818BA
800818BC 800818BE 800818C0 800818C2 800818C4 800818C6 800818C8 800818CA
800818CC 800818CE 800818D0 800818DC 800818DE 800818E0 800818E2 800818E4
800818E6 800818EC 800818EE 800818F0 800818F2 80081902 80081904 80081906
80081908 8008190C 8008190E 80081910 80081912 800818D2 800818D4 800818D6
800818D8 800818DA 80081914 80081916 8008191C 8008955C 80089562 8008191E
80081920 80081926 80081928 8008192A 8008192C 80081560 80081562 80081564
80081566 8008158A 8008158C 8008158E 80081590 80081592 80081598 8008159E
800815A0 800815A2 800815A4 800815AA 800815AC 800815AE 800815B0 800815B6
80081732 80081734 80081736 80081738 8008173A 80081568 80081582 80081584
80081586 80081588
```

`[emulator]` None of the nine flash-path entries (§0.5) appears in this trace, and the harness
reported `erase/write routine entry EXECUTED: false`. `[emulator]` The same 553-instruction trace
and `false` verdict occurred for sizes `0` and `0xC80001` (only `R0` at `0x800815AA` differs:
`0x00C7FFFE`, `0x00000000`, `0x00C80001`). `[emulator]` The stub calls in that run were
`0x80081E7C#1`, `0x80082026#1`, `0x800895C0#1`, `0x8008B3AA#1`, `0x80089198#1`,
`0x800893E4#1`, `0x8008955C#1` (all return `0`), i.e. 7 stub calls, none of them a flash routine.

**Every path enumerated with exact decision addresses** ([code] for addresses, [emulator] for
which were executed in the wrong-size run):

* `[code]` **Name match** `0x80081556 LDI:32 #0x8008BCF4,R4`, `0x8008155C MOV R11,R5`,
  `0x8008155E CALL 0x80081862`, `0x80081560 CMP #0,R4`, `0x80081562 BEQ 0x8008156A`,
  `0x80081564 MOV R11,R4`, `0x80081566 CALL 0x8008158A`. `[emulator]` In the wrong-size run,
  `0x80081862` returned `R4=1` (its `0x80081914`, `0x8008191E LDI:8 #1,R4` executed), so
  `0x80081562 BEQ` was **not** taken and `0x80081566` called the flash routine.
* `[code]` **Size check** `0x8008159E LD @(R14,0x010),R0`, `0x800815A2 LD @(R13,R0),R0`,
  `0x800815A4 LDI:32 #0x00C80000,R1`, `0x800815AA CMP R1,R0`, `0x800815AC BEQ 0x800815B8`.
  `[emulator]` `0x800815AC` executed and **not** taken (`Z=0`), with `R0=0x00C7FFFE` (or `0`,
  `0xC80001`).
* `[code]` **Wrong-size exit** `0x800815AE LDI:8 #0,R4`, `0x800815B0 LDI:32 #0x80081732,R12`,
  `0x800815B6 JMP @R12` → `0x80081732 LEAVE`, `0x80081734 LD @R15+,RP`,
  `0x80081736 LDM1 (R8,R9)`, `0x80081738 ADDSP #0x004`, `0x8008173A RET`.
  `[emulator]` All these PCs executed; `0x800815B8` (the success path) was absent.
* `[code]` **Return to card task** `0x80081568 BRA 0x80081582` → `0x80081582 LEAVE`,
  `0x80081584 LD @R15+,RP`, `0x80081586 LDM1`, `0x80081588 RET` → STOP. `[emulator]` All
  executed; **no** `0x8008156A` L830 search and **no** `0x8008157E CALL 0x80081944` in the trace.
* `[code]` **Mount/retry paths** `0x800814A4 CMP #0,R4`, `0x800814A6 BEQ 0x800814B2`,
  `0x800814AC CALL 0x80081944`, `0x800814D6 CMP #0,R0`, `0x800814D8 BEQ 0x80081552`,
  `0x8008151C CMP #0x80001006,R0` (`LDI:32` at `0x80081516`), `0x8008151E BNE 0x80081552`,
  `0x80081546 CMP #0,R0`, `0x80081548 BEQ 0x80081552`, `0x80081550 BRA 0x80081582`.
  `[emulator]` In the wrong-size run mount returned 0, so `0x800814D8 BEQ 0x80081552` was taken
  and the retry block `0x800814DA`-`0x80081550` was not executed; the retry-fail and
  init-failure paths were separately run (`NOCARD_MOUNT_ERR`, `NOCARD_INIT_ERR`, §2.3) and also
  reported `erase/write routine entry EXECUTED: false`.
* `[code]` **Error paths in the R830 routine** `0x800815F4 BGE 0x80081600` /
  `0x800815FE JMP @R12 ; 0x80081732` (open failure), `0x80081634 BEQ 0x8008163A` /
  `0x80081638 BRA 0x80081732` (read failure), `0x80081644 BEQ 0x8008164A` /
  `0x80081648 BRA 0x80081732` (byte-count mismatch), `0x8008167E`, `0x80081698`,
  `0x800816B6`, `0x800816E8`, `0x80081708` (`BNE`/`BRA 0x8008171A` retry-decrement),
  `0x8008171A` decrement, `0x80081724 BGT 0x80081660` (3 attempts). `[emulator]` **None** of
  these executed in the wrong-size run: the size check exits before `0x800815B8`.
* `[code]` **LED paths** (bit 7 of `0x5000010C` via `R9+0xC`): `0x800814AA BANDH #7,@R9`,
  `0x800814B6 BORH #8,@R0`, `0x8008154C BANDH #7,@R9`, `0x80081554 BANDH #7,@R9`,
  `0x80081604 BORH #8,@R0`, `0x8008162E BANDH #7,@R9`; task-2 loop `0x800813EE`-`0x80081440`
  with `INT #0x40` delays `0x1F4` (fast, 500) and `0x7D0` (slow, 2000) `[doc claim]`
  `docs/RESIDENT-CODE.md:97-99`. `[emulator]` In the wrong-size run `0x800814B6` (LED on) and
  `0x80081554` (LED off) executed; `[0x5000010C]` ended `0x00`; `[0x80200038]` stayed `0`
  (LED step count not set). No LED task (`0x80081968`) was run: no kernel/task switch exists.
* `[code]` **0x80081944 jump** `0x80081948 LDI:20 #0xDFFFC,R0`, `0x8008194C LD @R0,R0`,
  `0x80081952 CMP2 #-0x1,R0`, `0x80081954 BNE 0x80081958`, `0x80081958 ANDCCR #0xEF`,
  `0x8008195E LD @(R14,-4),R4`, `0x80081960 CALL 0x8008192E` → `0x8008193A JMP @R4`.
  `[emulator]` `0x80081944` is **not** in the wrong-size R830 trace (its three static call sites
  are `0x800814AC` init-fail, `0x8008157E` no-file, `[code]`); it was executed in the
  `NOCARD_INIT_ERR`, `NOCARD_MOUNT_OTHER` and `NO_MATCH` runs, where the harness stopped before
  `0x8008192E`, with `erase/write routine entry EXECUTED: false`.

### 3.2 Static call-graph proof ([code])

`[code]` There are exactly 115 `CALL`/`JMP`/branch/`RET`/`INT` instructions in
`0x8008146A`-`0x80081966` (from `ramcode.asm`). The complete static `CALL` list of the card
task is: `0x8008148E`, `0x800814A2`, `0x800814AC`, `0x800814BE`, `0x800814D0`, `0x800814E6`,
`0x800814EE`, `0x800814FE`, `0x80081512`, `0x80081526`, `0x80081540`, `0x8008155E`,
`0x80081566`, `0x80081572`, `0x8008157A`, `0x8008157E`; of the R830 routine: `0x800815CA`,
`0x800815DA`, `0x800815EC`, `0x8008161E`, `0x8008162A`, `0x8008167A`, `0x80081694`,
`0x800816B2`, `0x800816E4`, `0x80081704`; of the L830 routine: `0x80081774`, `0x80081784`,
`0x80081796`, `0x800817C0`, `0x800817CC`, `0x8008180A`, `0x8008182A`; of the name matcher:
`0x80081878`, `0x8008188E`, `0x8008189C`, `0x8008191C`; of the jump routine: `0x80081960`.
`[code]` The only static `CALL` sites whose annotated targets are flash-path entries are
`0x8008167A`/`0x80081694`/`0x800816B2` → `0x80081C04`, `0x800816E4`/`0x80081704` →
`0x80081C5E`, `0x8008180A` → `0x80081E46`, `0x8008182A` → `0x80081E60`; all are **after** a
size check (`0x800815AC`, `0x8008175C`) and, for R830, after the file-open/read/byte-count
checks (`0x800815F4`, `0x80081634`, `0x80081644`). `[code]` No static `JMP`/`BRA`/`BEQ`/`BNE`
target in `0x8008146A`-`0x80081966` is any of the nine entries in §0.5.
`[emulator]` For the executed wrong-size path the actual `CALL @R12` targets were read from real
`LDI:32` literals and are in §3.1's trace, so no computed target is involved there.
`[unknown]` Whether an unexecuted computed `CALL @Rn`, a kernel task switch, or an interrupt
vector could reach a flash routine on the camera; computed calls are not proof of absence. Settle
with a full kernel-capable emulator with all computed-call targets resolved (§6).

---

## 4. (d) Exact erase/write routine entry addresses stopped before (right-size R830)

`[emulator]` The `stopBefore` set for `RIGHT_R830` contained exactly: `0x9D380020` (STOP),
`0x8008192E` (jump-to-main trampoline), and the nine flash-path routine entries below.
`[emulator]` Exactly one was reached: `0x80081C04`, via `0x8008167A CALL @R12`; stop reason
`STOP_BEFORE 0x80081C04`, final PC `0x80081C04`, `R4=0x000C0000`, `R5=0x00020000`,
`R12=0x80081C04`, `RP=0x8008167C`. `[emulator]` The last four PCs of the executed trace were
`0x80081670, 0x80081674, 0x8008167A` (plus `0x8008166E` just before), so the `CALL` itself was
executed and the target's first instruction was not. `[emulator]` Report line:
`erase/write routine entry EXECUTED: false`.

| `[code]` entry | `[code]` first instruction | `[code]` role (checked against `ramcode.asm` and the parent's correction) | `[code]` call site(s) | `[emulator]` reached / executed in `RIGHT_R830` |
|---|---|---|---|---|
| `0x80081C04` | `8E0C STM0 (R4,R5)` | erase-range loop: `[code]` `0x80081C12 ADD R1,R0` (end = start+length), `0x80081C1E AND #0xFFFE0000` (align start to `0x20000`), `0x80081C22/0x80081C26` step `0x20000`, `0x80081C2C CALL 0x80081D46`, `0x80081C3A CALL 0x80081D02`, `0x80081C4C-0x80081C52` loop | `[code]` `0x8008167A`, `0x80081694`, `0x800816B2` (R830); `0x80081E56` (from `0x80081E46`) | **reached, NOT executed** |
| `0x80081C5E` | `8E0E STM0 (R4,R5,R6)` | write/program-range routine: `[code]` halfword loop `0x80081C82 CALL 0x80081D96`, `0x80081CAA CALL 0x80081CC0`, `0x80081CB0 CALL 0x80081E34` | `[code]` `0x800816E4`, `0x80081704` (R830); `0x80081E72` (from `0x80081E60`) | not reached |
| `0x80081D46` | `1704 ST R4,@-R15` | **sector-erase command**: `[code]` unlock `0x40AAA=0xAA`, `0x40554=0x55`, `0x40AAA=0x80`, `0x40AAA=0xAA`, `0x40554=0x55` (`0x80081D4C`-`0x80081D72`), `0x80081D76 LDI:8 #0x30,R1`, `0x80081D78 STH R1,@R0`, `0x80081D80 CALL 0x80081DE2` poll, `0x80081D8A CALL 0x80081E34` | `[code]` `0x80081C2C` | not reached |
| `0x80081D02` | `8E0C STM0 (R4,R5)` | **blank check**: `[code]` halfwords compared to `0xFFFF` (`0x80081D1C LDUH`, `0x80081D22 CMP #0xFFFF`, `0x80081D24 BEQ`), returns 1 if all blank | `[code]` `0x80081C3A` | not reached |
| `0x80081D96` | `8E0C STM0 (R4,R5)` | **halfword program**: `[code]` unlock `0xAA/0x55/0xA0`, `0x80081DC6 STH R0,@R1`, `0x80081DCC CALL 0x80081DE2` | `[code]` `0x80081C82`, `0x80081DCC` caller chain | not reached |
| `0x80081E34` | `1781 ST RP,@-R15` | **flash reset / read-mode**: `[code]` `0x80081E3C LDI:8 #0xF0,R1`, `0x80081E3E STH R1,@R0 ; 0x00040AAA` | `[code]` `0x80081D8A`, `0x80081DD6`, `0x80081CB0` | not reached |
| `0x80081CC0` | `8E0E STM0 (R4,R5,R6)` | **post-write verify**: `[code]` compares halfwords (`0x80081CE4 CMP R1,R0`), returns 1 on all-equal | `[code]` `0x80081CAA` | not reached |
| `0x80081E46` | `8E0C STM0 (R4,R5)` | L830 erase wrapper → `0x80081E56 CALL @R12 ; 0x80081C04` with `R4=0xE0000`, `R5=0x20000` | `[code]` `0x8008180A` | not reached |
| `0x80081E60` | `8E0E STM0 (R4,R5,R6)` | L830 write wrapper → `0x80081E72 CALL @R12 ; 0x80081C5E` | `[code]` `0x8008182A` | not reached |

`[emulator]` Additional low-level routine `0x80081DE2` (flash-status poll) is called from
`0x80081D80`/`0x80081DCC`; it was **not** in the stop-before set and was not reached because the
harness stopped at `0x80081C04`. `[code]` `0x80081CC0` is a verify routine, not an erase/write
routine; it is listed because it is in the flash write path and in the stop-before set.
`[emulator]` The `L830` isolated passing-size run (`sizesL 0x20000`) stopped before
`0x80081E46` (final PC `0x80081E46`), also with `erase/write routine entry EXECUTED: false`.

---

## 5. Check of the parent's correction (agreement and disagreement stated explicitly)

The parent ran `%USERPROFILE%\AppData\Local\Temp\opencode\EraseRangeProof.java` and
`EraseTraceProof.java` (read here, read-only) and asked that I CHECK rather than adopt.

**Agreement (verified independently, [code]):**
`[code]` `0x80081D46` is the sector-erase command routine (unlock `0x40AAA`/`0x40554`,
`STH #0x30,@R0`, poll `0x80081DE2`); `0x80081D02` is the blank check (all halfwords `0xFFFF`);
`0x80081D96` is the halfword program; `0x80081E34` is flash reset/read-mode; `0x80081C04` is the
erase-range loop (`AND #0xFFFE0000`, `0x80081C12 ADD R1,R0`, step `0x20000`); `0x80081C5E` is
the write-range routine. `[code]` `ADD Rj,Ri` destination is the second operand
(`FrInstructionSet.java:1431-1448`), so `0x80081C12 ADD R1,R0` gives `R0 = R0 + R1`.
`[code]` Second R830 erase call: `0x80081686 LDI:20 #0x40000,R4` / `0x8008168A LDI:20
#0x80000,R5` / `0x80081694 CALL @R12 ; 0x80081C04` → 4 sectors `0x40000, 0x60000, 0x80000,
0xA0000`. `[code]` Third: `0x800816A0 LDI:32 #0x00100000,R4` / `0x800816A6 LDI:32 #0x00BC0000,R5`
/ `0x800816B2 CALL @R12` → start `0x100000`, length `0xBC0000` = 94 sectors.
`[code]` R830 writes: `0x800816BE` block (`0x800816E4 CALL @R12 ; 0x80081C5E`, `R4=0x100000`,
`R6=0xBC0000`, `R5=0x80800000+0x100000-0x40000 = 0x808C0000`) and `0x800816F0` block
(`0x80081704 CALL @R12 ; 0x80081C5E`, `R4=0x40000`, `R5=0x80800000`, `R6=0xA0000`); neither
covers `0xE0000`-`0xFFFFF`. `[code]` The parent's block-start addresses (`0x80081660`,
`0x80081686`, `0x800816A0`, `0x800816BE`, `0x800816F0`) are the first `LDI` of each argument
block; the `CALL @R12` sites are `0x8008167A`, `0x80081694`, `0x800816B2`, `0x800816E4`,
`0x80081704`.

**Disagreement (explicit):**
`[emulator]` **The first R830 erase call does NOT pass `0xE0000`.** In my `RIGHT_R830` run the
emulator had `R4=0x000C0000`, `R5=0x00020000`, `R12=0x80081C04`, `RP=0x8008167C` at
`STOP_BEFORE 0x80081C04`; the isolated `sizecheck 0xC80000` run independently gave the same
`R4=0x000C0000`. `[code]` The full argument block (`ramcode.asm`) is `0x80081660 LDI:20
#0x40000,R4`; `0x80081664 LDI:20 #0xA0000,R12`; `0x80081668 ADD R12,R4` (→ `0xE0000`);
`0x8008166A LDI:20 #0x20000,R0`; **`0x8008166E SUB R0,R4`** (→ `0xC0000`, `SUB Rj,Ri`
destination = `Ri`, `FrInstructionSet.java:1536-1552`); `0x80081670 LDI:20 #0x20000,R5`;
`0x80081674 LDI:32 #0x80081C04,R12`; `0x8008167A CALL @R12`. `[emulator]` The PCs
`0x80081660, 0x80081664, 0x80081668, 0x8008166A, 0x8008166E, 0x80081670, 0x80081674,
0x8008167A` are all in the executed trace of the right-size run. `[emulator]` `EraseRangeProof.java`
does **not** run `0x80081660`: it starts at `0x80081C04` with a *synthetic* `R4=0xE0000,
R5=0x20000` chosen as its first argument (`run("first R830 erase call (0x80081660)", 0xE0000,
0x20000)`), so its "one sector `0xE0000-0xFFFFF`" result is a property of that synthetic input,
not a measurement of `0x80081660`. `[code]` With the measured `(0xC0000, 0x20000)` inputs,
`0x80081C04`'s alignment (`0xFFFE0000`) leaves `0xC0000`, end = `0xE0000`, so its loop issues
exactly one sector (`0xC0000-0xDFFFF`), consistent with
`docs/RESIDENT-CODE.md:83` `[doc claim]`: "Erase: `0xC0000`-`0xDFFFF`, then `0x40000`-`0xBFFFF`,
then `0x100000`-`0xCBFFFF`". `[code]` Also `0x80081C04` calls `0x80081D46` (erase command)
**first**, then `0x80081D02` (blank check); the parent's harness comment and log labels
("blank" at `0x80081D46`, "erase" at `0x80081D02`) are swapped relative to their own correction
text and to the disassembly. `[unknown]` Whether a real flash device would actually erase/program
these sectors: these routines were never executed here; settle with a real flash model / hardware
trace (§6).

`[code]` **Precision correction to parent item 3:** the `CMP` is `0x800815AA CMP R1,R0`
(`0x800815A4` is `LDI:32 #0x00C80000,R1`), the `BEQ` is `0x800815AC BEQ 0x800815B8`
(`0x800815B8` is the success continuation, not a branch), the wrong-size `R4=0` is
`0x800815AE LDI:8 #0,R4`, and the exit jump is `0x800815B6 JMP @R12 ; 0x80081732`
(`0x800815B0` loads `R12`). `[emulator]` This path was executed in all three wrong-size card-task
runs and all isolated wrong-size runs, with `R4=0` and no erase/write entry reached (§3).

---

## 6. (e) Explicit unknowns and what would settle them

| `[unknown]` | what would settle it |
|---|---|
| `[unknown]` What the hardware port `0x50000119` returns at power-on, and what drives bit 2. `[camera]` Only `0xA4` (bit 2 set) has been observed on the running camera (`docs/RESIDENT-CODE.md`). | `[camera]` clean USB read of `0x50000119` while each control is held and at power-on, first confirming the read accepts I/O addresses and has no side effects; `[code]` hardware pin-mux/register manual or schematic. **Do not perform here.** |
| `[unknown]` Whether `0x50000219` is the direction register on the D3200 (1=output/0=input is a D5100-specific emulator model), and what `0x50000102` bit 7 drives. | `[code]` datasheet/schematic; `[emulator]` a D3200 port model. |
| `[unknown]` Which error code the real card driver/FAT returns with no card (so which of variants A/B/C in §2.3 is the camera's "no card" path), and the real FAT directory enumeration / long-file-name mapping. | `[emulator]` full FAT + SD-host model in the emulator; `[camera]` camera test with no card while observing the loader path (camera test has flash risk if an `R830`/`L830` file is present; **do not perform**). |
| `[unknown]` Whether the REALOS kernel/µITRON tasks, `INT #0x40` semantics, DMA, external interrupts, computed `CALL @Rn` targets, vector fetches or a task switch can reach any flash routine by a path not in the static/emulated traces. | `[emulator]` a full kernel-capable emulator (µITRON tasks/events, `INT #0x40`, DMA, interrupts, all computed-call targets resolved) with watchpoints on the nine entries; `[code]` complete computed-target analysis of `ramcode.asm`. |
| `[unknown]` Whether the erased/programmed ranges are actually applied to the camera's flash, whether blank-check/verify/three-attempt retry behave as the code implies, and power-loss behaviour mid-update. | `[emulator]` real flash model (command unlock, sector erase, program, status poll) plus a full card-task run; `[camera]` hardware trace of the erase/write sequence (flash risk; **do not perform**). |
| `[unknown]` Whether the `0x80081944` → `0x8008192E` → `0x8008193A JMP @R4` path actually starts the main program on the camera, and whether the FR CPU reset vector is fetched from `0xFFFFC`. | `[emulator]` kernel-capable emulator with the decoded main image loaded and the jump executed; `[code]` hardware boot-ROM documentation. |
| `[unknown]` What the LED step count / slow (2000) and fast (500) blink physically indicate on this camera. `[doc claim]` `docs/RESIDENT-CODE.md:97-99` names the LED as bit 7 of `0x5000010C` and says "Which physical lamp this is: `[unknown]`". | `[code]` schematic; `[camera]` observation of the lamp during the blink (flash risk if a matching file is present; **do not perform**). |
| `[unknown]` Whether an `L830`/`R830` file with a matching name but untested content (checksums, sector alignment, card type) reaches the same decisions. | `[emulator]` real FAT/card model with card images; `[camera]` camera test (flash risk; **do not perform**). |

---

## 7. (f) Scope statement

`[emulator]` Every result in §1-§5 is a fact about **the stock resident/ramcode/decoded-image
bytes as executed by the FR emulator under explicitly synthetic state** (seeded memory bytes and
registers, scripted stub return values, `RETI` syscall stub, no I/O ports, no kernel, no SD/flash
model). `[emulator]` They are **not** camera behaviour, not measurements of the D3200 hardware,
not proof that the loader works end to end, and not proof of the absence of other code paths
(computed calls are not proof of absence). `[camera]` Quoted camera facts are limited to the
`[camera]` lines in `docs/RESIDENT-CODE.md` reproduced in §1 and §6; no camera test, USB access,
SD card write, firmware build/flash or commit/push was performed. `[doc claim]` Project notes are
quoted as notes, never as code proof.

---

## 8. Rules honored

`[emulator]` Read-only: no USB, SD card, builds, flash, commit/push; no existing file modified.
`[emulator]` Only `docs/recovery-deep-study/1-emulator-decisions.md` was created in the repo;
the harness source, classes and logs live under
`%USERPROFILE%\AppData\Local\Temp\opencode\agent-a-recovery\`.
`[emulator]` For the right-size R830 case the harness stopped at the first erase/write routine
entry (`0x80081C04`) and never executed it; the nine entries were never executed in any run.
`[emulator]` Every answer above is tagged `[code]`, `[emulator]`, `[camera]`, `[doc claim]` or
`[unknown]` (with a settling trace); no guess or assumption is presented as an answer.

---

## Summary (key proven facts and key unknowns, tagged)

`[code]` `resident.bin` (`0xE0000`), `ramcode.bin` (`0x800813D0`) and `ramdata.bin`
(`0x8008BCD8`) are the exact copy blocks declared in the `.dfr.txt` CODE ranges; word at
`0xFFFFC` = `0xE0000`; `[0xDFFFC]` in the decoded image = `0x40000`.
`[emulator]` Running real `0xE026A`-`0xE029E`: `0xA0` → `BEQ 0xE02A0` → PC `0xE02A0`,
`0x50000102=0x00`; `0xA4` + `0x40000` → `JMP @R1` → PC `0x40000`, `0x50000102=0x80`;
`0xA4` + `0xFFFFFFFF` → `BEQ 0xE02A0` → PC `0xE02A0`; `0xA0` + blank → `0xE02A0`. The port
byte is memory-mapped synthetic RAM: it proves instruction semantics/control flow, not hardware.
`[emulator]` With 13 documented stubs, a `RETI` syscall stub and seeded state, the real card task
ran all cases: no-card variants (3), no matching file, three wrong-size R830 sizes, right-size
R830, wrong-size L830. `[emulator]` Wrong-size R830: 553 instructions, size check at
`0x800815A4/0x800815AA/0x800815AC` fails, exit via `0x800815B6 JMP @R12` → `0x80081732` →
`RET` → `0x80081568` → `0x80081588 RET`; **no** erase/write entry, no L830 search, no
`0x80081944` call; LED on/off at `0x800814B6`, `0x81554`. `[emulator]` Right-size R830 stopped
`STOP_BEFORE 0x80081C04` (PC `0x80081C04`, `R4=0xC0000`, `R5=0x20000`, call `0x8008167A`);
none of the nine flash-path entries executed. `[code]` Parent's routine labels verified;
`[emulator]` disagreement: their `0xE0000` first-erase claim comes from a synthetic input to an
isolated `0x80081C04` harness, not from `0x80081660`, which has `SUB R0,R4` (`0x8008166E`).
`[unknown]` Real port bit 2 source, real no-card error code, REALOS/DMA/interrupts, computed
calls, real flash/SD behaviour, whether the jump to main works, and the physical LED — settle
with a kernel-capable emulator, real SD/flash models, D3200 port model and hardware docs;
camera tests carry flash risk and were not performed.

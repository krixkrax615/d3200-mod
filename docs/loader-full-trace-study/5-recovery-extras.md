# 5. Recovery extras: kernel-start / setup emulator proofs (2026-12-27)

Agent E of six. Read-only synthesis + FR-emulator work for item 5 ("anything useful
for recovery NOT ALREADY DOCUMENTED, and emulator proofs that settle open questions
where possible"). This file contains **only new findings**; the sources listed below
were read first and are not restated here.

**Sources read, not repeated:** `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`,
`docs/RECOVERY-DEEP.md` (incl. §5.1 retractions, §6 limits),
`docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`, `docs/BRICK-SAFETY.md`,
`docs/PARKED-OPTIONS.md`, `docs/SAFETY-HEADROOM-AUDIT.md`,
`docs/recovery-deep-study/*.md` (4 files), and the other five studies in this
directory (`0-parent-syscall-proof.md`, `1-byte-accounting.md`,
`2-function-census.md`, `3-hardware-and-magic.md`, `4-serial-task.md`,
`6-d5100-hints.md`). Where a fact below coincides with one of those files it is
labelled **independent confirmation**, not a new finding.

**Tags:** `[code]` = loader bytes / disassembly / emulator source; `[emulator]` = FR
emulator run (stubs/seeds stated); `[camera]` = quoted camera observation (none new);
`[doc claim]` = statement in a project document; `[unknown]` = not settled, with
what would settle it. No inferred causes or predictions are used as answers.
Computed calls are not proof of absence. **No procedure is recommended and no claim
that recovery is possible is made.**

> **`[emulator]` caveat:** every emulator result below is a fact about the **stock
> bytes under synthetic state in plain RAM**, NOT camera behaviour. The emulator has
> no µITRON/REALOS kernel implementation, no DMA, no external interrupts, no real
> flash, no SD host, no USB, no I/O-port/front-panel model, no clock/timer device and
> no task switching driven by hardware. Stop-before sets prevented any erase/write
> routine entry; `erase/write routine entry EXECUTED: false` in every run.

---

## 0. Harness, seeded state, limits

`[emulator]` Harness (compiled/run **only** under
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent5\`):
`Agent5_RecoveryExtras.java`, `.class`, `log-setup.txt`, `log-copy.txt`,
`log-kernelstart.txt`, `log-hook.txt`, `log-wrapper.txt`, `log-syscall-AB.txt`,
`log-syscall-E9.txt`, `log-syscall-56.txt`, `kernel-code.asm`,
`kernel-code-addr.asm`, `kernel-struct.asm`, `kernel.dfr.txt`,
`kernel-struct.dfr.txt`, `port-writes.txt`. Classpath = harness dir +
`batch_build/classes` + `batch_build/NikonEmulator.jar` +
`lib/commons-io-2.1.jar` + `lib/commons-lang3-3.1.jar`.

| seed / stub | exact value | purpose |
|---|---|---|
| `mem.loadFile(resident.bin, 0xE0000, false)` | real 131,072 B | all ROM sources |
| `DebuggableMemory(false)` | plain RAM, auto-maps pages on write | no port/flash model |
| `FrCPUState(STOP)`, `SP=SSP=0x80095B80`, `RP=STOP=0x9D380020`, `TBR=0x8008C200` | synthetic | register state; `SP` is the resident's own `0xE000C` value |
| `map()` | `0x0`, `0x50000000`, `0x50000500`, `0x80080000`, `0x800813D0`, `0x8008BCD8`, `0x8008C200`, `0x80200000`, `0x80200038`, `0x9D380000` | destination pages |
| `loadCopiedState()` | copies all seven real copy blocks from `resident.bin` into RAM | reproduces post-copy RAM **without** running the copy loops |
| synthetic `INT #0x40` | `0x1F40` at `0x9D380000`, `0x9FA0` NOP, `0xE0FF` HALT | `syscall` mode only; all dispatcher/kernel bytes real |
| synthetic port seeds | `0x50000001=0x00`, `0x50000119=0xA4` (setup mode); `0x50000001=0x00/0x01` (`btstl` mode) | instruction semantics only |
| `MemoryActivityListener` | `matches()=true`, `isReadOnly()=true`, logs `onStore8/16/32` | write log in `setup`/`hook` modes |
| `stopBefore` | 9 documented flash entries + `0x80081DE2` (`0x80081C04`, `0x80081C5E`, `0x80081D46`, `0x80081D02`, `0x80081D96`, `0x80081CC0`, `0x80081E34`, `0x80081E46`, `0x80081E60`, `0x80081DE2`), plus the per-mode PC below | never enter an erase/write routine |

Modes: `setup`, `copy`, `syscall <fc> <handler>`, `wrapper`, `kernelstart`, `hook`,
`btstl`. No USB, SD card, build, flash, commit or push; no existing repo file
modified; the only new repo file is this document.

---

## 1. NEW: kernel start executed on real kernel bytes `[emulator]` (settles open questions)

`[emulator]` Mode `kernelstart`: `loadCopiedState()` then run from **real kernel
start `0x800802EE`**, stop-before `0xE0BFC` (the computed call target). Result:
`STOP_BEFORE 0x000E0BFC`, **5745 executed instructions / 248 distinct PCs**,
`stop reason` (see `log-kernelstart.txt`), final `R12=0x000E0BFC`,
`RP=0x8008032A`, `[0x8009577C]=0x00000001`, `SP=SSP=0x80095B80`,
`TBR=0x8008C200`; `erase/write routine entry EXECUTED: false`. Last executed PCs:
`0x80080314, 0x8008031A, 0x80080320, 0x80080322, 0x80080328`.

**1.1** `[emulator]` This is an execution proof of the **computed call** at
`0x80080328 CALL @R12`: `R12` was loaded by the real `0x80080322 LDI:32
#0x000E0BFC,R12` and the CALL was reached. `0-parent-syscall-proof.md` proved the
same pair statically (`[code]`); this run proves it on the executed path. No static
reference to `0xE0000`, `0x8008C200` or any flash routine occurs on that path
(`[code]`, census of the 143 `LDI:32` sites in `kernel-struct.asm`: 55 distinct
immediates, only small constants, `0x000E0BFC`, `0x001F0030`, `0x00100004`/
`0x00200004`, `0x8008....` RAM addresses, and three masks
`0xCF8FFFFB`/`0xFFFCFFFB`/`0xFFFEFFFB`; none is a flash, port or vector
address).

**1.2** `[emulator]` **Task state after the 12 init calls** (all values read from
emulator RAM after the run; TCB/record addresses from `0x8008000C` header):

| task | record | TCB | priority (`+6` halfword → TCB `+0xC`) | TCB `+8` state | `+0x18` context | upper halfword at `+0xC` (attributes) | start (`+0x10`) |
|---|---|---|---|---|---|---|---|
| 1 | `0x80080010` | `0x8009565C` | `0x0003` → `0x00030000` | `0x00000000` | `0x80202508` | `0xC000` | `0x800813D0` |
| 2 | `0x8008002C` | `0x80095688` | `0x0002` → `0x00020000` | `0x00000010` | `0x00000000` | `0x4000` | `0x80081968` |
| 3 | `0x80080048` | `0x800956B4` | `0x0001` → `0x00010000` | `0x00000010` | `0x00000000` | `0x4000` | `0x80082898` |
| 4 (idle) | `0x80080064` | `0x800956E0` | `0x0021` → `0x00210000` | `0x00000000` | `0x80095B90` | `0x8000` | `0x800803D8` |

`[emulator]` `[0x80095520]=0x00000000`, ready-queue bitmap
`[0x80095524]=0x20000000`, 64-bit time `[0x80095630]/[0x80095634]=0/0`.
`[code]` `FrItronTaskTable.java` (`getUserCpuState`, `read`) fixes the context
layout: `context+0`=PC, `+4`=PS, `+8`=RP, `+0xC`=MDL, `+0x10`=MDH,
`+0x14`=R0…; `(load32(TCB+8)&0x1F)==0x10` is its DORMANT test. `[code]`
`0x80080C7A` does `LDUH @(record,0x06),R3` then `STH R3,@(TCB,0x0C)`;
`0x80080E56` uses `LDUH @(TCB,0x0C),R8` as the ready-queue index. `[code]`
`0x800804DA BTSTH #0x8,@R8` on the attribute byte selects `0x800804E4 CALL
0x80080C36` (autostart); only task 1's `0xC0` has that bit (documented statically
in `4-serial-task.md` §(a), **independent confirmation**).

**1.3** `[emulator]` **Autostart context is actually written**, settling the open
question in `1-byte-accounting.md` ("Whether ... the `0x80202508`/`0x80202908`/
`0x80202D08` task stacks are initialised by the kernel"): after the run,

```
task stack @0x80202508: 0x800813D0 0x001F0030 0x800800F4 0 0 0
task stack @0x80202908: 0 0 0 0 0 0
task stack @0x80202D08: 0 0 0 0 0 0
```

`[code]` `0x80080C36` sets `ST R6,@(R14,0x000)` with `R6 = LD @(record,0x010)`
(`0x800813D0`), `ST R8(0x001F0030),@(R14,0x004)` (PS),
`ST R8(0x800800F4),@(R14,0x008)` (RP). `[emulator]` So there **is** a
kernel-created context whose PC field is the card/flash task `0x800813D0`; the
kernel's context-restore path (`0x800803A6`–`0x800803D4` and `0x8008090C`
dispatcher) can restore it via `RETI`. `[unknown]` Whether the timer interrupt
that drives the dispatcher fires on the camera (no external interrupts are
modelled here); settle with a kernel-capable emulator with a modelled INT#24 device
and a watchpoint on `RETI` at `0x800803D4`/`0x800809A4`.

**1.4** `[emulator]` **Object tables after init** — the run proves which init
routine consumes which table and the resulting fields (other studies decoded the
tables statically and left the object types `[unknown]`):

| table | init routine called at | count / size | object pointers | object `+8` after init | record `+0xC` |
|---|---|---|---|---|---|
| `0x80080080` | `0x80080306 CALL 0x800804F0` | 2 / `0x10` | `0x8009570C`, `0x8009571C` | `0x00010000` (both) | `0x00010001` (both) |
| `0x800800A4` | `0x80080308 CALL 0x80080516` | 2 / `0x10` | `0x8009572C`, `0x8009573C` | `0` (both) | `0` (both) |
| `0x800800C8` | `0x8008030A CALL 0x8008053C` | 0 / `0x0C` | — | — | — |
| `0x800800CC` | `0x8008030C CALL 0x80080562` | 0 / `0x1C` | — | — | — |
| `0x800800D0` | `0x8008030E CALL 0x800805AE` | 0 / `0x18` | — | — | — |
| `0x800800D4` | `0x80080310 CALL 0x800805F4` | 0 / `0x08` | — | — | — |
| `0x800800D8` | `0x80080312 CALL 0x8008061A` | 0 / `0x08` | — | — | — |

`[code]` `0x800804F0` uses `LDUH @(record,0x0C),R3` + `STH R3,@(obj,0x08)`;
`0x80080516` uses `LD @(record,0x0C),R3` + `ST R3,@(obj,0x008)`; both store
`ST R2,@(obj,0x00C)` (back-pointer to the record). `[unknown]` The µITRON object
**type names** of the two populated tables (the `realos-systemcalls.properties`
names are `[doc claim]`/`[guess]` in `6-d5100-hints.md`); settle with a REALOS
configuration-structure manual or a kernel run plus a classified `sys_*-handler`
trace. `[code]` No `CALL`/`JMP`/`LDI:32` constant in the kernel-code copy or the
`0xE0`-byte kernel tables equals `0xE0000`, `0x8008C200`, `0x40AAA`, `0x40554`,
`0x64000000`, `0x50000119`, `0x5000010C` or `0xDFFFC`; the 9 absolute-address
`ST*` sites in `kernel-struct.asm` are all to `0x80095520`–`0x8009577C` RAM
(`0x800802FA`, `0x80080320`, `0x80080336`, `0x800803B4`, `0x8008067E`,
`0x80080694`, `0x80080922`, `0x8008098E`, `0x80080C5C`). **No static flash write
found (computed call not excluded).**

**Camera requirement / risk (§1).** `[unknown]` For the camera, the kernel's INT#24
device and the phase word `0x8009577C` must behave as in the model; not measured.
Risk from the run itself: none. Risk on camera: reaching `0x800813D0` is upstream
of the documented card task, whose chain has **erase-without-confirmation** and the
documented **power-loss window**; an `L830????.BIN` on a card carries the
documented **L830 / bricking** and **data loss** risk. These are the already
documented risks, not consequences proved by this run.

---

## 2. NEW: full pre-decision setup run, with every write logged `[emulator]`

`[emulator]` Mode `setup`: run real resident bytes from `0xE0000`, stop-before
`0xE026A` (the reset decision), with a `MemoryActivityListener`. `STOP_BEFORE
0x000E026A`, **176 executed instructions / 176 distinct PCs**, **57 writes
logged**, `erase/write routine entry EXECUTED: false`. Final state:
`R0=0x50000302`, `SP=SSP=0x80095B80`, `RP=0x9D380020`, `TBR=0x8008C200`,
`ILM=0x10`, `S=0`, `I=0`. `[code]` `0xE000A STILM #0x10`, `0xE000C LDI:32
#0x80095B80,R15`, `0xE0012 LDI:32 #0x8008C200,R0`, `0xE0018 MOV R0,TBR`.

`[emulator]` Full write log (`log-setup.txt`, `port-writes.txt`) — new is the
**verified executed order and values**, not the individual port writes (which
`RECOVERY-PIN.md` §2.2 and `3-hardware-and-magic.md` §A already census):

- `W16 0x50000000 = 0x0001` at `0xE0008` (first write of the whole sequence);
- 19 `W32` chip-select/bus config words at `0x00000600`–`0x00000694` and
  `0x000006F8=0x1C` (`0xE0022`–`0xE00DE`), e.g. `0x600=0x00040185`,
  `0x604=0x700000F5`, `0x680=0x096DEA10`, `0x694=0x02105500`;
- 5 `W8` to `0x00000481/482/488/489/48A` = `0x00/0x03/0x0F/0x0F/0x2F`
  (`0xE00E6`–`0xE0106`);
- 19 `W16` to `0x50000004`–`0x5000002C` and 7 `W16` to
  `0x50000500`–`0x5000050C` (`0xE0112`–`0xE022A`);
- **`W8 0x50000001 = 0x00` at `0xE0236`** — i.e. `BANDL #0xE,@R0` **executed**;
- 6 final `W8` (including the bit-0 clear): `0x50000001=0x00`,
  `0x50000219=0xF8`, `0x50000319=0x00`, `0x50000102=0x00`,
  `0x50000202=0xC0`, `0x50000302=0x03`.

`[emulator]` The bit-0 clear is a **self-generated input**: the first `STH`
(`0xE0008`) sets `[0x50000001]=0x01` via the big-endian halfword `0x0001`; the
synthetic seed `0x50000001=0x00` is therefore overwritten before
`0xE0232 BTSTL #0x1,@R0`. With the code's own value, Z=0, `0xE0234 BEQ 0xE0238`
is not taken, and `0xE0236 BANDL #0xE` clears bit 0. `btstl 0` / `btstl 1` debug
runs confirm `BTSTL` sets `Z = (byte & 1) == 0`, and `setup` with a separately
seeded `0x00` at `0x50000001` still executes `0xE0236` for this reason.
`[code]` `0x8810 BTSTL #0x1,@R0`, `0xE201 BEQ`, `0x80E0 BANDL #0xE,@R0`.
`[unknown]` What bit 0 of `0x50000001` physically means; settle with the SoC
register manual or a runtime read (camera read carries no flash risk, but was not
performed).

**Camera requirement / risk (§2).** `[unknown]` The 23 low-address/config writes
and the `0x50000000` halfword must have the modelled read/write behaviour on the
camera. Risk from the run: none. On camera these writes happen **before** the reset
decision and before any copy/erase/write code; they add no proven flash risk.
`[unknown]` Whether a hardware failure in this setup leaves no software path
(bricking), unproven.

---

## 3. NEW: executed proof of the resident hook `0xE0BFC` `[emulator]`

`[emulator]` Mode `hook`: run real resident bytes from `0xE0BFC`, stop-before the
ramcode callee `0x800819BA`; **10 executed instructions / 10 distinct PCs**,
`STOP_BEFORE 0x800819BA`, `RP=0x000E0C18`, `R13=0x800819BA`, `R14=0x00000440`,
`erase/write routine entry EXECUTED: false`. Write log:

```
W32 0x80095B7C = 0x9D380020 (pc 0x000E0BFC)   ST RP,@-R15
W8  0x00000448 = 0x12       (pc 0x000E0C04)   STB R0,@(R14,0x08)
W16 0x00000048 = 0x493E     (pc 0x000E0C0A)   DMOVH R13,@0x048
W16 0x0000004E = 0x001B     (pc 0x000E0C0E)   DMOVH R13,@0x04E
```

`[code]` `0xE0C10 LDI:32 #0x800819BA,R13` + `0xE0C16 CALL @R13` →
`0x800819BA` (`0x800819BE CALL 0x800819DC`, `0x800819C0 CALL 0x80081BAC`,
`0x800819CE LDI:8 #0xAD,R12` / `0x800819D2 INT #0x40` = `sys_set_tim`).
`0-parent-syscall-proof.md` and `2-function-census.md` describe this hook from
disassembly (**independent confirmation**); the run proves the **actual DMOVH
target addresses** `0x00000048` and `0x0000004E` (the `@0x048`/`@0x04E` operand
is the byte address, from `DMOVH` = `store16(imm*2, R13)` with `imm=0x24`/`0x27`).

`[code]` For contrast, INT#24's handler `0x80087D68` writes `0x001A` to the same
`0x4E` (`0x80087D72 LDI:8 #0x1A,R13`, `0x80087D74 DMOVH R13,@0x04E`) before
`0x80087D7C CALL @R12 ; 0x80080640` (64-bit clock increment at `0x80095630`) and
`0x80087D86 EORB R1,@R0 ; 0x50000100` (toggles bit 0). `[emulator]` This run did
not execute that handler (no external interrupts modelled); `[unknown]` whether
the toggle is a watchdog kick, an LED line or something else (already `[unknown]`
for `0x5000010C`; no new claim).

**Camera requirement / risk (§3).** `[unknown]` `0x448`, `0x48`, `0x4E` must be
the same register addresses on the SoC; the callee `0x800819BA` must return.
Risk: none from the run; no erase/write entry reached. `[unknown]` Whether
`0xE0BFC` is reachable by any path other than `0x80080328` (computed calls not
excluded); settle with a static call-graph census of `0xE0BFC` plus a
kernel-capable emulator run — no alternative entry into the loader is proven.

---

## 4. NEW: the real kernel wrapper at `0x800800EE` (function code `0xF5`) `[emulator]` + `[code]`

`[code]` `0x800800E0`–`0x800800EA` are six `RET` opcodes (`0x9720`); then
`0x800800EC CALL @R13`, `0x800800EE LDI:8 #0xF5,R12`, `0x800800F0 EXTSB R12`,
`0x800800F2 INT #0x40`, `0x800800F4 LDI:32 #0x80087DA2,R13`,
`0x800800FA JMP @R13`. `[code]` `0xF5` is **not** one of the 58 named
µITRON function codes in `realos-systemcalls.properties`; the table entry for
`fc=-11` is `0x0000` at `0x80080246`, so the dispatcher resolves it to the
`E_NOSPT` stub `0x8008025C` (`RET:D` + delay slot `LDI:8 #0xEF,R12`).
`[code] ErrorCode.java`: `E_NOSPT` FR value = `0xffffffef`.

`[emulator]` Mode `wrapper`: run from the **real wrapper** `0x800800EE` (no
synthetic INT), `STOP_BEFORE 0x8008025C` after **37 executed instructions**;
`R12=0x8008025C`, `R13=0x8008025C`, `RP=0x800802B0`, `ILM=0x1E`. Then
`continueRun` (registers preserved, stop-before `0x80087DA2` default loop) gave
`STOP_BEFORE 0x80087DA2` with **`R12=0xFFFFFFEF`** (`E_NOSPT`): the real
`0x800802BA EXTSB R12` in the dispatcher epilogue produced the µITRON error,
`0x800802DE RETI` returned to `0x800800F4`, and `0x800800FA JMP @R13` entered the
endless toggle loop. `erase/write routine entry EXECUTED: false` in both phases.
`0-parent-syscall-proof.md` proved an unsupported syscall with a **synthetic**
`INT` and `R12=0x90`; this run uses the loader's own wrapper bytes and its own
post-`RETI` path.

`[code]` Census of the 74 `CALL` / 2 `JMP` sites and the 286 `ST*` sites in
`kernel-struct.asm`: the only `INT` is `0x800800F2`; the only `JMP` targets are
`0x80087DA2` and `0x800800F4`; no `CALL`/`JMP` target is a flash routine.
`[code]` No `TEST`, `SERVICE`, `DIAG`, `DEBUG`, `FACTORY`, `MODE`, `UPDATE`,
`FIRMWARE` or `RECOVERY` ASCII string occurs in `resident.bin`, `ramcode.bin` or
`ramdata.bin` (case-insensitive byte census); no third filename pattern, no new
device name (`ATAM`, `A:\`, `R830????.BIN`, `L830????.BIN` are the documented
ones). `3-hardware-and-magic.md` §(D) reaches the same negative (**independent
confirmation**).

**Camera requirement / risk (§4).** `[unknown]` Whether `0x800800EE` is ever
entered on the camera (no static reference found; computed call not excluded);
settle with a kernel-capable emulator watchpoint or a runtime PC trace. Risk: none
proven — the executed path ends in the documented endless loop, with no
erase/write. `[unknown]` A hang in that loop is a state with no proven software
path back (bricking); not claimed as a recovery mechanism.

---

## 5. Independent confirmations (NOT new findings; recorded for completeness)

`[emulator]` `copy` mode: real `resident.bin` at `0xE0000`, destinations pre-filled
with `0x5A5A5A5A`, run from `0xE0AEA`, stop-before `0xE0BEC`: **45,424 executed
instructions / 84 distinct PCs**, `STOP_BEFORE 0x000E0BEC`, no erase/write. All
seven destinations verified **EXACT MATCH** byte-for-byte against their sources
(`0xE0C1C`→`0x80200000` `0x38`; zero fill `0x80200038` `0x520`;
`0xE254C`→`0x800813D0` `0xA908`; `0xE2024`→`0x8008BCD8` `0x528`;
`0xE0C54`→`0x80080000` `0xE0`; `0xE0D34`→`0x800800E0` `0x12F0`;
`0xFFC00`→`0x8008C200` `0x400`); `[0x8008C200]=0x800800F4`,
`[0x8008C5FC]=0x000E0000`, INT#0x40 vector `[0x8008C4FC]=0x80080264`.
`1-byte-accounting.md`'s `CopyBlockProof` (45,471 ticks) already proved this;
different counters, same result.

`[emulator]` `syscall` mode with a synthetic `0x1F40` at `0x9D380000` and real
vector table + real kernel bytes: 35 executed instructions each, `R13=0x8008025C`,
`RP=0x800802B0`, `ILM=0x1E`, `STOP_BEFORE` the resolved handler, for
`0xAB→0x80080A08`, `0xE9→0x80080BDC`, `0xD2→0x80081104`,
`0xF0→0x80081394`, `0xF4→0x8008025C`, `0xF5→0x8008025C`,
`0x56→0x800811E4`. Matches `0-parent-syscall-proof.md` (independent
confirmation). Stub difference: my harness seeds `R12` directly and copies all
seven loader blocks via `loadCopiedState()`; the parent loaded three blocks and
used `SP=0x9D390000`.

---

## 6. (e) New findings → camera requirement and risk

| # | new finding (tag) | exact addresses | what must be true on camera | risk |
|---|---|---|---|---|
| 1 | kernel start executed; computed `CALL @R12` reached; 4 TCBs, autostart context, object tables (`[emulator]`) | `0x800802EE`, `0x80080328`→`0xE0BFC`, TCBs `0x8009565C/88/B4/E0`, context `0x80202508` | `[unknown]` INT#24 timer device and phase word `0x8009577C` behave as in plain RAM; camera behaviour not measured | no risk from the run; upstream of documented **erase-without-confirmation** / **power-loss window** / **L830** / **bricking** / **data loss** |
| 2 | full setup block executed, 57 writes logged, bit-0 self-clear (`[emulator]`/`[code]`) | `0xE0000`–`0xE026A`, `0xE0008`, `0xE0232`–`0xE0236` | `[unknown]` low-address/config registers respond as plain RAM | none proven before the decision; `[unknown]` hang → bricking |
| 3 | resident hook executed, `DMOVH` addresses proven (`[emulator]`) | `0xE0BFC`–`0xE0C1A`, `0x448`, `0x48`, `0x4E` | `[unknown]` same register map; callee `0x800819BA` returns | none; no erase/write reached; `[unknown]` other callers |
| 4 | real wrapper `0xF5` → `E_NOSPT` → default loop (`[code]`+`[emulator]`) | `0x800800EE`–`0x800800FA`, `0x80080246`, `0x8008025C`, `0x800802BA`, `0x80087DA2` | `[unknown]` whether the wrapper is ever entered | none proven; `[unknown]` endless-loop state |
| 5 | no static flash write / no `TEST`/`SERVICE` string / no new filename (`[code]` negative) | kernel `0x80080000`–`0x800813D0`; all three loader binaries | computed calls not excluded | `[unknown]` computed-call paths; no claim of absence |

---

## 7. (f) New proven facts table

| fact | tag | proof |
|---|---|---|
| Kernel start reaches `0x80080328 CALL @R12` with `R12=0xE0BFC`, `[0x8009577C]=1`, 5745 instructions / 248 distinct PCs | `[emulator]` | `log-kernelstart.txt` |
| After the 12 init calls: 4 TCBs with priorities 3/2/1/0x21, states 0/0x10/0x10/0, bitmap `0x20000000`, time `0` | `[emulator]` | `log-kernelstart.txt` TCB dump |
| `0x80202508` is initialised by the kernel with PC `0x800813D0`, PS `0x001F0030`, RP `0x800800F4`; `0x80202908`/`0x80202D08` stay zero | `[emulator]` | `log-kernelstart.txt` stack dump |
| Nine of the 12 init calls consume, in order, `0x80080000`, `0x8008000C`, `0x80080080`, `0x800800A4`, `0x800800C8`, `0x800800CC`, `0x800800D0`, `0x800800D4`, `0x800800D8`; two tables have 2 records of `0x10`, five have 0 | `[emulator]`+`[code]` | `log-kernelstart.txt` object dump; `0x800802FC`–`0x80080312` |
| Setup `0xE0000`–`0xE026A` = 176 executed instructions, 57 writes, `SP=0x80095B80`, `TBR=0x8008C200`, `ILM=0x10` | `[emulator]` | `log-setup.txt` |
| `[0x50000001]` is set to `0x01` by the first `STH` at `0xE0008`, then bit 0 cleared by `0xE0236 BANDL #0xE` | `[emulator]`+`[code]` | `log-setup.txt` PRE trace, `btstl` debug mode |
| `0xE0BFC` writes `0x12`→`0x448`, `0x493E`→`0x48`, `0x001B`→`0x4E` and stops before `0x800819BA` in 10 instructions | `[emulator]` | `log-hook.txt` |
| Real wrapper `0x800800EE` (fc `0xF5`) resolves to `0x8008025C` and returns `R12=0xFFFFFFEF` (`E_NOSPT`) before `0x80087DA2` | `[code]`+`[emulator]` | `log-wrapper.txt`; `ErrorCode.java` |
| All 9 absolute `ST*` sites in kernel code target `0x80095520`–`0x8009577C` RAM; no `0x40AAA`/`0x40554`/`0x64000000`/`0x500001xx`/`0xDFFFC` constant in kernel code or tables | `[code]` | census of `kernel-struct.asm` (74 CALL, 2 JMP, 286 ST*, 143 LDI:32) |
| No `TEST`/`SERVICE`/`DIAG`/`DEBUG`/`FACTORY` string and no third `.BIN` pattern in the three loader binaries | `[code]` | byte census (independent confirmation of `3-hardware-and-magic.md` §D) |
| Seven copy destinations exact; INT#0x40 vector `0x80080264`; dispatcher resolves 7 tested fc values | `[emulator]` | `log-copy.txt`, `log-syscall-*.txt` (independent confirmations) |

## 8. (f) Unknown + settling trace

| unknown | what would settle it | flash risk |
|---|---|---|
| Whether INT#24 fires and the kernel actually dispatches the `0x800813D0` context on camera | `[camera]` a real recovery-boot trace (ask first); `[emulator]` kernel-capable run with a modelled INT#24 device + `RETI` watchpoints | yes: a real recovery boot can reach the documented erase path — **not performed** |
| µITRON object **type names** of the two populated `0x10`-record tables | REALOS configuration manual; `[emulator]` kernel run plus a classified trace through the 25 syscall handlers | none from a read/emulator run |
| Physical meaning of `0x50000001` bit 0, `0x448`, `0x48`, `0x4E`, `0x50000000=0x0001`, `0x0046F`, `0x8009577C` phase 0→1→2 | `[camera]` USB read of those low/I-O addresses with main running (confirm the read command accepts I/O addresses first); SoC register manual | none from reading; side effects of reading not checked |
| Whether `0xE0BFC` has callers other than `0x80080328` | `[code]` static call-graph census of `0xE0BFC`; `[emulator]` kernel-capable run with `CALL @Rn` watchpoints | none from static/emulator |
| Whether `0x800800EE` (wrapper `0xF5`) is ever entered | `[emulator]` kernel-capable run with PC watchpoint; `[camera]` runtime PC trace | none from emulator; camera trace may enter loader (flash risk) |
| Whether computed calls inside the 25 syscall handlers reach flash routines or the jump-to-main trampoline | `[emulator]` full kernel-capable run with watchpoints on `CALL @Rn`/`JMP @Rn`; `[code]` control-flow reconstruction of the 25 handlers | none from emulator |
| Whether the 6 poll loops at `0xE0414`/`0xE05E4`/`0xE0684`/`0xE0718`/`0xE077C`/`0xE0860` complete on camera (they wait for bit 15 `0x8000` of `0x4007x018`/`0x4017x018`) | `[camera]` runtime register reads; `[emulator]` D3200 peripheral model | camera reads: no flash risk from reading; a hang is `[unknown]` |
| Whether any of this constitutes an alternative entry into the loader | `[emulator]` kernel/DMA-capable emulator with a D3200 port/reset model; `[camera]` observation (ask first) | camera test carries flash risk; **not performed** |

## 9. (f) Tagged summary (≤300 words)

`[emulator]` Four new runs on **real stock bytes under synthetic state**: the full
reset setup `0xE0000`–`0xE026A` (176 instructions, 57 writes logged,
`SP=0x80095B80`, `TBR=0x8008C200`, `ILM=0x10`); the resident hook `0xE0BFC`
(10 instructions; `0x12`→`0x448`, `0x493E`→`0x48`, `0x001B`→`0x4E`; stopped
before `0x800819BA`); kernel start `0x800802EE` (5745 instructions, 248 distinct
PCs, reached `0x80080328 CALL @R12` with `R12=0xE0BFC`, phase word 1); and the
real wrapper `0x800800EE` (fc `0xF5` → `0x8008025C` → `R12=0xFFFFFFEF`/`E_NOSPT`
→ `RETI` → `0x80087DA2`). `erase/write routine entry EXECUTED: false` in all.
`[emulator]` The kernel-start run settles an open question: after the 12 init
calls, `0x80202508` holds a context with PC `0x800813D0`, PS `0x001F0030`,
RP `0x800800F4`; `0x80202908`/`0x80202D08` remain zero. It also gives the runtime
TCB state: priorities 3/2/1/0x21, states 0/0x10/0x10/0, ready bitmap
`0x20000000`, and the nine table consumptions. `[code]` In the
kernel-code copy and kernel tables: no static flash write and no
`0xE0000`/`0x8008C200`/`0x40AAA`/`0x64000000` constant; all 9 absolute kernel
`ST*` sites are RAM. `[code]` In the three loader binaries: no TEST/SERVICE
string, no third filename (independent confirmation). `[code]`+`[emulator]` Independent confirmations:
seven copy destinations exact, INT#0x40 vector `0x80080264`, dispatcher resolves
7 tested function codes. `[unknown]` Camera behaviour of INT#24, the phase word,
`0x50000001` bit 0, `0x448`/`0x48`/`0x4E`, other callers of `0xE0BFC`, computed
call paths, and any alternative loader entry — each with a settling trace above.
**No recovery procedure is recommended; no claim of recovery is made.**
**`[emulator]` results are facts about stock bytes under synthetic state, NOT
camera behaviour.**

# Recovery hook — step 1 design, on paper and emulator only (2026-12-27)

Implements step 1 of `docs/RECOVERY-HOOK-PLAN.md` for Claude Code. Nothing was
built, flashed, or written to a card. Strict rule: DO NOT GUESS AND DO NOT
ASSUME; prove by disassembly (`[code]`) or emulator (`[emulator]`), otherwise
`[unknown]` plus what would settle it. `[camera]` = quoted camera observation,
`[doc claim]` = quoted project note. Computed calls are not proof of absence.
No firmware file build, no SD card writes, no flash, no USB, no commit/push.

Harnesses/logs only in
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\parent-hook\`
(`RecoveryHookProof.java`, `HookCardChainProof.java`, `hook.bin`, `hook.asm`,
`hook.dfr.txt`) and the six-agent study harnesses listed in
`docs/LOADER-FULL-TRACE.md` §9. New repo file: only this document.

---

## 0. The plan, restated precisely

`[doc claim]` `docs/RECOVERY-HOOK-PLAN.md`: add a few instructions at the very
start of the main program so that holding movie record at power-on jumps into the
resident loader, which can flash `R8300000.BIN` from the card. Movie record
drives bit 7 of `0x50000119` `[camera, running camera only]`. Step 1 = design +
emulator proof, no camera. Step 2 (flash only the addition) is dangerous and
requires the owner's explicit acceptance; **it is not performed here**. Plan's
"Not covered": a wrong addition is not rescued; a later bug that breaks the
addition or runs before it is not rescued; a stock update removes the addition.
Plan's "Standing rule for later code": new code runs only on a user action, never
at power-on, in the menu, card handling or the updater — the addition itself is
the one exception.

`[code]` Relevant stock path: reset word `0xFFFFC = 0x000E0000`; resident setup
`0xE0000`–`0xE0268`; decision `0xE026A`–`0xE029E` (bit 2 of `0x50000119`,
then `[0xDFFFC]`); on bit2=1 and `[0xDFFFC]=0x00040000`, `0xE029E JMP @R1` →
`0x40000` (main start). On bit2=0 (or blank vector), `0xE028C BEQ 0xE02A0` →
`0xE02A0` (resident "stay" path). `[0xDFFFC]` is also the INT#0 word of main's
vector table `0xDFC00` (set as TBR at `0x40060`–`0x40066`).

---

## 1. Answers to each "Open for step 1" item

### 1.1 Whether a jump from the main program into the loader works, which entry, and what CPU/port state it expects

**Entry chosen:** `[code]` `0xE02A0` — the resident "stay in control" path,
reached in stock by `0xE028C BEQ 0xE02A0`. `[code]` It runs 607 instructions of
post-gate hardware setup (`0xE02A0`–`0xE0AEA`), then the copy blocks
`0xE0AEA`–`0xE0BFA`, then `0xE0BFA JMP @R0` → `0x800802EE` kernel startup.

**Why not other entries** `[code]`:
- `0xE0000` (resident reset entry) re-runs the gate `0xE028C`, which sees bit 2
  = 1 (movie record does not clear bit 2) and jumps back to `[0xDFFFC]` = hook →
  infinite loop. `[emulator]` Confirmed by the four reset cases in
  `docs/RECOVERY-DEEP.md` §1.1.
- `0xE029E JMP @R1` (with R1 preloaded) or `0xE0294` (with R1=0xFFFFFFFF) would
  bypass the gate but skip all of `0xE0000`–`0xE0292` setup (stack/TBR/chip
  selects/port config), so the state would be wrong. `[code]` See §1.1 state list.
- `0x800802EE` / `0x800813D0` / `0x8008146A` (kernel/task entries) cannot be
  entered before the copy blocks have populated `0x80080000`–`0x8008C5FF`;
  `[emulator]` `CopyBlockProof` proves those copies are done by `0xE02A0`'s
  chain.

**State at hook entry** (i.e. when `[0xDFFFC]` redirects to the hook) `[code]`+
`[emulator]`: the resident setup has already executed on this power-on:
`SP = 0x80095B80` (`0xE000C`), `TBR = 0x8008C200` (`0xE0012`–`0xE0018`),
`STILM #0x10` (`0xE000A`), chip-select registers `0x600`–`0x6F8`, port
registers `0x50000004`–`0x50000028` and `0x50000500`–`0x5000050C`,
`0x50000219 = 0xF8` (`0xE0238`–`0xE0240`), `0x50000319 = 0`, `0x50000102 = 0`
(`0xE024C`–`0xE0254`), `0x50000202 = 0xC0`, `0x50000302 = 0x03`. The decision
block then writes `0x80` to `0x50000102` (`0xE027E`) because bit 2 = 1.
`[emulator]` Stock-normal registers at `0x40000`: `R0=FFFFFFFF R1=00040000
R2=0 R12=0 R14=0 R15=80095B80 RP=9D380020 TBR=8008C200 SSP=80095B80`.
`[code]` So `0xE02A0` expects exactly "state after `0xE0000`–`0xE028C`", which
our hook has by construction — it is reached from that same path.

`[emulator]` Full-chain proof of the jump (harness `RecoveryHookProof`, mode
`HOOK button-low`): real resident bytes from `0xE0000`, port = `0x24`,
`[0xDFFFC] = 0xD5C00`; milestones `0xE026A` (313), `0xE028C` (330),
`0xE029E` (339), hook `0xD5C00` (340), **`0xE02A0` (360)**, `0xE0AEA` (1422),
`0xE0BFA` (46894), `0x800802EE` (46897), `0x800803A6` (53199); ramcode copy
byte-equal to `0xE254C` and vector/INT#0 word OK. 12 hardware-status poll
registers seeded `0x8000` (§3). `[emulator]` Injected synthetic INT#24 timer
tick at the idle loop `0x800803D8` returned to the idle loop (ISR
`0x80087D68` → `UpdateClock_ms` `0x80080640` → `RETI`); no task switch.

`[code]`+`[emulator]` Continuing to the card task: kernel task table
`0x80080020 = 0x800813D0` (autorun task, `[emulator]` agent E dumped its
initialized stack `0x80202508` with PC `0x800813D0`, PS `0x001F0030`);
`HookCardChainProof` proves `0x800813D0` → `0x800813E6 CALL 0x8008146A` →
`0x8008146A` (card task) in 58 ticks with three stated stubs. Together with
agent A's `AgentA_RecoveryDecisions` (card task `0x8008146A` → 704 instructions
→ `STOP_BEFORE 0x80081C04`, first erase call), this proves the loader card task
is reached and stops before any erase.

`[emulator]` **The scheduler gap is closed** by `docs/loader-full-trace-study/
7-scheduler-gap.md` (`parent-hook/SchedulerGapProof.java`): with ONE synthetic
dispatch interrupt (`FrInterruptController.processInterrupt(63, ...)`, whose
vector word `0x8008C500 = 0x80080820` is the REAL copied kernel dispatcher)
injected at the idle loop once `StartTaskScheduling` has run, the real kernel
code performs the switch: `0x8008090E SRCH1` on bitmap `[0x80095524]`,
`0x80080916` next TCB `0x8009565C`, `0x80080954 ST R15,@(R14,0x18)` (save idle
SP), `0x80080966 LD @(R14,0x18),R15` (restore autorun SP), `0x8008098E ST
R13,@R12` (pCurrentTCB), `0x800809A4 RETI` → autorun `0x800813D0` at tick
53376 → card task `0x8008146A` at 54418; with agent A's 13 stubs it stops at
`STOP_BEFORE_FIRST_ERASE 0x80081C04`. `[code]` The dispatch-request source is
`0x80080E80 DMOVB R13,@0x44` in `0x80080E56`. `[unknown]` The **hardware
mapping** of `DMOVB @0x44` to an interrupt number and the exact moment real
hardware fires it; settle with the SoC interrupt-controller manual or a camera
test (flash risk; not performed). Control runs: no injection → stuck idle;
INT#24 → returns to idle; injecting during kernel init → unmapped PC
`0x1F0000`.

**Deviations from a genuine bit2-low reset** `[code]`: our path has
`0x50000102 = 0x80` (bit2=1 copy at `0xE027E`) instead of `0x00`; `[unknown]`
what bit 7 of `0x50000102` drives (`docs/RECOVERY-PIN.md` §3: four writers, no
readers). Our hook also executes 44 bytes of extra instructions and reads/writes
`0x50000219` (see §2/§3). Nothing in the loader code reads `0x50000102`
(`[code]`, computed call not excluded).

### 1.2 Whether movie record can be read that early (port direction at reset)

`[camera]` Quoted fact only: movie record drives bit 7 of `0x50000119`
(`0xA4` ↔ `0x24`) on a **running** camera; bit 2 never seen cleared; the
2026-12-27 third pass found no control that clears bit 2. `[unknown]` Whether
the movie-record signal is electrically valid at power-on (pull-ups, switch
matrix, settling); what would settle it: a camera test (not step 1).

`[code]` At hook entry the direction register `0x50000219` = `0xF8`
(`0xE0238`–`0xE0240`). In the D5100-specific emulator model `FrIoPort.java`
(1=output/0=input; `ExpeedPinIoListener` is "D5100 specific", 14 ports, index
`0x19` unmodelled), `0xF8` makes bit 7 an **output** and `0x79` (main's value at
`0x4086C`–`0x40874`) makes bit 7 an **input**. `[unknown]` Whether the D3200
port uses the same direction semantics, and what reading an output-configured
bit 7 returns (latch vs pin); settle with the SoC manual or a camera USB read.

**Design mitigation** `[code]`: the hook writes `0x79` to `0x50000219` (main's
own value), reads bit 7 of `0x50000119` with `LDUB`/`AND #0x80`, then **restores
`0xF8`** before either branch. `[code]` Only references to `0x50000219` in the
whole main disassembly are `0x4086C` and `0x40874` (plus `0x50000319` at
`0x40876`–`0x4087E`); no code reads it before then. `[emulator]` With the
restore, the hardware/RAM snapshot at `0x40000` is **byte-identical to stock**
(0 differing bytes across the 8 ranges in §3), so a normal power-on sees the
same direction value and the same `STB 0x00,@0x50000119` at `0x4086A` as stock.

`[unknown]` Hardware effect of the brief `0x79` window: `0x79` also changes bit
0 from input to output and bit 7 from output to input; pin contention or latch
effects are unmodelled. Settle with the SoC port manual or a camera test.

### 1.3 Where the instructions can go, and how the start is redirected

`[code]` Candidate free space: an all-`0xFF` run in the decoded block1 image at
file offsets `0x94A38`–`0x9FBEF` (mem `0xD4A38`–`0xDFBEF`, size `0xB1B8`),
inside flash `0x40000`–`0xDFFFF` (written by the normal updater and by R830).
`[code]` Census of every 32-bit big-endian word anywhere in the decoded image
found 187 words pointing into that run; the **chosen 44-byte range**
`0xD5C00`–`0xD5C2B` (file `0x95C00`–`0x95C2B`) lies in the sub-range
`0xD5B78`–`0xD6032` with no word references within ±32 bytes. `[code]` No
`LDI:32 #0x000D....` constant in `d3200-b1-full.asm` points into the run; no
`Dfr` disassembly section header covers it. `[unknown]` Whether computed
references, runtime-written data or reserved calibration/settings use that area
(no static reference found; computed call not excluded); what would settle it:
control-flow reconstruction of all 187 references, or a camera/runtime read.

`[code]` **Redirect by value only:** change `[0xDFFFC]` (mem `0xDFFFC`, file
`0x9FFFC`) from `00 04 00 00` to `00 0D 5C 00`. `[code]` Proven consumers:
resident `0xE028E LDI:20 #0xDFFFC,R0`, `0xE0292 LD @R0,R1`, `0xE029E JMP @R1`;
loader `0x80081948`–`0x8008194C` reads it for the jump-to-main trampoline; and
it is the INT#0 word of main's vector table at `0xDFC00` (TBR set at
`0x40060`–`0x40066`). `[code]` No `INT #0` instruction exists in main,
resident or ramcode (computed calls not excluded); `[unknown]` whether hardware
INT#0 can occur — settle with the SoC manual / interrupt-capable emulator.
`[code]` Changing the vector also means `0x80081944` jumps to the hook after the
loader finds no R830/L830 file (see §4 risk 11).

`[code]` Alternative rejected: overwriting the first instructions at `0x40000`
with a jump to the hook. That changes boot-start opcodes (outside the values-only
convention), has no free space at `0x40000`, and would leave the stock start
bytes unavailable for the normal branch — strictly higher risk. `[code]` Also
rejected: copying hook code into `0xE0000`–`0xFFFFF` (resident flash) or into
decoded-image offsets `0xA0000`–`0xBFFFF` (the "read but not written" hole) —
neither is written by the normal updater/R830.

### 1.4 What the added code does on every other power-on (must be identical to stock)

`[code]` On bit7=1 (button not held), the hook: sets `0x50000219=0x79`, reads
`0x50000119`, `AND #0x80` → Z=0, restores `0x50000219=0xF8`, falls through to
`LDI:32 #0x40000,R1; JMP @R1` → stock `0x40000`. No menu, card, updater or
flash path is involved; no `INT`/`CALL` to any loader routine on this path.

`[emulator]` Proof (§3): stock vs hooked normal power-on from `0xE0000` —
identical PC trace from `0x40000` for 200 ticks (to `0x40192`), identical
hardware/RAM snapshot at `0x40000` and at +200 ticks (0 differing bytes),
identical registers except `R0` (`FFFFFFFF` vs `00000080`), `R2` (`0` vs
`50000219`) and flags. `[code]` `R0` is overwritten by the first stock
instruction `0x40000 LDI:32 #0x50000000,R0`; `[code]` there are **0 `R2`
references** in `0x40000`–`0x40880`; `[code]` flags are set by
`0x40284 BTSTL #0x1,@R0` before the first conditional branch `0x40286 BEQ`.
`[unknown]` Behaviour beyond 0x4040A: both emulator runs stop at a hardware
poll there (synthetic RAM); settle with a D3200 peripheral model or camera test.

---

## 2. Exact bytes proposed (paper only — no firmware file built)

### 2.1 Hook code at `0xD5C00` (decoded-image file offset `0x95C00`)

`[code]` 44 bytes, verified by disassembling the exact bytes with `Dfr` at
`0xD5C00` (`parent-hook/hook.asm`):

```
000D5C00  9F82 5000 0219 LDI:32  #0x50000219,R2
000D5C06  C791           LDI:8   #0x79,R1
000D5C08  1621           STB     R1,@R2          ; 0x50000219 (bit7 input)
000D5C0A  9F80 5000 0119 LDI:32  #0x50000119,R0
000D5C10  0600           LDUB    @R0,R0          ; 0x50000119
000D5C12  C801           LDI:8   #0x80,R1
000D5C14  8210           AND     R1,R0          ; Z=1 iff bit7 clear (held)
000D5C16  CF81           LDI:8   #0xF8,R1
000D5C18  1621           STB     R1,@R2          ; restore 0x50000219=0xF8
000D5C1A  E204           BEQ     0x000D5C24     ; held -> loader path
000D5C1C  9F81 0004 0000 LDI:32  #0x00040000,R1
000D5C22  9701           JMP     @R1            ; -> stock main 0x40000
000D5C24  9F81 000E 02A0 LDI:32  #0x000E02A0,R1
000D5C2A  9701           JMP     @R1            ; -> resident loader 0xE02A0
```

Full byte string (`[code]`, big-endian halfwords as written):

```
9F82 5000 0219 C791 1621 9F80 5000 0119 0600 C801 8210
CF81 1621 E204 9F81 0004 0000 9701 9F81 000E 02A0 9701
```

`[code]` `AND R1,R0` destination is the second operand (`FrInstructionSet.java:801-812`),
so `R0 = port & 0x80`; `LDI:8`/`STB` do not change NZVC, so Z from the `AND`
survives to `0xD5C1A BEQ`. `[code]` `BEQ` displacement: from `0xD5C1A`,
`pc+2 = 0xD5C1C`, target `0xD5C24` → +8 = 2×4 → `E204` ✓ (Dfr confirms).
`[code]` `JMP @Ri` = `0x9700 | i`; `LDI:32 #imm,Ri` = `0x9F80|i` + imm32 BE;
`STB R1,@R2` = `1621`; `LDUB @R0,R0` = `0600`; `AND R1,R0` = `8210`.

### 2.2 Start redirection and CRC

| item | file offset | stock bytes | proposed bytes | `[code]` evidence |
|---|---|---|---|---|
| `[0xDFFFC]` vector | `0x9FFFC` | `00 04 00 00` | `00 0D 5C 00` | `0xE0292 LD @R0,R1`; `0xE029E JMP @R1`; `0x80081948`–`0x8008194C` |
| hook code | `0x95C00`–`0x95C2B` | 44 × `FF` | bytes in §2.1 | in block1 `b830104a.bin`, whose first `0xA0000` bytes are written to flash `0x40000`–`0xDFFFF` by the updater and by R830 |
| block1 CRC (computed on paper) | last 2 bytes of the R830 image / official container `0xD40070` | `AD 8B` | `90 CD` | `tools/verify-image.py` `crc16` = CRC-16/CCITT init 0, poly `0x1021`, MSB-first, over decoded image minus last 2 bytes; parent verified stock = `0xAD8B` |

`[code]` Total changed bytes in the decoded image = **46** (44 hook + 2 vector
bytes; the other 2 vector bytes already match). `[code]` CRC recomputed with the
same algorithm over the modified 13,107,198-byte decoded image → `0x90CD`.
`[code]` This is a **value-only** redirection (Class A ROM data): the hook itself
is new instructions, which `docs/RECOVERY-HOOK-PLAN.md` explicitly makes the
one exception to the standing rule and requires the owner's acceptance for step
2. `[code]` The boot block, header, block0 and block1 CRC are not "loosened":
recomputing the CRC is the normal build step (`docs/SAFETY-HEADROOM-AUDIT.md`
notes `correctCrcs` recomputes both CRCs legitimately).

`[doc claim]` No firmware file was built; `firmware/recovery/stock-1.04-main-program.bin`
in the repo is an agent-created derived stock image (`docs/RECOVERY-DEEP.md` §5.4),
not this proposal. `[code]` A step-2 build would still have to pass the project's
`docs/TESTING.md` checks (size 13,893,762; boot+header bytes changed 0; block0
bytes changed 0; block CRCs valid; round-trip; 0 unexpected bytes), and would be
a **firmware build**, which step 1 forbids.

---

## 3. Emulator proofs (normal power-on identical; button-low reaches card task)

**Harness** `[emulator]` `parent-hook/RecoveryHookProof.java`:
`DebuggableMemory(false)` = plain RAM; 64 KB-aligned pages mapped at
`0x00000000` (1 MB), `0x40000000` (2 MB), `0x50000000`, `0x64000000`,
`0x68000000`, `0x80000000` (1 MB), `0x80200000`, `0x80800000` (1 MB),
`0x9D380000` (0x20000). Loaded: real `resident.bin` at `0xE0000`, real decoded
image first 0x10000 bytes at `0x40000`, the 44 proposed hook bytes at `0xD5C00`
(hooked modes only), vector word at `0xDFFFC`; seeded port `0x50000119`,
`0x50000219=0xF8`, `0x50000102=0`, plus the **12 hardware-status poll registers**
`0x40071018`, `0x40171018`, `0x40072018`, `0x40172018`, `0x40073018`,
`0x40173018`, `0x40076018`, `0x40176018`, `0x40077018`, `0x40177018`,
`0x40078018`, `0x40178018` with halfword `0x8000` (the resident post-gate
setup polls `LDUH; AND #0x8000; BEQ back`; without the seed the emulator stalls
at `0xE041A`). CPU: `SP=SSP=0x80095B80`, `RP=STOP=0x9D380020`,
`TBR=0x000FFC00` (reset default), `PC=0xE0000`. `FrCPUState`, `Platform`,
`MasterClock`, `FrEmulator`, `FrInterruptController` from the project's emulator.
No kernel implementation, no tasks, no DMA, no external interrupts, no I/O-port
model, no real flash/SD, no camera. A synthetic INT#24 was injected once in the
button-low run at idle `0x800803D8` (documented above); it did not schedule.

| run | port | `[0xDFFFC]` | result |
|---|---|---|---|
| STOCK normal | `0xA4` | `0x40000` | reached `0x40000` at tick 340 |
| HOOK normal | `0xA4` | `0xD5C00` | hook `0xD5C00` at 340, `0x40000` at 359 (19 extra ticks) |
| STOCK normal +200 ticks | `0xA4` | `0x40000` | `0x40192`, snapshot `85c049f3` |
| HOOK normal +200 ticks | `0xA4` | `0xD5C00` | `0x40192`, snapshot `85c049f3` |
| HOOK button-low | `0x24` | `0xD5C00` | chain in §1.1 |

`[emulator]` **Identical-to-stock proof:** PC traces after `0x40000` are
identical for 200 ticks; snapshot of 8 ranges (`0x400`–`0x700`,
`0x50000000`–`0x50000320`, `0x40070000`–`0x40071200`,
`0x40170000`–`0x40171200`, `0x68000800`–`0x68000810`,
`0x80080000`–`0x800800E0`, `0x80095500`–`0x80095C00`,
`0x80200000`–`0x80200600`, `0x50000100`–`0x50000120`) is byte-identical at
`0x40000` and at +200 ticks (**0 differing bytes**). `[emulator]` Registers at
`0x40000` differ only in `R0`, `R2` and flags; `[code]` their fate is proven in
§1.4. `[unknown]` Beyond `0x4040A` (hardware poll, synthetic RAM), and any real
port behaviour: emulator has no I/O-port model.

`[emulator]` **Button-low → loader card task proof:** hook `0xD5C00` →
`0xE02A0` (360) → `0xE0AEA` (1422) → `0xE0BFA` (46894) → `0x800802EE` (46897)
→ `0x800803A6` StartTaskScheduling (53199) → idle `0x800803D8`;
ramcode copy byte-equal, vector/INT#0 word OK. `[code]` Task table
`0x80080020 = 0x800813D0`; `[emulator]` `HookCardChainProof` independently
proves `0x800813D0` → `0x8008146A` (card task) in 58 ticks with three stubs
(`0x80082882`, `0x800832D8`, INT#0x40 → RETI). `[emulator]` `SchedulerGapProof`
(study note `7-scheduler-gap.md`) now runs the SAME full chain through the
**real** kernel dispatcher with one synthetic dispatch interrupt: idle
`0x800803D8` (53239) → `0x80080820` (53240) → autorun `0x800813D0` (53376) →
card task `0x8008146A` (54418) → `STOP_BEFORE_FIRST_ERASE 0x80081C04`, with
agent A's 13 documented stubs and synthetic FAT state in phase 2.
`[emulator]` Agent A's `AgentA_RecoveryDecisions` separately proves
`0x8008146A` runs 704 instructions and stops at `STOP_BEFORE 0x80081C04`;
wrong-size R830 reaches no erase/write. `[unknown]` Only the hardware mapping
of `DMOVB @0x44` to an interrupt number (§1.1); the software-interrupt model
itself is now proven with real kernel code.

`[emulator]` All results are facts about stock bytes plus the **proposed** hook
bytes under synthetic RAM, NOT camera behaviour. No erase/write routine was
executed; no firmware file, SD card or flash was written. The end-to-end
scheduler proof (harness `parent-hook/SchedulerGapProof.java`, study note
`docs/loader-full-trace-study/7-scheduler-gap.md`) uses one synthetic
`processInterrupt(63)` at the idle loop, 12 poll seeds, and phase-2 stubs as
listed there.

---

## 4. Every way this change could brick the camera

Each item: mechanism, exact address, tag, and what would settle it. "Brick"
includes permanent loss of the loader, erase-without-confirmation, and a camera
that never boots.

1. **Wrong hook bytes / encodings / branch displacement** at `0xD5C00`–`0xD5C2B`
   (or the `E204` displacement). `[code]` On every power-on `[0xDFFFC]` jumps to
   the hook; garbage there = no boot. `[doc claim]` "A wrong addition is not
   rescued." Settled for the proposed bytes by `Dfr` disassembly + the emulator
   normal-path run; `[unknown]` for any other byte set.
2. **Wrong vector value** at `0xDFFFC`: a typo in `00 0D 5C 00` sends the stock
   path into blank flash / data. `[code]` Consumers `0xE029E JMP @R1` and
   `0x80081960 CALL 0x8008192E`. Settled by the emulator for this exact value.
3. **`[0xDFFFC]` is main's INT#0 vector word** (`0xDFC00` table, TBR set at
   `0x40060`–`0x40066`). `[code]` No `INT #0` instruction exists (computed calls
   not excluded); `[unknown]` whether hardware INT#0 can occur — settle with SoC
   manual / interrupt-capable emulator.
4. **CRC not recomputed.** `[code]` Proposed `0x90CD` vs stock `0xAD8B`
   (algorithm in `tools/verify-image.py`). `[unknown]` Whether the camera checks
   CRCs at boot (docs say the main program is never verified at boot; CRC is
   checked at update); an image with a stale CRC may be rejected at update or
   behave unexpectedly.
5. **Power loss during the step-2 flash.** `[code]` The main updater erases the
   sector containing `[0xDFFFC]` first (`0x456504`–`0x45651E` computes
   `R4=0xD0000`, `R5=0x10000`) and writes it last (`0x4565EC`–`0x4565FA` writes
   `0x40000` len `0xA0000`); 3 attempts (`0x456502`, `0x456600`). The hook at
   `0xD5C00` is in that same sector. A cut can leave a partial hook, a blank
   vector (`0xFFFFFFFF` → resident stays in control, which is recovery-friendly)
   or a vector pointing at a partial hook → no boot. `[unknown]` Flash state
   after a cut at each step; settle with a flash model or camera test (flash
   risk).
6. **Hook region is referenced data.** `[code]` 187 32-bit BE words elsewhere in
   the image point into the big blank run; our 44 bytes have none within ±32 B,
   but `[unknown]` computed/runtime references or reserved calibration/settings
   data; overwriting could corrupt unrelated features. Settle by control-flow
   reconstruction of all 187 references or a runtime read.
7. **Early port-direction writes.** `[code]` `0x50000219 = 0x79` then `0xF8`
   inside the hook. While `0x79`, bit 0 becomes an output and bit 7 an input;
   `[unknown]` hardware effect (latch, pin contention). Settle with SoC port
   manual or camera test.
8. **Reading bit 7 too early.** `[camera]` only "movie record drives bit 7 on a
   running camera". `[unknown]` Electrical validity at power-on; a false
   trigger sends every power-on into the loader (see 9), a false negative means
   no rescue. Settle with a camera test (not step 1).
9. **Button held at a normal power-on with a card containing `R830????.BIN`:**
   `[code]` loader checks only size `0xC80000` (`0x800815A4`) and read length
   (`0x80081642`), no confirmation/no content check; erase `0xC0000`–`0xDFFFF`,
   `0x40000`–`0xBFFFF`, `0x100000`–`0xCBFFFF` and writes flash. A wrong-size
   file is safe (`[emulator]` agent A), but a right-size wrong-layout file would
   erase the main program (`docs/RECOVERY-DEEP.md` §5.1).
10. **`L830????.BIN` on the card:** `[code]` `0x8008173C` / wrappers
    `0x80081E46`, `0x80081E60` overwrite resident flash `0xE0000`–`0xFFFFF`
    with **no content check** → permanent loss of the loader, the reset gate and
    the hook. `[doc claim]` "Never put one on a card."
11. **`0x80081944` now jumps to the hook.** `[code]` With the button still held
    (bit 7 = 0), after a loader run with no R830/L830 match, `0x80081960 CALL
    0x8008192E` → `JMP @R4` with `R4=0xD5C00` → hook → `0xE02A0` again: an
    apparent dead camera until the button is released, with repeated flash
    attempts while a card with R830 is present. `[emulator]` Loop is implied by
    both proven paths; `[unknown]` how long the card/task retries on real
    hardware.
12. **`0x50000102` bit 7 = 0x80** on our loader path (from `0xE027E` with
    bit2=1) instead of 0x00 on a genuine bit2-low reset. `[unknown]` What that
    bit drives (`docs/RECOVERY-PIN.md` §3: four writers, no readers); could
    change hardware behaviour. Settle with SoC manual or camera test.
13. **Clobbered registers/flags.** `[code]` Hook leaves `R0=0x80`,
    `R2=0x50000219` and flags set at `0x40000`. `[code]` `R0` overwritten at
    `0x40000`; 0 `R2` references in `0x40000`–`0x40880`; Z set by `0x40284
    BTSTL` before the first branch `0x40286`. `[unknown]` Any R2/flag use later
    in boot or in hardware-dependent branches; `[emulator]` PC traces identical
    to `0x40192`, then both runs stall at `0x4040A` (synthetic RAM).
14. **Emulator limits** `[emulator]`: no REALOS scheduler implementation, no
    external/software interrupts (the one dispatch interrupt is synthetic), no
    real flash/SD, no I/O-port model, no DMA. The "identical to stock" and
    "reaches card task" proofs hold for stock bytes + proposed bytes under
    synthetic state only; any hardware difference can brick. `[emulator]` The
    scheduler switch itself is now proven with real kernel code under one
    synthetic interrupt (`7-scheduler-gap.md`), but `[unknown]` remains the
    hardware mapping of `DMOVB @0x44`. Settle with a kernel/SD/flash-capable
    emulator, SoC manuals, and camera tests (flash risk).
15. **Stock update / R830 recovery removes the hook:** `[code]` both rewrite
    block1 including `[0xDFFFC]` and the `0xD5C00` sector; `[doc claim]` plan's
    "A stock update removes the addition". If step 4 of the plan (restore stock
    through the loader) is interrupted while the `0xC0000`–`0xDFFFF` sector is
    erased (`0x80081660`–`0x8008167A`), both hook and stock vector are lost.
16. **Serial computed-call path to flash.** `[emulator]` `docs/LOADER-FULL-TRACE.md`
    §5: cmd 2 with length 64 can overwrite `[0x802000FC]`, feeding
    `0x8008327C CALL @R0`; a synthetic record reached `0x80081E46` (L830 erase
    wrapper). `[unknown]` Whether real hardware can trigger it; it exists
    independently of the hook and would remain after step 2.
17. **The direction model is D5100-specific.** `[code]` `FrIoPort.java`
    (1=output/0=input), `ExpeedPinIoListener` "D5100 specific", 14 ports, index
    `0x19` unmodelled. `[unknown]` D3200 port semantics; the `0x79` write might
    not make bit 7 an input. Settle with SoC manual or camera USB read (ask
    first).
18. **A later bug that breaks the addition or runs before it is not rescued**
    `[doc claim]` (plan's "Not covered"). `[code]` Any change to `0xE0000`–`0xE029E`,
    the vector word, or the hook region invalidates both proofs.

---

## 5. Strict-rule status, unknowns and handover

**Proven** `[code]`+`[emulator]`: the entry `0xE02A0` and its required state; the
44-byte hook and its FR encodings (Dfr-disassembled); the value-only vector
redirection at `0x9FFFC`; the CRC `0x90CD` computed on paper; normal power-on
identical PC trace and hardware snapshot from `0x40000`; button-low reaching
`0xE02A0`, the copy blocks, kernel startup, `StartTaskScheduling`, the real
kernel dispatcher's context switch (with one synthetic dispatch interrupt), the
autorun task `0x800813D0` and the card task `0x8008146A`, stopping before any
erase/write.

`[unknown]` with settling traces: hardware INT#0; D3200 port direction semantics
and `0x50000102` bit 7; electrical validity of movie record at power-on; the
**hardware mapping** of `DMOVB R13,@0x44` to an interrupt number (the scheduler
switch itself is now `[emulator]`-proven with real kernel code, §3); behaviour
beyond `0x4040A`; computed references to the hook region; flash state after
power loss; hardware effect of the brief `0x79` window; CRC-at-boot behaviour;
serial hijack reachability on real hardware. All settle with SoC manuals, a
kernel/SD/flash-capable emulator with port and interrupt models,
control-flow reconstruction, or camera tests (flash risk; **not performed**).

`[doc claim]` Step 2 requires the owner's explicit acceptance; no firmware file
build, SD write, flash, USB, commit or push was done here. Standing rules remain:
only `tools/usb-read/UsbRead.exe` (`FC01`/`FE34`/`FC02`), never `0xFC32`
(handler `0x20736A`) or `0x2072E0`; no USB while ids ≥53 are installed (except
94/95); values-only patches with the three named playback-limit exceptions;
boot block/header/checksums never loosened. This design's hook instructions are
the plan's single named exception to the standing "new code never at power-on"
rule, and are proposed, not installed.

## Independent check by Claude Code (2026-12-27)

Confirmed: the 44 bytes disassemble as listed; the target range is all `0xFF` and the stock word at `0xDFFFC` is `0x00040000`; CRC with the change is `0x90CD`; `0xE02A0` begins by loading its own registers; re-running `RecoveryHookProof` gives 0 snapshot differences on a normal power-on and reaches `0x800803A6` with the button bit low.

Added caveats: no code has been run from `0xD5C00` on the camera; the hook reads the port immediately after changing its direction, with no delay; whether the power switch resets the processor (so the hook runs at switch-on) is not established. One data word at `0x544554` holds `0x000D5B58`, near the hook; its use is unknown.

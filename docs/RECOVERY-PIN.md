# What is input port `0x50000119` bit 2 connected to? (2026-12-26)

**Assignment (Claude Code, trace task from the user):** find every access to the
port bytes, the direction/function registers, the resident copy to
`0x50000102` bit 7, and any consumer of bit 2 with the behaviour it controls.
Read `docs/RESIDENT-CODE.md` first. Camera facts given: on the running stock
camera `0x50000119` reads `0xA4` (bit 2 = 1); movie record clears bit 7; no
other control tried changed it.

**Strict rule from the user:** DO NOT GUESS AND DO NOT ASSUME. Prove by
disassembly or emulator, otherwise `[unknown]` plus what would settle it.
Tags: `[code]` (disassembly / decoded image / repo tools / emulator Java
sources), `[emulator]` (harness run), `[camera]` (camera-observed, quoted from
docs), `[doc claim]` (quoted project note, not code proof). No inferred causes
or predictions presented as answers. Computed calls are not proof of absence.

**Method:** four parallel agents, one per scope (main disassembly,
`resident.asm`, `ramcode.asm`, cross-cutting semantics/output), each with the
same strict rule and limits, each writing its own file under
`docs/recovery-pin-study/` (`1-main-port-access.md`,
`2-resident-port-access.md`, `3-ramcode-port-access.md`,
`4-output-and-semantics.md`). I re-checked their key claims myself against the
disassembly and emulator sources before merging here; §6 lists the nuances.
Read-only: no USB, SD card, builds, flash, commit/push.

**Sources** `[code]`: main disassembly `d3200-b1-full.asm`; resident
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\resident.asm`
(60,684 instructions, `0xE0000`–`0xFFFFF`); ramcode `...\res\ramcode.asm`
(17,733 instructions, run address `0x800813D0`–`0x8008BCD7`);
`tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/FrInstructionSet.java`,
`.../emu/peripherials/ioPort/fr/FrIoPort.java`,
`.../emu/memory/listener/fr/ExpeedPinIoListener.java`;
`docs/RESIDENT-CODE.md`, `docs/INPUT-CONTROLS-MAP.md`.

---

## 1. First: which bit is "bit 2"? (semantics proof)

**`BTSTL #u4,@Rn`** in `FrInstructionSet.java` `[code]`:
`result = loadUnsigned8(Rn) & imm` where `imm` is the 4-bit low-nibble mask
(format C, `imm = (opcode >> 4) & 0xF`); `N = 0`, `Z = (result == 0)`.
`BTSTH` uses `imm << 4` (high nibble). `BORL/BORH` OR `imm`/`imm<<4` into the
byte; `BANDL/BANDH` AND with `imm | 0xF0` / `(imm<<4) | 0x0F`.

Therefore:
- **`BTSTL #0x2` tests mask `0x02` = bit 1**, NOT bit 2 (`0x04`) `[code]`.
  `[emulator]` harness: `0xA4` and `0xA0` both give `Z=1` for `#0x2`;
  `BTSTL #0x4` gives `Z=0` for `0xA4` and `Z=1` for `0xA0`.
- `BORH #0x2` sets `0x20` (bit 5); `BANDL #0xD` clears `0x02`;
  `BANDH #0xD` clears `0x20` `[code]`/`[emulator]`.
- The resident code isolates **bit 2** with `AND #0x04` (not `BTSTL`) `[code]`.
- `docs/INPUT-CONTROLS-MAP.md` `[doc claim]` calls the `BTSTL #0x2` target
  "bit 1"; `docs/RESIDENT-CODE.md` `[doc claim]` calls the card-recovery gate
  "bit 2" (`0x04`). Both are consistent once the mask is decoded.

**Consequence** `[code]`: the 12 main-program `BTSTL #0x2,@R0` sites on
`0x50000119` are **not** consumers of bit 2 — they read bit 1 (`0x02`). The
only proven consumers of bit 2 (`0x04`) are in the resident reset code.

---

## 2. Every access to the port bytes

### 2.1 Main disassembly: 29 proven byte-wide accesses `[code]`

Zero halfword/word accesses cover `0x50000118`/`0x50000119`; zero references
to `0x5000011B`; 13 over-approximated candidates rejected as path-insensitive
(details in `1-main-port-access.md` §2).

| kind | sites | effect |
|---|---|---|
| boot `STB` writes | `0x40630`, `0x4084C`, `0x40856`, `0x4086A`, `0x40874`, `0x40888` | `0x50000102=0x00`, `0x50000118=0x00`, `0x50000218=0x3F`, `0x50000119=0x00`, `0x50000219=0x79`, `0x5000011A=0x00` `[code]` |
| `BTSTL #0x2,@R0` reads on `0x50000119` | `0x18FD16`, `0x19059C`, `0x1905DE`, `0x190686`, `0x191452`, `0x1915C8`, `0x191B18`, `0x191C30`, `0x191CE0`, `0x193EF4`, `0x3BB660`, `0x3BB68C` | test **bit 1** (`0x02`); branch on Z `[code]` |
| full-byte reads (base+offset) | `0x22CC92`, `0x22CCA4` | `LDI:32 #0x50000100,R10` + `LDI:8 #0x19,R13` + `LDUB @(R13,R10)`; then `LSL2 #14` / `LSR2 #15` = net `byte >> 1` `[code]`; see §4.3 |
| base+offset bit ops on `0x50000119` | `0x12F804` (`BANDL #0xE`, clears `0x01`), `0x12F8A2`, `0x24D77A` (`BORH #0x2`, sets `0x20`), `0x24D7B2` (`BANDH #0xD`, clears `0x20`), `0x24D7C2` (`BORH #0x2`), `0x456980` (`BANDH #0xD`) | only `0x01` and `0x20` are toggled `[code]` |
| base+offset bit ops on `0x5000011A` | 3 sites | `[code]` (see agent A file) |

**No proven single-bit write changes `0x02` or `0x04` on `0x50000119`** — the
boot `STB 0x00` clears the whole byte once; only `0x01` and `0x20` are later
toggled `[code]`. So the main program does not control bit 2; it is an input.

Boot also writes `0x50000319=0x00`, `0x50000318=0x3F`, `0x5000021A=0x0F`,
`0x5000031A=0x00`, `0x50000202=0xFC`, `0x50000302=0xC3` `[code]`.

### 2.2 Resident `0xE0000`–`0xFFFFF` `[code]`

- `0x50000119` read exactly **twice**: `0xE0270` and `0xE0286`
  (`LDI:32 #0x50000119,R1; LDUB @R1,R0`), both in the reset block; written
  once at init `0xE0A9A` (`STB R1,@R0`, `R1=0x00`).
- Boot/port init writes: `0x50000219=0xF8` (`0xE023E`/`0xE0240`),
  `0x50000319=0x00` (`0xE024A`), `0x50000102=0x00` (`0xE0254`),
  `0x50000202=0xC0` (`0xE025E`), `0x50000302=0x03` (`0xE0268`); later
  `0x50000119=0x00` (`0xE0A9A`), `0x50000219=0x79` (`0xE0AA4`),
  `0x50000319=0x00`, `0x50000218=0x3F`, `0x50000318=0x3F` (`0xE0A84`–`0xE0A90`);
  `0x50000102=0x00` again at `0xE08BA`, `0x50000202=0xFC` at `0xE08C4`.
- 117 port-block accesses tabulated (87 literal/annotated, 30 base+offset,
  121 `LDI:32` literals in `0x500000xx`–`0x500003xx`); **no** halfword/word
  accesses and **no** bit ops on `0x50000119` or `0x50000102` `[code]`.

### 2.3 Ramcode `0x800813D0`–`0x8008BCD7` `[code]`

- 56 distinct port-block accesses: 39 at `0x5000010C` (bit 7, LED), 9 `BTSTH`
  reads at `0x50000107`, 2 at `0x50000106`, 1 `EORB` at `0x50000100`, 5
  halfword at `0x50000004`; 12 `BTSTH`, 29 `BORH`, 33 `BANDH`, 13
  `LDI:32 #0x50000100` bases `[code]`.
- **No static reference found (computed call not excluded)** to
  `0x50000119`, `0x50000118`, `0x50000102`, `0x50000219`, `0x50000200`; no
  direction-register writes, no halfword/word read covering those bytes; only
  2 `BTSTL` instructions (`0x80082E38`, `0x8008346E`), both derived from
  `LDI:20 #0xB0` + `ADD #2` → `0xB2` peripheral `[code]`.

### 2.4 Direction / function registers `[code]` + `[unknown]`

- `0x50000219` = `0xF8` (resident reset, `11111000`) and `0x79` (`01111001`,
  main boot and resident `0xE0AA4`). Bit 2 (`0x04`) is **clear in both**
  `[code]`.
- `FrIoPort.java` `[code]`: `setDirectionOutput(functionRegister)` and
  `setInputEnabled((byte)(~functionRegister))` → **1 = output, 0 = input**
  for the bits it models. `ExpeedPinIoListener.java` `[code]`:
  `PORT_VALUE_ADDRESS=0x50000100`, `PORT_CONFIG_ADDRESS=0x50000200`,
  `setValue`/`setFunctionRegister`; it defines 14 D5100-specific ports, so
  byte index `0x19` is **unmodelled** `[code]`/`[emulator]`.
- `docs/RESIDENT-CODE.md` `[doc claim]`: "Bit 2 is an input if `0x50000219`
  is its direction register (value `0xF8` in resident, `0x79` in main; bit 2
  is 0 in both)."
- `[unknown]`: whether `0x50000219` really is the direction register for this
  port on the D3200 (the emulator's port model is D5100-specific), and what
  `0x50000319` (function select) means. Settle: hardware pin-mux manual /
  schematic; emulator with a D3200 port model.

---

## 3. The copy to `0x50000102` bit 7, and who else touches it

### 3.1 Resident `0xE026A`–`0xE027E` verbatim `[code]`

```
000E026A  LDI:32 #0x50000119,R1
000E0270  LDUB   @R1,R0            ; read port byte
000E0272  LDI:8  #0x04,R1
000E0274  AND    R1,R0             ; isolate bit 2 (0x04)
000E0276  LSL    #5,R0             ; 0x04 -> 0x80
000E0278  LDI:32 #0x50000102,R1
000E027E  STB    R0,@R1            ; write 0x80 or 0x00
```
`[emulator]` harnesses (agents B and D) reproduced the copy and all three
branch outcomes: `0xA4` → `0x80`, `0xA0` → `0x00`. `BTSTL/BTSTH/BORH/BANDH`
do **not** occur in this copy block `[code]`.

Second read `[code]`:
```
000E0280  LDI:32 #0x50000119,R1
000E0286  LDUB   @R1,R0
000E0288  LDI:8  #0x04,R1
000E028A  AND    R1,R0
000E028C  BEQ    0x000E02A0        ; bit 2 = 0 -> stay resident
000E028E  LDI:20 #0xDFFFC,R0
000E0292  LD     @R0,R1
000E0294  LDI:32 #0xFFFFFFFF,R0
000E029A  CMP    R0,R1
000E029C  BEQ    0x000E02A0        ; blank vector -> stay resident
000E029E  JMP    @R1               ; else -> main (stock 0x40000)
```

### 3.2 Who else touches `0x50000102` `[code]`

Four writers, **no readers** anywhere in the three disassemblies:

| site | value |
|---|---|
| `0x40630` (main boot) | `0x00` |
| `0xE0254` (resident init) | `0x00` |
| `0xE027E` (reset copy) | `0x80` if bit 2 = 1, else `0x00` |
| `0xE08BA` (resident later) | `0x00` |

Direction/function: `0x50000202` = `0xC0` (`0xE025E`), `0xFC` (`0x4063A`,
`0xE08C4`); `0x50000302` = `0x03` (`0xE0268`), `0xC3` (`0x40644`,
`0xE08CE`) `[code]`.

- `[doc claim]` `docs/RESIDENT-CODE.md`: the LED is **bit 7 of
  `0x5000010C`**, a different byte; ramcode's blink loops use `BORH #0x8` /
  `BANDH #0x7` on `0x5000010C` `[code]`, consistent with that note.
- `[unknown]`: **what bit 7 of `0x50000102` physically drives** (LED, chip
  select, power, clock or something else); who or what reads it (no software
  reader exists); any relationship to `0x5000010C` bit 7. Settle: hardware
  register manual/schematic, or camera observation of the pin during the reset
  copy. The emulator's `ExpeedPinIoListener` does not model byte `0x02` as a
  D3200 port `[code]`.

---

## 4. Consumers of bit 2 and the behaviour that depends on it

### 4.1 Proven consumers `[code]` + `[emulator]`

Only two instructions consume bit 2 (`0x04`): resident `0xE0274`
(`AND #0x04` → copy to `0x50000102` bit 7) and `0xE028A` (`AND #0x04` →
`BEQ 0xE02A0`).

**Proven behaviour** `[code]` + `[doc claim]`:
- bit 2 = 0 at reset → `BEQ 0xE02A0` taken → the resident loader stays in
  control and (per `docs/RESIDENT-CODE.md` `[doc claim]`, itself from
  disassembly) copies ramcode, starts the REALOS kernel and the card task that
  searches for `R830????.BIN` / `L830????.BIN` and flashes them.
- bit 2 = 1 and `[0xDFFFC] != 0xFFFFFFFF` → `0xE029E JMP @R1` → main program
  (`0x40000` stock).
- bit 2 = 1 and `[0xDFFFC] == 0xFFFFFFFF` → stay resident.
- `0xE0274` also sets `0x50000102` bit 7 to the same level (output of unknown
  purpose, §3.2).
- `ramcode.asm`: the card/flash-vs-jump chain depends on subroutine return
  values and `[0xDFFFC]`, **not** on a port input `[code]`; no static
  reference to bit 2 or to `0x50000102` bit 7 (computed calls not excluded).

### 4.2 What the 12 main `BTSTL #0x2` sites actually do `[code]` + `[emulator]`

They test **bit 1** (`0x02`). Agent A dumped ±20 instructions and all branch
targets for each; `[code]`/`[emulator]`: each gates a loop/condition chain
with RAM flags and delay calls; a set `0x02` bit routes to an exit/skip path.
`[unknown]`: what the gated loops control beyond loop gating (the dispatcher
cases and downstream behaviour are not identified).

### 4.3 Full-byte reader and its caller `[code]`

`0x22CC84` reads the whole byte twice per loop (`LDUB @(0x19,R10)`), shifts
each right by one (`LSL2 #14` + `LSR2 #15`), waits for `0x24D63C`, compares
successive samples for 10 stable iterations, then returns 1 if the shifted
byte is non-zero. Called at `0x22CB6E`, where the result (`R6`) and another
flag (`R8`) select an `INT #0x40` path (`0x22CB7A`–`0x22CB84`) `[code]`.
`[unknown]`: which bits of the byte that caller cares about, and what the
`INT #0x40` path does; settle by tracing `0x24D4B2`/`0x1947CE` and the
dispatcher case.

### 4.4 Camera facts `[camera]` (quoted, not code proof)

`docs/RESIDENT-CODE.md` "Button watch over USB": `0x50000118`–`0x5000011B`
read `00-A4-00-00` with nothing held (`0x50000119 = 0xA4`, bit 2 = 1); in
one timed run only movie record and shutter half-way steps changed it to
`0x24` (bit 7); a second free-form pass matched two movie-record presses to
`0xA4`↔`0x24`, so **movie record drives bit 7** `[camera]`. Bit 2 was never
seen cleared; the owner said some presses were missed. Other buttons tried
did nothing (which ones not listed). `[camera]` `[unknown]`: which control,
if any, clears bit 2; the value at a normal power-on; full shutter press,
mode dial, lens release, combinations.

---

## 5. Answer to the question

**`[unknown]`: what physical button or signal drives bit 2 (`0x04`) of
`0x50000119`.** Proven is only the software side: at reset the resident code
reads that bit twice, copies it to bit 7 of `0x50000102`, and uses it as the
sole gate between "run main program" and "stay in card-recovery mode"; no main
or ramcode code writes it; `0x50000219` (if it is the direction register)
marks it an input; the main program tests a **different** bit (`0x02`) with
`BTSTL #0x2`; the camera has only been seen with bit 2 set (`0xA4`), with
movie record changing bit 7 instead.

**What would settle it** (no USB performed here):
1. Clean camera USB read of `0x50000119` while **each** control is held
   (full shutter press, mode dial, lens release, combinations, power-on),
   first confirming the read command accepts I/O addresses and that reading
   has no side effects. `[camera]`; named in `docs/RESIDENT-CODE.md` "Unknown".
2. Hardware pin-mux/register manual or schematic for the D3200's Expeed port
   `0x19` byte: what `0x50000219` (config) and `0x50000319` (function) mean,
   and what bit 7 of `0x50000102` drives.
3. Emulator with a D3200 port model (the existing `ExpeedPinIoListener` is
   D5100-specific, 14 ports; index `0x19` unmodelled) plus a full kernel run
   to settle the branch conditions on the `BTSTL #0x2` chains and the
   `0x22CC84` caller.

---

## 6. Verification notes (nuances I checked myself)

1. `BTSTL #0x2` = `0x02` (bit 1), `BORH #0x2` = `0x20` — verified from
   `FrInstructionSet.java`; the resident's `AND #0x04` is bit 2. Do not
   conflate the 12 main `BTSTL #0x2` sites with bit-2 consumers `[code]`/
   `[emulator]`.
2. `0x50000119` in `resident.asm` is read twice (`0xE0270`, `0xE0286`) and
   written once (`0xE0A9A`); `0x50000102` written 3× there and once in main,
   never read `[code]`.
3. `0x50000219` = `0xF8`/`0x79`; `0x50000202` = `0xC0`/`0xFC`;
   `0x50000319` = `0x00`; `0x50000302` = `0x03`/`0xC3` `[code]`.
4. `ramcode.asm` has exactly 2 `BTSTL` instructions, both on `0xB2`
   (`0x80082E38`, `0x8008346E`); no static references to the requested port
   bytes — computed calls not excluded `[code]`.
5. `FrIoPort.java` 1=output/0=input and `ExpeedPinIoListener.java`
   `0x50000100`/`0x50000200` with a 14-port array are emulator **source**
   facts `[code]`; their applicability to the D3200 port `0x19` is
   `[unknown]`.
6. Agent counts re-checked: main 12 port-specific `BTSTL #0x2` sites (not 10
   — `0x3BB660`/`0x3BB68C` were in the tail of the literal list), resident
   60,684 instructions / 121 port-block `LDI:32` literals, ramcode 17,733
   instructions / 36 literal `0x5000010C` lines `[code]`.

---

## 7. Rules honored

Read-only: no USB, SD card, builds, flash, commit/push. Emulator harnesses
were compiled only into `%LOCALAPPDATA%\Temp\opencode\` by the agents; no
existing file was modified; only the four `docs/recovery-pin-study/` files and
this document were created. Every statement is tagged `[code]`,
`[emulator]`, `[camera]`, `[doc claim]` or `[unknown]` with a settling trace;
no guess or assumption is presented as an answer.

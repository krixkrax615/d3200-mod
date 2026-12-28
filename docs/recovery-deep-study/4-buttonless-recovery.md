# Item 4 — what could make recovery work WITHOUT a button (agent D)

**Strict rule from the user:** DO NOT GUESS AND DO NOT ASSUME. Prove by disassembly or
emulator, otherwise `[unknown]` PLUS what would settle it. Tags: `[code]` (disassembly /
decoded image / repo tools / patch DB / emulator Java sources), `[emulator]` (harness
run), `[camera]` (camera-observed, quoted from project docs), `[doc claim]` (quoted
project note, not a code proof), `[unknown]` (not settled). No inferred causes or
predictions presented as answers. **Computed calls are not proof of absence.**

**Scope:** read-only synthesis/trace. No USB, SD card, builds, flash, commit/push; no
existing file modified. Only this file created; the one new harness
(`%LOCALAPPDATA%\Temp\opencode\ResetBranchProof.java/.class`) was compiled into
`%LOCALAPPDATA%\Temp\opencode\`. `ctx_execute`/python used for large scans.

**Sources re-checked here** `[code]`: `docs/RESIDENT-CODE.md`,
`docs/RECOVERY-PIN.md`, `docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`,
`docs/PARKED-OPTIONS.md`, `docs/BRICK-SAFETY.md`, `docs/SAFETY-HEADROOM-AUDIT.md`,
`docs/recovery-pin-study/*.md`, `docs/boot-study/` claims as quoted in the merged docs;
resident `resident.asm` / `resident.bin`, `ramcode.asm` / `ramcode.bin` /
`ramdata.bin` (all in
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\`);
main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`;
decoded stock image `%TEMP%\opencode\decoded-d3200\b830104a.bin`; patch DB
`tools/d3200-0104-patches.json`; emulator sources/classes under
`tools/nikon-firmware-tools/Java/Emulator/`. Address conventions: `mem =
image_offset + 0x40000 = patch file_offset + 0x40000`; ramcode run address
`0x800813D0`, ramdata run address `0x8008BCD8`.

---

## 0. Frame: the only two code-proven gates in the reset path `[code]`

`resident.bin` last word at `0xFFFFC` = `00 0E 00 00` (`0x000E0000`) `[code]`.
**That the FR CPU fetches its reset vector from `0xFFFFC` is architecture knowledge,
not proven by this disassembly** `[doc claim]` (`docs/RESIDENT-CODE.md:25-27`,
`docs/recovery-pin-study/2-resident-port-access.md:159-161`).

`resident.asm` between `0xE0000` and `0xE029E` holds **194 instructions** `[code]`;
they set stack (`0xE000C`, `0x80095B80`), TBR (`0xE0012`/`0xE0018`,
`0x8008C200`), chip selects and port directions (`0xE001A`-`0xE0268`). In that whole
range there are **4** references to `0x50000119`, **2** references to `0xDFFFC`,
**exactly one** flash load (`0xE0292 LD @R0,R1` on `0xDFFFC`), and **no** reference
to `0x64000000`, `R830`, `L830`, `80001006`, or `A:\` `[code]` (exhaustive python
inventory of `resident.asm`).

| address | instruction | effect `[code]` |
|---|---|---|
| `0xE026A`/`0xE0270` | `LDI:32 #0x50000119,R1` / `LDUB @R1,R0` | read port byte |
| `0xE0272`/`0xE0274`/`0xE0276` | `LDI:8 #0x04,R1` / `AND R1,R0` / `LSL #5,R0` | isolate bit 2 (`0x04`), → `0x80` |
| `0xE0278`/`0xE027E` | `LDI:32 #0x50000102,R1` / `STB R0,@R1` | copy to bit 7 of `0x50000102` |
| `0xE0280`/`0xE0286`/`0xE028A` | second port read / `AND #0x04` | Z = 1 iff bit 2 clear |
| `0xE028C` | `BEQ 0xE02A0` | bit 2 = 0 → stay resident |
| `0xE028E`/`0xE0292` | `LDI:20 #0xDFFFC,R0` / `LD @R0,R1` | read vector word |
| `0xE0294`/`0xE029A`/`0xE029C` | `CMP #0xFFFFFFFF,R1` / `BEQ 0xE02A0` | blank word → stay resident |
| `0xE029E` | `JMP @R1` | otherwise jump to `[0xDFFFC]` (stock `0x00040000`) |

`[emulator]` `ResetCopyHarness` (existing, re-run here) on the exact opcodes
`0x0610`, `0x8210`, `0xB450`, `0x1610`: input `0xA4` → `R0=0x04 Z=0`, `R0=0x80`,
`[0x50000102]=0x80`; input `0xA0` → `R0=0x00 Z=1`, `R0=0x00`,
`[0x50000102]=0x00`. `[emulator]` new `ResetBranchProof` ran real `resident.bin`
from `0xE026A` in isolated `DebuggableMemory` (40 ticks, generic memory only):

| port `0x50000119` | `[0xDFFFC]` | resulting PC | `[0x50000102]` |
|---|---|---|---|
| `0xA4` | `0xFFFFFFFF` | `0xE02A0` | `0x80` |
| `0xA0` | `0x00040000` | `0xE02A0` | `0x00` |
| `0xA4` | `0x00040000` | `0x00040000` | `0x80` |
| `0xA0` | `0xFFFFFFFF` | `0xE02A0` | `0x00` |

`[emulator]` limit of that harness: single-instruction/branch execution on generic
memory; no kernel (µITRON/REALOS tasks, `INT #0x40`), no DMA, no external interrupts,
no real flash, no SD host, no serial peer, no port-to-device wiring
(`docs/BOOT-AND-RECOVERY.md:36-39`, `docs/recovery-pin-study/3-ramcode-port-access.md:185`).
It proves **branch destinations only**, not an end-to-end recovery run `[emulator]`.

---

## 1. Candidates — ONLY code-proven mechanisms, with the risk of each

### (i) Leaving `[0xDFFFC]` blank/erased so the resident code stays in control

**Mechanism, exact addresses** `[code]`:

- `0xE0292` loads `[0xDFFFC]`; `0xE029A` compares with `0xFFFFFFFF`; `0xE029C BEQ
  0xE02A0` stays in resident code when blank; `0xE029E JMP @R1` otherwise. No other
  condition and no content check of the main program exists in `0xE0000`-`0xE029E`
  `[code]` (194-instruction inventory above). `[emulator]` row 1 of `ResetBranchProof`
  matches (`0xA4` + blank vector → `0xE02A0`).
- **Who writes `[0xDFFFC]`, and when** `[code]`: the only static references to
  `0xDFFFC` in the three disassemblies are *reads* — `resident.asm` `0xE028E`/`0xE0292`
  and `0xE2AC4`/`0xE2AC8`; `ramcode.asm` `0x80081948`/`0x8008194C`; main
  `d3200-b1-full.asm` has zero occurrences of `0xDFFFC`. The word is inside the two
  **range** writes:
  - Main updater RAM writer (source `0x455AC4`, `0x1160` bytes copied at boot by
    `0x40A00`/`0x40A0A` to `0x9DA8EE74`; handoff `0x19A01A`/`0x19A020` calls
    `0x9DA8F806` = ROM `0x456456`): `0x456502 R9=3` retries; **erase 1** at
    `0x456504`-`0x45651E` = `0xD0000`, len `0x10000` (covers `0xDFFFC`); **erase 2**
    `0x456524`-`0x456532` = `0x40000`, len `0x90000`; **erase 3**
    `0x456538`-`0x456544` = `0x100000`, len `0xBC0000`; optional settings erase
    `0x456556`-`0x456566` = `0xCC0000`, len `0x80000` (gated by `0x456552 BTSTH`);
    **bulk write** `0x4565D2`-`0x4565E4` = `0x100000`, len `0xBC0000` from
    `0x900C0000`; **last write** `0x4565EC`-`0x4565FA` = `0x40000`, len `0xA0000`
    from `0x90000000` (`CALL 0x45628A`); retry loop `0x456600`-`0x45660C`
    (`JMP 0x9DA8F8B4`). `0x40000 + 0xA0000` ends at `0xE0000`, so the last 4 bytes
    written in the main updater's sequence are `0xDFFFC`-`0xDFFFF` `[code]`.
  - Resident `R830` writer `0x8008158A`: **erase 1** `0x80081660`-`0x8008167A` =
    `0x40000+0xA0000-0x20000` = `0xC0000`, len `0x20000` (covers `0xDFFFC`);
    **erase 2** `0x80081686`-`0x80081694` = `0x40000`, len `0x80000`; **erase 3**
    `0x800816A0`-`0x800816B2` = `0x100000`, len `0xBC0000`; **write 1**
    `0x800816BE`-`0x800816E4` = `0x100000`, len `0xBC0000`, from file offset
    `0xC0000`; **write 2 / last** `0x800816F0`-`0x80081704` = `0x40000`, len
    `0xA0000`, from file offset 0; 3 attempts (`0x8008165A`, loop
    `0x80081720`-`0x80081724`) `[code]`.
  - Stock value at `0xDFFFC` in the decoded block1 (image offset `0x9FFFC`) =
    `00 04 00 00` = `0x00040000` `[code]`.
- **What a power loss at each step would leave** `[unknown]`: the disassembly proves
  the *order of calls and ranges* above, but there is no flash model, no power-cut
  emulator run and no camera power-cut test, so the flash state after an interruption
  at any step is **not proven** `[unknown]`. What *is* code-proven: the sector holding
  `0xDFFFC` is the **first** erase target of both writers (`0x456504`;
  `0x80081660`), and `0xDFFFC` lies only inside the **last** write target
  (`0x4565EC`-`0x4565FA`; `0x800816F0`-`0x80081704`) `[code]`.
  `[doc claim]` `docs/BRICK-SAFETY.md:240`: "Interrupted update (battery, power): the
  start-up area is erased first and written last; keep the battery full."
- **What the resident code then does (when it stays)** `[code]`: `0xE02A0` starts
  hardware init; `0xE0AEA`-`0xE0BEA` are the copy blocks — zero fill `0x80200038`
  `0x520`; `0xE0C1C`→`0x80200000` `0x38`; `0xE254C`→`0x800813D0` `0xA908`;
  `0xE2024`→`0x8008BCD8` `0x528`; `0xE0C54`→`0x80080000` `0xE0`;
  `0xE0D34`→`0x800800E0` `0x12F0`; `0xFFC00`→`0x8008C200` `0x400`; then
  `0xE0BF2 MOV R0,TBR` and `0xE0BFA JMP @R0` to `0x800802EE` (kernel start).
  `ramcode.bin` is `0xA908` bytes and `ramdata.bin` `0x528` bytes `[code]`.
  Card/flash task `0x800813D0` → `0x800813E6 CALL 0x8008146A` → mount / name search
  / flash / jump chain (§1(iii) and §2). `[doc claim]`
  `docs/RESIDENT-CODE.md:55-56` names the three REALOS tasks and the kernel jump.

**What would have to be true on the camera**: `[0xDFFFC] == 0xFFFFFFFF` at the moment
`0xE0292` executes, and (for a normal port byte `0xA4`) bit 2 of `0x50000119` = 1
(`0xE028C` not taken) `[code]`+`[emulator]`; `[camera]` on the *running* camera
`0x50000119 = 0xA4` with nothing held; **the value at power-on is not measured**
`[unknown]` (`docs/RESIDENT-CODE.md:137,141`). Whether the FR CPU actually fetches
the word at `0xFFFFC` on reset is architecture knowledge `[doc claim]`/`[unknown]`.

**Risk** `[code]`: the stay-resident branch leads to a card task that erases and
writes the main program with no confirmation, no battery check, no second key and no
content check beyond the file's exact size (§1(ii), §2). If `[0xDFFFC]` is blank,
`0x80081944`'s jump-to-main is a no-op (`0x80081952 CMP2 #-1`, `0x80081954 BNE
0x80081958`, `0x80081956 BRA 0x80081962`); the only exit is the flash routines or
the terminal blink loops at `0x800813EE`-`0x80081440` `[code]`. **Erase-without-
confirmation**, **power-loss window** (first erase covers `0xDFFFC`, last write
writes it), **L830 risk** (§1(ii)), **data loss** (the patched main image is
overwritten by a raw `R830` file; `0xCC0000` and above are outside every `R830`
erase/write range `[code]`), and **[unknown]** bricking if the main program is dead
(`BRICK-SAFETY.md:239` `[doc claim]` convention, quoted in §1(vii)).

**Status**: branch + sequence `[code]`/`[emulator]`; **end-to-end behaviour
`[unknown]`** (no stubbed SD/flash emulator run, no camera test).

---

### (ii) A card with `R830????.BIN` present at a normal power-on

**Does the fast path look at the card?** `[code]`: **No card access exists in
`0xE026A`-`0xE029E`.** That block is 2 port reads, one `AND`, one `LSL`, one `STB`,
one `LD` from `0xDFFFC`, two compares, two `BEQ`s and `JMP @R1`; the 194-instruction
inventory of `0xE0000`-`0xE029E` found no `0x64000000` (SD registers), no `R830`/
`L830`, no `80001006` (mount error) and no `A:\` string `[code]`. The card is
examined only after the `0xE02A0` branch, by the copied ramcode: `0x800814D0`
(`0x8008B3AA`), `0x8008155E`/`0x80081572` (`0x80081862` name search) `[code]`.

**Mechanism once the card is examined** `[code]`: `0x80081556` uses pattern
`0x8008BCF4` = `R830????.BIN` (ramdata bytes: `52 38 33 30 3F 3F 3F 3F 2E 42 49 4E`)
and `0x8008155E CALL 0x80081862`; a nonzero result takes `0x80081566 CALL
0x8008158A`. `0x8008158A` checks size exactly `0xC80000` at `0x800815A4`/
`0x800815AA`/`0x800815AC`, reads the file to `0x80800000` (`0x8008160E`-
`0x8008161E`), checks the read length again at `0x8008163C`/`0x80081642`, then erases
and writes as in §1(i). Name matcher `0x80081862` uses `CMP #0x3F` (`?`) at
`0x800818C8`/`0x800818CE`, upper-casing through table `0x8008C0FC` at
`0x800818EC`, and calls `0x80089198`, `0x800893E4`, `0x8008955C` `[code]`;
`docs/RESIDENT-CODE.md:70-71` `[doc claim]` says root directory only and that R is
searched first (the `R830` pattern is at `0x80081556`, before `L830` at
`0x8008156A` `[code]`).

**What would have to be true on the camera** `[code]`: resident code must stay in
control (bit 2 = 0 at `0xE028C` **or** `[0xDFFFC] == 0xFFFFFFFF` at `0xE029C`),
the card must mount/initialise far enough to reach `0x80081552`, a root file matching
`R830????.BIN` must be found by `0x80081862`, and its size must equal `0xC80000`.
`[camera]` no control that clears bit 2 has been found
(`docs/RESIDENT-CODE.md:141`); `[unknown]` what error code "no card" gives and
whether a card with a different error reaches the file search (agent B traces the
error value; see §1(iii) for the code-proven branch logic).

**Risk** `[code]`: **erase-without-confirmation** — the chain from
`0x80081566` to `0x8008158A` has no menu, prompt or second key; **data loss** —
`0x80081660`-`0x80081704` erases/writes `0x40000`-`0xDFFFF` and
`0x100000`-`0xCBFFFF`, so the installed (patched) main image is replaced by the raw
file, with no checksum/signature check beyond the exact size at `0x800815A4` and
read length at `0x8008163C`; **power-loss window** — first erase `0x80081660` covers
`0xDFFFC`, last write `0x800816F0` writes it; **L830 risk** — if no `R830` file is
found, `0x8008156A`-`0x8008157A` searches/executes `L830????.BIN`
(`0x8008BCE4`), which writes `0xE0000`-`0xFFFFF` (the resident code itself) with no
content check; **[unknown]** bricking if the main program is dead.
`[doc claim]` `docs/RESIDENT-CODE.md:94-95,132-133,250`: "L830 overwrites the only
recovery code with no content check … Never put one on a card", and "Do not leave an
`R830????.BIN` or `L830????.BIN` file on a card".

**Status**: fast-path exclusion and card-task chain `[code]`; a real `R830` flash on
this camera `[unknown]` (no emulator with stubbed SD/flash, no camera test with
flash risk — not performed).

---

### (iii) Mount-error paths other than `0x80001006` (no card / different error)

All statements below are `[code]` from `ramcode.asm` (agent B traces the error
*value*; here only the branch logic is claimed):

| address | code | proven control flow |
|---|---|---|
| `0x800814A2` | `CALL @R12 ; 0x80082026` with `R4=0x8008BD20` | `0x800814A4 CMP #0,R4` / `0x800814A6 BEQ 0x800814B2`; nonzero → `0x800814AC CALL 0x80081944` (jump to `[0xDFFFC]` unless `0xFFFFFFFF`) then `0x800814B0 BRA 0x80081582` (task ends) |
| `0x800814D0` | `CALL @R12 ; 0x8008B3AA` with `R4=0x8008BD1C` | result stored `0x800814D2`; `0x800814D6 CMP #0,R0` / `0x800814D8 BEQ 0x80081552` → **file search** |
| `0x800814DA`-`0x80081512` | calls `0x8008B48C` (`0x800814E6`), `0x8008963A` (`0x800814EE`), `0x800820A4` (`0x800814FE`), `0x80082026` (`0x80081512`) | runs only on the error path of `0x800814D8` |
| `0x80081516`/`0x8008151C`/`0x8008151E` | `LDI:32 #0x80001006,R1` / `CMP R1,R0` / `BNE 0x80081552` | **error != `0x80001006` → file search** (`0x80081552`) |
| `0x80081520`-`0x80081548` | `0x80081526 CALL 0x800895C0`, `0x8008152E STB #0x0B`, `0x8008153A CALL @R12 ; 0x8008B3AA` (`R4=0x8008BD04`), `0x80081546 CMP #0,R0` / `0x80081548 BEQ 0x80081552` | if error **==** `0x80001006`: one retry; success → **file search** |
| `0x8008154A`-`0x80081550` | `BANDH #0x7,@R9`, `R4=0`, `BRA 0x80081582` | retry failure → task ends **without** calling `0x80081944` |
| `0x80081556`…`0x8008157E` | `0x80081862` searches, `0x8008158A`/`0x8008173C` flashes, else `CALL 0x80081944` | the file-search block reached by all the "continue" branches |

Two code-proven error constants in these routines `[code]`: `0x8008B3C2`
`LDI:32 #0x80001005,R4` when `[0x80200034] == 0` (`0x8008B3B8`-`0x8008B3BE`, in the
`0x8008B3AA` routine used at `0x800814D0`), and `0x8008203E` `LDI:32
#0xFFFFFC7B,R4` for null arguments (`0x8008202C`-`0x8008203C`, in the
`0x80082026` routine used at `0x800814A2`/`0x80081512`). The value compared at
`0x8008151C` is the result stored at `0x800814D2` (from `0x800814D0`); `0x8008151E
BNE` sends any value other than `0x80001006` to file search `[code]`.
`[doc claim]` `docs/RESIDENT-CODE.md:143`: "the mount error handling continues for
errors other than `0x80001006`; which error no card gives is unknown" — the
continuation is now code-proven above, the **error value on the camera** remains
`[unknown]`.

**What would have to be true on the camera**: resident code must have stayed in
control and reached `0x8008146A` `[code]`; the actual first-mount return value for a
given card state is `[unknown]` (agent B).

**Risk** `[code]`: on a "different error" the code **still searches for `R830` and
`L830`** and can erase/write flash (§1(ii)) without confirmation; on the
`0x80001006` retry-failure path it ends at `0x80081582` with no call to
`0x80081944` (no jump to main) `[code]`; `[camera]` no-card power-on with all
controls held "did not leave camera dead" and "nothing" was reported
(`docs/RESIDENT-CODE.md:143`), which **does not show** that bit 2 stayed set or that
the loader stayed in control `[unknown]`. **Bricking/data-loss/L830/power-loss
risks** are as in §1(ii) because the same flash chain is reachable `[code]`.

**Status**: branch logic `[code]`; which error value a real no-card/different-error
power-on produces `[unknown]` (settle: emulator with stubbed SD host + FAT image
returning each error, or camera test with flash risk — not performed).

---

### (iv) Serial task commands / USB service commands reaching the flash routines

Only what was verified here (agent C covers these) `[code]`:

- Static call-target scan of `ramcode.asm`: `0x8008158A` (R830 flash) has exactly one
  caller `0x80081566`; `0x8008173C` (L830 flash) exactly one caller `0x8008157A`;
  `0x80081C04` (erase) has 4 callers (`0x8008167A`, `0x80081694`, `0x800816B2`,
  `0x80081E56`); `0x80081C5E` (write) 3 callers (`0x800816E4`, `0x80081704`,
  `0x80081E72`); `0x80081E46`/`0x80081E60` one each (`0x8008180A`, `0x8008182A`);
  `0x80081862` (name search) two (`0x8008155E`, `0x80081572`). **All static callers
  lie in the card-task chain `0x800813D0`→`0x8008146A`→…** `[code]`; computed calls
  are not excluded `[unknown]`.
- Serial task entry `0x80082898`; its record handler `0x800835C6` is `ST RP,@-R15`,
  `ENTER #0x004`, `LEAVE`, `LD @R15+,RP`, `RET` — empty `[code]`.
  `[doc claim]` `docs/RESIDENT-CODE.md:103-107`: command numbers below 3 with a
  one-byte checksum, moving small RAM buffers; "The flash routines are called only
  from the card task, so no flash path from the serial link was found"; the other
  end of the link `[unknown]`.
- Main disassembly has **zero** occurrences of `0xDFFFC` and exactly **2**
  occurrences of `0x00197C32` — `0x389678 LDI:32` and `0x38967E CALL @R12` — i.e.
  the only static reference to the updater core is the pointer-word/menu chain
  `0x438DFC`→`0x389676` `[code]`. `[doc claim]`
  `docs/BOOT-AND-RECOVERY.md:240-252` names the PTP table `0x356968`-`0x356FE3`,
  dispatcher `0x20C294`, service gate `0x20B714`, and six commands with static
  flash-write chains (`FC31`, `FC32`, `FCC1`, `FC94`, `FD63`, `FD80`); it also says
  "No static reference found from any PTP handler to the updater `0x197C32` …
  computed calls not excluded" `[code]`. `[doc claim]`
  `docs/SAFETY-HEADROOM-AUDIT.md:257-258` ties `0xFC32`/`0x2072E0` to settings-flash
  writes at `0xD40000`/`0xD60000` outside the update image.

**What would have to be true on the camera**: a command would have to reach the
resident flash routines or the main updater by a path not statically visible;
**no such path is code-proven here** `[unknown]`, and absence is not claimed
(computed calls, unnamed USB commands, a serial peer) `[unknown]`.

**Risk** `[code]`: a settings-flash write path (`0xFC32`/`0x2072E0`, `[doc claim]`)
is outside the `R830`/updater image ranges `0x40000`-`0xDFFFF` and
`0x100000`-`0xCBFFFF`, so an `R830` reflash does not cover it `[code]`;
`L830` and `R830` risks apply only if a command were proven to reach those routines
`[unknown]`. **Status**: `[unknown]` for serial/USB-to-flash-recovery; settling trace
in §3.

---

### (v) Software reset from the main program with some state

Verified here `[code]`: `d3200-b1-full.asm` contains **no** `RESET` mnemonic; no
static jump/call to `0xE0000`; the only `0xE0000` literal is `0x15BCDC LDI:20
#0xE0000,R5` passed as an argument to `0x15BA1E` at `0x15BCE0` (a data/table
routine, not a jump). `docs/RECOVERY-PIN.md:70-80` `[code]` lists the main program's
port-byte accesses: one boot `STB 0x00` to `0x50000119` at `0x4086A`, 12
`BTSTL #0x2` sites testing bit **1** (`0x02`), and bit ops toggling only `0x01` and
`0x20`; **no proven single-bit write changes `0x02` or `0x04`**, so the main program
does not control bit 2 `[code]`. `0x50000219` = `0xF8` (resident `0xE023E`/`0xE0240`)
and `0x79` (main boot `0x40874`, resident `0xE0AA4`), bit 2 clear in both `[code]`;
whether `0x50000219` really is the direction register on the D3200 (the emulator's
`ExpeedPinIoListener` is D5100-specific, port `0x19` unmodelled) `[unknown]`
(`docs/RECOVERY-PIN.md:112-129`).

**What would have to be true on the camera**: a software-triggered reset would have to
re-enter `0xE0000` with bit 2 of `0x50000119` = 0 or `[0xDFFFC] = 0xFFFFFFFF`, since
those are the only gates at `0xE028C`/`0xE029C` `[code]`. **No code-proven software
action changes either gate** `[unknown]`; computed calls, `INT #0x40` service
semantics, watchdog/hardware fallback and interrupt-vector paths are not settled
`[unknown]`.

**Risk** `[code]`: even if such a reset existed, the resident branch leads to the
same unconfirmed erase/write card chain (§1(ii)); `[unknown]` power-loss window and
bricking if the main program is dead. **Status**: `[unknown]` (agent C covers the
reset chain); settling trace in §3.

---

### (vi) A patch/value that makes the main program unusable while `[0xDFFFC]` stays written

**Does it reach the loader?** `[code]`: **No loader entry exists on that path in the
reset code.** With bit 2 = 1 and `[0xDFFFC]` != `0xFFFFFFFF`, `0xE029E JMP @R1`
jumps to the vector value (stock `0x00040000`); there is no checksum, CRC, signature
or main-program read anywhere in `0xE0000`-`0xE029E` (the only flash load is
`0xE0292`) `[code]`. The resident copy blocks at `0xE0AEA`-`0xE0BFA` and
`JMP 0x800802EE` are on the `0xE02A0` branch only `[code]`. `[emulator]`
`ResetBranchProof` row 3 (`0xA4` + `0x00040000` → PC `0x00040000`) confirms the
jump destination on real resident bytes `[emulator]`. `[doc claim]`
`docs/RESIDENT-CODE.md:21`: "The main program is never verified (no checksum, CRC or
signature)"; `docs/BOOT-AND-RECOVERY.md:206-218` `[code]`/`[unknown]`: no CRC call in
boot region `0x40000`-`0x40DFD`, 13 `CALL 0x1A09C8` sites total, boot-time
verification `[unknown]`.

`[code]` patch-DB facts: 99 patch sets, 976 changes, **all `file_idx=1`**,
`file_offset` `0x210DA`-`0x955E21` → `mem` `0x610DA`-`0x995E21`; MAIN24 = 130
sites; **23** inside the settings default copy `0x296C00`-`0x2AF2F0`, which has a
proven start-up reader (`0x40F02` task table `0xD3468`; task 27 word `0xD3754` =
`0x00100108`; `0x100230 CALL @R12 ; 0x001977F8`; `0x1977FE LDI:32 #0x296C00,R10`;
DMA-queue calls `0x1978CA`/`0x1978EA` to `0x243D8C`) `[code]`. All patch sites lie
inside the ranges both writers rewrite (`0x40000`-`0xDFFFF`,
`0x100000`-`0xCBFFFF`) `[code]`. Whether the branch conditions along any of these
chains are ever true `[unknown]` (`docs/BOOT-AND-RECOVERY.md:326`).

**What would have to be true on the camera**: `[0xDFFFC]` written (stock
`0x00040000`), bit 2 = 1 at `0xE028C`, and then a hardware/kernel path back into
`0xE02A0` that is not in this reset code `[unknown]` (watchdog, interrupt vector,
second CPU, chip-select/power action — none code-proven here).

**Risk** `[code]`: the patched main program is the only code containing the
menu-driven updater (`0x197C32`-`0x199FFF`, sole static reference `0x389678`) and
the boot copy of the flash writer (`0x40A00`/`0x40A0A`); `[doc claim]`
`docs/BRICK-SAFETY.md:236-240` and `docs/SAFETY-HEADROOM-AUDIT.md:238-254` state the
project convention to assume no recovery without hardware tools if the main program
cannot reach the menu, and that one stock reflash from a patched state worked
`[camera]` (`docs/KNOWLEDGE-MAP.md` §13). **Bricking if the main program is dead is
`[unknown]`**, not a code proof `[unknown]`; **power-loss window**, **data loss** and
**L830 risk** as in §1(ii). **Status**: reset-flow exclusion `[code]`/`[emulator]`;
any alternative way back `[unknown]` (computed calls are not proof of absence).

---

### (vii) What a values-only patch can and cannot guarantee — `[doc claim]`, not proof

`[doc claim]` `docs/BRICK-SAFETY.md:9-23`, §0 "The one rule":

> **A patch may only change values the firmware *reads*. It may never change how the
> firmware *branches*, and never anything in the boot block.**
> If a change would alter a jump target, an instruction opcode, a register field, an
> interrupt vector, or any byte in block0 — **do not make it**. That is the entire brick
> boundary.
> Everything else (table constants, immediates, window sizes, bitrates, geometry) is a
> runtime value. A wrong runtime value gives a black frame, a refused recording, or a
> hung Live View — all cleared by a power cycle. None of those is a brick. A wrong
> control-flow change can execute data as code or loop forever and hang the CPU.
>
> **Correction 2026-12-26:** "All cleared by a power cycle. None of those is a brick"
> is too strong. It is not proven for data read at start-up, by the menu, the card
> driver or the updater (see the correction at the end of this file). Treat such a
> change as able to make the camera unrecoverable. The rules in this file are
> unchanged.

`[doc claim]` correction at the end (`docs/BRICK-SAFETY.md:234-242`): the updater is
in block1, block0 is MIPS code for the second processor, "if a flash leaves the main
program unable to start as far as the menu, **assume the camera cannot be recovered
without hardware tools**", and "These rules are project conventions. Nothing in the
file format or the tools enforces them: `verify-image.py` does not check for opcode,
register, branch or boot-block changes … Passing it does not prove a build is
values-only or will start". `[doc claim]` `docs/PARKED-OPTIONS.md:25-26`: "Any code
change: recovery from a main program that cannot reach the menu is not proven".

**What the code does prove about the guarantee** `[code]`: the patcher's gates
(`docs/BRICK-SAFETY.md:118-126` `[doc claim]`; `tools/d3200-0104-patches.json`
byte data `[code]`) are byte-level: all sites in block1, all `orig` byte strings match
the decoded image for MAIN24 (0 mismatches, `[code]` verifications reported in
`docs/BOOT-AND-RECOVERY.md:315-318`), 23 sites inside a start-up-read range, and
no site in resident/boot/vector/header ranges (DB `mem` span `0x610DA`-`0x995E21`,
above boot region `0x40000`-`0x40DFD`, below `0xCBFFFF`) `[code]`. Byte-legal does
not prove start-up behaviour: `[doc claim]` `docs/SAFETY-HEADROOM-AUDIT.md:229-230`
"recomputing the CRC makes a corrupted instruction stream structurally valid — the
CRC is not a control-flow guard"; `[unknown]` which tables/settings are reached
before the menu (`docs/BOOT-AND-RECOVERY.md:149-155`).

**What would have to be true on the camera**: the patch must not stop the main program
before the `0x389676`/`0x38967E` updater call; **this is `[unknown]`** for any given
build `[unknown]`. `[camera]` one reflash from a patched state via the menu-driven SD
reflash succeeded; installed stock confirmed by USB read
(`docs/KNOWLEDGE-MAP.md` §13, `docs/SAFETY-HEADROOM-AUDIT.md:247-252` `[camera]`),
which proves recovery for a value patch that still reaches the menu, **not** for a
bad main program `[camera]`/`[unknown]`.

**Risk** `[code]`/`[doc claim]`: values-only patches do not touch the resident code or
the `0xDFFFC` vector `[code]`, so they cannot by themselves create the blank-vector
gate; a start-up-read value can be in the 23 settings-copy sites `[code]`;
**bricking if the main program is dead `[unknown]`**, with the `[doc claim]`
convention to assume no recovery without hardware tools; erase-without-confirmation,
data loss, L830 risk and power-loss window apply to any recovery attempt through the
card task `[code]`.

---

## (a) Proven facts about the recovery path

1. `[code]` `resident.bin` word at `0xFFFFC` = `0x000E0000`; `resident.asm`
   `0xE0000` sets stack/TBR/chip selects; `0xE026A`-`0xE029E` is the whole
   reset decision (bit 2 of `0x50000119`, then `[0xDFFFC]`), with exactly one flash
   load and no SD/card references.
2. `[code]` `[0xDFFFC]` stock value = `0x00040000`; blank (`0xFFFFFFFF`) or bit 2 = 0
   → `0xE02A0`; otherwise `0xE029E JMP @R1`. No checksum/CRC/signature of the main
   program in that path. `[emulator]` `ResetBranchProof` runs these four cases on
   real resident bytes; `[emulator]` `ResetCopyHarness` proves the `0x04` mask and Z.
3. `[code]` `0xE02A0` → `0xE0AEA`-`0xE0BEA` copy blocks → `0xE0BF2 MOV R0,TBR` →
   `0xE0BFA JMP 0x800802EE`; ramcode `0x800813D0` (`0xA908` B), ramdata
   `0x8008BCD8` (`0x528` B), kernel code `0x80080000`/`0x800800E0`, vectors/TBR
   `0x8008C200`.
4. `[code]` Card task `0x800813D0`→`0x800813E6`→`0x8008146A`; mount error
   `0x8008151C CMP #0x80001006,R1` / `0x8008151E BNE 0x80081552` (different error →
   file search); `0x80001006` gets one retry (`0x8008153A`); retry failure ends at
   `0x80081582` with no jump-to-main. `[code]` `0x800814A6`'s failure branch goes
   straight to `0x80081944`.
5. `[code]` `0x80081556` (`R830????.BIN` at `0x8008BCF4`) → `0x80081566` →
   `0x8008158A`; `0x8008156A` (`L830????.BIN` at `0x8008BCE4`) → `0x8008157A` →
   `0x8008173C`; else `0x8008157E CALL 0x80081944` (jump to `[0xDFFFC]` unless
   `0xFFFFFFFF`). `0x80081862` implements `?`-wildcard, upper-case name matching.
6. `[code]` `R830`: size exactly `0xC80000` (`0x800815A4`); erase `0xC0000`-
   `0xDFFFF`, `0x40000`-`0xBFFFF`, `0x100000`-`0xCBFFFF` (`0x80081660`,
   `0x80081686`, `0x800816A0`); write `0x100000` first (`0x800816BE`),
   `0x40000`-`0xDFFFF` last (`0x800816F0`); 3 attempts (`0x8008165A`,
   `0x80081720`); `0x20000` sectors and blank-check (`0x80081C04`, `0x80081D02`),
   halfword write + compare-after-write (`0x80081C5E`, `0x80081CC0`). No
   confirmation, no battery check, no second key, no content check besides size and
   read length (`0x8008163C`). `0xCC0000` and above outside all ranges.
7. `[code]` `L830`: size `0x20000` (`0x80081756`); erase `0xE0000` len `0x20000`
   (`0x800817FC`, via `0x80081E46`); write `0xE0000` len `0x20000` from
   `0x80800000` (`0x80081816`, via `0x80081E60`); 3 attempts (`0x800817F6`,
   `0x80081846`). No content check.
8. `[code]` Main updater: writer boot-copy `0x40A00`/`0x40A0A` (`0x1160` B from
   `0x455AC4`), handoff `0x19A01A`/`0x19A020`; first erase `0x456504` covers
   `0xDFFFC`; last write `0x4565EC`-`0x4565FA` writes `0xDFFFC`; 3 retries
   (`0x456502`, `0x456600`). Sole static reference to updater core `0x197C32` is
   `0x389678`.
9. `[code]` All static callers of the resident flash routines lie in the card-task
   chain; serial record handler `0x800835C6` is empty; main program does not write
   bit 2 of `0x50000119`; no `RESET` mnemonic and no static jump to `0xE0000` in
   main disassembly. Computed calls not excluded.
10. `[code]` Patch DB: 976 changes, all `file_idx=1`, `mem` `0x610DA`-`0x995E21`;
    MAIN24 130 sites, 23 in the settings default copy `0x296C00`-`0x2AF2F0` read by
    the start-up loader (`0x100230`→`0x1977F8`→`0x1977FE`).
11. `[camera]` On the running stock camera `0x50000119 = 0xA4` with nothing held;
    movie record clears bit 7; third pass (2026-12-27) tried full shutter, every
    mode dial position, lens release, flash pop-up and button pairs: **bit 2 stayed
    set**, no control that starts the loader has been found. No-card power-on with
    all controls held "did not leave camera dead". One stock reflash from a patched
    state via the menu-driven SD reflash worked (`docs/KNOWLEDGE-MAP.md` §13).

---

## (b) Risks, each with a code address

| risk | code address(es) | tag |
|---|---|---|
| erase-without-confirmation (no menu/prompt/second key on the card chain) | `0x80081566`→`0x8008158A`→`0x80081660`; card chain `0x8008146A`-`0x80081944` has no port input read | `[code]` |
| data loss: whole main program image erased/rewritten by raw `R830` | erase `0x80081660`, `0x80081686`, `0x800816A0`; writes `0x800816BE`, `0x800816F0`; updater `0x456504`-`0x4565FA` | `[code]` |
| data loss: `0xCC0000`+ settings area outside all `R830` ranges (so not restored by `R830`) | `0x800816A0` (max `0xCBFFFF`), `0x800816BE`, `0x800816F0` | `[code]` |
| `L830` overwrites the resident code with no content check | `0x80081756` size check only; `0x800817FC`, `0x80081816` write `0xE0000`-`0xFFFFF` | `[code]`; "never put one on a card" `[doc claim]` `docs/RESIDENT-CODE.md:95,250` |
| `R830` pattern searched before `L830` (so an `L830` file alone is enough to enter the resident writer) | `0x80081556` (`0x8008BCF4`) before `0x8008156A` (`0x8008BCE4`); matcher `0x800818C8` | `[code]` |
| power-loss window: sector containing `0xDFFFC` erased first, word written last | updater `0x456504` vs `0x4565EC`-`0x4565FA`; `R830` `0x80081660` vs `0x800816F0`-`0x80081704` | `[code]` for order; `[unknown]` for flash state after power loss |
| bricking if the main program is dead / no verification at reset | `0xE029E JMP @R1` with the only flash load at `0xE0292`; no CRC call in `0x40000`-`0x40DFD` | `[code]` for absence of check in this path; `[unknown]` for unrecoverability; `[doc claim]` `BRICK-SAFETY.md:239` |
| mount-error paths still reach flash / or end with no jump to main | `0x8008151E BNE 0x80081552`; `0x8008154A`-`0x80081550 BRA 0x80081582`; `0x800814AC CALL 0x80081944` | `[code]` |
| blank vector makes `0x80081944` a no-op; only flash routines or blink loops remain | `0x80081952 CMP2 #-1`, `0x80081954 BNE`, `0x80081956 BRA`; blink loops `0x800813EE`, `0x8008141C` | `[code]` |
| settings-flash writes outside the update image (USB service chain) | `0xFC32`/`0x2072E0`, `0xD40000`/`0xD60000` | `[doc claim]` `docs/SAFETY-HEADROOM-AUDIT.md:257-258` |
| no code-proven software control of the reset gate | `0x4086A` (boot `STB 0x00` to `0x50000119`), `0x50000219`=`0xF8`/`0x79`, `0xE028C`, `0xE029C` | `[code]` |

---

## (c) `[unknown]` + settling trace

| unknown | what would settle it (none performed here) |
|---|---|
| End-to-end recovery: does the resident kernel/card/flash chain work with a real card image? | `[emulator]` run the three REALOS tasks with stubbed `sys_*` services, SD host, FAT image and flash model; log every port read and flash command (existing harnesses have no kernel, DMA, external interrupts, real flash/SD, serial peer). |
| Does the routine work on the camera? | `[camera]` a real reflash with stock `R830` — **flash risk: erases the main program without confirmation** (`docs/RESIDENT-CODE.md:130`); not performed. |
| Flash state after power loss at each erase/write step; whether `[0xDFFFC]` can be left blank by an interrupted update | `[emulator]` flash model with power cut at each step of `0x456504`-`0x4565FA` / `0x80081660`-`0x80081704`; `[camera]` hardware-traced erase/write sequence (`docs/BOOT-AND-RECOVERY.md:218`). Not performed. |
| Which error value "no card" / "different error" gives; whether 0x80001006 is that value | agent B's trace; `[emulator]` stubbed SD host returning each error into `0x800814D0`/`0x8008151C`; `[camera]` no-card power-on with a read of the loader state (no USB performed). |
| Source/level of bit 2 of `0x50000119` at **power-on**; whether any control clears it | `[camera]` clean USB read of `0x50000118`-`0x5000011B` while each control is held and at power-on, after confirming the read command accepts I/O addresses; `[doc claim]` hardware pin-mux manual/schematic (`docs/RESIDENT-CODE.md:126-129`, `docs/RECOVERY-PIN.md:258-269`). |
| Whether the FR CPU fetches its reset word from `0xFFFFC` on reset; what bit 7 of `0x50000102` drives | hardware/boot-ROM documentation or a kernel/DMA-capable emulator with a D3200 port model; `[camera]` pin measurement during reset (`docs/RESIDENT-CODE.md:25-27`, `docs/RECOVERY-PIN.md:183-188`). |
| Any serial/USB service command reaching the resident flash routines or the main updater; computed calls (e.g. `0x800832CE CALL @R0`, `167` computed-call targets in the card/FAT region) | `[code]` static analysis including kernel `0x80080000`-`0x800813D0`, `0x8008C200` vectors and `0x802000F8` table; `[emulator]` full run with stubbed REALOS, SD and flash; `[camera]` service-command test (agent C covers). |
| Software reset from the main program with state that changes the gates; watchdog/hardware fallback | `[emulator]` kernel/interrupt/DMA-capable emulator with port model; `[camera]` USB read of `0x50000119` and TCB state after power-on (not performed). |
| Whether a bad-but-written main program ever reaches the loader (e.g. watchdog, second CPU, vectors) | `[emulator]` full reset-to-menu run with a deliberately broken main image; `[camera]` test with **flash risk** (not performed). |
| Whether the 23 settings-copy patch bytes (or any value patch) are read before the menu, and whether branch conditions on those chains are true | `[camera]` USB read of `0x9D979D64`/`0x9D264000`-`0x9D265FFF` after power-on without the menu (never with ids ≥53 installed); `[emulator]` kernel/DMA-capable emulator (`docs/BOOT-REACH-MAP.md` §4 U4–U13). |
| Whether the camera checks CRCs at update or boot | `[camera]` test with a deliberately bad CRC (not performed); trace each `0x1A09C8` caller's buffer arguments. |
| `[emulator]` model limit: `ExpeedPinIoListener` is D5100-specific (14 ports), port byte `0x19` unmodelled | a D3200 port/device model in the emulator plus hardware manual. |

---

## (d) Strict-rule status of "no button needed" as an answer

`[unknown]`. The code proves **two** software gates (`0xE028C BEQ 0xE02A0` for bit 2
= 0; `0xE029C BEQ 0xE02A0` for `[0xDFFFC] == 0xFFFFFFFF`) `[code]`/`[emulator]`, and
proves the blank-vector gate leads to the card/flash chain `[code]`. It does **not**
prove that either gate is reachable on the camera without a control: `[camera]` no
control that clears bit 2 has been found (`docs/RESIDENT-CODE.md:141-143`); the
power-on value of that port is not measured `[unknown]`; `[0xDFFFC]` is written in
the last step of both writers and its blank state after an interruption is `[unknown]`;
no software action that changes either gate was found, with computed calls not
excluded `[unknown]`. The `[doc claim]` convention
(`docs/BRICK-SAFETY.md:239`, `docs/BOOT-AND-RECOVERY.md:396-399`) is to assume no
recovery without hardware tools if the main program cannot reach the menu — an
assumption, not a proof of unrecoverability and not a proof of an alternative.
**This file recommends no procedure and does not claim recovery is possible.**

---

## Summary (<=300 words)

`[code]` `0xFFFFC` = `0x000E0000`; the reset decision `0xE026A`-`0xE029E` reads only
bit 2 of `0x50000119` and `[0xDFFFC]` (194 instructions, one flash load, no SD/card
reference). Blank vector or bit 2 = 0 → `0xE02A0` → copy blocks `0xE0AEA`-`0xE0BEA`
→ `JMP 0x800802EE`; otherwise `0xE029E JMP @R1` with no checksum. `[emulator]`
`ResetBranchProof`/`ResetCopyHarness` confirm the branch destinations and `0x04` mask
on real resident bytes; harnesses are isolated, with no kernel/SD/flash.
`[code]` card task `0x8008146A`: mount error `0x8008151C` compares `0x80001006`;
`0x8008151E BNE 0x80081552` sends other errors to file search, equal gets one retry
whose failure ends the task at `0x80081582`. `0x80081556` finds `R830????.BIN`
(exact `0xC80000`) → `0x8008158A`: erase `0xC0000`-`0xDFFFF`, `0x40000`-`0xBFFFF`,
`0x100000`-`0xCBFFFF`; write `0x100000` first, `0x40000`-`0xDFFFF` last; 3 attempts;
no confirmation or content check. `L830` (`0x8008173C`) writes `0xE0000`-`0xFFFFF`
with no check. `[code]` main updater `0x456504` erases `0xDFFFC`'s sector first and
`0x4565EC`-`0x4565FA` writes it last; stock value `0x00040000`. `[code]` all static
callers of flash routines are in the card chain; serial handler `0x800835C6` empty;
sole static updater reference `0x389678`. `[code]` patch DB: all `file_idx=1`, 23
MAIN24 sites in the start-up-read settings copy. `[camera]` no control clears bit 2;
one menu-driven stock reflash from a patched state worked. `[doc claim]`
BRICK-SAFETY §0 plus its correction: values-only is a convention, not a guarantee.

**Key unknowns**: end-to-end card/flash run `[emulator]` with stubbed SD/flash;
`[camera]` test with flash risk (not performed); flash state after power loss; the
power-on port value and any bit-2 control; serial/USB/software-reset paths;
unrecoverability of a dead main program. "No button needed" is `[unknown]`.

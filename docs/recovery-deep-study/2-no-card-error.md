# Agent B — Which error does the card mount return with no card? (READ-ONLY STATIC TRACE)

Scope: agent B of 4 on "recovery explored deeper". Question answered by static trace of
the resident loader's card driver and by in-memory emulator runs of individual
decision/branch routines. No USB, no SD card, no builds, no flash, no commit/push.
No existing file modified; the only file created inside the repo is this one.
The Java harness was created and compiled only into
`%USERPROFILE%\AppData\Local\Temp\opencode\agentB-harness\`.

Tags: `[code]` = read from disassembly or bytes; `[emulator]` = emulator source or
a read-only in-memory emulator run of existing classes; `[camera]` = camera
observation; `[doc claim]` = taken from a repo document and not re-proven here;
`[unknown]` = not settled here, with what would settle it. No inferred causes or
predictions are offered as answers; computed calls are not treated as proof of absence.

Sources: `docs/RESIDENT-CODE.md` (§ "Card task 0x8008146A", "No-card power-on test"),
`docs/RECOVERY-PIN.md`, `docs/recovery-pin-study/3-ramcode-port-access.md`,
`docs/BOOT-AND-RECOVERY.md`,
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\ramcode.asm`
(`0x800813D0`-`0x8008BCD7`, 17,733 instructions), `ramcode.bin`, `ramdata.bin`
(run `0x8008BCD8`), `resident.asm`/`resident.bin` (`0xE0000`-`0xFFFFF`),
`%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`,
`tools/nikon-firmware-tools/Java/Emulator/` sources and `batch_build/classes` +
`NikonEmulator.jar`.

## 0. Context, verified where used

- `[code]` `resident.asm` `0x000E0B38` copies `0xA908` bytes from `0x000E254C` to
  `0x800813D0` (code), `0x000E0B5C` copies `0x528` bytes from `0x000E2024` to
  `0x8008BCD8` (data), `0x000E0B80` `0xE0` bytes from `0x000E0C54` to
  `0x80080000` (kernel tables), `0x000E0BA4` `0x12F0` bytes from `0x000E0D34` to
  `0x800800E0` (kernel code), `0x000E0BC8` `0x400` bytes from `0x000FFC00` to
  `0x8008C200` (TBR); `0x000E0BF4`/`0x000E0BFA` `JMP @R0` to `0x800802EE`.
- `[code]` The word table copied to `0x80080000` contains the task entry words
  `0x800813D0` (at file `0x000E0C74`), `0x80081968` (`0x000E0C8C`),
  `0x80082898` (`0x000E0CA4`) and `0x800803D8` (`0x000E0CC0`).
- `[doc claim]` `docs/RESIDENT-CODE.md`: "Initialise the card driver and mount
  `A:\`. Error `0x80001006` is retried once; if the retry fails, the task ends
  without jumping to main"; "the mount error handling continues for errors other
  than `0x80001006`; which error no card gives is unknown".
- `[camera]` Quoted camera fact (`docs/RESIDENT-CODE.md`, "No-card power-on test
  (2026-12-27)"): the owner reports "nothing" after holding controls while
  switching on without a card (list given: every button, shutter, lens release,
  three button pairs): the camera did not stay dead. This is used **only** as a
  quoted camera fact; no error value is inferred from it here.
- `[code]` `ramdata.bin` strings (run address = `0x8008BCD8` + file offset):
  `0x8008BCD8`/`0x8008BCDC`/`0x8008BCE0` = `"A:\"`; `0x8008BCF4` =
  `"R830????.BIN"`; `0x8008BCE4` = `"L830????.BIN"`; `0x8008BD04`,
  `0x8008BD18`, `0x8008BD1C` = `"A:"`; `0x8008BD08`, `0x8008BD10`,
  `0x8008BD20`, `0x8008BD28` = `"ATAM"`; `0x8008BD30` = `0x00000002`;
  `0x8008BD34` = a 0x1E-entry jump table of `0x80082812`/`0x80082822`
  pointers. `0xE0C1C` (copied to `0x80200000`) holds one driver descriptor:
  `0x8008BD28` ("ATAM"), then `0x8008219A`, `0x80082290`, `0x80082332`,
  `0x80082374`, `0x8008245C`, then zeros.
- `[emulator]` `FrInstructionSet.java` fixes the instruction semantics used
  below: `BTSTL #u4,@Ri` = `loadUnsigned8(Ri) & imm` with Z from that result
  (line 853-863); `BANDH #u4,@Ri` = byte `& ((imm<<4)+0x0F)` (line 790-799);
  `LSR2 #u4,Ri` = `reg >>> (imm+16)` (lines 262-274, 1609-1610); `BLT`/`BGE`
  use `(V ^ N)` (lines 1897-1925), i.e. signed comparison, so `0x8000....`
  values are negative.
- `[code]` `docs/recovery-pin-study/3-ramcode-port-access.md` already records 56
  port-block accesses and 270 function prologues in this file; the analysis
  below uses the same 270 `ENTER`-prologue function starts for the census.

## (a) Exact init / mount call chain from `0x8008146A`

`[code]` Address map (all addresses are run addresses in `ramcode.asm`):

| address | role |
|---|---|
| `0x800813D0` | task T1; calls `0x8008146A` at `0x800813E6` |
| `0x8008146A` | card/flash task body (the "card task" of the docs) |
| `0x80081E7C` | register device drivers; iterates `0x80200000` entries of `0x18` bytes; called at `0x8008148E` |
| `0x80081EB8` | register one driver by name; copies its five function pointers to a `0x20`-byte slot at `0x8020005C` |
| `0x80082026` | **card-driver init/open**: `strlen`/validate `"ATAM"`, `0x80082102` lookup, `CALL @R0` through slot+`0x10` (= `0x80082290`), stores slot+`0x14` into `0x80200054` and the returned handle into `0x80200058` |
| `0x800820A4` | card-driver close; `CALL @R0` through slot+`0xC` (= `0x8008219A`), called at `0x800814FE` |
| `0x800895C0` | FS init; called at `0x800814BE` and `0x80081526`; produces `0x80001004` at `0x800895D8` if `[0x80200034] != 0`; return value discarded by the task |
| `0x8008B3AA` | **mount routine**: called at `0x800814D0` (first, `"A:"` `0x8008BD1C`) and `0x80081540` (retry, `"A:"` `0x8008BD04`) |
| `0x8008B48C` | unmount `"A:"` (`0x8008BD18`), called at `0x800814E6` |
| `0x8008963A` | FS shutdown, called at `0x800814EE`; produces `0x80001005` at `0x8008964C`, `0x80005000` at `0x80089660` |
| `0x8008B08A` | volume-struct init, called by `0x8008B3FA`; produces `0x80002010` (`0x8008B0E4`, `0x8008B0FC`, `0x8008B112`), `0x80000900` (`0x8008B146`) |
| `0x8008B186` | volume/BPB geometry routine: calls `0x8008BB06` (device-info wrapper), dispatches via the `0x8008BF0C` jump table; produces `0x80002011`, `0x80005014`, `0x80006100`, and six `0x80001006` |
| `0x8008B008` | mount core (called by `0x8008B43A`); calls `0x8008BA8E` (device-read wrapper) and `0x8008A7F2` |
| `0x8008A7F2` (`[vol+0x33]` dispatcher), `0x8008A4EA`, `0x8008A66E`, `0x8008AACC`, `0x8008AC6E` | `0x8008A7F2` dispatches to `0x8008A4EA`/`0x8008A66E`, else `0x88000106`; `0x8008AACC`/`0x8008AC6E` are reached through the `0x8008BF0C` jump table at `0x8008B26A` |
| `0x80081944` | jump to `[0xDFFFC]` unless `0xFFFFFFFF`; called at `0x800814AC` and `0x8008157E` |
| `0x80081862` | name match / file search (called `0x8008155E`, `0x80081572`) |

`[code]` Call/return chain: `0x800813E6 CALL 0x8008146A` → `0x8008148E
CALL 0x80081E7C` → `0x80081E94 CALL 0x80081EB8` → `0x800814A2 CALL
0x80082026` → `0x8008207C CALL @R0` (computed, slot+`0x10` = `0x80082290`) →
`0x800814BE CALL 0x800895C0` → `0x800814D0 CALL 0x8008B3AA` (mount #1) →
`0x8008B3FA CALL 0x8008B08A`, `0x8008B430 CALL 0x8008B186`, `0x8008B43A
CALL 0x8008B008` → `0x8008B058 CALL 0x8008A7F2`, `0x8008B040 CALL
0x8008BA8E` (device-read wrapper). On a first-mount error:
`0x800814E6 CALL 0x8008B48C`, `0x800814EE CALL 0x8008963A`, `0x800814FE CALL
0x800820A4`, `0x80081512 CALL 0x80082026` again, then `0x8008151C CMP R1,R0`
with `R1 = 0x80001006` (`0x80081516`), and on equality `0x80081526 CALL
0x800895C0`, `STB #0x0B,@(0x0C, [0x80200058])` at `0x8008152E`, and
`0x80081540 CALL 0x8008B3AA` (mount #2, retry).

`[code]` The error-code producers are the routines above (see the census in §b
for every `LDI:32 #0x8000....` value and its site); the *only* caller that
checks for `0x80001006` and retries is the card task body at `0x80081514`-
`0x8008151E`, with the retry mount at `0x80081540` and the retry-result test at
`0x80081546`.

### ±20 instructions around each decision (verbatim disassembly)

`[code]` **Decision 1 — `0x800814A4` (driver-init result checked against 0)**
```
8008145C  9F8C 8008 32D8 LDI:32  #0x800832D8,R12
80081462  971C           CALL    @R12          ; 0x800832D8
80081464  9F90           LEAVE   
80081466  0781           LD      @R15+,RP
80081468  9720           RET     
8008146A  8FF0           STM1    (R8,R9,R10,R11)
8008146C  1781           ST      RP,@-R15
8008146E  0F02           ENTER   #0x008
80081470  9F88 8020 0058 LDI:32  #0x80200058,R8
80081476  9F89 5000 0100 LDI:32  #0x50000100,R9
8008147C  9F8A 8020 0054 LDI:32  #0x80200054,R10
80081482  9F8B 8020 003C LDI:32  #0x8020003C,R11
80081488  9F8C 8008 1E7C LDI:32  #0x80081E7C,R12
8008148E  971C           CALL    @R12          ; 0x80081E7C
80081490  9F84 8008 BD20 LDI:32  #0x8008BD20,R4
80081496  C005           LDI:8   #0x00,R5
80081498  8BA6           MOV     R10,R6
8008149A  8B87           MOV     R8,R7
8008149C  9F8C 8008 2026 LDI:32  #0x80082026,R12
800814A2  971C           CALL    @R12          ; 0x80082026
800814A4  A804           CMP     #0x0,R4
800814A6  E205           BEQ     0x800814B2
800814A8  A4C9           ADD     #0xC,R9
800814AA  8179           BANDH   #0x7,@R9
800814AC  D24B           CALL    0x80081944
800814AE  C004           LDI:8   #0x00,R4
800814B0  E068           BRA     0x80081582
800814B2  8B90           MOV     R9,R0
800814B4  A4C0           ADD     #0xC,R0
800814B6  9180           BORH    #0x8,@R0
800814B8  9F8C 8008 95C0 LDI:32  #0x800895C0,R12
800814BE  971C           CALL    @R12          ; 0x800895C0
800814C0  0485           LD      @R8,R5          ; 0x80200058
800814C2  04A6           LD      @R10,R6          ; 0x80200054
800814C4  9F84 8008 BD1C LDI:32  #0x8008BD1C,R4
800814CA  9F8C 8008 B3AA LDI:32  #0x8008B3AA,R12
800814D0  971C           CALL    @R12          ; 0x8008B3AA
800814D2  3FF4           ST      R4,@(R14,-0x004)
800814D4  2FF0           LD      @(R14,-0x004),R0
800814D6  A800           CMP     #0x0,R0
800814D8  E23C           BEQ     0x80081552
```

`[code]` **Decision 2 — `0x800814D6` (first mount result checked against 0)**
```
800814A2  971C           CALL    @R12          ; 0x80082026
800814A4  A804           CMP     #0x0,R4
800814A6  E205           BEQ     0x800814B2
800814A8  A4C9           ADD     #0xC,R9
800814AA  8179           BANDH   #0x7,@R9
800814AC  D24B           CALL    0x80081944
800814AE  C004           LDI:8   #0x00,R4
800814B0  E068           BRA     0x80081582
800814B2  8B90           MOV     R9,R0
800814B4  A4C0           ADD     #0xC,R0
800814B6  9180           BORH    #0x8,@R0
800814B8  9F8C 8008 95C0 LDI:32  #0x800895C0,R12
800814BE  971C           CALL    @R12          ; 0x800895C0
800814C0  0485           LD      @R8,R5          ; 0x80200058
800814C2  04A6           LD      @R10,R6          ; 0x80200054
800814C4  9F84 8008 BD1C LDI:32  #0x8008BD1C,R4
800814CA  9F8C 8008 B3AA LDI:32  #0x8008B3AA,R12
800814D0  971C           CALL    @R12          ; 0x8008B3AA
800814D2  3FF4           ST      R4,@(R14,-0x004)
800814D4  2FF0           LD      @(R14,-0x004),R0
800814D6  A800           CMP     #0x0,R0
800814D8  E23C           BEQ     0x80081552
800814DA  9F84 8008 BD18 LDI:32  #0x8008BD18,R4
800814E0  9F8C 8008 B48C LDI:32  #0x8008B48C,R12
800814E6  971C           CALL    @R12          ; 0x8008B48C
800814E8  9F8C 8008 963A LDI:32  #0x8008963A,R12
800814EE  971C           CALL    @R12          ; 0x8008963A
800814F0  9F84 8008 BD10 LDI:32  #0x8008BD10,R4
800814F6  C005           LDI:8   #0x00,R5
800814F8  9F8C 8008 20A4 LDI:32  #0x800820A4,R12
800814FE  971C           CALL    @R12          ; 0x800820A4
80081500  9F84 8008 BD08 LDI:32  #0x8008BD08,R4
80081506  C005           LDI:8   #0x00,R5
80081508  8BA6           MOV     R10,R6
8008150A  8B87           MOV     R8,R7
8008150C  9F8C 8008 2026 LDI:32  #0x80082026,R12
80081512  971C           CALL    @R12          ; 0x80082026
80081514  2FF0           LD      @(R14,-0x004),R0
80081516  9F81 8000 1006 LDI:32  #0x80001006,R1
8008151C  AA10           CMP     R1,R0
8008151E  E319           BNE     0x80081552
```

`[code]` **Decision 3 — `0x8008151C` (first-mount error compared with `0x80001006`)**
```
800814D4  2FF0           LD      @(R14,-0x004),R0
800814D6  A800           CMP     #0x0,R0
800814D8  E23C           BEQ     0x80081552
800814DA  9F84 8008 BD18 LDI:32  #0x8008BD18,R4
800814E0  9F8C 8008 B48C LDI:32  #0x8008B48C,R12
800814E6  971C           CALL    @R12          ; 0x8008B48C
800814E8  9F8C 8008 963A LDI:32  #0x8008963A,R12
800814EE  971C           CALL    @R12          ; 0x8008963A
800814F0  9F84 8008 BD10 LDI:32  #0x8008BD10,R4
800814F6  C005           LDI:8   #0x00,R5
800814F8  9F8C 8008 20A4 LDI:32  #0x800820A4,R12
800814FE  971C           CALL    @R12          ; 0x800820A4
80081500  9F84 8008 BD08 LDI:32  #0x8008BD08,R4
80081506  C005           LDI:8   #0x00,R5
80081508  8BA6           MOV     R10,R6
8008150A  8B87           MOV     R8,R7
8008150C  9F8C 8008 2026 LDI:32  #0x80082026,R12
80081512  971C           CALL    @R12          ; 0x80082026
80081514  2FF0           LD      @(R14,-0x004),R0
80081516  9F81 8000 1006 LDI:32  #0x80001006,R1
8008151C  AA10           CMP     R1,R0
8008151E  E319           BNE     0x80081552
80081520  9F8C 8008 95C0 LDI:32  #0x800895C0,R12
80081526  971C           CALL    @R12          ; 0x800895C0
80081528  0480           LD      @R8,R0          ; 0x80200058
8008152A  C0B1           LDI:8   #0x0B,R1
8008152C  C0CD           LDI:8   #0x0C,R13
8008152E  1201           STB     R1,@(R13,R0)
80081530  0485           LD      @R8,R5          ; 0x80200058
80081532  04A6           LD      @R10,R6          ; 0x80200054
80081534  9F84 8008 BD04 LDI:32  #0x8008BD04,R4
8008153A  9F8C 8008 B3AA LDI:32  #0x8008B3AA,R12
80081540  971C           CALL    @R12          ; 0x8008B3AA
80081542  3FF4           ST      R4,@(R14,-0x004)
80081544  2FF0           LD      @(R14,-0x004),R0
80081546  A800           CMP     #0x0,R0
80081548  E204           BEQ     0x80081552
8008154A  A4C9           ADD     #0xC,R9
8008154C  8179           BANDH   #0x7,@R9
8008154E  C004           LDI:8   #0x00,R4
80081550  E018           BRA     0x80081582
```

`[code]` **Decision 4 — `0x80081546` (retry-mount result checked against 0)**
```
8008150A  8B87           MOV     R8,R7
8008150C  9F8C 8008 2026 LDI:32  #0x80082026,R12
80081512  971C           CALL    @R12          ; 0x80082026
80081514  2FF0           LD      @(R14,-0x004),R0
80081516  9F81 8000 1006 LDI:32  #0x80001006,R1
8008151C  AA10           CMP     R1,R0
8008151E  E319           BNE     0x80081552
80081520  9F8C 8008 95C0 LDI:32  #0x800895C0,R12
80081526  971C           CALL    @R12          ; 0x800895C0
80081528  0480           LD      @R8,R0          ; 0x80200058
8008152A  C0B1           LDI:8   #0x0B,R1
8008152C  C0CD           LDI:8   #0x0C,R13
8008152E  1201           STB     R1,@(R13,R0)
80081530  0485           LD      @R8,R5          ; 0x80200058
80081532  04A6           LD      @R10,R6          ; 0x80200054
80081534  9F84 8008 BD04 LDI:32  #0x8008BD04,R4
8008153A  9F8C 8008 B3AA LDI:32  #0x8008B3AA,R12
80081540  971C           CALL    @R12          ; 0x8008B3AA
80081542  3FF4           ST      R4,@(R14,-0x004)
80081544  2FF0           LD      @(R14,-0x004),R0
80081546  A800           CMP     #0x0,R0
80081548  E204           BEQ     0x80081552
8008154A  A4C9           ADD     #0xC,R9
8008154C  8179           BANDH   #0x7,@R9
8008154E  C004           LDI:8   #0x00,R4
80081550  E018           BRA     0x80081582
80081552  A4C9           ADD     #0xC,R9
80081554  8179           BANDH   #0x7,@R9
80081556  9F84 8008 BCF4 LDI:32  #0x8008BCF4,R4
8008155C  8BB5           MOV     R11,R5
8008155E  D181           CALL    0x80081862
80081560  A804           CMP     #0x0,R4
80081562  E203           BEQ     0x8008156A
80081564  8BB4           MOV     R11,R4
80081566  D011           CALL    0x8008158A
80081568  E00C           BRA     0x80081582
8008156A  9F84 8008 BCE4 LDI:32  #0x8008BCE4,R4
80081570  8BB5           MOV     R11,R5
80081572  D177           CALL    0x80081862
80081574  A804           CMP     #0x0,R4
80081576  E203           BEQ     0x8008157E
```

`[code]` Exact constants and where they are set: `0x80001006` is loaded into
`R1` at `0x80081516` (`9F81 8000 1006`) and produced in R4 by ten `LDI:32
#0x80001006,R4` sites (`0x8008ABFA`, `0x8008AC46`, `0x8008ADBE`,
`0x8008ADF6`, `0x8008B32A`, `0x8008B33E`, `0x8008B34E`, `0x8008B35E`,
`0x8008B36E`, `0x8008B37E`). The other named constants appear in the census in
§b. The zero/success case sets no constant: `0x8008209A`,
`0x8008B080` and `0x8008B5F6` use `LDI:8 #0x00,R4`.

## (b) Where the no-card condition is detected, and what each path returns

### SD-host register map `[code]`

`[code]` Census of all 167 `LDI:32 #0x64000000,Rn` sites in `ramcode.asm`, by
immediate offset added to the base within the next three instructions:

| offset | address | sites | offset | address | sites |
|---|---|---|---|---|---|
| +`0x04` | `0x64000004` | 4 | +`0x28` | `0x64000028` | 7 |
| +`0x08` | `0x64000008` | 25 | +`0x2C` | `0x6400002C` | 25 |
| +`0x0C` | `0x6400000C` | 2 | +`0x30` | `0x64000030` | 23 |
| +`0x10` | `0x64000010` | 4 | +`0x34` | `0x64000034` | 3 |
| +`0x14` | `0x64000014` | 2 | +`0x38` | `0x64000038` | 46 |
| +`0x18` | `0x64000018` | 2 | +`0x40` | `0x64000040` | 1 |
| +`0x1C` | `0x6400001C` | 3 | +`0x24` (literal `#0x64000024`) | `0x64000024` | 10 |
| +`0x20` | `0x64000020` | 3 | no offset found | `0x64000000` | 7 |

`[code]` Helpers: `0x80087470` = read word (`R4 = [@R4]`), `0x80087486` =
write word (`[@R1] = R0`), `0x8008749A` = read-modify-AND, `0x800874B4` =
read-modify-OR.

### Card-detect bits and status flags `[code]` + `[emulator]`

- `[code]` Six reads of `0x64000024`: `0x800825BE`, `0x8008489A`, `0x80084B6E`,
  `0x80084CD2`, `0x80084E7C`, `0x80087890`. Five use the same idiom
  `LSL #15,R0; LSR2 #15,R0; CMP #1,R0`, which extracts bit 16 (`0x10000`) of
  the register. `[emulator]` Confirmed by running `0x800825B4` on synthetic
  register values (§d): `[0x64000024]=0x00010000` and `0xFFFFFFFF` give `R4=1`;
  `0`, `1`, `0x40000` give `R4=0`.
- `[code]` `0x800825B4` is the compact card-detect check: `LD @0x64000024`,
  `LSL #15`, `LSR2 #15`, `CMP #1`, `BEQ:D 0x800825CC` with delay slot
  `LDI:8 #1,R4`; fall-through `0x800825CA` sets `R4=0`. Called from
  `0x800822FA` (device-open chain).
- `[code]` A second card-present test uses bit 18 (`0x40000`): `0x80084A8C`-
  `0x80084AA4` reads `0x64000024` through `0x80087470` and
  `AND #0x40000,R0; BNE 0x80084AC4`; when the bit is clear it sets bits 0 and 1
  of status byte `0x8009551F` (`0x80084AB0`-`0x80084AB6`) and writes `0x10` to
  `0x8009551B` (`0x80084AB8`-`0x80084AC0`). `0x8008500C` also tests
  `0x10000` on `0x64000024` in the `0x80084FFA`-`0x8008502C` wait loop.
- `[code]` Status byte `0x8009551F`: bit 6 (`0x40`) is the "ready/initialised"
  flag (set at `0x80084B52`-`0x80084B58`, cleared at `0x80083792`-`0x80083798`
  by `AND #0xBF`); bits 0/1 are error flags (set at `0x80084AB0`-`0x80084AB6`,
  `0x80084CC4`-`0x80084CC6`, `0x80084E6E`-`0x80084E70`).
- `[code]` `0x800843AA` (called from `0x800822C4`, device-open chain) calls
  `0x80084784` and `0x80084A70` (card init), then reads `0x8009551F`: bit 0 set
  → `0xFFF20009` (`0x800843D0`); bit 6 clear → `0xFFF20003`
  (`0x800843E4`); else 0 (`0x800843EC`). `0x8008435E` repeats the same checks.
- `[code]` `0x80082290` (device open, reached by computed `CALL @R0` at
  `0x8008207C`) maps `0xFFF20003` → `0xFFFFFCD1` (`0x800822DA`),
  `0xFFF20009` → `0xFFFFFCCF` (`0x800822F0`), calls `0x800825B4` at
  `0x800822FA` and on `R4==0` stores `0xFFFFFCD1` (`0x80082300`), else calls
  `0x800825E6` (MBR read/parse) at `0x80082314` and returns its error, or 0.
- `[code]` `0x800825E6`: reads a 512-byte sector via `0x800845AA` into a
  0x200-byte aligned buffer (`0x80082620`-`0x80082646`); on read error sets
  `[handle+0x14]=0` and returns `0xFFFFFCCE` (`0x80082658`); checks bytes
  `0x55`/`0xAA` at offsets `0x1FE`/`0x1FF`, returning `0xFFFFFCC2`
  (`0x80082690`) if absent; parses the four partition entries at `0x1BE`, uses
  `0x8008BD30` (`=2`) as sector-size factor, and dispatches through the
  `0x8008BD34` jump table at `0x8008280E` on `[handle+0x0C]-1`; falls through
  to `0x80082822` returning 0.
- `[code]` Device-level media flags and errors: `0x80082374` (driver READ) tests
  `[handle+0x14]` at `0x800823A6`, returning `0xFFFFFC18` if zero
  (`0x800823AE`), retries up to 3 times via `0x800845AA` and returns
  `0xFFFFFCCE` (`0x8008244A`); `0x8008245C` (driver WRITE) mirrors it with
  `0x80084666` and returns `0xFFFFFCCD` (`0x80082532`). `0x800845AA` checks
  `0x8009551F` bit 6 and returns `0xFFF20001` (`0x800845E0`, `0x8008461E`,
  `0x8008463A`, `0x80084652`) or `0xFFF20006` (`0x800845CA`) on failure;
  `0x80084666` returns `0xFFF20002`/`0xFFF20004`/`0xFFF20006` similarly.
- `[code]` CMD/response handling and timeouts: command encodings are 32-bit
  words whose bits 24-29 hold the SD command index; `0x800868E2` extracts the
  index (`AND #0x3F000000`, `LSR2 #8`, store to `0x8009551E`) and writes the
  whole word to `0x6400000C` (`0x8008691C`-`0x8008692A`). Verified encodings
  `[code]`: `0x02090000` (CMD2, `0x800856F8`/`0x8008572A`),
  `0x081A0000` (CMD8, `0x80085B4A`), `0x123A0036` / `0x123A0037` (CMD18,
  `0x80086018`/`0x800860A0`), `0x371A0000` (CMD55, `0x80086292`),
  `0x29020000` (ACMD41, `0x800865D4`), `0x333A0010` (ACMD51, `0x80086760`),
  plus `0x0D1A0000`, `0x0D3A0010`, `0x01700032`, `0x01020000`, `0x031A0000`,
  `0x063A0010`, `0x061A0000`, `0x071B0000`, `0x09090000`, `0x0A090000`,
  `0x0CDB0000`, `0x101A0000`, `0x2A1A0000`, `0x193A0026`, `0x193A0027`,
  `0x0D3A0010`, `0x00700020`, `0x007F0021`, `0x01700022`, `0x01700012`,
  `0x007F0011`, `0x00700010`. `0x80086876` checks host-ready before a command;
  `0x800869AC` calls `0x8008480E` for the response; `0x8008480E` sets a timeout
  of `0x0BB8` (3000) or `0x03E8` (1000) depending on the encoding bits
  `0x32` (`0x8008482A`-`0x8008483C`), polls `[0x80095500] & 0xF1FF0000`,
  `[0x64000024]` bit 16 and the retry counter; `0x80084746` is the generic
  tick/timeout helper (`R4=0x3E8` limit at `0x80085018`, retry counter
  initialised to 2 at `0x80084FF4`); `0x80086AC0` checks the response. `0x80086934` writes to
  `0x64000034`; `0x80086A90`/`0x80086AA8` write halfwords to `0x64000004`
  and `0x64000006`.
- `[code]` `0x80082026` returns the driver-open error unchanged (`0x8008207E`-
  `0x80082088`); the card task's `0x800814A4 CMP #0,R4` is therefore the first
  consumer of any hardware-level no-card error, and no mount is attempted on
  that branch (`0x800814A8`-`0x800814B0` calls `0x80081944` and returns).
- `[code]` If the driver open returned 0, mount can encounter driver-level
  errors through the FS wrappers: `0x8008BA8E` maps a negative computed-call
  result to `0x80005011` (`0x8008BAB4`), `0x8008BAC2` → `0x80005010`,
  `0x8008BB06` → `0x80005012`; `[emulator]` this mapping was proven with a
  stub (§d). `0x8008B008` returns those as negative values (`CMP #0,R4; BLT
  0x8008B082` at `0x8008B044`) and `0x8008B3AA` returns them (`CMP #0,R8;
  BGE` at `0x8008B400`, `MOV R8,R4` at `0x8008B480`).

### `[unknown]` Which error value a no-card power-on actually returns

`[unknown]` The hardware value of `0x64000024` (bits 16/18), of the SD response
registers, and of the status byte `0x8009551F` at power-on with no card is not
measured here; hence which of the above paths fires, and thus which error value
`0x80082026` or `0x8008B3AA` returns with no card, is **not provable** by the
static trace alone. `[unknown]` What would settle it: (1) `[camera]` a USB
memory read of the mount error state / of `0x64000024` and `0x8009551F` with no
card inserted at power-on (after confirming the read command accepts I/O
addresses) — **not performed here**; (2) `[emulator]` an SD-host-capable
emulator run with a no-card model of `0x64000000`-`0x64000040`, the REALOS
kernel, `INT #0x40` services and the flash/SD DMA stub, logging the value in
`[R14-4]` at `0x800814D2`; (3) `[code]` resolving every computed call target
from the `0x80200000` driver table and `0x8008BD34`/`0x8008BF0C` jump tables
with a full dataflow proof.

### Census: all `LDI:32 #0x8000....` values in `ramcode.asm`, with callers

`[code]` 28 distinct constants, 96 `LDI:32` sites. "containing fn" = nearest
preceding `ENTER`-prologue function start of the 270 prologues; "callers" =
explicit `CALL 0x...` or `LDI:32 #...,Rn; CALL @Rn` sites of that function
(first 8 shown; `—` = no such static caller found, **computed call not
excluded**).

| constant | n | sites | containing fn | callers |
|---|---|---|---|---|
| `0x80000000` | 6 | `0x80083d92`, `0x80083da6`, `0x80083dbe`, `0x80083e94`, `0x800851b4`, `0x800852ea` | `0x80083d6c`, `0x80083dd4`, `0x8008514e`, `0x800852a2` | `0x80083e9e`, `0x80083fb8`, `0x80084b18`, `0x80084b4a` |
| `0x80000002` | 1 | `0x8008a174` | `0x80089de0` | `0x8008894e`, `0x80089264` |
| `0x80000010` | 9 | `0x80088e28`, `0x80089894`, `0x80089974`, `0x80089a36`, `0x80089b58`, `0x80089c02`, `0x80089d8c`, `0x80089f50`, `0x8008a0c2` | `0x80088da8`, `0x80089838`, `0x800899ac`, `0x80089b92`, `0x80089de0` | `0x8008894e`, `0x80089264`, `0x80089e8c`, `0x80089eaa`, `0x80089ec8`, `0x80089efa`, `0x80089f1a`, `0x80089f3a` |
| `0x80000030` | 3 | `0x800894c8`, `0x8008a1d0`, `0x8008a278` | `0x800893e4`, `0x8008a1a4`, `0x8008a21e` | `0x8008188e`, `0x80089340`, `0x8008935e`, `0x80089372`, `0x80089448`, `0x80089476`, `0x8008948a` |
| `0x80000061` | 1 | `0x8008aa72` | `0x8008aa42` | `0x8008a832` |
| `0x80000111` | 2 | `0x80088e0e`, `0x80088e32` | `0x80088da8` | — |
| `0x80000900` | 1 | `0x8008b146` | `0x8008b08a` | `0x8008b3fa` |
| `0x80000901` | 2 | `0x80087f68`, `0x80087fe8` | `0x80087ef6`, `0x80087f86` | `0x80088a22`, `0x80088dc6`, `0x80088e96`, `0x80088f9a`, `0x8008901c` |
| `0x80000903` | 2 | `0x80089218`, `0x80089390` | `0x80089198`, `0x800892cc` | `0x80081878` |
| `0x80000904` | 1 | `0x8008996c` | `0x80089838` | `0x80089e8c`, `0x80089ec8`, `0x80089efa`, `0x80089f3a`, `0x80089f9c`, `0x80089fe0` |
| `0x80001000` | 1 | `0x80089dfc` | `0x80089de0` | `0x8008894e`, `0x80089264` |
| `0x80001001` | 4 | `0x80089e50`, `0x8008a0a0`, `0x8008a122`, `0x8008b5e2` | `0x80089de0`, `0x8008b572` | `0x80087f16`, `0x80087f96`, `0x8008894e`, `0x800891c4`, `0x80089264`, `0x800896ae`, `0x8008b164`, `0x8008b3ea` |
| `0x80001003` | 2 | `0x8008b568`, `0x8008b5a4` | `0x8008b48c`, `0x8008b572` | `0x800814e6`, `0x80087f16`, `0x80087f96`, `0x800891c4`, `0x800896ae`, `0x8008b164`, `0x8008b3ea`, `0x8008b41e` |
| `0x80001004` | 1 | `0x800895d8` | `0x800895c0` | `0x800814be`, `0x80081526` |
| `0x80001005` | 4 | `0x8008964c`, `0x8008b3c2`, `0x8008b4ac`, `0x8008b53a` | `0x8008963a`, `0x8008b3aa`, `0x8008b48c` | `0x800814d0`, `0x800814e6`, `0x800814ee`, `0x80081540` |
| `0x80001006` | 11 | `0x80081516`, `0x8008abfa`, `0x8008ac46`, `0x8008adbe`, `0x8008adf6`, `0x8008b32a`, `0x8008b33e`, `0x8008b34e`, `0x8008b35e`, `0x8008b36e`, `0x8008b37e` | `0x8008146a`, `0x8008aacc`, `0x8008ac6e`, `0x8008b186` | `0x800813e6`, `0x8008b278`, `0x8008b280`, `0x8008b430` |
| `0x80002000` | 4 | `0x80087e22`, `0x80087e4c`, `0x800890d2`, `0x800890f2` | `0x80087df2`, `0x800890a2` | `0x80088b22`, `0x80088bce`, `0x80088c6e`, `0x80088d48`, `0x800892e8`, `0x800893fe`, `0x80089574` |
| `0x80002001` | 2 | `0x80087e0a`, `0x800890ba` | `0x80087df2`, `0x800890a2` | `0x80088b22`, `0x80088bce`, `0x80088c6e`, `0x80088d48`, `0x800892e8`, `0x800893fe`, `0x80089574` |
| `0x80002010` | 20 | `0x800881ec`, `0x80088440`, `0x800884e6`, `0x80088a56`, `0x80088a64`, `0x80088a7c`, `0x80088a8c`, `0x80088a98`, `0x80088ba2`, `0x80088d22`, `0x80088d88`, `0x80088d90`, `0x80088d98`, `0x80088da0`, `0x80088e62`, `0x80088f68`, `0x80089300`, `0x8008b0e4`, `0x8008b0fc`, `0x8008b112` | `0x80088196`, `0x80088342`, `0x800884ca`, `0x800889f4`, `0x80088afe`, `0x80088c4c`, `0x80088d2a`, `0x80088da8`, `0x80088e6a`, `0x800892cc`, `0x8008b08a` | `0x800815ec`, `0x8008161e`, `0x80081796`, `0x800817c0`, `0x80088386`, `0x800883da`, `0x800884a8`, `0x800884de` |
| `0x80002011` | 5 | `0x8008b20a`, `0x8008b21e`, `0x8008b236`, `0x8008b248`, `0x8008b2ee` | `0x8008b186` | `0x8008b430` |
| `0x80005000` | 2 | `0x80088b3c`, `0x80089660` | `0x80088afe`, `0x8008963a` | `0x800814ee`, `0x8008161e`, `0x800817c0` |
| `0x80005001` | 6 | `0x800898fc`, `0x80089942`, `0x80089a9e`, `0x80089ae4`, `0x80089c88`, `0x80089cfe` | `0x80089838`, `0x800899ac`, `0x80089b92` | `0x80089e8c`, `0x80089eaa`, `0x80089ec8`, `0x80089efa`, `0x80089f1a`, `0x80089f3a`, `0x80089f9c`, `0x80089fbe` |
| `0x80005010` | 1 | `0x8008baf8` | `0x8008bac2` | — |
| `0x80005011` | 1 | `0x8008bab4` | `0x8008ba8e` | `0x800880f6`, `0x80089754`, `0x800897c4`, `0x8008a56a`, `0x8008a5e2`, `0x8008a6ee`, `0x8008a766`, `0x8008a976` |
| `0x80005012` | 1 | `0x8008bb2c` | `0x8008bb06` | `0x8008b1ec` |
| `0x80005013` | 1 | `0x80088b4e` | `0x80088afe` | `0x8008161e`, `0x800817c0` |
| `0x80005014` | 1 | `0x8008b288` | `0x8008b186` | `0x8008b430` |
| `0x80006100` | 1 | `0x8008b29e` | `0x8008b186` | `0x8008b430` |

`[code]` Where `0x80001006` is produced (exact conditions in the disassembly):
`0x8008ABFA` (BPB `[vol+0x31]==0`), `0x8008AC46` (root-cluster count out of
range `0x0FFF5`), `0x8008ADBE` (`[vol+0x31]==0`), `0x8008ADF6`
(`[vol+0x58] < 0x0FFF5` fails), and the six checks in `0x8008B186` at
`0x8008B32A` (`[vol+0x34] != [vol+0x24]`), `0x8008B33E`, `0x8008B34E`,
`0x8008B35E`, `0x8008B36E` (four `BNC` range checks against `[vol+0x48]`
etc.) and `0x8008B37E` (`[dev+0x31]==0`). `[code]` The same constant appears
23 times in `d3200-b1-full.asm` in the main firmware's FS region (e.g.
`0x00266490`, `0x002664BA`), with the same two conditions
(`LDUB @(R14,-0x01)` zero, cluster count `> 0x0FFF5`) — a matching FS library,
not a hardware error producer.

`[code]` Additional (negative, non-`0x8000....`) error constants produced by the
card driver, 45 distinct values / 97 `LDI` sites when scanning
`#0xFFFFF...`, `#0xFFF2....`, `#0x8800....`: `0xFFF20001` (4),
`0xFFF20002` (4), `0xFFF20003` (3), `0xFFF20004` (1), `0xFFF20006` (2),
`0xFFF20009` (3), `0xFFF2000A` (2), `0xFFFFFC18` (2), `0xFFFFFC78` (1),
`0xFFFFFC79` (3), `0xFFFFFC7A` (1), `0xFFFFFC7B` (8), `0xFFFFFCC2` (1),
`0xFFFFFCCD` (1), `0xFFFFFCCE` (2), `0xFFFFFCCF` (1), `0xFFFFFCD1` (2),
`0xFFFFFCD4` (1), `0xFFFFFCDC` (2), `0xFFFFFCDE` (1), `0xFFFFFCDF` (7),
`0xFFFFFDC8` (1), `0x88000104`, `0x88000105`, `0x88000106` (4),
`0x88000107`, `0x88000108`, plus 15 `0xFFFFFExx` BPB-offset constants and
mask/delay constants `0xFFFFFF00` (2), `0xFFFFFF3F` (1), `0xFFFFFF56` (11),
`0xFFFFFF58` (2), `0xFFFFFF7F` (1), `0xFFFFFEFF` (1). `[unknown]` The meaning
of each of these as a REALOS/FS status text is not looked up here.

## (c) ALL mount error codes the card task handles, and what happens for each

`[code]` The card task `0x8008146A` never compares the mount result with an
error constant other than `0x80001006`; its decisions are
`CMP #0,R4` (`0x800814A4`, driver open), `CMP #0,R0` (`0x800814D6`, first
mount), `CMP R1,R0` with `R1=0x80001006` (`0x8008151C`), and `CMP #0,R0`
(`0x80081546`, retry mount). Therefore "handles" means: zero / `0x80001006` /
any other nonzero value. The four cases, proven from the disassembly:

| mount result | branch | what happens `[code]` |
|---|---|---|
| `0` from first mount (`0x800814D6 BEQ 0x80081552`) | success | `0x80081552` LED off → `CALL 0x80081862` (`R830????.BIN`); if found `CALL 0x8008158A` (flash), else `CALL 0x80081862` (`L830????.BIN`); if found `CALL 0x8008173C`, else `CALL 0x80081944` = jump to `[0xDFFFC]` unless `0xFFFFFFFF`, then `R4=0` and `RET` at `0x80081588` |
| `0x80001006` from first mount (`0x8008151E BNE` not taken) | retry once | common error handling first: `0x8008B48C` unmount `"A:"`, `0x8008963A` FS shutdown, `0x800820A4` driver close, `0x80082026` driver open again (its result is **not checked**); then `0x800895C0` FS init, `STB #0x0B,@(0x0C,[0x80200058])`, second mount `0x8008B3AA` with `"A:"` `0x8008BD04` at `0x80081540` |
| any other nonzero first-mount error (`0x8008151E BNE 0x80081552`) | continue | the same four common error-handling calls run, then jump directly to `0x80081552` (file search as above, ending in `CALL 0x80081944` if no file). No `0x800895C0` re-init is called on this branch, and `0x8008963A` has stored 0 into `0x80200034` at `0x80089698` |
| `0` from retry mount (`0x80081548 BEQ 0x80081552`) | success after retry | `0x80081552` file search → flash or `CALL 0x80081944` |
| nonzero from retry mount (`0x8008154A`) | end branch without jump to main | LED off, `R4=0`, `BRA 0x80081582` → `LEAVE`/`LD @R15+,RP`/`LDM1`/`RET` back to `0x800813E8` in T1; `0x800813E8 CMP #1,R4` (R4=0) → `0x800813EC` → `0x800813EE` fast-blink loop (`LDI:20 #0x1F4` at `0x800813F4`/`0x80081406`) |

`[code]` Also relevant, before any mount: if the driver-init `0x80082026`
returns nonzero, `0x800814A6 BEQ` is not taken and `0x800814AC CALL
0x80081944` jumps to main (no mount attempted, no file search).

`[code]` `0x80081944` reads `[0xDFFFC]` at `0x80081948`-`0x8008194C`; if it is
`0xFFFFFFFF` (`CMP2 #-1`, `BNE 0x80081958` not taken) it just returns;
otherwise `ANDCCR #0xEF`, `LD @(R14,-4),R4`, `CALL 0x8008192E` → `JMP @R4` at
`0x8008193A` with PS=0 (`0x80081934`-`0x80081938`).

`[code]` Enumerating by constant: `0x80001006` is the only error code that
triggers a retry; `0x80001005` (`0x8008B3C2`, `0x8008B4AC`, `0x8008964C`),
`0x80001003`, `0x80001001`, `0x80001004`, `0x80002010`, `0x80002011`,
`0x80005010`-`0x80005014`, `0x80006100`, `0x80000900`-`0x80000904`,
`0x80000000`-`0x80000111`, `0x88000106`, the `0xFFFFFCxx`/`0xFFF2xxxx`
driver codes, and any other nonzero value all take the
"other nonzero → continue to file search → (no matching file) `CALL
0x80081944`" path. `[code]` That is the complete set of error codes the mount
can produce from the census; the task does not distinguish them individually.

`[unknown]` What `0x80081862` (file search) returns when the FS has been shut
down by `0x8008963A` along the "other nonzero" path, and whether any computed
call in `0x8008B5B6`/`0x80089198`/`0x800893E4` changes that outcome — not
settled here. `[emulator]`/`[code]` What would settle it: a full run with
stubbed FS state and SD host, or resolution of those computed targets; a
camera USB read of the resulting state. `[unknown]` Whether `[0xDFFFC]` is
`0xFFFFFFFF` in the no-card power-on case — not measured here.

## (d) Emulator proofs, stubs, and limits

`[emulator]` Harness: `%USERPROFILE%\AppData\Local\Temp\opencode\agentB-harness\NoCardMountErrorProof.java`,
compiled with `javac -cp .../batch_build/classes;.../NikonEmulator.jar -d
%USERPROFILE%\AppData\Local\Temp\opencode\agentB-harness`, run with
`NoCardMountErrorProof ramcode.bin ramdata.bin`. It loads `ramcode.bin` at
`0x800813D0` and `ramdata.bin` at `0x8008BCD8` into an in-memory
`DebuggableMemory`, maps `0x80080000`, `0x800A0000`, `0x80200000`,
`0x64000000`, `0x50000000`, `0x9D380000`, `0x000D0000` as readable/writable/
executable, sets SP=`0x9D390000`, RP=`0x9D380020`, and uses
`BreakPointCondition` + `FrEmulator.onClockTick()` to stop on exact PCs.
Stubbed: no kernel, no `INT #0x40`/REALOS services, no DMA, no external
interrupts, no real SD host or flash; `0x64000024`, `0x80200000` RAM tables,
R14 frame pointer, `[R14-4]` error value and the computed device-read target
are synthetic; all other registers cleared. Only the instruction sequences
listed below are executed; everything outside them is stubbed or untouched.

`[emulator]` (1) `0x80081514` with `[R14-4]` = synthetic first-mount error,
breakpoints `0x80081520` and `0x80081552`:

| error | PC reached |
|---|---|
| `0` | `0x80081552` |
| `0x80001006` | `0x80081520` |
| `0x80001005`, `0x80005011`, `0x80002010`, `0xFFFFFCD1`, `0x80001003` | `0x80081552` |

`[emulator]` (2) `0x80081544` with `[R14-4]` = synthetic retry result,
breakpoints `0x8008154A` (fail) / `0x80081552` (continue): `0` →
`0x80081552`; `0x80001006` and `0xFFFFFCD1` → `0x8008154A`.
`[emulator]` (3) `0x800814A4` with synthetic `R4`, breakpoints
`0x800814A8` / `0x800814B2`: `0` → `0x800814B2`; `0x80001006` and
`0xFFFFFCD1` → `0x800814A8`. `[emulator]` These three runs prove that only
`0x80001006` selects the retry branch and that all other nonzero values select
the continue/jump-to-main branch, for the executed instructions.

`[emulator]` (4) `0x800825B4` with synthetic `[0x64000024]`, breakpoint
`0x800825CC` (LEAVE), reading R4:

| `[0x64000024]` | R4 | `[0x64000024]` | R4 |
|---|---|---|---|
| `0x00000000` | 0 | `0x00040000` | 0 |
| `0x00000001` | 0 | `0x00030000` | 1 |
| `0x00010000` | 1 | `0xFFFFFFFF` | 1 |
| `0x00010001` | 1 | | |

`[emulator]` This proves `LSL #15` + `LSR2 #15` extracts bit 16 of
`0x64000024` (consistent with `FrInstructionSet.lsr2u4RiSimulationCode`).

`[emulator]` (5) Signed propagation: `0x8008B400` with `R8=0x80005011` →
PC `0x8008B404` (error-return path), with `R8=0` or `0x7FFFFFFF` →
`0x8008B418`; `0x8008B044` with `R4=0x80005011` → `0x8008B082` with
`R4=0x80005011`, with `R4=0` or `0x7FFFFFFF` → `0x8008B048`. So a
`0x8000....` FS error constant is treated as negative by `BGE`/`BLT` and
returned unchanged.

`[emulator]` (6) `0x8008BA8E` (FS device-read wrapper) with the computed call
`CALL @R0` at `0x8008BAA8` stubbed: `0x802004F4+0x18` was set to an in-memory
stub at `0x9D383000` containing `LDI:32 #imm,R4; RET`. Stub returns `0` →
`R4=0` at `0x8008BABA`; stub returns `0xFFFFFC18` or `0xFFFFFCCE` →
`R4=0x80005011` and `[vol+4]` = the stub value; stub returns `1` → `R4=1`.
This proves the driver-negative → `0x80005011` mapping with the stub explicitly
stated.

`[emulator]` Limits: no REALOS kernel (`INT #0x40` sleep/syscalls are not
executed), no DMA, no external interrupts, no SD-host device model, no
flash/ROM model, no port/peripheral listeners, no task scheduling; register and
memory values other than the listed stubs are synthetic. Therefore these runs
prove only the listed PC/branch/instruction semantics, **not** the hardware
no-card value. `[doc claim]` `docs/recovery-pin-study/3-ramcode-port-access.md`
records that `ExpeedPinIoListener` is D5100-specific and that no kernel, DMA,
interrupts, flash, SD or real I/O ports were emulated there either.

## (e) Explicit unknowns and what would settle them

| `[unknown]` | what would settle it |
|---|---|
| Which error `0x80082026` / `0x8008B3AA` returns with no card, i.e. which of the `0x64000024` bit 16 / bit 18 / `0x8009551F` bit 0 / bit 6 / READ-timeout / MBR-signature paths actually fires | `[camera]` USB memory read of the mount error state (e.g. `[R14-4]` at `0x800814D2`, `0x64000024`, `0x8009551F`) at power-on with no card, after confirming the read command accepts I/O addresses — **not performed here**; `[emulator]` an SD-host-capable emulator with a no-card model plus REALOS kernel, `INT #0x40` services and DMA stub |
| Bit 16 / bit 18 polarity for "card inserted", and the meaning of `0x6400002C`, `0x64000030`, `0x64000038` command/response words | `[camera]` a board-level/SD-host register trace with and without a card; `[emulator]` an SD host device model in the emulator; `[code]` a port-to-peripheral wiring map (none available here) |
| Whether computed calls (`0x8008207C`, `0x800820E8`, `0x8008BAA8`, `0x8008BAEC`, `0x8008BB20`, `0x8008B274`, `0x80082810`, `0x800832CE CALL @R0`) reach any additional no-card detector or error producer | `[code]` exhaustive constant-propagation dataflow over the kernel image (`0x80080000`-`0x800813D0`), the `0x80200000` tables and TBR vectors; `[emulator]` full kernel run with those targets resolved; **computed calls are not proof of absence** |
| What `0x80081862` returns in the FS-shutdown state on the "other nonzero" branch, and whether that branch reaches `0x80081944` on the camera | `[emulator]` full run with a stubbed FS/SD host logging `0x80081560`/`0x80081574` and `0x8008157E`; `[camera]` a USB read of the PC/state after no-card power-on |
| Whether `[0xDFFFC]` is `0xFFFFFFFF` at no-card power-on | `[camera]` a USB read of `0xDFFFC` |
| The symbolic names/documentation of `0x80001006`, `0xFFFFFCD1`, `0x80005011` etc. | `[doc claim]` a REALOS/FAT middleware manual or source for this firmware; not available in the sources read here |

---

## Summary (key proven facts and key unknowns)

`[code]` The card task `0x8008146A` calls driver registration `0x80081E7C`,
driver-open `0x80082026` (computed call to `0x80082290`), FS init
`0x800895C0`, then mount `0x8008B3AA` with `"A:"`; mount calls
`0x8008B08A`, `0x8008B186`, `0x8008B008`. `[code]` The only error constant the
task compares is `0x80001006` at `0x8008151C`; on equality it retries once
after unmount/FS-shutdown/driver-close/driver-reopen, writing `0x0B` to
`[handle+0x0C]`; a failed retry returns to T1 without calling `0x80081944`.
`[code]` Every other nonzero mount error continues to `0x80081552` file search
and, if no file matches, calls `0x80081944` (jump to `[0xDFFFC]` unless
`0xFFFFFFFF`); a nonzero driver-open result calls `0x80081944` directly.
`[code]` `0x80001006` is produced by ten BPB/volume validation sites, not by
SD-host registers. `[code]` The driver detects card state via `0x64000024`
bit 16 (`0x800825B4`) and bit 18 (`0x80084A9C`), status `0x8009551F` bits 0/6,
`[handle+0x14]`, SD response timeouts and the `0x55AA` MBR signature; their
error values are `0xFFFFFCD1`, `0xFFFFFCCF`, `0xFFFFFCCE`, `0xFFFFFCC2`,
`0xFFFFFC18`, `0xFFF20001`/`0xFFF20003`/`0xFFF20009`, mapped by FS wrappers to
`0x80005011` etc. `[emulator]` Synthetic-error runs prove the exact branch PCs
at `0x80081520`/`0x80081552`, `0x8008154A`/`0x80081552`, `0x800814A8`/
`0x800814B2`, the bit-16 extraction at `0x800825B4`, signed propagation of
`0x80005011`, and the `0x8008BA8E` mapping with an explicit stub. `[camera]`
Quoted fact: holding all listed controls at no-card power-on did not leave the
camera dead; it is not used to infer an error. `[unknown]` Which error no card
actually gives, the polarity/meaning of the SD-host bits, the FS-shutdown
file-search outcome and `[0xDFFFC]`: settle by a camera USB read of the mount
error state and an SD-host-capable kernel emulator — neither performed here.

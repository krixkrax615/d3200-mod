# Item 4 — the serial task in full (agent D)

Read-only trace of the loader's REALOS task 3. Sources actually used: `ramcode.asm`
(`0x800813D0-0x8008BCD7`), `ramcode.bin`, `ramdata.bin` (`0x8008BCD8`), `resident.bin`
/ `resident.asm` (`0xE0000-0xFFFFF`), the copied kernel disassembly produced by agents
1/2 at `%LOCALAPPDATA%\Temp\opencode\loader-trace\agent2\kernel-w.asm`,
`FrInstructionSet.java`, `bootflashD5100.dfr.txt`, and the emulator harness below.
Tags: `[code]` = bytes/disassembly/static analysis; `[emulator]` = project FR emulator
run (stubs stated); `[camera]` = camera observation; `[doc claim]` = statement in an
existing doc; `[unknown]` = not settled, with a settling test. Negative results are
"no static reference found (computed call not excluded)". Computed calls are never
used as proof of absence.

Only this file was created in the repo; harness/logs/class files are only in
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent4\` (and analysis files
in `loader-trace\`). No USB, SD card, build, flash, commit or push.

---

## (a) Task setup, instruction range, boundaries, call graph

### Kernel/task configuration `[code]`

`RESIDENT-CODE.md` §1 `[doc claim]`: copy block `0xE0C54` → `0x80080000`, `0xE0` bytes;
`0xE0D34` → `0x800800E0`, `0x12F0` bytes; `0xFFC00` → `0x8008C200`, `0x400` bytes;
`0xE0BFA JMP @R0` to `0x800802EE`. Decoded from `resident.bin`:

| run address | word | meaning (proved by the kernel code below) |
|---|---|---|
| `0x80080000` | `0x00000020` | 32 × 8-byte queue heads (init `0x80080470`) |
| `0x80080004` | `0x80095B80` | end of zero-filled kernel RAM (`0x800803DA`) |
| `0x80080008` | `0xFFFFFFFF` | |
| **`0x8008000C`** | **`0x0003001C`** | `tblTaskData`: count field 3, stride `0x1C` |

Records are 7 words = `0x1C` bytes starting at `0x80080010`; the kernel's task-creation
loop `0x800804A8` reads `LDUH @(R14,0),R0` = 3 and `LDUH @(R14,2),R1` = `0x1C`, then
`0x800804B6 ADD #0x1,R0` → **4 iterations** (`0x800804C0`-`0x800804EA`), `R2` starting
at `0x80080010`, incremented by `0x1C` in the delay slot `0x800804EA`. So there are
**four** configured tasks, not three; the fourth is the idle loop:

| ID | record | `+0` TCB ptr | `+6` priority halfword | `+0xC` attribute word | `+0x10` entry | `+0x14` stack | `+0x18` |
|---|---|---|---|---|---|---|---|
| 1 | `0x80080010` | `0x8009565C` | `0x0003` | `0xC0000000` | `0x800813D0` | `0x80202508` | 0 |
| 2 | `0x8008002C` | `0x80095688` | `0x0002` | `0x40000000` | `0x80081968` | `0x80202908` | 0 |
| 3 | `0x80080048` | `0x800956B4` | `0x0001` | `0x40000000` | **`0x80082898`** | **`0x80202D08`** | 0 |
| 4 | `0x80080064` | `0x800956E0` | `0x0021` | `0x80000000` | `0x800803D8` | `0x80095B90` | 0 |

`[code]` `0x80080C7A` (called at `0x800804C6`) reads `LDUH @(R14,0x06),R3` (the
priority), `LD @(R14,0x018),R5`, `LD @(R14,0x010),R6` (entry), `LD @(R14,0x014),R7`
(stack), `LD @R2,R14` (TCB), then `STH R3,@(R14,0x0C)` — priority into TCB+0xC;
`R6/R7/R5` are used by `0x80080C36` (activate, called from `0x800804DE`) and
`0x80080E56` (scheduler queue insert).
`[code]` attribute byte at record+0xC is tested at `0x800804CE BTSTH #0x4,@R8`
(bit `0x40`: register TCB in the `0x8009574C` list) and `0x800804DA BTSTH #0x8,@R8`
(bit `0x80`: `CALL 0x80080C36` → auto-start). Task 1 (`0xC0`) auto-starts; tasks 2/3
(`0x40`) are registered but dormant; task 4 (`0x80`) auto-starts with the idle loop
`0x800803D8 E0FF BRA 0x800803D8`.

`[code]` Task 3 is started by task 1: `0x800813E2 CALL @R12 ; 0x80082882`, and
`0x80082882` does `R4=3, R5=0, R12=0xE9 (EXTSB), INT #0x40` at `0x8008288E`.
`0x80080BDC` is the kernel handler for service `-23`/`0xE9`: it indexes `tblTaskData`
via `0x80080E3A`, checks TCB state `0x10` at `0x80080C24` and calls `0x80080C36`
(activate) — so `0xE9` = start task `[code]`. Task 2 is started the same way at
`0x80081656` (R4=2) and `0x800817F2` (R4=2). No `INT #0x40` exists inside the serial
task that creates or deletes tasks; event-flag calls dominate (see (a) syscall table).

`[code]` Event flags: `0x800800A4 = 0x00020010` is the flag-table header used by
`0x80080516` (3 flag objects, stride `0x10`, records at `0x800800A8`, `0x800800B8`,
`0x800800C8` with object pointers `0x8009572C`, `0x8009573C`, and initial flag words);
kernel handlers for `0xD0` (`0x80081042`, OR/sets bits), `0xD1` (`0x800810DC`,
AND/clears bits) and `0xD2` (`0x80081104`, wait) all index that table. Serial code
always uses flag ID `R4=1` (sometimes `R4=2` in `0x80083206`) and bit patterns
`R5` ∈ {`0x01`,`0x02`,`0x06`,`0x08`,`0x10`,`0x20`,`0x40`,`0x80`,`0x89`,`0x8F`,
`0xBF`,`0xEF`,`0xFE`,`0xFD`,`0xF7`,`0xFFFFFF7F`}.

### `INT #0x40` syscall proof `[code]`

`FrInterruptController`/vector arithmetic (verified in `RECOVERY-DEEP.md` §1.1 and
`3-other-loader-entries.md` §(h) `[doc claim]`): TBR = `0x8008C200`, vector for `INT
#imm` at `TBR + 0x3FC - 4*imm`. For `INT #0x40` that is `0x8008C4FC`, whose stock
vector word is `0x80080264`. `0x80080264`-`0x800802AE` is the real dispatcher:
`0x800802A0 LSL #1,R12`, `0x800802A2 LDI:32 #0x8008025C,R13`,
`0x800802A8 LDUH @(R13,R12),R12`, `0x800802AA EXTSH R12`,
`0x800802AC ADD R13,R12`, `0x800802AE CALL @R12`, then `0x800802BA EXTSB R12`
(return code in R12). Table `0x8008025C` + 2*signed-service-code gives (big-endian
halfword, sign-extended, relative to the table):

| service in R12 | signed | handler |
|---|---|---|
| `0xAB` | -85 | `0x80080A08` |
| `0xD1` | -47 | `0x800810DC` |
| `0xD2` | -46 | `0x80081104` |
| `0xD0` | -48 | `0x80081042` |
| `0xCB` | -53 | `0x80080EFC` |
| `0xC9` | -55 | `0x80080EBA` |
| `0xFFFFFF56` | -170 | `0x800811E4` |
| `0xE9` (outside the task) | -23 | `0x80080BDC` |

`[code]` All 34 `INT #0x40` sites in the serial-task static graph. Below: the
service code in R12 (proved by the dispatcher's `LSL #1,R12` + table lookup) and
the `LDI` constants found in R4-R7/R13 within 12 preceding instructions. This is
a static census, **not** a verified argument list: some of those values are
pointer/unrelated register contents (e.g. `R6=0x80200304`, `R7=0xB0` at
`0x80082F1C`, `R13=0x0D` at `0x80083102`); arguments are proven only where (c)
quotes exact instruction sequences.

```
80082950 R4=0x0A        R12=0xAB       80082AC6 R4=1 R5=0x89       R12=0xD1
8008297A R4=1 R5=0xFD   R12=0xD1       80082B62 R5=1 R6=1 R7=2 R13=4  R12=0xFFFFFF56
80082996 R5=1 R6=2 R7=2 R12=0xD2       80082BA0 R4=1 R5=0xFE       R12=0xD1
800829C6 R4=1 R5=0xFE   R12=0xD1       80082BC8 R5=1 R6=0x74 R7=2 R13=0x64 R12=0xFFFFFF56
800829DA R4=1 R5=1      R12=0xD0       80082C94 R4=1 R5=0x89       R12=0xD1
80082A22 R5=1 R6=1 R7=2 R12=0xD2      80082DEE R5=1 R6=0x74 R7=2 R13=0x64 R12=0xFFFFFF56
80082A34 R4=1 R5=0xF7   R12=0xD1       80082E50 R4=1 R5=0x89       R12=0xD1
80082A52 R5=1 R6=9 R7=2 R12=0xD2      80082F1C R4=1 R5=0x89 R6=0x80200304 R7=0xB0 R12=0xD1
80082AB4 R4=1 R5=0x89   R12=0xD1       80082FB2 R5=1 R6=0x74 R7=2 R13=0x64 R12=0xFFFFFF56
                                       8008302C R5=1 R6=2 R7=2      R12=0xD2
                                       80083064 R4=1 R5=0xFE       R12=0xD1
                                       8008307E R4=1 R5=1          R12=0xD0
                                       800830A2 R4=1 R5=0xEF       R12=0xD1
                                       800830D2 R5=1 R6=0x10 R7=2 R13=4 R12=0xFFFFFF56
                                       80083102 R4=1 R5=0xBF R13=0x0D R12=0xD1
                                       8008311C R5=1 R6=0x41 R7=2 R13=4 R12=0xFFFFFF56
                                       80083146 R4=1 R5=0xBF       R12=0xD1
                                       80083160 R5=1 R6=0x41 R7=2 R13=7 R12=0xFFFFFF56
                                       80083198 R4=1 R5=0x8F       R12=0xD1
                                       800831C0 R4=1 R5=0xFFFFFF7F R12=0xD1
                                       80083206 R4=1 R5=0x80       R12=0xD0
                                       80083222 R4=1              R12=0xCB
                                       8008324A R4=1 R13=8         R12=0xC9
                                       8008329C R4=1              R12=0xCB
                                       800832BE R4=1              R12=0xC9
```

What the kernel handlers do beyond the flag/semaphore primitives is `[unknown]`;
settle by tracing each handler (`0x80080A08`, `0x800811E4`, …) in the emulator with a
kernel-state image. `0xAB` with `R4=0x0A` and `R4=0x1F4`/`0x7D0` is used as a
timed wait elsewhere; semantics not proved here.

### Instruction range and function boundaries `[code]`

The serial task's **own** function is `0x80082898`-`0x800828EE` (88 bytes):
`ST RP/ENTER #4` at `0x80082898`/`0x8008289A`, `CALL 0x800828F0` at `0x8008289C`,
then the infinite loop `0x800828A0`-`0x800828EE` (`BRA 0x800828A0` at `0x800828EE`).
Loop calls: `0x800829E6` (`0x800828A0`), `0x80082A64` (`0x800828A8`), `0x80082BE8`
(`0x800828B6`), `0x80082C5E` (`0x800828C4`), `0x80082EF0` (`0x800828D2`),
`0x80083258` (`CALL @R12` at `0x800828E8`), `0x80082FEE` (5 sites), `0x8008285E`
(6 sites). On any of the four checks returning `R4=0`, it calls `0x8008285E`,
`R4=0`, `0x80082FEE`, then loops; on all four nonzero: `0x8008285E`,
`0x80083258`, `R4=1`, `0x80082FEE` (`0x800828E0`-`0x800828EC`).

Static call graph from `0x80082898`, successors = fallthrough + direct branch/CALL +
`LDI:32 #imm,Rn; CALL @Rn` / `JMP @Rn` pairs resolved within 6 instructions +
`INT #0x40` treated as fallthrough (kernel is external): **1334 instruction starts**
in 7 contiguous groups:

```
0x8008282E-0x8008286E   (31)   small peripheral helpers
0x80082898-0x80082C4A   (395)  task loop, init, cmd checks
0x80082C4E-0x80082EE4   (271)  transmit/send
0x80082EE8-0x800832D6   (423)  verify/finish/dispatch
0x80087C6E-0x80087CA6   (29)   list-init helper (+0x80087C8A)
0x80087D08-0x80087D2E   (20)   list-unlink helper
0x8008BB3A-0x8008BC82   (165)  divide, memcpy, memset
```

`[doc claim]` `RECOVERY-DEEP.md` §3.4 and `3-other-loader-entries.md` §(e) say "273
instructions and zero card/flash code" and 4 resolved computed targets. With the
conventions above, 273 is **not reproduced** (1030 even if only those 4 computed
targets are allowed); the extension matters because we resolve 14 `LDI:32`+`CALL @Rn`
pairs. The "zero card/flash code" conclusion does hold: no reachable instruction
address lies in `0x800813D0`-`0x80081F00`.

Function boundaries (start-end, from prologues + CALL targets + RETs) and callers:

| function | range | callers |
|---|---|---|
| `0x8008282E` send `0x0F`→`0xBD` | `0x8008282E-0x8008283C` | `0x80082932`, `0x8008318C` |
| `0x8008283E` set `0xB0` bit `0x10` | `0x8008283E-0x8008284C` | `0x80082B42`,`0x80082DBC`,`0x80082E32`,`0x80082EC6`,`0x80082F88`; ISR `0x80083348`,`0x800833CE`,`0x800833C8` |
| `0x8008284E` clear `0xB0` bit `0x10` | `0x8008284E-0x8008285C` | `0x80082862` |
| `0x8008285E` peripheral reset (`0x8008284E`, `DMOVB #0x40,@0xB0`) | `0x8008285E-0x8008286E` | 6 in task loop, `0x80082930`, `0x800830DE`, `0x80083184` |
| `0x80082870` set `0x5000010C` bit `0x10` | `0x80082870-0x80082880` | (vector-table/other code) |
| `0x80082882` `sta_tsk(3)` | `0x80082882-0x80082896` | `0x800813E2` (card task) |
| **`0x80082898` task 3** | `0x80082898-0x800828EE` | kernel start |
| `0x800828F0` init | `0x800828F0-0x800829E4` | `0x8008289C` |
| `0x800829E6` outgoing-command poll | `0x800829E6-0x80082A62` | `0x800828A0` |
| `0x80082A64` outgoing-command validation/header send | `0x80082A64-0x80082BE6` | `0x800828A8` |
| `0x80082BE8` incoming-command validation | `0x80082BE8-0x80082C5C` | `0x800828B6` |
| `0x80082C5E` transmit/chunk send | `0x80082C5E-0x80082EEE` | `0x800828C4` |
| `0x80082EF0` verify/ACK/final copy | `0x80082EF0-0x80082FEC` | `0x800828D2` |
| `0x80082FEE` finish/abort | `0x80082FEE-0x800831AE` | 5 in task loop |
| `0x800831B0` init lists / flags | `0x800831B0-0x8008320E` | `0x8008290E` |
| `0x80083210` read outgoing command from list | `0x80083210-0x80083256` | `0x80082A38`, `0x80082A58` |
| `0x80083258` record-handler dispatch | `0x80083258-0x800832D6` | `0x800828E8` |
| `0x800832D8` list-insert helper | `0x800832D8-0x8008333C` | (computed / other) |

Direct CALL sites (site → target) in the serial graph:
`0x80082932→0x8008282E`, `0x80082B42/2DBC/2E32/2EC6/2F88→0x8008283E`,
`0x80082862→0x8008284E`, `0x800828AE/2BC/2CA/2D8/2E0/0x80082930→0x8008285E`,
`0x8008289C→0x800828F0`, `0x800828A0→0x800829E6`, `0x800828A8→0x80082A64`,
`0x800828B6→0x80082BE8`, `0x800828C4→0x80082C5E`, `0x800828D2→0x80082EF0`,
`0x800828B2/2C0/2CE/2DC/2EC→0x80082FEE`, `0x80082A38/2A58→0x80083210`.

Resolved computed CALL sites (16 total, two unresolved):

```
800828E8 CALL @R12 -> 0x80083258 (LDI at 800828E2)
8008290E CALL @R12 -> 0x800831B0 (80082908)
80082CA6 CALL @R12 -> 0x8008BC76 (80082CA0)   memset
80082CB6 CALL @R12 -> 0x8008BC76 (80082CB0)   memset
80082CDA CALL @R12 -> 0x8008BC66 (80082CD4)   copy
80082DAA CALL @R12 -> 0x8008BB3A (80082DA4)   divide
80082EA8 CALL @R12 -> 0x8008BB3A (80082EA2)   divide
80082FDE CALL @R12 -> 0x8008BC66 (80082FD8)   final copy
800830DE CALL @R12 -> 0x8008285E (800830D8)
80083184 CALL @R12 -> 0x8008285E (8008317E)
8008318C CALL @R12 -> 0x8008282E (80083186)
800831D0 CALL @R12 -> 0x80087C6E (800831CA)
8008322E CALL @R12 -> 0x80087C8A (80083228)
8008327C CALL @R0  -> UNRESOLVED (from [0x802000FC]+0xC)
800832B0 CALL @R12 -> 0x80087D08 (800832AA)
800832CE CALL @R0  -> UNRESOLVED (from [0x802000F8]+0xC)
```

`[code]` `0x8008BC66` is a **backward copy of exactly R6 bytes**, not a
zero-terminated string copy: `CMP #0,R6`, `MOV R6,R13`, `ADD2 #-1,R13`,
`LDUB @(R13,R5),R0`, `BNE:D 0x8008BC6C` with delay slot `STB R0,@(R13,R4)`; `LDUB`
does not change NZVC (`FrInstructionSet.java` `ldubSimulationCode`), so the loop flag
comes from `ADD2` (Z when R13 reaches 0). `[emulator]` `copy 5` executed
`0x8008BC66,68,6A,6C,6E,70,72,74` and wrote exactly 5 bytes; `copy 64` wrote 64.
`0x8008BC76` likewise zero-fills exactly R6 bytes. `0x8008BB3A` is `R4/R5` integer
division (32 `DIV1` steps then `RET:D; MOV MDH,R4`).

Interrupt-side serial functions (not in the task's static call graph; reached only by
vector fetch or RAM jump tables): `0x8008333E`, `0x8008335C`, `0x800833B2`,
`0x800833E2`, `0x8008343A` (table `0x8008BDEC`); `0x8008345A` (INT#27 ISR),
`0x800834B0`, `0x800834BA`, `0x800834F0`, `0x80083522` (table `0x8008BDDC`),
`0x80083550` (INT#20 ISR), `0x80083594` (INT#46 handler), `0x800835C6` (empty record
handler). Bodies are in the region dump `loader-trace/serial-region.txt`.

---

## (b) Peripheral and pins

`[code]` Two address blocks are used. (i) On-chip register block at `0x000000B0`-`0x000000BE`,
accessed with `LDI:20 #0xB0,Rn` + byte/halfword ops, and with `DMOVB/DMOVH @dir`
whose `dir` is an absolute byte/halfword address (`FrInstructionSet.java`
`dmovbR13Dir8SimulationCode` = `store8(imm, R13)`; `DMOVH` = `store16(imm*2, R13)`).
(ii) Port block `0x50000100`-`0x5000010C`, plus `0x00000040`-`0x42` and timer-like
`0x00000100`/`0x0000010E`. `0x000000BD`, `0x44`, `0x4E` also appear in `DMOV` sites.

`[code]` Bit-op semantics (proved in `FrInstructionSet.java` lines 789-798, 852-875,
906-927): `BORH #imm,@R` does `byte |= imm<<4`; `BANDH #imm,@R` does
`byte &= (imm<<4)+0x0F`; `BTSTH` tests `byte & (imm<<4)`; `BORL`/`BANDL`/`BTSTL`
use the low nibble (`imm` / `imm+0xF0` / `imm`). Therefore `BORH #0x1` **sets bit 4
(0x10)**, `BANDH #0xE` **clears bit 4**, `BORH #0x8` sets bit 7 (0x80),
`BANDH #0x7` clears bit 7, `BORL #0x2` sets bit 1 (0x02), `BANDL #0xD` clears bit 1,
`BTSTH #0x1` tests bit 4, `BTSTH #0x8` tests bit 7, `BTSTL #0x4` tests bit 2,
`BTSTL #0x8` tests bit 3. `RECOVERY-PIN.md` §2.3 `[doc claim]` correctly reports only
2 `BTSTL` sites (`0x80082E38`, `0x8008346E`) — both on `0xB2`.

### Complete resolved access list `[code]`

Method: constant propagation of `LDI:20/32/8`, `MOV Rn,Rm`, `ADD/ADD2 #imm` per
function; every memory operand whose address resolves into `0xB0-0xBE`, `0x40-0x42`,
`0x100-0x10F`, `0x50000100-0x5000010F` is listed (119 accesses; full machine-readable
form in `loader-trace/io-resolved.txt`). `addr=` is the resolved byte address;
`STH` at `0xB4`, `0xB6`, `0x100`, `0x10E` is a 16-bit big-endian access.

```
80082836 fn=8008282E DMOVB  R13,@0xBD              addr=0x000000BD   (R13=0x0F)
80082846 fn=8008283E BORH   #0x1,@R0               addr=0x000000B0
80082856 fn=8008284E BANDH  #0xE,@R0               addr=0x000000B0
80082868 fn=8008285E DMOVB  R13,@0xB0              addr=0x000000B0   (R13=0x40)
8008287A fn=80082870 BORH   #0x1,@R0               addr=0x5000010C
800828A6 fn=80082898 DMOVB  R13,@0xB0              addr=0x000000B0   (R13=0x43)
80082910 fn=800828F0 BANDH  #0xE,@R11              addr=0x00000040
80082916 fn=800828F0 BORH   #0x1,@R0               addr=0x5000010C
8008291A fn=800828F0 STB    R0,@R8                 addr=0x000000B0   (0x00)
80082920 fn=800828F0 STB    R0,@(R13,R8)           addr=0x000000BD   (0x0C)
80082922 fn=800828F0 BORH   #0x8,@R8               addr=0x000000B0   (set 0x80)
80082928 fn=800828F0 STB    R0,@(R13,R8)           addr=0x000000B1   (0x45)
8008292E fn=800828F0 STB    R0,@(R13,R8)           addr=0x000000B3   (0x00)
8008293E fn=800828F0 ST     R0,@R12                addr=0x00000100   (0x249EF)
80082948 fn=800828F0 STH    R0,@R12                addr=0x0000010E   (0x0000)
80082958 fn=800828F0 BTSTH  #0x1,@R0               addr=0x50000107   (read, test 0x10)
8008295C fn=800828F0 BANDH  #0xE,@R9               addr=0x00000041
8008296C fn=800828F0 BORL   #0x3,@R0               addr=0x00000042
8008296E fn=800828F0 BANDH  #0xE,@R11              addr=0x00000040
8008297E fn=800828F0 BORH   #0x1,@R9               addr=0x00000041
80082984 fn=800828F0 BTSTH  #0x1,@R0               addr=0x50000107
8008299C fn=800828F0 BANDH  #0xE,@R9               addr=0x00000041
800829AC fn=800828F0 LDUB   @R0,R1                 addr=0x00000042
800829B8 fn=800828F0 STB    R1,@R0                 addr=0x00000042   (byte&0xFC|0x02)
800829BA fn=800828F0 BANDH  #0xE,@R11              addr=0x00000040
800829CA fn=800828F0 BORH   #0x1,@R9               addr=0x00000041
800829CE fn=800828F0 BTSTH  #0x1,@R10              addr=0x50000107
80082A8E fn=80082A64 BTSTH  #0x1,@R0               addr=0x50000107
80082A92 fn=80082A64 BANDH  #0xE,@R8               addr=0x00000041
80082AA2 fn=80082A64 BORL   #0x3,@R0               addr=0x00000042
80082AA8 fn=80082A64 BANDH  #0xE,@R0               addr=0x00000040
80082AB8 fn=80082A64 BORH   #0x1,@R8               addr=0x00000041
80082B2A fn=80082A64 ST     R0,@R12                addr=0x00000100   (0x249EF)
80082B2C fn=80082A64 BANDL  #0xD,@R6               addr=0x000000B0
80082B32 fn=80082A64 STB    R0,@(R13,R6)           addr=0x000000BE   (0x02)
80082B34 fn=80082A64 BORL   #0x2,@R6               addr=0x000000B0
80082B3A fn=80082A64 STH    R0,@(R13,R6)           addr=0x000000B4   (cmd byte)
80082B40 fn=80082A64 STH    R0,@(R13,R6)           addr=0x000000B4   (length byte)
80082B48 fn=80082A64 BANDH  #0xE,@R0               addr=0x5000010C
80082B7E fn=80082A64 BANDH  #0xE,@R8               addr=0x00000041
80082B8E fn=80082A64 BORL   #0x3,@R0               addr=0x00000042
80082B94 fn=80082A64 BANDH  #0xE,@R0               addr=0x00000040
80082BA4 fn=80082A64 BORH   #0x1,@R8               addr=0x00000041
80082BA8 fn=80082A64 BTSTH  #0x1,@R11              addr=0x50000107
80082BB4 fn=80082A64 STH    R0,@R12                addr=0x0000010E   (0x000B)
80082D5A fn=80082C5E BANDL  #0xD,@R8               addr=0x000000B0
80082D60 fn=80082C5E STB    R0,@(R13,R8)           addr=0x000000BE   (chunk+1)
80082D62 fn=80082C5E BORL   #0x2,@R8               addr=0x000000B0
80082D76 fn=80082C5E STH    R0,@(R13,R8)           addr=0x000000B4   (each chunk byte)
80082DB6 fn=80082C5E ST     R0,@R12                addr=0x00000100   (computed timeout)
80082DC4 fn=80082C5E BANDH  #0xE,@R0               addr=0x5000010C
80082DD2 fn=80082C5E STH    R0,@R12                addr=0x0000010E   (0x000B)
80082E1A fn=80082C5E LDUH   @(R13,R8),R1           addr=0x000000B4   (read received byte)
80082E38 fn=80082C5E BTSTL  #0x4,@R0               addr=0x000000B2   (test bit 2)
80082E54 fn=80082C5E BANDL  #0xD,@R8               addr=0x000000B0
80082E5A fn=80082C5E STB    R0,@(R13,R8)           addr=0x000000BE
80082E5C fn=80082C5E BORL   #0x2,@R8               addr=0x000000B0
80082E74 fn=80082C5E STH    R0,@(R13,R8)           addr=0x000000B4
80082EB4 fn=80082C5E ST     R0,@R12                addr=0x00000100   (computed timeout)
80082ECE fn=80082C5E BANDH  #0xE,@R0               addr=0x5000010C
80082EDC fn=80082C5E STH    R0,@R12                addr=0x0000010E
80082F4E fn=80082EF0 BANDL  #0xD,@R7               addr=0x000000B0
80082F54 fn=80082EF0 STB    R0,@(R13,R7)           addr=0x000000BE   (0x01)
80082F56 fn=80082EF0 BORL   #0x2,@R7               addr=0x000000B0
80082F6E fn=80082EF0 STH    R0,@(R13,R7)           addr=0x000000B4   (ACK = cmd)
80082F76 fn=80082EF0 STH    R0,@(R13,R7)           addr=0x000000B4   (NAK = 0xFF)
80082F82 fn=80082EF0 ST     R0,@R12                addr=0x00000100   (0x8C9)
80082F90 fn=80082EF0 BANDH  #0xE,@R0               addr=0x5000010C
80082F9E fn=80082EF0 STH    R0,@R12                addr=0x0000010E   (0x000B)
80083010 fn=80082FEE BTSTH  #0x1,@R0               addr=0x50000107
80083036 fn=80082FEE BANDH  #0xE,@R0               addr=0x00000041
80083046 fn=80082FEE LDUB   @R0,R1                 addr=0x00000042
80083052 fn=80082FEE STB    R1,@R0                 addr=0x00000042   (byte&0xFC|0x02)
80083058 fn=80082FEE BANDH  #0xE,@R0               addr=0x00000040
8008306C fn=80082FEE BORH   #0x1,@R0               addr=0x00000041
80083072 fn=80082FEE BTSTH  #0x1,@R0               addr=0x50000107
80083084/8088/808C fn=80082FEE STH R0,@R9          addr=0x0000010E   (0 x3)
80083090 fn=80082FEE BORH   #0x1,@R11              addr=0x5000010C
800830B2 fn=80082FEE LDUH   @(R13,R8),R0           addr=0x000000B6
800830BA fn=80082FEE STH    R0,@(R13,R8)           addr=0x000000B6   (OR #0x08)
800830BE fn=80082FEE STB    R0,@R8                 addr=0x000000B0   (0x13)
800830E4 fn=80082FEE STH    R0,@(R13,R8)           addr=0x000000B6   (0)
800830EA fn=80082FEE STB    R0,@(R13,R8)           addr=0x000000BD   (0x0C)
800830F6 fn=80082FEE ST     R0,@R10                addr=0x00000100   (0xEA5)
80083108/3124/3128/312C/314C/319E fn=80082FEE STH R0,@R9  addr=0x0000010E (0/0x000B)
80083132/313A/31A4 fn=80082FEE ST R0,@R10          addr=0x00000100   (0x249EF / 0x36EE7)
80083168 fn=80082FEE STB    R0,@R8                 addr=0x000000B0   (0x00)
8008316E fn=80082FEE STB    R0,@(R13,R8)           addr=0x000000BD   (0x0C)
80083170 fn=80082FEE BORH   #0x8,@R8               addr=0x000000B0
80083176 fn=80082FEE STB    R0,@(R13,R8)           addr=0x000000B1   (0x45)
8008317C fn=80082FEE STB    R0,@(R13,R8)           addr=0x000000B3   (0x00)
8008336A fn=8008335C BORH   #0x1,@R0               addr=0x5000010C
80083374 fn=8008335C STH    R0,@R12                addr=0x0000010E
80083378 fn=8008335C LDUH   @(R13,R4),R0           addr=0x000000B4   (cmd)
80083388 fn=8008335C LDUH   @(R13,R4),R0           addr=0x000000B4   (length)
800833BC fn=800833B2 BORH   #0x1,@R0               addr=0x5000010C
800833C6 fn=800833B2 STH    R0,@R12                addr=0x0000010E
800833EC fn=800833E2 BORH   #0x1,@R0               addr=0x5000010C
800833F6 fn=800833E2 STH    R0,@R12                addr=0x0000010E
80083402 fn=800833E2 DMOVH  @0x0B4,R13             addr=0x000000B4   (read ACK)
8008346E fn=8008345A BTSTL  #0x8,@R0               addr=0x000000B2   (test bit 3)
8008347A fn=8008345A STH    R0,@R12                addr=0x0000010E
8008347E fn=8008345A BORH   #0x8,@R4               addr=0x000000B2   (set 0x80)
800834C8 fn=800834BA BTSTH  #0x1,@R0               addr=0x50000107
800834FC fn=800834F0 STH    R0,@R12                addr=0x0000010E
80083504 fn=800834F0 BORH   #0x1,@R0               addr=0x5000010C
8008352C fn=80083522 BTSTH  #0x1,@R0               addr=0x50000107
80083584 fn=80083550 BANDH  #0xE,@R0               addr=0x00000040
800835A0 fn=80083594 STH    R0,@R12                addr=0x0000010E
800835A8 fn=80083594 BORH   #0x1,@R0               addr=0x5000010C
```

`[code]` Register roles as far as the code proves: `0xB0` = control byte
(init `0x00`, `0x40`, `0x43`, `0x13`; bits `0x80`, `0x10`, `0x02` individually
set/cleared); `0xB1 = 0x45`, `0xB3 = 0x00` on init; `0xB2` = status byte (bits
`0x04`, `0x08` tested; `0x80` set by ISR at `0x8008347E`); `0xB4` (halfword, low
byte at `0xB5`) = **data register**, written with command, length, each payload byte,
ACK/NAK, and read by ISRs; `0xB6` (halfword) = status/control (`OR #0x08` at
`0x800830B6`, cleared at `0x800830E4`); `0xBD` = `0x0C` or `0x0F`; `0xBE` =
number of halfword data transfers in a chunk; `0x40`/`0x41` = bit `0x10`
set/cleared around each bus transaction; `0x42` = low two bits set to `0x02` (and
`BORL #0x3` sets them to 3 before that); `0x00000100` (word) and `0x0000010E`
(halfword) = timer/IRQ-control-like registers (values `0x249EF`, `0x36EE7`,
`0xEA5`, `0x8C9`, computed timeouts, and `0x0000`/`0x000B`); `0x50000107` bit
`0x10` = **read-only handshake input**, 9 `BTSTH` reads in our resolved list
(matching the 9 counted in `RECOVERY-PIN.md` §2.3 `[doc claim]`); `0x5000010C` bit
`0x10` = **serial-side output** set/cleared around transactions (12 accesses in
our resolved list, `BORH #0x1`/`BANDH #0xE`; `RECOVERY-PIN.md` §2.3 `[doc claim]`
counts 39 accesses at that byte across all of ramcode, and §3.2 `[doc claim]`
identifies bit 7 of the same byte as the LED used by task 1).

`[unknown]` **What the peripheral actually is** (UART, SPI, I²C, proprietary
Expeed serial link?), what each `0xB0` block register is named, what the `0x40`-`0x42`
bytes drive, whether `0x00000100` is a reload timer/baud generator, and what
`0x50000107` bit 4 / `0x5000010C` bit 4 are wired to (pin, chip select, IRQ,
handshake). Settle: an FR peripheral/I/O map or schematic for this SoC, or camera
measurement of those bytes during a serial transaction. `ExpeedPinIoListener.java`
has 14 D5100-specific ports and does not model byte `0x19`; `0xB0` and `0x40`-`0x42`
are unmodelled `[code]`. `BTSTH #0x1` testing `0x10` is a code fact, not a pin fact.

### Interrupt vectors / IRQs `[code]`

Stock resident vector table `0xFFC00` copied to `0x8008C200`; INT number `n` uses
vector word at `0xFFC00 + 4*(255-n)`. Serial-relevant entries:

| INT | imm | vector word in `0xFFC00` table | target | TBR slot (`TBR+0x3FC-4*imm`) |
|---|---|---|---|---|
| 20 | `0x14` | `0xFFFAC` | `0x80083550` (ISR, table `0x8008BDDC`) | `0x8008C5AC` |
| 27 | `0x1B` | `0xFFF90` | `0x8008345A` (ISR, table `0x8008BDEC`) | `0x8008C590` |
| 46 | `0x2E` | `0xFFF44` | `0x80081BE2` → `CALL 0x80083594` | `0x8008C544` |
| 64 | `0x40` | `0xFFEFC` | `0x80080264` (kernel syscall dispatcher) | `0x8008C4FC` |
| 24 | `0x18` | `0xFFF9C` | `0x80087D68` (kernel timer tick; `EORB` on `0x50000100`) | `0x8008C59C` |
| 45 | `0x2D` | `0xFFF48` | `0x80081BC0` → `CALL 0x80083EA8` (card driver) | `0x8008C548` |

Other distinct vectors: INT#0 → `0xE0000` (slot `0x8008C5FC`), INT#7/8/14 →
`0x800802E2`, INT#63 → `0x80080820`, INT#60 → `0x8008427E`, plus 244 entries
`0x800800F4`. The TBR-space slots are the same bytes after the `0xFFC00`→
`0x8008C200` copy: slot = `0x8008C200 + (vectorWordAddress - 0xFFC00)`.
`[unknown]` Which hardware IRQ raises INT#20/#27/#46, and whether they are the
`0xB0` peripheral's interrupts. Settle: SoC interrupt map or `FrInterruptController`
with a modelled device raising those numbers. `[emulator]` vector-fetch arithmetic
itself was proved by agent C (`RECOVERY-DEEP.md` §6 `[doc claim]`); no external
interrupt can be raised in our harness.

---

## (c) Protocol, byte by byte

### Record table `[code]`

`ramdata.bin` offset = address − `0x8008BCD8`. `0x8008BDAC`-`0x8008BDDC` = **3
records × 16 bytes** (4 big-endian words each), indexed `cmd<<4`:
`0x80082AE4 LSL #4,R0`, `0x80082AE8 LDI:32 #0x8008BDAC,R12`,
`0x80082AEE ADD R12,R0`, `0x80082AF6 ST R0,@[0x802000F8]`; same for the incoming
side at `0x80082C2E`-`0x80082C3E` → `[0x802000FC]`.

| cmd | +0 (dest buffer, word0) | +4 (length, word1) | +8 (word2) | +0xC (record handler, word3) |
|---|---|---|---|---|
| 0 | `0x00000000` | `0x00000000` | `0x00000002` | `0x800835C6` |
| 1 | `0x8008BE00` | `0x00000003` | `0x00000001` | `0x800835C6` |
| 2 | `0x802000C0` | `0x00000008` | `0x00000001` | `0x800835C6` |

All 48 bytes decoded: `00 00 00 00 00 00 00 00 00 00 00 02 80 08 35 C6 |
80 08 BE 00 00 00 00 03 00 00 00 01 80 08 35 C6 | 80 20 00 C0 00 00 00 08
00 00 00 01 80 08 35 C6`. `[code]` `0x8008BE00` holds `AA AA AA 00` then a
constant table (`0x00000002 … 0x000186A0`); `0x8008BDDC`-`0x8008BDEC` is a separate
16-byte ISR dispatch table; `0x8008BDEC`-`0x8008BE00` is a 20-byte (5-word) ISR
dispatch table. `word2` is not referenced by any instruction in the serial graph
(no static reference found; computed access not excluded) `[code]`.

### State bytes and buffers `[code]`

| address | role (as used by code) |
|---|---|
| `0x802000F8` / `0x802000FC` | record pointer for outgoing / accepted-incoming command |
| `0x80200100`,`101`,`102` | flags: ISR sets `100` if 0; `101`/`102` cleared/used by `0x800829E6` |
| `0x80200103`-`0x80200202` | 0x100-byte **receive** buffer (memset at `0x80082CB6`) |
| `0x80200203`-`0x80200302` | 0x100-byte **transmit** buffer (memset at `0x80082CA6`) |
| `0x80200303` | outgoing checksum accumulator (seed `cmd+len`) |
| `0x80200304` | incoming checksum accumulator (seed `cmd+len`) |
| `0x80200305` | `max(incoming length, outgoing record length)` = chunk size |
| `0x80200306` | incoming length (byte; from ISR `0x8008335C`) |
| `0x80200307` | outgoing payload length (word1 of record, byte) |
| `0x80200308` | outgoing command byte |
| `0x80200309` | accepted incoming command byte |
| `0x8020030A` | raw incoming command byte (from ISR) |
| `0x8020030B` | outgoing command byte from list `0x802000CC` |
| `0x8020030C` | ISR state index (0..3) for table `0x8008BDDC` |
| `0x8020030D` | ISR state index (0..4) for table `0x8008BDEC` |
| `0x802000CC`/`0x802000D4` | linked list / 3×12-byte dlist items (`0x800831B0`, `0x80083258`) |
| `0x80200310` | 0x18-byte structure set up by `0x800835D0` |

### Command-number gates `[code]`

`0x80082A64` (outgoing): `0x80082ACA LDUB @R9,R0` (`[0x8020030B]`),
`0x80082ACC CMP #0x3,R0`, `0x80082ACE BGE 0x80082AD6`, `0x80082AD0 LDUB`,
`0x80082AD2 CMP #0x0,R0`, `0x80082AD4 BNE 0x80082AE0`: only **1 or 2** proceed.
0 or ≥3: `0x80082AD8` `[0x80200308]=0`, `0x80082ADC` `[0x80200307]=0`, then
`0x80082ADE BRA 0x80082B08`. Valid: `0x80082AE2` copy cmd to `[0x80200308]`,
`0x80082AE6 LSL #4`, `0x80082AEE ADD 0x8008BDAC`, `0x80082AF6` store pointer,
`0x80082B02 LD @(4,R0),R0`, `0x80082B04 EXTUH`, `0x80082B06` → `[0x80200307]`
(payload length). `0x80082B12`-`0x80082B1E` sets `[0x80200303] = cmd + length`.
`0x80082B2C`-`0x80082B42` sends the 2-byte header: `STB 2 @0xBE`,
`STH cmd @0xB4`, `STH length @0xB4`; `0x80082B42 CALL 0x8008283E` (set `0xB0` bit
`0x10`), then event-flag wait at `0x80082B62` (svc `0xFFFFFF56`) and `0x80082BC8`
(svc `0xFFFFFF56`, `R13=0x64`), returning `R4=1` only when
`([R14-4] & 0x74) == 0x10` at `0x80082BD8`.

`0x80082BE8` (incoming): `0x80082C04` reads `[0x8020030A]`, `0x80082C12 CMP #0x3`,
`0x80082C16 BGE 0x80082C1E`, `0x80082C18` reread, `0x80082C1A CMP #0`,
`0x80082C1C BNE 0x80082C28`; invalid → `[0x80200309]=0`, `[0x80200306]=0`.
Valid → `[0x80200309]=cmd`, `0x80082C2E LSL #4`, `0x80082C30 ADD 0x8008BDAC`,
`0x80082C3E` → `[0x802000FC]`; `0x80082C40`-`0x80082C54` sets
`[0x80200305] = max([0x80200306],[0x80200307])` via `CMP R1,R0; BLE 0x80082C4C`.
`0x80082BE8` always returns `R4=1` (`0x80082C56`) after setting
`[0x80200304] = cmd + length` at `0x80082C06`-`0x80082C10`.

### Checksum algorithm, proven `[code]` + `[emulator]`

Transmit side: `0x80082C98`/`0x80082CA8` memset the two 0x100-byte buffers,
`0x80082CBA` if `[0x80200308] != 0`, `0x80082CCA` loads `R6=[0x80200307]`,
`0x80082CCC R4=0x80200203`, `0x80082CCE R5=0x8008BE00`,
`0x80082CDA CALL @R12 ; 0x8008BC66` (copy). Then loop `0x80082CEE`-`0x80082D0A`:
`[0x80200303] += buffer[i]` for `i < [0x80200307]`; then
`0x80082D12 LDUB @R12,R13` (length), `0x80082D14 LDUB @R10,R1` (sum),
`0x80082D16 LDI:8 #0xFF,R2`, `0x80082D18 MOV R2,R12`,
`0x80082D1A SUB R1,R12`, `0x80082D1C MOV R12,R1`,
`0x80082D1E STB R1,@(R13,R9)` → checksum byte `0xFF - sum` at `buffer[length]`.
`[emulator]` `send 1`: `[0x80200303]=0x02`, `0x80200203.. = AA AA AA FD`;
`send 2`: `[0x80200303]=0x0A`, `AA AA AA 00 00 00 00 02 F5`. Executed PCs include
`0x80082CEE`-`0x80082D0A` and `0x80082D16,18,1A,1C,1E`.

Receive side: `0x80082F24`-`0x80082F42` accumulates
`[0x80200304] += received[i]` for `i < [0x80200306]`; `0x80082F58`-`0x80082F66`:
`R13=[0x80200306]`, `R0=received[length]`, `R1=[0x80200304]`,
`0x80082F5E LDI:8 #0xFF,R2`, `0x80082F60 MOV R2,R12`,
`0x80082F62 SUB R1,R12`, `0x80082F64 MOV R12,R1`, `0x80082F66 CMP R1,R0`.
Match → `0x80082F6A LDUB @R10,R0` (`[0x80200309]`),
`0x80082F6E STH R0,@(4,0xB0)` (ACK = accepted command); mismatch →
`0x80082F72 LDI:8 #0xFF,R0`, `0x80082F76 STH R0,@(4,0xB0)` (NAK = `0xFF`).
`[emulator]` `verify 1 3` (seed `0x04`, payload `11 12 13`, check `0xC5`) executed
`0x80082F6A/6E/70` (ACK); `verifybad 2 8` (check byte `0x00`, expected `0x51`)
executed `0x80082F72/74/76` (NAK) but **still** executed the final copy at
`0x80082FDE` (see (d)) because the copy is gated by the event-flag wait, not the
checksum compare.

### States from idle to dispatch `[code]`

`0x800828F0` init: `CALL 0x800831B0` (init dlists/flags), `0x82910` clear `0x40`
bit4, `0x82916` set `0x5000010C` bit4, `0x8291A` `[0xB0]=0`, `0x82920`
`[0xBD]=0x0C`, `0x82922` `[0xB0]|=0x80`, `0x82928` `[0xB1]=0x45`,
`0x8292E` `[0xB3]=0`, `0x82930 CALL 0x8008285E`, `0x82932 CALL 0x8008282E`,
`0x8293E` `[0x100]=0x249EF`, `0x82948` `[0x10E]=0`, `0x82950 INT svc 0xAB
R4=0x0A`; then handshake branches gated on `BTSTH #0x1,@0x50000107`
(`0x82958`, `0x82984`, `0x829CE`): flag service `0xD1 R5=0xFD`, `0xD2`,
`0xD1 R5=0xFE`, `0xD0 R5=1`; sets `[0x8020030C]=3` then `=1`, and `0x42`
low bits `=2`.

ISR dispatch tables (big-endian words, from `ramdata.bin`):

`0x8008BDDC` (4 words, index `[0x8020030C]<<2`, used at `0x80083572`-`0x8008357E`):
`0x800834B0` (empty 5-instruction stub), `0x800834BA`, `0x800834F0`, `0x80083522`.
ISR `0x80083550`: `0x80083562 LDUB @[0x80200100],R0`; if 0 set it to 1
(`0x80083568/6A`); `0x80083576 LDI:32 #0x8008BDDC,R13`; `0x8008357E CALL @R0`;
`0x80083584 BANDH #0xE,@0x40`; `RETI`.

`0x8008BDEC` (5 words, index `[0x8020030D]<<2`, used at `0x80083494`-`0x800834A0`):
`0x8008333E`, `0x8008335C`, `0x800833B2`, `0x800833E2`, `0x8008343A`.
ISR `0x8008345A` first tests `BTSTL #0x8,@0xB2`: if set it clears `[0x10E]`,
sets `0xB2` bit7 and flags `0xD0 R5=0x20`; otherwise dispatches through the table.
Key state handler `0x8008335C`: `0x8008336A` set `0x5000010C` bit4,
`0x80083374` `[0x10E]=0`, `0x80083378 LDUH @(4,0xB0),R0`, `AND #0xFF` →
`[0x8020030A]` (command) at `0x80083384`, second identical read →
`[0x80200306]` (length) at `0x80083394`, `0x8008339E` `[0x8020030D]=0`, flag
`0xD0 R4=1,R5=0x10`. Handler `0x800833E2`: `0x80083402 DMOVH @0x0B4,R13`,
low byte compared with `[0x80200308]` at `0x80083416`, then flag `0xD0 R5=0x10`
or `0x20` (`0x80083422`/`0x80083430`). Handler `0x80083594` (INT#46) does
`0x800835A0 [0x10E]=0`, `0x800835A8` set `0x5000010C` bit4,
`0x800835B2 [0x8020030D]=0`, `0x800835BC INT svc 0xD0 R4=1,R5=0x40`.

`[unknown]` Whether the two `LDUH @(4,0xB0)` reads in `0x8008335C` return two
successive halfwords of a FIFO (our reading of the header protocol) or the same
register twice; that is a peripheral behaviour, not visible in the bytes. Settle
with a modelled `0xB0` device or a logic-analyser/register trace on the camera.

### Timeouts / retries `[code]`

- Event-flag waits use `INT svc 0xFFFFFF56` with `R4=1`, `R5=1`, `R6=0x74` (wait
  pattern), `R7=2`, `R13=0x64` (100) at `0x80082B62`, `0x80082BC8`,
  `0x80082DEE`, `0x80082FB2`, `0x800830D2` (`R13=4`), `0x8008311C` (`R13=4`),
  `0x80083160` (`R13=7`); the result is stored to a local word
  (`ST R13,@R4`) then tested `(x & 0x74) == 0x10`. `R13=0x64` is 100 in the
  "timeout" argument position for the kernel handler `0x800811E4`; whether it is
  milliseconds is `[unknown]`.
- Chunk size `[0x80200305]` ≥ `0x80` is split at `0x80082D28`-`0x80082D4E`:
  first chunk `0x80`, remainder `[0x80200305]-0x80+1`. `0x80082E40`-`0x80082EE4`
  loops over remaining chunks with a flag wait per chunk; failure returns `R4=0`.
- Timer word `[0x100]` is recomputed per chunk at `0x80082D86`-`0x80082DB6` and
  `0x80082E84`-`0x80082EB4`: `chunk*0x3C`, `+0x7D0` (or `+0x1F4`), `*0xE1`,
  `(x + x>>15) >> 1`, `CALL 0x8008BB3A` with `R5=3` (divide), `ST R4-1,@0x100`.
  `[emulator]` `send 1` (chunk 4) wrote `0x0001481F` at `0x100`; `send 2` (chunk
  9) wrote `0x00017411`. Fixed values `0x249EF`, `0x36EE7`, `0xEA5`, `0x8C9`
  are used in init/abort paths.
- There is **no static retry counter** in the serial functions: each chunk loop
  either continues or returns `R4=0`, and the task loop then calls `0x80082FEE`
  with `R4=0` and repeats from the top. Whether the peripheral retries is `[unknown]`.

---

## (d) EVERY command, read/write ranges, error paths

`[code]` Command numbers are the byte in `[0x8020030B]` (outgoing, from the dlist)
and `[0x8020030A]`/`[0x80200309]` (incoming, from `0xB4` via ISR `0x8008335C`).
Valid: **1 and 2**. Command 0 and ≥3 are rejected in both gates.

**Common pipeline for a valid command** (state → PCs): idle `0x800828A0` →
`CALL 0x800829E6` (poll outgoing command from `0x802000CC` list via `0x80083210`) →
`DMOVB #0x43,@0xB0` (`0x800828A6`) → `CALL 0x80082A64` (validate + send cmd/length
header) → `CALL 0x80082BE8` (validate incoming cmd + compute chunk size) →
`CALL 0x80082C5E` (zero buffers, copy source, append checksum, send chunks) →
`CALL 0x80082EF0` (sum incoming bytes, ACK/NAK, wait flag, final copy) →
`CALL 0x8008285E`, `CALL 0x80083258` (record-handler dispatch), `R4=1`,
`CALL 0x80082FEE` (finish/reset peripheral) → `BRA 0x800828A0`. Any of the four
returning `R4=0` → `CALL 0x8008285E`, `R4=0`, `CALL 0x80082FEE`, loop.

**Command 0 / ≥3 (rejected)** `[code]`: `0x80082AD6`/`0x80082AD8`/`0x80082ADC`
zero `[0x80200308]`/`[0x80200307]`; `0x80082C1E`/`0x80082C20`/`0x80082C24` zero
`[0x80200309]`/`[0x80200306]`. No record pointer is computed. `0x80082A64` still
performs the peripheral-bit and event-flag sequences and returns `R4` from
`0x80082BDE`. Record 0 exists in `ramdata.bin` (`word0=0`, `word1=0`, `word2=2`,
`word3=0x800835C6`) but its index can never be selected by the two gates; the
`0x800832CE` computed call is guarded by `[0x80200308] != 0` (`0x80083280`).

**Command 1** `[code]` + `[emulator]`:
- Record pointer `0x8008BDBC`; `word0 = 0x8008BE00`, `word1 = 3`.
- READ: `0x80082CDA` copies `R6=[0x80200307]=3` bytes from `0x8008BE00` into
  `0x80200203` (transmit). `[emulator]` `send 1` read `AA AA AA`; checksum
  `0xFD` appended at `0x80200206`; 4 halfword data transfers (`[0xBE]=4`).
  Other reads: `0x80200203` (checksum accumulate), `0x80200103` (receive),
  `0x8008BDAC+0x10` (record words), `0x80200303..0D`, `0x802000F8/FC`.
- WRITE: final copy at `0x80082FDE CALL @R12 ; 0x8008BC66` with
  `R4=word0=0x8008BE00`, `R5=0x80200103`, **`R6=[0x80200306]`** (incoming length,
  NOT clamped to word1) at `0x80082FD4`. `[emulator]` `verify 1 3` wrote exactly
  `0x11 12 13` to `0x8008BE00-02`; `verify 1 255` wrote 255 bytes
  `0x8008BE00-0x8008BEFE` (263 changed bytes total including peripheral/state),
  overwriting the constant table at `0x8008BE04` and the 15-word computed-jump
  table `0x8008BE64-0x8008BE9C` used by `0x8008723C`/`0x80087244`.
- Static bound: `[0x80200306]` is a byte (0..255) written only by ISR
  `0x80083394` from `LDUH @(4,0xB0) & 0xFF` or zeroed at `0x80082C24`; so
  **≤255 bytes** starting at `0x8008BE00` are writable on this path, not ≤3.
  `[doc claim]` `RECOVERY-DEEP.md` §3.4 "≤3 bytes" corresponds to the *record's
  expected* length (word1), not to the copy count. `[unknown]` Whether a real host
  can supply a length >3 with a valid checksum/flag handshake (needs a peripheral
  model); settle by the emulator plus a device model, or a camera trace.

**Command 2** `[code]` + `[emulator]`:
- Record pointer `0x8008BDCC`; `word0 = 0x802000C0`, `word1 = 8`.
- READ: the transmit source is still `0x8008BE00` (`0x80082CCE`), now with
  `R6=[0x80200307]=8` → `[emulator]` `send 2` read
  `AA AA AA 00 00 00 00 02`, appended checksum `0xF5` at `0x8020020B`,
  `[0xBE]=9`. Other reads as for cmd 1.
- WRITE: `0x80082FDE` with `R4=0x802000C0`, `R6=[0x80200306]` ≤255 bytes.
  `[emulator]` `verify 2 8` wrote `0x11..0x18` to `0x802000C0-C7`;
  `verify 2 64` wrote 64 bytes `0x802000C0-0x802000FF`, including
  `[0x802000F8]=0x494A4B4C` and **`[0x802000FC]=0x4D4E4F50`** (the record
  pointer for the computed call at `0x8008327C`); `verify 2 255` wrote
  `0x802000C0-0x802001BE` with `[0x802000FC]=0xD3D4D5D6`. This region also
  contains `0x802000CC`/`0x802000D4` (dlist), `0x80200100/101/102` (flags) and
  part of the receive buffer. No write from this path reaches
  `0x80080000-0x800800E0`, `0x8008C200-0x8008C600`, `0xDFFFC`, `0x50000119`
  or `0x50000102` (`[code]` address arithmetic + `[emulator]` watched-byte diff).

**Error paths** `[code]`: (1) `0x80082AD6` invalid outgoing cmd → zero state,
still returns after flag wait; (2) `0x80082B68 MOV R12,R4` after svc `0xFFFFFF56`
→ `0x80082B6E R4=0`, `0x80082B70 BRA 0x80082BE0` (syscall failure);
(3) `0x80082BDE` `(x & 0x74) != 0x10` → `R4=0`; (4) `0x80082DFE` flag wait
failure → `0x80082E02 R4=0`, `0x80082EE8` return; (5) `0x80082E38 BTSTL #0x4,@0xB2`
if bit 2 set → `0x80082E3C R4=0`; (6) `0x80082F68` checksum mismatch → NAK
`0xFF` at `0xB4` (does **not** by itself stop the copy — `[emulator]`
`verifybad 2 8`); (7) `0x80082FC2` event-flag wait failure → `R4=0`;
(8) `0x80082FC8` `[0x80200309]==0` → skip copy, `R4=1` at `0x80082FE0`;
(9) `0x80082FEE` with `R4=0` uses abort/reset branch at `0x80083098`-`0x800830EA`;
with `R4=1` uses `0x80083136`-`0x800831A6` (full peripheral re-init, `[0x100]=
0x36EE7`/`0x249EF`, `[0xB0]=0`, `[0xBD]=0x0C`, `[0xB0]|=0x80`, `[0xB1]=0x45`).

**Record handler `0x800835C6` — verified empty** `[code]` + `[emulator]`:
`0x800835C6 ST RP,@-R15`, `0x800835C8 ENTER #0x004`, `0x800835CA LEAVE`,
`0x800835CC LD @R15+,RP`, `0x800835CE RET`. `[emulator]` `empty`: exactly those 5
PCs, **0 changed bytes** in all watched ranges. It is reached from both computed
calls `0x8008327C` (guarded by `[0x80200309]!=0` at `0x8008326C`) and
`0x800832CE` (guarded by `[0x80200308]!=0` at `0x80083280`) because word3 of all
three records is `0x800835C6`. `[emulator]` `dispatch 1` executed both
`0x8008327C` and `0x800832CE`, both landing on `0x800835C6`, 0 writes.

`[code]` D5100 hint names from `bootflashD5100.dfr.txt` are **not applicable** to our
bytes (checked body at each address): `0x80082C96` = `NOP` (not `task_0x03`),
`0x80082C80` = `STB R0,@(R14,-0x03)` inside `0x80082C5E` (not `startTask_0x03`),
`0x80082C38` = `LDI:32 #0x802000FC,R12` (not `getTimeMs`),
`0x800835C8` = `ENTER #4` (the 2nd instruction of the empty handler, not
`setupDlistItems`), `0x80083618` = `LDI:8 #0xFE,R5`, `0x800836D8` = `LDI:8 #0x04,R1`,
`0x80083916` = `LDI:32 #0x800874B4,R12` (not `ReloadTimer_InterruptHandler`).
Agent F's `6-d5100-hints.md` independently marks these DIFFERS `[doc claim]`.
`0x800835D0` (a real function that initialises `0x80200310`) has no static
reference in `ramcode.asm` — reached only via computed call, if at all `[unknown]`.

---

## (e) CRITICAL: flash routines and the boot decision

### Static call-graph proof `[code]`

Start `0x80082898`, graph construction as in (a), plus **all 16 computed CALL sites**
(two unresolved) and the resolved `JMP @Rn` pairs in the graph
(`0x80082DDA→0x80082EDE`, `0x80082EE4→0x80082DDC`). The computed jump
`0x80087244` and the RAM jump table `0x8008BD34` are outside the graph and are
treated separately below.

* 1334 reachable instruction starts (7 groups listed in (a)). **None** of the nine
  flash entries `0x80081C04`, `0x80081C5E`, `0x80081D46`, `0x80081D96`,
  `0x80081E34`, `0x80081E46`, `0x80081E60`, `0x8008158A`, `0x8008173C` is in the
  set, and no reachable instruction address lies in the card/flash range
  `0x800813D0`-`0x80081F00`.
* No literal constant in reachable instructions falls in `0x800813D0`-`0x80081F00`,
  `0xE0000`-`0xFFFFF`, equals `0xDFFFC`, `0x50000119`, `0x50000102`, or lies in the
  vector table `0x8008C200`-`0x8008C600` or task table `0x80080000`-`0x800800E0`.
  No direct branch/call target outside the reachable set exists.
* Census of **all** static references to the nine flash entries in `ramcode.asm`
  (every one is in the card task or flash helpers):
  `0x80081C04` ← `LDI:32`+`CALL @R12` at `0x80081674/7A`, `0x8008168E/94`,
  `0x800816AC/B2`, `0x80081E50/56`; `0x80081C5E` ← `0x800816DE/E4`,
  `0x800816FE/704`, `0x80081E6C/72`; `0x80081D46` ← `0x80081C2C`;
  `0x80081D96` ← `0x80081C82`; `0x80081E34` ← `0x80081CB0`, `0x80081D8A`,
  `0x80081DD6`; `0x80081E46` ← `0x80081804/0A`; `0x80081E60` ← `0x80081824/2A`;
  `0x8008158A` ← `0x80081566`; `0x8008173C` ← `0x8008157A`. `0xDFFFC` is
  referenced only at `0x80081948`/`0x8008194C` (card-task `0x80081944`); `0xE0000`
  only as `LDI:20 #0xE0000,R4` at `0x800817FC`/`0x80081816` (L830 destination).
* Static writes of the serial subsystem (193 store instructions in the reachable
  graph, plus the ISR handlers) target only: `0x40`-`0x42`, `0xB0`-`0xBE`,
  `0x100`/`0x10E`, `0x5000010C` bit 4, `0x802000C0`-`0x80200310` (state, buffers,
  record pointers, dlists), `0x8008BE00`-`0x8008BEFE` (command 1 copy), the
  serial task's own stack frame near `0x80202D08`, and kernel-list objects at
  `0x802000CC`/`0x802000D4`. **No static write** to `0x50000119`, `0x50000102`,
  `0xDFFFC`, `0x8008C200`-`0x8008C600`, `0x80080000`-`0x800800E0`, or the
  vector-table bytes.
* Direct command destinations: cmd1 `0x8008BE00` + ≤255 bytes, cmd2
  `0x802000C0` + ≤255 bytes. Neither range overlaps the boot-decision addresses.

**Conclusion (exact):** `[code]` **no static reference found (computed call not
excluded)** from the serial task to any flash routine or boot-decision address.
`[unknown]` Whether a computed call/jump reaches them — and this is not merely a
formality: the two unresolved computed CALLs at `0x8008327C` and `0x800832CE` load
their target from `[record_pointer + 0xC]`, and that record pointer (`[0x802000FC]`
or `[0x802000F8]`) is **inside the command-2 write range**, proven by `[emulator]`
`verify 2 64`/`2 255`. Therefore "computed call not excluded" is a concrete
open path, not a theoretical disclaimer.

### Emulator proof with documented stubs `[emulator]`

* `hijack`: seeded `[0x802000FC]=0x80200400`, a synthetic 16-byte record at
  `0x80200400` with word3 `0x80081E46`, `[0x80200309]=1`, `[0x80200308]=0`,
  and stop-before all nine flash entries. Real `0x80083258` code executed PCs
  `0x80083258,5A,5C,5E,64,6A,6C,6E,70,76,78,7A,7C` and **stopped before
  `0x80081E46`** (13 instructions), 0 changed watched bytes. This proves the
  computed call at `0x8008327C` can reach a flash-erase wrapper **under synthetic
  state**; it does not prove a real host can create that state.
* `verify 2 64` / `2 255` prove the synthetic state is reachable through the real
  command-2 write path (with synthetic record bytes, a synthetic checksum and a
  stubbed event-flag result). `verify 1 255` proves the command-1 path can
  overwrite the computed-jump table `0x8008BE64-0x8008BE9C` used by
  `0x80087242 LD @(R13,R12),R12` / `0x80087244 JMP @R12`.
* `task`, `dispatch 1`, `empty`, `send 1/2`, `verify 1 3`, `verify 2 8`,
  `verifybad 2 8`, `checksum 1 3`, `copy 5/64`: **no flash entry reached**, no
  write to any boot-decision address (watched ranges include `0x50000100-10F`,
  `0xDFFFC`, `0x80080000-0x800800E0`, `0x8008C200-0x8008C600`).
* `[unknown]` Whether the real kernel's event-flag wait returns the pattern that
  lets the checksum-verified copy happen with an oversized length; whether the
  `0xB0` FIFO delivers such a record; whether the modified record pointer survives
  until `0x80083258`; whether a computed call into the flash wrapper would actually
  erase/program (flash is plain RAM in the emulator). Settle: emulator with a
  modelled `0xB0` peripheral, real kernel-state image and a flash model, plus
  watchpoints on every `CALL @Rn`/`JMP @Rn` and on the nine flash entries; or a
  camera trace that is out of scope here (flash risk).

`[doc claim]` `RESIDENT-CODE.md` §3: "The flash routines are called only from the
card task, so no flash path from the serial link was found." Our census confirms
"called only from the card task" for **static** references; the computed-call path
above must be added to that claim. `RECOVERY-DEEP.md` §3.5 `[doc claim]`: "Every
negative is 'no static reference found (computed call not excluded)'" — consistent.

---

## (f) Emulator harness

Harness (source + `.class` + logs) only at
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent4\AgentD_SerialTask.java`.
Compiled/ran with `javac/java 21` against
`tools/nikon-firmware-tools/Java/Emulator/batch_build/NikonEmulator.jar` and
`lib/commons-lang3-3.1.jar`, pattern from `tools/fr-harness/PlayProof.java`:
`DebuggableMemory(false)`, `FrCPUState`, `Platform(new MasterClock())`,
`FrEmulator`, `FrInterruptController`, `emu.onClockTick()` loop.

**Loaded real bytes**: `resident.bin` file offsets `0xC54`→`0x80080000` (`0xE0`),
`0xD34`→`0x800800E0` (`0x12F0`), `0xC1C`→`0x80200000` (`0x38`),
`0x1FC00`→`0x8008C200` (`0x400`); `ramcode.bin` at `0x800813D0`;
`ramdata.bin` at `0x8008BCD8`. Zero-filled `0x80200038`-`0x80200557` (copy block).
Mapped pages: `0x0`, `0xD0000`, `0x50000000`, `0x80070000`, `0x80080000`,
`0x80090000`, `0x800A0000`, `0x80200000`, `0x80210000`, `0x9D380000`, `0x9D390000`.
`SP=SSP=0x80202D08` (task 3 stack from the task table), `RP=0x9D380020`,
`TBR=0x8008C200`, STOP = `BRA self` at `0x9D380020`.

**Stubs (exact)**: `INT #0x40` vector word `0x8008C4FC = 0x8008C500` and
`0x8008C500 = 0x9730 (RETI)` — i.e. every syscall executes the project's
`FrInterruptController` vector fetch, one `RETI`, and returns with registers
unchanged; no REALOS kernel, no flag/semaphore/task semantics. Additionally:
`verify*`/`verifybad` set `R13=0x10` at PC `0x80082FB4` (the NOP after the
event-flag wait `INT` at `0x80082FB2`) to synthesise a successful flag pattern
(this is applied 4× per run because the post-PC stub fires on every visit).
`hijack` seeds a synthetic 16-byte record and pointer. `copy` seeds R4/R5/R6
directly. Stop-before set = nine flash entries + STOP. Watched byte ranges:
`0x40-0x4F`, `0xB0-0xBF`, `0x100-0x10F`, `0x50000100-0x5000010F`, `0xDFFFC`,
`0x80080000-0x800800DF`, `0x8008C200-0x8008C5FF`, `0x8008BDAC-0x8008BEFF`,
`0x80200000-0x802003FF`; snapshot before/after printed as a byte diff.

**Seeds per mode** (everything else is 0 from the mapped plain RAM):
`task`: `[0x8020030B]=1`, `[0x80200101]=1`; `checksum <cmd> <len>`:
`[0x8020030B]=cmd` (and re-init with `[0x8020030A]=cmd`, `[0x80200306]=len`);
`send`: `[0x80200308]=cmd`, `[0x80200307]=word1`, `[0x80200309]=cmd`,
`[0x802000FC]=0x8008BDAC+16*cmd`, `[0x80200305]=word1`,
`[0x80200303]=cmd+word1`;
`verify <cmd> <len>`: `[0x8020030A]=[0x80200309]=cmd`,
`[0x80200306]=len`, `[0x80200304]=cmd+len`,
`[0x802000FC]=0x8008BDAC+16*cmd`, synthetic payload `0x11+i` at
`0x80200103+i` and byte `0xFF-(seed+payload)` at `0x80200103+len`;
`verifybad`: same but check byte `0x00`;
`dispatch`: `[0x80200309]=[0x80200308]=cmd`,
`[0x802000FC]=[0x802000F8]=0x8008BDAC+16*cmd`;
`hijack`: as in (e); `copy`: R4=`0x8008BE00`, R5=`0x80200103`, R6=len,
payload `0x40+i`.

**Results** (full PC traces and byte diffs in `log-*.txt`):

| mode | reason / key PCs | writes |
|---|---|---|
| `task` | LIMIT 2430 steps, 428 distinct PCs; init `0x800828F0`, `0x800831B0`, `0x80087C6E`, loop `0x800828A0`, `0x800829E6`, `0x80082A64` invalid-cmd branch `0x80082AD6`, `0x80082FEE` | 21 bytes: `0x41=0x10`, `0x42=0x02`, `0xB0=0x40`, `0xB1=0x45`, `0xBD=0x0F`, `0xBE=0x02`, `[0x100]=0x249EF`, `0x5000010C=0x10`, `0x802000CC/D0=0x8020 00CC`, `0x8020030B=0`, `0x8020030C=1`, `0x8020030D=1` |
| `checksum 1 3` | `0x80082A64` 97 steps (96 distinct PCs), `0x80082BE8` 37 steps | `[0x802000F8]=0x8008BDBC`, `[0x80200307]=3`, `[0x80200303]=4`, `[0x80200308]=1`, `[0x8020030D]=1`, `[0xB0]=0x12`, `[0xB5]=3`, `[0xBE]=2`, `[0x100]=0x249EF`; second: `[0x802000FC]=0x8008BDBC`, `[0x80200304]=4`, `[0x80200305]=3`, `[0x80200309]=1` |
| `send 1` | 1827 steps, 222 distinct PCs; `0x80082CEE-2D0A`, `0x80082D16-1E`, `0x8008BB3A`, `0x80082DDC-2EE4` | `[0x80200303]=0x02`, `0x80200203..=AA AA AA FD`, `[0xB5]=0xFD`, `[0xBE]=4`, `[0x100]=0x1481F`, `[0x10E]=0x000B` (13 bytes) |
| `send 2` | 1967 steps | `[0x80200303]=0x0A`, `0x80200203..=AA AA AA 00 00 00 00 02 F5`, `[0xB5]=0xF5`, `[0xBE]=9`, `[0x100]=0x17411` (13 bytes) |
| `verify 1 3` | 148 steps, 115 distinct PCs; ACK path `0x80082F6A/6E`, `0x80082FDE`, `0x8008BC66` | 11 bytes incl. `0x8008BE00-02 = 11 12 13`, `[0x80200304]=0x3A`, `[0xB5]=1`, `[0xBE]=1`, `[0x8020030D]=3` |
| `verify 2 8` | ACK path, `0x80082FDE` | 16 bytes incl. `0x802000C0-C7 = 11..18` |
| `verify 2 64` | 1124 steps | 72 bytes; `[0x802000F8]=0x494A4B4C`, `[0x802000FC]=0x4D4E4F50` |
| `verify 2 255` | 4180 steps | 262 bytes; `[0x802000FC]=0xD3D4D5D6`; write range `0x802000C0-0x802001BE` |
| `verify 1 255` | 4180 steps | 263 bytes; `0x8008BE00-0x8008BEFE`, jump table `0x8008BE64` overwritten |
| `verifybad 2 8` | 227 steps; NAK `0x80082F72/74/76` **and** copy `0x80082FDE` | same 8-byte dest write as `verify 2 8` (16 bytes total) |
| `dispatch 1` | 58 steps; `0x8008327C`, `0x800835C6..CE`, `0x800832CE` | 0 |
| `empty` | 5 steps: `0x800835C6,C8,CA,CC,CE` | 0 |
| `copy 5` / `copy 64` | 24 / 260 steps; 8 distinct PCs | exactly 5 / 64 bytes to `0x8008BE00` |
| `hijack` | 13 steps, `STOP_BEFORE 0x80081E46` at `0x8008327C` | 0 |

**Emulator limits** `[emulator]`/`[code]`: `DebuggableMemory(false)` = plain RAM;
no `FrIoPort`/`ExpeedPinIoListener`, no front panel, no `0xB0` peripheral model, no
DMA, no external interrupts (no `INT#20/#27/#46` can be raised; vector words are
just data except for the `INT #0x40` stub), no REALOS/µITRON kernel or task
switching (all 34 syscall sites go to `RETI`), no real flash/SD/USB/camera, no
sensor/codec. `INT #0x40` is a stub, so `R12`/`R13` after syscalls are synthetic;
the `task` run therefore does not model what the kernel would return. All emulator
results are facts about the stock bytes under synthetic state, not camera behaviour.

---

## (g) Explicit unknowns and what would settle them

| unknown | what would settle it |
|---|---|
| Identity/register map/pins of the `0xB0` block, `0x40-0x42`, `0x100`, `0x10E`, `0x50000107` bit 4, `0x5000010C` bit 4 | SoC datasheet/peripheral map/schematic, or emulator with a `0xB0` device model; camera register reads during a serial exchange |
| Which hardware IRQ is INT#20/#27/#46, and whether they belong to `0xB0` | SoC interrupt map; `FrInterruptController.processInterrupt` with a modelled device |
| Whether `0xB4` reads are a FIFO (cmd then length) or a latched register | peripheral model or hardware trace |
| What the other end of the link is (`RESIDENT-CODE.md` §3 `[doc claim]`: `[unknown]`) | board-level trace of the serial lines; service-tool documentation |
| Whether an oversized length (>3/8), valid checksum and flag pattern can be delivered by a real host | emulator with a modelled `0xB0` device and real kernel-state image; camera-side observation |
| Whether a corrupted `[0x802000FC]`/`[0x802000F8]` survives to `0x8008327C`/`0x832CE`, and whether a computed call into a flash routine actually erases/programs | emulator with kernel + peripheral + flash model and watchpoints on every `CALL @Rn`/`JMP @Rn` and the nine flash entries; camera test only with explicit flash-risk approval |
| Whether the computed-jump table `0x8008BE64-0x8008BE9C` or dlist/`0x800835D0` code is ever reached at runtime | call-graph census of `0x8008723C` and all computed jumps with dynamic traces |
| Meaning of word2 in each 16-byte record, and of `0x80200310` structure | full kernel-state emulation or symbol table for this build |
| Exact semantics of kernel services `0xAB`, `0xD2`, `0xCB`, `0xC9`, `0xFFFFFF56` | trace handlers `0x80080A08`, `0x80081104`, `0x80080EFC`, `0x80080EBA`, `0x800811E4` with a kernel-state image |
| Whether `0x800835C8=setupDlistItems` etc. (D5100 hints) apply | already disproved by our bytes; see `6-d5100-hints.md` `[doc claim]` |

### Tagged summary (≤300 words)

`[code]` Task 3 (`0x80082898`, stack `0x80202D08`, priority 1) is one of four
configured tasks; started by `sta_tsk(3)` (`INT #0x40`, svc `0xE9`) from the card
task. Its loop calls `0x800829E6`, `0x80082A64`, `0x80082BE8`, `0x80082C5E`,
`0x80082EF0`, `0x80083258`, `0x80082FEE`. Static graph: 1334 instructions in 7
groups; 16 computed CALLs, two unresolved (`0x8008327C`, `0x800832CE`). Peripheral
`0xB0-0xBE` (119 accesses tabulated), `0x40-0x42`, `0x100`, `0x10E`, handshake
`0x50000107` bit 4 (read) / `0x5000010C` bit 4 (write); vectors INT#20, #27, #46,
#64. `[code]` Commands 1/2 use 16-byte records at `0x8008BDAC`, header = two
halfword writes to `0xB4` (command, length), checksum `0xFF - (cmd+len+payload)`
at `0x80082D16-1E` and `0x80082F5A-76`, ACK/NAK at `0x80082F6E`/`0x80082F76`,
ISR state tables `0x8008BDDC`/`0x8008BDEC`. `[code]`+`[emulator]` cmd1 writes
`0x8008BE00` and cmd2 `0x802000C0`, each with count `[0x80200306]` (a byte, ≤255),
**not** clamped to record word1; the record handler `0x800835C6` is empty (5
instructions, 0 writes). `[code]` No static reference found (computed call not
excluded) to flash routines or boot-decision bytes; all flash static calls are in
the card task. `[emulator]` A cmd-2 length-64 record overwrites the record pointer
`[0x802000FC]`; with a synthetic record the real code stops before flash wrapper
`0x80081E46`. `[doc claim]` The "273 instructions / ≤3-or-8 bytes" figures are
extended/corrected here. `[unknown]` Peripheral identity/pins, real-host
feasibility, computed-call outcomes on hardware — settle with a `0xB0` device and
kernel/flash models plus watchpoints.

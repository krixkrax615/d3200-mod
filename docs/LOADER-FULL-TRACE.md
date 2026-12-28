# Full trace of the hidden loader (2026-12-27)

Merged result of six parallel read-only studies plus the parent's independent
kernel syscall-dispatcher proof, for Claude Code's "FULL trace of ALL the hidden
loader's code" request and the follow-up "use the NikonHacker D5100 notes as hints
only, verify each against our bytes".

Study files (all under `docs/loader-full-trace-study/`):
`0-parent-syscall-proof.md` (parent), `1-byte-accounting.md` (A),
`2-function-census.md` (B), `3-hardware-and-magic.md` (C),
`4-serial-task.md` (D), `5-recovery-extras.md` (E), `6-d5100-hints.md` (F).
Every headline claim below was re-checked by the parent against the bytes, the
disassembly or a re-run of the agent's emulator harness.

**Strict rule:** prove by disassembly (`[code]`) or emulator (`[emulator]`),
otherwise `[unknown]` plus what would settle it. `[camera]` = quoted camera
observation, `[doc claim]` = quoted project note, `[guess]` = D5100-derived name
until the body is confirmed. Computed calls are not proof of absence. Never
promote `[emulator]`/`[inference]` to `[camera]`.

**Limits:** no USB, SD card, firmware build, flash, commit or push. Harnesses,
logs and run-address disassemblies were created only under
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\` and its `agent1`…`agent6`,
`parent-syscall`, `parent-hook` subfolders. New repo files are only this document
and the seven study files. No existing file was modified.

**Sources:** `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`,
`docs/RECOVERY-DEEP.md`, `docs/BOOT-AND-RECOVERY.md`, `docs/KERNEL-MAP.md`,
`docs/SYMBOL-TRANSFER-101-TO-104.md`; loader bytes at
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\`
(`resident.bin` 131,072 B at `0xE0000`, `resident.asm` 0xE0000–0xFFFFF with
60,684 instructions, `ramcode.bin` 43,272 B at `0x800813D0`, `ramcode.asm`
0x800813D0–0x8008BCD7 with 17,733 instructions, `ramdata.bin` 1,320 B at
`0x8008BCD8`); main disassembly
`%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`; decoded stock
image `...\decoded-d3200\b830104a.bin` (`mem = image_offset + 0x40000`, minus
the unused hole at offsets `0xA0000`–`0xBFFFF`); emulator Java sources/classes
under `tools/nikon-firmware-tools/Java/Emulator/`; run-address disassembly via
`com.nikonhacker.disassembly.fr.Dfr` with `-i`/`-m` config files.

---

## 0. Bottom line

- `[code]` The whole 128 KB resident image is partitioned into 19 disjoint
  classes summing **exactly 131,072 bytes**; 4,751 bytes are explicitly
  `[unknown]` (§1). Eight copy loops (one a proven no-op) copy seven blocks to
  RAM run addresses; the destination contents were verified byte-for-byte in the
  emulator (§2).
- `[code]` **363 function entries**: 2 in-place boot, 62 in the kernel-code copy
  block, 299 in ramcode; full caller listing with computed-call tables resolved;
  19 computed sites unresolved (9 `[unknown]` by address) (§3).
- `[code]` Complete hardware-register census, 10 syscall immediates used by 89
  `INT #0x40` sites, 27 syscall-table targets (25 real handlers + 2 stubs), 3
  tasks, 2 filenames, serial commands 1/2 with `0xFF − sum` checksum (§4–5, §7).
- `[emulator]` A **computed serial-command path** can reach the flash wrapper
  `0x80081E46` with a synthetic record pointer (stopped before execution); the
  port direction and hidden-command details are in §5. `[code]` no static
  reference found (computed call not excluded).
- `[code]` D5100 hints: the kernel syscall table and `-m` boundaries are the one
  strong match; ROM copy sources, sizes, TBR and most task/function addresses
  differ. Nothing in the hints adds a proven path to the entry condition (§6).
- `[emulator]` All results are facts about stock bytes under synthetic state, NOT
  camera behaviour. The emulator has no REALOS scheduler, no DMA, no external
  interrupts, no real flash/SD, no I/O-port model (§9).

---

## 1. Every one of the 131,072 bytes accounted for (item 1)

`[code]` Method (agent A §(a)): byte scans of `resident.bin`; a gapless linear
sweep of the 60,684 instruction boundaries in `resident.asm`; direct CFG
reconstruction from reset entry `0xE0000`; `Dfr` disassembly of every copy block
at its run address; literal-reference scan over all three images; `[emulator]`
copy-block proof. The 19 classes are disjoint; their sizes were re-summed by the
parent (3068+32+56+224+3000+108+1740+96+964+129+128+3+40264+2+3006+77164+32+32+1024
= **131,072**).

| class | range (file 0x… / mem 0xE0000+…) | bytes | tag |
|---|---|---:|---|
| C1 resident reset/init/copy code | 0x00000–0x00BFB (0xE0000–0xE0BFB) | 3,068 | `[code]` |
| C2 resident flash function `0xE0BFC` | 0x00BFC–0x00C1B | 32 | `[code]` |
| C3 0x80200000 pointer table | 0x00C1C–0x00C53 | 56 | `[code]` `[emulator]` |
| C4 kernel tables | 0x00C54–0x00D33 | 224 | `[code]` `[emulator]` |
| C5 kernel-code copy: CFG-reachable code (79 ranges) | discontiguous | 3,000 | `[code]` |
| C6 embedded ASCII banner + NUL | 0x00F8E–0x00FF9 (run 0x8008033A–0x800803A5) | 108 | `[code]` |
| C7 kernel-code copy: ambiguous (78 ranges) | discontiguous | 1,740 | `[unknown]` |
| C8 ramdata NUL-terminated strings (2 ranges) | discontiguous | 96 | `[code]` `[emulator]` |
| C9 ramdata 32-bit word tables (2 ranges) | discontiguous | 964 | `[code]` `[emulator]` |
| C10 ramdata byte-pattern tables | 0x02448–0x024C8 | 129 | `[code]` `[emulator]` |
| C11 ramdata zero padding | 0x024C9–0x02548 | 128 | `[code]` `[emulator]` |
| C12 0xFF tail of ramdata source | 0x02549–0x0254B | 3 | `[unknown]` |
| C13 ramcode copy: CFG-reachable code (192 ranges) | discontiguous | 40,264 | `[code]` |
| C14 0xFFFF tail of ramcode source | 0x0CE52–0x0CE53 | 2 | `[unknown]` |
| C15 ramcode copy: ambiguous (191 ranges) | discontiguous | 3,006 | `[unknown]` |
| C16 erased 0xFF run | 0x0CE54–0x1FBBF (0xECE54–0xFFBBF) | 77,164 | `[code]` |
| C17 version pointer + string | 0x1FBC0–0x1FBDF (0xFFBC0–0xFFBDF) | 32 | `[code]` |
| C18 erased 0xFF run | 0x1FBE0–0x1FBFF | 32 | `[code]` |
| C19 interrupt vector table | 0x1FC00–0x1FFFF (0xFFC00–0xFFFFF) | 1,024 | `[code]` `[emulator]` |

`[code]` 77,578 bytes are 0xFF in 230 runs (parent's independent scan); the two
large blank regions (C16+C18+C14) = 77,198; the other 380 are short runs inside
code/data. `[code]` Version string `Ver.0.03  Q0830 2011/09/12` with pointer
`0x000FFBC4`, read by main at `0x197EEE`, `0x206E78`, etc. `[unknown]` C7/C12/C14/C15
= 4,751 B are explicitly **not** claimed as code or data; what would settle them:
a full kernel-capable emulator run, control-flow reconstruction, or runtime reads.

`[code]` All 64 printable runs, NUL-terminated strings, word/byte tables,
filename patterns `R830????.BIN` / `L830????.BIN`, device strings `A:\`, `A:`,
`ATAM`, `VOL`, and magic values are inventoried with offsets and references in
`1-byte-accounting.md` §(d) and `3-hardware-and-magic.md`. `[code]` No `TEST`,
`SERVICE` string or third filename exists.

---

## 2. Copy blocks, run addresses, and what they contain (item 1)

`[code]` Instruction-by-instruction verification of `0xE0AEA`–`0xE0BEA`: 87
instructions / 258 bytes, **0 `CALL` instructions**; seven real copy loops plus
one zero-length fill. Exact sources/destinations/lengths (verified from the
verbatim loop code and by the emulator):

| loop | from | to (run address) | length | call sites / loop PCs |
|---|---|---|---|---|
| fill 1 | zeros | `0x80200038` | `0x520` | `0xE0AEA`–`0xE0B00` |
| fill 2 | zeros | `0x80200558` | `0` (no-op) | `0xE0B02`–`0xE0B12`, `R1=0` from `0xE0B02` |
| ptr table | `0xE0C1C` | `0x80200000` | `0x38` | `0xE0B14`–`0xE0B36` |
| ramcode | `0xE254C` | `0x800813D0` | `0xA908` | `0xE0B38`–`0xE0B5A` |
| ramdata | `0xE2024` | `0x8008BCD8` | `0x528` | `0xE0B5C`–`0xE0B7E` |
| kernel tables | `0xE0C54` | `0x80080000` | `0xE0` | `0xE0B80`–`0xE0BA2` |
| kernel code | `0xE0D34` | `0x800800E0` | `0x12F0` | `0xE0BA4`–`0xE0BC6` |
| vectors | `0xFFC00` | `0x8008C200` | `0x400` | `0xE0BC8`–`0xE0BEA` |

`[code]` Then `0xE0BEC LDI:32 #0x8008C200,R0`, `0xE0BF2 MOV R0,TBR`,
`0xE0BF4 LDI:32 #0x800802EE,R0`, `0xE0BFA JMP @R0` (indirect, not a direct
`JMP 0x800802EE`). TBR is set outside the `0xE0AEA`–`0xE0BEA` range.

`[emulator]` `agent1/CopyBlockProof.java` (re-run by the parent): stopped at
`pc=0xE0BFA` after 45,471 ticks, `TBR=0x8008C200`; all seven destinations
byte-equal to their sources; sentinel `0x80200558 = 0xA5` proves the zero-length
fill is a no-op; `ALL=true`.

Run-address contents (`[code]`, all disassembled/interpreted by `Dfr` at the run
address; artifacts in `loader-trace/agent1/`):

- Kernel tables `0x80080000`–`0x800800DF`: 56 big-endian words. `[code]` Key
  fields: `0x8008000C = 0x0003001C` (task-config header; count+1 = 4 tasks),
  `0x80080020 = 0x800813D0`, `0x80080024 = 0x80202508`, `0x8008003C = 0x80081968`,
  `0x80080058 = 0x80082898`, `0x80080074 = 0x800803D8` (idle loop),
  `0x80080064 = 0x800956E0`, `0x800800DC = 0x80081380`. `[emulator]` Agent E
  dumped the initialized TCBs after the 12 kernel init calls: task 1 record
  `0x80080010` (TCB `0x8009565C`, start `0x800813D0`, stack `0x80202508`,
  priority 3), task 2 `0x8008002C` (start `0x80081968`, priority 2), task 3
  `0x80080048` (start `0x80082898`, priority 1), task 4 idle `0x80080064`
  (start `0x800803D8`); `0x80202508` initialized with PC `0x800813D0`,
  PS `0x001F0030`, RP `0x800800F4`.
- Kernel code `0x800800E0`–`0x800813CF`: 2,122 instructions, 29 proven direct
  function starts; contains the INT #0x40 dispatcher (§7), `StartTaskScheduling`
  `0x800803A6`, kernel startup `0x800802EE`, 12 init calls
  `0x800803DA`…`0x8008061A`, the 176-halfword syscall offset table at
  `0x800800FC`–`0x8008025B`, and the banner at `0x8008033A`–`0x800803A5`
  (branched over by `0x80080338 BRA 0x800803A6`).
- Vectors `0x8008C200`–`0x8008C5FF`: 256 big-endian words; 244 defaults
  `0x800800F4` (→ endless `0x5000010C` toggle at `0x80087DA2`), 11 distinct
  values, `0xFFFFC`/`0x8008C5FC = 0x000E0000`. `[emulator]` `AgentC_VectorFetch`
  confirms `TBR+0x3FC-imm*4` and every target.
- `0x80200000` table: 14 big-endian words `0x8008BD28, 0x8008219A, 0x80082290,
  0x80082332, 0x80082374, 0x8008245C` + 8 zeros.
- `0x80200038` zero fill (0x520 B), `0x80200558` sentinel/no-op.
- ramdata `0x8008BCD8`–`0x8008C1FF`: strings, 32-bit word tables, byte-pattern
  tables, 128 zero bytes; 27 reference sites in ramcode.
- ramcode `0x800813D0`–`0x8008BCD7`: mapping byte-identical to `ramcode.asm`;
  241 direct `CALL` starts.

---

## 3. Census of every function and its callers (item 2)

`[code]` **363 function entries**: R (in-place boot) 2, K (kernel-code copy) 62,
C (ramcode) 299; each with exact start/end, instruction count, byte size and
boundary evidence in `2-function-census.md`. 54 additional computed-`JMP` targets
are listed separately as `[unknown]` entry-vs-shared-tail. Identification used
prologue patterns (`ST RP,@-R15` + `ENTER`, `STM0`/`STM1` + `RET`, vector
targets, task-start addresses).

`[code]` Call graph: full caller listing with exact call sites; constant
propagation agreed with all `Dfr` annotations (752/752, 720/720, 29/29).
Resolved tables: 256-word vector table, 4-task table, 176-entry INT #0x40
syscall table (→ 27 handlers), nine ramdata jump tables, the `0x80200000`
init-pointer table, and every `LDI:32 #addr,Rn` + `CALL @Rn` pair (656 computed
`CALL`, 95 computed `JMP` sites). 19 unresolved computed sites: 10 settled by
`[code]`/`[emulator]`, 9 remain `[unknown]` **by address** with settling traces.
35 prologues have no static reference ("computed call not excluded").

`[code]` Task chain proven: autorun task `0x800813D0` calls `0x80082882`
(computed), `0x80081442` (event-flag wait + `CALL @R12 ; 0x800832D8`) and
`0x800813E6 CALL 0x8008146A` (card task). LED task `0x80081968`; serial task
`0x80082898` started by `sta_tsk(3)` (`INT #0x40`, svc `0xE9`) from the card
task. `[emulator]` `parent-hook/HookCardChainProof.java`: from `0x800813D0` with
three stated stubs (`0x80082882`, `0x800832D8`, INT #0x40 → RETI), real bytes
reach `0x8008146A` in 58 ticks.

`[code]` D5100-name transfer: **92 of 124 `-s` names do not match our bytes**;
the kernel syscall handler addresses are the exception (§6).

---

## 4. Hardware ports, inputs, magic values, hidden commands (item 3)

`[code]` Complete census over `resident.asm` (60,684 insns), `ramcode.asm`
(17,733) and the kernel-code block re-disassembled at `0x800800E0`:
86 resident + 5 ramcode distinct `0x5000....` bytes (128+33 `LDI` sites,
117+21 resolved accesses, widths/values/branches tabulated); 5 `0x6400....`
constants (177 sites) with four proven SD-host helpers and bits 16/18
extraction (`0x800825B4` on `0x64000024`); 130 chip-setup registers (65 mirrored
`0x4007`/`0x4017` pairs, with 12 hardware-status poll loops); flash unlock
`0x40AAA`/`0x40554` (`0xAA/0x55/0x80/0xA0/0x30/0xF0`); `0xB0`–`0xBE`,
`0x40`–`0x42`, `0x100`, `0x10E` small peripheral; 28 `0x8000xxxx` error codes
(96 sites); 42 `0x8020....` constants (195 sites); 5 `0x80800000` sites;
**no `0x9Dxxxxxxxx` constant** (`0x9D380020` is a harness sentinel).

`[code]` Inputs that change behaviour: reset gate bit 2 of `0x50000119`
(`0xE0270`/`0xE0286`), blank `[0xDFFFC]`, serial handshake bits, `0x55AA` MBR
signature, `0xFF−sum` checksum, R/L file sizes (`[handle+0x14]`),
`0x8009551F` bits 0/6, `0x80200038` blink/step counter, 3-attempt loops,
`0x8009577C` kernel phase word (0→1→2), `[0x80200306]` incoming serial length.
`[code]` Hidden structures: serial commands 1/2, 3×16-byte record table at
`0x8008BDAC`, empty handler `0x800835C6`, 30-entry command table, 10 syscall
immediates, 12 non-default vectors, strings `A:\`, `A:`, `ATAM`, `VOL`,
`R830????.BIN`, `L830????.BIN` and the version/banner. No `TEST`/`SERVICE`
mode string or third filename exists.

`[emulator]` Agent C's real-byte runs prove the bit-2 → bit-7-of-`0x50000102`
copy and three reset outcomes with synthetic RAM; `jshell` decodes the FR bit-op
formats. `[unknown]` 23 tagged items with settling methods (SoC datasheet, D3200
port model, runtime/USB reads, kernel-capable emulator) — none performed.

---

## 5. The serial task in full (item 4)

`[code]` Setup: kernel config `0x8008000C = 0x0003001C` drives **4 task
records** (count+1), including idle `0x800803D8`. Task 3 = `0x80082898`, stack
`0x80202D08`, priority 1, started by `sta_tsk(3)` from the card task. Full
static graph: 1,334 instructions in 7 groups, 16 computed `CALL`s (2
unresolved). The earlier `[doc claim]` "273 instructions" is not reproduced with
a stated convention; replaced by exact addresses. 34 `INT`/syscall sites;
dispatcher `0x80080264` and handler addresses proven from the kernel table.

`[code]` Peripheral: 119 resolved accesses to `0xB0`–`0xBE`, `0x40`–`0x42`,
`0x100`, `0x10E`, `0x50000107`, `0x5000010C`; bit-op masks proven from
`FrInstructionSet.java`; vectors INT#20/27/46/64 with corrected TBR slots.
Identity/pins `[unknown]`.

`[code]` Protocol: 3 × 16-byte records (`cmd<<4` index from `0x8008BDAC`),
checksum `0xFF − sum` proven on both sides (`0x80082D16`–`0x80082D1E` send,
`0x80082F5E`–`0x80082F66` receive), state tables, ACK/NAK, timeouts, error
paths. Commands: 0 rejected; 1 and 2 valid; ≥3 rejected. Record word0 =
destination buffer (`0x8008BE00` for cmd 1, `0x802000C0` for cmd 2), word1 =
length, word3 = handler (`0x800835C6` empty for both).

`[code]` **Critical correction:** the final copy uses `[0x80200306]` (a byte,
≤255) at `0x80082FD4`/`0x80082FDE CALL @R12 ; 0x8008BC66`, **not** record
word1; cmd 1/2 can write ≤255 bytes. `[emulator]` `verify 1 3` wrote exactly
`0x11 12 13`; `verify 1 255` wrote 255 bytes `0x8008BE00`–`0x8008BEFE`.
`[emulator]` cmd 2 with length 64 overwrites record pointer `[0x802000FC]` that
feeds `0x8008327C CALL @R0`; a synthetic record makes the real code reach
`0x80081E46` (L830 erase wrapper) and stop before it (`log-hijack.txt`, 13
distinct PCs, 0 changed bytes). `[code]` No static reference found (computed
call not excluded) — with that concrete emulator path, not a theoretical
disclaimer. This is the only proven non-card route into a flash wrapper.

`[emulator]` Harness `agent4/AgentD_SerialTask.java`, exact stubs/seeds and logs
in `agent4/`; limits: no kernel, DMA, external interrupts, real serial device,
real flash/SD, I/O ports. No flash routine was executed in any run.

---

## 6. D5100 NikonHacker notes, used as hints only (new item)

Hints only: `tools/nikon-firmware-tools/Java/Emulator/conf/bootflashD5100.dfr.txt`
(203 lines, ~200 `-s` symbols) and the bootloader section of `b640101b.dfr.txt`
(lines 324–345 "ROM Bootloader Area 0x000e0000-0x000fffff", 1214–1225 "Copy of
Bootloader Area to RAM", symbols 2168–2191). No D5100 boot-flash image exists in
the repo (only `firmware/extracted-d5100/D5100Update/D5100_0102.bin`, an official
update container) — `[code]`.

`[code]` **One strong match:** our own 176-entry u16 syscall offset table
(`0x800800FC`–`0x8008025B`, base `0x8008025C`) resolves to exactly the 27
handler addresses named in the D5100 hints, and the hint `-m` boundaries
(`0x800800E0`–`0x800800FB` CODE, `0x800800FC`–`0x8008025B` DATA:W,
`0x8008025C`–`0x80080339` CODE, `0x8008033A`–`0x800803A6` DATA:W,
`0x800803A6`–`0x8008137F` CODE, `0x80081380`–`0x80081393` DATA:L,
`0x80081394`–`0x800813CF` CODE) match the layout of our kernel-code copy block.
Names (`sys_set_flg`, `sys_clr_flg`, `sys_sta_tsk`, …) stay `[guess]` until each
body is confirmed.

`[code]` **Differences (verified with our bytes):**
- ROM copy sources: D5100 `-i` offsets `0x66C`/`0x74C`/`0x1FA8`/`0x1A3C` vs
  ours `0xC54`/`0xD34`/`0x254C`/`0x2024` — deltas +0x5E8, +0x5E8, +0x5A4,
  +0x5E8; the vector source is identical (`0x1FC00` = ROM `0xFFC00`).
- ramcode hint range `0x800813D0`–`0x8008C8A1` (0xB4D2) vs ours
  `0x800813D0`–`0x8008BCD7` (0xA908); ramdata hint `0x8008C8A4`–`0x8008CE0D`
  (0x56A) vs ours `0x8008BCD8`–`0x8008C1FF` (0x528).
- TBR: hint `-t 0x8008CE10` vs ours `0x8008C200`; main's hint
  `-m 0x000E0000-0x000E064B=CODE` etc. is a different ROM layout, and D5100
  crt-library ROM addresses are 0xFF in our image.
- `TryStartFirmwareEntry` (hint `0x8008197C`), `clearFlagsJumpToAddress`
  (`0x80081966`), `task_0x02` (`0x800819A0`), `task_0x03` (`0x80082C96`),
  `startTask_0x03` (`0x80082C80`), `loadFlashRFile` (`0x80081586`),
  `loadFlashLFile` (`0x80081760`), `FS_read` (`0x800896CA`), `SDDriver_*`
  mostly land mid-function/mid-instruction in our bytes. `[code]` Our analogues
  are `0x80081944`, `0x8008192E`, `0x80081968`, `0x80082898`, `0x80082882`,
  `0x8008158A`, `0x8008173C`, `0x800896CC`. `[code]` Our task table has 3 user
  tasks + idle; only `R/L830????.BIN`; **no `0x50000119` immediate in loader
  code**.

`[code]` **Entry-condition relevance:** nothing in the hints adds a proven path
or changes bit 2 of `0x50000119` / `[0xDFFFC]` before `0xE028C` — no static
reference found (computed call not excluded). No button/pin inferred.
`[unknown]` byte-level identity with the D5100 boot-flash kernel; what would
settle it: that image, the SoC manual, or a camera USB read (not performed).
Full verification table and per-symbol classification in `6-d5100-hints.md`.

---

## 7. Independent kernel syscall-dispatcher proof (parent)

`[code]` Vector word for INT #0x40 (ROM `0x1FEFC`, run `0x8008C4FC`) =
`0x80080264`. Dispatcher `0x80080264`–`0x800802DE`:
`handler = 0x8008025C + sign_extend16(*(u16)(0x8008025C + 2*R12))`, where `R12`
is the signed syscall number; key sites `0x800802A0 LSL #1,R12`, `0x800802A2
LDI:32 #0x8008025C,R13`, `0x800802A8 LDUH @(R13,R12),R12`, `0x800802AA EXTSH`,
`0x800802AC ADD R13,R12`, `0x800802AE CALL @R12`, `0x800802DE RETI`. Stubs:
`0x8008025C RET:D` + `LDI:8 #0xEF,R12` (status 0xEF); `0x80080260 RET:D` +
`LDI:8 #0xEC,R12` (status 0xEC). `[code]` 27 distinct targets (25 real
handlers, each used by exactly one table entry; 91 entries → 0x8008025C, 60 →
0x80080260).

`[code]` Census of all **89 `INT #0x40` sites** in `ramcode.asm`: 78 use
`LDI:8 #num,R12; EXTSB R12; INT #0x40`; 11 use
`LDI:32 #0xFFFFFF56,R12; INT #0x40` (e.g. `0x80082B5C`/`0x80082B62`). The 10
syscall numbers actually used: `0xD1` (23), `0xD0` (20), `0xAB` (16),
`0xD2` (5), `0xE7` (4), `0xE9` (3), `0xCB` (3), `0xC9` (3), `0xAD` (1),
`0xFFFFFF56` (−170, 11). `[code]` Correction: tracking "last `LDI:8 …,R12`"
produced false syscall numbers `0x2C`/`0x34` — those are SD-host register
offsets, and `0x56` as `LDI:8` is +86 not −170; those values resolve to
non-function addresses (`0x80078264`, `0x8008096A`, `0x8007D362`).

`[emulator]` `parent-syscall/SyscallDispatchProof.java`: real kernel bytes
copied to `0x800800E0`, real vector table to `0x8008C200`, synthetic
`INT #0x40` at `0x9D380100`, `TBR=0x8008C200`, no kernel/ports/flash. All 10
used syscall numbers resolved to their handler's first instruction
(`STOP_BEFORE_HANDLER`, nothing executed); `0x90`/`0xFE`/`0xFF` completed
`RETI` with `R12 = 0xFFFFFFEF`/`0xFFFFFFEC`; `0x50` (positive, out of table)
resolved to `0x8007D2CA`. `[code]` Kernel startup `0x800802EE` calls 12 setup
routines then `0x80080328 CALL @R12` back into resident ROM `0xE0BFC` (writes
`0x12`→`0x448`, `DMOVH` to `0x48`/`0x4E`, `CALL 0x800819BA`), then
`0x80080338 BRA 0x800803A6` (StartTaskScheduling).

---

## 8. Recovery-relevant new findings (item 5)

`[emulator]` Agent E, real stock bytes under synthetic plain-RAM state,
stop-before sets kept `erase/write routine entry EXECUTED: false` in every run:
- Kernel start `0x800802EE`: 5,745 instructions / 248 PCs, reached computed
  `0x80080328 CALL @R12` with `R12=0xE0BFC`, phase word `[0x8009577C]=1`;
  runtime TCB state (priorities 3/2/1/0x21, states 0/0x10/0x10/0, bitmap
  `0x20000000`, `0x80202508` initialized with PC `0x800813D0`, PS `0x001F0030`,
  RP `0x800800F4`); nine table consumptions proven.
- Full setup `0xE0000`–`0xE026A`: 176 instructions, 57 writes, `SP=0x80095B80`,
  `TBR=0x8008C200`, `ILM=0x10`; bit 0 of `0x50000001` set then cleared by
  `0xE0236 BANDL #0xE`.
- Resident hook `0xE0BFC`: 10 instructions, stopped before `0x800819BA`.
- Real wrapper `0x800800EE` (fc `0xF5`) → `0x8008025C` → `R12=0xFFFFFFEF`
  (E_NOSPT) → `RETI` → `0x80087DA2`.

`[code]` Negative census: no static flash write, no `0xE0000`, `0x8008C200`,
`0x40AAA` or `0x64000000` constant in kernel code/tables; no TEST/SERVICE
string; no third filename; 12 hardware-status poll loops in the resident
post-gate setup (`0x40071018`, `0x40171018`, `0x40072018`, `0x40172018`,
`0x40073018`, `0x40173018`, `0x40076018`, `0x40176018`, `0x40077018`,
`0x40177018`, `0x40078018`, `0x40178018`) — all `LDUH; AND #0x8000; BEQ back`.
`[code]` Camera-requirement/risk table, proven-facts and unknown+settling-trace
tables in `5-recovery-extras.md`. `[emulator]` results are facts about stock
bytes under synthetic state, NOT camera behaviour; no procedure recommended, no
recovery claim made.

`[emulator]` **Added after the six studies** (`7-scheduler-gap.md`): with ONE
synthetic dispatch interrupt (`processInterrupt(63)`, vector word
`0x8008C500 = 0x80080820` = the real kernel dispatcher) injected at idle
`0x800803D8`, the full chain from reset reaches the autorun task `0x800813D0`
(tick 53376) via the real dispatcher's `SRCH1`/TCB save-restore/`RETI` path,
then the card task `0x8008146A` (54418), and with 13 documented stubs stops at
`STOP_BEFORE_FIRST_ERASE 0x80081C04`. `[unknown]` Only the hardware mapping of
`DMOVB R13,@0x44` (`0x80080E80`) to an interrupt number; settle with the SoC
interrupt-controller manual or hardware observation. No erase/write executed.

---

## 9. Emulator limits and harness inventory

`[emulator]` All runs use `DebuggableMemory(false)`/`AutoAllocatingMemory` = plain
RAM; no `ExpeedPinIoListener` (D5100-specific, 14 ports, index `0x19`
unmodelled), no `FrIoPort`, no front panel, no DMA, no external interrupts, no
real flash, no SD host, no USB, no camera, no REALOS/µITRON kernel and no task
switching (INT #0x40 is a `RETI` stub in card-task harnesses). Vector-fetch runs
prove only vector arithmetic and byte order. Hardware-status polls were seeded
`0x8000` at the 12 addresses in §8; this is a stated synthetic seed, not a
hardware model.

Key harnesses (all in `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\`):
`agent1/CopyBlockProof.java` (45,471 ticks, all copy destinations byte-equal),
`agent2/*` (function census/constant propagation), `agent3/*` (bit-op/reset
proofs), `agent4/AgentD_SerialTask.java` (serial commands, hijack path),
`agent5/Agent5_RecoveryExtras.java` (kernel start 5,745 instructions, setup,
hook, wrapper), `agent6/*` (hint comparisons),
`parent-syscall/SyscallDispatchProof.java` (10 syscall numbers + 3 stub cases),
`parent-hook/RecoveryHookProof.java`, `HookCardChainProof.java` and
`SchedulerGapProof.java` (used for the step-1 hook design in
`docs/RECOVERY-HOOK-DESIGN.md`; the last one closes the scheduler gap in
`docs/loader-full-trace-study/7-scheduler-gap.md`). `javac`/`java` on PATH;
classpath = temp dir + `batch_build/classes` + `NikonEmulator.jar` +
`lib/commons-io-2.1.jar` + `lib/commons-lang3-3.1.jar` for `Dfr`.

---

## 10. Open `[unknown]`s by address, and what would settle them

| unknown | what would settle it (none performed) |
|---|---|
| 4,751 ambiguous bytes in `resident.bin` (C7/C12/C14/C15, incl. `0x800835C6`–`0x800836..` region), and 54 computed-`JMP` targets | full kernel-capable emulator run; control-flow reconstruction; runtime reads |
| 9 unresolved computed call sites and 35 prologues without static callers (addresses in `2-function-census.md`) | resolving computed targets; emulator with watchpoints on `CALL @Rn`/`JMP @Rn` |
| Physical meaning of port bytes (`0x50000119` bit 2, `0x50000102` bit 7, `0x50000219` direction), 12 `0x4007xxxx` poll registers, `0x00448`/`0x048`/`0x04E` DMOV writes | SoC register manual, D3200 port/peripheral model, runtime observation (ask before any USB read) |
| Serial peripheral identity/pins; the 2 unresolved computed `CALL`s in the serial chain; whether the `0x8008327C`-hijack path can be triggered by real hardware | SoC manual, PTP/serial packet emulation, camera test (flash risk) |
| Byte identity with the D5100 boot-flash kernel; hint names still `[guess]` | D5100 boot-flash image (absent), or decoded copy |
| Whether a hardware/software interrupt can reach the loader or change the entry decision; `INT #0` hardware behaviour | SoC manual, interrupt-capable emulator, camera test with flash risk |
| Whether `0xE0BFC` has callers other than `0x80080328`; whether any computed call inside the 25 syscall handlers reaches flash | static call-graph census + kernel-capable emulator |
| End-to-end loader behaviour on **camera** (REALOS scheduler, real SD/flash). The emulator scheduler switch is now proven under one synthetic interrupt (`7-scheduler-gap.md`), but the hardware `DMOVB @0x44` mapping is not | SoC interrupt-controller manual; kernel/SD/flash-capable emulator; camera tests carry flash risk and were not performed |

No USB, SD card, build, flash, commit or push was done from this side. The
handover rules in `docs/RECOVERY-DEEP.md` §7 remain in force.

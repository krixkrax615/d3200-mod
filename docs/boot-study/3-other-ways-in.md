# Item 3 — Is there any other way in when the main program does not reach the menu?

**Task:** boot-and-recovery deep dive, item 3 of 5. Read-only static study. No builds, no SD writes,
no flash, no USB, no commit. Only the new file `docs/boot-study/3-other-ways-in.md` was created; a
new harness (`GateProof.java`, `GateProof.class`) was compiled/run only in
`%USERPROFILE%\AppData\Local\Temp\opencode\`.

**Evidence tags:** `[code]` = measured from `d3200-b1-full.asm` (full FR disassembly, 1,132,808
lines; format `0006E468  bytes  mnemonic`), the decoded stock image
`decoded-d3200/b830104a.bin` (13,107,198 B = `0xC7FFFE`, `mem = image offset + 0x40000`, ROM data
big-endian), the stock container `firmware/extracted/D3200Update/D3200_0104.bin` decoded with
`tools/xor-tables.json` per `tools/verify-image.py`, the patch DB / tools, and the emulator jar.
`[emulator]` = a new harness run. `[camera]` = camera-observed fact quoted from docs. `[doc claim]`
= a statement in a project doc, quoted, **not** an answer. `[unknown]` = not determined, with what
would settle it.

**Strict-rule compliance:** computed calls are not proof of absence; everywhere below I write "no
static reference found", never "no caller". No inferred cause or prediction is offered as an answer.
Every claim carries a tag.

---

## (a) Key combos / button holds at power-on

**[code] What the FR reset/boot region does.** Boot region `mem 0x40000`–`0x40820` contains 596
disassembled instructions and exactly **4 memory loads**, all hardware-status polls:
`0x40404`/`0x40414` poll `0x40071018`/`0x40171018` for bit `0x8000`; `0x405D4`/`0x405E4` poll
`0x40072018`/`0x40172018`. Its only call out is `0x405F4 CALL @R12 ; 0x1E13C0`. The
`0x50000100`–`0x50000116` port block is **written** (`STB`, 63 `STB` / 99 `STH` / 26 `ST` total in
the region), not read. No static reference found in `0x40000`–`0x40820` to any key-state word,
key-code dispatcher, menu routine, SD/FS routine or updater routine.

**[code] Boot hands off to the main program:** `0x1E13C0` calls `0x1E1426` (register init), then
`0x1E15F4`, then `0x1E1C96`; `0x1E1C96` calls the `0x40AB4`/`0x40ABA` PS/interrupt helpers and
programs `0x40070000+0x8040` / `0x40170000+0x8040`. No static reference found to a key-state read
in `0x1E13C0`–`0x1E1D30`.

**[code] Start-up init sequence.** `0x100218`–`0x100250` calls `0x19F76E`, `0x184F70`,
`0x1977F8`, `0x1B1E34`, `0x194D70`, `0x100C84`, `0x14ECAC`. `0x1977F8` is the settings/capture
-list loader that checks `0x454E444D` ("ENDM") at `0xD40000+0x186EC` / `0xD60000+0x186EC` and
copies from flash via `0x243D8C`; it has exactly one static reference (`0x10022A`). No static
reference in that sequence to a key-code dispatcher, to the updater file scan, or to a card-file
name.

**[code]/[doc claim] What reads keys.** `INPUT-CONTROLS-MAP.md` §2 [doc claim]: key codes are
32-bit one-hot flags dispatched at `0x3706C6` (92 sites) and `0x110194` (12 sites), driving
`MenuEl` cursor walks via `0x9D1B8C2C` + BFT RAM `0x9D31421C` (ROM `0x437478`); these are UI/menu
addresses, not boot addresses. The same document [doc claim] states: "**Proven input hardware:
essentially none**", "no key-scan matrix, key-map table, debounce/quadrature routine, or input
task/ISR is identifiable in the image", "**Which status bits are the buttons: [unknown]**", and
"End-to-end: only the UI half (key code → MenuEl walk → BFT handler → settings store)".
`FIRMWARE-FULL-MAP.md` §10e [doc claim] repeats "No pin IRQs installed (all default vectors)".

**[code] Search result for service/test/factory key entries.** Full-image string scan
(119,940 ASCII runs, `>=4` printable chars) found **0** hits for `factory`, `FACTORY`, `DEFAULT`,
`ERASE`, `FORMAT` as standalone words, `debug`, `console`, `jtag`, `autorun`, `rs232`, `printf`;
`service` hits are only DPS/PictBridge XML (`configurePrintService`, `printServiceAvailable`,
`dpsPrintServiceStatus`, `vendorSpecificVersion`) and translated UI text ("servicerepr"); `test`
hits are `A:\RecTest.wav`, `B:\RecTest.wav`, `A:\DBGAE%03d.BIN`, `A:\AEAFT%03d.BIN` and language
strings. No static reference found to any string naming a service/test/factory mode entry, and no
`service`/`factory`/`test mode`/`power-on`/`key combination`/`button hold` entry exists in
`INPUT-CONTROLS-MAP.md` or `POWER-MANAGEMENT-MAP.md` [doc claim]. The only "service" mode
entry that is code-proven is the USB one `0xFC01` → `0x206A2A` (see (c)).

**[unknown]** Whether any power-on key combination or button hold reaches an updater/recovery
path; which code, if any, reads keys before the menu. **What would settle it:** (1) obtain and
disassemble the resident code at `0xE0000`–`0xFFFFF` (see (b)); (2) emulate boot past the
hardware-status polls — `[doc claim]` (`WatchProof BOOT/BOOT2/BOOT3`) reached `0x1E15E2` in 400,000
steps with 0 accesses to the runtime event table, and boot is blocked by unsatisfiable polls
(`FIRMWARE-FULL-MAP.md` §10j [doc claim]); (3) trace the input task/ISR and the key-code
acquisition layer from the runtime event table `0x9D31EBFC` (filler not found,
`INPUT-CONTROLS-MAP.md` §5 [doc claim]); (4) camera-observed key-combo experiments with the
Update menu — none are recorded in the docs.

---

## (b) Card file checked at boot

**[code] Update-file name patterns exist in ROM, only in the updater.** At `0x301170`–`0x3011EF`
there are eight 16-byte patterns: `_WT4????.BIN`, `NKLD????.BIN`, `S???????.BIN`,
`D3200???.BIN`, `B800????.BIN`, `B830????.BIN`, `A800????.BIN`, `A830????.BIN`, followed by
`B:\` / `A:\` at `0x3011F0`/`0x3011F4` and a function-pointer table at `0x301220`+
(`0x197F5E`, `0x197F78`, …). Each of the eight pattern addresses has **exactly one** static
reference, all inside `0x197C80`–`0x197DA6` (updater region `0x197C32`–`0x199FFF`):
`0x3011E0`→`0x197C80`, `0x3011D0`→`0x197C9A`, `0x3011C0`→`0x197CBC`,
`0x3011B0`→`0x197CD0`, `0x3011A0`→`0x197CF2`, `0x301190`→`0x197D14`,
`0x301180`→`0x197D36`, `0x301170`→`0x197DA6`. Each passes the pattern to `0x1987F8`; all 8
static references to `0x1987F8` are in `0x197C8C`–`0x197DB2`. `0x197C32` (the updater entry that
scans these patterns) has **exactly one** static reference, `0x389678`, in the GUI region
`0x389676` (which then tests result `==1`, reads `0x9D25D213`, calls `0x118DA8`, and writes
`0x9D1B8C2C`-derived UI fields). `0x197D72` has 0 static references.

**[code] No literal firmware filename in the image.** Case-insensitive literal search of the
decoded image: `D3200_0104`, `D3200_`, `_0104`, `0104.bin`, `autorun`, `BOOT.BIN` = 0 hits.
`D3200???.BIN` = 1 hit (`mem 0x3011A0`). `TESTING.md` line 56 [doc claim] names the card file
`D3200_0104.bin`; that name is a user/card-side name, not a ROM string.

**[code] No static boot-time FAT check or autorun found.** No static reference found from
`0x40000`–`0x40820`, `0x1E13C0`–`0x1E1D30`, or the `0x100218`–`0x100250` start-up sequence to
any of the eight pattern addresses, `0x197C32`, `0x1987F8`, or the FAT detect/format region
`0x16C75C`–`0x16E500`. That FAT region (FS-type compare `"FAT32   "` at `0x28CD94`, `"FAT16   "`
at `0x28CDB8`, `"FAT12   "` at `0x28CDC4`, boot-sector builder `0x16E240`;
`USB-FILESYSTEM-MAP.md` §7a [doc claim]) has 94 static call sites, 92 from `0x16xxxx` and 2 from
`0x15xxxx`, 0 from `<0x100000`. The SD host driver `0x164DEC`–`0x16C75C` has 608 static call
sites, 5 of them from `0x43360`–`0x4338E` (shared-IRQ ISR stubs), 0 from the FR boot region.

**[code] The resident-code gap, with its exact trace.** `mem 0xE0000`–`0xFFFFF` (`0x20000`
bytes) is **all `0xFF`** in the decoded image — the update image ships nothing there. There are
**263 static register calls** into that range (`LDI:32 #0x000Exxxx/0x000Fxxxx,R12` followed by
`CALL @R12` / `CALL:D @R12`), to **43 distinct target addresses** (most frequent `0xE2C34` ×76,
`0xE58C4` ×67, `0xF5062` ×17, `0xF50FE` ×15). **All 263 call sites are in code `0xAB000`–`0xB1FFF`**;
0 are in the PTP/service region, the updater region, or the boot region. `[doc claim]`
`BRICK-SAFETY.md` end-correction: "The update file leaves `0xE0000`-`0xFFFFF` blank, and main code
calls into that range: resident code is on the camera that we do not have. Whether it can load
firmware from the card is unknown."

**[unknown]** Whether the resident code in `0xE0000`–`0xFFFFF` (or any second-stage boot) can load
firmware from the card at power-on, and whether a boot-time FAT check/autorun exists at all.
**Trace of the gap:** the image is blank in that range; the camera must hold that code on
hardware we do not have; no static reference connects boot code to a card file; the acquisition
layer and the start-up-to-menu path are untraced; computed calls are not proof of absence.
**What would settle it:** read `0xE0000`–`0xFFFFF` back from a working camera over `0xFE34`
(service mode, which itself needs the main program — see (c)) or with hardware tools and
disassemble it; or a `[camera]` experiment where a main program that cannot reach the menu is
presented with a stock `D3200_0104.bin` on the card. Neither is available here.

---

## (c) USB service mode

### The 83-command table, decoded from the image `[code]`

`0x356968`–`0x356FE4` = `0x67C` = **1660 B = 83 × 20 B**. Five big-endian u32 words per record;
the dispatcher proves the layout:

| word | offset | proof `[code]` |
|---|---|---|
| 0 | +0 | `0x20C294` reads `LDUH @R4` (u16 opcode = high half of word 0), compares to R5, advances by `LDI:8 #0x14,R0; ADD R0,R4` (**20-byte stride**), terminates at opcode 0 |
| 1 | +4 | `0x20C2B4` calls `LD @(R13=4,R7),R0` — the "check" handler, called from `0x20C3DE` |
| 2 | +8 | `0x20C2D6` is a getter `LD @(R13=8,R4),R4`; word 2 is read in the dispatcher at `0x20C468`–`0x20C47A` (`LD @(R13=8,R9),R0` → `0x229482` → compare) |
| 3 | +0xC | `0x20C2DC` calls `LD @(R13=0xC,R7),R0` (second handler), called at `0x20C4A8`/`0x20C504`/`0x20C516` |
| 4 | +0x10 | `0x20C2FE` calls `LD @(R13=0x10,R7),R0` (main handler), called at `0x20C598` |

`0x206A18` returns the table base `0x356968`; `0x20C68C` calls it and then `0x20C294`.

**[code] Field statistics:** word 2 (flag) = 1 for **exactly the 23 `FE*` opcodes**, 0 for all
46 `FC*` and 14 `FD*` opcodes. Word 1 (check handler) is nonzero in 13 records: `0x212EA8` ×10
(all `FD*`), `0x2090EE` (`FD63`), `0x20AD9C` (`FD34`), `0x20B368` (`FDE3`). Word 3 is nonzero in
12 records; word 4 (main handler) is nonzero in all 83, running `0x206A2A`…`0x20B672`.
`0x212EA8` calls `0x202AEE` (its result is overwritten by the `CALL:D` delay slot `LDI:8 #0,R4`),
then stores 0 to `[R5]` and returns 1; `0x20AD9C` stores `[R4+0xC]` to `[R5]`; `0x2090EE`
stores `0xC6661C00` to `[R5]`; `0x20B368` calls `0x202AEE` when `[R4+0x10]!=0` and stores its
result to `[R5]`. Semantics of the check handlers: **[unknown]** (doc: `SYMBOL-TRANSFER-101-TO-104.md`
§3b [doc claim] "The `check` handler (word 3) is a separate permission gate … does not follow the
`+0x172A` shift"). Note `[code]` the only static reference to the `0x357710` 4×9 gate matrix is
`0x212ECE`, inside `0x212EC6` (called from `0x2119A0`, `0x219094`, `0x2199FC`), **not** from
`0x1D2EC8` as `UI-MENU.md` §3d [doc claim] says; no static reference found from `0x1D2EC8` to
`0x357710`.

Full table (`idx opcode handler flag check word3`) `[code]`:

```
 0 FC01 h=206A2A f=0 chk=000000 h3=000000    42 FCB3 h=208FC8 f=0 chk=000000 h3=000000
 1 FC02 h=206AFA f=0 chk=000000 h3=000000    43 FD63 h=2090FA f=0 chk=2090EE h3=2090AA
 2 FE01 h=206C0C f=1 chk=000000 h3=000000    44 FE63 h=2091C2 f=1 chk=000000 h3=000000
 3 FE02 h=206CF4 f=1 chk=000000 h3=000000    45 FD80 h=209306 f=0 chk=212EA8 h3=2092BC
 4 FE03 h=206E2C f=1 chk=000000 h3=000000    46 FC81 h=2093E8 f=0 chk=000000 h3=000000
 5 FE04 h=206F0C f=1 chk=000000 h3=000000    47 FC82 h=2094BC f=0 chk=000000 h3=000000
 6 FE05 h=207010 f=1 chk=000000 h3=000000    48 FC91 h=209564 f=0 chk=000000 h3=000000
 7 FD31 h=20715C f=0 chk=212EA8 h3=207114    49 FE91 h=209618 f=1 chk=000000 h3=000000
 8 FE31 h=2071C8 f=1 chk=000000 h3=207114    50 FE93 h=2096D8 f=1 chk=000000 h3=000000
 9 FC31 h=207250 f=0 chk=000000 h3=000000    51 FC93 h=209768 f=0 chk=000000 h3=000000
10 FC32 h=20736A f=0 chk=000000 h3=000000    52 FC94 h=209828 f=0 chk=000000 h3=000000
11 FDC1 h=2074CC f=0 chk=212EA8 h3=207484    53 FC96 h=20993E f=0 chk=000000 h3=000000
12 FEC1 h=207536 f=1 chk=000000 h3=207484    54 FC98 h=20999E f=0 chk=000000 h3=000000
13 FCC1 h=207622 f=0 chk=000000 h3=000000    55 FE99 h=209A5C f=1 chk=000000 h3=000000
14 FD1C h=20770A f=0 chk=212EA8 h3=2076CA    56 FCA1 h=209AF2 f=0 chk=000000 h3=000000
15 FE1C h=207784 f=1 chk=000000 h3=000000    57 FCA2 h=209C98 f=0 chk=000000 h3=000000
16 FD1D h=2078C4 f=0 chk=212EA8 h3=000000    58 FCA3 h=209D98 f=0 chk=000000 h3=000000
17 FE1D h=207928 f=1 chk=000000 h3=000000    59 FCA4 h=209EAE f=0 chk=000000 h3=000000
18 FC1D h=2079EA f=0 chk=000000 h3=000000    60 FCA5 h=209FCA f=0 chk=000000 h3=000000
19 FD1E h=207A34 f=0 chk=212EA8 h3=000000    61 FCA6 h=20A030 f=0 chk=000000 h3=000000
20 FE1E h=207B24 f=1 chk=000000 h3=000000    62 FCAA h=20A12C f=0 chk=000000 h3=000000
21 FC41 h=207C82 f=0 chk=000000 h3=000000    63 FCAB h=20A242 f=0 chk=000000 h3=000000
22 FC42 h=207CD6 f=0 chk=000000 h3=000000    64 FCAC h=20A36A f=0 chk=000000 h3=000000
23 FE41 h=207D2A f=1 chk=000000 h3=000000    65 FDB1 h=20A518 f=0 chk=212EA8 h3=20A482
24 FE42 h=207F04 f=1 chk=000000 h3=000000    66 FEB1 h=20A5AA f=1 chk=000000 h3=000000
25 FC44 h=208042 f=0 chk=000000 h3=000000    67 FDB2 h=20A768 f=0 chk=212EA8 h3=20A71C
26 FC45 h=208102 f=0 chk=000000 h3=000000    68 FEB2 h=20A922 f=1 chk=000000 h3=000000
27 FC46 h=2081F0 f=0 chk=000000 h3=000000    69 FDE1 h=20AA0C f=0 chk=000000 h3=000000
28 FE4C h=2082C0 f=1 chk=000000 h3=000000    70 FCFE h=20AA68 f=0 chk=000000 h3=000000
29 FC4D h=2083A6 f=0 chk=000000 h3=000000    71 FCFF h=20AC2C f=0 chk=000000 h3=000000
30 FC51 h=2083F0 f=0 chk=000000 h3=000000    72 FC70 h=20ACD2 f=0 chk=000000 h3=000000
31 FC52 h=2085D2 f=0 chk=000000 h3=000000    73 FD34 h=20ADAA f=0 chk=20AD9C h3=20AD52
32 FC53 h=208630 f=0 chk=000000 h3=000000    74 FE34 h=20ADEA f=1 chk=000000 h3=000000
33 FC55 h=2086F2 f=0 chk=000000 h3=000000    75 FD35 h=20AF4E f=0 chk=212EA8 h3=20AED4
34 FD56 h=20886A f=0 chk=212EA8 h3=2087EE    76 FE35 h=20AFB8 f=1 chk=000000 h3=000000
35 FC57 h=20892C f=0 chk=000000 h3=000000    77 FC35 h=20B022 f=0 chk=000000 h3=000000
36 FE59 h=2089DE f=1 chk=000000 h3=000000    78 FCAD h=20B08C f=0 chk=000000 h3=000000
37 FC59 h=208A6C f=0 chk=000000 h3=000000    79 FCAE h=20B1AC f=0 chk=000000 h3=000000
38 FC5A h=208B76 f=0 chk=000000 h3=000000    80 FDE3 h=20B390 f=0 chk=20B368 h3=000000
39 FC5B h=208E94 f=0 chk=000000 h3=000000    81 FEE3 h=20B49C f=1 chk=000000 h3=000000
40 FC60 h=208EF4 f=0 chk=000000 h3=000000    82 FC73 h=20B672 f=0 chk=000000 h3=000000
41 FC5C h=208F7C f=0 chk=000000 h3=000000
```

### Service-mode gate

**[code] Gate `0x20B714`:** calls `0x202FBA` (getter of `[0x9D321598]`), compares with argument
R11 (`CMP R11,R4; BEQ 0x20B7E4`), and on equality requires `*(R5)==0x18`
(`0x20B7E4`–`0x20B844`); otherwise it sends PTP response `0x2005`/`0x201E` (mismatch) or
`0x2006` (parameter) and returns R4=1. There are **72 static call sites** (66 `LDI:32
#0x20B714,R12` + 6 `CALL:D 0x20B714`); `SYMBOL-TRANSFER-101-TO-104.md` §3b [doc claim] says "138
call sites", which matches 66 LDI + 66 `; 0x0020B714` comment annotations + 6 direct calls.
**71 of 83 main handlers call the gate directly**; 9 more (`FE01`–`FE05`, `FE59`, `FE91`,
`FE93`, `FE99`) reach it through helper `0x20B84E` (delay slot sets R4=1); so **80/83** handlers
have a static gate call. The 3 exceptions `FD35`, `FE35`, `FC35` have no gate call and their
handlers only send response `0x2006`. **All gate arguments are 1** except `0x206A3E` in `FC01`
(argument 0). `FC01` sets `[0x9D321598]=0` and `[0x9D321590]=1`; `FC02` sets
`[0x9D321598]=0`; other setters are `0x20CBEE` and `0x22A4E6` (value from `0x252298`).

**[emulator] Gate entry conditions proven on real firmware code** (new harness `GateProof.java`,
compiled/run only in `%USERPROFILE%\AppData\Local\Temp\opencode\`; decoded image loaded at
`0x40000`, plumbing callees stubbed with `RET`, no file/image/SD/USB/flash writes): handler
`0x20ADEA` (`FE34`) with `[0x9D321598]=1` and param-word `0x18` reaches `0x20AE7A` (its read
path); with `[0x9D321598]=0` it reaches `0x20B736` (gate mismatch); with `0x18` replaced by 0 it
reaches `0x20B7EC` (gate parameter error). This proves the code's gate conditions, **not** camera
behaviour and **not** that USB can be reached on a bad main program.

### Which commands are reads `[code]`

- `FE34` (`0x20ADEA`): gate(arg 1); params `[+0xC]` address and `[+0x10]` length; length must be
  nonzero and `<= 0x7FFFFFFF`; calls `0x213988`, then sends response `0x2001`/`0x2007`. No write
  instruction or flash call in the handler. `[doc claim]` `KNOWLEDGE-MAP.md` §10: "read memory,
  any address and length; needs service mode (gate `0x20B714`). No write seen in the handler".
- `FE31` (`0x2071C8`): gate(arg 1); reads `[0x9D9E4294]` (settings base pointer), params `+0xC`
  and `+0x10`; calls `0x213988`; word-3 handler `0x207114` (shared with `FD31`) enforces length
  `<= 0x800` (`0x207126 LDI:20 #0x00800`). `[doc claim]` "read relative to settings base, ≤0x800".
- 22 of the 23 `FE*` handlers call one of two common data-transfer helpers: `0x213988` (11:
  `FE31 FEC1 FE4C FE59 FE63 FE93 FE99 FEB1 FEB2 FE34 FEE3`) or `0x215088` (11:
  `FE01 FE02 FE03 FE04 FE05 FE1C FE1D FE1E FE41 FE42 FE91`). `FE35` is the remaining `FE*`;
  its handler only sends `0x2006`. Both helpers use computed calls (`CALL:D @R0`), so their exact
  semantics are **[unknown]**.
- `[doc claim]` semantic names from the D5100 dictionary (`SYMBOL-TRANSFER-101-TO-104.md` §3b,
  `FIRMWARE-FULL-MAP.md` §10): `FE01`–`FE05` FirmBVersion/CameraModel/Q_OS_Ver/B_OS_Ver/x_xx_Ver;
  `FE42` getTemps; `FE63`/`FEB1`/`FEB2` Dump LensData / dump_SETx / dump_set20; `FE91`
  button_test; `FC96` SetDateTime; `FDE1` Movie_StartStop.

### Which commands write flash `[code]` (static chains from handlers)

| op | chain | destination / size |
|---|---|---|
| `FC31` (`0x207250`) | `0x2072DA`→`0x195F62` (copy ROM default `0x296C00`), `0x196000 CALL:D 0x19600C` | `0x19600C` save path |
| `FC32` (`0x20736A`) | `0x2073F4`→`0x19600C` | `0x19600C` save path |
| `FCC1` (`0x207622`) | `0x207642`→`0x1A01AC` → `0x1A01BC`→`0x199F7A`, `0x1A01D8`→`0x199F8C` | `0xD80000`, `0x166C` bytes from `0x9D9E42B0` |
| `FC94` (`0x209828`) | `0x2098B8`→`0x1A01AC` (same flash erase+program) | `0xD80000`, `0x166C` bytes |
| `FD63` (`0x2090FA`) | `0x209130`→`0x20C220` → `0x20C236`→`0x199F7A`, `0x20C24E`→`0x199F8C` | `0xDA0000`, `0x20000` bytes |
| `FD80` (`0x209306`) | `0x209388`/`0x20939C`→`0x199F7A` (erase only) | `0xD00000`, `0xD20000`, `0x20000` each |

`0x19600C` stamps "ENDM" at `+0x186EC`, `+0x321EC`, `+0x4B8BC` of `0x9D979D64` and programs
`0xD40000`/`0xD60000` (`0x20000` each), `0xDC0000`/`0xDE0000` (`0x19B00` each), and two
destinations from the 4-word table `0x296BF0` (`0xE00000`, `0xE20000`; shared source
`0x9D9ABF54`, length `0x196D0`) via `0x1960DE` → `0x199F7A`/`0x199F8C`. `0x199F7A` calls the RAM routine `0x9DA8F022`;
`0x199F8C` selects `0x9DA8F242` for 11 listed destinations (`0xD40000`, `0xD60000`,
`0xD80000`, `0xDC0000`, `0xDE0000`, `0xE00000`, `0xE20000`, `0xF20000`, `0xF40000`,
`0xF60000`, `0xF80000`) and `0x9DA8F07A` otherwise; **both** branches program flash. All those
addresses are `>= 0xD40000`, i.e. above the decoded image's mem range `0x40000`–`0xCBFFFD`.
`[code]` the writer is copied to RAM at boot: `0x40A00`–`0x40A1C` (and `0x40A94`–`0x40AB2`)
copies `0x1160` bytes from ROM `0x455AC4` to `0x9DA8EE74`; `0x9DA8F022`, `0x9DA8F07A`,
`0x9DA8F242` all lie inside that copied region.

**[code] `0xFC01` reloads settings:** handler `0x206A2A` calls gate with arg 0, then `0x206A5C`
→ `0x195D5A` (the settings-block boot load: `0xD40000` if "ENDM" at `+0x186EC`, else mirror
`0xD60000`, else ROM default `0x296C00`), sets state at `0x9D2FF400`, and modifies bits at
`0x9D26459A`. `0x195D5A` has exactly 2 static references (`0x206A5C` and its `CALL` at
`0x206A62`), both in `FC01`; no static reference found from the FR boot region or the
`0x100218` start-up sequence. `0xFC02` (`0x206AFA`) calls gate with arg 1 and also sets bits at
`0x9D26459A`; permanence of that bit is **[unknown]** ([doc claim] `KNOWLEDGE-MAP.md` §10).

### Can USB start an update / write the firmware image?

**[code]** No static reference found from any of the 83 handler ranges (`0x206A2A`–`0x20B712`)
to the updater entry `0x197C32` (its sole static reference is `0x389678`), to `0x197D72`, to
`0x1987F8`, or to any of the eight filename-pattern addresses. The only static references from
PTP-handler code into `0x197C32`–`0x199FFF` are to the two flash wrappers `0x199F7A` (erase) and
`0x199F8C` (program), reached as listed above and from `0x20C220`/`0x1A01AC`; `0x1A01AC` is
called only from `FCC1` and `FC94`, `0x20C220` only from `FD63`. `[code]` `FC73` calls
`0x1963CA`, which is a *load* of the settings sub-block from `0xDC0000`/`0xDE0000` into
`0x9D979D64` (memcpy `0x26C1A0`), not a flash write. `[code]` no opcode in the table is named
"firmware update" or "flash image write" in the 34 semantic names recorded in
`SYMBOL-TRANSFER-101-TO-104.md` §3b [doc claim]. `[code]` the firmware-image flash writer path
(`0x455AC4` ROM copy → RAM `0x9DA8EE74`, callers in `0x198xxx`–`0x19Axxx` and the `0x199F7A`
`0x199F8C` wrappers) has no static reference from any PTP handler to the image-writing routines
other than those two wrappers.

**[code] `[camera]`** `UsbRead.exe` sends only `FC01`/`FE34`/`FC02` and worked on this camera:
`KNOWLEDGE-MAP.md` §11 [camera] "service mode entered and left (`0x2001`), known ROM bytes read
back correctly"; §13 [camera] "Stock firmware read [camera + USB, 2026-12-26]: installed stock
confirmed (buffer size `0x300000` at `0x6E4C4`)". This proves reading memory and a stock
reflash from a patched state on a **working** main program, not a recovery path.

**[unknown]** Whether USB can start an update or write the firmware image. **What would settle it:**
classify the 49 handlers with no semantic name (`SYMBOL-TRANSFER-101-TO-104.md` §3b [doc claim])
and their transitive callees (including `0x1963CA`, `0x1A01AC`, `0x20C220`), decode the 13
`check` handlers' permission semantics, and trace the PTP dispatcher's opcode→table→handler
phases (`0x20C3F4`–`0x20C5A8`) on a working camera with a non-destructive command; then a
`[camera]` test of a firmware-update vendor command. **Do not claim USB as a recovery path:** the
`0xFE34` gate `0x20B714` requires state `[0x9D321598]` to match and `*(R5)==0x18`; `[code]` the
state words are set by the `FC01` handler (`0x206A2A`) itself, which is part of the main program
(`mem 0x206A2A` is inside the decoded image's block1). Whether the PTP/USB task starts when the
main program cannot reach the menu is **[unknown]**; the `[emulator]` boot harness (`WatchProof`)
is blocked by hardware-status polls before the runtime event table is populated
(`FIRMWARE-FULL-MAP.md` §10j [doc claim]).

---

## (d) Serial / UART / debug port

**[code] No serial/UART driver string found.** Case-insensitive scan of all 119,940 ASCII runs:
`rs232`, `rs-232`, `console`, `debug`, `jtag`, `printf`, `shell`, `autorun`, `factory` = 0 hits.
`UART` = 1 hit and it is the coincidental substring "uarT" in the Indonesian UI string
`...KeluarTayangan...` at `0x8DD061`. `serial` = 2 hits, both `serialNo` in the DPS XML schema
(`0x36AC4C`, `0x36ACC8`). The 119 embedded Windows source paths
(`C:\15_D800\_RELEASE\10_RiscFirm_D3200\Src\...`) resolve to only 13 distinct `.c` file names —
`DpsCommTask.c`, `GraphLib.c`, `LiveViewCtl_Main.c`, `MenuConvertModeSet.c`,
`MenuGuideDataControl.c`, `MenuGuideShoot.c`, `PlayCtl_Thumnail.c`, `VideoMenuIEdit.c`,
`VideoMenuSetup.c`, `VideoMenuShoot.c`, `VideoMenuSub.c`, `VideoMenuTask.c`, `VideoMyMenu.c` —
none names a UART/serial/debug/boot/update driver. No service-connector or debug-port string
found. The 1.01 symbol file `conf/b830101a.dfr.txt` (1,602 lines) has `sprintf`, `vsprintf`,
`log`, `UpdateClock_ms()` but no `debug_print`/`uart`/`serial` symbol; the `debug_print`-style
names appear in a **different model's** symbol file `b910101a.dfr.txt` (`0x1A228E=debug_print`,
`0x128A42=debug_GUIPrint`), not in the D3200 1.01 map.

**[code] Debug logging goes to an empty stub.** The decoded image contains exactly **560**
occurrences of the big-endian u32 `0x00197C28`; all 560 are preceded by `9F8C` (`LDI:32 #imm,R12`)
and followed by `971C` (`CALL @R12`, 515) or `9F1C` (`CALL:D @R12`, 45). `0x197C28` itself is
`STM0; ENTER #4; LEAVE; ADDSP #0x10; RET` — an empty stub. `[doc claim]`
`KNOWLEDGE-MAP.md` §10: "Log messages cannot be read: the logger `0x197C28` is an empty stub, so
the named errors are discarded." The `@:`-prefixed trace format strings
(e.g. `@: DisplayApi_Update(%d, %d, %x)` at `0x2C61DC` region) are not `LDI:32`-referenced;
`backtrace` strings at `0x3130F8`, `0x3133F0`, `0x35F14C` are referenced from the task-state
dumper `0x1C88B0`, and `A:\DBGAE%03d.BIN` (`0x313F58`) from the AE debug dumper `0x1CCA5E`
([doc claim] `AE-AWB-MAP.md` §2.1), i.e. **card-file dumps**, not a serial port.

**[code] Emulator peripheral inventory.** `NikonEmulator.jar` contains
`peripherials/serialInterface/{fr/FrSerialInterface, tx/TxSerialInterface, ...}` and `eeprom`,
`fMount`, `imageSensor`, `lcd`, `sensorBridge`, `flashCharger` device classes plus
`ConsoleLoggingIoWire` / `PrintWriterLoggerSerialWire`; there is no `Uart*` class and no host
COM-port console device in the jar listing. `[code]` no static reference found in the
disassembly to a UART register block; `[doc claim]` the identified hardware blocks
(`POWER-MANAGEMENT-MAP.md` §6, `FIRMWARE-FULL-MAP.md` §3) are HDMI `0x40050000`, sensor
`0x4000D100`, capture `0x4000D200/D300`, codec `0x50014xxx`, `0x5000010C`, I2C `0x5C002000`,
SRAM `0x68000800+`, AF window `0x6F000000+`, SD host `0x64000000`, shared-IRQ `0x6B000084`.
`[doc claim]` `SAFETY-HEADROOM-AUDIT.md` B4: "No known JTAG/serial/service recovery mode, and no
public register manual for the Expeed 3 — `[unknown]`".

**[unknown]** Whether a physical serial/UART/debug/service connector exists on the PCB and whether
it can reach a boot/recovery path. **What would settle it:** hardware inspection / board
schematics, a public SoC register manual, or a camera-observed serial capture; static firmware
analysis cannot prove a connector's existence, and no static reference found is not proof of
absence.

---

## (e) Watchdog fallback

**[code] Default vector → endless loop, no recovery branch.** `0x40B4C` is
`LDI:32 #0x00040AD6,R13; JMP @R13`. `0x40AD6` sets `*(u8*)0x481 = 1` (`0x40ADC`–`0x40ADE`),
then at `0x40AE8` writes `0x00` to `0x5000010C`, delays `0x989680` (10,000,000) iterations,
writes `0x80`, delays again, then repeats with `0xF4240` (1,000,000) at `0x40B1A`/`0x40B2C`,
and `0x40B34 BRA 0x40AE8` — an endless toggle with **no exit and no call**. `[code]`
`0x1C911E` explicitly calls `0x40AD6` for unhandled error codes (`0x1C9124 CALL @R12`).
`[code]` `0x40B4C` is used as a default/unhandled vector: `0x40D3C` (handler for vectors
241/247/248) does `JMP:D @R14 ; 0x40B4C`, and `0x41B86` stores `0x40B4C` into a structure at
`+8`. `[code]` `0x40AD6` has 2 static references (`0x40B4C`, `0x1C911E`).

**[code] Full vector table.** `0xDFC00`–`0xDFFFC`: 256 big-endian handler pointers, verified by
direct decode. 204 vectors → `0x40B4C` (default); vector 191 → `0x40CBC`, 192 → `0x41386`,
194–239 → ISR stubs `0x42C7C`–`0x4370A`, 231 → `0x40A64`, 241/247/248 → `0x40D3A`,
255 → `0x40000` (reset). **All 51 distinct vector targets lie in `0x40000`–`0x4370A`**: none
points into the updater region (`0x197C32`–`0x199FFF`), into `0xE0000`–`0xFFFFF`, or to any
card/FS routine. `[code]` no static reference found to `0x40000` (reset vector) from runtime
code; `[code]` no static reference found from the watchdog loop or any ISR to a recovery or
second-stage-boot routine.

**[code]/[doc claim] Identity of `0x5000010C` is not settled.** `POWER-MANAGEMENT-MAP.md` §6.1
[doc claim]: "no camera observation is cited for the `[camera]` tag on the watchdog … That
`0x5000010C` is a watchdog is **not proven**; `INPUT-CONTROLS-MAP.md` says it may be an LED line."
Boot writes `0x10` there at `0x40740`; runtime users `0x1178EA`/`0x117920`,
`0x126CFA`–`0x126D8A`, `0x151A5C` [doc claim]. `FD63`'s handler sets the `0x8` bit
(`0x209128 LDI:32 #0x5000010C,R0`; `0x20912E BORH #0x8,@R0`) before its flash erase/program;
`FC02` clears it (`0x20B7C BANDH #0x7,@R0`), which shows runtime bit-twiddling on that byte.

**[unknown]** Whether a hardware watchdog timeout resets the CPU into a recovery or second-stage
boot path; whether any watchdog-triggered fallback exists. **What would settle it:** the SoC
register manual / hardware observation of `0x5000010C`, and boot emulation past the hardware
status polls; the image only proves the code's endless-loop default handler.

---

## (f) Second copy / mirror

**[code] Update container has exactly 2 blocks.** Decoding the stock container header with
`tools/xor-tables.json` per `verify-image.py:44` gives block count `0x00000002` at `0x20` and
two 32-byte records: block0 `a830m010300.bin`, offset `0x70`, length `0xC0002`, end `0xC0072`;
block1 `b830104a.bin`, offset `0xC0072`, length `0xC80000`, end `0xD40072`. The decoded image
`b830104a.bin` is `0xC7FFFE` bytes = block1 length minus its 2-byte CRC, mapped `mem = offset +
0x40000`. No third firmware block exists in the container.

**[code] block0 begins with MIPS instructions (big-endian):** `3C 1A BF C0` = `lui $k0,0xBFC0`;
`27 5A 05 00` = `addiu $k0,$k0,0x500`; `03 40 00 08` = `jr $k0`; `00 00 00 00` = `nop`;
block0 offsets `0x10`–`0x37F` are all `0xFF`, and non-`0xFF` MIPS-looking data resumes at
`0x380` (`40 1A 68 00 00 00 00 00 33 5B 00 FF …`); 15,100 of the first `0x4000` bytes are
non-`0xFF`. `[doc claim]` `BRICK-SAFETY.md` end-correction: "Block0 is MIPS code
for the second processor, not the main processor's boot block as section 3 and others say";
`SAFETY-HEADROOM-AUDIT.md` B4 line 234 [doc claim] "its exact role and the meaning of its 16-byte
prefix remain `[unknown]`" and `INFERENCE-AUDIT.md` B22 [doc claim] "Not re-verified; a safety
statement, left as written". **[unknown]** whether block0 is loaded/used as a fallback for the
main FR program.

**[code] The mirror is a settings/capture-list mirror, not firmware.** `0x195D5A`: if
`[0xD40000+0x186EC] == "ENDM"` → memcpy `0x600` bytes from `0xD40000` to `0x9D979D64`, then
`0x180F0` bytes from `0xD40000+0x600` to `0x9D979D64+0x600`; else if
`[0xD60000+0x186EC] == "ENDM"` → same from `0xD60000` (the mirror); else from the ROM default
`0x296C00`; then checks `[0xDC0000+0x19AFC] == "ENDM"`. `0x19600C` (save) writes **both**
`0xD40000` and `0xD60000` (and `0xDC0000`/`0xDE0000`, plus `0xE00000`/`0xE20000` from table
`0x296BF0`); `0x195F62` (restore defaults) memcpy's `0x6A530` bytes from `0x296C00` and calls
`0x19600C`. `0x1963CA` loads the `0xDC0000`/`0xDE0000` sub-block into RAM.
`0x199F8C`'s destination list includes `0xF20000`, `0xF40000`, `0xF60000`, `0xF80000`.
`[doc claim]` `ISP-EEPROM-MAP.md` §8 and `SAFETY-HEADROOM-AUDIT.md` B4 lines 257–260: these
flash areas are "outside the update image", so a stock reflash does **not** undo settings-flash
writes.

**[unknown]** Whether any second copy of the firmware image, or a boot/recovery loader, exists on
camera-side storage outside the update image. **What would settle it:** read back the flash
regions `0xD40000`–`0xF80000` and `0xE0000`–`0xFFFFF` on a working camera (`0xFE34` can read any
address per its handler, but requires service mode) or via hardware tools, then compare the
contents with the decoded image; and trace the updater erase/write order. `[code]` no static
reference found in the disassembly to a second firmware-image copy.

---

## (g) Proven recovery paths, unknowns, and the BRICK-SAFETY correction

### Proven recovery paths

1. **[code] + [camera]** The menu-driven SD reflash ("Setup → Firmware version → Update") on a
   **main program that reaches the menu**: `[code]` the updater file-scan `0x197C32`–`0x197DA6`
   is called from `0x389678` (GUI), the flash writer is copied to RAM at boot from `0x455AC4`,
   and the container round-trips; `[camera]` `KNOWLEDGE-MAP.md` §13 line 266 records installed
   stock confirmed over USB after a stock reflash, and `TESTING.md` §4 [doc claim] says "To go
   back: power off, copy stock `D3200_0104.bin` to the card root, update again".
2. **[code] + [camera]** USB memory reads from a working main program (`FC01`/`FE34`/`FC02`);
   `[camera]` `KNOWLEDGE-MAP.md` §11 "service mode entered and left (`0x2001`), known ROM bytes
   read back correctly". This is **diagnostic**, not a recovery path.

**Proven recovery paths when the main program does not reach the menu: none.** [code] + [unknown].
No static reference found from boot code, the vector table, the 83 PTP handlers, the watchdog
loop, or the settings mirrors to the updater entry `0x197C32` or to a firmware-image write path.
"[unknown]" (not "no caller"): computed calls, the resident code at `0xE0000`–`0xFFFFF`, and
hardware behaviour are outside the static image.

### Unknown / what would settle it

| # | `[unknown]` | What would settle it |
|---|---|---|
| U1 | Resident code `0xE0000`–`0xFFFFF` (blank in the image) — can it load firmware from the card at boot? | Read it back (`0xFE34` on a working camera or hardware tools) and disassemble; `[camera]` recovery test on a bad main program |
| U2 | Power-on key combos / service / test / factory entries | Trace the input-acquisition layer and the boot→menu path; boot emulation past hardware polls; `[camera]` key-combo tests |
| U3 | Whether `0xFC01` / service mode can be entered without the main program's USB/PTP task | Trace PTP task start-up; `[camera]` test on a bad main program |
| U4 | Whether any of the 49 unnamed PTP commands start an update / write the firmware image | Classify their bodies and callees; decode the 13 `check` handlers; `[camera]` test |
| U5 | Whether a hardware watchdog reset gives a second-stage boot/recovery | SoC register manual / hardware observation; boot emulation past hardware polls |
| U6 | Serial/UART/service connector existence and reachability | Board schematics / hardware inspection / `[camera]` serial capture |
| U7 | Whether a second firmware copy or camera-side bootloader exists outside the update image | Flash read-back of `0xD40000`–`0xF80000`; trace updater erase/write order |
| U8 | Whether the "Update button is hidden while USB is connected" claim is true | `[camera]` record or a code address feeding the menu visibility gate; `[doc claim]` corrections in `TESTING.md:65` and `BRICK-SAFETY.md:149` say "no record found"/"no camera record or code address was found" |
| U9 | Permanence of the `0xFC02`-set bit in `0x9D26459A`; semantics of the 13 `check` handlers and word-2 flag | Trace the 97-setting persistence path (`ISP-EEPROM-MAP.md` §9 [doc claim]) and the dispatcher `0x20C3F4`–`0x20C5A8` |

### What BRICK-SAFETY's correction actually claims vs. what code proves

**[doc claim]** `BRICK-SAFETY.md` "Correction 2026-12-26: recovery from a bad main program is NOT
proven" (lines 234–242), quoted:

> "The 'Firmware version > Update' code and the flash writer are part of the main program (block1:
> `0x197C32`-`0x199FFF`, writer copied to RAM from `0x455AC4`). No other way into the updater was
> found."

> "The update file leaves `0xE0000`-`0xFFFFF` blank, and main code calls into that range: resident
> code is on the camera that we do not have. Whether it can load firmware from the card is unknown."

> "Block0 is MIPS code for the second processor, not the main processor's boot block as section 3
> and others say."

> "So if a flash leaves the main program unable to start as far as the menu, **assume the camera
> cannot be recovered without hardware tools**. This applies to code changes and also to data values
> read during start-up, the menu, the card driver or the updater. 'Recovery is always possible'
> (section 6) is not supported."

> "Interrupted update (battery, power): the start-up area is erased first and written last; keep
> the battery full."

Also `[doc claim]` line 23: "'All cleared by a power cycle. None of those is a brick' is too
strong. It is not proven for data read at start-up, by the menu, the card driver or the updater …
Treat such a change as able to make the camera unrecoverable." And line 149: "no camera record or
code address was found for 'the Update button is hidden while USB is connected'. Not proven."

**[code] What the image actually proves about those claims:**

- The updater/flash-writer's location is confirmed: `0x197C32`–`0x199FFF` file patterns and
  helpers, writer copied at `0x40A00`–`0x40A1C` from ROM `0x455AC4` to RAM `0x9DA8EE74`; the
  only static reference to `0x197C32` is `0x389678` (GUI). "No other way into the updater was
  found" is consistent with the static search, but is **[unknown]** as an absolute claim because
  computed calls and resident code are outside the image.
- `0xE0000`–`0xFFFFF` is all `0xFF` (proved), with 263 static calls into it from
  `0xAB000`–`0xB1FFF` (proved); that resident code could load firmware from the card is
  **[unknown]**, not disproven.
- block0's first 16 bytes decode as MIPS instructions (proved); "for the second processor" and
  "the start-up area is erased first and written last" are `[doc claim]` only, still
  `[unknown]` (`INFERENCE-AUDIT.md` B22 [doc claim]).
- "assume the camera cannot be recovered without hardware tools" is a **project convention /
  safety rule**, not a code result. `[code]` proves: no boot-time card-file check found, no
  key-combo/service-mode entry found, no vector to a recovery routine, no PTP handler to the
  updater, no firmware mirror in the container, and the watchdog default vector loops forever.
  None of these is a proof of unrecoverability, and none proves recoverability.

### Emulator limits

`[emulator]` `GateProof` proves only that the real `0x20ADEA` handler reaches `0x20AE7A` /
`0x20B736` / `0x20B7EC` under the modeled state-word and parameter values. Its limits: stock
image loaded into `DebuggableMemory` at `0x40000`, selected RAM pages mapped and zeroed, 11
plumbing callees stubbed with `RET`, no real flash, SD, USB, kernel tasks, sensor, codec, or
interrupt controller behaviour; a trampoline calls one handler with synthetic arguments.
`[doc claim]` `switch-study/3-code-space-risk.md` line 165: "The emulator does not run the sensor,
encoder, kernel tasks or real flash. It cannot prove power-on behaviour"; `FIRMWARE-FULL-MAP.md`
§10j [doc claim]: boot is blocked by hardware-status polls at `0x40404`, `0x405D6`, `0x1E15E2`,
and 400,000 steps reached `0x1E15E2` with 0 event-table accesses. Therefore `[emulator]` cannot
settle U1–U3, U5 or U7.

---

## Summary (key proven facts and key unknowns)

**[code]** The 83-command PTP table is `83×20 B` at `0x356968`; dispatcher `0x20C294` uses a
20-byte stride; words are opcode/check/flag/two handlers; flag=1 for exactly the 23 `FE*`
commands. 80/83 handlers call the service gate `0x20B714` (72 static call sites) and `FC01`
(`0x206A2A`) reloads settings via `0x195D5A`. Six commands have static flash-write chains (`FC31`,
`FC32`, `FCC1`, `FC94`, `FD63`, `FD80`); `FE34` reads memory with no write. No static reference
found from any PTP handler to the updater `0x197C32` (sole reference `0x389678`) or to a
firmware-image write. **[code]** Boot region `0x40000`–`0x40820` has 4 loads (status polls), one
call (`0x1E13C0`), no key or card-file reads. No key-combo/service/test/factory string or driver
found; 560 debug calls go to the empty stub `0x197C28`; no UART/serial/debug-port strings or
drivers. `[emulator]` `GateProof`: `FE34` reaches its read path only with state word 1 and
`*(R5)==0x18`. **[code]** Vector table `0xDFC00`: 204 defaults to `0x40B4C` → `0x40AD6`, an
endless `0x00`/`0x80` toggle of `0x5000010C`; no recovery vector. `0xE0000`–`0xFFFFF` is blank
yet has 263 static calls from `0xAB000`–`0xB1FFF`. Container has exactly 2 blocks; block0 starts
with MIPS code; `0xD40000`/`0xD60000` is a settings/capture-list mirror, not a firmware copy.
**[code] + [camera]** Only proven recovery is the menu-driven SD reflash on a working main
program; USB reads are diagnostic.

**[unknown]** Resident code loading firmware from card; power-on key combos; service mode without
the main program; USB update/image write via unnamed commands; watchdog hardware fallback;
serial/service connector; second firmware copy; USB-hides-Update claim. Each needs the
camera-side dump, boot emulation past hardware polls, handler classification, hardware tools, or
`[camera]` tests listed in U1–U9. **[doc claim]** BRICK-SAFETY's correction is a safety
convention plus static findings — not a code proof of unrecoverability, and not a proof of any
alternative way in.

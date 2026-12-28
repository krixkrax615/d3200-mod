# Item 1 — Full start-up chain (read-only static study)

**Scope:** boot-and-recovery deep dive, item 1 of 5. Read-only; no build, no SD-card write, no flash,
no commit/push, no USB, no modification of any existing file. The only new file in the repo is this one.
A pre-existing `SensorProof.java` harness was compiled into
`%USERPROFILE%\AppData\Local\Temp\opencode\boot-study-classes` (temp only) and run on the decoded
stock image [emulator].

**Tags:** `[code]` = read in the decoded image / `d3200-b1-full.asm` / repo tools / patch DB (or a
MIPS/FR encoding decode of those bytes); `[emulator]` = harness run (my own or a documented one);
`[camera]` = quoted camera observation from project docs; `[unknown]` = not established, always with
what would settle it. Static chains are `[code]` for the existence of call sites; they are **not**
proof of execution. "No static reference found" is used where a search found none; computed
addresses are never excluded.

**Address conventions [code]:** `mem = image offset + 0x40000 = patch file_offset + 0x40000`;
ROM data is big-endian; the container XOR (`Xor_Ord1/2/3`, index = global file offset) was applied.
Decoded stock image `b830104a.bin` = 0xC7FFFE bytes = block1 (0xC80000) minus its 2 CRC bytes,
so mem 0x40000–0xCBFFFD (exclusive end 0xCBFFFE) [code]. Stock update file = 13,893,762 =
0xD40082 bytes [code].

---

## (a) Reset vector, first instructions, vector tables

### (a.1) The vector the doc calls "reset", and the reset-path first word [code]

* Vector table: `0xDFC00`–`0xDFFFF`, 256 big-endian u32 handler pointers [code] (image offsets
  `0x9FC00`–`0x9FFFF`). Default handler `0x40B4C` in 204 of 256 slots; non-default slots
  are listed in `USB-FILESYSTEM-MAP.md` §3 and reproduced by my own 256-word read [code].
* **Word at `0xDFFFC` (slot 255, TBR+0x3FC) = `0x00040000`** → points at mem 0x40000, the
  first instruction of block1 [code]. `USB-FILESYSTEM-MAP.md` §3 labels slot 255 "(reset)";
  `FIRMWARE-FULL-MAP.md` §8 also records the vector table [code].
* First instruction at mem 0x40000: `9F80 5000 0000` = `LDI:32 #0x50000000,R0`, followed by
  `C391 / 1501` = `LDI:8 #0x39,R1` / `STH R1,@R0` [code] (decoded image bytes at image offset 0:
  `9f 80 50 00 00 00 c3 91 15 01 ...`). Disassembly section header:
  `; Disassembly of 0x00040000-0x00040B53 (file 0x00000000) as CODE:16` [code].
* The boot code itself sets `TBR = 0xDFC00` at `0x40060`/`0x40066`
  (`LDI:32 #0x000DFC00,R0 ; MOV R0,TBR`) [code]. The FR `INT #0x40` rule (TBR+0x3FC−imm*4)
  gives `0xDFC00+0x3FC−0x40*4 = 0xDFEFC` = slot 191 = `0x40CBC` (syscall gate), which matches
  `KERNEL-MAP.md` §2 and my table read [code].
* Only three `MOV Rx,TBR` instructions exist in the whole disassembly [code]:
  `0x40066` (R0=0xDFC00), `0x1C8CD6` (R0=0x9D295554, a **RAM** vector table), `0x1C8CE4`
  (R0=0xDFC00, restores ROM base). Contents of the RAM table `0x9D295554` at power-on are
  `[unknown]` (RAM, not in the update image); settle by a camera USB `0xFE34` read of
  `0x9D295554`–`0x9D295953` after power-on, or a peripheral-complete emulator run.
* `[unknown]` whether the FR hardware reset actually fetches the word at `0xDFFFC`, whether the
  main CPU begins at 0x40000 on power-on, and whether the second processor participates in that
  reset. Settle with: a hardware register manual / boot trace on camera, or an emulator run that
  models the reset exception and interrupt controller from power-on (the present harnesses do not).
  The word value and its target are `[code]`; the "reset vector" function is a doc label.

### (a.2) Full dump `0x40000`–`0x40120` [code] (`d3200-b1-full.asm`, verbatim lines)

```
00040000  9F80 5000 0000 LDI:32  #0x50000000,R0
00040006  C391           LDI:8   #0x39,R1
00040008  1501           STH     R1,@R0          ; 0x50000000
0004000A  9F80 6800 0800 LDI:32  #0x68000800,R0
00040010  B711           MOV     RP,R1
00040012  1401           ST      R1,@R0          ; 0x68000800
00040014  9320           ORCCR   #0x20
00040016  9F80 6800 0804 LDI:32  #0x68000804,R0
0004001C  8BF1           MOV     R15,R1
0004001E  1401           ST      R1,@R0          ; 0x68000804
00040020  83DF           ANDCCR  #0xDF
00040022  9F80 6800 0808 LDI:32  #0x68000808,R0
00040028  8BE1           MOV     R14,R1
0004002A  1401           ST      R1,@R0          ; 0x68000808
0004002C  9F80 6800 080C LDI:32  #0x6800080C,R0
00040032  140C           ST      R12,@R0          ; 0x6800080C
00040034  9B00 03E3      LDI:20  #0x003E3,R0
00040038  C021           LDI:8   #0x02,R1
0004003A  1601           STB     R1,@R0          ; 0x000003E3
0004003C  9B00 03E7      LDI:20  #0x003E7,R0
00040040  C021           LDI:8   #0x02,R1
00040042  1601           STB     R1,@R0          ; 0x000003E7
00040044  9B00 03E0      LDI:20  #0x003E0,R0
00040048  9F81 4700 0000 LDI:32  #0x47000000,R1
0004004E  1401           ST      R1,@R0          ; 0x000003E0
00040050  9B00 03E7      LDI:20  #0x003E7,R0
00040054  C031           LDI:8   #0x03,R1
00040056  1601           STB     R1,@R0          ; 0x000003E7
00040058  8710           STILM   #0x10
0004005A  9F8F 6800 0800 LDI:32  #0x68000800,R15
00040060  9F80 000D FC00 LDI:32  #0x000DFC00,R0
00040066  B300           MOV     R0,TBR
00040068  9B00 0600      LDI:20  #0x00600,R0
0004006C  9B41 0185      LDI:20  #0x40185,R1
00040070  1401           ST      R1,@R0          ; 0x00000600
00040072  9B00 0640      LDI:20  #0x00640,R0
00040076  C401           LDI:8   #0x40,R1
00040078  1401           ST      R1,@R0          ; 0x00000640
0004007A  9B00 0680      LDI:20  #0x00680,R0
0004007E  9F81 096D EA10 LDI:32  #0x096DEA10,R1
00040084  1401           ST      R1,@R0          ; 0x00000680
00040086  9B00 0604      LDI:20  #0x00604,R0
0004008A  9F81 7000 00F5 LDI:32  #0x700000F5,R1
00040090  1401           ST      R1,@R0          ; 0x00000604
00040092  9B00 0644      LDI:20  #0x00644,R0
00040096  C401           LDI:8   #0x40,R1
00040098  1401           ST      R1,@R0          ; 0x00000644
0004009A  9B00 0684      LDI:20  #0x00684,R0
0004009E  9F81 0327 0100 LDI:32  #0x03270100,R1
000400A4  1401           ST      R1,@R0          ; 0x00000684
000400A6  9B00 0608      LDI:20  #0x00608,R0
000400AA  9F81 7001 00F5 LDI:32  #0x700100F5,R1
000400B0  1401           ST      R1,@R0          ; 0x00000608
000400B2  9B00 0648      LDI:20  #0x00648,R0
000400B6  C401           LDI:8   #0x40,R1
000400B8  1401           ST      R1,@R0          ; 0x00000648
000400BA  9B00 0688      LDI:20  #0x00688,R0
000400BE  9F81 096D EA10 LDI:32  #0x096DEA10,R1
000400C4  1401           ST      R1,@R0          ; 0x00000688
000400C6  9B00 060C      LDI:20  #0x0060C,R0
000400CA  9F81 4000 01CD LDI:32  #0x400001CD,R1
000400D0  1401           ST      R1,@R0          ; 0x0000060C
000400D2  9B00 064C      LDI:20  #0x0064C,R0
000400D6  C401           LDI:8   #0x40,R1
000400D8  1401           ST      R1,@R0          ; 0x0000064C
000400DA  9B00 068C      LDI:20  #0x0068C,R0
000400DE  9F81 0110 5502 LDI:32  #0x01105502,R1
000400E4  1401           ST      R1,@R0          ; 0x0000068C
000400E6  9B00 0610      LDI:20  #0x00610,R0
000400EA  9F81 7F00 008D LDI:32  #0x7F00008D,R1
000400F0  1401           ST      R1,@R0          ; 0x00000610
000400F2  9B00 0650      LDI:20  #0x00650,R0
000400F6  C801           LDI:8   #0x80,R1
000400F8  1401           ST      R1,@R0          ; 0x00000650
000400FA  9B00 0690      LDI:20  #0x00690,R0
000400FE  9F81 0110 5500 LDI:32  #0x01105500,R1
00040104  1401           ST      R1,@R0          ; 0x00000690
00040106  9B00 0614      LDI:20  #0x00614,R0
0004010A  9F81 7F01 009D LDI:32  #0x7F01009D,R1
00040110  1401           ST      R1,@R0          ; 0x00000614
00040112  9B00 0654      LDI:20  #0x00654,R0
00040116  C801           LDI:8   #0x80,R1
00040118  1401           ST      R1,@R0          ; 0x00000654
0004011A  9B00 0694      LDI:20  #0x00694,R0
0004011E  9F81 0210 5500 LDI:32  #0x02105500,R1
```

### (a.3) Interpretation [code], with semantics left [unknown]

* `[code]` 0x40000–0x40008: write halfword 0x39 to 0x50000000 (a hardware register).
* `[code]` 0x4000A–0x40032: save RP, R15, R14, R12 into 0x68000800/04/08/0C; `ORCCR #0x20`
  / `ANDCCR #0xDF` bracket the save (interrupt-mask bits).
* `[code]` 0x40034–0x40056: byte writes to low addresses 0x3E3, 0x3E7 (2 then 3), and word
  0x47000000 to 0x3E0; `STILM #0x10` at 0x40058; SP (R15) set to 0x68000800 at 0x4005A.
* `[code]` 0x40060–0x40066: TBR = 0xDFC00 (vector table base).
* `[code]` 0x40068–0x40120: build six triplets of words at 0x600+4n / 0x640+4n / 0x680+4n:
  (0x40185, 0x40, 0x096DEA10), (0x700000F5, 0x40, 0x03270100),
  (0x700100F5, 0x40, 0x096DEA10), (0x400001CD, 0x40, 0x01105502),
  (0x7F00008D, 0x80, 0x01105500), (0x7F01009D, 0x80, 0x02105500 at 0x694 written at 0x40124).
  0x40185 is an address inside the boot code itself [code].
* `[unknown]` what 0x50000000, 0x3E0/0x3E3/0x3E7, and the triplets at 0x600/0x640/0x680
  mean (no public Expeed 3 register manual per `FIRMWARE-FULL-MAP.md` §1). Settle with a
  register manual or a camera-side read of those addresses after power-on (USB `0xFE34`).
* `[code]` continuation of the reset path: hardware-status polls at 0x40404
  (`0x40071018`/`0x40171018`, bit 0x8000) and 0x405D6 (`0x40072018`/`0x40172018`), then
  `CALL 0x1E13C0` at 0x405F4, RAM/table setup at 0x40900–0x40A3C, then
  `LDI:32 #0x00040D46,R0 ; JMP @R0` at 0x40A3C/0x40A42.
* `[code]` at 0x40D46 the kernel init issues 12 `CALL`s in exact order: 0x40E32, 0x40EBA,
  0x40EC8, 0x40EE2, 0x40F00, 0x40F48, 0x40F6E, 0x40F94, 0x40FBA, 0x41006, 0x4104C,
  0x41072 (0x40D54–0x40D6A); then `CALL 0x40A44` at 0x40D80 (which calls 0x1010BE at
  0x40A5E), then `BRA 0x40DFE`, which loads the word at 0xD3CD8 (= 0x68001788) into
  0x68000910, sets USP from `+0x18` of that TCB, restores registers and `RETI` at 0x40E2C.
* `[code]` the string at 0x40D92–0x40DFB reads "Softune REALOS/FR is Realtime OS for FR
  Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999" (µITRON kernel).
* `[emulator]` documented `WatchProof` BOOT/BOOT2/BOOT3 started at reset 0x40000 and, after
  crafting the first two sets of status bits, reached 0x1E15E2 in 400,000 steps with 0 accesses
  to `0x9D31EBFC`–`0x9D31EDAC` (`SYMBOL-TRANSFER-101-TO-104.md` §3d,
  `FIRMWARE-FULL-MAP.md` §10j). So a partial boot from 0x40000 has been executed in the
  emulator [emulator]; the event-table filler was not reached [emulator].
* `[unknown]` whether the `RETI` at 0x40E2C actually starts task 27 or any other TCB on the
  camera. Settle by a camera USB read of the RAM TCB state bytes (`0x68000A4C`+), or an
  emulator run that models the kernel and the interrupt controller.

---

## (b) Resident code mem 0xE0000–0xFFFFF

### (b.1) Proof that the update file leaves it blank [code]

* `[code]` mem 0xE0000–0xFFFFF = image offsets 0xA0000–0xBFFFF (131,072 bytes) in
  `decoded-d3200/b830104a.bin`. **All 131,072 bytes are 0xFF; non-FF count = 0**; first 16 and
  last 16 bytes `ff ff ... ff`.
* `[code]` `switch-study/3-code-space-risk.md` §2.3 lists the same range as "128 KB, not usable:
  the updater does not program it, and main code calls into it"; `BRICK-SAFETY.md`
  "Correction 2026-12-26" and `SAFETY-HEADROOM-AUDIT.md` §12 record the same finding.
* `[code]` updater programming steps in the disassembly region 0x455A66–0x456C64 (the
  RAM-copied flash writer): `0x4565D2`–`0x4565E4` calls 0x4562BE8A with R4=0x100000,
  R5=0x900C0000, R6=0xBC0000; `0x4565EC`–`0x4565FA` calls it with R4=0x40000,
  R5=0x90000000, R6=0xA0000 (dest 0x40000–0xDFFFF). No `LDI` constant `#0x000E0000`,
  `#0x000EFFFF` or `#0x000F0000` exists in the disassembly [code]; one `#0xE0000,R5` at
  0x15BCDC (passed to 0x15BA1E) and 58 `#0xF0000` constants elsewhere were not traced.
  **No static reference found** to programming that 128 KB range. (Note 0x00E00000 constants
  at e.g. 0x195C8E are a different flash address used by the settings loader.)
* `[unknown]` whether some other updater/computed-address path erases or writes
  0xE0000–0xFFFFF. Settle by tracing every call to 0x4562BE8A and the flash-writer RAM code
  (0x455AC4 + 0x1160 bytes), plus a camera-side flash read of 0xE0000–0xFFFFF before/after an
  update.

### (b.2) Code sites that CALL into the range [code] — exact addresses

* `[code]` 263 computed calls with an annotated target in 0xE0000–0xFFFFF
  (204 `CALL:D @R12`, 59 `CALL @R12`), all in the declared CODE range 0xAB046–0xB1444
  (caller min 0xAB246, max 0xB13D6), 43 distinct targets. Full caller→target list in
  **Appendix A**. Representative:
  `000AB240 LDI:32 #0x000E2C34,R12` / `000AB246 CALL:D @R12 ; 0x000E2C34`.
* `[code]` 18 computed `JMP @R12` sites use a **jump table inside the resident range**
  (0xF51CC–0xF61D8); target is loaded from that table, so the final PC is `[unknown]`.
  Full list in **Appendix B**. Example: `0xAB1FA LDI:32 #0x000F51CC,R12`,
  `0xAB200 LSL #2,R13`, `0xAB202 LD @(R13,R12),R12`, `0xAB204 JMP @R12`.
* `[code]` 13 further non-call `LDI:32` constants point at resident data/jump tables
  (0xF56DC, 0xF58DC, 0xF5C0C, 0xF586C, 0xF5814, 0xF6078 ×5, 0xF5EF0, 0xF5C0C, 0xF58DC),
  read by code at 0xAD2E2, 0xAEA04, 0xAEA14, 0xAF73E, 0xAFAA8, 0xB07FE/0xB084E/0xB08A8/
  0xB08F4/0xB0988, 0xB0A18, 0xAF6DC, 0xAF6EC. Their contents are `[unknown]`
  (bytes are 0xFF in this update file).
* `[code]` **data reads** into the blank range: `0x197EEA LDI:20 #0xFFBC0,R0` /
  `0x197EEE LD @R0,R5` (updater core region) then `LDUB @(R13,R5)` at 0x197EF2/0x197EFC/
  0x197F06; and `0x206E74`/`0x206E84`/`0x206E96` with `LD @R1/R0` at 0x206E78, 0x206E88,
  0x206E9A (USB service region). So 0xFFBC0 is read as a **pointer word** by 4 instructions
  [code]. Its value on the camera is `[unknown]`; settle by a camera USB read of 0xFFBC0.
* `[code]` a computed store annotated `; 0x000E0001` at 0x7B820 (`ST R0,@R4` after
  `0x7B816 LDI:20 #0xE0001,R4`); the address reaches that instruction via a branch, so it is
  a computed/annotated reference, not a fixed call.
* `[code]` 1,876 big-endian 32-bit words at 2-byte-aligned image offsets hold values in
  0xE0000–0xFFFFF (731 distinct values), including `0x40190`→0xEC001,
  `0xAB1FC`→0xF51CC, `0xAB242`→0xE2C34. Whether any of these words are used as code pointers
  rather than constants is `[unknown]`; settle by following each consumer in the disassembly.

### (b.3) Precisely what is [unknown]

* `[unknown]` what actually runs at 0xE0000–0xFFFFF on the camera: the 43 called addresses and
  18 jump-table bases are `[code]` facts about the calling code, but the bytes there are absent
  from the update file. Settle by a camera USB `0xFE34` read of 0xE0000–0xFFFFF (service mode
  `0xFC01`), or by extracting the resident flash from a camera with hardware tools.
* `[unknown]` who writes/programs that range (factory, service tool, or an updater path not
  found statically). Settle by tracing the flash-writer RAM routine and observing a full update
  on camera with the range read before/after.
* `[unknown]` whether resident code can load firmware from the SD card, i.e. whether any
  recovery path exists outside the main program. Settle by a camera test: an intentionally
  non-booting main program with a stock `D3200_0104.bin` on the card (destructive, not performed
  here), or by a full dump/analysis of resident code. `BRICK-SAFETY.md` correction and
  `SAFETY-HEADROOM-AUDIT.md` §12 state exactly this unknown.
* `[unknown]` which interrupt/exception triggers the resident calls; no trigger was traced for
  the updater pointer word either (`0x438DFC` → 0x389676, per
  `switch-study/3-code-space-risk.md` §4.2).
* `[camera]` recovery by reflashing stock from a patched state happened **once**:
  "Stock firmware read [camera + USB, 2026-12-26]: installed stock confirmed (buffer size
  `0x300000` at `0x6E4C4`)" (`KNOWLEDGE-MAP.md` §13, quoted in
  `SAFETY-HEADROOM-AUDIT.md` §B4). This proves recovery for a build that still reaches the
  menu, **not** for a bad main program [camera].

---

## (c) block0 (file 0x70–0xC0072)

### (c.1) Header / block table [code] (XOR-decoded stock file, `patch-firmware.js` parse)

* `[code]` header 0x00–0x1F = 32 bytes `91 87 3F 9A … E9 E1 FB 45`, purpose `[unknown]`
  (`SAFETY-HEADROOM-AUDIT.md` §B1: not an MD5/SHA of any block or of the file). Settle by
  finding code that reads those 32 bytes / a file-format spec; **no static reference found**
  in this study.
* `[code]` `0x20`: u32 block count = 2; `0x24` = 0x70; `0x28`/`0x2C` = 0.
* `[code]` two 32-byte records at 0x30 and 0x50, layout `[0..15] name, [16] u32 offset,
  [20] u32 length, [24..31] zero`:

| name (decoded bytes) | offset | length | ends | CRC-16 (stored BE) | computed |
|---|---|---|---|---|---|
| `a830m010300.bin\0` | 0x70 | 0xC0002 | 0xC0072 | `CF15` | `CF15` (equal) |
| `b830104a.bin\0\0\0\0` | 0xC0072 | 0xC80000 | 0xD40072 | `AD8B` | `AD8B` (equal) |

* `[code]` CRCs recomputed with CRC-16/CCITT init 0, poly 0x1021, MSB-first over the decoded
  block minus its last 2 bytes; matches `patch-firmware.js` `crcBig`/`correctCrcs` and
  `docs/verification-report.txt` (stock block0 CF15, block1 AD8B).
* `[code]` `tools/d3200-0104.dfr.txt` declares CODE ranges; the last declared range is
  `-m 0x000AB046-0x000B1444=CODE` (`ENCODER-PROGRAM.md` §4).

### (c.2) Proven contents [code]

* `[code]` separate decoded block0 file `decoded-d3200/a830m010300.bin` is 0xC0000 bytes
  (block0 minus its 2 CRC bytes), with 597,550 non-FF bytes; the full block0 in the container
  has 597,552 non-FF bytes of 0xC0002 (188,882 0xFF bytes), last bytes
  `01 03 00 00 13 11 14 12 cf 15`.
* `[code]` 16-byte prefix: `3c 1a bf c0 27 5a 05 00 03 40 00 08 00 00 00 00`, then mostly
  0xFF. As big-endian MIPS words under standard MIPS-I encoding these decode as
  `lui k0,0xbfc0 ; addiu k0,k0,0x500 ; jr k0 ; nop` (jump to 0xBFC00500). `[code]`.
* `[code]` `BRICK-SAFETY.md` "Correction 2026-12-26" line 238: "Block0 is MIPS code for the
  second processor, not the main processor's boot block as section 3 and others say";
  `FIRMWARE-FULL-MAP.md` header, `REQUEST-DOC-CORRECTIONS-TO-CLAUDECODE.md` and
  `SAFETY-HEADROOM-AUDIT.md` §12 repeat this. `ENCODER-PROGRAM.md` §11 notes the relationship
  of block0 to the codec CPU is `[unknown]`.
* `[code]` `SAFETY-HEADROOM-AUDIT.md` §12: "its exact role and the meaning of its 16-byte
  prefix remain `[unknown]`".

### (c.3) [unknown] about its role at power-on

* `[unknown]` whether the second processor boots from block0 at power-on, whether the main FR
  CPU executes any of it, and whether it takes part in accepting an SD update or recovering a
  bad main program. Settle by a hardware/boot trace of the second processor (or a MIPS-core
  emulator plus a dump of 0xBFC00500), or by a camera-side test that leaves block0 damaged
  (destructive, not performed).
* `[unknown]` which updater step writes block0 into flash. No static reference found to
  block0's file offset 0x70 in the flash-writer region examined; settle by tracing the
  `0xFC01`/Update-menu path and the writer's full argument list.

---

## (d) Start of block1, callers of the loaders, copy mechanism, emulator

### (d.1) What code runs first [code] / [emulator] / [unknown]

* `[code]` mem 0x40000 begins with `LDI:32 #0x50000000,R0` (dump in (a.2)); the vector word
  at 0xDFFFC = 0x40000 points there.
* `[code]` the only static chain from the reset code to the kernel init is
  0x40000 → … → 0x40A3C/0x40A42 `JMP 0x40D46` → 12 setup CALLs → 0x40D80 `CALL 0x40A44`
  → 0x40DFE → 0x40E2C `RETI`.
* `[emulator]` WatchProof ran from 0x40000 to 0x1E15E2 in a partial, hand-fed boot (see (a.3)).
* `[unknown]` whether the camera really executes this exact order at power-on (branch conditions,
  peripheral status bits and interrupts are not modelled). Settle by a camera-side trace/watchpoint
  or a peripheral-complete emulator boot.

### (d.2) Who calls 0x1977F8 and 0x195D5A [code]

* `[code]` `0x1977F8` is loaded at `0x10022A` (`LDI:32 #0x001977F8,R12`) and called at
  `0x100230` (`CALL @R12`) — inside **task 27's entry 0x100108** (task-table record 27 word
  `0x100108`, priority 1, attrs 0xC0000000). That is the **only** static reference found to
  0x1977F8 as a call target (3 lines contain the literal: the load, the call, the entry label).
* `[code]` task 27's call sequence around it (exact addresses):
  `0x100218/0x10021E CALL 0x19F76E`, `0x100220/0x100226 CALL:D 0x184F70`,
  `0x10022A/0x100230 CALL 0x1977F8`, `0x100232/0x100238 CALL 0x1B1E34`,
  `0x10023A/0x100240 CALL 0x194D70`, `0x100242/0x100248 CALL 0x100C84`,
  `0x10024A/0x100250 CALL 0x14ECAC`, and at `0x1002D4/0x1002DA CALL 0x197AF8`
  (second settings-block loader). The first six calls at 0x100142–0x10016A are
  `0x9DA8EEA8` (RAM code), `0x1A1F3C`, `0x1A0644`, `0x1A015A`, `0x1365C4`, `0x11C2CC`.
* `[code]` `0x9DA8EEA8` lies inside the RAM region copied from ROM `0x455AC4` by reset code
  at `0x40A00–0x40A1C` (0x1160 halfwords → 0x9DA8EE74) and by routine 0x40A94–0x40AB2.
* `[code]` `0x195D5A` is loaded at `0x206A5C` and called at `0x206A62` — inside the USB
  service-mode handler `0x206A2A` (command `0xFC01`, per `KNOWLEDGE-MAP.md` §10 and
  `FIRMWARE-FULL-MAP.md` §10: command table 0x356968, 83 records × 20 B). That is the **only**
  static reference found to 0x195D5A as a call target.
* `[code]` `0x194D70` is just `LDI:8 #0x20,R4 ; LDI:8 #0x00,R5 ; INT #0x40` with R12=0xE9;
  `0x1B1E34` calls `0x1B1E80` then `INT #0x40` with R12=0xE9, R4=0x3B. So task 27 also
  issues task-table syscalls for IDs 0x20 (32) and 0x3B (59) via these calls.
* `[unknown]` the exact ITRON service name for syscall 0xE9. `KERNEL-MAP.md` §7 correction
  states handler `0x41B1C` looks up the **task** table 0xD3468 (so it acts on a task, not a
  flag); my read of 0x41B1C confirms `LDI:32 #0x000D3468,R14 ; CALL 0x41E94` [code].
  Settle by fully disassembling 0x41B1C/0x41B76/0x41BBA and naming the µITRON call.

### (d.3) Copy mechanism [code] — DMA queue, not a plain memcpy

* `[code]` `0x1977F8` (start-up loader) sets R10=0x296C00 (ROM default copy),
  R8=0x9D979D64 (RAM destination), R9=0x9D9E4294 (pointer word written at 0x197820),
  R11=0x9D952C58, R0=0xD40000, R13=0x186EC, R1=0x454E444D ("ENDM" ASCII, big-endian).
* `[code]` `0x197822 LD @(R13,R0),R0` reads flash `0xD40000+0x186EC`; `0x19782A CMP R1,R0`;
  `0x19782C BNE 0x19786E`; on equality two copies are enqueued via `0x243D8C` at
  `0x197846` (dest R8, src 0xD40000, len 0x600) and `0x19786A` (dest R8+0x600,
  src 0xD40000+0x600, len 0x180F0; total 0x186F0). Mirror check at 0x19786E–0x1978C0
  uses 0xD60000; fallback at 0x1978C4–0x1978EA uses the ROM default 0x296C00
  (0x600 + 0x180F0).
* `[code]` 0x1977F8 then reads other word/flag tables via `0x26C1A0` (memcpy-like routine,
  byte loop at 0x26C1A0–0x26C1AE) from 0xF3FFF8/0xF5FFF8/0xF7FFF8/0xF9FFF8 into
  0x9D952Cxx (0x1978EC–0x197A24), calls `0x19634A` at 0x19794C/0x197A2E, and enqueues
  further copies from 0xF20000/0xF40000 or default 0x296C00+0x4B8C0 (len 0x157F0) and
  0xF60000/0xF80000 or default +0x610B0 (len 0x9480). At 0x197A9A–0x197AEE it **reads** the
  RAM settings block through the pointer word 0x9D9E4294 at offsets 0x18670/0x18672 and
  writes 0x4000 to offsets 0x18672, 0x1867A, 0x18682, 0x18684, 0x1868C, 0x18694.
* `[code]` 0x197AF8 (called from task 27 at 0x1002DA) repeats the ENDM pattern for
  0xDC0000 / 0xDE0000 with marker at +0x19AFC (len 0x19B00 to RAM 0x9D979D64+0x186F0),
  and 0xE00000 / 0xE20000 with marker at +0x196CC (len 0x196D0 to RAM +0x321F0),
  using callback `0x197C12`.
* `[code]` **`0x243D8C` is a DMA copy-queue enqueue routine**: it allocates a queue element
  (0x243DEA uses RAM pool 0x9D323328/0x9D323320/0x9D3058D8), stores src at +4, dest at +8,
  len at +0xC, callback at +0x10, flag 1 at +0; if `0x9D323330 == 0` it calls 0x243EF4
  with interrupts disabled via 0x40AB4/0x40ABA.
* `[code]` `0x243EF4` writes the DMA descriptor at `0x00000D00`:
  `STH #0x400,@0xD00`, src→0xD08, dest→0xD0C, len→0xD18, zeros→0xD10/0xD14/0xD1C,
  `STB #0x18,@0x466`, then `STH #0xE14A,@0xD04` (start); `0x243F48` on completion calls
  the element's +0x10 callback if set and clears 0x9D323330.
* `[code]` completion ISR: vector 201 (word 0xDFF24) → 0x4362E, which calls 0x243DE0 at
  0x43638/0x4363E; 0x243DE0 calls 0x243F48 then 0x243EF4 (next queued copy). So the
  settings copies at start-up are **DMA-driven queue copies** [code], with callbacks
  `0x197C22` (plain `RET`), `0x197C02` (`INT #0x40` 0xD0 with R4=1,R5=0x400000) and
  `0x197C12` (0xD0 with R4=1,R5=0x200000).
* `[code]` twin `0x195D5A` uses the same ENDM checks (0x195D7C, 0x195DCC, 0x195E32) but
  **direct `memcpy` via `0x26C1A0`** at 0x195D9A/0x195DB8/0x195DE4/0x195E02/0x195E0C/
  0x195E26 instead of the DMA queue. That is why the emulator can run the twin and not the
  start-up loader (also stated in `SensorProof.java` header and `SENSOR-COPY-TEST.md`).
* `[emulator]` my run of the existing `SensorProof.java` (compiled to temp only) on the
  decoded stock image with blank flash:
  `b830104a.bin flash=default: block at 9D979D64, equal to this image's default copy: true`,
  and capture mode 4 → rows 314..3707, mode 5 → rows 304..3719, modes 0/6 → rows 2..4019.
  With `stored` (stored copy = the same stock default bytes) the same line and the same chip-1
  messages were produced; that run is not discriminating between the two sources because both
  copies are byte-identical [emulator].
* `[emulator]` these runs prove that 0x195D5A, started in the emulated FR CPU, writes the
  settings-block pointer 0x9D9E4294 = 0x9D979D64 and that the resulting 0x186F0-byte RAM
  block equals the ROM default 0x296C00 when flash 0xD40000/0xD60000 is blank [emulator].
* `[unknown]` whether 0x1977F8's DMA copies complete as intended on the camera (no harness
  run was made for it; the emulator maps neither the 0xD00 DMA registers nor the DMA interrupt
  as a peripheral). Settle with a camera USB read of 0x9D979D64–0x9D9B2454 after power-on, or
  a DMA-capable emulator model.
* `[emulator]` **The emulator cannot run the kernel, DMA or external interrupts**: stated in
  `SensorProof.java` lines 18–19, `switch-study/3-code-space-risk.md` §4.1/§6 and
  `SENSOR-COPY-TEST.md`; consistent with the DMA-register and ISR code above [code]. It can
  run single FR routines with seeded inputs and memory (as `SensorProof`/`PlayProof` do)
  [emulator].

---

## (e) Task creation order

* `[code]` task table `0xD3468`: header `u16 max_id = 0x4D = 77`, `u16 rec_size = 0x1C = 28`;
  77 records at 0xD346C..0xD3CD7. Record layout (7 words): TCB RAM ptr,
  `(id<<16)|priority`, 0, attrs, ENTRY PC, stack base, 0. 76 records have attrs 0x40000000;
  **task 27 alone** has attrs 0xC0000000, id 0x1B, priority 1, entry 0x100108, TCB
  0x68000EC4, stack 0x9DAA8B84 [code]. Task 28 entry 0x1230A2 (word 0xD3770), task 29
  0x126E5A (word 0xD378C), task 32 entry 0x194D7C [code]; `KERNEL-MAP.md` §4 lists all 77.
* `[code]` kernel setup routine 0x40F00 reads 0xD3468 (max_id, rec_size at 0x40F0A/0x40F0C),
  sets R0 = max_id+1 = 78, R2 = table+4, and loops 0x40F18–0x40F42 calling `0x41BBA`
  once per iteration, R2 += 28 each time (`ADD R1,R2` in the `BNE:D` delay slot). So TCB
  templates are set up **in table order, id 1 … 77 (78 iterations)**; its `BTSTH #0x4/@R8`
  and `BTSTH #0x8/@R8` tests at 0x40F26/0x40F32 concern the attrs word [code].
* `[code]` **proven static order of 0xE9 syscalls in task 27's entry** (R4 values, in code
  order; each `INT #0x40` address in parentheses): 0x0E (0x100174), 0x0F (0x10017E),
  0x10 (0x100188), 0x11 (0x100192), 0x14 (0x10019C), 0x15 (0x1001A6), 0x0D (0x1001B0),
  0x12 (0x1001BA), 0x13 (0x1001C4), 0x0A (0x1001CE), 0x0B (0x1001D8), 0x0C (0x1001E2),
  0x04 (0x1001EC), 0x17 (0x100306), 0x2D (0x100328), 0x30 (0x100334). Then via calls:
  0x20 at 0x194D78 (0x194D70), 0x3B at 0x1B1E40 (0x1B1E34). Handler 0x41B1C uses the
  task table [code]; the µITRON service name (create/activate/wake) is `[unknown]`.
* `[code]` `KERNEL-MAP.md` §11 correction: 0xE9's handler 0x41B1C looks up the task table,
  so it acts on a task, not a flag; task 27 is "dispatcher" by fingerprint, and tasks
  10–21 are the "worker pool" (all prio 14), but those names are behavioural fingerprints,
  not proven creation events.
* `[unknown]` which of the 77 tasks are actually **created/started** at start-up, and in what
  real scheduler order. No camera observation of task creation exists and the emulator does not
  run the kernel [emulator]. Settle by (1) a camera USB `0xFE34` read of the 77 TCB state bytes
  from 0x68000A4C onward (step 0x2C per task) immediately after power-on, (2) full
  disassembly of 0x41BBA/0x41B76/0x41B1C plus branch-condition tracing, or (3) an emulator
  kernel/interrupt model.
* `[unknown]` whether the first `RETI` at 0x40E2C selects task 27 (the unique-attrs record)
  or the TCB pointed to by word 0xD3CD8 (= 0x68001788). Settle by a kernel-capable emulator
  trace or a camera TCB-state read.

---

## (f) Tables / settings read before the menu — what is proven

All items below are `[code]` for **address + reader code address + what the reader does**; the
final column says whether reaching it before the menu is proven. "Static chain" is not execution.

| Table / setting | Address | Reader code address (proven) | Proven read / use | Before menu? |
|---|---|---|---|---|
| Vector table | 0xDFC00–0xDFFFF (256 u32) | TBR set `0x40066`; `0x1C87F4` (returns base), `0x1C8800` (`LD @R4`), `0x1C8CDE`→TBR reset; word 0xDFF80 read via vector 224 → ISR 0x42F78 (`0x42F92 CALL 0x12692A`) | 0xDFFFC=0x40000, 0xDFEFC=0x40CBC (INT 0x40), 0xDFF80=0x42F78, default 0x40B4C | static path only; `[unknown]` |
| Syscall offset table | 0x40B54–0x40CB3, 176 u16 | `0x40CFA LDI:32 #0x40CB4,R13`; `0x40D00 LDUH @(R13,R12)`; `0x40D06 CALL @R12` | signed offset added to base 0x40CB4 for `INT #0x40` (`KERNEL-MAP.md` §2) | `[unknown]` |
| Low-mem triplets | 0x600/0x640/0x680 (+4n) | written at 0x40068–0x40118 | six triplets listed in (a.3) | `[unknown]` semantics |
| Boot copy tables | 0x436A94 (len 0x127B8→0x9D313838), 0x456C24 (0x20→0x680008F0; 0→0x574AC), 0x456C44 (0→0x995DFC80), 0x455AC4 (0x1160 halfwords→0x9DA8EE74) | `0x4099E`, `0x409C2`, `0x409E6`, `0x40A0A`, `0x40A28`, `0x40A9E` | reset code copies these ROM tables to RAM before jumping to 0x40D46 | static path; `[unknown]` on camera |
| Word 0x301138 | 0x301138 | `0x40906 LDI:32`, `0x4090C LD @R0`, `0x40914 CALL @R0` | computed call if non-zero; **no static reference found** to its value | `[unknown]` |
| Kernel object tables | 0xD3468 (tasks, 77×28), 0xD3CF4 (93×16 sem), 0xD42C8 (84×16 flags), 0xD480C (26×12 mbox), 0xD4948, 0xD4968 (8×24 mutex), 0xD4A2C, 0xD4A30; word 0xD345C | setup loops 0x40F00, 0x40F48, 0x40F6E, 0x40F94, 0x40FBA, 0x41006, 0x4104C, 0x41072; word read at 0x40EC8; handlers e.g. 0x41B20, 0x4209E, 0x42138 | each loop reads header `u16 max_id, u16 rec_size` then records, writes RAM CBs; 0xD4A2C/0xD4A30 have entry count 0 (`switch-study/3-code-space-risk.md` §2.1) | static path; `[unknown]` on camera |
| Word 0xD3CD8 | 0xD3CD8 (=0x68001788) | `0x40DFE LDI:32 ; 0x40E04 LD @R0,R14 ; 0x40E0C ST R14,@0x68000910 ; 0x40E0E LD @(R14,0x18),R0 ; MOV R0,USP` | initial TCB context before `RETI` 0x40E2C | static path; `[unknown]` |
| Word 0xDFBF0 | 0xDFBF0 | `0x100C9E`, `0x197ED6`, `0x197ECA`, `0x197F2E`, `0x19804E` and 12 more (17 literal refs) | read as a word by start-up-chain and updater code | `[unknown]` |
| Settings descriptor table | 0x304D0C, 97×16 B `[RAM u32, u16, u16, u32 type, u32 thunk]`; record 0 = (0,0,0,3,0x1B4800), record 3 = (0x9D2645BB,16,11,1,0x1B4810); last thunk 0x1B4C5E; followed by ASCII `"<<<..."` | 8 literal refs: 0x1B4E44 (getter 0x1B4E2A), 0x1B4E8A (commit 0x1B4E82), 0x1B4EE4, 0x1B4F12 (set 0x1B4F02), 0x1B4F54, 0x1B4FBC, 0x1B4FEC, 0x1B5016. Bound `LDI:8 #0x61,R0` (=97) at 0x1B4E3A | getter reads `+8` type and `+6` length; commit calls thunk `+0xC`; setter clamps `+4` and calls memcpy 0x26C1A0 | static chain only: task 27 `0x100240 CALL 0x194D70` → `INT #0x40` 0xE9 R4=0x20 → task 32 entry 0x194D7C → loop calls 0x194F48/0x1950CE/0x195158/0x195392/0x195796 → `0x194FBA CALL 0x1B4E2A`, `0x19582A CALL:D 0x1B4E82`, `0x1950F8 CALL:D 0x1B4EC8`, `0x1954A2`/`0x1954EA CALL:D 0x1B4F02`. Whether it is reached before the menu is `[unknown]`; settle with a camera USB read of `0x9D2928BC`/`0x9D29291E` after power-on, or a kernel-capable emulator trace |
| Settings block in RAM 0x9D264xxx | descriptor RAM pointers in 0x9D263xxx–0x9D292xxx; pointer word 0x9D9E4294 (63 literal refs), RAM block base 0x9D979D64 (9 refs) | `0x1001EE/0x1001F8` clear 0x9D26396B/0x9D26396A, `0x100200 BORH #0x4,@0x9D2640DA`; `0x194DFC` clear 0x9D264DEC; `0x197A9A` `LD @R9` (0x9D9E4294) then `LDUH @(R13,R0)` at +0x18670/+0x18672; `0x10035C LDUB 0x9D263971`, `0x100370 BTSTH 0x9D26448C`, `0x10038A BTSTH 0x9D2640DA`, `0x10039C BTSTH @R8(0x9D2640D7)`; `0x197EE8 STB 0x9D2645CB`; `0x206A70/0x206A76` read 0x9D26459A | proven reads/writes of named bytes/words in the settings area; 0x1977F8 reads the copied RAM block at +0x18670/+0x18672 and defaults six u16 fields to 0x4000 | static chain for task 27 and the loader; `[unknown]` whether the menu requires them |
| Sensor settings default copy | 0x296C00, length 0x186F0 (0x600 + 0x180F0), ends 0x2AF2F0; next blocks 0x2AF2F0/0x2C8DF0/0x2E24C0 | `0x1977FE LDI:32 #0x296C00,R10`; fallback copy at `0x1978CE` (R4=0x600), `0x1978D4/0x1978D8` (src = 0x296C00+0x600), `0x1978DA` (len 0x180F0); block 2 at `0x19799A` (+0x4B8C0), `0x1979A0/0x1979A4`, `0x1979A6` (len 0x157F0); block 3 at `0x197A7C` (+0x610B0), `0x197A82/0x197A86`, `0x197A88` (len 0x9480); twin `0x195D68`, `0x195E0E/0x195E16`, `0x195F6A` (`0x195F6C` holds word 0x00296C00, per `SENSOR-COPY-TEST.md`); `0x197B00` | ROM default block is the fallback source when neither flash copy is stamped; `0x29DE72` is offset 0x7272 inside it (`switch-study/3-code-space-risk.md` §2.2) | `[emulator]` twin loader proven; start-up loader's DMA copies `[unknown]` on camera |
| "ENDM" marker check | constant 0x454E444D; flash 0xD40000+0x186EC, mirror 0xD60000+0x186EC; also 0xDC0000/0xDE0000+0x19AFC and 0xE00000/0xE20000+0x196CC | `0x197816`, `0x197822`, `0x197824`, `0x19782A`, `0x19786E`, `0x19787E`, `0x1978A2`; `0x197B0C`, `0x197B12`, `0x197B88`, `0x197B8C`; twin `0x195D76/0x195D7C/0x195D7E/0x195D84`, `0x195DC2`, `0x195DCC`, `0x195E2E`, `0x195E32` | `LD @(R13,R0),R0 ; CMP 0x454E444D,R0 ; BNE` selects flash copy over ROM default | `[code]` + `[emulator]` for the twin; camera-side flash content `[camera]` supported indirectly: "the camera uses a stored settings copy" (`SENSOR-COPY-TEST.md` test 1+2 results, 2026-12-25) |
| Task / event tables | 0xD3468 (above), 0x9D31EBFC RAM 108-entry handler table | dispatcher `0x1A1F4C LDI:32 #0x9D31EBFC,R13` (`USB-FILESYSTEM-MAP.md` §3) | `if (id<0x6C) fn = RAM_table[0x9D31EBFC+id*4]; if(fn) fn()` | who fills 0x9D31EBFC is `[unknown]`; `[emulator]` WatchProof saw 0 accesses in partial boot |
| Command table | 0x356968–0x356FE4, 83×20 B | `0x206A18 LDI:32 #0x356968,R4` (before service entry 0x206A2A) | records (opcode, check, flag, 2 handlers); `0xFC01`→0x206A2A | `[camera]` "Read commands were used on the camera" (`FIRMWARE-FULL-MAP.md` §10); before-menu use `[unknown]` |
| Other ROM tables found | 0x303EA0 (CRC-16 table), 0xD31A4 (8 download sizes), 0x281330 (state→code), 0x30C210/0x30C220, 0x26DF54 (8 words), 0xD2C60/0xD2CAC, 0x438DFC (→0x389676 updater pointer) | `0x1A09D4`; `0x88DBE`/`0x88DE4`/`0x88E0E`/`0x88E3C`; `0x124B02`; `0x1C3A9A`/`0x1C3ABC`; `0x10012C` (copies 8 bytes / two words to task-27 stack at 0x100132–0x10013A); `0x6FC74`/`0x70DAA`; `switch-study/3-code-space-risk.md` §4.2 | each literal is loaded by code; 0x26DF54 is on the task 27 entry path | `[unknown]` whether any of the others is read before the menu; settle by tracing each consumer's callers and branch conditions |
| CRC-16 routine / table at runtime | 0x1A09C8, table 0x303EA0 | callers `0x16EFCE`, `0x19634A` (used by 0x1977F8 at 0x19794C/0x197A2E), `0x198262` (`switch-study/3-code-space-risk.md` §5) | CRC routine called from settings code and updater code | whether the program in flash is CRC-checked at runtime is `[unknown]` |

* `[code]` 1,876 in-image words pointing into 0xE0000–0xFFFFF and 731 distinct values were
  found (see (b.2)); they are constants/pointer candidates whose consumers were not all traced.

---

## (g) Explicit lists

### (g.1) "Power-on proven reached" list

* `[camera]` "Stock firmware read [camera + USB, 2026-12-26]: installed stock confirmed (buffer
  size `0x300000` at `0x6E4C4`)" (`KNOWLEDGE-MAP.md` §13). So on stock firmware the power-on
  chain reached a state where the camera's USB service mode could read RAM; and the
  Setup → Firmware version → Update route was used on this camera for the stock reflash
  (`TESTING.md` §4, `SAFETY-HEADROOM-AUDIT.md` §B4: "Reflashing stock from a patched state did
  happen once on this camera"). This proves the **menu/Update route** worked for those builds.
* `[camera]` "the camera uses a stored settings copy, and id 53 bypasses it"
  (`SENSOR-COPY-TEST.md`, test 1 + 2 results, 2026-12-25, 97-line shift of the noise pattern).
  This proves a stored-copy selection happened on the camera; it does **not** prove which
  ENDM branch or which loader ran [camera].
* `[emulator]` 0x40000 → boot code → hardware-poll loops → 0x1E15E2 in the partial
  `WatchProof` boot (400,000 steps, two sets of status bits crafted); no event-table accesses
  (`SYMBOL-TRANSFER-101-TO-104.md` §3d, `FIRMWARE-FULL-MAP.md` §10j).
* `[emulator]` 0x195D5A → 0x195E28 on the decoded stock image with blank flash: pointer
  0x9D9E4294 = 0x9D979D64 and the 0x186F0-byte RAM block equal to the ROM default 0x296C00
  (`true`), plus the chip-1 register lists for capture modes 0/4/5/6 (my run, (d.3)).
* `[code]` everything else in this file is static evidence (bytes, call sites, static chains),
  **not** proof of power-on execution. In particular no `[code]` item proves that task 27,
  0x1977F8, the descriptor table, the menu, or the updater core 0x197C32 was reached at
  power-on on the camera.

### (g.2) "[unknown] / needs camera or emulator" list (with what would settle it)

1. `[unknown]` Hardware reset semantics, the function of word 0xDFFFC as a reset vector, and
   what the FR CPU actually executes first on power-on. Settle: hardware register manual / boot
   trace on camera, or a reset-modelling emulator run.
2. `[unknown]` What runs at 0xE0000–0xFFFFF, who writes it, and whether it can load firmware
   from the card. Settle: camera USB `0xFE34` read of that flash range, full resident-code dump,
   or a camera test of recovery from a non-booting main program (destructive; not done).
3. `[unknown]` block0's role at power-on / which CPU boots it / whether it is part of recovery.
   Settle: second-processor boot trace or MIPS-core emulation with a dump of 0xBFC00500.
4. `[unknown]` Whether 0x1977F8's DMA settings copies really complete before the menu; what
   the 8-byte words copied from 0xF3FFF8/0xF5FFF8/0xF7FFF8/0xF9FFF8 into
   0x9D952C40–0x9D952C58 contain. Settle: camera USB reads of those RAM addresses and of
   0x9D979D64+ after power-on; DMA-capable emulator.
5. `[unknown]` Which of the 77 tasks are created/started at start-up and in what order; which
   task the `RETI` at 0x40E2C starts. Settle: camera USB read of TCB state bytes from
   0x68000A4C, kernel-capable emulator trace, or full handler disassembly.
6. `[unknown]` Whether the settings descriptor table (0x304D0C), the 0x9D264xxx settings
   bytes, the vector/task tables and the other tables in (f) are read **before the menu is
   usable**, and in what order. Settle: camera USB reads of the named RAM words immediately
   after power-on (without USB service mode changing them — note the USB caveat in
   `switch-study/3-code-space-risk.md` §4.1), or an emulator with kernel + interrupts.
7. `[unknown]` What triggers the updater pointer word 0x438DFC → 0x389676 → 0x197C32, and
   whether any card-side code can reach it (`switch-study/3-code-space-risk.md` §4.2:
   "what triggers that entry was not traced. Card code was not identified or traced.").
   Settle: trace callers of 0x389676 and the menu/Update event chain; camera observation of the
   Update menu path.
8. `[unknown]` µITRON service names for 0xE9/0xE5 and semantics of the TCB/queue routines
   0x41BBA, 0x41B76, 0x41B1C. Settle: full handler disassembly plus a kernel-capable emulator.
9. `[unknown]` Whether the camera validates the two block CRCs at runtime (only the file-level
   CRC check is proven by `patch-firmware.js`/`verify-image.py`). Settle: a camera test with an
   invalid block CRC (destructive; not done) or tracing the updater's CRC consumers.
10. `[emulator]` **Hard limit:** the emulator cannot run the kernel, DMA or external interrupts,
    and `WatchProof`'s boot is blocked at `0x40404`, `0x405D6`, `0x1E15E2` by hardware-status
    poll loops it cannot satisfy without peripherals. So items 1, 4, 5 and 6 cannot be settled
    with the present harnesses; they need a peripheral/interrupt model or camera observations.

---

## Appendix A — all 263 computed CALL sites into 0xE0000–0xFFFFF [code]

Format: `target (count): caller addresses`. Callers are the `CALL`/`CALL:D @R12` instruction
addresses; the preceding `LDI:32 #target,R12` is 6 bytes earlier (or in the delay-slot
arrangement shown for the two-`CALL` sites).

```
0x0E005C (1): 0x0AB550
0x0E0160 (3): 0x0AB58C, 0x0AB7E8, 0x0AB818
0x0E0176 (10): 0x0AB5AA, 0x0AB5D8, 0x0AB606, 0x0AB634, 0x0AB65C, 0x0AB684, 0x0AB6AC, 0x0AB6D4, 0x0AB6FC, 0x0AB724
0x0E0A7A (2): 0x0AB7F6, 0x0AB824
0x0E104E (8): 0x0AE6E6, 0x0B02A0, 0x0B02AC, 0x0B02C0, 0x0B0378, 0x0B0384, 0x0B0398, 0x0B05CE
0x0E1E14 (1): 0x0AD092
0x0E1E1E (2): 0x0AD04A, 0x0AD076
0x0E1E34 (2): 0x0AFCF6, 0x0AFD2A
0x0E1F22 (2): 0x0AFCDE, 0x0AFD14
0x0E1FA6 (1): 0x0AB990
0x0E2128 (1): 0x0B0A82
0x0E21E6 (1): 0x0ABADA
0x0E228A (2): 0x0AD03C, 0x0AD068
0x0E2C34 (76): 0x0AB246, 0x0AB5BA, 0x0AB5E8, 0x0AB616, 0x0AB644, 0x0AB66C, 0x0AB694, 0x0AB6BC, 0x0AB6E4, 0x0AB70C, 0x0AB734, 0x0AB786, 0x0AB836, 0x0ABF7A, 0x0ABF94, 0x0ABFAE, 0x0ABFC8, 0x0ABFE2, 0x0ABFFC, 0x0AC016, 0x0AC0A8, 0x0AC120, 0x0AC18E, 0x0AC1A8, 0x0AC306, 0x0AC3A4, 0x0AC40C, 0x0AC41C, 0x0AC44E, 0x0AC4D0, 0x0AC510, 0x0AC548, 0x0AC574, 0x0AC59E, 0x0AC5BC, 0x0AC5F8, 0x0AC638, 0x0AC844, 0x0AC946, 0x0AC986, 0x0ACB0E, 0x0ACB30, 0x0ACB52, 0x0ACB74, 0x0ACB96, 0x0ACBB8, 0x0ACBDC, 0x0ACBFE, 0x0ACC1A, 0x0ACC40, 0x0ACC66, 0x0ACC8C, 0x0ACCB2, 0x0ACCD8, 0x0ACCFE, 0x0ACD26, 0x0ACE92, 0x0ACEC8, 0x0ACF06, 0x0ACF16, 0x0ACF46, 0x0ACF64, 0x0ACF9E, 0x0ACFAE, 0x0ACFDA, 0x0AD012, 0x0B0320, 0x0B03A8, 0x0B042A, 0x0B04E0, 0x0B057C, 0x0B06A0, 0x0B11AC, 0x0B12FE, 0x0B137C, 0x0B13D6
0x0E4AC8 (2): 0x0ABCEA, 0x0ABD06
0x0E5744 (1): 0x0ABFEE
0x0E58C4 (67): 0x0AC042, 0x0AC05A, 0x0AC072, 0x0AC086, 0x0AC0BA, 0x0AC0E0, 0x0AC132, 0x0AC158, 0x0AC1B8, 0x0AC1D0, 0x0AC1E8, 0x0AC200, 0x0AC218, 0x0AC238, 0x0AC250, 0x0AC27C, 0x0AC2B8, 0x0AC2CE, 0x0AC316, 0x0AC3B4, 0x0AC42C, 0x0AC45E, 0x0AC474, 0x0AC48A, 0x0AC4A0, 0x0AC4B6, 0x0AC4E0, 0x0AC4F6, 0x0AC520, 0x0AC558, 0x0AC5CC, 0x0AC608, 0x0AC61E, 0x0AC648, 0x0AC6A6, 0x0AC6FE, 0x0AC720, 0x0AC742, 0x0AC85C, 0x0AC874, 0x0AC88C, 0x0AC8A4, 0x0AC8BC, 0x0AC8D4, 0x0AC8EC, 0x0AC904, 0x0AC920, 0x0AC960, 0x0AC9A0, 0x0AC9E0, 0x0AC9F6, 0x0ACA10, 0x0ACA28, 0x0ACA7E, 0x0ACA94, 0x0ACAAE, 0x0ACAC6, 0x0ACD3E, 0x0ACD80, 0x0ACD96, 0x0ACDAA, 0x0ACDBE, 0x0ACE0E, 0x0ACE22, 0x0ACE36, 0x0ACE4E, 0x0ACE66
0x0E58CC (6): 0x0AD0A8, 0x0AD0BE, 0x0AD0D4, 0x0AD0EA, 0x0AD100, 0x0AD116
0x0E5968 (1): 0x0ABF20
0x0E60E0 (4): 0x0AD136, 0x0AD2B2, 0x0ADB42, 0x0ADB5C
0x0E612A (2): 0x0ADADE, 0x0ADAF0
0x0E6172 (2): 0x0ADAFA, 0x0ADB0C
0x0E7508 (3): 0x0ADB84, 0x0ADE54, 0x0AE40A
0x0E7528 (1): 0x0AE3A0
0x0E7548 (1): 0x0AE3AA
0x0E755E (2): 0x0AE3B2, 0x0AE3C8
0x0E91D0 (1): 0x0AD032
0x0EC708 (1): 0x0B062E
0x0EDD68 (1): 0x0B09FA
0x0EEAE6 (1): 0x0B0140
0x0F1F34 (1): 0x0B10C2
0x0F1FE4 (1): 0x0B10CA
0x0F2DD0 (3): 0x0B1120, 0x0B112C, 0x0B113C
0x0F3EB4 (1): 0x0B1144
0x0F3EC8 (1): 0x0B114E
0x0F4674 (4): 0x0B041A, 0x0B04D0, 0x0B056C, 0x0B0690
0x0F46D2 (1): 0x0AB8F6
0x0F4962 (1): 0x0AB8AC
0x0F4E70 (4): 0x0AB882, 0x0AB8A2, 0x0AB8CC, 0x0AB8EC
0x0F5062 (17): 0x0AE110, 0x0AE124, 0x0AE144, 0x0AE15C, 0x0AE188, 0x0AE1A0, 0x0AE1BC, 0x0AE20A, 0x0AE224, 0x0AE23A, 0x0AE258, 0x0AE272, 0x0AE296, 0x0AE2AC, 0x0AE34C, 0x0AE378, 0x0AF80C
0x0F50B0 (3): 0x0AD614, 0x0AD8DA, 0x0B0B8E
0x0F50FE (15): 0x0AC668, 0x0AEE0C, 0x0AFA06, 0x0AFB34, 0x0AFC08, 0x0AFC30, 0x0AFC96, 0x0AFCC0, 0x0B06DC, 0x0B06E8, 0x0B07C0, 0x0B0912, 0x0B092A, 0x0B09A2, 0x0B09BA
0x0F5146 (3): 0x0AC58A, 0x0AFC20, 0x0B0CD6
```

## Appendix B — 18 computed JMP sites via resident jump tables [code]

`LDI:32` site (table address) → `JMP @R12` site. The loaded target is `[unknown]`.

```
0x0AB1FA (0xF51CC) -> 0x0AB204
0x0AC2DE (0xF5470) -> 0x0AC2E8
0x0AC346 (0xF5488) -> 0x0AC350
0x0AC37C (0xF54B4) -> 0x0AC386
0x0AC3C4 (0xF5568) -> 0x0AC3CE
0x0AC3DC (0xF5598) -> 0x0AC3E6
0x0AC6D0 (0xF564C) -> 0x0AC6DA
0x0AC79A (0xF567C) -> 0x0AC7A4
0x0ACEB2 (0xF56AC) -> 0x0ACEBC
0x0ACF88 (0xF56C4) -> 0x0ACF92
0x0AD318 (0xF56EC) -> 0x0AD322
0x0ADEAE (0xF57E4) -> 0x0ADEB8
0x0AEAFA (0xF5E38) -> 0x0AEB04
0x0AEE8E (0xF5E68) -> 0x0AEE98
0x0AF07C (0xF5E94) -> 0x0AF086
0x0AF8A2 (0xF5EC0) -> 0x0AF8AC
0x0B06C4 (0xF5ED8) -> 0x0B06CE
0x0B11D2 (0xF61D8) -> 0x0B11DC
```

---

## Summary (key proven facts / key unknowns)

`[code]` Vector table 0xDFC00 (256 BE words); word 0xDFFFC = 0x00040000 → first instructions at
mem 0x40000 (`LDI:32 #0x50000000,R0`), TBR set to 0xDFC00 at 0x40066; kernel µITRON string at
0x40D92; kernel setup at 0x40D46 calls 12 init routines then `RETI`. `[code]` Resident range
0xE0000–0xFFFFF is 131,072 bytes of 0xFF in the update file, yet 263 computed CALLs (43 targets)
and 18 resident-table JMPs from 0xAB046–0xB1444, plus reads of pointer word 0xFFBC0, target it;
updater steps program only up to 0xDFFFF. `[code]` block0 (`a830m010300.bin`, off 0x70, len
0xC0002, CRC CF15, MIPS prefix `lui k0,0xBFC0; addiu; jr k0; nop`, 597,552 non-FF bytes) and
block1 (`b830104a.bin`, 0xC0072, 0xC80000, CRC AD8B). `[code]` Task table 0xD3468 has 77 records;
task 27 (prio 1, attrs 0xC0000000, entry 0x100108) calls start-up loader 0x1977F8 at 0x100230;
USB service 0x206A2A calls twin 0x195D5A at 0x206A62. `[code]` 0x1977F8 checks "ENDM" at
0xD40000/0xD60000+0x186EC and enqueues DMA copies via 0x243D8C (descriptor 0xD00, completion ISR
vector 201→0x4362E); 0x195D5A uses memcpy 0x26C1A0. `[emulator]` SensorProof on stock: block at
0x9D979D64 equal to default copy 0x296C00 (blank flash); partial WatchProof boot reached 0x1E15E2.
`[camera]` One stock reflash and a stored-settings-copy preference were observed on the camera.

`[unknown]` Reset-vector hardware semantics; contents/purpose/writer/card-loading ability of
resident code; block0's power-on role; whether the DMA copies, task 27, descriptor table
0x304D0C (97 records), 0x9D264xxx settings bytes, vector/task tables or updater core are reached
before the menu; which of the 77 tasks are created at start-up; what triggers 0x438DFC→0x389676.
Settle via camera USB reads of named RAM/flash addresses, full kernel/DMA-capable emulation, or
tracing the noted callers/branch conditions. `[emulator]` The emulator cannot run the kernel, DMA
or external interrupts.

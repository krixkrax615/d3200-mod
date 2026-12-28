# Agent C — ramcode.asm port accesses (READ-ONLY TRACE)

Question: "what is input port `0x50000119` bit 2 connected to?" — **ramcode scope only, with quick cross-checks**.

Sources: `%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\ramcode.asm` (793,360 B, 18,795 lines; header: `Disassembly of 0x800813D0-0x8008BCD7 (file 0x00000000) as CODE:16`), `docs/RESIDENT-CODE.md`, `resident.asm`, `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`, `tools/fr-harness/*.java`, emulator sources/classes under `tools/nikon-firmware-tools/Java/Emulator/`. [code] = read from disassembly/bytes; [emulator] = emulator source, emulator-generated annotation, or a read-only run of existing emulator classes; [camera] = camera observation; [doc claim] = from `docs/RESIDENT-CODE.md` (unverified here); [unknown] = not settled. No USB, SD, builds, flash, commit/push were used; no existing file was modified; the only created file is this one. [code]

## 0. Method (so "exhaustive" is checkable) [code]

- [code] Parsed all 18,795 lines: 17,733 instruction lines, 84 distinct mnemonics; the header says the whole file is CODE:16, so there is no data region in this disassembly. [code]
- [code] Collected every `0x5000xxxx` literal/immediate and every `; 0x...` address annotation (1,368 annotated instruction lines; 21 annotated into `0x50000000`-`0x50000FFF`). [emulator] The `; 0x...` annotations are computed by NikonEmulator `vdev` and are treated as [emulator] corroboration.
- [code] Ran a constant-propagation dataflow over the whole file (lattice UNVISITED < CONST < TOP; seeds: `0x800813D0` plus all 33 port-base LDI sites), following `CALL`/`CALL @Rn`/`JMP @Rn` with known constants, both edges of conditional branches, `MOV`, `LDI`, `ADD`/`ADD2`, `EXTSB`, `LSL`/`LSR`, `AND`/`OR`/`EOR`. Memory operands were resolved from `@Rn`, `@(Rn,#imm)`, `@(Rn,Rm)`, `@Rn+`, `@-Rn`. [code] This resolved 55 distinct instructions into `0x50000000`-`0x50000FFF`; adding the one annotation-only site (`0x8008352C`) gives **56 distinct port-block accesses**.
- [code] All 92 `BANDL/BANDH/BTSTL/BTSTH/BORL/BORH` instructions were byte-decoded against FR `InstructionFormat.C` layout `[op | x(4) | Ri(4)]`: `x = (opcode>>4)&0xF`, `Ri = opcode&0xF` — 92/92 matched the printed mnemonic, `#u4` and register. [emulator] Confirmed with `FrInstructionSet.instructionMap` (see §e).
- [code] Checked `0x50000200`-block (direction/config) writes, halfword/word reads, and indexed forms: no `@(Rn,Rm)` operand whose base register gets a `0x5000xxxx` constant in the same 1,053 blank-line-delimited blocks or a ±25-instruction window (0 found; 845 `@(Rn,Rm)` operands exist). [code]
- [code] Build a static call graph from the three task entries using explicit `CALL`/`JMP` targets and `CALL @R12` annotations (T1 6,830 instructions, T2 36, T3 1,224). [code] Legend in the table: T1 = `0x800813D0` card/flash, T2 = `0x80081968` LED blink, T3 = `0x80082898` serial, `−` = not reached from those three entries by explicit static control flow (**computed call not excluded**).
- [emulator] + [code] Emulator syscall mapping used below comes from `tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/realos-systemcalls.properties` (see §e).

## (a) EXHAUSTIVE port references in ramcode.asm

### (a1) All 33 static `0x5000xxxx` literals (address loads only; no I/O access by themselves) [code]

| run addr | bytes | instruction | role |
|---|---|---|---|
| `0x800813D6` | `9F8850000100` | `LDI:32 #0x50000100,R8` | [code] address load only |
| `0x80081476` | `9F8950000100` | `LDI:32 #0x50000100,R9` | [code] address load only |
| `0x80081598` | `9F8950000100` | `LDI:32 #0x50000100,R9` | [code] address load only |
| `0x8008174A` | `9F8950000100` | `LDI:32 #0x50000100,R9` | [code] address load only |
| `0x8008196C` | `9F8550000100` | `LDI:32 #0x50000100,R5` | [code] address load only |
| `0x80082874` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800828FE` | `9F8A50000100` | `LDI:32 #0x50000100,R10` | [code] address load only |
| `0x80082A84` | `9F8B50000100` | `LDI:32 #0x50000100,R11` | [code] address load only |
| `0x80082DBE` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80082EC8` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80082F8A` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80083006` | `9F8B50000100` | `LDI:32 #0x50000100,R11` | [code] address load only |
| `0x80083364` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800833B6` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800833E6` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800834BE` | `9F8450000100` | `LDI:32 #0x50000100,R4` | [code] address load only |
| `0x800834FE` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80083526` | `9F8050000107` | `LDI:32 #0x50000107,R0` | [code] address load only |
| `0x800835A2` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80084494` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800844CA` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800844F6` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80084522` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80084536` | `9F8850000100` | `LDI:32 #0x50000100,R8` | [code] address load only |
| `0x80084AC4` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x800875F8` | `9F8C50000004` | `LDI:32 #0x50000004,R12` | [code] address load only |
| `0x80087778` | `9F8450000000` | `LDI:32 #0x50000000,R4` | [code] address load only |
| `0x8008783C` | `9F8850000100` | `LDI:32 #0x50000100,R8` | [code] address load only |
| `0x80087D7E` | `9F8050000100` | `LDI:32 #0x50000100,R0` | [code] address load only |
| `0x80087DA4` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80087DB8` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80087DCC` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |
| `0x80087DDE` | `9F805000010C` | `LDI:32 #0x5000010C,R0` | [code] address load only |

[code] The complete set of distinct `0x5000xxxx` immediates/annotations anywhere in the file is: `0x50000000`, `0x50000004`, `0x50000100`, `0x50000107`, `0x5000010C`. [code] No static reference to `0x50000118`, `0x50000119`, `0x50000102`, `0x50000219`, `0x50000200` or any other `0x500002xx` byte exists (**no static reference found (computed call not excluded)**).

### (a2) All 56 resolved accesses to the port block [code]

`R/W`: `RMW` = reads the byte and writes it back (bit op / `EORB`); `read` = read only (bit test sets N/Z); `write` = store. Bit effects use [emulator] FR semantics (§e). Derivation column shows literal vs. base+offset.

| run addr | bytes | mnemonic + operands | R/W | byte | bits affected | derivation | chain |
|---|---|---|---|---|---|---|---|
| `0x800813F2` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 (bit 7) | [code] base `0x50000100`+0x0C | [code] T1 |
| `0x80081404` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081418` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081420` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081432` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x800814AA` | `8179` | `BANDH #0x7,@R9` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x800814B6` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] T1 |
| `0x8008154C` | `8179` | `BANDH #0x7,@R9` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081554` | `8179` | `BANDH #0x7,@R9` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081604` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] T1 |
| `0x8008162E` | `8179` | `BANDH #0x7,@R9` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x800817A8` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] T1 |
| `0x800817D0` | `8179` | `BANDH #0x7,@R9` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T1 |
| `0x80081984` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] T2 |
| `0x80081994` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] T2 |
| `0x8008287A` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 (bit 4) | [code] literal `0x5000010C` | [code] − |
| `0x80082916` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] base+0x0C | [code] T3 |
| `0x80082958` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10 (bit 4), N/Z | [code] base+0x07 | [code] T3 |
| `0x80082984` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x800829CE` | `891A` | `BTSTH #0x1,@R10` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x80082A8E` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x80082B48` | `81E0` | `BANDH #0xE,@R0` | RMW | `0x5000010C` | [code] clear 0x10 | [code] base+0x0C | [code] T3 |
| `0x80082BA8` | `891B` | `BTSTH #0x1,@R11` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x80082DC4` | `81E0` | `BANDH #0xE,@R0` | RMW | `0x5000010C` | [code] clear 0x10 | [code] literal `0x5000010C` | [code] T3 |
| `0x80082ECE` | `81E0` | `BANDH #0xE,@R0` | RMW | `0x5000010C` | [code] clear 0x10 | [code] literal `0x5000010C` | [code] T3 |
| `0x80082F90` | `81E0` | `BANDH #0xE,@R0` | RMW | `0x5000010C` | [code] clear 0x10 | [code] literal `0x5000010C` | [code] T3 |
| `0x80083010` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x80083072` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] T3 |
| `0x80083090` | `911B` | `BORH #0x1,@R11` | RMW | `0x5000010C` | [code] set 0x10 | [code] base+0x0C | [code] T3 |
| `0x8008336A` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] literal `0x5000010C` | [code] − |
| `0x800833BC` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] literal `0x5000010C` | [code] − |
| `0x800833EC` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] literal `0x5000010C` | [code] − |
| `0x800834C8` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] base+0x07 | [code] − |
| `0x800834DC` | `9114` | `BORH #0x1,@R4` | RMW | `0x5000010C` | [code] set 0x10 | [code] base+0x0C | [code] − |
| `0x80083504` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] literal `0x5000010C` | [code] − |
| `0x8008352C` | `8910` | `BTSTH #0x1,@R0` | read | `0x50000107` | [code] test 0x10, N/Z | [code] literal `0x50000107` | [code] − |
| `0x800835A8` | `9110` | `BORH #0x1,@R0` | RMW | `0x5000010C` | [code] set 0x10 | [code] literal `0x5000010C` | [code] − |
| `0x8008449A` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] literal `0x5000010C` | [code] − |
| `0x800844D0` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] literal `0x5000010C` | [code] − |
| `0x800844FC` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] literal `0x5000010C` | [code] − |
| `0x80084528` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] literal `0x5000010C` | [code] − |
| `0x8008455E` | `8170` | `BANDH #0x7,@R0` | RMW | `0x5000010C` | [code] clear 0x80 | [code] base+0x0C | [code] − |
| `0x8008458A` | `9188` | `BORH #0x8,@R8` | RMW | `0x5000010C` | [code] set 0x80 | [code] base+0x0C | [code] − |
| `0x80084ACA` | `9180` | `BORH #0x8,@R0` | RMW | `0x5000010C` | [code] set 0x80 | [code] literal `0x5000010C` | [code] − |
| `0x800875FE` | `05C0` | `LDUH @R12,R0` | read | `0x50000004` | [code] 16-bit read, bytes `0x04`-`0x05` | [code] literal `0x50000004` | [code] − |
| `0x80087786` | `0540` | `LDUH @R4,R0` | read | `0x50000004` | [code] 16-bit read, bytes `0x04`-`0x05` | [code] `0x50000000`+4 | [code] − |
| `0x80087792` | `1540` | `STH R0,@R4` | write | `0x50000004` | [code] 16-bit write, bytes `0x04`-`0x05` | [code] `0x50000000`+4 | [code] − |
| `0x80087798` | `0540` | `LDUH @R4,R0` | read | `0x50000004` | [code] 16-bit read, bytes `0x04`-`0x05` | [code] `0x50000000`+4 | [code] − |
| `0x800877A4` | `1540` | `STH R0,@R4` | write | `0x50000004` | [code] 16-bit write, bytes `0x04`-`0x05` | [code] `0x50000000`+4 | [code] − |
| `0x80087852` | `9088` | `BORL #0x8,@R8` | RMW | `0x50000106` | [code] set 0x08 (bit 3) | [code] base+0x06 | [code] − |
| `0x80087860` | `8078` | `BANDL #0x7,@R8` | RMW | `0x50000106` | [code] clear 0x08 | [code] base+0x06 | [code] − |
| `0x80087D86` | `9E10` | `EORB R1,@R0` | RMW | `0x50000100` | [code] XOR with `0x01` (`0x80087D84`), toggles bit 0 | [code] literal `0x50000100` | [code] − |
| `0x80087DAC` | `1601` | `STB R1,@R0` | write | `0x5000010C` | [code] whole byte = `0x00` | [code] literal `0x5000010C` | [code] − |
| `0x80087DC0` | `1601` | `STB R1,@R0` | write | `0x5000010C` | [code] whole byte = `0x40` | [code] literal `0x5000010C` | [code] − |
| `0x80087DD4` | `1601` | `STB R1,@R0` | write | `0x5000010C` | [code] whole byte = `0x00` | [code] literal `0x5000010C` | [code] − |
| `0x80087DE6` | `1601` | `STB R1,@R0` | write | `0x5000010C` | [code] whole byte = `0x80` | [code] literal `0x5000010C` | [code] − |

[code] Distribution: `0x5000010C` 39 sites (bit 7 = 0x80 set/clear on 22, bit 4 = 0x10 set/clear on 13, whole-byte `STB` 4), `0x50000107` 9 read sites (bit 4 = 0x10), `0x50000106` 2 sites (bit 3), `0x50000100` 1 site (bit 0), `0x50000004` 5 halfword sites. [code] 46 of the 56 are bit operations; 21 of the 56 also carry an [emulator] `; 0x5000xxxx` annotation (`0x8008287A`, `0x80082DC4`, `0x80082ECE`, `0x80082F90`, `0x8008336A`, `0x800833BC`, `0x800833EC`, `0x80083504`, `0x8008352C`, `0x800835A8`, `0x8008449A`, `0x800844D0`, `0x800844FC`, `0x80084528`, `0x80084ACA`, `0x800875FE`, `0x80087D86`, `0x80087DAC`, `0x80087DC0`, `0x80087DD4`, `0x80087DE6`).

[code] Halfword/word reads: the only 16-bit accesses in the whole port range are the 3 `LDUH` and 2 `STH` at `0x50000004` (bytes `0x50000004`-`0x50000005`); no `LD` (word) or `LDUH`/`STH` access resolves into the `0x50000100` value block or `0x50000200` config block, so no halfword/word read covers `0x50000118`/`0x50000119`/`0x50000102` (**no static reference found (computed call not excluded)**). [code] The `LDUH`/`STH` at `0x50000004` are outside both blocks ([emulator] `ExpeedPinIoListener` handles only `0x50000100`/`0x50000200` page addresses). [code] `0x50000004` is not one of the requested port bytes and no interpretation of it is claimed here.

### (a3) The other 46 bit operations (to prove none hide a port-`0x119`/`0x102` access) [code]

[code] 92 bit ops total; 46 target port-block bytes (§a2), 46 do not. Of those 46, 35 carry [emulator] annotations into the peripheral/RAM area (`0x000000B0`, `0x00000040`, `0x00000041`, `0x00000042`, `0x0000001A`, `0x802000C0`; e.g. `0x80082310 BANDH #0xE,@R0` → `0x802000C0`), and 11 have no annotation (listed as [unknown], computed call not excluded). [code] The 11 unannotated ones: `0x80082E38 BTSTL #0x4,@R0`, `0x800832A4 BTSTH #0x8,@R0`, `0x800832B6 BANDH #0x7,@R0`, `0x800832FE BTSTH #0x8,@R0`, `0x80083316 BORH #0x8,@R0`, `0x8008332A BORH #0x4,@R0`, `0x8008346E BTSTL #0x8,@R0`, `0x8008347E BORH #0x8,@R4`, `0x8008814C BORL #0x2,@R8`, `0x8008818A BANDL #0xD,@R8`, `0x80088B94 BORL #0x8,@R0`. [code] Of these, dataflow resolved `0x8008818A` to `0x80200554`; the others remained unresolved by constant propagation, and none has an [emulator] annotation into `0x5000xxxx` (**no static reference found (computed call not excluded)**).

[code] Specifically the two `BTSTL` (low-nibble) instructions are proven NOT to be `0x50000119` bit 2:
- `0x80082E38  8840  BTSTL #0x4,@R0` — [code] `0x80082C64 9B08 00B0 LDI:20 #0x000B0,R8` (function entry `0x80082C5E`), only uses of R8 afterwards are `0x80082E1A LDUH @(R13,R8),R1` and `0x80082E34 MOV R8,R0`; `0x80082E36 ADD #0x2,R0` → R0 = `0x000000B2`; [emulator] annotation at `0x80082E54 BANDL #0xD,@R8 ; 0x000000B0` corroborates R8 = `0xB0` in that function. [emulator] `BTSTL #0x4` tests mask `0x04` = low-nibble bit 2 of byte at `0xB2`.
- `0x8008346E  8880  BTSTL #0x8,@R0` — [code] `0x80083466 LDI:20 #0x000B0,R4`; `0x8008346A MOV R4,R0`; `0x8008346C ADD #0x2,R0` → `0x000000B2`; [emulator] `BTSTL #0x8` tests mask `0x08` = low-nibble bit 3 of `0xB2`.

### (a4) Direct answers [code]

- [code] **Does ramcode ever read bit 2 of `0x50000119`?** No static reference found (computed call not excluded). No literal, no base+offset (base `0x50000100`+0x19 or otherwise), no half/word read resolves to `0x50000119`; the only `BTSTL` instructions target `0x000000B2` (§a3). [unknown] What bit 2 of that byte is connected to is not settled by this file.
- [code] **Does ramcode ever write direction registers (`0x50000200` block, incl. `0x50000219`)?** No static reference found (computed call not excluded). [code] Cross-check: `resident.asm` does write them (`0x000E0238 LDI:32 #0x50000219,R0`; `0x000E0240 STB R1,@R0`; `0x000E088A LDI:32 #0x50000200,R0`; `0x000E0892 STB R1,@R0`, and `0x50000202` … `0x5000020C`), so the direction/config block belongs to agent A's scope, not ramcode. [emulator] `ExpeedPinIoListener.PORT_CONFIG_ADDRESS = 0x5000_0200` and `FrIoPort.setFunctionRegister` treats bit=1 as output, 0 as input (§e).
- [code] **Does ramcode ever touch bit 7 of `0x50000102`?** No static reference found (computed call not excluded). [code] Cross-check: `resident.asm` writes `0x50000102` at `0x000E027E STB R0,@R1` (copy of `0x50000119`) and at `0x000E08BA`; main disassembly writes `0x00` to it at `0x00040630 STB R1,@R0` with `0x0004062E LDI:8 #0x00,R1` and `0x00040638 LDI:8 #0xFC,R1` → `0x50000202`. [code] No ramcode instruction reads or writes that byte.

## (b) Port bytes used by each of the three tasks

Task entries are `[doc claim]` from `docs/RESIDENT-CODE.md` (kernel tables `0x80080000`, not in this file); the code at each entry is read here [code].

### T1 — card/flash entry `0x800813D0` [code]

- [code] Only port byte reached by explicit static control flow from `0x800813D0` is `0x5000010C` bit 7 (`0x80`), via `BORH #0x8` / `BANDH #0x7` at the 13 T1 sites in §a2. [code] No port input bit is read anywhere in T1's static call graph.
- [code] Behaviour that depends on those bits: the entry's terminal loops output alternating set/clear of bit 7 with `INT #0x40` service `0xAB` ([emulator] `sys_dly_tsk`), delay `0x1F4` at `0x800813F4`/`0x80081406` and `0x7D0` at `0x80081422`/`0x80081434`; the choice is `0x800813E8 CMP #0x1,R4` + `0x800813EA BEQ 0x80081414` (R4 = return of `CALL 0x8008146A`). [code] In the card body `0x8008146A`, bit 7 is cleared on mount/retry failure paths (`0x800814AA`, `0x8008154C`, `0x80081554`, `0x8008162E`, `0x800817D0`) and set on progress paths (`0x800814B6`, `0x80081604`, `0x800817A8`). [code] No code here tests the value read back from `0x5000010C` (all bit ops on it are RMW writes, not tests).
- [doc claim] `docs/RESIDENT-CODE.md`: "LED (bit 7 of `0x5000010C`): … slow blink (delay argument 2000) means success and a fast one (500) failure" and "Which physical lamp this is: [unknown]". [code] Note the terminal 500/2000 loops are in this T1 entry (`0x800813EE` / `0x8008141C`), not in T2.

### T2 — LED blink `0x80081968` [code]

- [code] Port byte: `0x5000010C` bit 7 only. [code] Output: `0x80081980 MOV R5,R0` (`R5 = 0x50000100` at `0x8008196C`), `0x80081982 ADD #0xC,R0`, `0x80081984 BORH #0x8,@R0` (set 0x80), `sys_dly_tsk(0x64)` at `0x8008198C`, then `0x80081994 BANDH #0x7,@R0` (clear 0x80) and `sys_dly_tsk(0x64)` at `0x8008199C`; loop count from `0x80081974 LD @0x80200038` with `0x800819AA BGT 0x80081980`, then `sys_dly_tsk(0x3E8)` at `0x800819B4` and `0x800819B8 BRA 0x80081974` (infinite). [code] The word at `0x80200038` (blink count) is written by flash routines at `0x8008164C`, `0x80081684`, `0x8008169E`, `0x800816BC`, `0x800816EE`, `0x800817E8`, `0x80081814`; T2 only reads it. [code] T2 is started by `sys_sta_tsk(R4=2)` calls at `0x80081656` (after `0x8008164C ST R0,@R8` with `0x06`) and `0x800817F2` (after `0x800817E8` with `0x03`) [emulator] service `0xE9` = `sys_sta_tsk`.
- [code] No bit of any port is read by T2; its behaviour depends on the RAM word `0x80200038` and on delays.

### T3 — serial `0x80082898` [code]

- [code] Port bytes reached from `0x80082898`: `0x5000010C` bit 4 (`0x10`) — set by `BORH #0x1` at `0x80082916`, `0x80083090`; cleared by `BANDH #0xE` at `0x80082B48`, `0x80082DC4`, `0x80082ECE`, `0x80082F90` — and `0x50000107` bit 4 (`0x10`) read by `BTSTH #0x1` at `0x80082958`, `0x80082984`, `0x800829CE`, `0x80082A8E`, `0x80082BA8`, `0x80083010`, `0x80083072`.
- [code] Branch behaviour after the `0x50000107` bit-4 test (only what the code shows): `0x80082958 BTSTH` → `0x8008295A BEQ 0x8008299C`; not-taken path writes `0x03` to `0x8020030C` (`0x8008295E`-`0x80082966`) and `BORL #0x3,@R0` at `0x8008296C` ([emulator] annotation `0x00000042`). [code] `0x800829CE BTSTH` → `0x800829D0 BEQ 0x800829DE`; not-taken path does `INT #0x40` with `R12=0xD0` ([emulator] `sys_set_flg(R4=1,R5=1)`). [code] `0x80083072 BTSTH` → `0x80083074 BEQ 0x80083082` with the same `sys_set_flg(1,1)` on the not-taken path (`0x80083076` sets `R4=1`, `0x80083078` sets `R5=1`, `0x8008307A` sets `R12=0xD0`, `0x8008307E INT #0x40`). [code] `0x80082A8E BTSTH` → `0x80082A90 BEQ 0x80082ABC`, not-taken path writes `0x02` to `0x8020030C`. [code] `0x80083010 BTSTH` → `0x80083012 BEQ 0x80083032`, not-taken path writes `0x03` to `0x8020030C`. [code] `0x80082BA8 BTSTH` → `0x80082BAA BEQ 0x80082BB6`, not-taken path `0x80082BAC LDI:8 #0x0B,R0` + `0x80082BB4 STH R0,@0x0000010E`.
- [code] The `−` rows in §a2 (e.g. `0x800834C8 BTSTH #0x1,@R0` → `0x800834CA BEQ 0x800834DA`, whose target `0x800834DA ADD #0xC,R4` leads to `0x800834DC BORH #0x1,@R4`, while the not-taken path does `sys_set_flg(1,1)` at `0x800834D4`; and `0x8008352C BTSTH #0x1,@R0` → `0x8008352E BEQ 0x8008353E`) are not reached from the three task entries by explicit static control flow (computed call not excluded); agent B/A cover their files.

### "bit 7 of `0x50000102`" output consumer [code]

- [code] In ramcode: **no static reference found (computed call not excluded)** — no instruction reads, tests, sets or clears `0x50000102` or its bit 7; the 39 `0x5000010C` sites in §a2 are all at offset `0x0C`, not `0x02`. [code] The closest ramcode outputs are bit 7 of `0x5000010C` (LED, [doc claim]) and bit 4 of `0x5000010C` (serial handshake, [doc claim]); no ramcode code is statically shown to consume `0x50000102` bit 7. [unknown] What that bit is connected to, and whether any hardware/consumer exists, is not settled by ramcode.asm.

## (c) Consumer of bit 2 of `0x50000119` in ramcode: [unknown]

- [code] **No static reference found (computed call not excluded)** — no literal `0x50000119`, no `0x50000100`+`0x19` base+offset access, no `BTSTL #0x4` on any `0x5000xxxx` address (both `BTSTL` target `0x000000B2`, §a3), no `LDUB/LDUH/LD` resolved into that byte.
- [code] Trace of the card task's flash-or-jump decision, showing the actual inputs (all are return values / a flash word, not port input): `0x800813E6 CALL 0x8008146A`; `0x8008148E CALL @R12 (0x80081E7C)`; `0x800814A2 CALL @R12 (0x80082026)` then `0x800814A4 CMP #0x0,R4` / `0x800814A6 BEQ 0x800814B2` (non-zero → `0x800814AC CALL 0x80081944`, return 0); `0x800814D0 CALL @R12 (0x8008B3AA)` → `0x800814D6 CMP #0x0,R0` / `0x800814D8 BEQ 0x80081552`; error value `0x80001006` compared at `0x8008151C CMP R1,R0` / `0x8008151E BNE 0x80081552`, with one retry through `0x800820A4`, `0x80082026`; then `0x8008155E CALL 0x80081862` (name search, pattern at `0x8008BCF4`) → `0x80081560 CMP #0x0,R4` / `0x80081562 BEQ 0x8008156A` (non-zero → `0x80081566 CALL 0x8008158A`, R830 flash); else `0x80081572 CALL 0x80081862` (pattern at `0x8008BCE4`) → `0x80081574 CMP #0x0,R4` / `0x80081576 BEQ 0x8008157E` (non-zero → `0x8008157A CALL 0x8008173C`, L830 flash); else `0x8008157E CALL 0x80081944`. [code] `0x80081944`: `0x80081948 LDI:20 #0xDFFFC,R0`, `0x8008194C LD @R0,R0`, `0x80081952 CMP2 #-0x1,R0`, `0x80081954 BNE 0x80081958`, `0x8008195E LD @(R14,-0x004),R4`, `0x80081960 CALL 0x8008192E` → `0x8008193A JMP @R4`. [code] `0x80081862` uses `CALL @R12 (0x80089198)`, `CALL @R12 (0x800893E4)`, `CALL @R12 (0x8008955C)` and `?`-wildcard/upper-case comparisons (`0x800818C8 CMP R1,R0` with `0x3F`), no port read.
- [code] Some accesses have addresses that are not statically resolvable (2,100 instructions use `@Rn`-style operands, 732 of them without an [emulator] annotation; 845 `@(Rn,Rm)` operands; computed `CALL @R0` at `0x800832CE` uses a pointer loaded from `[0x802000F8]+0x0C`). [code] This does not change the exhaustive static inventory of instructions in ramcode.asm, but a computed call can enter code outside the file (kernel `0x800800E0`-`0x800813D0`, resident, main), so absence of a consumer outside ramcode is not proven. [unknown]

## (d) Behaviour after the resident code stays: exact chain from `0x800813D0` [code]

- [code] `0x800813D0 ST R8,@-R15`; `0x800813D2 ST RP,@-R15`; `0x800813D4 ENTER #0x004`; `0x800813D6 LDI:32 #0x50000100,R8`; `0x800813DC LDI:32 #0x80082882,R12`; `0x800813E2 CALL @R12` (annotation `; 0x80082882`); `0x800813E4 CALL 0x80081442`; `0x800813E6 CALL 0x8008146A`; `0x800813E8 CMP #0x1,R4`; `0x800813EA BEQ 0x80081414`; `0x800813EC BRA 0x80081412`; then the two infinite blink loops `0x800813EE`-`0x80081412` (delay `0x1F4`) and `0x8008141C`-`0x80081440` (delay `0x7D0`), joined at `0x80081440 BRA 0x8008141C` / `0x80081412 BRA 0x800813EE`.
- [code] `0x80082882` sets `R4=3`, `R5=0`, `R12=0xE9`, `EXTSB R12`, `INT #0x40` at `0x8008288E`. [emulator] `0xffffffe9 = sys_sta_tsk(R4 tsk_id, R5 tsk_param)` → this starts task id 3.
- [code] `0x80081442` sets up `R5=1`, `R6=0x80`, `R7=2`, `R12=0xD2`, `EXTSB R12`, `INT #0x40` at `0x80081454` ([emulator] `0xffffffd2 = sys_wai_flg(R5 flag_id, R6 wai_pattern, R7 wai_flag_mode)`), stores `R13` at `0x80081458`, then `R4=1`, `CALL @R12 (0x800832D8)` at `0x80081462`. [code] `0x800832D8` uses `INT #0x40` with `0xCB` ([emulator] `sys_wai_sem`), `0xD0` ([emulator] `sys_set_flg`), `0xC9` ([emulator] `sys_sig_sem`), and its sibling `0x800832CE CALL @R0` is a computed call from `LD @(R13,R0),R0` where `R0` came from `0x802000F8` (computed call not excluded).
- [code] The `sys_wai_flg(1, 0x80, 2)` at `0x80081454` is released by `sys_set_flg(1, 0x80)` at `0x80083206 INT #0x40` (`0x800831FE LDI:8 #0x01,R4`, `0x80083200 LDI:8 #0x80,R5`, `0x80083202 LDI:8 #0xD0,R12`); that function `0x800831B0` is reached by `0x800828F0` (`0x80082908 LDI:32 #0x800831B0,R12`; `0x8008290E CALL @R12`), which is `CALL 0x800828F0` at `0x8008289C` in task 3 `0x80082898`. [emulator] Syscall numbers from `realos-systemcalls.properties`.
- [code] Then `0x8008146A` (card task body, decision chain in §c) and the terminal blink loops; T2 is started by `sys_sta_tsk(2)` inside the flash routines (§b). [doc claim] The three tasks and the `0xE254C`→`0x800813D0` copy (`0xA908` bytes) are from `docs/RESIDENT-CODE.md`; the copy itself is not in ramcode.asm.

## (e) Emulator evidence and limits

- [emulator] `tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/FrInstructionSet.java`: `BANDL #u,@Ri` (line 783) `byte &= (0xF0 + u)`; `BANDH` (794) `byte &= ((u<<4)+0x0F)`; `BTSTL` (857) `result = byte & u`, N=0, Z=(result==0); `BTSTH` (869) `result = byte & (u<<4)`, N=(result&0x80)>>>7, Z=(result==0); `BORL` (911) `byte |= u`; `BORH` (922) `byte |= (u<<4)`; `EORB` (1249-1252) `byte ^= Rj`, N/Z from result. [emulator] `InstructionFormat.C` is `[op | x | Ri]` (lines 376-384); `instructionMap[opcode]` returns the instruction (line 405).
- [emulator] Read-only `jshell --class-path tools/nikon-firmware-tools/Java/Emulator/batch_build/classes` run against `FrInstructionSet.instructionMap` decoded the exact opcodes present in ramcode.asm: `9180 BORH x=8 ri=0`, `8170 BANDH x=7 ri=0`, `8840 BTSTL x=4 ri=0`, `8880 BTSTL x=8 ri=0`, `8910 BTSTH x=1 ri=0`, `9110 BORH x=1 ri=0`, `81E0 BANDH x=14 ri=0`, `9088 BORL x=8 ri=8`, `8078 BANDL x=7 ri=8`, `9188 BORH x=8 ri=8`. [code] This corroborates the 92/92 byte-decode check in §0.
- [emulator] `ExpeedPinIoListener.java`: `PORT_VALUE_ADDRESS = 0x5000_0100`, `PORT_CONFIG_ADDRESS = 0x5000_0200`, `PORT_BASE_ADDRESS = 0x5000_0000`, `PORT_ADDRESS_MASK = 0xFFFF_FC00`, `/* D5100 specific */ NUM_PORT = 14`; `portNumber = address & 0xFF`, and value/config loads/stores are handled only when `portNumber < NUM_PORT`; 16-/32-bit loads/stores to the value/config pages explicitly `warn(... "is not implemented")`. [emulator] `FrIoPort.setFunctionRegister` sets bit=1 → output function, bit=0 → input function; `setupPorts()` wires only `Port7.pin6` and `PortB.pin3` as external interrupt triggers, all other pins get generic `FrIoPinInputFunction`/`FrIoPinOutputFunction` (no device attached). [emulator] Under that model, `0x50000119` (`portNumber=0x19=25`) and `0x50000219` are outside the 14 modelled ports, so the emulator has no I/O-port model for the byte in question; `0x5000010C`→port 12, `0x50000107`→port 7, `0x50000106`→port 6, `0x50000102`→port 2, `0x50000100`→port 0 are inside it. [emulator] This is a D5100-specific model, not camera evidence for the D3200.
- [emulator] `realos-systemcalls.properties`: `0xffffffe9 sys_sta_tsk`, `0xffffffd0 sys_set_flg`, `0xffffffd2 sys_wai_flg`, `0xffffffc9 sys_sig_sem`, `0xffffffcb sys_wai_sem`, `0xffffffab sys_dly_tsk`, `0xffffffd1 sys_clr_flg`, `0xffffffe7 sys_ter_tsk`.
- [emulator] **Limits**: the emulator here was used only to decode opcodes and to read its source/annotations; no kernel/REALOS execution was run (89 `INT #0x40` sites exist in ramcode.asm [code]), no DMA, no external interrupts, no real flash, no real SD/card, no serial peer, and no I/O-port-to-device wiring. [emulator] `ExpeedPinIoListener` implements only byte loads/stores on the two port pages and warns that 16-/32-bit port accesses are not implemented; generic memory has no port side effects. [unknown] Consequently the emulator cannot say what bit 2 of `0x50000119` is connected to, nor what bit 7 of `0x50000102` drives.

## (f) Explicit unknowns and what would settle them

| unknown | what would settle it |
|---|---|
| [unknown] What control/signal drives bit 2 of `0x50000119`; [camera] stock running camera reads `0xA4` there and movie record clears bit 7 ([doc claim] from `docs/RESIDENT-CODE.md`). | [camera] A clean USB memory read of `0x50000118`-`0x5000011B` while each control is held (full shutter, mode dial, lens release, combinations) and at power-on, after confirming the read command accepts I/O addresses; [code] a static scan of the kernel/vector/resident/main images for consumers of that bit. |
| [unknown] What consumes bit 7 of `0x50000102` (the resident's copy of bit 2). | [code] Exhaustive disassembly search of main + kernel + vectors for `0x50000102` reads/tests (main has only the `0x00040630` write in the checked disassembly [code]); [camera] a logic-analyser/board-level trace of port 2 pin 7; [emulator] an emulator build with a device model attached to that pin (none exists). |
| [unknown] Whether computed calls out of ramcode reach a consumer of `0x50000119`/`0x50000102`. | [code] Static analysis including the kernel image `0x800800E0`-`0x800813D0`, `0x80080000` tables and TBR vectors; [emulator] a full run with REALOS kernel, SD host and flash stubs resolving `0x800832CE CALL @R0` and the `INT #0x40` services. |
| [unknown] Physical lamp / wire for `0x5000010C` bit 7 and the meaning of `0x5000010C` bit 4 + `0x50000107` bit 4 handshake. | [camera] Observe the lamp during the T1/T2 blink loops; [emulator]/[code] a port-to-peripheral wiring map for the D3200 (the available `ExpeedPinIoListener` is D5100-specific [emulator]). |
| [unknown] Whether the card task's flash-vs-jump decision has any port-dependent input via a path not statically reachable. | [emulator] Run the three tasks with stubbed `sys_*` services, SD host and FAT image and log every port read; [code] resolve all `CALL @R0` computed targets from the `0x802000F8` table. |
| [unknown] What `0x50000004`-`0x50000005` (the only halfword port-range accesses) are. | [code]/[emulator] Identify the `0x50000000` page in the FR peripheral map; [emulator] `ExpeedPinIoListener` does not handle that page. |

---

## Summary (key proven facts and key unknowns)

[code] ramcode.asm (`0x800813D0`-`0x8008BCD7`, 17,733 instructions) contains 56 distinct port-block accesses: 39 at `0x5000010C` (bit 7 `0x80` set/clear, bit 4 `0x10` set/clear, four whole-byte `STB`), 9 read-only `BTSTH #0x1` at `0x50000107` (bit 4), 2 at `0x50000106` (bit 3), 1 `EORB` at `0x50000100` (bit 0), 5 halfword `LDUH`/`STH` at `0x50000004`. [code] Only five distinct `0x5000xxxx` literals appear: `0x50000000`, `0x50000004`, `0x50000100`, `0x50000107`, `0x5000010C`; the rest are `0x50000100`+`0x06/0x07/0x0C` base+offset. [emulator] FR `InstructionFormat.C` byte decode verifies all 92 bit ops; `FrInstructionSet.java` fixes nibble/bit semantics. [code] No static reference to `0x50000119`, `0x50000118`, `0x50000102`, `0x50000219`, `0x50000200` or any `0x500002xx` byte; no halfword/word read covers them; no direction-register write; no bit-7-of-`0x50000102` consumer — **no static reference found (computed call not excluded)**. [code] The only `BTSTL` instructions test `0x000000B2` (`0x80082E38`, `0x8008346E`), not `0x50000119`. [code] T1's flash-vs-jump chain (`0x800814A6`, `0x80081562`, `0x80081576`, `0x80081952`) uses return values and `[0xDFFFC]`, not a port input. [code] T2 outputs bit 7 of `0x5000010C` with delays; T3 uses `0x50000107` bit 4 as input and `0x5000010C` bit 4 as output. [emulator] `ExpeedPinIoListener` is D5100-specific with 14 ports, so `0x50000119` is unmodelled; no kernel, DMA, interrupts, flash, SD or real I/O ports were emulated. [unknown] What bit 2 is connected to, what consumes `0x50000102` bit 7, and whether computed calls reach such a consumer remain unsettled; [camera] a clean button-watch read plus [code] static analysis of kernel/main/vectors and [emulator] a full kernel run would settle them.

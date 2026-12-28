# 2 — Resident port access: `0x50000119` bit 2 (agent B)

**Question.** What is input port `0x50000119` bit 2 connected to? This file is the
**resident.asm** part of a 4-agent study. It proves only what the resident loader
image does with that bit and with the byte it copies to. The hardware identity of
the bit is `[unknown]`.

**Scope and limits [code].** Primary source:
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\resident.asm`
(header: `; NikonEmulator vdev`, `; Input: resident.bin`, `Disassembly of
0x000E0000-0x000FFFFF (file 0x00000000) as CODE:16`, 61,912 lines, 60,684
instruction lines, contiguous 2/4/6-byte instructions from `0xE0000` to
`0xFFFFE`). Cross-checks into
`%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm` and
`...\res\ramcode.asm` only in §(e). Read-only: no USB, SD card, builds, flash,
commit/push, no existing file modified; this file is the only file created.

**Tags.** `[code]` = read from disassembly bytes/mnemonics or from emulator Java
source as a code fact; `[emulator]` = NikonEmulator Java classes or a run of its
instruction simulation; `[camera]` = observation reported from the camera;
`[doc claim]` = claim from `docs/RESIDENT-CODE.md` (or another doc) not proved
here; `[unknown]` = not settled, always with what would settle it. No answer below
is an inferred cause or a prediction. "Computed calls are not proof of absence"
is observed throughout: a `CALL @Rn` / `JMP @Rn`, a base+offset address or a
hardware vector fetch is not excluded by a missing static constant.

**Method [code].** I parsed every instruction line (address, bytes, mnemonic,
operands, optional `; 0x...` effective-address annotation). Two scans were used:
(1) a literal/annotation scan for every `LDI:32 #0x50000[123]xx` and every port
annotation; (2) a constant-propagation worklist over the instruction CFG
(branch/call/return successors, `LDI`, `MOV`, `ADD`, `AND`, `OR`, `LSL`,
`EXTSB/H`, destination invalidation, R0–R7 invalidated after `CALL`/`INT`),
seeded at every `LDI:32` with an immediate in `0x50000100`-`0x5000031F` (98
sites), plus at call/branch targets and addresses after `RET`. This resolves
base+offset forms such as `MOV R8,R0` / `ADD #0xC,R0` / `BORH #0x8,@R0`.
Result: **117 port-block accesses**, 87 with a literal annotation and 30 resolved
only by register tracking. No `LD`/`LDUH`/`ST`/`STH` (halfword/word) access with
an effective address in `0x50000100`-`0x5000011F`, `0x50000200`-`0x5000021F`
(or `0x50000300`-`0x5000031F`) was found; no line anywhere in the file contains
a wide-access mnemonic together with a `0x500001xx`/`0x500002xx`/`0x500003xx`
literal or annotation. 45 of the 117 are bit operations on `0x500001xx`.
Scope caveat: register tracking assumes the FR ABI convention that R8–R15 are
preserved across calls; it is a static analysis, not a CPU run.

---

## (a) Verbatim `0xE0260`–`0xE02B0` and full interpretation

`[code]` Verbatim lines from `resident.asm` (`0xE02B0` itself is not an
instruction boundary: it is the last two bytes of the `LDI:32` at `0xE02AC`):

```
000E0260  9F80 5000 0302 LDI:32  #0x50000302,R0
000E0266  C031           LDI:8   #0x03,R1
000E0268  1601           STB     R1,@R0          ; 0x50000302
000E026A  9F81 5000 0119 LDI:32  #0x50000119,R1
000E0270  0610           LDUB    @R1,R0          ; 0x50000119
000E0272  C041           LDI:8   #0x04,R1
000E0274  8210           AND     R1,R0
000E0276  B450           LSL     #5,R0
000E0278  9F81 5000 0102 LDI:32  #0x50000102,R1
000E027E  1610           STB     R0,@R1          ; 0x50000102
000E0280  9F81 5000 0119 LDI:32  #0x50000119,R1
000E0286  0610           LDUB    @R1,R0          ; 0x50000119
000E0288  C041           LDI:8   #0x04,R1
000E028A  8210           AND     R1,R0
000E028C  E209           BEQ     0x000E02A0
000E028E  9BD0 FFFC      LDI:20  #0xDFFFC,R0
000E0292  0401           LD      @R0,R1          ; 0x000DFFFC
000E0294  9F80 FFFF FFFF LDI:32  #0xFFFFFFFF,R0
000E029A  AA01           CMP     R0,R1
000E029C  E201           BEQ     0x000E02A0
000E029E  9701           JMP     @R1
000E02A0  9F80 4007 0040 LDI:32  #0x40070040,R0
000E02A6  9B01 8000      LDI:20  #0x08000,R1
000E02AA  1501           STH     R1,@R0          ; 0x40070040
000E02AC  9F80 4017 0040 LDI:32  #0x40170040,R0
```

`[code]` Interpretation, instruction by instruction:

| addr | bytes | instruction | register/flag result |
|---|---|---|---|
| `0xE0260` | `9F80 5000 0302` | `LDI:32 #0x50000302,R0` | R0 = `0x50000302` |
| `0xE0266` | `C031` | `LDI:8 #0x03,R1` | R1 = `0x03` |
| `0xE0268` | `1601` | `STB R1,@R0 ; 0x50000302` | byte `0x50000302` = `0x03` |
| `0xE026A` | `9F81 5000 0119` | `LDI:32 #0x50000119,R1` | R1 = `0x50000119` |
| `0xE0270` | `0610` | `LDUB @R1,R0 ; 0x50000119` | R0 = byte at `0x50000119` (zero-extended) |
| `0xE0272` | `C041` | `LDI:8 #0x04,R1` | R1 = `0x04` (the bit-2 mask) |
| `0xE0274` | `8210` | `AND R1,R0` | R0 = `byte & 0x04` = `0x04` or `0x00`; Z set iff zero |
| `0xE0276` | `B450` | `LSL #5,R0` | R0 = `0x80` (bit 7) if bit 2 set, else `0x00` |
| `0xE0278` | `9F81 5000 0102` | `LDI:32 #0x50000102,R1` | R1 = `0x50000102` |
| `0xE027E` | `1610` | `STB R0,@R1 ; 0x50000102` | **writes the whole byte** `0x50000102` = `0x80` or `0x00` |
| `0xE0280` | `9F81 5000 0119` | `LDI:32 #0x50000119,R1` | R1 = `0x50000119` again |
| `0xE0286` | `0610` | `LDUB @R1,R0 ; 0x50000119` | second read of the same byte |
| `0xE0288` | `C041` | `LDI:8 #0x04,R1` | R1 = `0x04` |
| `0xE028A` | `8210` | `AND R1,R0` | Z = 1 iff bit 2 clear |
| `0xE028C` | `E209` | `BEQ 0x000E02A0` | bit 2 = 0 → stay in resident |
| `0xE028E` | `9BD0 FFFC` | `LDI:20 #0xDFFFC,R0` | R0 = `0x000DFFFC` |
| `0xE0292` | `0401` | `LD @R0,R1 ; 0x000DFFFC` | R1 = word at `0xDFFFC` |
| `0xE0294` | `9F80 FFFF FFFF` | `LDI:32 #0xFFFFFFFF,R0` | R0 = `0xFFFFFFFF` |
| `0xE029A` | `AA01` | `CMP R0,R1` | Z = 1 iff `[0xDFFFC] == 0xFFFFFFFF` |
| `0xE029C` | `E201` | `BEQ 0x000E02A0` | blank vector → stay in resident |
| `0xE029E` | `9701` | `JMP @R1` | otherwise jump to `[0xDFFFC]` |
| `0xE02A0` | `9F80 4007 0040` | `LDI:32 #0x40070040,R0` | resident setup continues |
| `0xE02A6`–`0xE02AE` | … | `LDI:20 #0x08000,R1`; `STH R1,@R0 ; 0x40070040`; `LDI:32 #0x40170040,R0` | chip-setup writes, unrelated to ports |

`[code]` **Which bit is copied where, proved:** the only mask applied to the read
byte is `0x04` (`AND R1,R0`); `0x04 << 5 = 0x80`, i.e. bit 2 of `0x50000119` is
moved to bit 7 of the value stored by `STB` into `0x50000102`. `STB` stores a
whole byte, so the other seven bits of `0x50000102` are written to 0 as well.
That is a code fact about the two memory addresses; it is **not** a statement
about a physical pin.

`[code]` **Correction to the task's instruction list:** `BTSTL`, `BTSTH`, `BORH`
and `BANDH` do **not** appear in the copy block or anywhere in the reset path
`0xE0260`-`0xE029E`. The copy block uses `LDI:32`, `LDUB`, `LDI:8`, `AND`, `LSL`,
`STB`. Those bit-operation mnemonics do occur elsewhere in resident.asm on the
port block (init/LED/serial, see §(b)/(c)); they are part of the resident port
repertoire, not of the bit-2 read/copy.

`[emulator]` Instruction semantics, from
`tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/FrInstructionSet.java`
and `FrStatement.java`:
- `FrStatement.java:91-95` Format C: `imm = 0xF & (data[0] >> 4)`,
  `ri_rs_fs = 0xF & data[0]`, so `0x9110` = `imm=1`, `Ri=R0` and `0x9180` = `imm=8`, `Ri=R0`.
- `FrInstructionSet.java:779-798`: `BANDL #u4,@Ri` → `byte &= 0xF0+u4`;
  `BANDH #u4,@Ri` → `byte &= (u4<<4)+0x0F`.
- `:852-875`: `BTSTL #u4,@Ri` → `result = byte & u4`, `N=0`, `Z=(result==0)`;
  `BTSTH #u4,@Ri` → `result = byte & (u4<<4)`, `N` from bit 7, `Z=(result==0)`.
  This confirms the user's statement that `BTSTL` tests the **low nibble** with
  the `u4` mask.
- `:906-927`: `BORL #u4,@Ri` → `byte |= u4`; `BORH #u4,@Ri` → `byte |= u4<<4`.
- `:1177-1187`: `BEORL #u4,@Ri` → `byte ^= u4`.
- `:800-811` (`AND Rj,Ri`: `Z=(result==0)`), `:1634-1646` (`LSL #d,Ri`),
  `:1777-1790` (`BEQ` uses `Z`), `:1469-1480` (`CMP` sets `Z`),
  `:979-986` (`JMP @Ri`: `pc = Ri`).
- `ldubSimulationCode` / `stbSimulationCode` referenced at `:501-506` and
  `:639-644` implement the 8-bit load/store.

`[emulator]` **Run.** A `jshell` harness on the compiled classes in
`tools/nikon-firmware-tools/Java/Emulator/batch_build/classes` loaded the exact
`0xE026A`-`0xE029E` words from `resident.asm` into a `FastMemory` (big-endian),
mapped `0xD0000`, `0xE0000`, `0x50000000`, and stepped each
`FrStatement` (`getNextStatement` → `fillInstruction` → `decodeOperands` →
`getInstruction().getSimulationCode().simulate`), advancing by
`st.getNumBytes()` (2/4/6). Trace results:

| input `0x50000119` | `[0xDFFFC]` | `0x50000102` after `STB` | Z after `AND`/`CMP` | final PC |
|---|---|---|---|---|
| `0xA4` (bit 2 = 1) | `0xFFFFFFFF` | `0x80` | `AND` Z=0; `CMP` Z=1 | `0xE02A0` |
| `0xA0` (bit 2 = 0) | `0xFFFFFFFF` | `0x00` | `AND` Z=1 → `BEQ 0xE02A0` | `0xE02A0` |
| `0xA4` (bit 2 = 1) | `0x00040000` | `0x80` | `CMP` Z=0 | `0x040000` (`JMP @R1`) |

At `0xE0274` the trace gives `R0=0x00000004`, at `0xE0276` `R0=0x00000080`, at
`0xE027E` `0x50000102=0x80`. This is an emulator proof of the bit move and of
the three branch outcomes, **not** of any hardware connection.

`[code]` The word at `0xFFFFC` in the same image is `00 0E 00 00`, i.e. big-endian
`0x000E0000` (`resident.asm` lines 61909-61910). That the FR CPU takes its reset
vector from `0xFFFFC` is architecture knowledge, `[doc claim]` per
`docs/RESIDENT-CODE.md`.

---

## (b) Every access to the port bytes in `resident.asm`

### b.1 Literal/annotated accesses `[code]`

All 87 instructions with a `; 0x500001xx`, `; 0x500002xx` or `; 0x500003xx`
effective-address annotation produced by the disassembler. `EA` is that
annotation; `line` is the 1-based line in `resident.asm`. `W (byte)` is a whole
byte store; `RMW` is read-modify-write; `R` is a read/test. The `0x500003xx`
block is included for completeness; its role is `[unknown]`.

| address | line | bytes | instruction | EA | R/W | what it does |
|---|---|---|---|---|---|---|
| `0E0240` | 172 | `1601` | `STB R1,@R0` | 0x50000219 | W (byte) | write whole byte = 0xF8 (from LDI at 0E023E) |
| `0E024A` | 175 | `1601` | `STB R1,@R0` | 0x50000319 | W (byte) | write whole byte = 0x00 (from LDI at 0E0248) |
| `0E0254` | 178 | `1601` | `STB R1,@R0` | 0x50000102 | W (byte) | write whole byte = 0x00 (from LDI at 0E0252) |
| `0E025E` | 181 | `1601` | `STB R1,@R0` | 0x50000202 | W (byte) | write whole byte = 0xC0 (from LDI at 0E025C) |
| `0E0268` | 184 | `1601` | `STB R1,@R0` | 0x50000302 | W (byte) | write whole byte = 0x03 (from LDI at 0E0266) |
| `0E0270` | 186 | `0610` | `LDUB @R1,R0` | 0x50000119 | R (byte) | read byte into R0 |
| `0E027E` | 191 | `1610` | `STB R0,@R1` | 0x50000102 | W (byte) | write whole byte = 0x80 if 0x50000119 bit2=1 else 0x00 (copy result) |
| `0E0286` | 193 | `0610` | `LDUB @R1,R0` | 0x50000119 | R (byte) | read byte into R0 |
| `0E0888` | 626 | `1601` | `STB R1,@R0` | 0x50000100 | W (byte) | write whole byte = 0x00 (from LDI at 0E0886) |
| `0E0892` | 629 | `1601` | `STB R1,@R0` | 0x50000200 | W (byte) | write whole byte = 0x7F (from LDI at 0E0890) |
| `0E089C` | 632 | `1601` | `STB R1,@R0` | 0x50000101 | W (byte) | write whole byte = 0x02 (from LDI at 0E089A) |
| `0E08A6` | 635 | `1601` | `STB R1,@R0` | 0x50000201 | W (byte) | write whole byte = 0x03 (from LDI at 0E08A4) |
| `0E08B0` | 638 | `1601` | `STB R1,@R0` | 0x50000301 | W (byte) | write whole byte = 0xFE (from LDI at 0E08AE) |
| `0E08BA` | 641 | `1601` | `STB R1,@R0` | 0x50000102 | W (byte) | write whole byte = 0x00 (from LDI at 0E08B8) |
| `0E08C4` | 644 | `1601` | `STB R1,@R0` | 0x50000202 | W (byte) | write whole byte = 0xFC (from LDI at 0E08C2) |
| `0E08CE` | 647 | `1601` | `STB R1,@R0` | 0x50000302 | W (byte) | write whole byte = 0xC3 (from LDI at 0E08CC) |
| `0E08D8` | 650 | `1601` | `STB R1,@R0` | 0x50000103 | W (byte) | write whole byte = 0x00 (from LDI at 0E08D6) |
| `0E08E2` | 653 | `1601` | `STB R1,@R0` | 0x50000203 | W (byte) | write whole byte = 0xCF (from LDI at 0E08E0) |
| `0E08EC` | 656 | `1601` | `STB R1,@R0` | 0x50000303 | W (byte) | write whole byte = 0x00 (from LDI at 0E08EA) |
| `0E08F6` | 659 | `1601` | `STB R1,@R0` | 0x50000104 | W (byte) | write whole byte = 0x00 (from LDI at 0E08F4) |
| `0E0900` | 662 | `1601` | `STB R1,@R0` | 0x50000204 | W (byte) | write whole byte = 0x30 (from LDI at 0E08FE) |
| `0E090A` | 665 | `1601` | `STB R1,@R0` | 0x50000304 | W (byte) | write whole byte = 0x3F (from LDI at 0E0908) |
| `0E0914` | 668 | `1601` | `STB R1,@R0` | 0x50000105 | W (byte) | write whole byte = 0x00 (from LDI at 0E0912) |
| `0E091E` | 671 | `1601` | `STB R1,@R0` | 0x50000205 | W (byte) | write whole byte = 0x5F (from LDI at 0E091C) |
| `0E0928` | 674 | `1601` | `STB R1,@R0` | 0x50000305 | W (byte) | write whole byte = 0x66 (from LDI at 0E0926) |
| `0E0932` | 677 | `1601` | `STB R1,@R0` | 0x50000106 | W (byte) | write whole byte = 0x00 (from LDI at 0E0930) |
| `0E093C` | 680 | `1601` | `STB R1,@R0` | 0x50000206 | W (byte) | write whole byte = 0x1B (from LDI at 0E093A) |
| `0E0946` | 683 | `1601` | `STB R1,@R0` | 0x50000306 | W (byte) | write whole byte = 0x00 (from LDI at 0E0944) |
| `0E0950` | 686 | `1601` | `STB R1,@R0` | 0x50000107 | W (byte) | write whole byte = 0x00 (from LDI at 0E094E) |
| `0E095A` | 689 | `1601` | `STB R1,@R0` | 0x50000207 | W (byte) | write whole byte = 0x00 (from LDI at 0E0958) |
| `0E0964` | 692 | `1601` | `STB R1,@R0` | 0x50000108 | W (byte) | write whole byte = 0x40 (from LDI at 0E0962) |
| `0E096E` | 695 | `1601` | `STB R1,@R0` | 0x50000208 | W (byte) | write whole byte = 0x59 (from LDI at 0E096C) |
| `0E0978` | 698 | `1601` | `STB R1,@R0` | 0x50000109 | W (byte) | write whole byte = 0x00 (from LDI at 0E0976) |
| `0E0982` | 701 | `1601` | `STB R1,@R0` | 0x50000209 | W (byte) | write whole byte = 0x7F (from LDI at 0E0980) |
| `0E098C` | 704 | `1601` | `STB R1,@R0` | 0x50000309 | W (byte) | write whole byte = 0x67 (from LDI at 0E098A) |
| `0E0996` | 707 | `1601` | `STB R1,@R0` | 0x5000010A | W (byte) | write whole byte = 0x00 (from LDI at 0E0994) |
| `0E09A0` | 710 | `1601` | `STB R1,@R0` | 0x5000020A | W (byte) | write whole byte = 0x22 (from LDI at 0E099E) |
| `0E09AA` | 713 | `1601` | `STB R1,@R0` | 0x5000030A | W (byte) | write whole byte = 0x3F (from LDI at 0E09A8) |
| `0E09B4` | 716 | `1601` | `STB R1,@R0` | 0x5000010B | W (byte) | write whole byte = 0x00 (from LDI at 0E09B2) |
| `0E09BE` | 719 | `1601` | `STB R1,@R0` | 0x5000020B | W (byte) | write whole byte = 0x03 (from LDI at 0E09BC) |
| `0E09C8` | 722 | `1601` | `STB R1,@R0` | 0x5000030B | W (byte) | write whole byte = 0x78 (from LDI at 0E09C6) |
| `0E09D2` | 725 | `1601` | `STB R1,@R0` | 0x5000010C | W (byte) | write whole byte = 0x00 (from LDI at 0E09D0) |
| `0E09DC` | 728 | `1601` | `STB R1,@R0` | 0x5000020C | W (byte) | write whole byte = 0xFF (from LDI at 0E09DA) |
| `0E09E6` | 731 | `1601` | `STB R1,@R0` | 0x5000030C | W (byte) | write whole byte = 0x05 (from LDI at 0E09E4) |
| `0E09F0` | 734 | `1601` | `STB R1,@R0` | 0x5000010D | W (byte) | write whole byte = 0x00 (from LDI at 0E09EE) |
| `0E09FA` | 737 | `1601` | `STB R1,@R0` | 0x5000020D | W (byte) | write whole byte = 0x0F (from LDI at 0E09F8) |
| `0E0A04` | 740 | `1601` | `STB R1,@R0` | 0x5000030D | W (byte) | write whole byte = 0x00 (from LDI at 0E0A02) |
| `0E0A0E` | 743 | `1601` | `STB R1,@R0` | 0x5000030E | W (byte) | write whole byte = 0x01 (from LDI at 0E0A0C) |
| `0E0A18` | 746 | `1601` | `STB R1,@R0` | 0x50000113 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A16) |
| `0E0A22` | 749 | `1601` | `STB R1,@R0` | 0x50000313 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A20) |
| `0E0A2C` | 752 | `1601` | `STB R1,@R0` | 0x50000115 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A2A) |
| `0E0A36` | 755 | `1601` | `STB R1,@R0` | 0x50000313 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A34) |
| `0E0A40` | 758 | `1601` | `STB R1,@R0` | 0x50000116 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A3E) |
| `0E0A4A` | 761 | `1601` | `STB R1,@R0` | 0x50000216 | W (byte) | write whole byte = 0x0F (from LDI at 0E0A48) |
| `0E0A54` | 764 | `1601` | `STB R1,@R0` | 0x50000316 | W (byte) | write whole byte = 0x0F (from LDI at 0E0A52) |
| `0E0A5E` | 767 | `1601` | `STB R1,@R0` | 0x50000117 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A5C) |
| `0E0A68` | 770 | `1601` | `STB R1,@R0` | 0x50000217 | W (byte) | write whole byte = 0xFF (from LDI at 0E0A66) |
| `0E0A72` | 773 | `1601` | `STB R1,@R0` | 0x50000317 | W (byte) | write whole byte = 0xFF (from LDI at 0E0A70) |
| `0E0A7C` | 776 | `1601` | `STB R1,@R0` | 0x50000118 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A7A) |
| `0E0A86` | 779 | `1601` | `STB R1,@R0` | 0x50000218 | W (byte) | write whole byte = 0x3F (from LDI at 0E0A84) |
| `0E0A90` | 782 | `1601` | `STB R1,@R0` | 0x50000318 | W (byte) | write whole byte = 0x3F (from LDI at 0E0A8E) |
| `0E0A9A` | 785 | `1601` | `STB R1,@R0` | 0x50000119 | W (byte) | write whole byte = 0x00 (from LDI at 0E0A98) |
| `0E0AA4` | 788 | `1601` | `STB R1,@R0` | 0x50000219 | W (byte) | write whole byte = 0x79 (from LDI at 0E0AA2) |
| `0E0AAE` | 791 | `1601` | `STB R1,@R0` | 0x50000319 | W (byte) | write whole byte = 0x00 (from LDI at 0E0AAC) |
| `0E0AB8` | 794 | `1601` | `STB R1,@R0` | 0x5000011A | W (byte) | write whole byte = 0x00 (from LDI at 0E0AB6) |
| `0E0AC2` | 797 | `1601` | `STB R1,@R0` | 0x5000021A | W (byte) | write whole byte = 0x0F (from LDI at 0E0AC0) |
| `0E0ACC` | 800 | `1601` | `STB R1,@R0` | 0x5000031A | W (byte) | write whole byte = 0x00 (from LDI at 0E0ACA) |
| `0E39F6` | 6417 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E3F40` | 6993 | `81E0` | `BANDH #0xE,@R0` | 0x5000010C | RMW (byte) | AND 0xEF ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E404A` | 7117 | `81E0` | `BANDH #0xE,@R0` | 0x5000010C | RMW (byte) | AND 0xEF ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E410C` | 7197 | `81E0` | `BANDH #0xE,@R0` | 0x5000010C | RMW (byte) | AND 0xEF ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E44E6` | 7625 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E4538` | 7657 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E4568` | 7676 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E4680` | 7803 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E46A8` | 7820 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 | R (test) | Z=(byte & 0x10)==0; N from bit7 |
| `0E4724` | 7874 | `9110` | `BORH #0x1,@R0` | 0x5000010C | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask |
| `0E5616` | 9283 | `8170` | `BANDH #0x7,@R0` | 0x5000010C | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E564C` | 9304 | `8170` | `BANDH #0x7,@R0` | 0x5000010C | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E5678` | 9322 | `8170` | `BANDH #0x7,@R0` | 0x5000010C | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E56A4` | 9340 | `8170` | `BANDH #0x7,@R0` | 0x5000010C | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) |
| `0E5C46` | 9923 | `9180` | `BORH #0x8,@R0` | 0x5000010C | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask |
| `0E8F02` | 15305 | `9E10` | `EORB R1,@R0` | 0x50000100 | RMW (byte) | XOR byte with R1=0x01 (LDI at 0E8F00) |
| `0E8F28` | 15322 | `1601` | `STB R1,@R0` | 0x5000010C | W (byte) | write whole byte = 0x00 (from LDI at 0E8F26) |
| `0E8F3C` | 15328 | `1601` | `STB R1,@R0` | 0x5000010C | W (byte) | write whole byte = 0x40 (from LDI at 0E8F3A) |
| `0E8F50` | 15334 | `1601` | `STB R1,@R0` | 0x5000010C | W (byte) | write whole byte = 0x00 (from LDI at 0E8F4E) |
| `0E8F62` | 15340 | `1601` | `STB R1,@R0` | 0x5000010C | W (byte) | write whole byte = 0x80 (from LDI at 0E8F60) |

### b.2 Base+offset / bit-operation accesses `[code]`

The 30 accesses whose effective address is **not** annotated by the disassembler
but is resolved by static register tracking from a nearby
`LDI:32 #0x50000100,Rn` (or `0x5000010C`) plus `MOV` / `ADD #0xC` (→
`0x5000010C`), `ADD #0x7` (→ `0x50000107`), or `ADD #0x6` (→ `0x50000106`).
Examples of the provenance: `0xE2552 LDI:32 #0x50000100,R8`;
`0xE256A MOV R8,R0`; `0xE256C ADD #0xC,R0`; `0xE256E BORH #0x8,@R0`.
`0xE3A7A LDI:32 #0x50000100,R10`; `0xE3AD0 MOV R10,R0`;
`0xE3AD2 ADD #0x7,R0`; `0xE3AD4 BTSTH #0x1,@R0`.
`0xE89B8 LDI:32 #0x50000100,R8`; `0xE89CC ADD #0x6,R8`;
`0xE89CE BORL #0x8,@R8`.

| address | line | bytes | instruction | EA | R/W | what it does |
|---|---|---|---|---|---|---|
| `0E256E` | 4014 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E2580` | 4022 | `8170` | `BANDH #0x7,@R0` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2594` | 4032 | `8170` | `BANDH #0x7,@R0` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E259C` | 4037 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E25AE` | 4045 | `8170` | `BANDH #0x7,@R0` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2626` | 4090 | `8179` | `BANDH #0x7,@R9` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2632` | 4097 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E26C8` | 4144 | `8179` | `BANDH #0x7,@R9` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E26D0` | 4149 | `8179` | `BANDH #0x7,@R9` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2780` | 4220 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E27AA` | 4233 | `8179` | `BANDH #0x7,@R9` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2924` | 4386 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E294C` | 4399 | `8179` | `BANDH #0x7,@R9` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E2B00` | 4612 | `9180` | `BORH #0x8,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E3A92` | 6494 | `9110` | `BORH #0x1,@R0` | 0x5000010C (base+offset) | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E3AD4` | 6522 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E3B00` | 6541 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E3B4A` | 6575 | `891A` | `BTSTH #0x1,@R10` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E3C0A` | 6660 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E3CC4` | 6738 | `81E0` | `BANDH #0xE,@R0` | 0x5000010C (base+offset) | RMW (byte) | AND 0xEF ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E3D24` | 6779 | `891B` | `BTSTH #0x1,@R11` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E418C` | 7248 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E41EE` | 7289 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E420C` | 7304 | `911B` | `BORH #0x1,@R11` | 0x5000010C (base+offset) | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E4644` | 7775 | `8910` | `BTSTH #0x1,@R0` | 0x50000107 (base+offset) | R (test) | Z=(byte & 0x10)==0; N from bit7 (base+offset) |
| `0E4658` | 7786 | `9114` | `BORH #0x1,@R4` | 0x5000010C (base+offset) | RMW (byte) | OR 0x10 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E56DA` | 9365 | `8170` | `BANDH #0x7,@R0` | 0x5000010C (base+offset) | RMW (byte) | AND 0x7F ((u4<<4)|0x0F) -> clear selected high-nibble bit(s) (base+offset) |
| `0E5706` | 9383 | `9188` | `BORH #0x8,@R8` | 0x5000010C (base+offset) | RMW (byte) | OR 0x80 (u4<<4) -> set high-nibble mask (base+offset) |
| `0E89CE` | 14708 | `9088` | `BORL #0x8,@R8` | 0x50000106 (base+offset) | RMW (byte) | OR 0x08 (low nibble) -> set low-nibble mask (base+offset) |
| `0E89DC` | 14716 | `8078` | `BANDL #0x7,@R8` | 0x50000106 (base+offset) | RMW (byte) | AND 0xF7 (0xF0+u4) -> clear selected low-nibble bit(s) (base+offset) |

`[code]` Breakdown of the 117: `STB` 69, `BORH` 17, `BANDH` 17, `BTSTH` 9,
`LDUB` 2, `BORL` 1, `BANDL` 1, `EORB` 1. By block: `0x500001xx` 75,
`0x500002xx` 21, `0x500003xx` 21. 45 are bit operations on
`0x50000100`-`0x5000011F` (all on `0x50000100`, `0x50000106`,
`0x50000107`, `0x5000010C`); **none** on `0x50000119` and **none** on
`0x50000102`. No halfword/word (`LDUH`, `STH`, `LD`, `ST`) access covers or
starts in these blocks; no `DMOV`/`DMOVB`/`DMOVH` to a port address exists.

### b.3 Literal `LDI:32` setups for the four named bytes `[code]`

| address | bytes | instruction |
|---|---|---|
| `0xE0A74` | `9F80 5000 0118` | `LDI:32 #0x50000118,R0` |
| `0xE026A`, `0xE0280`, `0xE0A92` | `9F81 5000 0119` / `9F80 5000 0119` | `LDI:32 #0x50000119,R1` / `R0` |
| `0xE024C`, `0xE0278`, `0xE08B2` | `9F80 5000 0102` / `9F81 5000 0102` | `LDI:32 #0x50000102,R0` / `R1` |
| `0xE0238`, `0xE0A9C` | `9F80 5000 0219` | `LDI:32 #0x50000219,R0` |

`[code]` `0x50000118` is only written (`0xE0A7C`, `0x00`), never read in
resident.asm. `0x50000119` is read exactly twice (`0xE0270`, `0xE0286`) and
written once (`0xE0A9A`, `0x00`, in the later port-init block).
`0x50000102` is written three times and never read (§(c)).

### b.4 Direction-register writes and what "bit 2 is an input" requires `[code]`

Two sites set `0x50000219` in the resident image:

| site | preceding value | store | result |
|---|---|---|---|
| `0xE023E CF81 LDI:8 #0xF8,R1` | `0xF8` | `0xE0240 1601 STB R1,@R0 ; 0x50000219` | `0x50000219 = 0xF8` (fast reset path) |
| `0xE0AA2 C791 LDI:8 #0x79,R1` | `0x79` | `0xE0AA4 1601 STB R1,@R0 ; 0x50000219` | `0x50000219 = 0x79` (later port-init block) |

`[code]` Related stores: `0x50000319 = 0x00` at `0xE024A` and `0xE0AAE`;
`0x50000202 = 0xC0` at `0xE025E` and `= 0xFC` at `0xE08C4`;
`0x50000302 = 0x03` at `0xE0268` and `= 0xC3` at `0xE08CE`;
`0x50000102 = 0x00` at `0xE0254` and `0xE08BA`.
`[code]` `0xF8` = `1111_1000` and `0x79` = `0111_1001`: **bit 2 (mask `0x04`)
is 0 in both**; `0xC0` and `0xFC` both have bit 7 (`0x80`) set.

`[doc claim]` `docs/RESIDENT-CODE.md` says "Bit 2 is an input if `0x50000219` is
its direction register (value `0xF8` in resident, `0x79` in main; bit 2 is 0 in
both)". `[code]` The resident image contains **both** values, so "0xF8 in
resident, 0x79 in main" is incomplete: `0xE0AA4` writes `0x79` in resident,
and main's init at `0x4086C`-`0x40874` also writes `0x79` (§(e)).

`[emulator]` The emulator's FR pin-I/O model fixes the *convention*:
`ExpeedPinIoListener.java:11-18` defines `PORT_VALUE_ADDRESS = 0x50000100`,
`PORT_CONFIG_ADDRESS = 0x50000200`, `PORT_BASE_ADDRESS = 0x50000000`,
`PORT_ADDRESS_MASK = 0xFFFFFC00`, `NUM_PORT = 14` ("Range of I/O Ports. D5100
specific"); `onLoadData8`/`onStore8` use `portNumber = address & 0xFF` and
dispatch `0x500001xx` to `port.getValue()`/`setValue()` and `0x500002xx` to
`getFunctionRegister()`/`setFunctionRegister()`, only when `portNumber<14`.
`FrIoPort.java:36-49` does `setDirectionOutput(functionRegister)` and
`setInputEnabled(~functionRegister)`, and `IoPort.java:121-131` documents
"Port pin direction mask - 0=Input 1=Output". Its 16-bit and 32-bit
load/store handlers print "is not implemented" (`ExpeedPinIoListener.java:41-61`,
`:79-93`), which is consistent with there being no halfword/word accesses in
the resident port block.

`[code]` Therefore "bit 2 of `0x50000119` is an input" requires **all** of:
1. the register block at `0x500002xx` maps by low byte to the value block at
   `0x500001xx` (i.e. `0x50000219` is the config/direction register for
   `0x50000119`), and the D3200 has a port numbered `0x19`;
2. the direction convention is 1=output, 0=input (as in `[emulator]`, for a
   D5100 model);
3. bit 2 of that config register is 0 — true for both resident writes
   (`0xF8`, `0x79`) and for main's `0x79`;
4. no other register (e.g. the `0x50000319` writes of `0x00`) overrides the
   direction, and no pin multiplexing selects another function.

`[unknown]` Points 1, 2 and 4 are **not proved for D3200 hardware**:
`ExpeedPinIoListener.NUM_PORT = 14` is D5100-specific, port `0x19` = 25 lies
outside it, and the emulator has no model for `0x500003xx`. What would settle
it: the FR/Expeed datasheet or a D3200 schematic giving the port-0x19 pin and
its config registers; or a camera experiment that writes `0x50000219` and
observes that the pin direction of `0x50000119` bit 2 changes; or a D3200
pin-map in the emulator. The hardware meaning of bit 2 (button, switch, strap,
other IC) is `[unknown]` (§(g)).

### b.5 Verbatim port-init block `[code]`

`0xE0880`-`0xE0ACC` (the block reached from the stay-in-resident path after the
`0x40178018` poll at `0xE0870`-`0xE087E`); included so every value in the table
can be checked:

```
000E0870  9F80 4017 8018 LDI:32  #0x40178018,R0
000E0876  0500           LDUH    @R0,R0          ; 0x40178018
000E0878  9B01 8000      LDI:20  #0x08000,R1
000E087C  8210           AND     R1,R0
000E087E  E2F0           BEQ     0x000E0860
000E0880  9F80 5000 0100 LDI:32  #0x50000100,R0
000E0886  C001           LDI:8   #0x00,R1
000E0888  1601           STB     R1,@R0          ; 0x50000100
000E088A  9F80 5000 0200 LDI:32  #0x50000200,R0
000E0890  C7F1           LDI:8   #0x7F,R1
000E0892  1601           STB     R1,@R0          ; 0x50000200
000E0894  9F80 5000 0101 LDI:32  #0x50000101,R0
000E089A  C021           LDI:8   #0x02,R1
000E089C  1601           STB     R1,@R0          ; 0x50000101
000E089E  9F80 5000 0201 LDI:32  #0x50000201,R0
000E08A4  C031           LDI:8   #0x03,R1
000E08A6  1601           STB     R1,@R0          ; 0x50000201
000E08A8  9F80 5000 0301 LDI:32  #0x50000301,R0
000E08AE  CFE1           LDI:8   #0xFE,R1
000E08B0  1601           STB     R1,@R0          ; 0x50000301
000E08B2  9F80 5000 0102 LDI:32  #0x50000102,R0
000E08B8  C001           LDI:8   #0x00,R1
000E08BA  1601           STB     R1,@R0          ; 0x50000102
000E08BC  9F80 5000 0202 LDI:32  #0x50000202,R0
000E08C2  CFC1           LDI:8   #0xFC,R1
000E08C4  1601           STB     R1,@R0          ; 0x50000202
000E08C6  9F80 5000 0302 LDI:32  #0x50000302,R0
000E08CC  CC31           LDI:8   #0xC3,R1
000E08CE  1601           STB     R1,@R0          ; 0x50000302
000E08D0  9F80 5000 0103 LDI:32  #0x50000103,R0
000E08D6  C001           LDI:8   #0x00,R1
000E08D8  1601           STB     R1,@R0          ; 0x50000103
000E08DA  9F80 5000 0203 LDI:32  #0x50000203,R0
000E08E0  CCF1           LDI:8   #0xCF,R1
000E08E2  1601           STB     R1,@R0          ; 0x50000203
000E08E4  9F80 5000 0303 LDI:32  #0x50000303,R0
000E08EA  C001           LDI:8   #0x00,R1
000E08EC  1601           STB     R1,@R0          ; 0x50000303
000E08EE  9F80 5000 0104 LDI:32  #0x50000104,R0
000E08F4  C001           LDI:8   #0x00,R1
000E08F6  1601           STB     R1,@R0          ; 0x50000104
000E08F8  9F80 5000 0204 LDI:32  #0x50000204,R0
000E08FE  C301           LDI:8   #0x30,R1
000E0900  1601           STB     R1,@R0          ; 0x50000204
000E0902  9F80 5000 0304 LDI:32  #0x50000304,R0
000E0908  C3F1           LDI:8   #0x3F,R1
000E090A  1601           STB     R1,@R0          ; 0x50000304
000E090C  9F80 5000 0105 LDI:32  #0x50000105,R0
000E0912  C001           LDI:8   #0x00,R1
000E0914  1601           STB     R1,@R0          ; 0x50000105
000E0916  9F80 5000 0205 LDI:32  #0x50000205,R0
000E091C  C5F1           LDI:8   #0x5F,R1
000E091E  1601           STB     R1,@R0          ; 0x50000205
000E0920  9F80 5000 0305 LDI:32  #0x50000305,R0
000E0926  C661           LDI:8   #0x66,R1
000E0928  1601           STB     R1,@R0          ; 0x50000305
000E092A  9F80 5000 0106 LDI:32  #0x50000106,R0
000E0930  C001           LDI:8   #0x00,R1
000E0932  1601           STB     R1,@R0          ; 0x50000106
000E0934  9F80 5000 0206 LDI:32  #0x50000206,R0
000E093A  C1B1           LDI:8   #0x1B,R1
000E093C  1601           STB     R1,@R0          ; 0x50000206
000E093E  9F80 5000 0306 LDI:32  #0x50000306,R0
000E0944  C001           LDI:8   #0x00,R1
000E0946  1601           STB     R1,@R0          ; 0x50000306
000E0948  9F80 5000 0107 LDI:32  #0x50000107,R0
000E094E  C001           LDI:8   #0x00,R1
000E0950  1601           STB     R1,@R0          ; 0x50000107
000E0952  9F80 5000 0207 LDI:32  #0x50000207,R0
000E0958  C001           LDI:8   #0x00,R1
000E095A  1601           STB     R1,@R0          ; 0x50000207
000E095C  9F80 5000 0108 LDI:32  #0x50000108,R0
000E0962  C401           LDI:8   #0x40,R1
000E0964  1601           STB     R1,@R0          ; 0x50000108
000E0966  9F80 5000 0208 LDI:32  #0x50000208,R0
000E096C  C591           LDI:8   #0x59,R1
000E096E  1601           STB     R1,@R0          ; 0x50000208
000E0970  9F80 5000 0109 LDI:32  #0x50000109,R0
000E0976  C001           LDI:8   #0x00,R1
000E0978  1601           STB     R1,@R0          ; 0x50000109
000E097A  9F80 5000 0209 LDI:32  #0x50000209,R0
000E0980  C7F1           LDI:8   #0x7F,R1
000E0982  1601           STB     R1,@R0          ; 0x50000209
000E0984  9F80 5000 0309 LDI:32  #0x50000309,R0
000E098A  C671           LDI:8   #0x67,R1
000E098C  1601           STB     R1,@R0          ; 0x50000309
000E098E  9F80 5000 010A LDI:32  #0x5000010A,R0
000E0994  C001           LDI:8   #0x00,R1
000E0996  1601           STB     R1,@R0          ; 0x5000010A
000E0998  9F80 5000 020A LDI:32  #0x5000020A,R0
000E099E  C221           LDI:8   #0x22,R1
000E09A0  1601           STB     R1,@R0          ; 0x5000020A
000E09A2  9F80 5000 030A LDI:32  #0x5000030A,R0
000E09A8  C3F1           LDI:8   #0x3F,R1
000E09AA  1601           STB     R1,@R0          ; 0x5000030A
000E09AC  9F80 5000 010B LDI:32  #0x5000010B,R0
000E09B2  C001           LDI:8   #0x00,R1
000E09B4  1601           STB     R1,@R0          ; 0x5000010B
000E09B6  9F80 5000 020B LDI:32  #0x5000020B,R0
000E09BC  C031           LDI:8   #0x03,R1
000E09BE  1601           STB     R1,@R0          ; 0x5000020B
000E09C0  9F80 5000 030B LDI:32  #0x5000030B,R0
000E09C6  C781           LDI:8   #0x78,R1
000E09C8  1601           STB     R1,@R0          ; 0x5000030B
000E09CA  9F80 5000 010C LDI:32  #0x5000010C,R0
000E09D0  C001           LDI:8   #0x00,R1
000E09D2  1601           STB     R1,@R0          ; 0x5000010C
000E09D4  9F80 5000 020C LDI:32  #0x5000020C,R0
000E09DA  CFF1           LDI:8   #0xFF,R1
000E09DC  1601           STB     R1,@R0          ; 0x5000020C
000E09DE  9F80 5000 030C LDI:32  #0x5000030C,R0
000E09E4  C051           LDI:8   #0x05,R1
000E09E6  1601           STB     R1,@R0          ; 0x5000030C
000E09E8  9F80 5000 010D LDI:32  #0x5000010D,R0
000E09EE  C001           LDI:8   #0x00,R1
000E09F0  1601           STB     R1,@R0          ; 0x5000010D
000E09F2  9F80 5000 020D LDI:32  #0x5000020D,R0
000E09F8  C0F1           LDI:8   #0x0F,R1
000E09FA  1601           STB     R1,@R0          ; 0x5000020D
000E09FC  9F80 5000 030D LDI:32  #0x5000030D,R0
000E0A02  C001           LDI:8   #0x00,R1
000E0A04  1601           STB     R1,@R0          ; 0x5000030D
000E0A06  9F80 5000 030E LDI:32  #0x5000030E,R0
000E0A0C  C011           LDI:8   #0x01,R1
000E0A0E  1601           STB     R1,@R0          ; 0x5000030E
000E0A10  9F80 5000 0113 LDI:32  #0x50000113,R0
000E0A16  C001           LDI:8   #0x00,R1
000E0A18  1601           STB     R1,@R0          ; 0x50000113
000E0A1A  9F80 5000 0313 LDI:32  #0x50000313,R0
000E0A20  C001           LDI:8   #0x00,R1
000E0A22  1601           STB     R1,@R0          ; 0x50000313
000E0A24  9F80 5000 0115 LDI:32  #0x50000115,R0
000E0A2A  C001           LDI:8   #0x00,R1
000E0A2C  1601           STB     R1,@R0          ; 0x50000115
000E0A2E  9F80 5000 0313 LDI:32  #0x50000313,R0
000E0A34  C001           LDI:8   #0x00,R1
000E0A36  1601           STB     R1,@R0          ; 0x50000313
000E0A38  9F80 5000 0116 LDI:32  #0x50000116,R0
000E0A3E  C001           LDI:8   #0x00,R1
000E0A40  1601           STB     R1,@R0          ; 0x50000116
000E0A42  9F80 5000 0216 LDI:32  #0x50000216,R0
000E0A48  C0F1           LDI:8   #0x0F,R1
000E0A4A  1601           STB     R1,@R0          ; 0x50000216
000E0A4C  9F80 5000 0316 LDI:32  #0x50000316,R0
000E0A52  C0F1           LDI:8   #0x0F,R1
000E0A54  1601           STB     R1,@R0          ; 0x50000316
000E0A56  9F80 5000 0117 LDI:32  #0x50000117,R0
000E0A5C  C001           LDI:8   #0x00,R1
000E0A5E  1601           STB     R1,@R0          ; 0x50000117
000E0A60  9F80 5000 0217 LDI:32  #0x50000217,R0
000E0A66  CFF1           LDI:8   #0xFF,R1
000E0A68  1601           STB     R1,@R0          ; 0x50000217
000E0A6A  9F80 5000 0317 LDI:32  #0x50000317,R0
000E0A70  CFF1           LDI:8   #0xFF,R1
000E0A72  1601           STB     R1,@R0          ; 0x50000317
000E0A74  9F80 5000 0118 LDI:32  #0x50000118,R0
000E0A7A  C001           LDI:8   #0x00,R1
000E0A7C  1601           STB     R1,@R0          ; 0x50000118
000E0A7E  9F80 5000 0218 LDI:32  #0x50000218,R0
000E0A84  C3F1           LDI:8   #0x3F,R1
000E0A86  1601           STB     R1,@R0          ; 0x50000218
000E0A88  9F80 5000 0318 LDI:32  #0x50000318,R0
000E0A8E  C3F1           LDI:8   #0x3F,R1
000E0A90  1601           STB     R1,@R0          ; 0x50000318
000E0A92  9F80 5000 0119 LDI:32  #0x50000119,R0
000E0A98  C001           LDI:8   #0x00,R1
000E0A9A  1601           STB     R1,@R0          ; 0x50000119
000E0A9C  9F80 5000 0219 LDI:32  #0x50000219,R0
000E0AA2  C791           LDI:8   #0x79,R1
000E0AA4  1601           STB     R1,@R0          ; 0x50000219
000E0AA6  9F80 5000 0319 LDI:32  #0x50000319,R0
000E0AAC  C001           LDI:8   #0x00,R1
000E0AAE  1601           STB     R1,@R0          ; 0x50000319
000E0AB0  9F80 5000 011A LDI:32  #0x5000011A,R0
000E0AB6  C001           LDI:8   #0x00,R1
000E0AB8  1601           STB     R1,@R0          ; 0x5000011A
000E0ABA  9F80 5000 021A LDI:32  #0x5000021A,R0
000E0AC0  C0F1           LDI:8   #0x0F,R1
000E0AC2  1601           STB     R1,@R0          ; 0x5000021A
000E0AC4  9F80 5000 031A LDI:32  #0x5000031A,R0
000E0ACA  C001           LDI:8   #0x00,R1
000E0ACC  1601           STB     R1,@R0          ; 0x5000031A
```

---

## (c) What the output (bit 7 of `0x50000102`) is `[unknown]`

`[code]` **Every access to `0x50000102` in resident.asm** (three stores, no
load, no bit operation, no halfword/word access):

| address | bytes | instruction | effect |
|---|---|---|---|
| `0xE024C` | `9F80 5000 0102` | `LDI:32 #0x50000102,R0` | address setup only |
| `0xE0254` | `1601` | `STB R1,@R0 ; 0x50000102` | `0x00` (from `0xE0252 C001 LDI:8 #0x00,R1`) |
| `0xE0278` | `9F81 5000 0102` | `LDI:32 #0x50000102,R1` | address setup only |
| `0xE027E` | `1610` | `STB R0,@R1 ; 0x50000102` | `0x80` if bit 2 = 1, else `0x00` (the copy) |
| `0xE08B2` | `9F80 5000 0102` | `LDI:32 #0x50000102,R0` | address setup only |
| `0xE08BA` | `1601` | `STB R1,@R0 ; 0x50000102` | `0x00` (from `0xE08B8 C001 LDI:8 #0x00,R1`, port-init block) |

`[code]` What the code *does* with it: it initialises the byte to 0, then, at
reset, writes the bit-2 copy into bit 7; the later port-init block writes 0
again. No resident instruction reads `0x50000102` back, and no branch depends on
it. Its companion config byte `0x50000202` is written `0xC0` (`0xE025E`) and
`0xFC` (`0xE08C4`) — bit 7 = 1 in both, i.e. output under the `[emulator]`
convention above; `0x50000302` gets `0x03` / `0xC3` (role `[unknown]`).
The two `STB 0x00` writes and the `STB` copy are whole-byte writes, so the
other seven bits of `0x50000102` are always 0 from the resident code's side.

`[unknown]` **Whether this is an LED, a chip select, a power control, or any
other physical output is not proved.** Nothing in resident.asm names it; no
documentation of the D3200 FR pin map was found in this study. `[emulator]` The
emulator's D5100-specific pin interconnections in `EmulationFramework.java` show
`connectFrontPanelPins` (`:522-524`) connecting **FR port 2 bit 0** to
`KEY_CARDLED`, not bit 7; `interconnectChipIoPorts` (`:679-708`) connects FR
`0x50000100`.bit5 → TX P53 (INTF), `0x50000107`.bit6 → TX PC3 (INT16), and
`0x50000100`.bit4 → TX P52. There is no interconnection for FR port 2 bit 7 or
for port `0x19`. `connectFrontPanel` says "TODO: this is D5100 specific"
(`:527`). What would settle it: a D3200 schematic/datasheet naming P2.7; a
camera measurement of the pin while bit 7 is forced high/low over a USB memory
write; or a D3200-specific emulator pin map.

`[code]` **Consistency of the LED claim.** `docs/RESIDENT-CODE.md` says the LED is
bit 7 of `0x5000010C` — a **different byte**. This is consistent with resident
code: the blink loop at `0xE256A`-`0xE258C` uses
`0xE2552 LDI:32 #0x50000100,R8`, `MOV R8,R0`, `ADD #0xC,R0`, then
`0xE256E 9180 BORH #0x8,@R0` and `0xE2580 8170 BANDH #0x7,@R0` with delay
`0x1F4`=500 (`0xE2570`); the final slow loop `0xE2598`-`0xE25BC` uses the same
pair with delay `0x7D0`=2000 (`0xE259E`, `0xE25B0`). `[emulator]`
`BORH #8` ORs `0x80` (bit 7), `BANDH #7` ANDs `0x7F` (clears bit 7); the jshell
run confirmed `BITCHECK 9180 BORH imm=8 -> P10C=80` and
`BITCHECK 9110 BORH imm=1 -> P10C=10`. So the LED claim refers to bit 7 of
`0x5000010C`, which the resident code toggles; **bit 7 of `0x50000102` is a
different signal**. There are also `BORH #0x1` / `BANDH #0xE` sites on
`0x5000010C` (bit 4 = `0x10`) and `BTSTH #0x1` sites on `0x50000107` (bit 4 =
`0x10`), i.e. other pins of the same block; `[doc claim]` the serial task uses
`0x50000107` / `0x5000010C` for handshake. Which physical lamp is driven is
`[unknown]` in `docs/RESIDENT-CODE.md` too.

---

## (d) Every consumer of bit 2 and the behaviour that depends on it `[code]`

`[code]` Exactly two instructions read `0x50000119`: `0xE0270` and `0xE0286`
(both `0610 LDUB @R1,R0`). Both are in the reset path. There is no `BTSTL`,
`BTSTH`, `LD`, `LDUH` or `AND #4` elsewhere on that byte in resident.asm.

| consumer chain | branch sites / targets | behaviour |
|---|---|---|
| `0xE0270 LDUB` → `0xE0274 AND R1,R0` (R1=4) → `0xE0276 LSL #5,R0` → `0xE027E STB R0,@R1 ; 0x50000102` | none | copy bit 2 → bit 7 of `0x50000102` (whole byte 0x80/0x00) |
| `0xE0286 LDUB` → `0xE028A AND R1,R0` (sets Z) | `0xE028C E209 BEQ 0x000E02A0` | bit 2 = 0 → stay in resident; bit 2 = 1 → fall through to `0xE028E` |
| `0xE028E LDI:20 #0xDFFFC,R0` → `0xE0292 LD @R0,R1` → `0xE0294 LDI:32 #0xFFFFFFFF,R0` → `0xE029A CMP R0,R1` | `0xE029C E201 BEQ 0x000E02A0` | `[0xDFFFC] = 0xFFFFFFFF` → stay in resident |
| same chain | `0xE029E 9701 JMP @R1` | otherwise → jump to the word at `0xDFFFC` (stock `0x00040000`, `[doc claim]`) |

`[code]` Stay-in-resident path from `0xE02A0`: chip setup `0xE02A0`-`0xE0880`;
port-init block `0xE0880`-`0xE0ACC` (writes `0x50000219 = 0x79`,
`0x50000119 = 0x00`, `0x50000102 = 0x00`); zero-fill and six copy loops
`0xE0AEA`-`0xE0BEA` (verified: `0xE0C1C`→`0x80200000` len `0x38`,
`0xE254C`→`0x800813D0` len `0xA908`, `0xE2024`→`0x8008BCD8` len `0x528`,
`0xE0C54`→`0x80080000` len `0xE0`, `0xE0D34`→`0x800800E0` len `0x12F0`,
`0xFFC00`→`0x8008C200` len `0x400`); `0xE0BEC MOV R0,TBR`;
`0xE0BF4 LDI:32 #0x800802EE,R0`; `0xE0BFA 9700 JMP @R0 ; 0x800802EE`.

`[doc claim]` From `docs/RESIDENT-CODE.md`: that starts a Softune REALOS kernel
with three tasks — `0x800813D0` (card and flash), `0x80081968` (LED blink),
`0x80082898` (serial); card task `0x8008146A` mounts `A:\`, searches
`R830????.BIN` then `L830????.BIN`, else calls `0x80081944` to jump to
`[0xDFFFC]`. `[code]` Those task addresses are RAM addresses (code copied from
resident); their bodies are in `ramcode.asm`, which is agent C's file. The
card-task entry is therefore **not** a separate consumer of bit 2 in
`resident.asm`: the only entry into that whole path in the resident image is the
`0xE028C` / `0xE029C` decision. `[unknown]` Whether the bit is sampled again
anywhere outside the resident image (main, ramcode, the other CPU) is not
settled by this file; a complete scan is agent A's/C's scope.

`[code]` The `0xE0A9A STB R1,@R0 ; 0x50000119 = 0x00` store is a **write** to
the port data byte in the port-init block, not a read/consumer of bit 2; it
happens after the reset decision on the stay-in-resident path. `[unknown]` What
writing `0x00` to that byte does on configured output pins of the same port is
not identifiable from disassembly.

`[code]` No other conditional, checksum, button test, flash flag or menu takes
part in this fast path; the only other branch in `0xE0260`-`0xE029E` are the two
`BEQ`s above. `[unknown]` behaviour of the hardware before the reset vector
(power-on strapping, pull-ups, latching of the pin) is not identifiable.

---

## (e) Quick cross-check: ramcode.asm and main on `0x50000102` bit 7

`[code]` `ramcode.asm` (18,795 lines) has **0** lines containing
`0x50000102`, `5000 0102`, `0x50000202` or `5000 0202`; it does have 49 lines
referencing `0x50000100` / `0x5000010C` (e.g. `8008287A 9110 BORH #0x1,@R0 ;
0x5000010C`), i.e. the same LED/handshake bit-ops as resident. So ramcode does
not touch `0x50000102`.

`[code]` `d3200-b1-full.asm` has exactly four lines with those literals, all in
the init block: `00040628 9F80 5000 0102 LDI:32 #0x50000102,R0`;
`0004062E C001 LDI:8 #0x00,R1`; `00040630 1601 STB R1,@R0 ; 0x50000102`;
`00040632 9F80 5000 0202 LDI:32 #0x50000202,R0`;
`00040638 CFC1 LDI:8 #0xFC,R1`; `0004063A 1601 STB R1,@R0 ; 0x50000202`.
So main clears the whole byte once and sets the direction byte to `0xFC` (bit 7
= 1), but no main instruction was found that writes bit 7 of `0x50000102`
specifically. `[code]` Main's `0x50000119` uses are `BTSTL #0x2,@R0` (12 sites annotated
`; 0x50000119`, e.g. `0018FD16`), one `BORH #0x2,@R0` (`0024D77A`) and the init store
`0004086A STB R1,@R0 ; 0x50000119 = 0x00`; `BTSTL #0x2` tests mask `0x02`
(bit 1), `BORH #0x2` sets `0x20` (bit 5) — neither is bit 2. Main's direction
store is `00040874 1601 STB R1,@R0 ; 0x50000219` with `00040872 C791 LDI:8
#0x79,R1` ([code], matching `[doc claim]`).

`[unknown]` A full base+offset/bit-op scan of main and ramcode for port-2 bit 7
was **not** done here (agents A/C cover those files); the absence above is a
literal scan only, and computed calls are not proof of absence. What would
settle it: the agents' exhaustive scan, or an emulator run with I/O watchpoints.

---

## (f) Emulator: what it proves and what it cannot

`[emulator]` Proved here with the shipped classes/jar
(`tools/nikon-firmware-tools/Java/Emulator/batch_build/classes`,
`NikonEmulator.jar`) and the Java sources under
`.../Java/Emulator/src/main`:
1. `BTSTL`/`BTSTH`/`BORL`/`BORH`/`BANDL`/`BANDH`/`BEORL` semantics (exact
   source lines in §(a)); jshell checks, each starting from byte `0x00` at
   `0x5000010C`: `9180 BORH imm=8 -> P10C=0x80`,
   `9110 BORH imm=1 -> P10C=0x10`, `9088 BORL imm=8 -> P10C=0x08`,
   `81E0 BANDH imm=14 -> P10C=0x00` (mask `0xEF`),
   `8170 BANDH imm=7 -> P10C=0x00` (mask `0x7F`),
   `8078 BANDL imm=7 -> P10C=0x00` (mask `0xF7`),
   `8810 BTSTL imm=1 -> Z=1`, `8910 BTSTH imm=1 -> Z=1`.
2. The whole `0xE026A`-`0xE029E` copy/decision sequence (three cases in §(a)).
3. The FR pin-I/O register convention and the D5100 pin map (§(b.4)/(c)).

`[emulator]` **Limits.** The jshell harness used `FastMemory` (plain mapped RAM);
the `0x50000119` and `0x50000102` bytes were therefore ordinary memory bytes
with injected values — **no I/O ports were modelled in the harness**. It has no
REALOS kernel or tasks, no DMA, no external interrupts, no real flash, no SD
host, no USB, no camera. `ExpeedPinIoListener` models only 14 FR ports
(D5100-specific), not port `0x19`; 16/32-bit port loads/stores are explicitly
"not implemented"; `0x500003xx` has no listener at all. A disassembler's
`CALL @Rn` target annotation is a pairing heuristic, not proof; computed calls
and jumps, hardware vector fetches and unmodelled peripherals are never proof
of absence. The disassembly itself covers only `0xE0000`-`0xFFFFF` as `CODE:16`,
so data regions inside it are also decoded as instructions; the port-access
table lists what the bytes say, not what reaches hardware.

---

## (g) Explicit `[unknown]`s and what would settle them

| `[unknown]` | what would settle it |
|---|---|
| Which control/signal drives `0x50000119` bit 2 (the question) | `[camera]` USB memory read of `0x50000118`-`0x5000011B` while each control is held, first confirming the read command accepts I/O addresses; a clean pass of all controls (mode dial, shutter full/half, movie record, lens release, combinations) and the value at power-on; or a D3200 schematic/datasheet naming port `0x19` pin 2 |
| Bit 2 level at a normal power-on | `[camera]` same read, nothing pressed, at/after reset (the running camera read is `0xA4`, bit 2 = 1, `[camera]` from `docs/RESIDENT-CODE.md`) |
| Whether `0x50000219` really is the direction register for `0x50000119` on the D3200, and whether 1=output | `[code]`/`[emulator]` FR/Expeed datasheet or D3200 pin map; a camera experiment changing `0x50000219` and observing pin direction; a D3200-specific `EmulationFramework` pin configuration |
| Role of the `0x500003xx` register block (21 writes in resident) | `[code]` datasheet or emulator listener for that block; `[camera]` read/write experiments on `0x50000319`/`0x50000302` |
| Physical identity of the output `0x50000102` bit 7 (LED? chip select? power?) | `[code]` schematic/datasheet naming P2.7; `[camera]` force bit 7 with a USB memory write and measure the pin; `[emulator]` a D3200 pin interconnection for FR port 2 bit 7 |
| Which physical lamp is the `0x5000010C` bit-7 LED | `[code]` schematic; `[camera]` observe lamp during the resident slow/fast blink |
| Whether `0x50000119` bit 2 or `0x50000102` bit 7 is used by main/ramcode/the other CPU | `[code]` exhaustive base+offset scans by agents A/C; `[emulator]` kernel-capable run with I/O watchpoints |
| Whether the pin is latched/sampled only at reset, and the electrical effect of `STB 0x00` to `0x50000119` | `[code]` datasheet; `[camera]` read at power-on with/without the control held |
| Whether the recovery path (card task, flash routine) works end-to-end | `[emulator]` run with stubbed SD host and flash; `[camera]` a real reflash with stock `R830` (**flash risk**: erases the main program without confirmation) |

---

## Summary

`[code]` The resident image reads `0x50000119` exactly twice, both at reset:
`0xE0270` and `0xE0286`. `0xE0270`→`AND #4`→`LSL #5`→`STB` at `0xE027E`
copies bit 2 (`0x04`) to bit 7 (`0x80`) of `0x50000102`, writing the whole byte
(`0x80`/`0x00`). `[emulator]` A jshell run of the resident words confirms the
copy and the three outcomes: bit2=0 → `BEQ 0xE02A0`; bit2=1 with
`[0xDFFFC]=0xFFFFFFFF` → `BEQ 0xE02A0`; bit2=1 with `0x00040000` →
`JMP @R1` to `0x40000`.

`[code]` 117 port-block accesses were enumerated: 87 literal/annotated, 30
base+offset; no halfword/word access, no bit operation on `0x50000119` or
`0x50000102`. `[code]` `0x50000219` is written `0xF8` (`0xE0240`) and `0x79`
(`0xE0AA4`) in resident, `0x79` in main; bit 2 = 0 in all three.
`[emulator]` The FR pin-I/O model defines `0x500002xx` as config with
0=input/1=output, but it is D5100-specific with 14 ports, so port `0x19` is
unmodelled.

`[code]` `0x50000102` is only ever written (three `STB`s), never read; its
direction byte `0x50000202` is `0xC0`/`0xFC` (bit 7 = 1). `[code]` The doc's LED
is bit 7 of `0x5000010C` (blink loops `0xE256A`, `0xE2598` with delays 500 and
2000), a different byte — consistent.

`[unknown]` What drives bit 2 physically; what `0x50000102` bit 7 physically
drives; the role of `0x500003xx`; whether the direction-register convention
holds on the D3200. Settle with clean camera reads of `0x50000119` under every
control, the value at power-on, a schematic/datasheet, pin measurements while
forcing bit 7, and a D3200-specific emulator pin map. `[camera]` Stock running
camera reads `0xA4` (bit 2 = 1); movie record drives bit 7; no other tried
control changed it.

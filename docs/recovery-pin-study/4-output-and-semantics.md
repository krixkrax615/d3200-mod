# Agent D — output bit 7 of `0x50000102`, bit-operation semantics, and every consumer of bit 2

Trace date 2026-12-26. Read-only. **Only this file was created in the repo**; new harnesses
and scan scripts were compiled/created only in `%USERPROFILE%\AppData\Local\Temp\opencode\`:
`BitOpHarness.java`, `ResetCopyHarness.java`, `scan_access.py`, `scan_access2.py` [code].
No USB, SD card, build of the project, flash, commit or push [code].

Tags: **[code]** = read directly from the listed disassemblies or Java sources; **[emulator]** =
run of the nikon-firmware-tools FR simulation code; **[camera]** = camera observation reported
by the owner / in the listed docs; **[doc claim]** = statement in a project doc, not re-proven
here; **[unknown]** = not settled. No inferred cause or prediction is presented as an answer.
Computed calls are not proof of absence [code].

Sources scanned in full [code]: `d3200-b1-full.asm` (1,132,808 lines),
`resident.asm` (61,912 lines), `ramcode.asm` (18,795 lines);
`FrInstructionSet.java`, `FrStatement.java`, `ExpeedPinIoListener.java`, `FrIoPort.java`;
`docs/RESIDENT-CODE.md`, `docs/BOOT-AND-RECOVERY.md`, `docs/INPUT-CONTROLS-MAP.md`,
`docs/POWER-MANAGEMENT-MAP.md`, `docs/FIRMWARE-FULL-MAP.md` §10c/§10d, `docs/KERNEL-MAP.md`;
`tools/d3200-0104-patches.json`, `tools/fr-harness/*.java`.

---

## 1. Bit-operation semantics (part a)

### 1.1 Proven from `FrInstructionSet.java` [code]

All six instructions are `InstructionFormat.C` with encoding/mask pairs:
`BANDL 0x8000/0xFF00` (line 779), `BANDH 0x8100` (790), `BTSTL 0x8800` (853),
`BTSTH 0x8900` (865), `BORL 0x9000` (907), `BORH 0x9100` (918).
`FrStatement.decodeOperands()` case C (lines 91-95): `ri_rs_fs = opcode & 0xF`,
`imm = (opcode >> 4) & 0xF`, `immBitWidth = 4`, so `#u4` is the **4-bit immediate in bits
4..7 of the low opcode byte** and `Ri` is the low nibble. `fillInstructionMap()`
(lines 2292-2298) indexes `instructionMap[opcode16]`; e.g. `0x8820` = `BTSTL #0x2,@R0`,
`0x8840` = `BTSTL #0x4,@R0`, `0x9120` = `BORH #0x2,@R0` [code].

Every one of the six uses `context.memory.loadUnsigned8(context.cpuState.getReg(Ri))` —
**a single byte at the address held in `Ri`; never a halfword or word** [code]. All advance
`pc += 2` [code].

| instruction | exact operation on byte `b = mem8[Ri]` | flags | source lines |
|---|---|---|---|
| `BANDL #u4,@Ri` | `b = b & (0xF0 + imm)` = `b & (0xF0\|imm)`; clears selected **low-nibble** bits, high nibble untouched | `/* No change to NZVC */` | 779-788 |
| `BANDH #u4,@Ri` | `b = b & ((imm<<4) + 0x0F)` = `b & ((imm<<4)\|0x0F)`; clears selected **high-nibble** bits, low nibble untouched | no NZVC change | 790-799 |
| `BTSTL #u4,@Ri` | `result32 = b & imm`; byte unchanged. Comment: "testing 8 bits AND 0000xxxx is like testing only the lowest 4 bits AND xxxx" | `N = 0`; `Z = (result32 == 0) ? 1 : 0`; V, C untouched | 853-863 |
| `BTSTH #u4,@Ri` | `result32 = b & (imm << 4)`; byte unchanged | `N = (result32 & 0x80) >>> 7`; `Z = (result32 == 0)`; V, C untouched | 865-875 |
| `BORL #u4,@Ri` | `b = b \| imm` (low nibble) | no NZVC change | 907-916 |
| `BORH #u4,@Ri` | `b = b \| (imm << 4)` (high nibble) | no NZVC change | 918-927 |

`BEQ` (line 1777) is taken iff `Z == 1`; `BNE` (line 1792) iff `Z == 0` [code].
`AND Rj,Ri` (line 800) sets `Z = (result32 == 0)`, `N` from bit 31 [code].
`LSL #u4,Ri` (line 1634) shifts the 32-bit register left by `imm` and sets Z from the
64-bit result [code].

**Interpretation of `#u4` [code]:** the immediate is a **mask**, not a bit index. For
`BTSTL`/`BORL`/`BANDL`, `#0x2` means the value `0x02` = **bit 1** of the byte; bit 2 of a
byte is `0x04`, i.e. `#0x4` in `BTSTL`/`BORL`. For `BTSTH`/`BORH`/`BANDH`, `#0x2` means
`0x20` = **bit 5** of the byte ("bit 2 of the high nibble"). `docs/KERNEL-MAP.md` line 214
calls `BORH #0x4` "set bit 2" in a D5100 context — consistent only with high-nibble bit
numbering [doc claim]. `INPUT-CONTROLS-MAP.md` line 111 already calls the
`0x50000119` test at `0x18FD10` a test of **bit 1** [doc claim].

### 1.2 Emulator harness results [emulator]

`BitOpHarness.java` builds a `StatementContext` with `FrCPUState` and `FastMemory` (one
64 KiB page mapped at `0x50000000`, `0x50000119` written with a synthetic byte),
decodes each 16-bit opcode via `FrStatement.fillInstruction()`/`decodeOperands()` and calls
`SimulationCode.simulate()`. Flags were preloaded `N=Z=V=C=1` to expose which flags change.
Run against `batch_build/classes` (+ `lib/commons-lang3-3.1.jar`); the same results were
obtained with `batch_build/NikonEmulator.jar` [emulator].

```
BTSTL #0x2,@R0 op=0x8820 imm=2 in=0xA4 out=0xA4 N=0 Z=1 V=1 C=1 pc+=2
BTSTL #0x2,@R0 op=0x8820 imm=2 in=0xA0 out=0xA0 N=0 Z=1 V=1 C=1
BTSTL #0x4,@R0 op=0x8840 imm=4 in=0xA4 out=0xA4 N=0 Z=0 V=1 C=1
BTSTL #0x4,@R0 op=0x8840 imm=4 in=0xA0 out=0xA0 N=0 Z=1 V=1 C=1
BTSTH #0x2,@R0 op=0x8920 in=0xA4 (mask 0x20) N=0 Z=0 ; in=0x24 N=0 Z=0
BTSTH #0x8,@R0 op=0x8980 in=0xA4 (mask 0x80) N=1 Z=0 ; in=0x24 N=0 Z=1
BORL  #0x2,@R0 in=0x00 out=0x02 ; BORL  #0x4,@R0 in=0xA0 out=0xA4
BORH  #0x2,@R0 in=0x00 out=0x20 ; BORH  #0x4,@R0 in=0x00 out=0x40
BANDL #0x2,@R0 in=0xA7 out=0xA2 ; BANDL #0x4,@R0 in=0xA7 out=0xA4
BANDH #0x2,@R0 in=0xA7 out=0x27 ; BANDH #0x4,@R0 in=0xFF out=0x4F
```
(all bit-write ops: `N=Z=V=C=1` unchanged, i.e. no flags set) [emulator].

**This is the critical correction [emulator]:** with the camera byte `0x50000119 = 0xA4`
(bit 2 = `0x04` set, bit 1 = `0x02` clear) [camera], `BTSTL #0x2` gives `Z=1` — the same
as with `0xA0` (bit 2 clear). `BTSTL #0x4` distinguishes them (`Z=0` for `0xA4`, `Z=1`
for `0xA0`). So **`BTSTL #0x2` tests bit 1, not "bit 2"** [emulator]; the `#0x2` sites below
are **not consumers of bit 2** [code].

`ResetCopyHarness.java` re-ran the resident opcodes `0x0610` (`LDUB @R1,R0`), `0x8210`
(`AND R1,R0` with R1=0x04), `0xB450` (`LSL #5,R0`) and `0x1610` (`STB R0,@R1`) on a
synthetic byte [emulator]:
```
in=0xA4 -> R0 after AND=0x04, Z=0 -> after LSL=0x80 -> 0x50000102 = 0x80
in=0xA0 -> R0 after AND=0x00, Z=1 -> after LSL=0x00 -> 0x50000102 = 0x00
in=0x24 -> 0x80 ; in=0x00 -> 0x00 ; in=0xFF -> 0x80
```
[emulator]. Confirms the reset copy's mask is `0x04` (bit 2) and that it writes the whole
byte `0x80` or `0x00`, not only bit 7 [emulator].

**Limits of the emulator runs [emulator]:** the harness used plain `FastMemory` RAM; no
`ExpeedPinIoListener`, `FrIoPort`, front panel, interrupt controller or I/O peripheral was
attached. `ExpeedPinIoListener.NUM_PORT = 14` and is marked "D5100 specific", so port index
`0x19` (= 25) is not modelled by that listener at all [code]. The runs therefore prove only
**FR CPU instruction semantics and flag behaviour**; they do **not** prove what a hardware
port does, any pin-mux assignment, any electrical level, or any effect on the camera
[emulator]. The value `0xA4` used as input is a camera-reported value [camera], fed to the
instruction simulator as a synthetic byte [emulator].

---

## 2. Output bit 7 of `0x50000102` (part b)

### 2.1 Access catalogue — [code] exhaustive static scan

Method [code]: (i) literal scan of all three disassemblies for `0x50000102`,
`0x50000202`, `0x50000302` and for `LDI:32 #0x50000100` bases; (ii) a linear
register-tracking scan (`scan_access.py`) over all 1.21 M parsed lines handling
`LDI:32/LDI:8/LDI:20`, `MOV`, `ADD #imm` and memory operands `@Ri`, `@(R14,disp8)`,
`@(R13,Rj)` for byte/halfword/word sizes, flagging any access covering
`0x50000100`–`0x50000103`. Two apparent "hits" (`0x169452`, `0x16945A`,
`BORL #0x2,@R2`) were checked by hand and are **false positives** of linear tracking
across mutually exclusive branches: `R2 = 0x50000100` at `0x1693B8`, then exactly one
`ADD #0x1,R2` (`0x169418` or `0x169450`/`0x169458`) executes, so the real target is
`0x50000101` [code]. No halfword/word access covering `0x50000102` was found [code].
The linear tracking is a heuristic: it ignores branches, so apparent hits on other
port bytes can also be branch-merge artefacts (e.g. `0x800814B6 BORH #0x8,@R0`
was reported as `0x50000118` but actually uses `R9=0x50000100` with `ADD #0xC,R0`
at `0x800814B4`, i.e. `0x5000010C`; the `0x123Dxx`/`0x1243xx` apparent
`0x5000011A` hits likewise come from accumulated `ADD #0xD,R8` across mutually
exclusive branches) [code]. Every candidate potentially covering `0x50000102`
was checked by hand as above [code].

**Every access to `0x50000102` itself [code]:**

| file | address | instruction | value written |
|---|---|---|---|
| main | `0x40628` | `LDI:32 #0x50000102,R0` | — (address load) |
| main | `0x4062E` | `LDI:8 #0x00,R1` | 0x00 |
| main | `0x40630` | `STB R1,@R0 ; 0x50000102` | **0x00** |
| resident | `0xE024C` | `LDI:32 #0x50000102,R0` | — |
| resident | `0xE0252` | `LDI:8 #0x00,R1` | 0x00 |
| resident | `0xE0254` | `STB R1,@R0 ; 0x50000102` | **0x00** |
| resident | `0xE026A`–`0xE027E` | `LDI:32 #0x50000119,R1; LDUB @R1,R0; LDI:8 #0x04,R1; AND R1,R0; LSL #5,R0; LDI:32 #0x50000102,R1; STB R0,@R1` | **0x80 if `0x50000119` bit 2 = 1, else 0x00** [emulator] |
| resident | `0xE08B2`/`0xE08B8` | `LDI:32 #0x50000102,R0; LDI:8 #0x00,R1` | 0x00 |
| resident | `0xE08BA` | `STB R1,@R0 ; 0x50000102` | **0x00** |
| ramcode | — | no access | — |

No **read** (`LDUB`/`LD`/`LDUH`/bit test) of `0x50000102` was found in any of the three
disassemblies [code]. It is write-only in these images [code]. Computed calls and runtime
descriptor tables are not proof of absence [code] (see §5).

Related configuration bytes for the same port index (0x02) [code]:

| address | main | resident early | resident later | meaning |
|---|---|---|---|---|
| `0x50000202` | `0xFC` (`0x40632/0x40638/0x4063A`) | `0xC0` (`0xE0256/0xE025C/0xE025E`) | `0xFC` (`0xE08BC/0xE08C2/0xE08C4`) | "direction"/function row [doc claim]; bit 7 = 1 in both values |
| `0x50000302` | `0xC3` (`0x4063C/0x40642/0x40644`) | `0x03` (`0xE0260/0xE0266/0xE0268`) | `0xC3` (`0xE08C6/0xE08CC/0xE08CE`) | "per-pin enable" row [doc claim] |
| `0x50000502` | halfword 0 (`STH R1,@R0` at `0x40242`, R1=0) | — | — | "edge/mode" row [doc claim] |

`FrIoPort.setFunctionRegister()` (`FrIoPort.java` lines 37-52) uses each bit of the
`0x50000200+N` function register to select output (`bit=1`) or input (`bit=0`) for that
pin, labelled D5100-specific [emulator]. If that model applies to this body, bit 7 of
`0x50000202` = 1 makes **`0x50000102` bit 7 an output pin** [emulator]. The register
`0x50000300+N` is not handled by `ExpeedPinIoListener` at all (only the value and config
rows are, lines 34-38, 70-73) [code]; what `0x50000302 = 0xC3` enables is [unknown].

### 2.2 Who else touches it [code]

Besides `0xE026A`–`0xE027E`, the only direct writers are the three boot/initialisation
`STB` instructions `0x40630` (main), `0xE0254` and `0xE08BA` (resident), each writing
`0x00` [code]. Nothing in `ramcode.asm` (the resident RAM tasks, run from `0x800813D0`)
reads or writes `0x50000102` [code]. A generic pin layer exists (`0x19F060` write-pin,
`0x19F096` inverted write, `0x19F0CC` read-pin) which computes `0x50000100 + (R4>>4)` and
bit `(R4 & 0xF)`, so spec `0x27` would address `0x50000102` bit 7 [code]; no static caller
passes `0x27` near those primitives (7 call sites to `0x19F060`, 1 to `0x19F0CC`; the
latter is descriptor-driven) [code], but descriptor-driven/table-driven calls are **not
proof of absence** [code].

### 2.3 What that output drives — [unknown]

No code in the three disassemblies names the pin, and no datasheet, pin-mux manual,
schematic or camera pin measurement is available in this trace [unknown]. The code shows
only: a port-value byte at `0x50000100+2`, configured as output by the `0x50000202` row,
set to `0x80` exactly when `0x50000119` bit 2 reads 1 at reset and cleared to `0x00` by
three init writes [code]/[emulator]. Whether it is an LED, chip select, power latch, clock
line, or anything else is **[unknown]** [code]. No power-gate/clock-gate register block was
identified in `docs/POWER-MANAGEMENT-MAP.md` §6 / `docs/FIRMWARE-FULL-MAP.md` §10d
[doc claim]; the `0x500001xx/02xx/03xx` file is described as "mask/priority rows [guess],
not proven clock gates" [doc claim]. **What would settle it:** an SoC/register manual or
board schematic giving the pin function for port 2 pin 7; or a camera-side observation of
that physical pin (logic level / connected load) while reset runs with bit 2 high vs low;
or an emulator run with that pin wired to a modelled peripheral (no such model exists here)
[unknown].

### 2.4 `0x5000010C` and a possible relationship [code]

`docs/RESIDENT-CODE.md` line 97 says the LED is bit 7 of `0x5000010C` [doc claim].
Disassembly backs the bit pattern [code]: the resident LED task at `0x80081968` in
`ramcode.asm` computes `R5=0x50000100`, `ADD #0xC,R0` and toggles `BORH #0x8,@R0`
(`0x80081984`, sets bit 7 = `0x80`) / `BANDH #0x7,@R0` (`0x80081994`, mask `0x7F`,
clears bit 7) around `INT #0x40` delay calls; boot writes `0x10` to `0x5000010C` at
`0x40748` (`LDI:8 #0x10,R1` at `0x40746`) [code]. Across the three files there are
90 (main), 38 (resident) and 36 (ramcode) lines containing `0x5000010C`; mnemonics are
`LDI:32 #0x5000010C,R0` (44/19/18), `BORH #0x8` (7/1/1), `BANDH #0x7` (14/4/4),
`BORH #0x1` (8/6/6), `BANDH #0xE` (4/3/3), `STB` (5/5/4), plus a few low-nibble ops
[code].

**No relationship between `0x50000102` bit 7 and `0x5000010C` bit 7 is proven** [code]:
they are distinct bytes of the same port-value row, addressed by different `LDI:32`
constants, with separate sets of writers; no instruction reads one and writes the other,
and no shared driver/consumer links them [code]. Whether they are electrically related on
the board is **[unknown]** [unknown]; settling needs the hardware manual or a camera pin
measurement [unknown]. Note `docs/POWER-MANAGEMENT-MAP.md` §6.1 and
`docs/INPUT-CONTROLS-MAP.md` §1.2 explicitly record that "watchdog vs LED" for
`0x5000010C` is not proven [doc claim].

---

## 3. Every consumer of bit 2 and what behaviour depends on it (part c)

### 3.1 The reset copy and reset branch — the only proven consumers of bit 2 [code]

`resident.asm` `0xE026A`–`0xE029E` [code]:
```
000E026A  LDI:32 #0x50000119,R1
000E0270  LDUB   @R1,R0        ; 0x50000119
000E0272  LDI:8  #0x04,R1
000E0274  AND    R1,R0         ; mask 0x04 = bit 2, sets Z
000E0276  LSL    #5,R0         ; 0x04 -> 0x80
000E0278  LDI:32 #0x50000102,R1
000E027E  STB    R0,@R1        ; 0x50000102 = 0x80 or 0x00
000E0280  LDI:32 #0x50000119,R1
000E0286  LDUB   @R1,R0        ; second read
000E0288  LDI:8  #0x04,R1
000E028A  AND    R1,R0         ; mask 0x04, sets Z again
000E028C  BEQ    0x000E02A0    ; Z=1 (bit 2 = 0) -> stay in resident
000E028E  LDI:20 #0xDFFFC,R0
000E0292  LD     @R0,R1        ; 0x000DFFFC
000E0294  LDI:32 #0xFFFFFFFF,R0
000E029A  CMP    R0,R1
000E029C  BEQ    0x000E02A0    ; also stay if [0xDFFFC] == 0xFFFFFFFF
000E029E  JMP    @R1           ; else jump to [0xDFFFC]
```
[code]. With `AND`'s Z semantics [code] and `BEQ` on `Z==1` [code], plus the emulator
results of §1.2 [emulator]:

- **bit 2 = 0**: `0x50000102` = `0x00`; `BEQ 0xE028C` **taken** → `0xE02A0`, resident stays
  in control [code]/[emulator].
- **bit 2 = 1**: `0x50000102` = `0x80`; `BEQ` **not taken** → `0xE028E`; then
  `[0xDFFFC] == 0xFFFFFFFF` → `BEQ 0xE02A0` taken (stay), else `JMP @R1` to the value in
  `[0xDFFFC]` [code]. `docs/RESIDENT-CODE.md` gives the stock value `0x00040000`
  [doc claim]. `0xE02A0` onwards configures chip-select registers (`0x40070040`,
  `0x40170040`, `0x40071000`) [code]; the copy blocks and the three REALOS tasks that
  follow are documented in `docs/RESIDENT-CODE.md` §1 [doc claim].

These are the **only** two static instructions in the three disassemblies that isolate
`0x04` from `0x50000119` [code]; no `BTSTL #0x4`/`BTSTH` test of that port byte exists,
and no halfword/word access covers `0x50000119` [code].

### 3.2 The `BTSTL #0x2` sites: they consume **bit 1**, not bit 2 [emulator]

`BTSTL #0x2` (opcode `0x8820`, mask `0x02`) appears **12** times, all in main, all with
`LDI:32 #0x50000119,R0` immediately before (±6 bytes) [code]. The context brief listed 10;
the two `0x3BB65A`/`0x3BB686` sites add `0x3BB660` and `0x3BB68C` [code]. Also present:
one `BORH #0x2,@R0` at `0x24D77A` (opcode `0x9120`, sets `0x20` = **bit 5**, not bit 1
or 2) [code]/[emulator], and the boot init `STB R1,@R0` at `0x4086A` writing `0x00` to
`0x50000119` (`LDI:8 #0x00,R1` at `0x40868`) [code].

Branch table [code] + flag semantics [emulator]. `bit1=0` → `Z=1`; `bit1=1` → `Z=0`.
`BEQ` is taken on `Z=1`, `BNE` on `Z=0` [code]. **Changing bit 2 (`0x04`) changes none of
these outcomes** [emulator], so for "bit 2 = 0 vs 1" the answer for every row is: no
difference [emulator].

| site | branch | target | bit 1 = 0 (Z=1) | bit 1 = 1 (Z=0) | downstream |
|---|---|---|---|---|---|
| `0x18FD16` | `E204 BEQ 0x18FD22` | `0x18FD22` | BEQ taken → `0x18FD22` | BEQ not taken → `0x18FD1A`/`0x18FD20` `JMP 0x18FE96` | [unknown] |
| `0x19059C` | `E344 BNE 0x190628` | `0x190628` | BNE not taken → `0x1905A0` | BNE taken → `0x190628` | [unknown] |
| `0x1905DE` | `E323 BNE 0x190628` | `0x190628` | → `0x1905E2` | → `0x190628` | [unknown] |
| `0x190686` | `E31C BNE 0x1906C2` | `0x1906C2` | → `0x19068A` | → `0x1906C2` | [unknown] |
| `0x191452` | `E30B BNE 0x19146C` | `0x19146C` | → `0x191456` | → `0x19146C` | [unknown] |
| `0x1915C8` | `E30B BNE 0x1915E2` | `0x1915E2` | → `0x1915CC` | → `0x1915E2` | [unknown] |
| `0x191B18` | `E31B BNE 0x191B52` | `0x191B52` | → `0x191B1C` | → `0x191B52` | [unknown] |
| `0x191C30` | `E31B BNE 0x191C6A` | `0x191C6A` | → `0x191C34` | → `0x191C6A` | [unknown] |
| `0x191CE0` | `E31B BNE 0x191D1A` | `0x191D1A` | → `0x191CE4` | → `0x191D1A` | [unknown] |
| `0x193EF4` | `E31C BNE 0x193F30` | `0x193F30` | → `0x193EF8` | → `0x193F30` | [unknown] |
| `0x3BB660` | `E31B BNE 0x3BB69A` | `0x3BB69A` | → `0x3BB664` | → `0x3BB69A` | [unknown] |
| `0x3BB68C` | `E305 BNE 0x3BB69A` | `0x3BB69A` | → `0x3BB690` | → `0x3BB69A` | [unknown] |

The camera-reported running value `0xA4` has bit 1 = 0 and bit 2 = 1 [camera]; `0x24`
(movie record pressed) also has bit 1 = 0, bit 2 = 1 [camera]. Therefore, *if* those bytes
were the ones read, `Z=1` at all 12 sites and the `BEQ`/`BNE` outcomes are the "bit 1 = 0"
column [emulator] + [camera]. Which function each site belongs to, and what the branch
ultimately does, is **[unknown]** [unknown]: the surrounding code reads RAM bytes such as
`0x9D263971`, `0x9D2645BB`, `0x9D25D210`, `0x9D1BBDC6`, uses `BTSTH #0x8` on RAM flags,
and calls `0x1078DC`, `0x24D5CA`, `0x24D4B2` etc. [code], but no name/effect is proven
[unknown].

### 3.3 ±16-instruction dumps for four sites [code]

`0x18FD16` (verbatim ±16 instructions, site in the middle):
```
0018FCEA  C395           LDI:8   #0x39,R5
0018FCEC  978C           EXTSB   R12
0018FCEE  1F40           INT     #0x40
0018FCF0  2FF0           LD      @(R14,-0x004),R0
0018FCF2  C101           LDI:8   #0x10,R1
0018FCF4  AA10           CMP     R1,R0
0018FCF6  F302           BNE:D   0x0018FCFC
0018FCF8  C014            LDI:8  #0x01,R4
0018FCFA  C004           LDI:8   #0x00,R4
0018FCFC  9F90           LEAVE
0018FCFE  9720           RET
0018FD00  8FC0           STM1    (R8,R9)
0018FD02  1781           ST      RP,@-R15
0018FD04  9F88 9D25 CE84 LDI:32  #0x9D25CE84,R8
0018FD0A  9F89 9D26 36F9 LDI:32  #0x9D2636F9,R9
0018FD10  9F80 5000 0119 LDI:32  #0x50000119,R0
0018FD16  8820           BTSTL   #0x2,@R0          ; 0x50000119
0018FD18  E204           BEQ     0x0018FD22
0018FD1A  9F8C 0018 FE96 LDI:32  #0x0018FE96,R12
0018FD20  970C           JMP     @R12          ; 0x0018FE96
0018FD22  9B00 038C      LDI:20  #0x0038C,R0
0018FD26  A680           ADD     R8,R0
0018FD28  8980           BTSTH   #0x8,@R0
0018FD2A  E304           BNE     0x0018FD34
0018FD2C  9F8C 0018 FE96 LDI:32  #0x0018FE96,R12
0018FD32  970C           JMP     @R12          ; 0x0018FE96
0018FD34  9B0D 0414      LDI:20  #0x00414,R13
0018FD38  0280           LDUB    @(R13,R8),R0
0018FD3A  A800           CMP     #0x0,R0
0018FD3C  E204           BEQ     0x0018FD46
0018FD3E  9F8C 0018 FE96 LDI:32  #0x0018FE96,R12
0018FD44  970C           JMP     @R12          ; 0x0018FE96
0018FD46  9B0D 0420      LDI:20  #0x00420,R13
```

`0x19059C` (verbatim ±16 instructions, site in the middle):
```
00190570  9F8C 0024 D4B2 LDI:32  #0x0024D4B2,R12
00190576  9F1C           CALL:D  @R12          ; 0x0024D4B2
00190578  1300            ST     R0,@(R15,0x00)
0019057A  A804           CMP     #0x0,R4
0019057C  E255           BEQ     0x00190628
0019057E  A419           ADD     #0x1,R9
00190580  AAB9           CMP     R11,R9
00190582  EA09           BLT     0x00190596
00190584  C294           LDI:8   #0x29,R4
00190586  9F85 0200 0000 LDI:32  #0x02000000,R5
0019058C  CD0C           LDI:8   #0xD0,R12
0019058E  978C           EXTSB   R12
00190590  1F40           INT     #0x40
00190592  9FA0           NOP
00190594  E049           BRA     0x00190628
00190596  9F80 5000 0119 LDI:32  #0x50000119,R0
0019059C  8820           BTSTL   #0x2,@R0          ; 0x50000119
0019059E  E344           BNE     0x00190628
001905A0  9B00 038C      LDI:20  #0x0038C,R0
001905A4  A6A0           ADD     R10,R0
001905A6  8980           BTSTH   #0x8,@R0
001905A8  E23F           BEQ     0x00190628
001905AA  9F8C 9D26 3971 LDI:32  #0x9D263971,R12
001905B0  06C0           LDUB    @R12,R0          ; 0x9D263971
001905B2  A800           CMP     #0x0,R0
001905B4  E2D5           BEQ     0x00190560
001905B6  9F8C 9D26 45BB LDI:32  #0x9D2645BB,R12
001905BC  06C0           LDUB    @R12,R0          ; 0x9D2645BB
001905BE  C004           LDI:8   #0x00,R4
001905C0  B050           LSR     #5,R0
001905C2  A830           CMP     #0x3,R0
001905C4  E206           BEQ     0x001905D2
001905C6  9F80 9D26 45BD LDI:32  #0x9D2645BD,R0
```

`0x191452` (verbatim ±16 instructions, site in the middle):
```
00191420  F063           BRA:D   0x001914E8
00191422  C014            LDI:8  #0x01,R4
00191424  9F8C 0019 3BEA LDI:32  #0x00193BEA,R12
0019142A  971C           CALL    @R12          ; 0x00193BEA
0019142C  A864           CMP     #0x6,R4
0019142E  E322           BNE     0x00191474
00191430  9F8C 9D31 EA3C LDI:32  #0x9D31EA3C,R12
00191436  04C0           LD      @R12,R0          ; 0x9D31EA3C
00191438  9F8C 9D31 EA38 LDI:32  #0x9D31EA38,R12
0019143E  04C1           LD      @R12,R1          ; 0x9D31EA38
00191440  C004           LDI:8   #0x00,R4
00191442  A610           ADD     R1,R0
00191444  9B01 03E8      LDI:20  #0x003E8,R1
00191448  AA10           CMP     R1,R0
0019144A  EB10           BGE     0x0019146C
0019144C  9F80 5000 0119 LDI:32  #0x50000119,R0
00191452  8820           BTSTL   #0x2,@R0          ; 0x50000119
00191454  E30B           BNE     0x0019146C
00191456  9B0D 038F      LDI:20  #0x0038F,R13
0019145A  0290           LDUB    @(R13,R9),R0
0019145C  A810           CMP     #0x1,R0
0019145E  E206           BEQ     0x0019146C
00191460  9B0D 0412      LDI:20  #0x00412,R13
00191464  0290           LDUB    @(R13,R9),R0
00191466  A800           CMP     #0x0,R0
00191468  E301           BNE     0x0019146C
0019146A  C014           LDI:8   #0x01,R4
0019146C  A804           CMP     #0x0,R4
0019146E  E302           BNE     0x00191474
00191470  F03B           BRA:D   0x001914E8
00191472  C014            LDI:8  #0x01,R4
00191474  9B0D 038E      LDI:20  #0x0038E,R13
00191478  0290           LDUB    @(R13,R9),R0
```

`0x3BB660` (verbatim ±16 instructions, site in the middle):
```
003BB630  971C           CALL    @R12          ; 0x0041E322
003BB632  A804           CMP     #0x0,R4
003BB634  E305           BNE     0x003BB640
003BB636  9F80 9D26 44A1 LDI:32  #0x9D2644A1,R0
003BB63C  8920           BTSTH   #0x2,@R0          ; 0x9D2644A1
003BB63E  E2C2           BEQ     0x003BB5C4
003BB640  9F90           LEAVE
003BB642  0781           LD      @R15+,RP
003BB644  9720           RET
003BB646  1708           ST      R8,@-R15
003BB648  1781           ST      RP,@-R15
003BB64A  9F88 9D25 CE84 LDI:32  #0x9D25CE84,R8
003BB650  9F80 9D1B BDC6 LDI:32  #0x9D1BBDC6,R0
003BB656  8840           BTSTL   #0x4,@R0          ; 0x9D1BBDC6
003BB658  E220           BEQ     0x003BB69A
003BB65A  9F80 5000 0119 LDI:32  #0x50000119,R0
003BB660  8820           BTSTL   #0x2,@R0          ; 0x50000119
003BB662  E31B           BNE     0x003BB69A
003BB664  9B0D 038F      LDI:20  #0x0038F,R13
003BB668  0280           LDUB    @(R13,R8),R0
003BB66A  A800           CMP     #0x0,R0
003BB66C  E316           BNE     0x003BB69A
003BB66E  C014           LDI:8   #0x01,R4
003BB670  9F8C 0010 78DC LDI:32  #0x001078DC,R12
003BB676  9F1C           CALL:D  @R12          ; 0x001078DC
003BB678  C075            LDI:8  #0x07,R5
003BB67A  E005           BRA     0x003BB686
003BB67C  9F8C 0024 D5CA LDI:32  #0x0024D5CA,R12
003BB682  9F1C           CALL:D  @R12          ; 0x0024D5CA
003BB684  C014            LDI:8  #0x01,R4
003BB686  9F80 5000 0119 LDI:32  #0x50000119,R0
003BB68C  8820           BTSTL   #0x2,@R0          ; 0x50000119
003BB68E  E305           BNE     0x003BB69A
```

### 3.4 Other conditionals around this port [code]

- `0x24D77A` `BORH #0x2,@R0 ; 0x50000119` sets `0x20` (bit 5) [code]/[emulator]; it is
  between two `CALL:D @R12` with `R12=0x24D5CA` and `R4=1` [code]. No conditional on bit 2
  there [code].
- `0xE0232` `BTSTL #0x1,@R0 ; 0x50000001` / `0xE0234 BEQ 0xE0238` / `0xE0236 BANDL #0xE,@R0`
  and the same trio in main at `0x40284`/`0x40286`/`0x40288` is a **different** reset input
  (bit 0 of `0x50000001` = mask `0x01`), not bit 2 of `0x50000119` [code]/[emulator].
- The resident card task (`0x800814B6 BORH #0x8,@R0`) and resident `0xE2632`/
  `0xE26C8` operate on `0x5000010C` bit 7 via `R9=0x50000100` plus `ADD #0xC,R0`
  [code]; `0x5000011A` is written `0x00` at boot (`0x40888`, `0xE0AB8`) with
  `0x5000021A=0x0F`, `0x5000031A=0x00` [code]. The linear register tracker
  reported other `0x5000011A` bit ops, but these are branch-merge artefacts
  (§2.1), not proven accesses [code]. None of these is a consumer of
  `0x50000119` bit 2 [code].
- `0x19F254` tests `0x5000010B` bit 2 in `docs/POWER-MANAGEMENT-MAP.md` §5.1 [doc claim];
  that is a different port byte [code].
- No `BTSTL #0x4`, `BTSTH` with mask `0x40`, `AND #0x4` or `CMP #0x4` on
  `0x50000119` was found outside `0xE0274`/`0xE028A` [code]. Computed/table-driven
  tests cannot be excluded [code].

---

## 4. What physical control or signal could drive bit 2 (part d)

### 4.1 Code-only facts [code]

- `0x50000219` is written `0xF8` by resident init `0xE0238`/`0xE023E`/`0xE0240`, and
  `0x79` by resident `0xE0A9C`/`0xE0AA2`/`0xE0AA4` and by main
  `0x4086C`/`0x40872`/`0x40874` [code]. Bit 2 (`0x04`) is **0 in both values** [code].
  `docs/INPUT-CONTROLS-MAP.md` line 86 and `docs/RESIDENT-CODE.md` line 39 call
  `0x50000200+N` the direction row [doc claim]; `FrIoPort.setFunctionRegister()` maps
  `bit=1` to output, `bit=0` to input (D5100-specific model) [emulator]. So bit 2 of
  `0x50000119` is an **input pin**, if that interpretation holds for this body [emulator].
  `0x50000319` is written `0x00` at `0xE024A` and `0xE0AAE` (resident) and `0x4087E`
  (main) [code]; bit 2 = 0 there too; its meaning is [unknown] (docs call
  `0x50000300+N` "per-pin enable" [doc claim]; the emulator's pin listener does not
  implement that row [code]). No `0x50000519` reference exists in any of the three
  disassemblies [code], so no per-port "edge/mode" entry for this port was found [code].
- `0x50000119` itself is initialised to `0x00` by `STB` at `0xE0A9A` (resident) and
  `0x4086A` (main) [code]. Neighbour ports: `0x50000118` = `0x00` (`0xE0A7C`, `0x4084C`),
  `0x50000218` = `0x3F`, `0x50000318` = `0x3F`, `0x5000011A` = `0x00`,
  `0x5000021A` = `0x0F`, `0x5000031A` = `0x00` [code].
- Bit 7 of `0x50000119` is driven by the movie-record button: camera reads `0xA4` with
  nothing held and `0x24` on movie record [camera]/[doc claim]. Bit 2 = `0x04` stayed set
  in every reported read; bit 1 stayed clear [camera]/[doc claim]. Bit 5 (`0x20`) is set
  by `BORH #0x2` at `0x24D77A` [code]/[emulator] and is present in `0xA4`/`0x24`
  [camera] — no causal link between that code and the camera value is proven [code].
- The generic pin layer (`0x19F0CC`) computes `0x50000100 + (R4>>4)` and masks
  `1<<(R4 & 0xF)`; spec `0x192` would read port `0x19` bit 2 [code]. Its only call site
  `0x19EFFE` is inside descriptor-driven routine `0x19EF3C`, which loads pin specs from
  descriptor fields (`LDUB @(R13,R8)` at `0x19EFF4` etc.) and configures
  `0x50000200+port` [code]; `0x19EF3C`/`0x19EE9E` are installed as function pointers at
  `0x19EE28`/`0x19EE1E`, i.e. runtime-dispatched [code]. No static caller with `0x192`
  and no `#0x192` immediate near these primitives was found [code]; computed calls are
  not proof of absence [code]. `tools/fr-harness/WatchProof.java` case `PIN` runs
  `0x19F0CC` and watches `0x50000000-0x50000400` [code]; `docs/FIRMWARE-FULL-MAP.md`
  §10c/§10e records that this run produced 1 read of `0x50000100` at PC `0x19F0DE`
  [doc claim].
- `docs/INPUT-CONTROLS-MAP.md` §1.2 records **no** key-scan matrix, key-map table over
  pin specs, debounce/quadrature routine, or input task/ISR, and §5 ranks "the
  acquisition layer" and "bit→button names" as unknowns [doc claim]. The key-code space
  (32-bit one-hot flags dispatched at `0x3706C6`/`0x110194`) has no proven producer from
  hardware bits [doc claim]. `docs/FIRMWARE-FULL-MAP.md` §10e repeats that "proven input
  hardware: essentially none" [doc claim]. No power-on key-state check involving
  `0x50000119` bit 2 was found outside the resident reset code [code].

### 4.2 Verdict [unknown]

**Which button or signal drives bit 2 of `0x50000119` is [unknown]** [unknown], consistent
with `docs/RESIDENT-CODE.md` lines 18, 126 and 138-139 [doc claim]. Nothing in the three
disassemblies or the listed docs names that pin's source [code]/[doc claim].

What would settle it [unknown]:
1. Camera USB memory read of `0x50000119` with the main program running while **each**
   control is held (untried: a clean pass of all controls, full shutter press, mode dial,
   lens release, combinations, and the value at power-on), first confirming the read
   command accepts I/O addresses and noting that side effects of reading that address
   were not checked [doc claim]. **No USB was used or is available in this trace** [code].
2. SoC datasheet / pin-mux register manual or board schematic giving the function of
   port `0x19` pin 2 [unknown].
3. Emulator run of the reset path (`0xE0000`) with a full I/O-port/front-panel model
   (the available `ExpeedPinIoListener` covers only 14 D5100 ports, so port 0x19 is
   absent) [emulator], plus a trace of descriptor-driven `0x19F0CC` calls [unknown].

---

## 5. Explicit unknowns and settling traces

| # | unknown | what would settle it | evidence |
|---|---|---|---|
| 1 | **Which button/signal drives bit 2 of `0x50000119`** | camera USB byte read `0x50000119` while each control is held; power-on value; SoC pin-mux manual; emulator with front-panel model. No USB here | [unknown], [doc claim] |
| 2 | Bit 2 level at normal power-on (only the *running* camera value `0xA4` is known) | same camera read at power-on / reset-time capture | [unknown], [camera] |
| 3 | What `0x50000102` bit 7 physically drives (LED / CS / power / clock) | SoC register manual, schematic, or camera observation of the pin while bit 2 is high vs low; emulator with a modelled peripheral | [unknown] |
| 4 | Whether `0x50000102` bit 7 relates to `0x5000010C` bit 7 | same hardware docs / camera pin measurement; no code link found | [unknown], [code] |
| 5 | Meaning of `0x50000219` (`0x79`/`0xF8`) and `0x50000319` (`0x00`) on this body | hardware manual; or emulator run with these registers wired to a port model for D3200 (the present model is D5100, 14 ports) | [unknown], [emulator] |
| 6 | Whether any computed/table-driven code (descriptor pin specs, `CALL @R12`, runtime handler tables) reads bit 2 or writes `0x50000102` | full emulator run with the decoded image and a pin/access listener logging every `0x50000119`/`0x50000102` access; static computed-call analysis is not proof of absence | [unknown], [code] |
| 7 | Downstream behaviour of the 12 `BTSTL #0x2` sites (function names/effects) | named-function recovery or emulator run of those routines with a seeded state; only branch targets are proven | [unknown], [code] |
| 8 | What `BORH #0x2` at `0x24D77A` (bit 5 of `0x50000119`) controls | camera observation of that pin, or a datasheet for port 0x19 pin 5 | [unknown] |
| 9 | Whether `0x5000010C` bit 7 is an LED or watchdog | already flagged in `docs/POWER-MANAGEMENT-MAP.md` §6.1 and `docs/INPUT-CONTROLS-MAP.md` §1.2; runtime read-only observation | [doc claim], [unknown] |

---

## 6. Summary (≤300 words)

**[code]** `FrInstructionSet.java` proves all six bit ops act on **one byte** at `@Ri`, with
4-bit immediate `imm=(opcode>>4)&0xF`. `BTSTL` = `byte & imm`, `N=0`, `Z=(result==0)`;
`BTSTH` = `byte & (imm<<4)`, `N` = bit 7 of that result, `Z=(result==0)`;
`BORL`/`BORH`/`BANDL`/`BANDH` OR/AND low/high nibbles and change **no** flags.
**[emulator]** Synthetic runs (`FastMemory` byte at `0x50000119`, no I/O peripherals) show
`BTSTL #0x2` on `0xA4` and `0xA0` both give `Z=1`, while `BTSTL #0x4` gives `Z=0`/`Z=1`,
and `BORH #0x2` sets `0x20`. So **`#0x2` = bit 1, not bit 2**; `BORH #0x2` = bit 5.
**[code]** The only proven consumers of **bit 2 (`0x04`)** are `0xE0274` and `0xE028A` in
resident reset. **[emulator]** The copy `AND #0x04; LSL #5; STB` writes `0x80` to
`0x50000102` for `0xA4` and `0x00` for `0xA0`. **[code]** With bit 2 = 0, `BEQ 0xE028C`
is taken (resident stays); with bit 2 = 1 the `[0xDFFFC]` check decides.
**[code]** The 12 `BTSTL #0x2` sites (plus `BORH #0x2` at `0x24D77A`) are **not** bit-2
consumers; their branches depend only on bit 1; downstream behaviour **[unknown]**.
**[code]** `0x50000102` has four writers: `0x40630`, `0xE0254`, `0xE08BA` (all `0x00`) and
`0xE027E` (`0x80`/`0x00`); no readers; `0x50000202` = `0xFC`/`0xC0` (bit 7 = output per
the D5100 emulator model **[emulator]**). `[unknown]` what that pin drives, whether it
relates to `0x5000010C` bit 7 (LED **[doc claim]**), and **which button or signal drives
bit 2** (still **[unknown]** per `docs/RESIDENT-CODE.md`). **[unknown]** Settling traces:
hardware pin-mux manual/schematic, camera pin observation, a clean USB pass of all controls
(no USB here), and an emulator run with a real port/front-panel model; computed calls are
not proof of absence.

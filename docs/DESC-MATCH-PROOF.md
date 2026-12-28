# Descriptor-match proof: reaching `0x71B06` and `0x71C6E` in the real `decode_cc` loop

**Date:** 2026-12-26. **Item 1 of 4.** Read-only emulator experiment on the *stock* decoded image
`decoded-d3200/b830104a.bin` (mem addr = file offset + `0x40000`, ROM data big-endian).

Files created as deliverables (the only two source/doc files written by this experiment;
`javac` additionally emits `tools/fr-harness/DescMatchProof.class` into the supplied `-d` directory):

- `tools/fr-harness/DescMatchProof.java` (Java harness, copied setup from `DecodeLoopProof.java`)
- `docs/DESC-MATCH-PROOF.md` (this file)

No firmware patch, image build, flash, SD card, USB, commit or push was performed. All stubs and
crafted state live in `DebuggableMemory` inside the emulator process only `[code]`.

Build/run (PowerShell), as supplied:

```
$jar="%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\batch_build\NikonEmulator.jar"
$libs="%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\lib\*"
$cp="%USERPROFILE%\Projects\d3200-mod\tools\fr-harness;$jar;$libs"
javac -cp "$jar;$libs" -d "%USERPROFILE%\Projects\d3200-mod\tools\fr-harness" `
  "%USERPROFILE%\Projects\d3200-mod\tools\fr-harness\DescMatchProof.java"
java -cp $cp DescMatchProof "<image>"
```

With no `<mode>` argument the harness runs all five modes (`DIAG`, `BYTE`, `FIXED`, `MISMATCH`,
`REARM`) in one report; a second argument runs one mode. Each mode gets a fresh emulator and
60,000 `FrEmulator.onClockTick()` steps, `SP=0x9D390000`, `RP=STOP=0x9D380020`, entry `PC=0x71A18`
(same as `DecodeLoopProof.java`) `[emulator]`.

## Tag discipline and counting convention

Every claim below carries an address, what was read there, and one of
`[camera] [emulator] [code] [guess] [unknown]` (`[inference]` only where explicitly labelled and
never upgraded to `[camera]`). D5100-derived names ("ribery", "vdpb", "infotable") are `[guess]`
until behaviour-confirmed; where they appear below they are **ROM string literals** read from the
image, which is `[code]`.

Two count columns appear for the harness "visits":

- **PC-arrival** = the reference harness convention (`DecodeLoopProof.java`: count `cpu.getPc()==w`
  after every `onClockTick()`). `FrEmulator.java:70-74` skips ticks while
  `context.cycleIncrement > 1`, so an address following a multi-cycle instruction is counted more
  than once. `FrInstructionSet.java:1330-1337` (`LDI:32`, `cycleIncrement=3`),
  `FrInstructionSet.java:1807-1813` (`BC` taken, `2`),
  `FrInstructionSet.java:1758-1764` (`BRA`, `2`), `FrInstructionSet.java:979-985` (`JMP`, `2`)
  and `FrEmulator.java:106-119` (delay slot processing) are the reason `[code]`.
- **Executed** = arrivals counted only on ticks where an instruction actually ran (`cpu.getPc()!=pc`
  across the tick). This is the exact number of times the instruction at that address is reached
  `[emulator]`.

The codec model fires whenever `PC==0x71A40` at the top of a tick, i.e. also on skipped-cycle
ticks (inherited from `DecodeLoopProof.java`), so it delivers roughly two results per real loop
iteration `[emulator]`. This is documented, not hidden: `[CODEC] loop-tops` is the delivery count,
`[EXEC] 0x71A40` is the number of real loop iterations.

## 1. Code semantics verified before use (disassembly `d3200-b1-full.asm`; ROM bytes spot-checked)

| Address | What was read there | Tag |
|---|---|---|
| `0x71A18`–`0x71A3E` | `decode_cc` entry: `STM1`, `ENTER #0x20`, `LDI:32 #0x9D290998,R9`, logger call `0x197C28`, `INT #0x40` with R12=`0xD0`, R4=`0x37`, R5=`0x10000` | `[code]` |
| `0x71A40`–`0x71A50` | main loop top: `MOV R14,R4`, `ADD2 #-8,R4` (out flag word at `[R14-8]`), `LDI:20 #0xA28,R6`, `LDI:8 #0x37,R5`, `CALL:D @R12` to `0x24D452`, delay slot `LDI:8 #2,R7` | `[code]` |
| `0x71A54`–`0x71AC2` | flag bits `0x800`/`0x200` → `0x71C0A`; bit `0x8` → three `INT #0x40` (NOPed) then `BRA 0x71A40`; `BEQ:D 0x71AC4` (bit clear) is the taken path in this model | `[code]` |
| `0x71ACA`–`0x71AD4` | `MOV R14,R4`, `ADD2 #-4,R4` (index out at `[R14-4]`), `LDI:8 #0xE4,R5`, `EXTSB R5` (= `-0x1C`), `CALL:D 0x71C2C`, delay slot `ADD R14,R5` (record out at `[R14-0x1C]`) | `[code]` |
| `0x71AD6`, `0x71AD8` | `CMP #0,R4`; `BNE 0x71AF2` | `[code]` |
| `0x71ADA`–`0x71AF0` | R4==0: `CALL:D @R12` to `0x24D63C`, delay slot `LDI:8 #2,R4`, then `LDI:8 #0x37,R4`, `LDI:8 #0x20,R5`, `INT #0x40` (NOPed), `BRA 0x71B06` | `[code]` |
| `0x71AF2`, `0x71AF4` | `CMP #1,R4`; `BEQ 0x71B06` | `[code]` |
| `0x71AF6`, `0x71B04` | `LDI:32 #0xD25B0,R4`, logger `0x197C28`, `BRA 0x71A40`. ROM at `0xD25B0` (file off `0x925B0`): `ERROR## decode_cc: get ribery result error` | `[code]` |
| `0x71B06`–`0x71B42` | `LDI:32 #0x9D290820,R8`, `R0=R8+0x14`, `R1=[R14-4]*0xC+R0`; stores `+4=[R14-0x10]`, `+8=[R14-0x14]`, `+0=1`; `[0x9D290820+4]=1` | `[code]` |
| `0x71B44`–`0x71B4A` | `R11=0`, `R5=0`, `BRA:D 0x71BFE` with delay slot `R10=0` | `[code]` |
| `0x71B4C`–`0x71BFC` | scan 4 descriptors `R9(=0x9D290998)+R10(=i*0x3E0)`: `CMP #2,[R8]`; `[desc+0x18]` count; inner loop `R6=j*4`; `LD @(R14,-0x14),R0` vs `LD @(R6,desc+0x278),R1`; `CMP R1,R0`, `BNE` | `[code]` |
| `0x71B7E`–`0x71B8E` | on match: `R8=desc+0x368`, `R4=j<<2`, `ST R0(=0),@(R13=R4,R8)` (clears `[desc+0x368+j*4]`), `BRA:D` with delay slot `R11=1` | `[code]` |
| `0x71B9C`–`0x71BF8` | if `R11==1`: check every `[desc+0x368+j*4]` for pending (`CMP #1,R0`); any pending → `JMP 0x71A40`; none → `CALL:D 0x71C6E` with delay slot `MOV R5,R4` (descriptor index); else `ADD #1,R5`, `ADD 0x3E0,R10`, `CMP #4,R5`, `BC 0x71B4C` | `[code]` |
| `0x71C2C`–`0x71C6C` | checks `R4`/`R5` nonzero (else `LDI:8 #0xFF,R4` + `EXTSB` = `-1`); `CALL:D @R12` to `0x6A81C` with delay slot `MOV R8,R4` (index-out pointer); `LD @R8,R0`, `CMP #0x14,R0`, `BC:D 0x71C64` (delay slot `MOV R4,R9` = saved return of `0x6A81C`), else log `0xD2570` (`ERROR## decode_cc: vdpb get index over`); `MOV R9,R4`; `RET`. **So the wrapper returns `0x6A81C`'s R4 unchanged** | `[code]` |
| `0x6A81C`–`0x6A87A` | `R9=R4` (index ptr), `R10=R5` (record ptr); `LDI:8 #0xFF,R0`, `CALL:D 0x6AB34` with delay slot `ST R0,@R9` (index-out = `-1`); `CALL:D @R12` to `0x893E2` with delay slot `MOV R9,R4`; `R8=R4` | `[code]` |
| `0x6A838`–`0x6A872` | `R8==0` or `R8==1` → `LD @R9,R4`, `CALL:D @R12` to `0x89E54` with delay slot `MOV R10,R5`; getter nonzero → log `0xD1A1C` (`ERROR## ribery: infotable_vdpb_get`) and return `-1`; getter 0 + `R8==0` → return `0`; getter 0 + `R8==1` → return `1`; other `R8` → return `-1` | `[code]` |
| `0x893E2`–`0x8942C` | pop: `R6=&0x9D313628`; `R4==0` → `-1`; `R0=[R6]` (ring base), `R5=[R0+0x60]` (read), `R7=[R0+0x54]` (write); equal → `-2` (`0xFE`+`EXTSB`); else `R0=[ring+(read<<2)]`, read+1 wrap at `0x15`, `ST R0,@R4` (index out), store new read; `BEQ:D` (new read == write) → `R4=1`, else `R4=0` | `[code]` |
| `0x89E54`–`0x89EC2` | getter: `CMP #9,R4`, `BC` (`R4<9`) else `-1`; `R5==0` → `-1`; `R4*=0x60`; `R0=[0x9D31364C]+R4`; `LDUB @(4,R0)` & 1 == 0 → `-2`; copies `rec+0`→dest+0, `rec+0x40`→dest+4, `rec+0xC`→dest+8 (PTS), `rec+0x10`→dest+0xC, `LDUH rec+0x44`→dest+0x10; `R4=0` | `[code]` |
| `0x717FC`, `0x7169C` | `CMP #1,R0` on `[desc+0]` (selection of state-1 descriptors) and `ST R1(=2),@(R13,R0)` (state 1→2) respectively | `[code]` |
| `0x71C6E`–`0x71C8E` | `R0=0x3E0*R4`, `R0=0x9D290998+R0`, `ST R1(=0)` to `+4`, `+8`, `+0xC`; `RET:D` with delay slot `ST R1,@R0` — **also clears `[desc+0]` (state)** | `[code]` |
| `FrInstructionSet.java:1469-1519` | `CMP` computes `Ri - imm/Rj`, `C` = borrow; `BC` at `:1807-1813` branches on `C==1`. Hence `CMP #9,R4; BC` means "index < 9 unsigned" | `[code]` |
| `DebuggableMemory.java:350-366`, `:213-227` | `store32`/`load32` are **big-endian** (`store8(addr, value>>24)` …); `LDUB @(4,R0)` therefore reads the *first* byte of a word | `[code]` |
| `0x71AD6`,`0x71AF4`,`0x71C2C`,`0x6A81C`,`0x893E2`,`0x89E54`,`0x71B06`,`0x71B7A`,`0x71B8A`,`0x71C6E`,`0x71C8E` | ROM bytes at file offset `addr-0x40000`: `A804`, `E208`, `8FC0`, `8FE0`, `9F86`, `9F86`, `9F88`, `AA10`, `1080`, `9B00`, `1401` — match the disassembly lines above | `[code]` |

**Delay-slot ABIs are correct, not the problem:** `CALL:D` sets the return address to `pc+4`
(`FrInstructionSet.java:1268-1274`, `:1747-1754`), so `0x71AD2` returns to `0x71AD6`, `0x71C48`
to `0x71C4C`, `0x6A832` to `0x6A836`, `0x6A848` to `0x6A84C` `[code]`. The wrapper's
`MOV R4,R9` sits in the delay slot of `BC:D 0x71C64` and therefore always captures `0x6A81C`'s R4
`[code]`.

## 2. Diagnostic: what `0x71C2C` returns and why `0x71B06` was never taken

`DIAG` mode is the **original** `DecodeLoopProof` model: ring value = ring position (`0..20`),
"valid bit" written with `mem.store32(REC+idx*0x60+4, 1)`, PTS = submit number, no descriptors
`[emulator]`. It reproduces the reference numbers exactly: 561 `0x71A40` PC-arrivals,
281 `0x71C2C` / `0x6A81C` / `0x893E2` calls, 267 `0x89E54` calls, 280 `0x71AF6` error logs,
0 `0x71B06` `[emulator]`.

**Answer: R4 at `0x71AD6` is `0xFFFFFFFF` (`-1`) on every one of the 280 real get-result returns**
(harness histogram `0xFFFFFFFF:560`, sampled twice per real arrival because `0x71AD6` follows a
2-cycle branch — see §"Tag discipline") `[emulator]`. `0x71AF6` therefore logs
`ERROR## decode_cc: get ribery result error` 280 times and loops `[code]`/`[emulator]`.

The chain, with measured values at each instrumented point (raw histogram ÷ skipped-cycle factor;
the divisor is derived from `FrEmulator.java:70-74` and `FrInstructionSet.java:1330-1337`,
`:1807-1813` `[code]`):

| Step | Address read | Measured / read value | Tag |
|---|---|---|---|
| pop `0x893E2` return into `R8` | histogram at `0x6A836`: `0:532`, `0xFFFFFFFE:26`, `1:2` (560 samples = 280 real returns) | real: 266×`0`, 13×`-2` (empty ring), 1×`1` | `[emulator]` |
| `0x6A81C` accepts only `R8` 0/1 | `0x6A838`-`0x6A83E` | 13 real `-2` pops → `0x6A870` returns `-1` (no getter call) | `[code]` |
| getter `0x89E54` return | histogram at `0x6A84C`: `0xFFFFFFFF:300`, `0xFFFFFFFE:234` (534 = 2×267 real getter calls) | real: 150×`-1`, 117×`-2`, **0×`0`** | `[emulator]` |
| `-1` cause | `0x89E5A`/`0x89E5C`: `CMP #9,R4; BC 0x89E64`; harness index histogram at `0x89E5A` shows indices `0..20` (first 12 entries `39` samples each, ~3 per call due to `LDI:32`) | values `9..20` are ≥ 9 → getter returns `-1` | `[code]`+`[emulator]` |
| `-2` cause | `0x89E78`-`0x89E86`: `LDUB @(4,R0)`, `AND #1`, `BNE 0x89E88`, else `LDI:8 #0xFE,R4` + `EXTSB` | `mem.store32(REC+idx*0x60+4,1)` writes big-endian `00 00 00 01`, so byte at `rec+4` = `0` and the byte `1` lands at `rec+7` → valid bit reads clear → `-2` | `[code]`+`[emulator]` |
| `0x6A81C` on getter error | `0x6A850`-`0x6A862`: log `0xD1A1C` (`ERROR## ribery: infotable_vdpb_get`), `LDI:8 #0xFF,R4`, `EXTSB R4` | returns `-1` | `[code]` |
| `0x71C2C` | `0x71C54` (delay slot) + `0x71C64` | returns `0x6A81C`'s R4 = `-1` | `[code]` |
| `decode_cc` | `0x71AD6`, `0x71AF2`, `0x71AF4` | `-1` is neither 0 nor 1 → `0x71AF6` log, loop | `[code]` |

Consistency check `[emulator]`: 267 real getter errors + 13 real empty pops = 280 error-log
visits at `0x71AF6` = 280 `0xFFFFFFFF` returns at `0x71AD6`; `0x71ADA` (R4==0 path) and
`0x71AF4` (R4==1 path) are never taken, so `0x71B06` = 0.

**So the blocker was crafted *record state*, not the descriptor and not the ABI** `[emulator]`:
two independent modelling errors, both corresponding to real "silent drops" of
`KNOWLEDGE-MAP.md` §12 (index ≥ 9; valid bit clear) `[code]`:

1. valid flag is a **byte** at `rec+4`, not a 32-bit big-endian word (`0x89E7A`) `[code]`;
2. result-record indices are **picture indices 0..8** (`0x89E5A`), not the 21 ring positions `[code]`.

`0x71C2C`'s "get index over" check at `0x71C4C`-`0x71C52` compares the popped index-out
value with `0x14`; when it fails it logs `0xD2570` but does **not** change `R9`/`R4`
(the `MOV R4,R9` at `0x71C54` is the `BC:D` delay slot and `0x71C64 MOV R9,R4` still returns
`-1`) `[code]`. Measured at `0x71C56`: 25 (`DIAG`), 21 (`BYTE`), 8 (`FIXED`), 8 (`MISMATCH`),
7 (`REARM`) PC-arrivals `[emulator]`; in the crafted modes this coincides with the empty-pop
error count, since `[R14-4]` stays `-1` (`0x6A82A`) when `0x893E2` returns `-2` `[code]`.

`BYTE` mode (only fix #1, still no descriptors) proves the ordering: `0x71B06` = 96 executed,
`0x71B4C` = 380, `0x71BFC` = 380, `0x71C6E` = 0 `[emulator]`. This **corrects** the note in
`docs/DECODE-LOOP-EMULATED.md` that "0x71B06 was 0 because the harness crafted no state-2 GOP
descriptors": `0x71B06` precedes the descriptor scan (`0x71B06` < `0x71B4C`) `[code]`, so a
descriptor cannot be required to reach it `[emulator]`.

## 3. Crafted state (`FIXED`, `MISMATCH`, `REARM`)

Everything below is written into emulator memory before `PC=0x71A18` (or at each loop top in
`REARM`) `[emulator]`; the layout constants come from the disassembly `[code]`.

Kernel/RTOS stubs (identical to `DecodeLoopProof.java`, in-memory only) `[code]`:

| Address | Crafted value | Tag |
|---|---|---|
| all 2,251 `INT #0x40` opcodes (`0x1F40`) in `0x40000..0x260000` | replaced with `0x9FA0` (`NOP`) | `[emulator]` |
| `0x24D452` | `9F80 00000000 1440 C004 9720`: `LDI:32 #0,R0`, `ST R0,@R4`, `LDI:8 #0,R4`, `RET` (flag word at `[R14-8]` = 0, return 0) | `[emulator]` |
| `0x6AB34`, `0x24D63C` | `C004 9720`: `LDI:8 #0,R4`, `RET` (return 0) | `[emulator]` |
| `0x9D380020` (STOP), `0x9D390000` (SP0), `RP` | `0xE0FE`, stack, return address | `[emulator]` |

Codec model (delivered at each `PC==0x71A40`) `[emulator]`:

| Address | Crafted value | Tag |
|---|---|---|
| `0x9D313628` | `0x9D313800` (pointer to 21-entry result ring, `0x893F2` reads it) | `[emulator]` |
| `0x9D31364C` | `0x9D313900` (pointer to result records, `0x89E54` reads it) | `[emulator]` |
| `0x9D313854` = `RING+0x54` | write index; initially `0`, then `(writeIdx+1) % 21` | `[emulator]` |
| `0x9D313860` = `RING+0x60` | read index; initially `0`; advanced and wrapped by `0x89410`-`0x89424` | `[code]`/`[emulator]` |
| `0x9D313800 + slot*4`, `slot = writeIdx % 21` (21 slots, `0x9D313800`–`0x9D313853`) | 32-bit BE picture index `returned % 9` → `0,1,2,3,4,5,6,7,8,0,…` | `[emulator]` |
| `0x9D313900 + idx*0x60 + 4` (`idx=0..8`; record stride `0x60`, `0x89E6E`) | **byte** `0x01` (valid bit read by `LDUB @(4,R0)`) | `[emulator]` |
| `0x9D313900 + idx*0x60 + 0xC` | 32-bit BE `0x0000D320` = crafted PTS (getter copies to dest+8 = `[R14-0x14]`) | `[emulator]` |
| `0x9D313900 + idx*0x60 + 0`, `+0x10`, `+0x40`, `+0x44` | `0` (other copied fields) | `[emulator]` |

Crafted **GOP descriptor 0** (base `0x9D290998`, stride `0x3E0`) `[emulator]`:

| Address | Value | What reads it | Tag |
|---|---|---|---|
| `0x9D290998` `+0` | `2` (state 2) | `0x71B50`-`0x71B54` `CMP #2,R0`; real setter `0x7169C` | `[code]`/`[emulator]` |
| `0x9D2909B0` `+0x18` | `1` (frame/NAL count, one pending entry) | `0x71B58`, `0x71BAC`, `0x71B94` loop bound | `[code]`/`[emulator]` |
| `0x9D290C10` `+0x278` (`j=0`) | `0x0000D320` in `FIXED`/`REARM`; `0x0000BEEF` in `MISMATCH` | `0x71B78` `LD @(R13,R1),R1` compared to `[R14-0x14]` | `[code]`/`[emulator]` |
| `0x9D290D00` `+0x368` (`j=0`) | `1` (pending) → firmware clears to `0` at `0x71B8A` | `0x71B82`, `0x71BCC` | `[code]`/`[emulator]` |
| `0x9D290D78`, `0x9D291158`, `0x9D291538` (descriptors 1–3, `+0`) | `0` (state 0) | `0x71B4C` scan | `[emulator]` |
| `0x9D290820+4`, `0x9D290834`+`idx*0xC` | initially `0` (page zeroing), then written by firmware: `[0x9D290820+4]=1`, `+0=1`, `+4=[R14-0x10]=0`, `+8=[R14-0x14]=0x0000D320` | `0x71B1E`-`0x71B42` | `[code]`/`[emulator]` |

`REARM` additionally re-writes the four descriptor values above at every `0x71A40` loop top
(stand-in for the submit side `decode_ent`/`0x7169C` re-arming state 1→2); `FIXED` arms once
`[emulator]`.

## 4. Run results

All numbers are from one `java -cp $cp DescMatchProof "<image>"` invocation, 60,000 ticks per
mode, stock `b830104a.bin` `[emulator]`. Required 8 addresses, both counting conventions:

| Address | DIAG PC-arrival / executed | BYTE PC-arrival / executed | **FIXED PC-arrival / executed** | MISMATCH PC-arrival / executed | REARM PC-arrival / executed |
|---|---|---|---|---|---|
| `0x71A40` | 561 / 281 | 453 / 227 | **355 / 178** | 329 / 165 | 317 / 159 |
| `0x71C2C` | 281 / 281 | 227 / 227 | **178 / 178** | 165 / 165 | 159 / 159 |
| `0x893E2` | 281 / 281 | 227 / 227 | **178 / 178** | 165 / 165 | 159 / 159 |
| `0x89E54` | 267 / 267 | 216 / 216 | **170 / 170** | 156 / 156 | 152 / 152 |
| `0x71B06` | 0 / 0 | 192 / 96 | **340 / 170** | 312 / 156 | 302 / 151 |
| `0x71B4C` | 0 / 0 | 760 / 380 | **1346 / 673** | 1248 / 624 | 302 / 151 |
| `0x71BFC` | 0 / 0 | 380 / 380 | **672 / 672** | 624 / 624 | 0 / 0 |
| `0x71C6E` | 0 / 0 | 0 / 0 | **1 / 1** | 0 / 0 | **151 / 151** |

Supporting sites (PC-arrival convention) `[emulator]`:

| Address | DIAG | BYTE | FIXED | MISMATCH | REARM |
|---|---|---|---|---|---|
| `0x71ADA` (R4==0 helper `0x24D63C`) | 0 | 95 | 169 | 155 | 150 |
| `0x71AF6` (error log `0xD25B0`) | 280 | 131 | 8 | 8 | 7 |
| `0x71B88` (arrival immediately before the pending-flag clear at `0x71B8A`) | 0 | 0 | 1 | 0 | 151 |
| `0x71C56` (`ERROR## decode_cc: vdpb get index over`, `0xD2570`) | 25 | 21 | 8 | 8 | 7 |
| `0x71BEE` (`CALL:D 0x71C6E`) | 0 | 0 | 2 | 0 | 302 |
| `0x71BE2` (pending check, `CMP #0,R8`) | 0 | 0 | 1 | 0 | 151 |
| `0x71C8E` (`RET:D` delay slot clearing `[desc+0]`) | 0 | 0 | 1 | 0 | 151 |
| `0x71C0A`, `0x7241C` (exit / display retry) | 0 | 0 | 0 | 0 | 0 |

Return value histograms at `0x71AD6` (raw PC-arrival samples) `[emulator]`:

| Mode | histogram |
|---|---|
| DIAG | `0xFFFFFFFF:560` |
| BYTE | `0xFFFFFFFF:262`, `0x00000000:190`, `0x00000001:2` |
| FIXED | `0x00000000:338`, `0xFFFFFFFF:16`, `0x00000001:2` |
| MISMATCH | `0x00000000:310`, `0xFFFFFFFF:16`, `0x00000001:2` |
| REARM | `0x00000000:300`, `0xFFFFFFFF:14`, `0x00000001:2` |

In `FIXED`, `0` = 169 real calls (helper path), `1` = 1 real call (`0x71AF4 BEQ` path), `-1` =
8 real calls (empty-ring pop, consistent with `0x71AF6` = 8), totalling 178 get-result calls
`[emulator]`. Both success branches into `0x71B06` are therefore exercised `[emulator]`.

Direct evidence of the PTS match and cleanup `[emulator]`:

- `FIXED`: values compared at `0x71B7A` (`CMP R1,R0`) — `[R14-0x14]` = `0x0000D320`,
  `[desc+0x278+j*4]` = `0x0000D320`; one clear event at `0x9D290D00` with old value `1`;
  cleanup events `0x71C6E R4=0`, `0x71C8E R0=0x9D290998`.
- `MISMATCH`: 156 comparisons of `0x0000D320` (returned) vs `0x0000BEEF` (descriptor), **zero**
  clear events, zero `0x71C6E`; descriptor stays state `2` with `+0x368=1`.
- `REARM`: 151 matching comparisons, 151 clear events at `0x9D290D00` (old=1), 151 cleanup
  calls with `R4=0` and `0x71C8E R0=0x9D290998`.
- Final state, `FIXED`: `[0x9D290998]=0`, `+4=+8=+0xC=0`, `+0x18=1`,
  `+0x278=0x0000D320`, `+0x368=0`; `[0x9D290820+4]=1`; entry 0 at `0x9D290834`:
  `+0=1`, `+4=0`, `+8=0x0000D320`; ring read=2, write=19 `[emulator]`.
- Final state, `MISMATCH`: `[0x9D290998]=2`, `+0x278=0x0000BEEF`, `+0x368=1` (untouched)
  `[emulator]`.
- Final state, `REARM`: descriptor `state=2`, `+0x368=1` (re-armed after the last cleanup),
  `[0x9D290820+4]=1` `[emulator]`.

`FIXED` reaches `0x71C6E` exactly once because the real firmware clears the descriptor state in
the `RET:D` delay slot `0x71C8E` `[code]`; the remaining 169 successful stores then find no
state-2 descriptor and take the `0x71BFC`/`0x71C02` loop-back `[emulator]`. `REARM` supplies
the missing submit-side re-arm and reaches `0x71C6E` 151 times `[emulator]`.

## 5. What this proves about the returned-picture path

1. **The full firmware path is executable end-to-end in the emulator with crafted state**: real
   `decode_cc` code at `0x71A18` → `0x71C2C` → `0x6A81C` → `0x893E2` → `0x89E54` →
   `0x71B06` (170 executed) → `0x71B4C`-`0x71BFC` (673/672) → `0x71C6E` (1 in `FIXED`,
   151 in `REARM`) `[emulator]`. Three helpers on the surrounding path are stubbed to return 0
   (`0x24D452` called at `0x71A50`, `0x6AB34` at `0x6A828`, `0x24D63C` at `0x71AE0`), and all
   2,251 `INT #0x40` opcodes are NOPed **in emulator memory only**; none of the
   ring/pop/getter/store/scan/cleanup instructions were modified `[code]`/`[emulator]`.
2. **`0x71B06` depends only on the getter returning 0**, i.e. on a valid result record with
   index < 9; the state-2 descriptor is consulted only *after* the store, at `0x71B4C`
   `[code]`/`[emulator]`. The earlier "harness limitation: no descriptors" explanation for
   `0x71B06=0` is wrong `[emulator]`.
3. **`0x71C2C` is a transparent wrapper**: it returns `0x6A81C`'s R4 (`0`, `1` or `-1`);
   `0x6A81C` maps pop result 0→0, 1→1, anything else→`-1`, and getter error→`-1`. Both `0` and
   `1` lead to `0x71B06`; `-1` leads to the `0xD25B0` error log `[code]`/`[emulator]`.
4. **Matching is by PTS** against `[desc+0x278+j*4]`, with frame count `[desc+0x18]` as the
   bound, and the matched `[desc+0x368+j*4]` pending flag is cleared before the "any pending?"
   check; only when none remain is `0x71C6E` called `[code]`. The `MISMATCH` control (0 calls)
   vs `FIXED`/`REARM` (1/151) demonstrates the dependency experimentally `[emulator]`.
   This agrees with the code/USB study in `KNOWLEDGE-MAP.md` §12 (`0x71B4C`-`0x71BFC`, PTS-only
   matching) `[code]`.
5. **Cleanup consumes the descriptor**: `0x71C6E` clears `+4`, `+8`, `+0xC` and, in its
   `RET:D` delay slot, `+0` (state) `[code]`; observed state 2→0 after the single `FIXED`
   cleanup `[emulator]`. So the descriptor must be re-armed (state 1→2 at `0x7169C`) by the
   submit side for another cleanup — modelled, not emulated, in `REARM` `[emulator]`.
6. **The two "silent drops" of `KNOWLEDGE-MAP.md` §12 are real code paths**, not just a study
   claim: `0x89E5A`-`0x89E62` (`index>=9` → `-1`) and `0x89E80`-`0x89E86` (valid bit clear → `-2`) were both hit in
   `DIAG`, and propagate through `0x6A85E` → `0x71C64` → `0x71AF6` `[code]`/`[emulator]`.
   Whether the camera's alternating loss (`KNOWLEDGE-MAP.md` §12, `[camera]`) uses these exact
   paths is `[unknown]` — no camera/USB read happened in this experiment.
7. **Scope limits:** `0x71C0A` (exit) and `0x7241C` (display retry) had 0 visits in every mode
   `[emulator]`, so nothing here explains exit code 3 (`0x9D29096C`=3,
   `KNOWLEDGE-MAP.md` §11 `[camera]`). The `[camera]`/`[emulator]` distinction is preserved;
   no `[emulator]` result is promoted to `[camera]`.

## 6. Ranked unknowns

1. **Who produces the result ring?** `[0x9D313628]` / `[0x9D31362C]`; `0x8942E` (push into
   companion ring) caller and the ISR/codec owner not traced. This is where the alternating lost
   frames of `KNOWLEDGE-MAP.md` §12 `[camera]` would be explained `[unknown]`.
2. **What sets/clears the valid bit at `rec+4` in real playback?** `0x89E7A` reads it;
   submit-side records are at `[0x9D313648]` (`0x89DBE`), a different pointer from the
   result-side `[0x9D31364C]` used by `0x89E54`. The writer was not identified `[unknown]`.
3. **Real PTS units and values.** `0x89EA2` copies `rec+0xC` and `0x71B78` compares it to
   `[desc+0x278+j*4]`; `0x0000D320` here is an arbitrary crafted constant, not a measured camera
   PTS `[unknown]` (`[emulator]` for the crafted value).
4. **Semantics of descriptor fields.** `+4`, `+8`, `+0xC` (cleared by `0x71C6E`), `[desc+0x18]`
   (frame count in this experiment), `[desc+0x10C]` (read by `0x71804`), `[desc+0x278]`
   (PTS table) and `[desc+0x368]` (pending flags): layout `[code]`, meaning `[unknown]`.
5. **The submit/display side.** `decode_ent` `0x71574`/`0x7169C` (state 1→2), `decode_disp`
   `0x71C90`, cadence `0x725EA` and retry `0x7241C` were not run; `0x7241C` = 0 visits
   `[emulator]`. Whether one loss triggers the camera's alternating pattern
   (`KNOWLEDGE-MAP.md` §12 `[camera]`) remains `[unknown]`.
6. **Exact ABI of `0x24D63C`** (called on the R4==0 success path at `0x71ADA`, stubbed here to
   return 0) and of the real `0x24D452`/`0x6AB34` helpers `[unknown]`; their registers/flags
   beyond R4 were not modelled `[emulator]`.
7. **Codec doorbell / mailbox protocol** (`0x50010008`, `0x50018050`, flags `0x100/0x200/
   0x400/0x1000/0x2000`): the codec here is a pure memory model driven at `0x71A40`
   `[emulator]`; protocol `[unknown]`, codec program `0xB1400`-`0xCD224` looks encrypted `[guess]`.
8. **D5100-derived symbol names** "ribery", "vdpb", "infotable" (`0xD25B0`, `0xD2570`,
   `0xD1A1C` string literals `[code]`): the names are `[guess]` until behaviour-confirmed.
9. **Patched-image comparison / stock-firmware control on camera**: not performed (build and
   camera actions are outside this read-only task) `[unknown]`.

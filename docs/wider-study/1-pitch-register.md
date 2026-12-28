# 1 — Codec pitch register `0x5001410C`: software mask, complete path census, emulator control

Agent A of the wider-recorded-video study. READ-ONLY static + emulator. Created only this file; all harnesses/logs live in
`%USERPROFILE%\AppData\Local\Temp\opencode\wider-study\`. No firmware build, no flash/SD/USB, no commit, no existing file changed.

**Sources / conventions.** `[code]` = `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm` (address column = **mem**,
`file_offset = mem − 0x40000`, verified: `00088340` disassembly = bytes `9F 8C 00 08 A9 74` at file `0x48340` of the PLAY6B
main program), decoded stock `...\decoded-d3200\b830104a.bin` (13,107,198 B, MD5 `55b8abee663ea747d254bff270ee95b1`),
`firmware/recovery/PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`),
`tools/d3200-0104-patches.json`, `tools/patch-firmware.js`, emulator Java sources
`FrInstructionSet.java`/`FrCPUState.java`/`DebuggableMemory.java`/`BreakPointCondition.java`, harness source
`tools/fr-harness/WideProof.java`. `[emulator]` = runs listed below; log paths in the temp dir. `[camera]` / `[doc claim]` =
quoted project notes. `[inference]` labelled, never used as an answer. "No static reference found (computed call not excluded)"
is used where a literal-address census came back empty; computed calls are NOT proof of absence.

---

## (a) Where the `0x7FF` mask lives — proved: **software instruction immediates**

**[code]** The 11-bit "pitch" masking is entirely in the main program, in three instruction immediates (and their mirror bank):

| mem | bytes | instruction | file offset | role |
|---|---|---|---|---|
| `0x8A974` | `9F 80 50 01 41 0C` | `LDI:32 #0x5001410C,R0` | `0x4A974` | setter load register address |
| `0x8A97A` | `05 01` | `LDUH @R0,R1` | `0x4A97A` | read halfword |
| `0x8A97C` | `9F 82 FF FF F8 00` | `LDI:32 #0xFFFFF800,R2` | `0x4A97C` | **clear-mask immediate** (immediate bytes file `0x4A97E`–`0x4A981`) |
| `0x8A982` | `82 21` | `AND R2,R1` | `0x4A982` | clears low 11 bits of old halfword |
| `0x8A984` | `9B 02 07 FF` | `LDI:20 #0x007FF,R2` | `0x4A984` | **argument-mask immediate** (byte1 high nibble + file `0x4A986`–`0x4A987`) |
| `0x8A988` | `82 24` | `AND R2,R4` | `0x4A988` | `R4 &= 0x7FF` |
| `0x8A98A` | `92 41` | `OR R4,R1` | `0x4A98A` | merge |
| `0x8A98C` | `9F 20` | `RET:D` | `0x4A98C` | delayed return |
| `0x8A98E` | `15 01` | `STH R1,@R0` | `0x4A98E` | write halfword (delay slot) |
| `0x8A990` | `9F 8C 50 01 41 0C` | `LDI:32 #0x5001410C,R12` | `0x4A990` | getter load register address |
| `0x8A996` | `05 C4` | `LDUH @R12,R4` | `0x4A996` | read halfword |
| `0x8A998` | `9B 00 07 FF` | `LDI:20 #0x007FF,R0` | `0x4A998` | **getter-mask immediate** (file `0x4A99A`–`0x4A99B`) |
| `0x8A99C` | `9F 20` | `RET:D` | `0x4A99C` | delayed return |
| `0x8A99E` | `82 04` | `AND R0,R4` | `0x4A99E` | `R4 &= 0x7FF` (delay slot) |

**[code]** Bytes are byte-identical at every one of these offsets in the decoded stock image and in the PLAY6B base image.
**[code]** `FrInstructionSet.java`: `LDI:20` = `fillInstructionMap(0x9B00,...)` with `cpuState.setReg(ri, imm)`; `LDI:32` =
`fillInstructionMap(0x9F80,...)` with `setReg(ri, imm)`; `AND Rj,Ri` = `setReg(ri, getReg(ri) & getReg(rj))`; `LDUH` uses
`loadUnsigned16`, `STH` uses `store16`. So the mask is a **value loaded by software**, not a hardware field definition: the
hardware sees only the resulting `STH` halfword. `docs/BRICK-SAFETY.md` §2 gives the FR80 encodings:
`LDI:20 imm20,Rn = 9B, ((imm>>16)&0xF)<<4|n, (imm>>8)&0xFF, imm&0xFF`; `LDI:32 = 9F, 8|n, imm32 BE`.

**[code] Exact file offsets of the mask immediates and the byte-only widening used in §(c)** (all "Class B" changes; see below):

| mem (instruction) | file offset | before → after | byte changed (mem / file) |
|---|---|---|---|
| `0x8A984` setter `LDI:20 #0x7FF,R2` | `0x4A984` | `9B 02 07 FF` → `9B 02 0F FF` (`#0xFFF`) | `0x8A986` / `0x4A986`: `07`→`0F` |
| `0x8A97C` setter `LDI:32 #0xFFFFF800,R2` | `0x4A97C` | `9F 82 FF FF F8 00` → `9F 82 FF FF F0 00` (`#0xFFFFF000`) | `0x8A980` / `0x4A980`: `F8`→`F0` |
| `0x8A998` getter `LDI:20 #0x7FF,R0` | `0x4A998` | `9B 00 07 FF` → `9B 00 0F FF` (`#0xFFF`) | `0x8A99A` / `0x4A99A`: `07`→`0F` |
| `0x8AC7E`, `0x8AC76`, `0x8AC92` (mirror bank `0x5001490C`) | `0x4AC7E`, `0x4AC76`, `0x4AC92` | same three byte changes | `0x8AC80` / `0x4AC80`, `0x8AC7A` / `0x4AC7A`, `0x8AC94` / `0x4AC94` |

**[code]/[doc claim] What changing them would require.** `docs/BRICK-SAFETY.md` §2 defines **Class A** = data-table constant,
**Class B** = "non-branch code immediate only" (allowed with written proof), **Class C** = control flow, **Class D** =
boot/vectors. The three byte changes above leave opcode `0x9B`/`0x9F`, the register nibble, all branch opcodes/targets and all
instruction lengths unchanged: **no program-flow effect as a byte-level fact**; they are Class B value immediates
("[doc claim] §2 requires before/after bytes, opcode unchanged, register nibble unchanged, only immediate bytes differ, no
changed byte is a branch opcode or its target" — satisfied here). **[code]** `tools/patch-firmware.js` builds only from ids in
`tools/d3200-0104-patches.json` (102 sets; it verifies `orig` bytes, applies `patch` bytes, recomputes CRCs, and refuses a
file without patch 100 or with protected-area changes), and the patch DB has **0** changes in file `0x4A900`–`0x4AE00`
(the accessor block) and only patch 95's two changes (`0x488C0`, `0x488E2`) in file `0x48300`–`0x48D00` (codec-size
immediates). So a real build would require a **new patch-DB id** carrying these `orig`/`patch` bytes (an existing file —
not modified in this study). **[doc claim]** `README.md` "Keeping the recovery hook": build only with `tools/patch-firmware.js`,
`python tools/preflash.py` before every card copy, never flash an official/older file, one change per build, never touch
`0xD5C00`–`0xD5C2B` (hook), `0xDFFFC`, `0x40000`–`0x40DFF`, `0xE0000` and up. **[doc claim]** `docs/BRICK-SAFETY.md`
correction: "Treat such a change as able to make the camera unrecoverable" for data read at start-up.

**Named risks (labelled, not answers):**
- **R1 [unknown]** `0x5001410C` bit 11 and above: hardware field width, unit, meaning, and whether bits 15:11 are a separate
  hardware field. The software preserves bits 15:11 (`0xFFFFF800`), so widening only the argument mask leaves bit 11 of the
  old halfword in place — a byte-level fact demonstrated in §(c). Settling: SoC/codec manual for the `0x50014xxx` codec block,
  or a camera register read of `0x5001410C` (see §(e)); **not** inference.
- **R2 [code]** Widening only the setter's argument mask leaves the getter (`0x8A998`) 11-bit and the mirror bank
  (`0x8AC7E`/`0x8AC76`/`0x8AC92`) 11-bit; the 19 argument immediates per bank (`0x780`/`0x500`/`0x280`) still pass 11-bit
  values. These are further Class B immediates; to reach ≥2048 via this path they must change too, together with other size
  values. **[doc claim]** "one change per build" (README) conflicts with doing all of these at once; name each build separately.
- **R3 [doc claim]** Recovery covers a bad main program only while the hook runs (`README.md` Recovery: "Limits: it covers a
  bad main program only while the hook still runs"). **[camera]** `docs/PLAYBACK-FIX-DESIGN.md` "Camera result (2026-12-27):
  fixed": "`PLAY6B` flashed. New 1080p 24 clip `DSC_1605`: 62.4 Mbps, groups of 6 frames (largest 2,465,832 bytes), PCM audio;
  the owner reports it plays, with sound. 720p plays." **[camera]** `README.md` Now: `PLAY6B` on the camera, recovery proven.
- **R4 [unknown]** Codec/hardware acceptance of any wider halfword, and any effect on recording/playback, is not measured here;
  no camera test of a widened pitch exists in the project notes ([doc claim] no `[camera]` statement about `0x5001410C` or a
  wider pitch was found in `docs/`).

**[unknown] Whether the hardware register's pitch field is 11 bits.** `[code]` proves only the software mask width (11 bits)
and a halfword store; **[emulator]** proves only byte behaviour under synthetic state. Settle with an SoC/codec manual for the
`0x50014xxx` block or a camera register read (read-back after writes of known halfwords, field-width bits), NOT inference.

---

## (b) COMPLETE census of codec pitch / stride / line-length / frame-pitch paths

### b.1 Full `0x500141xx` / `0x500149xx` / related accessor census [code]

**[code]** The accessor block is `0x8A8F6`–`0x8AF18` (project notes call it `0x8A912`–`0x8AF18`); setter/getter pairs at stride `0x14`, one pair per register
(`RET:D` + `ST R4,@R12` / `LD @R12,R4`), plus six bitfield pairs (`LDUH`/`AND`/`OR`/`STH` with `0xFFFFF800` + `0x7FF`
masks). 70 distinct register addresses have `LDI:32` references inside the block: `0x50014000`, `0x50014100`–`0x50014188`
(step 4, no `0x5001412C`), `0x50014900`–`0x50014988` (step 4, no `0x5001492C`), `0x50018000`. Column "#s/#g" = number of
static `#0x0008Axxx` literal references to the setter/getter in the main disassembly (all `LDI:32 #addr,R12` + `CALL @R12`
or `CALL:D @R12`; no direct `CALL 0x...` to any of them).

| register | setter | getter | kind | #s/#g |
|---|---|---|---|---|
| `0x50014000` | `0008A912` (bit15 field: `LDUH @R0,R1`; `LDI:32 #0xFFFF7FFF,R2` @`0x8A91A`; `AND` @`0x8A920`; `LSL2 #15,R4` @`0x8A922`; `OR` @`0x8A926`; `STH` @`0x8A92A`) | `0008A92C` (`LDUH @R12,R4`; `LSR #15,R4` @`0x8A936`) | bitfield | 2 / 0 |
| `0x50014100` | `0008A938` | `0008A942` | ST/LD | 6 / 0 |
| `0x50014104` | `0008A94C` | `0008A956` | ST/LD | 19 / 0 |
| `0x50014108` | `0008A960` | `0008A96A` | ST/LD | 19 / 0 |
| `0x5001410C` | `0008A974` | `0008A990` | **bitfield 0x7FF** | **19 / 0** |
| `0x50014110` | `0008A9A0` | `0008A9AA` | ST/LD | 1 / 0 |
| `0x50014114` | `0008A9B4` | `0008A9BE` | ST/LD | 3 / 0 |
| `0x50014118` | `0008A9C8` | `0008A9D2` | ST/LD | 3 / 0 |
| `0x5001411C` | `0008A9DC` | `0008A9F8` | **bitfield 0x7FF** | 3 / 0 |
| `0x50014120` | `0008AA08` | `0008AA12` | ST/LD | 1 / 0 |
| `0x50014124` | `0008AA1C` | `0008AA26` | ST/LD | 3 / 0 |
| `0x50014128` | `0008AA30` | `0008AA4C` | **bitfield 0x7FF** | 3 / 0 |
| `0x50014130` | `0008AA5C` | `0008AA66` | ST/LD | 2 / 0 |
| `0x50014134` | `0008AA70` | `0008AA7A` | ST/LD | 4 / 0 |
| `0x50014138` | `0008AA84` | `0008AA8E` | ST/LD | 1 / 0 |
| `0x5001413C` | `0008AA98` | `0008AAA2` | ST/LD | 1 / 0 |
| `0x50014140` | `0008AAAC` | `0008AAB6` | ST/LD | 1 / 0 |
| `0x50014144` | `0008AAC0` | `0008AACA` | ST/LD | 1 / 0 |
| `0x50014148` | `0008AAD4` | `0008AADE` | ST/LD | 1 / 0 |
| `0x5001414C` | `0008AAE8` | `0008AAF2` | ST/LD | 1 / 0 |
| `0x50014150` | `0008AAFC` | `0008AB06` | ST/LD | 1 / 0 |
| `0x50014154` | `0008AB10` | `0008AB1A` | ST/LD | 1 / 0 |
| `0x50014158` | `0008AB24` | `0008AB2E` | ST/LD | 2 / 0 |
| `0x5001415C` | `0008AB38` | `0008AB42` | ST/LD | 2 / 0 |
| `0x50014160` | `0008AB4C` | `0008AB56` | ST/LD | 2 / 0 |
| `0x50014164` | `0008AB60` | `0008AB6A` | ST/LD | 2 / 0 |
| `0x50014168` | `0008AB74` | `0008AB7E` | ST/LD | 0 / 0 |
| `0x5001416C` | `0008AB88` | `0008AB92` | ST/LD | 0 / 0 |
| `0x50014170` | `0008AB9C` | `0008ABA6` | ST/LD | 0 / 0 |
| `0x50014174` | `0008ABB0` | `0008ABBA` | ST/LD | 0 / 0 |
| `0x50014178` | `0008ABC4` | `0008ABCE` | ST/LD | 1 / 0 |
| `0x5001417C` | `0008ABD8` | `0008ABE2` | ST/LD | 2 / 0 |
| `0x50014180` | `0008ABEC` | `0008ABF6` | ST/LD | 1 / 0 |
| `0x50014184` | `0008AC00` | `0008AC0A` | ST/LD | 1 / 0 |
| `0x50014188` | `0008AC14` | `0008AC1E` | ST/LD | 1 / 0 |
| `0x50014900` | `0008AC32` | `0008AC3C` | ST/LD | 6 / 0 |
| `0x50014904` | `0008AC46` | `0008AC50` | ST/LD | 19 / 0 |
| `0x50014908` | `0008AC5A` | `0008AC64` | ST/LD | 19 / 0 |
| `0x5001490C` | `0008AC6E` | `0008AC8A` | **bitfield 0x7FF** | **19 / 0** |
| `0x50014910` | `0008AC9A` | `0008ACA4` | ST/LD | 1 / 0 |
| `0x50014914` | `0008ACAE` | `0008ACB8` | ST/LD | 3 / 0 |
| `0x50014918` | `0008ACC2` | `0008ACCC` | ST/LD | 3 / 0 |
| `0x5001491C` | `0008ACD6` | `0008ACF2` | **bitfield 0x7FF** | 3 / 0 |
| `0x50014920` | `0008AD02` | `0008AD0C` | ST/LD | 1 / 0 |
| `0x50014924` | `0008AD16` | `0008AD20` | ST/LD | 3 / 0 |
| `0x50014928` | `0008AD2A` | `0008AD46` | **bitfield 0x7FF** | 3 / 0 |
| `0x50014930` | `0008AD56` | `0008AD60` | ST/LD | 2 / 0 |
| `0x50014934` | `0008AD6A` | `0008AD74` | ST/LD | 4 / 0 |
| `0x50014938` | `0008AD7E` | `0008AD88` | ST/LD | 1 / 0 |
| `0x5001493C` | `0008AD92` | `0008AD9C` | ST/LD | 1 / 0 |
| `0x50014940` | `0008ADA6` | `0008ADB0` | ST/LD | 1 / 0 |
| `0x50014944` | `0008ADBA` | `0008ADC4` | ST/LD | 1 / 0 |
| `0x50014948` | `0008ADCE` | `0008ADD8` | ST/LD | 1 / 0 |
| `0x5001494C` | `0008ADE2` | `0008ADEC` | ST/LD | 1 / 0 |
| `0x50014950` | `0008ADF6` | `0008AE00` | ST/LD | 1 / 0 |
| `0x50014954` | `0008AE0A` | `0008AE14` | ST/LD | 1 / 0 |
| `0x50014958` | `0008AE1E` | `0008AE28` | ST/LD | 2 / 0 |
| `0x5001495C` | `0008AE32` | `0008AE3C` | ST/LD | 2 / 0 |
| `0x50014960` | `0008AE46` | `0008AE50` | ST/LD | 2 / 0 |
| `0x50014964` | `0008AE5A` | `0008AE64` | ST/LD | 2 / 0 |
| `0x50014968` | `0008AE6E` | `0008AE78` | ST/LD | 0 / 0 |
| `0x5001496C` | `0008AE82` | `0008AE8C` | ST/LD | 0 / 0 |
| `0x50014970` | `0008AE96` | `0008AEA0` | ST/LD | 0 / 0 |
| `0x50014974` | `0008AEAA` | `0008AEB4` | ST/LD | 0 / 0 |
| `0x50014978` | `0008AEBE` | `0008AEC8` | ST/LD | 1 / 0 |
| `0x5001497C` | `0008AED2` | `0008AEDC` | ST/LD | 2 / 0 |
| `0x50014980` | `0008AEE6` | `0008AEF0` | ST/LD | 1 / 0 |
| `0x50014984` | `0008AEFA` | `0008AF04` | ST/LD | 1 / 0 |
| `0x50014988` | `0008AF0E` | `0008AF18` | ST/LD | 1 / 0 |
| `0x50018000` | `0008A8F6` (indexed array setter: `LDI:32 #0x50018000,R0`; `LSL #1,R5` @`0x8A8FC`; `MOV R5,R13` @`0x8A8FE`; `RET:D` @`0x8A900`; `STH R4,@(R13,R0)` @`0x8A902`) | `0008A904` (`LDI:32 #0x50018000,R0`; `LSL #1,R4` @`0x8A90A`; `MOV R4,R13` @`0x8A90C`; `RET:D` @`0x8A90E`; `LDUH @(R13,R0),R4` @`0x8A910`) | halfword array | 0 / 0 |

**[code]** Only **2** `LDI:32` immediates mention `0x5001410C` (`0x8A974`, `0x8A990`), with 3 comment annotations
(`0x8A97A`, `0x8A98E`, `0x8A996`) — 5 disassembly lines in total. A search of the whole PLAY6B image for the 32-bit word
`00 08 A9 74` finds 19 hits, all inside `LDI:32 #0x8A974,R12` instructions; for `00 08 A9 90`, `00 08 A9 8E`: **0** hits.

**[doc claim]** `docs/ISP-EEPROM-MAP.md` §6: "`0x50010000`–`0x5001000E`, `0x50014000`, `0x5001410C`–`0x50014164`,
`0x5001490C`–`0x50014988` | accessor pairs exist; long write chains at `0x8ADA6`+ | `[code]`; meanings `[unknown]`".
**[doc claim]** `docs/PLAYBACK-CHAIN-TRACED.md`: "the codec register accessors `0x8A912`–`0x8AF18` (setter/getter pairs at
stride `0x14` for `0x50014100`…`0x50014988`) are called from `0x888A0`/`0x89660`/`0x894C0` etc.".
**[doc claim]** `docs/HANDOVER-TO-CLAUDECODE.md`: "`0x8AB24`→`0x50014158` = base `[0x9D325EF0]&0x3FFFFFFF`,
`0x8AB38`→`0x5001415C` = size `0x600000` (playback); `0x8AE1E`→`0x50014958` base, `0x8AE32`→`0x5001495C` size
`0x600000` (recording)"; "Size unit `[unknown]`". **[code]** `0x888BC`/`0x888BE`/`0x888DE`/`0x888E0` are the corresponding
call-site immediates; patch 95 changes `0x888C0`/`0x888E2` (file `0x488C0`/`0x488E2`).

### b.2 All 11-bit (`0x7FF` / `0xFFFFF800`) and 12-bit (`0xFFF` / `0xFFFFF000`) mask sites [code]

**[code]** Global census over all 1,083,826 disassembly instruction records:

| immediate form | value | count | sites in codec regions (`0x87E00`–`0x89000`, `0x8A900`–`0x8B000`) |
|---|---|---|---|
| `LDI:20` low-run mask | `0x7FF` | 54 | **12** (6 setters + 6 getters) |
| `LDI:20` low-run mask | `0xFFF` | 234 | **0** |
| `LDI:32` complement | `0xFFFFF800` | 42 | **6** (six bitfield setters) |
| `LDI:32` complement | `0xFFFFF000` | 117 | **0** |
| other `LDI:20` low-run masks | `0x1FF`(49), `0x3FF`(75), `0x1FFF`(22), `0x3FFF`(341), `0x7FFF`(11), `0xFFFF`(635), `0x1FFFF`(2), `0x3FFFF`(5), `0x7FFFF`(2), `0xFFFFF`(10) | 1152 | — |
| other `LDI:32` complements | `0xFFFF0000`(542), `0xFFFF8000`(6), `0xFFFFC000`(31), `0xFFFFE000`(90), `0xFFFFFC00`(74), `0xFFFFFE00`(44), `0xFFFFFF00`(110) | 897 | — |

**[code] The six codec bitfield paths (identical instruction pattern; address = mem):**

| register | setter / LDUH / clear `0xFFFFF800` / AND / mask `0x7FF` / AND / OR / RET:D / STH | getter / LDUH / mask `0x7FF` / RET:D / AND | call sites (arg values seen) |
|---|---|---|---|
| `0x5001410C` | `0x8A974`, `0x8A97A`, `0x8A97C`, `0x8A982`, `0x8A984`, `0x8A988`, `0x8A98A`, `0x8A98C`, `0x8A98E` | `0x8A990`, `0x8A996`, `0x8A998`, `0x8A99C`, `0x8A99E` | 19 × `0x780`(6)/`0x500`(6)/`0x280`(7) |
| `0x5001411C` | `0x8A9DC`, `0x8A9E2`, `0x8A9E4`, `0x8A9EA`, `0x8A9EC`, `0x8A9F0`, `0x8A9F2`, `0x8A9F4`, `0x8A9F6` | `0x8A9F8`, `0x8A9FE`, `0x8AA00`, `0x8AA04`, `0x8AA06` | 3 × `0x200`,`0x140`,`0xC0` (arg at `0x88018`,`0x8805E`,`0x880A8`) |
| `0x50014128` | `0x8AA30`, `0x8AA36`, `0x8AA38`, `0x8AA3E`, `0x8AA40`, `0x8AA44`, `0x8AA46`, `0x8AA48`, `0x8AA4A` | `0x8AA4C`, `0x8AA52`, `0x8AA54`, `0x8AA58`, `0x8AA5A` | 3 × `0x80`,`0x80`,`0x40` (delay-slot `LDI:8` at `0x87FFE`,`0x88044`,`0x88086`) |
| `0x5001490C` | `0x8AC6E`, `0x8AC74`, `0x8AC76`, `0x8AC7C`, `0x8AC7E`, `0x8AC82`, `0x8AC84`, `0x8AC86`, `0x8AC88` | `0x8AC8A`, `0x8AC90`, `0x8AC92`, `0x8AC96`, `0x8AC98` | 19 × `0x780`(6)/`0x500`(6)/`0x280`(7) |
| `0x5001491C` | `0x8ACD6`, `0x8ACDC`, `0x8ACDE`, `0x8ACE4`, `0x8ACE6`, `0x8ACEA`, `0x8ACEC`, `0x8ACEE`, `0x8ACF0` | `0x8ACF2`, `0x8ACF8`, `0x8ACFA`, `0x8ACFE`, `0x8AD00` | 3 × `0x200`,`0x140`,`0xC0` |
| `0x50014928` | `0x8AD2A`, `0x8AD30`, `0x8AD32`, `0x8AD38`, `0x8AD3A`, `0x8AD3E`, `0x8AD40`, `0x8AD42`, `0x8AD44` | `0x8AD46`, `0x8AD4C`, `0x8AD4E`, `0x8AD52`, `0x8AD54` | 3 × `0x80`,`0x80`,`0x40` |

**[code]** File offsets of the 18 mask immediates = mem − `0x40000`: setter masks `0x4A984`, `0x4A9EC`, `0x4AA40`,
`0x4AC7E`, `0x4ACE6`, `0x4AD3A`; getter masks `0x4A998`, `0x4AA00`, `0x4AA54`, `0x4AC92`, `0x4ACFA`, `0x4AD4E`; clear
masks `0x4A97C`, `0x4A9E4`, `0x4AA38`, `0x4AC76`, `0x4ACDE`, `0x4AD32`. **[unknown] by address:** what the four fields
`0x5001411C`, `0x50014128`, `0x5001491C`, `0x50014928` mean (their arguments are 512/320/192 and 128/64, not 1920/1280/640).

**[code] Complete address list of all `LDI:20 #0x7FF` sites (54, mem):**
```
0004AEB4 0004AEBC 0004AEE6 0004AEEE 0004B7EE 0004B7F6 0004B820 0004B828 0004B916 0004B91E 0004B944 0004B94C
0004BEA4 0004BEAC 0004BED6 0004BEDE 00050B5A 00050B68 00053DEC 000545E0 0005477A 00054934 000554E4 000556FA
0008A984 0008A998 0008A9EC 0008AA00 0008AA40 0008AA54 0008AC7E 0008AC92 0008ACE6 0008ACFA 0008AD3A 0008AD4E
0012AC90 001A6D14 001B723E 001B7276 001B729E 001C4D72 001C4DA2 001C4E70 001C527A 001C52AE 001C53B2 0020550C
0021C018 0021C02C 0026B084 0026B3FE 0026B59A 0026B982
```
**[code] All `LDI:32 #0xFFFFF800` sites (42, mem):**
```
00053DDE 00053DFE 00053E1A 00053E36 000545D2 000545F2 0005460E 0005476C 0005478C 000547A8 00054926 00054946
00054962 000554D6 000556EC 0005570C 00055FFA 00056012 0005602A 00056042 000563B0 00056456 0005650A 00056B28
00056BAA 0008A97C 0008A9E4 0008AA38 0008AC76 0008ACDE 0008AD32 0012AC98 001B7246 001B726A 001B7292 001C4D7A
001C4D96 001C4E64 001C5282 001C52B6 001C53BA 00569CDA
```
**[code] All `LDI:20 #0xFFF` sites (234, mem)** — none in the codec regions; `[unknown] by address` for their roles (many are
picture-engine / other-subsystem 12-bit fields, e.g. `0x55686` feeds `AND R3,R2` for `0x4001014A`–`0x40010150` with
`0xFFFFF000` at `0x55678`/`0x55698`/`0x556B4`/`0x556D0`):
```
00053A8A 00053D58 000549F6 00054AB2 00054B6E 00054BE0 000550BE 00055686 00056550 00056596 000565DC 00056608
000569B4 0006CF7C 0006CF86 00073762 00073984 00074D5A 000750BA 0012AAE4 0012AC6C 0013FFF8 0014CD1A 0014CD58
0014CD84 0014CE50 0014D786 0014DED2 00150A4A 00151140 00151308 00151368 00151374 001513A4 001513D8 0015157C
001515DC 001515E8 00151618 0015164C 00151716 00151790 001526B8 00152710 00152748 00152CAC 00152D36 00152DCC
00152F18 00152FB2 0015315A 001535B4 001536A6 0015376E 00153F88 00154228 001544BE 001547A8 001547DA 0015481E
0015484C 001548CA 001548DE 001548F4 00154908 00154920 00154AEE 00154B02 00154B18 00154B2C 00154B44 00154B92
00154B9C 00154D5C 00154D70 00154D86 00154D9A 00154DB2 00154E16 00154E20 00154F62 00155692 00155766 00155AB4
00155E4A 00155E98 00155F16 00156112 00156286 001562F0 001563B8 00156580 0015669C 00156B84 00156E3E 00156E8C
00156F04 001572A8 001572BC 00157348 00158E74 0015930A 00159456 0015A8E2 0015A9B2 0015AA14 0015AADE 0015AD4A
0015ADF4 0015AE38 0015B44E 0015B744 0015B7C2 00160934 0016097C 001609D0 00182CD8 00182E30 00182E46 00182E66
00182E80 00182E9A 00182EB4 00182ECE 00182EE8 00182F02 00182F22 00182F90 00182FCC 00183008 00183044 0018326C
001832B2 001832EE 0018332A 00183366 0018EFFA 0018F010 0018F030 0018F09A 0018F0B0 0018F0D0 0018F0F0 0018F106
0018F126 0018F15E 00190014 00190026 001902F4 00190306 00191E5C 00191E6C 001926E0 00192758 0019276A 001927A0
00192882 00192B70 00192B80 00194748 0019475A 0019478A 001A6C0C 001A6C1C 001A6C2C 001A6C3C 001A6C4C 001A6C5C
001A6C6C 001A6C7C 001B7F48 001B7F6E 001B7F9E 001B7FE0 001C4DCA 001C4E8C 001C52E0 001C5382 001C5790 001C57D4
001C5816 001CF632 001CF63C 001D00E2 001D00EA 001D01EE 001D01F6 001D0B76 001D0B7E 00207B4E 00214E78 00214E9C
00214EC0 0022D312 0022E022 0022E1AA 0022E3E6 0022E6F0 0022EA98 0022ECE0 0022ED6E 0022EEBC 0022EFA0 0022F03A
0022F184 0022F206 0022F386 0022F624 0022F6B4 0022F6D8 0022F776 0022F77E 00230BB8 002311EE 0023120E 0023123C
00231264 00231770 00231790 00231B5A 00231B78 00254A30 00254AEC 00254BFA 00254CE6 00254D64 0025516C 002555E6
00255712 00255FAE 003AB32A 003AB3BE 003AB886 003B5B0C
```
**[code] All `LDI:32 #0xFFFFF000` sites (117, mem)** — `[unknown] by address` outside the ones above:
```
000483B6 00053A7E 00053A9C 00053D4A 000549E8 00054A08 00054AA4 00054AC4 00054B60 00054B80 00054BD2 00054BF2
000550B0 000550D0 00055678 00055698 000556B4 000556D0 00055F48 00055FBE 000568E8 00056B64 00056B7C 00056B94
0012AAD8 0012AAF6 0012AC74 0013E984 0013EAD6 0013F8A6 0013FB60 0013FFEE 0014F33C 0014FB94 0015116C 00151300
00151358 001513C6 00151574 001515CC 0015163A 00151720 0015179C 001517CA 00151E48 00151EA8 001526AE 001526FE
00152732 00152DC4 001547E8 00154828 00154916 00154B3A 00154DA8 00154F58 001559AC 0015610A 00156578 00156694
00158E6A 0015A9AA 0015ADEA 0015AE2E 0015B444 0015B73A 00167BA0 00182CCC 00182CE8 00182D10 00182D28 00182D40
00182D60 00182D78 00182E24 00182E4E 00182F16 00182F32 00182F4A 00182F62 00182F98 00182FD4 00183010 0018304C
00183260 0018327C 001832BA 001832F6 00183332 0018336E 0018EFEE 0018F018 0018F08E 0018F0B8 0018F0E4 0018F10E
0018F152 0018F16E 0018F186 001926D8 001A36B4 001B742A 001B7442 001B7F50 001B7F92 001B7FB0 001B7FD4 001C4DBE
001C4E80 001C52D4 001C538A 001C5784 001C57A2 001C57C8 001C57E6 001C580A 00230BC2
```

### b.3 Setter `0x8A974` and getter `0x8A990` callers [code]

**[code]** 19 static references to `#0x0008A974`, all of the computed-indirect form
`LDI:32 #0x0008A974,R12` then `CALL @R12` (no direct `CALL 0x8A974`; no `JMP` to it). Argument `R4` is set by the
immediately preceding `LDI:20 #imm,R4`. This is the codec-size setup region `0x88300`–`0x88CA6` (repeated 6 times for
two banks / three size classes):

| `LDI:32 #0x8A974` | `CALL @R12` | arg site / value | `LDI:32 #0x8AC6E` (mirror) | `CALL @R12` | arg site / value |
|---|---|---|---|---|---|
| `0x88340` | `0x88346` | `0x8833C` `0x780` (1920) | `0x88464` | `0x8846A` | `0x88460` `0x780` |
| `0x88372` | `0x88378` | `0x8836E` `0x500` (1280) | `0x884B4` | `0x884BA` | `0x884B0` `0x500` |
| `0x883A2` | `0x883A8` | `0x8839E` `0x280` (640) | `0x88500` | `0x88506` | `0x884FC` `0x280` |
| `0x883CA` | `0x883D0` | `0x883C6` `0x280` | `0x88578` | `0x8857E` | `0x88574` `0x780` |
| `0x88442` | `0x88448` | `0x8843E` `0x780` | `0x885C8` | `0x885CE` | `0x885C4` `0x500` |
| `0x88492` | `0x88498` | `0x8848E` `0x500` | `0x88614` | `0x8861A` | `0x88610` `0x280` |
| `0x884DE` | `0x884E4` | `0x884DA` `0x280` | `0x8869A` | `0x886A0` | `0x88696` `0x780` |
| `0x8859A` | `0x885A0` | `0x88596` `0x780` | `0x886CC` | `0x886D2` | `0x886C8` `0x500` |
| `0x885EA` | `0x885F0` | `0x885E6` `0x500` | `0x886FC` | `0x88702` | `0x886F8` `0x280` |
| `0x88636` | `0x8863C` | `0x88632` `0x280` | `0x88724` | `0x8872A` | `0x88720` `0x280` |
| `0x8893A` | `0x88940` | `0x88936` `0x780` | `0x88A32` | `0x88A38` | `0x88A2E` `0x780` |
| `0x8896C` | `0x88972` | `0x88968` `0x500` | `0x88A82` | `0x88A88` | `0x88A7E` `0x500` |
| `0x88998` | `0x8899E` | `0x88994` `0x280` | `0x88ACE` | `0x88AD4` | `0x88ACA` `0x280` |
| `0x88A10` | `0x88A16` | `0x88A0C` `0x780` | `0x88B46` | `0x88B4C` | `0x88B42` `0x780` |
| `0x88A60` | `0x88A66` | `0x88A5C` `0x500` | `0x88B96` | `0x88B9C` | `0x88B92` `0x500` |
| `0x88AAC` | `0x88AB2` | `0x88AA8` `0x280` | `0x88BDC` | `0x88BE2` | `0x88BD8` `0x280` |
| `0x88B68` | `0x88B6E` | `0x88B64` `0x780` | `0x88C4C` | `0x88C52` | `0x88C48` `0x780` |
| `0x88BB8` | `0x88BBE` | `0x88BB4` `0x500` | `0x88C78` | `0x88C7E` | `0x88C74` `0x500` |
| `0x88BFE` | `0x88C04` | `0x88BFA` `0x280` | `0x88C9E` | `0x88CA4` | `0x88C9A` `0x280` |

(Rows pair the i-th site of each list in address order; the pairing is for compactness, not a caller relationship.)

**[code]** Totals: 6 × `0x780`, 6 × `0x500`, 7 × `0x280` for each of the two setters. Example full setup chain at
`0x88320`–`0x88346`: `0x8A960` ← `0x2FD000` (`0x50014108`), `0x8A94C` ← `0x1FE000` (`0x50014104`),
`0x8A974` ← `0x780` (`0x5001410C`); other classes use `0x154000`/`0xE1000`/`0x500`, `0x70800`/`0x4B000`/`0x280`
(`0x88382`–`0x883D0`), and mirrored `0x8AC5A`/`0x8AC46`/`0x8AC6E` with the same values.

**[code] Getter `0x8A990` callers: none.** 0 static `#0x0008A990` references, 0 direct `CALL`, 0 occurrences of the word
`00 08 A9 90` in the PLAY6B image (same for the delay-slot address `00 08 A9 8E`). **No static reference found (computed
call not excluded).** Same for every getter in the accessor block (`#s/#g` column above: all `#g = 0`).

### b.4 Other pitch / stride / line-length / frame-pitch paths [code]/[emulator]/[doc claim]

**[code] Yes, there is another identical pitch path:** the mirror bank `0x5001490C` (setter `0x8AC6E`, getter `0x8AC8A`,
same `0xFFFFF800`/`0x7FF` masks at `0x8AC76`/`0x8AC7E`/`0x8AC92`, same 19 call sites with 1920/1280/640 arguments —
table in b.3 right half).

**[code] Other 11-bit fields in the codec banks:** `0x5001411C`, `0x50014128`, `0x5001491C`, `0x50014928` (b.2); their
3 call sites each are at `0x88022`/`0x88068`/`0x880A6`, `0x87FFC`/`0x88042`/`0x88084`, `0x8822A`/`0x8826A`/`0x882A2`,
`0x88204`/`0x88244`/`0x88280`. **[unknown] by address** whether any of them is a stride/line-length field.

**[code] Codec-config halfword path (not a hardware register write):** function `0x89F9E` builds a config block at
`[0x9D325EEC] + offsets` with `STH`: `+0x1804` (`0x8A054`), `+0x1806` (`0x8A064`, known bitrate field,
`docs/KNOWLEDGE-MAP.md` "[code] … `0x89F9E` stores it with `STH` (`0x8A064`, codec config +0x1806), 16 bits"),
`+0x1808` (`0x8A070`), `+0x180E` (`0x8A096`, `LSL #10` + `0xC000` at `0x8A086`), `+0x1820`/`+0x1822` (`0x8A07A`/`0x8A082`),
`+0x1838`–`0x183C` (`0x8A0CE`/`STH 0x8A0D4`, `0x8A0FC`/`STH 0x8A102`, `0x8A120`), `+0x1B88`–`0x1B8C` (`STH 0x8A0A4`, `0x8A0B6`, `0x8A0C8`),
`+0x1B9E` (`0x89F92` / `STH R4,@(R13,R0)` at `0x89F96`, in the function ending at `0x89F9C`), with jump tables
`0xD325C` (`0x89FBA`) and `0xD3274` (`0x8A004`). **[unknown] by address** which
field, if any, carries frame pitch / picture size.

**[code] Picture-engine 11-bit/12-bit fields (different hardware block):** e.g. `0x53DDE`/`0x53DEC` pair writes
`0x4001003C` (clear `0xFFFFF800`, mask `0x7FF`, table source `@(0x114,R8)`); `0x53DFE`/`0x53E1A`/`0x53E36` continue to
`0x4001003E`/`40`/`42`; `0x55686` (`0xFFF`) with `0x55678`/`0x55698`/`0x556B4`/`0x556D0` (`0xFFFFF000`) writes
`0x4001014A`/`4C`/`4E`/`50` from `@(0x2F0,R8)`, `@(0x2F2,R8)`, `@(0x2F4,R8)`, `@(0x2F6,R8)`.
**[doc claim]** `docs/WIDER-VIDEO.md`: "`0x35ECE8` entry + 8, a 12-bit field" (column start); `docs/KNOWLEDGE-MAP.md` §2:
"Picture stage `0x4001xxxx` … tables `0x35ECE8`, `0x35D738` per path | width, height work [C]".
**[unknown] by address** which of these fields is a stride / line length.

**[code] ROM size tables:** `0x35C700` (file `0x31C700`) = `07 80 04 38` (1920×1080), `05 00 02 D0` (1280×720),
`02 80 01 A8` (640×424) — recording output sizes; `0x35ECE8` (file `0x31ECE8`) starts `18 04 00 04 07 C0 04 60 …`
(0x07C0 = 1984 input width); `0x35D738` (file `0x31D738`) = picture sizes/colour offsets (`0x07C0 0x045C`, `0x21E800`).
**[doc claim]** `docs/WIDER-VIDEO.md`: "`0x2413A8` builds the recording resize. It takes the source size **from the picture
itself**, and the output size from `0x35C700` (1920x1080, 1280x720, 640x424). `0x1A27F8` works out the width and height
ratios separately, in steps of 1/256." **[doc claim]** `docs/KNOWLEDGE-MAP.md` line 322: "1984x1080 would need the
recording size table `0x35C700`, many codec and pool immediates, the MOV size and more; where the encoder takes its picture
size is not found. … Saved files stay 1920 wide; wider views are squeezed into them."

**[code] Recording-resize job/hardware path:** `tools/fr-harness/WideProof.java` reads the picture object's pitch at
`OBJ+0x28` (`OBJ=0x9D3A0000`), the engine line at `0x4001FF1E`, job fields at `+0`, `+2`, `+4`, `+8`, `+12`, `+14`, `+16`,
`+20` (source pitch/size/address, destination pitch/size/address), runs `0x2413A8` then `0x1A2258`, and reads
`0x400F0000+0x14`/`0x16`/`0x18`/`0x1A`/`0x20`/`0x22` (ratios, output size, lines). `0x1A20B4` selects resize units
`0x400F0000` (brightness) and `0x401F0000` (colour); `0x1A2258` writes halfwords at base `+0x0E`, `+0x10`, `+0x12`, `+0x14`,
`+0x16`, `+0x18`, `+0x1A` from job fields `+0x44`–`+0x4A`.
**[emulator]** `WideProof` runs (`agentA-stock-WideProof.txt`, `agentA-play6b-WideProof.txt`, same outputs for the pitch
rows): path 2 → "picture 1984 x 1116, line 1984, engine line 1984, colour at +21E800"; recording size 0 →
"brightness: source pitch 1984, 1984 x 1116 at 8D000001 -> pitch 1920, 1920 x 1080 at 8E000000", "colour: source pitch
1984, 992 x 558 … -> pitch 1920, 960 x 540", "hardware brightness: ratio 264/256 across, 264/256 down, out 1920 x 1080,
lines 1984/1920"; size 1 → pitch 1280, lines 1984/1280; size 2 → pitch 640. These are facts about bytes under synthetic
state, NOT camera behaviour.

**[code] Sensor-input row length:** `0x1DBB78` `LDI:32 #0x4000D104,R12` + `STH R0,@R12` (`0x1DBB7E`), `0x1DBB84`
`LDI:20 #0x00800,R0` (2048) + `0x1DBB8E STH R0,@R12` (register `0x4000D106` loaded at `0x1DBB88`); branch
`0x1DBB80 CMP #0x1,R8`, `0x1DBB92 LDI:20 #0x017C0,R0` (6080). **[doc claim]** `docs/ISP-EEPROM-MAP.md`: "`0x4000D106`
= row length … complete set of values the firmware writes is `[unknown]`"; `docs/ROW-TIME-DEPENDENCIES.md`: id 70 changes
`0x1DBB84`/`0x1DBB86` `0x800`→`0xFE0` (4064). **[doc claim]** `docs/WIDER-VIDEO.md` "Limit 1: 2048 columns come in …
`0x4000D104` its start (0). Live view, 720p and 1080p share one value, `0x800` at `0x1DBB84`."

**[code] Other width/height immediate families:** `LDI:20 #0x780` (1920) 93 sites, `#0x800` (2048) 289, `#0x900` (2304)
15, `#0xA00` (2560) 29, `#0x438` (1080) 58, `#0x4B0` (1200) 6; **`#0x7C0` (1984): 0 sites** (1984 is stored as ROM
table data, not as an instruction immediate). **[doc claim]** `docs/WIDER-VIDEO.md` "Sign of a 2048 limit":
"`0xAD536`–`0xAD55E` turns the width into a layout class: up to 512, 1024, 1536 pixels give 1, 2, 3, … both stop at 2048.
… That is inference; the …" — **[code]** the compares are `CMP R1,R0` with `LDI:8 #0x20,R1` (`0xAD53A`),
`#0x40` (`0xAD548`), `#0x60` (`0xAD556`); **`[unknown]`** what consumes that class.
**[doc claim]** `docs/PLAYBACK-FIX-DESIGN.md`/`docs/playback-fix-study/1-route-inventory.md` E5:
"`0x8A974` (`LDI:32 #0x5001410C,R0`), pitch mask `0x7FF` | widen codec pitch register | `V` | clear | `[code]` kmap §14:
2048 or wider cannot be set"; `docs/PARKED-OPTIONS.md`: "Saved file 2048 wide or more | codec pitch register is masked to
11 bits (`0x8A974`)" — both **[doc claim]**, consistent with the [code] above.

---

## (c) Emulator — STOCK CONTROL FIRST

**Harness (created in temp dir only):** `wider-study/PitchProof.java` + `PitchProof.class`; compiled with `javac 21.0.13.1`
against `NikonEmulator.jar` + `lib/*`; run with `java -cp "<temp>;<jar>;<lib/*>" PitchProof <image> <variant>`.
Pattern: `new DebuggableMemory(false)`, `mem.setLogMemoryMessages(false)`, `mem.loadFile(new File(img), 0x40000, false)`
(image **read**, never written; "emulator run" = bytes loaded into RAM), `FrCPUState`, `Platform(new MasterClock())`,
`FrEmulator`, `new FrInterruptController(plat)`, `emu.setContext(...)`, `BreakPointCondition(STOP, null)`, loop over
`emu.onClockTick()`. Logs: `stock-control.txt` (**run first**), `play6b-control.txt`, `stock-all.txt`, `play6b-all.txt`
(all in `%USERPROFILE%\AppData\Local\Temp\opencode\wider-study\`).

**[emulator] Exactly what is stubbed/seeded:** mapped as **plain RAM** (no I/O-port model): `0x50010000` len `0x20000`
(covers `0x5001410C`), `0x9D380000` len `0x10000`, `0x9D390000` len `0x10000`; `STOP = 0x9D380020` holds `0xE0FE`
(`BRA self`); `SP = 0x9D390000`, `RP = STOP`; for each case: `mem.store16(0x5001410C, init)` (synthetic halfword),
`R4 = arg` for the setter, `R0/R1/R2/R12 = 0`, `PC = 0x8A974` (setter) or `0x8A990` (getter); stepping stops at `STOP`.
Variants change only these RAM bytes: `0x8A986 = 0x0F` (`#0xFFF`), `0x8A980 = 0xF0` (`#0xFFFFF000`),
`0x8A99A = 0x0F` (getter `#0xFFF`). **Limits:** no kernel/tasks, no DMA, no external interrupts (interrupt controller
empty), no real flash/SD, no codec hardware, no I/O-port model, no camera; only the two micro-functions are executed.

**[emulator] Stock control** (`b830104a.bin`) — setter PC trace (registers printed *before* each instruction executes):
```
PC=0008A974 R0=00000000 R1=00000000 R2=00000000 R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A97A R0=5001410C R1=00000000 R2=00000000 R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A97C R0=5001410C R1=00000000 R2=00000000 R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A982 R0=5001410C R1=00000000 R2=FFFFF800 R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A984 R0=5001410C R1=00000000 R2=FFFFF800 R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A988 R0=5001410C R1=00000000 R2=000007FF R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A98A R0=5001410C R1=00000000 R2=000007FF R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A98C R0=5001410C R1=000007C0 R2=000007FF R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=0008A98E R0=5001410C R1=000007C0 R2=000007FF R4=000007C0 R12=00000000 RP=9D380020 reg16=0x0000
PC=9D380020 R0=5001410C R1=000007C0 R2=000007FF R4=000007C0 R12=00000000 RP=9D380020 reg16=0x07C0
```
Getter PC trace: `0008A990` (`R12=0`), `0008A996` (`R12=5001410C`, `R4=init`), `0008A998` (`R0=0`),
`0008A99C` (`R0=000007FF`), `0008A99E` (`AND R0,R4` in delay slot), `9D380020` (final `R4`).

**[emulator] Control results (identical, line for line, for stock `b830104a.bin` and PLAY6B base)** — `init=0x0000`;
`R2` is the argument mask, `R4` the post-`AND` argument, `R1` the merged halfword, `reg16` the resulting `0x5001410C`:

| arg (dec / hex) | R1 | R2 | R4 | reg16 | getter run (`init`) → R4 (R0 = `0x7FF`) |
|---|---|---|---|---|---|
| 1984 / `0x07C0` | `0x000007C0` | `0x000007FF` | `0x000007C0` | `0x07C0` | `0x0000`→0; `0x07FF`→`0x7FF`; `0xF800`→0; `0x1800`→0; `0xFFFF`→`0x7FF` |
| 2048 / `0x0800` | `0x00000000` | `0x000007FF` | `0x00000000` | `0x0000` | (same getter row) |
| 2240 / `0x08C0` | `0x000000C0` | `0x000007FF` | `0x000000C0` | `0x00C0` | (same getter row) |
| 2560 / `0x0A00` | `0x00000200` | `0x000007FF` | `0x00000200` | `0x0200` | (same getter row) |
| 4095 / `0x0FFF` | `0x000007FF` | `0x000007FF` | `0x000007FF` | `0x07FF` | (same getter row) |

**[emulator]** With synthetic initial halfwords (`0x0000`, `0x07FF`, `0xF800`, `0xA5A5`) the 11-bit mask behaves as
`reg16 = (init & 0xFFFFF800) | (arg & 0x7FF)`; e.g. `arg=1984, init=0xF800` → `R1=0x0000FFC0`, `reg16=0xFFC0`;
`arg=4095, init=0xF800` → `R1=0x0000FFFF`, `reg16=0xFFFF`. The getter is `R4 = reg16 & 0x7FF` (`R0=0x000007FF`,
`R12=0x5001410C`). **What `0x7FF` does:** the software `AND` at `0x8A988` discards every argument bit above bit 10,
so `2048→0`, `2240→192`, `2560→512`, `4095→2047`; the complementary `0xFFFFF800` at `0x8A982` protects bits 15:11 of the
old halfword; the getter masks the read to 11 bits.

**[emulator] In-memory widened variants** (same two images, identical results): `[VAR]` lines confirm
`@0x8A984=9B020FFF` (`R2=0x00000FFF`), `@0x8A980=F000` (`R2=0xFFFFF000`), `@0x8A998=9B000FFF` (`R0=0x00000FFF`);
PC sequences unchanged (`0008A974, 0008A97A, 0008A97C, 0008A982, 0008A984, 0008A988, 0008A98A, 0008A98C, 0008A98E,
9D380020`; getter `0008A990, 0008A996, 0008A998, 0008A99C, 0008A99E, 9D380020`).

| arg | control | `argFFF` (setter mask only) | `clearFFF` (clear mask only) | `bothFFF` (both widened) | `getterFFF` (getter widened) |
|---|---|---|---|---|---|
| 1984 | `0x07C0` | `0x07C0` | `0x07C0` | `0x07C0` | `0x07C0` |
| 2048 | `0x0000` | `0x0800` | `0x0000` | `0x0800` | `0x0000` |
| 2240 | `0x00C0` | `0x08C0` | `0x00C0` | `0x08C0` | `0x00C0` |
| 2560 | `0x0200` | `0x0A00` | `0x0200` | `0x0A00` | `0x0200` |
| 4095 | `0x07FF` | `0x0FFF` | `0x07FF` | `0x0FFF` | `0x07FF` |

**[emulator]** Clear-mask role with `init=0xF800` (bit 11 set): `arg=1984` → control/`argFFF` = `0xFFC0`,
`clearFFF`/`bothFFF` = `0xF7C0`; `arg=2240` → `argFFF` = `0xF8C0`, `bothFFF` = `0xF8C0`, `clearFFF` = `0xF0C0`.
`[emulator]` `getterFFF`: `R0=0x00000FFF`; `init=0xF800`→`R4=0x800`, `0x1800`→`0x800`, `0xFFFF`→`0xFFF`
(control: 0, 0, `0x7FF`). Stock and PLAY6B control logs differ only in the image-name column (0 real differences).

**[emulator] results are facts about bytes under synthetic state, NOT camera behaviour.** No claim is made — and none can be
made from this harness — that the hardware accepts a wider pitch, that `0x5001410C` is a pitch field, or that any camera
behaviour follows.

---

## (d) Re-proof / disproof of "2048 or more cannot be set"

**[code] + [emulator] As a SOFTWARE statement, re-PROVED in the narrow form and DISPROVED in the broad form:**
- **Proved (software path):** through setter `0x8A974` the value reaching the register's low 11 bits is `arg & 0x7FF`
  (`0x8A988`), the old low 11 bits are cleared by `0xFFFFF800` (`0x8A982`), and the getter `0x8A990` reads back
  `reg16 & 0x7FF`. No argument ≥2048 can pass through this software path: `2048→0`, `2240→192`, `2560→512`, `4095→2047`.
  The 19 static callers per bank only ever pass `0x780`(1920), `0x500`(1280), `0x280`(640). No static reference to any
  other writer of `0x5001410C` was found (computed call not excluded).
- **Disproved (broad "cannot be set"):** the register is a **16-bit halfword** (`STH` at `0x8A98E`) and software preserves
  its upper 5 bits; `[emulator]` `arg=4095, init=0xF800` yields `reg16=0xFFFF` with stock bytes. And the limit is
  **removable in software as byte values**: widening the two setter immediates + the getter immediate in RAM lets
  `2048`, `2240`, `2560`, `4095` reach bits 0–11 (`0x0800`, `0x08C0`, `0x0A00`, `0x0FFF`) with no opcode/branch changes.
  So "2048 or more cannot be set" is a **software-immediate limit**, not a proven hardware limit.
- **[inference, not an answer]** that the 11-bit software mask mirrors an 11-bit hardware field is a plausible reading
  of the code; it is explicitly not used to conclude a hardware ceiling.

**[unknown] What remains about hardware:** (1) whether the codec's pitch field in `0x5001410C` is 11, 12 or another number
of bits; (2) whether bits 15:11 of `0x5001410C` are another field; (3) the unit of the field (pixels / bytes / tiles);
(4) whether the codec reads this halfword at all, and what it does with values ≥2048; (5) which of the two banks
(`0x5001410C` / `0x5001490C`) is used for recording vs playback on the camera ([doc claim] assignments exist for the
base/size pairs `0x50014158`/`0x50014958`, not for `0x5001410C`); (6) whether any wider pitch works on the camera.
**No hardware ceiling is inferred from the software mask.** Settling: SoC/codec manual or camera register read, then a
single-variable camera test built under the README recovery rules; neither was performed here.

---

## (e) Explicit [unknown] list by address, with the trace that would settle each

| Address / range | [unknown] | Settling trace (not inference) |
|---|---|---|
| `0x5001410C`, `0x5001490C` | hardware pitch-field width, unit, meaning; whether bits 15:11 are a separate field; whether the codec accepts ≥2048 | SoC/codec manual for the `0x50014xxx` block; or camera register read/write-back of `0x5001410C`/`0x5001490C` on stock firmware (read-only USB reader `tools/usb-read/UsbRead.exe` if it can reach that range); then a single-variable build + camera test under README "Keeping the recovery hook" |
| `0x5001411C`, `0x50014128`, `0x5001491C`, `0x50014928` | what these four `0x7FF` fields mean; whether any is a stride / line length | codec manual, or camera register reads while switching record modes; emulator trace of `0x87E6C`–`0x888E6` with seeded mode to log every accessor argument |
| all 70 registers of b.1 (except the [doc claim] base/size pairs `0x50014158`/`5C`, `0x50014958`/`5C`) | meanings / units ([doc claim] `docs/ISP-EEPROM-MAP.md` §6: "meanings `[unknown]`") | codec manual; camera register read |
| `0x8A990` (all 70 getters) | callers: **no static reference found (computed call not excluded)** | emulator call-graph trace of `0x87E6C`–`0x89000` and `0x8A900`–`0x8B000` with breakpoints on computed call targets; full jump-table/indirect-call analysis; or camera-side trace |
| `0x89F9E`–`0x8A1xx`, config offsets `+0x1804`, `+0x1806`, `+0x1808`, `+0x180E`, `+0x1820`, `+0x1822`, `+0x1838`–`0x183C`, `+0x1B88`–`0x1B8C`, `+0x1B9E` | which config halfword carries picture size / pitch; how the encoder is told its size ([doc claim] "where the encoder takes its picture size is not found") | codec config manual / encoder program decode (`docs/ENCODER-PROGRAM.md`: "encoder program not decoded"); emulator trace of `0x89F9E` with seeded frame and log of every `STH` |
| `0x53DDE`–`0x56BAA` (42 `0xFFFFF800` sites), `0x55686` and the 234 `0xFFF` sites, 117 `0xFFFFF000` sites | which fields are width / stride / line-length; which belong to the pitch question (roles `[unknown] by address`) | map tables `0x35ECE8`/`0x35D738` fields to `0x4001xxxx` registers by tracing `0x52BD2`/`0x52EB8` in the emulator, then single-variable camera tests |
| `0xAD536`–`0xAD55E` | what the width layout class controls; whether it caps anything | trace its callers/consumer and a single-variable camera test |
| `0x35C700`, `0x35D738`, `0x35ECE8`, `0x1A27F8`, `0x2413A8`, `0x1A2258`, `0x400F0000`/`0x401F0000`, `0x4000D106`/`0x1DBB84` | which of these must change together for a wider saved file; where the encoder gets its picture size ([doc claim] KNOWLEDGE-MAP line 322; [emulator] WideProof only shows resize follows the picture object) | encoder program decode + one-change-per-build camera tests with file measurement |
| `0x8A974`/`0x8AC6E` 19 call sites and their `0x780`/`0x500`/`0x280` argument immediates | which bank/path is active for which mode on the camera; effect of changing them | camera trace of register writes, or single-variable build + camera test under README rules |

---

## Summary (tagged, ≤300 words)

**[code]** The `0x7FF` mask is software: `LDI:20 #0x007FF,R2` at `0x8A984` (file `0x4A984`, `9B 02 07 FF`) drives
`AND R2,R4` at `0x8A988`; `LDI:32 #0xFFFFF800,R2` at `0x8A97C` (file `0x4A97C`) drives `AND R2,R1`; getter
`0x8A998` (file `0x4A998`, `9B 00 07 FF`) drives `AND R0,R4`. The halfword is written by `STH R1,@R0` at `0x8A98E`.
Widening is a Class B immediate change only (file `0x4A986`, `0x4A980`, `0x4A99A`): opcodes, register nibbles and branch
targets unchanged; no program-flow effect as a byte fact. **[code]** A real build needs a new patch-DB id, because
`patch-firmware.js` builds from `d3200-0104-patches.json` (0 changes in file `0x4A900`–`0x4AE00`). **[doc claim]** README:
patch 100, `preflash.py`, one change per build, no hook/boot/loader edits; recovery covers a bad main program only while
the hook runs. **[camera]** `PLAY6B` is on the camera with proven recovery.

**[code]** Yes, another pitch path exists: mirror `0x5001490C` (setter `0x8AC6E`, getter `0x8AC8A`, same masks, same 19
callers with `0x780`/`0x500`/`0x280`). Four more 11-bit fields (`0x5001411C`, `0x50014128`, `0x5001491C`, `0x50014928`),
70 register accessors, 54 `0x7FF`, 42 `0xFFFFF800`, 234 `0xFFF`, 117 `0xFFFFF000` sites enumerated above. Setter `0x8A974`
has 19 computed calls; getter `0x8A990`: no static reference found (computed call not excluded). **[emulator]** Stock control
first, then PLAY6B control (identical): `reg16 = (init & 0xFFFFF800) | (arg & 0x7FF)`; `2048→0`, `2240→0xC0`,
`2560→0x200`, `4095→0x7FF`; getter `R4 = reg16 & 0x7FF`. In-RAM `0x7FF→0xFFF`, `0xFFFFF800→0xFFFFF000` gives
`0x0800`/`0x08C0`/`0x0A00`/`0x0FFF` with unchanged PCs. **[emulator]** results are bytes under synthetic state, not
camera behaviour; emulator has no kernel, DMA, interrupts, flash/SD, codec hardware, I/O model or camera.

**[code]** "2048 or more cannot be set" is PROVED as a software-immediate limit and DISPROVED as a hardware statement.
**[unknown]** hardware field width, unit, upper-bit field, and whether the codec accepts wider pitch: settle with SoC/codec
manual or camera register read, NOT inference.

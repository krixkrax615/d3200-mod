# Playback fix design — 1080p24 64 Mbps in-camera playback (2026-12-27)

Design for Claude Code's new goal: fix in-camera playback of 64 Mbps 1080p24
clips, on base build `MAIN24_HOOK`. Merged from six parallel studies and the
parent's own proofs (all under `docs/playback-fix-study/`); every headline claim
was re-checked against the bytes, disassembly or a harness run.

**STRICT RULE:** DO NOT GUESS AND DO NOT ASSUME. `[code]` = disassembly/bytes/
patch DB/tool sources; `[emulator]` = harness run; `[camera]` = quoted camera
observation; `[doc claim]` = quoted project note; `[inference]` = labelled,
never an answer; `[unknown]` with a settling trace otherwise. Computed calls are
NOT proof of absence. Never promote `[emulator]`/`[inference]` to `[camera]`.

**Context changed** `[camera]`: the recovery hook (patch 100) and a FULL restore
through the resident loader are proven on camera (`README.md` Recovery,
`docs/RECOVERY-HOOK-PLAN.md` Results), so program-flow changes in playback are
now allowed **if each is named with its risk**. NEVER touch the hook region
`0xD5C00`-`0xD5C2B`, the word at `0xDFFFC`, boot code, or `0xE0000` and up.
New code must run only during playback, never at power-on, menu, card handling
or updater. Base build `MAIN24_HOOK` = ids 8,24,40,53,54,56-61,68,70,90,93,96,100;
MD5 `379ad80381428be6042f6134c51ef163` `[camera]`. Every later build must include
patch 100. Old 30/15/12-frame clips must keep playing.

**Limits:** no firmware build, SD card, flash, USB, commit or push. Harnesses
and logs only under `%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\`.
New repo files: this document plus the seven study files. No existing file was
modified.

---

## 0. Sources and byte conventions

`[code]` Main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`
(1,083,826+ lines, address column 8 hex digits); decoded stock image
`...\decoded-d3200\b830104a.bin` (13,107,198 B); **BASE build decoded main
program** `%USERPROFILE%\Projects\d3200-mod\firmware\recovery\main24-hook-main-program.bin`
(13,107,200 B, MD5 `a16c0fcc6224b3322467eaaaa1429702`, contains patch 100 hook at
file `0x95C00` and patch 96 at mem `0x63D1A`, vector `0x9FFFC = 000d5c00`,
CRC field `60 AD`); stock control `firmware/recovery/stock-1.04-main-program.bin`;
patch DB `tools/d3200-0104-patches.json` (100 sets); `tools/preflash.py`;
`tools/verify-image.py`; emulator classes/jar under
`tools/nikon-firmware-tools/Java/Emulator/batch_build/`; harnesses
`tools/fr-harness/*.java` and `...\Temp\opencode\frproof\`. `[code]` ROM data
big-endian; `mem = file_offset + 0x40000`; decoded-image offsets
`0xA0000`-`0xBFFFF` are the "read but not written" hole corresponding to resident
flash `0xE0000`-`0xFFFFF`.

Study files: `0-parent-candidate-proof.md` (parent), `1-route-inventory.md`,
`2-consumer-census.md` (consumer census), `3-exact-bytes.md`,
`4-emulator-proofs.md`, `5-startup-reachability.md`,
`6-test-plan-and-risks.md`.

---

## 1. The problem, as proven

`[camera]` `MAIN24_HOOK` records 1080p24 at 63.1 Mbps and 720p60 at 64.8 Mbps;
720p plays in camera, 1080p does not. `GOP720` (ids 8,24,40,96; patch 96 =
15-frame groups) plays 64 Mbps 720p60 **with sound**. 64 Mbps 1080p GOPs
measure 4.18–4.51 MB; stock refused a 3,953,857-byte GOP (exit 4, 0 frames
sent). ids 94/95 broke playback (see §2). `MAIN24_80` records ~14 Mbps.

`[code]`+`[emulator]` Four GOP buffers of `0x300000` (3,145,728 B) at
`0x6E4C2`/`0x6E4D2`/`0x6E4E0`/`0x6E4EE`; layout `0x6E464`; three limit
compares `0x70C82`/`0x70F56`/`0x71172` (`CMP #0x300000; BLS pass`); 4th check
`0x70B2A` against `0x300000 - R11` (`0x70AC8`, `0x70ACE`; R11 dynamic from
`0x70A80`-`0x70A8C`). `PlayProof` on stock and base is identical: region 1 used
`0x1C3C800` (28.2 MB of 64), region 2 58.7 MB, `0x71550` returns the four
group buffers, three checks accept 1,519,088 B and 3,145,728 B and reject
4,514,107 B, 4,980,736 B, 4,980,737 B, 6,291,456 B. So the proven ceiling from
the three checks is **`0x300000` = 3,145,728 B**; the 4th check's runtime
threshold is `[unknown]`.

`[code]` Playback accepts group lengths 12/15/24/30 only: validator
`0x6FC62`-`0x6FC9A`, `0x6FC6A ADD2 #-0x0C,R0`, `0x6FC6C LDI:8 #0x13,R12`,
`0x6FC6E CMP R12,R0`, `0x6FC70 BNC:D 0x6FC80` (error path: log `0xD28F4`,
`R4=0xFF`, `JMP 0x6FDC8`), `0x6FC74 LDI:32 #0x000D2C60,R12`,
`0x6FC7A LSL #2,R13`, `0x6FC7C LD @(R13,R12),R12`, `0x6FC7E JMP @R12`.
`[code]` Table `0xD2C60`-`0xD2CA8` = 19 words, `0x0006FC9A` (valid) at indices
0, 3, 12, 18 (lengths 12, 15, 24, 30), `0x0006FC80` (error) elsewhere.
`[code]` Only ONE static reference to `0xD2C60` exists in the whole main
disassembly (`0x6FC74`); `0xD2CAC` is the adjacent in-use 8-entry jump table
(`0x70DAA`), so extending the validator table in place is destructive.
`[code]` `[file_info+0xD8]` (group length) comes from the file's sample tables
via `0x678AE`/`0x7B45A`/`0x6799C`; `[playback_ctx+0x18]` is set at `0x6FC68`.
`[code]` Recorder group length comes from getter `0x63D02` (8-case table
`0xCFC84`) whose case-0 leaf is `0x63D16 = C0C4` (`LDI:8 #12,R4`); patch 96
changed case 1 `0x63D1A` `C1E4`→`C0F4` (30→15) for 720p60 `[camera]`+`[code]`.

---

## 2. Every route considered (item 1)

`[code]` `1-route-inventory.md` lists ~50 routes in 9 groups, 119 route-related
byte ranges / 539 distinct bytes (103 merged ranges) with exact mem/file
addresses, class (`V`/`V*`/`P`), forbidden-region and playback-only status:
recording-side GOP shrink; playback acceptance; buffer enlargement; buffer
relocation; window/register changes; limit compares; decoder/codec address
space; bitrate/level changes; file/container changes. `[code]` 0 of those ranges
overlap hook `0xD5C00`-`0xD5C2B`, vector `0xDFFFC`, boot `0x40000`-`0x40DFD`,
or `0xE0000`-up. This is an inventory, not a recommendation.

**Why ids 94/95 broke playback: `[unknown]`** `[code]`+`[emulator]`.
`PatchCompareProof` reproduction (stock control first): id 94 = four 6 MB
buffers, 40.236 MB region-1 usage, 24 MB buffer span, playback window left at
`0x600000` (12 MB), 4th-check threshold `0x5FFFF8`; id 95 = four 4.75 MB buffers
`0x4C0000`, 35.236 MB region-1 usage, 19 MB span, `0x980000` in **both** window
registers (`0x888C0` playback and `0x888E2` recording), threshold `0x4BFFF8`.
In both, 4,514,107 B goes refused→accepted and the `0x71A18` decode loop is
identical (453 iterations); `[SUBMIT] codec_addr(+0x14)=00C00100` for idx=0 in
all variants. `[camera]` id 94: exit 3, losses in buffers 2/3; id 95: exit 3,
stock-rate clips fail too. H1–H5 of `PLAYBACK-DEEP-DIVE.md` §7 remain
`[inference]`: the numbers fit H1 (window too small) for id 94 but contradict it
for id 95; H2 (recording-window mistake), H3 (shifted region-1 areas), H4
(size-register field width), H5 (level 4.1/decoder speed) are untestable without
hardware. What would settle it: SoC/codec manual, camera tests with runtime
register reads, isolated builds. No cause is asserted.

`[code]` Route chosen for the design: keep the **stock** 3 MB buffers and limits
unchanged, make the recorder produce ~6-frame GOPs, and make playback accept a
6-frame GOP while keeping 12/15/24/30 accepted — via a **relocated** jump table,
not an in-place table extension.

---

## 3. Consumers of the group length and of audio per chunk (item 2)

The complete by-address census is `2-consumer-census.md`. Proven here:

- `[code]` Validator chain and table as in §1; `[playback_ctx+0x18]` consumer
  census, reader-task GOP descriptors, display cadence `0xD2CCC`, trick-play
  `0xD2CAC`/`0x70DAA`, per-frame submit `0x7185A`, decode_cc `0x71A18`,
  `0x89E54` are catalogued in `2-consumer-census.md` with exact addresses.
- `[code]` Audio per chunk: `0x67736`-`0x67860` writes `[R8+0xF0]` from
  **timescales** (outer `[R8+0xCC]`, inner `[R8+0xE0]`), with proven constants
  `0x5A00`, `0x5DD8`, `0xBBB0`, `0x5DC0`, `0x2D00`, `0x2EEC`, `0x2EE0`,
  `0x5622`, and error strings `0xD0B78`/`0xD0B48` with `0xFF`; no read of the
  group length inside that routine. `[code]` `0x6FDA6`/`0x6FDA8`/delay slot
  `0x6FDAC`/`0x6FDC4` copy `[R9+0xF0]` → `[R8+0x38]` of the playback context.
  `[camera]` GOP720 (15-frame chunks) played with sound; `[unknown]` whether a
  6-frame 1080p24 clip has sound — settle with the camera test.
- `[code]` Recorder getter `0x63D02` case-0 leaf is `0x63D16`; four callers
  `0x63FDE`, `0x641AA`, `0x64A6A`, `0x6CB84` (the last with delay slot
  `0x6CB86 MOV R8,R4`, R8 from a 7-way `LDI:8` dispatch `0x6CB66`-`0x6CB7C`).
  `[code]` Downstream: remaining-time estimate `0x64008`-`0x6405C` (table
  `0xCFCBC`, constants `5760,14400,7200,3600,5760,12000,6000`, divisor
  `0x26BB6A`), size estimate `0x641D6`-`0x642E6` (table `0xCFCD8`), **`0x64A70
  ST R4,@(R13,R8)` writes `[0x9D28A538+4] = [0x9D28A53C]` = group length**
  (closes an earlier unknown), chunk-end threshold `0x65812` (`counter < g`),
  `0x66186` encoder arithmetic (`(HQ_bytes_per_s × g)/fps_const`, table
  `0xCFD48`), `0x64D7C`→`0x6A27C`→`0x8A0A6` codec halfword `(g<<8)|0x15` at
  `[0x9D325EEC]+0x1B8A`, `0x6CA28` 32-entry rounding (`0x6CBB8`/`0x6CBD2`/
  `0x6CC00`), and second getter `0x63D34` (returns 0/1, not g).
- `[code]` Playback `[playback_ctx+0x18]` consumers: ten `LDI:8 #0x18,R13` +
  `MULU R1,R0` sites in `0x721FA`-`0x72320` (g × `[ctx+0x08]` then ×1/2/4/8),
  reader-task GOP descriptors and 30-entry tables, `0x7043E`/`0x70558`
  (`CMP #2,g`, g divisor), `0x6F270`/`0x72ADA` (g as divisor/multiplier),
  display cadence `0xD2CCC`, trick play `0xD2CAC`/`0x70DAA`, per-frame submit
  `0x7185A`, decode_cc `0x71A18`, `0x89E54`. `[code]` Audio per chunk: full
  both-branch trace of `0x67736`-`0x67860`, all constants and both error paths,
  every `[+0xF0]`/`[ctx+0x38]` consumer — **no group-length read proven**.
- **`0x63D16` mode/users (Claude Code's point 3)** `[code]`: changing that leaf
  changes **only case 0's returned value**; cases 1–7 and the default keep their
  BASE immediates (case 1 = 15 from patch 96; cases 2/3 = 15; case 5 = 24;
  cases 4/6/default = 12; case 7 = 0), and `0x63D34`'s table `0xCFCA0` is
  untouched. `[code]` Case 0 ⇔ mode index 0 ⇔ `[settings+0x10] = 0` via the
  7-word table `0xCED98` at `0x631FC`/`0x6322C` (permutation
  `{0,1,2,3,5,6,4}` of `[settings+0x10]` into `[config+0x14]`), and ⇔
  timescale 24000 (`0x5DC0`) at `0x6CB12` (`[0x9D28FDCC]`). `[code]` No 1:1 /
  crop patch site overlaps these structs (computed accesses `[unknown]`).
  `[unknown]` **which capture mode** (1080p24, 1080p30, 720p, 1:1) selects case
  0: the `KNOWLEDGE-MAP.md` "24p 12, 60p 30, 30p 15, 50p 24, 25p 12" line and
  the German ROM string table at `0x6F0640` (`1920x1080; 24p`, etc.) are
  `[doc claim]`/`[code]` bytes with **no static reference** to that table, so no
  mode name is proven. Settling trace: find the writer of `[settings+0x10]`
  (`settings = [R9+4]` for `0x62FA8`), the writer of `[0x9D28FDCC]`, the caller
  of `0x63498`, and map to `0x35C5D8`/`0xCFD48`/`0xCED6C`/`0xCED98`/`0x6F0640`;
  or record on camera and read `[0x9D28A53C]`. `[camera]`+`[code]` patch 96 at
  case 1 is proven to be the 720p60 path (15 frames/group, plays with sound).
- `[code]`+`[emulator]` With g=6 the proven arithmetic changes (exact
  expressions in `2-consumer-census.md` §4): `(g<<8)|0x15` = `0x0615` instead
  of `0x0C15`; `const/g` estimates (idx0: 960 instead of 480); chunk-end
  threshold `counter < 6`; 32-entry rounding to multiples of 6; ten playback
  multiply sites linear in g; `0x7043E`/`0x70558` `CMP #2,g` still passes.
  `[unknown]` the camera-visible outcome of any of these values, whether the
  encoder accepts g=6, whether `[file_info+0xD8]` then reads 6, and whether the
  codec program `0xB1400`-`0xCD224` has its own GOP limits. Settle with the
  build+record test, off-card `stsz`/`stss`, USB read of `[ctx+0x18]`, and
  emulator runs of the §2.3 consumers with seeded g.

---

## 4. Chosen design — exact bytes (item 3, Claude Code's point 1)

### 4.1 preflash.py constraint and the FINAL range

`[code]` `tools/preflash.py` refuses any non-stock byte in PROTECTED **memory**
ranges (end exclusive): `(0x40000,0x40E00)` start-up code,
`(0xD4A38,0xD5C00)` space below the hook, `(0xD5C2C,0xDFFFC)` space above the
hook and the vector table; it also requires patch 100's 44 hook bytes at
`0xD5C00`, vector `0xDFFFC = 0xD5C00`, correct block1 CRC and stock header/block0.

**The withdrawn candidate**: a new table at mem `0xD7300` (file `0x97300`),
inside `(0xD5C2C,0xDFFFC)` — rejected by `preflash.py`. Actor A's route
inventory still lists it; it is **excluded**.

**FINAL range to allowlist** `[code]`: **file `0x517300`–`0x517363` = mem
`0x557300`–`0x557363`**, 100 bytes / 25 words, in the all-`0xFF` run
file `0x517280`–`0x51C727` (mem `0x557280`–`0x55C727`, 21,672 B). Proven:
- `[code]` 0 32-bit BE word references anywhere in the BASE or stock image
  (aligned or any-offset, mem or file semantics) point inside; nearest refs
  `0x55708B` (0x275 below) and `0x557BDD` (0x87A above);
- `[code]` 0 static `LDI` constants, 0 direct branch targets, 0 `; 0x`
  annotations, 0 `Dfr` disassembly sections into it;
- `[code]` outside all three `preflash.py` protected ranges, hook region, vector
  word, boot code, `0xE0000`-up;
- `[code]` sector `0x540000`–`0x55FFFF` (`AND #0xFFFE0000` alignment). In the
  R830 loader's **third erase** (`0x800816A0`: `0x100000` len `0xBC0000`) and
  **first write** (`0x800816BE`: `0x100000` len `0xBC0000`, file offsets
  `0xC0000`-`0xC7FFFF`), i.e. written **before** the startup sector's last
  write (`0x800816F0`: `0x40000` len `0xA0000`) that contains the hook and
  `[0xDFFFC]`. Main updater order matches (`0x456538` erase, `0x4565D2` first
  write, `0x4565EC` last write). `[code]` Therefore an interrupted flash/restore
  cannot leave a bootable main program with a blank table while hook/vector are
  written; blank `[0xDFFFC]` leaves the resident loader in control
  (`docs/RECOVERY-DEEP.md` §1.1; `[camera]` an interrupted restore was recovered
  by re-inserting the card). `[unknown]` any other hardware/codec consequence of
  that blank region → camera test (flash risk; not performed).

`[emulator]` In-memory simulation of `preflash.py`'s checks on the final
candidate block (no file written): length `0xC80000`,
`crc_hqx(block[:-2],0)=0x3D8D` == CRC field, hook intact, vector `0xD5C00`,
all three protected ranges stock, every changed byte outside them. Structural
only — not proof the build works.

### 4.2 Exact byte set (two builds, one variable each)

`[code]` Encodings verified with `Dfr` on the exact bytes:
`A5A0` = `ADD2 #-0x06,R0`; `C19C` = `LDI:8 #0x19,R12`; `C064` =
`LDI:8 #0x06,R4`; `9F8C 0055 7300` = `LDI:32 #0x00557300,R12`.
`[code]` `BNC` = branch on C==0 (`FrInstructionSet.java:1822-1831`); with
`0x19` = 25, valid indices are 0..24 (lengths 6..30 for base 6).

| file offset | mem | BASE bytes | proposed | `[code]` effect | build |
|---|---|---|---|---|---|
| `0x2FC6B` | `0x6FC6B` | `40` | `A0` | `0x6FC6A A540`→`A5A0`: `ADD2 #-0x0C`→`#-0x06` (index = length − 6) | 1 |
| `0x2FC6D` | `0x6FC6D` | `3C` | `9C` | `0x6FC6C C13C`→`C19C`: `LDI:8 #0x13`→`#0x19` (range 19→25) | 1 |
| `0x2FC77`–`0x2FC79` | `0x6FC77`–`0x6FC79` | `0D2C60` | `557300` | `0x6FC74` immediate `0x000D2C60`→`0x00557300` = `LDI:32 #0x00557300,R12` (new table base) | 1 |
| `0x517300`–`0x517363` | `0x557300`–`0x557363` | 100 × `FF` | 25 words | new jump table: `0x0006FC9A` at indices 0, 6, 9, 18, 24 (lengths 6, 12, 15, 24, 30); `0x0006FC80` elsewhere | 1 |
| `0x23D17` | `0x63D17` | `C4` | `64` | `0x63D16 C0C4`→`C064`: `LDI:8 #12`→`#6` (recorder case 0) | **2** |

`[code]` New table bytes (big-endian words, in order):

```
0006FC9A 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80
0006FC9A 0006FC80 0006FC80 0006FC9A 0006FC80 0006FC80
0006FC80 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80
0006FC9A 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80
0006FC9A
```

`[code]` Build 1 (playback acceptance only) = 105 changed bytes + CRC field
file `0xC7FFFE`–`0xC7FFFF` `60 AD`→`FB 50` (`crc16` over the 13,107,198 decoded
bytes); Build 2 (adds `0x23D17`) = 106 changed bytes + CRC `3D 8D`. `[code]`
CRC = CRC-16/CCITT (init 0, poly `0x1021`, MSB-first), same as
`tools/verify-image.py` `crc16` / `binascii.crc_hqx`; BASE field verified `0x60AD`.
`[code]` No opcode or register byte is changed anywhere; the stock `0xD2C60`
table (including `0xD2CAC`), hook, vector, boot code and `0xE0000`-up stay
byte-unchanged in both builds. `[code]` `preflash.py` structural checks must be
run on the actual built update file by Claude Code.

**How the start is redirected:** `[code]` No redirect of the program start is
made. The validator's computed dispatch `0x6FC7E JMP @R12` is redirected by
changing the `LDI:32` immediate at `0x6FC74` from the stock 19-entry table
`0xD2C60` to the new 25-entry table `0x557300`. With `ADD2 #-6` the index is
`length − 6`; with range `0x19` the `CMP`/`BNC` accepts indices 0..24; the new
table sends 6/12/15/24/30 to `0x6FC9A` (valid) and everything else to
`0x6FC80` (error). `[code]` `0x6FC80`/`0x6FC9A` themselves, all branch opcodes,
conditions and displacements are unchanged.

---

## 5. Named program-flow changes and their risks

Each change named with its risk (the new context allows this if named):

| # | change | class / effect | named risk |
|---|---|---|---|
| 1 | `0x6FC6A A540→A5A0` (file `0x2FC6B`) | Class B immediate, but changes a **computed jump-table index** (control-flow effect) | Wrong index → jump to data/unrelated code; main may not reach the menu; recovery covers a bad main program only while the hook runs (`BRICK-SAFETY.md` 2026-12-27 update; `[camera]` full restore worked) |
| 2 | `0x6FC6C C13C→C19C` (file `0x2FC6D`) | Class B immediate, changes the **`CMP R12,R0; BNC:D` outcome** | Without relocation, index 24 reads `0xD2CC0` = `0x00071064` from the in-use `0xD2CAC` table `[emulator]`; brick risk as 1 |
| 3 | `0x6FC74 9F8C 000D 2C60 → 9F8C 0055 7300` (file `0x2FC77-79`) | Class B immediate, changes the **computed jump base** of `JMP @R12` at `0x6FC7E` | If the 100 new table bytes are not programmed, `JMP` executes blank flash `0xFFFFFFFF`. Sector `0x540000`-`0x55FFFF` is erased in pass 3 and written in pass 1 of both writers `[code]`; flash state after a cut is `[unknown]` |
| 4 | 100 new ROM bytes at `0x557300`-`0x557363` | **Jump-table entries = branch targets** (Class A data, control-flow effect) | Wrong word sends `0x6FC7E` to arbitrary code; `[code]` 0 word-valued references into the window, 0 `Dfr` sections; `[unknown]` computed/runtime references to that sector |
| 5 | `0x63D16 C0C4→C064` (file `0x23D17`, Build 2 only) | Class B **value** immediate only | Changes a value read by the recorder; `[code]` census says no static reference from boot/menu/card/updater; `[unknown]` runtime reads. `[unknown]` whether the encoder honours 6 |
| 6 | CRC field `0xC7FFFE` (`FB50` / `3D8D`) | Normal build step required by `preflash.py` | `[unknown]` whether the camera checks the CRC at boot; it is checked at update `[code]` |

`[code]` No new *instructions* are inserted; the change is four immediates plus
100 words of data, all inside playback-only data paths (§7). `[doc claim]`
Earlier user-approved exceptions were the three playback limit immediates
`0x70C82`/`0x70F56`/`0x71172` (for builds now Rejected); boot/header/checksums
and the forbidden regions were never loosened and remain so.

Full risk register R01–R24 and named exception list E1–E12 are in
`6-test-plan-and-risks.md`.

---

## 6. Emulator proofs with a stock control (item 4, Claude Code's point 2)

All `[emulator]` with a **stock control first**; images loaded into
`DebuggableMemory(false)` RAM at `0x40000`, candidate bytes applied in emulator
RAM only, no firmware file written. Limits: no kernel/µITRON, DMA, external
interrupts, real flash/SD, codec hardware, I/O-port model or camera; results are
facts about bytes under synthetic state, NOT camera behaviour.

**Controls** `[emulator]`: `PlayProof` 21/21 identical lines on decoded stock
and base; `PatchCompareProof` first 546 non-input lines identical (base exits 1
at `orig mismatch id 8 mem 27A352`); `Group6Proof`/`Group6MinProof` identical.
`[emulator]` The only differing line stock↔base across all driver runs is getter
case 1 (30→15, patch 96) — so patch 96/100 do not alter the three size-check
routines or the layout.

**Validator paths** `[emulator]` (`PlaybackValidatorProof.java`,
`Group6Proof`-style breakpoints `0x6FC80`/`0x6FC9A`):

| length | STOCK | BASE | Build 1/2 candidate |
|---|---|---|---|
| 6 | REJECT | REJECT | **VALID `0x6FC9A`** |
| 8 | REJECT | REJECT | REJECT |
| 12 | VALID | VALID | VALID |
| 15 | VALID | VALID | VALID |
| 24 | VALID | VALID | VALID |
| 30 | VALID | VALID | VALID |
| 31 | REJECT | REJECT | REJECT |

`[emulator]` Candidate `0x6FC74` reads back `9F8C 0055 7300`; `R0/R13/R12`
dumps and `JMP @R12` targets are in `3-exact-bytes.md` §4.

**Reader/chunk path with synthetic 6-frame data** `[emulator]` (Claude Code's
point 2; `PlaybackChunkPathProof.java`, `Agent4Path.java`):
- Stock control, `[INFO+0xD8]=6`: stops at `REJECT 0x6FC80` (tick 9–10);
  continuation stops at `0x6FDC8` (`LEAVE`); log string `0xD28F4`, logger
  `0x197C28`, `R4=0xFF`→`0xFFFFFFFF`; `[ctx+0x18]=6`, `[ctx+0x38]=0`;
  **never reaches** `0x6E464`, `0x70C7E`, `0x70F52`, `0x7116E`, `0x70B20`,
  `0x67736`, `0x6FDA6`, `0x6FDC4`.
- Candidate, same seeds: `VALID 0x6FC9A` → `[R9+0xDC]`→`[ctx+0x1C]` →
  real getter `0x6ADBE` (computed call, executed) → `0x6FCEA`-`0x6FD1E` →
  `0x6FDA6`/`0x6FDA8` → `0x6FDC4` (`[R9+0xF0]`→`[ctx+0x38]`) → `0x6FDC8`
  (`LEAVE`) → **`RET 0x6FDCE`** (tick 89–91). Stop reason: terminal breakpoint
  at `RET`; no exception, unmapped memory, hardware poll, `INT #0x40` or tick
  limit. `[emulator]` `[ctx+0x38] = 0x5A00` (parent harness) / `0x2D00`
  (agent D harness, the value the real `0x67736`-`0x67860` code produces for
  `[CTX+0xCC]=0x61A8`, `[CTX+0xE0]=0x5DC0`); both are synthetic, labelled.
  `[ctx+0x18]=6` is the only length-dependent difference vs a stock 12-frame
  group, which takes the same PC sequence from `0x6FC9A` onwards.
- `[code]` The three size checks, 4th check and audio-per-chunk routine are in
  **other** functions with no static call from this path (computed call not
  excluded); they were run as separate entry points: layout `0x6E464` (949/952
  ticks, 37 identical slot values), three checks with synthetic sizes
  1,519,088 / 2,095,842 `[camera]` GOP720 / 3,145,728 / 3,953,857 `[camera]` /
  4,514,107 `[camera]` / 4,980,736 / 6,291,456, 4th-check prologue (with
  descriptors zeroed, `R11=8`, threshold `0x2FFFF8` = 3,145,720), and
  `0x67736`-`0x67860` cases A–E with synthetic timescales (stops at the real
  breakpoints, `[CTX+0xF0]` values and error path `0xD0B48` with `0xFF`).
- `[emulator]` `DecodeLoopProof` ALL/ALT/NONE and `DispTaskProof` ALL/ONE on
  both images: identical visit counts; `DispTaskProof ONE` reaches `exitCode=3`
  at `0x7241C` under a modelled kernel. Timescales/size inputs' provenance is
  stated in `4-emulator-proofs.md` §5.0; **none** is presented as the predicted
  size of a 6-frame group.

**What this proves:** the candidate makes a synthetic 6-frame GOP take the same
validator→audio-copy path as a stock 12-frame GOP, and keeps 12/15/24/30 on the
valid path. `[unknown]` whether that is enough on the camera (§10).

---

## 7. Start-up unreachability (item 5)

`[code]` `5-startup-reachability.md`: census of 1,083,826 disassembly lines —
**0** static references from boot (`0x40000`-`0x40DFD`), kernel/task start,
start-up loader, updater, writer, update-UI, card/FAT, file API, menu API,
settings service, descriptor readers and MenuText regions (31,766 lines) into
any candidate byte range; 0 direct calls and 0 computed-call annotations from
those contexts into the whole playback core `0x65000`-`0x90000`. All exact
changed-byte sites have 0 direct/annotation/immediate/word refs — "no static
reference found (computed call not excluded)". Appendix A lists all 360 refs
with caller region and function.

`[code]` Start-up chain: `0xFFFFC` → resident `0xE0000`-`0xE029E`
(`0xE0292 LD @R0,R1`, `0xE029E JMP @R1`) → vector `0xDFFFC` → hook
`0xD5C00`-`0xD5C2B` (reached at power-on, **must not be touched**) →
`0x40000` → `0x40F02` task table `0xD3468`. `[code]` The only static data link
from boot/kernel code to playback code is task-table words
`0xD3B7C = 0x000692D8`, `0xD3B98 = 0x00069320`, `0xD3BB4 = 0x00069290` →
movie-ctl task bootstraps → decode tasks `0x71A18`, `0x71574`, `0x71C90`.
`[unknown]` whether the kernel creates/starts tasks 65–67 at power-on — settle
with a kernel-capable emulator (the dispatch model of
`docs/loader-full-trace-study/7-scheduler-gap.md`) or a camera TCB read (never
with ids ≥53 installed).

`[code]` FINAL-range follow-up (§7 of that study): 0/0/0/0 static census from
all 13 contexts into file `0x517300`-`0x517363` / mem `0x557300`-`0x557363`;
disjoint from all protected/forbidden regions; sector and erase/write passes
as §4.1. `[emulator]` Real-byte reset runs (stock control + BASE, 12/18 poll
seeds) stop at the hardware-poll boundary `0x1E1C54`/`0x1E1D16` with **NONE**
of the 18 candidate ranges (including the final range and the four immediate
sites) reached. `[unknown]` all behaviour past that boundary; computed
`CALL @Rn`/`JMP @Rn`, 17 unannotated computed calls, runtime blank-flash use.

---

## 8. Old 30/15/12-frame clips (item 3)

`[code]`+`[emulator]` The new table has valid `0x0006FC9A` at indices
0 (6), 6 (12), 9 (15), 18 (24), 24 (30); range 25 and base 6 cover lengths
6..30; 31 rejects. Stock control and BASE control reject 6, accept 12/15/24/30,
reject 31; Build 1 and 2 accept 6 and keep 12/15/24/30 valid, reject 8/31.
`[code]` The original `0xD2C60` table and `0xD2CAC` are untouched, so no
trick-play/dispatch path is lost. `[unknown]` what the camera does with an
existing 30-frame clip under any variant — no such build has been flashed; the
camera test plan's old-clip regression suite settles it.

---

## 9. Camera test plan (Claude Code's split, item 3)

Full ordered plan with R01–R24 risks, E1–E12 exceptions, ask-first USB reads
and repeated BACK-OUT at every step: `6-test-plan-and-risks.md` §(c). Key
elements:

- **[camera]**/`[doc claim]` BACK-OUT: copy `main24-hook-main-program.bin`
  (13,107,200 B, MD5 `a16c0fcc6224b3322467eaaaa1429702`) to card root as
  `R8300000.BIN`, full battery, USB unplugged, hold movie record, groups of 3
  blinks = main write, slow blink = success; battery/card out then battery in,
  **delete the file**. Recovery covers a bad main program **only while the hook
  still runs**; a fault in the hook, `0xDFFFC` or the resident loader is not
  covered. Never leave an `R830` file; never put an `L830????.BIN` on a card.
- **Split order**: Claude Code suggested build 1 = acceptance-only (old clips
  must still play), build 2 = + `0x63D17`. Agent F's plan currently has the
  reverse (recorder-only first, to falsify the encoder with `ffprobe stsz` before
  any program-flow change). Both orders are compared explicitly in
  `6-test-plan-and-risks.md` §(c) "Variable-split order"; **the choice is
  Claude Code's/user's**. Byte sets: acceptance-only = the four immediate sites
  + 100 table bytes + CRC `FB50` (105+2 bytes); build 2 adds `0x23D17` and CRC
  `3D8D` (106+2).
- **One variable per build**; include patch 100 in every id list; verify with
  `tools/verify-image.py` (size 13,893,762; 0 unexpected bytes; block CRCs;
  inverse round-trip == stock MD5 `4aa15d2a092a0ae8a84672394a553fc2`) AND
  `python tools/preflash.py` on the actual update file; MD5-check after card
  copy; `[code]` those checks are structural only (no opcode/branch/class
  checker).
- **Clips/observations**: fresh normal-rate clip; old 30-, 15-, 12-frame clips;
  fresh 720p60; fresh 64 Mbps 1080p24; observe picture, sound, lost frames,
  player behaviour, freeze, card light; measure GOP sizes off-card with
  `ffprobe stsz` / packet sizes (largest GOP, frames per GOP, bitrate, level);
  `[code]` the recorder change targets getter case 0 ⇒ mode index 0 ⇒
  timescale 24000 at `0x6CB12`, but **[unknown]** whether that is the 1080p24
  capture mode (no capture-mode name is proven), so the recorded clip's frame
  rate and `[0x9D28FDCC]` timescale are part of what the measurement must
  establish rather than an assumption;
  ask-first `UsbRead.exe` reads only (`0xFC01`/`FE34`/`FC02`), never `0xFC32`/
  `0x20736A`/`0x2072E0`; no USB while ids ≥53 installed (except 94/95) — decide
  with the owner whether patch 100 triggers that ban before any USB read.
- **Falsification** (decision rules, not predictions): if measured 64 Mbps
  1080p24 GOPs are still ~4 MB / 12-frame groups, `0x63D16` did not shorten
  them → short-GOP route disproven; if any old clip regresses → back out; if
  fresh 64 Mbps 1080p24 still fails despite a ~6-frame GOP and acceptance →
  the validator was not the only blocker; `[unknown]` decoder/level/throughput.
- **No claim that any test will pass.**

---

## 10. Risks and unknowns

Risks R01–R24 (validator index/range/base, jump-table entries, computed-jump
target, new playback-only code, old clips, buffer/window/codec addresses,
audio-per-chunk `[unknown]`, H.264 level 4.1 / decoder throughput `[unknown]`,
forbidden regions, hook/loader faults outside recovery, code outside playback,
power loss during flash, wrong-size/wrong-layout `R830`, `L830`, stock update
removing hook, USB with ids ≥53, CRC/structural limits, buttonless restore,
`preflash.py` allowlist and R830 sector ordering) — each with addresses, tags,
proven facts, `[unknown]` + settling trace, scope and back-out in
`6-test-plan-and-risks.md`.

Explicit `[unknown]`s with settling traces:
- Whether the encoder honours 6-frame GOPs, whether `[file_info+0xD8]` then
  reads 6, and whether such a GOP is ≤ 3,145,728 B at 64 Mbps → record a clip,
  `ffprobe stsz` off-card, camera playback (flash risk; not performed).
- Audio for a 6-frame 1080p24 clip → camera test (`[camera]` GOP720 15-frame
  chunks played with sound).
- Which **capture mode name** corresponds to getter case 0 (index 0 /
  `[settings+0x10]=0` / timescale 24000 are `[code]`-proven; the name is not)
  → writer of `[settings+0x10]`, writer of `[0x9D28FDCC]`, caller of `0x63498`,
  mapping to `0xCFD48`/`0xCED98`/`0x6F0640`, or camera record + runtime read.
  `[code]` `[0x9D28A53C]`'s writer is now proven (`0x64A70`); the remaining
  census items (encoder acceptance, codec-program GOP limits) are in
  `2-consumer-census.md` §7.
- Whether tasks 65–67 are created at power-on; computed/runtime references into
  the new table range; behaviour past the emulator's hardware-poll boundary →
  kernel-capable emulator, control-flow reconstruction, camera TCB/runtime read.
- Why ids 94/95 broke playback (H1–H5 `[inference]`) → SoC/codec manual,
  isolated builds, runtime register reads.
- Whether the camera checks CRCs at boot; 4th-check runtime threshold;
  hardware/codec consequence of the new 100 bytes → camera test, runtime read,
  flash model.
- USB-ban threshold vs patch 100; the unexplained buttonless first restore
  `[camera]` → owner decision / observation.

---

## 11. Handover

Claude Code owns builds, git and camera/USB work; the user flashes/shoots and
returns the card. Before any build: allowlist exactly file
`0x517300`–`0x517363` (mem `0x557300`–`0x557363`) plus the four immediate sites
and CRC field in §4.2; run `preflash.py` and `verify-image.py` on the actual
update file; name the six changes in §5 to the owner with their risks; keep
patch 100 in every build. Camera tests follow §9 with the chosen split order and
BACK-OUT at every step. No firmware build, SD card, flash, USB, commit or push
was done from this side.

## Built by Claude Code (2026-12-27), not yet flashed

Checked: stock bytes at all sites, table area blank, one reference to `0xD2C60`, the valid path reloads `R0`, `R12` and `R13` before use, `PlaybackValidatorProof` re-run. Patches 101 and 102. `PLAY6A` (base + 101) MD5 `ab0189b4d2a4bfc56f9926ab6bc5e5dc`; `PLAY6B` (base + 101, 102) MD5 `1a8692706ed8c0dc5f4c486d42c7a165`. Both pass `verify-image.py` shards and `preflash.py`.

## Camera result (2026-12-27): fixed

`PLAY6B` flashed. New 1080p 24 clip `DSC_1605`: 62.4 Mbps, groups of 6 frames (largest 2,465,832 bytes), PCM audio; the owner reports it plays, with sound. 720p plays. A 1080p clip recorded before this build has 12-frame groups (largest 4,230,089 bytes) and does not play, as expected from the 3 MB buffers. Not checked: long clips, seeking, stock-bitrate clips from stock firmware.

# Wider recorded video — code, options and risks (2026-12-27)

Study requested by Claude Code for "wider recorded video". Merged from five
parallel read-only studies and the parent's own proof (all under
`docs/wider-study/`); every headline claim was re-checked against the bytes,
disassembly or a harness run.

**STRICT RULE:** DO NOT GUESS AND DO NOT ASSUME. `[code]` = disassembly/bytes/
patch DB/tool sources; `[emulator]` = harness run; `[camera]` = quoted camera
observation; `[doc claim]` = quoted project note; `[inference]` = labelled,
never an answer; `[unknown]` with a settling trace otherwise. Computed calls are
NOT proof of absence. Never promote `[emulator]`/`[inference]` to `[camera]`.

**Context** `[camera]`: `PLAY6B` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`) is on
the camera with a proven rescue: patches 101/102 fixed 1080p 64 Mbps in-camera
playback (6-frame groups, 62.4 Mbps, plays with sound; 12-frame old clips do
not), and the recovery hook (patch 100) plus a full loader restore are
camera-proven. So program-flow changes are allowed **if named with risk**.
NEVER touch hook `0xD5C00`-`0xD5C2B`, word `0xDFFFC`, boot `0x40000`-`0x40DFF`,
or `0xE0000` and up; follow README "Keeping the recovery hook": build only with
`tools/patch-firmware.js` (refuses a file without patch 100 or with
protected-area changes), run `python tools/preflash.py` before every card copy,
never flash an official/older file ("stock" = `HOOK` build), one change per
build, recovery covers a bad main program only while the hook runs. An
`R8300000.BIN` on a card can start the loader by itself `[camera, unexplained]`;
never an `L830????.BIN`.

**Limits:** no firmware build, SD card, flash, USB, commit or push. Harnesses
and logs only under `%USERPROFILE%\AppData\Local\Temp\opencode\wider-study\`.
New repo files: this document plus the six study files.

## 0. Sources and conventions

`[code]` Main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`
(1,132,808 lines, `mem = file_offset + 0x40000`, big-endian ROM data); decoded
stock image `...\decoded-d3200\b830104a.bin` (13,107,198 B); **BASE** decoded
main program `firmware/recovery/PLAY6B-main-program.bin` (13,107,200 B, MD5
`89a20ba54b7c09633a3052df96dcaa0b`, patches 100/101/102 installed); patch DB
`tools/d3200-0104-patches.json` (102 sets); `tools/preflash.py`,
`tools/patch-firmware.js`, `tools/verify-image.py`; `tools/fr-harness/WideProof.java`,
`SensorProof.java`, `CaptureProof.java`, `PlayProof.java`; emulator classes/jar
under `tools/nikon-firmware-tools/Java/Emulator/batch_build/`.

Read first (as requested): `docs/KNOWLEDGE-MAP.md` (incl. "Wider saved file
study" line 322 and "wider saved file / WIDE24" entries), `docs/WIDER-VIDEO.md`,
`docs/PARKED-OPTIONS.md`, `README.md`; supporting: `docs/PLAYBACK-FIX-DESIGN.md`,
`docs/RECOVERY-HOOK-PLAN.md`, `docs/ONE-TO-ONE-TEST.md`, `docs/ISP-EEPROM-MAP.md`,
`docs/ROW-TIME-DEPENDENCIES.md`, `docs/FIRMWARE-FULL-MAP.md`.

Study files: `0-parent-pitch-proof.md` (parent), `1-pitch-register.md`,
`2-stage-limits.md`, `3-buildable-options.md`, `4-compliance-risks-tests.md`,
`5-emulator-proofs.md`.

---

## 1. Question 1 — the `0x5001410C` pitch mask

### 1.1 The `0x7FF` mask is SOFTWARE (removable) `[code]`+`[emulator]`

`[code]` Setter `0x8A974` (byte-identical in stock and PLAY6B):

```
0008A974  9F80 5001 410C LDI:32  #0x5001410C,R0
0008A97A  0501           LDUH    @R0,R1
0008A97C  9F82 FFFF F800 LDI:32  #0xFFFFF800,R2
0008A982  8221           AND     R2,R1      ; clear low 11 bits
0008A984  9B02 07FF      LDI:20  #0x007FF,R2
0008A988  8224           AND     R2,R4      ; mask the argument
0008A98A  9241           OR      R4,R1
0008A98C  9F20           RET:D
0008A98E  1501           STH     R1,@R0     ; hardware sees only this halfword
```

`[code]` Getter `0x8A990`: `LDI:32 #0x5001410C,R12; LDUH @R12,R4;
LDI:20 #0x007FF,R0; RET:D; AND R0,R4`. The mask immediates are **Class B
instruction immediates** (`BRICK-SAFETY.md` §2): opcode, register nibbles,
branch targets and instruction lengths unchanged, no program-flow effect as a
byte-level fact. Exact widening to 12 bits = three single-byte changes:

| mem (instruction) | file | before → after | changed byte |
|---|---|---|---|
| `0x8A984` `LDI:20 #0x7FF,R2` | `0x4A984` | `07 FF` → `0F FF` (`#0xFFF`) | `0x4A986`: `07`→`0F` |
| `0x8A97C` `LDI:32 #0xFFFFF800,R2` | `0x4A97C` | `FF FF F8 00` → `FF FF F0 00` (`#0xFFFFF000`) | `0x4A980`: `F8`→`F0` |
| `0x8A998` `LDI:20 #0x7FF,R0` (getter) | `0x4A998` | `07 FF` → `0F FF` | `0x4A99A`: `07`→`0F` |

`[code]` `tools/patch-firmware.js` builds only from patch-DB ids (102 sets) and
the DB has **0** sites in file `0x4A900`–`0x4AE00`, so a real build needs a new
patch id. `[code]` 19 `LDI:32 #0x0008A974,R12` + `CALL @R12` sites
(`0x88340`–`0x88BFE`); the `R4` values loaded before them are `0x780` (1920),
`0x500` (1280), `0x280` (640) — max stock value 1920, software field capacity
`0x7FF` = 2047. `[code]` Getter `0x8A990`: no static reference found (computed
call not excluded).

`[emulator]` Independent harness `wider-study/parent/PitchProof.java` plus agent
A/E harnesses, **stock control first** (then PLAY6B, identical): setter computes
`reg16 = (initial & 0xFFFFF800) | (arg & 0x7FF)`; with initial `0x1234`,
`0x780`→`0x1780`, `0x7C0`→`0x17C0`, **`0x800` (2048)→`0x1000` (wraps to 0)**,
`0x8C0` (2240)→`0x10C0`, `0xA00` (2560)→`0x1200`, `0xFFF`→`0x17FF`; getter
with `0x1ABC` returns `0x2BC`. Widening the three immediates **in emulator RAM
only** (12/13/16-bit variants also tested) lets `0x800`, `0x8C0`, `0xA00`,
`0xFFF` pass through intact with unchanged PCs; getter returns `0xABC`. All runs
stop at `STOP` (no exception, no tick limit). No firmware file was written.

**Conclusion** `[code]`+`[emulator]`: "2048 or more cannot be set" is
**re-proved as a software-immediate limit and disproved as a hardware claim**.
`[unknown]` whether the codec hardware field at `0x5001410C` is 11 bits, its
unit and upper-bit meaning, and whether it accepts ≥2048 pitch — settle with
the SoC/codec register manual or a camera register read (ask before any USB
read; none performed). No hardware ceiling is asserted.

### 1.2 Other pitch / stride paths DO exist `[code]`

`[code]` Agent A's full census: 70 register accessors, **6 bitfield setter/getter
pairs** with the `0xFFFFF800`/`0x7FF` pattern, 54 `0x7FF` and 42 `0xFFFFF800`
sites (234 `0xFFF` / 117 `0xFFFFF000` sites elsewhere), 19 setter callers.
Mirror bank `0x5001490C` (setter `0x8AC6E`, getter `0x8AC8A`) has the same 19
callers and 1920/1280/640 values. The six masked pairs (independently verified
by the parent):

| setter | register | getter | mask immediates (mem) |
|---|---|---|---|
| `0x8A974` | `0x5001410C` | `0x8A990` | `0x8A97E`, `0x8A986`, `0x8A99A` |
| `0x8A9DC` | `0x5001411C` | `0x8A9F8` | `0x8A9E6`, `0x8A9EE`, `0x8AA02` |
| `0x8AA30` | `0x50014128` | `0x8AA4C` | `0x8AA3A`, `0x8AA42`, `0x8AA56` |
| `0x8AC6E` | `0x5001490C` | `0x8AC8A` | `0x8AC78`, `0x8AC80`, `0x8AC94` |
| `0x8ACD6` | `0x5001491C` | `0x8ACF2` | `0x8ACE0`, `0x8ACE8`, `0x8ACFC` |
| `0x8AD2A` | `0x50014928` | `0x8AD46` | `0x8AD34`, `0x8AD3C`, `0x8AD50` |

`[code]` Other stride/line-length paths: resize job/hardware registers
(`0x1A2258`, `0x400F0000`/`0x401F0000` units), `0x4000D106` incoming row
length (`0x1DBB84`), picture-engine 11/12-bit fields, codec config halfwords.
`[unknown]` which of the six registers actually bound the recorded width —
settle with a consumer census of all six and camera tests.

---

## 2. Question 2 — maximum width/height at every stage

### 2.1 What code proves (field ranges, not hardware acceptance) `[code]`

`[code]` Agent B's stage table; all values big-endian, `mem = file + 0x40000`:

| stage | field / site | encoding & range | stock | proven max |
|---|---|---|---|---|
| Sensor rows | row window / timing lists `0x296C00` etc.; 1231 rows/frame at 24 fps, 37 blank | 16/32-bit tables, no upper check | ~1190 picture rows | `[unknown]` (taller lowers rate; `[doc claim]` 1440 rows ~20 fps) |
| Chip 2 | geometry entry 3 `0x2A2304` (file `0x262304`), 6 32-bit words | 32-bit words | `0813EE00 09A183F0 …` (1006 pairs) | `[unknown]`; photos use 6036 columns through same registers `[doc claim]` |
| Capture block | `0x30F4A8` + 4×`0x5C`, `+0x46`/`+0x48` | u16 BE `0..65535` | 2048 columns, 3072 B/row, jump 3328 | 65535 field; photo entries 6144 `[code]` |
| Incoming row length | `0x4000D106`, immediate `0x1DBB84`/`0x1DBB86` (ids 67 `0x900`, 70 `0xFE0`) | 16-bit register, no code upper check | 2048 (`0x800`); state 1 `0x17C0` (6080) | 65535 field; `[camera]` 2048, 4064 work |
| Picture stage | `0x35D738` (stride `0x14`), `0x35ECE8` (stride `0x24`) | u16 BE W/H `0..65535`, 32-bit colour offsets | 1984×1116 (`+0x10`/`+0x12`), colour `0x21E800` | 65535 field; 64×16 tiles (`0x1A2A34`), 64-px line rounding `0x52F9E`-`0x52FAE` |
| Picture slot | `LDI:32 #0x3F0000` at `0x13A3B8`/`0x13A3BA` | 32-bit immediate | 4,128,768 B | `[emulator]` 2560×1116 needs `0x420000` |
| Recording resize | `0x2413A8`, output `0x35C700` (`0x2413F0`), ratio `0x1A27F8` in 1/256 | u16 BE `0..65535`, no bound check on index | 1920×1080 / 1280×720 / 640×424 | 65535 field |
| Encoder | size `0xAD332` (1920×1088), byte `width/16` at `0xC7460` (`0xAD4E8`); layout classes `0xAD536`-`0xAD576` | 16-bit + byte `0..255`×16 | 1920×1088 | 4080 px field; class saturation 4/2 (written for ≤2048 = `[inference]`) |
| Codec pitch | `0x8A974` software mask | 11 bits | 1920 | 2047 (software) |
| MOV writer / frame buffers / playback | — | `[unknown]` | nine 1920×1088×1.5 slots `[doc claim]` | `[unknown]`; playback proves only GOP-length and 3 MB stream-size limits |

`[code]` `0x35C700` fields verified: `0780 0438` (1920×1080), `0500 02D0`,
`0280 01A8`; 0 patch sites from ids 62–67, 98, 68, 70, 90, 93 in that table.

### 2.2 The first stage that limits

`[code]` **By code alone, no stage is proven to limit width**: code proves
field encodings, stock values and a few hard caps, not what sensor chips,
picture engine, resize units, codec or playback hardware accept. Code-only
ranking of field caps in pipeline order (agent B §(b)): (1) `0x4000D106`
incoming row 2048; (2) capture-block 2048; (3) picture slot capacity
(`[emulator]` 2432×1116 ends 4,085,760 with 43,008 B spare; 2560×1116 ends
4,300,800 → `TOO BIG`); (4) codec pitch software mask 0..2047 (not in the
forward sensor→resize path); (5) `0x35C700` output 1920×1080 (wider views are
squeezed into it, not rejected); (6) encoder byte field 4080 + `[inference]`
≤2048 layout classes; (7) MOV/frame buffers/playback `[unknown]`.

`[camera]` The **earliest stage where a limit is observed on the camera** is
the 2048-column boundary at `0x4000D106`: `KNOWLEDGE-MAP.md` §2 table
"2048, 4064 work. Longer rows than D106 are ignored after D106 columns [C]";
wide-A clip data ends at column 2037 + 7 + ~4 = 2048. `[camera]` wide A (2432)
records but the picture is damaged. The "2304-column row memory" reading was
**withdrawn** (`KNOWLEDGE-MAP.md` §4); whether >2048 can pass is open.
`[unknown]` which code field actually fires on hardware at larger widths;
settle with single-variable camera builds and runtime reads.

### 2.3 Emulator, stock control first `[emulator]`

`[emulator]` `WideProof` on decoded stock and `PLAY6B`: 108 lines each,
identical except the horizontal start `7,10` → `7,2014` (`18=A`→`18=7DE`,
patch 90) on paths 2/5. Path 2/5: picture 1984×1116, line 1984, colour
`+0x21E800`, end `+3,333,120` of `4,128,768`, ratio 264/264, area read
1980×1113, output 1920×1080, no `TOO BIG`/`READS TOO FAR`/exceptions.
`[emulator]` Applying patches 100/101/102 (7 RAM sites) or 101/102 (5) leaves
all 108 lines identical; `PlayProof` byte-identical stock↔PLAY6B.

`[emulator]` In-memory trial tables on real bytes (agents B/C/E; no firmware
file): 1792×1116 → 238/264, end 3,010,560; 2240×1116 → 298/264, end 3,763,200
(365,568 B spare); 2432×1116 → 324/264, end 4,085,760 (43,008 B spare);
2560×1052 → 341/249, end 4,055,040; 2560×1116 → 4,300,800 `TOO BIG` unless
slot `0x420000` (4,325,376) is set in RAM. 64-px line rounding proven by the
1974×1116 control (line stays 1984). `[code]`+`[emulator]` `0x35C700` stays
1920×1080 for every width option: **wider view = field of view, not recorded
pixels**.

---

## 3. Question 3 — concrete buildable options

Full inventories, exact sites, de-squeeze arithmetic and compatibility proof are
in `3-buildable-options.md`, `4-compliance-risks-tests.md` and
`5-emulator-proofs.md`. Summary of the code-proven option set (base `PLAY6B`):

| option | exact sites / ids | class & effort | what it gives (arithmetic, `[unknown]` on camera) | named risks |
|---|---|---|---|---|
| **O1 stay 1:1** | `PLAY6B`, no new sites | none | 1984×1116 → 1920×1080 (1.778:1), 2,073,600 px | none new |
| **O2 WIDE24 / 2240 squeeze** | ids `8,24,40,53,54,56-61,66,68,70,93,96,98`; built MD5 `40949841a2a62c2a7a599631708e34b4`, never flashed; `0x35D748`/`0x35D784` = 2240, colour `0x264800`, engine 2240/2248, preview 448/896, id 98 `+A` = `0x06EE` (1774) | Class A table data; ~29 value bytes + CRC | 2240×1116 → 1920×1080 (ratio 298/256); de-squeeze 2168×1080 (2.007:1), +12.9% FOV, still 1920 samples | `[code]` `preflash.py` **REFUSES** this build (no patch 100 / vector); 110 columns left of centre, AF may be off `[doc claim]`; squeeze loses horizontal detail |
| **O3 wide 2240 + shared row (WIDE2240)** | ids 65/66/67; + `0x1DBB86` = `0x900` (2304) | Class A + one Class B | same 2240 squeeze | live view/720p get a row 292 columns longer than their real row `[unknown]`; `[code]` colliding ids need replacement ids on PLAY6B |
| **O4 centred variants** | `PARKED-OPTIONS` "chip 2 pairs 2080, row length 4192"; `0x35ECE8 +A` (id 89 `0x03F6`, 98 `0x06EE`, 90 `0x07DE`), capture start `+0x32`/`+0x34` (`0x30F64A`/`0x30F64C`, `0x30F75E`/`0x30F760`, id 71) | Class A + B; several sites | recentres the crop | `[camera]` id 90 (start 2014) stopped auto exposure; id 93 (grid 2051)/92 (2063) restored it; `[camera]` id 71 did not restore exposure; `[code]` `+8` field is vertical start (older "column start" wording superseded); AF channel `0x4000D400` tables `0x30FD48` (2048 columns from column 15) would have to move `[doc claim]` |
| **O5 wide A 2432** | ids 63/64 | Class A, 20 sites | 2432×1116 → de-squeeze 2354×1080 (2.179:1), +22.6% FOV | `[camera]` records but **picture damaged** (colour-only left band, 58-column brightness/colour offset, smear/repeat); do not repeat without new information |
| **O6 2560×1116** | emulated design (`WIDER-VIDEO.md`), picture slot `0x13A3BA` = `0x420000`, colour `0x2BC000`, preview 512/1024 | Class A + B; not built | de-squeeze 2477×1080 (2.294:1), +29.0% FOV | `[emulator]` `TOO BIG` without enlarged slot; `[camera]` 2432 damage suggests the engine does not get >2048 columns; `[unknown]` |
| **O7 wider SAVED FILE (≥2048)** | `0x35C700` output fields + `0x8A974`/mirror pitch masks + encoder `0xAD332`/`0xC7460` + MOV writer size + frame buffers | Class A/B values, many sites, plus `[unknown]` code paths | would add recorded pixels instead of FOV | `[code]` `[doc claim]` "not worth it (+64 columns)"; level-4.0 8192 macroblocks vs 10880 for 2560×1088 `[doc claim]`; pitch hardware acceptance `[unknown]`; no code proof the whole chain accepts it |
| **O8 25 fps full height** | 1984×1116, frame-length + exposure tables (not built) | values | same width, higher rate at full height | `[doc claim]` 25 fps fits (1180 rows); patch 97 lesson (recorder clock follows timing slot) |
| **O9 single variable PLAY6B + id 66** | `PLAY6B` ids + 66 (2240 picture only) | one id, 14 sites | 2240 squeeze on centred base | `[code]` id 66 has 0 overlap with PLAY6B's installed id sites; `[camera]` behaviour `[unknown]` |
| **O10 narrow 1792 (id 62)** | 10 Class A sites | one id, 12 table bytes | `[camera]` worked (diagnostic); de-squeeze 1734×1080 | none new (already camera-tested) |
| **O11 other** | id 98 on PLAY6B; 2496/2560×1052 trials; `PLAY6B`+66 etc. | see `3-buildable-options.md` | — | see below |

`[code]` **`0x35C700` stays 1920×1080 for all width options** (verified: 0 patch
sites in that table; PLAY6B words `0780 0438`, `0500 02D0`, `0280 01A8`).
De-squeeze arithmetic: stretch factor for 2240×1116 =
`(1080/1116)/(1920/2240) = 1.1290`, so `1920 × 1.1290 = 2167.7` → 2168×1080;
2432 → 2353.5×1080; 2560 → 2477.4×1080; 2560×1052 → 2628.1×1080. Recorded
pixels stay 2,073,600; horizontal detail per source column falls (2240/1920 =
1.1667, 2432/1920 = 1.2667, 2560/1920 = 1.3333 source columns per sample).
`[unknown]` actual captured FOV, sharpness, distortion and whether the wider
picture reaches the engine — settle with a tripod chart + `tools/measure.py`
comparison against a photo.

### 3.1 Compatibility with patches 101/102 and 64 Mbps `[code]`+`[emulator]`

`[code]` Every candidate site has **0** overlap with patch 101's four sites
(105 B incl. the 100-byte table at file `0x517300`-`0x517363`), patch 102
(`0x23D17`), patch 100 (48 B), id 24 (64 Mbps), id 96, the vector word
`0x9FFFC`, hook `0x95C00`-`0x95C2B`, CRC field, and all three `preflash.py`
PROTECTED ranges. `[emulator]` `WideProof` outputs are unchanged by applying
100/101/102 in RAM; `PlayProof` stock↔PLAY6B byte-identical. `[camera]` PLAY6B
clips: 62.4 Mbps, 6-frame groups, largest 2,465,832 B, play with sound;
12-frame old clips (4,230,089 B) do not play. `[code]` So the acceptance and
64 Mbps target are untouched by the width options, but the **3 MB playback
buffer / group-size** relation must be re-checked for any build that changes
the recorded picture size (exact checks `0x70C82`/`0x70F56`/`0x71172`,
`0x70B2A`); `[unknown]` camera behaviour for such a build.

`[code]` **One-variable conflicts on PLAY6B**: agent D counted 30 of 66
candidate bytes overlapping PLAY6B's *installed id sites* (id 68: 24, id 70: 2,
id 90: 4); agent E counted 18 *actually differing* stock-vs-PLAY6B bytes (12
chip-2 word bytes, 2 row-length, 4 picture-start). Both are correct under their
definitions. `[emulator]` Applying ids 63/65/67/98 verbatim to PLAY6B gives
`ORIG MISMATCH`; `patch-firmware.js` applies ascending DB id order, so ids 63/65
(overridden by 68), 67 (by 70) produce **byte-identical** builds, while id 98
changes only the two `+A` fields `0x07DE`→`0x06EE` (4 site bytes + CRC
`3D8D`→`1867`). A PLAY6B-relative variant needs **replacement patch ids**
with `orig` recomputed from PLAY6B bytes; colliding id lists fail
`verify-image.py`'s patched-bytes check even when `preflash.py` passes
(structural only).

### 3.2 Named program-flow changes and risks

`[code]` **No candidate option changes opcodes, registers, compare-immediates,
branches, computed jumps or inserts code** — they are Class A table data and
Class B value immediates; the seven program-flow changes already installed in
PLAY6B (100/101/102 + CRC) are named in `PLAYBACK-FIX-DESIGN.md` §5 and
`4-compliance-risks-tests.md` §2.1. The deeper candidate changes N1–N8 (pitch
mask widening, `0x35C700` output resize, encoder `0xAD332`, MOV writer, etc.)
are named with risk and scope in §2.2 of that study; `[unknown]` reachability
outside playback/capture for computed accesses. Boot/header/checksums and the
forbidden regions are never loosened.

`[code]` Compliance: 53 change ranges / 146 patch-site bytes / 66 distinct
candidate offsets, 0 overlaps with any forbidden/protected region, 0 exact refs
to any candidate byte in 1,132,808 disassembly lines (computed access not
excluded). `[code]` `preflash.py` re-run read-only: `PLAY6B`, `HOOK`,
`MAIN24_HOOK` OK; `WIDE24` and other pre-100 builds **REFUSED** (missing hook +
vector). `[code]` `patch-firmware.js` refuses protected-area changes ("REFUSED,
output file NOT written"); `--no-hook` bypasses that guard. `[unknown]` the
owner's literal intended scope of "0xE0000 and up": the tool-enforced meaning
is the resident area mem `0xE0000`-`0x100000` / file `0xA0000`-`0xBFFFF`
(`patch-firmware.js:255`); reading it as a literal memory threshold would put
all 66 candidate bytes (and PLAY6B's own jump table at mem `0x557300`) inside,
contradicting PLAY6B having been built and flashed `[camera]`. Settle with an
explicit owner decision.

### 3.3 Camera test plan (one variable per build)

Full ordered plan, 17-entry risk register, ask-first USB reads and repeated
BACK-OUT: `4-compliance-risks-tests.md` §4 and §3. Essentials:

- Start from `PLAY6B`; every build includes patch 100 and one new variable;
  `python tools/preflash.py <file>` must say OK before any card copy; verify
  with `tools/verify-image.py` (size 13,893,762, 0 unexpected bytes, CRCs,
  inverse == stock MD5 `4aa15d2a092a0ae8a84672394a553fc2`) — structural only.
- Check live view for a minute, then a 720p clip, then 1080p24, a RAW photo and
  in-camera playback; off-card `ffprobe` for size/bitrate/level and the
  de-squeeze arithmetic; ask-first `UsbRead.exe` reads only (never `0xFC32`/
  `0x20736A`/`0x2072E0`); no USB while ids ≥53 are installed (decide with the
  owner whether patch 100 triggers that ban).
- **BACK-OUT at every step**: copy `PLAY6B-main-program.bin` (13,107,200 B,
  MD5 `89a20ba54b7c09633a3052df96dcaa0b`) as `R8300000.BIN`, full battery, USB
  unplugged, loader may start by itself, groups of 3 blinks = main write, slow
  blink = success; battery/card out then battery in, **delete the file**.
  Recovery covers a bad main program only while the hook runs; a fault in the
  hook, `0xDFFFC` or the loader is not covered. Never flash an official/older
  file; "stock" = `HOOK` build.
- Decision/falsification rules: live view dark/frozen → drop the shared row
  length; 1080p clean but ~11–13% too narrow → works, centre it; detail stops
  before the right edge → row length is not the input limit; colours shifted
  apart → the 58-column offset has another cause; repeat/black band → try a
  smaller width; recording interrupted or freeze → back out. **No claim any
  test passes.**

---

## 4. Emulator limits and harness inventory

`[emulator]` All runs use `DebuggableMemory(false)` = plain RAM, images at
`0x40000`, synthetic register/table seeds, `FrCPUState`, `Platform`,
`MasterClock`, `FrEmulator`, `FrInterruptController`, `BreakPointCondition`,
`emu.onClockTick()`; in-memory variants write bytes only to emulator RAM. No
µITRON kernel (three `INT #0x40` skipped), no DMA, no external interrupts, no
real flash/SD, no codec hardware, no picture engine, no I/O-port model, no
camera. `[emulator]` results are facts about bytes under synthetic state, NOT
camera behaviour. Every stop reason, stub/seed and tick limit is recorded in
`5-emulator-proofs.md` (66 returns, 42 INT skips, 18 computed-call stubs, 126
harness-classified hardware-poll stubs in one control run; `exceptions=0`,
`tick-limit=0`).

Harnesses (all under `...\Temp\opencode\wider-study\`): `parent/PitchProof.java`,
agent A/E pitch + `WideProof`/`WideTrial`/`Agent5Driver` variants, stock
controls `sensor-CaptureProof`, `SensorProof`, `PlayProof`, `PatchCompareProof`;
compiled classes/logs in the same tree. No firmware file was produced.

---

## 5. Remaining `[unknown]`s and handover

Explicit `[unknown]` lists by address with settling traces are in each study
(`1-pitch-register.md` §(e), `2-stage-limits.md` §(e), `3-buildable-options.md`
§5, `4-compliance-risks-tests.md` §5.3, `5-emulator-proofs.md` §6.1). The
shared ones:

- Whether the codec hardware accepts ≥2048 pitch, its field width/unit →
  SoC/codec register manual or camera register read (ask first).
- Which of the six masked pitch/stride registers bound recorded width →
  consumer census + camera tests.
- Whether any stage actually limits width on hardware (code proves only field
  ranges; `[camera]` shows the 2048 incoming-row boundary) → single-variable
  builds + runtime reads; the withdrawn "2304-column row memory" is not an
  answer.
- Camera acceptance of every wider option (FOV, sharpness, damage, live view,
  720p, exposure, AF, centring, playback, 64 Mbps group size) → the §3.3 test
  plan; wide A's `[camera]` damage is the only wider-size camera evidence.
- Why longer rows than `0x4000D106` are ignored; the 58-column brightness/colour
  offset; the exact exposure-grid source; the writer of `[settings+0x10]`;
  level-4.0 checks; MOV writer/frame-buffer limits; the literal scope of
  "0xE0000 and up"; why an R830 file can start the loader without the button.

Claude Code owns builds, git and camera/USB work; the user flashes/shoots. Any
build must keep patch 100, use replacement patch ids where PLAY6B already holds
different `orig` bytes, name each program-flow change with its risk, and pass
`preflash.py` (structural) before a card copy. No firmware build, SD card,
flash, USB, commit or push was done from this side.

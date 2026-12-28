# Bigger saved video file, 1:1 — design, sites, risks and test plan (2026-12-28)

Study requested by Claude Code: a LARGER SAVED FILE for video, 1:1 (more real
recorded pixels in the saved `.MOV`), building on `docs/WIDER-STUDY.md` option
O7. Step 1 = the smallest: saved 1984×1080 (or 1984×1116) with no resize, inside
the existing 11-bit pitch mask. Step 2 = what a 2240 or wider 1:1 file needs.
Every site (resize output `0x35C700`, encoder size `0xAD332`/`0xC7460` and
layout classes, frame/stream buffers, MOV header, playback acceptance and the
3 MB limits, thumbnails/preview) traced, each proven or marked `[unknown]`, with
emulator proofs. How the camera test tells which stage rejects. Program-flow
changes allowed if named; hook rules kept; build must pass `tools/preflash.py`.

Merged from five parallel read-only studies (all in `docs/bigger-file/`), each
headline claim re-checked by the parent against the bytes, disassembly or the
harness logs. Where a study file and this merged document differ (for example
agent 5 listed the MOV width/height sites as `[unknown]` before agent 2 found
them at `0x668E2`/`0x668E8`), **this merged document is authoritative** and the
study files remain for detail:

| file | covers |
|---|---|
| `bigger-file/1-resize-encoder.md` | output-size chain, no-resize analysis, encoder driver, pitch, site bank |
| `bigger-file/2-container-buffers-preview.md` | MOV width/height literals, SPS/`avcC`, recording/playback buffers, thumbnails |
| `bigger-file/3-playback-acceptance.md` | playback validation whitelist, decoder geometry, 3 MB limits, playback sites |
| `bigger-file/4-emulator-proofs.md` | harnesses, stock controls, resize/encoder/raster/playback proofs |
| `bigger-file/5-compliance-testplan.md` | compliance/overlap counts, named changes, risks, first test plan |
| `bigger-file/6-followup-encoder-module.md` | parent follow-up: the encoder block is a RAM-relocated module with no static entry; recording-job destination not from R5/R6 |
| `bigger-file/7-p1a-patchid-draft.md` | ready-to-paste patch-DB JSON for ids 103–107 (P1A, draft only, DB not edited) |
| `bigger-file/8-followup-pool-and-pf1.md` | parent follow-up: job destination = saved R5/R6 (caller local still unwritten), concrete PF-1 cave bytes + emulator proof, block-copier search |
| `bigger-file/9-followup-destination-writer-p1b-usb.md` | parent follow-up: destination-buffer writer found (`0x5EEC0`→`0x5F234`→`0x62CDA`→`0x63D52`→`0x6E376`/`0x6E38A`, table `0x9D290128` built by `0x6DDCC`), P1B ids 110–115, USB feasibility |

**STRICT RULE:** DO NOT GUESS AND DO NOT ASSUME. `[code]` = disassembly / bytes /
patch DB / tool source; `[emulator]` = harness run (facts about bytes under
synthetic state, never camera behaviour); `[camera]` = quoted camera observation;
`[doc claim]` = quoted project note; `[spec]` = H.264 standard arithmetic (not a
project observation); `[inference]` = labelled, never an answer alone;
`[unknown]` + settling trace otherwise. Computed calls are not proof of absence.
Never promote `[emulator]`/`[inference]` to `[camera]`.

**Rules on the camera:** `PLAY6B` is the current camera build (update MD5
`1a8692706ed8c0dc5f4c486d42c7a165`; base main program
`firmware/recovery/PLAY6B-main-program.bin`, 13,107,200 B, MD5
`89a20ba54b7c09633a3052df96dcaa0b`; patches 100/101/102 installed). Hook rules
(README "Keeping the recovery hook"): build only with
`tools/patch-firmware.js`, patch 100 in every build, `python tools/preflash.py
<file>` must say OK before every card copy, one thing at a time, never flash an
official/older file ("stock" = the `HOOK` build), never an `L830????.BIN`,
delete an `R8300000.BIN` straight after use (an R830 file can start the loader
on card insertion, cause unexplained `[camera]`). Recovery covers a bad main
program only while the hook runs. NEVER touch hook `0xD5C00`-`0xD5C2B`, vector
word `0xDFFFC`, boot `0x40000`-`0x40DFF`, or `0xE0000` and up (resident area
mem `0xE0000`-`0x100000`; the main image has `FF` there, real bytes in
`local/decoded/resident.bin`; never patch the resident file or the main-image
hole). No USB while ids ≥53 are installed (except ids 94/95).

**Limits of this study:** no firmware build, SD card, flash, USB, commit or push
were done by the study; harnesses and logs are only under
`%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\`. `mem = file_offset +
0x40000`; ROM tables are big-endian. All candidate bytes below were checked
against the decoded stock / PLAY6B image (0 mismatches).

---

## 0. Bottom line

**1. Step 1 is not a small recording-only patch.** The earlier O7 sketch
(`0x35C700` + encoder immediate + pitch masks) is incomplete. A saved 1984-wide
file needs coordinated changes in **four** independent places, and the camera
will not play it until the playback gate is changed too:

| where | stock | what the code proves | reference |
|---|---|---|---|
| resize output | `0x35C700` = `0780 0438` | table alone gives ratio 255/264 (1984×1080) or 255/255 (1984×1116), **not** 1:1; the recompute branch (two immediates) gives 256/264 and 256/256 | §2.2, §3.2 |
| encoder | `0xAD334` = `0780`, `0xAD33A` = `0440` | width/height are **hardcoded per-mode immediates**, not read from `0x35C700`; coded heights 1088 (1080 visible) / 1120 (1116 visible) | §2.3 |
| MOV header | `0x668E2` = `0780`, `0x668E8` = `0438` | separate literals feed both `tkhd` and `avc1`; no 1920/1080 literal exists in the box writer; `avcC` is a raw copy of the encoder SPS/PPS | §2.4, §2.5 |
| playback gate | `0x6FB5C`-`0x6FBC2` | **exact whitelist**: 1920×1080 (mode 0), 1280×720 (1), 640×424 (2), 320×216 (3). Any other `tkhd` pair returns `0xFF` (`not support image size`) before GOP or 3 MB checks | §2.7 |

**2. Two Step-1 profiles:**

| profile | saved visible / coded | ratios (H / V) | what it is | value sites | gain vs 1920×1080 |
|---|---|---|---|---|---:|
| **P1A** (smallest) | 1984×1080 / 1984×1088 | 256/256 across, 264/256 down (with recompute) | horizontal 1:1; the stock vertical 1116→1080 resample remains | 64 value sites (+1 obstruction) | +3.3 % pixels (2,142,720) |
| **P1B** (true 1:1) | 1984×1116 / 1984×1120 | 256/256 both axes (with recompute) | the only literal no-resize-in-either-axis profile | 74 value sites (+1 obstruction) | +6.8 % pixels (2,214,144) |

**3. The smallest known build is P1A on plain `PLAY6B` (1:1 base).** P1B adds
10 sites (height at `0x35C702`, `0xAD33A`, `0x668EA`, the seven playback height
sites) and needs the visible-1116 crop (coded 1120) which is `[unknown]`.
"Smallest" is relative: the coherent P1A bank is **64 Class A/B value sites
(103 changed bytes) + 1 site that cannot stay a value edit + 0 new code beyond
that one site**. It is not a one- or two-byte experiment.

**4. One site breaks the pure value-only claim:** recording UV slot 1 at
`0x6E12E` (file `0x2E12E`) is a 4-byte `LDI:20 #0xFF000,R2` (`9B F2 F0 00`).
A 20-bit immediate holds at most `0xFFFFF`; the 1984-wide UV plane is
`0x107800` bytes (P1A) or `0x10F400` (P1B). The value **cannot be encoded in
that instruction**. A coherent 1984 frame pool therefore needs a named
program-flow change at this site (code-size change/trampoline) **or** proof
that this UV pointer group is not on the recording path (its linkage is
`[unknown]`). The 8 Y slots and the other 7 UV slots are `LDI:32` and hold the
larger values. §3.4.

**5. What no one can prove from code here:** real hardware/encoder acceptance
of pitch 1984, resize output 1984×1080/1116, coded height 1120, SPS level and
crop bytes, the embedded JPEG thumbnails, playback pool relocation consumers,
and actual GOP sizes at 64 Mbps. The encoder driver's mode jump table at
`0xF56EC` is `FF` in the main image **and in the resident** dump, so which
case body is 1080p24 is **not** proven (the body at `0xAD332` writes
1920×1088, but its runtime table entry is `[unknown]`). Follow-up (§2.3): the
driver belongs to a block `0xAB000`-`0xB1400` whose code is written for a
relocated home at `0x82A82000` (delta `0x829D7000`); no static pointer or call
into that block exists, and its tables `0xF51CC`/`0xF56DC`/`0xF56EC`/`0xF57E4`
are all `FF`. Whether the camera executes the block at all is `[unknown]`.
See §3.5, §6.3 and `bigger-file/6-followup-encoder-module.md`.

**6. Step 2 (2240 1:1):** needs the 2240-wide picture source (ids 66 + 98 base,
i.e. the squeeze base Claude Code is building, once camera-observed), 12-bit
pitch masks (main + mirror), all geometry sites at 2240, encoder coded 1120,
MOV 2240×1116, playback gate 2240×1116, and H.264 level ≥5.0 `[spec]`. The
playback nine-picture pool fits the quoted region-2 tail for 2240×1080
(`0xC9800` left) but is **`0x22C00` short for 2240×1116** → pool redesign
needed. Not recommended before Step 1 and the squeeze base are observed. §4.

---

## 1. New facts that supersede earlier notes

1. **Playback whitelist.** `wider-study/2` said no width/height limit was
   proven. The untraced `0x6FB5C` gate is now traced: it compares the integer
   `tkhd` width and height (`LSR2 #0` = fixed-point shift, `FrInstructionSet`
   confirms) against exactly four pairs; anything else returns `0xFF` before
   GOP/stream checks. `[code]`
2. **MOV dimensions.** O7/agent-5 lists the MOV width/height sites as
   `[unknown]`. They are proven: `0x668E2` (`LDI:20 #0x780,R1`) and `0x668E8`
   (`LDI:20 #0x438,R1`) write one RAM pair consumed by both the `tkhd` writer
   (`0x84E40`/`0x7F4C4`) and the `avc1` sample-description writer
   (`0x8750E`/`0x8111C`). `[code]`
3. **Encoder size is not derived from `0x35C700`.** The per-mode immediates in
   `0xAD2C8` (1080p case body `0xAD332`: `0x780`→`[0xC745C]`, `0x440`→
   `[0xC745E]`) are the only source; `0xAD4E2`-`0xAD506` derive width/16,
   height/16, height/4 and layout classes from them. `[code]`+`[emulator]`
4. **Table-only output is not 1:1.** The job builder precomputes ratios in
   `0x1A27F8` and sets job `+0x40=1`; with a 1984 output the precomputed ratio
   becomes 255/256 or 255/255 (reads 1976 columns of 1984). Clearing the two
   stores (`0x1A294A`, `0x1A298E`) selects the writer's own recompute at
   `0x1A2312` → 256/264 (1984×1080) and 256/256 (1984×1116). `[code]`+`[emulator]`
5. **The encoder dispatch table is unresolved.** `0xF56DC` (16 bytes) and all
   13 words at `0xF56EC` are `FF` in the main image and in both resident dumps
   (`local/decoded/resident.bin`, MD5 `90cb9d799dea84670fadee1299a4812a`). No
   word `0xAD332` occurs in that dump. The emulator only reaches the driver
   with a synthetic table word. `[code]`+`[emulator]`
6. **UV slot-1 encoding limit** at `0x6E12E` (`LDI:20`) — §0 point 4, §3.4.
7. **Address corrections:** `mem 0xC7460` maps to file `0x87460`, not
   `0x8C7460`; `0xAD4E8` maps to file `0x6D4E8` and is `STB` opcode bytes, not
   an immediate; `0x35C700` maps to file `0x31C700`; `0x668E2` to `0x268E2`.
8. **Resident area untouched:** no candidate is in `0xE0000`-`0x100000`.

---

## 2. The chain as proven

### 2.1 Picture source

`[code]` Paths 2 and 5 select `0x35D738`/`0x35D774` (picture object, stride
`0x14`) and `0x35ECE8`/`0x35ED54` (stride `0x24`). Stock 1:1 picture:
`0x35D748`/`0x35D784` = `07C0` (1984), `0x35D74A`/`0x35D786` = `045C` (1116),
colour offsets `0x21E800`, engine rows `0x35ECEE`/`0x35ED5A` = `0460` (1120).
Picture-object fields: `+0x28` pitch = `(width+63)&~63`, `+0x2C` width, `+0x2E`
height (`0x52F9E`-`0x52FEC`). All candidate widths (1984, 2240, 2432, 2560) are
multiples of 64/16. **No picture change is needed for Step 1.** For Step 2 the
source must become 2240×1116 (ids 66 + 98, the squeeze base).

### 2.2 Resize job builder, ratios, writer `[code]`+`[emulator]`

- `0x2413A8` (called from `0x2412A4`) copies source pitch/width/height and
  output W/H (4 bytes from `0x35C700 + 4*[0x9D305098]`: index 0 = `0780 0438`,
  1 = `0500 02D0`, 2 = `0280 01A8`), calls `0x1A27F8` for brightness and colour
  jobs, then submits through `0x1ACB48`. No load of `0x35C700` exists in the
  encoder driver.
- `0x1A27F8` divides `source<<8` by output: stores integer ratios at job
  `+48/+4A`, residuals at `+44/+46`, and writes 1 at job `+0x40` at two sites:
  `0x1A294A` and `0x1A298E` (`LDI:8 #1,R0`; `C0 10`). A correction loop
  (`0x1A2892`) decrements the quotient when the signed residual is negative —
  the 1984 output therefore gets `0xFF` (255), not `0x100`.
- Hardware writer `0x1A2258`: `0x1A22E2` tests job `+0x40`; non-zero copies the
  precomputed ratios; zero branches to `0x1A2312` and recomputes (256/256 when
  equal). It programs selector 1 `0x400F0000` / selector 2 `0x401F0000` with
  output W/H, source/dest pitches, addresses and phase/ratio registers.
- Stock job fields (path 2/5): operation types 6 (brightness) / 7 (colour),
  `+0x40=1`, ratios `0x108/0x108` (264/264), output 1920×1080, colour 960×540.

`[emulator]` Exact ratios (unchanged picture object 1984×1116; 0 `TOO BIG`,
0 `READS TOO FAR`, `exceptions=0`, `tick-limit=0`):

| `0x35C700` | path | brightness ratio H/V | source area read | 1:1? |
|---|---|---|---|---|
| `0780 0438` stock | normal | 264/264 | 1980×1113 of 1984×1116 | stock |
| `07C0 0438` 1984×1080 | normal (table only) | 255/264 | 1976×1113 | no (horizontal down-sample) |
| `07C0 045C` 1984×1116 | normal (table only) | 255/255 | 1976×1111 | no |
| `07C0 0438` | + recompute edits | **256/264** | 1984×1113 | horizontal yes, vertical 1116→1080 |
| `07C0 045C` | + recompute edits | **256/256** | 1984×1116 | **yes, both axes** |
| `08C0 045C` 2240×1116 | + recompute edits | **256/256** | 2240×1116 | yes (needs 2240 picture) |

**No direct-copy bypass exists in code.** `0x1A2B68` is a separate fixed-unity
writer, still programs the resize hardware, and has an incompatible job ABI
(reads output W/H at `+4/+6`, not `+0x12/+0x14`). "No resize" therefore means
unity ratio through the same resize hardware (the recompute branch), not
skipping the engine. `[code]`, bypass `[unknown]`.

**Collateral of the recompute edits** `[emulator]`: the same two immediates are
in the shared job builder. On otherwise stock input they change eight 720p
lines: paths 3/6 vertical 237→238 and paths 4/7 vertical 469→470 (brightness
and colour). They are **not 1080p-local**. Risk named in §6.

**Harness-seed caveat:** the destination addresses `0x8E000000` (brightness)
and `0x8E1FE000` (colour) printed by the emulator are the *harness's* call
arguments (WideProof seeds R5/R6), not firmware constants. Follow-up `[emulator]`
(`bigger-file/8-followup-pool-and-pf1.md` §1): the job struct (at `fp-0xC4`)
carries source pitch/width/height (`+04/+06/+08`), source address (`+0C`),
destination pitch/width/height (`+10/+12/+14`) and destination address
(`+18`); the hardware writer reads `+0C` as source address (`base+0x30`) and
`+18` as destination (`base+0x40`). The builder reads `+18` from the stack slots
`[R14+0x18]`/`[R14+0x1C]`, which are the **saved R5/R6** pushed by `STM0`
(seeded R5/R6 appear there verbatim). The only caller (`0x2412A2`) passes
`R5 = [R14-0xC]`, R6 unset; the record task `0x240FF8` clears 16 bytes at
`[R14-0xC]` at start and no normal store writes it; the task issues RTOS
`INT #0x40` calls that the emulator skips. Follow-up 9 `[emulator]`+`[code]`: the writer is `0x5EEC0(R4=R14-0xC)` →
`0x5F234` → `0x62CDA` → `0x63D52` → `0x6E376`/`0x6E38A`, which read the
pointer table at `0x9D290128`; that table is filled by the pool builder
`0x6DDCC` (the function holding the Y/UV slot offsets). So the destinations
are from that table family; the exact arrays used in the camera's ready state
depend on runtime values (`[0x9D28A658]`, `[0x9D28A4FC]`, `[0x9D28A560]`, the
`0x6A340` index) — `[unknown]`.

### 2.3 Encoder driver `[code]`+`[emulator]`

- `0xAD2C8`: `[0xC74A0]` state check, then `object+0x98 - 1` is a 1..13 case
  index into `[0xF56EC + 4*index]` (`0xAD30C`-`0xAD322`). Bodies in the **main
  program** at `0xAD324`-`0xAD3FE` write hardcoded W/H to `[0xC745C]/[0xC745E]`:

| body | width | height |
|---|---:|---|
| `0xAD324` | 1440 | 1088 |
| **`0xAD332`** | **1920** | **1088** |
| `0xAD340` / `0xAD34E` | 1920 | 512 / 576 |
| `0xAD35C` | 1280 | 720 (720p) |
| `0xAD36A` / `0xAD386` / `0xAD3A2` | 720 / 704 / 352 | 480 or 576 |
| `0xAD3BE` / `0xAD3CC` / `0xAD3D8` / `0xAD3E6` | 352 / 320 / 640 / 352 | 288 / 224 / 432 / 256 |
| `0xAD3F4` default | 1440 | 1088 |

  **Neither the table nor an equivalent address table is present at runtime in
  the bytes available** (`0xF56DC`/`0xF56EC` all `FF`). With the real image the
  emulator stops at `PC=FFFFFFFF`; only a synthetic word `[0xF56F0]=0x000AD332`
  (plus synthetic `0xC74A0=1` and object `+0x98=2`) reaches `0xAD332`. So the
  case body is proven to write 1920×1088; that the camera's index-1 entry is
  `0xAD332`, and that live 1080p24 supplies object value 2, are `[unknown]`.
  Continuations after the case are RAM jumps (`0x82A84548`, `0x82A848C0`,
  `0x82A84938`) — RAM contents not available.
- Common code `0xAD400`-`0xAD5xx` derives (from the W/H halfwords): width>>4 →
  byte `0xC7460` (`0xAD4E2`-`0xAD4E8`), height>>4 → bytes `0xC7461/62`,
  height>>2 → halfword `0xC7464`, layout class 1..4 from `0xAD536`-`0xAD560`
  (thresholds 0x20/0x40/0x60, saturating), `(blocks+3)>>2` byte and
  `blocks<=0x40 ? 1 : 2` from `0xAD562`-`0xAD578`. These are not rejection
  branches; there is no alignment validator; the shifts truncate a
  non-multiple-of-16 immediate.
- `[emulator]` structures `[0xC745C]`/`[0xC7460]`:

| candidate | `C745C` W/H | width/16 | height/16 | height>>2 | layout |
|---|---|---|---:|---:|---|
| stock 1920×1088 | `0780/0440` | `78` (120) | `44/44` | `0110` | `04/1E/02` |
| 1984×1088 (P1A) | `07C0/0440` | `7C` (124) | `44/44` | `0110` | `04/1F/02` |
| 1984×1120 (P1B) | `07C0/0460` | `7C` | `46/46` (70) | `0118` | `04/1F/02` |
| literal 1984×1116 | `07C0/045C` | `7C` | `45/45` (69) | `0117` | `04/1F/02` |

  `[code]` The layout compares stay unchanged for 1984/2240 (classes 4/2 and
  `(blocks+3)>>2` follow the dimensions automatically). The width/16 byte
  `0xC7460` is **derived at runtime**; the file at `0x87460` contains unrelated
  data (`45 A5 73...`), and no direct patch exists or is needed.
- **Follow-up `[code]`:** the driver belongs to the block `0xAB000`-`0xB1400`
  (code from `0xAB046`). Its 84 `LDI:32` references to `0x82A8xxxx` (40 distinct targets) map to
  flash bodies inside the same block with delta `0x829D7000` (e.g. `0xAD302`
  jumps to `0x82A84938` = flash `0xAD938`; `0xAD582` → `0x82A84548` = flash
  `0xAD548`; exact table in the follow-up file §1.1). The tables it reads (`0xF51CC`, `0xF56DC`,
  `0xF56EC`, `0xF57E4`) are all `FF` in the main image **and** the resident
  dump. No 4-byte pointer or `LDI` immediate in the main image or resident dump
  points into `0xAB000`-`0xB1400`; the only direct branches into it come from
  `0xB1404`/`0xB1438` (next region). A twin driver at `0xADE96`-`0xADFC2` uses
  table `0xF57E4` and config `0xC7514`. **Whether the camera executes this
  block (copied to `0x82A82000+` or otherwise) is `[unknown]`**; the `0xAD334`/
  `0xAD33A` edits are proven only as words in it. Settle with a runtime read of
  `0xF56DC`-`0xF571F` and a breakpoint at `0xAD322`/`0xAD332` (RAM copy
  `0x82A842C8`/`0x82A84332`) or a dump of `0x82A82000`-`0x82A88400`.
- `[unknown]` The encoder's input slot link: `0xC745C` is a config struct, not a
  buffer pointer; `encode_cc` uses a slot record; the resized destination
  buffers' connection to the encoder input is not traced. How the undecoded
  codec program consumes W/H is `[unknown]`.

### 2.4 Container `[code]`

- `0x66856` (file creation) selects four dimension pairs; mode 0:
  `0x668E2 9B 01 07 80` (`LDI:20 #0x780,R1`) → `0x668E6 STH R1,@R0`;
  `0x668E8 9B 01 04 38` (`LDI:20 #0x438,R1`) → stored to `0x9D28A68E` via
  `0x66928`. Others: 1280×720 `0x668F2/0x668F8`, 640×424 `0x66902/0x66908`,
  320×216 `0x66912` + delay-slot height `0x6691A`.
- Consumers of the RAM pair `0x9D28A68C/E`: (1) `tkhd` — `0x66972` →
  `0x77EAA` → `0x84E40` stores at `tkhd_object+0x80/+0x84`
  (`0x84E64`-`0x84E6C`), serialized at `0x7F4C4`/`0x7F4D6` with `0x87B6C`
  (16.16); (2) `avc1` — `0x66BC0` → `0x7C43E` → `0x874C4`/`0x8750E`/`0x87514`
  stores at `avc1_object+0x54/+0x56`, serialized by `0x8111C` (16-bit BE
  `0x87B58` at `0x81172`-`0x8118E`). Playback reads `tkhd` back through
  `0x674E4`-`0x674F2` → `file_info+0xC4/+0xC8`.
- The MP4 box writer `0x75618`-`0x83976` contains **no** `#0x780`, `#0x438`
  or `#0x440` immediate; `avcC` is a raw blob (constructor `0x8259C`, size
  `0x8252A`, writer `0x82534` copies `object+0x34` for `object+0x38` bytes);
  `stsz` `0x8302E`, `stco` `0x83220`, `stts` `0x82BEC`, `mdat` are dynamic.
  `0x449000`-`0x4490FC` fourcc records and `0x4490FC`-`0x44913C` boundary
  table hold none of these dimension values; their role stays `[unknown]`.

### 2.5 SPS/PPS/`avcC` and level `[code]`/`[doc claim]`/`[spec]`

- `avcC` copies SPS/PPS extracted from the encoder's NALs. Stock files are
  High 4.0, 120×68 MBs (1920×1088), bottom-cropped to 1080 (from the actual
  local stock `.MOV` inspected by agent 2). The FR CPU `avcC` reader does not
  validate `level_idc`. **Who produces the SPS (FR code or the undecoded codec
  program) is `[unknown]`**; no FR site for level or crop is proven. Do not
  patch an unrelated `0x28` byte.

| coded size | macroblocks | level needed `[spec]` |
|---|---:|---|
| 1920×1088 (stock) | 120×68 = 8160 | 4.0/4.1 (MaxFS 8192) |
| **1984×1088 (P1A)** | 124×68 = **8432** | **≥ 4.2** (MaxFS 8704); exceeds 4.0/4.1 by 240 MBs |
| **1984×1120 (P1B)** | 124×70 = **8680** | **≥ 4.2** (fits 8704 with 24 MBs to spare) |
| 2240×1088 (P2A) | 140×68 = 9520 | ≥ 5.0 (MaxFS 22080) |
| 2240×1120 (P2B) | 140×70 = 9800 | ≥ 5.0 |

  Player/camera acceptance of level 4.2/5.0 and of the crop are `[unknown]`.

### 2.6 Recording frame storage `[code]`

- Pool builder `0x6DE30`-`0x6E1A0` (via allocator `0x6E338`): Y arena total
  `0x19E6000` (`0x6DE7C`), nine Y slots of `0x1FE000` (increments at `0x6DFAA`,
  `0x6DFBA`, `0x6DFC6`, `0x6DFD6`, `0x6DFE6`, `0x6DFF6`, `0x6E006`,
  `0x6E016`); UV arena total `0xCF3000` (`0x6DF84`), nine UV slots of `0xFF000`
  (increments at `0x6E12E` (LDI:20), `0x6E13C`, `0x6E14C`, `0x6E15C`, `0x6E16C`,
  `0x6E17C`, `0x6E18C`, `0x6E19C`). The totals already exceed the nine-slot
  arrays (Y 9×`0x1FE000` = `0x11EE000`, UV 9×`0xFF000` = `0x8F7000`), so the
  arrays fit numerically for every candidate without growing the totals.
- `[unknown]` Whether these exact slots are the encoder's input frames (the
  link to the `0x2413A8` destination arguments). The size identities
  (`0x1FE000` = 1920×1088 luma, `0xFF000` = its chroma plane, the harness
  seeds `0x8E000000` + `0x1FE000`) are consistent but not a link proof.
- Other recording values: compressed stream buffers eight × `0x1A0000`
  (`0x6DDF6`-`0x6DE4E`), MOV work area `0x400000` (`0x6DEC8`), metadata
  capacities `0x400000`/`0x200000` (`0x6636A`/`0x6ABB0`) with checked bounds,
  four GOP buffers `0x300000` (`0x6E4C2`/`0x6E4D2`/`0x6E4E0`/`0x6E4EE`). None
  of these is a resolution constant; no change is proposed.

### 2.7 Playback acceptance gate `[code]`

`0x6F4CE` play action: open/probe MOV (`0x6F986`), then `0x6F54A` → `0x6FAB8`
validates timescales, **image size**, GOP length, audio timing; only on success
calls `0x6FDFA` (codec setup) etc. The image-size part at `0x6FB5C`-`0x6FBC2`:

| accepted `tkhd` pair | width check | height check | mode stored at `0x6FBDC` |
|---|---|---|---|
| 1920×1080 | `0x6FB60` `#0x780` | `0x6FB6E` `#0x438` | 0 |
| 1280×720 | `0x6FB7A` `#0x500` | `0x6FB86` `#0x2D0` | 1 |
| 640×424 | `0x6FB92` `#0x280` | `0x6FB9E` `#0x1A8` | 2 |
| 320×216 | `0x6FBA8` `#0x140` | `0x6FBB6` `#0xD8` | 3 |

Any other pair → `0x6FBC2` logs `ERROR## decode: not support image size`
(`0xD2940`; logger `0x197C28` is an empty stub), sets `R4=0xFF`, returns
through `0x6FDC8`. Caller `0x6F54C`-`0x6F566` closes the file and returns
`0xFF`; **`0x6FDFA`, `0x70986`, `0x6FC62` and the 3 MB checks are never
reached**. So saved 1920×1080 is explicitly required for mode 0 in stock
playback, from `tkhd` (not `avc1`), before GOP or size checks. Whether another
CPU path or computed caller bypasses it is `[unknown]`; none was found.
File-listing/thumbnail behaviour is not part of this gate (§2.9).

### 2.8 Playback decoder geometry and nine-picture pool `[code]`+`[arithmetic]`

- Mode propagation: `0x6FDFA` sets `R4=1`, `R5=[0x9D290934]` (mode), calls
  `0x69ED2` → playback branch `0x69F6C` → `0x87CBA`. Mode 0 maps to codec
  class 0; `0x882F4` → `0x88510` → `0x88646`. Mode-0 writes at `0x8867A`:
  full-frame size `0x2FD000` → `0x8AC5A` (`0x50014908`); `0x88688`: luma
  `0x1FE000` → `0x8AC46` (`0x50014904`); `0x88696`: pitch `0x780` (call
  `0x886A0` → `0x8AC6E`, mirror bank `0x5001490C`, mask `0x7FF`). Mode 1/2/3
  have their own values (1280/640 etc.).
- None of the 19 static calls to the **main** pitch setter `0x8A974`
  (`0x5001410C`) executes on this playback branch; the playback-sized calls
  are to the **mirror** setter `0x8AC6E`. Computed/runtime calls are not
  excluded.
- Other mode-0 geometry consumers: `0x6F0AA`/`0x6F0AE`/`0x6F0B2`/`0x6F0B6`
  (visible 1920×1080, coded 1920×1088, `0x6F0F6` computes the coded product),
  `0x72974`/`0x72978`/`0x7297C`/`0x72980` (display geometry/chroma offsets),
  `0x6D6EC`/`0x6D6F2`/`0x6D6F6`/`0x6D6FA` (helper A: luma span `0x1FE000`,
  width 1920, pitch/width 1920, visible height) called at `0x7263C`/`0x726C8`,
  and `0x6D7AC`/`0x6D7B2`/`0x6D7B6`/`0x6D7BA` (helper B) called at `0x72704`.
- Nine-picture pool: layout `0x6E5D0` total `0x1AE5000` = 9 × `0x2FD000`;
  slot offsets at `0x6E614`, `0x6E624`, `0x6E634`, `0x6E644`, `0x6E654`,
  `0x6E664`, `0x6E674`, `0x6E684` (step `0x2FD000`). Playback region-2 usage
  was quoted `[camera]` as `0x03ABB000` of `0x04000000`, tail `0x545000`.

| candidate | Y / frame | UV / frame | NV12 frame | 9-slot total | growth | tail left |
|---|---:|---:|---:|---:|---:|---:|
| stock 1920×1080 | `1FE000` | `FF000` | `2FD000` | `1AE5000` | — | `545000` |
| **P1A 1984×1080** | `20F000` | `107800` | `316800` | `1BCA800` | `E5800` | **`45F800`** |
| **P1B 1984×1116** | `21E800` | `10F400` | `32DC00` | `1C9BC00` | `1B6C00` | **`38E400`** |
| P2A 2240×1080 | `253000` | `129800` | `37C800` | `1F60800` | `47B800` | `C9800` |
| P2B 2240×1116 | `264800` | `132400` | `396C00` | `204CC00` | `567C00` | **−`22C00`** |
| 2432×1116 | `299000` | `14C800` | `3E5800` | `2311800` | `82C800` | −`2E7800` |
| 2560×1116 | `2BC000` | `15E000` | `41A000` | `24EA000` | `A05000` | −`4C0000` |

  `[code]` The stock per-picture span cannot hold any candidate. Both 1984
  profiles and 2240×1080 fit the region-2 tail numerically; 2240×1116 and wider
  do not. `[unknown]` All consumers of the relocated slot addresses, codec
  address windows and the hardware acceptance of the new stride.
- Region-2 overflow is checked against 64 MB at `0x6E922`-`0x6E92C`; on
  overflow it only logs (`0xD2180`, empty logger) and continues. Raising that
  compare does not create memory (not a fix).

### 2.9 3 MB limits and patches 101/102 `[code]`+`[camera]`

- Four playback GOP buffers of `0x300000` (3,145,728 B) at `0x6E4C2`,
  `0x6E4D2`, `0x6E4E0`, `0x6E4EE`; three limit compares `CMP #0x300000; BLS pass`
  at `0x70C82`, `0x70F56`, `0x71172`; a fourth check at `0x70B2A` against
  `0x300000 - R11` (R11 dynamic from `0x70A80`-`0x70A8C`; runtime threshold
  `[unknown]`). These are **collected-byte limits, not resolution checks**.
- Patch 101 (validator `0x2FC6B` `ADD2 #-6`, `0x2FC6D` `LDI:8 #0x19`,
  `0x2FC77`-`0x2FC79` relocated table pointer, 100-byte table at file
  `0x517300`-`0x517363`) and patch 102 (recorder case 0 `0x23D17` `C4→64` =
  6 frames) are untouched by every candidate here (0 byte overlap). The 3 MB
  limit and 6-frame acceptance are resolution-independent in code.
- `[camera]` `PLAY6B`: 62.4 Mbps, 6-frame groups, largest GOP 2,465,832 B,
  plays with sound; a pre-fix 12-frame clip with 4,230,089 B largest group does
  not play. `[unknown]` Actual GOP sizes for a wider frame at the same bitrate
  and GOP length — must be measured off-card (`stsz`/keyframe sums) and checked
  against `0x300000`; do not enlarge the GOP buffers on width alone.

### 2.10 Thumbnails, previews, embedded JPEGs

- `[code]` Every stock `.MOV` (agent 2 inspected local clips) embeds **NCTH
  160×120** and **NCVW 1920×1080** JPEGs; metadata has a checked 2 MiB bound
  (`0x6DEC8` work area `0x400000`; `0x6636A`/`0x6ABB0` capacities
  0x400000/0x200000). The producer and SOF source of those JPEGs is `[unknown]`
  — they may remain 1920×1080 (cropped/scaled) or follow the new size; a
  wider file's embedded preview behaviour is a camera test.
- Live view preview stays 640×360 (`0x35D738` preview fields unchanged).
- `[code]` Gallery code `0x74820`, `0x74960`, `0x74F7E` compares against
  1920/1280 to choose layout constants; the inspected branches do not reject a
  mismatch; their thumbnail role/callers are `[unknown]`. Thumbnail acceptance of
  a 1984-wide file is `[unknown]`; test gallery listing separately from play.

---

## 3. Step 1 design — saved 1984×1080 (P1A) / 1984×1116 (P1B)

### 3.1 What the build is

- Base: **plain `PLAY6B`** (1:1 picture 1984×1116, patches 100/101/102). Do not
  test Step 1 on the squeeze base first; keep the 2240 squeeze base separate.
- Set **A** = resize/output + encoder + MOV literals (the "must" edits).
- Set **B1/B2** = recording Y/UV slot increments (coherent 1984 frame pool).
- Set **B3** = full-size codec geometry registers (NV12 size, Y size, pitch) in
  all full-size branches (main + mirror + duplicates; 24 sites).
- Set **C** = playback gate + mode-0 geometry + nine-picture layout (only
  needed for **in-camera playback**; without it the PC file is valid but the
  camera rejects it at `0x6FBC2`).
- All values are Class A (table data) or Class B (instruction immediates:
  `LDI:20`/`LDI:32` immediates, compare immediates). **No branch opcode,
  register nibble, instruction length, computed jump or new code is changed**
  except the one named site `0x6E12E` (§3.4). Compare immediates at `0x6FB60`/
  `0x6FB6E` change the validation outcome (named risk).

### 3.2 Exact site bank

`file = mem − 0x40000` for every row. P1A column applies to 1984×1080; P1B
column to 1984×1116; `—` = stock retained. STOCK values were byte-verified.
`[emulator]` results are about bytes under synthetic state only.

#### Set A — output, recompute, encoder, MOV (P1A = 5 sites; P1B = 8)

| # | mem (file) | stock bytes | P1A | P1B | class | role / proof |
|---|---|---|---|---|---|---|
| A1 | `0x35C700` (`0x31C700`) | `0780` | `07C0` | `07C0` | A | resize output width; changed file `0x31C701` `80→C0`; `[emulator]` table-only 255, recompute 256 |
| A2 | `0x35C702` (`0x31C702`) | `0438` | — | `045C` | A | resize output height; changed file `0x31C703` `38→5C`; `[emulator]` 256/256 with A3+A4 |
| A3 | `0x1A294A` (`0x16294A`) | `C010` | `C000` | `C000` | B | brightness job `+0x40=0` → recompute `0x1A2312`; changed file `0x16294B` `10→00`; not mode-local (720p collateral) |
| A4 | `0x1A298E` (`0x16298E`) | `C010` | `C000` | `C000` | B | colour job `+0x40=0`; changed file `0x16298F` `10→00`; both A3+A4 are required |
| A5 | `0x668E4` (`0x268E4`) | `0780` | `07C0` | `07C0` | B | actual MOV/tkhd+avc1 width immediate inside `0x668E2 9B 01 07 80`; changed file `0x268E5` `80→C0` |
| A6 | `0x668EA` (`0x668EA`) | `0438` | — | `045C` | B | MOV height immediate inside `0x668E8 9B 01 04 38`; changed file `0x268EB` `38→5C` |
| A7 | `0xAD334` (`0x6D334`) | `0780` | `07C0` | `07C0` | B | encoder width immediate (`0xAD332 9B 00 07 80`); changed file `0x6D335` `80→C0`; `[emulator]` `C745C=07C0`, width/16 `7C` |
| A8 | `0xAD33A` (`0x6D33A`) | `0440` | — | `0460` | B | encoder coded height 1120 (`0xAD338 9B 00 04 40`); changed file `0x6D33B` `40→60`; visible-1116 crop `[unknown]` |

Rejected: `0x1A237E 9B04 0100→0000` — no effect on recording jobs 6/7.
Layout class compares `0xAD536`-`0xAD578` unchanged (classes stay 4/2; second
value becomes `0x1F`/`0x23`). `0xC7460` width/16 derived (`78→7C`/`8C`): no
patch. `0x35C700` stays a table index-0 entry; index 1 (720p) and 2 unchanged.

#### Set B1 — recording Y slot increments (8 sites, all P1A/P1B)

Each is `9F82 <imm32>`; stock `i×0x1FE000` → P1A `i×0x20F000` → P1B
`i×0x21E800` (`i` = 1..8). Arena total `0x6DE7C` = `0x19E6000` **unchanged**.

| mem | stock | P1A | P1B |
|---:|---:|---:|---:|
| `0x6DFAA` | `0x001FE000` | `0x0020F000` | `0x0021E800` |
| `0x6DFBA` | `0x003FC000` | `0x0041E000` | `0x0043D000` |
| `0x6DFC6` | `0x005FA000` | `0x0062D000` | `0x0065B800` |
| `0x6DFD6` | `0x007F8000` | `0x0083C000` | `0x0087A000` |
| `0x6DFE6` | `0x009F6000` | `0x00A4B000` | `0x00A98800` |
| `0x6DFF6` | `0x00BF4000` | `0x00C5A000` | `0x00CB7000` |
| `0x6E006` | `0x00DF2000` | `0x00E69000` | `0x00ED5800` |
| `0x6E016` | `0x00FF0000` | `0x01078000` | `0x010F4000` |

#### Set B2 — recording UV slot increments (8 sites; 7 value edits + 1 obstruction)

| mem (file) | instruction | stock | P1A | P1B |
|---:|---|---:|---:|---:|
| `0x6E12E` (`0x2E12E`) | `9B F2 F0 00` **LDI:20** | `0x0FF000` | **`0x107800` not encodable** | **`0x10F400` not encodable** |
| `0x6E13C` | `9F82` LDI:32 | `0x1FE000` | `0x20F000` | `0x21E800` |
| `0x6E14C` | `9F82` LDI:32 | `0x2FD000` | `0x316800` | `0x32DC00` |
| `0x6E15C` | `9F82` LDI:32 | `0x3FC000` | `0x41E000` | `0x43D000` |
| `0x6E16C` | `9F82` LDI:32 | `0x4FB000` | `0x525800` | `0x54C400` |
| `0x6E17C` | `9F82` LDI:32 | `0x5FA000` | `0x62D000` | `0x65B800` |
| `0x6E18C` | `9F82` LDI:32 | `0x6F9000` | `0x734800` | `0x76AC00` |
| `0x6E19C` | `9F82` LDI:32 | `0x7F8000` | `0x83C000` | `0x87A000` |

Arena total `0x6DF84` = `0xCF3000` **unchanged** (arrays end `0x943800` /
`0x989400`; tails `0x3AF800` / `0x369C00`). First site is the obstruction.

#### Set B3 — full-size codec geometry branches (24 sites, P1A/P1B)

Rule: stock value `0x2FD000` → P1A `0x316800` → P1B `0x32DC00` (NV12);
stock `0x1FE000` → `0x20F000` / `0x21E800` (Y); stock `0x780` → `07C0`
(P1A/P1B) (pitch, `LDI:20 #0x780,R4`). Instruction starts (verify the stock
bytes from the listing below):

| kind | mem sites (file = mem−0x40000) |
|---|---|
| NV12 `9F84 002FD000` | `0x88320`, `0x8867A`, `0x8891A`, `0x88C2C` |
| Y `9F84 001FE000` | `0x8832E`, `0x88426`, `0x8855C`, `0x88688`, `0x88928`, `0x889F4`, `0x88B2A`, `0x88C3A` |
| pitch `9B04 0780` | `0x8833C`, `0x8843E`, `0x88460`, `0x88574`, `0x88596`, `0x88696`, `0x88936`, `0x88A0C`, `0x88A2E`, `0x88B42`, `0x88B64`, `0x88C48` |

These are the writes of the full-size branch set (`0x8A94C`/`0x8A960` sizes,
`0x8A974` main pitch / `0x8AC6E` mirror pitch setters). **Which branches the
recording path actually executes is `[unknown]`** (main, mirror, and duplicate
groups all exist, with separate `0x2FD000/0x1FE000/0x780` immediates). Three of
them (`0x8867A`, `0x88688`, `0x88696`) are confirmed playback mode-0 writes and
are therefore also in Set C. The 720p/640 arguments are different sites and
must not be touched.

#### Set C — playback gate, mode-0 geometry, nine-picture layout

`file = mem − 0x40000`. 23 sites for P1A, 30 for P1B (seven height rows are
P1B-only). `[code]` values verified; no emulator proof of playback acceptance
of the new sizes exists (codec not modelled).

| mem (file) | stock instruction | P1A (1984×1080) | P1B (1984×1116) | role |
|---|---|---|---|---|
| `0x6FB60` (`0x2FB60`) | `9B000780` | `9B0007C0` | `9B0007C0` | whitelist width (B-CMP) |
| `0x6FB6E` (`0x2FB6E`) | `9B010438` | — | `9B01045C` | whitelist height (B-CMP) |
| `0x6F0AA` (`0x2F0AA`) | `9B0B0780` | `9B0B07C0` | `9B0B07C0` | mode-0 visible width |
| `0x6F0AE` (`0x2F0AE`) | `9B0A0438` | — | `9B0A045C` | mode-0 visible height |
| `0x6F0B2` (`0x2F0B2`) | `9B090780` | `9B0907C0` | `9B0907C0` | mode-0 coded width |
| `0x6F0B6` (`0x2F0B6`) | `9B080440` | — | `9B080460` | mode-0 coded height |
| `0x72974` (`0x32974`) | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | display visible width |
| `0x72978` (`0x32978`) | `9B090438` | — | `9B09045C` | display visible height |
| `0x7297C` (`0x3297C`) | `9B080780` | `9B0807C0` | `9B0807C0` | display coded width |
| `0x72980` (`0x32980`) | `9B040440` | — | `9B040460` | display coded height |
| `0x8867A` (`0x4867A`) | `9F84002FD000` | `9F8400316800` | `9F840032DC00` | mirror full-frame size |
| `0x88688` (`0x48688`) | `9F84001FE000` | `9F840020F000` | `9F840021E800` | mirror luma size |
| `0x88696` (`0x48696`) | `9B040780` | `9B0407C0` | `9B0407C0` | mirror pitch |
| `0x6D6EC` (`0x2D6EC`) | `9F80001FE000` | `9F800020F000` | `9F800021E800` | helper A luma span |
| `0x6D6F2` (`0x2D6F2`) | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | helper A width |
| `0x6D6F6` (`0x2D6F6`) | `9B090780` | `9B0907C0` | `9B0907C0` | helper A pitch/width |
| `0x6D6FA` (`0x2D6FA`) | `9B080438` | — | `9B08045C` | helper A visible height |
| `0x6D7AC` (`0x2D7AC`) | `9F80001FE000` | `9F800020F000` | `9F800021E800` | helper B luma span |
| `0x6D7B2` (`0x2D7B2`) | `9B0B0780` | `9B0B07C0` | `9B0B07C0` | helper B width |
| `0x6D7B6` (`0x2D7B6`) | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | helper B pitch/width |
| `0x6D7BA` (`0x2D7BA`) | `9B090438` | — | `9B09045C` | helper B visible height |
| `0x6E5D0` (`0x2E5D0`) | `9F8701AE5000` | `9F8701BCA800` | `9F8701C9BC00` | nine-picture total |
| `0x6E614` (`0x2E614`) | `9F82002FD000` | `9F8200316800` | `9F820032DC00` | slot 1 offset |
| `0x6E624` (`0x2E624`) | `9F82005FA000` | `9F820062D000` | `9F820065B800` | slot 2 offset |
| `0x6E634` (`0x2E634`) | `9F82008F7000` | `9F8200943800` | `9F8200989400` | slot 3 offset |
| `0x6E644` (`0x2E644`) | `9F8200BF4000` | `9F8200C5A000` | `9F8200CB7000` | slot 4 offset |
| `0x6E654` (`0x2E654`) | `9F8200EF1000` | `9F8200F70800` | `9F8200FE4C00` | slot 5 offset |
| `0x6E664` (`0x2E664`) | `9F82011EE000` | `9F8201287000` | `9F8201312800` | slot 6 offset |
| `0x6E674` (`0x2E674`) | `9F82014EB000` | `9F820159D800` | `9F8201640400` | slot 7 offset |
| `0x6E684` (`0x2E684`) | `9F82017E8000` | `9F82018B4000` | `9F820196E000` | slot 8 offset |

Playback sites that stay stock: `0x70C82`, `0x70F56`, `0x71172`, `0x70B2A`,
the four `0x300000` buffers, `0x6E4C2`/`0x6E4D2`/`0x6E4E0`/`0x6E4EE`,
patch 101/102 sites, id 24, id 96, the stream-window `0x600000` (`0x888AC`-
`0x888C4`), and the 720p/640/320 modes. Changing the mode-0 compare immediates
means **stock 1920×1080 clips no longer match mode 0** in that build (old clips
would be rejected by the camera's own playback); accepting both sizes requires
a program-flow change not designed here. Named risk R5.

### 3.3 Effort and counts `[code]` (computed by set intersection over the bank)

| set | P1A sites | P1B sites | notes |
|---|---:|---:|---|
| A output/recompute/encoder/MOV | 5 | 8 | value edits only |
| B1 Y slots | 8 | 8 | `LDI:32` immediates |
| B2 UV slots | 7 | 7 | + 1 obstruction `0x6E12E` (code-size change needed) |
| B3 codec geometry (24) | 24 | 24 | 3 overlap with C (`0x8867A/88/96`) |
| C playback (23/30) | 23 | 30 | 23 includes the 3 overlapping B3 |
| **unique value-editable sites** | **64** | **74** | **103 / 113 changed bytes**, 204 / 224 operand bytes (322 / 356 including instruction opcodes) |
| obstruction | 1 | 1 | `0x6E12E` |

Split by purpose: **recording-side coherent bank** = A + B1 + B2 + B3 =
5+8+7+24 = 44 value sites (+1 obstruction) for P1A, 8+8+7+24 = 47 for P1B.
**Playback addition** = C sites not already in B3 = 20 new sites for P1A, 27
for P1B (the other 3 are shared with B3).

Exact byte-overlap checks (parent, set intersection over file offsets): all
64/74 sites' field and changed bytes have **0** overlap with `preflash.py`
PROTECTED ranges `(0x0,0xE00)`, `(0x94A38,0x95C00)`, `(0x95C2C,0x9FFFC)` (file
form), hook `0x95C00`-`0x95C2B`, vector `0x9FFFC`-`0x9FFFF`, resident
`0xA0000`-`0xBFFFF`, the relocated playback table `0x517300`-`0x517363`, and
with **every one of the 102 patch ids** in `tools/d3200-0104-patches.json`
(including 24, 66, 68, 70, 90, 93, 96, 98, 100, 101, 102). `[code]`

### 3.4 The `0x6E12E` obstruction — named program-flow change (required if B2 is used)

`[code]` At `0x6E12C`-`0x6E136`: `LD @(R13,R8),R1`; `LDI:20 #0xFF000,R2`
(`9B F2 F0 00`, 4 bytes); `ADD R2,R1`; `LDI:8 #4,R13`; `ST R1,@(R13,R0)`.
The FR `LDI:20` immediate is 20 bits unsigned (emulator test: `9B53 4321` →
`0x54321`). `0x107800` (P1A) and `0x10F400` (P1B) need 21 bits and cannot be
encoded. No 4-byte sequence of 2-byte instructions reaches `0x107800` either
(lowest set bit is bit 11; `0x107800>>11 = 0x20F` does not fit 8 bits). The Y
slots and the other seven UV slots are `LDI:32` and do encode the values.

**PF-1 (concrete, designed and emulator-proven; a named program-flow change):**

- **PF-1a** — replace the 8 bytes at mem `0x6E12E` (file `0x2E12E`):
  stock `9B F2 F0 00 A6 21 C0 4D` (`LDI:20 #0xFF000,R2; ADD R2,R1; LDI:8 #4,R13`)
  → `9F 8C 00 55 74 00 97 1C` (`LDI:32 #0x00557400,R12; CALL @R12`). Same
  length; no address shifts.
- **PF-1b** — new 12-byte routine at mem `0x557400` (file `0x517400`, `FF` in
  stock and PLAY6B; 0x9C bytes after the patch-101 table, inside the same
  vetted all-`FF` run `0x557280`-`0x55C727`):
  `9F 82 00 10 78 00 A6 21 C0 4D 97 20` =
  `LDI:32 #0x00107800,R2; ADD R2,R1; LDI:8 #0x04,R13; RET`.
- Flow: `CALL @R12` sets RP = `0x6E136` (SP unchanged); the cave computes
  R2 = 0x107800, adds it to R1, sets R13 = 4, `RET` returns to `0x6E136`
  (`ST R1,@(R13,R0)` = slot 1), then stock code continues at `0x6E138`. R12 is
  scratch in the pool builder; it saves RP at entry and makes many calls.
  `[emulator]` stock control: stock 8 bytes at `0x6E12E` from base `0x9D100000`
  → R1 `9D1FF000` (base+0xFF000), R2 `000FF000`, R13=4, 3 ticks. PF-1:
  → R1 `9D207800` (base+0x107800), R2 `00107800`, R13=4, PC `0x6E136`, SP
  unchanged, 10 ticks (isolated cave runs; rest of pool builder not executed).
- Variants: P1B cave immediate `9F 82 00 10 F4 00` (#0x10F400); 2240×1116
  `9F 82 00 13 24 00` (#0x132400).
- `[emulator]` PF-1 was also run **inside the real pool builder** (TaskRun4,
  follow-up 9 §1.4): with ids 104,105,108,109 in RAM the table at `0x9D290128`
  shows Y slots step `0x20F000`, UV slots step `0x107800` (slot 1 = base +
  `0x107800` via the cave), and the record task's job call at `0x2412A4`
  receives Y slot 1 `0x9EB0D000` / UV slot 1 `0x9FE6F000` instead of stock
  `0x9EAFC000` / `0x9FE66800`.
- Risk: new runtime code (CALL/RET + 12 bytes in a formerly blank flash area) —
  named program-flow change; audit like patch 101; new patch ids needed.
- Alternative: prove by trace that this UV pointer group is not the
  encoder-input frame store (linkage `[unknown]`, §2.6). Then B2 first site is
  not needed and Step 1 stays value-only.

Until PF-1 or that trace is accepted, **P1A/P1B is not a complete camera-ready
build**; the value-only part (A, B1, B2-minus-first, B3, C) is fully specified
above.

### 3.5 What is still `[unknown]` for Step 1 (settling traces)

| unknown | settling trace |
|---|---|
| does live 1080p24 reach body `0xAD332`? The block `0xAB000`-`0xB1400` is written for RAM `0x82A82000` (delta `0x829D7000`); no static entry from outside; tables `0xF51CC`/`0xF56DC`/`0xF56EC`/`0xF57E4` are `FF` in main image and resident dump; no copier/loader/pointer/size found (follow-up 8 §3) | runtime read of `0xF56DC`-`0xF571F`, `0x82001B88` and driver object before `0xAD322`; breakpoint at `0xAD332`/RAM copy `0x82A84332`; RAM dump of `0x82A82000`-`0x82A88400`; copy-routine trace |
| which B3 branch set runs on recording? | breakpoint/trace at `0x8A974`/`0x8AC6E` callers (0x88340-0x88BFE) with the real mode; read `0x5001410C`/`0x5001490C` |
| is the recording frame pool the B1/B2 group? **PROVEN for kind 0** `[emulator]`+`[code]`: `0x5EEC0(R4=R14-0xC)`→`0x5F234`→`0x62CDA`→`0x63D52`→`0x6E38A(kind=[0x9D28A658]=0, i)` returns `TBL+0x0C+4i` (Y slot i) and `TBL+0xE8+4i` (UV slot i) from the table at `0x9D290128` built by `0x6DDCC`; ready-state TaskRun3 at `0x2412A4`: R5=Y slot 0, [R14-0x8]=UV slot 0 (follow-up 9 §1.3) | camera's `[0x9D28A658]` value and the per-frame `0x6A340` index (other kinds 1/2 select other pairs) |
| visible-1116 crop / SPS level and crop writer | parse `level_idc`/SPS from a real recorded file; disassemble/microcode trace of the encoder; find the type-7 NAL producer |
| embedded NCTH/NCVW JPEG producer and size | inspect the JPEG SOF after a 1984 recording; trace `0x6636A`/`0x6ABB0` writer |
| hardware acceptance: pitch 1984, coded 1984×1120, resize outputs 1984×1080/1116, 28 MB region pool relocation, decoder at 1984 | camera tests §7; ask-first USB register reads only on an approved stock setup (not on this build) |
| actual GOP sizes and 4th limit threshold at 64 Mbps | off-card `stsz`/keyframe sums; runtime trace `0x70A80`-`0x70A8C` |

---

## 4. Step 2 — saved 2240 or wider 1:1 file

Prerequisite: the 2240×1116 **picture source** on the sensor/picture stage
(ids 66 and 98 replacing 90 on `PLAY6B`, the squeeze base Claude Code is
building; picture object `0x35D748`/`0x35D784` = `08C0`, colour `0x264800`,
engine rows 2248, id 98 `+A` = `0x06EE`). The emulator `WideProof` run with
ids 66 + PLAY6B-relative 98 + pitch12 + recompute shows path 2/5 `2240×1116`,
`256/256` both axes, reads 2240×1116, `TOO BIG`/`READS TOO FAR` zero, end
`3,763,200 / 4,128,768` `[emulator]`. Without that picture base, a 2240 output
would only upscale the 1984 source.

Further sites beyond Step 1 (all `file = mem − 0x40000`, Class B unless noted):

| area | change for 2240×1116 | P2A 2240×1080 | note |
|---|---|---|---|
| picture source | ids 66 + 98 (2240 picture) | same | separate camera-observed base first |
| A1 `0x35C700` | `0780→08C0` (2240) | `08C0` | output width |
| A2 `0x35C702` / A8 `0xAD33A` / A6 `0x668EA` | `045C` / `0460` / `045C` | `0438` / `0440` / `0438` | height/coded height/MOV |
| A7 `0xAD334` | `08C0` (140 blocks, `8C`) | `08C0` | width/16 derived |
| A3/A4 recompute | as Step 1 | as Step 1 | emulator 256/256 for both |
| masks main `0x8A974` | **12-bit**: file `0x4A980 F8→F0`, `0x4A986 07→0F`, `0x4A99A 07→0F` | same | `0x8C0`=2240 > `0x7FF`; mask is software `[code]`+`[emulator]` |
| masks mirror `0x8AC6E` (playback) | **12-bit**: file `0x4AC7A F8→F0`, `0x4AC80 07→0F`, `0x4AC94 07→0F` | same | mode-0 playback sets pitch via mirror setter |
| B3 geometry (24) | NV12 `0x396C00`, Y `0x264800`, pitch `08C0` | NV12 `0x37C800`, Y `0x253000`, pitch `08C0` | all 0x2FD000/0x1FE000/0x780 sites |
| B1 Y slots | `i×0x264800` | `i×0x253000` | LDI:32 |
| B2 UV slots | `i×0x132400` (first `0x132400` obstruction stays) | `i×0x129800` | first site still > 20-bit |
| C whitelist `0x6FB60` | `9B0008C0` | `9B0008C0` | width compare |
| C heights `0x6FB6E`, `0x6F0AE`, `0x6F0B6`, `0x72978`, `0x72980`, `0x6D6FA`, `0x6D7BA` | `045C` / `0460` | — (stay 1080/1088) | P2A no height change |
| C widths `0x6F0AA`, `0x6F0B2`, `0x72974`, `0x7297C`, `0x6D6F2`, `0x6D6F6`, `0x6D7B2`, `0x6D7B6` | `08C0` | `08C0` | visible/coded/pitch |
| C mirror `0x8867A`/`0x88688`/`0x88696`, helpers `0x6D6EC`/`0x6D7AC` | `0x396C00` / `0x264800` / `08C0` | `0x37C800` / `0x253000` / `08C0` | |
| C nine-picture `0x6E5D0` + offsets `0x6E614`..`0x6E684` | total `0x204CC00`, offsets `i×0x396C00` | total `0x1F60800`, `i×0x37C800` | **P2B −`0x22C00` short in region 2 → redesign**; P2A fits (`0xC9800` left) |
| H.264 level `[spec]` | ≥5.0 (9800 MBs) | ≥5.0 (9520 MBs) | SPS producer `[unknown]` |

Wider (2432 / 2560): playback pool is −`0x2E7800` / −`0x4C0000`; 2432 wide-A
camera evidence already shows picture damage `[camera]`; 2560 needs the picture
slot `0x13A3BA` = `0x420000` (`[emulator]` fits only synthetically). Not
designable as a safe option now; keep as `[unknown]`.

---

## 5. Emulator proofs (stock control first) `[emulator]`

Harnesses/logs: `%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\4\`
(agent 4), `...\bigger-file\1\` (agent 1), `...\wider-study\5\`, parent
`wider-study\parent\PitchProof.java`. Model: `DebuggableMemory(false)`,
`loadFile(image, 0x40000, false)`, `FrCPUState(STOP)`, `Platform(MasterClock)`,
`FrEmulator`, `FrInterruptController`, `emu.onClockTick()`; stubs for
hardware-poll breakpoints; **no kernel/µITRON, DMA, external interrupts, real
flash/SD, codec hardware, picture engine, I/O-port model or camera**.

1. **Stock controls.** Output harness (paths 2..7, recording sizes 0..2) on
   decoded stock and on `PLAY6B`: 180 data lines each, only the 4 known
   start/register differences (start `10`→`2014`, `18=A`→`18=7DE`, patch 90),
   `exceptions=0`, `tick-limit=0`, exit 0. Encoder, raster, pitch and playback
   controls matched their stock baselines. `WideProof` 108 lines stock vs
   PLAY6B identical except those lines.
2. **Resize/output.** Table-only `0x35C700` 1984×1080 → 255/264; 1984×1116 →
   255/255 (not 1:1). With `0x1A294A`+`0x1A298E` `C010→C000`: 1984×1080 →
   256/264, source area read 1984×1113, phase X zero; 1984×1116 → 256/256,
   read 1984×1116, zero phase both axes; 2240×1116 → 256/256, read 2240×1116.
   0 `TOO BIG`, 0 `READS TOO FAR` across complete runs. Full 2048×1080 →
   256/264 read 2048×1113; 2432/2560 → 256/256 with pitch12 / enlarged slot.
   **Collateral:** stock input + recompute edits change eight 720p lines
   (paths 3/6 vertical 237→238, paths 4/7 469→470). A synthetic "force 256"
   job edit prints 8/12 `READS TOO FAR` — rejected, not a design.
3. **Encoder.** With synthetic `[0xF56F0]=0x000AD332`, `0xC74A0=1`, object
   `+0x98=2`, the driver writes `C745C=0780/0440`, `C7460=78`, `C7461/62=44`,
   `C7464=0110`, layout `04/1E/02` for stock; changing only output table leaves
   these stock. `0xAD334: 0780→07C0` gives `07C0/0440`, width/16 `7C`, layout
   `04/1F/02`; `→08C0` gives `08C0`, `8C`. Height `0460` gives `46/46`, `0118`.
   Runs stop at the synthetic external breakpoint `0x82A848C0` (not codec
   acceptance). With the real image and no synthetic table word the driver
   stops at `PC=FFFFFFFF`.
4. **Raster/buffers.** Stock raster setup executes with stock 1920×1088
   allocation arguments; candidate arguments are 2,158,592 B luma (1984×1088)
   and 2,508,800 B (2240×1120). The allocator itself was not executed; success
   `[unknown]`.
5. **Pitch.** Stock mask (main 0x8A974 / getter 0x8A990; mirror 0x8AC6E /
   getter 0x8AC8A): `0x800`→0 (wraps), `0x8C0`→0xC0; 12-bit widened masks in
   RAM: `0x800`→0x800, `0x8C0`→0x8C0, `0xFFF`→0xFFF, getter `0xABC`; unchanged
   PCs. Software-only facts; hardware acceptance `[unknown]`.
6. **Playback.** `PlayProof` stock vs PLAY6B byte-identical (layout offsets,
   region 1 `0x1C3C800 of 0x4000000`, region 2 58.7 MB, four group-buffer
   getters, six synthetic stream-size triples unchanged); the decoder/codec
   acceptance of wider SPS/frames cannot be emulated. No playback proof of
   Set C's effect exists beyond code tracing.
7. **Byte overlaps** (parent): §3.3 — 0 against all protected areas and all
   102 patch ids.

---

## 6. Named program-flow changes, compliance, risks

### 6.1 Program-flow changes

| id | change | addresses | class | risk |
|---|---|---|---|---|
| PF-1 | concrete: **PF-1a** 8 bytes at `0x6E12E` (`9B F2 F0 00 A6 21 C0 4D` → `9F 8C 00 55 74 00 97 1C` = `LDI:32 #0x557400,R12; CALL @R12`), **PF-1b** 12-byte cave at `0x557400` (`9F 82 00 10 78 00 A6 21 C0 4D 97 20`) — §3.4 | mem `0x6E12E` + `0x557400` (file `0x2E12E` + `0x517400`) | **program-flow change** (new code, CALL/RET, no length change at the site) | only needed if the UV slot group feeds the encoder (linkage `[unknown]`); cave in the vetted all-`FF` run, new patch ids; `[emulator]` verified in isolation (stock control 0xFF000 / PF-1 0x107800); audit like patch 101 |
| — | A, B1, B2(others), B3, C are Class A/B value edits (no branch opcode, register, length, computed jump changed) | §3.2 | value | compare immediates at `0x6FB60`/`0x6FB6E` change validation outcome; recompute immediates are shared with 720p paths |

No other new code is proposed. The already-installed PLAY6B changes
(`PLAYBACK-FIX-DESIGN.md` §5: patch 100 hook, 101 relocated validator table,
102 six-frame groups) are retained as context and not renumbered. Boot/header/
checksums/protected regions are never changed.

### 6.2 Preflash / building

- A new patch id per site group is needed (the DB has 0 sites at any candidate
  byte). Builds must be `PLAY6B`-relative with `orig` recomputed from the
  PLAY6B bytes (not stock) for any id whose stock `orig` differs; existing DB
  ids must not be reused for these sites. `tools/patch-firmware.js` applies
  ascending id order and refuses protected-area changes and missing patch 100.
- `tools/verify-image.py` needs every selected patch's bytes present; new ids
  must be listed consistently. `python tools/preflash.py <file>` must print OK
  (structural only, not safety). `WIDE24`-style builds without patch 100 are
  refused (missing hook/vector) — every build here keeps 100/101/102.

### 6.3 Risk register

| id | risk | evidence / `[unknown]` trace |
|---|---|---|
| R1 | recompute immediates alter 720p recording lines in other paths | `[emulator]` paths 3/6/4/7; camera check of 720p in every build; alternative is per-mode builder change (program-flow, not designed) |
| R2 | 1984/2240 frame pool relayout (B1/B2/B3) overlaps or breaks other users | `[code]` arithmetic; linkage `[unknown]`; trace consumer addresses or test recording stability |
| R3 | encoder input/pitch branch not traced (table `0xF56EC` is `FF`) | `[code]`+`[emulator]`; runtime read `0xF56EC`, `0x82001B88`; if the branch is different, A7/B3 edits may have no effect |
| R4 | `0x6E12E` 20-bit limit | `[code]` `LDI:20` max `0xFFFFF` < `0x107800`; PF-1 or trace the group |
| R5 | mode-0 compare edits drop stock 1920×1080 clips from camera playback | `[code]` whitelist; accept both sizes needs a program-flow change not designed |
| R6 | SPS level/crop unknown; 1984 needs level ≥4.2 | `[spec]`; inspect recorded `level_idc`/SPS; camera/PC test |
| R7 | playback pool relocation consumers (grain, chroma offsets) | `[code]` nine-picture offsets updated; `[unknown]` all readers of slot addresses |
| R8 | actual GOP sizes at 64 Mbps vs 3 MB | `[camera]` stock-like GOPs measured; off-card `stsz`/keyframe sums for a 1984 file |
| R9 | embedded NCVW 1920×1080 thumbnail may not follow the wider frame | `[unknown]`; inspect JPEG after a 1984 clip; gallery test |
| R10 | second/third-stage effects of a wider frame on live view, 720p, AF/exposure | `[camera]`; shoot 720p/live view each build |
| R11 | escaping flash/loader paths | none touched: hook 100 / vector / boot / resident untouched; recovery PLAY6B R830 image available |

---

## 7. Camera test plan — one delta per build, which stage the failure names

All steps are proposed; **no test is claimed to pass**. One variable = one
named functional delta; a coherent same-dimension group (A+B1+B2+B3) is one
recording delta, C is a second delta. Gates for every build: build with
`tools/patch-firmware.js` (no `--no-hook`), patch 100 + 101 + 102 present, new
ids listed; `tools/verify-image.py` and `python tools/preflash.py <file>` OK;
full battery; USB unplugged; never official/older firmware; never `L830????`.
USB is prohibited on every planned build (ids ≥53); optional reads only on an
owner-approved stock setup via `UsbRead.exe` `FC01`/`FE34`/`FC02` and never
`0xFC32`/`0x20736A`/`0x2072E0`.

**BACK-OUT at every step:** copy
`firmware/recovery/PLAY6B-main-program.bin` (13,107,200 B, MD5
`89a20ba54b7c09633a3052df96dcaa0b`) to the card root as `R8300000.BIN`; full
battery, USB unplugged. The loader may start by itself; groups of 3 blinks =
main write, slow blink = success. Battery/card out then battery in; **delete
`R8300000.BIN` straight after**. Recovery covers a bad main program only while
the hook runs.

**Off-card measurement for every clip:** `ffprobe` stream fields (`profile`,
`level`, `width`, `height`, `coded_width`, `coded_height`, `bit_rate`,
`sample_aspect_ratio`, `r_frame_rate`, `nb_frames`), packets (`size,flags,
pts_time`), keyframe-summed GOP bytes vs 3,145,728 B, `tkhd`/`avc1` dimensions,
SPS crop/level, first/middle/last frame inspection (blank, repeated, shifted,
padded, truncated), and SAR/geometry (1984×1080 → SAR 30:31 or square-pixel
1984×1116; 2240×1116 → 1:1; 2240 squeeze SAR 35:31 ≈ 2168 width).

### 7.1 Which stage a failure names

| observation | stage implicated / next step |
|---|---|
| live view dark, frozen, shifted or damaged before recording | picture/source or shared codec setup, not the MOV; BACK-OUT. On Step 2 first suspect the 2240 squeeze base |
| record will not start / no usable file | resize or encoder configuration acceptance (`0x35C700`/`0xAD334`, recompute branch) |
| recording starts, MOV truncated or missing `moov`/`tkhd`/`avc1`, or header dims disagree with target | container/writer or stream-buffer stage (`0x668E2`/`0x668E8`, metadata capacities) |
| header says 1984×1080 (PC `ffprobe` agrees) but frames are blank/garbage/duplicated/padded/visibly short, or the picture still looks like 1920 scaled into 1984 | encoder/input stage or frame-pool layout (A7/A8, B1/B2/B3); compare chart edges at columns 1919/1920 |
| header still says 1920×1080 after the A-set change | the output table entry was not used or another entry/path is active; trace `[0x9D305098]`, `0x2413A8`, `0x668E2` |
| PC decode valid and correct 1984×1080, but camera refuses to play / returns to menu / shows no preview | playback gate (`0x6FB60`/`0x6FB6E`) or decoder geometry (Set C) — do not touch the recording chain |
| camera plays but shows wrong crop/green bar/wrong colours/wrong aspect | playback geometry/pitch (Set C) or decoder pitch acceptance |
| freeze/stop after N frames, missing tail, card-light stall | timing/recording-buffer stage (pool stride B1/B2/B3, stream buffers); compare N, timestamps, GOP bytes |
| 1984 file shows `level < 4.2`, or 2240 `< 5.0` | SPS/level writer stage `[spec]`; fix before judging camera playback |
| largest GOP > 3,145,728 B | 3 MB playback-limit risk is measured; do not enlarge buffers without measurement |

### 7.2 Ordered steps

- **Step 0 — baseline (no build):** PLAY6B: boot, live view ≥1 min, 720p 10 s,
  1080p24 10 s, NEF, in-camera playback of a fresh clip with sound and of the
  old 12-frame control; record baseline profile/level/SAR/GOPs and chart
  frames. Stop if it differs materially from the quoted baseline.
- **Step 1 — P1A recording core, file-only (diagnostic):** P1A **Set A + B1 +
  B2 (needs PF-1) + B3** (recording side; 44 value sites + PF-1 if used).
  Target: MOV/tkhd/avc1 = 1984×1080, coded 1984×1088, ratios 256/264 from the
  emulator model. Expected by code: camera playback rejects it (no Set C) —
  that is not a failure of this step; PC `ffprobe`/frames are the evidence.
  If frames are corrupt, the suspect list is B1/B2/B3 linkage, not MOV.
- **Step 1a (optional diagnostic before PF-1):** if PF-1 is not yet audited,
  build A+B1+B3 (+B2 minus the first slot) and expect a pool-layout fault in
  the 9th-slot region; use only to confirm which stage changes the picture.
- **Step 2 — P1A playback (camera playback of the Step-1 clip):** Step 1 +
  **Set C** (23 sites; 20 new). Check camera playback of the new clip; expect
  stock 1920×1080 clips to be rejected (R5) unless a dual-accept change is
  designed separately. If the camera still refuses, the gate is Set C/decoder.
- **Step 3 — P1B true 1:1:** the P1A build with all values switched to the
  P1B column (A2/A6/A8 + seven playback heights + NV12/Y/slot values 1116).
  Verify visible 1116/coded 1120 crop and level ≥4.2; if the 1116 crop is wrong
  while 1080 works, the crop/SPS writer is the failing stage.
- **Step 4 — squeeze base control (not a bigger file):** P1A/P1B with the
  camera-observed 2240 squeeze base (ids 66+98 instead of 90) only after the
  plain PLAY6B steps; then **Step 5 — P2A 2240×1080** (2240 picture, masks,
  geometry, pool fits) and **Step 6 — P2B 2240×1116** only after a pool redesign.
  Each repeats every gate, observation and the BACK-OUT.

---

## 8. Handover

- New repo files: this document and `docs/bigger-file/1..5-*.md` plus the parent follow-ups `bigger-file/6-followup-encoder-module.md`, `7-p1a-patchid-draft.md` (P1A ids 103–107, PF-1 ids 108–109, P1B ids 110–115), `8-followup-pool-and-pf1.md`, `9-followup-destination-writer-p1b-usb.md`.
- Claude Code owns builds, new patch ids, git and camera/USB work; the user
  flashes and shoots. No firmware build, SD card, flash, USB, commit or push
  was done by this study.
- Before any camera build: decide PF-1 vs the UV-group trace; trace the encoder
  dispatch (`0xF56EC`), the recording frame-pool link and which B3 branch runs;
  find the SPS level/crop producer; then create `PLAY6B`-relative patch ids
  (orig from `PLAY6B-main-program.bin`) and pass `preflash.py`.
- Expected first camera build, if PF-1 is accepted: P1A Set A+B1+B2+B3 on
  PLAY6B (recording only; PF-1 must be added as its own two-part change), then
  + Set C (playback). Everything unproven stays
  tagged `[unknown]` with the traces listed in §3.5 and the risk register §6.3.

# Bigger saved file, part 1: resize and encoder input

Read-only study for the non-squeezed O7 alternative. No firmware image was built or
written, and no SD card, flash, USB, commit or push was used. No existing file was
modified. Temporary sources, change lists and logs are only under
`%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\1\`.

**Evidence tags.** `[code]` means an exact instruction/address/byte or patch-DB
lookup. `[emulator]` means a harness result, with stock control run first.
`[camera]` is only a quoted earlier observation. `[doc claim]` quotes a project
note. `[inference]` is not used as an answer. Computed calls are not treated as
proof of absence, and no emulator result is promoted to camera behaviour.

## Sources and method

- `[code]` Main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`;
  `mem = file_offset + 0x40000`, ROM data big-endian. Decoded stock image
  `...\decoded-d3200\b830104a.bin` (13,107,198 B, MD5
  `55b8abee663ea747d254bff270ee95b1`) and PLAY6B base (13,107,200 B, MD5
  `89a20ba54b7c09633a3052df96dcaa0b`).
- `[code]` Both supplied resident sources, `local/decoded/resident.bin` and
  `evidence/usb/20261226-213205-000E0000-20000.bin`, are 131,072 B, byte-identical,
  MD5 `90cb9d799dea84670fadee1299a4812a`. The base is mem `0xE0000`.
- `[code]` Read the requested `WIDER-STUDY.md`, wider-study files 0/1/2/3/5,
  `WIDER-VIDEO.md`, `KNOWLEDGE-MAP.md`, `PARKED-OPTIONS.md`,
  `RECORDING-FLOW.md`, `ENCODER-PROGRAM.md`, `VIDEO-PIPELINE.md`, and
  `RESIDENT-CODE.md`. Older claims below were rechecked against the instructions.
- `[code]` All site-bank original bytes below were compared in stock and PLAY6B and
  are identical in those two images. Patch DB query: zero sites in file
  `0x31C700-0x31C710`, `0x4A900-0x4AE00`, `0x6D330-0x6D340`, and
  `0x162300-0x162A00`; none of the listed pitch-argument sites has an existing id.
  A real build therefore needs new patch ids. The DB was not edited.
- `[emulator]` `WideVariants` stock control ran before every variant. It executes
  `0x52BD2`, `0x52EB8`, `0x2413A8`, and `0x1A2258`, with paths 2--7 and recording
  sizes 0--2 seeded. The existing 18 skip stubs and three `INT #0x40` skips remain.
  There is no kernel, DMA, sensor, resize, codec, MOV or playback model.
- `[emulator]` `EncoderResidentProof` was independently rerun with stock first. It
  uses synthetic `object+0x98=2`, synthetic `[0xF56F0]=0x000AD332`, synthetic
  `[0xC74A0]=1`, and a skip at resident `0xF50B0`. These seeds are not camera facts.
- `[emulator]` Temporary `ResizeTrace.java` dumped actual jobs, ratio state and
  registers. Its final address checks used one builder pass only; calling
  `0x1A27F8` a second time changes the source address again and was not used for
  the final address values.
- `[emulator]` Principal logs: `stock-control.txt`, `play6b-control.txt`,
  `out-1984x1080.txt`, `out-1984x1116.txt`,
  `out-1984x1080-bothflags0.txt`, `out-1984x1116-bothflags0.txt`,
  `play6b-1984x1116-bothflags0.txt`, `stock-bothflags0.txt`,
  `firstpass-1984x1080.txt`, `firstpass-1984x1080-bothflags0.txt`,
  `firstpass-1984x1116.txt`, `firstpass-1984x1116-bothflags0.txt`, and
  `encoder-*.txt`. Successful runs report `exceptions=0`, `tick-limit=0`.

---

## (a) Complete output-size chain

### A1. Picture tables to picture object

`[code]` `0x52BDA` loads `0x35ECE8`; `0x52BF0` subtracts 2 from the video path and
its computed jump adds `0x24` per path. `0x52EC8` loads `0x35D738`; the second
computed switch advances it by `0x14` per path. Thus paths 2 and 5 select entries
`0x35D738`/`0x35D774` and `0x35ECE8`/`0x35ED54`.

`[code]` Exact stock values:

| entry | width / engine rows | picture W/H | colour offset | file offsets |
|---|---|---|---|---|
| path 2 | `0x35ECEC=07C0` (1984), `0x35ECEE=0460` (1120) | `0x35D748=07C0`, `0x35D74A=045C` (1116) | `0x35D73C/40 = 0x21E800` | mem minus `0x40000` |
| path 5 | `0x35ED58=07C0`, `0x35ED5A=0460` | `0x35D784=07C0`, `0x35D786=045C` | `0x35D778/7C = 0x21E800` | mem minus `0x40000` |

`[code]` The picture-object writes at `0x52F9C-0x53010` include:

```text
52F9E LDUH @(0x10,R10),R0 ; width
52FA2 ADD 0x3F,R0
52FA6 LDI:8 #0xC0,R1 ; sign-extended -64
52FAA AND R1,R0
52FAE STH R0,@(0x28,R8)  ; pitch = (width+63)&~63
52FE2 STH width,@(0x2C,R8)
52FEC STH height,@(0x2E,R8)
52FC4 LD @R10,R0 -> object+0x1C
52FCC LD @(4,R10),R0 -> object+0x20 ; colour offset 0x21E800
```

`[code]` This proves 64-pixel line rounding, not a new output-width restriction.
All of 1984, 2240, 2432 and 2560 are multiples of 64. Picture height and engine
rows are separate fields; the stock picture is 1116 rows while the engine row
count is 1120.

### A2. `0x2413A8` builds brightness and colour jobs

`[code]` Important instructions:

```text
2413C6--2413CC  load object+0x28 -> R9/source pitch and local pitch
2413CE--2413DA  object+0x18 + object+0x1C -> local source-base value
2413DC--2413EA  object+0x18 + object+0x20 -> local colour-base value
2413EC          R0 = [0x9D305098]              ; recording size index
2413F0          R12 = 0x35C700
2413F6          R0 <<= 2                       ; four bytes per output entry
2413FC--241406  copy four bytes of output W/H into the local job
241408--241414  R11 = output width; save sign-extended output pitch
24151C          CALL 0x1A27F8 with brightness and colour job pointers
241544          CALL 0x1ACB48 to submit the job wrapper
```

`[code]` Size index 0 selects `0x35C700` = `0780 0438` = 1920x1080;
index 1 selects `0500 02D0`; index 2 selects `0280 01A8`. The 720p entry is
therefore independent of the 1080p entry.

`[emulator]` Stock path 2/5 jobs are:

```text
brightness: pitch 1984, 1984x1116 at 8D000001 -> pitch 1920, 1920x1080 at 8E000000
colour:     pitch 1984,  992x558  at 8D21E801 -> pitch 1920,  960x540 at 8E1FE000
```

`[code]` The actual stock job words have operation types 6 (brightness) and 7
(colour), `job+0x20=0`, and `job+0x40=1`. The ratio fields are:

| plane | `+44` phase X | `+46` phase Y | `+48` ratio X | `+4A` ratio Y |
|---|---:|---:|---:|---:|
| brightness | `0x0084` | `0x00A4` | `0x0108` | `0x0108` |
| colour | `0x0004` | `0x0094` | `0x0108` | `0x0108` |

### A3. `0x1A27F8` computes the ratios

`[code]` `0x1A2836-0x1A2846` divides `source_width<<8` by output width;
`0x1A2848-0x1A285A` does the same for height. It stores the integer ratios at
job `+48/+4A`, residuals at `+44/+46`, and writes 1 at job `+40` at two distinct
sites, `0x1A294A` and `0x1A298E`.

`[code]` The correction loop at `0x1A2892` decrements a ratio while the signed
residual tests at `0x1A28AE-0x1A28B8` or `0x1A28D8-0x1A28E2` are negative.
`0x1A237E` belongs to the later hardware-writer calculation for other job types;
it does not control the recording jobs 6/7 when `job+0x40=1`.

`[emulator]` Exact 1984x1080 ratio trace:

```text
initial X quotient = 0x100, big X residual = 0xFFFFFF80, small X residual = 0
0x1A2892 executes: quotient 0x100 -> 0xFF
final brightness +44/+46/+48/+4A = 0060/00A4/00FF/0108
```

`[emulator]` Consequently, output-table-only results are **not unity**:

| output table value | brightness ratio X/Y | colour ratio X/Y | saved job size |
|---|---|---|---|
| stock `0780 0438` | 264/264 | 264/264 | 1920x1080, colour 960x540 |
| `07C0 0438` | **255/264** | **255/264** | 1984x1080, colour 992x540 |
| `07C0 045C` | **255/255** | **255/255** | 1984x1116, colour 992x558 |

`[emulator]` All three runs used the unchanged picture object 1984x1116 and ended
at 3,333,120 B in the 4,128,768-B picture slot. No exception or tick limit occurred.

### A4. `0x1A2258` writes hardware registers

`[code]` `0x1A20B4` maps selector 1 to `0x400F0000`, selector 2 to `0x401F0000`
(selector 0/default maps to `0x40020000`). The writer loads output W/H from job
`+12/+14` to base `+18/+1A`, source/destination pitches from job `+4/+10` to
base `+20/+22`, and addresses to base `+30/+40`.

`[code]` The recording-relevant branch is exact:

```text
1A22E2  LD @(0x40,R10),R0
1A22E8  BEQ 0x1A2312             ; job+0x40==0: recompute ratios
1A22EA--1A2308                   ; job+0x40!=0:
        job+44 -> base+10, job+46 -> base+12
        job+48 -> base+14, job+4A -> base+16
1A230E  JMP 0x1A24E0             ; skip the writer's ratio recompute
```

`[emulator]` Stock base-relative register values include `+10=0084`, `+12=00A4`,
`+14=0108`, `+16=0108`, `+18=0780`, `+1A=0438`, `+20=07C0`, `+22=0780`.
Output 1984x1116 table-only gives brightness `0060/00AE/00FF/00FF`, output
`07C0/045C`, both pitches `07C0`, source `0x8D000043`; colour gives
`00F0/0017/00FF/00FF`, output `03E0/022E`, source `0x8D21E841`.

`[unknown]` The unit and hardware acceptance of the source-address low bits and
the acceptance of output height 1116 are not established. Settle with a runtime
`0x400F0000`/`0x401F0000` plus DMA-address trace and measured saved columns. The
emulator's area check does not model source-address units or real hardware.

---

## (b) No-resize analysis and exact Step 1 candidates

### B1. There is a recompute path that yields unity, but no memory-copy bypass

`[code]` Setting both builder stores from `LDI:8 #1,R0` to `LDI:8 #0,R0` makes
both recording jobs take `0x1A2312`, the hardware writer's own ratio calculation.
No branch opcode is edited; these are Class B instruction immediates that select
an existing branch indirectly.

`[emulator]` Results on stock and PLAY6B, paths 2 and 5:

| variant | brightness ratio X/Y | colour ratio X/Y | source-area read | phase |
|---|---|---|---|---|
| 1984x1080 + both recompute edits | **256/264** | **256/264** | 1984x1113 / 992x556 | writer-computed |
| 1984x1116 + both recompute edits | **256/256** | **256/256** | full 1984x1116 / 992x558 | zero X/Y phase |

`[emulator]` The single-pass 1984x1116 unity registers are brightness
`+10/+12=0`, `+14/+16=0100`, output `07C0/045C`, pitches `07C0`, source
`0x8D000042`; colour has zero phase, `0100/0100`, output `03E0/022E`, source
`0x8D21E841`. PLAY6B gives the same ratios and full source-area reads, with no
exception or tick limit.

`[emulator]` Exact base-relative fields for both Step 1 sizes follow. Destinations
are `0x8E000000` (brightness) and `0x8E1FE000` (colour) throughout. Ratios are
shown as `+14/+16`, and pitches as `+20/+22`:

| variant / plane | `+10` phase X | `+12` phase Y | ratios | output `+18/+1A` | pitches | source |
|---|---:|---:|---|---|---|---|
| table-only 1080, Y | `0060` | `00A4` | `00FF/0108` | `07C0/0438` | `07C0/07C0` | `8D000003` |
| table-only 1080, C | `00F0` | `0094` | `00FF/0108` | `03E0/021C` | `07C0/07C0` | `8D21E801` |
| recompute 1080, Y | `0000` | `0024` | `0100/0108` | `07C0/0438` | `07C0/07C0` | `8D000042` |
| recompute 1080, C | `0000` | `0094` | `0100/0108` | `03E0/021C` | `07C0/07C0` | `8D21E801` |
| table-only 1116, Y | `0060` | `00AE` | `00FF/00FF` | `07C0/045C` | `07C0/07C0` | `8D000043` |
| table-only 1116, C | `00F0` | `0017` | `00FF/00FF` | `03E0/022E` | `07C0/07C0` | `8D21E841` |
| recompute 1116, Y | `0000` | `0000` | `0100/0100` | `07C0/045C` | `07C0/07C0` | `8D000042` |
| recompute 1116, C | `0000` | `0000` | `0100/0100` | `03E0/022E` | `07C0/07C0` | `8D21E841` |

`[emulator]` **Collateral scope:** on otherwise stock input, the two recompute
edits change eight 720p lines: paths 3/6 vertical 237->238 and paths 4/7 vertical
469->470, for brightness and colour. They are not 1080p-local edits. The output
height change to 1116 also applies to every path that uses recording size 0.

`[code]` `0x1A2B68` is a separate fixed-unity writer: it writes `0x100` to both
ratio registers and zero (or `0x100` when `job+0x1C==0`) to the phase registers.
It still programs resize hardware. Its job ABI differs from recording jobs 6/7:
for example it takes output W/H from `+4/+6`, line lengths from `+0/+2`, and
addresses from `+8/+0C`. Recording jobs have operation type and different data in
those positions. It is not a drop-in patch site.

**Answer on bypass:** `[code]` The recording task calls `0x2413A8` and submits
`0x1ACB48`; the recording writer uses precomputed ratios or recomputes them, and
the separate fixed-unity writer also programs hardware. No same-size memory-copy
or direct-picture-to-encoder branch was found in this chain. Computed calls do not
prove global absence. Whether the hardware internally treats `0x100` as a bypass
is `[unknown]` and needs the resize register manual or a hardware/DMA trace.

### B2. Smallest proven core bytes (not a complete saved-file build)

`[code]` + `[emulator]` The smallest value-only core found is:

| goal | exact core changes | changed bytes |
|---|---|---:|
| 1984x1080, horizontal unity only | `0x35C700: 0780->07C0`; `0x1A294A` and `0x1A298E: C010->C000`; `0xAD334: 0780->07C0`; output/encoder heights stay `0438/0440` | **4** |
| 1984x1116, full-frame unity registers | `0x35C700: 0780->07C0`, `0x35C702: 0438->045C`; both recompute edits; `0xAD334: 0780->07C0`; `0xAD33A: 0440->0460` | **6** |

`[code]` `1984x1080` cannot be a full no-resize result from a 1984x1116 picture:
vertical ratio remains `264/256`. Only `1984x1116` has both axes at `256/256` in
this study. The 1080 alternative is useful only as the smaller wider-file
experiment with the stock vertical reduction.

`[unknown]` These 4/6 bytes are the proven **resize + encoder-configuration core**,
not a complete MOV recipe. Pitch/buffer consumers, MOV visible dimensions, H.264
level, pool headroom and hardware acceptance remain open below. In particular,
the recompute edits have the measured 720p collateral and cannot be called
1080p-specific.

`[emulator]` A rejected experiment changed `0x1A237E: 9B040100->9B040000`; it
left all 36 stock hardware-output lines unchanged and did not make either 1984
candidate unity. Recording jobs are types 6/7, not the type-2 path on which that
threshold acts.

---

## (c) Encoder input analysis

### C1. Main, resident and RAM addresses; the jump table is unresolved

`[code]` `0xAD2C8-0xADA00` and structures at `0xC745C/0xC74A4` are in the
main-program address range. `0xF56DC`, `0xF56EC` and `0xF50B0` are resident-area
references. The jumps to `0x82A84548`, `0x82A848C0`, `0x82A84938` (and
`0x82A846B4`) are explicit RAM targets, not main-program or resident-dump code.
No resident-area change is proposed.

`[code]` Contrary to the supplied "new fact", the actual bytes do not resolve the
mode table:

```text
resident offset 0x156DC, mem 0xF56DC: 16 x FF
resident offset 0x156EC, mem 0xF56EC: all 13 words = FFFFFFFF
main file 0xB56DC/0xB56EC: same FF bytes
```

`[code]` Both resident dumps have identical length and MD5. No big-endian word
`000AD324`, `000AD332`, or any other case-body address occurs anywhere in either
resident dump or the main image. `0xF50B0` is also 16 bytes of `FF`.

`[emulator]` With `[0xC74A0]=1` but no synthetic jump word, the driver reaches
`0xAD322` with `R12=FFFFFFFF` and stops at `PC=FFFFFFFF`. With synthetic
`[0xF56F0]=0x000AD332`, it reaches `0xAD332` and completes to `0x82A848C0`.

`[code]` The selector calculation itself is proven: `object+0x98` minus 1 is the
index, values 1--13 are accepted, and `0xAD322` jumps through
`[0xF56EC+4*index]`. Therefore object value 2 selects **index 1**. The body at
`0xAD332` writes 1920x1088. What is **not** proven is that the camera's index-1
word is `0xAD332`, or that live 1080p24 supplies object value 2.

`[code]` A related mode link exists at `0xAC3A6-0xAC3BC`: the code reads config
`0x82001B88` through resident helper `0xE58C4` and stores the result at
`object+0x98`. `0x89F9E` writes codec config `+0x1B88` from a shifted field at
`0x8A098-0x8A0A4`. This still does not supply the runtime 1080p24 value.

`[unknown]` Settle the dispatch with a runtime read of `0xF56DC-0xF571F`,
`0x82001B88`, and the driver object immediately before `0xAD322`, plus a trace of
the writer that initializes those resident words. A RAM map/disassembly is needed
for the `0x82A8...` continuations. No USB read was performed.

### C2. What every case body writes

`[code]` These are code bodies in address order; assigning them to real resident
jump-table entries is `[unknown]` until C1 is settled.

| body | width | height / condition |
|---|---:|---|
| `0xAD324` | 1440 (`0x05A0`) | 1088 (`0x0440`) |
| `0xAD332` | **1920 (`0x0780`)** | **1088 (`0x0440`)** |
| `0xAD340` | 1920 | 512 (`0x0200`) |
| `0xAD34E` | 1920 | 576 (`0x0240`) |
| `0xAD35C` | **1280 (`0x0500`)** | **720 (`0x02D0`)** |
| `0xAD36A` | 720 (`0x02D0`) | 480 if `object+0x9C==1`, else 576 |
| `0xAD386` | 704 (`0x02C0`) | 480 if `object+0x9C==1`, else 576 |
| `0xAD3A2` | 352 (`0x0160`) | 480 if `object+0x9C==1`, else 576 |
| `0xAD3BE` | 352 | 288 (`0x0120`) |
| `0xAD3CC` | 320 (`0x0140`) | 224 (`0x00E0`) |
| `0xAD3D8` | 640 (`0x0280`) | 432 (`0x01B0`) |
| `0xAD3E6` | 352 | 256 (`0x0100`) |
| `0xAD3F4` (out-of-range default) | 1440 | 1088 |

`[code]` The 1080p and 720p immediates are distinct: 1080p uses `0xAD334/0xAD33A`;
720p uses `0xAD35E/0xAD364`. Editing the 1080p pair does not edit the 720p pair.

### C3. Dimensions are hardcoded, not read from resize output

`[code]` `0xAD332` writes the immediate width at `0xAD334` to `[0xC745C]` and the
immediate height at `0xAD33A` to `[0xC745E]`. There is no load of `0x35C700` in
this driver.

`[emulator]` Output-only 1984x1080 leaves the encoder structure at stock
`W=0780`, `H=0440`, `+4=78`, `+5/+6=44`, `+8=0110`, layout `04/1E/02`.
Changing only the output table therefore does not configure the encoder.

`[code]` The common code derives:

```text
0xAD400        store height at C745E
0xAD4E2-0xAD4E8 width >>4  -> byte C7460
0xAD4EA-0xAD4F2 height>>4  -> byte C7461
0xAD4F4-0xAD4FC height>>4  -> byte C7462
0xAD4FE-0xAD506 height>>2  -> halfword C7464
0xAD536-0xAD560 layout class: <=0x20/0x40/0x60 blocks -> 1/2/3, else 4
0xAD562-0xAD56C (widthBlocks+3)>>2
0xAD56E-0xAD578 widthBlocks<=0x40 ? 1 : 2
```

`[code]` These layout tests saturate at 4 and 2; they are not rejection branches.
There is no macroblock-alignment validator in this driver. The shifts truncate a
non-multiple-of-16 immediate.

`[emulator]` Exact candidate structures:

| candidate | C745C W/H | C7460 W blocks | C7461/2 H blocks | C7464 H>>2 | layout |
|---|---|---:|---:|---:|---|
| stock 1920x1088 | `0780/0440` | `78` (120) | `44/44` (68) | `0110` | `04/1E/02` |
| **1984x1088** | `07C0/0440` | `7C` (124) | `44/44` | `0110` | `04/1F/02` |
| **1984x1120** | `07C0/0460` | `7C` | `46/46` (70) | `0118` (280) | `04/1F/02` |
| literal 1984x1116 | `07C0/045C` | `7C` | `45/45` (69) | `0117` (279) | `04/1F/02` |

`[code]` Thus 1984x1080 uses coded height 1088 exactly as stock does. For a full
1984x1116 result, the candidate coded height is 1120, not literal 1116. Literal
1116 produces a 69-block field and does not prove full-height encoding.
`[unknown]` The visible-height crop for 1116 and its MOV/SPS site must still be
found; hardware acceptance of any candidate is unproven.

### C4. Which pixels reach the encoder

`[code]` `0xC745C` is a configuration structure, not a pixel-buffer pointer. The
high-level `encode_cc` path builds a per-frame record and calls
`0x6A418 -> 0x897A2 -> 0x8911C`. The record stores the slot index and metadata,
not a direct pointer to the picture object.

`[code]` The resize builder consumes the picture object and writes separate
brightness/colour destination addresses. Connecting those destination buffers to
the codec's nine-slot input requires the slot-pool linkage, not another encoder
immediate.

`[unknown]` Exact proof that a particular resized destination slot is the encoder
input slot is incomplete. Settle by tracing the destination arguments at
`0x2412A2-0x2412A8` through the recording event/queue into `0x6518E` and the
`0x897A2` slot record, then read the corresponding codec input descriptor. The
`0x82A8...` continuation and undecoded codec program are also required to prove
how the dimensions are consumed. This report does not claim that the encoder eats
the original 1984x1116 picture directly.

### C5. Macroblock and stream-level bounds

`[code]` Arithmetic from the driver's 16x16 fields:

| width | coded height 1088 | coded height 1120 | layout second value `(blocks+3)>>2` |
|---:|---:|---:|---:|
| 1920 | 120x68 = **8160** | 120x70 = 8400 | 30 (`0x1E`) |
| 1984 | 124x68 = **8432** | 124x70 = **8680** | 31 (`0x1F`) |
| 2240 | 140x68 = **9520** | 140x70 = **9800** | 35 (`0x23`) |
| 2432 | 152x68 = **10336** | 152x70 = **10640** | 38 (`0x26`) |
| 2560 | 160x68 = **10880** | 160x70 = **11200** | 40 (`0x28`) |

`[doc claim]` `WIDER-VIDEO.md` gives a level-4.0 budget of 8192 macroblocks and
notes that the stock stream is High level 4.0. Even 1984x1088 exceeds that budget
by 240 macroblocks; all Step 2 sizes exceed it too.

`[unknown]` The stream-level byte's origin, the correct replacement level, decoder
acceptance, and in-camera playback are unsettled. Trace SPS construction and parse
`level_idc`, dimensions and cropping from an actual recorded file. Do not treat
the one-byte `width/16` capacity as proof of encoder or player acceptance.

---

## (d) What changes for Step 2 (2240 / 2432 / 2560)

### D1. Exact width/height and buffer values

`[code]` The same site pattern accepts these big-endian values. `Y=W*codedH` and
`NV12=Y*3/2`; these are codec/raster sizes, not the earlier 1984x1120 picture-slot
accounting.

| variant | output W | output H | encoder coded H | Y bytes | NV12 bytes | 9x NV12 arithmetic |
|---|---:|---:|---:|---:|---:|---:|
| Step 1 1984x1080 | `07C0` | `0438` | `0440` (1088) | `0020F000` | `00316800` | `01BCA800` |
| Step 1 1984x1116 | `07C0` | `045C` | `0460` (1120) | `0021E800` | `0032DC00` | `01C9BC00` |
| Step 2 2240x1116 | `08C0` | `045C` | `0460` | `00264800` | `00396C00` | `0204CC00` |
| Step 2 2432x1116 | `0980` | `045C` | `0460` | `00299000` | `003E5800` | `02311800` |
| Step 2 2560x1116 | `0A00` | `045C` | `0460` | `002BC000` | `0041A000` | `024EA000` |

`[doc claim]` The stock codec pool has nine 1920x1088x1.5 slots; stock code values
are `Y=0x1FE000`, `NV12=0x2FD000`, and nine times NV12 is `0x1AE5000`.
`[code]` Those stock per-slot values are smaller than every candidate above.

`[emulator]` The existing picture-slot arithmetic differs: 2240x1120 uses
`0x396C00` and leaves 365,568 B in the `0x3F0000` picture slot; 2432 uses
`0x3E5800` and leaves 43,008 B; 2560 uses `0x41A000`, exceeding that slot by
172,032 B. Setting the synthetic slot immediate to `0x420000` leaves 24,576 B.
This does not prove the real pool can grow.

### D2. Pitch and line lengths

`[code]` Step 1 needs no pitch-mask widening: 1984=`0x7C0` fits `0x7FF`.
If the selected codec pitch argument represents the input pitch, it must still
change from 1920 to 1984. Step 2 widths 2240=`0x8C0`, 2432=`0x0980`, and
2560=`0x0A00` exceed 11 bits but fit 12 bits, so the selected setter/getter masks
must become `0xFFF`, with the clear mask becoming `0xFFFFF000`.

`[code]` Resize line-length registers are plain halfwords written from the job,
so 2240/2432/2560 do not hit the codec's 11-bit software mask there. The picture
line is rounded to 64 by `0x52F9E-0x52FAE`; all three widths satisfy it.

`[code]` The other four masked codec pairs are not width candidates on current
evidence. `0x8AA30/0x8AD2A` callers pass `0x4800/0x1800/0x1000`;
`0x8A9DC/0x8ACD6` callers pass `0x200/0x140/0xC0`, not 1920/1280/640. Do not
widen those four pairs merely because they share the same mask pattern.

`[code]` Encode and decode both call `0x69ED2 -> 0x87CBA`: encode supplies first
argument 0 at `0x64D1A`, decode supplies 1 at `0x6FE04`. At `0x87E88`, the nonzero
path jumps to `0x88734`, bypassing the earlier size blocks. This is static
recording-side evidence, not a full runtime bank proof.

`[code]` Full-size 1080p groups and their conditions are:

| bank/group | conditions | NV12 / Y / pitch sites |
|---|---|---|
| main `0x500141xx` | `R10==0`, `R8==0` at `0x88300/0x8831C` | `0x88320`, `0x8832E`, `0x8833C` |
| main duplicate | `R10==0`, `R8==0` at `0x888FA/0x88916` | `0x8891A`, `0x88928`, `0x88936` |
| mirror `0x500149xx` | `R10==1`, `R8==0` at `0x88652/0x88676` | `0x8867A`, `0x88688`, `0x88696` |
| mirror duplicate | `R11==1`, `R10==1`, `R8==0` at `0x88C08/0x88C28` | `0x88C2C`, `0x88C3A`, `0x88C48` |

`[unknown]` Which group executes for 1080p24 recording, whether the secondary
pitch buffers also need changing, and whether the hardware field accepts >=2048.
Settle with a consumer/call-graph census plus a runtime register trace of all six
`0x50014104/08/0C` and `0x50014904/08/0C` values during recording. Getter
`0x8A990` has no static caller; a computed getter call is not excluded.

### D3. Remaining Step 2 requirements

- `[code]` `0x6D6D4` and `0x6D794` carry independent mode-0 buffer, stride, width
  and height immediates. `[code]` Their only static callers found are
  `0x7263C`, `0x726C8`, and `0x72704`, in the decode area; recording reachability
  is `[unknown]`, with computed calls not excluded. Treat the raster sites below
  as conditional, not automatically required.
- `[code]` For 2560x1116, the picture-slot instruction at `0x13A3B8` is a Class B
  candidate `9F80003F0000 -> 9F8000420000`. `[emulator]` This makes the synthetic
  slot arithmetic fit; `[unknown]` its effect on all picture objects and pools.
- `[unknown]` Codec frame-pool bases/capacities and MOV visible width/height,
  visible-height crop, H.264 level and in-camera playback require separate traces.
  The larger per-slot sizes above cannot be assumed to have free memory.
- `[camera]` Only the already quoted PLAY6B 1920x1080 64-Mbps, six-frame-group
  behaviour is known to work. No wider saved file is camera-proven here.

---

## (e) Exact site bank

**Notation.** `[code]` `W`, `Y`, and `NV` take exact values from D1. `H1116=045C`
is the output-table height; `HC1120=0460` is the encoder coded height. Class A is
ROM table data; Class B is an instruction immediate. No branch opcode is changed
by any listed candidate. "Conditional" means the byte is proven but its runtime
necessity/selection is not.

### E1. Core output, recompute and encoder sites

| mem | file | stock -> candidate bytes | class | what it does / proof |
|---|---|---|---|---|
| `0x35C700` | `0x31C700` | `0780 -> W` (Step 1 `07C0`; only file `0x31C701` changes) | A | resize output width; `[emulator]` table-only 255, recompute 256 |
| `0x35C702` | `0x31C702` | `0438 -> 045C` only for full 1116 | A | resize output height; code/register path proven, hardware `[unknown]` |
| `0x1A294A` | `0x16294A` | `C010 -> C000` | B | brightness job `+40=0`, selects recompute at `0x1A2312`; `[emulator]` unity, 720p collateral |
| `0x1A298E` | `0x16298E` | `C010 -> C000` | B | colour job `+40=0`; required as well as the brightness edit |
| `0xAD334` | `0x06D334` | `0780 -> W` (`9B00 0780 -> 9B00 W`) | B | hardcoded encoder width; `[emulator]` derived fields verified |
| `0xAD33A` | `0x06D33A` | `0440 -> 0460` only for full 1116 (`9B00 0440 -> 9B00 0460`) | B | coded height 1120; visible 1116 crop remains `[unknown]` |
| `0x1A237E` | `0x16237E` | `9B040100 -> 9B040000` | B | **Rejected:** no stock effect and no unity effect for recording jobs 6/7 |

### E2. Full-size codec pitch arguments (selected group still conditional)

| mem | file | stock -> Step 1 / Step 2 | class | role |
|---|---|---|---|---|
| `0x8833C` | `0x04833C` | `9B04 0780 -> 9B04 W` | B | main full-size group pitch |
| `0x88936` | `0x048936` | same | B | main duplicate pitch |
| `0x88696` | `0x048696` | same | B | mirror full-size group pitch |
| `0x88C48` | `0x048C48` | same | B | mirror duplicate pitch |

`[code]` Additional 1920 pitch arguments whose secondary-buffer roles are
`[unknown]` are below. Do not edit them blindly; settle their consumers first.

| mem | file | stock bytes | class | status |
|---|---|---|---|---|
| `0x8843E` | `0x04843E` | `9B04 0780` | B | secondary main pitch candidate |
| `0x88596` | `0x048596` | same | B | secondary main pitch candidate |
| `0x88A0C` | `0x048A0C` | same | B | secondary main pitch candidate |
| `0x88B64` | `0x048B64` | same | B | secondary main pitch candidate |
| `0x88460` | `0x048460` | same | B | secondary mirror pitch candidate |
| `0x88574` | `0x048574` | same | B | secondary mirror pitch candidate |
| `0x88A2E` | `0x048A2E` | same | B | secondary mirror pitch candidate |
| `0x88B42` | `0x048B42` | same | B | secondary mirror pitch candidate |

### E3. Conditional raster sites

`[code]` Candidate `W/Y` values come from D1. For 1984x1080 use `Y=0020F000`;
for full 1116 use `Y=0021E800`. Heights `0x6D6FA/0x6D7BA` stay `0438` for 1080
and become `045C` for 1116. Recording reachability is `[unknown]`.

| mem | file | stock -> candidate | class | role |
|---|---|---|---|---|
| `0x6D6EC` | `0x02D6EC` | `9F80 001FE000 -> 9F80 Y` | B | raster 0 buffer size |
| `0x6D6F2` | `0x02D6F2` | `9B0A 0780 -> 9B0A W` | B | raster 0 stride |
| `0x6D6F6` | `0x02D6F6` | `9B09 0780 -> 9B09 W` | B | raster 0 width |
| `0x6D6FA` | `0x02D6FA` | `9B08 0438 -> 9B08 045C` for 1116 | B | raster 0 visible height |
| `0x6D7AC` | `0x02D7AC` | `9F80 001FE000 -> 9F80 Y` | B | twin buffer size |
| `0x6D7B2` | `0x02D7B2` | `9B0B 0780 -> 9B0B W` | B | twin stride |
| `0x6D7B6` | `0x02D7B6` | `9B0A 0780 -> 9B0A W` | B | twin width |
| `0x6D7BA` | `0x02D7BA` | `9B09 0438 -> 9B09 045C` for 1116 | B | twin visible height |

### E4. Conditional full-size codec work-area values

`[code]` Use the exact `Y/NV` values from D1. These sites configure the full-size
`0x50014104/08` or `0x50014904/08` values through `0x8A94C/0x8A960` or
`0x8AC46/0x8AC5A`; runtime group selection is `[unknown]`.

| mem | file | stock -> candidate | class | register via setter |
|---|---|---|---|---|
| `0x88320` | `0x048320` | `9F84 002FD000 -> 9F84 NV` | B | main `0x50014108` NV12 size |
| `0x8832E` | `0x04832E` | `9F84 001FE000 -> 9F84 Y` | B | main `0x50014104` Y size |
| `0x8891A` | `0x04891A` | `9F84 002FD000 -> 9F84 NV` | B | main duplicate NV12 |
| `0x88928` | `0x048928` | `9F84 001FE000 -> 9F84 Y` | B | main duplicate Y |
| `0x8867A` | `0x04867A` | `9F84 002FD000 -> 9F84 NV` | B | mirror `0x50014908` NV12 |
| `0x88688` | `0x048688` | `9F84 001FE000 -> 9F84 Y` | B | mirror `0x50014904` Y |
| `0x88C2C` | `0x048C2C` | `9F84 002FD000 -> 9F84 NV` | B | mirror duplicate NV12 |
| `0x88C3A` | `0x048C3A` | `9F84 001FE000 -> 9F84 Y` | B | mirror duplicate Y |

### E5. Step 2 mask widening (only the selected `...410C/...490C` pair is needed)

`[code]` These are needed for widths >=2048, not for 1984. All are Class B.
Hardware acceptance of the widened field is `[unknown]`.

| mem | file | stock -> candidate | role |
|---|---|---|---|
| `0x8A97C` | `0x04A97C` | `9F82 FFFFF800 -> 9F82 FFFFF000` | main setter clear mask; actual changed byte `0x8A980: F8->F0` |
| `0x8A984` | `0x04A984` | `9B02 07FF -> 9B02 0FFF` | main setter argument mask |
| `0x8A998` | `0x04A998` | `9B00 07FF -> 9B00 0FFF` | main getter mask |
| `0x8AC76` | `0x04AC76` | `9F82 FFFFF800 -> 9F82 FFFFF000` | mirror setter clear mask; actual changed byte `0x8AC7A: F8->F0` |
| `0x8AC7E` | `0x04AC7E` | `9B02 07FF -> 9B02 0FFF` | mirror setter argument mask |
| `0x8AC92` | `0x04AC92` | `9B00 07FF -> 9B00 0FFF` | mirror getter mask |

`[code]` No widening candidate is assigned to `0x8A9DC`, `0x8AA30`, `0x8ACD6`
or `0x8AD2A`: their observed arguments are not video widths.

### E6. Step 2 picture-slot value for 2560 only

| mem | file | stock -> candidate | class | proof |
|---|---|---|---|---|
| `0x13A3B8` | `0x0FA3B8` | `9F80 003F0000 -> 9F80 00420000` | B | `[emulator]` 2560x1120 fits synthetic slot; real all-object memory safety `[unknown]` |

`[code]` No candidate is in boot `0x40000-0x40DFF`, hook `0xD5C00-0xD5C2B`,
vector `0xDFFFC`, or resident `0xE0000-0x100000`. No resident bytes are proposed.

---

## (f) `[unknown]` list by address and settling trace

| address(es) | unresolved point | exact trace that would settle it |
|---|---|---|
| `0xF56DC`, `0xF56EC-0xF571F`, `0xF50B0` | real dispatch/source words; both dumps are `FF` | runtime read immediately before `0xAD322`, plus initialization-writer trace; RAM map for `0x82A84548/48C0/4938` |
| `0x82001B88`, encoder object `+0x98`, `0xAC3A6` | whether 1080p24 really selects index 1 / `0xAD332` | read the config and object on recording entry and correlate with the resolved table |
| `0x2412A2-0x2412A8`, `0x6518E`, `0x897A2` | whether a particular resize destination slot is the encoder input | follow both destination pointers through the recording queue to the codec slot descriptor and input DMA address |
| `0x1A27F8`, `0x1A2258`, `0x400F0000`, `0x401F0000` | hardware meaning/acceptance of unity and source-address low bits; output 1116 validity | resize manual or runtime register+DMA trace, then measured real saved-pixel columns and rows |
| `0x1A294A`, `0x1A298E` | camera effect and 720p collateral of the recompute selection | single-variable camera build with stock/720p/1080p comparisons; do not infer from the emulator |
| `0xC745C-0xC74A4`, codec program | whether the encoder accepts 1984/1120 and how it uses the fields | decoded codec program or a full configuration+input trace and actual H.264 stream analysis |
| `0x88300-0x88CA6`, `0x50014104/08/0C`, `0x50014904/08/0C` | active recording bank/group, secondary pitch consumers, >=2048 hardware field width | call-graph census plus runtime reads during 1080p24; test selected mask widening only |
| `0x6D6D4`, `0x6D794`, codec frame pools | recording role and memory capacity for larger slots | caller census beyond the decode static callers; allocator map before/after recording |
| MOV writer `0x75618-0x83976`, SPS construction | visible W/H, 1116 crop, level and actual saved dimensions | trace `avc1`/SPS writes; parse a recorded file with `ffprobe` and an SPS parser |
| `0x13A3B8`, all codec pools | real memory safety for 2560 and larger NV12 slots | complete pool map, live view/720p/photo tests, then one-variable camera recording |
| playback checks and decoder | wider-file playback and H.264 level acceptance | off-card decode plus in-camera playback; compare against the quoted PLAY6B 1920x1080 control |

---

## (g) Tagged summary (<=300 words)

`[code]` The chain is picture tables `0x35D738/0x35ECE8` -> object fields
`+28/+2C/+2E` -> `0x2413A8` -> `0x35C700` -> `0x1A27F8` -> `0x1A2258`. Stock jobs
6/7 have `+40=1`, ratios 264/264, and output 1920x1080.

`[emulator]` Table-only 1984x1080 gives 255/264; 1984x1116 gives 255/255. Setting
`0x1A294A` and `0x1A298E` from `C010` to `C000` selects the writer's recompute
branch: 1984x1080 becomes 256/264, and 1984x1116 becomes full 256/256 with zero
phase on paths 2/5, including PLAY6B. The same edits alter eight stock 720p
resize lines, so they are not mode-local. `0x1A2B68` also writes unity but has an
incompatible job ABI and still uses resize hardware. No direct-copy bypass was
proven.

`[code]` Encoder size is a separate hardcoded immediate, not read from
`0x35C700`. For 1984x1080 change only `0xAD334` to `07C0` and retain coded 1088.
For full 1116 also change `0x35C702` to `045C` and `0xAD33A` to `0460` (coded
1120); visible 1116 cropping remains open. Both resident dumps have all-`FF`
`0xF56DC` and all 13 `0xF56EC` words, so the actual 1080p dispatch mapping is
unresolved, not guessed.

`[code]` Step 1 fits the 11-bit pitch mask; Step 2 requires selected mask widening
to 12 bits. Candidate per-slot sizes exceed stock. Even 1984x1088 is 8432
macroblocks, above the project-note level-4.0 budget of 8192.

`[unknown]` Hardware acceptance, exact recording pitch group, encoder input-slot
link, buffer headroom, MOV/crop/SPS sites, and playback remain unsettled. The 4/6
core bytes are not a complete camera-ready build.

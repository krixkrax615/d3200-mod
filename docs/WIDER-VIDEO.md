# Can the camera record wider than 1920? (2026-12-25, disassembly only)

Status: first look. Nothing was changed, emulated or tested on the camera for this.

## Sensor
At 24 fps the 1:1 timing gives 1231 rows per frame, 37 of them blank, so up to about 1190 picture rows. Each row is read at
full width, so a wider picture costs no sensor time. Taller pictures lower the rate: 1440 rows about 20 fps, 2160 about 13.

## Encoder
- Clips are H.264 High, level 4.0, 1920x1080. The stream header (`27 64 00 28 ...`) is not stored in the firmware, so it is
  built at record time.
- The encoder driver around `0xAD2C8` sets width and height as plain values per mode (1920x1088 at `0xAD332`). It
  stores the size in 16-pixel blocks in one byte, so 2560 (160 blocks) fits. No upper width check was found there.
- **Sign of a 2048 limit.** `0xAD536`-`0xAD55E` turns the width into a layout class: up to 512, 1024, 1536 pixels give 1,
  2, 3; anything wider gives 4. `0xAD562`-`0xAD576` does the same in steps of 1024: 1 or 2. Read as units of 512 and 1024
  pixels, both stop at 2048. So the driver seems to be written for at most 2048 pixels. That is inference; the
  hardware's real limit is unknown.
- 2560x1088 is 10880 blocks per frame. Level 4.0 allows 8192. Some players would reject such a file unless the header says
  level 5.0. The block rate at 24 fps (261,120 per second) is 7% above 1080p 30 (244,800).

## Memory
Frame buffers are nine slots of 1920x1088x1.5 bytes (`VIDEO-PIPELINE.md`). 2560 needs a third more: 37.6 MB instead of
28.2 MB. Whether that much is free is unknown.

## Capture
The capture block keeps 2048 columns per row (table `0x30F4A8`). The photo tables keep 6080, so it can go wider. Raw
buffers and the raw conversion (`0x524C4`) would have to follow.

## Options
| Option | Encoder | Result | Judgement |
|---|---|---|---|
| A. True 2560x1080 file | must exceed the apparent 2048 limit | 2560x1080 | unlikely, not ruled out |
| B. Squeezed widescreen: read 2560 columns, scale them to 1920, stretch in editing | unchanged 1920x1080 | 2560x1080 after stretching, with 1920 columns of detail | most realistic |
| C. 2048x1080 file | within the apparent limit | 7% wider | possible, small gain |

> **Correction 2026-12-26:** options A and C: the codec pitch register is masked to 11 bits (`0x8A974`), so 2048 or wider cannot be set (code and partial emulation, `KNOWLEDGE-MAP.md`).

Option B avoids the encoder, the file header and the frame buffers. It needs a wider capture window, wider raw buffers and a
horizontal scale of 2560 to 1920 with the height left alone. The firmware already scales 1984x1116 to 1920x1080
with separate width and height values. Open: where that scale is set, and whether the raw buffers have room.

## Option B traced (2026-12-25, disassembly only)
**It fits on paper, without enlarging any buffer.** A simpler first size is in "First wide size" below. Size: read 2560 columns x 1056 rows, store them as 1920x1080, stretch to 2.42:1
in editing (2560x1080 is 2.37:1). The 1056 rows are enlarged by 2% to 1080.

### Memory
| Buffer | Slot size | Where | Needed | Room |
|---|---|---|---|---|
| Raw frame | 48,785,920 bytes | table `0x287B34`, 8 slots from `0x80000000` (corrected: not `0x3ED000`) | 2576 x 1058 x 1.5 = 4,088,112 | plenty |
| Converted picture | 4,128,768 bytes | `0x13A3B8` (`0x3F0000`) | 2560 x 1056 x 1.5 = 4,055,040 | 1.8% |

The picture slot is the only tight one. With all 1120 engine rows, the widest picture that fits is 2432 columns.
**It can grow.** One picture object owns 5 x `0x139DC0` = 6,427,840 bytes (`0x13A3C8`). After the picture come the preview and a
640x480 work picture, `0x96000` bytes each, so about 1 MB at the end is unused. The slot size is one value, `0x3F0000` at
`0x13A3BA`, and no other copy of it was found. `0x420000` holds 2560x1120 and the object still ends 873,664 bytes early. This is
from the code only. It changes every video and live-view picture object, so it needs its own check on the camera.

### Scaling (corrected 2026-12-25: disassembly plus emulator, `WideProof`)
- In video, one engine pass (`0x52BD2` + `0x52EB8`) turns the raw frame into the full picture and the 640-wide preview.
  Its sizes come from `0x35D738` (picture) and `0x35ECE8` (input size, preview ratios), one entry per video path 2-7.
  Paths 2 and 5 are the 1116-row 1080p entries. 720p (670 rows) and live view (1322 rows) have their own.
- `0x2413A8` builds the recording resize. It takes the source size **from the picture itself**, and the output size from
  `0x35C700` (1920x1080, 1280x720, 640x424). `0x1A27F8` works out the width and height ratios separately, in steps of
  1/256. So the resize follows whatever picture size the first pass writes, and needs no patch.
- Pictures are stored in 64x16 pixel tiles (`0x1A2A34`). The width must be a multiple of 64 and the engine rows a multiple
  of 16. 2560x1056 fits both.
- Two earlier statements here were wrong: `0x524C4` with `0x35D648`/`0x35D800` is not the video pass, and `0x17910C` is not
  the recording resize (its callers are display and playback).

### What would have to change together (all values)
1. Sensor window: 1058 rows instead of 1131 (list 8), and chip 2 line count.
2. Chip 2 width: about 1288 instead of 1006 column pairs. Several registers hold the width.
3. Capture block: 2576 columns, 3864 bytes per row, 529 row pairs (table `0x30F4A8`, mode 4); line length at `0x1DBB84`, which is
   shared with live view.
4. Picture pass: `0x35D738` and `0x35ECE8`, paths 2 and 5, including the colour offset (2560 x 1056 = `0x294000`). Register
   `0x40010006` needs no change: it is a mode word (`0x1804` for video and for 6016-wide photos), not a line length.
5. Tables that convert focus and exposure positions: `0x320188`, `0x314AE4`, 1080p entries.
6. Nothing in the recording resize.

### Main risks and what is known about them
- **Picture engine wider than 2048: WRONG, corrected 2026-12-26, see "The two width limits".** The old reasoning was: photos go through the same registers (`0x51A22`, tables from
  `0x35E018`) at 6016x4000, and the code treats the width fields as 14 bits. Not proven for the video mode of the engine.
- **Speed: looks fine.** 2560 columns in the 33.88 us 1:1 row time is 75.6 pixels per us. Stock 1080p does 1984 in 22.12 us, 89.7.
- **Resize hardware: no width limit found.** The driver (`0x1A2258`) has no width check and writes no source width, only
  line length, start, ratio and output size. Recording uses units `0x400F0000` (brightness) and `0x401F0000` (colour).
  Whether these two units are ever used wider than 2048 in stock firmware is unknown.
- **Preview ratio: fine.** 2560 to 640 needs 1024. The photo code masks this register to 12 bits (up to 4095, `0x556AC`).
- **Sensor chip 2 wider than 2012: likely fine.** Photos take 6036 columns through the same registers. The unused list 5 pairs
  that full width with timing `0xC91`, the same value the working 1:1 build uses. 1230 pairs in 33.88 us is also slower
  than stock video (36 against 45 pairs per us).
- **Capture block wider than 2048: likely fine.** Photos keep 6080 columns through the same registers. The live-view routine
  itself has a 6080-column row length for the unused state 1.
- **Shared row length (perhaps not needed, see "Does the picture engine depend on the capture block?").** `0x1DBB84` sets the incoming row length for live view, 720p and 1080p together. If live view
  objects to a value longer than its real row, live view could fail. It can be tested alone.
- A size mismatch between stages could write past a buffer. Every size must be checked in the emulator first. The worst
  expected case is a frozen camera, as with stage 2a-2.
- Exposure metering and autofocus use the same size tables.

## Emulator trial of the wide sizes (2026-12-25)
`WideProof` with trial tables. Not a build. Sensor and capture settings are not part of this trial.

| Picture | End in the 4,128,768-byte slot | Resize ratio across / down (of 256) | Area read |
|---|---|---|---|
| 1984x1116 (stock) | 3,333,120 | 264 / 264 | 1980x1113 |
| 1792x1116 (narrow test) | 3,225,600 | 238 / 264 | 1785x1113 |
| 2496x1052 | 3,953,664 | 332 / 249 | 2490x1050 |
| 2560x1052 | 4,055,040 | 341 / 249 | 2557x1050 |

The engine makes 4 rows more than the picture keeps (1120 / 1116 stock, 1056 / 1052 here). All three recording sizes and all
six video paths were run for each. No job reads outside its picture, and brightness and colour stay in step.

The video pass sets its raw address and raw line length to 0, unlike the photo pass. That suggests video is converted while it
is being read. The capture block writes the raw frame to memory as well. Inference only.

## First wide size: 2432x1116 (full design emulated 2026-12-25; the "wide A" part built 2026-12-26)
**Only widths change.** All row settings, the timing and the rate stay as in STAGE2E. Stored as 1920x1080, stretched to 2.18:1
(2353x1080) in editing. That shows 23% more width than the current 1:1 build. For 2560 columns see below.

Base: STAGE2E (USB must stay unplugged while it is installed).

| Stage | Where | Stock / STAGE2E | Wide |
|---|---|---|---|
| Chip 2 width (6 words) | `0x296C00` + `0xB368` + 3 x `0x134`, words 1, 4, 6, 31, 33, 38 | `0813EE00 09A183F0 09C3EE00 280011F7 2E840800 08640800` | `0814CE00 09A184D0 09C4CE00 28001267 2E84E800 0864E800` |
| Columns kept | `0x30F4A8` + 4 x `0x5C` + `0x46`, `0x48` | 2048 | 2496 |
| Bytes per row | same row, `0x50`, `0x52`, and second-row offset `0x04` | 3072 | 3744 |
| Row jump | same row, `0x14`, `0x18` | 3328 | 4000 |
| Incoming row length | `0x1DBB84` (Class B value) | `0x800` | `0x9C0` |
| Picture width | `0x35D748`, `0x35D784` | 1984 | 2432 |
| Colour offset | `0x35D73C`, `0x35D740`, `0x35D778`, `0x35D77C` | `0x21E800` | `0x299000` |
| Engine width / plus 8 | `0x35ECEC`, `0x35ED58` / `0x35ECF4`, `0x35ED60` | 1984 / 1992 | 2432 / 2440 |
| Preview ratio, half / full | `0x35ECFC`, `0x35ED68` / `0x35ED00`, `0x35ED6C` | 396 / 793 | 486 / 972 |

Emulator, against STAGE2E: chip 1 messages are unchanged. The chip 2 messages change in exactly these 6 words, and only in 1080p.
The capture block takes 566 row pairs of 2496 columns, and the raw frame ends at 4.2 MB of its 48.8 MB slot. The picture ends 43,008
bytes before the end of its slot. The recording job reads 2430x1113 of 2432x1116. 720p and live view change only in the shared
row length.

Still unknown, and only the camera can answer:
1. Whether live view accepts the longer shared row length.
2. Whether chip 2 and the capture block accept this width in the video mode.
3. Whether the picture engine keeps up in video mode. The preview ratio 972 is also higher than any stock video value (801).

### Does the picture engine depend on the capture block?
Probably not. Both blocks have their own start position, and the two agree: column 7 in both, and rows 10 (engine) against 12
(capture, 6 pairs). In the photo pass, which reads from memory, the engine start is 0. That fits two blocks reading the same
sensor stream side by side: the engine makes the picture, and the capture block stores the raw frame. Inference only.

> **Correction 2026-12-26:** "column 7 in both" is wrong for the picture engine: 7 is its vertical start.

**Camera result 2026-12-26: probably wrong, see "Wide A".** If it is right, a wide picture needs **only chip 2 and the picture tables**. The capture table and the shared row length can stay
stock, so live view and 720p are not touched at all. That makes the best first wide test ("wide A" below).

### Centred picture (designed, emulated for the capture part)
Chip 2 seems to keep the first columns of the 6036-column row. To reach the centre it must keep more columns, and the crop must
start later:

| Picture | Chip 2 pairs | Column start (stock 7) | Pairs per us at 33.88 us |
|---|---|---|---|
| 1984 | 2012 | 2019 | 59 |
| 2432 | 2124 | 1795 | 63 |
| 2560 | 2156 | 1731 | 64 |

Photos run at 3018 pairs in 43.6 us, 69 per us, so all three are within what chip 2 already does. The column start would go into
the engine (`0x35ECE8` entry + 8, a 12-bit field) and the capture table (`+0x32`, `0x34`). Which of the two moves the recorded
picture depends on the question above. Column starts are assumed to be in pixels.

### Focus and exposure areas
- Exposure: grid settings per mode at `0x310306` (30 bytes each), sent to `0x4000C020`. For 1080p: start row 37, column 47, step
  60 x 80. The grid covers about the first 1967 columns if it is 24 blocks wide (inference). In a wide picture it would then
  measure only the left part. A step of about 100 instead of 80 would cover 2432.
- Autofocus: its own capture channel (`0x4000D400`), tables from `0x30FD48`. 2048 columns from column 15. Not affected by a wider
  picture, but it would have to move with a centred one.

### Frame rates
Rows available per frame at the 1:1 row time: 24 fps 1231, 25 fps 1180, 30 fps 984. 1080p needs 1131 + 37 = 1168.
- **25 fps fits** with the present row window, with 12 rows to spare. It needs its own frame length and exposure table.
- **30 fps does not fit** at full height. About 947 rows would fit, for example 2176x928 (2.34:1), with a new row window.

### 2560x1116 (emulated 2026-12-25, not built)
Same method as 2432, plus the larger picture slot. Chip 2 1294 pairs, picture 2560 (colour offset `0x2BC000`), preview ratio
512 / 1024, slot `0x420000`. The recording job reads 2557x1113 of 2560x1116. Stretched it is 2.29:1 (2477x1080).

### Test order
1. Narrow test (id 62): done, worked as predicted.
2. **Wide A** (ids 63 and 64): done, picture damaged, see below: STAGE2E plus the 2432 chip 2 words and picture tables only. Live view and 720p stay as they are.
3. 2240 with the longer shared row length (see "The two width limits").
4. Centre it.

2432 and 2560 are closed: they do not seem to fit the video mode of the picture engine.

## Wide A: 2432 columns (ids 63 and 64, camera-tested 2026-12-26: records, picture damaged)
Build: `firmware/D3200_0104_mod-WIDEA.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 63, 64, MD5 `be860a1d9939f5bb4403774d852b21a3`.
Values: the chip 2, picture, colour, engine and preview rows of the 2432 table above. The capture table and the shared row length
stay stock. All values are table data (Class A).

**Checked:** 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock.
Against STAGE2E, 34 table bytes and the 2-byte checksum differ.

**Emulator, against STAGE2E:** the capture block gets the same settings in every mode. Chip 1 messages are the same. Chip 2 messages
change only in 1080p, only in the 6 width words. Only video paths 2 and 5 change. The picture ends 43,008 bytes before the end of
its slot, and the recording job reads 2430x1113 of 2432x1116.

**Camera result (2026-12-26):** clips DSC_1552 (11.8 s) and DSC_1553 (2.8 s), 1080p 24. Both play through, no freeze. The 720p clip
DSC_1551 looks normal. The picture is damaged. Positions are in columns of the 2432-wide picture (recorded position x 2432 / 1920):

| Columns | What is there |
|---|---|
| 0 to 56 | colour only, almost no brightness |
| 57 to about 2037 | picture, but brightness sits about 58 columns right of the colour |
| about 2037 (colour), 2094 (brightness) | last real picture data |
| up to 2272 | the last value of each row, smeared |
| 2272 to 2296 | black |
| 2296 to 2304 | bright green noise, the same in every row group |
| 2304 to 2432 | brightness repeats the columns exactly 256 earlier (correlation 0.998) |

Measured facts end here. What they suggest (inference):
1. **The engine receives only 2048 columns.** 2037 + start column 7 + a margin of about 4 = 2048, the stock row length in
   `0x4000D106` and the stock column count of the capture table. So the engine is probably fed through the stage those values set.
   The earlier idea that it reads the sensor stream independently looks wrong. Wide B changes both values.
2. **The brightness part of the engine may have a 2304-column row memory in video mode.** The 256-column repeat fits a memory that
   wraps. It could also be a side effect of receiving too few columns. This test cannot separate the two.
3. The cause of the 58-column offset is unknown.

Rough width check: the cup is about 2.5 times wider than in the 720p clip, against 2.47 predicted. So the picture scale is right.

**Not shown by the emulator:** whether the chips and the picture engine accept the size. The capture block still expects 2048
columns per row while chip 2 sends about 2460. If it does not ignore the rest, the raw frame, exposure or recording may fail.

The narrow test met the condition for flashing this build: the picture width sets the recorded width.

**On the camera:** choose 1080p again in the movie menu. Tripod, a round object near the centre, detail near both edges. Record 10 s at
1080p 24, then 10 s at 720p without moving the camera. Then check live view, a photo and playback.

| 1080p result | Meaning | Next |
|---|---|---|
| Round object about 18% too narrow, detail continues to the right edge | Works. Stretch to 2353x1080 when editing | Centre it |
| Too narrow, but the right part is black, repeated or noisy | The extra columns do not reach the engine | Wide B |
| Same as STAGE2E | The width comes from somewhere else | Trace again |
| Recording interrupted or freeze | A stage rejects the size or is too slow | Remove the battery, then flash ALLWORKING |

## The two width limits (traced 2026-12-26: disassembly and tables, plus the wide A clips)
**Correction, 2026-12-26 night: limit 2 is withdrawn.** The "repeat 256 columns earlier" was a misreading of the smear after the end of the
row data. Whether the picture stage accepts more than 2048 columns is open again. See `KNOWLEDGE-MAP.md`, section 4.

**Limit 1: 2048 columns come in.** `0x4000D106` is the length of the incoming row, `0x4000D104` its start (0). Live view, 720p and
1080p share one value, `0x800` at `0x1DBB84`. Photos and state 1 use `0x17C0` (6080). In wide A the real picture data ended at
column 2037 + 7 + about 4 = 2048. The value can be raised. In stock, state 1 pairs a 6080 row length with 2048 stored columns, so
the row length can probably be raised without touching the capture table. That is inference.

**Limit 2: the video mode of the picture engine seems to hold 2304 columns per row.**
- Photos do **not** pass through as whole rows. Their table entries (for example `0x35E4B8`) carry an extra block size, 256x4000
  for a 6016x4000 picture. It goes to `0x4001001C`/`1E`. Other photo entries use blocks of 64, 288 and 320 columns.
- Video writes 0 to those block registers (`0x52DD8`) and uses mode 4 in `0x4001000E`; photos use other values. So video passes whole
  rows. The widest whole-row entry in the firmware is 1984 (1992 with margin).
- In the wide A clips, brightness and colour both repeat the columns 256 earlier, starting exactly at column 2304. 2304 is `0x900`,
  and 256 less is `0x800`, as if a row memory of 2048 + 256 columns wraps. Damage starts 32 columns before that, at 2272.
- The reading "2304-column row memory" is inference, but it fits all of this. It is not a setting that was found in the code.

> **Correction 2026-12-26:** the rest of this limit-2 text, including "2240 is the widest" and "2432 and 2560 do not fit", is **withdrawn** (see the correction above the heading "Limit 1"). Whether more than 2048 columns can pass is open.

**Consequence:** the picture must stay below 2272 columns and be a multiple of 64, so **2240 is the widest realistic size**. 2432 and
2560 do not fit the video mode. Video in blocks, as photos do it, would need a different program flow, which the values-only rule
forbids. The plans for 2432 and 2560 in this document are therefore closed unless limit 2 turns out to be wrong.

The 58-column offset between brightness and colour in wide A is still unexplained. It may or may not go away with a full row.

### Next test: 2240x1116 (ids 65 to 67, built 2026-12-26, not flashed)
Build: `firmware/D3200_0104_mod-WIDE2240.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 65, 66, 67, MD5
`ae149199dba8c9cb68e1369ba6820492`. Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0
identical to stock. Against STAGE2E only 29 value bytes and the 2-byte checksum differ. The build matches the emulated design.

Base: STAGE2E. Stretch to 2168x1080 in editing. 13% wider than the 1:1 build.

| What | Where | Stock / STAGE2E | New |
|---|---|---|---|
| Chip 2 width, 1134 pairs | geometry entry 3, words 1, 4, 6, 31, 33, 38 | see the 2432 table | `08146E00 09A18470 09C46E00 28001237 2E848800 08648800` |
| Picture width | `0x35D748`, `0x35D784` | 1984 | 2240 |
| Colour offset | `0x35D73C`, `0x35D740`, `0x35D778`, `0x35D77C` | `0x21E800` | `0x264800` |
| Engine width / plus 8 | `0x35ECEC`, `0x35ED58` / `0x35ECF4`, `0x35ED60` | 1984 / 1992 | 2240 / 2248 |
| Preview ratio, half / full | `0x35ECFC`, `0x35ED68` / `0x35ED00`, `0x35ED6C` | 396 / 793 | 448 / 896 |
| Incoming row length (Class B, shared) | `0x1DBB84` | `0x800` | `0x900` |

The row length keeps the stock margin of 36 columns over what chip 2 sends (2268 + 36 = 2304). Emulator: the picture ends 365,568
bytes before the end of its slot, no job reads outside its picture, chip 2 changes only in 1080p, and the stored raw frame is unchanged.
Live view and 720p change only in the row length. **Main risk: live view and 720p get a row length longer than their real row.** In
stock the value is already 36 columns longer than the row; here it would be 292. Whether they accept that is unknown.

**On the camera:** first check live view for a minute, then a 720p clip. Only then 1080p 24, a RAW photo and playback.

| Result | Meaning | Next |
|---|---|---|
| Live view dark, broken or frozen | It does not accept the longer row | Remove the battery, flash ALLWORKING; go back to 1984 |
| 1080p clean, about 11% too narrow against the 1:1 build | Works. Stretch to 2168x1080 | Centre it |
| Detail stops before the right edge | The row length is not what limits the input | Test the capture table as well |
| Colours shifted apart, rest clean | The 58-column offset has another cause | Trace it |
| Repeat or black band at the right | The memory is smaller than 2304 | Try 2176 or 2112 |

## First test: make it narrower, not wider (id 62, camera-tested 2026-12-26: worked)
Build: `firmware/D3200_0104_mod-NARROWTEST.bin`, ids 8, 24, 40, 62, MD5 `a07951533aed8b6803e34dd6bd3351ff`. Checked: 0 unexpected
bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock. Against ALLWORKING only the
12 table bytes and the 2-byte checksum differ.

**Camera result (2026-12-26):** works. Clips DSC_1548 (1080p 24), DSC_1549 (1080p 30) and DSC_1550 (720p 60) record and decode
without errors or missing frames. Same objects at 1080p 24 against 720p, medians, both scaled to 1920 wide:

| Object | 1080p | 720p | Ratio | Predicted |
|---|---|---|---|---|
| Desk edge, width | 453.6 (18 frames) | 410.0 (18 frames) | 1.106 | 1.107 |
| Bright strip, height | 564.8 (18 frames) | 564.6 (6 frames) | 1.000 | 1 |

So the tables at `0x35D738` and `0x35ECE8` set the recorded width, separately from the height. Limits: the camera was not on a fixed
tripod, the 30 fps clip was only checked by eye, no photo was taken, and playback was not reported. Width was only made smaller, so
this does not show that larger sizes work.

**Question:** does the recording really take its width from the picture tables, apart from the height?

Going narrower answers that with the same settings the wide version needs, but every size only shrinks. No buffer can
overflow, and the sensor, the sensor chips and the capture stage stay stock.

Base build: ALLWORKING (normal full-width video), so any effect comes from this change alone.

| Address (path 2 / path 5) | Meaning | Stock | Test |
|---|---|---|---|
| `0x35D748` / `0x35D784` | picture width | 1984 | 1792 |
| `0x35ECEC` / `0x35ED58` | engine input width | 1984 | 1792 |
| `0x35ECF4` / `0x35ED60` | input width plus 8 margin | 1992 | 1800 |
| `0x35ECFC` / `0x35ED68` | half of the preview width ratio | 396 | 358 |
| `0x35ED00` / `0x35ED6C` | preview width ratio (256 x 1792 / 640) | 793 | 716 |

Ten 16-bit values, all table data (Class A). Patch file offset = address - `0x40000`. Only this module refers to these
two tables. The meanings are inferred from the numbers and from where they are written.

**Emulator** (`tools/fr-harness/WideProof.java`, stock against test values): only paths 2 and 5 change. The picture becomes
1792x1116 with a 1792 line, and ends 903,168 bytes before the end of its slot. The recording job reads 1792x1116 and still
writes 1920x1080. The emulator does not model the picture engine, so it cannot show that the hardware accepts the size.

**On the camera:** tripod, a round object near the centre, detail near both edges. Record 10 s at 1080p 24, then 10 s at 720p.
Do not move the camera between them. Then check that live view, a photo and playback still work.

| Result | Meaning |
|---|---|
| Round objects 10.7% too wide, normal height, right edge of the scene missing | Chain proven. Go on to the wide version |
| Normal picture | Another path or table is used in 1080p. Trace again |
| Picture fine, but a stripe or repeat at the right edge | A later stage still assumes 1984 |
| Skewed or torn picture | A line length does not match |
| Recording stops or the camera freezes | The engine rejects the size. Remove the battery, reinstall the previous build |

Expected side effects in 1080p only: focus and exposure areas may be up to 10% off sideways, because `0x320188` and
`0x314AE4` stay stock. The picture is cut on the right only, so it is not centred.

**What it does not prove:** anything about rows longer than 2048 columns. See "First wide size" for those steps.

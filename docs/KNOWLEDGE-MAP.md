# Knowledge map: D3200 1:1 video (state 2026-12-26, night session)

> Current state is in ../README.md. This file is a log: newer entries (at the end) replace older ones.

Purpose: one page that says what is known, how well, what is unknown, and which test answers what. Work from this page.
Details live in `RECORDING-FLOW.md` (the path), `ONE-TO-ONE-TEST.md` (every test), `FIRMWARE-MAP.md` (addresses), `WIDER-VIDEO.md`.

Evidence marks: **[C]** seen on the camera, **[E]** firmware code run in the emulator, **[D]** read in the disassembly or tables,
**[I]** inference, **[?]** unknown.

## 1. Goal and status
| Goal | Status |
|---|---|
| 1:1 video (no line skipping) at 1080p 24 | **Works** [C]. Build STAGE2E. Crop comes from the left edge of the sensor |
| Centred crop | **Open.** Four attempts failed or did nothing. One new idea untested (section 5, T1) |
| 1:1 at 30 fps | **Open.** Records 33 frames, then stops. New likely cause found (section 5, T2) |
| Less rolling shutter | Closed for now: a faster row (574 units) froze 1080p [C] |
| Wider than 1984 | Paused. One earlier conclusion (2304 limit) is withdrawn, see section 4 |

## 2. The path, stage by stage
| # | Stage | What sets it | Known | Evidence |
|---|---|---|---|---|
| 1 | Sensor rows | chip 1 page 1, list per code (8 = 1080p): first row, last row, row step | fully | [C] |
| 2 | Sensor columns: every column or every third | chip 1 reg `0x1F` bit 0 | on/off only. No column window found in any list | [C], [D] |
| 3 | Row time, frame length, exposure start row | chip 1 pages `0xF0`, `0x07`, `0x04`, per timing slot (24/25/30/50/60) | fully for 686 units. 574 units failed | [C] |
| 4 | Chip 2: how many columns and rows go on | geometry entry per code, 40 words (`0x296C00+0xB368`) | count fields yes. Output start: **unknown** | [C] for count, [?] |
| 5 | Sensor input block `0x4000D100` | `D106` row length, `D104` (always 0) | 2048, 4064 work. Longer rows than `D106` are ignored after `D106` columns [C]. `D104`: [?] |
| 6a | Capture block `0x4000D200/D300` (stored raw frame) | table `0x30F4A8` per capture mode | window start, size. Does **not** feed the video [C] |
| 6b | Picture stage `0x4001xxxx` (makes the video picture) | tables `0x35ECE8`, `0x35D738` per path | width, height work [C]. Start column: see section 3 |
| 7 | Recording resize | computed from the picture object | follows the picture size [C], [E] |
| 8 | Recorder (H.264, file) | tasks at `0x63xxx`-`0x66xxx` | names of all stop reasons [D]. Which one fires: [?] |

Modes [D]: capture modes 4, 5, 6 (and twins 7, 8, 9) = 1080p, 720p, small. The twin set is chosen by a 4-value setting in
`0x9D264411` (probably the live view AF-area mode; value 1 gives the twins) [I]. Engine paths 2-4 and 5-7 follow. All patches so far
changed both twins. Plain live view uses the small-movie geometry (sensor code 6). Sensor codes 0-3 and 5 and readout state 1 are never
selected.

> **Correction 2026-12-26:** static code contradicts "value 1 gives the twins": `0x1C3A7E`-`0x1C3A82` stores 0 into the option byte before it is read, so stock does not reach the twin modes through this function. Not run on the camera.

## 3. Centring: what was tried
| Test | Change | Result | What it proves |
|---|---|---|---|
| Stage 3 (CENTRE1) | chip 2 sends 2012 pairs, row length 4064, picture stage start 2019 | froze [C] | start 2019 fails when all else is known good |
| Stage 3c (CENTRE2) | same, but capture window start 2019, stage start 7 | records, picture unchanged [C] | 2012 pairs and 4064 are fine; capture window is not the video |
| Stage 6 (SHIFT1) | chip 2 `0x081`/`0x09C` low byte = 240 | purple band over the first 480 columns, no shift [C] | that byte is where chip 2 starts its processing, not its output |
| Stage 7 (HALF1) | 1518 pairs, 3072, stage start 1031 | never ran (old build was still installed) | nothing |
| Stage 8 (SHIFT2) | 1518 pairs, 3072, stage start 519 | recording interrupted [C] | **ambiguous**: 1518 pairs and 3072 were never tested alone |

Open point on stage 8: the user said "both" failed. If that included 720p, the cause is the shared row length 3072, and the start 519
is not shown to be the fault. **Ask the user which two modes.**

Why a later start fails is **not understood**. Read in the code [D]: in the general set-up routine (`0x535E2`) the input size is
always width + 10 while the start comes from a separate field, so the start looks like a plain offset. That predicts 2019 should have
worked. It did not. So either the stream mode has a limit that is not in the code, or something else differed.

## 4. Corrections to earlier notes
- **The "2304-column row memory" is withdrawn.** It came from the wide A clip, where I read a "repeat of the columns 256 earlier". That
  region only continues the smear that starts where the row data end (column 2048), so the match was trivial. What the clip does show:
  the stream row ends at `D106` columns, and a dark band with sync-like noise sits 224 to 256 columns after it [C].
- "Centring by values is closed" (stage 8 note) is withdrawn too: chip 2's output start has not been tested.
- "The crop is centred" (stage 3c) was wrong; corrected the same day.
- The 30 fps cause "chip 2 register `0x302`" was wrong [C].

## 5. Unknowns, ranked, with the test that answers each
**T1. Does chip 2 have an output start? (centring)** [?]
- Chip 2 gets three window registers in a message of their own: `0x085` (always 0), `0x086` = (last column pair + 26) << 8,
  `0x087` = last row pair << 8 [E]. Its other registers pack "size << 8 | start". So the start of the output is probably either the high
  part of `0x085` or the low byte of `0x086`/`0x087` [I].
- If it is `0x085` high part: full range, and the crop can be centred with 7 words, nothing shared with live view or 720p.
- If it is the low byte of `0x086`: at most 255 pairs = 510 columns (8% instead of 34%).
- Test PROBE1 (section 6).

**T2. Why does 30 fps stop after exactly 33 frames?** [?]
- In all 15 stock timing sets the sensor runs **faster** than the recorder's clock, by 11 to 653 parts per million [D]. LOW30's 30 fps
  runs 52 ppm **slower** (686 units x 985 rows = 29.9685 fps against 29.9700). 24 fps is 151 ppm faster and works [C].
- So the recorder probably counts on never waiting for a frame [I]. A frame length of 984 rows gives 29.9989 fps (+964 ppm).
- Test LOW30C (section 6). Risk: only 8 spare rows per frame (stock minimum 22).

**T3. What limits the picture stage start?** [?] Needs single-variable tests on a known-good base (2012 pairs, 4064): start 39, then larger.
Only worth doing if T1 fails.

**T4. `0x4000D104`** [?] written 0 before the row length in all three set-up routines. Could be a row start. It is an 8-bit immediate, so
at most 255. Low value even if it works.

**T5. Which stop reason fires** [?] The messages exist (`movie: buffer over end`, `fatal error end`, `frame missing`, watchdog). Where the
camera stores the last one is not found. Would make every failed test more useful.

**T6. Chip 2 registers with unknown meaning** [?] `0x09D` (5 video, 15 photo: scales with the column step, so the 1:1 mode may want 15),
`0x0A4`-`0x0A6`, `0x0F1`-`0x0F4`, `0x080`.

**T7. The live view flag `0x9D26459B` bit 1** [?] switches the capture format (`0x4C28` against `0x800`) and skips the picture stage set-up.
Only read, never set by code that was found. Not a lead for values-only work unless a menu setting turns out to drive it.

## 6. Tests prepared (nothing flashed)
| Build | Base | Change | Question |
|---|---|---|---|
| PROBE1 | STAGE2E | 1080p: chip 2 sends 2012 pairs and `0x085` = 1006 << 8. 720p: `0x086` low byte = 32 | T1, two variants in one flash |
| LOW30C | LOW30B | 30 fps frame length 985 -> 984 rows, exposure tables to match | T2 |
| PROBE2 | STAGE2E | 1080p: chip 2 sends 2012 pairs and `0x085` low byte = 32 | T1, third variant. Only if PROBE1 shows no shift in 1080p |
| PROBE3 | STAGE2E | 1080p: picture stage start 39 instead of 7, nothing else | T3: is the start a plain offset at all? Expect a 32-column shift |

PROBE1 result [camera, 2026-12-26]: 1080p 24 recorded (237 frames, clip DSC_1567). The first frame starts at photo column -6 (centred would be 2016): **the crop is still at the left edge**. New effect: clip columns 0-12 are black (a 13-pixel strip on the left). So the high field of `0x085` is not the output start; it blanks a few left columns (1006 & 15 = 14, a 4-bit field is one possible reading: inference). The 720p half (`0x086` low byte) was **not recorded**: still untested. PROBE1 was replaced by PROBE3.

PROBE3 result [camera, 2026-12-26]: 1080p 24 recorded normally (180 frames, clip DSC_1570), no error. Same scene and same measuring settings as PROBE1: crop start moved from photo column -6 to +18 (about +24, expected +32; measuring error is a few columns). **First build where the crop moved.** Side effect: clip rows 1029-1079 are black in every frame (51 rows at the bottom); cause unknown. 720p (clip DSC_1569) is normal. PROBE3 is on the card and the camera.

Measure positions on the **first frame**, camera fixed, against a photo taken from the same spot.

## 6b. Added in the second night session
- **Outside confirmation** [web]: NikonHacker developers reported for the D5100 that normal live view raw data are not written to memory but
  sent straight to the block at `0x4001xxxx` ("chip4001"). That matches stage 6b above.
  ([EOSHD article quoting the developer](https://www.eoshd.com/?p=15674)). The forum thread with the register work is no longer online.
- **Chip 2 register census** [D]: the settings block writes about 250 chip 2 registers. In the window group `0x080`-`0x09F`: `0x081`, `0x082`
  (size << 8 | processing start), `0x083`, `0x086`, `0x087`, `0x09A`-`0x09D`, and `0x085`, `0x089`-`0x097`, `0x09F` always 0. `0x084`, `0x088`
  and `0x098` are never written. `0x0A2`-`0x0A6` hold a mode digit plus a 12-bit position (clamp windows, by their photo values) [I].
  So `0x085` is the only never-used register next to the window sizes, which is why PROBE1 tests it.
- **Twin video modes** [D]: the selector `0x9D264411` bits 4-2 is copied from a 2-bit setting at `0x9D2644F6` bits 4-3. Which menu item that is:
  [?].
- **Measuring script**: `measure.py` in the session scratchpad finds a clip's first frame inside a photo. Checked on old clips: 720p starts
  at 0.0% across (match 0.94). In old 1:1 clips the frame covers 30 to 31% of the photo width where 33% is expected. Cause unknown; focus
  breathing between clips is one candidate. Worth a controlled check.

## 7. Method rules learned the hard way
1. One variable per test, on a base that is known to work. Stage 8 broke this and its result cannot be read.
2. Never judge the crop position from a frame after the camera was re-aimed.
3. A failed 30 fps or 1080p test can freeze the camera: battery out, flash ALLWORKING.
4. USB stays unplugged while any build with ids 53+ is installed.
5. Check that a new build is really installed (a build-specific mark such as the purple band, or a menu behaviour).

## 7. Picture stage start: the two fields (2026-12-26)
PROBE3 re-measured [camera + emulator, 2026-12-26]: the crop moved **down about 61 rows** and right about 25 columns (lamp edge and lamp lines, each clip against its own photo). Only register `0x40010016` changed (table `0x35ECE8` +8: 7 to 39, +32). So that field is very likely the **vertical** start in row pairs, not the column start [inference, strong]: 32 pairs = 64 rows, and the rows that run past the end of the frame are the black band (clip rows 1029-1079). This would also explain the failures with 519 and 2019 (past the last row). The column start is then very likely the next field, +A (value 10, register `0x40010018`), never changed so far. The 25-column move is unexplained (possibly the camera moved between photo and clip).
Proposed PROBE4: STAGE2E plus +A 10 to 1014 (`0x35ECF2`, `0x35ED5E`). Inside the 4024-column row whether the unit is columns or pairs. Pairs: crop starts near column 2000 (centred = 2016). Columns: near 1000.
Older lines above that call +8 the start column are superseded by this section.

PROBE4 (id 89) built and verified, MD5 `6103d6dbd5d7ec2051c0e60890a17d35`. Not flashed yet.

**PROBE4 result [camera, 2026-12-26]:** 1080p 24 recorded (177 frames, DSC_1573). Crop start moved from photo column about -13 to **1004** (centred = 2016): table +A (register `0x40010018`) is the horizontal start, in single columns. The right half is magenta: STAGE2E chip 2 sends only 2012 columns, so the picture ends at clip column about 998. The PROBE4 size check assumed a 4024-column row (ids 68, 70), which this build did not include. Next: STAGE2E + ids 68, 70 + +A = 2026.

PROBE5 (ids 68, 70, 90 on STAGE2E) built and verified, MD5 `afaab3d8aa6c54c042bdfa405e41663f`. Not flashed yet.

**PROBE5 result [camera, 2026-12-26]: 1:1 is centred.** 1080p 24 recorded (156 frames, DSC_1575), no magenta, no black rows. Measured inside the same-scene 720p clip (full view, DSC_1574): crop starts at column 2008, row 1152 (33.4% across, 34.0% down; centred = 33.5% / 33.5%), match 0.99. 720p is normal. Not yet checked: autofocus, exposure, photos and NEF with this build, long recording.

**PROBE5 daily check [camera, 2026-12-26]:** clip DSC_1577 (12 s, 1080p 24). Autofocus reached sharp focus during recording. **Auto exposure did not follow after record was pressed** (user report): pointed at a window, the picture stayed blown out for the rest of the clip (mean brightness about 180 to 240 against 115 indoors). Not known: mode dial position, whether 720p or a stock-size 1080p build behaves the same, and whether STAGE2E had the same fault. No photo and no long clip yet.

**Exposure comparison [camera, 2026-12-26], PROBE5, aperture priority:** 720p (DSC_1578) adjusts after record: mean brightness rises to 172 at the window and settles to about 85 within 2 s. 1080p 1:1 (DSC_1577) does not. So the fault belongs to the 1080p 1:1 mode. It may date from before PROBE5: earlier 1:1 builds never had a controlled exposure test. Next: the same window pan with STAGE2E (same 1:1 stages, narrow row, no position change).

**STAGE2E exposure test [camera, 2026-12-26]:** clip DSC_1580 rises to 204 at the window and settles near 101: auto exposure works in 1080p 1:1 (left edge, as expected for this build). So one of the PROBE5 additions breaks it: ids 68 (wide chip 2 row), 70 (row length 4064, but 720p on PROBE5 had it and exposure worked) or 90 (picture stage start). Next test: STAGE2E + 68 + 70 without 90.

PROBE6 (PROBE5 without id 90) built and verified, MD5 `ecfb3f8d9f5c9af0618fffa794794d81`. Question: does auto exposure work with the wide row alone?

**PROBE6 exposure test [camera, 2026-12-26]:** clip DSC_1584: brightness comes down at the window (mean 149 to 102, window detail kept). Auto exposure works with the wide row (ids 68, 70). So id 90 (picture stage horizontal start 2014), the centring value itself, is what stops auto exposure in PROBE5. Why is unknown; next: find in the code what reads the start or meters from the picture stage.

**Trace: why the centring start stops auto exposure (2026-12-26).** [code] The picture stage setup (`0x52BD2`) copies table +A straight to register `0x40010018`; the other two readers of the table (`0x52EB8`, `0x532E8` which reads only the width) do not use it elsewhere. So no other software value depends on the start: the effect is inside the hardware. The exposure statistics hardware was not identified. [guess, weak] It may count only pixels within the input width (+C, 1992, register `0x40010048`) measured from the start of the row; with the picture at columns 2014 to 3998 there would be no overlap. Test idea: PROBE5 plus +C = 4006 (`0x35ECF4`, `0x35ED60`), inside the 4024-column row. Not built.

PROBE7 (id 91 on PROBE5) built and verified, MD5 `6ff916c011922b354440adeac2f8fb57`. Question: does a wider input width bring auto exposure back with the centred crop?

**PROBE7 result [camera, 2026-12-26]:** 1080p 24 records (DSC_1585) but the left half of the frame is magenta. So table +C = 4006 damages the picture; the guess about exposure statistics is not supported and exposure could not be judged. Id 91 Rejected. Do not flash PROBE7 again.

**Likely cause of the exposure fault [inference, 2026-12-26]:** exposure (and possibly focus) is measured from the capture block, whose window starts at column 7, while PROBE5 shows columns from about 2016. The camera then meters the left third of the sensor, outside the picture. This fits all results: STAGE2E and PROBE6 (picture and capture both at the left) expose correctly, PROBE5 does not, 720p is fine. PROBE8 (PROBE5 + id 71, capture start 2019; MD5 `ef92afa395af720ea8803e6aed3800e8`) is built to test it. Not flashed.

**Exposure metering source: NOT established (2026-12-26).** The "capture window" explanation above is a hypothesis only.
Found in code: a module named `LVAE` (function `0x1CF690`, area `0x1CC000`-`0x1D4000`) with state in `0x68006060`-`0x680060A8`; it touches no picture or capture registers directly. Which hardware makes its numbers, and over which window, is not identified.
Deciding camera test (no new build), on PROBE5: record with the window just outside the frame on the LEFT, a plain wall in frame. If the picture darkens, the meter looks left of the frame. Repeat with the window just outside on the RIGHT as a control.

**Exposure grid FOUND [code, 2026-12-26].** Table `0x310306`, stride `0x1E` per capture mode: `+0` first row, `+2` first column, `+4` block height, `+6` block width, `+8` blocks (rows<<8 | columns). 1080p (modes 4, 7): row 37, column 47, 60 x 80 pixels, 18 x 24 blocks, so it measures columns 47 to 1967. Written to `0x4000C020`-`0x4000C028` (`0x1DB6F2`, `0x1DBC8A`, `0x128830`) and read by the `LVAE` module (`0x1CF964`, `0x1D340C`).
PROBE5 shows columns from 2014, so the grid as written lies outside the picture IF its columns count the incoming row. Still not established: whether the grid counts the incoming row or the captured (cropped) frame. The camera decides:
- PROBE8 (capture window moved, id 71) exposes correctly -> the grid follows the capture window.
- PROBE8 does not -> flash PROBE9 (grid column 47 -> 2063, id 92; MD5 `b1df749ab0eb54c8f922d7837ecd6cd6`).

**PROBE8 result [camera, 2026-12-26]:** clip DSC_1587: at the window the brightness stays at 188 to 243 for about 5 s; the wall reads 111 before and after. Exposure does not follow. So moving the capture window (id 71) does not move the exposure grid, or the grid is not the cause. PROBE9 (grid column 2063) put on the card next.

## 8. Exposure in movie mode, traced by three assembly studies (2026-12-26)
Static reading only, nothing emulated. The key table values were re-read from the image.

**The loop [code]:** the grid `0x4000C020`-`28` (table `0x310306`) measures blocks; the block `0x4000D800` writes them to the frame record (+0x60 brightness, +0x4000 colour sums, +0x14000 counts). Interrupt `0x129A78`, task `0x127B9C`, then `LVAE` (`0x1CC71E`-`0x1D3598`). Brightness goes through `0x68006074`/`78`/`80`, `0x68006070`, `0x68006084` to `0x68006064`; `0x1D263E` turns it into `0x68006044` (shutter) and `0x68006030` (gain) [inference on the names]; task `0x123640` sends them to the sensor (`0x125B0C`).
- `LVAE` contains no hardware register address. No input from the picture stage was found, except a face position that selects blocks in the same grid.
- `LVAE` uses only the grid's block sizes and counts, never its start, so a moved grid needs no other change there.
- A zero count does not hold the exposure. So in PROBE5 exposure is probably alive and metering left of the picture [inference].

**Coordinate frame of the grid:** incoming sensor row [strong inference]. Row centres match the incoming frame, not the capture window, in modes 0, 4, 5; the photo grid is larger than the photo capture window; PROBE8 agrees. (The column values of modes 2 and 3 do not prove it, as an earlier note assumed.)
**Limits:** C020-C028 are written unmasked; a twin block masks starts to 12 bits, so 2063 should fit. No second width setting found. Two other routines write their own grid (`0x1D8EAC`, table `0x3102E8`; `0x12884E`, photo tables). The first is a separate measuring sequence, not proven absent during recording.

**Exact shift:** the picture start moves 10 to 2014 = +2004, so the exact grid column is 2051. PROBE9 uses 2063 (I added 2016): 12 columns too far right, 0.6% of the width.

**Other position tables**
| Table | 1080p value | With a centred picture |
|---|---|---|
| Tracking image `0x30FE80` / `0x30FE9A` (to `0x4000D400`) | column 15, row 17 | probably +2004, index 8 at `0x30FE90`; matters for subject tracking only [inference] |
| Grid-to-picture offset `0x31BADA`, `0x314878` | (-33,-20) | must stay |
| Autofocus windows (`0x1D3C12`, `0x320160`, `0x320188`) | relative to the finished picture | must stay |
| Flicker, lens shading, black level, defect pixels, face image source | | not settled |

**PROBE9 result [camera, 2026-12-26]: auto exposure works with the centred crop.** Clip DSC_1588 (12.3 s, 1080p 24, aperture priority): at the window the mean brightness falls from 233 to about 125 within about 1.5 s and the view outside is visible; on the dark side it rises from 29 to 107. So the grid counts the incoming sensor row, and the exposure grid position was the cause of the fault in PROBE5. Final build with the exact grid column 2051: CENTRED (id 93), MD5 `eb64de3216c00de6e26939f3cae4311a`, not yet flashed.

**CENTRED build result [camera, 2026-12-26]:** two 1080p 24 clips, DSC_1589 (12 s) and DSC_1590 (54.7 s, 1311 frames, 60.8 Mbps). No decode errors, no dropped frames in DSC_1590 (largest gap 41.7 ms). Exposure follows. Not known: whether DSC_1590 was stopped by hand. No photo was taken, so centring was not re-measured with this exact build. In-camera playback fails (user report).

## 9. Why the camera does not play its own 64 Mbps clips (2026-12-26)
**Limit [code]:** the playback reader task compares the collected stream size with `0x300000` (3,145,728 bytes) at `0x70C82`, `0x70F56`, `0x71172`; above it, it logs `decode_read: stream size over` and raises an error event (`0x70B2A` is a fourth check against a variable).
**Unit: one group of pictures (GOP) [inference]:** the reader keeps 30 entries per table (+0x1C, +0x94 are 0x78 bytes apart), and the longest GOP is 30 frames (720p60).
**Measured GOP sizes:**
| Clip | Rate | Largest GOP | Over the limit |
|---|---|---|---|
| Stock 1080p 30 (DSC_1370, 1378) | 20-21.5 Mbps | 1.52 MB | none |
| Stock-rate 720p (DSC_1486) | 20.7 Mbps | 1.45 MB | none |
| 64 Mbps builds, 1080p and 720p, 1:1 or not (DSC_1477, 1507, 1578, 1589, 1590) | 61-65 Mbps | 4.18-4.51 MB | every GOP |
So the cause is patch 24 (64 Mbps), not the 1:1 mode [strong inference; the error message itself was not seen]. Other limits behind this one are not excluded. Clips also carry H.264 level 4.1 instead of 4.0; whether playback checks that is unknown.
**Fixes:** raising the limit is not allowed (it changes a branch outcome, BRICK-SAFETY section 2) and could overrun the buffer. Lowering the bitrate is value-only (same sites as id 24): scaling the largest GOP seen (4.51 MB at 61.7 Mbps or less) gives about 42 Mbps as the ceiling, so 36 to 40 Mbps leaves a margin. Not built.

### 9b. Playing 64 Mbps clips on the camera: routes checked (2026-12-26, code reading only)
- **Shorter GOP:** the recorder takes the GOP length from immediates at `0x63D16`-`0x63D30` (24p 12, 60p 30, 30p 15, 50p 24, 25p 12). Playback accepts only 12, 15, 24, 30 (jump table `0xD2C60`, index = length - 12) and takes the length from the file's own sample tables (`0x678AE`, via `0x7B45A`) [inference for the exact table]. So 720p could go to 15 or 12 within the values-only rule and fit. 1080p 24 is already at the minimum: about 4 MB per GOP at 64 Mbps. **No values-only route keeps 64 Mbps for 1080p.**
- **Larger buffers:** playback has four GOP buffers of 3 MB (slots `0x9D29029C`-`A8`, sizes at `0x6E4C2`, `0x6E4D2`, `0x6E4E0`, `0x6E4EE`, handed out by `0x6E994` / `0x71550`). Raising only the limit would overrun them. Their memory region uses about 28.2 MB of a 64 MB reservation (`0x6E446`; check at `0x6E902`), so four 6 MB buffers would fit (about 40.2 MB).
- The matching capacity immediates: `0x709E6`, `0x70AC8`, `0x70C26`, `0x70DF6`, `0x710A0`, and the three limit checks `0x70C82`, `0x70F56`, `0x71172`. All are LDI:32 immediates; no opcode or register changes. **The three limit checks feed a compare whose outcome changes, which BRICK-SAFETY section 2 forbids. Needs the user's explicit exception. Not built.**
- Not checked: the separate 3 MB buffer (slot `0x9D290398`, used at `0x730EC`, `0x7314C`, `0x73214`), and whether the decoder is fast enough for 64 Mbps.

**Built: PLAY64 (CENTRED + id 94), MD5 `737460540f9a9d5d55a4b7f81908de0b`, not camera-tested.** Emulator (`PlayProof`): four 6 MB buffers without overlap, region 1 uses 40.2 of 64 MB (the code allocates exactly 64 MB, `0x743D0`), a 4,514,107-byte GOP passes all three checks (stock: refused), 6,291,457 bytes is still refused. Every load that uses the capacity writes to these four buffers (`0x709EE`, `0x70A8E`, `0x70C30`, `0x70D56`, `0x71006`). Not known: decoder speed at 64 Mbps, limits further on, H.264 level 4.1.

### 9c. PLAY64 camera result and two-study trace (2026-12-26)
**PLAY64 [camera]:** a 64 Mbps clip plays about 2 s, the picture glitches and stops, sound goes on, then back to the gallery. So 9b was not the whole cause.
- Loading side is not the fault [emulated, `agD/LoadProof.java`]: all 25 chunks / 291 frames of DSC_1589 load and feed. With stock 3 MB limits every GOP is rejected, so the older "2 s on stock" note is unexplained. Limits `0x70F56`/`0x71172` are trick play only.
- Exit path [code, emulated]: display wants the exact next timestamp; after 96 ticks (about 4 s) it gives up, "slow media". One lost frame is enough. Codec error events are not waited on.
- Open candidate A: the codec gets buffer 0 address as base and size `0x600000` (`0x888BE`, registers `0x50014158`/`5C`). PLAY64 moves buffers 2 and 3. Weak point: stock already uses four 3 MB buffers (12 MB) with a `0x600000` size, so the meaning (two banks? word units?) is only inferred. Fix idea: buffers `0x4C0000` and a larger `0x888BE`. Not built.
- Open candidate B: a fixed codec work area of 655,360 bytes (+0xB60000 of the 0xC00000 area), purpose unknown; DSC_1589 first exceeds it at 2.1 s, DSC_1590 at 3.75 s, 720p never [measured].
- Deciding test, no flashing: play DSC_1590 (B predicts about 3.75 s) and DSC_1578 720p (B predicts plays; A predicts fails).

## 10. Reading the camera over USB (2026-12-26, code reading only, nothing connected)
**Command table** `0x356968`-`0x356FE4`, 83 Nikon service commands, 20 bytes each (opcode, check, flag, two handlers).
- `0xFC01` enter service mode (`0x206A2A`): reloads the settings block (`0x195D5A`), sets state at `0x9D2FF400`.
- `0xFE34` read memory (`0x20ADEA`): any address and length (param 1, param 2). Needs service mode (gate `0x20B714`). No write seen in the handler.
- `0xFE31` read relative to the settings block base `[0x9D9E4294]`, at most 0x800 bytes.
- `0xFC02` exit service mode (`0x206AFA`): also sets a bit in `0x9D26459A` (settings area); whether that is stored permanently: unknown.
- `0xFC32` and the handler at `0x2072E0` write settings to flash: never send.
- The other commands were not classified.
**Log messages cannot be read:** the logger `0x197C28` is an empty stub, so the named errors are discarded.
**Playback exit code can:** `0x9D29096C` (3 = gave up waiting for a frame, 4 = read, size or decoder request error), reset when playback starts (`0x6F5F0` is its getter).
**Not established:** that the camera answers these commands over USB, that the code survives plugging in, a Windows tool able to send them.
**Safe test setup:** a playback-only build (ids 8, 24, 40, 94; no sensor patches) reproduces the failure with the clips on the card without the flash-writing risk of ids 53+.

**Built for the USB test (not camera-tested):** firmware `USBPLAY` (ids 8, 24, 40, 94, MD5 `d413072cfe592ae5ac866f4f6ced8428`) and `tools/usb-read/UsbRead.cs` (Windows Portable Devices, sends only `FC01`, `FE34`, `FC02`). `UsbRead list` works; the command path has never run against a camera. Run: `UsbRead.exe read ..\..\evidence\usb`.

## 11. First USB read of the camera (2026-12-26, firmware USBPLAY) [camera]
`UsbRead` works: service mode entered and left (`0x2001`), known ROM bytes read back correctly. State saved in `evidence/usb/` (private, not in git).
- Exit code `0x9D29096C` = **3**: gave up waiting for a picture.
- 38 frames were given to the decoder. GOPs 1 and 2 (buffers 0, 1) completed. GOP 3 (buffer 2): frames 8 and 10 (decode order, both B, about 210 KB) never returned, the rest did. GOP 4 (buffer 3): frames 0, 1 sent, only 1 returned. So single frames are lost, and only in buffers 2 and 3.
- **Disproved:** the 655,360-byte frame limit (no frame here is that large).
- **Leading explanation [inference]:** buffers 2 and 3 lie beyond the 12 MB the codec was given (`0x888BE` / `0x888E0` = `0x600000`), so it reads wrong data there. Not a hard wall: most GOP 3 frames did return.
- **Next test (not built):** buffers, capacities and limits `0x4C0000` instead of `0x600000`, and both window values `0x980000`; everything then stays below codec address `0x2000000`.

Built: `USBPLAY2` (ids 8, 24, 40, 95), MD5 `369df158e72b6799120ff8daeebbafb7`. Not flashed. If it fails, read the camera over USB again and compare which buffers lose frames.

**USBPLAY2 result [camera + USB, 2026-12-26]:** same clip, exit code 3 again, and earlier: 23 frames sent to the decoder (38 before), GOP 2 (buffer 1) lost decode-order frames 5, 7, 9, 10. So the memory-range explanation is not supported: the wider range and smaller buffers did not help and may have hurt (one run each, run-to-run variation unknown).
Decoder status at `[0x9D28FC28]+0x1C80` (area `0xC089B800`): `00 00 00 00 00 00 00 00 FF FF FF FF FF FF FF FF`; meaning unknown, possibly the no-error default.

**Repeatability and 720p [camera + USB, 2026-12-26, USBPLAY2]:** replaying DSC_1590 gives a byte-identical state: the failure is deterministic. DSC_1578 (720p60, frames half the size, no B-frames) fails too: 48 frames sent, GOP 2 lost decode-order frames 11, 13, 15 (and the last ones sent). First lost frame: stream frame 32 (USBPLAY, 1080p), 17 (USBPLAY2, 1080p), 41 (USBPLAY2, 720p). So not frame size and not frame type; no memory boundary common to the runs. Common factor: 61-65 Mbps. Why the decoder returns nothing for single frames is not known. Control still missing: a stock-rate clip on this build.

**Control [camera + USB, 2026-12-26, USBPLAY2]: stock-rate clips fail too** (user: every video on the card). Read after an 8.8 s, 30 fps, 15-frame-GOP clip (GOPs about 1.25 MB): exit 3, 37 frames sent, GOP 3 lost frames 1, 3 and later ones. **So bitrate and GOP size are not the cause; the "decoder cannot do 64 Mbps" reading above is wrong.** Either a patch in the build breaks playback or playback fails on this camera regardless. Deciding test: stock firmware, same clip.

## 12. Returned-picture path (study, 2026-12-26; code and USB snapshots, not emulated)
- `decode_cc` (`0x71A18`) takes a record index from the result ring at `[0x9D313628]` (21 entries, write +0x54, read +0x60); `0x89E54` copies record `[0x9D31364C]+idx*0x60` (PTS +0xC). Matching is by PTS only, against buffers in state 2; address, spacing and buffer count play no part.
- Silent drops in code: index >= 9, record valid bit clear; codec errors (flag `0x1000`) are never waited on.
- All 7 snapshots: after the first loss **every other submitted frame** (submit numbers 32, 34, 36 / 17, 19, 21 / 41, 43, 45, 47 / 31, 33, 35) gets no result. Cause inferred (weakly): one of two alternating paths inside the codec stops.
- Test: after a failure, read `0x9D313600`-`0x9D313660` and the area from `[0x9D313620]-0x800` (in `UsbRead`), then compare the ring write index with results received (never posted, or dropped by the camera).

## 13. Playback memory map (study, 2026-12-26, partly emulated)
- Region 1 (`0x80000000`, 64 MB): file areas, the four GOP buffers, then areas that move with them; all reached through slot getters. Region 2 (`0xC089B800`, 64 MB): codec work (12 MB at +34), nine display pictures; nothing there moves. No CPU-side overlap or out-of-range address for stock, 6 MB or 4.75 MB buffers. So enlarging the buffers is not shown to break anything on the CPU side.
- `0x888BE` sets the **playback** stream window (`50014158`/`5C`). `0x888E0` sets the **recording** stream window (`50014958`/`5C`): id 95 changed it by mistake; keep it stock. Unit of the size value: unknown.

**Stock firmware read [camera + USB, 2026-12-26]:** installed stock confirmed (buffer size `0x300000` at `0x6E4C4`). State: exit 4, 0 frames sent, a 15-frame GOP of 3,953,857 bytes in buffer 0: a 64 Mbps clip refused by the 3 MB limit, as expected. It was the last clip played, so it says nothing yet about stock-rate clips on stock firmware (DSC_1370, GOPs about 1.5 MB). User reports "fails too"; which clips to be confirmed.

**Stock firmware, new stock-rate clip [camera + USB, 2026-12-26]: playback works.** 5.0 s 1080p30 clip, exit 0, 142 frames sent, GOPs about 1.5 MB (`...-174937-*`). The codec status words at `[0x9D28FC28]+0x1C88`-`0x1C8F` read `00`, against `FF` after every failed run on patched builds. So stock-rate failure on `USBPLAY2` was caused by the firmware (ids 8, 24, 40 or 95), not by camera or card. Next: same kind of clip on `ALLWORKING` (8, 24, 40, no playback patch). Plays -> the playback buffer patches (94/95) broke playback.

**Check of CODEC-ERROR-ROOT-CAUSE.md (2026-12-26).**
1. Its premise that the codec's fixed offsets `0x600000`/`0xB00000`/`0xB60000` cover the GOP buffers is wrong: their base `[0x9D325EEC]` is the codec work area in region 2 (`0xC089B800`; the ring pointer read from the camera is that base + `0x800`), not the GOP buffers in region 1 (`0x80000000`).
2. `FF` in `[0x9D28FC28]+0x1C88`-`0x1C8F` is not proof of a codec error: the stock-firmware run `174756` (64 Mbps clip refused, **0 frames sent to the decoder**) also reads `FF`. The "00 on success, FF after failure" note above is withdrawn as evidence.
Still valid: its proposed test (build with ids 8, 24, 40 only), which is in progress with `ALLWORKING`.

**SUPERSEDED by section 14 (`ALLWORKING` plays normal-rate clips; it fails only 64 Mbps ones):** **ALLWORKING (ids 8, 24, 40) fails playback [user report, 2026-12-26; USB read pending].** So the playback buffer patches (94/95) are not needed for the failure; CODEC-ERROR-ROOT-CAUSE.md's answer is disproven by its own test. Next: one patch at a time, built and file-verified: `ONLY8` `6e319eafa02a8a4820d4498df4873601`, `ONLY24` `c253d623573736ff454a3d963610f4b8`, `ONLY40` `dda96657ca30e651cd77677b1a7c5afd`.

## 14. Playback settled by camera tests (2026-12-26) [user report, plus USB where noted]
- Every firmware tried without the playback patches (stock, `ALLWORKING`, `ONLY40`): **normal-rate clips play, 64 Mbps clips do not.** Patches 8, 24 and 40 do not break playback.
- With patches 94/95 normal clips failed too (`USBPLAY2`, USB-read: lost pictures on a 1.25 MB GOP). **So the buffer patches 94 and 95 broke playback and are Rejected.** Why moved buffers break the decoder is not established.
- 64 Mbps clips do not play because each GOP (4.2-4.5 MB) exceeds the camera's 3 MB playback buffer (section 9; USB read on stock: exit 4, no pictures sent).
- Ways left: (a) lower the bitrate so every GOP fits 3 MB (about 38 Mbps; untested); (b) keep 64 Mbps and play on a computer; (c) research how to give the decoder larger buffers, outcome unknown.

Built: `FPS30` (centred 1:1 1984x924 with 30 fps timing, frame 984 rows), MD5 `9060c473732c6bba05bf232ce9b9ddd7`, emulator-checked, not camera-tested. LOW30C rebuilt from the patch list matches its recorded MD5.

**FPS30 result [camera, 2026-12-26]:** 1080p 24 recorded 195 frames (924-row picture). 1080p 30 recorded exactly 33 clean frames (1.10 s, even spacing) and stopped, as LOW30 and LOW30B did. The 984-row frame length changed nothing, so the sensor-faster-than-recorder theory is wrong. Three different 30 fps timings give the same count: the stop is on the recording side, cause unknown.

**Review of FIX-64MBPS-PLAYBACK.md (2026-12-26).**
- Candidate A (`PLAY64B`, id 95 without `0x888E2`): unlikely to help. `0x888E0` belongs to the other (recording) channel, and `USBPLAY2` lost pictures inside the range the playback window covered.
- Candidate C (shorter frame groups): the recorder ends a video chunk when it holds `[0x9D28A53C]` frames, which is the group length (`0x65686`, `0x65812`) [code]. So a shorter group means a smaller load.
- **A values-only first test exists for 720p60:** `0x63D1A` `LDI:8 #30` -> `#15`. Playback already accepts 15; chunks fall from about 4 MB to about 2 MB, under the stock 3 MB limit, with no playback patch. It also tests whether the decoder copes with 64 Mbps at all.
- 1080p24 needs about 6 frames per group, which playback rejects without changes to a jump table (rule exception).

Recovery study done: see BRICK-SAFETY.md, correction of 2026-12-26. Recovery from a bad main program is not proven.

**30 fps stop: cause found [code, emulator; not camera-tested].** Patch 77 moved 30 fps movies to timing slot 1, and the recorder's frame clock follows the slot (`0x23F280`, table `0x35C5D8`): slot 1 = 25000/1000. The sensor delivers about 30 frames a second and the encoder takes 25, so the queue overflows within about 1 s; 33 frames is the shortest clip the stop path allows at 30 fps (`0x6549A`: at least 1000 ms and a group position rule). Patch 97 (`0x23F2BE` `LDI:8 #5` -> `#2`) gives slot 1 the 30000/1001 clock. `FPS30B` = `FPS30` + 97, MD5 `dfbf3e7334b957527fc146f7ecfb12b5`. Open: whether this pacer is the last to set the timer (inferred).

**64 Mbps playback WORKS at 720p60 [camera, 2026-12-26].** `GOP720` (ids 8, 24, 40, 96): `DSC_1595`, 15 frames per group, largest group 2,095,842 bytes, 64.7 Mbps, plays on the camera. So the decoder handles 64 Mbps; the only blocker was group size against the 3 MB buffer. No playback patch needed.
1080p: 12 frames per group is already the smallest playback accepts, and a group is about 4 MB. It needs 8 frames or fewer (6 keeps the 3-frame pattern), which requires playback to accept a shorter group (beyond values-only).

**FPS30B WORKS [camera, 2026-12-26]: 1:1 1080p 30.** `DSC_1599`: 303 frames, 10.1 s, 30000/1001, no gaps, 63.4 Mbps; the picture (1984x924, stored 1920x1080, so 21% too tall) matches the middle of the photo; exposure steady. 24 fps in the same build also records (222 and 123 frames), also 924 rows. MD5 `dfbf3e7334b957527fc146f7ecfb12b5`.

**Frame group length study (2026-12-26).** Recording needs only `0x63D16` (1080p24 group = chunk = encoder GOP). Playback accepts 12/15/24/30 only; accepting 6 needs a change at `0x6FC6A` plus jump-table entries (`0xD2C60`), beyond values-only. Playback also expects a fixed number of audio samples per chunk (`0x67736`-`0x67860`) and discards others: predicted silent in-camera sound for `GOP720` clips [inference, to confirm with the user], and for any 6-frame 1080p24 clip (not solved).

**Camera, 2026-12-26: the `GOP720` clip played WITH sound.** The silent-audio prediction above is wrong for 720p60 (15-frame chunks), so the audio-count reading is not reliable; whether a 6-frame 1080p clip would have sound is unknown, not predicted.

**Faster row study (2026-12-26, paper and emulator).**
- Full height at 30 fps needs rows of about 578 units (about 209 columns/us). No stock mode runs above 178 (the unused full-width lists, which work for us at 686). Not shown to be a hardware limit.
- FAST1 (574 units): no inconsistency found in what was sent to either chip; its failure cause is unknown. It raised both the sensor link and the chip 2 output at once.
- At 686 units, the smallest stock blanking would give about 947 rows (picture about 1984x932): 8 lines more than `FPS30B`, not worth it.
- A separating test (574 without the wide row, ids 8,24,40,53,54,56,58,60,72,73,74, not built) would tell which side failed; risk: freeze. Even a clean result would not give a centred full-height 30 fps picture, because centring needs the wide output.

Built `FASTNARROW` (574 rows, narrow chip 2 output), MD5 `58e685a405c7a410ad18e8b891062b01`, at the user's request. Not yet camera-tested.

> **Correction 2026-12-26:** "Not yet camera-tested" is out of date: see the next entry (froze, user report).

**FASTNARROW [user report, 2026-12-26]: froze.** 574-unit rows without the wide chip 2 output also fail, so the failure does not depend on the wide row: it is in the fast row timing itself (sensor, chip 2 timing or what follows) [inference]. Faster rows are closed; do not flash ids 72-74 again. 30 fps stays at 924 rows.

> **Correction 2026-12-26:** only 574-unit rows were tried. That faster rows in general are closed is **not proven**; 640 units is untested (freeze risk).

Built `WIDE24` (2240-column view, 1080p 24). Emulator: the recording resize still outputs 1920 x 1080 (ratio 298/256 across), so wider widths add field of view, not recorded pixels. More recorded pixels would need the output and encoder size changed: not studied.

**Wider saved file study (2026-12-26, code and partial emulation).** Codec frame pitch is written through `0x8A974` (register `0x5001410C`) with mask `0x7FF`, so 2048 or more cannot be set; with 64-pixel tiles 1984 is the widest. 1984x1080 would need the recording size table `0x35C700`, many codec and pool immediates, the MOV size and more; where the encoder takes its picture size is not found. Verdict: not worth it (+64 columns). Saved files stay 1920 wide; wider views are squeezed into them.

**80 Mbps test (2026-12-26).** Patch 99 = the 72 `LDI:32` sites of patch 24 set to 80,000,000. `MAIN24_80` MD5 `4de08b0327953c9b48de6c93fa91439b`: file checks passed; differs from `MAIN24` only in those sites and 2 checksum bytes. Not camera-tested. Expected 720p60 group (15 frames) about 2.5 MB against the 3 MB playback buffer (arithmetic). Encoder clamp, card write margin and clip length limit: asked of OpenCode (`docs/BITRATE-80-CHECK.md`), not yet checked.

**80 Mbps result [camera, 2026-12-26]: failed.** `MAIN24_80` clips: DSC_1601 (720p60) video 14.3 Mbps, DSC_1602 (1080p24) 14.5 Mbps; 64 Mbps builds measured 61-65. Group lengths 15 and 12 (patch 96 active). Proven [code]: `0x6A16E` divides the bitrate by 1000 and `0x89F9E` stores it with `STH` (`0x8A064`, codec config +0x1806), 16 bits; 80,000 mod 65,536 = 14,464. Cause of the low bitrate: unknown. That the encoder reads this field as its target is not proven, so no ceiling is proven. `MAIN24_80` records about 14 Mbps: do not use it.

## 2026-12-27: recovery

- [camera] USB read of stock `0x40000`-`0xDFFFF` matched the update file byte for byte; the resident loader `0xE0000`-`0xFFFFF` was read twice, identical.
- [code] Reset goes to the resident loader; it flashes `R830????.BIN` (13,107,200 bytes) when port `0x50000119` bit 2 is 0 or `0xDFFFC` is blank.
- [camera] Movie record drives bit 7 of `0x50000119`. Patch 100 (44 bytes at `0xD5C00`, `0xDFFFC` -> `0x000D5C00`) sends a held button to the loader at `0xE02A0`.
- [camera] 1-byte R830 file: entered the loader, main program intact. Full image: restore succeeded, also after a battery pull mid-write.
- Unknown: why the first restore started without the button held; what drives bit 2.

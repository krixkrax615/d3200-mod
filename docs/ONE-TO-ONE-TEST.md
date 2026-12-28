# Test plan: 1:1 video in stages

> **Correction 2026-12-26:** wherever this file calls table `0x35ECE8` +8 (`0x35ECF0`, `0x35ED5C`, register `0x40010016`) the "start column", that is wrong. PROBE3 showed it moves the crop **down**; the horizontal start is +A (PROBE4). Stage notes are kept as written.

Status: **stage 1 camera-tested 2026-12-25, successful. Stage 2a camera-tested
the same day: not the column setting. Stage 2a-2 found the column setting, but the picture is not usable yet.
**Stage 2c works: true 1:1 video at 1080p 24 fps.**
Stage 1 build: `firmware/D3200_0104_mod-STAGE1.bin`, ids 8, 24, 40, 53, 54, MD5 `ac6478b0b439df23f92bb669bf1db039`. File checks
passed: 0 unexpected bytes, valid CRCs, inverse round-trip equal to stock, boot block untouched. The emulator
results below were repeated on this file's decoded contents.
Background: `FIRMWARE-MAP.md` §6. Method: ids 52 and 53 were camera-confirmed (`SENSOR-COPY-TEST.md`).

1:1 needs every row and every column of a 1920x1080 area. Rows and columns are set in different places,
so they are tested one at a time.

## Result of stage 1 (2026-12-25)
Clips in `103D3200`: `DSC_1541` (1080p 30 fps), `DSC_1542` (720p 60 fps, unchanged list), `DSC_1543` (1080p 24 fps).
- 1080p is stretched tall at both 24 and 30 fps. Colours look normal; no tearing or stripes in the frames viewed.
- `DSC_1542` and `DSC_1543` show the same plants. The best-matching pair of frames gives a height factor of 3.1
  and a width factor of 1.05 (match 0.87; with normal height the best match is 0.55). Relative stretch: about 3.
  Three other frame pairs matched too poorly to use, because the camera or scene had moved.
- Camera-confirmed: register 0x10 is the row step, it works with one-third columns, and reading every row
  runs at 24 and 30 fps. Vertically, 1080p can be 1:1.
- Not checked: 25 fps, long recordings, and the exact scale at pixel level.

## Stage 1: every row, columns unchanged
Change the 1080p sensor list (code 8) in the default settings block. Id 53 makes the camera use it.

| Setting | Stock | Stage 1 | Bytes at mem | Change |
|---|---|---|---|---|
| Row step (register 0x10) | 3 | 1 | `0x2976F5` | `C0` -> `80` |
| First row (0x16, 0x17 low) | 314 | 1446 | `0x2976FE` | `5C 8D E7` |
| Last row (0x17 high, 0x18) | 3707 | 2577 | same three bytes | -> `65 A8 85` |

Four data bytes (Class A), plus id 53 (Class B). Base: ids 8, 24, 40. Id 52 must not be included: it uses the
same three bytes. The change is id 54.

### Why these values
- The sensor still delivers 1131 rows, so the frame size, chip 2 and all later stages stay as they are.
- In nine of the eleven stock lists, with row steps 1, 3 and 5, chip 2 is set to (last - first) / step + 37
  lines, to within one line. The stage 1 values give the same 1168 lines as stock 1080p.
- The window is centred to within one row of the stock window. It starts on an even row and ends on an
  odd one, as in the stock 1080p list and all stock lists with this kind of window, to keep the colour pattern.
- The columns stay at one third, so the row time should not need to change. All frame rates should
  still fit. This is inference.

### Emulator result (`SensorProof.java`, stored copy present)
1080p sends row step 1, rows 1446 to 2577. In 90 cases (capture modes 0, 4 and 5, three settings lists, five
frame rates) only these four bytes differ from stock, and only in mode 4.

### What the clip should look like
Height is magnified 3 times, width is normal: **everything looks stretched tall**. A round object
becomes a tall ellipse. That is the success sign, not a fault. It is not a usable video.

| Result | Meaning |
|---|---|
| Stretched about 3 times in height | Rows are 1:1. Go to stage 2 |
| Normal picture | Register 0x10 is not the row step, or something else overrides it |
| Stretched, with wrong colours or stripes | The row step works, but the colour order or another register must follow it |
| Black, torn, frozen or refused | Another part depends on the row step. Power off, then flash ALLWORKING |

### Steps
1. Keep USB unplugged from the flash until ALLWORKING is back.
2. Place a round object (a plate, a clock) in the middle of the frame, in good light. Use manual focus and
   manual exposure: metering and focus during recording may misread the changed picture.
3. Record 5 to 10 seconds of 1080p at 24 fps, then at 30 fps.
4. Return the card. Restore ALLWORKING.

### Risks
As in test 2 of `SENSOR-COPY-TEST.md`: live view and video use Nikon's default settings instead of the stored
ones, and the worst expected case is a failed recording or a frozen live view. The new combination (row step
1 with one-third columns) does not occur in any stock list, so the sensor's response is unknown.

## Stage 2: every column
Split into small tests. Only stage 2a is designed in full; its result decides the rest.

### Result of stage 2a (2026-12-25): register 0x1D is not the column mode
Clips in `103D3200`: `DSC_1544` (1080p 24 fps), `DSC_1545` (1080p 30 fps), `DSC_1546` (720p 60 fps, unchanged list).
- The picture is still stretched. Best match of `DSC_1545` with the 720p clip: height 2.9, width 1.0 (0.90; best
  with normal height 0.55). The `DSC_1544` pairs matched too poorly to measure, but look the same.
- New: the top 11 to 12 of 1080 rows are black in both 1080p clips. No earlier test clip checked has this.
  So 0x1D appears to set how many rows pass before the picture starts. That is inference. Leave it at 3.

### Result of stage 2a-2 (2026-12-25): register 0x1F bit 0 switches the columns
Clips: `104D3200/DSC_1547` (1080p 24 fps) and `103D3200/DSC_1547` (720p 60 fps, unchanged list). User report: 1080p
30 fps did not start ("recording interrupted") and the camera froze; 24 fps looked cut off and purple.
- **The columns are magnified about 3 times.** Leaf outlines at 9 s against the 720p clip: width factor 2.8 to
  3.0 (match 0.73 and 0.74; best with normal width 0.48 and 0.49). Pairs at 7 s and 12.5 s did not give a
  reliable fit, because the scene had moved. So the sensor now delivers neighbouring columns.
- Only the top half of the picture is filled: lit rows end at 539 of 1080. The rest is black.
- Colours are wrong and bright areas are clipped, with vertical stripes.
Reading (inference): a full-width row does not fit in 22 us, so the sensor needs two row periods for each row and
delivers half the rows. At 30 fps this starves the recorder, which gives up. The colours are wrong because chip 2
registers 0x312 and 0x32E still have the one-third values. Both point to stage 2c.
Risk update: a failed recording can freeze the camera, as seen at 30 fps. Test at 24 fps only from here on.

### Stage 2a-2: register 0x1F bit 0
Build: `firmware/D3200_0104_mod-STAGE2A2.bin`, ids 8, 24, 40, 53, 54, 56, MD5 `278dd649f5420283b070a283e906d478`.
All file checks passed. It differs from the stage 1 build in this one byte and the checksum. In the emulator, only
this byte differs from stage 1 in 90 cases, and only in capture mode 4.

0x1F was set aside before because it follows chip 2 registers 0x312 and 0x32E, taken to mean row time only. That
was a mistake: those values may follow the row time because of the width. List 3 is the check: it was counted as
full-width without evidence, although it shares 0x1F = 0xF8 and the chip 2 values of the one-third lists.
What remains between the unused full-width live-view set (list 5, page-0xF0 list 3) and stage 1 is:
- register 0x1F, 0xF9 against 0xF8. The full-frame photo list 4 also has 0xF9;
- the row time, and eight bytes on page 0xF0. The photo lists keep those eight bytes at the video values, so
  they are not needed for full width.
Test: ids 53 and 54, without id 55, plus register 0x1F 0xF8 -> 0xF9 (mem `0x29770A`, `1F` -> `9F`, Class A, id 56).
The result table of stage 2a applies. If the picture breaks up, the longer row time (2c) is the next suspect.

### Stage 2a: switch the column mode only
Status: **done, see the result above**. Build: `firmware/D3200_0104_mod-STAGE2A.bin`, ids 8, 24, 40,
53, 54, 55, MD5 `b3812b93b7973100ba77b5706adc754f`. All file checks passed; it differs from the stage 1 build in
this one byte and the checksum.

One more data byte (Class A) in the 1080p list, on top of stage 1 (ids 53 and 54):

| Setting | Stage 1 | Stage 2a | Byte at mem `0x297707` |
|---|---|---|---|
| Register 0x1D | 3 | 2 | `C0` -> `40` |

Why this register:
- Besides the row step and the frame-length fields, it is the only page-1 register that separates
  the full-width lists (values 2, 4, 5) from the one-third lists (1, 3). Correlation only, not proven.
- Value 2 comes from list 5, the unused full-width live-view list. The other full-width values belong to
  the photo lists.
- Register 0x1F also differs in list 5, but in all eleven lists it follows the row-time group (chip 2
  registers 0x312 and 0x32E), not the width. The row time does not change here, so it stays at 0xF8.

What is left alone on purpose: chip 2 still takes 2012 columns per row, the row time stays at 22 to 24 us, and
all later stages see the same frame size.

Emulator: 90 cases compared with stage 1. Only this byte differs, and only in capture mode 4.

| Result | Meaning | Next |
|---|---|---|
| Normal proportions, about 3 times closer than 720p | True 1:1. Probably one side of the frame, not the centre | 2b: centre it |
| Still stretched tall | 0x1D is not the column mode, or it needs another register with it | try list 5's other values |
| Stripes, repeated or scrambled picture, wrong colours | The columns changed, but chip 2 must follow | 2c: chip 2 settings |
| Black, frozen or refused | The sensor needs the longer row time or another register | 2c: row time first |

Prediction for the first row of the table (inference): the sensor sends the full row, and chip 2 keeps the first
2012 columns. The rest of the row is cut off by the next one.

Steps: tripod, manual focus and exposure, detail across the whole width of the scene. Without moving the
camera, record 5 to 10 seconds each of 1080p at 24 fps, 1080p at 30 fps and 720p at 60 fps. The 720p clip
uses an unchanged list and shows the full field of view, so it locates and scales the crop.

Risks: as in stage 1. This register combination does not occur in any stock list. Keep USB unplugged from the
flash until ALLWORKING is back.

### Stage 2b: centre the window (first outline, replaced by "Stage 3" at the end)
Candidates: the low part of chip 2 register 0x081 (start?), or the capture block's column start (table
`0x30F4A8`, mode 4, +0x32). Neither unit is known. The second one is in the update image and needs no pointer change.

### Result of stage 2c (2026-12-25): 1:1 video works at 1080p 24 fps
Clips in `105D3200`: `DSC_1548` (1080p 24 fps, 24.4 s) and `DSC_1547` (720p 60 fps, unchanged list).
- Full-height picture, natural colours, natural shapes. In the frames viewed: no black area, stripes or tearing.
- Scale against the 720p clip, four frame pairs: height 2.7 to 2.9, width 3.0 to 3.2 (match 0.70 to 0.81; best with
  normal height 0.44 to 0.49). The search step is 0.1, and focus differs between the clips. Expected: 3.0.
- 585 frames, evenly spaced at 0.0417 s: no dropped frames in the file.
- Fine detail is visible (thin branches, roof tiles).
- Not known: whether the crop is exactly centred (the camera was moving), behaviour in long recordings, noise and
  exposure accuracy, and whether each video pixel is exactly one sensor pixel. The firmware scales
  1984x1116 to 1920x1080 after readout, so about 1.03 sensor pixels per video pixel is expected.
- Still broken in this build: 1080p at 25 and 30 fps. (Earlier notes also named 720p at 25/30 fps and the small size at
  24 fps, but the menu does not offer those.)
- User report: autofocus and auto exposure looked off. See stage 2d.

### Stage 2c: give the row more time (24 fps only)
Status: **camera-tested, successful**. On top of ids 53, 54 and 56: id 57 (data) and id 58 (pointers).
Build: `firmware/D3200_0104_mod-STAGE2C.bin`, ids 8, 24, 40, 53, 54, 56, 57, 58, MD5 `6ce0dda261befe1d7e55a91e69ce0e08`.
All file checks passed. The emulator results below were repeated on this file's decoded contents.

**Only the 24 fps setting is prepared.** The 1080p sensor list is also used by 1080p and 720p at 25 and 30 fps. Those
modes stay broken as in stage 2a-2, and a failed recording froze the camera there. Set 24 fps before the
flash and do not change it until ALLWORKING is back. Do not use the small movie size either: at 24 fps it needs
1376 rows per frame and would get only 1231.

#### Data (Class A), in the default settings block at mem `0x296C00`
| What | Where (block offset) | From | To |
|---|---|---|---|
| Row time, 24 fps, lists 0-2 | +0x1C91, +0x1E4D, +0x2009 (2 bytes each) | 483 / 448 / 483 units | 686 units (33.9 us) |
| Frame length, 24 fps, lists 0-2 | +0xC61, +0xCC1, +0xD21 (2 bytes each) | 1748 / 1885 / 1748 rows | 1231 rows |
| Exposure table, 24 fps, lists 0-2 | +0x2360 + (3, 4, 5) x 0x3C4, 241 entries each | rows for the old timing | rows for the new timing |
| Chip 2 register 0x312, code 8 | +0xA810, word 3 | 0x852 | 0xC91 |
| Chip 2 register 0x32E, code 8 | +0xA810, word 11 | 0x20000 | 0x31000 |

- The frame rate becomes 23.980 fps (stock 23.979 or 23.985). 1131 rows + 37 = 1168, so 63 rows are spare.
- Row time, 0x312 and 0x32E are the values of the unused full-width live-view set (list 5).
- Which of the lists 0-2 the camera uses is unknown, so all three are changed.
- Exposure table: chip 1 register 0x04-0x06 holds the row at which exposure starts, so exposure time =
  (frame length - value) x row time. This fits the stock tables. Without new values, exposures faster than about
  1/70 s would start after the frame has ended. Formula: new = 1231 - (old frame length - old) x old units / 686,
  limited to 5 to 1225. Largest rounding error 7%, at the shortest exposures.
- About 1190 data bytes in total.

#### Pointers (Class B), as in id 53
| Site | Routine | Stock | New |
|---|---|---|---|
| `0x124B36` | exposure | `9F 88 9D 9E 42 94` | `9F 88 00 19 5F 6C` |
| `0x12620C` | chip 2, mode change | `9F 88 9D 9E 42 94` | `9F 88 00 19 5F 6C` |
| `0x1260C6` | chip 2, update | `9F 89 9D 9E 42 94` | `9F 89 00 19 5F 6C` |

Chip 2 then also gets Nikon's default gain values instead of the camera's stored ones, in live view and video.

#### Live view
Outside movie recording the firmware always uses rate slot 2, the 30 fps slot (`0x1DABF6`). The 24 fps slot is
used only when the movie bits are set. So these changes should not affect normal live view.

#### Emulator result (`SensorProof.java`, stored copy present, messages to both chips, 180 cases)
Against stage 2a-2, only the values above change. Timing and exposure change only at rate 0 (24 fps); 0x312 and
0x32E only for code 8. 1080p at 24 fps gets 1231 rows per frame, step 1, rows 1446 to 2577, 686 units.

| Result at 1080p 24 fps | Meaning |
|---|---|
| Full-height picture, normal shapes, about 3 times closer than stock | **True 1:1.** Then centre it (2b) |
| Full height, wrong colours or stripes | Timing works; more chip 2 values must follow |
| Still half height | The row needs even more time, or the row time is set elsewhere too |
| Recording stops or the camera freezes | Switch off (battery out if needed), then flash ALLWORKING |

Not covered: eight bytes on page 0xF0 also differ in the unused set. The photo lists read the full width without them,
so they are left alone.

Steps: set the movie size to 1080p 24 fps **with ALLWORKING installed**, record a short clip for comparison, flash the
test, then record 1080p 24 fps from the same position. No other movie mode.

## Stage 2d: safe menu choices and correct exposure
Status: **built and checked, not flashed**. On top of stage 2c: id 59 (exposure table) and id 60 (menu).
Build: `firmware/D3200_0104_mod-STAGE2D.bin`, ids 8, 24, 40, 53, 54, 56, 57, 58, 59, 60, MD5
`089fc1893120d4684640a2dde9259bd1`. All file checks passed. It differs from the stage 2c build in 33 table
bytes, 4 menu bytes and the checksum. The emulator results below were repeated on this file's decoded contents.

> **Correction 2026-12-26:** stage 2d was flashed later; see "Result of stages 2d and 2e".

### Which menu choices can break
The movie menu offers eight choices. Only two reach the 1:1 sensor list at a rate that is not prepared: 1080p 30 (NTSC)
and 1080p 25 (PAL). 720p at 24, 25 or 30 fps and the small size at 24 fps, named as risks earlier, are not in the menu.

### Fix 1 (Class B): 1080p 30 and 1080p 25 store 24 fps instead
Each handler passes the frame rate to the setter `0x11D0C4` as an 8-bit value. There are two copies of the handler.
| Site | Choice | Stock | New |
|---|---|---|---|
| `0x39B142`, `0x429954` | 1080p 30 | `C1 E4` (30) | `C1 84` (24) |
| `0x39B284`, `0x429A96` | 1080p 25 | `C1 94` (25) | `C1 84` (24) |

The camera then behaves as if 1080p 24 had been chosen, in the recorder too. The menu may still say 30 or 25.
Emulator (`MenuProof.java`): in both handlers these two choices give 1080p, 24 fps, timing slot 0. The other choices
are unchanged.

Not covered: the fix acts when a choice is made. A 1080p 30 or 25 setting stored before the flash stays. So choose
1080p again after the flash. The same applies after a menu reset or a change between NTSC and PAL. Setting the rate over
USB is not covered either.

### Fix 2 (Class A): the anti-flicker exposure table
User report on stage 2c: autofocus and auto exposure looked off.
Cause found for the exposure: shutter speeds 1/25, 1/30, 1/50, 1/60, 1/100 and 1/120 s use a second table (block +0x9FB0, 32
bytes per rate and list) that stage 2c left at the old timing. For list 1:
| Shutter | Real exposure in stage 2c | After the fix |
|---|---|---|
| 1/100, 1/120 | start row after the end of the frame, not valid | 9.99 ms, 8.30 ms |
| 1/50 | 8.4 ms | 19.99 ms |
| 1/60 | 3.3 ms | 16.63 ms |
| 1/30 | 28.8 ms | 33.30 ms |

So auto exposure got a wrong result whenever it used one of these speeds. That fits the unsteady brightness in `DSC_1548`
(28 quick brightness steps, against 4 in the stage 1 clip), though that clip also has more camera movement.
Fix: the same formula as in stage 2c, for entries 3 to 5 (72 data bytes at most). Emulator: all six speeds are within
0.02 ms of stock at 24 fps. The 30 fps slot is unchanged.

### Autofocus: cause traced, not fixed (disassembly only)
**The focus area is not misplaced.** An earlier note here suspected that. `0x1D47E6` places the area as a fraction of the
picture (position x output size / image size), so it covers the same spot that the box covers on the screen.

**The focus timing is wrong in 1:1.** `0x1D4E5C`, `0x1D4E88` (and twins `0x1D5C48`, `0x1D5C6A`) calculate when the rows of
the focus area were exposed:
  start = frame time + first row x C - exposure time;  end = frame time + last row x C
C is the constant `0x1BA6` / 256 = 27.65 ticks per row. At 1.25 MHz that is 22.12 us, the normal video row time. The
exposure times in table `0x31D51C` fit the same 1.25 MHz clock. In 1:1 a row takes 33.88 us, so for a centred area the
times are about 6 to 8 ms too early. The lens moves during that time, so contrast values are matched with the wrong lens
position. That can cause hunting. The effect on the camera is inference.

Why it is not a simple fix:
- C is shared by all live-view and video modes. Changing it to 0x2A58 for 1:1 would spoil autofocus everywhere else.
- The start time can be corrected for 24 fps only, through table `0x31D51C`, rate 3 (Class A, 313 entries), exact only for
  one height in the picture. The end time uses no table, so it would stay wrong.
- Both times are packed into a record at `0x9D264058` with the contrast values and sent over a serial link (message 0x3D, 76
  bytes) to the camera's second processor. How it uses them is unknown, so the effect of correcting only one is unknown.
  Its program is the other image in the update file (`a830m010300.bin`, block 0). The safety rules forbid changing it.

Also: at 1:1 any focus error covers three times as many pixels, so focus looks less exact even when autofocus works as usual.

Until this is fixed: focus before recording, or use manual focus.

## Result of stages 2d and 2e (2026-12-25)
Clip: `106D3200/DSC_1547.MOV`, 1080p 24 fps, 38.8 s, 930 frames, build STAGE2E, hand-held, moving between subjects.
- Recording ran without a stop. Picture full and colours natural in the frames viewed.
- **Exposure: steady in the calm parts.** Centre brightness stayed at 29 to 30 for the first 2 s of 7.0-9.4 s, and at 101
  to 107 during 36.3-38.7 s. The steadiest comparable part of the stage 2c clip (21.0-24.2 s) moved between 40 and 88. The
  scenes differ, so this supports the fix but does not prove it.
- **Autofocus: finds and holds focus in this clip.** Leaves, distant branches, screen text and a desk were each reached
  during one recording. Sharpness stayed level for 1 to 2 s at a time (for example 19.8 to 20.5 at 13.4-14.7 s). It is
  not known which part comes from the exposure fix and which from id 61, or how it compares with stock.
- The indoor part is noisy. At 1:1 the sensor noise is not averaged over neighbouring pixels.
- **Not tested or not known:** the 1/50 against 1/60 s comparison, and the menu fix. There is only one clip, and it does not
  show which menu choice was used.
- User's impression of autofocus with this build: "Good now".

## Stage 2e: partial autofocus timing fix
Status: **camera-tested once, see the result above**. On top of stage 2d: id 61.
Build: `firmware/D3200_0104_mod-STAGE2E.bin`, ids 8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, MD5
`7c482372e25c5033551426aae6a9f8c2`. All file checks passed. It differs from the stage 2d build in 891 bytes of the
focus table and the checksum. The emulator results below were repeated on this file's decoded contents.

Change (Class A): table `0x31D51C`, rate 3 (24 fps), 313 entries of 4 bytes at mem `0x31E3C8`; 891 bytes differ. Each
exposure time is reduced by 486 rows x (33.88 - 22.12 us) = 5.71 ms, which moves the start time later by that amount.
Row 486 is the start of a centred focus area, 168 rows high. Entries for exposures under about 1.9 ms are reduced less, so
that the start stays at least 0.5 ms before the end. With the stage 2d menu fix, 24 fps means 1:1, so no other
mode uses these entries.

Emulator (`FocusTimeProof.java`, centred area):
| Exposure | Start now | Start corrected | True start | End now | True end |
|---|---|---|---|---|---|
| 1/50 s | -8.92 ms | -3.20 ms | -3.20 ms | 14.47 ms | 22.16 ms |
| 1/100 s | 0.93 ms | 6.64 ms | 6.64 ms | 14.47 ms | 22.16 ms |
| 1/250 s | 6.86 ms | 12.57 ms | 12.57 ms | 14.47 ms | 22.16 ms |
| 1/1000 s | 9.78 ms | 13.97 ms | 15.49 ms | 14.47 ms | 22.16 ms |
The 30 fps entries are unchanged.

Limits: the end time stays 7.7 ms early, because it uses only the shared constant. The start is exact only for a focus
area in the middle of the height. If the second processor uses the middle of both times, about 40% of the error is removed;
if it uses only the start, nearly all; if only the end, none. So this may help, but it is not a full fix.

Test together with stage 2d: exposure and focus can be judged separately, and it saves one flash. Compare
autofocus on a still subject with clear detail, centre focus point, 1/50 or 1/100 s: does it settle, and is the result sharp?

## Stage 3: centre the 1:1 crop (ids 68 to 70, camera-tested 2026-12-26: 1080p failed)
Build: `firmware/D3200_0104_mod-CENTRE1.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 68, 69, 70, MD5 `1e54c9b00d859d1103ccc195edbce380`.
Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock. Against
STAGE2E only 18 value bytes and the 2-byte checksum differ. The build matches the emulated design.

**Measured: the crop comes from the left edge of the sensor, not the centre.** The first frame of a cropped clip was located inside the
last frames of the 720p clip recorded just before it.

| Clip pair | Match | Crop starts across | Centred would be | Down | Centred would be |
|---|---|---|---|---|---|
| DSC_1551 (720p), DSC_1552 (wide A, same readout) | 0.96 to 0.99 | about 0% | 31% | 36 to 40% | 34% |
| 105D3200: DSC_1547 (720p), DSC_1548 (stage 2c) | 0.91 | about 0% | 34% | 27 to 32% | 34% |

Height is about centred. The camera was not fixed, so a few percent are uncertain. The 0% against 31 to 34% is not.

Cause: chip 2 passes only the first 2012 columns of each row, and the picture engine starts at column 7. No start column was found in
the chip 2 settings. So chip 2 must pass more columns, and the engine must start later.

| What | Where | STAGE2E | Centred |
|---|---|---|---|
| Chip 2 width, 2012 pairs | geometry entry 3, words 1, 4, 6, 31, 33, 38 | 1006 pairs | `0817DC00 09A187DE 09C7DC00 280013EE 2E87F600 0867F600` |
| Engine start column | `0x35ECF0`, `0x35ED5C` | 7 | 2019 |
| Incoming row length (Class B, shared with live view and 720p) | `0x1DBB84` | `0x800` | `0xFE0` |

The picture stays 1984x1116, so no picture size, slot or resize changes. Emulator against STAGE2E: chip 2 changes only in 1080p, the
engine start only on paths 2 and 5, and the row length everywhere. The stored raw frame is unchanged.

Unknown until tested on the camera:
1. Whether live view and 720p accept a row length of 4064 with a real row of 2012 columns.
2. Whether the engine drops the columns before its start, or stores them. If it stores them, its apparent 2304-column row memory
   (`WIDER-VIDEO.md`) overflows and the picture is damaged.
3. Autofocus and exposure still measure the left part of the sensor in this first test. If the picture is right, their column
   starts must move as well (`0x30FD48`, `0x310306`).

**On the camera:** first watch live view for a minute, then record 720p for 10 s with an object exactly in the middle of the frame. Without
moving the camera, record 1080p 24 for 10 s. Then a RAW photo and playback.

| Result | Meaning | Next |
|---|---|---|
| Live view dark, broken or frozen | It does not accept the longer row | Remove the battery, flash ALLWORKING; find a way to change 1080p only |
| Object in the middle of the 1080p picture, picture clean | Centred. | Move focus and exposure to the centre |
| Clean, but still the left edge | The start column is not used here | Trace the start column |
| Repeats, bands or shifted colours | The skipped columns are stored, or something else overflows | Measure where the damage starts |
| Recording interrupted or freeze | Too many columns per row for a stage | Remove the battery, flash ALLWORKING |

### Result of stage 3 (2026-12-26)
- **1080p stopped with an error and the camera froze** (user report). No 1080p clip was saved. ALLWORKING is back on the card.
- **720p works with the longer row length.** DSC_1554 (720p 60, 3.9 s) plays through and looks normal. Live view worked well enough to
  record it. So the shared value `0x1DBB84` can be raised to 4064 without harming them.
- Not known: which of the other changes failed. Suspects: 2012 pairs through chip 2 with the 1080p settings, or an engine start
  at column 2019 (2019 + 1992 = 4011, far beyond the apparent 2304-column row memory). Inference: the second is more likely, because
  the unused stock list 5 sends full rows with the same chip 2 timing, but nothing in stock starts the video engine that late.

**New find: chip 2 seems to have its own start column.** Its registers look like a 12-bit count and an 8-bit start:

| Setting | 0x082 rows: count, start | Capture table: row pairs, start | 0x081 columns: count, start |
|---|---|---|---|
| Photo | 2010, 17 | (start 17 and 18 in table `0x30ED78`) | 3018, 1 |
| Live view | 669, 6 | 670, 6 and 7 | 1006, 0 |
| 1080p | 566, 5 | 566, 6 | 1006, 0 |
| 720p | 342, 5 | 342, 5 | 1006, 0 |

The rows match the capture tables, so the low byte of 0x081 is very likely the start column, in pairs. 0x09C has the same form.
The byte ends at 255 pairs = 510 columns. A centred crop needs about 2012 columns, so this moves the crop a quarter of the way.
It changes nothing in the engine, the row length or live view, which makes it a low-risk test of the idea.

### Next: stage 3b, chip 2 start column (outline, not built)
STAGE2E plus 0x081 `0813EE00` to `0813EEF0` and 0x09C `09C3EE00` to `09C3EEF0` (entry 3): start at pair 240 = column 480.
Expected if right: the crop starts about 8% across instead of 0%. For the rest of the way: engine start up to about 300, if the row
memory explanation is right, or stage 3c below.

### Search for a column window in the sensor (2026-12-26, tables)
**None found.** All page-1 lists (codes 0 to 10) were compared. Between lists, only these registers change: row count, frame length,
row step (0x10), first and last row (0x16 to 0x18), and 0x11, 0x1D, 0x1F, 0x20 with a few small values. None looks like a column
position. The four "small window" lists (codes 0 to 3) only limit the rows. The meaning of 0x11 and 0x20 and of the constant pages
0xF0 and 0xF3 is unknown, so a hidden column window cannot be ruled out.

### Stage 3c, move the capture window (ids 68, 70, 71, camera-tested 2026-12-26: clean, but not centred)
Build: `firmware/D3200_0104_mod-CENTRE2.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 68, 70, 71, MD5 `0d03140df78a2ea26f833743065df87f`.
Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock. Against
STAGE2E only 22 value bytes and the 2-byte checksum differ. The build is identical to the emulated design.

Nikon's unused crop mode (state 1, table `0x30ED78`) picks its columns in the **capture table**: 6080-column rows come in, and 2048
columns are kept from column 303, 591 or 1263. Stage 3 moved the start of the picture engine instead.

Whether the engine is fed from the capture window is unknown. If it is, stage 3 had to fail: the engine waited for columns 2019 to
4011 of a 2048-column window. The wide A result (picture data ends at column 2048) fits this as well, because the window and
the row length were both 2048.

| What | Where | STAGE2E | Stage 3c |
|---|---|---|---|
| Chip 2 width, 2012 pairs | as in stage 3 (id 68) | 1006 pairs | 2012 pairs |
| Incoming row length | `0x1DBB84` (id 70) | `0x800` | `0xFE0` |
| Capture start column, modes 4 and 7 | `0x30F64A`, `0x30F64C`, `0x30F75E`, `0x30F760` | 7 | 2019 |
| Engine start column | `0x35ECF0`, `0x35ED5C` | 7 | 7 (not changed) |

Emulator against STAGE2E: the engine setup is identical; the capture block changes only its start column in 1080p, plus the row length.

| 1080p result | Meaning |
|---|---|
| Clean and centred | The engine is fed from the capture window. Done, apart from focus and exposure |
| Clean, still the left edge | The engine reads the row directly. Chip 2 and the row length are fine; the late engine start was the fault |
| Error or freeze | 2012 pairs through chip 2 with the 1080p settings is the fault |

### Result of stage 3c (2026-12-26): clean 1:1 video from about the centre
**CORRECTION (same day): wrong. The crop did not move.** See "Result of stage 5". The positions below came from frames recorded after the
camera had been turned, so they say nothing about the crop. The conclusion about the capture window below is wrong too.

Clips in `107D3200`: DSC_1554 (1080p 24, 7.4 s), then DSC_1555 (720p 60, 11.9 s).
- **Records normally.** 177 frames, evenly spaced, no freeze. No bands, repeats or damaged edges, and no shift between
  brightness and colour.
- **The crop moved.** Located in the 720p clip, six frame pairs, match 0.94 to 0.99: it starts 21, 29, 30, 30, 30 and 33% across, 24 to 36%
  down. Centred would be 34% and 34%. The same method gave 0% before. The camera moved between the clips, so the last few percent
  are open. A clip pair from a fixed camera would settle it.
- **So the picture engine is fed from the capture window** (inference from this result and the failure of stage 3). Id 69 was the fault in stage 3.
- For wide video this means that the 2048-column limit is the window width in table `0x30F4A8`, not only the row length.
- Not tested: a RAW photo, playback and long recordings with this build.

### User report and follow-up (2026-12-26)
The user reports: 1080p 24 works, but looks much too blurry and the rolling shutter is too strong; 1080p 30 cannot be chosen, it goes
back to 24. The last point is id 60 working as designed, because 30 fps froze the camera in stage 2a-2.

**Focus and exposure areas need no change** (tables, inference). This corrects the earlier note. In the unused crop mode (state 1,
mode 4) the capture window starts at column 303 instead of 7. The exposure offset for it is the same, -33 (`0x31BAB2` and
`0x31BADA`, mode 4), and the start column of channel `0x4000D400` is 15 for every window position, 7 to 1263. So both seem to
count from the capture window, and moved with it in stage 3c. The stage 3 note about moving `0x30FD48` and `0x310306` is dropped.

> **Correction 2026-12-26:** disproved for exposure: moving the capture window did not fix it, moving grid `0x310306` did (PROBE8, PROBE9). For focus areas this is **not proven**; would prove it: an off-centre focus-point test on `CENTRED`.

**The blur is not in the readout.** Frame 122 of DSC_1554 is sharp to about 2 pixels at the rim of the cup (steepest edges: 62% of
the step in one pixel down, 32% across). Most other frames are soft. What remains is focus, camera movement and subject
movement, all shown about 3 times larger than in normal video because of the crop. Which one dominates is not known.

**Rolling shutter.** Row time 33.88 us against 22.12 us, and the picture is 3 times closer. At the same pan the slant is about 4.6
times that of normal 1080p (3 x 1.53). Fewer rows would not reduce the slant, only a shorter row time would.

| Row time | Units | Picture readout | Slant against stock | 30 fps |
|---|---|---|---|---|
| Now | 686 | 38.3 ms | 4.6 x | no |
| Fastest needed for 30 fps | 578 | 32.3 ms | 3.9 x | yes, 1131 + 37 rows |
| Stock video | 448 | 25.0 ms | 3.0 x | half the rows were missing in stage 2a-2 |

## Stage 4: a faster row, 574 units (ids 72 to 74, camera-tested 2026-12-26: failed)
Build: `firmware/D3200_0104_mod-FAST1.bin`, ids 8, 24, 40, 53, 54, 56, 58, 60, 68, 70, 71, 72, 73, 74, MD5
`7476abb6d9291d808b7416e135736efc`. Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0
identical to stock. The build is identical to the emulated design.

**Question:** does the sensor deliver complete full-width rows in 28.35 us instead of 33.88 us? If yes, 30 fps becomes possible and
the rolling shutter gets 16% weaker (slant 3.8 instead of 4.6 times stock). Unknown until tested.

**Why 574.** Nikon's two video row times and the chip 2 register 0x32E share one step size, 14 units:

| | Steps | Row time | 0x32E | 0x312 |
|---|---|---|---|---|
| Stock 1080p, list 1 | 32 | 448 units | `0x20000` | `0x852` |
| Full width now | 49 | 686 units | `0x31000` | `0xC91` |
| **Stage 4** | **41** | **574 units** | `0x29000` | `0xA91` |

0x312 is close to 0x32E / 64 + 81 in both stock sets, which gives `0xA91`. 41 steps is the largest number that still allows 30 fps
(1177 rows per frame, 1168 needed). That the values in between work is inference.

**First test at 24 fps**, on top of CENTRE2. The failed fast row time of stage 2a-2 still recorded at 24 fps; only 30 fps froze.

| What | Where (block offset) | Now | Stage 4 |
|---|---|---|---|
| Row time, 24 fps, lists 0-2 | +0x1C91, +0x1E4D, +0x2009 | 686 | 574 |
| Frame length, 24 fps, lists 0-2 | +0xC61, +0xCC1, +0xD21 | 1231 | 1471 |
| Exposure tables, 24 fps | +0x2EAC (3 x 0x3C4), +0xA010 (96 bytes) | for 686 | same formulas, for 574 |
| Chip 2 0x312, 0x32E, code 8 | +0xA81C, +0xA83C | `0xC91`, `0x31000` | `0xA91`, `0x29000` |
| Focus start times, 24 fps | `0x31E3C8`, 313 entries | 7143 ticks earlier | 3783 ticks earlier |

All values are Class A. 1816 bytes differ from CENTRE2. Ids 72, 73 and 74 replace ids 57, 59 and 61.

**Check of the method:** the same formulas with 686 units reproduce ids 57, 59 and 61 exactly.

**Emulator against CENTRE2:** 23.983 fps. The timing values change only at 24 fps, and the chip 2 values only for 1080p. The
anti-flicker shutter times stay within 0.03 ms of the present ones. Picture engine, capture block and 30 fps focus times are
unchanged. The emulator does not model the sensor, so it cannot answer the question.

| 1080p 24 result | Meaning | Next |
|---|---|---|
| Clean, full height | The sensor is fast enough | Prepare the 30 fps slot the same way |
| Half height, missing rows or wrong colours | Too fast | Try a slower step (45 steps, 630 units). That helps the rolling shutter by 8% only; 30 fps needs about 947 rows |
| Error or freeze | Too fast for a later stage | Remove the battery, flash ALLWORKING; stay at 686 |

### Result of stage 4 (2026-12-26): failed
User report: "recording interrupted", then the camera froze. No 1080p clip was saved. DSC_1556 (720p 60, 9.8 s) plays through.
ALLWORKING is back on the card. The test does not show which of two things was too fast:

| Setup | Row time | Sensor, full width | Chip 2 output |
|---|---|---|---|
| Photo | 43.6 us | 69 pairs/us | 69 pairs/us |
| Stage 2e, left-edge crop: works | 33.9 us | 89 | 30 |
| Stage 3c, centred crop: works | 33.9 us | 89 | 59 |
| **Stage 4: froze** | 28.3 us | 106 | **71** |

1. **The sensor.** In stage 2a-2 it delivered only half the rows when the row time was too short. The same would starve the recorder here.
2. **Chip 2.** It has to pass 2012 column pairs per row to reach the centre, which is faster than any stock mode that is in use.

Fast rows with the left-edge crop (35 pairs/us) would separate the two. If chip 2 is the limit, its start column (0x081, about 240 pairs)
would lower the rate to about 62 pairs/us for a centred crop. Each such test can freeze the camera, and the gain is small: slant 3.8
instead of 4.6 times stock.

**30 fps without a faster row:** 947 rows fit at 686 units. A picture of about 1984x928 (2.14:1) could therefore run at 30 fps with the row
time that works. It needs its own row window, picture tables and 30 fps timing. Rolling shutter slant would stay at 4.6. Not designed.

## Stage 5: 1:1 at 30 fps with fewer rows (ids 75 to 77, camera-tested 2026-12-26: 24 fps works, 30 fps fails)
Build: `firmware/D3200_0104_mod-LOW30.bin`, ids 8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 71, 75, 76, 77, MD5
`0968fa3870c3e3e40c7330967b0f7f0d`. Ids 75 and 77 replace ids 54 and 60. Checked: 0 unexpected bytes, both checksums valid, undoing the
patches gives the stock file, block 0 identical to stock. The build is identical to the emulated design.

Base: CENTRE2. The row time stays at 686 units, which works. At 30 fps only 985 rows fit in a frame, so the picture gets lower:
**1984x924** instead of 1984x1116, centred. It is stored as 1920x1080 and looks 21% too tall. In editing, set the height to 894 (1920x894,
2.15:1). Rolling shutter slant stays at 4.6 times stock.

### Frame-rate slot
Live view always uses timing slot 2 (30 fps), and so did movies at 30 fps. Changing slot 2 would break live view. But the two get
their slot number at different places in `0x1DABF6`. The movie value at `0x1DAC44` can point to slot 1 (25 fps) instead. Slot 1
then gets the 1:1 timing for 30 fps. Consequences for the menu:
- 1080p 30 records at 30 fps again. 1080p 24 stays. 1080p 25 (PAL) still stores 24 (part of id 60).
- The small movie size also uses the 30 or 25 fps slot and would break. Its menu choice stores 720p 60 (NTSC) or 720p 50 (PAL) instead.

### Values (offsets in the settings block at `0x296C00` unless given as an address)
| What | Where | CENTRE2 | Stage 5 |
|---|---|---|---|
| Sensor rows, list 8 | +0xAFE | 1446 to 2577 | 1542 to 2481 (939 rows) |
| Chip 2 rows, entry 3, words 2, 3, 5, 22, 32, 34, 39 | +0xB70C on | 566 pairs | 470 pairs |
| Capture row pairs, modes 4, 7 | `0x30F4A8` table, +0x3C, +0x3E | 566 | 470 |
| Focus image rows, index 8 | `0x30FE76`, `0x30FEDE` | 544 | 448 |
| Exposure grid row step, modes 4, 7 | `0x310306` table, +4, +14 | 60 | 48 |
| Focus position heights | `0x32019A`, `0x3201A6`, `0x3201AA`, `0x314AF6` | 1116, 1120 | 924, 928 |
| Picture stage rows, preview ratios | `0x35ECE8` table, paths 2, 5 | 1120, 1126, 398, 796 | 928, 934, 329, 659 |
| Picture height, colour offset | `0x35D738` table, paths 2, 5 | 1116, `0x21E800` | 924, `0x1C1800` |
| Slot 1 row time, frame length, lists 0-2 | +0x1CB6, +0xC69 and the next lists | stock 25 fps | 686 units, 985 rows |
| Slot 1 exposure tables | +0x2360 index 6-8, +0x9FB0 index 6-8 | stock 25 fps | same formulas as ids 57 and 59 |
| Movie 30 fps slot (Class B) | `0x1DAC44` | 2 | 1 |
| Menu (Class B) | `0x39B142`, `0x39B230` on, `0x39B358` on, and the second menu copy | see id 60 | see above |

1317 bytes differ from CENTRE2.

### Emulator
29.968 fps with 46 blank rows (smallest in stock video: 37). 24 fps keeps its timing and gets the same lower picture. The recording resize
reads 1980x919 of 1984x924 and writes 1920x1080, enlarging the height by 17%; stock 720p also enlarges the height, by 8%. No job reads
outside its picture. Live view and 720p at 60 and 50 fps are unchanged. All menu choices end in a prepared slot.

### Unknown or accepted
- Whether chip 2, capture and the picture stage accept the lower height. All heights were scaled together, but chip 2 word 32 is a fit
  to the stock sets, not a known formula.
- What reads the focus image, and whether it expects 544 rows.
- Exposure may be up to a third of a stop too bright, if the camera adds up the grid cells instead of averaging them.
- Autofocus times are not corrected for 30 fps (about 4 to 5 ms early, as before id 61). At 24 fps they are about 1 ms off.
- Playback on the camera, and the monitor picture during recording, will also look too tall.

### Test order, one flash
1. Before flashing, choose 1080p 24 in the menu. 2. After flashing, choose it again and record 1080p 24. If it fails, stop.
3. Only if that clip records normally, choose 1080p 30 and record.

| Result | Meaning |
|---|---|
| 24 works, 30 works | Done: 1:1 at both rates |
| 24 works, 30 fails | The heights are right; the slot or its timing is not |
| 24 fails | One of the heights is wrong; back to CENTRE2 |

### Result of stage 5 (2026-12-26)
User report: 30 fps failed, and neither rate is centred. Clips in `108D3200`: DSC_1556 (1080p 30, 1.1 s), DSC_1557 (1080p 24, 8.3 s).

**Heights: right.** Both clips show a full, clean 924-row picture. 24 fps has 198 evenly spaced frames.

**30 fps: starts, then stops.** 33 clean frames, none repeated, evenly spaced, then the recording ended. So the sensor, the timing and the
picture stage can run at 30 fps for at least a second. What stops it is unknown.
The user reports that the camera did not freeze; it only stopped recording.

**Likely cause (found later the same day):** chip 2 register `0x302` (rows + 37) still said 1168 while a 30 fps frame has 985 rows. See
`RECORDING-FLOW.md`. Not yet tested.

**Centring: failed, also in stage 3c.** First frames, before the user turns the camera, located in 720p clips of the same scene:

| Clip | Match | Crop starts across | Centred would be |
|---|---|---|---|
| Stage 5, 30 fps, three references | 0.99 to 1.00 | -2 to 0% | 34% |
| Stage 5, 24 fps, three references | 0.99 to 1.00 | -1 to 0% | 34% |
| Stage 3c, two references | 1.00 | 0 to 2% | 33 to 34% |

The scene is also telling: both clips open on the box at the far left of the room view, and then the camera swings to the cup.

**What this means (inference):** the picture stage takes the row directly, from its own start column 7. The capture window only sets the
stored raw frame. So the start of the picture stage has to move, but 2019 froze the camera (stage 3). Ways left:
1. Chip 2 start column (0x081 and 0x09C, up to 255 pairs = 510 columns): crop at 8%. Nothing after chip 2 changes, so low risk.
2. A smaller start in the picture stage. The largest value that works is unknown (between 7 and 2019).
Together they may or may not reach 33%.

**Method rule:** measure the crop position only on the first frame, or with a fixed camera.

## Stage 6: small shift with the chip 2 start column (id 78, camera-tested 2026-12-26: does not move the crop)
Build: `firmware/D3200_0104_mod-SHIFT1.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 78, MD5 `0d9f02ab3682ed8e6dd65c69107a8845`. Checked:
0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock.

**Question:** does chip 2 have a start column, and does the recorded picture follow it?

Base STAGE2E. Chip 2 starts at column pair 240 instead of 0 and still sends 1006 pairs, so every later stage gets rows of the same length.
Six words of geometry entry 3: `0813EEF0 09A184E0 09C3EEF0 2800126F 2E84F800 0864F800`. The rule for these words is in `FIRMWARE-MAP.md`; it
reproduces all four stock video sets and five of the six photo words.

**Emulator:** picture stage and capture block are identical to STAGE2E. Chip 2 messages change only in 1080p.

**On the camera:** fixed camera. Record 720p first, then 1080p 24 without touching anything. The position is measured on the first frame.

| Crop starts at | Meaning | Next |
|---|---|---|
| about 8% | The start column works | Go up to 255 pairs, then try a small start in the picture stage as well |
| 0% | Not a start column, or it is ignored in video | Only the picture stage is left |
| Damaged picture or colours | The words do not fit together | Compare with the photo set again |

### Result of stage 6 (2026-12-26): the crop does not move
Clips in `108D3200`: DSC_1558 (1080p 24, 6.9 s), DSC_1560 (720p 60, 3.7 s), and the RAW photo DSC_1559. No error and no freeze.
- **A pale purple band covers the left 23% of the picture.** It ends at chip 2 column 479, and the start value was column 480. So the
  field really is a column start, in pairs.
- **The columns before the start still arrive.** They show the scene, but with raised black and low contrast (green: 0.35 x normal + 88).
  So chip 2 starts its processing there; it does not cut there.
- **The crop still starts at the left edge.** The right edge of the box lies at 6.4% of the full width if the crop starts at 0. In the 720p
  clip it is at 7.2%. A crop moved by 480 columns would give 14.3%. The camera was moved during the clip, so only the first frame was used.

**What is left for centring:** only the start column of the picture stage (`0x35ECF0`, `0x35ED5C`). 7 works and 2019 froze the camera. Values
in between are untested. If the 2304-column row memory is real and comes before the start column, the limit is about 300 columns (5%).

## Stage 7: picture stage starts halfway (ids 79 to 81, built 2026-12-26, not flashed)
Build: `firmware/D3200_0104_mod-HALF1.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 79, 80, 81, MD5 `b010fac2a6d31875705268df1c4be18d`. Checked:
0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock.

| What | STAGE2E | Stage 7 | Stage 3 (froze) |
|---|---|---|---|
| Picture stage start column | 7 | 1031 | 2019 |
| Chip 2 pairs per row | 1006 | 1518 | 2012 |
| Incoming row length | 2048 | 3072 | 4064 |

The margins between the three values are the stock ones (1031 + 1992 + 13 = 3036 = 2 x 1518; 3036 + 36 = 3072). Capture table: stock.

**Why halfway.** Two explanations for the freeze at 2019 (both inference):
1. **Time per row.** The picture stage waits for its start column, then needs its fixed time per row (4566 clocks, `0x400101D0`). Starting too
   late, it would run into the next row. Then a halfway start can work.
2. **Row memory of 2304 columns.** Then 1031 + 1992 is too long as well. In wide A such an overflow damaged the picture but did not freeze.

**On the camera:** 720p first, then 1080p 24 without moving the camera. The position is measured on the first frame.

| 1080p result | Meaning | Next |
|---|---|---|
| Clean, crop starts at about 17% | Explanation 1 | Try a later start, up to 2019 |
| Repeats or bands | Explanation 2 | Centring is not possible with values; stop |
| Error or freeze | The start column cannot move far | Stop |

### Stage 7, first attempt (2026-12-26): not valid, the old build was still running
DSC_1562 (1080p 24, 3.4 s, `108D3200`) shows the same purple band as stage 6, ending at the same output column (450). That band comes from the chip 2
start value 240 of id 78. The stage 7 build has 0 there. So the camera most likely still had SHIFT1 installed, although the card held
HALF1. The clip says nothing about stage 7. Repeat the flash and the test.

## Stage 5b: 30 fps with the chip 2 row count corrected (id 82, camera-tested 2026-12-26: no change)
Build: `firmware/D3200_0104_mod-LOW30B.bin`, ids 8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 71, 75, 76, 77, 82, MD5 `fd114affc409b7ebaa6c419abddcbf91`.
Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock. Against LOW30
only the row count and the checksum differ. In the emulator only chip 2 register `0x302` changes (1168 to 976), in all 1080p messages.

Ids 68, 70 and 71 stay in although they do not move the crop, so that this differs from LOW30 in one value only.

The gap between 976 and the 985-row frame is 9 rows. The smallest gap in stock is 22. Whether 9 is enough is unknown.

| Result | Meaning |
|---|---|
| 24 and 30 record 10 s | The row count was the cause; 1:1 at both rates |
| 30 stops after about a second again | Another cause, or the 9-row gap is too small |
| 30 runs clearly longer but stops | Partly the cause; look at the gap and the processor load |
| 24 fails | The row count must not be changed this way; back to LOW30 |

### Result of stage 5b (2026-12-26): no change
Clips in `108D3200`: DSC_1563 (720p 60, 8.9 s), DSC_1564 (1080p 24, 9.4 s, 225 frames), DSC_1565 (1080p 30, 1.1 s, **33 frames**).
The build was installed: the purple band of SHIFT1 is gone, and 30 fps can be chosen. User report: still not centred (expected, this
build does not move the crop).

- **The chip 2 row count was not the cause.** 30 fps stops after exactly 33 frames in both builds, with no repeated or damaged frame.
- The same count twice points to a fixed check, not to a random overload: for example a test after one second (30 frames plus the frames
  still in the pipeline), or a frame counter. Key frames are 15 frames apart, so it also ends just after the second group. [inference]
- Not yet examined: what the recorder checks once per second or per group, and everything else that reads the timing slot number.

## Stage 8: picture stage start 519 (id 83 with ids 79 and 81, camera-tested 2026-12-26: failed)
Build: `firmware/D3200_0104_mod-SHIFT2.bin`, ids 8, 24, 40, 53, 54, 56 to 61, 79, 81, 83, MD5 `d7e3485c784c6f77a287432c7e743420`. Checked:
0 unexpected bytes, both checksums valid, undoing the patches gives the stock file, block 0 identical to stock. Against STAGE2E only 9
value bytes and the checksum differ. Replaces stage 7 (HALF1), which was never run and may freeze.

Chip 2 sends 1518 pairs (3036 columns), the incoming row length is 3072, the picture stage starts at 519. Reason for 519: the unit of the
start is unknown (`RECORDING-FLOW.md`). In columns the picture ends at 2511, in pairs at 3030; both are inside the 3036-column row.

Emulator against STAGE2E: only the stage start (paths 2 and 5), the six chip 2 width words (1080p only) and the row length change.

**On the camera:** fixed camera, detail on the left side. 720p, then 1080p 24, then 720p again, without moving. Measure the first frame.

| Crop starts at | Meaning | Next |
|---|---|---|
| about 8% | Start counts single columns | The freeze at 2019 had another cause; try larger starts step by step |
| about 17% | Start counts pairs | Centre needs start 1009 with 2012 pairs (ends 4010 of 4024) |
| 0% | The start is not used this way in video | Centring by values is closed |
| Damage, error or freeze | A limit lies below this start | Centring by values is closed |

### Result of stage 8 (2026-12-26): failed
User report: "recording interrupted for both". No new file on the card. Which two modes are meant, and whether the camera froze, is not
yet known. ALLWORKING is back on the card.

Start 519 fails as 2019 did. The values that work are 7 (1:1) and 6 (stock 720p). So the picture stage start cannot be moved by hundreds
of columns, whatever its unit. With the capture window (stage 3c) and the chip 2 start (stage 6) ruled out as well:

**Withdrawn the same night, see `KNOWLEDGE-MAP.md`:** this result is ambiguous (three values changed at once), and chip 2's output
start has not been tested. Earlier text: centring the 1:1 picture by value changes is closed. Every setting found that could move it has been tried. What remains would need
changed program flow (for example video from the stored raw frame), which the safety rule forbids.

If 720p was one of the two failed modes, ids 79 or 81 also harm 720p in this combination; with ids 68 and 70 it had worked.

## Stage 9: chip 2 output-start probes (ids 85 and 86 with id 68, built 2026-12-26 night, not flashed)
Build: `firmware/D3200_0104_mod-PROBE1.bin`, MD5 `e02c73908abd038e68c0385dac6de9cb`. Checked: 0 unexpected bytes, both checksums valid, undoing the patches gives the
stock file, block 0 identical to stock. Against STAGE2E: 15 value bytes and the checksum. Emulator: only chip 2 messages change, in 1080p
(the six width words of id 68 and `0x085`) and in 720p (`0x086`). Picture stage and capture block are identical to STAGE2E.

Why: chip 2 gets `0x085`, `0x086`, `0x087` in a message of their own. `0x086` and `0x087` hold the last column pair and the last row pair it
sends. A start for that output window has never been found; it is the only place left before the picture stage where columns could be
chosen. If it works, engine, capture block, exposure and focus all follow, and nothing shared with live view changes.

| 1080p 24 result | Meaning |
|---|---|
| Clean, crop starts at about 33% | `0x085` high part is the output start. **Centred.** |
| Clean, crop at 0% | `0x085` high part does nothing. Rows longer than `D106` are ignored, as in wide A |
| Rows missing, shifted down, or recording interrupted | `0x085` is a row start or something else |

| 720p result | Meaning |
|---|---|
| Picture moved left by about 3%, dark strip at the right | low byte of `0x086` is the output start (range 0 to 255 pairs) |
| Unchanged | it is not |

## Stage 5c: 30 fps with the sensor faster than the recorder (id 84, built 2026-12-26 night, not flashed)
Build: `firmware/D3200_0104_mod-LOW30C.bin`, MD5 `7f4641375103dd562c2213ba57c13432`. Same checks passed. Against LOW30B only the 30 fps frame length (985 to 984) and
its exposure tables differ. Emulator: 686 units x 984 rows = 29.9989 fps; 24 fps, live view and 720p unchanged.

Why: all 15 stock timing sets run 11 to 653 ppm faster than the recorder's nominal rate. LOW30 ran 52 ppm slower at 30 fps and stopped after
33 frames twice. Risk: 8 spare rows per frame (984 - 976); stock has at least 22.

Wide video (`WIDER-VIDEO.md`) is paused: the user asked on 2026-12-26 to focus on the 1:1 readout.

**PROBE1 result [camera, 2026-12-26]:** 1080p 24 recorded normally (237 frames). Measured on the first frame against a photo from the same position: the crop starts at photo column -6 (centred would be 2016), so it is still at the left edge. The only change is a 13-pixel black strip on the left of the clip. Chip 2 register `0x085` (high field) is therefore not the output start. No 720p clip was recorded, so the `0x086` half of the probe is still untested.

**PROBE3** result [camera, 2026-12-26]: 1080p 24 recorded normally (180 frames, clip DSC_1570), no error. Same scene and same measuring settings as PROBE1: crop start moved from photo column -6 to +18 (about +24, expected +32; measuring error is a few columns). First build where the crop moved. Side effect: clip rows 1029-1079 are black in every frame (51 rows at the bottom); cause unknown. 720p (clip DSC_1569) is normal.

PROBE3 re-measured [camera + emulator, 2026-12-26]: the crop moved **down about 61 rows** and right about 25 columns (lamp edge and lamp lines, each clip against its own photo). Only register `0x40010016` changed (table `0x35ECE8` +8: 7 to 39, +32). So that field is very likely the **vertical** start in row pairs, not the column start [inference, strong]: 32 pairs = 64 rows, and the rows that run past the end of the frame are the black band (clip rows 1029-1079). This would also explain the failures with 519 and 2019 (past the last row). The column start is then very likely the next field, +A (value 10, register `0x40010018`), never changed so far. The 25-column move is unexplained (possibly the camera moved between photo and clip).
Proposed PROBE4: STAGE2E plus +A 10 to 1014 (`0x35ECF2`, `0x35ED5E`). Inside the 4024-column row whether the unit is columns or pairs. Pairs: crop starts near column 2000 (centred = 2016). Columns: near 1000.

**PROBE4 result [camera, 2026-12-26]:** 1080p 24 recorded (177 frames, DSC_1573). Crop start moved from photo column about -13 to **1004** (centred = 2016): table +A (register `0x40010018`) is the horizontal start, in single columns. The right half is magenta: STAGE2E chip 2 sends only 2012 columns, so the picture ends at clip column about 998. The PROBE4 size check assumed a 4024-column row (ids 68, 70), which this build did not include. Next: STAGE2E + ids 68, 70 + +A = 2026.

**PROBE5 result [camera, 2026-12-26]: 1:1 is centred.** 1080p 24 recorded (156 frames, DSC_1575), no magenta, no black rows. Measured inside the same-scene 720p clip (full view, DSC_1574): crop starts at column 2008, row 1152 (33.4% across, 34.0% down; centred = 33.5% / 33.5%), match 0.99. 720p is normal. Not yet checked: autofocus, exposure, photos and NEF with this build, long recording.

**PROBE5 daily check [camera, 2026-12-26]:** clip DSC_1577 (12 s, 1080p 24). Autofocus reached sharp focus during recording. **Auto exposure did not follow after record was pressed** (user report): pointed at a window, the picture stayed blown out for the rest of the clip (mean brightness about 180 to 240 against 115 indoors). Not known: mode dial position, whether 720p or a stock-size 1080p build behaves the same, and whether STAGE2E had the same fault. No photo and no long clip yet.

**Exposure comparison [camera, 2026-12-26], PROBE5, aperture priority:** 720p (DSC_1578) adjusts after record: mean brightness rises to 172 at the window and settles to about 85 within 2 s. 1080p 1:1 (DSC_1577) does not. So the fault belongs to the 1080p 1:1 mode. It may date from before PROBE5: earlier 1:1 builds never had a controlled exposure test. Next: the same window pan with STAGE2E (same 1:1 stages, narrow row, no position change).

**STAGE2E exposure test [camera, 2026-12-26]:** clip DSC_1580 rises to 204 at the window and settles near 101: auto exposure works in 1080p 1:1 (left edge, as expected for this build). So one of the PROBE5 additions breaks it: ids 68 (wide chip 2 row), 70 (row length 4064, but 720p on PROBE5 had it and exposure worked) or 90 (picture stage start). Next test: STAGE2E + 68 + 70 without 90.

**PROBE6 exposure test [camera, 2026-12-26]:** clip DSC_1584: brightness comes down at the window (mean 149 to 102, window detail kept). Auto exposure works with the wide row (ids 68, 70). So id 90 (picture stage horizontal start 2014), the centring value itself, is what stops auto exposure in PROBE5. Why is unknown; next: find in the code what reads the start or meters from the picture stage.

**Trace: why the centring start stops auto exposure (2026-12-26).** [code] The picture stage setup (`0x52BD2`) copies table +A straight to register `0x40010018`; the other two readers of the table (`0x52EB8`, `0x532E8` which reads only the width) do not use it elsewhere. So no other software value depends on the start: the effect is inside the hardware. The exposure statistics hardware was not identified. [guess, weak] It may count only pixels within the input width (+C, 1992, register `0x40010048`) measured from the start of the row; with the picture at columns 2014 to 3998 there would be no overlap. Test idea: PROBE5 plus +C = 4006 (`0x35ECF4`, `0x35ED60`), inside the 4024-column row. Not built.

**PROBE7 result [camera, 2026-12-26]:** 1080p 24 records (DSC_1585) but the left half of the frame is magenta. So table +C = 4006 damages the picture; the guess about exposure statistics is not supported and exposure could not be judged. Id 91 Rejected. Do not flash PROBE7 again.

**PROBE8 result [camera, 2026-12-26]:** clip DSC_1587: at the window the brightness stays at 188 to 243 for about 5 s; the wall reads 111 before and after. Exposure does not follow. So moving the capture window (id 71) does not move the exposure grid, or the grid is not the cause. PROBE9 (grid column 2063) put on the card next.

**PROBE9 result [camera, 2026-12-26]: auto exposure works with the centred crop.** Clip DSC_1588 (12.3 s, 1080p 24, aperture priority): at the window the mean brightness falls from 233 to about 125 within about 1.5 s and the view outside is visible; on the dark side it rises from 29 to 107. So the grid counts the incoming sensor row, and the exposure grid position was the cause of the fault in PROBE5. Final build with the exact grid column 2051: CENTRED (id 93), MD5 `eb64de3216c00de6e26939f3cae4311a`, not yet flashed.

**FPS30 result [camera, 2026-12-26]:** 1080p 24 recorded 195 frames (924-row picture). 1080p 30 recorded exactly 33 clean frames (1.10 s, even spacing) and stopped, as LOW30 and LOW30B did. The 984-row frame length changed nothing, so the sensor-faster-than-recorder theory is wrong. Three different 30 fps timings give the same count: the stop is on the recording side, cause unknown.

**FPS30B WORKS [camera, 2026-12-26]: 1:1 1080p 30.** `DSC_1599`: 303 frames, 10.1 s, 30000/1001, no gaps, 63.4 Mbps; the picture (1984x924, stored 1920x1080, so 21% too tall) matches the middle of the photo; exposure steady. 24 fps in the same build also records (222 and 123 frames), also 924 rows. MD5 `dfbf3e7334b957527fc146f7ecfb12b5`.

**FASTNARROW [user report, 2026-12-26]: froze.** 574-unit rows without the wide chip 2 output also fail, so the failure does not depend on the wide row: it is in the fast row timing itself (sensor, chip 2 timing or what follows) [inference]. Faster rows are closed; do not flash ids 72-74 again. 30 fps stays at 924 rows.

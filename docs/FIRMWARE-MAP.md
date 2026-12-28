# Nikon D3200 firmware 1.04 - the video pipeline knowledge base

Built from full disassembly (d3200-b1-full.asm, 49.8MB) + emulator experiments (ChainProof, 13 modes).
Address convention: ghidra_addr = mem + 0x4FFC0000; decoded-image offset = mem - 0x40000 = patch file_offset.

## 1. Memory map
- ROM code+data: 0x00040000-0x00CA0000 (the decoded image b830104a.bin)
- Settings block (EEPROM-backed): 0x9D264xxx (the lossless flag at 0x9D264599; the window rect at 0x9D2644D9+)
- Window table (runtime): 0x9D24ABC8 - 7 slots x 0x32 bytes ((w,h) at +0/+2; scales 0x100 at +4/+6)
- Mode records (runtime-built): 0x9D9E585C (stride 0x16), 0x9D9E589E (stride 0x18), 0x9D9E57C2 (stride 0x0E)
- Channel object: 0x9D1BBE04 (assembled from settings fragment 0x9D2644D9 + the window table + 0x9D94C87E)
- Video session pointer: 0x9D24B0D8
- Kernel context/tables: 0x9D295500-0x9D295A00

## 2. The hardware
- HDMI interface: 0x40050000. Named by the log strings inside the functions that write it:
    0x1C5CD0 (regs 0x100/0x102) = HdmiIF_SetInputColorSpace; 0x1C5DB8 (regs 0x50-0x5A) =
    HdmiIF_SetGainOffset. The 0x9D9E585C/0x9D9E589E "mode records" feed these functions.
- 0x6F000000-0x6F00C02C: written by the raw-capture modules (0x129762-0x1299F4, 0x1D359A+).
    Function not established. Earlier notes called it the sensor's I2C; nothing found supports that.
- Watchdog: 0x5000010C; misc hardware: 0x68000800-0x680065xx
- Kernel syscalls: INT #0x40 (command in R12). The command meanings are unknown.
- 0x30B11C is NOT a syscall table. It is the jump table of the HDMI task's message handler
    (used at 0x1BD536); 0x1BD7CA and 0x1BD974 log as HdmiTask_OnMessage_*, 0x1BFD6A as
    HdmiTask_SourceClock_*.

## 3. The chains
### the window (the FOV) chain - PARTIALLY MAPPED
  settings 0x9D2644D9 (the (x,y,w,h) rect) -> the template -> the window table 0x9D24ABC8
    -> ??? -> the sensor readout
  The link "mode records -> 0x4005xxxx" in earlier versions was wrong: that is HDMI output.

### the 0x6F008000 driver (0x129762+)
  the mode byte (obj+0x1A9) -> the index table 0x30EAC0 -> the register table 0x2815A8
    -> 0x6F00801C/8020/8024
  the timing rows 0x281488 (stride 0x18) -> 0x6F008008-0x6F00C02C. The rows checked are identical and
  contain 6080 (the NEF raw width) and 9120 (6080 px x 12 bits, in bytes): stills-sized capture.

### the crop path (the firmware's own 1:1 math)
  0x233096: (6016,3384) -> the centred (1920,1080) [emulator-proven, mode H].
  Gate 0x232C86: obj+0x4FCA == 4 or 7 -> path A (no crop); else -> path B (the crop).
  Attempt 7 forced path B (the gate flip proven) -> NO FOV change -> the crop path
  does not reach the record (it serves another consumer).

## 4. The failed attempts (the lessons)
 41-43: the display-path windows -> playback broke, no FOV (the display ≠ the record).
 44: the ROM size-records + the lookup keys -> playback broke (the key miss), no FOV.
 45: the window table force -> proven in the emulator; no FOV alone.
 46: the shared wrapper retarget -> the display broke (the shared function).
 47: the wrapper call-site arg -> no FOV (the wrong call site).
 48: the crop gate -> no-op (the retarget byte matched the compare).
 49: the crop gate (the guaranteed flip) -> no FOV (the crop path ≠ the record).
 50: the regs 0x40050100/02 -> no FOV. These are the HDMI input colour space, not a window.
 51: the regs 0x40050050-0x5A -> no FOV. These are the HDMI gain/offset, not a window.
 Rule check: 48 and 49 edit only immediates, but their purpose is to change which branch the
      gate takes. BRICK-SAFETY.md §0 forbids that. Do not reuse the technique.

## 5. The open questions (the FOV control)
 1. THE CAPTURE MODE (traced 2026-12-25; disassembly only, nothing camera-tested).
    0x1C4438 -> 0x1C3A74 returns a mode number 0-9 from four inputs: a flag (obj+0xEC bit 1,
    taken to be "movie"), a 2-bit option that the code forces to 0 at 0x1C3A7E, the size code
    (obj+0x0A >> 5) and a byte compared with 30 (obj+0x03, taken to be the frame rate).
      flag 0                          -> mode 0 (live view)
      flag 1, size 0/1, rate <= 30    -> mode 4
      flag 1, size 0/1, rate > 30     -> mode 5
      flag 1, size 2                  -> mode 6
      modes 1-3 and 7-9 need the forced-off option, so this function never returns them.
      0x1C4438 returns 6 directly when the high nibble of 0x68006013 is 0, 4 or 7.
    The mode picks rows in the capture table 0x310306 and in the raw conversion at 0x524C4
    (tables 0x35D648 and 0x35D800):
      mode 0/6: raw row 3072 bytes (2048 px x 12 bits), input 1994x1338 -> output 1984x1322
      mode 4:   raw row 3072 bytes, input 1994x1130 -> output 1984x1116
      mode 5:   raw row 3072 bytes, input 1994x682  -> output 1984x670
    CONSEQUENCE (inference): in mode 4 the raw frame is already about 1/3 of the sensor in each
    direction (3 x 1984 = 5952, 3 x 1116 = 3348). The detail is gone before any window or crop
    code runs, so no change after this point can give 1:1. Only the sensor's own readout can.
    The sensor readout that produces this is decoded in section 6.
 2. What 0x6F000000-0x6F00C02C is.
 Ruled out: everything at 0x40050000 (HDMI), including 0x40050088/0x8C.

## 6. The sensor programming (found 2026-12-25; disassembly and table decoding only)
CAMERA-CONFIRMED (2026-12-25, SENSOR-COPY-TEST.md): the row window (chip 1 registers 0x16-0x18), list 8
for 1080p 24 and 30 fps, the row step (0x10; ONE-TO-ONE-TEST.md), and that the camera uses a stored flash
copy, which id 53 bypasses. Everything else here
is not camera-tested. "Fits" means the decoded value reproduces a frame size
or frame-rate ratio that was already known from other code.

### the path
  0x1DAC52 turns the capture mode into a readout state (table 0x320ED0), stored in 0x68006012.
  0x124AE6 turns the state into a code (table 0x281330), stored in 0x9D1E53D1.
  0x1259E2 (start) and 0x125C32 (mode change) send that code's registers over two serial ports:
    chip 1, port 0x80, sender 0x19F326: byte registers. Taken to be the image sensor.
    chip 2, port 0x70, sender 0x19F498/0x19F3E0: 32-bit words, 12-bit address + 20-bit value.
      Taken to be the chip that receives or digitises the sensor output.
  capture mode 0 -> code 6 (live view); mode 4 -> code 8 (1080p, up to 30 fps); mode 5 -> code 9.

### where the values live
  All lists sit in one settings block; its RAM address is in 0x9D9E4294 (0x9D979D64).
  At start-up the block is copied from flash 0xD40000, or 0xD60000, if the marker "ENDM" is at
  +0x186EC. Only if both markers are missing does the firmware use its own default at 0x296C00.
  0xD40000 is outside the update image. WARNING: if the camera has a flash copy, editing the
  default at 0x296C00 changes nothing. Whether this camera has one, and whether its values equal
  the default, is unknown. All values below are from the default.
  0x19600C writes the active block to flash, and 0x195F62 restores the default and writes that. The
  only callers found are USB command handlers (0x2073FA in the handler of 0xFC32, and 0x2072E0).
  Test plan: SENSOR-COPY-TEST.md.

### chip 1, page 1 (block +0x6E0, 0x80 bytes per code)
  Addresses and data are stored bit-reversed. Un-reversed, the addresses run 0x01-0x2A without a gap.
    0x10             row step: 1 = every row, 3 = every third row, 5 = every fifth row
    0x16, 0x17 low   first row (12 bits)
    0x17 high, 0x18  last row (12 bits)
    0x04-0x06        a row count, always a little below 0x07-0x09; meaning unknown
    0x07-0x09        frame length in rows; replaced per frame rate from the list at +0xC60
  code  step  first  last   rows read  known raw rows
   6     3      2    4019     1339       1338
   8     3    314    3707     1131       1130   (1080p)
   9     5    304    3719      683        682
   5     1      0    4023     4024       full frame; what uses this list is unknown
  Codes 0-3 read a small centred window with step 1: rows 1756-2271 (0, 2, 3) and 1884-2143 (1).
  So a centred window with no row skipping is already present in stock values. Purpose unknown.
  Frame lengths in list 1 (1885, 1808, 1508, 904, 754) fit 24/25/30/50/60 fps at 22.1 us per row.

### the row time (chip 1, page 0xF0: block +0xD80 photo, +0x1230 live view/video, 0x190 per list)
  The low 12 bits of the first value are the row time in units of 1/20.25 MHz (49.4 ns). This is
  inferred from the fit: units x frame length gives all ten video frame rates to within 0.1%.
    video lists 0-2 (every 3rd or 5th row, 1/3 of the columns): 448-483 units = 22.1-23.9 us
    photo lists 0-2 (every row, full width):                    882-917 units = 43.6-45.3 us
    video lists 3-4: 686 units = 33.9 us. No code found that selects them.
  Lists 3-4 appear to belong with page 1 code 5 (every row, 0-4023, frame length 4216), which is also
  never selected: together they give 7.00 fps. This looks like an unused full-width video mode. That
  pairing is inference, and nothing shows that it works on this camera.

### chip 2 (block +0xB368, 0x134 bytes per entry; codes 6-10 use entries 1-5)
  Registers 0x081, 0x09C (columns) and 0x082 (rows) look like a 12-bit count and an 8-bit start (2026-12-26, tables only).
  Camera test (id 78): the column start is not a crop. Columns before it still arrive, but unprocessed (pale, low contrast).
  Support: 0x09B = row start + count in all five stock sets. With start s and W pairs: 0x09A = 0x18000 + W + s + 2, 0x280 =
    0x1000 + (W + s + 1) / 2, 0x2E8 = (W + s + 26)<<8, and 0x086 the same (3 more in the photo set). The photo set uses s = 1.
  Register 0x081 fits a width, 0x083 a height, both per half (value x 2):
    entry 0: 6036 x 4054 (full); entry 1: 2012 x 1350; entry 3: 2012 x 1142 (1080p); entry 4: 2012 x 694

### what this means for 1:1
  Rows: supported by the evidence. Step 1 and a centred window of any height are plain values.
  Columns: two controls, neither camera-tested.
    1. Where columns are dropped: before the main processor, because chip 2 is already set to 2012
       columns. In chip 1 page 1, apart from the frame-length fields, only two registers separate the
       full-width lists (codes 0-5) from the 1/3-width lists (codes 6-10): 0x10, the row step, and
       0x1D (2, 4 or 5 against 1 or 3). Camera test: 0x1D is NOT it (it adds black rows at the
       top). Camera test: 0x1F bit 0 IS it (0xF9 = every column), but it needs a longer row time. The width of codes 0-3 was assumed, not shown. See ONE-TO-ONE-TEST.md.
    2. Where a crop can be made: the main processor's capture block at 0x4000D200/D300.
         +0x42 row start, +0x44 column start, +0x4C rows / 2, +0x4E columns kept, +0x50 bytes per row
       +0x44 is read as the column start because it stays the same between most 3:2 and 16:9 rows
       that differ in +0x42. Exception: state 1, modes 0 and 4. The units of both starts are unknown.
       Rows come from tables of 0x5C bytes per capture mode in the update image itself, not in the
       settings block: 0x30F4A8 (normal), 0x30F110, and 0x30ED78 (readout state 1).
    Readout state 1 looks like an unused 1:1 mode: 0x1DBB96 sets a 6080-column line for it, and its
    table keeps 2048 columns from starts 7, 303, 591 or 1263. The 1080p row (mode 4) keeps 2048
    columns x 1132 rows, the same size as normal 1080p, so later stages would see an unchanged frame
    size. 0x1DAC52 never returns state 1. Whether any of these starts is centred is unknown.
  Speed: a 1080p window needs 1131 rows plus blanking (the smallest blanking in stock video is 37).
    Rows available per frame:     24 fps   25 fps   30 fps
      photo row time, 43.6 us       957      918      766    too slow at every rate
      unused lists 3-4, 33.9 us    1231     1180      984    fits 24 and 25, not 30
    30 fps needs 28.6 us or less. No full-width list is that fast; whether the sensor can do it is unknown.
    So 1:1 at 24/25 fps depends on the unused lists working. Only a camera test can show that.
  Patching: chip 1, chip 2 and the capture tables (section 5) must all agree on the frame size.
    The flash copy above must also be dealt with before any value change can take effect.

> **Correction 2026-12-26:** the capture block does not feed the video: moving its window changed nothing on screen (camera). It is not where a video crop can be made.

### added 2026-12-25 (code, tables and emulator; not camera-tested)
  Chip 2 width: entries 1-4 follow one formula, W = column pairs (stock 1006). Words 0x081 = W<<8, 0x09A = 0x18000 + W + 2,
    0x09C = W<<8, 0x280 = 0x1000 + W/2, 0x2E8 and 0x086 = (W + 26)<<8. Entry 0 (photos, and code 5) uses W = 3018, with a few
    other words different as well.
  0x4000D106 (0x1DBB84) looks like the length of the incoming row, not the columns kept: state 1 has 6080 there and keeps 2048.
  Raw frames: slots of 0x2E86A00 bytes (48.8 MB) from 0x80000000, table 0x287B34, 8 slots (0x137796). A 1080p raw frame uses
    3.5 MB of its slot. The value 0x3ED000 at 0x184512 belongs to an image-file size table, not to these slots.
  Emulator: tools/fr-harness/CaptureProof.java.
  Picture engine (0x4001xxxx): photos run in blocks (block size in 0x1C/0x1E, 256 columns for 6016x4000 pictures), video runs whole
    rows (block size 0, mode 4 in 0x0E). Camera clips of a 2432-wide picture wrap at column 2304 (repeat 256 earlier), so the
    whole-row mode seems limited to 2304 columns. Details: docs/WIDER-VIDEO.md, "The two width limits".

> **Correction 2026-12-26:** the 2304-column limit is withdrawn (`KNOWLEDGE-MAP.md`: misread of a smear).

## 7. The user's constraints
- The values-only rule (no opcodes/registers/compare/boot changes) - the bytes comply in every build,
  but ids 48/49 broke the no-branch-change part in effect (see §4).
- The camera: the video only (the stills/live-view side effects acceptable).
- The playback issue: at 64 Mbps each GOP exceeds the 3,145,728-byte limit of the playback reader (KNOWLEDGE-MAP.md section 9).

> **Correction 2026-12-26:** "the bytes comply in every build" is wrong. Archived builds contain the blocked id 9 trampoline, and ids 94/95 change compare outcomes (user-approved exception).

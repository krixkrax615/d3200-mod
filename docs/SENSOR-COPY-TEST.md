# Test plan: which copy of the sensor settings does the camera use?

Status: **test 1 done on 2026-12-25: the window did not move.** **Test 2 done the same
day: the window moved by 97 lines, as predicted.** Background: `FIRMWARE-MAP.md` §6.

Test 1 build: `firmware/D3200_0104_mod-SENSORTEST1.bin`, ids 8, 24, 40, 52, MD5 `eebba2d01b61e5187c2d96ef84d83582`.
- File checks passed: 0 unexpected bytes, valid CRCs, inverse round-trip equal to stock, boot block
  untouched. It differs from ALLWORKING in the three data bytes and the block checksum only.
- Emulator (`tools/fr-harness/SensorProof.java`, run on this file's decoded contents): with blank flash,
  capture mode 4 sends rows 14 to 3407 and modes 0, 5 and 6 are unchanged. With a stored copy in
  flash, mode 4 sends the stock rows 314 to 3707.
- Not proven: that 1080p recording uses capture mode 4, that the serial chip acts on these registers
  as decoded, and the start-up loader `0x1977F8` itself (its twin `0x195D5A` was run instead).

## Result of test 1 (2026-12-25)
The user flashed SENSORTEST1 and reported no visible change. One new clip was on the card
(`103D3200/DSC_1539.MOV`, 1080p 30 fps); the 720p control clip was not recorded.

Measurement without the control: the fixed noise pattern of the sensor was compared between this clip
and four earlier 1080p clips. A moved window moves that pattern by about 97 lines.
- Test clip against each earlier clip: one sharp match at shift (0, 0), 62 to 89 standard deviations.
- Earlier clips against each other: the same, 74 to 115.
- No match at any other shift in any pair (next best 5.5 or less).

So the 1080p window did not move. This assumes the clip was recorded after the flash, as reported.
It means either that the camera uses a stored settings copy, or that the decoding or the assumed
1080p list is wrong. Test 1 cannot tell these apart.

## The question
The firmware file holds a default copy of the sensor settings. At start-up the firmware prefers a
stored copy in flash at `0xD40000` or `0xD60000`, if one is there. Update files do not contain that
area. If this camera has a stored copy, editing the default copy does nothing.

Inference: a stored copy is likely, because the firmware has commands that write one. Test 1 may
therefore well show no change. That is still a useful result.

## Test 1: move the 1080p window (data only)
Change three data bytes (Class A) in the default copy, in the sensor list used only for the 1080p mode
(code 8). The window moves by 300 sensor rows and keeps its size.

| | Stock | Test |
|---|---|---|
| First sensor row | 314 | 14 |
| Last sensor row | 3707 | 3407 |
| Bytes at mem `0x2976FE` (block1 offset `0x2576FE`) | `5C 8D E7` | `70 0F 2B` |

- Rows 14 to 3407 lie inside the range that live view already reads (2 to 4019).
- 300 is a multiple of 6, so the row step and the colour pattern stay aligned.
- Frame size, frame rate and row time do not change. No code byte changes.
- Base build: the known-good ids 8, 24, 40 plus this one change.

### Risks
- Expected worst case: a badly framed or failed 1080p recording. Power off, then flash ALLWORKING.
- A few bright dots may appear in 1080p, because bad-pixel correction may expect the stock window.
- The start-up code copies these bytes without checking their values; no checksum was found in it.
- The firmware can write its active settings to flash permanently (`0x19600C`, `0x195F62`). The only
  callers found are two USB command handlers. Command `0xFC32` is confirmed for the first; the number
  for the second was not traced. **Keep USB unplugged for the whole test. Read the card in a card reader.**

### Before flashing
1. `patch-firmware.js` and `verify-image.py` pass: 0 unexpected bytes, valid CRCs, inverse round-trip
   equal to the stock MD5.
2. The emulator runs the list formatter `0x126492` on the patched image and shows the new rows.
3. The user approves the flash.

### Steps on the camera
1. Tripod, manual focus, a still scene with clear detail near the top and bottom edges.
2. With the current firmware, record 5 seconds at 1080p, then 5 seconds at 720p **60 fps**
   (50 fps if the camera is set to PAL). Do not move the camera.
3. Flash the test build. Set the camera up on the same scene.
4. Record the same two clips.
5. Remove the card and read both pairs in a card reader.
6. Flash ALLWORKING again.

The 720p 60 fps clip is the control. It uses another sensor list (code 9), which is unchanged. 720p at
24, 25 or 30 fps cannot be the control, because it uses the 1080p list.

### Reading the result
Compare the 1080p clip with the 720p clip from the same firmware. This cancels small tripod movement.

| Result | Meaning |
|---|---|
| 1080p picture moved up or down by about 97 of its 1080 lines (9%); 720p did not | The default copy is in use, and these registers control the recorded view |
| Nothing moved | Either a stored copy is in use, or the decoding is wrong. Go to test 2 |
| Both moved equally | The camera was moved. Repeat |
| 1080p is black, torn or refused | The list is in use, but something else depends on the window |

## Test 2: ignore the stored copy, without touching start-up
Status: **camera-tested 2026-12-25, successful**.

Result: `103D3200/DSC_1540.MOV` (1080p 30 fps, 426 frames) against three earlier 1080p clips. The
sensor's noise pattern matches at a shift of 97 lines and 0 columns, 79 to 96 standard deviations. At
shift 0 there is no match (below 2). The prediction, made before the test, was about 97 lines.
- Camera-confirmed: chip 1 is the sensor (or controls its readout), registers 0x16-0x18 are the first and
  last row, list 8 is used for 1080p 30 fps, and value-only changes can control it.
- Together with test 1: the camera uses a stored settings copy, and id 53 bypasses it.
- Not tested: other frame rates, the row step, the columns, the row time, and 1:1 itself.


Build: `firmware/D3200_0104_mod-SENSORTEST2.bin`, ids 8, 24, 40, 52, 53, MD5 `0f5db540579dccae809a6a1946fb4c34`.
File checks passed: 0 unexpected bytes, valid CRCs, inverse round-trip equal to stock, boot block
untouched. The emulator results below were repeated on this file's decoded contents.

The first design changed the start-up loader `0x1977F8`. It is dropped: that code runs at every
start-up and copies by DMA, which the emulator cannot run, and recovery from a failed start is unproven.

### The change
Two routines send the live-view and video settings to chip 1: `0x1259E2` (start) and `0x125C32` (mode
change). Each loads the address of a pointer to the settings block. Test 2 gives them the address
`0x195F6C` instead. That aligned word already holds `0x00296C00`, the address of the default copy.

| Site | Stock | Test | Class |
|---|---|---|---|
| `0x1259F8` | `9F 88 9D 9E 42 94` | `9F 88 00 19 5F 6C` | B |
| `0x125C50` | `9F 88 9D 9E 42 94` | `9F 88 00 19 5F 6C` | B |
| `0x2976FE` (id 52, as in test 1) | `5C 8D E7` | `70 0F 2B` | A |

Opcode `9F 8` and register 8 are unchanged. No compare or branch changes.

### Emulator result (`SensorProof.java`, with a stored copy present)
- 1080p sends rows 14 to 3407 although the stored copy holds 314 to 3707.
- All chip-1 messages of both routines were compared with stock: capture modes 0, 4 and 5, settings
  lists 0 to 2, five frame rates, 90 cases. The only difference is the three window bytes, in mode 4.
- The stored copy in this run was Nikon's default. The camera's real stored copy may differ.

### Risks
- These routines run when live view starts or changes mode, not at camera start-up.
- If the camera's stored copy holds individual tuning, live view and video use Nikon's defaults
  instead. Brightness, noise or frame rate could look slightly different. Photos taken through the
  viewfinder use other routines, which are unchanged.
- Expected worst case: live view or video looks wrong or freezes. Power off, then flash ALLWORKING.
- The settings block in RAM is not modified, but the USB rule of test 1 still applies: keep USB unplugged.

### Reading the result
| Result | Meaning |
|---|---|
| The 1080p picture moves by about 97 lines | A stored copy is in use, the decoding is right, and this method can carry later sensor changes |
| It does not move | The decoding, the assumed chip or the assumed 1080p list is wrong |

One 1080p clip of any bright, sharp scene is enough. The noise-pattern comparison replaces the 720p control.

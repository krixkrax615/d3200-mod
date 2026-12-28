# How a D3200 movie is made: sensor to file

Written 2026-12-26 from the firmware (disassembly, tables, emulator), camera tests and a web search. Each statement is marked:
**[camera]** seen on the camera, **[code]** read from the firmware, **[web]** outside source, **[inference]** my reading.

## The parts

| Part | What it is | Basis |
|---|---|---|
| Sensor | 24 MP CMOS, designed by Nikon (teardown reports); maker of the silicon disputed (Renesas rumoured, die mark NC81369R in one comment) | [web] weak |
| Chip 1 | serial register port `0x80`, byte registers: rows, row step, row time, exposure. Taken to be the sensor itself | [code], [camera] for rows and step |
| Chip 2 | serial register port `0x70`, 20-bit registers: row and column counts, timing. Sits between sensor and processor, converts and sends the rows. Exact device unknown | [code], [inference] |
| Processor | Nikon Expeed 3 (EI-175 reported), built on Socionext/Fujitsu Milbeaut: an FR control core plus fixed hardware pipelines. No public register manual | [web] |
| Main program | FR code with a real-time kernel (tasks, events, mailboxes) | [code] |

Sources: [PetaPixel on the sensor teardown](https://petapixel.com/2012/06/22/nikon-d3200-sensor-designed-by-none-other-than-nikon-itself),
[Nikon Rumors](https://nikonrumors.com/2012/06/22/the-sensor-inside-the-d3200-is-made-by-nikon.aspx/),
[Expeed on Wikipedia](https://en.wikipedia.org/wiki/Expeed). Nothing public describes the registers.

## Path of one frame

```
sensor (chip 1 picks rows)
   |
chip 2 (picks how many columns per row)
   |  rows arrive at the processor; 0x4000D106 = row length           [code]
   |
   +--> capture block 0x4000D200/D300: keeps a window, writes a raw frame to memory (8 slots of 48.8 MB)
   |
   +--> picture stage 0x4001xxxx: whole rows, start column 7; makes the full picture and the 640-wide preview
              |  picture objects (slots of 0x3F0000 bytes)
              v
        recording picture task 0x240FF8 -> resize hardware 0x400Fxxxx/0x401Fxxxx -> 1920x1080 frame
              |  queue of 9 frames
              v
        encoder capture control task (encode_cc, 0x64E5x) -> H.264 hardware
              |  stream buffers (10)
              v
        entry task (encode_ent, 0x655xx) -> .MOV file on the card
```

- Audio and the file are written by the entry task. [code]
- The movie interface tasks take start, stop and pause messages (`movie_if`, `0xCF0xx` messages). [code]

## Which path gets the picture

- The recorded picture does **not** follow the capture window: moving its start to column 2019 changed nothing on screen. [camera]
- The picture stage has its own input size and start (table `0x35ECE8`, registers `0x40010010` to `0x18`). Its height and width
  are what the video shows. [camera] (narrow test, lower picture)
- So the picture stage takes rows straight from the chip 2 stream, beside the capture block. [inference, strong]
- Live view and movie set this stage up in the same routine (`0x52BD2`, `0x52EB8`), from the same table. [code]
- The stage can read from memory instead: the photo pass (`0x51A22`) and `0x524C4` give it a memory address (`0x4001FF08`) and
  blocks of 256 or 320 columns. Video gives no address and no block size. [code] Making video from the stored raw frame would
  need different program flow, which the values-only rule does not allow.

## Why a recording stops

The firmware names each case: normal end, max time, media full, **buffer over**, **fatal error**; in the encoder tasks: watchdog
timer event, force stop, "encode skip sync", "frame missing (cc task later or set vin earlier)", "buffer full detect (slow media)",
"buffer full detect (audio buffer full)". [code]

- The capture control task waits for a sync event, takes the next picture from the queue and hands it to H.264. More than three
  frames waiting is an error ("frame missing", `0x63E00`). No frame ready gives an empty-field error (`0x63E2E`). [code]
- A watchdog stops the recording when the sync or stream events do not come. [code]
- The frame-rate timer in `encode:` is loaded per rate from a list of seven cases (`0x6434A`): 1001/24000, 1001/60000, 1001/30000,
  1001/15000, 1000/50000, 1000/25000 and 100/2400. [code]

### The 30 fps failure (stage 5): 33 frames, then a clean stop [camera]
Frames were evenly spaced and none repeated.

**Camera test of 2026-12-26 (LOW30B): correcting `0x302` changed nothing; 30 fps stops after exactly 33 frames again. The cause is still unknown.** What follows was the hypothesis. It holds the number of rows in
a frame plus 37, per sensor code:

| Code | Rows read | `0x302` | Smallest frame length in stock |
|---|---|---|---|
| 6 (live view) | 1339 | 1376 | 1398 |
| 8 (1080p) | 1131 | 1168 | 1508 (30 fps) |
| 9 (720p) | 683 | 720 | 754 (60 fps) |

Every stock mode keeps `0x302` below the frame length. The LOW30 build reads 939 rows but still sends 1168: at 24 fps the frame has 1231
rows (fits, and it recorded), at 30 fps only 985 (does not fit, and it stopped). [code], emulator; the link to the stop is [inference].
The value is the first word of timing entry `0x296C00 + 0xA490 + 8 x 0x70`. It should be 976 (`0x302003D0`) for 939 rows.

Also checked, and unlikely: the recorder clock (30000/1001 = 29.970) against the sensor's 29.968 from slot 1. Vertical blanking is short
(46 rows, 1.6 ms) but stock 720p60 has the same 1.6 ms.

## Why the 1:1 picture is at the left edge

> **Correction 2026-12-26:** "start column 7" in this file is wrong. 7 is the **vertical** start (+8, `0x40010016`); the horizontal start is +A (`0x40010018`). The "unit unknown / pairs" argument below rests on that error. 1:1 is now centred (`CENTRED`).

Chip 2 sends the first N column pairs of the row. The picture stage takes its 1992 columns from column 7. [camera] Settings tried:

| Setting | Result |
|---|---|
| Chip 2 count 2012 pairs, stage start 2019 | 1080p froze [camera] |
| Chip 2 count 2012, capture window start 2019 | records, picture unchanged: still left edge [camera] |
| Chip 2 column start (0x081 low byte) = 240 | records; columns before it arrive pale and purple; no shift [camera] |
| Chip 2 count 1518, stage start 1031 (stage 7) | built, not yet tested: the flash did not take [camera] |

What could still move the crop:
1. **The stage start column** (stage 7 is the test). [inference]
2. **A column window in the sensor** (chip 1). None found in the lists; pages `0xF0` and `0xF3` have unknown bytes. Nikon's own
   small window modes (codes 0 to 3) limit rows only. [code]
3. **Chip 2: ruled out as far as its registers show.** The camera sends it 59 registers (next section). Columns are set only by `0x081` and
   `0x09C` (count and processing start). No other register looks like a "send from column X". `0x09D`, `0x0A4` and `0x0A6` differ between
   photo and video for unknown reasons.

So the only setting left that can move the recorded picture is the picture stage start (12-bit field, registers `0x40010016`). [inference]

## The stage start column: unit unknown (2026-12-26)
**Later the same night:** the 2304-column memory mentioned in this file is withdrawn, and stage 8 is ambiguous. See `KNOWLEDGE-MAP.md`.

The width registers count single columns. The unit of the start (`0x40010016`, stock 7) has never been measured. Chip 2 counts pairs.

| Build | Start value, chip 2 columns sent | End of picture if start is in columns | if in pairs | Camera |
|---|---|---|---|---|
| Stock 1:1 | 7, 2012 | 1999, fits | 2006, fits | works |
| Stage 3 | 2019, 4024 | 4011, fits | 6030, **past the row** | froze |
| Stage 7 (HALF1) | 1031, 3036 | 3023, fits | 4054, **past the row** | not tested |

(End = start + 1992.) Only the pair reading explains the freeze, so **HALF1 may freeze too**. Against it: the vertical start (10) must be in
single rows, or the picture would end past the sensor window. [inference]

**Test that is safe under both readings:** start 519 with 1518 chip 2 pairs (3036 columns). In columns it ends at 2511 and moves the crop
512 columns (8%). In pairs it ends at 3030 and moves it 1024 columns (17%). The measured shift also gives the unit.

The recording resize cannot help with centring: it only reads the picture object, which holds what the stage took. [code], [inference]

Audit of the LOW30 build (2026-12-26): every chip 2 and chip 1 message and the picture, capture and exposure tables were searched for the old
1080p row numbers. The only leftover row count is chip 2 `0x302`. [code]

## Chip 2: every register the camera sends [code, emulator]
Live view / 1080p / 720p; one value = same in all. Hex.

| Registers | Values | Meaning |
|---|---|---|
| `081`, `09C` | 3EE00 | columns: pairs (1006) << 8, processing start |
| `082`, `0EB` | 29D06 / 23605 / 15605 | rows: pairs << 8, start |
| `083` | 002A3 / 0023B / 0015B | row pairs + start + 98 (fits all three) |
| `087`, `09B`, `2E9` | 2A300 / 23B00 / 15B00 | (row pairs + start) << 8 |
| `09A` | 183F0 | column pairs + 2, plus flag bit 16 and 17 |
| `280` | 011F7 | column pairs / 2 |
| `281` | 01155 / 01121 / 010AF | about half of (row end) |
| `2E8`, `086` | 40800 | (column pairs + 26) << 8 |
| `302` | 560 / 490 / 2D0 | **sensor rows + 37** |
| `312`, `32E` | 00852, 20000 | row timing (changed for 1:1 rows) |
| `0A8`-`0AB`, `0C8`-`0CB`, `2CD`-`2D0` | 0 or 2; 01000; 01000 | four-channel offsets and unity gains (colour channels). Meaning inferred |
| `080` 19818, `085`, `09D` 00500, `0A0` set `0A2`-`0A7`, `0ED`-`0F7`, `2D1`, `2D2`, `2E7`, `303`, `305`, `313`, `31C`-`321`, `331`, `332` | fixed in video | unknown (output format and clocks, probably) |

## Sensor codes and states [code]
- State comes from the capture mode: modes 0-3 give state 0, 4 to 9 give states 2 to 7. Plain live view (no movie flag) is state 4.
- State to sensor code (`0x124AE6`): 0 and 4 give 6, 2 gives 8 (1080p), 3 gives 9 (720p), 5 gives 10, 1 gives 5.
- **State 1 is never selected.** The three places that write the state byte can only write 0, 2 to 8. So code 5 (all rows, step 1),
  capture table `0x30ED78` and row lists 3-4 are unused.
- **Codes 0 to 3 are never selected** either (the only writer of the code byte is fed by `0x124AE6`).
- **Live view zoom:** I found no path that changes the sensor setting for it. So the magnified view is most likely an enlargement of the
  normal reduced live view. [inference] A user report of a pixelated zoom view fits
  ([forum thread found by search](https://www.talkphotography.co.uk/threads/nikon-live-view-fault-or-not.527396/latest)).

The setting `0x680060C7` (0 to 3) is the live view AF-area mode, not a zoom level. [inference]

## What is still not understood
- The insides of the picture stage, resize and H.264 hardware. No public manual exists. Only camera tests can show their limits.
- The unknown chip 2 and sensor page `0xF0` / `0xF3` values.
- Where the kernel records why a recording stopped.

## Open tests, in order of value
1. Find the fixed check that ends 30 fps after 33 frames (firmware study first).
2. Done 2026-12-26: stage start 519 failed (recording interrupted). Centring by values is closed.

> **Correction 2026-12-26:** "centring by values is closed" is withdrawn: `CENTRED` is centred on the camera. The 33-frame stop (item 1) was solved by patch 97.

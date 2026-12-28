# Question 2 — maximum width/height proven by code at every stage, and the first limiter

Static + emulator study only. No firmware was built, no card/flash/USB/SD used, no existing file changed.
Sources: `d3200-b1-full.asm` (49,841,031 B; addresses in it are **mem** addresses), decoded stock
`b830104a.bin` (13,107,198 B), `firmware/recovery/PLAY6B-main-program.bin` (13,107,200 B,
MD5 `89a20ba54b7c09633a3052df96dcaa0b`), `tools/d3200-0104-patches.json` (102 patch sets).
**mem = file_offset + 0x40000** throughout; FR loads are big-endian (`LDUH`/`LD`), stores `STH`/`ST`/`STB`.
Harnesses, compiled classes and logs live only in `%LOCALAPPDATA%\Temp\opencode\wider-study\`.

Tags: `[code]` = disassembly or ROM bytes; `[emulator]` = FR CPU emulator run of firmware code;
`[camera]` = observation on the camera (from existing docs); `[doc claim]` = statement in a project doc
or a standard, not proved here; `[inference]` = never used as an answer. "Field can hold N" (an encoding
fact) is never conflated with "hardware accepts N". Computed calls / jump tables are **not** proof of
absence; where a static scan found no width check, that is stated as a scan result only.

---

## (a) Stage-by-stage table

"Max W/H proven by code" = the largest value the **proven field encoding** can hold (or a proven hard
cap); stock values and constraints are separate columns. The hardware's own acceptance is `[unknown]`
unless a `[camera]` result is quoted.

| Stage | Field (mem / file), encoding, exact range | Stock value(s) | Max W/H **proven by code** | Proven alignment/tile/multiple | Hardware accepts N |
|---|---|---|---|---|---|
| **Sensor rows** (chip 1) | page-1 list at settings block `+0x6E0` = `0x2972E0`/`2572E0`, `0x80` B per code: `0x125A14 LDI:20 #0x6E0`, `0x125A1A LSL #7,R4`, copy `0x126492`, sender `0x19F326` `[code]`. Row-window bytes `+0x16/+0x17/+0x18` of the bit-reversed byte stream: 12-bit first/last row `[doc claim]` `FIRMWARE-MAP.md`, decoded by `[emulator]` `SensorProof` → raw range `0..4095` each. Frame-length table `+0xC60 + rate*0x60 + list*8` (`0x125A3C`–`0x125A50`); `0x124A42` copies 8 B, builds a **16-bit** value from entry bytes +1/+2 (`0x124A8C LSL #8`, `0x124A8E OR`) → `0..65535` `[code]` | Code 8 (1080p): rows 314..3707, step 3, 43-byte list `[emulator]`; frame length 1748 rows (24 fps, lists 0-2) `[doc claim]`; 1:1 build 1231 rows `[doc claim]`. State-1 row length 6080 (`0x1DBB92 LDI:20 #0x017C0`) `[code]` | H: 4095 in the 12-bit row-window field `[doc claim]`/`[emulator]`, 65535 in the 16-bit frame-length field `[code]`. W: **no sensor column-window field found** `[code]` static scan → `[unknown]` | row step 1/3/5 (`+0x10`) `[emulator]`/`[doc claim]`; no code-proven column multiple | `[doc claim]` 1231 rows/frame at 24 fps, 37 blank, ~1190 picture rows; taller lowers rate. `[camera]` on/off every-column bit `0x1F` only; no column window `[?]` |
| **Sensor input block** `0x4000D100` | `0x4000D106` written `STH` at `0x1DBB8E`/`0x1DBB9C`; value from `0x1DBB84 LDI:20 #0x00800` (bytes `08 00` at `0x1DBB86`/file `19BB86`, patch ids 67/70 change exactly these 2 B) `[code]`. `LDI:20` = 20-bit immediate (`0..0xFFFFF`) truncated by `STH` → **16-bit register, `0..65535`**. `0x4000D104` = 0 (`0x1DBB76 LDI:8 #0`, `0x1DBB7E STH`), 16-bit register fed by an 8-bit immediate `[code]`; `[doc claim]` `KNOWLEDGE-MAP.md` T4 calls it "at most 255" | 2048 (`0x800`) for video/LV; 6080 (`0x17C0`) for state 1 `[code]`; `[emulator]` `CaptureProof` states 2/3/4 = 2048, state 1 = 6080 | W: 65535 by the 16-bit register `[code]`; 2048 is only the stock value, not a code check | none in code | `[camera]` "2048, 4064 work. Longer rows than D106 are ignored after D106 columns" (`KNOWLEDGE-MAP.md` §2); `[camera]` wide-A clip data ends at column 2037+7+~4 = 2048. >4064: `[unknown]` |
| **Chip 2** | geometry block `0x296C00 + 0xB368` = `0x2A1F68`, `0x134` B/entry `[doc claim]` (entry 3 base `0x2A2304`/`262304`); six width words 1,4,6,31,33,38 at +4,+0x10,+0x18,+0x7C,+0x84,+0x98 (`0x2A2308`,`0x2A2314`,`0x2A231C`,`0x2A2380`,`0x2A2388`,`0x2A239C`) are 32-bit BE ROM words sent verbatim 4 B each to port `0x70` (`0x19F498`, `0x19F4A0 LSL #2,R10`, byte loop `0x19F52A`–`0x19F53C`) `[code]`. Word = 12-bit reg address + 20-bit value `[doc claim]` `FIRMWARE-MAP.md` §"the path"; inside the 20-bit value, "12-bit count << 8 \| 8-bit start" `[inference]`/`[doc claim]` `FIRMWARE-MAP.md` §"chip 2" ("tables only") | `0813EE00 09A183F0 09C3EE00 280011F7 2E840800 08640800` `[code]` (identical in stock entries 1–4); id 63 → `0814CE00 … 0864E800`, id 65 → `08146E00 … 08648800`, id 68 → `0817DC00 … 0867F600` `[code]` patch DB | W: 32-bit word `0..0xFFFFFFFF` `[code]`; IF the 12/20 split holds, the 20-bit value field is `0..0xFFFFF`, and IF the count<<8 packing holds, the count is `0..4095` `[inference]`; no width check in the sender `[code]` | none proven in code | `[code]` ids 68/70 set 2012 pairs and a 4064-column row (`d3200-0104-patches.json`, `0x1DBB86`); `[emulator]` `SensorProof` shows the resulting chip-2 message; `[camera]` `PROBE5` (ids 68/70/90) recorded centred 1080p; `[camera]` wide A (ids 63/64, 2432) records but the picture is damaged. Chip 2 acceptance >2048 columns in video mode: `[unknown]` |
| **Capture block** `0x4000D200/D300` | table `0x30F4A8`/`2CF4A8`, stride `0x5C` (`0x1DB794 LDI:8 #0x5C`, `0x1DB796 MUL`), mode 4 entry `0x30F618`/`2CF618`. 16-bit BE fields read `LDUH` (`0x1DBA42`–`0x1DBA82`) → `0..65535`; 32-bit fields `LD`/`ST` (`0x1DB9C0`, `0x1DBA30`) → `0..0xFFFFFFFF`. Hardware registers (16-bit `STH` at `0x1DBA48`,`0x1DBA58`,`0x1DBA68`,`0x1DBA78`,`0x1DBA86`; 32-bit `ST` at `0x1DB9CE`,`0x1DBA38`) `[code]`, `[emulator]` `CaptureProof` maps `+0x42` start row, `+0x44` start col, `+0x4C` rows, `+0x4E` cols, `+0x50` bytes/row, `+0x74` jump, `+0x48` address | mode 4: `+0x46/+0x48` = 2048 cols, `+0x50/+0x52` = 3072 B/row, `+0x3C/+0x3E` = 566 row pairs, `+0x14/+0x18` = 3328 jump, `+0x28/+0x2A` = 6, `+0x32/+0x34` = 7 `[code]`. Stock entries 10/11: 6144 cols, 9216/12288 B/row, 9472/12544 jump `[code]` | W/H/pitch: 65535 `[code]`; jump/address 32-bit. A stock entry already holds 6144 columns `[code]` | none in code; `cols*3/2 == bytes` is a harness check only `[emulator]` `CaptureProof` | `[camera]` "Does **not** feed the video" (`KNOWLEDGE-MAP.md` §2, stage 6a); whether the capture hardware accepts >2048 in video mode `[unknown]` |
| **Picture stage** `0x4001xxxx` | `0x35ECE8` (6 × `0x24` B) and `0x35D738` (6 × `0x14` B), read `LDUH` and written `STH` to 16-bit engine registers by `0x52BD2` (`0x52BDA`, `0x52D1C`–`0x52E90`) and `0x52EB8` (`0x52EC2`,`0x52EC8`,`0x52F9E`–`0x52FFE`) → **each field `0..65535`** `[code]`. Colour offsets `0x35D738` +4/+8 are 32-bit `LD`→`ST` (`0x52FC4`,`0x52FCC`,`0x52FD4`) → `0..0xFFFFFFFF`. Object `+0x28` line, `+0x2C` width, `+0x2E` height `[code]`/`[emulator]` | path 2/5: width 1984, height 1116; engine rows 1120, `+8` width 1992, `+6` rows 1126, preview 640x360, ratios 396/398/793/796; colour offset `0x21E800` `[code]`; picture slot `0x3F0000` from `0x13A3B8 LDI:32 #0x003F0000` (patch bytes at `0x13A3BA`/`0FA3BA`) `[code]` | W/H: 65535 per 16-bit field; slot size field 32-bit (`0..0xFFFFFFFF`) `[code]`. No width limit check `[code]` static scan of these two routines | **64-pixel rounding proven**: `0x52F9E LDUH @(0x10,R10)`, `0x52FA2 LDI:8 #0x3F`, `0x52FA6 ADD`, `0x52FAA AND #-64` (`0xFFFFFFC0`), `0x52FAE STH` → picture line = `(width+63) & -64` `[code]`. 64×16 tile address math `0x1A2A34` (see (c)); "width must be multiple of 64, engine rows multiple of 16" `[inference]` | `[camera]` 1792x1116 (id 62) works; `[camera]` 2432x1116 (ids 63/64) damaged; `[emulator]` 2560x1116 exceeds the stock slot. Hardware acceptance `[unknown]` |
| **Recording resize** (`0x35C700` output) | `0x2413A8` copies 4 B from the picture object `+0x2C/+0x2E` (source W/H, 16-bit) to locals `0x2413B2`–`0x2413C6`; output from `0x35C700` via `0x2413F0 LDI:32 #0x0035C700`, `0x2413F6 LSL #2,R0` (index `[0x9D305098]`), byte loop `0x2413FE`–`0x241406` → **3 × 4 B = 16-bit BE W/H, `0..65535` each**, no index bound check `[code]`. Ratio `0x1A27F8`: `R4=(src-1)<<8` divided by dest via 32-bit division `0x26B6A4` (call `0x1A2842`,`0x1A2856`); quotient `STH` to 16-bit job fields `+0x44/+0x46/+0x48/+0x4A` (`0x1A2960`,`0x1A2972`,`0x1A2978`,`0x1A297E`) → `0..65535`, no clamp (32-bit quotient truncated) `[code]`. Hardware registers 16-bit `STH`: out W/H `0x400F0018/0x1A` (`0x1A22DA`,`0x1A22E0`), ratios `+0x10..0x16` (`0x1A22F0`,`0x1A22F8`,`0x1A2300`,`0x1A2308`,`0x1A24CA`,`0x1A24C0` (delay slot)), lines `+0x20/+0x22` (`0x1A24FA`,`0x1A2502`); 32-bit address `+0x30/+0x40` (`0x1A2506`,`0x1A250A`) `[code]` | out 1920x1080 / 1280x720 / 640x424 `[code]`; stock ratio 264/256 across, 264/256 down `[emulator]` | W/H out: 65535 `[code]`; ratio field 65535 (steps of 1/256) `[code]`; source W/H 65535 (16-bit object fields) `[code]` | 64×16 tiles (`0x1A2A34`) used by `0x1A2418`, `0x1A2736`, `0x1A2914` in this driver `[code]`; no width check found in static scan of `0x1A2258`–`0x1A2550` and `0x2413A8`–`0x241560` `[code]` (not proof of absence for hardware/computed paths) | `[emulator]` all trial widths produce valid ratios and no "READS TOO FAR"; whether units `0x400F0000`/`0x401F0000` are ever used wider than 2048 `[unknown]` (`WIDER-VIDEO.md`) |
| **Encoder** | driver `0xAD2C8`; size `0xAD332 LDI:20 #0x00780` → `STH` `0xAD336` to `0xC745C` (16-bit, `0..65535`), height `0xAD338 LDI:20 #0x00440` → `STH` `0xAD400` to `0xC745E`. Byte fields: `0xAD4E2 LDUH @R8`, `0xAD4E6 ASR #4`, `0xAD4E8 STB @(4,R8)` (width/16), `0xAD4F0/0xAD4F2` (height/16), `0xAD4FA/0xAD4FC` → **8-bit, `0..255` units of 16 px = `0..4080` px** `[code]`; `0xAD504 ASR #2` + `STH` at `0xAD506` → 16-bit; `0xAD5DC`–`0xAD5EE` `MUL` of byte fields ×3 → `STH` 16-bit (0..65535). Layout classes: `0xAD536`–`0xAD55E` compare `LDUB @(4,R8)` with 0x20/0x40/0x60 (512/1024/1536 px) and saturate at 4; `0xAD56E`–`0xAD578` compare with 0x40 → 1 or 2 `[code]` | 1920x1088 (`0xAD332`), other cases 1440x1088, 1920x512/576, 1280x720, etc. `[code]` | W/H: 65535 in the 16-bit size fields; **4080** in the byte `width/16` field `[code]`; 65535 in the 16-bit ×3 field. No upper width check in `0xAD2C8`–`0xAD600` `[code]` | 16-pixel blocks (`ASR #4`) `[code]`; `[inference]` "driver written for ≤2048" from the class saturation (`WIDER-VIDEO.md`) | `[doc claim]` H.264 High level 4.0, 8192 macroblocks; 2560x1088 = 10880 macroblocks (computed in `WIDER-VIDEO.md`). Level-byte origin `[unknown]`; hardware acceptance `[unknown]` |
| **MOV writer** | `encode_ent` `0x64828`–`0x66426`, MP4 box writer `0x75618`–`0x83976`, `avcC` writer `0x81346` `[doc claim]` `USB-FILESYSTEM-MAP.md` / `[code]` string constants. A static scan of the whole box-writer range found **no** `0x780`/`0x438` immediate `[code]` | `[doc claim]`/`[camera]` files are 1920x1080 | **[unknown]** — no width/height field address, encoding or range proven | `[unknown]` | `[unknown]` |
| **Frame buffers / codec pitch** | raster setup `0x6D6D4` (twin `0x6D794`): `0x6D6DA CMP #4,R5`, jump table `0xD205C`; `0x6D6EC LDI:32 #0x001FE000` (32-bit, `0..0xFFFFFFFF`), `0x6D6F2`/`0x6D6F6` `LDI:20 #0x00780` (stride, width), `0x6D6FA LDI:20 #0x00438` (height) → 20-bit immediates `0..0xFFFFF` `[code]`. Nine slots × 1920x1088x1.5 `[doc claim]` `VIDEO-PIPELINE.md`. Codec work-area setters `0x8A94C`/`0x8A960` (32-bit `ST` at `0x8A954`/`0x8A968` to `0x50014104`/`0x50014108`), mirrors `0x8AC46`/`0x8AC5A` `[code]`; meanings `[unknown]`. **Pitch mask** `0x8A974`: `0x8A97A LDUH @R0 (0x5001410C)`, `0x8A97C AND #0xFFFFF800`, `0x8A984 LDI:20 #0x007FF`, `0x8A988 AND R2,R4`, `0x8A98A OR`, `0x8A98E STH @R0` → **11-bit field, `0..2047`** `[code]`; getter `0x8A990` masks `0x7FF` at `0x8A998` `[code]` | `0x1FE000` = 2,088,960 B = 1920×1088; `0x2FD000` = 3,133,440 B = 1920×1088×1.5 (`0x88320`,`0x8832E`); pitch callers pass 1920/1280/640/640 (`0x8833C`,`0x8836E`,`0x8839E`,`0x883C6`) `[code]` | W/H immediates 20-bit (`0xFFFFF`); slot size 32-bit; **pitch 2047** `[code]` | 64-pixel tiles → 1984 as largest multiple of 64 below 2048 `[doc claim]` `KNOWLEDGE-MAP.md` §14 (agent A studies this mask) | `[unknown]` whether 37.6 MB is free for 2560-wide buffers; `[unknown]` whether the pitch mask limits recording |
| **Playback** | `[code]` validator `0x6FC62`–`0x6FC9A`: `[file_info+0xD8]` group length, `0x6FC6A ADD2 #-0x0C`, `0x6FC6C LDI:8 #0x13`, `0x6FC6E CMP`, `0x6FC70 BNC`, `0x6FC74 LDI:32 #0xD2C60`, `0x6FC7A LSL #2`, table `0xD2C60`–`0xD2CA8` = 19 × 32-bit words (valid `0x0006FC9A` at indices 0,3,12,18) `[code]`/`[doc claim]` `PLAYBACK-FIX-DESIGN.md`. `[code]` stream-size compares `0x70C82`, `0x70F56`, `0x71172` against `0x300000` (3,145,728 B), fourth check `0x70B2A` (`[0x70ACA]-8`) `[doc claim]` `PLAYBACK-CHAIN-TRACED.md`. Codec work-area size registers above `[code]`, meanings `[unknown]` | 12/15/24/30 frame groups accepted; `[emulator]` 6 rejected in stock/base, 6 valid with patches 101/102 `[doc claim]` `PLAYBACK-FIX-DESIGN.md` | **No width/height limit proven by code → `[unknown]`** | `[unknown]` | `[camera]` 64 Mbps clip with a 3,953,857-byte GOP refused; `[camera]` 1080p 64 Mbps playback fixed by patches 101/102 (`PLAY6B`). H.264 level check, decoder throughput `[unknown]` |

---

## (b) The first stage that limits

**[code] By code alone, no stage is proven to *limit* the width.** Code proves field encodings, ranges,
stock values and a few hard caps; it does not prove what the sensor chips, picture engine, resize units,
codec or playback hardware accept. The ranked list below is therefore a **code-only ranking of field caps
in pipeline order**, not a prediction. `[camera]` evidence is quoted separately and is never derived from
`[emulator]`.

1. **`0x4000D106` incoming row length (sensor input block), stock 2048.** `[code]` `0x1DBB84 LDI:20 #0x00800`,
   `0x1DBB8E STH R0,@0x4000D106`, `0x1DBB92` state-1 alternative `0x17C0` (6080). 16-bit register, no code
   upper check, patchable through the 2 bytes at `0x1DBB86` (ids 67 = `0x900`, 70 = `0xFE0`).
   `[camera]` "2048, 4064 work. Longer rows than D106 are ignored after D106 columns" and `[camera]` wide-A
   clip data ends at 2048 → **the earliest stage where a limit is observed on the camera**. 2304 (id 67)
   and values >4064: `[unknown]`.
2. **Capture block columns `0x30F618+0x46` = 2048.** `[code]` 16-bit table field, no check, stock photo
   entries 10/11 hold 6144. `[camera]` the capture block does not feed the video, so it is not the first
   *video* limiter; whether its hardware accepts >2048 in video mode `[unknown]`.
3. **Picture slot `0x13A3B8` = `0x3F0000` (4,128,768 B) plus 64-pixel line rounding `0x52F9E`–`0x52FAE`.**
   `[code]` 32-bit immediate and proven arithmetic; `[emulator]` 2432×1116 ends at 4,085,760 (43,008 B spare),
   2560×1116 ends at 4,300,800 → "TOO BIG" without enlarging the slot. This is a buffer-capacity bound, not
   a width field cap.
4. **Codec pitch mask `0x8A974` = 11 bits, `0..2047`** `[code]`: the only proven *hard* numeric cap below 2048
   in the whole study (1984 with 64-pixel tiles `[doc claim]`). It is a codec work-area setter, not in the
   forward sensor→resize path; `[unknown]` whether it limits recording (agent A studies it).
5. **Output table `0x35C700` = 1920x1080** `[code]`: 16-bit fields (`0..65535`), indexed with `LSL #2` at
   `0x2413F6`, no bound check; `[emulator]` resize ratios follow the picture, so wider views are squeezed
   into 1920x1080, not rejected here.
6. **Encoder byte field `0xC7460` (`0xAD4E8 STB`)** `[code]`: `0..255` × 16 = 4080 px; layout classes
   saturate at 4/2 (`0xAD536`–`0xAD576`), `[inference]` "written for ≤2048" — not an answer.
   `[doc claim]` level-4.0 8192 macroblocks vs 10880 for 2560x1088; the level byte's origin and any playback
   check are `[unknown]`.
7. **MOV writer, frame buffers, playback**: no width/height limit proven by code → `[unknown]`
   (playback proves only GOP-length and stream-size limits).

**Answer to "which stage is proven":** `[code]` proves only the field ranges above; `[camera]` proves the
2048-column boundary at `0x4000D106` (limit 1 in `WIDER-VIDEO.md`). The withdrawn "2304-column row memory"
is **not** an answer (`KNOWLEDGE-MAP.md` §4). Which code field actually fires on hardware at larger widths
is `[unknown]`.

---

## (c) Census of width/height/row/pitch/stride fields

All offsets: mem `0xXXXXXX` / file offset = mem − `0x40000`. "u16 BE" = big-endian 16-bit, proven by
`LDUH`/`STH` in the reader named in column 4.

### `0x35C700` (file `31C700`) — output size, read by `0x2413F0` (`0x2413EC` index from `0x9D305098`)

| mem / file | field | encoding & range | stock |
|---|---|---|---|
| `0x35C700` / `31C700` | size-0 width | u16 BE, 0..65535 | 1920 (`0780`) |
| `0x35C702` / `31C702` | size-0 height | u16 BE, 0..65535 | 1080 (`0438`) |
| `0x35C704` / `31C704` | size-1 width | u16 BE | 1280 (`0500`) |
| `0x35C706` / `31C706` | size-1 height | u16 BE | 720 (`02D0`) |
| `0x35C708` / `31C708` | size-2 width | u16 BE | 640 (`0280`) |
| `0x35C70A` / `31C70A` | size-2 height | u16 BE | 424 (`01A8`) |
| `0x35C70C` / `31C70C` | first word after table | 32-bit `0000002A` (not a size field) `[code]` | — |

Entry stride 4 B (`0x2413F6 LSL #2`), no range check on the index. Local copies at `R14-0x20` (out W/H),
`-0x24/-0x22` (source W/H from picture object `+0x2C/+0x2E`).

### `0x35D738` (file `31D738`) — picture object table, read by `0x52EB8`, stride `0x14` (20 B)

| entry (base mem / file) | +0/+4/+8/+C (32-bit) | +0x10 width / +0x12 height (u16 BE, 0..65535) |
|---|---|---|
| 0 `0x35D738`/`31D738` | 0 / `0x21E800` / `0x21E800` / 0 | 1984 / 1116 |
| 1 `0x35D74C`/`31D74C` | 0 / `0x145800` / `0x145800` / 0 | 1984 / 670 |
| 2 `0x35D760`/`31D760` | 0 / `0x283400` / `0x283400` / 0 | 1984 / 1322 |
| 3 `0x35D774`/`31D774` | 0 / `0x21E800` / `0x21E800` / 0 | 1984 / 1116 |
| 4 `0x35D788`/`31D788` | 0 / `0x145800` / `0x145800` / 0 | 1984 / 670 |
| 5 `0x35D79C`/`31D79C` | 0 / `0x283400` / `0x283400` / 0 | 1984 / 1322 |

Path 2/5 (1080p) use entries 0 and 3; the jump table at `0x4CC84C` adds `0x14`, `0x28`, `0x3C`, `0x50`,
`0x64` to the base (`0x52F0E`–`0x52F5C`). Patched widths: `0x35D748`/`0x35D784` = picture width,
`0x35D74A`/`0x35D786` = height; colour offsets `0x35D73C`,`0x35D740`,`0x35D778`,`0x35D77C` (32-bit) =
width × engine rows; `0x52F9E`–`0x52FAE` rounds the width-derived line to a multiple of 64.

### `0x35ECE8` (file `31ECE8`) — engine/input table, read by `0x52BD2` (`0x52BDA`), `0x52EB8`, `0x532E8`; stride `0x24` (36 B)

All 18 fields of an entry are u16 BE (0..65535), each `LDUH` → `STH` to a 16-bit engine register
(`0x52D1C`–`0x52E90`). Offsets are relative to the entry base; path 2 = entry 0, path 5 = entry 3.

| +off | meaning `[doc claim]`/`[emulator]` | register | entry0 / entry1 / entry2 / entry3 / entry4 / entry5 |
|---|---|---|---|
| `+0` | mode word | `0x40010006` (`0x52E92`) | 0x1804 in all |
| `+2` | mode | `0x4001000E` (`0x52DBE`) | 4 in all |
| `+4` | engine/input width | `0x40010010` (`0x52D24`) | 1984 in all |
| `+6` | engine rows | `0x40010012` (`0x52D30`) | 1120 / 672 / 1328 / 1120 / 672 / 1328 |
| `+8` | vertical start | `0x40010016` (`0x52D46`) | 7 / 6 / 7 / 7 / 6 / 7 |
| `+A` | horizontal start | `0x40010018` (`0x52D52`) | 10 in all (PLAY6B base: 2014 = `0x7DE`) |
| `+C` | input width + 8 | `0x40010048` (`0x52DCA`) | 1992 in all |
| `+E` | input rows + 6 | `0x4001004A` (`0x52DD6`) | 1126 / 678 / 1334 / 1126 / 678 / 1334 |
| `+10`/`+12` | preview W/H | `0x40010024`/`0x40010026` (`0x52E24`,`0x52E30`) | 640/360, 640/360, 640/424, 640/360, 640/360, 640/424 |
| `+14`/`+16` | half ratios W/H | `0x4001014A`/`0x4001014C` | 396/398, 396/221, 396/400, 396/398, 396/221, 396/400 |
| `+18`/`+1A` | full ratios W/H | `0x4001014E`/`0x40010150` | 793/796, 793/477, 793/801, 793/796, 793/477, 793/801 |
| `+1C`/`+1E` | 640/360 | `0x40010152`/`0x40010154` | same as preview |
| `+20`/`+22` | 0 | `0x40010156`/`0x40010158` | 0 |

Patched 1080p addresses (ids 62/64/66): `0x35ECEC`,`0x35ECF4`,`0x35ECFC`,`0x35ECF2`(+A start),
`0x35ED00`, and path-5 mirrors `0x35ED58`,`0x35ED5E`,`0x35ED60`,`0x35ED68`,`0x35ED6C`.
`0x532E8` (jump table `0x4CC864`) reads only `+4` (`0x53328 LDUH`), i.e. width, 16-bit.

### `0x30F4A8` (file `2CF4A8`) — capture table, stride `0x5C`; mode-4 entry `0x30F618`/`2CF618`

| mem / file | field (proven width) | stock | reader → register |
|---|---|---|---|
| `0x30F618`+`0x00`,`0x04`,`0x08`,`0x0C` / `2CF618`… | 32-bit base/second-row offsets | 0, 3072, 0, 0 | `0x1DB9C0` → `0x4000D248` (+`0x48`) `[code]`/`[emulator]` |
| `+0x14`,`0x18`,`0x1C`,`0x20` / `2CF62C`… | 32-bit row jumps | 3328, 3328, 256, 256 | `0x1DBA30` → `+0x74` |
| `+0x28`,`0x2A` / `2CF640`,`2CF642` | u16 BE start row (even/odd) | 6, 6 | `0x1DBA44` → `+0x42` |
| `+0x32`,`0x34` / `2CF64A`,`2CF64C` | u16 BE start column | 7, 7 | `0x1DBA54` → `+0x44` |
| `+0x3C`,`0x3E` / `2CF654`,`2CF656` | u16 BE row pairs | 566, 566 | `0x1DBA64` → `+0x4C` |
| `+0x46`,`0x48` / `2CF65E`,`2CF660` | u16 BE columns | 2048, 2048 | `0x1DBA74` → `+0x4E` |
| `+0x50`,`0x52` / `2CF668`,`2CF66A` | u16 BE bytes/row (pitch) | 3072, 3072 | `0x1DBA82` → `+0x50` |

Id 63's full design uses `+0x46/+0x48` = 2496, `+0x50/+0x52` = 3744, `+0x14/+0x18` = 4000
(`WIDER-VIDEO.md` `[doc claim]`); stock entries 10 (`0x30F840`) and 11 (`0x30F89C`) hold 6144 columns,
9216/12288 bytes/row, 9472/12544 jump `[code]`. No width check in `0x1DB78E`–`0x1DBD00` `[code]`.

### `0x296C00` + `0xB368` + 3×`0x134` = `0x2A2304` (file `262304`) — chip-2 geometry entry 3

| word | mem / file | 32-bit BE ROM word | `[doc claim]` register address (top 12 bits) |
|---|---|---|---|
| 1 | `0x2A2308`/`262308` | `0813EE00` | `0x081` |
| 4 | `0x2A2314`/`262314` | `09A183F0` | `0x09A` |
| 6 | `0x2A231C`/`26231C` | `09C3EE00` | `0x09C` |
| 31 | `0x2A2380`/`262380` | `280011F7` | `0x280` |
| 33 | `0x2A2388`/`262388` | `2E840800` | `0x2E8` |
| 38 | `0x2A239C`/`26239C` | `08640800` | `0x086` |

Range: 32-bit word `0..0xFFFFFFFF` `[code]`; `[doc claim]` 12-bit address (`0..4095`) + 20-bit value
(`0..0xFFFFF`); `[inference]` 12-bit count + 8-bit start inside the value. `[emulator]` `SensorProof sends`
on stock confirms these words appear verbatim in the chip-2 message (e.g. `08019818 0813EE00 … 08640800`).

### `0xCFD48` (file `8FD48`) and `0x35C5D8` (file `31C5D8`)

`0xCFD48`–`0xCFD60`: seven 32-bit jump targets `000661A2`, `000661B2`, `000661C2`, `000661D2`,
`00066202`, `000661E2`, `000661F2`; dispatch at `0x66196`–`0x661A0` (`LDI:32 #0xCFD48` + `LSL #2` +
`JMP @R12`), terminated by ASCII `ERROR## ` at `0xCFD64` `[code]`.
`0x35C5D8` is a 32-bit pointer table (`0x23F2AC`–`0x23F2B6` uses `LSL #2` + `JMP @R12`); the five
targets `0x23F2B8`–`0x23F2C8` load small mode indices (0/5/2/4/1) `[code]`.
**Neither table contains a width/height/row/pitch/stride field**; they are dispatch tables. `[unknown]`
what the mode indices mean for sizes.

### `0x1DBB84` (file `19BB84`), `0xAD332` (file `6D332`), `0x8A974` (file `4A974`)

| mem / file | bytes | proven field | range | stock |
|---|---|---|---|---|
| `0x1DBB84`/`19BB84` | `9B 00 08 00` | `LDI:20` immediate, low 16 bits at `0x1DBB86`/`19BB86` (patch ids 67/70); `STH` `0x1DBB8E` → `0x4000D106` | 20-bit immediate `0..0xFFFFF`; **16-bit register `0..65535`** | 2048 |
| `0x1DBB92`/`19BB92` | `9B 00 17 C0` | state-1 alternative | 16-bit register | 6080 |
| `0xAD332`/`6D332` | `9B 00 07 80` | `LDI:20` width → `STH` `0xAD336` → `0xC745C` | 16-bit `0..65535` | 1920 |
| `0xAD338`/`6D338` | `9B 00 04 40` | height → `STH` `0xAD400` → `0xC745E` | 16-bit | 1088 |
| `0xAD4E8`/`6D4E8` | `12 80` | `STB` width/16 → `0xC7460` | 8-bit `0..255` (×16 = 0..4080 px) | 120 (1920/16) |
| `0xAD4F2`/`6D4F2` | `12 80` | `STB` height/16 → `0xC7461` | 8-bit | 68 (1088/16) |
| `0x8A974`/`4A974` | `9F 80 50 01 41 0C` | setter for `0x5001410C`; mask `0x7FF` at `0x8A984` (`9B 02 07 FF`), `AND` `0x8A988`, `STH` `0x8A98E` | **11-bit `0..2047`** | caller `0x8833C` passes 1920 |
| `0x8A994`/`4A994` | `9B 00 07 FF` | getter mask `0x7FF` (`0x8A998`/`4A998`) | 11-bit | — |

### Where the 64×16 tile constraint (`0x1A2A34`, file `162A34`) applies

`[code]` `0x1A2A34` is a linear→tiled address converter: `0x1A2A3C LDI:20 #0x03FF` (1024 pixels =
64×16), `0x1A2A46 LSR #10,R10` (tile index), `0x1A2A48 LDI:8 #0x3F` (64), `0x1A2A4E LSR #6,R5`,
`0x1A2A5A LDI:8 #0x10` (divide by 16 via `0x26B8E2`), `0x1A2A90`/`0x1A2AA6 LSL #10` (tile stride
1024), `0x1A2AA2 LDI:8 #0x40` (divide by 64 via `0x26B8E2` called at `0x1A2AA0`). Colour variant `0x1A2AB4` doubles x/y before
the same arithmetic. Static callers `[code]`: picture-stage continuation `0x530BC`, recording resize
`0x1A2418`, `0x1A2736`, `0x1A2914`, and `0x232EE0`, `0x246372`, `0x246940`, `0x246DAA`. `[code]` These
prove the **tile geometry arithmetic**; the statement "picture width must be a multiple of 64 and engine
rows a multiple of 16" is `[inference]` (`WIDER-VIDEO.md`), while the only code-proven *alignment* is
`(width+63) & -64` in `0x52F9E`–`0x52FAE` (picture line) and the 16-pixel blocks in `0xAD4E6`/`0xAD4F0`.

---

## (d) Emulator — stock control first, then trials

All runs: `DebuggableMemory(false)`, `mem.loadFile(new File(img),0x40000,false)`, `FrCPUState`,
`Platform`/`MasterClock`, `FrEmulator`, `FrInterruptController`, `BreakPointCondition`, `emu.onClockTick()`.
Compiled into `%LOCALAPPDATA%\Temp\opencode\wider-study\` from `tools/fr-harness/WideProof.java`,
`SensorProof.java`, `CaptureProof.java` (unchanged) and a new `WideTrial.java` (in-memory trial tables).

### Control 1: `WideProof` on decoded stock `b830104a.bin`

Exact output (`stock-WideProof.txt`, 108 lines). Paths 2,5 = 1080p, 3,6 = 720p, 4,7 = live view.

| path | raw in | picture (line, engine line, colour at, end of 4,128,768 B slot) | size 0 ratio across/down, out, area read (brightness / colour) |
|---|---|---|---|
| 2 | 1984×1120, start 7,10 of 1992×1126, preview 640×360, ratios 396/398 793/796 | 1984×1116, 1984, 1984, +`21E800`, **+3,333,120** ok | 264/256, 264/256, 1920×1080, 1980×1113 / 990×556 ok |
| 3 | 1984×672, start 6,10 of 1992×678 | 1984×670, 1984, 1984, +`145800`, +1,999,872 ok | 264/256, 158/256, 1920×1080, 1980×666 / 990×333 ok |
| 4 | 1984×1328, start 7,10 of 1992×1334 | 1984×1322, 1984, 1984, +`283400`, +3,952,128 ok | 264/256, 313/256, 1920×1080, 1980×1320 / 990×660 ok |
| 5 | same as 2 | same as 2 | same as 2 |
| 6 | same as 3 | same as 3 | same as 3 |
| 7 | same as 4 | same as 4 | same as 4 |

All three recording sizes (0: 1920×1080, 1: 1280×720, 2: 640×424) were run for each path; size-1
brightness ratio 396/256 across, size-2 793/256 across / 673/256 down (stock path 2). 0 occurrences of
`TOO BIG`, `READS TOO FAR`, `no stop` or exceptions; every job ends `ok`. The `regs` lines are identical
for paths 2/5 (`6=1804`, `10=7C0`, `12=460`, `16=7`, `18=A`, `48=7C8`, `4A=466`, `FF1E=7C0`, …).

### Control 2: `WideProof` on `PLAY6B-main-program.bin`

108 lines, byte-for-byte identical to the stock control **except** path 2 and 5 horizontal start:
`start 7,2014 of 1992 x 1126` and `18=7DE` in the `regs` line (patch id 90, table `+A` →
`0x40010018`). Picture sizes, colour offsets, slot ends, ratios, outputs, area reads and all `ok`
checks are unchanged. `[emulator]` no "reads outside its picture" checks failed in either control.

### Control 3: stock `CaptureProof` and `SensorProof`

`stock-CaptureProof.txt`: state 2/mode 4 row length 2048, even+odd channels "start row 6, start column 7,
566 rows of 2048 columns, 3072 bytes, at +0 / +3072, jump 3328", raw frame ends at 3,477,504 of
48,785,920 ok; state 3/mode 5 row length 2048 (342 rows); state 4/mode 6 (670 rows); state 1/mode 4 row
length 6080, start row 160/159, start column 303. `stock-SensorProof.txt`: default settings block at
`0x9D979D64`, equal to the image's default copy = true; capture mode 4 → state 2 → code 8: 43-byte
chip-1 page-1 list, row step 3, rows 314..3707; mode 0 → code 6 (rows 2..4019), mode 5 → code 9
(304..3719, step 5), mode 6 → code 6. `stock-SensorProof-sends.txt` (181 lines) contains the chip-2
messages with `0813EE00 … 08640800` verbatim.

### In-memory trial tables on real bytes

`WideTrial` loads a real image, then patches **only memory** (no file written): `0x35D748/0x35D784`
(picture W), `0x35D74A/0x35D786` (H), four 32-bit colour offsets = W×(H+4), `0x35ECEC/0x35ED58`
(engine W), `0x35ECEE/0x35ED5A` (engine rows = H+4), `+8`/`+6` margins, four preview ratio fields
(floor(W×256/1280), floor(W×256/640), floor(er×256/720), floor(er×256/360)), and optionally
`0x13A3BA` (upper half of the `LDI:32 #0x3F0000` slot immediate). Seeds/stubs: `SKIP` list of
`WideProof` (18 addresses incl. `0x1ACB48`, `0x1A2258` helpers, `0x24D522`), `INTS`
`{0x52EAC,0x241530,0x24153C}`, `STOP=0x9D380020`, `SP0=0x9D390000`, `OBJ=0x9D3A0000`,
`PIC=0x8D000000`, `JOB=0x9D3B0000`, `RZ=0x400F0000`, `mem.store32(0x9D305098,size)` for size 0..2,
`R4=path`, `R5=OBJ`; stop reason = breakpoint at `STOP` (or the 500,000-tick "no stop" guard, never hit).

| trial (image) | picture (path 2/5) | slot end / slot size | resize ratio across/down (size 0) | area read (brightness) | out | checks |
|---|---|---|---|---|---|---|
| 1984×1116 stock | 1984×1116, line 1984, colour +`21E800` | **3,333,120** / 4,128,768 ok | 264 / 264 | 1980×1113 | 1920×1080 | 0 bad |
| 1974×1116 (undocumented; extra control) | 1974×1116, **line 1984** (64-px rounding), colour +`21BC40` | 3,321,920 / 4,128,768 ok | 263 / 264 | 1970×1113 | 1920×1080 | 0 bad |
| 1792×1116 (id 62 control) | 1792×1116, colour +`1EA000` | 3,010,560 ok | 238 / 264 | 1785×1113 | 1920×1080 | 0 bad |
| 2240×1116 | 2240×1116, colour +`264800` | **3,763,200** (365,568 B spare) ok | 298 / 264 | 2235×1113 | 1920×1080 | 0 bad |
| 2432×1116 | 2432×1116, colour +`299000` | **4,085,760** (43,008 B spare) ok | 324 / 264 | 2430×1113 | 1920×1080 | 0 bad |
| 2560×1052 | 2560×1052, engine 1056 rows, colour +`294000` | **4,055,040** (73,728 B spare) ok | 341 / 249 | 2557×1050 | 1920×1080 | 0 bad |
| 2560×1116, stock slot | 2560×1116, colour +`2BC000` | **4,300,800 / 4,128,768 → "TOO BIG"** (2 occurrences: paths 2 and 5) | 341 / 264 | 2557×1113 | 1920×1080 | no `READS TOO FAR` |
| 2560×1116, slot `0x420000` (in-memory `0x13A3BA=0x0042`) | 2560×1116 | **4,300,800 / 4,325,376 ok** | 341 / 264 | 2557×1113 | 1920×1080 | 0 bad |
| 2240×1116 on PLAY6B base | 2240×1116, start 7,2014 | 3,763,200 / 4,128,768 ok | 298 / 264 | 2235×1113 | 1920×1080 | 0 bad |
| 2560×1116 + `0x420000` on PLAY6B base | 2560×1116, start 7,2014 | 4,300,800 / 4,325,376 ok | 341 / 264 | 2557×1113 | 1920×1080 | 0 bad |

Every trial ran **all six video paths and all three recording sizes** (108/109-line logs); the colour
job's source size and area read stay in step (e.g. 2432×1116 → 1216×558 colour, 1215×556 read;
2560×1116 → 1280×558 colour, 1278×556 read). No `READS TOO FAR`, `no stop` or exception in any trial.
The 2560×1116 stock-slot trial is the only one with a failing "reads outside its picture" family check —
it is the **picture slot end** check (`WideProof`'s `TOO BIG`), not a resize read check.

**Emulator limits** `[emulator]`: no kernel/tasks, no DMA, no external interrupts, no real flash/SD/card,
no codec hardware, no picture engine, no I/O ports (registers are plain mapped memory), no sensor or
serial devices, no camera. `0x2413A8` and `0x1A2258` are run as isolated functions with seeded state;
locks/waits/kernel `INT #0x40` calls are skipped. `[emulator]` is **never** `[camera]`: these runs cannot
show that chips, engines, codecs or playback accept a size.

---

## (e) `[unknown]` list by address + settling traces

| Address / area | `[unknown]` | What would settle it |
|---|---|---|
| `0x4000D106`, `0x1DBB84`, `0x1DBB86` | hardware acceptance of 2304 (id 67) and >4064 row length; live view/720p reaction to a row longer than their real row | `[camera]` one-variable build on `PLAY6B` base with id 67 or a wider row length, check LV then 720p then 1080p; read `0x4000D106` on camera if a trace channel exists |
| `0x2A2308`,`0x2A2314`,`0x2A231C`,`0x2A2380`,`0x2A2388`,`0x2A239C` | chip-2 word meaning (12-bit address + 20-bit value, count<<8\|start), and chip-2 acceptance of >2048 columns in video mode | `[emulator]` `SensorProof … sends` on a patched image (message diff); `[camera]` ids 65/67 with the long row; hardware register trace; no camera=proof from emulator |
| `0x30F618+0x46`,`+0x48`,`+0x50`,`+0x52` | whether capture hardware accepts >2048 columns in video mode; which capture mode selects stock entries 10/11 | `[code]` trace `R4` callers of `0x1DB78E` / `0x1DB6F2`; `[camera]` id-63 full-design build (capture table widened); USB register reads are banned on ids ≥53 |
| `0x35ECEC`,`0x35ECEE`,`0x35ECF4`,`0x35D748`, `0x40010010`,`0x40010012`,`0x40010048` | whether the picture engine accepts whole rows wider than 2048 in video mode; whether `0x40010006=0x1804` is a mode word or a line length | `[camera]` ids 65-67 (2240) and id 98 start variant; `[code]` trace `0x52BD2` callers in photo mode (`0x4001001C/1E` block registers, `0x52DD8`); hardware trace |
| `0x13A3B8`/`0x13A3BA` | whether enlarging the picture slot to `0x420000` works on camera | `[camera]` a build with that one value changed (program-flow safe but needs naming with risk: it changes every video/LV picture object) |
| `0x1A2258`,`0x1A27F8`,`0x400F0000`,`0x401F0000` | whether resize units are ever used wider than 2048 in stock; whether hardware has a width check | `[code]` static/emulator reachability of all callers incl. computed calls (computed calls are **not** proof of absence); `[camera]` wide trial; hardware trace |
| `0x2413F0`, `0x35C700` | effect of output index >2 (`0x9D305098`); whether hardware accepts output >1920x1080 | `[code]` trace writer of `0x9D305098`; `[camera]` one-variable output-size build (needs many codec/pool immediates; program-flow risk must be named) |
| `0xAD332`, `0xAD2C8`, `0xC745C`, `0xC7460` | where the encoder takes its picture size; hardware width limit; whether layout class 4 saturates | `[code]` trace callers of `0xAD2C8` and the codec program (`0xB1400`–`0xCD224` `[doc claim]`); `[camera]` an encoder-size build (program-flow change, name the risk) |
| `0x81346`, `0x75618`–`0x83976`, SPS level byte | width/height field address in the MOV sample description; H.264 level-byte origin; whether playback checks level | `[code]` trace `avc1`/`tkhd`/`stsd` box writes for 16-bit size stores; off-card inspection of a recorded clip's atoms and SPS; `[camera]` playback of a level-4.0 file |
| `0x6D6D4`, `0x6D794`, `0x609BE`, `0x8A94C`, `0x8A960` | whether 37.6 MB of frame buffers is free; meanings of `0x50014104`/`0x50014108`; which of the codec work-area registers limit playback | `[code]` trace pool setup `0x6D6D4` → `0x609BE` and the memory map; `[emulator]` two-task codec model; `[camera]` memory read |
| `0x8A974`/`0x5001410C` | whether the 11-bit pitch mask limits **recording** (agent A studies it); consumer chain | `[code]` trace all callers of `0x8A974` and `0x8A990`; `[emulator]` codec-init run; `[camera]` recording test with a wider saved file |
| `0x6FC62`, `0xD2C60`, `0x70C82`, `0x70F56`, `0x71172`, `0x70B2A` | no width/height limit proven; which of the four size checks governs normal play; H.264 level 4.1 / decoder throughput | `[code]`/`[emulator]` validator and consumer census; `[camera]` playback of a wider-than-1920 clip plus `ffprobe` of `stsz`; `[doc claim]` `PLAYBACK-FIX-DESIGN.md` R10/R21 |
| `0x1A2A34` callers `0x232EE0`,`0x246372`,`0x246940`,`0x246DAA` | exact owners of these tile-address callers; whether the 64×16 geometry forces width/rows multiples | `[code]` function-boundary + caller trace; `[emulator]` tile addressing for non-multiple widths; `[camera]` a non-multiple width build |
| `0xCFD48`, `0x35C5D8` | what their mode indices select for sizes | `[code]` trace writers of the dispatch index (`settings+0x10`, `[R14+0x1C]`, caller of `0x63498`) and map to `0x35C5D8`, `0xCFD48`, `0xCED6C`, `0xCED98`, `0x6F0640` |
| `0x1259E2`, `+0x6E0`, `+0xC60`, `+0x1C91` | whether sensor row fields are 12-bit packed (bit-reversed stream) and the real max picture rows at a given frame rate | `[code]` decode `0x126492` segment tables `0x280E5C/0x280E60/0x280E7C`; `[emulator]` `SensorProof` with seeded rates; `[camera]` timed frame-rate run |

### Tagged summary (≤300 words)

`[code]` Field widths are now exact: `0x35C700`, `0x35D738`, `0x35ECE8` and `0x30F4A8` width/height/pitch
fields are big-endian 16-bit (`0..65535`); colour offsets, row jumps and the picture slot are 32-bit;
chip-2 geometry words are 32-bit; `0x1DBB84` writes a 16-bit `0x4000D106`; `0xAD332` stores 16-bit
1920/1088 and a byte `width/16` (`0..4080` px); `0x8A974` masks pitch to 11 bits (`0..2047`). `[code]`
No width check was found in the picture setup, resize or encoder driver ranges (static scan only).
`[code]` 64-pixel rounding `(w+63)&-64` at `0x52F9E`–`0x52FAE` and 64×16 tile arithmetic at `0x1A2A34`
are proven; "width multiple of 64, rows multiple of 16" is `[inference]`. `[code]` Playback proves only
GOP length (12/15/24/30, `0x6FC62`) and `0x300000` stream size; no width/height limit. `[emulator]`
Stock control first: `WideProof` on the decoded stock image and on `PLAY6B` both give 1984×1116 pictures
ending at 3,333,120 of 4,128,768, ratio 264/264, out 1920×1080, no failed checks; the only difference is
the base's start 2014. `[emulator]` In-memory trials: 2240→3,763,200 (298/264), 2432→4,085,760
(324/264), 2560×1052→4,055,040 (341/249), 2560×1116→4,300,800 `"TOO BIG"` unless the slot is `0x420000`.
`[camera]` The first observed limiter is the 2048-column incoming row at `0x4000D106`; 4064 works,
2432 wide A damaged. `[unknown]` Hardware acceptance at every stage, MOV size field, level byte, frame
buffer headroom, playback width/height. `[doc claim]`/`[inference]` are never answers; `[emulator]` is
never `[camera]`.

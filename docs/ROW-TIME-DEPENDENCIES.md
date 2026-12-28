# Row-time dependencies: static inventory (2026-12-26)

**Assignment (joint paper study, OpenCode half):** a complete inventory of every
value that depends on the row time or frame length — chip 1 pages `0xF0`/`0x07`/`0x04`
and lists, chip 2 timing registers (`0x312`, `0x32E`, `0x302` and any other),
exposure and anti-flicker tables, focus timing, recorder/pacer timing, and any code
that computes times from a constant row time. For each: address, stock values per
row time, how the stock values relate to the row time (formula **only** where the
stock sets prove it), and whether FAST1 (ids 72–74) changed it consistently. Also:
which stock row times exist at all, for full-width and for 1/3-width modes.

**Not my half (deliberately not answered here):** why FAST1 failed, and whether the
data path (sensor link, chip 2, processor input) can carry full-width rows faster
than 686 units. Those belong to Claude Code. No build, flash, SD, USB, commit or
push; static reading of the decoded image, the full disassembly, patch DB and docs
only. Recovery from a bad main program is not proven — this is a paper study.

**Sources:** decoded stock image
`%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`
(mem = image offset + `0x40000`, big-endian); `d3200-b1-full.asm`;
`tools/d3200-0104-patches.json`; `docs/ONE-TO-ONE-TEST.md` (stages 2c/2d/2e/4/5),
`docs/FIRMWARE-MAP.md`, `docs/FIRMWARE-FULL-MAP.md`, `docs/KNOWLEDGE-MAP.md`,
`docs/WIDER-VIDEO.md`, `tools/fr-harness/SensorProof.java`.
**Tags:** `[code]` disassembly/decoded image/patch DB; `[camera]` camera-observed
(quoted from earlier docs/snapshots); `[emulator]` harness result; `[inference]`
reasoning; `[unknown]` not established.

---

## 1. Unit, clock, and the one proven formula

- The row time is a 12-bit value in **units of 1/20.25 MHz** (49.38 ns): 686 units
  = 33.88 us, 574 = 28.35 us, 448 = 22.12 us (`ONE-TO-ONE-TEST.md` stage 4,
  `FIRMWARE-MAP.md` line 125) `[code]`+`[inference]`.
- **Proven by all stock video sets** `[code]`:
  `frame rate = 20.25e6 / (row_time × frame_length)`. Decoded from the rate-slot
  tables below (`+0x1C91` row time, `+0xC61` frame length), the five populated
  slots give 23.98/23.99, 25.00, 29.97/29.99, 50.00/50.03, 59.95/59.97 fps
  (§2.3). This is why **frame length must scale as 1/row_time** for a fixed frame
  rate; it is the only row-time relationship the stock sets prove exactly.
- A **14-unit step** is shared by Nikon's video row times and chip 2's `0x32E`
  (stage 4 note, lines 482–491): 448 = 32×14, 574 = 41×14, 686 = 49×14
  `[code]`+`[inference]`. Whether intermediate values work is `[unknown]`.

### 1.1 Encoding of the row-time field `[code]`

Chip-1 page-1 lists and the page-`0xF0` lists are **bit-reversed byte streams**
(`SensorProof.java`: "stream = first register address, then registers 1.. in
order, all bit-reversed"; `FIRMWARE-MAP.md` line 109). A row-time 2-byte field
at an odd offset decodes as:

```
value = bitrev16( big_endian_16(rom_bytes) ) & 0x3FF   (10-bit row time)
```

Verified against four independent points `[code]`: `C7 8C` → `0x31E3` → 483;
`03 8C` → `0x31C0` → 448; `75 6C` → `0x36AE` → 686 (id 57);
`7C 4C` → `0x323E` → 574 (id 72). `FIRMWARE-MAP.md` line 125 says "low 12
bits of the first value"; low 10 bits are sufficient for every stock/patched
value `< 1024`, so the 12-bit reading and this one agree on all observed data
`[code]`.

---

## 2. Which stock row times exist at all

### 2.1 Chip 1 page `0xF0` lists (block `0x296C00`, stride `0x190` per list)

Nine lists starting at block `+0xD80`, row-time field at list start `+1`
(`FIRMWARE-MAP.md`: "photo +0xD80, live view/video +0x1230, 0x190 per list";
`+0x1230` = `+0xD80` + 3×`0x190`) `[code]`:

| list | block offset | mem | row time (units) | us @20.25 MHz | width class |
|---|---|---|---|---|---|
| 0 (photo) | `+0xD81` | `0x297981` | 882 | 43.6 | full width, every row |
| 1 (photo) | `+0xF11` | `0x297B11` | 917 | 45.3 | full width |
| 2 (photo) | `+0x10A1` | `0x297CA1` | 903 | 44.6 | full width |
| 3 (video/LV 0) | `+0x1231` | `0x297E31` | 483 | 23.9 | 1/3-width, every 3rd/5th row |
| 4 (video/LV 1) | `+0x13C1` | `0x297FC1` | 448 | 22.1 | 1/3-width |
| 5 (video/LV 2) | `+0x1551` | `0x298151` | 483 | 23.9 | 1/3-width |
| 6 (unused FW 3) | `+0x16E1` | `0x2982E1` | **686** | 33.9 | **full-width, unused** |
| 7 (unused FW 4) | `+0x1871` | `0x298471` | **686** | 33.9 | **full-width, unused** |
| 8 (unused FW 5) | `+0x1A01` | `0x298601` | **686** | 33.9 | **full-width, unused** |

`FIRMWARE-MAP.md` lines 127–132: "video lists 0-2 (… 1/3 of the columns):
448-483 units"; "photo lists 0-2 (every row, full width): 882-917 units";
"video lists 3-4: 686 units, no code found that selects them". Lists 3–4 of the
unused set are said to pair with page-1 code 5 (every row, 0–4023, frame length
4216 → 7.00 fps) `[inference]`. `ONE-TO-ONE-TEST.md` line 103 calls it "the
unused full-width live-view set (list 5, page-0xF0 list 3)".

**Answer:** stock **full-width** row times are **882, 903, 917** (photo) and
**686** (unused full-width video/LV). Stock **1/3-width** row times are **448,
469, 483** (469 appears only in the 60 fps rate slot, §2.3). **No stock full-width
row time is ≤ 578 units**, the value the study says full-height 30 fps needs
`[code]`+`[camera]`; `FIRMWARE-MAP.md` line 164: "30 fps needs 28.6 us or less.
No full-width list is that fast". 574 (FAST1) and 578 are **not** stock values.

### 2.2 Rate-slot row-time table (block `+0x1C91`, stride `0x25` per slot, `0x1BC` per list)

Decoded with §1.1 `[code]` (sites from ids 57/72/76/84); lists 0–2 are the three
chip-1 page-1 lists used by video/LV, slots 0–5 the six rate slots:

| slot | list 0 (`+0x1C91`) | list 1 (`+0x1E4D`) | list 2 (`+0x2009`) | nominal rate |
|---|---|---|---|---|
| 0 | 483 | 448 | 483 | 24 fps |
| 1 | 483 | 448 | 483 | 25 fps |
| 2 | 483 | 448 | 483 | 30 fps |
| 3 | 483 | 448 | 483 | 50 fps |
| 4 | 469 | 448 | 469 | 60 fps |
| 5 | 448 | 448 | 448 | special short frame |

`ONE-TO-ONE-TEST.md` line 182 gives 483/448/483 for slot 0; id 76/84 sites at
`+0x1CB6`, `+0x1E72`, `+0x202E` are slot 1. All are **Class A data**.

### 2.3 Frame-length table (block `+0xC61`, stride 8 per slot, `0x60` per list)

Decoded as `bitrev16(word) & 0xFFF` `[code]`; sites from ids 57/72/76/84:

| slot | list 0 (`+0xC61`) | list 1 (`+0xCC1`) | list 2 (`+0xD21`) | implied fps (list 0 / list 1) |
|---|---|---|---|---|
| 0 | 1748 | 1885 | 1748 | 23.985 / 23.979 |
| 1 | 1677 | 1808 | 1677 | 25.000 / 25.000 |
| 2 | 1398 | 1508 | 1398 | 29.990 / 29.974 |
| 3 | 838 | 904 | 838 | 50.030 / 50.001 |
| 4 | 720 | 754 | 720 | 59.968 / 59.948 |
| 5 | 66 | 66 | 66 | 684.86 (1.46 ms — short frame) |

`ONE-TO-ONE-TEST.md` line 183 gives 1748/1885/1748 for slot 0;
`FIRMWARE-MAP.md` line 122 gives list 1's 1885/1808/1508/904/754. These are
the chip-1 page **0x07–0x09** "frame length in rows" fields (page-1 list base
`+0x6E0`, `0x80` B per code), replaced per frame rate from this table
(`FIRMWARE-MAP.md` lines 108–114) `[code]`.

---

## 3. Complete inventory of row-time / frame-length dependent values

Mem = `0x296C00 + block offset` unless the address is given as a full mem
address. "FAST1" = ids 72 (11 sites), 73 (3 sites), 74 (1 site); FAST1 build
`FAST1`/ids 8,24,40,53,54,56,58,60,68,70,71,72,73,74, MD5
`7476abb6d9291d808b7416e135736efc` (`ONE-TO-ONE-TEST.md` line 475) `[camera]`.

| # | What | Address / table | Stock values per row time | Relation proven by stock sets? | FAST1 consistency |
|---|---|---|---|---|---|
| 1 | **Chip 1 page `0xF0` row time**, 9 lists | block `+0xD80 + i*0x190 + 1`, i=0..8 (`0x297981`…`0x298601`) | full width 882/917/903; 1/3-width 483/448/483; unused full width 686/686/686 | row time in 1/20.25 MHz units; `row_time × frame_length` reproduces all 5 video frame rates to 0.1% `[code]` | **Not changed.** ids 57/72 replace the row time elsewhere (row 3), not in the page-`0xF0` lists. id 68/70/71+56 make the camera use the 1080p list; which page-`0xF0` list is selected at runtime is `[unknown]` |
| 2 | **Chip 1 page `0x07–0x09` frame length in page-1 lists** | block `+0x6E0 + code*0x80`, `0x80` B per code, codes 0–10 | per rate: 1748/1885/1748 (24 fps), 1677/1808 (25), 1398/1508 (30), 838/904 (50), 720/754 (60), 66 (short) | `frame_length = 20.25e6 / (fps × row_time)` `[code]` | **Changed consistently**: id 72 sets 1471 rows for slot 0 lists 0–2; 574×1471 = 844,354 units = 41.70 ms ≈ 23.98 fps, matching the 686 build's 686×1231 = 844,466 (§4) |
| 3 | **Rate-slot row time** (3 lists × 6 slots, Class A) | `0x298891`(`+0x1C91`), `0x298A4D`(`+0x1E4D`), `0x298C09`(`+0x2009`); stride `0x25`/slot, `0x1BC`/list | slot 0: 483/448/483 | 14-unit steps; 448 = 32 steps, 483 ≈ 34.5 | **Yes**: all three → 574 (`7C 4C`) |
| 4 | **Rate-slot frame length** (3 lists × 6 slots, Class A) | `0x297861`(`+0xC61`), `0x2978C1`(`+0xCC1`), `0x297921`(`+0xD21`); stride 8/slot, `0x60`/list | slot 0: 1748/1885/1748 | proven formula (§1) | **Yes**: all three → 1471 (`FD A0`); keeps `row_time × frame_length` at the 24 fps period (§4) |
| 5 | **Exposure-start-row table** (chip 1 page `0x04–0x06`), 241 4-byte entries × `0x3C4` stride | block `+0x2360 + idx*0x3C4`; slot 0 lists 0–2 = idx 3,4,5 → `0x299AAC`(`+0x2EAC`), `0x299E70`(`+0x3270`), `0x29A234`(`+0x3634`); slot 1 lists 0–2 = idx 6,7,8 → `0x29A5F8`, `0x29A9BC`, `0x29AD80` | rows for the old timing; e.g. slot 0 list 0 first word `0x20736000`, last `0x20A00000` `[code]` | **Proven**: `exposure_time = (frame_length − start_row) × row_time` (`ONE-TO-ONE-TEST.md` line 191). id 57's formula `new = 1231 − (old_frame_length − old) × old_units / 686`, clamped 5…1225; rounding ≤ 7% at shortest exposures `[code]`+`[inference]` | **Yes**: id 72 rewrote all three (964 B each) with the same formula for 574; first word `0x209DA000`, last `0x20A00000`; stage 4 line 505: "the same formulas with 686 units reproduce ids 57, 59 and 61 exactly" |
| 6 | **Anti-flicker exposure table** | block `+0x9FB0 + idx*0x20`, 32 B/entry (8 4-byte words); slot 0 lists 0–2 = idx 3,4,5 → `0x2A0C10`, `0x2A0C30`, `0x2A0C50`; slot 1 lists 0–2 = idx 6,7,8 → `0x2A0C70`, `0x2A0C90`, `0x2A0CB0` | shutter speeds 1/25, 1/30, 1/50, 1/60, 1/100, 1/120 s; slot 0 list 0 first word `0x204CA000`, last `0x20A00000` | Same formula as row 5 (`ONE-TO-ONE-TEST.md` line 255, id 59/73 notes) `[code]` | **Yes**: id 73 rewrote all three (32 B each), first word `0x20FA2000`, last `0x20A00000` |
| 7 | **Chip 2 register `0x312`**, code 8 (1080p) list | block `+0xA81C` = `+0xA810` word 3, mem `0x2A141C` | `0x852` (448-unit video), `0xC91` (686), `0xC92`/`0xEA6` in other lists | `0x312 ≈ 0x32E/64 + 81` in both stock sets (stage 4 line 490): 0x20000/64+81 = 0x851 ≈ 0x852; 0x31000/64+81 = 0xC91 ✓ `[inference]` | **Yes**: id 72 → `0xA91` (`31 20 0A 91`); 0x29000/64+81 = 0xA91 ✓ |
| 8 | **Chip 2 register `0x32E`**, code 8 (1080p) list | block `+0xA83C` = `+0xA810` word 11, mem `0x2A143C` | `0x20000` (448), `0x31000` (686), `0x39800` (photo) | **Proven by stock sets** `[code]`: `0x32E = (row_time/14) × 0x1000` for the video/full-width sets: 448/14=32 → `0x20000`; 686/14=49 → `0x31000`; 574/14=41 → `0x29000`. Photo `0x39800` = 57.5 steps (805 units) does **not** equal any photo row time (882/903/917) → 14-unit-step reading is video-only `[inference]` | **Yes**: id 72 → `0x29000` (`32 E2 90 00`), consistent with 574/14 = 41 steps |
| 9 | **Chip 2 register `0x302`** (asked explicitly) | 11 register lists, `+0xA420 + i*0x70` (28 words each, 12-bit reg + 20-bit value); `0x302` is word 0 of each | 0x228, 0x128, 0x228, 0x228, 0xFF0, 0xFF0, 0x560, 0x348, 0x490, 0x2D0, 0x42 — **varies within the same `0x32E`/`0x312` group** (e.g. lists 4,7,8,9,10 all `0x20000`/`0x852` but `0x302` = 0x228/0x560/0x348/0x490/0x2D0) | **No row-time relation found** `[code]`: `0x302` is list/geometry dependent, not row-time dependent | **Not changed by FAST1** (ids 72–74 have no site in `+0xA420`–`+0xA8F0` except the two `0x312`/`0x32E` words). Consistency with the row time is therefore not required by the stock sets |
| 10 | **Other chip 2 registers in the same 0x70-byte lists** | `+0xA420 + i*0x70`, words `0x303`, `0x305`, `0x313`, `0x31C`, `0x31D`, `0x31E`, `0x31F`, `0x320`, `0x321`, `0x331`, `0x332` | `0x31C` = 0x5C14 (video) / 0x5C28 (photo); `0x31E` = 0x202, `0x320`=1, `0x321`=2, `0x332`=5 constant in all 10 live lists | No proven row-time relation; they separate photo vs video **width groups**, not speeds `[code]` | **Not changed by FAST1**; no stock evidence requires it |
| 11 | **Chip-2 geometry block** (the other chip-2 table) | block `+0xB368`, `0x134` B/entry, codes 6–10 use entries 1–5; entry 3 (1080p) at `+0xB70C` on | width/column pairs (1006 → 2012 via id 68), rows, starts | Width/geometry formulas (`FIRMWARE-MAP.md` lines 134–141, 170–172); **no row-time relation** `[code]` | Not changed by FAST1 (id 68/70/71 already in the build) |
| 12 | **Focus row-time constant C** (code that computes times from a constant row time) | `0x1D4E5C`, `0x1D4E88` and twins `0x1D5C48`, `0x1D5C6A`: `LDI:20 #0x01BA6` → `MULU`, `LSR #8` | `0x1BA6`/256 = **27.65 ticks per row**; at 1.25 MHz = **22.12 us**, the normal (448-unit) video row time | `start = frame_time + first_row × C − exposure_time`; `end = frame_time + last_row × C` (`ONE-TO-ONE-TEST.md` lines 272–278) `[code]` | **Not changed** (shared by all LV/video modes; changing it would spoil AF elsewhere, line 281). This is a **known residual inconsistency** for any row time ≠ 448, including 686 and 574; id 61/74 patch the *start* times only (row 13) |
| 13 | **Focus exposure-time table** `0x31D51C`, rate 3 (24 fps), 313 4-byte entries | patch site `0x31E3C8`, 1252 B; table base `0x31D51C`; companion `0x31D4F8` | first word `0x0000C5CB` (50635 ticks); last `0x0000008A` | Exposure times fit the same **1.25 MHz** clock; id 61 moves the calculated exposure start 5.71 ms later = 486 rows × (33.88 − 22.12 us) (`ONE-TO-ONE-TEST.md` lines 275–282, id 61 notes) `[code]`+`[inference]` | **Yes, by the same rule**: id 74 → first word `0x0000B704` (3783 ticks earlier than stock, 3.03 ms); id 61 (686 build) → `0x0000A9E4` (7143 ticks earlier). Stage 4 line 501: "7143 ticks earlier → 3783 ticks earlier". **End-time stays ~7.7 ms early** because C (row 12) is shared |
| 14 | **Recorder/pacer rate selection** | function `0x23F280`, rate from `[0x680060C9]`, jump table `0x35C5D8` (5 entries → `0x23F2B8/BC/C0/C4/C8`), leaf immediates at `0x23F2BA`(#0), `0x23F2BE`(#5), `0x23F2C2`(#2), `0x23F2C6`(#4), `0x23F2C8`(#1) passed to `0x5EFA8` | slot 0(24fps)→0, slot 1(25)→5, slot 2(30)→2, slot 3(50)→4, slot 4(60)→1 | **Rate-slot dependent, not row-time dependent** `[code]`. It must agree with the sensor's actual frame rate: id 97 (`0x23F2BE` `#5`→`#2`, `Camera-Confirmed` in `FPS30B`) fixed the 33-frame stop caused by patch 77 moving 30 fps movies to slot 1, which also moved the encode timer to 25 fps `[camera]` | **Not changed by FAST1** (24 fps test; slot 0 unchanged). A 30 fps full-height build would need its own slot/pacer agreement — outside this inventory |
| 15 | **Movie rate-slot selector** | `0x1DABF6` (rate→slot), `0x1DAC44` (`LDI:8 #2`, id 77 → 1), `0x1DAC52` (capture mode→state, table `0x320ED0`), `0x124AE6` (state→code) | slot 2 = 30 fps, slot 1 = 25 fps, slot 0 = 24 fps | Selects which row-time/frame-length slot is used; **no arithmetic on row time** `[code]` | **Not changed by FAST1** (id 60 was in FAST1's build: it maps menu 30/25 → 24, so slot 0 stays selected; `ONE-TO-ONE-TEST.md` line 207: LV always uses slot 2) |
| 16 | **Settings-from-file pointer immediates** (id 58, needed for all Class A changes above) | `0x124B36` (exposure), `0x12620C` (chip 2 mode change), `0x1260C6` (chip 2 update): `LDI:32 #0x9D9E4294` → `#0x195F6C` | — | Makes the three routines read the default block in the firmware image instead of the flash copy `[code]` | **Present** in FAST1 (id 58), unchanged from the 686 build |
| 17 | **Incoming row length** `0x4000D106` | `0x1DBB84`/`0x1DBB86` (id 70: `0x800`→`0xFE0`, 4064); `0x1DBB80`–`0x1DBB9C` | 6080 for readout state 1, else 2048 | **Width, not time**; `ISP-EEPROM-MAP.md` line 136, `FIRMWARE-MAP.md` line 173 `[code]` | Not a row-time value; id 70 present in FAST1, unchanged |
| 18 | **Page-`0xF0` "eight bytes"** | within each `0x190`-byte page-`0xF0` list; `ONE-TO-ONE-TEST.md` lines 103–105, 221 | differ between the unused full-width set and stage 1; photo lists keep them at video values | `[unknown]` — meaning and any dependence on row time unproven | **Not changed by ids 57/72** ("Not covered: eight bytes on page 0xF0 also differ in the unused set… they are left alone"). A full 0x190-byte diff of list 3 (483) vs list 6 (686) found **103 differing bytes**, so more than eight bytes change between the two stock sets; which eight the note means is `[unknown]` |

---

## 4. FAST1 (ids 72–74) consistency assessment `[code]`

FAST1 = `CENTRE2` (ids 8,24,40,53,54,56–61,68,70,71) with ids 57/59/61
**replaced** by 72/73/74. 1816 bytes differ from `CENTRE2`
(`ONE-TO-ONE-TEST.md` line 503) `[camera]`.

| Site (mem) | Group | `CENTRE2` (686) | FAST1 (574) | Consistent? |
|---|---|---|---|---|
| `0x297861`, `0x2978C1`, `0x297921` | frame length, 3×2 B | 1231 rows | **1471 rows** | ✓ 574×1471 = **844,354 units** = 41.70 ms ≈ 23.98 fps; 686×1231 = **844,466** (41.70 ms) — same frame period |
| `0x298891`, `0x298A4D`, `0x298C09` | row time, 3×2 B | 686 | **574** | ✓ same 14-unit step family (49→41) |
| `0x299AAC`, `0x299E70`, `0x29A234` | exposure tables, 3×964 B | for 686 | for 574 (same formula) | ✓ |
| `0x2A0C10`, `0x2A0C30`, `0x2A0C50` | anti-flicker, 3×32 B | for 686 | for 574 (same formula) | ✓ |
| `0x2A141C` | chip 2 `0x312` | `0xC91` | **`0xA91`** | ✓ `0x29000/64 + 81` |
| `0x2A143C` | chip 2 `0x32E` | `0x31000` | **`0x29000`** | ✓ 41 steps × `0x1000` |
| `0x31E3C8` | focus start times, 1252 B | 7143 ticks earlier | **3783 ticks earlier** | ✓ same rule as id 61 |

**Everything FAST1 touched was changed consistently with its own 574-unit
design** `[code]`: stage 4 line 505 ("the same formulas with 686 units reproduce
ids 57, 59 and 61 exactly"), and the emulator result (line 507): 23.983 fps,
timing changes only at 24 fps, chip 2 values only for 1080p, anti-flicker
shutter times within 0.03 ms, picture engine/capture block/30 fps focus times
unchanged `[emulator]`.

**Values FAST1 did NOT change that a complete inventory must flag** `[code]`:
- chip 1 page-`0xF0` row-time lists (row 1) and their "eight bytes" (row 18);
- the shared focus constant `C = 0x1BA6` (row 12) → AF **end** times still
  assume 22.12 us/row;
- chip 2 `0x302` and the other 0x70-byte-list registers (rows 9–10) — stock
  sets show no row-time dependence, so no requirement;
- the pacer/rate-slot machinery (rows 14–15) — FAST1 is a 24 fps test;
- frame length/exposure/anti-flicker entries for **slots 1–5** (only slot 0
  lists 0–2 changed), so 25/30/50/60 fps and live view keep stock timing;
- chip-2 register lists other than code 8 (`+0xA810`);
- the 30 fps slot/pacer fix id 97 came later and is not in FAST1.

Camera outcome (quoted, not analysed here — Claude Code's half): "recording
interrupted", camera froze, no 1080p clip; 720p 60 (`DSC_1556`) played through;
`ALLWORKING` restored (`ONE-TO-ONE-TEST.md` lines 517–519) `[camera]`.

---

## 5. What the stock sets prove, and what remains open

**Proven by stock sets** `[code]`:
1. `frame rate = 20.25e6 / (row_time × frame_length)` (five rate slots, two
   lists each, all within 0.1%).
2. `exposure_time = (frame_length − start_row) × row_time` (chip 1 page 0x04–0x06,
   `ONE-TO-ONE-TEST.md` line 191).
3. `0x32E = (row_time/14) × 0x1000` for the video/full-width video sets.
4. `0x312 ≈ 0x32E/64 + 81` (approximate, two stock sets; `[inference]` for the
   exact "+81" and for intermediate values).
5. Focus times use a **1.25 MHz** clock with `C = 0x1BA6/256 = 27.65 ticks/row`
   = 22.12 us, i.e. the 448-unit video row time — so AF timing is inherently
   tied to the *stock* row time and cannot follow a changed one without a patch.

**Open** `[unknown]`:
- Which of the three lists 0–2 the camera actually uses at runtime
  (`ONE-TO-ONE-TEST.md` line 190); ids 57/72 change all three.
- Which page-`0xF0` list is selected for a given mode, and the meaning of the
  "eight bytes" / the 103 differing bytes between stock row-time groups.
- Whether any code besides the four `0x1BA6` sites computes time from a constant
  row time (no other such constant was found in the disassembly; a hidden
  table-driven computation cannot be excluded).
- The unit/meaning of `0x302`, `0x31C`, `0x31E` and the page-`0xF0`/`0xF3`
  constant bytes.
- Whether the sensor/chip 2 can carry full-width rows faster than 686 units, and
  why FAST1 failed — **Claude Code's half**, not answered here.
- Whether a 578-unit row time (full-height 30 fps) has any stock analogue: it
  does not; 574 and 578 are new values `[code]`+`[inference]`.

**Recovery caveat** (for any future build proposal): the updater is part of the
main program; if a build stops it before the menu, there is **no proven
recovery** (`BRICK-SAFETY.md` correction 2026-12-26) `[code]`+`[unknown]`.
Nothing in this document was built or flashed.

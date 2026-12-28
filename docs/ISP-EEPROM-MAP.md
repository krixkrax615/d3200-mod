# ISP / metering registers and the EEPROM persistence question — D3200 1.04 (b830104a)

Dated: **2026-12-26** (reverse-engineering session, re-verified after the premise correction).
Sources: full disassembly `d3200-b1-full.asm`, image `b830104a.bin` (mem = file offset + 0x40000),
`docs/KNOWLEDGE-MAP.md` §2/§8, `docs/FIRMWARE-MAP.md`, `docs/RECORDING-FLOW.md`,
`docs/MENU-SETTINGS-MAP.md` §2b.

**Premises used (corrected 2026-12-26):**
- The firmware image occupies mem `0x40000`–`0xCBFFFD`. Constants inside that range are
  code/data addresses or sizes, not hardware registers. An earlier "hardware map" built by
  sweeping `LDI:32` immediates is withdrawn.
- Register blocks named here (`0x4000xxxx`, `0x400Fxxxx`, `0x5001xxxx`) sit outside the image
  and are only called hardware when a store/load instruction targets them.
- `0x4005xxxx` = HDMI output. `0x30B11C` = HDMI task message handler jump table. Neither is
  the picture path. `0x129762` = raw-capture/`0x6F00xxxx` driver, not the sensor driver.

**Evidence labels:** `[camera]` seen on the camera, `[emulator]` seen in the emulator,
`[code]` read from the disassembly/image, `[guess]` my reading with no direct proof,
`[unknown]` no proof either way. Nothing is upgraded from a weaker label to `[camera]`.
**Safety:** this document proposes no changes. Data/value patches only, and none are applied
here (no patch, build, flash, SD copy, USB, commit or push).

---

## 0. Verdicts up front

1. **`0x4000C020`–`C028` is the exposure metering grid**, not an image-processing parameter
   bank. Source table `0x310306` (30 B per capture mode). It measures the incoming sensor
   rows; it is a side path the picture never passes through. Full decode in §1. `[code]`,
   semantics already corroborated in KNOWLEDGE-MAP §8 `[camera]`.
2. **The remaining register families are decodable** to the level in §2–§6: sensor input
   (`0x4000D100`), capture channels (`0x4000D200/D300/D400/D500`), metering write-out
   (`0x4000D800`), three scaler engines (`0x40020000`/`0x400F0000`/`0x401F0000`), and the
   codec block (`0x5001xxxx`).
3. **The EEPROM save/load path for the 97 menu-settings items (`0x9D263xxx`/`0x9D264xxx`) is
   [unknown].** Pieces exist (an EEPROM byte driver, a settings-index table, USB-side
   accessors) but no proven chain ties them together, and no defaults blob for these items
   was found. See §7–§8.
4. **A separate, fully traced non-volatile path exists for the sensor/capture lists block**
   (RAM `0x9D979D64`, ROM default `0x296C00`, NOR flash `0xD40000`/`0xD60000`, "ENDM"
   markers). That block is **not** the 97 menu settings. For it, a patched ROM default does
   **not** take effect on a camera that holds a flash copy. See §8.

---

## 1. The exposure metering grid — `0x4000C020`–`C028`

### 1.1 Register map (field → register)

Written as 16-bit stores from 30-byte per-mode ROM records. Mapping proved at `0x1289D0`–
`0x128AAC` (photo path) and `0x1DB8AA`–`0x1DB8DE` (video/LV path): each record `u16` field is
stored to one register and mirrored into the context struct at `R9+0x4FA0`. `[code]`

| Record field | Register | Meaning |
|---|---|---|
| `+0x00` | `0x4000C020` | **first row** of the grid (incoming sensor rows) `[code]` + `[camera]` (KNOWLEDGE-MAP §8) |
| `+0x02` | `0x4000C022` | **first column** `[code]`/`[camera]` |
| `+0x04` | `0x4000C024` | **block height** in pixels `[code]`/`[camera]` |
| `+0x06` | `0x4000C026` | **block width** in pixels `[code]`/`[camera]` |
| `+0x08` | `0x4000C028` | **block grid = (rows << 8) \| cols** — `0x1218` = 18×24 blocks `[code]`/`[camera]` |
| `+0x0A` | `0x4000C050` | always 0 in every ROM record `[code]`; meaning `[unknown]` |
| `+0x0C` | `0x4000C052` | always 0 `[code]`; meaning `[unknown]` |
| `+0x0E` | `0x4000C054` | duplicate of block height (`+0x04`) in every record `[code]`; why duplicated `[unknown]` |
| `+0x10` | `0x4000C056` | duplicate of block width (`+0x06`) `[code]` |
| `+0x12` | `0x4000C062` | constant `0x0020` (32) in every record `[code]`; meaning `[unknown]` |
| `+0x14`–`+0x1A` | `0x4000C064`–`C06A` | all zero in every record `[code]`; meaning `[unknown]` |
| `+0x1C` | *(not written)* | record metadata `0x0101`/`0x0201`/`0x0202`; never stored to the bank in the code read `[code]`; meaning `[unknown]` |

The live-view writers `0x1D8F1E`/`0x1D8F96` update only the subset
`C020,C022,C024,C026,C028,C054,C056` per change `[code]` — consistent with the grid window
and its duplicate pair being the dynamic part.

### 1.2 Source tables (30 B per mode, big-endian u16 fields)

`[code]`/`[data]` — dumped from the image. Field names as in §1.1.

**Video / capture-mode table `0x310306`** (written by `0x1DB6F2`/`0x1DBC8A`; record = mode × 30):

| mode | mem | row | col | blk H×W | blocks | notes |
|---|---|---|---|---|---|---|
| 0 | `0x310306` | 21 | 47 | 60×80 | 22×24 | |
| 1 | `0x310324` | 21 | 47 | 60×80 | 22×24 | |
| 2 | `0x310342` | 53 | 225 | 88×84 | 18×24 | |
| 3 | `0x310360` | 197 | 225 | 72×84 | 18×24 | |
| **4** | `0x31037E` | **37** | **47** | **60×80** | **18×24** | 1080p; columns 47–1967 = 47+24×80 `[camera]` (KNOWLEDGE-MAP §8) |
| 5 | `0x31039C` | 27 | 47 | 36×80 | 18×24 | |
| 6 | `0x3103BA` | 21 | 47 | 60×80 | 22×24 | |
| **7** | `0x3103D8` | **37** | **47** | **60×80** | **18×24** | 1080p twin of mode 4 |

**LV table `0x3102E8`** (writer `0x1D8EAC` region, `0x1D8F1E`/`0x1D8F96`) `[code]`:
mode 0: row 1, col 15, 4×124, 16×24. mode 1 (`0x310306`): row 21, col 47, 60×80, 22×24.

**Photo tables** (writer `0x12884E`) `[code]`: table A `0x310432` (e.g. row 71, col 13,
124×188, 32×32 blocks), table B `0x3104E6` (e.g. row 71, col 45, 124×248, 32×24), selected
by a branch on bit 4 of a context halfword at `R9+0x1A8` and a sub-index
(`byte[R9+0x315E] × 180`).

### 1.3 Where the numbers go (the metering loop)

`[code]`, consistent with KNOWLEDGE-MAP §8 `[camera]`:
- `0x4000D800`+ writes the block results into the metering frame record: `+0x60` brightness,
  `+0x4000` colour sums, `+0x14000` counts (KNOWLEDGE-MAP §8). Pointer registers seen in
  code at `0x1DB81E`–`0x1DB85C`: `D800+0x68/0x6C/0x7C/0x80/0x84` receive buffer base and
  base+`0x4000`/`0x68000`/`0x14000`/`0x18000`; `D800+0x88`–`0x90` receive `0x100/0x400/0x100/0x1400/0x400`
  `[code]`; meaning of the per-field constants `[unknown]`.
- Interrupt `0x129A78`, task `0x127B9C`, then LVAE `0x1CC71E`–`0x1D3598` consumes the counts;
  LVAE uses only block sizes and counts, never the grid start (KNOWLEDGE-MAP §8 `[code]`).
- Result: exposure (shutter `0x68006044`, gain `0x68006030` — names `[inference]` per
  KNOWLEDGE-MAP §8) is sent to the sensor by task `0x123640` via `0x125B0C`.

**Coordinate frame:** incoming sensor row (strong `[inference]`, KNOWLEDGE-MAP §8; PROBE9
`[camera]` agrees). A moved grid needs no other LVAE change.

### 1.4 The rest of `0x4000C0xx` (fixed constants)

Written only in the init/reset routines `0x12884E` (photo), `0x1D662A` (reset path) `[code]`:

| Registers | Values | Status |
|---|---|---|
| `C030`,`C032`,`C034`,`C036` | `0x74`,`0x38`,`0x38`,`0x1C` (116,56,56,28) | `[code]` what is written; meaning `[unknown]` |
| `C040`,`C042`,`C044`,`C046` | branch A: `0x3E80`,`0x1DF6`,`0x3E80`,`0x27E6`; branch B: all `0x36B0` | `[code]`; meaning `[unknown]` |
| `C048`,`C04A`,`C04C`,`C04E` | branch A: all `0x80`; branch B: `0x13D`,`0x27`,`0x13D`,`0x27` | `[code]`; meaning `[unknown]` |

Branch selected by bit 4 of halfword at `R9+0x1A8` (`0x1288F8`) `[code]`. Hypotheses
(metering weights, analog setup) are `[guess]` only — no reader code exists: all 182
references to `0x4000Cxxx` in the listing are `STH` stores `[code]`, so the meanings live in
the hardware block and cannot be proved from software alone.

---

## 2. Sensor input block — `0x4000D100` / `D104` / `D106`

| Register | What is written | Evidence |
|---|---|---|
| `0x4000D104` | always 0 (`0x1DBB76`–`0x1DBB7E`, `0x128F48`) | `[code]`; purpose `[unknown]` |
| `0x4000D106` | **row length.** At `0x1DBB80`–`0x1DBB9C`: if `R8 == 1` → `0x17C0` (6080), else → `0x800` (2048). At `0x128F84`–`0x128F9C`: `0x17C0` (6080) or `0x1800` (6144) on a condition involving `0x9D264599` bit 2 and context bytes | `[code]`. **Note:** the values written in code are 2048 / 6080 / 6144; the camera-tested working values are 2048 and 4064 (KNOWLEDGE-MAP §2 `[camera]`) — 4064 has not been located as an immediate in the code I read, so the complete set of values the firmware writes is `[unknown]` |
| `0x4000D100` | 1 = run (`0x1DBBA0`), 0 = stop (`0x129756`) | `[code]`; exact bit semantics `[unknown]` |

Behavior already established on the camera: rows longer than `D106` are ignored after `D106`
columns (KNOWLEDGE-MAP §2 `[camera]`). FIRMWARE-MAP: `D106` "looks like the length of the
incoming row, not the columns kept" `[code]`/`[camera]` (state 1 has 6080 and keeps 2048).

---

## 3. Capture channels — `0x4000D200` / `D300` / `D400` / `D500`

Four channel blocks of `0x100` bytes. Writer verified at `0x1DBA2A`–`0x1DBAA0` (video) and
`0x128BB8`–`0x128C3A` (photo): a loop over 4 slots steps the base by `0x100`, filling each
from a 0x5C-byte per-capture-mode ROM record (`0x30F4A8` normal, `0x30F110`, `0x30ED78`
readout state 1 — selected at `0x1DB786`–`0x1DB79C`). `[code]`

| Offset in channel | Source (record field) | Meaning |
|---|---|---|
| `+0x42` | `u16` at record `+0x28` + slot×2 | **row start** (name from FIRMWARE-MAP `[code]`; alignment with the written value `[code]`) |
| `+0x44` | `u16` at record `+0x32` + slot×2 | **column start** (FIRMWARE-MAP: stays the same between 3:2 and 16:9 rows that differ in `+0x42`) `[code]` |
| `+0x4C` | `u16` at record `+0x3C` + slot×2 | **rows / 2** (FIRMWARE-MAP `[code]`) |
| `+0x4E` | `u16` at record `+0x46` + slot×2 | **columns kept** `[code]` |
| `+0x50` | `u16` at record `+0x50` + slot×2 | **bytes per row** `[code]` |
| `+0x48` | computed table value + RAM value (`0x1DB9C0`–`0x1DB9CE`) | raw-frame **buffer address** `[code]` |
| `+0x74` | `u32` at record `+0x14` + slot×4 | `[code]`; meaning `[unknown]` |
| `+0x54`,`+0x68`,`+0x6A`,`+0x6C`,`+0x6E`,`+0x5A` | 0 | `[code]`; meaning `[unknown]` |
| `+0x5C`,`+0x60`,`+0x64` | 0xFFFFFFFF | `[code]`; looks like "unlimited/no count" `[guess]` |
| `+0x02` bit `0x4000` | set/cleared per mode (`0x128BBE`, `0x1DB9A0`) | enable flag `[code]` |
| `+0x0C` | `0x8000` on start paths | `[code]`; meaning `[unknown]` |

Raw frames go to 8 slots of `0x2E86A00` bytes (48.8 MB) from `0x80000000`, table `0x287B34`
(FIRMWARE-MAP `[code]`). **The capture block does not feed the video** (RECORDING-FLOW
`[camera]` — moving its start changed nothing on screen).

---

## 4. Metering write-out — `0x4000D800`

Per KNOWLEDGE-MAP §8 `[code]`: this block writes the metering grid's per-block results into
the frame record — `+0x60` brightness, `+0x4000` colour sums, `+0x14000` counts. The
software-visible pointer registers and constants are listed in §1.3. Trigger sequence seen
around it (`0x1D67CE`–`0x1D67E6`, `0x1D9392`–`0x1D93AA`): `D800+0x10 = 0x800`, then
`0x4000D012 = 0x8080`, `DMOVB 0xFE → 0xF0`, `INT #0x40` code `0xD1` — a start/ack dance
`[code]`; exact bit meanings `[unknown]`.

Related control registers seen in the same routines `[code]`:
`0x4000D004 = 0x3000`, `0x4000D006 = 3`, `0x4000D00A = 1`, `0x4000D010 = 0x8300`,
`0x4000D012 = 0x8080` (written at every transfer start). All meanings `[unknown]`.

---

## 5. Scaler engines — `0x40020000` / `0x400F0000` / `0x401F0000`

Three identical engine instances, selected by an id 0/1/2 (`0x1A20B4`–`0x1A20DE`). `[code]`

- `+0x0C` = `0x8000` is the start/reset write: `0x1A36E0` (engine 0), `0x1A36FA` (engine 1 =
  `0x400F0000`), `0x1A3716` (engine 2 = `0x401F0000`). `[code]`
- Engine 1/2 = the recording resize (`0x400Fxxxx`/`0x401Fxxxx`) that turns the picture object
  into the 1920×1080 frame (RECORDING-FLOW `[code]`, `[inference]` on the boundary).
- Field setters seen at `0x1A1FF6`–`0x1A202A` (offsets `+0x10`,`+0x04`,`+0x0C`,`+0x14` with
  argument bytes `0x28`,`0x15`,`0x16`,`0x17`) `[code]`; per-register meanings `[unknown]`.
- The resize only reads the picture object, so it cannot recentre anything (RECORDING-FLOW
  `[code]`/`[inference]`).

---

## 6. Codec block — `0x5001xxxx`

Register get/set micro-functions (`RET:D` + `ST`/`LD`) at `0x8Axxx`–`0x8Bxxx`, one pair per
register `[code]`. Proved assignments from the setup routine `0x888A0`–`0x88934` `[code]`:

| Register | Value / source | Meaning |
|---|---|---|
| `0x50014158` | `u32 [0x9D325EF0] & 0x3FFFFFFF` (setter `0x8AB24`) | codec **buffer 0 base address** `[code]` |
| `0x5001415C` | `0x600000` (setter `0x8AB38`) | codec **buffer size** `[code]` (6 MB — this is a size constant, per the corrected premises) |
| `0x50014940` / `0x50014944` | same base/size, second bank (setters `0x8AE1E`/`0x8AE32`) | second codec bank base/size `[code]` |
| `0x50014100` | `u32 [0x9D325EF4] & 0x3FFFFFFF` (setter `0x8A938`) | `[code]`; meaning `[unknown]` |
| `0x50014108` | `0x2FD000` (setter `0x8A960`) | `[code]`; meaning `[unknown]` |
| `0x50014104` | `0x1FE000` (setter `0x8A94C`) | `[code]`; meaning `[unknown]` |
| `0x50010000`–`0x5001000E`, `0x50014000`, `0x5001410C`–`0x50014164`, `0x5001490C`–`0x50014988` | accessor pairs exist; long write chains at `0x8ADA6`+ | `[code]`; meanings `[unknown]` |

PLAY64 work (KNOWLEDGE-MAP §9–§10) treats `0x50014158`/`5C` as the codec window
`[inference]` there; nothing here upgrades that.

---

## 7. The menu-settings persistence question (JOB 2) — verdict: **[unknown]**

The 97 items of the settings descriptor table (mem `0x304D0C`, 97 × 16 B; accessors get
`0x1B4E2A`, set `0x1B4F02`, commit `0x1B4E82`) live in the RAM bands `0x9D263xxx` /
`0x9D264xxx` / `0x9D292xxx` (MENU-SETTINGS-MAP §2b `[code]`). **How those bytes reach
non-volatile storage and come back on boot is not proved.** `0x137FF2` is a list builder, not
a writer (corrected premise `[code]`). What I can actually show:

### 7.1 An EEPROM byte driver exists — role [unknown]

| Item | Address | Evidence |
|---|---|---|
| Read loop | `0x1C4876` | per-byte transfer via `0x1C1F7C`, device address **`0xA8`** in the descriptor at `R14-0x20`; logs `"[EEPROM],Read,Addr,%02X,Data,%02X"` (`0x30DD40`) / `"[EEPROM]Read fail"` (`0x30DD2C`) on the log stub | `[code]` |
| Write loop + verify | `0x1C48FE` | same device `0xA8`, byte-by-byte write, read-back compare; logs `"[EEPROM],Write,..."` (`0x30DD08`) / `"[EEPROM]Write fail"` (`0x30DCF4`) and `"Write Enable"`/`"Write Disable"` (`0x30DCE4`/`0x30DCD4`) | `[code]` |
| Wrapper | `0x1C49F4` | writes `0x70` bytes from `0x30DD64` (the string **"AxisSensor"** and following data) to address 0 | `[code]` |
| Log function | `0x1C4A0E` | `STM0; ENTER; LEAVE; ADDSP; RET` — a compiled-out stub, so the strings are dead trace points | `[code]` |
| Callers | `0x1C49FE` is the only call to `0x1C48FE` in the listing (to the wrapper). **No caller of `0x1C4876` was found** (searched listing text and raw pointer bytes) | `[code]` (absence) |

**Is this the settings EEPROM or an IMU/sensor-board EEPROM? [unknown].** The adjacent
"AxisSensor" template and the 0x70-byte init write suggest a small calibration EEPROM on a
sensor board `[guess]`; nothing ties the driver to the `0x9D264xxx` items `[unknown]`.

### 7.2 A settings-index table exists — purpose [guess], not proved to be a persist list

| Item | Address | Evidence |
|---|---|---|
| Table | mem `0x356680` (records from `0x356684`), 12 B records `(u32 id, u32 ram_addr, u32 len)`, terminator `0x000000FF` at `0x35695C` | `[data]` |
| Contents | ids 1–0x42 with RAM addresses and lengths that match the `0x304D0C` table where both exist (checked id 1 `0x9D2645D4`/3, id 2 `0x9D2645CB`/9, id 3 `0x9D2645BB`/16, id 7 `0x9D2644D9`/38, id 31 `0x9D2642E3`/252). Skips ids 0x0F, 0x22, 0x39, 0x3A, 0x3F, 0x40; id 10's address is `0x9D263924` (the handler's copy target, not the staging address `0x9D2928B8`) | `[data]`/`[code]` |
| Walkers | `0x20A482` (lookup), `0x20A518` (copies a buffer **into** `ram_addr` — load direction, `memcpy` `0x26C1A0`), `0x20A5AA` (copies **out** via `0x213988` — save direction) | `[code]` |
| Context | the neighbouring ROM `0x356968`–`0x356FE4` is the **PTP command table** (83 Nikon commands × 20 B, corrected premise), and the `0x20xxxx` region is the USB/PTP stack | `[code]` |

**Reading:** these are more likely the **PTP/USB access map for settings items** (Nikon
Get/Set-property commands reading and writing the settings RAM) than an EEPROM serializer
`[guess]`. No call chain from `0x20A518`/`0x20A5AA` to the EEPROM driver `0x1C48xx` or to any
flash writer was found `[code]` (absence). **Do not treat this as the save path without
further proof.**

### 7.3 The settings service serializer — destination [unknown]

`0x195158` (in the settings service `0x194E00`–`0x195B40`) iterates a **96-entry** count
(`LDI:20 #0x00060,R9` at `0x19515E`), zeroes two 256-byte buffers at `0x9D264BEC`/`0x9D264CEC`,
checksums into `0x9D264DEE`, splits the data into checksummed chunks and posts messages via
kernel syscall `0xAA` (`0x24D4B2`, target id 7, code `0x89`). `[code]`
That is a reliable inter-task transfer of settings bytes. **Where task 7 stores them is
[unknown]** — no link to the EEPROM driver or a flash writer was found.

### 7.4 Micro-accessors

`0x41FEEC`–`0x41FF38` are one-line get/set pairs over individual settings words (e.g. u32 at
`0x9D263708`, `0x9D26370C`, …) `[code]`. Normal consumers of the shadow RAM; not a
persistence path.

### 7.5 Defaults blob for the 97 items — **not found** [unknown]

Searches that came up empty `[code]` (absence): the concatenated length sequence of the 97
items as a u16 table; a `(id, ROM pointer, len)` table mirroring `0x304D0C` anywhere in
`0x350000`–`0x357000`; "DEFAULT"/"FACTORY"/"ERASE"/"FORMAT" ASCII; a ROM blob of the ~3.7 KB
packed-settings size referenced from the settings service. **No factory-defaults blob for
the menu settings can be reported.** Some items get constants from their handler thunks
(e.g. the ISP/grid constants of §1.4), but that is not a defaults table.

---

## 8. The one proved non-volatile path — and it is a *different* block

For the **sensor/capture lists block** (RAM `0x9D979D64`, pointer cell `0x9D9E4294`) the
persistence is fully traced and already documented in FIRMWARE-MAP. Re-verified `[code]`:

| Step | Address | What it does |
|---|---|---|
| Boot load | `0x195D5A` | if flash `0xD40000+0x186EC` == `0x454E444D` ("ENDM") → `memcpy` the block from `0xD40000`; else from the mirror `0xD60000+0x186EC`; else fall back to the ROM default at `0x296C00` (size `0x6A530`) |
| Save | `0x19600C` | stamps "ENDM" at `+0x186EC`, `+0x321EC`, `+0x4B8BC`, then programs flash `0xD40000`/`0xD60000` (and further sections at `0xDC0000`/`0xDE0000`, `0xF20000`–`0xF80000` per `0x1973FE`–`0x1974A6`) via `0x1960DE` → `0x199F7A`/`0x199F8C` |
| Restore defaults | `0x195F62` | `memcpy` from ROM `0x296C00` into `0x9D979D64`, then calls `0x19600C` |
| Trigger | PTP handlers `0x2072E0` / `0x2073FA` (command `0xFC32`) | per FIRMWARE-MAP `[code]` |

**Does a patched default survive a power cycle?**
- **For this block (capture lists): NO**, not by patching the ROM default. The flash copy
  wins whenever "ENDM" is present, and `0xD40000` is outside the update image — reflashing
  the firmware does not clear it (FIRMWARE-MAP's WARNING, `[code]`). Patching RAM and letting
  the save path write it would persist `[code]`; that is a value change in RAM, not a ROM
  default.
- **For the 97 menu settings (`0x9D264xxx`): [unknown]** — without the load path and a
  defaults blob, nothing can be claimed. If some camera-side copy exists (EEPROM or flash),
  it would overwrite a ROM default at boot just like the capture block does `[guess]`; that
  is exactly what must be tested before any defaults patch is trusted.

---

## 9. Ranked unknowns

1. **Menu-settings persistence (JOB 2 core) [unknown].** Does anything copy `0x9D263xxx`/
   `0x9D264xxx` to EEPROM/flash, and when? Next evidence: trace the message posted by
   `0x195158` (target task 7, code `0x89`) to its receive handler; or sweep the ~1600 BFT
   action handlers for a save trigger; or read the EEPROM device `0xA8` contents on a camera
   and compare with the RAM shadow (camera work — Claude Code only).
2. **Is the `0x1C48xx` EEPROM the settings store or the IMU's? [unknown].** Decisive test:
   a camera-side dump of the `0xA8` device vs the settings RAM, or finding the receive side
   of task 7's message.
3. **A defaults blob for the 97 items [unknown].** If none exists, "factory defaults" are
   assembled from handler-thunk constants and must be enumerated per item.
4. **Complete value set the firmware writes to `0x4000D106` [unknown]** — code shows 2048 /
   6080 / 6144; camera tests used 2048 / 4064. Where 4064 comes from is not located.
5. **Meanings of `0x4000C030`–`C04E`, `C050`–`C06A` [unknown]** (write-only from the CPU;
   no reader code exists).
6. **Per-field meanings of the capture channel (`+0x54`…`+0x74`) and the `D800`/`D0xx` control
   constants [unknown].**
7. **Scaler engine registers beyond `+0x0C` [unknown]**, and the codec registers beyond the
   buffer base/size (including `0x50014100/104/108`) [unknown].
8. **`0x4000D104` [unknown]** (always 0 in the code read).
9. **Purpose of the `0x356684` table [guess]** — PTP access map vs persist list. Resolvable
   by reading the callers of `0x20A518`/`0x20A5AA` (they are registered, not called
   directly).

---

## 10. Change-safety notes

Data-only rule stands: nothing here proposes opcode, register or control-flow changes.
Within this document's scope the only data surfaces are: the per-mode grid/capture ROM
tables (`0x3102E8`–`0x3106xx`, `0x30F4A8`/`0x30F110`/`0x30ED78` records) and the capture-block
default blob `0x296C00`. Even those are constrained: grid moves need no LVAE change
(KNOWLEDGE-MAP §8 `[code]`), but chip 1, chip 2, the capture tables and the metering grid
must agree on geometry, and the flash copy at `0xD40000` **overrides** the ROM default
(§8). The 97 menu settings are untouched here on purpose: their persistence is `[unknown]`,
so any claim that a patched default would survive power-off would be unsupported.

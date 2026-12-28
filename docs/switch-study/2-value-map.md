# 1:1 on/off, part 2: what differs between the states and where it can be selected

Read-only study, 2026-12-26. Nothing built or flashed. Section 7 was run in the emulator on patched copies of the
decoded image kept in the session scratchpad (not flashable files).

Tags: **[code]** read from the disassembly or decoded stock image; **[emulator]** / **[camera]** as recorded in
`docs/ONE-TO-ONE-TEST.md`, `docs/KNOWLEDGE-MAP.md` or `tools/d3200-0104-patches.json`; **[unknown]** not proven, with
the trace or test that would settle it. Addresses are mem addresses (file offset = mem - 0x40000). `B` = settings block
at `0x296C00`.

## 1. Result

- A run-time option exists in the capture-mode function: the "twin" modes 7, 8, 9. Stock code forces the option to 0
  [code] [emulator].
- With value changes only, option 1 gives 1:1 and options 0, 2, 3 give stock sensor geometry: in the emulator the
  sensor and chip 2 messages of the new 1:1 state equal MAIN24's, byte for byte (section 7) [emulator].
- **It is not a usable switch yet.** (a) No menu item was proven to set the option (section 8). (b) Modes 7-9 are not
  copies of modes 4-6: several readers treat them differently (sections 9, 12). (c) The two paths that pick the mode
  read different bytes (section 12.1).
- The normal state is not fully stock: at 24 fps it gets MAIN24's row time, frame length and exposure data [emulator].

## 2. Patches in MAIN24

Not part of the 1:1 crop: **8** (3-hour live view), **24** (bitrate), **40** (NEF lossless), **96** (720p60 group
length). Part of it: 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93.

| Id | Bytes (stock -> patched) | Table / site | Read by | Selected by | Shared with 720p / live view |
|---|---|---|---|---|---|
| 53 | `0x1259F8`, `0x125C50`: `LDI:32 #0x9D9E4294` -> `#0x00195F6C` (ROM word holding `0x296C00`) | pointer to block | sensor start `0x1259E2` (called `0x123566`), mode change `0x125C32` (called `0x124274`) | fixed | yes, all |
| 58 | `0x124B36`, `0x12620C`, `0x1260C6`: same swap | pointer to block | exposure `0x124B30`, chip 2 load `0x126206`, chip 2 update `0x1260C0` | fixed | yes, all |
| 54 | `0x2976F5` `C0`->`80`; `0x2976FE` `5C 8D E7`->`65 A8 85` | chip 1 page 1 list, `B+0x6E0+code*0x80`, code 8 | `0x1259E2`, `0x125C32` | sensor code | no (720p code 9, live view code 6) |
| 56 | `0x29770A` `1F`->`9F` | same list | same | sensor code | no |
| 57a | frame length at `0x297861`, `0x2978C1`, `0x297921` -> `F3 20`; row time at `0x298891`, `0x298A4D`, `0x298C09` -> `75 4C` | `B+0xC60`, `B+0x1C90` | `0x1259E2`, `0x125C32` | **rate slot 0** (24 fps), lists 0-2 | not with rate slot 2 (live view) [emulator] |
| 57b | 3 x 964 bytes at `0x299AAC`, `0x299E70`, `0x29A234` | exposure, `B+0x2360+i*0x3C4`, i = 3, 4, 5 | `0x124B30` | **rate slot 0** | same |
| 57c | `0x2A141C` `31 20 08 52`->`31 20 0C 91`; `0x2A143C` `32 E2 00 00`->`32 E3 10 00` | chip 2 timing, `B+0xA490+code*0x70`, code 8, words 3 and 11 | chip 2 routines at `0x1261B2`/`0x1261DE`, `0x12632A`/`0x126356` | sensor code, **all rates** | no |
| 59 | 3 x 32 bytes at `0x2A0C10`, `0x2A0C30`, `0x2A0C50` (33 differ) | anti-flicker exposure, `B+0x9FB0` | `0x124B30` (load at `0x124BD4`) | **rate slot 0** | as 57a |
| 60 | `0x39B142`, `0x429954`, `0x39B284`, `0x429A96`: `LDI:8 #30/#25` -> `#24` | menu handlers | on a menu choice | user choice | 1080p choices only [emulator] |
| 61 | 1252 bytes at `0x31E3C8` (891 differ) | focus times, `0x31D51C`, rate 3 | `0x1D4E64`, `0x1D5C50` | **rate** (24 fps) | 24 fps only |
| 68 | six words from `0x2A2308` to `0x2A239C` (patch file) | chip 2 geometry, `B+0xB368+index*0x134`, index 3 = code 8 | `0x126254`, `0x126270`, `0x1262FE` | sensor code | no |
| 70 | `0x1DBB86` `08 00`->`0F E0` | immediate written to `0x4000D106` | routine around `0x1DBB84` (skipped when `R8` = 1) | fixed | **yes**; live view and 720p work with it [camera] |
| 90 | `0x35ECF2`, `0x35ED5E`: `00 0A`->`07 DE` | picture stage table `0x35ECE8` +A, paths 2 and 5 | `0x52BDA` (also `0x52EC2`, `0x532E8` load the table) | engine path | paths 2 and 5 only |
| 93 | `0x310380`, `0x3103DA`: `00 2F`->`08 03` | metering grid `0x310306` +2, modes 4 and 7 | table loads `0x1CF964`, `0x1D340C`, `0x1DB74C` | capture mode | modes 4 and 7 only |

**How often.** The routine names above say which event sends the data. Calls found: sensor start `0x123566`; mode change
`0x124274` and `0x12427E`; chip 2 update `0x124476`, `0x1244C4`; a further sender `0x125B0C` at `0x12445C`, which calls
exposure `0x124B30`; grid writer `0x1DB6F2` at `0x1D670A`, `0x1D6DA6`, `0x1D84DA`, `0x1D8810`; picture stage set-up
`0x52BD2` at `0x1D673A`, `0x1D6DDC`, `0x1D85FA`, `0x1D8B20`, `0x1D8CEA`, `0x24423E`. Whether any of these runs every
frame, at live view entry or at record start: **[unknown]** (trace the tasks that reach those call sites).

**Unpatched readers of the block** (still use `0x9D9E4294`): `0x125B0C` (frame length load at `0x125BDE`, `+0x21D0`),
`0x125E80`, `0x125F48`, `0x125FDA` [code]. So `0x125BDE` sees the RAM block's frame length, not the patched one. The
effect in 1:1 is **[unknown]**.

## 3. Selectors found

### 3.1 Sensor code (chooses page-1 list, chip 2 timing entry, chip 2 geometry)

- Code comes only from `0x124AE6` (state -> code, jump table `0x281330`); its result is stored at `0x123754`,
  `0x123CF2`, `0x1243F0` [code].
- That function can return 4, 5, 6, 8, 9, 10. **It never returns 7** [code].
- Code 7 has full support: list index 7 (`0x1257AC`), chip 2 timing index 7 (`0x1257DE`), geometry index 2
  (`0x12577A`) [code]. All three entries hold data.
- Code 7 is therefore a free slot for the 1:1 set. Code 8 stays stock.

### 3.2 Rate slot (chooses row time, frame length, exposure)

Indexed by rate and list, not by sensor code [code]. No second 24 fps slot exists to hold a second set in the tables
traced here.

### 3.3 Twin capture modes (existing run-time option)

- `0x1C3A74` builds the capture mode from: movie flag (+0), option (+1), size (+2), rate (+4). At `0x1C3A7E`-`0x1C3A82`
  it stores 0 into the option byte before reading it [code].
- Option 1 selects movie modes 7 (1080p, rate <= 30), 8 (> 30), 9 (size 2) through table `0x30C220`; options 0, 2, 3
  select 4, 5, 6 [code].
- Callers fill the option from a setting: `0x1DAC76` from `0x9D264411` bits 4-2; `0x15B950`, `0x1C446E` from bits 4-3 of
  byte `+0x71` of an object [code]. `0x9D264411` bits 4-2 are copied from `0x9D2644F6` bits 4-3 at `0x1B357C`-`0x1B35C6`
  [code]. In that same code, if bits 4-3 are not copied (bit 5 of `0x9D2644F6` clear and bit 1 of `0x9D264411` set, when
  the stored field is 4 or more), the field is set to 1 instead; what sets those bits is **[unknown]**.
  `0x9D2644F6` lies inside the 38-byte movie block, menu item id 7 (`MENU-SETTINGS-MAP.md`).
- Setter of those bits: `0x41D944`, called from `0x41A132`. **Which menu item calls it: [unknown]** (searched in section 12.4; callers
  of `0x41A114`; no direct literal reference was found).
- This corrects `KNOWLEDGE-MAP.md` section 2: in stock the setting does not reach the capture mode, because of the
  forced 0.
- Mode 4 -> state 2, mode 7 -> state 5 (`0x320ED0`) [code]. State table `0x281330` has separate words for state 2 and
  state 5 (both now give code 8) [code].
- Per-mode tables, mode 4 vs 7: capture `0x30F4A8`, `0x35D648`, `0x35D800`, grid `0x310306`, `0x30FE80`, `0x30FE9A`,
  `0x30FD48` are equal. **Others are not** (section 9).
- Picture stage paths 2 and 5 hold identical stock data [code]. That path 5 is what mode 7 uses is stated in
  `KNOWLEDGE-MAP.md`; the path value was traced later: section 12.2.

## 4. Design A: value changes only

| Change | Where | Stock -> new |
|---|---|---|
| Let the option through (forced 0 goes to unused byte +3) | `0x1C3A80` | `C0 1D` -> `C0 3D` (`LDI:8 #1,R13` -> `#3`) |
| Keep live view in mode 0 for options 1-3 | table `0x30C210` words 1-3 (`0x30C214`, `0x30C218`, `0x30C21C`) | `0x1C3AAA`, `0x1C3AAE`, `0x1C3AB2` -> `0x1C3AA6` |
| State 5 gets its own stub | `0x281344` | `0x00124B16` -> `0x00124B12` |
| That stub returns code 7 | `0x124B14` | `C0 58` -> `C0 78` |
| 1:1 sensor list in slot 7 (list 8 with 54 and 56) | `0x297660`-`0x2976DF` | 9 bytes |
| Chip 2 timing slot 7 (entry 8 with 57c) | `0x2A13A0`-`0x2A140F` | 6 bytes |
| Chip 2 geometry index 2 (index 3 with 68) | `0x2A21D0`-`0x2A2303` | 26 bytes |
| Picture stage: path 5 only | `0x35ED5E` | as 90, drop `0x35ECF2` |
| Grid: mode 7 only | `0x3103DA` | as 93, drop `0x310380` |
| Keep | 53, 58, 70, 57a, 57b, 59, 60, 61 | |
| Drop | 54, 56, 57c, 68 at their code 8 addresses | |

- Live view table change reason: stock sends options 1, 2, 3 in live view to modes 1, 2, 3, and the capture and grid
  tables of modes 2 and 3 differ from mode 0 [code].
- `0x1C3A80`: callers `0x15B968`, `0x184A10`, `0x184AD4`, `0x1C4486`, `0x1DAC98` leave byte +3 of the structure unfilled
  [code]. `R13` is reloaded before its next use [code]. Whether any caller reads byte +1 after the call (it would now
  see the option instead of 0): **[unknown]**, not audited.
- State 1's stub is reused. `RECORDING-FLOW.md` records that state 1 is never written.
- Read sites needing new code: **0**.
- Selection: option = 1 gives 1:1; 0, 2, 3 give stock sensor geometry. The assignment can be reversed (patch the mode 4
  side instead).

### Open points of design A

1. **24 fps in the normal state** runs with 57a, 57b, 59, 61 (row time 686 units, 1231 rows) and stock code-8 chip 2
   words. No such combination has been run. **[unknown]**, needs the emulator for the register set and the camera for
   behaviour.
2. **Id 60 must stay** while there is one set of timing data: it keeps 1080p 30/25 at 24 fps. Without it, the 1:1 state
   could be chosen at 30 fps with stock 30 fps timing; full-width rows at stock 30 fps froze the camera (stage 2a-2)
   [camera]. So in design A both states are 24 fps.
3. Readers of the mode treat 7-9 differently from 4-6 in several places (section 9).
4. The twins also apply to 720p and small size (modes 8, 9). Their codes stay 9 and 6 [code].
5. Which menu item drives the option, and whether changing it also changes something visible: **[unknown]**.

## 5. Other designs

| Design | Read sites to change | New code | Normal state fully stock |
|---|---|---|---|
| A: twin modes | 0 | none | no (24 fps data shared) |
| B: two settings blocks, swap the pointer | the 5 sites of 53/58 take a RAM word address (value change) | a writer of that RAM word: **no existing one found** (search not exhaustive) | block data: yes. 61, 70, 90, 93 are outside the block |
| C: own selector instead of twins | state->code `0x124AE6`, path table load `0x52BDA`, grid load `0x1DB74C`: 3 sites | yes, at those 3 sites | no (24 fps data shared) |

For B: the block is 100,080 bytes (`+0x186F0`). The image has an `FF` run of 2,202,674 bytes at `0xAA63CC` and one of
131,072 bytes at `0xE0000` [code]. Whether either region is unused and written by the updater: **[unknown]**.

The unpatched readers (section 2) would need the same treatment in B if their values should follow the selection.

## 6. Emulator method

Harness `TwinProof.java` (session scratchpad), same emulator and same serial-send stubs as
`tools/fr-harness/SensorProof.java`. Images: stock; MAIN24 (patch list applied to the decoded image); "design A"
(section 4). Seeded, not emulated: settings bytes, movie flags, rate code, settings-block pointer `0x296C00`.

## 7. Emulator results [emulator]

**Mode function `0x1C3A74`**, all movie flags, options 0-3, sizes 0-2, rates 24/25/30/50/60:

| Image | Movie, option 1 | Movie, options 0, 2, 3 | No movie, any option |
|---|---|---|---|
| Stock | 4 / 5 / 6 | 4 / 5 / 6 | 0 |
| Design A | **7 / 8 / 9** | 4 / 5 / 6 | 0 |

**Chain `0x1DAC52` -> state -> `0x124AE6` -> code**, option field in `0x9D264411`:

| Image | Field 1: 1080p 24/25/30 | 50/60 | small | Fields 0, 2, 3 |
|---|---|---|---|---|
| Stock, MAIN24 | state 2, code 8 | 3, 9 | 4, 6 | same |
| Design A | **state 5, code 7** | 6, 9 | 7, 6 | state 2/3/4, code 8/9/6 |

**Messages to both chips** from `0x1259E2`, `0x125C32`, `0x126206`, `0x1260C0`, lists 0-2, rates 0-4 (60 cases each):

| Compared | Differing cases |
|---|---|
| Design A code 7 against MAIN24 code 8 | **0** |
| Design A code 9 and code 6 against MAIN24 | **0** |
| Design A code 8 against stock code 8 | 6, all at rate 0 (24 fps): row time (reg 07), frame block (F0) and exposure (reg 04) |
| Design A code 8 against MAIN24 code 8 | 60 (stock geometry instead of 1:1) |

Not covered: senders `0x125B0C`, `0x125E80`, `0x125F48`, `0x125FDA`; picture stage; grid; recorder.

Retargeting the option's source: with the `LDI:32` at `0x1DAC76` changed from `0x004205C6` to `0x0011D232` (movie
quality getter, returns bit 3 of record byte `+0x62`), design A gives state 5 / code 7 when that bit is 1 and state 2 /
code 8 when 0 [emulator]. This feeds only the `0x1DAC52` path (section 8).

## 8. Which user setting drives the option

**Not proven. No menu item was found that sets it.** What was traced [code]:

| Item | Finding |
|---|---|
| Source for `0x1DAC52` | `0x9D264411` bits 4-2, read by `0x4205C6` |
| Refresh of that field (`0x1B356C`-`0x1B35C6`, post-processing of a settings write) | only when the field is 4 or more: copies `0x9D2644F6` bits 4-3; or sets 1 when `0x9D2644F6` bit 5 is clear and `0x9D264411` bit 1 is set |
| Setter of `0x9D2644F6` bits 4-3 | `0x41D944`. Only caller: wrapper `0x41A114`. **No call, `LDI:32` or literal word that refers to `0x41A114` was found** |
| Routine after it in the getter position (`0x41D95E`) | returns constant 0; used at `0x184B9C`, `0x1D9714` |
| Setter of `0x9D264411` bit 1 | `0x41CCA2`: no reference found |
| Setter of `0x9D2644F6` bit 5 | `0x41D962`, only via wrapper `0x41A0D2`: no reference found |
| Settings restore (`0x11E1xx`-`0x11E2xx`) | restores other fields of `0x9D2644F6` (`0x41DF36`, `0x41DFCC`, `0x41D986`); no call to `0x41D944` found |
| Other writes | the byte is inside the 38-byte movie block (item id 7), which can be written as a whole; **its senders were not traced** |
| Second source, `0x1C4438` path | `0x9D264409` bits 4-3 (section 12.1) |

So the value of the option on the camera, and whether any button changes it: **[unknown]**. Deciding test, read-only:
on **stock** firmware (never on builds with ids 53+), extend `UsbRead` to save `0x9D264400`-`0x9D2645D8`, read once,
change one menu setting, read again. A changed bit in `0x9D2644F6` or `0x9D264411` names the setting.

**What the forced 0 protects:** its purpose is not stated anywhere in the code: **[unknown]**. What is proven is what
changes without it (modes 7-9 become reachable, and in live view modes 1-3).

## 9. Readers of modes 7-9 and of sensor code 7

### Sensor code 7
Readers of the code byte `0x9D1E53D1`: `0x12577A` (geometry index), `0x1257AC` (page-1 list), `0x1257DE` (chip 2
timing), `0x1258B4` (change detection) [code, direct and base+`0x15` reads found]. All handle 7. A reader that uses
another base register would not be found by this search.

### Capture mode: call sites of `0x1C4438` (19) [code, first instructions after each call]

| Sites | Use of the mode |
|---|---|
| `0x43896` (`< 4`), `0x1CF954` (4, 7, 0), `0x1DB70A` (`<= 3`), `0x1DC3F8` (4, 5, 7, 8) | compares that already include the twins |
| `0x4391C`, `0x4413E`, `0x52542`, `0x101AD8`, `0x1D33C4`, `0x1D7BE8`, `0x1D87A6`, `0x1DBF2E`, `0x184916` | table index, argument or stored copy |
| `0x186C42` | jump table with a separate case per mode (4 and 7 read different columns) |
| `0x1D72A8`, `0x1D72EC`, `0x1DA6BE` | stored to `0x680065CC`, `0x680065CD`, `0x680065F3` |

### Readers of the stored copies that do not treat 7/8 like 4/5 [code]

| Where | What it does |
|---|---|
| `0x1CCA36` | returns 3 for mode 4, 4 for mode 5, 1 for mode 6 **and any other**, so mode 7 gets 1, not 3 |
| `0x1D4F08` | writes `0x10003` to `0x6F000000` for mode 5 only; mode 8 gets `0x10000` |

`0x1D440A` and `0x1D4DF4` test 8 and 5 together. Stored copies passed on at `0x1DB1F0`, `0x1DAEFE`, `0x1DB424` were
**not audited**, so this list may be incomplete.

### Tables indexed by the mode where 4 and 7 differ [code]

| Table | Mode 4 | Mode 7 |
|---|---|---|
| `0x314AE4` | 1984 x 1120 | 1984 x **1328** |
| `0x3142F8` | `0x00085B00` | `0x00039A80` |
| `0x314284` | `0x0000B240` | `0x00004CE0` |
| `0x31BADA` / `0x31BAB2` | (-33,-20) / (-33,-37) | (-41,-25) / (-1,-28) |
| `0x320140` (8 bytes) | second half `17 80 0F A0` | second half `17 80 0D 38` |
| `0x28EBC0`, `0x28EC10` (8 bytes, index from `0x6800624E`) | differ | differ |
| `0x35DB80` (0x38 bytes) | differ | differ |

Modes 5/8 and 6/9 also differ in several of these. The names and effects of these tables are **[unknown]**; most
readers are in `0x1CC000`-`0x1D5FFF`. **This corrects section 3.3 and `KNOWLEDGE-MAP.md`: the twins are a different
configuration, not a duplicate.** Making them equal by copying mode 4-6 entries over 7-9 is a data change that stock
never reads; it would not fix `0x1CCA36` and `0x1D4F08`.

## 10. Check of `1-menu-flag.md`

| Its statement | Verdict |
|---|---|
| "No existing menu value switches the geometry by itself" | **Holds.** No menu item is proven to reach the option |
| "A switch needs new code" | **Too strong.** The twin option plus data and immediate changes selects the whole sensor set in the emulator, and one `LDI:32` target feeds it from the quality getter. But for a complete switch the value-only route is **not proven** either (section 9 and the second source in section 8) |
| AF-area twin "not usable alone: both twins share sensor code 8" | **Incomplete.** True in stock, but the shared code is a table word and an immediate (changed in design A). It also misses the forced 0, without which the twins are never selected. That the setting is the AF-area mode is **not proven** |
| Quality or rate as the flag, read by new code | Still valid candidates. New code is not needed to feed `0x1DAC52`; for the `0x1C4438` path see section 12.1 |

## 11. Next traces, in order

See section 12.5.

## 12. Further trace (same day)

### 12.1 Second path: what fills its option byte [code] [emulator]

- The `0x1C4438` argument is object `+0x90`. That sub-structure is built by `0x1834D8` (called at `0x126F8A` with
  object `+0x90`). It copies the 38-byte movie block to `+0x54`, then **overwrites bits 4-3 of `+0x71` with bits 4-3 of
  `0x9D264409`** (`0x183672`-`0x18368E`).
- Emulator (`PathProof.java`: run `0x1834D8`, then `0x1C4438` on the result): the option equals `0x9D264409` bits 4-3
  for all values, whatever `0x9D2644F6` holds. Stock: movie mode 4 for options 0-3. Design A: **mode 7 for option 1**,
  mode 4 for 0, 2, 3. So the data changes work on this path too.
- `0x9D264409` is byte `+0x12` of the 21-byte settings block, item id 26. It is written from the capture-session byte
  `0x6800875A` bits 4-3 at `0x1D961C` and `0x1DA0DC`.
- `0x6800875A` bits 4-3 come from: `0x1D9578`, the `0x4205C6` result (`0x9D264411` field); or `0x1DA0BA`, the bytes
  `0x6800662D` / `0x6800662E`.
- `0x1D96F2`-`0x1D973E` sets those two bytes: if `0x9D264411` bit 1 is set, both = 1; otherwise `662D` = result of
  `0x41D95E` (constant 0) and `662E` = 1 only if `662D` = 1.
- **Consequence:** after `0x1DA0DC` runs, the second path follows bit 1 of `0x9D264411` (or the stub), not the field in
  bits 4-2 that the `0x1DAC52` path reads. The order and conditions of these writes during a recording were **not
  emulated**: **[unknown]**.
- A value change that would feed both paths from one getter: the `LDI:32` targets at `0x1DAC76` (now `0x4205C6`) and
  `0x1D9714` (now `0x41D95E`). Only the first was run. The other callers of `0x4205C6` (`0x1847D2`, `0x1849C2`,
  `0x1849EE`, `0x184B82`, `0x1D9568`) would still read `0x9D264411`.

### 12.2 Engine path value: who writes it [code]

`0x1245A0`-`0x1245C6`: if the low nibble of `0x68006012` differs from the high nibble (the readout state), it writes
the state into the low nibble. It runs when byte `0x9D1E5935` = `0x11`. The only other writes found are the start-up
ones (`0x1D95A2` zero, `0x1D95C6` value 8). So **engine path = readout state**, and mode 7 (state 5) uses path 5. This
closes the unknown in sections 3.3 and 8.

### 12.3 Why stock forces the option to 0, and more readers of modes 7-9

**Why: [unknown].** No code, table or string states a reason. Proven: stock still computes an option value elsewhere
(`662D`/`662E`, `0x9D264409`), and `0x1C3A74` discards it.

| Reader | How it treats 7-9 [code] |
|---|---|
| `0x244D06` (table `0x35F88C`) | **explicit twin test**: returns 0 for modes 4-6, 1 for modes 7-9. Callers `0x245B12`, `0x245E66`, `0x245F6A`, `0x245F90`; effects of the result not traced, except that the two table sets at `0x2813D4` / `0x2813E4` hold identical words |
| `0x1DB424` (table `0x320F1C`) | 7, 8, 9 same as 4, 5, 6 |
| `0x1DB142` (table `0x320EF8`), used at `0x1DAF14`, `0x1DB208` | 7, 8, 9 give the same values as 4, 5, 6 |

Readers of an object field `+0x5004` that compare with 4 and 5 only: `0x188000`, `0x24E2F4`, `0x24E434`, `0x24E5F2`;
`0x1873DE` handles values below 6 by table and 6 or more elsewhere. Writers found for that offset: two store the
capture mode (`0x43926`, `0x1D7BF2`), two store the constant result of `0x1C43F0` (`0x51AE0`, `0x1EB6F4`). **Which of
them fills the object these readers get: [unknown]** (trace callers `0x24E234`-`0x24E260` and `0x1880B4`). If it is the
capture mode, 7/8 would not be handled as 4/5 there.

Sensor code 7: nothing added to section 9.

### 12.4 Which user setting reaches `0x41D944` / `0x41A114`

Searched over the whole main image [code]:

| Form of reference | Result |
|---|---|
| 32-bit literal at any byte offset (covers `LDI:32` and pointer tables) | none for `0x41A114` |
| relative `CALL` / branch encodings within range | none |
| second firmware image `a830m010300.bin` | none |
| neighbouring literals used as a base for a computed address | none found |

The setter family at `0x419000`-`0x41B000` has 108 wrappers; 40 are referenced by literal. `0x41A114` is one
of 7 in `0x41A000`-`0x41A1FF` with no literal (`0x41A00C`, `0x41A04E`, `0x41A090`, `0x41A0D2`, `0x41A114`, `0x41A156`,
`0x41A1DA`). **So no user setting was found that reaches the setter.** A computed address built only from registers,
or code stored compressed, cannot be excluded this way.

Settles it: the USB read of section 8, with `0x9D264409` and `0x9D264411` included, stock firmware only.

### 12.5 Open

1. USB read on stock while changing each menu setting.
2. Emulate the capture-session writes (`0x1D9550`, `0x1D9FBC`) to get the value of `0x9D264409` at record start.
3. Which object the `+0x5004` 4/5-only readers receive.
4. What `0x244D06` = 1 changes, and names of the mode tables in section 9.

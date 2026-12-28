# Inference audit of the docs (2026-12-26)

Read-only audit of all `*.md` under `docs/`, `README.md`, `firmware/README.md`, `ghidra/README.md` and the notes in
`tools/d3200-0104-patches.json`. No build, flash, SD write, USB or commit. No other file was edited.

**How far this can be trusted**

- "Wrong" here means a later camera result, a code address, or another part of the docs shows it. Anything else is
  listed as unproven.
- The reading was split over four sub-audits. I then re-opened most cited lines. Entries marked (†) rest on a
  sub-audit only.
- The long maps (AE/AWB, AF, input, ISP, menu, power, USB) were searched and spot-read, not read line by line.
- No emulator run was repeated. Camera results are as the docs record them.
- Files were changing during the audit (`switch-study/`, `PLAYBACK-1080-GROUP6.md`). Line numbers are as of writing.

Short names: KM = `docs/KNOWLEDGE-MAP.md`, FULL = `docs/FIRMWARE-FULL-MAP.md`, 121 = `docs/ONE-TO-ONE-TEST.md`,
fw = `firmware/README.md`, J = `tools/d3200-0104-patches.json`. Other files are under `docs/`.

## A. Wrong or contradicted, still standing

### A.1 Safety and flashing

| # | Where | Claim | Evidence against |
|---|---|---|---|
| 1 | `BRICK-SAFETY.md:145` | "Recovery is always possible" | Same file `:226-231`: recovery from a bad main program is not proven |
| 2 | `BRICK-SAFETY.md:19-20` | Wrong values are cleared by a power cycle; none is a brick | Same file `:231` includes data read at start-up, menu, card driver, updater |
| 3 | `BRICK-SAFETY.md:142` | Battery loss is "the only true brick vector" | Same file `:231` |
| 4 | `BRICK-SAFETY.md:173` | "Safe production combo: 8, 22, 24" | `PATCHES.md:38`: id 22 "No effect shown" |
| 5 | `PATCHES.md:10`, `TESTING.md:24` (†) | Class C/D are blocked in the patcher | `tools/patch-firmware.js:142` blocks only `blocked:true` = ids 1, 2, 9, 10, 20, 26, 32. Ids 48/49 (`PATCHES.md:117` "Do not flash") and known-bad 69, 72-74, 94, 95, 99 can be selected |
| 6 | `TESTING.md:38-39` | Every build passes opcode/register and no-branch checks | `tools/verify-image.py` has no such check; `BRICK-SAFETY.md:234` says so |
| 7 | `PARKED-OPTIONS.md:10` | Next step: flash `MAIN24_80` | Already flashed and failed (KM:320 "Do not use"); same row says Closed |
| 8 | fw:2-4 | Only `ALLWORKING` is current; do not flash others | fw:217 and `README.md:24` name `MAIN24`/`MAIN30` current |
| 9 | fw:52, fw:182 | STAGE2E "still the best 1:1 build"; CENTRED "current best" | Contradict each other and fw:217 |
| 10 | fw, `FASTNARROW` section (:223-227) | No camera result, no "do not flash" | KM:312: froze [user report], do not flash ids 72-74 again. KM:310 still says "not yet camera-tested" |

### A.2 Build status and camera results

| # | Where | Claim | Evidence against |
|---|---|---|---|
| 11 | fw:120, 134, 149, 156, 163, 168, 175, 180, 185, 190, 195, 200, 205, 210, 215 | "not flashed" / "not camera-tested" | Camera results at KM:100, 102, 138, 148, 167, 190, 192, 215, 237, 247, 283, 295, 298 |
| 12 | `README.md:112` | A build with CENTRED and patch 96 is not made | `README.md:24`: `MAIN24` is that build |
| 13 | J:32521 (id 79), 32577 (81), 38743 (84), 38769 (85), 38855 (88), 38889 (89), 38923 (90), 38957 (91), 38991 (92), 39025 (93), 39227 (94), 39461 (95), 39483 (96), 39505 (97), 40700 (99) | "VERDICT: not yet tested on the camera" | Each was tested (121 results, KM:295, 298, 320). Several notes begin "CAMERA ..." and end "not yet tested". Id 99's note does not record that it failed |
| 14 | 121:228 | Stage 2d not flashed | 121:292 gives its result |
| 15 | `PLAN.md:16-26` (†part) | Lossless/1:1 not achieved; no build approved for flashing | `README.md:10-14`; `README.md:92` still lists PLAN.md |
| 16 | `HANDOVER-TO-OPENCODE.md:13-21, 39` | Playback broken everywhere; stock playback untested | KM:266, 276, 295 |
| 17 | `HANDOVER-NEXT-TO-CLAUDECODE.md:73`; `PLAYBACK-CODEC-MAP.md:19, 158, 162`; `PLAYBACK-CHAIN-TRACED.md:166, 289`; FULL:217, 942; FULL:1025-1031 (†); `PATCH-COMPARE-PROOF.md:374-401` | Stock-firmware playback control still open | Done: KM:266, 275-278; FULL:881-884 |
| 18 | `HANDOVER-64MBPS-FIX-TO-CLAUDECODE.md:29`; `FIX-64MBPS-PLAYBACK.md:201` | Test `PLAY64B` first | KM:286: unlikely to help; KM:295: patch 96 alone plays 720p60 |
| 19 | `HANDOVER-TO-CLAUDECODE.md:413` (†) | id 24 ruled out as cause | KM:278: 64 Mbps groups exceed the 3 MB buffer |
| 20 | `HANDOFF-FROM-MIMO.md:94` | 1:1 achieved at stage 2c, ids 90/92 | `REPLY-TO-MIMO.md:18` (†): 2c not centred |
| 21 | `NEF-LOSSLESS.md:5, 319, 385` | Data-only route open; builds await camera test | `:546-563` later sections (patch 40) and `README.md` state table |
| 22 | `NEF-LOSSLESS.md:28-30, 206, 259-263, 474` | Single writer of the flag; "exactly two" conditions/readers; no constant can force mode 2 | Same file `:452-455`, `:389-397` (†), `:550`, `:560-563` |
| 23 | `PATCHES.md:174` | id 9 is the only camera-proven lossless route | `NEF-LOSSLESS.md:546` area: id 40 camera-confirmed |

### A.3 Picture-stage table: `+8` is vertical, `+A` is horizontal

121:776-783 (camera + emulator): changing only `+8` (register `0x40010016`) moved the crop down about 61 rows.
`+A` (register `0x40010018`) is the horizontal start, in columns.

Still calling `+8` the start column, or arguing from that: 121:355, 654, 736-737; `RECORDING-FLOW.md:30, 89, 106-123`
(the "unit unknown / pairs" argument); `WIDER-VIDEO.md:142`; FULL:97, 133; `PATCHES.md:85, 96, 99, 104`;
J:16797 (id 69), 32555 (80), 32637 (83), 38855 (88).

Related: FULL:211 and `RECORDING-FLOW.md:167` "centring by values is closed" (withdrawn at KM:58; centred at KM:138).
121:456-459 "exposure areas moved with the capture window" (121:797-799: moving the window did not fix exposure,
moving grid `0x310306` did). FULL:209 mixes stage 2c and PROBE5.

### A.4 Code and map facts

| # | Where | Claim | Evidence against |
|---|---|---|---|
| 24 | `KERNEL-MAP.md:232-233, 244-246` | `0x9D2645A0` commits through `0x1B2068` (our hook) | Image table `0x304D0C`: record 3 `0x9D2645BB` has thunk `0x1B4810` (to `0x1B2068`); record 4 `0x9D2645A0` has `0x1B489C`. Column is off by one. FULL:330-333 is right |
| 25 | `UI-MENU.md:72-73, 77, 113` | Fields are value_max 16 / value_min 11; widen them | They are byte lengths (`MENU-SETTINGS-MAP.md:39-41`; FULL:330-333) |
| 26 | `MENU-SETTINGS-MAP.md:350-351, 379-380` | Widening length fields is a safe patch | `:39-41`: the field is a `memcpy` length into RAM. Overflow risk; no proof it is safe |
| 27 | `KERNEL-MAP.md:285-286` | 11.5 KB of zeros at `0x29DE72` is free padding | `switch-study/3-code-space-risk.md:34-46`: part of the default settings block; "Do not use these runs" |
| 28 | `PLAYBACK-CODEC-MAP.md:72, 109-110`; `PLAYBACK-CHAIN-TRACED.md:88` | Record stride `0x60` | `0x89DDA LSL #6,R4` = `0x40` (`PLAYBACK-DEEP-DIVE.md:253`) |
| 29 | `CODEC-ERROR-ROOT-CAUSE.md:48-50, 122-124, 189, 210` | `FF` is the error state; codec offsets cover the GOP buffers; no 8/24/40 build tested | Its own header `:9-12`; KM:269-270, 276 |
| 30 | `WIDER-VIDEO.md:185, 246-257` | 2304-column limit; 2240 widest | Withdrawn at `:238-239` and KM:55; body unchanged |
| 31 | `WIDER-VIDEO.md:32-34` | 2048 or 2560 file possible / not ruled out | KM:316: codec pitch masked `0x7FF` (code + partial emulation) |
| 32 | `VIDEO-PIPELINE.md:3-4, 359-366, 404` | All confirmed; `0x40050100/02` set the field of view | Same file `:12-13`: HDMI output, disproven; `:396` failed on camera |
| 33 | `VIDEO-PIPELINE.md:70, 159-161, 294-296` (†part) | `0x6D6D4` sets output size; 1:1 needs window struct/validator change | 1:1 reached through tables (`README.md:10-14`, `WIDER-VIDEO.md:297`) |
| 34 | `VIDEO-PIPELINE.md:95` | id 24 is "Class A" | 72 `LDI:32` instruction immediates (KM:318) |
| 35 | `AE-AWB-MAP.md:35` (and :84, :121, :177 †) | `0x4000C020` is an ISP parameter bank | Retracted: `AE-AWB-ALGORITHM.md:19` (exposure grid) |
| 36 | `USB-FILESYSTEM-MAP.md:179`; `HANDOFF-FROM-MIMO.md:102` | Dispatch table "not stored in ROM"; "proven absent" | Image `0x356968`: `fc01`/`fc02` records with handlers `0x206A2A`... exist. Wrong for the vendor commands; a standard PTP opcode table is still unproven either way |
| 37 | `KM:33-35` (tagged [I]) | Setting value 1 gives the twin modes | `switch-study/2-value-map.md:70-71, 81-82`: stock stores 0 before reading it (static) |
| 38 | FULL:313-316 (†) | ids store the event id / register a batch | Contradicted by FULL:277-282 |
| 39 | `DECODE-LOOP-EMULATED.md:65` | 453 real iterations | `DESC-MATCH-PROOF.md:192`: 453 arrivals, 227 executed |

The two older examples ("26-bit limit", "15-frame clips silent") appear only with their corrections
(KM:300 then 302; KM:320). See B5 on how strong the replacement claim is.

## B. Unproven, and a decision, build or safety statement depends on it

| # | Claim (where) | What would prove it |
|---|---|---|
| B1 | `MAIN24` is the daily build; `MAIN30` current (`README.md:108`, `PARKED-OPTIONS.md:3-4`, fw:217-222). These exact files were never run | Flash; record 1080p24 and 720p60; play back; take a NEF |
| B2 | 720p playback "works" for the MAIN builds (`README.md:44`). Proven on `GOP720` only | Same test as B1 |
| B3 | 1:1 30 fps is good. `FPS30B`/`MAIN30` leave 8 spare rows (stock smallest 22, "unknown", 121:694) and carry ids 82, 84 whose reason did not hold (†). About 10 s proven | A long 1080p30 recording |
| B4 | Freeze: battery out and reflash (`README.md:74-75`, `HANDOVER-TO-OPENCODE.md:32` "way back at any time"). Held for freezes seen; not for a fault before the Update menu | Trace the resident code at `0xE0000`-`0xFFFFF` or a second updater path |
| B5 | 80 Mbps failed because 80,000 wraps to 14,464 in a 16-bit field (KM:320 tags it [code]). The `STH` at `0x8A064` is code. That it explains the camera result is not: `BITRATE-80-CHECK.md:167-176` says [unknown] | Read the codec's config reader, or one more predicted wrap value on camera |
| B6 | "64 Mbps is practically the maximum"; higher bitrate Closed (KM:320, `PARKED-OPTIONS.md:10`) | Same as B5, plus no other rate cap |
| B7 | id 40 counts as values-only although it changes gate results (`PATCHES.md:550` "not decided"; in every current build) | A user ruling or named exception. Not a test |
| B8 | `switch-study` design A is "value changes only" (`2-value-map.md:12-15, 91-103`). It rewrites jump tables `0x30C214-1C` and `0x281344` (image bytes are code addresses), which changes control flow | Name the exception under `BRICK-SAFETY.md`; then emulator, caller audit, camera |
| B9 | Code 7 is free, twins can be re-enabled, `0x125BDE` is harmless in 1:1 (`2-value-map.md:48-50`) | Trace/emulate; caller audit of `0x1C3A74`/`0x1C4438` |
| B10 | Switch needs new code (`1-menu-flag.md:9-11`) against "0 new instructions" (`2-value-map.md:15`). Neither is run-tested. They also differ on whether id 60 can go (`:54` vs `:122`) | One design, emulated, then camera |
| B11 | `0xD4A38` region is free and executable (`3-code-space-risk.md:29-32` lists its own unknowns) | Its staged ladder; emulator alone cannot prove instruction fetch |
| B12 | USB ban for ids 53+ (`README.md:56`, KM:124). Exceptions for 94/95/96 elsewhere (`HANDOVER-TO-OPENCODE.md:20`, KM:233). No trace shows why the number 53, or whether plugging in alone can reach a flash write | Trace USB paths to `0x19600C`/`0x195F62`. Keep the ban meanwhile |
| B13 | `UsbRead` is read-only (`README.md:77`). `FC01` reloads settings and `FC02` sets a bit, persistence unknown (KM:224-227 †) | Trace whether `0x9D26459A` is saved to flash |
| B14 | 1080p playback needs groups of about 6 (`README.md:46`, KM:296). Validator behaviour is emulated (`PLAYBACK-1080-GROUP6.md`); group size at 6 is scaled, not measured | Record a 6-frame clip and measure; then playback test |
| B15 | "Faster rows are closed" (KM:312, [inference]). Only 574 units failed; 640 untested | A 630/640 test (freeze risk) |
| B16 | 1984 is the widest saved file, not worth pursuing (KM:316) | Find where the encoder takes its picture size |
| B17 | "Window edits break playback" (`PATCHES.md:556-574`, `TESTING.md:188` †). Those builds had id 24, and 64 Mbps clips never played on any build (KM:276): confounded | A normal-rate clip on one of those builds |
| B18 | id 94 alone breaks normal playback (J:39227, `PARKED-OPTIONS.md:31` area). The recorded test is `USBPLAY2` (id 95) (†) | Normal clip on an id 94 build |
| B19 | CENTRED autofocus position is right (rests on the reasoning disproved for exposure, A.3) | Off-centre focus-point test |
| B20 | 1:1 builds: NEF, 2-3 min clip, flicker, shading, tracking (`PARKED-OPTIONS.md:38`, correctly marked unchecked) | Camera |
| B21 | "True 1:1". KM:116-118: older clips covered 30-31% where 33% is expected, cause unknown (†whether repeated on MAIN) | Tripod chart, pixel scale against a photo |
| B22 | Block0 is the second CPU's code; start-up area "erased first" (`BRICK-SAFETY.md:230-232`) (†) | Trace the load path and the updater erase order |
| B23 | A slow card ends in "Recording interrupted" through buffer overrun (`BITRATE-80-CHECK.md:235` area) (†) | Trace from `0x660E0` to the stop reason |
| B24 | Syscall meanings: `KERNEL-MAP.md:46, 274-277` (`0xC9` wait flag) against `SYMBOL-TRANSFER-101-TO-104.md:63-73` (`sig_sem`, `chg_pri`, `sta_tsk`). One side is wrong; which is not shown | Disassemble the three handlers |
| B25 | "3-hour live view" proven (`README.md`, `PATCHES.md:168`). `TESTING.md:86` records no duration (†) | A timed run |

## C. Stated as fact with no evidence in the docs

| Where | Claim |
|---|---|
| `PATCHES.md:186, 246` | "4-window probe proved" `0x2813F4` is playback-side; no camera file or result recorded. J:1139/1188 still call these tables the sensor readout window |
| `PATCHES.md:421-424` | 30 Mbps at 640x424 is the encoder's "quantiser floor", under "traced, not inferred" |
| `POWER-MANAGEMENT-MAP.md:344` (also :22, :48, :339 †) | Watchdog `0x5000010C` tagged [camera]; no observation cited. `INPUT-CONTROLS-MAP.md:102-107` says it may be an LED |
| `KERNEL-MAP.md:247-249` | New menu parameters can be added with a record and a thunk |
| `KERNEL-MAP.md:282-284` | Injected code can call `INT #0x40`; tasks can be added by extending `0xD3468`. Never run |
| `BRICK-SAFETY.md:143`, `TESTING.md:59` | Update button is hidden while USB is connected |
| `UI-MENU.md:40-42` | Focus aids are not implemented (basis: string search) (†basis) |
| `UI-MENU.md:6` | Values-only offered as safety (contrary to `BRICK-SAFETY.md:231`) |
| `AF-LENS-MAP.md:360` | RAM addresses called "patch surfaces"; no ROM source shown |
| `FIX-64MBPS-PLAYBACK.md:94-95`, `PLAYBACK-DEEP-DIVE.md:157` | User approval tagged [camera]; it is not camera evidence, and it was for builds now rejected |
| `VIDEO-PIPELINE.md:379-380` (†) | Why attempts 41-47 failed, and "binned" readout |

## D. Counts per file (the rest)

Tags = `[inference]`, `[inferred]`, `[guess]`, `[unproven]`. Hedged = untagged lines containing likely, probably,
presumably, should, assume, expected, might, may be, appears or seems. Raw regex counts, lines cited above included;
a hedge word is not proof of a problem. They differ from the first scan (289 / 127), which used its own patterns.
`[unknown]` is not counted.

| File | Tags | Hedged |
|---|---|---|
| `README.md` | 0 | 1 |
| `firmware/README.md` | 0 | 2 |
| `ghidra/README.md` | 0 | 0 |
| `docs/AE-AWB-ALGORITHM.md` | 6 | 4 |
| `docs/AE-AWB-MAP.md` | 0 | 3 |
| `docs/AF-LENS-MAP.md` | 0 | 1 |
| `docs/BITRATE-80-CHECK.md` | 8 | 1 |
| `docs/BRICK-SAFETY.md` | 0 | 3 |
| `docs/CODEC-ERROR-ROOT-CAUSE.md` | 18 | 1 |
| `docs/DECODE-LOOP-EMULATED.md` | 6 | 1 |
| `docs/DESC-MATCH-PROOF.md` | 5 | 2 |
| `docs/DISP-TASK-PROOF.md` | 7 | 2 |
| `docs/FIRMWARE-FULL-MAP.md` | 33 | 5 |
| `docs/FIRMWARE-MAP.md` | 0 | 3 |
| `docs/FIX-64MBPS-PLAYBACK.md` | 8 | 1 |
| `docs/HANDOFF-FROM-MIMO.md` | 0 | 0 |
| `docs/HANDOVER-64MBPS-FIX-TO-CLAUDECODE.md` | 1 | 0 |
| `docs/HANDOVER-NEXT-TO-CLAUDECODE.md` | 2 | 0 |
| `docs/HANDOVER-TO-CLAUDECODE.md` | 18 | 6 |
| `docs/HANDOVER-TO-OPENCODE.md` | 0 | 2 |
| `docs/INPUT-CONTROLS-MAP.md` | 4 | 1 |
| `docs/ISP-EEPROM-MAP.md` | 13 | 1 |
| `docs/KERNEL-MAP.md` | 0 | 1 |
| `docs/KNOWLEDGE-MAP.md` | 11 | 13 |
| `docs/MENU-SETTINGS-MAP.md` | 0 | 7 |
| `docs/NEF-LOSSLESS.md` | 0 | 2 |
| `docs/ONE-TO-ONE-TEST.md` | 4 | 20 |
| `docs/PARKED-OPTIONS.md` | 0 | 2 |
| `docs/PATCH-COMPARE-PROOF.md` | 3 | 0 |
| `docs/PATCHES.md` | 0 | 5 |
| `docs/PAUSED-AGENTS-EVALUATION.md` | 3 | 1 |
| `docs/PLAN.md` | 0 | 0 |
| `docs/PLAYBACK-1080-GROUP6.md` | 1 | 2 |
| `docs/PLAYBACK-CHAIN-TRACED.md` | 22 | 0 |
| `docs/PLAYBACK-CODEC-MAP.md` | 15 | 0 |
| `docs/PLAYBACK-DEEP-DIVE.md` | 11 | 0 |
| `docs/POWER-MANAGEMENT-MAP.md` | 15 | 3 |
| `docs/RECORDING-FLOW.md` | 10 | 3 |
| `docs/REPLY-TO-HY4.md` | 0 | 0 |
| `docs/REPLY-TO-MIMO.md` | 1 | 2 |
| `docs/REQUEST-DOC-CORRECTIONS-TO-CLAUDECODE.md` | 1 | 1 |
| `docs/REQUEST-STOCK-FIRMWARE-CONTROL.md` | 2 | 0 |
| `docs/ROW-TIME-DEPENDENCIES.md` | 10 | 2 |
| `docs/SAFETY-HEADROOM-AUDIT.md` | 36 | 6 |
| `docs/SENSOR-COPY-TEST.md` | 0 | 7 |
| `docs/SYMBOL-TABLE.md` | 0 | 0 |
| `docs/SYMBOL-TRANSFER-101-TO-104.md` | 1 | 3 |
| `docs/SYNC-TO-OPENCODE.md` | 0 | 0 |
| `docs/TESTING.md` | 0 | 1 |
| `docs/UI-MENU.md` | 0 | 1 |
| `docs/USB-FILESYSTEM-MAP.md` | 0 | 2 |
| `docs/VIDEO-PIPELINE.md` | 0 | 2 |
| `docs/WIDER-VIDEO.md` | 0 | 14 |
| `docs/switch-study/1-menu-flag.md` | 12 | 1 |
| `docs/switch-study/2-value-map.md` | 0 | 1 |
| `docs/switch-study/3-code-space-risk.md` | 0 | 1 |
| `tools/d3200-0104-patches.json` | 0 | 9 |
| **Total** | 287 | 152 |

## Fixed / not fixed (2026-12-26)

Corrections were added as dated notes beside the old text. A few current-status lines were reworded, with the old
wording quoted where it matters (`BRICK-SAFETY.md`). Line numbers in the tables above are from before these edits.
Only Markdown and patch `notes` strings were changed by this pass; the patch JSON parses, and the 21 changed notes
are append-only with every other field identical.

**Fixed (noted as corrected or "not proven"):** A rows 1-36 and 38-39; row 37 in `KNOWLEDGE-MAP.md`; B1, B2, B3
(recording length only), B4, B12, B13, B14, B15, B17, B18, B19, B21, B24, B25; all C rows.

**Already fixed before this pass (by another agent):** B5 and B6 (`KNOWLEDGE-MAP.md`, `PARKED-OPTIONS.md`,
`BITRATE-80-CHECK.md` now say the cause and ceiling are unknown). B23 is already marked `[unknown]` there.

**No change needed:** B7 (`PATCHES.md` already says not decided), B16 (basis and limit already stated), B20 (already
marked unchecked).

**Not fixed:**

| Item | Why |
|---|---|
| B8, B9, B10, B11 | In `switch-study/`, which another agent owns |
| B3, the reason given for ids 82 and 84 | Not re-verified here |
| B22: block0 role, "start-up area erased first" (`BRICK-SAFETY.md`) | Not re-verified; a safety statement, left as written |
| Patcher blocks only `blocked:true` ids; `verify-image.py` lacks checks 9-10 | Docs now say so. The code was not changed (docs only) |
| Ids 65-67, 86, 87, 98 notes | No camera result checked for them; left as written |

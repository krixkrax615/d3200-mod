# D3200 1.04 Patch Catalog

Single source of truth for every patch ID in `tools/d3200-0104-patches.json`.

> **Status notice 2026-12-29:** this hand-maintained catalog covers ids **1-61** (the early 1:1 / safety work). The authoritative database now also includes ids 62-903 (codec probes, STATES/QPR probes, bitrate-overflow builds, SKIPGUARD/NOQP51/QPR5X/NOSKIPALL, playback-draft 107, etc.). For those, read `tools/d3200-0104-patches.json` and the current docs: `docs/ENCODER-CAMPAIGN-2026-12-28.md` (§7 update), `docs/TINY-FRAME-2026-12-29.md`, `docs/CARD-FAT32-BOOT.md`, `docs/PLAYBACK-1984-BLOCKER.md`. The summary table below is historical and not regenerated for ids 62+.

Generated from the database (addresses are exact) with a hand-maintained status/verdict layer.

**Safety class**: A = data constant · B = non-branch instruction immediate · C = control-flow behavior/opcode/register changes (forbidden) · D = boot (forbidden). A compare-immediate that changes which branch is taken is Class C, even if opcode/register bits are preserved.


> **Rule:** only Class A/B may be flashed. Class C/D are blocked in the patcher.

> **Correction 2026-12-26:** the patcher does **not** block all of Class C/D or all bad patches. `tools/patch-firmware.js` refuses only ids marked `blocked:true`: 1, 2, 9, 10, 20, 26, 32. It will build ids 48 and 49 ("do not flash") and the rejected ids 69, 72-74, 94, 95 and 99. Check the id list yourself before every build.


## Summary

| ID | Status | Class | Sites | Name |
|---|---|---|---|---|
| 1 | **BLOCKED** | C | 6 | HDMI audio without sound level meter |
| 2 | **BLOCKED** | C | 4 | Multi-Language Support |
| 3 | **Available** | A | 6 | Video 1080 HQ 36mbps Bit-rate |
| 4 | **Available** | A | 6 | Video 1080 HQ 54mbps Bit-rate |
| 5 | **Available** | A | 12 | Video 1080 HQ 36mbps Bit-rate NQ old HQ |
| 6 | **Available** | A | 12 | Video 1080 HQ 54mbps Bit-rate NQ old HQ |
| 7 | **Available** | A | 12 | Video 1080 HQ 64mbps Bit-rate NQ old HQ |
| 8 | **ACTIVE** | A | 1 | Change 15 - minute LiveView to 3 - hour |
| 9 | **BLOCKED** | C | 2 | NEF lossless trampoline (control flow) |
| 10 | **BLOCKED** | C | 3 | Video time-limit removal (UNTESTED on D3200 - disabled upstream) |
| 11 | **Disproven** | A | 1 | Video 1:1 centre crop (1080p) - EXPERIMENTAL, NOT FLASHED |
| 12 | **Disproven** | A | 1 | Video 1:1 centre crop (3:2 stills-LV) - EXPERIMENTAL, NOT FLASHED |
| 13 | **Disproven** | B | 2 | Video aspect 2.39:1 cinemascope - EXPERIMENTAL, NOT FLASHED |
| 14 | **Disproven** | B | 2 | Video aspect 2.35:1 - EXPERIMENTAL, NOT FLASHED |
| 15 | **Disproven** | B | 2 | Video aspect 2.20:1 - EXPERIMENTAL, NOT FLASHED |
| 16 | **Disproven** | B | 2 | Video aspect 1.85:1 flat - EXPERIMENTAL, NOT FLASHED |
| 17 | **Disproven** | A | 2 | Video 1:1 + 2.39:1 cinemascope (true pixel crop) - EXPERIMENTAL, NOT FLASHED |
| 18 | **Partial** | A | 120 | Menu relabel 1080p -> 1920x804 (all languages) - EXPERIMENTAL, NOT FLASHED |
| 19 | **Disproven** | B | 56 | Crop-only 720p ROI + menu label (does NOT change encoded raster) |
| 20 | **BLOCKED** | C | 57 | 640-slot square crop rewrite (Class C control-flow change) |
| 21 | **Diagnostic** | A | 4 | DIAGNOSTIC: 4 distinct sensor windows (mapping probe) - NOT FOR PRODUCTION |
| 22 | **No effect shown** | B | 4 | TRUE 1:1 pixel readout (sensor window 6016x3384 -> 1920x1080) - EXPERIMENTAL |
| 23 | **Superseded** | A | 60 | 64 Mbps for ALL remaining video modes - EXPERIMENTAL, NOT FLASHED |
| 24 | **ACTIVE** | B | 72 | Uniform 64 Mbps video bitrate for every mode (replaces id 7 + id 23) |
| 25 | **Diagnostic** | B | 2 | DIAGNOSTIC: 1:1 only in cases 7/8 (0x1DB1BC) - mapping probe |
| 26 | **Blocked** | B | 10 | 1:1 in the 3:2 sensor-window cases (stills risk) |
| 27 | **Draft** | B/A | 9 | 1:1 via the 16:9 zoom window (3008x1692 -> 1920x1080) |
| 28 | **Draft** | A | 1 | NEF lossless via item-record default (mode=2), data-only |
| 29 | **Draft** | B | 8 | 1:1 in the DSP/LiveView preview window (path 2) |
| 30 | **Draft** | B | 10 | 1:1 in path-1 3:2 cases (the Live View window) |
| 31 | **Draft** | B | 22 | 1:1 in path-3 window fn (0x1C3B02) + zoom-switch 3:2 |
| 32 | **Blocked** | B | 1 | NEF compare-immediate (changes branch selection; test did not demonstrate lossless) |
| 33 | **Rejected** | B | 3 | NEF lossless via mode-value rewrite (LDI:8 immediate 1->2, Class B data-only) |
| 34 | **Rejected** | B | 2 | NEF lossless via DAT_9d25d213 discriminator + codec literal (root cause, Class B) |
| 35 | **Rejected** | B | 4 | NEF lossless via sticky mode=2 + stop the bit-clear (root cause v2, Class B) |
| 36 | **Rejected** | B | 5 | NEF lossless: sticky mode=2 + stop BOTH bit3 clears (root cause v3, Class B) |
| 37 | **Rejected** | B | 7 | NEF lossless: force gate open + mode 2 (emulator-proven, Class B) |
| 38 | **Superseded** | B | 8 | NEF lossless: set bit 3 AND stop the capture copy from erasing it |
| 39 | **Rejected** | B | 6 | NEF lossless via codec-consumer values (no flag needed) |
| 40 | **ACTIVE** | B | 18 | NEF lossless: set the lossless flag itself (all consumers follow) |
| 41 | **Rejected** | A/B | 15 | 1:1 centre crop for 1080p video (16:9 window 6016x3384 -> 1920x1080) |
| 42 | **Rejected** | A/B | 26 | 1:1 centre crop attempt 2: DSP/ISP window setter + all gates consistent |
| 43 | **Rejected** | A/B | 15 | DIAGNOSTIC PROBE: all 16:9 window sources -> 3008x1692 (half FOV) |
| 44 | **Rejected** | A/B | 27 | 1:1 crop attempt 3: ROM size-record (record window) + display + gates, all consistent |
| 45 | **Draft** | B | 2 | 1:1 crop attempt 4 (lossless model): force the window-table write to the output size |
| 46 | **Rejected** | B | 2 | 1:1 crop attempt 4b: point the ISP input-window read at the forced table copy |
| 47 | **Rejected** | B | 1 | 1:1 crop attempt 5: record-path only - ISP readout from the output struct |
| 48 | **Rejected** | B* | 2 | 1:1 crop attempt 6: enable the firmware's own centre-crop (the gate byte retarget) |
| 49 | **Rejected** | B* | 2 | 1:1 crop attempt 7: crop gate, retarget to the guaranteed-zero byte |
| 50 | **Rejected** | B | 2 | 1:1 crop attempt 8: force the ISP readout-window registers (0x40050100/02) |
| 51 | **Rejected** | B | 2 | 1:1 crop attempt 9: the ISP window-rect registers (0x40050050-0x5A) |
| 52 | **Diagnostic** | A | 1 | DIAGNOSTIC: move the 1080p sensor window up by 300 rows (which settings copy is used?) |
| 53 | **Diagnostic** | B | 2 | DIAGNOSTIC: live view and video read the sensor settings from the firmware file, not the stored copy |
| 54 | **Experimental** | A | 2 | 1:1 stage 1: 1080p reads every sensor row (columns unchanged, picture stretched tall) |
| 55 | **Rejected** | A | 1 | 1:1 stage 2a: 1080p sensor column mode 3 -> 2 (register 0x1D) |
| 56 | **Experimental** | A | 1 | 1:1 stage 2a-2: 1080p sensor register 0x1F bit 0 set (0xF8 -> 0xF9) |
| 57 | **Experimental** | A | 11 | 1:1 stage 2c: 24 fps timing for full-width rows (row time, frame length, exposure table, chip 2) |
| 58 | **Experimental** | B | 3 | 1:1 stage 2c: exposure and chip 2 routines read the settings from the firmware file |
| 59 | **Experimental** | A | 3 | 1:1 stage 2d: anti-flicker exposure table for the 24 fps full-width timing |
| 60 | **Experimental** | B | 4 | 1:1 stage 2d: menu choices 1080p 30 and 1080p 25 record at 24 fps |
| 61 | **Experimental** | A | 1 | 1:1 stage 2e: autofocus start time for the 24 fps full-width timing (partial fix) |
| 62 | **Experimental** | A | 10 | Widescreen test 1: 1080p picture 1792 columns wide instead of 1984 (narrow diagnostic) |
| 63 | **Experimental** | A | 6 | Wide A, part 1: sensor chip 2 sends 1230 column pairs in 1080p instead of 1006 |
| 64 | **Experimental** | A | 14 | Wide A, part 2: 1080p picture 2432 columns wide instead of 1984 |
| 65 | **Experimental** | A | 6 | Wide 2240, part 1: sensor chip 2 sends 1134 column pairs in 1080p instead of 1006 |
| 66 | **Experimental** | A | 14 | Wide 2240, part 2: 1080p picture 2240 columns wide instead of 1984 |
| 67 | **Experimental** | B | 1 | Wide 2240, part 3: incoming row length 2304 instead of 2048 (live view, 720p and 1080p) |
| 68 | **Experimental** | A | 6 | 1:1 stage 3, part 1: sensor chip 2 sends 2012 column pairs in 1080p instead of 1006 |
| 69 | **Rejected** | A | 2 | 1:1 stage 3, part 2: 1080p picture starts at column 2019 instead of 7 (centred crop) |
| 70 | **Experimental** | B | 1 | 1:1 stage 3, part 3: incoming row length 4064 instead of 2048 (live view, 720p and 1080p) |
| 71 | **Experimental** | A | 4 | 1:1 stage 3c: 1080p capture window starts at column 2019 instead of 7 (centred crop) |
| 72 | **Rejected** | A | 11 | 1:1 stage 4: faster 24 fps timing, 574 units per row instead of 686 (replaces id 57) |
| 73 | **Rejected** | A | 3 | 1:1 stage 4: anti-flicker exposure table for 574 units per row (replaces id 59) |
| 74 | **Rejected** | A | 1 | 1:1 stage 4: autofocus start time for 574 units per row, partial fix (replaces id 61) |
| 75 | **Experimental** | A | 33 | 1:1 stage 5, part 1: 1:1 picture 1984x924 instead of 1984x1116 (replaces id 54) |
| 76 | **Experimental** | A | 12 | 1:1 stage 5, part 2: 25 fps timing slot carries the 30 fps timing for full-width rows |
| 77 | **Experimental** | B | 15 | 1:1 stage 5, part 3: movies at 30 fps use the 25 fps slot; menu avoids unprepared modes (replaces id 60) |
| 78 | **Rejected** | A | 6 | 1:1 stage 6: sensor chip 2 starts at column pair 240 instead of 0 (crop moves right by 480 columns) |
| 79 | **Experimental** | A | 6 | 1:1 stage 7, part 1: sensor chip 2 sends 1518 column pairs in 1080p instead of 1006 |
| 80 | **Experimental** | A | 2 | 1:1 stage 7, part 2: 1080p picture stage starts at column 1031 instead of 7 (halfway to the centre) |
| 81 | **Experimental** | B | 1 | 1:1 stage 7, part 3: incoming row length 3072 instead of 2048 (live view, 720p and 1080p) |
| 82 | **Rejected** | A | 1 | 1:1 stage 5 fix: chip 2 frame row count 976 instead of 1168 (939 sensor rows + 37) |
| 83 | **Rejected** | A | 2 | 1:1 stage 8: 1080p picture stage starts at column 519 instead of 7 (safe under both unit readings) |
| 84 | **Experimental** | A | 12 | 1:1 stage 5c: 30 fps slot with 984 rows per frame, sensor faster than the recorder clock (replaces id 76) |
| 85 | **Experimental** | A | 1 | Chip 2 probe A (1080p): register 0x085 = 1006 << 8, tested as chip 2's first output column pair |
| 86 | **Experimental** | A | 1 | Chip 2 probe B (720p): register 0x086 low byte = 32, tested as chip 2's first output column pair |
| 87 | **Experimental** | A | 1 | Chip 2 probe C (1080p): register 0x085 low byte = 32, tested as chip 2's first output column pair |
| 88 | **Experimental** | A | 2 | Picture stage probe (1080p): start column 39 instead of 7, nothing else changed |
| 89 | **Experimental** | A | 2 | Picture stage probe (1080p): table field +A 1014 instead of 10, tested as the horizontal start |
| 90 | **Camera-Confirmed** | A | 2 | 1:1 centred (1080p): picture stage horizontal start (table +A) 2014 instead of 10 |
| 91 | **Rejected** | A | 2 | Exposure test (1080p): picture stage input width (table +C) 4006 instead of 1992 |
| 92 | **Camera-Confirmed** | A | 2 | 1:1 centred (1080p): exposure grid starts at column 2063 instead of 47 |
| 93 | **Experimental** | A | 2 | 1:1 centred (1080p): exposure grid starts at column 2051 instead of 47 (exact shift; replaces 92) |
| 94 | **Rejected** | B, rule exception | 12 | Playback: four 6 MB frame-group buffers instead of 3 MB, so 64 Mbps clips can load |
| 95 | **Rejected** | B, rule exception | 14 | Playback: four 4.75 MB buffers and a 19 MB codec range (replaces 94) |
| 96 | **Camera-Confirmed** | B | 1 | 720p 60: 15 frames per group instead of 30, so a 64 Mbps group fits the 3 MB playback buffer |
| 97 | **Camera-Confirmed** | B | 1 | 1:1 30 fps: the recorder frame clock for slot 1 is 30000/1001 instead of 25000/1000 |
| 98 | **Experimental** | A | 2 | Wide 2240 (1080p): picture stage horizontal start (table +A) 1774 |

> **Correction 2026-12-26:** in the rows for ids 69, 80, 83 and 88, "column" is wrong. Field `+8` of table `0x35ECE8` moved the crop **down** (PROBE3, `ONE-TO-ONE-TEST.md`). The horizontal start is `+A`.

`B*`: the changed bytes are Class B immediates, but the purpose is to change which branch is taken.
Under BRICK-SAFETY.md §0 that is forbidden. Do not flash or reuse ids 48 and 49.

## Detail


### id 1 — HDMI audio without sound level meter

- **Status:** BLOCKED  ·  **Class:** C  ·  **Sites:** 6
- **Addresses (mem):** `0x1D65AC`, `0x1D7668`, `0x1D7746`, `0x1D781A`, `0x1DB33C`, `0x240216`
- **Verdict:** Excluded: replaces a CALL with NOPs + LDI (control flow). HDMI-audio worked on camera but violates the rule.

### id 2 — Multi-Language Support

- **Status:** BLOCKED  ·  **Class:** C  ·  **Sites:** 4
- **Addresses (mem):** `0x383EE4`, `0x387D52`, `0x418648`, `0x4245B6`
- **Verdict:** Excluded: flips branch conditions (E2->E0 etc). Not safe.

### id 3 — Video 1080 HQ 36mbps Bit-rate

- **Status:** Available  ·  **Class:** A  ·  **Sites:** 6
- **Addresses (mem):** `0x6398C`, `0x63992`, `0x639B8`, `0x639BE`, `0x63A04`, `0x63A0A`
- **Verdict:** 36 Mbps. Superseded by id 24.

### id 4 — Video 1080 HQ 54mbps Bit-rate

- **Status:** Available  ·  **Class:** A  ·  **Sites:** 6
- **Addresses (mem):** `0x6398C`, `0x63992`, `0x639B8`, `0x639BE`, `0x63A04`, `0x63A0A`
- **Verdict:** 54 Mbps. Superseded by id 24.

### id 5 — Video 1080 HQ 36mbps Bit-rate NQ old HQ

- **Status:** Available  ·  **Class:** A  ·  **Sites:** 12
- **Addresses (mem):** `0x6398C`, `0x63992`, `0x639A0`, `0x639A6`, `0x639B8`, `0x639BE`, `0x639CC`, `0x639D2` (+4 more)
- **Verdict:** 36 Mbps HQ / old-HQ NQ. Superseded by id 24.

### id 6 — Video 1080 HQ 54mbps Bit-rate NQ old HQ

- **Status:** Available  ·  **Class:** A  ·  **Sites:** 12
- **Addresses (mem):** `0x6398C`, `0x63992`, `0x639A0`, `0x639A6`, `0x639B8`, `0x639BE`, `0x639CC`, `0x639D2` (+4 more)
- **Verdict:** 54 Mbps HQ / old-HQ NQ. Superseded by id 24.

### id 7 — Video 1080 HQ 64mbps Bit-rate NQ old HQ

- **Status:** Available  ·  **Class:** A  ·  **Sites:** 12
- **Addresses (mem):** `0x6398C`, `0x63992`, `0x639A0`, `0x639A6`, `0x639B8`, `0x639BE`, `0x639CC`, `0x639D2` (+4 more)
- **Verdict:** 64 Mbps HQ. Measured 61-63 Mbps on 1080p. Superseded by id 24.

### id 8 — Change 15 - minute LiveView to 3 - hour

- **Status:** ACTIVE  ·  **Class:** A  ·  **Sites:** 1
- **Addresses (mem):** `0x27A352`
- **Verdict:** 3-hour LiveView. PROVEN on camera. Table entry 900->10800 sec.

> **Correction 2026-12-26:** the only record found is "camera runs, no auto-off" (`TESTING.md`, 2026-12-23). No duration is recorded there.

### id 9 — NEF lossless trampoline (control flow)

- **Status:** BLOCKED  ·  **Class:** C  ·  **Sites:** 2
- **Addresses (mem):** `0x1B2068`, `0x29DE72`
- **Verdict:** Excluded by the hard rule. This is the only camera-proven lossless route so far (4078/4096 values), but it uses a trampoline. Ids 28 and 32 have not replaced it with a compliant, demonstrated solution.

> **Correction 2026-12-26:** no longer true. Id 40 gave 4096 distinct values on the camera (`DSC_1522`, id 40 entry below).

### id 10 — Video time-limit removal (UNTESTED on D3200 - disabled upstream)

- **Status:** BLOCKED  ·  **Class:** C  ·  **Sites:** 3
- **Addresses (mem):** `0x640E4`, `0x64288`, `0x6500A`
- **Verdict:** Excluded: branch edits. Never tested; disabled upstream.

### id 11 — Video 1:1 centre crop (1080p) - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** A  ·  **Sites:** 1
- **Addresses (mem):** `0x2813F4`
- **Verdict:** Window table 0x2813F4 is PLAYBACK-side (4-window probe proved it). Does not change readout.

> **Correction 2026-12-26:** **not proven.** No camera file or result for the 4-window probe (id 21) was found in the docs. This applies to the id 21 verdict below too.

### id 12 — Video 1:1 centre crop (3:2 stills-LV) - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** A  ·  **Sites:** 1
- **Addresses (mem):** `0x281404`
- **Verdict:** Same playback-side table as id 11. Does not change readout.

### id 13 — Video aspect 2.39:1 cinemascope - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** B  ·  **Sites:** 2
- **Addresses (mem):** `0x610DA`, `0x610E0`
- **Verdict:** Crop-config immediates change the ROI only, NOT the encoded raster. Tested: output stayed 1080p.

### id 14 — Video aspect 2.35:1 - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** B  ·  **Sites:** 2
- **Addresses (mem):** `0x610DA`, `0x610E0`
- **Verdict:** Same as id 13. ROI only.

### id 15 — Video aspect 2.20:1 - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** B  ·  **Sites:** 2
- **Addresses (mem):** `0x610DA`, `0x610E0`
- **Verdict:** Same as id 13. ROI only.

### id 16 — Video aspect 1.85:1 flat - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** B  ·  **Sites:** 2
- **Addresses (mem):** `0x610DA`, `0x610E0`
- **Verdict:** Same as id 13. ROI only.

### id 17 — Video 1:1 + 2.39:1 cinemascope (true pixel crop) - EXPERIMENTAL, NOT FLASHED

- **Status:** Disproven  ·  **Class:** A  ·  **Sites:** 2
- **Addresses (mem):** `0x2813F4`, `0x281420`
- **Verdict:** Playback-side window tables. Does not change readout or raster.

### id 18 — Menu relabel 1080p -> 1920x804 (all languages) - EXPERIMENTAL, NOT FLASHED

- **Status:** Partial  ·  **Class:** A  ·  **Sites:** 120
- **Addresses (mem):** `0x6F066E`, `0x6F1AF3`, `0x70AEB2`, `0x70C3DD`, `0x721E43`, `0x722FC1`, `0x7830DD`, `0x78460C` (+112 more)
- **Verdict:** Label swaps work (menu text changes). Raster claim disproven - text changed but output size did not.

### id 19 — Crop-only 720p ROI + menu label (does NOT change encoded raster)

- **Status:** Disproven  ·  **Class:** B  ·  **Sites:** 56
- **Addresses (mem):** `0x610E2`, `0x610E6`, `0x610EA`, `0x610EC`, `0x6F0651`, `0x6F1B0F`, `0x70AE95`, `0x70C3F9` (+48 more)
- **Verdict:** Crop ROI + label. TESTED: output stayed 1280x720, not 1920x804. Not a raster unlock.

### id 20 — 640-slot square crop rewrite (Class C control-flow change)

- **Status:** BLOCKED  ·  **Class:** C  ·  **Sites:** 57
- **Addresses (mem):** `0x610FE`, `0x6F0643`, `0x6F1B20`, `0x70AE87`, `0x70C40A`, `0x721E18`, `0x722FEE`, `0x7830B2` (+49 more)
- **Verdict:** Excluded: rewrites a case body with BRA:D + NOPs. Also FAILED on camera (output stayed 640x424).

### id 21 — DIAGNOSTIC: 4 distinct sensor windows (mapping probe) - NOT FOR PRODUCTION

- **Status:** Diagnostic  ·  **Class:** A  ·  **Sites:** 4
- **Addresses (mem):** `0x2813F4`, `0x2813F8`, `0x2813FC`, `0x281400`
- **Verdict:** 4-window probe. Proved the 0x2813F4 table is playback-side. Not for production.

### id 22 — TRUE 1:1 pixel readout (sensor window 6016x3384 -> 1920x1080) - EXPERIMENTAL

- **Status:** No demonstrated effect  ·  **Class:** B  ·  **Sites:** 4
- **Addresses (mem):** `0x1DB1A8`, `0x1DB1AE`, `0x1DB1BC`, `0x1DB1C2`
- **Verdict:** Static window-value edit only. The reported camera test showed no FOV change, so this is not a demonstrated 1:1 readout solution; the runtime path is unresolved.

### id 23 — 64 Mbps for ALL remaining video modes - EXPERIMENTAL, NOT FLASHED

- **Status:** Superseded  ·  **Class:** A  ·  **Sites:** 60
- **Addresses (mem):** `0x639E0`, `0x639E6`, `0x63A2C`, `0x63A32`, `0x63A6A`, `0x63A70`, `0x63A7E`, `0x63A84` (+52 more)
- **Verdict:** 64/24 Mbps for remaining modes. Merged into id 24.

### id 24 — Uniform 64 Mbps video bitrate for every mode (replaces id 7 + id 23)

- **Status:** ACTIVE (camera-confirmed 1080p/720p)  ·  **Class:** B  ·  **Sites:** 72
- **Addresses (mem):** `0x6398C`–`0x63CD6` — 36× `LDI:32 #imm,R9` (HQ) + 36× `LDI:32 #imm,R8` (NQ)
- **Mechanism:** all 36 mode/quality leaves of the video bitrate setup function at `0x63940`
  load their HQ/NQ pair from these immediates; the epilogue at `0x63CE0` stores them to the
  two output pointers. Coverage of every leaf is proven from the disassembly (4 switch
  jump tables at `0xCFC04`, `0xCFC14`, `0xCFC30`, `0xCFC4C`, `0xCFC68`).
- **Class correction:** these are **instruction immediates (Class B)**, not Class A data
  constants. The same applies to ids 3–7 and 23, which patch the same instruction slots.
  Opcode/register bytes (`0x9F89`, `0x9F88`) are preserved at every site — audit confirmed
  0 opcode-byte changes. No branch, compare or boot byte is touched.
- **Verdict:** 64 Mbps target applied everywhere. Camera: 1080p **61–65 Mbps**, 720p
  **64.6 Mbps**. 640×424 measured **30.3 Mbps** — the target was raised (stock 3M/2M) but
  that mode did not reach 64M; cause not established. Do not describe 640×424 as 64 Mbps.
- **Consumer chain traced (2026-12-23).** The `0x63940` epilogue writes HQ to `*R11` and NQ
  to `*R10` (`ST R9,@R11` / `ST R8,@R10` at `0x63CF6`/`0x63CF8`). Exactly **four callers**
  invoke it — `0x64254`, `0x64D4E`, `0x6617A`, `0x6C9AA` — each passing two local pointers
  (`R7 = R14-8` plus a stack slot) and then selecting a codec/format id through a 7-case
  switch at jump table `0xCFD48` (cases 0–6 → `0x661A2`, `0x661B2`, `0x661C2`, `0x661D2`,
  `0x66202`, `0x661E2`, `0x661F2`), each calling `0x26BB6A` with id `0x17/0x3B/0x1D/0x0E/
  0x18/0x32/0x19` and joining at `0x66218`. No caller scales, compares or reduces the two
  bitrate values before handing them on.
- **Proven: no static bitrate clamp exists in the main image.** Every aligned `u32` and every
  `LDI:32` immediate in block 1 was scanned for round values 20,000,000–100,000,000. The only
  hits are (a) the 24M/20M pairs inside `0x63940` itself (patched to 64M), (b) `86,400,000`
  at `0x6CFA8` (a clock, 86.4 MHz), (c) the `0xAC75E` config fallbacks. **There is no
  30M / 32M / 62.5M / 80M constant anywhere.** The standard H.264 MaxBR values are absent
  entirely: `62,500,000` (Level 4.2), `240,000,000` (Level 5.1), `13,500,000` (Level 4.0
  Main) occur **zero times** as data or as immediates. So no Level/MaxBR table and no
  frame-rate-independent bitrate ceiling exists as a patchable constant.
- **Mode/raster table found (2026-12-23).** Mem `0x287DC0` holds 28-byte records whose 3rd
  field is an exact pixel count: `0x00010E00` = 69,120 = **320×216**, `0x00042400` = 271,360 =
  **640×424**, `0x000E1000` = 921,600 = **1280×720**, `0x001FA400` = 2,073,600 = **1920×1080**,
  plus 160×90 and 120×120 records. Each also carries three width/height pairs
  (640×320 / 640×424 / 320×424 for the VGA record). So 640×424 is a first-class raster mode
  in the mode table — not an override or a side path. A second 12-byte table at `0x289FC8`
  maps ids **256 → 1280×720** and **257 → 640×424** (and 6080×4012 for the still raster).
- **Mode dispatch traced end-to-end (2026-12-23) — supersedes "leaf unknown".** The three
  arguments of `0x63940` are RAM globals: `R4 = _DAT_9d28a658` / width `_DAT_9d28fde0`,
  `R5 = _DAT_9d28a65c` / fps `_DAT_9d28fdcc`, `R6 = _DAT_9d28a660` / quality
  `_DAT_9d28fde4`. In `FUN_5002c88e` (raw `0x6C88E`) the width is mapped **explicitly by
  comparison**:
  `_DAT_9d28fde0 == 0x780` (1920) → `R4=0`; `== 0x500` (1280) → `R4=1`;
  **`== 0x280` (640) → `R4=2`**; `== 0x140` (320) → `R4=3`.
  Frame rate → inner index `R5`: 24000→0, 30000→2, 15000→3, 2400→4, 50000→5, 60000→1,
  25000→6. Quality → `R6`: `_DAT_9d28fde4` 1→0, 2→1.
- **Independent confirmation from buffer sizes:** the same function selects per-mode raster
  buffers — mode 0 `0x1F6800` = 2,058,240 = 1920×1072, mode 1 `0xDC000` = 901,120 =
  1280×704, **mode 2 `0x41000` = 266,240 = 640×416**, mode 3 `0x20800` = 133,120 =
  640×208. So mode 2 is the 640×424 class, twice over.
- **Exact leaf used by 640×424.** Mode 2 dispatches at `0x63B80` through jump table
  `0xCFC4C` = `[0x63B9A, 0x63BBA, 0x63BDA, 0x63BFA, 0x63C3E, 0x63C0C, 0x63C1E]`, indexed by
  frame rate. Stock targets are 6M/4M (five leaves) and 5M/4M→3M/2M (`0x63BDA`, `0x63C1E`).
  **All seven leaves carry id-24's patched `64,000,000`.** So the VGA menu entry, whatever
  frame rate it selects, receives a 64 Mbps target.
- **No per-mode override exists.** In `FUN_5002c88e` the value returned by `0x63940`
  (`uStack_10`) is written straight to `_DAT_9d28fe7c` — no scaling, no comparison, no
  `min()`. In `FUN_50024d0a` the two returned words are passed unchanged to
  `SUB_0006a16e(mode, 1, HQ, NQ)`. The audio rate is computed separately as
  `channels × bits × samplerate` (PCM), confirming it cannot affect the video target.
- **The only computed-rate candidate is not a clamp.** `FUN_5002cf5a` derives a rate from
  `(fps, _DAT_9d28fdd0, _DAT_9d28fdc0)` with a hard cap of **86,400,000** (the `0x6CFA8`
  constant) and stores it to `_DAT_9d28fe74` / `_DAT_9d28fe78`. Those two globals have
  **only writes and zero readers** in the decompiled code (2 and 1 hits, all stores), and
  no `LDI:32`/pointer reference anywhere in the image. They are not shown to affect the
  video bitrate target.

- **No override path exists.** The only producers of bitrate-scale values in the entire
  image are (a) the 36-leaf `0x63940` ladder (all patched) and (b) the `0xAC75E` config
  fallbacks (top tier 25,000,000, already ruled out). Nothing else emits a video bitrate.
- **Decisive cross-check — there is no shared clamp.** On the same id-24 build,
  `1280×720` measured **64.6 Mbps** while `640×424` measured **30.3 Mbps**. Any global ~30M
  ceiling would have capped 720p as well. Combined with the zero-hit constant scan
  (no 30M/32M/62.5M/80M constant anywhere, no H.264 MaxBR values), **no bitrate clamp exists
  in the main CPU image**. The VGA shortfall is specific to that mode's encoder configuration.
- **CORRECTION — `0x26BB6A` is not a codec table.** Disassembly of its body:
  `0026BB6A  MOV R4,MDL` / `DIV0U R5` / `DIV1 R5` ×32 / `RET:D` / `MOV MDL,R4` —
  it is the **generic 32-bit divide** `R4 = R4 / R5`, with **1265 call sites**. The earlier
  "seven codec ids" reading was wrong: the 7-case switch at `0xCFD48` divides by
  `0x17 / 0x3B / 0x1D / 0x0E / 0x18 / 0x32 / 0x19` = **23 / 59 / 29 / 14 / 24 / 50 / 25**,
  which are NTSC/PAL frame-period divisors (frame-count arithmetic), not encoder
  configurations. **The "codec-per-mode ceiling" hypothesis is withdrawn.**
- **The real bitrate consumer is `SUB_0006a16e` (raw `0x6A16E`).** Called as
  `(mode, 1, HQ, NQ)`, it loads a config struct base `0x9D28FC2C`, maps mode →
  codec/profile id `R10 ∈ {0,1,4,5}` via jump table `0xD1D88`, then does exactly:
  `R4 = HQ / 1000` and `R4 = NQ / 1000` (both via `0x26BB6A`, divisor `0x3E8` = 1000) and
  writes them into that struct. **Every compare in the routine is a small enum test**
  (`CMP #0x4,R4`, `CMP #0x7,R8`, `CMP #0x0/0x1,R5`); there is **no bitrate comparison, no
  `min()`, no ceiling** on the path from the target to the encoder config.
- **Offset-reader search for `_DAT_9d28fe78`/`fe7c`/`fe80` — done.** The struct base
  `0x9D28FD74` puts them at `+0x104 / +0x108 / +0x10C`. `LDI:20 #0x00104/0x00108/0x0010C`
  occurs 130/85/60 times, but the clustered reader at `0x53D1A`–`0x53DE6` is a
  **hardware-register programmer**: it reads u16 fields and packs them into `0x400100xx`
  registers masked to **10–14 bits** (`0x3FFF`, `0xFFF`, `0x3FF`, `0x7FF`). A 64,000,000 bps
  value cannot fit in 14 bits, so those fields belong to a different (display/ISP timing)
  struct. Additionally `9D28 FD74 / FE74 / FE78 / FE7C` have **zero** `LDI:32` loads in the
  whole disassembly. So no reader of the stored bitrate target is reachable statically;
  it is consumed through the struct pointer passed onward.
- **Codec-per-mode evidence (withdrawn — see correction above).**
- **Compressed secondary image — tested negative.** Signature scan found candidate zlib /
  gzip / bzip2 magic bytes in the near-max-entropy regions (`0x90000`–`0xD0000`,
  `0x4D0000`–`0x5D0000`, `0x9D0000`–`0xA90000`), but **0 streams actually decompress**:
  `successfully decompressed streams: 0`. Those hits are random noise at expected density;
  there is no zlib/gzip-wrapped encoder core in those regions.
- **Bitrate register path traced (2026-12-23) — target reaches the encoder intact.**
  `SUB_0006a16e` divides both values by 1000 (`0x3E8`) giving **kbps**, maps mode → codec id
  `R10` via jump table `0xD1D88` (mode 0→0, 1→1, **2→4**, 3→5), writes a codec descriptor
  into struct `0x9D28FC2C` (`+0x00=1, +0x04=5, +0x08=1, +0x0C=1, +0x10=1, +0x14=4,
  +0x18=6` — small enums only), then calls `SUB_00089F9E(codec, 1, HQ_kbps, NQ_kbps, …)`.
  `SUB_00089F9E` saves those three args with `STM0 (R4,R6,R7)` and writes **u16 registers**
  into the encoder block `*(0x9D325EEC)`:
  `+0x1806 = HQ kbps`, `+0x1808 = NQ kbps`, `+0x1822 = HQ kbps` (repeat), `+0x1804 = flag`.
  64,000 kbps = `0xFA00` **fits the 16-bit field** (max 65535), so there is no truncation.
- **Every candidate ceiling ruled out.**
  1. No bitrate comparison or `min()` exists in `SUB_0006a16e` or `SUB_00089F9E` — all
     compares are enum tests (`CMP #0x0/#0x1/#0x4/#0x6/#0x7/#0xA`).
  2. **No bitrate-scale constant exists at either unit.** The bps scan (20M–100M round
     values) found only the `0x63940` ladder, 86.4 MHz and `0xAC75E`. The kbps scan (u16
     10000–65535) found only **frame-rate constants** — `LDI:20` 15000/24000/25000/30000/
     50000/60000 are milli-fps for `_DAT_9d28fdcc`, and 1000/1001 are the kbps divisors.
     The two `30300` u16 hits (`0x977D6`, `0xB909E`) sit in high-entropy random data and
     are noise.
  3. **The `base+0x180A` resolution-class register is not the limiter.** Via table
     `0xD32B4`: mode 0 (1080p) → codec 0 → **`0x400`**, mode 1 (720p) → codec 1 → `0x500`,
     **mode 2 (640×424) → codec 4 → `0x400`**, mode 3 (320) → codec 5 → `0x500`.
     1080p and 640×424 therefore share the same class value yet achieve 63.4 Mbps vs
     30.3 Mbps — so `0x180A` cannot be a per-class MaxBR.
- **Disassembly expanded (2026-12-23) — 16,074 new instructions.** The FR disassembler
  (`com.nikonhacker.disassembly.fr.Dfr`, config
  `tools/d3200-0104.dfr.txt`) was re-run over
  previously unswept regions, producing `d3200-b1-full.asm` (49.8 MB). New CODE ranges:
  `0xAB046–0xB1444` (25.6 KB, 67 prologues — includes the `0xAC75E` ladder),
  `0x26D6E6–0x26DEE5`, `0x435E66–0x436C64`, `0x455A66–0x456C64`, `0x5737EA–0x5741E8`.
  The `0xAC75E` ladder decodes exactly as previously hand-derived (25M/17.5M/12.5M vs
  20M/13,999,872/10M into `R14-4/-8/-0xC`), confirming that analysis.
- **New lead from the expanded code: a rates/limits struct at `0x000C727C`.**
  `0xABD12` is a default initialiser for it:
  `+0x00=0, +0x04=0, +0x08=8,000,000, +0x0C=8,000,000, +0x10=8,000,000,
  +0x14=8,000,000, +0x18=4,000,000`, remaining fields zero. `FUN_5006c02a` (the config
  reader) then overwrites fields with `config_value × 1000 & 0xFFFFFFC0`, falling back to
  the 25M/20M ladder. Only two code sites load the base (`0xABD12`, `0xAC02E`), so readers
  must take it by pointer. **Whether these fields cap the video bitrate is untraced** —
  that is the one remaining static question after the register path was closed.
- **Rates/limits struct reader found — and it is outside the image (2026-12-23).**
  The config block spans `0xC723C`–`0xC7294`. Its initialiser is `0xABD12` (called once from
  `0xABEAC`), which also writes general defaults (`0xC723C`=0, `0xC7250`=3, `0xC7254`=1,
  `0xC7278`=100, `-1` sentinels) and then calls `0x000E5968` with `R4 = 0xC726C` — a pointer
  into the block. **`0xE5968` lies in `0xE0000`–`0xFFFFF`, which is 100 % `0xFF` filler in
  the shipped image.** That whole 128 KB bank is referenced by **68 distinct call/jump
  targets** from the parameter island (`0xE2C34` ×76, `0xE58C4` ×67, `0xF5062` ×17,
  `0xF50FE` ×15, `0xF564C`, `0xF567C`, …) but contains no bytes in the file. It is populated
  at runtime from somewhere not present in this container.
- **Static boundary proven.** The parameter/config subsystem (`0xAB046`–`0xB1444`) computes
  and stores the rates/limits struct, then delegates its consumption to the runtime-loaded
  bank. Since that bank is absent from the firmware image, **no static trace can reach the
  code that would apply a rate ceiling**. This is a proven limit of the artefact, not an
  inference: the consumer address is known (`0xE5968`), its bytes are not.
- **Final verdict (traced, not inferred).** The 64 Mbps target is written to the encoder's
  bitrate registers unmodified and unclamped. Every static candidate for a ceiling
  (constant at bps or kbps scale, `min()`/comparison on the path, the resolution-class
  register) is eliminated by evidence. The 30.3 Mbps of 640×424 is produced by the
  encoder's rate control after receiving a 64,000 kbps target; since 1080p reaches
  63.4 Mbps with the same target and the same `0x180A` class, the difference is intrinsic
  to how the encoder handles a small raster (quantiser floor), outside this image.
- **Practical conclusion:** further constant editing on the bitrate path is not justified.
  id 24 sets the target for every mode; 640×424 already moved 3M→~30M, which proves the
  target took effect. Closing the remaining gap needs runtime/encoder evidence, not more
  static patching.
- **Audit (`D3200_0104_mod-BITRATE64.bin`, MD5 `c253d623573736ff454a3d963610f4b8`):**
  inverse round-trip == stock, block0 (boot) CRC == stock `CF15`, 259 changed bytes,
  0 unexpected.
- **Open lead — RESOLVED (static, 2026-12-23):** the second `LDI:32` ladder at mem `0xAC75E`
  (`25,000,000 / 17,500,000 / 12,500,000` vs `20,000,000 / 13,999,872 / 10,000,000`) lives
  inside `FUN_5006c02a` (raw `0xAC02A`, size 3806) in the Ghidra decompilation. That function
  is a **config-block parameter reader**, not a bitrate setter: it repeatedly calls
  `SUB_000E58C4(block, mode, index)` with blocks `0x82001804`, `0x82001808`, `0x82001820`,
  multiplies the returned value by 1000 and masks it with `0xFFFFFFC0`, storing results into
  the config struct at `0xC727C`+. The 25M/20M constants are the fixed fallback tier alongside
  those computed values. Its dispatch tables (`0xF564C`, `0xF567C`) are absent from the shipped
  image (mem `0xE0000`-`0xFFFFF` is 100% `0xFF` filler), so leaf consumers cannot be named.
  **Verdict: not the 640×424 limiter.** Its highest tier is 25,000,000 bps, below the 30.3 Mbps
  actually measured, and it is outside the `0x63940` encoder-target function. The 640×424
  shortfall is therefore **not an unpatched bitrate constant**; the target is 64 Mbps after id 24
  and the gap is downstream (encoder rate control / VBV / QP floor). Do not patch this ladder.

> **Correction 2026-12-26:** the cause of the 30.3 Mbps at 640x424 is **unknown**. "Quantiser floor" and "the encoder received the target unchanged" are not shown: the encoder was not observed, and the config field is 16 bits wide (`KNOWLEDGE-MAP.md`, 80 Mbps result). Would prove it: reading the encoder config or its program.

### id 25 — DIAGNOSTIC: 1:1 only in cases 7/8 (0x1DB1BC) - mapping probe

- **Status:** Diagnostic  ·  **Class:** B  ·  **Sites:** 2
- **Addresses (mem):** `0x1DB1BC`, `0x1DB1C2`
- **Verdict:** 1:1 in cases 7/8 only. Mapping inconclusive (clips too dark). Superseded by id 22 for actual use.

### id 26 — 1:1 in the 3:2 sensor-window cases (stills risk)

- **Status:** Blocked  ·  **Class:** B  ·  **Sites:** 10
- **Addresses (mem):** `0x1DB158`,`0x1DB15E`,`0x1DB16C`,`0x1DB172`,`0x1DB180`,`0x1DB186`,`0x1DB194`,`0x1DB19A`,`0x1DB1D0`,`0x1DB1D6`
- **Verdict:** Patches the five 3:2 case bodies of jump table `0x320EF8` (cases 0,1,2,3,6)
  from 6016x4000 to 1920x1080. **Blocked because 6016x4000 is the D3200 photo sensor
  (24 MP, 3:2)** - these cases are almost certainly the stills readout, and patching them
  would likely cut photo resolution to 2 MP. Id 22 (16:9 cases, 4/5/7/8) is the correct
  video/LV target and does not affect stills (NEF sizes stayed 20-24 MB throughout).
  Unblock only after proving the 3:2 cases are not on the stills path.

### id 27 - 1:1 via the 16:9 zoom window

- **Status:** Draft  -  **Class:** B (LDI:20 immediates) + A (one data key)  -  **Sites:** 9
- **Addresses (mem):** 0x1FC08E, 0x1FC094, 0x1FC09C, 0x1FC0A2 (window-setting switch cases 4/5); 0x14C2EA, 0x14C2F2, 0x14C31A, 0x14C322 (is_valid_window whitelist); 0x28A090 (lookup key 0x0BC0069C -> 0x07800438)
- **Verdict:** Retargets the tightest 16:9 sensor window 3008x1692 (0.5x zoom = 1.58x downsample) to **1920x1080 = true 1:1**. Same aspect (1.778), so framing logic holds. **16:9 only** - the 3:2 windows (stills) are untouched. Targets the zoom path; the default-zoom base window (*(R8+0x2C)) is NOT changed here. Combine with ids 8, 24.

### id 28 - NEF lossless via item-record default (data-only)

- **Status:** Draft  -  **Class:** A (data constant)  -  **Sites:** 1
- **Address (mem):** 0x356B90 (item 0xFC46 record +0x0C value field)
- **Verdict:** Tested in `DSC_1500.NEF`: 741 distinct code values, consistent with lossy output and no demonstrated effect. The proposed record field is not established as the runtime mode source. Do not describe this as a lossless route or combine it as though it were proven.

### id 29 - 1:1 in the DSP/LiveView preview window (path 2)

- **Status:** Draft  -  **Class:** B (LDI:20 immediates)  -  **Sites:** 8
- **Addresses (mem):** 0x18E816 (width, all cases), 0x18E7C4/0x18E7D0/0x18E7DC/0x18E7E8/0x18E80C (3:2 heights), 0x18E7F4/0x18E800 (16:9 heights)
- **Verdict:** Static hypothesis: retargets candidate preview-window values in jump table `0x2962E0` / DSP block `0x99675D00`. The runtime role and whether this drives sensor readout are not established. The camera test of the combined ids 8, 22, 24, 29 build showed no reported FOV change; it does not isolate id 29. Do not call this the confirmed Live View readout path.

### id 30 - 1:1 in path-1 3:2 cases

- **Status:** Draft  -  **Class:** B  -  **Sites:** 10
- **Addresses (mem):** 0x1DB158/0x1DB15E, 0x1DB16C/0x1DB172, 0x1DB180/0x1DB186, 0x1DB194/0x1DB19A, 0x1DB1D0/0x1DB1D6
- **Verdict:** Static candidate only; the claim that these cases drive Live View has not been demonstrated. Id 30 was not camera-confirmed. Treat the still-capture interaction as unresolved; do not combine or flash based on this description.

### id 31 - 1:1 completeness (path 3 + remaining zoom cases)

- **Status:** Draft  -  **Class:** B  -  **Sites:** 22
- **Addresses (mem):** 0x1C3B18-0x1C3B64 (window fn 0x1C3B02, jump table 0x30C230), 0x1FC056-0x1FC0B4 (zoom switch 3:2 cases)
- **Verdict:** Static coverage hypothesis only; “all identified setters” does not prove that any of them controls sensor readout or recorded FOV. Id 31 was not camera-confirmed. The earlier bundled window edits produced no demonstrated FOV change, so this patch is not a verified 1:1 solution.

### id 32 - NEF lossless via compare-immediate

- **Status:** Blocked — changes branch selection; test did not demonstrate lossless  -  **Class:** B  -  **Sites:** 1
- **Address (mem):** 0x208276, bytes `A8 24` -> `A8 04` (CMP #2,R4 -> CMP #0,R4)
- **Verdict:** The mode-0 assumption was not established. The card contained the build with id 32 (MD5 `21d5880ce51549c62f7fa221a303c0a1`), but `DSC_1505.NEF` had 769 distinct values, matching lossy `DSC_1501.NEF`, not the 4078-value id 9 reference. Camera-installed firmware was not independently verified, so record this as “no demonstrated effect,” not a definitive runtime diagnosis. This compare edit changes branch selection and violates the project's hard no-control-flow rule. Do not flash or extend this route.


### id 33 - NEF lossless via mode-value rewrite (LDI:8 immediate 1->2, Class B data-only)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 3
- **Addresses (mem):** `0x20C4E6`, `0x20C4E2`, `0x20C5C8`
- **Verdict:** Camera: `DSC_1509.NEF` = 666 distinct values (lossy). The edited write does not reach the object the bit-setter reads. Superseded by id 34.

### id 34 - NEF lossless via DAT_9d25d213 discriminator + codec literal (root cause, Class B)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x235246`, `0x3896BE`
- **Verdict:** Camera: `DSC_1512`/`DSC_1513` = 769 distinct values (lossy). The handler writes 0 back to the mode, and the next call clears the bit. Superseded by id 35.

### id 35 - NEF lossless via sticky mode=2 + stop the bit-clear (root cause v2, Class B)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 4
- **Addresses (mem):** `0x2082A8`, `0x20829A`, `0x235246`, `0x3896BE`
- **Verdict:** Camera: `DSC_1514` = 769 distinct values (lossy). Missed the second bit-3 clear at `0x208284`. Superseded by id 36.

### id 36 - NEF lossless: sticky mode=2 + stop BOTH bit3 clears (root cause v3, Class B)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 5
- **Addresses (mem):** `0x208284`, `0x20829A`, `0x2082A8`, `0x235246`, `0x3896BE`
- **Verdict:** The emulator (NefHarness3) showed that the gate blocks the bit-set code, so it could not work. The database records no camera file. Superseded by id 37.

### id 37 - NEF lossless: force gate open + mode 2 (emulator-proven, Class B)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 7
- **Addresses (mem):** `0x20B7E2`, `0x20B842`, `0x208284`, `0x20829A`, `0x2082A8`, `0x235246`, `0x3896BE`
- **Verdict:** The emulator (WipeHarness) showed that the capture copy at `0x1B20FA` erases the bit. The database records no camera file. Superseded by id 38.

### id 38 - NEF lossless: set bit 3 AND stop the capture copy from erasing it

- **Status:** Superseded  -  **Class:** B  -  **Sites:** 8
- **Addresses (mem):** `0x20B7E2`, `0x20B842`, `0x208284`, `0x20829A`, `0x2082A8`, `0x1B2110`, `0x235246`, `0x3896BE`
- **Verdict:** The copy-wipe is real but guarded to run once. The database records no camera file. Superseded by id 39.

### id 39 - NEF lossless via codec-consumer values

- **Status:** Rejected - corrupt NEF on camera
- **Class:** B (value immediates only: LDI:8 / LDI:20 / LDI:32 data)
- **Sites:** 6
- **Addresses (mem):** `0x15F4EA` `C040`->`C030`; `0x15F600` LDI:32 imm `0x294B60`->`0x294DFE`; `0x15F606` LDI:20 imm `0x270`->`0x2E`; `0x15F614` LDI:32 imm `0x2948F0`->`0x294DD0`; `0x15F61A` LDI:20 imm `0x270`->`0x2E`; `0x15F636` LDI:20 imm `0x270`->`0x2E`
- **Verdict:** Camera-tested and failed (`DSC_1516`/`DSC_1517`: corrupt raw data). It missed a third consumer of the bit, at `0x186370`. Superseded by id 40. The pre-test reasoning was: The lossless bit `0x9D264599` bit3 has exactly two consumers (site 1 `0x15F4CE` writes compression-type 3/4; site 2 `0x15F592` copies the 0x2E lossless vs 0x270 lossy codec config block). Patching the flag-clear branches to emit the lossless values makes the codec config identical to stock-with-flag-set (CodecHarness: byte-identical block + cursor, one halfword delta at cursor+0x232 outside the committed block). This is the same consumer effect as camera-proven id 9, so it predicts 4078/4096 lossless NEF. Builds `D3200_0104_mod-LOSSLESS39.bin` (`b2a11fa8...`) and `D3200_0104_mod-BITRATE64-LOSSLESS39.bin` (`8a360b3f...`) pass independent verification (inverse round-trip == stock). See docs/NEF-LOSSLESS.md sections 12-14.

### id 40 - NEF lossless: force all three consumers AND set the flag

- **Status:** ACTIVE - camera-confirmed 2026-12-24
- **Class:** B (value immediates only)
- **Sites:** 18
- **Verdict:** The lossless bit 0x9D264599 bit3 has THREE consumers (compression-type at 0x15F4CE, codec config block at 0x15F592, encoder parameter tables selected at 0x186370/0x1863EA - the last via a computed address). Patch 39 faked only two and produced corrupt raw on camera (DSC_1516/1517). Patch 40 forces all three to the lossless result AND sets the bit itself (gate writes mode 2, handler runs, capture copy cannot erase). CodecHarness/CodecChain show the encoder receives byte-identical config to camera-proven id 9 (lossless init 0x18679E runs and returns 1); LosslessProof shows the bit gets set and survives. Build D3200_0104_mod-LOSSLESS40.bin (dda96657...) passes independent verification. Camera: `DSC_1518` = 3360 distinct values, `DSC_1521` = 4004, `DSC_1522` = 4096/4096. See docs/NEF-LOSSLESS.md sections 15-17.
- **Open review:** `0x20B7E2`/`0x20B842` change a gate's return value, which changes the path its caller takes. The bytes are Class B immediates; whether the effect fits BRICK-SAFETY.md §0 has not been decided.

### id 41 - 1:1 centre crop for 1080p video (16:9 window 6016x3384 -> 1920x1080)

- **Status:** Rejected  -  **Class:** A/B  -  **Sites:** 15
- **Addresses (mem):** `0x2813F4`, `0x2813F8`, `0x2813FC`, `0x281400`, `0x1DB1A8`, `0x1DB1AE`, `0x1DB1BC`, `0x1DB1C2` (+7 more)
- **Verdict:** Camera: `DSC_1523.MOV`: no FOV change; in-camera playback broke. The file itself is valid (1920x1080, 63.5 Mbps).

> **Correction 2026-12-26:** "in-camera playback broke" is **not proven** to be caused by ids 41-47. Those builds used 64 Mbps (id 24), and 64 Mbps clips did not play on any build tried without the playback patches (`KNOWLEDGE-MAP.md` section 14). Would prove it: play a normal-rate clip on one of those builds. The ids stay Rejected.

### id 42 - 1:1 centre crop attempt 2: DSP/ISP window setter + all gates consistent

- **Status:** Rejected  -  **Class:** A/B  -  **Sites:** 26
- **Addresses (mem):** `0x2813F4`, `0x2813F8`, `0x2813FC`, `0x281400`, `0x1DB1A8`, `0x1DB1AE`, `0x1DB1BC`, `0x1DB1C2` (+18 more)
- **Verdict:** Camera: no FOV change; playback still broken. `0x18E7xx` is the preview path, not the record window.

### id 43 - DIAGNOSTIC PROBE: all 16:9 window sources -> 3008x1692 (half FOV)

- **Status:** Rejected  -  **Class:** A/B  -  **Sites:** 15
- **Addresses (mem):** `0x2813F4`, `0x2813F8`, `0x2813FC`, `0x281400`, `0x1DB1A8`, `0x1DB1AE`, `0x1DB1BC`, `0x1DB1C2` (+7 more)
- **Verdict:** Diagnostic probe. Camera: `DSC_1525.MOV`: no FOV change; playback still broken. Rules out four window sources.

### id 44 - 1:1 crop attempt 3: ROM size-record (record window) + display + gates, all consistent

- **Status:** Rejected  -  **Class:** A/B  -  **Sites:** 27
- **Addresses (mem):** `0x2813F4`, `0x2813F8`, `0x2813FC`, `0x281400`, `0x1DB1A8`, `0x1DB1AE`, `0x1DB1BC`, `0x1DB1C2` (+19 more)
- **Verdict:** Camera: `DSC_1526.MOV`: no FOV change; playback still broken. Rules out the ROM size-records.

### id 45 - 1:1 crop attempt 4 (lossless model): force the window-table write to the output size

- **Status:** Draft  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x1892D8`, `0x1892E8`
- **Verdict:** No camera test alone; flashed only with ids 46, 50 and 51. The emulator shows the window table forced to 1920x1080 at encoder init, from hand-built session fields. No FOV change in any combination.

### id 46 - 1:1 crop attempt 4b: point the ISP input-window read at the forced table copy

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x179142`, `0x179146`
- **Verdict:** Camera (with id 45): the display broke; no FOV change. The ISP wrapper is shared with the display.

### id 47 - 1:1 crop attempt 5: record-path only - ISP readout from the output struct

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 1
- **Addresses (mem):** `0x1FC356`
- **Verdict:** Camera: `DSC_1533`/`DSC_1534`: no FOV change. Wrong call site.

### id 48 - 1:1 crop attempt 6: enable the firmware's own centre-crop (the gate byte retarget)

- **Status:** Rejected  -  **Class:** B*  -  **Sites:** 2
- **Addresses (mem):** `0x232C90`, `0x232C9A`
- **Verdict:** Camera: `DSC_1536.MOV`: no change. The new byte also equals 4 in video mode, so the patch did nothing.

### id 49 - 1:1 crop attempt 7: crop gate, retarget to the guaranteed-zero byte

- **Status:** Rejected  -  **Class:** B*  -  **Sites:** 2
- **Addresses (mem):** `0x232C90`, `0x232C9A`
- **Verdict:** Camera: `DSC_1537`: no FOV change. The emulator shows the gate flips, but the crop path does not reach the recording.

### id 50 - 1:1 crop attempt 8: force the ISP readout-window registers (0x40050100/02)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x1C5D22`, `0x1C5D28`
- **Verdict:** Camera (with id 45): no FOV change. The patched function is `HdmiIF_SetInputColorSpace` by its own log strings: HDMI output, not the sensor readout.

### id 51 - 1:1 crop attempt 9: the ISP window-rect registers (0x40050050-0x5A)

- **Status:** Rejected  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x1C5E22`, `0x1C5E28`
- **Verdict:** Camera (with ids 45 and 50): no FOV change. The patched function is `HdmiIF_SetGainOffset` by its own log strings: HDMI output, not the sensor readout.

### id 52 - DIAGNOSTIC: move the 1080p sensor window up by 300 rows

- **Status:** Diagnostic  -  **Class:** A  -  **Sites:** 1
- **Addresses (mem):** `0x2976FE`
- **Verdict:** Camera (2026-12-25): no effect alone; with id 53 the 1080p window moved by 97 lines as predicted. Not a 1:1 patch and not for normal use. Keep USB unplugged while it is installed. See `docs/SENSOR-COPY-TEST.md`.

### id 53 - DIAGNOSTIC: live view and video read the sensor settings from the firmware file

- **Status:** Diagnostic  -  **Class:** B  -  **Sites:** 2
- **Addresses (mem):** `0x1259F8`, `0x125C50`
- **Verdict:** Camera (2026-12-25): works. With id 52 the 1080p window moved by 97 lines as predicted. This is the method for later sensor changes. Keep USB unplugged while it is installed. See `docs/SENSOR-COPY-TEST.md`.

### id 54 - 1:1 stage 1: 1080p reads every sensor row

- **Status:** Experimental  -  **Class:** A  -  **Sites:** 2
- **Addresses (mem):** `0x2976F5`, `0x2976FE`
- **Verdict:** Camera (2026-12-25): works at 24 and 30 fps. Every row is read; the picture is stretched about 3 times in height. Needs id 53; never combine with id 52. Not a usable video mode. Keep USB unplugged while it is installed. See `docs/ONE-TO-ONE-TEST.md`.

### id 55 - 1:1 stage 2a: 1080p sensor column mode 3 -> 2

- **Status:** Rejected  -  **Class:** A  -  **Sites:** 1
- **Addresses (mem):** `0x297707`
- **Verdict:** Camera (2026-12-25): not the column setting. The picture stays stretched and about 11 black rows appear at the top. Do not use further. Needs ids 53 and 54. Keep USB unplugged while it is installed. See `docs/ONE-TO-ONE-TEST.md`.

### id 56 - 1:1 stage 2a-2: 1080p sensor register 0x1F bit 0 set

- **Status:** Experimental  -  **Class:** A  -  **Sites:** 1
- **Addresses (mem):** `0x29770A`
- **Verdict:** Camera (2026-12-25): this is the column setting. Columns are 1:1, but only half the rows arrive and the colours are wrong; 30 fps fails and froze the camera. Not usable alone: needs a longer row time. Needs ids 53 and 54, without 55. Keep USB unplugged while it is installed. See `docs/ONE-TO-ONE-TEST.md`.

### ids 57 and 58 - 1:1 stage 2c: 24 fps timing for full-width rows

- **Status:** Experimental  -  **Class:** A (57), B (58)  -  **Sites:** 11 and 3
- **Addresses (mem):** 57: in the settings block at `0x296C00`; 58: `0x124B36`, `0x12620C`, `0x1260C6`
- **Verdict:** Camera (2026-12-25): **1:1 video works at 1080p 24 fps**, full picture and natural colours. Need ids 53, 54 and 56, and each other. 1080p 24 fps only: other rates and the small movie size can freeze the camera. Keep USB unplugged while installed. See `docs/ONE-TO-ONE-TEST.md`.

### ids 59 and 60 - 1:1 stage 2d: exposure fix and safe menu choices

- **Status:** Experimental  -  **Class:** A (59), B (60)  -  **Sites:** 3 and 4
- **Addresses (mem):** 59: settings block +0x9FB0, entries 3-5; 60: `0x39B142`, `0x39B284`, `0x429954`, `0x429A96`
- **Verdict:** Camera (2026-12-25, with id 61): exposure steady in the calm parts of one clip; the menu change (60) is not yet confirmed. Use with ids 53, 54, 56, 57, 58. Choose 1080p again after flashing or a menu reset. See `docs/ONE-TO-ONE-TEST.md`.

### id 61 - 1:1 stage 2e: autofocus start time (partial fix)

- **Status:** Experimental  -  **Class:** A  -  **Sites:** 1
- **Addresses (mem):** `0x31E3C8` (table `0x31D51C`, rate 3)
- **Verdict:** Camera (2026-12-25): autofocus found and held focus in one clip, and the user reports it is good now; the share of this patch is unknown. Partial: the end time stays about 7.7 ms early. Use only with ids 53, 54 and 56 to 60. See `docs/ONE-TO-ONE-TEST.md`.

> Full mechanism notes: `tools/d3200-0104-patches.json`. The 1:1 lessons and the firmware
> knowledge base: `docs/FIRMWARE-MAP.md`.

# Testing & Verification

How to build, audit, flash, and confirm a firmware image. Nothing is "confirmed"
without evidence.

---

## 1. Build

```
node tools/patch-firmware.js <stock.bin> <out.bin> --select <ids>
```

The patcher enforces, in order:
1. input MD5 must be the official `4aa15d2a092a0ae8a84672394a553fc2`
2. the original bytes at every patch site must match before any write
3. no blocked (Class C/D) patch may be selected
4. block CRCs recomputed
5. byte-diff audit — unexpected changed bytes must be 0

---

## 2. Independent audit (run on EVERY build)

Do not trust the patcher's own "VERIFICATION PASSED". Verify with a separate script that
does its own XOR, its own CRC, its own block parse. All must pass:

| # | Check | Must be |
|---|---|---|
| 1 | size == stock | 13,893,762 |
| 2 | boot + header bytes changed | **0** |
| 3 | block0 (boot-code) bytes changed | **0** |
| 4 | block0 CRC valid and equal to stock's | yes |
| 5 | block1 CRC valid | yes |
| 6 | **inverse round-trip** (undo all patches, redo CRCs) | MD5 == `4aa15d2a092a0ae8a84672394a553fc2` |
| 7 | every patch site has its `patch` bytes | all applied |
| 8 | unexpected changed bytes | **0** |
| 9 | Class B: opcode + register nibble preserved at every instruction site | yes |
| 10 | no changed byte is a branch opcode or its target | yes |

> **Correction 2026-12-26:** `tools/verify-image.py` does **not** run checks 9 and 10, and skips builds it does not list. A pass from it does not show that a build is values-only. Checks 9 and 10 must be done separately for each build.

**Check 6 is the strongest test** — if stripping the patches does not reproduce Nikon's file
bit-for-bit, the build is wrong. Stop.

**Checks 9–10 enforce the absolute rule** (no control flow). An `LDI:20`/`LDI:32` immediate
change is safe because the opcode byte and register nibble are identical before and after.

---

## 3. Flash

### Before
- [ ] **Battery ≥ 95%** (charge first)
- [ ] Card formatted **in the camera** (FAT32)
- [ ] File copied to **card root** as exactly `D3200_0104.bin`
- [ ] Re-read the file off the card and confirm the MD5 matches the build
- [ ] Stock image is stored somewhere safe for recovery

### During
- [ ] **Unplug USB first** (Update button is hidden while USB is connected)
- [ ] Menu → Setup → Firmware version → Update
- [ ] Do not touch camera, card, or power until "Update completed"

> **Correction 2026-12-26:** "Update button is hidden while USB is connected" is not proven (no record found). Keep unplugging USB.

### After (in order)
- [ ] Camera boots normally
- [ ] Record a short clip; `ffprobe` the frame size and bitrate
- [ ] Take a NEF; check lossless if that patch is in
- [ ] Live View survives past 15 min if the 3-hour patch is in

---

## 4. Recovery

No value patch on this camera has left it unrecoverable so far. Recovery still depends on the main program reaching the
Firmware version > Update menu; for a main program that cannot, there is **no proven** recovery (BRICK-SAFETY.md). Block0
is never touched. To go back: power off, copy stock `D3200_0104.bin` to the card root, update again.

---

## 5. Test log

Record every camera test here with evidence. "Boots" is not "works".

### 2026-12-22 — 64 Mbps + 3-hour LV + NEF lossless
- Build: video64-liveview (ids 7, 8) then + lossless (id 9)
- **64 Mbps**: measured 61–63 Mbps on 1080p clips ✓
- **3-hour LV**: camera runs, no auto-off ✓
- **NEF lossless**: 4078/4096 distinct code values vs stock's 769; values 114/116/118 all present ✓

> **Correction 2026-12-26:** no duration was recorded for this test.

### 2026-12-23 — aspect crops and 1:1 probe
- Build: SWITCH-probe (ids 8, 9, 19, 20, 24, 25), MD5 `d7fcb909…`
- Four clips recorded top-to-bottom:
  `1920×1080 (63.4M)`, `1920×1080 (61.7M)`, `1280×720 (64.6M)`, `640×424 (30.3M)`
- **Result: custom rasters NOT achieved.** Menu labels changed but recorded size stayed
  stock (1080p / 720p / 640×424). Crop config changes ROI only, not the encoded raster.
- 1:1 sharpness could not be judged (clips too dark / different scenes).

### 2026-12-23 — absolute-rule build
- Build: ABSOLUTE-LV64-TRUE1on1 (ids 8, 22, 24), MD5 `929fe6a0…`
- Audit: 265 changed bytes, all data/immediates, **0 opcode/register/branch bytes** ✓
- Inverse round-trip == stock ✓, boot untouched ✓, CRCs valid ✓
- **Pending camera test.** *(superseded — never flashed; replaced by LV64-BITRATE64,
  which dropped the unproven id 22. See the 2026-12-23 (evening) entry below.)*

### 2026-12-23 — id 32 NEF test (result does not show lossless)
- File: `DSC_1505.NEF`, 20,943,499 bytes, raw dimensions 6080×4012, 769 distinct 12-bit code values (range 0–4095), MD5 `f9f17a4b879603de58907d12e496f77c`.
- Comparison: `DSC_1501.NEF` (no lossless patch) also has 769 values; known lossless `DSC_1480.NEF` has 4078. This result is consistent with lossy compression and does not confirm id 32.
- SD-card update file MD5 is `21d5880ce51549c62f7fa221a303c0a1` (ids 8,22,24,29,32). This confirms the card file only; installed camera firmware at exposure time was not independently verified.
- Conclusion: do not claim id 32 works. Its compare edit changes branch selection and is out of bounds under the hard no-control-flow rule.

### 2026-12-23 — improved bitrate: isolated id 24 build + full audit
- Builds:
  - `firmware/D3200_0104_mod-BITRATE64.bin` — ids **[24]**, MD5 `c253d623573736ff454a3d963610f4b8`
  - `firmware/D3200_0104_mod-LV64-BITRATE64.bin` — ids **[8, 24]**, MD5 `36b71f5b3efb2414a8b3de8784e211d5`
- Source stock: `4aa15d2a092a0ae8a84672394a553fc2` (official D3200 1.04).
- **Independent audit (`tools/verify-image.py`, own XOR/CRC/block parse) — ALL CHECKS PASSED:**

  | Check | BITRATE64 | LV64-BITRATE64 |
  |---|---|---|
  | size == stock (13,893,762) | OK | OK |
  | container header + block table == stock | OK | OK |
  | block0 (boot) CRC | `CF15` = stock's | `CF15` = stock's |
  | block1 CRC recomputed | `77CC` valid | `55BA` valid |
  | changed bytes vs stock | 259 | 261 |
  | unexpected changed bytes | **0** | **0** |
  | inverse-patch round-trip MD5 | `4aa15d2a…` == stock | `4aa15d2a…` == stock |
  | opcode bytes changed at instruction sites | **0 / 72** | **0 / 73** |

- **Absolute rule (Class B) check:** all 72 id-24 sites are `LDI:32` immediates in the
  bitrate setup function at mem `0x63940` — 36× `0x9F89` (`#imm,R9`, HQ) and 36× `0x9F88`
  (`#imm,R8`, NQ). Opcode and register nibbles are byte-identical to stock. No branch,
  compare, boot or table-pointer byte is touched. Id 8's site (mem `0x27A352`) is a Class A
  16-bit table entry in the LiveView timeout table (`01 2C / 02 58 / 03 84 / 04 B0` =
  300/600/900/1200 s), patched 900 → 10800.
- **Coverage:** all 36 mode/quality leaves of the function load their HQ/NQ pair from the
  patched immediates (4 switch jump tables: `0xCFC04`, `0xCFC14`, `0xCFC30`, `0xCFC4C`,
  `0xCFC68`); the epilogue at `0x63CE0` stores them. Nothing else supplies the encoder
  target in that function.
- **Still open (not patched):** 640×424 recorded **30.3 Mbps** on the earlier id-24 build,
  not 64 — the target was raised (stock 3M/2M) but the encoder did not reach 64M in that
  mode. No second proven bitrate constant for VGA was found. A separate `LDI:32` ladder at
  mem `0xAC75E` (`25M/17.5M/12.5M` vs `20M/~14M/10M`) is unaccounted for; consumer
  unidentified. **Do not patch it** until a causal link to the encoder target is traced.
- **Camera test still required** for these two builds (nothing has been flashed).

### 2026-12-23 (evening) — LV64-BITRATE64 flashed; bitrate CONFIRMED on camera
- Flashed `D3200_0104_mod-LV64-BITRATE64.bin` (ids 8 + 24) from SD card.
  Card previously held `D3200_0104.bin` MD5 `21d5880ce51549c62f7fa221a303c0a1`
  (ids 8,22,24,29,32 — contains blocked id 32). Preserved to
  `Temp/opencode/card-backups/D3200_0104.21d5880ce515.bin` before overwriting.
- **Video bitrate — camera-confirmed at the 64 Mbps target** (video stream only,
  `-select_streams v:0`):

  | clip | raster | fps | video bitrate | stock value |
  |---|---|---|---|---|
  | `DSC_1508.MOV` | 1920×1080 | 29.97 | **62,766,021 bps (62.77 M)** | 24 M |
  | `DSC_1507.MOV` | 1280×720 | 59.94 | **64,451,724 bps (64.45 M)** | 12 M |

  Container rates 64.41 M and 66.22 M (video + PCM audio), consistent.
  `DSC_1508` size/duration = 162,000,544 B ÷ 20.120 s = 64.4 Mbps, matching.
  Both are ~5× the stock targets → **id 24 is active on the camera.**
- **NEF control — lossy, as predicted for this patch set** (ids 8+24 has no lossless
  patch): `DSC_1506.NEF` = **769 distinct 12-bit values**, 6080×4012, range 0–4095.
  Identical to controls `DSC_1505.NEF` and `DSC_1501.NEF` (both 769). Known lossless
  reference is ~4078. Measurement chain validated.
- **640×424 — not required (user decision 2026-12-23).** The 30.3 Mbps figure is from the
  older SWITCH-probe build and is not being chased further. The modes that matter
  (1080p, 720p) are confirmed at the 64 Mbps target.

### 2026-12-23 to 2026-12-25 — entries added afterwards
Compiled on 2026-12-25 from the patch database notes, `NEF-LOSSLESS.md` and git history, not
logged at test time. "Not recorded" means that no source names a file.

**NEF lossless**

| id | file | result |
|---|---|---|
| 33 | `DSC_1509.NEF` | 666 distinct values — lossy |
| 34 | `DSC_1512`, `DSC_1513` | 769 distinct values — lossy |
| 35 | `DSC_1514` | 769 distinct values — lossy |
| 36, 37, 38 | not recorded | replaced after emulator findings |
| 39 | `DSC_1516`, `DSC_1517` | corrupt raw data; thumbnails fine |
| **40** | `DSC_1518`, `DSC_1521`, `DSC_1522` | **lossless**: 3360, 4004 and 4096 distinct values |

**1:1 video** (every build also has ids 8, 24, 40)

| build | 1:1 ids | build MD5 | file | FOV | side effects |
|---|---|---|---|---|---|
| ONEONONE | 41 | `bd7945eb` | `DSC_1523.MOV` | unchanged | playback broke |
| ONEONONE2 | 42 | `f0fd3abf` | not recorded | unchanged | playback broken |
| PROBE43 | 43 | `b0be163a` | `DSC_1525.MOV` | unchanged | playback broken |
| ONEONONE3 | 44 | `1972a70a` | `DSC_1526.MOV` | unchanged | playback broken |
| ONEONONE4 | 45, 46 | `7d5e62cb` | not recorded | unchanged | display broke |
| ONEONONE5 | 47 | `03cc027c` | `DSC_1533`, `DSC_1534` | unchanged | none recorded |
| ONEONONE6 | 48 | `ba203ef3` | `DSC_1536.MOV` | unchanged | none recorded |
| ONEONONE7 | 49 | `d9777d13` | `DSC_1537` | unchanged | none recorded |
| ONEONONE8 | 45, 50 | `0179de1a` | not recorded | unchanged | none recorded |
| ONEONONE9 | 45, 50, 51 | `dae80b8f` | not recorded | unchanged | none recorded |

> **Correction 2026-12-26:** "playback broke" in this table is **not proven** to come from these ids. The builds recorded 64 Mbps, which did not play on any build tried without the playback patches (`KNOWLEDGE-MAP.md` section 14).

Separate from these: the camera's own player exits after ~2 s on 64 Mbps clips (id 24).

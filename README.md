# Nikon D3200 firmware project (firmware 1.04)

> **Public repository note:** Nikon firmware binaries, extracted/archived firmware, executables, recovery images, `evidence/` dumps and decompiled Ghidra C are intentionally not included here. This repository contains documentation, the patch database, build/verification tools and USB tooling. To build, supply your own legally obtained D3200 firmware 1.04 update file.

Firmware patches for the Nikon D3200. This file is the entry point. Last updated 2026-12-29.

## Now (2026-12-29)

| | |
|---|---|
| On the camera | Last flashed/tested: `SPSCP2-MB34-SKIPGUARD3` (MD5 `c446073b9e9ab71cfdec92142b5c7fda`) for tiny-frame testing; camera also ran `SPSCP2-MB34-QPR5G` probe. |
| On the new 256 GB card | Root firmware **`SPSCP2-MB34-NOSKIPALL`** (MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`), copied but not yet flashed. Card: full 255.8 GB FAT32, MBR type `0x0C`, start LBA 2048, 32 KiB clusters, label `NIKON`. Playback controls in `DCIM/107D3200/`: `DSC_1699.MOV` (1984x1080 124.9 Mbps), `DSC_1700.MOV` (stock 1920x1080 20.8 Mbps), `DSC_1701.MOV` (1984x1080 79 Mbps). |
| Old 32 GB card | Safe recovery/recording fallback; root B100F16 (`c77ae019d75203e5038109492b0e5d7e`) at last check. Keep it ready. |
| Every new build | Must include patch 100; build only with `tools/patch-firmware.js`; run `python tools/preflash.py <file>` until it says OK; never flash official/older/foreign files; never leave `R830????.BIN`/`L830????.BIN` on a card. |
| Current main blockers | (1) tiny 65-byte frames with slice QP 51 even when the skip branch is unreachable; (2) real encoder quantizer / encoder-core control (`s06-s08`/hardware still opaque); (3) camera auto-stops silently at >~85-90 Mbps; (4) in-camera playback rejects 1984x1080 clips before decode; (5) full 256 GB FAT32 slow boot (two full FAT scans). |

## Current findings (2026-12-29)

| Topic | State | Details |
|---|---|---|
| Tiny 65-byte frames | **SOLVED CAUSE: encoder core, not software** [camera] | `NOSKIPALL` + QPR5X ring: total 407, normal 407, skip 0, last 16 all `C7B90=0`, descriptor QP 1, no QP51. Clips `108D3200/DSC_1696/1697` still had 4/33 and 154/403 tiny frames, now with **slice QP 1** (not 51). With guard unreachable, C7B90=0, both QP51 writers forced to QP1, and descriptor QP=1, tiny frames persist -> s11 skip/QP/descriptor path exonerated; tiny 65/66-byte slices are produced by the encoder core/hardware (or undumped codec path) under rate pressure. QP51 was only a sentinel header when skip flag was set. See [docs/TINY-FRAME-2026-12-29.md](docs/TINY-FRAME-2026-12-29.md). |
| Full 256 GB FAT32 slow boot | **Cause proven** [code]/[emulator] | Loader `0x8008A66E` scans all FAT1 (~29.8 MiB, 15,248 four-sector reads) and main firmware `0x25E8D6` scans it again (~29.8 MiB, ~1,906 reads) on every mount: ~60 MB and ~15.6M entries, ~8x a 32 GB card. FSInfo/FAT[1]/DCIM cleanup does not help. Loader max cluster = 32 KiB (`0x8008B2EE`); loader cannot be patched via normal update (`0xE0000-0xFFFFF` is filler and not programmed) and L830 is forbidden. Main-only FSInfo fast path (cave `0xAA6400`, site `0x268460`) is emulator-proven but loader scan remains. Options: 32 GB (fast) / 64-128 GB compromise / accept slow boot. See [docs/CARD-FAT32-BOOT.md](docs/CARD-FAT32-BOOT.md). |
| In-camera playback of 1984x1080 | **Rejected pre-decoder** [code]/[camera] | Thumbnail is an embedded JPEG; playback core `0x6F4CE` calls whitelist `0x6FAB8` (`0x6FB5C-0x6FBC2`) accepting only 1920x1080, 1280x720, 640x424, 320x216. 1984x1080 `tkhd` returns `0xFF` silently before codec init. Secondary: 3 MiB GOP reader limit (`0x300000`, 4/6 GOPs of the 124.9 Mbps clip exceed it -> exit 4), missing FR display/9-picture pool geometry, under-declared High@4.1 SPS (8432 MBs / 124.9 Mbps). Draft 20-site playback patch id 107 not yet tested. See [docs/PLAYBACK-1984-BLOCKER.md](docs/PLAYBACK-1984-BLOCKER.md). |
| Bitrate / finalization | **>64 Mbps cap was overflow** [camera] | B80F16 (id 182) finalized 80.85 Mbps for 8.38 s (28.9% tiny); B120F16 (id 183) finalized 124.9 Mbps for 1.376 s on the exFAT card (0 tiny); B100F16 old card finalized 62.9 Mbps for 55.56 s (39% tiny, later overexposure anomaly at frame 1150). Clips >~85-90 Mbps auto-stop silently after ~1-1.4 s, unfinalized, at 64 KiB file-size granularity; camera-side writer ceiling suspected [inference]. PC card write 43.9 MB/s. |
| Encoder campaign | **Ongoing** | Tiny-frame probes, QPR probes, skip/QP probes, encoder-core/quantizer and writer agents active. See [docs/ENCODER-CAMPAIGN-2026-12-28.md](docs/ENCODER-CAMPAIGN-2026-12-28.md) and [docs/ENGINEERING-TEAM.md](docs/ENGINEERING-TEAM.md). |
| Geometry | **Solved** | 1984x1080 (124 MB wide) with BF1A-UV + patches 147 (SPS 124), 121 (MB builder), 122 (coded-width state). Full frames decode cleanly; stock 1920 playback path differs (see playback blocker). |

## Earlier history (2026-12-26..28)

| | |
|---|---|
| Daily 1:1 build | `PLAY6B` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`): 1:1 1080p 24, 64 Mbps, in-camera playback in 1080p/720p, lossless NEF, 3-hour live view, recovery hook. |
| Recovery | **proven on the camera**: a card with `R8300000.BIN` in the root may start at once, with no button ([how](#recovery)). |
| 2026-12-28 | Geometry (UV-MB34), STATES1/FULLDBG snapshots, QPR probes, bitrate overflow tests (B80/B100/B120) and card recovery/loader analysis done. Historical details in [docs/ENCODER-CAMPAIGN-2026-12-28.md](docs/ENCODER-CAMPAIGN-2026-12-28.md). |

## What is not in git

Photos, videos and camera memory dumps (`evidence/`), firmware images and recovery files (`firmware/`), disassembly (`local/`), decoded images and decompiled Ghidra (`ghidra/`). They exist only on the owner's PC.

### Firmware folders

| Folder | Meaning |
|---|---|
| `firmware/working/` | camera-tested working builds only (`PLAY6B`, `MAIN24_HOOK`, `CENTRED`, `FPS30B`, `GOP720`, `ALLWORKING`, `HOOK`) |
| `firmware/experimental/` | built and file-checked, not proven working on camera (includes current probes/builds through `NOSKIPALL`, `QPR5G`, `SKIPGUARD2/3`, `B80F16`, `B100F16`, `B120F16`, `FULLDBG1`, `STATES1`) |
| `firmware/failed/` | camera-tested failures/unsafe (do not flash): `E1984`, `BF1A2-rec`, `MAIN24_80`, `FASTNARROW`, `USBPLAY`, `USBPLAY2` |
| `firmware/recovery/`, `firmware/extracted/`, `firmware/_archive/` | recovery main-program images, stock source, old archived builds |

Rule: a new build goes to `firmware/experimental/`; move to `firmware/working/` only after camera confirmation; camera-tested failures go to `firmware/failed/`. File copied to the card is still `D:\D3200_0104.bin`.

## Keeping the recovery hook (primary safety rule)

1. Build only with `tools/patch-firmware.js`; it refuses a file without patch 100 or with changes in protected areas.
2. Run `python tools/preflash.py <file>` before every card copy.
3. **Never flash an official or older file from the card.** It removes the hook and the camera would still start, so nothing warns you. For "stock", flash the `HOOK` build (stock plus the hook).
4. Never change patch 100 itself, the word at `0xDFFFC`, `0x40000`-`0x40DFF` or `0xE0000` and up. Never put an `L830????.BIN` on a card.
5. Keep `firmware/recovery/` backed up somewhere else than this PC.
6. A new build changes one thing at a time.

Why the hook survives a bad main program: it runs before any main firmware code, and a flash cut off part way leaves the start address blank, which also keeps the loader in charge (from code). Limits: a fault inside the hook, the start address or the loader itself, or a hardware fault, is not covered.

## Recovery

Recovery image: a decoded main program of exactly 13,107,200 bytes, kept in `firmware/recovery/` (not in git). Builds create `firmware/recovery/<build>-main-program.bin`; latest tested recovery names include `PLAY6B-main-program.bin`, `B80F16-main-program.bin`, `NOSKIPALL-main-program.bin`.

1. Copy it to the card root as `R8300000.BIN`. Full battery, USB unplugged.
2. Put the card in. The loader may start by itself (seen on this camera, camera switched off); holding movie record at switch-on is the designed way. Screen stays dark.
3. Groups of 3 blinks = main write (long). A slow blink (about 2 s on, 2 s off) = success; a fast one = failure.
4. Battery out, card out, battery in, switch on. Delete the file from the card.

Limits: it covers a bad main program only while the hook still runs. A fault in the hook, the word at `0xDFFFC` or the resident loader is not covered. **Never put an `L830????.BIN` on a card.** **An `R830` file on a card can rewrite the firmware just by the card being inserted.** Put it on a card only to restore, and delete it straight after. Why no button is needed is not known. Sources: [RECOVERY-HOOK-PLAN](docs/RECOVERY-HOOK-PLAN.md), [RECOVERY-HOOK-DESIGN](docs/RECOVERY-HOOK-DESIGN.md), [RESIDENT-CODE](docs/RESIDENT-CODE.md), [LOADER-FULL-TRACE](docs/LOADER-FULL-TRACE.md).

## Closed or parked

| Topic | Result | Where |
|---|---|---|
| 80 Mbps (`MAIN24_80`) | records about 14 Mbps; cause not proven; superseded by B80F16/B100F16/B120F16 overflow work | [BITRATE-80-CHECK](docs/BITRATE-80-CHECK.md), [ENCODER-CAMPAIGN](docs/ENCODER-CAMPAIGN-2026-12-28.md) |
| In-camera 1:1 on/off switch | parked | [CROP-SWITCH-STUDY](docs/CROP-SWITCH-STUDY.md) |
| 1080p in-camera playback (stock 1920) | **fixed** (patches 101, 102); 1984x1080 patched clips blocked by whitelist/GOP limits (see 2026-12-29 doc) | [PLAYBACK-FIX-DESIGN](docs/PLAYBACK-FIX-DESIGN.md), [PLAYBACK-1984-BLOCKER](docs/PLAYBACK-1984-BLOCKER.md) |
| Encoder program | not decoded | [ENCODER-PROGRAM](docs/ENCODER-PROGRAM.md) |
| Unproven claims in older docs | audited | [INFERENCE-AUDIT](docs/INFERENCE-AUDIT.md) |

USB: only `tools/usb-read/UsbRead.cs` / `UsbRead.exe`, only on stock firmware. Read-only memory reads via the PTP helper (`0xFC01`/`0xFE34`/`0xFC02`) are owner-approved per run and dumps stay in `evidence/usb/` (not in git). Third-party emulator tools: clone `https://github.com/simeonpilgrim/nikon-firmware-tools` into `tools/nikon-firmware-tools/` if you want to run the Java emulator harnesses.

## State (as of 2026-12-26, historical)

| Feature | State | Proof |
|---|---|---|
| Lossless NEF (id 40) | works | camera |
| 64 Mbps video (id 24) | works; in-camera playback only at 720p60 with patch 96 | camera |
| 3-hour live view (id 8) | works; timed duration not proven | camera |
| True 1:1 1080p 24, centred, auto exposure | **works**, build `CENTRED` | camera |
| 1:1 at 30 fps | works, build `FPS30B`, 1984x924 | camera |
| Rolling shutter at 1:1 | open: a faster sensor row froze the camera | camera |
| In-camera playback of 64 Mbps clips | works at 720p60 (patch 96); not at 1080p (stock path) | camera |
| 1:1 photo (NEF) and a 2-3 minute clip with `CENTRED` | not checked | |

> **Correction 2026-12-26:** the 3-hour live view duration is **not proven** (no timed run is recorded). The playback row was seen on `GOP720`; the `MAIN` files were not run.

### Builds that matter (historical working builds)

| Build | Patch ids | MD5 |
|---|---|---|
| `CENTRED` (the 1:1 build) | 8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93 | `eb64de3216c00de6e26939f3cae4311a` |
| **`MAIN24`** (`CENTRED` + 96) | 8, 24, 40, 53, 54, 56-61, 68, 70, 90, 93, 96 | `168497fcd156dfaf1a4836a6c2436c80` |
| `MAIN24_80` (failed, do not use) | 8, 40, 53, 54, 56-61, 68, 70, 90, 93, 96, 99 | `4de08b0327953c9b48de6c93fa91439b` |
| **`MAIN30`** (`FPS30B` + 96) | 8, 24, 40, 53, 56-59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 96, 97 | `ecf2b4eeb7b813f8924df2e0df3fa672` |
| `ALLWORKING` (safe fallback) | 8, 24, 40 | `61155f74985684c2e5d5e464c507ecde` |
| `FPS30B` (1:1 30 fps, 1984x924) | 8, 24, 40, 53, 56-59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 97 | `dfbf3e7334b957527fc146f7ecfb12b5` |
| `GOP720` (64 Mbps playback at 720p60, no 1:1) | 8, 24, 40, 96 | `45a841d70c0ffb68f68de8e1c52a8264` |
| Stock 1.04 | - | `4aa15d2a092a0ae8a84672394a553fc2` |

Current experimental builds (2026-12-29): `B80F16` `8c36682f…`, `B100F16` `c77ae019…`, `B120F16` `c54d589d…`, `QPR4G` `16beccd4…`, `QPR5G` `b14c8f96…`, `SKIPGUARD3` `c446073b…`, **`NOSKIPALL` `5c6aface5ef70b8cdf28258d9f9e2a29`** (exact patch IDs/results in `docs/` and `tools/d3200-0104-patches.json`).

### 30 fps

`FPS30B` records 1:1 1080p 30 (303 frames in the test clip). The picture is 1984x924 stored as 1920x1080: set the height to 894 in editing. The earlier 33-frame stop was patch 77 also giving the recorder a 25 fps clock; patch 97 fixes it. Only about 10 s of 1080p30 is proven; longer recording is **not proven**.

### Playback

- **720p60 at 64 Mbps plays on the camera, with sound** (patch 96: 15 frames per group instead of 30).
- Cause of older failures: one group of frames was 4 MB, the camera's playback buffer is 3 MB. Patches 94/95 (bigger buffers) broke playback and are rejected.
- 1984x1080 playback (2026-12-29): stock whitelist rejects 1984x1080 before decode; 3 MiB GOP limit and display/pool geometry also apply. See [docs/PLAYBACK-1984-BLOCKER.md](docs/PLAYBACK-1984-BLOCKER.md).

## Rules

1. **Values only:** instruction immediates and ROM data. No opcodes, registers, branches, boot block or header ([docs/BRICK-SAFETY.md](docs/BRICK-SAFETY.md)). One user-approved exception (three playback limits, ids 94/95, both now rejected). The user is open to loosening the rule when needed: each case is named and explained first, and recovery from a bad build must be checked before any code is added. **Checked 2026-12-26: recovery is not proven for a fault before the Update menu.**
2. **USB memory read (owner decision 2026-12-28):** allowed on any build, but only with `tools/usb-read/UsbRead.exe` (exactly `0xFC01`/`0xFE34`/`0xFC02`) or the read-only PTP helper on explicit per-run approval. Never send or allow flash/settings-writing commands (`0xFC32`, `0x2072E0`, `0x20736A`, `0xFDB1`/`0xFEB1`, settings writes at `0xD40000`/`0xD60000`). Dumps go to `evidence/usb/` (not in git). Unless reading, USB stays unplugged.
3. Ask before replacing the firmware file on the card or deleting anything.
4. `evidence/` holds private photos, videos and camera memory dumps. It is not in git and must stay out.
5. "Camera" as proof means it was seen on the camera.
6. Evidence tags: `[code]`, `[emulator]`, `[camera]`, `[doc claim]`, `[inference]`, `[guess]`, `[unknown]`; never promote inference/emulator to camera fact. New experimental code/control-flow patches are labelled Experimental and need owner acceptance before flashing.

## Build, check, flash

```bash
node tools/patch-firmware.js firmware/extracted/D3200Update/D3200_0104.bin firmware/experimental/D3200_0104_mod-NAME.bin --select 8,24,40
python tools/verify-image.py
python tools/preflash.py firmware/experimental/D3200_0104_mod-NAME.bin
```

- Every build needs: 0 unexpected bytes, both block CRCs valid, inverse round-trip equal to the stock MD5. Add new builds to the list in `tools/verify-image.py` (`VERIFY_ONLY=NAME` supported).
- Patch list: `tools/d3200-0104-patches.json` is the single source of truth (currently includes ids 1-903 for the 2026-12-29 builds); older summary in [docs/PATCHES.md](docs/PATCHES.md) (ids 1-61 hand-maintained, needs regeneration).
- Emulator harnesses: `tools/fr-harness/` (jar in `tools/nikon-firmware-tools/Java/Emulator/batch_build`). Decoded stock image and full disassembly are in `%LOCALAPPDATA%\Temp\opencode\`; a temp cleanup can delete them.
- The emulator runs the camera's set-up code. It cannot run the sensor, the decoder or the encoder.
- Flash: copy to the card root as `D3200_0104.bin`, check the MD5 on the card, then Setup menu, Firmware version, Update. Confirm the update completes. After a freeze: battery out, reinsert, flash `ALLWORKING`/recovery build.
- Clip and photo measuring: `tools/measure.py` (with `tools/mini.py`).
- USB memory reader (read-only, three commands): `tools/usb-read/UsbRead.cs`; build line in its header. Read-only FR/work-memory ring reads use the PTP helper in `tools/usb-ptp/`.

> **Correction 2026-12-26 (still applies):** battery out and reflashing worked for the freezes seen. It is **not proven** for a fault that stops the camera before the Update menu. "Read-only": the reader writes no memory on request, but `0xFC01` reloads the settings block and `0xFC02` sets a bit at `0x9D26459A`; whether that bit is saved to flash is unknown.

## Documents

**Maintained and checked against camera tests**

| File | What it is |
|---|---|
| [docs/KNOWLEDGE-MAP.md](docs/KNOWLEDGE-MAP.md) | working log: findings, tests, corrections (newest at the end; older entries are superseded) |
| [docs/ENCODER-CAMPAIGN-2026-12-28.md](docs/ENCODER-CAMPAIGN-2026-12-28.md) | encoder/card campaign log incl. 2026-12-29 update (bitrate overflow, tiny frames, playback, card boot) |
| [docs/TINY-FRAME-2026-12-29.md](docs/TINY-FRAME-2026-12-29.md) | tiny 65-byte slice investigation, QPR probes, NOSKIPALL build |
| [docs/CARD-FAT32-BOOT.md](docs/CARD-FAT32-BOOT.md) | full 256 GB FAT32 slow-boot cause, FAT scans, loader limits, FSInfo bypass designs |
| [docs/CAMERA-TEST-PLAN-2026-12-29.md](docs/CAMERA-TEST-PLAN-2026-12-29.md) | staged camera test sessions, build/clip manifest, commands, decision tree |
| [docs/WRITER-AUTOSTOP-2026-12-29.md](docs/WRITER-AUTOSTOP-2026-12-29.md) | writer buffer pool (8 x 0x1A0000), slow-media/fatal state-4 no-moov close, 64 KiB granularity, ring reset, candidate mitigations |
| [docs/QUANTIZER-2026-12-29.md](docs/QUANTIZER-2026-12-29.md) | real quantizer search: job field map (QP only slice-header), ruled-out paths, second-core window, QTBLX2/COREVIS next experiments |
| [docs/PLAYBACK-1984-BLOCKER.md](docs/PLAYBACK-1984-BLOCKER.md) | in-camera playback rejection of 1984x1080 clips, whitelist/GOP/SPS, test matrix |
| [docs/ENGINEERING-TEAM.md](docs/ENGINEERING-TEAM.md) | team roles, workstreams, evidence rules, handoff checklist |
| [docs/FIRMWARE-ARCHIVE-MAP-2026-12-29.md](docs/FIRMWARE-ARCHIVE-MAP-2026-12-29.md) | canonical firmware image/container/section coverage map, stale-claim corrections, per-workstream address/symbol index |
| [docs/ONE-TO-ONE-TEST.md](docs/ONE-TO-ONE-TEST.md) | every 1:1 stage and its camera result |
| [docs/PATCHES.md](docs/PATCHES.md), [docs/TESTING.md](docs/TESTING.md) | older patch verdict summary (ids 1-61) and test log |
| [docs/BRICK-SAFETY.md](docs/BRICK-SAFETY.md) | the safety rule and exceptions |
| [docs/RECORDING-FLOW.md](docs/RECORDING-FLOW.md) | the path from sensor to movie file |
| [docs/FIRMWARE-MAP.md](docs/FIRMWARE-MAP.md) | video pipeline addresses |
| [docs/MAP.html](docs/MAP.html) | one-page picture of the system (state before the playback work) |
| [docs/SENSOR-COPY-TEST.md](docs/SENSOR-COPY-TEST.md), [docs/WIDER-VIDEO.md](docs/WIDER-VIDEO.md), [docs/NEF-LOSSLESS.md](docs/NEF-LOSSLESS.md), [docs/VIDEO-PIPELINE.md](docs/VIDEO-PIPELINE.md), [docs/UI-MENU.md](docs/UI-MENU.md), [docs/KERNEL-MAP.md](docs/KERNEL-MAP.md), [docs/PLAN.md](docs/PLAN.md) | topic studies |

**Written by a second assistant (OpenCode); spot-checked**

Treat as leads, not facts. Errors found so far are listed in KNOWLEDGE-MAP and the campaign updates.

`FIRMWARE-FULL-MAP`, `SYMBOL-TABLE`, `SYMBOL-TRANSFER-101-TO-104`, `D5100-SYMBOL-TRANSFER.tsv` (names matched on 16 bytes only), `AE-AWB-ALGORITHM`, `AE-AWB-MAP`, `AF-LENS-MAP`, `INPUT-CONTROLS-MAP`, `ISP-EEPROM-MAP`, `MENU-SETTINGS-MAP`, `POWER-MANAGEMENT-MAP`, `USB-FILESYSTEM-MAP`, `PLAYBACK-CHAIN-TRACED`, `PLAYBACK-CODEC-MAP`, `PLAYBACK-DEEP-DIVE`, `DECODE-LOOP-EMULATED`, `DESC-MATCH-PROOF`, `DISP-TASK-PROOF`, `PATCH-COMPARE-PROOF`, `SAFETY-HEADROOM-AUDIT`, `CODEC-ERROR-ROOT-CAUSE` (answer disproven by a camera test), `FIX-64MBPS-PLAYBACK`. Newer 2026-12-29 docs above were produced by read-only agents and spot-checked by the lead; their exact evidence tags are in each file.

## Parked options

What was set aside, what is closed and why: [docs/PARKED-OPTIONS.md](docs/PARKED-OPTIONS.md). Historical daily build: `MAIN24` (1:1 1080p 24).

## Open work (2026-12-29)

1. Tiny 65-byte frames: flash/test `NOSKIPALL` + QPR5X; if tiny frames remain with a clean ring, encoder-core/downstream origin is proven.
2. Real encoder quantizer / rate-control control path and opaque second-core `s06-s08` (safe dump or black-box register experiment).
3. Camera writer auto-stop/finalization ceiling (~85-90 Mbps), 64 KiB truncation, ring-vs-file frame mismatch.
4. In-camera playback: run `DSC_1700` stock / `DSC_1701` 1984x1080 79 Mbps / `DSC_1699` 124.9 Mbps controls; then decide on draft playback acceptance patch id 107 and SPS level/GOP limits.
5. Card boot: decide full 256 GB slow boot vs repartition to 32 GB (or 64/128 GB). Do not touch resident loader/L830.
6. Old-card B100F16 overexposure anomaly at ~48 s (cause unknown).
7. Loader buttonless recovery entry timing (bit7 false-low mechanism) remains unknown.
8. Docs/patch hygiene: commit/push tools+docs continuously; keep the recovery card safe.

> **Correction 2026-12-29:** older 2026-12-26 open items (CENTRED/720p playback build, full-height 24p+30p, 1080p 64 Mbps playback, photo/2-3 min clip checks, flicker/lens shading, rolling shutter/menu) remain historical; the active list is above. "True 1:1" remains unproven for old clips as noted in KNOWLEDGE-MAP.

Recovery from a main program that cannot reach the menu is **not** proven for a fault before the Update menu (docs/BRICK-SAFETY.md); battery pull/reflash worked for freezes seen.

## The user

Not a programmer: report in plain language, say when something is unknown, offer next steps. Uses the camera for video.

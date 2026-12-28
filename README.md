# Nikon D3200 firmware project (firmware 1.04)

> **Public repository note:** Nikon firmware binaries, extracted/archived firmware, executables, recovery images, `evidence/` dumps and decompiled Ghidra C are intentionally not included here. This repository contains documentation, the patch database, build/verification tools and USB tooling. To build, supply your own legally obtained D3200 firmware 1.04 update file.


Firmware patches for the Nikon D3200. This file is the entry point. Last updated 2026-12-28.

## Now (2026-12-27)

| | |
|---|---|
| On the camera | `PLAY6B` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`): 1:1 1080p 24, 64 Mbps, **in-camera playback in 1080p and 720p**, lossless NEF, 3-hour live view patch, recovery hook |
| Recovery | **proven on the camera**: put a card with `R8300000.BIN` in; it may start at once, with no button ([how](#recovery)) |
| Every new build | must include patch 100, or flashing it removes the hook |
| Before any card copy | `python tools/preflash.py firmware/<build>.bin` must say OK; it also writes the recovery image |
| Camera-tested this build | 1080p 24: 62.4 Mbps, 6-frame groups, plays with sound. 720p plays. 1080p clips recorded before this build (12-frame groups) still do not play |

## Camera result (2026-12-28)

| | |
|---|---|
| On the camera / card now | Camera ran **`UV-MB34`** (last coded-size probe; SPS still 1920x1088). All readable FR/control presets, geometry registers, work-area fields and the SPS itself were ruled out (SPS 119->123 rewrite breaks decoding: stream has only 120 MB rows). Coded width is fixed in the encrypted codec encoder. Card restored to **`PLAY6B`** for normal use. |
| `BF1A2-rec` (id 116) result | **FAILED** `[camera]`: 1080p recording starts and stops after about 0.5 s; files DSC_1614/1615/1616 are 0 bytes (no moov). 720p60 still works (DSC_1613: 1280x720, 64.7 Mbps, 282 frames, 4.7 s). The twin encoder driver 0xADE6A is therefore on the recording path and width 1984 alone is not accepted / not enough. Build moved to `firmware/failed/` |
| `E1984` (id 116 only on PLAY6B) result | **FAILED** `[camera]` "same result": 1080p stops after ~0.5 s. USB RAM read: `0xAD332=9B00 0780` (driver A stock), `0xADECC=9B00 07C0` (driver B 1984), failed file DSC_1623.MOV, same 6 stale request slots ids 1..6 (in-use bit set), sync block zero, event flag 0x37 = `0x00331107` (bit 0x1000 set). => the codec rejects/stalls on the 1984 job even with the clean PLAY6B FR side; not a P1A FR-side inconsistency. Build in `firmware/failed/` |
| `BF1A-rec` result | container/tkhd/avc1 = 1984x1080, but H.264 SPS stayed 1920-wide and frames showed artifacts; `BF1A-play` not useful until the stream itself is 1984 | `BF1A-UV` (id 120, UV-plane size 0xFF000 -> 0x107800 at the 4 missed sites): **clean** 1984x1080 container recording (DSC_1626.MOV 237 frames decode OK, frames 60/120 clean), SPS still 1920x1088.
| Patch DB | ids 103-119 added (P1A 103-107, PF-1 108-109, P1B 110-115, BF1A2 116, E1904 probe 117, A1984 probe 118, B1936 probe 119); `verify-image.py` lists BF1A-rec/BF1A-play/BF1A2-rec/E1984/E1904/A1984/B1936 | id 120 added (BF1A-UV: four 0xFF000 UV-size writes -> 0x107800 via caves at 0x557420..0x55745D, new build `BF1A-UV` in verify-image.py). ids 120-122 added (120 BF1A-UV; 121 UV-MB4 MB builder; 122 UV-MB3 control step); builds UV-MB4/UV-MB3/UV-MB34 in verify-image.py.
| Encoder coded-size map (2026-12-28) | Six read-only agent reports consolidated in [ENCODER-MAP](docs/ENCODER-MAP.md): full FR→block chain, four preset copies, SPS copied verbatim from encoder bitstream, encrypted codec-download sections + shared-keystream proof; remaining candidates #3/#4 built as UV-MB3/UV-MB4 |
| USB RAM diagnostics (2026-12-28) | Read-only `UsbRead.exe` reads on patched builds: recording failure path (request ring stuck in-use, event flag 0x37 bit 0x1000 force-stop) and playback exit-4 state documented in [USB-RAM-DIAGNOSTICS](docs/USB-RAM-DIAGNOSTICS.md) |

## What is not in git

Photos, videos and camera memory dumps (`evidence/`), firmware images and recovery files (`firmware/`), disassembly (`local/`). They exist only on the owner's PC.

### Firmware folders (from 2026-12-28)

| Folder | Meaning |
|---|---|
| `firmware/working/` | **camera-tested and working** builds only: `PLAY6B` (current, use this one), `MAIN24_HOOK`, `CENTRED`, `FPS30B`, `GOP720`, `ALLWORKING`, `HOOK` (stock + hook) |
| `firmware/experimental/` | built and file-checked, **not proven working** on the camera (untested, in progress, superseded; includes `B1936`, `A1984`, `E1904`, `BF1A-rec`, `BF1A-play`, `WIDE6`, `MAIN24`, `MAIN30`) |
| `firmware/failed/` | camera-tested and failed / unsafe (do not flash): `E1984`, `BF1A2-rec`, `MAIN24_80`, `FASTNARROW`, `USBPLAY`, `USBPLAY2` |
| `firmware/_archive/`, `firmware/recovery/`, `firmware/extracted/` | old archived builds, recovery main-program images, stock source |

Rule from now on: a new build goes to `firmware/experimental/`. Move it to `firmware/working/` only after a camera test confirms it; camera-tested failures go to `firmware/failed/`. The file copied to the card is still `D:\D3200_0104.bin`.

## Keeping the recovery hook (primary safety rule)

1. Build only with `tools/patch-firmware.js`; it refuses a file without patch 100 or with changes in protected areas.
2. Run `python tools/preflash.py <file>` before every card copy.
3. **Never flash an official or older file from the card.** It removes the hook and the camera would still start, so nothing warns you. For "stock", flash the `HOOK` build (stock plus the hook).
4. Never change patch 100 itself, the word at `0xDFFFC`, `0x40000`-`0x40DFF` or `0xE0000` and up. Never put an `L830????.BIN` on a card.
5. Keep `firmware/recovery/` backed up somewhere else than this PC.
6. A new build changes one thing at a time.

Why the hook survives a bad main program: it runs before any main firmware code, and a flash cut off part way leaves the start address blank, which also keeps the loader in charge (from code). Limits: a fault inside the hook, the start address or the loader itself, or a hardware fault, is not covered.

## Recovery

Recovery image: a decoded main program of exactly 13,107,200 bytes, kept in `firmware/recovery/` (not in git). `PLAY6B-main-program.bin` = the current build; `main24-hook-main-program.bin` = the build before the playback fix; `stock-1.04-main-program.bin` = stock (removes the hook).

1. Copy it to the card root as `R8300000.BIN`. Full battery, USB unplugged.
2. Put the card in. The loader may start by itself (seen on this camera, camera switched off); holding movie record at switch-on is the designed way. Screen stays dark.
3. Groups of 3 blinks = main write (long). A slow blink (about 2 s on, 2 s off) = success; a fast one = failure.
4. Battery out, card out, battery in, switch on. Delete the file from the card.

Limits: it covers a bad main program only while the hook still runs. A fault in the hook, the word at `0xDFFFC` or the resident loader is not covered. **Never put an `L830????.BIN` on a card.** **An `R830` file on a card can rewrite the firmware just by the card being inserted.** Put it on a card only to restore, and delete it straight after. Why no button is needed is not known. Sources: [RECOVERY-HOOK-PLAN](docs/RECOVERY-HOOK-PLAN.md), [RECOVERY-HOOK-DESIGN](docs/RECOVERY-HOOK-DESIGN.md), [RESIDENT-CODE](docs/RESIDENT-CODE.md), [LOADER-FULL-TRACE](docs/LOADER-FULL-TRACE.md).

## Closed or parked

| Topic | Result | Where |
|---|---|---|
| 80 Mbps | records about 14 Mbps; cause not proven | [BITRATE-80-CHECK](docs/BITRATE-80-CHECK.md) |
| In-camera 1:1 on/off switch | parked | [CROP-SWITCH-STUDY](docs/CROP-SWITCH-STUDY.md) |
| 1080p in-camera playback | **fixed** (patches 101, 102) | [PLAYBACK-FIX-DESIGN](docs/PLAYBACK-FIX-DESIGN.md) |
| Encoder program | not decoded | [ENCODER-PROGRAM](docs/ENCODER-PROGRAM.md) |
| Unproven claims in older docs | audited | [INFERENCE-AUDIT](docs/INFERENCE-AUDIT.md) |

USB: only `tools/usb-read/UsbRead.cs` / `UsbRead.exe`, only on stock firmware. Third-party emulator tools: clone `https://github.com/simeonpilgrim/nikon-firmware-tools` into `tools/nikon-firmware-tools/` if you want to run the Java emulator harnesses.

## State (as of 2026-12-26)


| Feature | State | Proof |
|---|---|---|
| Lossless NEF (id 40) | works | camera |
| 64 Mbps video (id 24) | works; in-camera playback only at 720p60 with patch 96 | camera |
| 3-hour live view (id 8) | works | camera |
| True 1:1 1080p 24, centred, auto exposure | **works**, build `CENTRED` | camera |
| 1:1 at 30 fps | works, build `FPS30B`, 1984x924 | camera |
| Rolling shutter at 1:1 | open: a faster sensor row froze the camera | camera |
| In-camera playback of 64 Mbps clips | works at 720p60 (patch 96); not at 1080p | camera |
| 1:1 photo (NEF) and a 2-3 minute clip with `CENTRED` | not checked | |

> **Correction 2026-12-26:** the 3-hour live view duration is **not proven** (no timed run is recorded; would prove it: a timed run). The playback row was seen on `GOP720`; the `MAIN` files were not run.

### Builds that matter

| Build | Patch ids | MD5 |
|---|---|---|
| `CENTRED` (the 1:1 build) | 8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93 | `eb64de3216c00de6e26939f3cae4311a` |
| **`MAIN24`** (`CENTRED` + 96) | 8, 24, 40, 53, 54, 56-61, 68, 70, 90, 93, 96 | `168497fcd156dfaf1a4836a6c2436c80` |
| `MAIN24_80` (failed: records about 14 Mbps, do not use) | 8, 40, 53, 54, 56-61, 68, 70, 90, 93, 96, 99 | `4de08b0327953c9b48de6c93fa91439b` |
| **`MAIN30`** (`FPS30B` + 96) | 8, 24, 40, 53, 56-59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 96, 97 | `ecf2b4eeb7b813f8924df2e0df3fa672` |
| `ALLWORKING` (safe fallback) | 8, 24, 40 | `61155f74985684c2e5d5e464c507ecde` |
| `FPS30B` (1:1 30 fps, 1984x924) | 8, 24, 40, 53, 56-59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 97 | `dfbf3e7334b957527fc146f7ecfb12b5` |
| `GOP720` (64 Mbps playback at 720p60, no 1:1) | 8, 24, 40, 96 | `45a841d70c0ffb68f68de8e1c52a8264` |
| Stock 1.04 | - | `4aa15d2a092a0ae8a84672394a553fc2` |

At the time of writing the camera and card hold `FPS30B`. It also records 1:1 at 24 fps, but 924 rows high; `CENTRED` is full height.

> **Correction 2026-12-26:** `MAIN24_80` was flashed after this was written. What the camera and card hold now is not recorded here.

`CENTRED` centring: the crop starts at sensor column 2008 of an ideal 2016 (measured on the build before it, same
position setting). It recorded 55 s without a dropped frame.

### 30 fps

`FPS30B` records 1:1 1080p 30 (303 frames in the test clip). The picture is 1984x924 stored as 1920x1080: set the height to
894 in editing. The earlier 33-frame stop was patch 77 also giving the recorder a 25 fps clock; patch 97 fixes it.

> **Correction 2026-12-26:** only about 10 s of 1080p30 is proven (303 frames). Longer recording is **not proven**; would prove it: a long take.

### Playback

- **720p60 at 64 Mbps plays on the camera, with sound** (patch 96: 15 frames per group instead of 30).
- Cause of the failures: one group of frames was 4 MB, the camera's playback buffer is 3 MB.
- 1080p is not solved: it needs groups of about 6 frames, and playback accepts only 12, 15, 24 or 30. That needs a code
  change in playback (KNOWLEDGE-MAP, "Frame group length study").
- Patches 94 and 95 (bigger buffers) broke playback and are rejected.

> **Correction 2026-12-26:** the 720p result was seen on `GOP720`, not on `MAIN24`/`MAIN30` (not proven there). The "about 6" size for 1080p is scaled from larger groups, not measured; would prove it: record and measure a 6-frame clip, then play it.

## Rules

1. **Values only:** instruction immediates and ROM data. No opcodes, registers, branches, boot block or header
   ([docs/BRICK-SAFETY.md](docs/BRICK-SAFETY.md)). One user-approved exception (three playback limits, ids 94/95,
   both now rejected). The user is open to loosening the rule when needed: each case is named and explained first,
   and recovery from a bad build must be checked before any code is added. **Checked 2026-12-26: recovery is not proven.**
2. **USB memory read (owner decision 2026-12-28):** allowed on any build, but only with `tools/usb-read/UsbRead.exe`, which sends exactly `0xFC01` (enter service mode), `0xFE34` (read memory) and `0xFC02` (exit service mode) and nothing else. Never send or allow flash/settings-writing commands (`0xFC32`, `0x2072E0`, `0x20736A`, `0xFDB1`/`0xFEB1`, settings writes at `0xD40000`/`0xD60000`). Ask the owner before each run; dumps go to `evidence/usb/` (not in git). Unless reading, USB stays unplugged.
3. Ask before replacing the firmware file on the card or deleting anything.
4. `evidence/` holds private photos, videos and camera memory dumps. It is not in git and must stay out.
5. "Camera" as proof means it was seen on the camera.

> **Correction 2026-12-28:** the owner lifted the ids-53+ USB ban for read-only memory reads with `UsbRead.exe` only (source checked: the tool has exactly the three vendor commands above). Whether plugging in alone can reach a flash write is still not proven; keep the camera idle/out of Update and only run the tool. Why the old cutoff was id 53: still [unknown].

## Build, check, flash

```bash
node tools/patch-firmware.js firmware/extracted/D3200Update/D3200_0104.bin firmware/experimental/D3200_0104_mod-NAME.bin --select 8,24,40
python tools/verify-image.py
```

- Every build needs: 0 unexpected bytes, both block CRCs valid, inverse round-trip equal to the stock MD5. Add new
  builds to the list in `tools/verify-image.py`.
- Patch list with verdicts: `tools/d3200-0104-patches.json`, summary in [docs/PATCHES.md](docs/PATCHES.md) (ids 1-98). **[2026-12-26: ids now run to 99]**
- Emulator harnesses: `tools/fr-harness/` (jar in `tools/nikon-firmware-tools/Java/Emulator/batch_build`). Decoded stock
  image and full disassembly are in `%LOCALAPPDATA%\Temp\opencode\`; a temp cleanup can delete them.
- The emulator runs the camera's set-up code. It cannot run the sensor, the decoder or the encoder.
- Flash: copy to the card root as `D3200_0104.bin`, check the MD5 on the card, then Setup menu, Firmware version,
  Update. After a freeze: battery out, flash `ALLWORKING` or stock.
- Clip and photo measuring: `tools/measure.py` (with `tools/mini.py`).
- USB memory reader (read-only, three commands): `tools/usb-read/UsbRead.cs`; build line in its header.

> **Correction 2026-12-26:** battery out and reflashing worked for the freezes seen. It is **not proven** for a fault that stops the camera before the Update menu. "Read-only": the reader writes no memory on request, but `0xFC01` reloads the settings block and `0xFC02` sets a bit at `0x9D26459A`; whether that bit is saved to flash is unknown.

## Documents

**Maintained and checked against camera tests**

| File | What it is |
|---|---|
| [docs/KNOWLEDGE-MAP.md](docs/KNOWLEDGE-MAP.md) | working log: findings, tests, corrections (newest at the end; older entries are superseded) |
| [docs/ONE-TO-ONE-TEST.md](docs/ONE-TO-ONE-TEST.md) | every 1:1 stage and its camera result |
| [docs/PATCHES.md](docs/PATCHES.md), [docs/TESTING.md](docs/TESTING.md) | patch verdicts, earlier test log |
| [docs/BRICK-SAFETY.md](docs/BRICK-SAFETY.md) | the safety rule and exceptions |
| [docs/RECORDING-FLOW.md](docs/RECORDING-FLOW.md) | the path from sensor to movie file |
| [docs/FIRMWARE-MAP.md](docs/FIRMWARE-MAP.md) | video pipeline addresses |
| [docs/MAP.html](docs/MAP.html) | one-page picture of the system (state before the playback work) |
| [docs/SENSOR-COPY-TEST.md](docs/SENSOR-COPY-TEST.md), [docs/WIDER-VIDEO.md](docs/WIDER-VIDEO.md), [docs/NEF-LOSSLESS.md](docs/NEF-LOSSLESS.md), [docs/VIDEO-PIPELINE.md](docs/VIDEO-PIPELINE.md), [docs/UI-MENU.md](docs/UI-MENU.md), [docs/KERNEL-MAP.md](docs/KERNEL-MAP.md), [docs/PLAN.md](docs/PLAN.md) | topic studies |

**Written by a second assistant (OpenCode); only spot-checked**

Treat as leads, not facts. Errors found so far are listed in the two `REPLY-TO-*` files and in KNOWLEDGE-MAP.

`FIRMWARE-FULL-MAP`, `SYMBOL-TABLE`, `SYMBOL-TRANSFER-101-TO-104`, `D5100-SYMBOL-TRANSFER.tsv` (names matched on 16
bytes only), `AE-AWB-ALGORITHM`, `AE-AWB-MAP`, `AF-LENS-MAP`, `INPUT-CONTROLS-MAP`, `ISP-EEPROM-MAP`,
`MENU-SETTINGS-MAP`, `POWER-MANAGEMENT-MAP`, `USB-FILESYSTEM-MAP`, `PLAYBACK-CHAIN-TRACED`, `PLAYBACK-CODEC-MAP`,
`PLAYBACK-DEEP-DIVE`, `DECODE-LOOP-EMULATED`, `DESC-MATCH-PROOF`, `DISP-TASK-PROOF`, `PATCH-COMPARE-PROOF`,
`REQUEST-STOCK-FIRMWARE-CONTROL` (done since), `SAFETY-HEADROOM-AUDIT` and `REQUEST-DOC-CORRECTIONS-TO-CLAUDECODE` (not reviewed), `CODEC-ERROR-ROOT-CAUSE` (answer disproven by a camera test),
`FIX-64MBPS-PLAYBACK` and `HANDOVER-64MBPS-FIX-TO-CLAUDECODE` (not reviewed), `PAUSED-AGENTS-EVALUATION`,
`HANDOFF-*` / `HANDOVER-*` notes. All in `docs/`.

## Parked options

What was set aside, what is closed and why: [docs/PARKED-OPTIONS.md](docs/PARKED-OPTIONS.md). Daily build: `MAIN24` (1:1 1080p 24).

## Open work

1. One build that has both `CENTRED` and the 720p playback fix (patch 96): not made yet.
2. Whether full-height 24 fps and 924-row 30 fps can live in one build: not checked (they share picture settings).
3. 1080p playback at 64 Mbps: needs a playback code change.
4. A photo and a 2-3 minute clip with the 1:1 builds: not checked.
5. Flicker reduction, lens shading and subject tracking may still assume the old left-edge crop.
6. Rolling shutter. Later, on the user's list: a camera menu to choose 1:1 or normal video.

> **Correction 2026-12-26:** item 1 is out of date: `MAIN24` is `CENTRED` + patch 96. Its exact file has not been run on the camera. Also **not proven** for "True 1:1": older clips covered 30-31% of the photo width where 33% is expected, cause unknown (`KNOWLEDGE-MAP.md`); would prove it: tripod chart compared with a photo.

Recovery from a main program that cannot reach the menu is **not** proven (docs/BRICK-SAFETY.md).

## The user

Not a programmer: report in plain language, say when something is unknown, offer next steps. Uses the camera for video.

# Bigger saved file — camera test sheet (P1A first build, 2026-12-28)

Owner actions: flash, shoot, copy the clip. OpenCode/Claude Code side: builds,
checks, analysis. Design: `docs/BIGGER-FILE-DESIGN.md`; ids: `tools/d3200-0104-patches.json` ids 103–115.

## Builds (made with `tools/patch-firmware.js`, verified, preflash OK)

| build | ids (on top of the PLAY6B set) | MD5 | what it is |
|---|---|---|---|
| **BF1A-rec** | 103,104,105,106,108,109 | `3032120e9d2e86492ac2614d800434d2` | P1A saved **1984×1080** recording, no playback change |
| **BF1A-play** | 103,104,105,106,107,108,109 | `6879b5a9f4a0fdd838e64ecd5111ba1b` | BF1A-rec + in-camera playback acceptance for 1984×1080 clips |
| **BF1A2-rec** | BF1A-rec + 116 | `65e866db62be98feb8f154facab9efa4` | twin encoder driver 0xADE6A 1080p width 1984 (after BF1A-rec clip showed SPS still 1920) |

Files: `firmware/experimental/D3200_0104_mod-BF1A-rec.bin`, `firmware/experimental/D3200_0104_mod-BF1A-play.bin`, `firmware/experimental/D3200_0104_mod-BF1A2-rec.bin`.
Both: size 13,893,762; 0 unexpected bytes; CRCs valid; inverse-patch round trip
gives stock MD5; `preflash.py` says OK (hook intact, checksum right, protected
areas stock). Structural checks only — **not camera-tested**.

Recovery image for back-out (the current camera build): `firmware/recovery/PLAY6B-main-program.bin`
(13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`). The new builds' own decoded main
programs are written by `preflash.py` as `firmware/recovery/BF1A-rec-main-program.bin`
(`f031de099f79354d6ee72e26220a9920`) and `firmware/recovery/BF1A-play-main-program.bin`
(`849dc84c2b2d29e27bf51ca8c02c1d8e`) — for restoring a known-good new state later, only
after it is camera-confirmed.

## Flash BF1A-rec (first step)

1. Camera on `PLAY6B`; full battery; USB cable unplugged; card formatted in the camera.
2. Copy `firmware/experimental/D3200_0104_mod-BF1A-rec.bin` to the card root as `D3200_0104.bin`.
3. Menu → Setup → Firmware version → Update. Wait for the restart.
4. **Do not put an `R830????.BIN` on the card unless you need to recover.**

## What to check, in order (stop and report at the first surprise)

1. **Boot / menu / live view**: camera starts, menu works, live view shows the normal
   1:1 picture, no freeze within ~1 minute. (Problem → back out, report.)
2. **1080p 24 clip**: record ~10 s of a detailed subject (tripod, edges in frame), stop.
   - If the camera freezes or the recording stops by itself: note the number of frames /
     seconds, then back out and report.
3. **Playback**: the *new* clip is expected **not** to play in camera with BF1A-rec
   (playback still accepts 1920×1080 only). Do not treat that as a failure. Old 1080p
   clips should still play as before.
4. **Other modes smoke test** (with BF1A-rec): a short 720p clip, a NEF photo, and live
   view on the other 1:1-related modes you normally use. (The recompute edit also changes
   stock 720p lines in other paths — check 720p recording plays/records normally.)
5. **Copy the clip(s) to the PC** (card reader) and keep the original file; I will analyse
   it with `ffprobe`/frame inspection:
   - expected if everything works: container `tkhd`/`avc1` width 1984, height 1080,
     `coded_width` 1984, `coded_height` 1088, frames look like the 1:1 picture with real
     detail at both edges (no 1920→1984 scaling), H.264 level ideally ≥ 4.2.
   - report what `ffprobe` says, or just give me the file path.

## Back-out (any failure: freeze, no boot, bad recording)

1. Battery out.
2. Put a card with `R8300000.BIN` = `firmware/recovery/PLAY6B-main-program.bin` in the card
   root. The loader may start by itself; screen stays dark; groups of 3 blinks = main write,
   slow blink = success (see README "Recovery").
3. Battery out, card out, battery in, switch on. **Delete `R8300000.BIN` from the card.**
4. Never flash an official/older file; never put an `L830????.BIN` on a card.

## After BF1A-rec records correctly: flash BF1A-play

Only if step 2 produced a valid 1984×1080 clip. BF1A-play adds id 107 (playback accepts
1984×1080 `tkhd`, sets mode-0 geometry/pool to 1984×1080). Then:
- play the new clip in camera (expected: plays; check picture, sound, aspect);
- old 1920×1080 clips are expected **not** to play in camera with this build (mode-0 now
  accepts 1984×1080 only) — record that as observed, not as a bug;
- 720p playback stays stock.

## Not in this step

P1B (1984×1116 true 1:1, ids 110–115) and the 2240 squeeze / Step 2 come after P1A results.

## Camera results (BF1A-rec, flashed 2026-12-28)

- `[camera]` owner, first observation: "live view shutter is way faster now". No other result reported yet. Possible link (not proven): id 103's recompute edits `0x1A294A`/`0x1A298E` are in the shared resize-job builder; the emulator showed them changing eight stock 720p resize lines on paths 3/6/4/7 (not 1080p-local). Cause `[unknown]`.
- `[camera]` 2026-12-28, BF1A-rec clips on the card (card read on the PC):
  - **DSC_1610.MOV** (1080p24): `tkhd` = **1984×1080**, `avc1` = **1984×1080** (stock: 1920×1080) -> the width edits reached the container. **BUT the `avcC`/SPS is byte-identical to stock** (1920-wide coded: High 4.1 `64 00 29`), ffprobe width 1920 / coded 1920×1080, `pix_fmt yuvj420p`, 63.4 Mbps, 192 frames, 32 keyframes every 6 frames (6-frame groups intact), largest GOP 2,449,060 B (< 3,145,728), every packet checked. Decoded frame 60 inspected: coherent picture, no shear (edges vertical).
  - **DSC_1611.MOV** (720p60): 1280×720, 64.5 Mbps, 318 frames, 15-frame groups, unchanged stock behaviour.
  - NEFs DSC_1607/1608/1609/1612 previews 6016×4000 (photos fine).
  - **Stage verdict:** container/resize accepted 1984 (tkhd/avc1); the **encoder/codec stream did not follow** — the H.264 SPS still declares 1920. The `0xAD334` encoder-width edit did not change the encoded stream (block `0xAB000`-`0xB1400` execution still `[unknown]`), or the SPS comes from the codec firmware. `[unknown]` whether the encoded picture is a 1920 crop of the 1984 buffer or a 1984→1920 downscale (no shear seen). BF1A-play (id 107) is NOT useful until the encoder follows.
- `[camera]` owner, on watching DSC_1610: "the 1080 recording is still 1920 and had artifacts". Decoded frames agree: frame 60/120 show a displaced top band (~190 rows) with a magenta/black edge line and vertical colour bands (chroma misalignment) — the resize wrote 1984-wide frames while the encoder still encoded 1920-wide (SPS unchanged). Next: find the encoder/SPS width path; do not flash BF1A-play until the stream itself is 1984.


## BF1A2-rec build (2026-12-28, after the BF1A-rec clip analysis)

- `[code]` The codec control program block (`0xAB046`-`0xB1400`, inside the `0x821C` section `0xA91E4`-`0xB1400`) contains two encoder setup driver families with the same structure:
  - driver `0xAD2C8` (config `0xC745C`, state `0xC74A0`, dispatch table `0xF56EC`): 1080p body `0xAD332`, width immediate at mem `0xAD334` (`9B00 0780`);
  - twin driver `0xADE6A` (config `0xC7514`, state `0xC7538`, dispatch table `0xF57E4`): 1080p body `0xADECA`, width immediate at mem `0xADECE` (`9B00 0780`).
  - ids 103/106 changed only the first driver. The BF1A-rec clip showed the recorded H.264 SPS still 1920-wide, so the recording encoder may be the twin driver (or neither; `[unknown]`).
- `[code]` The 16 boundary addresses at `0x4490FC`-`0x449168` define 15 sections whose sizes equal the size words in the codec firmware download tables (`0xD31A4`, `0xD31EC`: 4, 0x10000, 0x6340, 0x400, 0x14C, 0x5E3C, 0xD0, 0x400, 0x821C, then 0x60, 0x10000, 0x10B0, 0x400, 0x528, 0x8000, 0x23EC). Whether the runtime download source pointers (`0x9D325EA0`/`0x9D325EC4`) point at these addresses is `[unknown]`.
- id 116 (`BF1A2-rec`): Class B immediate at file `0x6DECE` (mem `0xADECE`, `0x07 0x80` -> `0x07 0xC0`): twin driver 1080p width 1920 -> 1984 (instruction `0xADECC` `9B00 0780` -> `9B00 07C0`). Only variable changed vs BF1A-rec.
- Build: `BF1A2-rec` MD5 `65e866db62be98feb8f154facab9efa4`; `verify-image.py` focused run passed (0 unexpected bytes, CRCs OK, round-trip = stock MD5); `preflash.py` OK; recovery image `firmware/recovery/BF1A2-rec-main-program.bin` MD5 `00b1ab06b2762ea14a16f1d51a4e9d52`; card `D:\D3200_0104.bin` MD5 `65e866db62be98feb8f154facab9efa4` (no `R8300000.BIN`/`L830????.BIN` on the card).
- Test: flash `D3200_0104.bin` from the card; record one 1080p24 clip; return the clip (or report).
  - If the SPS becomes 1984-wide coded (coded 1984x1088, crop to 1080) and the artifacts disappear -> encoder path found.
  - If the SPS stays 1920 -> the H.264 coded width comes from neither driver; the next trace is the codec-CPU param path (`0x82001804..` shared fields) and the codec registers (`0x50014904/08/0C`).
- Back-out: `firmware/recovery/PLAY6B-main-program.bin` as `R8300000.BIN` (or `BF1A2-rec-main-program.bin` to restore this build).


## BF1A2-rec camera result (2026-12-28)

- `[camera]` BF1A2-rec (id 116, twin encoder driver 0xADE6A 1080p width 1920 -> 1984): 1080p recording starts and stops after about 0.5 s. Card files `DSC_1614.MOV`, `DSC_1615.MOV`, `DSC_1616.MOV` are 0 bytes (no `moov` atom, cannot be parsed). 720p60 still works: `DSC_1613.MOV` 1280x720, 64.7 Mbps, 282 frames, 4.7 s, SPS 1280x720 (trace_headers).
- Result: id 116 BREAKS 1080p recording; `BF1A2-rec` moved to `firmware/failed/`. The camera/card was restored to `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`, preflash OK, card MD5 verified).
- `[inference]` The twin driver 0xADE6A is used by the recording pipeline (720p untouched still works, only its 1080p case changed and 1080p now aborts); 1984 in that case alone is rejected or insufficient. Next: inspect the twin driver's 1080p job/message fields (other hardcoded 1920-derived values in its continuation) and the codec hardware limits before another build.

## USB RAM read after BF1A2-rec failure (2026-12-28)

See `docs/USB-RAM-DIAGNOSTICS.md`: live RAM shows the request ring stuck in-use (6 slots), the sync/counter block zero and event flag 0x37 bit 0x1000 set (force-stop error path, not watchdog). Recording remains an open issue; next step is the twin driver 0xADE6A job/message analysis.


## E1984 control build (2026-12-28, after USB RAM diagnostics)

- `E1984` = PLAY6B ids (8,24,40,53,54,56,57,58,59,60,61,68,70,90,93,96,100,101,102) + id **116 only** — no P1A edits (no 103-106/108/109).
  MD5 `bc2594279075423b3e3db7ade2ec77ea`; `verify-image.py` focused run passed (0 unexpected bytes, CRCs OK, round-trip stock MD5); `preflash.py` OK; recovery image `firmware/recovery/E1984-main-program.bin` MD5 `30f798223d38bf471c310568850eb68a`; card `D:\D3200_0104.bin` MD5 verified.
- Purpose: separate "codec rejects 1984 job" from "P1A FR-side edits inconsistent with 1984 job".
- Test: flash E1984; record one 1080p24 clip (and optionally a 720p60 control).
  - If it records and the stream SPS is 1984-wide (coded 1984x1088) -> the encoder accepts 1984; the BF1A2-rec stall is a consistency problem with the P1A FR-side edits.
  - If 1080p stalls after ~0.5 s like BF1A2-rec -> the 1984 job is rejected by the codec regardless of FR buffers; next probes: driver B width 1904 and 1936 (bracket MB/width ceiling). If it fails, keep the camera on, connect USB, and read RAM (`UsbRead.exe read evidence/usb`, event flag 0x680020EC / work ring) before restoring PLAY6B.
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`) or `PLAY6B-main-program.bin` as `R8300000.BIN`.


## E1984 camera result (2026-12-28) and E1904 probe

- `[camera]` E1984 (PLAY6B + id 116 only): "same result" — 1080p recording stops after ~0.5 s. USB RAM read (`evidence/usb/20261228-0224*`):
  - build bytes: `0xAD332 = 9B00 0780` (driver A stock), `0xADECC = 9B00 07C0` (driver B width 1984); failed file `102D3200\DSC_1623.MOV`.
  - work request ring `+0x000..+0x240`: same 6 stale slots ids 1..6, byte `+4 = 0x01` in-use, same `+0xC` values `0x0ea90003, 0x1d530002, 0x2bfd0001, 0x3aa70000, 0x49500003, 0x57fa0002` as the BF1A2-rec failure; sync block `+0x1600` all zero.
  - codec status `+0x1C80..` = `FF x 8, 00 x 8`; event flag 0x37 = `0x00331107` (bit `0x1000` set, `0x200` clear, `0x800` clear).
  - `[inference]` The codec rejects/stalls on the 1984 job even with the clean PLAY6B FR side: it is not a P1A FR-side inconsistency. E1984 moved to `firmware/failed/`.
- `E1904` probe (id 117) = PLAY6B ids + id 117 only: twin driver 1080p width 1920 -> **1904** (`9B00 0770` at `0xADECC`, 119 MB x 68 = 8092 MBs, under 8192). MD5 `e696ebac2dc3dd3c5039dc9c55ae2efd`; `verify-image.py` focused run passed; `preflash.py` OK; recovery `firmware/recovery/E1904-main-program.bin` MD5 `9cb5df9c71f7dec411b27612a63c3105`. Build in `firmware/experimental/`.
- E1904 test: flash; record 1080p24.
  - If it records -> the encoder accepts non-1920 widths; next probe 1936 (121 MB x 68 = 8228 MBs) to bracket the limit (8192 MBs? level/MB ceiling).
  - If it stalls like E1984 -> any width change in driver B breaks the job (not a width-size limit); next: 1936/2048 or investigate the codec job/ROM helpers.
  - If it stalls/fails, keep the camera on, connect USB and read RAM (`UsbRead.exe read evidence/usb`, flag `0x680020EC`, work ring) before restoring PLAY6B.
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`) or `PLAY6B-main-program.bin` as `R8300000.BIN`.


## E1904 success and A1984 probe (2026-12-28)

- `[camera]` E1904 (PLAY6B + id 117 only, driver B 1080p width 1904): 1080p24 recording works (DSC_1620.MOV 20.1 s, 483 frames, 63.6 Mbps; DSC_1621.MOV) and plays back; **stream SPS is still 1920x1088** (120 MB, High 4.1), clean frame 60. USB RAM after successful DSC_1621: `0xADECC = 9B00 0770` (E1904); work ring retired (ids 0x52..0x5a), `+0x1600` counter block filled 1..16, `+0x1804..` 1080p params, event flag 0x37 = `0x00330307` (normal end). So driver B width 1904 does not change the coded width; driver B width 1984 still stalls.
- `A1984` probe (id 118) = PLAY6B ids + id 118 only: driver A 1080p width 1920 -> 1984 (`9B00 07C0` at `0xAD332`, `0xAD334` immediate; config 0xC745C). MD5 `6d77c805af66405ff986dde92b8c474e`; `verify-image.py` focused run passed; `preflash.py` OK; recovery `firmware/recovery/A1984-main-program.bin` MD5 `03f9a6939e1888e2d90c99db31620df1`. In `firmware/experimental/`.
- A1984 test: flash; record 1080p24.
  - If it records and SPS becomes 1984 (maybe artifacts, because FR still feeds 1920 frames) -> driver A width controls the coded width; then find which P1A edit caused BF1A-rec to stay 1920.
  - If it records clean with SPS 1920 -> driver A width has no effect either; the coded width comes from another codec/FR path.
  - If it stalls like E1984 -> 1984 in driver A also exceeds a limit.
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`).


## A1984 camera result (2026-12-28)

- `[camera]` A1984 (PLAY6B + id 118 only, driver A 1080p width 1984): 1080p24 recording works; clips `DSC_1622.MOV` / `DSC_1623.MOV` (DSC_1623: 7.76 s, 186 frames, 62.9 Mbps, container 1920x1080). Frame 60 clean, no artifacts. **SPS still High 4.1, pic_width_in_mbs_minus1 = 119 (120 MB = 1920), coded 1920x1088, crop bottom 4 (1080).** USB RAM after DSC_1623: `0xAD332 = 9B00 07C0` (A1984), `0xADECC = 9B00 0780` (driver B stock); work ring retired (ids 0xb2..0xba), `+0x1600` counters 3..18, event flag 0x37 = `0x00330307` (normal end), codec status `FF x 8, 00 x 8`.
- Summary of the three single-variable driver-width probes on clean PLAY6B:
  | build | change | stream SPS | picture |
  |---|---|---|---|
  | A1984 (id 118) | driver A 1080p width 1984 | 1920x1088 | clean |
  | E1904 (id 117) | driver B 1080p width 1904 | 1920x1088 | clean |
  | E1984 (id 116) | driver B 1080p width 1984 | none (stall ~0.5 s, force-stop) | - |
  `[inference]` Neither driver A nor driver B config width is the H.264 coded-width source. Driver B width >1920 breaks the recording pipeline (codec block/helper limit), but changing either config width within the working range leaves the coded stream at 1920x1088. The 1920 value must come from another path (FR mode-dependent encoder params such as `+0x180A = 0400` 1080p vs `0502` 720p, codec-side ROM helpers 0xF5062/0xE75xx, or the codec firmware).
- Next: find the actual mode-dependent coded-size source in the FR/codec path (which field/table makes 720p = 1280x720 and 1080p = 1920x1088).


## B1936 probe (id 119)

- `B1936` = PLAY6B ids + id 119 only: twin driver B 1080p width 1920 -> **1936** (`9B00 0790` at `0xADECC`, 121 MB x 68 = 8228 MBs, above 8192, below 1984's 8432). MD5 `a8374cff7c28e3482e4b8c42ed6b6002`; `verify-image.py` focused run passed; `preflash.py` OK; recovery `firmware/recovery/B1936-main-program.bin` MD5 `c7c0acf0b2d756f9ed4fde435fb27b04`; card `D:\D3200_0104.bin` MD5 verified.
- Purpose: bracket the driver-B width break (1904 works, 1920 works, 1984 stalls) and test the 8192-MB / 120-MB ceiling idea.
- Test: flash; record 1080p24.
  - If it works (likely clean 1920 SPS, as with E1904/A1984) -> the break is between 1936 and 1984; the limit is not 8192 MBs (8228 passes); test 1968/1984-boundary if needed.
  - If it stalls like E1984 -> the break is between 1920 and 1936 (supports a 120-MB / 1920-column ceiling in the codec block/helper).
  - If it records, check the clip SPS too (in case driver B width starts to matter).
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin`.


## B1936 camera result (2026-12-28)

- `[camera]` B1936 (PLAY6B + id 119 only, driver B 1080p width 1936): "did not record" — same stall as E1984. USB RAM read:
  - build bytes: `0xAD332 = 9B00 0780` (driver A stock), `0xADECC = 9B00 0790` (driver B width 1936); failed file `103D3200\DSC_1625.MOV`.
  - work request ring: same 6 stale slots ids 1..6, byte `+4 = 0x01` (in use), same `+0xC` values as the other failures; sync block `+0x1600` all zero.
  - event flag 0x37 = `0x00331107` (bit `0x1000` force-stop set, `0x200` clear, `0x800` clear); codec status `FF x 8, 00 x 8`.
- Conclusion: driver B's 1080p width works at 1904 (119 MB) and 1920 (120 MB) but fails at 1936 (121 MB) and 1984 (124 MB). `[inference]` a 120-MB / 1920-column ceiling in the codec block/helper called by driver B (consistent with helper `0xF5062` receiving values that rise 120 -> 124, above the stock max 120). Since driver B width 1904 still yields a 1920x1088 stream, driver B's width is a pipeline constraint, not the coded-width source.
- Restore `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`).

## BF1A-UV (id 120) - completes the geometry patches BF1A-rec missed

- `ressel` report `[code]`: `0x87CBA` mode-0 geometry routines also write `0x50014108`/`0x50014908` with `LDI:20 #0xFF000` (1920x544 = UV-plane size) at mem `0x8844A`, `0x88580`, `0x88A18`, `0x88B4E`; id 106 patched the sibling `0x1FE000` (Y size) and `0x780` (pitch) writes but not these four. `0x107800` (1984x544) needs 21 bits, so LDI:20 cannot encode it.
- `BF1A-UV` = BF1A-rec ids + id 120: at each of the four 12-byte sites `LDI:20 #0xFF000,R4; LDI:32 #setter,R12; CALL @R12` becomes `LDI:32 #cave,R12; CALL @R12; C004 C004` (filler = two `LDI:8 #0,R4`), with a 14-byte cave at 0x557420/0x557430/0x557440/0x557450: `LDI:32 #0x107800,R4; LDI:32 #setter,R12; JMP @R12` (setters 0x8AC5A -> 0x50014908, 0x8A960 -> 0x50014108; setter `RET:D` returns to the site CALL return address, then filler, then the original next instruction). Caves sit in the vetted all-FF run after id 109.
- Build MD5 `1f5d8d7433351b64cd637d8a9263e9a6`; `verify-image.py` focused run ALL CHECKS PASSED (BCRC block1 `00A1`, inverse round-trip stock MD5); `preflash.py` OK; recovery `firmware/recovery/BF1A-UV-main-program.bin` MD5 `31b7b6aed031bcd04d32431f45bf8f8d`; card `D:\D3200_0104.bin` MD5 verified.
- Test: flash; record 1080p24 (~3-8 s).
  - If picture is clean (no frame-60/120 artifacts) and SPS stays 1920x1088 -> UV mismatch was the artifact source; 1984x1080 container + 1920-coded stream is clean (P1A).
  - If SPS becomes 1984x1088 -> these mirror/main size writes are the coded-size inputs (breakthrough).
  - If recording stalls/fails -> the 0x107800 size in 0x50014108/0x50014908 is rejected by the codec.
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin` (MD5 `1a8692706ed8c0dc5f4c486d42c7a165`).

### BF1A-UV camera result (2026-12-28)

- `[camera]` BF1A-UV flashed (USB read confirms sites `0x8844A`/`0x88580` = `9F8C 00557420/30 971C C004 C004` and caves `0x557420..` present). 1080p24 clip `104D3200\DSC_1626.MOV`: 9.9 s, 237 frames, 61.1 Mbps, 77,633,756 B.
- Container: tkhd = 1984x1080, avc1 = 1984x1080, crop `00 48 00 00 00 48` (960x720) -> saved 1984x1080.
- Stream SPS (trace_headers): High 4.1, `pic_width_in_mbs_minus1 = 119` (120 MB = 1920), `pic_height_in_map_units_minus1 = 67` (68 MB = 1088), crop bottom 4 -> **coded 1920x1088, crop 1920x1080** (unchanged from BF1A-rec).
- Picture: frames 59/60/61 and 119/120/121 inspected: clean, no artifacts; all 237 frames decode with `ffmpeg -v error` (no errors); frame-to-frame diff has no outlier at 60/120. The frame-60/120 artifacts of BF1A-rec are gone.
- USB RAM after recording: work `+180A=0004`, `+1B88=0200`, `+1B8A=1506` (1080p24), `+0x1600` counters filled, `+0x1840=0x01E84800` (same as good 1080p recordings).
- Conclusion: the four missed `0xFF000` (1920x544 UV-plane size) writes caused the BF1A-rec artifacts; fixing them to `0x107800` gives a clean 1984x1080 container/stream-crop recording. The H.264 coded width stays 1920x1088 -> none of the FR->codec geometry registers (Y size, UV size, pitch, NV12 size, driver A/B width) or work-area fields control the coded size; it is selected inside the codec side (encrypted firmware/ROM preset), not in readable FR code.

## Encoder coded-size test builds: UV-MB4 (id 121), UV-MB3 (id 122), UV-MB34 (both)

Base: BF1A-UV ids (8,24,40,53,54,56,57,58,59,60,61,68,70,90,93,96,100,101,102,103,104,105,106,108,109,120).
See `docs/ENCODER-MAP.md` for the four preset copies: #1 driver A cfg (patched, no SPS change), #2 driver B cfg (patched, no SPS change), #3 control step `0xAEA9C`, #4 MB builder `0xB1158`.

- `UV-MB4` (id 121): #4 MB builder 1080p case: `0xB11F6` `LDI:8 #0x78 -> 0x7C` (W>>4 = 124) and `0xB1202` `LDI:20 #0x1FE0 -> 0x20F0` (124x68 = 8432 MBs); height 0x44 unchanged. MD5 `378875c91781d3bb49bd9658ae1fee83`; `verify-image.py` focused run OK; `preflash.py` OK; recovery `firmware/recovery/UV-MB4-main-program.bin` MD5 `ea04da5b162de16f582e09aec2a6af2c`.
- `UV-MB3` (id 122): #3 control step 1080p case: `0xAEB12` `LDI:8 #0x78 -> 0x7C` (W>>4 = 124, stored `0xC7B9C+0x18`); H>>4 0x44 unchanged. MD5 `fe4a41b4f56c83c9440862b0f6c03065`; verify OK; preflash OK; recovery `firmware/recovery/UV-MB3-main-program.bin` MD5 `8cc02554c038a94580669d431920726e`.
- `UV-MB34`: ids 121+122 together. MD5 `24c54ff75c5ff94aba7f197e23e61f6a`; verify OK; preflash OK; recovery `firmware/recovery/UV-MB34-main-program.bin` MD5 `bb268adaf60570c0e2d0a1e18b1afccc`.
- Card `D:\D3200_0104.bin` = `UV-MB4` (first test); UV-MB3 and UV-MB34 are in `firmware/experimental/` for the follow-up tests.

Test order: flash UV-MB4, record 1080p24 (~3-8 s); inspect clip SPS (trace_headers) and frames 60/120; then (if no SPS change) USB RAM read of `0xC7B9C..0xC7C20`, `0xCACAC..0xCACC0` after recording; then UV-MB3; then UV-MB34.
- If any build yields SPS `pic_width_in_mbs_minus1 = 123` (1984x1088 coded, 124 MB) -> the live coded-size preset is found; then check picture (right edge, artifacts) and crop.
- If SPS stays 119 or recording stalls -> that copy is not the live coded size; record which.
- Back-out: `firmware/working/D3200_0104_mod-PLAY6B.bin`.

### UV-MB4 camera result (2026-12-28 09:14)

- `[camera]` build bytes: `0xB11F6 = C7C0` (124), `0xB1202 = 9B0020F0` (8432 MBs), `0xAEB12` unchanged. Work area: 1080p24 (`+180A=0004`, `+1B88=0200`, `+1B8A=1506`), `+0x1600` counters filled, `+0x1840=01E6C078` (good-record pattern).
- Clip `104D3200\DSC_1627.MOV`: 10.1 s, 243 frames, 62.4 Mbps. tkhd/avc1 = 1984x1080. SPS: High 4.1, `pic_width_in_mbs_minus1 = 119`, `pic_height_in_map_units_minus1 = 67`, crop bottom 4 -> **coded 1920x1088 unchanged**.
- Conclusion: preset copy #4 (MB builder 0xB1158) is not the SPS coded-size source (or not the live path). Next: UV-MB3 (id 122, copy #3), card updated.

### UV-MB3 camera result (2026-12-28 09:19)

- `[camera]` build bytes: `0xAEB12 = C7C0` (124), `0xB11F6 = C780` unchanged; work area 1080p24 completed (`+180A=0004`, `+1B88=0200`, `+1B8A=1506`, counters filled, `+0x1840=0165E700`).
- Clip `104D3200\DSC_1628.MOV`: 252 frames, 54.2 Mbps, tkhd 1984x1080, SPS High 4.1 `pic_width_in_mbs_minus1 = 119`, `pic_height_in_map_units_minus1 = 67`, crop bottom 4 -> **coded 1920x1088 unchanged**.
- Conclusion: preset copy #3 is not the SPS source either. Next: UV-MB34 (both #3+#4), then if unchanged none of the readable preset copies is live -> coded size comes from the encrypted codec program/ROM.

### UV-MB34 camera result (2026-12-28 09:25)

- `[camera]` build bytes `0xAEB12=C7C0`, `0xB11F6=C7C0`, `0xB1202=9B0020F0`; work area 1080p24 completed (`0004/0200/1506`, counters filled, `+0x1840=01E84800`).
- Clip `104D3200\DSC_1629.MOV`: 219 frames, 51.1 Mbps, tkhd 1984x1080; SPS High 4.1 `pic_width_in_mbs_minus1=119`, height 67, crop bottom 4 -> **coded 1920x1088 unchanged**.
- Conclusion: all four readable coded-size preset copies (#1 driver A cfg, #2 driver B cfg, #3 control step 0xAEA9C, #4 MB builder 0xB1158) patched individually/together leave SPS at 1920x1088. The coded size is fixed inside the opaque codec side (downloaded codec program / ROM helpers); no readable FR-side field changes it.

## PC-side test: SPS width rewrite 119 -> 123 on a BF1A-UV clip (2026-12-28)

- `[code]` Copied `DSC_1626.MOV` to temp, rewrote only `pic_width_in_mbs_minus1` 119 -> 123 in the avcC SPS (same 13-bit ue length; ESC unchanged; SPS 26 B unchanged; new SPS `27640029ad00ec07c0227e5c05b8082032000007d20001770108`).
- `[computed]` ffmpeg trace_headers confirms width 123, height 67; decoding the copy with the unmodified bytes: `ffmpeg -v error` fails on every frame with `error while decoding MB 121 0`, `top block unavailable for requested intra mode`, MB 122 ... from the first frame on.
- Conclusion: the recorded stream truly contains only 120 MB per row (1920 columns); columns 121-123 are absent. The SPS is a faithful description of the coded stream; rewriting it is cosmetic and breaks decoding. The coded width is fixed in the codec-side encoder, not in FR or the container.

## AUXTEST (id 130) - sensitivity test of the four untested aux codec registers

- Base BF1A-UV + id 130: mode0 (1080p) branch of `0x87CBA` aux writes at `0x87FEA` (`0x50014124` 0x4800 -> 0x1800), `0x88000` (`0x50014118` 0x66000 -> 0x16800), `0x8800C` (`0x50014114` 0x44000 -> 0xF000), `0x88018` (`0x5001411C` 0x200 -> 0x140) changed to the 720p values; geometry regs unchanged.
- MD5 `c1dba220c47f6ef0b62217bed1e69d66`; verify OK; preflash OK; recovery `firmware/recovery/AUXTEST-main-program.bin` MD5 `8ff6906a8e70921dca9339f9ec7122dc`; card copied.
- Test: flash; record 1080p24; inspect SPS/decoding/behavior. If SPS or recording changes -> aux registers affect coded size; if identical clean 1920x1088 -> all readable in-block presets/registers exhausted.

### AUXTEST camera result (2026-12-28 12:37)

- `[camera]` AUXTEST confirmed in memory (`0x87FEA = 9B041800`); work area 1080p24 completed (`+0x1840 = 01E84800`).
- New card clips `108D3200\DSC_1637.MOV` (720p, SPS 79/44) and `DSC_1638.MOV` (1080p24, 183 frames, 61.1 Mbps, tkhd 1984x1080, SPS High 4.1 `pic_width_in_mbs_minus1 = 119`, `pic_height_in_map_units_minus1 = 67`, crop bottom 4) decode with no errors -> **SPS unchanged 1920x1088**.
- Conclusion: the four mode-dependent auxiliary registers (0x50014114/18/1C/24) do not move the coded size either; all readable FR/codec-control presets and registers are now exhausted.


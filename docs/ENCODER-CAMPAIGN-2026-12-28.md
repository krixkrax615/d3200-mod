# Encoder + card campaign findings (2026-12-28)

Evidence tags: `[code]` static/disassembly, `[emulator]`, `[camera]`, `[doc claim]`,
`[inference]`, `[unknown]`.

## 1. Card observations

| item | old card (working) | new card (beep/recovery-like at boot) |
|---|---|---|
| type | 32 GB SDHC | 256 GB SDXC |
| MBR partition | single, offset **1 MiB** (`0x800` sectors) | single, offset **32 MiB** (`0x10000` sectors) |
| filesystem | FAT32, label `NIKON` | exFAT, blank label |
| extras | standard Nikon DCIM/NIKON001.DSC; Mac dot-folders | Sony `AVF_INFO/`, `PRIVATE/M4ROOT/`, old `DCIM/MSDCF`, Mac dot-folders (removed), root `D3200_0104.bin` |
| write test (PC reader) | 48.2 MB/s | 17.4 MB/s |
| NOSKIP clip result | unfinalized (`mdat` size placeholder) | **finalized** `ftyp+mdat+moov`, 75-76 Mbps |
| high-bitrate finalization | fails (~64 Mbps ceiling) | can finalize at least ~76 Mbps |

- `[camera]` New card initially caused LED beep/recovery-like behavior with no card
  it booted normally; the same card later recorded finalized clips in main firmware.
- `[camera]` No `R830????.BIN` or `L830????.BIN` file exists anywhere on the new card.
- `[doc claim]`/`[camera]` Recovery/loader can start on card insertion with an R830
  file without holding movie record; the mechanism remains `[unknown]`.
- Removed from the new card: `.Spotlight-V100/`, `.fseventsd/`,
  `DCIM/100MSDCF/._DSC01632.ARW`.
- `[camera]` Raw read-only MBR/VBR dump of the new card (2026-12-28):
  - MBR signature `55 AA`; entry0: boot flag `0x00`, type **`0x07`**,
    start LBA **65536** (`0x10000` = 32 MiB), sector count 499679232,
    CHS end `FE FF FF`; **MBR byte `0x0D` = `0x00`**.
  - VBR at 32 MiB: `EB 76 90` + `EXFAT   ` at +3, bytes `0x0B..0x3F` all zero,
    512-byte sectors (`shift 9`), 512-byte clusters (`shift 9`), `55 AA`.
  - This confirms the loader-trap prediction: type `0x07` makes the loader
    zero the LBA and parse the MBR as a FAT BPB; BPB byte `0x0D` = 0 hits
    `0x8008ABFA` -> `0x80001006` -> retry -> fast-blink loop.

## 2. Recovery / loader investigation (3 read-only agents)

1. **The card does not trigger loader entry itself.** `[code]`
   - Reset gate `0xE0000..0xE029E` reads only bit2 of `0x50000119` (`AND #0x04`)
     and `[0xDFFFC]`; no SD card, MBR, filesystem or checksum access.
   - Hook `0xD5C00..0xD5C2B` writes `0x50000219=0x79`, immediately reads
     `0x50000119`, `AND #0x80`, restores `0xF8`; bit7=0 jumps to `0xE02A0`.
     There is no delay between direction write and read (`RECOVERY-HOOK-DESIGN.md`
     risk 8/17).
   - Possible loader entries without the button: hook false-low bit7 sample,
     bit2=0 at reset, or blank `[0xDFFFC]`. Source/level of bit2 at power-on is
     `[unknown]`.

2. **Loader is FAT12/16/32-only; exFAT makes mount fail into the terminal blink loop.** `[code]`
   - Resident card task: `0x800813D0` -> `0x8008146A`; mount via `0x8008B3AA`.
   - MBR parser `0x800825E6`: checks `55 AA` at `0x1FE`, parses entries at `0x1BE`,
     stores type at `[handle+0x0C]`, start LBA at `[handle+0x10]`.
   - Dispatch table `0x8008BD34`: types `01,04,06,0B,0C,0E,1B,1C,1E` go to
     `0x80082822` (keep LBA); every other type including `0x07` (exFAT) goes to
     `0x80082812`, which sets type=4 and **zeros start LBA**. Thus the 32 MiB
     offset is ignored and LBA 0 (the MBR) is parsed as a FAT BPB.
   - FAT BPB checks (`0x8008ABFA` etc.) return `0x80001006` (e.g. byte at
     `+0x0D` is zero in exFAT VBR). Ten sites return `0x80001006`.
   - `0x80081516..0x8008151E`: `0x80001006` is the only mount error retried once
     (`0x80081540`). Second failure returns `R4=0` (`0x8008154A`) -> task1
     `0x800813E8 CMP #1,R4` fails -> **fast LED-blink loop forever** (delay
     `0x1F4` = 500) at `0x800813EE`; it never calls `0x80081944` to jump to main.
   - Other mount errors (`0x8008151E BNE 0x80081552`) or successful mount go to
     root `R830????.BIN` / `L830????.BIN` search and then `0x80081944` ->
     jump to `[0xDFFFC]` (hook/main). Old FAT32 card therefore exits back to main;
     exFAT card traps the loader.
   - Loader root search checks only those two patterns; Sony dirs, Mac files,
     volume label and `D3200_0104.bin` do not affect mount `[code]`.
   - Main firmware has real exFAT support (`ExFAT_checkBootsector` at `0x25744C`,
     exFAT mount wrapper `0x2571D2`/`0x257276`, exFAT readdir/getVolLabel),
     explaining why the same card records fine once main boots `[code]`.

3. **LED/beep distinction** `[code]`/`[unknown]`
   - Resident loader has no audio/beep code; only LED bit7 of `0x5000010C`.
   - Task1 fast loop 500 ms (failure), slow loop 2000 ms (success), task2 bursts
     ~100 ms + 1 s pause (flash step counter `0x80200038`), persistent until
     battery pull (task1 retry-fail loop).
   - Audible beep implies main firmware `AudioDmaTask` (`0x5C001000`), not loader.

4. **Not the cause (per code):** 32 MiB offset (loader handles 32-bit LBA; type07
   zeroes it anyway), label, Sony/Mac leftovers, 256 GB capacity, 512 B sectors,
   root `D3200_0104.bin`, or any R830/L830 file (none present).
   Safety: never leave `R830????.BIN`/`L830????.BIN` on a card; right-size R830
   would erase/write main without confirmation.

## 3. Encoder tests after BMIN40

All builds on `SPSCP2-MB34` base (BF1A-UV + 147 + 121 + 122) unless noted.

| patch/build | change | result |
|---|---|---|
| id161 `SPSCP2-MB34-TBLH40` | force C755C header byte0 to 40 at `0x14887A1C` | `[camera]` stall immediately: two 0-byte MOVs `126D3200/DSC_1676/1677` (20:15) |
| id165 `STATES1` (PLAY6B) | stop-time dump C7500..C76B3 + C7A80..C7C0F to work+1800 | `[camera]` 836 B, MD5 `7b9bf5b55b33a785473afd84b4c85a32` |
| id165 `STATES1-MB34` | same on MB34 | `[camera]` 836 B, MD5 `9da83ec9fe4e478498338bc9f329e03f` |
| id166 `SPSCP2-MB34-TBLG40` | force C755C group byte0 at `0x1487AA0` to 40 (all groups 0/20/40 -> 40) | `[camera]` finalized `127D3200/DSC_1681.MOV`, 43,433,292 B, 5.38 s, 129 fr, 64.58 Mbps, 1984x1080; tiny 42/129 (32.6%), full avg 484 KB, QP 1x66/51x49 |
| id167 `SPSCP2-MB34-B695C1` | force driver-B 0x014E695C 3000 -> 1 | `[camera]` finalized `DSC_1682.MOV`, 82,093,437 B, 10.14 s, 243 fr, 64.80 Mbps; tiny 95/243 (39.1%), full avg 540 KB, QP 1x110/51x110 |
| id168 `SPSCP2-MB34-BMAX8` | force driver-B 0x014E6968 40 -> 8 | `[camera]` finalized `DSC_1683.MOV`, 37,065,848 B, 4.25 s, 102 fr, 69.7 Mbps; tiny 39/102 (38.2%), full avg 571 KB, QP 1x46/51x45 |
| id155 `SPSCP2-MB34-B96` | budget scale 1000->1500 (96 Mbps) | `[camera]` 0-byte `127D3200/DSC_1684/1685` (21:02) |
| id169 `SPSCP2-MB34-B80` | budget scale 1000->1250 (80 Mbps) | `[camera]` 0-byte `128D3200/DSC_1684/1685` (21:08) -> hard ~64 Mbps ceiling |
| id170 `SPSCP2-MB34-NOSKIP` | skip flag writes `0x148893B9/3D3` LDI #1 -> #0 | old card: unfinalized 13/26 MiB; new card: finalized `102D3200/DSC_1684/1685`, 75-76 Mbps; tiny still 7/33, 5/30 (QP51) |
| ids152+170 `FQP36-NOSKIP` | FQP36 + NOSKIP | new card: unfinalized `102D3200/DSC_1686/1687`; 38/59 frames, tiny 5/20 (QP51/QP36?); old card combo later also unfinalized |
| ids152+170+171 `FQP36-NOSKIP-NOQP51` | also force default QP51 template `0x1488AAC0` 0x33 -> 0x24 (QP36) | old card: unfinalized `129D3200/DSC_1686/1687` (49.4/22.1 MB); raw parse 138 fr tiny 38, 59 fr tiny 12; tiny slice headers changed QP51 -> **QP36** but zero-payload tiny frames persist |

### Live STATES1 dump details

PLAY6B baseline vs MB34:
- `C7514` driver-B config identical: px 1920x1088, MB 120x68.
- `C7B9C+0x18` = 0x78 (120) vs 0x7C (124) — only widened geometry state.
- `C7BF8/BFA/BFC/BFE` = `7,8,15,45` (PLAY6B) vs `1,1,51,45` (MB34).
- `C7AB4+0x25` = 0x10 vs 0x33 (QP51 sentinel); `+0x27/+0x28` = -4/-6 (PLAY6B) vs 0/-2 (MB34).
- `C755C` four records headers `00 07`, `08 10`, `11 18`, `19 21`
  (record[0]&0x3F = 0,8,17,25; b1=7,16,24,33); group first bytes
  `00,14,28` (0,20,40) in all records; varying group stat bytes differ by scene.
- `C750C` = 0x2000 both; `C7B90` skip flag = 0 at stop.

## 4. Code recovery

- Recovered all 17 s02/s03 FF holes + 69 alias windows (364 B) + 21 re-dumped
  dwords (84 B) via HOLES1/2/3 and STATES1/STATES1-MB34; clean binaries and
  disassembly are `evidence/usb/decrypted/s02_clean.bin`, `s03_clean.bin`,
  `s02_clean.asm`, `s03_clean.asm` (no FF holes; no suspicious zero runs in s02).
- Alias corruption pattern in exfil dumps: work offsets `0x240..0x267` (40 B FF),
  `0x1700..0x17C3` (196 B FF), plus 4/12-byte zero windows at
  `0x268/0x280/0x2E0/0x17C4/0x17E0/0x1C88`; safe dump region used
  work+0x1C94..0x1FFF and work+0x1800..0x1B43.
- No hidden encoder quantizer register was found in the recovered holes; code
  contains the known descriptor builder (`0x148B700` area), descriptor submit
  (`0x1481700` area), per-frame RC/job builder (`0x1488A9..0x1488C..`), driver-A
  table writes (`0x1486240` -> 0x014E64A0..), and scheduler/queue code.

## 5. Current understanding / open blockers

- 1984x1080 (124 MB) full frames encode and decode cleanly; finalized clips are
  possible at ~64-70 Mbps, but ~20-40% of frames are tiny zero-payload slices.
- Software rate control sits at QP 1/51 in MB34 live state; forcing descriptor QP
  (FQP19..42) did not change full-frame size; tiny frames persisted even after
  NOSKIP + NOQP51 (only header QP changed 51->36). This points to a downstream /
  encoder-core skip-or-zero-payload mechanism (or another writer), not the
  header QP byte.
- Bitrate target scaling >64 Mbps (80/96/128) is rejected immediately with 0-byte
  MOVs: hard ~64 Mbps validation/cap in the codec/recorder path.
- Old card cannot finalize >~64 Mbps streams (unfinalized `mdat` placeholder);
  new exFAT card can finalize 75-76 Mbps in main firmware but traps the FAT-only
  resident loader when loader is entered.
- Remaining work for all-full 1984x1080:
  1. Prove whether `C7B90` is truly 0 during NOSKIP/NOQP51 runs (build
     STATES1+NOQP51 probe or inspect live state), and find the writer/mechanism
     producing zero-payload QP36 slices.
  2. Find the actual encoder-core quantizer/rate control (driver-B setup
     registers or encoder microcode s06-s08; not yet identified).
  3. If high-bitrate output is usable, resolve new-card loader trap (FAT32/
     cleaner card) or use old card within 64 Mbps.

## 6. Recovery/card fix options (set aside, not implemented)

The recovery/card investigation is paused here; the old 32 GB FAT32 card remains
the safe recording card (finalizes up to ~64 Mbps). Theoretical fixes if revisited:
- Card-side (safest): back up the new 256 GB card and repartition/reformat as
  FAT32 (MBR type `0x0C`, cluster <=32 KiB) so the resident loader can mount it
  and exit via `0x80081944` to main instead of hitting the `0x80001006` blink trap.
- Hook-side (medium risk): add a settling delay / double-sample of bit7 of
  `0x50000119` in the `0xD5C00` hook to prevent false-low buttonless loader entry;
  requires expanding protected hook range and emulator proof.
- Loader-side (higher risk): patch card-task retry-failure path to call
  `0x80081944` instead of entering the fast-blink loop; touches loader/ramcode
  and protected/safety-critical boot paths.
- Raw new-card evidence: MBR type `0x07`, start LBA 65536 (32 MiB), MBR byte
  `0x0D = 0x00`; VBR `EB 76 90 "EXFAT   "`, 512 B sectors/clusters.

## 7. Update 2026-12-29 (supersedes several earlier conclusions)

### 7.1 Bitrate cap was not a hard 64 Mbps limit
- `[camera]` `B80F16` (id 182: scale 1250 + s09 factor `0x20->0x10` at
  `0xAFEC0`) finalized `137D3200/DSC_1691.MOV`: 84,723,519 B, 8.38 s, 201
  frames, 80.85 Mbps, 28.9% tiny, full avg 579 KB. This proved the >64 Mbps
  rejection was a signed 32-bit overflow in s09 `32 * NQ`.
- `[camera]` `B120F16` (id 183) on the exFAT new card finalized
  `102D3200/DSC_1692.MOV`: 21,996,897 B, 1.376 s, 33 frames, 0 tiny,
  **124.9 Mbps** video (127.85 Mbps container). A second clip stopped
  unfinalized at 15.3 MB.
- `[camera]` `B100F16` (id 184) on the old card finalized
  `138D3200/DSC_1695.MOV`: 447,643,542 B, 55.56 s, 1332 frames, 62.9 Mbps
  video, 520/1332 tiny (39.0%). Its frame 1150 (~47.95 s) suddenly became
  overexposed (YAVG 175->204, SATAVG 42->14, end YAVG 234.6/YLOW 191);
  scene/AE vs firmware cause remains `[unknown]`.

### 7.2 Full 256 GB FAT32 card works but boots slowly
- The new 256 GB card was wiped and formatted as one full-capacity FAT32
  partition (MBR type `0x0C`, start LBA 2048, 32 KiB clusters, 7,806,573
  clusters, 255.8 GB, label `NIKON`). Camera accepts it and records; the
  previous exFAT loader blink trap is gone.
- `[code]` Every boot scans all FAT1 **twice**: resident loader `0x8008A66E`
  (~29.8 MiB in 15,248 four-sector reads) and main firmware `0x25E8D6`
  (~29.8 MiB in 1,906 32-sector reads). Metadata/FAT[1]/FSInfo/DCIM cleanup
  does not help; loader rejects clusters >32 KiB (`0x8008B2EE`, error
  `0x80002011`).
- Loader patch is a no-op via normal update (`0xE0000-0xFFFFF` is filler in
  the update image and not programmed); L830 is forbidden. Main-only FSInfo
  fast path (site `0x268460`, cave `0xAA6400`) is emulator-proven but loader
  scan remains. See `docs/CARD-FAT32-BOOT.md`.

### 7.3 Tiny frames are not caused by the s11 skip branch
- `[camera]` QPR4G/QPR5G with SKIPGUARD2 (id 186, guard `0x0148AF50 BNE->BRA`)
  showed ring `skip=0`, yet clips still had tiny 65/66-byte slices; direct
  slice-header parse shows tiny frames carry slice **QP 51** while normal
  frames carry QP 1.
- `[camera]` SKIPGUARD3 (id 188) still had tiny QP51 frames because the
  default template at `0x1488AAC0` also writes QP51. QPR5G ring shows
  `C7B90=1`, `CACC8=1/2`, `C7AD8=0x3300fc` on some normal-path frames.
- `[code]` No readable code builds the 65-byte slice; FR only parses/copies
  encoder-returned NALs.
- `[camera]` `SPSCP2-MB34-NOSKIPALL` (ids 170/186/188/900/901/902/903, MD5
  `5c6aface5ef70b8cdf28258d9f9e2a29`) was flashed: QPR5X ring total 407,
  normal 407, skip 0, last 16 records all `C7B90=0`, descriptor QP 1, no
  QP51; yet clips `108D3200/DSC_1696.MOV` (33 frames, 4 tiny) and
  `DSC_1697.MOV` (403 frames, 154 tiny, ~66.5 Mbps) still had tiny 65/66-byte
  slices, now with slice QP **1**. This exonerates the software skip/QP/
  descriptor path; tiny slices are encoder-core/hardware output under rate
  pressure. See `docs/TINY-FRAME-2026-12-29.md`.

### 7.4 High-bitrate auto-stop / finalization
- `[camera]` High-bitrate clips (>~85-90 Mbps) auto-stop silently after
  ~1-1.4 s, unfinalized, at 64 KiB file-size multiples with last frame
  truncated. PC card write is 43.9 MB/s; camera sustained writer ceiling is
  the likely cause `[inference]`; exact path under investigation.
- `[camera]` QPR5G ring counted 34 encoded frames while two written clips
  contained 20+23=43 frames; mapping/drop point under investigation.

### 7.5 In-camera playback of 1984x1080 clips
- `[camera]` Finalized 124.9 Mbps clip shows thumbnail (embedded JPEG) but
  playback exits after ~1 s with no error. `[code]` Stock whitelist at
  `0x6FB5C-0x6FBC2` accepts only 1920x1080, 1280x720, 640x424, 320x216;
  1984x1080 `tkhd` is rejected before decoder init (exit word stays 0).
- Secondary blockers even if whitelist patched: 3 MiB GOP reader buffer
  (`0x300000`; 4/6 GOPs of the 125 Mbps clip exceed it -> exit 4), missing
  FR display/pool 1984 geometry, and under-declared High@4.1 SPS
  (8432 MBs / 124.9 Mbps; decoder hardware limit `[unknown]`).
  Drafted 20-site playback patch id 107 not yet tested. See
  `docs/PLAYBACK-1984-BLOCKER.md`.

### 7.6 Current working assumptions
- The old 32 GB card remains the safe recovery/recording fallback (root
  B100F16 at last check).
- Full-card FAT32 fast boot is not safely achievable without forbidden loader
  modification; repartitioning to 32 GB (or 64/128 GB) is the safe option.
- Real quantizer, encoder-core/s06-s08 content, writer auto-stop path and
  playback hardware limits remain the main open blockers.

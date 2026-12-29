# In-camera playback of 1984x1080 patched clips (2026-12-29)

Status: root cause of silent playback return identified in firmware; fix design
partially drafted (id 107), hardware decoder acceptance still unknown.

## Observed camera behavior

- `[camera]` Copied finalized clip `DCIM/107D3200/DSC_1699.MOV` (copy of
  `newcard1692.mov`: 1984x1080, 33 frames, High@4.1, 124.9 Mbps, 21,996,897 B)
  to the card. Camera shows its thumbnail, tries to start playback for about
  one second, then returns to the playback screen with no visible error.
- `[code]` Thumbnail is an embedded JPEG (`NCTH`/`NCVW` inside `NCDT`), so it
  bypasses the H.264 decoder and playback validation; it does not prove the
  movie is playable.

## Playback pipeline and rejection points

- `[code]` UI play state `0x5E5EC` -> `0x5EA1A` -> wrapper `0x622A6` ->
  playback core `0x6F4CE`.
- `[code]` `0x6F4CE` opens/probes the MOV (`0x6F986`), then calls the
  resolution whitelist validator `0x6FAB8` at `0x6F54A` BEFORE codec init
  (`0x6FDFA`), reader (`0x70986`) or decoder setup.
- `[code]` Whitelist at `0x6FB5C-0x6FBC2` accepts only:
  - `1920x1080` (`#0x780/#0x438`) mode 0
  - `1280x720` (`#0x500/#0x2D0`) mode 1
  - `640x424` (`#0x280/#0x1A8`) mode 2
  - `320x216` (`#0x140/#0xD8`) mode 3
  - anything else -> `0x6FBC2`: `ERROR## decode: not support image size`,
    returns `0xFF` via `0x6FBD0`; caller closes file. Exit word
    `0x9D29096C` stays 0; logger `0x197C28` is a stub, so nothing is shown.
- `[code]` Width/height come from MOV `tkhd` `+0x80/+0x84`; `DSC_1699` has
  `tkhd`/`avc1` 1984x1080, so it is rejected at `0x6FBC2` before any decoder
  work. Current camera build (`SKIPGUARD3`, later `NOSKIPALL`) has no
  playback-acceptance patch installed.

## Secondary blockers even if the whitelist is patched

- `[code]` GOP byte limit: four reader buffers are `0x300000` bytes (3 MiB)
  each (`0x6E4C2/4D2/4E0/4EE`); fixed checks at `0x70C82/0x70F56/0x71172`,
  dynamic at `0x70B2A/0x70AC8`; exceeding logs `stream size over` and writes
  exit code 4 (`0x70B40/0x70CA2/0x70F76/0x71192`). `DSC_1699` has 6-frame
  GOPs of 1.16 / 3.55 / 4.45 / 4.97 / 4.99 / 2.38 MB; four exceed 3 MiB and
  would fail after the whitelist is fixed. At 6 frames/GOP, ~100 Mbps average
  is the theoretical ceiling before peaks.
- `[code]/[inference]` Id 106/120 geometry patches already set codec geometry
  to 1984, but FR display/raster and the nine-picture pool remain 1920-sized:
  `0x6F0AA/0B2`, `0x72974/97C`, `0x6D6EC/F2/F6`, `0x6D7AC/B2/B6`; pool
  `0x6E5D0` total `0x1AE5000` = 9 x `0x2FD000`; 1984x1088 needs
  `0x316800` per frame and `0x1BCA800` total. A whitelist-only patch would be
  incoherent/risky.
- `[code]` Draft patch id 107 (`Experimental`, 20 sites) is intended to fix
  playback acceptance width (`0x6FB60 0x780->0x7C0`), FR display/helper
  geometry, and nine-picture pool sizes/offsets. It is NOT installed in any
  current test build. Its note warns the drafted whitelist replaces 1920x1080
  with 1984x1080, so stock 1920 clips would no longer match after flashing it.
  It requires ids 103-106 and 100-102, which are present in SKIPGUARD3/derived
  builds.
- `[spec]` SPS is High@4.1 with 124x68 = 8432 MBs (exceeds level 4.1 MaxFS
  8192; level 4.2 MaxFS 8704 fits), and 124.9 Mbps (far above High@4.1/4.2
  MaxBR 62.5 Mbps; level 5.0 needed for bitrate). FR CPU does not parse or
  check `level_idc`/`pic_width_in_mbs_minus1`/crop/refs (avcC reader `0x68B48`
  validates only envelope/lengths); decoder microcode/program is opaque
  (`0xB1400-0xCD224`). Whether the hardware decoder accepts 124 MBs/pitch
  `0x7C0` and how it handles under-declared level is `[unknown]`.
- `[code]` Not the cause: audio (PCM s16le 48 kHz stereo passes checks),
  timescale 24000 (accepted), container/moov completeness, GOP count 6
  (accepted by patches 101/102), `mdat` layout.

## Test plan (controls now on card)

Files in `DCIM/107D3200/`:
- `DSC_1699.MOV` = `newcard1692.mov`, 1984x1080, 124.9 Mbps, High@4.1
  (MD5 `05ea32fdd9908866f75c6edc86765cc2`) - currently fails playback.
- `DSC_1700.MOV` = stock camera clip `DSC_0478.MOV`, 1920x1080 25p,
  20.8 Mbps, High@4.0 (MD5 `268c8c0b035acd8207a063122a2ede11`) - stock
  control; must play with sound.
- `DSC_1701.MOV` = camera-finalized B80F16 clip `b80f16.mov`, 1984x1080
  23.98p, 79 Mbps, High@4.1 (MD5 `2210247418c55be9b50d4c1ab0ca1c11`) -
  tests 1984 width/exact camera stream at lower bitrate. Verify GOP bytes
  < 3 MiB before drawing conclusions; verify SPS/tkhd with ffprobe.

Outcome mapping:
- `DSC_1700` plays and both 1984 clips fail -> confirms 1984 `tkhd`
  whitelist blocker (and/or 1984 decoder limit).
- `DSC_1701` plays, `DSC_1699` fails -> bitrate/GOP-size limit dominates.
- Even stock `DSC_1700` fails -> card/folder/indexing/playback state issue.

### Optional build test (only after controls, needs explicit approval)

- T3 = current base + id 107 (experimental 20-site playback acceptance /
  geometry / pool patch), verify/preflight before flashing, recovery image
  ready. Test `DSC_1701` first (GOPs < 3 MiB); `DSC_1699` should then fail at
  GOP-size check (exit 4) unless buffers are also addressed.
- If decoder produces no pictures (exit 3), try off-card SPS `level_idc`
  4.2/5.0 bump on a copy and/or re-encoded conformant clips (1920x1080
  High@4.0/4.1, 6-frame GOPs < 3 MiB) to separate SPS level / hardware limits.
- `[inference]` A realistic usable 1984x1080 playback clip must keep every
  6-frame GOP under 3 MiB (roughly B80F16-class bitrate with peak checks) until
  GOP buffer limits or decoder limits are proven patchable.

## Validated acceptance builds (agent + lead, 2026-12-29)

- `SPSCP2-MB34-PLAY1984` = base + id107 (ids 8..147 + 107), MD5
  `cdb834222b55d64c806f72b6d6484ab1`, recovery MD5
  `c0a23dd6a65e97bac9ab888612820352`. Gate accepts only 1984x1080;
  geometry/pool 1984 (pool total `0x1BCA800`, slots `i*0x316800`); emulator
  proof: 1984x1080 accept, 1920x1080 reject expected (replaces whitelist),
  GOP checks still reject >0x300000. verify/preflight OK.
- `SPSCP2-MB34-PLAY1984-BOTH` = base + id107 + **id9107** (48-byte cave at
  `0x557680`, gate accepts 1920x1080 OR 1984x1080 into mode 0 while geometry
  stays 1984), MD5 `10b52ccfaca11bda8c2616b80ba26c65`, recovery MD5
  `7ee1308716b82d9b6382f4b88cef6b58`. Intended only for 1984-stream clips
  with 1920 `tkhd` (C1/C2/C3/C11/C13/C16/C17), not stock 1920 streams.
- id107 audit: 20/20 orig bytes match stock+MB34 base, no overlap with 29 base
  patches, 0 protected bytes, CRC/round-trip OK; 33 bytes diff vs base.
- id114 (1984x1116) is NOT coherent on SPSCP2-MB34 (conflicts with P1A ids
  103-106/108/109 and lacks P1B presets); do not use.
- Missing after id107: all 18 `0x300000` GOP buffer/capacity/dynamic/check
  sites (0x6E4C2/4D2/4E0/4EE, 0x67AB8/AC6, 0x6E862, 0x709E6, 0x70AC8,
  0x70C26/82, 0x70DF6, 0x70F56, 0x710A0, 0x71172, 0x730EC, 0x7314C,
  0x73214) must move together; SPS High@4.1 under-declared; decoder 124-MB /
  pitch 0x7C0 acceptance unknown.
- Camera test order: State A (current firmware w/o id107) C0 stock must play;
  C2/C11/C16/C13/C3/C17/C1 test tkhd-1920 1984 streams; State B (PLAY1984)
  C4 -> C6/C7/C8 -> C12 -> C5/C14; optional BOTH cross-checks. Do not treat
  stock 1920 clips failing on PLAY1984 as regression.

## Wave-2 GOP5M buffer expansion + SPS level patches (2026-12-29)

- `[code]/[emulator]` Arena proof (camera snapshot + emulator agree 58/58 words
  of `S=0x9D290288`): region 1 at `0x80000000` (64 MiB) has 4 GOP buffers
  `S+0x14..0x20` 3 MiB each, `[0x9D31EED4]=0x1C3C800`, last alloc ends
  `0x81E3C800`, ~33.8 MiB actually free. A 5 MiB x4 patch moves end to
  `0x8263C800`, still passes 0x4000000.
- `0x6E862` is inside 14 MiB `S+0x100` block (not separate arena), filled to
  `+0xDB9000/0xE00000` (only 0x47000 free); bumping it requires growing block
  14->16 MiB (0x6E5F2, 0x6E94C). `0x67AB8/AC6` have no static caller. Fourth
  check 0x70B20 uses dynamic capacity from 0x70AC8 automatically.
- 5 MiB is max useful: worst GOP 4,989,471 B; 4 MiB too small. Codec base
  `0xC00000` fixed -> last codec address 0x1FFFFFF (6 MiB would reach
  0x23FFFFF). Critical extra site: playback codec stream-window register
  `0x5001415C` immediate at `0x888C0` `0x600000 -> 0xA00000` (2x new span;
  id94 missed this and lost buffers 2/3). Recording window 0x888E2 unchanged.
- Patches added: **9200 GOP5M** (15 sites 0x300000->0x500000:
  0x67AB8,0x67AC6,0x6E4C2,0x6E4D2,0x6E4E0,0x6E4EE,0x709E6,0x70AC8,0x70C26,
  0x70C82,0x70DF6,0x70F56,0x710A0,0x71172 + 0x888C0 0x600000->0xA00000;
  leaves 0x6E862/0x730EC/0x7314C/0x73214 at 3 MiB self-consistent);
  **9201 GOP5M-FULL** (21 sites adds 0x6E862/730EC/7314C/73214 + block grow);
  **9202 SPS42** (`0x4F3BE` ct 65F8->A758, level 4.2);
  **9203 SPS50** (`0x4F3BE` ct 65F8->A6D8, level 5.0, conformant for
  124.9 Mbps).
- Emulator: GOP5M layout buffers 8053C800/80A3C800/80F3C800/8143C800,
  stride 0x500000, region-1 metric 0x243C800, 57 ranges no overlap, logger
  calls 0; checks PASS 3,037,839/4,050,947/4,344,805/4,989,471/0x500000,
  REJECT 0x500001 + cap+1. FULL region-2 metric 0x3DA0800 <= 0x4000000;
  sub-use 0xE19000 <= 0x1000000. Risks: window-register width/2x inferred
  (id95 anomaly could be 23-bit truncation); FULL writes beyond stock region-2
  highest; decoder throughput/level unknown.
- Built/verified (repo verify + preflight OK, standard base):
  - `SPSCP2-MB34-PLAY1984-GOP5M` (base+107+9200) MD5
    `c008f056ca618745f21bcb10faec2e17`, recovery `2ab8400dbc02819226ffa0acc4476897`
  - `SPSCP2-MB34-PLAY1984-GOP5M-FULL` (base+107+9201) MD5
    `1dbc53c94c7d431390d90b0541b3404b`, recovery `b09c214588f9afc45e6d47128a802ec0`
  - `SPSCP2-MB34-PLAY1984-BOTH-GOP5M` (base+107+9107+9200) MD5
    `55b8d42874878b8bafa3ca5062819a12`, recovery `0a4440fec7a55aa908edb500511ae727`
  - `SPSCP2-MB34-PLAY1984-GOP5M-SPS50` (base+107+9200+9203) MD5
    `d05c561ca10c45221ec993d343cfe58c`, recovery `b6a37f8394448d7945166c73301c16c9`
- Camera test order: State A (no id107): C0 must play -> C2/C11/C16 (level) ->
  C13 vs C3/C17 (GOP). State B PLAY1984: C4->C6->C7->C8, C12 (clean 1984
  decoder proof), C5/C14 expect exit4. GOP5M: C4->C12->C14(4.05MB)->
  C5(3.55MB)->C9(lvl42 full)->C10(lvl50 full). BOTH-GOP5M for tkhd-1920 set.
  GOP5M-FULL only if S+0x110/state-8 path needed. SPS50 test fresh 1080p24 +
  720p record/playback; skip if C7/C8 fail.

## Wave-3 decoder/variant analysis (2026-12-29)

- `[code]` Playback uses **variant A only**: FR has one codec-section downloader
  `0x88D7E` with one caller `0x6A092` inside codec init `0x69ED2`; variant
  selector R4 is hard `0` from `0x88CBC` (`0x88D34 LDI #0,R4; RET`). Variant-B
  branch `0x88E9E` (table `0xD31EC`, flash `0xB1400..0xCD224`, s10-s17) is
  unreachable; `0x88F7E`/table C has no callers/pointers. Recording and
  playback load identical variant-A program (s01-s09, same target VAs); no
  separate decoder microcode is loaded for playback.
- `[code]` Variant A is now 93,324/117,660 B (79.3%) exact-decrypted. All
  decrypted A code is encoder/bitstream writer/job dispatch/rate control; no
  SPS/PPS parser, exp-Golomb reader, CABAC/deblock tables or slice-header
  decoder; no literal 8192/8704/22080 comparison in readable code. Decoder is
  fixed-function configured by FR registers, or its logic lives in undecrypted
  A s06 prefix/suffix/s07/s08 (not downloaded B variant).
- `[emulator]` Playback register setup (`0x87CBA/0x87CC0`): `0x50014158 =
  0x0053C800`, `0x5001415C = 0x00600000` stock -> `0x00A00000` with id9200
  (matches 4x5 MiB); `0x50014958/5C` stay 0 in playback. Geometry written to
  `0x500149xx`: `0x50014904=0x1FE000`, `0x50014908=0x2FD000`,
  `0x5001490C=0x0780` stock; **id106 (already in base ids 103-106) patches
  these to 0x20F000/0x316800/0x07C0** — geometry/pitch registers already 1984
  in PLAY1984 builds.
- `[code]/[camera]` SPS writer loads `[constraint,level]` from object +0x1BC
  (`0x1482D72`); patches 9202/9203 replace with `LDI #0x2A/#0x32` at file
  `0x4F3BE` (ct 65F8 -> A758/A6D8), unconditional for all SPS including 720p.
  Recording evidence shows a job ceiling <=8192 MBs (E1904 8092 records;
  B1936 8228 and E1984 8432 stall), no such check in readable code -> hardware
  or undecrypted s06. 124x68=8432 MBs: level 4.1 fails MaxFS 8192; 4.2 fits
  8704; 5.0 (MaxFS 22080, MaxBR 135 Mbps) is fully conformant for 124.9 Mbps.
  If decoder enforces level_idc, 4.2/5.0 needed; if hard 8192 limit is
  level-independent, no SPS level helps.
- Additional built/verified (standard base; verify+preflight OK):
  - `SPSCP2-MB34-PLAY1984-GOP5M-SPS42` (base+107+9200+9202) MD5
    `f130dff9c73499dc744c869b10756857`, recovery
    `fa6d4f266298b3e8556a0fe05cb364eb`
  - `SPSCP2-MB34-PLAY1984-BOTH-GOP5M-SPS50` (base+107+9107+9200+9203) MD5
    `8ff9fce95d9f3c075ea4833f5b172ce3`, recovery
    `3261b3b24df732c8556bc5ef2179c9ed`
- Shortest decoder proof on current build (no id107, id106 present): C0 ->
  C2 (4.1) -> C11 (4.2) -> C16 (5.0), all tkhd 1920/1.16MB GOP/codec geometry
  already 1984. C2 plays => decoder accepts 124x68 at 4.1; C2 fails but
  C11/C16 play => MaxFS enforced; all fail => hard level-independent 8192/1984
  rejection (1984 playback dead unless bypassed). Then C13. Under PLAY1984-GOP5M:
  C4 -> C6 -> C7 -> C8 -> C12 -> C5/C14/C9/C10; SPS50 only if C7/C8 pass.

## Wave-4 playback decoder vs recording core (2026-12-29)

- `[code]` Playback and recording use the **same downloaded variant-A codec
  program**; difference is FR init mode in `0x87CBA` (`0x88734` playback vs
  `0x880B2` recording), work-area bases/offsets, and stream-window register
  banks. Playback writes only 14 regs in `0x500141xx/0x500149xx`
  (`14158=0x0053C800`, `1415C=0x00600000` -> 0xA00000 with id9200;
  `14900..0C` geometry/pitch; `14988/97C`, `14930/34`, `14960/64`, `14980/84`
  work buffers). Recording uses `14958/5C` stream window and different work
  base `0xC2184000`. No hidden decoder register bank in FR code; variant B
  0xB1400-0xCD224 unreachable dead alternate build.
- `[camera]/[code]` Old "8192-MB ceiling" was a **driver-B config guard** on
  `C7514+4` width_mbs/MB count: E1984 (124 MB) and B1936 (121 MB) stall;
  E1904 (119 MB) records; forcing driver-B +4=124 while pixel width 1920
  stalls. UV/SPSCP2-MB34 leave driver-B +4/+5=120x68 and change coded-size
  state elsewhere (id122 `C7B9C+18=124`, id121 MB builder `124/8432`, id147
  SPS 124) and record real 124x68=8432 MB fine. Encoder hardware handles
  124 MB/1984; decoder capability separate unknown.
- `[code]` **Critical candidate correction:** 6-frame/1-chunk clips are
  rejected by the MOV probe before gate/decoder — video track requires sample
  count >=12 (`0x67600`) and chunk count >=2 (`0x676B0`). Invalid old
  candidates: C2, C4, C6, C7, C8, C11, C16 (6 samples/1 chunk). Valid old
  candidates: C0,C1,C3,C5,C9,C10,C12,C13,C14,C15,C17.
- New valid 12-frame/2-chunk candidates in temp
  `%TEMP%/opencode/forensic/candidates_w4/` (README+manifest):
  - `L50_dupGOP_12f_1984_lvl50.MOV` (High@5.0 conformant; GOPs
    1,156,222 B each, ~37 Mbps; MD5 d1b6e57b...) — decisive 124-MB decoder test
  - `L42_..._lvl42.MOV` (MaxFS 8704 fits; MD5 9ceaf7e3...), `L41_..._lvl41.MOV`
    (MaxFS 8192 fails; MD5 4bb0d1ff...), `L40` negative control, L51, plus
    1920-tkhd twins for BOTH build.
  - `D0_stock1657_12f_1984_coded1920.MOV` (120-MB coded camera stream in 1984
    container; MD5 1352ea3c...) — decouples 120-MB decode from 1984 gate/pitch
  - `D0_stock1657_full_1984_coded1920.MOV` (full 189f/32 chunks)
  - `X120..X124` x264 High@5.0 12f/2-chunk width bracket 1920/1936/1952/1968/1984
  - `B50_b80_12f_1984_lvl50.MOV` (b80 12f, GOPs 1.08+3.04 MB <3 MiB, ~66 Mbps)
  - `E4x/E5x_newcard_12f_1984_lvl*.MOV` (real newcard 12f; GOP1 3,548,018 B
    needs GOP5M).
- Ranked hypotheses: H-A level-dependent decoder (4.2/5.0 fixes); H-B decoder
  ignores level and accepts 124 MB/pitch 0x7C0 once gate/GOP/geometry patches
  present (encoder accepts 8432; 11-bit pitch supports 0x7C0); H-C hard
  level-independent <=120 MB/<=8192 MBs or width <=1920 in undecrypted A s06
  or fixed hardware; H-D FR pipeline/pitch mismatch; H-E file-level false
  negatives (6f/1chunk/GOP>3MiB).
- Minimal camera test on **PLAY1984-GOP5M** (`c008f056...`): `L50` -> `L42` ->
  `L41` (optional L40); L50 plays -> 1984 decode works; L42 fails -> need SPS
  5.0 (id9203 for recordings); L50+L42 play, L41 fail -> MaxFS/level 4.1 is
  blocker; L41 plays -> decoder ignores level. Then `D0_12f` (120-MB coded in
  1984 container; if L50 fails but D0 plays -> rejection is specifically
  124-MB SPS/width); then `X124` independent x264 control; only if all fail
  try X120->X123 width bracket. Do NOT use 6-frame candidates; do NOT run
  1984-stream/tkhd1920 files on builds without id107 (id106 geometry 1984 vs
  pool/display 1920 mismatch). Optional end-to-end on
  PLAY1984-GOP5M-SPS50 (d05c561c...) record fresh 1080p24 + 720p, ffprobe SPS
  High@5.0, playback.

## Session E prevalidation correction (Wave 10, 2026-12-29)

- `[computed]` 15 of 27 Wave-4 candidate files have container metadata
  defects (not video payload/tables):
  - all 10 L* files: duplicate `tkhd` track_ID 12012 on video+audio, stale
    tkhd durations 33033/33024 instead of 12012;
  - all 5 X* files: same tkhd defects plus stale `stsd/avc1` entry size 153 vs
    actual 158/162 (colr overread; ffprobe warnings).
  Repaired copies (only 8-9 metadata bytes changed; media unchanged; ffprobe
  0 warnings; full validator pass) are in temp
  `session_e_validation/repaired/`; use `staging_E1.tsv` MD5s, NOT raw W4
  originals / old staging script:
  - L50 repaired `654c9ddc309104acbf736124fdfd9411`
  - L42 repaired `ad9549efb42c920aa3c13007d6fadbf4`
  - L41 repaired `807b257802e81e24b372a096cb619418`
  - L40 repaired `05eb35d97222d973559bcb717e7839d7`
  - X124 repaired `5a4f6e8a39b06f639fbabf96e9ac8fb9`
  - D0_12f original `1352ea3c10a40e2a7b47c8e26d5a4fc0` (clean)
  - B50 original `dcbf9337ad85f1347e2844f8ae437c89` (clean)
- Conformance caveats: L40 fails MaxFS+MaxBR; L41 fails MaxFS only (clean
  discriminator); L42/L50 conformant. E42 fails MaxBR at level 4.2 (not a clean
  level-4.2 positive); E50/E51 conformant. D0 coded 1920 in 1984 container
  (may look scaled); B50 conformant, both GOPs <3 MiB. X* are x264 controls
  (no in-band SPS/PPS); 1920-tkhd twins gate-rejected on PLAY1984 (BOTH only).
- Build audit passed all five PLAY1984/GOP5M/SPS42/SPS50/BOTH builds (31/31
  checks each; id106/107/9200/9107 verified; SPS42/50 only affect newly
  recorded SPS, not existing clips). Analyzer gotchas: use "not tested" with
  space; use "garbled" not "plays garbled"; E5 maps X124 from E1.
- Operator sheet temp `session_e_validation/OPERATOR_SHEET.md`.

Sources: two read-only playback agents (2026-12-29); existing docs
`PLAYBACK-CHAIN-TRACED.md`, `BIGGER-FILE-DESIGN.md`, `bigger-file/3-playback-acceptance.md`,
`PLAYBACK-FIX-DESIGN.md`, `USB-RAM-DIAGNOSTICS.md`.

## Playback fix layered onto known-good WPROBE2-FS3 (2026-12-29)

- `[code]` Built combined known-good writer base + playback fixes (no FS3C/id942
  or other untested caves):
  - `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M` = standard base +
    NOSKIPALL ids 170/186/188/901/902/903 + WPROBE2 id929 + FS3 id928 +
    playback id107 + GOP5M id9200. Image MD5
    `8094df2c87ff8057d7d5024dabf1712b`, recovery
    `3b1b808818d8d8ccc80af2c1cef5c813`.
  - `SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-PLAY1984-GOP5M` = same without id929:
    image `bf3252c9dede14a0dce04809af994e3f`, recovery
    `d171c2ca7b1c9769f2536298fcf51234`.
- `[emulator]/[code]` verify-image ALL CHECKS PASSED (CRCs, 0 unexpected bytes,
  inverse round-trip to stock) and preflash OK for both; no patch overlap.
- Staged on full 256GB card root: `8094df2c...` (recovery on PC only; no
  R830/L830 on card). Intended for playback test of existing finalized 1984
  clips and later Session E repaired clips.

## Wave-15 DEC3: PDEC FR playback diagnostic probe (id9204)

- `[code]/[emulator]` PDEC id9204: 28 hooks, cave 7430 B at mem 0x55F000
  (file 0x51F000, MD5 58a0aa4273824ef5aa83ce0af386fc7e); telemetry FR
  0x9D1A0800 len 0x700 (header, 8-attempt ring, 32-event ring, 32 counters;
  reset per attempt, history preserved). Emulator 182/182 checks OK
  (stock-equivalent replay, success, whitelist reject, MOV probe fail,
  codec-init fail, GOP exit4 stock/9200, exit3, multi-attempt reset).
- `[code]/[emulator]` Repo build
  `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC` (ids NQ+929+928+
  107+9200+9204): image MD5 `630d04184c491eb4a9ab96abeae5f968`, recovery
  `5aeb7668fd21f4946fc5383319c978ed`, verify+preflight OK; probe-only PDEC
  temp image `21cbc7c8e322ff85f52788348f65dfd1`.
- Camera result motivating probe: repaired clips DSC_9001..9007 on combined
  build `8094df2c...` all showed thumbnail then returned after a few seconds
  (all 7 clips validated file-clean by Wave15-CLIPS; D0 coded1920-in-1984
  caveat noted).
- Dump/parse after playback attempt via USB (camera still on, before card
  removal): `UsbRead.exe dump <outdir> 9D1A0800 700`; parser temp
  wave15_dec3/pdec_parse.py; USB fallback pdec_usb_read.py. Stock exit word
  0x9D29096C visible but logger 0x197C28 is empty stub.

## Wave-15 DEC1: CRITICAL correction — playback uses variant B; decoder width guard found (id9210 DECW124)

- `[code]/[emulator]` **Correction: playback loads codec variant B (`0xD31EC`,
  s10-s17), not variant A.** Playback branch sets `[R14-0x10]=1`, and the
  `CALL:D` delay slot at `0x6A094` loads it into `R4` before `0x88D7E`,
  overriding `0x88CBC`'s `R4=0`. Recording uses variant A (`0xD31A4`, s01-s09).
  Confirmed by FR emulator TraceVariant/TraceEntry2/RunVariantB. Earlier
  docs claiming playback uses variant A only were wrong.
- `[code]` Concrete decoder guard in variant-B s15 prefix VA
  `0x0108405E..0x01084C84` (H.264 SPS parser): at `0x01084784`
  `C7 81 LDI:8 #0x78,R1` compares `pic_width_in_mbs_minus1` against 120 MB;
  values >=120 store fatal error 0x215 and reject SPS activation. Level check
  `0x01084134` (#0x28=40) is warning-only 0x1203; height check `0x010847B6`
  (#0x44=68) accepts 1080p. Explains 124-MB 1984 clips failing before decode.
- `[code]/[emulator]` **id9210 DECW124**: single ciphertext byte at block-1
  file offset `0x875BD` `0x19->0x59` (plaintext `C7 81 -> C7 C1`, #0x78->#0x7C
  = 124). Emulator R1=0x78 base vs 0x7C patched.
- `[code]/[emulator]/[camera pending]` Repo builds (verify+preflight OK):
  - `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-DECW124` image MD5
    `acbc508c5647eb1e23283077c41e652b`, recovery
    `c1721b1e77c8cc34c44071d83d29ce1f` (matches agent temp build; staged).
  - `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC-DECW124` (with
    PDEC id9204 diagnostic) image `33dda91ebe8324969ee74a92e7dc8d2c`,
    recovery `af0eae94609dbac9b2f3dcb760352154`.
- Next camera test: flash `acbc508c...`, play DSC_9001 L50 (High@5.0 124 MB)
  first; if it plays, test L42, L41, X124, B50; D0 coded1920-in-1984 remains
  a geometry-mismatch caveat.

## PDEC camera telemetry on PDEC-DECW124 + Wave16 emulator confirmation

- `[camera]` Camera flashed PDEC-DECW124 (`33dda91ebe8324969ee74a92e7dc8d2c`,
  ids NQ+929+928+107+9200+9204+9210). Playback behavior for L50 and existing
  1984 clips: enters play, audio plays, timeline advances, no video picture
  (flickering hourglass), then returns.
- `[camera]` PDEC dump `evidence/usb/pdec_pdec.bin` MD5
  `67c22aaf058e3bbf48839ace25277294` (FR 0x9D1A0800 len 0x700): attempts=2.
  Attempt 1: open=0, MOV probe=0, whitelist=0 (mode 0), codec init=0,
  core_ret=0, then **exit code 3 at site 20 0x7242C** = decode_disp retry count
  over (slow media, log 0xD2444; gave up waiting for next picture / decoder
  not delivering). Attempt 2 all stages RC=0, no exit code written yet.
  Exit word dump `evidence/usb/pdec_exit.bin`.
- `[emulator]` Wave16-EMU: FR chain on L50/L42/L41/D0/X124/B50 for BASE and
  DECW124 passes probe/validator(mode0)/codec init(variant B R4=1)/core(0);
  real variant-B SPS parser with actual SPS: BASE rejects width 123>=120
  (fatal 0x215, warn 0x1203); DECW124 width fatal 0 for all 1984 clips
  (ret 0); D0 and stock C0 (width 119) passed parser even on BASE. GOP real
  slices pass 216/216; C0 rejected by whitelist on BASE/DECW124, accepted on
  BOTH build 55b8d428. D0 failure on camera pre-DECW is therefore NOT the
  width guard; remaining issue is post-SPS decoder/reader/display or hardware.
- Next: Wave15-DEC1b tracing variant-B decoder activation/output/status and
  geometry checks; camera stock control on known-good build without id107
  remains pending.

## Wave-15 DEC1b: variant-B SPS parser full emulation + downstream exit3 analysis

- `[code]/[emulator]` PDEC-DECW124 image 33dda91ebe8324969ee74a92e7dc8d2c
  verified: decrypted diff vs PDEC-only 630d0418 is exactly block-1 offset
  0x875BD 0x19->0x59 (+ CRC bytes); decrypted s15 prefix VA 0x01084784 =
  C7 C1 AA 10 = LDI:8 #0x7C,R1 ; CMP R1,R0 (base C7 81 = #0x78).
- `[emulator]` Real variant-B SPS parser with actual SPS RBSPs: BASE rejects
  L50/L42/L41/X124/B50 with fatal 0x0215, ret FFFFFFFF, no activation; D0/C0
  pass. DECW124: all six + C0 ret 0, no fatal, only warning 0x1203/0x1207
  (non-fatal); activation flag 1, fields match ffmpeg; VUI parsed bit-exactly.
- `[code]` SPS activation writes no HW registers (RAM copies E4040/E9D42); no
  FR-register 0x500149xx or geometry/MaxFS checks in decrypted B beyond SPS
  parser; downstream checks would be in 22,932 B unknown s15 tail/s16/s17 or
  hardware. Decrypted B s11 codec work rings alias 0x82000000+off: request
  +0x000, command ring +0x800/0x8C0, result +0xC00, result rings +0x1380/0x1400,
  status +0x1C80/+0x1C84 (cleared 0x148760A..0x1487630).
- `[camera]` PDEC exit3 site20 at 0x7242C (decode_disp retry over) does not
  distinguish no-submit vs codec-no-result vs PTS drop. D0 passed parser on
  BASE and DECW124, so its camera failure is downstream/non-width; remaining
  hypotheses: H1 downstream/hardware 124-MB cap, H2 FR 1984 geometry/pool/GOP5M
  issue, H3 12f/2-chunk submission issue, H4 PTS mismatch, H5 unknown tail.
- `[code]/[emulator]` Repo build
  `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP5M-DECW124` (known-good base +
  107+9107+9200+9210): image MD5 `49740dfe24f5ef998e64058130f2ac99`,
  recovery `4ee44ea04df675914a4171e05fea9fd6`, verify+preflight OK.
- Proposed controls: known-good `099f992e...` (no id107) with C0 stock + D1
  (1920 tkhd 12f/2chunk); BOTH-GOP5M-DECW124 with C0/D1/D0 and
  L50-1920-tkhd twin 31dfff92a48b7a49c3f5b17101099114 / E50 newcard
  39db54b0518160da7afaa32f16aea2a4; PDEC2 hook spec temp
  wave15_dec1b/W15-DEC1b-REPORT.md.

## Wave-17/18/19/21: playback no-picture root cause = FR display raster 1984 gap; DISP1984 id9211

- `[code]/[emulator]` Root cause (W17-A + W18 independently): id107 sets FR display
  width 1984 (`0x7C0`), but raster dispatch `0x60ED4` only recognizes
  1920/1280/640/320. For 1984 it falls through `0x611CA` with zero raster calls
  while helper returns success -> no picture/no exit code. R1 display width 1920
  drew with green artifacts (stride mismatch vs codec 1984).
- `[code]` 0x60ED4 has three 1984 defects: final gate 0x6114E only 0x780;
  class flag 0x60EEC..0x60EFA treats only 0x780/0x500 as 1080p (1984 takes
  wrong ROI preset branches); centering formula 0x61070/0x610FE gives negative
  d=canvasW-W -> LSR2 mis-round + zero-extended LDUH offset corrupts dest addr.
- `[code]/[emulator]` **DISP1984 id9211**: hooks 0x60EEC (class flag also true
  for 0x7C0), 0x610A4 (1984 uses 1920 dest rect E=48,F=1824,G=26,H=1026;
  16:9 95% scaled rect; other widths original), 0x6114E (final gate accepts
  0x780 or 0x7C0 -> 0x61156); 140-byte cave at 0x55E100. Emulator proof:
  patched 1984 -> 0x6158C with type-4/5 descriptors (stride 1984, W 1984,
  D 1080, base 0x8E000000, UV 0x8E20F000, F 1824, H 1026); stock paths
  unchanged; 4 full draw passes via 0x609BE.
- `[code]/[emulator]/[camera pending]` Repo builds (verify+preflight OK):
  - `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984` (primary, no 9200):
    image `f3b234f9ca9ed27a1156a7cad203d4ec`, recovery
    `245d747578a76130c4eaf6f3a114c355`
  - `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984-PDEC` (with 9204):
    image `3c61e56940cb646021e81d2ac52b2fdc`, recovery
    `0b9ed7a87879e351799b1b9cd48e82ad`
- `[camera]` RAM dumps (W19-RAMDUMP): attempt 8 (1984 12f) had 12 submits,
  valid result records+PTS, display table entry matched, draw returned 0 and
  frame-complete markers written; failure is visible display raster, not
  decoder/result production. W17-B: exit3 uses 96 retries; id9200 window
  23-bit truncation risk unresolved; avoid id9200 for now (all E1 chunks <3MiB).
- Next camera: flash primary DISP1984 f3b234f9; play DSC_9001 (L50 1984 tkhd),
  then DSC_9102/9101 controls, DSC_9103/9104/9105; if still hourglass use
  DISP1984-PDEC 3c61e569 + USB RAM dumps.

## Wave-22 DISPLAY2: coded-1984 vs display width, 107F id9212 fallback

- `[computed]` D0 vs D1 files are byte-identical except one tkhd width byte
  (file 0x357b2e 0xC0=1984 vs 0x80=1920); same mdat/SPS. L50 1984-tkhd vs
  1920-tkhd likewise differ by one byte (0x24c14d).
- `[code]/[emulator]/[camera]` On C0/P3 (107+9107+9210+9211), both 1920-coded
  clips (9101/9102) and 1984-coded clips use mode 0 -> helper returns
  stride=1984,width=1984,height=1080,span=0x20F000 -> same type-4/type-5
  descriptors (only pool slot base differs). Since 9101/9102 play almost
  perfectly, display pipeline accepted W=1984 layer/ROI/scaler; coded-1984
  failure (9001 single frame; 9104 ~1s glitched) is most plausibly
  decoder/decoded-layout side, not 9211/ROI.
- `[unknown]` 9103/D0 anomaly: FR reads tkhd dims only in whitelist; both D0/D1
  then enter mode 0 identically. Retest D0 vs D1 back-to-back on same build.
- `[code]` TftTask Update_Layer1/2/3 only enqueue to per-layer mailbox; no
  FR-side width gate on layer W. 0x1C2F2A/0x1C3056 tables are output formats.
  `0x6158C` UV copy loop1 with stride 0x7440=15x0x7C0 overwrites luma rows
  1073..1087 (visible 1073..1079); stock behavior, possible edge/last-frame
  artifact contributor, not coded-1984-specific.
- `[code]/[emulator]` **107F id9212** = id107 with helper display width
  reverted to 1920: 0x6D6F6/0x6D7B6 9B09/0A 07C0 -> 0780; stride
  0x6D6F2/0x6D7B2 stays 0x7C0; span/pool/codec geometry stay 1984. With stock
  0x60ED4 descriptor type-4 {stride 1984,W 1920,D 1080,F 1824,H 1026}, type-5
  {stride 1984,W/2 960,D/2 540,F/2 912,H 1026}; left crop: pixels visible
  source cols 0..1919 of 1984, rows 0..1079 scaled 0.95 to dest x=48..1871,
  y=26..1051; 3.23% right FOV lost for 1984-coded content.
- `[code]/[emulator]/[camera pending]` Repo builds (verify+preflight OK):
  - F0 `SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-107F` (9212+9107+9210, no
    9211): image `014abaf21e8093fb9f5d9782fd1551d9`, recovery
    `86505561319647f1db47b8cfe97b7db9` (recommended first)
  - F1 `...-107F-DISP1984` (adds 9211): image
    `93ec0f3dbba02d2c7815191235974724`, recovery
    `8d87575ff4e59496662014905194504b`
- Camera matrix on C0 (107+9107+9210+9211, image f3b234f9): 9101/9102
  (tkhd1920/coded1920) play almost perfectly (end purple artifact); 9001
  (1984/1984) single frame+artifacts; 9104 (1920/1984) ~1s glitched; 9103
  (1984/1920) ~1s. RAM after 9101/9104/9103 all complete: 69/12/12 submits,
  valid display table/PTS, draw-success markers, exit0; work_full MD5s
  6550e27c (9101), efc0f02b (9104), cb90ad09 (9103); FR state 8122fc2c,
  e60983d8, 61705150.

## Wave-24 POOLFORMAT: pool layout solved; decoder only writes 120 MB / 30 tiles

- `[computed]` Pool is **64x16 tiled**, not linear: tile 64 B wide x 16 rows
  (1024 B row-major inside tile); offset(y,x)=((y>>4)*31+(x>>6))*1024+
  (y&15)*64+(x&63); luma 68 bands=0x20F000; UV NV12 34 bands=0x107800 at
  slot+0x20F000; slot stride 0x316800.
- `[computed]` D1 working slot2 (after 9102) reconstructed with this mapping is
  byte-exact 100.00% on all active Y/U/V vs ffmpeg D1 display frame9
  (pts 9009). Confirms layout and validates working 1920-coded playback.
- `[computed]` L50/9104 slot2 after F0_SKIPBOTH: rows 0..15 (band0) are real
  L50 picture for cols0..1919, 93.58% exact vs L50 frame9 (rows0..6 100%);
  rows16..47 are newly written corrupt garbage; rows48..63 partially
  overwritten; rows64..1079 and UV rows32..539 are 100% stale D1 frame7 from
  an earlier playback. Tile column 30 (cols1920..1983) luma+UV remains 0xFF
  even in the correctly decoded band0, where L50 source has real picture.
  Decoder wrote only 30 tiles / 120 MB per band (1920 cols), not 31 / 124 MB.
- `[inference]` 124-MB/1984-wide H.264 decode is broken at codec decoder /
  hardware level (max 120 MB / 1920-column width); FR display/raster patches
  cannot fix it. 1920-coded streams in the 1984 container/geometry work nearly
  perfectly. Next: test low-bitrate 1984-coded clips (E50/X124) and width
  bracket X120..X124 to confirm width cutoff; proper firmware should keep
  1920-coded playback-compatible recording or accept 1984 clips only on PC.

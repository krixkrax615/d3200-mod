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

Sources: two read-only playback agents (2026-12-29); existing docs
`PLAYBACK-CHAIN-TRACED.md`, `BIGGER-FILE-DESIGN.md`, `bigger-file/3-playback-acceptance.md`,
`PLAYBACK-FIX-DESIGN.md`, `USB-RAM-DIAGNOSTICS.md`.

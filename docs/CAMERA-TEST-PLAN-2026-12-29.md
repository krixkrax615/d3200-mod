# Wave 5 camera staging kit (read-only repo audit; staging scripts + checklists)

Root: `C:\Users\<user>\AppData\Local\Temp\opencode\wave5_staging\`
Repo: `C:\Users\<user>\Projects\d3200-mod\` (never modified by this kit)

| file | purpose |
|---|---|
| `manifest.json` / `manifest.md` / `manifest.tsv` | canonical builds (patch ids, image MD5, recovery MD5, status, session) + clips + invalid/superseded list |
| `clips.tsv` | playback source/destination/MD5/size |
| `stage-session.ps1` | staging/cleanup for a mounted card (PowerShell; verifies source+dest MD5) |
| `stage-session.sh` | Git Bash wrapper for `stage-session.ps1` (`./stage-session.sh /d q1`) |
| `clip_stats.py` | offline MOV stats: moov, frames/chunks, tkhd/avc1, SPS level/MBs, GOP sizes, tiny count, full-frame avg, Mbps |
| `tools\wprobe_parse_v3.py` | WPROBE1B telemetry parser (event labels fixed; fields at `FR 0xC089D3A0` len `0xE0`) |
| `tools\read_wprobe.ps1` | operator-run USB read `UsbRead.exe dump <out> C089D3A0 E0` + parse |
| `tools\coreq1_camera.py`, `coreq1_decode_work.py`, `coreq1_decrypt.py`, `coreq1_meta.json` | COREQ1 auto-sequence USB driver, decoder, decryptor (copied from `wave3_coreq1`) |
| `_audit.py`, `build_manifest.py` | reproducible audit scripts (not used at camera time) |

All 54 manifest firmware rows were re-hashed from disk, every canonical session build has a matching `firmware/recovery/<build>-main-program.bin`, and all session builds pass `tools/preflight.py` (`hook intact, checksum right, protected areas stock`). No missing/mismatched canonical binary found. `BUDGET48` = alias of `B48` (same MD5 `4ea45646...`). Details and invalid/superseded list: `manifest.md`.

## Non-negotiable card / flash rules

- **Only** `D3200_0104.bin` at card root as the update image; **only** `R8300000.BIN` as recovery. Root update pattern is `D3200???.BIN`; never leave a second `D3200*.BIN` at root. Recovery is `firmware/recovery/<build>-main-program.bin` (13,107,200 B). Never create or boot with `L830????.BIN` (rewrites resident loader, unrecoverable by R830/normal update). Script refuses to stage if any `L830*.BIN` exists; `-Stage cleanup` removes it.
- **After every successful test/flash sequence: cleanup** — removes `D3200_0104.bin`, `R8300000.BIN`, any stray `L830*.BIN`, and staged clips whose MD5 still matches. Repo recovery images are never deleted. Never leave R830/L830 on the card.
- Playback clips: `DCIM/107D3200/DSC_1699.MOV`, `DSC_1700.MOV`, `DSC_1701.MOV` for Session 1 controls (doc names); all other candidates go to a dedicated `DCIM/199D3200/DSC_9001..90xx.MOV`. Names are 8.3-compatible uppercase `DSC_####.MOV`; each folder holds <10 staged files (no 65k entry, no LFN weirdness, no `._*`/`.DS_Store`). Script auto-advances `DSC_90xx` numbers on collision; controls require `-Force` to overwrite a differing file.
- **Capacity/boot:** full 256 GB FAT32 card (32 KiB clusters) works but boots slowly because resident loader + main firmware scan all ~60,989 FAT1 sectors (~8x a 32 GB card; `docs/CARD-FAT32-BOOT.md`). Use the **old 32 GB card** for fast iterative Session 3/4/5 sweeps (unless testing boot/card write). Use the **full 256 GB FAT32 card** for Session 2 writer control runs (that is the card under test). A nearly full card (old 32 GB had 955 MB free) confounds media-size shortage; keep >1.5 GB free for recording sessions. Script warns on >64 GB FAT32 and <1.5 GB free. Optional: 32 GiB first FAT32 partition (32 KiB clusters) + id940 MAINFSINFO.
- USB reads only with `tools/usb-read/UsbRead.exe dump ...` (0xFC01/0xFE34/0xFC02) or `coreq1_camera.py` (adds only FD31 RAM request write + FB31 arm for COREQ1); never any flash/settings-write command. Battery full, USB disconnected for flashes.
- Do not combine probe work areas: WPROBE1B `920` and QPR5X/COREQ1-class probes share `work+0x1BA0`; use only the builds as built below.

## Quick start (PowerShell; from the kit dir)

```powershell
$S = 'C:\Users\<user>\AppData\Local\Temp\opencode\wave5_staging'
Set-Location $S
# 1) controls, NO flash (current firmware, must not be a PLAY1984-family build)
.\stage-session.ps1 -Mount D:\ -Stage playback-controls
# 2) writer telemetry flash
.\stage-session.ps1 -Mount D:\ -Stage writer-telemetry
# 3) COREQ1 flash
.\stage-session.ps1 -Mount D:\ -Stage coreq1
# 4) quantizer one flash at a time (q1..q16; mapping below)
.\stage-session.ps1 -Mount D:\ -Stage q1
# 5) guarded playback build
.\stage-session.ps1 -Mount D:\ -Stage playback-gop5m
# after test:
.\stage-session.ps1 -Mount D:\ -Stage cleanup
```

`-DryRun` prints intended copies; `-Force` allows replacing differing control clips. Git Bash: `./stage-session.sh /d playback-controls` (or `/d` path; wrapper converts with `cygpath`).

---

## Master decision tree (minimal flashes)

```
S1 playback-controls (0 flash, current firmware)
  DSC_1700 stock must play with sound.
    fails -> stop: card/folder/indexing issue, fix before any playback build.
  DSC_1699 (newcard 124.9M) and DSC_1701 (b80f16 79M) expected fail (1984 tkhd whitelist).
    either plays -> record; current firmware already has acceptance patch, S1 baseline invalid.
  -> if you will test playback builds, proceed S5 (1 flash PLAY1984-GOP5M); else S2.

S2 writer (256 GB full FAT32 card, same scene as old-card baseline; 2-4 flashes)
  S2a WPROBE1B: record ~8-10 s, stop, USB dump FR 0xC089D3A0 E0, parse --stop 2
    finalize_calls=0 -> hang/no 0x66290: stop, capture clip + report.
    final_state=3 normal=1 -> normal finalize entered: inspect clip moov; if finalized, problem did not reproduce -> repeat once.
    final_state=4 fatal=1 -> classify triggers:
       media_fail/audio/free_le0.. -> card/FS supply or media-size; free space / old 32GB / repartition first.
       slow_media/free<=2 only, evt800=0 -> S2c WPROBE1B-STOP4 (flash)
       evt800>0 (watchdog beat slow-stop) -> S2c STOP4 still worth one try; if fails do NOT FINAL4 blindly.
       evt1000 force-stop without slow trigger -> classify via clip; stop.
  S2b B80F16 control (flash): same scene/card
    finalizes several seconds ~80M -> full FAT32 sustains ~10 MB/s; >85-100M failures are bitrate/recorder ceiling.
    stops ~1 s / 5-7 slots unfinalized -> card/FS sustained write limiting.
  S2c WPROBE1B-STOP4 (only if S2a/S2b point to slow-media): parse --stop 4
    SUCCESS: free_le4_count>0, min_free<=4, free_le1=0, free_le0=0, evt800=0,
             finalize_calls=1, final_state=3, normal_finalize_count=1, fatal=0, AND clip has valid moov.
    then S2d NOSKIPALL-FULL-STOP4 (flash): verify finalized moov + playable clip.
    then optional S2e NOSKIPALL-NOQPR control (flash) to isolate QPR5X.
    fail (final_state=4 evt800>0) -> stop; no FINAL4; report telemetry.

S3 COREQ1 (1 flash; old 32GB card preferred)
  auto-sequence 26 short clips -> decode -> if valid mixed chunks: decrypt/reconstruct A s06/s07/s08; done.
  all-zero/all-FF with valid control canaries -> retry hooks masks B(2)->D(8)->A(1)->C(4) or live-dump;
  all blank -> second-core window gated/unreadable at s11; stop and report.

S4 quantizer (old 32GB card; 1 flash per variable; early stop)
  q1 961 ALL255 -> positive? confirm/repeat then done (builder path active).
      null -> q2 962 ALL1 -> positive? confirm, done; abort if >70 Mbps/stall.
      both null -> builder path inactive: skip 960/971/972/917/933.
  q4 916 FORCE51 -> q5 930 FORCE1: positive? confirm; both null -> clamp inactive.
  q6 963 POS50 -> q7 964 NEG50: positive? confirm with 931/934/935/967; both null -> updater inactive.
  only if all six functional blocks null (963/964 included):
      q9 173 RC6970_0 -> q10 160 BMIN40 -> q11 172 S3B0 -> q12 176 D80_ALL0 -> q13 179 B48 -> q14/15 low-pri 175/174 -> q16 177 QTBLX2 (already weak/negative).
  if all null -> helpers not active payload quantizer; pivot to live A s06 prefix / encoder core (COREQ1 output).
  (q3 960 ALL16, q8 933 CAP16 are conditional only if 961/962 ambiguous.)

S5 guarded playback (only after S1 controls; 1 flash PLAY1984-GOP5M)
  L50 (DSC_9001) plays? -> 1984 decode/pipeline works.
      yes -> L42 (9002) -> L41 (9003) -> L40 (9004) level decision; D0 (9005); X124 (9006); B50 (9007); optional SP50 fresh record.
      no  -> D0 plays? yes => 124-MB SPS/width specifically rejected; no => suspect 1984 geometry/pitch/display or decoder cap.
              X124 plays? x264 wrapper works, camera 124MB path still fails -> width/level; if all fail -> stage playback-deep (X120..X123) bracket.
  SPS50 optional only if L42/L50 play and needed for recordings (flash PLAY1984-GOP5M-SPS50; fresh 1080p24 + 720p record/playback, verify SPS High@5.0 and 720p side effect).
  BOTH-GOP5M only for 1984-stream clips with 1920 tkhd (never stock 1920 streams).

S6 boot (optional)
  S6a MAINFSINFO (1 flash) on full 256 GB FAT32: measure boot vs baseline, record/playback unaffected.
  S6b NOSKIPALL-MAINFSINFO only after S6a validated.
```

---

## Session 1 — playback controls on current firmware (NO flash)

Stage: `.\stage-session.ps1 -Mount D:\ -Stage playback-controls` (writes `DCIM/107D3200/`, creates folder if missing). Requires current firmware not PLAY1984-family (no id107); otherwise use a baseline build first.

| card file | source | MD5 | key facts |
|---|---|---|---|
| `DCIM/107D3200/DSC_1700.MOV` | repo `evidence/clip-backup-20261224-1451/DSC_0478.MOV` | `268c8c0b035acd8207a063122a2ede11` | stock 1920x1080 25p 20.87 Mbps High@4.0, 69f, 2.76 s |
| `DCIM/107D3200/DSC_1699.MOV` | temp `opencode\newcard1692.mov` | `05ea32fdd9908866f75c6edc86765cc2` | 1984x1080 33f 124.91 Mbps High@4.1, 4 GOPs >3 MiB |
| `DCIM/107D3200/DSC_1701.MOV` | temp `opencode\b80f16.mov` | `2210247418c55be9b50d4c1ab0ca1c11` | camera-finalized B80F16, 1984x1080 23.98p 79.07 Mbps High@4.1, 201f, 8.383 s, 28.9% tiny, 16 GOPs >3 MiB |

Steps: power on in playback, play `DSC_1700` first with sound; then `DSC_1699`; then `DSC_1701`. No USB needed. Optional: after a failed 1984 attempt, `UsbRead.exe read <folder>` captures playback exit state (stock tool) — only if useful.
Outcomes: `DSC_1700` must play with sound. `DSC_1699`/`DSC_1701` are expected to return to playback screen after ~1 s (whitelist rejection at `0x6FBC2`, silent). If `DSC_1700` fails -> stop (card/folder/indexing/playback state). If either 1984 clip plays on current build -> record this; current build is not a clean State A baseline. Cleanup clips before flashing (cleanup removes them; they are staged MD5-matched).

## Session 2 — writer telemetry + B80F16 control (min 2 flashes, max 4-5)

Use full 256 GB FAT32 card (card under test), same scene/settings as old-card B80F16 baseline (80.85 Mbps, 8.38 s finalized on old 32 GB card). Free >1.5 GB; USB cable handy. Record 1080p24 ~8-10 s, stop normally, wait for camera idle.

### 2a WPROBE1B (flash #1)
Stage: `.\stage-session.ps1 -Mount D:\ -Stage writer-telemetry` -> `D3200_0104.bin` MD5 `c6ea06c4d609e854275bd81eb1b826a5`, `R8300000.BIN` MD5 `53232b1b32a2123f731b17e0a554e428`.
Flash from camera menu (full battery); confirm version/boot; record same scene ~8-10 s; stop normally. Copy resulting camera clip(s) to PC for `clip_stats.py`.
**Before power-off** connect USB and read telemetry (camera on, idle after stop):
```powershell
& "$S\tools\read_wprobe.ps1" -Stop 2
# equivalent raw command:
& 'C:\Users\<user>\Projects\d3200-mod\tools\usb-read\UsbRead.exe' dump "$S\captures" C089D3A0 E0
python "$S\tools\wprobe_parse_v3.py" "$S\captures\<newest>-C089D3A0-E0.bin" --stop 2
```
Raw dump must be 0xE0 bytes; magic `WPR1` (`0x57505231`); if bad magic -> probe did not run/wrong range. Fields: `free_checks,last_free,min_free,slow_pool_count_le2,media_fail_count,ev48_count,outer/inner_evt_800,evt_1000,finalize_calls,final_state,normal_finalize_count,fatal_finalize_count,free_le4_count,free_le3_count,free_le1_count,free_le0_count,outcome,triggers_seen`.
Decision (v3 labels: 0x800 = watchdog, 0x1000 = force-stop):
- `finalize_calls=0` -> NO_FINALIZE_CALL (hang/block or stop not seen): stop, keep clip + JSON.
- `final_state !=4` and `normal_finalize_count>=1` -> normal moov path entered; check clip `moov_present=true` with `clip_stats.py`; if unfinalized despite normal entry, repeat once then report.
- `final_state==4` (`FATAL_STATE4`) -> read `triggers_seen`:
  - `slow_media_pool_le2` / `free_le1_count>0` / `free_le0_count>0` and no `evt37_bit800_watchdog`: proceed 2b then 2c.
  - `media_size_shortage` / `audio_buffer_full_or_overlap`: card space/media-size path; free card / old 32GB; fix before STOP4.
  - `evt37_bit800_watchdog`: watchdog set; STOP4 buys drain time only; one 2c try allowed, if 2c also state4/watchdog -> stop (no FINAL4).
  - `evt37_bit1000_force_stop` without slow trigger: classify from clip/fields; stop unless slow trigger also present.

### 2b B80F16 control (flash #2)
Stage: `.\stage-session.ps1 -Mount D:\ -Stage writer-control` -> `D3200_0104.bin` MD5 `8c36682f86726a752c1eacd62e85baf3`, `R8300000.BIN` MD5 `9f37c7a47ff23a26601764f0711784a4`.
Flash; same full card, same scene; record ~8-10 s; stop; copy clips to PC:
```powershell
python "$S\clip_stats.py" "D:\DCIM\<roll>\DSC_xxxx.MOV" --json
```
Interpret `moov_present`, `duration_s`, `bitrate_mbps`, `tiny_pct`, `frames`, `gop_max`.
- Finalizes several seconds (~8 s, ~80 Mbps, moov true) -> full FAT32 sustains ~10 MB/s; >85-100 Mbps failures are bitrate/recorder-buffer/codec ceiling, not card.
- Stops ~1 s / 5-7 slots unfinalized (size multiple of 0x1A0000=1,703,936 B, no moov) -> full-FAT32 sustained write is limiting -> STOP4 branch / old 32GB card / repartition.

### 2c WPROBE1B-STOP4 (conditional, flash #3)
Stage only if 2a/2b indicate slow-media/pool exhaustion: `.\stage-session.ps1 -Mount D:\ -Stage writer-stop4` -> MD5 `2df7d618b56c68bad7b82eab5f590028`, recovery `d3741ab81e05adeb444d4f38e422cd51`. Record same scene; read telemetry and parse with `-Stop 4` / `wprobe_parse_v3.py <dump> --stop 4`.
**Success criteria (all):** `free_le4_count>0`, `min_free<=4`, `free_le1_count=0`, `free_le0_count=0`, `evt800=0` (outer+inner), `finalize_calls=1`, `final_state=3`, `normal_finalize_count=1`, `fatal_finalize_count=0`, and resulting clip valid moov (playable/`clip_stats moov_present=true`).
If `final_state=4` with `evt800>0`: watchdog beat STOP4 -> stop (do not flash FINAL4 blindly). If `free_le1/0>0`: pool drained; STOP3 (`writer-stop3`, parse `--stop 3`) is the earlier-stop alternate only.

### 2d NOSKIPALL-FULL-STOP4 (after 2c success, flash #4)
Stage: `.\stage-session.ps1 -Mount D:\ -Stage writer-full-stop4` -> MD5 `6b08c3e8c6b05e98fb0ff2d8c11e1265`, recovery `86e7c1e6524112a0e299f79ba9317f2e`. Same scene; record; verify finalized moov, duration, playable clip. This includes id900 (QPR5X); **do not** parse its work area with `wprobe_parse_v3` (not WPROBE format).

### 2e NOSKIPALL-NOQPR control (optional, flash #5)
Stage `writer-noqpr` -> MD5 `179a72d8c26cd4ad6b6e29399e409197`, recovery `bed90d237f93b0b5d7eaa1f5c0e410e8`. Only to isolate whether QPR5X/id900 changes timing versus NOSKIPALL-FULL-STOP4.

Cleanup after writer tests. Keep telemetry dumps + parsed JSON + clips on PC.

## Session 3 — COREQ1 live second-core dump (1 flash)

Use old 32 GB card (fast boot), >1.5 GB free. Stage: `.\stage-session.ps1 -Mount D:\ -Stage coreq1` -> `D3200_0104.bin` MD5 `88c7599f1f06db4b894fe97fb975c616`, `R8300000.BIN` MD5 `86a3197018e69609b40631524f510943`.
Flash; boot; 1080p24 mode. USB precheck (from kit):
```powershell
python "$S\tools\coreq1_camera.py" status
python "$S\tools\coreq1_camera.py" list-entries       # 26 auto entries: 0..19 A s06 prefix (19 is 704 B), 20..21 A s06 suffix (1116+76 B), 22 s07, 23 s08, 24 low F5D74, 25 low E5D92
```
Optional single request smoke test: `reset-auto --hooks 0`, then auto. Main run (interactive; for each prompt record ~0.5-1 s = 10+ frames at 1080p24, stop, wait camera idle, press Enter):
```powershell
python "$S\tools\coreq1_camera.py" auto-sequence --out "$S\captures\coreq1_auto" --count 26 --reset-first --retry-blank 1
```
Script reads meta at `FR 0xC089BB00` len 0x100 and work at `FR 0xC089D3A0` len 0x460. Per clip checks marker `CQRC`, status magic `CQST`, seq/result=0, control canaries `st_ctrl_cave=0x17001701`, `st_ctrl_frame=0x9BCF13FC`; classifies chunk mixed vs all-zero/all-FF. If blank, it rewinds auto index and suggests hooks mask: B=2 (normal), D=8 (desc), A=1, C=4, or `live-dump`.
After 26 (or as many as collected) decode/reconstruct:
```powershell
python "$S\tools\coreq1_decode_work.py" --auto-dir "$S\captures\coreq1_auto" --out "$S\captures\coreq1_decoded"
python "$S\tools\coreq1_decrypt.py" --a-prefix "$S\captures\coreq1_decoded\A_s06_prefix_01080000_21908.bin" --out "$S\captures\coreq1_decrypted"
```
Expected/decision:
- Chunks `mixed` + control ok -> decode coverage 6 canonical ranges; A s06 prefix 21,908 B (20 chunks) + suffix 1,192 + s07 208 + s08 1,024 (+ optional low); decrypt/reconstruct yields A s06 full. Success -> stop, report reconstructed files/MD5.
- All-zero or all-FF with valid controls -> window gated at that hook/timing: try hooks B(2)->D(8)->A(1)->C(4) (`reset-auto --hooks <mask>` then rerun) or `live-dump --out ... --count 26` during one long recording if FD31 works during record; if all blank right across hooks -> second-core window unreadable at s11; stop and report (fallback thinking: s03/s09/load timing, not stop-time).
- Marker/status mismatch: no auto entry consumed; script offers retry/rewind; verify auto state via `status`, re-run `reset-auto`.
No QPR6COREVIS flash: id904 is superseded by COREQ1.

## Session 4 — quantizer single-variable sweep (1 flash per step; early stop)

Use old 32 GB card. Same scene/lighting/1080p24; ~5-8 s clips. Every build is standard MB34 base + exactly one variable id; recovery file is in manifest. Baseline: if no same-base MB34 clip exists, stage `baseline` (flash MB34) once and record; otherwise compare to existing same-base baseline (full-frame avg ~500-550 KB, tiny ~29% at ~80 Mbps class). For each step:
```powershell
.\stage-session.ps1 -Mount D:\ -Stage qN          # or: -Stage quant -Key aqscale-all255
# flash from menu; record 5-8 s; stop; copy clip to PC; then:
python "$S\clip_stats.py" "<clip.MOV>" --json
```
Positive/repeatable = >25% shift in `full_frame_avg` or >10-15 pt shift in `tiny_pct`/bitrate direction consistent with the variable, repeatable on a second clip. Else null.

| step | key / build | id | image MD5 | recovery MD5 | expected if active |
|---|---|---|---|---|---|
| q1 | `aqscale-all255` 961 | 961 | `b61f90870ec4ceca016b0e8f500cd1a9` | `7f9d7de0c113f0da59130ddbc855a30e` | coarser scaling list -> smaller full frames / more tiny |
| q2 | `aqscale-all1` 962 | 962 | `a24379b9c6f250a7488698af66bea55e` | `5666671f75228b1a0c2f570c2f605a3b` | finer -> larger frames / higher Mbps; abort if >~70 Mbps/stall |
| q3 | `aqscale-all16` 960 | 960 | `6bc7b42c619bcf42c8be11962b2f95d9` | `d1eb1c3a3de9675e4efd3d1c3e5d2674` | conditional only if q1/q2 ambiguous |
| q4 | `aqclamp-force51-v2` 916 | 916 | `c99da99af4d97e2d1bd3c73d75e63c10` | `365ee69f69c0ac337d59d1125bfb64be` | clamp=51 -> sharp size drop if active payload QP |
| q5 | `aqclamp-force1-v2` 930 | 930 | `4b874b5e3ed38b6f8134f0372290d15f` | `293229429546c94d8dc362c11987eaae` | clamp=1 -> larger / stall risk |
| q6 | `aqdelta-pos50` 963 | 963 | `533e74830305ab20fac44930bc043517` | `606c94eb103404cf88e0369dd751bbbb` | updater +50 -> quality/rate step (direction observed) |
| q7 | `aqdelta-neg50` 964 | 964 | `a8e42a5a6f803cceb7233c367456d2da` | `62e8020e9b6720173cb58286534573d7` | updater -50 -> opposite |
| q8 | `aqscale-cap16` 933 | 933 | `8cf3c51a9f9a764e1dbb628cf647332a` | `ff8ccb9b9b4d76f35b2c9301070ef3a1` | conditional after q1/q2 |
| q9 | `rc6970-0` 173 | 173 | `fe8b920b31bdff5480e3fa21696705f2` | `c677dba8d8e5286308dddfddb4da7d7e` | driver-B fallback #1 |
| q10 | `bmin40` 160 | 160 | `2b03eceab33d08a33e6740a0d5ff2781` | `83b5d1a16552d9d0246cbb2c8518d1e2` | fallback #2 (prior captures weak/null) |
| q11 | `s3b0` 172 | 172 | `952e94eb338743555d4834d697f33537` | `f870f7862a97736409b3bcd966da7ccb` | fallback #3 |
| q12 | `d80-all0` 176 | 176 | `eff7c30b90a90071ad24d577165cc179` | `f8de26ee5d866c223cae9e0a844b7557` | fallback #4 (no prior capture) |
| q13 | `b48` 179 (BUDGET48) | 179 | `4ea45646ea686ee80b65afa06756af5c` | `fbf9a359c0d8f6ae3b2d4168ec1bf43c` | fallback #5 (prior unfinalized) |
| q14 | `drv6884-28` 175 | 175 | `c917ea23e54a1390f0767dfef20ff8ba` | `0e1a8d1ce44175c9eb2dbc95d7bcdbfb` | low-priority driver-B |
| q15 | `drv6904-28` 174 | 174 | `d5c5394626f216b20c7f99cfc8f4230b` | `fe11a37c43f27a7ed39e7ab30e35d8ee` | low-priority (earlier negative) |
| q16 | `qtblx2` 177 | 177 | `33fc152164c4e1996f891eeed6f8e7bd` | `8b435603ad6c3aefa43ba11875cc46f5` | low-priority (qtablex2.mov already weak/negative) |

Alternates (not in minimal plan; stage with `-Stage quant -Key <key>`): `aqscale-cap64` 917, `aqclamp-force40-v2` 915, `aqclamp-force20-v2` 918, `aqdelta-zero` 931, `aqdelta-pos8` 934, `aqdelta-neg8` 935, `aqsel1-zero` 932, `aqsel1-pos10` 965, `aqsel1-neg10` 966, `aqsel2-zero` 919, `aqsel2-pos10` 967, `aqsel2-max255` 968, `aqbr-b129` 969, `aqbr-b12a` 970, `aqscale-slopebase` 971, `aqscale-t1-to-t2` 972.

Decision logic: q1 positive -> confirm with second clip, done (builder path active). q1 null -> q2; q2 positive -> confirm, done; q2 null -> builder path inactive, skip q3/q8/q16 and skip all builder alternates. q4 then q5: positive -> confirm; both null -> clamp inactive. q6 then q7: positive -> confirm with 931/934/935 or 967; both null -> updater inactive. Do **not** run q9-q16 unless q1,q2,q4,q5,q6,q7 are all null. If all null: recovered helpers are not the active payload quantizer -> pivot to live A s06 prefix / encoder-core dump (COREQ1 id905, or temp COREQ2 wave5 builds only with lead approval — see manifest.md). Flash count: minimum 2 (q1,q2 if positive and stop) to 11-16 worst case; usually 4-7.

## Session 5 — guarded 1984 playback (after S1; 1 flash + optional SPS50)

Stage: `.\stage-session.ps1 -Mount D:\ -Stage playback-gop5m` -> `D3200_0104.bin` MD5 `c008f056ca618745f21bcb10faec2e17` (PLAY1984-GOP5M, id107+9200), recovery `2ab8400dbc02819226ffa0acc4476897`; copies 7 clips to `DCIM/199D3200/DSC_9001..9007.MOV` (verify mapping in stage output; collision auto-advances).

| dest | clip | MD5 | role |
|---|---|---|---|
| `DSC_9001.MOV` | `L50_dupGOP_12f_1984_lvl50.MOV` | `d1b6e57bdf8e10e15acdaa7f84ff7808` | decisive 124-MB High@5.0, 12f/2 chunks, GOPs 1.156 MB, ~37 Mbps |
| `DSC_9002.MOV` | `L42_dupGOP_12f_1984_lvl42.MOV` | `9ceaf7e3409df07b4c477a8662809225` | level 4.2 conformant (8704 MaxFS) |
| `DSC_9003.MOV` | `L41_dupGOP_12f_1984_lvl41.MOV` | `4bb0d1ff8342a906e1b2863074f2d4f4` | level 4.1 (MaxFS 8192 fails for 8432) |
| `DSC_9004.MOV` | `L40_dupGOP_12f_1984_lvl40.MOV` | `b4104f5fb49c851666598c3ae18de42a` | negative level control |
| `DSC_9005.MOV` | `D0_stock1657_12f_1984_coded1920.MOV` | `1352ea3c10a40e2a7b47c8e26d5a4fc0` | 120-MB coded camera stream in 1984 container |
| `DSC_9006.MOV` | `X124_x264_1984_lvl50.MOV` | `3e53562e8a229d7febdfa31ed5e8c3b3` | independent x264 124-MB control |
| `DSC_9007.MOV` | `B50_b80_12f_1984_lvl50.MOV` | `dcbf9337ad85f1347e2844f8ae437c89` | b80 12f, GOPs 1.08+3.04 MB (<3MiB), lvl50, ~66 Mbps |

Flash; boot; in playback try in order: 9001 (L50) -> 9002 (L42) -> 9003 (L41) -> 9004 (L40). Decision:
- L50 plays -> decoder accepts 124 MB/pitch 0x7C0 and 1984 geometry/pool/display. Then level sweep: L42 plays & L41 fails -> MaxFS/level 4.1 is blocker, use SPS42/50 for recordings; L42 fails -> need level 5.0 (SPS50 id9203); L41 plays -> decoder ignores level_idc; then D0 (9005), X124 (9006), B50 (9007).
- L50 fails, D0 (9005) plays (120 MB coded in 1984 container) -> rejection is specifically 124-MB SPS/width (or 124-MB decoder limit) not 1984 geometry.
- L50+D0 fail -> suspect 1984 geometry/display/pitch path or hard decoder cap; try X124 (x264 wrapper control); if X124 also fails, stage `playback-deep` (no flash) -> `X120..X123` (`DSC_9020..9023` assigned by script) and test in order to bracket width; E42/E50 (`DSC_9017/18` newcard 12f lvl42/50 with 2nd GOP 3.55 MB) only on GOP5M.
- X124 plays but L50 fails -> x264-wrapped difference not relevant to camera-recorded clips; rely on E42/E50/D0.
- Optional end-to-end: `.\stage-session.ps1 -Mount D:\ -Stage playback-sps50` -> MD5 `d05c561ca10c45221ec993d343cfe58c`, recovery `b6a37f8394448d7945166c73301c16c9`; record fresh 1080p24 + 720p, verify SPS High@5.0 124 MB via `clip_stats.py`, play back; check 720p side effect. Only if L50/L42 play.
- Optional BOTH path: `.\stage-session.ps1 -Mount D:\ -Stage playback-both` -> MD5 `55b8d42874878b8bafa3ca5062819a12`, clips `DSC_9011..9016` (L50/L42/L41 1920-tkhd twins, D1, B50-1920, E50-1920). Only for 1984-stream clips whose tkhd is 1920; never stock 1920 streams. Do not run 1984-stream/tkhd-1920 clips on builds without id107.
- Old `forensic/candidates/` 6f/1-chunk files (C2,C4,C6,C7,C8,C11,C16) are invalid before gate/decoder; never stage them. PLAY1984/PLAY1984-BOTH (without GOP5M) are superseded for these candidates.

## Session 6 — optional boot fast path (id940)

- `.\stage-session.ps1 -Mount D:\ -Stage boot-mainfsinfo` -> `D3200_0104.bin` MD5 `a9f2490bae898da35aff532f41d2c8e4`, recovery `e559c0abe4f67b3c22d88ef72c2a6184`. Use full 256 GB FAT32 card (32 KiB clusters), valid FSInfo. Flash; time power-on to ready; verify record/playback unchanged. Expect shorter boot (main scan ~29.8 MiB/1906 reads removed; loader scan remains, so not instant). If FSInfo invalid/out-of-range it falls back to stock scan.
- `.\stage-session.ps1 -Mount D:\ -Stage boot-noskipall-mainfsinfo` -> MD5 `96e7bfe7cf1b4ea985f2d14f1db29d5a`, recovery `14c8f8b5c51e5c16ae2d84a1d69fe2ff`. Only after MAINFSINFO alone validated.
- Structural alternative (no flash): repartition first 32 GiB FAT32 32 KiB clusters + id940; 64/128 GiB tradeoffs in `docs/CARD-FAT32-BOOT.md`.

## Cleanup / after-test instructions

After every test (before staging another build, before pulling card, and before storing camera):
```powershell
.\stage-session.ps1 -Mount D:\ -Stage cleanup
```
- Removes card-root `D3200_0104.bin`, any `D3200*.BIN` stale updates, `R830*.BIN`, any `L830*.BIN`; removes staged clips only if MD5 still matches staged (recorded camera clips are left untouched); clears host state. Repo `firmware/recovery/*` are never touched — keep them. Never leave R830/L830 on the card. Manual check: root contains no `*.BIN` except `NIKON001.DSC` etc.; `DCIM\199D3200` has only camera clips or delete it.
- If card gives weird boot/update behavior: format/clean, never put L830, recovery image stays on PC.

## Minimal flash/time budget

| session | firmware flashes | card clips | estimated camera time |
|---|---|---|---|
| S1 controls | 0 | 3 clips (~113 MB) | 3-5 min |
| S2 writer | 2 (WPROBE1B + B80F16); +1 STOP4; +1 FULL-STOP4; +1 NOQPR | none | 10-20 min + up to 3 conditional flashes |
| S3 COREQ1 | 1 | none (26 short recordings on card) | 15-25 min |
| S4 quantizer | 2 minimum (q1,q2) .. 7 typical .. up to 16 worst | none (5-8 s clips each) | 5-8 min per flash |
| S5 playback | 1 (PLAY1984-GOP5M); +1 only SPS50/BOTH | 7 files (~20 MB) | 5-10 min |
| S6 boot | 1 (MAINFSINFO), +1 NOSKIPALL-MAINFSINFO | none | 5 min |

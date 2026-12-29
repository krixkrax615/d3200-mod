# Writer auto-stop / unfinalized clips (2026-12-29)

Status: writer/recorder path traced; card-vs-bitrate confound still needs one
control run. Summary from read-only W3 agent.

## Path and buffer pool

- `[code]` Path: `encode_ent` `0x64828-0x66426` -> per-frame stream edit
  `0x65AA4` -> `mp4f_add_sample` `0x79768` -> `fs_write` `0x69A38` -> mailbox
  bridge `0x6971E` -> FS/SD.
- `[code]` **Video stream pool = 8 slots x `0x1A0000` (1,703,936 B) =
  13,631,488 B (13.0 MiB)**, allocated at `0x6DDCC`..`0x6DE6A`; pointers at
  `[0x9D290128]+0x8C..0xA8`. (Older "10 buffers" note is the audio check at
  `0x6610A-0x6611E`, separate.)
- `[code]` `fs_write` splits writes at `0x1A0000` (`0x69A96`, `0x69B4C`,
  `0x69C4E`, etc.) and submits via `0x6971E`; if free slots <=1 it waits 100
  ticks, retrying up to 600 times (`0x697C0-0x697CA`) before returning `-1`.
- `[code]` Buffer-full check: `0x660D2` calls `0x6DD9A` (pool-3 state); at
  `0x660E0 CMP #2,R4`; if free slots **<=2** (>=6 of 8 slots occupied =
  >=10,223,616 B stream data resident) it logs
  `WARNING## encode_ent: buffer full detect (slow media)` to the **no-op
  logger stub `0x197C28`**, returns `R9=0xFF`, and sets state 3 / flag
  `0x37,0x200` via callers `0x6563E`/`0x656E6`. A 1 MiB sample-size check at
  `0x65B52-0x65B6C` is only a warning.

## Why files are unfinalized

- `[code]` Normal exit finalizes via `0x66290` (state !=4: calls moov/udta/
  write finalize `0x66DC8`, `0x6AB42`, `0x66E16`, `0x66E62`).
- `[code]` If state `[0x9D28A538+0x1C] == 4`, `0x662A4-0x662D0` logs
  `file close (on fatal error)`, calls `mp4f_close` `0x66EAA` + `0x69562`, and
  **skips all moov/finalize calls** -> unfinalized file.
- State 4 writers: force-stop/watchdog bits `0x800`/`0x1000` at
  `0x65546-0x655A2`; fixed-atom failure `0x655EA`; `add video sample` failure
  `0x655E4-0x65612`; `end video chunk` failure `0x6569A-0x656B6`; audio
  failures `0x656C4-0x656E0`. Bits `0x800`/`0x1000` come from Ribery codec
  watchdog `0x6A8BE` / codec error `0x6A9F0`/`0x6A9C6` and force-stop
  `0x63920`. All errors go to the no-op logger, so stop is silent.
- `[inference]` High bitrate -> encoder produces stream faster than `fs_write`/
  card retires it -> free slots fall to <=2 -> slow-media notification; if card
  stalls further, pool exhaustion/Ribery watchdog/add-sample failure sets
  state 4 -> unfinalized close. Exact one of those that fired in a given run
  is `[unknown]`.

## File-size granularity

- `[code]` Fail sizes are exact multiples of the stream slot `0x1A0000`
  (1,703,936 B = 26 x 64 KiB): 8,519,680 = 5 slots; 10,223,616 = 6 slots;
  11,927,552 = 7 slots; 15,335,424 = 9 slots (incl. 10.2/11.9/13.6/139.7 MB
  notes). Truncated last frame occurs because frames are packed into a byte
  stream cut at a full slot boundary, not at a frame/NAL boundary.
- `[inference]` 64 KiB granularity follows from the `0x1A0000` write quantum
  (and 32 KiB FAT clusters), not a separate 64 KiB cap.

## Ring reset / ring-vs-file count

- `[code]` QPR5 ring is **cleared at each recording start** by codec config
  init `0x89EC4` (`0x89ED4-0x89F12` zeroes `work+0x1800` len 0x180,
  `work+0x1980` len 0x200, and **`work+0x1B80` len 0x100** covering header/ring
  `0x1BA0..0x1C7F`); `0x89EC4` called via `0x89F9E` <- `0x6A16E` <- `0x64D0C`
  on recording start. Thus a dumped total is only the last clip's count.
- `[camera]` QPR5G total=34 vs 23 written frames: 11 scheduled frames were
  queued/in-flight in the 8-slot/encoder pipeline when fatal abort occurred;
  not a hook-A undercount.
- `[inference]` For clean per-clip counters, put persistent counters in
  `work+0x1C94..0x1FFF` (outside cleared ranges) and add markers at `0x65D1C`
  (add sample), `0x660D2` (slow-media check), `0x662A4/0x662D4` (fatal vs
  normal finalize).

## Candidate mitigations (not built/flashed)

- Card-side: old 32 GB card finalized 62.9 Mbps 55.6 s and 80.85 Mbps 8.4 s;
  new full FAT32 card leaves 66.5 Mbps 403-frame and high-bitrate clips
  unfinalized. Whether full-FAT32 card sustained write is the limiter vs
  bitrate/recorder pool is `[unknown]`; test **B80F16 on the full FAT32 card**
  as the cleanest control.
- Firmware candidate 1 (earlier graceful slow-media stop): at `0x660E0`
  `A8 24` (`CMP #2,R4`) -> `A8 34` (`#3`) or `A8 44` (`#4`) so stop triggers
  with 3-4 free slots left for draining/finalization. Risk: shorter clips; may
  still hit fatal path.
- Firmware candidate 2 (higher risk): at `0x662A6` `E3 16` (`BNE 0x662D4`)
  -> `F0 16` unconditional branch to `0x662D4` to try moov finalize after
  state 4. Risk: incomplete sample/chunk tables or blocked FS -> invalid MOV
  or hang; only after emulator proof and proving state 4 is reached.
- Not recommended: enlarging 8-slot pool (shifts fixed arena layout); lowering
  free-slot threshold; masking Ribery watchdog. Real fix is backpressure/real
  quantizer/rate control (W2/W1).
- Both candidate sites are main firmware in `0x64828-0x66426`, outside
  protected boot/hook/resident ranges; normal verify/preflight applies.

## Single most informative next experiment

`B80F16` (ids 182) on the full 256 GB FAT32 card, same scene as old-card
baseline (80.85 Mbps, 8.38 s finalized):
- stops at ~1 s / 5-7 slots unfinalized -> card/FS sustained write is limiting;
- finalizes several seconds -> full FAT32 sustains ~10 MB/s; >85-100 Mbps
  failures are bitrate/recorder-buffer/codec ceiling.
Also useful: same `NOSKIPALL` firmware on old 32 GB card as card control
(flash-free swap), to compare finalization of ~66.5 Mbps streams.

## WPROBE1 telemetry + mitigation builds (Wave 1, 2026-12-29)

- `[code]` State byte `[0x9D28A538+0x1C]`; secondary video/file struct
  `0x9D28A648`. Slow-media path (`0x6DD9A` free slots; `0x660E0 CMP #2,R4`)
  logs slow-media, calls `0x61FB0` -> `0x5F60A` -> `0x73936` -> `0x23F956`
  -> sets event `0x48` bit `0x40000`; callers set **state 3**
  (`0x6564C/0x656F4/0x6571A`). Media-size shortage `0x6614C` checks
  used/vacant fields and mode thresholds at `0x9D28A648+0x10/+0x14/+0x18`
  and audio flag `0x9D28A664`.
- `[code]` **State 3 is not inherently fatal**: if stream end
  (`frame_struct+8==1`) arrives at `0x6572E`, or event `0x37` bit `0x1000`
  arrives at `0x65586` while state != 0, control reaches `0x66290`; state 3
  !=4 takes normal finalize (`0x66DC8/0x6AB42/0x66E16/0x66E62`) and can write
  moov.
- `[code]` **State 4 is fatal**: `0x662A4 CMP #4,R0`; equal -> logs
  `file close (on fatal error)`, calls `0x66EAA` + `0x69562`, skips moov.
  Writers: add-sample/end-chunk/audio/fixed-atom failures, force-stop bit
  `0x800`; watchdog bit `0x1000` writes 4 only when state was 0.
- `[code]` Why NOSKIPALL differs from B80/B100: B80F16 adds only 169/182,
  B100F16 only 184; NOSKIPALL adds 170/186/188/901/902/903 (all-normal submit,
  CACC8 getter always 0, etc.) — timing/queue-path changes, so lower average
  bitrate does not rule out pool exhaustion/watchdog/fatal path. Old card
  97% full (955 MB free) confounds media-size shortage; new card slow boot.
- `[code]/[emulator]` New probe **WPROBE1 (id920)**: cave at `0x55C000`
  (682 B, FF gap), 6 hooks (`0x660D6`, `0x65714`, `0x66290`, `0x64ECC`,
  `0x65548`, `0x61FB0`), telemetry at FR `0xC089D3A0` len `0xC8`: free-slot
  min/last, slow-pool count, media-check return + used/vacant + secondary
  mode/audio fields, event-0x37 0x800/0x1000 bits, event-0x48 0x61FB0 count,
  finalize call count/state/fatal-vs-normal counters, stop flags/fields;
  emulator all six hook paths pass. Parser `wprobe_parse.py` in temp.
- `[code]` Mitigations: **STOP4 id921** `0x660E0 A8 24 -> A8 44` (CMP #2 ->
  #4, trigger at >=4 occupied/leaves 4 slots); **STOP3 id923** -> `A8 34`;
  **FINAL4 id922** `0x662A6 E3 16 -> E0 16` (non-delayed BRA 0x662D4;
  W3's earlier `F0 16` was BRA:D with bad delay slot). FINAL4 higher risk
  (state 4 may have incomplete tables/blocked FS); use only after telemetry.
- Built/verified in repo (verify/preflight OK; patch DB ids 920-923):
  - `SPSCP2-MB34-NOSKIPALL-WPROBE1` MD5 `82764f7f3bd424fd04953f29e5a9548e`,
    recovery `6882e948a00f9dd420c14bd639af8cdb`
  - `SPSCP2-MB34-NOSKIPALL-WPROBE1-STOP4` MD5
    `e4316c3426bb15141ea80fc92afbf215`, recovery
    `d700bbb5440de940ae116905879816c5`
  - `SPSCP2-MB34-NOSKIPALL-STOP4` MD5 `0ea12f62b519c3cc94b3fe51a15c9c44`,
    recovery `4b2c5efce7bd0010f9b1e845fbd30086`
- Recommended next camera run: flash WPROBE1B (below) on full 256 GB FAT32
  card, record same scene, stop, read FR `0xC089D3A0` len `0xE0`, parse with
  `wprobe_parse_v2.py`; then run B80F16 on same full card (same scene) as
  card/sustained-write control.

## Wave-2 auditor fixes: WPROBE1B + true full-NOSKIPALL mitigations

- `[emulator]` Hook replay stock-vs-cave equivalence PASS on all 6 hooks (30
  cases, 281/281 cave instructions covered); STOP4/STOP3/FIN4 bytes verified;
  state machine proof: state3 can finalize normally via stream end
  (`0x6572E -> 0x6577E -> 0x66290`) or event bit 0x1000; state4 stock takes
  fatal close; state4+FIN4 reaches normal calls under stubbed callees but is
  not proven safe on real FS/tables. STOP4/STOP3 leave more slots but do not
  guarantee drain if card stalls.
- `[audit]` v1 issues fixed: telemetry length 0xC8 -> **0xE0**, cave 682 ->
  746 B (`0x2EA`); STOP4/STOP3 blind spot fixed with free_le4/le3/le2/le1/le0
  counters; parser v2 `--stop 2|3|4`; WPROBE1B base NQ excludes QPR5X (id900)
  and uses standard MB34 base. WPROBE1B and id900/904 share work+0x1BA0, so do
  not combine 920 with 900/904.
- Repo patches 920-923 updated (920 = WPROBE1B 746 B cave). Built/verified:
  - `SPSCP2-MB34-WPROBE1B` MD5 `c6ea06c4d609e854275bd81eb1b826a5`,
    recovery `53232b1b32a2123f731b17e0a554e428`
  - `SPSCP2-MB34-WPROBE1B-STOP4` MD5 `2df7d618b56c68bad7b82eab5f590028`,
    recovery `d3741ab81e05adeb444d4f38e422cd51`
  - `SPSCP2-MB34-WPROBE1B-STOP3` MD5 `662601f85d4950d4cc8942bb12f64ccc`,
    recovery `e7fe1e6dfd4f3ed513b22c2ee752371d`
  - `SPSCP2-MB34-NOSKIPALL-FULL-STOP4` (true incl. 900) MD5
    `6b08c3e8c6b05e98fb0ff2d8c11e1265`, recovery `86e7c1e6524112a0e299f79ba9317f2e`
  - `SPSCP2-MB34-NOSKIPALL-NOQPR` control MD5 `179a72d8c26cd4ad6b6e29399e409197`,
    recovery `bed90d237f93b0b5d7eaa1f5c0e410e8`
- Camera sequence: (1) WPROBE1B on full 256 GB FAT32 card, read FR 0xC089D3A0
  len 0xE0, parse default `--stop 2`: inspect final_state==4 vs 3, free_le2,
  evt800/evt1000/media_fail/audio; (2) B80F16 same card/scene control;
  (3) if slow-media state3 overwritten to state4, WPROBE1B-STOP4 (`--stop 4`);
  success = free_le4_count>0, final_state==3, normal finalize/moov; then
  minimal NOSKIPALL-FULL-STOP4; (4) FINAL4 last resort only. Artifacts in temp
  `writer-audit/deliver/`.

## Wave-3 finalize/moov audit (writer-audit w3, 2026-12-29)

- `[code]` Normal finalize `0x66290` (state !=4): `0x66DC8` add-edit-list ->
  `0x6AB42` udta/moov prep -> `0x66E16` add-udta -> `0x66E62` write-moov
  (`0x7BE12` serializer -> `0x87AD0/0x87B0A` -> `0x6898A` -> `fs_write
  0x69A38`) -> `0x69DFA/0x69D40` flush residual `0x9D28FC10` buffer ->
  `0x66EAA` mp4f_close + `0x69562` fs close.
- `[code]` Moov/udta use the same async FS FIFO as mdat data; `fs_write` waits
  only while free<=1, and finalize flushes residual then closes FS. No extra
  drain patch needed for STOP4 if card keeps free>1.
- `[code]` State3 does **not** drop samples/chunks itself; writer keeps adding
  samples/chunks while R9=1 (slow/media checks skipped). Stream-end path
  (`0x6572E`) closes last video chunk at `0x6569A` (`0x65E14`) and audio at
  `0x657A6` then finalizes (tables complete, best path). Force-stop bit 0x1000
  path (`0x6558E -> 0x6577E`) preserves state3 and finalizes but skips
  `0x65E14` end-video-chunk; if a chunk is open, moov may miss trailing
  chunk/samples or truncate `[unknown until camera]`. Watchdog bit 0x800 sets
  state4 at `0x65560` -> fatal no moov.
- `[code]` STOP4 trigger free<=4 leaves 4 slots = 6,815,744 B (~0.82 s at
  66.5 Mbps if card dead; ~2.87 s with 48 MB/s drain), 3 slots above fs_write
  free<=1 wait. No additional patch justified; FINAL4 remains unsafe.
- `[audit]` Parser v2 event labels swapped: **0x800 = watchdog**, **0x1000 =
  force-stop**; `wprobe_parse_v3.py` in temp `writer-audit/w3/deliver/tools/`
  corrects labels while keeping numeric fields. Event 0x48 bit 0x40000
  consumer found: task `0x23FA98` waits mask 0x3F00F7, `0x23FBDA-0x23FBF2`
  clears and returns code 9 to `0x23FA5C`; downstream stop action `[unknown]`.
- `[emulator]/[model]` Simulator confirms STOP4 roughly doubles tolerated
  controller delay vs stock; success grid in temp logs. Expected camera
  signatures (R1 WPROBE1B): final_state=4,fatal=1,finalize_calls=1 with
  evt800/evt1000/free_le1/media_fail to classify; final_state=3,normal=1,
  finalize_calls=1 = normal path entered (verify moov); finalize_calls=0 = never
  reached finalize. R3 WPROBE1B-STOP4 success: free_le4_count>=1, min_free<=4,
  free_le1=0, free_le0=0, evt800=0, finalize_calls=1, final_state=3, normal=1,
  fatal=0 -> normal finalize. If final_state=4 with evt800>0 watchdog beat
  STOP4; do not FINAL4 blindly.
- Artifacts: temp `writer-audit/w3/deliver/` (`W3-REPORT.md`, parser v3,
  fixtures, logs). Repo builds 920/921/923/922 match audit rebuild MD5s.

## Wave-6 writer/backpressure analysis + WDGRACE patches (2026-12-29)

- `[code]/[emulator]` Media-size shortage `0x6614C` ruled out as cause: check
  is `used + need > vacant`; need = 8.35/8.14/8.28/17.14/8.00/7.68/7.68 MB for
  modes 0-6 with id24 HQ table; at observed abort points (8 slots=13,631,488 B
  and 82 slots=139,722,752 B) emulated on full card and old 955 MiB free card:
  rc=0 no log/event. Could fire only after ~947 MB used on old card / ~4.28 GB
  full card, and even then only state-3 trigger.
- `[code]` Slot-multiple sizes explained: `fs_write 0x69A38` only writes whole
  `0x1A0000` slots while finalize flag `[0x9D28FC18]`=0; small writes copy into
  active pool slot `[0x9D28FC10]`, submitted via `0x6971E` once fill >= slot.
  `0x69DFA` sets direct-mode only in normal finalize (with `0x69D40` flush);
  state-4 fatal `0x662A8` never does, so residual slot (<=1,703,935 B) is lost
  -> file ends on slot boundary and last frame cut mid-NAL. `0x1A0000`/32 KiB =
  52 clusters per slot. `0x6971E` waits when free<=1: 100 ticks x up to 600
  (`0x258`) then timeout `fs_mbox_write (retry time out)` and -1 (~60 s if
  tick=1 ms; unit `[unknown]`). FS task path 0x6DC52->0x6D982->0x6DA0E->
  0x6D3D2->0x5C454->0x164278->0x25AB5C->0x259984; FAT size effect boot-time
  only, per-cluster write freq `[unknown]`.
- `[code]` Ribery watchdog `0x6A8BE` logs and sets event 0x37 bit 0x800 (INT
  0x40); registered by 0x894AE; dispatched 0x89482/89498; no static caller of
  0x89482 -> timer/condition `[unknown]` (no numeric threshold in FR code).
  Throughput model: B80F16 sustained 10.1 MB/s (finalized) vs NOSKIPALL
  8.31 MB/s over 16.8 s failing -> retirement slightly below stream rate fills
  13.6 MB pool, then state3 -> fs_write free<=1 stall -> watchdog 0x800 /
  timeout -> state4 fatal `[inference]`.
- New patches/builds (repo, standard base, verify+preflight OK):
  - **924 WDGRACE**: `0x65560` `C0 40 -> E0 12` (BRA 0x65586) — watchdog 0x800
    handled like force-stop: state3/1 preserved -> normal-finalize route;
    state0 still ->4.
  - **925 WDG3**: `C0 40 -> C0 30` (watchdog always state3, last resort).
  - **926 STOP5**: `0x660E0` `A8 24 -> A8 54` (slow-media trigger free<=5).
  - Built: `SPSCP2-MB34-WPROBE1B-STOP4-WDGRACE` MD5
    `60ef4acd5677b3375a4a3687282bc263` (recovery `693b12ca...`);
    `WPROBE1B-STOP5` `9fa8d64fba683e95147a7e0d644e5b33`;
    `WPROBE1B-WDGRACE` `fd23461c0a5de1ecb53c9aa3fba2e963`;
    `NOSKIPALL-FULL-STOP4-WDGRACE` `b0167b39ddce9fab8355285d7ba862da`
    (recovery `d5dfd68a...`). Emulator 48-case matrix all expected.
- Not safely patchable as 2 bytes: graceful slow-media stop (needs frame ptr
  + close/latch cave), writer->encoder throttle (no FR signal; only codec-side
  skip flag), state4 chunk-close finalize; FINAL4 last resort.
- Next camera tests: NOSKIPALL on old card after freeing >8 GB; B80F16 on full
  FAT32 card same scene; NOSKIPALL-NOQPR full card; if WPROBE1B-STOP4 shows
  final_state=4 + evt800>0 + free_le4>=1 use WPROBE1B-STOP4-WDGRACE; if
  evt800=0 + free_le4>0 test WPROBE1B-STOP5. WPROBE2 hook sites in temp report
  §6 if WPROBE1B can't discriminate (watchdog counter 0x6A8BE, fs_write wait
  counters 0x697CC/0x697F6, 0x6971E call/len).
- Artifacts temp `writer-audit/w6/deliver/` (`W6-REPORT.md`, media_probe3.log,
  patch_entries, images, fixtures).

## WPROBE1B camera result (2026-12-29)

- `[camera]` New full FAT32 card, `SPSCP2-MB34-WPROBE1B` (id920) flashed; two
  recorded clips `109D3200/DSC_1696.MOV` and `DSC_1697.MOV`: each 8,519,680 B
  = 5 x `0x1A0000`, unfinalized (no moov), 19 frames (~0.79 s), ~86 Mbps,
  2 tiny QP1 each. Camera auto-stopped both clips.
- `[camera]` WPROBE1B dump `evidence/usb/wprobe1b_work.bin` MD5
  `4583bf64dc8b98996f6496902abe89cf` (FR `0xC089D3A0` len `0xE0`):
  free_checks=30, last_free=8, **min_free=7** (pool never below 7/8),
  slow_pool_count_le2=0, media_checks=4, media_fail_count=0, ev48_count=0,
  **evt800=0, evt1000=1**, final_state=4, finalize_calls=1,
  fatal_finalize_count=1, normal_finalize_count=0, used=12,250,699,
  vacant=0xFFF7FFFF.
- `[camera]/[inference]` Parser diagnosis: **force-stop event bit 0x1000 seen
  while state was 0 at `0x65586` -> stock sets state 4 -> fatal close skips
  moov**. Pool/writer/slow-media/media-shortage/watchdog are NOT the cause for
  these auto-stops; writer kept up (min_free 7). Source of bit 0x1000 unknown
  (`0x63920` wrapper -> `0x5F22C` inside `0x5F20A` when state !=0/4, caller
  `0x5EEB4`; encode_cc error `0x64FBA`; Ribery interrupt errors
  `0x6A9C6/0x6AAF8`; other writer branches). WPROBE2 agents launched to trace
  force-stop source and design safe finalize/graceful-stop patch.
- `[camera]` Side note: playback controls on previous NOSKIPALL firmware:
  `DSC_1700` stock 1920 clip "plays" with **green artifacts** because base has
  1984 codec geometry/pitch id106/120/121/122/147 but no id107 (pool/display
  still 1920); `DSC_1699`/`DSC_1701` 1984 clips silent-return at whitelist.
  Confirms geometry mismatch expectation; real playback tests need
  PLAY1984-GOP5M coherent build.

## WPROBE2 force-stop source probe (id929, Wave 9)

- `[code]` Correction: WPROBE1B did not prove writer state was 0 at 0x65586;
  it only recorded final_state=4/fatal + evt1000=1. Any producer that sets
  WS=[0x9D28A554]=4 first and then sets event-0x37 bit 0x1000 gives the same
  signature.
- `[code]` Event bit 0x1000 producers:
  - `0x63920` "encode: set force stop" via `0x23F8B8` ev48 bit 0x100000 ->
    `0x23FD08` subcode 0xC -> `0x24057A` -> `0x5EEB2` -> `0x5F20A` (gated on
    MS=[0x9D28A458]!=0 && !=4) -> `0x62CCC` -> `0x63920`; WS can be 0;
  - `0x64FBA` encode_cc ribery request failure (`0x65374`->`0x6A418`
    infotable/fifo_vraw_encreq/empty_field failure; logs 0xCF6A8); WS 0;
  - `0x6A9C6`/`0x6AAEE` Ribery interrupt error (codec status bit 0x100; logs
    0xD195C/0xD18E0); WS 0;
  - `0x63F6A`/`0x63F86` fs mbox write error callback (logs 0xCFAD8; writes WS=4
    first then event 0x1000);
  - writer-local branches `0x655F8`/`0x6561E`/`0x656A2`/`0x656CC` write WS=4
    first then event 0x1000.
- `[code]` WPROBE1B ev48_count only covered slow-media/audio `0x61FB0`; the
  `0x63920` path uses event-0x48 bit 0x100000 from `0x1D6C94` (movie-control/
  display task exit/timeout), invisible to WPROBE1B. Normal stop does not use
  bit 0x1000 (stream-end -> 0x6572E -> 0x6577E -> normal finalize). Pool/writer/
  watchdog ruled out (min_free=7, slow=0, media_fail=0, evt800=0).
- `[code]/[emulator]` **WPROBE2 id929** built: cave 2414 B at 0x55D000
  (file 0x51D000, MD5 cdfa045b8ac2f135fd136718bd71032e); hooks 0x89EC4 reset,
  0x63920, 0x5F216, 0x64FBA, 0x6A9C6, 0x6AAEE, 0x65586, 0x6558E, 0x6559A,
  0x655F8, 0x6561E, 0x656A2, 0x656CC, 0x6A8BE, 0x63F7E; telemetry at
  FR 0xC089D490 (work+0x1C90) len 0x370: WPR2 header, 15 per-site counters,
  16x8-dword ring (seq,site,WS,aux1,aux2,LR,SP,extra); parser
  temp writer-audit/w9/wprobe2_parse.py. Emulator 54/54 checks pass.
- Repo builds (standard base, verify+preflight OK, match agent MD5s):
  - `SPSCP2-MB34-WPROBE2` MD5 `402b9c8e9ca4aeacd4deeaaa22753074`
    (recovery `21a8e82739889f8c1cfc38e0f3ba70b7`)
  - `SPSCP2-MB34-WPROBE2-FS3` MD5 `099f992eb2fff3aee8635dce672c715f`
    (recovery `704b38a10fe309eab55c2a03273c6597`)
  - `SPSCP2-MB34-WPROBE2-FS0` MD5 `ab92b4ace9950e1202147e4a2864a03b`
    (recovery `b72231ac5a24bd10dec24a053763cd79`)
- Salvage note: FS0/FS3 only alter WS==0 force-stop branch; state0/3 takes
  normal finalize via 0x6577E->0x66290 (fatal only when state==4 at 0x662A4);
  FS3 semantically closer to existing recoverable state3 path (recommended
  first); risks: tables/FS inconsistent -> finalize error closes -1; trailing
  chunk may be truncated because 0x65E14 skipped in force-stop path.
- Camera sequence: flash WPROBE2 (929), record 2 clips, after each auto-stop
  (before playback) read FR C089D490 len 370 via USB and parse (magic WPR2;
  resets each recording); branch by diagnosis: site2>0 = 0x63920 movie-control
  stop fallback; site5>0 = encode_cc ribery request failure; site6/7>0 = Ribery
  interrupt error; sites11-14/16>0 = writer-local or fs mbox error callback.
  Then flash WPROBE2-FS3, record 2 clips, read/parse, check moov/playback; if
  success FS3 validated; else try WPROBE2-FS0. Report temp
  writer-audit/w9/W9-PROBE2-REPORT.md.

## FS0 camera test (WPROBE1B-FS0) — normal finalize entered, still no moov

- `[camera]` New full FAT32 card, `SPSCP2-MB34-WPROBE1B-FS0` (FS0 id927 +
  WPROBE1B id920, image `fad67e1ccf33bb86843377bc5a5cce2f`) recorded
  `112D3200/DSC_1697.MOV` (20,447,232 B = 12 x `0x1A0000`, 54 frames, 21 tiny,
  ~72.6 Mbps) and `DSC_1698.MOV` (11,927,552 B = 7 slots, 27 frames, 7 tiny,
  ~84.7 Mbps) — **both still unfinalized (no moov, mdat placeholder 8)**.
- `[camera]` WPROBE1B-FS0 dump `evidence/usb/wprobe1b_fs0_work.bin` MD5
  `22a687b079c07e6d9cc647fb35b8d968`: free_checks=37, min_free=7,
  slow_pool_count_le2=0, media_fail=0, ev48=0, evt800=0, evt1000=1,
  finalize_calls=1, **final_state=0, normal_finalize_count=1,
  fatal_finalize_count=0**, used=14,301,666, vacant=0xFFF7FFFF.
- `[camera]/[inference]` FS0 fixed the state transition (state4 -> state0,
  normal finalize branch entered instead of fatal close), but **no moov
  appeared on disk**. Likely the force-stop path still skipped closing the open
  video chunk (`0x65E14`), leaving chunk/table state incomplete so normal
  finalize writes fail; or a post-entry finalize FS write fails. W9 warned of
  this open-chunk caveat. Wave-11 agent launched to trace normal finalize
  failure and design FS0C chunk-close cave/probe.

## WPROBE2 camera result — Ribery interrupt error is the force-stop source

- `[camera]` `SPSCP2-MB34-WPROBE2` (id929, image `402b9c8e9ca4aeacd4deeaaa22753074`)
  on full 256GB FAT32 card auto-stopped; dump `evidence/usb/wprobe2_work.bin`
  MD5 `f7c7f358f109320e5b7fb7dd62425f14` (FR C089D490 len 0x370), parsed by
  `writer-audit/w9/wprobe2_parse.py`:
  - diagnosis: **RIBERY_INTERRUPT_ERROR 0x6A9C6/0x6AAEE (codec status bit
    0x100) -> event37 bit 0x1000**.
  - ring seq1 site6 `6A9C6_ribery_err1`: **ws=0, info=3, factor=9,
    status_at_m8=0, status_at_m6=0x100**, R8=0x9d28fc28.
  - ring seq2 site8 `65586_force_stop_state_read`: ws=0, event37_mask=0x111103,
    R9_slow_latch=0.
  - ring seq3 site10 `6559A_state0_write`: wrote state=4 (stock fatal), R0=4.
  - counters: 6A9C6_ribery_err1=1, 6AAEE=0, 63920=0, 5F20A=0, 64FBA=0,
    6558E=0, writer-local fails=0, 6A8BE watchdog=0, 63F86 fs error cb=0;
    init_count=1 event_count=3 ring_head=3.
  - Header magic field read 0 (parser warning bad magic) though init_count/ring
    coherent; WPROBE2 magic write/header offset bug to check.
- `[camera]/[inference]` The auto-stop is caused by a **Ribery codec interrupt
  error (status bit 0x100, info=3, factor=9)** while writer state/pool are
  healthy (ws=0), which sets event 0x37 bit 0x1000 -> 0x65586 state0 branch ->
  state4 fatal no-moov. Not writer/pool/card-slow-media. FS0 prevented fatal
  branch (state0, normal finalize entered) but after codec error no moov was
  written. Wave-12 agent launched to analyze Ribery status bit/info/factor and
  avoidability/config patch; Wave-11 FS0C agent still tracing finalize failure.

## WPROBE2-FS3 camera success — auto-stop clips finalized with moov (2026-12-29)

- `[camera]` `SPSCP2-MB34-WPROBE2-FS3` (id929+928, image
  `099f992eb2fff3aee8635dce672c715f`) auto-stopped clips after Ribery interrupt
  error; telemetry `evidence/usb/wprobe2_fs3_work2.bin` MD5
  `64c1a2852cb7f86c607afcd975fb5fa7`: event_count=3, Ribery error `6A9C6`
  (ws=0, info=3, factor=9, status m6=0x100), `65586` state0 read, ring seq3
  `6559A` wrote **state=3** (FS3 active), no writer-local/watchdog/fs-callback
  errors.
- `[camera]` New clips in `114D3200` (full 256GB FAT32 card):
  - `DSC_1698.MOV`: 17,234,914 B, **ftyp+mdat+moov finalized**, 42 frames,
    1.7518 s, 1984x1080 24fps, container 78.7 Mbps / video 76.1 Mbps, 13 tiny
    (31.0%); ffmpeg decode error lines 14 (~tiny count) -> full frames clean.
  - `DSC_1699.MOV`: 27,246,500 B, **finalized**, 72 frames, 3.003 s,
    container 72.6 Mbps / video 70.5 Mbps, 30 tiny (41.7%); decode error
    lines 32 (~tiny count).
  - Earlier normal-stop clip `114D3200/DSC_1697.MOV`: 54,895,049 B finalized,
    153 frames, 6.38 s, 67.0 Mbps, 71 tiny; telemetry event_count=0.
- `[camera]` **FS3 id928 validated**: on force-stop bit 0x1000 with state=0,
  writing state=3 lets `0x66290` take the normal moov path and produce a valid
  finalized file even after the Ribery codec interrupt error. (FS0 id927
  produced no moov on disk; FS3 is the working fix.)
- Next: build clean production FS3 variants without probe (e.g.,
  NOSKIPALL-FULL-FS3, B80F16-FS3) and verify; keep investigating Ribery error
  root cause (Wave 12) to avoid early auto-stops at high bitrate; combine FS3
  with playback fixes later.

## Wave-11 FS0C / WPROBE3 finalize trace + production FS3/FS0C builds

- `[code]` Normal finalize 0x66290 has silent failure points: 0x66DC8 edit
  list (-1), [base+0x30]==0 (-1, no log), 0x66E16 add-udta (-1), 0x66E62 ->
  0x7BE12 write moov (-1), 0x69D40 flush (-1); logs go to no-op logger.
  WPROBE1B final_state=0/normal=1 is captured only at entry to 0x66290; caller
  0x657C0-0x657C4 stores state4 after nonzero return (after snapshot).
- `[code]` Force-stop skips 0x65E14 end-video-chunk at 0x6569A, so
  mp4f_end_current_chunk (0x66CC4 -> 0x79768) and [base+0xC] accounting not
  performed for open chunk; at finalize desc=R14-0x33C valid, desc[0]>0 &&
  desc[8]!=1 identifies open chunk.
- `[code]/[emulator]` **FS0C id937** hooks 0x65792 (after wait 0x20000, before
  0x69DEE), guards state!=4 && desc[0]!=0 && desc[8]!=1, calls 0x65E14(desc)
  with desc=R14-0x33C, sets state4 if rc!=0, replays 0x69DEE, resumes 0x6579A;
  cave 198 B at 0x55BF00. **WPROBE3 id936** finalize-step telemetry at FR
  0xC089D4A0 len 0x100 (work+0x1CA0, reset per recording) records step RCs
  (66DC8/6AB42/66E16/66E62/7BE12/69D40/66290), wait result, state/desc/FC,
  chunk-close count, mp4f write calls/bytes; emulator 18 checks pass.
- Production FS3+FS0C builds (standard base; verify/preflight OK):
  - `SPSCP2-MB34-NOSKIPALL-FULL-FS3-FS0C` MD5 `8f6e960957ad39810ec4f2b7e60699f6`
    (recovery `81ee30ea96e1a868a1f0dfba3c4e6737`)
  - `SPSCP2-MB34-B80F16-FS3-FS0C` MD5 `f97a30cdbec4c8b052f4ff1c73b95841`
    (recovery `b69f95c988dbb239b8c7c724a140080d`)
  - `SPSCP2-MB34-WPROBE3-FS0` MD5 `c3780054b337dbdc8525ae231d6367b7`
    (recovery `fcae5b98564cc050cbb234b8af4fbaa8`)
- Note: FS3 id928 validated (auto-stop clips finalize moov); FS3+FS0C intended
  to also close the open video chunk before moov for trailing-frame completeness.
  FS0C alone targets FS0 path; WPROBE3-FS0 only needed for RC diagnosis.

## Production NOSKIPALL-FULL-FS3 camera test — still no moov (open chunk)

- `[camera]` `SPSCP2-MB34-NOSKIPALL-FULL-FS3` (`2b9e6a3c…`, includes QPR5X id900
  + FS3 id928) on full 256GB FAT32 card: `114D3200` clips 23/88 frames and
  `115D3200/DSC_1700.MOV` (13,631,488 B, 32 frames, 8 tiny, ~81.7 Mbps) and
  `DSC_1701.MOV` (39,190,528 B, 108 frames, 45 tiny, ~69.6 Mbps) all
  **unfinalized (ftyp+mdat placeholder, no moov)**.
- `[camera]` USB QPR5 ring before card removal: magic QPR5, total=113 normal=113
  skip=0 D=113 (~4.7 s).
- `[camera]/[inference]` FS3 alone only finalized when the clip happened to end
  on a closed chunk (42/72 frames = multiples of 6 in WPROBE2-FS3 run); with an
  open chunk at force-stop, finalize still fails (no moov). Wave-12 FS0C/FS3C
  (open-chunk latch + `0x65E14` close before finalize) is needed.
- `[code]` Built clean production `SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-FS0C`
  (NQ base + FS3 id928 + FS0C id937, no QPR5X id900/probes): image MD5
  `71f0ed227e6c4358b78cb6bb1b99a1d3`, recovery
  `ad7d91f08116c7b4439fbef644cc5cb1`; verify+preflight OK; staged on card.

## FS3+FS0C (Wave11 id937) camera test — one clip finalized, open-chunk clip still no moov

- `[camera]` `SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-FS0C` (`71f0ed22…`, FS3 id928 + Wave11
  FS0C id937) on full 256GB FAT32 card, clips in `116D3200`:
  - `DSC_1700.MOV`: 51,118,080 B = 30 slots, **no moov**, 142 frames, 59 tiny
    (41.5%), ~69.0 Mbps (open chunk -> Wave11 FS0C did not close it).
  - `DSC_1701.MOV`: 47,226,716 B = 27.72 slots, **ftyp+mdat+moov finalized**,
    132 frames, 5.5055 s, 63 tiny (47.7%), container 68.6 Mbps / video 66.7 Mbps.
- `[inference]` 132 frames = multiple of 6 (chunk boundary); finalized clip was
  already at a closed chunk. Wave11 FS0C hook at 0x65792 did not close the open
  chunk for the 142-frame clip; Wave12 latch-based FS3C (id942) closes via
  hooks 0x64A00/0x65616/0x656B8/0x6577E + cave at file 0x51E000.
- `[code]` Built `SPSCP2-MB34-NOSKIPALL-NOQPR-FS3C` (NQ base + id942; matches
  Wave12 FS3C image MD5): `c22b5fc5e6712a04e1dfee41725a21db`, recovery
  `fef855bd859b64b28794bf902b8e9296`, verify+preflight OK; staged on card.

## Wave-13 FS3C freeze root cause + FS3C2 (id943) corrected build

- `[code]/[emulator]` **id942 freeze root cause**:
  - Finalize hook `0x6577E` passed `R4=[R14-0x32C]` = `desc+0x10` ring token to
    `0x65E14`, but stock's only call site passes `R4=R10=R14-0x33C` (real
    descriptor). Real `0x65E14` with a realistic token loops at
    `0x65E5A..0x65E70` and runs away; `0x66CC4` gets token[0x14]=0 instead of
    desc[0x14]. With token 0 the close is silently skipped.
  - Latch `0xC089D7F0` = codec work+`0x1FF0` is inside the codec-addressable
    8 KiB shared work window (`0x82000000..0x82001FFF`), overlaps WPROBE2
    telemetry and QPR5X extras; unsafe.
  - Hook mechanics/cave/state patch otherwise sound. `0x64A00/0x654EC` are writer
    paths, not boot; true boot freeze not explained from id942 logic `[unknown]`.
    Most likely freeze: record-start/per-frame codec-work corruption and/or hard
    hang at finalize from bad `0x65E14` pointer `[inference]`.
- `[code]/[emulator]` **FS3C2 id943** (replaces 927/928/937/941/942; do not
  combine): `0x65596 C0 40->C0 30` (FS3 state), single hook `0x65792` calling
  real `0x65E14(R4=desc=R14-0x33C)` if `state!=4 && desc[0]!=0 && desc[8]!=1`,
  on rc!=0 sets WS=4, replays `0x69DEE`, resumes `0x6579A`; cave 198 B at
  `0x55E000` (file `0x51E000`, MD5 `e60ba277e0eea0e915588b8d5c10455e`).
  Telemetry FR-only scratch `0x9D1A1000` len 0x28 magic F3C2 (parser
  temp wave13/w13_telemetry_parse.py); emulator all pass.
- `[code]/[emulator]` Repo build
  `SPSCP2-MB34-NOSKIPALL-NOQPR-FS3C2` (NQ base + 943): image MD5
  `80ae3566a0b2db547f2e128ff24053a9`, recovery
  `dd2f518c9637233a65be82b6f582a1a0`, verify+preflight OK. Broken FS3C id942
  marked DEPRECATED and removed from verify build list.

## Wave-14 RATE: corrected leaky-bucket model + diagnostic builds

- `[code]/[camera]/[inference]` Reanalysis of 57 clips: soft ceiling near
  11 frame budgets = target x 0.458 s (3.667 MB at 64 Mbps, 2.750 at 48,
  5.729 at 100, 6.875 at 120); long finalized clips hit 0.996-1.000 and survive
  via tiny frames. Estimated hard overflow approx target x 0.5 s; exact value
  unknown (tolerated peaks 3.720 MB @64, 4.573 MB @80). Auto-stop timing fits
  t_err approx 0.28 x target / (actual - target) s.
- `[code]` s02 0x01485162..0x01485194 builds (byte[0x000C0054]<<16)|9 and calls
  reporter 0x01482C34 which writes work+0x1C88/+0x1C8A and raises interrupt via
  0x00FD0054=0x100. factor=9 is hard-coded error class; info=3 is byte
  0x000C0054 (no readable writer). No readable patchable VBV/queue limit; real
  check in encrypted core/hardware. Error-mask unsafe as production fix
  (generic reporter covers 62+ sites); ACKONLY diagnostic only.
- `[code]/[emulator]` Temp verified builds (not repo builds):
  - SPSCP2-MB34-WPROBE2-SKIP-FS3 image `e2dbb3f6cc39091467c2031a841d5dc1`
    recovery `a7020ef6eeb33c50aadf811c24adc39e`
  - SPSCP2-MB34-WPROBE2-SKIP-FS3-ACKONLY image `e0a3d45ca45b6c02f01489203cd6306d`
    recovery `7767ee89fc0c34090e707290aec99044`
- Ranked camera matrix in temp wave14_rate/CAMERA-TEST-MATRIX-RATE.md:
  T1 skip-enabled target-64 telemetry, T2 long B120F16, T3 B80F16-FS3,
  T4 B100F16, T5 low-detail long runs, T6 clean/stock controls, T7 ACKONLY.

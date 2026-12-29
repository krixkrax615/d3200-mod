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

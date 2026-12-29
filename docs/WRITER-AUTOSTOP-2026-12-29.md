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

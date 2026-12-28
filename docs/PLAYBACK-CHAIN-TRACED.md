# Movie playback traced with the transferred names (2026-12-26)

Task from Claude Code: trace movie PLAYBACK using the transferred names
(`movie_play_ExecuteAction` `0x5EA1A`, `movie_decode` `0x6ECC0`,
`mp4_GetMovieInformation` `0x77066`) and what they call, and explain the known
camera facts.

Read first: `docs/KNOWLEDGE-MAP.md` §§9–13, `docs/PLAYBACK-CODEC-MAP.md`,
`docs/REPLY-TO-HY4.md`.

**Confidence rule honored:** Claude Code checked five D5100 transfers and found
they share only the first 16–38 bytes and then differ. **All D5100 names in this
document are tagged `[guess]`**, and I re-checked the three named functions'
bodies before using them. Everything else is `[code]` (read in the 1.04
disassembly/decoded image), `[camera]` (quoted from `KNOWLEDGE-MAP.md`), or
`[emulator]` (harness result). `[unknown]` where there is no proof. No patch,
build, flash, SD, USB, commit or push was performed for this document.

---

## 0. Verifying the three names before trusting them `[code]`

Exact 16-byte body match between the D5100 decoded image and the 1.04 image,
then a structural opcode-stream comparison (ignoring 32-bit immediates):

| name `[guess]` | D5100 addr | 1.04 addr | identical bytes | structural result |
|---|---|---|---|---|
| `movie_play_ExecuteAction` | `0xC377A` | `0x05EA1A` | 18 | opcodes align for **29 tokens** (~18 instructions), then diverge; 68 opcode mismatches in first 200 tokens |
| `movie_decode` | `0xB0240` | `0x06ECC0` | 34 | **22 tokens** aligned, then 128 opcode mismatches in first 200 tokens — largely a different body |
| `mp4_GetMovieInformation` | `0xC6830` | `0x077066` | 16 | **228 tokens aligned, 0 opcode mismatches in first 200** — the same function |

The divergences are mostly **inside `LDI:32` address-immediates** (e.g.
`0x000C39FC` → `0x0005ECCA`, `0x000DBCCC` → `0x000CDF54`), which is what a
relocated function looks like; but there are real opcode changes too (first
opcode diff for `movie_play_ExecuteAction`: `0xA895` vs `0xA855`; for
`movie_decode`: `0xE503` vs `0xE50D`). So:

- **`mp4_GetMovieInformation` is behaviourally corroborated** by the 1.04 code
  at `0x77066`: it reads `[0x9D325CB0]`, calls `_mp4_checkFileStruct`
  (`0x7E13A` `[guess]`), then `0x7DC9E`/`0x7DCC6`, and returns `0x100001` or
  `0xF0000` on failure `[code]`.
- **`movie_play_ExecuteAction` is corroborated by what `0x5EA1A` does**:
  `CMP #0x8,R4` → 8-case jump table `0xCDF54` (`0x5EA32`), i.e. an action
  dispatcher; case 0 → `0x5EA3E`, case 8 → `0x5EA78`. Its only caller is
  `0x5E6CC` `[code]`.
- **`movie_decode` is NOT corroborated** beyond its prologue; `0x6ECC0` is a
  large function (`ENTER #0xFC`) with a bound check against `0x40A410` and an
  error path returning 3 (`0x6ED02`), but assigning it the D5100 name is
  `[guess]`.

**Rule used below:** the *addresses and behaviour* are `[code]`; each *D5100
name* attached to them is `[guess]`.

---

## 1. Deliverable 1 — the playback call chain, button action → codec → back

All addresses `[code]`; names from D5100 `[guess]`, names from ROM log strings
`[code]`.

```
[button / UI key event]  -> key-event dispatcher 0x3706C6 (BFTxx_s6_36F40E [guess])
   -> movie play control state machine 0x5E5EC
        state words: 0x9D28A380 / A384 / A388 / A38C / A390 / A394 / A3A0 / A3C0
        init: memcpy 0x26C1D2 ; 0x74382 (setup) ; INT#0x40 0xD0 (set_flg), 0xEB
        loop 0x5E692:
          0x5E6A0 -> 0x5E712 (wait flags, 0x24D452, R5=0x3A, R6=0xEFFFFF)
          0x5E6B4 -> 0x5ECD4 (mode/action step)
          0x5E6CC -> 0x5EA1A  movie_play_ExecuteAction [guess]
             0x5EA24 CMP #0x8,R4 ; 0x5EA32 LDI:32 #0xCDF54 (8-case jump table)
             cases: 0->0x5EA3E, 1->0x5EA5C, 2->0x5EAC0, 3->0x5EBD4,
                    4->0x5EC24, 5->0x5EC74, 6->0x5EC98, 7->0x5ECA8,
                    8->0x5EA78 (0x5D0F4)
          0x5E6EA -> 0x74494 (teardown, when state word 0x9D28A38C == 0xA)
   -> movie_ctl task bootstraps 0x69290 / 0x692D8 / 0x69320
        arg R8==0 -> encode_cc 0x64E30 / encode_ent 0x654EC (RECORD)
        arg !=0   -> decode_cc 0x71A18 / decode_ent 0x71574 / decode_disp 0x71C90
        each ends INT #0x40 with R12=0xEB
   -> mp4 file layer: mp4_GetMovieInformation 0x77066 [guess],
        mp4_OpenFile 0x7B826 [guess], mp4_GetFileType 0x775D4 [guess],
        _mp4_checkFileStruct 0x7E13A [guess], mp4_readFileLength 0x87942 [guess]
   -> decode_ent 0x71574 (submit side)
        waits 0x24D452 / 0x96 flags; picks GOP descriptor 0x9D290998+i*0x3E0
        via 0x717DA; sets state 1->2 at 0x7169C
        per frame: 0x7185A -> 0x6A676 (free pic slot, 9-entry queue 0x9D28FC48)
                            -> 0x6935E/0x69370 (memset/memcpy of 0x14-B record)
                            -> 0x6A74E  (handoff)
        -> 0x89DBE (picture record [0x9D313648]+idx*0x60, +0x14 codec-rel addr) **[2026-12-26: stride is 0x40; stock was tested later]**
        -> 0x892CE (33-entry command ring [0x9D313620])
        -> 0x69E50 (event dispatcher, jump table 0xD1D64, 9 cases)
        -> 0x89660 (doorbell 0xA680 @ 0x50010008)
        -> 0x8A8F6 (mailbox halfword @ 0x50018000+R5*2; R5=0x28 -> 0x50018050)
   == CODEC (hardware; program 0xB1400-0xCD224 looks encrypted [guess]) ==
   <- result ring [0x9D313628] (21 entries, +0x54 write / +0x60 read)
        push helper 0x8942E (companion ring [0x9D31362C]); caller = 0x6A880
   <- decode_cc 0x71A18
        0x24D452 wait; bits 0x800 / 0x200 / 0x8
        0x71C2C -> 0x6A81C -> 0x893E2 (pop result ring) -> 0x89E54
           (result record [0x9D31364C]+idx*0x60, PTS at +0xC)
        stores into [0x9D290820]+0x14+idx*0xC at 0x71B06-0x71B42
        matches state-2 descriptors 0x71B4C-0x71BFC; 0x71C6E clears counters
   <- decode_disp 0x71C90 (ENTER #0x40), state from [0x9D290924+0x14]
        jump table 0xD2CCC (8 cases, cadence constants), 0x725EA at 0x71D4C
        exit path 0x7241C -> "retry count over (slow media)" -> exit code 3
   -> 0x7257E / 0x7258A (disp task end), back to gallery
```

Codec window setup (called at boot/codec init, from `0x887EE` `[code]`):
`0x888A0` branches on `@(R14,0x024)`; playback branch `0x888AC`–`0x888C4`
sets base `[0x9D325EF0] & 0x3FFFFFFF` via `0x8AB24` → register `0x50014158`,
and size `0x600000` via `0x8AB38` → `0x5001415C`; recording branch
`0x888CE`–`0x888E6` → `0x8AE1E`/`0x8AE32` → `0x50014958`/`0x5001495C`.

---

## 2. Deliverable 2 — every condition that ends playback or drops a frame

**Exit code word `0x9D29096C`** (`KNOWLEDGE-MAP.md` §10: 3 = gave up waiting for
a picture, 4 = read/size/decoder error; reset on start, getter `0x6F5F0`).
**22 writers** found; **21 write 4**, **1 writes 3** `[code]`:

| Exit | Site | Condition (`[code]`, log string) |
|---|---|---|
| **3** | **`0x72432`** | `decode_disp` retry counter exceeds the limit (`0x7240A`–`0x72410`), logs `WARNING## decode_disp: retry count over (slow media)` (`0xD2444`) at `0x7241C`, then `INT #0x40` `0xD0` R4=`0x37` R5=`0x200`. **This is the camera-observed exit code 3.** `KNOWLEDGE-MAP.md` §9c: display wants the exact next timestamp, gives up after 96 ticks (~4 s) `[camera]`. |
| 4 | `0x71EB8` | `decode_disp` decode-count-over (`0x71E96`–`0x71E9E`, counter `0x64`=100), logs `ERROR## decode_disp: decode count over (decode error)` (`0xD24A4`) |
| 4 | `0x71F1A` | `decode_disp: play range over` (`0xD247C`), compares `[0x9D290970]`/`[0x9D290974]` against `[R9+0x10]` at `0x71EE8`–`0x71F02` |
| 4 | `0x7248E` | second display-side error after the slow-media block |
| 4 | `0x7160E` | `decode_ent` watchdog-timer flag bit `0x800`, logs `ERROR## decode_ent: receive watch dog timer` (`0xD26CC`) at `0x715F8` |
| 4 | `0x7174C` | `decode_ent` per-frame `0x7185A` failure, sets flag `0x200` via `INT 0xD0` |
| 4 | `0x7095A`,`0x70A62`,`0x70B0E`,`0x70B40`,`0x70B80`,`0x70C6C`,`0x70CA2`,`0x70D2A`,`0x70E42`,`0x70EA0`,`0x70F76`,`0x710EC`,`0x71192`,`0x713D8`,`0x714E8`,`0x71D68` | `decode_read` stream-size / request errors, incl. the four `decode_read: stream size over` sites `0x70B2A`, `0x70C8C`, `0x70F60`, `0x7117C` (limit `0x300000` `[code]`), and `decode_read: sps/pps attach error` `0x71338` |

**Every drop / silent-loss condition** `[code]`, from `PLAYBACK-CODEC-MAP.md`
§2–3 and `KNOWLEDGE-MAP.md` §12:

| Condition | Site |
|---|---|
| result index `>= 9` | `0x89DBE` (submit), `0x89E54` (result), `0x71C56` logs `ERROR## decode_cc: vdpb get index over` |
| record valid bit clear | `0x89DBE` returns `0xFE`, `0x89E54` returns `0xFE`; `0x89D8A` clears valid bit |
| 33-entry command ring full | `0x892CE` returns `0xFE` |
| 21-entry result ring full | `0x8942E` returns `0xFE` (`0x8946A`–`0x89470`) |
| NAL size overflow | `0x7195C` logs `ERROR## decode_ent: nal size` (`0xD2670`) |
| free picture-slot queue empty | `0x6A676` / `0x718CC`–`0x718DA` requires return 0 |
| buffer index >= 4 | `0x71880` (`CMP #0x4,R4`) |
| `R6` vs `[0x9D290820]` global count | `0x718B8`–`0x718C2` |
| descriptor state != 1 / != 2 | `0x717FC`, `0x71B4C`–`0x71BFC` |
| GOP descriptor frame count `[desc+0x18]` | `0x71794` loop bound |
| codec error flag `0x1000` | **never waited on** (`KNOWLEDGE-MAP.md` §12) `[code]`; error handlers `0x6A8DE`/`0x6A9F0` copy status halves from `[0x9D28FC28]+0x1C80..+0x1C8A` (`0x6A988`/`0x6AAB0`) |
| matching is by PTS only | `KNOWLEDGE-MAP.md` §12 `[code]` |

**Camera-observed facts to explain** (`KNOWLEDGE-MAP.md` §§9c, 11, 12) `[camera]`:
every clip fails after ~1–2 s on builds with ids 8, 24, 40 + 94 or 95; exit
code 3; 38 frames submitted (USBPLAY), 23 (USBPLAY2), 48 (720p); **after the
first lost picture, every second submitted one is lost**; deterministic per
build, byte-identical replay; stock-rate clips fail too, so bitrate/GOP size
are not the cause.

**What the code says about that shape** `[code]` + `[inference]`: the "every
second" loss is consistent with the **two 33-/21-entry rings**
(`[0x9D313620]`/`[0x9D313624]` command, `[0x9D313628]`/`[0x9D31362C]` result)
and the alternating push/pop helpers `0x892CE`/`0x8935C`, `0x893E2`/`0x8942E`;
the display then exhausts its retry counter and writes exit 3 at `0x72432`.
The **cause of the first lost frame is `[unknown]`** — `0x8942E`'s only caller
is `0x6A880` (which on success posts event 8 via `0x69E50`), and the codec
(result-ring producer) is hardware with a program that is `[guess]`
encrypted. Stock firmware on the same card is still the deciding control
`[unknown]`.

---

## 3. Deliverable 3 — settings bytes, tables and immediates playback reads
### that ids 8/24/40/94/95 or recording settings could influence

**This is the important section: I checked both literal addresses AND indirect
reads through accessor functions and function-pointer tables.** The 1.04
disassembly was swept for all `LDI:32` immediates in the playback code
(`0x50000`–`0x90000`), in the 149-function reachable call graph from 14
playback seeds, and at the patch-site owners.

#### 3a. Id 94 / 95 — DIRECT influence, 12 shared sites in playback code `[code]`

All 12 are `LDI:32` immediates `0x300000` (3,145,728) → `0x600000` (id 94) or
`0x4C0000` (id 95), inside functions **in the playback reader/decoder setup
itself**:

| Site | Owner fn | What the immediate controls |
|---|---|---|
| `0x6E4C4`,`0x6E4D4`,`0x6E4E2`,`0x6E4F0` | `0x6E468` | the four GOP buffer sizes (slot table `0x9D290288`, built by `0x6E96A`); neighbouring sizes `0x400000`, `0x100000`, `0x800000`, `0x200000` are unchanged |
| `0x709E8` | `0x70986` | capacity stored to `[R14-0x024]`, then `0x71550` (buffer handout) |
| `0x70ACA`,`0x70C28`,`0x70DF8`,`0x710A2` | `0x70A36`/`0x70CFE`/`0x70FDA` | load capacities: `R0 = 0x300000 - used` or written to `[desc+8]` |
| `0x70C84`,`0x70F58`,`0x71174` | `0x70BD8`/`0x70CFE`/`0x70FDA` | the **three limit compares** (`CMP R1,R0; BLS`), raising `decode_read: stream size over` and exit 4 |

`0x6E468` (the memory-layout routine) also reads `[0x9D31EEDC]`,
`[0x9D31EED8]`, `[0x9D31EED4]` and calls `0x6E96A` repeatedly — these are
**runtime slot-table pointers, not literal address reads** `[code]`.
`PlayProof` (`tools/fr-harness/PlayProof.java`) already emulates this routine
and the three checks `[emulator]`.

**Id 95's two extra sites** `[code]`: `0x888C0` (recorded in patch DB as
`0x888BE`) and `0x888E2` (`0x888E0`) change `0x600000` → `0x980000`, written
by `0x888A0` into the **playback** stream size `0x5001415C` and the
**recording** stream size `0x5001495C` respectively. `KNOWLEDGE-MAP.md` §13:
the second one is a mistake — keep it stock `[camera]`. **Unit of these size
registers: `[unknown]`.**

#### 3b. Id 24 (64 Mbps) — 72 immediates in `0x63944`; 4 indirect callers `[code]`

The bitrate-setup function `0x63940`/`0x63944` is reached **only** via
function-pointer loads `LDI:32 #0x00063940,R12` at `0x64254`, `0x64D4E`,
`0x6617A`, `0x6C9AA` — all in the **record / video-control** region, none in
the playback call graph `[code]`. So id 24 has **no direct playback reader**.
Its influence on playback is only through the *clips it produces*, and the
stock-rate-clip control rules that out `[camera]` (`KNOWLEDGE-MAP.md` §11).
Note `0x63940` is also 2 bytes before the `0x63944` prologue; treat as the same
function `[code]`.

#### 3c. Id 40 (lossless NEF) — one literal consumer inside the playback region `[code]`

- **`0x5C73C`**: `LDI:32 #0x9D264599,R0; BTSTH #0x8,@R0` — tests the lossless
  flag bit 3, selecting `R9 = 8` or `9` (extra bytes), inside function
  `0x5C6AC` which builds a table/name blob from ROM `0xCD6F8` and `0xDFBF0`.
  This is the **only** read of `0x9D264599` in `0x50000`–`0x90000` `[code]`.
  It is **not** in the 149-function reachable playback call graph (no caller
  of `0x5C6AC` found) — so it is an **indirect/unproven path** `[inference]`.
- The id 40 patch sites themselves live in functions `0x15F596` (writes codec
  config), `0x186374` (encoder table selector, reached via `0x188124`),
  `0x1B207C`, `0x2081F4` (a PTP `ptpFunctionFC46` = NEFcomp_raw handler, which
  **sets/clears** `0x9D264599` at `0x20827C`–`0x20829C`), `0x20B718`,
  `0x235202`, `0x15F1F2` `[code]`. **None** of these are in the reachable
  playback graph `[code]`.
- Therefore id 40 could reach playback only **indirectly through the settings
  byte `0x9D264599`** and its consumers, or through shared codec config state.
  That link is `[inference]`, not proven `[unknown]`.

#### 3d. Id 8 (3-hour LiveView) — no playback reader `[code]`

Site `0x27A352` is a ROM u16 (`0x0384`=900 → `0x2A30`=10800). Its 9 readers are
`0x115BB0`, `0x115BB6`, `0x115BBC`, `0x115C64`, `0x115C7A`, `0x11762E`,
`0x1176A6`, `0x1177A2`, `0x11BCA6` — all in the **auto-off engine**, not in
the playback call graph `[code]`. The nearby playback-region table reads
`0x27A464`–`0x27A4CC` and `0x27A3A4` (`0x11BCA6`) are **different addresses
in the same timeout-table area** `[code]`; note `0x27A348` is documented as
seconds `[camera]` while the other tables read as ms `[code]` — the unit
mismatch is `[unknown]`. No proven id 8 → playback path `[unknown]`.

#### 3e. Other settings bytes / tables playback reads (for completeness)

11 literal settings-RAM refs in the playback region `[code]`:
`0x9D26459B` x2 (`0x52B62`, `0x52D04` — `BTSTH #0x2`),
`0x9D26459E` x2 (`0x609E2`, `0x60B9A` — `BTSTL #0x4`),
`0x9D264478` x2 (`0x7394E`, `0x75066` — descriptor item id 18, 15 B),
`0x9D264585` (`0x51A2E`), `0x9D263924` (`0x5C682`),
`0x9D264599` (`0x5C73C`, id 40 above), `0x9D26459A` (`0x73E46`,
`BTSTH #0x4`), `0x9D26417D` (`0x73FE4`, inside item id 38).
**None of these addresses is a patch site of ids 8/24/40/94/95** `[code]`.

ROM/data tables referenced by playback code `[code]`: `0x300000` x18
(constant), `0x2FD000`, `0x2A3000`, `0x2A8000`, `0x2B2000`, `0x313800`,
`0x325000`, `0x35EDC0`–`0x35EFC8` (a 14-entry pointer/parameter cluster),
`0x27A3A4`/`0x27A464`–`0x27A4CC` (timeout area), `0xCDF54` (8-case action
table), `0xD2C4C` (4-byte NAL prefix), `0xD2CCC` (8-case disp cadence),
`0xD2C60` (GOP-length table per §9b), `0xD1D64` (9-case event table),
`0x356680` (PTP settings-access map, read by `0x20A518`/`0x20A5AA` only
`[code]`).

**Accessor-mediated reads** `[code]`: the settings descriptor table
`0x304D0C` with getters `0x1B4E2A`/`0x1B4F02`/`0x1B4E82` has **zero calls
from the playback region** `[code]`; the codec register accessors
`0x8A912`–`0x8AF18` (setter/getter pairs at stride `0x14` for `0x50014100`…
`0x50014988`) are called from `0x888A0`/`0x89660`/`0x894C0` etc.; the
`sig_sem`/`set_flg`/`clr_flg` syscalls (`0x41F14`/`0x4209C`/`0x42136`) are
reached through the `INT #0x40` vector table `0xDFC00`, not literal addresses
in playback code.

**Recording settings that could influence playback** `[inference]`: the codec
window setup `0x888A0` configures **both** the playback (`0x50014158/5C`) and
recording (`0x50014958/5C`) stream windows from the **same**
`[0x9D325EF0]` base and the same `0x600000` size; id 95 changed both. If the
recording-side window is genuinely shared with playback state (rather than
separate), a recording setting could disturb playback. `KNOWLEDGE-MAP.md` §13
calls the second window the recording one `[camera]`, so this is the leading
**indirect** candidate — but the mechanism is `[unknown]`.

**Net answer to (3):** the only patches with a **proven direct** effect on
playback code are **ids 94/95** (12 sites inside the playback reader plus id
95's two codec-window immediates). ids 8/24/40 have **no proven playback
reader**; id 40 has one unproven indirect path via `0x9D264599` → `0x5C73C`.
Because the two failing builds differ *only* in those 12 values and the two
codec-size edits, and both fail identically, the shared 12 sites remain the
strongest common suspect `[inference]`, with stock firmware as the deciding
control `[unknown]`.

---

## 4. Deliverable 4 — can the emulator run the decode task loop with a modelled codec?

**Short answer: partially, and I tested it.** I built
`tools/fr-harness/CodecLoopProof.java` (read-only emulator harness), with `TBR`
= `0xDFC00` (interrupt vector table), `SSP`/`SP` = `0x9D390000`, a `Codec`
listener on doorbell `0x50010008` and mailbox `0x50018050`, and ran
`decode_cc` `0x71A18` and `decode_ent` `0x71574` for 20,000 steps in two modes
(`INT` = syscalls enabled, `NOP` = replace all 2,251 `INT #0x40` with NOP).

| Run | Result `[emulator]` |
|---|---|
| INT CC | reaches `0x40CBC` (INT#0x40 dispatch) **6×**, `sys_set_flg` `0x4209C` 2×; ends at `0x420EC` inside `sys_set_flg`; **0 visits** to `decode_cc` loop `0x71A40` |
| INT ENT | same: 6 syscall entries, 2 `sys_set_flg`; ends `0x420EE`; **0 visits** to `0x715C6` |
| NOP CC | **1 visit** each to `0x71A40`, `0x71AC4`, `0x71C2C`; then wanders to `0x1E0B7E` |
| NOP ENT | **267 visits** to the `decode_ent` wait `0x715C6` — the loop **does turn**, but with flags never satisfied |

**What this proves** `[code]` + `[emulator]`:
- The emulator's `INT` instruction is fully implemented
  (`FrInstructionSet.java` `0x1F00` → `FrInterruptController.processInterrupt`
  pushes PS/PC to `SSP`, sets `S=0`, and jumps via `TBR+0x3FC-imm*4`). The
  "emulator cannot execute INT #0x40" note in earlier harnesses is a
  **harness choice**, not an emulator limit `[code]`. The vector word for
  INT#0x40 is `0xDFCFC` = `0x40B4C` `[code]`.
- With syscalls enabled, the run enters the real µITRON kernel
  (`sys_set_flg` `0x4209C`, which reads the flag table `0xD42C8`, calls
  `0x41E94`, and loops through `[0x68000910]` wait queues) and **stalls in
  kernel task-state machinery** without returning to the decode loop
  `[emulator]`. So a full decode-loop run needs a **modelled kernel** (task
  switch, wait queues, event flags), not just a modelled codec.
- With INTs NOPed, `decode_ent` **does** turn its loop (267 iterations), but
  the wait never resolves because `0x24D452` (EventPtr_WaitFlag_OR) is a
  NOP'd syscall; no frame is ever submitted (`0x7185A`, `0x6A74E` = 0 visits)
  and the codec listener saw **0 doorbell kicks / 0 mailbox writes**
  `[emulator]`.

**Verdict**: **Yes in principle, no with the existing harnesses.** The
ingredients exist — `MemoryActivityListener` (watchpoints), `BreakTrigger` +
`MemoryValueBreakCondition`, `RangeAccessLoggerActivityListener`,
`FrInterruptController`, and the whole µITRON syscall table now named
(`SYMBOL-TRANSFER-101-TO-104.md` §1) — so a harness could model the codec by
(1) stubbing `0x24D452`/`sys_wai_flg`/`sys_pol_flg` to return a crafted flag
word, (2) on a doorbell kick pushing an index into the result ring
`[0x9D313628]` via `0x8942E`'s semantics, and (3) letting `decode_cc` pop it
through `0x893E2`→`0x89E54`. That would let the alternating-loss behaviour be
reproduced or ruled out **without camera work** `[inference]`. Writing that
harness is analysis tooling (a `.java` file compiled with `javac`), not a
firmware build or flash.

---

## 5. Reproduce / limits

- Disassembly: `d3200-b1-full.asm`; images `decoded-d3200/b830104a.bin`,
  `decoded-d5100/b640101b.bin`; symbol maps `conf/b830101a.dfr.txt`,
  `conf/b640101b.dfr.txt`; patch DB `tools/d3200-0104-patches.json`.
- Harnesses: `tools/fr-harness/CodecLoopProof.java`, `WatchProof.java`,
  `PlayProof.java`, `ChainProof.java`.
- No patch, build of firmware, flash, SD card, USB, commit or push was
  performed for this document. `[camera]` facts are quoted, not new
  observations. D5100 names are `[guess]` throughout. The cause of the first
  lost frame, the codec-size register unit, and the stock-firmware control
  remain `[unknown]`.

# Emulator: running the decode loop with a modelled kernel + codec (2026-12-26)

Purpose: close the open question from `PLAYBACK-CHAIN-TRACED.md` §4 ("can the
emulator run the decode task loop with a modelled codec?"). Built
`tools/fr-harness/DecodeLoopProof.java` (read-only emulator harness; no firmware
image written, no patch/build/flash/SD/USB/git).

All results below are `[emulator]`; the code facts they rely on are `[code]`,
camera facts quoted `[camera]`, unproven links `[inference]`/`[unknown]`.

## 1. What was modelled

1. **Kernel** — all 2,251 `INT #0x40` opcodes NOPed (the existing harness
   convention), then three RTOS helpers stubbed **in emulator memory only**:
   - `0x24D452` (`EventPtr_WaitFlag_OR`): replaced with
     `9F80 00000000` (`LDI:32 #0,R0`), `1440` (`ST R0,@R4`), `C004`
     (`LDI:8 #0,R4`), `9720` (`RET`) — writes flag word 0 to the caller's out
     pointer and returns 0. Verified ABI from the real body: it ends with
     `INT #0x40` `0xD2` (`sys_wai_flg`) at `0x24D4A2`, then `ST R13,@R4` and
     `MOV R12,R4` `[code]`.
   - `0x6AB34` (lock helper → `0x6D666` → `0x60C60`) and `0x24D63C`
     (post-success flag helper): stubbed to `C004 9720` (return 0). Without
     these the run wanders into the kernel scheduler loop at `0x1E0B98`
     `[emulator]`.
2. **Codec** — memory model of the result ring `[0x9D313628]` = `0x9D313800`
   (21 entries, write index at `+0x54`, read index at `+0x60`) and result
   records `[0x9D31364C]` = `0x9D313900` (`0x60` stride, valid bit at `+4`,
   PTS at `+0xC`), matching the real getter `0x89E54` and pop `0x893E2`
   `[code]`. At each `0x71A40` loop top the model optionally delivers one
   completed picture (`ALL`, `ALT` = every second, `NONE`).

   **Correction (2026-12-26, later pass):** the valid bit at `+4` must be
   written as a **BYTE** (`mem.store8`), because `0x89E7A` reads it with
   `LDUB @(4,R0)`. The first version wrote `store32(...,1)`, big-endian
   `00 00 00 01`, so the byte at `+4` was `0`; `0x89E54` returned `0xFE`,
   `0x71C2C` returned `0xFFFFFFFF`, and the loop logged
   `decode_cc: get ribery result error` at `0x71AF6` on every attempt. That
   produced the **false** "0 visits to `0x71B06`" result. All numbers in §2
   below are from the corrected run `[emulator]`.

## 2. Results `[emulator]`

Ran real `decode_cc` `0x71A18` for 60,000 steps each:

| Mode | loop (`0x71A40`) | `0x71C2C` | `0x893E2` | `0x89E54` | **`0x71B06` store** | `0x71B4C` match scan | `0x71BFC` | final ring |
|---|---|---|---|---|---|---|---|---|
| **ALL** | **453** | 227 | 227 | 216 | **192** | 760 | 380 | read 6 / write 12 |
| **ALT** | 457 | 228 | 228 | 227 | **198** | 792 | 396 | read 17 / write 18 |
| **NONE** | 689 | 345 | 345 | **0** | **0** | 0 | 0 | read=write=0 |

`0x71C6E` (descriptor-counter clear) was **0** in all three: the harness
crafted **no state-2 GOP descriptors** at `0x9D290998`, so the PTS match in
`0x71B4C`–`0x71BFC` never succeeds and the cleanup path is not reached. That
is a harness limitation `[emulator]`; a separate agent is crafting that state.

R4 at `0x71AD6` (the get-result return) `[emulator]`:
- ALL: `0xFFFFFFFF` ×262, `0` ×190, `1` ×2
- ALT: `0xFFFFFFFF` ×258, `1` ×198
- NONE: `0xFFFFFFFF` ×688 (always the `0x71AF6` error log path)

So the success path `0x71AD6`→`0x71ADA`/`0x71AF4`→`0x71B06` now runs, and
`0x71B06` reaches the descriptor match scan `0x71B4C` `[emulator]`.

**What this proves:**
- The decode task loop **can be run** with a modelled kernel + codec: 453 real
  iterations of firmware code through `0x24D452` → `0x71C2C` → `0x6A81C` →
  `0x893E2` → `0x89E54` → `0x71B06` → `0x71B4C` `[emulator]`.
- **The codec model is the sole determinant of results**: `NONE` → 0 calls to
  `0x89E54`, 0 to `0x71B06`, 0 to the match scan; `ALL` → 216/192/760. So the
  camera's "no picture in time" exit 3 `[camera]` (`KNOWLEDGE-MAP.md` §11) is
  consistent with results not arriving in the result ring, and the firmware
  code through the returned-picture store works correctly in the emulator
  `[inference]`.
- The `ALL`/`ALT` difference still does **not** reproduce the camera's "every
  second submitted frame lost" pattern: `ALT` reached `0x89E54` 227× and
  `0x71B06` 198× despite delivering only 228 results. The camera's
  alternating loss is therefore **not** explained by a codec that simply skips
  every second result in this single-task run `[inference]` — the display task
  (`decode_disp` `0x71C90`) and its retry counter `0x7241C` were not in this
  harness, so that behaviour (`KNOWLEDGE-MAP.md` §12 `[camera]`) remains
  `[unknown]`.

> **Correction 2026-12-26:** 453 (and 457, 689) are arrivals at the address, not executed passes. `DESC-MATCH-PROOF.md` counts 453 arrivals and 227 executed. The same applies to "453 iterations" further down.

## 3. What this does NOT claim

- No reproduction of the actual failure on camera, and no identification of
  the first lost frame's cause `[unknown]`.
- No claim about ids 8/24/40/94/95 **from this harness**: it ran the **stock**
  decoded image `b830104a.bin` `[emulator]`. A separate comparison applies the
  id 94/95 patch bytes **in emulator memory only** (never writes a patched
  image to disk, never flashes) — see `PATCH-COMPARE-PROOF.md` when it lands.
- `0x89E54` returning a result does not mean a picture was displayed: the
  state-2 descriptor match, `0x725EA` cadence, and display path were not
  modelled in this harness `[emulator]`; `0x71C6E` was never reached. Two
  companion experiments cover those (`DESC-MATCH-PROOF.md`,
  `DISP-TASK-PROOF.md`).
- Stubs are in-memory only; the firmware on disk and in `firmware/` is
  untouched `[code]`.

## 4. Parallel follow-ups (2026-12-26, "do all", running)

The four extensions were split across independent agents with disjoint files:

1. **DONE** — `DESC-MATCH-PROOF.md` + `DescMatchProof.java`: crafted a
   state-2 descriptor (`0x9D290998` state 2, `+0x18`=1, `+0x278`=`0xD320`,
   `+0x368`=1) with byte-valid result records (index 0..8, PTS `0xD320`).
   `FIXED` run reached `0x71B06` 170× and **`0x71C6E` 1×**; `REARM` reached
   `0x71C6E` 151×; `MISMATCH` (PTS `0xBEEF`) reached 0× `[emulator]`.
   **Correction to this document's earlier note:** `0x71B06` needs only a
   valid result record, not a descriptor — the descriptor scan is later
   (`0x71B4C`) `[code]`; the `0x71B06`=0 result was caused by the two record
   bugs (valid-bit byte, index<9), not by missing descriptors `[emulator]`.
   `0x71C6E` also clears descriptor state via its `RET:D` delay slot
   `0x71C8E`, so a descriptor is consumed once `[code]`.
2. **DONE** — `DISP-TASK-PROOF.md` + `DispTaskProof.java`: `decode_cc` +
   `decode_disp` cooperatively scheduled on one emulator (400 ticks per slice,
   0 unsafe switches). The **exit-code-3 path is reached through real firmware
   code**: `0x7241C` logs "retry count over (slow media)", `0x72432` writes
   **exit code 3** to `0x9D29096C`, `0x72442` → `0x7257E` disp task end;
   retry value **97** at `0x7241C` (matches `KNOWLEDGE-MAP.md` §9c's 96 ticks
   `[camera]`). `ALL` reached the 1200-slice limit with no exit, 199 display
   successes, retry counter reset 199× at `0x72514`. `ALT`/`ONE`/`NONE` all
   terminate with exit code 3 `[emulator]`.
   **The alternating pattern was NOT reproduced** unless it was injected: it
   appears only in `ALT`, where the model injected it; no firmware-side
   feedback turns a single loss into an alternating one, so the "one of two
   alternating paths inside the codec stops" hypothesis
   (`KNOWLEDGE-MAP.md` §12 `[inference]`) is **not supported by the FR code**
   `[inference]`. The mechanism, if it exists, is in the codec hardware
   `[unknown]`.
3. **DONE** — `PATCH-COMPARE-PROOF.md` + `PatchCompareProof.java`: stock vs
   id 94 vs id 95, patch bytes applied **in emulator memory only** (verified
   orig→patch at every site). Layout `0x6E468`: 4×3 MB → 4×6 MB (94) /
   4×4.75 MB (95); region-1 use 28.236 → 40.236 / 35.236 MB of 64 MB,
   region 2 constant 58.730 MB; 37 `0x6E96A` writes, only 8 differ,
   **zero overlaps / zero out-of-range** `[emulator]`. Limit ceilings
   `0x300000` → `0x600000`/`0x4C0000`; a 4,514,107-byte GOP goes refused
   (stock) → accepted (94/95) `[emulator]`. id 95 writes `0x980000` into
   **both** `0x5001415C` (playback) and `0x5001495C` (recording, the §13
   `[camera]` mistake) `[emulator]`. The `0x71A18` decode loop is
   **bit-for-bit identical** (453 iterations) in all builds, including the
   ids 8/24/40 control `[emulator]`. Conclusion: the 12 shared sites change
   only the **loading** side, id 95's extras change two codec-window size
   registers — neither explains the quoted `[camera]` failure `[inference]`.
4. `REQUEST-STOCK-FIRMWARE-CONTROL.md` — precise request to Claude Code for
   the camera-side deciding control (camera work is Claude Code-only).

Still open beyond these: model the codec's doorbell (`0x50010008`) / mailbox
(`0x50018050`) instead of injecting at the loop top, so the codec model is
driven by real submits `[unknown]`.

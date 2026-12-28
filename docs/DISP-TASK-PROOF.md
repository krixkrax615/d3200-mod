# Emulator: two cooperatively scheduled playback tasks, `decode_cc` + `decode_disp` (2026-12-26)

**Item 2 of the 4-item emulator experiment.** Built
`tools/fr-harness/DispTaskProof.java` (read-only analysis tooling; compiled with
`javac`, no firmware patch/build/flash/SD/USB/commit/push) and ran it on the
**stock** decoded image `decoded-d3200/b830104a.bin`.

**Result:** `decode_disp` now runs as a real second task alongside `decode_cc`
on one emulator, and the exit-code-3 path `0x7241C` **is reached** through real
firmware code in three of four codec scenarios. A single lost frame causes the
display to stall and give up (exit 3), but **does not** produce the camera's
"every second submitted frame lost" pattern: that pattern only appears when it
is injected into the codec model. All run results are `[emulator]`; code facts
`[code]`; camera facts quoted `[camera]`; unproven links `[inference]`;
unresolved `[unknown]`; D5100-derived names `[guess]`.

---

## 1. Code facts verified before use

All `[code]` from `d3200-b1-full.asm`, ROM words/strings read from
`decoded-d3200/b830104a.bin` at `mem = file offset + 0x40000` (big-endian).

| Address | What was read there | Tag |
|---|---|---|
| `0x71C90`, `0x71C94` | `STM1 (R8,R9,R10,R11)`, `ENTER #0x040` — `decode_disp` prologue | `[code]` |
| `0x71C96`, `0x71CB6`, `0x71CB8`, `0x71CC0`, `0x71CC2`, `0x71CC6`, `0x71CCE`, `0x71CD0` | `R10=0x9D290924`; `R13=0x14`; `R0=[R10+R13]` = `[0x9D290938]`; `CMP #7,R0; BNC:D 0x71D4C`; `R12=0xD2CCC`; `R12=[R12+R13*4]`; `JMP @R12` — 8-case state jump table | `[code]` |
| `0xD2CCC` (ROM dump) | 8 entries `00071CD2 00071CE4 00071CF6 00071D08 00071D3C 00071D18 00071D2A 00071F4E` | `[code]` |
| `0x71CD2`–`0x71CE2` | case 0 sets `[R14-0x01C]=6`, `[R14-0x024]=0`, `[R14-0x02C]=9`, `[R14-0x034]=0x60` (96 = **retry limit**), delay slot of `BRA:D 0x71D4C` | `[code]` |
| `0x71D4C`, `0x71D52`, `0x71D54`, `0x71D56`, `0x71D68` | `CALL 0x725EA`; `CMP #0,R4; BEQ 0x71D7E`; on failure logs `0xD254C` and **writes exit code 4** to `0x9D29096C` | `[code]` |
| `0x71DCA` | main display loop top (waits via `0x24D452`, then flag tests) | `[code]` |
| `0x71E62`–`0x71E76` | `MOV R8,R4`; `R8=[0x9D290964]`; `CMP R4,R8`; `BEQ:D 0x71E78` with delay slot `ST R8,@(R14,-0x038)`; on change clears locals `-0x010..-0x028` | `[code]` |
| `0x71E96`–`0x71EB8` | decode count over: `LD @(R14,-0x010)`, `CMP #0x64` (100), `BC:D 0x71DCA`; else logs `0xD24A4` "ERROR## decode_disp: decode count over (decode error)" and **exit 4** | `[code]` |
| `0x71EE8`–`0x71F1A` | play range over: compares `[0x9D290970]`/`[0x9D290974]` to `[0x9D290820+0x10]`; logs `0xD247C` and **exit 4** | `[code]` |
| `0xD2D04` (ROM dump) | cadence table `0007209A 000720AC 000720B0 000720C4 000720D8 000720D8 000720D8 00072136`; case 0 (`0x7209A`) increments `[R14-0x014]` with bound 4, so one select attempt per 4 display iterations | `[code]` |
| `0xD2D20` (ROM dump) | select table `00072136 000721D0 000721E0 000722C0 00072136 0007237E 000723C6 000721FA` | `[code]` |
| `0x72114`, `0x7211A`, `0x7212A` | `R11=0x14` (20 = "no match" sentinel); `CMP #7,R0`; `R12=0xD2D20` | `[code]` |
| `0x72136`–`0x72160` | first-pass scan of 20 entries `[0x9D290820+0x14+i*0xC]`: `[entry]==1`, `[entry+8]==0`; sets `[R14-0x008]=1`, `R11=i` | `[code]` |
| `0x72174`–`0x721A2` | later-pass scan: `[entry+8] == [0x9D290820+0x10] + [0x9D290924+8]` — **exact next timestamp** | `[code]` |
| `0x723C6`–`0x723F4` | state-6 scan of 20 entries: `[entry]==1` and `[0x9D291BBC] == [entry+8]` (`0x723D8` `LDI:32 #0x9D291BBC,R12`, `0x723E2` `LD @R12,R1`, `0x723E4` `CMP R1,R0`); `R11=0x14` initially | `[code]` |
| `0x72402`–`0x72406` | `LDI:8 #0x14,R0; CMP R0,R11; BC 0x7244A` — `R11 < 20` ⇒ success path | `[code]` |
| `0x72408`–`0x7241A` | `R8=[R14-0x030]` (retry counter), `R0=[R14-0x034]` (limit), `ADD #1,R8`, `CMP R0,R8`, `BHI 0x7241A` (give up if `R8 > limit`); `0x72412` `LDI:32 #0x71DCA,R12`, `0x72418` `JMP:D @R12`, `0x7241A` `ST R8,@(R14,-0x030)` is the **delay slot**, so the incremented counter is stored on both paths | `[code]` |
| `0x7241C` | `LDI:32 #0xD2444,R4`; ROM `0xD2444` = `WARNING## decode_disp: retry count over (slow media)` | `[code]` |
| `0x7242A`, `0x7242C`, `0x72432` | `LDI:8 #3,R0`; `R12=0x9D29096C`; `ST R0,@R12` — **exit code 3** | `[code]` |
| `0x72434`–`0x72448` | `R4=0x37`, `R5=0x200`, `R12=0xD0`, `INT #0x40`, `0x72442` `JMP 0x7257E` | `[code]` |
| `0x7244A`, `0x7246A`, `0x7246C`, `0x72470`, `0x724A0`, `0x724B2` | success path: when `[R14-0x038]==0` calls `0x7272C` and `0x7286A`; `CALL:D 0x7265C` with `R4=R11`; `0x724A0` computes `R11*0xC` and `0x724B2` stores `[entry+8]` into `[0x9D290820+0x10]` (current display timestamp) | `[code]` |
| `0x72514` | `ST R0,@(R14,-0x030)` with `R0=0` (`0x7250C`) — retry counter reset on every success | `[code]` |
| `0x7257E`–`0x725AC` | `CALL 0x69534`, `CALL 0x7281E`, `CALL 0x7264E`, logs `0xD23E0` "decode_disp: disp task end", `LEAVE`/`RET` | `[code]` |
| `0x71B06`–`0x71B42` | `decode_cc` writes `[0x9D290820+0x14+idx*0xC] = 1`, `+4=[R14-0x010]`, `+8=[R14-0x014]` (PTS), and `[0x9D290820+4]=1` — **the shared memory between the two tasks** | `[code]` |
| `0x89E54`, `0x89E7A` | result getter: index `< 9`; `LDI:8 #4,R13; LDUB @(R13,R0),R0` reads valid **byte** at `record+4`; `record+0xC` → `dest+8` (PTS) | `[code]` |
| `0x893E2` | pops 21-entry ring at `[0x9D313628]`, write `+0x54`, read `+0x60` | `[code]` |
| `0x705DE` | only writer of `0x9D291BBC` (`ST R4,@R12`), from a control-side task not in this harness | `[code]` |

**Camera facts used as context, not as emulator results** `[camera]`:
`KNOWLEDGE-MAP.md` §9c — display wants the exact next timestamp, gives up after
96 ticks (~4 s) with "slow media", one lost frame is enough; §11 — exit code 3
and 38/23/48 frames submitted; §12 — after the first loss every other submitted
frame gets no result (7 USB snapshots), matching is by PTS only.

---

## 2. Cooperative scheduler design `[emulator]`

One `FrEmulator` + one `FrCPUState` cannot hold two register sets, so the
harness multiplexes them over a single shared `DebuggableMemory`.

1. **Contexts.** Two saved sets of `FrCPUState.getReg/setReg` for registers
   `0..21` (`NUM_STD_REGISTERS`: `SP=15`, `TBR=16`, `RP=17`, `SSP=18`, `USP=19`,
   `MDH/MDL=20/21`), plus `getPc/setPc` and `getPS/setPS` (PS carries CCR,
   SCR, ILM; `setCCR` re-aliases `R15` to `SSP`/`USP`). Restore order: `setPS`,
   then all 22 `setReg`, then `setPc`. `0x71A18` (`decode_cc`) uses
   `SP=0x9D390000`/`RP=0x9D380020`; `0x71C90` (`decode_disp`) uses
   `SP=0x9D388000`/`RP=0x9D380024`; both `TBR=0xDFC00`.
2. **Safe switch points.** `Emulator.context` (via reflection) holds pipeline
   state across ticks: `nextPc`, `nextReturnAddress`,
   `nextReturnAddressTargetRegister`, `cycleIncrement`, `delaySlotDone`
   (`FrEmulator.onClockTick`). A switch happens only when `nextPc == null`,
   `cycleIncrement <= 1` and no pending return address — i.e. after a
   delayed branch has completed. All runs reported `unsafeSwitches=0`.
   Without this, the delay slot of the other task's `0x72418 JMP:D` /
   `0x71AD2 CALL:D` corrupts the switched task `[emulator]`.
3. **Slices.** Alternate `N=400` `onClockTick()` calls per task (cc, disp, cc,
   disp…); between slices `codecTick()` models one codec submission tied to the
   cc slice, paced by `submitEvery=3` cc slices so the reader's rate roughly
   matches the display's cadence (`0x7209A` bound 4 display iterations per
   select). This pacing is a **model choice** `[emulator]`: with one submission
   per cc slice, early results overwrite the 9-slot picture-index cycle before
   the display's select scan (`0x72136`/`0x72174`), and even `ALL` reaches
   `0x7241C` — a harness rate artefact, not a firmware finding `[emulator]`.
4. **Modelled kernel / display helpers** (in emulator memory only, as in
   `DecodeLoopProof`): all 2,251 `INT #0x40` opcodes NOPed; `0x24D452` stubbed
   to `9F80 00000000 1440 C004 9720` (writes 0 to `[R4]`, returns 0);
   `0x6AB34` and `0x24D63C` stubbed to `C004 9720`. Two extra stubs were
   needed: `0x725EA` (called at `0x71D4C`) and `0x7265C` (called at `0x72470`)
   are display-driver paths into `0x6D690`/`0x6D6D4`/`0x6D794`; they are
   stubbed to return 0 so `0x71D54` and `0x72474` take their OK branches.
   Without them the disp task exits 4 at `0x71D68` immediately `[emulator]`.
5. **Modelled codec** (same ring as `DecodeLoopProof`): `[0x9D313628]` =
   `0x9D313800` (21 entries, write `+0x54`, read `+0x60`),
   `[0x9D31364C]` = `0x9D313900` (`0x60` stride). Each delivery writes ring
   entry `pic = delivered % 9` (must be `< 9` for `0x89E5A`), valid word and
   **valid byte** at `REC+pic*0x60+4`, PTS at `+0xC`, `+0x40` at `+0x40`.
   PTS = submission number - 1 (so PTS starts at 0, matching the first-pass
   scan at `0x7214E`). Note: `store32` is big-endian, so `store32(+4,1)` puts
   the 1 at byte `+7`; `0x89E7A`'s `LDUB` reads byte `+4`, hence the extra
   `store8(+4,1)` — without it every getter returns `0xFFFFFFFE` and no result
   reaches `0x71B06` `[emulator]`.
6. **Crafted state.** `[0x9D290938]=0` (jump table `0xD2CCC` case 0 → retry
   limit `0x60`=96, matching the camera's 96 ticks `[camera]`);
   `[0x9D290964]=0` (live state → `0xD2D20` case 0 → `0x72136`/`0x72174`
   exact next timestamp); `[0x9D29092C]=1` (frame step used at `0x7219C`);
   `[0x9D290820+4]=1` (skips the `0x71E96` decode-count-over path);
   `[0x9D290820+0x10]=0` (current display PTS);
   `[0x9D290970]=0` and `[0x9D290974]=0xFFFFFFFF` (so `0x71EE8`–`0x71F02`
   cannot trigger play-range-over); `[0x9D290948]=0`, `[0x9D291BB4/BB8/BC0]=0`;
   four GOP descriptors `0x9D290998+i*0x3E0` zeroed; 20 display entries
   `0x9D290820+0x14+i*0xC` zeroed; exit code word `0x9D29096C`=0.
   `0x9D291BBC` (=0) is unused in live state 0; its writer `0x705DE` belongs to
   a control task that is absent `[code]`.
7. **Observability.** PC after every tick is counted per task; the retry
   counter `[R14-0x030]` is read at `0x72402` and `0x7241C`; PTS consumed by
   the display is read after `0x724B2`; PTS seen by `decode_cc` is read at
   `0x71B06` from `[R14-0x014]`. Exit-3 runs continue for 240 extra ticks so
   `0x7257E` (and the `BreakPointCondition` at `STOP_DISP`) are observed.

### Verification of the requested semantics

All seven "known semantics" in the task were checked against the disassembly
(table in §1) before use `[code]`: `0x71C90` `ENTER #0x40`, `[0x9D290924+0x14]`
→ `0xD2CCC` (8 cases), `0x725EA` at `0x71D4C`, the `0x72402` 20-entry bound,
the `0x7240A`–`0x72410` retry/limit logic, `0x7241C`/`0xD2444`, exit code 3 at
`0x7242C`/`0x72432`, `INT #0x40` `0xD0` with `R4=0x37`/`R5=0x200`, and
`0x72442` → `0x7257E`. The two competing exit-4 paths and the `0x723C6`
20-entry scan were also confirmed. The `0xD2CCC`, `0xD2D04`, `0xD2D20` ROM
tables and the `0xD2444`/`0xD24A4`/`0xD247C`/`0xD23E0` strings were read from
the decoded image `[code]`.

---

## 3. Run results `[emulator]`

Command form (all four used `sliceTicks=400`, `maxSlices=1200`,
`submitEvery=3`, `lostAtPts=32`, `liveState=0`):

```
java -cp $cp DispTaskProof <image> <ALL|ALT|ONE|NONE> 400 1200
```

| | **ALL** | **ALT** (every 2nd) | **ONE** (drop PTS 32) | **NONE** | **ALL, liveState=6** (diagnostic) |
|---|---|---|---|---|---|
| submitted / delivered / dropped | 200 / 200 / 0 | 61 / 30 / 31 | 97 / 96 / 1 | 55 / 0 / 55 | 72 / 72 / 0 |
| first lost PTS | none | 0 | 32 | 0 | none |
| slices / ticks cc / ticks disp | 1200 / 240791 / 240208 | 370 / 74097 / 73893 | 582 / 116745 / 116206 | 333 / 66642 / 66435 | 436 / 87481 / 87224 |
| **`0x7241C` log visits** | **0** | **1** | **1** | **1** | **1** |
| **`0x72432` exit-3 store visits** | **0** | **3** | **3** | **3** | **3** |
| **exit code `0x9D29096C`** | **0** | **3** | **3** | **3** | **3** |
| `0x72402` select-site visits (cc/disp) | 397 (0/397) | 194 (0/194) | 252 (0/252) | 194 (0/194) | 99 (0/99) |
| `0x7241A` retry-counter stores | 99 | 98 | 111 | 98 | 98 |
| retry value at last `0x72402` | 1 | 96 | 96 | 96 | 96 |
| **retry value at `0x7241C`** | n/a | **97** | **97** | **97** | **97** |
| max retry seen (any frame) | 1 | 97 | 97 | 97 | 97 |
| `0x72514` retry resets | 199 | 0 | 32 | 0 | (2 successes) |
| `0x7244A` success-path visits | 398 | 0 | 64 | 0 | 4 |
| display PTS consumed (`0x724B2`+1) | 199 (`0..198`) | 0 | 32 (`0..31`) | 0 | 2×PTS 0 |
| final current PTS / wanted PTS | 198 / 199 | 0 / 1 | 31 / **32** | 0 / 1 | 0 / 1 |
| `0x7257E` (`disp task end`) | 0 | 2 | 2 | 2 | 2 |
| `0x7272C` | 398 | 0 | 64 | 0 | 0 |
| `0x71E62` | 906 | 300 | 435 | 300 | n/a |
| `0x723C6` (state-6 scan) | 0 | 0 | 0 | 0 | **198** |
| `0x71B06` (`decode_cc` result store) | 398 | 60 | 190 | 0 | n/a |
| `0x89E54` (getter) | 199 | 30 | 95 | 0 | n/a |
| `0x71DCA` (disp loop) | 505 | 104 | 181 | 104 | n/a |
| `0x71EA2`/`0x71EB8`/`0x71F04`/`0x71F1A`/`0x7248E` (exit-4 paths) | 0 | 0 | 0 | 0 | n/a |
| ring read / write | 10 / 11 | 9 / 9 | 11 / 12 | 0 / 0 | 9 / 9 |
| `unsafeSwitches` / `breakHits` | 0 / 0 | 0 / 1 | 0 / 1 | 0 / 0 | 0 / 1 |

* "visits" = PC observed after a clock tick, so a single control-flow event can
  contribute 2 visits (branch into an address, then execute it) `[emulator]`.
* `ALT`/`ONE`/`NONE`/`liveState=6` terminate through `0x72442` → `0x7257E` →
  `0x725AC` `RET` into `STOP_DISP` (`0x9D380024`) and hit the
  `BreakPointCondition`; `NONE` was stopped by the 240-tick exit tail before
  the breakpoint `[emulator]`.
* `ALL` reached the 1200-slice limit with **no exit code**, 199 display
  successes, and retry counter reset 199 times at `0x72514` `[emulator]`.

### Loss pattern of the observed result stream (`[emulator]`)

`R` = decode_cc saw a result for that PTS at `0x71B06`, `.` = no result; PTS 1..64:

```
ALL   RRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRR
ALT   R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R.R..
ONE   RRRRRRRRRRRRRRRRRRRRRRRRRRRRRRR.RRRRRRRRRRRRRRRRRRRRRRRRRRRRRRRR
NONE  .......................................................
```

| | losses total | losses spaced exactly 2 apart | every-second-after-first |
|---|---|---|---|
| ALL | 2 (tail only) | 0 | 0 |
| ALT | 31 (PTS `0,2,4,…60`) | **29** | **29** |
| ONE | 3 (PTS 32 + 2 tail) | **0** | 1 (tail artefact) |
| NONE | 55 (all) | 0 | 27 (trivially, all lost) |

---

## 4. Was the "every second submitted frame lost" pattern reproduced?

**No, not from one lost frame.** The `ONE` scenario drops exactly one frame
(PTS 32) and then returns all 96 others; `decode_cc` executes `0x71B06` for
PTS `33..96` with no gaps, `losses spaced exactly 2 apart = 0`, and the loss
stream has a single hole. What the single loss *does* cause is the display
stall: final current PTS 31, wanted PTS 32 (`0x72174`–`0x721A2`), retry counter
96 at the last `0x72402` then 97 at `0x7241C`, exit code 3 at `0x72432`
`[emulator]`. This is consistent with `KNOWLEDGE-MAP.md` §9c's "display wants
the exact next timestamp; after 96 ticks (~4 s) it gives up, 'slow media'. One
lost frame is enough" `[camera]` — but that consistency is `[inference]`, not a
camera reproduction.

The alternating shape appears **only** in `ALT`, where it was injected into the
codec model (`submitted % 2 == 0`), producing 29 consecutive loss-pairs spaced
2 apart `[emulator]`. The camera's "after the first loss every other submitted
frame gets no result (7 USB snapshots)" is `[camera]`; its weakly inferred
cause is "one of two alternating paths inside the codec stops"
(`KNOWLEDGE-MAP.md` §12) `[inference]`; the codec program `0xB1400`-`0xCD224`
looks encrypted `[guess]`, and the only producer path traced is `0x8942E` ←
`0x6A880` `[code]`. With the two CPU tasks and the shared rings modelled here,
no firmware-side feedback turns a single loss into an alternating one
`[emulator]`; therefore the alternating mechanism, if it exists, is **not in
these two tasks' visible code paths** `[inference]`, and its location is
`[unknown]`.

`0x723C6` (the 20-entry scan comparing `[0x9D291BBC]` to `[record+8]`) is
never visited at `liveState=0` because `0xD2D20` case 0 selects `0x72136`.
The `liveState=6` diagnostic reaches it 198 times and also exits 3, because
`0x705DE` (the only writer of `[0x9D291BBC]`) is a control task not present in
the harness, so the wanted timestamp never advances `[emulator]` + `[code]`.

---

## 5. What this does and does not claim

- **Does:** the cooperative scheduler works (0 unsafe switches, both tasks'
  real code executed: `0x71A40` 2401 times, `0x71DCA` 505 times in `ALL`),
  sharing `0x9D290820` via `0x71B06` → `0x72136`/`0x72174` → `0x724A0`
  `[emulator]`. `0x7241C`, `0x7242A`, `0x72432`, `0x72434`, `0x72442` and
  `0x7257E` all execute on the exit-3 path, and `0x9D29096C` = 3 `[emulator]`.
- **Does not:** claim anything about the camera hardware or a patched build.
  The runs use the stock decoded image; no patch ids 8/24/40/94/95 were applied
  `[emulator]`. No claim that `0x7272C`/`0x7286A`/`0x7265C` display behaviour is
  faithful — `0x7265C` and `0x725EA` are modelled stubs `[emulator]`.
- All stubs and crafted words are in emulator memory only; the image on disk
  and every file in `firmware/` is untouched `[code]`. No flash, SD, USB,
  commit or push was performed `[emulator]`.
- **Correction to an existing note** `[emulator]`: re-running
  `DecodeLoopProof.java` (`ALL` mode, 60,000 steps, this session) gives
  `0x71B06 = 192` visits, not 0; `DECODE-LOOP-EMULATED.md` §2 says 0 in all
  three modes and attributes it to missing state-2 descriptors. In the
  disassembly `0x71B06` is *before* the descriptor match (`0x71B4C`–`0x71BFC`),
  so descriptor state cannot prevent it `[code]`. The present harness also runs
  `0x71B06` with zero descriptors (e.g. 190 visits in `ONE`) `[emulator]`.

---

## 6. Ranked unknowns

1. `[unknown]` **Cause of the first lost frame and of the camera's alternating
   loss** — `KNOWLEDGE-MAP.md` §12 `[camera]`; no firmware-side reproduction in
   either task, and the codec producer (`0x8942E` ← `0x6A880` `[code]`;
   encrypted program `0xB1400`-`0xCD224` `[guess]`) is unmodelled.
2. `[unknown]` **What the control task writes to `0x9D291BBC`** at `0x705DE`
   `[code]` — the state-6 exact-timestamp path stalls without it, so the
   liveState=6 result is a harness artefact `[emulator]`. A third task
   (`decode_read`/control) would be needed.
3. `[unknown]` **Real task-switch cadence / clock rates.** `N=400` ticks and
   `submitEvery=3` are model choices; the display's cadence table `0xD2D04`
   case 0 bound 4 is `[code]`, but its physical time unit and the codec's
   return latency are not `[code]`. The "96 ticks ≈ 4 s" equivalence is
   `[camera]`, not established here.
4. `[unknown]` **Whether `0x71C6E`/state-2 descriptor matching matters.** No
   state-2 GOP descriptors were crafted (`0x9D290998+i*0x3E0` = 0), so
   `0x71C6E` had 0 visits in every run `[emulator]`; the descriptor loop
   `0x71B4C`–`0x71BFC` still ran (`0x71B4C` = 1592 visits in `ALL`) `[code]`.
5. `[unknown]` **Meaning of the four jump-table case constants** `(6,0,9,0x60)`
   etc. at `0x71CD2`–`0x71D4A`; `PLAYBACK-CODEC-MAP.md` §3 already marks
   "GOP/frame-rate cadences?" as `[unknown]` `[code]` + `[unknown]`.
6. `[unknown]` **Stock-firmware control on camera** (`KNOWLEDGE-MAP.md` §11)
   and the codec-size register unit (`0x5001415C`) `[camera]`/`[unknown]` —
   untouched by this harness.

---

## 7. Reproduce

```
$jar="...\nikon-firmware-tools\Java\Emulator\batch_build\NikonEmulator.jar"
$libs="...\nikon-firmware-tools\Java\Emulator\lib\*"
$cp="...\tools\fr-harness;$jar;$libs"
javac -cp "$jar;$libs" -d "...\tools\fr-harness" "...\tools\fr-harness\DispTaskProof.java"
java -cp $cp DispTaskProof "...\decoded-d3200\b830104a.bin" ALL  400 1200
java -cp $cp DispTaskProof "...\decoded-d3200\b830104a.bin" ALT  400 1200
java -cp $cp DispTaskProof "...\decoded-d3200\b830104a.bin" ONE  400 1200
java -cp $cp DispTaskProof "...\decoded-d3200\b830104a.bin" NONE 400 1200
java -cp $cp DispTaskProof "...\decoded-d3200\b830104a.bin" ALL  400 1200 false 6
```

Optional args: `<sliceTicks> <maxSlices> <debug> <liveState>`; `debug=true`
prints the `LDUB` valid-byte, getter return and per-scan display-table dumps.

# Emulator: STOCK vs patch id 94 vs patch id 95 (item 3 of 4, 2026-12-26)

Purpose: find what the 12 shared playback sites and id 95's two extra
codec-window sites actually change in playback behaviour, by running the
firmware's own routines in the emulator with patch bytes applied **in memory
only**. Harness: `tools/fr-harness/PatchCompareProof.java` (compiled with
`javac`, analysis tooling). Deliverable: this file.

**Safety:** every `mem.store32` / `mem.store16` of a patch byte happens on a
fresh `DebuggableMemory` **after** `loadFile(decoded-d3200/b830104a.bin,
0x40000)`. No patched `.bin` was written, `saveToFile` / `patch-firmware.js`
were never called, no flash, SD, USB, commit or push. The decode-loop runs also
NOP `INT #0x40` and stub three RTOS helpers **in that emulator instance's
memory** (the `DecodeLoopProof` convention) — these are harness models, not
patch bytes. The stock image and all project files other than the two files in
this task are untouched.

**Confidence legend (used on every claim below, with the address read):**
`[camera]` = quoted from `KNOWLEDGE-MAP.md` §§9c/11/12/13 or
`PLAYBACK-CHAIN-TRACED.md` §2 (user/camera/USB observation, **not reproduced
here**); `[emulator]` = typed result printed by `PatchCompareProof`; `[code]` =
line read in `d3200-b1-full.asm` / patch DB
`tools/d3200-0104-patches.json` / decoded image; `[guess]` = D5100-derived
name; `[unknown]` = not determined. No `[emulator]` or inference is promoted to
`[camera]`. D5100-derived names (`decode_cc`, `decode_read`, `movie_play`,
`mp4_GetMovieInformation`, …) are `[guess]` wherever they appear in the source
docs; this document uses addresses instead.

Reproduce (PowerShell):
```
$jar="%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\batch_build\NikonEmulator.jar"
$libs="%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\lib\*"
$cp="%USERPROFILE%\Projects\d3200-mod\tools\fr-harness;$jar;$libs"
javac -cp "$jar;$libs" -d "%USERPROFILE%\Projects\d3200-mod\tools\fr-harness" "%USERPROFILE%\Projects\d3200-mod\tools\fr-harness\PatchCompareProof.java"
java -cp $cp PatchCompareProof "<image>"
```
Four builds were run: `STOCK`, `ID94`, `ID95`, `ID95+CTRL` (id 95 plus the
optional control ids 8/24/40). Region bases are the `PlayProof` model
`R1=0x84000000`, `R2=0x88000000` stored into `0x9D31EEDC`/`0x9D31EED8`
`[emulator]`; `KNOWLEDGE-MAP.md` §13 reports `0x80000000` / `0xC089B800` for
the camera `[code]`. **All sizes, offsets, deltas and pass/fail outcomes below
are base-independent**, so the model does not affect the comparison; the
choice of absolute base is `[unknown]` on the camera.

---

## 1. In-memory patch application (verified site by site)

DB parse `[emulator]`: id 8 = 1 change, id 24 = 72, id 40 = 18, id 94 = 12,
id 95 = 14. `mem = file_offset + 0x40000`, `file_idx = 1`, big-endian
`[code]`. For **every** site: `load32(site)` before == DB `orig`, then
`store32(site, patch)` (or `store16` for the 2-byte control sites), then
`load32/site` after == DB `patch`; all rows printed `verified=OK`
`[emulator]`. Applied counts: `ID94` 12, `ID95` 14, `ID95+CTRL` 105
(14+1+72+18), `STOCK` 0 `[emulator]`.

| mem site (opcode addr `[code]`) | role read in disassembly `[code]` | orig | id 94 patched | id 95 patched |
|---|---|---|---|---|
| `0x6E4C4` (`0x6E4C2`) | `0x6E468` GOP buffer 0 size, `LDI:32 …,R7` | `00300000` | `00600000` | `004C0000` |
| `0x6E4D4` (`0x6E4D2`) | `0x6E468` GOP buffer 1 size | `00300000` | `00600000` | `004C0000` |
| `0x6E4E2` (`0x6E4E0`) | `0x6E468` GOP buffer 2 size | `00300000` | `00600000` | `004C0000` |
| `0x6E4F0` (`0x6E4EE`) | `0x6E468` GOP buffer 3 size | `00300000` | `00600000` | `004C0000` |
| `0x709E8` (`0x709E6`) | `0x70986` capacity → `[R14-0x024]` | `00300000` | `00600000` | `004C0000` |
| `0x70ACA` (`0x70AC8`) | `0x70A36` capacity, `0x70ACE SUB R11,R0` | `00300000` | `00600000` | `004C0000` |
| `0x70C28` (`0x70C26`) | `0x70BD8` capacity written to `[desc+8]` (`0x70C2E`) | `00300000` | `00600000` | `004C0000` |
| `0x70DF8` (`0x70DF6`) | `0x70CFE` load capacity | `00300000` | `00600000` | `004C0000` |
| `0x710A2` (`0x710A0`) | `0x70FDA` load capacity | `00300000` | `00600000` | `004C0000` |
| `0x70C84` (`0x70C82`) | limit compare `CMP R1,R0` at `0x70C88`, error site `0x70C8C` | `00300000` | `00600000` | `004C0000` |
| `0x70F58` (`0x70F56`) | limit compare `0x70F5C`, error site `0x70F60` | `00300000` | `00600000` | `004C0000` |
| `0x71174` (`0x71172`) | limit compare `0x71178`, error site `0x7117C` | `00300000` | `00600000` | `004C0000` |
| `0x888C0` (`0x888BE`) | `0x888A0` playback-branch `LDI:32 …,R4` → `0x5001415C` via `0x8AB38` | `00600000` | unchanged | `00980000` |
| `0x888E2` (`0x888E0`) | `0x888A0` recording-branch `LDI:32 …,R4` → `0x5001495C` via `0x8AE32` | `00600000` | unchanged | `00980000` |

Patch DB notes for id 95 call the two extra sites `0x888BE`/`0x888E0`
`[code]`; those are the `LDI:32` opcode starts, the immediate words are at
`0x888C0`/`0x888E2` `[code]`. All 12 shared sites are `00 30 00 00` →
`00 60 00 00` (id 94) or `00 4C 00 00` (id 95); no opcode, register or
branch byte was changed `[code]`. The three limit compares do change a branch
outcome `[emulator]`; that is the `BRICK-SAFETY` §2 exception the user allowed
`[code]`, and here it applies only in emulator memory.

---

## 2. Comparison 1 — real memory-layout routine `0x6E464`/`0x6E468`

`0x6E468` is `ENTER #0x008`; the run starts at the prologue `0x6E464`
(`STM1`) as in `PlayProof` `[code]`/`[emulator]`. It calls `0x6E96A` 37 times
`[emulator]`. At `0x6E984` that helper does `ST R4,@R5` (the slot entry), its
`RET:D` delay slot at `0x6E988` does `ADD R7,R4` (advance cursor by the size),
and `0x6E96E`–`0x6E982` round R4 up to `0x400` when `R6==1` `[code]`. The
harness recorded the entry registers at each `0x6E96A` and read the stored
word afterwards: **37/37 stored == aligned entry R4**, 2 alignment roundups
(calls 4 and 34), 34/36 consecutive cursor advances equal
`stored + R7`; the 2 exceptions are explicit cursor resets — `0x6E532`
`LD @R10,R4` (switch to region 2) and `0x6E854` `LD @(R13,R8),R4` with
`R13=0x100` `[code]`/`[emulator]`.

Other writes from the same run `[emulator]`/`[code]`:
`0x9D31EED4` = `[S+0x2C]-[S]` (`0x6E8CC`–`0x6E8D6`), `0x9D31EED0` =
`[S+0x108]-[S+0x30]` (`0x6E8D8`–`0x6E8E6`), `0x9D290280` and `0x9D290284`
zeroed at `0x6E8C0`/`0x6E8C8`, and the derived display-picture slots
`S+0x64`–`0xF8` computed at `0x6E608`–`0x6E8AA` from `[S+0x60]` plus fixed
strides `0x2FD000`, `0x154000`, `0x70800` `[code]`.

### Slot table `S = 0x9D290288` (absolute addresses are the modelled R1 base)

| slot | stock | id 94 | id 95 | size-to-next stock / id94 / id95 |
|---|---|---|---|---|
| `S+0x00` file buffer | `84000000` | `84000000` | `84000000` | `00000000` / `00000000` / `00000000` |
| `S+0x04` work | `84000000` | `84000000` | `84000000` | `0000A410` / `0000A410` / `0000A410` |
| `S+0x08` | `8400A410` | `8400A410` | `8400A410` | `000323F0` / `000323F0` / `000323F0` |
| `S+0x0C` | `8403C800` | `8403C800` | `8403C800` | `00400000` / `00400000` / `00400000` |
| `S+0x10` | `8443C800` | `8443C800` | `8443C800` | `00100000` / `00100000` / `00100000` |
| **`S+0x14` group buffer 0** | `8453C800` | `8453C800` | `8453C800` | `00300000` / `00600000` / `004C0000` |
| **`S+0x18` group buffer 1** | `8483C800` | `84B3C800` | `849FC800` | `00300000` / `00600000` / `004C0000` |
| **`S+0x1C` group buffer 2** | `84B3C800` | `8513C800` | `84EBC800` | `00300000` / `00600000` / `004C0000` |
| **`S+0x20` group buffer 3** | `84E3C800` | `8573C800` | `8537C800` | `00300000` / `00600000` / `004C0000` |
| **`S+0x24`** (end of 4 buffers) | `8513C800` | `85D3C800` | `8583C800` | `00100000` / `00100000` / `00100000` |
| **`S+0x28`** | `8523C800` | `85E3C800` | `8593C800` | `00A00000` / `00A00000` / `00A00000` |
| **`S+0x2C`** (region-1 end) | `85C3C800` | `8683C800` | `8633C800` | — |
| `S+0x30` (region-2 base) | `88000000` | `88000000` | `88000000` | `00000000` all |
| `S+0x34` | `88000000` | `88000000` | `88000000` | `00C00000` all |
| `S+0x38`–`0x5C` (9 pictures) | `88C00000`…`88DA7000` | identical | identical | `0002F000` each |
| `S+0x60` display block base | `88DD6000` | `88DD6000` | `88DD6000` | block size `01AE5000` (`0x6E5D0`) |
| `S+0x64`–`0x84`, `0x88`–`0xA8`, `0xAC`–`0xF8` | derived from `[S+0x60]` | identical | identical | strides `002FD000`, `00154000`, `00070800` |
| `S+0xFC`, `S+0x100`, `S+0x108`, `S+0x10C`…`S+0x124` | `8A8BB000`, `8ACBB000`, `8BABB000`, …`8B8D4000` | identical | identical | `00400000`, `00E00000`, 0, … |
| **`S+0x104`** (region-1 area) | `85A3C800` | `8663C800` | `8613C800` | `0x6E96A` R7 `00200000` all (size-to-next column is cross-region, not meaningful) |

The only slot addresses that differ between the three builds are
`S+0x18`, `0x1C`, `0x20`, `0x24`, `0x28`, `0x2C`, `0x104` `[emulator]`;
all region-2 slots and all derived display slots are byte-identical
`[emulator]`. `S+0x14` (buffer 0) does **not** move `[emulator]`.

### The 8 of 37 `0x6E96A` writes that differ

| call# | slot off | size R7 stock / id94 / id95 | stored stock / id94 / id95 |
|---|---|---|---|
| 6 | `014` | `00300000` / `00600000` / `004C0000` | `8453C800` / `8453C800` / `8453C800` |
| 7 | `018` | `00300000` / `00600000` / `004C0000` | `8483C800` / `84B3C800` / `849FC800` |
| 8 | `01C` | `00300000` / `00600000` / `004C0000` | `84B3C800` / `8513C800` / `84EBC800` |
| 9 | `020` | `00300000` / `00600000` / `004C0000` | `84E3C800` / `8573C800` / `8537C800` |
| 10 | `024` | `00100000` all | `8513C800` / `85D3C800` / `8583C800` |
| 11 | `028` | `00800000` all | `8523C800` / `85E3C800` / `8593C800` |
| 12 | `104` | `00200000` all | `85A3C800` / `8663C800` / `8613C800` |
| 13 | `02C` | 0 (marker) all | `85C3C800` / `8683C800` / `8633C800` |

### Region usage, overlap, out-of-range `[emulator]`

| | stock | id 94 | id 95 | id 95+CTRL |
|---|---|---|---|---|
| region 1 used `[0x9D31EED4]` | `01C3C800` = **28.236 MB** | `0283C800` = **40.236 MB** | `0233C800` = **35.236 MB** | `0233C800` |
| region 2 used `[0x9D31EED0]` | `03ABB000` = 58.730 MB | `03ABB000` | `03ABB000` | `03ABB000` |
| `0x6E902` (region1 ≤ `0x4000000`) | true | true | true | true |
| `0x6E922` (region2 ≤ `0x4000000`) | true | true | true | true |
| `0x6E93C` `[S+124]-[S+10C]` = `00C19000` ≤ `0xE00000` | true | true | true | true |
| consecutive `0x6E96A` region overlaps | 0 | 0 | 0 | 0 |
| cursor regions beyond 64 MB | 0 | 0 | 0 | 0 |
| slot addresses outside both 64 MB regions | 0 | 0 | 0 | 0 |
| derived display groups inside `[S+0x60]+0x1AE5000` (`8A8BB000`) | true ×3 | true ×3 | true ×3 | true ×3 |

So the `KNOWLEDGE-MAP.md` §9b/§13 figures **28.2 MB stock, 40.2 MB with id 94
of a 64 MB reservation** are confirmed `[emulator]`, id 95 sits between them at
35.236 MB, and the CPU-side layout shows no overlap or out-of-range address in
any build `[emulator]` (matching §13 `[code]`). `0x71550` still returns exactly
the four group-buffer slot values in all four builds `[emulator]`.

---

## 3. Comparison 2 — the three limit checks and the fourth `0x70B2A`

`PlayProof` pattern: synthetic collected stream size in `[0x9D381000+8]`,
pass/fail breakpoints at `0x70CB4`/`0x70C8C` (from `0x70C7E`),
`0x70F88`/`0x70F60` (from `0x70F52`), `0x711A4`/`0x7117C` (from `0x7116E`)
`[code]`/`[emulator]`. The fourth check's threshold is **not invented**: the
real prologue `0x70A30`–`0x70AD6` was run to a breakpoint, giving
`[R14-0x00C] = [0x70ACA] - R11` with `R11=8` from `0x70A8A` (`ADD #0x8,R11`)
and zeroed `0x9D291B70`/`0x9D291B78` `[code]`/`[emulator]`; then the compare at
`0x70B20`–`0x70B28` (error site `0x70B2A`, pass `0x70B52`) was run with a
synthetic frame at `0x9D382C00`.

| build | capacity immediate `[0x70ACA]` `[emulator]` | 4th-check threshold `[R14-0xC]` `[emulator]` |
|---|---|---|
| STOCK | `00300000` | `002FFFF8` (3,145,720) |
| ID94 | `00600000` | `005FFFF8` (6,291,448) |
| ID95 / ID95+CTRL | `004C0000` | `004BFFF8` (4,980,728) |

`[0x70C84]`, `[0x70F58]`, `[0x71174]` read back as `00300000` (stock),
`00600000` (id 94), `004C0000` (id 95) `[emulator]`. All three compares agree
on every size (they are `CMP R1,R0; BLS` with the same immediate value at their
three sites `[code]`).

| synthetic size | stock 3 compares | stock 4th | id94 3 compares | id94 4th | id95 3 compares | id95 4th |
|---|---|---|---|---|---|---|
| 1,519,088 | T | T | T | T | T | T |
| 3,145,728 (`0x300000`) | T | **F** | T | T | T | T |
| 4,514,107 (PLAY64 GOP) | **F** | **F** | **T** | **T** | **T** | **T** |
| 4,980,736 (`0x4C0000`) | F | F | T | T | T | **F** |
| 4,980,737 | F | F | T | T | **F** | F |
| 6,291,456 (`0x600000`) | F | F | T | **F** | F | F |
| 6,291,457 | F | F | **F** | F | F | F |
| 9,961,472 (`0x980000`) | F | F | F | F | F | F |
| 9,961,473 | F | F | F | F | F | F |

(T=pass, F=fail `[emulator]`.) So the 12 shared sites raise the exact ceiling
from `0x300000` to `0x600000` (id 94) or `0x4C0000` (id 95), and the 4th check
is 8 bytes stricter than the three compares because of the modelled `R11=8`
`[emulator]`; the real `R11` on camera is `[unknown]`. `ID95+CTRL` gives the
same table as `ID95` `[emulator]` — ids 8/24/40 change none of these four
checks in the emulator (consistent with `PLAYBACK-CHAIN-TRACED.md` §3b–3d
`[code]`). `KNOWLEDGE-MAP.md` §9c: `0x70F56`/`0x71172` are trick-play only
`[code]`, so these three ceilings are not equally important on camera; which
one actually governs a normal play is `[unknown]`.

---

## 4. Comparison 3 — codec window setup `0x888A0`

`0x888A0` does `LD @(R14,0x024),R0; CMP #0,R0` and branches to the playback
path `0x888AC`–`0x888C4` (helpers `0x8AB24` → `0x50014158`, `0x8AB38` →
`0x5001415C`) or the recording path `0x888CE`–`0x888E6` (`0x8AE1E` →
`0x50014958`, `0x8AE32` → `0x5001495C`); both mask the base with `0x3FFFFFFF`
`[code]`. The harness set `[0x9D325EF0] = [S+0x14] = 0x8453C800` (buffer 0,
same in all builds `[emulator]`; §11 `[camera]` infers the codec gets buffer 0
as base, real boot value `[unknown]`), set `[R14+0x024] = 0/1` as a
synthetic branch selector `[emulator]` (real caller value `[unknown]`), and
stopped at `0x888EE`.

| build | `[R14+0x24]` | branch | `0x50014158` (playback base) | `0x5001415C` (playback size) | `0x50014958` (recording base) | `0x5001495C` (recording size) |
|---|---|---|---|---|---|---|
| STOCK | 0 | `0x888AC` | `0453C800` | `00600000` | `00000000` | `00000000` |
| STOCK | 1 | `0x888CE` | `00000000` | `00000000` | `0453C800` | `00600000` |
| ID94 | 0 | `0x888AC` | `0453C800` | `00600000` | `00000000` | `00000000` |
| ID94 | 1 | `0x888CE` | `00000000` | `00000000` | `0453C800` | `00600000` |
| ID95 | 0 | `0x888AC` | `0453C800` | **`00980000`** | `00000000` | `00000000` |
| ID95 | 1 | `0x888CE` | `00000000` | `00000000` | `0453C800` | **`00980000`** |
| ID95+CTRL | 0/1 | same | `0453C800` | `00980000` | `0453C800` | `00980000` |

Each run zeroed all four registers first, so the untouched channel reads 0
`[emulator]`; the two rows per build are the two branches of the same routine,
not simultaneous hardware state `[emulator]`.

`[emulator]`: id 94 leaves both window registers stock; id 95 raises **both**
`0x5001415C` and `0x5001495C` from `00600000` to `00980000`.
`KNOWLEDGE-MAP.md` §13 `[camera]`: "`0x888BE` sets the **playback** stream
window (`50014158`/`5C`). `0x888E0` sets the **recording** stream window
(`50014958`/`5C`): id 95 changed it by mistake; keep it stock." So the
recording-channel edit is the id-95 mistake `[camera]`; whether that channel
shares playback state, and the **unit of the size value**, are `[unknown]`
(§13, patch DB notes `[code]`). `PLAYBACK-CHAIN-TRACED.md` §3 §"Recording
settings that could influence playback" `[code]` calls an indirect effect
an inference; its mechanism is `[unknown]`.

Pure arithmetic on emulator reads (`[emulator]`, **not** a hardware claim;
unit `[unknown]`): the 4-buffer span `[S+0x24]-[S+0x14]` and `2×` the size
register:

| build | 4-buffer span | `2×[0x888C0]` | span − 2×size | buffer 2 / buffer 3 / buffer end offset from base |
|---|---|---|---|---|
| STOCK | `00C00000` (12 MB) | `00C00000` | `+0` | `00600000` / `00900000` / `00C00000` |
| ID94 | `01800000` (24 MB) | `00C00000` | `+12,582,912` (12 MB short) | `00C00000` / `01200000` / `01800000` |
| ID95 | `01300000` (19 MB) | `01300000` | `+0` | `00980000` / `00E40000` / `01300000` |

This is the numeric shape behind `KNOWLEDGE-MAP.md` §11's "buffers 2 and 3 lie
beyond the 12 MB the codec was given" (an inference quoted from §11 `[camera]`)
and §13's 19 MB next test `[code]`: id 94 leaves a 12 MB gap between a
`0x600000`-sized window and 24 MB of buffers; id 95's `0x980000` exactly
matches its 19 MB of buffers under the `2×` arithmetic `[emulator]`. The `2×`
hardware reading is not established `[unknown]`; whether the codec hardware
interprets it that way is `[unknown]`, and §11 `[camera]` reports the wider
range and smaller buffers **did not help**.

---

## 5. Comparison 4 — `DecodeLoopProof`-style `0x71A18` loop

Fresh emulator per build, same in-memory patch set, then the
`DecodeLoopProof` model: NOP all `INT #0x40` (`0x1F40`→`0x9FA0`), stub
`0x24D452`, `0x6AB34`, `0x24D63C`, result ring `[0x9D313628]=0x9D313800`,
records `[0x9D31364C]=0x9D313900`, valid bit as a **byte** at `+4`, no
state-2 descriptors at `0x9D290998`, codec delivers every frame at loop top
`0x71A40`; 60,000 ticks `[emulator]`. `[NOP_INT] 2251` in every build
`[emulator]`.

`[RUN] LIMIT 60000 steps pc=0x071B2E`, `[CODEC] mode=ALL
loop-iterations=453 delivered=453 dropped=0 writeIdx=453`, `[RING] readIdx=6
writeIdx=12` in **all four builds** `[emulator]`. Visit counts (identical for
STOCK / ID94 / ID95 / ID95+CTRL):

| address | visits |
|---|---|
| `0x71A40` loop | 453 |
| `0x71AC4` | 227 |
| `0x71AD6` | 454 |
| `0x71ADA` | 95 |
| `0x71AF2` | 264 |
| `0x71AF6` | 131 |
| `0x71B06` store | 192 |
| `0x71C2C` | 227 |
| `0x6A81C` | 227 |
| `0x893E2` | 227 |
| `0x89E54` | 216 |
| `0x71C0A` | 0 |
| `0x7241C` | 0 |
| `0x71C6E` | 0 |
| `0x71B4C` match scan | 760 |
| `0x71BFC` | 380 |

These reproduce the `ALL` row of `DECODE-LOOP-EMULATED.md` §2 `[emulator]`
(453 iterations). The task brief mentions 561 iterations for the reference
harness; that variant was not reproduced here and the difference is
`[unknown]` (different harness/mode or step budget). **No patch-dependent
difference exists in this path** `[emulator]`: none of the 12 shared sites nor
id 95's two window sites is executed by the `0x71A18` loop with this model
`[code]`. `0x71C6E` = 0 in all builds because no state-2 GOP descriptors were
crafted — a harness limitation `[emulator]`, not a camera result.

---

## 6. What distinguishes STOCK / id 94 / id 95

| | STOCK | id 94 | id 95 |
|---|---|---|---|
| 12 shared immediates | `00300000` | `00600000` | `004C0000` |
| 4 GOP buffers | 4 × 3 MB | 4 × 6 MB | 4 × 4.75 MB |
| buffer 0 address (modelled) | `8453C800` | `8453C800` | `8453C800` |
| buffer 3 address (modelled) | `84E3C800` | `8573C800` | `8537C800` |
| region 1 used | 28.236 MB | 40.236 MB | 35.236 MB |
| region 2 used | 58.730 MB | 58.730 MB | 58.730 MB |
| ceiling `0x70C82`/`0x70F56`/`0x71172` | `0x300000` | `0x600000` | `0x4C0000` |
| 4th threshold `0x70B2A` | `0x2FFFF8` | `0x5FFFF8` | `0x4BFFF8` |
| GOP of 4,514,107 bytes | refused | accepted | accepted |
| `0x5001415C` / `0x5001495C` | `0x600000` / `0x600000` | unchanged | `0x980000` / `0x980000` (second = mistake `[camera]`) |
| `2×` window size vs 4-buffer span | equal (12 MB) | 12 MB short | equal (19 MB) |
| `0x71A18` loop visits | identical | identical | identical |
| CPU-side overlap / out-of-range | none | none | none |

`ID95+CTRL` (ids 8/24/40 added in memory) is byte-identical to `ID95` on all
four comparisons `[emulator]`: those three patches have no reader in these
executed paths (`PLAYBACK-CHAIN-TRACED.md` §3b–3d `[code]`).

**Net:** the 12 shared sites change only the four GOP buffer sizes, five load
capacities (one of which, `0x70ACA`, drives the 4th check's threshold) and the
three size ceilings — i.e. the *loading* side. id 95's two extra sites change
the two codec-window size registers, one playback and one recording. Nothing
in the four emulated routines differs between id 94 and id 95 except the
magnitude of those values; the shape of the change is the same.

---

## 7. What this does and does NOT explain about the camera failure

**Does explain / confirms** `[emulator]` + `[code]`: the CPU-side layout is
safe in all builds (28.2/35.2/40.2 MB of 64 MB, no overlap, no out-of-range,
§13 `[code]`); larger GOPs are accepted by the reader's four compares
(§9b `[code]`); id 95's `0x980000` exactly covers its 19 MB of buffers under
the `2×` arithmetic; the decode task loop itself is insensitive to these patch
sites under the modelled kernel/codec.

**Camera facts, quoted, not reproduced here** `[camera]` (`KNOWLEDGE-MAP.md`
§§9c, 11, 12; `PLAYBACK-CHAIN-TRACED.md` §2):
- "`PLAY64 [camera]`: a 64 Mbps clip plays about 2 s, the picture glitches and
  stops, sound goes on, then back to the gallery."
- "`USBPLAY2 result [camera + USB, 2026-12-26]`: same clip, **exit code 3
  again**, and earlier: 23 frames sent to the decoder (38 before), GOP 2
  (buffer 1) lost decode-order frames 5, 7, 9, 10. So the memory-range
  explanation is not supported: the wider range and smaller buffers did not
  help and may have hurt (one run each, run-to-run variation unknown)."
- "`Control [camera + USB, 2026-12-26, USBPLAY2]: stock-rate clips fail too`
  (user: every video on the card) … **So bitrate and GOP size are not the
  cause**; the 'decoder cannot do 64 Mbps' reading above is wrong. …
  Deciding test: stock firmware, same clip."
- "`All 7 snapshots: after the first loss every other submitted frame` (submit
  numbers 32, 34, 36 / 17, 19, 21 / 41, 43, 45, 47 / 31, 33, 35) gets no
  result" (§12 `[camera]`); "every clip fails after ~1–2 s on builds with ids
  8, 24, 40 + 94 or 95; exit code 3" (`PLAYBACK-CHAIN-TRACED.md` §2
  `[camera]`).
- "Exit code `0x9D29096C` = **3**: gave up waiting for a picture" (§11
  `[camera]`), 4 = read/size/decoder error (§10 `[code]`).

**Does NOT explain** `[unknown]`: why both patched builds fail *identically*
(§11 `[camera]`) even though id 94 and id 95 differ in every emulated number
above; why stock-rate clips fail (§11 `[camera]`), which rules out the very
GOP-size ceiling that the 12 sites raise; why the codec returns nothing for
single frames and then every second one (§12 `[camera]`); whether the codec
hardware ever consumes `0x5001415C`/`0x5001495C` (unit `[unknown]`); whether
id 95's recording-channel edit is causal (`PLAYBACK-CHAIN-TRACED.md` §3
`[code]` calls it a leading indirect candidate by inference; mechanism
`[unknown]`); and
whether stock firmware on the same card also fails (the deciding control,
§11 `[camera]`). Emulator pass/fail outcomes are **not** camera outcomes.
`PLAYBACK-CHAIN-TRACED.md` §3's "shared 12 sites remain the strongest common
suspect" is `[unknown]` (inference only, not a camera proof).

---

## 8. Ranked unknowns

> **Correction 2026-12-26:** stock firmware was tested later: it plays normal-rate clips and not 64 Mbps ones (`KNOWLEDGE-MAP.md` section 14). The "stock-rate clips fail" point applies to builds with 94/95 only.

1. **Stock firmware, same card, same clip** — §11 `[camera]` names it the
   deciding test; until then "a patch breaks playback" vs "playback fails on
   this camera regardless" is `[unknown]`. Not testable in this emulator.
2. **Unit and consumers of `0x5001415C` / `0x5001495C`** `[unknown]` (§13,
   patch DB notes `[code]`). Whether the recording window is shared with
   playback state is `[unknown]`; the codec program is
   `[guess]` encrypted (§2 `[code]`). Deciding data: USB read of codec status
   `[0x9D28FC28]+0x1C80` after a failure (§11 `[camera]`: all-`FF` default,
   meaning unknown).
3. **Cause of the first lost frame and of "every second frame" thereafter**
   `[unknown]` (§12 `[camera]`, weak inference). Needs the display task
   `0x71C90` as a second task and the `0x7241C`/`0x72432` retry path
   (`DECODE-LOOP-EMULATED.md` §4 `[emulator]`); this harness's single-task run
   had `0x7241C` = 0 visits `[emulator]`.
4. **Real `[R14+0x024]` selector and real `[0x9D325EF0]` base at boot**
   `[unknown]`. We used synthetic `0`/`1` and `[S+0x14]` `[emulator]`; §11
   base = buffer-0 address is `[unknown]` (inference quoted from `[camera]`).
5. **Which of the three/four size checks governs normal play** `[unknown]`
   (§9c `[code]`: `0x70F56`/`0x71172` are trick-play only), plus the real
   `R11` in the 4th check (we modelled 8) `[unknown]`.
6. **The five load capacities not exercised here** (`0x709E8`, `0x70C28`,
   `0x70DF8`, `0x710A2`, and the other readers of `0x70ACA`) `[unknown]` in
   the real loading path; §9c quotes an earlier emulator run
   (`agD/LoadProof.java`) `[emulator]` saying all 25
   chunks / 291 frames of DSC_1589 load and feed.
7. **Other limits** — H.264 level 4.1 vs 4.0, decoder speed at 64 Mbps,
   separate 3 MB buffer at slot `0x9D290398` (§9b `[code]`, "not checked").
8. **The 561-iteration reference-harness figure** `[unknown]`; our identical
   runs produced 453 `[emulator]` (matches `DECODE-LOOP-EMULATED.md` §2 ALL).

---

## 9. Concise summary

Applying id 94/id 95 in emulator memory only (12/14 sites verified
orig→patch, no file written) makes the real `0x6E468` layout give four 3 MB →
6 MB / 4.75 MB GOP buffers, region-1 use 28.236 → 40.236 / 35.236 MB of 64 MB,
with zero overlaps and zero out-of-range addresses; it raises the three
`0x70C82`/`0x70F56`/`0x71172` ceilings `0x300000` → `0x600000` / `0x4C0000` (and the fourth
`0x70B2A` threshold by the same minus 8), so a 4,514,107-byte GOP goes from
refused to accepted; id 95 alone also writes `0x980000` into **both**
`0x5001415C` (playback) and `0x5001495C` (recording, a mistake per §13
`[camera]`) while the codec base stays `0x0453C800`; the modelled `0x71A18`
loop is bit-for-bit identical (453 iterations, identical visit counts) in all
builds, as are the ids 8/24/40 control. That fully explains the *loading-side*
differences and nothing about the camera's shared exit-code-3 / alternating
loss failure `[camera]`, which remains `[unknown]` with stock firmware as the
deciding control.

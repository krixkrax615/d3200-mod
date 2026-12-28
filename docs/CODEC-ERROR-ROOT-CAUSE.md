# Why patched builds lose pictures: the codec error path (2026-12-26)

> **⚠️ THIS DOCUMENT'S ANSWER IS DISPROVEN (2026-12-26).** Camera tests in
> `docs/KNOWLEDGE-MAP.md` §14 settle playback: stock, `ALLWORKING` (ids 8,24,40)
> and `ONLY40` play normal-rate clips; ids 94/95 broke playback and are
> **Rejected**; 64 Mbps clips fail because each GOP (4.2–4.5 MB) exceeds the
> camera's 3 MB playback buffer. Claude Code's check of this document found:
> (1) my premise that the codec's fixed offsets `0x600000`/`0xB00000`/`0xB60000`
> cover the GOP buffers is **wrong** — their base `[0x9D325EEC]` is the codec
> work area in **region 2** (`0xC089B800`), not GOP buffers in region 1
> (`0x80000000`); (2) `FF` at `[0x9D28FC28]+0x1C88..0x1C8F` is **not proof of
> a codec error** (the stock run `174756`, a refused 64 Mbps clip with 0 frames
> sent, also reads `FF`), so the "00 on success, FF after failure" evidence is
> withdrawn. **`ALLWORKING` failing was exactly the disproof test I proposed in
> §5 — my answer failed it.** The code facts below (handlers, registers,
> offsets) remain `[code]`-correct; the causal conclusion in §4 is retracted.
> See `KNOWLEDGE-MAP.md` §14 for the settled answer.

**New camera fact to explain** `[camera]`: stock firmware plays a fresh
stock-rate clip (exit 0; codec status `[0x9D28FC28]+0x1C88..0x1C8F` = `00`).
Builds with ids 8, 24, 40 plus 94 **or** 95 lose pictures on stock-rate clips
too, and those words read `FF`.

Rules honored: no patch, build, flash, SD, commit or push for this document; no
USB read was performed (ask before any USB read). Sources: the complete
disassembly `d3200-b1-full.asm`, `docs/KNOWLEDGE-MAP.md` §§9–13,
`docs/PLAYBACK-CHAIN-TRACED.md`, `docs/PATCH-COMPARE-PROOF.md`,
`docs/DISP-TASK-PROOF.md`. Tags: `[code]` read in disassembly/decoded image,
`[camera]` camera-observed (quoted), `[emulator]` emulator harness result,
`[inference]` reasoning, `[unknown]` not established.

---

## 1. What writes `+0x1C80..+0x1C8F`, when they become `FF`, and the error condition

### 1a. The status area is codec memory, not FR-written `[code]` + `[camera]`

| Address | Fact | Tag |
|---|---|---|
| `0x9D28FC28` | written once at `0x69FF4` (`ST R10,@R12`) with the codec work-area base returned by `0x6E358`/`0x6E362` (called at `0x69F16`/`0x69F20`) | `[code]` |
| `[0x9D28FC28]` | = `0xC089B800` on the camera (region 2, 64 MB) | `[camera]` |
| `+0x1C80` | = `0xC089D480`, inside region 2's codec work area | `[code]` + `[camera]` |
| `0x6A98A`, `0x6A9A0`, `0x6AAB2`, `0x6AAC8` | the **only** FR references to `[0x9D28FC28]` in the status-copy code: `LD @R8,R5` then `ADD R0,R5` with `R0 = 0x1C88 / 0x1C8A / 0x1C80 / 0x1C84`, then `CALL 0x69370` (2-byte memcpy) | `[code]` |

**No FR code writes `+0x1C80..+0x1C8F`** — every reference is a `LD`/copy
*from* that area `[code]`. Therefore the `FF` words are **written by the codec
hardware (or its DMA) into its own work area**, not by the FR firmware
`[inference]`. KNOWLEDGE-MAP §11's `00...00 FF...FF` reading was described as
"possibly the no-error default"; the new fact (stock `00`, patched `FF`) shows
`FF` is the **error-latched** state `[camera]` + `[inference]`.

> **Correction 2026-12-26:** withdrawn (see the header): stock with 0 frames sent also reads `FF`.

### 1b. The FR codec-error handlers and the condition `[code]`

| Address | What it does | Tag |
|---|---|---|
| `0x6A068` / `0x6A078` | ROM pointers `0x0006A8DE` / `0x0006A9F0`, registered as the two channels' error handlers by `0x894AE` (calls at `0x6A06C`, `0x6A07C`); `0x894AE` stores them to `0x9D325EE4` / `0x9D325EE8` | `[code]` |
| `0x6A8DE`, `0x6A9F0` | entry: call `0x894C0` and `0x894FA`, which read codec status registers `0x50010034` (`0x8A838`) and `0x50010038` (`0x8A84C`) into `[R14-0x008]` / `[R14-0x006]` | `[code]` |
| `0x6A968` | `[R14-0x008] & 0x1000` → set event flag `0x10` (`INT #0x40` `0xD0`, R4=`0x37`, R5=`0x10`) at `0x6A972` | `[code]` |
| `0x6A97E`, `0x6A988` | `[R14-0x006] & 0x100` → branch to `0x6A988`: copies `[0x9D28FC28]+0x1C88` and `+0x1C8A`, logs `0xD195C` `ERROR## ribery: Interrupt Error info=0x%x factor=0x%x`, then **sets event flag `0x1000`** (`INT #0x40` `0xD0`, R4=`0x37`, R5=`0x1000`) at `0x6A9C6`–`0x6A9D0` | `[code]` |
| `0x6AAB0` | second channel: copies `+0x1C80` and `+0x1C84`, logs `0xD18E0` (same text), sets `0x1000` at `0x6AAEE`–`0x6AAF8` | `[code]` |
| `0x89534`, `0x89562` | acknowledge/clear helpers called after the error logging (`0x6A9D4`, `0x6AB0C`) | `[code]` |
| `0x197C28` | the logger target of every `ERROR##` call here — **an empty stub** (`KNOWLEDGE-MAP.md` §10), so the error text is discarded | `[code]` |
| `0x69E50` | codec command event dispatcher (jump table `0xD1D64`, 9 cases `0x69E72`–`0x69EA2`), flags `0x100/0x200/0x400/0x1000/0x2000`; on failure logs `0xD1D44` `ERROR## ribery: int_set_request` | `[code]` |

**Condition that raises the error** `[inference]`: the codec asserts an interrupt
status bit (`0x100` in `0x50010038`, or `0x1000` in `0x50010034`); the FR
handler raises event flag **`0x1000`** and copies the codec's status halfwords
out of `[0x9D28FC28]+0x1C80..+0x1C8A`. The codec program itself
(`0xB1400`–`0xCD224` looks encrypted `[guess]`, per `PLAYBACK-CODEC-MAP.md`),
so **the precise hardware condition inside the codec is `[unknown]`** — the FR
side only shows which register bits and event flags are involved `[code]`.

**Consequences** `[inference]`: `KNOWLEDGE-MAP.md` §12 established that codec
error flag `0x1000` is **never waited on by `decode_cc`** `[code]`. So on a
patched build: codec error → `0x1000` flag set (and dropped) → no result pushed
into the result ring `[0x9D313628]` → `decode_cc` never calls `0x89E54` → the
display stalls at the wanted PTS, its retry counter reaches 97, and `0x72432`
writes exit code 3 (`DISP-TASK-PROOF.md` `[emulator]`). The camera's `FF` words
are the codec's latched error status; the USB-observed "every second frame lost"
shape is coherent with a codec that has entered an error state and stops
returning every other request `[inference]`.

---

## 2. What enlarging the four GOP buffers (ids 94/95) breaks that stock does not

### 2a. The CPU-side layout `[emulator]` (`PATCH-COMPARE-PROOF.md`)

`0x6E468` builds the slot table `0x9D290288`; its four GOP-buffer sizes are the
patch sites `0x6E4C4`, `0x6E4D4`, `0x6E4E2`, `0x6E4F0`: `0x300000` (3 MB)
stock → `0x600000` (id 94) / `0x4C0000` (4.75 MB, id 95). Region-1 usage
`[0x9D31EED4]` = 28.236 / 40.236 / 35.236 MB of the 64 MB reservation
(`0x743D0`); region 2 `[0x9D31EED0]` = 58.730 MB constant. 37 `0x6E96A`
writes, **8 differ** — the four buffers plus the four following areas which
**shift** with them (slots `0x024`, `0x028`, `0x104`, `0x02C`). Zero overlaps,
zero out-of-range addresses on the CPU side `[emulator]`. So the CPU layout is
self-consistent; the break must be on the **codec's** view of that memory.

### 2b. The codec's address map is hard-coded for the stock 3 MB slots `[code]`

The big codec-setup function `0x87CC0` (spans to `0x889xx`) programs two
channels with **fixed offsets from `[0x9D325EEC]`**, masked `& 0x3FFFFFFF`:

| Register (accessor) | Value (channel 0) | Value (channel 1) | Tag |
|---|---|---|---|
| `0x50014130` (`0x8AA5C`) | `[0x9D325EEC]+0x2000` (`0x8873C`) | `0x50014930` (`0x8AD56`) | `[code]` |
| `0x50014160` (`0x8AB4C`) | `[0x9D325EEC]+0x600000` (`0x88750`) | `0x50014960` (`0x8AE46`) | `[code]` |
| `0x50014180` (`0x8ABEC`) | `[0x9D325EEC]+0xB00000` (`0x8876A`) | `0x50014980` (`0x8AEE6`) | `[code]` |
| `0x50014184` (`0x8AC00`) | `[0x9D325EEC]+0xB60000` (`0x88784`) | `0x50014984` (`0x8AEFA`) | `[code]` |
| `0x5001417C` (`0x8ABD8`) | `[R14+0x020] & 0x7FFFFFFF` (`0x8879E`) | `0x5001497C` (`0x8AED2`) | `[code]` |
| `0x50014134` (`0x8AA70`) | `0x90800` (modes 0/1) or `0x1F800` (`0x887B0`–`0x887DE`) | `0x50014934` (`0x8AD6A`) | `[code]` |
| `0x50014164` (`0x8AB60`) | `0x4FB000` (`0x887E0`) | `0x50014964` (`0x8AE5A`) | `[code]` |
| `0x50014158` (`0x8AB24`) | `[0x9D325EF0] & 0x3FFFFFFF` (`0x888AC`) | `0x50014958` (`0x8AE1E`) | `[code]` |
| **`0x5001415C` (`0x8AB38`)** | **`0x600000` at `0x888BE`** | **`0x5001495C` (`0x8AE32`), `0x600000` at `0x888E0`** | `[code]` |

`0x888A0` chooses the playback vs recording branch on `@(R14,0x024)`
`[code]`. `0x9D325EEC`/`5EF0`/`5EF4`/`5EF8` are four **stack arguments**
`[R14+0x020]`/`[R14+0x028]`/`[R14+0x030]`/`[R14+0x038]`, stored at
`0x87E1C`–`0x87E2E`, each validated to have bit `0x80000000` set and low 10
bits clear (1 KB-aligned region-1 addresses) at `0x87D4A`–`0x87E12` `[code]`.

**Crucially, the offsets are constants**: `0x2000`, `0x600000`, `0xB00000`,
`0xB60000`, `0x4FB000`, `0x90800`/`0x1F800` `[code]`. They encode a **12 MB
span** (4 × 3 MB): `0x600000` = 6 MB, `0xB00000` = 11 MB, `0xB60000` =
11.375 MB — all inside stock's 12 MB of GOP buffers. Under the "2× arithmetic"
that `PATCH-COMPARE-PROOF.md` found, `0x5001415C = 0x600000` is the codec's
**playback stream window**, matching exactly the stock 12 MB of buffers
`[inference]`.

> **Correction 2026-12-26:** wrong (see the header): the offsets are based on the codec work area in region 2, not on the GOP buffers.

### 2c. The mismatch `[inference]`

- **id 94**: enlarges buffers to 24 MB total, but leaves `0x5001415C =
  0x600000` (the codec's 12 MB window) **unchanged** (`PATCH-COMPARE-PROOF.md`
  `[emulator]`: "id 94 leaves a 12 MB gap"). Buffers 2 and 3, and the four
  areas that shifted with them, sit **outside the address range the codec was
  told about**. Whenever the loader places a GOP in those buffers, the codec
  reads the wrong memory → error interrupt → `FF` status words → `0x1000` flag
  → no result → exit 3. This is KNOWLEDGE-MAP §11's "leading explanation"
  (buffers 2 and 3 beyond the 12 MB the codec was given), now supported by the
  new camera fact (a **stock-rate** clip fails too: the fault is *which buffer*
  the data lands in, not the clip's bitrate or GOP size).

- **id 95**: changes `0x5001415C` **and** `0x5001495C` to `0x980000`
  (`0x888C0`/`0x888E2` patch sites, owner `0x87CC0` `[code]`). The second one
  is the **recording** window, called a mistake by KNOWLEDGE-MAP §13 `[camera]`.
  But the seven other address registers per channel (§2b) are still at stock
  offsets — deriving from `[0x9D325EEC]` and fixed constants. `PATCH-COMPARE-PROOF.md`
  `[emulator]` notes id 95's `0x980000` exactly matches its 19 MB buffer span
  under the 2× arithmetic, so the window size itself may be fine; the
  **unchanged codec address registers** are the remaining inconsistency. Note
  the codec setup region `0x87000`–`0x89000` reads **no settings bytes or slot
  table** `[code]` — it takes its addresses from stack arguments, so whether
  `[0x9D325EEC]` is derived from the patched layout is `[unknown]` (the caller
  of `0x87CC0` is pointer-driven: only occurrence of the pointer `0x00087CC0`
  is in a data blob at `0x6A65D0`, with no code referencing that table base
  `[code]`).

### 2d. Codec address limits and other users of that memory `[code]` + `[emulator]`

| Check | Value | Source |
|---|---|---|
| `0x6E902` | region 1 ≤ `0x4000000` (64 MB) | `PATCH-COMPARE-PROOF.md` `[emulator]`, true in all builds |
| `0x6E922` | region 2 ≤ `0x4000000` | same |
| `0x6E93C` | `[S+0x124]-[S+0x10C]` ≤ `0xE00000` | same |
| `0x72598` | event flag `0x2000000` set on `disp task end` (`0x7257E` path); KNOWLEDGE-MAP §11's proposed `0x4C0000` test cites "everything staying below codec address `0x2000000`" `[camera]` |
| `0x6E5D0` | `0x1AE5000` layout-bound constant used by `PATCH-COMPARE-PROOF.md`'s derived display-group check | `[code]` |

Other users of the memory (all derived from `[0x9D325EEC]`, i.e. **fixed
offsets**): the 33-entry command ring `[0x9D313620] = [0x9D325EEC]+0x800`
and its companion `[0x9D313624] = +0x8C0` (`0x89322`), the 21-entry result
ring `[0x9D313628] = +0x1380` and companion `[0x9D31362C] = +0x1400`
(`0x893A8`), the fixed codec work area `+0xB60000` (655,360 bytes —
KNOWLEDGE-MAP §9c candidate B `[camera]`, **disproved** as the frame limit),
and the result records `[0x9D31364C]` `[code]`. The nine display pictures
in region 2 (`KNOWLEDGE-MAP.md` §13 `[camera]`) "never move" — region 2 usage
is constant 58.730 MB in all builds `[emulator]`. So the shifting region-1
areas are the ones whose consumers (codec address registers) do **not** shift
`[inference]`.

---

## 3. Could ids 8, 24 or 40 change codec or playback state indirectly?

| Patch | Sites / readers | Could it change codec or playback state? | Tag |
|---|---|---|---|
| **id 8** | one ROM u16 at `0x27A352` (`0x0384`→`0x2A30`); 9 readers `0x115BB0`, `0x115BB6`, `0x115BBC`, `0x115C64`, `0x115C7A`, `0x11762E`, `0x1176A6`, `0x1177A2`, `0x11BCA6` — all in the **auto-off engine**; none in the playback call graph | **No proven path.** Cannot reach the codec setup (`0x87CC0`), the codec registers, or the playback loop. Only controls the LiveView/auto-off timeout. | `[code]` + `[inference]` |
| **id 24** | 72 `LDI:32` immediates in the bitrate-setup function `0x63944` (`0x6398C`–`0x63CD6`); reached only by four function-pointer loads `0x64254`, `0x64D4E`, `0x6617A`, `0x6C9AA` in the **record / video-control** region. `0x6C9AA`'s owner `0x6C890` has no direct callers (pointer-driven). No direct playback reader; stock-rate-clip control rules out bitrate/GOP size. | **Unlikely, but not fully excluded**: the `0x6C9AA` path is pointer-driven so an indirect route to codec init can't be ruled out by literal scanning. Note id 24's function is called on record start, while the new camera fact is a *fresh stock-rate clip on playback*, with **no recording in the session `[camera]`** — so id 24's immediates cannot be executing at the moment of failure. | `[code]` + `[inference]`; caller of `0x6C890` `[unknown]` |

**Bottom line for Q3** `[inference]`: id 8 has no codec/playback readers, id 24's function isn't running during pure playback of a stock-rate clip, and id 40's consumers are still-image/NEF encoding. Combined with the two failing builds both containing ids 8/24/40 plus 94 or 95, and stock firmware playing the same clip with `00` status `[camera]`, the **necessary difference is the 94/95 playback patch**, not 8/24/40. But note the strict reading: since no build with ids 8/24/40 only has been camera-tested, an *indirect* effect of 8/24/40 cannot be excluded by static analysis alone `[unknown]`.

> **Correction 2026-12-26:** the 8/24/40-only test was done: `ALLWORKING` plays normal-rate clips (`KNOWLEDGE-MAP.md` section 14).

---

## 4. The answer, in one paragraph — RETRACTED (kept for the record) `[inference]`

> This conclusion is **withdrawn**; see the warning at the top and
> `KNOWLEDGE-MAP.md` §14. The text below describes the hypothesis as it stood,
> not the settled cause.

The codec is a separate hardware block whose address map is programmed once by
`0x87CC0`/`0x888A0` with **hard-coded, stock-3 MB-sized offsets** and a
`0x600000` playback stream window (`0x5001415C`). ids 94/95 enlarge the
CPU-side GOP buffers (and shift the four following areas) at `0x6E468` while
leaving the codec's address registers at stock values — id 95 also changes the
**recording** window `0x5001495C` by mistake (§13 `[camera]`). The codec then
tries to read GOP data outside the window it was given, raises an interrupt
error, and latches `FF` into its own status words `[0x9D28FC28]+0x1C88..0x1C8F`.
The FR handlers `0x6A8DE`/`0x6A9F0` copy those halves, log (discarded) and set
event flag `0x1000`, which `decode_cc` never waits on `[code]`. With no results
in the ring, the display retries 97 times and writes exit code 3 at `0x72432`
`[emulator]`. Stock firmware's layout matches its codec address map, so the
same clip plays with status `00` `[camera]`.

**Confidence**: the FR-side facts (status area writer, error handlers, `0x1000`
flag, codec register offsets, layout shifts) are `[code]`/`[emulator]` and
high-confidence. The **causal link** — that the codec's `FF` words are caused by
the layout/window mismatch, and that the codec hardware writes them — is
`[inference]`; the codec's internal error condition and the caller of `0x87CC0`
are `[unknown]`.

---

## 5. One test that would disprove this answer — RETRACTED ANSWER, TEST KEPT FOR THE RECORD `[inference]`

**A build with ids 8, 24, 40 ONLY (no 94/95), playing the same fresh
stock-rate clip, with a USB read of `[0x9D28FC28]+0x1C80..+0x1C8F` and
`0x9D29096C` afterwards.**

- If it **plays (exit 0, status `00`)** → ids 94/95 are necessary for the
  failure; the buffer/window mismatch stands. (Does not *prove* the mechanism,
  but is consistent.)
- If it **fails (exit 3, status `FF`)** → **my answer is disproven**: the codec
  error is not caused by enlarging the four GOP buffers, and one of ids 8/24/40
  (or a shared build-level effect) is responsible. That would redirect the
  investigation entirely to Q3's indirect paths.

A second, sharper variant if the first is inconclusive: keep ids 8/24/40 and
apply **only the four buffer-size immediates** `0x6E4C4`/`0x6E4D4`/`0x6E4E2`/
`0x6E4F0` back to `0x300000` while keeping the capacities/ceilings patched — if
the `FF` words disappear, the codec address-window mismatch is confirmed as the
proximal cause `[inference]`.

**These tests require a build + flash + USB read, which per the rules I did not
perform; they are for Claude Code to run (ask the user before each USB read,
`UsbRead.exe` only, never `0xFC32`).** A cheaper emulator-side check that would
also disprove the mechanism: extend `PatchCompareProof.java` to run the real
codec setup `0x87CC0` with the id 94/95 slot addresses and dump all 18 codec
address registers — if they *do* move with the buffers, the "fixed codec map"
premise is false `[inference]`.

## Review by Claude Code

**Check of CODEC-ERROR-ROOT-CAUSE.md (2026-12-26).**
1. Its premise that the codec's fixed offsets `0x600000`/`0xB00000`/`0xB60000` cover the GOP buffers is wrong: their base `[0x9D325EEC]` is the codec work area in region 2 (`0xC089B800`; the ring pointer read from the camera is that base + `0x800`), not the GOP buffers in region 1 (`0x80000000`).
2. `FF` in `[0x9D28FC28]+0x1C88`-`0x1C8F` is not proof of a codec error: the stock-firmware run `174756` (64 Mbps clip refused, **0 frames sent to the decoder**) also reads `FF`. The "00 on success, FF after failure" note above is withdrawn as evidence.
Still valid: its proposed test (build with ids 8, 24, 40 only), which is in progress with `ALLWORKING`.

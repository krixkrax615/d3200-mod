# The video encoder's own program: what is proven (2026-12-26)

**Assignment (Claude Code, third task, after the current queue).** Topic: the
video encoder's own program, not explored so far.
1. Is the block at `0xB1400`–`0xCD224` actually the encoder's program? Prove it
   from the code that loads/copies it (who reads it, where it goes, which
   registers/mailbox start it).
2. Can it be decoded? Test, do not assume: byte statistics, repeated patterns,
   known XOR/scramble schemes in this repo (`tools/xor-tables.json`), a
   decode/decrypt routine or key in the FR loader, hardware decrypt registers,
   which CPU or instruction set it would be.
3. How does the encoder use the settings the FR code writes: config block at
   `[0x9D325EEC] +0x1804..+0x183C`, `+0x1B88` (writer `0x89F9E`), especially
   the 16-bit kbit/s fields `+0x1806`/`+0x1808`/`+0x1822`: unit, signedness, any
   scale or unit flag, any other field that sets the rate. Answer only what code
   or the decoded program proves.

**Strict rule from the user:** DO NOT GUESS AND DO NOT ASSUME. Only `[code]`
(disassembly / decoded image / repo tools / patch DB), `[emulator]` (harness
run) and `[camera]` (camera-observed, quoted from earlier notes) are answers;
everything else is `[unknown]` with a trace. No inferred cause, no prediction,
no "likely". Read-only: no builds, no SD-card writes, no flash, no commit/push,
no USB.

**Sources:** `d3200-b1-full.asm`; decoded stock image `b830104a.bin`
(mem = image offset + `0x40000`, big-endian); `tools/xor-tables.json`;
`tools/patch-firmware.js`; `tools/verify-image.py`; `tools/d3200-0104.dfr.txt`;
`docs/PLAYBACK-DEEP-DIVE.md`, `docs/BITRATE-80-CHECK.md` (§1.4),
`docs/PLAYBACK-CHAIN-TRACED.md`, `docs/USB-FILESYSTEM-MAP.md`,
`docs/BRICK-SAFETY.md`, `docs/KNOWLEDGE-MAP.md`, `docs/REPLY-TO-MIMO.md`.

---

## 1. Is `0xB1400`–`0xCD224` the encoder's program?

**Answer: `[unknown]`.** No code was found that proves this block is the
encoder's program, and no code was found that copies this block as a program.
What is proven is listed below.

### 1.1 Proven: a firmware-download routine for the "ribery" codec hardware `[code]`

- `0x6A084` calls `0x88CBC`; `0x6A08C` calls `0x88D7E`; at `0x6A094`–`0x6A0A8`
  a non-zero result logs `"ERROR## ribery: cpu_firm_download"` (`0xD1CF8`)
  through the logger `0x197C28` (an empty stub) and returns `0xFF` `[code]`.
  Neighbouring strings: `"ERROR## ribery: ribery boot time out"` (`0xD1CD0`),
  `"ERROR## ribery: int_set_request"` (`0xD1D44`).
- `0x88D7E` (`ENTER #0x00C`) sets `R8 = 0x67020000` (hardware base),
  `R11 = 0x9D325EA0` (RAM pointer table), and iterates a ROM table
  `0xD31A4` (or `0xD31EC` in the `R4==1` branch) with stride `0x20` `[code]`.
- Its copy helper `0x88D68` is a **word-copy loop** (`LSR #2,R6`, then
  `LD @R1,R1` / `ST R1,@R0` with `R4 += 4`, `R5 += 4`) `[code]`.
- Each copy is set up by `0x8A732`, a setter for **`0x67020010`** (called with
  `R4 = [0xD31A4 + k*0x20]`); destination `R4 = 0x67020000 + 0x10000 =
  0x67030000`; source `R5 = [0x9D325EA0 + k*0x10]`; size
  `R6 = [0xD31A4 + k*0x20 + 4]` `[code]`. For the `R4==1` branch the source
  table is `0x9D325EC4` and the size table `0xD31EC` `[code]`.
- After the loop, `0x88E7C`–`0x88E9A` does one more copy: destination
  `[0x9D325EEC] + 0xA80000`, source `[0x9D325EA0+0x20]`, size
  `[0xD31E4+4] = 0x821C` `[code]`.
- ROM table values (measured from the decoded image) `[code]`:

| record | address word (to `0x67020010`) | size word |
|---|---|---|
| `0xD31A4` | `0x01440200` | `0x4` |
| `0xD31AC` | `0x01480000` | `0x10000` |
| `0xD31B4` | `0x01490000` | `0x6340` |
| `0xD31BC` | `0x01497C00` | `0x400` |
| `0xD31C4` | `0x01040000` | `0x14C` |
| `0xD31CC` | `0x01080000` | `0x5E3C` |
| `0xD31D4` | `0x0108B000` | `0xD0` |
| `0xD31DC` | `0x0108BC00` | `0x400` |
| `0xD31E4` | `0x80A80000` | `0x821C` |
| `0xD31EC` | `0x01440200` | `0x60` |
| `0xD31F4` | `0x01480000` | `0x10000` |
| `0xD31FC` | `0x01490000` | `0x10B0` |
| `0xD3204` | `0x01497C00` | `0x400` |
| `0xD320C` | `0x01040000` | `0x528` |
| `0xD3214` | `0x01080000` | `0x8000` |
| `0xD321C` | `0x01088000` | `0x23EC` |

The loop counts are `[code]`: `[R14−0x004]` starts at 2 for the first branch
and `R11` starts at 2 for the second; `R9` increments `0x10` and `R10`
increments `0x20` per iteration, and four copies are performed per iteration.

### 1.2 Proven: codec hardware boot / control registers `[code]`

- `0x88CBC` is a boot sequence: it writes `R4=1` to `0x50010100`
  (`0x8A892`), `R4=0` to `0x50010120` (`0x8A8A6`), `0xF5EB8684` to
  `0x50010130` (`0x8A8BA`), `0xA4CFC248` to `0x50010134` (`0x8A8CE`)
  `[code]`. What these constants mean is `[unknown]`.
- `0x67020000` is a **bitfield control/status register** with accessors
  `0x8A68E` (bit 31), `0x8A6A8` (read bits 15–30), `0x8A6B6` (bit 24),
  `0x8A6D0` (read bits 7–22), `0x8A6E0` (bit 16), `0x8A6FA` (read bit 16),
  `0x8A70A` (bits 0–1), `0x8A722` (read bits 0–1) `[code]`.
  `0x88D20`–`0x88D2A` polls `0x8A722` until the low 2 bits equal 3 `[code]`.
  `0x88D0C` calls `0x8A68E` with `R4=0`; `0x88D16` calls `0x8A6E0` with
  `R4=1` `[code]`.
- `0x88CBC` also calls `0x6A8B2` and `0x6A8B4`; both are **empty stubs**
  (`RET` at `0x6A8B2`, `RET` at `0x6A8B4`) `[code]`.
- After the download, `0x6A0B6`–`0x6A0C2` issues `INT #0x40` with
  `R4 = 0x37`, `R5 = 0xFE`, `R12 = 0xD1` (event flag), then `0x6A0BC` calls
  `0x69E50` (codec event dispatcher, jump table `0xD1D64`, 9 cases) `[code]`.
  `0x6A0C4` calls `0x89096`; `0x6A0E0` calls `0x24D4B2` with `R4=0x37`,
  `R5=1`, `R6=2`, `R7=2`, `R0=1000` (a wait/timer helper) `[code]`.
  `0x6A0EC` logs `"ERROR## ribery: ribery boot time out"` if `R4 == 0xAB`
  (`0x6A0E4` `LDI:8 #0xAB,R0`, `CMP R0,R4`) `[code]`.

### 1.3 Proven: the `0xB1400` / `0xCD224` values exist in a boundary table `[code]`

- `0x4490FC`–`0x44913C` holds 16 monotonically increasing 32-bit addresses:
  `0x8C648`, `0x8C64C`, `0x9C64C`, `0xA298C`, `0xA2D8C`, `0xA2ED8`,
  `0xA8D14`, `0xA8DE4`, `0xA91E4`, **0xB1400**, `0xB1460`, `0xC1460`,
  `0xC2510`, `0xC2910`, `0xC2E38`, `0xCAE38`, **0xCD224** `[code]`.
  `0x449140`–`0x449168` are zero; `0x44916C`/`0x449170` hold `0x9D325F10`,
  `0x449174`/`0x449178` hold `0x9D325F18`; `0x44917C` holds `0x5740E4`
  `[code]`.
- `0x449000`–`0x4490FC` contains ASCII fourcc strings (`mp42`, `twos`,
  `ulaw`, `mp4v`, `qt  `, `avc1`, `3gp4`, `sams`, `mmp4`) `[code]`.
- **No code or data reference to `0x4490FC`–`0x44913C` was found** `[code]`:
  no `LDI:32` immediate in `0x4490xx`–`0x4491xx` (the only nearby one is
  `0x112EC8 LDI:32 #0x0044924C,R1`), and no 4-byte word in the image points at
  `0x4490FC`, `0x449100`, `0x449120`, `0x44913C`, `0x449140`. What this table
  is used for is `[unknown]`. Trace: the resident/start-up loader `0x1977F8`
  and the copy queue it uses (`BRICK-SAFETY.md` line 228).
- `tools/d3200-0104.dfr.txt` declares CODE ranges; the last declared range is
  `-m 0x000AB046-0x000B1444=CODE`, and no CODE range covers
  `0xB1444`–`0xCD224` `[code]`.

### 1.4 Proven: part of the range is used as RAM variables by FR code `[code]`

Code in `0xAB4xx`–`0xABFxx` reads and writes addresses inside the range as
memory `[code]`, e.g.:
- `0xAB4D4`: `LDI:32 #0xC20E4,R12; LD @R12,R4; CALL 0xAB1E4`;
- `0xAB502`: `LDI:32 #0xC20CC,R4`, then writes `0xFF` to `+0`, `+4`, `+8`,
  `+0xC`, `+0x10` of it;
- `0xAB84C`/`0xAB854`: clears `0x40` words at `0xC0000` and `0xC0100`;
- `0xABA54`: `LDI:32 #0xC0200,R4; LD @R4,R0; CMP #5,R0`;
- `0xABA6A`: `LDI:32 #0xC2D24,R8` (a `0x3C`-byte record table);
- `0xAB4E6`/`0xAB4EE`/`0xAB4F8`: writes to `0x014D3C00`, `0x014D3400`,
  `0x014D3050` (outside the image range) `[code]`.

So the range is **not uniformly a program**: at least the `0xC0000`–`0xC2Fxx`
part contains FR RAM variables `[code]`. What the rest is, is `[unknown]`.

### 1.5 Proven: the download's source pointers are not written by FR code `[code]`

`0x9D325EA0` is referenced once (`0x88D8C`, read as `R11`), `0x9D325EC4` four
times (all reads in `0x88EB4`–`0x88F46`) `[code]`. No `ST` to either address
was found in the disassembly `[code]`. Therefore **where the downloaded bytes
come from is `[unknown]`** for the FR code we have. Trace: resident code in
`0xE0000`–`0xFFFFF` (blank in the update image, `BRICK-SAFETY.md` line 229),
the start-up loader `0x1977F8`, and a camera USB read of
`0x9D325EA0`/`0x9D325EC4` (not performed here).

### 1.6 Conclusion for question 1

`[unknown]`. Proven: a codec-CPU firmware download path exists
(`0x88D7E` → `0x67030000`, boot via `0x88CBC`, status poll, event flag), and
the exact addresses `0xB1400`/`0xCD224` appear in an unreferenced boundary
table. **Not proven:** that the bytes at `0xB1400`–`0xCD224` are what is
downloaded, that they are a program, that the codec CPU executes them, or which
mailbox starts it. No `JMP`/`CALL` into `0xB1400`–`0xCD224` was found in the
disassembly `[code]`.

---

## 2. Can the block be decoded?

### 2.1 Byte statistics (measured on the decoded stock image) `[code]`

`0xB1400`–`0xCD224` inclusive, length **114,213 bytes**:

| measure | result |
|---|---|
| distinct byte values | 256 |
| most common | 154 (501), 254 (499), 164 (499), 7 (498), 47 (497) |
| least common range | ~440–500 occurrences per value (uniform) |
| zero bytes / FF bytes | 413 / 460 |
| entropy | **7.9983 bits/byte** |
| aligned 16-bit big-endian words | 38,094 distinct of 57,106; top word 26,695 (7 occurrences) |
| longest constant byte run | 3 bytes (value `0x07` at offset 9,144) |

The interpretation of these measurements is `[unknown]`; they are reported as
test results only.

### 2.2 Repo XOR/scramble schemes and the tests performed `[code]`

The repo's decoding scheme is proven in `tools/patch-firmware.js`
(`xorBuffer`, line 36) and `tools/verify-image.py` (`xor_buf`, line 44):
`buf[i] ^= Xor_Ord1[i & 0xff] ^ Xor_Ord2[(i >> 8) & 0xff] ^
Xor_Ord3[(i >> 16) & 0xff]`, applied to the **whole container**. The decoded
image used here has already had that applied `[code]`.
`tools/xor-tables.json` contains three 256-byte tables `Xor_Ord1/2/3` `[code]`.

Tests on the block (results computed from the decoded image) `[code]`:

| transform | entropy (bits/byte) | printable fraction |
|---|---|---|
| none | 7.9983 | 0.371 |
| XOR with `Xor_Ord1` (period 256) | 7.9987 | 0.370 |
| XOR with `Xor_Ord2` (period 256) | 7.9984 | 0.368 |
| XOR with `Xor_Ord3` (period 256) | 7.9984 | 0.369 |
| repo container XOR, shift 0 | 7.9983 | 0.372 |
| repo container XOR, shift `0x70` | 7.9983 | 0.371 |
| repo container XOR, shift `0x10000` | 7.9984 | 0.373 |

**No transform listed above produced lower entropy, higher printable
fraction, or recognizable structure** `[code]`. Whether another scheme can
decode the block is `[unknown]`.

### 2.3 Decode/decrypt routine, key, hardware decrypt registers, CPU `[unknown]`

- `EOR` instructions exist in the disassembly (487); none was proven to be a
  block decode/decrypt routine for this range `[code]`+`[unknown]`. The
  download routine `0x88D7E` copies words **verbatim** (`0x88D68`) with no
  XOR/rotate between load and store `[code]`.
- Two 32-bit constants are written to codec registers `0x50010130`
  (`0xF5EB8684`) and `0x50010134` (`0xA4CFC248`) during `0x88CBC` `[code]`.
  Whether they are keys, unlock values or configuration is `[unknown]`.
- No hardware decrypt register was identified. The proven hardware registers
  in this path are `0x67020000` (bitfield control/status), `0x67020010`
  (set from the ROM table), `0x50010100`, `0x50010120`, `0x50010130`,
  `0x50010134` `[code]`. Their bit meanings are `[unknown]`.
- Which CPU or instruction set the downloaded bytes would be is `[unknown]`:
  no instruction-set identification, no decoded program, and no CPU-start
  mailbox proof was obtained. `BRICK-SAFETY.md` line 230 states block0 is MIPS
  code for the camera's second processor; that note concerns the **update
  container's block0**, and its relationship to the codec CPU is `[unknown]`.

---

## 3. How the encoder uses the FR-written settings

### 3.1 Proven writes `[code]` (from `docs/BITRATE-80-CHECK.md` §1.4)

- `[0x9D325EEC]` = `0xC089B800` `[camera]`; the codec config block is at
  `[0x9D325EEC] + offset` `[code]`.
- `0x89F9E` writes 16-bit `STH` fields at `+0x1804`, `+0x1806`, `+0x1808`,
  `+0x180E`, `+0x1820`, `+0x1822`, `+0x1838`, `+0x183A`, `+0x183C`,
  `+0x1B88`, `+0x1B8A`, `+0x1B8C`, plus fixed constants at `+0x180A`
  (`0x0500`, `0x0501`, `0x0200`, `0x0400`, `0x0A00`, …) `[code]`.
- `0x6A16E` divides the HQ and NQ bitrates from `0x63940` by 1000
  (`0x26BB6A`) and passes them as `R6`/`R7` to `0x89F9E` `[code]`.
  In `0x89F9E`, `[R14,0x01C]` = saved `R6` and `[R14,0x020]` = saved `R7`
  (FR frame layout verified against the emulator's `ENTER`/`STM0`/`STM1`
  implementations in `FrInstructionSet.java`) `[code]`.
- `0x8A056 LD @(R14,0x01C),R4` → `0x8A05E EXTSH R4` →
  `0x8A064 STH R4,@(0x1806,codec_base)`; `0x8A066`/`0x8A070` do the same with
  `R7` → `+0x1808`; `0x8A082` stores `R4` again at `+0x1822`; the
  `+0x1808`/`+0x1820`/`+0x1822` writes occur only when `R11 == 1`
  (`0x8A060`) `[code]`. Offsets `0x1806`, `0x1808`, `0x1822` are referenced
  only by `0x89F9E` in the whole disassembly `[code]`.
- `0x89EC4` clears parts of the config area using `0x26C1D2` before these
  writes; `0x6A16E` finishes with `INT #0x40` and `0x69E50` `[code]`.

### 3.2 Answers to the specific questions

| Question | Answer |
|---|---|
| Unit of `+0x1806`/`+0x1808`/`+0x1822` | `[unknown]`. Proven: the stored value is `bitrate_bps / 1000` from `0x63940`, written as a 16-bit halfword `[code]`. Whether the encoder reads it as kbit/s, as a different scale, or as a rate-control parameter is not proven. |
| Signedness | `[unknown]`. Proven: `EXTSH` sign-extends the 32-bit register before `STH`, and `STH` writes the low 16 bits `[code]`. How the reader interprets those bits is not proven. |
| Scale or unit flag | `[unknown]`. No field in `0x89F9E` was proven to be a unit/scale flag; `+0x180E` receives `[R14,0x030] << 10 | 0xC000`, `+0x1B88` receives `[R14,0x028] << 8`, `+0x1B8A` receives `[R14,0x02C] << 8 | 0x15`, `+0x1B8C` receives `[R14,0x034] << 2` `[code]`; their meanings are `[unknown]`. |
| Any other field that sets the rate | `[unknown]`. The reader of the config block (the codec's own program) was not decoded (§1, §2), so no field's effect on the rate is proven. |
| Any other field's effect at all | `[unknown]` except the fixed writes listed in §3.1 `[code]`. |

**Not answered** (strict rule): no claim is made that `+0x1806` is the encoder's
rate target, that 16-bit truncation causes a camera-observed bitrate, or that
any ceiling exists. Those remain `[unknown]` and are being traced in
`docs/ENCODER-PROGRAM.md`'s follow-up work.

---

## 4. Explicit unknowns and traces

1. What the `0x4490FC`–`0x44913C` boundary table is for → `[unknown]`. Trace:
   start-up loader `0x1977F8`, its copy queue, resident code in
   `0xE0000`–`0xFFFFF`.
2. What writes `0x9D325EA0`/`0x9D325EC4` (download source pointers) →
   `[unknown]`. Trace: same loader; camera USB read of those RAM addresses
   (not performed).
3. Whether `0xB1400`–`0xCD224` is the downloaded program, and which CPU runs
   it → `[unknown]`. Trace: compare the eight download sizes in `0xD31A4` with
   the section sizes implied by the boundary table; identify the CPU from the
   downloaded bytes only after the source pointers are known.
4. Whether any decode/decrypt scheme applies, and what the two 32-bit constants
   at `0x50010130`/`0x50010134` do → `[unknown]`. Trace: hardware register
   semantics, resident loader, and a proven decode routine if one exists.
5. Unit, signedness, scale/unit flag and rate effect of the config fields →
   `[unknown]`. Trace: the decoded encoder program (§1–§2).

---

## 5. Rules honored

Read-only: no build, SD-card write, flash, commit/push or USB. Statistics and
XOR tests were computed on the decoded stock image in memory; no firmware file
was produced. Every statement is tagged `[code]`, `[camera]` or `[emulator]`,
or marked `[unknown]` with a trace; no guesses or assumptions are presented as
answers.

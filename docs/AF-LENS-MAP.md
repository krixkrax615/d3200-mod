# AF measurement, lens drive, aperture & shutter — Nikon D3200 firmware 1.04

Extracted 2026-12-26 from `b830104a.bin` / `d3200-b1-full.asm` / `ghidra/b830104a.c`.
All addresses are **memory** addresses (file offset + 0x40000). Items marked **[D]** are
directly decoded from code/data; **[I]** are interpretations; **[?]** could not be determined.

Read `FIRMWARE-FULL-MAP.md` §5c (DSP block 0x04000000) and §5f (interrupt backbone) first.

---

## 0. Headline corrections to the previous working assumptions

1. **`0x5C001000` is NOT a motor/coprocessor mailbox — it is the audio DMA controller.**
   The code around `0x132086` logs `>>>AudioDmaTask_OnMessage_StartPlay` / `StopPlay` /
   `InitRec` (strings at `0x284164–0x284210`) and builds DMA list descriptors
   (`"DmaT: SetList(F->R)%x %x"` at `0x2841F4`). It plays beeps and records audio.
   It is **not** on the lens/AF path. Retire this lead. **[D]**
2. **`0x5C002000` is an I2C master controller.** The request API at `0x1C1F7C` logs
   `"IN : I2CApi_Request(Addr:%08x)"` / `"OUT: I2CApi_Request():%d"` (strings `0x30B938` /
   `0x30B91C`), and its lower layer logs `"I2C Tx fail"` (`0x282D78`), `"Tx Add:%02X%02X,
   Data:%02X%02X"` (`0x282D84`) and `"Rx Add:%02X%02X, Data:%02X%02X"` (`0x282244`).
   The lens-CPU link runs over this bus. **[D]**
3. The physical camera is split across **two hardware surfaces**:
   the **I2C lens link** (`0x5C002000`) for everything inside the lens
   (AF-S motor, electronic aperture on E-lenses, lens ROM data), and the
   **DSP sequencer block `0x04000000/0x04001000/0x04002000`** for body mechanics
   (mirror, shutter curtains, mechanical aperture lever, flash) with photo-interrupter
   ("PI") feedback — see `FIRMWARE-FULL-MAP.md` §5c. **[I]**

---

## 1. The AF measurement — what `AF:%10d` prints

### 1.1 The data path (fully decoded) [D]

```
frame/job object (0x4FE0-byte pipeline record)
    field +0x4FDC (u32)                 = the published "AF" value
        ^ read by publisher 0x186D44 (kernel task 39) at 0x186FF6..0x187000
        v stored to AE result block 0x68005FD0+0 (u32)
        v printed by 0x3DA6A0 at 0x3DA712: sprintf(buf, "AF:%10d", *(u32*)0x68005FD0)
          (format string 0x27B140; debug enable = EEPROM byte 0x9D26459D bit 4 (0x10))
```

**Result block `0x68005FD0`** (writer `0x186D44`, reader `0x3DA6A0`) — complete layout,
copied field-by-field from the job object at `0x186FE0–0x187046`:

| Block offset | Type | Job field | Printed as |
|---|---|---|---|
| +0x00 | u32 | +0x4FDC | `AF:%10d` |
| +0x04 | s16 | +0x4FF6 | `Bv:%5d` |
| +0x06 | u8 | +0x4FCD | `Tv:%2d` |
| +0x07 | u8 | +0x4FD0 | `Ev:%d` |
| +0x08 | u16 | +0x4FFA | `Av:%3d` |
| +0x0A | u16 | +0x4FD2 | (not printed) |
| +0x0C | u16 | +0x4FD4 | `Sv:%4d` |
| +0x0E | u16 | +0x4FD6 | `Sv:%4d` (2nd) |
| +0x10 | u8 | +0x4FC8 packed bits | gate byte |

Formats at `0x27B0FC–0x27B140`; printer `0x3DA6A0` (see `AE-AWB-MAP.md`).

**The job object** (Ghidra: records of **0x4FE0 bytes**, pool-indexed via
`DAT_9d79861c[i] * 0x4fe0`, C lines 249257 / 254444):

- The publisher loop is task **id 39** (`KERNEL-MAP.md`), entry `0x186D44`:
  `job = SUB_0x13a8fe()` (pop next job), then `SUB_0x244d62(job, …)` and/or
  `SUB_0x246984(job, …)` run *before* the field publish, then fields are copied to
  `0x68005FD0`, then `SUB_0x13ae66(job)` / `SUB_0x13af3e()` / `SUB_0x13b706(job)`
  release/requeue the job.
- Job pipeline queues (list heads, guarded by lock id `0x33` via `0x1A087E`/`0x1A090E`):
  `0x9D764EB0 → 0x9D764EA8 → 0x9D764EA0 → 0x9D764E98`, plus `0x9D746E3C/0x9D746E34/0x9D746E5C`.
  Enqueue `0x1638E0`, dequeue `0x163926`, empty-check `0x1638D4`.
  Job state byte at **+0x90** (values 1,2,3,5,9 observed) as jobs move between queues.
- Job type/state byte at **+0x4FCA** (values 0–7) drives a dispatch table
  **`0x295D4C`** in `FUN_…146a24` (8 cases; Ghidra C line 333336). A second 10-case
  table `0x295D6C` exists (the "0x186C40" lookup already noted in
  `FIRMWARE-FULL-MAP.md` §5d open items).
- Doubly-linked list footer: **+0x4FD8 = prev, +0x4FDC = next** (link/unlink code
  `0x13BE84–0x13C074`, C lines 254525–254588). A 0x53-slot trace ring copies whole
  jobs with `memcpy(…, 0x4FE0)` (C 254444).
- Snapshot of the same family: the AF-mode name goes into the EXIF MakerNote from
  job fields **+0x303 bits 6–7** (enum → jump table `0x28CA1C` → `AF-F/AF-A/AF-C/AF-S`)
  and **+0x2F3 bit 0** selects `MANUAL` (`0x28C62C`); formatter `0x15E212`,
  EXIF builder `FUN_…11e214` (C 293980).

### 1.2 What computes the AF value — NOT determined [?]

**No FR-code store of a computed value into `+0x4FDC` exists.** Exhaustive searches:

- every `LDI:20 #0x04FDC` in the disassembly (8 sites): all are list-link stores
  (`0x13BE8E`, `0x13BEBC` store 0; `0x13C01A`, `0x13C022` store link pointers),
  plus the publisher read (`0x186FF6`) and one copy-out (`0x246FB2`,
  `*(dst+0x40) = *(src+0x4FDC)`).
- every `+ 0x4fdc) =` store in the 45 MB decompilation: only the same list code
  and `= 0` initializers.

The sibling result fields (+0x4FCD…+0x4FFA) are likewise *read* by the publisher and
*written* only by block copies. Therefore the measurement result reaches the job record
by one of (ranked):

1. **Hardware DMA fill** — the imaging engine / AF front-end writes the result tail
   into the job record in shared RAM. Consistent with: no CPU writer, the jobs being
   0x4FE0-byte DMA-shaped records, and `0x244d62/0x246984` only *dispatching* on the
   job (they read +0x6C..+0x7E window fields and LUTs at `0x35F16C/0x35F448/0x35F4D4/
   0x35F368/0x35F3D8/0x35F464/0x35F4F0` — 0x1C-byte records indexed by a mode/entry
   value) without ever writing +0x4Fxx.
2. **Block memcpy** from a hardware-mapped result buffer (e.g. the 0x242-byte copy at
   `+0x4FF4` in C line 240702 — `SUB_0x244318(job+0x4FF4, src+0x4FF4, 0x242)`).
3. (Weak) the union-with-list-link hypothesis — would make `AF:%10d` print a pointer;
   the print format (`%10d`, alongside Bv/Tv/Av/Sv) argues against it.

**So: contrast-detect vs phase-detect cannot be determined from the FR image alone.**
Considerations, not conclusions: the D3200 viewfinder AF is phase-detect on a dedicated
11-point AF module; the FR-side evidence shows **AF-area row/readout timing**
(`0x1D4DF4`, below) but no sharpness metric (no |Δpixel| / Laplacian accumulation found
in the FR image; no "defocus/threshold/peak" AF strings anywhere — the only "Peak"
strings at `0x28672C` are `AudioTask_SeekVolumePeakProcess`). The metric itself is
either computed by the imaging engine (silicon / other firmware image) or in code
regions Ghidra could not decode (several `halt_baddata` regions in the 0x244xxx family).

### 1.3 The focus-window timing — `0x1D4DF4` [D]

`0x1D4DF4..0x1D4F00` computes a **start and end time for a sample row** of an
AF/metering window inside the sensor readout:

- args: window/row index (R4, folded to `+0x0C` or `+0x10` depending on
  shared-SRAM mode byte `0x680065F3` ∈ {5,8}), rate index (R11), job (R9).
- reads job **+0x4FE4** (s16, "exposure entry", clamped to 0..0x138),
  frame time `0x680065D4 − 0x680065E4`, half-row `0x680065E2`.
- LUTs **`0x31D51C` / `0x31D4F8`** (records, stride `0x1BA6`/256 per row family),
  multiplier `0x4E4` per rate index.
- calls `0x41FE1C(start)` / `0x41FE70(end)` (timer-compare setters; the emulator
  harness `FocusTimeProof.java` breakpoints these) and `0x1D61EA` / `0x1D5DE8`
  (commit / arm).

This is the "when in the frame is this window's pixel row read out" calculation —
the scheduling side of the measurement, not the metric. **[I]**

---

## 2. The AF search / state machine — NOT determined [?]

No hill-climbing / contrast-peak search loop has been positively located. What exists:

- The **job state dispatch** (byte +0x4FCA, 0–7, table `0x295D4C`) is the pipeline
  state machine around the per-frame measurement, but the 8 states are not yet
  mapped to AF decisions (e.g. "searching / locked / failed").
- The **AF mode enum** (job +0x303 bits 6–7: AF-S/AF-C/AF-A/AF-F per `0x28CA1C`;
  manual bit at +0x2F3) is consumed for EXIF and UI only in the code traced so far.
- The generic IPC helpers `0x164214/0x1642D6/0x1643EC` are **not AF-specific**:
  pattern = lock (`0x24D522`, lock/semaphore id `0x38`) → request builder in
  `0x25AB5C–0x25B1F0` → release (`INT #0x40` syscall `0xC9`, semaphore family).
  They are a generic get/set/copy IPC service. **[D]**
- The `0x244E58` / `0x2450E6` pair (entered from `0x244D62`) is the biggest
  per-job compute (stack LUT copy 0x34 words from `0x35F16C`, reads job window fields
  +0x6C..+0x7E) — a plausible AE/AF evaluation, but its body is partially
  `halt_baddata` in Ghidra and stores no +0x4Fxx fields itself. **[?]**

**Ranked next step:** run the emulator (`tools/fr-harness`) with a watchpoint on
job+0x4FDC during a half-press to catch the writer (CPU or DMA engine), and decode
the `0x295D4C` case targets.

---

## 3. THE LENS-DRIVE PATH (decoded)

### 3.1 Top level: I2C request API `0x1C1F7C` = `I2CApi_Request` [D]

Message block (stack-built by callers):

| Offset | Type | Meaning |
|---|---|---|
| +0x00 | u32 | flags (0) |
| +0x04 | u16 | **opcode** |
| +0x06 | u16 | — |
| +0x08 | u16 | arg / length (bytes) |
| +0x0C | u32 | payload pointer |
| +0x10 | u16 | sub-arg (0 = write, 2 = read) |
| +0x18 | u32 | 1 = valid |

`0x1C1F7C` logs the request (`0x30B938`), takes lock `0x24D522` (semaphore keyed by
the opcode), serializes a 12-byte sub-block and calls **`0x19A29E`** (below).
On success (R4==1) it copies the response block back.

Known opcodes **[D]** (from the small wrapper functions, C 395077–396463):

| Opcode | Wrapper | Payload | Likely role [I] |
|---|---|---|---|
| `0x34` | `0x12AD44` family (97 refs, handler table at `0x12B578+`) | 2-byte addr + 2-byte data ("Tx Add:%02X%02X Data:%02X%02X") | register write to lens CPU / I2C device |
| `0x46` | `0x182DEE` (payload 0), `0x182E22` (payload 1), `0x182EA6` (payload param), `0x182E58` (2 bytes), `0x182EDA` (u16 **read**) | 1–2 bytes | simple device control / status read (power, VR, LED, focus trigger?) |
| `0xa8` | `0x18487A`, `0x184902` (buffer transfers) | data block | bulk transfer (lens ROM / distance data?) |

The multi-step sequence walker at `0x131080` iterates an **8-byte-entry table**
until `0xFFFF` and issues one `0x34` request per entry (per-entry lookup in ROM
`0x282244`/`0x282D84`-region strings) — lens-CPU init/config scripts. **[D]** (entry
semantics not decoded).

### 3.2 Transaction engine `0x19A29E` — the `0x5C002000` register protocol [D]

```
0x19A29E(sub_block):
  0x9D28530C = sub_block                 ; current-command pointer (for the completion path)
  STB 0x00 -> 0x5C002000                 ; CMD = 0x00 (idle/reset)
  STB 0x25 -> 0x5C00200A                 ; SUB = 0x25 (prepare write)
  clr_flg(0x2C, ~2)                      ; INT #0x40 R12=0xD1, R4=0x2C, R5=0xFD
  STB sub_block[0] -> 0x5C002009         ; payload byte (opcode)
  STB 0x52 -> 0x5C002000                 ; CMD = 0x52 (execute)
  wai_flg(0x2C, 2, timeout 10)           ; via 0x24D4B2(R4=buf, R5=0x2C, R6=2, R7=2, sp+0=0x0A)
  poll loop (max 1000 x 1 ms):           ; 0x24D5CA(1) = dly_tsk(1)
      busy = bit-test 0x5C002001         ; BTSTH #0x8,@(0x5C002001)
      STB 0x00 -> 0x5C002000
  STB 0x05 -> 0x5C00200A                 ; SUB = 0x05 (end/ack)
  0x9D28530C = 0
  syscall 0xC9(R4=0x45)                  ; semaphore release (id 0x45)
  return 1 (ok) / 0 (timeout or block[1]==0)
```

Completion path `0x19A34C` (polled/event-driven): when `0x5C002000` status bit 8 is
set, writes `block[1] = 0xFF`, `STB 0 -> 0x5C002000`, `set_flg(0x2C, 2)`
(`INT #0x40 R12=0xD0`) — the event-flag handshake that releases the waiter above. **[D]**

Companion helpers **[D]**:

- `0x1C2012`: bus configuration — reads chip-config `0x50000004` (2-bit variant),
  indexes table `0x9D320260`, writes the 5-bit value into `0x5C00200A` (AND 0xE0/0x1F
  merge) and sets bits `0x400`/`0x100` on `0x5C002000`.
- `0x1C206E`: single-byte write → `0x5C002009`, strobe bits 1/2.
- `0x1C2080`: `(val<<1)|1` → `0x5C002009`.
- `0x1C2098`: read `0x5C002009`.
- `0x1C20BA`/`0x1C20C8`: abort (`STB 0`, `BANDL #0xD`).

**Syscall usage on this path** (see `KERNEL-MAP.md`): `0xD0` = `set_flg(id, pattern)`,
`0xD1` = `clr_flg(id, mask)`; `0xC9` = semaphore family (release/take, ids `0x2C`,
`0x38`, `0x45` observed); `0x24D522` = lock wrapper; `0x24D4B2` = flag-wait with timeout;
`0x24D5CA(1)` = 1-tick delay. **[D]**

### 3.3 What is NOT on the lens path [D]

- `0x5C001000` / `0x132086` family = **AudioDmaTask** (beep playback, mic record).
- The AF getters `0x1642xx` = generic IPC.
- `0x12A000–0x136000` mixes the I2C driver (`0x12AD44`) and the audio DMA engine
  (`0x132086`); do not conflate them.

### 3.4 Open on the lens interface [?]

- Which I2C addresses / opcode payloads are **focus-drive** commands (the actual
  "move AF-S motor N steps" message) vs aperture/VR/lens-ROM reads. The wrapper
  tables are indirect (no static pointers found at the asm addresses searched);
  needs an emulator trace of `I2CApi_Request` during half-press.
- Lens-data tables (aperture, focal length, distance scale): not yet located as
  such. The 8-byte record walker at `0x131080` and the `0x1CB49E` family (persistent
  request block `0x9D2FF270`) are the candidates. The UI strings `LENS :`,
  `FOCAL LENGTH :` (`0x27E7DC/0x27E7EC`) read state that must be filled from
  lens-CPU reads.

---

## 4. Aperture and shutter actuation (body mechanics)

This layer is the **DSP sequencer block** — see `FIRMWARE-FULL-MAP.md` §5c for the
register dispatch (`0x04000000` master, `0x04000004/08` channels, `0x04001000/0x04002000`
data paths; handlers `0x3BF33C/0x3BF298/0x3BF1FE/0x3BF2AC/0x3BF212`; state block
`0x9D1B8C2C` with +0x0C/+0x0E summed pair, clamped vs `0x9D1C29AC`). Additional
decoding this session:

### 4.1 The error-descriptor table — the physical stops, named [D]

ROM table **`0x43E8D0–0x43E9E8`** (sparse, error-code → message pointer):

| Table @ | Message (string @) | Meaning |
|---|---|---|
| `0x43E8D0` | `@Battery Removal Error` (`0x27A854`) | battery pulled mid-sequence |
| `0x43E8D4` | `@Default Position Error` (`0x27A83C`) | mechanism not at default |
| `0x43E8D8` | `@End Position Error` (`0x27A828`) | travel end not reached |
| `0x43E904–043E90C` | `@Mirror Up Sequence PI Error 1/2/3` (`0x27A808/7E8/7C8`) | mirror-up photo-interrupter timing |
| `0x43E940` | `@Aperture Control Under Run Error` (`0x27A7A4`) | aperture pulse count under |
| `0x43E944` | `@Aperture Control Over Run Error` (`0x27A780`) | aperture pulse count over |
| `0x43E948` | `@Electronically-controlled Aperture Lens, Aperture Control Error` (`0x27A73C`) | E-lens iris command failed |
| `0x43E94C` | `@…Max Aperture Reset Error` (`0x27A6F8`) | E-lens iris home/reset failed |
| `0x43E960` | `@Irregular Pulse Cycle Detected` (`0x27A6D8`) | PI pulse cadence out of spec |
| `0x43E964` | `@Aperture Control Pulse Error` (`0x27A6B8`) | aperture pulse train error |
| `0x43E980` | `@Front-curtain Run Time Out` (`0x27A69C`) | front curtain did not arrive |
| `0x43E9C4–0x43E9CC` | `@Mirror Down Sequence PI Error 1/2/3` (`0x27A678/654/630`) | mirror-down PI timing |
| `0x43E9E8` | `@Mirror Down Default Position Error` (`0x27A60C`) | mirror park failed |

**Conclusions [I]:** "PI" = **photo-interrupter** feedback on the mirror and aperture
mechanisms; the aperture is **pulse-driven and counted** (over/under-run errors =
count-based stop detection); E-type lenses do their own iris via the lens CPU
(dedicated error class), older lenses use the body's pulse-driven lever; the shutter
is a two-curtain mechanism with a front-curtain arrival timeout.

### 4.2 The shutter/aperture timing table `0x9D1C29AC` [D]

Consumed heavily in **`0x3BD43E–0x3BE910`** (the sequencer's parameter builder):

- `0x9D1C29AC+0x00` u16 — limit value (clamped against the state-block sum;
  `0x3BD43E`: `R5 = *0x9D1C29AC; 0x3BD7C2(R4, R5)` then `R4 < 0` → fail flag).
- `0x9D1C29AC+0x02` u16 — entry count.
- `0x9D1C29AC+0x0C` u32 — pointer to a u16 array (pulse/timing samples).
- `0x3BD456` copies `count` (u16, x2) half-words from the array into a stack block
  (0x2A bytes) — the per-sequence pulse/timing program. **[I]** physical units
  (pulses vs µs) not determined.

Work-queue side: `0x9D1B8C30/38/40` are queue heads for pending mechanism commands;
`0x10DE00–0x10E120` is the queue manager (enqueue `0x1638E0`, dequeue `0x163926`,
notify `0x24D6E4(0x25, 0x40000000)` = `set_flg`). The state block `0x9D1B8C2C`
(+0x0C/+0x0E pair at `0x9D1B8C38/3A`) is updated here and consumed by the DSP writer
per §5c. **[D]**

### 4.3 Open on aperture/shutter [?]

- The exact register field map of `0x04000000` writes (which half-word = mirror motor,
  which = curtain magnet, which = aperture pulses) — §5c established the dispatch but
  not field semantics.
- The **shutter sequence order** and where Tv is actuated: implied by the error names
  (mirror-up → front curtain → exposure → rear curtain → mirror-down → charge) but the
  sequencer's state table is not decoded.
- Who indexes the error table `0x43E8D0` (the error reporter) — pointer found in ROM
  data; the indexing code not yet traced.

---

## 5. Quick reference — the two hardware surfaces

```
FOCUS MOVE (AF-S lens):
  AF state machine [?]  →  I2CApi_Request 0x1C1F7C (opcode 0x34/0x46/0xa8)
      → 0x19A29E → 0x5C002000 (CMD 0x00, SUB 0x25, DATA 0x09, CMD 0x52, poll, SUB 0x05)
      → lens CPU → AF motor in lens
      completion: 0x19A34C → set_flg(0x2C,2) → waiter returns

APERTURE (E lens):  same I2C path, "Electronically-controlled Aperture" commands
APERTURE (old lens): DSP block 0x04001000/2000 pulse train + PI count
SHUTTER / MIRROR:    DSP block 0x04000000/04/08, state 0x9D1B8C2C,
                     timing table 0x9D1C29AC, sequencer 0x3BD43E–0x3BFxxx
FLASH:               same sequencer region (0x3BF000, RedEye Library 0x570000)
```

---

## 6. Ranked remaining unknowns

1. **Who writes job+0x4FDC (the AF value)** — the AF measurement function itself.
   Decidedly not a plain FR-code store; run the emulator with a watchpoint
   (DMA vs CPU) during half-press. Until this is settled, contrast vs phase detect
   is open.
2. **The AF search state machine** — states of the +0x4FCA dispatch (`0x295D4C`)
   mapped to AF decisions; who commands focus moves on lock/fail.
3. **The focus-drive I2C message** — which opcode/payload of `I2CApi_Request` moves
   the AF motor (emulator trace of `0x1C1F7C` during AF).
4. **Lens-data tables** — aperture / focal length / distance scale source (candidates:
   the `0x131080` 8-byte-record walker, `0x1CB49E` + `0x9D2FF270`, `0xa8` transfers).
5. **DSP register field semantics** (0x04000000 family) and the shutter sequence order;
   the pulse units of the `0x9D1C29AC` table.
6. **Error-reporter index** into `0x43E8D0` (to reach the sequencer's fault paths).
7. `0x244E58/0x2450E6` body (partially undecoded) — per-job AE/AF evaluation?
   Decode past the `halt_baddata` regions (Ghidra dead-ends; the asm listing is fine).

**Safety:** nothing in this map authorizes patching opcodes/registers/control flow.
Only data values (tables, limits like `0x9D1C29AC`, settings bytes) are patch surfaces.

> **Correction 2026-12-26:** `0x9D...` addresses are RAM. No ROM source or saved copy is shown for them, so there is nothing proven to patch.

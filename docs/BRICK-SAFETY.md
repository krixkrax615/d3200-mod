# Brick-Safety Guidelines — Nikon D3200 firmware patches

**Applies to:** every build produced by `tools/patch-firmware.js` for the D3200 1.04
**Status:** mandatory. Follow every step. No exceptions for "small" patches.
**Last updated:** 2026-12-23

---

## 0. The one rule

> **A patch may only change values the firmware *reads*. It may never change how the
> firmware *branches*, and never anything in the boot block.**

If a change would alter a jump target, an instruction opcode, a register field, an
interrupt vector, or any byte in block0 — **do not make it**. That is the entire brick
boundary.

Everything else (table constants, immediates, window sizes, bitrates, geometry) is a
runtime value. A wrong runtime value gives a black frame, a refused recording, or a hung
Live View — all cleared by a power cycle. None of those is a brick. A wrong control-flow
change can execute data as code or loop forever and hang the CPU.

> **Correction 2026-12-26:** "All cleared by a power cycle. None of those is a brick" is too strong. It is not proven for data read at start-up, by the menu, the card driver or the updater (see the correction at the end of this file). Treat such a change as able to make the camera unrecoverable. The rules in this file are unchanged.

---

## 1. Address & file conventions (get these wrong and nothing else matters)

| Item | Value |
|---|---|
| Stock file | `firmware/extracted/D3200Update/D3200_0104.bin` |
| Stock MD5 | `4aa15d2a092a0ae8a84672394a553fc2` |
| Total size | 13,893,762 bytes |
| Header + block table | file `0x00`–`0x6F` |
| **block0 (BOOT)** | file `0x70`, length `0xC0002` → ends `0xC0072` |
| **block1 (main)** | file `0xC0072`, length `0xC80000` |
| mem address | `mem = block_offset + 0x40000` |
| Ghidra / C export | `0x50000000 + mem` (e.g. `FUN_50060ed4` = mem `0x60ED4`) |
| Patch JSON `file_offset` | **block1-relative** (i.e. `mem − 0x40000`) |
| Encoding | XOR with `tools/xor-tables.json` (`Xor_Ord1/2/3`) |
| Block CRC | CRC-16/CCITT, **init 0**, poly **0x1021**, MSB-first, over the **decoded** block minus its last 2 bytes, stored **big-endian** |

**Critical:** the CRC is computed over the *decoded* image, not the raw file. Computing it
over raw bytes is the #1 self-check mistake.

Sanity anchor: lossless hook `file_offset 0x172068` → `mem 0x1B2068`. If your mapping
doesn't produce that, stop.

---

## 2. Patch safety classes

| Class | What | Allowed? | Example |
|---|---|---|---|
| **A** | Data-table constant (u16/u32) | ✅ always | bitrate `0x2398C`, LV timeout `0x23A352` |
| **B** | Non-branch code *immediate* only | ✅ with proof | geometry immediate `0x6D6EC` |
| **C** | Control flow: branch target, branch condition, opcode, register field, inserted code | ❌ **forbidden** | trampolines, `BRA` inserts, `BEQ→BRA` flips |
| **D** | block0 / boot / vectors / header | ❌ **absolutely forbidden** | — |

### Class B requires proof, in writing
Before shipping a Class-B patch, show:
1. the **before/after bytes** at the site,
2. that the **opcode byte is unchanged**,
3. that the **register nibble is unchanged**,
4. that only the **immediate** bytes differ,
5. that no changed byte is a **branch opcode or its target**.
**Compare-immediate exception:** if changing an immediate changes the outcome of a conditional
branch (for example, `CMP #2` → `CMP #0` before a `BEQ`), it changes control-flow behavior and
is Class C for this project. It is forbidden even though the compare opcode/register bytes are
unchanged. Id 32 is blocked under this rule.

Acceptable example:

```
blk1+0x19B1A8   9b 00 17 80  ->  9b 00 07 80     LDI:20 #6016,R0 -> #1920,R0
                  ^^^^                                opcode 0x9B kept, reg R0 kept
                  only bytes 2-3 (the immediate) differ
```

### FR80 encodings (verified against known sites)
```
LDI:8   imm8, Rn   =  C0|(imm>>4) , ((imm & 0xF)<<4)|n
LDI:20  imm20, Rn  =  9B , ((imm>>16)&0xF)<<4|n , (imm>>8)&0xFF , imm&0xFF
LDI:32  imm32, Rn  =  9F , 8|n , imm32 (big-endian 4 bytes)
BRA:D   target     =  F0 , ((target-pc)/2 - 1) & 0xFF
CALL:D  target     =  2 bytes, target = pc + 2*(op - 0xD7FF)
```
For `LDI:20` the immediate spans the high nibble of byte 1 **and** bytes 2-3; the register
is the **low nibble** of byte 1 — preserve it. For `LDI:32` the immediate is bytes 2-5 and
byte 1 is `0x80|reg`.

---

## 3. What is blocked and why

| ID | Why forbidden |
|---|---|
| 1 | Replaces a `CALL` with NOPs + `LDI` (removes a call = control flow) |
| 2 | Flips branch conditions (`E2→E0` etc.) |
| 9 | Installs a `JMP` trampoline (works for lossless, but is control flow) |
| 10 | Edits branch instructions |
| 20 | Rewrote a case body with `BRA:D` + NOPs (and failed on camera) |

The patcher refuses any build containing a blocked ID. Do not build around this.

**Note on id 9:** its trampoline was byte-verified faithful (reproduces the 14 replaced
instructions verbatim and returns to `0x1B2076`) and gives proven lossless NEF (4078/4096
code values). It is nonetheless Class C. The correct fix is to enable lossless by the
**data-only** route — setting the NEF-compression mode byte to `2` (see
[FIRMWARE-MAP.md](FIRMWARE-MAP.md)) — so it stays out of the build.

> **Correction 2026-12-26:** the mode-byte route is not the only one. Patch id 40 (value immediates) gave lossless NEF on the camera (`PATCHES.md`, id 40). Whether id 40 satisfies section 0 is still not decided (same entry). Id 9 stays blocked.

---

## 4. Build pipeline (the patcher's own gates)

`node tools/patch-firmware.js <stock> <out> --select <ids>` enforces, in order:

1. **MD5 gate** — input must be `4aa15d2a092a0ae8a84672394a553fc2`
2. **Blocked-ID gate** — no Class C/D patch may be selected
3. **Original-bytes check** — every `orig` must match at its site before any write
4. Applies patches, recomputes both block CRCs
5. **Byte-diff audit** — unexpected changed bytes must be 0

If any gate fails, the patcher refuses. **Never patch around a failed gate.**

---

## 5. Independent verification (run on EVERY build)

Do not trust the patcher's own "VERIFICATION PASSED". Verify with a separate script that
does its own XOR, its own CRC, its own block parse. All must pass — see the full checklist
in [TESTING.md](TESTING.md). The two strongest checks:

- **inverse round-trip** (undo all patches, redo CRCs) must reproduce Nikon's file exactly
  (MD5 `4aa15d2a092a0ae8a84672394a553fc2`);
- **no opcode/register/branch byte changed** anywhere (enforces §0).

---

## 6. Flash procedure

Full step-by-step in [TESTING.md](TESTING.md). The two rules that matter most:

- **Battery ≥ 95%** — losing power mid-flash can brick the camera. It is not the only way: see the correction at the end of this file.
- **Unplug USB first** — the Update button is hidden while USB is connected.

> **Correction 2026-12-26:** no camera record or code address was found for "the Update button is hidden while USB is connected". Not proven. The rule stays: unplug USB first.

Recovery is **not** proven if a flash leaves the main program unable to reach the Update menu (correction at the end of this file). If the menu works, flash the stock image the same way. The stock image file round-trips exactly; that shows the file is intact, not that recovery works. [2026-12-26: this line used to read "Recovery is always possible".]

---

## 7. Known hazards (do not repeat these)

| Hazard | Detail |
|---|---|
| **Low battery** | Found at 20% before an earlier flash. Always charge first. |
| **Stale build `full-with-lossless`** | Wrote flag `0x9D26459B` — wrong byte. Correct is `0x9D264599`. Do not flash. |
| **Address-mapping errors** | `mem = block_offset + 0x40000` for block1, but the C export also has low `FUN_5000xxxx` names from another Ghidra segment. Use the `0x172068 → 0x1B2068` anchor. |
| **`file_offset` for an `LDI:32`** | The *immediate* starts 2 bytes after the opcode. Scanning must yield the immediate's index. Cross-check against a known site (id 7 first site = `0x2398C`). |
| **CRC over raw bytes** | Must be over the decoded image. See §1. |
| **Conflicting patch IDs** | id 24 replaces 7 and 23. ids 11/12/17 share the `0x2813F4` table. ids 13–16 share `0x210DA`/`0x210E0`. ids 22 and 25 share `0x1DB1BC`. Never combine conflicting IDs. |
| **USB connected** | Update button is hidden. Unplug first. |

---

## 8. Conflict matrix

| ID | Purpose | Site | Conflicts with |
|---|---|---|---|
| 7 | 64 Mbps HQ | `0x2398C…` (12) | 3, 4, 5, 6, 24 |
| 8 | LV 3-hour | `0x23A352` | — |
| 22 | 1:1 readout | `0x1DB1A8/B`, `0x1DB1BC/C` | 25 |
| 24 | uniform 64 Mbps | 72 sites `0x2398C…` | 3–7, 23 |
| 25 | 1:1 cases 7/8 only | `0x1DB1BC/C` | 22 |

Safe production combo: **8, 22, 24** (+ a data-only lossless patch once available).

> **Correction 2026-12-26:** "safe production combo" is not supported. Id 22 is marked "No effect shown" (`PATCHES.md`) and that build was never flashed (`firmware/README.md`).

---

## 9. Sign-off template (fill in before every flash)

```
BUILD:    <filename>   MD5 <hash>
SELECT:   ids <list>
CLASS:    all A/B, no C/D          [ ]
CHECKS:   size / boot 0 / CRCs / inverse==stock / 0 unexpected / op+reg preserved  [ ]
BATTERY:  >= 95%                   [ ]
CARD:     formatted in camera, MD5 re-read  [ ]
USB:      unplugged                [ ]
RESULT:   <camera evidence, or "not yet tested">
```

A build is **not ready to flash** until every box is ticked. A build is **not confirmed**
until [TESTING.md](TESTING.md) has camera evidence for it.
## Lessons from 2026-12-23 (the lossless regression)

1. **Never silently regress a camera-proven feature.** Lossless NEF was proven working
   (4078/4096 code values). When the "absolute / no control flow" rule was applied, id 9
   was blocked and lossless disappeared from the build. A rule conflict must be surfaced
   and decided, not resolved by quietly dropping a working feature.
2. **Do not substitute an unproven patch for a proven one.** The data-only replacement
   (id 28) was shipped as if equivalent. It was not: 741 code values, i.e. lossy. Always
   label a hypothesis as a hypothesis and measure it (code-value count) before calling it done.
3. **Class B is not one risk level.** Changing a *data value* (a bitrate, a table entry)
   cannot change which instruction runs. Changing a *compare operand* (id 32) changes which
   branch runs even though the opcode and register are preserved; that violates this project's
   hard no-control-flow rule and must be blocked, not treated as an acceptable Class-B edit.
4. **Distinguish a verified hook from a blind branch.** Id 9's trampoline reproduced the 14
   replaced instructions verbatim, returned to the exact next address, and only clobbered
   registers proven dead afterwards. That is materially different from inserting a branch
   into unknown code (id 20), which also failed on camera.
5. **Empirical beats structural.** Four window patches were byte-correct and structurally
   plausible and did nothing. Verify behaviour, not just bytes: inverse round-trip proves
   the file is right, not that the patch does what you intended.

**Lossless status (2026-12-23):** id 9 is the only camera-proven lossless route
(4078/4096 values), but it uses a trampoline and is blocked by the hard rule. Id 28
produced 741 values. Id 32 (`CMP #2` -> `CMP #0` at `0x208276`) produced a NEF with
769 values, matching the lossy control, and changes branch selection; it is not an
acceptable route under the hard no-control-flow rule. The card contained the id 32
build, but the camera's installed firmware at exposure time was not independently
verified. Do not describe id 28 or id 32 as working; trace the actual mode source before
considering another compliant patch.

## User-approved exceptions
**2026-12-26, id 94 (playback of 64 Mbps clips).** The user explicitly allowed three limit immediates (`0x70C82`, `0x70F56`, `0x71172`) that feed a compare and change its outcome. Reason: no values-only route keeps 64 Mbps at 1080p. Conditions met: opcode and register bytes unchanged, buffers enlarged in the same patch, layout and checks run in the emulator (`tools/fr-harness/PlayProof.java`).
The user also said on the same day that the rule may be applied less strictly when needed. Any further exception still has to be named, explained and shown to the user before it goes on the card. Never relaxed: block0, boot code, header, checksums, and the USB warning.

## Correction 2026-12-26: recovery from a bad main program is NOT proven
Study of the reset path and updater (parts re-checked against the image):
- The "Firmware version > Update" code and the flash writer are part of the main program (block1: `0x197C32`-`0x199FFF`, writer copied to RAM from `0x455AC4`). No other way into the updater was found.
- The update file leaves `0xE0000`-`0xFFFFF` blank, and main code calls into that range: resident code is on the camera that we do not have. Whether it can load firmware from the card is unknown.
- Block0 is MIPS code for the second processor, not the main processor's boot block as section 3 and others say.
- So if a flash leaves the main program unable to start as far as the menu, **assume the camera cannot be recovered without hardware tools**. This applies to code changes and also to data values read during start-up, the menu, the card driver or the updater. "Recovery is always possible" (section 6) is not supported.
- Interrupted update (battery, power): the start-up area is erased first and written last; keep the battery full.

These rules are project conventions. Nothing in the file format or the tools enforces them: `verify-image.py` does not check for opcode, register, branch or boot-block changes and skips builds it does not list. Passing it does not prove a build is values-only or will start (SAFETY-HEADROOM-AUDIT.md, B3).

## Update 2026-12-26: resident code read from the camera

The 128 KB at `0xE0000`-`0xFFFFF` was read over USB (two identical copies). Full trace: [RESIDENT-CODE.md](RESIDENT-CODE.md). From disassembly only, nothing tested by a flash:

- The reset word at `0xFFFFC` is `0xE0000`. The resident code stays in control if port `0x50000119` bit 2 is 0, or the word at `0xDFFFC` is `FFFFFFFF`; otherwise it jumps to the main program.
- It can then flash a card file `R830????.BIN` of exactly 13,107,200 bytes (decoded main program). It does not accept the official update file.
- `L830????.BIN` overwrites the resident code itself. **Never put an L830 or R830 file on a card.**
- With nothing held, port `0x50000119` read `0xA4` (bit 2 set) on the running camera. Which control clears it is unknown.

So recovery from a complete but broken main program is **not proven**. Earlier statements that reset starts at `0x40000` are wrong.

## Update 2026-12-27: recovery proven on the camera

With the hook (patch 100) installed, a full restore through the resident loader worked, including after an interrupted attempt ([RECOVERY-HOOK-PLAN.md](RECOVERY-HOOK-PLAN.md)). This covers a bad main program only while the hook itself still runs; a fault in the hook, the vector word or the resident code is not covered.

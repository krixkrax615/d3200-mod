# 1 — Route inventory for 1080p24 64 Mbps in-camera playback (2026-12-27)

**Agent A of 6. READ-ONLY.** This is a **route INVENTORY, not a recommendation**. No
route below is asserted to work, to be safe, or to be preferred. No predictions
about the camera are answers. Sources: `d3200-b1-full.asm`, decoded stock image
`b830104a.bin` (13,107,198 B, `mem = file_offset + 0x40000`), patch DB
`tools/d3200-0104-patches.json`, `firmware/recovery/main24-hook-main-program.bin`
(MD5 `a16c0fcc6224b3322467eaaaa1429702`) and
`stock-1.04-main-program.bin` (MD5 `412a5ecc47ceef0dc6f916088825e7e3`), the
docs named in the task, and new emulator harness runs described in §4.

**Tags.** `[code]` disassembly / bytes / patch DB / emulator Java sources;
`[emulator]` harness run; `[camera]` quoted camera observation; `[doc claim]`
quoted project note; `[inference]` labelled reasoning, **never an answer**;
`[guess]` D5100-derived name. `[emulator]` and `[inference]` are never promoted
to `[camera]`. **Computed calls are NOT proof of absence.** An `[unknown]` always
has a settling trace. No firmware build, SD card, flash, USB, commit or push;
no existing file modified. Harnesses, logs and artifacts only in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent1\`. "Emulator run"
= bytes loaded into `DebuggableMemory` and changed there only; no firmware file.

**Address convention.** `mem = file_offset + 0x40000` `[code]`. Firmware bytes
are big-endian. Base build = MAIN24_HOOK (patch 100 present: 44 hook bytes at
mem `0xD5C00`, file `0x95C00`; vector word at mem `0xDFFFC`, file `0x9FFFC` =
`000d5c00`; patch 96 at mem `0x63D1A`, file `0x23D1A` = `C0F4`) `[code]`.
Base vs decoded stock: 2,496 differing bytes, file `0x2398C`..`0x3E9A97` plus
the hook and vector `[code]`.

## 0.1 Column legend for §2

- **Class** `V` = values-only (Class A ROM data or Class B instruction
  immediate; opcode/register bytes unchanged). `P` = program-flow (opcode,
  register, branch opcode/target, compare-immediate whose branch outcome
  changes, ROM jump-table entry, or inserted code). `V*` = byte-legal Class B
  immediate whose *behaviour* is program-flow (named exception required).
- **Forbidden / new code**: every site in §2 was checked against §5 and is
  **clear** of the hook, vector, boot and `0xE0000`-and-up regions. `V` ⇒ no new
  code, so "new code only during playback" is satisfied vacuously. `P` ⇒ any
  inserted code must be gated to playback; whether the containing routine is
  reachable at power-on/menu/card handling/updater is `[unknown]` (§6 U-21),
  except where a static call site is quoted.
- **Status**: `[code]` (byte/address fact), `[emulator]` (measured on synthetic
  state), `[unknown]` (not established), `[camera]` (quoted observation).

---

## 1. Verified baseline (facts used below)

`[code]` Four GOP-buffer sizes `LDI:32 #0x00300000,R7` at `0x6E4C2`, `0x6E4D2`,
`0x6E4E0`, `0x6E4EE` (immediate words at `0x6E4C4`, `0x6E4D4`, `0x6E4E2`,
`0x6E4F0`); layout builder `0x6E464`/`0x6E468` calls `0x6E96A` 37 times;
getter `0x6E994` / `0x71550`; slot table `S = 0x9D290288`. Capacity immediates
`0x709E6`, `0x70AC8`, `0x70C26`, `0x70DF6`, `0x710A0`; limit compares
`0x70C82`, `0x70F56`, `0x71172` (`LD @(0x08,desc),R0; LDI:32 #0x00300000,R1;
CMP R1,R0; BLS pass`), fourth check `0x70B2A` with threshold `[0x70ACA]−R11`
(`0x70ACE SUB R11,R0`, `0x70B26 CMP R1,R0`, `0x70B28 BLS`).

`[code]` Window setup `0x888A0`: playback branch `0x888AC`–`0x888C4`
(`0x8AB24`→`0x50014158` = `[0x9D325EF0] & 0x3FFFFFFF`, mask immediate at
`0x888A4`/file `0x488A6`; `0x888BE` `LDI:32 #0x00600000,R4` → `0x8AB38`→
`0x5001415C`, immediate bytes `0x888C0`/file `0x488C0`), recording branch
`0x888CE`–`0x888E6` (`0x8AE1E`/`0x8AE32` → `0x50014958`/`0x5001495C`,
`0x888E0` immediate bytes `0x888E2`/file `0x488E2`). `0x887EE BRA 0x888A0`.
`[doc claim]` `PLAYBACK-CHAIN-TRACED.md` §1 calls `0x888A0` "codec window setup
(called at boot/codec init)".

`[code]` `codec_addr = physical − [0x9D325EF0] + 0xC00000` at
`0x89E1E`–`0x89E32` (constant at `0x89E26`, immediate bytes `0x89E28`/file
`0x49E28`), inverse `0x89C78`–`0x89C92` (constant `0x89C78`, immediate bytes
`0x89C7A`/file `0x49C7A`). `0x87CBA`/`0x87CC0` validates the four base
pointers (`0x87D4A`–`0x87E12`: bit `0x80000000` set, low 10 bits clear) and
stores `[0x9D325EEC]`,`[0x9D325EF0]`,`[0x9D325EF4]`,`[0x9D325EF8]` at
`0x87E14`–`0x87E2E`.

`[code]` Validator `0x6FC62`: `[file_info+0xD8]` → `[ctx+0x18]`;
`0x6FC6A A540` (`ADD2 #-0x0C,R0`), `0x6FC6C C13C` (`LDI:8 #0x13,R12`),
`0x6FC6E CMP R12,R0`, `0x6FC70 BNC:D 0x6FC80`, `0x6FC74 LDI:32
#0x000D2C60,R12` (bytes `0x6FC78`), `0x6FC7C LD @(R13,R12),R12`,
`0x6FC7E JMP @R12`; table `0xD2C60`–`0xD2CA8` (19 words, valid
`0x0006FC9A` at indices 0/3/12/18 = lengths 12/15/24/30); adjacent in-use
table `0xD2CAC` (8 entries, `0x70DAA`). `[file_info+0xD8]` written at
`0x6799C` inside `0x678AE` from `[R14−0x3DC]` computed by `0x7B45A`
(`0x6795E`); `0x679AC` writes `[+0xDC]`.

`[camera]` Quoted camera facts used here (from `KNOWLEDGE-MAP.md` §§9c/11/13/14,
`PLAYBACK-DEEP-DIVE.md` §6):
- "stock refused a 3,953,857-byte GOP: exit 4, 0 frames sent" (§13).
- 64 Mbps GOPs 4.18–4.51 MB; `GOP720` (ids 8,24,40,96) DSC_1595, 15 frames
  per group, largest group 2,095,842 B, 64.7 Mbps, "plays on the camera with
  sound" (§14).
- "`USBPLAY` (ids 8,24,40,94)": "exit 3; 38 frames sent ... losses only in
  buffers 2 and 3" (§11/deep dive §6).
- "`USBPLAY2 result [camera + USB, 2026-12-26]`: same clip, **exit code 3
  again**, and earlier: 23 frames sent to the decoder (38 before), GOP 2
  (buffer 1) lost decode-order frames 5, 7, 9, 10. So the memory-range
  explanation is not supported: the wider range and smaller buffers did not
  help and may have hurt (one run each, run-to-run variation unknown)."
- "`Control [camera + USB, 2026-12-26, USBPLAY2]: stock-rate clips fail too`
  (user: every video on the card) ... exit 3, 37 frames sent, GOP 3 lost
  frames 1, 3 and later ones. **So bitrate and GOP size are not the cause**".
- "`PLAY64 [camera]`: a 64 Mbps clip plays about 2 s, the picture glitches
  and stops, sound goes on, then back to the gallery" (§9c).
- "`DSC_1578` (720p60 ...) fails too: 48 frames sent, GOP 2 lost decode-order
  frames 11, 13, 15"; "after the first lost picture every second submitted
  frame" gets no result (§12 `[camera]`).
- "`MAIN24_80` clips ... video 14.3 Mbps ... 14.5 Mbps ... MAIN24_80 records
  about 14 Mbps: do not use it" (§14).

`[doc claim]` `PARKED-OPTIONS.md` correction: "the recorded normal-rate failure
is on `USBPLAY2` (id 95). A normal-rate test on an id 94 build was not found, so
for id 94 alone this is **not proven**. Would prove it: a normal-rate clip on
ids 8, 24, 40, 94. Both ids stay rejected." `KNOWLEDGE-MAP.md` §14: "**So the
buffer patches 94 and 95 broke playback and are Rejected.** Why moved buffers
break the decoder is not established."

---

## 2. Route inventory (grouped)

### A. Recording-side GOP shrink (keep 64 Mbps, make every GOP fit stock 3 MB)

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| A1 | `0x63D16` / `0x23D16` (byte `0x23D17`) | `C0C4`→`C064`: `LDI:8 #12,R4`→`#6,R4`, case 0 of getter `0x63D02` (jump table `0xCFC84`) | `V` | clear; no new code | `[code]` encoding; `[unknown]` which capture mode selects case 0 (§6 U-1); `[unknown]` encoder honours 6 and produced GOP size |
| A2 | `0x63D1A`,`0x63D1E`,`0x63D22`,`0x63D26`,`0x63D2A`,`0x63D2E`,`0x63D30` / `0x23D1A`..`0x23D30` | scale other leaves (12/15/24/30) for other rates; `0x63D1A` already `C0F4` in base (patch 96) | `V` | clear; no new code | `[code]` table + `[camera]` 720p60 15-frame GOP works (`GOP720`) |
| A3 | `0x65686`, `0x65812` (`CMP R1,R0` on `[0x9D28A53C]`), writer candidates `0x64A70`, `0x64A8A`, `0x6999E` | change the chunk-end frame count itself (runtime field) | `P` (new code / pointer change) | clear; playback-only unproven (`0x65xxx` is record-side, so new code there would violate "only during playback" unless gated) | `[unknown]` what writes `[0x9D28A53C]` (§6 U-2) |
| A4 | `0x67736`–`0x67860` (timescale tables), `[R9+0xF0]`→`[R8+0x38]` at `0x6FDA6`/`0x6FDA8`/`0x6FDC4` | change audio samples-per-chunk expectation to match a 6-frame GOP | `V` (table values) / `P` (new derivation) | clear; `V` no new code | `[code]` tables; `[camera]` the silent-audio prediction for `GOP720` was wrong (played with sound); `[unknown]` 6-frame sound (§6 U-3) |
| A5 | codec config writer `0x89F9E` (`+0x1804`..`+0x183C`, `+0x1B88`..`+0x1B8C`; `0x8A064 STH` at `+0x1806`), `0x6A16E` | set an encoder GOP/I-frame field if one exists | `V` for existing immediates; `P` for new fields | clear; new code (if any) must be playback-gated | `[unknown]` no GOP/I-frame field identified (§6 U-4) |

`[doc claim]` `PLAYBACK-1080-GROUP6.md` §1.1: "**Which capture mode selects
case 0 (`0x63D16`) is `[unknown]`**"; `FIX-64MBPS-PLAYBACK.md` §5 C1 labels
case 0 "the 1080p24 case `[inference]`". `[doc claim]` `KNOWLEDGE-MAP.md` §9b:
"No values-only route keeps 64 Mbps for 1080p" — that statement is about the
strict values-only rule; A1 alone is values-only but needs group B acceptance.

### B. Playback acceptance changes (make a short GOP legal)

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| B1 | `0x6FC6A` / `0x2FC6A` | `A540`→`A5A0` (`ADD2 #-0x0C`→`#-0x06`) — changes a computed jump-table index | `V*` / `P` | clear; no new code but branch behaviour changes | `[emulator]` §4: 6 VALID, 30 REJECT |
| B2 | `0x6FC6C` / `0x2FC6C` | `C13C`→`C19C` (`#0x13`→`#0x19`), changes `CMP R12,R0; BNC` at `0x6FC6E`/`0x6FC70` | `V*` / `P` | clear | `[emulator]` `Group6Proof`: len 30 NO STOP, reads target from `0xD2CAC` |
| B3 | `0xD2C78` (idx 6), `0xD2C84` (idx 9) / `0x92C78`, `0x92C84` | `0x0006FC80`→`0x0006FC9A` (ROM jump-table entries) | `P` | clear; no inserted code | `[emulator]` §4 SHORTGOP_ACCEPT: 6,12,15,24 VALID; 30 REJECT |
| B4 | `0x6FC74` immediate bytes `0x6FC78`–`0x6FC79` / `0x2FC78`–`0x2FC79`; new table `0xD7300`–`0xD7363` / `0x97300`–`0x97363` | retarget table base `0x000D2C60`→`0x000D7300`; new 25-word table with valid entries at indices 0,6,9,18,24 | `P` | clear (new bytes at file `0x97300`, between hook and vector); new ROM data, not executing code | `[code]` my checks: 100 bytes all `FF` in both stock and base; census of `d3200-b1-full.asm` finds exactly one `0x000D2C60` literal (`0x6FC74`), one `0x000D2CAC` (`0x70DAA`), no `0x000D7300`; `[doc claim]`+`[emulator]` parent's `0-parent-candidate-proof.md` §3 proves validator branches only |
| B5 | `0xD2CAC`–`0xD2CC0` / `0x92CAC`–`0x92CC0` | extend `0xD2C60` past index 18 | — | clear | `[code]` overwrites the in-use 8-entry jump table referenced at `0x70DAA`; `[doc claim]` `SAFETY-HEADROOM-AUDIT.md` §C row 6 / `FIX-64MBPS-PLAYBACK.md` §5 call this unacceptable ("NEVER") |
| B6 | `0x6FC70` (`BNC:D`), `0x6FC80` error path, `0x6FC8E` `LDI:8 #0xFF,R4`, `0x6FC96 JMP:D 0x6FDC8` | NOP/invert branch or redirect error path to `0x6FC9A` | `P` | clear; playback-only reach `[unknown]` | `[code]` addresses; `[unknown]` downstream effect |
| B7 | `0x6FC9A`, `0x6FCA0` (`CMP #0`), `0x6FCA6` (`CMP #1`), `[file_info+0xDC]` written `0x679AC` | accept a different `[+0xDC]` file-type flag | `P` | clear | `[code]`; `[unknown]` relevance to 64 Mbps |
| B8 | `0x6F9DA`/`0x6F9E0` (call to `0x678AE`), `0x6FC62` caller chain | insert a playback-time comparison accepting 6 and branch to `0x6FC9A` | `P` (new code) | clear; **must be gated to playback**; reachability `[unknown]` (§6 U-21) | `[unknown]` |
| B9 | `0x6799C` (`ST R4,@(0xD8,R8)`), `0x67980`, `0x6795E` (`0x7B45A`) | force `[file_info+0xD8]` to an accepted value | `P` | clear; playback-only reach `[unknown]` | `[unknown]` exact table behind `0x7B45A` (§6 U-5) |

`[code]` B1–B4 change no opcode or register byte. B4's new table is **new ROM
data (jump targets)**, so it is program-flow in effect; `[doc claim]` parent's
proof names that risk. `[emulator]` B3/B4 prove only the validator branch path,
not camera playback.

### C. Buffer enlargement

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| C1 | id 94: `0x6E4C4`,`0x6E4D4`,`0x6E4E2`,`0x6E4F0`,`0x709E8`,`0x70ACA`,`0x70C28`,`0x70DF8`,`0x710A2`,`0x70C84`,`0x70F58`,`0x71174` / `0x2E4C4`,`0x2E4D4`,`0x2E4E2`,`0x2E4F0`,`0x309E8`,`0x30ACA`,`0x30C28`,`0x30DF8`,`0x310A2`,`0x30C84`,`0x30F58`,`0x31174` | all `00300000`→`00600000` (four 6 MB buffers) | `V` except the 3 limit compares = `V*` | clear; no new code | `[code]`+`[emulator]` §3/§4; `[doc claim]` patch DB level `Rejected`; `[camera]` failure facts quoted in §1/§3 |
| C2 | id 95 = C1's 12 sites →`004C0000` plus `0x888C0`/`0x488C0` and `0x888E2`/`0x488E2` `00600000`→`00980000` | four 4.75 MB buffers + both window sizes 19 MB | `V` except 3 compares = `V*` | clear; no new code | `[code]`+`[emulator]` §3/§4; `[doc claim]` patch DB level `Rejected`; `[camera]` failure facts quoted in §1/§3 |
| C3 | `PLAY64B` = id95 minus `0x888E2`; `PLAY64C` = 12 sites `00480000` + `0x888C0`=`00900000`; `ID94_PLUS_WINDOW` = id94 + `0x888C0`=`00C00000` | one-variable variants of C1/C2 | `V*` for compares, `V` otherwise | clear; no new code | `[emulator]` §4 exact layout/ceiling/window numbers; `[unknown]` camera |
| C4 | `LIMITS_ONLY` = `0x70C84`,`0x70F58`,`0x71174` → `00600000` only | raise the three ceilings without buffers/capacities | `V*` | clear | `[emulator]` §4: 3 compares accept 4,514,107 B while buffers stay 3 MB; 4th check still refuses; CPU-side mismatch proven, camera overrun `[unknown]` |
| C5 | **uncovered `0x00300000` immediates**: `0x67AB8`,`0x67AC6` / `0x27AB8`,`0x27AC6`; `0x6E862` / immediate `0x6E864`/`0x2E864` (region-2 slot `S+0x110`); `0x730EC`,`0x7314C`,`0x73214` / immediates `0x730EE`,`0x7314E`,`0x73216` = file `0x330EE`,`0x3314E`,`0x33216` | raise these too if they are ceilings | `V` | clear | `[code]` census: 18 `LDI:32 #0x00300000` in `0x60000`–`0x90000`, ids 94/95 cover 12 of them; roles of the 6 others `[unknown]` (§6 U-6) |
| C6 | `0x709AC`,`0x709B2`,`0x70A50`,`0x70A56`,`0x71816`,`0x71880` (`CMP #0x4`), strides `0x3E0` at `0x709A8`,`0x70A4C`,`0x71812`, descriptor base `0x9D290998`, getter `0x6E994`/`0x71550` | more than four GOP buffers | `P` (new code + loop bounds) | clear; playback-only reach `[unknown]` | `[code]` loop bounds; `[unknown]` codec/hardware support (§6 U-7) |
| C7 | `0x6E446` (`0x04000000` reservation), checks `0x6E902`,`0x6E922`,`0x6E93C`, `0x6E43C` getter | raise the 64 MB reservation | `V` | clear | `[emulator]` ids 94/95 stay inside 64 MB (§3); physical RAM beyond 64 MB `[unknown]` (`SAFETY-HEADROOM-AUDIT.md` §D row 5) |

`[code]` All id94/id95 `orig` bytes match the BASE build (only patch 96 and 100
differ at their own sites) — verified by `base_orig_check.py`.

### D. Buffer relocation

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| D1 | preceding slot sizes `0x6E4A4` (imm `0x6E4A6`/`0x2E4A6`, `0x00400000`), `0x6E4B2` (imm `0x6E4B4`, `0x00100000`), `0x6E4FA`,`0x6E508`,`0x6E51A` | move the four GOP buffers within region 1 by shrinking/expanding preceding slots | `V` | clear; no new code | `[emulator]` RELOC_BUFFER0 §4: base `R1+0x53C800`→`R1+0x33C800`, region1 used 26.236 MB, window base `0x0433C800`, **codec-relative submit addresses unchanged** (`0xC00100`,`0xF00100`,`0x1200100`,`0x1500100`) |
| D2 | runtime globals `0x9D31EEDC`/`0x9D31EED8` (region bases), writer `0x6E452`/`0x6E460`; `0x6E532 LD @R10,R4` (switch to region 2) | relocate buffers to another address region | `P` (new code) | clear; playback-only reach `[unknown]` | `[unknown]` hardware address decode; `[code]` `0x87D4A`–`0x87E12` requires bit `0x80000000` set + low 10 bits clear on base pointers |
| D3 | `[0x9D325EF0]` writer `0x87E1E`, 14 refs; `0x69FA0`/`0x69FAE`/`0x6A010` (buffer-0 arg to `0x87CBA`) | change the codec's stream-base anchor at playback init | `P` | clear; `0x887EE`→`0x888A0` runs in codec init `[doc claim]`, so new code there is **not** shown playback-only | `[code]` chain; `[unknown]` real boot value and hardware effect |
| D4 | `0x888A4` mask `0x3FFFFFFF` (bytes `0x888A6`/`0x488A6`) | change the mask applied to the window base | `V` | clear | `[code]`; `[unknown]` hardware interpretation |

### E. Window / register changes

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| E1 | `0x888C0` / `0x488C0` (immediate of `0x888BE`) | playback stream window size `0x600000`→ larger (`0x900000`, `0x980000`, `0xC00000` tested in §4) | `V` | clear; no new code | `[emulator]` `0x5001415C` takes the exact immediate; `[unknown]` unit/field width/hardware (§6 U-8) |
| E2 | `0x888E2` / `0x488E2` (immediate of `0x888E0`) | recording stream window size; id 95 changed it, `PLAY64B` leaves it stock | `V` | clear | `[doc claim]` `KNOWLEDGE-MAP.md` §13: "`0x888E0` sets the **recording** stream window ... id 95 changed it by mistake; keep it stock"; `PLAYBACK-DEEP-DIVE.md` §7 H2 is explicitly `[inference]` |
| E3 | accessors `0x8AB24`,`0x8AB38`,`0x8AE1E`,`0x8AE32`; registers `0x50014158`,`0x5001415C`,`0x50014958`,`0x5001495C` | change register addresses / write sequence | `P` | clear; codec-init path, playback-only `[unknown]` | `[code]` accessor bodies; `[unknown]` effect |
| E4 | `0x87E6C`–`0x888E6`, 69 getter/setter pairs `0x8A500`–`0x8B000`; fixed codec-work offsets `0x2000`,`0x600000`,`0xB00000`,`0xB60000`,`0x4FB000`; picture sizes `0x50014104`/`0x50014108` (`0x8A94C`/`0x8A960`/`0x8AC46`/`0x8AC5A`) | enlarge/change other codec work-area registers | `V` (immediates) / `P` (accessors) | clear | `[doc claim]` deep dive §1/§4: these are region-2 codec work-area registers, **not** GOP buffers; `[unknown]` which, if any, limits playback |
| E5 | `0x8A974` (`LDI:32 #0x5001410C,R0`), pitch mask `0x7FF` | widen codec pitch register | `V` | clear | `[code]` kmap §14: 2048 or wider cannot be set; this is a **recording/saved-file** limit, not a GOP-buffer limit |
| E6 | hardware field width of `0x5001415C`/`0x5001495C` | not a firmware byte; no FR-code route exists | — | — | `[unknown]` (§7 H4 is `[inference]`); settling trace §6 U-8 |

### F. Limit-compare changes

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| F1 | `0x70C82`,`0x70F56`,`0x71172` / immediates `0x70C84`,`0x70F58`,`0x71174` = file `0x30C84`,`0x30F58`,`0x31174`; `CMP R1,R0` at `0x70C88`/`0x70F5C`/`0x71178`; `BLS` at `0x70C8A`/`0x70F5E`/`0x7117A` → pass `0x70CB4`/`0x70F88`/`0x711A4`; error `0x70C8C`/`0x70F60`/`0x7117C` | raise the ceiling (`0x00300000`→`0x004C0000`/`0x00600000`/`0x00480000`) | `V*` (compare immediate changes branch outcome) | clear; no new code but named exception | `[code]`+`[emulator]` §3/§4 exact pass/fail PCs; `[doc claim]` user-approved exception for these three (`BRICK-SAFETY.md` lines 222–224, `SAFETY-HEADROOM-AUDIT.md` A4 #34) |
| F2 | `0x70ACA` / `0x30ACA` (`0x00300000`), `0x70ACE SUB R11,R0`, `0x70B24 LD @(R14,-0xC),R1`, `0x70B26 CMP R1,R0`, `0x70B28 BLS`, error `0x70B2A`, pass `0x70B52`; `R11` from `0x70A36`/`0x70A8A` | raise the fourth check's capacity | `V*` | clear | `[emulator]` §3/§4 thresholds `0x2FFFF8`, `0x5FFFF8`, `0x4BFFF8`, `0x47FFF8` with synthetic `R11=8`; real `R11` on camera `[unknown]` (§6 U-9) |
| F3 | capacities `0x709E8`,`0x70C28`,`0x70DF8`,`0x710A2` / `0x309E8`,`0x30C28`,`0x30DF8`,`0x310A2` | raise load capacities to match bigger buffers | `V` | clear | `[emulator]` via id94/95/PLAY64C; `[code]` `0x70C2E` writes `0x300000` to `[desc+8]` |
| F4 | `BLS` opcodes `0x70C8A`,`0x70F5E`,`0x7117A`,`0x70B28` | make the pass unconditional / invert | `P` | clear; playback-only reach `[unknown]` | `[code]` opcodes read (`EE14` at each site); `[unknown]` effect |
| F5 | error path `0x70C8C`..`0x70CB2` (log `0xD2790`, exit-4 store `0x70C9A`–`0x70CA2` to `0x9D29096C`, `INT #0x40` with flag `0x200`), logger `0x197C28` (empty stub), `0x6F5F0` getter | suppress the error/exit-4 path | `P` (new code) | clear; playback-only reach `[unknown]` | `[code]` addresses; `[unknown]` downstream consequences |
| F6 | `0x72402 C140` (`LDI:8 #0x14,R0` retry limit, byte `0x72403`/file `0x32403`), `0x7240A`–`0x72410`, `0x7241C`/`0x72432` (exit 3), `0x71E98 C640` (`#0x64` = 100 decode-count limit, byte file `0x31E99`) | tolerate lost frames / raise counters | `V*` (compare immediates) | clear | `[code]` sites; `[emulator]` `PatchCompareProof` decode-loop run has `0x7241C=0` visits; `[unknown]` effect on camera exit 3 |

### G. Decoder / codec-program / codec address space

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| G1 | `0x89E26` constant `0x00C00000` (bytes `0x89E28`/`0x49E28`) and inverse `0x89C78` (bytes `0x89C7A`/`0x49C7A`) | lower/raise the codec-relative address origin so the four buffers map into a smaller codec address range | `V` | clear; no new code | `[emulator]` CODECBASE_LOWER §4: `codec_addr` for the four buffers `0x800100`,`0xB00100`,`0xE00100`,`0x1100100` vs stock `0xC00100`,`0xF00100`,`0x1200100`,`0x1500100`; `[unknown]` hardware interpretation (§6 U-10) |
| G2 | codec program `0xB1400`–`0xCD224` | patch/replace the codec's own program | `P` (new code) | clear; new code would have to run only during playback | `[guess]` "looks encrypted" (`PLAYBACK-CODEC-MAP.md` §7, deep dive §7); `[unknown]` content/feasibility (§6 U-11) |
| G3 | submit path `0x7185A` (record), `0x6A74E`→`0x89DBE` (0x40-byte request record, `+0x14` codec-rel addr), `0x892CE` (33-entry command ring `[0x9D313620]`), `0x69E50` (event table `0xD1D64`, 9 cases), `0x89660` (doorbell `0xA680`@`0x50010008`), `0x8A8F6` mailbox `0x50018000+R5*2` | change what/where/how frames are submitted (incl. splitting a GOP into smaller submits) | `P` (new code) | clear; must be playback-gated; reachability `[unknown]` | `[code]` chain §1; `[emulator]` §4 submit harness reproduces `+0x14` exactly; `[unknown]` codec protocol |
| G4 | result path `0x89E54` (index≥9, valid bit), `0x8942E` (21-entry result ring `[0x9D313628]`), `0x71A18` decode_cc, `0x71C90` decode_disp (cadence table `0xD2CCC`), `0x725EA`, `0x6A8DE`/`0x6A9F0` error handlers (status `0x50010034`/`0x50010038`, flag `0x1000` never waited on), `0x69290`/`0x692D8`/`0x69320` task bootstraps | change result matching, cadence, error handling or task selection | `P` | clear; playback-only reach `[unknown]` | `[emulator]` §4/PatchCompareProof: `0x71A18` loop identical (453 iterations, identical visits) in STOCK/ID94/ID95/ID95+CTRL; computed calls are NOT proof of absence; `[unknown]` hardware codec |
| G5 | codec config fields `0x89F9E` → `+0x1804`..`+0x183C`, `+0x1B88`..`+0x1B8C`; `0x8A054 STH +0x1804`, `0x8A064 STH +0x1806` | change a decoder speed/buffer config field | `V` / `P` | clear | `[unknown]` no decoder-throughput field identified (§6 U-12) |
| G6 | `0x72598 LDI:32 #0x02000000,R5` (event flag), status `[0x9D28FC28]+0x1C80`..`+0x1C8A` | whether any `0x2000000` codec address ceiling exists | — | — | `[code]` `0x2000000` is an **event flag**, not a proven address limit; hardware ceiling `[unknown]` (§6 U-13) |

### H. Bitrate / level changes and fallbacks

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| H1 | 72 `LDI:32` immediates `0x6398C`–`0x63CD6` / `0x2398C`–`0x23CD9` (id 24) | lower target from `0x03D09000` (64,000,000) to ~38–42 Mbps so GOPs fit stock 3 MB | `V` | clear; no new code | `[code]` census; `[camera]` 64 Mbps GOPs 4.18–4.51 MB; `[inference]` scaling to a ~42 Mbps ceiling (`KNOWLEDGE-MAP.md` §9), labelled, **not an answer**; `[unknown]` camera result of a lowered-bitrate clip (§6 U-14) |
| H2 | `0x6A16E` `/1000` (`0x6A1BC`,`0x6A1CC` `LDI:20 #0x003E8,R5`; helper `0x26BB6A`), `0x6A28C`→`0x89F9E`, `0x8A064 STH +0x1806` | change the divisor/field width so a higher bps target fits the 16-bit kbps field | `V` / `P` | clear | `[code]` 16-bit `STH`; `[camera]` `MAIN24_80` (patch 99) recorded 14.3–14.5 Mbps, "do not use it"; `[code]` 80,000 mod 65,536 = 14,464; cause of low bitrate `[unknown]` (`BITRATE-80-CHECK.md` §1.4, 26-bit hypothesis neither proven nor disproven) |
| H3 | `0x63D1A` / `0x23D1A` (patch 96, already in base) | 15-frame GOP for 720p60 | `V` | clear | `[camera]` `GOP720` 64 Mbps 720p60 plays with sound; **not** a 1080p24 fix |
| H4 | `avcC` writer `0x81346`, MP4 box writer `0x75618`–`0x83976`, SPS level byte | change H.264 level 4.1 → 4.0 in recorded files | `V`/container | clear | `[code]` `BITRATE-80-CHECK.md`: "no `0x29` (level 4.1) literal or bitrate-derived level write was found"; level-byte origin and whether playback checks level `[unknown]` (§6 U-15) |
| H5 | patch 99 (same 72 sites as id 24, → `0x04C4B400`) | raise bitrate above 64 Mbps | `V` | clear | `[camera]` failed (14 Mbps); `[code]` 16-bit field; `[doc claim]` "do not use it" |
| H6 | none (external playback) | play the clip on a computer | — | — | `[doc claim]` `KNOWLEDGE-MAP.md` §14 lists it; **not** in-camera playback, so not a fix for this goal |

### I. File / container changes

| ID | Addresses (`mem` / `file`) | Change | Class | Forbidden / new code | Status |
|---|---|---|---|---|---|
| I1 | MP4 writer `0x75618`–`0x83976` (`ftyp` `0x76114`, `moov` `0x761BE`, `mdat` `0x76286`, `avcC` `0x81346`; `stts`/`stsz`/`stco` box immediates); reader `0x7A662`/`0x67B58` | remux/rebuild a clip so each `stsz` GOP is < `0x2FFFF8` and the reported group length is 12/15/24/30 | container/file (no firmware byte) | clear; no firmware change | `[code]` writer; `[unknown]` whether the camera accepts edited files (§6 U-16); requires off-card file work + camera test, not done here |
| I2 | `0x678AE`/`0x6795E` → `0x7B45A` → `0x7DC9E`/`0x7DCC6`, `0x9D325CB0`, `0x7E13A`, `0x77066`; store `0x6799C` | change which file table becomes `[file_info+0xD8]` | `P` | clear; playback-only reach `[unknown]` | `[doc claim]` `KNOWLEDGE-MAP.md` §9b calls it "the file's own sample tables ... [inference for the exact table]"; exact table `[unknown]` (§6 U-5) |
| I3 | `0xD2C4C` (4-byte NAL prefix, copied at `0x71864`–`0x7187E`), `0x71338` (`decode_read: sps/pps attach error`), `0x7195C` (`ERROR## decode_ent: nal size`) | change NAL framing / skip the sps-pps check | `V` (prefix) / `P` (checks) | clear | `[code]` addresses; `[unknown]` relevance to 64 Mbps GOPs |
| I4 | `0x67736`–`0x67860`, `0x6FDA6`,`0x6FDA8`,`0x6FDC4`, `[R9+0xF0]`→`[R8+0x38]` | make audio chunk expectations match the file's chunks | `V` | clear | `[code]`; `[camera]` `GOP720` 15-frame chunks played **with sound** (silent-audio prediction was wrong); 6-frame sound `[unknown]` |
| I5 | reader functions `0x70986`,`0x70A36`,`0x70BD8`,`0x70CFE`,`0x70FDA` (each calls `0x71550`), `0x67B58`/`0x67BFA`/`0x67D12` loaders | change how many file bytes are collected per GOP (e.g. split a GOP into two loads) | `P` (new code) | clear; playback-only reach `[unknown]` | `[code]` sites; `[unknown]` feasibility |

---

## 3. ids 94 / 95: why did they break playback?

**Answer: `[unknown]` by disassembly or emulator.** What *is* provable is the
exact set of differences; no FR-code or emulator result establishes the
hardware/codec cause of the `[camera]` exit-code-3 / alternating-frame-loss
failure. The §7 H1–H5 list in `PLAYBACK-DEEP-DIVE.md` is `[inference]` and is
**not** promoted here.

### 3.1 Fresh reproduction of `PatchCompareProof` (stock control first) `[emulator]`

`tools/fr-harness/PatchCompareProof.java` compiled to the approved temp folder
and run on the decoded stock image with the patch DB; 4 builds
(STOCK / ID94 / ID95 / ID95+CTRL), 12 / 14 / 105 patch sites applied **in
memory** and verified `orig`→`patch`:

| | STOCK | id 94 | id 95 | id 95 + ctrl 8/24/40 |
|---|---|---|---|---|
| region 1 used `[0x9D31EED4]` | `01C3C800` = 28.236 MB | `0283C800` = 40.236 MB | `0233C800` = 35.236 MB | `0233C800` |
| region 2 used | `03ABB000` = 58.730 MB | same | same | same |
| `0x6E902`/`0x6E922`/`0x6E93C` ≤ limits | true | true | true | true |
| `0x6E96A` calls / stored=aligned / overlaps / out-of-64MB | 37 / 0 bad / 0 / 0 | same | same | same |
| slot addresses outside both regions | 0 | 0 | 0 | 0 |
| `S+0x14` (buffer 0) | `8453C800` | unchanged | unchanged | unchanged |
| `S+0x18`/`0x1C`/`0x20`/`0x24`/`0x28`/`0x2C`/`0x104` | `8483C800`/`84B3C800`/`84E3C800`/`8513C800`/`8523C800`/`85C3C800`/`85A3C800` | `84B3C800`/`8513C800`/`8573C800`/`85D3C800`/`85E3C800`/`8683C800`/`8663C800` | `849FC800`/`84EBC800`/`8537C800`/`8583C800`/`8593C800`/`8633C800`/`8613C800` | = id 95 |
| 4-buffer span vs `2×[0x888C0]` (arithmetic, unit `[unknown]`) | `00C00000` / `00C00000`, diff +0 | `01800000` / `00C00000`, diff +12,582,912 | `01300000` / `01300000`, diff +0 | = id 95 |
| 4th-check threshold (`0x70B2A`) | `002FFFF8` (3,145,720) | `005FFFF8` (6,291,448) | `004BFFF8` (4,980,728) | = id 95 |
| `0x50014158`/`0x5001415C` (playback) | `0453C800` / `00600000` | `0453C800` / `00600000` | `0453C800` / `00980000` | = id 95 |
| `0x50014958`/`0x5001495C` (recording) | `0453C800` / `00600000` | `0453C800` / `00600000` | `0453C800` / `00980000` | = id 95 |
| 4,514,107 B GOP (3 compares / 4th) | F / F | T / T | T / T | T / T |
| `0x71A18` decode loop | 453 iterations, `0x7241C=0` | identical | identical | identical |

`[emulator]` `0x71A18` visit counts identical in all four:
`0x71A40=453 0x71AC4=227 0x71AD6=454 0x71ADA=95 0x71AF2=264
0x71AF6=131 0x71B06=192 0x71C2C=227 0x6A81C=227 0x893E2=227
0x89E54=216 0x71C0A=0 0x7241C=0 0x71C6E=0 0x71B4C=760 0x71BFC=380`;
`[RUN] LIMIT 60000 steps pc=0x071B2E`; `[RING] readIdx=6 writeIdx=12`;
`[NOP_INT] 2251`. `[code]` none of the 12 shared sites nor id 95's two window
sites is executed by that loop under this model; **computed calls are not proof
of absence**.

### 3.2 New submit-path evidence (codec-relative addresses) `[emulator]`

My `RouteInventoryProof` runs the real `0x89DBE` submit-record builder with a
frame at `slot + 0x100` in each GOP buffer and reads back request field `+0x14`
(`codec_addr`):

| build | buffer 0 | buffer 1 | buffer 2 | buffer 3 |
|---|---|---|---|---|
| STOCK | `00C00100` | `00F00100` | `01200100` | `01500100` |
| ID94 | `00C00100` | `01200100` | `01800100` | `01E00100` |
| ID95 / PLAY64B | `00C00100` | `010C0100` | `01580100` | `01A40100` |
| PLAY64C | `00C00100` | `01080100` | `01500100` | `01980100` |
| ID94_PLUS_WINDOW | `00C00100` | `01200100` | `01800100` | `01E00100` |
| RELOC_BUFFER0 | `00C00100` | `00F00100` | `01200100` | `01500100` (physical addresses all moved 2 MB earlier) |
| CODECBASE_LOWER | `00800100` | `00B00100` | `00E00100` | `01100100` |

### 3.3 H1–H5: what this evidence supports or contradicts (numbers)

- **H1 (id 94's window too small) `[inference]`.** Supported *as a numeric
  pattern* only: id 94 maps 24 MB of buffers into an unchanged `0x600000`
  playback-size register (`2×` arithmetic = 12 MB), and `[camera]` USBPLAY's
  losses were "only in buffers 2 and 3", whose `[emulator]` codec addresses are
  `0x1800100` and `0x1E00100` (12 MB and 18 MB past the `0xC00000` origin).
  **Contradicted as a general explanation**: id 95's window (`0x980000`,
  2× = 19 MB) exactly covers its 19 MB span, yet `[camera]` USBPLAY2 lost
  frames in **buffer 1** (`0x10C0100`, only 4.75 MB past the origin), and
  `[camera]` stock-rate 1.25 MB-GOP clips failed too. `0x2000000` is an event
  flag at `0x72598`, not a proven ceiling `[code]`.
- **H2 (id 95's recording-window mistake) `[inference]`.** Neither supported
  nor contradicted: `[emulator]` PLAY64B (id95 minus `0x888E2`) writes
  `0x5001495C=00600000` and `0x5001415C=00980000` (id 95 writes `0x980000` to
  both), with identical layout/ceilings; **no camera test of PLAY64B exists**.
  `[doc claim]` `KNOWLEDGE-MAP.md` §14 "Review of FIX-64MBPS-PLAYBACK.md" says
  Candidate A is "unlikely to help ... `USBPLAY2` lost pictures inside the range
  the playback window covered" — a note, not a measurement.
- **H3 (shifted region-1 areas) `[inference]`.** CPU-side contradiction:
  `[emulator]` no overlaps, no out-of-64 MB addresses, region check true in
  all builds; DIFFERENT slot addresses are listed in §3.1. My RELOC_BUFFER0 run
  shows relocation changes physical addresses and `0x50014158` (`0x0453C800`→
  `0x0433C800`) but **not** codec-relative submit addresses. Whether a hardware
  block uses fixed addresses for the shifted areas is `[unknown]`.
- **H4 (size-register field width) `[inference]`.** Not testable here:
  `DebuggableMemory` stores the exact 32-bit immediate in `0x5001415C` (e.g.
  `0x980000`, `0x900000`, `0xC00000`) with no hardware truncation model.
  `[camera]` id 95 losing pictures from buffer 1 (4.75 MB offset) is the
  numeric shape H4 was built to explain; hardware field width `[unknown]`.
- **H5 (level 4.1 / decoder speed) `[unknown]`.** `[camera]` `GOP720`
  (64.7 Mbps 720p60) plays with sound, so 64 Mbps bitrate alone is not a
  decoder blocker at 720p60; `[camera]` stock-rate clips failing on USBPLAY2
  cannot be explained by bitrate/level. Whether playback checks level 4.1 is
  `[unknown]`.

**Why remains `[unknown]`**: the codec is hardware, its program
`0xB1400`–`0xCD224` is `[guess]` encrypted, the unit/field width of
`0x5001415C` is unknown, and the emulator has no kernel/DMA/codec hardware.
Settling traces: (1) SoC/codec manual or equivalent documenting
`0x5001415C`/`0x5001495C` fields and any `0x2000000` ceiling; (2) camera test
with runtime register reads of `0x5001415C`, `0x5001495C`, `[0x9D325EF0]`,
`0x50010034`/`0x50010038` and codec status `[0x9D28FC28]+0x1C80` during
playback (USB read only with the user's agreement; not performed); (3) camera
tests that isolate one byte set at a time (`PLAY64B`, `ID94_PLUS_WINDOW`,
`PLAY64C`, id 94 with a normal-rate clip per `PARKED-OPTIONS.md` correction).
`[emulator]` results are never `[camera]` results.

---

## 4. Emulator work: stock control first

All artifacts: `%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent1\`
(`src\`, `classes\`, `logs\`). No firmware file was written; "variants" are bytes
changed inside a fresh `DebuggableMemory` **after**
`mem.loadFile(new File(img), 0x40000, false)`.

**Harnesses / logs** `[code]`:
- `PlayProof` (stock control): `logs\PlayProof-stock.log`.
- `PatchCompareProof` (STOCK/ID94/ID95/ID95+CTRL): `logs\PatchCompareProof-stock-id94-id95.log`.
- `Group6MinProof`, `Group6Proof`: `logs\Group6MinProof-stock.log`, `logs\Group6Proof-stock.log`.
- New `src\RouteInventoryProof.java` (+ `make_sites.py` → `sites.tsv`,
  `compact.py`, `summarize.py`, `forbidden_check.py`, `base_orig_check.py`,
  `ranges.py`): `logs\RouteInventoryProof.log`, `logs\compact.txt`.
  Variants: STOCK, ID94, ID95, PLAY64B, PLAY64C, ID94_PLUS_WINDOW,
  LIMITS_ONLY, SHORTGOP_ACCEPT, CODECBASE_LOWER, RELOC_BUFFER0 (10 fresh
  emulator instances). Classpath = temp classes +
  `batch_build/classes` + `NikonEmulator.jar` + `lib\*`.

**Seeds / stubs** `[code]`+`[emulator]`: `DebuggableMemory(false)`,
`setLogMemoryMessages(false)`, `FrCPUState(STOP)`, `Platform(new MasterClock())`,
`FrEmulator`, `FrInterruptController`, `BreakPointCondition`,
`emu.onClockTick()` loops; `SP0=0x9D390000`, `STOP=0x9D380020`, `RP=STOP`;
mapped ranges `{0x9D1E0000,0x9D240000,0x9D260000,0x9D280000,0x9D290000,
0x9D2F0000,0x9D310000,0x9D320000,0x9D380000(0x20000),0x9D970000(0x80000),
0x68000000,0x00D40000(0x40000),0x50000000,0x50010000}`; `0xD40000`..`0xD7FFFF`
filled `0xFFFFFFFF`; modelled region bases `R1=0x84000000`→`[0x9D31EEDC]`,
`R2=0x88000000`→`[0x9D31EED8]` (camera bases `[camera]` `0x80000000` and
`0xC089B800`; all sizes/deltas/offsets/pass-fail are base-independent).
Synthetic objects: `OBJ=0x9D381000` (`[OBJ+8]` = collected stream size),
`FRAME=0x9D382800` (`[R14+0x24]` = playback/recording selector),
`FRAME4=0x9D382C00` (`[R14−0x00C]` = 4th threshold), `DESC=0x9D290998`
(4 descriptors cleared), `INFO=0x9D381800` (`[INFO+0xD8]` = group length),
`OUT=0x9D382000`, `SUB=0x9D383000` (submit record, `+0x10` = physical frame
address), `REQ=0x9D384000` (`[0x9D313648]`), `[0x9D325EF0]=[S+0x14]`;
`0x9D291B70`/`0x9D291B78`/`0x9D2902BC` zeroed, `[SP0-0x40..SP0+0x40]`
zeroed. `PatchCompareProof`'s decode loop additionally NOPs all 2,251
`INT #0x40` (`0x1F40`→`0x9FA0`), stubs `0x24D452`, `0x6AB34`, `0x24D63C`,
sets `[0x9D313628]=0x9D313800`, `[0x9D31364C]=0x9D313900`, and models a codec
that delivers every frame at `0x71A40` (byte valid bit at `+4`, PTS at `+0xC`).

**Stop reasons / PC traces** `[emulator]`:
- Layout `0x6E464`: `STOP pc=0x9D380020` in all 10 variants.
- `PlayProof` stock: layout slots `R1+0x53C800/83C800/B3C800/E3C800`, area
  `0x104` at `R1+0x1A3C800`, region 1 used `1C3C800` (28.2 MB of 64), region
  2 used 58.7 MB, `0x71550 returns the four group buffers: true`; 3 compares
  accept 1,519,088 and `0x300000`; reject 4,514,107, 4,980,736, 4,980,737,
  6,291,456.
- 4th-check prologue `0x70A30`→`0x70AD6` (stop `0x70AD6`), `R11=8` seed:
  thresholds in §3.1 / §4 variants.
- Three compares: pass PCs `0x70CB4`, `0x70F88`, `0x711A4`; fail PCs
  `0x70C8C`, `0x70F60`, `0x7117C`; 4th pass `0x70B52`, fail `0x70B2A`
  (`[PC]` lines printed per size per variant, e.g. STOCK 4,514,107:
  `c1=0x70C8C c2=0x70F60 c3=0x7117C c4=0x70B2A`; ID94:
  `c1=0x70CB4 ... c4=0x70B52`).
- Window `0x888A0`: stop `0x888EE` for both `sel=0` (`0x888AC` playback) and
  `sel=1` (`0x888CE` recording), with the register values in §3.1 and §4.
- Submit `0x89DBE`: stop `0x89E52`, `R4=00000000` (success) for idx 0..3 in
  all variants; `+0x14` values in §3.2.
- Validator `0x6FC62`: breakpoints `0x6FC80`/`0x6FC9A`, 200-tick limit. Stock
  and every variant except SHORTGOP_ACCEPT / Group6 variants:
  `6 REJECT(0x6FC80)`, `8 REJECT`, `12/15/24/30 VALID(0x6FC9A)`, `31 REJECT`.
  SHORTGOP_ACCEPT: `6 VALID(0x6FC9A)`, `8 REJECT`, `12/15/24 VALID`,
  `30 REJECT(0x6FC80)`, `31 REJECT`. `Group6MinProof`: "BASE -6 ONLY" gives
  `6 VALID`, `12/15/30 REJECT`; "BASE -6 + entries 6,9" gives `6,12,15,24
  VALID`, `30 REJECT`. `Group6Proof` (base −6 + range 0x19 + entries): len 30
  **NO STOP** in 200 ticks (jump target from the in-use `0xD2CAC` table,
  `0x071064` per `PLAYBACK-1080-GROUP6.md` §3.2 `[emulator]`). 200-tick
  NO STOP means only that neither breakpoint was reached in that window.

**Variant table (all `[emulator]`; sizes T/F = 3 compares / 4th)**:

| variant | sites | region1 used | span | 4th threshold | 4,514,107 B | `0x5001415C` | `0x5001495C` | `span − 2×size` |
|---|---|---|---|---|---|---|---|---|
| STOCK | 0 | 28.236 MB | `00C00000` | `002FFFF8` | F/F/F/F | `00600000` | `00600000` | +0 |
| ID94 | 12 | 40.236 MB | `01800000` | `005FFFF8` | T/T/T/T | `00600000` | `00600000` | +12,582,912 |
| ID95 | 14 | 35.236 MB | `01300000` | `004BFFF8` | T/T/T/T | `00980000` | `00980000` | +0 |
| PLAY64B | 13 | 35.236 MB | `01300000` | `004BFFF8` | T/T/T/T | `00980000` | `00600000` | +0 |
| PLAY64C | 13 | 34.236 MB | `01200000` | `0047FFF8` | T/T/T/T | `00900000` | `00600000` | +0 |
| ID94_PLUS_WINDOW | 13 | 40.236 MB | `01800000` | `005FFFF8` | T/T/T/T | `00C00000` | `00600000` | +0 |
| LIMITS_ONLY | 3 | 28.236 MB | `00C00000` | `002FFFF8` | T/T/T/**F** | `00600000` | `00600000` | +0 |
| SHORTGOP_ACCEPT | 3 | 28.236 MB | `00C00000` | `002FFFF8` | F/F/F/F | `00600000` | `00600000` | +0 |
| CODECBASE_LOWER | 2 | 28.236 MB | `00C00000` | `002FFFF8` | F/F/F/F | `00600000` | `00600000` | +0 |
| RELOC_BUFFER0 | 1 | 26.236 MB | `00C00000` | `002FFFF8` | F/F/F/F | `00600000` | `00600000` | +0 |

Other exact numbers: PLAY64C's 4th threshold `0x47FFF8` = 4,718,584 B;
ID94's `0x5FFFF8` = 6,291,448 B; ID95/PLAY64B's `0x4BFFF8` = 4,980,728 B;
`[camera]` largest measured 64 Mbps GOP 4,514,107 B and refused GOP
3,953,857 B; `GOP720` largest group 2,095,842 B passes on STOCK
(`[emulator]` 2,095,842 = T/T/T/T). All 10 variants: `[LAYOUT] 4-buffer
span` and buffer-size deltas match the applied immediates; region 2 used
58.730 MB; `0x6E902`-type checks computed true; no exception or unexpected PC
in any run.

**Limits of these emulator runs**: no kernel/RTOS, no DMA, no external
interrupts (only `FrInterruptController` with `INT #0x40` NOPped in the decode
loop), no real flash/SD, no real I/O-port hardware (register addresses are
plain memory words, so no field-width/unit behaviour), no codec hardware, no
camera. Modelled region bases differ from the camera bases. The harnesses start
at chosen PCs with synthetic state, not from reset; computed calls are NOT proof
of absence; no full call-graph / power-on reachability proof. Loop tick/step
budgets: 3,000,000 (layout), 100,000 (window/prologue), 100 (each size check),
1,000 (submit), 200 (validator), 60,000 (decode loop). Nothing here is a
camera result.

---

## 5. Forbidden-region check `[code]`

Forbidden regions (mem / file): hook `0xD5C00`–`0xD5C2B` / `0x95C00`–`0x95C2B`
(44 bytes of patch 100); vector word `0xDFFFC`–`0xDFFFF` / `0x9FFFC`–
`0x9FFFF`; boot `0x40000`–`0x40DFD` / `0x00000`–`0x00DFD`;
`0xE0000` and up / file `0xA0000` and up (resident loader and beyond).
The decoded image ends at mem `0xCBFFFE` (file `0xC7FFFD`); mem `0xE0000`–
`0xFFFFF` is all `FF` in the decoded stock image `[code]`.

`[code]` I checked **119 route-related byte ranges** (ids 94, 95, 96, 24, 100
plus all §2 custom sites) with `forbidden_check.py` and merged them into 103
disjoint ranges = 539 distinct byte addresses (`ranges.py`). **Full list of the
non-id24/id100 ranges** (mem / file, `mem = file + 0x40000`):

```
0x63D16-0x63D17 / 0x23D16-0x23D17      (A1, parent candidate)
0x63D1A-0x63D1B / 0x23D1A-0x23D1B      (A2, patch 96 already in base)
0x6E4A6-0x6E4A9 / 0x2E4A6-0x2E4A9      (D1)
0x6E4C4-0x6E4C7 / 0x2E4C4-0x2E4C7      (C1/C2)
0x6E4D4-0x6E4D7 / 0x2E4D4-0x2E4D7
0x6E4E2-0x6E4E5 / 0x2E4E2-0x2E4E5
0x6E4F0-0x6E4F3 / 0x2E4F0-0x2E4F3
0x6E864-0x6E867 / 0x2E864-0x2E867      (C5)
0x6FC6A-0x6FC6D / 0x2FC6A-0x2FC6D      (B1/B2, parent candidate)
0x6FC78-0x6FC79 / 0x2FC78-0x2FC79      (B4)
0x709E8-0x709EB / 0x309E8-0x309EB      (F3)
0x70ACA-0x70ACD / 0x30ACA-0x30ACD      (F2)
0x70C28-0x70C2B / 0x30C28-0x30C2B      (F3)
0x70C84-0x70C87 / 0x30C84-0x30C87      (F1)
0x70DF8-0x70DFB / 0x30DF8-0x30DFB      (F3)
0x70F58-0x70F5B / 0x30F58-0x30F5B      (F1)
0x710A2-0x710A5 / 0x310A2-0x310A5      (F3)
0x71174-0x71177 / 0x31174-0x31177      (F1)
0x72403         / 0x32403               (F6)
0x730EE-0x730F1 / 0x330EE-0x330F1      (C5)
0x7314E-0x73151 / 0x3314E-0x33151      (C5)
0x73216-0x73219 / 0x33216-0x33219      (C5)
0x888C0-0x888C3 / 0x488C0-0x488C3      (E1, C2/C3)
0x888E2-0x888E5 / 0x488E2-0x488E5      (E2, id 95)
0x89C7A-0x89C7D / 0x49C7A-0x49C7D      (G1)
0x89E28-0x89E2B / 0x49E28-0x49E2B      (G1)
0xD2C78-0xD2C7B / 0x92C78-0x92C7B      (B3)
0xD2C84-0xD2C87 / 0x92C84-0x92C87      (B3)
0xD7300-0xD7363 / 0x97300-0x97363      (B4 relocated table, 100 B)
```
plus id 24's 72 × 4-byte immediates at file `0x2398C`–`0x23CD9` (mem
`0x6398C`–`0x63CD9`), and the two **already-installed** patch-100 ranges
file `0x95C00`–`0x95C2B` (mem `0xD5C00`–`0xD5C2B`) and file
`0x9FFFC`–`0x9FFFF` (mem `0xDFFFC`–`0xDFFFF`).

`[code]` **Result: 0 overlaps with any forbidden region for every route change.**
The only two "HIT" rows in `forbidden_check.py` are id 100 itself (the hook and
vector bytes), i.e. the *forbidden* baseline, which no route changes. The
highest route byte is mem `0xD7363` / file `0x97363`: **after** the hook
(`0x95C2B`) and **before** the vector word (`0x9FFFC`), and below
`0xE0000`/`0xA0000`. Highest mem of any
route site `0xD7363` < `0xE0000`; lowest `0x6398C` (id 24) >
`0x40DFD`. `[code]` In the BASE image, the hook bytes are
`9f8250000219c79116219f80500001190600c8018210cf811621e2049f810004000097019f81000e02a09701`
(44 B) and `[0x9FFFC]=000d5c00`; in decoded stock `[0x9FFFC]=00040000`, hook
region all `FF`, file `0x97300`–`0x97363` all `FF` in both. All id94/id95 DB
`orig` bytes match the BASE bytes, so the routes are applicable on the base
build without touching hook/vector/boot/`0xE0000`-up. `[emulator]` every
`[CHANGE]` line of `RouteInventoryProof.log` prints
`forbidden_regions=HOOK=clear VECTOR_WORD=clear BOOT=clear E0000_AND_UP=clear`.

---

## 6. Explicit `[unknown]` list by address + settling trace

- **U-1 `0x63D02`/`0x63D16` case 0 mode mapping** `[unknown]`. Trace mode index
  `[R8+0x14]` at callers `0x63FDE`, `0x641AA`, `0x64A64`, `0x6CB84` (jump
  table `0xCFC84`); camera clip with a 6-frame GOP (not done).
- **U-2 `[0x9D28A53C]` writer** `[unknown]`; trace `0x64A70`, `0x64A8A`,
  `0x6999E`, compare `0x65812`, `0x65686`.
- **U-3 audio for 6-frame GOP** `[unknown]`; trace `0x67736`–`0x67860`,
  `0x6FDA6`/`0x6FDC4`, camera test.
- **U-4 encoder GOP/I-frame config field** `[unknown]`; trace `0x89F9E`
  config `+0x1804`..`+0x183C`, `0x6A16E`, `0x63940`, encoder manual.
- **U-5 exact file table behind `[file_info+0xD8]`** `[unknown]`; trace
  `0x6799C`, `0x6795E`→`0x7B45A`→`0x7DC9E`/`0x7DCC6`, `0x9D325CB0`;
  `ffprobe`/`stsz` of a clip plus a runtime USB read of playback context.
- **U-6 roles of `0x67AB8`, `0x67AC6`, `0x6E862`, `0x730EC`, `0x7314C`,
  `0x73214`** `[unknown]`; xref census + emulator runs with these sites
  changed (`0x6EA40` getter for `0x9D290398`).
- **U-7 >4 GOP buffers in hardware** `[unknown]`; SoC/codec manual or camera
  test; CPU-side bounds at `0x709AC`,`0x709B2`,`0x70A50`,`0x70A56`,`0x71816`,
  `0x71880`.
- **U-8 unit / field width / consumers of `0x5001415C`, `0x5001495C` and
  `0x50014958`** `[unknown]`; SoC/codec manual, or runtime USB readback after
  `0x888A0` executes; camera test of isolated window-only builds.
- **U-9 real `R11` in the 4th check `0x70B2A`** `[unknown]`; USB read of
  `0x9D291B70`, `0x9D291B78`, `0x70A8A` during playback; harness used `R11=8`.
- **U-10 hardware meaning of the `0xC00000` constant at `0x89E26`/`0x89C78`**
  `[unknown]`; SoC/codec manual or camera test of CODECBASE_LOWER-like build.
- **U-11 codec program `0xB1400`–`0xCD224` content and any address ceiling**
  `[unknown]`; codec manual / decrypt / camera runtime trace.
- **U-12 decoder-throughput or level config field** `[unknown]`; censused FR
  code has none proven (`PLAYBACK-DEEP-DIVE.md` §8 item 5); manual or
  measurement.
- **U-13 `0x2000000` hardware codec address ceiling** `[unknown]`;
  `0x72598` uses it as an event flag `[code]`, manual/camera test.
- **U-14 result of a lowered-bitrate 1080p24 clip in camera** `[unknown]`;
  build (not done here), record, measure `stsz` GOPs, camera playback.
- **U-15 H.264 level byte origin and playback check** `[unknown]`; inspect SPS
  of a recorded clip and `avcC` writer `0x81346`; `BITRATE-80-CHECK.md` found
  no `0x29` literal `[code]`; camera test of a level-4.0 file.
- **U-16 whether the camera accepts remuxed/edited MOV files** `[unknown]`;
  off-card remux and camera playback test (SD/camera work not permitted here).
- **U-17 cause of the first lost frame and the "every second frame" shape**
  `[unknown]`; `[camera]` §12; needs a two-task emulator model (`0x71A18` +
  `0x71C90`), `0x8942E`'s caller `0x6A880`, and a camera ring/status read.
- **U-18 `[0x9D290398]` separate 3 MB buffer (used `0x730EC`, `0x7314C`,
  `0x73214`, getter `0x6EA40`)** `[unknown]`; consumer census + emulator.
- **U-19 real `[0x9D325EF0]` / `[R14+0x024]` at boot** `[unknown]`;
  runtime USB read; `[code]`+`[camera]` docs derive `0x8053C800` from
  `0x69FA0`→`0x6E994`→`[0x9D29029C]` and `0x87E1E`.
- **U-20 whether any of §2's `P` routes executes only during playback**
  `[unknown]`; `[code]` `0x6E464` is called from `0x6F788` (inside `0x6F780`,
  called at `0x6F4FE` after `INT #0x40`), `0x888A0` from `0x887EE`,
  `0x89DBE` from `0x6A75A`, `0x71C90` from `0x69340`; no static ref to
  `0x6F4D0` exists, so **computed calls are NOT proof of absence**. Settling
  trace: static/emulator reachability from the reset path through pointer
  tables (sibling study `5-startup-reachability.md`) plus a runtime trace.
- **U-21 which of the three/four size checks governs normal play on camera**
  `[unknown]`; `[doc claim]` `KNOWLEDGE-MAP.md` §9c says `0x70F56`/`0x71172`
  are trick-play only; settle with a camera/USB trace of `0x9D29096C` writers.

---

## 7. Tagged summary (≤300 words)

`[code]` This is a route inventory, not a recommendation. 119 route-related
byte ranges (539 distinct bytes; 103 merged ranges) were checked: none overlaps
hook `0xD5C00`–`0xD5C2B`, vector `0xDFFFC`, boot `0x40000`–`0x40DFD`, or
`0xE0000`-up; highest route byte mem `0xD7363` / file `0x97363`. They cover
recording-side GOP shrink (`0x63D16`..), playback acceptance (`0x6FC6A`,
`0x6FC6C`, `0x6FC74`, `0xD2C60`, relocated `0xD7300`), buffer enlargement
(ids 94/95 and 6 uncovered `0x300000` immediates), relocation (`0x6E4A6`,
`0x87E1E`, `0x6E532`), windows (`0x888C0`, `0x888E2`, accessors `0x8AB38`/
`0x8AE32`), limit compares (`0x70C82`/`0x70F56`/`0x71172`, `0x70B2A`,
`0x72402`), decoder/codec address space (`0x89E28`, `0x89C7A`, `0x89DBE`,
`0xB1400`–`0xCD224`), bitrate/level (72 sites of id 24, `0x8A064`) and
container (`0x75618`–`0x83976`, `0x7B45A`).

`[emulator]` Stock control first: `PlayProof`, `PatchCompareProof` (4 builds),
`Group6MinProof`, `Group6Proof`, and 10 in-memory variants. id 94: 40.236 MB,
24 MB span, 12 MB window, threshold `0x5FFFF8`; id 95: 35.236 MB, 19 MB span,
`0x980000` in both windows, threshold `0x4BFFF8`. 4,514,107 B goes refused→
accepted; `0x71A18` loop identical (453 iterations). Submit `+0x14` codec
addresses measured for every variant. SHORTGOP_ACCEPT validates 6 but rejects
30.

`[camera]` id 94: exit 3, losses in buffers 2/3; id 95: exit 3, stock-rate
clips fail too; id 94 normal-rate failure unproven `[doc claim]`; 64 Mbps
720p60 plays with sound. `[unknown]`
Why they broke: H1–H5 stay `[inference]`; my numbers fit H1's id-94 pattern
but contradict it for id 95; H2–H4 untestable without hardware; H5 limited by
`[camera]` 720p60. Settle with SoC/codec manual, camera tests with runtime
register reads, and isolated builds. `[emulator]` is never `[camera]`.

# Bigger saved video file — compliance, risks and camera test plan

Scope: O7 in `docs/WIDER-STUDY.md`, with **more saved samples**, not merely a wider squeezed view. This is a read-only byte audit and a proposed test plan. No firmware was built, no SD card written, no camera flashed, no USB used, and no existing file modified. The audit script is only in `%LOCALAPPDATA%\Temp\opencode\bigger-file\5\audit.py`.

**Evidence discipline.** `[code]` means exact tool source, disassembly, patch-DB data or image bytes; `[emulator]` quotes an existing synthetic harness result; `[camera]` quotes an existing camera observation; `[doc claim]` quotes a project note; `[inference]` is never an answer by itself; `[unknown]` is paired with a settling trace. **Standard-spec arithmetic** below is arithmetic from H.264 limits, not player or camera evidence. `[test plan]` marks a proposed procedure, not an observation. No planned test is claimed to pass.

`[code]` Conventions: decoded block1 file offset = `mem − 0x40000`; big-endian fields; stock = `b830104a.bin`, 13,107,198 B, MD5 `55b8abee663ea747d254bff270ee95b1`; PLAY6B = `PLAY6B-main-program.bin`, 13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`. Every known candidate byte below was read in both images and is **stock == PLAY6B** unless explicitly assigned to id 66/98. `[code]` The 102 existing patch sets contain **0 bytes** of the 50-byte Step-2 audit superset, so the new saved-file changes need new patch ids.

`[code]` Base id set **P** (`PLAY6B`) is `8,24,40,53,54,56,57,58,59,60,61,68,70,90,93,96,100,101,102`. Patch 100 must remain selected; 101/102 must not be renumbered or regressed.

## (a) Candidate site table

### A.1 Exact dimension choices

| Choice | Picture object (source) | Resize output / visible file target | Encoder coded size | Nominal saved pixels | Geometry meaning |
|---|---|---|---|---|---|
| **Step 1A** | PLAY6B `1984×1116` `[code]` | `1984×1080` | `1984×1088` | 2,142,720 (+3.333% versus 1920×1080; arithmetic) | Nominal 1:1 horizontal geometry; the existing vertical `1116→1080` scaling and the resize stage remain. |
| **Step 1B** | PLAY6B `1984×1116` `[code]` | `1984×1116` | `1984×1120` | 2,214,144 (+6.778%; arithmetic) | Nominal 1:1 in both axes, but the resize stage is still executed. |
| **Step 2** | squeeze base `2240×1116` from id 66 `[code]` | `2240×1116` | `2240×1120` | 2,499,840 (+20.556%; arithmetic) | Nominal 1:1 only **after** the separate squeeze base has established the 2240-wide picture object. |

`[emulator]` Existing `WideProof` with only `0x35C700 = 07C0` prints output `1984×1080`, horizontal ratio `255/264`, vertical `264/264`, and job read `1976×1113`. Thus the output-table lever reaches the resize job in that synthetic run. It does **not** show resize bypass, encoder acceptance, a valid MOV, or camera behaviour.

`[code]` Aspect arithmetic for off-card checks: Step 1A preserves the source's 16:9 display shape with SAR `30:31` (or a square-pixel resize to `1984×1116`); Step 1B and Step 2 are nominally SAR `1:1`. The existing 2240→1920 squeeze uses SAR `35:31`, equivalently about `2168×1080` square-pixel display. Actual MOV SAR/DAR fields are `[unknown]` until the writer is traced and the file measured.

### A.2 Known byte sites

**All Step-1 mask entries below mean “leave stock”; widening starts only in Step 2.** “Field bytes” later in the compliance count means every byte written by the listed new patch, including a byte rewritten with the same value; “actual bytes” means bytes whose value differs from stock.

| Site / role | Memory address of immediate or changed byte | Block1 file offset | Stock → Step 1 candidate | Stock → Step 2 candidate | Class | Tags / limits |
|---|---|---|---|---|---|---|
| Resize output width | `0x35C700` | `0x31C700-0x31C701` | `0780` → `07C0` (1984) | `0780` → `08C0` (2240) | A | `[code]` one static table ref at `0x2413F0`; hardware acceptance `[unknown]` |
| Resize output height | `0x35C702` | `0x31C702-0x31C703` | `0438` → `0438` for 1A; `045C` (1116) for 1B | `0438` → `045C` | A | `[code]` visible-height/coded-height contract `[unknown]` |
| Encoder width; instruction at `0xAD332` | immediate `0xAD334-0xAD335` | `0x6D334-0x6D335` | `0780` → `07C0` | `0780` → `08C0` | B | `[code]` `LDI:20`; dispatch/opcode unchanged |
| Encoder coded height; instruction at `0xAD338` | immediate `0xAD33A-0xAD33B` | `0x6D33A-0x6D33B` | `0440` for 1A; `0460` (1120) for 1B | `0440` → `0460` | B | `[code]` `LDI:20`; 1116 visible requires 1120 coded plus cropping, exact crop writer `[unknown]` |
| Primary pitch R4, six 1920 sites | `0x8833E`, `0x88440`, `0x88598`, `0x88938`, `0x88A0E`, `0x88B66` | `0x4833E`, `0x48440`, `0x48598`, `0x48938`, `0x48A0E`, `0x48B66` (two bytes each) | each `0780` → `07C0` | each `0780` → `08C0` | B | `[code]` instructions at `…−2` are `9B04 0780 LDI:20 #0x780,R4`; static callers of setter `0x8A974` |
| Primary pitch R4, six 1280 sites — **unchanged** | `0x88370`, `0x88490`, `0x885E8`, `0x8896A`, `0x88A5E`, `0x88BB6` | `0x48370`, `0x48490`, `0x485E8`, `0x4896A`, `0x48A5E`, `0x48BB6` | `0500` unchanged | `0500` unchanged | B | `[code]` census completeness; do not widen 720p as a side effect |
| Primary pitch R4, seven 640 sites — **unchanged** | `0x883A0`, `0x883C8`, `0x884DC`, `0x88634`, `0x88996`, `0x88AAA`, `0x88BFC` | `0x483A0`, `0x483C8`, `0x484DC`, `0x48634`, `0x48996`, `0x48AAA`, `0x48BFC` | `0280` unchanged | `0280` unchanged | B | `[code]` census completeness |
| Mirror pitch R4, six 1920 sites — **conditional second bank** | `0x88462`, `0x88576`, `0x88698`, `0x88A30`, `0x88B44`, `0x88C4A` | `0x48462`, `0x48576`, `0x48698`, `0x48A30`, `0x48B44`, `0x48C4A` (two bytes each) | each `0780` → `07C0` if the recorded path is traced to `0x8AC6E` | each `0780` → `08C0` under the same condition | B | `[code]` 19 independent `0x8AC6E` callers exist; necessity `[unknown]`, do not assume the primary patch covers them |
| Mirror R4 other modes — **unchanged** | 1280: `0x884B2`,`0x885C6`,`0x886CA`,`0x88A80`,`0x88B94`,`0x88C76`; 640: `0x884FE`,`0x88612`,`0x886FA`,`0x88722`,`0x88ACC`,`0x88BDA`,`0x88C9C` | respectively `0x484B2`,`0x485C6`,`0x486CA`,`0x48A80`,`0x48B94`,`0x48C76`; and `0x484FE`,`0x48612`,`0x486FA`,`0x48722`,`0x48ACC`,`0x48BDA`,`0x48C9C` | `0500` / `0280` unchanged | unchanged | B | `[code]` second 19-caller census: six 1920, six 1280, seven 640 |
| Primary `0x5001410C` clear/argument/getter masks | changed bytes `0x8A980`, `0x8A986`, `0x8A99A` | `0x4A980`, `0x4A986`, `0x4A99A` | `F8,07,07` unchanged | `F8→F0`, `07→0F`, `07→0F` | B | `[code]` full fields: `0x8A97E-81 FFFFF800→FFFFF000`, `0x8A986-87 07FF→0FFF`, `0x8A99A-9B 07FF→0FFF` |
| Sibling `0x5001411C`, setter/getter `0x8A9DC/0x8A9F8` | `0x8A9E8`, `0x8A9EE`, `0x8AA02` | `0x4A9E8`, `0x4A9EE`, `0x4AA02` | `F8,07,07` unchanged | `F0,0F,0F` | B | `[code]` exact changed bytes; conditional sibling, role `[unknown]` |
| Sibling `0x50014128`, `0x8AA30/0x8AA4C` | `0x8AA3C`, `0x8AA42`, `0x8AA56` | `0x4AA3C`, `0x4AA42`, `0x4AA56` | unchanged | `F8,07,07 → F0,0F,0F` | B | `[code]`; conditional sibling |
| Mirror `0x5001490C`, `0x8AC6E/0x8AC8A` | `0x8AC7A`, `0x8AC80`, `0x8AC94` | `0x4AC7A`, `0x4AC80`, `0x4AC94` | unchanged in minimal 1A/1B; widen if mirror bank is traced | `F8,07,07 → F0,0F,0F` | B | `[code]`; this is the mirror paired with the second R4 census |
| Sibling `0x5001491C`, `0x8ACD6/0x8ACF2` | `0x8ACE2`, `0x8ACE8`, `0x8ACFC` | `0x4ACE2`, `0x4ACE8`, `0x4ACFC` | unchanged | `F8,07,07 → F0,0F,0F` | B | `[code]`; conditional sibling |
| Sibling `0x50014928`, `0x8AD2A/0x8AD46` | `0x8AD36`, `0x8AD3C`, `0x8AD50` | `0x4AD36`, `0x4AD3C`, `0x4AD50` | unchanged | `F8,07,07 → F0,0F,0F` | B | `[code]`; conditional sibling |
| Runtime width/16 at `0xC7460` | derived by `0xAD4E2 LDUH`, `0xAD4E6 ASR #4`, `0xAD4E8 STB` | **`0xC7460` maps to file `0x87460`; `0xAD4E8` maps to `0x6D4E8`** | runtime `0x78` → `0x7C`; no direct patch | runtime `0x78` → `0x8C`; no direct patch | derived | `[code]` `0xAD4E8` bytes are `12 80` (opcode), not an immediate. ROM file `0x87460` contains `45`, not the runtime width byte. The supplied `file 0x8C7460` is inconsistent with `mem=file+0x40000` and is not used. |
| Layout classes `0xAD536-0xAD576` | comparisons at `0xAD53A/48/56`, `0xAD56E`; branches through `0xAD578` | `0x6D536-0x6D578` | unchanged | unchanged | existing flow | `[code]` width blocks `0x78/0x7C/0x8C` all exceed `0x60` and `0x40`, so classes remain 4/2. `(blocks+3)>>2` becomes 30/31/35 automatically. No threshold or branch edit is justified; hardware meaning `[unknown]` |
| Picture-object slot | immediate `0x13A3BA-0x13A3BD` | `0xFA3BA-0xFA3BD` | `003F0000` unchanged | `003F0000` unchanged for 2240 | B | `[emulator]` 2240×1116 source ends at 3,763,200 of 4,128,768 B; `[unknown]` camera consequence. Wider-than-2240 needs a new audit |
| MOV `tkhd`/`avc1`/`stsd` width, height, SAR, crop and SPS level | **`[unknown]`** | **`[unknown]`** | required for a complete file, no bytes claimed | required, no bytes claimed | `[unknown]` | `[code]` selected dimension immediates in disassembly `0x75618-0x83976`: 0 hits; ASCII leads include `avcC` file `0x41348` (mem `0x81348`) and 38 `avc1` strings. Strings are not dimension sites |
| Encoder frame/stream pool and thumbnail pool | **`[unknown]`** | **`[unknown]`** | no bytes claimed | no bytes claimed | `[unknown]` | `[doc claim]` nine 1920×1088×1.5 slots is not an exact allocator map; playback GOP buffers are separately known at `0x6E4C2/0x6E4D2/0x6E4E0/0x6E4EE` |
| Literal resize-stage bypass | **`[unknown]`**, trace `0x2413A8`, `0x1A27F8`, `0x1A2258` and callers | **`[unknown]`** | not included | not included | program flow if implemented | `[code]` none of the value edits skips the resize job. A strict “no resize engine invocation” requirement is therefore not yet buildable from this inventory |

`[code]` Pitch wrap fact: `1984 = 0x7C0` fits the stock `0x7FF` argument mask. `2240 = 0x8C0`; with the stock mask its low field becomes `0x0C0 = 192`, so Step 2 must not change R4 to 2240 without first resolving the mask bank(s). `[emulator]` the existing 12-bit in-RAM variant passes `0x8C0`; that is not hardware proof. `[doc claim]` `PARKED-OPTIONS.md` closed “saved file 2048 wide or more” when the 11-bit mask was treated as the stopping point; the later code/emulator result reopens only the software-mask question, not hardware or camera acceptance.

### A.3 Resident dispatch is off-limits — verified discrepancy

`[code]` Main-image file `0xA0000-0xBFFFF` (mem `0xE0000-0x100000`) is entirely `FF` in both stock and PLAY6B. `0xAD318` loads `0xF56EC` and `0xAD322` performs `JMP @R12`; neither may be changed. The supplied `local/decoded/resident.bin` is 131,072 B, MD5 `90cb9d799dea84670fadee1299a4812a`; its offset `0x156EC` (`0xF56EC-0xE0000`) through `0x1571F` is **52 × `FF`**, not a table of main-case addresses. Only case instructions in main mem `0xAD324-0xAD3FE` are candidates; the table contents at runtime and mode mapping are `[unknown]`. Settle by a stock-firmware, ask-first read of `0xF56EC` (52 B) under the USB rules plus a writer census for that address; do not patch the main-image hole or resident file.

## (b) Byte compliance and exact overlap sets

### B.1 Counted candidate sets

These counts cover only the **new saved-file delta**, not P, id 66/98 (or a base-aware R98), or the build-generated CRC. Unknown MOV/pool/bypass sites cannot be counted and are not claimed complete.

| Variant | Included known sites | Field bytes | Actual value-differing bytes |
|---|---|---:|---:|
| **S1A-core** | output width + encoder width + six primary R4 fields | **16** | **8** |
| **S1A-dual** | S1A-core + six mirror R4 fields | **28** | **14** |
| **S1B-dual** | S1A-dual + output height 1116 + coded height 1120 | **32** | **16** |
| **S2-core** | both R4 banks, output/encoder width+height, primary+mirror mask pairs | **38** | **36** |
| **S2-superset** | S2-core + the other four sibling mask pairs (18 mask bytes total) | **50** | **48** |

### B.2 Exact intersections

`[code]` The audit formed byte sets and intersected them in block1-file coordinates. **Every cell below is 0 overlapping field bytes and 0 actual-differing bytes; there are no colliding offsets or ranges.** “Step-1 max” = S1B-dual (32 field bytes); “Step-2 max” = S2-superset (50). Fewer-site variants are subsets, so their intersections are also zero.

| Reserved/protected/installed region (file offsets are block1-relative) | Region size | Step-1 max | Step-2 max |
|---|---:|---:|---:|
| `preflash.py` startup `(0x40000,0x40E00)` = file `0x0-0xDFF` | 3,584 B | 0 | 0 |
| `preflash.py` below hook `(0xD4A38,0xD5C00)` = `0x94A38-0x95BFF` | 4,552 B | 0 | 0 |
| `preflash.py` above hook/vector `(0xD5C2C,0xDFFFC)` = `0x95C2C-0x9FFFB` | 41,936 B | 0 | 0 |
| Hook `0xD5C00-0xD5C2B` = `0x95C00-0x95C2B` | 44 B | 0 | 0 |
| Vector `0xDFFFC-0xDFFFF` = `0x9FFFC-0x9FFFF` | 4 B | 0 | 0 |
| Boot `0x40000-0x40DFF` (same bytes as startup row) | 3,584 B | 0 | 0 |
| Resident mem `0xE0000-0x100000` = file `0xA0000-0xBFFFF` | 131,072 B | 0 | 0 |
| Patch 100 sites (44 B hook + 4 B vector) | 48 B | 0 | 0 |
| Patch 101 sites, including table `0x517300-0x517363` | 105 B | 0 | 0 |
| Patch 102 site `0x23D17` | 1 B | 0 | 0 |
| Id 24, 64 Mbps | 288 B | 0 | 0 |
| Id 96 | 2 B | 0 | 0 |
| Id 66 squeeze picture sites | 36 B | 0 | 0 |
| Id 98 squeeze start sites | 4 B | 0 | 0 |
| Id 90 PLAY6B start sites | 4 B | 0 | 0 |
| Id 68 | 24 B | 0 | 0 |
| Id 70 | 2 B | 0 | 0 |
| Id 93 | 4 B | 0 | 0 |
| Main CRC field `0xC7FFFE-0xC7FFFF` | 2 B | 0 | 0 |
| Container trailer `0xD40072-0xD40081` (`42 4D` + 14 zero bytes) | 16 B | 0 | 0 |

`[code]` If the **separate squeeze base itself** is counted, id 66 intentionally covers its own 36 field bytes (18 actual stock differences), and id 98 (or a base-aware R98) covers the same four physical bytes as id 90 at file `0x31ECF2-0x31ECF3` and `0x31ED5E-0x31ED5F`. Those are base-composition facts, not collisions with the 50-byte saved-file delta. `[code]` The CRC is recomputed by the tool, never hand-patched as a candidate site. The trailer lies outside block1; candidate maximum known file offset is only `0x31C703`.

### B.3 Tool behaviour and the replacement-id issue

| Build / action | Structural tool result — not a safety or camera verdict |
|---|---|
| P + any known Step-1/Step-2 delta, with new unblocked ids, patch 100 retained, valid CRCs, stock header/block0/protected areas | `[code]` Satisfies every enumerated `preflash.py` predicate; no such build was made or run here. `patch-firmware.js` has no site collision to reject. **Structural only.** |
| Naive squeeze selection `P + 66 + 98` (therefore both 90 and 98) | `[code]` `patch-firmware.js` applies in DB order (currently ascending ids); id 98 overwrites id 90, then the patcher's own “patched bytes present” loop rejects id 90 at `0x31ECF2`/`0x31ED5E` and says output NOT written. `verify-image.py` likewise reports patched bytes missing. `preflash.py` does not diagnose id ordering and cannot be run on the refused, unwritten output. |
| Correct squeeze base **Q** = `P − 90 + 66 + 98`, using existing id 98 **instead of** 90 | `[code]` Avoids the two-writer failure; existing id 98's stock orig `000A` matches the official image. With patch 100 and valid CRC it satisfies the structural predicates; camera behaviour remains `[unknown]`. A base-aware replacement R98 is an alternative only for a PLAY6B-relative delta. |
| Historical `WIDE24` without 100 | `[code]` Read-only checks recorded in `docs/wider-study/4-compliance-risks-tests.md` refuse it for exactly “recovery hook missing or changed” and “start address does not point at the hook.” Do not card-copy it. |
| Any write to resident file `0xA0000-0xBFFFF` | `[code]` `patch-firmware.js` has an explicit resident guard and refuses without `--no-hook`; `preflash.py` does **not** compare that resident hole, so preflash alone is insufficient. No planned candidate writes there. Never use `--no-hook`. |

`[code]` **Orig-byte rule:** the current `patch-firmware.js` accepts only the official stock container and verifies every `orig` against stock **before** applying anything. Therefore the simplest stock-based squeeze build omits id 90 and selects existing id 98 (orig `000A`, patch `06EE`); no replacement id is needed on that path. If a build definition retains a conflicting older id, remove that older id rather than selecting both. A separately named R98 is needed only for a PLAY6B-relative/base-aware delta, where orig must be recomputed as `07DE`, or if another tool requires a distinct replacement patch. The same distinction applies to future replacements of id 68/70 bytes. New ids must remain in ascending DB order because the tool filters in DB order; later writes win, but its final verification intentionally rejects earlier overwritten selections.

`[code]` `verify-image.py` checks only builds listed in its `builds` dictionary. Claude Code must add each eventual build and obtain size `13,893,762`, both valid block CRCs, zero unexpected diffs, every selected patch present, and inverse round-trip MD5 `4aa15d2a092a0ae8a84672394a553fc2`. `preflash.py` checks size, stock prefix through `0xC0072`, block1 CRC, exact hook, vector and three protected ranges; it does not check the 16-byte trailer, opcode/register/branch classes, H.264 level, or camera safety.

## (c) Named program-flow changes versus value-only edits

### C.1 Already installed in PLAY6B — retained, not renumbered

Names and risks follow `docs/PLAYBACK-FIX-DESIGN.md` §5 and `docs/wider-study/4-compliance-risks-tests.md` §2.1.

| Name | Exact site | Effect and named risk | Forbidden status |
|---|---|---|---|
| **Recovery hook exception (100)** | mem `0xD5C00-0xD5C2B` / file `0x95C00-0x95C2B`; vector `0xDFFFC` | `[code]` 44 bytes of new power-on code plus vector. This is the **single named new-code-at-power-on exception**. A fault in the hook/vector/loader is outside the proven main-program rescue. | Region is never edited by this plan; patch 100 is retained byte-for-byte. |
| **P1 playback index (101)** | mem `0x6FC6A`, file `0x2FC6B`, `A540→A5A0` | `[code]` Changes computed jump index (`length−12`→`length−6`). Wrong index can jump to data/unrelated code. | Outside forbidden ranges; unchanged here. |
| **P2 playback range (101)** | mem `0x6FC6C`, file `0x2FC6D`, `C13C→C19C` | `[code]` Changes compare/branch outcome from 19 to 25 indices; wrong range can select an in-use neighbouring table. | Outside forbidden ranges; unchanged. |
| **P3 playback jump base (101)** | mem `0x6FC74`, file `0x2FC77-0x2FC79`, `000D2C60→00557300` | `[code]` Changes base of `0x6FC7E JMP @R12`; blank/wrong table can jump to `0xFFFFFFFF` or arbitrary code. | Outside forbidden ranges; unchanged. |
| **P4 playback branch targets (101)** | mem `0x557300-0x557363`, file `0x517300-0x517363` | `[code]` 100 data bytes / 25 computed-jump targets. Wrong words redirect playback flow; computed/runtime references remain `[unknown]`. | Outside forbidden ranges; unchanged and disjoint from every candidate. |
| **P5 recorder GOP value (102)** | mem `0x63D16`, file `0x23D17`, `C0C4→C064` | `[code]` Class-B value 12→6, not itself branch flow; runtime reads and encoder behaviour outside the proven camera clip set remain `[unknown]`. | Unchanged. |
| **CRC build step** | file `0xC7FFFE-0xC7FFFF` | `[code]` Recomputed by the patcher; not a new code path. | Tool-generated only. |

`[camera]` Quoted existing context: PLAY6B's hook plus full loader restore is camera-proven; `DSC_1605` is 62.4 Mbps, six-frame groups, largest 2,465,832 B, PCM audio and plays with sound; 720p plays; an older 12-frame clip does not. `[doc claim]` New code must not run at menu/card handling/updater; any future recording/playback path must be entered only by its user action. No such new code is included here.

### C.2 New work classification

- **Value-only N1 — resize dimensions:** `0x35C700-0x35C703`, Class A. `[code]` No opcode or branch changes. Risk: output/job/encoder/container mismatch and resize-hardware rejection.
- **Value-only N2 — encoder dimensions:** immediates `0xAD334-0xAD335`, `0xAD33A-0xAD33B`, Class B. `[code]` They sit in a case body but do not alter `0xAD318`/`0xAD322`, the computed table, opcode, register or branch bytes. Risk: encoder/level/buffer rejection.
- **Value-only N3 — pitch arguments:** the selected `LDI:20` R4 immediates, Class B. Risk: wrong pitch, chroma/luma row disagreement, other modes if their mode mapping is wrong.
- **Value-only N4 — mask widening:** the listed one-byte immediate changes, Class B. `[code]` No branch is edited. Risk: clearing a previously preserved register bit 11 and exceeding the real hardware field; sibling necessity is `[unknown]`.
- **Unchanged flow:** `0xAD536-0xAD578` comparisons/branches, `0xAD4E8` opcode, the dispatch at `0xAD318-0xAD322`, playback limits, GOP length, id 24 and all source/squeeze ids remain unchanged by the saved-file delta.

**PF-RESIZE-BYPASS — not included, exact instruction `[unknown]`.** A literal bypass requires a separately named branch/call change found by tracing `0x2413A8` and its caller through `0x1A2258`, plus proof that the encoder accepts the source buffer format directly. Risk: skipping required chroma/pitch conversion, recording freeze or corrupted frames. The trace region `0x2413A8-0x24153C` is outside the enumerated forbidden ranges `[code]`, but no exact edit is approved until found and re-audited. Settle with a stock-control emulator trace of both the normal and bypassed job, then a one-variable camera test.

**PF-DECODER/WIDER-PLAYBACK — not included, exact site `[unknown]`.** Camera refusal of a valid wider file is a stop result, not permission to alter an arbitrary decoder branch. Any later decoder-path change must be named, playback-only, outside all forbidden regions, and tested against old clips. Settle the site by tracing playback SPS/level parsing and decoder requests.

**PF-POOL/CONTAINER — not included, exact sites `[unknown]`.** Buffer relocation, allocator changes or container writer flow are separate program-flow work if values cannot describe the larger frame. Risk includes card-writer corruption, memory overlap and truncated files. No site is proposed without an allocator/writer trace and another compliance intersection.

## (d) Risk register

| ID | Address / tag | Proven fact | `[unknown]` and exact settling trace |
|---|---|---|---|
| **R1 resize is not bypassed** | `0x35C700`, `0x2413A8`, `0x1A27F8`, `0x1A2258` `[code]`+`[emulator]` | Output 1984 changes the synthetic job, but the resize job still runs and reads source pixels. | Hardware acceptance of 1984/2240 and any true bypass. Trace output registers and caller with stock control; if strict bypass is required, identify PF-RESIZE-BYPASS before another build. |
| **R2 encoder input assumptions** | `0xAD334`, `0xAD33A`, `0xC745C`, `0xC7460`, `0xAD4E8` `[code]` | Width/16 and height/16 derive automatically; class results stay 4/2 for the three widths. Another main case at `0xAD340` also contains 1920 but is not assigned to a mode here. | Actual 1080p24 case, hardware width limit, other encoder copies. Reconstruct `0xAD2C8` computed callers and mode indices; inspect SPS and frames after an isolated width test before editing sibling cases. |
| **R3 resident dispatch** | `0xAD318/0xAD322`, table `0xF56EC` `[code]` | Main and supplied resident dump have `FF` at the table window; table cannot be patched and supplies no verified mode map. | Runtime table and why it is blank in the dump. Stock-only ask-first 52-B read at `0xF56EC`, static writer census, kernel-capable emulator. |
| **R4 pitch banks** | `0x8A974`, `0x8AC6E`, four other pairs; R4 sites `[code]`+`[emulator]` | 1984 fits 11 bits; 2240 wraps to 192 without widening. There are 19 primary **and 19 independent mirror** callers. | Hardware field width/unit and which siblings bind recording. Consumer census of all six register pairs; SoC manual; stock runtime register reads under the USB gate; then isolated mask tests. |
| **R5 MOV/SPS contract** | writer `0x75618-0x83976`, `encode_ent` around `0x655xx`, atom leads `0x81348` `[code]` | Static selected-immediate scan did not locate width/height sites; no MOV byte is claimed. | `tkhd`/`avc1` dimensions, SAR, SPS level and cropping. Trace atom xrefs/writers, compare a stock MOV byte-for-byte with its `ffprobe` values, then inspect candidate files. |
| **R6 H.264 level and playback** | encoder case, playback decoder `[standard-spec arithmetic]`+`[camera]` | PLAY6B plays its quoted 1920-wide six-frame clip; no wider-file camera result exists. | Wider SPS/level acceptance and throughput. First validate PC decode/profile/level/cropping, then camera playback; refusal isolates playback only after PC validity is established. |
| **R7 frame/stream pool memory** | exact recording pool `[unknown]`; playback `0x6E4C2…`, checks `0x70C82/0x70F56/0x71172` `[code]` | Playback has four `0x300000` GOP buffers and a 3,145,728-B check ceiling. `[doc claim]` nine 1920×1088×1.5 frame slots is not a proven allocator map. | Recording frame-pool bases/capacities and thumbnail storage. Trace allocator/layout writers and consumers; measure actual GOPs with packet sizes; stop after any freeze/truncation. |
| **R8 visible 1116 versus coded 1120** | `0x35C702`, `0xAD33A`, SPS/MOV crop `[unknown]` | 1116 is not a 16-row multiple; the proposed coded height is 1120. | Whether resize, encoder, SPS cropping and MOV agree on four discarded rows. Parse SPS crop and `tkhd`/`avc1`, inspect bottom rows and camera playback before calling Step 1B/Step 2 complete. |
| **R9 squeeze-base interaction** | id 66 picture tables, id 98/90 `0x31ECF2/0x31ED5E`, ids 68/70/93 `[code]` | Id 66 makes the picture object 2240×1116; id 98 moves start to 1774. PLAY6B's id 90 is 2014 and id 93 was derived for that centred 1984 design. | Squeeze camera picture, exposure/AF and centring; naive 90+98 selection is invalid. Establish Q separately with chart/window-pan/AE/AF tests before any Step-2 delta. `[camera]` 2432 Wide A was damaged; it does not prove 2240 either way. |
| **R10 false “real pixels”** | whole chain `[unknown]` | A changed header or output table alone does not prove new detail. | Whether columns are captured, duplicated, padded, scaled or blank. Fixed-tripod fine chart and edge markers; compare first/middle/last frames to PLAY6B and the source photo; count distinct edge transitions. |
| **R11 timing/GOP size** | id 24, id 102, recorder chunk state, playback 3-MB checks `[code]`+`[camera]` | The 64-Mbps target and six-frame recorder value are byte-unchanged; quoted PLAY6B largest GOP is 2,465,832 B. | Larger-frame GOP bytes, dropped frames, stop-after-N behaviour. Off-card packet-size/GOP census, timestamps and frame count; compare against 3,145,728 B and baseline before camera playback. |
| **R12 thumbnails/indexing** | MOV thumbnail writer and camera index `[unknown]` | No exact thumbnail buffer or dimension site has been established. | Broken thumbnails, hangs while browsing or wrong preview size. Trace thumbnail atoms/allocator; after PC validation test camera index, playback, seeking and a RAW photo separately. |
| **R13 structural false confidence / recovery** | tools and forbidden ranges `[code]`+`[camera]` | Known candidate intersections are zero and the quoted hook/full restore is camera-proven. Preflash is structural only and does not inspect the resident hole. | Boot, record and playback correctness of every new byte set. Independent allowlist diff, both verifiers, preflash, one-variable camera test and immediate BACK-OUT on failure. |

### D.1 H.264 macroblock/level arithmetic

**Standard-spec arithmetic only; player/camera acceptance is `[unknown]` for every row.**

| Coded size | MB width × MB height | MBs/frame | Minimum level by MaxFS |
|---|---:|---:|---|
| 1920×1088 | 120 × 68 | **8,160** | 4.0/4.1 MaxFS 8,192 fits |
| 1984×1088 | 124 × 68 | **8,432** | exceeds 8,192; **≥4.2** MaxFS 8,704 |
| 1984×1120 | 124 × 70 | **8,680** | **≥4.2** (8,704 fits) |
| 2240×1088 | 140 × 68 | **9,520** | exceeds 8,704; **≥5.0** MaxFS 22,080 |
| 2240×1120 | 140 × 70 | **9,800** | **≥5.0** |

`[unknown]` The stock/candidate SPS `level_idc` writer and actual camera decoder limits. Settle by baseline `ffprobe`, atom/SPS writer tracing and candidate-file inspection. A 1984 file still signalling 4.0/4.1, or a 2240 file signalling below 5.0, fails this arithmetic contract even if a tolerant PC player decodes it; that is an SPS/level-stage failure, not proof of camera rejection.

## (e) Ordered camera test plan

**Everything in this section is a proposed procedure, not a prediction.** One variable means one named functional delta; a coordinated same-dimension patch set is one delta, but source squeeze, width, height, mask bank, GOP, level and pool changes are never mixed into a new experiment. An integration build is allowed only after its constituent base has been observed and the exact combination is re-gated. Unknown MOV/pool sites mean early builds are diagnostics, not a claimed complete design.

### E.0 Gates and measurements applying to every build

1. Build only with `tools/patch-firmware.js`, without `--no-hook`; select patch 100 and retain 101/102. Use the exact new-id composition named in the step. Run `tools/verify-image.py` after listing the build, then `python tools/preflash.py <actual-update-file>`; it must print OK before any card copy. Independently diff against the stated base and allow only the named sites plus CRC. These checks are structural only.
2. Full battery for recovery, at least 95% for an update, USB unplugged, card prepared according to the project rules, MD5 re-read after copying. Ask before replacing/deleting card files. Never flash an official/older file; “stock” means the `HOOK` build. Never use an `L830????.BIN`.
3. Shoot on a fixed tripod with a fine detail chart, edge markers and a round object. Observe boot/menu, live view for at least one minute, 720p for 10 s, 1080p24 for 10 s, a RAW/NEF photo, then in-camera playback of fresh 720p/1080p and the old 12-frame control. Do not call a result “works” without camera and off-card observations.
4. Off-card for every clip, record:
   ```sh
   ffprobe -v error -select_streams v:0 -show_entries stream=codec_name,profile,level,width,height,coded_width,coded_height,bit_rate,sample_aspect_ratio,display_aspect_ratio,r_frame_rate,nb_frames -of default=noprint_wrappers=1 clip.MOV
   ffprobe -v error -select_streams v:0 -show_packets -show_entries packet=size,flags,pts_time,dts_time -of csv=p=0 clip.MOV
   ```
   Sum packet bytes between keyframes; record largest GOP, frames/GOP, frame count and gaps. Compare to 3,145,728 B and the quoted PLAY6B 2,465,832-B/six-frame control. Parse SPS cropping and MOV `tkhd`/`avc1`; inspect first/middle/last frames for blank, repeated, shifted or truncated content. Verify the Step-1A SAR `30:31` or square-pixel `1984×1116` conversion, squeeze SAR `35:31`/about 2168 width, and nominal 1:1 SAR for Step 1B/Step 2.
5. **USB is prohibited on P, Q and every planned candidate** because they contain ids ≥53. The only exceptions in the standing rule are ids 94/95, which are not these builds. Optional diagnostic reads are ask-first, only on an already owner-approved stock-firmware setup, only `tools/usb-read/UsbRead.exe` commands `FC01`/`FE34`/`FC02`; never `0xFC32`, `0x20736A` or `0x2072E0`. Do not flash official/older firmware merely to enable a read; if no compliant stock setup exists, skip USB and use static/emulator/off-card traces.

### E.1 Which stage a failure falsifies

These are decision rules, not claimed unique root causes:

| Observation | Stage implicated / next action |
|---|---|
| Live view already dark, frozen, shifted or damaged before recording | Picture/source or shared codec setup, not a MOV-only explanation. BACK-OUT; on Q first suspect the squeeze base, not Step 2. |
| Record will not start and leaves no usable file | Resize/encoder configuration acceptance. Preserve any partial file/log; do not add height, masks or buffers blindly. |
| Recording starts but MOV is truncated, lacks valid `moov`/`tkhd`/`avc1`, or header dimensions disagree | Container/writer or stream-buffer stage. If SPS and track dimensions disagree, treat it as an encoder/container contract failure. |
| PC header is correct but frames are blank, garbage, duplicated, padded or visibly short | Encoder/codec stage; if recording also stops after N frames, timing/buffer is implicated. Inspect actual pixels rather than trusting `ffprobe` dimensions. |
| Header says wider but frames still contain a 1920-wide scaled/padded image | Encoder/input stage did not follow the container; container-only success is falsified. |
| File remains 1920×1080 after an output-table-only change | The selected table entry was not sufficient or the mode uses another entry/path. Trace `[0x9D305098]`, `0x2413A8` and the active case before another build. |
| PC `ffprobe`/decode is valid but camera refuses, shows wrong size or cannot seek | Playback/decoder stage. Do not alter the recording chain; BACK-OUT or stop that variant. |
| Freeze/stop after N frames, card-light stall, missing tail | Timing/recording-buffer stage. Compare N, timestamps, GOP bytes and pool trace; do not call it an H.264-level result without evidence. |
| 1984 signals level <4.2, or 2240 signals level <5.0 | SPS/level writer stage fails standard-spec arithmetic regardless of tolerant PC playback. Trace the writer before camera playback. |
| Largest GOP exceeds 3,145,728 B | Playback buffer-limit risk is measured; check camera playback only after recording validity and stop further size increases if it fails. |

### Step 0 — PLAY6B 1:1 baseline (no new build)

- **Composition:** P only. Confirm the quoted PLAY6B baseline rather than assuming it: boot/menu, live view, 720p, 1080p24, NEF, fresh playback with sound, old 12-frame control. Record baseline profile/level/SAR/DAR/bitrate/GOPs and chart frames. If this baseline differs materially, stop; do not diagnose a bigger-file build against it.
- **BACK-OUT (use on any failure):** with approval for card-file changes, copy `PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`) as `R8300000.BIN`; full battery, USB unplugged. The loader may start by itself; groups of 3 blinks = main write, slow blink = success. Battery/card out, then battery in; delete `R8300000.BIN` after use. Never any `L830????.BIN`, never official/older firmware; “stock” = `HOOK`. Rescue covers a bad main only while the hook runs.

### Step 1A — smallest known delta: saved width 1984, height remains 1080

- **Composition:** **P + new `BF1W`**, exactly output width `0x31C700=07C0`, encoder width `0x6D334=07C0`, and six primary R4 fields at `0x4833E/0x48440/0x48598/0x48938/0x48A0E/0x48B66 = 07C0`: **16 field bytes / 8 actual**, plus CRC. No mask, mirror, height, squeeze, GOP, layout or pool change. Gates E.0 are mandatory; preflash OK is structural only.
- **Shoot/check:** full E.0 sequence and measurements. Target geometry is 1984×1080 coded 1984×1088; check level ≥4.2, SAR `30:31` or equivalent display handling, real edge detail and four/eight-row cropping consistency. If mirror-path static tracing proves `0x8AC6E` is required, a separate **Step 1A-M = last observed Step-1A build + `BF1M`** changes only the six mirror R4 fields (`0x48462/0x48576/0x48698/0x48A30/0x48B44/0x48C4A`), **12 field / 6 actual**; repeat every gate, observation and this back-out. Do not add it as a random repair.
- **Decision:** apply E.1. If live view is damaged, stop at picture/shared setup; if header fails, container/buffer; if header is right but pixels fail, encoder; if PC is valid and camera refuses, playback. If output stays 1920, BF1W is not sufficient. Do not advance to height on a failed width result.
- **BACK-OUT:** copy `PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`) as `R8300000.BIN`; full battery, USB unplugged; loader may start by itself; 3-blink groups = main write, slow blink = success. Battery/card out, battery in; delete the R file. Never `L830????.BIN`, never official/older; “stock” = `HOOK`. Keep patch 100 in every rebuild and rerun preflash before any card copy.

### Step 1B — add only full-height 1:1 geometry

- **Composition:** last camera-observed Step-1A variant **+ new `BF1H`**, exactly output height `0x31C702=045C` and coded height `0x6D33A=0460`: **4 field bytes / 2 actual**, plus CRC. Starting from S1A-core gives 20 field/10 actual total; starting from S1A-dual gives 32/16. No source, mask or playback change. Run all gates and preflash.
- **Shoot/check:** repeat E.0; require the file/SPS/MOV crop analysis to distinguish visible 1116 from coded 1120, inspect the bottom rows, level ≥4.2, SAR 1:1, real detail, GOP size and playback. A wrong/truncated header implicates container/buffer; correct header with bad frames implicates encoder; PC-valid/camera-refused implicates playback; stop-after-N implicates timing/buffer.
- **BACK-OUT:** restore `R8300000.BIN` = `PLAY6B-main-program.bin`, exactly 13,107,200 B and MD5 `89a20ba54b7c09633a3052df96dcaa0b`; full battery, USB unplugged; loader may start itself; groups of 3 blinks write main, slow blink succeeds. Battery/card out then battery in; delete the R file after use. Never an L file, never official/older (“stock” = `HOOK`); recovery is limited to a running hook. Rerun preflash before any later card copy.

### Step 2-base — establish the separate 2240 squeeze control, not a bigger file yet

- **Composition:** **Q = P − id 90 + id 66 + existing id 98**. Id 98 writes `06EE` at `0x31ECF2/0x31ED5E` and its orig `000A` matches stock; id 90 is omitted, never selected alongside 98. A PLAY6B-relative tool would instead need a replacement R98 with orig `07DE`. Id 66 supplies the 2240×1116 picture object; output remains 1920×1080. Keep 68/70/93/96/100/101/102. If Claude Code's squeeze base has not been camera-observed, its own one-variable sequence must finish first; do not combine it with Step 1 or Step 2.
- **Shoot/check:** all E.0 checks plus crop centring, exposure window-pan, AF and round-object geometry. Verify 1920×1080 output, squeeze SAR `35:31` or about 2168×1080 de-squeeze, and undamaged source detail. Live-view failure falsifies the picture/base stage; only a clean, measured Q is a permitted Step-2 base.
- **BACK-OUT:** put `PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`) on the card as `R8300000.BIN`; full battery, USB unplugged; loader may self-start; 3-blink groups = write, slow blink = success. Battery/card out, battery in, then delete the R file. Never L files or official/older updates; “stock” = `HOOK`. Restore is not guaranteed for hook/vector/loader faults. Every later build retains patch 100 and must pass preflash.

### Step 2-M — isolate mask widening before any 2240 pitch argument

- **Composition:** **Q + new `BF2K-P`**, only primary bytes `0x4A980=F0`, `0x4A986=0F`, `0x4A99A=0F` (3 actual bytes), plus CRC; R4 stays 1920 and output stays 1920×1080. If the mirror bank is independently traced as required, use a separate next build **+ `BF2K-M`** with only `0x4AC7A=F0`, `0x4AC80=0F`, `0x4AC94=0F`; never combine banks without naming the integration. The other four sibling pairs are not camera candidates until their consumers are traced; then each three-byte pair is its own build and compliance recheck. All gates/preflash apply.
- **Shoot/check:** full E.0 regression set. This probes mask-side effects only; it cannot prove acceptance of 2240 pitch. Any live-view/recording/playback regression stops the mask route. Inspect the eventual register trace only through the stock/USB rules; do not connect USB to Q.
- **BACK-OUT:** use `R8300000.BIN` = `PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`); full battery, USB unplugged; loader may start by itself; 3-blink groups = main write, slow blink = success. Battery/card out then battery in; delete R8300000.BIN. Never L830????.BIN, never official/older; “stock” = `HOOK`. Keep patch 100 and rerun preflash before every new card copy.

### Step 2-W — saved width 2240, height still 1080

- **Composition:** last camera-observed mask base **+ new `BF2W-P`**: output width `0x31C700=08C0`, encoder width `0x6D334=08C0`, six primary R4 fields = `08C0`: **16 field / 16 actual**, plus CRC. If and only if the mirror path was traced and its mask/R4 sequence is being tested, a separate **+ `BF2W-M`** changes only the six mirror R4 fields = `08C0` (**12/12**). The full dual-bank width delta is 28/28. Output target is 2240×1080, coded 2240×1088, source 2240×1116: horizontal 1:1 with vertical squeeze. Do not change height yet. Gates/preflash mandatory.
- **Shoot/check:** all E.0 checks, level ≥5.0, PC frame detail, GOP size and container/SPS agreement. A stock 11-bit pitch result of 192 would falsify any build that skipped the mask prerequisite. Wrong header → container/buffer; good header/bad pixels → encoder; PC-valid/camera-refused → playback; stop-after-N → timing/buffer. Do not add mirror or siblings as guesses after an unexplained failure.
- **BACK-OUT:** copy `PLAY6B-main-program.bin` (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`) as `R8300000.BIN`; full battery, USB unplugged; loader may self-start; groups of 3 blinks = main write, slow blink = success. Battery/card out, battery in, delete the R file. Never an L file, never official/older (“stock” = `HOOK`); only a running hook protects this restore. Patch 100 and preflash are mandatory for every rebuild.

### Step 2-H — complete the 2240×1116 nominal 1:1 file

- **Composition:** last camera-observed Step-2-W variant **+ new `BF2H`**, only output height `0x31C702=045C` and coded height `0x6D33A=0460` (**4 field / 2 actual**), plus CRC. With both R4 banks and primary+mirror masks, the complete known S2-core is 38 field/36 actual; adding all four unproven sibling pairs makes the audited superset 50/48 but is **not** an approved default build. Run every gate and preflash.
- **Shoot/check:** full E.0; require 2240×1116 visible / 2240×1120 coded agreement, level ≥5.0, nominal SAR 1:1, correct four-row crop, nonblank new columns/rows, valid GOPs/timestamps and separate PC/camera playback verdicts. Any failure uses E.1; no pool, decoder or resize-bypass edit is bundled into the response.
- **BACK-OUT:** restore with `R8300000.BIN` = `PLAY6B-main-program.bin`, 13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`; full battery, USB unplugged; loader may start by itself; 3-blink groups = main write, slow blink = success. Battery/card out then battery in; delete the R file after use. Never `L830????.BIN`, never official/older firmware; “stock” = `HOOK`. Keep patch 100 and pass preflash before every subsequent card copy.

## (f) Explicit `[unknown]` list and settling traces

| # | `[unknown]` | Exact trace that would settle it |
|---|---|---|
| U1 | Which of the six pitch register pairs and which of the two 19-caller R4 banks bind recorded luma/chroma pitch | Consumer census from every setter/getter and caller `0x88340-0x88C9E`; codec manual; stock-only compliant register reads before/during recording; then one bank per build. |
| U2 | Active 1080p24 encoder case, other 1920 case `0xAD340`, and runtime contents of `0xF56EC` | Reconstruct computed callers of `0xAD2C8`; stock-only ask-first 52-B read at `0xF56EC`; compare with resident offset `0x156EC`; instrumented emulator with stock control. |
| U3 | Exact MOV `tkhd`/`avc1`/SAR/crop and SPS `level_idc` sites | Trace xrefs to atom strings (including `avcC` file `0x41348`), `encode_ent` and writer `0x75618-0x83976`; diff a stock MOV's atoms/SPS against `ffprobe`; only then add exact bytes to the audit. |
| U4 | Whether equal input/output dimensions avoid scaling in hardware, and how to implement a literal resize bypass | Capture normal resize registers/job with stock control; compare Step-1 geometry in emulator; if bypass is mandatory, trace the exact caller branch and direct encoder buffer contract before PF-RESIZE-BYPASS. |
| U5 | Hardware codec pitch field width/unit and acceptance of 2240 | SoC/codec manual; compliant stock runtime reads; static initial-value census for bit 11; mask-only regression build followed by isolated 2240 width test and frame inspection. |
| U6 | Recording frame/stream pool locations, capacities and thumbnail pool | Trace allocator/layout consumers and the claimed nine-slot calculation; dump stock layout only under USB rules; correlate any stop-after-N with frame index, GOP bytes and pool writes. |
| U7 | Camera acceptance of 1984/2240 SPS, levels 4.2/5.0, cropping and SAR | First obtain a PC-valid file and record profile/level/SPS/MOV; then camera playback, size display, seeking, sound and old-clip controls. PC success is not camera evidence. |
| U8 | Whether saved pixels are genuinely new detail rather than scaling/repetition/padding | Fixed-tripod fine chart/edge markers, RAW reference, first/middle/last frame comparison and edge-transition census against PLAY6B and Q. |
| U9 | Squeeze-base exposure, AF, centring and picture integrity at 2240 | Establish Q independently; chart/round-object measurement, exposure window-pan and AF test. The quoted 2432 damage is not a 2240 result. |
| U10 | Visible-1116/coded-1120 crop handling in resize, SPS, MOV and camera playback | Parse crop units and `tkhd`/`avc1`, inspect the bottom four coded rows and camera display; separate header, encoder and playback outcomes. |
| U11 | Larger-frame timing, long-take stability and GOP growth | Longer controlled take only after short clips are valid; packet-size/GOP/timestamp/frame-count analysis, compare 3,145,728-B playback ceiling and baseline six-frame GOP. |
| U12 | Exact thumbnail/indexing buffers and whether wider clips break browsing | Trace MOV thumbnail atoms/allocator; test camera index, thumbnails, seeking and a separate NEF after PC validation. |
| U13 | Whether any unknown later site collides with protected/installed regions | Re-run the byte-set intersection after every newly discovered MOV/pool/flow site; a zero overlap for the current 50-byte superset is not a proof for unknown sites. |
| U14 | Whether a structurally accepted candidate boots/records safely | No static tool can settle it. Independent class/allowlist audit, both verifiers and preflash, then the one-variable camera procedure and quoted user observation; retain the BACK-OUT at every attempt. |

## (g) Tagged summary (≤300 words)

[code] Step 1A targets 1984×1080: output width `0x31C700=07C0`, encoder width `0x6D334=07C0`, and six primary R4 fields; 16 field bytes/8 changed. Step 1B adds `0x31C702=045C` and `0x6D33A=0460`. A second independent mirror bank has another six 1920 R4 sites; its necessity is [unknown]. Step 2 targets 2240×1116 after the separate 2240 squeeze base is camera-observed; its full six-mask-pair audit superset is 50 field bytes/48 changed.

[code] All known Step-1/Step-2 deltas have zero byte intersections with preflash-protected ranges, hook, vector, boot, resident area, patches 100/101/102, ids 24/96/66/98/90/68/70/93, CRC and trailer. This does not cover undiscovered MOV/pool sites. `mem 0xC7460` maps to file `0x87460`, not `0x8C7460`; width/16 is derived, not patched. Supplied resident bytes at `0xF56EC` are `FF`; the dispatch remains off-limits.

[code] The dimension, R4 and mask edits are Class A/B values; none bypasses resize. A literal resize bypass, decoder change or pool/container flow change remains [unknown] and must be separately named and audited. Naive PLAY6B+66+98 is rejected because ids 90/98 collide; use existing 98 **instead of** 90, or a correctly originated replacement R98 for a PLAY6B-relative delta. Every build retains patch 100 and requires verify-image plus preflash; structural success is not safety.

[standard-spec arithmetic] 1984×1088 needs level ≥4.2; 2240×1120 needs ≥5.0. Camera acceptance is [unknown].

[test plan] Test PLAY6B 1:1 first, then width, height, squeeze base, mask, 2240 width and height, one functional delta per build, with stage-specific falsification, off-card ffprobe/frame inspection and the full PLAY6B `R8300000.BIN` BACK-OUT repeated every step. No test is claimed to pass.

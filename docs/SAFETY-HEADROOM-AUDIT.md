# Brick-safety & headroom audit (read-only, 2026-12-26)

**Purpose.** Inventory every safety measure in this project, say what physically protects
what, classify absolute hardware/firmware protections vs **self-imposed conventions**, and
assess honestly what loosening each one could unlock (memory headroom, features) and what it
would risk. Written to inform a user who is considering loosening rules for headroom; this is
a risk assessment, not encouragement.

**Boundaries honoured.** No patch, build, flash, SD-card change, USB read, tool or DB edit,
commit or push. The only file created is this one. `evidence/` contents were not read; only
filenames/quantities quoted from existing docs are used. Nothing here proposes sending
evidence to any outside service.

**Tags** (project convention, `docs/PLAYBACK-DEEP-DIVE.md` §0, `docs/BRICK-SAFETY.md`):
`[camera]` = seen on the camera / in a camera USB snapshot; `[code]` = read in the
disassembly `d3200-b1-full.asm`, the decoded image `b830104a.bin`, the decrypted stock
container, `tools/*`, or an existing project doc (citation given); `[emulator]` = harness
result; `[inference]` = reasoning; `[guess]` = D5100-derived name; `[unknown]` = not
established. A statement about what a doc *says* is `[code]` with the citation; it is not
`[camera]` unless the doc itself reports a camera observation. `[emulator]`/`[inference]` are
never promoted to `[camera]`.

**Address conventions.** `mem = file_offset + 0x40000`; `ghidra_addr = mem + 0x4FFC0000`;
decoded-image offset = `mem − 0x40000` = patch `file_offset`; ROM data big-endian
(`docs/BRICK-SAFETY.md` §1; `docs/PLAYBACK-DEEP-DIVE.md` line 21) `[code]`. In this audit
`fo:` = patch-DB `file_offset` (the *immediate bytes*), `mem:` = memory/instruction address.
The docs mix both: e.g. `docs/BRICK-SAFETY.md` §2's "bitrate `0x2398C`, LV timeout
`0x23A352`" are `file_offset`s, while `0x70C82`, `0x6E4C2`, `0x888BE` are `mem:` instruction
addresses `[code]`. All 900 change records in `tools/d3200-0104-patches.json` have
`file_idx = 1`, i.e. only block1; the lowest `file_offset` is `0x210DA` (`mem 0x610DA`)
`[code]`.

---

## A. Full inventory of safety measures

**Kind legend:** `HW/FW` = a real property of the camera/file format/boot chain;
`STRUCT` = a structural check in the file/tooling; `CONVENTION` = a rule this project chose
and enforces on itself; `PROCESS` = a work/privacy procedure. Most of what follows is
`CONVENTION`, not a hardware protection. That distinction is the main finding of this audit.

### A1. The brick boundary and patch classes (`docs/BRICK-SAFETY.md` §0, §2)

| # | Measure | Source | Address / artifact | Stated reason | Kind |
|---|---|---|---|---|---|
| 1 | "**The one rule**": change only values the firmware *reads*, never how it *branches*, never block0 | `BRICK-SAFETY.md` §0 lines 9–22 | jump targets, instruction opcodes, register fields, interrupt vectors, any block0 byte | "A wrong runtime value gives a black frame, a refused recording, or a hung Live View — all cleared by a power cycle. … A wrong control-flow change can execute data as code or loop forever and hang the CPU." | CONVENTION (justification `[inference]`) |
| 2 | Class **A** (data-table constant u16/u32) always allowed | §2 lines 51–53 | e.g. `fo:0x2398C` bitrate, `fo:0x23A352` LV timeout | Values read by firmware, not code | CONVENTION |
| 3 | Class **B** (non-branch instruction immediate) allowed **with written proof** | §2 lines 51–54, 58–76 | e.g. geometry immediate `mem 0x6D6EC`; acceptable example `fo:0x19B1A8` `9b 00 17 80`→`9b 00 07 80` | Opcode byte + register nibble must be preserved so the *instruction* is unchanged | CONVENTION |
| 4 | Class B's 5 written proofs (before/after bytes; opcode unchanged; register nibble unchanged; only immediate bytes differ; no changed byte is a branch opcode or target) | §2 lines 58–76 | FR encodings `LDI:8`/`LDI:20`/`LDI:32`/`BRA:D`/`CALL:D` in §2 lines 78–88 | Disambiguates "value" from "instruction" | CONVENTION |
| 5 | **§2 "Compare-immediate exception" (the repeatedly cited "section 2" rule)**: if changing an immediate changes the outcome of a conditional branch (e.g. `CMP #2`→`CMP #0` before `BEQ`), it is **Class C**, forbidden even though opcode/register bytes are unchanged. **id 32 blocked under this rule** | §2 lines 65–68; reinforced §"Lessons" item 3 lines 201–204; `docs/PLAN.md` line 8; `docs/PATCHES.md` line 7 | `mem 0x208276` / `fo:0x1C8276`, `A8 24`→`A8 04`; also §"Lossless status" lines 213–220 | Defines "control flow" to include branch **selection**, not just branch bytes | CONVENTION |
| 6 | Class **C** forbidden: branch target/condition, opcode, register field, inserted code, trampolines, `BRA:D` inserts, `BEQ→BRA` flips | §2 line 55; §3 lines 92–102 | blocked ids 1, 2, 9, 10, 20 (see A6) | Control-flow changes can hang the CPU | CONVENTION |
| 7 | Class **D** absolutely forbidden: block0 / boot / vectors / header | §2 line 56; §0 line 15 | decrypted-container file `0x00–0x6F` header+table; `0x70–0xC0072` block0 | The boot block is the recovery/flash path; changing it removes the way back | CONVENTION backed by `HW/FW` recovery dependency `[inference]` |
| 8 | "The patcher refuses any build containing a blocked ID. **Do not build around this.**" | §3 line 102; §4 line 122 "Never patch around a failed gate" | `blocked: true` in DB; gates in `patch-firmware.js` | Prevents working around the convention | CONVENTION |

**Why §2 is cited so often:** it is the only rule that turns a *byte-legal* values-only edit
into a forbidden one, so it is the bottleneck for the playback limits. The user approved a
named exception to it (A5 #30) and said the rule may be applied less strictly "if needed"
(`docs/BRICK-SAFETY.md` lines 222–224; `docs/HANDOVER-TO-OPENCODE.md` line 19) `[code]`.

### A2. Address / file conventions (`docs/BRICK-SAFETY.md` §1)

| # | Measure | Source | Address / value | Why | Kind |
|---|---|---|---|---|---|
| 9 | Fixed stock file + MD5 | §1 lines 29–30; §4 gate 1 | `firmware/extracted/D3200Update/D3200_0104.bin`, MD5 `4aa15d2a092a0ae8a84672394a553fc2`, 13,893,762 B | Every patch site's `orig` bytes are only valid for this exact file | STRUCT (file identity) + CONVENTION (MD5 as the chosen identifier) |
| 10 | Header+block table `0x00–0x6F`; block0 `0x70`, len `0xC0002`, ends `0xC0072`; block1 `0xC0072`, len `0xC80000` | §1 lines 32–34 | see B1 for verified values | Needed to locate blocks; nothing else matters if mapping is wrong | HW/FW (file format) |
| 11 | `mem = block_offset + 0x40000`; patch `file_offset` is block1-relative; `0x50000000+mem` Ghidra/C naming | §1 lines 35–37 | sanity anchor `fo:0x172068` → `mem 0x1B2068` | Wrong mapping silently patches the wrong byte | STRUCT |
| 12 | XOR decoding with `tools/xor-tables.json` `Xor_Ord1/2/3` | §1 line 38 | whole container | Container obfuscation; **not** an integrity check | HW/FW (encoding), not security |
| 13 | Block CRC = CRC-16/CCITT init 0, poly `0x1021`, MSB-first, over the **decoded** block minus last 2 bytes, stored big-endian; "computing it over raw bytes is the #1 self-check mistake" | §1 lines 39–42; §7 hazard line 157 | stock block0 `CF15`, block1 `AD8B` (B1) | Camera/tool expects a valid CRC; a wrong CRC can make the file unusable | HW/FW (file format) + CONVENTION (compute on decoded image) |

### A3. Build pipeline and independent verification (`docs/BRICK-SAFETY.md` §4–5, `docs/TESTING.md` §2)

| # | Measure | Source | What it checks | Why | Kind |
|---|---|---|---|---|---|
| 14 | Patcher gate order: MD5 → blocked-ID → original-bytes → apply → recompute both CRCs → byte-diff audit | §4 lines 112–122; `tools/patch-firmware.js` lines 121–244 | 5 gates | "If any gate fails, the patcher refuses" | CONVENTION enforced in tool |
| 15 | Independent verifier on EVERY build, with its own XOR/CRC/block parse | §5 lines 126–134; `docs/TESTING.md` lines 23–26 | `tools/verify-image.py` | "Do not trust the patcher's own VERIFICATION PASSED" | CONVENTION |
| 16 | **`inverse round-trip`**: undo all patches, redo CRCs, re-encrypt, must equal stock MD5 | §5 line 132–133; `TESTING.md` check 6 lines 35, 41–42; `verify-image.py` lines 220–233 | full file | Strongest test; proves the file is stock + the declared sites only | STRUCT (byte-exact) |
| 17 | **"no opcode/register/branch byte changed anywhere"** (enforces §0) | §5 line 134; `TESTING.md` checks 9–10 lines 38–45 | Class B opcode byte + register nibble; branch opcode/target | Only an `LDI:20`/`LDI:32` immediate change is safe | CONVENTION — **not implemented in `verify-image.py`** (B3) |
| 18 | `TESTING.md` §2 checks: size == 13,893,762; boot+header bytes changed 0; block0 bytes changed 0; block0 CRC valid and == stock; block1 CRC valid; round-trip; sites applied; 0 unexpected bytes; opcode/register preserved; no branch byte | `TESTING.md` lines 28–45 | see B3 | Full checklist | mix: STRUCT (size, CRC, diff) + CONVENTION (class checks) |
| 19 | Every build must be **added to `verify-image.py`'s `builds` dict** | `HANDOVER-TO-OPENCODE.md` line 30 | `verify-image.py` lines 103–161 | Otherwise the verifier prints `MISSING (not retained) — skipped` | CONVENTION (and a real gap, B3) |
| 20 | Emulator harnesses run against the decoded **built** image and diffed against the previous good build | `HANDOVER-TO-OPENCODE.md` line 30; `docs/FIRMWARE-FULL-MAP.md` §13 line 1020 | `tools/fr-harness/*.java`, jar in `.../Java/Emulator/batch_build` | Behaviour check, not just bytes; "Empirical beats structural" §"Lessons" item 5 | CONVENTION; results `[emulator]` only |

### A4. Flash, recovery, known hazards (`docs/BRICK-SAFETY.md` §6–9, `docs/TESTING.md` §3–4, `docs/MAP.html` §9)

| # | Measure | Source | Address / artifact | Why | Kind |
|---|---|---|---|---|---|
| 21 | **Battery ≥ 95%** before a flash | §6 line 142; `TESTING.md` line 52; sign-off §9 line 184 | — | "losing power mid-flash is the only true brick vector" | CONVENTION mitigating a real `HW/FW` risk |
| 22 | **Unplug USB first** | §6 line 143; §7 line 159; `TESTING.md` line 59 | — | Update button is hidden while USB is connected | HW/FW behaviour |
| 23 | Card formatted in camera, file at root as `D3200_0104.bin`, re-read MD5 after copy, stock image stored safely | `TESTING.md` lines 52–56, 55; `BRICK-SAFETY.md` §9 line 185 | drive `D:` | Prevents flashing the wrong/corrupt file | PROCESS |
| 24 | Do not touch camera/card/power until "Update completed" | `TESTING.md` line 61 | — | Same power-loss vector as #21 | CONVENTION |
| 25 | Recovery: flash stock the same way; "stock round-trips exactly"; "no unrecoverable state from a data/immediate patch, provided block0 was never touched" — **not a built-in safety net**, see B4 correction below | §6 line 145; `TESTING.md` §4 lines 71–75 | stock / `ALLWORKING` (ids 8,24,40, MD5 `61155f74985684c2e5d5e464c507ecde`) | Establishes what "brick" means here | HW/FW capability `[camera]`-supported once (B4) |
| 26 | After a freeze: battery out, flash `ALLWORKING` | `HANDOVER-TO-OPENCODE.md` line 32; `MAP.html` line 205; `WIDER-VIDEO.md` line 286 | — | Power cycle clears a hung runtime | CONVENTION + `[camera]`-consistent |
| 27 | Low-battery hazard (found at 20%) | §7 line 153 | — | repeat of #21 | PROCESS |
| 28 | Stale build `full-with-lossless` wrote `0x9D26459B` instead of `0x9D264599`; "Do not flash" | §7 line 154 | `0x9D264599` lossless flag bit3 | Wrong byte = wrong feature, silently | PROCESS |
| 29 | Address-mapping errors; `file_offset` for `LDI:32` starts 2 bytes after opcode; conflicting IDs; CRC over raw bytes | §7 lines 155–158 | `0x172068`→`0x1B2068` anchor; id 7 first site `fo:0x2398C` | Known self-check traps | PROCESS |
| 30 | Conflict matrix: only one of ids 3–7; id 24 replaces 7 & 23; ids 11/12/17 share `fo:0x2813F4`; 13–16 share `fo:0x210DA`/`0x210E0`; 22 & 25 share `fo:0x1DB1BC`; never combine conflicting IDs | §8 lines 163–173 | DB `blocks` field (mutual-exclusion list) | Two patches at one site → last writer wins silently | CONVENTION; only ids 3–7 enforced in tool (B2) |
| 31 | Sign-off template (build MD5, ids, all A/B, 6 checks, battery, card, USB, result) before every flash | §9 lines 177–191 | — | "A build is not ready to flash until every box is ticked" | PROCESS |
| 32 | "A build is not confirmed until `TESTING.md` has camera evidence" | §9 line 191 | — | Evidence discipline | PROCESS |
| 33 | Lessons: never silently regress a camera-proven feature; don't substitute an unproven patch; Class B is not one risk level; verified hook ≠ blind branch; empirical beats structural | §"Lessons" lines 192–220 | id 9 (`0x1B2068`→`0x29DE72` trampoline), id 28 (741 values), id 32 (`0x208276`, 769 values) | Rules must be surfaced/decided, not quietly bypassed | PROCESS |
| 34 | **User-approved exception (2026-12-26)**: three limit immediates `mem 0x70C82`, `0x70F56`, `0x71172` (patch bytes `fo:0x30C84`, `0x30F58`, `0x31174`) that feed a compare and change its outcome; conditions: opcode/register unchanged, buffers enlarged in the same patch, layout/checks in `tools/fr-harness/PlayProof.java`. Permission to apply the rule less strictly "when needed", but **each further exception must be named, explained and shown to the user before it goes on the card**. "Never relaxed: block0, boot code, header, checksums, and the USB warning." | `BRICK-SAFETY.md` lines 222–224; `HANDOVER-TO-OPENCODE.md` line 19 | `docs/PATCH-COMPARE-PROOF.md` §3; DB ids 94/95 notes | "no values-only route keeps 64 Mbps at 1080p" | CONVENTION (explicit exception to #5) |

### A5. USB / settings-flash rules (`docs/HANDOVER-TO-OPENCODE.md` §3, `docs/KNOWLEDGE-MAP.md` §10, `docs/REQUEST-STOCK-FIRMWARE-CONTROL.md` §2, `docs/HANDOVER-NEXT-TO-CLAUDECODE.md` §4)

| # | Measure | Source | Address / artifact | Why | Kind |
|---|---|---|---|---|---|
| 35 | Never connect USB while a build with ids ≥53 (except 94, 95) is installed | `HANDOVER-TO-OPENCODE.md` line 20; `REQUEST-STOCK-FIRMWARE-CONTROL.md` lines 40–43; `FIX-64MBPS-PLAYBACK.md` §6 line 179 | ids 53–93 (43 DB entries) | Some USB commands write flash; id 53+ makes the camera read sensor settings from ROM (`0x195F6C`) | CONVENTION backed by `[code]` behaviour |
| 36 | Only `tools/usb-read/UsbRead.exe`: sends `0xFC01` (enter service, `0x206A2A`), `0xFE34` (read memory, `0x20ADEA`), `0xFC02` (exit service, `0x206AFA`); **never `0xFC32` (`0x20736A`) or handler `0x2072E0`** | `HANDOVER-TO-OPENCODE.md` line 20; `KNOWLEDGE-MAP.md` §10 lines 221–227; `FIRMWARE-FULL-MAP.md` §10 line 362; `UsbRead.cs` lines 2–3, 88 | `0xFC32`→`0x2073FA` calls `0x19600C`; `0x2072E0` calls `0x195F62` (restore defaults then save) | Those handlers **write settings to flash** `0xD40000`/`0xD60000` with "ENDM" stamp, **outside the update image** (`FIRMWARE-FULL-MAP.md` §10c lines 488–496) | CONVENTION backed by `HW/FW` persistence |
| 37 | PTP command table `0x356968`–`0x356FE4`, 83×20 B; `0xFDB1`/`0xFEB1` service-mode settings read/write "do not call"; `0xFC02` sets a bit in `0x9D26459A`, permanence `[unknown]` | `KNOWLEDGE-MAP.md` §10; `FIRMWARE-FULL-MAP.md` §10c line 484; `HANDOVER-TO-CLAUDECODE.md` line 249 | `0x304D0C` 97 settings descriptors | Unclassified commands may write persistent state | CONVENTION backed by `[code]` |
| 38 | Ask before each USB read; only Claude Code copies to the SD card / talks USB; read only stock or `USBPLAY`/`USBPLAY2` builds | `HANDOVER-TO-OPENCODE.md` lines 20–21; `REQUEST-STOCK-FIRMWARE-CONTROL.md` lines 39–43; `REPLY-TO-MIMO.md` §7 | `UsbRead.exe` also reads installed-firmware markers `0x6E4C4` (buffer size) and `0x6398E` (bitrate) (`UsbRead.cs` line 194) | Human gate on the one camera-facing action | PROCESS |
| 39 | Playback test builds must be **playback-only** (ids 8,24,40 + candidate, no ids 53+), one variable per build | `FIX-64MBPS-PLAYBACK.md` §6 lines 177–186; `HANDOVER-TO-OPENCODE.md` line 50 | — | Keeps USB reads legal and isolates variables | PROCESS |
| 40 | Ask before replacing the firmware file on the card, and before deleting anything | `HANDOVER-TO-OPENCODE.md` line 21 | card backups in `Temp/opencode/card-backups/` | Avoids losing the known-good file | PROCESS |
| 41 | No push to GitHub (local commit `f1e5f91` holds private videos); `evidence/` is private, never sent to outside services; `[camera]` only for camera-seen facts; never promote `[emulator]`/`[inference]` to `[camera]` | `HANDOVER-TO-OPENCODE.md` lines 22–24; `REQUEST-STOCK-FIRMWARE-CONTROL.md` lines 90–98 | — | Privacy and evidence integrity, **not** anti-brick | PROCESS |

### A6. How the patch DB encodes safety decisions

| # | Measure | Source | Detail | Why | Kind |
|---|---|---|---|---|---|
| 42 | `level` string: 3 `Camera-Confirmed`, 7 `Beta`, 28 `Experimental`, 19 `Draft`, 28 `Rejected`, 7 `Blocked`, 2 `Diagnostic`, 1 `Superseded` | `tools/d3200-0104-patches.json` (95 patches); `docs/PATCHES.md` §Summary lines 15–111 | statuses are documentary | Encodes confidence/verdict, **not** an enforcement gate | CONVENTION |
| 43 | `blocked: true` on exactly 7 ids: **1, 2, 9, 10, 20, 26, 32**; patcher refuses these (`patch-firmware.js` lines 142–148) | DB; `BRICK-SAFETY.md` §3 lines 92–102 | 1/2/9/10/20 = Class C/D; 26 = stills risk; 32 = §2 branch-selection | The only automated encoding of the hard rule | CONVENTION enforced in tool |
| 44 | `blocks` field is a **mutual-exclusion list of patch ids**, not a safety block; e.g. id 3 `[4,5,6,7]`, id 9 `[1]` | DB; `BRICK-SAFETY.md` §8 | 565 distinct sites, 194 shared by ≥2 patches, 25 partial 4-byte overlaps | Documents conflicts | CONVENTION, not tool-enforced except ids 3–7 |
| 45 | Class labels in `docs/PATCHES.md`: A/B/C/D, `B*` = "changed bytes are Class B immediates, but the purpose is to change which branch is taken. Under BRICK-SAFETY.md §0 that is forbidden. Do not flash or reuse ids 48 and 49." | `PATCHES.md` lines 7, 10, 113–114; ids 48/49 at `mem 0x232C90`, `0x232C9A` | also `FIRMWARE-MAP.md` §4 lines 55–56 "Rule check: 48 and 49 edit only immediates, but their purpose is to change which branch the gate takes" | Honest encoding of a near-miss | CONVENTION |
| 46 | All 900 DB changes are `file_idx=1` with equal `orig`/`patch` lengths; lowest `fo:0x210DA` (`mem 0x610DA`), highest `fo:0x955E21` | DB `[code]` | No patch site is in header (`0x00–0x6F`), block0 (`0x70–0xC0072`), or the FR reset/boot region `mem 0x40000–0x40820` (`FIRMWARE-FULL-MAP.md` §10d line 529) | De facto structural safety margin | STRUCT (by DB contents) + CONVENTION |
| 47 | `Rejected` ids 94/95 are **not** `blocked: true` and are listed as builds in `verify-image.py` (`PLAY64`, `USBPLAY`, `USBPLAY2`) | DB; `verify-image.py` lines 152–154; `KNOWLEDGE-MAP.md` §14 | Verdict is documented, not enforced | "Rejected" means "do not use", enforced only by people | CONVENTION |

---

## B. Enforcement-mechanism analysis

### B1. The actual update-file structure (measured here from the decrypted stock container)

`[code]`: XOR-decrypting `firmware/extracted/D3200Update/D3200_0104.bin` with
`tools/xor-tables.json` gives a 13,893,762 B (`0xD40082`) plaintext:

| Range | Content |
|---|---|
| `0x00–0x1F` | 32 bytes `91 87 3F 9A … E9 E1 FB 45`, purpose `[unknown]`; **not** an MD5/SHA of any block or of the file (checked) |
| `0x20` | u32 block count = **2**; `0x24` = `0x70`; `0x28`/`0x2C` = 0 |
| `0x30`/`0x50` | two 32-B block records: name (`a830m0103000.bin` / `b830104a.bin`), offset u32 @+16, length u32 @+20, 8 zero bytes |
| `0x70` | **block0** len `0xC0002`, ends `0xC0072`; last 2 bytes `CF 15` = CRC-16 `CF15`; 16-byte prefix `3c 1a bf c0 27 5a 05 00 03 40 00 08 00000000`, then mostly `FF`, 597,552 non-`FF` bytes `[code]`; labelled BOOT in `BRICK-SAFETY.md` §1 and `MAP.html` §5 |
| `0xC0072` | **block1** len `0xC80000`, ends `0xD40072`; last 2 bytes `AD 8B` = CRC-16 `AD8B`; begins with FR code `9F80 5000 0000` = `LDI:32 #0x50000000,R0` |
| `0xD40072–0xD40082` | 16 bytes `42 4D` ("BM") + 14 zero bytes, purpose `[unknown]` |

`docs/verify-image.py`'s `crc16` reproduces `CF15` and `AD8B` exactly from the plaintext
`[code]`. `decoded-d3200/b830104a.bin` (13,107,198 B = `0xC7FFFE`) is **exactly
block1 minus its 2 CRC bytes**, loaded at `mem 0x40000` — confirmed byte-for-byte and from
`d3200-b1-full.asm` header "Disassembly of 0x00040000-… (file 0x00000000)" `[code]`.
So the FR reset code at `mem 0x40000`–`0x40B53`, the watchdog vector `0x40B4C`→`0x40AD6`
(loops forever toggling `0x5000010C`) and boot register programming `0x405F6`–`0x40820`
(`FIRMWARE-FULL-MAP.md` §10d line 527–531) live **inside block1** `[code]` — i.e. inside
the nominally patchable block, but no DB patch reaches below `mem 0x610DA` `[code]`.

**Checksums/signature inventory:** the only integrity values in the file are the two
**CRC-16**s, covering each block's decoded payload (including opcode bytes) but *not* the
header, block table, first 0x20 bytes, or the trailing "BM" bytes `[code]`. CRC-16 is an
error-detection code, **not cryptographic** `[code]`. No digital signature, secure-boot
chain, or camera-side verification routine is identified in the disassembly or docs; whether
the updater checks the CRCs, the 0x20 header bytes, or anything else is `[unknown]`
(`[inference]`: the community patcher recomputes both CRCs, which is evidence that a check
exists, not proof of what the camera does). The MD5 `4aa15d2a…` is a **build-tool
identifier** (`patch-firmware.js` line 124, `verify-image.py` line 29), not a camera
check `[code]` + `[inference]`. XOR is obfuscation, not authentication `[code]`.

### B2. `tools/patch-firmware.js` — what it really enforces

`[code]` (lines 90–253): `--select` parsing; rejects >1 of bitrate ids 3–7 (lines 109–114);
reads input, computes MD5, aborts unless `EXPECTED_MD5` (from `patchDb.md5 || constant`;
DB has `md5: null`, so the literal is used); `xorBuffer` decrypt in place;
`loadBlocksOffsets` reads count @`0x20`, rejects > `MAX_BLOCKS=10`, parses offset/length from
`0x30 + 32*c + 16/20`; `chosen` must cover every selected id; **`blocked` gate** (lines
142–148) rejects `blocked === true`; `CheckPatches` verifies every `orig` byte before any
write; `ApplyPatches` writes `patch` bytes at `blocks[file_idx].offset + file_offset`;
`correctCrcs` recomputes **both** block CRCs (so the block1 CRC bytes *do* legitimately
change on every build); re-encrypt; then its own output check: patched bytes present, both
CRCs valid, and `unexpected changed bytes == 0` against expected sites + touched-block CRC
bytes; only then `writeFileSync`.

Notably: it does **not** validate class A/B, opcode/register preservation, branch bytes,
`level`, `Rejected` status, the `blocks` conflict lists (except 3–7), boot/header region,
or the "never loosen checksums" rule `[code]`. `orig`/`patch` lengths are equal in all 900
DB changes, so no truncation vector exists today `[code]`.

### B3. `tools/verify-image.py` — what it checks and, importantly, what it misses

`[code]` (lines 87–274): own `xor_buf`, `block_table`, `crc16`; validates stock MD5 and
stock block CRCs with its own implementation; then loops a **hard-coded `builds` dict**
(lines 103–161) — there is no CLI argument. For each *present* build: size == stock;
`plain[:0x200] == stock_plain[:0x200]` (header + block table + first `0x190` bytes of
block0); `check_crcs` on both blocks; for each selected patch, checks `patch` bytes are
present; builds an `expected` set of changed positions (all `orig` byte positions + CRC
bytes of touched blocks); `unexpected = diffs − expected` must be empty; restores `orig`
bytes, recomputes **all** block CRCs, re-encrypts and compares MD5 to stock; optional
cross-check against `ref-*.bin` from `nikon_patch.c` for two old builds.

**What it would miss / does not do** `[code]` + `[inference]`:
- no opcode-byte, register-nibble, branch-opcode/target or class A/B check (i.e.
  `TESTING.md` checks 9–10 and `BRICK-SAFETY.md` §5's "no opcode/register/branch byte
  changed" are **manual/documented only**);
- no check that a changed immediate is not a compare whose outcome changes
  (§2 rule is unenforced in code — `PATCH-COMPARE-PROOF.md` §1 explicitly says "The three
  limit compares do change a branch outcome; no opcode/register byte was changed");
- no check of `level`, `Rejected`, `Blocked` status, or the `blocks` conflict list;
- builds **not in the dict** are skipped (`MISSING (not retained) — skipped`), and a
  missing build does not fail the run (line 166–168);
- no explicit "block0 bytes changed 0" / "block0 CRC == stock's `CF15`" check; this is
  implied only by header equality + byte-diff audit, and **only for listed builds**;
- no firmware-side verification (no check that the camera accepted or boots the image);
  `UsbRead.exe` can read installed markers `0x6E4C4`/`0x6398E` (`UsbRead.cs` line 194) but
  that is a separate, camera-facing, ask-first action `[code]`;
- a patch with `file_idx = 0` (boot block) would pass its diff audit as an "expected" site,
  and `correctCrcs` would fix block0's CRC; no rule in the tool forbids it `[code]`;
- no signature/hash check beyond MD5 of stock and of the round-trip `[code]`.

**Classification:** the CRC (STRUCT), header equality (STRUCT), size (STRUCT), byte-diff
audit (STRUCT) and inverse round-trip (STRUCT) are byte-exact structural checks; MD5
identification, the `builds` list, "every build added to verifier", class proofs and
"never patch around a failed gate" are **self-imposed conventions**. None is cryptographic;
none proves behaviour (`BRICK-SAFETY.md` §"Lessons" item 5: "inverse round-trip proves the
file is right, not that the patch does what you intended") `[code]` + `[inference]`.

### B4. What the rules protect against physically; what "brick" means

- **Wrong value** → black frame, refused recording, hung Live View; cleared by power cycle
  (`BRICK-SAFETY.md` §0 lines 18–20) `[code]` + `[inference]`. Camera examples: a 64 Mbps
  GOP of 3,953,857 B refused by the 3 MB limit on stock firmware (exit 4, 0 frames sent)
  (`KNOWLEDGE-MAP.md` §13) `[camera]`; ids 94/95 breaking normal-rate playback (§14)
  `[camera]`.
- **Wrong opcode/register/branch byte** → can execute data as code or loop forever and hang
  the CPU (§0 lines 20–22); the FR watchdog default vector `0x40B4C`→`0x40AD6` itself loops
  forever toggling `0x5000010C` (`FIRMWARE-FULL-MAP.md` §10d) `[code]` + `[inference]`.
  The whole file's CRC covers these bytes, so **recomputing the CRC makes a corrupted
  instruction stream structurally valid** — the CRC is not a control-flow guard `[code]`.
- **Block0/header** → block0 (`a830m0103000.bin`, `0x70–0xC0072`) is labelled BOOT but
  Claude Code's later recovery study reads it as **MIPS code for the camera's second
  processor, not the main processor's start-up** (`BRICK-SAFETY.md` line 230) `[code]` +
  `[inference]`; its exact role and the meaning of its 16-byte prefix remain `[unknown]`.
  The header/block table tells the updater where the blocks are. Damage to that path is
  still the only identified route from a *patch* to an unrecoverable state `[inference]`,
  not camera-tested.
- **The SD-card reflash is NOT a built-in safety net** (Claude Code's correction, from
  the recovery study; `BRICK-SAFETY.md` "Correction 2026-12-26" lines 226–232) `[code]`:
  the "Firmware version > Update" code and the flash writer are part of the **main
  program** (block1 `0x197C32`–`0x199FFF`; writer copied to RAM from `0x455AC4`), and
  no other way into the updater was found. If a build stops the main program before it
  reaches the menu, there is **no proven way back** `[unknown]`. The update file leaves
  `0xE0000`–`0xFFFFF` blank and main code calls into that range, so resident code exists
  on the camera that we do not have; whether it can load firmware from the card is
  `[unknown]`.
- **Recovery path** → power off (battery out), copy stock `D3200_0104.bin` to card root,
  update again (`TESTING.md` §4; `HANDOVER-TO-OPENCODE.md` line 32). Reflashing stock from
  a patched state did happen **once** on this camera: "Stock firmware read [camera + USB,
  2026-12-26]: installed stock confirmed (buffer size `0x300000` at `0x6E4C4`)"
  (`KNOWLEDGE-MAP.md` §13) `[camera]`. That proves recovery for a value patch that still
  reaches the menu — **not** for a bad main program. No known JTAG/serial/service recovery
  mode, and no public register manual for the Expeed 3 (`FIRMWARE-FULL-MAP.md` §1 line 45)
  — `[unknown]`.
- **Permanent/semi-permanent brick vectors**: (i) power loss mid-flash (§6 "only true brick
  vector") `[code]` + `[inference]`; (ii) damaging block0/boot/header `[inference]`;
  (iii) writing **settings to flash** via USB `0xFC32`/`0x2072E0`, which persists at
  `0xD40000`/`0xD60000` **outside the update image**, so reflashing stock firmware does
  **not** undo it (`FIRMWARE-FULL-MAP.md` §10c lines 488–496: "A patched ROM default here
  does NOT survive power-off — the flash copy wins") `[code]`. The permanence of the
  `0xFC02`-set bit in `0x9D26459A` is `[unknown]` (`KNOWLEDGE-MAP.md` §10 line 225).
- **Silent data loss**: raising a limit without enlarging the matching buffer overruns
  memory (DB id 94 notes: "All 12 must be applied together: raising the limits without the
  buffers would overrun memory") `[code]` + `[inference]`; shifted region-1 slots
  `S+0x18 … 0x2C`, `S+0x104` move consumers with fixed sizes 8 MB/2 MB
  (`PLAYBACK-DEEP-DIVE.md` §2) `[code]` + `[emulator]`.

### B5. Emulator harnesses and evidence tags as safety measures

The harnesses (`tools/fr-harness/*.java`) apply patch bytes **in emulator memory only**
(`docs/PATCH-COMPARE-PROOF.md` §"Safety" lines 9–16) and produce `[emulator]` results; they
are a **self-imposed behaviour check**, not enforcement `[code]`. The tag discipline
(`HANDOVER-TO-OPENCODE.md` line 24; `PLAYBACK-DEEP-DIVE.md` lines 15–19) prevents a modelled
result being mistaken for a camera fact; it protects the *decision-making*, not the hardware
`[code]` + `[inference]`.

---

## C. What loosening could unlock (headroom / features), with addresses

**Framing that matters:** nearly all memory-headroom knobs are **already values-only**
(Class A/B), so loosening the *hard rule* buys mostly **control-flow features**, not headroom
`[code]` + `[inference]`. The one exception that was needed for playback has already been
approved (#34) and used (ids 94/95) — and those patches are `Rejected` on camera evidence
(`KNOWLEDGE-MAP.md` §14) `[camera]`.

### C1. Current playback problem and the knobs around it

| Item | Address (mem / fo) | Value | Tag |
|---|---|---|---|
| Three GOP-size limit compares (`LDI:32 #0x00300000,R1; CMP R1,R0; BLS pass`) | `0x70C82`/`fo:0x30C84`, `0x70F56`/`fo:0x30F58`, `0x71172`/`fo:0x31174` | `0x300000` = 3,145,728 B | `[code]` `d3200-b1-full.asm`; `[camera]` `KNOWLEDGE-MAP.md` §9 |
| Fourth check (variable threshold `[0x70ACA]-8`) | `0x70B2A`, capacity `0x70AC8`/`fo:0x30ACA` | `0x2FFFF8` stock | `[emulator]` `PATCH-COMPARE-PROOF.md` §3 |
| Four GOP buffer sizes (layout builder `0x6E468`, 37 calls to `0x6E96A`) | `0x6E4C2`, `0x6E4D2`, `0x6E4E0`, `0x6E4EE` (patch bytes `fo:0x2E4C4`, `0x2E4D4`, `0x2E4E2`, `0x2E4F0`) | `0x300000` each | `[code]`; `[emulator]` `PATCH-COMPARE-PROOF.md` §2 |
| Five load-capacity immediates | `0x709E6`, `0x70AC8`, `0x70C26`, `0x70DF6`, `0x710A0` | `0x300000` | `[code]` `PLAYBACK-DEEP-DIVE.md` §3 |
| Codec playback/recording stream-window sizes | instructions `0x888BE` (`fo:0x488C0`), `0x888E0` (`fo:0x488E2`) → registers `0x5001415C` / `0x5001495C` | `0x600000` (×2 = 12 MB stock span `[emulator]`) | `[code]` `PLAYBACK-CODEC-MAP.md` §4; `[emulator]`; unit `[unknown]` |
| Codec address map anchored to GOP buffer 0 | `codec_addr = physical − [0x9D325EF0] + 0xC00000`, at `0x89E1E`–`0x89E32`, inverse `0x89C78`–`0x89C92`; base `[0x9D325EF0] = 0x8053C800` | buffer 0 at codec `0xC00000` | `[code]` `PLAYBACK-DEEP-DIVE.md` §5 |
| Region reservations | region 1 `0x80000000`, region 2 `0xC089B800`, both `0x04000000` = 64 MB (`0x6E43C`–`0x6E44C` loads `#0x04000000` and stores it through `[0x9D2901D4]`); stored `0x9D31EEDC`/`0x9D31EED8` | used `0x01C3C800` = 28.236 MB / `0x03ABB000` = 58.730 MB | `[camera]` snapshot `…-174937-9D31EE00.bin`; `[code]`; `[emulator]` |
| Region bounds checks | `0x6E902` (region 1 ≤ `0x4000000`), `0x6E922` (region 2 ≤ `0x4000000`), `0x6E93C` (`[S+0x124]-[S+0x10C]` ≤ `0xE00000`) | all true in stock/id94/id95 | `[emulator]` `PATCH-COMPARE-PROOF.md` §2; `[code]` `CODEC-ERROR-ROOT-CAUSE.md` §2d |
| Possible codec address ceiling | `0x2000000` (32 MB), used in the id-95 design; `0x72598` sets **event flag** `0x2000000` on disp-task end | id94 last buffer `0x23FFFFF`, id95 `0x1EFFFFF` | `[inference]` `PLAYBACK-DEEP-DIVE.md` §7 H1; whether a hardware ceiling exists `[unknown]` (§8 item 2) |
| Recorder GOP-length immediates | `0x63D02` (jump table `0xCFC84`, 8 cases); `0x63D16`=`C0C4` (12), `0x63D1A` (30), `0x63D1E`/`0x63D22` (15), `0x63D26` (24), `0x63D2A`/`0x63D2E`/`0x63D30` (12) | 12/15/24/30 | `[code]` `FIX-64MBPS-PLAYBACK.md` §2; `KNOWLEDGE-MAP.md` §9b |
| Playback GOP validator | `0x6FC6A A540` (`ADD2 #-0x0C,R0`), `0x6FC6C C13C` (`LDI:8 #0x13,R12`), jump table `0xD2C60` (19 entries, ends `0xD2CA8`), valid indices 0/3/12/18 → `0x0006FC9A`; length from file's `+0xD8` via `0x7B45A`→`0x6799C` | accepts 12/15/24/30 | `[code]` `FIX-64MBPS-PLAYBACK.md` §2; `[unknown]` exact table consumer (`PLAYBACK-CODEC-MAP.md` §7) |
| Adjacent in-use table | `0xD2CAC` 8-entry jump table used at `0x70DAA` | — | `[code]` `FIX-64MBPS-PLAYBACK.md` §2 |
| Bitrate immediates (id 24) | `mem 0x6398C`–`0x63CD6` (`fo:0x2398C`…), 72 `LDI:32`, 36×`0x9F89` + 36×`0x9F88` | stock 24M/12M → 64,000,000 | `[code]` DB id 24 notes; `[camera]` `TESTING.md` §5 |

Measured: stock-rate GOPs 1.45–1.52 MB, 64 Mbps GOPs 4.18–4.51 MB (every GOP over 3 MB)
(`KNOWLEDGE-MAP.md` §9, `PLAYBACK-DEEP-DIVE.md` §6) `[camera]`. `PLAY64` (CENTRED+94)
plays ~2 s then glitches (`KNOWLEDGE-MAP.md` §9c) `[camera]`; ids 94/95 broke normal clips
too and are Rejected (§14) `[camera]`; why moved buffers break the decoder is `[unknown]`.

### C2. Loosening by category — what it unlocks

| Category | What loosening unlocks | Exact sites | Playback link | Tag |
|---|---|---|---|---|
| **Compare-immediate / branch-outcome (§2)** | Raise the three 3 MB limits (already approved, #34), enabling 64 Mbps GOPs to be *loaded*: id 94 (12 sites → `0x600000`), id 95 (14 sites → `0x4C0000` + `0x980000` windows) | `0x70C82`, `0x70F56`, `0x71172` (+ capacities and `0x6E4C2`…, `0x888C0`, `0x888E2`) | A 4,514,107-B GOP goes refused→accepted `[emulator]`; but both ids broke normal clips `[camera]` | `[code]`+`[emulator]`+`[camera]` |
| **Compare-immediate for shorter GOPs** | Accept 6-frame GOPs: `0x6FC6A` `A540`→`A5A0` (`ADD2 #-6`) changes a **computed jump-table index**; `0xD2C78` (index 6 = value 12) and `0xD2C84` (index 9 = 15) `0x0006FC80` (error) → `0x0006FC9A` (valid) are **jump-table entries = branch targets**, Class A but control-flow effect; `0x6FC6C` `C13C`→`C19C` widens the range but needs six entries at `0xD2CAC`–`0xD2CC0`, an in-use table (`0x70DAA`) | `0x6FC6A`, `0x6FC6C`, `0xD2C78`, `0xD2C84`, `0xD2CAC`, `0x70DAA` | Combined with `0x63D16` = 6, a 64 Mbps GOP becomes ~2.0–2.26 MB, under stock 3 MB with **no layout change** | `[code]` `FIX-64MBPS-PLAYBACK.md` §5 C2/C3; `[inference]` for ~2 MB; encoder support `[unknown]` |
| **Branch/control-flow (Class C)** | Jump-table redirection / new code paths: multi-language (id 2 `E2→E0`, `0x383EE4`, `0x387D52`, `0x418648`, `0x4245B6`); HDMI audio without meter (id 1 replaces `CALL` with NOPs+`LDI` at `0x1D65AC`, `0x1D7668`, `0x1D7746`, `0x1D781A`, `0x1DB33C`, `0x240216`); video time-limit removal via branch edits (id 10 `0x240E4`, `0x24288`); 640-slot square-crop rewrite (id 20 `0x610FE`); `BRA:D`/NOP code insertion | as listed; time-limit values-only alternative `0x640DC`/`0x640E6`/`0x6427C`/`0x6428C`/`0x653B4` = `0x124F80` (20 min) (`UI-MENU.md` line 114) | No direct playback link; id 1's HDMI audio and id 9's lossless NEF were camera-proven but excluded | `[code]` `BRICK-SAFETY.md` §3, `PATCHES.md` §Detail, `UI-MENU.md` §6; `[camera]` for id1/id9 features |
| **Opcode/register/trampoline (Class C)** | Arbitrary new code paths; the only camera-proven lossless-NEF route was id 9's `JMP` trampoline `fo:0x172068` (`mem 0x1B2068`) → `fo:0x25DE72` (`mem 0x29DE72`), 4078/4096 code values; it reproduces the 14 replaced instructions verbatim and returns to `0x1B2076` | `0x1B2068`, `0x29DE72`, `0x9D264599` | none | `[code]`+`[camera]` `BRICK-SAFETY.md` §3 note, `TESTING.md` §5; id 9 `blocked: true` |
| **Block0 (boot-labelled, second-processor code) / header / checksums** | **Nothing legitimate.** block0 is `0xC0002` B of boot-labelled data, header is `0x70` B of structure; there is no identified free scratch space or feature gated by them. Recomputing CRCs is *required* (patcher does it), so "loosening checksums" can only mean bypassing validation → structurally invalid file or corrupted code accepted | `0x00–0x6F`, `0x70–0xC0072`, CRC bytes `0xC0070/1`, `0xD40070/1` | none; would destroy the recovery path | `[code]` + `[unknown]` (exact boot role) |
| **Raise sizes beyond the 64 MB region reservation** | Nominally ~35.8 MB unused in region 1 (28.236 of 64 MB). Loosening `0x6E446` (`0x04000000`), `0x6E902`/`0x6E922` (≤ `0x4000000`), `0x6E93C` (≤ `0xE00000`) would let the layout cursor pass 64 MB, allowing more/larger GOP buffers without tripping the checks | `0x6E446`, `0x6E902`, `0x6E922`, `0x6E93C`, `0x6E468`, `0x6E96A`; `0x743D0` cited as "allocates exactly 64 MB" but that site is a `CALL:D` to `0x5DC98` and its role is `[unknown]` | id 94 uses 40.236 MB, id 95 35.236 MB — both still **inside** 64 MB, so the reservation is *not* the current blocker | `[emulator]` `PATCH-COMPARE-PROOF.md` §2; `[code]` `KNOWLEDGE-MAP.md` §9b; `[unknown]` physical RAM size |
| **Use region-2 space** | ~5.27 MB nominally free (58.730 of 64 MB). Would need a consumer: codec work area 12 MB at `S+0x34` (`0xC089B800`), nine display pictures `0x2F000` each at `S+0x38`–`0x5C`, rings at fixed offsets `+0x800`, `+0x8C0`, `+0x1380`, `+0x1400` from `[0x9D325EEC]`, fixed codec offsets `0x2000`, `0x600000`, `0xB00000`, `0xB60000`, `0x4FB000` | `0x9D31EED8`, `0x9D325EEC`, `0x9D313620`–`0x9D31364C`, `0x87CBA` setup (`0x87D4A`–`0x87E2E`), `0x8A500`–`0x8B000` accessors | Enlarging region 2 alone does not move any fixed offset or codec window; no identified headroom consumer | `[camera]`+`[code]` `PLAYBACK-DEEP-DIVE.md` §1/§4; `[unknown]` whether any hardware block uses fixed region-2 addresses |
| **Codec window / address space** | `0x888BE`→`0x980000`/`0x900000` gives a 19/18 MB playback window matching larger buffers; id 95 also changed `0x888E0` (**recording** window) by mistake, so `PLAY64B` = id 95 minus `fo:0x488E2` is the isolated test; `PLAY64C` uses `0x480000` buffers + `0x900000` window | `fo:0x488C0`, `fo:0x488E2`, `0x5001415C`, `0x5001495C` | H1 (12 MB window vs 24 MB of buffers) fits id 94's losses in buffers 2/3; unit/field width `[unknown]`, possible 23-bit truncation H4 | `[code]` `FIX-64MBPS-PLAYBACK.md` §3–4; `[inference]` `PLAYBACK-DEEP-DIVE.md` §7; `[unknown]` unit |
| **Values-only knobs that need NO loosening** | (a) shorter GOPs on the recorder side: `0x63D16` `C0C4`→`C064` (12→6), optionally other leaves `0x63D1A`–`0x63D30`; (b) lower bitrate via id 24's 72 sites (~38–42 Mbps ceiling from 4.51 MB at ≤61.7 Mbps); (c) buffer/capacity/window sizes as Class B (ids 94/95, `PLAY64B/C`); (d) `0x888C0` with `0x888E2` left stock | as above | Directly targets "every GOP > 3 MB" without changing layout (a), or fits 3 MB by giving up bitrate (b) | `[code]` `KNOWLEDGE-MAP.md` §9b/§14, `FIX-64MBPS-PLAYBACK.md` §3–5; `[inference]` for bitrate ceiling |
| **USB-rule loosening** | Sending `0xFC32`/calling `0x2072E0` would allow writing sensor/capture settings to flash deliberately (e.g. making id 53/58-style ROM settings permanent, or restoring defaults); allowing USB reads on ids ≥53 builds would let the camera state of `CENTRED` be inspected | `0xFC32`→`0x20736A`→`0x19600C`, `0x2072E0`→`0x195F62`, flash `0xD40000`/`0xD60000`, "ENDM" at `+0x186EC`, ROM default `0x296C00` | no playback feature; only diagnostics/persistence | `[code]` `FIRMWARE-FULL-MAP.md` §10c; `[camera]` USB reads only on stock/USBPLAY builds |

**Tension to be honest about** `[code]`: `KNOWLEDGE-MAP.md` §9b says "**No values-only route
keeps 64 Mbps for 1080p**", but the newer `FIX-64MBPS-PLAYBACK.md` §5 proposes `SHORTGOP`
(keep id 24's 64 Mbps, shorten GOPs via `0x63D16`), whose **recording side is values-only**
but whose playback acceptance (C2) needs named exceptions and whose encoder support is
`[unknown]`. Also `FIRMWARE-FULL-MAP.md` §10n's retracted paragraph says `ALLWORKING` failed
playback, while the settled `KNOWLEDGE-MAP.md` §14 says stock, `ALLWORKING` and `ONLY40`
play normal-rate clips; §14 (newest, camera-tested) is used here `[camera]`.
`CODEC-ERROR-ROOT-CAUSE.md`'s causal answer is retracted (its own header lines 3–17) `[code]`.

---

## D. Risk ranking

`verify-image.py` column answers "would the current independent verifier still report ALL
CHECKS PASSED?" — **yes for essentially every site-based change**, because it has no class
checker (B3). That is itself a risk: passing the audit is not evidence of safety.

| # | Candidate loosening | What could go wrong | verify-image.py | Recovery path | Label |
|---|---|---|---|---|---|
| 1 | Block0/second-processor code (`0x70–0xC0072`), boot code (`mem 0x40000`–`0x40820`), vectors, header (`0x00–0x6F`) | Damage the code that accepts an SD update → **unrecoverable boot failure**; no known JTAG/service recovery `[unknown]` | passes (a `file_idx=0` patch is an "expected" site); only header equality `plain[:0x200]` would catch header edits | **gone** — stock reflash depends on this path | **NEVER** `[code]`+`[inference]` |
| 2 | Bypass/hand-edit checksums, disable `correctCrcs`/CRC checks, or "patch around a failed gate" | Structurally invalid file; camera may reject the update or accept corrupted code; power-loss mid-flash is the true brick vector | fails if CRCs are wrong (it checks them); bypassing the check itself is not detectable | uncertain | **NEVER** `[code]`+`[inference]` |
| 3 | Send `0xFC32` / call `0x2072E0`, `0xFDB1`/`0xFEB1`; connect USB with ids ≥53 installed | **Persistent settings-flash writes** at `0xD40000`/`0xD60000` outside the update image; a bad settings block wins over ROM defaults at every boot; **stock reflash does not undo it** | unaffected (host-side action) | firmware recovery works, **settings corruption may not**; whether `0xFC02`'s bit persists `[unknown]` | **NEVER** (for writes); USB reads on 1:1 builds = **NEEDS-EXCEPTION** with ask-first `[code]` |
| 4 | Loosen battery ≥95% / unplug-USB / "don't touch during update" | Power loss mid-flash → corrupted flash, the only true brick vector | unaffected | none | **NEVER** `[code]`+`[inference]` |
| 5 | Raise region size/reservation above 64 MB (`0x6E446`, `0x6E902`, `0x6E922`, `0x6E93C`) or ignore `0x2000000` | Physical RAM size `[unknown]`; addresses may wrap/alias into other hardware; layout checks exist precisely to stop that; silent memory corruption/data loss | passes | power cycle + reflash likely still works (runtime layout) | **NEEDS-EXCEPTION + proof** (no camera evidence of RAM beyond 64 MB); currently unnecessary — ids 94/95 stayed inside 64 MB `[emulator]` |
| 6 | Overwrite the in-use table `0xD2CAC` (to widen `0x6FC6C`) | Destroys the 8-entry jump table used at `0x70DAA` → trick-play/dispatch misbehaviour; "Overwriting it is not acceptable" | passes | power cycle + reflash | **NEVER** `[code]` `FIX-64MBPS-PLAYBACK.md` §5 C2 |
| 7 | Class C branch/opcode/register edits (ids 1, 2, 10, 20; `BEQ→BRA`, trampolines, `BRA:D` inserts) | Execute data as code, loop forever, hang CPU; id 20 failed on camera; id 9's trampoline works but is Class C | passes | power cycle + reflash **if block0 intact** `[inference]`; a hang may prevent entering the update menu `[unknown]` | **NEEDS-EXCEPTION** (named + explained before the card), and only with byte-verified faithful code (§"Lessons" item 4) `[code]` |
| 8 | Compare-immediate edits beyond the approved three: `0x208276` (id 32), `0x232C90`/`0x232C9A` (ids 48/49 `B*`), `0x6FC6A`, `0xD2C78`/`0xD2C84`, `0x20B7E2`/`0x20B842` (id 40 open review) | Changes branch selection / computed jump index; unproven code paths; id 32 showed 769 values (lossy), ids 48/49 no FOV change | passes | power cycle + reflash | **NEEDS-EXCEPTION** — specifically required by `BRICK-SAFETY.md` line 224; id 32/48/49 additionally have failed/negative camera results `[camera]` |
| 9 | The three already-approved limits (`0x70C82`, `0x70F56`, `0x71172`) with buffers + capacities | Only legal if **all 12 sites** move together, else memory overrun; ids 94/95 nevertheless broke normal-rate playback | passes (and did pass) | power cycle + reflash works (`KNOWLEDGE-MAP.md` §13 stock reflash `[camera]`) | **SAFE-TO-TRY (file-wise) but empirically failed**: `Rejected`, do not repeat verbatim `[camera]` |
| 10 | `PLAY64B` (id 95 minus `fo:0x488E2`), `PLAY64C` (`0x480000`/`0x900000`), values-only, playback-only build, one variable | Unknown decoder/stream-window constraint (`0x5001415C` unit/field width `[unknown]`); H4 could make any >16 MB enlargement impossible; ~204 kB GOP margin in C is tight | passes | power cycle + reflash | **SAFE-TO-TRY** with emulator + verify + normal-rate clip first; `[inference]` not `[camera]` |
| 11 | Short-GOP C1 only (`0x63D16` = 6, then other leaves) | Encoder may ignore `0x63D02` (GOPs still ~4 MB); more I-frames may change effective bitrate/quality; H.264 level 4.1 unchanged and whether playback checks it `[unknown]` | passes | power cycle + reflash | **SAFE-TO-TRY** (values-only, no layout change); measure recorded GOP sizes off-card first `[code]` `FIX-64MBPS-PLAYBACK.md` §5 C3, §6 T4 |
| 12 | Short-GOP C2 acceptance (`0x6FC6A`, `0xD2C78`, `0xD2C84`) | Jump-table index/target edits (§0/§2); with base 6, 30-frame-GOP clips are rejected (index 24 out of range) — a **silent feature regression** | passes | power cycle + reflash | **NEEDS-EXCEPTION** (name all three sites); plus accept/measure the 30-GOP regression `[code]` |
| 13 | Lower bitrate via id 24's 72 sites (~38–42 Mbps) | Sacrifices the user's explicit "keep 64 Mbps" goal; no hardware risk | passes | power cycle + reflash | **SAFE-TO-TRY** (values-only) but a goal regression, not a headroom gain `[code]` |
| 14 | Use region-2 free ~5.27 MB | No identified consumer: fixed codec offsets and nine display pictures are hard-coded; changing reservation alone gives nothing; hardware address decode `[unknown]` | passes | power cycle + reflash | **NEEDS-EXCEPTION + proof**; currently **not** a usable headroom source `[code]`+`[unknown]` |
| 15 | Ignore "Rejected"/`blocks` conflicts, select overlapping ids | 565 distinct sites, 194 shared, 25 partial overlaps; last writer wins; docs' conflict matrix §8 is unenforced | fails if two selected patches disagree at a shared site (`patched bytes missing`), otherwise passes | power cycle + reflash | **NEEDS-EXCEPTION** (process); use one variable per build `[code]` |

**Cross-cutting**: for every row above, `verify-image.py` passing is **not** evidence that
the camera will boot, that playback works, or that the change is values-only `[code]` +
`[inference]`. Recovery (battery out + stock flash) has one `[camera]`-supported instance and
is documented as always possible **provided block0 was never touched**; nothing in the
project proves recovery from a damaged boot block or from a bad settings-flash write
`[unknown]`.

---

## E. Bottom line

**2–3 safest sources of extra headroom (in order):**
1. **Reduce demand, not supply**: shorter GOPs via the values-only recorder immediates
   `0x63D16`–`0x63D30` (`0x63D02`/`0xCFC84`), so a 64 Mbps GOP falls from ~4 MB to ~2 MB
   and fits the *stock* 3 MB buffers with **no layout change**. Only the playback-acceptance
   half (`0x6FC6A`, `0xD2C78`, `0xD2C84`) needs named exceptions; encoder support is
   `[unknown]` and must be measured off-card first
   (`FIX-64MBPS-PLAYBACK.md` §5, §6 T4) `[code]` + `[inference]`.
2. **Free region-1 reservation**: ~35.8 MB of the 64 MB region 1 is unused, reachable
   through **values-only** sizes `0x6E4C2`…, capacities `0x709E6`…, limits (the three
   already-approved exceptions) and `0x888C0`, with `0x888E2` left stock (the `PLAY64B`
   test). Files and layout pass every check and the emulator shows no overlap
   (`PATCH-COMPARE-PROOF.md` §2) — but **ids 94/95 already tried this and broke normal-rate
   playback on camera**, so the unknown decoder constraint must be solved first; it is the
   safest *quantity* of headroom, not a proven fix `[emulator]` + `[camera]`.
3. **Lower bitrate via id 24's 72 sites** (~38–42 Mbps) is the only certain way to make every
   GOP fit the stock 3 MB, with zero rule loosening — but it gives up the 64 Mbps goal
   (`KNOWLEDGE-MAP.md` §9/§14) `[code]` + `[camera]`.

Region 2's ~5.27 MB is **not** a safe headroom source: all its consumers use fixed offsets
from `[0x9D325EEC]`, and raising the 64 MB reservation past `0x6E902`/`0x6E922`/`0x6E93C`
has no proof of physical RAM behind it `[code]` + `[unknown]`.

**Must never be loosened:**
1. **block0 / boot code / header / checksums** (`0x00–0x6F`, `0x70–0xC0072`,
   `mem 0x40000`–`0x40820`, CRC recomputation/validation) — they are the only known
   recovery path; there is no proven alternative if they are damaged
   (`BRICK-SAFETY.md` §0/§2/§6, line 224) `[code]` + `[inference]`.
2. **The USB write rules** (never `0xFC32`/`0x2072E0`, no USB while ids ≥53 are installed,
   `UsbRead.exe` only, ask first) — those commands write settings to flash at
   `0xD40000`/`0xD60000`, **outside the update image**, so a stock reflash **cannot**
   undo them (`FIRMWARE-FULL-MAP.md` §10c; line 224) `[code]`. Battery ≥95% / no power
   loss mid-flash belongs in the same "never" class (`BRICK-SAFETY.md` §6) `[code]` +
   `[inference]`.
3. **Do not treat the SD-card reflash as a guaranteed safety net** — the updater is part
   of the main program; if a build stops it before the menu, there is no proven recovery
   (`BRICK-SAFETY.md` correction lines 226–232) `[code]` + `[unknown]`. This is the
   constraint behind "never" #1 and behind any future rule loosening.

**Honest summary**: loosening §2 buys *features* (multi-language, HDMI audio, time limits,
short-GOP acceptance, lossless trampoline), not memory headroom; the memory headroom knobs
are already values-only. Every additional exception must be named and explained before it
goes on the card, and `verify-image.py` passing must not be read as a safety guarantee.

---

## F. Explicit unknowns and doc inconsistencies

1. Whether the camera validates the CRCs, the `0x00–0x1F` header bytes, or any signature at
   flash time; no secure-boot or signature routine identified `[unknown]`.
2. What block0 (`a830m0103000.bin`) actually does; the meaning of its 16-byte prefix, the
   first `0x20` header bytes, and the trailing "BM" bytes `[unknown]`. Claude Code's
   recovery study reads it as **MIPS code for the second processor**, not the main
   processor's boot block (`BRICK-SAFETY.md` line 230) `[code]`+`[inference]`; our
   "boot block" wording above and in §D row 1 is corrected accordingly, but the exact
   function is still `[unknown]`.
3. Whether a hardware codec address ceiling `0x2000000` exists; the unit and field width of
   `0x5001415C`/`0x5001495C` (`0x600000`); `0x72598` uses `0x2000000` as an **event flag**,
   not a proven address limit `[unknown]` (`PLAYBACK-DEEP-DIVE.md` §8).
4. Why enlarged buffers break the decoder; hypotheses H1–H5 in `PLAYBACK-DEEP-DIVE.md` §7
   are `[inference]`, with the codec's own program `0xB1400`–`0xCD224` `[guess]` encrypted.
5. Whether the H.264 encoder honours a 6-frame GOP, whether the file's `+0xD8` field then
   reads 6, and whether `0x63D02` case 0 is the 1080p24 path `[unknown]`
   (`FIX-64MBPS-PLAYBACK.md` §5 C3, §7).
6. Whether H.264 level 4.1 is checked during playback; whether the decoder can exceed
   64 Mbps `[unknown]` (`PLAYBACK-DEEP-DIVE.md` §8).
7. Physical RAM size behind the two 64 MB reservations, and whether any hardware block is
   programmed with fixed addresses for the shifted region-1 areas (H3) `[unknown]`.
8. Whether `0xFC02`'s bit in `0x9D26459A` is stored permanently; whether a settings-flash
   write can be undone by any camera-side procedure `[unknown]`.
9. `0x743D0`'s role (cited as "allocates exactly 64 MB" in `KNOWLEDGE-MAP.md` §9b) is a
   `CALL:D` to `0x5DC98` in the disassembly; the 64 MB constant itself is at `0x6E446`
   `[code]` + `[unknown]`.
10. Doc inconsistencies: `KNOWLEDGE-MAP.md` §9b "no values-only route keeps 64 Mbps for
    1080p" vs `FIX-64MBPS-PLAYBACK.md` §5 `SHORTGOP`; `FIRMWARE-FULL-MAP.md` §10n's
    retracted "ALLWORKING failed playback" vs `KNOWLEDGE-MAP.md` §14 "ALLWORKING plays
    normal-rate clips"; `CODEC-ERROR-ROOT-CAUSE.md`'s §4 answer retracted; `PATCHES.md`
    line 547 leaves id 40's `0x20B7E2`/`0x20B842` gate-return effect as an **open review**
    under §0 even though id 40 is shipped and camera-confirmed `[code]`.

**Resolution status (2026-12-26, doc-fix pass).** Our own docs were corrected:
`FIRMWARE-FULL-MAP.md` (header + §10n), `PLAYBACK-DEEP-DIVE.md` §7,
`FIX-64MBPS-PLAYBACK.md` §3/§5/§6, `CODEC-ERROR-ROOT-CAUSE.md` §4/§5 headings,
and `HANDOVER-64MBPS-FIX-TO-CLAUDECODE.md`. §9b vs `SHORTGOP` is explicitly
clarified as **not** a contradiction (§9b holds under strict values-only;
SHORTGOP needs named exceptions). The `0x2000000` "ceiling" is downgraded to the
figure used in §13, with the hardware ceiling `[unknown]`. Items in
Claude Code-owned files (`KNOWLEDGE-MAP.md`, `PATCHES.md`, `TESTING.md`,
`BRICK-SAFETY.md`, `MAP.html`) were **not edited** per the coordination
agreement; exact lines and suggested wording are in
`docs/REQUEST-DOC-CORRECTIONS-TO-CLAUDECODE.md`.

## G. Existing patches that already sit on or over the rule boundary (Q6)

| ID | Level / gate | What it is | Rule relation | Tag |
|---|---|---|---|---|
| 1, 2, 9, 10, 20 | `Blocked`, `blocked: true` | Class C/D control-flow (opcode/branch/trampoline/NOP rewrites) | **Blocked by the patcher**, the automated encoding of §0/§2 | `[code]` |
| 26 | `Blocked`, `blocked: true` | Class B, 10 sites; would cut still-photo resolution to 2 MP | Blocked for a **feature/stills risk**, not for bricking | `[code]` |
| 32 | `Blocked`, `blocked: true` | `CMP #2`→`CMP #0` at `mem 0x208276` (`fo:0x1C8276`, `A8 24`→`A8 04`) | The canonical §2 violation: opcode/register preserved, branch selection changed; camera test showed 769 values (lossy) | `[code]`+`[camera]` |
| 48, 49 | `Rejected`, class `B*` | Gate retarget at `mem 0x232C90`, `0x232C9A`; emulator shows the gate flips | "changed bytes are Class B immediates, but the purpose is to change which branch is taken. Under BRICK-SAFETY.md §0 that is forbidden" — **not** `blocked: true`, so the DB does not enforce it | `[code]`+`[emulator]`+`[camera]` |
| 40 (shipped, camera-confirmed) | `Camera-Confirmed`, 18 Class-B sites | `0x20B7E2`/`0x20B842` change a gate's *return value*, so the caller takes a different path | `PATCHES.md` line 547 explicitly leaves "whether the effect fits BRICK-SAFETY.md §0" **undecided**; DB notes say "no opcode, register, compare-immediate, branch or boot bytes touched" but describe the gate's changed behaviour | `[code]`+`[camera]` (feature), `[unknown]` (rule verdict) |
| 94, 95 | `Rejected`, "B, rule exception"; **not** `blocked: true` | 12/14 `LDI:32` immediates incl. the three limit compares | **Explicitly approved user exception to §2** (#34); still selectable by the patcher, and both listed as builds in `verify-image.py`; camera-verdict `Rejected` | `[code]`+`[camera]` |

So: `level` encodes *confidence/verdict*, `blocked: true` encodes *"the patcher must refuse"*,
`blocks` encodes *mutual exclusion*, and the class letters live only in `docs/PATCHES.md`.
The only rule enforced in code is the `blocked` flag (plus MD5, orig-bytes, CRC, diff); the
§2 compare-immediate prohibition, the boot-block ban, the class checks and the "never
loosen" list are **conventions enforced by the DB's contents, documented reviews, and
people** `[code]` + `[inference]`.

# ITEMS 3 + exact bytes: playback acceptance fix, old clips kept (2026-12-27)

Agent C of 6. Read-only design + emulator. **Nothing was built, flashed, written to
an SD card, USB-read, committed or pushed. No existing file was modified; the only
repository file created is this one.** Harnesses/logs/artifacts only in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent3\`.

Tags: `[code]` (image bytes, disassembly, `Dfr`, patch DB, project tools),
`[emulator]` (harness run), `[camera]` (quoted camera observation from project
notes), `[doc claim]` (quoted project note), `[inference]` (never an answer),
`[unknown]` (+ the trace that would settle it), `[guess]` (none used).
No inferred cause or prediction is presented as an answer. Computed calls are
**not** used as proof of absence. `[emulator]` is never promoted to `[camera]`.

Baseline: decoded stock `...\decoded-d3200\b830104a.bin` (13,107,198 B,
crc16 = `0xAD8B`); BASE = `firmware/recovery/main24-hook-main-program.bin`
(13,107,200 B, MD5 `a16c0fcc6224b3322467eaaaa1429702`, CRC field `60 AD` at file
`0xC7FFFE`, patch 96 at `0x63D1A` = `C0F4`, hook at file `0x95C00`, vector
`0x9FFFC` = `00 0D 5C 00`). `mem = file_offset + 0x40000`; patch-DB
`file_offset` is block1-relative. Major disassembly
`...\d3200-b1-full.asm` (address column = mem, 8 hex digits).

---

## 0. Verified validator and the chosen free window `[code]`

`[code]` `Dfr` of the **proposed** validator bytes
(`agent3/validator.asm`, from `agent3/validator.bin`, cfg `validator.dfr.txt`,
`-i 0x0006FC62-0x0006FC80=0x0 -m ...=CODE -waddress -whexcode`):

```
0006FC62  CD8D           LDI:8   #0xD8,R13
0006FC64  0090           LD      @(R13,R9),R0        ; [file_info+0xD8] = group length
0006FC66  C18D           LDI:8   #0x18,R13
0006FC68  1080           ST      R0,@(R13,R8)         ; playback context +0x18
0006FC6A  A5A0           ADD2    #-0x06,R0            ; index = length - 6   (was A540)
0006FC6C  C19C           LDI:8   #0x19,R12            ; 25                  (was C13C)
0006FC6E  AAC0           CMP     R12,R0
0006FC70  F507           BNC:D   0x0006FC80           ; out of range -> error (unchanged)
0006FC72  8B0D           MOV     R0,R13               ; delay slot (unchanged)
0006FC74  9F8C 0055 7300 LDI:32  #0x00557300,R12      ; new table base (was 000D2C60)
0006FC7A  B42D           LSL     #2,R13
0006FC7C  00CC           LD      @(R13,R12),R12
0006FC7E  970C           JMP     @R12                 ; computed jump, unchanged opcode
```

`[code]` `BNC` = C==0 (project note: `FrInstructionSet.java:1822-1831`),
`CMP R12,R0` = `R0 - R12` with C = borrow, so `BNC:D` is taken for
`R0 >= 0x19` (index ≥ 25). Indices 0..24 = lengths 6..30.

`[code]` stock 19-word table `0xD2C60`-`0xD2CA8`: `0x0006FC9A` at indices
0, 3, 12, 18; `0x0006FC80` elsewhere. `0xD2CAC` is the adjacent 8-entry
in-use jump table used at `0x70DAA` (entries `0x70DB6`, `0x70DBA`, `0x70DBE`,
`0x70DC2`, `0x71060`, `0x71064`, `0x71068`, `0x7106C`). Stock table and its
neighbours are **untouched** by the chosen candidate.

`[code]` `Dfr` of the two dispatch targets (`agent3/targets.asm`):
```
0006FC80  9F84 000D 28F4 LDI:32 #0x000D28F4,R4      ; reject: log, R4=0xFF
0006FC86  9F8C 0019 7C28 LDI:32 #0x00197C28,R12
0006FC8C  971C           CALL    @R12
0006FC8E  CFF4           LDI:8   #0xFF,R4
0006FC90  9F8C 0006 FDC8 LDI:32 #0x0006FDC8,R12
0006FC96  9F0C           JMP:D   @R12
0006FC98  9784           EXTSB   R4
0006FC9A  CDCD           LDI:8   #0xDC,R13           ; valid: reads [R9+0xDC]
0006FC9C  0090           LD      @(R13,R9),R0
0006FC9E  C1CD           LDI:8   #0x1C,R13
0006FCA0  A800           CMP     #0x0,R0
0006FCA2  F210           BEQ:D   0x0006FCC4
0006FCA4  1080           ST      R0,@(R13,R8)
...
```

### 0.1 The new table home: file `0x517300` / mem `0x557300` `[code]`

Parent's decision, **independently re-verified here** against the BASE image:

| check | result |
|---|---|
| bytes `file 0x517300-0x517363` (`mem 0x557300-0x557363`) | 100 × `FF` in BASE **and** in stock `[code]` |
| enclosing `FF` run | file `0x517280-0x51C727`, mem `0x557280-0x55C727`, 21,672 B `[code]` |
| all 32-bit **BE words at every byte offset** of the whole 13,107,200 B image whose value lies in `0x557300-0x557363` | **0** `[code]` |
| static `LDI:32` byte pattern `9F 8x <imm32>` with immediate in that window (whole image) | **0** `[code]` |
| nearest word-valued reference below / above | `0x55708B` (0x275 below), `0x557BDD` (0x87A above) `[code]` — agrees with the parent |
| `Dfr` CODE sections (`tools/d3200-0104.dfr.txt`) covering it | **0**; nearest are `0x36DCD2-0x435E65` and `0x5665BC-0x5737E9` `[code]` |
| lines of `d3200-b1-full.asm` whose address lies in the window | **0** `[code]` |
| `preflash.py` PROTECTED (mem, end exclusive) `(0x40000,0x40E00)`, `(0xD4A38,0xD5C00)`, `(0xD5C2C,0xDFFFC)` | window **outside** all three; recomputed candidate diff has **0** dirty bytes in them `[code]` |
| hook `0xD5C00-0xD5C2B`, vector `0xDFFFC`, boot `0x40000-0x40DFD` (file `0-0xDFD`), resident `0xE0000-0xFFFFF` (file `0xA0000-0xBFFFF`) | **0** changed bytes in any `[code]` |

The parent's earlier `0xD7300` (file `0x97300`) is **not** used: it lies in
`preflash.py`'s protected `(0xD5C2C,0xDFFFC)` range and in the **same flash
sector as the hook** (`0xC0000-0xDFFFF`, sector `0x20000`, align
`AND #0xFFFE0000` at `0x80081C18-0x80081C1E`), which the main updater erases
first (`0x456504-0x45651E`, `R4=0xD0000`, `R5=0x10000`) and writes last
(`0x4565EC-0x4565FA`, `0x40000` len `0xA0000`); an interrupted step-2 flash
could therefore leave a partial hook / blank / partial vector with **no
recovery** (`RECOVERY-HOOK-DESIGN.md` §4 items 5, 15, 18). No justification
for that address is offered; a proven free place elsewhere was chosen.

### 0.2 Sector and erase/write passes for the chosen window `[code]`

- Sector size `0x20000` (128 KiB): `0x80081C04` (`ramcode.asm`) does
  `0x80081C18 LDI:32 #0xFFFE0000,R1`, `0x80081C1E AND R1,R0`,
  `0x80081C22 LDI:20 #0x20000,R0`, steps at `0x80081C44-0x80081C52`.
  `0x557300 & 0xFFFE0000 = 0x540000` → **sector `0x540000-0x55FFFF`**.
- **Main updater** (`d3200-b1-full.asm` lines 1105783-1105862): third erase
  `0x456538 LDI:32 #0x00100000,R4` / `0x45653E LDI:32 #0x00BC0000,R5`,
  `0x456544 CALL:D 0x0045619C`; bulk write `0x4565D2 LDI:32 #0x00100000,R4`,
  `0x4565D8 #0x900C0000,R5`, `0x4565DE #0x00BC0000,R6`,
  `0x4565E4 CALL 0x0045628A`. **Erase 3 / write 1** covers the window.
  Startup sector's last write is `0x4565EC-0x4565FA` (`0x40000` len `0xA0000`).
- **R830 restore** (`evidence/usb/ramcode.asm`): third erase `0x800816A0
  LDI:32 #0x00100000,R4`, `0x800816A6 #0x00BC0000,R5`,
  `0x800816B2 CALL @R12 ; 0x80081C04`; first write `0x800816BE
  LDI:32 #0x00100000,R4`, `0x800816C4 #0x80800000,R5`,
  `0x800816D6 SUB R0,R5` (→ `0x808C0000` = card offset `0xC0000`),
  `0x800816D8 #0x00BC0000,R6`, `0x800816E4 CALL @R12 ; 0x80081C5E` —
  card file offsets `0xC0000-0xC7FFFF`; our file `0x517300` is inside.
  Startup sector's last write is `0x800816F0-0x80081704` (`0x40000`, len
  `0xA0000`). `[code]` the window is written **before** that last write.
- `[code]` Consequences of the order **as byte/order facts only**: erasing the
  window's sector cannot erase the hook or the vector (their sector
  `0xC0000-0xDFFFF` is a different `0x20000` sector); the vector-word sector
  is erased first and written last by both writers (`0x456504` vs
  `0x4565EC`, `0x80081660` vs `0x800816F0`); a **completed** `R830` restore
  rewrites both the high sector (table) and the startup sector (the `0x6FC74`
  base constant), so a completed restore of a *stock* image reverts both sides
  together. `[code]` An interrupted restore of a stock image over a
  candidate-flashed camera could, by the proven order, leave the high sector
  erased/written (`0x557300` = `FF`) while the startup sector still holds the
  candidate's `LDI:32 #0x00557300,R12`; the vector sector is blank at that
  point (erased first, written last), so `[code]` the resident loader stays in
  control (reset path `0xE028E-0xE029C`). The **flash state after a power cut
  at any step is `[unknown]`** (no flash model, no
  camera power-cut run; `recovery-deep-study/4-buttonless-recovery.md:116-124`);
  `[camera]` a full restore through the loader succeeded, also after a battery
  pull mid-write (`RECOVERY-HOOK-PLAN.md` Results), but that is one observed
  sequence, not a proof for every cut point.

---

## 1. (a) Design options for the acceptance side

All addresses below are **mem** unless marked `file`; stock bytes = BASE bytes
at every site. `Dfr` outputs are in `agent3/*.asm`.

### Option (i) — replace index computation with new playback-only code that tests the length directly (trampoline + direct test)

`[code]` exact bytes (`agent3/trampoline-redirect.bin`, `directtest.bin`;
`trampoline-redirect.asm`, `directtest.asm` Dfr-verified):

| file | mem | stock | proposed | disassembly of proposed |
|---|---|---|---|---|
| `0x2FC6A-0x2FC71` | `0x6FC6A-0x6FC71` | `A540 C13C AAC0 F507` | `9F8C 0055 7400 970C` | `0x6FC6A 9F8C 0055 7400 LDI:32 #0x00557400,R12`; `0x6FC70 970C JMP @R12` |
| `0x517400-0x517427` (inside the same 21,672 B `FF` run) | `0x557400-0x557427` | 40 × `FF` | 40 bytes | see below |

`[code]` That 40-byte window is all `FF` in BASE, has 0 word-valued 32-bit BE
references and 0 `LDI:32` constants pointing into it, and is covered by no
`Dfr` CODE section — same census as §0.1 applied to `0x557400-0x557427`.

```
00557400  A860           CMP     #0x6,R0        0055740C  C18C       LDI:8 #0x18,R12
00557402  E20E           BEQ     0x00557420    0055740E  AAC0       CMP    R12,R0
00557404  A8C0           CMP     #0xC,R0        00557410  E207       BEQ    0x00557420
00557406  E20C           BEQ     0x00557420    00557412  C1EC       LDI:8 #0x1E,R12
00557408  A8F0           CMP     #0xF,R0        00557414  AAC0       CMP    R12,R0
0055740A  E20A           BEQ     0x00557420    00557416  E204       BEQ    0x00557420
00557418  9F8C 0006 FC80 LDI:32 #0x0006FC80,R12 ; -> reject
0055741E  970C           JMP     @R12
00557420  9F8C 0006 FC9A LDI:32 #0x0006FC9A,R12 ; -> valid
00557426  970C           JMP     @R12
```

- **Opcode/register/branch/computed-jump changes**: YES — `ADD2`, `LDI:8`,
  `CMP`, `BNC:D` at `0x6FC6A`–`0x6FC70` are *removed* (opcode changes,
  Class C); a new `LDI:32` + `JMP @R12` computed jump to new flash; five new
  `BEQ` branches and two computed `JMP @R12` in the new code. The delay slot
  `0x6FC72 MOV R0,R13` no longer runs on this path; `0x6FC72-0x6FC7E`
  becomes unreachable-from-`0x6FC62` dead bytes.
- `[emulator]` `agent3/options.log`: stock control 6 REJECT, 12/15/24/30
  VALID, 31 REJECT; option (i) 6 VALID, 8/31 REJECT, 12/15/24/30 VALID.
- **Playback-only**: `[code]` the patched instruction lies inside the
  validator function `0x6FAB8` (direct chain below); `[unknown]` whether any
  other path reaches `0x6FC72` or the new code — computed calls are not proof
  of absence.
- **Would have to be true on camera** `[unknown]`: that the 40 new bytes are
  actually programmed (they are in the R830/main-updater high write pass
  `[code]`), that the validator's `[file_info+0xD8]` reads 6, that no other
  consumer rejects 6, that the 3 MB buffers / decoder / audio path accept
  such a clip. Settle with an off-card GOP measurement + camera playback.

### Option (ii) — relocate/extend the jump table with a new base constant (**CHOSEN**)

Exact bytes and disassembly in §2. Opcode and register bytes unchanged; the
`ADD2` immediate changes a **computed jump-table index**, the `LDI:8`
immediate changes a **`CMP`/`BNC:D` outcome**, the `LDI:32` immediate changes
the **computed jump base**, and 25 new ROM words (100 bytes) are **jump-table
entries (branch targets)**. No branch instruction byte is modified. `[emulator]`
proof in §4. `[code]` old table `0xD2C60` and `0xD2CAC` untouched.

### Option (iii) — patch validator branch/index instructions **in place** (C2 SHORTGOP)

`[code]` exact bytes: `file 0x2FC6B 40→A0` (`A540→A5A0`),
`file 0x2FC6D 3C→9C` (`C13C→C19C`), `file 0x92C78` / `0x92C84`
(mem `0xD2C78` / `0xD2C84`) `00 06 FC 80 → 00 06 FC 9A`.
Base constant `0x6FC74` and `BNC:D` opcode stay stock; two immediates change
a computed index and a branch outcome; two ROM jump-table words change.

`[emulator]` `agent3/options.log` with the widened range: 6 VALID, 8 REJECT,
12/15/24 VALID, **30 NO STOP** — at `0x6FC7E`, `R0=0x18`, `R13=0x60`,
`R12=0x00071064`, i.e. index 24 reads `0xD2CC0` from the **in-use**
`0xD2CAC` table; 31 REJECT. With the range left at `0x13`, the project's
`Group6MinProof` result (`PLAYBACK-1080-GROUP6.md` §3.2 `[emulator]`) is
30 REJECT. **Old 30-frame clips are lost either way.** Would have to be true
on camera `[unknown]`: that a jump into `0x71064` is harmless (it is not
proven; `[camera]` nothing), and that no other consumer of the index breaks.
Not chosen.

### Option (iv) — change only the recording side, no acceptance change

`[code]` exact bytes: `file 0x23D17 C4→64` (mem `0x63D16` `C0C4→C064`), or
any other getter leaf; no validator/table byte changes. `[emulator]`
stock control rejects 6 at `0x6FC80`; `[code]` the stock table has valid
words only for 12/15/24/30. `[camera]` 64 Mbps 1080p GOPs are 4.18–4.51 MB
and stock refused a 3,953,857-byte GOP (exit 4, 0 frames sent);
`[code]` the four GOP buffers are 3 MB (`0x6E4C2` etc.).
So keeping a GOP length that playback accepts (≥12) at 64 Mbps keeps the
size blocker, and shortening to 6 gets the validator's reject. `[code]` +
`[emulator]` + `[camera]` this rules out the *validator* part of option (iv);
`[unknown]` whether `[file_info+0xD8]` could carry a different value for a
6-frame file (exact sample table used by `0x7B45A` is not established), and
whether another acceptance site exists. Settle by a recorded 6-frame clip's
`+0xD8` read over USB (only with the user's agreement) and a camera test.
Not chosen.

### Playback-only address census `[code]` / `[unknown]`

`[code]` validator chain of **direct** callers in `d3200-b1-full.asm`:
`0x6F54A CALL 0x0006FAB8` → `0x62314 LDI:32 #0x0006F4CE,R12` /
`0x6231A CALL:D @R12` → `0x6276A LDI:32 #0x000622A6,R12` /
`0x62770 CALL:D @R12` → handler `0x62742` (function prologue at
`0x62742-0x62746`). `[code]` the one 32-bit BE word equal to `0x62742` is
at file `0x8E8F8` (mem `0xCE8F8`), inside a 7-entry 0x40-byte-stride table
(`0xCE878`, `0xCE8B8`, `0xCE8F8`, `0xCE938`, `0xCE978`, `0xCE9B8`,
`0xCE9F8`); the record `0xCE8F0 = 00000001 00400403 00062742` is immediately
followed by the string `eMOVIE_IF_TYPE_PLAY_START` (and `0xCE8B8`'s record by
`eMOVIE_IF_TYPE_PLAY_FINALIZE`). `[code]` 0 static references to any changed
site or chain address in the disassembly lines of boot `0x40000-0x40DFD`,
startup-protected `0x40000-0x40E00`, kernel/task start `0x40DFE-0x40FFF`,
start-up loader `0x1977F8-0x197C31`, updater `0x197C32-0x199FFF`, writer
source `0x455AC4-0x456C23`, card/FAT `0x164DEC-0x16E500`, menu API
`0x212000-0x214000`, task-27 `0x100000-0x101000` (also independently in
agent 5's `context-census.log`).
`[unknown]` whether the handler is *only* reached from playback, whether
runtime/computed calls or data reads reach the changed bytes during boot,
menu, card handling or the updater; settle with a task-table/dispatch
reconstruction plus an emulator boot-to-menu run with the candidate bytes and
a camera power-on/menu test. Static direct-call census is not proof of
absence of computed calls.

---

## 2. (b) Smallest code-proven candidate set, exact bytes, CRC

**Chosen = option (ii)** (3 immediates + one new 25-word table, plus the
recording leaf for the second test build). No new *instructions* are needed;
the full proposed validator byte string was nonetheless `Dfr`-verified (§0),
as were the recording leaf and option (i)'s new code.

`[code]` Exact byte set (stock == BASE at every site):

| file offset | mem | stock/BASE | proposed | full disassembly / meaning |
|---|---|---|---|---|
| `0x23D17` | `0x63D17` | `C4` | `64` | whole halfword `0x63D16 C064` = `LDI:8 #0x06,R4` (`agent3/leaf.asm`). **Build 2 only.** |
| `0x2FC6B` | `0x6FC6B` | `40` | `A0` | `0x6FC6A A5A0` = `ADD2 #-0x06,R0` |
| `0x2FC6D` | `0x6FC6D` | `3C` | `9C` | `0x6FC6C C19C` = `LDI:8 #0x19,R12` |
| `0x2FC77-0x2FC79` | `0x6FC77-0x6FC79` | `0D 2C 60` | `55 73 00` | whole instruction `0x6FC74 9F8C 0055 7300` = `LDI:32 #0x00557300,R12` |
| `0x517300-0x517363` | `0x557300-0x557363` | 100 × `FF` | 25 BE words | `0x0006FC9A` at indices 0,6,9,18,24; `0x0006FC80` at all others. **ROM data, not code** (0 `Dfr` CODE sections cover it). |
| `0xC7FFFE-0xC7FFFF` | `0xCBFFFE-0xCBFFFF` | `60 AD` | build 1 `FB 50`; build 2 `3D 8D` | block1 CRC field |

`[code]` new table bytes (100 B), index = `(length - 6)`:
```
0006FC9A 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80 0006FC9A 0006FC80
0006FC80 0006FC9A 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80
0006FC80 0006FC80 0006FC9A 0006FC80 0006FC80 0006FC80 0006FC80 0006FC80
0006FC9A
```
`[code]` valid indices 0 (len 6), 6 (12), 9 (15), 18 (24), 24 (30).

**How control flow is redirected** `[code]`: index becomes `length-6`, range
`CMP` bound becomes 25, and the `LD @(R13,R12),R12` at `0x6FC7C` now reads
`0x557300 + 4*index` instead of `0xD2C60 + 4*index`; the unchanged
`JMP @R12` at `0x6FC7E` dispatches to `0x6FC9A` (valid) or `0x6FC80`
(log `0xD28F4`, `R4=0xFF`, `0x6FDC8`). Length 31 → index 25 → `BNC:D`
taken → `0x6FC80`. No byte of the old `0xD2C60` table, `0xD2CAC` table,
branch opcodes, registers, hook, vector or boot code changes.

**CRC implications computed on paper** `[code]` with
`tools/verify-image.py crc16` (CRC-16/CCITT, init 0, poly `0x1021`,
MSB-first, over decoded image **minus last 2 bytes**; verified
`binascii.crc_hqx(block[:-2],0)` used by `preflash.py` gives the same
`0x60AD` for BASE; stock `0xAD8B`):

| image | changed bytes vs BASE | CRC field | MD5 (in-memory variant only, no file written) |
|---|---|---|---|
| BASE | 0 | `60 AD` | `a16c0fcc6224b3322467eaaaa1429702` |
| **Build 1** (acceptance only) | 105 + 2 CRC = **107** | **`FB 50`** | `8f55d4d622035fa762d3a6530f1c8a45` |
| **Build 2** (Build 1 + `0x63D16`) | 106 + 2 CRC = **108** | **`3D 8D`** | `89a20ba54b7c09633a3052df96dcaa0b` |

`[code]` Parent's final set = Build 2: 106 changed bytes + 2 CRC = 108, CRC
`0x3D8D` — **confirmed**. `[code]` Hook (`0x95C00-0x95C2B`), vector
(`0x9FFFC`), boot (`0-0xDFD`), resident window (`0xA0000-0xBFFFF`) and all
three `preflash.py` PROTECTED ranges are byte-identical to BASE in both
builds; `preflash.py`'s hook/vector/CRC/protected checks therefore pass on
these byte sets (hook and CRC recomputation are normal build steps).

**FINAL changed byte ranges to allowlist** (file offsets, block1-relative):
```
Build 1: 0x2FC6B, 0x2FC6D, 0x2FC77-0x2FC79, 0x517300-0x517363, 0xC7FFFE-0xC7FFFF
Build 2: 0x23D17, 0x2FC6B, 0x2FC6D, 0x2FC77-0x2FC79, 0x517300-0x517363, 0xC7FFFE-0xC7FFFF
```
(mem: `0x6FC6B`, `0x6FC6D`, `0x6FC77-0x6FC79`, `0x557300-0x557363`,
`0xCBFFFE-0xCBFFFF`; plus `0x63D17` in Build 2.)

`[unknown]` interpretation note: the strict phrase "0xE0000 and up (file
`0xA0000` up)" is read, per the parent's decision, as the resident-code window
mem `0xE0000-0xFFFFF` (file `0xA0000-0xBFFFF`), which has **0** changed bytes.
All other changed bytes with file ≥ `0xA0000` are in the high main-program
range written by the standard updater/R830 passes (§0.2), including the CRC
field, which `preflash.py` **requires** to change. If the phrase was meant to
forbid *all* file offsets ≥ `0xA0000`, the design is impossible together with
`preflash.py`'s checksum check; what would settle it: an explicit owner
interpretation / the allowlist itself.

---

## 3. (4) Two-build split (one variable per test build)

`[code]` **Build 1 = playback acceptance only** (Claude Code's FIRST camera
test: old 12/15/24/30-frame clips must still play):
`0x2FC6B 40→A0`, `0x2FC6D 3C→9C`, `0x2FC77-79 0D2C60→557300`,
`0x517300-0x517363` FF→25 words, CRC `60AD→FB50`. **No `0x23D17` change**;
recording stays at BASE (patch 96 = 15 for 720p60; 1080p24 case 0 still 12).
`[emulator]` 12/15/24/30 all VALID, 6 VALID, 8/31 REJECT (`agent3/stock.log`,
`base.log`) — i.e. the *validator* path for old clips is unchanged in outcome.
`[unknown]` whether old clips still play on the camera (audio, other
consumers); settle by playing an existing old clip on Build 1.

`[code]` **Build 2 = Build 1 + ONE recording variable**: additionally
`0x23D17 C4→64` (`0x63D16 C0C4→C064`), CRC `FB50→3D8D`. Nothing else
differs. `[unknown]` whether the encoder then produces ~6-frame GOPs;
settle by measuring GOP sizes off-card, then playing that clip.

---

## 4. (c) Old-clip compatibility emulator proof (STOCK CONTROL FIRST) `[emulator]`

Harness: `%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent3\ExactBytesProof.java`
(compiled `.class` in the same directory), logs `stock.log`, `base.log`;
options log `options.log` from `OptionsProof.java`.

`[emulator]` Pattern: `DebuggableMemory(false)`, `loadFile(img, 0x40000, false)`,
`FrCPUState`, `Platform`/`MasterClock`, `FrEmulator`, `FrInterruptController`,
`BreakPointCondition`, `emu.onClockTick()`. Seeds: `INFO=0x9D381000`,
`OUT=0x9D382000`, `SP=0x9D390000`, `RP=STOP=0x9D380020`,
`R8=OUT`, `R9=INFO`, `PC=0x6FC62`, `[INFO+0xD8]` = group length;
breakpoints at `0x6FC80` (reject), `0x6FC9A` (valid), `0x6FC7E` (state dump);
200-tick limit. Memory mapped: `0x9D1E0000`, `0x9D260000`, `0x9D310000`,
`0x9D380000`, `0x9D970000`, `0x68000000`, `0x00D40000` with the sizes in the
harness (same as the project's `Group6Proof`). "Apply changes in memory" =
`mem.store8`/`mem.store32` on emulator RAM only; **no firmware file written**.

| length | STOCK control | BASE control | Build 1 (table `0x557300`) | Build 2 (+ leaf) |
|---|---|---|---|---|
| 6 | REJECT `0x6FC80` | REJECT | **VALID `0x6FC9A`** | **VALID** |
| 8 | REJECT | REJECT | REJECT | REJECT |
| 12 | VALID `0x6FC9A` | VALID | VALID | VALID |
| 15 | VALID | VALID | VALID | VALID |
| 24 | VALID | VALID | VALID | VALID |
| 30 | VALID | VALID | VALID | VALID |
| 31 | REJECT | REJECT | REJECT | REJECT |

`[emulator]` **Exact PCs / branches / index values** (dump at `0x6FC7E`,
before `JMP @R12`; `R0`=index, `R13`=4×index, `R12`=word read):

| length | stock/base | Build 1/2 (`0x6FC7E` state) | outcome |
|---|---|---|---|
| 6 | no table read; `BNC:D` at `0x6FC70` taken → `0x6FC80` | `R0=0`, `R13=0`, `R12=0006FC9A` | `0x6FC9A` |
| 8 | `BNC:D` taken (index −4 unsigned) → `0x6FC80` | `R0=2`, `R13=8`, `R12=0006FC80` | `0x6FC80` |
| 12 | `R0=0`, `R13=0`, `R12=0006FC9A` | `R0=6`, `R13=0x18`, `R12=0006FC9A` | `0x6FC9A` |
| 15 | `R0=3`, `R13=0xC`, `R12=0006FC9A` | `R0=9`, `R13=0x24`, `R12=0006FC9A` | `0x6FC9A` |
| 24 | `R0=0xC`, `R13=0x30`, `R12=0006FC9A` | `R0=0x12`, `R13=0x48`, `R12=0006FC9A` | `0x6FC9A` |
| 30 | `R0=0x12`, `R13=0x48`, `R12=0006FC9A` | `R0=0x18`, `R13=0x60`, `R12=0006FC9A` | `0x6FC9A` |
| 31 | `BNC:D` taken → `0x6FC80` | `BNC:D` taken (index 25 ≥ `0x19`) → `0x6FC80` | `0x6FC80` |

`[emulator]` Readback: `0x6FC74` bytes `9F8C 0055 7300`; all 25 table words
as listed in §2; Build 2 differs from Build 1 only by `mem.store8(0x63D17, 0x64)`,
which is outside the executed path, so the traces are identical.

`[emulator]` **Limits**: no REALOS scheduler, no external/software interrupts
(one synthetic dispatch only in other project harnesses), no real flash/SD,
no codec hardware, no DMA, no I/O-port model; synthetic `INFO`/`OUT`/stack;
200-tick limit (a "NO STOP" records only that neither breakpoint was reached).
These are facts about the **validator branch behaviour** of stock/base bytes
and in-memory candidate bytes under synthetic state, **not** camera behaviour.

`[unknown]` Whether old clips still play on the camera under either build,
whether a 6-frame clip has sound, whether any other group-length consumer
(`[R8+0x18]`), the 3 MB buffers (`0x70C82`/`0x70F56`/`0x71172`), audio
samples/chunk (`0x67736-0x67860`, `[R9+0xF0]`→`[R8+0x38]`), or H.264 level
4.1 reject it. Settle with the consumer census, a recorded clip's GOP sizes
and `[file_info+0xD8]` off-card, then a camera playback test (flash risk).

---

## 5. (d) Recording side: exact bytes, case proof, other frame rates, census

`[code]` Proposed (Build 2 only): **file `0x23D17 C4→64`**, i.e. mem
`0x63D16 C0C4→C064`, `Dfr`-verified `LDI:8 #0x06,R4`
(`agent3/leaf.asm`). Opcode (`C0`) and register nibble (`R4`) unchanged;
only the `LDI:8` immediate half changes (`#12` → `#6`). It is a Class B value
immediate with no branch/opcode/register-byte change — but the value is
**read by the firmware**, so a bad value is not demonstrably harmless.

`[code]` Which case it is, by disassembly of the getter `0x63D02`:
```
00063D02  A874           CMP     #0x7,R4
00063D04  F515           BNC:D   0x00063D30
00063D06  8B4D           MOV     R4,R13
00063D08  9F8C 000C FC84 LDI:32  #0x000CFC84,R12
00063D0E  B42D           LSL     #2,R13
00063D10  00CC           LD      @(R13,R12),R12
00063D12  970C           JMP     @R12
00063D14  F00E           BRA:D   0x00063D32
00063D16  C0C4           LDI:8   #0x0C,R4      ; <-- proposed site (delay slot)
```
`[code]` table `0xCFC84` (file `0x8FC84`), 8 BE words:
`00063D14, 00063D18, 00063D1C, 00063D20, 00063D2C, 00063D24, 00063D28,
00063D46`. So **case 0 (`R4==0` → index 0 → `0x63D14` → delay slot
`0x63D16`) is the leaf being changed**, case 1 (`0x63D18` → `0x63D1A`) is
patch 96's leaf, cases 2/3 → `0x63D1E`/`0x63D22`, case 4 → `0x63D2E`,
case 5 → `0x63D26`, case 6 → `0x63D2A`, case 7 → `0x63D48`, default
`0x63D30`.

`[code]` **Which capture mode selects case 0 is `[unknown]`** — disassembly
proves only the case index. `[doc claim]` `KNOWLEDGE-MAP.md:209` lists
"24p 12, 60p 30, 30p 15, 50p 24, 25p 12" as a working note; `[camera]` +
`[code]` `GOP720` (patch 96 at case 1's `0x63D1A` = 15) proves case 1 is the
720p60 path (`DSC_1595`, 15 frames/group, 2,095,842 B, plays with sound).
**Trace that would settle case 0**: the four direct callers
`0x63FDE`, `0x641AA`, `0x64A64`/`0x64A6A`, `0x6CB7E`/`0x6CB84` pass `R4`
from a mode index held at `[R8+0x14]` (`0x63FF4`, `0x641C2`, `0x64A3A`,
`0x6CA28`); reconstruct the capture-mode → index mapping, or record on the
camera and read `[0x9D28A53C]` (whose writer is also `[unknown]`:
`0x64A3A`/`0x64A70`, `0x64A8A`, `0x6999E`, `0x65812`).

`[code]` **Other frame rates**: only case 0's returned value changes; cases
1–7 and the default keep their BASE immediates (`0x63D1A` = `C0F4` =
15 from patch 96; `0x63D1E`/`0x63D22` = 15; `0x63D26` = 24; `0x63D2A`,
`0x63D2E`, `0x63D30` = 12; case 7 = 0). The second getter `0x63D34`
(table `0xCFCA0`) is untouched. `[unknown]` whether the encoder honours 6,
whether the produced GOP fits the 3 MB buffer, and whether the file's
`[file_info+0xD8]` then reads 6; settle by recording, off-card GOP-size
measurement, and a camera playback test.

`[code]` **Cannot affect boot/menu/updater code paths, by address census**:
the only changed byte is file `0x23D17` / mem `0x63D17`, inside the getter
function `0x63D02` (`Dfr` CODE range `0x40DFE-0x8C645`). It is outside
`preflash.py` PROTECTED `(0x40000,0x40E00)` (file `0-0xE00`), boot
`0x40000-0x40DFD`, updater `0x197C32-0x199FFF`, writer source
`0x455AC4-0x456C23`, card/FAT `0x164DEC-0x16E500`, menu API
`0x212000-0x214000`; 0 static references to `0x63D16`/`0x63D17` (direct
branch/call, `LDI` immediate, or 32-bit BE word) exist in the whole image
(also agent 5's `census.log` R01); the getter's 4 known callers are the
recorder paths listed above. `[unknown]` computed calls / runtime data reads
into that byte during boot, menu, card handling or updater; settle with a
runtime reachability census + emulator boot-to-menu run + camera test.

---

## 6. (e) Every program-flow / opcode / branch / jump-table change, named with its risk

| # | change (address) | class / effect | named risk |
|---|---|---|---|
| 1 | `0x6FC6A A540→A5A0` (file `0x2FC6B`) | Class B immediate, but changes a **computed jump-table index**; control-flow effect | Wrong index → jump to data / unrelated code; main program may not start to the menu. No recovery for a fault in the **hook region**, the vector word or resident code; the recovery hook covers a bad main program **only while the hook itself still runs** (`BRICK-SAFETY.md` Update 2026-12-27; `[camera]` full restore worked). Playback-only scope is `[code]`-census supported, exclusivity `[unknown]`. |
| 2 | `0x6FC6C C13C→C19C` (file `0x2FC6D`) | Class B immediate, but changes the **`CMP R12,R0; BNC:D` outcome** (Class C by project rules) | Same as 1; `[emulator]` with the stock base constant the widened range makes index 24 read `0xD2CC0` (`0x00071064`) from the in-use `0xD2CAC` table — this is precisely why the table was relocated. |
| 3 | `0x6FC74 9F8C 000D 2C60 → 9F8C 0055 7300` (file `0x2FC77-79`) | Class B immediate, changes the **computed jump base** of `JMP @R12` at `0x6FC7E` | If the new table bytes are not programmed, `JMP` executes `0xFFFFFFFF` / blank flash. Sector `0x540000-0x55FFFF` is erased in pass 3 and written in pass 1 of both writers (`[code]`); flash state after a cut is `[unknown]`. |
| 4 | 100 new ROM bytes at `0x557300-0x557363` | **Jump-table entries = branch targets** (Class A data, Class C effect) | Redirects the validator's dispatch; a wrong word sends `0x6FC7E` to arbitrary code. `[code]` 0 word-valued references into the window, 0 `Dfr` sections, all `FF`; `[unknown]` computed/runtime references to that sector. |
| 5 | `0x6FC80`/`0x6FC9A` targets | **Unchanged** (no branch opcode, condition, displacement, register or opcode byte in the chosen build) | — |
| 6 | `0x63D16 C0C4→C064` (file `0x23D17`) | Class B **value** immediate only (no opcode/register/branch byte) | Changes a value read by the recorder; a bad value could affect start-up/menu/card/updater if read there (census says no static reference, `[unknown]` runtime). `[code]` recovery hook covers a bad main program while the hook runs. |
| 7 | CRC field `0xC7FFFE` (`60AD→FB50` / `3D8D`) | Normal build step, required by `preflash.py` | `[unknown]` whether the camera checks the CRC at boot (it is checked at update per project notes); a stale CRC may be rejected at update. |
| 8 | Option (i) trampoline `0x6FC6A-0x6FC71` + code `0x557400` | Opcode removals, new `JMP @R12`, 7 new branches, dead bytes `0x6FC72-0x6FC7E` | Highest risk of the options: inserted code + computed jump into new flash; `[unknown]` other paths into `0x6FC72`. **Not chosen.** |
| 9 | Option (iii) in-place words `0xD2C78`/`0xD2C84` + widened range | Jump-table word + branch-outcome changes | `[emulator]` **loss of old 30-frame clips** (NO STOP at `0x71064`); rejected. |

`[code]` + `[camera]` recovery facts: hook (patch 100, 44 bytes at
`0xD5C00`, `0xDFFFC → 0x000D5C00`) is intact and must remain intact in every
later build; step 3 (1-byte `R830` file → no erase) and step 4 (full restore,
also after a battery pull mid-write) passed on camera. The plan's "Not
covered": a wrong addition, a later bug that breaks the addition or runs
before it, and a stock update. `[code]` no change in this design touches
`0xD5C00-0xD5C2B`, `0xDFFFC`, boot, or the resident window.

---

## 7. (f) Explicit `[unknown]` list by address + settling traces

| address / topic | `[unknown]` | trace that would settle it |
|---|---|---|
| `0x63D16`, `[0x9D28A53C]` | which capture mode is case 0; whether the encoder honours 6 and writes `[file_info+0xD8]=6` | mode-index → case mapping at the 4 callers (`[R8+0x14]` at `0x63FF4`, `0x641C2`, `0x64A3A`, `0x6CA28`); record a clip, measure `stsz` GOP sizes off-card, USB-read `+0xD8` (with user agreement) |
| `0x557300-0x557363`, `0x6FC74` | that the camera's updater/R830 programs exactly those bytes and that no runtime/computed reference uses the sector | flash model / read-back of the sector after one update; full dispatch & data-reference census; `[code]` order of passes is proven, flash state after a cut is not |
| `0x6FC62`, `0x6FAB8`, `0x62742`, `0xCE8F8` | validator reached **only** in playback; no boot/menu/card/updater reachability | task-table reconstruction for the 7-entry `0xCE878` table; emulator boot-to-menu with candidate bytes; camera power-on/menu test |
| `0x6FC9A`, `0x6FDC8`, `[R8+0x18]` | other consumers of group length; 3 MB checks `0x70C82`/`0x70F56`/`0x71172`; codec speed, H.264 level 4.1 | consumer census (`LDI:8 #0x18,R13` in `0x67000-0x74000`), reader tables, camera playback of 12/15/24/30 old clips (Build 1) and of a 6-frame clip (Build 2) |
| `0x67736-0x67860`, `[R9+0xF0]`→`[R8+0x38]` | sound for a 6-frame clip | `[camera]` test; `[camera]` `GOP720` (15-frame) played with sound, so the audio-count reading is not a reliable predictor |
| whole image | whether the camera checks block CRCs at boot; exact effect of an interrupted flash at each `0x456504-0x4565FA`/`0x80081660-0x80081704` step | flash model with power-cut at each step, SoC manual, camera test with flash risk |
| preflash wording | whether "0xE0000 and up (file 0xA0000 up)" forbids *all* higher file offsets (would also forbid the CRC field) | explicit owner interpretation / the allowlist |

`[code]` + `[emulator]` + `[doc claim]`: **Nothing was built.** No firmware
file, SD card, flash, USB, commit or push; only this document and harnesses
under `%LOCALAPPDATA%\Temp\opencode\playback-fix\agent3\`.

---

## Tagged summary (≤300 words)

`[code]` Stock validator `0x6FC62` uses `ADD2 #-0x0C`, bound `0x13`,
base `0xD2C60`, 19 words valid at 12/15/24/30; `0xD2CAC` is in use.
`[code]` Chosen fix = option (ii): `0x6FC6A A540→A5A0`,
`0x6FC6C C13C→C19C`, `0x6FC74 9F8C 000D2C60→9F8C 00557300`, and a 25-word
table at file `0x517300` (mem `0x557300`) with `0x0006FC9A` at indices
0,6,9,18,24. All bytes were `Dfr`-disassembled; opcode/register/branch bytes
unchanged; only immediates, one computed-jump base and ROM jump-table words
change. `[code]` 100 bytes all `FF`, 0 word-valued references, 0 `LDI:32`
constants, 0 `Dfr` sections, outside all `preflash.py` PROTECTED ranges and
the hook/vector/boot/resident windows, in sector `0x540000-0x55FFFF`
(R830/main-updater erase 3, write 1; startup sector written last).
`[emulator]` Stock control first, then BASE, Build 1 and Build 2: 6 now
VALID `0x6FC9A`; 12/15/24/30 all VALID; 8/31 REJECT; exact PCs, indices and
`JMP @R12` targets reported. `[code]` CRC (`tools/verify-image.py crc16`):
BASE `60AD`, Build 1 `FB50`, Build 2 `3D8D`; final allowlist ranges in §2.
`[code]` Two-build split: Build 1 acceptance only, Build 2 adds
`0x23D17 C4→64` (`0x63D16` case 0, `Dfr`-verified `LDI:8 #6,R4`);
patch 96's 720p60 case and all other cases unchanged. `[camera]` 720p60
15-frame chunks play with sound; 64 Mbps 1080p GOPs are 4.18–4.51 MB;
stock refused 3,953,857 B. `[camera]` Recovery hook + full loader restore
work, covering a bad main program while the hook runs — not a fault in the
hook region. `[unknown]` camera playback of old and 6-frame clips, encoder
response, other consumers, audio, flash state after a power cut, and the
exact preflash wording; each has a settling trace in §7. `[emulator]`/`[code]`
results are never camera claims. **Nothing was built.**

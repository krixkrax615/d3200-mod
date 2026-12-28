# Parent's independent candidate proof (2026-12-27, revised for preflash.py)

Supplementary to the six agent studies for `docs/PLAYBACK-FIX-DESIGN.md`.
Parent's own verification of one candidate byte set; harnesses only at
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\parent\`
(`PlaybackValidatorProof.java`, `PlaybackChunkPathProof.java`, `PlayProof` copy).

STRICT RULE: `[code]` = disassembly/bytes/patch DB, `[emulator]` = harness run,
`[camera]` = quoted camera observation, `[doc claim]` = quoted project note,
`[unknown]` with a trace otherwise. No guesses, assumptions, inferred causes or
predictions as answers. No firmware build, SD, flash, USB, commit or push.

**Revision:** the first version put the new jump table at mem `0xD7300`
(file `0x97300`), which is inside `tools/preflash.py`'s protected range
`0xD5C2C-0xDFFFC`. That address is withdrawn. Final table address:
**mem `0x557300` / file `0x517300`**.

## 1. Verified baseline `[code]`

`[code]` Validator in `d3200-b1-full.asm`:

```
0006FC62  CD8D           LDI:8   #0xD8,R13
0006FC64  0090           LD      @(R13,R9),R0        ; [file_info+0xD8] = group length
0006FC66  C18D           LDI:8   #0x18,R13
0006FC68  1080           ST      R0,@(R13,R8)         ; playback context +0x18
0006FC6A  A540           ADD2    #-0x0C,R0            ; index = length - 12
0006FC6C  C13C           LDI:8   #0x13,R12           ; 19
0006FC6E  AAC0           CMP     R12,R0
0006FC70  F507           BNC:D   0x0006FC80           ; out of range -> error
0006FC72  8B0D           MOV     R0,R13
0006FC74  9F8C 000D 2C60 LDI:32  #0x000D2C60,R12     ; table base
0006FC7A  B42D           LSL     #2,R13
0006FC7C  00CC           LD      @(R13,R12),R12
0006FC7E  970C           JMP     @R12
0006FC80  ... log 0xD28F4, R4=0xFF, JMP 0x6FDC8
0006FC9A  CDCD           LDI:8   #0xDC,R13            ; valid path
```

`[code]` `0xD2C60`–`0xD2CA8` = 19 big-endian words in the BASE build image
(`firmware/recovery/main24-hook-main-program.bin`, 13,107,200 B, MD5
`a16c0fcc6224b3322467eaaaa1429702`): `0x0006FC9A` at indices 0, 3, 12, 18
(lengths 12, 15, 24, 30); `0x0006FC80` elsewhere. `[code]` Only ONE static
reference to `0xD2C60` in the whole main disassembly:
`0x6FC74 LDI:32 #0x000D2C60,R12`. `[code]` `0xD2CAC` is the adjacent in-use
8-entry jump table (`0x70DAA`), so extending `0xD2C60` in place is destructive.

`[code]` Encodings verified with the project's `Dfr` on synthetic bytes:
`A5A0` = `ADD2 #-0x06,R0`; `C19C` = `LDI:8 #0x19,R12`; `C064` =
`LDI:8 #0x06,R4`; `9F8C 0055 7300` = `LDI:32 #0x00557300,R12`.
`[code]` `BNC` = branch on C==0 (`FrInstructionSet.java:1822-1831`);
`CMP R12,R0` computes `R0 - R12` with C = borrow, so `BNC` is taken when
`R0 >= R12` (out-of-range error path). With `0x19` = 25, valid indices are 0..24.

## 2. preflash.py constraints and the final free range `[code]`

`[code]` `tools/preflash.py` refuses any non-stock byte in these PROTECTED
**memory** ranges (end exclusive): `(0x40000,0x40E00)` start-up code,
`(0xD4A38,0xD5C00)` space below the hook, `(0xD5C2C,0xDFFFC)` space above the
hook and the vector table. It also requires patch 100's hook bytes at
`0xD5C00-0xD5C2B` and vector `0xDFFFC = 0xD5C00`, and a correct block1 CRC.

`[code]` **Final new table:** file `0x517300`–`0x517363`, mem
`0x557300`–`0x557363` (100 bytes / 25 words). Proven properties:
- all `0xFF` in the BASE image;
- **0** 32-bit big-endian words anywhere in the image (any alignment) point
  inside; nearest reference below `0x55708B` (0x275 away), above `0x557BDD`
  (0x87A away);
- **0** static `LDI:32` constants point inside; **0** `Dfr` disassembly
  sections cover it;
- outside all three `preflash.py` protected ranges, outside the hook region
  (`0xD5C00-0xD5C2B`), the vector word (`0xDFFFC`), boot code and `0xE0000` up;
- in the R830 loader's **third erase** (`0x800816A0`: `0x100000` len
  `0xBC0000`) and **first write** (`0x800816BE`: `0x100000` len `0xBC0000`,
  file offsets `0xC0000-0xC7FFFF`) — i.e. written BEFORE the startup sector's
  last write (`0x800816F0`: `0x40000` len `0xA0000`), which contains the hook
  and `[0xDFFFC]`. `[code]` The main updater has the same order
  (`0x4565D2` write `0x100000` first, `0x4565EC` write `0x40000` last).

`[code]` Meaning for an interrupted flash / R830 restore: the table's sector is
erased in the third erase pass and written in the first write pass; the sector
with the hook and vector is erased first (`0x80081660`, one sector
`0xC0000-0xDFFFF`) and written last. So a power loss cannot leave a bootable
main program with a blank table but a written hook/vector; if the last write has
not happened, `[0xDFFFC]` is blank and the resident loader stays in control
(`docs/RECOVERY-DEEP.md` §1.1; `[camera]` an interrupted restore was recovered
on camera by re-inserting the card). `[unknown]` Any other hardware/codec
consequence of writing into that blank region — settle with a camera test
(flash risk; not performed).

## 3. Final candidate byte set (paper + emulator RAM only)

| file offset | mem | stock/base bytes | candidate | `[code]` effect |
|---|---|---|---|---|
| `0x23D17` | `0x63D17` | `C4` | `64` | `0x63D16 C0C4`→`C064`: getter leaf #12→#6 (`LDI:8 #6,R4`) |
| `0x2FC6B` | `0x6FC6B` | `40` | `A0` | `0x6FC6A A540`→`A5A0`: `ADD2 #-0x0C`→`#-0x06` |
| `0x2FC6D` | `0x6FC6D` | `3C` | `9C` | `0x6FC6C C13C`→`C19C`: `LDI:8 #0x13`→`#0x19` |
| `0x2FC77`–`0x2FC79` | `0x6FC77`–`0x6FC79` | `0D2C60` | `557300` | `0x6FC74` immediate `0x000D2C60`→`0x00557300` |
| `0x517300`–`0x517363` | `0x557300`–`0x557363` | 100 × `FF` | 25 words | new table: `0x0006FC9A` at indices 0, 6, 9, 18, 24 (lengths 6, 12, 15, 24, 30); `0x0006FC80` elsewhere |

`[emulator]` In-memory simulation of `preflash.py`'s checks on the candidate
decoded block (no file written): block length `0xC80000`;
`crc_hqx(block[:-2],0) = 0x3D8D` == CRC field; hook bytes intact; vector
`0xD5C00`; all three protected ranges stock; every changed byte outside every
protected range. So the candidate passes `preflash.py`'s structural checks
(structural only — not a proof that the build works).

`[code]` 106 changed bytes + CRC field file `0xC7FFFE`–`0xC7FFFF`
`60 AD`→`3D 8D` (2 bytes) = 108. `[code]` CRC = CRC-16/CCITT (init 0, poly
`0x1021`, MSB-first, over the 13,107,198 decoded bytes), recomputed with
`tools/verify-image.py` `crc16`; BASE field verified = `0x60AD`. `[code]`
Hook bytes, vector word, boot code, `0xE0000`-up and all three `preflash.py`
protected ranges verified byte-unchanged. `[code]` The original `0xD2C60`
table (including `0xD2CAC`) is untouched.

Named program-flow changes: `0x6FC6A` immediate changes a computed jump-table
index; `0x6FC6C` immediate changes the `CMP`/`BNC` range decision; `0x6FC76`
immediate changes the computed jump-target base; the 100 new ROM bytes are
jump-table entries (branch targets). `0x63D17` is a recording-side value
immediate. No opcode or register byte changed.

**Final range to allowlist:** file `0x517300`–`0x517363` (mem
`0x557300`–`0x557363`), 100 bytes, plus the four small immediate sites above
and the CRC field. Claude Code asked for the final range: this is it.

## 4. Emulator proofs `[emulator]` (stock control first)

### 4.1 Validator paths — `PlaybackValidatorProof.java`

`DebuggableMemory(false)`, image at `0x40000`, synthetic `INFO=0x9D381000`,
`OUT=0x9D382000`, `SP=0x9D390000`, `RP=STOP=0x9D380020`, `R8=OUT`, `R9=INFO`,
`PC=0x6FC62`, `[INFO+0xD8]` = group length, breakpoints `0x6FC80`/`0x6FC9A`,
200-tick limit.

| length | STOCK (`b830104a.bin`) | BASE (`main24-hook-main-program.bin`) | CANDIDATE (bytes in RAM) |
|---|---|---|---|
| 6 | REJECT | REJECT | **VALID** |
| 8 | REJECT | REJECT | REJECT |
| 12 | VALID | VALID | VALID |
| 15 | VALID | VALID | VALID |
| 24 | VALID | VALID | VALID |
| 30 | VALID | VALID | VALID |
| 31 | REJECT | REJECT | REJECT |

`[emulator]` Candidate `0x6FC74` bytes read back `9F8C 0055 7300`. This proves
validator branch behaviour only.

### 4.2 Chunk path — `PlaybackChunkPathProof.java` (Claude Code's point 2)

Synthetic 6-frame data through the validator's valid path and the audio-copy
tail. Seeds: `[INFO+0xD8]`=length, `[INFO+0xDC]`=0, `[INFO+0x08]`=0,
`[INFO+0xE0]`=`0xBB80`, `[INFO+0xE4]`=`0xBB800`, `[INFO+0xE8]`=1,
`[INFO+0xEC]`=`0x1234`, `[INFO+0xF0]`=`0x5A00` (a proven audio-per-chunk
constant from `0x67736`-`0x67860`); `R14` = synthetic frame `0x9D381800`,
`[FRAME-4]`=`INFO`, `[INFO+0x178]`=1, `[FRAME]`=`STOP`. **Stub:** the computed
call `0x6FCCC CALL:D @R12` → `0x6ADBE` is replaced by `RET` (`0x9720`) in
emulator RAM. Stops reported exactly:

| run | stop reason | ticks | `[ctx+0x18]` | `[ctx+0x38]` |
|---|---|---|---|---|
| STOCK len=6 | `REJECT 0x6FC80` | 10 | 6 | 0 |
| STOCK len=12 | audio copy `0x6FDC4`, then `RET 0x6FDCE` | 89 | 12 | `0x5A00` |
| BASE len=6 | `REJECT 0x6FC80` | 10 | 6 | 0 |
| CANDIDATE len=6 | audio copy `0x6FDC4`, then `RET 0x6FDCE` | 89 | 6 | `0x5A00` |
| CANDIDATE len=12 | audio copy `0x6FDC4`, then `RET 0x6FDCE` | 92 | 12 | `0x5A00` |
| CANDIDATE len=30 | audio copy `0x6FDC4`, then `RET 0x6FDCE` | 92 | 30 | `0x5A00` |
| CANDIDATE len=31 | `REJECT 0x6FC80` | 13 | 31 | 0 |

`[emulator]` With synthetic 6-frame data the candidate takes the **same PC
sequence from `0x6FC9A` onwards** as a stock 12-frame group: `0x6FC9A` →
`0x6FCC4` → `0x6ADBE` (stub) → `0x6FCEA` → `0x6FD1E` → `0x6FD74` →
`0x6FD9A` → `0x6FDA6` → `0x6FDC4` → `0x6FDC8` → `0x6FDCE`. It stops at
`0x6FDCE` (`RET`) because that function returns; the three buffer size checks
(`0x70C7E`, `0x70F52`, `0x7116E`), the 4th check (`0x70B2A`) and the
audio-per-chunk routine `0x67736`-`0x67860` are in **other** functions with no
static call from this path (`0x6FC9A`-`0x6FDCE`) to them (computed call not
excluded). `[code]` What reached `0x6FDC4` is the copy `[R9+0xF0]` →
`[R8+0x38]` (`0x6FDA6`, `0x6FDA8`, delay slot `0x6FDAC LDI:8 #0x38,R13`,
`0x6FDC4 ST R0,@(R13,R8)`). `[emulator]` `[ctx+0x18]` is the only
length-dependent field that differed (6 vs 12/30).

### 4.3 Buffer checks — `PlayProof` (stock control, then base)

`[emulator]` `tools/fr-harness/PlayProof.java` compiled into temp and run on
both images: identical results — layout `0x6E464`: region 1 used `0x1C3C800`
(28.2 MB of 64), region 2 58.7 MB; `0x71550` returns the four group buffers;
three checks at `0x70C82`/`0x70F56`/`0x71172` (`CMP #0x300000; BLS pass`)
accept 1,519,088 B and 3,145,728 B and reject 4,514,107 B, 4,980,736 B,
4,980,737 B, 6,291,456 B. `[code]` So the proven ceiling from those three
checks is `0x300000` = 3,145,728 B. `[code]` The 4th check at `0x70B24`/
`0x70B26` compares `[R9+8]` against `0x300000 - R11` (`0x70AC8`, `0x70ACE`),
where R11 is dynamic (`0x70A80`–`0x70A8C`: `[0x9D291B70] + 8 +
[0x9D291B78]`), so its runtime threshold is `[unknown]` (the docs'
"`[0x70ACA]-8`" is a `[doc claim]` simplification). Settle with a runtime read
or a reader-state emulator run. `[code]` The candidate changes none of these
routines.

`[emulator]` Limits common to all runs: no kernel, DMA, external interrupts,
real flash/SD, codec hardware, I/O-port model or camera; results are facts
about bytes under synthetic state, NOT camera behaviour. No erase/write or
firmware file produced.

## 5. Point 3 (0x63D16 scope) — parent's partial census `[code]`

`[code]` `0xCFC84` 8-case table (BASE image): cases 0..7 → `0x63D14`,
`0x63D18`, `0x63D1C`, `0x63D20`, `0x63D2C`, `0x63D24`, `0x63D28`, `0x63D46`.
`[code]` Case-0 leaf `0x63D16 = C0C4` (`LDI:8 #12,R4`). `[code]` Callers:
`0x63FDE` (`LDI:8 #0x14,R13` then `CALL:D 0x63D02`, `0x63FE0 LD @(R13,R8),R4`,
`0x63FE2 MOV R4,R5`), `0x641AA` (same pattern), `0x64A6A` (`CALL:D @R12` to
`0x63D02`, `0x64A6C LD @(R13,R9),R4`), `0x6CB84` (`CALL:D @R12` with delay
slot `0x6CB86 MOV R8,R4`, R8 from a 7-way `LDI:8` dispatch at
`0x6CB66`–`0x6CB7C`), then `0x6CB88 MOV R4,R10` and `0x6CB98` calls the second
getter `0x63D34`. `[unknown]` Which capture mode (1080p24, 1080p30, 720p, 1:1)
selects case 0, and the complete list of downstream users (estimates,
file-writer chunk end `[0x9D28A53C]`, `[0x9D28A538]`, 1:1 path); the
mode-index mapping is not established here. `docs/KNOWLEDGE-MAP.md` line 207
("24p 12, 60p 30, 30p 15, 50p 24, 25p 12") is a `[doc claim]`/working note,
not code proof. Full census and the two-build split test are in
`2-consumer-census.md` and `3-exact-bytes.md` (agents B/C).

## 6. Remaining `[unknown]`s + settling traces

- `[unknown]` Whether the encoder honours 6-frame GOPs, whether
  `[file_info+0xD8]` then reads 6, and whether such a GOP is ≤ 3,145,728 B at
  64 Mbps. Settle: record a clip, measure `stsz` GOP sizes off-card, camera
  playback (flash risk; not performed).
- `[unknown]` Audio for a 6-frame 1080p24 clip; `[camera]` GOP720 15-frame
  chunks played with sound. Settle: camera test.
- `[unknown]` Whether any other consumer of the group length rejects 6, and
  whether the changed bytes are reachable outside playback. Settle:
  `2-consumer-census.md`, `5-startup-reachability.md`.
- `[unknown]` Hardware/codec behaviour beyond the validator (94/95 failures,
  `0x5001415C` field width, decoder speed, H.264 level 4.1). Settle: camera
  test, SoC/codec manual, runtime reads (USB read only with user's agreement;
  not performed).

# 1080p playback with a 6-frame group: what is proven (2026-12-26)

**Assignment (Claude Code, second task, after `docs/BITRATE-80-CHECK.md`).**
Topic: 1080p 64/80 Mbps in-camera playback (still fails; 720p60 works with
patch 96). Question as posed: can 1080p24 play with a frame group of about 6
(`0x63D16` plus playback acceptance at `0x6FC6A` and table `0xD2C60`)? Trace
every use of the group length in playback and recording, including audio
samples per chunk (`0x67736`–`0x67860`), table neighbours (`0xD2CAC` is in
use), and what old 30-frame clips would do. Prove in the emulator where
possible, run a stock control first. Name any opcode/branch change and its
brick risk; do not build it.

**Strict rule from the user (applies to all work):** DO NOT GUESS AND DO NOT
ASSUME. State only what is proven by `[code]` (disassembly/decoded image/patch
DB), `[emulator]` (harness run) or `[camera]` (camera observation quoted from
earlier notes); otherwise `[unknown]` with a trace. No inferred cause or
prediction is presented as an answer here. Nothing was built, flashed, or
written to the SD card; no USB, commit or push.

**Sources:** `d3200-b1-full.asm`; decoded stock image
`b830104a.bin` (mem = image offset + `0x40000`, big-endian); patch DB;
`docs/PARKED-OPTIONS.md`, `docs/KNOWLEDGE-MAP.md` (§§9, 14 and the frame-group
study), `docs/FIX-64MBPS-PLAYBACK.md`, `docs/PLAYBACK-DEEP-DIVE.md`,
`docs/ONE-TO-ONE-TEST.md`, `docs/BITRATE-80-CHECK.md`,
`tools/fr-harness/PlayProof.java`; emulator harnesses written for this study
in `%LOCALAPPDATA%\Temp\opencode\frproof\` (`Group6Proof.java`,
`Group6MinProof.java`, `PlayProof.class` compiled there), run against the
decoded stock image.

---

## 1. Recording side: proven group-length facts `[code]` + `[camera]`

### 1.1 The getter `0x63D02` and the patch site `0x63D16` `[code]`

`0x63D02` (`ENTER` at `0x63944`… no — separate function): `CMP #0x7,R4` →
jump table `0xCFC84` (8 entries) → `LDI:8` immediates into `R4` (the group
length). Table entries and their immediates:

| case | target | immediate site | value |
|---|---|---|---|
| 0 | `0x63D14` | `0x63D16` (`C0C4`) | 12 |
| 1 | `0x63D18` | `0x63D1A` (`C1E4`) | 30 |
| 2 | `0x63D1C` | `0x63D1E` (`C0F4`) | 15 |
| 3 | `0x63D20` | `0x63D22` (`C0F4`) | 15 |
| 4 | `0x63D2C` | `0x63D2E` (`C0C4`) | 12 |
| 5 | `0x63D24` | `0x63D26` (`C184`) | 24 |
| 6 | `0x63D28` | `0x63D2A` (`C0C4`) | 12 |
| 7 | `0x63D46` | — | 0 |
| default | `0x63D30` | `0x63D30` (`C0C4`) | 12 |

Patch 96 = `0x63D1A` `C1E4` → `C0F4` (`LDI:8 #30,R4` → `#15,R4`), a **Class B
value immediate**; register nibble and opcode unchanged. Camera proof
`[camera]`: `GOP720` (ids 8,24,40,96) — `DSC_1595`, 15 frames per group,
largest group 2,095,842 bytes, 64.7 Mbps, plays on the camera **with sound**
(`KNOWLEDGE-MAP.md` lines 295, 302). So case 1 is the 720p60 path
`[camera]`+`[code]`.

**Which capture mode selects case 0 (`0x63D16`) is `[unknown]`.** Trace:
`0x63D02`'s four callers (below) pass `R4` from a mode index held in
`[R8+0x14]` (`0x63FF4`, `0x641C2`, `0x64A??`, `0x6CB??`); the mapping from
capture-mode numbers to that index is not established in code read here.
`docs/KNOWLEDGE-MAP.md` line 207 names `0x63D16`–`0x63D30` as
"24p 12, 60p 30, 30p 15, 50p 24, 25p 12" — that line is a working note, not
a code proof, so it is **not** used as an answer here.

### 1.2 Getter callers and group-length consumers `[code]`

| caller of `0x63D02` | enclosing function | proven use of the returned length |
|---|---|---|
| `0x63FDE` | `0x63F9E` | `MOV R4,R5` (`0x63FE2`); used as divisor (`0x26BB6A`) in the remaining-time estimate (`0x64008`–`0x6405C` table `0xCFCBC` / `0x640A8` `CMP #0x3E8,R5`). Whether this affects recording is `[unknown]`. |
| `0x641AA` | `0x64184` | `MOV R4,R5`; used as divisor in the size estimate (table `0xCFCD8`) and `0x6427C`–`0x642E6`. Whether this affects recording is `[unknown]`. |
| `0x64A64` | `0x64A3A` | result stored (`0x64A70 ST R4,@(R13,R8)`, `R13=4`) into a config struct; `0x64A88` calls `0x6999E`, `0x64A8A ST R4,@R8 ; 0x9D28A538`. Exact field meaning `[unknown]`. |
| `0x6CB84` | `0x6CA28` | `0x6CB86 MOV R8,R4`, `0x6CB88 MOV R4,R10`, then `CMP #0,R10` and `0x6CB98` calls `0x63D34` (a second 8-case getter). Exact use `[unknown]`. |

`0x65812` (`ENTER #0x058` at `0x657FE`) reads `R1 = [0x9D28A53C]` and
`R0 = [R8]` and does `CMP R1,R0; BC:D 0x6582C`; on the other branch it logs
`0x65A9C` with `0xFF` `[code]`. `docs/KNOWLEDGE-MAP.md` line 287 states the
recorder ends a video chunk when it holds `[0x9D28A53C]` frames, which is the
group length (`0x65686`, `0x65812`) — that is a working-note claim; the code
proof here is only the comparison at `0x65812`. **What writes
`[0x9D28A53C]` is `[unknown]`.** Trace: `0x64A8A` writes `[0x9D28A538]`;
`0x64A3A` calls `0x63D02` and stores its result at offset `+4` of a struct
(`0x64A70`); whether that struct is `0x9D28A538` has not been proven.

**No other use of the group length in recording was established.**

---

## 2. Playback side: proven group-length facts `[code]` + `[camera]`

### 2.1 Where the group length comes from `[code]`

- `0x678AE` (called at `0x6F9E0` in the playback setup chain) calls `0x7B45A`
  at `0x6795E` and reads a local at `[R14−0x3DC]` (`0x67980`), then at
  `0x6799A`/`0x6799C` does `LDI:8 #0xD8,R13; ST R4,@(R13,R8)` — the group
  length is written to **`[file_info+0xD8]`** `[code]`. `0x679A0`–`0x679AC`
  sets `[file_info+0xDC]` to 0 or 1 from `[R14−0x008]`.
- `0x7B45A` reads `0x9D325CB0` via `0x7E13A` and calls `0x7DC9E`/`0x7DCC6`
  (file-table parsing). Whether `[file_info+0xD8]` is derived from an `stss`,
  `stsz` or other sample table is `[unknown]`; `docs/KNOWLEDGE-MAP.md` §9b
  calls it "the file's own sample tables (`0x678AE`, via `0x7B45A`)
  [inference for the exact table]".

### 2.2 The acceptance validator `[code]`

```
0x6FC62  LDI:8 #0xD8,R13
0x6FC64  LD @(R13,R9),R0          ; group length
0x6FC68  ST R0,@(0x18,R8)         ; playback context +0x18
0x6FC6A  ADD2 #-0x0C,R0           ; A540
0x6FC6C  LDI:8 #0x13,R12          ; C13C  (19)
0x6FC6E  CMP R12,R0
0x6FC70  BNC:D 0x6FC80            ; out of range -> log 0xD28F4, return 0xFF
0x6FC74  LDI:32 #0x000D2C60,R12
0x6FC7A  LSL #2,R13 ; LD @(R13,R12),R12 ; JMP @R12
```
`0xD2C60` has **19 entries** (`0xD2C60`–`0xD2CA8`); entries `0` (length 12),
`3` (15), `12` (24), `18` (30) hold `0x0006FC9A` (valid path); all others hold
`0x0006FC80` (error path) `[code]`. `0x6FC9A` reads `[R9+0xDC]` and stores it
to `[R8+0x1C]`; values other than 0/1 log `0xD28C8`. `0x6FC80` logs
`0xD28F4` and jumps to `0x6FDC8` with `R4=0xFF` `[code]`.

**Adjacent tables (proven in use)** `[code]`:
- `0xD2CAC` — 8-entry jump table used at `0x70DAA` (targets `0x70DB6`,
  `0x70DBA`, `0x70DBE`, `0x70DC2`, `0x71060`, `0x71064`, `0x71068`,
  `0x7106C`).
- `0xD2CCC` — 8-entry table used at `0x71CC6` (disp cadence, per
  `docs/PLAYBACK-DEEP-DIVE.md` §2).
- `0xD2C4C` — 4-byte NAL prefix used at `0x71870`.
- Therefore `0xD2C60`'s 19 entries end at `0xD2CA8`; the next word `0xD2CAC`
  belongs to another table `[code]`.

### 2.3 Audio samples per chunk `[code]` + `[camera]` + `[unknown]`

`0x67736`–`0x67860` (inside `0x67084`, `ENTER #0x048`) writes
`[R8+0xF0]` (audio samples per chunk) from **timescale** values, not from the
group length:

- outer branch `R0 == 0xBB80` (48,000) then `[R8+0xCC]`:
  `0x61A8`(25,000)→`0x5A00`(23,040); `0x7530`/`0x5DC0`/`0xEA60`
  (30,000/24,000/60,000)→`0x5DD8`(24,024); `0x3A98`(15,000)→`0xBBB0`(48,048);
  `0x960`(2,400)→`0x5DC0`(24,000); `0xC350`(50,000)→`0x5A00`; otherwise
  `"ERROR## format: not support media time scale"` (`0xD0B78`) and `0xFF`.
- inner branch `[R8+0xE0] == 0x5DC0` (24,000): 25,000→`0x2D00`(11,520);
  30,000/24,000/60,000→`0x2EEC`(12,012); 15,000→`0x5DD8`;
  2,400→`0x2EE0`(12,000); 50,000→`0x2D00`;
  `0xAC44`(44,100)→`0x5622`(22,050); else `0xD0B48` and `0xFF`.

`0x6FDA6`/`0x6FDA8`/`0x6FDC4` copies `[R9+0xF0]` into `[R8+0x38]` of the
playback context `[code]`. **No read of the group length was found inside
`0x67736`–`0x67860`** `[code]`; whether the group length affects audio through
another path is `[unknown]`. Camera facts `[camera]`: `GOP720` (15-frame
chunks) played **with sound**; the earlier silent-audio prediction was wrong
(`KNOWLEDGE-MAP.md` lines 300, 302). Whether a 6-frame 1080p24 clip would have
sound is `[unknown]`; no camera test exists.

### 2.4 Other proven playback limits `[camera]` + `[emulator]`

- Four GOP buffers of `0x300000` (3,145,728 B) at `0x6E4C2`, `0x6E4D2`,
  `0x6E4E0`, `0x6E4EE`; three limit compares `0x70C82`, `0x70F56`, `0x71172`;
  fourth check `0x70B2A` using `[0x70ACA]−8` `[code]`.
- Stock firmware refused a 64 Mbps clip with a 3,953,857-byte GOP: exit 4,
  no pictures sent (`KNOWLEDGE-MAP.md` §13 `[camera]`). `GOP720`'s largest
  15-frame group measured 2,095,842 B and played (`[camera]`).
- Whether a 6-frame 1080p24 group at 64 or 80 Mbps fits those buffers is
  `[unknown]`: no such clip has been produced or measured on camera. The
  arithmetic of scaling measured groups is not used here as an answer, per the
  strict rule.

---

## 3. Emulator proofs (stock control first) `[emulator]`

All runs used the **decoded stock image**, loaded into emulator memory at
`BASE=0x40000`. No firmware file was written; the "in-memory variant" changed
bytes in emulator memory only.

### 3.1 Stock control — `PlayProof` `[emulator]`

`tools/fr-harness/PlayProof.java` compiled and run against the stock image:
layout `0x6E464` gives group buffers at region+`0x53C800`, `0x83C800`,
`0xB3C800`, `0xE3C800`, region 1 used `0x1C3C800` (28.2 MB of 64 MB),
`0x71550` returns the four buffers; the three stream-size checks accept
1,519,088 B and 0x300000 B, and **reject** 4,514,107 B, 4,980,736 B,
4,980,737 B, 6,291,456 B.

### 3.2 Stock control — group-length validator `[emulator]`

`Group6MinProof` / `Group6Proof` start at `0x6FC62` with synthetic
`[INFO+0xD8]` = group length and breakpoints at `0x6FC80` (reject) and
`0x6FC9A` (valid):

| group length | stock | base −6 only (`0x6FC6A` `A540`→`A5A0`) | base −6 + entries 6,9 → `0x6FC9A` | base −6 + range `0x19` + entries 6,9 |
|---|---|---|---|---|
| 6 | REJECT | VALID | VALID | VALID |
| 8 | REJECT | REJECT | REJECT | REJECT |
| 12 | VALID | REJECT | VALID | VALID |
| 15 | VALID | REJECT | VALID | VALID |
| 24 | VALID | VALID | VALID | VALID |
| 30 | VALID | REJECT | REJECT | **NO STOP** (jumped to `0x071064`) |
| 31 | REJECT | REJECT | REJECT | REJECT |

`0x071064` is one of the targets of the in-use `0xD2CAC` table
(`0xD2CAC+0x14`), i.e. the widened range reads a jump target from the
neighbouring table `[code]`+`[emulator]`. The 200-tick limit means "NO STOP"
records only that neither `0x6FC80` nor `0x6FC9A` was reached in that window;
what the camera would do with such a clip is `[unknown]`.

---

## 4. What old 30-frame clips would do

**Proven** `[emulator]`:
- On stock code, group length 30 takes the valid path (`0x6FC9A`).
- With only `0x6FC6A` changed to `ADD2 #-6`, group length 30 takes the reject
  path (`0x6FC80`, log `0xD28F4`, `R4=0xFF`).
- With `0x6FC6C` also widened to `0x19`, group length 30 produced NO STOP in
  the harness and the jump target came from the `0xD2CAC` table.
- With the range left at `0x13` and entries 6 and 9 patched to the valid path,
  group length 30 takes the reject path.

**`[unknown]` (camera)**: what the camera does with an existing 30-frame clip
under any of those variants — no such build has been flashed. `PARKED-OPTIONS.md`
states "old 30-frame clips would stop playing"; that is a note, not a code or
camera proof. The emulator results above are about the validator path only.

**Extending the table is not a values-only option** `[code]`: index 19 would be
at `0xD2CAC`, index 24 at `0xD2CC0`, both inside the table used at `0x70DAA`.

---

## 5. Named code/branch changes, rule status, brick risk (not built)

| Change | Class / effect | Rule status | Brick risk |
|---|---|---|---|
| `0x63D16` `C0C4`→`C064` (`LDI:8 #12,R4`→`#6,R4`) | Class B value immediate; no opcode, register, compare or branch byte changes | Values-only; no exception needed `[code]` | Changes a value the firmware reads; recovery from a bad main program is not proven (`BRICK-SAFETY.md` correction 2026-12-26) `[code]`+`[unknown]` |
| `0x6FC6A` `A540`→`A5A0` (`ADD2 #-0x0C`→`#-0x06`) | Class B **instruction immediate**, but it changes a computed jump-table index (control-flow effect) `[code]` | Needs a named, explained exception under `BRICK-SAFETY.md` §2 | Wrong index → jump to data/unrelated code; main program may not reach the menu; no proven recovery `[code]`+`[unknown]` |
| `0x6FC6C` `C13C`→`C19C` (`LDI:8 #0x13,R12`→`#0x19,R12`) | Class B value immediate, but it changes the outcome of `CMP R12,R0; BNC` at `0x6FC6E`/`0x6FC70` `[code]` | Needs a named, explained exception under §2 | Emulator: group 30 jumps into `0xD2CAC` table code `[emulator]`; brick risk as above |
| `0xD2C78` (`0x0006FC80`→`0x0006FC9A`) and `0xD2C84` (same) | Class A ROM data, but they are **jump-table entries (branch targets)** `[code]` | Needs a named, explained exception under §2 | Redirects the validator's dispatch `[code]`; brick risk as above |
| Extending `0xD2C60` past index 18 | Overwrites `0xD2CAC`–`0xD2CC0`, an in-use table (`0x70DAA`) `[code]` | Not values-only; destructive to another table | Breaks the trick-play/dispatch path `[code]` |

**None of these were built.** `BRICK-SAFETY.md` "Correction 2026-12-26":
the "Firmware version > Update" code and flash writer are part of the main
program (block1 `0x197C32`–`0x199FFF`, writer copied to RAM from `0x455AC4`);
if a flash leaves the main program unable to start as far as the menu, assume
the camera cannot be recovered without hardware tools `[code]`+`[unknown]`.

---

## 6. Explicit unknowns and traces (no answers inferred)

1. **Can 1080p24 play with a 6-frame group?** `[unknown]`. Proven: the
   validator rejects 6 on stock code and accepts 6 only with the in-memory
   variant `[emulator]`; the encoder's response to `0x63D16` = 6, the size of
   the produced group, and the camera's playback are untested.
2. **Which mode uses `0x63D02` case 0 (`0x63D16`)?** `[unknown]`. Trace: the
   mode index in `[R8+0x14]` at `0x63FF4`, `0x641C2`, `0x64A3A`, `0x6CA28`.
3. **What writes `[0x9D28A53C]`?** `[unknown]`. Trace: `0x64A3A`/`0x64A70`
   (store at struct `+4`), `0x64A8A` (`[0x9D28A538]`), `0x6999E`.
4. **Every other use of the group length in playback** (`[R8+0x18]` consumer
   census) `[unknown]`. Trace: `LDI:8 #0x18,R13` loads in `0x67000`–`0x74000`;
   the reader's 30-entry tables (`KNOWLEDGE-MAP.md` §9).
5. **Audio for a 6-frame 1080p24 clip** `[unknown]`. Trace:
   `[R9+0xF0]` → `[R8+0x38]` (`0x6FDA6`), `0x67736`–`0x67860`, and the camera
   fact that the silent-audio prediction was wrong for `GOP720` `[camera]`.
6. **Whether a 6-frame group fits the 3 MB buffers at 64/80 Mbps** `[unknown]`.
   Trace: measure an actual clip (`ffprobe` of `stsz`), then run `PlayProof`'s
   three checks on that size.
7. **What the in-use `0xD2CAC` table's consumer does after `0x071064`**
   `[unknown]`. Trace: `0x70DAA` dispatcher and its 8 cases.
8. **H.264 level 4.1 check, decoder throughput** `[unknown]`
   (`docs/PLAYBACK-DEEP-DIVE.md` §8).

---

## 7. Rules honored

Read-only: no build, SD-card write, flash, commit/push or USB. Emulator work
loaded the decoded stock image into memory and wrote in-memory bytes only; no
firmware file was produced. Every statement above is tagged `[code]`,
`[camera]` or `[emulator]`, or marked `[unknown]` with a trace.

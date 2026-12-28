# ITEM 2 — Consumer census: group length and audio samples per chunk (agent B)

**Task.** Complete, address-exact census of every consumer of the group-length value and
of audio samples per chunk, recording side and playback side, plus the parent-review
question: *which recording mode and which other users `0x63D16` affects (1080p24
only, or also estimates, file writer, 1:1 path)*.

**Rules honoured.** `[code]` = read in `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`
(address column = mem; mem = file_offset + `0x40000`), decoded stock image
`...\decoded-d3200\b830104a.bin`, BASE BUILD
`firmware\recovery\main24-hook-main-program.bin` (13,107,200 B), or
`tools\d3200-0104-patches.json`. `[emulator]` = harness run (§5). `[camera]` =
quoted earlier camera observation only. `[doc claim]` = statement in an existing
doc/patch note, not proof. `[inference]` never used as an answer. `[guess]` not
used. `[unknown]` always accompanied by the trace that would settle it.
**No inferred cause or prediction is presented as an answer. Computed calls and
computed pointer accesses are NOT proof of absence**; where the census relies on a
literal-reference search this is stated explicitly.
**Nothing was built, flashed, written to SD, USB-read, committed or pushed; no
existing file was modified.** Harnesses/logs only in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\`.

---

## 0. Verified starting state `[code]`

| mem | stock bytes | BASE BUILD bytes | meaning |
|---|---|---|---|
| `0x63D16` | `C0 C4` | `C0 C4` | `LDI:8 #0x0C,R4` (case-0 leaf, 12) |
| `0x63D1A` | `C1 E4` | `C0 F4` | `LDI:8 #0x1E→#0x0F,R4` (patch 96, 30→15) |
| `0x6FC6A` | `A5 40` | `A5 40` | `ADD2 #-0x0C,R0` |
| `0x6FC6C` | `C1 3C` | `C1 3C` | `LDI:8 #0x13,R12` |
| `0xD2C60` | `00 06 FC 9A` | same | validator table word 0 |
| `0xD2CAC` | `00 07 0D B6` | same | in-use trick-play table |
| `0xD5C00` | `FF…` | `9F 82 50 00 …` | patch 100 hook (never touched here) |
| `0xDFFFC` | `00 04 00 00` | `00 0D 5C 00` | patch 100 word (never touched here) |

Patch 96 = one change at file_offset `146714` = mem `0x63D1A`, `C1E4→C0F4`
`[code]` (patch DB). Main-build ids 8,24,40,53,54,56–61,68,70,90,93,96,100: **no site of
those ids lies in `0x67000`–`0x74000`** `[code]` (patch DB site enumeration).

---

## 1. RECORDING side census

### 1.1 Getters `0x63D02` and `0x63D34` — full leaf/table census `[code]` + `[emulator]`

`0x63D02`:
```
0x63D02  CMP     #0x7,R4          ; mode index 0..6 valid
0x63D04  BNC:D   0x00063D30       ; >=7 (and negative/unsigned-high) -> default
0x63D06  MOV     R4,R13           ; delay slot of BNC:D
0x63D08  LDI:32  #0x000CFC84,R12 ; jump-table base
0x63D0E  LSL     #2,R13
0x63D10  LD      @(R13,R12),R12
0x63D12  JMP     @R12
0x63D14  BRA:D   0x00063D32       ; case 0 dispatch
0x63D16  LDI:8   #0x0C,R4        ; delay slot = RETURNED VALUE 12  <-- the leaf in question
0x63D18  BRA:D   0x00063D32
0x63D1A  LDI:8   #0x1E,R4        ; 30 (stock) / 15 (base, patch 96)
0x63D1C  BRA:D   0x00063D32
0x63D1E  LDI:8   #0x0F,R4        ; 15
0x63D20  BRA:D   0x00063D32
0x63D22  LDI:8   #0x0F,R4        ; 15
0x63D24  BRA:D   0x00063D32
0x63D26  LDI:8   #0x18,R4        ; 24
0x63D28  BRA:D   0x00063D32
0x63D2A  LDI:8   #0x0C,R4        ; 12
0x63D2C  BRA:D   0x00063D32
0x63D2E  LDI:8   #0x0C,R4        ; 12
0x63D30  LDI:8   #0x0C,R4        ; default (index >= 7) = 12
0x63D32  RET
```
Table `0xCFC84` (7 used words, `0xCFC84`–`0xCFC9C`):
`00063D14, 00063D18, 00063D1C, 00063D20, 00063D2C, 00063D24, 00063D28`
`[code]`. Therefore case→value: `0→12 (0x63D16)`, `1→30 (0x63D1A)`,
`2→15 (0x63D1E)`, `3→15 (0x63D22)`, `4→12 (0x63D2E)`, `5→24 (0x63D26)`,
`6→12 (0x63D2A)`, default `→12 (0x63D30)` `[code]`, `[emulator]` §5 run B
(mode 0..8 gave R4 = 12,30,15,15,12,24,12,12,12 with exact PCs).
Note the word at `0xCFCA0` (`00063D46`) is **not** part of this table: it is
entry 0 of the second getter's table (below) `[code]`.

`0x63D34` (second getter, returns 0/1, **not** a group length):
```
0x63D34  CMP     #0x7,R5
0x63D36  BNC:D   0x00063D4E
0x63D38  MOV     R5,R13
0x63D3A  LDI:32  #0x000CFCA0,R12
0x63D40  LSL     #2,R13
0x63D42  LD      @(R13,R12),R12
0x63D44  JMP     @R12
0x63D46  BRA:D   0x00063D50 ; delay 0x63D48 LDI:8 #0x00,R4
0x63D4A  BRA:D   0x00063D50 ; delay 0x63D4C LDI:8 #0x01,R4
0x63D4E  LDI:8   #0x00,R4   ; default
0x63D50  RET
```
Table `0xCFCA0`–`0xCFCB8` (7 words): `00063D46, 00063D4A, 00063D46,
00063D46, 00063D46, 00063D4A, 00063D46` → returns `0,1,0,0,0,1,0`, default 0
`[code]`, `[emulator]` §5 run C.

### 1.2 Which capture-mode index selects case 0 — code proof and the exact limit of it `[code]` + `[unknown]`

**Proven: case 0 is selected by mode index `R4 == 0` at the `0x63D02` call.**
The four call sites and the source of `R4` `[code]`:

| call site | instruction that sets R4 for the getter | source of that index |
|---|---|---|
| `0x63FDE` (`CALL:D 0x63D02`, fn `0x63F9A`/ENTER `0x63F9E`) | `0x63FE0 LD @(R13,R8),R4`, `R13=0x14` (delay slot) | `[R8+0x14]` of config struct passed at `0x62D78` (`MOV R8,R4`), built by `0x6319E` at `0x62D64` |
| `0x641AA` (`CALL:D 0x63D02`, fn `0x6417E`/ENTER `0x64184`) | `0x641AC LD @(R13,R8),R4`, `R13=0x14` (delay slot) | `[R8+0x14]`, same config struct, passed at `0x62EC4` |
| `0x64A6A` (`CALL:D @R12 ; 0x63D02`, fn `0x64A36`/ENTER `0x64A3A`) | `0x64A6C LD @(R13,R9),R4`, `R13=0x14`, `R9=0x9D28A648` (delay slot) | `[0x9D28A65C]`, copy of `[0x9D28A4C4+0x14]` made by `0x64A5C`/`0x64A60` loop (11 words, `R13=0x28` down to 0) |
| `0x6CB84` (`CALL:D @R12 ; 0x63D02`, fn `0x6CA22`/ENTER `0x6CA28`) | `0x6CB86 MOV R8,R4` (delay slot) | `R8` from leaves `0x6CB64`–`0x6CB7C` (see below) |

**Proven chain that produces index 0** `[code]`:
- `0x6319E` (`ENTER`-less helper, called at `0x62D64`, `0x62E22`, `0x62EB6`,
  `0x62F52`, `0x62FDC`) maps an incoming settings struct `R4` into an output
  config struct `R5`: at `0x631F4 LD @(0x10,R4),R0`; `0x631F6 CMP #0x7,R0`;
  `0x631F8 BNC:D 0x63224`; `0x631FC LDI:32 #0x000CED98,R12`;
  `0x63202 LSL #2,R13`; `0x63204 LD @(R13,R12),R12`; `0x63206 JMP @R12`.
  Table `0xCED98` (7 words) = `00063208, 0006320C, 00063210, 00063214,
  00063218, 0006321C, 00063220`, whose delay slots are
  `0x6320A #0`, `0x6320E #1`, `0x63212 #2`, `0x63216 #3`, `0x6321A #5`,
  `0x6321E #6`, `0x63222 #4`. At `0x6322A LDI:8 #0x14,R13`;
  `0x6322C ST R0,@(R13,R5)` → **[config+0x14] = permutation
  `{0,1,2,3,5,6,4}` of [settings+0x10]** `[code]`. So output index 0 ⇔
  `[settings+0x10] == 0` `[code]`.
- `0x64A3A` path: `0x62FBA LDI:32 #0x9D28A4C4,R8`; `0x62FDC CALL:D 0x6319E`
  with delay `0x62FDE MOV R8,R5` → output config = `0x9D28A4C4`; `0x62FEA
  CALL:D 0x647FE` with delay `0x62FEC MOV R8,R4`; `0x647FE`→`0x64A36` copies
  `0x9D28A4C4` to `0x9D28A648`; `0x64A6C` reads `[0x9D28A65C]` `[code]`.
- `0x6CA28` path (independent source): `0x6CB0E LD @(R14,-0x004),R0`
  (= `0x9D28FD30` from `0x6CA30`/`0x6CA36`); `0x6CB10 LDI:8 #0x9C,R13`;
  `0x6CB12 LD @(R13,R0),R4` → `[0x9D28FDCC]` (a timescale value); compares at
  `0x6CB14`–`0x6CB5C` to `0x61A8(25000)`, `0x960(2400)`, `0x3A98(15000)`,
  `0x5DC0(24000)`, `0x7530(30000)`, `0xC350(50000)`, `0xEA60(60000)`.
  Leaf map `[code]`: 24000→`0x6CB64/0x6CB66` = **R8=0**; 30000→`0x6CB6C`=2;
  60000→`0x6CB68`=1; 25000→`0x6CB78`=6; 2400→`0x6CB7C`=4;
  15000→`0x6CB70`=3; 50000→`0x6CB74`=5; unmatched→`0x6CD16`. Then
  `0x6CB7E LDI:32 #0x00063D02,R12`; `0x6CB84 CALL:D @R12`; delay `0x6CB86
  MOV R8,R4` → index 0 ⇔ `[0x9D28FDCC] == 0x5DC0 (24000)` `[code]`.
  Also `0x63066` validates the same `[settings+0x10]` field with table
  `0xCED6C` (`0x630AA`–`0x63104` branch rules) `[code]`.

**Which capture mode that is (1080p24, 1080p30, 720p, 1:1 crop, …): `[unknown]`.**
- `docs/KNOWLEDGE-MAP.md` line 207 / §9b ("24p 12, 60p 30, 30p 15, 50p 24,
  25p 12") is a **working note = `[doc claim]`, not proof**. Patch 96's DB note
  ("720p 60", "Records 720p 60 only") is likewise `[doc claim]` for mode naming;
  the `[camera]` fact is only that `GOP720` (ids 8,24,40,96) recorded 15
  frames/group and played with sound (`KNOWLEDGE-MAP.md` lines 295, 302).
- `[doc claim]`: a German ROM string table at `0x6F0640` with eight 15-byte
  entries `  640x  424; 30p`, `1280x  720; 60p`, `1920x1080; 24p`,
  `1920x1080; 30p`, `  640x  424; 25p`, `1280x  720; 50p`,
  `1920x1080; 24p`, `1920x1080; 25p` exists `[code]` (bytes read), but no
  `LDI:32` immediate pointing at `0x6F0640`/`0x6F0637` exists in the
  disassembly `[code]`; its consumer/index mapping is `[unknown]`.
- `[code]` frame-rate-ish constants keyed by the same 0..6 index: table
  `0xCFD48` at `0x66196` gives `0x17(23), 0x3B(59), 0x1D(29), 0x0E(14),
  0x32(50), 0x19(25), 0x18(24)`; table `0xCFCBC`/`0xCFCD8` give
  `0x1680, 0x3840, 0x1C20, 0x0E10, 0x1680, 0x2EE0, 0x1770`. These are
  constants, not mode names `[code]`.
- **Settling trace (exact):** find the writer of `[settings+0x10]` where
  `settings = [R9+4]` for `0x62FA8` (used by `0x62FDC`), and the writer of
  `[R14+0x1C]` stack arg of `0x62CFA` (which becomes `[R14-0x48]` = input
  `+0x10` at `0x62D3A`); identify the caller of `0x63498` (no direct
  `CALL`/`LDI:32` reference to `0x00063498` exists in the disassembly
  `[code]`, so it is reached by a computed/table-driven call); then map that
  settings field to the frame-rate/size tables `0x35C5D8`, `0xCFD48`,
  `0xCED6C`, `0xCED98` and to the ROM string table `0x6F0640`. Also trace
  writers of `[0x9D28FDCC]` (timescale used by `0x6CB12`). Until then, no
  capture-mode name is asserted.

### 1.3 The four callers and everything the returned length feeds `[code]`

`0x26BB6A` = unsigned division: `MOV R4,MDL; DIV0U R5; 32×DIV1 R5;
RET:D` with delay `MOV MDL,R4` ⇒ `R4 = R4/R5`, R5 = divisor `[code]`.
`0x26BC82` is a second division/modulo helper used after it `[code]`.

**(1) `0x63FDE` → remaining-time estimate `0x63F9E`–`0x640FC`** `[code]`
- `0x63FE2 MOV R4,R5` ⇒ `R5 = g` (group length).
- `0x63FE4 CMP #0,R5; 0x63FE6 BNE 0x63FF2`; zero → `0x63FE8/0x63FEE JMP:D 0x640F6` with `R4=0` (return -1 pathway).
- `0x63FF2 LDI:8 #0x14,R13; 0x63FF4 LD @(R13,R8),R0` (mode index),
  `0x63FF6 CMP #0x7,R0; 0x63FF8 BNC:D 0x6406A`; `0x63FFC LDI:32 #0x000CFCBC,R12`;
  `0x64002 LSL #2,R13; 0x64004 LD @(R13,R12),R12; 0x64006 JMP @R12`.
  Table `0xCFCBC` (7 entries) → `0x64008 (0x1680=5760)`,
  `0x64016 (0x3840=14400)`, `0x64024 (0x1C20=7200)`,
  `0x64032 (0x0E10=3600)`, `0x6405C (0x1680=5760)`,
  `0x64040 (0x2EE0=12000)`, `0x6404E (0x1770=6000)`; out of range →
  `0x6406A/0x6406C R4=0`, then `0x640F6 LEAVE`.
- Each leaf does `LDI:20 #const,R4`, `LDI:32 #0x0026BB6A,R12`, `CALL @R12`
  ⇒ `R9 = const/g` (assignment `0x64070 MOV R4,R9`).
- `0x64084 CALL:D 0x63940` (bitrate selector); `0x64088`–`0x640A6` builds
  `R5 = HQ/8 + g-derived R9 + audio/overhead terms`; `0x640A8 CMP #0x3E8,R5;
  0x640AE BNC 0x640B4` (else return 0).
- `0x640B4 LDI:32 #0x0026BB6A,R12; 0x640BA CALL:D @R12` with delay
  `0x640BC MOV R10,R4` (free bytes) and R5 = bytes/s ⇒ seconds;
  `0x640C2 MULU R0(#0x3E8),R4; 0x640C4 MOV MDL,R4` (×1000 → ms);
  `0x640C6`–`0x640D6` subtract `0x7D0` (2000), `0x640DC CMP #0x124F80,R4`
  clamp 20 min; `0x640F0 CMP #0x3E8,R4` floor. Effect of g: additive term
  `const/g` in bytes/s denominator `[code]` (numeric table §4).

**(2) `0x641AA` → size estimate `0x64184`–`0x642F0`** `[code]`
- `0x641AE MOV R4,R5` ⇒ g as divisor; `0x641B0 CMP #0,R5; BNE 0x641C0`,
  else `R4=0`, `JMP:D 0x642E8`, delay `0x641BE ST R0,@R11`.
- `0x641C0`/`0x641C2 LD @(R13,R8),R0`; `0x641C4 CMP #0x7,R0`;
  `0x641C6 BNC:D 0x64238`; `0x641CA LDI:32 #0x000CFCD8,R12`;
  `0x641D0 LSL #2,R13; 0x641D2 LD; 0x641D4 JMP @R12`.
  Table `0xCFCD8` (7 entries) → `0x641D6 (0x1680)`, `0x641E4 (0x3840)`,
  `0x641F2 (0x1C20)`, `0x64200 (0x0E10)`, `0x6422A (0x1680)`,
  `0x6420E (0x2EE0)`, `0x6421C (0x1770)`; same constants as `0xCFCBC`.
- `0x64240 MOV R4,R9` ⇒ `R9 = const/g`; `0x6425A CALL:D 0x63940`;
  `0x64278 MOV R5,R10; 0x6427A ADD R9,R10; 0x64282 ADD R6,R10;
  0x6428A ADD R4,R10` ⇒ bytes/s incl. `const/g`;
  `0x6427C LDI:32 #0x00124F80,R1` (20 min clamp on duration);
  `0x6429C`–`0x642A8` divides duration by 1000;
  `0x642AA MULU R4,R10; 0x642AC MOV MDL,R9` ⇒ size = bytes/s × seconds
  (low 32 bits); `0x642B4 CALL 0x26BB6A` and `0x642C2/0x642C8` further
  division; `0x642E2` adds `[R14-0xC]` (header/audio constant);
  `0x642E6 ST R9,@R11` (result out). Effect of g: additive term `const/g`
  `[code]`.

**(3) `0x64A6A` → config struct and codec config** `[code]`
- `0x64A3C LDI:32 #0x9D28A538,R8`; `0x64A42 LDI:32 #0x9D28A648,R9`;
  `0x64A48 CMP #0,R4` (null-arg guard), `0x64A4C LDI:8 #0xFF,R4`,
  `0x64A56 EXTSB R4` → -1 path.
- `0x64A58`–`0x64A60` copies 11 words from the incoming struct into
  `0x9D28A648`; `0x64A64 LDI:32 #0x00063D02,R12`; `0x64A6A CALL:D @R12`;
  delay `0x64A6C LD @(0x14,R9),R4` (mode index).
- **`0x64A6E LDI:8 #0x04,R13; 0x64A70 ST R4,@(R13,R8)` ⇒
  `[0x9D28A538+4] = [0x9D28A53C] = group length.** This closes the earlier
  `[unknown]` "what writes `[0x9D28A53C]`": the writer is `0x64A70` `[code]`.
- `0x64A72 LDI:8 #0x10,R13; 0x64A74 LD @(R13,R9),R4` (=[0x9D28A658]);
  `0x64A78 LDI:32 #0x00063D34,R12`; `0x64A7E CALL:D @R12` with delay
  `0x64A80 LD @(0x14,R9),R5` (mode index); `0x64A82 LDI:32 #0x0006999E,R12`;
  `0x64A88 CALL:D @R12` — i.e. `0x6999E(R4=[config+0x10], R5=[config+0x14])`;
  its result goes to `0x64A8A ST R4,@R8` ⇒ `[0x9D28A538]` (field +0).
- `0x6999E` itself: `0x699A2 LDI:32 #0x000D133C,R4`; `0x699B2 LDI:32
  #0x0006D412,R12`; `0x699B8 CALL:D @R12` (delay `0x699BA ADD2 #-4,R7`);
  `0x699C4`–`0x699D2` decrements `[R14-4]` if >1; `0x699E0 CALL:D 0x26BB6A`
  with `R4=-1` and delay `0x699E8 LD @(R14,-0x00C),R5`; then
  `0x699EA CMP R0,R4`, `0x699F0 MUL R1,R0`, `0x699F8 MOV MDL,R4` or
  `R4=-1` `[code]`. Its exact purpose is `[unknown]` (§7).
- `0x64A8C`–`0x64AA2` clamps the `0x6999E` result to `0xFFF7FFFF` and stores
  it again at `[R8+8]`; `0x64AA4`–`0x64ABC` stores `0x00200800`/`0x00200400`
  at `[R8+0xC]`; `0x64ABE`–`0x64AC8` compares `[R8+8]` and `[R8+0xC]`
  `[code]`.
- **Downstream of `[0x9D28A53C]`:**
  - `0x64D7C LD @(0x04,R9),R0` (`R9=0x9D28A538`) → `0x64D80 ST R0,@(R15,0x08)`
    = stack arg 2 of `0x6A16E` (call at `0x64D8E`); other args:
    `0x64D74 ST R0,@(R15,0x00)` (mode index from `[0x9D28A65C]`),
    `0x64D7A` arg1 = `[0x9D28A538]`; `0x64D86` arg3 = 0.
  - `0x6A16E`: `0x6A176 LD @(R14,0x01C),R8` (arg0 = mode index) →
    `0x6A1DA CMP #0x7,R8; 0x6A1E0 LDI:32 #0x000D1D98,R12` (7-case mapping
    to `R8 ∈ {0,1,2,3,8,9,4}` via leaves `0x6A1EE`–`0x6A206`);
    `0x6A1CA LD @(R14,0x018),R4` (pushed R7 register arg), `0x6A1C6 CALL
    0x26BB6A` with divisor 1000; `0x6A27C LD @(R14,0x024),R0` (**group
    length**, arg2) → `0x6A280 ST R0,@(R15,0x08)` = arg2 of `0x89F9E`
    (call `0x6A292`).
  - `0x89F9E`: `0x89FA8 LD @(R14,0x024),R10` (arg0 = mode encoding);
    `0x89FFE CMP #0xA,R10`, `0x8A004 LDI:32 #0x000D3274,R12` (10-entry
    dispatcher); `0x8A056 LD @(R14,0x01C),R4` → `0x8A064 STH R4,@(0x1806,
    [0x9D325EEC])` (bitrate/1000 halfword);
    **`0x8A0A6 LD @(R14,0x02C),R0` (arg2 = group length);
    `0x8A0A8 LDI:8 #0x15,R1; 0x8A0AA LSL #8,R0; 0x8A0AC OR R1,R0;
    0x8A0B4 EXTSH R0; 0x8A0B6 STH R0,@(0x1B8A,[0x9D325EEC])`**
    ⇒ codec-config halfword `(g<<8)|0x15` `[code]`.
  - `0x66184 LDI:8 #0x04,R13; 0x66186 LD @(R13,R10),R5` with
    `R10=0x9D28A538` ⇒ `R5 = g`; `0x66188 LD @(R14,-0x008),R4` (HQ bitrate
    from `0x63940` at `0x66180`), `0x6618E LSR #3,R4` (bytes/s);
    `0x66190 CMP #0x7,R0; 0x66196 LDI:32 #0x000CFD48,R12` (mode-index
    dispatcher); each leaf `0x661A2…0x6620C` does `MULU R5,R4; MOV MDL,R4;
    CALL 0x26BB6A` with `R5 = fps-like constant` ⇒ `R4 = (HQ_bytes_per_s × g)
    / fps_const`; `0x66236`–`0x6625A` adds `0xF0`, header and doubling terms
    and checks against `[0x9D28A538+0xC]` / `[0x9D28A538+0x8]`; error logs
    `0xCF3B0` at `0x66268` `[code]`.
  - `0x65812` (see §1.4) `[code]`.

**(4) `0x6CB84` (fn `0x6CA28`)** `[code]
- `0x6CB88 MOV R4,R10` ⇒ `R10 = g`; `0x6CB8A CMP #0,R10; 0x6CB8C BNE
  0x6CB96`, else `0x6CB8E JMP 0x6CD16`.
- `0x6CB96 MOV R11,R4`; `0x6CB98 CALL:D @R12 ; 0x63D34` with delay
  `0x6CBA0 MOV R8,R5` ⇒ second getter called at `0x6CB98` with
  `R5 = mode index (R8)` and `R4 = R11`; result stored at `0x6CBA2
  ST R4,@(R14,-0x008)`; used as a branch selector at `0x6CBB0/0x6CBB2`
  (`CMP #0,R0; BNE:D 0x6CBCC`) `[code]`. **The second getter does not consume
  the group length; it consumes the mode index** `[code]`.
- `0x6CBB6 MOV R10,R5` (delay slot) ⇒ `R5=g` divisor of `0x26BB6A` at
  `0x6CBBE`/`0x6CBD2`/`0x6CC00`/`0x6CC08`; `0x6CBC0 MULU R10,R4`
  (`quotient × g`), `0x6CBC4 ADD #0x3,R0` (or `#1` at `0x6CBD8`),
  `0x6CBCA/0x6CBDC ST R0,@(R13,R9)`; loop `0x6CBDE … 0x6CBE4` over 32 words
  (`CMP #0x20,R8`), i.e. a 32-entry table at `0x9D28FCB0` is rounded up to
  multiples of g `[code]`. `0x6CBEC`–`0x6CC20` second 32-entry loop compares
  with `R10=g` (`0x6CBF0 CMP R10,R0`) and zero-clears entries.

### 1.4 File-writer / chunk-end path `[code]`

- `0x65686 LDI:8 #0x04,R13; 0x65688 LD @(R13,R8),R1; 0x6568A CMP R1,R0;
  0x6568C BNC 0x6569A`, where `R0 = [R14-0x33C]` (`0x6567E LDI:32
  #0xFFFFFCC4,R13; 0x65684 LD @(R13,R14),R0`) and `[R14-0x334]` is checked
  at `0x6568E`–`0x65698` (`CMP #0x1,R0`). **No read of `[0x9D28A53C]` at
  `0x65686`** `[code]`; patch 96's note "recorder ends a video chunk at this
  count (`0x65686`, `0x65812`)" is `[doc claim]` for `0x65686`.
- `0x657FA` (prologue of `0x657FE`, `ENTER #0x058`) is called only at
  `0x655BA` (`CALL:D 0x657FA`) with delay `0x655BC MOV R10,R4`,
  `R10 = R14-0x33C` (from `0x655B2/0x655B8`). `0x65800 MOV R4,R8`;
  `0x65802 CMP #0,R8; BNE 0x65812`, else `R4=-1` → `0x65A9C` exit.
  **`0x65812 LDI:32 #0x9D28A53C,R12; 0x65818 LD @R8,R0; 0x6581A LD @R12,R1;
  0x6581C CMP R1,R0; 0x6581E BC:D 0x6582C`** with delay `0x65820 LDI:8
  #0xFF,R4`, `0x65822 LDI:32 #0x00065A9C,R12`, `0x65828 JMP:D @R12`,
  `0x6582A EXTSB R4` ⇒ if `frame_counter >= g`, return -1 (`0x65A9C LEAVE`);
  if `< g`, fall through. FR `CMP R1,R0` sets C on borrow `R0<R1` (`[code]`,
  `FrInstructionSet.java` lines 1504–1519), so `BC` = `counter < g`.
- Accepted-frame path: `0x6582C`–`0x6583A` calls `0x6A4E0` (with `R5=-84`),
  checks `R9 ∈ {0,1}` (`0x65840`/`0x65844`), else -1 path; `0x65854
  LD @R8,R0; 0x65856 LD @R8,R4; 0x65858 ADD #0x1,R0; 0x6585A ST R0,@R8`
  (counter++); `0x6585C`–`0x6589C` fills descriptor arrays indexed by
  `R4<<2`: `[R8+0x14 + i*4]`, `[R8+0x8C + i*4]`, `[R8+0x104 + i]` (byte).
  `0x14 + 30*4 = 0x8C`, `0x8C + 30*4 = 0x104` ⇒ **30-slot arrays** `[code]`.
- `0x6589E LD @R12,R0 ; 0x9D28A65C` (mode index), `0x658A0 CMP #0x7,R0;
  0x658A2 BC 0x658AC`, `0x658AE LDI:32 #0x000CFD2C,R12`, `0x658B4 LSL #2,R13;
  0x658B6 LD @(R13,R12),R12; 0x658B8 JMP @R12`; table `0xCFD2C` (7 used
  entries) → `0x658BA, 0x658F4, 0x6592E, 0x65968, 0x65A34, 0x6599C,
  0x659E8`. These leaves call `0x26B6F2` and write 8-word arrays at
  `[R8+0x124 + i*8]` and `[R8+0x214 + i*8]` `[code]`. (Word `0xCFD48` =
  `000661A2` is the *next* table, used at `0x66196`.)
- `0x65A9C LEAVE; 0x65AA2 RET` `[code]`.

**Effect of g on this path**: the accept/reject threshold at `0x6581C` and the
number of array slots actually used; array sizes are fixed (30) `[code]`.

### 1.5 Other recording-side consumers of the mode index / `[0x9D28A65C]` `[code]`

`0x9D28A65C` (= `[0x9D28A648+0x14]`) is read at `0x64A6C`, `0x64C5C`,
`0x64C94`, `0x64D40`, `0x64D70`, `0x6618C`, `0x6589E`, `0x65292`, plus
`0x6AE8C` (`LD @(0x14,R9),R0` followed by `CMP #0x7,R0`) `[code]`.
Tables keyed by this index: `0xCED98` (`0x6322C` write), `0xCED6C`
(validation `0x630AA`), `0xCFD48` (`0x66196`), `0xCFD2C` (`0x658AE`),
`0xCFD10` (`0x6529A`), `0xCFCBC` (`0x63FFC`), `0xCFCD8` (`0x641CA`),
`0xCFC84` (getter), `0xCFCA0` (second getter) `[code]`. None of these tables
is keyed by g itself `[code]`.

### 1.6 1:1 / sensor / crop code overlap `[code]` + `[unknown]`

All patch-DB sites of ids 53,54,56,57,58,59,60,61,68,70,90,93 (the 1:1/crop
set) are at `0x1259F8`, `0x125C50`, `0x2976F5`, `0x2976FE`, `0x29770A`,
`0x297861…0x2A143C`, `0x124B36`, `0x12620C`, `0x1260C6`, `0x2A0C10…0x2A0C50`,
`0x39B142…0x429A96`, `0x31E3C8`, `0x2A2308…0x2A239C`, `0x1DBB86`,
`0x35ECF2/0x35ED5E`, `0x310380/0x3103DA` `[code]` (patch DB). None overlaps
`0x63D02`–`0x63D50`, the four caller functions, `0x9D28A538`, `0x9D28A53C`,
`0x9D28A648`/`0x9D28A65C`, `0x6A16E`, `0x89F9E`, or the playback range
`0x67000`–`0x74000` `[code]` (address comparison). A literal-reference search
over the whole disassembly found exactly 26 occurrences of `9D28A538`, 2 of
`9D28A53C` (`0x65812`, `0x6581A`), 26 of `9D28A648`, and exactly 4
literal occurrences of `9D28A65C` (`0x6528C`, `0x65292`, `0x65862`,
`0x6589E`) — all in the recorder area, none in a 1:1/sensor/crop patch site
or its immediately surrounding code `[code]`.
**[unknown]**: whether any 1:1/sensor/crop code reads these structs through a
computed pointer (no literal), and whether any of ids 53/54/56–61/68/70/90/93
changes the *value* of `[0x9D28A648+0x14]` or `[settings+0x10]` indirectly.
Settling trace: emulator run of `0x6319E` and `0x64A3A` with the base-build
config bytes from `0x9D28A4C4` (or a USB read of `0x9D28A4C4`–`0x9D28A660`
during 1:1 recording); and full xref of writers to `0x9D28A4C4`.

---

## 2. PLAYBACK side census

### 2.1 `[file_info+0xD8]` — write/read census `[code]`

- **Write**: `0x678AE` (prologue `0x678AE`, `ENTER #0x004`, called at
  `0x6F9E0` via `0x6F9DA LDI:32 #0x000678AE,R12`) builds a `0x3E0`-byte local
  struct (`0x678B4 LDI:20 #0x00418,R12; SUB R12,R15`; memset `0x678F0` with
  `R6=0x3E0`), calls `0x7B45A` at `0x6795E` (stack args set at
  `0x67940`–`0x67960`), then
  `0x6797A LDI:32 #0xFFFFFC24,R13; 0x67980 LD @(R13,R14),R4` ⇒
  `[R14-0x3DC]`; `0x67982 CMP #0,R4; BNE 0x6799A`, else logs `0xD0A60`
  and returns -1;
  **`0x6799A LDI:8 #0xD8,R13; 0x6799C ST R4,@(R13,R8)`** ⇒
  `[file_info+0xD8] = [R14-0x3DC]`.
  `0x6799E`–`0x679AC` writes `[file_info+0xDC]` = 0 or 1 from `[R14-0x008]`.
- `0x7B45A`: `0x7B46A LDI:32 #0x9D325CB0,R4`, `0x7B470 LDI:32
  #0x0007E13A,R12; 0x7B476 CALL:D @R12`, `0x7B48C CALL:D 0x7DC9E`,
  `0x7B498 CALL:D 0x7DCC6`, then reads `[R8+0x44]` (`0x7B4B2`) `[code]`.
  Whether `[R14-0x3DC]` comes from `stss`, `stsz` or another sample table is
  **`[unknown]`** (`[doc claim]`: `KNOWLEDGE-MAP.md` §9b says "the file's own
  sample tables (`0x678AE`, via `0x7B45A`) [inference for the exact table]").
  Settling trace: disassembly of `0x7DC9E`, `0x7DCC6`, `0x7E13A`, `0x7A662`
  and the stack-arg mapping at `0x67940`–`0x67960`; or emulator trace of
  `0x7B45A` with a synthetic file-table blob.
- **Read**: `0x6FC62 LDI:8 #0xD8,R13; 0x6FC64 LD @(R13,R9),R0` (validator,
  §2.2) `[code]`.
- Full literal search: 26 `LDI:8 #0xD8,R13` in the disassembly; only
  `0x6799A` and `0x6FC62` are in `0x67000`–`0x74000` and are followed by
  `ST/LD @(R13,<file_info-like reg>)` `[code]`. All other `0xD8` immediates
  in `0x67000`–`0x74000` are stack offsets (`EXTSB`, e.g. `0x670DE`,
  `0x709CC`, `0x730C8`) or offsets into other structs (e.g. `0x6CEB8`
  computes `R5 = R4 + 0xD8` then reads `[R5+4]`) `[code]`. `LD @(0xD8,Rn)`
  form: 0 occurrences in that range `[code]`.
  **[unknown]**: computed/derived accesses to `[file_info+0xD8]` (register
  loaded from a table rather than `LDI:8`) are not excluded by this search.
  Settling trace: emulator watch on the file_info struct base during
  `0x6F9E0`→`0x678AE`→`0x6FC62`.

### 2.2 Validator — full instruction chain and paths `[code]` + `[emulator]`

Enclosing function prologue `0x6FAB8 STM1 (R8,R9,R10); 0x6FABC ENTER #0x008;
0x6FABE LDI:32 #0x9D290924,R8` ⇒ **playback context base = `0x9D290924`**
(also `0x6FB1A ST R4,@R8 ; 0x9D290924`). `R9` = file_info pointer.
Before the validator: `0x6FBDE ST R0,@(0x10,R8)` (mode), `0x6FC5E
LDI:8 #0x14,R13; 0x6FC60 ST R0,@(R13,R8)` with `R0` set by the
`[ctx+4]` timescale compare chain `0x6FBE2`–`0x6FC42` (values 0..6 in the
delay slots `0x6FC2A`–`0x6FC42`), error path `0x6FC44` (log `0xD2918`,
return -1).

```
0x6FC62  LDI:8   #0xD8,R13
0x6FC64  LD      @(R13,R9),R0          ; [file_info+0xD8] = g
0x6FC66  LDI:8   #0x18,R13
0x6FC68  ST      R0,@(R13,R8)          ; [ctx+0x18] = [0x9D29093C] = g
0x6FC6A  ADD2    #-0x0C,R0             ; index = g-12
0x6FC6C  LDI:8   #0x13,R12             ; 19
0x6FC6E  CMP     R12,R0
0x6FC70  BNC:D   0x0006FC80            ; index >= 19 -> error
0x6FC72  MOV     R0,R13                ; delay slot
0x6FC74  LDI:32  #0x000D2C60,R12      ; delay slot of BNC:D, sets table base
0x6FC7A  LSL     #2,R13
0x6FC7C  LD      @(R13,R12),R12
0x6FC7E  JMP     @R12
```
Table `0xD2C60` (19 words, `0xD2C60`–`0xD2CA8`) `[code]`:
index 0,3,12,18 = `0006FC9A` (valid); all others `0006FC80` (error);
next word `0xD2CAC` is the in-use table of §2.5.

**Error path** `[code]`: `0x6FC80 LDI:32 #0x000D28F4,R4`; `0x6FC86 LDI:32
#0x00197C28,R12; 0x6FC8C CALL @R12` (logger is an empty stub); `0x6FC8E
LDI:8 #0xFF,R4; 0x6FC90 LDI:32 #0x0006FDC8,R12; 0x6FC96 JMP:D @R12`;
delay `0x6FC98 EXTSB R4` ⇒ `R4 = -1`, exit at `0x6FDC8 LEAVE`.
`[emulator]` stock control: g=6 (index 0xFFFFFFFA) and g=31 stop at
`0x6FC80` with PC trace `06FC62,64,66,68,6A,6C,6E,70,72` (§5).

**Valid path** `[code]`: `0x6FC9A LDI:8 #0xDC,R13; 0x6FC9C LD @(R13,R9),R0;
0x6FC9E LDI:8 #0x1C,R13; 0x6FCA0 CMP #0,R0; 0x6FCA2 BEQ:D 0x6FCC4` with
delay `0x6FCA4 ST R0,@(R13,R8)` ⇒ `[ctx+0x1C]=[file_info+0xDC]`;
`0x6FCA6 CMP #0x1,R0; BEQ 0x6FCC4`; else `0x6FCAA` logs `0xD28C8` and
returns -1 via `0x6FDC8`. Then `0x6FCC4 MOV R14,R4; 0x6FCCC CALL:D 0x6ADBE`
(delay `0x6FCCE ADD2 #-4,R4`); `0x6FCD0`–`0x6FD1C` validates fields
(`0xD28A8`, `0xD2880` error logs), sets `[ctx+0x20]` (0/1 from
`[R14-4]+0x178` halfword) at `0x6FD1E`; `0x6FD22 LD @(0x08,R9),R4;
0x6FD26 CMP2 #-1,R4; 0x6FD28 BEQ:D 0x6FDC2` (delay `0x6FD2A LDI:8
#0x24,R13`) ⇒ branch with `R0=0` to `0x6FDC4 ST R0,@(R13,R8)`
(`[ctx+0x24]=0`), return 0.
Otherwise `0x6FD2E ST #1,@(0x24,R8)`; `0x6FD30`–`0x6FD86` validates
`[R9+0xE0]` (0xBB80), `[R9+0xE4]` (0xBB800 or 0x177000), `[R9+0xE8]`
(1/2) with logs `0xD2850`, `0xD2824`, `0xD27F8`; stores `[ctx+0x28]`,
`[ctx+0x30]`, `[ctx+0x2C]`.
Finally `0x6FD9E LDI:8 #0xEC,R13; 0x6FDA0 LD @(R13,R9),R0; 0x6FDA2
LDI:8 #0x34,R13; 0x6FDA4 ST R0,@(R13,R8)` ⇒ `[ctx+0x34]=[R9+0xEC]`;
`0x6FDA6 LDI:8 #0xF0,R13; 0x6FDA8 LD @(R13,R9),R0; 0x6FDAA BRA:D
0x6FDC4` with delay `0x6FDAC LDI:8 #0x38,R13`; `0x6FDC4 ST R0,@(R13,R8)`
⇒ **`[ctx+0x38]` (=`0x9D29095C`) = `[file_info+0xF0]`** (audio samples per
chunk); `0x6FDC6 LDI:8 #0,R4`; `0x6FDC8 LEAVE`.
`[emulator]`: g=12,15,24,30 stop at `0x6FC7E` (JMP @R12) with
`[OUT+0x18]` = `0x0C,0x0F,0x18,0x1E` and table word `0006FC9A` (§5).

### 2.3 COMPLETE `[playback_ctx+0x18]` consumer census `[code]`

`0x9D290924 + 0x18 = 0x9D29093C`. Search performed: all `LDI:8 #0x18,R13`
sites in `0x67000`–`0x74000` (70 sites), all `LDI:32 #0x9D290924,Rx` sites
(28), all `@(0x18,Rn)` forms (0), and all literal `0x9D29093C` references
(`0x6F26A/0x6F270`, `0x72AD4/0x72ADA`). R13 was tracked through each
function and the context register checked for clobber (e.g. `0x71522` uses
R13=0x18 but R8 has been overwritten at `0x71482`/`0x714B2` ⇒ descriptor, not
ctx) `[code]`.

| addr | access | `[code]` effect |
|---|---|---|
| `0x6FC68` | `ST R0,@(0x18,R8)` | only writer: g into ctx |
| `0x6F18E` | `LD @(0x18,R6),R0`, R6=`0x9D290924` | `0x6F190 CMP #0,R0; BEQ 0x6F19C` (nonzero gate); `0x6F194 LDI:8 #0x0C,R13; 0x6F196 LD @(R13,R6),R0; 0x6F198 CMP R5,R0; 0x6F19A BNC 0x6F1A2` ⇒ gate with `[ctx+8]`/`[ctx+0xC]` |
| `0x6F270` | `LDI:32 #0x9D29093C,R12; LD @R12,R9` (`0x6F26A`) | `0x6F272 CMP #0,R9; BNE 0x6F282` gate; `R9=g` is the delay-slot divisor `MOV R9,R5` at `0x6F29A`, `0x6F2B8`, `0x6F2D6`, `0x6F2F4`, `0x6F310`, `0x6F32E`, `0x6F35A` for the repeated `0x26BB6A` double-division chains (with `[ctx+8]` = R8) |
| `0x7043E` | `LD @(0x18,R11),R10`, R11=ctx (`0x703AC`) | `0x70440 CMP #0x2,R10; 0x70442 BLS 0x704B8` (g>2 gate); `0x7045C MOV R10,R5` = divisor of `0x26BC82` called at `0x7045A`; `0x7045E ADD2 #-3,R10; 0x70460 CMP R10,R4` (g-3 compare); trick-position path to `0x70980`/`0x70A30`/`0x70024` |
| `0x70558` | `LD @(0x18,R10),R11`, R10=ctx (`0x704C6`) | `0x7055A CMP #0x2,R11; BLS 0x705CA`; `0x70576 MOV R11,R5` = divisor of `0x26BC82` at `0x70574`; then `0x70980`/`0x70A30`/`0x70024` |
| `0x721FC`,`0x7220A`,`0x7221A`,`0x7222A`,`0x7223A` | `LD @(0x18,R10),R0`, R10=ctx (`0x71C96`) | each computes `MULU R1,R0` with `R1=[ctx+0x08]`; result `MOV MDL,R4` then scaled ×1/×2/×4/×8 by delay slots `0x72206`, `0x72216`, `0x72226`, `0x72236`, `0x72242`; dispatcher table `0xD2D3C` at `0x721EE` from `[0x9D291BB8]`, default `0x72238` |
| `0x722DC`,`0x722EA`,`0x722FA`,`0x7230A`,`0x7231A` | same, R10=ctx | same product scaled ×1/×2/×4/×8 (`0x722E6`, `0x722F6`, `0x72306`, `0x72316`, `0x72322`); dispatcher `0xD2D4C` at `0x722CE`, default `0x72318`; then `0x72324` adds `[0x9D290970]` |
| `0x72ADA` | `LDI:32 #0x9D29093C,R12; LD @R12,R8` (`0x72AD4`) | `0x72ADC CMP #0,R8; BEQ 0x72AEC` gate; `0x72AE0` compares `[ctx+0xC]` (`0x9D290930`) with `[ctx+8]`; `0x72B20 MOV R8,R5` = divisor of `0x26BB6A` at `0x72B1E`; `0x72B22 MULU R8,R4`, `0x72B52 CMP R8,R0`, `0x72B58 LSL #1,R8`; `0x72B6A MULU R11,R9`, `0x72B80 MULU R4,R0`, writes `0x9D2903D0` and `0x9D2903D4` |

**[unknown]**: any consumer that obtains the ctx base through a computed
pointer (no `LDI:32 #0x9D290924`) or reads `0x9D29093C` through a computed
address; also the exact semantics of the `[ctx+0x18]`-dependent quotients
(position in time vs. frame index) are not settled by these instructions.
Settling trace: emulator run of `0x6F24C`, `0x703AC`-function, `0x704C6`-
function, `0x71C90`/`0x721E0`, `0x72AAC` with `[ctx+0x18]` seeded 6/12/15/24/30.

### 2.4 Reader-task GOP descriptors and 30-entry tables `[code]`

- Four descriptors of `0x3E0` bytes at `0x9D290998 + i*0x3E0`; stride proven by
  `MULU #0x3E0` at `0x709A8`, `0x70A48`, `0x70C06`, `0x70DE6`, `0x71898`,
  `0x71B66`, `0x71BBC`, `0x71B9C`; four-descriptor loops (`CMP #0x4`) at
  `0x709AC`, `0x70A4C`, `0x70BF8`, `0x7165E` region, `0x71BFE` `[code]`.
- Fields: `+0x00` state (`0x709A0`, `0x717FC`), `+0x04` from
  `[0x9D291AC4]` (`0x70D80`), `+0x08` remaining capacity `0x300000`
  (`0x709E6`, `0x70C26`, `0x70C82`), `+0x0C` write cursor
  (`0x70A9E`, `0x70ADA`), `+0x18` frame count used as loop bound
  (`0x71794`, `0x718AA`, `0x71B58`, `0x71B94`, `0x71BAC`, `0x71BDA`).
- 30-word (0x78-byte) arrays inside each descriptor, indexed by
  `frame_index<<2`: `+0x1C` (`0x71918`, `0x718F8`), `+0x94` (0x1C+0x78),
  `+0x10C` (`0x7190E`), `+0x278` (`0x718FC`, `0x71B6E`), `+0x2F0`
  (`0x71908`), `+0x368` (`0x71B7E`, `0x71BC4`) `[code]`. `[doc claim]`
  `KNOWLEDGE-MAP.md` §9: "the reader keeps 30 entries per table (+0x1C, +0x94
  are 0x78 bytes apart)" and calls the unit "one group of pictures [inference]".
  **Whether any of these arrays is indexed or sized by the group length
  `[ctx+0x18]` is `[unknown]`**; no `[ctx+0x18]` or `[file_info+0xD8]` read
  was found in `0x70986`, `0x70A36`, `0x70BD8`, `0x70CFE`, `0x70FDA`,
  `0x7185A` `[code]`. Settling trace: emulator watch of descriptor writes with
  g=6 vs 12.
- `0x67A60` builds a separate **30-entry** local table: `0x67A86 LDI:8
  #0x1E,R0; 0x67A88 CMP R0,R11; 0x67A8A BLS 0x67A92` (input count ≤30),
  loop `0x67AAE`–`0x67B48` bounded by `R11`, calls `0x79D1C` at `0x67B10`,
  with `0x300000` capacity and `0x150000` compare `[code]`. Its input `R11`
  comes from register arg R6 of its caller; whether that is g or a chunk count
  is **`[unknown]`** (settling trace: callers of `0x67A60` and emulator with
  synthetic R6).
- Three limit compares `0x70C82`, `0x70F56`, `0x71172` (`0x300000`),
  fourth check `0x70B2A` using `[0x70ACA]-8`; four buffer sizes at
  `0x6E4C2`, `0x6E4D2`, `0x6E4E0`, `0x6E4EE`; no g operand `[code]`.

### 2.5 Display cadence, trick play and neighbouring tables `[code]`

- `0xD2CCC` (8 words: `00071CD2, 00071CE4, 00071CF6, 00071D08, 00071D3C,
  00071D18, 00071D2A, 00071F4E`) used only at `0x71CC6` in `decode_disp`
  (`0x71C90`): `0x71CB6 LD @(0x14,R10),R0` (**[ctx+0x14], a mode index, NOT
  g**), `0x71CC0 CMP #0x7,R0; 0x71CC2 BNC:D 0x71D4C`, `0x71CC6 LDI:32
  #0x000D2CCC,R12`, `0x71CCC LSL #2,R13`, `0x71CCE LD`, `0x71CD0 JMP @R12`.
  Cases set four locals to `(6,0,9,0x60)`, `(0xF,0,0x18,0xF0)`,
  `(8,2,0xC,0x78)`, `(4,4,6,0x3C)`, `(0xC,0,0x14,0xC8)`,
  `(6,0,0xA,0x64)` (and `0x71D3C` → `(6,0,9,0x60)`); `0x71D4C CALL 0x725EA`
  `[code]`. `[unknown]`: what these four locals mean (cadence? `[doc claim]`).
- `0xD2CAC` (8 words: `00070DB6, 00070DBA, 00070DBE, 00070DC2, 00071060,
  00071064, 00071068, 0007106C`) used only at `0x70DAA` (trick play A,
  function `0x70CFE`): `0x70DA2 LD @R12,R0 ; 0x9D291BB8`, `0x70DA4
  CMP #0x4,R0; 0x70DA6 BNC:D 0x70DC6`, `0x70DAA LDI:32 #0x000D2CAC,R12`,
  `0x70DB0 LSL #2,R13`, `0x70DB2 LD`, `0x70DB4 JMP @R12`. With `CMP #0x4`
  only indices 0..3 reach `0x70DB6` (`R0=1`), `0x70DBA` (2), `0x70DBE` (4),
  `0x70DC2` (8); index ≥4 → `0x70DC6 LDI:8 #1,R0`. Values 4..7 of the
  table (`0x71060`–`0x7106C`) are not reachable from this dispatcher
  `[code]`. `0xD2C60` ends at `0xD2CA8`; extending it to index 19+ would hit
  `0xD2CAC` `[code]`.
- `0xD2D3C` (8 words: `000721FA, 00072208, 00072218, 00072228, 000722DA,
  000722E8, 000722F8, 00072308`) used at `0x721EE`; `0xD2D4C` (overlapping
  second half) used at `0x722CE`. Both dispatch on `[0x9D291BB8]` with
  `CMP #0x4` (`0x721E8`, `0x722C8`) and drive the `[ctx+0x18] × [ctx+0x08]`
  scaling of §2.3 `[code]`.
- `0xD2C4C` (bytes `00 00 00 01`) used at `0x71870`; `0x7186A`–`0x7187E`
  copies 4 bytes of it into a local NAL-prefix-like record `[code]`
  (`[doc claim]`: "NAL prefix"/`[guess]` in `PLAYBACK-CODEC-MAP.md`); no g
  operand `[code]`.

### 2.6 Per-frame submit, decode_cc, `0x89E54` `[code]`

- `0x7185A` (`ENTER`-less prologue `0x7185A`): `0x71864 R11=&0x9D290960`;
  `0x71880 CMP #0x4,R4`; `0x71894 MULU #0x3E0,R4; 0x7189A LDI:32
  #0x9D290998,R8`; **`0x718A4 LDI:8 #0x18,R13; 0x718A6 LD @(R14,0x018),R0;
  0x718A8 LD @(R13,R8),R1; 0x718AA CMP R1,R0`** ⇒ reads **descriptor+0x18**
  (frame count), bounds-checks the frame-index stack argument; not
  `[ctx+0x18]`. `0x718B8`–`0x718DA` gets a free picture slot via `0x6A676`;
  `0x718E4`–`0x718F6` zeroes a 0x14-byte record; `0x718F8`–`0x71924` fills it
  from descriptor arrays `+0x278`, `+0x10C`, `+0x1C`, `+0x2F0` indexed by
  `@(R14,0x018)<<2`; `0x71926` increments `[0x9D290960]`; `0x7192C`–`0x7197A`
  NAL-size loop with log `0xD2670`; `0x7197C` `CALL 0x6A74E` (`0x89DBE`,
  `0x892CE`, `0x69E50`) `[code]`.
- `decode_cc` `0x71A18`: `0x71AC4 CALL:D 0x71C2C` → `0x6A81C` →
  `0x893E2` (21-entry result ring `[0x9D313628]`) → `0x89E54`;
  `0x71B06`–`0x71BFC` scans 4 descriptors for state==2, matches
  `[R14-0x14]` against `[desc+0x278+j*4]`, clears `[desc+0x368+j*4]`; loops
  bounded by `[desc+0x18]`; `0x71C0A` exit path. No `0xD8`, `0x9D290924` or
  `0x9D29093C` reference in `0x71A18`–`0x71C90` `[code]`.
- `0x89E54` copies result records `[0x9D31364C]+idx*0x60`: index ≥9 → -1,
  valid bit at `+4`, PTS at `+0xC`, `+0x40`→dest+4, `+0x10`→dest+0xC,
  `LDUH +0x44`→dest+0x10 `[code]`. No g or audio-per-chunk read in
  `0x89E54`–`0x89EDE` `[code]`.
- `0x89DBE`/`0x89E1E`–`0x89E32` writes the codec-relative address
  `physical − [0x9D325EF0] + 0xC00000`; inverse `0x89C78`–`0x89C92`; no g
  operand `[code]`.
- **[unknown]** by address: whether any of `0x7185A`, `0x71A18`, `0x89E54`,
  `0x89DBE`, `0x89E1E` reaches g through a computed pointer or through
  codec-side state not visible in FR code. Settling trace: emulator run of
  `0x7185A` and `0x71A18` with `[ctx+0x18]`=6 vs 12 and compare descriptor/
  record writes; plus a read of the codec program `0xB1400`–`0xCD224`
  (`[guess]` "looks encrypted" in earlier docs).

### 2.7 Other group-length arithmetic on the playback side `[code]`

The complete set found: `0x6FC6A/0x6FC6E/0x6FC70` (index = g-12, range 19,
table `0xD2C60`), the `[ctx+0x18]` consumers of §2.3, and the `0xD2D3C`/
`0xD2D4C` scaling chains. No other `ADD2 #-0x0C` + `LDI:8 #0x13` pair, no
other 19-entry table, and no other `0x9D29093C` literal exists `[code]`.
Computed accesses `[unknown]` (same trace as §2.3).

---

## 3. AUDIO PER CHUNK

### 3.1 Exact instruction-level trace of `0x67736`–`0x67860` `[code]` + `[emulator]`

Inside function `0x67084` (`ENTER #0x048`), `R8` = file_info-like struct;
`[R8+0xE0]` = audio timescale, `[R8+0xCC]` = media timescale,
`[R8+0xF0]` = audio samples per chunk (written here). Preceding instructions:
`0x67732 LDI:8 #0xE0,R13; 0x67734 LD @(R13,R8),R0`.

**Outer branch** (`[R8+0xE0] == 0xBB80 = 48000`):
```
0x67736  LDI:20 #0x0BB80,R1
0x6773A  CMP     R1,R0
0x6773C  BNE:D   0x000677C0        ; not 48000 -> inner-branch check
0x6773E  LDI:8   #0xCC,R13         ; delay slot
0x67740  LD      @(R13,R8),R4      ; media timescale
0x67742  CMP     #0x61A8(25000),R4 ; 0x67748 BEQ 0x67798 -> 0x5A00
0x6774A  CMP     #0x61A8,R4 ; 0x67750 BHI 0x6776C (>25000 branch)
0x67752  CMP #0x960(2400)   ; 0x67758 BEQ 0x677A2  -> 0x5DC0
0x6775A  CMP #0x3A98(15000); 0x67760 BEQ 0x6778E  -> 0xBBB0
0x67762  CMP #0x5DC0(24000); 0x67768 BEQ 0x67784  -> 0x5DD8
0x6776A  BRA 0x677AC                 ; else outer error
0x6776C  CMP #0x7530(30000); 0x67772 BEQ 0x67784 -> 0x5DD8
0x67774  CMP #0xC350(50000); 0x6777A BEQ 0x67798 -> 0x5A00
0x6777C  CMP #0xEA60(60000); 0x67782 BNE 0x677AC ; else outer error
0x67784  LDI:20 #0x05DD8(24024),R0 ; 0x67788 LDI:8 #0xF0,R13; 0x6778A BRA:D 0x677C0; delay 0x6778C ST R0,@(R13,R8)
0x6778E  LDI:20 #0x0BBB0(48048),R0 ; 0x67792 LDI:8 #0xF0,R13; 0x67794 BRA:D 0x677C0; delay 0x67796 ST R0,@(R13,R8)
0x67798  LDI:20 #0x05A00(23040),R0 ; 0x6779C LDI:8 #0xF0,R13; 0x6779E BRA:D 0x677C0; delay 0x677A0 ST R0,@(R13,R8)
0x677A2  LDI:20 #0x05DC0(24000),R0 ; 0x677A6 LDI:8 #0xF0,R13; 0x677A8 BRA:D 0x677C0; delay 0x677AA ST R0,@(R13,R8)
0x677AC  LDI:32 #0x000D0B78,R4 ; 0x677B2 CALL 0x197C28 (logger stub)
         ; "ERROR## format: not support media time scale"
0x677BA  LDI:8 #0xFF,R4; 0x677BC BRA:D 0x678A6; delay 0x677BE EXTSB R4  -> return -1
```
**Inner branch** (`[R8+0xE0] == 0x5DC0 = 24000`):
```
0x677C0  LDI:8 #0xE0,R13; 0x677C2 LD @(R13,R8),R0
0x677C4  LDI:20 #0x05DC0,R1; 0x677C8 CMP R1,R0
0x677CA  BNE:D 0x0006784E           ; neither 48000 nor 24000 -> 44100 check
0x677CC  LDI:8 #0xCC,R13
0x677CE  LD @(R13,R8),R4
0x677D0  CMP #0x61A8; 0x677D6 BEQ 0x67826 -> 0x2D00
0x677D8  CMP #0x61A8; 0x677DE BHI 0x677FA
0x677E0  CMP #0x960;   0x677E6 BEQ 0x67830 -> 0x2EE0
0x677E8  CMP #0x3A98;  0x677EE BEQ 0x6781C -> 0x5DD8
0x677F0  CMP #0x5DC0;  0x677F6 BEQ 0x67812 -> 0x2EEC
0x677F8  BRA 0x6783A                ; inner error
0x677FA  CMP #0x7530;  0x67800 BEQ 0x67812 -> 0x2EEC
0x67802  CMP #0xC350;  0x67808 BEQ 0x67826 -> 0x2D00
0x6780A  CMP #0xEA60;  0x67810 BNE 0x6783A ; inner error
0x67812  LDI:20 #0x02EEC(12012),R0; 0x67816 LDI:8 #0xF0,R13; 0x67818 BRA:D 0x67862; delay 0x6781A ST R0,@(R13,R8)
0x6781C  LDI:20 #0x05DD8(24024),R0; 0x67820 LDI:8 #0xF0,R13; 0x67822 BRA:D 0x67862; delay 0x67824 ST R0,@(R13,R8)
0x67826  LDI:20 #0x02D00(11520),R0; 0x6782A LDI:8 #0xF0,R13; 0x6782C BRA:D 0x67862; delay 0x6782E ST R0,@(R13,R8)
0x67830  LDI:20 #0x02EE0(12000),R0; 0x67834 LDI:8 #0xF0,R13; 0x67836 BRA:D 0x67862; delay 0x67838 ST R0,@(R13,R8)
0x6783A  LDI:32 #0x000D0B48,R4 ; 0x67840 CALL 0x197C28
         ; "ERROR## format: not support media time scale"
0x67848  LDI:8 #0xFF,R4; 0x6784A BRA:D 0x678A6; delay 0x6784C EXTSB R4 -> -1
```
**44100 branch**: `0x6784E LDI:8 #0xE0,R13; 0x67850 LD @(R13,R8),R0;
0x67852 LDI:20 #0x0AC44,R1; 0x67856 CMP R1,R0; 0x67858 BNE 0x67862;
0x6785A LDI:20 #0x05622(22050),R0; 0x6785E LDI:8 #0xF0,R13;
0x67860 ST R0,@(R13,R8)`. If `[R8+0xE0]` is neither 48000, 24000 nor 44100,
control reaches `0x67862` with **`[R8+0xF0]` not written and no error log**
`[code]`, `[emulator]` (seed `E0=09999 CC=061A8 F0=DEADBEEF STOP@067862`).

**After the store** `0x67862 LD @R8,R4; 0x67864 LD @(0x10,R8),R5;
0x67868 CALL:D 0x7AEC0` (delay `0x67870 MOV R10,R6`); `0x67872 CMP #0,R4;
0x67874 BEQ 0x6788A`, else `0x67876` logs `0xD0B18` ("ERROR## format:
mp4f_get_sample_count (audio)") and returns -1; `0x6788A` checks
`[R14-0x008]`, `0x67890` logs `0xD0AF4` ("ERROR## format: sample count = 0")
and returns -1, else `R4=0` at `0x678A4`; `0x678A6 LEAVE` `[code]`.

`[emulator]` stock control (§5 run D): all 7 outer constants, all 6 inner
constants, the 44100 case, and both error paths were reproduced with exact
PC traces and resulting `[INFO+0xF0]` values.

### 3.2 Every consumer of `[R9+0xF0]` / `[R8+0x38]` `[code]`

Search: all `LDI:8 #0xF0,R13` in `0x67000`–`0x74000` = 10 sites (9 stores in
the audio routine above, 1 read), all `LDI:8 #0x38,R13` = 8 sites, all
`9D29095C` literal refs = 4 `[code]`.

| addr | access | effect |
|---|---|---|
| `0x6FDA6`/`0x6FDA8`/`0x6FDC4` | `LD @(0xF0,R9),R0` → `ST R0,@(0x38,R8)` (delay `0x6FDAC LDI:8 #0x38,R13`) | `[ctx+0x38]` = `[0x9D29095C]` = `[file_info+0xF0]`; skipped when `[file_info+8] == -1` (`0x6FD28`), then `0x6FDC2 R0=0; 0x6FDC4 ST R0,@(0x24,R8)` |
| `0x7140E`/`0x71524` | `LDI:32 #0x9D29095C,R12; LD @R12,R1` | compares with `[audiodesc+0x18]` (`0x7140C`/`0x71522`); equal → `0x71424`/`0x7153A` sets state 1 and copies `[desc+0x1C]` to `[R10+0x1118]`; unequal → memset (`0x6935E`) and `R6=0x28`, log/error path |
| `0x73036` | `LD @(0x38,R10),R0`, R10=ctx (`0x72FD0`) | `0x7303A ADD R4,R0` (with `[desc+0x1C]`), `0x7303C CMP R1,R0` against `[desc+0x18]`; `0x7303E BNC 0x73062` gate, then `0x732A6`/`0x7338A`/`0x73594` paths |
| `0x727A8` | `LD @(0x38,R10),R7`, R10=ctx (`0x72736`) | delay slot of `0x727A6 CALL:D 0x6EBE8` ⇒ R7 = argument; `0x6EC08 ST R7,@(0x0C,R8)` ⇒ `[0x9D2903BC]` = audio-per-chunk; then `0x727AA CALL 0x6EA90` |
| `0x6EC48` getter | `0x6EC60 LD @(0x0C,R1),R0; 0x6EC64 ST R0,@R7` | returns `[0x9D2903BC]` as 4th out param; called only at `0x5C0E2` (`0x5C0DC LDI:32 #0x0006EC48,R12`) |
| `0x5C124`/`0x5C12C` | `LD @(R14,-0x004),R0; LDI:32 #0x9D1E24A4,R12; ST R0,@R12` | copies audio-per-chunk into global `0x9D1E24A4` |
| `0x5C130`–`0x5C19E` | compares `[R14-0x004]` (= audio-per-chunk) with `0x5DD8, 0xBBB0, 0x5A00` (when `[ctx-ish +0]=0xBB80`) or `0x2EEC, 0x5DD8, 0x2D00` (when 0x5DC0) | selects `R8 = 0..3` passed as stack arg at `0x5C1AC ST R8,@(R15,0x00)` to `0x136AE6` (call `0x5C1AA`) |
| `0x5BCB2` | `LD @R4,R0 ; 0x9D1E24A4` | compares with `0x5DD8`, `0xBBB0`, … and selects constants `0x00D6CA91`, `0x01AD9524`, … (`0x5BCBC`, `0x5BCCE`) |
| `0x5C052`, `0x5C2E6` | `LD @R12,R0 ; 0x9D1E24A4` | `0x5C054 CMP R0,R8; BLS` gate; `0x5C2F0 LSL #1,R0; 0x5C2F2 MULU R1,R0` with `[0x9D1E24A8]` |
| `0x5BA38`, `0x5BE0E` | `ST R0,@R12 ; 0x9D1E24A4` | init/reset writers of the same global |
| `0x6FDAC` | `LDI:8 #0x38,R13` (delay of `0x6FDAA`) | sets offset for `0x6FDC4` store (above) |

`0x731A4`/`0x7326A`/`0x731C4`/`0x7328A` (`LD @(0x38,R8),R1/R13`) read
**descriptor+0x38** (R8 is a 0x3E0 descriptor there), not `[ctx+0x38]`;
`0x731A8` computes `[ctx+8] × [desc+0x38] + [desc+0x18]` and stores to
`[desc+0x18]`, `0x731C4` uses `[desc+0x38]-1` to index `[desc+0x12C + i*4]`
and writes `[desc+0x400]` `[code]`.

### 3.3 Does ANY of that read the group length? `[code]` + `[unknown]`

**Proven**: no instruction in `0x67736`–`0x67860` reads `0xD8`, `0x9D29093C`,
`0x9D290924`, or `[ctx+0x18]`; the branches are exclusively on
`[R8+0xE0]` and `[R8+0xCC]` timescale constants `[code]`. The validator's
only use of `[file_info+0xF0]` (`0x6FDA8`) copies it to `[ctx+0x38]`; the
copy is not gated on `[ctx+0x18]` (it is gated on `[file_info+8] == -1` at
`0x6FD28`) `[code]`. `[emulator]` §5 run D varied timescales with g not seeded
and reproduced every audio constant, showing the selection is timescale-driven
in the harness `[emulator]` (this is not a camera claim).
**[unknown]**: whether some *other* path (e.g. `0x7AEC0` called at `0x6786E`,
`0x7B45A` sample-table parsing, codec-side state) derives the audio count from
the group length, and whether the camera's audio plays for a 6-frame clip.
Settling traces: emulator trace of `0x7AEC0`/`0x7B45A` with synthetic tables;
USB read of `[file_info+0xD8]`, `[file_info+0xF0]`, `[ctx+0x18]`, `[ctx+0x38]`
for an actual 6-frame clip; camera playback test. `[camera]` facts quoted
separately: `GOP720` (15-frame chunks) played **WITH SOUND**
(`KNOWLEDGE-MAP.md` line 304); `[camera]` 64 Mbps 1080p GOPs are 4.18–4.51 MB
(`PLAYBACK-DEEP-DIVE.md` §6). These are **not** used here to infer anything
about audio or about a 6-frame group.

---

## 4. Which consumers are affected by g = 6, 12, 15, 24, 30 `[code]` + `[emulator]`

**`[emulator]` stock validator control** (§5): g=6 → `0x6FC80` (reject,
R4=-1); g=12,15,24,30 → `0x6FC7E` (`JMP @R12` with `R12=0x0006FC9A`);
`[ctx+0x18]` was written to `6,0xC,0xF,0x18,0x1E` in the respective runs.

**`[code]` arithmetic (pure integer results from the proven expressions)**:

| consumer | expression | g=6 | 12 | 15 | 24 | 30 |
|---|---|---|---|---|---|---|
| `0x64008`–`0x6405C` leaves (`R9 = const/g`), const by mode index 0..6 = `5760,14400,7200,3600,5760,12000,6000` | `const/g` | e.g. idx0: 960 | 480 | 384 | 240 | 192 (full matrix for idx0..6: `[960,2400,1200,600,960,2000,1000]`, `[480,1200,600,300,480,1000,500]`, `[384,960,480,240,384,800,400]`, `[240,600,300,150,240,500,250]`, `[192,480,240,120,192,400,200]`) |
| `0x641D6`–`0x64234` leaves (`R9 = const/g`) | same constants/table `0xCFCD8` | same matrix (additive term in bytes/s) |
| `0x661A2`–`0x6620C` | `(HQ_bytes_per_s × g)/fps_const`, fps_const ∈ `{23,59,29,14,50,25,24}` by mode index (table `0xCFD48`) | linear in g; HQ not seeded here ⇒ `[code]` expression only |
| `0x8A0A6`–`0x8A0B6` | `(g<<8)\|0x15` halfword at `[0x9D325EEC]+0x1B8A` | `0x0615` | `0x0C15` | `0x0F15` | `0x1815` | `0x1E15` |
| `0x6581C` | accept if `counter < g` | threshold 6 | 12 | 15 | 24 | 30 |
| `0x6CBB8`/`0x6CBD2`/`0x6CC00` | 32-entry table rounds values to multiples of g | multiples of 6 | of 12 | of 15 | of 24 | of 30 |
| `0x6FC6A`/`0x6FC6E`/`0x6FC70`/`0xD2C60` | index = g−12, valid iff index ∈ {0,3,12,18} | reject | valid | valid | valid | valid |
| `0x7043E`/`0x70558` | `CMP #2,g; BLS` gate, `R5=g` divisor of `0x26BC82`, `g−3` compare | passes gate | passes | passes | passes | passes |
| `0x6F270`/`0x72ADA` | `R9=g`, `R8=g` as divisor of `0x26BB6A` and multiplier | divisor 6 | 12 | 15 | 24 | 30 |
| `0x721FC`…`0x7231A` | `g × [ctx+0x08]` then ×1/2/4/8 | linear in g |

**[unknown]**: the camera-visible outcome for any of these values, whether the
encoder accepts g=6 (`0x63D02` returns 6 only if `0x63D16` is changed, which
is not in the base build), whether the file's `[file_info+0xD8]` would then be
6, and whether the H.264 encoder/codec program `0xB1400`–`0xCD224` has its own
GOP limits. Settling traces: build+record (Claude Code side) with
`0x63D16=6`, off-card `stsz`/`stss` measurement, USB read of
`[file_info+0xD8]`/`[ctx+0x18]`, and emulator runs of §2.3 consumers with
seeded g values.

---

## 5. Emulator runs (stock control first) `[emulator]`

Harness: `%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\ConsumerCensus.java`,
compiled against `tools\nikon-firmware-tools\Java\Emulator\batch_build\NikonEmulator.jar`
(`javac -cp … -d …`), run as
`java -cp "<jar>;<tmpdir>" ConsumerCensus <decoded stock image>`.
Logs: `consumer-census-stock.txt` (asset run with extra breakpoints) and
`consumer-census-stock2.txt` (final run). Seeds/stubs: `DebuggableMemory(false)`,
`mem.loadFile(image, 0x40000, false)`, `FrCPUState(STOP=0x9D380020)`,
`Platform(new MasterClock())`, `FrEmulator`, `FrInterruptController`,
`BreakPointCondition`, `emu.onClockTick()`; RAM maps
`0x9D1E0000/0x10000`, `0x9D260000/0x10000`, `0x9D310000/0x10000`,
`0x9D380000/0x20000`, `0x9D970000/0x80000`, `0x68000000/0x10000`,
`0x00D40000/0x40000`; `SP0=0x9D390000`, `INFO=0x9D381000`,
`OUT=0x9D382000`, `FRAME=0x9D389000`; `R14=FRAME` for audio runs; no
peripheral stubs other than the memory maps. **Stock image = decoded stock
bytes, no patch bytes written to any file**; all in-memory byte writes were
limited to synthetic RAM seeds.

- **Run A (validator stock control)**: start `0x6FC62`, `R8=OUT`, `R9=INFO`,
  breaks at `0x6FC7E`, `0x6FC80`, `0x6FC9A`, 200 ticks.
  g=6 → `STOP@06FC80`, PCs `06FC62,64,66,68,6A,6C,6E,70,72`;
  g=12/15/24/30 → `STOP@06FC7E`, PCs
  `06FC62,64,66,68,6A,6C,6E,70,72,74,7A(×3),7C`, table word `0006FC9A`;
  g=31 → `STOP@06FC80` with the same short PC trace as g=6. `[OUT+0x18]`
  = `6,C,F,18,1E,1F` respectively.
- **Run B (getter `0x63D02` stock control)**: start `0x63D02`, `R4=mode`,
  `RP=STOP`, break at `STOP`, 60 ticks. mode 0..8 → R4 =
  `12,30,15,15,12,24,12,12,12`; exact leaf PCs e.g. mode 0:
  `063D02,04,06,08,0E(×3),10,12,14(×2),16,32`; mode 7/8:
  `063D02,04,06,30,32`.
- **Run C (getter `0x63D34` stock control)**: `R5=mode` 0..8 → R4 =
  `0,1,0,0,0,1,0,0,0`.
- **Run D (audio `0x67732` stock control)**: start `0x67732`, `R8=INFO`,
  `[INFO+0xE0]`/`[INFO+0xCC]` seeded, `[INFO+0xF0]=0xDEADBEEF` sentinel,
  breaks `0x677AC`(outer error), `0x6783A`(inner error), `0x67862`(after
  store), 200 ticks. Results (exact PCs in `consumer-census-stock2.txt`):
  - E0=`0BB80`: CC=`061A8`→`F0=00005A00`, `07530`/`05DC0`/`0EA60`→`00005DD8`,
    `03A98`→`0000BBB0`, `00960`→`00005DC0`, `0C350`→`00005A00`,
    `09999`→`STOP@0677AC` with `F0=DEADBEEF` (outer error path).
  - E0=`05DC0`: CC=`061A8`→`00002D00`, `07530`/`05DC0`/`0EA60`→`00002EEC`,
    `03A98`→`00005DD8`, `00960`→`00002EE0`, `0C350`→`00002D00`,
    `09999`→`STOP@06783A` with `F0=DEADBEEF` (inner error path).
  - E0=`0AC44` (any CC) → `F0=00005622`, stop `067862`;
    E0=`09999` → `F0=DEADBEEF`, stop `067862` (no error, no write).
  All successful cases stop at `067862`; their PC traces include the exact
  compare chain (e.g. E0=BB80, CC=61A8: `067732,34,36,3A,3C,3E,40,42,46,48,
  798,79C,79E,7A0,7C0,C2,C4,C8,CA,CC,84E,850,852,856,858`).
- No patch-byte variant was built or flashed; the earlier
  `Group6MinProof`/`Group6Proof` results (base −6, widened range, table edits)
  are `[emulator]` facts quoted in `docs/PLAYBACK-1080-GROUP6.md` §3.2 and are
  not re-run here.

---

## 6. Which path is which, and what 6 instead of 12 changes `[code]` + `[doc claim]`

**Path classification `[code]` + `[unknown]`:** every address in §1 lies in
`0x62xxx`–`0x8Axxx`, with the recorder caller chains traced in §1.2–1.4
`[code]`; whether any of those functions is also reached at power-on, menu or
updater is `[unknown]` (last item below). The enumerated patch-DB sites of ids
8,24,40,53,54,56–61,68,70,90,93,96,100 contain **no** site at
`0x63D16`, `0x63D1A` (except 96), `0x6FC6A`, `0xD2C60`, `0xD5C00`,
`0xDFFFC`, or in `0x67000`–`0x74000` `[code]`. Hook region `0xD5C00` and
word `0xDFFFC` are patch 100 only and **must not be touched**; boot code and
`0xE0000` up are outside this census and untouched `[code]` (context rule).
Whether `0x6A16E`/`0x89F9E`/`0x6EBE8` are also invoked at power-on or by the
updater is **`[unknown]`** (their only literal callers are `0x64D8E`,
`0x6A292`, `0x727A6` respectively `[code]`; computed calls are not proof of
absence). Settling trace: emulator/`FrCPUState` trace of the boot and updater
paths to these function pointers; xref of pointer tables containing
`0x0006A16E`, `0x00089F9E`.

**What `0x63D16` = 6 (instead of 12) changes, code-proven only `[code]`:**
1. `0x63D02` case-0 return value is 6 (from `C064`); provenance: `0x63D16` is
   the delay-slot instruction of `0x63D14 BRA:D` reached only via
   `0xCFC84[0]` when mode index = 0 `[code]`, `[emulator]` run B.
2. All four callers (`0x63FDE`, `0x641AA`, `0x64A6A`, `0x6CB84`) receive 6
   instead of 12 ⇒ `R5` divisor 6 at `0x63FE2`/`0x641AE`, `[0x9D28A53C]`=6
   from `0x64A70`, `R10`=6 at `0x6CB88` `[code]`.
3. Remaining-time estimate: `R9 = const/6` instead of `const/12` (doubles that
   additive bytes/s term in `0x640A2`) `[code]`; size estimate: same change in
   `0x6427A ADD R9,R10` `[code]`.
4. `0x66186` reads 6 ⇒ `(HQ_bytes_per_s × 6)/fps_const` at `0x661A2`…
   (halves the product term relative to 12) `[code]`.
5. `0x8A0B6` writes `0x0615` instead of `0x0C15` to codec config `+0x1B8A`
   `[code]` (via `0x64D7C`→`0x6A27C`→`0x8A0A6`).
6. `0x6581C` chunk accept threshold becomes 6; arrays in `0x657FE` are
   fixed 30-slot, so fewer entries are filled `[code]`.
7. `0x6CBB8` etc. round the 32-entry table to multiples of 6 instead of 12
   `[code]`.
8. `0x6CB98` (second getter `0x63D34`) is **unchanged** by the value: it uses
   the mode index `R5` (`0x6CBA0`), not g `[code]`.
9. Playback validator (`0x6FC6A`–`0xD2C60`) rejects 6 on stock bytes
   `[emulator]` run A; `[ctx+0x18]` would be 6 if reached, but on stock code
   the valid path is not reached `[emulator]`. No playback-side consumer of
   `[ctx+0x18]` is modified by changing `0x63D16` `[code]`.

**Risk names for any program-flow change at these addresses (context rule,
not a proposal)** `[code]` + `[unknown]`: `0x6FC6A` changes a computed
jump-table index (wrong index → jump to data/unrelated code); `0x6FC6C` changes
the `CMP/BNC` outcome (range 19→25 would read `0xD2CAC` = in-use table);
`0xD2C78`/`0xD2C84` are jump-table entries (branch targets) whose change
redirects the validator dispatch; `0x63D16` is a value immediate but changes
the codec-config halfword and four arithmetic chains (§6.2–7) — recovery from
a bad main program is not proven (`[doc claim]` `BRICK-SAFETY.md` correction).
No change proposed at `0xD5C00`, `0xDFFFC`, boot code or `0xE0000` up.

**Split camera test requested by Claude Code `[doc claim]` (parent request,
not a camera result)**: build 1 = **only** the playback acceptance change, with
`0x63D16` left stock; old 30/15/12-frame clips must still play. Affected users
in build 1 are the validator (`0x6FC6A`/`0x6FC6C`/`0xD2C60`) only — none of
§1 is touched. Build 2 adds `0x63D16`; affected users are **all** of
§6.2–7 (remaining-time estimate, size estimate, `[0x9D28A53C]` chunk-end and
file-writer path, `0x66150` encoder-size arithmetic, `0x6A16E`/`0x89F9E`
codec config halfword, `0x6CA28` 32-entry table), **not only 1080p24**.
Whether any 1:1/crop code is affected is `[unknown]` (§1.6).
`[camera]` facts quoted, not used to infer: `GOP720` plays with sound; 64 Mbps
1080p GOPs are 4.18–4.51 MB.

---

## 7. Explicit `[unknown]` list BY ADDRESS + settling trace

1. `0x63D16`/`0xCFC84[0]` — which capture-mode *number* (1080p24, 1080p30,
   720p, 1:1 crop) selects index 0: `[unknown]`. Trace: writer of
   `[settings+0x10]` = `[[0x63498`-arg+4]+0x10]` (`0x62FD2`, `0x631F4`),
   writer of `[R14+0x1C]` stack arg of `0x62CFA` (`0x62D3A`), caller of
   `0x63498` (no direct ref), tables `0xCED6C`, `0xCED98`, `0xCFD48`,
   `0x35C5D8`, ROM strings `0x6F0640`, writer of `[0x9D28FDCC]` (`0x6CB12`).
2. `0x7B45A`/`0x7DC9E`/`0x7DCC6`/`0x7E13A` — which sample table produces
   `[R14-0x3DC]`→`[file_info+0xD8]`: `[unknown]`. Trace: disassemble those
   functions and the stack-arg setup `0x67940`–`0x67960`; emulator with a
   synthetic table blob.
3. `0x9D29093C` computed consumers: `[unknown]`. Trace: emulator watch on
   `0x9D290924` with g=6/12/15/24/30 in `0x6F24C`, `0x703AC`, `0x704C6`,
   `0x71C90`, `0x721E0`, `0x72AAC`.
4. `0x65812`/`0x65686` — semantics of `0x6999E` (called `0x64A88`) and the
   exact chunk-end condition at `0x65686`: `[unknown]`. Trace: disassemble
   `0x6D412` (called `0x699B8`), `0x65E14`, `0x65AA4`; emulator run of
   `0x657FE` with a synthetic frame counter.
5. `0x6A16E`/`0x89F9E` — whether codec config `+0x1B8A` halfword encodes the
   GOP length and whether codec hardware reads it: `[unknown]`. Trace: codec
   program `0xB1400`–`0xCD224` (encrypted-looking `[guess]` in earlier docs),
   or a USB read of `0x50014xxx`/`0x9D325EEC` config during recording.
6. `0x67736`–`0x67860` — whether any path outside this range ties audio count
   to g: `[unknown]`. Trace: `0x7AEC0` (`0x6786E`), `0x7B45A`, USB read of
   `[file_info+0xD8]`, `[file_info+0xF0]`, `[ctx+0x18]`, `[ctx+0x38]` for a
   6-frame clip; camera audio test.
7. `0xD2CCC` case constants / `[ctx+0x14]` meaning, `0xD2D3C`/`0xD2D4C`
   dispatch index `[0x9D291BB8]` meaning: `[unknown]`. Trace: writers of
   `[ctx+0x14]` (`0x6FC60`, `0x6FC22`–`0x6FC42` chain) and of
   `[0x9D291BB8]`, plus emulator runs of `0x71C90` with each case.
8. `0x67A60` — whether its ≤30 input `R11` is the group length or a chunk
   count: `[unknown]`. Trace: callers of `0x67A60`, emulator with synthetic R6.
9. `0x7185A`, `0x71A18`, `0x89E54`, `0x89DBE`, `0x89E1E` — any g dependency
   via computed pointer/codec state: `[unknown]`. Trace: emulator runs with
   `[ctx+0x18]`=6 vs 12 and compare descriptor/record writes.
10. `0x70DB6`–`0x70DC2` / after `0x71060`–`0x7106C`: what the trick-play
    dispatcher does after those targets (`[doc claim]` unknown #7 in
    `PLAYBACK-1080-GROUP6.md` §6): `[unknown]`. Trace: disassemble
    `0x70CFE`/`0x70FDA` chains and `0x71060`–`0x7106C`.
11. Whether H.264 level 4.1 is checked during playback, decoder throughput at
    64 Mbps: `[unknown]` (no `0x29` level literal or bitrate-derived level
    write found in the MP4 writer `[doc claim]` `BITRATE-80-CHECK.md` §1.3).
12. `0x6A16E`/`0x89F9E`/`0x6EBE8` invocation at power-on/menu/updater:
    `[unknown]` (only literal callers `0x64D8E`, `0x6A292`, `0x727A6`
    `[code]`). Trace: boot/updater emulator trace and pointer-table xref.

---

## 8. Tagged summary (≤300 words)

`[code]` `0x63D16` is the delay-slot `LDI:8 #12,R4` of case 0 of getter
`0x63D02` (table `0xCFC84`, `CMP #7`), selected by mode index 0; the index
comes from `[config+0x14]` (`0x63FE0`, `0x641AC`, `0x64A6C`) produced by
`0x6322C` via table `0xCED98` from `[settings+0x10]`, and, at `0x6CB12`, from
timescale 24000 at `[0x9D28FDCC]`. Which capture mode that is remains
`[unknown]`; `KNOWLEDGE-MAP.md` line 207 is `[doc claim]`. `[code]` The value
feeds **four** callers, not just the encoder: `0x63FDE` (remaining-time
`const/g` at `0x64008`–`0x6405C`), `0x641AA` (size estimate `0x641D6`–`0x642E6`),
`0x64A70` (`[0x9D28A53C]`), and `0x6CB84` (32-entry table rounding).
`[code]` `[0x9D28A53C]` is read at `0x65812` (chunk accept),
`0x66186`, `0x64D7C`→`0x6A27C`→`0x8A0A6` (codec halfword `(g<<8)|0x15` at
`+0x1B8A`); `0x6CB98` second getter uses the mode index, not g. `[code]` No
1:1/crop patch site overlaps these structs. `[code]` Playback writes
`[file_info+0xD8]` at `0x6799C`, reads it at `0x6FC64`, stores g at
`0x6FC68`; `0xD2C60` accepts 12/15/24/30. `[code]` `[ctx+0x18]` consumers:
`0x6F18E`, `0x6F270`, `0x7043E`, `0x70558`, `0x72ADA`, and ten
`0x721FC`–`0x7231A` multiply sites; display cadence `0xD2CCC` is indexed by
`[ctx+0x14]`. `[code]` Audio `0x67736`–`0x67860` uses only timescales
(`+0xE0`, `+0xCC`), writes `+0xF0`, copied at `0x6FDA8`/`0x6FDC4`; no g read.
`[emulator]` Stock control: validator rejects 6/31, accepts 12/15/24/30;
getters and all audio constants reproduced with exact PCs. `[camera]`
`GOP720` (15-frame chunks) played with sound; 64 Mbps GOPs 4.18–4.51 MB.
`[unknown]` Mode naming, sample-table origin, computed consumers, codec
config meaning, camera outcomes — each with a trace in §7.

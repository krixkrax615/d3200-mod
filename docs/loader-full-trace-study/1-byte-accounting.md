# 1. Byte accounting, copy blocks and run-address disassembly of `resident.bin`

Agent A (item 1) of the `docs/LOADER-FULL-TRACE.md` study. Read-only static/byte study; no USB, no SD card, no build/flash, no commit/push. Only this file was created in the repo; every generated artifact is under `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent1\`.

**Tags.** `[code]` = disassembly, bytes, repo tools or emulator Java sources / emulator disassembler output; `[emulator]` = harness run; `[camera]` = camera observation quoted from a project note; `[doc claim]` = quoted project note, not code proof; `[unknown]` = not settled. No inferred causes/predictions are presented as answers. Computed calls are not proof of absence. No `[emulator]` result is promoted to `[camera]`; there are no `[camera]` claims in this file.

**Sources read first (not repeated here):** `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`, `docs/RECOVERY-DEEP.md`, `docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`.

**Inputs** `[code]`: `resident.bin` 131,072 B (0x20000) loaded at 0xE0000, so `file_offset = address - 0xE0000` (mem 0xE0000-0xFFFFF, file 0x0-0x1FFFF); `resident.asm` (60,684 instructions, linear `CODE:16` sweep 0xE0000-0xFFFFF); `ramcode.asm` (17,733 instructions at run 0x800813D0-0x8008BCD7); `ramcode.bin` (43,272 B at 0x800813D0), `ramdata.bin` (1,320 B at 0x8008BCD8); `res.dfr.txt` / `ram.dfr.txt`; main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`; decoded stock image `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`. ROM data is big-endian; `INT #0x40` uses `TBR+0x3FC-imm*4` (`docs/RECOVERY-DEEP.md` §3.1 `[doc claim]`, emulator `FrInterruptController` `[code]`).

---

## (a) Complete byte classification of 0x0-0x1FFFF

### Method (explicit)

1. `[code]` Byte-level scans of all 131,072 bytes: constant runs, 0xFF runs, printable ASCII runs (>=4 chars), NUL-terminated strings, aligned big-endian 32-bit word clusters.
2. `[code]` `resident.asm` parsed by fixed columns (address 0-7, hexcode 10-23, mnemonic 24+). It has exactly 60,684 instructions, no gaps, covering every byte as `CODE:16`; therefore a linear disassembly boundary is **not** a code/data discriminator. Counter-example `[code]`: the ramdata strings at run 0x8008BCD8 disassemble as valid instructions (`413A LDUH @(R14,0x26),R10`, see `rdata-code-wa.asm`).
3. `[code]` Static direct-control-flow reconstruction: BFS over instruction boundaries, successors = fall-through plus direct `CALL`/`BRA`/conditional-branch targets; `RET`/`RETI` and `JMP @Rn` have no successors; `CALL @Rn` has only fall-through. Seeds are listed per region below. This gives a **code-candidate** set (over-approximation: every direct branch target in the region is also a seed), never a proof of absence for unseeded bytes.
4. `[code]`+`[emulator]` The seven copy loops `0xE0AEA`-`0xE0BEA` were decoded instruction-by-instruction (`resident.asm`) and executed by `CopyBlockProof` with real `resident.bin` at 0xE0000; all seven destinations compared byte-for-byte with their sources (§b). That fixes the exact source ranges, lengths and run addresses.
5. `[code]` NikonEmulator `Dfr` disassemblies at the **run addresses**, via `-i <range>=<file offset>` + `-m <range>=CODE|DATA:32|DATA:V` and `-waddress -whexcode`. `-wstructure`/`-wfuncreferences` was tried and fails with `java.lang.NullPointerException ... CodeAnalyzer.followFunction(CodeAnalyzer.java:362)` for all three regions `[code]`, so function boundaries come from direct `CALL` targets, vector/table words and `RET` markers instead.
6. `[code]` Literal-reference scan: every `#0xNNNNNNNN` in `resident.asm`, `kcode-wa.asm`, `ramcode.asm` and the 49,841,031-byte main disassembly was collected (26,325 distinct literals) and matched against string/table addresses.
7. `[emulator]` limits: `CopyBlockProof` uses `DebuggableMemory(false)` (plain auto-allocating RAM), no `ExpeedPinIoListener`, no `FrIoPort`, no kernel, no interrupts, no flash/SD/USB; it proves the copy loops only, not that the camera takes this path or that copied bytes execute as intended.

**Address conventions in every table:** `file` = offset in `resident.bin` (0x0-0x1FFFF); `mem` = `file + 0xE0000` (storage/flash address); `run` = destination address in RAM after the copy. Copy-source `mem->run` maps used throughout: `0xE0C1C->0x80200000`, `0xE0C54->0x80080000`, `0xE0D34->0x800800E0`, `0xE2024->0x8008BCD8`, `0xE254C->0x800813D0`, `0xFFC00->0x8008C200`, i.e. file offsets 0xC1C, 0xC54, 0xD34, 0x2024, 0x254C, 0x1FC00.

### Exact-sum classification table

Classes are disjoint and their union is the whole file; the byte count column sums to 131,072 = 0x20000. Discontiguous classes have their complete range lists in Appendix R.

| # | class (file start-end / ranges) | bytes | tag | evidence |
|---|---|---:|---|---|
| C1 | resident reset/init/copy code, 0x00000-0x00BFB (mem 0xE0000-0xE0BFB) | 3068 | [code] | 891 instructions, one contiguous CFG-reachable range from reset entry 0xE0000; ends `0xE0BFA JMP @R0`. Contains the five copy-source pointers and the reset branch `0xE028C BEQ 0xE02A0`/`0xE029E JMP @R1`. |
| C2 | resident flash function 0x00BFC-0x00C1B (mem 0xE0BFC-0xE0C1B) | 32 | [code] | `0xE0BFC ST RP,@-R15` ... `0xE0C1A RET`; called from kernel `0x80080322 LDI:32 #0x000E0BFC,R12` + `0x80080328 CALL @R12` and mirrored at 0xE0F76/0xE0F7C in `resident.asm`. Reachability of the call site on camera `[unknown]`. |
| C3 | 0x80200000 pointer table, 0x00C1C-0x00C53 (mem 0xE0C1C-0xE0C53) | 56 | [code] [emulator] | copy loop 0xE0B14-0xE0B36; 14 big-endian words (§c). |
| C4 | kernel tables, 0x00C54-0x00D33 (mem 0xE0C54-0xE0D33) | 224 | [code] [emulator] | copy loop 0xE0B80-0xE0BA2; 56 big-endian words (§c). |
| C5 | kernel code copy: statically CFG-reachable code candidates (79 discontiguous ranges) | 3000 | [code] | `kcode-wa.asm` at run 0x800800E0-0x800813CF; seeds 0x800802EE (JMP from resident), 0x800800F4, 0x800802E2, 0x80080264, 0x80080820, 0x80080640, 0x800803D8, 0x80081380, plus all 194 direct targets. |
| C6 | embedded ASCII banner + NUL, 0x00F8E-0x00FF9 (mem 0xE0F8E-0xE0FF9, run 0x8008033A-0x800803A5) | 108 | [code] | `0x80080338 E036 BRA 0x800803A6` branches over these bytes; 107 printable chars + NUL (§d). |
| C7 | kernel code copy: unclassified/ambiguous (78 discontiguous ranges; Appendix R) | 1740 | [unknown] | Not reached by the direct CFG; includes 0x800800EC-0x800800F3 (8 B), 0x800800FC-0x80080263 (360 B) and 2-byte pads. Linear `CODE:16` output exists but is not a discriminator. |
| C8 | ramdata NUL-terminated strings (2 ranges, Appendix R) | 96 | [code] [emulator] | 0x02024-0x0207F and 0x02254-0x02257; decoded in §c/§d, with exact `LDI:32` run-address references listed in C.5. |
| C9 | ramdata 32-bit word tables (2 ranges, Appendix R) | 964 | [code] [emulator] | 0x02080-0x02253 and 0x02258-0x02447; decoded in §c/§d, with exact `LDI:32` references listed in C.5. |
| C10 | ramdata byte-pattern tables, 0x02448-0x024C8 (mem 0xE2448-0xE24C8) | 129 | [code] [emulator] | 129 B of 0x08/0x0C/0x02/0x20/0x90/0x80/0x50/0x40/0x00 runs; base 0x8008C0FC referenced by `0x800818E6`. |
| C11 | ramdata zero padding, 0x024C9-0x02548 (mem 0xE24C9-0xE2548) | 128 | [code] [emulator] | 128 zero bytes; copied to run 0x8008C17D-0x8008C1FC. |
| C12 | 0xFF padding at end of ramdata source, 0x02549-0x0254B | 3 | [unknown] | 3 erased-looking bytes inside the copy; no static reference found. `[unknown]` whether padding or intentional data. |
| C13 | ramcode copy: statically CFG-reachable code candidates (192 ranges; Appendix R) | 40264 | [code] | `ramcode.asm`/`rcode-wa.asm` at run 0x800813D0-0x8008BCD7; seeds = 3 task entries, 6 vector targets, 0x800819BA and all 1,496 direct targets. |
| C14 | 0xFFFF tail of ramcode source, 0x0CE52-0x0CE53 (mem 0xECE52-0xECE53) | 2 | [unknown] | Last 2 bytes of `ramcode.bin` (`BHI:D 0x8008BCD6`); also the first 2 bytes of the big 0xFF run. `[unknown]` padding or code. |
| C15 | ramcode copy: unclassified/ambiguous (191 ranges; Appendix R) | 3006 | [unknown] | 3,006 bytes not reached by the direct CFG; includes computed-call targets not excluded, e.g. 0x800835C6-0x80083601 (60 B). |
| C16 | erased 0xFF run, 0x0CE54-0x1FBBF (mem 0xECE54-0xFFBBF) | 77164 | [code] | 77,164 consecutive 0xFF bytes (the 0xFF run actually starts at 0x0CE52; its first 2 bytes are C14). Linear sweep shows `BHI:D <self>`. |
| C17 | version pointer + string, 0x1FBC0-0x1FBDF (mem 0xFFBC0-0xFFBDF) | 32 | [code] | `00 0F FB C4` = 0x000FFBC4 pointer to `Ver.0.03  Q0830 2011/09/12\0`; main `LD` readers at 0x197EEE, 0x206E78, 0x206E88, 0x206E9A `[code]`; `docs/RESIDENT-CODE.md` §4 `[doc claim]`. |
| C18 | erased 0xFF run, 0x1FBE0-0x1FBFF (mem 0xFFBE0-0xFFBFF) | 32 | [code] | 32 consecutive 0xFF bytes. |
| C19 | interrupt vector table, 0x1FC00-0x1FFFF (mem 0xFFC00-0xFFFFF) | 1024 | [code] [emulator] | 256 big-endian words; copy loop 0xE0BC8-0xE0BEA; 11 distinct values, 244 defaults (§c). |
| | **TOTAL** | **131072** | | = 0x20000 = 131,072; disjoint union of 0x0-0x1FFFF, 0 gaps, 0 overlaps |

Aggregate checks `[code]`: total 0xFF bytes = 77,578 in 230 runs; the two blank regions (C16 + C18 + C14) = 77,198; the other 380 0xFF bytes are short runs inside code/data (e.g. `0x0296-0x0299` = the four 0xFF bytes of `LDI:32 #0xFFFFFFFF,R0` at 0xE0294, `0x00C5C-0x00C5F` = `0xFFFFFFFF` in the kernel tables, `0x02549-0x0254B` = C12). Constant runs >=16 B: 0x00C34-0x00C56 (0x00, 35 B), 0x00DB6-0x00DCC (0x00, 23 B), 0x00E1C-0x00E2C (0x00, 17 B), 0x02457-0x02468 (0x08, 18 B), 0x02490-0x024A3 (0x80, 20 B), 0x024B0-0x024C3 (0x40, 20 B), 0x024C9-0x02548 (0x00, 128 B), 0x0CE52-0x1FBBF (0xFF, 77,166 B), 0x1FBE0-0x1FBFF (0xFF, 32 B).

Ambiguous bytes `[unknown]` are C7 (1,740), C12 (3), C14 (2), C15 (3,006) = 4,751 B (0x128F). They are *not* claimed to be code or data. What would settle them: a full emulator run of the REALOS kernel through the copy -> `JMP 0x800802EE` -> task creation with an execution trace (PC coverage), plus reconstruction of computed `CALL @Rn` / `JMP @Rn` targets and `INT #0x40` dispatch; or a Ghidra/IDA control-flow recovery on the RAM image. Dfr `-wstructure` currently NPEs `[code]`.

---

## (b) Instruction-by-instruction verification of 0xE0AEA-0xE0BEA

`resident.asm` has 87 instructions / 258 bytes in 0xE0AEA-0xE0BEB (the last instruction at 0xE0BEA is 2 B, ending 0xE0BEC). All are `[code]`. There are **no `CALL` instructions** in this range: all eight transfer loops are inline. Full listing:

| address | hexcode | instruction | role |
|---|---|---|---|
| 0x0E0AEA | `C000` | `LDI:8   #0x00,R0` | fill-1: R0=0 (store value), R1=0x520 length, R13=0x80200038 base |
| 0x0E0AEC | `9F81 0000 0520` | `LDI:32  #0x00000520,R1` |  |
| 0x0E0AF2 | `9F8D 8020 0038` | `LDI:32  #0x80200038,R13` |  |
| 0x0E0AF8 | `A801` | `CMP     #0x0,R1` | fill-1 guard: BEQ skip if length 0 |
| 0x0E0AFA | `E203` | `BEQ     0x000E0B02` |  |
| 0x0E0AFC | `A5C1` | `ADD2    #-0x04,R1` | fill-1 loop: R1 -= 4; BNE:D back; delay-slot `ST R0,@(R13,R1)` writes 32-bit zero descending, last store at +0 |
| 0x0E0AFE | `F3FE` | `BNE:D   0x000E0AFC` |  |
| 0x0E0B00 | `1010` | `ST     R0,@(R13,R1)` |  |
| 0x0E0B02 | `C001` | `LDI:8   #0x00,R1` | fill-2: R1=0 -> length zero; R13=0x80200558 base |
| 0x0E0B04 | `9F8D 8020 0558` | `LDI:32  #0x80200558,R13` |  |
| 0x0E0B0A | `A801` | `CMP     #0x0,R1` | fill-2 guard: BEQ taken (no bytes written) |
| 0x0E0B0C | `E203` | `BEQ     0x000E0B14` |  |
| 0x0E0B0E | `A5F1` | `ADD2    #-0x01,R1` | fill-2 unreachable loop (ADD2 #-1 / BNE:D / STB delay slot) |
| 0x0E0B10 | `F3FE` | `BNE:D   0x000E0B0E` |  |
| 0x0E0B12 | `1210` | `STB    R0,@(R13,R1)` |  |
| 0x0E0B14 | `9F8D 0000 0038` | `LDI:32  #0x00000038,R13` | copy 1: length R13=0x38, src 0xE0C1C, dst 0x80200000 |
| 0x0E0B1A | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0B1C | `E20D` | `BEQ     0x000E0B38` |  |
| 0x0E0B1E | `9F81 000E 0C1C` | `LDI:32  #0x000E0C1C,R1` |  |
| 0x0E0B24 | `9F80 8020 0000` | `LDI:32  #0x80200000,R0` |  |
| 0x0E0B2A | `A5CD` | `ADD2    #-0x04,R13` | copy-1 unrolled word loop: 2 x (ADD2 #-4; LD @(R13,R1),R12; ST R12,@(R13,R0)), BGT:D back, delay-slot ST |
| 0x0E0B2C | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B2E | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0B30 | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0B32 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B34 | `FDFA` | `BGT:D   0x000E0B2A` |  |
| 0x0E0B36 | `100C` | `ST     R12,@(R13,R0)` |  |
| 0x0E0B38 | `9F8D 0000 A908` | `LDI:32  #0x0000A908,R13` | copy 2: length 0xA908, src 0xE254C, dst 0x800813D0 (ramcode) |
| 0x0E0B3E | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0B40 | `E20D` | `BEQ     0x000E0B5C` |  |
| 0x0E0B42 | `9F81 000E 254C` | `LDI:32  #0x000E254C,R1` |  |
| 0x0E0B48 | `9F80 8008 13D0` | `LDI:32  #0x800813D0,R0` |  |
| 0x0E0B4E | `A5CD` | `ADD2    #-0x04,R13` | copy-2 unrolled word loop |
| 0x0E0B50 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B52 | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0B54 | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0B56 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B58 | `FDFA` | `BGT:D   0x000E0B4E` |  |
| 0x0E0B5A | `100C` | `ST     R12,@(R13,R0)` |  |
| 0x0E0B5C | `9F8D 0000 0528` | `LDI:32  #0x00000528,R13` | copy 3: length 0x528, src 0xE2024, dst 0x8008BCD8 (ramdata) |
| 0x0E0B62 | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0B64 | `E20D` | `BEQ     0x000E0B80` |  |
| 0x0E0B66 | `9F81 000E 2024` | `LDI:32  #0x000E2024,R1` |  |
| 0x0E0B6C | `9F80 8008 BCD8` | `LDI:32  #0x8008BCD8,R0` |  |
| 0x0E0B72 | `A5CD` | `ADD2    #-0x04,R13` | copy-3 unrolled word loop |
| 0x0E0B74 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B76 | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0B78 | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0B7A | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B7C | `FDFA` | `BGT:D   0x000E0B72` |  |
| 0x0E0B7E | `100C` | `ST     R12,@(R13,R0)` |  |
| 0x0E0B80 | `9F8D 0000 00E0` | `LDI:32  #0x000000E0,R13` | copy 4: length 0xE0, src 0xE0C54, dst 0x80080000 (kernel tables) |
| 0x0E0B86 | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0B88 | `E20D` | `BEQ     0x000E0BA4` |  |
| 0x0E0B8A | `9F81 000E 0C54` | `LDI:32  #0x000E0C54,R1` |  |
| 0x0E0B90 | `9F80 8008 0000` | `LDI:32  #0x80080000,R0` |  |
| 0x0E0B96 | `A5CD` | `ADD2    #-0x04,R13` | copy-4 unrolled word loop |
| 0x0E0B98 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0B9A | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0B9C | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0B9E | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0BA0 | `FDFA` | `BGT:D   0x000E0B96` |  |
| 0x0E0BA2 | `100C` | `ST     R12,@(R13,R0)` |  |
| 0x0E0BA4 | `9F8D 0000 12F0` | `LDI:32  #0x000012F0,R13` | copy 5: length 0x12F0, src 0xE0D34, dst 0x800800E0 (kernel code) |
| 0x0E0BAA | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0BAC | `E20D` | `BEQ     0x000E0BC8` |  |
| 0x0E0BAE | `9F81 000E 0D34` | `LDI:32  #0x000E0D34,R1` |  |
| 0x0E0BB4 | `9F80 8008 00E0` | `LDI:32  #0x800800E0,R0` |  |
| 0x0E0BBA | `A5CD` | `ADD2    #-0x04,R13` | copy-5 unrolled word loop |
| 0x0E0BBC | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0BBE | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0BC0 | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0BC2 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0BC4 | `FDFA` | `BGT:D   0x000E0BBA` |  |
| 0x0E0BC6 | `100C` | `ST     R12,@(R13,R0)` |  |
| 0x0E0BC8 | `9F8D 0000 0400` | `LDI:32  #0x00000400,R13` | copy 6: length 0x400, src 0xFFC00, dst 0x8008C200 (vectors) |
| 0x0E0BCE | `A80D` | `CMP     #0x0,R13` |  |
| 0x0E0BD0 | `E20D` | `BEQ     0x000E0BEC` |  |
| 0x0E0BD2 | `9F81 000F FC00` | `LDI:32  #0x000FFC00,R1` |  |
| 0x0E0BD8 | `9F80 8008 C200` | `LDI:32  #0x8008C200,R0` |  |
| 0x0E0BDE | `A5CD` | `ADD2    #-0x04,R13` | copy-6 unrolled word loop |
| 0x0E0BE0 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0BE2 | `100C` | `ST      R12,@(R13,R0)` |  |
| 0x0E0BE4 | `A5CD` | `ADD2    #-0x04,R13` |  |
| 0x0E0BE6 | `001C` | `LD      @(R13,R1),R12` |  |
| 0x0E0BE8 | `FDFA` | `BGT:D   0x000E0BDE` |  |
| 0x0E0BEA | `100C` | `ST     R12,@(R13,R0)` |  |

### Copy-block table (verified `[code]` + `[emulator]`)

| # | length / source / destination | code addresses `[code]` | loop type | `[emulator]` result |
|---|---|---|---|---|
| 0 | zero fill 0x520 B to 0x80200038-0x80200557 (no source bytes) | 0xE0AEA LDI:8 #0,R0; 0xE0AEC LDI:32 #0x520,R1; 0xE0AF2 LDI:32 #0x80200038,R13; 0xE0AF8 CMP; 0xE0AFA BEQ 0xE0B02; 0xE0AFC-0xE0B00 loop | ADD2 #-4 / BNE:D / ST R0,@(R13,R1) delay slot, 0x148 32-bit stores | all 0x520 bytes zero |
| 1 | zero fill length 0 at 0x80200558 (no-op, docs omit) | 0xE0B02-0xE0B12 with R1=0; 0xE0B0C BEQ 0xE0B14 | ADD2 #-1 / BNE:D / STB delay slot, never entered | sentinel 0xA5 at 0x80200558 unchanged |
| 2 | 0x38 B, 0xE0C1C -> 0x80200000 | 0xE0B14, 0xE0B1A, 0xE0B1C, 0xE0B1E, 0xE0B24, 0xE0B2A-0xE0B36 | two-word unrolled, BGT:D, descending offsets 0x34..0 | dst == src byte-for-byte |
| 3 | 0xA908 B, 0xE254C -> 0x800813D0 (ramcode) | 0xE0B38, 0xE0B3E, 0xE0B40, 0xE0B42, 0xE0B48, 0xE0B4E-0xE0B5A | two-word unrolled, BGT:D | dst == src byte-for-byte |
| 4 | 0x528 B, 0xE2024 -> 0x8008BCD8 (ramdata) | 0xE0B5C, 0xE0B62, 0xE0B64, 0xE0B66, 0xE0B6C, 0xE0B72-0xE0B7E | two-word unrolled, BGT:D | dst == src byte-for-byte |
| 5 | 0xE0 B, 0xE0C54 -> 0x80080000 (kernel tables) | 0xE0B80, 0xE0B86, 0xE0B88, 0xE0B8A, 0xE0B90, 0xE0B96-0xE0BA2 | two-word unrolled, BGT:D | dst == src byte-for-byte |
| 6 | 0x12F0 B, 0xE0D34 -> 0x800800E0 (kernel code) | 0xE0BA4, 0xE0BAA, 0xE0BAC, 0xE0BAE, 0xE0BB4, 0xE0BBA-0xE0BC6 | two-word unrolled, BGT:D | dst == src byte-for-byte |
| 7 | 0x400 B, 0xFFC00 -> 0x8008C200 (vectors/TBR) | 0xE0BC8, 0xE0BCE, 0xE0BD0, 0xE0BD2, 0xE0BD8, 0xE0BDE-0xE0BEA | two-word unrolled, BGT:D | dst == src byte-for-byte |

The six word-copy loops all share `[code]` the shape: `LDI:32 #len,R13; CMP #0,R13; BEQ <next>; LDI:32 #src,R1; LDI:32 #dst,R0;` then `ADD2 #-4,R13; LD @(R13,R1),R12; ST R12,@(R13,R0); ADD2 #-4,R13; LD @(R13,R1),R12; BGT:D <loop>; ST R12,@(R13,R0)` (delay slot). Stores are at offsets len-4, len-8, ..., 4, 0, i.e. exactly `len` bytes. `ADD2` sets the flags used by `BGT:D`; verified by the byte comparison `[emulator]`.

`[emulator]` `CopyBlockProof.java` + `CopyBlockProof.class` + `copy-block-proof.log` in the temp folder: `mem.loadFile(resident.bin, 0xE0000, false)`, `FrCPUState`, `Platform`/`MasterClock`, `FrEmulator`, `FrInterruptController`, `BreakPointCondition(0xE0BFA)`, `emu.onClockTick()`; stop before the `JMP`. It stopped at pc=0xE0BFA after 45,471 ticks with `TBR=0x8008C200`, and all eight comparisons printed `OK` with `ALL=true`.

### What the docs got wrong / omitted `[doc claim]` vs `[code]`

- `docs/RESIDENT-CODE.md:43-55` `[doc claim]` lists **seven** blocks, all of whose sources, destinations and lengths are confirmed `[code]`/`[emulator]`. It **omits the eighth zero-length fill** at 0xE0B02-0xE0B12 (destination 0x80200558, `R1=0`, `BEQ` skips the loop) — a no-op, not an eighth data copy `[code]`/`[emulator]`.
- `docs/RESIDENT-CODE.md:55` `[doc claim]` "Then `JMP 0x800802EE`" — the actual instruction is indirect: `0xE0BF4 LDI:32 #0x800802EE,R0` + `0xE0BFA JMP @R0` `[code]`. Immediately before it, `0xE0BEC LDI:32 #0x8008C200,R0` + `0xE0BF2 MOV R0,TBR` set the TBR `[code]`; these three instructions lie outside the stated 0xE0AEA-0xE0BEA range.
- `docs/RESIDENT-CODE.md:53` `[doc claim]` labels `0xFFC00 -> 0x8008C200` "vectors, TBR"; the vector copy (0xE0BC8-0xE0BEA) and the TBR write (0xE0BEC/0xE0BF2) are separate instructions `[code]`.
- The 0xFF blank run starts at file 0x0CE52, **inside** the ramcode copy source (0x0254C-0x0CE53) `[code]`: the last 2 bytes of `ramcode.bin` are 0xFFFF and are copied to 0x8008BCD6; the "blank" region outside any copy source starts at 0x0CE54.
- `docs/RECOVERY-DEEP.md:93,95` `[doc claim]` states `0xE02A0` -> copy blocks -> `0xE0BF2 MOV R0,TBR` -> `0xE0BFA JMP 0x800802EE`; consistent with `[code]` above.

---

## (c) Every copy block disassembled / interpreted at its run address

All `Dfr` configs and outputs live in `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent1\`.

| config | output `.asm` | run range / type | file offset |
|---|---|---|---|
| `ktab-wa.dfr.txt` | `ktab-wa.asm` | 0x80080000-0x800800DF DATA:32 | 0xC54 |
| `ktab-code.dfr.txt` | `ktab-code-wa.asm` | 0x80080000-0x800800DF CODE | 0xC54 |
| `kcode-wa.dfr.txt` | `kcode-wa.asm` | 0x800800E0-0x800813CF CODE:16 | 0xD34 |
| `rcode-wa.dfr.txt` | `rcode-wa.asm` | 0x800813D0-0x8008BCD7 CODE:16 | 0x254C |
| `rdata-wa.dfr.txt` | `rdata-wa.asm` | 0x8008BCD8-0x8008C1FF DATA:32 | 0x2024 |
| `rdata-code.dfr.txt` | `rdata-code-wa.asm` | 0x8008BCD8-0x8008C1FF CODE | 0x2024 |
| `vecV-wa.dfr.txt` | `vecV-wa.asm` | 0x8008C200-0x8008C5FF DATA:V | 0x1FC00 |
| `vecL-wa.dfr.txt` | `vecL-wa.asm` | 0x8008C200-0x8008C5FF DATA:32 | 0x1FC00 |
| `vec-code.dfr.txt` | `vec-code-wa.asm` | 0x8008C200-0x8008C5FF CODE | 0x1FC00 |
| `z38-wa.dfr.txt` | `z38-wa.asm` | 0x80200000-0x80200037 DATA:32 | 0xC1C |
| `z38-code.dfr.txt` | `z38-code-wa.asm` | 0x80200000-0x80200037 CODE | 0xC1C |

(Config line format: `-i <run range>=<file offset>` and `-m <run range>=<type>`; all outputs produced with `-waddress -whexcode`. The `.asm` outputs named above are all in the same temp folder. The same `-x` configs were also run without `-w`, producing `ktab.asm`, `kcode.asm`, `rcode.asm`, `rdata.asm`, `vecV.asm`, `vecL.asm`, `z38.asm`.)

Other temp-only artifacts: `kcode-struct.dfr.txt` / `rcode-struct.dfr.txt` / `res-struct.dfr.txt` with `-wstructure -wfuncreferences` (all three fail with the `CodeAnalyzer.followFunction:362` NPE and leave empty `.asm` outputs `[code]`); `CopyBlockProof.java`, `CopyBlockProof.class`, `copy-block-proof.log` (`[emulator]`); `copyblock-instructions.txt` (the 87 instructions of §b); `classification-ranges.txt` (byte-class master); `kernel-call-targets.txt` and `ramcode-call-targets.txt` (start + call sites + first instruction); `gen_doc.py` (this document's generator). No harness source, `.class`, `.asm`, `.dfr.txt`, log or config was written into the repo.

### C.1 Kernel tables at run 0x80080000 (0xE0 B, 56 BE words)

File 0x00C54-0x00D33 / mem 0xE0C54-0xE0D33. Full word decode `[code]` (`ktab-wa.asm`, `ktab.asm`):

```
0x80080000  0x00000020   file 0x00C54 mem 0x0E0C54
0x80080004  0x80095B80   file 0x00C58 mem 0x0E0C58
0x80080008  0xFFFFFFFF   file 0x00C5C mem 0x0E0C5C
0x8008000C  0x0003001C   file 0x00C60 mem 0x0E0C60
0x80080010  0x8009565C   file 0x00C64 mem 0x0E0C64
0x80080014  0x00010003   file 0x00C68 mem 0x0E0C68
0x80080018  0x00000000   file 0x00C6C mem 0x0E0C6C
0x8008001C  0xC0000000   file 0x00C70 mem 0x0E0C70
0x80080020  0x800813D0   file 0x00C74 mem 0x0E0C74
0x80080024  0x80202508   file 0x00C78 mem 0x0E0C78
0x80080028  0x00000000   file 0x00C7C mem 0x0E0C7C
0x8008002C  0x80095688   file 0x00C80 mem 0x0E0C80
0x80080030  0x00020002   file 0x00C84 mem 0x0E0C84
0x80080034  0x00000000   file 0x00C88 mem 0x0E0C88
0x80080038  0x40000000   file 0x00C8C mem 0x0E0C8C
0x8008003C  0x80081968   file 0x00C90 mem 0x0E0C90
0x80080040  0x80202908   file 0x00C94 mem 0x0E0C94
0x80080044  0x00000000   file 0x00C98 mem 0x0E0C98
0x80080048  0x800956B4   file 0x00C9C mem 0x0E0C9C
0x8008004C  0x00030001   file 0x00CA0 mem 0x0E0CA0
0x80080050  0x00000000   file 0x00CA4 mem 0x0E0CA4
0x80080054  0x40000000   file 0x00CA8 mem 0x0E0CA8
0x80080058  0x80082898   file 0x00CAC mem 0x0E0CAC
0x8008005C  0x80202D08   file 0x00CB0 mem 0x0E0CB0
0x80080060  0x00000000   file 0x00CB4 mem 0x0E0CB4
0x80080064  0x800956E0   file 0x00CB8 mem 0x0E0CB8
0x80080068  0x00000021   file 0x00CBC mem 0x0E0CBC
0x8008006C  0x00000000   file 0x00CC0 mem 0x0E0CC0
0x80080070  0x80000000   file 0x00CC4 mem 0x0E0CC4
0x80080074  0x800803D8   file 0x00CC8 mem 0x0E0CC8
0x80080078  0x80095B90   file 0x00CCC mem 0x0E0CCC
0x8008007C  0x00000000   file 0x00CD0 mem 0x0E0CD0
0x80080080  0x00020010   file 0x00CD4 mem 0x0E0CD4
0x80080084  0x8009570C   file 0x00CD8 mem 0x0E0CD8
0x80080088  0x00010000   file 0x00CDC mem 0x0E0CDC
0x8008008C  0x00000000   file 0x00CE0 mem 0x0E0CE0
0x80080090  0x00010001   file 0x00CE4 mem 0x0E0CE4
0x80080094  0x8009571C   file 0x00CE8 mem 0x0E0CE8
0x80080098  0x00020000   file 0x00CEC mem 0x0E0CEC
0x8008009C  0x00000000   file 0x00CF0 mem 0x0E0CF0
0x800800A0  0x00010001   file 0x00CF4 mem 0x0E0CF4
0x800800A4  0x00020010   file 0x00CF8 mem 0x0E0CF8
0x800800A8  0x8009572C   file 0x00CFC mem 0x0E0CFC
0x800800AC  0x00010000   file 0x00D00 mem 0x0E0D00
0x800800B0  0x00000000   file 0x00D04 mem 0x0E0D04
0x800800B4  0x00000000   file 0x00D08 mem 0x0E0D08
0x800800B8  0x8009573C   file 0x00D0C mem 0x0E0D0C
0x800800BC  0x00020000   file 0x00D10 mem 0x0E0D10
0x800800C0  0x00000000   file 0x00D14 mem 0x0E0D14
0x800800C4  0x00000000   file 0x00D18 mem 0x0E0D18
0x800800C8  0x0000000C   file 0x00D1C mem 0x0E0D1C
0x800800CC  0x0000001C   file 0x00D20 mem 0x0E0D20
0x800800D0  0x00000018   file 0x00D24 mem 0x0E0D24
0x800800D4  0x00000008   file 0x00D28 mem 0x0E0D28
0x800800D8  0x00000008   file 0x00D2C mem 0x0E0D2C
0x800800DC  0x80081380   file 0x00D30 mem 0x0E0D30
```

Notable entries `[code]`: 0x80080004 = 0x80095B80 (initial SP, also `0xE000C LDI:32 #0x80095B80,R15`); 0x80080008 = 0xFFFFFFFF; 0x80080020 = 0x800813D0, 0x8008003C = 0x80081968, 0x80080058 = 0x80082898 = the three task entry points (`docs/RESIDENT-CODE.md:55-56` `[doc claim]`); 0x80080024/0x40/0x5C = 0x80202508 / 0x80202908 / 0x80202D08; 0x8008001C = 0xC0000000, 0x80080038/0x54 = 0x40000000, 0x80080070 = 0x80000000; 0x80080074 = 0x800803D8; 0x800800DC = 0x80081380; 0x80080064 = 0x800956E0 read by `0x800803A6 LDI:32 #0x80080064,R0` + `0x800803AC LD @R0,R14`; 0x80080000 read by `0x80080470` and `0x80080D90`. Semantics of individual words beyond these references: `[unknown]` (would need a REALOS configuration-structure manual or a kernel execution trace).

### C.2 Kernel code at run 0x800800E0 (0x12F0 B)

`kcode-wa.asm` = complete disassembly of file 0x00D34-0x02023 at run 0x800800E0-0x800813CF: **2,122 instructions**, 72 `CALL` lines, 29 distinct direct `CALL` targets (all valid instruction starts in range) plus the computed `0x80080328 CALL @R12 ; 0x000E0BFC`, 121 `RET`/`RET:D`/`RETI` markers, one `INT #0x40` `[code]`. Stats from `kcode-wa.asm`: `LD` 427, `ST` 217, `LDI:8` 162, `LDI:32` 143, `MOV` 95, `RET:D` 80, `LDUH` 66, `CMP` 64, `BEQ` 61, `CALL` 58 (plus `CALL @Rn`), `BRA` 21.

Key excerpt `[code]` (entry from `0xE0BFA JMP @R0`):
```
800802EE  9F80 8009 577C LDI:32  #0x8009577C,R0
800802F4  9F81 0000 0000 LDI:32  #0x00000000,R1
800802FA  1401           ST      R1,@R0          ; 0x8009577C
800802FC  D06E           CALL    0x800803DA
800802FE  D0B1           CALL    0x80080462
80080300  D0B7           CALL    0x80080470
80080302  D0C3           CALL    0x8008048A
80080304  D0D1           CALL    0x800804A8
80080306  D0F4           CALL    0x800804F0
80080308  D106           CALL    0x80080516
8008030A  D118           CALL    0x8008053C
8008030C  D12A           CALL    0x80080562
8008030E  D14F           CALL    0x800805AE
80080310  D171           CALL    0x800805F4
80080312  D183           CALL    0x8008061A
80080314  9F80 8009 577C LDI:32  #0x8009577C,R0
8008031A  9F81 0000 0001 LDI:32  #0x00000001,R1
80080320  1401           ST      R1,@R0          ; 0x8009577C
80080322  9F8C 000E 0BFC LDI:32  #0x000E0BFC,R12
80080328  971C           CALL    @R12          ; 0x000E0BFC
8008032A  9F80 8009 577C LDI:32  #0x8009577C,R0
80080330  9F81 0000 0002 LDI:32  #0x00000002,R1
80080336  1401           ST      R1,@R0          ; 0x8009577C
80080338  E036           BRA     0x800803A6
...
800803A6  9F80 8008 0064 LDI:32  #0x80080064,R0
800803AC  040E           LD      @R0,R14          ; 0x80080064
800803AE  9F80 8009 5520 LDI:32  #0x80095520,R0
800803B4  140E           ST      R14,@R0          ; 0x80095520
800803B6  2060           LD      @(R14,0x018),R0
800803B8  B330           MOV     R0,USP
800803BA  9320           ORCCR   #0x20
800803BC  0700           LD      @R15+,R0
800803BE  0701           LD      @R15+,R1
800803C0  83DF           ANDCCR  #0xDF
800803C2  1701           ST      R1,@-R15
800803C4  1700           ST      R0,@-R15
800803C6  9320           ORCCR   #0x20
800803C8  0781           LD      @R15+,RP
800803CA  0785           LD      @R15+,MDL
800803CC  0784           LD      @R15+,MDH
800803CE  8CFF           LDM0    (R0,R1,R2,R3,R4,R5,R6,R7)
800803D0  8D7F           LDM1    (R8,R9,R10,R11,R12,R13,R14)
800803D2  83DF           ANDCCR  #0xDF
800803D4  9730           RETI
800803D6  9FA0           NOP
800803D8  E0FF           BRA     0x800803D8
```

`0x80080328 CALL @R12` (R12=0x000E0BFC) enters the resident-flash function C2; `0xE0C10 LDI:32 #0x800819BA,R13` + `0xE0C16 CALL @R13` then enters ramcode at 0x800819BA `[code]`. `0x80080338 BRA 0x800803A6` skips the 108-byte banner (C6) `[code]`. `0x800803D6 NOP`, `0x800803D8 BRA 0x800803D8` (infinite loop), `0x800803DA` is the first init subroutine `[code]`.

**Function boundaries that are proven** `[code]` = direct `CALL` targets that are valid instruction starts (start address, call site(s), first instruction):

| run start | file offset | call site(s) | first instruction |
|---|---|---|---|
| 0x800800E0 | 0x00D34 | 0x8008026E | `RET` |
| 0x800800E2 | 0x00D36 | 0x80080976 | `RET` |
| 0x800800E4 | 0x00D38 | 0x800802B8 | `RET` |
| 0x800800E6 | 0x00D3A | 0x80080934, 0x80080960 | `RET` |
| 0x800800E8 | 0x00D3C | 0x800806B8 | `RET` |
| 0x800800EA | 0x00D3E | 0x80080716 | `RET` |
| 0x800803DA | 0x0102E | 0x800802FC | `LDI:8   #0x00,R0` |
| 0x80080462 | 0x010B6 | 0x800802FE | `LDI:20  #0x00440,R14` |
| 0x80080470 | 0x010C4 | 0x80080300 | `LDI:32  #0x80080000,R0` |
| 0x8008048A | 0x010DE | 0x80080302 | `LDI:32  #0x80095638,R14` |
| 0x800804A8 | 0x010FC | 0x80080304 | `ST      RP,@-R15` |
| 0x800804F0 | 0x01144 | 0x80080306 | `LDI:32  #0x80080080,R2` |
| 0x80080516 | 0x0116A | 0x80080308 | `LDI:32  #0x800800A4,R2` |
| 0x8008053C | 0x01190 | 0x8008030A | `LDI:32  #0x800800C8,R2` |
| 0x80080562 | 0x011B6 | 0x8008030C | `LDI:32  #0x800800CC,R2` |
| 0x800805AE | 0x01202 | 0x8008030E | `LDI:32  #0x800800D0,R2` |
| 0x800805F4 | 0x01248 | 0x80080310 | `LDI:32  #0x800800D4,R2` |
| 0x8008061A | 0x0126E | 0x80080312 | `LDI:32  #0x800800D8,R2` |
| 0x80080744 | 0x01398 | 0x80080A24, 0x80080B08 | `LDI:32  #0x80095638,R5` |
| 0x8008077E | 0x013D2 | 0x80080BAE, 0x80080D18 | `LD      @(R14,0x014),R11` |
| 0x800807AC | 0x01400 | 0x80080FAC, 0x8008122A | `LDI:32  #0x80095648,R11` |
| 0x800807EA | 0x0143E | 0x80080886, 0x80080D22, 0x80080EDC, 0x800810B2 | `MOV     R14,R13` |
| 0x80080C36 | 0x0188A | 0x800804E4, 0x800808BA, 0x80080C2C | `ST      RP,@-R15` |
| 0x80080C7A | 0x018CE | 0x800804C6, 0x800808A4, 0x80080D48 | `MOV     R2,R14` |
| 0x80080E3A | 0x01A8E | 0x80080B76, 0x80080BE6, 0x80080CBE, 0x80080D72, 0x80080E08, 0x80080EC2, 0x80080F0E, 0x80080F46, 0x80080F96, 0x80081002, 0x8008104A, 0x800810E4, 0x80081120, 0x800811A0, 0x80081214 | `LDUH    @(R14,0x00),R8` |
| 0x80080E56 | 0x01AAA | 0x800806A8, 0x80080BBC, 0x80080C3C, 0x80080DA2, 0x800812DC | `LDUH    @(R14,0x0C),R8` |
| 0x80080E88 | 0x01ADC | 0x8008089A, 0x800808EA, 0x80080A34, 0x80080AD6, 0x80080B18, 0x80080B4A, 0x80080D44, 0x80080DA0, 0x800812F2 | `MOV     R14,R8` |
| 0x800812C2 | 0x01F16 | 0x80080730, 0x80080EDE, 0x800810B4 | `ST      RP,@-R15` |
| 0x800812E2 | 0x01F36 | 0x80080F24, 0x80080FBC, 0x8008115A, 0x8008125E | `ST      RP,@-R15` |

Other proven entry addresses: 0x800802EE (resident `JMP @R0`), 0x800800F4 (244 vector words), 0x800802E2 (3 vector words), 0x80080264, 0x80080820, 0x800803D8; ktab 0x800800DC = 0x80081380 is a data pointer, not a proven entry `[code]`. No direct `CALL` target from kernel code lies outside 0x800800E0-0x800813CF; `0x80080640` is called **from** ramcode (`0x80087D76 LDI:32 #0x80080640,R12`, `0x80087D7C CALL @R12`) `[code]`.

Exact function *extents* (which bytes belong to which function) are `[unknown]`: `Dfr -wstructure` NPEs, computed `CALL @Rn` and the 0x8008025C halfword-indexed dispatch (`0x800802A2 LDI:32 #0x8008025C,R13`, `0x800802A8 LDUH @(R13,R12),R12`, `0x800802AC ADD R13,R12`, `0x800802AE CALL @R12`) are unresolved, and 1,740 bytes (C7) are not direct-CFG reachable. Settling: kernel emulator run with PC coverage and computed-call resolution, or external control-flow recovery.

### C.3 Vectors at run 0x8008C200 (0x400 B = 256 BE words)

`vecV-wa.asm` annotates each word with its INT number (`INT #0xFF` for the first word); `vecL-wa.asm` is the same 256 words as `DATA:32`; `vec-code-wa.asm` is the CODE view `[code]`. Word `i` at run 0x8008C200+4*i is the INT #(255-i) vector under `TBR+0x3FC-imm*4` `[code]`.

| INT # | table index | file / mem / run | word |
|---|---|---|---|
| 64 | 191 | 0x1FEFC / 0x0FFEFC / 0x8008C4FC | 0x80080264 |
| 63 | 192 | 0x1FF00 / 0x0FFF00 / 0x8008C500 | 0x80080820 |
| 60 | 195 | 0x1FF0C / 0x0FFF0C / 0x8008C50C | 0x8008427E |
| 46 | 209 | 0x1FF44 / 0x0FFF44 / 0x8008C544 | 0x80081BE2 |
| 45 | 210 | 0x1FF48 / 0x0FFF48 / 0x8008C548 | 0x80081BC0 |
| 27 | 228 | 0x1FF90 / 0x0FFF90 / 0x8008C590 | 0x8008345A |
| 24 | 231 | 0x1FF9C / 0x0FFF9C / 0x8008C59C | 0x80087D68 |
| 20 | 235 | 0x1FFAC / 0x0FFFAC / 0x8008C5AC | 0x80083550 |
| 14 | 241 | 0x1FFC4 / 0x0FFFC4 / 0x8008C5C4 | 0x800802E2 |
| 8 | 247 | 0x1FFDC / 0x0FFFDC / 0x8008C5DC | 0x800802E2 |
| 7 | 248 | 0x1FFE0 / 0x0FFFE0 / 0x8008C5E0 | 0x800802E2 |
| 0 | 255 | 0x1FFFC / 0x0FFFFC / 0x8008C5FC | 0x000E0000 |

`[code]` 11 distinct values: 0x800800F4 (244), 0x800802E2 (3), 0x80080264 (1), 0x80080820 (1), 0x8008427E (1), 0x80081BE2 (1), 0x80081BC0 (1), 0x8008345A (1), 0x80087D68 (1), 0x80083550 (1), 0x000E0000 (1). 244 words are the default 0x800800F4 (`0x800800F4 LDI:32 #0x80087DA2,R13; 0x800800FA JMP @R13`), 3 are 0x800802E2, and 0xFFFFC / run 0x8008C5FC = 0x000E0000. This matches `docs/RECOVERY-DEEP.md` §3.1 `[doc claim]` and its `AgentC_VectorFetch` `FrInterruptController.processInterrupt` harness `[doc claim]` (not re-run here). `[emulator]` here only proves the 0x400-byte copy to 0x8008C200; no interrupt was raised.

### C.4 0x80200000 (0x38 B, 14 BE words) and the zero fills

`z38-wa.asm` `[code]`; copy loop 2 above; additionally `z38-code-wa.asm` is the CODE view.

| run | file / mem | word |
|---|---|---|
| 0x80200000 | 0x00C1C / 0x0E0C1C | 0x8008BD28 |
| 0x80200004 | 0x00C20 / 0x0E0C20 | 0x8008219A |
| 0x80200008 | 0x00C24 / 0x0E0C24 | 0x80082290 |
| 0x8020000C | 0x00C28 / 0x0E0C28 | 0x80082332 |
| 0x80200010 | 0x00C2C / 0x0E0C2C | 0x80082374 |
| 0x80200014 | 0x00C30 / 0x0E0C30 | 0x8008245C |
| 0x80200018 | 0x00C34 / 0x0E0C34 | 0x00000000 |
| 0x8020001C | 0x00C38 / 0x0E0C38 | 0x00000000 |
| 0x80200020 | 0x00C3C / 0x0E0C3C | 0x00000000 |
| 0x80200024 | 0x00C40 / 0x0E0C40 | 0x00000000 |
| 0x80200028 | 0x00C44 / 0x0E0C44 | 0x00000000 |
| 0x8020002C | 0x00C48 / 0x0E0C48 | 0x00000000 |
| 0x80200030 | 0x00C4C / 0x0E0C4C | 0x00000000 |
| 0x80200034 | 0x00C50 / 0x0E0C50 | 0x00000000 |

Six pointers into ramcode/ramdata (0x8008BD28 is inside ramdata; 0x8008219A, 0x80082290, 0x80082332, 0x80082374, 0x8008245C are valid instruction starts in `ramcode.asm` `[code]`), then 8 zero words. The block is read at 0x80081E80 and 0x80081F0A (`LDI:32 #0x80200000,R0`) `[code]`. Its exact purpose `[unknown]`: settle with a kernel run / trace of those two readers.

`0x80200038` zero fill `[code]`/`[emulator]`: no `resident.bin` bytes are consumed; `0xE0AEA-0xE0B00` writes 0x148 32-bit zeros to 0x80200038-0x80200557 inclusive (0x520 B). Ramcode touches the base at `0x80081592 LDI:32 #0x80200038,R8`, `0x8008164C ST R0,@R8` and 10+ other sites `[code]`. The second fill (`0xE0B02-0xE0B12`) sets `R1=0`, so `0xE0B0C BEQ 0xE0B14` skips it: 0 bytes written to 0x80200558 `[emulator]` sentinel. Contents of 0x80200558+ after boot: `[unknown]` (plain-RAM emulator cannot model the kernel/REALOS heap).

### C.5 ramdata at run 0x8008BCD8 (0x528 B = 1,320 B)

`rdata-wa.asm` = all 330 32-bit words as `DATA:32`; `rdata-code-wa.asm` = CODE view; the copy is verified byte-for-byte `[emulator]`. Exact structural decode `[code]`:

| file (mem) | run | bytes | content |
|---|---|---:|---|
| 0x02024 (0xE2024) | 0x8008BCD8 | 0x5C | 12 real NUL-terminated strings (`A:\` x3, `L830????.BIN`, `R830????.BIN`, `A:` x3, `ATAM` x4) plus zero padding (§d); 16 printable+NUL runs >=2 in total |
| 0x02080 (0xE2080) | 0x8008BD34 | 0x78 | 30-word table of 0x80082812 / 0x80082822 |
| 0x020F8 (0xE20F8) | 0x8008BDAC | 0x2C | 11-word mixed struct: 0x00000000 x2, 0x00000002, 0x800835C6, 0x8008BE00, 0x00000003, 0x00000001, 0x800835C6, 0x802000C0, 0x00000008, 0x00000001 |
| 0x02124 (0xE2124) | 0x8008BDD8 | 0x28 | 10-word pointer table: 0x800835C6, 0x800834B0, 0x800834BA, 0x800834F0, 0x80083522, 0x8008333E, 0x8008335C, 0x800833B2, 0x800833E2, 0x8008343A |
| 0x0214C (0xE214C) | 0x8008BE00 | 0x64 | 25 numeric/flag words: 0xAAAAAA00, 0, 0x00000002, 0x00000004, 0x00000008, 0x00000010, 0x00000020, 0x00000040, 0x00000080, 0x00000100, 0x000001F8, 0x000003F0, 0x000007E0, 0x00000FC0, 0x00001FA0, 0x00004000, 0x00008000, 0x00006162, 0x0000C2BA, 0x00013C68, 0x000278D0, 0x0001220A x4, 0x000186A0 |
| 0x021B0 (0xE21B0) | 0x8008BE64 | 0xA4 | 41-word pointer table 0x80087246 ... 0x8008744A (ramcode function pointers) |
| 0x02254 (0xE2254) | 0x8008BF08 | 0x4 | `VOL\0` volume-label string |
| 0x02258 (0xE2258) | 0x8008BF0C | 0x1F0 | 124-word dispatch table of 0x8008B288/0x8008B28E/0x8008B276/0x8008B280 then 0x8008B76E/0x8008B786 |
| 0x02448 (0xE2448) | 0x8008C0FC | 0x81 | byte tables, exact RLE: 0x00 x1, 0x08 x9, 0x0C x5, 0x08 x18, 0x05 x1, 0x02 x15, 0x20 x10, 0x02 x7, 0x90 x6, 0x80 x20, 0x02 x6, 0x50 x6, 0x40 x20, 0x02 x4, 0x08 x1 |
| 0x024C9 (0xE24C9) | 0x8008C17D | 0x80 | 128 zero bytes |
| 0x02549 (0xE2549) | 0x8008C1FD | 0x3 | 0xFF 0xFF 0xFF (ambiguous padding, C12) |

Key excerpt of the first 32 bytes `[code]` (run 0x8008BCD8):
```
41 3a 5c 00 41 3a 5c 00 41 3a 5c 00 4c 38 33 30  A:\.A:\.A:\.L830
3f 3f 3f 3f 2e 42 49 4e 00 00 00 00 52 38 33 30  ???? .BIN....R830
```

Exact run-address references in `ramcode.asm` (mirrored by the same bytes in `resident.asm` at the storage address) `[code]`:

| run | file | referenced at (ramcode / resident mirror) |
|---|---|---|
| 0x8008BCD8 | 0x02024 | 0x80081868 / 0x0E0B6C, 0x0E29E4 |
| 0x8008BCDC | 0x02028 | 0x80081768 / 0x0E28E4 |
| 0x8008BCE0 | 0x0202C | 0x800815BE / 0x0E273A |
| 0x8008BCE4 | 0x02030 | 0x8008156A / 0x0E26E6 |
| 0x8008BCF4 | 0x02040 | 0x80081556 / 0x0E26D2 |
| 0x8008BD04 | 0x02050 | 0x80081534 / 0x0E26B0 |
| 0x8008BD08 | 0x02054 | 0x80081500 / 0x0E267C |
| 0x8008BD10 | 0x0205C | 0x800814F0 / 0x0E266C |
| 0x8008BD18 | 0x02064 | 0x800814DA / 0x0E2656 |
| 0x8008BD1C | 0x02068 | 0x800814C4 / 0x0E2640 |
| 0x8008BD20 | 0x0206C | 0x80081490 / 0x0E260C |
| 0x8008BD30 | 0x0207C | 0x80082408, 0x800824F0, 0x800825EE / 0x0E3584, 0x0E366C, 0x0E376A |
| 0x8008BD34 | 0x02080 | 0x80082808 / 0x0E3984 |
| 0x8008BDAC | 0x020F8 | 0x80082AE8, 0x80082C30 / 0x0E3C64, 0x0E3DAC |
| 0x8008BDDC | 0x02128 | 0x80083576 / 0x0E46F2 |
| 0x8008BDEC | 0x02138 | 0x80083498 / 0x0E4614 |
| 0x8008BE00 | 0x0214C | 0x80082CCE / 0x0E3E4A |
| 0x8008BE04 | 0x02150 | 0x80084314 / 0x0E5490 |
| 0x8008BE40 | 0x0218C | 0x80087614 / 0x0E8790 |
| 0x8008BE64 | 0x021B0 | 0x8008723C / 0x0E83B8 |
| 0x8008BEA0 | 0x021EC | 0x800872C6 / 0x0E8442 |
| 0x8008BEB0 | 0x021FC | 0x80087340 / 0x0E84BC |
| 0x8008BEDC | 0x02228 | 0x800873EA / 0x0E8566 |
| 0x8008BF08 | 0x02254 | 0x80088DE6 / 0x0E9F62 |
| 0x8008BF0C | 0x02258 | 0x8008B26A / 0x0EC3E6 |
| 0x8008BF84 | 0x022D0 | 0x8008B762 / 0x0EC8DE |
| 0x8008C0FC | 0x02448 | 0x800818E6 / 0x0E2A62 |

Semantics of the numeric tables and byte tables (beyond "copied to RAM and read as words/bytes by the listed sites") `[unknown]`: settle with an emulator run of the ramcode consumers with a PC/data trace, or with the REALOS/FAT driver symbol table.

### C.6 ramcode at run 0x800813D0 (0xA908 B)

Mapping verified two ways `[code]`:

- `ramcode.bin` (43,272 B) == `resident.bin[0x254C : 0x254C+0xA908]` byte-for-byte; `ramdata.bin` (1,320 B) == `resident.bin[0x2024 : 0x2024+0x528]` byte-for-byte.
- All 17,733 instruction lines of `ramcode.asm` are **identical** (address + hexcode + mnemonic) to the 17,733 lines of `rcode-wa.asm` produced by `Dfr` from `resident.bin` at `-i 0x800813D0-0x8008BCD7=0x254C -m ...=CODE -waddress -whexcode`; only the header (date/input/output path) differs. Run 0x800813D0-0x8008BCD6 (last two bytes 0xFFFF at 0x8008BCD6 = `BHI:D 0x8008BCD6`).

Function boundaries proven by direct control flow `[code]`: 946 `CALL` lines, 241 distinct direct `CALL` targets that are valid instruction starts inside the range (the 242nd value on a `CALL` line is the computed `0x80087D7C CALL @R12 ; 0x80080640` into kernel code). 307 `RET`/`RET:D`/`RETI` markers, 89 `INT #0x40` instructions, 270 `ENTER` instructions. Additional proven entry points: 0x800813D0 / 0x80081968 / 0x80082898 = the three ktab task entries (0x80080020/0x3C/0x58) and `docs/RESIDENT-CODE.md:55-56` `[doc claim]`; 0x800819BA (called by resident `0xE0C16 CALL @R13`); vector targets 0x8008427E, 0x80081BE2, 0x80081BC0, 0x8008345A, 0x80087D68, 0x80083550; and 0x80087DA2 (default vector 0x800800F4 jumps there).

Key excerpt `[code]` (`0x800813D0` card/flash task, `ramcode.asm`):
```
800813D0  1708           ST      R8,@-R15
800813D2  1781           ST      RP,@-R15
800813D4  0F01           ENTER   #0x004
800813D6  9F88 5000 0100 LDI:32  #0x50000100,R8
800813DC  9F8C 8008 2882 LDI:32  #0x80082882,R12
800813E2  971C           CALL    @R12          ; 0x80082882
800813E4  D02E           CALL    0x80081442
800813E6  D041           CALL    0x8008146A
800813E8  A814           CMP     #0x1,R4
800813EA  E214           BEQ     0x80081414
800813EC  E012           BRA     0x80081412
800813EE  8B80           MOV     R8,R0
800813F0  A4C0           ADD     #0xC,R0
800813F2  9180           BORH    #0x8,@R0
800813F4  9B04 01F4      LDI:20  #0x001F4,R4
```

Complete list of the 241 direct `CALL` targets (proven function starts, `[code]`; call-site lists in `ramcode-call-targets.txt`):

```
0x80081442, 0x8008146A, 0x8008158A, 0x8008173C, 0x80081862, 0x8008192E, 0x80081944, 0x800819DC, 0x80081BAC, 0x80081C04, 0x80081C5E, 0x80081CC0, 0x80081D02, 0x80081D46, 0x80081D96, 0x80081DE2, 0x80081E34, 0x80081E46, 0x80081E60, 0x80081E7C, 0x80081EB8, 0x80082026, 0x800820A4, 0x80082102, 0x8008219A, 0x800821EC, 0x80082544, 0x800825B4, 0x800825E6, 0x8008282E, 0x8008283E, 0x8008284E, 0x8008285E, 0x80082882, 0x800828F0, 0x800829E6, 0x80082A64, 0x80082BE8, 0x80082C5E, 0x80082EF0, 0x80082FEE, 0x800831B0, 0x80083210, 0x80083258, 0x800832D8, 0x80083594, 0x80083602, 0x80083648, 0x800836B4, 0x800836FA, 0x80083746, 0x800837CE, 0x80083848, 0x800838D8, 0x80083952, 0x800839CC, 0x80083A4C, 0x80083ACC, 0x80083B4C, 0x80083BB4, 0x80083C34, 0x80083C9C, 0x80083D04, 0x80083D6C, 0x80083DD4, 0x80083EA8, 0x80083FE4, 0x800840D8, 0x800841CC, 0x800843AA, 0x80084460, 0x80084530, 0x800845AA, 0x80084666, 0x80084734, 0x80084746, 0x80084784, 0x800847EE, 0x8008480E, 0x800848BE, 0x800848D0, 0x80084A70, 0x80084BB4, 0x80084D5E, 0x80084F08, 0x80084FB4, 0x80085082, 0x8008514E, 0x800852A2, 0x800855A4, 0x80085612, 0x800856D8, 0x80085780, 0x80085894, 0x80085A26, 0x80085B1E, 0x80085BE6, 0x80085D5E, 0x80085E3A, 0x80085EEC, 0x80085FE8, 0x8008613C, 0x8008626A, 0x8008632E, 0x800863B4, 0x8008646C, 0x800865AA, 0x80086690, 0x8008673E, 0x80086876, 0x800868E2, 0x80086934, 0x8008696A, 0x800869AC, 0x800869E2, 0x80086A56, 0x80086A90, 0x80086AA8, 0x80086AC0, 0x80086C5A, 0x80086CAC, 0x80086D84, 0x80086E1A, 0x80086E38, 0x80086E56, 0x80086F76, 0x80087096, 0x800870D4, 0x80087130, 0x80087190, 0x800871F0, 0x80087322, 0x80087470, 0x80087486, 0x8008749A, 0x800874B4, 0x80087552, 0x80087586, 0x800875F2, 0x800876F4, 0x80087772, 0x800877AE, 0x800877E0, 0x80087834, 0x8008786C, 0x80087886, 0x800878D0, 0x800878E2, 0x8008795A, 0x80087B2A, 0x80087C6E, 0x80087C8A, 0x80087CA8, 0x80087D08, 0x80087D96, 0x80087DF2, 0x80087E6A, 0x80087EEE, 0x80087EF6, 0x80087F86, 0x80088006, 0x80088072, 0x800880BE, 0x80088108, 0x80088158, 0x80088196, 0x800881FA, 0x800882B8, 0x80088342, 0x800884CA, 0x800884E6, 0x800884EE, 0x8008854E, 0x80088758, 0x80088932, 0x800889F4, 0x80088AFE, 0x80088BAA, 0x800890A2, 0x80089110, 0x8008916E, 0x80089198, 0x800893E4, 0x8008955C, 0x800895C0, 0x8008963A, 0x800896CC, 0x8008977E, 0x800897E8, 0x80089834, 0x80089838, 0x800899AC, 0x80089B92, 0x80089DE0, 0x8008A1A4, 0x8008A21E, 0x8008A3D6, 0x8008A400, 0x8008A4EA, 0x8008A66E, 0x8008A7F2, 0x8008A828, 0x8008A84C, 0x8008A8D2, 0x8008AA42, 0x8008AAC8, 0x8008AACC, 0x8008AC6E, 0x8008AE0C, 0x8008B008, 0x8008B08A, 0x8008B15A, 0x8008B186, 0x8008B3AA, 0x8008B48C, 0x8008B51E, 0x8008B522, 0x8008B526, 0x8008B52A, 0x8008B52C, 0x8008B572, 0x8008B5B6, 0x8008B666, 0x8008B6CE, 0x8008B6EA, 0x8008B7C8, 0x8008B852, 0x8008B8AC, 0x8008B92C, 0x8008BA8E, 0x8008BB06, 0x8008BB3A, 0x8008BB88, 0x8008BBD6, 0x8008BC1E, 0x8008BC66, 0x8008BC76, 0x8008BC84, 0x8008BC98, 0x8008BCA6, 0x8008BCB6
```

`[code]` documented routines among these: 0x8008146A (card task), 0x8008158A / 0x8008173C (R830/L830 flash), 0x80081862 (name match), 0x80081944 (jump to `[0xDFFFC]`), 0x80081C04 (erase loop), 0x80081E46 / 0x80081E60 (L830 erase/write wrappers), 0x800835C6 (empty serial record handler) — labels from `docs/RESIDENT-CODE.md` and `docs/RECOVERY-DEEP.md` `[doc claim]`; each address above is a valid instruction start and direct `CALL` target or named entry `[code]`.

---

## (d) Strings / tables / magic-value inventory

### D.1 All ASCII runs (>=4 printable bytes) in `resident.bin`

64 runs `[code]`. `run` is the address after the copy for bytes inside a copy source; `refs` = count of `#0x<mem>` / `#0x<run>` literals across `resident.asm`, `kcode-wa.asm`, `ramcode.asm` and the main disassembly. "incidental" means the bytes are opcodes/immediates or numeric tables, not a NUL-terminated string `[code]`; no reference found is not proof of absence (computed references not excluded).

| file (mem) | run | len | bytes | refs | classification |
|---|---|---:|---|---|
| 0x00F8D (0x0E0F8D) | 0x80080339 | 108 | `6Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999` | - | NUL-terminated string / kernel banner (see D.2) |
| 0x01160 (0x0E1160) | 0x8008050C | 4 | `PC02` | - | incidental printable run inside code or numeric tables |
| 0x01186 (0x0E1186) | 0x80080532 | 4 | `0#02` | - | incidental printable run inside code or numeric tables |
| 0x011C9 (0x0E11C9) | 0x80080575 | 9 | `. 3 D U f` | - | incidental printable run inside code or numeric tables |
| 0x011D8 (0x0E11D8) | 0x80080584 | 6 | `0%050B` | - | incidental printable run inside code or numeric tables |
| 0x011EA (0x0E11EA) | 0x80080596 | 4 | `0'03` | - | incidental printable run inside code or numeric tables |
| 0x01215 (0x0E1215) | 0x800805C1 | 7 | `. 3 D U` | - | incidental printable run inside code or numeric tables |
| 0x01222 (0x0E1222) | 0x800805CE | 4 | `0C0R` | - | incidental printable run inside code or numeric tables |
| 0x01264 (0x0E1264) | 0x80080610 | 4 | `0C0b` | - | incidental printable run inside code or numeric tables |
| 0x0128A (0x0E128A) | 0x80080636 | 4 | `0C0b` | - | incidental printable run inside code or numeric tables |
| 0x012CD (0x0E12CD) | 0x80080679 | 4 | `(0V ` | - | incidental printable run inside code or numeric tables |
| 0x0133D (0x0E133D) | 0x800806E9 | 4 | `)0& ` | - | incidental printable run inside code or numeric tables |
| 0x01347 (0x0E1347) | 0x800806F3 | 5 | `g >@E` | - | incidental printable run inside code or numeric tables |
| 0x0183F (0x0E183F) | 0x80080BEB | 5 | `\ F W` | - | incidental printable run inside code or numeric tables |
| 0x018CF (0x0E18CF) | 0x80080C7B | 9 | `.@3 e F W` | - | incidental printable run inside code or numeric tables |
| 0x018E0 (0x0E18E0) | 0x80080C8C | 4 | `0(Pc` | - | incidental printable run inside code or numeric tables |
| 0x018F0 (0x0E18F0) | 0x80080C9C | 4 | `0X0x` | - | incidental printable run inside code or numeric tables |
| 0x01CC5 (0x0E1CC5) | 0x80081071 | 5 | `0 W@v` | - | incidental printable run inside code or numeric tables |
| 0x01CFA (0x0E1CFA) | 0x800810A6 | 4 | ` n1%` | - | incidental printable run inside code or numeric tables |
| 0x01DA2 (0x0E1DA2) | 0x8008114E | 4 | `0VPw` | - | incidental printable run inside code or numeric tables |
| 0x01EA6 (0x0E1EA6) | 0x80081252 | 4 | `0VPw` | - | incidental printable run inside code or numeric tables |
| 0x01FF2 (0x0E1FF2) | 0x8008139E | 6 | `@(@9@J` | - | incidental printable run inside code or numeric tables |
| 0x01FFE (0x0E1FFE) | 0x800813AA | 6 | `P(P9PJ` | - | incidental printable run inside code or numeric tables |
| 0x0200A (0x0E200A) | 0x800813B6 | 7 | `@V@g@x@` | - | incidental printable run inside code or numeric tables |
| 0x02015 (0x0E2015) | 0x800813C1 | 8 | `NPVPgPxP` | - | incidental printable run inside code or numeric tables |
| 0x02030 (0x0E2030) | 0x8008BCE4 | 12 | `L830????.BIN` | 2 | NUL-terminated string / kernel banner (see D.2) |
| 0x02040 (0x0E2040) | 0x8008BCF4 | 12 | `R830????.BIN` | 2 | NUL-terminated string / kernel banner (see D.2) |
| 0x02054 (0x0E2054) | 0x8008BD08 | 4 | `ATAM` | 2 | NUL-terminated string / kernel banner (see D.2) |
| 0x0205C (0x0E205C) | 0x8008BD10 | 4 | `ATAM` | 2 | NUL-terminated string / kernel banner (see D.2) |
| 0x0206C (0x0E206C) | 0x8008BD20 | 4 | `ATAM` | 2 | NUL-terminated string / kernel banner (see D.2) |
| 0x02074 (0x0E2074) | 0x8008BD28 | 4 | `ATAM` | - | NUL-terminated string / kernel banner (see D.2) |
| 0x02252 (0x0E2252) | 0x8008BF06 | 5 | `tJVOL` | - | incidental printable run inside code or numeric tables |
| 0x02479 (0x0E2479) | 0x8008C12D | 10 | `          ` | - | incidental printable run inside code or numeric tables |
| 0x024AA (0x0E24AA) | 0x8008C15E | 26 | `PPPPPP@@@@@@@@@@@@@@@@@@@@` | - | incidental printable run inside code or numeric tables |
| 0x02A1D (0x0E2A1D) | 0x800818A1 | 4 | `B  ?` | - | incidental printable run inside code or numeric tables |
| 0x02E20 (0x0E2E20) | 0x80081CA4 | 6 | ` $ 5 F` | - | incidental printable run inside code or numeric tables |
| 0x02E4C (0x0E2E4C) | 0x80081CD0 | 4 | `   !` | - | incidental printable run inside code or numeric tables |
| 0x02E56 (0x0E2E56) | 0x80081CDA | 4 | ` 1 2` | - | incidental printable run inside code or numeric tables |
| 0x02E6C (0x0E2E6C) | 0x80081CF0 | 4 | `0@ @` | - | incidental printable run inside code or numeric tables |
| 0x02E8E (0x0E2E8E) | 0x80081D12 | 4 | `00 0` | - | incidental printable run inside code or numeric tables |
| 0x02EB0 (0x0E2EB0) | 0x80081D34 | 4 | `00 0` | - | incidental printable run inside code or numeric tables |
| 0x02F3E (0x0E2F3E) | 0x80081DC2 | 4 | `@p !` | - | incidental printable run inside code or numeric tables |
| 0x02F44 (0x0E2F44) | 0x80081DC8 | 4 | ` $@u` | - | incidental printable run inside code or numeric tables |
| 0x02FC8 (0x0E2FC8) | 0x80081E4C | 4 | ` $ 5` | - | incidental printable run inside code or numeric tables |
| 0x02FE2 (0x0E2FE2) | 0x80081E66 | 6 | ` $ 5 F` | - | incidental printable run inside code or numeric tables |
| 0x03099 (0x0E3099) | 0x80081F1D | 4 | `X T/` | - | incidental printable run inside code or numeric tables |
| 0x0351B (0x0E351B) | 0x8008239F | 4 | `Z  ?` | - | incidental printable run inside code or numeric tables |
| 0x03574 (0x0E3574) | 0x800823F8 | 4 | `?t/p` | - | incidental printable run inside code or numeric tables |
| 0x03603 (0x0E3603) | 0x80082487 | 4 | `Z  ?` | - | incidental printable run inside code or numeric tables |
| 0x0365C (0x0E365C) | 0x800824E0 | 4 | `?t/p` | - | incidental printable run inside code or numeric tables |
| 0x05734 (0x0E5734) | 0x800845B8 | 4 | ` 0 A` | - | incidental printable run inside code or numeric tables |
| 0x057F0 (0x0E57F0) | 0x80084674 | 4 | ` 0 A` | - | incidental printable run inside code or numeric tables |
| 0x08608 (0x0E8608) | 0x8008748C | 4 | ` 0 !` | - | incidental printable run inside code or numeric tables |
| 0x08DF0 (0x0E8DF0) | 0x80087C74 | 4 | `   !` | - | incidental printable run inside code or numeric tables |
| 0x08DF6 (0x0E8DF6) | 0x80087C7A | 4 | `   !` | - | incidental printable run inside code or numeric tables |
| 0x08E2A (0x0E8E2A) | 0x80087CAE | 4 | `   1` | - | incidental printable run inside code or numeric tables |
| 0x08E3A (0x0E8E3A) | 0x80087CBE | 4 | ` 0 !` | - | incidental printable run inside code or numeric tables |
| 0x08E58 (0x0E8E58) | 0x80087CDC | 4 | `   1` | - | incidental printable run inside code or numeric tables |
| 0x08E6A (0x0E8E6A) | 0x80087CEE | 4 | ` 0 !` | - | incidental printable run inside code or numeric tables |
| 0x093CB (0x0E93CB) | 0x8008824F | 4 | `\ w?` | - | incidental printable run inside code or numeric tables |
| 0x09982 (0x0E9982) | 0x80088806 | 4 | ` p d` | - | incidental printable run inside code or numeric tables |
| 0x0BAE1 (0x0EBAE1) | 0x8008A965 | 7 | `# y d u` | - | incidental printable run inside code or numeric tables |
| 0x0BB34 (0x0EBB34) | 0x8008A9B8 | 4 | ` p d` | - | incidental printable run inside code or numeric tables |
| 0x1FBC4 (0x0FFBC4) | - | 26 | `Ver.0.03  Q0830 2011/09/12` | - | NUL-terminated string / kernel banner (see D.2) |

### D.2 All NUL-terminated strings (>=2 printable bytes)

`[code]` From the three string-bearing regions; RAM data strings carry run-address references listed in C.5. Strings are shown as Python byte-string `repr` values, so a backslash appears doubled (`'A:\\'` = the 3 bytes 41 3A 5C). Short printable+NUL pairs inside numeric tables (e.g. `'("'`, `'ab'`, `'<h'`, `'tJVOL'`) are incidental byte coincidences, not established strings `[unknown]`; no static literal points to them, computed references not excluded.

```
## ramdata
file 0x02024 mem 0x0E2024 run 0x8008BCD8 len 3+NUL: 'A:\\'
file 0x02028 mem 0x0E2028 run 0x8008BCDC len 3+NUL: 'A:\\'
file 0x0202C mem 0x0E202C run 0x8008BCE0 len 3+NUL: 'A:\\'
file 0x02030 mem 0x0E2030 run 0x8008BCE4 len 12+NUL: 'L830????.BIN'
file 0x02040 mem 0x0E2040 run 0x8008BCF4 len 12+NUL: 'R830????.BIN'
file 0x02050 mem 0x0E2050 run 0x8008BD04 len 2+NUL: 'A:'
file 0x02054 mem 0x0E2054 run 0x8008BD08 len 4+NUL: 'ATAM'
file 0x0205C mem 0x0E205C run 0x8008BD10 len 4+NUL: 'ATAM'
file 0x02064 mem 0x0E2064 run 0x8008BD18 len 2+NUL: 'A:'
file 0x02068 mem 0x0E2068 run 0x8008BD1C len 2+NUL: 'A:'
file 0x0206C mem 0x0E206C run 0x8008BD20 len 4+NUL: 'ATAM'
file 0x02074 mem 0x0E2074 run 0x8008BD28 len 4+NUL: 'ATAM'
file 0x020F6 mem 0x0E20F6 run 0x8008BDAA len 2+NUL: '("'
file 0x0218E mem 0x0E218E run 0x8008BE42 len 2+NUL: 'ab'
file 0x02196 mem 0x0E2196 run 0x8008BE4A len 2+NUL: '<h'
file 0x02252 mem 0x0E2252 run 0x8008BF06 len 5+NUL: 'tJVOL'
## kernel copy
file 0x00F8D mem 0x0E0F8D run 0x80080339 len 108+NUL: '6Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999'
file 0x01105 mem 0x0E1105 run 0x800804B1 len 2+NUL: '.@'
file 0x0114B mem 0x0E114B run 0x800804F7 len 2+NUL: '.@'
file 0x01171 mem 0x0E1171 run 0x8008051D len 2+NUL: '.@'
file 0x01197 mem 0x0E1197 run 0x80080543 len 2+NUL: '.@'
file 0x011BD mem 0x0E11BD run 0x80080569 len 2+NUL: '.@'
file 0x01209 mem 0x0E1209 run 0x800805B5 len 2+NUL: '.@'
file 0x0124F mem 0x0E124F run 0x800805FB len 2+NUL: '.@'
file 0x01275 mem 0x0E1275 run 0x80080621 len 2+NUL: '.@'
## version block
file 0x1FBC4 mem 0x0FFBC4 run - len 26+NUL: 'Ver.0.03  Q0830 2011/09/12'
```

Filename patterns `[code]`: `R830????.BIN` at file 0x02040 / run 0x8008BCF4 (used by `0x80081556 LDI:32 #0x8008BCF4,R4`; `docs/RESIDENT-CODE.md` §2 `[doc claim]` says R is searched first) and `L830????.BIN` at file 0x02030 / run 0x8008BCE4 (`0x8008156A LDI:32 #0x8008BCE4,R4`). Name-match routine 0x80081862 `[doc claim]`. `A:\` x3, `A:` x3, `ATAM` x4 and `VOL` are the other real strings; the 0x8008BCD8 run address is also used as a base at `0x80081868`.

Kernel banner `[code]`: 107 printable chars `Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999` at file 0x00F8E-0x00FF8 / run 0x8008033A-0x800803A4, NUL at 0x00FF9 / 0x800803A5; `0x80080338 BRA 0x800803A6` jumps over it. The printable-run scanner reports a 108-char run starting at 0x00F8D with a leading `6`: that byte is the low byte of the `E036` `BRA` opcode, not part of the string `[code]`. No `#0x8008033A` or `#0x000E0F8E` literal appears in the four disassemblies `[code]`; computed references not excluded. No reader found `[unknown]`.

Version block `[code]`: file 0x1FBC0-0x1FBDF / mem 0xFFBC0-0xFFBDF = `00 0F FB C4` (BE word 0x000FFBC4, a pointer to mem 0xFFBC4) + `Ver.0.03  Q0830 2011/09/12` + `00 00`; main readers `0x197EEE`, `0x206E78`, `0x206E88`, `0x206E9A` (`LD @R0/R1 ; 0x000FFBC0`).

### D.3 32-bit word tables

| file (mem) | run | words | decoded / role | evidence |
|---|---|---:|---|---|
| 0x00C1C (0xE0C1C) | 0x80200000 | 14 | 6 pointers + 8 zeros | C.4, `z38-wa.asm` |
| 0x00C54 (0xE0C54) | 0x80080000 | 56 | kernel config / 3 task entries, flags, pointers | C.1, `ktab-wa.asm` |
| 0x1FC00 (0xFFC00) | 0x8008C200 | 256 | INT vector table (244 defaults, 11 distinct) | C.3, `vecV-wa.asm` |
| 0x02080 (0xE2080) | 0x8008BD34 | 30 | 0x80082812 / 0x80082822 | C.5 |
| 0x020F8 (0xE20F8) | 0x8008BDAC | 11 | mixed small constants and pointers | C.5 |
| 0x02124 (0xE2124) | 0x8008BDD8 | 10 | ramcode pointer table | C.5 |
| 0x0214C (0xE214C) | 0x8008BE00 | 25 | numeric / threshold constants | C.5 |
| 0x021B0 (0xE21B0) | 0x8008BE64 | 41 | ramcode pointer table 0x80087246..0x8008744A | C.5 |
| 0x02258 (0xE2258) | 0x8008BF0C | 124 | dispatch table 0x8008B2xx / 0x8008B76E / 0x8008B786 | C.5 |

Aligned-BE-word scan for clusters of >=4 "pointer-like" words (0x8008xxxx, 0x8020xxxx, 0x000Exxxx, 0x40000-0xCBFFFF) found 8 clusters: the 6 real tables above plus 0x00D64-0x00D73 and 0x00DA0-0x00DB7 inside the kernel code copy. Those two are **rejected** as tables `[code]`: their words are 0x00000000/0x00040000/0x00000004 patterns produced by repeated `LD @(R13,R0),R0` / `LD @(R13,R0),R4` opcodes (e.g. `kcode-wa.asm` 0x80080110-0x8008015E), i.e. code bytes, not pointers.

### D.4 Magic values and key constants `[code]`

| value | where | role / reference |
|---|---|---|
| 0x000E0000 | 0xFFFFC / file 0x1FFFC | reset/INT#0 vector; copied to 0x8008C5FC |
| 0x00040000 | decoded stock image offset 0x9FFFC = mem `[0xDFFFC]` (verified `[code]`) | main-program entry used by `0xE029E JMP @R1`; `docs/RESIDENT-CODE.md` `[doc claim]` |
| 0x8008C200 | `0xE0012`, `0xE0BD8`, `0xE0BEC` | vector destination / TBR base |
| 0x80095B80 | `0xE000C`, ktab 0x80080004 | initial SP |
| 0x800802EE | `0xE0BF4` | post-copy `JMP @R0` target |
| 0x800800F4 | 244 vector words | default vector -> 0x80087DA2 |
| 0x80087DA2 | `0x800800F4` | endless LED toggle (`docs/RECOVERY-DEEP.md` §3.1 `[doc claim]`) |
| 0x80202508 / 0x80202908 / 0x80202D08 | ktab 0x80080024/0x40/0x5C | task stack pointers |
| 0x800813D0 / 0x80081968 / 0x80082898 | ktab 0x80080020/0x3C/0x58 | three task entries |
| 0x80081380 | ktab 0x800800DC | kernel-code pointer |
| 0xFFFFFFFF | ktab 0x80080008, `0xE0294`, ktab-code | blank-check constant |
| 0xC0000000 / 0x40000000 / 0x80000000 | ktab 0x8008001C/0x38/0x54/0x70 | flags |
| 0x4154414D ("ATAM") | 0x02054, 0x0205C, 0x0206C, 0x02074 | FAT/card magic; 4 direct run-address refs |
| 0x000FFBC4 | 0x1FBC0 | pointer to version string |
| 0x096DEA10, 0x700000F5, 0x03270100, 0x710000F5, 0x02250501, 0x400001CD, 0x01105502, 0x7F00008D, 0x01105500, 0x7F01009D, 0x02105500, 0xC7000000 | `0xE0030`-`0xE0AD2` | chip-select / bus / port setup immediates in reset code |
| 0x01B77400 | `0xE05B6`, `0xE05C4` | clock/setup immediate |
| 0x50000000-0x5000031A | `0xE0000`-`0xE0AC6` | 121 `LDI:32` port-block literals (`docs/RECOVERY-PIN.md` §2.2 `[doc claim]`) |
| 0x00000520 / 0x80200038 / 0x80200558 | `0xE0AEC`, `0xE0AF2`, `0xE0B04` | zero-fill length / bases |
| 0x0000A908 / 0x00000528 / 0x000000E0 / 0x000012F0 / 0x00000400 | `0xE0B38`..`0xE0BC8` | six copy lengths |

---

## Appendix R: complete range lists for discontiguous classes

Generated by the exact byte-classification run; every line is `[code]` for its address and `[unknown]`/[code] as labelled in the table above. `classification-ranges.txt` in the temp folder is the machine-readable master.

### C5 kernel_code_candidates (79 ranges, 3000 bytes)

```
0x00D34-0x00D3F (mem 0x0E0D34-0x0E0D3F)  12 B
0x00D48-0x00D4F (mem 0x0E0D48-0x0E0D4F)  8 B
0x00EB8-0x00F33 (mem 0x0E0EB8-0x0E0F33)  124 B
0x00F36-0x00F3F (mem 0x0E0F36-0x0E0F3F)  10 B
0x00F42-0x00F8D (mem 0x0E0F42-0x0E0F8D)  76 B
0x00FFA-0x01029 (mem 0x0E0FFA-0x0E1029)  48 B
0x0102C-0x010C1 (mem 0x0E102C-0x0E10C1)  150 B
0x010C4-0x010F9 (mem 0x0E10C4-0x0E10F9)  54 B
0x010FC-0x01165 (mem 0x0E10FC-0x0E1165)  106 B
0x01168-0x0118B (mem 0x0E1168-0x0E118B)  36 B
0x0118E-0x011B1 (mem 0x0E118E-0x0E11B1)  36 B
0x011B4-0x011FD (mem 0x0E11B4-0x0E11FD)  74 B
0x01200-0x0123F (mem 0x0E1200-0x0E123F)  64 B
0x01242-0x01243 (mem 0x0E1242-0x0E1243)  2 B
0x01246-0x01269 (mem 0x0E1246-0x0E1269)  36 B
0x0126C-0x0128F (mem 0x0E126C-0x0E128F)  36 B
0x01292-0x013C1 (mem 0x0E1292-0x0E13C1)  304 B
0x013C4-0x014E5 (mem 0x0E13C4-0x0E14E5)  290 B
0x014E8-0x01519 (mem 0x0E14E8-0x0E1519)  50 B
0x0151C-0x015F9 (mem 0x0E151C-0x0E15F9)  222 B
0x015FC-0x0161D (mem 0x0E15FC-0x0E161D)  34 B
0x0169E-0x016AF (mem 0x0E169E-0x0E16AF)  18 B
0x016B2-0x016B5 (mem 0x0E16B2-0x0E16B5)  4 B
0x016B8-0x016BB (mem 0x0E16B8-0x0E16BB)  4 B
0x016EC-0x016EF (mem 0x0E16EC-0x0E16EF)  4 B
0x016FA-0x016FD (mem 0x0E16FA-0x0E16FD)  4 B
0x0172C-0x01733 (mem 0x0E172C-0x0E1733)  8 B
0x01782-0x0178D (mem 0x0E1782-0x0E178D)  12 B
0x01790-0x017A9 (mem 0x0E1790-0x0E17A9)  26 B
0x017AC-0x017B7 (mem 0x0E17AC-0x0E17B7)  12 B
0x017E4-0x01819 (mem 0x0E17E4-0x0E1819)  54 B
0x0181C-0x01825 (mem 0x0E181C-0x0E1825)  10 B
0x01828-0x0182D (mem 0x0E1828-0x0E182D)  6 B
0x01878-0x01887 (mem 0x0E1878-0x0E1887)  16 B
0x0188A-0x018AD (mem 0x0E188A-0x0E18AD)  36 B
0x018CE-0x018F5 (mem 0x0E18CE-0x0E18F5)  40 B
0x018F8-0x018FD (mem 0x0E18F8-0x0E18FD)  6 B
0x01900-0x01905 (mem 0x0E1900-0x0E1905)  6 B
0x01958-0x01995 (mem 0x0E1958-0x0E1995)  62 B
0x01998-0x019A3 (mem 0x0E1998-0x0E19A3)  12 B
0x019C0-0x019E1 (mem 0x0E19C0-0x0E19E1)  34 B
0x019E4-0x019FF (mem 0x0E19E4-0x0E19FF)  28 B
0x01A02-0x01A07 (mem 0x0E1A02-0x0E1A07)  6 B
0x01A0E-0x01A17 (mem 0x0E1A0E-0x0E1A17)  10 B
0x01A30-0x01A33 (mem 0x0E1A30-0x0E1A33)  4 B
0x01A36-0x01A39 (mem 0x0E1A36-0x0E1A39)  4 B
0x01A56-0x01A8B (mem 0x0E1A56-0x0E1A8B)  54 B
0x01A8E-0x01AA3 (mem 0x0E1A8E-0x0E1AA3)  22 B
0x01AA6-0x01AA7 (mem 0x0E1AA6-0x0E1AA7)  2 B
0x01AAA-0x01AD9 (mem 0x0E1AAA-0x0E1AD9)  48 B
0x01ADC-0x01B0B (mem 0x0E1ADC-0x0E1B0B)  48 B
0x01B36-0x01B45 (mem 0x0E1B36-0x0E1B45)  16 B
0x01B48-0x01B4D (mem 0x0E1B48-0x0E1B4D)  6 B
0x01B6C-0x01B8F (mem 0x0E1B6C-0x0E1B8F)  36 B
0x01BA4-0x01BB1 (mem 0x0E1BA4-0x0E1BB1)  14 B
0x01BB4-0x01BBB (mem 0x0E1BB4-0x0E1BBB)  8 B
0x01BBE-0x01BC3 (mem 0x0E1BBE-0x0E1BC3)  6 B
0x01C20-0x01C2D (mem 0x0E1C20-0x0E1C2D)  14 B
0x01C30-0x01C37 (mem 0x0E1C30-0x0E1C37)  8 B
0x01C42-0x01C45 (mem 0x0E1C42-0x0E1C45)  4 B
0x01C48-0x01C4B (mem 0x0E1C48-0x0E1C4B)  4 B
0x01C74-0x01C7F (mem 0x0E1C74-0x0E1C7F)  12 B
0x01C82-0x01C85 (mem 0x0E1C82-0x0E1C85)  4 B
0x01C90-0x01C93 (mem 0x0E1C90-0x0E1C93)  4 B
0x01CBC-0x01CF5 (mem 0x0E1CBC-0x0E1CF5)  58 B
0x01CF8-0x01D2D (mem 0x0E1CF8-0x0E1D2D)  54 B
0x01D7E-0x01DD1 (mem 0x0E1D7E-0x0E1DD1)  84 B
0x01DD4-0x01DD9 (mem 0x0E1DD4-0x0E1DD9)  6 B
0x01DDC-0x01DDF (mem 0x0E1DDC-0x0E1DDF)  4 B
0x01E04-0x01E2F (mem 0x0E1E04-0x0E1E2F)  44 B
0x01E32-0x01E35 (mem 0x0E1E32-0x0E1E35)  4 B
0x01E96-0x01ED1 (mem 0x0E1E96-0x0E1ED1)  60 B
0x01ED4-0x01EE5 (mem 0x0E1ED4-0x0E1EE5)  18 B
0x01EE8-0x01EED (mem 0x0E1EE8-0x0E1EED)  6 B
0x01EF0-0x01EF3 (mem 0x0E1EF0-0x0E1EF3)  4 B
0x01EF8-0x01EFB (mem 0x0E1EF8-0x0E1EFB)  4 B
0x01F16-0x01F57 (mem 0x0E1F16-0x0E1F57)  66 B
0x01FCC-0x01FCD (mem 0x0E1FCC-0x0E1FCD)  2 B
0x01FD4-0x02021 (mem 0x0E1FD4-0x0E2021)  78 B
```

### C7 kernel_ambiguous (78 ranges, 1740 bytes)

```
0x00D40-0x00D47 (mem 0x0E0D40-0x0E0D47)  8 B
0x00D50-0x00EB7 (mem 0x0E0D50-0x0E0EB7)  360 B
0x00F34-0x00F35 (mem 0x0E0F34-0x0E0F35)  2 B
0x00F40-0x00F41 (mem 0x0E0F40-0x0E0F41)  2 B
0x0102A-0x0102B (mem 0x0E102A-0x0E102B)  2 B
0x010C2-0x010C3 (mem 0x0E10C2-0x0E10C3)  2 B
0x010FA-0x010FB (mem 0x0E10FA-0x0E10FB)  2 B
0x01166-0x01167 (mem 0x0E1166-0x0E1167)  2 B
0x0118C-0x0118D (mem 0x0E118C-0x0E118D)  2 B
0x011B2-0x011B3 (mem 0x0E11B2-0x0E11B3)  2 B
0x011FE-0x011FF (mem 0x0E11FE-0x0E11FF)  2 B
0x01240-0x01241 (mem 0x0E1240-0x0E1241)  2 B
0x01244-0x01245 (mem 0x0E1244-0x0E1245)  2 B
0x0126A-0x0126B (mem 0x0E126A-0x0E126B)  2 B
0x01290-0x01291 (mem 0x0E1290-0x0E1291)  2 B
0x013C2-0x013C3 (mem 0x0E13C2-0x0E13C3)  2 B
0x014E6-0x014E7 (mem 0x0E14E6-0x0E14E7)  2 B
0x0151A-0x0151B (mem 0x0E151A-0x0E151B)  2 B
0x015FA-0x015FB (mem 0x0E15FA-0x0E15FB)  2 B
0x0161E-0x0169D (mem 0x0E161E-0x0E169D)  128 B
0x016B0-0x016B1 (mem 0x0E16B0-0x0E16B1)  2 B
0x016B6-0x016B7 (mem 0x0E16B6-0x0E16B7)  2 B
0x016BC-0x016EB (mem 0x0E16BC-0x0E16EB)  48 B
0x016F0-0x016F9 (mem 0x0E16F0-0x0E16F9)  10 B
0x016FE-0x0172B (mem 0x0E16FE-0x0E172B)  46 B
0x01734-0x01781 (mem 0x0E1734-0x0E1781)  78 B
0x0178E-0x0178F (mem 0x0E178E-0x0E178F)  2 B
0x017AA-0x017AB (mem 0x0E17AA-0x0E17AB)  2 B
0x017B8-0x017E3 (mem 0x0E17B8-0x0E17E3)  44 B
0x0181A-0x0181B (mem 0x0E181A-0x0E181B)  2 B
0x01826-0x01827 (mem 0x0E1826-0x0E1827)  2 B
0x0182E-0x01877 (mem 0x0E182E-0x0E1877)  74 B
0x01888-0x01889 (mem 0x0E1888-0x0E1889)  2 B
0x018AE-0x018CD (mem 0x0E18AE-0x0E18CD)  32 B
0x018F6-0x018F7 (mem 0x0E18F6-0x0E18F7)  2 B
0x018FE-0x018FF (mem 0x0E18FE-0x0E18FF)  2 B
0x01906-0x01957 (mem 0x0E1906-0x0E1957)  82 B
0x01996-0x01997 (mem 0x0E1996-0x0E1997)  2 B
0x019A4-0x019BF (mem 0x0E19A4-0x0E19BF)  28 B
0x019E2-0x019E3 (mem 0x0E19E2-0x0E19E3)  2 B
0x01A00-0x01A01 (mem 0x0E1A00-0x0E1A01)  2 B
0x01A08-0x01A0D (mem 0x0E1A08-0x0E1A0D)  6 B
0x01A18-0x01A2F (mem 0x0E1A18-0x0E1A2F)  24 B
0x01A34-0x01A35 (mem 0x0E1A34-0x0E1A35)  2 B
0x01A3A-0x01A55 (mem 0x0E1A3A-0x0E1A55)  28 B
0x01A8C-0x01A8D (mem 0x0E1A8C-0x0E1A8D)  2 B
0x01AA4-0x01AA5 (mem 0x0E1AA4-0x0E1AA5)  2 B
0x01AA8-0x01AA9 (mem 0x0E1AA8-0x0E1AA9)  2 B
0x01ADA-0x01ADB (mem 0x0E1ADA-0x0E1ADB)  2 B
0x01B0C-0x01B35 (mem 0x0E1B0C-0x0E1B35)  42 B
0x01B46-0x01B47 (mem 0x0E1B46-0x0E1B47)  2 B
0x01B4E-0x01B6B (mem 0x0E1B4E-0x0E1B6B)  30 B
0x01B90-0x01BA3 (mem 0x0E1B90-0x0E1BA3)  20 B
0x01BB2-0x01BB3 (mem 0x0E1BB2-0x0E1BB3)  2 B
0x01BBC-0x01BBD (mem 0x0E1BBC-0x0E1BBD)  2 B
0x01BC4-0x01C1F (mem 0x0E1BC4-0x0E1C1F)  92 B
0x01C2E-0x01C2F (mem 0x0E1C2E-0x0E1C2F)  2 B
0x01C38-0x01C41 (mem 0x0E1C38-0x0E1C41)  10 B
0x01C46-0x01C47 (mem 0x0E1C46-0x0E1C47)  2 B
0x01C4C-0x01C73 (mem 0x0E1C4C-0x0E1C73)  40 B
0x01C80-0x01C81 (mem 0x0E1C80-0x0E1C81)  2 B
0x01C86-0x01C8F (mem 0x0E1C86-0x0E1C8F)  10 B
0x01C94-0x01CBB (mem 0x0E1C94-0x0E1CBB)  40 B
0x01CF6-0x01CF7 (mem 0x0E1CF6-0x0E1CF7)  2 B
0x01D2E-0x01D7D (mem 0x0E1D2E-0x0E1D7D)  80 B
0x01DD2-0x01DD3 (mem 0x0E1DD2-0x0E1DD3)  2 B
0x01DDA-0x01DDB (mem 0x0E1DDA-0x0E1DDB)  2 B
0x01DE0-0x01E03 (mem 0x0E1DE0-0x0E1E03)  36 B
0x01E30-0x01E31 (mem 0x0E1E30-0x0E1E31)  2 B
0x01E36-0x01E95 (mem 0x0E1E36-0x0E1E95)  96 B
0x01ED2-0x01ED3 (mem 0x0E1ED2-0x0E1ED3)  2 B
0x01EE6-0x01EE7 (mem 0x0E1EE6-0x0E1EE7)  2 B
0x01EEE-0x01EEF (mem 0x0E1EEE-0x0E1EEF)  2 B
0x01EF4-0x01EF7 (mem 0x0E1EF4-0x0E1EF7)  4 B
0x01EFC-0x01F15 (mem 0x0E1EFC-0x0E1F15)  26 B
0x01F58-0x01FCB (mem 0x0E1F58-0x0E1FCB)  116 B
0x01FCE-0x01FD3 (mem 0x0E1FCE-0x0E1FD3)  6 B
0x02022-0x02023 (mem 0x0E2022-0x0E2023)  2 B
```

### C8 ramdata_strings (2 ranges, 96 bytes)

```
0x02024-0x0207F (mem 0x0E2024-0x0E207F)  92 B
0x02254-0x02257 (mem 0x0E2254-0x0E2257)  4 B
```

### C9 ramdata_word_tables (2 ranges, 964 bytes)

```
0x02080-0x02253 (mem 0x0E2080-0x0E2253)  468 B
0x02258-0x02447 (mem 0x0E2258-0x0E2447)  496 B
```

### C13 ramcode_code_candidates (192 ranges, 40264 bytes)

```
0x0254C-0x02AB7 (mem 0x0E254C-0x0E2AB7)  1388 B
0x02AC0-0x0340B (mem 0x0E2AC0-0x0E340B)  2380 B
0x0341E-0x034AD (mem 0x0E341E-0x0E34AD)  144 B
0x034C6-0x034EF (mem 0x0E34C6-0x0E34EF)  42 B
0x03514-0x035D7 (mem 0x0E3514-0x0E35D7)  196 B
0x035FC-0x0374D (mem 0x0E35FC-0x0E374D)  338 B
0x03762-0x039EB (mem 0x0E3762-0x0E39EB)  650 B
0x039FE-0x044B9 (mem 0x0E39FE-0x0E44B9)  2748 B
0x045A4-0x045B5 (mem 0x0E45A4-0x0E45B5)  18 B
0x045D6-0x0462B (mem 0x0E45D6-0x0E462B)  86 B
0x04656-0x0466B (mem 0x0E4656-0x0E466B)  22 B
0x046BA-0x04741 (mem 0x0E46BA-0x0E4741)  136 B
0x0477E-0x05447 (mem 0x0E477E-0x0E5447)  3274 B
0x05458-0x05483 (mem 0x0E5458-0x0E5483)  44 B
0x05498-0x054D9 (mem 0x0E5498-0x0E54D9)  66 B
0x05508-0x05571 (mem 0x0E5508-0x0E5571)  106 B
0x055A8-0x055E7 (mem 0x0E55A8-0x0E55E7)  64 B
0x055FA-0x0561D (mem 0x0E55FA-0x0E561D)  36 B
0x05630-0x05653 (mem 0x0E5630-0x0E5653)  36 B
0x05666-0x0567F (mem 0x0E5666-0x0E567F)  26 B
0x05692-0x06263 (mem 0x0E5692-0x0E6263)  3026 B
0x06290-0x06E21 (mem 0x0E6290-0x0E6E21)  2962 B
0x06E34-0x07B97 (mem 0x0E6E34-0x0E7B97)  3428 B
0x07BD2-0x083C1 (mem 0x0E7BD2-0x0E83C1)  2032 B
0x0842E-0x0844B (mem 0x0E842E-0x0E844B)  30 B
0x08472-0x084C5 (mem 0x0E8472-0x0E84C5)  84 B
0x08526-0x0856F (mem 0x0E8526-0x0E856F)  74 B
0x085D0-0x08649 (mem 0x0E85D0-0x0E8649)  122 B
0x086CE-0x08A85 (mem 0x0E86CE-0x0E8A85)  952 B
0x08AB6-0x08E51 (mem 0x0E8AB6-0x0E8E51)  924 B
0x08E84-0x08EAB (mem 0x0E8E84-0x0E8EAB)  40 B
0x08EE4-0x08F0F (mem 0x0E8EE4-0x0E8F0F)  44 B
0x08F12-0x08F19 (mem 0x0E8F12-0x0E8F19)  8 B
0x08F20-0x08FCF (mem 0x0E8F20-0x0E8FCF)  176 B
0x08FD2-0x09053 (mem 0x0E8FD2-0x0E9053)  130 B
0x09056-0x0906F (mem 0x0E9056-0x0E906F)  26 B
0x09072-0x091C9 (mem 0x0E9072-0x0E91C9)  344 B
0x091CC-0x091D5 (mem 0x0E91CC-0x0E91D5)  10 B
0x091D8-0x091DB (mem 0x0E91D8-0x0E91DB)  4 B
0x091DE-0x09217 (mem 0x0E91DE-0x0E9217)  58 B
0x0921A-0x09225 (mem 0x0E921A-0x0E9225)  12 B
0x09228-0x09281 (mem 0x0E9228-0x0E9281)  90 B
0x09284-0x0930F (mem 0x0E9284-0x0E930F)  140 B
0x09312-0x0935F (mem 0x0E9312-0x0E935F)  78 B
0x09362-0x09365 (mem 0x0E9362-0x0E9365)  4 B
0x09368-0x093B3 (mem 0x0E9368-0x0E93B3)  76 B
0x093B6-0x093D7 (mem 0x0E93B6-0x0E93D7)  34 B
0x093DA-0x09421 (mem 0x0E93DA-0x0E9421)  72 B
0x09424-0x09485 (mem 0x0E9424-0x0E9485)  98 B
0x09488-0x09527 (mem 0x0E9488-0x0E9527)  160 B
0x0952A-0x095CD (mem 0x0E952A-0x0E95CD)  164 B
0x095D0-0x09743 (mem 0x0E95D0-0x0E9743)  372 B
0x09746-0x09775 (mem 0x0E9746-0x0E9775)  48 B
0x09778-0x09799 (mem 0x0E9778-0x0E9799)  34 B
0x0979C-0x097B5 (mem 0x0E979C-0x0E97B5)  26 B
0x097B8-0x097E1 (mem 0x0E97B8-0x0E97E1)  42 B
0x097E4-0x09805 (mem 0x0E97E4-0x0E9805)  34 B
0x09808-0x0986D (mem 0x0E9808-0x0E986D)  102 B
0x09870-0x098B3 (mem 0x0E9870-0x0E98B3)  68 B
0x098B6-0x098C5 (mem 0x0E98B6-0x0E98C5)  16 B
0x098C8-0x098FF (mem 0x0E98C8-0x0E98FF)  56 B
0x09902-0x0993D (mem 0x0E9902-0x0E993D)  60 B
0x09940-0x099BB (mem 0x0E9940-0x0E99BB)  124 B
0x099BE-0x09B45 (mem 0x0E99BE-0x0E9B45)  392 B
0x09B4A-0x09B5F (mem 0x0E9B4A-0x0E9B5F)  22 B
0x09B62-0x09BA9 (mem 0x0E9B62-0x0E9BA9)  72 B
0x09BAC-0x09C51 (mem 0x0E9BAC-0x0E9C51)  166 B
0x09C54-0x09CA9 (mem 0x0E9C54-0x0E9CA9)  86 B
0x09CAC-0x09D1D (mem 0x0E9CAC-0x0E9D1D)  114 B
0x09D26-0x09DC7 (mem 0x0E9D26-0x0E9DC7)  162 B
0x09DF8-0x09E1F (mem 0x0E9DF8-0x0E9E1F)  40 B
0x09E22-0x09E23 (mem 0x0E9E22-0x0E9E23)  2 B
0x09E26-0x09E2B (mem 0x0E9E26-0x0E9E2B)  6 B
0x09E2E-0x09E33 (mem 0x0E9E2E-0x0E9E33)  6 B
0x09E36-0x09E43 (mem 0x0E9E36-0x0E9E43)  14 B
0x09E46-0x09E61 (mem 0x0E9E46-0x0E9E61)  28 B
0x09E64-0x09E7D (mem 0x0E9E64-0x0E9E7D)  26 B
0x09E80-0x09E9D (mem 0x0E9E80-0x0E9E9D)  30 B
0x09EFA-0x09F03 (mem 0x0E9EFA-0x0E9F03)  10 B
0x09F8A-0x09FDD (mem 0x0E9F8A-0x0E9FDD)  84 B
0x0A0BA-0x0A0E3 (mem 0x0EA0BA-0x0EA0E3)  42 B
0x0A14C-0x0A175 (mem 0x0EA14C-0x0EA175)  42 B
0x0A212-0x0A275 (mem 0x0EA212-0x0EA275)  100 B
0x0A278-0x0A2D5 (mem 0x0EA278-0x0EA2D5)  94 B
0x0A2D8-0x0A2EF (mem 0x0EA2D8-0x0EA2EF)  24 B
0x0A2FA-0x0A307 (mem 0x0EA2FA-0x0EA307)  14 B
0x0A30A-0x0A35D (mem 0x0EA30A-0x0EA35D)  84 B
0x0A360-0x0A447 (mem 0x0EA360-0x0EA447)  232 B
0x0A472-0x0A58B (mem 0x0EA472-0x0EA58B)  282 B
0x0A58E-0x0A61D (mem 0x0EA58E-0x0EA61D)  144 B
0x0A620-0x0A81F (mem 0x0EA620-0x0EA81F)  512 B
0x0A842-0x0A8AD (mem 0x0EA842-0x0EA8AD)  108 B
0x0A8B0-0x0A8DD (mem 0x0EA8B0-0x0EA8DD)  46 B
0x0A8E0-0x0A927 (mem 0x0EA8E0-0x0EA927)  72 B
0x0A92A-0x0A94D (mem 0x0EA92A-0x0EA94D)  36 B
0x0A950-0x0A977 (mem 0x0EA950-0x0EA977)  40 B
0x0A97A-0x0A99F (mem 0x0EA97A-0x0EA99F)  38 B
0x0A9A2-0x0A9B1 (mem 0x0EA9A2-0x0EA9B1)  16 B
0x0A9B4-0x0A9E1 (mem 0x0EA9B4-0x0EA9E1)  46 B
0x0A9E4-0x0AB57 (mem 0x0EA9E4-0x0EAB57)  372 B
0x0AB5A-0x0AB61 (mem 0x0EAB5A-0x0EAB61)  8 B
0x0AB64-0x0AB99 (mem 0x0EAB64-0x0EAB99)  54 B
0x0AB9C-0x0ACB3 (mem 0x0EAB9C-0x0EACB3)  280 B
0x0ACB6-0x0AD37 (mem 0x0EACB6-0x0EAD37)  130 B
0x0AD3A-0x0AD53 (mem 0x0EAD3A-0x0EAD53)  26 B
0x0AD56-0x0AD5F (mem 0x0EAD56-0x0EAD5F)  10 B
0x0AD62-0x0AEE7 (mem 0x0EAD62-0x0EAEE7)  390 B
0x0AEEA-0x0B11D (mem 0x0EAEEA-0x0EB11D)  564 B
0x0B120-0x0B13F (mem 0x0EB120-0x0EB13F)  32 B
0x0B142-0x0B16D (mem 0x0EB142-0x0EB16D)  44 B
0x0B170-0x0B18F (mem 0x0EB170-0x0EB18F)  32 B
0x0B192-0x0B19D (mem 0x0EB192-0x0EB19D)  12 B
0x0B1A0-0x0B271 (mem 0x0EB1A0-0x0EB271)  210 B
0x0B274-0x0B28B (mem 0x0EB274-0x0EB28B)  24 B
0x0B28E-0x0B2C7 (mem 0x0EB28E-0x0EB2C7)  58 B
0x0B2CA-0x0B3ED (mem 0x0EB2CA-0x0EB3ED)  292 B
0x0B3F0-0x0B41B (mem 0x0EB3F0-0x0EB41B)  44 B
0x0B41E-0x0B455 (mem 0x0EB41E-0x0EB455)  56 B
0x0B47A-0x0B499 (mem 0x0EB47A-0x0EB499)  32 B
0x0B49C-0x0B4EB (mem 0x0EB49C-0x0EB4EB)  80 B
0x0B4EE-0x0B4EF (mem 0x0EB4EE-0x0EB4EF)  2 B
0x0B4F2-0x0B4FF (mem 0x0EB4F2-0x0EB4FF)  14 B
0x0B502-0x0B53F (mem 0x0EB502-0x0EB53F)  62 B
0x0B542-0x0B579 (mem 0x0EB542-0x0EB579)  56 B
0x0B57C-0x0B5B5 (mem 0x0EB57C-0x0EB5B5)  58 B
0x0B5B8-0x0B5D5 (mem 0x0EB5B8-0x0EB5D5)  30 B
0x0B5D8-0x0B5ED (mem 0x0EB5D8-0x0EB5ED)  22 B
0x0B5F0-0x0B60D (mem 0x0EB5F0-0x0EB60D)  30 B
0x0B610-0x0B63D (mem 0x0EB610-0x0EB63D)  46 B
0x0B640-0x0B64B (mem 0x0EB640-0x0EB64B)  12 B
0x0B64E-0x0B733 (mem 0x0EB64E-0x0EB733)  230 B
0x0B736-0x0B789 (mem 0x0EB736-0x0EB789)  84 B
0x0B78C-0x0B8B7 (mem 0x0EB78C-0x0EB8B7)  300 B
0x0B8BA-0x0B90D (mem 0x0EB8BA-0x0EB90D)  84 B
0x0B910-0x0B9C5 (mem 0x0EB910-0x0EB9C5)  182 B
0x0B9C8-0x0B9D5 (mem 0x0EB9C8-0x0EB9D5)  14 B
0x0B9D8-0x0BAD7 (mem 0x0EB9D8-0x0EBAD7)  256 B
0x0BADA-0x0BB11 (mem 0x0EBADA-0x0EBB11)  56 B
0x0BB14-0x0BB75 (mem 0x0EBB14-0x0EBB75)  98 B
0x0BB78-0x0BC19 (mem 0x0EBB78-0x0EBC19)  162 B
0x0BC1C-0x0BC45 (mem 0x0EBC1C-0x0EBC45)  42 B
0x0BC48-0x0BD0D (mem 0x0EBC48-0x0EBD0D)  198 B
0x0BD10-0x0BDB7 (mem 0x0EBD10-0x0EBDB7)  168 B
0x0BDBA-0x0C161 (mem 0x0EBDBA-0x0EC161)  936 B
0x0C164-0x0C2B3 (mem 0x0EC164-0x0EC2B3)  336 B
0x0C2B6-0x0C379 (mem 0x0EC2B6-0x0EC379)  196 B
0x0C37C-0x0C3F1 (mem 0x0EC37C-0x0EC3F1)  118 B
0x0C40A-0x0C40F (mem 0x0EC40A-0x0EC40F)  6 B
0x0C412-0x0C50F (mem 0x0EC412-0x0EC50F)  254 B
0x0C526-0x0C55D (mem 0x0EC526-0x0EC55D)  56 B
0x0C560-0x0C591 (mem 0x0EC560-0x0EC591)  50 B
0x0C594-0x0C5A5 (mem 0x0EC594-0x0EC5A5)  18 B
0x0C5A8-0x0C641 (mem 0x0EC5A8-0x0EC641)  154 B
0x0C644-0x0C65F (mem 0x0EC644-0x0EC65F)  28 B
0x0C662-0x0C69B (mem 0x0EC662-0x0EC69B)  58 B
0x0C69E-0x0C69F (mem 0x0EC69E-0x0EC69F)  2 B
0x0C6A2-0x0C6A3 (mem 0x0EC6A2-0x0EC6A3)  2 B
0x0C6A6-0x0C6EB (mem 0x0EC6A6-0x0EC6EB)  70 B
0x0C6EE-0x0C777 (mem 0x0EC6EE-0x0EC777)  138 B
0x0C784-0x0C79B (mem 0x0EC784-0x0EC79B)  24 B
0x0C79E-0x0C7B9 (mem 0x0EC79E-0x0EC7B9)  28 B
0x0C7BE-0x0C7C1 (mem 0x0EC7BE-0x0EC7C1)  4 B
0x0C7C4-0x0C7DF (mem 0x0EC7C4-0x0EC7DF)  28 B
0x0C7E2-0x0C7F5 (mem 0x0EC7E2-0x0EC7F5)  20 B
0x0C7F8-0x0C817 (mem 0x0EC7F8-0x0EC817)  32 B
0x0C81A-0x0C889 (mem 0x0EC81A-0x0EC889)  112 B
0x0C88C-0x0C88D (mem 0x0EC88C-0x0EC88D)  2 B
0x0C890-0x0C89F (mem 0x0EC890-0x0EC89F)  16 B
0x0C8A2-0x0C8A3 (mem 0x0EC8A2-0x0EC8A3)  2 B
0x0C8A6-0x0C8F9 (mem 0x0EC8A6-0x0EC8F9)  84 B
0x0C8FC-0x0C8FD (mem 0x0EC8FC-0x0EC8FD)  2 B
0x0C900-0x0C907 (mem 0x0EC900-0x0EC907)  8 B
0x0C90A-0x0C91F (mem 0x0EC90A-0x0EC91F)  22 B
0x0C922-0x0C927 (mem 0x0EC922-0x0EC927)  6 B
0x0C92A-0x0C92F (mem 0x0EC92A-0x0EC92F)  6 B
0x0C932-0x0C937 (mem 0x0EC932-0x0EC937)  6 B
0x0C93A-0x0C95B (mem 0x0EC93A-0x0EC95B)  34 B
0x0C95E-0x0C971 (mem 0x0EC95E-0x0EC971)  20 B
0x0C974-0x0C98B (mem 0x0EC974-0x0EC98B)  24 B
0x0C98E-0x0C9AF (mem 0x0EC98E-0x0EC9AF)  34 B
0x0C9B2-0x0CA65 (mem 0x0EC9B2-0x0ECA65)  180 B
0x0CA68-0x0CAC9 (mem 0x0ECA68-0x0ECAC9)  98 B
0x0CB1C-0x0CBA9 (mem 0x0ECB1C-0x0ECBA9)  142 B
0x0CC06-0x0CC3D (mem 0x0ECC06-0x0ECC3D)  56 B
0x0CC64-0x0CCB3 (mem 0x0ECC64-0x0ECCB3)  80 B
0x0CCB6-0x0CD01 (mem 0x0ECCB6-0x0ECD01)  76 B
0x0CD04-0x0CD4F (mem 0x0ECD04-0x0ECD4F)  76 B
0x0CD52-0x0CD97 (mem 0x0ECD52-0x0ECD97)  70 B
0x0CD9A-0x0CDDF (mem 0x0ECD9A-0x0ECDDF)  70 B
0x0CDE2-0x0CE11 (mem 0x0ECDE2-0x0ECE11)  48 B
0x0CE14-0x0CE2F (mem 0x0ECE14-0x0ECE2F)  28 B
0x0CE32-0x0CE51 (mem 0x0ECE32-0x0ECE51)  32 B
```

### C15 ramcode_ambiguous (191 ranges, 3006 bytes)

```
0x02AB8-0x02ABF (mem 0x0E2AB8-0x0E2ABF)  8 B
0x0340C-0x0341D (mem 0x0E340C-0x0E341D)  18 B
0x034AE-0x034C5 (mem 0x0E34AE-0x0E34C5)  24 B
0x034F0-0x03513 (mem 0x0E34F0-0x0E3513)  36 B
0x035D8-0x035FB (mem 0x0E35D8-0x0E35FB)  36 B
0x0374E-0x03761 (mem 0x0E374E-0x0E3761)  20 B
0x039EC-0x039FD (mem 0x0E39EC-0x0E39FD)  18 B
0x044BA-0x045A3 (mem 0x0E44BA-0x0E45A3)  234 B
0x045B6-0x045D5 (mem 0x0E45B6-0x0E45D5)  32 B
0x0462C-0x04655 (mem 0x0E462C-0x0E4655)  42 B
0x0466C-0x046B9 (mem 0x0E466C-0x0E46B9)  78 B
0x04742-0x0477D (mem 0x0E4742-0x0E477D)  60 B
0x05448-0x05457 (mem 0x0E5448-0x0E5457)  16 B
0x05484-0x05497 (mem 0x0E5484-0x0E5497)  20 B
0x054DA-0x05507 (mem 0x0E54DA-0x0E5507)  46 B
0x05572-0x055A7 (mem 0x0E5572-0x0E55A7)  54 B
0x055E8-0x055F9 (mem 0x0E55E8-0x0E55F9)  18 B
0x0561E-0x0562F (mem 0x0E561E-0x0E562F)  18 B
0x05654-0x05665 (mem 0x0E5654-0x0E5665)  18 B
0x05680-0x05691 (mem 0x0E5680-0x0E5691)  18 B
0x06264-0x0628F (mem 0x0E6264-0x0E628F)  44 B
0x06E22-0x06E33 (mem 0x0E6E22-0x0E6E33)  18 B
0x07B98-0x07BD1 (mem 0x0E7B98-0x0E7BD1)  58 B
0x083C2-0x0842D (mem 0x0E83C2-0x0E842D)  108 B
0x0844C-0x08471 (mem 0x0E844C-0x0E8471)  38 B
0x084C6-0x08525 (mem 0x0E84C6-0x0E8525)  96 B
0x08570-0x085CF (mem 0x0E8570-0x0E85CF)  96 B
0x0864A-0x086CD (mem 0x0E864A-0x0E86CD)  132 B
0x08A86-0x08AB5 (mem 0x0E8A86-0x0E8AB5)  48 B
0x08E52-0x08E83 (mem 0x0E8E52-0x0E8E83)  50 B
0x08EAC-0x08EE3 (mem 0x0E8EAC-0x0E8EE3)  56 B
0x08F10-0x08F11 (mem 0x0E8F10-0x0E8F11)  2 B
0x08F1A-0x08F1F (mem 0x0E8F1A-0x0E8F1F)  6 B
0x08FD0-0x08FD1 (mem 0x0E8FD0-0x0E8FD1)  2 B
0x09054-0x09055 (mem 0x0E9054-0x0E9055)  2 B
0x09070-0x09071 (mem 0x0E9070-0x0E9071)  2 B
0x091CA-0x091CB (mem 0x0E91CA-0x0E91CB)  2 B
0x091D6-0x091D7 (mem 0x0E91D6-0x0E91D7)  2 B
0x091DC-0x091DD (mem 0x0E91DC-0x0E91DD)  2 B
0x09218-0x09219 (mem 0x0E9218-0x0E9219)  2 B
0x09226-0x09227 (mem 0x0E9226-0x0E9227)  2 B
0x09282-0x09283 (mem 0x0E9282-0x0E9283)  2 B
0x09310-0x09311 (mem 0x0E9310-0x0E9311)  2 B
0x09360-0x09361 (mem 0x0E9360-0x0E9361)  2 B
0x09366-0x09367 (mem 0x0E9366-0x0E9367)  2 B
0x093B4-0x093B5 (mem 0x0E93B4-0x0E93B5)  2 B
0x093D8-0x093D9 (mem 0x0E93D8-0x0E93D9)  2 B
0x09422-0x09423 (mem 0x0E9422-0x0E9423)  2 B
0x09486-0x09487 (mem 0x0E9486-0x0E9487)  2 B
0x09528-0x09529 (mem 0x0E9528-0x0E9529)  2 B
0x095CE-0x095CF (mem 0x0E95CE-0x0E95CF)  2 B
0x09744-0x09745 (mem 0x0E9744-0x0E9745)  2 B
0x09776-0x09777 (mem 0x0E9776-0x0E9777)  2 B
0x0979A-0x0979B (mem 0x0E979A-0x0E979B)  2 B
0x097B6-0x097B7 (mem 0x0E97B6-0x0E97B7)  2 B
0x097E2-0x097E3 (mem 0x0E97E2-0x0E97E3)  2 B
0x09806-0x09807 (mem 0x0E9806-0x0E9807)  2 B
0x0986E-0x0986F (mem 0x0E986E-0x0E986F)  2 B
0x098B4-0x098B5 (mem 0x0E98B4-0x0E98B5)  2 B
0x098C6-0x098C7 (mem 0x0E98C6-0x0E98C7)  2 B
0x09900-0x09901 (mem 0x0E9900-0x0E9901)  2 B
0x0993E-0x0993F (mem 0x0E993E-0x0E993F)  2 B
0x099BC-0x099BD (mem 0x0E99BC-0x0E99BD)  2 B
0x09B46-0x09B49 (mem 0x0E9B46-0x0E9B49)  4 B
0x09B60-0x09B61 (mem 0x0E9B60-0x0E9B61)  2 B
0x09BAA-0x09BAB (mem 0x0E9BAA-0x0E9BAB)  2 B
0x09C52-0x09C53 (mem 0x0E9C52-0x0E9C53)  2 B
0x09CAA-0x09CAB (mem 0x0E9CAA-0x0E9CAB)  2 B
0x09D1E-0x09D25 (mem 0x0E9D1E-0x0E9D25)  8 B
0x09DC8-0x09DF7 (mem 0x0E9DC8-0x0E9DF7)  48 B
0x09E20-0x09E21 (mem 0x0E9E20-0x0E9E21)  2 B
0x09E24-0x09E25 (mem 0x0E9E24-0x0E9E25)  2 B
0x09E2C-0x09E2D (mem 0x0E9E2C-0x0E9E2D)  2 B
0x09E34-0x09E35 (mem 0x0E9E34-0x0E9E35)  2 B
0x09E44-0x09E45 (mem 0x0E9E44-0x0E9E45)  2 B
0x09E62-0x09E63 (mem 0x0E9E62-0x0E9E63)  2 B
0x09E7E-0x09E7F (mem 0x0E9E7E-0x0E9E7F)  2 B
0x09E9E-0x09EF9 (mem 0x0E9E9E-0x0E9EF9)  92 B
0x09F04-0x09F89 (mem 0x0E9F04-0x0E9F89)  134 B
0x09FDE-0x0A0B9 (mem 0x0E9FDE-0x0EA0B9)  220 B
0x0A0E4-0x0A14B (mem 0x0EA0E4-0x0EA14B)  104 B
0x0A176-0x0A211 (mem 0x0EA176-0x0EA211)  156 B
0x0A276-0x0A277 (mem 0x0EA276-0x0EA277)  2 B
0x0A2D6-0x0A2D7 (mem 0x0EA2D6-0x0EA2D7)  2 B
0x0A2F0-0x0A2F9 (mem 0x0EA2F0-0x0EA2F9)  10 B
0x0A308-0x0A309 (mem 0x0EA308-0x0EA309)  2 B
0x0A35E-0x0A35F (mem 0x0EA35E-0x0EA35F)  2 B
0x0A448-0x0A471 (mem 0x0EA448-0x0EA471)  42 B
0x0A58C-0x0A58D (mem 0x0EA58C-0x0EA58D)  2 B
0x0A61E-0x0A61F (mem 0x0EA61E-0x0EA61F)  2 B
0x0A820-0x0A841 (mem 0x0EA820-0x0EA841)  34 B
0x0A8AE-0x0A8AF (mem 0x0EA8AE-0x0EA8AF)  2 B
0x0A8DE-0x0A8DF (mem 0x0EA8DE-0x0EA8DF)  2 B
0x0A928-0x0A929 (mem 0x0EA928-0x0EA929)  2 B
0x0A94E-0x0A94F (mem 0x0EA94E-0x0EA94F)  2 B
0x0A978-0x0A979 (mem 0x0EA978-0x0EA979)  2 B
0x0A9A0-0x0A9A1 (mem 0x0EA9A0-0x0EA9A1)  2 B
0x0A9B2-0x0A9B3 (mem 0x0EA9B2-0x0EA9B3)  2 B
0x0A9E2-0x0A9E3 (mem 0x0EA9E2-0x0EA9E3)  2 B
0x0AB58-0x0AB59 (mem 0x0EAB58-0x0EAB59)  2 B
0x0AB62-0x0AB63 (mem 0x0EAB62-0x0EAB63)  2 B
0x0AB9A-0x0AB9B (mem 0x0EAB9A-0x0EAB9B)  2 B
0x0ACB4-0x0ACB5 (mem 0x0EACB4-0x0EACB5)  2 B
0x0AD38-0x0AD39 (mem 0x0EAD38-0x0EAD39)  2 B
0x0AD54-0x0AD55 (mem 0x0EAD54-0x0EAD55)  2 B
0x0AD60-0x0AD61 (mem 0x0EAD60-0x0EAD61)  2 B
0x0AEE8-0x0AEE9 (mem 0x0EAEE8-0x0EAEE9)  2 B
0x0B11E-0x0B11F (mem 0x0EB11E-0x0EB11F)  2 B
0x0B140-0x0B141 (mem 0x0EB140-0x0EB141)  2 B
0x0B16E-0x0B16F (mem 0x0EB16E-0x0EB16F)  2 B
0x0B190-0x0B191 (mem 0x0EB190-0x0EB191)  2 B
0x0B19E-0x0B19F (mem 0x0EB19E-0x0EB19F)  2 B
0x0B272-0x0B273 (mem 0x0EB272-0x0EB273)  2 B
0x0B28C-0x0B28D (mem 0x0EB28C-0x0EB28D)  2 B
0x0B2C8-0x0B2C9 (mem 0x0EB2C8-0x0EB2C9)  2 B
0x0B3EE-0x0B3EF (mem 0x0EB3EE-0x0EB3EF)  2 B
0x0B41C-0x0B41D (mem 0x0EB41C-0x0EB41D)  2 B
0x0B456-0x0B479 (mem 0x0EB456-0x0EB479)  36 B
0x0B49A-0x0B49B (mem 0x0EB49A-0x0EB49B)  2 B
0x0B4EC-0x0B4ED (mem 0x0EB4EC-0x0EB4ED)  2 B
0x0B4F0-0x0B4F1 (mem 0x0EB4F0-0x0EB4F1)  2 B
0x0B500-0x0B501 (mem 0x0EB500-0x0EB501)  2 B
0x0B540-0x0B541 (mem 0x0EB540-0x0EB541)  2 B
0x0B57A-0x0B57B (mem 0x0EB57A-0x0EB57B)  2 B
0x0B5B6-0x0B5B7 (mem 0x0EB5B6-0x0EB5B7)  2 B
0x0B5D6-0x0B5D7 (mem 0x0EB5D6-0x0EB5D7)  2 B
0x0B5EE-0x0B5EF (mem 0x0EB5EE-0x0EB5EF)  2 B
0x0B60E-0x0B60F (mem 0x0EB60E-0x0EB60F)  2 B
0x0B63E-0x0B63F (mem 0x0EB63E-0x0EB63F)  2 B
0x0B64C-0x0B64D (mem 0x0EB64C-0x0EB64D)  2 B
0x0B734-0x0B735 (mem 0x0EB734-0x0EB735)  2 B
0x0B78A-0x0B78B (mem 0x0EB78A-0x0EB78B)  2 B
0x0B8B8-0x0B8B9 (mem 0x0EB8B8-0x0EB8B9)  2 B
0x0B90E-0x0B90F (mem 0x0EB90E-0x0EB90F)  2 B
0x0B9C6-0x0B9C7 (mem 0x0EB9C6-0x0EB9C7)  2 B
0x0B9D6-0x0B9D7 (mem 0x0EB9D6-0x0EB9D7)  2 B
0x0BAD8-0x0BAD9 (mem 0x0EBAD8-0x0EBAD9)  2 B
0x0BB12-0x0BB13 (mem 0x0EBB12-0x0EBB13)  2 B
0x0BB76-0x0BB77 (mem 0x0EBB76-0x0EBB77)  2 B
0x0BC1A-0x0BC1B (mem 0x0EBC1A-0x0EBC1B)  2 B
0x0BC46-0x0BC47 (mem 0x0EBC46-0x0EBC47)  2 B
0x0BD0E-0x0BD0F (mem 0x0EBD0E-0x0EBD0F)  2 B
0x0BDB8-0x0BDB9 (mem 0x0EBDB8-0x0EBDB9)  2 B
0x0C162-0x0C163 (mem 0x0EC162-0x0EC163)  2 B
0x0C2B4-0x0C2B5 (mem 0x0EC2B4-0x0EC2B5)  2 B
0x0C37A-0x0C37B (mem 0x0EC37A-0x0EC37B)  2 B
0x0C3F2-0x0C409 (mem 0x0EC3F2-0x0EC409)  24 B
0x0C410-0x0C411 (mem 0x0EC410-0x0EC411)  2 B
0x0C510-0x0C525 (mem 0x0EC510-0x0EC525)  22 B
0x0C55E-0x0C55F (mem 0x0EC55E-0x0EC55F)  2 B
0x0C592-0x0C593 (mem 0x0EC592-0x0EC593)  2 B
0x0C5A6-0x0C5A7 (mem 0x0EC5A6-0x0EC5A7)  2 B
0x0C642-0x0C643 (mem 0x0EC642-0x0EC643)  2 B
0x0C660-0x0C661 (mem 0x0EC660-0x0EC661)  2 B
0x0C69C-0x0C69D (mem 0x0EC69C-0x0EC69D)  2 B
0x0C6A0-0x0C6A1 (mem 0x0EC6A0-0x0EC6A1)  2 B
0x0C6A4-0x0C6A5 (mem 0x0EC6A4-0x0EC6A5)  2 B
0x0C6EC-0x0C6ED (mem 0x0EC6EC-0x0EC6ED)  2 B
0x0C778-0x0C783 (mem 0x0EC778-0x0EC783)  12 B
0x0C79C-0x0C79D (mem 0x0EC79C-0x0EC79D)  2 B
0x0C7BA-0x0C7BD (mem 0x0EC7BA-0x0EC7BD)  4 B
0x0C7C2-0x0C7C3 (mem 0x0EC7C2-0x0EC7C3)  2 B
0x0C7E0-0x0C7E1 (mem 0x0EC7E0-0x0EC7E1)  2 B
0x0C7F6-0x0C7F7 (mem 0x0EC7F6-0x0EC7F7)  2 B
0x0C818-0x0C819 (mem 0x0EC818-0x0EC819)  2 B
0x0C88A-0x0C88B (mem 0x0EC88A-0x0EC88B)  2 B
0x0C88E-0x0C88F (mem 0x0EC88E-0x0EC88F)  2 B
0x0C8A0-0x0C8A1 (mem 0x0EC8A0-0x0EC8A1)  2 B
0x0C8A4-0x0C8A5 (mem 0x0EC8A4-0x0EC8A5)  2 B
0x0C8FA-0x0C8FB (mem 0x0EC8FA-0x0EC8FB)  2 B
0x0C8FE-0x0C8FF (mem 0x0EC8FE-0x0EC8FF)  2 B
0x0C908-0x0C909 (mem 0x0EC908-0x0EC909)  2 B
0x0C920-0x0C921 (mem 0x0EC920-0x0EC921)  2 B
0x0C928-0x0C929 (mem 0x0EC928-0x0EC929)  2 B
0x0C930-0x0C931 (mem 0x0EC930-0x0EC931)  2 B
0x0C938-0x0C939 (mem 0x0EC938-0x0EC939)  2 B
0x0C95C-0x0C95D (mem 0x0EC95C-0x0EC95D)  2 B
0x0C972-0x0C973 (mem 0x0EC972-0x0EC973)  2 B
0x0C98C-0x0C98D (mem 0x0EC98C-0x0EC98D)  2 B
0x0C9B0-0x0C9B1 (mem 0x0EC9B0-0x0EC9B1)  2 B
0x0CA66-0x0CA67 (mem 0x0ECA66-0x0ECA67)  2 B
0x0CACA-0x0CB1B (mem 0x0ECACA-0x0ECB1B)  82 B
0x0CBAA-0x0CC05 (mem 0x0ECBAA-0x0ECC05)  92 B
0x0CC3E-0x0CC63 (mem 0x0ECC3E-0x0ECC63)  38 B
0x0CCB4-0x0CCB5 (mem 0x0ECCB4-0x0ECCB5)  2 B
0x0CD02-0x0CD03 (mem 0x0ECD02-0x0ECD03)  2 B
0x0CD50-0x0CD51 (mem 0x0ECD50-0x0ECD51)  2 B
0x0CD98-0x0CD99 (mem 0x0ECD98-0x0ECD99)  2 B
0x0CDE0-0x0CDE1 (mem 0x0ECDE0-0x0ECDE1)  2 B
0x0CE12-0x0CE13 (mem 0x0ECE12-0x0ECE13)  2 B
0x0CE30-0x0CE31 (mem 0x0ECE30-0x0ECE31)  2 B
```

---

## (e) Explicit unknowns and what would settle them

| unknown | what would settle it |
|---|---|
| 4,751 bytes classified ambiguous/unknown (C7 1,740 + C12 3 + C14 2 + C15 3,006): code, data, or padding? | `[emulator]` full REALOS kernel run of the copied RAM image with PC-coverage trace and computed `CALL @Rn`/`JMP @Rn` + `INT #0x40` dispatch resolution; `[code]` external control-flow recovery (Ghidra/IDA) at run addresses; fix/avoid `Dfr -wstructure` NPE. |
| Exact function extents in kernel code (0x800800E0-0x800813CF) and ramcode (0x800813D0-0x8008BCD7) | `[code]` symbol table / Softune REALOS map file; `[emulator]` call/return trace with `RP` and `RET` markers; `-wstructure` currently NPEs. |
| Semantics of ktab words, z38 pointer table, ramdata numeric and byte tables | `[code]` REALOS/Softune configuration-structure documentation; `[emulator]` trace of the listed readers (0x80080470, 0x80080D90, 0x80081E80, 0x80081F0A, 0x800818E6, ...). |
| Whether the kernel banner string (run 0x8008033A) is read at run time | `[emulator]` data watchpoint on 0x8008033A-0x800803A5 during a full kernel/task run; `[code]` computed-reference reconstruction (no static literal found). |
| Whether 0x80200558+ RAM and the 0x80202508/0x80202908/0x80202D08 task stacks are initialised by the kernel | `[emulator]` kernel run with memory watchpoints; the plain-RAM `CopyBlockProof` does not run the kernel. |
| Whether 0x000E0BFC resident-flash function and the RAM task entries actually execute on the camera | `[camera]` observation/trace of a real recovery boot; `[emulator]` kernel run with stubbed REALOS services. NOT answered here; no camera test performed. |
| Whether the 3x 0xFF at 0x02549-0x0254B and 0xFFFF at 0x0CE52-0x0CE53 are padding or intentional data | `[emulator]` trace of reads/writes to run 0x8008C1FD-0x8008C1FF and 0x8008BCD6 during a kernel run; `[code]` compare with another camera's resident image. |
| Whether the FR CPU fetches its reset word from 0xFFFFC | `[code]` hardware/boot-ROM documentation; `[camera]` measurement. `docs/RESIDENT-CODE.md` §1 calls this architecture knowledge `[doc claim]`. |
| Which 0xFF bytes outside blank runs are erased flash vs opcode immediates | `[code]` already resolved for the listed examples by disassembly; any residual case: byte-level diff against a second camera read. |

### Tagged summary (<=300 words)

`[code]` `resident.bin` is 131,072 bytes; `file_offset = addr - 0xE0000`. `resident.asm` is a gapless 60,684-instruction linear `CODE:16` sweep, so linear disassembly cannot separate code from data. `docs/RESIDENT-CODE.md` copy-block table `[doc claim]` was verified: all 87 instructions in 0xE0AEA-0xE0BEA are `[code]`, seven real copies plus one omitted zero-length no-op fill; exact sources, destinations and lengths confirmed `[emulator]` by `CopyBlockProof` (45,471 ticks, all ranges equal, sentinel unchanged). A disjoint 19-class byte partition sums to exactly 131,072: 3,068 B reset/copy code, 32 B resident flash function, 56 B + 224 B + 1,024 B of decoded word tables/vectors, 1,320 B ramdata, 4,848 B kernel copy, 43,272 B ramcode copy, 77,196 B erased 0xFF, 32 B version block; 4,751 B remain `[unknown]`. Kernel and ramcode copies were split into statically CFG-reachable code candidates, a proven embedded banner string, and ambiguous bytes. `[code]` Dfr disassemblies at every run address are in the temp folder; `ramcode.asm` is byte-identical to the `resident.bin` slice 0x254C disassembled at 0x800813D0 (17,733 identical lines). 2,122 kernel instructions (29 proven function starts) and 17,733 ramcode instructions (241 direct `CALL` starts, 307 `RET` markers, 89 `INT #0x40`) were mapped. Strings: REALOS banner, `Ver.0.03  Q0830 2011/09/12`, `R830????.BIN`, `L830????.BIN`, `A:\`, `A:`, `ATAM`, `VOL`; magic values and all word-table references inventoried. `[emulator]` results only prove copy-loop behaviour. `[unknown]`: ambiguous bytes, exact function extents, table semantics, and any camera-level execution path; settling traces listed above. No `[camera]` claim, no USB/SD/build/flash/commit, no existing file modified.


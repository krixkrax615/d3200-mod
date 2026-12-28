# Agent A — main-disassembly study: what is input port 0x50000119 bit 2 connected to?

Scope: **main full disassembly only** (`%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`, line format `0006E468  bytes  mnemonic`), cross-checked against the decoded stock image `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin` (`mem = image_offset + 0x40000`). No USB, SD card, build, flash, commit or push. No existing repo file was modified.

Tags used throughout: **[code]** = disassembly / decoded image / repo-tool scan, **[emulator]** = emulator source or harness run, **[camera]** = camera fact quoted from docs, **[doc claim]** = quoted project note, not code proof. **No guessed causes or predictions are given as answers.**

## 0. Method, and how exhaustive the list is [code]

- The file has 1,133,808 lines; 1,083,826 parse as instruction lines with 128 distinct mnemonics. Note: a naive parser mis-parses lines whose mnemonic is made of hex letters (`ADD`, `ADDC`, `D5CA` inside `LDI:32` bytes); the scan used a whitelist of all 128 mnemonics plus `LDI:32`/`ADDC`, giving 0 unparsed non-comment lines.
- Four independent searches were combined: (1) disassembler-resolved `; 0x50000xxx` comments; (2) literal `LDI:32 #0x50000xxx,Rn` constants; (3) whole-file constant propagation over `LDI:8/20/32`, `MOV Rm,Rn`, `ADD/ADD2/SUB #i,Rn`, `ADD Rm,Rn`, resolving `@Rn`, `@(Rn,imm)` and `@(Rn,Rm)` effective addresses; (4) a local backwards propagation to the nearest `RET`/`JMP`/`INT` boundary (R0–R3 invalidated at `CALL`).
- Union of the over-approximating passes produced 42 candidate accesses whose byte span hits one of the requested bytes; the local pass produced 30. Every candidate was then checked against its surrounding code by hand. **29 are proven accesses** (table in §1); **13 are rejected** as artefacts of path-insensitive `ADD` accumulation (listed in §2). Unprovable accesses that cannot be settled statically are explicitly listed, not omitted.
- [code] Representative byte checks against the decoded image (`mem-0x40000`): `0x18FD16`=`8820`, `0x24D77A`=`9120`, `0x4086A`=`1601`, `0x22CC92`=`02A9`, `0x12F804`=`80E0`, `0x12F8A2`=`901B`, `0x456980`=`81D0`, `0x19F1BC`=`8070` — all match the disassembly bytes.

### Base-constant / literal search results [code]

| search | lines mentioning it / `LDI:32` sites |
|---|---|
| `0x50000119` | 28 lines (14 `LDI:32`, 14 resolved-comment accesses) |
| `0x50000118` | 2 lines (1 `LDI:32`, 1 `STB`) |
| `0x5000011A` | 2 lines (1 `LDI:32`, 1 `STB`); **`0x5000011B`: 0 lines** |
| `0x50000218` | 2 lines; `0x50000219` | 2 lines (the `0x50000219` `LDI:32` at `0x4086C` + `STB` at `0x40874`) |
| `0x50000102` | 2 lines (1 `LDI:32` at `0x40628`, 1 `STB` at `0x40630`) |
| base `0x50000100` | 92 lines mentioning, 60 `LDI:32` sites |
| base `0x50000000` | 74 lines mentioning, 67 `LDI:32` sites |
| base `0x50000200` | 4 lines, 3 `LDI:32` sites |
| base `0x50000118` / `0x50000119` / `0x50000219` | 1 / 14 / 1 `LDI:32` sites |

[code] Offset computation for base+offset forms: `LDI:32 #0x50000100,Rb` plus `LDI:8 #0x19,Rx; ADD Rb,Rx` (or `ADD Rx,Rb`) gives `0x50000119`; `0x1A` gives `0x5000011A`; `0x119`/`0x11A`/`0x21A` give `0x50000219`/`0x5000021A`/`0x5000031A`. FR syntax `@(Ri,Rj)` resolves to the sum of the two register values (verified by the code sequences below, e.g. `0x22CC88` sets `R10=0x50000100`, `0x22CC90` sets `R13=0x19`, `0x22CC92` `LDUB @(R13,R10),R9`).

[code] **Halfword/word accesses:** a full-file propagation over `LD/ST/LDUH/STH` found **0** accesses whose 2- or 4-byte span intersects any requested byte (`0x50000118`–`1B`, `0x50000218/19`, `0x50000102`). All proven accesses to these bytes are byte-wide (`STB`, `LDUB`, or bit ops). [emulator] The emulator's `ExpeedPinIoListener` explicitly warns that 16/32-bit loads/stores from port registers are "not implemented".

## 1. Exhaustive table of proven accesses [code]

`R` = read of the byte, `W` = write of the byte. Bit ops are read-modify-write: [emulator] `FrInstructionSet.java` lines 779–798, 906–927 implement each as `memory.loadUnsigned8(addr)` then `memory.store8(addr, ...)`; they do **not** change NZVC, so only `BTSTL`/`BTSTH` affect a following branch. `Fn` = enclosing function from prologue detection (see §3).

| # | addr | bytes | instruction | reg | EA | R/W | effect on the byte [emulator] | Fn |
|---|---|---|---|---|---|---|---|---|
|1|`0x40630`|`1601`|`STB R1,@R0`|R0|`0x50000102`|W|whole byte = `0x00`|boot `0x40000`|
|2|`0x4084C`|`1601`|`STB R1,@R0`|R0|`0x50000118`|W|whole byte = `0x00`|boot `0x40000`|
|3|`0x40856`|`1601`|`STB R1,@R0`|R0|`0x50000218`|W|whole byte = `0x3F`|boot `0x40000`|
|4|`0x4086A`|`1601`|`STB R1,@R0`|R0|`0x50000119`|W|whole byte = `0x00`|boot `0x40000`|
|5|`0x40874`|`1601`|`STB R1,@R0`|R0|`0x50000219`|W|whole byte = `0x79`|boot `0x40000`|
|6|`0x40888`|`1601`|`STB R1,@R0`|R0|`0x5000011A`|W|whole byte = `0x00`|boot `0x40000`|
|7|`0x12F804`|`80E0`|`BANDL #0xE,@R0`|R0 (from `R11=0x50000100`+`0x19`)|`0x50000119`|R+W|byte &= `0xFE` (clears `0x01`)|`0x12F7C6`|
|8|`0x12F8A2`|`901B`|`BORL #0x1,@R11`|R11 (= base+`0x19`)|`0x50000119`|R+W|byte |= `0x01`|`0x12F7C6`|
|9|`0x18FD16`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|`Z = ((byte & 0x02)==0)`|`0x18FD00`|
|10|`0x19059C`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x19040E`|
|11|`0x1905DE`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x19040E`|
|12|`0x190686`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x190664`|
|13|`0x191452`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x1913E6`|
|14|`0x1915C8`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x1914F0`|
|15|`0x191B18`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x1918DA`|
|16|`0x191C30`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x191B86`|
|17|`0x191CE0`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x191C72`|
|18|`0x193EF4`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x193E02`|
|19|`0x19F1BC`|`8070`|`BANDL #0x7,@R0`|R0 (= base `0x50000100`+`0x1A`)|`0x5000011A`|R+W|byte &= `0xF7` (clears `0x08`)|leaf `0x19F1B2`|
|20|`0x19F1D2`|`80B0`|`BANDL #0xB,@R0`|R0 (same)|`0x5000011A`|R+W|byte &= `0xFB` (clears `0x04`)|leaf `0x19F1B2`|
|21|`0x19F1E8`|`80D0`|`BANDL #0xD,@R0`|R0 (same)|`0x5000011A`|R+W|byte &= `0xFD` (clears `0x02`)|leaf `0x19F1B2`|
|22|`0x22CC92`|`02A9`|`LDUB @(R13,R10),R9`|R10=base, R13=`0x19`|`0x50000119`|R|whole byte into R9|`0x22CC84`|
|23|`0x22CCA4`|`02A4`|`LDUB @(R13,R10),R4`|same|`0x50000119`|R|whole byte into R4|`0x22CC84`|
|24|`0x24D77A`|`9120`|`BORH #0x2,@R0`|R0|`0x50000119`|R+W|byte |= `0x20`|`0x24D768`|
|25|`0x24D7B2`|`81D0`|`BANDH #0xD,@R0`|R0 (= base+`0x19`)|`0x50000119`|R+W|byte &= `0xDF` (clears `0x20`)|`0x24D78A`|
|26|`0x24D7C2`|`9128`|`BORH #0x2,@R8`|R8 (= base+`0x19`)|`0x50000119`|R+W|byte |= `0x20`|`0x24D78A`|
|27|`0x3BB660`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|`Z = ((byte & 0x02)==0)`|`0x3BB646`|
|28|`0x3BB68C`|`8820`|`BTSTL #0x2,@R0`|R0|`0x50000119`|R|same|`0x3BB646`|
|29|`0x456980`|`81D0`|`BANDH #0xD,@R0`|R0 (= base+`0x19`)|`0x50000119`|R+W|byte &= `0xDF` (clears `0x20`)|`0x456958`|

[code] Base+offset proofs for rows 25/26/29/7/8/19–21: `0x24D78E LDI:32 #0x50000100,R8`; `0x24D7AE LDI:8 #0x19,R0`; `0x24D7B0 ADD R8,R0`; `0x24D7B2 BANDH #0xD,@R0`; then `0x24D7BE LDI:8 #0x19,R12`; `0x24D7C0 ADD R12,R8`; `0x24D7C2 BORH #0x2,@R8`. `0x45695C LDI:32 #0x50000100,R8`; `0x45697C LDI:8 #0x19,R0`; `0x45697E ADD R8,R0`; `0x456980 BANDH #0xD,@R0`. `0x12F7D2 LDI:32 #0x50000100,R11`; `0x12F800 LDI:8 #0x19,R0`; `0x12F802 ADD R11,R0`; `0x12F804 BANDL #0xE,@R0`; `0x12F89E LDI:8 #0x19,R12`; `0x12F8A0 ADD R12,R11`; `0x12F8A2 BORL #0x1,@R11`. `0x19F1B2 LDI:32 #0x50000100,R4`; `0x19F1B8 LDI:8 #0x1A,R0`; `0x19F1BA ADD R4,R0`; `0x19F1BC BANDL #0x7,@R0`.

### Which reads observe "bit 2", which writes could change it

There are two different bit namings in play; both are reported so no guess is needed.

- [code] `RESIDENT-CODE.md` line 17 says "input bit 2 of port register `0x50000119`" and line 137 quotes a camera read of `0xA4` with "bit 2 set". [code] `0xA4 & 0x04 = 0x04`, `0xA4 & 0x02 = 0`, so the doc's "bit 2" is the **mask `0x04`** bit (0-based bit index 2) [doc claim] for the naming. [emulator] `BTSTL #0x2` tests mask **`0x02`**, not `0x04`; `BTSTL #0x4` would test `0x04`; `BTSTH #0x2` tests `0x20`. [code] There is **no** `BTSTL #0x4`, `BTSTH`, or any other bit-test with mask `0x04` on `0x50000119` in the main disassembly. So the 12 `BTSTL #0x2` sites are consumers of a *different* bit (`0x02`) than the doc's bit 2 (`0x04`); [doc claim] `INPUT-CONTROLS-MAP.md` line 111 correspondingly calls this "`0x50000119` bit 1".
- [code] Reads that can observe mask `0x04`: only the two full-byte `LDUB` reads at `0x22CC92` and `0x22CCA4` (plus the read half of the read-modify-write bit ops, which [emulator] do not set flags). No branch in main is driven by mask `0x04` of this byte.
- [code] Writes that could change mask `0x04` on `0x50000119`: only the boot `STB 0x00` at `0x4086A` (clears the whole byte). No proven write sets or clears `0x04` alone; `BORL #0x4`/`BANDL #0xB` would, but none resolve to `0x50000119`.
- [code] For the `0x02` bit: 12 `BTSTL #0x2` reads + 2 full-byte `LDUB` reads observe it; **no proven single-bit write changes `0x02` on `0x50000119`** (`BANDL #0xD` would clear `0x02`, `BORL #0x2` would set it; neither resolves to this byte). The only whole-byte write is the boot `STB 0x00` at `0x4086A`.
- [code] The only proven *single-bit* changes to `0x50000119` are `0x01` (clear at `0x12F804`, set at `0x12F8A2`) and `0x20` (set at `0x24D77A`, `0x24D7C2`; clear at `0x24D7B2`, `0x456980`). Notably `BORH #0x2` is **not** an operation on `0x02`: [emulator] `BORH #u4` ORs `(u4<<4)`.

## 2. Rejected candidates (over-approximation artefacts) [code]

The global propagation reported these as hits, but path-sensitive reading of the surrounding code rejects them; they are listed so the "exhaustive" claim is auditable.

| candidate | reported EA | why rejected |
|---|---|---|
|`0x169452 BORL #0x2,@R2`|`0x50000102`|Function `0x1693B2` sets `R2=0x50000100`. On the path that reaches `0x169452` (branch at `0x1693CC BNE:D 0x169436`), the earlier `ADD #0x1,R2` at `0x169418` is **not** executed, so `0x169450 ADD #0x1,R2` gives `R2=0x50000101`; `BORL #0x2,@R2` targets `0x50000101`. The linear propagation wrongly counted both ADDs.|
|`0x123DE6`, `0x123DEC`, `0x123E06`, `0x123E1E`, `0x123E3C`, `0x124358`, `0x12435E`, `0x124364`, `0x1243C8`, `0x1243F6`, `0x1243FC`, `0x124402`|`0x5000011A`|Inside the long case/dispatcher function starting `0x123D06` (`R8=0x50000100` at `0x123D0E`). That function mutates `R8` in some cases (`0x123DD2 ADD #0xD,R8`, `0x124444 ADD #0x9,R8`) and uses computed `JMP @R12`/`CALL` case dispatch, so a linear accumulation of `MOV R8,R0; ADD #0xD,R0` cannot be proven to equal `0x5000011A`. [unknown] whether any of these cases ever addresses `0x5000011A`; a path-sensitive/emulator run would settle it.|

[code] No other candidate was found. There are no resolved `; 0x5000011B` references and no `0x5000011B` byte access. [code] `0x50000218` and `0x50000219` each have exactly one proven access (boot `STB`), and `0x50000118`/`0x5000011A` each have one boot `STB` plus (for `0x5000011A`) three base+offset bit ops.

## 3. Enclosing functions (prologue detection) [code]

Function starts were found from the nearest preceding `STM1/STM0`/`ST Rn,@-R15` + `ST RP,@-R15` (+`ENTER`) prologue; prologue addresses (the `ST RP,@-R15` instruction) are given for audit.

| function | prologue | first instructions |
|---|---|---|
| boot init block | none (start of the first `CODE:16` section `0x40000-0x40B53`; no `RET`/`JMP` before `0x40630`) | `0x40000 LDI:32 #0x50000000,R0` |
| `0x12F7C6` | `0x12F7C8` | `STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #0x004` |
| `0x18FD00` | `0x18FD02` | `STM1 (R8,R9)`, `ST RP,@-R15` |
| `0x19040E` | `0x190410` | `STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #0x024` |
| `0x190664` | `0x190666` | `STM1 (R8,R9,R10)`, `ST RP,@-R15`, `ENTER #0x00C` |
| `0x1913E6` | `0x1913E8` | `STM1 (R8,R9,R10)`, `ST RP,@-R15`, `ENTER #0x004` |
| `0x1914F0` | `0x1914F2` | `STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #0x00C` |
| `0x1918DA` | `0x1918DC` | `STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #0x014` |
| `0x191B86` | `0x191B88` | `STM1 (R8,R9)`, `ST RP,@-R15`, `ENTER #0x00C` |
| `0x191C72` | `0x191C74` | `STM1 (R8,R9)`, `ST RP,@-R15`, `ENTER #0x00C` |
| `0x193E02` | `0x193E04` | `STM1 (R8,R9,R10)`, `ST RP,@-R15`, `ENTER #0x00C` |
| `0x19EF3C` (contains leaf `0x19F1B2`) | `0x19EF3E` | `STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #0x008`; `RET` at `0x19F1B0` then leaf `0x19F1B2` |
| `0x22CC84` | `0x22CC86` | `STM1 (R8,R9,R10)`, `ST RP,@-R15` |
| `0x24D768` | `0x24D768` | `ST RP,@-R15` (no ENTER) |
| `0x24D78A` | `0x24D78C` | `STM1 (R8,R9)`, `ST RP,@-R15` |
| `0x3BB646` | `0x3BB648` | `ST R8,@-R15`, `ST RP,@-R15` |
| `0x456958` | `0x45695A` | `ST R8,@-R15`, `ST RP,@-R15` |

## Appendix A: +/-20 instructions around every BTSTL #0x2 site [code]
### 0018FD16
```
   0018FCE2 0F04           ENTER    #0x010                       
   0018FCE4 8BE4           MOV      R14,R4                       
   0018FCE6 CECC           LDI:8    #0xEC,R12                    
   0018FCE8 A544           ADD2     #-0x0C,R4                    
   0018FCEA C395           LDI:8    #0x39,R5                     
   0018FCEC 978C           EXTSB    R12                          
   0018FCEE 1F40           INT      #0x40                        
   0018FCF0 2FF0           LD       @(R14,-0x004),R0             
   0018FCF2 C101           LDI:8    #0x10,R1                     
   0018FCF4 AA10           CMP      R1,R0                        
   0018FCF6 F302           BNE:D    0x0018FCFC                   
   0018FCF8 C014           LDI:8    #0x01,R4                     
   0018FCFA C004           LDI:8    #0x00,R4                     
   0018FCFC 9F90           LEAVE                                 
   0018FCFE 9720           RET                                   
   0018FD00 8FC0           STM1     (R8,R9)                      
   0018FD02 1781           ST       RP,@-R15                     
   0018FD04 9F88 9D25 CE84 LDI:32   #0x9D25CE84,R8               
   0018FD0A 9F89 9D26 36F9 LDI:32   #0x9D2636F9,R9               
   0018FD10 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 0018FD16 8820           BTSTL    #0x2,@R0                     0x50000119
   0018FD18 E204           BEQ      0x0018FD22                   
   0018FD1A 9F8C 0018 FE96 LDI:32   #0x0018FE96,R12              
   0018FD20 970C           JMP      @R12                         0x0018FE96
   0018FD22 9B00 038C      LDI:20   #0x0038C,R0                  
   0018FD26 A680           ADD      R8,R0                        
   0018FD28 8980           BTSTH    #0x8,@R0                     
   0018FD2A E304           BNE      0x0018FD34                   
   0018FD2C 9F8C 0018 FE96 LDI:32   #0x0018FE96,R12              
   0018FD32 970C           JMP      @R12                         0x0018FE96
   0018FD34 9B0D 0414      LDI:20   #0x00414,R13                 
   0018FD38 0280           LDUB     @(R13,R8),R0                 
   0018FD3A A800           CMP      #0x0,R0                      
   0018FD3C E204           BEQ      0x0018FD46                   
   0018FD3E 9F8C 0018 FE96 LDI:32   #0x0018FE96,R12              
   0018FD44 970C           JMP      @R12                         0x0018FE96
   0018FD46 9B0D 0420      LDI:20   #0x00420,R13                 
   0018FD4A 0280           LDUB     @(R13,R8),R0                 
   0018FD4C A800           CMP      #0x0,R0                      
   0018FD4E E204           BEQ      0x0018FD58                   
   0018FD50 9F8C 0018 FE96 LDI:32   #0x0018FE96,R12              
```
### 0019059C
```
   00190564 C295           LDI:8    #0x29,R5                     
   00190566 9F86 0140 0000 LDI:32   #0x01400000,R6               
   0019056C C027           LDI:8    #0x02,R7                     
   0019056E C640           LDI:8    #0x64,R0                     
   00190570 9F8C 0024 D4B2 LDI:32   #0x0024D4B2,R12              
   00190576 9F1C           CALL:D   @R12                         0x0024D4B2
   00190578 1300           ST       R0,@(R15,0x00)               
   0019057A A804           CMP      #0x0,R4                      
   0019057C E255           BEQ      0x00190628                   
   0019057E A419           ADD      #0x1,R9                      
   00190580 AAB9           CMP      R11,R9                       
   00190582 EA09           BLT      0x00190596                   
   00190584 C294           LDI:8    #0x29,R4                     
   00190586 9F85 0200 0000 LDI:32   #0x02000000,R5               
   0019058C CD0C           LDI:8    #0xD0,R12                    
   0019058E 978C           EXTSB    R12                          
   00190590 1F40           INT      #0x40                        
   00190592 9FA0           NOP                                   
   00190594 E049           BRA      0x00190628                   
   00190596 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 0019059C 8820           BTSTL    #0x2,@R0                     0x50000119
   0019059E E344           BNE      0x00190628                   
   001905A0 9B00 038C      LDI:20   #0x0038C,R0                  
   001905A4 A6A0           ADD      R10,R0                       
   001905A6 8980           BTSTH    #0x8,@R0                     
   001905A8 E23F           BEQ      0x00190628                   
   001905AA 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   001905B0 06C0           LDUB     @R12,R0                      0x9D263971
   001905B2 A800           CMP      #0x0,R0                      
   001905B4 E2D5           BEQ      0x00190560                   
   001905B6 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   001905BC 06C0           LDUB     @R12,R0                      0x9D2645BB
   001905BE C004           LDI:8    #0x00,R4                     
   001905C0 B050           LSR      #5,R0                        
   001905C2 A830           CMP      #0x3,R0                      
   001905C4 E206           BEQ      0x001905D2                   
   001905C6 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   001905CC 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   001905CE E201           BEQ      0x001905D2                   
   001905D0 C014           LDI:8    #0x01,R4                     
   001905D2 A804           CMP      #0x0,R4                      
```
### 001905DE
```
   001905A6 8980           BTSTH    #0x8,@R0                     
   001905A8 E23F           BEQ      0x00190628                   
   001905AA 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   001905B0 06C0           LDUB     @R12,R0                      0x9D263971
   001905B2 A800           CMP      #0x0,R0                      
   001905B4 E2D5           BEQ      0x00190560                   
   001905B6 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   001905BC 06C0           LDUB     @R12,R0                      0x9D2645BB
   001905BE C004           LDI:8    #0x00,R4                     
   001905C0 B050           LSR      #5,R0                        
   001905C2 A830           CMP      #0x3,R0                      
   001905C4 E206           BEQ      0x001905D2                   
   001905C6 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   001905CC 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   001905CE E201           BEQ      0x001905D2                   
   001905D0 C014           LDI:8    #0x01,R4                     
   001905D2 A804           CMP      #0x0,R4                      
   001905D4 E2C5           BEQ      0x00190560                   
   001905D6 E028           BRA      0x00190628                   
   001905D8 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 001905DE 8820           BTSTL    #0x2,@R0                     0x50000119
   001905E0 E323           BNE      0x00190628                   
   001905E2 9B00 038C      LDI:20   #0x0038C,R0                  
   001905E6 A6A0           ADD      R10,R0                       
   001905E8 8980           BTSTH    #0x8,@R0                     
   001905EA E21E           BEQ      0x00190628                   
   001905EC 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   001905F2 06C0           LDUB     @R12,R0                      0x9D263971
   001905F4 A800           CMP      #0x0,R0                      
   001905F6 E304           BNE      0x00190600                   
   001905F8 9F8C 0019 04B0 LDI:32   #0x001904B0,R12              
   001905FE 970C           JMP      @R12                         0x001904B0
   00190600 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   00190606 06C0           LDUB     @R12,R0                      0x9D2645BB
   00190608 C004           LDI:8    #0x00,R4                     
   0019060A B050           LSR      #5,R0                        
   0019060C A830           CMP      #0x3,R0                      
   0019060E E206           BEQ      0x0019061C                   
   00190610 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   00190616 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   00190618 E201           BEQ      0x0019061C                   
```
### 00190686
```
   00190656 12A0           STB      R0,@(R13,R10)                
   00190658 2FE4           LD       @(R14,-0x008),R4             
   0019065A 9F90           LEAVE                                 
   0019065C 0781           LD       @R15+,RP                     
   0019065E 8D0F           LDM1     (R8,R9,R10,R11)              
   00190660 A301           ADDSP    #0x004                       
   00190662 9720           RET                                   
   00190664 8FE0           STM1     (R8,R9,R10)                  
   00190666 1781           ST       RP,@-R15                     
   00190668 0F03           ENTER    #0x00C                       
   0019066A 9F8C 9D26 3970 LDI:32   #0x9D263970,R12              
   00190670 06C0           LDUB     @R12,R0                      0x9D263970
   00190672 C009           LDI:8    #0x00,R9                     
   00190674 A800           CMP      #0x0,R0                      
   00190676 F203           BEQ:D    0x0019067E                   
   00190678 8B4A           MOV      R4,R10                       
   0019067A F059           BRA:D    0x0019072E                   
   0019067C C014           LDI:8    #0x01,R4                     
   0019067E C005           LDI:8    #0x00,R5                     
   00190680 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00190686 8820           BTSTL    #0x2,@R0                     0x50000119
   00190688 E31C           BNE      0x001906C2                   
   0019068A 9F80 9D25 D210 LDI:32   #0x9D25D210,R0               
   00190690 8980           BTSTH    #0x8,@R0                     0x9D25D210
   00190692 E217           BEQ      0x001906C2                   
   00190694 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   0019069A 06C0           LDUB     @R12,R0                      0x9D263971
   0019069C A800           CMP      #0x0,R0                      
   0019069E E210           BEQ      0x001906C0                   
   001906A0 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   001906A6 06C0           LDUB     @R12,R0                      0x9D2645BB
   001906A8 C004           LDI:8    #0x00,R4                     
   001906AA B050           LSR      #5,R0                        
   001906AC A830           CMP      #0x3,R0                      
   001906AE E206           BEQ      0x001906BC                   
   001906B0 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   001906B6 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   001906B8 E201           BEQ      0x001906BC                   
   001906BA C014           LDI:8    #0x01,R4                     
   001906BC A804           CMP      #0x0,R4                      
   001906BE E301           BNE      0x001906C2                   
```
### 00191452
```
   00191414 9F8C 0019 3BEA LDI:32   #0x00193BEA,R12              
   0019141A 971C           CALL     @R12                         0x00193BEA
   0019141C A864           CMP      #0x6,R4                      
   0019141E E202           BEQ      0x00191424                   
   00191420 F063           BRA:D    0x001914E8                   
   00191422 C014           LDI:8    #0x01,R4                     
   00191424 9F8C 0019 3BEA LDI:32   #0x00193BEA,R12              
   0019142A 971C           CALL     @R12                         0x00193BEA
   0019142C A864           CMP      #0x6,R4                      
   0019142E E322           BNE      0x00191474                   
   00191430 9F8C 9D31 EA3C LDI:32   #0x9D31EA3C,R12              
   00191436 04C0           LD       @R12,R0                      0x9D31EA3C
   00191438 9F8C 9D31 EA38 LDI:32   #0x9D31EA38,R12              
   0019143E 04C1           LD       @R12,R1                      0x9D31EA38
   00191440 C004           LDI:8    #0x00,R4                     
   00191442 A610           ADD      R1,R0                        
   00191444 9B01 03E8      LDI:20   #0x003E8,R1                  
   00191448 AA10           CMP      R1,R0                        
   0019144A EB10           BGE      0x0019146C                   
   0019144C 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00191452 8820           BTSTL    #0x2,@R0                     0x50000119
   00191454 E30B           BNE      0x0019146C                   
   00191456 9B0D 038F      LDI:20   #0x0038F,R13                 
   0019145A 0290           LDUB     @(R13,R9),R0                 
   0019145C A810           CMP      #0x1,R0                      
   0019145E E206           BEQ      0x0019146C                   
   00191460 9B0D 0412      LDI:20   #0x00412,R13                 
   00191464 0290           LDUB     @(R13,R9),R0                 
   00191466 A800           CMP      #0x0,R0                      
   00191468 E301           BNE      0x0019146C                   
   0019146A C014           LDI:8    #0x01,R4                     
   0019146C A804           CMP      #0x0,R4                      
   0019146E E302           BNE      0x00191474                   
   00191470 F03B           BRA:D    0x001914E8                   
   00191472 C014           LDI:8    #0x01,R4                     
   00191474 9B0D 038E      LDI:20   #0x0038E,R13                 
   00191478 0290           LDUB     @(R13,R9),R0                 
   0019147A A800           CMP      #0x0,R0                      
   0019147C E302           BNE      0x00191482                   
   0019147E F034           BRA:D    0x001914E8                   
   00191480 C014           LDI:8    #0x01,R4                     
```
### 001915C8
```
   0019158A C014           LDI:8    #0x01,R4                     
   0019158C A804           CMP      #0x0,R4                      
   0019158E E305           BNE      0x0019159A                   
   00191590 9F8C 0019 16A4 LDI:32   #0x001916A4,R12              
   00191596 9F0C           JMP:D    @R12                         0x001916A4
   00191598 C014           LDI:8    #0x01,R4                     
   0019159A 9F8C 0019 3BEA LDI:32   #0x00193BEA,R12              
   001915A0 971C           CALL     @R12                         0x00193BEA
   001915A2 A864           CMP      #0x6,R4                      
   001915A4 E322           BNE      0x001915EA                   
   001915A6 9F8C 9D31 EA3C LDI:32   #0x9D31EA3C,R12              
   001915AC 04C0           LD       @R12,R0                      0x9D31EA3C
   001915AE 9F8C 9D31 EA38 LDI:32   #0x9D31EA38,R12              
   001915B4 04C1           LD       @R12,R1                      0x9D31EA38
   001915B6 C004           LDI:8    #0x00,R4                     
   001915B8 A610           ADD      R1,R0                        
   001915BA 9B01 03E8      LDI:20   #0x003E8,R1                  
   001915BE AA10           CMP      R1,R0                        
   001915C0 EB10           BGE      0x001915E2                   
   001915C2 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 001915C8 8820           BTSTL    #0x2,@R0                     0x50000119
   001915CA E30B           BNE      0x001915E2                   
   001915CC 9B0D 038F      LDI:20   #0x0038F,R13                 
   001915D0 02B0           LDUB     @(R13,R11),R0                
   001915D2 A810           CMP      #0x1,R0                      
   001915D4 E206           BEQ      0x001915E2                   
   001915D6 9B0D 0412      LDI:20   #0x00412,R13                 
   001915DA 02B0           LDUB     @(R13,R11),R0                
   001915DC A800           CMP      #0x0,R0                      
   001915DE E301           BNE      0x001915E2                   
   001915E0 C014           LDI:8    #0x01,R4                     
   001915E2 A804           CMP      #0x0,R4                      
   001915E4 E302           BNE      0x001915EA                   
   001915E6 F05E           BRA:D    0x001916A4                   
   001915E8 C014           LDI:8    #0x01,R4                     
   001915EA 9B0D 038E      LDI:20   #0x0038E,R13                 
   001915EE 02B0           LDUB     @(R13,R11),R0                
   001915F0 A800           CMP      #0x0,R0                      
   001915F2 E308           BNE      0x00191604                   
   001915F4 9F8C 9D21 8CB8 LDI:32   #0x9D218CB8,R12              
   001915FA 04C0           LD       @R12,R0                      0x9D218CB8
```
### 00191B18
```
   00191AE6 C374           LDI:8    #0x37,R4                     
   00191AE8 A809           CMP      #0x0,R9                      
   00191AEA EC33           BLE      0x00191B52                   
   00191AEC F010           BRA:D    0x00191B0E                   
   00191AEE C008           LDI:8    #0x00,R8                     
   00191AF0 8BE4           MOV      R14,R4                       
   00191AF2 A5C4           ADD2     #-0x04,R4                    
   00191AF4 C295           LDI:8    #0x29,R5                     
   00191AF6 9B86 0000      LDI:20   #0x80000,R6                  
   00191AFA C027           LDI:8    #0x02,R7                     
   00191AFC C640           LDI:8    #0x64,R0                     
   00191AFE 9F8C 0024 D4B2 LDI:32   #0x0024D4B2,R12              
   00191B04 9F1C           CALL:D   @R12                         0x0024D4B2
   00191B06 1300           ST       R0,@(R15,0x00)               
   00191B08 A804           CMP      #0x0,R4                      
   00191B0A E223           BEQ      0x00191B52                   
   00191B0C A418           ADD      #0x1,R8                      
   00191B0E AA98           CMP      R9,R8                        
   00191B10 EB20           BGE      0x00191B52                   
   00191B12 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00191B18 8820           BTSTL    #0x2,@R0                     0x50000119
   00191B1A E31B           BNE      0x00191B52                   
   00191B1C 9F80 9D25 D210 LDI:32   #0x9D25D210,R0               
   00191B22 8980           BTSTH    #0x8,@R0                     0x9D25D210
   00191B24 E216           BEQ      0x00191B52                   
   00191B26 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   00191B2C 06C0           LDUB     @R12,R0                      0x9D263971
   00191B2E A800           CMP      #0x0,R0                      
   00191B30 E2DF           BEQ      0x00191AF0                   
   00191B32 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   00191B38 06C0           LDUB     @R12,R0                      0x9D2645BB
   00191B3A C004           LDI:8    #0x00,R4                     
   00191B3C B050           LSR      #5,R0                        
   00191B3E A830           CMP      #0x3,R0                      
   00191B40 E206           BEQ      0x00191B4E                   
   00191B42 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   00191B48 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   00191B4A E201           BEQ      0x00191B4E                   
   00191B4C C014           LDI:8    #0x01,R4                     
   00191B4E A804           CMP      #0x0,R4                      
   00191B50 E2CF           BEQ      0x00191AF0                   
```
### 00191C30
```
   00191BFE A800           CMP      #0x0,R0                      
   00191C00 E234           BEQ      0x00191C6A                   
   00191C02 F010           BRA:D    0x00191C24                   
   00191C04 C008           LDI:8    #0x00,R8                     
   00191C06 8BE4           MOV      R14,R4                       
   00191C08 A5C4           ADD2     #-0x04,R4                    
   00191C0A C295           LDI:8    #0x29,R5                     
   00191C0C 9B86 0000      LDI:20   #0x80000,R6                  
   00191C10 C027           LDI:8    #0x02,R7                     
   00191C12 C640           LDI:8    #0x64,R0                     
   00191C14 9F8C 0024 D4B2 LDI:32   #0x0024D4B2,R12              
   00191C1A 9F1C           CALL:D   @R12                         0x0024D4B2
   00191C1C 1300           ST       R0,@(R15,0x00)               
   00191C1E A804           CMP      #0x0,R4                      
   00191C20 E224           BEQ      0x00191C6A                   
   00191C22 A418           ADD      #0x1,R8                      
   00191C24 C640           LDI:8    #0x64,R0                     
   00191C26 AA08           CMP      R0,R8                        
   00191C28 EB20           BGE      0x00191C6A                   
   00191C2A 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00191C30 8820           BTSTL    #0x2,@R0                     0x50000119
   00191C32 E31B           BNE      0x00191C6A                   
   00191C34 9B00 038C      LDI:20   #0x0038C,R0                  
   00191C38 A690           ADD      R9,R0                        
   00191C3A 8980           BTSTH    #0x8,@R0                     
   00191C3C E216           BEQ      0x00191C6A                   
   00191C3E 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   00191C44 06C0           LDUB     @R12,R0                      0x9D263971
   00191C46 A800           CMP      #0x0,R0                      
   00191C48 E2DE           BEQ      0x00191C06                   
   00191C4A 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   00191C50 06C0           LDUB     @R12,R0                      0x9D2645BB
   00191C52 C004           LDI:8    #0x00,R4                     
   00191C54 B050           LSR      #5,R0                        
   00191C56 A830           CMP      #0x3,R0                      
   00191C58 E206           BEQ      0x00191C66                   
   00191C5A 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   00191C60 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   00191C62 E201           BEQ      0x00191C66                   
   00191C64 C014           LDI:8    #0x01,R4                     
   00191C66 A804           CMP      #0x0,R4                      
```
### 00191CE0
```
   00191CAC 9B09 0226      LDI:20   #0x00226,R9                  
   00191CB0 A809           CMP      #0x0,R9                      
   00191CB2 EC33           BLE      0x00191D1A                   
   00191CB4 F010           BRA:D    0x00191CD6                   
   00191CB6 C008           LDI:8    #0x00,R8                     
   00191CB8 8BE4           MOV      R14,R4                       
   00191CBA A5C4           ADD2     #-0x04,R4                    
   00191CBC C295           LDI:8    #0x29,R5                     
   00191CBE 9B86 0000      LDI:20   #0x80000,R6                  
   00191CC2 C027           LDI:8    #0x02,R7                     
   00191CC4 C640           LDI:8    #0x64,R0                     
   00191CC6 9F8C 0024 D4B2 LDI:32   #0x0024D4B2,R12              
   00191CCC 9F1C           CALL:D   @R12                         0x0024D4B2
   00191CCE 1300           ST       R0,@(R15,0x00)               
   00191CD0 A804           CMP      #0x0,R4                      
   00191CD2 E223           BEQ      0x00191D1A                   
   00191CD4 A418           ADD      #0x1,R8                      
   00191CD6 AA98           CMP      R9,R8                        
   00191CD8 EB20           BGE      0x00191D1A                   
   00191CDA 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00191CE0 8820           BTSTL    #0x2,@R0                     0x50000119
   00191CE2 E31B           BNE      0x00191D1A                   
   00191CE4 9F80 9D25 D210 LDI:32   #0x9D25D210,R0               
   00191CEA 8980           BTSTH    #0x8,@R0                     0x9D25D210
   00191CEC E216           BEQ      0x00191D1A                   
   00191CEE 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   00191CF4 06C0           LDUB     @R12,R0                      0x9D263971
   00191CF6 A800           CMP      #0x0,R0                      
   00191CF8 E2DF           BEQ      0x00191CB8                   
   00191CFA 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   00191D00 06C0           LDUB     @R12,R0                      0x9D2645BB
   00191D02 C004           LDI:8    #0x00,R4                     
   00191D04 B050           LSR      #5,R0                        
   00191D06 A830           CMP      #0x3,R0                      
   00191D08 E206           BEQ      0x00191D16                   
   00191D0A 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   00191D10 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   00191D12 E201           BEQ      0x00191D16                   
   00191D14 C014           LDI:8    #0x01,R4                     
   00191D16 A804           CMP      #0x0,R4                      
   00191D18 E2CF           BEQ      0x00191CB8                   
```
### 00193EF4
```
   00193EB8 C504           LDI:8    #0x50,R4                     
   00193EBA 9F8C 0019 0BA4 LDI:32   #0x00190BA4,R12              
   00193EC0 971C           CALL     @R12                         0x00190BA4
   00193EC2 9F8C 0020 22B6 LDI:32   #0x002022B6,R12              
   00193EC8 971C           CALL     @R12                         0x002022B6
   00193ECA 9B00 038C      LDI:20   #0x0038C,R0                  
   00193ECE A690           ADD      R9,R0                        
   00193ED0 8170           BANDH    #0x7,@R0                     
   00193ED2 E00C           BRA      0x00193EEC                   
   00193ED4 9F8C 0024 D5CA LDI:32   #0x0024D5CA,R12              
   00193EDA 9F1C           CALL:D   @R12                         0x0024D5CA
   00193EDC C644           LDI:8    #0x64,R4                     
   00193EDE A418           ADD      #0x1,R8                      
   00193EE0 9B00 04B0      LDI:20   #0x004B0,R0                  
   00193EE4 AA08           CMP      R0,R8                        
   00193EE6 EA02           BLT      0x00193EEC                   
   00193EE8 F025           BRA:D    0x00193F34                   
   00193EEA C01A           LDI:8    #0x01,R10                    
   00193EEC C005           LDI:8    #0x00,R5                     
   00193EEE 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 00193EF4 8820           BTSTL    #0x2,@R0                     0x50000119
   00193EF6 E31C           BNE      0x00193F30                   
   00193EF8 9B00 038C      LDI:20   #0x0038C,R0                  
   00193EFC A690           ADD      R9,R0                        
   00193EFE 8980           BTSTH    #0x8,@R0                     
   00193F00 E217           BEQ      0x00193F30                   
   00193F02 9F8C 9D26 3971 LDI:32   #0x9D263971,R12              
   00193F08 06C0           LDUB     @R12,R0                      0x9D263971
   00193F0A A800           CMP      #0x0,R0                      
   00193F0C E210           BEQ      0x00193F2E                   
   00193F0E 9F8C 9D26 45BB LDI:32   #0x9D2645BB,R12              
   00193F14 06C0           LDUB     @R12,R0                      0x9D2645BB
   00193F16 C004           LDI:8    #0x00,R4                     
   00193F18 B050           LSR      #5,R0                        
   00193F1A A830           CMP      #0x3,R0                      
   00193F1C E206           BEQ      0x00193F2A                   
   00193F1E 9F80 9D26 45BD LDI:32   #0x9D2645BD,R0               
   00193F24 8980           BTSTH    #0x8,@R0                     0x9D2645BD
   00193F26 E201           BEQ      0x00193F2A                   
   00193F28 C014           LDI:8    #0x01,R4                     
   00193F2A A804           CMP      #0x0,R4                      
```
### 003BB660
```
   003BB624 971C           CALL     @R12                         0x00202FB4
   003BB626 A804           CMP      #0x0,R4                      
   003BB628 E3CD           BNE      0x003BB5C4                   
   003BB62A 9F8C 0041 E322 LDI:32   #0x0041E322,R12              
   003BB630 971C           CALL     @R12                         0x0041E322
   003BB632 A804           CMP      #0x0,R4                      
   003BB634 E305           BNE      0x003BB640                   
   003BB636 9F80 9D26 44A1 LDI:32   #0x9D2644A1,R0               
   003BB63C 8920           BTSTH    #0x2,@R0                     0x9D2644A1
   003BB63E E2C2           BEQ      0x003BB5C4                   
   003BB640 9F90           LEAVE                                 
   003BB642 0781           LD       @R15+,RP                     
   003BB644 9720           RET                                   
   003BB646 1708           ST       R8,@-R15                     
   003BB648 1781           ST       RP,@-R15                     
   003BB64A 9F88 9D25 CE84 LDI:32   #0x9D25CE84,R8               
   003BB650 9F80 9D1B BDC6 LDI:32   #0x9D1BBDC6,R0               
   003BB656 8840           BTSTL    #0x4,@R0                     0x9D1BBDC6
   003BB658 E220           BEQ      0x003BB69A                   
   003BB65A 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 003BB660 8820           BTSTL    #0x2,@R0                     0x50000119
   003BB662 E31B           BNE      0x003BB69A                   
   003BB664 9B0D 038F      LDI:20   #0x0038F,R13                 
   003BB668 0280           LDUB     @(R13,R8),R0                 
   003BB66A A800           CMP      #0x0,R0                      
   003BB66C E316           BNE      0x003BB69A                   
   003BB66E C014           LDI:8    #0x01,R4                     
   003BB670 9F8C 0010 78DC LDI:32   #0x001078DC,R12              
   003BB676 9F1C           CALL:D   @R12                         0x001078DC
   003BB678 C075           LDI:8    #0x07,R5                     
   003BB67A E005           BRA      0x003BB686                   
   003BB67C 9F8C 0024 D5CA LDI:32   #0x0024D5CA,R12              
   003BB682 9F1C           CALL:D   @R12                         0x0024D5CA
   003BB684 C014           LDI:8    #0x01,R4                     
   003BB686 9F80 5000 0119 LDI:32   #0x50000119,R0               
   003BB68C 8820           BTSTL    #0x2,@R0                     0x50000119
   003BB68E E305           BNE      0x003BB69A                   
   003BB690 9B0D 038F      LDI:20   #0x0038F,R13                 
   003BB694 0280           LDUB     @(R13,R8),R0                 
   003BB696 A800           CMP      #0x0,R0                      
   003BB698 E2F1           BEQ      0x003BB67C                   
```
### 003BB68C
```
   003BB64A 9F88 9D25 CE84 LDI:32   #0x9D25CE84,R8               
   003BB650 9F80 9D1B BDC6 LDI:32   #0x9D1BBDC6,R0               
   003BB656 8840           BTSTL    #0x4,@R0                     0x9D1BBDC6
   003BB658 E220           BEQ      0x003BB69A                   
   003BB65A 9F80 5000 0119 LDI:32   #0x50000119,R0               
   003BB660 8820           BTSTL    #0x2,@R0                     0x50000119
   003BB662 E31B           BNE      0x003BB69A                   
   003BB664 9B0D 038F      LDI:20   #0x0038F,R13                 
   003BB668 0280           LDUB     @(R13,R8),R0                 
   003BB66A A800           CMP      #0x0,R0                      
   003BB66C E316           BNE      0x003BB69A                   
   003BB66E C014           LDI:8    #0x01,R4                     
   003BB670 9F8C 0010 78DC LDI:32   #0x001078DC,R12              
   003BB676 9F1C           CALL:D   @R12                         0x001078DC
   003BB678 C075           LDI:8    #0x07,R5                     
   003BB67A E005           BRA      0x003BB686                   
   003BB67C 9F8C 0024 D5CA LDI:32   #0x0024D5CA,R12              
   003BB682 9F1C           CALL:D   @R12                         0x0024D5CA
   003BB684 C014           LDI:8    #0x01,R4                     
   003BB686 9F80 5000 0119 LDI:32   #0x50000119,R0               
>> 003BB68C 8820           BTSTL    #0x2,@R0                     0x50000119
   003BB68E E305           BNE      0x003BB69A                   
   003BB690 9B0D 038F      LDI:20   #0x0038F,R13                 
   003BB694 0280           LDUB     @(R13,R8),R0                 
   003BB696 A800           CMP      #0x0,R0                      
   003BB698 E2F1           BEQ      0x003BB67C                   
   003BB69A 0781           LD       @R15+,RP                     
   003BB69C 9F20           RET:D                                 
   003BB69E 0708           LD       @R15+,R8                     
   003BB6A0 9F20           RET:D                                 
   003BB6A2 C014           LDI:8    #0x01,R4                     
   003BB6A4 1781           ST       RP,@-R15                     
   003BB6A6 9F8C 0041 E51C LDI:32   #0x0041E51C,R12              
   003BB6AC 971C           CALL     @R12                         0x0041E51C
   003BB6AE A804           CMP      #0x0,R4                      
   003BB6B0 E202           BEQ      0x003BB6B6                   
   003BB6B2 F029           BRA:D    0x003BB706                   
   003BB6B4 C014           LDI:8    #0x01,R4                     
   003BB6B6 9F8C 0041 E53E LDI:32   #0x0041E53E,R12              
   003BB6BC 971C           CALL     @R12                         0x0041E53E
   003BB6BE A804           CMP      #0x0,R4                      
```

## 4. (d) Branch behaviour after every `BTSTL #0x2` [code] + [emulator]

[emulator] `FrInstructionSet.java` `BTSTL` (lines 852–863): `result32 = memory.loadUnsigned8(reg[ri]) & imm; N=0; Z=(result32==0)`; `BEQ` branches if `Z==1` (lines 1776–1790), `BNE` if `Z==0` (1791–1804). Therefore `BTSTL #0x2` sets `Z=1` when the `0x02` bit is **clear** and `Z=0` when it is **set**; `BNE` after it means "bit set", `BEQ` means "bit clear".

| site | following branch | target | code on the taken side (first instructions) | code on the fall-through side |
|---|---|---|---|---|
|`0x18FD16`|`BEQ 0x18FD22` (`E204`)|`0x18FD22`|`LDI:20 #0x38C,R0; ADD R8,R0; BTSTH #0x8,@R0; BNE 0x18FD34` then two RAM-flag `LDUB` checks at `+0x414`, `+0x420`|`LDI:32 #0x18FE96,R12; JMP @R12`|
|`0x19059C`|`BNE 0x190628` (`E344`)|`0x190628`|loop tail `LD @(R14,-0x008),R0; CMP #0,R0; ...`|`LDI:20 #0x38C,R0; ADD R10,R0; BTSTH #0x8,@R0; BEQ 0x190628`, then RAM flags `0x9D263971`, `0x9D2645BB`, `0x9D2645BD`|
|`0x1905DE`|`BNE 0x190628` (`E323`)|`0x190628`|same loop tail|`LDI:20 #0x38C,R0; ADD R10,R0; BTSTH #0x8,@R0; BEQ 0x190628`, `LDUB @0x9D263971`, `JMP 0x1904B0` if zero|
|`0x190686`|`BNE 0x1906C2` (`E31C`)|`0x1906C2`|`CMP #0,R5; BNE 0x1906CA` (then `CALL:D 0x24D5CA`-style delay loop)|`BTSTH #0x8,@0x9D25D210; BEQ 0x1906C2`, `LDUB @0x9D263971`, `LDUB @0x9D2645BB`, `LSR #5` etc.|
|`0x191452`|`BNE 0x19146C` (`E30B`)|`0x19146C`|`CMP #0,R4; BNE 0x191474; BRA:D 0x1914E8`|`LDUB @(0x38F,R9)`, `CMP #1`, `LDUB @(0x412,R9)`, `CMP #0`, then `LDI:8 #1,R4`|
|`0x1915C8`|`BNE 0x1915E2` (`E30B`)|`0x1915E2`|`CMP #0,R4; BNE 0x1915EA; BRA:D 0x1916A4`|same shape with `R11`: `LDUB @(0x38F,R11)`, `LDUB @(0x412,R11)`|
|`0x191B18`|`BNE 0x191B52` (`E31B`)|`0x191B52`|`LEAVE; LD @R15+,RP; LDM1; RET` (function exit)|`BTSTH #0x8,@0x9D25D210; BEQ 0x191B52`, `LDUB @0x9D263971`, `LDUB @0x9D2645BB`, loop back to `0x191AF0`|
|`0x191C30`|`BNE 0x191C6A` (`E31B`)|`0x191C6A`|`LEAVE; LD @R15+,RP; LDM1; RET`|`LDI:20 #0x38C,R0; ADD R9,R0; BTSTH #0x8,@R0; BEQ 0x191C6A`, RAM-flag checks, loop back `0x191C06`|
|`0x191CE0`|`BNE 0x191D1A` (`E31B`)|`0x191D1A`|`LEAVE; LD @R15+,RP; LDM1; RET`|`BTSTH #0x8,@0x9D25D210; BEQ 0x191D1A`, RAM flags, loop back `0x191CB8`|
|`0x193EF4`|`BNE 0x193F30` (`E31C`)|`0x193F30`|`CMP #0,R5; BEQ 0x193ED4` (loop back), then `CALL:D 0x194498` etc.|`LDI:20 #0x38C,R0; ADD R9,R0; BTSTH #0x8,@R0; BEQ 0x193F30`, `LDUB @0x9D263971`, `LDUB @0x9D2645BB`, `LSR #5`|
|`0x3BB660`|`BNE 0x3BB69A` (`E31B`)|`0x3BB69A`|`LD @R15+,RP; RET:D` (function exit)|`LDUB @(0x38F,R8)` must be 0, `CALL:D 0x1078DC` with `R4=1`, `R5=7`, then `BRA 0x3BB686`|
|`0x3BB68C`|`BNE 0x3BB69A` (`E305`)|`0x3BB69A`|same function exit|`LDUB @(0x38F,R8); CMP #0; BEQ 0x3BB67C` (loop calling `0x24D5CA`), i.e. a wait-loop|

[code] Only provable facts about the behaviour: the `0x02` bit is used as a boolean **gate** inside loops/condition chains together with RAM flags at `0x9D25D210` (`BTSTH #0x8`), `0x9D263971`, `0x9D2645BB`, `0x9D2645BD`, `0x9D25CE84+0x38C/0x38E/0x38F/0x412/0x414/0x420`, and delay calls to `0x24D5CA` / `0x24D4B2`. A set `0x02` bit always routes to an exit/skip path (`BNE` to a function exit or loop tail); a clear bit allows further checks. Function `0x3BB646` additionally gates on `BTSTL #0x4,@0x9D1BBDC6` (a RAM flag) before testing the port. [emulator] `BTSTH #0x8` tests mask `0x80` of its operand.

**[unknown]** Whether the `0x02` bit is a switch, a key, a card-detect, or anything physical: nothing in these instruction sequences names a key code, button, card, or menu. No key-map/control table is referenced by any of the 12 sites. **[unknown]** What the call targets (`0x24D5CA`, `0x1078DC`, `0x18FE96`, etc.) do in user-visible terms.

[code] Function `0x22CC84` (the two full-byte `LDUB` reads) is the only consumer that reads the whole byte: `0x22CC88 R10=0x50000100`, `0x22CC8E R8=0`, `0x22CC90 R13=0x19`, `0x22CC92 LDUB @(R13,R10),R9`, `0x22CC94 LSL2 #14,R9`, `0x22CC96 LSR2 #15,R9`, `CALL:D 0x24D63C`, then `0x22CCA2 R13=0x19`, `0x22CCA4 LDUB @(R13,R10),R4`, same shifts, `CMP R9,R4`, `BEQ 0x22CCB4`, else `R8=0` and loop with `MOV R4,R9`; `ADD #1,R8; CMP #0xA,R8; BLT 0x22CC98`; finally `CMP #0,R4` → return 1 if zero else 0. [code] So it waits for 10 stable readings of the byte (shifted) and returns whether the shifted value is zero. [emulator] `LSL2`/`LSR2` semantics were not run; [unknown] exactly which bit(s) the shift pair isolates and what the result controls.

## 5. (b) Boot direction/function register writes [code]

Full dump of `0x40820-0x40890`:

```
00040822  C0F1           LDI:8   #0x0F,R1
00040824  1601           STB     R1,@R0          ; 0x50000316
00040826  9F80 5000 0117 LDI:32  #0x50000117,R0
0004082C  C001           LDI:8   #0x00,R1
0004082E  1601           STB     R1,@R0          ; 0x50000117
00040830  9F80 5000 0217 LDI:32  #0x50000217,R0
00040836  CFF1           LDI:8   #0xFF,R1
00040838  1601           STB     R1,@R0          ; 0x50000217
0004083A  9F80 5000 0317 LDI:32  #0x50000317,R0
00040840  CFF1           LDI:8   #0xFF,R1
00040842  1601           STB     R1,@R0          ; 0x50000317
00040844  9F80 5000 0118 LDI:32  #0x50000118,R0
0004084A  C001           LDI:8   #0x00,R1
0004084C  1601           STB     R1,@R0          ; 0x50000118
0004084E  9F80 5000 0218 LDI:32  #0x50000218,R0
00040854  C3F1           LDI:8   #0x3F,R1
00040856  1601           STB     R1,@R0          ; 0x50000218
00040858  9F80 5000 0318 LDI:32  #0x50000318,R0
0004085E  C3F1           LDI:8   #0x3F,R1
00040860  1601           STB     R1,@R0          ; 0x50000318
00040862  9F80 5000 0119 LDI:32  #0x50000119,R0
00040868  C001           LDI:8   #0x00,R1
0004086A  1601           STB     R1,@R0          ; 0x50000119
0004086C  9F80 5000 0219 LDI:32  #0x50000219,R0
00040872  C791           LDI:8   #0x79,R1
00040874  1601           STB     R1,@R0          ; 0x50000219
00040876  9F80 5000 0319 LDI:32  #0x50000319,R0
0004087C  C001           LDI:8   #0x00,R1
0004087E  1601           STB     R1,@R0          ; 0x50000319
00040880  9F80 5000 011A LDI:32  #0x5000011A,R0
00040886  C001           LDI:8   #0x00,R1
00040888  1601           STB     R1,@R0          ; 0x5000011A
0004088A  9F80 5000 021A LDI:32  #0x5000021A,R0
00040890  C0F1           LDI:8   #0x0F,R1
```

[code] The surrounding init table (`0x405F6-0x4089C`) writes triples for each port: value byte `0x500001xx`, "config/direction" byte `0x500002xx`, and a third byte `0x500003xx`. Values decoded from the `LDI:8 #imm,R1` immediately preceding each `STB R1,@R0`:

| port byte | value written | config byte | config value | third byte | third value |
|---|---|---|---|---|---|
|`0x50000118`|`0x00`|`0x50000218`|`0x3F`|`0x50000318`|`0x3F`|
|`0x50000119`|`0x00`|`0x50000219`|`0x79`|`0x50000319`|`0x00`|
|`0x5000011A`|`0x00`|`0x5000021A`|`0x0F`|`0x5000031A`|`0x00`|
|`0x50000102`|`0x00`|`0x50000202`|`0xFC`|`0x50000302`|`0xC3`|

[code] Neighbouring examples: `0x50000117=0x00` / `0x50000217=0xFF` / `0x50000317=0xFF`; `0x5000011A=0x00` / `0x5000021A=0x0F` / `0x5000031A=0x00`. After the table, init continues at `0x4089E` with `LDI:20 #0x3E3,R0`, `LDI:8 #0x03,R1`, `STB R1,@R0` (`0x3E3`), then `0x408A6 LDI:32 #0x68000800,R0; LD @R0,R0`.

[emulator] `ExpeedPinIoListener.java` sets `PORT_VALUE_ADDRESS = 0x50000100`, `PORT_CONFIG_ADDRESS = 0x50000200`; `FrIoPort.setFunctionRegister()` uses **1 = output, 0 = input** (`setDirectionOutput(functionRegister)`, `setInputEnabled(~functionRegister)`), and re-applies the latched value. [doc claim] `INPUT-CONTROLS-MAP.md` line 86–87 calls `0x50000200–` "direction" and `0x50000300–` "per-pin enable"; `RESIDENT-CODE.md` line 39–40: "Bit 2 is an input if `0x50000219` is its direction register (value `0xF8` in resident, `0x79` in main; bit 2 is 0 in both)".

[code] + [emulator] **What bit 2 being an input would require of the direction register:** if `0x50000219` is the direction/function register with 1=output and 0=input (the emulator's model), then mask `0x04` being an input requires `(0x50000219 & 0x04) == 0`; the main init value `0x79` satisfies this (`0x79 = 0111 1001`, bits 1, 2, 7 = 0; bits 0, 3, 4, 5, 6 = 1). Mask `0x02` likewise has a 0 direction bit. [doc claim] The resident value `0xF8` also has bit 2 = 0. [code] No main code writes `0x50000219` other than `0x40874`. **[unknown]** Whether `0x50000219` really is the direction register on this D3200 (the emulator's port model is D5100-specific), whether 1=output on this chip, what `0x50000319` (per-pin enable, `0x00`) does, and what the hardware pin is: none of this is provable from main disassembly. [emulator] `ExpeedPinIoListener.NUM_PORT = 14` (D5100 specific), so port byte index `0x19` (=25) is **not** in the emulator's modelled port array; `onLoadData8`/`onStoreData8` return without effect for it.

## 6. (c) Who else touches `0x50000102` (bit 7) [code]

Context around `0x40628` / `0x40630`:

```
00040610  C021           LDI:8   #0x02,R1
00040612  1601           STB     R1,@R0          ; 0x50000101
00040614  9F80 5000 0201 LDI:32  #0x50000201,R0
0004061A  CFF1           LDI:8   #0xFF,R1
0004061C  1601           STB     R1,@R0          ; 0x50000201
0004061E  9F80 5000 0301 LDI:32  #0x50000301,R0
00040624  C031           LDI:8   #0x03,R1
00040626  1601           STB     R1,@R0          ; 0x50000301
00040628  9F80 5000 0102 LDI:32  #0x50000102,R0
0004062E  C001           LDI:8   #0x00,R1
00040630  1601           STB     R1,@R0          ; 0x50000102
00040632  9F80 5000 0202 LDI:32  #0x50000202,R0
00040638  CFC1           LDI:8   #0xFC,R1
0004063A  1601           STB     R1,@R0          ; 0x50000202
0004063C  9F80 5000 0302 LDI:32  #0x50000302,R0
00040642  CC31           LDI:8   #0xC3,R1
00040644  1601           STB     R1,@R0          ; 0x50000302
00040646  9F80 5000 0103 LDI:32  #0x50000103,R0
0004064C  C001           LDI:8   #0x00,R1
0004064E  1601           STB     R1,@R0          ; 0x50000103
00040650  9F80 5000 0203 LDI:32  #0x50000203,R0
```

[code] Decoded: `0x40628 LDI:32 #0x50000102,R0`; `0x4062E LDI:8 #0x00,R1`; `0x40630 STB R1,@R0  ; 0x50000102` (writes `0x00`). Neighbours: `0x40632 LDI:32 #0x50000202,R0`; `0x40638 LDI:8 #0xFC,R1`; `0x4063A STB R1,@R0  ; 0x50000202`; `0x4063C LDI:32 #0x50000302,R0`; `0x40642 LDI:8 #0xC3,R1`; `0x40644 STB R1,@R0  ; 0x50000302`. Before it: `0x40612 STB #0x02 → 0x50000101`, `0x4061C STB #0xFF → 0x50000201`, `0x40626 STB #0x03 → 0x50000301`; after it `0x4064E STB #0x00 → 0x50000103`, etc.

[code] **All other accesses to `0x50000102` in main: none proven.** Exactly one line mentions the literal (`0x40628`), exactly one resolved comment (`; 0x50000102` at `0x40630`), and no base+offset / halfword / word / `BORH`/`BANDH`/`BORL`/`BANDL` access resolves to it in either propagation pass. `0x169452 BORL #0x2,@R2` was checked and rejected (it addresses `0x50000101`, §2). [code] In particular there is no `BORH #0x8` (which would set `0x80`) or `BANDH #0x7` (clear `0x80`) resolving to `0x50000102`, although both opcodes occur on other port bytes (e.g. `0x5000010C`).

[code] If `0x50000202` is the direction register with 1=output ([emulator] model), `0xFC = 1111 1100` makes bits 2–7 outputs and bits 0–1 inputs; bit 7 (`0x80`) would therefore be an output. [emulator] `FrIoPort.setFunctionRegister` re-applies `valueLatch` to the port value. **[unknown]** what the output physically is; **[unknown]** whether the resident code's "copy bit 2 to bit 7 of `0x50000102`" ([doc claim], `RESIDENT-CODE.md` line 32) has any visible effect on this camera. [doc claim] `RESIDENT-CODE.md` line 97 says the LED is bit 7 of `0x5000010C` (a different byte) and "Which physical lamp this is: [unknown]".

## 7. (e) Emulator evidence and limits [emulator]

- `FrInstructionSet.java` (in `tools/nikon-firmware-tools/Java/Emulator/src/main/com/nikonhacker/disassembly/fr/`) defines `BTSTL #u4,@Ri` (`0x88xx`) as `byte & u4` → Z; `BTSTH` (`0x89xx`) as `byte & (u4<<4)`; `BORL` (`0x90xx`) `byte |= u4`; `BORH` (`0x91xx`) `byte |= u4<<4`; `BANDL` (`0x80xx`) `byte &= 0xF0+u4`; `BANDH` (`0x81xx`) `byte &= (u4<<4)+0x0F`. This is where the mask decoding in §1/§4/§5 comes from.
- Ran the existing harness `%USERPROFILE%\AppData\Local\Temp\opencode\BitOpHarness.class` (no file in the repo was created or changed; classpath = temp dir + `NikonEmulator.jar` + `commons-lang3-3.1.jar`). Output (synthetic single-instruction execution with `R0=0x50000119` and a mapped `FastMemory` page):
  - `BTSTL #0x2,@R0` on `0xA4` → `Z=1`; on `0xA0` → `Z=1`; `BTSTL #0x4,@R0` on `0xA4` → `Z=0`, on `0xA0` → `Z=1`. [emulator] This confirms that `BTSTL #0x2` tests `0x02` (clear in `0xA4`) and `BTSTL #0x4` tests `0x04` (set in `0xA4`).
  - `BORL #0x2` on `0xA0` → `0xA2`; `BORL #0x4` on `0xA0` → `0xA4`; `BORH #0x2` on `0xA0` → `0xA0` (0x20 already set); `BORH #0x4` on `0x00` → `0x40`; `BANDL #0x2` on `0xA7` → `0xA2`; `BANDH #0x2` on `0xA7` → `0x27`. [emulator] Confirms `BORH #0x2` operates on `0x20`, not `0x02`.
  - `BTSTH #0x2` on `0xA4` and `0x24` → `Z=0` in both (test mask `0x20`).
- **Limits:** [emulator] the harness executes isolated synthetic instructions on a plain `FastMemory` page; no camera peripherals, no `ExpeedPinIoListener`, no firmware execution, no timing. [emulator] `ExpeedPinIoListener` is D5100-specific (`NUM_PORT=14`), so port byte `0x19` is outside its modelled range; 16/32-bit port loads/stores are "not implemented" (warn only). [emulator] No emulator run of the resident code or of the main firmware's port logic was made here; therefore the emulator does **not** prove what pin drives the bit. [unknown] whether a full emulator run with a stubbed pin/port listener could settle the physical wiring — it can only settle software behaviour given an assumed pin model.

## 8. (f) Explicit unknowns and what would settle them

| unknown | what would settle it |
|---|---|
| Which control/signal drives `0x50000119` mask `0x04` (the doc's "bit 2") | [camera] A USB memory read of `0x50000118-0x5000011B` on the running stock camera while each control is held, including full shutter press, mode dial, lens release, combinations, and the value at power-on; first confirm the read command accepts I/O addresses. [doc claim] `RESIDENT-CODE.md` lines 126–127 lists exactly this; lines 137–139 report an incomplete pass in which only movie record changed the byte (`0xA4`→`0x24`, mask `0x80`) and bit `0x04` was never seen cleared. |
| Whether `0x50000119` `0x04` is really an input on this chip, and what `0x50000219`/`0x50000319` mean | A hardware register map / datasheet for the D3200's FR GPIO block, or a camera experiment that reads `0x50000219`/`0x50000319` and toggles the pin. [emulator] The available `FrIoPort` model is D5100-specific and does not cover port index `0x19`. |
| What the 12 `BTSTL #0x2` (mask `0x02`) gates actually control | [code] A full call-graph / task-level trace from each site (functions listed in §3) with the RAM flags at `0x9D25D210`, `0x9D263971`, `0x9D2645BB`, `0x9D2645BD`, `0x9D25CE84+offsets` resolved; [emulator] an emulator run with that RAM state. Nothing in main names a key, switch or card. |
| Whether the 12 rejected dispatcher cases (`0x123DE6` … `0x124402`) ever address `0x5000011A` | A path-sensitive emulator run of function `0x123D06` with its computed `JMP @R12` case dispatch, or manual reconstruction of the case table. |
| What `0x50000102` bit 7 physically is | A camera-level observation while that bit is driven, or hardware docs; no main code drives it. |
| What the `LSL2 #14`/`LSR2 #15` pair in `0x22CC84` isolates, and what the returned boolean controls | [emulator] run these two instructions on the emulator's FR CPU with representative bytes; [code] trace callers of `0x22CC84`. |
| Resident-code bit-test mask (i.e. which mask `RESIDENT-CODE.md` calls "bit 2") | A disassembly of the resident image `0xE0000-0xFFFFF` (not available in this study's sources); [code] the arithmetic `0xA4 & 0x04 = 0x04`, `0xA4 & 0x02 = 0` plus the doc's "bit 2 set" implies mask `0x04`, but that is a [doc claim] naming, not resident-code proof. |

## Summary (tagged)

[code] The main disassembly has 29 proven byte-wide accesses to the requested port bytes: 6 boot `STB` writes (`0x40630`, `0x4084C`, `0x40856`, `0x4086A`, `0x40874`, `0x40888`), 12 `BTSTL #0x2` reads on `0x50000119`, 2 full-byte `LDUB @(R13,R10)` reads (`0x22CC92`, `0x22CCA4`), 3 base+offset bit ops on `0x5000011A`, and 6 base+offset bit ops on `0x50000119` (`0x12F804`, `0x12F8A2`, `0x24D77A`, `0x24D7B2`, `0x24D7C2`, `0x456980`). No halfword/word access covers these bytes; no `0x5000011B` reference exists. [code] `0x50000102` has exactly one access: boot `STB #0x00`. [code] Boot writes `0x50000119=0x00`, `0x50000219=0x79`, `0x50000319=0x00`, `0x50000102=0x00`, `0x50000202=0xFC`, `0x50000302=0xC3`.

[emulator] `BTSTL #0x2` tests mask `0x02` (not `0x04`); `BORH #0x2` sets `0x20`; `BANDL #0xD` clears `0x02`; `BANDH #0xD` clears `0x20`; `BEQ`/`BNE` follow Z. Harness runs confirm this on `0xA4`/`0xA0`. [code] No proven single-bit write changes `0x02` or `0x04` on `0x50000119` (the boot `STB 0x00` clears the whole byte once); only `0x01` and `0x20` are toggled. [code] Each `BTSTL #0x2` gates loops/condition chains with RAM flags and delay calls; a set `0x02` bit always routes to an exit/skip path.

[doc claim] `RESIDENT-CODE.md` calls the card-recovery gate "bit 2", and `0xA4` has bit `0x04` set; `INPUT-CONTROLS-MAP.md` calls the `BTSTL #0x2` target "bit 1". [camera] Camera watch: `0xA4` with nothing held; movie record changes `0x80`; `0x04` never seen cleared.

[unknown] Which control drives `0x04`; what any of these bits physically are; what the dispatcher cases address; what the `0x02` gates control; what `0x50000102` bit 7 is. settle by USB I/O reads over all controls, a resident-code disassembly, path-sensitive emulator runs and hardware docs.

# Recovery, explored deeper (2026-12-27)

Merged result of four parallel read-only studies for the "explore recovery deeper" request:
`docs/recovery-deep-study/1-emulator-decisions.md` (agent A),
`2-no-card-error.md` (agent B), `3-other-loader-entries.md` (agent C),
`4-buttonless-recovery.md` (agent D). Every headline claim below was re-checked by
the parent against the disassembly, the binary bytes and/or a re-run of the agent's
emulator harness before being merged. Corrections, including two retractions of the
parent's own interim claims, are in §5.

**Rule used throughout:** do not guess and do not assume. A claim is proven only by
disassembly/bytes (`[code]`) or an emulator run (`[emulator]`); otherwise it is
`[unknown]` with a statement of what would settle it. `[camera]` = quoted camera
observation, `[doc claim]` = quoted project note (not code proof). Computed calls
are not proof of absence. `[emulator]`/`[inference]` is never promoted to `[camera]`.

**Limits:** read-only. No USB, no SD card, no firmware build, no flash, no commit or
push. All new Java harnesses were compiled/run only under
`%USERPROFILE%\AppData\Local\Temp\opencode\`; new repo files are only this document
and the four study files. `firmware/recovery/` and its `.gitignore` line were added by Claude Code, not by an agent (correction to section 5.4). No camera test was performed.

**Sources:** `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`,
`docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`,
`docs/recovery-pin-study/*.md`; loader bytes/disassembly at
`%USERPROFILE%\AppData\Local\Temp\claude\s\229644826003\scratchpad\res\`
(`resident.bin` 131,072 B at `0xE0000`, `resident.asm` `0xE0000`–`0xFFFFF`,
`ramcode.bin` 43,272 B at `0x800813D0`, `ramcode.asm` `0x800813D0`–`0x8008BCD7`,
`ramdata.bin` 1,320 B at `0x8008BCD8`); main disassembly
`%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`; decoded stock image
`%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`
(`mem = image_offset + 0x40000`); emulator Java sources/classes under
`tools/nikon-firmware-tools/Java/Emulator/`.

## 0. Bottom line

- `[code]`+`[emulator]` The reset decision `0xE026A`–`0xE029E` depends only on bit 2
  (`0x04`) of `0x50000119` and on `[0xDFFFC]`; all four combinations were run on real
  resident bytes in the emulator (§1.1). `[code]` No static checksum/CRC/signature
  check of the main program was found in that path (computed calls not excluded).
- `[code]`+`[emulator]` The card task `0x8008146A` was run with 13 documented stubs
  through every requested case: no card (3 synthetic errors), no matching file,
  three wrong-size R830 sizes, right-size R830 (stopped before any erase/write),
  wrong-size L830 (§1.2). `[emulator]` A wrong-size R830 reaches **no** erase or
  write routine entry on the executed path, on the retry paths (never entered), the
  error paths, the LED paths or via `0x80081944` (§1.3, with `[code]` call-graph proof).
- `[code]`+`[unknown]` What error a no-card mount actually returns is **not provable**
  here: the hardware value of `0x64000024` bits 16/18, `0x8009551F` and the SD
  response registers at power-on with no card was not measured. The static driver
  chain and all 28 `0x8000....` error constants are proven (§2).
- `[code]` **Proven other entry paths into the loader: none.** Exceptions, traps,
  vectors, watchdog, main-program software resets, serial commands and PTP/USB
  service commands were examined; every negative is "no static reference found
  (computed call not excluded)" (§3).
- `[unknown]` "Recovery without a button" as an answer. Code-proven candidate
  mechanisms exist but their end-to-end behaviour on the camera is unproven; each
  has an explicit risk and settling trace (§4).
- `[emulator]` All emulator results are facts about the stock bytes under synthetic
  state, not camera behaviour. The emulator has no kernel (REALOS/µITRON), no DMA,
  no external interrupts, no real flash/SD, no I/O-port model and no kernel boot
  (§6).

---

## 1. The loader's decision, run in the emulator (item 1)

### 1.1 The four reset decisions `[emulator]` + `[code]`

Harness `agentA-recovery/AgentA_RecoveryDecisions.java` (re-run by the parent),
real `resident.bin` loaded at `0xE0000`, start PC `0xE026A`, stop-before set
`{0x40000, 0xE02A0}`. `[emulator]` The port byte `0x50000119` is a **synthetic
memory-mapped byte** in plain RAM: this proves instruction semantics and branch
selection only, not what the hardware port returns. `[code]` Verbatim decision block
`resident.asm`: `0xE0270 LDUB @R1,R0` (`R1=0x50000119`), `0xE0274 AND R1,R0`
(`R1=0x04`), `0xE0276 LSL #5,R0`, `0xE027E STB R0,@R1` (`0x50000102`),
`0xE028A AND R1,R0`, `0xE028C BEQ 0xE02A0`, `0xE028E LDI:20 #0xDFFFC,R0`,
`0xE0292 LD @R0,R1`, `0xE0294 LDI:32 #0xFFFFFFFF,R0`, `0xE029A CMP R0,R1`,
`0xE029C BEQ 0xE02A0`, `0xE029E JMP @R1`.

| `[emulator]` port byte | `[emulator]` `[0xDFFFC]` | `[emulator]` branch proven taken | `[emulator]` final PC / `0x50000102` |
|---|---|---|---|
| `0xA0` (bit2=0) | `0x00040000` | `0xE028C BEQ 0xE02A0` taken; `0xE028E`–`0xE029E` absent from trace | `0xE02A0` / `0x00` |
| `0xA4` (bit2=1) | `0x00040000` | `0xE028C BEQ` not taken; `0xE029C BEQ` not taken; `0xE029E JMP @R1` taken | `0x40000` / `0x80` |
| `0xA4` (bit2=1) | `0xFFFFFFFF` (blank) | `0xE029C BEQ 0xE02A0` taken; `0xE029E` absent | `0xE02A0` / `0x80` |
| `0xA0` (bit2=0) | `0xFFFFFFFF` (blank) | `0xE028C BEQ 0xE02A0` taken; `[0xDFFFC]` never read | `0xE02A0` / `0x00` |

`[emulator]` 12 executed instructions in cases 1 and 4, 17 in case 3, 18 in case 2
(`getTotalCycles()` used to exclude multi-cycle skip ticks); no erase/write entered
(there is no erase/write in the block). `[code]` `0xFFFFC` = `0x000E0000` in
`resident.bin`; `[code]` `[0xDFFFC]` = `0x00040000` in the decoded stock image.
`[emulator]` An independent harness `ResetBranchProof.java` (agent D) produced the
same four destinations on real resident bytes.

`[code]` `0xE02A0` → copy blocks `0xE0AEA`–`0xE0BEA` (ramcode to `0x800813D0`,
ramdata to `0x8008BCD8`, kernel to `0x80080000`/`0x800800E0`, vectors
`0xFFC00`→`0x8008C200`) → `0xE0BF2 MOV R0,TBR` → `0xE0BFA JMP 0x800802EE`
(REALOS). `[code]` Three tasks: `0x800813D0` (card/flash), `0x80081968` (LED),
`0x80082898` (serial).

### 1.2 Card-task cases with the kernel/card driver stubbed `[emulator]`

`[emulator]` All cases ran the **real** card task from `0x8008146A` on real
`ramcode.bin`/`ramdata.bin`, with `SP=SSP=0x9D390000`, `RP=STOP=0x9D380020`,
`TBR=0x8008C200`, `[0xDFFFC]=0x00040000`, mapped/zeroed pages, filename bytes at
`0x8020003C` and a synthetic file-size word at `0x80200050` (`= 0x8020003C+0x14`,
read by real `0x800815A2 LD @(R13,R0),R0` with `R13=0x14`).

**Exactly what was stubbed** `[emulator]` (13 entries; each replaced by
`LDI:32 #imm,R4` + `RET`, with `imm` from a per-case script of successive R4 return
values): `0x80081E7C`, `0x80082026`, `0x800895C0`, `0x8008B3AA`, `0x8008B48C`,
`0x8008963A`, `0x800820A4`, `0x80089198`, `0x800893E4`, `0x8008955C`,
`0x800889F4`, `0x80088AFE`, `0x80088BAA`. `[emulator]` `0x80088AFE` (FAT read)
also wrote a synthetic "bytes read" out-param. `[emulator]` `0x8008BC98` (strcpy)
was **not** stubbed: its real instructions ran. `[emulator]` `INT #0x40` was
stubbed without patching code: `TBR=0x8008C200`, vector word at `0x8008C4FC`
seeded `0x8008C500`, and `0x8008C500` holds `9730` (`RETI`) — a no-side-effect
syscall, not REALOS. `[code]` The stub entries are callees at `0x8008148E`,
`0x800814A2`/`0x80081512`, `0x800814BE`/`0x80081526`, `0x800814D0`/`0x80081540`,
`0x800814E6`, `0x800814EE`, `0x800814FE`, `0x80081878`, `0x8008188E`,
`0x8008189C`/`0x8008191C`, `0x800815EC`/`0x80081796`, `0x8008161E`/`0x800817C0`,
`0x8008162A`/`0x800817CC` respectively.

`[emulator]` **Proof the stubs cannot bypass the size check** (agent A §2.2,
re-checked): no stub entry lies in `0x8008158A`–`0x8008173A` (R830 flash routine)
or `0x8008173C`–`0x80081860` (L830 flash routine); the only code bytes written by
the harness are the 13 stub sites, the `RETI` stub and the STOP self-branch; the
size-check PCs appear in the traces and their operand comes from seeded memory,
not from a stub return value. `[unknown]` Whether a computed call or unmodelled
kernel path could reach the flash routines by another route; settle with a
kernel-capable emulator.

`[emulator]` Results (re-run by parent):

| case | seed / stub override | final PC / stop reason | erase/write entered |
|---|---|---|---|
| no card A (`NOCARD_INIT_ERR`) | `0x80082026` → `0x80001006` | `0x8008192E` / `STOP_BEFORE` (jump-to-main trampoline) | no |
| no card B (`NOCARD_MOUNT_ERR`) | `0x8008B3AA` → `0x80001006` twice | returns to STOP without `0x80081944` | no |
| no card C (`NOCARD_MOUNT_OTHER`) | `0x8008B3AA` → `0x80001005`, directory ends | `0x8008192E` / `STOP_BEFORE` | no |
| no matching file (`NO_MATCH`) | mount `0`, `0x800893E4` = `1/1` | `0x8008192E` / `STOP_BEFORE`, `R4=0x40000` | no |
| wrong-size R830 `0xC7FFFE`, `0`, `0xC80001` | filename `R8301234.BIN` | 553 instructions (154 distinct PCs), `BREAKCONDITION pc=0x9D380020` | no |
| right-size R830 `0xC80000` | bytes-read out-param `0xC80000` | `STOP_BEFORE 0x80081C04`, `R4=0xC0000`, `R5=0x20000`, `R12=0x80081C04`, `RP=0x8008167C`, 704 instructions | no |
| wrong-size L830 (`0xC80000`) | `0x800893E4` = `1/0`, filename `L8301234.BIN` | 590 instructions, `BREAKCONDITION pc=0x9D380020` | no |

`[emulator]` In every case `[0x5000010C]` ended `0x00`; with
`[0xDFFFC]=0x00040000`, `0x80081944` reached `0x80081960 CALL 0x8008192E` with
`R4=0x40000` and stopped — `0x8008193A JMP @R4` never executed. `[emulator]`
Isolated runs also proved: name matcher `0x80081862` (`?` wildcard, upper-case,
root pattern strings `0x8008BCF4` / `0x8008BCE4`), only `0xC80000` passes
`0x8008158A`, only `0x20000` passes `0x8008173C`, and the exact mount-error
branches for synthetic errors. `[unknown]` Full REALOS kernel cannot run here
(no µITRON, no `INT #0x40` implementation, no DMA, no real SD/flash).

### 1.3 CRITICAL: wrong-size R830 reaches no erase or write call

`[emulator]` Executed path (553 instructions) of the `WRONG_R830` run: name match
returns 1 (`0x80081914`–`0x80081920`); `0x80081562 BEQ` not taken;
`0x80081566 CALL 0x8008158A`; real size check
`0x800815A4 LDI:32 #0xC80000,R1`, `0x800815AA CMP R1,R0`,
`0x800815AC BEQ 0x800815B8` **not taken**; `0x800815AE LDI:8 #0,R4`,
`0x800815B0 LDI:32 #0x80081732,R12`, `0x800815B6 JMP @R12` → `0x80081732`
(`LEAVE`/`RET` epilogue) → `0x80081568` → `0x80081588 RET`. No L830 search, no
`0x80081944` call, LED on/off at `0x800814B6` and `0x80081554`; the run ended at
the STOP trampoline. `[emulator]` Three wrong sizes (`0`, `0xC7FFFE`, `0xC80001`)
and the isolated size matrix gave the same result.

`[code]` **Static call-graph proof of the same negative** (all `CALL`/`JMP @R` in
`0x8008158A`–`0x8008173A`, verified on `ramcode.asm`):

- Wrong-size exit `0x800815B6 JMP @R12 ; 0x80081732` and read-length failure exit
  `0x800815FE JMP @R12 ; 0x80081732` both land in an epilogue
  `0x80081732`–`0x8008173A` that contains **no** `CALL`/`JMP`.
- The only calls in the routine are `0x800815CA`/`0x800815DA` (`0x8008BC98`,
  strcpy), `0x800815EC` (`0x800889F4`, file open), `0x8008161E` (`0x80088AFE`,
  read), `0x8008162A` (`0x80088BAA`, close), and the five erase/write range calls
  `0x8008167A`, `0x80081694`, `0x800816B2` (`0x80081C04`) /
  `0x800816E4`, `0x80081704` (`0x80081C5E`).
- `[code]` The erase/write calls are reachable only after `0x800815AC BEQ` is
  taken, then the read-length check `0x8008163C`–`0x80081644` and the LED/status
  writes; the first erase call `0x8008167A` is downstream of the success branch.
- `[code]` The 3-attempt retry loop `0x8008165A`, `0x8008171A`–`0x80081724`
  (`BGT 0x80081660`) is **inside** the post-size-check region; a wrong-size file
  never enters it. `[emulator]` The wrong-size trace contains none of its PCs.
- `[code]` `0x80081944` (reached only when no R830/L830 name matched, at
  `0x8008157E`) reads `[0xDFFFC]` and either returns (blank) or calls
  `0x8008192E` → `0x8008193A JMP @R4`; no flash call. `[code]` Static callers of
  the flash routines are confined to the card-task chain (complete `CALL` census):
  `0x80081C04` at `0x8008167A`, `0x80081694`, `0x800816B2`, `0x80081E56`;
  `0x80081C5E` at `0x800816E4`, `0x80081704`, `0x80081E72`; `0x80081D46` at
  `0x80081C2C`; `0x80081D02` at `0x80081C3A`; `0x80081D96` at `0x80081C82`;
  `0x80081CC0` at `0x80081CAA`; `0x80081E34` at `0x80081CB0`, `0x80081D8A`,
  `0x80081DD6`; `0x80081E46` at `0x8008180A`; `0x80081E60` at `0x8008182A`.
- `[unknown]` A computed call or an unmodelled kernel path reaching the flash
  routines by another route cannot be excluded; settle with a full
  kernel-capable emulator with watchpoints on `CALL @Rn`/`JMP @Rn`.

### 1.4 Right-size R830: stopped before every erase/write `[emulator]`

`[emulator]` `stopBefore` = `{0x9D380020` (STOP), `0x8008192E` (jump-to-main
trampoline)} plus nine flash-path routine entries: `0x80081C04`, `0x80081C5E`,
`0x80081D46`, `0x80081D02`, `0x80081D96`, `0x80081CC0`, `0x80081E34`,
`0x80081E46`, `0x80081E60`. `[emulator]` Exactly one was reached: `0x80081C04`
via `0x8008167A CALL @R12`; stop reason `STOP_BEFORE 0x80081C04`; last executed
PCs `0x80081670, 0x80081674, 0x8008167A`; report line
`erase/write routine entry EXECUTED: false`. `[emulator]` No byte of any of the
nine routines was replaced by a stub, and none of the 13 stub ranges overlaps the
card-task, R830, L830, name-match, jump or ramdata regions. `[code]` Roles:
`0x80081C04` erase-range loop; `0x80081C5E` write/program-range routine;
`0x80081D46` sector-erase command (unlock `0x40AAA`/`0x40554`, `STH #0x30,@R0`,
poll `0x80081DE2`); `0x80081D02` blank check (all halfwords `0xFFFF`);
`0x80081D96` halfword program (unlock `0xAA/0x55/0xA0`, `0x80081DC6 STH R0,@R1`);
`0x80081CC0` post-write verify; `0x80081E34` flash reset/read-mode
(`0x80081E3C LDI:8 #0xF0,R1`, `0x80081E3E STH R1,@0x40AAA`); `0x80081E46`
L830 erase wrapper (`R4=0xE0000`, `R5=0x20000`); `0x80081E60` L830 write
wrapper. `[emulator]` The isolated L830 passing-size run stopped before
`0x80081E46`, also with no erase/write executed. `[emulator]` Additional low-level
routine `0x80081DE2` (flash-status poll) was not in the stop-before set and was not
reached.

### 1.5 Code-proven argument arithmetic for the R830 chain `[code]`

Full unfiltered `ramcode.asm` block `0x8008158A`–`0x8008173A` (this is the block
that settled the §5.1 retraction):

- Size check: `0x800815A4 LDI:32 #0xC80000,R1`, `0x800815AA CMP R1,R0`,
  `0x800815AC BEQ 0x800815B8` (`0x8008159E LD @(R14,0x10),R0` and
  `0x800815A2 LD @(R13,R0),R0`, `R13=0x14`, read the size word).
- Read into `0x80800000`, length `0xC80000` (`0x80081608`, `0x8008160E`,
  `0x8008161E CALL @R12 ; 0x80088AFE`); read-length check `0x8008163C`–`0x80081644`
  compares against `0xC80000`.
- Erase 1: `0x80081660 LDI:20 #0x40000,R4`, `0x80081664 LDI:20 #0xA0000,R12`,
  `0x80081668 ADD R12,R4` (→ `0xE0000`), `0x8008166A LDI:20 #0x20000,R0`,
  **`0x8008166E SUB R0,R4` (→ `0xC0000`)**, `0x80081670 LDI:20 #0x20000,R5`,
  `0x8008167A CALL @R12 ; 0x80081C04`. `[emulator]` Measured at stop:
  `R4=0xC0000`, `R5=0x20000`, so one sector `0xC0000`–`0xDFFFF`.
- Erase 2: `0x80081686 R4=0x40000`, `0x8008168A R5=0x80000` → 4 sectors
  `0x40000, 0x60000, 0x80000, 0xA0000` (`0x40000`–`0xBFFFF`).
- Erase 3: `0x800816A0 R4=0x100000`, `0x800816A6 R5=0xBC0000` → 94 sectors,
  `0x100000`–`0xCBFFFF`.
- Write 1: `0x800816BE R4=0x100000`, `0x800816C4 R5=0x80800000`,
  `0x800816CA R12=0x100000`, `0x800816D0 ADD R12,R5`,
  `0x800816D2 LDI:20 #0x40000,R0`, **`0x800816D6 SUB R0,R5`
  (→ `0x808C0000`)**, `0x800816D8 R6=0xBC0000`, `0x800816E4 CALL @R12 ;
  0x80081C5E`.
- Write 2: `0x800816F0 R4=0x40000`, `0x800816F4 R5=0x80800000`,
  `0x800816FA R6=0xA0000`, `0x80081704 CALL @R12 ; 0x80081C5E`.
- `[code]` `0x80081C04` aligns the start with `AND #0xFFFE0000` (clears bit 16),
  sets `end = start + length` (`0x80081C12 ADD R1,R0`), steps `0x20000`, calls
  `0x80081D46` (erase) then `0x80081D02` (blank check) per sector. `[code]` The
  three retry attempts come from `0x8008165A`/`0x80081720` (`LDI:8 #3` stored to
  `[R14-8]`, decremented at `0x8008171C`).
- `[code]` `[0xDFFFC]` lies in the first erase (`0xC0000`–`0xDFFFF`) and in the
  **last** write (`0x40000`–`0xDFFFF`); main updater `0x456504`–`0x45651E`
  computes `R4 = 0x40000 + 0xA0000 - 0x10000 = 0xD0000`, `R5=0x10000` for its
  first erase, and `0x4565EC`–`0x4565FA` writes `0x40000` len `0xA0000` from
  `0x90000000` last. `[code]` No confirmation, no battery check, no second key and
  no content check besides the size and read-length comparisons; `0xCC0000` and
  above (settings) outside all ranges.

---

## 2. The card-mount error with no card (item 2)

### 2.1 Static driver chain `[code]` (+ `[emulator]` for branch PCs)

From `0x8008146A`: `0x80081E7C` (driver registration, called `0x8008148E`) →
`0x80082026` (driver open, computed call to `0x80082290`, called `0x800814A2` and
again at `0x80081512`) → `0x800895C0` (FS init, `0x800814BE`/`0x80081526`) →
`0x8008B3AA` (mount `"A:"`, `0x800814D0`/`0x80081540`) → `0x8008B08A`,
`0x8008B186`, `0x8008B008`. `[code]` The task's comparisons are
`0x800814A4 CMP #0,R4` (driver open), `0x800814D6 CMP #0,R0` (first mount),
`0x80081516 LDI:32 #0x80001006,R1` + `0x8008151C CMP R1,R0`,
`0x80081546 CMP #0,R0` (retry mount). `[code]` On any error the common calls are
`0x8008B48C` (unmount), `0x8008963A` (FS shutdown), `0x800820A4` (driver close),
`0x80082026` (driver reopen); `0x8008152E` writes `0x0B` to `[handle+0x0C]` on the
retry path. `[emulator]` Synthetic-error runs of the real routines proved the exact
branch PCs: `0x80081520` vs `0x80081552`, `0x8008154A` vs `0x80081552`,
`0x800814A8` vs `0x800814B2`.

### 2.2 All mount error codes the task handles `[code]`

`[code]` The task distinguishes only **zero**, **`0x80001006`** and **any other
nonzero value** (28 distinct `LDI:32 #0x8000....` constants in `ramcode.asm`;
verified census): `0x80000000`, `0x80000002`, `0x80000010`, `0x80000030`,
`0x80000061`, `0x80000111`, `0x80000900`, `0x80000901`, `0x80000903`,
`0x80000904`, `0x80001000`, `0x80001001`, `0x80001003`, `0x80001004`,
`0x80001005`, `0x80001006`, `0x80002000`, `0x80002001`, `0x80002010`,
`0x80002011`, `0x80005000`, `0x80005001`, `0x80005010`, `0x80005011`,
`0x80005012`, `0x80005013`, `0x80005014`, `0x80006100`.

| mount result | `[code]` what happens |
|---|---|
| `0` from first mount (`0x800814D8 BEQ 0x80081552`) | file search: `CALL 0x80081862` for `R830????.BIN` → `CALL 0x8008158A` if found; else `L830????.BIN` → `CALL 0x8008173C`; else `CALL 0x80081944` |
| `0x80001006` from first mount (`0x8008151E BNE` not taken) | one retry (calls above); a failed retry returns at `0x80081582` **without** calling `0x80081944` |
| any other nonzero first-mount error (`0x8008151E BNE 0x80081552`) | the four common calls, then file search as above, ending in `CALL 0x80081944` if no match |
| `0` from retry mount (`0x80081548 BEQ 0x80081552`) | file search → flash or `CALL 0x80081944` |
| nonzero from retry mount (`0x8008154A`) | LED off, `R4=0`, `BRA 0x80081582` → `RET` back to `0x800813E8` in T1 |

`[code]` A nonzero driver-open result at `0x800814A6` calls `0x80081944` directly
(no mount, no file search). `[code]` `0x80081944` reads `[0xDFFFC]` at
`0x80081948`–`0x8008194C`; blank (`0xFFFFFFFF`, `0x80081952 CMP2 #-1`) just
returns; otherwise `ANDCCR #0xEF`, `LD @(R14,-4),R4`, `CALL 0x8008192E` →
`0x8008193A JMP @R4` with PS=0. `[code]` `0x80001006` is produced by **ten**
BPB/volume-validation sites (`0x8008ABFA`, `0x8008AC46`, `0x8008ADBE`,
`0x8008ADF6`, `0x8008B32A`, `0x8008B33E`, `0x8008B34E`, `0x8008B35E`,
`0x8008B36E`, `0x8008B37E`); the eleventh occurrence `0x80081516` is the card
task's compare constant. `[code]` Driver-level error values include
`0xFFFFFCD1`, `0xFFFFFCCF`, `0xFFFFFCCE`, `0xFFFFFCC2`, `0xFFFFFC18`,
`0xFFF20001`/`0xFFF20003`/`0xFFF20009`, mapped by FS wrappers to `0x80005011`
etc. `[emulator]` A stubbed computed device-read at `0x8008BA8E` mapping
`0xFFFFFC18`/`0xFFFFFCCE` → `0x80005011` was proven with explicitly stated stubs.

### 2.3 Where no-card is detected `[code]` + `[emulator]` + `[unknown]`

`[code]` The driver reads SD-host register `0x64000024` bit 16 at `0x800825B4`
(`0x800825B8 LDI:32 #0x64000024,R12`, `0x800825BE LD @R12,R0`,
`0x800825C0 LSL #15,R0`, `0x800825C2 LSR2 #15,R0`) and bit 18 at `0x80084A9C`,
status `0x8009551F` bits 0/6, `[handle+0x14]`, SD response timeouts and the
`0x55AA` MBR signature; SD commands CMD2, CMD8, CMD18, CMD55, ACMD41, ACMD51 are
encoded in the `0x64000000` driver. `[emulator]` The bit-16 extraction was run
on synthetic register values: `[0x64000024]=0x00010000` → `R4=1`,
`0x00000000`/`0x00040000` → `R4=0`. `[unknown]` The polarity/meaning of those
bits on the real hardware, and which error value a no-card power-on actually
returns, were not measured. `[camera]` Quoted fact only: holding all listed
controls at a no-card power-on "did not leave the camera dead"; **no error code is
inferred from that**.

### 2.4 `[unknown]` and what would settle it

| unknown | what would settle it (none performed here) |
|---|---|
| Which error no card actually gives (hence which of no-card variants A/B/C is the camera's case) | `[camera]` a USB read of the mount error state with no card (ask first); `[emulator]` an SD-host-capable kernel emulator with measured `0x64000024`/SD response values |
| What `0x80081862` returns when the FS was shut down by `0x8008963A` on the "other nonzero" path | full run with stubbed FS state and SD host; resolving computed targets `0x8008B5B6`/`0x80089198`/`0x800893E4` |
| Whether `[0xDFFFC]` is blank in the no-card power-on case | `[camera]` USB read; `[emulator]` flash model |
| Whether computed calls in the mount driver reach other error producers | control-flow reconstruction or kernel-capable emulator with watchpoints |

---

## 3. Every other way to reach the loader (item 3)

### 3.1 Vector tables `[code]` + `[emulator]`

`[code]` Resident table `0xFFC00`–`0xFFFFF` = 256 big-endian words: 244 copies of
`0x800800F4` (default → endless `0x5000010C` toggle at `0x80087DA2`), 3 copies of
`0x800802E2`, 8 other singleton RAM/kernel shim values, and one non-RAM word
`0xFFFFC = 0x000E0000`. That is 11 distinct values total (§5.3). `[code]` The table
is copied to `0x8008C200`; `0xFFFFC`→`0x8008C5FC`. `[emulator]` Re-run of
`AgentC_VectorFetch.java` using the project's own
`FrInterruptController.processInterrupt`: with `TBR=0x8008C200`, INT#0 →
`0xE0000`; INT#1/100/255 → `0x800800F4`; INT#7/8/14 → `0x800802E2`;
INT#20 → `0x80083550`; INT#24 → `0x80087D68`; INT#27 → `0x8008345A`;
INT#45 → `0x80081BC0`; INT#46 → `0x80081BE2`; INT#60 → `0x8008427E`;
INT#63 → `0x80080820`; INT#64 → `0x80080264`. `[code]` `INT #0x40` uses
`TBR+0x3FC-imm*4`.

`[code]` Main table `0xDFC00`–`0xDFFFF` = 256 words, 51 distinct targets, all
`0x40000`–`0x4370A`, 204 defaults to `0x40B4C`; `[0xDFFFC]=0x00040000`.
`[emulator]` With `TBR=0xDFC00`: INT#0 → `0x40000`, INT#64 → `0x40CBC`,
INT#100/255 → `0x40B4C`, INT#7/8/14 → `0x40D3A`, INT#63 → `0x41386`.
`[code]` No resident or main vector word lands in `0xE0000`–`0xFFFFF`, in the copy
blocks `0xE0AEA`–`0xE0BEA`, or on `0x800813D0` (except `0xFFFFC`). `[code]`
"Proven mechanism, not a proven path": the resident INT#0 word makes a vector
fetch with `n=0` set PC to `0xE0000`, but there is no `INT #0` instruction in
main, resident or ramcode, and the emulator's `FrInterruptController.request()`
rejects interrupt number 0. `[code]` No static reference found (computed call not
excluded).

### 3.2 Watchdog, reset sources, main vectors `[code]` + `[unknown]`

`[code]` Main watchdog default `0x40B4C`→`0x40AD6` loops forever toggling
`0x5000010C`; resident's default `0x800800F4`→`0x80087DA2` also loops forever.
`[code]` No `RESET` mnemonic occurs in the main disassembly; 0 static `JMP`/`CALL`
to `0xE0000` were found. `[code]` Main at `0x4086A` does write
`STB R1(=0),@0x50000119` during boot, and `0x4086C`–`0x40874` sets
`0x50000219=0x79` (bit 2 = 0 = input in the D5100-specific emulator model); the
effect of that write on the input level is `[unknown]`, and it happens after the
reset decision, so no software control of the reset gate from main is proven.
`[unknown]` FR/Expeed hardware reset sources, whether a watchdog timeout gives a
fallback into the loader, whether `0x5000010C` is a watchdog kick or an LED line,
and the meaning of the 37 port addresses written by main; settle with the SoC
hardware manual, a D3200 port/reset model, and runtime observation.

### 3.3 Main-program software actions and computed calls `[code]`

`[code]` Static call-graph census over all 1,132,808 lines of the main
disassembly: 63,957 resolved `@R` flow ops (54,301 `CALL`, 9,656 `JMP`),
11,022 distinct resolved targets; exactly **263 `CALL` sites** (min `0xAB246`,
max `0xB13D6`) with a target in `0xE0000`–`0xFFFFF`, **43 distinct targets**,
and **0 `JMP` sites** with such a target. `[code]` Rechecked classification of
the 43 against `resident.bin`: 15 blank flash, 28 non-blank (3 in the ramdata
image, 7 not instruction starts); none is the loader or a copy block. `[code]`
The full census is in `docs/recovery-deep-study/3-other-loader-entries.md` §(g).
`[unknown]` Whether any of these targets is real code that ever runs; computed
calls are not proof of absence. `[code]` Three "reset/power-off/wait" routines
`0x4563F0`, `0x456430`, `0x456958` and three odd `INT` byte patterns
(`0xB1412`, `0x36E448`, `0x36DD6C`) were found but not proven to reset the CPU.
`[unknown]` The main program's RAM vector table `0x9D295554`–`0x9D295954`;
settle by runtime memory read or emulator run of `0x1C8C96`.

### 3.4 Serial and PTP/USB service commands `[code]`

`[code]` Serial task `0x80082898`, peripheral at `0xB0`, handshake on
`0x50000107`/`0x5000010C`: command numbers 1 and 2 (below 3), a 16-byte record
table at `0x8008BDAC`, one-byte checksum `0xFF - sum` proven at
`0x80082D16`–`0x80082D1E` (`LDI:8 #0xFF,R2`, `MOV R2,R12`, `SUB R1,R12`,
`STB R1,@(R13,R9)`), writes of ≤3 bytes to `0x8008BE00` or ≤8 bytes to
`0x802000C0`, and an **empty** record handler `0x800835C6` (verified verbatim:
`ST RP`, `ENTER`, `LEAVE`, `LD @R15+,RP`, `RET`). `[code]` Its static call graph
reaches 273 instructions and zero card/flash code.

`[code]` PTP/USB service command table `0x356968`–`0x356FE3`: 83 × 20-byte
records (opcode in the high halfword, check, flag, two handlers); verified
byte-decode of `0xFC01 → 0x206A2A`, `0xFC02 → 0x206AFA`,
`0xFC32 → 0x20736A`, `0xFE34 → 0x20ADEA`. `[code]` `0xFC01` calls `0x195D5A`
(settings reload); no reset proven. `[code]` The 83 handlers contain zero
resident-range constants, unusual `INT`s or static jumps to resident.
`[unknown]` Whether an unnamed PTP handler resets the CPU or starts resident code
via a computed call or hardware effect; settle by classifying the 49 unnamed
handlers plus transitive computed callees, or PTP packet emulation.

### 3.5 Proven other entry paths

**Empty list** `[code]`+`[emulator]`. No exception, trap, interrupt, watchdog path,
main-program software action, serial command or PTP command was proven to reach
the resident loader by any route other than bit 2 of `0x50000119` at reset or a
blank `[0xDFFFC]`. Every negative is "no static reference found (computed call
not excluded)"; hardware-driven vector fetches are not excluded. `[unknown]` list
and settling tests are in `docs/recovery-deep-study/3-other-loader-entries.md`
§(g) and summarised above.

---

## 4. Recovery without a button (item 4)

### 4.1 Candidates — only what the code proves, with the risk of each

| candidate | `[code]`/`[emulator]`/`[camera]` proof | what must hold on the camera | risk |
|---|---|---|---|
| (i) Leave `[0xDFFFC]` blank so resident stays in control | `[code]` reset `0xE028E`–`0xE029C`; `[code]` main updater first erase `0x456504`–`0x45651E` covers `0xDFFFC`'s sector, last write `0x4565EC`–`0x4565FA`; `[code]` R830 first erase `0x80081660`–`0x8008167A` covers `0xC0000`–`0xDFFFF`, last write `0x800816F0`–`0x80081704`; `[emulator]` four reset cases | a power loss inside those erase/write windows, leaving `0xFFFFFFFF` | **power-loss window**; `[unknown]` flash state after a power cut at each step (needs a flash model); `[camera]` test carries flash risk, not performed |
| (ii) Card with `R830????.BIN` at a normal power-on | `[code]` `0xE026A`–`0xE029E` contains no card access; `[code]` card task only runs after `0xE02A0` → `JMP 0x800802EE` | bit 2 = 0 at power-on or `[0xDFFFC]` blank | `[code]` no effect on the fast path; `[unknown]` the power-on value of bit 2 |
| (iii) Mount-error paths other than `0x80001006` | `[code]` `0x8008151E BNE 0x80081552` continues to file search; `[code]` `0x800814AC CALL 0x80081944` after driver-open failure; `[emulator]` synthetic-error branch PCs | the loader already entered (see §0) | `[code]` a non-`0x80001006` error can reach file search → flash **without confirmation**; `[unknown]` which error no card gives (§2.4) |
| (iv) Serial / USB service commands | `[code]` empty serial handler `0x800835C6`; `[code]` 83 PTP handlers with no static route to resident flash routines | nothing: no mechanism proven | `[unknown]` computed calls/hardware effects in those chains (§3.4) |
| (v) Software reset from main with state | `[code]` no `RESET` mnemonic, 0 static jumps to `0xE0000`, 263 computed `CALL` sites into resident (43 targets, none the loader) | nothing proven | `[unknown]` reset sources, watchdog fallback, RAM vector table contents (§3.2–3.3) |
| (vi) A values patch that makes main unusable while `[0xDFFFC]` stays written | `[code]` `0xE029E JMP @R1` with the only flash load at `0xE0292`; no static checksum/CRC in that path | nothing proven | `[unknown]` whether a bad-but-written main program ever reaches the loader; settle with a full reset-to-menu run with a deliberately broken image; camera test carries flash risk |
| (vii) What values-only patching can guarantee | `[doc claim]` `docs/BRICK-SAFETY.md` §0 plus its correction: values-only is a convention, **not** a guarantee; `[code]` `[0xDFFFC]` = `0x00040000` stock | — | `[doc claim]` not code proof |

### 4.2 Proven facts about the recovery path `[code]` unless tagged

1. `0xFFFFC` = `0x000E0000`; `0xE026A`–`0xE029E` (18 instructions; the wider
   `0xE0000`–`0xE029E` setup is 194 instructions) reads only bit 2 of
   `0x50000119` and `[0xDFFFC]`; no SD/card reference, no checksum call found.
2. `[emulator]` `ResetBranchProof`/`ResetCopyHarness` (agent D) and
   `AgentA_RecoveryDecisions` confirm the four destinations and the `0x04` mask /
   Z flag on real resident bytes.
3. `0xE02A0` → copy blocks `0xE0AEA`–`0xE0BEA` → `JMP 0x800802EE`; ramcode
   `0x800813D0`, ramdata `0x8008BCD8`, kernel `0x80080000`/`0x800800E0`,
   vectors `0x8008C200`.
4. Card task `0x800813D0`→`0x800813E6`→`0x8008146A`; mount error
   `0x8008151C` compares `0x80001006`; `0x8008151E BNE 0x80081552` sends other
   errors to file search; `0x80001006` gets one retry (`0x8008153A`) whose failure
   ends the task at `0x80081582`.
5. `0x80081556` (`R830????.BIN` at `0x8008BCF4`) → `0x80081566` → `0x8008158A`;
   `0x8008156A` (`L830????.BIN` at `0x8008BCE4`) → `0x8008157A` → `0x8008173C`;
   else `0x8008157E CALL 0x80081944`. `[code]` `0x80081862` implements the
   `?`-wildcard, upper-case name match, root only; **R is searched first**.
6. R830: exactly `0xC80000` bytes (`0x800815A4`); erase `0xC0000`–`0xDFFFF`,
   `0x40000`–`0xBFFFF`, `0x100000`–`0xCBFFFF`; write `0x100000` first,
   `0x40000`–`0xDFFFF` last; 3 attempts; `0x20000` sectors and blank checks
   (`0x80081C04`, `0x80081D02`), halfword write + verify (`0x80081D96`,
   `0x80081CC0`); no confirmation, no battery check, no second key, no content
   check besides size (`0x800815AA`) and read length (`0x80081642`).
7. L830: size `0x20000` (`0x80081756`); erase/wrapper `0x80081E46` at
   `R4=0xE0000`, `R5=0x20000`; write wrapper `0x80081E60`; 3 attempts; **no
   content check**, overwrites resident code.
8. Main updater: boot-copy `0x40A00`/`0x40A0A` (`0x1160` B from `0x455AC4`),
   handoff `0x19A01A`/`0x19A020`; first erase `0x456504`–`0x45651E`; last write
   `0x4565EC`–`0x4565FA`; 3 retries (`0x456502`, `0x456600`). `[code]` The only
   static code reference to updater core `0x197C32` is the computed call loaded at
   `0x389678` (`0x38967E CALL @R12`). `[code]` Verified boot-copy constants:
   `0x40A00 LDI:32 #0x1160,R13`, `0x40A0A LDI:32 #0x455AC4,R1`,
   `0x40A10 LDI:32 #0x9DA8EE74,R0`.
9. `[code]` All static callers of the resident flash routines lie in the card-task
   chain; serial record handler `0x800835C6` is empty; no `RESET` mnemonic and no
   static jump to `0xE0000` in main; computed calls not excluded.
10. `[code]` Patch DB: 976 changes, all `file_idx=1`, `mem` `0x610DA`–`0x995E21`;
    MAIN24 130 sites, 23 in the settings default copy `0x296C00`–`0x2AF2F0`
    read by the start-up loader (`0x100230`→`0x1977F8`→`0x1977FE`).
11. `[camera]` On the running stock camera `0x50000119 = 0xA4` with nothing held;
    movie record clears bit 7; the 2026-12-27 third pass tried full shutter, every
    mode dial position, lens release, flash pop-up and button pairs: **bit 2 stayed
    set**. No-card power-on with all controls held "did not leave camera dead". One
    stock reflash from a patched state via the menu-driven SD reflash worked
    (`docs/KNOWLEDGE-MAP.md` §13).

### 4.3 Risks, each with a code address

| risk | code address(es) | tag |
|---|---|---|
| erase-without-confirmation (no menu/prompt/second key on the card chain) | `0x80081566`→`0x8008158A`→`0x8008167A`; chain `0x8008146A`–`0x80081944` has no port input read | `[code]` |
| whole main program erased/rewritten by raw R830 | erases `0x8008167A`, `0x80081694`, `0x800816B2`; writes `0x800816E4`, `0x80081704`; updater `0x456504`–`0x4565FA` | `[code]` |
| `0xCC0000`+ settings area outside all R830 ranges | `0x800816A0` (max `0xCBFFFF`), `0x800816E4`, `0x80081704` | `[code]` |
| `L830` overwrites resident with no content check | `0x80081756` size check only; `0x80081E46`/`0x80081E60`, `0x8008180A`/`0x8008182A` | `[code]`; "never put one on a card" `[doc claim]` |
| R830 pattern searched before L830 | `0x80081556` before `0x8008156A`; matcher `0x80081862` | `[code]` |
| power-loss window: sector containing `[0xDFFFC]` erased first, word written last | updater `0x456504` vs `0x4565EC`–`0x4565FA`; R830 `0x80081660` vs `0x800816F0` | `[code]` for order; `[unknown]` for flash state after a cut |
| bricking if main is dead / no verification at reset | `0xE029E JMP @R1`, only flash load `0xE0292`; no CRC call found in `0x40000`–`0x40DFD` | `[code]` for absence of check (computed calls not excluded); `[unknown]` for recovery |
| blank vector makes `0x80081944` a no-op; only flash routines or blink loops remain | `0x80081952 CMP2 #-1`, `0x80081954 BNE`, `0x80081956 BRA`; blink loops `0x800813EE`, `0x8008141C` | `[code]` |
| settings-flash writes outside the update image (USB service chain) | `0xFC32`/`0x20736A`, `0xD40000`/`0xD60000` | `[doc claim]` `docs/SAFETY-HEADROOM-AUDIT.md` |
| no code-proven software control of the reset gate | `0x4086A`, `0x50000219=0x79`, `0xE028C`, `0xE029C` | `[code]` + `[unknown]` |

### 4.4 `[unknown]` and what would settle it

| unknown | settling trace (none performed here) |
|---|---|
| End-to-end: does the resident kernel/card/flash chain work with a real card image? | `[emulator]` run the three REALOS tasks with stubbed `sys_*` services, SD host, FAT image and flash model |
| Does the routine work on the camera? | `[camera]` a real reflash with stock R830 — **flash risk: erases the main program without confirmation** (`docs/RESIDENT-CODE.md:130`); not performed |
| Flash state after power loss at each erase/write step; whether `[0xDFFFC]` can be left blank | `[emulator]` flash model with power cut at each step of `0x456504`–`0x4565FA` and `0x80081660`–`0x80081704` |
| Which error "no card" / "different error" gives; whether `0x80001006` is that value | §2.4; `[emulator]` stubbed SD host returning each error into `0x800814D0`/`0x8008151C`; `[camera]` USB read (ask first) |
| Source/level of bit 2 of `0x50000119` at power-on; whether any control clears it | `[camera]` clean USB read of `0x50000118`–`0x5000011B` while each control is held and at power-on, after confirming the read command's access |
| Whether the FR CPU fetches its reset word from `0xFFFFC`; what bit 7 of `0x50000102` drives | hardware/boot-ROM documentation or a kernel/DMA-capable emulator with a D3200 port model |
| Any serial/USB/software-reset path to resident flash; computed calls | `[code]` static call-graph of 49 unnamed PTP handlers and serial computed callees; `[emulator]` watchpoints on `CALL @Rn`/`JMP @Rn` |
| Whether a bad-but-written main program ever reaches the loader | `[emulator]` full reset-to-menu run with a deliberately broken main image; `[camera]` test with flash risk |
| Whether the 23 settings-copy patch bytes (or any value patch) are read before the menu | `[camera]` USB read of the relevant RAM/flash states; branch-condition proof by emulator |
| Whether the camera checks CRCs at update or boot | `[camera]` test with a deliberately bad CRC (not performed); trace each `0x1A09C8` caller's buffer arguments |
| `[emulator]` model limit: `ExpeedPinIoListener` is D5100-specific (14 ports), port byte `0x19` unmodelled | a D3200 port/device model plus hardware manual |

### 4.5 Status of "no button needed"

`[unknown]`. Code-proven candidate mechanisms exist (§4.1), but no end-to-end
buttonless recovery was proven by disassembly or emulator, and no camera test was
performed. No procedure is recommended here.

---

## 5. Corrections made during verification

### 5.1 Two retracted interim claims by the parent (important)

The parent told the user two "corrections" that were **wrong**, because an earlier
filtered dump of `ramcode.asm` omitted `SUB` instructions. Agent A disagreed
explicitly; the bytes and `ramcode.asm` were then re-read in full and its emulator
harness re-run. Both claims are withdrawn:

1. **"First R830 erase is `0xE0000`–`0xFFFFF`, not `0xC0000`–`0xDFFFF`" —
   WRONG.** `[code]` `0x8008166E SUB R0,R4` (`R0=0x20000`) yields `R4=0xC0000`;
   `[emulator]` `RIGHT_R830` stops with `R4=0x000C0000`, `R5=0x00020000`. The
   parent's `EraseRangeProof.java` started at `0x80081C04` with a *synthetic*
   `R4=0xE0000`, so its "one sector `0xE0000`" result was a property of that
   input, not a measurement of `0x80081660`. Re-running that harness with the
   real `0xC0000` input gives one sector at `0xC0000`. `[doc claim]`
   `docs/RESIDENT-CODE.md:83` is **correct**; no change needed.
2. **"`firmware/recovery/stock-1.04-main-program.bin` is right-size but
   wrong-layout" — WRONG.** `[code]` `0x800816D6 SUB R0,R5` yields source
   `0x808C0000` = buffer base + `0xC0000`, which is exactly where a flat dump of
   `mem = offset + 0x40000` holds flash `0x100000` data. `[code]` The created file
   is `b830104a.bin` (13,107,198 B) followed by `AD 8B`, i.e. the stock decoded
   block1 plus its CRC-16 bytes (`docs/BOOT-REACH-MAP.md`,
   `docs/SAFETY-HEADROOM-AUDIT.md`); size `0xC80000` = the loader's required size,
   and the two write blocks (`0x80800000`, len `0xA0000` → `0x40000`;
   `0x808C0000`, len `0xBC0000` → `0x100000`) match that flat-dump layout, with
   offsets `0xA0000`–`0xBFFFF` (the resident area) unused. `[unknown]` The exact
   semantics of FAT read `0x80088AFE` (stubbed in agent A's harness); settle with
   an emulator run of the real FAT routine or a camera test (flash risk).
   **The file remains a hazard for a different reason**: `[code]` the loader checks
   only size and read length, with no confirmation, so a file of this name/size is
   flashed on sight. Never copy it to a card as `R830????.BIN` except for a
   deliberate recovery.

### 5.2 Routine-label and address precision corrections

`[code]` In the flash routines, `0x80081D46` is the **sector-erase command**
(unlock `0x40AAA`/`0x40554`, `STH #0x30,@R0`, poll `0x80081DE2`) and
`0x80081D02` is the **blank check** (halfwords `0xFFFF`); `0x80081C04` calls the
erase command first (`0x80081C2C CALL 0x80081D46`), then the blank check
(`0x80081C3A CALL 0x80081D02`).
`0x80081D96` is the halfword program, `0x80081E34` the flash reset/read-mode,
`0x80081CC0` the post-write verify. `[emulator]` The parent's
`EraseRangeProof` log labels ("blank" at `0x80081D46`, "erase" at `0x80081D02`)
were swapped; the recorded R4 sector addresses are unaffected. `[code]` The R830
size check is `0x800815A4 LDI:32 #0xC80000,R1`, `0x800815AA CMP R1,R0`,
`0x800815AC BEQ 0x800815B8`; wrong-size exit `0x800815AE LDI:8 #0,R4`,
`0x800815B0 LDI:32 #0x80081732,R12`, `0x800815B6 JMP @R12`. `[code]` The
`CALL @R12` sites for the five argument blocks are `0x8008167A`, `0x80081694`,
`0x800816B2`, `0x800816E4`, `0x80081704` (the `0x800816xx`/`0x800816F0` addresses
are the first `LDI` of each block).

### 5.3 Small numeric/wording corrections

`[code]` Agent C's "11 distinct RAM ISR/kernel shims" should be "11 distinct
values total": 244 defaults + 3 of `0x800802E2` + 8 other RAM/kernel shims +
`0xFFFFC = 0xE0000`. `[code]` The `0xFC32` PTP handler is `0x20736A` (verified by
byte-decoding the 20-byte record at `0x356968 + 10*20`); `0x2072E0` is a related
settings-write caller, consistent with `docs/SYMBOL-TRANSFER-101-TO-104.md` and
`docs/SAFETY-HEADROOM-AUDIT.md`. Many other docs call `0x2072E0` "the handler";
the USB safety rule (never send `0xFC32`) is unchanged.

### 5.4 Files created by an agent (not by the parent)

One agent created `firmware/recovery/README.txt` and
`firmware/recovery/stock-1.04-main-program.bin` (13,107,200 B) inside the repo and
appended `firmware/recovery/` to `.gitignore` (currently the only modified tracked
file; the study directory is untracked). `[code]` The binary is a derived stock
image, not an official `D3200_0104.bin`; its README says "NEVER copy it to a card
under a name starting R830 except for a deliberate recovery. Never tried on a
camera." `[camera]` No camera test was performed. This was outside the "do not
modify existing files" instruction given to the agents; it is recorded here for
Claude Code (which owns git) to decide whether to keep, move to temp or restore
`.gitignore`. The parent did not delete, move, commit or push anything.

---

## 6. Emulator limits and harness inventory

`[emulator]`/`[code]` All new harnesses were compiled/run only under
`%USERPROFILE%\AppData\Local\Temp\opencode\` (or its `agent-a-recovery\` /
`agentB-harness\` subfolders), never into the repo:

- `agent-a-recovery/AgentA_RecoveryDecisions.java` + `log-*.txt` — four reset
  cases, full card-task cases, isolated name match / size checks / mount-error
  handling, 13 documented stubs, `RETI` syscall stub, stop-before set.
- `agentB-harness/NoCardMountErrorProof.java` — synthetic mount-error branch PCs,
  bit-16 extraction, signed error propagation, `0x8008BA8E` mapping (stub stated).
- `AgentC_VectorFetch.java` — `FrInterruptController.processInterrupt` vector
  fetches with both TBR values; no CPU instruction loop.
- `ResetBranchProof.java`, `ResetCopyHarness.java` (agent D) — four reset branches
  and `0x04` mask / Z flag on real resident bytes.
- `EraseRangeProof.java`, `EraseTraceProof.java` (parent) — isolated
  `0x80081C04` loop with `0x80081D46`/`0x80081D02` replaced by `RET`; no
  erase/write executed. **Its `0xE0000` input was synthetic and is superseded
  (§5.1).** Its log labels are swapped (§5.2).

`[emulator]` Limits common to all: `DebuggableMemory(false)`/`AutoAllocatingMemory`
= plain RAM; no `ExpeedPinIoListener`, no `FrIoPort`, no front panel, no DMA, no
external interrupts, no real flash, no SD host, no USB, no camera, no
REALOS/µITRON kernel and no task switching. `[code]` `ExpeedPinIoListener.java`
has `NUM_PORT=14` and is marked "D5100 specific"; port index `0x19` is
unmodelled. `[emulator]` Vector-fetch runs prove only vector arithmetic and table
byte order/contents, not which interrupt is raised in hardware. `[doc claim]`
`docs/BOOT-AND-RECOVERY.md`: "no kernel (µITRON tasks, events, `INT #0x40`), no
DMA, no external interrupts, no real flash/SD, no sensor/codec/serial
peripherals; partial boot only".

---

## 7. Handover to Claude Code

1. `docs/RECOVERY-DEEP.md` (this file) + `docs/recovery-deep-study/1..4-*.md` are
   the deliverables; all four agents' key claims were re-verified by the parent,
   and the two parent errors are explicitly retracted in §5.1.
2. Camera/USB work remains Claude Code's: the only settling tests with camera
   hardware are `[camera]` USB reads of the no-card mount error state and of
   `0x50000118`–`0x5000011B` (ask the user before each read), plus any deliberate
   recovery test (flash risk — do not perform casually).
3. No USB, no SD card, no build, no flash, no commit and no push was done from
   this side. `.gitignore` has one agent-made change (§5.4) for Claude Code to
   decide on; `firmware/recovery/stock-1.04-main-program.bin` is gitignored and
   must never go on a card as `R830????.BIN` except a deliberate recovery.
4. Standing rules still apply: only `tools/usb-read/UsbRead.exe`
   (`FC01`/`FE34`/`FC02`); never `0xFC32` (handler `0x20736A`) or `0x2072E0`;
   do not connect USB while ids ≥53 are installed (except 94/95); do not send
   `evidence/` contents outside; values-only patches (Class A/B) with the three
   named playback-limit exceptions; never loosen boot block/header/checksums.
5. Strict-rule status of the four questions: (1) loader decisions proven by
   emulator with documented synthetic state; (2) no-card error value `[unknown]`
   with settling trace; (3) proven other entry paths **none**, computed calls not
   excluded; (4) "no button needed" `[unknown]`, candidates and risks code-proven.

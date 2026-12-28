# 4. Emulator proofs with a stock control (agent D, item 4)

**Goal of this item:** prove in the FR emulator, **with a stock control first**, the
layout, three size checks, codec window registers, group-length validator, and
(where possible) decode-loop behaviour for the playback-fix candidates; and, per
the parent's follow-up, run the **playback reader/chunk path** with synthetic
6-frame data through the buffer checks and audio-per-chunk code, stock control
first, reporting exactly where each run stops and why.

**Tags used on every answer:** `[code]` = read in `d3200-b1-full.asm`, decoded
image bytes, patch DB or `tools/preflash.py`; `[emulator]` = typed result printed
by a harness listed below; `[camera]` = camera/USB observation quoted from
`docs/KNOWLEDGE-MAP.md` / `docs/PLAYBACK-DEEP-DIVE.md` (not reproduced here);
`[doc claim]` = statement quoted from another document without a new proof here;
`[unknown]` = not established, with what would settle it; `[inference]` is never
used as an answer; `[guess]` is avoided. **Computed calls are NOT proof of
absence.** `[emulator]` results are never promoted to `[camera]`.

**Safety / limits of this work:** read-only in the repo (only this file was
created); no firmware build, no SD card, no flash, no USB, no commit/push, no
existing file modified. All harnesses, `.class` files and logs live in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent4\`. Every image
was **loaded into emulator RAM** with `mem.loadFile(new File(img),0x40000,false)`;
candidate bytes were written with `mem.store8/16/32` into that memory only. No
firmware file was ever written or saved.

---

## 0. Inputs, harnesses, reproduction

### 0.1 Images `[code]`

| image | bytes | MD5 | note |
|---|---|---|---|
| decoded stock `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin` | 13,107,198 | `55b8abee663ea747d254bff270ee95b1` | the STOCK CONTROL |
| base `firmware/recovery/main24-hook-main-program.bin` | 13,107,200 | `a16c0fcc6224b3322467eaaaa1429702` | MAIN24_HOOK; includes patch 96 at file `0x23D1A` and hook at file `0x95C00` |
| `firmware/recovery/stock-1.04-main-program.bin` | 13,107,200 | `412a5ecc47ceef0dc6f916088825e7e3` | first 13,107,198 bytes **identical** to decoded stock; only the trailing 2 checksum bytes differ |

`mem = file_offset + 0x40000`; image is big-endian. `[code]` decoded stock vs
base differ at 2,496 byte positions; the first differences are the id-24 bitrate
immediates at file `0x2398C` onward; base-only bytes include
`0x63D1A = C0F4` (patch 96, `LDI:8 #15,R4`; stock `C1E4` = `#30`),
`0xD5C00` = `9F825000…` (patch 100 hook, 44 bytes), `0xDFFFC` = `000D5C00`
(stock `00040000`). `[code]` **none** of the 12 id94/id95 shared sites,
`0x888C0`, `0x888E2`, `0x6FC6A`, `0x6FC6C`, `0xD2C60` table, or `0x63D16`
differs between decoded stock and base; all read back as stock values in base.

`[code]` patch DB `tools/d3200-0104-patches.json`: id 94 = 12 sites
`00300000`→`00600000`; id 95 = same 12 to `004C0000` plus `0x888C0` and
`0x888E2` `00600000`→`00980000`; id 96 = file `0x23D1A` `C1E4`→`C0F4`;
id 100 = 44 bytes at file `0x95C00` and 4 bytes at `0x9FFFC`.
`[code]` `tools/preflash.py` `PROTECTED` (memory addresses, end exclusive):
`0x40000-0x40E00`, `0xD4A38-0xD5C00`, `0xD5C2C-0xDFFFC`.
`[code]` 100 bytes at file `0x517300` / mem `0x557300` are all `FF` in both
stock and base images; the parent's decision places the new 25-word validator
table there (outside all three protected ranges).

### 0.2 Harnesses and the arguments they need `[code]`

All compiled with `javac 21.0.13.1` into the temp dir; classpath =
`<temp dir>;tools/nikon-firmware-tools/Java/Emulator/batch_build/NikonEmulator.jar;…/batch_build/classes;…/lib/*`.

| harness | arguments | what it runs |
|---|---|---|
| `tools/fr-harness/PlayProof.java` | `<image>` | layout `0x6E464`, getter `0x71550`, three size checks |
| `tools/fr-harness/PatchCompareProof.java` | `<image> [patchDb]` (defaults to stock image / repo DB) | 37 slot values, region usage, 3 checks + 4th check, `0x888A0` window registers both branches, `DecodeLoopProof`-style loop; builds STOCK/ID94/ID95/ID95+CTRL **in memory** |
| `tools/fr-harness/DecodeLoopProof.java` | `<image> <ALL\|ALT\|NONE>` | real `0x71A18` loop, modelled kernel/codec |
| `tools/fr-harness/DispTaskProof.java` | `<image> <ALL\|ALT\|ONE\|NONE> [sliceTicks] [maxSlices] [debug] [liveState]` | two-task decode_cc + decode_disp |
| `%TEMP%\opencode\frproof\Group6Proof.java` | `<image>` | validator stock control + base −6 / range 0x19 / entries 6,9 variant |
| `%TEMP%\opencode\frproof\Group6MinProof.java` | `<image>` | validator stock control, base −6 only, base −6 + entries 6,9 |
| NEW `Agent4Driver.java` (temp only) | `<image> <variant> [newTableMemHex]` | faithful reuse of `PatchCompareProof` sections + validator + recorder getter `0x63D02` + decode loop for one in-memory variant |
| NEW `Agent4Path.java` (temp only) | `<image> <STOCK\|ACCEPT6NEW> [newTableMemHex]` | **dedicated reader/chunk-path proof** (§5); PC traces, exact stop reasons |

Reproduction (PowerShell), with `$cp` as above:
```
javac -cp $cp -d <temp> PlayProof.java PatchCompareProof.java DecodeLoopProof.java DispTaskProof.java Group6Proof.java Group6MinProof.java Agent4Driver.java Agent4Path.java
java -cp $cp PlayProof "<stock image>"
java -cp $cp PatchCompareProof "<stock image>"
java -cp $cp Group6Proof "<stock image>"
java -cp $cp Agent4Driver "<base image>" ACCEPT6NEW 0x557300
java -cp $cp Agent4Path "<base image>" ACCEPT6NEW 0x557300
```
Full typed outputs: `stock-*.log`, `base-*.log`, `v-<stock|base>-<variant>.log`,
`path-<stock|base>-<STOCK|ACCEPT6NEW>.log`, `dl-*.log`, `dt-*.log` in
`%USERPROFILE%\AppData\Local\Temp\opencode\playback-fix\agent4\`.

### 0.3 Stubs / seeds common to all runs `[emulator]`

`DebuggableMemory(false)`, `mem.setLogMemoryMessages(false)`,
`mem.loadFile(image,0x40000,false)`, `FrCPUState`, `Platform(new MasterClock())`,
`FrEmulator`, `FrInterruptController`, `BreakPointCondition`, and
`emu.onClockTick()` loops. RAM mappings (base,size) as in `PatchCompareProof`:
`0x9D1E0000/0x10000`, `0x9D240000`, `0x9D260000`, `0x9D280000`, `0x9D290000`,
`0x9D2F0000`, `0x9D310000`, `0x9D320000`, `0x9D380000/0x20000`,
`0x9D970000/0x80000`, `0x68000000`, `0xD40000/0x40000`, `0x50000000`,
`0x50010000`; `0xD40000..0xD7FFFF` filled `FFFFFFFF`; **modelled** region bases
`R1=0x84000000`, `R2=0x88000000` stored at `0x9D31EEDC`/`0x9D31EED8`
(`[camera]`/`[code]` real bases are `0x80000000` / `0xC089B800`, so the absolute
column is a model); `STOP=0x9D380020`, `SP0=0x9D390000`. Synthetic reader object
`OBJ=INFO=0x9D381000`, context `OUT=CTX=0x9D382000`, frames `FRAME=0x9D382800`,
`FRAME4=0x9D382C00`/`0x9D382E00`, slot table `S=0x9D290288`, GOP descriptors
`DESC=0x9D290998`. No kernel, no DMA, no external interrupts, no codec
hardware, no I/O-port model, no real flash/SD, no camera.

---

## 1. STOCK CONTROL FIRST (deliverable a)

### 1.1 `PlayProof`, decoded stock image `[emulator]` (`stock-PlayProof.log`)

Exact output (21 lines): layout `0x6E464` gives R1-relative offsets
`0`, `0`, `A410`, `3C800`, `43C800`, `53C800`, `83C800`, `B3C800`, `E3C800`,
`113C800`, `123C800`, `1A3C800`; `region 1 used 1C3C800 of 4000000 (28.2 MB of
64.0), fits: true`; `region 2 used 58.7 MB`; `0x71550 returns the four group
buffers: true`. Three checks (`0x70C7E`/`0x70F52`/`0x7116E`, pass PCs
`0x70CB4`/`0x70F88`/`0x711A4`, fail PCs `0x70C8C`/`0x70F60`/`0x7117C`):

| size | 0x70C82 | 0x70F56 | 0x71172 |
|---|---|---|---|
| 1,519,088 | true | true | true |
| 3,145,728 (`0x300000`) | true | true | true |
| 4,514,107 | false | false | false |
| 4,980,736 (`0x4C0000`) | false | false | false |
| 4,980,737 | false | false | false |
| 6,291,456 (`0x600000`) | false | false | false |

Stop reason: the `run()` helper stops at `STOP=0x9D380020` for layout/getter;
each check stops at its pass/fail breakpoint. No exception.

### 1.2 `PlayProof`, base MAIN24_HOOK image `[emulator]` (`base-PlayProof.log`)

**Byte-for-byte identical 21-line output** to §1.1 (verified by diff). Stop
reasons identical.

### 1.3 `PatchCompareProof`, decoded stock `[emulator]` (`stock-PatchCompareProof.log`, 922 lines)

`[DB]` counts: id 8=1, 24=72, 40=18, 94=12, 95=14 changes. Builds in memory:
STOCK (0 sites), ID94 (12), ID95 (14), ID95+CTRL (105); every site printed
`verified=OK`.

**STOCK build, exact key results** (§§1–4 of the log):
- `[SLOTS]` full table `S+000`…`S+130` (77 lines): group buffers
  `S+014=8453C800`, `018=8483C800`, `01C=84B3C800`, `020=84E3C800`,
  `024=8513C800`, `028=8523C800`, `02C=85C3C800`, `104=85A3C800`;
  `[9D290280]=0`, `[9D290284]=0`, `[9D2902BC]=88000000`.
- `[LAYOUT] region1 used [9D31EED4]=01C3C800 = 28.236 MB of 64.0 MB`;
  `region2 used [9D31EED0]=03ABB000 = 58.730 MB`; display check
  `[S+124]-[S+10C]=00C19000` (limit `0xE00000`); checks `0x6E902`/`0x6E922`/`0x6E93C` all `true`;
  `[6E96A] calls=37 stored=aligned(0 bad) alignment_roundups=2 consecutive_overlaps=0 cursor_regions_out_of_64MB=0`;
  `slot addresses outside both 64 MB regions: 0`.
- `[CHECK4] real prologue 0x70A30->0x70AD6: capacity immediate [0x70ACA]=00300000 R11=8 threshold [R14-0xC]=002FFFF8 (3145720)`;
  `[LIMITS] [0x70C84]=00300000 [0x70F58]=00300000 [0x71174]=00300000`;
  `[GETTER] 0x71550 returns the four group buffers: true`.
- Checks table (T/F) for 1,519,088 / 3,145,728 / 4,514,107 / 4,980,736 /
  4,980,737 / 6,291,456 / 6,291,457 / 9,961,472 / 9,961,473:
  `T T T T`, `T T T F`, `F F F F` ×7.
- `[WINDOW] modelled base [0x9D325EF0]=8453C800; mask 0x3FFFFFFF -> 0453C800`;
  `[0x888C0]=00600000 [0x888E2]=00600000`;
  `sel=0 branch=0x888AC playback 50014158=0453C800 5001415C=00600000 50014958=0 5001495C=0`;
  `sel=1 branch=0x888CE recording 50014158=0 5001415C=0 50014958=0453C800 5001495C=00600000`.
  Arithmetic-only: 4-buffer span `00C00000`, `2×` size `00C00000`, difference `+0`.
- `[NOP_INT] 2251`; `[RUN] LIMIT 60000 steps pc=0x071B2E`;
  `[CODEC] mode=ALL loop-iterations=453 delivered=453 dropped=0 writeIdx=453`;
  `[LOOP] visits: 0x071A40=453 0x071AC4=227 0x071AD6=454 0x071ADA=95 0x071AF2=264 0x071AF6=131 0x071B06=192 0x071C2C=227 0x06A81C=227 0x0893E2=227 0x089E54=216 0x071C0A=0 0x07241C=0 0x071C6E=0 0x071B4C=760 0x071BFC=380`;
  `[RING] readIdx=6 writeIdx=12`. Stop reason: 60,000-step limit (no kernel exit).
- ID94/ID95/ID95+CTRL results in the same log reproduce
  `docs/PATCH-COMPARE-PROOF.md` §§1–5 (region1 `0283C800`/`0233C800`, ceilings
  `00600000`/`004C0000`, id95 `5001415C=00980000` and
  `5001495C=00980000`, identical decode-loop counts).

### 1.4 `PatchCompareProof`, base MAIN24_HOOK `[emulator]` (`base-PatchCompareProof.log`, 568 lines)

The **first 546 non-`[INPUT]` lines are byte-identical** to the stock log: the
complete STOCK, ID94 and ID95 sections (layout, 37 slots, checks, window
registers, decode loop) produce identical typed output. Then the harness exits
with status 1 in the `ID95+CTRL` build:
`Exception in thread "main" java.lang.RuntimeException: orig mismatch id 8 mem 27A352: 2A30 != 0384`
at `PatchCompareProof.applySites(:175)` ← `setup(:229)` ← `main(:89)`. `[code]`
`0x27A352` is id 8's site, already patched in the base image. Stop reason:
patch-DB orig check failed (harness exception), **not** an emulator code crash;
`ID95+CTRL` has no results on the base image.

### 1.5 `Group6Proof` / `Group6MinProof`, stock and base `[emulator]`

`Group6Proof <image>` prints (identical on both images):

| group length | stock control | in-memory variant (base −6, range 0x19, entries 6 and 9 → valid) |
|---|---|---|
| 6 | REJECT(`0x6FC80`) | VALID(`0x6FC9A`) |
| 8 | REJECT(`0x6FC80`) | REJECT(`0x6FC80`) |
| 12 | VALID(`0x6FC9A`) | VALID(`0x6FC9A`) |
| 15 | VALID | VALID |
| 24 | VALID | VALID |
| 30 | VALID | NO STOP (200-tick limit) |
| 31 | REJECT | REJECT |

`Group6MinProof <image>` prints (identical on both images): stock control
6/8/31 REJECT, 12/15/24/30 VALID; **BASE −6 ONLY**: 6 VALID, 8/12/15/30/31
REJECT, 24 VALID; **BASE −6 + entries 6,9 valid**: 6/12/15/24 VALID,
8/30/31 REJECT. Stop reasons: breakpoint `0x6FC80`/`0x6FC9A`; `NO STOP` =
200-tick limit with neither breakpoint hit.

`[code]` disassembly `0x6FC62`-`0x6FDC8`: `ADD2 #-0x0C,R0` (`A540`),
`LDI:8 #0x13,R12` (`C13C`), `CMP R12,R0`, `BNC:D 0x6FC80`,
`LDI:32 #0x000D2C60,R12` at `0x6FC74` (immediate at `0x6FC76`),
`LSL #2,R13; LD @(R13,R12),R12; JMP @R12`. `0x6FC80` loads log `0xD28F4`,
calls logger `0x197C28`, `LDI:8 #0xFF,R4`, `JMP:D 0x6FDC8` with `EXTSB R4` in
the delay slot; `0x6FC9A` reads `[R9+0xDC]` and stores `[R8+0x1C]`; values other
than 0/1 log `0xD28C8`. Table `0xD2C60` has 19 words; valid `0006FC9A` at
indices 0, 3, 12, 18; `[code]` `0xD2CAC` is another in-use 8-entry jump table
(`0x70DAA`), so the 19-entry table cannot be extended in place.

---

## 2. CANDIDATE RUNS in emulator RAM only (deliverable b)

### 2.1 Harness, variants, exact changed bytes

`Agent4Driver <image> <variant> 0x557300` loads the image, calls
`PatchCompareProof.setup(new Build(variant),false)` (0 patch-DB sites), then
writes the variant bytes into `PatchCompareProof.mem` **only**, verifying orig
before and patched after. Variants: `STOCK`, `ID94`, `ID95`, `PLAY64B`,
`ACCEPT6C2`, `ACCEPT6NEW`, `REC6`, `ACCEPT6NEW_REC6`. Both images were run for
each (16 logs). Exact byte sets (from `v-base-*.log`; `mem=file+0x40000`):

| variant | file offset | mem | orig → new | count |
|---|---|---|---|---|
| `STOCK` | — | — | none | 0 |
| `ID94` | `02E4C4,02E4D4,02E4E2,02E4F0,0309E8,030ACA,030C28,030DF8,0310A2,030C84,030F58,031174` | `06E4C4,06E4D4,06E4E2,06E4F0,0709E8,070ACA,070C28,070DF8,0710A2,070C84,070F58,071174` | `00300000`→`00600000` | 12 |
| `ID95` | same 12 | same 12 | `00300000`→`004C0000` | 12 |
| `ID95` extra | `0488C0`, `0488E2` | `0888C0`, `0888E2` | `00600000`→`00980000` | 2 |
| `PLAY64B` (id 95 with `0x888E2` stock) | id95's 12 + `0488C0` | id95's 12 + `0888C0` | `00300000`→`004C0000`; `00600000`→`00980000` | 13 |
| `ACCEPT6C2` | `02FC6A`,`092C78`,`092C84` | `06FC6A`,`0D2C78`,`0D2C84` | `A540`→`A5A0`; `0006FC80`→`0006FC9A` ×2 | 3 |
| `ACCEPT6NEW` | `02FC6A`,`02FC6C`,`02FC76` | `06FC6A`,`06FC6C`,`06FC76` | `A540`→`A5A0`; `C13C`→`C19C`; `000D2C60`→`00557300` | 3 |
| `ACCEPT6NEW` table | `517300`+4·i, i=0..24 | `557300`+4·i | `0006FC9A` at i=0,6,9,18,24; `0006FC80` elsewhere | 25 words |
| `REC6` | `023D16` (parent: `023D17` `C4`→`64`) | `063D16` | `C0C4`→`C064` (`LDI:8 #12,R4`→`#6,R4`) | 1 |
| `ACCEPT6NEW_REC6` | union of the two | — | — | 3 + 25 words + 1 |

Every `[BYTES]` line prints `verified=OK`. `[code]` the `ACCEPT6NEW` immediate
change is `0x6FC74` `LDI:32 #0x000D2C60,R12` → `#0x00557300,R12`; the 25-word
table at mem `0x557300`/file `0x517300` is outside `preflash.py`'s
`0x40000-0x40DFF`, `0xD4A38-0xD5BFF`, `0xD5C2C-0xDFFFB` ranges, and its 100
bytes are `FF` in both images. The table address is a **parameter** of the
harness (`[newTableMemHex]`); the run used `0x557300` per the parent's decision.

### 2.2 Stubs / seeds and stop reasons (all variants)

`Agent4Driver` uses the §0.3 seeds plus:
- validator model (`Group6MinProof` pattern): `[INFO+0xD8]` = group length,
  `R8=0x9D382000`, `R9=0x9D381000`, `SP=0x9D390000`, `RP=STOP`, `PC=0x6FC62`,
  breakpoints `0x6FC80`/`0x6FC9A`, 200-tick limit;
- getter `0x63D02`: `R4`=case 0..7, real jump table `0xCFC84`, **no stubs**,
  breakpoint `STOP`, 100-tick limit per case;
- `runChecks`: synthetic size in `[OBJ+8]`, `0x70A30`→`0x70AD6` real prologue
  for the 4th threshold, `0x70B20` with `[FRAME4-0xC]`=threshold, breakpoints
  pass/fail PCs, 100-tick limit per check;
- `runCodecWindow`: `[0x9D325EF0]` = `[S+0x14]`, `[R14+0x24]` = 0/1 synthetic
  selector, four registers zeroed before each branch, breakpoint `0x888EE`;
- decode loop: NOP all `INT #0x40` (`0x1F40`→`0x9FA0`, `[NOP_INT] 2251`),
  stub `0x24D452` with `9F80 0000 0000 1440 C004 9720`, stub `0x6AB34` and
  `0x24D63C` with `C004 9720`, result ring `[0x9D313628]=0x9D313800`,
  records `[0x9D31364C]=0x9D313900`, valid bit as a byte at `+4`, no state-2
  descriptors, codec delivers every frame at `0x71A40`, 60,000-step limit.

**Stop reasons** `[emulator]`: validator = breakpoint `0x6FC80`/`0x6FC9A` (or
200-tick "NO STOP", never seen in these 8 variants); getter = breakpoint
`STOP=0x9D380020`; layout = breakpoint `STOP` (949–952 ticks depending on
residual register state); checks = pass/fail breakpoint PCs listed in §1.1/§5.3;
window = breakpoint `0x888EE`; decode loop = `LIMIT 60000 steps pc=0x071B2E`.
No exception, no unmapped-memory error, no hardware poll in these runs.

### 2.3 Validator paths, lengths 6/12/15/24/30/31 `[emulator]`

(`V` = VALID breakpoint `0x6FC9A`, `R` = REJECT breakpoint `0x6FC80`; identical
on stock and base images except where the getter is noted.)

| variant | 6 | 12 | 15 | 24 | 30 | 31 |
|---|---|---|---|---|---|---|
| `STOCK`, `ID94`, `ID95`, `PLAY64B`, `REC6` | R | V | V | V | V | R |
| `ACCEPT6C2` (base −6 + entries 6,9, range stock) | V | V | V | V | **R** | R |
| `ACCEPT6NEW`, `ACCEPT6NEW_REC6` | V | V | V | V | V | R |

At `0x6FC9A` with the new table: `R12=0006FC9A`, `R13` = 0/0x18/0x24/0x48/0x60
for lengths 6/12/15/24/30 (index = length − 6); for 31: `R0=0x19`, `R12=0x19`,
`R13=0x19`, stop `0x6FC80`. Parent's `PlaybackValidatorProof` re-run is
reported as confirming stock/base reject 6, accept 12/15/24/30, reject 31, and
candidate accepts 6, keeps 12/15/24/30 valid, rejects 8/31 `[doc claim]`;
our runs above confirm the same table (8 not in our length set).

### 2.4 Layout slots, region usage, checks, window registers, getter, decode loop

| variant | `S+014/018/01C/020/024/028/02C/104` (absolute, modelled R1) | region1 used | `[0x70C84]=[0x70F58]=[0x71174]` | `[0x70ACA]` / 4th threshold | 3 checks on 1,519,088 / 4,514,107 / 4,980,736 | 4th on same | `0x5001415C` / `0x5001495C` (sel=0 / sel=1) | getter case 0 / 1 | decode loop |
|---|---|---|---|---|---|---|---|---|---|
| `STOCK`, `ACCEPT6C2`, `ACCEPT6NEW`, `REC6`, `ACCEPT6NEW_REC6` | `8453C800,8483C800,84B3C800,84E3C800,8513C800,8523C800,85C3C800,85A3C800` | `01C3C800` 28.236 MB | `00300000` | `00300000` / `002FFFF8` (3,145,720) | T / F / F | T / F / F | `00600000` / `00600000` (base `0453C800`) | 12 / 15 on base, 30 on stock | `LIMIT 60000 pc=0x071B2E`, 453 iterations |
| `ID94` | `8453C800,84B3C800,8513C800,8573C800,85D3C800,85E3C800,8683C800,8663C800` | `0283C800` 40.236 MB | `00600000` | `00600000` / `005FFFF8` (6,291,448) | T / T / T | T / T / T | `00600000` / `00600000` | 12 / 15 base | same |
| `ID95` | `8453C800,849FC800,84EBC800,8537C800,8583C800,8593C800,8633C800,8613C800` | `0233C800` 35.236 MB | `004C0000` | `004C0000` / `004BFFF8` (4,980,728) | T / T / T | T / T / **F** | `00980000` / `00980000` | 12 / 15 base | same |
| `PLAY64B` | id95's slots | `0233C800` 35.236 MB | `004C0000` | `004C0000` / `004BFFF8` | T / T / T | T / T / F | `00980000` (sel=0) / `00600000` (sel=1) | 12 / 15 base | same |

All variants: `[6E96A] calls=37 stored=aligned(0 bad) alignment_roundups=2
consecutive_overlaps=0 cursor_regions_out_of_64MB=0`; region1/region2/display
checks true; `0x71550` returns the four group buffers; `[NOP_INT] 2251`;
`[CODEC] mode=ALL loop-iterations=453 delivered=453 dropped=0 writeIdx=453`;
`[RING] readIdx=6 writeIdx=12`; visit counts identical to §1.3. The candidate
acceptance changes (`ACCEPT6C2`, `ACCEPT6NEW`) and `REC6` change **none** of the
layout, three checks, 4th check, window registers or decode-loop numbers; only
id94/id95/PLAY64B sites do. `REC6` changes only getter case 0 (12 → 6); case 1
stays 15 on base (patch 96). Window base `0x50014158` = `0453C800` in the model
(`[camera]`/`[code]` `0x0053C800` from `[0x9D325EF0]=0x8053C800 &
0x3FFFFFFF`); `[code]` `0x89E1E`-`0x89E32` computes
`codec_addr = physical − [0x9D325EF0] + 0xC00000`.

---

## 3. Stock vs base identity of the three size-check routines (deliverable c)

`[emulator]` proofs, stock control first:
1. `PlayProof` on decoded stock and base: **21/21 lines identical** (§1.1/§1.2).
2. `PatchCompareProof` on decoded stock and base: **first 546 non-input lines
   identical** — STOCK, ID94, ID95 sections, including
   `[CHECK4]`, `[LIMITS]`, all `[CHECKS]` rows, all `[WINDOW]` rows, all decode
   loop visits (§1.3/§1.4). Base's extra failure is only the patch-DB orig check
   for id 8.
3. `Group6Proof` and `Group6MinProof` on both images: identical outputs (§1.5).
4. `Agent4Driver` for each of the 8 variants on both images: the **only**
   differing line is `[GETTER63D02] case=1 -> R4=30` (stock) vs `R4=15` (base),
   i.e. patch 96 at `0x63D1A`. All validator, layout, checks, window and
   decode-loop lines are identical.

`[code]` byte comparison of the three check routines: the immediates
`0x70C84`, `0x70F58`, `0x71174` and the capacity `0x70ACA` are `00300000` in
both images; the 2,496 stock↔base differing bytes do not include any address in
`0x70B20-0x711A4`, `0x6E464-0x6E96A`, `0x6FC62-0x6FDC8`, `0x888A0-0x888EE`,
`0x67736-0x67860`. `[emulator]` conclusion: **patch 96 and patch 100 do not
alter the three size-check routines' behaviour under this harness**; the only
base-image difference the harnesses observe anywhere is the recorder getter's
case 1 return value.

`[emulator]` which in-memory candidate changes the three checks: `ID94`
(ceiling `00600000`), `ID95` and `PLAY64B` (ceiling `004C0000`). None of
`ACCEPT6C2`, `ACCEPT6NEW`, `REC6`, `ACCEPT6NEW_REC6` changes them.

---

## 4. Decode-loop / display-cadence runs (deliverable d)

### 4.1 `DecodeLoopProof <image> <mode>` `[emulator]`

Stubs: NOP all `INT #0x40` (`[NOP_INT] 2251`), stub `0x24D452` to write flag
word 0 to `[R4]` and return 0, stub `0x6AB34`/`0x24D63C` to return 0; modelled
codec ring at `0x9D313800`, records at `0x9D313900`, valid bit as a byte at
`+4`, no state-2 descriptors, 60,000-step limit; `[KERNEL]` lines printed.

| mode | `[RUN]` | `[CODEC]` | `[RING]` |
|---|---|---|---|
| ALL (both images) | `LIMIT 60000 steps pc=0x071B2E` | `loop-iterations=453 delivered=453 dropped=0 writeIdx=453` | `readIdx=6 writeIdx=12` |
| ALT (both images) | `LIMIT 60000 steps pc=0x071AC6` | `457 delivered=228 dropped=229 writeIdx=228` | `readIdx=17 writeIdx=18` |
| NONE (both images) | `LIMIT 60000 steps pc=0x06A872` | `689 delivered=0 dropped=689 writeIdx=0` | `readIdx=0 writeIdx=0` |

ALL visit counts (both images): `0x71A40=453 0x71AC4=227 0x71AD6=454
0x71ADA=95 0x71AF2=264 0x71AF6=131 0x71B06=192 0x71C2C=227 0x6A81C=227
0x893E2=227 0x89E54=216 0x71C0A=0 0x7241C=0 0x71C6E=0 0x71B4C=760
0x71BFC=380`. Stop reason for every run: 60,000-step limit. Stock and base
outputs are identical for all three modes.

### 4.2 `DispTaskProof <image> <ALL|ONE>` `[emulator]`

Stubs/seeds (from the harness): NOP `INT #0x40` (`2251`), stub `0x24D452`,
`0x6AB34`, `0x24D63C`; stub `0x725EA` (disp init) and `0x7265C` (disp draw) to
return 0; two saved CPU contexts on one `FrCPUState` with cooperative switch at
safe points (reflection on `FrEmulator.context`); tasks
`cc pc=0x71A18 sp=0x9D390000 rp=0x9D380020` and
`disp pc=0x71C90 sp=0x9D388000 rp=0x9D380024`; crafted state
`[0x9D290938]=0` (jump table `0xD2CCC` case 0, retry limit `0x60`),
`[0x9D290964]=0`, `[0x9D29092C]=1`, `[0x9D290820+4]=1`,
`[0x9D290974]=0xFFFFFFFF`, `0x9D290948=0`, 20 display entries cleared, no
state-2 descriptors; `sliceTicks=400`, `maxSlices=6000`, `submitEvery=3`,
`lostAtPts=32`, modelled codec ring/records as above.

| mode | stop reason (`[RUN]`) | `[SCHED]` | `[CODEC]` | `[RESULT]` |
|---|---|---|---|---|
| ALL (both images) | `[EMULATOR] slice limit 6000 reached (no exit code)` | `slices=6000 ticksCC=1203991 ticksDISP=1201050 unsafeSwitches=0 breakHits=0` | `submitted=1000 delivered=1000 dropped=0 firstLoss=none` | `exitCode=0 retryAtLastScan=0 retryAtGiveUp=-1 maxRetry=1 curPTS=998 wantsPTS=999` |
| ONE (both images) | `[EMULATOR] BreakPointCondition at slice 581, task 1, pc=0x9D380024` | `slices=582 ticksCC=116745 ticksDISP=116206 unsafeSwitches=0 breakHits=1` | `submitted=97 delivered=96 dropped=1 firstLoss=32 writeIdx=96` | `exitCode(0x9D29096C)=3 retryAtLastScan=96 retryAtGiveUp=97 maxRetry=97 curPTS=31 wantsPTS=32` |

ONE visits `[emulator]`: `0x71DCA=181 0x71E62=435 0x71E78=145 0x71EE8=290
0x72402=252 0x7241A=111 0x7241C=1 0x72432=3 0x7244A=64 0x72470=32
0x724A0=64 0x724B2=32 0x72514=32 0x7272C=64 0x7286A=32 0x7257E=2`;
`[RING] read=11 write=12`; `[PATTERN] firstObservedLoss=32 lossesTotal=3
lossesAfterFirst=2 subsAfterFirst=65 every-second-after-first=1
consecutive-loss-pairs-spacing-2=0`. This reproduces the retry/exit-3 path
`0x7241C` (log "slow media") under a modelled kernel/codec; `[camera]` exit
code 3 is a camera observation (`KNOWLEDGE-MAP.md` §11) and is **not** produced
by this emulator run on a camera. Stock and base outputs are identical.

---

## 5. DEDICATED SECTION — reader/chunk path with synthetic 6-frame data (parent's new requirement)

Harness: NEW `Agent4Path.java` (temp only). Args
`<image> <STOCK|ACCEPT6NEW> [newTableMemHex]`; runs used
`0x557300`. It loads the image into emulator RAM, applies the in-memory
candidate bytes (§2.1 `ACCEPT6NEW`) **only for the candidate runs**, and traces
PCs with `BreakPointCondition` breakpoints and `emu.onClockTick()` loops. Logs:
`path-stock-STOCK.log`, `path-base-STOCK.log`, `path-stock-ACCEPT6NEW.log`,
`path-base-ACCEPT6NEW.log`. **Stock and base logs are byte-identical within each
variant** (326/386 lines respectively, excluding `[INPUT]`), so the stock
control below holds for the decoded stock image and for MAIN24_HOOK alike.

### 5.0 Stubs, seeds and synthetic-input provenance (state exactly)

`[emulator]` common stubs/seeds: `DebuggableMemory(false)`,
`loadFile(image,0x40000,false)`, §0.3 maps and modelled region bases
`0x84000000`/`0x88000000`, `STOP=0x9D380020`, `SP0=0x9D390000`,
`INFO=0x9D381000`, `OUT=CTX=0x9D382000`, `FP=0x9D382C00`,
`FRAME4=0x9D382E00`, `OBJ=0x9D381000`, `S=0x9D290288`, `DESC=0x9D290998`.
**No stubs** other than the firmware's own empty logger `0x197C28`
(`[code]` `0x197C28` is `STM0/ENTER/LEAVE/ADDSP/RET`), the modelled region
bases and the harness sentinel `STOP`. No kernel/µITRON model: a traced run
stops if `INT #0x40` (`0x1F40`) is about to execute; no DMA, no external
interrupts, no codec hardware, no I/O-port model, no flash/SD, no camera.

Synthetic inputs and their provenance (all stated; **none** is presented as the
predicted size of a 6-frame group):
- `[INFO+0xD8]=6`: synthetic group length from the parent brief; the group
  length field is `[file_info+0xD8]` from `0x6799C` `[code]`.
- `[INFO+0xDC]=0`: synthetic 0/1 selector read at `0x6FC9A`.
- `[INFO+8]=0`, `[INFO+0xE0]=0xBB80`, `[INFO+0xE4]=0xBB800`,
  `[INFO+0xE8]=1`, `[INFO+0xEC]=0x1234`: synthetic pass-path values taken from
  the code's own compares at `0x6FD26`, `0x6FD34`, `0x6FD44`, `0x6FD7C`,
  `0x6FD9E`.
- `[INFO+0xF0]=0x2D00`: synthetic; this is the value the real audio-per-chunk
  code `0x67736-0x67860` produces in §5.2 (SECTION D) case A for
  `[CTX+0xCC]=0x61A8`, `[CTX+0xE0]=0x5DC0` `[emulator]`.
- halfword `[0x9D28FEA8]=1`: synthetic; read at `0x6FCF0` via the pointer
  `0x9D28FD30` written by the real getter `0x6ADBE` (`[code]`).
- `[FP-4]=0`, `R14=FP`, `R8=OUT/CTX`, `R9=INFO`, `SP`, `RP`: synthetic frame.
- Size inputs for the buffer checks: 1,519,088 = synthetic `PlayProof` small
  size; 2,095,842 = `[camera]` GOP720 largest 15-frame group
  (`KNOWLEDGE-MAP.md` §14); 3,145,728 = `0x300000` `[code]` constant;
  3,953,857 = `[camera]` stock-refused GOP (`KNOWLEDGE-MAP.md` §13);
  4,514,107 = `[camera]` exact largest measured 64 Mbps GOP (the "PLAY64 GOP"
  row of `PATCH-COMPARE-PROOF.md` §3 and `FIX-64MBPS-PLAYBACK.md` §3;
  `PLAYBACK-DEEP-DIVE.md` §6 quotes the 4.18–4.51 MB range);
  4,980,736 = `0x4C0000` and 6,291,456 = `0x600000` `[code]` capacity constants.
- Audio timescales: `R0=0xBB80`/`0x7530`, `[CTX+0xCC]=0x61A8`/`0x7530`/`0x3A98`,
  `[CTX+0xE0]=0x5DC0`, `[CTX+0xF0]=0xDEADBEEF` sentinel — `[code]` constants
  read from `0x67736`-`0x67860`; `0x9999` = synthetic unsupported value for
  the error case.

### 5.1 (a) STOCK CONTROL FIRST — stops at `0x6FC80` before buffer/audio code

`[emulator]` `path-<image>-STOCK.log`, SECTION A. Phase 1 from `0x6FC62` with
`[INFO+0xD8]=6`, breakpoints `0x6FC80`/`0x6FC9A`, 200-tick limit:

| tick | PC | event / registers |
|---|---|---|
| 4 | `0x6FC6A` | `ADD2 #-0x0C,R0`: `R0=6`, `R13=0x18` |
| 5 | `0x6FC6C` | `R0=0xFFFFFFFA` (−6) |
| 7 | `0x6FC70` | `BNC:D` taken; `R12=0x13` |
| 9 | `0x6FC80` | **TERMINAL breakpoint 0x6FC80**; `R0=0xFFFFFFFA`, `R12=0x13`, `R13=0xFFFFFFFA`, `R4=0` |

`[STOP] STOCK CONTROL phase1 … TERMINAL breakpoint 0x06FC80 ticks=9 finalPC=0x06FC80`.
Stop reason: **breakpoint `0x6FC80` (REJECT)**, not an exception, unmapped
memory, hardware poll, computed call, or tick limit. `[code]` the reject path
loads log string `0xD28F4` (`0x6FC80`), calls logger `0x197C28`
(`0x6FC8C`), sets `R4=0xFF` (`0x6FC8E CFF4`), loads `0x6FDC8` into `R12`
(`0x6FC90`), `JMP:D @R12` at `0x6FC96`, `EXTSB R4` at `0x6FC98`.

Phase 2 (continuation from `0x6FC80`, breakpoint `0x6FDC8`, 200-tick limit)
`[emulator]`: `0x6FC8C` (`R4=0xD28F4`, `R12=0x197C28`) → `0x6FC8E`
(`R4=0x000000FF`) → `0x6FC90` → `0x6FC96` (`R12=0x0006FDC8`) → `0x6FC98`
(`EXTSB`, `R4=0xFFFFFFFF`) → `0x6FDC8` at tick 25 (34 cumulative),
`RP=0x0006FC8E`. `[STOP] … TERMINAL breakpoint 0x06FDC8 ticks=25 finalPC=0x06FDC8`.
Stop reason: **breakpoint `0x6FDC8` (JMP target reached)**. `[code]` next
instructions are `0x6FDC8 LEAVE`, `0x6FDCA LD @R15+,RP`, `0x6FDCC LDM1`,
`0x6FDCE RET`; there is no kernel/caller model for that return, so phase 2
stops at the terminal breakpoint `0x6FDC8` without executing `RET`
(`RP=0x0006FC8E` at that breakpoint).

**Never reaches buffer/audio code** `[emulator]` non-observation: none of
`0x6E464`, `0x70C7E`, `0x70F52`, `0x7116E`, `0x70B20`, `0x67736`,
`0x6FDA6`, `0x6FDC4` appears in the `[PC]`/`[BP]` trace of phase 1 (or phase
2). `[code]` the reject branch at `0x6FC70` and the path
`0x6FC80`→`0x6FDC8` contain no direct branch to those addresses.
**Computed calls are not proof of absence:** `0x6FC7E JMP @R12` is a computed
jump on the *other* (valid-index) path, and this harness models no other task,
kernel scheduling or interrupt, so this is an executed-PC non-observation under
synthetic single-task state, not a camera-wide absence claim. `[CTX]` after the
run: `[R8+0x18]=6` (copied at `0x6FC68`); `[R8+0x1C]`…`[R8+0x38]` all `0`.

### 5.2 (b) CANDIDATE run with the acceptance change — exact stops and reasons

`[emulator]` `path-<image>-ACCEPT6NEW.log`, same seeds, 3 in-memory byte
changes (`0x2FC6A A540→A5A0`, `0x2FC6C C13C→C19C`,
`0x2FC76 000D2C60→00557300`) + 25-word table at `0x557300` (all
`verified=OK`; outside protected ranges). Start `0x6FC62`, breakpoints
`0x6FC9A`, `0x6FC80`, `0x6FDA6`, `0x6FDA8`, `0x6FDC4`, `0x6FDC8`, `0x6FDCE`,
`STOP`; terminal `0x6FDCE`, 2000-tick limit.

| tick | PC | event / registers | stop reason |
|---|---|---|---|
| 15 | `0x6FC9A` | **VALID**; `R12=0x0006FC9A`, `R13=0` (index 0 from new table), `R0=0` | breakpoint `0x6FC9A` (non-terminal) |
| — | `0x6FC9C`-`0x6FCA4` | `[R9+0xDC]=0` → `[R8+0x1C]=0`; `CMP #0,R0`, `BEQ:D 0x6FCC4` | none |
| — | `0x6FCC4`-`0x6FCD0` | `CALL:D 0x6ADBE` (real getter, **computed call that IS executed**, no stub needed): writes `0x9D28FD30` at `[R14-4]` | none |
| — | `0x6FCEA`-`0x6FD1E` | `LDUH [0x9D28FEA8]=1` → `R0=0`, `[R8+0x20]=0`; `[R8+0x24]=1`, `[R8+0x28]=0xBB80`, `[R8+0x30]=0xBB800`, `[R8+0x2C]=1` | none |
| 82 | `0x6FDA6` | `R13=0x34`, `R0=0x1234` (copied `[R9+0xEC]`→`[R8+0x34]`) | breakpoint `0x6FDA6` |
| 83 | `0x6FDA8` | `LDI:8 #0xF0,R13`; `LD @(R13,R9),R0` next | breakpoint `0x6FDA8` |
| 86 | `0x6FDC4` | `R13=0x38`, `R0=0x2D00` → `ST R0,@(R13,R8)` = `[R8+0x38]=0x2D00` (audio-per-chunk copy) | breakpoint `0x6FDC4` |
| 88 | `0x6FDC8` | `R4=0`, `LEAVE` | breakpoint `0x6FDC8` |
| 91 | `0x6FDCE` | `RET`; `R8=0`, `R9=0` restored from synthetic stack, `RP=0`, `SP=0x9D382C14` | **TERMINAL breakpoint 0x6FDCE** |

`[STOP] CANDIDATE validator path … TERMINAL breakpoint 0x06FDCE ticks=91
finalPC=0x06FDCE`. Exact reason: **terminal breakpoint at `0x6FDCE` (RET
instruction)**; no exception, no unmapped memory, no hardware poll, no
`INT #0x40`, no tick limit. `[CTX]` after the run:
`[R8+0x18]=0x00000006`, `+0x1C=0`, `+0x20=0`, `+0x24=1`, `+0x28=0xBB80`,
`+0x2C=1`, `+0x30=0x000BB800`, `+0x34=0x1234`, **`+0x38=0x2D00`**.
`[emulator]` non-observation: the buffer-check/layout/audio-per-chunk PCs are
not in this single traced run (they are run as separate entry points below);
computed calls are not proof of absence of other paths.

**Layout `0x6E464` (SECTION B)** `[emulator]`: stop reason
`breakpoint STOP=0x9D380020`, ticks 949 (stock control) / 952 (candidate);
37 slot values identical between control and candidate (R1-relative offsets as
§1.1); `region1 used 01C3C800 = 28.236 MB`, `region2 used 03ABB000 = 58.730
MB`, `region1<=0x4000000: true`; `[0x9D290280]=0`, `[0x9D290284]=0`,
`[0x9D2902BC]=88000000`, `[S+124]-[S+10C]=00C19000`. The 949-vs-952 tick
difference is `[unknown]` (the harness does not reset general registers between
sections); all printed slot values are identical.

**Three checks + 4th check (SECTION C)** `[emulator]`: seeds
`[OBJ+8]` = synthetic size, `R9`/`R8` = `OBJ`, descriptors and
`[0x9D291B70]`/`[0x9D291B78]` zeroed, 100-tick limit per check, pass/fail
breakpoints. 4th prologue `0x70A30`→`0x70AD6` stop reason: breakpoint
`0x70AD6`. `[LIMITS] [0x70C84]=[0x70F58]=[0x71174]=00300000`,
`[0x70ACA]=00300000`, `R11=8`, threshold `[R14-0xC]=002FFFF8` (3,145,720).
Every check stops at its printed breakpoint PC; no exception, no unmapped
memory, no tick-limit hit.

| size (B) / provenance | `0x70C82` | `0x70F56` | `0x71172` | `0x70B2A` |
|---|---|---|---|---|
| 1,519,088 synthetic PlayProof small | T `0x70CB4` | T `0x70F88` | T `0x711A4` | T `0x70B52` |
| 2,095,842 `[camera]` GOP720 largest 15-frame group | T | T | T | T |
| 3,145,728 `0x300000` `[code]` | T | T | T | **F `0x70B2A`** |
| 3,953,857 `[camera]` stock-refused GOP | F `0x70C8C` | F `0x70F60` | F `0x7117C` | F |
| 4,514,107 `[camera]` largest 64 Mbps GOP | F | F | F | F |
| 4,980,736 `0x4C0000` `[code]` | F | F | F | F |
| 6,291,456 `0x600000` `[code]` | F | F | F | F |

**Audio-per-chunk `0x67736-0x67860` (SECTION D)** `[emulator]`: seeds
`R0` synthetic timescale, `R8=CTX`, `[CTX+0xCC]`, `[CTX+0xE0]`,
`[CTX+0xF0]=0xDEADBEEF`, `R14=FP`, `SP`/`RP`; breakpoints `0x677AC`,
`0x6783A`, `0x6784E`, `0x67862`, `0x678A6`, `0x7AEC0`, `STOP`; 300-tick limit;
no stubs. Normal cases stop at **terminal breakpoint `0x7AEC0`** — the computed
call `CALL:D @R12` at `0x6786E` (`R12=0x7AEC0`), i.e. a **computed call needing
a kernel/codec stub**, not an exception or unmapped memory. Error case stops at
terminal breakpoint `0x678A6` (`LEAVE`). `0x67862` is a non-terminal breakpoint
(end of the `0x67736-0x67860` store code).

| case | R0 | `[CTX+0xCC]` | `[CTX+0xE0]` | intermediate BP | `[CTX+0xF0]` | stop PC / ticks / reason |
|---|---|---|---|---|---|---|
| A | `0xBB80` | `0x61A8` | `0x5DC0` | `0x67862` tick 34 (`R0=0x2D00`) | `0x00002D00` (11,520) | `0x7AEC0` / 42 / terminal BP (computed call) |
| B | `0xBB80` | `0x7530` | `0x5DC0` | `0x67862` tick 52 (`R0=0x2EEC`) | `0x00002EEC` (12,012) | `0x7AEC0` / 60 / terminal BP |
| C | `0xBB80` | `0x3A98` | `0x5DC0` | `0x67862` tick 58 (`R0=0x5DD8`) | `0x00005DD8` (24,024) | `0x7AEC0` / 66 / terminal BP |
| D | `0x7530` | `0x61A8` | `0x5DC0` | `0x67862` tick 23 | `0x00002D00` | `0x7AEC0` / 31 / terminal BP |
| E | `0xBB80` | `0x9999` | `0x5DC0` | `0x677AC` tick 27 (error log `0xD0B78`) | `0xDEADBEEF` (unchanged) | `0x678A6` / 50 / terminal BP (`LEAVE`, `R4=0xFFFFFFFF`) |

`[code]` the disassembly of `0x67736-0x67860` contains no load of
`[R9+0xD8]` or `[R8+0x18]` (group length): the values come from `[R8+0xCC]`
and `[R8+0xE0]`. `[emulator]` the same five audio results occur on stock control
and candidate, and on both images. Computed calls are not proof of absence of
other, non-executed paths.

**Setup-chain attempt `0x6F9DA`/`0x6F9E0` → `0x678AE` (SECTION E)**
`[emulator]`: seeds `R8=INFO`, `R14=FP`, `SP`/`RP`, no stubs beyond the real
logger, 300-tick limit; breakpoints `0x678AE`, `0x678C6`, `0x678F6`, `0x6795E`,
`0x6799C`, `0x7D224`, `0x6935E`, `0x7B45A`, `STOP`. PCs:
`0x6F9DA` (`LDI:32 #0x678AE,R12`) → `0x6F9E0 CALL:D @R12` → `0x678AE` (tick 5,
`R4=0x9D381000`, `RP=0x6F9E4`) → `0x678C6` (tick 16, `R12=0x7D224`,
`R14=0x9D38FFF4`, `SP=0x9D38FBDC`) → **`0x7D224` (tick 20, terminal)**.
`[STOP] … TERMINAL breakpoint 0x07D224 ticks=20 finalPC=0x07D224`. Exact
reason: **breakpoint at the computed `CALL:D @R12` target `0x7D224`**, a
file-table helper requiring a kernel/card model; not an exception, unmapped
memory, hardware poll, `INT #0x40` or tick limit. `[unknown]`: what
`0x7D224`/`0x7B45A` do; what would settle it: runtime reads / disassembly trace
of those functions with a card model (not done here).

### 5.3 (c) Stock vs candidate comparison for the same synthetic inputs

`[emulator]` what **changes**: the validator path for `[INFO+0xD8]=6` — stock
stops at `0x6FC80` (REJECT, `R4=0xFF`→`0xFFFFFFFF` after `EXTSB`, JMP
`0x6FDC8`), candidate stops at `0x6FDCE` via `0x6FC9A` and the audio-copy
`0x6FDA6`/`0x6FDC4` with `[R8+0x38]=0x2D00`; the candidate's `[R8+0x24]`,
`+0x28`, `+0x2C`, `+0x30`, `+0x34` are populated where stock's are 0.

`[emulator]` what **does not change**: 37 layout slots, region usage
(28.236 / 58.730 MB), `[0x70C84]`/`[0x70F58]`/`[0x71174]`/`[0x70ACA]`, R11=8,
4th threshold `0x2FFFF8`, every pass/fail PC of the three checks and 4th check
for all 7 stated sizes, all 5 audio-per-chunk results and stop PCs, and the
setup-chain attempt. `[emulator]` stock-image and base-image logs for each
variant are byte-identical. `[code]` the candidate's only byte changes are the
three immediates and the 25-word table (`§2.1`).

**Emulator limits for this section** (parent's (c)): no kernel (µITRON), no DMA,
no external interrupts, no real flash/SD, no codec hardware, no I/O-port model,
no camera. Sections B–E are **separate entry-point runs**, not one continuous
reader task: there is no task scheduler to carry execution from the validator to
`0x6E464`/`0x70xxx`/`0x67736`. `[emulator]` results are facts about stock/base
bytes under synthetic state, **NOT camera behaviour**.

### 5.4 (d) What remains `[unknown]` for this section and what would settle it

- **Whether a 6-frame 1080p24 clip plays on the camera** `[unknown]`; would
  settle: a flashed camera test (flash risk; not performed here), plus an actual
  recorded clip's `stsz`/GOP sizes (not produced here).
- **`0x7AEC0` and `0x7D224` behaviour** `[unknown]` (computed calls stopped at
  by the harness); would settle: disassembly of those functions plus a
  kernel/card/file-table model or runtime reads.
- **Unit and field width of `0x5001415C`/`0x5001495C`** `[unknown]`; would
  settle: codec hardware manual / register documentation; the `2×` arithmetic
  in `PATCH-COMPARE-PROOF.md` §4 is `[emulator]` only.
- **Which of the three/four size checks governs normal play on camera, real
  `R11` at `0x70B2A`, and the real `[R14+0x024]` selector** `[unknown]`;
  would settle: camera runtime reads / USB snapshots (`0x9D29096C`, ring state)
  on a real play.
- **Whether the audio code affects a 6-frame clip's sound on camera**
  `[unknown]`; `[camera]` GOP720 (15-frame) plays with sound
  (`KNOWLEDGE-MAP.md` §14); would settle: camera test with the candidate build.
- **What the 25-word table at `0x557300` is used for at runtime beyond
  `0x6FC74`** `[unknown]`; would settle: xref census of `0x00557300` and
  instruction-fetch reads in a boot-to-menu emulator run (not done here).
- **Why the layout run takes 949 vs 952 ticks** `[unknown]`; would settle: a
  layout run with all general registers reset before entry (not done here).

---

## 6. Emulator limits (deliverable e) — explicit

`[emulator]` This is the FR CPU emulator from
`tools/nikon-firmware-tools/Java/Emulator/batch_build/` with
`DebuggableMemory` and the listed harnesses. It has **no kernel (µITRON)** —
`INT #0x40` is NOPed or halts a traced run, `0x24D452`/`0x6AB34`/`0x24D63C`
are stubs; **no DMA**; **no external interrupts** (an `FrInterruptController`
object exists but no peripheral events are generated); **no real flash or SD**
(the image is loaded into RAM); **no codec hardware** (the `0x50014xxx`
"registers" are plain modelled RAM words; the codec is a synthetic ring feeder);
**no I/O-port model** (`0x50000119` etc. are not modelled); **no camera**.
The region bases `0x84000000`/`0x88000000`, the branch selector
`[R14+0x024]`, the file-info fields, the collected stream sizes, the timescales
and the group lengths are **synthetic seeds** whose provenance is stated above.
Breakpoint hits and pass/fail PCs are facts about stock/base **bytes** under
that synthetic state, **NOT camera behaviour**. Notably `[emulator]` the
`0x50014158` base is `0453C800` in the model while `[camera]`/`[code]` it is
`0x0053C800`; `[emulator]` the 37 slot addresses use the modelled R1.

No firmware build, no SD-card write, no flash, no USB, no commit/push, no
modification of any existing file. Only
`docs/playback-fix-study/4-emulator-proofs.md` was created in the repo.

---

## 7. Explicit `[unknown]` list by address (deliverable f)

| address / item | `[unknown]` | what would settle it |
|---|---|---|
| `0x6FC74`/`0x557300` new table | Runtime instruction-fetch / other xrefs to the new 25-word table; boot-to-menu reachability | boot-to-menu emulator run with instruction-fetch logging; xref census; camera test with flash risk (not performed) |
| `0x5001415C`, `0x5001495C` | Unit, field width, hardware ceiling, whether recording channel shares playback state | codec hardware manual; camera runtime reads of `0x50014xxx` |
| `0x70B2A`, `0x70ACA` | Real `R11` (harness models 8); which check governs normal play | camera/USB runtime reads during a real play |
| `0x70F56`, `0x71172` | Whether they are trick-play only on camera (`[doc claim]` `KNOWLEDGE-MAP.md` §9c) | camera test isolating normal vs trick play |
| `0x7AEC0`, `0x7D224`, `0x7B45A`, `0x6935E` | What these computed-call helpers do; no kernel/card model here | disassembly trace + kernel/card model + runtime reads |
| `0x63D02` case 0 (`0x63D16`) | Which capture mode selects case 0; whether the encoder honours 6 (`[unknown]`, `PLAYBACK-1080-GROUP6.md` §1.1) | trace `0x63FDE`/`0x6CB7E` mode index; record a clip and read its sample tables |
| `[file_info+0xD8]` source | Whether from `stss`/`stsz` etc. via `0x678AE`/`0x7B45A` | disassembly of `0x7B45A`/`0x7DC9E`; an actual clip's sample tables |
| `0x67736`-`0x67860`, `[R8+0x38]` | Whether audio-per-chunk value is correct for a 6-frame clip on camera | camera test with sound; `[camera]` GOP720 with sound is quoted, not reproduced |
| `0x9D325EF0` | Real boot value in a candidate build (harness seeds `[S+0x14]`) | camera runtime read / `0x69FA0` trace on a flashed build |
| `0xD2CAC`, `0xD2CCC` | Full consumer behaviour of the adjacent jump tables | disassembly of `0x70DAA` dispatcher and `0x71C90` cadence cases |
| `0x71A18`/`0x71C90` | Cause of the camera's alternating loss and exit code 3 (`[camera]`) | two-task emulator with real kernel/codec (not modelled here) plus camera USB snapshots |
| `0x6E464` layout tick difference 949/952 | Cause | layout run with all general registers reset |
| general | Whether any playback-program-flow change works on camera | camera test with flash risk (not performed); codec manual; runtime reads |

---

## 8. Tagged summary (≤300 words)

`[code]` Decoded stock (13,107,198 B) and base MAIN24_HOOK (13,107,200 B,
MD5 `a16c0fcc…`) differ at 2,496 bytes; base alone has patch 96
(`0x63D1A C0F4`), patch 100 hook (`0xD5C00`) and vector `0xDFFFC`. All 12
id94/id95 sites, `0x888C0/E2`, `0x6FC6A/C`, `0xD2C60` and `0x63D16` are stock
in base. `preflash.py` protects `0x40000-0x40E00`, `0xD4A38-0xD5C00`,
`0xD5C2C-0xDFFFC`; the parent's new table at mem `0x557300` is outside them and
all `FF` in both images.

`[emulator]` Stock control first: `PlayProof` on stock and base is 21/21 lines
identical (four 3 MB buffers at `S+014`–`020`, region1 `01C3C800` = 28.236 MB,
three checks accept 1,519,088 and `0x300000`, reject 4,514,107 / 4,980,736 /
4,980,737 / 6,291,456). `PatchCompareProof`'s first 546 non-input lines
(STOCK, ID94, ID95 sections) are identical on both images; the base run then
exits 1 at `orig mismatch id 8 mem 27A352`. `Group6Proof`/`MinProof` identical.
`Agent4Driver` (8 variants × 2 images) shows stock↔base differ **only** in
getter `0x63D02` case 1 (30 vs 15, patch 96). id94/id95/`PLAY64B` change the
layout, ceilings and window registers; `ACCEPT6C2`, `ACCEPT6NEW`, `REC6` change
only the validator or getter case 0. `DecodeLoopProof` (ALL/ALT/NONE) and
`DispTaskProof` (ALL/ONE) are identical on both images; ONE reaches
`exitCode(0x9D29096C)=3` at `0x7241C` under a modelled kernel/codec.

`[emulator]` Reader/chunk path: stock control with `[INFO+0xD8]=6` stops at
breakpoint `0x6FC80` (tick 9), then `0x6FDC8` (log `0xD28F4`, `R4=0xFF`→
`0xFFFFFFFF`, `JMP`), with no buffer/audio PCs in the trace. Candidate with the
three immediates + 25-word table reaches `0x6FC9A` (tick 15), `0x6FDA6/8`,
`0x6FDC4` (`[R8+0x38]=0x2D00`) and `RET` at `0x6FDCE` (tick 91); layout, all
checks, audio-per-chunk results and setup-chain stop (`0x7D224`) are unchanged.
`[unknown]` camera behaviour, codec hardware unit, helper semantics; settle by
flashed camera test (risk, not done), codec manual, runtime reads.

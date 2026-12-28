# 5. Emulator proofs: stock control first (agent E, 2026-12-27)

Contribution to `docs/WIDER-STUDY.md`. All harnesses, logs and generated tables live **only** in
`%USERPROFILE%\AppData\Local\Temp\opencode\wider-study\5\`. No firmware file was built, written,
flashed or copied; no SD card, USB, commit or push. "Apply changes in memory" below means
`DebuggableMemory` RAM only. The only file created in the repo is this document.

**Tags.** `[code]` = disassembly, patch DB or image bytes; `[emulator]` = a harness run;
`[camera]` = quoted camera observation from the project docs; `[doc claim]` = quoted project note;
`[unknown]` = not established, with the trace that would settle it. `[inference]` is never used
as an answer; no inferred cause or prediction is presented as a result. **Computed calls are NOT
proof of absence**: a breakpoint at a computed-call target only describes the seeded harness run.
`[emulator]` is never promoted to `[camera]`.

## 0. Setup, exact args

`[code]` Image sizes and hashes: stock `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`
= 13,107,198 B, MD5 `55B8ABEE663EA747D254BFF270EE95B1`; PLAY6B base
`%USERPROFILE%\Projects\d3200-mod\firmware\recovery\PLAY6B-main-program.bin` = 13,107,200 B,
MD5 `89A20BA54B7C09633A3052DF96DCAA0B` (matches the given MD5). The stock file is 2 B shorter.
`[code]` `mem = file_offset + 0x40000`, big-endian; patch DB `tools/d3200-0104-patches.json` has 102 ids.

`[code]` Compile/run (all paths absolute; `T` = the temp dir above,
`BB` = `%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\batch_build`):

```
set CP=%T%;%BB%\classes;%BB%\NikonEmulator.jar
javac -cp "%CP%" -d %T% <repo>\tools\fr-harness\WideProof.java
java  -cp "%CP%" WideProof <image>            # one arg: the image path
```

`[code]` `WideProof` (headers/stubs/seeds from the file itself): `DebuggableMemory(false)`,
`setLogMemoryMessages(false)`, `loadFile(new File(a[0]),0x40000,false)`, `FrCPUState(STOP)`,
`Platform(new MasterClock())`, `FrEmulator`, `emu.setContext(mem,cpu,new FrInterruptController(plat))`,
`emu.onClockTick()` loop. `BASE=0x40000`, `SP0=0x9D390000`, `STOP=0x9D380020`,
`OBJ=0x9D3A0000`, `PIC=0x8D000000`, `RZ=0x400F0000`, `JOB=0x9D3B0000`.
`[code]` Mapped RAM: `0x9D1B0000/0x10000`, `0x9D260000/0x10000`, `0x9D300000/0x30000`,
`0x9D380000/0x40000`, `0x9DA00000/0x10000`, `0x68000000/0x10000`, `0x40010000/0x10000`,
`0x400E0000/0x20000`.
`[code]` Seeds: `path=2..7` (R4), `OBJ` zeroed for 0x5100 B, `OBJ+0x18=PIC`, `0x40010000` 0x200 B
zeroed, `0x4001FF00` 0x80 B zeroed, `mem.store32(0x9D305098,size)` for `size=0..2`,
`R4=OBJ, R5=0x8E000000, R6=0x8E1FE000, R7=0`, `RZ` 0x80 B zeroed, `R4=1, R5=JOB+k*0xA0`
for `0x1A2258`.
`[code]` Exact PCs run: `0x52BD2`, `0x52EB8` (picture stage setup), `0x2413A8` (recording resize
job builder), `0x1A2258` (resize hardware register setup). `0x1ACB48` is stubbed but its job
struct is copied from the caller's stack frame (`fp=R4+0x104`).
`[code]` The 18 `SKIP` breakpoint addresses (stubbed: PC set to RP at the breakpoint):
`0x1A087E, 0x1A090E, 0x1AD7B6, 0x1AD80C, 0x1AD874, 0x1B5068, 0x24D522, 0x24D452, 0x1ACB48,
0x1AD0D0, 0x1A20E0, 0x1A3732, 0x1A2168, 0x1A364C, 0x1A366C, 0x1A368C, 0x1A36D4, 0x1A36AC`.
`[code]` The 3 `INTS` addresses are `INT #0x40` instructions (`0x52EAC`, `0x241530`, `0x24153C`),
skipped by `PC=at+2`: [`d3200-b1-full.asm` lines 32955, 687285, 687291]. `[code]` `0x1A3732`
loads `#0x50000000` into R5 (codec-space value). `[code]` Tick limit 500000 per `run()`.

`[emulator]` Both `java -cp ... WideProof <stock>` and `java -cp ... WideProof <PLAY6B>` exit 0
with empty stderr; logs `stock-wideproof.txt` (24,602 B UTF-16LE; `stock-wideproof.utf8.txt`
12,300 B), `play6b-wideproof.txt` (24,618 B; `.utf8.txt` 12,308 B), 108 data lines each.

## 1. (a) STOCK CONTROL FIRST

### 1.1 Exact stock control output

`[emulator]` Path 2 and path 5 (the 1116-row 1080p entries) are byte-identical to each other in
the stock run. Verbatim lines from `stock-wideproof.utf8.txt` lines 1-18:

```
path 2: raw in 1984 x 1120 (start 7,10 of 1992 x 1126), preview 640 x 360, ratios 396/398 793/796
    picture 1984 x 1116, line 1984, engine line 1984, colour at +21E800, end +3333120 of 4128768 ok
    recording size 0:
    brightness: source pitch 1984, 1984 x 1116 at 8D000001 -> pitch 1920, 1920 x 1080 at 8E000000
    colour    : source pitch 1984, 992 x 558 at 8D21E801 -> pitch 1920, 960 x 540 at 8E1FE000
    hardware brightness: ratio 264/256 across, 264/256 down, out 1920 x 1080, lines 1984/1920, reads about 1980 x 1113 of 1984 x 1116 ok
    hardware colour    : ratio 264/256 across, 264/256 down, out 960 x 540, lines 1984/1920, reads about 990 x 556 of 992 x 558 ok
```

`[emulator]` All six paths, stock control, exact (picture; end/slot; size-0 brightness ratio and
area read):

| path | picture | line | colour at | end of 4128768 | ratio across/down (size 0) | area read | flag |
|---|---|---|---|---|---|---|---|
| 2 | 1984x1116 | 1984 | +21E800 | +3333120 | 264/264 | 1980x1113 | ok |
| 3 | 1984x670 | 1984 | +145800 | +1999872 | 264/158 | 1980x666 | ok |
| 4 | 1984x1322 | 1984 | +283400 | +3952128 | 264/313 | 1980x1320 | ok |
| 5 | 1984x1116 | 1984 | +21E800 | +3333120 | 264/264 | 1980x1113 | ok |
| 6 | 1984x670 | 1984 | +145800 | +1999872 | 264/158 | 1980x666 | ok |
| 7 | 1984x1322 | 1984 | +283400 | +3952128 | 264/313 | 1980x1320 | ok |

`[emulator]` Stock control stop reasons (from the instrumented equivalent `WideVariants`, which
produces a byte-for-byte identical 108-line data block — verified by exact diff):

```
[STOPREASONS] INT-SKIP 052EAC              6
[STOPREASONS] INT-SKIP 241530              18
[STOPREASONS] INT-SKIP 24153C              18
[STOPREASONS] RETURN-STOP 0x9D380020       66
[STOPREASONS] SKIP-STUB 1A087E             42
[STOPREASONS] SKIP-STUB 1A090E             42
[STOPREASONS] SKIP-STUB 1A20E0             36
[STOPREASONS] SKIP-STUB 1A2168             36
[STOPREASONS] SKIP-STUB 1A364C             36
[STOPREASONS] SKIP-STUB 1A366C             36
[STOPREASONS] SKIP-STUB 1A368C             36
[STOPREASONS] SKIP-STUB 1A36AC             36
[STOPREASONS] SKIP-STUB 1A36D4             36
[STOPREASONS] SKIP-STUB 1A3732             36
[STOPREASONS] SKIP-STUB 1ACB48             18
[STOPREASONS] SKIP-STUB 1AD0D0             18
[STOPREASONS] SKIP-STUB 1B5068             84
[STOPREASONS] SKIP-STUB 24D452             36
[STOPREASONS] SKIP-STUB 24D522             6
[STOPREASONS] total ticks=44621 exceptions=0 tick-limit=0 unmapped-memory-count=0 hardware-poll-skip-stubs=126
```

`[emulator]` `hardware-poll-skip-stubs` is the harness's own classification of the three SKIP
addresses `0x1B5068`, `0x24D452`, `0x24D522`; it is a stop-reason category, not a claim about
hardware. The `0x1ACB48` category is the computed-call stub where the resize job is captured.

### 1.2 PLAY6B base image

`[emulator]` `WideProof` on the PLAY6B base exits 0, empty stderr, 108 data lines. Exact diff
against stock control (`difflib.unified_diff`, 35 diff lines, 4 changed lines):

- `path 2`: `start 7,10` -> `start 7,2014`; `regs ... 18=A ...` -> `18=7DE`.
- `path 5`: same two changes.
- All 104 other data lines are identical, including every picture size, colour offset, slot end,
  ratio, area read and job address.
`[code]` Those four changed fields are the picture-stage horizontal start `0x40010018`, fed from
engine table +A at file `0x31ECF2` / `0x31ED5E` (mem `0x35ECF2` / `0x35ED5E`); `0x7DE` = 2014.
`[code]` Patch id 90 changes exactly those two halfwords from `000A` to `07DE`.
`[emulator]` Control: `WideVariants <stock> ch_id90.txt STOCK+90` gives 108 data lines
**identical** to `WideVariants <PLAY6B> - PLAY6B-CTRL` (exact equality True). So the entire
`WideProof` difference between stock and PLAY6B is reproducible from id 90 bytes alone.

### 1.3 Do patches 100 / 101 / 102 change any WideProof output?

`[code]` Exact in-memory sites (from the patch DB, `mem = file_offset + 0x40000`):

| id | file_off | mem | orig | new | len |
|---|---|---|---|---|---|
| 100 | 0x095C00 | 0x0D5C00 | `FFFFFFFF...` (44 B) | hook code (44 B) | 44 |
| 100 | 0x09FFFC | 0x0DFFFC | `00040000` | `000D5C00` | 4 |
| 101 | 0x02FC6B | 0x06FC6B | `40` | `A0` | 1 |
| 101 | 0x02FC6D | 0x06FC6D | `3C` | `9C` | 1 |
| 101 | 0x02FC77 | 0x06FC77 | `0D2C60` | `557300` | 3 |
| 101 | 0x517300 | 0x557300 | `FFFFFFFF...` (100 B) | jump table (100 B) | 100 |
| 102 | 0x023D17 | 0x063D17 | `C4` | `64` | 1 |

`[emulator]` `WideVariants <stock> ch_100_101_102.txt` applies and verifies all 7 changes in RAM
(no file written), then runs the full `WideProof` flow. Both `STOCK+100_101_102` and
`STOCK+101_102` produce **108 data lines byte-for-byte identical** to `STOCK-CTRL`; the entire
`[STOPREASONS]` block is identical too, including `total ticks=44621`, `exceptions=0`,
`tick-limit=0`. `[emulator]` So patches 100/101/102 change **no** `WideProof` output. This is a
statement about the harness's seeded, reachable outputs only: no claim that those bytes are absent
from any other camera path (computed calls are not proof of absence).
`[code]` PLAY6B differs from stock at 2,602 byte offsets in 936 contiguous ranges
(`stock-vs-play6b-diff.txt`), including all 105 patch-101 bytes, 1 patch-102 byte and 46
patch-100 bytes. Patch 100 has 48 site bytes but only 46 of its patch bytes differ from stock:
`0x09FFFC`/`0x09FFFF` are `00` in stock, in the patch (`000D5C00`) and in PLAY6B (`000D5C00`).
`[emulator]` `WideProof` on the real
PLAY6B image still gives only the 4 id-90 lines as differences, consistent with the 101/102/100
control above.

### 1.4 Other harnesses run on both images (exact, for the (d) checks)

`[emulator]` `PlayProof <image>` (one arg = image) exits 0 on both, and its 21 output lines are
**identical** between stock and PLAY6B (`stock-playproof.txt`, `play6b-playproof.txt`):

```
file buffer     at region +        0
work            at region +        0
area 0x08       at region +     A410
area 0x0C       at region +    3C800
area 0x10       at region +   43C800
group buffer 0  at region +   53C800
group buffer 1  at region +   83C800
group buffer 2  at region +   B3C800
group buffer 3  at region +   E3C800
area 0x24       at region +  113C800
area 0x28       at region +  123C800
area 0x104      at region +  1A3C800
region 1 used 1C3C800 of 4000000 (28.2 MB of 64.0), fits: true
region 2 used 58.7 MB
0x71550 returns the four group buffers: true
group of 1519088 bytes accepted: true true true
group of 3145728 bytes accepted: true true true
group of 4514107 bytes accepted: false false false
group of 4980736 bytes accepted: false false false
group of 4980737 bytes accepted: false false false
group of 6291456 bytes accepted: false false false
```

`[code]` `PlayProof` seeds: mapped regions `0x9D1E0000`, `0x9D260000`, `0x9D310000`,
`0x9D380000/0x20000`, `0x9D970000/0x80000`, `0x68000000`, `0x00D40000/0x40000`;
`0xD40000..0xD7FFFF = 0xFFFFFFFF`; `0x9D31EEDC=0x84000000`, `0x9D31EED8=0x88000000`;
runs layout `0x6E464`, getter `0x71550`, and the three compares `0x70C7E/0x70F52/0x7116E`
(seeded object `0x9D381000` with +8 = synthetic stream size). Stop reasons: breakpoint at STOP
(`0x9D380020`) for layout/getter runs, breakpoint at pass/fail for the compares; tick limits
3,000,000 and 100 ticks respectively; none hit.

`[emulator]` `PatchCompareProof <stock> <patchDB>` exits 0 (164,418 B log,
`stock-patchcompare.txt`): `[DB]` counts id 8 = 1, 24 = 72, 40 = 18, 94 = 12, 95 = 14; four
builds STOCK/ID94/ID95/ID95+CTRL with 0/12/14/105 in-memory sites each, ending
`[END] all patch application was in DebuggableMemory after loadFile; no file written`.
`[emulator]` `PatchCompareProof <PLAY6B> <patchDB>` exits 1 with
`java.lang.RuntimeException: orig mismatch id 8 mem 27A352: 2A30 != 0384`, i.e. PLAY6B already
contains patch 8, so that harness's DB-relative `orig` check cannot be reused on the PLAY6B base.
`[code]` `PatchCompareProof` is about playback buffers/ids 94/95, not wide-video tables; no wide
patch set was applied through it.

## 2. (b) IN-MEMORY VARIANTS ONLY

`[code]` New harness (temp only, not in the repo): `WideVariants.java`, a verbatim copy of the
`WideProof` flow plus (i) an in-memory patch applier and (ii) explicit stop-reason bookkeeping.
`java WideVariants <image> <changesFile|-> <label>`; change-file syntax
`id memHex origHex patchHex`, one change per line; writes bytes **only** with
`mem.store8/store16/store32` (1/2/4-byte sites) or byte-wise `store8` (longer sites); verifies
`orig` before and `new` after, otherwise throws `ORIG MISMATCH` / `VERIFY FAILED`. Tick limit
500000 per `run()`, and any `Throwable` from `onClockTick()` is recorded as `EXCEPTION`.
Full changed-byte lists: **Appendix A**. Full per-path/size results: **Appendix B**.

`[code]` Seeds and stubs for `WideVariants` are exactly the `WideProof` seeds listed in §0 plus
the RAM patch sites; `SP0=0x9D390000`, `RP=STOP=0x9D380020`, `FrInterruptController` constructed
but no external interrupt is raised.

`[emulator]` Main variants, exact path-2 results (path 5 identical; full six-path data in
Appendix B). `ratio` is the size-0 brightness ratio; `area` the size-0 brightness area read;
`end/slot` the picture-end flag printed by the harness:

| variant (base = stock unless prefixed PLAY6B) | changed sites | picture | ratio | area read | end/slot | flag |
|---|---|---|---|---|---|---|
| STOCK-CTRL | 0 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| PLAY6B-CTRL | 0 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| STOCK+100_101_102 | 7 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| STOCK+101_102 | 5 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| STOCK+90 | 2 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| STOCK+62 (narrow) | 10 | 1792x1116 | 238/264 | 1785x1113 | +3225600/4128768 | ok |
| PLAY6B+62 | 10 | 1792x1116 | 238/264 | 1785x1113 | +3225600/4128768 | ok |
| STOCK+62_98 | 12 | 1792x1116 | 238/264 | 1785x1113 | +3225600/4128768 | ok |
| STOCK+63_64 (wide A 2432) | 20 | 2432x1116 | 324/264 | 2430x1113 | +4085760/4128768 | ok |
| PLAY6B+64 | 14 | 2432x1116 | 324/264 | 2430x1113 | +4085760/4128768 | ok |
| STOCK+63_64_98 | 22 | 2432x1116 | 324/264 | 2430x1113 | +4085760/4128768 | ok |
| STOCK+65_66_67 (2240) | 21 | 2240x1116 | 298/264 | 2235x1113 | +3763200/4128768 | ok |
| PLAY6B+66 | 14 | 2240x1116 | 298/264 | 2235x1113 | +3763200/4128768 | ok |
| STOCK+65_66_67_98 | 23 | 2240x1116 | 298/264 | 2235x1113 | +3763200/4128768 | ok |
| STOCK+98 | 2 | 1984x1116 | 264/264 | 1980x1113 | +3333120/4128768 | ok |
| STOCK+trial1984x1052 | 24 | 1984x1052 | 264/249 | 1980x1050 | +3142656/4128768 | ok |
| STOCK+trial2496x1052 | 24 | 2496x1052 | 332/249 | 2490x1050 | +3953664/4128768 | ok |
| STOCK+trial2560x1052 | 24 | 2560x1052 | 341/249 | 2557x1050 | +4055040/4128768 | ok |
| STOCK+trial2432x1116 | 24 | 2432x1116 | 324/264 | 2430x1113 | +4085760/4128768 | ok |
| STOCK+trial2240x1116 | 24 | 2240x1116 | 298/264 | 2235x1113 | +3763200/4128768 | ok |
| STOCK+trial2560x1116 | 24 | 2560x1116 | 341/264 | 2557x1113 | +4300800/4128768 | **TOO BIG** |

`[emulator]` Slot arithmetic: 2432 design ends 43,008 B before the 4,128,768-B slot; 2240 design
ends 365,568 B before it; 2560x1116 exceeds it by 172,032 B (2 `TOO BIG` flags: paths 2 and 5).
`[emulator]` `[doc claim]` cross-check: these numbers reproduce the documented stock/narrow/2496/
2560/2432/2240 figures and `KNOWLEDGE-MAP.md` line 320's "ratio 298/256 across" (printed here
`298/256 across`), without restating the docs as proof.

`[emulator]` "Reads outside its picture" checks: for every variant above except
`STOCK+trial2560x1116`, `TOO BIG count=0, READS TOO FAR count=0, ok count=42` (42 = 6 picture
lines + 36 hardware lines). For `STOCK+trial2560x1116`: `TOO BIG count=2,
READS TOO FAR count=0, ok count=40`. No variant printed `READS TOO FAR`.

`[emulator]` Exact stop reasons for every successful variant: all breakpoint counts listed in
§1.1 are identical across every variant (`INT-SKIP 052EAC=6`, `241530=18`, `24153C=18`,
`RETURN-STOP=66`, and all 18 `SKIP-STUB` counts unchanged, `hardware-poll-skip-stubs=126`);
only `total ticks` differs in some variants: 44,621 for the baseline/id62/id63_64/id98/
trial2432x1116/trial2560x1116 groups, 44,745 (+124) for `STOCK+65_66_67`,
`STOCK+65_66_67_98`, `PLAY6B+66`, `STOCK+trial1984x1052`, `STOCK+trial2496x1052`,
`STOCK+trial2560x1052`, `STOCK+trial2240x1116`. `exceptions=0`, `tick-limit=0`,
`unmapped-memory-count=0` in all successful runs. So every successful stop is a **breakpoint**
(return-to-STOP, INT skip or SKIP/computed-call stub); no exception, no unmapped-memory stop, no
hardware poll and no tick-limit stop occurred. Note `DebuggableMemory` auto-maps unallocated
pages on load/store, so `unmapped-memory-count=0` is a property of the memory model, not evidence
that the addresses exist on the camera.

`[emulator]` Exact register dump (`0x40010000`+0x200 and `0x4001FF00`+0x80, path 2) for the stock
control:

```
regs 4=1 6=1804 A=404 E=4 10=7C0 12=460 16=7 18=A 24=280 26=168 48=7C8 4A=466 10A=FFFF 11E=800 126=800 12E=800 14A=18C 14C=18E 14E=319 150=31C 152=280 154=168 16A=8000 16C=8000 16E=5 170=1005 1D0=11D6 1D2=11D6 1D4=11D6 1D6=A16 FF00=1 FF02=F00 FF04=2011 FF06=1222 FF10=8D00 FF14=8D21 FF16=E800 FF18=8D21 FF1A=E800 FF1E=7C0 FF22=5000 FF24=4 FF26=D800 FF28=7 FF2A=3000 FF2C=280 FF2E=140 FF5E=A16 FF76=7C0
```

`[emulator]` Path-2 dumps for `STOCK+62` (`10=700 ... 14A=166 14E=2CC ... FF1E=700 ...`),
`STOCK+63_64` (`10=980 ... 14A=1E6 14E=3CC ... FF14=8D29 FF16=9000 ... FF1E=980`),
`STOCK+65_66_67` (`10=8C0 ... 14A=1C0 14E=380 ... FF14=8D26 FF16=4800 ... FF1E=8C0`),
`STOCK+98` (`18=6EE`), and `STOCK+trial2560x1052` (`10=A00 12=420 48=A08 4A=426 14A=200
14C=177 14E=400 150=2EE ... FF14=8D29 FF16=4000 ... FF1E=A00`) are recorded verbatim in
`register-dumps.txt` and in each `out-<variant>.txt`; the complete dump for all six paths and all
variants is in the `out-*.txt` logs.

`[emulator]` PLAY6B-base variants that **cannot** be applied as documented (stop reason:
`ORIG MISMATCH` exception thrown by the patch applier before any routine ran; no bytes beyond the
verified prefix were changed):

| changes | exact error | what PLAY6B holds at that site |
|---|---|---|
| `PLAY6B+63_64` | `ORIG MISMATCH id=63 mem=2A2308 expected=0813EE00 got=0817DC00` | id 68 chip-2 word |
| `PLAY6B+65_66_67` | `ORIG MISMATCH id=65 mem=2A2308 expected=0813EE00 got=0817DC00` | id 68 chip-2 word |
| `PLAY6B+67` | `ORIG MISMATCH id=67 mem=1DBB86 expected=0800 got=0FE0` | id 70 row length 4064 |
| `PLAY6B+98` | `ORIG MISMATCH id=98 mem=35ECF2 expected=000A got=07DE` | id 90 start 2014 |
| `PLAY6B+90` | `ORIG MISMATCH id=90 mem=35ECF2 expected=000A got=07DE` | id 90 already applied |

`[emulator]` `PLAY6B+62`, `PLAY6B+64` and `PLAY6B+66` (picture-table-only patch sets) apply and
run cleanly; their results are in the table above.

### 2.1 Synthetic trial tables (documented 2560 / 2496 / 2432 / 2240 sizes)

`[code]` Field layout derived from the stock tables and the patch DB, then verified by the runs:
picture table `0x35D738` has its path-2 width at `0x35D748` and path-5 width at `0x35D784`
(0x3C apart); colour words are `width-0xC` and `width-0x8`, height is `width+2`. Engine table
`0x35ECE8` entry for path 2 and `0x35ED54` for path 5, fields `+4` width, `+6` engine rows,
`+C` width+8, `+E` rows+6, `+14/+16/+18/+1A` preview ratios. Stock path-2 values: width
`0x07C0`, height `0x045C`, rows `0x0460`, ratios 396/398/793/796.
`[code]` Synthetic trial values were computed as `colour = pitch * engine_rows`, and preview
ratios as `floor(256*width/1280)`, `floor(256*rows/720)`, `floor(256*width/640)`,
`floor(256*rows/360)`; for `2560x1116` the preview ratios are 512/398/1024/796. These are
**synthetic in-memory table variants**, not a patch set in the DB and not a firmware build; their
exact 24 sites are in Appendix A (`ch_trial*`). `[emulator]` The runs confirm the intended picture
sizes and that paths 3, 4, 6, 7 stay stock (`1984x670`, `1984x1322`). `[code]` The documented
2560x1116 slot change (`0x13A3BA` = `0x420000` instead of stock `0x3F0000`) was **not** applied
in any variant here; it is only listed as a 4-byte site in the overlap check (§5).

## 3. (c) Codec pitch accessor, real routines, synthetic args

`[code]` Disassembly (`d3200-b1-full.asm` lines 128687-128701), mem addresses:

```
0008A974  9F80 5001 410C LDI:32  #0x5001410C,R0
0008A97A  0501           LDUH    @R0,R1
0008A97C  9F82 FFFF F800 LDI:32  #0xFFFFF800,R2
0008A982  8221           AND     R2,R1
0008A984  9B02 07FF      LDI:20  #0x007FF,R2
0008A988  8224           AND     R2,R4
0008A98A  9241           OR      R4,R1
0008A98C  9F20           RET:D
0008A98E  1501           STH     R1,@R0
0008A990  9F8C 5001 410C LDI:32  #0x5001410C,R12
0008A996  05C4           LDUH    @R12,R4
0008A998  9B00 07FF      LDI:20  #0x007FF,R0
0008A99C  9F20           RET:D
0008A99E  8204           AND     R0,R4
```

`[code]` Exact instruction-immediate sites: `0x8A97C` (6 bytes, `9F82FFFFF800`, file `0x04A97C`),
`0x8A984` (4 B, `9B0207FF`, file `0x04A984`), `0x8A998` (4 B, `9B0007FF`, file `0x04A998`).
These bytes are identical in stock and PLAY6B (read from both images).
`[code]` LDI:20 encoding: `FrInstructionSet.java` line 1211 + `FrStatement.java` format C,
`imm = ((opcode>>4)&0xF)<<16 | next16`; so widening within 16 bits changes only the imm16 word.

`[code]` New harness `PitchProof.java`: `java PitchProof <image> <changesFile|-> <label>`.
Seeds: `mem.map(0x50010000,0x10000,true,true,true)` zeroed 0x10000 B (the codec register
`0x5001410C` is **synthetic RAM**, no codec hardware), `mem.map(0x9D380000,0x10000,...)`,
`SP=0x9D390000`, `RP=STOP=0x9D380020`, `R4` = pitch argument; initial halfword seeded at
`0x5001410C` by `mem.store16`; one breakpoint at `STOP`; tick limit 10,000 ticks per run.
`[code]` Exact PCs: setter entry `0x8A974`, `LDI:32` @`0x8A97C`, `AND R2,R1` @`0x8A982`,
`LDI:20` @`0x8A984`, `AND R2,R4` @`0x8A988`, `OR` @`0x8A98A`, `RET:D` @`0x8A98C`,
delay-slot `STH` @`0x8A98E`; getter entry `0x8A990`, `LDI:20` @`0x8A998`, `RET:D` @`0x8A99C`,
delay-slot `AND` @`0x8A99E`; return breakpoint `0x9D380020`.
`[emulator]` 6 initial values (`0x0000, 0x07FF, 0xF800, 0xFFFF, 0xA5A5, 0x1234`) x 5 pitches
(1984, 2048, 2240, 2560, 4095) = 30 pairs x 2 runs = 60 `BREAK-STOP 9D380020` stops,
`totalTicks=660`, `exceptions=0`, `tick-limit=0` for every variant (stock and PLAY6B).
`[emulator]` `PITCH-STOCK` rows == `PITCH-PLAY6B` rows (exact equality); likewise for the
12-bit and 13-bit variants. Full 30-row tables for all variants: **Appendix C**.

`[emulator]` Stock bytes, exact results (init `0x0000`; `reg_after` = halfword at `0x5001410C`,
`R4@set` = R4 after `AND R2,R4`, `R4@get` = getter return, `R0@get` = getter mask in R0,
`R2` = setter mask after `0x8A984`):

| init | pitch | reg_after | R1@set | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0x0000 | 2048 | 0x0000 | 0x0000 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0x0000 | 2240 | 0x00C0 | 0x00C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0x0000 | 2560 | 0x0200 | 0x0200 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0x0000 | 4095 | 0x07FF | 0x07FF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |

`[emulator]` With init `0xA5A5` the high bits survive (`0xA7C0, 0xA000, 0xA0C0, 0xA200, 0xA7FF`
for the five pitches), and the getter returns only the low 11 bits
(`0x07C0, 0x0000, 0x00C0, 0x0200, 0x07FF`). `[code]` `STH` stores only 16 bits, so the
`0xFFFFF800` clear mask's upper bits are discarded before the store.

`[emulator]` In-memory widening variants (exact changed bytes in Appendix A):

| variant | `0x8A97C` | `0x8A984` | `0x8A998` | reg_after for init 0x0000, pitches 1984/2048/2240/2560/4095 | R4@get | R0@get |
|---|---|---|---|---|---|---|
| PITCH-STOCK-12 | `9F82FFFFF000` | `9B020FFF` | `9B000FFF` | 0x07C0 / 0x0800 / 0x08C0 / 0x0A00 / 0x0FFF | equal to reg_after | 0x0FFF |
| PITCH-STOCK-13 | `9F82FFFFE000` | `9B021FFF` | `9B001FFF` | 0x07C0 / 0x0800 / 0x08C0 / 0x0A00 / 0x0FFF | equal to reg_after | 0x1FFF |
| PITCH-STOCK-16 | `9F82FFFF0000` | `9B02FFFF` | `9B00FFFF` | 0x07C0 / 0x0800 / 0x08C0 / 0x0A00 / 0x0FFF | equal to reg_after | 0xFFFF |
| PITCH-STOCK-12-setteronly | `9F82FFFFF000` | `9B020FFF` | unchanged `9B0007FF` | 0x07C0 / 0x0800 / 0x08C0 / 0x0A00 / 0x0FFF | 0x07C0 / 0x0000 / 0x00C0 / 0x0200 / 0x07FF | 0x07FF |
| PITCH-STOCK-12-getteronly | unchanged `9F82FFFFF800` | `9B020FFF` | `9B000FFF` | 0x07C0 / 0x0800 / 0x08C0 / 0x0A00 / 0x0FFF | equal to reg_after | 0x0FFF |

`[emulator]` `PITCH-PLAY6B-12` == `PITCH-STOCK-12` and `PITCH-PLAY6B-13` ==
`PITCH-STOCK-13` (30-row exact equality). `[emulator]` All 9 PitchProof runs ended in
`BREAK-STOP 9D380020` (60 stops each), `exceptions=0`, `tick-limit=0`.

`[emulator]` These are facts about **bytes under synthetic state**: the real setter/getter were
executed, but `0x5001410C` was plain RAM seeded by the harness. **No claim that the codec
hardware accepts a wider pitch.** `[unknown]` Whether the hardware field at `0x5001410C` is only
11 bits; settle with the SoC/codec register manual or a camera-side register read/trace
(not performed; no USB). `[code]` Largest value any stock caller loads into R4 before
`CALL @R12 ; 0x0008A974` is `0x780` = 1920 (`0x8833C`), with `0x500` = 1280 (`0x8836E`) and
`0x280` = 640 as the others.

## 4. Encoder path with synthetic wide sizes (exact stop reasons)

`[code]` Disassembly around the driver (`d3200-b1-full.asm` lines 135559, 135601):
`0xAD2C8` starts `STM1 (R8,R9,R10,R11)`, loads `0xC745C`/`0xC74A4` into R8/R9, copies 16 words
from `0xF56DC` to the frame, calls `0xAD148`, then reads `R10+0x98`, subtracts 1, and at
`0xAD322` does `JMP @R12` through the word at `0xF56EC+4*index`. Case `0xAD332` is
`LDI:20 #0x00780,R0` / `STH R0,@R8` (`0xC745C` = 1920), `LDI:20 #0x00440,R0` (1088),
`BRA:D 0xAD400` where `STH R0,@(R13,R8)` writes `0xC745E`.

`[code]` New harness `EncoderProof.java`:
`java EncoderProof <image> <label> <seedJumpTable 0|1> <widen 0|1> <seedCfg 0|1>`.
Seeds: mapped `0x9D380000`, `0x9D390000`, `0x9D3C0000`, `0xF50000` (each 0x10000);
synthetic object `OBJ=0x9D3C0000` with `+0x98=2` (jump index 1), `+0x9C=0`, `+0x40=0`,
`+0x48=0`; `R4=OBJ`, `SP=0x9D390000`, `RP=STOP`; breakpoints at `0xAD30A`, `0xAD322`,
`0xAD332`, `0xAD400`, `STOP`, `0xAD148`, `0xAD3F4`, `0xAD4BC`; tick limit 20,000.
Optional seeds (all in RAM, stated explicitly): `mem.store32(0xF56F0,0x000AD332)` (the jump-table
word read by `JMP @R12`); `mem.store32(0xC74A0,1)` (loaded image bytes there are `0x97744031`);
`widen=1` sets the `LDI:20` immediate at `0xAD334` (file `0x06D334`) from `0780` to `0A00`
(2560), leaving `0xAD33A` = `0440`.

`[emulator]` Exact results:

| label | seeds | outcome / stop reason | stops | CFG `0xC745C`/`+2` | ticks | exceptions |
|---|---|---|---|---|---|---|
| ENC-STOCK | none | `EXCEPTION java.lang.NoClassDefFoundError pc=82A84938` (emulator `NullPointerException` in `loadInstruction16`, unmapped executable page) | `BREAK 0AD30A`, `BREAK 0AD148` | `0xF106/0xC722` | 51 | 1 |
| ENC-PLAY6B | none | same exception at `pc=82A84938` | same | `0xF106/0xC722` | 51 | 1 |
| ENC-STOCK-cfg | `0xC74A0=1` | `EXCEPTION ... pc=FFFFFFFF` (jump table word `0xF56F0` is `0xFFFFFFFF` in the loaded image) | `BREAK 0AD148, 0AD30A, 0AD322` | `0x05A0/0x0440` (from `0xAD148`) | 399 | 1 |
| ENC-PLAY6B-cfg | `0xC74A0=1` | same `pc=FFFFFFFF` exception | same | `0x05A0/0x0440` | 399 | 1 |
| ENC-STOCK-seed-cfg | both seeds | `BREAK 0AD400` | `0AD148, 0AD30A, 0AD322, 0AD332, 0AD400` (1 each) | `0x0780/0x0440` | 406 | 0 |
| ENC-STOCK-seed-cfg-w2560 | both seeds + widen | `BREAK 0AD400` | same | `0x0A00/0x0440` | 406 | 0 |
| ENC-PLAY6B-seed-cfg-w2560 | both seeds + widen | `BREAK 0AD400` | same | `0x0A00/0x0440` | 406 | 0 |

`[emulator]` Exact trace of `ENC-STOCK-seed-cfg-w2560`: `BREAK 0AD30A R4=9D3C0000
R12=000C74A0 R13=00000000 R0=00000001`, `BREAK 0AD148` (same regs), `BREAK 0AD322
R4=00000003 R12=000AD332 R13=00000004`, `BREAK 0AD332` (same), `BREAK 0AD400
R4=00000003 R12=000AD332 R13=00000002 R0=00000440 CFG+0=0A00 CFG+2=0440`.
`[emulator]` So the wider immediate does change the halfword the driver writes — **under three
explicit synthetic seeds**, with a breakpoint stop and no exception. `[emulator]` Without those
seeds the driver takes a computed jump to `0x82A84938` or `0xFFFFFFFF`, and the emulator stops with
an unmapped-executable-memory exception. `[unknown]` Whether the encoder hardware/program accepts
2560-wide output: the encoder program is not decoded (`README.md`, ENCODER-PROGRAM), and no
encoder hardware is emulated; settle with a decoded encoder program or a camera test of a build
with the output size table `0x35C700` and the driver immediates changed (program-flow/values
change with named risk).

## 5. (d) Playback compatibility check (exact counts)

`[emulator]` `PlayProof` output is byte-identical between stock and PLAY6B (§1.4): layout offsets,
`region 1 used 1C3C800 of 4000000`, `region 2 used 58.7 MB`, the four group-buffer getter
checks and all six synthetic stream-size acceptance triples are unchanged.

`[code]` Exact byte-site overlap counts, computed by set intersection over file offsets
(`overlap-report.txt`). "wide ids" = ids 62,63,64,65,66,67,98 (66 distinct byte sites);
"wide+trial+slot" = those plus the 56 synthetic trial-table sites and the 4-byte slot site
`0x13A3BA-0x40000` = `0x0FA3BA` (90 distinct byte sites):

| site set | vs | overlapping bytes |
|---|---|---|
| wide ids (66 B) | patch 101 sites (105 B: 0x2FC6B, 0x2FC6D, 0x2FC77-79, 0x517300-0x517363) | **0** |
| wide ids | patch 102 sites (1 B: 0x23D17) | **0** |
| wide ids | patches 101+102 (106 B) | **0** |
| wide ids | new playback jump table file 0x517300-0x517363 / mem 0x557300-0x557363 (100 B) | **0** |
| wide ids | vector word file 0x9FFFC (mem 0xDFFFC, 4 B) | **0** |
| wide ids | hook file 0x95C00-0x95C2B (mem 0xD5C00-0xD5C2B, 44 B) | **0** |
| wide ids | `preflash.py` PROTECTED (3 ranges, 3,584 + 4,552 + 41,936 B) | **0** |
| wide+trial+slot (90 B) | patch 101 / patch 102 / jump table / vector / hook / PROTECTED | **0** each |
| trial-table sites (56 B) | patches 101+102 | **0** |
| slot site (4 B) | patches 101+102 | **0** |
| wide+trial+slot | patch 90 sites (4 B) | **4** |

`[code]` `preflash.py` PROTECTED file offsets (memory addresses minus `0x40000`; end exclusive):
`0x0-0xDFF` (3584 B, "start-up code"), `0x94A38-0x95BFF` (4552 B, "space below the hook"),
`0x95C2C-0x9FFFB` (41936 B, "space above the hook and the vector table"); wide overlap 0 in all
three.
`[code]` PLAY6B-diff accounts: 2602 differing bytes total; 105 match patch-101 sites, 1 matches
patch 102, 46 match patch-100 sites (48 site bytes), 4 match patch-90 sites.
`[code]` **Important non-zero count:** 18 of the wide-id byte sites are among the stock-vs-PLAY6B
differences — 12 chip-2 word bytes for ids 63/65 (PLAY6B holds id 68 values
`0817DC00 09A187DE 09C7DC00 280013EE 2E87F600 0867F600` at file `0x262308...`), 2 bytes for id 67
(PLAY6B `0FE0` at file `0x19BB86`, id 70), and 4 bytes for id 98 (PLAY6B `07DE` at file
`0x31ECF2`/`0x31ED5E`, id 90). These are overlaps with **other PLAY6B patches**, not with
101/102, the jump table, vector, hook or PROTECTED ranges, and are the direct reason for the
`ORIG MISMATCH` results in §2. `[code]` So wide ids 63/65/67/98 cannot be applied verbatim on
the PLAY6B base; a PLAY6B-relative variant must first recompute `orig` from the PLAY6B bytes.

## 6. (e) Emulator limits, explicitly

`[code]` / `[emulator]` Everything below describes the harness, not the camera:

1. **No µITRON kernel.** The three `INT #0x40` instructions (`0x52EAC`, `0x241530`, `0x24153C`)
   are skipped by `PC += 2`; 42 `INT-SKIP` stops in one stock control run. No task scheduling,
   semaphores, event flags, timers or µITRON calls are emulated.
2. **Stubbed functions.** At each of the 18 `SKIP` addresses the harness sets `PC=RP` instead of
   executing the function; `0x1ACB48` (the resize job dispatch, reached via `CALL:D @R12` at
   `0x24153E`) is one of them and its job struct is copied from the caller's frame. These are
   **computed-call stubs**: they describe the seeded run and are **NOT proof of absence** of other
   calls or checks.
3. **No DMA.** `DebuggableMemory.AccessSource` has `DMA`/`IMGA` enums but no DMA controller or
   image-transfer model is instantiated; all accesses here are `CODE`.
4. **No external interrupts.** An `FrInterruptController` is constructed (needed by
   `FrEmulator.setContext`), but no interrupt source, vector or level is raised.
5. **No codec hardware.** `0x5001410C` is a zeroed RAM halfword in a synthetic
   `0x50010000/0x10000` mapping for PitchProof; the 30x5 argument sets are synthetic. No codec
   register semantics, encoder program or H.264 engine exists.
6. **No picture engine.** `0x40010000/0x10000` and `0x4001FF00` are plain RAM; the harness reads
   back the halfwords the firmware writes. No pixel data, engine rows, tiles, throughput or
   acceptance behaviour is modelled. `0x400E0000/0x20000` covers the resize register space
   `0x400F0000`, also plain RAM (no resize hardware).
7. **No I/O-port model.** No port such as `0x50000119` is read or driven; button, card-detect and
   loader behaviour are absent.
8. **No real flash, SD or USB.** The image is loaded into RAM with `loadFile(...,false)` (writable);
   no checksum, block CRC, `R830`/`L830` file or card transaction is involved.
9. **Memory model artefacts.** `DebuggableMemory` auto-maps an unallocated 0x10000-B page on
   load/store, so data reads of unmapped addresses do not fail. Instruction fetch from an
   unallocated executable page does fail (`NullPointerException` in `loadInstruction16`), which is
   the exact exception seen in the encoder runs. `unmapped-memory-count=0` in the WideProof runs
   is therefore not evidence about the camera's address space.
10. **Tick limits.** 500000 ticks per `run()` in `WideProof`/`WideVariants`; 10,000 per run in
    `PitchProof`; 20,000 in `EncoderProof`; 3,000,000/100 in `PlayProof`; no limit was reached in
    any successful run.
11. **No camera.** `[emulator]` results are never `[camera]`; `[inference]` is never an answer.
    `[camera]` facts in this study are quoted only as context from project docs: wide A (2432)
    records but the picture is damaged; id 62 narrow test worked; PLAY6B plays 6-frame 64 Mbps
    1080p with sound. They are not outputs of any harness here.

### 6.1 [unknown] list by address, with the trace that would settle each

`[unknown]` = not established by disassembly or emulator; all "settle" items are camera/hardware
traces or a decoded program, not predictions.

| address(es) | [unknown] | settling trace |
|---|---|---|
| `0x40010010/12/16/18/48/4A`, `0x4001000E`, `0x4001001C/1E`, tables `0x35D738`, `0x35ECE8` paths 2/5 | Whether the picture engine accepts a video-mode row wider than 2048 columns; the wide A damage has a measured pattern but no established cause | camera test of a wide-option build on PLAY6B with chip-2/capture/row-length settings held as separate single-variable tests; plus a picture-engine register/row trace; no picture engine in the emulator |
| `0x4000D106`, `0x4000D104`, `0x1DBB84`/`0x1DBB86` (shared row length `0x800`; ids 67 = `0x900`, 70 = `0xFE0`) | Whether live view / 720p / 1080p accept a row length longer than their real row | camera live-view + 720p + 1080p check with id 67 alone (and with id 70), as named in `WIDER-VIDEO.md`; emulator has no sensor stream |
| `0x8A974`, `0x8A990`, `0x5001410C` | Whether the codec hardware field is only 11 bits and whether it would accept a wider pitch | SoC/codec register manual or camera-side register read/trace; widening the software immediates is a program/immediate change with named risk (recovery hook must stay intact) |
| `0x2413A8`, `0x1A27F8`, `0x1A2258`, `0x400F0000`, `0x401F0000`, `0x35C700` | Whether the two resize units work with a source pitch > 2048 and whether a wider **output** size is usable | camera test with the picture and output tables changed; resize hardware is plain RAM in the emulator |
| `0xAD2C8`, `0xAD332`, `0xAD536`-`0xAD576`, `0xC745C`, `0xC74A0`, `0xF56EC`, `0x82A84938` | What the encoder program does, whether 2560-wide output is accepted, and how the layout class is chosen | decode the encoder program (`README.md`: not decoded), or a camera test with the driver immediates and output table changed; the emulator needs 3 synthetic seeds just to reach `0xAD332` |
| `0x13A3BA`, `0x13A3C8`, `0x3F0000`/`0x420000` | Whether enlarging the picture slot to `0x420000` is safe for every picture object (live view, preview, 640x480 work picture) | camera run of live view, 720p, 1080p and a photo on a build with the slot value changed, plus a memory-layout trace of `0x13A3C8` |
| `0x63xxx`-`0x66xxx`, `0x70C82`, `0x70F56`, `0x71172`, `0x70B2A` | Which recorder/playback stop reason fires on a wide build, and where the last reason is stored | camera log of the stop reason (`KNOWLEDGE-MAP.md` T5) with a wide build; the checks at `0x70C82` etc. are exercised only with synthetic sizes in `PlayProof` |
| `0x6E464`, `0x6FC6A`, `0x557300` jump table, `0x63D16` | Whether a wider-view clip (recorded with 101/102 present) plays back in camera | in-camera playback test of that clip; `PlayProof` only proves the layout/check code is unchanged between stock and PLAY6B bytes |
| `0x8A97C`, `0x8A984`, `0x8A998` (widening variants) | Whether widening these software masks has any camera effect at all | a camera build with widened immediates plus a hardware/register trace; this study only ran them with synthetic RAM values |

## 7. Tagged summary (<= 300 words)

`[code]` Stock control first: `WideProof` on the decoded stock image (13,107,198 B) and on the
PLAY6B base (13,107,200 B, MD5 `89a20ba54b7c09633a3052df96dcaa0b`) both exit 0 with 108 data
lines. `[emulator]` Stock path 2/5: picture 1984x1116, line 1984, colour at +21E800, end
+3333120 of 4128768, size-0 ratio 264/264, area 1980x1113. `[emulator]` PLAY6B differs in
exactly 4 data lines (start 10 -> 2014, `18=A` -> `18=7DE` on paths 2 and 5), reproduced exactly
by applying patch id 90 in RAM. `[emulator]` Applying patches 100/101/102 (7 sites) or 101/102
(5 sites) in RAM leaves all 108 data lines and all stop-reason counts identical to stock control.

`[emulator]` In-memory variants (no firmware file) reproduce: id 62 1792 -> 238/264, end
3225600; ids 63/64 2432 -> 324/264, end 4085760 (43,008 B to spare); ids 65/66/67 2240 ->
298/264, end 3763200 (365,568 B to spare); trial 2496x1052 -> 332/249, 3953664; trial 2560x1052
-> 341/249, 4055040; 2560x1116 -> 4300800 `TOO BIG`. `[emulator]` No `READS TOO FAR`; every
stop is a breakpoint (66 returns, 42 INT skips, computed-call stubs, 126 harness-classified
hardware-poll stubs), `exceptions=0`, `tick-limit=0`. `[emulator]` PLAY6B-base ids 63/65/67/98
stop with exact `ORIG MISMATCH` because PLAY6B already holds ids 68/70/90 there.

`[code]` Setter `0x8A974`/getter `0x8A990` with synthetic pitches and `0x5001410C` seeds: 2048 ->
0x0000, 2240 -> 0x00C0, 2560 -> 0x0200; widening the three immediates in RAM to 12/13/16-bit
masks stores 0x0800/0x08C0/0x0A00. `[emulator]` Stock and PLAY6B pitch bytes give identical
results. `[emulator]` Overlaps with 101/102, jump table, vector, hook and `preflash.py`
PROTECTED: exactly 0 bytes; 18 wide-id bytes overlap other PLAY6B patches.

`[emulator]` No kernel, DMA, interrupts, codec, picture engine, I/O ports, flash, SD, USB or
camera. `[unknown]` Camera acceptance of any wider size remains unsettled; settling traces are in
§6.1. `[camera]`/`[doc claim]` items are quoted context only.

---
# Appendix A: exact in-memory byte changes (generated from the change files used by the harnesses)

Format: `id` = patch id from tools/d3200-0104-patches.json, `0` = synthetic trial/variant site (not a patch in the DB).
`file_off` = offset in the decoded main program, `mem` = `file_off + 0x40000`, `orig`/`new` = big-endian bytes read/written with `mem.loadUnsigned8`/`loadUnsigned16`/`load32` and `store8`/`store16`/`store32`.

## ch_100_101_102 (7 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 100 | 0x095C00 | 0x0D5C00 | `FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF` | `9F8250000219C79116219F80500001190600C8018210CF811621E2049F810004000097019F81000E02A09701` |
| 100 | 0x09FFFC | 0x0DFFFC | `00040000` | `000D5C00` |
| 101 | 0x02FC6B | 0x06FC6B | `40` | `A0` |
| 101 | 0x02FC6D | 0x06FC6D | `3C` | `9C` |
| 101 | 0x02FC77 | 0x06FC77 | `0D2C60` | `557300` |
| 101 | 0x517300 | 0x557300 | `FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF` | `0006FC9A0006FC800006FC800006FC800006FC800006FC800006FC9A0006FC800006FC800006FC9A0006FC800006FC800006FC800006FC800006FC800006FC800006FC800006FC800006FC9A0006FC800006FC800006FC800006FC800006FC800006FC9A` |
| 102 | 0x023D17 | 0x063D17 | `C4` | `64` |

## ch_101_102 (5 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 101 | 0x02FC6B | 0x06FC6B | `40` | `A0` |
| 101 | 0x02FC6D | 0x06FC6D | `3C` | `9C` |
| 101 | 0x02FC77 | 0x06FC77 | `0D2C60` | `557300` |
| 101 | 0x517300 | 0x557300 | `FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF` | `0006FC9A0006FC800006FC800006FC800006FC800006FC800006FC9A0006FC800006FC800006FC9A0006FC800006FC800006FC800006FC800006FC800006FC800006FC800006FC800006FC9A0006FC800006FC800006FC800006FC800006FC800006FC9A` |
| 102 | 0x023D17 | 0x063D17 | `C4` | `64` |

## ch_id62 (10 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 62 | 0x31D748 | 0x35D748 | `07C0` | `0700` |
| 62 | 0x31D784 | 0x35D784 | `07C0` | `0700` |
| 62 | 0x31ECEC | 0x35ECEC | `07C0` | `0700` |
| 62 | 0x31ECF4 | 0x35ECF4 | `07C8` | `0708` |
| 62 | 0x31ECFC | 0x35ECFC | `018C` | `0166` |
| 62 | 0x31ED00 | 0x35ED00 | `0319` | `02CC` |
| 62 | 0x31ED58 | 0x35ED58 | `07C0` | `0700` |
| 62 | 0x31ED60 | 0x35ED60 | `07C8` | `0708` |
| 62 | 0x31ED68 | 0x35ED68 | `018C` | `0166` |
| 62 | 0x31ED6C | 0x35ED6C | `0319` | `02CC` |

## ch_widea (20 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 63 | 0x262308 | 0x2A2308 | `0813EE00` | `0814CE00` |
| 63 | 0x262314 | 0x2A2314 | `09A183F0` | `09A184D0` |
| 63 | 0x26231C | 0x2A231C | `09C3EE00` | `09C4CE00` |
| 63 | 0x262380 | 0x2A2380 | `280011F7` | `28001267` |
| 63 | 0x262388 | 0x2A2388 | `2E840800` | `2E84E800` |
| 63 | 0x26239C | 0x2A239C | `08640800` | `0864E800` |
| 64 | 0x31D73C | 0x35D73C | `0021E800` | `00299000` |
| 64 | 0x31D740 | 0x35D740 | `0021E800` | `00299000` |
| 64 | 0x31D748 | 0x35D748 | `07C0` | `0980` |
| 64 | 0x31ECEC | 0x35ECEC | `07C0` | `0980` |
| 64 | 0x31ECF4 | 0x35ECF4 | `07C8` | `0988` |
| 64 | 0x31ECFC | 0x35ECFC | `018C` | `01E6` |
| 64 | 0x31ED00 | 0x35ED00 | `0319` | `03CC` |
| 64 | 0x31D778 | 0x35D778 | `0021E800` | `00299000` |
| 64 | 0x31D77C | 0x35D77C | `0021E800` | `00299000` |
| 64 | 0x31D784 | 0x35D784 | `07C0` | `0980` |
| 64 | 0x31ED58 | 0x35ED58 | `07C0` | `0980` |
| 64 | 0x31ED60 | 0x35ED60 | `07C8` | `0988` |
| 64 | 0x31ED68 | 0x35ED68 | `018C` | `01E6` |
| 64 | 0x31ED6C | 0x35ED6C | `0319` | `03CC` |

## ch_wide2240 (21 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 65 | 0x262308 | 0x2A2308 | `0813EE00` | `08146E00` |
| 65 | 0x262314 | 0x2A2314 | `09A183F0` | `09A18470` |
| 65 | 0x26231C | 0x2A231C | `09C3EE00` | `09C46E00` |
| 65 | 0x262380 | 0x2A2380 | `280011F7` | `28001237` |
| 65 | 0x262388 | 0x2A2388 | `2E840800` | `2E848800` |
| 65 | 0x26239C | 0x2A239C | `08640800` | `08648800` |
| 66 | 0x31D73C | 0x35D73C | `0021E800` | `00264800` |
| 66 | 0x31D740 | 0x35D740 | `0021E800` | `00264800` |
| 66 | 0x31D748 | 0x35D748 | `07C0` | `08C0` |
| 66 | 0x31ECEC | 0x35ECEC | `07C0` | `08C0` |
| 66 | 0x31ECF4 | 0x35ECF4 | `07C8` | `08C8` |
| 66 | 0x31ECFC | 0x35ECFC | `018C` | `01C0` |
| 66 | 0x31ED00 | 0x35ED00 | `0319` | `0380` |
| 66 | 0x31D778 | 0x35D778 | `0021E800` | `00264800` |
| 66 | 0x31D77C | 0x35D77C | `0021E800` | `00264800` |
| 66 | 0x31D784 | 0x35D784 | `07C0` | `08C0` |
| 66 | 0x31ED58 | 0x35ED58 | `07C0` | `08C0` |
| 66 | 0x31ED60 | 0x35ED60 | `07C8` | `08C8` |
| 66 | 0x31ED68 | 0x35ED68 | `018C` | `01C0` |
| 66 | 0x31ED6C | 0x35ED6C | `0319` | `0380` |
| 67 | 0x19BB86 | 0x1DBB86 | `0800` | `0900` |

## ch_id98 (2 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 98 | 0x31ECF2 | 0x35ECF2 | `000A` | `06EE` |
| 98 | 0x31ED5E | 0x35ED5E | `000A` | `06EE` |

## ch_trial1984x1052 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `001FF800` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `001FF800` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `07C0` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `041C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `07C0` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0420` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `07C8` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0426` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `018C` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `0177` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `0319` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `02EE` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `001FF800` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `001FF800` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `07C0` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `041C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `07C0` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0420` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `07C8` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0426` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `018C` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `0177` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `0319` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `02EE` |

## ch_trial2496x1052 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `00283800` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `00283800` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `09C0` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `041C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `09C0` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0420` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `09C8` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0426` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `01F3` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `0177` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `03E6` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `02EE` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `00283800` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `00283800` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `09C0` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `041C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `09C0` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0420` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `09C8` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0426` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `01F3` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `0177` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `03E6` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `02EE` |

## ch_trial2560x1052 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `00294000` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `00294000` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `0A00` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `041C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `0A00` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0420` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `0A08` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0426` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `0200` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `0177` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `0400` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `02EE` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `00294000` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `00294000` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `0A00` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `041C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `0A00` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0420` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `0A08` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0426` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `0200` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `0177` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `0400` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `02EE` |

## ch_trial2432x1116 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `00299000` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `00299000` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `0980` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `045C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `0980` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0460` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `0988` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0466` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `01E6` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `018E` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `03CC` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `031C` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `00299000` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `00299000` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `0980` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `045C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `0980` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0460` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `0988` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0466` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `01E6` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `018E` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `03CC` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `031C` |

## ch_trial2240x1116 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `00264800` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `00264800` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `08C0` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `045C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `08C0` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0460` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `08C8` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0466` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `01C0` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `018E` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `0380` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `031C` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `00264800` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `00264800` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `08C0` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `045C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `08C0` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0460` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `08C8` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0466` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `01C0` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `018E` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `0380` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `031C` |

## ch_trial2560x1116 (24 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x31D73C | 0x35D73C | `0021E800` | `002BC000` |
| 0 | 0x31D740 | 0x35D740 | `0021E800` | `002BC000` |
| 0 | 0x31D748 | 0x35D748 | `07C0` | `0A00` |
| 0 | 0x31D74A | 0x35D74A | `045C` | `045C` |
| 0 | 0x31ECEC | 0x35ECEC | `07C0` | `0A00` |
| 0 | 0x31ECEE | 0x35ECEE | `0460` | `0460` |
| 0 | 0x31ECF4 | 0x35ECF4 | `07C8` | `0A08` |
| 0 | 0x31ECF6 | 0x35ECF6 | `0466` | `0466` |
| 0 | 0x31ECFC | 0x35ECFC | `018C` | `0200` |
| 0 | 0x31ECFE | 0x35ECFE | `018E` | `018E` |
| 0 | 0x31ED00 | 0x35ED00 | `0319` | `0400` |
| 0 | 0x31ED02 | 0x35ED02 | `031C` | `031C` |
| 0 | 0x31D778 | 0x35D778 | `0021E800` | `002BC000` |
| 0 | 0x31D77C | 0x35D77C | `0021E800` | `002BC000` |
| 0 | 0x31D784 | 0x35D784 | `07C0` | `0A00` |
| 0 | 0x31D786 | 0x35D786 | `045C` | `045C` |
| 0 | 0x31ED58 | 0x35ED58 | `07C0` | `0A00` |
| 0 | 0x31ED5A | 0x35ED5A | `0460` | `0460` |
| 0 | 0x31ED60 | 0x35ED60 | `07C8` | `0A08` |
| 0 | 0x31ED62 | 0x35ED62 | `0466` | `0466` |
| 0 | 0x31ED68 | 0x35ED68 | `018C` | `0200` |
| 0 | 0x31ED6A | 0x35ED6A | `018E` | `018E` |
| 0 | 0x31ED6C | 0x35ED6C | `0319` | `0400` |
| 0 | 0x31ED6E | 0x35ED6E | `031C` | `031C` |

## ch_pitch12 (3 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x04A97C | 0x08A97C | `9F82FFFFF800` | `9F82FFFFF000` |
| 0 | 0x04A984 | 0x08A984 | `9B0207FF` | `9B020FFF` |
| 0 | 0x04A998 | 0x08A998 | `9B0007FF` | `9B000FFF` |

## ch_pitch13 (3 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x04A97C | 0x08A97C | `9F82FFFFF800` | `9F82FFFFE000` |
| 0 | 0x04A984 | 0x08A984 | `9B0207FF` | `9B021FFF` |
| 0 | 0x04A998 | 0x08A998 | `9B0007FF` | `9B001FFF` |

## ch_pitch16 (3 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x04A97C | 0x08A97C | `9F82FFFFF800` | `9F82FFFF0000` |
| 0 | 0x04A984 | 0x08A984 | `9B0207FF` | `9B02FFFF` |
| 0 | 0x04A998 | 0x08A998 | `9B0007FF` | `9B00FFFF` |

## ch_pitch12_setteronly (2 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x04A97C | 0x08A97C | `9F82FFFFF800` | `9F82FFFFF000` |
| 0 | 0x04A984 | 0x08A984 | `9B0207FF` | `9B020FFF` |

## ch_pitch12_getteronly (2 changes)

| id | file_off | mem | orig | new |
|---|---|---|---|---|
| 0 | 0x04A984 | 0x08A984 | `9B0207FF` | `9B020FFF` |
| 0 | 0x04A998 | 0x08A998 | `9B0007FF` | `9B000FFF` |
# Appendix B: exact WideProof-flow outputs (generated from out-*.txt logs)

One row per (variant, path, recording size). `ratio` = the two 16-bit halfwords the firmware writes to the resize hardware
(`0x400F0000+0x14/+0x16`, printed `rx/256 across, ry/256 down`); `area` = `out_width*rx/256 x out_height*ry/256`;
`end` = picture end offset inside the slot (`mem.load32(0x13A3BA)` = 4128768 for every run); `ok` / `TOO BIG` /
`READS TOO FAR` are the harness's own flags, printed verbatim.

## STOCK-CTRL

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## PLAY6B-CTRL

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+100_101_102

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+101_102

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+90

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+62

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+63_64

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+65_66_67

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+98

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 2 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 0 | 264/264 | 1920x1080 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 1 | 396/396 | 1280x720 | 1980x1113 | 3333120/4128768 | ok |
| 5 | 1984 | 1984x1116 | 1984 x 1120 | 2 | 793/673 | 640x424 | 1982x1114 | 3333120/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+62_98

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+63_64_98

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+65_66_67_98

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## PLAY6B+62

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 2 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 0 | 238/264 | 1920x1080 | 1785x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 1 | 358/396 | 1280x720 | 1790x1113 | 3225600/4128768 | ok |
| 5 | 1792 | 1792x1116 | 1792 x 1120 | 2 | 716/673 | 640x424 | 1790x1114 | 3225600/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## PLAY6B+64

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## PLAY6B+66

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial1984x1052

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 1984 | 1984x1052 | 1984 x 1056 | 0 | 264/249 | 1920x1080 | 1980x1050 | 3142656/4128768 | ok |
| 2 | 1984 | 1984x1052 | 1984 x 1056 | 1 | 396/373 | 1280x720 | 1980x1049 | 3142656/4128768 | ok |
| 2 | 1984 | 1984x1052 | 1984 x 1056 | 2 | 793/635 | 640x424 | 1982x1051 | 3142656/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 1984 | 1984x1052 | 1984 x 1056 | 0 | 264/249 | 1920x1080 | 1980x1050 | 3142656/4128768 | ok |
| 5 | 1984 | 1984x1052 | 1984 x 1056 | 1 | 396/373 | 1280x720 | 1980x1049 | 3142656/4128768 | ok |
| 5 | 1984 | 1984x1052 | 1984 x 1056 | 2 | 793/635 | 640x424 | 1982x1051 | 3142656/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial2496x1052

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2496 | 2496x1052 | 2496 x 1056 | 0 | 332/249 | 1920x1080 | 2490x1050 | 3953664/4128768 | ok |
| 2 | 2496 | 2496x1052 | 2496 x 1056 | 1 | 499/373 | 1280x720 | 2495x1049 | 3953664/4128768 | ok |
| 2 | 2496 | 2496x1052 | 2496 x 1056 | 2 | 998/635 | 640x424 | 2495x1051 | 3953664/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2496 | 2496x1052 | 2496 x 1056 | 0 | 332/249 | 1920x1080 | 2490x1050 | 3953664/4128768 | ok |
| 5 | 2496 | 2496x1052 | 2496 x 1056 | 1 | 499/373 | 1280x720 | 2495x1049 | 3953664/4128768 | ok |
| 5 | 2496 | 2496x1052 | 2496 x 1056 | 2 | 998/635 | 640x424 | 2495x1051 | 3953664/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial2560x1052

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2560 | 2560x1052 | 2560 x 1056 | 0 | 341/249 | 1920x1080 | 2557x1050 | 4055040/4128768 | ok |
| 2 | 2560 | 2560x1052 | 2560 x 1056 | 1 | 512/373 | 1280x720 | 2560x1049 | 4055040/4128768 | ok |
| 2 | 2560 | 2560x1052 | 2560 x 1056 | 2 | 1024/635 | 640x424 | 2560x1051 | 4055040/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2560 | 2560x1052 | 2560 x 1056 | 0 | 341/249 | 1920x1080 | 2557x1050 | 4055040/4128768 | ok |
| 5 | 2560 | 2560x1052 | 2560 x 1056 | 1 | 512/373 | 1280x720 | 2560x1049 | 4055040/4128768 | ok |
| 5 | 2560 | 2560x1052 | 2560 x 1056 | 2 | 1024/635 | 640x424 | 2560x1051 | 4055040/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial2432x1116

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 2 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 0 | 324/264 | 1920x1080 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 1 | 486/396 | 1280x720 | 2430x1113 | 4085760/4128768 | ok |
| 5 | 2432 | 2432x1116 | 2432 x 1120 | 2 | 972/673 | 640x424 | 2430x1114 | 4085760/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial2240x1116

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 2 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 0 | 298/264 | 1920x1080 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 1 | 447/396 | 1280x720 | 2235x1113 | 3763200/4128768 | ok |
| 5 | 2240 | 2240x1116 | 2240 x 1120 | 2 | 896/673 | 640x424 | 2240x1114 | 3763200/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |

## STOCK+trial2560x1116

| path | picture line | picture | raw in | size | ratio across/down | out | area read | end/slot | flag |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2560 | 2560x1116 | 2560 x 1120 | 0 | 341/264 | 1920x1080 | 2557x1113 | 4300800/4128768 | ok |
| 2 | 2560 | 2560x1116 | 2560 x 1120 | 1 | 512/396 | 1280x720 | 2560x1113 | 4300800/4128768 | ok |
| 2 | 2560 | 2560x1116 | 2560 x 1120 | 2 | 1024/673 | 640x424 | 2560x1114 | 4300800/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 3 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 4 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
| 5 | 2560 | 2560x1116 | 2560 x 1120 | 0 | 341/264 | 1920x1080 | 2557x1113 | 4300800/4128768 | ok |
| 5 | 2560 | 2560x1116 | 2560 x 1120 | 1 | 512/396 | 1280x720 | 2560x1113 | 4300800/4128768 | ok |
| 5 | 2560 | 2560x1116 | 2560 x 1120 | 2 | 1024/673 | 640x424 | 2560x1114 | 4300800/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 0 | 264/158 | 1920x1080 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 1 | 396/237 | 1280x720 | 1980x666 | 1999872/4128768 | ok |
| 6 | 1984 | 1984x670 | 1984 x 672 | 2 | 793/404 | 640x424 | 1982x669 | 1999872/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 0 | 264/313 | 1920x1080 | 1980x1320 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 1 | 396/469 | 1280x720 | 1980x1319 | 3952128/4128768 | ok |
| 7 | 1984 | 1984x1322 | 1984 x 1328 | 2 | 793/798 | 640x424 | 1982x1321 | 3952128/4128768 | ok |
# Appendix C: exact PitchProof results

`reg_after` = halfword at 0x5001410C after the setter; `R4@set` = R4 after `AND R2,R4` @0x8A988;
`R4@get` = getter return value; `R0@get` = getter mask in R0; `R2` = setter mask after 0x8A984.
All 30 (init, pitch) pairs were run for each variant; full tables are in out-PITCH-*.txt.

## PITCH-STOCK

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0x0000 | 2048 | 0x0000 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0x0000 | 2240 | 0x00C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0x0000 | 2560 | 0x0200 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0x0000 | 4095 | 0x07FF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0x07FF | 2048 | 0x0000 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0x07FF | 2240 | 0x00C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0x07FF | 2560 | 0x0200 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0x07FF | 4095 | 0x07FF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |
| 0xF800 | 1984 | 0xFFC0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0xF800 | 2048 | 0xF800 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0xF800 | 2240 | 0xF8C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0xF800 | 2560 | 0xFA00 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0xF800 | 4095 | 0xFFFF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |
| 0xFFFF | 1984 | 0xFFC0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0xFFFF | 2048 | 0xF800 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0xFFFF | 2240 | 0xF8C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0xFFFF | 2560 | 0xFA00 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0xFFFF | 4095 | 0xFFFF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |
| 0xA5A5 | 1984 | 0xA7C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0xA5A5 | 2048 | 0xA000 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0xA5A5 | 2240 | 0xA0C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0xA5A5 | 2560 | 0xA200 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0xA5A5 | 4095 | 0xA7FF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |
| 0x1234 | 1984 | 0x17C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x000007FF |
| 0x1234 | 2048 | 0x1000 | 0x0000 | 0x0000 | 0x07FF | 0x000007FF |
| 0x1234 | 2240 | 0x10C0 | 0x00C0 | 0x00C0 | 0x07FF | 0x000007FF |
| 0x1234 | 2560 | 0x1200 | 0x0200 | 0x0200 | 0x07FF | 0x000007FF |
| 0x1234 | 4095 | 0x17FF | 0x07FF | 0x07FF | 0x07FF | 0x000007FF |

## PITCH-STOCK-12

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x0000 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x07FF | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xF800 | 1984 | 0xF7C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2048 | 0xF800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2240 | 0xF8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2560 | 0xFA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xF800 | 4095 | 0xFFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xFFFF | 1984 | 0xF7C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2048 | 0xF800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2240 | 0xF8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2560 | 0xFA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 4095 | 0xFFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 1984 | 0xA7C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2048 | 0xA800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2240 | 0xA8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2560 | 0xAA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 4095 | 0xAFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0x1234 | 1984 | 0x17C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2048 | 0x1800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2240 | 0x18C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2560 | 0x1A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x1234 | 4095 | 0x1FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |

## PITCH-STOCK-13

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0x0000 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0x0000 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0x0000 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0x0000 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0x07FF | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0x07FF | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0x07FF | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0x07FF | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |
| 0xF800 | 1984 | 0xE7C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0xF800 | 2048 | 0xE800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0xF800 | 2240 | 0xE8C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0xF800 | 2560 | 0xEA00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0xF800 | 4095 | 0xEFFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |
| 0xFFFF | 1984 | 0xE7C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0xFFFF | 2048 | 0xE800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0xFFFF | 2240 | 0xE8C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0xFFFF | 2560 | 0xEA00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0xFFFF | 4095 | 0xEFFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |
| 0xA5A5 | 1984 | 0xA7C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0xA5A5 | 2048 | 0xA800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0xA5A5 | 2240 | 0xA8C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0xA5A5 | 2560 | 0xAA00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0xA5A5 | 4095 | 0xAFFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |
| 0x1234 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x1FFF | 0x00001FFF |
| 0x1234 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x1FFF | 0x00001FFF |
| 0x1234 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x1FFF | 0x00001FFF |
| 0x1234 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x1FFF | 0x00001FFF |
| 0x1234 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x1FFF | 0x00001FFF |

## PITCH-STOCK-16

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0x0000 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0x0000 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0x0000 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0x0000 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0x07FF | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0x07FF | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0x07FF | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0x07FF | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |
| 0xF800 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0xF800 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0xF800 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0xF800 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0xF800 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |
| 0xFFFF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0xFFFF | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0xFFFF | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0xFFFF | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0xFFFF | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |
| 0xA5A5 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0xA5A5 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0xA5A5 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0xA5A5 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0xA5A5 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |
| 0x1234 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0xFFFF | 0x0000FFFF |
| 0x1234 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0xFFFF | 0x0000FFFF |
| 0x1234 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0xFFFF | 0x0000FFFF |
| 0x1234 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0xFFFF | 0x0000FFFF |
| 0x1234 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0xFFFF | 0x0000FFFF |

## PITCH-STOCK-12-setteronly

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0x0000 | 2048 | 0x0800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0x0000 | 2240 | 0x08C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0x0000 | 2560 | 0x0A00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0x0000 | 4095 | 0x0FFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0x07FF | 2048 | 0x0800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0x07FF | 2240 | 0x08C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0x07FF | 2560 | 0x0A00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0x07FF | 4095 | 0x0FFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |
| 0xF800 | 1984 | 0xF7C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0xF800 | 2048 | 0xF800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0xF800 | 2240 | 0xF8C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0xF800 | 2560 | 0xFA00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0xF800 | 4095 | 0xFFFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |
| 0xFFFF | 1984 | 0xF7C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0xFFFF | 2048 | 0xF800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0xFFFF | 2240 | 0xF8C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0xFFFF | 2560 | 0xFA00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0xFFFF | 4095 | 0xFFFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |
| 0xA5A5 | 1984 | 0xA7C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0xA5A5 | 2048 | 0xA800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0xA5A5 | 2240 | 0xA8C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0xA5A5 | 2560 | 0xAA00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0xA5A5 | 4095 | 0xAFFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |
| 0x1234 | 1984 | 0x17C0 | 0x07C0 | 0x07C0 | 0x07FF | 0x00000FFF |
| 0x1234 | 2048 | 0x1800 | 0x0800 | 0x0000 | 0x07FF | 0x00000FFF |
| 0x1234 | 2240 | 0x18C0 | 0x08C0 | 0x00C0 | 0x07FF | 0x00000FFF |
| 0x1234 | 2560 | 0x1A00 | 0x0A00 | 0x0200 | 0x07FF | 0x00000FFF |
| 0x1234 | 4095 | 0x1FFF | 0x0FFF | 0x07FF | 0x07FF | 0x00000FFF |

## PITCH-STOCK-12-getteronly

| init | pitch | reg_after | R4@set | R4@get | R0@get | R2 |
|---|---|---|---|---|---|---|
| 0x0000 | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x0000 | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x0000 | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0x07FF | 1984 | 0x07C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2048 | 0x0800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2240 | 0x08C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x07FF | 2560 | 0x0A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x07FF | 4095 | 0x0FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xF800 | 1984 | 0xFFC0 | 0x07C0 | 0x0FC0 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2048 | 0xF800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2240 | 0xF8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xF800 | 2560 | 0xFA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xF800 | 4095 | 0xFFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xFFFF | 1984 | 0xFFC0 | 0x07C0 | 0x0FC0 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2048 | 0xF800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2240 | 0xF8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 2560 | 0xFA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xFFFF | 4095 | 0xFFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 1984 | 0xA7C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2048 | 0xA800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2240 | 0xA8C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 2560 | 0xAA00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0xA5A5 | 4095 | 0xAFFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |
| 0x1234 | 1984 | 0x17C0 | 0x07C0 | 0x07C0 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2048 | 0x1800 | 0x0800 | 0x0800 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2240 | 0x18C0 | 0x08C0 | 0x08C0 | 0x0FFF | 0x00000FFF |
| 0x1234 | 2560 | 0x1A00 | 0x0A00 | 0x0A00 | 0x0FFF | 0x00000FFF |
| 0x1234 | 4095 | 0x1FFF | 0x0FFF | 0x0FFF | 0x0FFF | 0x00000FFF |

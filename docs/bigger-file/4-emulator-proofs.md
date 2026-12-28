# 4. Larger saved file: emulator proofs (agent 4, 2026-12-28)

Scope: option O7, Step 1 (1984×1080 or 1984×1116) and Step 2 (2240 and wider), with a stock control before PLAY6B and candidate runs. All changes were made in `DebuggableMemory` after loading an image. No firmware was built; no `.bin`, SD card, flash, USB, commit or push was used. No existing repo file was changed. Harnesses, classes, change files and logs are only in `%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\4\` (`T` below).

**Tags.** `[code]` is an exact address/byte/disassembly/patch-DB fact; `[emulator]` is a harness result under the stated synthetic state; `[doc claim]` quotes existing project material; `[unknown]` includes the trace needed to settle it. No `[emulator]` result is a `[camera]` result. No inference is presented as an answer.

## 0. Setup, sources and commands

`[code]` Images used read-only:

- stock `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`: 13,107,198 B, MD5 `55B8ABEE663EA747D254BFF270EE95B1`;
- PLAY6B `firmware/recovery/PLAY6B-main-program.bin`: 13,107,200 B, MD5 `89A20BA54B7C09633A3052DF96DCAA0B`;
- resident `local/decoded/resident.bin`: 131,072 B, MD5 `90CB9D799DEA84670FADEE1299A4812A`.

`[code]` Main-program mapping is `mem=file_offset+0x40000`, big-endian. The resident synthetic seed is loaded at mem `0xE0000`. Java is OpenJDK `21.0.13.1`. `BB` below is `%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\batch_build`; the classpath is `%T%;%BB%\classes;%BB%\NikonEmulator.jar`.

`[code]` New/modified temp-only harnesses:

- `BiggerOutputProof.java`: the `WideVariants` flow plus raw job/register dumps and branch traces;
- `EncoderResidentProof.java`: direct `0xAD2C8` entry, resident seed and explicit stop bookkeeping;
- `RasterBufferProof.java`: `0x6D6D4` through the call to `0x609BE`;
- `BiggerPlayProof.java`: the `PlayProof` flow plus RAM-only changes and stop bookkeeping;
- `PitchProof.java`: copied unchanged from the earlier wider-study harness.

```bat
set T=%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\4
set BB=%USERPROFILE%\Projects\d3200-mod\tools\nikon-firmware-tools\Java\Emulator\batch_build
set CP=%T%;%BB%\classes;%BB%\NikonEmulator.jar
javac -cp "%CP%" -d "%T%" "%T%\BiggerOutputProof.java" "%T%\EncoderResidentProof.java" "%T%\RasterBufferProof.java" "%T%\BiggerPlayProof.java" "%T%\PitchProof.java"

java -cp "%CP%" BiggerOutputProof <image> <changes.txt|-> <label> [none|clear-precomputed|force-256]
java -cp "%CP%" EncoderResidentProof <image> <resident.bin> <label> <seedJT> <encW|-1> <encH|-1> <outW|-1> <outH|-1> <obj70> <stubF50B0>
java -cp "%CP%" RasterBufferProof <image> <label> <width|-1> <displayH|-1> <codedH> <outW|-1> <outH|-1>
java -cp "%CP%" PitchProof <image> <changes.txt|-> <label>
java -cp "%CP%" BiggerPlayProof <image> <changes.txt|-> <label>
```

`[code]` Reproducible drivers are `run_output_matrix.py`, `run_output_job_modes.py`, `run_ratio_immediates.py`, `run_ratio_more.py`, `run_final_output.py`, `run_encoder_matrix.py`, `run_raster_matrix.py`, `run_pitch_matrix.py`, and `run_play_matrix.py`. `gen_changes.py` generates the verified change files. `result-tables.txt`, `output-manifest.json`, `encoder-manifest.json`, and `overlap-report.txt` preserve the derived summaries; every `*.stdout.txt` and `*.stderr.txt` retains full output.

`[code]` The output harness retains the original seeds: paths 2–7, recording sizes 0–2, `OBJ=0x9D3A0000`, `PIC=0x8D000000`, `JOB=0x9D3B0000`, `RZ=0x400F0000`, `SP=0x9D390000`, `RP=STOP=0x9D380020`. It executes `0x52BD2`, `0x52EB8`, `0x2413A8`, and `0x1A2258`. The 18 existing skip stubs and three `INT #0x40` skips are unchanged. Added trace PCs are `0x1A27F8`, `0x1A29CE`, `0x1A22EA`, `0x1A2312`, `0x1A237E`, and `0x1A2384`. Each job is dumped before `0x1A2258`; 40 halfwords of each resize-register image are dumped afterward.

### 0.1 Resident-table fact check

`[code]` In the supplied resident dump, offset = mem−`0xE0000`, all 16 bytes at `0xF56DC` (dump `0x156DC`) and at `0xF56EC` (dump `0x156EC`) are `FF`. `0xF56F0` is `FFFFFFFF`; `0xF50B0` is also `FFFFFFFFFFFFFFFF`. No big- or little-endian word `000AD332` occurs anywhere in that dump. The main images have the same relevant `0xAD332` bytes: `9B 00 07 80 15 80 9B 00 04 40`.

`[emulator]` Loading that resident dump does **not** resolve the mode jump. A successful direct-driver run still needs the explicitly synthetic word `mem[0xF56F0]=0x000AD332`, plus synthetic `0xC74A0=1` and object mode `+0x98=2`. This contradicts the supplied expectation that the dump alone would resolve the table; the report does not silently substitute a different resident address.

## 1. Stock controls first

### 1.1 Control inventory and exact process results

`[emulator]` Each harness ran on decoded stock before PLAY6B or candidate changes. Successful controls and candidates below exited 0 with empty stderr unless explicitly shown otherwise.

| harness / control log | exit | stdout lines | stderr B | exact stop summary |
|---|---:|---:|---:|---|
| `output-00-stock-control` | 0 | 209 | 0 | `total ticks=44621 exceptions=0 tick-limit=0 unmapped-memory-count=0 hardware-poll-skip-stubs=126` |
| `output-01-play6b-control` | 0 | 209 | 0 | same, 44,621 ticks |
| `output-15-stock-control-v2` (optional-job-mode version) | 0 | 209 | 0 | same, 44,621 ticks |
| `output-16-play6b-control-v2` | 0 | 209 | 0 | same, 44,621 ticks |
| `encoder-00-stock-resident-nojt` (negative control) | 2 | 18 | 703 | `EXCEPTION java.lang.NoClassDefFoundError pc=FFFFFFFF ticks=399 exceptions=1 tick-limit=0` |
| `encoder-01-stock-control` | 0 | 47 | 0 | `BREAK 82A848C0 ticks=698 exceptions=0 tick-limit=0` |
| `encoder-02-play6b-control` | 0 | 47 | 0 | same, 698 ticks |
| `encoder-03-stock-prestub` | 0 | 44 | 0 | `BREAK 0F50B0 ticks=525 exceptions=0 tick-limit=0` |
| `raster-00-stock-control` | 0 | 17 | 0 | `BREAK 0609BE ticks=67 exceptions=0 tick-limit=0` |
| `raster-01-play6b-control` | 0 | 17 | 0 | same, 67 ticks |
| `pitch-00-stock-control` | 0 | 41 | 0 | `totalTicks=660 exceptions=0 tick-limit=0` |
| `pitch-01-play6b-control` | 0 | 41 | 0 | same, 660 ticks |
| `play-00-stock-control` | 0 | 46 | 0 | `totalTicks=1158 exceptions=0 tick-limit=0` |
| `play-01-play6b-control` | 0 | 46 | 0 | same, 1,158 ticks |

`[emulator]` The encoder negative control's 703-byte stderr begins:

```text
java.lang.NullPointerException: Cannot load from byte/boolean array because "this.executableMemory[<local3>]" is null
    at com.nikonhacker.emu.memory.DebuggableMemory.loadInstruction8(DebuggableMemory.java:250)
    at com.nikonhacker.emu.memory.DebuggableMemory.loadInstruction16(DebuggableMemory.java:258)
```

Its stdout records `pc=FFFFFFFF`; this is an unmapped-instruction-fetch stop in the emulator, not a camera exception.

### 1.2 Output stock control, key path-2 size-0 lines

The two long job/register lines are elided only in this display; the other lines are verbatim.

```text
path 2: raw in 1984 x 1120 (start 7,10 of 1992 x 1126), preview 640 x 360, ratios 396/398 793/796
    picture 1984 x 1116, line 1984, engine line 1984, colour at +21E800, end +3333120 of 4128768 ok
    brightness: source pitch 1984, 1984 x 1116 at 8D000001 -> pitch 1920, 1920 x 1080 at 8E000000
    job-before-1A2258 brightness: ... 40=0000 42=0001 44=0084 46=00A4 48=0108 4A=0108 ...
    rz-after-1A2258 brightness: ... 10=0084 12=00A4 14=0108 16=0108 18=0780 1A=0438 20=07C0 22=0780 ...
    hardware brightness: ratio 264/256 across, 264/256 down, out 1920 x 1080, lines 1984/1920, reads about 1980 x 1113 of 1984 x 1116 ok
```

`[emulator]` The full, unelided fields are in `output-00-stock-control.stdout.txt`. Exact nonzero output-control stop categories are: `RETURN-STOP=66`; `INT-SKIP 052EAC=6`, `241530=18`, `24153C=18`; `SKIP-STUB 1A087E=42`, `1A090E=42`, `1A20E0=36`, `1A2168=36`, `1A364C=36`, `1A366C=36`, `1A368C=36`, `1A36AC=36`, `1A36D4=36`, `1A3732=36`, `1ACB48=18`, `1AD0D0=18`, `1B5068=84`, `24D452=36`, `24D522=6`; `TRACE 1A27F8=18`, `1A29CE=18`, `1A22EA=36`. There is no `UNEXPECTED-BREAK`; the other three predeclared skip addresses have zero hits.

`[emulator]` Stock and PLAY6B each have 180 data lines. Exactly four differ: paths 2 and 5 change `start 7,10` to `start 7,2014`, and their register lines change `18=A` to `18=7DE`. All job fields, ratios, output sizes, buffer-end arithmetic and stop counts are unchanged.

### 1.3 Encoder stock control, verbatim key lines

```text
[SEED] resident loaded at mem 0xE0000..0xFFFFF; F56DC=FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF F56EC=FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF F50B0=FFFFFFFFFFFFFFFF
[SEED] synthetic JT word mem=0x0F56F0 = 000AD332 (resident supplied FFFFFFFF)
[RESULT] label=encoder-01-stock-control outcome=BREAK 82A848C0 ticks=698 exceptions=0 tick-limit=0
[CFG] W=0780(1920) H=0440(1088) +4=78(120) +5=44 +6=44 +8=0110 +A=00 +3C=00000000 +40=00000000
[LAYOUT] FP=9D38FFE8 byte[-1]=04 byte[-2]=1E byte[-3]=02 (class, (widthBlocks+3)>>2, widthBlocks<=64?1:2)
```

`[emulator]` The stock and PLAY6B traces, config, layout, queue bytes and stop counts are identical. Every successful full run has one each of `BREAK 0AD148, 0AD30A, 0AD322, 0AD332, 0AD400, 0AD4E2, 0AD4E8, 0AD4EA, 0AD536, 0AD560, 0AD578, 0AD58A, 0AD602, 0AD60E, 0AD614, 0F50B0, 82A848C0`, plus `STUB-SKIP F50B0 PC=RP=1`. The stub leaves `R4=0x22`; the final external target is not executed.

## 2. Resize/output proofs

### 2.1 Exact candidate sites

`[code]` Output words are at mem `0x35C700` (file `0x31C700`), stock `0780 0438`. Candidate words used were `07C0 0438`, `07C0 045C`, `0800 0438`, `08C0 045C`, `0980 045C`, and `0A00 045C`.

`[code]` The pitch-mask changes were verified both as the requested individual bytes and as whole-instruction RAM writes:

| mem / file | stock | widened | meaning |
|---|---|---|---|
| `0x8A980` / `0x4A980` | `F8` | `F0` | clear mask becomes `0xFFFFF000` |
| `0x8A986` / `0x4A986` | `07` | `0F` | setter mask `0x07FF→0x0FFF` |
| `0x8A99A` / `0x4A99A` | `07` | `0F` | getter mask `0x07FF→0x0FFF` |

The corresponding verified sites are `0x8A97C:9F82FFFFF800→9F82FFFFF000`, `0x8A984:9B0207FF→9B020FFF`, and `0x8A998:9B0007FF→9B000FFF` (14 site bytes, three actually different).

### 2.2 Normal job-builder path: equal dimensions do not produce 256

`[code]` `0x2413F0` loads `0x35C700`; `0x2413F6` scales the recording-size index by four. In `0x1A27F8`, `0x1A2804`/`0x1A2808` and `0x1A2816`/`0x1A281A` form `(source−1)<<8` before division. Normally the job word at `+0x40` is 1, so `0x1A22E2` branches to `0x1A22EA` and uses job ratio fields `+0x44/+0x46/+0x48/+0x4A`.

`[emulator]` Path-2/size-0 results (all exited 0 with empty stderr, `exceptions=0`, `tick-limit=0`, and zero `READS TOO FAR`):

| log | picture | saved output | job/RZ across/down | approximate source area read | picture end / slot | ticks |
|---|---|---|---|---|---|---:|
| stock control | 1984×1116 | 1920×1080 | 264/264 | 1980×1113 | 3,333,120 / 4,128,768, ok | 44,621 |
| `output-02` | 1984×1116 | 1984×1080 | 255/264 | 1976×1113 | same, ok | 44,993 |
| `output-03` | 1984×1116 | 1984×1116 | 255/255 | 1976×1111 | same, ok | 45,117 |
| `output-04`, output only | 1984×1116 | 2048×1080 | 247/264 | 1976×1113 | same, ok | 44,993 |
| `output-05` | 2048×1116 | 2048×1080 | 255/264 | 2040×1113 | 3,440,640, ok | 44,993 |
| `output-07` | 2240×1116 | 2240×1116 | 255/255 | 2231×1111 | 3,763,200, ok | 44,993 |
| `output-09` | 2432×1116 | 2432×1116 | 255/255 | 2422×1111 | 4,085,760, ok | 44,869 |
| `output-11` | 2560×1116 | 2560×1116 | 255/255 | 2550×1111 | 4,300,800 / 4,128,768, **TOO BIG** | 44,869 |
| `output-13`, slot widened | 2560×1116 | 2560×1116 | 255/255 | 2550×1111 | 4,300,800 / 4,325,376, ok | 44,869 |

`[emulator]` Thus changing only the output table to 2048×1080 upscales the seeded 1984-wide picture (`247/256`), not a source of more real recorded pixels. Equal source/output dimensions take the normal branch but produce `00FF` rather than `0100`. The 1116-high value passes through the ratio arithmetic without rejection; it does not produce an exact normal-path 1:1 ratio.

`[emulator]` The 2560 stock-slot run prints exactly two `TOO BIG` flags (paths 2 and 5). Setting mem `0x13A3BA` (file `0x0FA3BA`) `003F0000→00420000` changes the synthetic slot limit to 4,325,376 and both flags disappear. This is arithmetic on the harness's slot value, not proof that enlarging the real pool is safe.

### 2.3 Recompute branch: a real 256/256 path, and the two bytes that select it

`[code]` `0x1A22E2` tests the job word at `+0x40`; zero selects `0x1A2312`. The job builder stores 1 at two sites:

```text
001A294A  C010  LDI:8 #0x01,R0       ; 001A294E ST R0,@(0x40,R11)
001A298E  C010  LDI:8 #0x01,R0       ; 001A2992 ST R0,@(0x40,R8)
```

The tested RAM changes are `0x1A294A:C010→C000` and `0x1A298E:C010→C000` (files `0x16294A` and `0x16298E`). These are instruction-immediate changes, not table-only changes.

`[emulator]` Clearing the synthetic job word selects `TRACE 1A2312=36`; equal dimensions then produce `256/256` and a full source-area read. Leaving the word at 1 but synthetically forcing job `+0x48/+0x4A=0x0100` also writes 256 to the register image through `0x1A22EA`. The force-256 diagnostic is not a firmware design: applying it indiscriminately to every synthetic path/size printed 8 `READS TOO FAR` lines for 1984 and 12 for 2240. Clearing/recomputing had zero such flags.

`[emulator]` The two immediate edits make the firmware's own job builder select the recompute branch; no post-build job edit is used:

| log | saved output | RZ across/down | source area read | full-log flags | ticks |
|---|---|---|---|---|---:|
| `output-21`, stock output + recompute | 1920×1080 | 264/264 | 1980×1113 | 0 TOO BIG, 0 READS TOO FAR | 61,415 |
| `output-22` | 1984×1116 | 256/256 | 1984×1116 | 0 / 0 | 61,911 |
| `output-24` | 1984×1080 | 256/264 | 1984×1113 | 0 / 0 | 61,787 |
| `output-25` | 2048×1080 | 256/264 | 2048×1113 | 0 / 0 | 62,035 |
| `output-23` | 2240×1116 | 256/256 | 2240×1116 | 0 / 0 | 61,787 |
| `output-26` | 2432×1116 | 256/256 | 2432×1116 | 0 / 0 | 61,663 |
| `output-27`, enlarged picture slot | 2560×1116 | 256/256 | 2560×1116 | 0 / 0 | 61,663 |

`[emulator]` Therefore Step 1 at 1984×1080 has an emulator-proven horizontal 1:1 register path (`256/256`), while vertical reduction remains `264/256`. At 1984×1116 and 2240×1116 both axes are `256/256` under synthetic state. This is not evidence that resize hardware accepts those values.

`[emulator]` The final 2240 output run with id 66, PLAY6B-relative id 98, pitch-mask edits, and both recompute immediates (`output-28-2240-id98-recompute`, 232 stdout lines, exit 0, empty stderr) prints:

```text
path 2: raw in 2240 x 1120 (start 7,1774 of 2248 x 1126), preview 640 x 360, ratios 448/398 896/796
    picture 2240 x 1116, line 2240, engine line 2240, colour at +264800, end +3763200 of 4128768 ok
    brightness: source pitch 2240, 2240 x 1116 at 8D000043 -> pitch 2240, 2240 x 1116 at 8E000000
    hardware brightness: ratio 256/256 across, 256/256 down, out 2240 x 1116, lines 2240/2240, reads about 2240 x 1116 of 2240 x 1116 ok
[STOPREASONS] TRACE 1A2312                 36
[STOPREASONS] TRACE 1A27F8                 18
[STOPREASONS] total ticks=61787 exceptions=0 tick-limit=0 unmapped-memory-count=0 hardware-poll-skip-stubs=126
```

`[emulator]` It has zero `TOO BIG` and zero `READS TOO FAR` across all six paths and all three recording sizes.

`[emulator]` Process note: the first attempted second recompute site used `0x1A2990` and stopped before any routine ran with `ORIG MISMATCH id=0 mem=1A2990 expected=C010 got=C40D` (exit 1, 4 stdout lines, 221 stderr bytes). Only the first verified prefix byte had been changed in that process. Fresh-image runs with the corrected `0x1A298E` site produced the results above; the failed logs are preserved as `output-21a-failed-wrong-second-site.*.txt`.

### 2.4 Pitch-mask software effect only

`[emulator]` For each of 2048×1080, 2240×1116, 2432×1116, and 2560×1116, the with-pitch and without-pitch runs have byte-identical 180-line data blocks, including jobs, ratios, resize-register images and stop counts. Only input/patch lines differ. These mask sites are not executed by the output harness.

`[emulator]` Direct `PitchProof` controls each have 60 return breakpoints, 660 ticks, `exceptions=0`, `tick-limit=0`. Stock and PLAY6B rows are identical. With initial halfword zero:

| pitch argument | stock register after/getter | 12-bit register after/getter |
|---:|---|---|
| 1984 | `07C0 / 07C0` | `07C0 / 07C0` |
| 2048 | `0000 / 0000` | `0800 / 0800` |
| 2240 | `00C0 / 00C0` | `08C0 / 08C0` |
| 2560 | `0200 / 0200` | `0A00 / 0A00` |
| 4095 | `07FF / 07FF` | `0FFF / 0FFF` |

`[code]` Widening permission is not setting the real caller's argument: `0x8833C` is `9B04 0780` before `CALL @0x8A974`, so that caller still supplies 1920. The tested mask edits alone do not make that call site pass 1984 or 2240.

## 3. Encoder proofs

### 3.1 Seeds, exact writes and stop boundary

`[code]` `0xAD332` is `LDI:20 #0x0780,R0`; `0xAD336` stores it to `0xC745C`. `0xAD338` loads `0x0440`; `0xAD400` stores it to `0xC745E`. `0xAD4E2` reloads width, `0xAD4E6 ASR #4`, and `0xAD4E8 STB` writes width/16 to `0xC7460`. Height/16 is written at `0xAD4F2` and `0xAD4FC`; height/4 at `0xAD506`. Layout compares at `0xAD536`–`0xAD55E` use `0x20/0x40/0x60`; `0xAD56E`–`0xAD578` uses `0x40`.

`[code]` The tested immediate sites are:

| intended value | mem / file | change |
|---|---|---|
| width 1984 | `0xAD334` / `0x06D334` | `0780→07C0` |
| width 2240 | same | `0780→08C0` |
| literal height 1080 | `0xAD33A` / `0x06D33A` | `0440→0438` |
| literal height 1116 | same | `0440→045C` |
| coded-height candidate 1120 | same | `0440→0460` |
| stock/coded height 1088 | same | leave `0440` |

`[emulator]` Direct entry is synthetic: `R4=OBJ=0x9D3C0000`, object `+0x98=2`, `+0x9C/+0x40/+0x48/+0x70=0`, `0xC74A0=1`, resident loaded, and `0xF56F0=0x000AD332`. `0xF50B0` is skipped with `PC=RP`; `0x82A848C0` is a breakpoint before any external code. These seeds are required because the resident table is `FF`.

### 3.2 Output table is not the encoder-width source in this harness

`[emulator]` `encoder-04-output-only-1984x1116` changes `0x35C700` to 1984×1116 but leaves the encoder immediate stock. It finishes at `BREAK 82A848C0` in 698 ticks with:

```text
[CFG] W=0780(1920) H=0440(1088) +4=78(120) +5=44 +6=44 +8=0110 +A=00 +3C=00000000 +40=00000000
[LAYOUT] FP=9D38FFE8 byte[-1]=04 byte[-2]=1E byte[-3]=02 ...
```

`[emulator]` Changing the immediate to `07C0` makes `0xAD4E8` write `0x7C`; changing it to `08C0` writes `0x8C`. In this direct-driver harness the resize output table alone does not supply encoder width.

### 3.3 Candidate config/layout results

`[emulator]` Every row below ended at `BREAK 82A848C0`, 698 ticks, `exceptions=0`, `tick-limit=0`, empty stderr. `layout` is the three stack bytes at `FP−1/−2/−3`.

| run | `C745C` W×H | `+4` W/16 | `+5/+6` H/16 | `+8` H/4 | layout |
|---|---|---:|---|---|---|
| stock / PLAY6B | 1920×1088 | `78` = 120 | `44/44` = 68 | `0110` = 272 | `04/1E/02` |
| 1984×1088 | 1984×1088 | `7C` = 124 | `44/44` | `0110` | `04/1F/02` |
| 1984×1080 literal | 1984×1080 | `7C` | `43/43` = 67 | `010E` = 270 | `04/1F/02` |
| 1984×1116 literal | 1984×1116 | `7C` | `45/45` = 69 | `0117` = 279 | `04/1F/02` |
| 1984×1120 | 1984×1120 | `7C` | `46/46` = 70 | `0118` = 280 | `04/1F/02` |
| 2240×1116 literal | 2240×1116 | `8C` = 140 | `45/45` = 69 | `0117` = 279 | `04/23/02` |
| 2240×1120 | 2240×1120 | `8C` | `46/46` = 70 | `0118` = 280 | `04/23/02` |

`[emulator]` Literal 1116 is truncated by the executed shifts: `1116>>4=69` with remainder 12, and `1116>>2=279`. The 1120 variant yields 70 and 280. The harness does not decide which coded height a real encoder requires. Width classes are already saturated in stock: 120, 124 and 140 blocks all produce class 4 and secondary class 2; only the `(widthBlocks+3)>>2` byte changes `1E→1F→23`.

`[emulator]` Exact 2240×1116 config/queue capture (`encoder-09-2240x1116-literal.stdout.txt`):

```text
[CFG] C745C..C74A3=08C0045C8C4545D60117003CFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF010102020303040506080A0D1014192028334051000000000000000000000000000000000000000000000001
[LAYOUT] FP=9D38FFE8 byte[-1]=04 byte[-2]=23 byte[-3]=02 (class, (widthBlocks+3)>>2, widthBlocks<=64?1:2)
[QUEUE] C74A4..C7503=00010029000000000000000071340000000008C002300022000200B302300023008C396C71C004C9004608C0022023440000008D0000000000000000000000000000000000000000
```

`[emulator]` Stock's corresponding queue line is:

```text
[QUEUE] C74A4..C7503=0001002900000000000000005FA000000000078002300022000200B302300023008C3138602C041A00460780021023430000008D0000000000000000000000000000000000000000
```

`[emulator]` These are RAM messages after the documented `0xF50B0` skip, not hardware acceptance or proof of message delivery. No later external routine or codec hardware ran.

### 3.4 Macroblock arithmetic and the unreached real caller

`[code]` Using the driver's 16×16 blocks, stock is `120×68=8160` macroblocks; 1984×1088 is `124×68=8432`; 1984×1120 is `124×70=8680`; 2240×1120 is `140×70=9800`. `[doc claim]` `WIDER-STUDY.md` records an H.264 level-4.0 budget of 8192 macroblocks. The origin/acceptance of a level byte is not established here.

`[code]` The driver's reachable instructions read the hardcoded immediate, not `0x35C700`. A full-asm literal scan finds only the definition line for `000AD2C8`; computed/indirect callers are not excluded. `[emulator]` The harness enters the driver directly and therefore cannot identify the real recording caller, prove that mode 2 is the camera's active mode, or exclude later config overwrites after `0x82A848C0`.

## 4. Buffer and memory checks

### 4.1 Raster setup executed, allocator not executed

`[code]` The 1080p case at `0x6D6EC` hardcodes `LDI:32 #0x001FE000` (2,088,960 = 1920×1088), then `0x6D6F2/0x6D6F6` load stride/width 1920 and `0x6D6FA` loads display height 1080. The tested candidate sites are `0x6D6EE` (size), `0x6D6F4` (stride), `0x6D6F8` (width), and `0x6D6FC` (display height). The output table is a different address and does not alter these immediates.

`[emulator]` Stock and PLAY6B each reach `BREAK 0609BE` in 67 ticks, `exceptions=0`, `tick-limit=0`. Stock arguments include `R4=0x8E000000`, end `0x8E1FE000`, stride/width 1920, stack height `0x438`. `0x6D850` is skipped with `PC=RP`; `0x609BE` is not executed. An output-table-only 1984×1080 run leaves all these values stock.

`[emulator]` Candidate runs use coded height 1088 for 1080 display height and 1120 for 1116 display height. All exit 0 in 67 ticks. `nineYUV` below is only multiplication by the `[doc claim]` nine-slot count from `VIDEO-PIPELINE.md`, not an observed allocation:

| run | luma immediate / computed end | YUV420 per frame | per-frame Δ from stock | 9× arithmetic |
|---|---|---:|---:|---:|
| stock | 2,088,960 / `8E1FE000` | 3,133,440 | 0 | 28,200,960 |
| 1984×1080, coded 1088 | 2,158,592 / `8E20F000` | 3,237,888 | +104,448 | 29,140,992 |
| 1984×1116, coded 1120 | 2,222,080 / `8E21E800` | 3,333,120 | +199,680 | 29,998,080 |
| 2048×1080, coded 1088 | 2,228,224 / `8E220000` | 3,342,336 | +208,896 | 30,081,024 |
| 2240×1116, coded 1120 | 2,508,800 / `8E264800` | 3,763,200 | +629,760 | 33,868,800 |
| 2432×1116, coded 1120 | 2,723,840 / `8E299000` | 4,085,760 | +952,320 | 36,771,840 |
| 2560×1116, coded 1120 | 2,867,200 / `8E2BC000` | 4,300,800 | +1,167,360 | 38,707,200 |

`[code]` The resize harness's synthetic destinations are `0x8E000000` and `0x8E1FE000`, a separation of `0x1FE000` = 2,088,960 B. Even tightly packed Step 1 output exceeds that separation: 1984×1080 = 2,142,720 B (+53,760); 1984×1116 = 2,214,144 B (+125,184); 2240×1116 = 2,499,840 B (+410,880). `[emulator]` The candidate job pitches are the candidate widths, so output-table/encoder edits without raster/buffer changes leave a demonstrated size mismatch in this synthetic layout. This is not a claim about an unobserved physical allocator map.

`[code]` The related codec work-area constants are `0x2FD000` = 3,133,440 at `0x88320` and luma `0x1FE000` at `0x8832E`. `[unknown]` Whether the pool has the additional bytes, how `0x6D794` (the twin raster routine) must change, and whether all callers stay coherent remain unsettled; see §6.

### 4.2 Picture slot is separate from saved-frame buffers

`[emulator]` Source-picture end values are 3,333,120 stock, 3,440,640 at 2048, 3,763,200 at 2240, 4,085,760 at 2432, and 4,300,800 at 2560. The stock picture-slot limit is 4,128,768. Only 2560 exceeds it in these runs; the synthetic `0x420000` slot change removes that arithmetic flag. These picture-slot results do not prove capacity of the distinct recording/encoder/playback buffers.

## 5. Playback and byte-overlap checks

### 5.1 Playback layout/getter/stream-size proof

`[emulator]` `BiggerPlayProof` runs stock first, then PLAY6B, then full in-RAM Step 1 and Step 2 sets. All four exit 0 with empty stderr, 1,158 ticks, `exceptions=0`, `tick-limit=0`. Stock/PLAY6B logs have 46 stdout lines; Step 1 has 58 (12 verified change sites); Step 2 has 74 (28 sites). Their 21 data lines are byte-identical:

```text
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

`[emulator]` Exact stops are 18 size-check breakpoints (pass at `0x70CB4/0x70F88/0x711A4` for 1,519,088 and 3,145,728; fail at `0x70C8C/0x70F60/0x7117C` for the four larger sizes), four getter returns and one layout return to `0x9D380020`.

`[emulator]` No candidate output/encoder/pitch/recompute/raster/source byte changes alter those exercised routines' results. This says nothing about H.264 SPS acceptance, macroblock level, decoded frame dimensions, MOV boxes, decoder throughput, or playback of an actual wider file. No codec or synthetic parser test was fabricated.

### 5.2 Exact overlap counts

`[code]` `overlap_report.py` computes set intersections over decoded-main-program file offsets. “Full” counts every byte in a verified write site; “actual” counts only bytes whose old/new values differ. Reference sizes are id 66 = 36/18, id 98 = 4/4, id 100 = 48/46, id 101 = 105/105, id 102 = 1/1. The extra ranges are jump table file `0x517300–0x517363` (100 B), vector `0x9FFFC–0x9FFFF` (4 B), and hook `0x95C00–0x95C2B` (44 B).

| candidate set (full/actual bytes) | id 66 | id 98 | id 100 | id 101 | id 102 | jump table | vector | hook | PROTECTED |
|---|---|---|---|---|---|---|---|---|---|
| Step 1 full, 36/14 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 |
| Step 2 full incl. 66/98, 76/40 | 36/18 | 4/4 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 |
| Step 2 core excluding 66/98, 36/18 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 |
| 2560 alternative + slot, 58/35 | 36/28 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 | 0/0 |

`[code]` The nonzero id-66 intersections are inclusion of id 66 itself or alternative values at the same picture-table sites; the 2048/2432/2560 alternatives are not combinable with id 66. Step 1 and the Step 2 additions outside 66/98 have zero intersections with every listed protected/reference region.

`[code]` Each `preflash.py` PROTECTED subrange also has 0 full and 0 actual overlaps for every row: startup file `0x0–0xDFF` (3,584 B), below hook `0x94A38–0x95BFF` (4,552 B), and above hook/vector `0x95C2C–0x9FFFB` (41,936 B).

`[code]` Id 66 has zero full/actual overlap with ids 68, 70, 90, 100, 101, 102 and the extra ranges. Id 98 overlaps id 90 at 4/4 bytes and has zero overlap with ids 68, 70, 100, 101, 102 and the extra ranges. The database id-98 `orig=000A` therefore cannot be applied verbatim to PLAY6B, which holds `07DE`; candidate runs use the explicit PLAY6B-relative `07DE→06EE` RAM changes and verify them.

## 6. Emulator limits and `[unknown]` list

`[code]` / `[emulator]` These are properties of the harness, not the camera:

1. **No kernel or external interrupts.** Three `INT #0x40` instructions are skipped in the output harness. No tasks, locks, semaphores, timers or interrupt sources run.
2. **Stubbed calls.** The output harness retains 18 skip stubs, including job dispatch `0x1ACB48`; `0x6D850` is skipped in the raster harness; `0xF50B0` is skipped in encoder full runs. Computed-call traces are not a census of all callers.
3. **Plain RAM instead of hardware.** `0x40010000`, `0x400F0000`, `0x5001410C`, config and queue areas are synthetic memory. There is no picture engine, resize unit, codec, encoder program, DMA, IMGA or hardware throughput model.
4. **No real allocation result.** `0x609BE` is a stop boundary, not an executed allocator. `DebuggableMemory` can auto-map data pages; `unmapped-memory-count=0` is not evidence that an address or pool exists on hardware.
5. **No encoded/muxed file.** There are no encoded bits, SPS, H.264 level decision, MOV boxes, file writer, filesystem or saved `.MOV`. A 1:1 register ratio is not proof of more real pixels in a camera file.
6. **No playback decoder.** The playback harness covers layout/getters/stream-size compares only. It cannot accept/reject wider SPS or frames.
7. **No flash/SD/USB/camera.** Images were only read into emulator RAM; no firmware output or device operation occurred.

| `[unknown]` | exact trace that would settle it |
|---|---|
| Real runtime contents of `0xF56DC`, `0xF56EC`, `0xF50B0`, and where they are initialized | camera/RAM dump immediately before `0xAD2C8`, or an emulator trace that includes the actual resident initialization/copy path; the supplied dump is `FF` there |
| Real `0xAD2C8` caller, active mode, and whether `0x35C700` affects encoder config elsewhere | entry trace of `R4`, object `+0x98`, RP/call stack, then watchpoints on `0xC745C`, `0xC745E`, `0xC7460` through the external tail; include the real caller rather than direct entry |
| Whether resize hardware accepts 1984/2048/2240+ and the recompute/256 fields | runtime `0x400F0000`/`0x401F0000` register trace plus DMA input/output addresses and measured saved-pixel columns; the emulator has no resize model |
| Required encoder height for saved 1080/1116 and whether literal 1116 is legal | driver/config trace through the real external tail, resulting SPS `pic_width_in_mbs_minus1`/height and crop fields, and encoded-frame inspection; compare literal 1116 with coded 1120 |
| H.264 level acceptance for 8432/8680/9800 macroblocks | parse actual SPS `level_idc` and dimensions from a recorded file and run the real decoder; trace any level-byte origin and acceptance check |
| Real codec pitch argument and hardware field width | watch the actual callers of `0x8A974` (including `0x8833C`), read `0x5001410C` after each call, and consult the SoC/codec register documentation or a camera-side register trace |
| MOV writer width/height and crop handling | watch the real box writer and parse `avc1`/`tkhd`/`mdhd` plus SPS from the resulting file; no writer was emulated |
| Free space and coherence of raster/frame pools, including twin `0x6D794` | execute/trace `0x609BE` and its allocator with real pool state, log returned addresses/sizes for every slot, and check both raster routines and all callers |
| Playback of a wider recorded file | an actual recorded-file parse followed by an in-camera playback trace; the 21 unchanged `PlayProof` lines cannot settle this |
| Camera behaviour of the synthetic 2048/2432/2560 source tables and any wider saved file | single-variable camera tests with full register/DMA/SPS/file traces; the table-only emulator variants are not complete camera designs |

## 7. Tagged summary (<=300 words)

`[emulator]` Stock controls ran first. Output stock/PLAY6B each completed 180 data lines in 44,621 ticks, with only the known four start/register differences; exceptions and tick-limit hits were zero. Encoder, raster, pitch and playback controls also matched PLAY6B in their exercised outputs.

`[emulator]` Output-table-only 1984×1080/1116 produces normal-path ratios 255/264 and 255/255, not exact 1:1. Output-only 2048×1080 gives 247/264 from the 1984 source, so it is upscaling. Selecting the recompute branch with RAM edits `0x1A294A:C010→C000` and `0x1A298E:C010→C000` produces 256/264 at 1984×1080 and 256/256 at 1984×1116 and 2240×1116, with full-width reads at 1080, full 1984/2240×1116 reads at 1116, and zero `READS TOO FAR` in the complete runs.

`[emulator]` Encoder output-table-only edits leave config 1920×1088. `0xAD334:0780→07C0/08C0` supplies 1984/2240 and width/16 bytes `7C/8C`; literal 1116 yields height/16 `45` (69), while 1120 yields `46` (70). Runs stop at synthetic external breakpoint `0x82A848C0`, not codec acceptance.

`[emulator]` Raster output-table-only edits leave the 1920×1088 allocation arguments stock. Candidate raster arguments require 2,158,592 luma bytes for 1984×1088 and 2,508,800 for 2240×1120; allocator success is unknown. Pitch-mask edits leave all resize data unchanged; stock masks truncate 2048/2240, widened synthetic RAM masks preserve them.

`[code]` Step 1 and Step 2 additions have zero protected/hook/vector/playback-table overlaps; id 98 overlaps installed id 90 at four bytes.

`[unknown]` Real caller state, resident initialization, codec pitch arguments, buffer capacity, encoder height/level, MOV dimensions and playback require the exact runtime/file/camera traces in §6.

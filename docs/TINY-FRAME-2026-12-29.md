# Tiny-frame investigation (2026-12-29)

Status: active; decisive build `NOSKIPALL` ready on card, not yet camera-tested.

## Problem

At 1984x1080 many recordings contain 64-67-byte tiny H.264 slices (valid slice
header plus zero/`00 00 03` CABAC bytes) between full frames of 150-800 KB.
These tiny frames are real tiny encoder outputs, not a card or parser artifact.

## Timeline and corrections

- `[camera]` QPR4 (before guard) ring: 264 frames = 210 normal path + 54 skip
  path calls; clip `102D3200/DSC_1695.MOV` had 105 tiny frames. This led to an
  initial hypothesis that tiny frames = skip branch `0x0148AF52 -> 0x0148BC08`.
- `[camera]` QPR4G = QPR4 + SKIPGUARD2 (id 186, `0x0148AF50 BNE -> BRA` so the
  skip branch is unreachable): ring total 31, normal 31, **skip 0**, yet clip
  `104D3200/DSC_1696.MOV` still had 2 tiny frames. Hypothesis corrected:
  tiny frames are NOT caused by entering the s11 skip branch.
- `[code]` QPR4 had a probe bug: it read `C7B80`/`C7B90` as bytes (MSB of a
  big-endian dword, always 0). QPR5 (id 187) fixed this by recording full
  dwords and low bytes.
- `[camera]` QPR5G = QPR5 + guard: ring total 34, normal 34, skip 0; clips
  `105D3200/DSC_1696/1697` one tiny at idx 20. Ring last 16 records showed
  seq 30/32/33 with `C7B90=1`, `CACC8=1/2`, `C7AD8=0x3300fc` (QP51), and
  distinct descriptor bytes vs normal frames.
- `[camera]` Direct slice-header parsing of the clips with reference SPS/PPS:
  every tiny frame has **slice QP 51** (sentinel); normal full frames have
  QP 1 (keyframes 45/129).
- `[camera]` SKIPGUARD3 = guard + id 188 (`0x0148A9BA BNE:D -> BRA:D` to skip
  the conditional QP51 write at `0x1488A9B4-C2`): clips
  `106D3200/DSC_1696/1697/1698` still had tiny frames with slice QP 51.
  Reason: a **second QP51 writer** at `0x0148AAC0` (`LDI #0x33,R0`) writes the
  default stack-job template byte, and it was still active.
- `[doc/camera]` Earlier tests: `NOSKIP` id 170 (force stored skip flag R0=0 at
  `0x148893B9/0x148893D3`) still showed tiny QP51 frames; `FQP36+NOSKIP+NOQP51`
  (id 171, `0x1488AAC0 0x33->0x24`) changed tiny slice header QP from 51 to 36
  but tiny frames persisted. Thus QP51 value alone is not proven to be the
  cause; other skip-flag side effects or encoder-core rate control may matter.

## What the code says

- `[code]` Per-frame state pointer `R10 = 0xC7B74`; skip flag is dword
  `[R10+0x1C] = 0xC7B90` (low byte `0xC7B93`). Only four writers exist in
  recovered code, all in the scheduler:
  - type 0/1 (`0x148893A8`): writes 0;
  - type 2 P (`0x148893B4-BC`): `CACC8` getter `0xF3EAA`; if `CACC8==1`
    writes 1 (id 170 forces this to 0);
  - type 3 B (`0x148893CA-D6`): callback `[0xC7AC0]`; if nonzero writes 1
    (id 170 forces 0).
- `[code]` `CACC8` getter `0x01493EAA`, setter `0x01493EB4`; s02 calls them
  with only 0/2; observed `CACC8=1` writer is not in recovered code `[unknown]`.
- `[code]` Skip flag is read in multiple descriptor-builder places
  (`0x1488A860/A8CC/A99A/A9B6/AC5A/ADAA/AF4C`), including QP51 writes at
  `0x1488A9B4-C2` and `0x1488AAC0`, plus counter/timing and callback branches.
- `[code]` `0x1488AF50` guard, if skip=1 and not patched, jumps to
  `0x000EBC08` (alias of s02 `0x0148BC08` skip handler), which builds a
  0x24-byte skip record and pushes it via s03 `0x01494674`, skipping normal
  descriptor submit `0x1488104E`.
- `[code]` No readable code in s02/s11, s03, s09 or the FR writer constructs a
  65-byte slice or 0x41 NAL. FR only parses/copies encoder-returned NALs; if
  tiny slices survive a clean normal-path descriptor, they come from the
  encoder core/hardware (or an unidentified post-descriptor path).

## Decisive build: NOSKIPALL (id set ready, on card not flashed)

`SPSCP2-MB34-NOSKIPALL` = SPSCP2-MB34 base + patches:
- 170 NOSKIP: force stored `C7B90=0` for P/B scheduler writes;
- 186 SKIPGUARD2: guard branch unconditional normal;
- 188 SKIPGUARD3-QP1: skip conditional QP51 write at `0x1488A9BA`;
- 901 NOQP51A: `0x0148A9BE` `0x33 -> 0x01` (QP51 immediate -> QP1);
- 902 NOQP51B: `0x0148AAC0` `0x33 -> 0x01` (default template QP1);
- 903 CACC8OFF: s03 getter `0x01493EB2` `LDUB -> LDI #0,R4` (always return 0);
- 900 QPR5X: extended QPR5 probe recording real frame type, `CACC8`, `C7B90`
  low byte + dword extras, descriptor `+0x20..2F` and `+0x76..85` (slice QP
  at `+0x79`), `C7AD8`, `C7BFC`, rate state `C750C/C76B4/C7538`, `C7BF8`.

Build MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`; recovery
`SPSCP2-MB34-NOSKIPALL-main-program.bin` MD5
`d4a35faf138b505ce2ae0206005d6323`. Verify + preflight OK. Patch DB ids
900-903 added; `verify-image.py` lists build. All sites outside protected
ranges; cave at block1 `0x6A800` (660 B, same proven zero gap as QPR2/QPR5).

### Expected result on next camera test

Read ring from FR `0xC089D3A0` len `0x460` after recording (before power off):

- clean probe expected: all frames `path=1`, `normal=total`, `skip=0`,
  `D=total`, `CACC8=0`, slot `+7=0`, extras `C7B90=00000000`, `C7AD8` middle
  byte `0x01`, desc `+0x25=0x01`, desc `+0x79=0x01`.
- If **tiny 65/66-byte slices still exist** while probe shows all normal/QP1:
  `[inference]` s11 skip/QP/descriptor software path is eliminated; tiny
  slices are produced at the encoder core/hardware (or unidentified
  post-descriptor path).
- If **no tiny frames**: the software skip/QP set contained the cause; follow
  up with variants (without 903, without 170, QP-only) to attribute which
  signal.

## CACC8 / job-marker causal chain (agent trace, 2026-12-29)

- `[code]` `CACC8` getter `0x01493EAA` / setter `0x01493EB4` (s03). Only
  writer of `CACC8=1` is s03 `0x01492E86` (call `0x01492F36`), reached from
  `0x014904FE` (via s02 message dispatcher `0x0148EE90` opcode 7, caller s03
  `0x01494540`) and `0x014930AC` (caller unknown, likely event table). It
  inspects per-job entries at `0xC9244`/`0xCA11C`/`0xC8174` and sets
  `CACC8=1` unconditionally at the end. s11 scheduler converts `1` into `2`
  or `0` by frame type/state; P-frame skip flag is `CACC8==1`, B-frame skip
  uses callback `[0xC7AC0]`.
- `[code]` `C7B90` dword writers: only s11 scheduler four stores plus s09 init
  zero. id170 forces the two `LDI #1` stores to 0, so if the patch runs and
  QPR5X shows all zero, `C7B90` is 0 on every frame.
- `[code]` `C7B90=1` still changes the normal path even when the skip branch
  is bypassed:
  1. `[C7AB4+0x14]=1` at `0x1488A860..A8C6` -> descriptor byte `+0x0D`;
  2. `[C7AB4+0x18]=1` at `0x1488A8CC..D0`;
  3. conditional QP51 write `[C7AB4+0x25]=0x33` at `0x1488A99A..A9C2`;
  4. counter field `FP-0x35C=-1` (no increment) at `0x1488AC5A..ACA2`;
  5. callback selection: calls s03 `0x01491B86` (sets job-table marker
     `[0xC9244+R4*0x4C+0x38]=1`, `+0x3C=R5`) at `0x1488ADAA..ADC8` instead of
     `0x01490086`.
- `[code]` Two QP51 sources: conditional `0x0148A9BE` (`C7B90==1` path) and
  default stack template `0x0148AAC0` (`FP-0x207`), always 51. Camera id171
  (0x33->0x24) changed tiny slice header QP 51->36, proving the tiny-frame
  QP comes from the template, not from descriptor QP. The reader of template
  `FP-0x207` is not in readable s02/s03 `[unknown]`.
- `[inference]` When NOSKIPALL + QPR5X shows all-clean rings (`CACC8=0`,
  `C7B90=0`, QP1, descriptor `+0x79=1`) and tiny frames still exist, the
  readable s11 skip/QP/descriptor path is exonerated and encoder-core /
  undumped-codec-section origin is proven. If tiny frames vanish, variants
  D1-D3 (job marker `0x1488ADB0` BRA:D, counter branch `0x1488AC5C` CMP#2,
  flag clears `0x1488A868`/`0x1488A8D0`) attribute which `C7B90` side effect
  was causal; optional RC clamp QP1 (`0x148C0CC`/`0x148C0D2`) removes residual
  QP51 from `C7BF8..`.

## NOSKIPALL camera result (decisive, 2026-12-29)

- `[camera]` Flashed `SPSCP2-MB34-NOSKIPALL` (`5c6aface5ef70b8cdf28258d9f9e2a29`).
- `[camera]` QPR5X ring (`FR 0xC089D3A0` len `0x460`, MD5
  `cd6b445cb3329c97f1cf58ec67ef7ed0`): magic `QPR5`, total 407, normal 407,
  skip 0, D 407. Last 16 records (seq 392-407) all: `path=1`, **C7B90 dword
  = 0** (extras `00000000`), `C7AD8=0x000100fc` (QP 1, no QP51 sentinel),
  descriptor blocks normal/stable. The raw `CACC8` byte stayed 1 (s03 still
  sets it) but getter patch id903 made s11 read 0.
- `[camera]` Clips on full FAT32 card (both unfinalized, no moov):
  - `108D3200/DSC_1696.MOV`: 13,631,488 B, 33 frames, **4 tiny** at idx
    22,24,25,29; ~79 Mbps; tiny slice QP **1**.
  - `108D3200/DSC_1697.MOV`: 139,722,752 B, 403 frames (~16.8 s), **154 tiny
    (38.2%)** throughout including the last frames; ~66.5 Mbps; tiny slice QP
    **1** (149/154), rest 129 likely parser/keyframe edge; normal frames QP 1.
- `[camera]` Conclusion: tiny 65/66-byte slices persist when the s11 skip
  branch is unreachable, `C7B90=0`, both QP51 writers are forced to QP1, and
  descriptor QP is 1. **The software skip/QP/descriptor path is exonerated.**
  Tiny slices are produced by the encoder core/hardware (or an undumped codec
  path) under rate/bitrate pressure; QP51 was only a sentinel header present
  when the skip flag had been set, not the cause.
- `[unknown]` Why a 66.5 Mbps 403-frame clip on the full FAT32 card is
  unfinalized while B80F16 80.85 Mbps on the old card finalized; relates to
  W3 writer/finalization workstream.

## Related evidence

- Probe artifacts (temp, not in git): `qpr4_work.bin`, `qpr4g_work.bin`,
  `qpr5g_work.bin`; cave/emulator sources under
  `%TEMP%/opencode/qpr-probe/`, `qpr5x_cave.bin`, `Qpr5XEmu.java`.
- Earlier NOSKIP/NOQP51/FQP36 results: `docs/ENCODER-CAMPAIGN-2026-12-28.md`.
- Slice QP parsing helper: `%TEMP%/opencode/sliceqp.py` (reference SPS/PPS
  from finalized clip).

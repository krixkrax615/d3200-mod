# Real quantizer / encoder-core investigation (W2, 2026-12-29)

Status: readable quantizer paths mapped/emulated; real payload quantizer likely
in the encoder/second core (s06-s08 / hardware), not in readable codec CPU
fields. Source: read-only W2 agent with FR emulator harness (temp
`w2_quant/E104EEmu.java`, `E104EMap.java`).

## New structural facts

- `[emulator]/[code]` `0x014D4A00` is a command register; `0x014D4A10..` is
  the per-frame hardware job slot. `0x0148104E` type-4 handler writes the job
  body at `0x014D4A10..0x014D4A8B` (+ extension `0x014D4A16C..0x014D4A173`),
  then `0x014D4A00 = 0x01030000`, `0x014D4014 = 0x100` (doorbell).
- Read-back alias: real handler reads job via `0x010D4A10+off`; `0x010Dxxxx`
  is the codec-CPU-readable second-core window. `0x148C6EE` reads status
  table `0x010D3418 + (idx<<4)`.
- `[emulator]` `C785C` -> job field map: descriptor `n=0x7D` -> job `0x67` is
  the **slice-header QP**; `n=0x7B/0x7C` -> deblock `0x65/0x66`; `n=0x7E..8A`
  -> `0x68..0x8B`; `n=0x16C..0x17B` -> job `0x74..0x83` (per-frame budget/size);
  `n=0x17C..0x180` -> `0x16C..0x173`. The packed job word `0x014D4A64` =
  `[b7A | b7B | b7C | b7D(QP)]`; QP is byte `0x014D4A67` (live `0x00FCFA01`).
  **No other QP/quantizer-scale field exists in the type-4 job body.**
- `[camera]` QPR5G ring: `C750C=0x2000`, `C76B4=0x20` constant on every
  frame; `C7538=0`; descriptor QP 1; `C7BF8=1`, `C7BFC=0x0001002D`.
  Feedback equation `0x148881F8` is stable at `C76B4=32` (fixed point).

## Paths tested/ruled out as payload quantizer

| Path | Reaches hardware as | Verdict |
|---|---|---|
| Software RC completion `0x1488BEC4..0x1488C2xx` -> `C7BF8..` -> `C785C+0x7D` -> job `0x4A67` | slice header QP + deblock only | FQP19/24/30/36/42/51, QP37, Q50 changed header slice_qp_delta; full-frame avg stayed ~456-540 KB. Not payload quantizer [camera] |
| Driver-A scale `C745C+0x1C`/`0x14866356`/`0x014E653C` | driver-A lambda-like reg | QSCALE50 no size change; likely live-view/driver-A, not recording |
| Driver-B setup `0x1488755E..` registers | static regs | tested 6904 high, 6958, 695C, 6968 no meaningful size change; **untested builds:** id160 BMIN40 (696C 8->40), id173 RC6970_0 (6970 1->0), id175 DRV6884_28 (0x0303->0x2803), id172 S3B0, id176 D80_ALL0, id179 B48 |
| Driver-B RC feedback `0x148881F8..` | writes `0x014E/F6958` only once at setup from `C76B4`; QPR5G constant | not live quantizer [camera]/[code] |
| C755C table -> `0x014E/F6994` | per-frame classifier regs | TBLG40 small effect (484 vs 522 KB); TBLH40 stalled; not main QP |
| s09 budget math / target scaling + `0xAFEC0` factor16 | frame skip/drop budget | B80F16 80.85 Mbps 28.9% tiny, B100 62.9 Mbps 39% tiny, B120 117-125 Mbps 0 tiny; full-frame avg unchanged -> budget only drives skip/drop, not quantizer [camera] |
| s05 table `0x01040000` (53 BE32 Qstep values 51..20643) | read directly by second core | **QTBLX2 id177 built, camera-untested**; only codec-side ref is unused type-3 command; no readable caller passes type 3 |
| Stats regs `0x14E/F6A10..6B2C` | status only (read by feedback/classifier) | no writable control found |

- `[inference]` Every readable QP path converges on `C785C+0x7D` ->
  `0x014D4A67` = slice-header syntax, which the decoder follows (QP1/19/24/30/
  36/42/51) but payload size ignores (x264 QP42 re-encode of decoded frame is
  10.6 KB vs camera ~500 KB packet). Real quantizer/rate control is downstream
  in the **second core / encoder engine program (s06-s08 at 0x0108xxxx)**, its
  data table `0x01040000`, or an unmapped second-core register.
- `[unknown]` s06-s08 contents/ISA/role. Prior reads of `0x01080000/0x01088000/
  0x0108BC00` via CODECPROBE15-style stop cave returned identical zero+FF
  patterns, likely because program RAM is write-only/gated at stop, not absent.
  S07RED redirect froze camera: never redirect download targets.

## Safe inspection designs (temp, not built/flashed)

1. **COREVIS-LIVE** (best info/risk): reuse QPR5 hooks/cave at `0x82A8161C` to
   copy visible second-core window into ring slot on normal path before submit:
   `0x010D4A10..0x010D4A8F` job read alias, `0x010D0000..1C`, status table
   `0x010D3418 + i*0x10` (i=0..3), and first 8 dwords of `0x01080000`,
   `0x0108B000`, `0x0108BC00` while running, plus normal QPR5 state. Reads only;
   addresses already touched by real code; emulator-validate. If
   `0x010D4A10/3418` nonzero but `0x01080000` still zero -> program RAM not
   readable; if data appears -> dump s06-s08 in 8 KiB chunks while running.
2. **COREVIS-STOP-EARLY**: hook s09 stop before driver-B teardown
   (`0xAE3CC`/runtime `0x82A851E8`) and copy same windows to distinguish
   shutdown-gated zeros from write-only.
3. **Job/status sniffer only**: add `0x010D4A10/0x010D3418` copies to QPR5X
   (lowest risk fallback).
4. Do not blind-sweep unknown 0x010D/0x011D addresses; restrict to addresses
   real code touches. Offline A/B XOR of A s06 vs B s15 ciphertext for potential
   keystream reuse.

## Highest-information next experiments

1. **QTBLX2 (id177) already built** (`firmware/experimental/D3200_0104_mod-
   SPSCP2-MB34-QTBLX2.bin`), never camera-tested. Multiply 53 Qstep values by 2;
   expected full-frame avg drops clearly if table is active; no change means not
   the active quantizer (or core RC compensates). Then QTBL_X8 if inconclusive.
2. **COREVIS-LIVE probe build** to expose second-core job/status window and
   test program-RAM readability while running.
3. Finish already-built single-variable driver-B builds in order: id173
   RC6970_0, id175 DRV6884_28, id160 BMIN40, id172 S3B0, id179 B48.
4. If all negative, force only other job parameters (deblock bytes b7B/b7C
   job 0x4A65/66; budget fields `0x4A70..83`/`0x4A16C..173`) — no size movement
   would strongly support encoder-core/opaque microcode.
5. Stop condition: any experiment changing full-frame avg >25% identifies a
   real quantizer control; otherwise pivot to dumping/decrypting s06-s08.

## Offline decryption breakthrough + recovered A s06 code (W7 agent)

- `[computed]` Existing runtime plaintext dumps of variant A s01-s05 plus image
  ciphertext yield **92,304 bytes of contiguous keystream** `K[0:0x16890]`
  (`K_0_16890.bin`), ending where A s06 starts. Reused on variant B at equal
  cumulative offsets, it cleanly decrypts **B s10-s14 fully** and **B s15 prefix
  bytes 0..0x4E58** (FR code). Remaining opaque ~48 KB (A s06 rest, A s07/s08,
  B s15 tail, B s16, B s17).
- `[computed]/[inference]` XOR D over cum `0x1BE24..0x1C224` disassembles as
  active A s06 tail at VA `0x01085594..0x01085994` (488 instructions, zero
  invalid branches/bad stack), implying B s17 plaintext is zero. Recovered:
  - `0x01085586` / `0x01085618`: 11-way threshold selectors returning table
    bytes;
  - `0x010856A6`: struct-based helper calling them, multiplies by 0x18, shifts
    #10, accumulates (rate/parameter-selection flavour `[inference]`);
  - **`0x01085822`: clamp(R4+R5, 1, 51)** (`0x33` max), a strong candidate for a
    QP/quantizer-index clamp in the encoder core.
- `[computed]` A s05 full plaintext at `0x01040000`: first `0xD4` bytes are the
  53 Qstep values (round(51*2^(i/6))), followed by scan/threshold byte tables
  not touched by QTBLX2 (which scales only first 212 B). Runtime dump of
  `0x01040000` 8 KB shows live second-core workspace/tables beyond s05.
- `[code]` Block0 has no Qstep table/driver-A table/codec address refs.
- `[camera]/[computed]` Existing `qtablex2.mov` capture (4 min after QTBLX2
  build): 271 frames, 96 tiny, full-frame avg 504.5 KB vs ~522-549 KB baseline
  -> QTBLX2 likely already camera-tested and negative/weak; doc stale.
- `[code]` New patches added to DB:
  - **910 AQCLAMP_MAX30**: A s06 clamp max 51->30 (VA `0x01085826/2E`).
  - **911 AQCLAMP_FORCE40**: force clamp return to 40 (VA `0x01085832/34`).
  - 912 QTBL_X4, 913 QTBL_ALLMAX, 914 QTBL_ALLMIN (Qstep table diagnostics).
- Built/verified SPSCP2-MB34 base builds (all verify + preflight OK):
  - `SPSCP2-MB34-AQCLAMP_MAX30` MD5 `3ac106e870a3ba155fc9c4bb1bc8c214`,
    recovery `982a986d6b140777bf8ff3ac71a0a662`
  - `SPSCP2-MB34-AQCLAMP_FORCE40` MD5 `4c2852bf9d4c26d9f98f9b1ff7520883`,
    recovery `7bc962e08d7aeb077213b95ff7e051d9`
  - `SPSCP2-MB34-QTBL_X4` MD5 `00aaff40f44f892eaeeb44d80769db7e`,
    recovery `cdc9cf8a9891b0afc5a0ce9acc6da785`
  - `SPSCP2-MB34-QTBL_ALLMAX` MD5 `acc06ceefd517e34d2200f3f2d217efc`,
    recovery `05a51d16cd5c981f1c50720aef3e83b7`
- Recommended camera order: AQCLAMP_FORCE40 or MAX30 first (targets recovered
  active A s06 code), then QTBL_X4 / ALLMAX if needed; also read live
  `0x01040000..0x01041FFF` via probe; never redirect download targets.
- Artifacts (temp only): `%TEMP%/opencode/w7_quant_final/` (report
  `REPORT-w7-quant-decrypt.md`, `b_s10..b_s15_prefix.asm`, `a_s05_plain.bin`,
  `a_s06_tail_va01085594.asm`, patch JSONs 910-914, runtime dump).

## Wave-2 deeper analysis of recovered A s06 / B s15 (W8 agent)

- `[code]` Corrected A s06 entries: `0x01085586`/`0x01085618` = 11-way threshold
  selectors returning table bytes; `0x010856A8` (not `0x010856A6`, which is a
  delay slot) = struct-based rate/parameter updater calling both selectors and
  low helper `0x000E5A42`; `0x01085822` = `clamp(R4+R5,1,51)`;
  `0x0108583C` fills a 6x16 and 2x64 byte table from scalar R4 (likely
  scaling-list/quant-matrix builder `[inference]`). No 0x010D/0x010E/0x0104
  literals in recovered tail; references low-memory `0x000E5A42/5D92/5D9C/5E1C`.
- `[emulator]` Existing id911 FORCE40 had a gap: only forces 40 when
  `R4+R5 <= 51`; sums >51 still return 51. New V2 patches overwrite the clamp
  entry to force 40/51/20 for all inputs.
- `[code]` B s15 prefix = command/register/interrupt glue writing encoder bank
  `0x010E40A0/A4/A8/B4`, `0x010E4020/30`, `0x010E49xx`; command parser at
  `0x010D0000`; dispatcher `0x010810D2`, command push `0x010812A8` copies
  caller words to `0x010D4A40`/`0x010D4AC0` and rings `0x010D4010` with
  `0x100`/`0x8000`. No 0x01040000 refs, no QP clamp/quantizer arithmetic;
  payload quantizer (variant B) must be in unrecovered B s15 tail/B s16 or
  second-core low helpers `[unknown]`.
- `[computed]` Offline decryption could not extend beyond K[0:0x16890] + 1 KB
  B s17 zero region: A/B same-VA sharing hypotheses false, remaining D regions
  dense code XOR code (entropy ~7.76). Need runtime read/dump for remaining
  ~48 KB.
- `[code]` Runtime `0x01040000` dump: `0x4A3..0x4B6` is the 20-byte driver-A
  QP->scale table `[1,1,2,2,3,3,4,5,6,8,10,13,16,20,25,32,40,51,64,81]`
  (same as C745C+0x1C; camera-negative driver-A path). Candidate rate/threshold
  ladders at `0x4E0..0x5DC` not referenced by recovered A s06 tail.
- New repo patches/builds (SPSCP2-MB34 base, verify + preflight OK):
  - **915 AQCLAMP_FORCE40_V2** MD5 `c26299e091bec1657d367c653622d89c`
    (recovery `4ce6ec9144ad0daf4bac7d5212fa08a1`)
  - **916 AQCLAMP_FORCE51_V2** MD5 `c99da99af4d97e2d1bd3c73d75e63c10`
    (recovery `365ee69f69c0ac337d59d1125bfb64be`)
  - **917 AQSCALE_CAP64** MD5 `123436dae575b96c1fe0c12a80a828a6`
    (recovery `bbdd2e192642af9bb399c12e4d824264`)
  - **918 AQCLAMP_FORCE20_V2** MD5 `5dbf1a3f21d02f4c383a706b1894e273`
    (recovery `50d0cca4e8fcc1d246e262f729ef7843`)
  - **919 AQSEL2_ZERO** MD5 `59096d78dacd4f6019bac4a36ac1d9dc`
    (recovery `a68e520bc788c99fb50311e05fc98ad6`)
- Note: agent temp MB34 images used a smaller base-ID subset; repo builds above
  use the standard SPSCP2-MB34 base used by all camera-tested builds.
- Recommended camera order: **COREVIS (QPR6 id904)** first to see if
  `0x01080000` is readable live; then **AQCLAMP_FORCE51_V2 (916)** (sharp size
  drop expected if clamp is active payload QP), **FORCE40_V2 (915)**,
  **AQSCALE_CAP64 (917)**, **AQSEL2_ZERO (919)**, **FORCE20_V2 (918)** only
  after positive direction confirmation.

## Wave-2 remaining-crypto finding (crypto agent, 2026-12-29)

- `[inference high]` Found a single-stream FR-code region in the D gap at
  cumulative `0x1BAD4..0x1BB51` (126 B), mapping to A s06 VA
  `0x01085244..0x010852C1` (because it references second-core resident
  `0x000F5D74`, used by A code) with B s16 as sparse 16-bit BE word table.
- Reconstructed A s06 prologue at `0x01085244`: `8E07 8FF0 1781 0F25`
  (`STM0 R5,R6,R7; STM1 R8-R11; ST RP,@-R15; ENTER #0x94`); corresponding
  B s16 plaintext at `0x0108A09C`: BE16 `[0x0044,0x0044,0x002D,0x0000]`,
  giving `K[0x1BAD4:0x1BADC] = aa 88 86 c8 e8 13 57 d6` `[inference]`
  (independently `C_A xor A == C_B xor B`). Body beyond prologue is
  contaminated by sparse B-table XOR; not certified plaintext.
- B s15 prefix has no direct calls/immediates into B s15 tail or B s16; all
  221 calls go to low resident helpers or prefix-internal targets; no exact
  8-byte codec plaintext substrings anywhere in 21,908-byte D gap (same-VA
  A/B equality only 2-4%).
- Still without certified plaintext: **46,240 B** total (A s06 remaining
  23,100; A s07 208; A s08 1,024; B s15 tail 12,712; B s16 9,196; excluding
  inferred-zero B s17).
- Exact next runtime dump: while active A code runs, dump second-core memory
  - primary `0x01080000..0x01085593` (21,908 B A s06 prefix) — recovers full
    D-gap keystream and immediately decrypts B s15 tail + B s16;
  - `0x01085994..0x01085E3B` (1,192 B A s06 suffix)
  - `0x0108B000..0x0108B0CF` (208 B A s07)
  - `0x0108BC00..0x0108BFFF` (1,024 B A s08)
  - optional low tables `0x000F5D74`, `0x000E5D92..0x000E5E3B`.
  Start with `0x01085244..0x010852C1` (126 B) to validate the inferred
  prologue. Wave-3 dump-probe agent is building a live chunk-copy probe for
  these ranges.

## Wave-3 COREQ1 live second-core dump probe (id905)

- Built **`SPSCP2-MB34-COREQ1`** MD5 `88c7599f1f06db4b894fe97fb975c616`
  (recovery `86a3197018e69609b40631524f510943`); verify + preflight OK,
  matches agent temp image byte-for-byte. Cave 2200 B at block1 `0x6A800`
  (s09 zero gap, 332 B headroom), 4 hooks at s11 sites A/B/C/D, replays
  8 original bytes each and returns to true next instructions
  (`0x014891E2/0x0148AF62/0x0148BC10/0x0148BB9A`). Emulator 1039 checks, 0
  fails.
- Request protocol at `work+0x300` (FR `0xC089BB00`) via USB FD31 magic `CQRQ`
  (seq, src, len, dst_off, mode, hooks mask); status at `work+0x320` with
  result/hook/OR/AND/control canaries `st_ctrl_cave=0x17001701`,
  `st_ctrl_frame=0x9BCF13FC`. Output in `work+0x1BA4..0x1FFF` (1116 B max).
- Auto sequence 26 entries: A s06 prefix `0x01080000..0x01085593` (21,908 B,
  20 chunks), A s06 suffix `0x01085994..0x01085E3B` (1,192 B), A s07
  `0x0108B000..0x0108B0CF` (208 B), A s08 `0x0108BC00..0x0108BFFF` (1,024 B),
  optional low 0x000F5D74 (256 B) and 0x000E5D92..0x000E5E3B (170 B).
  One chunk per short recording in auto mode (24-26 recordings), or
  `live-dump` via USB while recording in one clip if FD31 works during
  recording.
- Scripts in temp `%TEMP%/opencode/wave3_coreq1/`: `coreq1_camera.py`,
  `coreq1_decode_work.py`, `coreq1_decrypt.py` (selftest 8/8 passes), report
  `REPORT-wave3-coreq1.md`. Decoder/decryptor validate A prologue
  `8e078ff017810f25`, K candidate `aa8886c8e81357d6`, B s16 `00440044002d0000`
  and produce full A s06 + B s15/B s16.
- All-zero / all-FF chunks with valid control canaries mean the second-core
  window is gated/unreadable at that hook/timing; fallbacks: try hooks B (2),
  D (8), A (1), C (4) or later timing; if all blank, probe s03/s09 or load
  timing (not stop-time, already known blank).
- Note: QPR5X/QPR6 jump to low-helper alias addresses (`0xE91E2` etc.);
  COREQ1 uses true next VAs (`0x014891E2` etc.). Alias +0x013A0000 makes them
  equivalent in principle, but COREQ1 proof is cleaner.

## Wave-3 quantizer semantics + corrected A s06 tail (2026-12-29)

- `[computed]` B s17 is not all zero; sparse 32-bit values corrupted a few
  bytes of the D-derived A s06 tail. Corrected `a_s06_tail_corrected.bin/.asm`
  fixes `0x1085944..0x1085953` and restores `0x1085990 RET`; inferred partial
  B s17 nonzeros at offsets 0x3B0..0x3BF and 0x3FC..0x3FD. Patch sites of
  910-919 are outside corrupted bytes (still valid); W8's `0x000E5D92`
  reference was a corruption artifact (true pointer `0x000E5D9C`).
- `[code]` A s06 tail roles:
  - `0x1085586`/`0x1085618`: 11-way threshold -> table-byte selectors;
  - `0x10856A8`: rate/quality delta updater using selectors, fixed-point
    helper `0x000E5A42`, accumulated counters, signed byte return;
  - `0x1085822`: exact `clamp(R4+R5,1,51)`;
  - `0x108583C`: H.264 scaling-list generator producing 6x16 + 2x64 bytes from
    base tables `0xE5D9C` (2x64) and `0xE5E1C` (2x16) + scalar q.
- `[camera]/[code]` Camera SPS has `seq_scaling_matrix_present_flag=1`, all
  list-present flags 0; PPS scaling flag 0 -> decoder infers H.264 default
  non-flat scaling lists matching q=0 output. `AQSCALE_CAP64` changes 0/224
  entries at q=0/1 but 104-194/224 at q>=5; new **AQSCALE_CAP16** changes
  190/224 entries even at q=0 -> stronger table-builder probe.
- `[emulator]` Clamp variants 915/916/918/930 verified exact constants; selector
  B 919 returns 0; selector A return-tail 932 returns 0 (missing entry prefix
  caveat); updater 931/934/935 return 0/+8/-8; 917 CAP64 correctly caps both
  loops.
- `[code]` B s15 prefix = command/register glue only, no QP/quant arithmetic;
  `0x010E40A0/A4/A8/B4` packer format/flags; 0x010E49xx status/handshake; main
  A s03 aliases same bank with no confident quantizer field. Remaining
  quantizer code in unrecovered B s15 tail/s16 or A s06 prefix.
- New repo patches/builds (standard SPSCP2-MB34 base, verify + preflight OK):
  - **930 AQCLAMP_FORCE1_V2** MD5 `4b874b5e3ed38b6f8134f0372290d15f`
    (recovery `293229429546c94d8dc362c11987eaae`)
  - **931 AQDELTA_ZERO** MD5 `edd3a6aa7a824e88e1b64ee2f9cbefde`
    (recovery `7ad4850dad825acbe2432e34f98bdb10`)
  - **932 AQSEL1_ZERO** MD5 `c204f6ae9d3a7220554f37fb616b6554`
    (recovery `224b72df4a4858f29e3579ae5be45002`)
  - **933 AQSCALE_CAP16** MD5 `8cf3c51a9f9a764e1dbb628cf647332a`
    (recovery `ff8ccb9b9b4d76f35b2c9301070ef3a1`)
  - **934 AQDELTA_POS8** MD5 `aedf98bbe089a74dce7c45d6b6cc66eb`
    (recovery `e2608fb9c7f8b715963bd2976f75550d`)
  - **935 AQDELTA_NEG8** MD5 `39c7c16755f231557bf60bd2216e92dd`
    (recovery `004162f8cd006f1c91944949ad47ee0d`)
- Recommended camera priority (single variable, same-base baseline): **933
  AQSCALE_CAP16**, 916 AQCLAMP_FORCE51_V2, 930 AQCLAMP_FORCE1_V2, 917
  AQSCALE_CAP64, 931 AQDELTA_ZERO, then 915/918/919/932/934/935 and 913
  QTBL_ALLMAX. Sharp full-frame avg change (>25%) or tiny-fraction shift =
  quantizer/rate path active; no change across clamp/builder/updater probes
  proves these helpers are not active payload quantizer in this mode.
- Artifacts temp `%TEMP%/opencode/w3_quant/` (`REPORT-wave3-quant.md`,
  corrected asm/bin, EMULATOR_PROOF.txt, patches 930-935, canonical builds).

## Wave-4 direct scaling-list/updater builds (ids 960-972, 2026-12-29)

- `[code]/[emulator]` Four 2-byte loads feeding builder `0x0108583C` stores
  (VA 0x1085874/0x10858D6/0x1085918/0x1085970) can force all 224 bytes
  (6x16 + 2x64) to a constant independent of q/base tables:
  - 960 AQSCALE_ALL16, 961 AQSCALE_ALL255, 962 AQSCALE_ALL1;
  - 971 AQSCALE_SLOPEBASE (0x1085884 C10D->C00D, 0x1085926 C40D->C00D);
  - 972 AQSCALE_T1_TO_T2 (T1 LDI:32 literals 0x1085852/587C/58A2 redirected
    0xE5E1C -> 0xE5D9C).
  Emulator proves 960/961/962 exact constant on 12,096/12,096 bytes across 6
  base-list sets x 9 q values; 971/972 differences verified.
- Orthogonal updater/selector patches emulator-verified: 963 AQDELTA_POS50,
  964 AQDELTA_NEG50, 965 AQSEL1_POS10, 966 AQSEL1_NEG10 (missing-prefix
  caveat), 967 AQSEL2_POS10, 968 AQSEL2_MAX255, 969 AQBR_B129_ON,
  970 AQBR_B12A_ON.
- Driver-B/budget canonical builds already exist for 160,172,173,174,175,176,
  177,179 (MD5s in patch DB/verify-image); existing temp captures for
  160/172/173/174/175/177 show full-frame avg ~440-530 KB vs ~500-550 KB
  baseline (no >25% hit, likely negative/weak); b48 unfinalized; no 176 capture.
- New standard-base builds (verify+preflight OK; agent MD5s match repo builds):
  960 `6bc7b42c619bcf42c8be11962b2f95d9`, 961
  `b61f90870ec4ceca016b0e8f500cd1a9`, 962
  `a24379b9c6f250a7488698af66bea55e`, 963
  `533e74830305ab20fac44930bc043517`, 964
  `a8e42a5a6f803cceb7233c367456d2da`, 965
  `20d5285cc12697419203c24047f953c3`, 966
  `168397919fcce4d973c74ee95424e133`, 967
  `8b269d0fd3b29b5cf91e082c73c2f172`, 968
  `b7dacf84224d6beee849e0c933dd65d2`, 969
  `dc9a08607f2ec3216aa7a3a608cee890`, 970
  `b4e27b72b5511b1bc855d927df91e4e7`, 971
  `17cea680459c9059841f92d6f7e6cc0f`, 972
  `73f777967f80bf6f79950b9cd9de0e10`.
- Minimal ordered camera sequence (same-base baseline first, ~5-8 s clips;
  positive = repeatable >25% full-frame avg shift or >10-15 pt tiny shift):
  1) **961 AQSCALE_ALL255** (coarsest safe), 2) **962 AQSCALE_ALL1**
  (finest, abort if >~70 Mbps/stall) — both null -> builder path inactive, skip
  960/971/972/917/933; 3) 960 ALL16 if ambiguous; 4) 916 FORCE51_V2; 5) 930
  FORCE1_V2 — both null -> clamp inactive; 6) 963 POS50 then 964 NEG50; if
  positive confirm with 931/934/935/967; 7) only if all null: 173 RC6970_0 ->
  160 BMIN40 -> 172 S3B0 -> 176 D80_ALL0 -> 179 BUDGET48 -> low 175/174;
  177 QTBLX2 low (existing capture weak/negative). If all six functional
  blocks null, helpers are not active payload quantizer; pivot to live A s06
  prefix/encoder-core dump (COREQ1 id905).

## Wave-5 COREQ2 live 0x01040000 workspace probe (id906)

- `[computed]` Re-mapped old 8 KiB `0x01040000` runtime dump: 0x0000-0x014B A
  s05 plaintext; 0x014C-0x0A97 config/context struct family (two copies; MB
  0x78/0x44 at 0x2D4/0x2D8); 0x04A3-0x04B6 driver-A QP->scale table;
  0x04E0-0x04FB rate-like BE32 9,18,61,125,443,443,443; 0x059C ladder
  `600,500,400,300,200,100,0`; 0x05C8/CC/D4/D8 `425/1200/700/1000`;
  true high-entropy start 0x0A98 (not 0x09E3); 0x1700-0x17C3 196 B FF gap.
  B s14 (0x528 B) sparse table fade; no match to A tables.
- `[code]/[emulator]` **COREQ2 id906** built: cave 2084 B at
  `0x82A8161C..0x82A81E3F` (MD5 `56d79ab348d925f7022478a34a036a18`), same
  A/B/C/D hooks; 8x1024 B auto chunks (`0x01040000+i*0x400 -> work+0x1BA4`) or
  live/manual requests; whitelist `[0x01040000,0x01042000)`. Per-frame ring in
  work+0x1BC0..0x1FFF with 5 layouts (cand 0x4A0/0x4E0, head 0x01040000..FF,
  rate 0x590/0x5C0, state 0x14C/0x16C, tail 0xA98/0xAB8). Emulator 1101
  checks, 0 fails.
- Built/verified repo builds (standard base; verify+preflight OK):
  - `SPSCP2-MB34-COREQ2` MD5 `64352be0592e15218ea7b4504ede9670`
    (recovery `c4eac6737007a497c78f9f8aec760082`)
  - `SPSCP2-MB34-COREQ2-Q961` (AQSCALE_ALL255) MD5
    `9218e734b2067a518d159fc6e793e983` (recovery `e7575b19...`)
  - `SPSCP2-MB34-COREQ2-Q962` (AQSCALE_ALL1) MD5
    `bfe00027edd1c225e758ff945662490c` (recovery `2908703d...`)
  - `SPSCP2-MB34-COREQ2-Q916` (FORCE51_V2) MD5
    `5c1fbe590c8de70386a541a31ad1cd7f` (recovery `3aa1ffa4...`)
  - `SPSCP2-MB34-COREQ2-Q930` (FORCE1_V2) MD5
    `3b944e3844dc3100dcbe9677da3519ff` (recovery `5374d5e7...`)
- Conflict: 906 must not combine with 900/904/905 (same cave/hooks/work alias)
  or 920 (telemetry overlap work+0x1BA0..0x1C7F). Quantizer alternatives share
  sites; flash one per image.
- Camera workflow: `coreq2_camera.py` (`arm-ring`, `read-ring`, `dump-auto`,
  `live-dump`, `status`); `coreq2_analyze.py` (`ring`, `dump-dir`,
  `compare-dumps`, `compare-rings`). Baseline probe-only -> ring layouts + 8 KB
  dump -> Q961 -> Q962 -> fallback Q916/Q930/Q963/Q964. Expected 961 vs 962
  signature: builder 0x0108583C output bytes (96+128) all FF/01 if buffers live
  in this page; bitstream opposite direction (255 smaller full frames, 1
  larger); else indirect RC/QP field changes or null result.
- Artifacts temp `wave5_quant_live/` (`REPORT-wave5-quant-live.md`,
  workspace_map.json, cave/emu/patches/builds/scripts).

## Wave-5 COREQP phase/timing fallback probe (id907, renamed from temp COREQ2)

- `[code]` Audit: `0x0108xxxx` is second-core private program RAM (download
  targets s06 0x01080000 / s07 0x0108B000 / s08 0x0108BC00). No readable
  codec-CPU code references `0x0108xxxx`; only path is main-FR download bridge
  `0x67020010 -> 0x67030000`, which is **write-only** (download loop 0x88D68
  only stores; HWPROBE3 staging reads zero). Codec CPU shared-memory view uses
  `+0x00400000` alias (0x010Dxxxx -> 0x014Dxxxx, 0x010Exxxx -> 0x014Exxxx,
  0x010Fxxxx -> 0x014Fxxxx); 0x0148xxxx is codec own s02 code RAM, so no read
  alias for 0x0108xxxx exists.
- Real codec-side status read is only `0x010D3418 + (R5<<4)` in s11; caller
  0x0148C708 sets R5=4 -> live address **0x010D3458** (QPR6 sampled only
  indices 0-3). `0x010D4A10` in s11 is low-16 base used to write 0x014D4A10.
  0x0101/0102/0103/0104/0107xxxx are command IDs written to mailbox
  0x014D4A00/04, not read commands.
- COREQ1's s11 hooks sample only active recording frames; if program RAM is
  state-gated (reset/halt), COREQ1 could miss it. New **COREQP (id907)** closes
  that gap: 652 B cave at 0x82A8161C..0x82A818A7, five hooks P0 s09 init
  `0x82A854C8`, P1 s09 second-core reset/control fn `0x82A8523A`, P2 s03
  codec-side entry `0x01493FD6`, P3 s09 driver state 6->7 `0x82A8746C`, P4 s09
  stop `0x82A8520E`; each writes 0xB0 slot at work+0x1C80 (FR 0xC089D480, above
  recording-start clear) with magic CQ2S, phase, hits, count=40, then 40 BE
  dwords from real-code-touched candidate locations (8 x 0x0108xxxx program
  words, 0x0104xxxx table, 0x010Dxxxx job/status/control, 0x010Exxxx views).
  Emulator 183 checks, 0 fails.
- Build `SPSCP2-MB34-COREQP` MD5 `7071843457a2d2f994d85cc380b3a0a9` (same bytes
  as temp agent COREQ2 image), recovery `b1b715b2cc71d39e5eb4425c8f39f7ee`;
  verify/preflight OK. (Repo COREQ2 id906 is the separate 0x01040000 workspace
  probe; do not confuse names.)
- Camera procedure: flash COREQP, record 1 short 1080p24 clip, stop, connect USB,
  run temp `coreq2_read.py read --out work_coreq2.bin` (or FE34 read FR
  0xC089B800 len 0x2000 + parse). P1-program mixed / 0x01085244=0x8E078FF0 and
  0x01085594=0xFE0AC24D means program RAM readable at that phase; all-zero/FF
  with valid control 0x01040000=0x33/0x39/0x1429 means unreadable.
- Analyzer temp `coreq_analyze.py` consumes COREQ1/COREQP dumps, decrypts
  A s06/B s15 tail/B s16, DFR-disassembles, annotates known A s06 functions,
  scans table/register refs/clamp/MUL/DIV, and diagnoses phase readability.
  Synthetic self-tests passed both branches.
- If all phase reads zero/FF: A s06 prefix 21,908 B remains missing keystream;
  fallback offline sparse-structure/crib extension or hardware/bus trace; exact
  next steps in temp REPORT-wave5-coreq2.md.

## Wave-6 low-memory/table semantics check (2026-12-29)

- `[code]/[computed]` A s06 low addresses are NOT resident.bin tables:
  - resident.bin (`0xE0000..0xFFFFF`) is main-CPU loader/RTOS code; bytes at
    0xE5A42/0xE5D92/0xE5D9C/0xE5E1C/0xF5D74 are mid-instruction code or FF.
  - Codec-CPU low alias (`docs/CODEC-SIDE-PROBE.md:416`: 0x000Exxxx ->
    s02 0x0148xxxx; 0x000Fxxxx -> s03 0x0149xxxx) maps 0xE5A42 -> s02
    0x1485A42 (mid-code), 0xE5D92/5D9C/5E1C -> inside driver-A setup
    0x1485D50 code, 0xF5D74 -> s03 data inside 0x149519C..., none are H.264
    scaling tables. Block0/b830104a have no mapping/tables.
  - `[inference]/[unknown]` the base tables must be in second-core private
    undumped low memory, or the recovered A s06 tail is not on the active
    payload path. "H.264 default scaling lists" was shape+q=0 inference, not
    verified memory.
- `[emulator]` Scaling-list generator 0x0108583C with synthetic H.264-default
  bases: q=0 reproduces H.264 default 4x4/8x8 Intra/Inter lists; q=1 distorts;
  q=5..51 grows/saturates 255. With actual dumped candidate contents (s02
  alias/resident misread), q=0 output is garbage -> those dumps incompatible.
- Camera SPS has seq_scaling_matrix_present_flag=1 but all 8 list-present
  flags 0; PPS scaling flag 0 -> decoder infers defaults. Forced-output
  patches (961 ALL255 / 962 ALL1 / 960 ALL16 / 933 CAP16) must change
  SPS/PPS or cause decoder mismatch/artifacts or sharply change full-frame
  average; all null with unchanged SPS/PPS/artifacts => builder inactive for
  recording.
- `[code]/[emulator]` Updater/selectors thresholds are caller-supplied in
  missing A s06 prefix; updater is a pure signed-byte delta helper using low
  helper 0xE5A42 (mid-code under codec alias) with no MMIO/bitstream write;
  can only matter via unknown caller.
- Provisional split patch specs temp `wave6_quant_low/patch_973..977`:
  973 4x4_ALL255, 974 8x8_ALL255, 975 4x4_ALL1, 976 8x8_ALL1, 977 T2->T1;
  emulator verified split changes 96/96 (4x4) and 128/128 (8x8) bytes.
- Recommended camera order unchanged: 961 ALL255 -> 962 ALL1 -> 916
  FORCE51_V2 -> 930 FORCE1_V2 -> 963 POS50 -> 964 NEG50; split variants only
  if builder positive.
- COREQ1 optional low chunks 24/25 would only return known s02/s03 alias
  bytes, not second-core private ROM; predicted outputs saved temp.
- Artifacts temp `wave6_quant_low/` (`REPORT-wave6-lowmem-quant.md`,
  sim_tables_out.txt, provisional_patch_specs.txt, patch_973..977).

## Wave-6 offline cryptanalysis recoveries (2026-12-29)

- `[inference high]` Recovered A s06 tail-end crib 24 B at VA
  `0x0108557C..0x01085593`: `9F90 0781 8D0F A309 9720 C14D 0050 AA04 FE1F
  C20D 0050 AA04` (standard epilogue + selector-A entry; branch to 0x010855CC
  validates).
- `[inference high]` B s16 last 24 B at offsets 0x23D4..0x23EB are six BE32
  low-memory pointers: `0x000E867A, 0x000E8688, 0x000E8690, 0x000E8698,
  0x000E86A0, 0x000E86AE`.
- New 24 keystream bytes `K[0x1BE0C..0x1BE24] =
  3688ba07c6fd5e21189fbf86a1f061c4ceafbe88ec8ef9c4`; contiguous
  `K[0x1BE0C..0x1C224]` = 1,048 B (`K_1BE0C_1C224.bin`).
- `[inference]` Anchor A s06 `0x01085244..0x010852C9` refined (134 B): copy
  loop from low table 0x000E5D74 into FP-0x48, 4-iteration array loop over
  R9+{0,0x38,0x74,0xC8}, post-loop square/MUL, call 0x000E59E6; emulator proof
  corrected prefix reaches 0x010852C2 in 170 steps (prior prologue-only loops
  forever). Even bytes strong; odd bytes provisional.
- `[inference]` Reverse-mask structural breakthrough on B s16 tail: records are
  4-byte low-memory pointers `00 0E 86 XX`, so overlaid A code has fixed bytes
  at VA mod 4 = 0,1,2 and only one hidden odd byte per 4-byte block; decodes a
  coherent A loop at 0x0108555C..0x0108557B calling helper 0x000E59XX (low
  byte/delay register unresolved, medium confidence).
- B s17 refinement: nonzero words are four sparse BE32 pointers at offsets
  0x3B0 (`0x000E1ACC`), 0x3B8 (`0x000E1A52`), 0x3BC (`0x000E09CE`), 0x3FC
  (`0x000E0000`).
- Cipher/limits: 92,304 B K entropy 7.99794, chi2 264.4, all 32-bit words
  distinct, no block repeats, no structure; no FW-observable generator/decrypt
  path; downloader verbatim, bridge write-only. Offline extension still
  unsupported beyond structural cribs.
- Next offline step: finish pointer-table reverse-mask constraint solve over
  VA 0x0108553C..0x01085593 (one pointer-low byte per 4-byte block, monotone
  sequence, FR register/dataflow constraints). Definitive step remains runtime
  dump of A s06 `0x01080000..0x01085593` (COREQ1/COREQP).
- Artifacts temp `wave6_crypto/` (`REPORT-wave6-crypto.md`, anchor/tail/loop
  bins/asm, K files, emulator logs).

## Wave-7 reverse-mask solve: more A s06 code recovered (2026-12-29)

- `[inference high/medium]` Generalized reverse-mask solve: B s16 is a sorted
  32-bit pointer table `00 0E HH LL` across several 0xE8xx pages (31-entry run
  0xE817E..0xE86AE strictly increasing/even). Recovered A s06
  `0x01085518..0x01085593` (124 B, 56 ins, 0 DW/UNK, MD5
  `fc691f25dc261352911902e6b46f4211`): struct-field stores from FP args
  (+0x104/+0x108/+0x110/+0xD0/+0xA8/+0xB8/+0x118), conditionals, in-place
  byte-array transform loop at R9+0x74, then epilogue/selector tail. New K
  extension cum `0x1BDA8..0x1BE24` (124 B; 100 new bytes).
- Ambiguities documented: helper entry 0x000E59A0..E59BC even (chosen E59A0),
  CALL:D delay slot C035 LDI #3,R5 vs C037/C031/C033/C04D, loop bound #8 vs
  #9/#10; near-tie blocks 0x5538/5544/5540/5578; tentative predecessor
  0x01085514 medium-low confidence. No direct quantizer/Qstep logic in the
  recovered 124 B (encoder-core struct/table setup + per-entry transform call).
- Other gap scans (B s15 tail/early B s16 under zero/16-bit/pointer sparse
  models) negative; remaining unknown A s06 prefix 21,784 B (+1,192 suffix and
  B s15/B s16 remainders). Highest-value next: dump B s16
  `0x0108A390..0x0108A3EB` (88 B) or low table `0x000E59A0..0x000E59C0` to pin
  ambiguities; definitive is runtime dump A s06 `0x01080000..0x01085517`.
- Artifacts temp `wave7_crypto/` (`REPORT-wave7-crypto.md`, recovered
  bin/asm, B s16 pointer table, K_ext, solvers, confidence report).

## Wave-8 constraint-solve results (2026-12-29)

- `[inference]` B s16 structure expanded: three adjacent sparse tables:
  - off 0x209C..0x2121 (134 B, 67 BE16 `00 XX`) — candidate bytes recovered
    from A anchor (MD5 bf52c63bfb84245ba92d9a85107be2d4);
  - off 0x2124..0x21CF (172 B, 43 x 4 B) byte0=00 every block (z+8.0),
    bytes1-3 opaque;
  - off 0x21D0..0x23EB (540 B, **135** BE32 `00 0E HH LL`, not just 31
    entries); B0=0 z+12.4, B1=0x0E z+9.1 over first 104 entries. Wave7's
    31-entry table 0x2370..0x23EB is only the tail.
- `[inference]` New A s06 partial plaintext 251 B:
  - VA 0x01085378..0x01085517 (416 B): 208 bytes at offsets 0,1 mod4 from
    fixed B 00 0E;
  - VA 0x010852CC..0x01085377 (172 B): 43 bytes at offset 0 mod4 from B0=0.
- `[computed]` K partial extension: 251 new known K positions in cumulative
  0x1BB5C..0x1BDA8 (MD5 40a42ee72eb125bc70d7d2aa04515138), verified against
  C_A xor A and C_B xor B.
- `[inference]` Full 416 B pointer-prefix solve blocked: exact unary DP,
  forward-backward posterior, semantic+trigram-LM beam, gap-prior tests gave no
  unique/coherent solution; dense pointer ramps rejected. Low-confidence
  candidates saved but not claimed. Negative reverse scan: no A-sparse
  exposure in B s15 tail/early B s16 (best per-byte LLR <= +0.4). Validator
  recovered wave7 0x01085518..0x0108557B 25/25 when restricted to known P.
- Exact next runtime dumps:
  1. A s06 prefix 0x01080000..0x01085593 (21,908 B); minimum
     0x01085378..0x01085517 + 0x010852CC..0x01085377.
  2. B s16 data tail 0x0108A09C..0x0108A3EB (848 B; minimum pointer table
     0x0108A1D0..0x0108A3EB, 540 B).
  3. A-only remainder 0x01085594..0x01085E3B (1,192 B), A s07
     0x0108B000..0x0108B0CF, A s08 0x0108BC00..0x0108BFFF.
- Artifacts temp `wave8_crypto/` (REPORT-wave8-crypto.md, structure map,
  partial known/mask/K files, solver scripts).

## Artifacts (temp only)

`%TEMP%/opencode/w2_quant/E104EEmu.java`, `E104EMap.java`, `map_out.txt`,
`qpr2_map_clean.txt`.

## Wave-15 DEC2: conflict-free A s06 runtime dump probe A6DUMP (id982, temp)

- `[code]` Variant A missing gap confirmed: 24,208 B section range (21,784 B
  s06 prefix + 1,192 B suffix + 208 B s07 + 1,024 B s08); exact unknown 23,957 B
  after 251 Wave-8 exact positions and inferred 134 B anchor. Offline recovery
  blocked; runtime dump required.
- `[code]` Existing COREQ1 id905 / COREQX id980 cover the missing range but
  write work+0x1BA4..0x1FFF, overlapping WPROBE2 id929 (0x1C90..0x1FFF) and
  QPR5X id900 (0x1BA0..0x1FFF). No COREQ dump exists in evidence/usb.
- `[code]/[emulator]` New conflict-free temp probe A6DUMP id982: codec hook
  0x014891DA -> 0x82A8161C (388 B, work scratch +0x300..0x3FF, 192 B chunks);
  FR hook 0x65382 -> 0x55CD38 (202 B, relay to FR 0x9D1A0000); avoids
  work+0x1BA0..0x1FFF. Emulator 42 checks, 0 fails, 134-chunk transfer.
- `[code]/[emulator]` Built temp image (known-good base 099f992e... ids
  8..147 + 170,186,188,901,902,903,928,929 + 982):
  `D3200_0104_mod-SPSCP2-MB34-A6DUMP.bin` MD5
  `8c25e3d12f2b847879923e9e8cfcfb53`, recovery
  `79b39126fe48c2e3befcb679daad269a`; verify/preflight-equivalent OK.
- Kit in temp wave15_dec2: a6dump_usb.py prime/dump, a6dump_extract.py,
  coreqx_decrypt.py; success anchors A s06 prologue 0x5244=8e078ff017810f25,
  tail start 0x5594=fe0ac24d0050aa04, 124 B and 251 mask positions match.

## Wave-14 QP: COREQX/COREQPX promotion + quantizer sweep kit

- `[code]/[emulator]` Temp repo-ready ids 980 COREQX / 981 COREQPX validated on
  standard NOSKIPALL-NOQPR base (which rebuilds camera-tested
  179a72d8...): COREQX image 4d3867e26973dcf36058413f9e4c49a5 recovery
  5ace776b5f30f176667666e1fc661e54; COREQPX image
  172aa06ccb8bfa420e1b5be44551b70d recovery 9ea12e81f16a614e4e0cb5548ec9c427.
  All verify/preflight-equivalent checks pass, 0 unexpected diffs.
- `[code]` Session C staging tree temp wave14_qp/card_root: six images
  C1 AQSCALE_ALL255, C2 AQDELTA_ALL1, C3 FORCE51_V2, C4 FORCE1_V2,
  C5 AQDELTA_POS50, C6 AQDELTA_NEG50 with manifest/scripts/analyze_sweep.py
  (mock-tested, never touches R830/L830).
- `[code]` Core-dump kit wave14_qp/core_kit self-contained (COREQX/COREQPX
  images, path-adjusted readers, decrypt/parser, mock selftest 49 checks pass).
  Offline crypto check: 375 B of 21,908 B K gap conservatively proven, 21,533 B
  unknown; A6DUMP id982 (Wave15-DEC2) is the conflict-free runtime dump probe.

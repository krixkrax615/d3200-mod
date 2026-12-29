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

## Artifacts (temp only)

`%TEMP%/opencode/w2_quant/E104EEmu.java`, `E104EMap.java`, `map_out.txt`,
`qpr2_map_clean.txt`.

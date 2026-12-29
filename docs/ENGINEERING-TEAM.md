# D3200 Mod — Engineering Team Organization

Status: working agreement (uncommitted draft, 2026-12-29)

## Mission

Make patched Nikon D3200 firmware 1.04 reliably record and play usable high-quality
1984x1080 H.264 clips, and document every finding with reproducible evidence.

## Rules (all agents)

- Tag evidence: `[code]`, `[emulator]`, `[camera]`, `[doc claim]`, `[inference]`, `[guess]`, `[unknown]`.
- Never promote inference/emulator results to camera-proven facts.
- No agent touches the SD card, `\\.\PhysicalDrive*`, camera, or USB unless the lead explicitly assigns a hardware run.
- Read-only repository unless the lead approves edits; temp scripts/notes go under
  `C:\Users\<user>\AppData\Local\Temp\opencode\`.
- Every firmware build goes through the lead using `tools/patch-firmware.js`,
  `tools/verify-image.py`, and `tools/preflash.py`; one variable per build.
- Never touch protected boot/hook regions: `(0x40000,0x40E00)`, `(0xD4A38,0xD5C00)`,
  `(0xD5C2C,0xDFFFC)`; resident `0xE0000+` is safety-critical.
- Never use `L830????.BIN` or leave `R830????.BIN` / `L830????.BIN` on a card.
- Keep the old 32 GB FAT32 recovery card safe and ready.
- Public repo `main` is clean history; never push local/private history branches.

## Roles

| Role | Owner | Responsibilities | Primary artifacts |
|---|---|---|---|
| Lead / integrator | main assistant | prioritize, resolve conflicts, build/verify/preflight, camera test coordination, final evidence calls | `tools/`, `firmware/experimental/`, conversation decisions |
| Firmware archivist | rotating agent | canonical address→function map, call graph, memory/section layout, doc index, unknown-region registry | `docs/`, `local/disasm/`, map tables |
| Loader & FS engineer | rotating agent | resident loader `0x8008xxxx`, main mount/FAT scanner, root search, recovery/update path | `docs/loader-full-trace-study/`, `docs/recovery-deep-study/`, `local/disasm/ramcode.asm` |
| Codec control engineer | rotating agent | s02/s11 frame path, descriptor build/submit, s03 queue, CACC8/C7B90/C7AD8, driver A/B registers | `evidence/usb/decrypted/s02_clean.*`, `s03_clean.*`, `docs/CODEC-SIDE-PROBE.md` |
| Rate-control / encoder-core engineer | rotating agent | s09 bitrate/QP math, encoder core and second-core s06–s08 unknowns | `local/disasm/d3200-b1-full.asm`, `block.asm`, probe data |
| Runtime-probe engineer | rotating agent | safe emulator-proven probes (QPR/STATES/FULLDBG style), ring formats, FR/USB read plans | `tools/d3200-0104-patches.json`, temp emulator harnesses |
| Data analyst | rotating agent | clips, ring records, tiny-frame/QP/bitrate/exposure analysis, regression comparison | temp clip copies, `evidence/usb/*_work.bin`, summary tables |
| Safety / recovery reviewer | rotating agent + lead | independent check of every build vs protected ranges, preflash rules, recovery image, brick risk | `tools/preflash.py` output, `firmware/recovery/` |

## Shared artifact protocol

- One canonical fact goes in `docs/` or patch DB; temp analyses stay in temp but key numbers/results are copied into docs.
- Every probe design must state: hook addresses, overwritten bytes, cave placement/size, work memory layout, emulator validation, and read command.
- Every camera test result records: firmware MD5, card, clip path/size, frame count, tiny count, slice QPs, finalization state, ring/evidence files.
- Contradictory results are not deleted; they are marked and resolved with a new discriminating experiment.

## Active workstreams (2026-12-29, organized by blocker)

Priority order: (1) tiny-frame root cause -> (2) real quantizer / encoder-core control ->
(3) auto-stop/finalization writer ceiling -> (4) in-camera playback -> (5) card boot/full capacity ->
(6) loader/recovery unknowns -> (7) exposure anomaly -> (8) docs/patch hygiene.

1. **W1 Tiny-frame root cause (active: CACC8 causal-chain agent; Build A ready)**
   - QPR5G ring proved guard branch unreachable (`skip=0`) yet tiny frames QP51 still occur; QPR5 ring + slice parse correlate tiny QP51 with `C7B90=1/CACC8=1|2` normal-path frames.
   - SKIPGUARD3 id188 alone did not remove QP51 (default template `0x1488AAC0` still writes 0x33).
   - Ready build: `SPSCP2-MB34-NOSKIPALL` = base + 170 NOSKIP + 186 guard + 188 + 900 QPR5X + 901 NOQP51A + 902 NOQP51B + 903 CACC8OFF; MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`; verify/preflight OK; not yet copied/flashed.
   - QPR5X records desc `+0x76..85` (slice QP at +0x79), desc `+0x20..2F` (+0x25), real C7B90 dword extras, CACC8, frame type, rate state. If NOSKIPALL still has tiny slices with clean probe -> encoder-core/downstream source proven.
2. **W2 Real quantizer / encoder-core / second-core (active agent)**
   - Full frames QP1 ~470–490 KB (~90–95 Mbps); header QP changes (1/19/24/30/36/42/51) did not shrink full frames.
   - Need actual quantizer/rate-control path: driver-B setup/status regs, s09 stats/math, s06–s08 / second-core microcode; determine safe dump method (S07RED froze camera) or black-box register experiment.
3. **W3 Auto-stop / finalization writer ceiling + ring-vs-file mismatch (active agent)**
   - >~85–90 Mbps clips auto-stop silently around ~1–1.3 s / 8–12 MB at 64 KiB boundaries; last frame truncated; no moov.
   - PC card write 43.9 MB/s; old card finalized 80.85 Mbps for 8.4 s and 62.9 Mbps for 55 s; new full FAT32 card also slow boot.
   - Ring counted 34 frames while two clips wrote 20+23=43 frames (QPR5G); need writer/recorder path, buffer/stop condition, whether patchable, and B80F16 validation on full FAT32 card.
4. **W4 In-camera playback (active: 2 agents)**
   - `107D3200/DSC_1699.MOV` (1984x1080 High@4.1 124.9 Mbps) shows thumbnail, tries playback ~1 s, returns with no error.
   - Controls to copy when card in reader: `DSC_1700.MOV` stock 1920x1080 25p 20.8 Mbps High@4.0 (DSC_0478); `DSC_1701.MOV` 1984x1080 79 Mbps High@4.1 (b80f16.mov).
   - Agents: playback validator/decoder code trace + SPS/container forensic matrix.
5. **W5 Card boot scan / full capacity (design complete, decision pending)**
   - Loader `0x8008A66E` + main `0x25E8D6` both scan entire FAT1 at mount (~60 MB total for 256 GB/32 KiB clusters). Metadata changes don't help.
   - Loader cannot be safely patched via normal update (resident `0xE0000–0xFFFFF` not programmed; L830 forbidden). Main-only FSInfo fast path designed (cave `0xAA6400`, site `0x268460`) and emulator-proven, but loader scan remains.
   - Options: 32 GB FAT32 partition (fast, known-good), 64/128 GB compromise, or accept slow boot on full 256 GB card.
6. **W6 Loader / recovery unknowns (queued)**
   - Buttonless recovery entry: hook samples bit7 of `0x50000119` immediately after `0x50000219=0x79`; source of false-low sample unknown; card does not access loader by code.
   - Keep old 32 GB recovery card safe; never leave R830/L830 on card.
7. **W7 Exposure anomaly (queued)**
   - Old-card B100F16 55.6 s clip `DSC_1695.MOV` suddenly overexposed at frame 1150 (~47.95 s): YAVG 175→204, SATAVG 42→14, end YAVG 234.6/YLOW 191; scene/AE vs firmware unproven.
8. **W8 Docs / patch hygiene (continuous)**
   - Patches now through id903 (900 QPR5X, 901 NOQP51A, 902 NOQP51B, 903 CACC8OFF, 170/186/188), verify-image updated; uncommitted.
   - Update campaign doc and push tools/docs when W1 conclusion settles.

## Agent assignment summary (current)

| Workstream | Active agent(s) | Status |
|---|---|---|
| W1 tiny-frame | CACC8 causal-chain tracer; Build A (`NOSKIPALL`) built | active; NOSKIPALL MD5 `5c6aface5ef70b8cdf28258d9f9e2a29` on card, flashing in progress; last camera-tested SKIPGUARD3 |
| W2 quantizer/encoder-core | Quantizer/second-core agent | active |
| W3 writer/auto-stop | Recorder/writer ceiling agent | active |
| W4 playback | Playback validator tracer (done): whitelist `0x6FAB8` rejects 1984x1080 before decode; 3 MiB GOP limit; draft id107; stream/container forensic agent | validator findings recorded in `PLAYBACK-1984-BLOCKER.md`; controls on card |
| W5 card boot | loader/main FS agents done | decision pending |
| W6 loader/recovery | queued | not active |
| W7 exposure | queued | not active |
| W8 docs | lead | README/docs updated 2026-12-29 |
| Archivist | Canonical coverage-map agent | active |

## Current probe/test state

- Card: new 256 GB full FAT32 (MBR 0x0C, 32 KiB clusters, label NIKON); slow boot due to FAT scans.
- Firmware on card: `SPSCP2-MB34-SKIPGUARD3` (`c446073b9e9ab71cfdec92142b5c7fda`).
- Latest clips: `106D3200/DSC_1696–1698.MOV`, tiny 2/4/2, all tiny slice QP51; unfinalized auto-stop ~1 s.
- Old 32 GB card: last root B100F16 (`c77ae019d75203e5038109492b0e5d7e`); keep as recovery/card fallback.
- Tools patches through id188 uncommitted; verify-image includes builds through QPR5G/SKIPGUARD3.

## Handoff checklist for agents

1. Read this file and current workstream context.
2. State method, files/addresses inspected, and whether emulator/harness was used.
3. Report: proven facts (`[code]`/`[emulator]`/`[camera]`), inferred, unknown gaps.
4. If proposing a patch: exact addresses/bytes, container offsets, cave size, emulator evidence, risk, fallback.
5. If proposing a camera test: exact clip/ring read procedure, expected discriminating outcomes.

# D3200 firmware 1.04 — canonical archive / coverage map (read-only snapshot)

Date: 2026-12-29. Scope: repo `C:\Users\<user>\Projects\d3200-mod` plus decoded temp image.
No hardware, card, USB, emulator run, or repo edit was made for this map. Tags: `[code]` bytes/disassembly,
`[doc]` existing doc claim, `[camera]` documented camera result, `[emulator]` documented emulator result,
`[inference]`, `[unknown]`.

## 0. Address conventions and core hashes

- `mem = decoded-image offset + 0x40000 = block1-relative file offset + 0x40000`; `ghidra = mem + 0x4FFC0000`; ROM data big-endian; FR 16-bit code. `[code]`
- Official update: `firmware/extracted/D3200Update/D3200_0104.bin`, 13,893,762 B, MD5 `4aa15d2a092a0ae8a84672394a553fc2` (matches `verify-image.py` stock MD5). `[code]`
- Decoded main image: `local/decoded/b830104a.bin` (same MD5 as temp `decoded-d3200/b830104a.bin`) 13,107,198 B = `0xC7FFFE`, MD5 `55b8abee663ea747d254bff270ee95b1`; maps `mem 0x40000..0xCBFFFD` (= block1 minus its 2 CRC bytes). `[code]`
- Decoded block0: temp `decoded-d3200/a830m010300.bin`, 786,432 B (`0xC0000`), MD5 `6e943bf74ce8ae724c3cbdb35bfb0cf2`; 597,550 non-`FF` bytes, entropy 6.06. `[code]`
- Resident image (from camera USB): `local/decoded/resident.bin` 131,072 B, MD5 `90cb9d799dea84670fadee1299a4812a`; maps `mem 0xE0000..0xFFFFF`. `[code]`
- Loader split: `local/decoded/ramcode.bin` 43,272 B (`0xA908`), MD5 `b012ec8986f3bfb80f71975bbb1ea33e`, maps `0x800813D0..0x8008BCD7`; `ramdata.bin` 1,320 B (`0x528`), MD5 `bc060459d170acd668ecb8192445ab4d`, maps `0x8008BCD8..0x8008C1FF`. `[code]`
- Disassemblies: `local/disasm/d3200-b1-full.asm` (49,841,031 B, whole decoded block1), `resident.asm` (`0xE0000..0xFFFFF`), `ramcode.asm` (`0x800813D0..0x8008BCD7`). `[code]`

Protected/forbidden areas (project rules): `(0x40000,0x40E00)`, `(0xD4A38,0xD5C00)`, `(0xD5C2C,0xDFFFC)`; resident `0xE0000+`; hook region `0xD5C00..0xD5C2B`, vector word `0xDFFFC`; never edit block0/header/CRCs. `[doc]`

## 1. Update container and block coverage

| Item | Location / length | Content / coverage | Status |
|---|---|---|---|
| Container header+table | file `0x00..0x6F` | 2 blocks; encoded container | `[code]` host-tool only; do not patch |
| block0 (`a830m0103000.bin`) | file `0x70`, len `0xC0002`, ends `0xC0072`; CRC `CF15` at `0xC0070/71` | decoded `0xC0000` B; MIPS32/MIPS16e-like code+data, 597,550 non-FF; prefix `3c1abfc0 275a0500 03400008 00000000`; temp `a830m010300.bin` | `[code]` bytes; role/CPU `[unknown]`; no FR static refs; not in `local/decoded` |
| block1 (`b830104a.bin`) | file `0xC0072`, len `0xC80000`, ends `0xD40072`; CRC `AD8B` at `0xD40070/71` | decoded payload `0xC7FFFE` loaded `mem 0x40000..0xCBFFFD`; `b830104a.bin`; includes FF hole at offsets `0xA0000..0xBFFFF` = mem `0xE0000..0xFFFFF` | `[code]` fully dumped/decoded; resident hole is FF in update |
| trailer | file `0xD40072..0xD40081` | 16 bytes after block1 | `[code]` not part of decoded image |
| runtime resident `0xE0000..0xFFFFF` | on-camera flash; `resident.bin` 128 KiB | reset/init/copy code, embedded loader/kernel copies, 77,578 `FF` bytes, version string `0xFFBC4`, vector table `0xFFC00` | `[code]` dumped from camera; not programmed by normal update; 4,751 B still ambiguous `[unknown]` |

Normal update only writes `0x40000..0xDFFFF` and `0x100000..0xCBFFFF`; `0xE0000..0xFFFFF` stays resident. `R830` raw image is exactly block1+CRC (`0xC80000`) written to those two main ranges; `L830` raw `0x20000` replaces resident and is forbidden. `[code]`/`[doc]`

## 2. Runtime memory map (what lives where)

| Region | Runtime mapping | Role / evidence |
|---|---|---|
| Main flash | `0x40000..0xCBFFFD` | decoded block1: boot `0x40000..0x40DFD`, main FR/kernel/FS/MP4, codec download tables, encrypted/plain codec sections; `[code]` |
| Resident flash | `0xE0000..0xFFFFF` | `resident.bin`; reset entry from `[0xFFFFC]=0xE0000`; decision `0xE026A..0xE029E`; copy blocks `0xE0AEA..0xE0BEA`; `[code]`/`[emulator]` |
| Loader kernel runtime | `0x80080000..0x800800DF` tables; `0x800800E0..0x800813CF` kernel code; `0x800813D0..0x8008BCD7` ramcode; `0x8008BCD8..0x8008C1FF` ramdata; `0x8008C200..0x8008C5FF` vectors; `0x80200000..` pointer table/data | copied from resident by copy blocks at `0xE0AEA..0xE0BEA`; `[code]`/`[emulator]` |
| Loader source copy blocks | `0xE254C -> 0x800813D0` len `0xA908`; `0xE2024 -> 0x8008BCD8` len `0x528`; `0xE0C54 -> 0x80080000` len `0xE0`; `0xE0D34 -> 0x800800E0` len `0x12F0`; `0xFFC00 -> 0x8008C200` len `0x400`; `0xE0C1C -> 0x80200000` len `0x38`; zero fill `0x80200038` len `0x520` | verified instruction-by-instruction and emulator byte-equal; `[code]`/`[emulator]` |
| FR RAM/work | `0x9D264xxx` settings; `0x9D24ABC8` window table; `0x9D1BBE04` channel obj; `0x9D295500..0x9D295A00` kernel ctx; `0x9D28FC28`=work base; `0x9D29096C` playback exit word; `0x9D325EA0/EC4` codec source ptr tables; `0x9D325EEC` = `0xC089B800` | `[code]` mostly; raw USB dumps in `evidence/usb/` |
| Codec shared work | FR `0xC089B800`; codec alias `0x82000000..0x82001FFF` exactly 8 KiB | codec can R/W first 8 KiB; `[camera]` CODECPROBE5/12; `0x9D1A0000` is FR-writable scratch but codec cannot address it (`[camera]` CP11) |
| Codec runtime targets | `0x01440200`, `0x01480000`, `0x01490000`, `0x01497C00`, `0x01040000`, `0x01080000`, `0x0108B000`, `0x0108BC00`, `0x82A80000+` | active variant-A codec sections s01..s09; s09 linked at flash+`0x829D6E1C` = codec `0x82A80000+`; `[camera]`/`[code]` |
| Codec private bus | `0x67020000`, `0x67020010`, `0x67030000`, `0x67020014` | download register/staging: target register R/W, staging window reads zero from FR; private codec RAM not mapped; `[camera]` HWPROBE2/3 |
| Hardware blocks | `0x50014xxx` codec regs; `0x5000010C/119/102` LED/port/out; `0x4000D100/D200/D300`, `0x4001xxxx`, `0x400F/401Fxxxx`; `0x68000A4C+` TCB RAM; `0x68000800..` misc | `[code]`/`[camera]`; hardware pipelines opaque |

## 3. Codec section coverage (critical)

### Variant A — the variant loaded by the camera for recording (`[camera]` CODECPROBE/SPSCP evidence)

Table A at `0xD31A4` (8 records, stride 8 target+len); extra record at `0xD31E4` targets `0x80A80000` len `0x821C`.
Source starts are the first 9 entries of boundary/source table (`0x4490FC` in image -> RAM `0x9D325EA0`): `0x8C648,0x8C64C,0x9C64C,0xA298C,0xA2D8C,0xA2ED8,0xA8D14,0xA8DE4,0xA91E4`.

| ID | Flash mem source (decoded off) | Len | Codec target | Status / artifact |
|---|---|---:|---|---|
| s01 | `0x8C648` (`0x4C648`) | `0x4` | `0x01440200` | encrypted in image; runtime plaintext first 4 B `00000005` visible in `sec_s10.bin[0:4]`; no own clean file `[camera]`/`[code]` |
| s02 | `0x8C64C` (`0x4C64C`) | `0x10000` | `0x01480000` | **fully recovered** active plaintext: `evidence/usb/decrypted/s02_clean.bin` + `s02_clean.asm`; raw earlier dump `sec_s11.bin`/`s11.asm` has FF holes (misnamed s11) |
| s03 | `0x9C64C` (`0x5C64C`) | `0x6340` | `0x01490000` | **fully recovered** active plaintext: `s03_clean.bin` + `s03_clean.asm`; raw chunks `s03_01492000/4000/6000.bin`, shifted chunks, `sec_s12.bin` prefix |
| s04 | `0xA298C` (`0x6298C`) | `0x400` | `0x01497C00` | runtime plaintext `sec_s13.bin` (0x400 B, target `0x01497C00`); no disassembly; ownership active A [camera]/[inference] |
| s05 | `0xA2D8C` (`0x62D8C`) | `0x14C` | `0x01040000` | first `0x14C` B plaintext in `sec_s14.bin` (53 BE32 values `51..20643`, Qstep-like table); no disassembly |
| s06 | `0xA2ED8` (`0x62ED8`) | `0x5E3C` | `0x01080000` | **encrypted, NOT recovered**; prior 0x0108xxxx probes read empty/generic scratch, not plaintext; opaque |
| s07 | `0xA8D14` (`0x68D14`) | `0xD0` | `0x0108B000` | **encrypted, NOT recovered**; S07RED target redirect (id180) froze camera; opaque |
| s08 | `0xA8DE4` (`0x68DE4`) | `0x400` | `0x0108BC00` | **encrypted, NOT recovered**; opaque |
| s09 | `0xA91E4` (`0x691E4`) | `0x821C` | `0x80A80000` (runtime `0x82A80000..0x82A8821B`) | **plaintext in image**, full in `d3200-b1-full.asm`; first `0x2000` is data/zero area incl. zero cave gap `0xAA548..0xAB1E3` (probe cave at `0xAA800` -> runtime `0x82A8161C`); code `0xAB1E4..0xB13FC`; linked runtime code `0x82A82000+` |

### Variant B — second table, NOT the recording variant (`[camera]` variant A proven loaded)

Table B at `0xD31EC` has **8** records (download loop `0x88EA0..0x88F68` runs 2x4); last record at `0xD3224` is target `0x0108BC00` len `0x400`, source pointer 8th entry `0x9D325EE0=0xCD224`. Therefore B source span is `0xB1400..0xCD623` (`0xCD624` onward is plaintext ASCII/strings), not ending at `0xCD224`. Docs that say "s10..s16 / 16 sections / B ends 0xCD224" miss this 0x400 section. `[code]`

| ID | Flash mem source | Len | Codec target | Status |
|---|---|---:|---|---|
| s10 | `0xB1400` | `0x60` | `0x01440200` | encrypted; not loaded in active camera; no full plaintext |
| s11 | `0xB1460` | `0x10000` | `0x01480000` | encrypted; same target as active s02; no full plaintext (note `sec_s11.bin` is actually active s02 raw, not B) |
| s12 | `0xC1460` | `0x10B0` | `0x01490000` | encrypted; same target as active s03 |
| s13 | `0xC2510` | `0x400` | `0x01497C00` | encrypted |
| s14 | `0xC2910` | `0x528` | `0x01040000` | encrypted |
| s15 | `0xC2E38` | `0x8000` | `0x01080000` | encrypted; opaque |
| s16 | `0xCAE38` | `0x23EC` | `0x01088000` | encrypted; opaque |
| B8/s17 | `0xCD224` | `0x400` | `0x0108BC00` | encrypted; opaque; unnamed/off-by-one in several docs (`[code]` correction) |

Table C at `0xD322C` (6 records: `0x01440000/0xC000`, `0x01480000/0x10000`, `0x01490000/0x8000`, `0x01040000/0x6000`, `0x01080000/0x8000`, `0x01088000/0x4000`) with downloader `0x88F7E`, no static caller found -> `[unknown]`, not loaded/probed.

Cryptanalysis status: encrypted sections use one synchronous byte-XOR keystream over cumulative record offset across A and B (`C_A xor C_B` analysis); ~4,292 B of partial codec plaintext recovered in temp/study, keystream/key generator `[unknown]`; no plaintext/keystream copy in FR RAM searches `[camera]`/`[computed]`. A s06-08 and all B plaintext remain the largest static gap. `[doc]`

## 4. Doc/artifact inventory and what each proves

### Baseline / safety / build
- `README.md`, `docs/BRICK-SAFETY.md`, `docs/SAFETY-HEADROOM-AUDIT.md`, `docs/TESTING.md`, `docs/verification-report.txt`: container map, protected ranges, patch rules, preflash/verify limits (verify-image has hard-coded build list; no opcode/branch checker) `[doc]`.
- `tools/d3200-0104-patches.json` (192 patches, ids up to 903), `tools/patch-firmware.js`, `tools/verify-image.py`, `tools/preflight.py`: authoritative build/patch DB and safety checks `[code]`.
- `firmware/experimental/*`, `firmware/recovery/*`: built/recovery images only local/git-ignored; current decisive build `D3200_0104_mod-SPSCP2-MB34-NOSKIPALL.bin` MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`, recovery `...-NOSKIPALL-main-program.bin` MD5 `d4a35faf138b505ce2ae0206005d6323`, exists and verify/preflight OK per docs; not camera-tested as of latest docs. `[code]`/`[doc]`
- `local/decoded/*`, `local/disasm/*`, temp `decoded-d3200/*`: canonical bytes/disassembly listed above. `[code]`

### Architecture / kernel / filesystem / recording
- `docs/FIRMWARE-FULL-MAP.md`: broad clean rebuild; memory map, hardware blocks, record chain, kernel/UI/playback sections; some playback/codec details superseded by later docs. `[doc]`
- `docs/FIRMWARE-MAP.md`: older video/FOV base; ROM range says `0x40000..0xCA0000` (superseded by `0xCBFFFD`). `[doc]` (stale range)
- `docs/KERNEL-MAP.md`: INT#0x40 syscall table `0x40B54..0x40CB3`, dispatcher `0x40CB4`; task table 77 tasks, TCB base `0x68000A4C+`; movie/kernel task IDs; `[code]`
- `docs/USB-FILESYSTEM-MAP.md`: USB/PTP, FAT12/16/32 driver `0x152000..0x17D000`, MP4 writer `0x62500..0x84000`, NEF; section 8 writer chain; one stale "gap is pure data" claim (see contradictions). `[code]`
- `docs/RECORDING-FLOW.md`: sensor->picture stage->resize->encode_cc->encode_ent path; task symbols; stop reasons; `[code]`/`[camera]`
- `docs/SYMBOL-TABLE.md`, `docs/SYMBOL-TRANSFER-101-TO-104.md`, `docs/D5100-SYMBOL-TRANSFER.tsv`: embedded debug names, 308 named functions, D5100 hint transfer `[code]`/`[doc]`.
- Other subsystem maps (same repo, outside W1-W6 core): `AE-AWB-MAP`, `AE-AWB-ALGORITHM`, `AF-LENS-MAP`, `INPUT-CONTROLS-MAP`, `MENU-SETTINGS-MAP`, `POWER-MANAGEMENT-MAP`, `ISP-EEPROM-MAP`, `NEF-LOSSLESS`, `ROW-TIME-DEPENDENCIES`, `ONE-TO-ONE-TEST`, `WIDER-VIDEO`, `CROP-SWITCH-STUDY`, `switch-study/*`; useful indexed facts, not superseding core blockers.

### W1 tiny/QP/descriptor and W2 codec/encoder
- `docs/CODEC-SIDE-PROBE.md` (latest codec runtime work): probe chain, section dump status, s09/register paths, `CACC8`/`C7B90`/QP paths, patch results; key source for s01-s09 status. `[camera]`/`[code]`
- `docs/TINY-FRAME-2026-12-29.md`: latest W1 status; QPR4/4G/5/5G/5X, SKIPGUARD1/2/3, NOSKIPALL set, predicted clean-ring values, tiny persistence with QP51. `[camera]`
- `docs/DESC-MATCH-PROOF.md`: descriptor/queue matching; `docs/HW-PROBE-PLAN.md`: HWPROBE register sweeps (0x50014xxx, 0x6702/3). `[camera]`/`[code]`
- `docs/ENCODER-CAMPAIGN-2026-12-28.md`: card/loader findings, BMIN40/TBLH40/STATES/TBLG40/B695C/BMAX8/B80F16/B120F16/B100F16 results, latest update §7 supersedes earlier conclusions. `[camera]`
- `docs/ENCODER-MAP.md`: section model, presets, download tables, cryptanalysis, pointer tables; stale section count/name and variant B-length details; update with §3, §7.2 above. `[code]`/`[computed]`
- `docs/ENCODER-PROGRAM.md`: download routine, codec boot regs, boundary-table pointers; older sections partly superseded by `CODEC-SIDE-PROBE`; useful for download call chain. `[code]`
- `docs/BIGGER-FILE-DESIGN.md`, `docs/BIGGER-FILE-TEST.md`, `docs/bigger-file/*`: larger-file geometry/pool/container/playback studies, P1A/P1B patches, emulator proofs; historical design chain. `[doc]`/`[emulator]`
- `docs/BITRATE-80-CHECK.md`, `docs/BIGGER-FILE-TEST.md`: older 80Mbps attempt history; see correction in contradictions. `[doc]`
- `evidence/usb/decrypted/*`: decrypted/plaintext/raw codec dumps (see section 3), asm files, raw alias-hole chunks; `evidence/usb/*.bin` raw USB snapshots (`qpr2/4/4g/5g_work.bin`, `states1*`, `holes*`, `fulldbg1_work.bin`, timestamped RAM/reg dumps). `[camera]`
- `local/disasm/d3200-b1-full.asm`: s09 and all FR code; `block.asm` referenced by docs but not found in repo root (agent temp only). `[code]`

### W3 writer/recorder, W4 playback
- `docs/usb`/`RECORDING-FLOW`/`USB-FILESYSTEM-MAP` overlap provides writer chain; no dedicated latest W3 auto-stop doc yet; `ENCODER-CAMPAIGN §7.4` records the new high-bitrate auto-stop/ring mismatch observations. `[camera]`/`[doc]`
- `docs/PLAYBACK-1984-BLOCKER.md` (latest W4): whitelist `0x6FB5C..0x6FBC2`, GOP 3 MiB, geometry/pool, id107 draft, controls `DSC_1699/1700/1701`, decoder limits. `[code]`/`[camera]`
- `docs/PLAYBACK-FIX-DESIGN.md`, `docs/FIX-64MBPS-PLAYBACK.md`, `docs/PLAYBACK-1080-GROUP6.md`, `docs/PLAYBACK-CODEC-MAP.md`, `docs/PLAYBACK-DEEP-DIVE.md`, `docs/PLAYBACK-CHAIN-TRACED.md`, `docs/playback-fix-study/*`, `docs/DECODE-LOOP-EMULATED.md`, `docs/CODEC-ERROR-ROOT-CAUSE.md`: historical/forensic playback evidence; some conclusions explicitly retracted; use for addresses/controls, not as current blocker verdict. `[doc]`
- `docs/BIGGER-FILE-DESIGN`/`bigger-file/3-playback-acceptance.md`: GOP/geometry/pool details and measurements.

### W5 loader/main FS and W6 recovery
- `docs/CARD-FAT32-BOOT.md`: latest full-card/FAT32 slow boot, loader/main scans, FSInfo cave design, loader constraints; `[code]`/`[emulator]`
- `docs/RESIDENT-CODE.md`: resident dump, reset gate, copy blocks, loader task, R830/L830 rules, port evidence; `[code]`/`[camera]`
- `docs/LOADER-FULL-TRACE.md` + `docs/loader-full-trace-study/0..7`: byte accounting of all 131,072 B, kernel/syscall, hardware/magic, serial task, recovery extras, D5100 comparison, scheduler gap; `[code]`/`[emulator]`
- `docs/RECOVERY-DEEP.md` + `docs/recovery-deep-study/1..4`: four reset decisions, card-task cases, no-card error, other entries, buttonless candidates; `[code]`/`[emulator]`
- `docs/BOOT-AND-RECOVERY.md`, `docs/BOOT-REACH-MAP.md`, `docs/boot-study/1..5`: startup/update/reachability/patch-overlap; `[code]`/`[emulator]`
- `docs/RECOVERY-HOOK-DESIGN.md`, `docs/RECOVERY-HOOK-PLAN.md`, `docs/RECOVERY-PIN.md`, `docs/recovery-pin-study/1..4`: patch-100 hook proof, restore result, port `0x50000119` studies, buttonless mystery; `[camera]`/`[code]`

## 5. Stale / contradictory claims to resolve

| Old/ambiguous claim | Current evidence / correction |
|---|---|
| "Tiny frames are caused by the s11 skip branch" (QPR4 hypothesis) | `[camera]` QPR4G/QPR5G with guard/skip=0 still had tiny 65/66-byte slices; `C7B90=1` can be observed on normal-path frames; QPR4 had byte-vs-dword probe bug fixed by QPR5. TINY-FRAME-2026-12-29; NOSKIPALL test pending. |
| "Hard ~64 Mbps cap" (ENCODER-CAMPAIGN §5) | `[camera]` B80F16 finalized 80.85 Mbps, B120F16 124.9 Mbps; earlier rejection was signed 32-bit overflow in s09 `32*NQ` at `0xAFEC0`, fixed by `0x20->0x10`; old card still ~64 Mbps finalization; high-rate >85-90 Mbps auto-stop is a separate writer issue. |
| "NOSKIP/NOQP51 fixes tiny frames / QP51 is the cause" | `[camera]` NOSKIP id170 still tiny QP51; FQP36+NOSKIP+NOQP51 changed tiny header QP 51->36 but zero-payload tiny frames persisted; SKIPGUARD3 still tiny because template `0x1488AAC0` writes QP51. QP51 alone not proven causal. |
| "s06-s08 / 0x0108xxxx are empty or generic scratch" | `[unknown]` prior probe reads were empty/generic; cannot conclude sections are unused/absent; s06/s07/s08 targets are valid A-table records; timing/decryption/why unread is unresolved. |
| "B variant has 7 sections; ends 0xCD224; s10..s16" | `[code]` B table has 8 records; record 8 at `0xD3224` (`0x0108BC00/0x400`) sources from `0xCD224` (8th source pointer `0x9D325EE0`); B span ends `0xCD623`. Name it B8/s17. |
| "`sec_s11.bin` / `s11.asm` are s11" | `[code]` these are raw active variant-A s02 dump at `0x01480000` with FF holes; clean source is `s02_clean.bin`/`s02_clean.asm`. `sec_s12/13/14/10` are runtime snapshots at targets, using B-table lengths in several cases, not encrypted B plaintext. |
| "USB-FILESYSTEM-MAP gap `0x8C646..0xAB045` is pure data" | `[code]` false now: contains codec sections s01..s08 and plaintext s09 code `0xAB1E4..0xB13FC`; keep only as old out-of-date statement. |
| "Descriptor QP/slice word at `0x014D4A44`" | `[code]` corrected in CODEC-SIDE-PROBE latest: hardware word is `0x014D4A64` (packed `desc+0x7A..7D`); `0x4A44` is slice header/deblock/QP word. |
| "ROM ends 0xCA0000 / reset starts 0x40000 / block0 is boot" | `[code]` decoded image ends `0xCBFFFD`; reset vector `[0xFFFFC]=0xE0000`; block0 is separate MIPS-like block, role/CPU `[unknown]`; `[0xDFFFC]=0x40000` is main-program entry, not reset. |
| "64 Mbps playback fix" is whole playback problem | `[camera]/[code]` latest 1984x1080 finalized clip is rejected earlier by `tkhd` whitelist `0x6FB5C..0x6FBC2`; GOP 3 MiB, geometry/pool, and decoder acceptance are secondary. Older `FIX-64MBPS-PLAYBACK`/`CODEC-ERROR-ROOT-CAUSE` docs are historical. |
| Card currently has `SKIPGUARD3` vs `NOSKIPALL` | `[doc]` ENGINEERING-TEAM says card firmware SKIPGUARD3 in one section and NOSKIPALL "on card"/"not flashed" elsewhere; TINY-FRAME says NOSKIPALL ready on card, not camera-tested. Treat NOSKIPALL as unflashed/untested until lead confirms. |

## 6. Known addresses/symbols by workstream

### W1 — tiny frames / QP / descriptor / software skip path
- Active codec plaintext: s02 `0x01480000..0x0148FFFF` (`s02_clean`), s03 `0x01490000..0x0149633F` (`s03_clean`); work alias `0x82000000` -> FR `0xC089B800` (8 KiB).
- Descriptor/submit: `0x0148104E` normal descriptor submit, type-4 handler `0x014813B8`; descriptor base `R11=0xC785C` (slots `+0x20..0x2F`, `+0x25`, `+0x76..0x85`, `+0x79` slice QP; QPR2 off-by-4 note); hardware QP/slice word `0x014D4A64`; `0x014D4A44` slice header/deblock/QP word; job regs `0x014E40A0..B8`.
- Per-frame path: `0x014891DA`; P skip decision via `0x01493EAA` (CACC8 getter) at `0x014893B4`; B via `[0xC7AB4+0x0C]` at `0x014893CA/D6`; skip flag writes `0x014893B6/D0` (patch id170 bytes `0x014893B9/D3`); guard `0x0148AF4E..0x0148AF58` (CMP/BNE->BRA); skip path `0x0148BC08` (alias low `0x000EBC08`; JMP at `0x0148AF58`).
- QP51 paths: conditional sentinel `0x0148A9B4..0x0148A9C4`, immediate `0x0148A9BE`, guard branch `0x0148A9BA`; default template `0x0148AAC0` (job+0x25); normal QP clamp `0x0148C0CC..0x0148C0DA` (`0x0148C0D4`); SPS writer `0x01482D06`, 1080p case `0x0148312A` (byte `0x0148312B`).
- State: `C7B74+0x1C=C7B90` skip flag; `CACC8` (getter `0x01493EAA`, setter `0x01493EB4`); `C7AD8`, `C7AB4+0x24..0x2B`, `C7B9C+0x14/+0x18`, `C7BF8/BFA/BFC/BFE`, `C7504..07`, `C7514`, `C750C`, `C755C`, `C76B4`, `C785C`, `CACAC+8/+0x10`.
- Probe artifacts: QPR4/4G/5/5G raw `evidence/usb/qpr*_work.bin`; QPR5 ring at work `+0x1BC0` (read `0xC089D3A0` len `0x460`), extras `+0x1FC0`, cave flash `0xAA800` (`0x6A800` block1 offset) 660 B; `qpr5x_cave.bin`, `Qpr5XEmu.java`, `sliceqp.py` in temp. Patch ids 146-153,156,158,170-171,185-188,900-903.

### W2 — quantizer / driver-B / encoder core
- s09 plaintext source `0xA91E4..0xB1400` (code `0xAB1E4..0xB13FC`), runtime `0x82A80000..0x82A8821B`; delta `+0x829D6E1C`; codec work base `0xC089B800`, alias `0x82000000`.
- Preset drivers: driver A `0xAD2C8` (body `0xAD332`, table `0xF56EC`, writes `C745C+0/+2`); driver B `0xADE6C` (body/1080p `0xADECC`, table `0xF57E4`, writes `C7514+0/+2`; call site `0xAE3A4`, stop entry `0xAE3F2`, pixel width site `0xADFCC..0xADFDD`); control step `0xAEA9C` (body `0xAEB12`, table `0xF5E38`, writes `C7B9C+0x18/+0x14`); MB builder `0xB1158` (body `0xB11F6`, table `0xF61D8`, writes `CACAC+8/+0xC/+0x10`).
- Rate/budget math: FR job writer `0x89F9E` -> work `+0x1804..+0x1B9E` (bitrate kbit/s `+0x1806/+0x1808/+0x1822`; mode `+0x1B88/+0x1B8A`); s09 parser `0xAC028`; scaling sites `0xAC0BE/0xAC0E4/0xAC136/0xAC15C` (MUL by 1000 -> 2000/1500/1250 etc); fixed-point `0xAFEC0` (`0x20->0x10` overflow fix); codec boot via `0x88CBC` (`0x50010100=1`, `0x50010120=0`, `0x50010130=F5EB8684`, `0x50010134=A4CFC248`), download `0x88D7E`.
- Driver-A quantizer path (not recording): table `C745C+0x1C` (21 values `1,1,2,2,3,3,4,5,6,8,10,13,16,20,25,32,40,51,64,81`), state `C7504` default `0x2D` at s09 `0xAD2A0`; function `0x01486356`, switch `0x0148660C`, force site `0x014866B8`; result `0x014E653C/0x014F653C`.
- Driver-B recording path: handler `0x01486A90..0x01487Cxx`; config `C7514` (pxW/H `+0/+2`, MBW/MBH `+4/+5`); `C76B4` init `0x20` at s09 `0xADE30`; loaded to `0x014E6958/0x014F6958` at `0x014876C2..CE`; update `0x01487CDE..0x0148829C` (formula at `0x01488240`, clamp `C76B4` [4,40], newVal `0..0x24` via `0x14881F8`, reads stats `0x014E/F6Axx`, division helper `0xF50FE`); `C750C=0x2000` at s09 `0xADE3A`; `C755C` group table -> `0x014E6994`; setup regs `0x014E6968=40`, `0x014E696C=8`, `0x014E695C=3000`, `0x014E6970=1`, `0x014E6804=0`; candidates `0x014E/F6904`, `6884`, `6970`; job regs `0x014E/F40A0..B8`, status `0x014E/F6Axx`.
- Key negative camera evidence: FQP19/24/30/36/42 barely changed full-frame size; TBLH40/B695C1/BMAX8/QSCALE50/QP37/BMIN40 pending or negative; B80F16/B120F16/B100F16 prove >64 Mbps possible; B120F16 124.9 Mbps. `[camera]`

### W3 — writer / recorder / auto-stop / finalization
- Movie controller `0x6252A..0x63378`; `movie_if` `0x6369A..0x63902`; `h264snd` `0x5BF28..0x5DFC0`; recording picture task `0x240FF8`; `encode_cc` `0x64E64..0x6508C`; `encode_ent` `0x64828..0x66426`; `encode_ttr` `0x644D4..0x64620`; `mp4f_openfile` `0xD0EE0..0xD12B0`; MP4 box writer `0x75618..0x83976`; fs_mbox wrappers `0x6985A..0x69982`; SD driver/FAT `0x164DEC+` / `0x152000..0x17D000`.
- Record start/queue: `0x64D08 -> 0x6A16E -> 0x89F9E`; `0x6A084/8C` codec download; per-frame request `0x64FB0` (24 B), `0x65374 -> 0x6A418 -> 0x897A2`; doorbell `0x89660` (`0x50010008=0xA680`, `0x50018050=0x0100`); work ring `+0x000..0x240` (6 slots), sync block `+0x1600`; stream buffers/tables documented in `bigger-file/2`.
- Strings/stop reasons: `buffer full` near `0xCF40E/0xCF428/0xCF44E`, `slow media` `0xCF462`/`0xD246D`, `buffer over` `0xCE5FF`, `media full` `0xCE617/0xCEDEB`, `frame missing` `0xCFB64`, `encode skip sync` `0xCF70F`, `force stop` `0xCF5F0`; `0x63E00` frame-missing code; `0x63E2E` empty-field; frame timer table `0x6434A`; group/audio `0x63D16`, `0x6FC6A`, `0xD2C60`, `0xD2CAC`, `0x67736..0x67860`; `movie: media full end` string at `0xCE610`.
- Open W3 evidence: high-rate >85-90 Mbps auto-stop at ~1-1.4 s/8-12 MB at 64 KiB boundaries, last frame truncated/no moov; ring 34 frames vs files 20+23; PC write 43.9 MB/s. No latest dedicated doc yet; `ENCODER-CAMPAIGN §7.4`.

### W4 — in-camera playback
- Latest blocker: whitelist `0x6FB5C..0x6FBC2` accepts only 1920x1080, 1280x720, 640x424, 320x216; other sizes -> `0x6FBC2` logs `ERROR## decode: not support image size`, `0x6FBD0` returns `0xFF`; `tkhd` width/height read at MOV `+0x80/+0x84`.
- Path: UI play state `0x5E5EC` -> `0x5EA1A` -> wrapper `0x622A6` -> core `0x6F4CE`; open/probe `0x6F986`; validator call `0x6F54A`; codec init `0x6FDFA`; reader `0x70986`; exit word `0x9D29096C`; logger `0x197C28` stub.
- Secondary: four GOP buffers `0x6E4C2/4D2/4E0/4EE` each `0x300000`; checks `0x70C82/0x70F56/0x71172`, dynamic `0x70B2A/0x70AC8`, exit 4 writes `0x70B40/0x70CA2/0x70F76/0x71192`; geometry `0x6F0AA/0B2`, `0x72974/97C`, `0x6D6EC/F2/F6`, `0x6D7AC/B2/B6`; pool `0x6E5D0` total `0x1AE5000=9*0x2FD000`, 1984x1088 needs `0x316800/frame`, `0x1BCA800` total.
- Draft id107: 20 sites incl. whitelist `0x6FB60 0x780->0x7C0`; not in current test builds; replaces 1920 acceptance; needs ids 100-106. Controls: `DSC_1699` (1984x1080, 124.9 Mbps), `DSC_1700` (stock 1920x1080 25p 20.8 Mbps), `DSC_1701` (camera-finalized 1984x1080 79 Mbps); check GOPs <3 MiB.
- Existing older symbols: `avcC` reader `0x68B48`; group validation/table `0x63D16`, `0x6FC6A`, `0xD2C60`; `eMOVIE_IF_TYPE_*` `0xCE87C..0xCF050`; `PlayFile_open/read` `0x312CA8`.

### W5 — loader / main FS / card boot
- Reset: `[0xFFFFC]=0xE0000`; gate `0xE026A..0xE029E` (port bit2 + `[0xDFFFC]`); resident stay path `0xE02A0`; copy blocks `0xE0AEA..0xE0BEA`; `0xE0BF2 TBR=0x8008C200`; `0xE0BFA JMP 0x800802EE`.
- Loader: task `0x800813D0`; card task `0x8008146A`; mount `0x8008B3AA`; MBR parser `0x800825E6`; dispatch `0x8008BD34`; valid FAT types `0x80082822`, other types incl exFAT `0x07` -> `0x80082812` zeroes LBA; BPB check `0x8008ABFA`; error `0x80001006`; retry `0x80081516..1E`; fail fast-blink loop `0x800813E8/EE` (500 ms); success->`0x80081944` -> `[0xDFFFC]`; root name match `0x80081862`; R830 flash `0x8008158A`, L830 flash `0x8008173C`.
- FAT1 scans: loader mount `0x8008B3AA -> 0x8008B008 -> 0x8008A7F2 -> 0x8008A66E` (15,248 four-sector reads / 60,989 sectors on 255.8GB/32KiB); main `0x267E2C -> 0x2687BE -> 0x268882 -> 0x2683A0 -> 0x25EF44 -> 0x25E8D6` (1,906 32-sector reads); loader max cluster bytes `0x8008B186`, error `0x80002011` at `0x8008B2DC..F4`; main-only FSInfo site `0x268460` (`LDI #0x25EF44,R12 -> #0xAA6400`) + cave `0xAA6400` 206 B, FSInfo `+0x1E8/+0x1EC`; emulator-proven; loader scan remains.
- Main FS/exFAT: `ExFAT_checkBootsector` `0x25744C`, mounts `0x2571D2/0x257276`; FAT path naming `0x152462..0x161ED6`; `mp4f` etc above.

### W6 — recovery / buttonless entry
- Hook patch 100: `0xD5C00..0xD5C2B` (44 bytes) writes `0x50000219=0x79`, immediately samples bit7 of `0x50000119`, restores `0xF8`, jumps `0xE02A0`; `[camera]` movie-record hold enters loader, wrong-size R830 rejected, full restore through loader proven, interrupted restore recovered; every build must retain id100.
- Reset gate inputs: `0x50000119` bit2 mask `0x04`, output copy to bit7 of `0x50000102`; `0xDFFFC` word (`0x00040000` stock, `0xFFFFFFFF` blank); `0xDFFFC` is main INT#0 vector word. `[code]`/`[emulator]`
- Resident unknown: 4,751 B in C7/C12/C14/C15 ambiguous (kernel/ramcode/ramdata/copy tails); full byte accounting in `docs/LOADER-FULL-TRACE.md`.
- Buttonless: `[camera]` R830 on card + card insertion started loader without button in at least one restore; mechanism `[unknown]`; no code path reads card in reset gate; port bit2 power-on level and bit7 false-low sample source `[unknown]`; `docs/recovery-deep-study/4-buttonless-recovery.md` lists candidates; `RECOVERY-PIN` shows bit2 never cleared by tested controls on running camera.

## 7. Remaining opaque/unknown regions: known / missing / safest acquisition

| Region | Known | Missing | Safest next step |
|---|---|---|---|
| Variant-A s06/s07/s08 (and B s15/s16/s17) | ciphertext source ranges, lengths, targets, encrypted stats; s06-08 codec target `0x0108xxxx`; prior probes empty/generic; S07RED redirect froze | plaintext, whether code/data, when loaded/executed, writer of `CACC8=1`; Table C purpose | offline cryptanalysis first (XOR/keystream relations; zero-block exploit) with no hardware; then reuse `CODECPROBE15` readback or a codec-side copy cave to dump `0x01080000/0x0108B000/0x0108BC00` into 8 KiB work alias at stop/record time; `[emulator]`/static verify cave; do NOT redirect download targets (S07RED). |
| Hardware encoder core / real quantizer | driver-A table/path, driver-B handler/regs, s09 math/budget, job descriptors, encoder-core output behavior; header QP changes don't affect bitrate; >64 Mbps proven possible; tiny slices not built by FR | actual quantizer-scale register/rate-control law; meaning of `0x014E6958/695C/6968/696C/6970`, `C755C`, `C7B90/CACC8` downstream; hardware limit / microcode; reason for zero-payload tiny slices | run pending NOSKIPALL camera test first (W1); then one-variable black-box register sweep/status probe with QPR/STATES style stop snapshot; compare full-frame sizes and tiny counts; keep emulator for FR control flow; no guessy patch; offline bitstream/rate-distortion analysis. |
| Resident loader (`0xE0000..0xFFFFF`) | 131,072 B dumped, reset/copy/card/flash/serial/kernel mapped; 77,578 FF; unknown 4,751 B C7/C12/C14/C15; loader scan / mount path known; update never touches it | exact ambiguous code/data bytes; full REALOS scheduler/kernel runtime; SD/flash hardware emulation; whether any hidden path helps | full-kernel-capable emulator/CFG reconstruction; static disassembly of ambiguous ranges; runtime reads only via emulator; **no L830**, no loader-flash experiments; keep safe old 32GB card. |
| Buttonless recovery entry | patch-100 hook works with movie record; loader restore works; reset gate formula; card insertion + R830 triggered loader once; no card access in reset code | cause of false-low bit7 sample (timing/port), bit2 level at power-on, card-insert/hotplug vs reset interaction; why no-button loader entry | characterize with controlled camera tests only using existing proven hook and wrong-size dummy R830 (no erase), varying card insert/power order; if code instrumentation required, new build only via lead with recovery image, id100 retained, emulator proof, one variable; never leave R830/L830 card. |
| Playback decoder / 1984 acceptance | FR whitelist, GOP 3MB checks, geometry/pool, exit codes; clip controls; decoder firmware `0xB1400..` region is opaque; stock plays 1920x1080 | whether decoder accepts 124 MBs/High@4.1/pitch `0x7C0`; whether playback loads variant B or A; SPS level handling; Gop-size vs whitelist relative weight | run `DSC_1700/1701/1699` controls and verify GOP/SPS; only then id107 after lead approval; test conformant 1920/1984 clips with correct level/GOP; do not patch decoder until evidence. |
| Block0 / second core | decoded MIPS-like block0 786432 B, non-FF 597550, tables; no FR static refs; not main boot | role, CPU, boot path, relation to hardware encoder/decoder; second-processor state | offline MIPS disassembly/string/entropy/table analysis; compare D5100/other Nikon firmware; camera USB read of second-processor state only if lead approves; never patch block0. |
| s09 data area `0xA91E4..0xAB1E3` | code starts `0xAB1E4`; zero gap `0xAA548..0xAB1E3` used as safe cave; many structured zero runs; full plaintext available | meaning/tables of initial 0x2000 data; callers of some tables | static xref/table analysis from s09 code and `d3200-b1-full.asm`; no hardware needed. |

## 8. Prioritized gaps and recommended agent breakdown

Priority order (updated to latest evidence):
1. **P0 W1 — settle tiny-frame origin.** Lead/camera: flash or confirm `SPSCP2-MB34-NOSKIPALL` (MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`), record 1080p24, read ring `0xC089D3A0` len `0x460`, parse slices/ring. If tiny 65/66-byte slices persist with all-normal/QP1 probe -> eliminate FR s11 skip/QP/descriptor path and hand off to W2 encoder-core; if none -> attribute software component (variants without 903/170/QP-only).
2. **P0 W2 — actual quantizer / encoder core.** Pair with W1 result. Deliverable: named real quantizer/rate-control register/path or explicit proof it is inside hardware/opaque s06-s08; safe codec-side dump plan for s06-s08 without target redirect; no guessy patches. Agents: W2 rate-control engineer + runtime-probe engineer (emulator/static verify) + off-line cryptanalysis.
3. **P0 W3 — writer auto-stop/finalization.** Trace high-bitrate (>85-90 Mbps) stop path from encode_cc/encode_ent/stream buffers/FS mbox to 64 KiB file truncation; reconcile ring 34 vs file 43 frames; find whether stop is stream-buffer overflow, FS/write timeout, or finalization abort; inspect existing evidence/ring; design minimal probe if needed. Agent: W3 recorder/writer engineer + data analyst.
4. **P0 W4 — playback.** Run controls `DSC_1700` (stock), `DSC_1701` (1984x1080 79Mbps, GOP<3MiB), `DSC_1699` (1984x1080 124.9Mbps); verify SPS/GOP with ffprobe; only after controls consider id107 test. Investigate whether playback uses variant B/decoder firmware and whether GOP-size/level/hardware limits dominate. Agents: playback trace + stream forensic.
5. **P1 W5 — card boot decision.** Lead chooses 32GB/64GB/128GB FAT32 partition vs accepting slow full-card; optional main FSInfo cave only partial; do not patch loader. Document decision and exact geometry; old 32GB card stays recovery fallback.
6. **P1 W6 — buttonless recovery.** Controlled characterization of card-insert/power/`R830` behavior with existing hook; settle why loader entered without button; no new boot hook without lead/recovery plan. Agent: loader/recovery engineer.
7. **P1 W7 — exposure anomaly.** Keep as separate queued investigation; `B100F16` clip frame 1150 overexposure; distinguish scene/AE from firmware.
8. **P2 W8 — docs/patch hygiene & archive.** Fix contradictory docs and section naming; update `ENCODER-MAP`/`ENCODER-PROGRAM` B record 8, artifact names `sec_s11/s11.asm`, stale gap/64Mbps/tiny claims; update patch DB/status; keep temp archive map current. Agent: archivist + lead.

Recommended agent allocation: one W1 tracer (ring/slice parser), one W2 encoder-core/quantizer + one runtime-probe/emulator engineer, one W3 writer/recorder + one data analyst, two W4 playback agents, one W5/W6 loader-recovery engineer (do not touch hardware), one W7 exposure analyst, archivist/doc-hygiene as shared support.

# Item 5 — Do the MAIN24 patches touch anything read on the boot / menu / card / update paths?

Read-only static study, 2026-12-26. No build, no SD-card write, no flash, no commit/push, no USB.
No file in the repo was modified or created except this one. New Java harnesses were compiled only into
`%USERPROFILE%\AppData\Local\Temp\opencode\` (`I5Gop.java`, `I5Menu.java`, `I5Loader.java`).

## 0. Tags, rules and method

- **[code]** = read directly from `tools/d3200-0104-patches.json`, `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`, or the decoded stock image `%USERPROFILE%\AppData\Local\Temp\opencode\decoded-d3200\b830104a.bin`.
- **[emulator]** = a harness run against the decoded stock image; patched bytes were changed **in emulator memory only**, never in a file.
- **[camera]** = a camera result quoted from the project docs (patch DB notes / `PATCHES.md` etc.).
- **[doc claim]** = a statement quoted from a project `.md`; **not** itself [code]/[emulator]/[camera] proof.
- **[unknown]** = not established; the entry says what would settle it.

Strict rules applied: answers are only [code]/[emulator]/[camera]; nothing is declared "safe", "not reached",
"no caller" or "proven absent". A computed call is never proof of absence. "No static reference found [code]"
means no reference was found by the method in §3.0; a computed call (base+offset, pointer table, task/vector table,
`CALL @Rn`) cannot be excluded. "Static chain found" means a chain of call sites / address constants exists;
**it does not mean the conditions along the chain are ever true** (`docs/switch-study/3-code-space-risk.md` §4 [doc claim]).

### 0.1 Address conventions verified [code]

| Item | Value | How verified |
|---|---|---|
| patch DB `patches` | 99 entries | JSON parse [code] |
| MAIN24 site count | **130** sites over 16 ids | sum of `changes[]` [code] |
| `file_idx` of every MAIN24 change | all `1` (block1) | `set(c['file_idx'])` per id [code] |
| `mem = file_offset + 0x40000` | confirmed | every one of the 130 `orig` byte strings equals the decoded image bytes at image offset `mem-0x40000 = file_offset`; **0 mismatches** [code] |
| decoded image size | `0xC7FFFE` = 13,107,198 B, i.e. mem `0x40000`-`0xCBFFFD` | `os.path.getsize` [code] |
| disassembly | 1,083,826 parsed instruction lines, 13 `Disassembly of ...` sections, format `AAAAAAAA  bytes  mnemonic` | regex parse [code] |
| ROM data big-endian | u32 words read with `>I` reproduce the task/vector/PTP tables below | [code] |

### 0.2 Established facts checked [code]

| Fact | Result |
|---|---|
| task table `0xD3468` | header words `00 4D 00 1C` = max_id 77, record size 28; task 27 record `0xD3744`, entry word `0xD3754` = `0x00100108`; task 28 word `0xD3770` = `0x001230A2`; task 29 word `0xD378C` = `0x00126E5A` [code] |
| vector word `0xDFF80` | `0x00042F78` [code] |
| pointer word `0x438DFC` | `0x00389676` [code] |
| ROM word `0x195F6C` (id 53/58 target) | `0x00296C00` [code] |
| settings descriptor table `0x304D0C` | 8 `LDI:32 #0x00304D0C,Rn` loads at `0x1B4E44`, `0x1B4E8A`, `0x1B4EE4`, `0x1B4F12`, `0x1B4F54`, `0x1B4FBC`, `0x1B4FEC`, `0x1B5016` [code]; record 4 at `0x304D4C` = `[0x9D2645A0, 0x001B001A, 0x1, 0x001B489C]` [code] |
| PTP command table `0x356968`-`0x356FE4` | 83 × 20 B; record 0 `0xFC01`→`0x206A2A`, 1 `0xFC02`→`0x206AFA`, 9 `0xFC31`→`0x207250`, 10 `0xFC32`→`0x20736A`, 25 `0xFC44`→`0x208042`, 27 `0xFC46`→`0x2081F0`, 74 `0xFE34`→`0x20ADEA` [code]; table base loaded at `0x206A18` (`LDI:32 #0x00356968,R4`) [code] |
| CRC routine `0x1A09C8` / table `0x303EA0` | `LDI:32 #0x00303EA0,R13` at `0x1A09D4`; 26 constant references to `0x1A09C8` (13 `LDI:32` + 13 call sites), incl. `CALL:D @R12` at `0x16F0AC`, `0x19635C`, `0x19636A`, `0x1974F8`, `0x197506`, `0x197574`, `0x1975AC`, `0x19830A`, `0x1983F0`, `0x198428`, `0x198454`, `0x19848E`, `0x1984D4`; `0x198262`, `0x19634A`, `0x16EFCE` are the enclosing prologues of those calls [code] |
| start-up loader `0x1977F8` / twin `0x195D5A` | only static call sites `0x100230` (from `LDI:32 #0x001977F8,R12` at `0x10022A`) and `0x206A62` (from `LDI:32 #0x00195D5A,R12` at `0x206A5C`) [code]; both load `0x296C00` at `0x1977FE` / `0x195D68` [code] |
| updater `0x197C32` | static call at `0x38967E` (from `LDI:32 #0x00197C32,R12` at `0x389678`) [code] |
| flash writer source `0x455AC4` | two static loads `LDI:32 #0x00455AC4,R1` at `0x40A0A` and `0x40A9E` (boot/kernel region) [code] |

---

## 1. (a) Complete site table — all 16 MAIN24 ids, 130 sites

"Owner" is from RET-aware prologue detection on the full disassembly (`STM1`/`ST RP,@-R15`/`ENTER`,
nearest preceding start with no intervening `RET`), or from the patch DB notes for leaf/no-prologue routines.
Sites in ranges **not** covered by any of the 13 `Disassembly of ...` sections are labelled
"ROM data (outside disassembled CODE sections)"; the detector's nominal nearest prologue for those
(`0x26DDF6`) is a section-6 artefact and is **not** reported as an owner [code]. `nB` = length of `orig`,
`ch` = number of differing bytes (patch DB `orig` vs `patch`, exact parse) [code].

### id 8 — Change 15 - minute LiveView to 3 - hour — level `Beta` — 1 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x27A352` (fo `0x23A352`) | `03 84 → 2A 30 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |

### id 24 — Uniform 64 Mbps video bitrate for every mode (replaces id 7 + id 23) — level `Beta` — 72 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x06398C` (fo `0x02398C`) | `01 6E 36 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063992` (fo `0x023992`) | `01 31 2D 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639A0` (fo `0x0239A0`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639A6` (fo `0x0239A6`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x0639B8` (fo `0x0239B8`) | `01 6E 36 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639BE` (fo `0x0239BE`) | `01 31 2D 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639CC` (fo `0x0239CC`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639D2` (fo `0x0239D2`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x0639E0` (fo `0x0239E0`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x0639E6` (fo `0x0239E6`) | `00 7A 12 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A04` (fo `0x023A04`) | `01 6E 36 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A0A` (fo `0x023A0A`) | `01 31 2D 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A18` (fo `0x023A18`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A1E` (fo `0x023A1E`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063A2C` (fo `0x023A2C`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A32` (fo `0x023A32`) | `00 7A 12 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A6A` (fo `0x023A6A`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063A70` (fo `0x023A70`) | `00 7A 12 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A7E` (fo `0x023A7E`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063A84` (fo `0x023A84`) | `00 4C 4B 40 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063A96` (fo `0x023A96`) | `01 6E 36 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063A9C` (fo `0x023A9C`) | `01 31 2D 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063AAA` (fo `0x023AAA`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063AB0` (fo `0x023AB0`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063AC2` (fo `0x023AC2`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063AC8` (fo `0x023AC8`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063AD6` (fo `0x023AD6`) | `00 7A 12 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063ADC` (fo `0x023ADC`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063AEA` (fo `0x023AEA`) | `00 89 54 40 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063AF0` (fo `0x023AF0`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B0E` (fo `0x023B0E`) | `01 6E 36 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063B14` (fo `0x023B14`) | `01 31 2D 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063B22` (fo `0x023B22`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063B28` (fo `0x023B28`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B3A` (fo `0x023B3A`) | `00 B7 1B 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063B40` (fo `0x023B40`) | `00 98 96 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B4E` (fo `0x023B4E`) | `00 7A 12 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063B54` (fo `0x023B54`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B62` (fo `0x023B62`) | `00 89 54 40 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B68` (fo `0x023B68`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063B9C` (fo `0x023B9C`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063BA2` (fo `0x023BA2`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063BBC` (fo `0x023BBC`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063BC2` (fo `0x023BC2`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063BE0` (fo `0x023BE0`) | `00 4C 4B 40 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063BE6` (fo `0x023BE6`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063BEE` (fo `0x023BEE`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063BF4` (fo `0x023BF4`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063BFC` (fo `0x023BFC`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C02` (fo `0x023C02`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063C0E` (fo `0x023C0E`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C14` (fo `0x023C14`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063C24` (fo `0x023C24`) | `00 4C 4B 40 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C2A` (fo `0x023C2A`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063C32` (fo `0x023C32`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C38` (fo `0x023C38`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C40` (fo `0x023C40`) | `00 5B 8D 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C46` (fo `0x023C46`) | `00 3D 09 00 → 03 D0 90 00 (4B, 3 ch)` | 0x063940 (prologue) |
| `0x063C64` (fo `0x023C64`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C6A` (fo `0x023C6A`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C76` (fo `0x023C76`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C7C` (fo `0x023C7C`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C88` (fo `0x023C88`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C8E` (fo `0x023C8E`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063C9A` (fo `0x023C9A`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CA0` (fo `0x023CA0`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CAC` (fo `0x023CAC`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CB2` (fo `0x023CB2`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CBE` (fo `0x023CBE`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CC4` (fo `0x023CC4`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CD0` (fo `0x023CD0`) | `00 2D C6 C0 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |
| `0x063CD6` (fo `0x023CD6`) | `00 1E 84 80 → 03 D0 90 00 (4B, 4 ch)` | 0x063940 (prologue) |

### id 40 — NEF lossless: set the lossless flag itself (all consumers follow) — level `Camera-Confirmed` — 18 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x20B770` (fo `0x1CB770`) | `C0 18 → C0 28 (2B, 1 ch)` | 0x20B714 (prologue) |
| `0x20B7C6` (fo `0x1CB7C6`) | `C0 18 → C0 28 (2B, 1 ch)` | 0x20B714 (prologue) |
| `0x20B826` (fo `0x1CB826`) | `C0 18 → C0 28 (2B, 1 ch)` | 0x20B714 (prologue) |
| `0x20B7E2` (fo `0x1CB7E2`) | `C0 14 → C0 04 (2B, 1 ch)` | 0x20B714 (prologue) |
| `0x20B842` (fo `0x1CB842`) | `C0 14 → C0 04 (2B, 1 ch)` | 0x20B714 (prologue) |
| `0x208284` (fo `0x1C8284`) | `80 70 → 80 F0 (2B, 1 ch)` | 0x2081F0 (prologue) |
| `0x20829A` (fo `0x1C829A`) | `80 70 → 80 F0 (2B, 1 ch)` | 0x2081F0 (prologue) |
| `0x2082A8` (fo `0x1C82A8`) | `C0 00 → C0 20 (2B, 1 ch)` | 0x2081F0 (prologue) |
| `0x1B2110` (fo `0x172110`) | `C1 BD → C1 4D (2B, 1 ch)` | leaf/no-prologue routine, nearest static CALL target 0x1B20FA |
| `0x235246` (fo `0x1F5246`) | `C0 20 → C0 30 (2B, 1 ch)` | 0x2351FE (prologue) |
| `0x15F4EA` (fo `0x11F4EA`) | `C0 40 → C0 30 (2B, 1 ch)` | leaf/no-prologue routine (no static CALL target found) |
| `0x15F600` (fo `0x11F600`) | `00 29 4B 60 → 00 29 4D FE (4B, 2 ch)` | 0x15F592 (prologue) |
| `0x15F606` (fo `0x11F606`) | `02 70 → 00 2E (2B, 2 ch)` | 0x15F592 (prologue) |
| `0x15F614` (fo `0x11F614`) | `00 29 48 F0 → 00 29 4D D0 (4B, 2 ch)` | 0x15F592 (prologue) |
| `0x15F61A` (fo `0x11F61A`) | `02 70 → 00 2E (2B, 2 ch)` | 0x15F592 (prologue) |
| `0x15F636` (fo `0x11F636`) | `02 70 → 00 2E (2B, 2 ch)` | 0x15F592 (prologue) |
| `0x1863F0` (fo `0x1463F0`) | `C0 14 → C0 04 (2B, 1 ch)` | 0x186370 (prologue) |
| `0x186418` (fo `0x146418`) | `C0 14 → C0 04 (2B, 1 ch)` | 0x186370 (prologue) |

### id 53 — DIAGNOSTIC: live view and video read the sensor settings from the firmware file, not the stored copy — level `Diagnostic` — 2 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x1259F8` (fo `0x0E59F8`) | `9F 88 9D 9E 42 94 → 9F 88 00 19 5F 6C (6B, 4 ch)` | 0x1259E2 (prologue) |
| `0x125C50` (fo `0x0E5C50`) | `9F 88 9D 9E 42 94 → 9F 88 00 19 5F 6C (6B, 4 ch)` | 0x125C32 (prologue) |

### id 54 — 1:1 stage 1: 1080p reads every sensor row (columns unchanged, picture stretched tall) — level `Experimental` — 2 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x2976F5` (fo `0x2576F5`) | `C0 → 80 (1B, 1 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2976FE` (fo `0x2576FE`) | `5C 8D E7 → 65 A8 85 (3B, 3 ch)` | ROM data (outside disassembled CODE sections) |

### id 56 — 1:1 stage 2a-2: 1080p sensor register 0x1F bit 0 set (0xF8 -> 0xF9) — level `Experimental` — 1 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x29770A` (fo `0x25770A`) | `1F → 9F (1B, 1 ch)` | ROM data (outside disassembled CODE sections) |

### id 57 — 1:1 stage 2c: 24 fps timing for full-width rows (row time, frame length, exposure table, chip 2) — level `Experimental` — 11 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x297861` (fo `0x257861`) | `2B 60 → F3 20 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2978C1` (fo `0x2578C1`) | `BA E0 → F3 20 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x297921` (fo `0x257921`) | `2B 60 → F3 20 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x298891` (fo `0x258891`) | `C7 8C → 75 4C (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x298A4D` (fo `0x258A4D`) | `03 8C → 75 4C (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x298C09` (fo `0x258C09`) | `C7 8C → 75 4C (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x299AAC` (fo `0x259AAC`) | `20 73 60 00 20 73 60 00 … → 20 93 20 00 20 93 20 00 … (964B, 389 ch)` | ROM data (outside disassembled CODE sections) |
| `0x299E70` (fo `0x259E70`) | `20 EA E0 00 20 EA E0 00 … → 20 93 20 00 20 93 20 00 … (964B, 397 ch)` | ROM data (outside disassembled CODE sections) |
| `0x29A234` (fo `0x25A234`) | `20 73 60 00 20 73 60 00 … → 20 93 20 00 20 93 20 00 … (964B, 389 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A141C` (fo `0x26141C`) | `31 20 08 52 → 31 20 0C 91 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A143C` (fo `0x26143C`) | `32 E2 00 00 → 32 E3 10 00 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |

### id 58 — 1:1 stage 2c: exposure and chip 2 routines read the settings from the firmware file — level `Experimental` — 3 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x124B36` (fo `0x0E4B36`) | `9F 88 9D 9E 42 94 → 9F 88 00 19 5F 6C (6B, 4 ch)` | 0x124B30 (prologue) |
| `0x12620C` (fo `0x0E620C`) | `9F 88 9D 9E 42 94 → 9F 88 00 19 5F 6C (6B, 4 ch)` | 0x126206 (prologue) |
| `0x1260C6` (fo `0x0E60C6`) | `9F 89 9D 9E 42 94 → 9F 89 00 19 5F 6C (6B, 4 ch)` | 0x1260C0 (prologue) |

### id 59 — 1:1 stage 2d: anti-flicker exposure table for the 24 fps full-width timing — level `Experimental` — 3 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x2A0C10` (fo `0x260C10`) | `20 4C A0 00 20 F1 C0 00 … → 20 95 C0 00 20 41 40 00 … (32B, 11 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A0C30` (fo `0x260C30`) | `20 59 A0 00 20 6B C0 00 … → 20 15 C0 00 20 81 40 00 … (32B, 11 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A0C50` (fo `0x260C50`) | `20 4C A0 00 20 F1 C0 00 … → 20 95 C0 00 20 41 40 00 … (32B, 11 ch)` | ROM data (outside disassembled CODE sections) |

### id 60 — 1:1 stage 2d: menu choices 1080p 30 and 1080p 25 record at 24 fps — level `Experimental` — 4 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x39B142` (fo `0x35B142`) | `C1 E4 → C1 84 (2B, 1 ch)` | 0x39B0E6 (prologue) |
| `0x39B284` (fo `0x35B284`) | `C1 94 → C1 84 (2B, 1 ch)` | 0x39B0E6 (prologue) |
| `0x429954` (fo `0x3E9954`) | `C1 E4 → C1 84 (2B, 1 ch)` | 0x4298F8 (prologue) |
| `0x429A96` (fo `0x3E9A96`) | `C1 94 → C1 84 (2B, 1 ch)` | 0x4298F8 (prologue) |

### id 61 — 1:1 stage 2e: autofocus start time for the 24 fps full-width timing (partial fix) — level `Experimental` — 1 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x31E3C8` (fo `0x2DE3C8`) | `00 00 C5 CB 00 00 C5 CB … → 00 00 A9 E4 00 00 A9 E4 … (1252B, 891 ch)` | ROM data (outside disassembled CODE sections) |

### id 68 — 1:1 stage 3, part 1: sensor chip 2 sends 2012 column pairs in 1080p instead of 1006 — level `Experimental` — 6 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x2A2308` (fo `0x262308`) | `08 13 EE 00 → 08 17 DC 00 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A2314` (fo `0x262314`) | `09 A1 83 F0 → 09 A1 87 DE (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A231C` (fo `0x26231C`) | `09 C3 EE 00 → 09 C7 DC 00 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A2380` (fo `0x262380`) | `28 00 11 F7 → 28 00 13 EE (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A2388` (fo `0x262388`) | `2E 84 08 00 → 2E 87 F6 00 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x2A239C` (fo `0x26239C`) | `08 64 08 00 → 08 67 F6 00 (4B, 2 ch)` | ROM data (outside disassembled CODE sections) |

### id 70 — 1:1 stage 3, part 3: incoming row length 4064 instead of 2048 (live view, 720p and 1080p) — level `Experimental` — 1 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x1DBB86` (fo `0x19BB86`) | `08 00 → 0F E0 (2B, 2 ch)` | 0x1DB6F2 (prologue) |

### id 90 — 1:1 centred (1080p): picture stage horizontal start (table +A) 2014 instead of 10 — level `Camera-Confirmed` — 2 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x35ECF2` (fo `0x31ECF2`) | `00 0A → 07 DE (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x35ED5E` (fo `0x31ED5E`) | `00 0A → 07 DE (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |

### id 93 — 1:1 centred (1080p): exposure grid starts at column 2051 instead of 47 (exact shift) — level `Experimental` — 2 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x310380` (fo `0x2D0380`) | `00 2F → 08 03 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |
| `0x3103DA` (fo `0x2D03DA`) | `00 2F → 08 03 (2B, 2 ch)` | ROM data (outside disassembled CODE sections) |

### id 96 — 720p 60: 15 frames per group instead of 30, so a 64 Mbps group fits the 3 MB playback buffer — level `Camera-Confirmed` — 1 site(s)

| mem (=file_offset+0x40000) | orig → patch (short) | enclosing function owner |
|---|---|---|
| `0x063D1A` (fo `0x023D1A`) | `C1 E4 → C0 F4 (2B, 2 ch)` | leaf/no-prologue routine, nearest static CALL target 0x063D02 |


---

## 2. (b) Classification against the four contexts, using only static call-chain evidence

### 2.0 The reader roots and the graph [code]

Roots used for each context (chosen from the established proven readers in the task context and
`docs/switch-study/3-code-space-risk.md` §4, `docs/FIRMWARE-FULL-MAP.md` §§8–10):

| Context | Proven reader roots / exact call sites |
|---|---|
| **boot / start-up** | task 27 `0x100108` (entry word `0xD3754`), `0x100230` → loader `0x1977F8`; loader `0x1977FE` `LDI:32 #0x296C00,R10`; copy-request calls at `0x197846`, `0x19786A`, `0x1978CA`, `0x1978EA` to `0x243D8C`; twin loader `0x195D5A` (`0x195D68`) called at `0x206A62`; boot kernel copy `0x40994`-`0x409B6`; CRC callers `0x19634A`, `0x16EFCE`; vector word `0xDFF80`=`0x42F78`; task table `0xD3468` |
| **menu** | descriptor accessors `0x1B4E2A` (get), `0x1B4E82` (commit), `0x1B4F02` (set); settings service `0x194DDA`/`0x195952`; capture-mode builder `0x1C3A74`; thunk chain `0x1B4800`-`0x1B4C42`; visibility gate `0x357710` read at `0x212ECE` |
| **card** | SD driver `0x164DEC`-`0x16C75C`, FAT/boot-sector `0x16C75C`-`0x16E500`, `0x1674BA`, `0x16DCBE`, CRC caller `0x16EFCE` [doc claim from `FIRMWARE-FULL-MAP.md` §10, cross-checked against disassembly] |
| **update** | updater `0x197C32`-`0x199FFF`; `0x198262`, `0x19830A`; pointer word `0x438DFC`=`0x389676`; flash-writer programming step `0x4565EC`-`0x4565FA`; flash writer source `0x455AC4` |

Graph method [code]: parse all 1,083,826 instruction lines; resolve direct `CALL`/`CALL:D`/`JMP`/branch
targets, plus `CALL @R12`/`CALL:D @R12` targets from the disassembler's `; 0xXXXXXX` comment, plus every
`LDI:32`/`LDI:20` immediate; map each to its enclosing function (9,940 prologue starts + 5,676 leaf call
targets = 15,616 boundaries); 147,764 function-level edges. Also scan **every even offset** of the decoded
image for 32-bit big-endian words equal to a patch-owner function or a patch address. No computed address is
resolved. Forward reachability from each root set (depth ≤ 12) and reverse caller chains (depth ≤ 10) were
computed. This is the whole of the "static chain" evidence below.

### 2.1 Per-id classification

| id | sites | boot | menu | card | update |
|---|---|---|---|---|---|
| 8 | 1 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 24 | 72 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 40 | 18 | no static reference found [code] | **static chain found for 1 site** (`0x1B2110`) [code] | no static reference found [code] | no static reference found [code] |
| 53 | 2 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 54 | 2 | **static chain found** [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 56 | 1 | **static chain found** [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 57 | 11 | **static chain found** [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 58 | 3 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 59 | 3 | **static chain found** [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 60 | 4 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 61 | 1 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 68 | 6 | **static chain found** [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 70 | 1 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 90 | 2 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 93 | 2 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |
| 96 | 1 | no static reference found [code] | no static reference found [code] | no static reference found [code] | no static reference found [code] |

**"static chain from a proven boot/start-up reader found [code]"** — exact reader/call sites, applies to the
**23** sites with `0x296C00 ≤ mem < 0x2AF2F0` (ids 54, 56, 57, 59, 68; exact addresses in §3):

```
task table 0xD3468 (max_id 0x4D=77, rec 0x1C=28)
  -> task 27 record 0xD3744, entry word 0xD3754 = 0x00100108
  -> CALL @R12 at 0x100230  (LDI:32 #0x001977F8,R12 at 0x10022A)
  -> start-up loader 0x1977F8
       LDI:32 #0x00296C00,R10 at 0x1977FE      (base of the default settings copy)
       LDI:20 #0x186EC,R13      at 0x19781C      (stored-copy "ENDM" offset)
       CALL:D/CALL @R12 -> 0x243D8C  at 0x1978CA / 0x1978EA  (default-copy path)
            R5(src)=0x296C00 / 0x297200, R6(len)=0x600 / 0x180F0,
            R4(dst)=0x9D979D64 / 0x9D97A364, R7(cb)=0x197C22
```
`R5` for the `0x1978CA` call is set in its delay slot `0x1978CC` (`MOV R10,R5`, R10=`0x296C00`),
`R5`+`0x600` at `0x1978D4`/`0x1978D8` gives `0x297200` for `0x1978EA` [code]; the emulator prints
`R5=0` at the `0x1978CA` breakpoint because the delay slot has not yet executed [emulator] (§6.3).
0x296C00 + 0x600 + 0x180F0 = 0x296C00 + 0x186F0 = **0x2AF2F0** [code]. The copy-request routine
`0x243D8C` writes a transfer descriptor (`ST R11,@(0x4,R4)` at `0x243DA2`, `ST R8,@(0x8,R4)` at
`0x243DA6`, `ST R10,@(0xC,R4)` at `0x243DAA`, `ST R9,@(0x10,R4)` at `0x243DAE`) [code]. Emulator
confirmation of both branches: §6.3 [emulator].
Twin chain [code]: PTP record 0 (`0x356968`, opcode `0xFC01`) → handler `0x206A2A` →
`CALL @R12` at `0x206A62` (from `LDI:32 #0x00195D5A,R12` at `0x206A5C`) → `0x195D5A` →
`LDI:32 #0x00296C00,R10` at `0x195D68`.

**Conditions along this chain are not proven** [unknown]: at `0x19782C`/`0x19788C` the loader tests for
`0x454E444D` ("ENDM") at `0xD40000+0x186EC` / `0xD60000+0x186EC`; when it is present the loader requests
`0xD40000` / `0xD40600` instead of the ROM default copy [code] + [emulator] (§6.3). What would settle it on
the camera: a read of the stored-copy marker, not permitted here (no USB, no camera).

**"static chain from a proven menu reader found [code]"** — exact reader/call sites, applies to **1** site,
id 40 `0x1B2110` (`C1 BD → C1 4D`):

```
settings descriptor commit accessor 0x1B4E82
  LDI:32 #0x00304D0C,R4  at 0x1B4E8A ; LD @(0xC,R4),R0 at 0x1B4EA6 ; CALL @R0 at 0x1B4EA8
  -> record 4 at 0x304D4C, thunk word 0x304D58 = 0x001B489C
  -> thunk 0x1B489C: LDI:32 #0x001B20FA,R12 at 0x1B489E ; CALL @R12 at 0x1B48A4
  -> leaf routine 0x1B20FA containing site 0x1B2110
```
`CALL @R0` is a computed call whose value comes from a ROM table; the table value is static [code].
Whether record 4's thunk is ever selected on a given start-up/menu run: [unknown]. Would settle it:
breakpoint/branch-condition trace of `0x1B4EA8` with the record index known, or a camera trace.

**"no static reference found [code]"** applies to the remaining **106** sites against all four contexts
(130 − 23 boot-chain − 1 menu-chain). Explicitly: no forward chain from any of the four root sets reaches
their enclosing functions, and no even-offset 32-bit ROM word or `LDI` constant resolving to their patched
address was found from those roots. **A computed call cannot be excluded** [code] — the graph does not
resolve `CALL @Rn` where `Rn` comes from a computed base, `JMP @R12` from a jump table whose index is
computed, task/vector-table dispatches, or the µITRON syscall/event dispatcher `0x1A1F42` with its
runtime-registered RAM table `0x9D31EBFC` [code]. Computed calls are not proof of absence.

**Additional context outside the four (USB/PTP), relevant to §5** [code]: static chains **were** found to
8 id-40 sites and to the functions id 53/58 patch:
- `0x356B94` (PTP record 27, opcode `0xFC46`) = `0x2081F0`, the owner of id 40's `0x208284`, `0x20829A`, `0x2082A8`; table base `0x356968` read at `0x206A18`.
- `0x20B714` (the gate holding id 40's `0x20B770`, `0x20B7C6`, `0x20B826`, `0x20B7E2`, `0x20B842`) has 66 static data-word references, incl. `CALL:D @R12` at `0x206A44` (FC01 handler `0x206A2A`), `0x206B14` (FC02 handler `0x206AFA`), `0x20726A` (FC31 handler `0x207250`), `0x207384` (FC32 handler `0x20736A`).
- `0x195D5A` (settings reload) is called at `0x206A62` from the `0xFC01` handler.
- Boot kernel copy `0x40994`-`0x409B6` (`LDI:32 #0x127B8,R13` at `0x40994`, src `0x436A94` at `0x4099E`, dst `0x9D313838` at `0x409A4`) covers `0x436A94`-`0x44924C`; the ROM words `0x437FC4`, `0x437FF4` (= `0x39B0E6`) and `0x43C134`, `0x43C164` (= `0x4298F8`) hold pointers to id 60's owner functions and lie inside that copied block [code]. **No patch site byte lies inside `0x436A94`-`0x44924C`** [code] (§3).

---

## 3. (c) Specific checks — exact addresses inside / outside each range [code]

"INSIDE" = at least one of the 130 `file_offset+0x40000` site addresses lies in the range. All ranges are
mem addresses. `fo` = `mem − 0x40000`. Where a range is a **window** chosen for this check rather than a
proven structure boundary (the list/geometry/gate windows below), the window endpoints are stated exactly as
used for the membership test [code].

| Range | INSIDE sites (exact) | OUTSIDE |
|---|---|---|
| settings default copy `0x296C00`-`0x2AF2F0` (`0x186F0` B, id 57/72-style timing data) | **23**: id 54 `0x2976F5`,`0x2976FE`; id 56 `0x29770A`; id 57 `0x297861`,`0x2978C1`,`0x297921`,`0x298891`,`0x298A4D`,`0x298C09`,`0x299AAC`,`0x299E70`,`0x29A234`,`0x2A141C`,`0x2A143C`; id 59 `0x2A0C10`,`0x2A0C30`,`0x2A0C50`; id 68 `0x2A2308`,`0x2A2314`,`0x2A231C`,`0x2A2380`,`0x2A2388`,`0x2A239C` | the other 107 sites; e.g. id 61 `0x31E3C8`, id 90 `0x35ECF2`/`0x35ED5E`, id 93 `0x310380`/`0x3103DA`, id 8 `0x27A352` |
| sensor/capture lists (chip 1 page-1 list, code 8) `0x2976E0`-`0x297760` (`B+0x6E0+8*0x80`) | id 54 `0x2976F5`,`0x2976FE`; id 56 `0x29770A` | all others |
| frame length `B+0xC60` `0x297860`-`0x297A00` | id 57 `0x297861`,`0x2978C1`,`0x297921` | all others |
| row time `B+0x1C90` `0x298890`-`0x298E00` | id 57 `0x298891`,`0x298A4D`,`0x298C09` | all others |
| exposure `B+0x2360+i*0x3C4`, i=3,4,5 (`0x299AAC`-`0x29A5F8`) | id 57 `0x299AAC`,`0x299E70`,`0x29A234` (3 × 964 B) | all others |
| anti-flicker `B+0x9FB0`, entries 3-5 (`0x2A0C10`-`0x2A0C70`) | id 59 `0x2A0C10`,`0x2A0C30`,`0x2A0C50` (3 × 32 B) | all others |
| chip 2 timing `0x2A1410`-`0x2A1480` | id 57 `0x2A141C`,`0x2A143C` | all others |
| chip 2 geometry `0x2A2308`-`0x2A23A0` | id 68 `0x2A2308`,`0x2A2314`,`0x2A231C`,`0x2A2380`,`0x2A2388`,`0x2A239C` | all others |
| settings descriptor table `0x304D0C`-`0x304D0C+97*16 = 0x30531C` | **none** | all 130 sites. Nearest: id 93 `0x310380`, id 61 `0x31E3C8` |
| PTP command table `0x356968`-`0x356FE4` | **none** | all 130 sites. Nearest: id 90 `0x35ECF2`/`0x35ED5E` |
| PTP handler area `0x208000`-`0x208FFF` (id 40) | id 40 `0x208284`,`0x20829A`,`0x2082A8` | all others (id 40's other 5 sites are in `0x20B7xx`, §2.1) |
| PTP gate `0x20B714`-`0x20B860` (id 40) | id 40 `0x20B770`,`0x20B7C6`,`0x20B826`,`0x20B7E2`,`0x20B842` | all others |
| menu/UI immediate area `0x39B000`-`0x39BFFF` (id 60) | id 60 `0x39B142` (`C1 E4→C1 84`), `0x39B284` (`C1 94→C1 84`) | all others |
| menu/UI immediate area `0x429000`-`0x429FFF` (id 60) | id 60 `0x429954` (`C1 E4→C1 84`), `0x429A96` (`C1 94→C1 84`) | all others |
| bitrate function `0x63940`-`0x63D00` (id 24) | **all 72 id-24 sites**, `0x06398C`-`0x063CD6`, 4-byte `LDI:32` immediates `9F 89/9F 88` preserved (opcode/reg unchanged); owner `0x63940` prologue at `0x063940` `8FF0`/`0x063942` `1781`/`0x063944` `0F06` | all 58 other sites; nearest: id 96 `0x63D1A` |
| GOP-length getter `0x63D02`-`0x63D32` (id 96) | id 96 `0x063D1A` (`C1 E4 → C0 F4`, = `LDI:8 #0x1E,R4 → #0x0F,R4`) | all 129 others. Jump table `0xCFC84` (8 u32 words) read at `0x63D08` |
| codec setup `0x87CBA`-`0x89F9E` | **none** | all 130 sites; nearest below id 96 `0x63D1A`, nearest above id 58 `0x124B36` |
| start-up loader `0x1977F8` / twin `0x195D5A` | **none** | all 130 sites |
| updater `0x197C32`-`0x199FFF` | **none** | all 130 sites |
| flash writer `0x455AC4` | **none** | all 130 sites |
| CRC routine `0x1A09C8`-`0x1A09F0`; CRC table `0x303EA0`-`0x3040A0` | **none** | all 130 sites |
| task table `0xD3468`-`0xD3CD8`; vector table `0xDFC00`-`0xDFFFE`; vector word `0xDFF80` | **none** | all 130 sites |
| resident `0xE0000`-`0xFFFFF` | **none** (min site `0x06398C`; max site `0x429A96`) | all 130 sites |
| boot-copied UI block `0x436A94`-`0x44924C` | **none** | all 130 sites |

Static data-word references found to patch-owner functions [code] (base+offset readers, not one of the four
proven roots): `0x31D51C` (focus-time table, id 61) loaded at `0x1D4E64`, `0x1D5C50`; `0x35ECE8`
(picture-stage table, id 90) loaded at `0x52BDA`, `0x52EC2`, `0x532E8`; `0x310306` (metering grid, id 93)
loaded at `0x1CF964`, `0x1D340C`, `0x1DB74C`; `0x1DB6F2` (id 70's owner) referenced by words at `0x1D670C`,
`0x1D6DA8`, `0x1D84DC`, `0x1D8812`; `0x1259E2`/`0x125C32` (id 53) by `0x123568`/`0x124276`;
`0x124B30` (id 58) by `0x125ADC`, `0x125BBC`, `0x125BD0`, `0x125D04`; `0x126206` by `0x124280`; `0x1260C0` by `0x124478`, `0x1244C6`;
`0x63940`/`0x63D02` (ids 24/96) by `0x64256`/`0x64D50`/`0x6617C`/`0x6C9AC` and
`0x64A66`/`0x6CB80`. Whether any of these effects occurs at power-on, menu open, card handling or update:
[unknown]; would settle it: a full branch-condition trace of each chain (or camera trace), not done here.

The data each CRC call covers: [unknown] (`docs/switch-study/3-code-space-risk.md` §5 [doc claim]); would
settle it: trace `R4`/`R5` at each of the 13 CRC call sites.

---

## 4. (d) Address collisions with proven boot/menu/card/update readers

**23 address collisions found [code]** — all on the **boot / start-up** path. The start-up loader's
default-copy transfer covers `0x296C00`-`0x2AF2F0`; the 23 patched sites below lie inside it, so those
very bytes are among the bytes the proven boot reader requests:

| id | exact patched addresses |
|---|---|
| 54 | `0x2976F5` (1 B), `0x2976FE` (3 B) |
| 56 | `0x29770A` |
| 57 | `0x297861`, `0x2978C1`, `0x297921`, `0x298891`, `0x298A4D`, `0x298C09`, `0x299AAC` (+964 B), `0x299E70` (+964 B), `0x29A234` (+964 B), `0x2A141C`, `0x2A143C` |
| 59 | `0x2A0C10`, `0x2A0C30`, `0x2A0C50` (32 B each) |
| 68 | `0x2A2308`, `0x2A2314`, `0x2A231C`, `0x2A2380`, `0x2A2388`, `0x2A239C` |

Exact reader/call site: `0x1977FE` (`LDI:32 #0x296C00,R10`), `0x1978CA`/`0x1978EA`
(`CALL`/`CALL:D @R12` → `0x243D8C`), reached from `0x100230` in task 27; twin `0x195D68`,
`CALL @R12` at `0x206A62` [code]. [emulator] §6.3 shows the request with `R5=0x297200`, `R6=0x180F0`
covers `0x297200`-`0x2AF2F0`, and that with `ENDM` set the loader requests `0xD40000`/`0xD40600`
instead. [emulator] §6.3 also shows the CPU in the harness does **not** itself read the byte at
`0x2976FE` (the transfer is a descriptor written to `0x243D8C`, i.e. DMA); patching that byte in memory
left the request arguments unchanged.

Menu collision found [code]: **1**, id 40 `0x1B2110`, via the descriptor commit accessor chain in §2.1
(chain to the *function*, whose instruction stream contains the patched immediate; the immediate itself is
an instruction byte executed in that function).

Card and update collisions: **no address collision found among the traced readers [code]**. This is **not**
proof of absence: computed calls, DMA ranges and the data each CRC call covers were not resolved [unknown].

---

## 5. (e) USB-safety constraint on ids ≥ 53

Quoted [doc claim] from `docs/HANDOVER-TO-OPENCODE.md` §3:
> "USB: never connect while a build with ids 53 or higher (except 94, 95) is installed; some USB commands write flash. Use only `tools/usb-read/UsbRead.exe` (sends `FC01`, `FE34`, `FC02` only). Ask before each read."

Quoted [doc claim] from `docs/BRICK-SAFETY.md` §6 and its correction:
> "**Unplug USB first** — the Update button is hidden while USB is connected."
> "**Correction 2026-12-26:** no camera record or code address was found for 'the Update button is hidden while USB is connected'. Not proven. The rule stays: unplug USB first."

Quoted [doc claim] from `docs/BRICK-SAFETY.md`, correction at end ("This applies to code changes and also to data values read [at start-up]"):
> "So if a flash leaves the main program unable to start as far as the menu, **assume the camera cannot be recovered without hardware tools**. This applies to code changes and also to data values read during start-up, the menu, the card driver or the updater."

Quoted [doc claim] from `docs/SENSOR-COPY-TEST.md`, test 1 risks:
> "The firmware can write its active settings to flash permanently (`0x19600C`, `0x195F62`). The only callers found are two USB command handlers. Command `0xFC32` is confirmed for the first; the number for the second was not traced."

Of the 16 MAIN24 ids, **13** are ≥ 53 (54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, plus 53
itself) [code]; none is 94/95 [code].

Static evidence behind the "some USB commands write flash" clause [code]:
- PTP record 10 `0x356A30` = opcode `0xFC32`, handler word `0x356A40` = `0x20736A`; inside it
  `CALL @R12` at `0x2073FA` (from `LDI:32 #0x0019600C,R12` at `0x2073F4`) → `0x19600C`.
- PTP record 9 `0x356A1C` = opcode `0xFC31`, handler word `0x356A2C` = `0x207250`; inside it
  `CALL @R12` at `0x2072E0` (from `LDI:32 #0x00195F62,R12` at `0x2072DA`) → `0x195F62`.
  This resolves the "number for the second was not traced" item of `SENSOR-COPY-TEST.md` to `0xFC31` [code].
- Both handlers call the gate `0x20B714` first (`0x20726A`, `0x207384`), the same function id 40 patches [code].

**[unknown] about it:**
- Whether USB was ever connected with a MAIN24 build installed, and what happened: [unknown] (no camera/USB record quoted in the docs for this). Would settle it: a camera test record, forbidden here.
- Whether any of the other 81 PTP commands writes settings to flash: [unknown]; only `0xFC32`/`0xFC31` were traced here. Would settle it: full handler-by-handler walk of the 83-entry table.
- The camera-observed effect behind "Update button is hidden while USB is connected": [unknown] per the BRICK-SAFETY correction itself. Would settle it: a camera record or a code address proving the gate.
- Whether a USB-written stored settings copy changes which bytes the start-up loader reads on this camera: [unknown]; §6.3 [emulator] only shows the two branches given explicit `ENDM` values.
- Recovery of a main program that cannot reach the menu: [unknown]/not proven [doc claim]; the quote above is the project convention.

---

## 6. (f) Emulator results and limits

All three harnesses were compiled into `%USERPROFILE%\AppData\Local\Temp\opencode\` and run against the
**decoded stock image** `b830104a.bin`; patched bytes were written to `DebuggableMemory` only. No image file
was written or modified.

### 6.1 `I5Gop.java` — id 96, GOP-length getter `0x63D02` [emulator]

Entered at `0x63D02`, R4 = 0..7, breakpoint at `0x63D32` (`RET`). Stock: R4(in)=1 → R4(out)=30 (`0x1E`).
With the exact id-96 bytes `C0 F4` stored in memory at `0x63D1A` (site `0x63D1A`, `C1 E4 → C0 F4`):
R4(in)=1 → R4(out)=15 (`0x0F`); the other 7 inputs unchanged (12, 15, 15, 12, 24, 12, 12).
**Proves** which instruction bytes the function reads and that the patch changes the returned value for
input 1. It does **not** prove when the function is called on the camera, nor which input the recorder uses.

### 6.2 `I5Menu.java` — id 60, menu immediate `0x39B142` [emulator]

Entered at `0x39B130` with `0x11D074`, `0x11D0C4`, `0x41C36E` stubbed to `RET`, breakpoint at `0x39B144`.
Stock `C1 E4`: R4 = 30 (`0x1E`). With the id-60 bytes `C1 84` in memory at `0x39B142`: R4 = 24 (`0x18`).
**Proves** the immediate at `0x39B142` is read and its patched value is 24. Limits: the called routines were
stubbed, so no menu-state/message behaviour is shown; the harness does not run the kernel, tasks or interrupts.

### 6.3 `I5Loader.java` — start-up loader `0x1977F8` [emulator]

Entered at `0x1977F8`, breakpoints at the six transfer-request call sites, `0x243D8C`/`0x26C1A0`/`0x1A1F3C`
stubbed to `RET`.

```
endm=0 (no "ENDM" at 0xD40000+0x186EC):
  call 0x1978CA: R4(dst)=0x9D979D64 R5(src)=0x00000000 R6(len)=0x000600 R7(cb)=0x197C22
  call 0x1978EA: R4(dst)=0x9D97A364 R5(src)=0x00297200 R6(len)=0x0180F0 R7(cb)=0x197C22
endm=1 ("ENDM" present):
  call 0x197846: R4(dst)=0x9D979D64 R5(src)=0x00D40000 R6(len)=0x000600 R7(cb)=0x197C22
  call 0x19786A: R4(dst)=0x9D97A364 R5(src)=0x00D40600 R6(len)=0x0180F0 R7(cb)=0x197C22
endm=0 with 0x2976FE patched in memory to 0x70:
  identical request arguments to the endm=0 run; byte@0x2976FE read back as 0x70
```
Note the `CALL:D` at `0x1978CA` has its argument set in the delay slot `0x1978CC` (`MOV R10,R5`),
so R5 printed at that breakpoint is not the final argument; the `0x1978EA` request arguments are final [code].
**Proves** the loader issues a request covering `0x297200`-`0x2AF2F0` from the ROM default copy on the
no-`ENDM` branch, and from `0xD40000`/`0xD40600` on the `ENDM` branch. It does **not** prove the bytes are
copied: `0x243D8C` only writes a transfer descriptor [code], so the actual copy is DMA/hardware.

### 6.4 Emulator limits [code] + [emulator]

- The harnesses do not run the µITRON kernel, task table, interrupts, sensor, encoder, real flash, SD card or USB; `INT #0x40` is not executed (existing harnesses NOP it) [doc claim from `FIRMWARE-FULL-MAP.md` §8, consistent with the harness code].
- Boot/power-on behaviour and whether the menu/card/update paths are ever reached cannot be proven by these harnesses [unknown]. Would settle it: a harness with kernel + task table + real DMA, plus camera observation.
- All patched bytes were in emulator memory; no flashable/built image was produced [emulator].

---

## 7. (g) Explicit unknowns + traces

| # | Unknown [unknown] | What would settle it (trace/test) |
|---|---|---|
| 1 | Whether the stored settings copy (`ENDM` at `0xD40000+0x186EC` or `0xD60000+0x186EC`) exists on this camera, i.e. whether the boot chain actually reads the 23 patched default-copy bytes | camera read of `0xD586EC`/`0xD786EC` (`FE34` service read); or a boot trace with the flash contents known. Not permitted here (no USB/camera). |
| 2 | Whether the 23 default-copy bytes are read by the **card** or **update** paths as well | trace the data ranges of CRC calls `0x19830A`, `0x19635C`, `0x16F0AC` (R4/R5), and any updater/card driver DMA descriptors. |
| 3 | The identity/extent of "card code" (`switch-study/3-code-space-risk.md` §4.2: "Card code was not identified or traced" [doc claim]); the SD/FAT ranges in `FIRMWARE-FULL-MAP.md` §10 are named but no chain to a MAIN24 site was found | full call-chain trace from `0x164DEC`-`0x16E500` including computed calls/mailbox dispatch. |
| 4 | Which of the 130 sites are reached through computed calls (`CALL @Rn` with computed base, jump tables, task/vector tables, event dispatcher `0x1A1F42` / RAM table `0x9D31EBFC`) | symbolic/data-flow trace of index computations; the emulator cannot run the kernel. |
| 5 | Conditions along every static chain above (branch conditions, task wake events, mode/rate selectors) | branch-condition trace of each chain; `switch-study/3-code-space-risk.md` §4.1 describes the USB-memory-read experiment for task 28 (forbidden here, and forbidden on ids ≥ 53). |
| 6 | Byte coverage of the runtime CRC-16 routine `0x1A09C8` (table `0x303EA0`) | trace R4/R5 at all 13 call sites; `docs/switch-study/3-code-space-risk.md` §5 says "The data each call covers was not traced" [doc claim]. |
| 7 | Whether anything checks the program in flash at runtime | [unknown] per `switch-study/3-code-space-risk.md` §5; needs a runtime trace. |
| 8 | Resident code in `0xE0000`-`0xFFFFF` (update file leaves it blank, main code calls into it) — whether it can load firmware from the card | [unknown] per BRICK-SAFETY correction; the code is not in the image, so no static/emulator answer is possible here. |
| 9 | Recovery from a main program that cannot reach the Update menu | [unknown]/not proven [doc claim]; would need a camera recovery test, which is a brick risk. |
| 10 | Whether USB commands other than `0xFC31`/`0xFC32` write settings to flash, and camera effect of "Update button hidden while USB connected" | handler walk of all 83 PTP records; camera record. |
| 11 | Whether the `0x1B4EA8` `CALL @R0` ever selects descriptor record 4 (thunk `0x1B489C` → `0x1B20FA`) at start-up or on a menu action | breakpoint/condition trace on the record index; camera trace. |
| 12 | Which input R4 the recorder actually passes to the GOP getter `0x63D02` | trace callers `0x63FDE`, `0x641AA`, `0x64A6A`, `0x6CB84`; §6.1 [emulator] only enumerates all 8 inputs. |
| 13 | Whether the boot-copied UI block's pointer words (`0x437FC4`/`0x437FF4`/`0x43C134`/`0x43C164`) are ever dereferenced on the boot/menu path | trace of the BFT/display-tree table consumer; `UI-MENU.md` §3 says the exact 1.04 `Menu`/`MenuEl`/BFT base is not pinned [doc claim]. |
| 14 | Disassembler coverage: 29 of the 130 sites are ROM data outside the 13 `CODE:16` sections; their byte-level reading is only inferred from static base+length constants | a data-flow/trace of each consumer routine, or a camera/USB watchpoint (forbidden here). |

---

## Summary

**[code]** MAIN24 = 16 ids, **130** sites, all `file_idx=1`; `mem = file_offset + 0x40000`, and all 130
`orig` strings match the decoded stock image exactly (0 mismatches). 101 sites are inside disassembled code
sections, 29 are ROM data. **[code]** Ranges with patch bytes **inside**: settings default copy
`0x296C00`-`0x2AF2F0` (23 sites: ids 54/56/57/59/68), sensor/frame/row/exposure/anti-flicker/chip-2 lists,
bitrate function `0x63940` (72 sites, id 24), GOP getter `0x63D1A` (id 96), PTP handler `0x208284`/`0x20829A`/
`0x2082A8` and gate `0x20B714` (8 sites, id 40), menu immediates `0x39B142`/`0x39B284`/`0x429954`/`0x429A96`
(id 60). **[code]** Ranges with **no** patch byte inside: settings descriptor table `0x304D0C`, PTP command
table `0x356968`-`0x356FE4`, codec setup `0x87CBA`/`0x89F9E`, start-up loaders `0x1977F8`/`0x195D5A`,
updater `0x197C32`-`0x199FFF`, flash writer `0x455AC4`, CRC routine/table, task/vector tables, resident
`0xE0000`-`0xFFFFF`, boot-copied UI block `0x436A94`-`0x44924C`.

**[code]** 23 address collisions with a proven boot reader: task 27 word `0xD3754` → `0x100230` →
loader `0x1977F8` → `0x1977FE`/`0x1978CA`/`0x1978EA` covers the 23 bytes. **[code]** 1 menu collision:
id 40 `0x1B2110` via descriptor record 4 (`0x304D58`=`0x1B489C`) → `0x1B20FA`. No card/update collision
among traced readers; **not proof of absence** — computed calls and CRC/DMA coverage unresolved. **[code]**
USB chains exist to 8 id-40 sites and to `0x195D5A`; `0xFC32`→`0x19600C`, `0xFC31`→`0x195F62`.
**[emulator]** GOP getter returns 30→15 for input 1; menu immediate 30→24; loader requests `0x297200`+`0x180F0`
(no `ENDM`) or `0xD40600`+`0x180F0` (`ENDM`). **[doc claim]** "This applies to code changes and also to
data values read during start-up, the menu, the card driver or the updater"; USB must stay unplugged for
ids ≥ 53 (except 94/95). **[unknown]** chain conditions, computed calls, CRC/DMA coverage, resident code,
card-chain identity, and recovery — each with a settling trace listed in §7.

# Symbol-map transfer: 1.01 → 1.04 (2026-12-26)

Purpose: name the D3200 1.04 firmware using the two symbol maps already in the
repo, which had never been used. Sources:

| File | Symbols | Body |
|---|---|---|
| `tools/nikon-firmware-tools/Java/Emulator/conf/b830101a.dfr.txt` | **1,548** | D3200 firmware **1.01** |
| `tools/nikon-firmware-tools/Java/Emulator/conf/b640101b.dfr.txt` | **8,217** | D5100 firmware 1.01 |

Only the **1.01 D3200** map is transferred here (same product, adjacent
version). The D5100 map is a different product and is **not** transferred.

**Method / evidence:** every claim is `[code]` — read from the decoded 1.04 image
`b830104a.bin` or the full disassembly `d3200-b1-full.asm`. No patch, build,
flash, USB, SD or git operations. This is documentation only.

---

## 0. Drift verdict (the crucial question)

| Region | Transfer | Proof |
|---|---|---|
| **Kernel / syscall layer** `0x40000–0x70000` | **EXACT — no drift** | All 58 `sys_*` names sit at the exact 1.04 syscall-table handler addresses (`0x41F14`=`sys_sig_sem`, `0x4209C`=`sys_set_flg`, `0x42136`=`sys_clr_flg`). 57/72 kernel-region symbols are FR prologues at the same address `[code]` |
| **Settings RAM** `0x9D263xxx`/`0x9D264xxx` | **EXACT — no drift** | 64/96 descriptor RAM addresses have an exact `txSetNN` label; 92/96 within ±2 bytes `[code]` |
| **PTP / service-command code** `0x200000–0x210000` | **DRIFTED by `+0x172A` (5930 B), clean constant** | Prologue rate at delta +`0x172A` = **97/100** vs 6/100 at delta 0; **all 83** 1.04 PTP command-table handlers = 1.01 `ptpFunctionXXXX` address + `0x172A` `[code]` |
| **App / BFT menu code** `0x100000–0x440000` | **DRIFTED by `+0x12B8` (4792 B)**, piecewise | 33/37 BFT handler pointers in the 1.04 ROM table `0x437478` = 1.01 symbol + `0x12B8`; the 1.04 code at those pointers has real `STM1`/`ST RP`/`ENTER` prologues `[code]` |
| Rest of app code | **drift is NOT one constant** | Prologue rate at delta +`0x12B8` is 219/1381 (16%) vs 89/1381 (6%) at delta 0; 1375/1381 symbols find *some* prologue within ±0x2000, with multiple residual deltas (e.g. −8192). So `+0x12B8` is valid for the **BFT menu region**, not globally `[code]` |

**Rule:** a 1.01 name may be attached to 1.04 only when (a) the 1.04 address is
an instruction boundary **and** has a prologue, or (b) it is a RAM/settings
label, or (c) it is a syscall-table handler (exact). Otherwise `[unknown]`.

---

## 1. The complete kernel syscall API — all 176 entries named `[code]`

Table `0x40B54`–`0x40CB3` = 176 × u16 signed offsets from base `0x40CB4`;
command = `0x50 + index` (commands are **negative bytes**, e.g. `0xC9` = −55).
**All 176 entries resolve to a named handler** from the 1.01 map (many commands
share the two stub handlers). This closes the "command meanings unknown" item in
`FIRMWARE-FULL-MAP.md` §8 and upgrades `KERNEL-MAP.md`'s `[inference]` name
mapping to `[code]`.

**58 distinct named services** (cmd → handler → µITRON name):

| cmd | handler | name | cmd | handler | name |
|---|---|---|---|---|---|
| `0x54` | `0x4242A` | `sys_trcv_msg` | `0x55` | `0x41FCC` | `sys_twai_sem` |
| `0x56` | `0x4223E` | `sys_twai_flg` | `0x59` | `0x429FC` | `sys_tget_blf` |
| `0x71` | `0x42724` | `sys_rel_blk` | `0x73` | `0x42530` | `sys_get_blk` |
| `0x74` | `0x428E2` | `sys_ref_mpl` | `0x94` | `0x423DC` | `sys_prcv_msg` |
| `0x95` | `0x41F98` | `sys_preq_sem` | `0x96` | `0x421E6` | `sys_pol_flg` |
| `0x98` | `0x42624` | `sys_pget_blk` | `0x99` | `0x429B8` | `sys_pget_blf` |
| `0xA2` | `0x41648` | `sys_act_cyc` | `0xA4` | `0x416AE` | `sys_ref_cyc` |
| `0xA5` | `0x417BE` | `sys_ref_alm` | `0xA6` | `0x415CA` | `sys_def_cyc` |
| `0xA7` | `0x41730` | `sys_def_alm` | `0xAB` | `0x4156E` | `sys_dly_tsk` |
| `0xAC` | `0x41550` | `sys_get_tim` | `0xAD` | `0x41532` | `sys_set_tim` |
| `0xB1` | `0x42A9E` | `sys_rel_blf` | `0xB3` | `0x4295C` | `sys_get_blf` |
| `0xB4` | `0x42B6C` | `sys_ref_mpf` | `0xBC` | `0x42BF8` | `sys_ref_ilm` |
| `0xBD` | `0x42BD0` | `sys_chg_ilm` | `0xC1` | `0x42332` | `sys_snd_msg` |
| `0xC3` | `0x4238C` | `sys_rcv_msg` | `0xC4` | `0x424AC` | `sys_ref_mbx` |
| `0xC9` | `0x41F14` | `sys_sig_sem` | `0xCB` | `0x41F56` | `sys_wai_sem` |
| `0xCC` | `0x42052` | `sys_ref_sem` | `0xD0` | `0x4209C` | `sys_set_flg` |
| `0xD1` | `0x42136` | `sys_clr_flg` | `0xD2` | `0x4215E` | `sys_wai_flg` |
| `0xD4` | `0x422FC` | `sys_ref_flg` | `0xD8` | `0x41AB8` | `sys_can_wup` |
| `0xD9` | `0x41A56` | `sys_wup_tsk` | `0xDA` | `0x4199C` | `sys_slp_tsk` |
| `0xDB` | `0x419D2` | `sys_tslp_tsk` | `0xDC` | `0x4193C` | `sys_frsm_tsk` |
| `0xDD` | `0x418B4` | `sys_rsm_tsk` | `0xDF` | `0x41830` | `sys_sus_tsk` |
| `0xE1` | `0x41D9E` | `sys_rel_wai` | `0xE2` | `0x41C92` | `sys_dis_dsp` |
| `0xE3` | `0x41CB4` | `sys_ena_dsp` | `0xE4` | `0x41D38` | `sys_rot_rdq` |
| `0xE5` | `0x41CD0` | `sys_chg_pri` | `0xE7` | `0x41BF4` | `sys_ter_tsk` |
| `0xE8` | `0x41E20` | `sys_get_tid` | `0xE9` | `0x41B1C` | `sys_sta_tsk` |
| `0xEB` | `0x41B9A` | `sys_ext_tsk` | `0xEC` | `0x41E40` | `sys_ref_tsk` |
| `0xF0` | `0x42C1C` | `sys_get_ver` | `0xF4` | `0x42C58` | `sys_ref_sys` |
| `0xF8` | `0x42BA8` | `sys_loc_cpu` | `0xF9` | `0x42BBC` | `sys_unl_cpu` |

The other **118 entries** point to one of two stubs:
`sys_unsupported_function` `0x40CB4` or `sys_reserved_function` `0x40CB8`
`[code]`. Names in the config carry `(R4`/`(R5`/`(R12` argument suffixes; those
are stripped above.

**Consequence:** the earlier "8 decoded syscalls" figure is now **all 176**.
This also confirms the two-mechanism correction in `FIRMWARE-FULL-MAP.md` §8:
`0x1ADB30`/`0x1AD78C` are `sig_sem`/`set_flg` plumbing, not event-bus events.

---

## 2. Settings RAM labels — `txSetNN` `[code]`

93 `txSetNN` labels in the settings RAM (`0x01`–`0x5F`, missing `0x1D` and
`0x4D`), 64 of them at exact descriptor RAM addresses, 92/96 descriptor items
within ±2 bytes. **The `txSetNN` suffix is NOT the descriptor item id** (only
74/92 agree); it is an independent numbering of the settings blocks. Exact
examples: id 13→`txSet0C` at `0x9D26448A`; id 15→`txSet0F` at `0x9D263968`;
id 16→`txSet10` at `0x9D263964`; id 17→`txSet11` at `0x9D263910`.

Known anchor labels (from `FIRMWARE-FULL-MAP.md` §9):
id 1 `txSet01` `0x9D2645D4`, id 3 `txSet03` `0x9D2645BB` (image quality),
id 5 `txSet05` `0x9D264542`, id 6 `txSet06` `0x9D2644FF`,
**id 7 `txSet07` `0x9D2644D9` (the 38-B movie window-config block)**,
id 90 `txSet5B` `0x9D263B3A`, id 93 `txSet5D` `0x9D26398E`.
`0x9D264599` (lossless flag, id 40 patch) sits near `txSet04`/`txSet06`.

**Value:** stable names for 93 of the 97 settings blocks, usable across 1.01 and
1.04. This closes most of the "meaning of the ~85 unnamed item ids" unknown —
the blocks are now *named*, though their semantic content (what each setting
*means*) is still `[unknown]` for most.

---

## 3. BFT / menu handler names, shifted `[code]`

BFT records at ROM `0x437478` (`0x30` B each, 12 words) hold handler pointers.
Applying the verified `-0x12B8` to a 1.04 pointer gives its 1.01 name. All
**12/12 records** get at least one named handler. Sample (rec → names):

| rec | named handlers (1.01 names, at 1.04 addr − `0x12B8`) |
|---|---|
| 0 | `BFT0_s0`, `BFT0_s1`, `BFTxx_s4_36EDA6`, `BFTxx_s5_36EC92`, `BFTxx_s6_36F40E` |
| 1 | `BFT1_s0`, `BFTxx_s1_36EE0C`, `BFT1_s2`, … |
| 2 | `BFTxx_s1_36E7B2`, `BFT2_s2`, `BFT2_s7`, … |
| 4 | `BFT4_s0`, `BFTxx_s1_373286`, `BFT4_s2`, `BFT4_s3`, … |
| 7 | `BFT7_s0`, `BFT7_s2`, `BFT7_s3`, … |
| 9 | `BFT9_s0`, `BFT9_s2`, … |
| 10 | `BFT10_s2`, `BFT10_s8`, … |
| 11 | `BFT11_s1`, `BFTxx_s2_36EC2E`, … |

The shared handlers `BFTxx_s4_36EDA6` (1.04 `0x37005E`),
`BFTxx_s5_36EC92` (1.04 `0x36FF4A`) and `BFTxx_s6_36F40E` (1.04 `0x3706C6`)
appear in nearly every record. **`0x3706C6` is the UI key-event dispatcher**
from `INPUT-CONTROLS-MAP.md` — now with a name (`BFTxx_s6_36F40E`) and a
confirmed prologue `[code]`.

**Caveat:** 997 `BFT` symbols exist in the 1.01 map; only 33 handler pointers
in the 12 records were checked against the shift. The remaining names are
**not** transferred until each address is verified `[unknown]`.

---

## 3b. All 83 PTP service commands named `[code]`

The 1.04 PTP command table `0x356968`–`0x356FE4` (83 × 20 B: opcode, check,
flag, two handlers) is fully classified by the 1.01 `ptpFunctionXXXX` names
shifted `+0x172A`, and **34/83 get a semantic name** from the D5100
`ptp_OC_*` map (same codebase family, used only as a name dictionary — no
D5100 address transfer).

| op | 1.04 handler | 1.01 name | meaning (D5100 dict) |
|---|---|---|---|
| `0xFC01` | `0x206A2A` | `ptpFunctionFC01` | enter service mode (`KNOWLEDGE-MAP.md` §15) |
| `0xFC02` | `0x206AFA` | `ptpFunctionFC02` | exit service mode |
| `0xFE01`–`FE05` | `0x206C0C`…`0x207010` | `ptpFunctionFE01`…`FE05` | FirmBVersion / CameraModel / Q_OS_Ver / B_OS_Ver / x_xx_Ver |
| `0xFD31` / `FE31` | `0x20715C` / `0x2071C8` | `ptpFunctionFD31` / `FE31` | write / read ram_struc_161 |
| `0xFC32` | `0x20736A` | `ptpFunctionFC32` | **writes settings to flash — NEVER send** (`REPLY-TO-HY4.md`) |
| `0xFDC1` / `FEC1` / `FCC1` | `0x2074CC` / `0x207536` / `0x207622` | `ptpFunctionFDC1` / `FEC1` / `FCC1` | Write / Read / Flash Personality |
| `0xFC44` / `FC46` | `0x208042` / `0x2081F0` | `ptpFunctionFC44` / `FC46` | NEF_oversized / NEFcomp_raw |
| `0xFE42` | `0x207F04` | `ptpFunctionFE42` | getTemps |
| `0xFD63` / `FE63` | `0x2090FA` / `0x2091C2` | `ptpFunctionFD63` / `FE63` | Write / Dump LensData |
| `0xFD80` | `0x209306` | `ptpFunctionFD80` | restore_settings |
| `0xFC81` | `0x2093E8` | `ptpFunctionFC81` | set_Lanuage (sic) |
| `0xFE91` | `0x209618` | `ptpFunctionFE91` | button_test |
| `0xFC96` | `0x20993E` | `ptpFunctionFC96` | SetDateTime |
| `0xFDB1` / `FEB1` | `0x20A518` / `0x20A5AA` | `ptpFunctionFDB1` / `FEB1` | NOP / dump_SETx — the **`0x356680` access-map walkers** from `FIRMWARE-FULL-MAP.md` §10c |
| `0xFDB2` / `FEB2` | `0x20A768` / `0x20A922` | `ptpFunctionFDB2` / `FEB2` | write_set1F / dump_set20 |
| `0xFDE1` | `0x20AA0C` | `ptpFunctionFDE1` | Movie_StartStop |
| `0xFE34` | `0x20ADEA` | `ptpFunctionFE34` | **DumpMem (read memory)** — the only command `UsbRead.exe` uses to read |
| `0xFD34`/`FD35`/`FE35`/`FC35` | `0x20ADAA`/`0x20AF4E`/`0x20AFB8`/`0x20B022` | `ptpFunctionFD34`… | — |

Remaining 49 have `ptpFunctionXXXX` names but no D5100 semantic hint
`[unknown]`. **The `check` handler (word 3) is a separate permission gate** —
e.g. `0x20B714` service-mode gate at `KNOWLEDGE-MAP.md` §15 (138 call sites)
`[code]`; it does not follow the `+0x172A` shift (0/83 exact), so those gates
are still `[unknown]`.

**This closes** the "75 unclassified PTP service commands" open item.

## 3c. D5100 → 1.04 code-similarity transfer `[code]`

The D5100 decoded image `decoded-d5100/b640101b.bin` and full disassembly
`d5100-b1.asm` are also present. Since the two products share the FR/Milbeaut
codebase but have **different addresses**, the 8,217-name D5100 map was
transferred by **exact code-body matching**, not address shift:

- Method: index every 16-byte window of the 1.04 decoded image at 2-byte
  granularity (4,074,303 distinct windows); for each D5100 symbol, take the
  16 bytes at its address (mem − `0x40000`, same base for both products) and
  look for an exact match with ≤3 candidates. Skip signatures with <5 distinct
  bytes.
- Result: **1,144 exact matches / 934 distinct names**. **99% (1,137)** land on
  a 1.04 instruction boundary; **757 (66%)** have a 1.04 FR prologue
  (`STM0/STM1`/`ST RP`/`ENTER`), giving **579 prologue-confirmed distinct
  names**. Complete list: `docs/D5100-SYMBOL-TRANSFER.tsv` (757 rows).

Confirmed names by family: EXIF/tags 105, movie/MP4 62, tasks 56, SD/FAT/FS
46, kernel 41, menu/BFT 16, PTP 10, other 243.

**High-value examples** (D5100 name → 1.04 address) `[code]`:
`movie_decode()` → `0x06ECC0`; `CalcMovieRecLimit` → `0x063F9A`;
`movieEncoder_create_fixed_atoms` → `0x066856`; `Tsk38MovieMbox` →
`0x06D982`; `movie_play_ExecuteAction` → `0x05EA1A`;
`movie_record_ExecuteAction` → `0x05FCBE`; `mp4_OpenFile` → `0x07B826`;
`mp4_GetMovieInformation` → `0x077066`; `SD_Host_GO_IDLE_STATE` →
`0x166564`; `SD_Host_send_CMD` → `0x1674BA`; `FAT32_formatCard` →
`0x16DCBE`; `FAT_delete` → `0x25A4C8`; `ExFAT_checkBootsector` →
`0x25744C`; `EncodeJPEG_byTsk06` → `0x18611C`.

**Caveats** `[code]` / `[unknown]`: some names match several 1.04 addresses
(identical small function bodies, e.g. `SD_Driver_OnBread` → `0x1AF922` and
`0x1AFAA2`) — those are ambiguous and marked as such in the TSV by multiple
rows. Names without a prologue on the 1.04 side are **not** included. The
~7,283 D5100 symbols with no exact body match remain `[unknown]` — they may be
D5100-specific, drifted, or compiled differently.

**Value:** names the movie/MP4/SD/FAT/EXIF subsystems at real 1.04 addresses,
turning hundreds of anonymous functions into identified code. Combined with
§1–3b, the total named function surface goes from 308 embedded-string names to
**308 + 579 prologue-confirmed D5100 + 58 syscalls + 83 PTP + 93 txSet + 33
BFT ≈ 1,150 named locations** (overlapping sets; not a simple sum).

## 3d. Boot-driven watchpoint attempt `[emulator]`

`WatchProof` `BOOT`/`BOOT2`/`BOOT3` tried to run from reset `0x40000` with a
watch on `0x9D31EBFC`–`0x9D31EDAC` to catch the event-table filler. Boot is
blocked by **hardware-status poll loops** the emulator cannot satisfy without
peripherals: `0x40404` polls `0x40071018`/`0x40171018` for bit `0x8000`;
`0x405D6` polls `0x40072018`/`0x40172018`; `0x1E15E2` polls `+0x3018` of
`0x40070000`/`0x40170000` bases. Crafting the first two sets of bits let boot
reach `0x1E15E2` (400,000 steps), but **0 event-table accesses** were seen
`[emulator]`. So the filler is **not reached** in this partial boot; who fills
`0x9D31EBFC` remains `[unknown]`. A full peripheral model or a longer,
interrupt-driven run would be needed. (Related runtime area: `0x9D31EEA8`/`
0x9D31EEA4` is used as a spin/flag word by `0x62524`–`0x626EA` `[code]`.)

## 4. What is still NOT transferred `[unknown]`

- ~~The 8,217-symbol D5100 map~~ **PARTIALLY TRANSFERRED** (§3c): 579
  prologue-confirmed names via exact 16-byte code-body matching, in
  `D5100-SYMBOL-TRANSFER.tsv`. The other ~7,283 remain `[unknown]`.
- The ~1,300 `1.01` app-band symbols outside the verified `+0x12B8` menu region
  — drift is piecewise, so each needs its own prologue check.
- All `rootMenu`/`ME`/`MN`/`ptp` names beyond the handful checked.
- The semantic meaning of the `txSetNN` blocks (names ≠ meaning).
- The `BFT` record→menu-label mapping: names now exist, but which record is
  which menu item still needs the `Menu/MenuEl` array base, which remains
  `[unknown]` in `FIRMWARE-FULL-MAP.md` §9.

---

## 5. Reproduce

```
# symbol extraction (regex over the .dfr.txt)
-s 0x<addr>=<name>
# syscall table: 176 u16 BE signed offsets from 0x40CB4, at file 0x40B54-0x40000
# descriptor table: 97 x 16 B at file 0x304D0C-0x40000
# BFT handler table: 0x30 B/record at file 0x437478-0x40000
```

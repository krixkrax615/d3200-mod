# 3 — Playback acceptance, decoder geometry, and 3 MB limits for a larger saved file

**Bottom line [code]:** stock playback does **not** accept an arbitrary H.264 resolution. `0x6FAB8` requires exact `tkhd` width/height presets and returns `0xFF` on any other pair. A 1984×1080 saved file therefore needs playback changes before patches 101/102's 6-frame GOP acceptance is even reached. The smallest coherent candidate located is 1984×1080 (coded 1984×1088), with 23 active value-immediate sites and no pitch-mask change. Its camera/hardware result is **[unknown]**.

## Sources / method

- **[code]** Read `docs/WIDER-STUDY.md`, all six `docs/wider-study/` studies, `PLAYBACK-FIX-DESIGN.md`, `FIX-64MBPS-PLAYBACK.md`, `PLAYBACK-CODEC-MAP.md`, `PLAYBACK-DEEP-DIVE.md`, `PLAYBACK-CHAIN-TRACED.md`, `PLAYBACK-1080-GROUP6.md`, `KNOWLEDGE-MAP.md`, and `RESIDENT-CODE.md`. Where `wider-study/2-stage-limits.md` says no width/height limit was proven, this study adds the previously untraced `0x6FB5C` gate and its `tkhd` provenance.
- **[code]** Traced `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`; checked bytes in decoded stock `decoded-d3200\b830104a.bin` and PLAY6B `firmware/recovery/PLAY6B-main-program.bin` (supplied MD5 `89a20ba54b7c09633a3052df96dcaa0b`). `mem = file_offset + 0x40000`; instruction/table bytes below are big-endian. All stock instructions in the candidate tables were matched against PLAY6B; no mismatch was found.
- **[code]** Checked candidate changed-byte intersections against ids 24, 66, 98, 100, 101, 102 in `tools/d3200-0104-patches.json`, jump-table file `0x517300–0x517363`, and the `preflash.py` protected memory ranges. Computed calls remain possible; a static reference census is never treated as proof of absence.
- **[camera]** Only quoted existing observations are used: PLAY6B `DSC_1605`, 62.4 Mbps, 6-frame groups, largest 2,465,832 B, plays with sound; a pre-PLAY6B 12-frame clip with largest group 4,230,089 B does not play. The quoted stock region-2 snapshot is also identified where used.
- **[unknown]** No new emulator or camera run was needed for the explicit whitelist result. No firmware was built or written, no SD/USB/flash/commit/push occurred, and no existing file was modified. Hardware, codec-microcode, player, and camera acceptance of every proposed size remains **[unknown]**.

## (a) Playback validation path and every relevant size/format check

### A.1 Play action → open → MOV probe → validation → decoder

**[code]** The play-side wrapper loads `0x6F4CE` at `0x62314` and calls it at `0x6231A`. `0x6F4CE` performs this sequence:

1. `0x6F4FE` → `0x6F780`: layout/codec support init (`0x6E464`, `0x69A20`, `0x66546`).
2. `0x6F500` → `0x6F7A0`: clears playback/file structures, including `0x9D291AB8` and `0x9D290924`.
3. `0x6F502` → `0x6F858`: initializes the four `0x3E0`-byte GOP descriptors and picture queues.
4. `0x6F528` → `0x6F986`: opens and probes the MOV, reads metadata/sample tables and Nikon `udta`.
5. `0x6F54A` → `0x6FAB8`: validates timescales, **image size**, GOP length, and audio timing.
6. Only after success: `0x6F56A` → `0x6FDD0`, `0x6F572` → `0x72A58`, and `0x6F57A` → `0x6FDFA` (codec setup), then `0x6F5B6` → `0x6FE4A`/`0x6FF30`.

**[code]** `0x6F986` calls `0x66F36` (file open), `0x67080` (MOV/track/sample information), `0x678AE` (chunk information), `0x679B8` (`udta` size), `0x679FA` (`udta` read), and `0x6AC7E` (Nikon/self-made check). `0x66F36` uses `0x7B826` and `0x775D4`; errors include `ERROR## decode: not nikon file` at `0x6F9A4`. `0x67080` calls `0x77066`, corroborated in the existing notes as `mp4_GetMovieInformation`.

**[doc claim]** The existing UI chain names `movie_play_ExecuteAction` `0x5EA1A`, movie-ctl tasks `0x69290`/`0x692D8`/`0x69320`, and decode tasks `0x71574`/`0x71A18`/`0x71C90`. **[code]** The reader/submit/result path is `0x70986`/`0x70A36`/`0x70BD8` → `0x7185A` → `0x6A74E` → `0x89DBE`/`0x892CE`/`0x89660`, then `0x71A18` → `0x89E54`.

**[unknown]** File-listing and thumbnail acceptance is not proven by this decode-start chain. `0x74820`, `0x74960`, and `0x74F7E` compare against 1920/1280 to select layout constants, but the inspected branches do not reject a mismatch and their thumbnail role/callers were not established. Settle by tracing the gallery/action caller into `0x6231A`, separately probing thumbnail generation, and testing list versus select versus play on a valid off-card MOV; a listing observation alone does not prove decoder acceptance.

### A.2 MOV, `avcC`, SPS/PPS, and metadata checks

| Check | Exact code and consequence | Tag |
|---|---|---|
| File type / Nikon identity | `0x66F36` open path; `0x6F9A4` logs `not nikon file`; `0x6FA9A` logs `not self make file` when the `0x6AC7E` result is 2/3. Return is `0xFF`, before codec setup. | [code] |
| Track count | `0x67122–0x67140`: more than 2 tracks logs `track count over 2` and returns `0xFF`. | [code] |
| Track handler/sample description | `0x67206–0x67256` checks handler type; `0x67294–0x672A0` requires sample-description count 1. Errors return `0xFF`. | [code] |
| Video sample description | `0x6732E–0x67334` tests type 7; `0x6742E–0x67440` handles types 4/5; `0x7894E` compares FourCCs including `avc1` at `0x78AFE`. | [code] |
| `udta` atom size | `0x679B8` obtains file-layer field `+0x28` through `0x7D704`; `0x6FA22–0x6FA32` requires nonzero and `<= 0x400000` (4,194,304 B), else `get udta atom error (atom size)` and `0xFF`. This is not the whole-MOV size. | [code] |
| `avcC` structure | `0x68B48`: `0x68B56–0x68B64` requires byte 4 low two bits = 3; `0x68B6A–0x68B78` requires byte 5 low five bits `<=1`; `0x68B7C–0x68B94` reads the 16-bit SPS length and advances to PPS; `0x68BA2–0x68BC8` reads PPS length and requires exact total length. | [code] |
| SPS/PPS buffers | `0x6736A–0x673A2` stores lengths/offsets at file-info `+B8/+C0` and `+B4/+BC`; `0x673B8` and `0x673D6` copy the parameter-set bytes. | [code] |
| SPS/PPS attach | `0x71292` copies both parameter sets onto the loaded stream; `0x71334–0x71346` requires exact consumption and otherwise logs `decode_read: sps/pps attach error` and returns `0xFF`. | [code] |
| Media timescale | `0x67542–0x675C0` accepts only the listed timescales; `0x6FACE–0x6FAF0` requires `>=100`; `0x6FB26–0x6FB5A` requires nonzero time increment/total increment. | [code] |
| Sample/chunk counts | `0x67600–0x6761E` requires sample count `>=12`; `0x67620–0x67644` caps it at `0x0C000000`; `0x676B0–0x676CE` requires chunk count `>=2`. These are file-wide counts, not a per-frame size test. | [code] |
| GOP length | `0x6FC62–0x6FC9A` uses file-info `+D8`; PLAY6B has `0x6FC6A A5A0` (`length−6`), `0x6FC6C C19C` (range 25), `0x6FC74 9F8C00557300`, and accepts 6/12/15/24/30 through the relocated table. | [code] |

**[code] Important SPS distinction:** `0x68B48` parses the `avcC` record envelope and lengths, not SPS Exp-Golomb fields. The traced CPU path does not read `pic_width_in_mbs_minus1`, `pic_height_in_map_units_minus1`, cropping, or `level_idc` from the SPS. **[unknown]** The codec hardware/microcode (`0xB1400–0xCD224`) may parse them; settle with a codec manual or a controlled MOV pair in which `tkhd` and SPS dimensions differ, while tracing codec registers/results. Computed calls and hardware parsing are not excluded.

### A.3 The decisive resolution whitelist

**[code]** `0x674DA–0x674F2` passes file-info `+C4` and `+C8` to `0x77FA8`. That routine calls `0x84E78`; `0x84E9A–0x84EAA` reads `tkhd` structure offsets `0x80` and `0x84` into those two outputs. `0x6FB64`, `0x6FB72`, and their siblings use `LSR2 #0`, which shifts right 16 (`FrInstructionSet.java:262–270`), so the comparisons are on integer `tkhd` dimensions.

| Accepted pair | Width compare | Height compare | Mode stored at `0x6FBDC` to `[0x9D290934]` | Tag |
|---|---|---|---|---|
| 1920×1080 | `0x6FB60` `#0x780`; `0x6FB66` | `0x6FB6E` `#0x438`; `0x6FB74` | 0 | [code] |
| 1280×720 | `0x6FB7A` `#0x500`; `0x6FB7E` | `0x6FB86` `#0x2D0`; `0x6FB8C` | 1 | [code] |
| 640×424 | `0x6FB92` `#0x280`; `0x6FB96` | `0x6FB9E` `#0x1A8`; `0x6FBA4` | 2 | [code] |
| 320×216 | `0x6FBAA` `#0x140`; `0x6FBAE` | `0x6FBB6` `#0xD8`; `0x6FBBA` | 3 | [code] |

**[code]** Any other pair reaches `0x6FBC2`: logger argument `0xD2940` = `ERROR## decode: not support image size`, then `0x6FBD0` sets `R4=0xFF` and returns through `0x6FDC8`. Caller `0x6F54C–0x6F566` closes the file and returns `0xFF`; it does not call `0x6FDFA`, `0x70986`, `0x6FC62`, or the 3 MB checks. There is no write to exit word `0x9D29096C` on this resolution-reject path. Logger `0x197C28` is an empty stub (`0x197C28–0x197C30`), so the ROM error string is not evidence of a visible message.

**Answer [code]:** saved width 1920 and height 1080 **are explicitly required for mode 0 in stock playback**, from `tkhd`, before GOP or stream-size validation. Arbitrary H.264 resolution is not accepted by this CPU gate. Whether a different CPU path, computed caller, or the hardware decoder could bypass it is **[unknown]**; no such path was found in the traced play action.

## (b) Decoder setup, pitch/stride, and buffers for candidate saved sizes

### B.1 Mode propagation and the 19 pitch-setter references

**[code]** `0x6FDFA` sets `R4=1`, loads `R5=[0x9D290934]`, and calls `0x69ED2` at `0x6FE0E`. Its playback branch is `0x69F6C`; it calls `0x87CBA` at `0x6A026`. For modes 0/1/2/3, the mapped codec class is respectively 0/1/4/5 (`0x69F6E–0x69F86`). With the playback arguments, `0x882F4` goes to `0x88510`, then `0x88646`; the mode-dependent mirror-bank writes are:

| Mode | Full-frame size write | Luma-size write | Pitch write | Tag |
|---|---|---|---|---|
| 0 | `0x8867A`: `0x2FD000` → `0x8AC5A` (`0x50014908`) | `0x88688`: `0x1FE000` → `0x8AC46` (`0x50014904`) | `0x88696` passes `0x780`; call `0x886A0` → `0x8AC6E` (`0x5001490C`) | [code] |
| 1 | `0x886AE`: `0x154000` | `0x886BC`: `0xE1000` | `0x886C8` `0x500`; call `0x886D2` | [code] |
| 2 | `0x886E4`: `0x70800` | `0x886F0`: `0x4B000` | `0x886F8` `0x280`; call `0x88702` | [code] |
| 3 | `0x8870C`: `0x70800` | `0x88714`: `0x4B000` | `0x88720` `0x280`; call `0x8872A` | [code] |

**[code]** None of the 19 static calls to first-bank setter `0x8A974` (`0x5001410C`) executes on this proven `0x6FDFA → 0x69ED2 → 0x87CBA` playback branch. The playback-sized calls are to mirror setter `0x8AC6E` at `0x8869A`, `0x886CC`, `0x886FC`, and `0x88724`. The separate playback stream-window setup does use first-bank registers: `0x888AC–0x888C4` writes base `[0x9D325EF0]&0x3FFFFFFF` to `0x50014158` and `0x600000` to `0x5001415C`; the recording branch uses `0x50014958/95C` at `0x888CE–0x888E6`. **[unknown]** Computed/runtime calls outside this trace are not excluded, and the unit/field semantics of the `0x600000` window remain unproven.

**[code]** The 1984 pitch fits the existing software mask: `0x8AC76` preserves `~0x7FF`, `0x8AC7E` masks the argument with `0x7FF`, and getter `0x8AC92` also masks `0x7FF`. A 2240 pitch does not fit. **[unknown]** Hardware pitch/stride meaning, field width, accepted alignment, and codec behavior are not established by these software instructions.

### B.2 Other fixed geometry consumers on the playback path

| Consumer | Stock mode-0 role | Exact sites | Tag |
|---|---|---|---|
| `0x6F080`, called by wrapper `0x6215E` | Returns visible 1920×1080, coded 1920×1088, and base/end pointers; coded product is computed at `0x6F0F6`. | `0x6F0AA`, `0x6F0AE`, `0x6F0B2`, `0x6F0B6` | [code] |
| `0x72950`, called with `[0x9D290934]` at `0x6F6EC–0x6F706` | Repeats visible/coded geometry and computes display addresses and chroma offsets. | `0x72974`, `0x72978`, `0x7297C`, `0x72980` | [code] |
| `0x6D6D4`, called at `0x7263C` and `0x726C8` | Mode-0 luma span, two width/pitch values, visible height. | `0x6D6EC`, `0x6D6F2`, `0x6D6F6`, `0x6D6FA` | [code] |
| `0x6D794`, called at `0x72704` | Second mode-0 luma span, two width/pitch values, visible height. | `0x6D7AC`, `0x6D7B2`, `0x6D7B6`, `0x6D7BA` | [code] |
| Picture-address getter `0x6E9A2` | Mode 0 selects nine address entries beginning at slot-table `S+0x64`; entries advance by `0x2FD000`. | Layout `0x6E60C–0x6E68E`; total `0x6E5D0` | [code] |

**[code]** The stock total at `0x6E5D0`, `0x1AE5000`, equals `9 × 0x2FD000`; `0x2FD000 = 1920×1088×3/2` and `0x1FE000 = 1920×1088`. These are exact arithmetic identities; the hardware names of the two size registers remain **[unknown]**.

### B.3 Can the stock decoded-picture pool hold each candidate?

**[code] arithmetic:** using coded height (1088 for visible 1080; 1120 for visible 1116) and 4:2:0's 3/2 byte factor:

| Saved visible size / coded size | MB count | Luma bytes | 4:2:0 bytes per picture | Excess over stock `0x2FD000` | Nine-picture total |
|---|---:|---:|---:|---:|---:|
| 1984×1080 / 1984×1088 | 8432 | `0x20F000` = 2,158,592 | `0x316800` = 3,237,888 | `0x19800` = 104,448 | `0x1BCA800` |
| 1984×1116 / 1984×1120 | 8680 | `0x21E800` = 2,222,080 | `0x32DC00` = 3,333,120 | `0x30C00` = 199,680 | `0x1C9BC00` |
| 2240×1116 / 2240×1120 | 9800 | `0x264800` = 2,508,800 | `0x396C00` = 3,763,200 | `0x99C00` = 629,760 | `0x204CC00` |

**Answer [code]:** the unmodified per-picture span cannot hold any of the three; the 1984x1080 case already exceeds it by 104,448 B. All listed frame sizes and offsets are multiples of the `0x400` address alignment checked at `0x87D64–0x87DDE`. A modified layout fits arithmetically for the two 1984 cases, but hardware acceptance is **[unknown]**.

**[camera]+[code] arithmetic:** the quoted stock snapshot reports region-2 usage `0x03ABB000` of `0x04000000`, leaving `0x545000` = 5,525,504 B. Holding every other allocation fixed, nine-slot growth gives:

| Candidate | Additional 9-picture bytes | Computed new region-2 use | Remaining signed headroom |
|---|---:|---:|---:|
| 1984×1080 | `0xE5800` = 940,032 | `0x3BA0800` | `0x45F800` = 4,585,472 B |
| 1984×1116 | `0x1B6C00` = 1,797,120 | `0x3C71C00` | `0x38E400` = 3,728,384 B |
| 2240×1116 | `0x567C00` = 5,667,840 | `0x4022C00` | **−`0x22C00` = −142,336 B** |

**[code]** Region-2 usage is checked against 64 MB at `0x6E922–0x6E92C`; overflow only logs `0xD2180` at `0x6E92E` through the empty logger and continues. Raising that comparison would not create memory and is not a candidate fix. **2240 is therefore not buildable with the stock nine-slot region layout [code] arithmetic; it needs fewer slots, a relocated/enlarged reservation, or shrinking another allocation. Which is safe is [unknown].**

### B.4 Non-16-multiple dimensions and H.264 level

- **[code]** Both candidate widths are multiples of 64 (1984 = 31×64; 2240 = 35×64), hence also multiples of 16. The visible heights are not multiples of 16, so the candidate tables retain the existing visible/coded distinction: 1080→1088 and 1116→1120. Stock already does this for 1080→1088 and other presets. There is no generic arbitrary-size rounding routine in the traced validator; it uses exact presets. Cropping-register identity and hardware behavior for any other non-16 width/height are **[unknown]**.
- **[standard-spec arithmetic]** 1920×1088 = 8160 MBs (level 4.0/4.1 MaxFS 8192); 1984×1088 = 8432 MBs and 1984×1120 = 8680 MBs (both exceed 8192 and fit level 4.2 MaxFS 8704); 2240×1120 = 9800 MBs (needs level ≥5.0 under the supplied arithmetic). Player/camera level acceptance is **[unknown]**. The traced CPU `avcC` reader does not validate `level_idc`; hardware/microcode checking is **[unknown]**.

## (c) The 3 MB group/stream limits versus larger frames

### C.1 Exact buffers and comparisons

| Item | Exact addresses and behavior | Tag |
|---|---|---|
| Four GOP buffers | Layout `0x6E464`; sizes `0x300000` at `0x6E4C2`, `0x6E4D2`, `0x6E4E0`, `0x6E4EE`; `0x6E994` returns `[0x9D29029C + 4×index]`, wrapped by `0x71550`. Each is 3,145,728 B. | [code] |
| Other reader capacities | `0x709E6` initial `0x300000`; `0x70AC8` `0x300000−R11`; `0x70C26`, `0x70DF6`, `0x710A0` `0x300000`; `0x67AB8` initial and `0x67AC6` `0x300000−bytes_read`; trick/read helpers also use `0x730EC`, `0x7314C`, `0x73214`. | [code] |
| Fixed check 1 | `0x70C7E` loads `[desc+8]`; `0x70C82` loads `0x300000`; `0x70C88 CMP`; `0x70C8A BLS` passes. Otherwise `0x70C8C` logs stream-size-over and `0x70CA2` writes exit 4. | [code] |
| Fixed check 2 | `0x70F52`/`0x70F56`/`0x70F5A`; failure logs at `0x70F60`, exit 4 at `0x70F76`. | [code] |
| Fixed check 3 | `0x7116E`/`0x71172`/`0x71176`; failure logs at `0x7117C`, exit 4 at `0x71192`. | [code] |
| Dynamic fourth check | `0x70A80–0x70A8C`: `R11=[0x9D291B70]+[0x9D291B78]+8`; `0x70AC8–0x70AD0` saves `0x300000−R11`; `0x70B20–0x70B28` requires `[desc+8] <= saved_remaining`. Failure logs at `0x70B2A` and writes exit 4 at `0x70B40`. | [code] |
| SPS/PPS/NAL bounds | `0x71292` validates exact SPS/PPS attachment length; `0x7192C–0x7197A` checks each submitted NAL/table walk against descriptor-derived bounds and logs `decode_ent: nal size` at `0x7195C`. Neither is a pixel-width check. | [code] |

**[unknown]** The fourth check's runtime `R11` for a new clip is not known from static code. Settle by watching `0x9D291B70`, `0x9D291B78`, `[desc+8]`, and the saved remaining value on stock and candidate playback, with stock first. The three fixed ceilings themselves are exact and independent of resolution.

### C.2 Bitrate/GOP arithmetic and per-frame checks

**[code] arithmetic:** an idealized 64,000,000-bit/s stream at 24 fps with 6 frames/GOP averages `64,000,000×6/24/8 = 2,000,000 B` per GOP, below 3,145,728 B. This excludes audio, container overhead, and rate-control variation; it is not a predicted clip size. The quoted PLAY6B maximum 2,465,832 B leaves 679,896 B below the fixed ceiling. The same arithmetic does not prove that increasing width preserves actual frame sizes.

**[code]** In the traced CPU reader, the four rejection checks compare collected stream bytes, not width, height, macroblocks, or a fixed per-frame pixel/byte limit. `0x67A60` permits 1–30 samples per read operation and tracks remaining `0x300000` capacity; it is not a per-frame maximum. No additional CPU per-frame-max, per-group-average, or bitrate-buffer-model rejection was found in this path. Computed calls, codec microcode, and H.264 CPB/HRD enforcement are **[unknown]**, not absent by assertion.

**Answer [code]+[unknown]:** patches 101/102 remain byte-independent of the candidate resolution changes and still accept 6-frame groups once the new resolution gate is satisfied. The four stream-size limits remain exactly the same and do not inherently reject 1984 or 2240 content. Whether actual 1984×1080, 1984×1116, or 2240×1116 recordings keep every group below both the fixed and dynamic thresholds is **[unknown]**. Settle off-card with `ffprobe -show_packets`/`stsz`/`stss` for every GOP and largest frame, then exercise the dynamic fourth check on camera. Stock/PLAY6B controls must be measured first.

## (d) Observable failure symptoms by stage

| Stage | What code proves | Camera/off-card interpretation and settling test |
|---|---|---|
| Recording/container production | **[unknown]** No playback code can prove that a file was recorded correctly. | Off-card `ffprobe` must establish `tkhd`, `avc1` sample width/height, SPS coded size/cropping, level, GOP count, per-frame sizes, and largest GOP before camera playback. A missing/corrupt MOV or wrong SPS cannot be diagnosed as a decoder-size rejection from screen behavior alone. |
| File open/Nikon/`udta` rejection | **[code]** `0x66F36`/`0x6F986`/`0x6AC7E` return `0xFF` before codec setup; ROM strings go to an empty logger. | **[unknown]** Whether the camera hides the file, shows no thumbnail, or returns immediately. Trace the `0x6F4CE` return and gallery caller; compare a valid Nikon MOV with only one container field changed off-card. |
| Unsupported `tkhd` image size | **[code]** `0x6FBC2` → `0xFF`, no `0x9D29096C` write, no codec init or reader/GOP checks. | **[unknown]** Exact screen behavior. A decisive harness trace is breakpoint `0x6FBC2` and no hit at `0x6FC62`/`0x6FDFA`. On camera, use a valid MOV differing only in `tkhd`, and trace the play return; merely returning to gallery is not proof by itself. |
| Unsupported GOP count | **[code]** `0x6FC80` logs and returns `0xFF`; it occurs after image-size acceptance. | **[unknown]** Screen behavior. Breakpoint `0x6FC80` versus `0x6FC9A`; off-card `stss`/packet cadence establishes the actual group length. |
| Stream over 3 MB / dynamic capacity | **[code]** failure writes exit 4 at `0x70B40`, `0x70CA2`, `0x70F76`, or `0x71192` and raises flag `0x200`. | Read exit word `0x9D29096C` and the relevant `[desc+8]`/dynamic remaining value in an ask-first runtime trace. **[camera]** The quoted 12-frame/4,230,089-B clip does not play, but that observation does not identify a new candidate's failing comparison. |
| SPS/PPS attach/submit error | **[code]** `0x71292` returns `0xFF`; `0x70B78–0x70B80` writes exit 4. Per-frame submit failure writes exit 4 at `0x7174C`. | Off-card validate `avcC` lengths and SPS/PPS; runtime breakpoints distinguish `0x71338` from NAL failure `0x7195C`. |
| Decoder produces no expected picture | **[code]** display retry exhaustion writes exit 3 at `0x72432`; decode-count/read errors use exit 4 at the sites catalogued in `PLAYBACK-CHAIN-TRACED.md`. | **[unknown]** A resolution/level/pitch hardware rejection could produce missing results, but code does not prove that mapping. Exit 3 is not unique evidence of resolution. Settle with codec status `0x50010034/38`, result-ring indices, and a stock 1920 control before the candidate. |

**[camera] Quoted control only:** PLAY6B's 6-frame, largest-2,465,832-B clip plays with sound; the quoted old 12-frame/4,230,089-B clip does not. No existing observation shows playback of 1984 or 2240 content.

## (e) Candidate playback-side sites

### E.1 Classes, scope, and collision result

- **V [code]** = Class B value immediate: opcode, register nibble, instruction length, branch opcodes, and branch targets stay unchanged. No program-flow change is recommended. The three 2240 mask edits are V too, but they affect a **shared** accessor, not a playback-exclusive path; hardware-field risk is **[unknown]**.
- **O0 [code]** = zero changed-byte intersection with ids 24, 66, 98, 100, 101, 102, file `0x517300–0x517363`, boot/hook/vector/resident ranges, or `preflash.py` protected ranges `(0x40000,0x40E00)`, `(0xD4A38,0xD5C00)`, `(0xD5C2C,0xDFFFC)`. Every candidate is below `0xD4A38` and above boot.
- **[code]** `—` means retain stock. The first candidate column has 23 active instruction sites; the second has 30; the 2240 column has 33 but is **arithmetic only, not a valid layout as a set** because of §B.3. The proposed set is the smallest coherent set found, not a proven global minimum or proof of playback sufficiency **[unknown]**.
- **[code]** Pool growth changes subsequent region-2 addresses; all their hardware consumers are not proven. This is a named risk even for 1984, not a camera prediction.

### E.2 Validation, geometry, and codec instructions

| Mem | File | PLAY6B stock | 1984×1080 / 1088 | 1984×1116 / 1120 | 2240×1116 / 1120 | Effect | Class / overlap |
|---|---|---|---|---|---|---|---|
| `0x06FB60` | `0x02FB60` | `9B000780` | `9B0007C0` | `9B0007C0` | `9B0008C0` | whitelist width | V / O0 |
| `0x06FB6E` | `0x02FB6E` | `9B010438` | — | `9B01045C` | `9B01045C` | whitelist visible height | V / O0 |
| `0x06F0AA` | `0x02F0AA` | `9B0B0780` | `9B0B07C0` | `9B0B07C0` | `9B0B08C0` | mode-0 visible width | V / O0 |
| `0x06F0AE` | `0x02F0AE` | `9B0A0438` | — | `9B0A045C` | `9B0A045C` | mode-0 visible height | V / O0 |
| `0x06F0B2` | `0x02F0B2` | `9B090780` | `9B0907C0` | `9B0907C0` | `9B0908C0` | mode-0 coded width | V / O0 |
| `0x06F0B6` | `0x02F0B6` | `9B080440` | — | `9B080460` | `9B080460` | mode-0 coded height | V / O0 |
| `0x072974` | `0x032974` | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | `9B0A08C0` | display visible width | V / O0 |
| `0x072978` | `0x032978` | `9B090438` | — | `9B09045C` | `9B09045C` | display visible height | V / O0 |
| `0x07297C` | `0x03297C` | `9B080780` | `9B0807C0` | `9B0807C0` | `9B0808C0` | display coded width | V / O0 |
| `0x072980` | `0x032980` | `9B040440` | — | `9B040460` | `9B040460` | display coded height | V / O0 |
| `0x08867A` | `0x04867A` | `9F84002FD000` | `9F8400316800` | `9F840032DC00` | `9F8400396C00` | mirror full-frame size | V / O0 |
| `0x088688` | `0x048688` | `9F84001FE000` | `9F840020F000` | `9F840021E800` | `9F8400264800` | mirror luma size | V / O0 |
| `0x088696` | `0x048696` | `9B040780` | `9B0407C0` | `9B0407C0` | `9B0408C0` | mirror pitch | V / O0 |
| `0x06D6EC` | `0x02D6EC` | `9F80001FE000` | `9F800020F000` | `9F800021E800` | `9F8000264800` | helper A luma span | V / O0 |
| `0x06D6F2` | `0x02D6F2` | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | `9B0A08C0` | helper A width | V / O0 |
| `0x06D6F6` | `0x02D6F6` | `9B090780` | `9B0907C0` | `9B0907C0` | `9B0908C0` | helper A pitch/width | V / O0 |
| `0x06D6FA` | `0x02D6FA` | `9B080438` | — | `9B08045C` | `9B08045C` | helper A visible height | V / O0 |
| `0x06D7AC` | `0x02D7AC` | `9F80001FE000` | `9F800020F000` | `9F800021E800` | `9F8000264800` | helper B luma span | V / O0 |
| `0x06D7B2` | `0x02D7B2` | `9B0B0780` | `9B0B07C0` | `9B0B07C0` | `9B0B08C0` | helper B width | V / O0 |
| `0x06D7B6` | `0x02D7B6` | `9B0A0780` | `9B0A07C0` | `9B0A07C0` | `9B0A08C0` | helper B pitch/width | V / O0 |
| `0x06D7BA` | `0x02D7BA` | `9B090438` | — | `9B09045C` | `9B09045C` | helper B visible height | V / O0 |

### E.3 Nine-picture layout

| Mem | File | PLAY6B stock | 1984×1080 | 1984×1116 | 2240×1116 (arithmetic only) | Effect | Class / overlap |
|---|---|---|---|---|---|---|---|
| `0x06E5D0` | `0x02E5D0` | `9F8701AE5000` | `9F8701BCA800` | `9F8701C9BC00` | `9F870204CC00` | nine-picture total | V / O0 |
| `0x06E614` | `0x02E614` | `9F82002FD000` | `9F8200316800` | `9F820032DC00` | `9F8200396C00` | slot 1 offset | V / O0 |
| `0x06E624` | `0x02E624` | `9F82005FA000` | `9F820062D000` | `9F820065B800` | `9F820072D800` | slot 2 offset | V / O0 |
| `0x06E634` | `0x02E634` | `9F82008F7000` | `9F8200943800` | `9F8200989400` | `9F8200AC4400` | slot 3 offset | V / O0 |
| `0x06E644` | `0x02E644` | `9F8200BF4000` | `9F8200C5A000` | `9F8200CB7000` | `9F8200E5B000` | slot 4 offset | V / O0 |
| `0x06E654` | `0x02E654` | `9F8200EF1000` | `9F8200F70800` | `9F8200FE4C00` | `9F82011F1C00` | slot 5 offset | V / O0 |
| `0x06E664` | `0x02E664` | `9F82011EE000` | `9F8201287000` | `9F8201312800` | `9F8201588800` | slot 6 offset | V / O0 |
| `0x06E674` | `0x02E674` | `9F82014EB000` | `9F820159D800` | `9F8201640400` | `9F820191F400` | slot 7 offset | V / O0 |
| `0x06E684` | `0x02E684` | `9F82017E8000` | `9F82018B4000` | `9F820196E000` | `9F8201CB6000` | slot 8 offset | V / O0 |

### E.4 Additional 2240-only mask sites

| Mem | File | PLAY6B stock | 1984 candidates | 2240 candidate | Effect | Class / overlap |
|---|---|---|---|---|---|---|
| `0x08AC76` | `0x04AC76` | `9F82FFFFF800` | — | `9F82FFFFF000` | mirror setter clear mask | V / O0; shared, hardware risk [unknown] |
| `0x08AC7E` | `0x04AC7E` | `9B0207FF` | — | `9B020FFF` | mirror setter argument mask | V / O0; shared, hardware risk [unknown] |
| `0x08AC92` | `0x04AC92` | `9B0007FF` | — | `9B000FFF` | mirror getter mask; no static caller found, computed call not excluded | V / O0; shared |

**[code]** No change is proposed at `0x70C82`, `0x70F56`, `0x71172`, `0x70B2A`, the four GOP sizes, patch 101/102 sites, id 24, id 66/98, or stream-window `0x600000`. **[unknown]** That does not assert these unchanged values are sufficient on hardware.

## (f) Addressed unknowns and the exact trace that settles each

1. **`0x68B48`, `0x71292`, codec program `0xB1400–0xCD224` [unknown]:** whether SPS dimensions, cropping, or level are parsed and enforced by codec hardware/microcode. Settle with the SoC/codec manual; otherwise use two otherwise-identical MOVs: (A) 1984 `tkhd` + 1920 SPS, (B) 1920 `tkhd` + 1984 SPS. Trace CPU gate, codec registers, and result ring on stock first. Off-card validity alone is not camera acceptance.
2. **`0x50014904/08/0C`, setters `0x8AC46/5A/6E`, calls `0x8867A–0x886A0` [unknown]:** actual register semantics, pitch field width/alignment, and acceptance of 1984/2240 and 1120-line frames. Settle with a register manual or read-back after controlled halfword writes plus a hardware decode trace. No such acceptance is asserted here.
3. **`0x5001410C` and all 19 `0x8A974` references [unknown]:** none is on the proven normal playback branch, but computed/runtime callers are not excluded. Settle with a full-init write watch on both `0x5001410C` and `0x5001490C`, correlated with `0x6FDFA`, not a static-reference argument alone.
4. **`0x50014158/5C` at `0x888AC–0x888C4` [unknown]:** unit/scope of `0x600000` and whether any larger frame requires a different stream window. Settle with the codec manual and stock/candidate register dumps while varying only saved resolution.
5. **`0x70A80–0x70A8C`, `0x70B20–0x70B28` [unknown]:** actual fourth-check threshold for new recordings. Settle by logging the two globals, `R11`, `[desc+8]`, and saved remaining on stock and candidate clips with measured GOP sizes.
6. **Per-frame/level/HRD limits [unknown]:** no additional CPU check was found in the traced reader, but codec microcode is opaque. Settle with off-card per-frame and per-GOP size/level measurements plus codec-manual CPB limits and camera result-ring/status traces.
7. **Pool relocation consumers at `0x6E5D0`, `0x6E614–0x6E684` [unknown]:** whether any hardware block has fixed addresses for the shifted region-2 areas. Settle with a complete getter/register consumer census and stock-first normal-clip regression before trying a candidate; do not infer safety from CPU headroom alone.
8. **2240 region layout at `0x6E922–0x6E92C` [unknown]:** whether fewer picture slots are codec-acceptable, or another reservation can be moved/shrunk safely. Settle by tracing queue requirements (`0x89DBE`, `0x89E54`, `0x6A676`, and display-slot consumers) and the SDRAM manager; do not merely enlarge the comparison or use memory beyond the reservation.
9. **Thumbnail/listing path around `0x5EA1A` and `0x6231A` [unknown]:** whether a larger MOV lists or thumbnails but fails only on play. Settle with a gallery/UI call trace and three separate observations (list, thumbnail, play) on a valid off-card file.
10. **Visible failure behavior at `0x6FBC2` [unknown]:** the error string is discarded by logger `0x197C28`, and no exit word is written. Settle with a breakpoint/return trace through `0x6F54A` and `0x6F4CE`; a camera return-to-gallery observation alone cannot name the stage.
11. **Sufficiency of the 23-site 1984×1080 candidate [unknown]:** code proves the located constants and arithmetic, not full playback. Settle with stock-first in-RAM validation/layout tests, then a fresh off-card-inspected candidate clip and old 1920/720 regressions on camera. No firmware/camera run was performed here.

## (g) Tagged summary (≤300 words)

**[code]** Stock playback has an exact `tkhd` resolution whitelist in `0x6FAB8`: 1920×1080, 1280×720, 640×424, or 320×216. Any other pair reaches `0x6FBC2` (`not support image size`) and returns `0xFF` before GOP validation or the 3 MB checks. The dimensions come from `tkhd` offsets `0x80/0x84` through `0x84E78` and `0x77FA8`; `0x68B48` only validates/copies the `avcC` SPS/PPS envelope.

**[code]** Step 1 therefore needs coordinated playback changes, not just patches 101/102. The smallest coherent located option is saved 1984×1080, coded 1984×1088: 23 active Class-B value-immediate sites covering the whitelist, display geometry, mirror pitch/frame sizes, and nine-picture layout. Pitch 1984 fits `0x7FF`; no mask edit is needed. Every candidate has zero byte overlap with ids 24/66/98/100/101/102, the jump table, and protected ranges.

**[code] arithmetic** Stock picture stride `0x2FD000` is too small. Required 4:2:0 sizes are `0x316800` (1984×1088), `0x32DC00` (1984×1120), and `0x396C00` (2240×1120). Nine-slot growth fits quoted region-2 headroom for both 1984 options; 2240 exceeds it by `0x22C00`, so 2240 needs a pool redesign plus 12-bit mirror masks.

**[code]+[unknown]** The four stream limits remain resolution-independent `0x300000` collected-byte checks. Six-frame GOP acceptance remains intact after the resolution gate is fixed, but actual candidate GOP sizes and the dynamic fourth threshold require off-card `stsz`/`stss` measurements and runtime tracing.

**[standard-spec arithmetic]** 1984 needs level ≥4.2; 2240 needs ≥5.0. **[unknown]** Hardware SPS/crop/pitch/level acceptance, thumbnail behavior, and all camera playback results remain unproven.

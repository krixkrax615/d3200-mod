# Agent 2 — container, buffers, and previews for a 1:1 larger saved MOV

**Scope.** O7 / larger saved file, especially the smallest 1984-wide step and the additional sites for 2240+. This is a read-only design study, not a patch set and not a camera result. No firmware was built or written, no SD/USB/camera action occurred, and no existing file was changed. The only other files created were analysis scripts in `%USERPROFILE%\AppData\Local\Temp\opencode\bigger-file\2\`.

**Tags.** `[code]` is an exact byte, disassembly, local-file parse, or deterministic calculation from it. `[camera]` only quotes an existing observation/snapshot. `[doc claim]` quotes a project note or the H.264 limits supplied in the assignment. `[emulator]` is not used: no new harness was run. `[inference]` is never an answer by itself. `[unknown]` includes the trace that would settle it. Computed calls are not treated as proof of absence.

## Sources and method

- `[code]` `d3200-b1-full.asm`, decoded stock `b830104a.bin`, and `PLAY6B-main-program.bin`; `mem = file_offset + 0x40000`, ROM data big-endian. The PLAY6B file MD5 is `89a20ba54b7c09633a3052df96dcaa0b`. Every candidate instruction/table below is byte-identical between stock and PLAY6B.
- `[code]` Read the requested wider, recording, encoder, playback, and resident documents. In particular, `WIDER-STUDY.md` O7 supplies `0x35C700 = 0780 0438 / 0500 02D0 / 0280 01A8`, picture objects of 1984×1116, and the 11-bit pitch-mask context.
- `[code]` Parsed all six local `evidence/clip-backup-20261224-1451/DSC_*.MOV` files with `ffprobe` and a read-only box/SPS/JPEG parser. They are 1920×1080 High H.264 level 40, 25 or 30000/1001 fps. Offsets below from `DSC_0478.MOV` and `DSC_0482.MOV` are **file offsets in those clips**, not firmware addresses.
- `[camera]` Quoted the existing stock snapshot `evidence/usb/20261226-174937-9D31EE00.bin` and `...-9D290000.bin`; no new camera read was made. Its values let the recording and playback carves be distinguished instead of treating all pools as one.
- `[code]` Address convention in the site bank: the `mem` column is the instruction/table address; `file` is `mem-0x40000`. Whole stock instructions are shown so there is no ambiguity about the immediate-byte position.

---

## (a) MOV/MP4 width, height, and metadata writers

### A1. What a stock file actually contains

`[code]` In `DSC_0478.MOV`:

| object | clip offset | stock bytes / parsed value |
|---|---:|---|
| video `tkhd` terminal width/height | `0x75F77B` box; final 8 B | `07800000 04380000` = 1920.0, 1080.0 in 16.16 fixed point |
| `stsd` / `avc1` | `0x75F89C` | at box `+0x20`: `0780 0438` = 1920, 1080 |
| `avcC` | `0x75F8F2` | 51 B box; record starts `01 64 00 28 FF E1 ...` |
| video `stts` | `0x75F937` | one duration entry |
| video `stsz` | `0x75F977` | variable sizes, 69 samples |
| video `stco` | `0x75FA9F` | six 32-bit chunk offsets |
| `mdat` | `0x18` | 7,730,919 B, dynamically determined |

`[code]` `DSC_0482.MOV` independently has `tkhd ...07800000 04380000`, `avc1 ...0780 0438`, and `avcC ...01 64 00 28...`. Its `stsz` has 690 entries and `stco` 46 entries. Thus sample counts, sizes, durations and offsets are file-dependent, while the two visible-dimension pairs are the stock 1920×1080.

### A2. The real stock dimension literals are at `0x668E2/0x668E8`

`[code]` The file-creation function at `0x66856` selects four dimension pairs. Mode 0 is:

```
0x668DE  MOV R8,R0 ; ADD #8,R0       ; destination = 0x9D28A68C
0x668E2  9B 01 07 80                 LDI:20 #0x00780,R1  ; 1920
0x668E6  STH R1,@R0
0x668E8  9B 01 04 38                 LDI:20 #0x00438,R1  ; 1080
0x66928  STH R1,@(R13,R0)            ; destination = 0x9D28A68E
```

`[code]` The other cases are 1280×720 at `0x668F2/0x668F8`, 640×424 at `0x66902/0x66908`, and 320×216 at `0x66912` plus the height immediate in the delay slot at `0x6691A`. The stock 1080p dimensions therefore are literals, but they are **outside** the previously quoted `encode_ent` range end `0x66426` and outside the box-writer range.

`[code]` This RAM pair has two consumers:

1. **Track header.** `0x66972` reads `0x9D28A68C/E`, calls `0x77EAA` at `0x66982`, then `0x84E40`. The latter stores width at `tkhd_object+0x80` (`0x84E64-0x84E66`) and height at `+0x84` (`0x84E6A-0x84E6C`). `0x7F4C4` and `0x7F4D6` serialize those words with the 32-bit helper `0x87B6C`. The earlier `LSL2` instructions at `0x6697C/0x6698A` and the stock file establish the 16.16 result.
2. **Sample description.** `0x66BC0-0x66BCE` reads the same pair, calls `0x7C43E` at `0x66BD6`, then `0x874C4` at `0x7C586`. `0x8750E` stores width in the `avc1` object at `+0x54`; `0x87514` stores height at `+0x56`. The write method `0x8111C` reads width at `0x81172-0x8117C` and height at `0x81184-0x8118E`, serializing each with the big-endian 16-bit helper `0x87B58`.

`[code]` Playback parsing closes the loop: `0x674E4-0x674F2` calls the `tkhd` getter with destinations `file_info+0xC4/+0xC8`. The file-quality code at `0x6FB5C` subsequently reads those two words.

**Required design consequence** `[code]`: changing `0x35C700` alone cannot update the MOV. A 1984×1080 file needs `0x35C700 = 07C0 0438` **and** `0x668E2 = 9B 01 07 C0`; a 1984×1116 file additionally needs `0x35C702 = 045C` and `0x668E8 = 9B 01 04 5C`.

`[doc claim]` The 1984 profiles remain inside the existing 11-bit pitch mask. Both 2240 profiles additionally require the pitch-mask/encoder changes covered by the other study agents; the container and arena arithmetic here does not remove that requirement.

### A3. What is generic rather than dimension-dependent

- `[code]` A scan of the instruction text in MP4 box writer `0x75618-0x83976` found no `#0x780`, `#0x438`, or `#0x440` immediate. `avc1` fourccs at `0x75618`, `0x7697C`, `0x80D7E`, `0x81310`, `0x825B4` is `avcC`, and the other box fourccs are type dispatch/serialization, not size templates.
- `[code]` `avcC` is a raw-blob box: constructor `0x8259C`; size method `0x8252A` returns `length+8`; writer `0x82534` copies `object+0x34` for `object+0x38` bytes with `0x87A6A`. It does not insert 1920 or 1080.
- `[code]` `stsz` constructor `0x8302E`, `stco` constructor `0x83220`, and `stts` constructor `0x82BEC` use dynamic entry arrays. The stock clips confirm variable sample counts. Sample byte lengths come from encoded sample sizes, chunk offsets from accumulated file positions, and durations from timing/sample cadence; none of those writers contains a 1920/1080 literal. `mdat` length is likewise accumulated from written data, not a resolution constant.
- `[code]` The `avc1` mux type check at `0x75618` belongs to per-sample writing. Its video branch performs byte-size/chunk accounting; it is not the sample-description width site.
- `[code]` No `co64` fourcc immediate was found in the box-writer scan; stock uses 32-bit `stco`. This is not a claim that every possible file size has been tested.
- `[code]` `0x449000-0x4490FC` holds the documented fourcc records and `0x4490FC-0x44913C` the boundary addresses. Neither contains `0780`, `0438`, `0440`, `07C0`, or `045C`, and no main-disassembly `LDI` reference to that range was found. This scan does not prove resident/computed non-use; the boundary table's role remains `[unknown]` as already stated in `ENCODER-PROGRAM.md` §1.3.

---

## (b) SPS/PPS/`avcC` provenance and level arithmetic

### B1. Stock SPS, cropping, and level

`[code]` `DSC_0478.MOV` has:

```
avcC: 01640028ffe1001c27640028ad00ec0780227e5c05b8082032000003000200000300650801000428ee3cb0
SPS:  27640028ad00ec0780227e5c05b80820320000030002000003006508
PPS:  28ee3cb0
```

`[code]` Exp-Golomb parsing of that SPS gives High profile 100, `level_idc=40` (`0x28`), `pic_width_in_mbs_minus1=119` → 120 MBs, `pic_height_in_map_units_minus1=67` → 68 MBs, `frame_mbs_only_flag=1`, coded 1920×1088, crop `[left,right,top,bottom]=[0,0,0,4]`. For 4:2:0 frame cropping this removes 4×2=8 lines, yielding 1920×1080. `DSC_0482.MOV` has the same level, MB geometry and crop; its timing-dependent SPS bytes differ.

### B2. What FR code does—and does not—build

- `[code]` `0x65AA4` scans returned encoded-stream NALs. `0x65BDA-0x65BE4` masks the NAL type at bitstream `+4`; `0x65C08-0x65C22` retains type 7 as SPS and `0x65C24-0x65C38` retains type 8 as PPS. `0x655D6-0x655E4` passes those pointers/lengths to `0x66B42`.
- `[code]` `0x68AAA` constructs the AVCDecoderConfigurationRecord in RAM. It writes version 1, copies SPS bytes 1, 2 and 3 to output bytes 1, 2 and 3 (`0x68ABE-0x68AD0`), writes the `FF E1` fields and lengths, and copies SPS/PPS with `0x69370`. Thus `avcC.AVCLevelIndication` is copied from **SPS byte 3**, not selected from a `0x28/0x29/0x2A` literal in this function. `0x7842C`/`0x859FE` installs the record, and `0x82534` writes it.
- `[code]` The exact stock SPS prefix `27 64 00 28 AD 00 EC 07 80` was not present in the decoded firmware image. No `27 64 00 28`, `27 64 00 29`, or `27 64 00 2A` sequence was found in `0xB1400-0xCD224`. These are bounded byte searches, not proof that another encoder cannot generate them.
- `[unknown]` The component that actually emits SPS width, height-in-map-units, level, and crop is not identified. The opaque encoder block is not decoded, and `ENCODER-PROGRAM.md` proves that parts of its range are RAM. Settling trace: watch the returned stream buffer before `0x65AA4`, identify the writer of the type-7 NAL, then decode that producer or read the codec program/manual. An off-card candidate MOV can verify the resulting SPS but cannot identify the firmware writer by itself.

### B3. Required level by macroblock count

`[doc claim]` The supplied H.264 limits are level 4.0/4.1 MaxFS 8192, level 4.2 MaxFS 8704, and level 5.0 MaxFS 22080. The following is deterministic standard-format arithmetic, not a hardware acceptance claim.

| saved visible size | coded size (height rounded to 16) | MBs/frame | MaxFS result |
|---|---|---:|---|
| 1920×1080 stock | 1920×1088 | 120×68 = **8160** | fits 8192 by 32; stock file is level 4.0 `[code]` |
| 1984×1080 | 1984×1088 | 124×68 = **8432** | exceeds 8192 by 240; needs ≥4.2, 272 spare |
| 1984×1116 | 1984×1120 | 124×70 = **8680** | exceeds 8192 by 488; needs ≥4.2, **only 24 spare** |
| 2240×1080 | 2240×1088 | 140×68 = **9520** | needs ≥5.0 |
| 2240×1116 | 2240×1120 | 140×70 = **9800** | needs ≥5.0 |
| 2432×1116 | 2432×1120 | 152×70 = **10640** | needs ≥5.0 |
| 2560×1116 | 2560×1120 | 160×70 = **11200** | needs ≥5.0 |

`[code]` 1984 therefore cannot remain at the stock level 4.0 **by MaxFS arithmetic alone**. `[unknown]` Whether codec hardware generates level 4.2 (`0x2A`) or 5.0 (`0x32`) and whether the camera/player accepts it requires the produced SPS plus hardware documentation or a camera test. There is no proven firmware level-byte patch site.

---

## (c) Frame, stream, playback, MOV, and preview-buffer inventory

### C1. Two distinct carves; do not add their usage

`[code]` `0x6DDCC` builds the recording-side layout (eight stream areas, recording Y/UV groups, MOV work area). `0x6E464` builds the playback layout (four GOP areas, nine NV12 display groups). Their consumers differ, but both use region bases `0x80000000` and `0xC089B800`.

`[camera]` The quoted stock snapshot contains:

| layout | region-1 usage | region-2 usage |
|---|---:|---:|
| recording `0x6DDCC` | `0x28E4000` at `0x9D31EEC4` | `0x2FDA800` at `0x9D31EEC0` |
| playback `0x6E464` | `0x1C3C800` at `0x9D31EED4` | `0x3ABB000` at `0x9D31EED0` |

`[code]` Because each builder starts at the same bases, adding the two usages as simultaneous allocations would be wrong. The playback region-2 free tail used below is exactly `0x4000000-0x3ABB000 = 0x545000` (5,525,504 B). The mode-switch sequencing itself is not re-proven here.

### C2. Recording stream and MOV work storage

- `[code]` Eight `0x1A0000` (1,703,936 B) stream allocations are hardcoded at `0x6DDF6,0x6DE06,0x6DE12,0x6DE1E,0x6DE2A,0x6DE36,0x6DE42,0x6DE4E`. Their pointer array is `0x9D2901B4-0x9D2901D0`. `[camera]` The snapshot contains eight addresses spaced by `0x1A0000`, from `0x80000000` through `0x80B60000`.
- `[code]` `0x64B3C` initializes ten 0x28-byte stream descriptors (`CMP #0xA`). `0x66106-0x66126` separately checks ten entries at `0x9D28A580` and reports audio-buffer-full when at least seven are active. `[unknown]` The mapping from ten descriptors to the eight proven `0x1A0000` areas, including the other two storage areas, is not established. Settle by tracing `0x6E40A`, `0x6DD9A`, the descriptor pointer fields, and `h264snd` `0x5BF28-0x5DFC0`.
- `[code]` The recording MOV work area is `0x400000` at `0x6DEC8`, with pointer `0x9D2901D4`. `[camera]` The snapshot value is `0xC1BAE000`. `encode_ent` passes `0x400000` at `0x6636A` to `0x6AB42`; the Nikon metadata writer then uses a `0x200000` bound at `0x6ABB0`. Its boundary checks (`0x6BDBC-0x6BDCE` and siblings) reject overflow. This is dynamic metadata/JPEG space, not a frame-sized MOV buffer.

### C3. Recording Y and UV arenas: existing totals are larger than the nine-slot arrays

`[code]` The recording builder allocates:

| arena | total-size site | stock total | 1080 group slots and offset sites |
|---|---|---:|---|
| Y | `0x6DE7C` | `0x19E6000` | nine `0x1FE000` slots; increments at `0x6DFAA,0x6DFBA,0x6DFC6,0x6DFD6,0x6DFE6,0x6DFF6,0x6E006,0x6E016` |
| UV | `0x6DF84` | `0xCF3000` | nine `0xFF000` slots; increments at `0x6E12E,0x6E13C,0x6E14C,0x6E15C,0x6E16C,0x6E17C,0x6E18C,0x6E19C` |

`[code]` The 1080 Y array ends at `9×0x1FE000 = 0x11EE000`, leaving `0x7F8000` between that and the Y arena total. The 1080 UV array ends at `9×0xFF000 = 0x8F7000`, leaving `0x3FC000`. Separate 720p and VGA pointer groups start at the same arena bases, so their sizes are alternatives within the arena, not additional additive arrays. Any use of the remaining tail outside these groups must be checked before treating it as freely reclaimable (U3).

`[code]` `0x6D6EC` and twin `0x6D7AC` separately hold `0x1FE000` (1920×1088 Y). `0x6D6F2/0x6D6F6` and `0x6D7B2/0x6D7B6` hold stride/width 1920; `0x6D6FA/0x6D7BA` hold visible height 1080. These are hardcoded, not computed from `0x35C700`.

### C4. Exact candidate arithmetic

`[code]` For visible height H, coded height `Hc=ceil16(H)`, `Y=w×Hc`, `UV=Y/2`, and `NV12=Y+UV=3Y/2`. **Correction to the assignment's one hex conversion:** 1984×1120×1.5 = 3,333,120 B = **`0x32DC00`**, not `0x32D000`; the latter is `0xC00` smaller.

| candidate | Y / UV per frame | NV12 per frame | recording Y×9 end / tail in `0x19E6000` | recording UV×9 end / tail in `0xCF3000` |
|---|---|---:|---:|---:|
| stock 1920×1080 | `1FE000 / FF000` | `2FD000` | `11EE000 / 7F8000` | `8F7000 / 3FC000` |
| 1984×1080 | `20F000 / 107800` | `316800` | `1287000 / 75F000` | `943800 / 3AF800` |
| 1984×1116 | `21E800 / 10F400` | `32DC00` | `1312800 / 6D3800` | `989400 / 369C00` |
| 2240×1080 | `253000 / 129800` | `37C800` | `14EB000 / 4FB000` | `A75800 / 27D800` |
| 2240×1116 | `264800 / 132400` | `396C00` | `1588800 / 45D800` | `AC4400 / 22EC00` |
| 2432×1116 | `299000 / 14C800` | `3E5800` | `1761000 / 285000` | `BB0800 / 142800` |
| 2560×1116 | `2BC000 / 15E000` | `41A000` | `189C000 / 14A000` | `C4E000 / A5000` |

`[code]` Every candidate's nine-frame Y and UV arrays fit **numerically inside the existing recording arena totals**. No recording pool-total immediate needs to grow for these candidates, including 2560. That is an arena-capacity result, not proof that all tail bytes are unused or that codec addressing accepts the new offsets (U3/U4).

### C5. Playback NV12 display pool and its tighter limit

`[code]` Playback's nine full-NV12 slots are exactly `0x2FD000` each. Total size `0x1AE5000` is at `0x6E5D0`; slot increments are at `0x6E614,0x6E624,0x6E634,0x6E644,0x6E654,0x6E664,0x6E674,0x6E684`. Unlike the recording arenas, this pool has no internal size slack: `9×0x2FD000 = 0x1AE5000`.

| candidate | NV12×9 total | growth over `0x1AE5000` | playback region-2 tail after growth `0x545000-growth` |
|---|---:|---:|---:|
| 1984×1080 | `1BCA800` | `E5800` | **`45F800` left** |
| 1984×1116 | `1C9BC00` | `1B6C00` | **`38E400` left** |
| 2240×1080 | `1F60800` | `47B800` | **`C9800` left** |
| 2240×1116 | `204CC00` | `567C00` | **`-22C00` short** |
| 2432×1116 | `2311800` | `82C800` | `-2E7800` short |
| 2560×1116 | `24EA000` | `A05000` | `-4C0000` short |

`[code]` Thus 1984 (either height) and 2240×1080 fit the existing 64 MiB reservation numerically. Full-height 2240 needs at least `0x22C00` reclaimed elsewhere or a proven different slot layout. The larger 2432/2560 playback pools do not fit this tail. `[unknown]` Codec address-window acceptance remains separate; no fit statement is a camera-playback claim.

### C6. Compressed stream/GOP storage is a different constraint

- `[code]` Four playback GOP buffers are hardcoded to `0x300000` at `0x6E4C2,0x6E4D2,0x6E4E0,0x6E4EE`, with capacity/limit sites `0x709E6,0x70AC8,0x70C26,0x70DF6,0x710A0,0x70C82,0x70F56,0x71172` and the fourth check at `0x70B2A`.
- `[camera]` Existing project evidence says patches 101/102 play 6-frame 64 Mbps groups; the largest quoted group is 2,465,832 B.
- `[unknown]` A wider frame's actual compressed group sizes cannot be derived from raw NV12 size or nominal bitrate. Measure candidate `stsz` groups off-card, run the stock-control-first playback checks on those sizes, then test camera playback. Do not enlarge the GOP buffers solely because width increased, and do not assume they fit.

### C7. Clear lengths are not allocation sizes

`[code]` `0x64B7A` clears memory returned by the pool getter. Mode 0 uses `0x1F6800` at `0x64B8C`, `0xF7800` at `0x64B94`, and `0x7800` at `0x64B9A/0x64B9E`; helper `0x600E0` is the optimized clear routine. These are hardcoded clear lengths, not pool capacities and not the `0x2FD000` NV12 formula. `[unknown]` Whether a candidate must adjust them for correct initialization requires tracing the two addresses returned by `0x6E38A` and all subsequent readers; leaving them unchanged is not proven harmful, and enlarging them blindly is not proven safe.

---

## (d) Thumbnail, live preview, embedded JPEG, and playback-preview paths

### D1. Live view / picture-stage preview

`[code]` The path-2 and path-5 engine records at `0x35ECE8` and `0x35ED54` contain source picture width/rows `07C0/0460` (1984/1120), fixed preview dimensions `0280/0168` (640×360) at `+0x10/+0x12` and again at `+0x1C/+0x1E`, and ratios 396,398,793,796 at `+0x14..+0x1A`. `0x52BDA`/`0x52EC2` consume the table. The saved-output table `0x35C700` has only the static consumer `0x2413F0` in the recording resize builder.

`[code]` Therefore a saved-file-only 1984 change does not directly change the fixed 640×360 live-preview destination. For a 2240 picture, the picture-object and ratio fields are the relevant inputs; those are being handled in the picture/sensor study, not by the MOV writer. `[unknown]` Actual hardware acceptance of revised preview ratios still needs the picture-stage proof/camera check.

### D2. Two embedded JPEGs exist in every local stock MOV

`[code]` All six local stock clips contain Nikon-private `NCTH` and `NCVW` JPEG data inside `moov`. For `DSC_0478.MOV`:

- `NCTH` at `0x760050`, JPEG SOI `0x760054`; SOF0 gives **160×120**.
- `NCVW` at `0x762FA2`, JPEG SOI `0x762FA6`; SOF0 gives **1920×1080**.

`[code]` The other five files likewise have 160×120 `NCTH` and 1920×1080 `NCVW`. Their NCVW JPEG lengths vary (examples `0x37603`, `0x38C6C`, `0x422CD`), so preview storage is compressed/dynamic, not a fixed raw-NV12-length field. Ordinary two-stream `ffprobe` output does not expose these private JPEGs as separate streams.

`[code]` Firmware tags are at `0xD1E04` (`NCVW`) and `0xD1E0C` (`NCTH`). The metadata dispatcher references them at `0x6BE6A` and `0x6BE34`; data-pointer setters `0x6C754` and `0x6C73E` write:

| field | address |
|---|---|
| NCTH data pointer / length | `0x9D28FD30+0x270/+0x274` = `0x9D28FFA0/0x9D28FFA4` |
| NCVW data pointer / length | `0x9D28FD30+0x278/+0x27C` = `0x9D28FFA8/0x9D28FFAC` |

`[code]` The 4 MiB MOV work area and 2 MiB Nikon metadata bound are those in C2. A larger NCVW can therefore be checked against a real writer bound; its fit cannot be predicted by linear raw-pixel arithmetic.

`[unknown]` The producer of these JPEGs and the source of their SOF width/height was not found. Stock NCVW matches the saved 1920×1080 output, not the 1984×1116 picture object, but that observation alone does not prove which object it follows. Settling trace: watch writes to `0x9D28FFA0-0x9D28FFAF` during the first recorded frame and at `0x66374`, find the JPEG SOI/SOF writer, then compare stock and candidate NCTH/NCVW boxes. The exact 160×120 thumbnail source constant and any fixed thumbnail buffer are also `[unknown]` pending the same trace.

### D3. In-camera playback has a dimension gate before preview/decode

- `[code]` `0x6FB60` compares the `tkhd`-derived width against 1920, and `0x6FB6E` compares height against 1080. Other accepted pairs are 1280×720, 640×424 and 320×216. A wider pair reaches the unsupported-quality error at `0x6FBC2`; these compare immediates affect control flow and need separate compliance treatment.
- `[code]` Two playback raster builders independently hardcode mode-0 geometry: `0x6F0AA/0x6F0AE` visible 1920×1080 and `0x6F0B2/0x6F0B6` coded 1920×1088; `0x72974/0x72978` and `0x7297C/0x72980` repeat them. `0x729B8` computes coded width×height and `0x729CA` visible width×height. Accepting a new width at `0x6FB60` without updating these sites leaves inconsistent decode geometry.
- `[unknown]` Which UI path displays NCTH versus NCVW during thumbnail review/full playback was not established. Settle by tracing consumers of the pointer getter `0x6ADBE` during those actions and by observing which private box is read. A dimension-gate patch alone is not evidence that playback works.

---

## (e) Exact candidate site bank

Profiles used below:

- **P1A** = 1984×1080: horizontal 1:1, but the existing vertical 1116→1080 resize remains.
- **P1B** = 1984×1116: dimensionally 1:1 in both axes; this is the only profile matching a literal “no resize in either axis” requirement. `[unknown]` The resize agent still must prove the actual ratio/bypass at `0x1A27F8`; equal table dimensions alone are not a pixel-identity proof.
- **P2A** = 2240×1080, **P2B** = 2240×1116. Wider full-height values are included where useful.
- **Class A** = data-table value; **Class B** = non-branch instruction immediate; **B-CMP** = compare immediate that changes validation outcome and needs separate approval; **keep** = stock retained; **info** = computed writer, no literal to patch.

### E1. Visible/coded dimensions and container input

| mem / file | stock → candidate | class | effect |
|---|---|---|---|
| `0x35C700 / 0x31C700` | `0780 0438` → P1A `07C0 0438`; P1B `07C0 045C`; P2A `08C0 0438`; P2B `08C0 045C`; 2432 `0980 045C`; 2560 `0A00 045C` | A | recording resize output; **not** a MOV writer |
| `0x668E2 / 0x268E2` | `9B010780` → 1984 `9B0107C0`; 2240 `9B0108C0`; 2432 `9B010980`; 2560 `9B010A00` | B | RAM width for both `tkhd` and `avc1` |
| `0x668E8 / 0x268E8` | `9B010438` → 1116 `9B01045C`; 1080 unchanged | B | RAM height for both |
| `0x6FB60 / 0x2FB60` | `9B000780` → same width values as `0x668E2` | **B-CMP** | playback accepts width; branch-outcome risk |
| `0x6FB6E / 0x2FB6E` | `9B010438` → 1116 `9B01045C`; 1080 unchanged | **B-CMP** | playback accepts height |
| `0x6F0AA / 0x2F0AA`, `0x6F0B2 / 0x2F0B2` | `9B0B0780`, `9B090780` → profile width | B | playback raster A visible/coded width |
| `0x72974 / 0x32974`, `0x7297C / 0x3297C` | `9B0A0780`, `9B080780` → profile width | B | playback raster B visible/coded width |
| `0x6D6F2 / 0x2D6F2`, `0x6D7B2 / 0x2D7B2` | `9B0B0780` → profile width | B | recording stride A/B |
| `0x6D6F6 / 0x2D6F6`, `0x6D7B6 / 0x2D7B6` | `9B090780`, `9B0A0780` → profile width | B | recording width A/B |
| `0x6D6FA / 0x2D6FA`, `0x6D7BA / 0x2D7BA`, `0x6F0AE / 0x2F0AE`, `0x72978 / 0x32978` | `0438` → `045C` for full height; 1080 unchanged | B | visible height 1116 |
| `0x6F0B6 / 0x2F0B6`, `0x72980 / 0x32980` | `0440` → `0460` for full height; 1080 unchanged | B | coded height 1120 |
| `0x6D6EC / 0x2D6EC`, `0x6D7AC / 0x2D7AC` | `9F80001FE000` → P1A `9F800020F000`; P1B `9F800021E800`; P2A `9F8000253000`; P2B `9F8000264800`; 2432 `9F8000299000`; 2560 `9F80002BC000` | B | recording Y size = width×coded-height |

### E2. Recording Y slot increments (totals stay `0x19E6000` at `0x6DE7C`)

`[code]` Sites, each a 6-byte `9F82...` instruction:

```
mem:  6DFAA  6DFBA  6DFC6  6DFD6  6DFE6  6DFF6  6E006  6E016
file: 2DFAA  2DFBA  2DFC6  2DFD6  2DFE6  2DFF6  2E006  2E016
stock:1FE000 3FC000 5FA000 7F8000 9F6000 BF4000 DF2000 FF0000
P1A:  20F000 41E000 62D000 83C000 A4B000 C5A000 E69000 1078000
P1B:  21E800 43D000 65B800 87A000 A98800 CB7000 ED5800 10F4000
P2A:  253000 4A6000 6F9000 94C000 B9F000 DF2000 1045000 1298000
P2B:  264800 4C9000 72D800 992000 BF6800 E5B000 10BF800 1324000
```

`[code]` All are Class B. For 2432×1116 use `i×0x299000`, and for 2560×1116 use `i×0x2BC000`, `i=1..8`; their ends and remaining arena tails are in C4.

### E3. Recording UV slot increments (totals stay `0xCF3000` at `0x6DF84`)

`[code]` The first site is a 4-byte `9BF2F000` LDI:20; the other seven are 6-byte `9F82...` instructions:

```
mem:  6E12E  6E13C  6E14C  6E15C  6E16C  6E17C  6E18C  6E19C
file: 2E12E  2E13C  2E14C  2E15C  2E16C  2E17C  2E18C  2E19C
stock:FF000  1FE000 2FD000 3FC000 4FB000 5FA000 6F9000 7F8000
P1A:  107800 20F000 316800 41E000 525800 62D000 734800 83C000
P1B:  10F400 21E800 32DC00 43D000 54C400 65B800 76AC00 87A000
P2A:  129800 253000 37C800 4A6000 5CF800 6F9000 822800 94C000
P2B:  132400 264800 396C00 4C9000 5FB400 72D800 85FC00 992000
```

`[code]` All are Class B. For 2432×1116 use `i×0x14C800`, and for 2560×1116 use `i×0x15E000`, `i=1..8`.

### E4. Playback NV12 pool and increments

| mem / file | stock → candidate | class | effect |
|---|---|---|---|
| `0x6E5D0 / 0x2E5D0` | `9F8701AE5000` → P1A `9F8701BCA800`; P1B `9F8701C9BC00`; P2A `9F8701F60800`; P2B `9F870204CC00`; 2432 full `9F8702311800`; 2560 full `9F87024EA000` | B | total nine-NV12-slot size; only P1A/P1B/P2A fit the current free tail |
| `0x6E614 / 0x2E614` … `0x6E684 / 0x2E684` (six instructions spaced `0x10`) | stock `2FD000,5FA000,8F7000,BF4000,EF1000,11EE000,14EB000,17E8000` → P1A `316800,62D000,943800,C5A000,F70800,1287000,159D800,18B4000`; P1B `32DC00,65B800,989400,CB7000,FE4C00,1312800,1640400,196E000`; P2A `37C800,6F9000,A75800,DF2000,116E800,14EB000,1867800,1BE4000`; P2B `396C00,72D800,AC4400,E5B000,11F1C00,1588800,191F400,1CB6000` | B | nine display-slot bases; full 2432/2560 use `i×0x3E5800` / `i×0x41A000` |

### E5. Sites deliberately not changed by the capacity design

| mem / file | stock retained | class | reason / open condition |
|---|---|---|---|
| `0x6DE7C / 0x2DE7C`, `0x6DF84 / 0x2DF84` | `0x19E6000`, `0xCF3000` | keep | recording arrays fit existing arena totals |
| `0x6DDF6…0x6DE4E / 0x2DDF6…0x2DE4E` | eight `0x1A0000` | keep | compressed stream storage; actual fullness still needs measurement |
| `0x6DEC8 / 0x2DEC8` | `0x400000` | keep | MOV work area; metadata uses 2 MiB bound |
| `0x6E4C2/0x6E4D2/0x6E4E0/0x6E4EE` | four `0x300000` | keep | GOP capacity is not NV12 capacity; candidate group sizes unknown |
| `0x6636A / 0x2636A`, `0x6ABB0 / 0x2ABB0` | `0x400000`, `0x200000` | keep | dynamic metadata/JPEG capacity and existing overflow checks |
| SPS level/crop fields | no direct site | **info / unknown** | must come from the producer of the encoder type-7 NAL; do not patch an unrelated `0x28` byte |

### E6. Collision check for this bank

`[code]` The checked bank contains 46 whole instruction/table sites, 236 B including unchanged-context bytes. Byte intersection with patch ids 24, 66, 96, 98, 100, 101 and 102 is **0** for each id. It also has zero overlap with relocated jump table mem `0x557300-0x557363` (file `0x517300-0x517363`), hook `0xD5C00-0xD5C2B`, vector `0xDFFFC`, resident `0xE0000+`, and all three `preflash.py` PROTECTED ranges. This is only an overlap census, not agent 5's full compliance proof.

`[code]` The squeeze and 1:1 designs are alternatives at `0x35C700`: squeeze retains 1920×1080 output, whereas this bank deliberately writes 1984/2240 output. Zero byte overlap with ids 66/98 does not make those two output policies mergeable into one saved file.

---

## (f) Explicit unknowns and settling traces

| address / object | unknown | exact settling trace |
|---|---|---|
| `0x65AA4`, `0x68AAA`, encoder block `0xB1400-0xCD224` | actual SPS/PPS producer; level and crop generation; whether level 4.2/5.0 is emitted | watch the type-7 NAL write before `0x65AA4`; decode the producer/codec program; compare candidate `avcC` and in-band SPS with `ffprobe` and an Exp-Golomb parser |
| `0x8A974` and codec size sites (including `0xAD332`) | hardware acceptance of 1984 pitch and ≥2240 layouts; SPS level selected by hardware | SoC/codec manual or authorized runtime register read, followed by a single-variable candidate record; do not infer from the 11-bit software mask alone |
| `0x1A27F8`, `0x35C700` | whether P1A/P1B produce genuine pixel identity or a 255/256 ratio | stock-control-first resize harness for each exact profile, checking both ratio words and output pixels; then camera image comparison |
| Y arena `0x19E6000`, UV arena `0xCF3000`, getter `0x6E38A` | any consumer of tail bytes after each candidate's nine-slot array | consumer census of all three pointer groups and absolute addresses; stock-control-first layout dump; show no candidate array overlaps a live tail object |
| `0x6E5D0-0x6E684`, `0x50014158/5C`, `0x50014958/5C` | codec address acceptance of shifted playback NV12 slots | map every getter/address-register consumer, inspect runtime addresses, and play a measured candidate clip; numeric free space alone is insufficient |
| full-height 2240 pool `0x204CC00` | source of the missing `0x22C00` | identify a separately proven-shrinkable region-2 allocation or a safe slot-count reduction; rerun overlap and codec-address proofs. No such source is claimed here |
| 2432/2560 playback pools | additional `0x2E7800` / `0x4C0000` beyond tail | same region-2 consumer/reclaim trace; do not raise the 64 MiB check without proving physical memory |
| `0x6E4C2…0x6E4EE`, `0x70C82/0x70F56/0x71172`, `0x70B2A` | actual candidate compressed GOP size and playback acceptance | parse candidate `stsz` per GOP, feed measured sizes to stock-control-first checks, then camera playback with sound |
| `0x9D2901B4-0x9D2901D0`, `0x9D28A580`, `0x66126` | ten descriptors versus eight stream areas and the audio-storage mapping | trace descriptor pointers through `0x6E40A`, `0x6DD9A`, and `h264snd`; dump all ten descriptors during recording |
| `0x64B8C/0x64B94/0x64B9A` | whether wider frames require changed clear lengths | trace both addresses returned by `0x6E38A` and readers of each cleared range; do not mistake these lengths for capacity |
| `0x9D28FFA0-0x9D28FFAF`, `0x6BE34/0x6BE6A` | NCTH/NCVW producer, SOF source, fixed thumbnail buffer | watch pointer writes and JPEG SOI/SOF writes during first-frame capture/finalize; compare stock and candidate private boxes |
| `0x6636A`, `0x6ABB0`, overflow path `0x6BDBC` | whether candidate NCVW and metadata fit 2 MiB | use the real candidate JPEG byte length in the writer boundary harness; exercise just-below/above-limit cases with stock control first |
| `0x6ADBE` and NCTH/NCVW pointer consumers | which preview each UI action uses | trace getter consumers during thumbnail review and full playback; inspect which private box is read |
| `0x6FB60-0x6FBC2`, `0x6F0AA`, `0x72974` | camera decoder/player acceptance after metadata and raster edits | single-variable candidate file and playback test; off-card playback is not a substitute |
| `0x4490FC-0x44913C` | boundary-table consumer and any relation to encoder production | trace resident/start-up loader `0x1977F8` and its copy queue, or a runtime pointer watch; main-code non-reference is not proof of absence |

---

## (g) Tagged summary (≤300 words)

[code] The real MOV dimensions are `0x668E2=1920`, `0x668E8=1080`; one RAM pair drives both `tkhd` and `avc1`. The MP4 writer contains no 1920/1080 literal; `stts/stsz/stco/mdat` are computed. `0x35C700` must be patched separately. [code] `avcC` copies SPS/PPS extracted from encoder NALs; its level is SPS byte 3. Stock files are High 4.0, 120×68 MBs, bottom-cropped to 1080. 1984 needs level ≥4.2 (8432 or 8680 MBs); 2240+ needs ≥5.0. The actual SPS producer and player acceptance are [unknown].

[code] Recording Y/UV arenas already hold all candidate nine-frame arrays without total growth. Playback NV12 growth fits for 1984×1080/1116 and 2240×1080 within the `0x545000` tail; 2240×1116 is `0x22C00` short, and 2432/2560 need larger reclamation. GOP capacity remains a separate measured-stream question.

[code] Every stock MOV embeds NCTH 160×120 and NCVW 1920×1080 JPEGs. Their producer/SOF source is [unknown]; metadata has a checked 2 MiB bound. Live preview remains 640×360. Playback rejects wider `tkhd` dimensions at `0x6FB60/0x6FB6E` and also needs raster updates at `0x6F0AA` and `0x72974`.

[code] The 46-site/236-B candidate bank has zero byte overlap with ids 24/66/96/98/100/101/102, the relocated table, hook/vector, resident area, or preflash ranges. P1A is smallest but retains vertical resize; P1B is the dimensional no-resize choice. No camera claim is made.

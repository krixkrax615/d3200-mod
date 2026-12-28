# Codec-side probe via section 9 (CODECPROBE1, 2026-12-28)

Idea: s09 (`0xA91E4..0xB1400`, 0x821C B) is the one **plaintext** download section; the codec
download table copies it to codec memory (target 0x80A80000 extra record; code linked for
0x82A80000+). Camera patches inside s09 (driver B 0xADECC width, etc.) changed behaviour, so s09
code executes on the codec side. Unlike the FR-side codec-control block, s09 is in flash and
patchable, and the codec CPU's own memory/registers are reachable from code it runs.

CODECPROBE1 (id 131, PLAY6B base):
- Cave at `0xAA800` (0xAA548..0xAB1E3 is a 3228-byte zero gap inside s09; codec addr 0x82A8161C):
  `ST RP,@-R15; LDI:32 #0xE7548,R12; CALL @R12;` then marker `0x434F4445` -> `0x82001BA0` (shared work
  alias of FR work+0x1BA0), read codec dword `0x82A82000` -> work alias `0x82001BB0`, read
  `0x82A8161C` -> `0x82001BB4`, `LD @R15+,RP; RET`.
- Hook at `0xAE3A4` (end of driver B 0xADE6C): replaces `LDI:32 #0xE7548,R12; CALL @R12` with call to
  cave; preserves R4=0 (set by delay slot 0xAE3A2) and uses only R0/R1/R2/R12.
- Build MD5 `73afb9c6600729f3e215553afe0ba2c7`; verify OK; preflash OK; recovery
  `firmware/recovery/CODECPROBE1-main-program.bin` MD5 `a977ad71ce570fd46531034e5a039aac`; on card.
- Test: flash; record 1080p24; connect USB via WinUSB (usbptp.py) and read work+0x1BA0..0x1BB8:
  marker present => s09 runs on codec and can write shared memory; read values show codec-side reads.

## CODECPROBE1 camera result: camera freezes on record

- User: after flash, live view works; hitting record freezes the camera (no USB enumeration until power cycle).
- Likely cause: direct write/read to 0x82001BA0 / 0x82A82000 from the codec-side cave caused a bus fault; the work area is
  only accessed through the resident helper 0xE58C4, not necessarily mapped directly at 0x82000000. Cave location/hook
  mechanics not yet isolated.
- **CODECPROBE2** (id 132, MD5 `0af44359fd44cb33bb68860df1496789`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE2-main-program.bin` MD5 `a62a9d607b8a89ec727fdda5e5d0657c`): same hook and cave at 0xAA800,
  but cave only pushes RP, calls original 0xE7548, pops RP and returns (no probe memory access). If recording works
  normally, hook/cave are safe and CP1 crashed on the direct memory access.

## CODECPROBE2 result: same freeze (hook+cave only) -> zero-gap cave likely overwrote codec runtime data

- User: same freeze on record with CP2 (no probe memory accesses). Conclusion: overwriting the s09 zero gap
  0xAA548..0xAB1E3 (cave at 0xAA800) breaks codec (runtime data/BSS), or the cave/hook path itself is bad.
- **CODECPROBE3** (id 133, MD5 `04c65f48a3994e486875957d94d68113`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE3-main-program.bin` MD5 `e53af170f85d039cff09e43cf8f1e492`): same hook 0xAE3A4,
  cave now in driver A mode-2 case body at 0xAD340 (16 bytes, not executed in 1080p24 test), only pushes RP,
  calls original 0xE7548, pops RP, returns.

## Root cause of CP1-3 freezes: cave address not relocated

- s09 runs at runtime = flash + 0x829D6E1C (flash 0xAD340 -> 0x82A8415C). CP1-3 hooks loaded the flash address
  of the cave into R12 -> CALL to unmapped address on the codec CPU. CP4 loads 0x82A8415C instead.
- **CODECPROBE4** (id 134, MD5 `7c18156d4bd88599aca00983b703bdf5`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE4-main-program.bin` MD5 `897de86ea0cd598796ed4102cf6e5e8b`): minimal control cave
  at flash 0xAD340 (runtime 0x82A8415C): push RP, call original 0xE7548, pop RP, ret.

## CODECPROBE4 camera result: recording works (relocation fix confirmed) `[camera]`

- Camera seen via usbptp (WinUSB); site `0xAE3A4 = 9f8c 82a8415c 971c`; work `+0x1840 = 01E09B28`,
  `+0x180A = 0400` -> 1080p24 recording completed normally. The hook/cave call mechanics now proven safe.
- **CODECPROBE5** (id 135, MD5 `5badf2cb9dafe34d324997ee1c737b30`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE5-main-program.bin` MD5 `8a05e20d729332fdeca3c4cd1fb2a725`): same cave slot
  (flash 0xAD340 / runtime 0x82A8415C) with the probe body: writes marker 0x434F4445 to 0x82001BA0, reads
  codec dwords 0x82A82000 and 0x82A8415C into 0x82001BB0/0x82001BB4, then returns via original helper.

## CODECPROBE5 camera result: codec-side execution/readback WORKS `[camera]`

- Work +0x1BA0 = `434f4445 00000000 00000000 00000000 8fc01781 17819f8c ...`:
  marker `CODE` written by the codec-side cave; reads of runtime code `0x82A82000` = bytes `8F C0 17 81`
  and `0x82A8415C` (our cave) = `17 81 9F 8C ...` returned correctly. Recording completed (`+0x1840 = 01E60C48`).
- => s09 runs on the codec CPU at `0x82A80000+`; codec-side code can read codec memory AND write directly to
  shared work alias `0x82000000+offset` (FR work base + offset); USB FE34 reads it back. Codec-side read/write
  primitive achieved.
- **CODECPROBE6** (id 136, MD5 `fa30421c17a6f59c2ec26c21308a22fc`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE6-main-program.bin` MD5 `3d986a4db0e177ce91c3c406850319ce`): cave at zero gap
  0xAA800 (runtime 0x82A8161C; zero gap is fine after relocation fix) runs a FR loop copying 54 dwords (216 B)
  from codec memory `0x01490000` (s03 download target) into work alias `0x82001BA4` (marker `CODEF` at 0x1BA0).
  Tests whether codec memory is decrypted code (expect real FR code) vs ciphertext.

## CODECPROBE6 camera result: froze on record

- CP6 (zero-gap cave 0xAA800, loop reading codec 0x01490000) froze camera on record. Candidates: zero gap 0xAA800 is used
  by codec data (CP5 used 0xAD340), loop bug, or 0x01490000 access fault.
- **CODECPROBE7** (id 137, MD5 `11cf5feeb51442428b818f769be5fa58`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE7-main-program.bin` MD5 `de88f91b67c2d40373efaa334b6cd6ee`): same loop, cave back
  at 0xAD340 (runtime 0x82A8415C), source = known-good own code 0x82A82000, 54 dwords -> work+0x1BA4 (marker CODEF=434F4447).

## COMBO1: combined probes in one build

- Build `COMBO1` = PLAY6B + id 129 (HWPROBE4: FR-side record-start codec register sweep into 0x9D1A0000, hook 0x64D32 -> 0x558400) + id 137 (CODECPROBE7: codec-side loop/cave at 0xAD340 runtime 0x82A8415C, dumps 54 dwords from 0x82A82000 into work+0x1BA4). Sites, caves and scratch regions do not overlap (0x558400 FR vs 0xAD340 s09; 0x9D1A0000 vs work+0x1BA0).
- MD5 `79f685d877850ae5bb1511c16d5f1b7a`; verify/preflash OK; recovery `firmware/recovery/COMBO1-main-program.bin` MD5 `95274496c8b44f67a2355be1c0dade81`.
- One 1080p24 recording + USB (usbptp.py) gives both: FR register sweep dump (0x9D1A0000) and codec-side dump test (work+0x1BA0).

## CODECPROBE7 camera result: froze (loop branch bug found)

- CP7 (safe cave 0xAD340, own-code src 0x82A82000) also froze. Cause: branch word F3FA = BNE:D (delay slot),
  so the next instruction `LD @R15+,RP` executed in the delay slot on every iteration, corrupting the stack/RP.
  Plain BNE is E3xx (0x88424 E327 BNE 0x88474; low byte = (target-(pc+2))/2). Corrected word = E3FA.
- **CODECPROBE8** (id 138, MD5 `f42498b04d8895699667c28edb4f2b61`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE8-main-program.bin` MD5 `7c7da341af5b09c213fc674a1744679f`): same as CP7 with
  0xE3FA; card copied.

## CODECPROBE8 camera result: loop works `[camera]`

- Work +0x1BA0 = `434f4447 ...`; dump at +0x1BA4 exactly matches flash image 0xAB1E4..+216 (216/216 bytes), recording normal
  (`+0x1840=01E84800`). Fixed BNE (E3FA) loop and safe cave 0xAD340 proven.
- **CODECPROBE9** (id 139, MD5 `fa67bff327c202ba07db366dab9bba76`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE9-main-program.bin` MD5 `358603cf751b3636bcabdb0fed949952`): same cave/loop,
  source = codec memory `0x01490000` (s03 encrypted-section download target); copies 54 dwords to work+0x1BA4,
  marker `434F4448`.

## CODECPROBE9 camera result: codec memory holds DECRYPTED FR code `[camera]`

- Work marker `434F4448`; 216 bytes from codec `0x01490000` = `2f f0 c1 0d 00 b1 a6 10 ...` (does NOT equal flash
  ciphertext at 0x9C64C). Inside it clear FR opcodes: `9f 81 01 4e 41 20` (LDI:32 #0x014E4120,R1),
  `9f 81 01 4e 41 24` (LDI:32 #0x014E4124,R1), `9f 8c 00 0f 43 4e` (LDI:32 #0x0F434E,R12), `9f 1c` (CALL:D @R12),
  `a4 45`, `a6 05`, `a5 9f`... -> **decrypted codec code is readable from codec memory**. Recording normal.
- **CODECPROBE10** (id 140, MD5 `61ab48722fa7d1134e7dcbd9aa660af8`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE10-main-program.bin` MD5 `24b863330229cf2b624611921f8a19e7`): tests large exfil:
  loop copies 0x1000 bytes from 0x01490000 to work alias 0x82080000 (FR work+0x80000; 0xC091B800 readable via FE34),
  marker `434F4449` at work+0x1BA0. If recording survives, we can dump whole codec sections in 4 KB chunks.

## CODECPROBE10 camera result: work alias beyond 0x2000 not mapped

- Marker `434F4449` present; dump requested at work alias 0x82080000 did NOT appear at FR 0xC091B800 (region unchanged
  0x22-fill data). Pattern not found in work first 0x2000 either. Shared work window from codec side is limited
  (observed working through +0x1BA4; likely first 0x2000 bytes only or non-contiguous).
- **CODECPROBE11** (id 141, MD5 `23dc30d1237e9dca0596c28a10762912`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE11-main-program.bin` MD5 `b42d5280550a39ad1e53518889a66438`): tests direct FR RAM
  access from codec: writes marker 0x434F444B to 0x9D1A0000 (plus alias marker 0x434F444A at 0x82001BA0).
  If visible via USB FE34, 0x9D1A0000 becomes large exfil buffer; if freeze, address unmapped.

## CODECPROBE11 camera result: codec cannot write FR RAM 0x9D1A0000

- Alias marker `434F444A` at work+0x1BA0 appeared; `0x9D1A0000` stayed zeros (recording normal, no freeze). So the codec
  bus cannot address FR RAM directly.
- **CODECPROBE12** (id 142, MD5 `5e7f40d3320ad60d4e9bff5bf5f2681d`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE12-main-program.bin` MD5 `025182987f0203c93514ad3fb8d9f586`): maps the shared work
  window extent: cave at zero gap 0xAA800 (now valid; CP6/7 freeze was BNE:D) writes distinct markers 0x434F4440+i at
  work alias 0x82000000+{1FF0,1FFC,2000,2004,2400,4000,8000,10000,20000,40000,80000,90000,92000,93000}; after
  recording read FR work base+offset via FE34.

## CODECPROBE12 camera result: work alias window = 0x2000 bytes `[camera]`

- Markers at +0x1FF0/0x1FFC matched in FR work memory; markers at 0x2000,0x2004,0x2400,0x4000,0x8000,0x10000,
  0x20000,0x40000,0x80000,0x90000,0x92000,0x93000 did not (original data). So codec alias 0x82000000..0x82001FFF
  maps FR work base 0xC089B800 exactly 8 KB.
- **CODECPROBE13** (id 143, MD5 `8045a68b328c79aad8c8da227250302b`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE13-main-program.bin` MD5 `c8d683713bd471cd80c2333561e9a232`): hooks codec driver B stop
  entry 0xAE3F2 (first 8 bytes -> LDI:32 #0x82A8161C,R12; JMP @R12), cave re-executes original STM1/LDI, loops 0x800
  dwords (8 KB) from codec 0x01490000 to work alias 0x82000000, jumps to continuation runtime 0x82A85216 (flash 0xAE3FA).

## CODECPROBE13 camera result: 8KB decrypted codec code dump works `[camera]`

- After record+stop, work base `0xC089B800` first bytes = `2ff0c10d00b1a610...` (codec memory 0x01490000); saved 8KB to
  `evidence/usb/cp13-work-8k.bin`, disassembled with dfr as `evidence/usb/cp13-01490000.asm` (FR code calling resident
  helpers 0xE4B96, 0xE2C34, 0xF1C76; uses table 0x014E4120).
- **CODECPROBE14** (id 144, MD5 `0caa134a65cf5295a578e39dbeb422f4`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE14-main-program.bin` MD5 `f6539a114def7df1a9295ec767c5965a`): sequential version; reads
  source pointer from codec memory 0x82A8171C (flash 0xAA900 init 0x01490000), dumps 8KB to work base, writes back
  pointer+0x2000. Each record/stop cycle advances to next 8KB chunk.

## CODECPROBE14 camera result: state pointer reset each recording

- Second cycle returned chunk_00 again: codec code page is re-downloaded from flash at every recording, resetting the state
  pointer. **CODECPROBE15** (id 145, MD5 `15326cbb9dd75067cd7b1a5fb16c5f7d`, verify/preflash OK, recovery
  `firmware/recovery/CODECPROBE15-main-program.bin` MD5 `c89f2d5d9eca2878a50680716aa2f75a`): source pointer read from
  work `+0x300` (`0xC089BB00`, untouched FF gap outside 0x89EC4-cleared regions), written via USB FD31 between
  recordings; cave loads R1=be32[0x82000300] and dumps 8KB to work base.

## Decrypted codec dump complete + SPS writer located (2026-12-28)

- Dump via CODECPROBE15 (one flash, pointer in work+0x300 set over USB FD31 between recordings):
  sections s11 0x01480000 (64KB), s12 0x01490000 (4.2KB), s13 0x01497C00 (1KB), s14 0x01040000 (1.3KB), s10 0x01440200 (96B)
  stored in evidence/usb/decrypted (`sec_s11.bin` etc; s11.asm disassembled). 0x0108xxxx sections are empty in codec memory.
  Keystream recovered for each dumped section: K = flash ciphertext XOR plaintext.
- Located the **SPS bitstream writer** at codec plaintext `0x01482D06`: writes NAL `0x2764` (SPS) via helpers 0xE4AC8/0xE4B24,
  selects `(width_mbs, height_mbs)` by obj+0x98 switch (`0xF536C`), then writes width-1/height-1 with helper 0xE00C8.
  The **1080p case at `0x0148312A`** loads `LDI:8 #0x78,R0` (120 MBs = 1920) and delay-slot `LDI:8 #0x44,R0` (68 MBs =
  1088). Patch to 124 MBs (1984): plaintext byte 0x0148312B 0x80 -> 0xC0 (LDI:8 #0x7C). Keystream => flip flash
  ciphertext bit 0x40 at decoded file offset 0x7458B: 0x7E -> 0x3E.
- **SPSCP** (id 146) = BF1A-UV base + that single ciphertext byte flip; MD5 `6940f91b023a24811a995794bfc88074`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP-main-program.bin` MD5 `021f89a43e7d6b89be9ee47ff58d1bbd`.
  Tests whether SPS 124 MB alone makes a consistent 1984-wide stream (slice data/encoder core may or may not follow).

## SPSCP result and variant correction -> SPSCP2

- SPSCP patched variant B section at 0xB458B; byte confirmed in camera memory but SPSCP-P validation dump (source 0x01482000)
  showed codec plaintext at 0x0148312B still 0x80. Cross-check: decrypted plaintext at 0x01490000 contains the H2-recovered
  variant **A** s03 code at offset 0x110C (`c58d0000 a810e208...`) -> camera loads **variant A**, not B. Target 0x01480000 is
  variant A s02 at flash 0x8C64C (file 0x4C64C).
- **SPSCP2** (id 147, MD5 `b7933c12c3d22f3092e20052c86ae165`, verify/preflash OK, recovery
  `firmware/recovery/SPSCP2-main-program.bin` MD5 `ee9e909859a7df7a028b5b1d62fade94`): the same plaintext byte
  (offset 0x312B 0x80->0xC0 = LDI:8 #0x7C) applied to variant A s02 ciphertext: file 0x4F777, 0xBB -> 0xFB.

## SPSCP2 works for SPS; encoder coded width found -> SPSCP2-MB34

- `[camera]` **SPSCP2** (id 147) flashed and recorded 1080p24 (`DSC_1658.MOV`, 33.99 MB, 105 frames):
  SPS now **High 4.1, pic_width_in_mbs_minus1 = 123 (124 MB = 1984), height 67, crop bottom 4**,
  tkhd/avc1 1984x1080, 60.1 Mbps. Decode errors start at **MB 120 row 0** -> encoder slice data is still 120 MB wide.
  So the SPS writer patch is confirmed live; a second coded-width source remained.
- `[code]` Decrypted s03 (`0x01490000`, variant A) job-submit function at `0x01490396` reads **MB-builder struct `0xCACAC`**
  (`#4`, patched by id 121): `word[+8]` = width MBs -> `-1` packed into bits 0..6 of encoder register **`0x014E40A0 + 4*i`**;
  `word[+0x10]` = total MBs combined with `[+8]` and written to `0x014E40A4`. So id 121 feeds the encoder core width.
  `0xC7B9C+0x18/+0x14` (patched by id 122) is read in s11 at `0x0148B0AC/0x0148BB30/0x0148BC5A` for MB-count/rate math.
  Earlier UV-MB3/4/34 tests only checked SPS, not decode: they likely already widened the slice data while SPS stayed 120.
- **SPSCP2-MB34** = BF1A-UV + SPSCP2 (147) + MB4 (121) + MB3 (122): MD5 `5d39ab315ac9b5ea860ff4f0430808a8`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-main-program.bin` MD5 `b8c986ab11b3d07c3a6cb48836dba977`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether the coded slices now match the 124-MB SPS.

## SPSCP2-MB34 camera result -> SPSCP2-MB4 (drop id 122)

- `[camera]` SPSCP2-MB34 (`DSC_1659.MOV`, 90.0 MB, 258 frames, 65.2 Mbps, tkhd 1984x1080,
  SPS High 4.1 `pic_width_in_mbs_minus1 = 123`, height 67, crop bottom 4).
- Decode analysis: 170 frames have full-size packets and decode **cleanly at 124 MB row width** (geometry fix works).
  But **88 frames** (75 B, 13 P, 7 I) have ~64-67 byte type-1 NALs whose CABAC payload is all zeros
  (`00 00 03` EPB run), e.g. frame 19 `019e39106589fcc4 000003...6640`; decoding those alone gives
  `error while decoding MB 46 66` and conceals 251/272/8360 MBs by frame type. Average bitrate inflated by huge full frames.
  So the slice-width fix works, but ~1/3 frames come out as empty/skip placeholders -> suspected **id 122**
  (0xC7B9C width used by s11 MB-count/rate-control math at 0x0148B0AC/0x0148BB30/0x0148BC5A) breaking rate control.
- **SPSCP2-MB4** = BF1A-UV + SPSCP2 (147) + MB4 (121) only, no id 122: MD5 `59f609ccd3ee3c5bc523668f2407046a`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB4-main-program.bin` MD5 `1e26896971f1195904f630fea8f867d4`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether rate-control width mismatch was causing the zero-slice frames.

## SPSCP2-MB4 camera result -> SPSCP2-MB3 (id 122 only)

- `[camera]` SPSCP2-MB4 (`117D3200/DSC_1659.MOV`, 264 frames, 61.0 Mbps, tkhd 1984x1080, SPS High 4.1 123/67 crop 4):
  **no tiny frames**, packet sizes normal (B avg 213 KB, I 542 KB, P 514 KB), but 272 MB errors per clip with top
  `(121,0)=205`, `(120,0)=45` -> slices are again **120 MB wide**. So id 121 (0xCACAC MB-builder width/total) does not
  widen the coded slices; the s11 job descriptor at 0x014E40A0 is not the hardware coded width.
- Therefore **id 122** (`0xAEB12` width 0x78->0x7C stored at `0xC7B9C+0x18`, read by s11) is the actual coded-width source;
  in SPSCP2-MB34 the zero-payload frames came from adding id 121 on top (0xCACAC width/total mismatch with rate control).
- **SPSCP2-MB3** = BF1A-UV + SPSCP2 (147) + MB3 (122) only, no id 121: MD5 `031b0cc7402c4dc4759b7ae38e7a277c`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB3-main-program.bin` MD5 `68c9811a7fca4472215d4e7eb29cc1ec`,
  card `D:/D3200_0104.bin` MD5 verified. Tests 124-wide slices + SPS 124 + consistent rate control.

## SPSCP2-MB3 camera result, QP saturation diagnosis -> SPSCP2-MB34-DBW

- `[camera]` SPSCP2-MB3 (147+122 only; `117D3200/DSC_1660.MOV`, 213 frames, 58.3 Mbps, 1984x1080, SPS 123/67):
  91 tiny frames (70 B, 14 P, 7 I) again; full frames also corrupt (e.g. raw first-16 decode errors at MB 29,3 / 86,1).
  So **id 121 is also required** for clean 124-wide slices (MB-builder width+total 0xCACAC+8/+0x10 -> s03 job
  registers 0x014E40A0/A4); id 122 is needed for the coded-width state; both -> MB34 full frames clean.
- `[code]`/`[camera]` Root cause of the tiny/huge frames in MB34/MB3: **rate control QP saturation**.
  ffmpeg trace_headers slice_qp_delta: stock `DSC_1657` = 19,19,-1,19,-8,-8,-14,... (QP 11..25);
  MB34/MB3 = 19,19,-25,19,-25,... then oscillating **-25/+25** -> QP **1 / 51 extremes** (huge frames at QP1,
  ~65-byte zero-CABAC placeholder slices at QP51). Tiny NALs are valid slice headers + zero payload (`000003` runs).
  Pattern in DSC_1660: ~14-15 full frames then ~16 tiny frames, repeating (~30-frame cycle).
- Remaining width mismatch candidate: driver B config `0xC7514+4/+5` (MB width/height, derived from pixel W/H>>4
  at flash `0xADFCC..0xADFDD`) still says **120x68** while state/MB-builder now say 124x68; s11 reads 0xC7514+4/+5
  in `0x014881F8` (rate/picture-parameter math). Prior E1984/B1936 stalls came from changing pixel W itself >1920.
- **id 148 (DRVB-W124)**: s09 codec-side cave (plaintext flash 0xAA800 -> runtime 0x82A8161C): hook at driver B
  `0xADFCC` (`0580 c04d b840 1280` -> `9F8C 82A8 161C 970C`); cave loads pixel W, if ==0x780 sets value 0x7C
  (else `ASR #4`), stores to `0xC7514+4`, jumps back to runtime 0x82A84DF0. Pixel W/H +0/+2 stay 1920/1088.
  Cave bytes 28: `0580 9B0C0780 AAC0 E302 C7C0 E001 B840 C04D 1280 9F8C82A84DF0 970C`.
- **SPSCP2-MB34-DBW** = BF1A-UV + 147 + 121 + 122 + 148: MD5 `d1b2d3b7b3d833e7edb77be6f5bc3f86`,
  verify/preflash OK (0 unexpected bytes), recovery `firmware/recovery/SPSCP2-MB34-DBW-main-program.bin` MD5
  `8651b4f92072ab25b06ce1dd7ac4945c`, card `D:/D3200_0104.bin` MD5 verified.
  Tests whether aligning driver B MB counts (124x68) stabilises rate control QP while keeping 124-wide slices.

## SPSCP2-MB34-DBW camera result: stall (driver B MB-width ceiling confirmed)

- `[camera]` SPSCP2-MB34-DBW flashed: 1080p24 recording stops after ~0.5 s (same stall as E1984/B1936).
  This is caused by driver B +4 width_mbs = 124 (124*68 = 8432 > 8192) even with pixel width kept at 1920.
  Confirms the codec/recording job rejects driver B configs whose derived MB count exceeds 8192 (E1904=8092 passed,
  B1936=8228 / E1984=8432 stalled). So driver B +4 cannot be raised to 124.
- Next route: keep driver B +4 = 120 (and revert id 148), keep SPSCP2 + 121 + 122 (clean 124-wide full frames),
  and fix the rate-control QP saturation (slice_qp_delta -25/+25 -> QP 1/51) directly instead of via driver B.
- Camera recovery: card to reader, restore PLAY6B (firmware/working/D3200_0104_mod-PLAY6B.bin).

## QP clamp found -> FQP19 (constant QP 19)

- `[code]` Decrypted s11 (variant A s02) rate-control output at `0x0148C0CC..0x0148C0DA`:
  R10 is clamped to [1,51] (`C330/AA0A/EC01/C33A`, `A81A/EB01/C01A`) and then stored to the QP fields
  `0xC7BF8/0xC7BF0/0xC7BF2/0xC7BEA/...` (copied into encoder descriptor R11+0x79 and slice QP path via 0xECA52).
  MB34/MB3 clips show R10 hitting both clamp limits -> slice_qp_delta -25/+25 (QP 1/51).
- **id 149 (FQP19)** patches plaintext `0x0148C0D4` (flash file `0x58720`, ciphertext `859f380d2dca` -> `ecbf12362cea`):
  replaces `CMP #1,R10; BGE; LDI #1,R10` with 3x `LDI:8 #0x13,R10` (`C13A C13A C13A`), forcing R10 = QP = 19
  every frame (slice_qp_delta = 19-26 = -7, normal stock value).
- **SPSCP2-MB34-FQP19** = BF1A-UV + 147 + 121 + 122 + 149 (no id 148): MD5 `ccdc678033cdd220e05071607ce49b44`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP19-main-program.bin` MD5 `27a13e3a923a5e16ed9cc888e2525f54`,
  card `D:/D3200_0104.bin` MD5 verified. Tests clean 124-wide slices with stable QP (no empty frames).

## FQP19 camera result -> FQP24+SKIPFIX (id 150)

- `[camera]` SPSCP2-MB34-FQP19 (`118D3200/DSC_1661.MOV`, 213 frames, 62.3 Mbps, 1984x1080, SPS 123/67):
  slice_qp_delta counts: `-7` x124 (full frames, QP19), `+25` x86 (tiny frames, QP51), `19` x3 (startup).
  Tiny frames still 86 (B68/P14/I4), errors only on them (46,66 x68, 121,0 x4). So id 149 fixed QP on the normal
  r10 path only; 86 frames still took a separate QP=51 path.
- `[code]` That second path is in the job builder at s11 `0x0148A9B4`: when word `[R10+0x1C] == 1` it stores
  `LDI:8 #0x33,R0` (QP 51) into job byte `+0x25` (bypassing the 0xC7BF8/0xC7BFA/0xC7BFC QP fields). That is why
  those frames get slice_qp_delta +25 (51-26) and ~65-byte zero payloads. Normal path uses R10 from 0x0148C0CC clamp.
- Full frames at QP19 average 544 KB -> ~104 Mbps if all frames were kept; QP 24 chosen to land near ~55-60 Mbps.
- **id 150 (FQP24+SKIPFIX)** supersedes 149: (A) plaintext 0x0148A9BE `C330` -> `C180` (`LDI:8 #0x18,R0`, QP 24);
  (B) plaintext 0x0148C0D4 `A81A EB01 C01A` -> `C18A C18A C18A` (3x `LDI:8 #0x18,R10`, force R10=24).
  Flash file offsets 0x5700A (stock ct 99b1 -> 9b01) and 0x58720 (stock ct 859f380d2dca -> ec0f12862c5a).
- **SPSCP2-MB34-FQP24** = BF1A-UV + 147 + 121 + 122 + 150: MD5 `3d1a39b947ff7b38d4f8ab8464fcfaa8`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP24-main-program.bin` MD5 `12bdfab555fdd843899023072aade003`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether removing the QP51 sentinel makes every frame a full 124-wide frame.

## FQP24 camera result -> FQP30 (id 151)

- `[camera]` FQP24 clips `119D3200/DSC_1661..1664.MOV`: all 1984x1080, SPS High 4.1 123/67 crop 4, tkhd 1984x1080.
  1664: 237 frames, 63.5 Mbps; 1663: 231 fr, 63.5 Mbps; 1662: 66 fr, 70.5 Mbps.
  slice_qp_delta mostly `-2` (QP24, our patch) with `25` (QP51 sentinel path not covered by 0x0148A9BE patch) and startup 19.
  Full frames decode clean at 124-wide (extracted frame 10 of DSC_1662 = clean 1984x1080 image); errors only on tiny frames
  (new error MB 3,0 on QP24 tiny frames; (46,66)/(121,0) on QP51 tiny frames).
- Key insight: tiny frames are **rate-budget frame skips**; full frames at QP24 average ~585 KB -> if all kept ~112 Mbps,
  far above the recorder's ~63 Mbps ceiling, so the remaining drop mechanism skips ~40% of frames. Forcing QP prevented
  raising QP normally, so frame skipping tries to compensate. At QP19 full frames were ~544 KB (~104 Mbps) too.
- Estimate QP to land raw full-frame rate near ~60 Mbps: +5..6 QP from 24 -> **QP30 (0x1E)**, expected ~56-60 Mbps.
- **id 151 (FQP30)**: s11 plaintext 0x0148A9BE C330 -> C1E0 (LDI #0x1E,R0) [sentinel path], 0x0148C0D4
  A81A EB01 C01A -> C1EA x3 (LDI #0x1E,R10) [normal path]. Flash offsets 0x5700A (ct 99b1 -> 9b61),
  0x58720 (ct 859f380d2dca -> ec6f12e62c3a).
- **SPSCP2-MB34-FQP30** = BF1A-UV + 147 + 121 + 122 + 151: MD5 `2d47a27f2036628a700f96da3c8d1998`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP30-main-program.bin` MD5 `566c6ce101bf7899ee30ce96acacbc16`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether lower fixed QP removes all frame skips.

## FQP30 camera result (unfinalized clip) -> FQP36 (id 152)

- `[camera]` FQP30 recording `119D3200/DSC_1665.MOV`: 165,281,792 B, **no moov atom** (unfinalized),
  recording ended after few seconds / camera did not finalize; card free space 5 GB (not full).
- Parsed raw mdat directly (AVCC AUD+slice pairs; 483 frames = ~20 s, 161 MB raw -> 64.0 Mbps average):
  slice_qp_delta `4` (QP30) x388, `25` (QP51 sentinel) x91, `19` x3. Tiny zero-payload frames still ~169/482.
  Full frames at QP30 avg 539 KB (scene = detailed red/white "VANS" print), still ~104 Mbps worth -> far above
  recorder budget, so budget frame skips persist. Remuxed copy (`1665_remux.mov`) decodes full frames cleanly at
  1984x1080 (frame 10 inspected); errors only on tiny frames (MB 2,0 / 46,66 / 121,0).
- Estimate: to fit ~60 Mbps raw at this detail need ~+6 QP -> **QP36 (0x24)** (~270 KB/frame ~52 Mbps).
- **id 152 (FQP36)**: plaintext 0x0148A9BE C330 -> C240 (LDI #0x24,R0); 0x0148C0D4 A81A EB01 C01A -> C24A x3
  (LDI #0x24,R10). Flash offsets 0x5700A (ct 99b1 -> 98c1), 0x58720 (ct 859f380d2dca -> efcf11462f9a).
- **SPSCP2-MB34-FQP36** = BF1A-UV + 147 + 121 + 122 + 152: MD5 `b09c5d65031bfc3fbb84ffaabdf818b4`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP36-main-program.bin` MD5 `b84042fa144393c87b063f51e67298f4`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether QP36 drops raw bitrate below recorder budget and removes skips/crash.

## FQP36 camera result -> FQP42 (id 153)

- `[camera]` FQP36 clip `120D3200/DSC_1665.MOV`: finalized (moov present), 111.5 MB, 321 frames, 13.39 s, **65.0 Mbps**,
  1984x1080, SPS High 4.1 123/67 crop 4. slice_qp_delta `10` (QP36) x262, `25` (QP51 sentinel) x56, `19` x3.
  Still 120 tiny frames (37%); full frames avg **540 KB** (FQP30 was 539 KB) -> raw full-frame rate still ~104 Mbps,
  so budget skips persist. Frame contact sheet (0..300) shows real camera views (VANS print, red surface, monitor UI) —
  valid 1984-wide picture but dropping ~1/3 frames.
- Ambiguity: QP36 vs QP30 full-frame avg unchanged; either scenes had similar detail or our patch only changed slice-header
  QP and not the encoder core's real quantizer. **FQP42 (0x2A)** is the decisive test: if QP applies, full-frame avg
  should roughly halve (~270 KB) and tiny skips disappear; if not, need the encoder's actual quantizer field.
- **id 153 (FQP42)**: plaintext 0x0148A9BE C330 -> C2A0 (LDI #0x2A,R0); 0x0148C0D4 A81A EB01 C01A -> C2AA x3
  (LDI #0x2A,R10). Flash offsets 0x5700A (ct 99b1 -> 9821), 0x58720 (ct 859f380d2dca -> ef2f11a62f7a).
- **SPSCP2-MB34-FQP42** = BF1A-UV + 147 + 121 + 122 + 153: MD5 `9967015ceb41af070779304595b511db`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP42-main-program.bin` MD5 `e51ff1b26fc1ed457af90072393b5dcc`,
  card `D:/D3200_0104.bin` MD5 verified.

## FQP42 result + agent findings: recorder budget/skip mechanism -> B128 build

- `[camera]` FQP42 clips `120D3200/DSC_1666.MOV` (90 fr, 3.75s, 69.1 Mbps, 19 tiny) and `DSC_1667.MOV` (140 fr, 5.8s,
  67.8 Mbps, 39 tiny): both **unfinalized (no moov)**. QP42 header (delta 16) x74/x117, sentinel x13/x20; full frames
  avg 456/489 KB (vs 540 KB at QP36/30) -> changing slice-header QP barely changes frame size => not real encoder quantizer.
- `[code]` (agent research) The ~64 Mbps cap is FR's **64,000 kbit/s target** written by `0x89F9E` to work block
  `+0x1806/+0x1808/+0x1822` (16-bit kbit/s; patch 24 writes 64,000,000 bps at 0x63940). 80 Mbps test failed because
  `STH` truncates 80,000 & 0xFFFF = 14,464 kbps. `+0x1B88/+0x1B8A` are mode fields, not bitrate.
- `[code]` s09 work parser `0xAC028` converts kbit/s -> bps by LDI #0x3E8 + MULU at four sites:
  mem `0xAC0BE/0xAC0E4/0xAC136/0xAC15C` (file `0x6C0BE` etc.). Scaling these 1000 -> 2000 raises the effective target
  to 128 Mbps while FR still writes 64,000 kbit/s (no 16-bit overflow).
- `[code]` Real frame-skip switch in s11: per-frame state `0xC7B74+0x1C` = `0xC7B90`; set for frame types 2/3 when
  scheduler/resident state says drop (`0x014893B6/0x014893D0`), consumed at 5 places (QP51 at 0x0148A9BE, stack QP copy at
  0x0148AAC0, counter path 0x0148AC58, callback selection 0x0148ADA8, and **JMP 0xEBC08 bypass at 0x0148AF58**).
  Patching QP51 immediate alone never disables the skip. Two-instruction skip disable (0x55A05, 0x55A1F) is possible
  but risky if bitrate > stream-buffer capacity.
- **id 154 (BUDGET128)**: s09 file offsets 0x6C0C0/0x6C0E6/0x6C138/0x6C15E bytes `03 E8` -> `07 D0` (1000 -> 2000).
- **SPSCP2-MB34-FQP30-B128** = BF1A-UV + 147 + 121 + 122 + 151 (QP30 both paths) + 154 (128 Mbps target):
  MD5 `1892ec38a0bbe2b56e3e28514d2ac4aa`, verify/preflash OK, recovery
  `firmware/recovery/SPSCP2-MB34-FQP30-B128-main-program.bin` MD5 `088fdc82bfe9be9e3324e4f53dcfe302`,
  card `D:/D3200_0104.bin` MD5 verified. Tests whether raising the codec-side target to 128 Mbps stops frame skips;
  risk: FR stream buffer/card write may not sustain >100 Mbps (Level 4.1 bitrate non-conformant; playback risk).

## B128 camera result -> B96 (id 155)

- `[camera]` SPSCP2-MB34-FQP30-B128 failed immediately: new folder `121D3200` with two **0-byte** MOVs
  (`DSC_1666.MOV`, `DSC_1667.MOV`, 16:51:40/44), card free 4.3 GB. So scaling 1000->2000 (128 Mbps target)
  is rejected at job start / breaks s09 derived math or level validation.
- Next: **BUDGET96** scale 1500 (96 Mbps target) paired with FQP42 (full frames ~456-489 KB = ~88-94 Mbps < 96,
  so if 96 Mbps target is accepted, skips should stop).
- **id 155 (BUDGET96)**: s09 file offsets 0x6C0C0/0x6C0E6/0x6C138/0x6C15E bytes 03 E8 -> 05 DC.
- **SPSCP2-MB34-FQP42-B96** = BF1A-UV + 147 + 121 + 122 + 153 + 155: MD5 `43c023452f951d939c49f62f9a2db0ae`,
  verify/preflash OK, recovery `firmware/recovery/SPSCP2-MB34-FQP42-B96-main-program.bin` MD5 `6818133789675c8896e7a5bb88063974`,
  card `D:/D3200_0104.bin` MD5 verified.

## Agent finding: real hardware quantizer path (0x866B8 -> 0x014E653C) -> QSCALE50 (id 156)

- `[code]` Descriptor R11 (0xC785C) built in s11: +0x79 from 0xC7BF8/FA/FC (our FQP patches) is packed with +0x76..+0x78 into
  hardware word **0x014D4A44** (bits0..7 = QP byte) via s11 E104E (0x0148104E, type-4 handler 0x014813B8). That is the
  slice-level header/deblock/QP parameter word, not the encoder quantizer scale.
- `[code]` Separate quantizer path: driver-A table 0xC745C+0x1C = `[1,1,2,2,3,3,4,5,6,8,10,13,16,20,25,32,40,51,64,81]`,
  state byte 0xC7504 (s09 default 0x2D=45 at 0xAD2A0). Function **0x01486356** picks R11 (0x0148660C switch: default 0x2D;
  cases 0..3 use 0xC7505/06/07), computes table value at index R11/2-6 (even) or interpolates (odd), duplicates it into
  **0x014E653C** (and 0x014F653C bank via R9) — encoder quantizer-scale register. Not touched by FQP patches => explains
  why QP30/36/42 headers barely changed frame sizes.
- `[code]` Forcing R11 at **0x014866B8**: stock `A8CB EB02 F02F C000` (CMP #0xC,R11; BGE 0x866C0; BRA:D 0x8671C; LDI #0,R0)
  -> `LDI:8 #target,R11; BRA 0x866C0; NOP; NOP` (NOP=9FA0). R11=50 (0x32, even): index 50/2-6=19 -> table[19]=81
  (default R11=45 odd -> interpolated ~45). 81/45 ~1.8x coarser quantization -> expected raw bitrate ~90-100 -> ~50-55 Mbps.
- **id 156 (QSCALE50)**: plaintext s11 offset 0x66B8 (flash file 0x52D04): stock ct `0c743c79e236d898` -> new ct
  `679437798db98738` (plaintext `C32B E002 9FA0 9FA0`). Paired with header FQP42 (id 153) so slice QP42 matches scale ~81.
- **SPSCP2-MB34-FQP42-Q50** = BF1A-UV + 147 + 121 + 122 + 153 + 156 (NO budget scaling; stock 64 Mbps target):
  MD5 `ffb85affb80a9bfaf7b6429d35821a6c`, verify/preflash OK, recovery
  `firmware/recovery/SPSCP2-MB34-FQP42-Q50-main-program.bin` MD5 `fb7d935c1b9d7e0a47a135e5292ad390`; not yet copied
  to card (`D:` not mounted at build time).

## QSCALE50 camera result -> driver-B quantizer investigation

- `[camera]` Q50 clip `122D3200/DSC_1666.MOV`: finalized with moov, 450.4 MB, 55.055 s, 1320 frames, 63.9 Mbps,
  1984x1080 SPS High 4.1 123/67 crop 4. slice_qp_delta counts: 16 (QP42) x1109, 25 (QP51 sentinel) x208, 19 x3.
  Tiny frames 479/1320 (36%); full frames 841 avg **522 KB** (max 800 KB; median ~587 KB) - essentially unchanged from
  FQP30/36/42 runs (~456-540 KB). So forcing R11=50 at 0x014866B8 did NOT reduce the actual encoder bitrate/quantizer.
  Decode errors only on tiny frames (top MB 95,17 / 46,66 / 96,17 / 121,0). Decoded full frame 100 viewed (smooth orange
  object + out-of-focus monitor); x264 local re-encode of that decoded frame at QP42 is 10.6 KB vs camera ~500 KB packet ->
  encoder's real quantizer is still much finer than header QP42 (or not controlled by either patched path).
- `[inference]` 0x01486356 / 0xC745C path (patched) is likely driver-A/live-view; recording likely uses driver B
  config 0xC7514 and handler s11 0x01486A90..0x01487Cxx writing registers 0x014E6804..0x014E69xx / 0x014F6804..0x014F69xx.
  Agent 1 follow-up launched to identify driver-B recording quantizer register/path and exact patch; no guessy patch built.

## Agent results: dump map, runtime probe design, driver-B quantizer candidate

- `[code]` Variant-A download table at FR 0xD31A4: s01 0x01440200 len4; s02 0x01480000 len0x10000 (already complete);
  s03 0x01490000 len0x6340 (only first 0x2000 dumped; remaining 0x2000..0x633F); s04 0x01497C00 len0x400 (have);
  s05 0x01040000 len0x14C (have); s06 0x01080000 len0x5E3C, s07 0x0108B000 len0xD0, s08 0x0108BC00 len0x400
  (prior 0x0108xxxx dumps were a generic scratch pattern, not section plaintext).
- `[computed]` Low helper addresses alias by +0x013A0000: 0x000Exxxx -> 0x0148xxxx (s02), 0x000Fxxxx -> 0x0149xxxx (s03).
  So skip helper 0xF3EAA/0xF3EB4 = s03 0x01493EAA/0x01493EB4 (in next undumped s03 chunk 0x01492000), and 0xF5062 = 0x01495062.
- `[computed]` Our exfil dumps have FF holes at fixed destination offsets 0x240..0x267 and 0x1700..0x17C3 in every 8KB
  chunk (e.g., s11 source 0x01487700..0x014877C3 and 0x01488240..0x01488267 are missing). A shifted source pointer
  (e.g. 0x01487700, 0x01488240) recovers them because holes are in the destination alias, not source memory.
  CODECPROBE15 is on card for dumping chunks 0x01492000, 0x01494000, 0x01496000, plus shifted 0x01487700/0x01488240.
- `[code]` Driver-A 0xC745C/0x01486356/0x014E653C path is not used by recording (QSCALE50 camera result confirmed no effect).
  Driver-B recording path uses 0xC7514 and handler 0x01486A90..0x01487Cxx. Candidate quantizer register:
  **0x014E6958/0x014F6958** loaded from byte 0xC76B4 at s11 0x014876C2..0x014876CE (s09 init 0xC76B4=0x20 at 0xADE30;
  updated in s11 ~0x87CDE..0x8829C from encoder status/counters and F50FE math, clamp <=0x24). Missing code at 0x01487700
  and 0x01488240 is needed to fully verify; candidate patch (not built yet): force E6958/F6958=0x25 and header QP37.
- `[code]` Runtime probe **QPR2 (id 157)** designed: s09 stop hook 0xAE3F2 -> cave flash 0xAA800 (runtime 0x82A8161C),
  0x80E-byte cave writes 168 dwords to work alias 0x82000000: magic QPR2, state dwords (C7504.., C7514+0..1C, C7B9C+14/+18,
  C7BF8/FA/FC/FE, C7B90 skip flag, C7AB4+24..2B, C785C desc fields), sweep 0x014D4A00..4A67, halfword regs
  0x014E653C/F653C, 0x014E/F40A0..B8, driver-B 0x014E/F6800..6998 (52 addrs both banks), marker QPR2 at work+0x1BA0.
- Build **SPSCP2-MB34-QPR2** = BF1A-UV + 147+121+122+157 (P0, no FQP/QSCALE/budget): MD5
  `3620dcc5a543f4069979c4f6baae029a`, verify/preflash OK, recovery `SPSCP2-MB34-QPR2-main-program.bin` MD5
  `4b1ff1f09f649e6773ecbdb22ec262cb`; saved in experimental, not yet on card (card currently CODECPROBE15 for dumps).

## Dumps captured + skip/scheduler agent findings

- `[camera]` CODECPROBE15 dump chunks captured: `evidence/usb/decrypted/s03_01492000.bin` (MD5 96dadf4ce58190dd02b0ce6be9e7da5c),
  `s03_01494000.bin` (78210d784f66fa1bb197d3cf9ef090bb), `s03_01496000.bin` (c4c6532a124af98086df168c132095ca),
  `s02_shift_01487700.bin` (f743fd634c936725c3cf8b62b14614d9), `s02_shift_01488240.bin` (f4634d247e58713ec42ba2209c7c0304),
  `s03_shift_01492240.bin` (aaaacaf207ff574bab1270c3bd4d5fc4), `s03_shift_01493700.bin` (d064d8cd9e96fa165546cc335e63f930).
  All valid s03 (0x01490000..0x0149633F) plaintext + the exfil-hole bytes of s11 are now recovered.
- `[code]` Skip/scheduler agent: per-frame function starts 0x014891DA; frame types 2=P,3=B,0/1=I (I always clears skip).
  Skip flag 0xC7B90 set for P if helper 0xF3EAA()==1 (call at 0x148893B4..BC), for B via indirect callback
  ([0xC7AB4+0x0C]) at 0x148893CA..D6. When skip=1, s11 writes QP51 sentinel at 0xC7AB4+0x25, jumps via
  0x0148AF58 -> 0x0148BC08, skips normal descriptor 0xC785C submit (0x0148104E), and sends 0x24-byte skip records
  to 0xF4674 (0x01494674) with width*height*51 estimates. The 65-byte zero slice is produced downstream, not in s11.
  Minimal skip-disable: plaintext 0x014893B9 0x10->0x00 (file 0x55A05 ct C5->D5) and 0x014893D3 0x10->0x00
  (file 0x55A1F ct 09->19). Risk: unskipped ~100Mbps stream may overflow recorder buffer.
- `[code]` Agent 8192 audit: no explicit 8192/0x2000 guard in intact readable s09/s11/s03; width*height math is 32-bit.
  Only 0x2000 constant is C750C=0x2000 (s09 0xADE3A), read at 0x01488236 before the driver-B C76B4 update code now dumped.
  Possible guard in helper 0xF5062 (now dumped at s03 0x01495062) or hardware. Rate-control decoupling patch sites listed
  (main QP divisor 0x148C008/016 etc.), not built.
- QPR2 probe build `SPSCP2-MB34-QPR2` copied to card (MD5 3620dcc5a543f4069979c4f6baae029a).

## QPR2 live snapshot + analysis of recovered s03/driver-B code

- `[camera]` QPR2 probe run on P0 (SPSCP2-MB34): evidence/usb/qpr2_work.bin (MD5 c2a7536e5b46721c61545e9bb7d54022),
  magic+marker QPR2. At stop: C7B9C+18=0x7C, +14=0x44; C7514 pxW/H=0x780/0x440, +4/+5=0x78/0x44;
  skip flag C7B90=0; C7BF8/BFA/BFC/BFE=1,1,1,0x2D; C7504..7 bytes=01 01 01 01;
  0x014E653C/F653C read 0; 0x014E40A0..B8 read 0; 0x014E6958/F6958 read FFFF (write-only/reset at stop);
  0x014D4A44=0; 4A10=03020001,4A14=01010000,4A28=02000101,4A64=00FCFA01.
  QPR2 descriptor slots were off by 4 (builder base R11=0xC7860 vs C785C) and missed CACC8/C76B4/C750C.
- `[code]` Recovered driver-B code at 0x01487700 (register setup: 0x014E696C=8, 0x014E6970=1; 0x014878.. control)
  and 0x01488240: C750C_new = (3*C750C + ((40-newVal)<<8)) >> 2; C76B4 = C750C>>8; clamp C76B4 [4,40];
  newVal = clamp(0..0x24) from function 0x14881F8 (reads driver B width/height + hardware stats 0x014F6Axx/6Axx and F50FE).
  C76B4 loaded to register 0x014E6958/F6958 at 0x014876C2..CE; candidate QP-domain register (values init 0x20, range 4..40),
  not yet proven as quantizer.
- `[code]` s03 helpers: 0xF3EAA is getter for byte 0xCACC8; 0xF3EB4 sets it. Visible s11/s09 code only sets CACC8=0 or 2
  (skip decision for type2 reads ==1); writer of value 1 not found in decrypted code (possibly downstream/hardware or
  s06-s08 which prior dumps showed as zeros/generic pattern at 0x0108xxxx). 0xF5062/0xF50FE/F50B0 are software division
  routines (DIV0S/DIV1 loops), not 8192 guards. 0xF4674 is queue push for 0x24-byte records (max 0x32 entries).
- Next camera test: QP37 build (id 158) forces 0x014E6958/F6958=37 + header QP37; ready in experimental.

## QP37 result -> QPR3 live per-frame probe (id 159)

- `[camera]` QP37 clip `123D3200/DSC_1675.MOV`: unfinalized (no moov), 296.5 MB, 866 frames (~36s), 65.7 Mbps,
  SPS 123/67; slice_qp_delta 11(QP37)x735, 25(QP51)x127, 19x3; tiny 263/866 (~30%); full frames avg 492KB (vs 522KB).
  Forcing 0x014E6958/F6958=37 did not reduce frame sizes => not the real quantizer control.
- `[code]` QPR3 probe design: s11 hooks at 0x0148104E normal submit (filter R5==0xC785C) and 0x0148BC08 skip path to
  s09 cave flash 0xAA800 runtime 0x82A8161C (normal) / 0x82A817E4 (skip). Normal bank work+0x1BA0 magic QPR3, counter,
  C76B4, C750C, C7504, CACC8, C7B90, C7AB4+24..28, C7BF8/BFC, corrected descriptor +76..7B (R11 base 0xC7860),
  C7514, C7BB0/BB4, frame type, 0x014D4A44, 0x014E/F6958, 0x014E/F653C, setup regs 695C/696C/6970, stats F6A8C..6B2C.
  Skip bank work+0x1C30 magic QPS3, counter, CACC8, C7B90, C7AB4+24..28, C76B4, C750C, C7BF8/BFC, frame type,
  desc, 4A44. Cave 0x292 bytes at file 0x6A800 (stock zeros). Hooks file 0x4D69A, 0x58254.
  Read work at FR 0xC089D3A0 len 0xE0 (alias +0x1BA0..+0x1C7F).
- Build **SPSCP2-MB34-QPR3** = BF1A-UV + 147+121+122+159: MD5 `cebaa0e1a7b0eaf9f98af43bd1a10dd1`, verify/preflash OK,
  recovery `SPSCP2-MB34-QPR3-main-program.bin` MD5 `fc02c5c19418dcb157e46e31d4d48bc9`, copied to card.



## BMIN40 (id 160): driver-B 0x014E696C 8 -> 40

- `[camera]` QPR3 (id 159) froze the camera when record was pressed; QPR3 was not run further and remains a probe-only dead end.
- `[code]` Encoder-parameter agent correction: descriptor QP/slice word is `0x014D4A64` (not `4A44`), packed from
  `desc+0x7A..0x7D` = `(C7AB4+0x26 & 3)<<24 | (C7AB4+0x27)<<16 | (C7AB4+0x28)<<8 | slice-QP`. `C7AB4+0x27/+0x28`
  behave like bounded signed deblock/slice offsets. `0x014E6958/F6958` is written only once at recording start from
  C76B4; the later C76B4 update never rewrites hardware 6958.
- `[code]` Driver-B setup writes `0x014E6968=40`, `0x014E696C=8`, `0x014E695C=3000`, `0x6970=1`. Strongest untested
  real-quantizer candidates are these limits and the per-frame `C755C` -> `0x014E/F6994` 6-bit signed table path.
- Patch **id 160 BMIN40**: s11 plaintext `0x0148770A` (`LDI:8 #0x08,R1`) -> `LDI:8 #0x28,R1` (8 -> 40); container
  block-1 file 0x53D56 bytes `D0 08` -> `D2 08`.
- Build **SPSCP2-MB34-BMIN40** = BF1A-UV base + 147 + 121 + 122 + 160: MD5 `2b03eceab33d08a33e6740a0d5ff2781`,
  verify-image focused (PLAY6B + new build) ALL CHECKS PASSED, preflash OK, recovery
  `SPSCP2-MB34-BMIN40-main-program.bin` MD5 `83b5d1a16552d9d0246cbb2c8518d1e2`, copied to card
  `D:/D3200_0104.bin` (MD5 matches). Camera test pending.

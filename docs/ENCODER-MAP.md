# Encoder coded-size map — consolidated findings (2026-12-28, six read-only agent reports)

Scope: where the H.264 coded size (1920x1088 / 1280x720) comes from, what is proven, what is
black-box. Sources: temp reports `bigger-file/agents/A-encblock.md` .. `F-reqpath.md` plus
camera results in `docs/BIGGER-FILE-TEST.md`. Tags: `[code]` static disassembly/bytes,
`[camera]` camera test, `[inference]`, `[unknown]`.
`mem = file offset + 0x40000`.

## 1. The chain from mode to coded size

1. FR mode select `[0x9D290934]` -> `0x72F54` -> `0x64400/0x64A36` -> `[0x9D28A658]`
   (0=1080p24, 1=720p60). `[code]`
2. Recording start `0x64D08` -> `0x6A16E` -> `0x89F9E` writes work-area job block
   `+0x1804..+0x1B9E` (`+0x180A=0400/0502`, `+0x1B88=0002/0105`, `+0x1B8A=0615/0F15`, bitrate
   kbit/s fields). `[code]`/`[camera]`
3. Per-frame encode requests (`0x64FB0`, 24 B; `0x65374->0x6A418->0x897A2` work ring slot) carry
   only seq/flags/status/PTS — **no width, height, pitch, address or size**. Doorbell via
   `0x89660` (`0x50010008=0xA680`, `0x50018050=0x0100`). `[code]`
4. Readable codec-control block (flash `0xA91E4..0xB1400`; code `0xAB1E4..0xB13FC`; linked for
   RAM `0x82A82000`, delta `0x829D6E1C`): `0xAC028` reads the work job block through resident
   getter `0xE58C4(addr, mask, shift) = (be32[addr] >> shift) & mask`; `+0x1B88` low nibble
   (`2`/`5`) -> table `0xF5568` -> enum `1/5/6` stored at object `0xC727C +0x98`. `0x180A` and
   `0x1B8A` are never read by the block. `[code]`/`[camera]`
5. The block has **four independent preset copies** of the coded W/H, all keyed by the same
   `obj+0x98` enum, all with the same case order (case 0 = 1440x1088, case 1 = 1920x1088,
   case 4 = 1280x720): `[code]`

   | # | function | dispatch table | 1080p body | values | store |
   |---|---|---|---|---|---|
   | 1 | `0xAD2C8` driver A | `0xF56EC` | `0xAD332` | `0x780, 0x440` px | `0xC745C+0/+2` |
   | 2 | `0xADE6C` driver B | `0xF57E4` | `0xADECC` | `0x780, 0x440` px | `0xC7514+0/+2` |
   | 3 | `0xAEA9C` control step | `0xF5E38` | `0xAEB12` | `0x78, 0x44` MB (`W>>4, H>>4`) | `0xC7B9C+0x18/+0x14` |
   | 4 | `0xB1158` MB builder | `0xF61D8` | `0xB11F6` | `0x78, 0x44, 0x1FE0` MB + total | `0xCACAC+8/+0xC/+0x10` |

6. Driver A/B builds register/queue configs (driver A -> `0xE612A/0xE6172`; driver B -> queue
   `0xC755C`/tables `0xC783F`, calls `0xF5062`, `0xE7528/48/5E`, writes `0x014E6804=0`). `[code]`
7. FR recording core (`0x654EC` -> `0x657FA` parses codec-returned packets -> `0x65AA4` finds
   NAL type 7/8 and memcpy's SPS/PPS verbatim -> `0x66B42` -> `0x68AAA` builds avcC ->
   `0x82534` raw box write). **FR never builds or edits SPS bits.** Container `tkhd`/`avc1`
   dims come from a separate FR table (`0x668DE`, 1920x1080 etc.). `[code]`/`[camera]`
8. SPS bytes observed: 1080p `27 64 00 29 ad 00 ec 07 80 22 7e 5c 05 b8 08 20 32 00 00 07 d2 00 01 77 01 08`
   (High 4.1, 119/67 MB, crop bottom 4); 720p (width 79, height 44, no crop). Not present
   anywhere in the decoded image -> derived at runtime encoder-side. `[camera]`/`[code]`

## 2. What camera tests already settled

- Patched #1 (id 118 A1984), #2 (id 117 E1904), P1A pools/resize/job params/geometry registers +
  #1 (BF1A-UV ids 103-106,108,109,120): clean recording, SPS stays 1920x1088; container 1984x1080.
- #2 at 1984 stalls recording (E1984/BF1A2-rec); at 1936 stalls (B1936); 1904 works (E1904) ->
  a 120-MB/1920-column ceiling tied to driver B / helper `0xF5062`.
- **Untouched until now: #3 and #4** (MB-unit presets). Candidate builds UV-MB4 (id 121 = #4),
  UV-MB3 (id 122 = #3), UV-MB34 (both), all on the camera-proven clean BF1A-UV base.

## 3. Codec firmware download / encryption `[code]`

- 16 contiguous sections `0x8C648..0xCD224` (boundary table `0x4490FC..0x44913C`, no reader found).
  s09 `0xA91E4..0xB1400` (0x821C B) is the readable block above, loaded by download table A
  extra record `(0x80A80000, 0x821C)`. The other 15 sections (231,872 B) are statistically
  uniform (entropy 7.999, chi2 278/255, no repeats) = encrypted codec payload sections:
  - Table A `0xD31A4` (8 records) + extra `0xD31E4` -> sizes s01..s08 (+s09);
  - Table B `0xD31EC` (8 records incl. 8th `0x0108BC00/0x400` @`0xD3224`, missed by old docs) ->
    sizes s10..s16;
  - Table C `0xD322C` (6 records) + downloader `0x88F7E` (no static caller) `[unknown]`.
- Keystream reuse proof: ciphertext equal-byte rate at equal *cumulative* offset across variant A
  (s01..s08) and variant B (s10..s16) is 2.39% vs 0.39% random (6.1x), all 11 predicted overlaps
  elevated, exact 0x5C lag for first-record length difference; no within-section autocorrelation
  -> synchronous stream transform over the concatenated records, one keystream reused by both
  variants, indexed by cumulative offset. CipherA XOR CipherB = PlainA XOR PlainB available
  (~114 KB); plaintexts agree 2-10%. Keystream generator/key/cipher `[unknown]` (no decrypt
  code in FR; downloader `0x88D7E`/`0x88D68` and `0x88F7E` copy words verbatim to staging
  `0x67030000` after writing target to `0x67020010`; boot regs `0x50010100/120/130/134`,
  constants `0xF5EB8684`, `0xA4CFC248`).
- Source pointers `0x9D325EA0/0x9D325EC4` have no writer in main asm; boot/resident region
  `0xE0000-0xFFFFF` is all `FF` in the image (resident.bin partial; its library does not match
  the block's helper calls: `0xF5062` FF, `0xE58C4` body mismatch). `[code]`/`[unknown]`

## 4. Status of the black box

- SPS is emitted by the codec CPU (encrypted firmware sections; not disassemblable here) from
  the preset it consumes. #1/#2 patched -> no SPS change. #3/#4 are the last unpatched
  readable preset copies and the only remaining in-block candidates for the coded size.
- If #3/#4 also leave SPS at 1920x1088, the coded size is fixed inside the encrypted codec
  program/ROM; the only route then is decoding/decrypting those sections.

## 5. Runtime USB read of codec download pointers (2026-12-28 09:29) `[camera]`/`[code]`

- RAM `0x9D325E80..0x9D325F3F` dumped via USB while camera ran UV-MB34 (`evidence/usb/20261228-092923-9D325E80-C0.bin`):
  - Variant-A source table `0x9D325EA0` (BE32): `0x8C648, 0x8C64C, 0x9C64C, 0xA298C, 0xA2D8C, 0xA2ED8, 0xA8D14, 0xA8DE4, 0xA91E4`
    = the first 9 section start addresses (s01..s08 + s09).
  - Variant-B source table `0x9D325EC4` (BE32): `0xB1400, 0xB1460, 0xC1460, 0xC2510, 0xC2910, 0xC2E38, 0xCAE38, 0xCD224`
    = the other 7 section starts + end 0xCD224.
  - `0x9D325EEC` = `0xC089B800` (codec work base).
- So the downloader copies the flash/image section bytes verbatim from their in-image addresses; no RAM plaintext copy exists. No FR-side decryption: the encrypted bytes go to the codec as-is.
- USB read of codec windows `0x67030000` and `0x67020000` returns all zeros (not readable through FC01).

## 6. Where the pointer tables come from (agent G, `[code]`)

- Early start-up copy loop `0x40994`–`0x409B6` copies `0x127B8` bytes from flash `0x436A94` to RAM
  `0x9D313838`; the boundary table at flash `0x4490FC..0x44913F` lands at RAM `0x9D325EA0..0x9D325EE3`
  (17 entries split into variant-A table 0x9D325EA0 and variant-B 0x9D325EC4). The rest of the copied block
  is the boot-time RAM image (resident config area).
- Fields `0x9D325EE4/EE8` are written by `0x894AE`; `0x9D325EEC..0x9D325F0C` by `0x87CBA`; counters/flags after.
- So the download pointers are static flash addresses of the encrypted sections themselves; resident/loader code does not decrypt them.

## 7. Cryptanalysis of the encrypted codec payloads (agent H, `[computed]`/`[inference]`)

- Transform: byte-wise XOR with a single keystream indexed by cumulative offset over the concatenated
  A payloads (s01..s08, 0x1CB9C B) and B payloads (s10..s16, 0x1BE24 B). XOR model G/df=1.014 fits;
  additive rejected (G/df=3.88). Alignment equality 2,729/114,212 = 2.389% vs 0.391% random.
- D = C_A xor C_B = P_A xor P_B has FR code-like byte statistics (correlates 0.895 with s09 code
  histogram) -> plaintexts are two distinct FR-family 16-bit code/data builds.
- Partial break: in cumulative 0x10DD0..0x10F60 (400 B) and 0x11110..0x11980 (2160 B), D is valid FR
  code (unigram/bigram scores, best XOR shift 0), so one variant has zero plaintext there (most
  likely B: s12 internal 0xD70..0xF00, s13 whole, s14 internal 0..0x470). This recovers ~0xA00 B of
  A s03 plaintext and 2,560 candidate keystream bytes (K=C_B). More fragmented code-like D regions
  exist (0x15810.., 0x15EE0.., 0x1BAE0..).
- Keystream tests on 2,560 B: uniform (chi2 239/255), no period <=1080, no 3-gram repeat, BM linear
  complexity N/2, no match to 294 tested PRNG/RC4/SHA-counter constructions or the boot constants.
- Verdict: transform characterised, partial plaintext/keystream recovery via zero blocks; full key
  generation remains `[unknown]` (likely hardware/standard cipher). Recovered plaintext can be
  extended where zero blocks exist (follow-up H2 running).

## 8. Follow-up plaintext recovery (agent H2, `[computed]`/`[code]`)

- Recovered 4,292 bytes of codec FR plaintext in 10 contiguous segments (cumulative 0x10AC0..0x1BC1C):
  4,000 B under B-zero (K=C_B) and 292 B under A-zero (K=C_A). Proven ownership: S02/S03 = A code
  (S02 calls 0x01491360 in S03), S09 = B s15 code.
- Identity: codec-side API/control code (calls low-memory helpers 0x000E/0x000Fxxxx, walks tables
  0x000C8174/0x000C9244/0x000CA11C, writes 0x014E49xx fields) — not codec math.
- No geometry/preset constants (1920/1088/1280/720 etc.) or SPS-like patterns in recovered plaintext.
- 236 AES-CTR/ChaCha20/XTEA/SPECK candidate streams from boot-constant keys/IVs: all negative.
- Keystream generator/key remains `[unknown]`.

## 9. Deeper keystream / decrypt-path search (agents I and J, `[code]`/`[computed]`)

- J: stronger phase-split 16-bit FR word model found no new large plaintext segment (net +~16-24 B
  confirmed, ~90 B probable, up to 257 B possible in a constant-fill 0xC0 region). A/B plaintexts
  share no long identical code. ~168,900 cipher/PRNG constructions tested against the recovered
  keystream (hash counters/HMAC/AES modes/ChaCha/Salsa/RC4/SPECK/SIMON/XTEA/PRESENT/XXTEA/MT/PCG/
  xoshiro/xorshift/splitmix/LCG/LFSR128/CRC/offset hashes, 99 key materials): all negative.
  K statistics: uniform (chi2 263.8/255), BM linear complexity ~N/2, no repeats -> consistent with a
  real cipher / hardware generator, not a weak PRNG.
- I: block0 (`a830m010300.bin`) = big-endian MIPS32/MIPS16e RTOS firmware with quantizer/VLC-like
  tables; no codec MMIO refs, no boot constants, no 0x9D325E.. refs, no cipher routine. Readable
  resident range has no codec/crypto logic. Main code uses boot constants 0xF5EB8684/0xA4CFC248
  only at 0x88CBC; download copy loop 0x88D68 is verbatim. FR XOR routine 0x1A0EFE is unreachable
  from the download path and does not match recovered K.
- Verdict: decryption happens inside codec hardware/firmware after the 0x67030000 transfer (or via
  an unknown loader/DMA/other-CPU path). No readable code decrypts the payloads; key/generator `[unknown]`.

## 10. RAM search for a plaintext/keystream copy (2026-12-28 10:49, `[camera]`)

- Dumped FR-readable RAM 0x9D200000..0x9D400000 in 64 KB chunks via USB (`evidence/usb/20261228-1049*`),
  plus work area 0xC089B800..0xC092E000 earlier dumps; searched for 16-byte probes from the 4,292 B
  recovered codec plaintext, recovered K chunks (K_A/K_B), and encrypted section prefixes.
- Result: **0 hits** (no plaintext copy of the codec program, no keystream table, no encrypted sections
  in FR RAM/work area). Unmapped addresses read back as fill patterns (FF/EF etc.), not data.
- `0x67030000`/`0x67020000` codec windows read zeros; codec-private RAM is not mapped into FR FC01 space.


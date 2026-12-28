# USB RAM reads — what the camera memory shows (2026-12-28)

Status: live camera reads on 2026-12-28 with `tools/usb-read/UsbRead.exe` while the camera ran
patched builds (`BF1A2-rec` / `PLAY6B`). Evidence files are in `evidence/usb/` (not in git).

## Rule and tool

- Owner decision 2026-12-28: read-only memory reads with `tools/usb-read/UsbRead.exe` are allowed
  on any build (including ids >= 53 and hook 100). The tool sends only `0xFC01` (enter service
  mode), `0xFE34` (read memory) and `0xFC02` (exit service mode). Flash/settings-write commands
  (`0xFC32`, `0x2072E0`, `0x20736A`, `0xFDB1`/`0xFEB1`) stay forbidden. See `README.md` rule 2.
- Tool changes (`tools/usb-read/UsbRead.cs`, exe rebuilt): non-stock builds are allowed for
  `read`/`dump`/`watch` (prints a stock-check line only); `FindCamera` matches `D3200` only
  (the SD-card reader also has the volume label `NIKON` and is not the camera).
- Usage: `UsbRead.exe list` (no command sent), `UsbRead.exe read <folder>` (check bytes, buffer
  size, bitrate, exit code, `0x9D290000` 0x2000, `0x9D313600` 0x60, ring if set, codec
  `+0x1C00` 0x100), `UsbRead.exe dump <folder> <hexAddress> <hexLen>`.

## Recording failure on BF1A2-rec (id 116, twin encoder driver width 1984)

Facts read from the camera after a failed 1080p24 attempt (`DSC_1618.MOV`, 0 bytes) and, for
comparison, after a successful 720p60 recording (`DSC_1619.MOV`):

| Item | failed 1080p | successful 720p60 |
|---|---|---|
| build bytes `0xAD332` / `0xADECC` | `9B00 07C0` / `9B00 07C0` (BF1A2-rec) | same |
| `0x35C700`, `0x1A294A` | `07C0`, `C000` | same |
| `[0x9D28FC28]` codec work base | `0xC089B800` | `0xC089B800` |
| work `+0x1804` / `+0x1806` / `+0x1808` | `0001` / `FA00` / `FA00` (64000 kbit/s) | same (720p mode bytes at `+0x180A` differ) |
| work `+0x1C80..+0x1C8F` codec status | `FF FF FF FF FF FF FF FF  00 x 8` | identical |
| work request slots `+0x000..+0x240` (9 x 0x40) | slots 0-5 left: id 1..6, byte `+4` = `0x01` (in-use bit set) | all 9 released; `+4` = `0x0200..`; ids `0x265..0x26c` |
| work `+0x1600..+0x16E8` sync/counter block | all zero | filled (0..0x21, then 33) |
| event flag 0x37 (`0x68001D84 + (0x37-1)*16 + 8` = `0x680020EC`) | `0x00331107` | `0x00330307` |

Event flag table indexing: ROM table `0xD42C8` holds for each id a RAM pointer; id `0x37`
points to `0x680020E4`; flag bits at `+8` = `0x680020EC` `[code]` + `[camera]`.

Event flag 0x37 bits seen in the movie tasks `[code]`:

- `encode_cc` start (`0x64E72`) sets `0x10000`; `encode_ent` start (`0x65524`) sets `0x100000`.
- Wait/stop checks: bit `0x800` logs "receive watch dog timer event" (`0xCF764` / `0xCF604`),
  bit `0x1000` logs "receive force stop event" (`0xCF738` / `0xCF5D4`).
- `encode_cc` at `0x64FBA` sets bit `0x1000` when `0x65374` returns an error for the
  **ribery encode request** (`0xCF6A8`). `0x65374` -> `0x6A418`: `0x897A2` (infotable_vraw_set,
  log `0xD1C04`) or `0x8911C` (fifo_vraw_encreq_set, log `0xD1BDC`); `0x897A2` returns `0xFE`
  when the request slot's byte `+4` bit 0 ("in use") is set.
- `encode_ent` error branches (`0x655FE`, `0x65624`, `0x656A8`, `0x656D2`) also set bit `0x1000`.
- `encode_cc` sets bit `0x200` on its normal end checks (`0x65014`, `0x65034`).

`[inference]` from `[code]` + `[camera]`: the failed 1080p attempt hit the **error / force-stop**
path (bit `0x1000` set, `0x200` clear, watchdog bit `0x800` clear): the codec never retired the
first 6 submitted frames (slots stay in-use, sync block stays zero), a later submit is rejected
(e.g. `0x897A2` slot in use), `encode_cc` raises the force stop, and recording stops after ~0.5 s.
Not a watchdog timeout. The exact log text is discarded because logger `0x197C28` is an empty stub.

## Playback failure read (older 1080p clip)

After a failed in-camera playback on `BF1A2-rec` (clip metadata in RAM: 1920x1080, timescale
30000/1001; older clip):

- `0x9D29096C` = **4** (read or decoder error).
- Codec work status `0xC089B800 + 0x1C80..0x1C8F` = **all 00** (no codec interrupt error latched).
- Result ring at `[0x9D31364C] = 0xC089C400` (9 x 0x60): 9 records, PTS at `+0xC` =
  `0x521D, 0x5606, 0x59EF, 0x5DD8, 0x61C1, 0x65AA, 0x6993, 0x6D7C, 0x7165` = 21021..29029
  -> frames 21..29 at timebase 1001 (last delivered frame 29).
- Decoder ring pointer `[0x9D313620] = 0xC089C000`; parsed MOV atom tree at `0x9D1AE000` /
  `0x9D1B0000`; codec SPS/PPS config around `0x9D1ACB28`.
- Stop right after frame 29 (just before the next 6-frame group at frame 30) is consistent with
  the known `decode_read: stream size over` case (next group > 3 MB playback buffer) or another
  FR-side read/submit error; exact branch not proven (logger stub). The exit-4 branches are
  listed in `docs/PLAYBACK-CHAIN-TRACED.md` section 2.

## Notes

- The camera was left on `BF1A2-rec` (failed build) after these reads; restore `PLAY6B` from
  `firmware/working/D3200_0104_mod-PLAY6B.bin` for normal use.
- 0x50014xxx codec registers read as all zero via USB memory read (0x50000118 reads real values),
  so codec register read-back semantics through FC01 are `[unknown]`.


## E1984 control build read (2026-12-28)

After E1984 (PLAY6B + id 116 only, no P1A edits) failed 1080p ("same result", ~0.5 s):

- build bytes: `0xAD332 = 9B00 0780` (driver A stock), `0xADECC = 9B00 07C0` (driver B width 1984);
  failed file `102D3200\DSC_1623.MOV`.
- work request ring `+0x000..+0x240`: 6 stale slots ids 1..6, byte `+4 = 0x01` (in use), `+0xC` =
  `0x0ea90003, 0x1d530002, 0x2bfd0001, 0x3aa70000, 0x49500003, 0x57fa0002` (same as BF1A2-rec failure).
- work `+0x1600..+0x16E8` all zero; `+0x1804..` encoder params written (`0001/FA00/FA00`).
- codec status `+0x1C80..+0x1C8F` = `FF x 8, 00 x 8`; event flag 0x37 = `0x00331107` (bit `0x1000`,
  no `0x200`, no `0x800`).

`[inference]` The 1984 job is rejected/stalled by the codec even with the clean PLAY6B FR side, so
it is not a P1A FR-side inconsistency. Next probe: driver B width 1904 (id 117, build E1904).

## Codec work-area full map, 1080p vs 720p (2026-12-28, PLAY6B)

After one good 1080p24 clip and (second pass) one good 720p60 clip on PLAY6B, the whole readable
codec work area was dumped via USB: base `0xC089B800` (register `0x50014930` -> `work+0x2000`,
size `0x90800`), offsets `0x0..0x92800` in 0x10000 chunks (`evidence/usb/20261228-025847..025900`
= 1080p, `20261228-030004..030006` = 720p, private). Mode confirmed in both: `+0x180A` = `04 00`
(1080p) vs `05 02` (720p), `+0x1B88` = `00 02 06 15` vs `01 05 0F 15`.

Layout `[camera]`:
- `+0x0000..+0x1500`: ring of 0x40-byte records (per-encode-request status entries: sequence
  value, flags, timestamps, buffer addresses/pointers). Content differs per clip (runtime data
  only; 1080p entries not sequential, 720p entries sequential).
- `+0x1500..+0x1600`: end of ring / per-job entry (`+0x15EA` etc. pointers/counters).
- `+0x1600..+0x16F0`: counter array (`1..N`), rest `FF` up to `+0x1800`.
- `+0x1804..+0x1B9E`: FR-written encoder job params (`0x89F9E` writer). Only mode-dependent
  fixed fields in the whole work area: `+0x180A/+0x180B` (`04 00` vs `05 02`) and
  `+0x1B88..+0x1B8B` (`00 02 06 15` vs `01 05 0F 15`); runtime status counters `+0x1841..+0x1853`.
- `+0x2000..+0x92800`: large codec data area, NOT mode descriptors. Three updated segments of
  `0x16000` at `+0x2000`, `+0x32000`, `+0x63000` (structured records, ~half bytes differ between
  1080p and 720p, ~30% fill `0x22`); the gaps `+0x18000..+0x31FFF`, `+0x48000..+0x62FFF`,
  `+0x79000..+0x927FF` are byte-identical between the two recordings (constant tables/leftover
  data, includes small values in text-like blocks). No 16-bit 1920/1088/1280/720/960/544 field was
  found outside these data tables.

`[camera]` Conclusion: the work area handed to the codec contains no resolution/pitch/stride
descriptor beyond the already-known FR job params; changing FR job params (BF1A-rec) moved the
container and pool stride but not the H.264 SPS. The coded-width selector is not in this work area.

# Full-capacity FAT32 card and the slow boot (2026-12-29)

Status: investigation complete on cause; mitigation decision pending.

## Summary

The new 256 GB SDXC card was wiped and formatted as a single full-capacity MBR
primary FAT32 partition (start LBA 2048, type `0x0C`, 512 B sectors, 64
sectors/cluster = 32 KiB clusters, 60,989-sector FATs, 7,806,573 clusters, label
`NIKON`, 255.8 GB). The camera accepts it and records, but **every boot takes a
long time**. Two independent read-only agents traced the cause:

- `[code]` The **resident loader** scans all of FAT1 on every FAT32 mount to
  count free clusters: `0x8008B3AA` mount -> `0x8008B008` -> `0x8008A7F2` ->
  `0x8008A66E`. For this card: **60,989 FAT1 sectors (~29.8 MiB)** read in
  **15,248 four-sector reads** plus one root-directory sector read.
- `[code]` The **main firmware** scans all of FAT1 again after mount to count
  free clusters: `0x267E2C` mount -> `0x2687BE` -> `0x268882` -> `0x2683A0` ->
  `0x25EF44` -> `0x25E8D6`. It reads the same 60,989 sectors in **32-sector
  (16 KiB, 4096-entry) chunks** (~1,906 reads).
- `[emulator]` A run of the loader scan with the exact 255.8 GB geometry
  showed 15,249 read calls / 60,990 sectors and ~79.55M emulated ticks to the
  last FAT1 chunk.
- `[inference]` Each boot therefore reads ~60 MB of FAT and checks ~15.6M FAT
  entries, about **8x** the work of a 32 GB/32 KiB-cluster card (~4 MiB FAT).
  That is enough to explain "normal" vs "very long" without any other cause.

## What does NOT matter

- `[code]` Both scans test only `entry == 0` (or count zero entries). They do
  not read FAT[1]/dirty flags, FSInfo free count, backup FSInfo, `DCIM`,
  `NIKON001.DSC`, `System Volume Information`, or unfinalized MOVs.
- `[inference]` Cleaning FAT[1] to `0x0FFFFFFF`, fixing FSInfo/backup FSInfo,
  deleting unfinalized clips or removing SVI will not reduce boot time.

## Limits and recovery implications

- `[code]` Loader maximum cluster size is 32 KiB: `0x8008B186` computes cluster
  bytes and returns error `0x80002011` if > `0x8000` (`0x8008B2DC-0x8008B2F4`).
  64 KiB clusters are not loader-supported.
- `[code]` Resident loader code (`0x800813D0-0x8008C1FF`) is copied from
  on-camera flash `0xE254C`/`0xE2024`. In the stock D3200 1.04 update file the
  entire `0xE0000-0xFFFFF` range is **131,072 bytes of `0xFF` filler**; the
  normal updater only writes `0x40000-0xDFFFF` and `0x100000-0xCBFFFF`.
  Therefore a loader patch placed in the normal update file is a **no-op on the
  camera**, even if the update container CRC/checksum is recomputed.
- `[code]` The only way to change resident loader bytes is `L830????.BIN`,
  which rewrites all resident recovery code with no content check and cannot
  be restored by normal update/R830. Project rules forbid it.

## Designs evaluated

### Main-firmware FSInfo fast path (designed, emulator-proven)

- `[code]/[emulator]` Single site `0x268460`: `LDI:32 #0x25EF44,R12` ->
  `LDI:32 #0xAA6400,R12` (6-byte change; outside protected ranges).
- 206-byte cave at `0xAA6400` (stock `0xFF` tail): only for FAT32 normal mount
  return `0x268886`; validates primary FSInfo signatures, reads LE free count
  at `+0x1E8` and next-free at `+0x1EC`, writes `drive+0x20` and hint like
  `0x25E8D6`; falls back to original `0x25EF44` scan for format path
  (`0x2687B6`), bad signatures, `0`/`0xFFFFFFFF`/out-of-range values, wrong FS
  type or state.
- `[emulator]` Valid FSInfo: correct outputs, no FAT reads. Invalid cases fall
  back with registers intact; end-to-end `0x2683A0` test passed.
- Caveat: only removes the main scan; the loader still scans FAT1, so boot
  remains slow. Emulator-only proof; not camera-tested.

### Loader FSInfo replacement (emulator-only, NOT deployable safely)

- `[emulator]` A 212-byte replacement at `0x8008A66E` reads primary FSInfo via
  `0x8008BA8E(vol, 1, 1, buf)`, validates signatures, fills `vol+0x20` free
  count and `vol+0x5C` hint, returns `R4=0`; no FAT1 reads. Valid FSInfo run:
  233 ticks vs ~79.55M stock ticks.
- `[code]` Not deployable: normal update never programs resident
  `0xE0000-0xFFFFF`; applying via `L830` is forbidden/high brick risk.

## Recommendations

1. **Safest / recommended if fast boot matters:** use a smaller first FAT32
   partition at 32 KiB clusters:
   - 32 GB: ~0.98M clusters / ~3.9 MB FAT -> ~8x less scan, matches old card;
   - 64 GB or 128 GB: ~4x / ~2x scan as a capacity/boot compromise.
   Remaining space can stay unallocated. Loader/recovery remain stock and safe.
2. **Keep full 255.8 GB FAT32** and accept slow boot (works, but every boot pays
   the two scans). Optionally add the main-only FSInfo fast path for a partial
   improvement, but loader scan remains.
3. **Do not patch resident loader via L830** or rely on update-file filler.

## MAINFSINFO id940 build (Wave 4, 2026-12-29)

- `[code]/[emulator]` Patch **940 MAINFSINFO** integrated in repo patch DB:
  site file_idx 1 file_offset `0x228460` (mem `0x268460`) `9F8C0025EF44 ->
  9F8C00AA6400` (`LDI #0x25EF44 -> #0xAA6400`); cave at file `0xA66400`
  (mem `0xAA6400..0xAA64CD`, 206 B, stock FF tail; MD5
  `37138d508a1416944ec287bbd2c4973a`).
- Cave emulator proof: normal FAT32 mount return `0x268886` reads primary
  FSInfo free/hint fast; format path `0x2687B6`, bad signature, free=0/
  0xFFFFFFFF/>maxcluster, null pointer, state !=3 all fall back to stock
  `0x25EF44` scan with args intact. Built-image probe loads actual recovery
  block1 and proves both paths.
- Risk: FSInfo free count/hint are advisory; stale values after unsafe removal
  could misreport free space/start hint (FAT allocation still checks FAT);
  sentinel/invalid values fall back. Loader scan remains untouched; main scan
  (~29.8 MiB/~1906 reads) removed; wall-clock saving unmeasured.
- Built/verified in repo (standard base; verify+preflight OK):
  - `SPSCP2-MB34-MAINFSINFO` MD5 `a9f2490bae898da35aff532f41d2c8e4`,
    recovery `e559c0abe4f67b3c22d88ef72c2a6184`
  - `SPSCP2-MB34-NOSKIPALL-MAINFSINFO` MD5 `96e7bfe7cf1b4ea985f2d14f1db29d5a`,
    recovery `14c8f8b5c51e5c16ae2d84a1d69fe2ff`
- Repartition geometry helper (temp `wave4-fsfast/repartition_plan.py`):
  full FAT1 60,989 sec/29.78 MiB; 32 GiB=8,191 sec/4 MiB (loader ~2,049 reads,
  main 256; 7.45x reduction); 64 GiB=16,381 sec (3.72x); 128 GiB=32,761 sec
  (1.86x). Combine 32 GiB first partition + id940 to remove main scan and cut
  loader scan ~7.45x. Keep 32 KiB clusters (`--sectors-per-cluster 64`).

## Card state (2026-12-29)

- New card: 255.8 GB FAT32, label `NIKON`, 32 KiB clusters, works in camera;
  previous exFAT loader blink trap is gone.
- Old 32 GB card: kept as safe recovery/recording card (root B100F16,
  MD5 `c77ae019d75203e5038109492b0e5d7e` at last check).

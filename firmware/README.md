# Firmware builds

Firmware binaries and recovery images are **not distributed in this repository** (Nikon-derived material and build artifacts).

Build outputs are reproducible from your own legally obtained **Nikon D3200 firmware 1.04** update file using `tools/patch-firmware.js` and the selected patch IDs in `tools/d3200-0104-patches.json`. Every build must include patch 100 (recovery hook) and pass `python tools/preflash.py <file>` before being copied to a card.

The patch database and build/test notes are in `../docs/` (`CODEC-SIDE-PROBE.md`, `ENCODER-MAP.md`, `BIGGER-FILE-TEST.md`, `RECOVERY-HOOK-DESIGN.md`, etc.). Build artifacts and recovery images stay local under `firmware/` and are git-ignored.

Current status (2026-12-29): see `../README.md` and the focused docs `../docs/TINY-FRAME-2026-12-29.md`, `../docs/CARD-FAT32-BOOT.md`, `../docs/PLAYBACK-1984-BLOCKER.md`, `../docs/ENCODER-CAMPAIGN-2026-12-28.md`, `../docs/ENGINEERING-TEAM.md`. Build selection is in `../tools/verify-image.py`; current experimental build on the new card is `SPSCP2-MB34-NOSKIPALL` (MD5 `5c6aface5ef70b8cdf28258d9f9e2a29`), recovery image `firmware/recovery/SPSCP2-MB34-NOSKIPALL-main-program.bin` MD5 `d4a35faf138b505ce2ae0206005d6323`. Firmware binaries are never committed.

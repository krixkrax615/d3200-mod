# Firmware builds

Firmware binaries and recovery images are **not distributed in this repository** (Nikon-derived material and build artifacts).

Build outputs are reproducible from your own legally obtained **Nikon D3200 firmware 1.04** update file using `tools/patch-firmware.js` and the selected patch IDs in `tools/d3200-0104-patches.json`. Every build must include patch 100 (recovery hook) and pass `python tools/preflash.py <file>` before being copied to a card.

The patch database and build/test notes are in `../docs/` (`CODEC-SIDE-PROBE.md`, `ENCODER-MAP.md`, `BIGGER-FILE-TEST.md`, `RECOVERY-HOOK-DESIGN.md`, etc.). Build artifacts and recovery images stay local under `firmware/` and are git-ignored.

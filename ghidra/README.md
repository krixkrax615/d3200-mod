# Ghidra decompilation artifacts

The decompiled C files and function index are **not included in this repository** because they are derived from Nikon firmware.

They are local analysis aids only and are not build inputs: the patcher and verifier work from your own decoded D3200 firmware image and `tools/xor-tables.json`.

Address rule if you regenerate them locally: **`ghidra_addr = raw_mem + 0x4FFC0000`** (`FUN_501eb860 @ 0x501EB860` = mem `0x22B860`). The instruction-level FR disassembly can be produced by `Dfr` from `tools/nikon-firmware-tools` (clone separately) with `tools/d3200-0104.dfr.txt`.

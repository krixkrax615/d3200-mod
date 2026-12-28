# D3200 Firmware Mod — Plan & Status

**Camera:** Nikon D3200, firmware 1.04
**Status date:** 2026-12-23
**Safety authority:** [BRICK-SAFETY.md](BRICK-SAFETY.md)

> **Correction 2026-12-26:** this plan is **out of date** and kept as history. Since then lossless (id 40) and 1:1 1080p 24 (`CENTRED`) work on the camera. "No experimental build is approved" no longer describes the project. The hard constraint text is not changed by this note. Current state: `README.md`.

## Hard constraint
Do not change control-flow behavior, opcodes, registers, or boot code. A compare-immediate edit that changes which existing branch is taken counts as a control-flow change for this project, even if the compare opcode and register bits are preserved. No such patch is eligible for a build under the current rule.

## Verified results

| Feature | Evidence | Status |
|---|---|---|
| 64 Mbps video | id 24 (72 `LDI:32` immediates in the `0x63940` bitrate setup fn) | **Camera-confirmed**: 1080p30 **62.77 M**, 720p60 **64.45 M** (video stream, stock 24 M / 12 M). 640×424 not required |
| Extended Live View | id 8; timeout increased to 3 hours | Camera-confirmed |
| Lossless NEF | id 9 trampoline; reference `DSC_1480.NEF` had 4078/4096 values | Works, but Class C and forbidden by the hard constraint |

## Not achieved / not established

- **Lossless under the hard constraint:** id 28 produced 741 values. The id 32 compare-immediate experiment produced 769 in `DSC_1505.NEF`, matching the lossy `DSC_1501.NEF`; it did not demonstrate lossless. Id 32 also changes branch selection and is outside the constraint. Do not use it as the solution.
- **True 1:1 readout:** tested window-constant bundles produced no observed FOV change. The last reported camera test with ids 8, 22, 24, 29 showed no change. Ids 30/31 were not camera-confirmed. The sensor/ISP readout programming path is still unidentified; more window-constant edits are not justified yet.
- **Custom output rasters:** earlier crop/menu experiments changed labels or ROI configuration, not the recorded raster.

`DSC_1505.NEF` is 6080×4012, with 769 distinct values. The SD-card file `D:\D3200_0104.bin` matches build MD5 `21d5880ce51549c62f7fa221a303c0a1`; that proves what file was on the card, not which image the camera had installed when the exposure was made.

**Current recommendation:** no experimental build is approved for another flash. Preserve the stock image and camera files.

## Options

1. **Keep the hard constraint (recommended):** exclude ids 9 and 32. Continue tracing the compression-mode source; only consider a data-only change after proving the writer and runtime value.
2. **Explicitly relax the constraint for lossless:** id 9 is the only camera-proven lossless route so far, but it uses a trampoline. Do not restore it unless the user deliberately authorizes that exception.
3. **Pause feature builds and investigate 1:1:** trace the actual sensor/ISP mode setup (including I2C writes or equivalent), using the emulator and firmware call graph; build nothing until a causal write is identified.

## Work plan

### 1. Establish the baseline
- Keep stock firmware and all original camera files intact.
- Record the camera's installed firmware state separately from the SD-card update file.
- Preserve the new NEF and its measured metadata; don’t infer installed firmware solely from the card MD5.

### 2. Resolve lossless without control-flow changes
- **New static dataflow:** `FUN_501EA710` (mem `0x22A710`) obtains the staging buffer via
  `0x202C28` (`0x9D2FECF0`) and passes it to `0x228FEA` with destination object
  `0x9D2FF9B4`. `0x228FEA` copies the dword at source `+0x0C` to destination `+0x0C`,
  i.e. staging `0x9D2FECFC` feeds mode RAM `0x9D2FF9C0`.
- `0x202B84` zero-initializes the 0x20-byte staging buffer during setup. This does **not**
  prove the runtime mode is zero: another callback path receives the buffer before the
  object copy.
- **More precise binding path:** at mem `0x22C538`, the dispatcher obtains the staging
  buffer on the `0x2000` state-flag branch. The `R9+0x38` callback (table target
  `0x22B75E`) maps index 1 to state slot `0x9D32211C`; the dispatcher installs callback
  addresses `0x22BA9A/0x22BAA6` into that slot. It then invokes the `R9+0x40` callback
  (`0x22B7A2`) with the staging pointer and field offset `0x0C`.
- `0x22B7A2` calls generic binder `0x203DBE` with accessor `0x22B7F6`. The binder selects
  `0x2299` into `R4` and sets `R8=5` before calling `0x2068C8`; the meaning of those
  arguments is not established. It then retries registration (up to five attempts) through
  `0x2063E2` against the event structure rooted at `0x9D2FED70`. That routine stores the
  staged-object pointer at record `+0x08` and offset `0x0C` at `+0x0C`. This establishes a
  registered record targeting the staged mode field, but not the event producer, delivered
  value, or whether the update runs before the later copy.
- The two callbacks in `0x9D32211C` issue `INT #0x40` operations with `R4=0x27` and
  `R5=0x10` or `0x20`; their service semantics are not yet identified. Next trace the
  `0x2299` event producer/dispatcher and verify the resulting value and ordering at
  `0x2081F0`. The emulator has memory watchpoints, but the checked-in D3200 disassembly
  profile is 1.03, not 1.04; a faithful 1.04 execution harness still needs to be
  established.
- Test only a proven inert data source; compare against the known lossy and lossless NEFs. If no compliant data-only route exists, report that rather than weakening the rule implicitly.

### 3. Re-establish the 1:1 target
- Treat existing window-table interpretations as hypotheses, not a working fix.
- Trace the Live View and video-start paths to the sensor/ISP readout-mode programming and its dimensions.
- Verify a candidate with a controlled same-scene comparison and recorded frame metadata before building a combined firmware.

### 4. Build and validate only after a causal target is proven
- One isolated feature per build; independent byte/CRC/round-trip audit; no boot or control-flow changes.
- Log exact firmware file hash, whether it was installed, test files, raw dimensions/code-value evidence, and video FOV/bitrate.

## Repository baseline

At this status reset, `git status --short` was clean. Patch definitions remain in `tools/d3200-0104-patches.json`; do not promote Draft entries based on static plausibility alone. Record each camera test in [TESTING.md](TESTING.md) and update this plan when evidence changes.

# Parked options (2026-12-26)

Set aside on the user's decision to stay with 1:1 1080p 24. Current daily build: `MAIN24`
(MD5 `168497fcd156dfaf1a4836a6c2436c80`, = `CENTRED` + patch 96; these exact files not yet run on the camera).

## Worth trying

| Option | Gain | Where it stands | Risk | Next step |
|---|---|---|---|---|
| In-camera 1:1 on/off switch | crop selectable without flashing | parked 2026-12-26: no camera setting found that selects it; the two video paths read different bytes; start-up reach of the changed code not ruled out. [CROP-SWITCH-STUDY.md](CROP-SWITCH-STUDY.md) | changes program flow; recovery not proven | trace the setting and the start-up reach before any build |
| Higher bitrate (80 Mbps or more) | more detail in every mode | tried: `MAIN24_80` recorded only about 14 Mbps [camera]. Cause unknown; the encoder field is 16 bits wide [code], its effect on the rate is not proven. Stopped | card or encoder may not keep up; in-camera playback would need the frame group size rechecked against the 3 MB buffer | none planned. `MAIN24_80` was flashed and failed (2026-12-26); do not flash it again |
| One gentler row speed step (640 units) | 30 fps at about 1984x1000 instead of 924 (my arithmetic) | not built. 686 works, 574 froze | possible freeze | make ids 72-74 style values for 640, test at 24 fps first |
| 25 fps at full height | 1984x1116 at 25 fps | not built; the 686 row time leaves room (about 1180 rows per frame). Menu patches 60/77 currently remap 25p | low; check the recorder clock follows the timing slot (the 30 fps lesson, patch 97) | design the slot 1 timing for full height |
| Wider view (`WIDE24`) | 2240 sensor columns instead of 1984 | built (MD5 `40949841a2a62c2a7a599631708e34b4`), emulator and file checks passed, never flashed | picture squeezed into 1920 (not 1:1 across), 110 columns left of centre, autofocus position may be off | flash and record; then centre it (needs chip 2 pairs 2080 and row length 4192) |
| 720p playback on the 30 fps build | `MAIN30` (MD5 `ecf2b4eeb7b813f8924df2e0df3fa672`) | built, not run | low | flash and test |

## Open, needs more than numbers

| Option | What it needs |
|---|---|
| 1080p playback at 64 Mbps | frame groups of about 6: recorder value `0x63D16` plus a playback acceptance change at `0x6FC6A` and table `0xD2C60`; old 30-frame clips would stop playing; audio behaviour unknown |
| Full height 24 fps and 924-row 30 fps in one build | picture settings are shared by both rates; probably needs code (not proven) |
| Camera menu for 1:1 / normal | new code |

Any code change: recovery from a main program that cannot reach the menu is **not proven** (BRICK-SAFETY.md). Do not add
code without telling the user that first.

## Closed (tested or traced, do not repeat without new information)

| Option | Why |
|---|---|
| 574-unit rows (ids 72-74) | froze with and without the wide row |
| Saved file 2048 wide or more | codec pitch register is masked to 11 bits (`0x8A974`); 1984 wide would be a large change for +3% |
| Bigger playback buffers (ids 94, 95) | broke playback of all clips |
| Higher than 30 fps at 1:1 | the picture would be very short |

> **Correction 2026-12-26:** "broke playback of all clips": the recorded normal-rate failure is on `USBPLAY2` (id 95). A normal-rate test on an id 94 build was not found, so for id 94 alone this is **not proven**. Would prove it: a normal-rate clip on ids 8, 24, 40, 94. Both ids stay rejected.

## Never checked on the 1:1 builds

A photo (NEF), a 2-3 minute clip, flicker reduction, lens shading, subject-tracking autofocus.

2026-12-27: any option that changes program code now has a proven rescue route (README, Recovery), limited to faults that leave the hook running. New code should still run only on a user action.

2026-12-27: 1080p 64 Mbps in-camera playback is fixed (patches 101, 102; build `PLAY6B`). The playback items above are history.

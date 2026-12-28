# 1:1 switch study, part 1: what can the user press

Read-only study, 2026-12-26. Stock 1.04 disassembly. Nothing built or run.
Tags: [code] read in the disassembly or patch list, [camera], [inference], [unknown]. No [emulator] work was done.

## Answer
- Best flag: **Movie quality Normal = 1:1** (only together with rate 24). With patch 24 the quality choice no longer changes the bitrate.
- Second: **frame rate**: 24 = 1:1, 30/25 = normal view.
- **No existing menu value switches the geometry by itself.** The rate only selects the timing slot. Sensor rows/columns, chip 2,
  capture, picture and exposure-grid values are static tables or immediates. A switch needs new code that reads the flag [code].
- A new menu entry is not realistic now.

## Where the choices live
Settings record: `0x9D1BC66C + 0x70 * bank + offset`, bank = `byte[0x9D1BC66B] & 3` [code]. What a bank is: [unknown].

| Menu item | Offset, bits | Values | Get / set | Identification |
|---|---|---|---|---|
| Frame size | `+0x6A` 7-5 | 0 1080p, 1 720p, 2 small | `0x11D054` / `0x11D074` | [code] |
| Frame rate | `+0x63` byte | 24, 25, 30, 50, 60 (fps) | `0x11D0A6` / `0x11D0C4` | [code] |
| Movie quality | `+0x62` bit 3 | 0, 1 (two-item menu) | `0x11D232` / `0x11D254` | [code]; 0 = High, 1 = Normal [inference] |
| Microphone | `+0x6A` 2-0 | 0, 1, 5 (5 = no audio) | `0x11D1E0` / `0x11D202` | [code]; 0 auto, 1 manual [inference] |
| Mic manual level | `+0x6C` 7-3 | 1-20, default 15 | `0x11D3D0` / `0x11D39E` | [code]; name [inference] |
| Manual movie settings | `+0x6A` bit 3 | 0, 1 (two-item menu) | `0x11D008` / `0x11D02A` | name [inference] |

- Size and rate are one menu item (`0x39B100`-`0x39B36C`, second copy from about `0x429920`). PAL flag `0x11C8FE` picks 25/50 instead of 30/60 [code].
- A restore routine writes size, rate, mic, level and quality from a saved record (`0x11E230`-`0x11E282`) [code]. Survival of power-off and
  card removal: not traced [unknown]; patch 60 notes assume a stored choice survives a flash [inference].

## Who reads them, and when
| Reader | Reads | Effect |
|---|---|---|
| `0x1DAC52` (called from capture set-up `0x1D7C46` and others) | size, rate | builds the capture mode through `0x1C3A74` (rate > 30 test for 720p/small) [code] |
| `0x1DABF6` (`0x1D7CBA`) | rate | timing slot: 24 = 0, 25 = 1, 30 = 2, 50 = 3, 60 = 4 [code] |
| `0x23F54x`, `0x23F5Fx` | size, rate, quality | record parameters / time estimate [code]; exact role [inference] |
| `0x230AC0`-`0x230AE6` | size, rate, quality, mic | parameter block, mic 5 = audio off [code]; consumer [inference] |
| `0x22709A`-`0x22711C`, `0x3DD4C2` | size, rate, quality | value exchange / display [inference] |

- `0x1DAC52` and `0x1DABF6` use size and rate only when a movie flag is set (`0x68006010` or `0x6800600D`). Plain live view uses the small
  geometry and slot 2 [code].
- Order: the capture set-up reads the settings, stores state in `0x68006012`, then `0x124AE6` gives the sensor code (8 = 1080p) used by
  the sensor senders (`0x1259E2`, `0x125C32`, `0x12620C`, `0x1260C6`) [code]; exact call order across tasks [inference].
- The getters only read RAM. A selector can call them from a sender or a table-pointer site at any time [code].
- No direct call to the quality getter was found in the picture/sensor area (`0x12xxxx`, `0x1Dxxxx`) [code, direct `LDI:32` calls only].

## Ranking of flag candidates
| Rank | Flag | User loses | Notes |
|---|---|---|---|
| 1 | Quality: Normal = 1:1, High = stock view | the High/Normal choice. Bitrate already equal: id 24 sets all 72 HQ/NQ immediates to 64,000,000 [code] | keeps stock-view 1080p24. Condition must be `quality == 1 AND rate == 24 AND size == 1080p`. Other encoder effects of Normal: [unknown]; not checked on camera |
| 2 | Rate: 24 = 1:1, 30/25 = stock view | stock-view 1080p24 | drop id 60 (MAIN24 stores 24 for 30 and 25 today). MAIN24 changes only the 24 fps timing (ids 57, 59), so slots 1 and 2 are stock [code]. PAL shows 25, NTSC 30 |
| 3 | AF-area mode (twin modes 4/7) | a focus mode | not usable alone: both twins share sensor code 8 [code]; which menu item it is [unknown] |
| 4 | Microphone value or level | an audio setting | audible side effect |
| 5 | Manual movie settings | manual exposure in movies | changes exposure behaviour [inference]; users switch it for other reasons |

With rank 1, id 60 can also go: 30/25 then stay stock view even with Normal selected. So the user loses no video mode. The catch: the menu
does not say "1:1". 1:1 starts only with 24p + Normal.

## What the selector still has to switch (for the other parts of the study)
MAIN24 values are shared by code, not by rate or quality: ids 54, 56, 68 (ROM settings block, reached through ids 53, 58), 70 (row
length immediate `0x1DBB84`, shared with live view and 720p), 90 (picture stage), 93 (exposure grid), 61 (focus start). All of them need a
normal/1:1 choice or proof that the other mode tolerates them [code]. Whether stock-view 1080p works after switching back: [unknown].

## New menu entry
Not realistic now.
- The 1.04 `Menu`/`MenuEl` array base is not found (`docs/MENU-SETTINGS-MAP.md` 3.4) [code].
- It needs new records, new handler code, strings in every language and a stored setting bit; no free bit was verified [inference].
- A menu that fails to start has no proven recovery (`docs/BRICK-SAFETY.md`).
- Relabelling an existing string at the same length is possible (patches 18, 19 are drafts, never flashed). A "Normal" string may be
  shared with image quality: check first [unknown].

## Open points
1. Camera: with MAIN24, does quality Normal record and look the same as High?
2. Confirm 0 = High (select Normal, read `+0x62` in code order, or check the camera's time-remaining figure on a stock build).
3. Does any encoder setting besides bitrate depend on quality (`0x63940` arguments, `0x6A16E`)?

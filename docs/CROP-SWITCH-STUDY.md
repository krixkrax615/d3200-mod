# In-camera 1:1 on/off switch: combined study (2026-12-26)

Question: can 1:1 cropped 1080p24 be switched on and off inside the camera?

Answer: not yet proven either way. Nothing was built, flashed or tested on the camera.

Details: [1-menu-flag.md](switch-study/1-menu-flag.md), [2-value-map.md](switch-study/2-value-map.md), [3-code-space-risk.md](switch-study/3-code-space-risk.md).

Proof column: "checked" = re-read in the disassembly while writing this file; "reported" = from a study agent, not re-run.

| Finding | Proof |
|---|---|
| No existing menu value switches the 1:1 geometry by itself | disassembly, reported |
| Stock has unused twin capture modes 7-9; `0x1C3A7E`-`82` writes 0 to the option byte that would select them | store checked; meaning reported |
| Why stock forces that 0 | unknown |
| With the forced 0 removed, option 1 returns modes 7, 8, 9 | emulator, reported |
| A 1:1 state on sensor code 7 sends the same sensor and chip 2 messages as `MAIN24` (60 of 60 cases) | emulator, reported |
| In that design the normal state still differs from stock at 24 fps (row time, frame data, exposure) | emulator, reported |
| Changing the call address at `0x1DAC76` lets the movie quality bit choose on the sensor path | emulator, reported; call site checked |
| It does not cover the second path (`0x1C4438`) | reported |
| Modes 7-9 are not copies of 4-6 (`0x1CCA36`, `0x1D4F08`, mode tables such as `0x314AE4`) | disassembly, reported |
| Which user setting sets the stock option (`0x41D944`, wrapper `0x41A114`; no reference to the wrapper in the disassembly text) | unknown; missing reference checked |
| 45,496 bytes of `0xFF` at `0xD4A38`-`0xDFBF0` | disassembly, reported |
| Whether code can run from there on the camera | unknown |
| Whether the code to be hooked runs at power-on, in the menu, in card handling or in the updater | unknown |

## Risk

Changing an address or a jump table changes where the program goes, even though only data bytes change. It is not a "values only" change and needs a named exception before it goes on a card. Recovery from a main program that cannot reach the Update menu is not proven.

## Open before any build

1. The second path: what fills its option byte, and who writes the engine path value.
2. Why stock forces the option to 0, and what reads modes 7-9 and sensor code 7.
3. Which of the hooked sites run at start-up, menu, card and updater time.
4. Which user setting would be the button (movie quality is a candidate, not camera-checked).

Proposed read-only step (needs the owner's OK): on stock firmware only, read `0x9D264400`-`0x9D2645D8` over USB before and after changing one menu setting. Never with builds containing patch ids 53 or higher.

## Second trace (2026-12-26, reported by study agents, not re-checked)

- Second path: its option byte is `0x9D264409` bits 4-3 (emulator, 32 cases). The sensor and second paths read different bytes (`0x9D264409`, `0x9D264411`), so they may disagree; order at record time unknown (code only).
- No user setting was found that reaches `0x41D944`. A computed call cannot be excluded.
- The five sensor sites are reached only from task 28, which waits for event flag `0x1C` bit 4. Whether that happens at power-on, in the menu, during card work or during an update is unknown. `0x1C3A74` is also reached from task 27, which calls the start-up settings loader: power-on is not excluded for the mode-function changes.
- Details: sections 12 of `switch-study/2-value-map.md` and 4 of `switch-study/3-code-space-risk.md`.

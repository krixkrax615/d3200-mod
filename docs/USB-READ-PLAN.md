# USB read plan: the resident code (2026-12-26)

Goal: get the bytes of `0xE0000`-`0xFFFFF`, which the update file leaves blank and the main program calls into. Question they may answer: is there another way to load firmware when the main program does not start. Whether they answer it is unknown.

Status: plan only. Nothing connected, read or changed.

## Rules

- Owner decision 2026-12-28: read-only memory reads with `tools/usb-read/UsbRead.exe` are allowed on any build (including ids 53+ / hook 100). Never send flash/settings-writing commands (`0xFC32`, `0x2072E0`, `0x20736A`, `0xFDB1`/`0xFEB1`).
- Only `tools/usb-read/UsbRead.exe`. It can send `0xFC01` (enter service mode), `0xFE34` (read), `0xFC02` (exit), nothing else.
- Ask the owner before each run.
- Dumps go to `evidence/usb/` (not in git). They are not published.

## Steps

1. Tool: add a `dump <folder>` verb to `UsbRead.cs` using the existing `Read` function. No new USB command. Show the change before it is built.
2. Card: copy the stock file as `D3200_0104.bin`; flash from the menu; full battery.
3. Run 1, control: read `0x40000`-`0xDFFFF` and compare with the decoded update file. Differences are recorded, not explained away. If the known check bytes at `0x63D16` differ, stop.
4. Run 2, probe: read `0x100` bytes at `0xE0000`. All `0xFF`, a refusal or an error: stop and record.
5. Run 3: read `0xE0000`-`0xFFFFF` in `0x1000` pieces, saving each piece as it arrives. Read twice and compare.
6. Disconnect, then check on the PC: disassemble, find who handles reset and card access.

## Also worth reading in the same session (each only if asked)

| Address | Length | For |
|---|---|---|
| `0x9D1E5935` | 3 | whether task 28 has woken ([switch-study/3-code-space-risk.md](switch-study/3-code-space-risk.md) section 4) |
| `0x9D264400` | `0x1D8` | which byte a menu choice changes (read before and after one change) |

## What is not known

- Whether `0xFE34` returns real bytes for `0xE0000`-`0xFFFFF`. The tool has not read that range.
- What the camera does if it cannot read an address. The tool reports a refusal; a freeze is not ruled out. If it freezes: switch off, remove the battery. Whether that is always enough is not proven.
- Whether the resident code contains any recovery route.

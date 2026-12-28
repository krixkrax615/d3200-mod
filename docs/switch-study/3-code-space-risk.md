# Switch study 3: can code be added, where, and at what risk

Read-only study, 2026-12-26. No build, card write, flash, USB or commit. No emulator run was made for this study.

Tags: **[code]** read in `b830104a.bin` / `d3200-b1-full.asm` (stock), **[camera]** reported by project docs as seen on the
camera, **[unknown]** not established. Addresses are memory addresses (`file_offset = mem - 0x40000`).

## 1. Short answer

- Space: a run of 45,496 bytes of `0xFF` at `0xD4A38`-`0xDFBF0` with no reference found. [code]
- Hook: change the 32-bit address in an existing `LDI:32 #target,R12; CALL @R12`. [code]
- Safety of running it: not proven. Nothing here has run in the emulator or on the camera.
- Recovery from a main program that cannot reach the Update menu: not proven (`docs/BRICK-SAFETY.md`).

## 2. Space

### 2.1 Candidate A: `0xD4A38`-`0xDFBF0` (45,496 bytes)

Proven [code]:
- Every byte is `0xFF`.
- No 32-bit value at any even offset of the image points into `0xD4A38`-`0xD4C37` (first 512 bytes). No `LDI:32`
  constant into the rest of the run was found in the disassembly.
- The two tables just before it (`0xD4A2C`, `0xD4A30`, read by `0x4104C` and `0x41072`) have entry count 0, so their
  loops return without reading further.
- After it: two words at `0xDFBF0` (read by code, including the updater) and the vector table from `0xDFC00`.
- The updater programs it: the last programming step writes `0x40000` length `0xA0000` (`0x4565EC`-`0x4565FA`), which
  covers `0x40000`-`0xDFFFF`.

Not proven [unknown]:
- Access through a computed address (base plus offset).
- A runtime read or checksum of this range.
- Instruction fetch from this range on the camera. No code has run there.

### 2.2 The `0x29DE72` area is not free padding

`KERNEL-MAP.md` calls the 11,582 zero bytes at `0x29DE72` padding. The loader shows they are part of the default
settings block [code]:

- `0x1977F8` and `0x195D5A` copy `0x296C00` (`0x600` + `0x180F0` bytes, to `0x2AF2F0`) to RAM `0x9D979D64`, or a stored
  flash copy instead.
- `0x29DE72` is offset `0x7272` in that block, RAM `0x9D980FD6`.
- The next blocks (`0x2AF2F0`, `0x2C8DF0`, `0x2E24C0`) are copied the same way. The large zero runs there are inside
  them.

Patch 9 did run code at `0x29DE72` and lossless NEF worked [camera]. Whether anything reads those zeros as settings:
[unknown]. Do not use these runs.

### 2.3 Other `0xFF` runs

| Range | Size | Status |
|---|---|---|
| `0xE0000`-`0x100000` | 128 KB | Not usable: the updater does not program it, and main code calls into it (resident code we do not have) [code] |
| `0xAA63CC`-`0xCBFFFE` | 2.2 MB | Inside the programmed range. Many byte patterns look like addresses into it; not analysed [unknown] |
| `0x557280`-`0x55C728`, `0x55CD38`-`0x5671E8` | 21 KB, 42 KB | Code holds constants pointing into or near them; not analysed [unknown] |

## 3. How a hook is made

Call sites of the sensor set-up routines [code]:

| Site (`LDI:32`) | Call | Target | In function |
|---|---|---|---|
| `0x123566` | `CALL` at `0x12356C` | `0x1259E2` (start) | `0x123536` |
| `0x124274` | `CALL:D` at `0x12427A` | `0x125C32` (mode change) | `0x1241F8` |
| `0x12427E` | `CALL` at `0x124284` | `0x126206` (mode change) | `0x1241F8` |
| `0x124476`, `0x1244C4` | `CALL` | `0x1260C0` (update) | `0x124474`, `0x12448C` |

Do-nothing hook, for the site `0x123566`:

| Place | Stock | New |
|---|---|---|
| `0x123568` (4 bytes, the address) | `00 12 59 E2` | `00 0D 4A 40` |
| `0xD4A40` (8 bytes) | `FF` x 8 | `9F 8C 00 12 59 E2 97 0C` (`LDI:32 #0x1259E2,R12; JMP @R12`) |

At entry to `0x1259E2`, R12 then holds the same value as in stock, and the stub touches no stack and no other register.
That flags and `RP` are also unchanged must be checked by register comparison in the emulator.

Under the project rules this is Class C (inserted code, changed call target). It needs a named exception from the user.
`verify-image.py` does not check for code changes, so passing it says nothing about this.

## 4. When the hooked paths run

Method [code]: every reference to each function (direct call or branch, `LDI` constant, data word) was followed upward.
A target built by computation at run time would not be found. "Static chain" means a chain of call sites exists; it does
not mean the conditions along it are ever true.

### 4.1 Sensor call sites and state-to-code table: task 28 only

| Site | Chain from task 28 entry `0x1230A2` (task table word `0xD3770`) |
|---|---|
| `0x123566` | `0x12313E` calls `0x123536` |
| `0x124274`, `0x12427E` (in `0x1241F8`) | from `0x123536` (`0x1235F8`), or `0x12373A` -> `0x1244DA` |
| `0x124476` (in `0x124474`) | `0x12373A` (`0x12375E`) |
| `0x1244C4` (in `0x12448C`) | `0x12373A` (`0x123780`) |
| `0x124AE6` (table `0x281330`, design A) | only task 28 |

No other root was found for any of them, so no updater or card function calls them. [code]

**Task 28 does nothing until an event** [code]:

- `0x1230C0`-`0x1230CA`: it first waits for bit `0x4` of event flag `0x1C`.
- A scan of constant `set_flg` arguments finds one place that sets that bit: `0x126A02`, in `0x12692A`.
- `0x12692A` is called from the interrupt handler `0x42F78` (vector word `0xDFF80`), when bit 0 of port `0xE0` is set,
  and from a stub `0x1A0296` (pointer word `0x441EBC`). No code loading an address in `0x441D00`-`0x441FFF` was found,
  so who uses that stub is **[unknown]**.
- After the wake, `0x1259E2` is reached when `0x12465E` returns non-zero (bit 7 of `0x9D1E53E8`), or after the wait
  states `0x12336C` / `0x12341E` [code]. Later events: port bit 4 -> `0x1268C6` (flag bit `0x2`, mode change);
  port bit 1 -> `0x126858` (flag bit `0x1`).

What drives the pins behind port `0xE0`: **[unknown]**.

| Context | Do the sensor sites run? |
|---|---|
| Live view and video | Yes for the patched sensor path: patch 53 (`0x1259E2`, `0x125C32`) changed the 1080p window [camera]. Which of the two ran is not separated. `0x1260C0`: [unknown] |
| Power-on | **[unknown]** |
| Menu open | **[unknown]** |
| Card handling | No call from card code [code]. Whether task 28 receives an event during card handling: **[unknown]** |
| Updater | No call from updater code [code]. Whether task 28 receives an event while the Update screen or an update runs: **[unknown]** |

**What would settle it (read-only, stock firmware only):** `0x12394C` zeroes the three bytes `0x9D1E5935`-`0x9D1E5937`
at task start, and `0x123934` shifts a message code into them after the task wakes [code]. All its callers pass a
non-zero code except `0x124132`, which passes 0. Power on without using
live view, connect USB and read them; repeat after opening the menu, and after writing to the card. Any non-zero byte means task 28 has
woken since power-on. All zero means it has not passed its first wait, so no sensor site has run, unless the zero-code
caller ran three times in a row (not ruled out). Limits: connecting USB is part of what is
measured, and the update screen cannot be open with USB connected. The emulator cannot settle this: it does not run the
kernel or the external interrupts. Never do this read on builds with patch ids 53 or higher.

### 4.2 Mode selection and design A tables

| Site | Direct callers / static chain [code] | Power-on, menu, card, updater |
|---|---|---|
| `0x1DAC76` (in `0x1DAC52`) | chains from task 29 (`0x126E5A`, word `0xD378C`). Two more data words equal to `0x1D7800` (`0x65A2BA`, `0x681488`) were not analysed | **[unknown]** |
| `0x1C3A7E` (in `0x1C3A74`, reads tables `0x30C210`, `0x30C220`) | callers `0x15B968`, `0x184A10`, `0x184AD4`, `0x1C4486`, `0x1DAC98`. Static chain from task 27 (the task that calls the start-up settings loader): `0x100108` -> `0x10055E` -> `0x230532` -> `0x230EA4` -> `0x183E76` -> `0x184A2A` -> `0x1C3A74`. Static chain from task 29: `0x126E5A` -> `0x13800E` -> `0x13C4E2` -> `0x184930` -> `0x1C3A74`. Also many UI chains | **[unknown]**. Running at power-on is not excluded |
| `0x1C4438` (19 call sites) | static chain from task 29: `0x126E5A` -> `0x1D6236` -> `0x1D70BC` -> `0x1C4438`. Also reached through UI pointer tables | **[unknown]** |

So design A's changes at `0x1C3A80` and table `0x30C210` sit on code with a static chain from task 27. To settle it:
follow the branch conditions along that chain, or run the start-up task in the emulator with its inputs known (not
possible with the present harnesses, which cannot run the kernel).

The updater core (`0x197C32`) is reached through a pointer word (`0x438DFC` -> `0x389676`); what triggers that entry was
not traced. Card code was not identified or traced.

## 5. Checksums

- File: one CRC-16 per block; `patch-firmware.js` recomputes both. [code]
- Runtime: a CRC-16 routine at `0x1A09C8` (table `0x303EA0`) is called from `0x16EFCE`, from the settings code
  (`0x19634A`) and from updater code (`0x198262`). The data each call covers was not traced.
- Whether anything checks the program in flash at runtime: [unknown]. Patched builds, including patch 9 with added code,
  have run on the camera with recomputed block CRCs [camera].

## 6. Proving the routine in the emulator

Nothing below has been run.

1. Start at the call site (`0x123566`), not at `0x1259E2`: `SensorProof` enters the routine directly and would skip the
   hook.
2. Run stock and built images until `0x1259E2`. Compare R0-R15, condition flags, `RP`, stack pointer and all memory
   writes. Require no difference.
3. Check that the run passed through `0xD4A40`.
4. Run on past the return and compare the chip register lists as `SensorProof` does.
5. For a routine with a decision: run every input value, including values other than "on" and "off", and require the
   stock result for anything that is not exactly "on".
6. Byte audit: the only differences from the previous good build are the stub, the 4 hook bytes and the CRC.

The emulator does not run the sensor, encoder, kernel tasks or real flash. It cannot prove power-on behaviour.

## 7. Staged test ladder

Do not start before the user has been told that recovery is not proven and has named the exception.

| Step | Change | What it can show | What it cannot show |
|---|---|---|---|
| 0 | Emulator checks above; trace of power-on to the Update menu | Stub behaviour; whether a site is on that path | Camera behaviour |
| 1 | Stub bytes in candidate A, no hook | Camera starts and works with those bytes not `0xFF` | That code runs there |
| 2 | One hook to the do-nothing stub | Camera starts and works with the hook | Whether the stub ran: it has no visible effect |
| 3 | Stub with one harmless visible effect | That the stub runs, and when | The switch itself. **The effect to use is not identified [unknown]** |
| 4 | Stub that reads the on/off flag | The switch | |

After each step: power cycle, open Setup > Firmware version, photo, 720p clip, 1080p clip, then reflash the fallback
build to show the Update route still works. One hook site per build. Full battery. USB unplugged.

## 8. Risk statement

- If added code faults on a path that runs before the Update menu can be used, no way back is proven. The camera may be
  unusable without hardware tools.
- No probability can be given: there is no data for it.
- What limits the exposure: a stub with no stack use, one hook at a time, and a site shown not to run before the menu.
  That last item is not yet shown for any site. The sensor sites need an interrupt event first (section 4.1); whether
  that event occurs before the Update menu can be used is unknown.
- What has been shown before: one code change (patch 9, photo save path) ran on this camera [camera]. It does not prove
  anything about a different site or a different address.

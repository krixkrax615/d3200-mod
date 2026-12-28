# D3200 input & controls map — buttons, dials, switches, shutter release

Status 2026-12-26. Evidence tags on every claim: **[code]** read in the full
disassembly / decoded image, **[emulator]** from nikon-firmware-tools emulation
sources (models D5100/D3100, not this body), **[camera]** hardware-confirmed,
**[guess]** plausible but unproven, **[unknown]** explicitly not determined.

Premises used (corrected 2026-12-26): image mem `0x40000–0xCBFFFD`; immediates
inside that range are addresses/sizes, not MMIO, unless proven; `0x00800000` =
8 MB size constant (independently confirmed below); syscall gate `0x40CBC`,
table `0x40B54`; kernel object tables at `0xD3468` (tasks), `0xD3CF4` (sems),
`0xD42C8` (event flags), `0xD480C` (mailboxes); settings table `0x304D0C`;
BFT handler table ROM `0x437478` (RAM image `0x9D31421C`).

**Bottom line:** the *delivery* half of the input path (key codes → UI/menu
actions) is traced and documented below with addresses. The *acquisition* half
(raw hardware bits → key codes) is **[unknown]**: no button GPIO register block,
no key-scan matrix, no input task/ISR could be proven in this firmware image
from static analysis alone. What hardware I could prove is listed in §1.

---

## 0. Correction of the original task premise

The task brief said "hardware pinmux / GPIO / button block is at `0x00800000`
(192 code refs, plus `0x00808B74`)". **That is wrong** — independently verified
before the correction notice arrived:

- All 189 occurrences of `0x00800000` in `d3200-b1-full.asm` were classified by
  the instruction that follows. They are: bit masks in `AND`/`CMP` tests (e.g.
  `0x42EBE`: `LDI:32 #0x00800000,R0; AND R8,R0` = test bit 23 of the shared-IRQ
  status word), `INT #0x40` arguments, OR/flag values, and comparison constants.
  **Zero** are `LD/ST` to `0x00800000` as an address. **[code]**
- The only `0x0080xxxx` value used as a load address is `0x00808B74` at
  `0x1020EC` (`LDI:32 #0x00808B74,R12; LD @R12,R0; LDUB @R0,R0`) — a
  **double dereference** (pointer in ROM data, then a byte through it), inside a
  table-walker that also touches `0x00808AD4/0x00808730/0x00807B18`. Reads like a
  debug/registry list, not a GPIO port. **[code]**
- `0x00800000` lies *inside* the ROM image (`0x40000–0xCBFFFD`), so it cannot be
  an MMIO window at the same time. **[code]**

So the button hardware is **not** at `0x00800000`, and this map does not assign
bits to buttons there.

---

## 1. Proven hardware touchpoints (and what they are not)

### 1.1 Interrupt backbone (proven) **[code]**

Chain read at the cited addresses (matches FIRMWARE-FULL-MAP §5f):

```
hardware IRQ → shared-IRQ status regs 0x6B000084–0x6B0000B8 (14 regs)
            → ISR stubs 0x42C7C–0x4370A (vector table 0x000DFC00, 256 entries,
              default 0x00040B4C; IRQ 0xBF = INT#0x40 gate 0x00040CBC)
            → bit → event id in R4 → dispatcher 0x1A1F42
            → fn = *(0x9D31EBFC + event*4); if (fn) CALL   (table 108 slots)
```

- Vector table decoded from ROM (file offset `0x9FC00`): vectors `0xC2–0xEF` map
  one-to-one onto the stubs `0x42C7C–0x4370A`; all `0x00–0xBE` and `0xF0+` are
  the default `0x40B4C`. **[code]**
- **No external pin-IRQ vector is installed**: every vector outside `0xBF–0xEF`
  is the default handler, so edge-triggered button IRQs on GPIO pins are not
  wired into the vector table as used. **[code]** (Caveat: the *shared-IRQ*
  sources may still originate at pins; see §1.2.)
- Shared-IRQ status decoder at `0x42E58` (called from stubs `0x42DF8/0x42E18/
  0x42E38` reading `0x6B000084/88/8C`): tests status bits `0x40000→ev 0x0B`,
  `0x80000→ev 0x12`, `0x100000→ev 0x0C`, `0x200000→CALL 0x19F202`,
  `0x400000→ev 0x0D`, `0x800000→CALL 0x19F21E`, `0x1000000→ev 0x0E`,
  `0x2000000→ev 0x15`, `0x4000000→ev 0x0F`, `0x8000000→ev 0x16`,
  `0x10000000→ev 0x10`… (event ids posted with `CALL:D 0x1A1F42` and `R4=ev` in
  the delay slot). **[code]**
- The shared-IRQ circuit is 15 status words (bits = sources) — emulated as
  `Expeed6B00IoListener` (`0x6B000000` config, `0x6B000080+` status) with IRQ
  numbers `0x1B–0x32` per `FrSharedInterruptCircuit.SHARED_INTERRUPT_BASE_NR`
  `0x1B`. **[emulator]** (D5100-derived; consistent with the D3200 stub
  addresses but the bit→device names are not known for this body.)

**Which status bits are the buttons: [unknown].** No status-bit→physical-control
naming is possible from ROM alone (the sources are external hardware).

### 1.2 The `0x50000000` block — pin/port framework exists, buttons unproven

- Firmware references `0x50000100–0x5000011A` (port value bytes), `0x50000200–`
  (direction), `0x50000300–` (per-pin enable), `0x50000500–` (edge/mode);
  hottest: `0x5000010C` (90 refs), `0x50000100` (92), `0x50000119` (28). **[code]**
- Proven primitives at `0x19F0xx` (all decode cleanly):
  - `0x19F060` write-pin: spec `R4 = (port<<4)|bit`, `R5` = level →
    `ORB/ANDB` on `0x50000100 + (R4>>4)`. **[code]**
  - `0x19F096` write-pin inverted. **[code]**
  - `0x19F0CC` **read-pin**: `LDUB @(R13,R0),R4` at `0x19F0DE` reading
    `0x50000100 + (R4>>4)`, returns 0/1. **[code]**
  - `0x19EE9E/0x19EF3C` descriptor-driven pin config walking `0x50000300`
    (ANDB per pin). **[code]**
- The nikonhacker FR emulator models exactly this layout for the D5100:
  `ExpeedPinIoListener.PORT_VALUE_ADDRESS = 0x50000100`,
  `PORT_CONFIG_ADDRESS = 0x50000200`, `NUM_PORT = 14`; `FrIoPort.setupPorts`
  wires "Port7.pin6 = ext-IRQ ch.6, PortB.pin3 = ext-IRQ ch.13". **[emulator]**
- Honest conflicts / limits:
  - The corrected premise calls `0x5000010C` the **watchdog**. My reading of
    `0x126CFA`/0x151A5C`/0x1178EA shows `BORL/BANDL #0x8` (bit 3 set/clear) on
    `0x5000010C` in LED-ish blink patterns and on `0x50000119` bit 1 tested at
    `0x18FD10`. Bit 3 of `0x5000010C` may be the watchdog kick **or** an LED
    line; both readings fit the code shape. **[unknown]** which.
  - Only a handful of *bit tests* on the port values exist
    (`0x50000100` bit 3 @`0x1159B2`; `0x50000103` bits @`0x1365C8`,
    `0x116D0C`, `0x209A82`; `0x50000107` bits @`0x194F5E`, `0x1C6EE8`;
    `0x5000010B` bits @`0x129A2E`, `0x19F258`; `0x50000104` bit 7 @`0x1AFC2C`;
    `0x50000119` bit 1 @`0x18FD10` ×10, `0x3BB65A`). That is far fewer than the
    D3200's ~20 physical controls, and none of them feeds a key-code builder I
    could find. **[code]**
- **Conclusion for §1.2:** a generic GPIO/pin block exists at `0x50000xxx` and
  the firmware has a clean pin read/write layer at `0x19F0xx`. That *some*
  buttons/dials are read through it is plausible **[guess]**; that it is the
  button block is **[unknown]**. No key-map table over pin specs was found.

### 1.3 I2C master — not shown to carry keys

`I2CApi_Request` at `0x1C1F7C` has 11 call sites (`0x12ADB4`, `0x1310CC`,
`0x1C2E18/2E4E/2E9C/2ED0/2F04`, `0x1C48BA/4978/49B6`, `0x20B5A6`). Request
blocks on stack use a device byte `0x46` (`0x1C2DF8`). Nothing at these sites
references button/key/dial state. **[code]** Whether a body-controller on I2C
scans the keyboard is **[unknown]**.

### 1.4 Misc `0x68000000` RAM/regs — mode flags, not input

Hottest: `0x68006008/09/0A` (112/139/82 refs) and `0x68006012` (49) — mode/
readout-state bytes (also seeded by `CaptureProof`/`MenuProof` harnesses; movie
bit `0x68006010` bit `0x10` per `MenuProof.java`). Written wholesale at
`0x1D9550` (mode-state init). **[code]** These are *consumers* of camera state,
not the raw input path.

---

## 2. Proven delivery path: key codes → UI actions

This half is solid.

### 2.1 Key-code space **[code]**

Key codes are **32-bit one-hot flags** (R4/R10) compared in the dispatchers.
Observed codes and targets in the two dispatchers:

| Key code | `0x110194` target | `0x3706C6` target | Notes |
|---|---|---|---|
| `0x20` | clears mark word | clears `*(R14+0x18)` | non-flag special |
| `0x800` | `0x1102D2` | `0x3708E2` | MenuEl walk (`+0x0E` index) |
| `0x1000` | — | `0x370834` → `0x370CD4` | MenuEl walk |
| `0x2000` | — | `0x370810` → `0x370D46` | MenuEl walk |
| `0x4000` | `0x11027C` | `0x370858` | Menu ptr store + `0x39E014`/`0x39E8FE` |
| `0x8000` | `0x1102D2` (same as `0x800`) | `0x3708A4` | MenuEl walk (`+0x0E/+0x0C/+0x1C`) |
| `0x800000` | `0x11025E` | `0x3707AC` | compares Menu ptr vs `0x9D32B6B0` |
| `0x1000000` | `0x110310` | `0x370920` | |
| `0x2000000` | `0x110250` (STH 4 @`0x9D1BC82C`) | `0x370786` (STH 1 @`0x9D1BC82C`) | |
| `0x4000000` | `0x1104CC` | `0x370AE0` | |
| `0x8000000`, `0x80000000` | `0x1104F6` (no-op) | — | |
| else | `0x1104E8` → `0x3706C6` | `0x370BA0` | forward / default |

A second, **small-integer** key space exists one level out: at `0x1100D8`
`CMP #0x8,R4` / `CMP #0x4,R4` select which of two call paths into `0x110194`
runs (`0x1100E2` / `0x1100E6`). So at least codes `4` and `8` exist as plain
values before conversion to flags. **[code]** The conversion `4/8 → flag` was
not located.

Which flag is which physical button (up/down/left/right/OK/menu/…) is
**[guess]**: the `0x800/0x1000/0x2000/0x4000/0x8000` cluster all drive MenuEl
index math (+0x0E/+0x0C cursor fields) and `0x4000` additionally fires the
redraw pair `0x39E014`/`0x39E8FE`, which smells like OK/select; `0x800000`
compares against a Menu root pointer, which smells like MENU/back. Do not
treat as proven.

### 2.2 UI key dispatchers (proven) **[code]**

- **`0x3706C6` — UI key-event dispatcher** (92 call sites). Body: `MOV R4,R10`,
  loads `R8 = 0x9D1B8C2C` (current `Menu` object), `R11 = 0x9D31421C` (BFT RAM
  image), `R4 = 0x9D31946C`, then the switch above. Handler code at
  `0x3708A4`/`0x3708E2` computes `idx = MenuEl[+0x0E] + MenuEl[+0x0C]`, then
  `*(Menu+0x1C + idx*16 + 0x0A) * 6` to reach a 6-byte sub-record and compares
  its `+0x02` half-word against `0x6066` — this is the display-tree walk
  (Menu 0x20 B / MenuEl 0x10 B, see UI-MENU.md). **[code]**
- **`0x110194` — menu-cursor dispatcher** (12 call sites: `0x1100E2/E6`,
  `0x110672`, `0x110AA4`, `0x111336`, `0x111BD0`, `0x3E3156`, `0x40F790`,
  `0x4143FA`, `0x414736`, `0x415D50`). Takes `R4 = key code`, `R5 = mark word`.
  Callers at `0x4143F0/0x41472C/0x40F786` pass `R5 = 0x0AB04` (a mark/code
  constant). **[code]**
- **Menu/BFT objects** (cross-check with UI-MENU.md / MENU-SETTINGS-MAP.md):
  current Menu pointer `0x9D1B8C2C`; BFT ROM table `0x437478` (0x30 B/record,
  words at +0x04..+0x28 are handler pointers, e.g. record 0: `0x375286`,
  `0x375298`, shared `0x37005E/0x36FF4A/0x3706C6`); BFT RAM image `0x9D31421C`
  (330 refs). **[code]**

**Discrepancy (unresolved):** the corrected premise says "every BFT record's
`+0x28` = `0x39D2A4`". What I actually read at ROM `0x437478` for records 0–7
is: word 5 (+0x14) = `0x37005E`, word 6 (+0x18) = `0x36FF4A`, word 7 (+0x1C) =
`0x3706C6` (mostly), with `0x39D2A4` appearing as a *called handler* at 35
sites (e.g. `0x4143E0`) rather than in every record. I could not reconcile the
two layouts (possibly different record strides or a second table). **[unknown]**.

### 2.3 Event bus vs kernel flags — two mechanisms, do not conflate **[code]**

- Dispatcher `0x1A1F42` + RAM table `0x9D31EBFC` is the *ISR event* bus
  (108 slots, 49 events `0x0B–0x6A` from the ISRs). Who fills `0x9D31EBFC`:
  **[unknown]** (no static store to it was found; it is runtime-filled).
- `0x1ADB30` / `0x1AD78C` (`if(R4) *R4 = R5; RET`) store an **id into an
  object** (35 call sites; boot dispatcher `0x1A1FD0` stores `0x26/0x27/0x28`
  via `0x1ADB30` and `0x15/0x16/0x17` via `0x1AD78C` into block `0x9D28A194`
  fields +0/+8/+0x10/+4/+0xC/+0x14). **[code]**
- The id those primitives store is used as a **kernel event-flag id**, not as a
  dispatcher event id: `0x1AD796` does `LD @R4,R4; INT #0x40` with `R12=0xD0`,
  and I decoded the syscall table (§3) to show `0xD0 → 0x4209C` which operates
  on the **event-flag table `0xD42C8`** (`OR` bits into `flag+8`, then releases
  matching waiters). Likewise `0xC9 → 0x41F14` = **sig_sem** (semaphore table
  `0xD3CF4`, `count+8` increment / waiter release). **[code]**
- So input/UI code that "registers an event" is arming a kernel flag/sem that
  wakes a task; the ISR→`0x1A1F42` bus is a separate call-handler mechanism.
  Task 52 (`0x10E334`) is an example consumer: loops on `0x24D452`
  (EventPtr_WaitFlag_OR) with flag `0x2B`, tests pattern bits
  `0x08000000/0x02000000/0x80000000`, clears via `INT #0x40` `R12=0xD1`
  (clr_flg, `0x42136`), then calls `0x228F9A`/`0x20223A`. **[code]**

### 2.4 Settings link (dial → setting change)

The proven write path (from `MENU-SETTINGS-MAP.md`, cross-checked here) is the
*menu* path:

```
BFT action handler → message [u16 @+4 = item id, value]
  → settings service task 0x194E00–0x195B40 (0x195952 extracts id)
  → 0x1B4F02(id, value, buf): rec = 0x304D0C + id*16; clamp; memcpy to RAM
  → thunk (rec.handler, e.g. id7: 0x1B490E → 0x1B23BA) → events → consumers
```

**[code]** (addresses per that doc; message-box path confirmed by the doc's
traced sites). A *dial turn* reaching the same store must produce either a
synthetic menu-key event (then the same path) or a direct `0x1B4F02` call; which
one the command dial uses is **[unknown]** — no dial-decode function was found.
`0x1B4E2A` (get) / `0x1B4F02` (set) / `0x1B4E82` (commit) are the accessors.

---

## 3. Syscall gate decoded (new, useful for all further tracing) **[code]**

- Gate `0x40CBC`: `R12` is **sign-extended byte**; `LSL #1,R12`;
  `R13 = 0x40CB4`; `LDUH @(R13,R12),R12; EXTSH; ADD R13,R12; CALL @R12`.
  Because `R12` is negative for commands ≥ `0x80`, the table at `0x40B54–0x40CB3`
  (176 u16 offsets, base `0x40CB4`) is indexed by **`cmd − 0x50`**. Verified by
  the resulting function pointers landing on real kernel routines. **[code]**
- Decoded commands (non-default): `0x54→0x4242A`, `0x55→0x41FCC`,
  `0x56→0x4223E`, `0x59→0x429FC`, `0x71→0x42724`, `0x73→0x42530`,
  `0x74→0x428E2`, `0x94→0x423DC`, `0x95→0x41F98`, `0x96→0x421E6`,
  `0x98→0x42624`, `0x99→0x429B8`, `0xA2→0x41648`, `0xA4→0x416AE`,
  `0xA5→0x417BE`, `0xA6→0x415CA`, `0xA7→0x41730`, `0xAB→0x4156E`,
  `0xAC→0x41550`, `0xAD→0x41532`, `0xB1→0x42A9E`, `0xB3→0x4295C`,
  `0xB4→0x42B6C`, `0xBC→0x42BF8`, `0xBD→0x42BD0`, `0xC1→0x42332`,
  `0xC3→0x4238C`, `0xC4→0x424AC`, **`0xC9→0x41F14` = sig_sem**,
  `0xCB→0x41F56`, `0xCC→0x42052`, **`0xD0→0x4209C` = set_flg**,
  **`0xD1→0x42136` = clr_flg (inverted mask)**, `0xD2→0x4215E`,
  `0xD4→0x422FC`, `0xD8→0x41AB8`…`0xDF→0x41830` (task family),
  `0xE1→0x41D9E`, `0xE2→0x41C92`, `0xE3→0x41CB4`, `0xE4→0x41D38`,
  **`0xE5→0x41CD0`** (wait-flag per KERNEL-MAP), `0xE7→0x41BF4`,
  `0xE8→0x41E20`, **`0xE9→0x41B1C`** (signal-flag per KERNEL-MAP),
  `0xEB→0x41B9A`, `0xEC→0x41E40`, `0xF0→0x42C1C`, `0xF4→0x42C58`,
  `0xF8→0x42BA8`, `0xF9→0x42BBC`. **[code]**

---

## 4. End-to-end: what is proven and what is missing

A complete trace (shutter release → capture) **cannot be given** — the first
half is missing. What *is* proven, end to end, is the UI half, e.g. a menu
navigation "key event":

1. A key code (flag, e.g. `0x4000`) arrives in R4 at `0x3706C6` from one of 92
   UI call sites. **[code]**
2. `0x3706C6` selects a MenuEl-walk handler (`0x3708E2`/`0x370834`/`0x370810`/
   `0x370858`/`0x3708A4`) which indexes the display tree through
   `Menu = *(0x9D1B8C2C)`, fields `+0x0C/+0x0E/+0x14/+0x1C`, and the BFT table
   at `0x9D31421C` (record = BFT-id * 0x30). **[code]**
3. Menu-select codes (`0x4000`, and the `0x800000` family) call the BFT action
   handler pointers in the record (e.g. `CALL @record+0x0C` at `0x1103C8`),
   which for setting items posts a message to the settings service
   (`0x194E00–0x195B40`) and lands in `0x1B4F02` → RAM `0x9D264xxx` → thunk →
   consumers. **[code]** (settings leg per MENU-SETTINGS-MAP.md).

For the **shutter release** and **movie record** buttons specifically: no code
path from any hardware register to a capture/record-start routine was found.
The capture setup entry `0x1DB6F2` (used by `CaptureProof.java`) is reachable
from camera state (readout nibbles at `0x68006012`), but its trigger source is
**[unknown]**. The movie bit `0x68006010` bit `0x10` (per `MenuProof.java`) is
read by mode logic at `0x1DAC00`; who sets it on a REC-button press is
**[unknown]**.

---

## 5. Ranked unknowns

1. **[unknown] The acquisition layer.** No key-scan matrix, key-map table,
   debounce/quadrature routine, or input task/ISR is identifiable in the image.
   Candidates to test next (in order):
   a. Emulate boot and watch reads of `0x50000100–0x5000011A` and the shared-IRQ
      status words `0x6B000084+` for periodicity and bit clusters (the
      `0x19F0CC` read primitive and the 92-site key dispatcher give clean
      breakpoints for a top-down trace in the emulator).
   b. Find the producer of the *small-integer* key codes `4`/`8` seen at
      `0x1100D8` — the missing `4/8 → flag` converter is the likeliest seam
      where hardware state is translated.
   c. Check the I2C request blocks (`0x1C2E18` family, device `0x46`) under
      emulation for periodic key-state polling.
2. **[unknown] Bit→button names.** Even with the flag codes in hand, which flag
   is UP/DOWN/OK/… needs a runtime proof (press one button in the emulator with
   a front-panel model, or camera-confirmed single-button test). Nothing in ROM
   names them.
3. **[unknown] Shutter half/full and movie-record origin.** No path found to
   `0x1DB6F2` (capture) or to the record-start routine. Possible that they come
   through the shared-IRQ event ids `0x0B–0x6A` whose handlers
   (`*(0x9D31EBFC + ev*4)`) are runtime-filled — the filler is unknown (see 4).
4. **[unknown] Who fills the event handler table `0x9D31EBFC`.** Only the
   dispatcher `0x1A1F42` references the base; the registration store must use a
   computed address. Without it, event ids cannot be named.
5. **[unknown] BFT record layout disagreement** (premise's `+0x28 = 0x39D2A4`
   vs my `+0x14/+0x18/+0x1C = 0x37005E/0x36FF4A/0x3706C6` at ROM `0x437478`).
   Needs a second look at record stride / a second table.
6. **[unknown] `0x5000010C` bit 3 semantics** — watchdog kick vs LED/flash
   trigger; premise says watchdog; blink-pattern code suggests an output line.
   Runtime read-only observation settles it.
7. **[guess] Dial quadrature decode.** The D5100 model uses 2 pins for the
   command dial and 4 gray-coded pins for the mode dial (`D5100FrontPanel`).
   **[emulator]** Nothing equivalent was found for D3200; `0x19F0CC` could read
   those pins but no quadrature state machine is visible. The dial→settings link
   (§2.4) is therefore untraced.

---

## 6. Safety / method notes

- Read-only analysis: no patch, build, flash, SD copy, USB or camera contact.
- Data/value patches only if ever pursued; never opcodes/registers/control flow
  (per project rule). Nothing in this file proposes a patch.
- This file is the only one written by this trace.

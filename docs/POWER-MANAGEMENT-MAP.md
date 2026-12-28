# D3200 Power Management Map — battery, thermal, sleep, power-off

Written 2026-12-26 from the full disassembly `d3200-b1-full.asm` (49.8 MB) and the
decoded image `b830104a.bin`. Reverse-engineering findings only: **no patch, build,
flash, SD copy, USB, commit or push was performed**. Data/values only may ever be
patched; nothing here proposes changing opcodes, registers or control flow.

**Evidence labels** on every claim:

| label | meaning |
|---|---|
| `[camera]` | behaviour confirmed on a real D3200 |
| `[emulator]` | seen running under the FR harness |
| `[code]` | read directly from disassembly/binary (address + instruction/data named) |
| `[guess]` | inference from structure or constants only |
| `[unknown]` | not determined |

Preconditions used (from `KNOWLEDGE-MAP.md` / `FIRMWARE-MAP.md`, 2026-12-26):
the firmware image occupies mem `0x40000–0xCBFFFD`; constants inside that range are
**code/data addresses or sizes**, not hardware registers, unless proven otherwise.
An earlier register-block sweep built on LDI:32 immediates is discarded and is not
used anywhere below. Proven hardware used here: watchdog `0x5000010C`,
I2C master `0x5C002000` (request API `0x1C1F7C`), misc hardware SRAM
`0x68000800–0x680065xx`, interrupt status regs `0x6B000084–0x6B0000B8`.

---

## 0. Executive summary

1. **Battery voltage/charge read path: `[unknown]`.** The firmware's UI strings prove
   the features exist (low-battery warning, "Charge / No. of shots / Battery age"
   info screen, battery-type rejection, "Battery Removal Error"), but no ADC read,
   no voltage threshold constant and no battery-gauge code could be located
   statically. Thresholds: `[unknown]`.
2. **Thermal read path: partially decoded `[code]`.** "Temp SZ/DG" is printed from
   two raw 16-bit samples in RAM (`0x9D264431–0x9D264434`) converted through a
   monotone table at `0x341E24`. Who latches the raw samples (the actual sensor
   read) is `[unknown]`; an overheat throttle/shutdown path is `[unknown]`.
3. **"DORMANT"/"SUSPEND" are µITRON task-state names**, not camera power states
   `[code]`. They are printed by a task/exception dumper at `0x1C88B0`. The camera's
   "sleep" is the standby/auto-off timer engine (`0x115BA4`/`0x115D8C`) which sets
   bit 0 of the flag byte `0x9D263F39` via the command dispatcher `0x3BC05A`.
4. **Power-off sequence: entry `[unknown]`.** The settings-persistence (EEPROM
   write) half is decoded `[code]`; the power-switch interrupt/event and the
   shutdown orchestrator (lens park, mirror, latch) are not identified.
5. **Power/clock gating registers: none found.** No power-gate or clock-enable
   register writes are identifiable. Display/audio "Standby/Off" APIs exist only as
   trace strings. The one proven low-power-adjacent hardware is the watchdog
   `0x5000010C` `[camera]` + its service loop `[code]`.
6. **Charging / external power: `[unknown]`** (the only "Charge" strings are
   Battery-Info menu labels).

---

## 1. Battery

### 1.1 What the strings prove (features exist)

All strings below are ASCII in `b830104a.bin`; addresses are mem
(`= file offset + 0x40000`) `[code]`:

| addr | string | role `[guess]` |
|---|---|---|
| `0x72F05D` | `Recharge battery.` | warning dialog text |
| `0x72F06F` | `Battery level is low.` | low-battery warning |
| `0x72F085` | `Complete operation and turn camera off immediately.` | severe-warning text (thermal or battery — see §2.4) |
| `0x72CDA2` | `Charge` | Battery-Info screen label |
| `0x72CDA9` | `No. of shots` | Battery-Info screen label |
| `0x72CDB6` | `Battery age` | Battery-Info screen label |
| `0x72CA61` | `Low battery.` (near `Cannot update firmware`) | firmware-update gate |
| `0x72DFA6` | `This battery cannot be used. Choose battery designated for use in this camera.` | battery-type rejection |
| `0x27A854` | `@Battery Removal Error` | error text in the shutter/mirror error list (`@` = line marker) |
| `0x724221` | `...reset because the battery has been removed or left uncharg...` | settings-reset notice |

`@Battery Removal Error` is referenced by a 32-bit BE pointer stored at mem
`0x43E8D0`, inside a pointer table of mechanical error strings (neighbours:
`0x27A83C` `Default Position Error`, `0x27A828` `End Position Error`) `[code]`.
The consumer of that table (the error-code → string lookup) was not identified —
no code loads `0x43E8D0`-region addresses directly `[unknown]`.

### 1.2 Measurement path: NOT found

Searched, with no result `[code]`:

- no code loads the UI string addresses above (they are reached through the
  menu/string-id resource system, not by address);
- no BE/LE pointer tables reference them except `0x43E8D0`;
- no voltage-like threshold constants (mV values in the 5400–7200 range) appear as
  comparison immediates;
- the "misc hardware" SRAM cluster `0x680060xx` (100+ addresses, hottest
  `0x68006008/6009/600A`) is the AE/exposure sample area (sits with the AE result
  block `0x68005FD0`), and no site in it is identifiable as a battery gauge.

**Conclusion:** how the firmware reads battery voltage/charge, the low-battery and
critical-shutdown thresholds, and the battery-type detection mechanism are
**`[unknown]`**. The strings prove the UI exists; the measurement code was not
located.

---

## 2. Thermal ("Temp SZ/DG")

### 2.1 The print site `[code]`

`0x3DA6A0` (AE debug dumper) prints format `Temp SZ:%4d/%3d DG:%4d/%3d`
(string at `0x27B0FC`, loaded at `0x3DA7C6`) `[code]`. Per call it:

1. reads raw u16s `SZ = *(u16*)0x9D264431/32` and `DG = *(u16*)0x9D264433/34`
   (big-endian, assembled from bytes at `0x3DA77C–0x3DA7A4`) `[code]`;
2. calls `GetTempData` (`0x1E2DDC`) twice — first with channel selector `R5=1`,
   then `R5=0` (the 0 is set in the call's delay slot at `0x3DA7C2`) `[code]`;
3. prints raw + converted value per channel. "SZ" and "DG" are channel names;
   their physical meaning is `[unknown]`.

### 2.2 GetTempData `0x1E2DDC` `[code]`

- channel 1: `raw = kernel 0x420102()` = `u16 @ 0x9D264431/32`
  (kernel fn `0x420102` reads base `0x9D26441E` + offsets `0x13/0x14`) `[code]`;
  `value = table[raw]` via `0x1E2DCE`: u16 table at **`0x341E24`**, indexed by the
  raw code; result cached at **`0x9D321244`** `[code]`.
- channel 0: `kernel 0x42011A()` = `u16 @ 0x9D264433/34` (base `0x9D26441E` +
  `0x15/0x16`), but the result is **discarded** and the cache is set to constant
  `0x0172` (370) `[code]`.
- The trace call `"[TempSen]GetTempData:%02X"` (string `0x341E08`, site `0x1E2E20`)
  goes to `0x1E2E7A`, which is a **compiled-out no-op** (STM0/ENTER/LEAVE/ADDSP/RET)
  `[code]` — no live log.

### 2.3 Conversion table `0x341E24` `[code]`

First entries (u16 BE): `370, 370, 306, 274, 254, 239, 227, 218, 210, 203, 197, …`
— monotone decreasing with index, thermistor-like `[guess]`. Units `[unknown]`
(370 could be 37.0 °C ×10 `[guess]`). The constant `0x0172 = 370 = table[0]` is
used as the channel-0 fallback `[code]`.

### 2.4 Raw-sample latch and consumer

- **Writer of `0x9D264431–0x9D264434` is `[unknown]`.** All LDI sites of those
  addresses are reads (`0x1B345C`, `0x207FB0`, `0x3DA77C`) `[code]`. Whoever stores
  the ADC/sensor codes uses base+offset addressing or a memcpy; not found.
- Periodic consumer `0x1B3400–0x1B348E` (called from settings thunk `0x1B4820`)
  reads `0x9D264431/32` as u16 and calls `0x1158B4` — which is a bare **`RET`
  stub** (the real function starts at `0x1158B6`) `[code]` — then sends command
  `0xFE0002` to dispatcher `0x3BD034` (jump table `0x2789F8`:
  `0xFE0000`→set_flg 0x25 pat 4, `0xFE0001`→set_flg 0x25 pat 2,
  `0xFE0002`→sets dirty bit `0x9D1BBCBB` bit2, `0xFE0003`→ret) `[code]`.
  It also counts at `0x9D31EF1C` and at count ≥ 2 sets `0x68005FFF = 1` `[code]`.
- Related state bytes `0x9D3212FF–0x9D321304` and `0x9D264420` (compared with
  `0xE1/0xE2/0x1E`) exist in the same module; semantics `[unknown]` `[code]`.

### 2.5 Overheat protection: `[unknown]`

No throttle, shutdown-on-temperature, or threshold comparison over
`0x9D264431–34`/`0x9D321244` was found `[code]`. The string
`Complete operation and turn camera off immediately.` (`0x72F085`) is consistent
with a high-temperature warning `[guess]`, but its producing code is not located.
"Temp SZ/DG" limits (the `/%3d` second numbers) come from
`GetTempData` outputs, not from a decoded limit table `[code]`.

---

## 3. DORMANT / SUSPEND — task-state names, not camera power states

The strings at `0x3132C4` (`DORMANT `) and `0x3132D0` (`SUSPEND `) sit in a
format-string run: `0x3132DC WAIT `, `0x3132E4 READY `, `0x3132EC RUN `,
`0x3132F4 "  state: "`, `0x313300 "  priority: %d(%d)"`,
`0x313334 "*** task id: %d (%s)"`, `0x31339C "*** last context"`,
`0x3133F0 "backtrace"` `[code]`. This is a **task/exception dumper**, not a power
state machine.

Dumper at `0x1C88B0` (uses sprintf-style appender `0x1C8620`) `[code]`. It prints
the state name by testing bits of the task state byte (loaded at `0x1C8950` from
`+0x08` of the record):

| test (site) | bit mask | string loaded | name |
|---|---|---|---|
| `0x1C8954` `CMP #0` | value 0 | `0x3132EC` | `RUN` |
| `0x1C896A` `AND #0x02` | 0x02 | `0x3132E4` | `READY` |
| `0x1C8980` `AND #0x04` | 0x04 | `0x3132DC` | `WAIT` |
| `0x1C8996` `AND #0x08` | 0x08 | `0x3132D0` | `SUSPEND` |
| `0x1C89AC` `AND #0x10` | 0x10 | `0x3132C4` | `DORMANT` |

All five rows are `[code]` (each string load and each AND was read in the
disassembly). These match µITRON task states (TTS_RUN/RDY/WAI/SUSP/DORM)
`[guess]`. **There is no camera power-state machine behind these names.**
One unexplained occurrence: the word `0x003132C4` appears at mem `0x635E9C`
inside an undisassembled kernel-region blob; a code reference there is
unproven `[unknown]`.

What plays the role of "sleep" on the D3200 is the **standby/auto-off engine**
(§4) plus display/audio Standby states (§5).

---

## 4. Auto power-off / standby timer (the real "sleep" timer)

### 4.1 Timeout value tables `[code]` (u32 BE unless noted)

| table mem | entries | matches menu |
|---|---|---|
| `0x27A35C` | 4000, 8000, 20000, 60000, 1800000 (ms) `[guess: ms]`, then 0 | standby timer 4 s / 8 s / 20 s / 1 min / 30 min |
| `0x27A374` | 4000, 8000, 20000, 60000, 600000, 600000 | auto-off family "4 s 8 s 20 s 1 min 10 min" |
| `0x27A38C` | 8000, 12000, 20000, 60000, 600000, 600000 | auto-off family "8 s 12 s 20 s 1 min 10 min" |
| `0x27A348` | 300, 600, **900**, 1200, 1800 (seconds `[camera]` for the 900) | LiveView auto-off 5/10/15/20/30 min |
| `0x27A344` | 100 (u32) | unknown role `[unknown]` |

The LiveView 3-hour patch (id 8) edits `0x27A352`: `03 84` (900) → `2A 30` (10800)
`[camera]` — i.e. entry index 2 of table `0x27A348`, and its unit is **seconds**
on the camera `[camera]`. The 4000…1800000 tables read as **milliseconds**
(value match with the menu labels) `[guess]`. The apparent unit split between
`0x27A348` and the others, given they feed the same expiry comparison
(§4.2), is unresolved `[unknown]`.

### 4.2 Timeout selector `0x115BA4` `[code]`

Chooses the table by mode halfword `0x9D1BC82C` and kernel bit-field getters:

- flag `0x9D1BBCCC` bit-clear → fixed timeout `0x927C0` (600 000) `[code]`;
- state 3 → getter `0x41D34E` indexes table `0x27A35C` (standby timer) `[code]`;
- state 2 → getter `0x41D324`; value > 2 → `*(u32*)0x27A34C` (600), else index into
  table `0x27A348` (LiveView family) `[code]`;
- state 1 → getter `0x41D718` into table `0x27A38C` `[code]`;
- else → getter `0x41D286` into table `0x27A374` `[code]`;
- special case `0x115CDC–0x115CF8`: if `0x116F1A()` ≠ 0 and `0x9D264599` bit1 clear,
  timeout = `0x1B7740` (1 800 000 = 30 min) `[code]`.

Callers: `0x1146B2`, `0x1153B4`, `0x11572A` `[code]`.

### 4.3 Expiry check `0x115D8C` `[code]`

`now = kernel time service 0x40A88` (unit ms `[guess]`; see the unit question in
§4.1); `elapsed = now − *(u32*)0x9D1C6530` — the **last-activity timestamp**
(poked by many input handlers, e.g. `0x1134A6`, `0x113670`, `0x11744A`,
`0x1185D4`, `0x11916C`, `0x11AAB4`, …) `[code]`. If `elapsed ≤ timeout` → return
no-action `[code]`. Otherwise a chain of gates decides (all `[code]`):
getter `0x41E2DA`, `0x203304`, mode==3 checks, `0x9D1C6553` bit, `0x9D2640EB` bit,
window-mode nibble `0x9D26443E & 7 ∈ {4,5}` suppresses, bits of `0x9D264494` /
`0x9D26448C` force, `0x12A0E4`, and `0x41DE1A`/`0x41DDF4` comparison.

If the decision is "sleep": calls **`0x3BC04E` with argument `0x11`** at
`0x115E64` `[code]`.

### 4.4 The flag byte `0x9D263F39` and command API `0x3BC05A` `[code]`

`0x3BC05A`: `if (cmd < 0x82) jmp *(u32*)(0x2787CC + cmd*4)` — a command dispatcher
over the two bytes `0x9D263F39`/`0x9D263F3A` (jump table `0x2787CC` read from ROM)
`[code]`:

| cmd | handler | effect `[code]` |
|---|---|---|
| 0x00 | `0x3BC070` | clear bit1 of `0x9D263F39` |
| 0x01–0x09 | `0x3BC078` | set/clear 4-bit field of `0x9D263F3A` |
| 0x10/0x11 | `0x3BC110` | clear / **set bit0 of `0x9D263F39`** |
| 0x40/0x41 | `0x3BC0B6` | clear / set bit2 |
| 0x80/0x81 | `0x3BC0E4` | clear / set bit3 |

`0x3BBFBE`/`0x3BBFEC` wrap dispatch under semaphore `0x25` (wait/release via
`0x24D714`/`0x24D6E4`, syscall family wai_sem/sig_sem `[guess]`) and notify
`0x1B4FB0` with id `0x47` `[code]`. `0x3BBFA4` sets bit1 when argument `R4 == 2`
`[code]`.

**So: auto-off expiry sets bit0 of `0x9D263F39`** (`0x3BC04E(0x11)` → cmd `0x11`)
`[code]`. Consumers of the byte `[code]`: `0x1D71FE` (display region — compares the
low nibble with 6 and 8 as a display/UI state code), `0x24E20A` (record/play — ORs
`0x0A` into the low nibble), `0x384608`, `0x116F00`, `0x1177D4`, `0x137348`,
`0x17B4F2`, `0x17B7AE`, `0x3E9EC0`. The full semantics of the nibble codes and
bits 1–3 are `[unknown]` (partially decoded as shown).

### 4.5 Display-side standby (names only)

Trace strings exist for the display power-down APIs `[code]`:
`DisplayApi_Standby` (`0x3068A8`), `DisplayApi_HdmiAudioStandby` (`0x3056A4`),
`TftTask_OnMessage_Standby` (`0x3087E4`), `TftTask_OnMessage_TftBlStandbyNotify`
(`0x307A24`), `TftBacklight_Off/On/Standby/SetIllumiLevel` (`0x30BA18`–`0x30B9F0`),
`HdmiTask_OnMessage_Standby` (`0x30AE8C`), `HdmiIF_Standby` (`0x30DF30`),
`A: Time out!! Backlight-Off wait` (`0x308915`). The functions themselves are not
mapped to these strings by address (trace strings are not referenced by direct
LDI) `[unknown]`. What stays powered during standby (sensor? ISP? card?) is
`[unknown]`.

---

## 5. Power-off sequence

### 5.1 Entry: `[unknown]`

The power switch's interrupt/event is **not identified** `[unknown]`. The
interrupt backbone (status regs `0x6B000084–0x6B0000B8` → ISRs `0x042DF6–0x04370A`
→ 49 event ids → dispatcher `0x1A1F42` → RAM table `0x9D31EBFC`) is decoded in
`FIRMWARE-FULL-MAP.md` §5f, but the handler table is filled at runtime and no
event id is bound to a power function `[unknown]`.

Inline (no-event) ISR paths that are candidates `[code]`: shared status decoder
`0x42E58` (regs `0x6B000084/88/8C`) dispatches bits to events `0x0B–0x18` and, for
two bits, calls `0x19F202` / `0x19F21E` directly (each writes low-memory `0x70/0x7C`
resp. `0x80/0x8C` and `set_flg 0x2C` with patterns `0x800` / `0x2000`) `[code]`.
`0x19F254` tests `0x5000010B` bit2 (register next to the watchdog) and uses
`clr_flg 0x2C` + wait `0x24D4B2(…, 0x12C)` `[code]`. Semantics `[unknown]`.

### 5.2 Settings persistence (EEPROM write) `[code]`

An EEPROM driver exists at `0x1C48xx`, talking over the I2C API
(`0x1C1F7C` = `I2CApi_Request`, I2C master `0x5C002000`) `[code]`:

- write page fn `0x1C48FE`: builds a 2-byte address command, transfers via
  `0x1C1F7C`, on success logs (no-op logger `0x1C4A0E`) `"[EEPROM],Write,Addr,%02X,Data,%02X"`
  (`0x30DD08`), else `"[EEPROM]Write fail"` (`0x30DCF4`) `[code]`; then waits
  `0x24D5CA(5)` (5 ms write cycle `[guess]`), reads back via `0x1C1F7C`, compares
  and logs `"Write Enable"` (`0x30DCE8`, verify OK) or `"Write Disable"`
  (`0x30DCD4`, verify fail) `[code]`.
- wrapper `0x1C49F4` writes `0x70` bytes from offset 0 `[code]`; read path logs
  `"[EEPROM]Read fail"` / `"[EEPROM],Read,Addr,%02X,Data,%02X"` (`0x30DD28/0x30DD3C`)
  `[code]`.
- **Callers of `0x1C49F4`/`0x1C48FE` were not found** (no relative calls, no
  pointer tables) `[unknown]` — so the shutdown-time "save settings" call site is
  not identified.

### 5.3 Not determined

Shutter/mirror/lens parking at power-off, LCD-off ordering, and the final power
latch (how the firmware cuts its own power) are `[unknown]`. The mechanical error
string table (`0x43E8D0`) implies the firmware models "battery removed during
operation" `[code]`, but its detector is `[unknown]`.

---

## 6. Power domains / clock gating

**No power-gate or clock-enable register block is identifiable** `[unknown]`.
Specifics:

- Proven hardware from the corrected premises: HDMI `0x40050000`, sensor input
  `0x4000D100`, capture `0x4000D200/D300`, codec `0x50014xxx`, watchdog
  `0x5000010C`, I2C `0x5C002000`, misc SRAM `0x68000800–0x680065xx`, AF window
  `0x6F000000–0x6F00C02C`. None of these shows a power/clock-gate register
  `[unknown]`.
- Boot init `0x405F6–0x40820`+ programs a three-row register file at
  `0x50000100+N ← 0`, `0x50000200+N ← {0x7F,0xFF,0xFC,0x8F,0x30,0x5F,0x1F,0x08,0x49,0x7F,0x22,0x07,0x9F,0x0F,0xFF,…}`,
  `0x50000300+N ← {0x03,0xC3,0x40,0x3F,0x66,0x00,…}` for indices `0x00–0x16+`
  `[code]`. Given `0x5000010C` is the watchdog `[camera]`, this block is the SoC
  core control file (interrupt mask/priority rows are the leading
  interpretation `[guess]`); it is **not** proven to gate clocks `[unknown]`.
- Display/audio power-down exists only as Standby/Off API names (§4.5) `[code]`.

### 6.1 Watchdog `0x5000010C` `[camera]` — service loop `[code]`

> **Correction 2026-12-26:** no camera observation is cited for the `[camera]` tag on the watchdog (here and in sections 0 and 6). That `0x5000010C` is a watchdog is **not proven**; `INPUT-CONTROLS-MAP.md` says it may be an LED line.

- Boot writes `0x10` to `0x5000010C` at `0x40740` `[code]`.
- Default interrupt vector handler `0x40B4C` jumps to `0x40AD6` `[code]`, which
  sets `*(u8*)0x481 = 1` (unhandled-IRQ latch `[guess]`) and enters the loop at
  `0x40AE8`: write `0x00` to `0x5000010C`, delay `0x989680` (10 000 000)
  iterations, write `0x80`, delay again, then repeat with a shorter `0xF4240`
  (1 000 000) pair — an endless 0x00/0x80 toggle `[code]`.
- Runtime `0x5000010C` users: `0x1178EA`/`0x117920`, `0x126CFA–0x126D8A`
  (4 sites), `0x151A5C` `[code]` (semantics per site `[unknown]`).

### 6.2 Related kernel limit (for scale) `[code]`

The 20-minute record limit `0x124F80` is applied at `0x640DC`: `R4` is clamped to
`0x7D0` (2000) by `0x640C2–0x640D6`, then `if (R11==0 && R4 ≥ 0x124F80) R4 = 0x124F80`,
then `if (R4 < 0x3E8 = 1000) R4 = 0` `[code]` — a duration clamp in ms
(`[camera]` for the 20-min meaning, per project record).

---

## 7. Charging / AC power

`[unknown]`. The only "Charge" strings are Battery-Info menu labels
(`0x72CDA2` `Charge`, `0x72CDB6` `Battery age`) `[code]`; no charging state
machine, no external-power detect, no adapter strings in the English runtime
regions were found `[code]`. The D3200 has no in-body charging on the real camera
(the battery is removed to charge) `[guess]`, so the menu label is battery
chemistry/charge state, not a charger `[guess]`.

---

## 8. Ranked remaining unknowns

1. **Battery measurement path and thresholds** — how voltage/charge reaches the
   "Charge" display, and the low/critical thresholds. Blocks any safe battery
   related data patch.
2. **The power switch / power-off orchestrator** — which interrupt bit/event id is
   the switch, what the shutdown sequence is (settings save call site of EEPROM
   writer `0x1C49F4`, lens/mirror parking, power latch).
3. **Who latches `0x9D264431–0x9D264434`** (the raw SZ/DG temperature samples) and
   whether/where a thermal limit acts on `0x9D321244` (overheat protection).
4. **What stays powered in standby** and the mapping from flag byte
   `0x9D263F39`/`0x9D263F3A` states (nibble codes 6/8 etc.) to concrete
   display/sensor/ISP power actions; identities of the DisplayApi/TftBacklight/
   HdmiIF Standby functions.
5. **Timeout unit reconciliation** — table `0x27A348` is seconds on the camera
   (900 = 15 min `[camera]`) while `0x27A35C/0x27A374/0x27A38C` values match
   milliseconds, yet all feed the same expiry comparison at `0x115D8C`.
6. **Event-handler table `0x9D31EBFC` contents at runtime** (which event id, if
   any, serves battery/power) — needs the emulator or a camera session.
7. **Meaning of "SZ"/"DG" temperature channels**, the unit of table `0x341E24`,
   and the role of `0x27A344` (100) and of the `0x635E9C` pointer word.
8. **Charging/AC**: likely nothing to find, but not proven either way.

---

## 9. Safety

Nothing in this document proposes code changes. If battery or sleep behaviour is
ever patched, **data/values only** (e.g. timeout constants in the `0x27A3xx`
tables, clamps); never opcodes, registers or control flow. The PTP flash-write
path (`0xFC32` / `0x2072E0`) must never be called.

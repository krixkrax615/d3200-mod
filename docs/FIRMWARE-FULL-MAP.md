# Nikon D3200 firmware 1.04 — full map (clean rebuild, 2026-12-26)

Rebuilt from scratch on the corrected foundations. Supersedes all earlier
versions of this file, which contained unsourced and false claims.

## Rules for this document

- **Every claim carries: an address, what is read there, and one evidence tag**:
  `[camera]` seen on the camera, `[emulator]` firmware code run in the
  emulator, `[code]` read in the disassembly/tables, `[web]` external source,
  `[inference]` reasoning, `[unknown]` not established.
- `[camera]` is used **only** where a camera test exists. Never upgraded from
  `[emulator]` or `[inference]`.
- The firmware image occupies memory `0x40000`–`0xCBFFFD` (decoded image
  `b830104a.bin` = `0xC7FFFE` / 13,107,198 B) `[code]`. A constant inside that
  range is a **code/data address or a size**, not a hardware register, unless
  proven otherwise. (Older notes give ROM code+data as `0x40000`–`0xCA0000`
  `[code]`; `FIRMWARE-MAP.md` §1.)
- Address convention: `ghidra_addr = mem + 0x4FFC0000`; decoded-image offset =
  `mem - 0x40000`. ROM data is big-endian. FR (Fujitsu RISC) CPU, 16-bit opcodes
  with 32-bit immediates `LDI:32 #imm` `[code]`.
- **Hard rule:** changes may only alter values the firmware reads — instruction
  immediates (Class B) and ROM data (Class A). No opcode, register, control-flow
  or boot-code change. Every build is verified: 0 unexpected bytes vs stock,
  block CRCs correct, inverse round-trip == stock MD5
  `4aa15d2a092a0ae8a84672394a553fc2`.
  **But these are project conventions, not file-format/hardware enforcement**
  (`SAFETY-HEADROOM-AUDIT.md` §B `[code]`): `tools/verify-image.py` has no
  opcode/register/branch/class checker and a hard-coded build list that skips
  unlisted builds; the only structural protections are the two block CRCs, the
  header/block table and block0 (read as **MIPS code for the second processor**,
  not the main processor's boot block; `BRICK-SAFETY.md` correction 2026-12-26).
  **The SD-card reflash is not a built-in safety net**: the updater/flash writer
  are part of the main program (block1 `0x197C32`–`0x199FFF`, writer copied from
  `0x455AC4`), so a build that stops the main program before the menu has **no
  proven recovery** `[code]`+`[unknown]`. Whether the camera validates the CRCs
  is `[unknown]`; no secure boot/signature found.
  Passing every check is **not** proof that the camera will boot or that a change
  is values-only `[code]`+`[inference]`.

**Companion documents:** `FIRMWARE-MAP.md` (video pipeline knowledge base),
`KNOWLEDGE-MAP.md` (1:1 work evidence trail), `RECORDING-FLOW.md` (sensor→file),
`KERNEL-MAP.md`, `UI-MENU.md`, `SYMBOL-TABLE.md`, `MENU-SETTINGS-MAP.md`,
`AE-AWB-MAP.md`, `USB-FILESYSTEM-MAP.md`, `ONE-TO-ONE-TEST.md`,
`SENSOR-COPY-TEST.md`, `PATCHES.md`, `TESTING.md`, `BRICK-SAFETY.md`.
Per the working agreement, `KNOWLEDGE-MAP.md`, `PATCHES.md` and
`tools/d3200-0104-patches.json` are maintained by Claude Code, not here.

---

## 1. What the camera is (hardware)

| Part | What is known | Evidence |
|---|---|---|
| Sensor | 24 MP CMOS, designed by Nikon; silicon maker disputed (Renesas rumoured; die mark `NC81369R` in one comment) | `[web]` weak |
| Chip 1 | serial register port `0x80`, byte registers: rows, row step, row time, exposure. **Taken to be the sensor itself** | `[code]`, `[camera]` for rows and step |
| Chip 2 | serial register port `0x70`, 20-bit registers: row and column counts, timing. Sits between sensor and processor, converts and sends the rows. **Exact device unknown** | `[code]`, `[inference]` |
| Processor | Nikon Expeed 3 (`EI-175` reported), built on Socionext/Fujitsu Milbeaut: an FR control core plus fixed hardware pipelines. **No public register manual** | `[web]` |
| Main program | FR code with a real-time kernel (tasks, events, mailboxes) | `[code]` |
| Kernel | Softune REALOS/FR, a µITRON RTOS (named in strings at `0x0D0000` region: *"Softune REALOS/FR is Realtime OS for FR Family"*) | `[code]` |

Source: `RECORDING-FLOW.md` §1, `KNOWLEDGE-MAP.md`.

---

## 2. Memory map

| Region | What is there | Evidence |
|---|---|---|
| `0x40000`–`0xCBFFFD` | **the firmware image** (ROM code + data); decoded `b830104a.bin` | `[code]` verified size |
| `0x9D264xxx` | settings block (EEPROM-backed); lossless flag `0x9D264599`, window rect `0x9D2644D9`+ | `[code]`, `[camera]` |
| `0x9D24ABC8` | window table (runtime), 7 slots × `0x32` B; `(w,h)` at `+0/+2`, scales `0x100` at `+4/+6` | `[code]` |
| `0x9D9E585C` / `589E` / `57C2` | mode records (runtime-built), strides `0x16` / `0x18` / `0x0E` | `[code]` |
| `0x9D1BBE04` | channel object (assembled from settings fragment `0x9D2644D9` + window table + `0x9D94C87E`) | `[code]` |
| `0x9D24B0D8` | video session pointer | `[code]` |
| `0x9D295500`–`0x9D295A00` | kernel context/tables | `[code]` |
| `0x68000800`–`0x680065xx` | misc hardware / SRAM state (e.g. AE result `0x68005FD0`, exposure state `0x68006060`-`A8`) | `[code]` |
| `0x68000A4C`+ | kernel TCB (task control block) RAM | `[code]` `KERNEL-MAP.md` |

**Consequence (Claude Code's correction, verified):** constants like
`0x0041xxxx` (e.g. `0x41DEB6` holds FR code), `0x0056F000`, `0x00600000`
(6 MB size; `0x0888BE` passes `#0x00600000` as an argument), `0x00800000`
(8 MB; holds string `"zaniewy"`), `0x04000000` (64 MB, playback region size at
`0x6E446`) are **image addresses or sizes**, not hardware registers `[code]`.

---

## 3. Proven hardware blocks (address + what is read/written there)

| Block | Address | What is there | Evidence |
|---|---|---|---|
| HDMI interface | `0x40050000` | `0x1C5CD0` (regs `0x100/0x102`) = `HdmiIF_SetInputColorSpace`; `0x1C5DB8` (regs `0x50-0x5A`) = `HdmiIF_SetGainOffset`. Mode records `0x9D9E585C/589E` feed these functions. **HDMI output, not the image processor** | `[code]` (log strings at `0x30DECF`, `0x30DE51`), `[camera]` (patching it changed nothing in recorded video) |
| Exposure metering grid | `0x4000C020`–`0x4000C028` | written by `0x1DB6F2`, `0x1DBC8A`, `0x128830`; read by `LVAE` (`0x1CF964`, `0x1D340C`). Source table `0x310306`. **A side measurement, not a stage the picture passes through** | `[code]`, `[camera]` |
| Sensor input / row length | `0x4000D100`, `0x4000D106` | `0x4000D106` = row length | `[code]` |
| Capture block | `0x4000D200` / `0x4000D300` | keeps a window, writes a raw frame to memory (8 slots of 48.8 MB). **Does not feed the video** — moving its window changed nothing on screen | `[code]`, `[camera]` |
| Exposure block sums | `0x4000D800` | writes grid blocks to the frame record (`+0x60` brightness, `+0x4000` colour sums, `+0x14000` counts) | `[code]` |
| Picture stage | `0x4001xxxx` | whole rows, start column 7; makes the full picture and the 640-wide preview; picture objects (slots of `0x3F0000` B) | `[code]` |
| Recording resize | `0x400Fxxxx` / `0x401Fxxxx` | resize hardware → 1920×1080 frame; queue of 9 frames | `[code]` |
| Video codec registers | `0x50014xxx` | `0x50014000`, `0x50014100/4104` via `LDUH`/`ST` at `0x08A912+`; playback stream base/size `0x50014158`/`0x5001415C` (written `0x888AC`–`0x888C4`); 2nd channel `0x50014958`/`0x5001495C` (`0x888CE`–`0x888E6`, appears to be the recording side) | `[code]` |
| Codec shared work area | `[0x9D28FC28] = 0xC089B800` | playback region 2 | `[camera]` (read over USB) |
| Watchdog | `0x5000010C` | — | `[code]` |
| Raw-capture / AF window block | `0x6F000000`–`0x6F00C02C` | `0x6F000008`–`0x6F000016` = autofocus window registers; written by `0x129762`–`0x1299F4`, `0x1D359A`+. **Function not established**; earlier "sensor I2C" claim unsupported. **Not shown to be in the video path** | `[code]` |
| AudioDmaTask mailbox *(corrected: was wrongly called "motor mailbox")* | `0x5C001000` | 15 refs `0x1320AA`–`0x133BAA`, in the `AudioDmaTask_*` code region (strings `0x283AC0`–`0x28425B`, e.g. `AudioDmaTask_OnMessage_StartPlay`). Beeps / audio DMA, **not** the lens motor | `[code]` |
| I2C master *(corrected: was wrongly called "coprocessor mailbox B")* | `0x5C002000` (+`0x0A`, `+0x09`, `+0x01`) | `0x1C1F7C` = **`I2CApi_Request`** (log string `IN : I2CApi_Request(Addr:%08x)` at `0x30B938`), serializes opcodes `0x34` (16-bit addr+data write), `0x46` (byte write / u16 read), `0xa8` (block) into `0x19A29E`. Protocol: reg `0x5C002000`=0x00, `+0x0A`=0x25, `+0x09`=payload, reg=0x52 (execute), poll busy at `+0x01` (≤1000 iterations), `+0x0A`=0x05 (end); event flag `clr_flg(0x2C,~2)`/`set_flg(0x2C,2)` via syscalls `0xD1`/`0xD0`, semaphore via `0xC9`, completion `0x19A34C` | `[code]` verified in disassembly |

> **Correction 2026-12-26:** "start column 7" is wrong. 7 is table `0x35ECE8` +8, which moved the crop **down** (vertical). The horizontal start is +A (value 10). Same for the diagram below.

**`0x00BAA900`:** inside the image range (update file holds only `0xFF` there);
code `0x1FCC4A`–`0x20100E` uses it, so a device *may* live there, but "USB
controller" is **unproven** `[guess]`.

**Codec program:** `0xB1400`–`0xCD224` **looks encrypted** — a reading, not proof
`[code]`.

**Distinct hardware-address tallies** from a naive `LDI:32` sweep are **not**
used in this rebuild: that sweep counted image addresses and sizes as
registers (see §2).

---

## 4. The record path (sensor → file)

Source: `RECORDING-FLOW.md` §2 (path of one frame). Claude Code's correction:
"Use: sensor (chip 1) → chip 2 → sensor input block `0x4000D100` → picture
stage `0x4001xxxx` → recording resize → encoder → MOV."

```
sensor (chip 1 picks rows)                                        [code]
  |  serial port 0x80, sender 0x19F326 (byte registers)
chip 2 (picks how many columns per row)                           [code]
  |  serial port 0x70, senders 0x19F498 / 0x19F3E0
  |  rows arrive at the processor; 0x4000D106 = row length       [code]
  +--> capture block 0x4000D200/D300: window -> raw frame to memory
  |      (8 slots of 48.8 MB) — NOT the video path               [camera]
  +--> picture stage 0x4001xxxx: whole rows, start column 7;
         full picture + 640-wide preview; picture objects
         (slots of 0x3F0000 B)                                    [code]
            |
   recording picture task 0x240FF8 -> resize hardware
     0x400Fxxxx / 0x401Fxxxx -> 1920x1080 frame; queue of 9      [code]
            |
   encoder capture control task (encode_cc, 0x64E5x) -> H.264 hardware;
     10 stream buffers                                            [code]
            |
   entry task (encode_ent, 0x655xx) -> .MOV file on the card      [code]
```
- Audio and the file are written by the entry task `[code]`.
- The movie interface tasks take start/stop/pause messages (`movie_if`,
  `0xCF0xx`) `[code]`.
- The MOV write path: `encode_ent` `0x00064828`–`0x00066426` (create → add
  video/audio sample → chunks → udta/edit-list → close) → MP4 box writer
  `0x00075618`–`0x00083976` (`ftyp/moov/mdat/.../avcC`) → `fs_mbox_write` →
  SD driver `[code]` (`USB-FILESYSTEM-MAP.md`).
- HDMI (`0x4005xxxx`) is a **separate display path**, not in this chain
  `[camera]`.

**Not established:** the insides of the picture stage, resize and H.264
hardware (no public manual; only camera tests can show their limits); where the
kernel records why a recording stopped `[unknown]` (`RECORDING-FLOW.md` §10).

---

## 5. Sensor programming chain (the FOV control)

Source: `FIRMWARE-MAP.md` §6, `RECORDING-FLOW.md`.

```
capture mode -> readout state: 0x1DAC52, table 0x320ED0 -> 0x68006012  [code]
state -> sensor code: 0x124AE6, table 0x281330 -> 0x9D1E53D1           [code]
send code's registers: 0x1259E2 (start) / 0x125C32 (mode change)       [code]
   chip 1: port 0x80, sender 0x19F326, byte registers
   chip 2: port 0x70, senders 0x19F498 / 0x19F3E0,
           32-bit words = 12-bit address + 20-bit value
```
- capture mode 0 → code 6 (live view); mode 4 → code 8 (1080p, up to 30 fps);
  mode 5 → code 9 (720p) `[code]`.
- State→code (`0x124AE6`): 0 and 4 → 6, 2 → 8, 3 → 9, 5 → 10, 1 → 5.
  **State 1 is never selected**; codes 0–3 never selected `[code]`.
- Settings blocks: `0x30F4A8` (normal), `0x30F110`, `0x30ED78` (readout
  state 1) `[code]`.
- Sensor code tables: chip 1 page 1 (block `+0x6E0`, `0x80` B per code); row
  time chip 1 page `0xF0` (block `+0xD80` photo, `+0x1230` live view/video);
  chip 2 (block `+0xB368`, `0x134` B per entry; codes 6–10 use entries 1–5)
  `[code]`.
- Chip 2 register list (live view/1080p/720p) and the "width registers count
  single columns; chip 2 counts pairs" analysis: see `RECORDING-FLOW.md` `[code]`.
- Live view zoom: no path found that changes the sensor setting; magnified view
  is most likely an enlargement of the reduced live view `[inference]`.
  `0x680060C7` (0–3) is the live-view AF-area mode, not a zoom level
  `[inference]`.

**`0x129762`–`0x1299F4` is the raw-capture/`0x6F00xxxx` driver, NOT the sensor
driver** `[code]`. The sensor is set through the serial senders above, with
rows and columns camera-confirmed `[camera]`.

---

## 6. The 1:1 crop and the CENTRED build (camera-confirmed facts)

Source: Claude Code's `REPLY-TO-MIMO.md` §1, `KNOWLEDGE-MAP.md`,
`ONE-TO-ONE-TEST.md`, `SENSOR-COPY-TEST.md`.

| Fact | Source |
|---|---|
| Rows step = 1; column bit `0x1F` bit 0 (chip 1) | `[camera]` (ids 53/54; `SENSOR-COPY-TEST.md`) |
| Chip 2 sends **2012 column pairs** (id 68) | `[camera]` |
| Row length **4064** (id 70) | `[camera]` |
| Picture stage start = table `0x35ECE8` `+A` = **2014** (id 90) | `[code]` + `[camera]` |
| Exposure grid column **2051** (id 93) | `[code]` + `[camera]` |
| Best current build: **`CENTRED`** (ids 8, 24, 40, 53, 54, 56–61, 68, 70, 90, 93) | `[camera]` |
| Stage 2c was **not centred**; a clip started at sensor column ≈2008 of an ideal 2016 (PROBE5, same position setting) | `[camera]` |
| `PROBE9`: auto exposure works with the centred crop; the grid counts the incoming sensor row; grid position was the cause of the PROBE5 fault | `[camera]` `KNOWLEDGE-MAP.md` |
| Centring by values is **closed**: stage start 519 failed (recording interrupted), 2026-12-26 | `[camera]` `RECORDING-FLOW.md` |

> **Correction 2026-12-26:** the last row is withdrawn: 1:1 is centred (`CENTRED`, camera). The stage 2c row mixes two builds: column 2008 was measured on PROBE5.

**Removed as unsourced/false** (earlier map claimed `[C]` on all): image-centre
coordinates (2733/1932/2063–2803), the 2144/2432 clamp, reg `0x162`, frame
length 4125, and "720p playback decodes the 64 Mbps stream (id 94)". **Every
clip fails playback on builds with ids 94 and 95, 720p included** `[camera]`
(`KNOWLEDGE-MAP.md` §9c, §11). Stock firmware has not been re-tested.

> **Correction 2026-12-26:** stock firmware was tested later: normal-rate clips play, 64 Mbps clips do not (`KNOWLEDGE-MAP.md` section 14).

**Other established shipped mods:** 64 Mbps video (id 24, measured 61–63 Mbps
on 1080p) `[camera]`; 3-hour LiveView (id 8, timeout 900 → 10800 s) `[camera]`;
lossless NEF (id 40) `[camera]`.

---

## 7. Exposure metering (a side path, not the picture path)

- Grid table `0x310306`, stride `0x1E` per capture mode: `+0` first row, `+2`
  first column, `+4` block height, `+6` block width, `+8` blocks
  (rows<<8 | columns). 1080p (modes 4, 7): row 37, column 47, 60×80 pixels,
  18×24 blocks → measures columns 47–1967 `[code]`.
- Grid written to `0x4000C020`–`28` by `0x1DB6F2`, `0x1DBC8A`, `0x128830`
  `[code]`.
- Loop: grid `0x4000C020`-`28` measures blocks; `0x4000D800` writes them to the
  frame record; interrupt `0x129A78`, task `0x127B9C`, then `LVAE`
  (`0x1CC71E`–`0x1D3598`). Brightness path `0x68006074`/`78`/`80`,
  `0x68006070`, `0x68006084` → `0x68006064`; `0x1D263E` → `0x68006044`
  (shutter) and `0x68006030` (gain) `[inference on the names]`; task `0x123640`
  sends them to the sensor (`0x125B0C`) `[code]`.
- `LVAE` (`0x1CF690`, area `0x1CC000`–`0x1D4000`, state `0x68006060`–`A8`)
  contains no hardware register address; no input from the picture stage was
  found except a face position that selects blocks in the same grid `[code]`.
- **Exposure metering source is NOT established** — which hardware makes the
  numbers, and over which window, is not identified `[unknown]`
  (`KNOWLEDGE-MAP.md` §10). The "capture window" explanation is a hypothesis
  `[inference]`.

---

## 8. Kernel, tasks and events

Source: `KERNEL-MAP.md`, `FIRMWARE-MAP.md` §2, my own disassembly reads `[code]`.

- **Syscall gate:** `INT #0x40`, command in R12 (sign-extended byte); vector
  `0x00040CBC`, syscall table `0x00040B54`–`0x00040CB3` = 176 × u16 signed
  offsets from `0x40CB4` `[code]`. Commands are **negative bytes**, index =
  `cmd − 0x50`. **Decoded** (verified against the table, `INPUT-CONTROLS-MAP.md`
  §3) `[code]`:
  `0xC3`→`0x4238C`, `0xC4`→`0x424AC`, **`0xC9`→`0x41F14` = `sig_sem`**
  (semaphore table `0xD3CF4`), `0xCB`→`0x41F56`, `0xCC`→`0x42052`,
  **`0xD0`→`0x4209C` = `set_flg`** (flag table `0xD42C8`),
  **`0xD1`→`0x42136` = `clr_flg` (inverted mask)**, `0xD2`→`0x4215E`.
  µITRON service names confirmed from trace strings: `dly_tsk`, `get_mpf`,
  `get_mpl`, `rcv_msg`, `slp_tsk`, `wai_flg`, `wai_sem` `[code]`.
- **Full syscall API now named** (2026-12-26, `SYMBOL-TRANSFER-101-TO-104.md`)
  `[code]`: transfer of the **1.01 D3200 symbol map**
  (`conf/b830101a.dfr.txt`, 1,548 symbols) resolves **all 176 entries** to
  names — **58 distinct µITRON services** plus 118 entries pointing to the two
  stubs `sys_unsupported_function` `0x40CB4` / `sys_reserved_function`
  `0x40CB8`. Verified by exact handler-address match (`0x41F14` =
  `sys_sig_sem`, `0x4209C` = `sys_set_flg`, `0x42136` = `sys_clr_flg`); the
  kernel region has **no drift** between 1.01 and 1.04 `[code]`. Services
  include `sys_snd_msg`, `sys_rcv_msg`, `sys_wai_flg`, `sys_dly_tsk`,
  `sys_get_blk`, `sys_sta_tsk`, `sys_get_ver`, etc. This **closes** the
  "command meanings unknown" item that `KERNEL-MAP.md` had marked
  `[inference]`.

**⚠️ Correction to the "registration primitives" line below:** `0x1ADB30` /
`0x1AD78C` store **kernel semaphore/flag object ids**, not event-bus events —
the "event registration" framing in the older §5h was wrong. There are **two
separate mechanisms**: the `0x1A1F42` dispatcher with RAM table `0x9D31EBFC`
(event bus), and the µITRON `sig_sem`/`set_flg`/`clr_flg` kernel objects.
Do not conflate them `[code]`.
- **Kernel object tables** (format `u16 max_id, u16 record_size`, IDs 1-based;
  lookup `0x41E94`) `[code]`: tasks `0x000D3468` (77 × 28 B, RAM `0x68000A4C`+),
  semaphores `0x000D3CF4` (93 × 16), event flags `0x000D42C8` (84 × 16),
  mailboxes `0x000D480C` (26 × 12), mutexes `0x000D4968` (8 × 24).
- **Task table:** 77 tasks, entries/priorities in `KERNEL-MAP.md` §4 `[code]`.
  Symbol names from the emulator config: `int_40_syscall` `0x40872`,
  `Setup_TCBTable` `0x40AB6`, `Setup_FlagTable` `0x40B24`,
  `Setup_MessageTable` `0x40B4A`, `MillisecondTimer` `0x40CDE` `[code]`.
- **Video recording time limit** `0x124F80` = 1,200,000 ms = 20 min, loaded at
  `0x640DC`, `0x640E6`, `0x6427C`, `0x6428C`, `0x653B4` `[code]`.
- **LiveView limit** patch id 8 = one constant at `0x27A352`: `03 84` (900 s)
  → `2A 30` (10,800 s) `[code]` + `[camera]`.
- **Interrupt vector table** `0x000DFC00` (256 entries, default `0x00040B4C`)
  `[code]`; ISR stubs `0x00042C7C`–`0x0004370A`, R4 = event id `[code]`
  (`USB-FILESYSTEM-MAP.md`).
- **Event dispatcher `0x1A1F42`:** `if (event < 0x6C) { fn = *(0x9D31EBFC
  + event*4); if (fn) CALL fn; }`. The table is RAM, runtime-registered,
  108 slots `[code]`.
- **Interrupt status regs** `0x6B000084`–`0x6B0000B8` (14) `[code]`.
- **Event-id map (corrected 2026-12-26)** `[code]`: **82 distinct event ids
  `0x00`–`0x6B`**, each posted by an ISR stub in `0x42C7C`–`0x4370A` calling
  `0x1A1F42` with `R4` = event id (82 call sites; 59 in `0x043000`, 23 in
  `0x042000` 4 KB regions). Examples: `0x42C8C`→`0x00`, `0x42E6E`→`0x0B`,
  `0x42E80`→`0x12`, `0x43742`→`0x6B`. All 82 fit the dispatcher's
  `CMP #0x6C` (108-slot) guard; 82×4 = `0x148` B, so the used table is
  `0x9D31EBFC`–`0x9D31ED44`. **This replaces the earlier "49 event ids
  (0x0B–0x6A)" figure**, which came from a narrower sweep. The 14 status-reg
  ISR→event grouping from that sweep is still valid as a subset `[code]`.
  **Event 0x08 is posted by the codec result-ring feeder** `0x6A8A8`
  (`PLAYBACK-CODEC-MAP.md`) `[code]`.
- **Registration primitives** `0x1ADB30` (syscall 0xC9) and `0x1AD78C`
  (syscall 0xD0): both `if (R4) *R4 = R5; RET` — store the event id into the
  object; boot dispatcher `0x1A1FD0` registers a batch against `0x9D28A194`
  `[code]`.
- **`0x30B11C` is NOT a syscall table** — it is the HDMI task's message handler
  jump table (used at `0x1BD536`); `0x1BD7CA`/`0x1BD974` log as
  `HdmiTask_OnMessage_*`, `0x1BFD6A` as `HdmiTask_SourceClock_*` `[code]`.
- **Emulator limitation:** `INT #0x40` throws; harnesses NOP all `0x1F40`
  opcodes for runs that must pass through them `[code]`.

> **Correction 2026-12-26:** read with the correction above: these are kernel object ids, not event-bus events.

---

## 9. Settings / menu API

Source: `MENU-SETTINGS-MAP.md`, `UI-MENU.md`, `KERNEL-MAP.md` §10, my own
descriptor-table decode `[code]`.

- **Settings descriptor table `0x304D0C`** (also cited as `0x304D18`/`0x304D00`
  in older notes): 97 records × 16 B, ids 1–96 (id 0 = sentinel). Fields:
  `+0` u32 RAM storage address, `+4` u16 max byte length, `+6` u16 second
  length, `+8` u32 type ∈ {0,1,2}, `+0xC` u32 handler thunk (`0x1B48xx`) `[code]`.
  Accessors: get `0x1B4E2A`, set `0x1B4F02`, commit `0x1B4E82` `[code]`.
- Type distribution: 0 = read-only/system (21), 1 = menu-writable (45),
  2 = commit/notify (30); 3 virtual items (29, 77, 96) `[code]`.
- RAM bands: `0x9D264xxx` (51 items, main settings), `0x9D263xxx` (41),
  `0x9D292xxx` (1); ids 5–95 form one contiguous run `[code]`.
- Proved items: `0x9D2644D9` (id 7, 38 B movie window-config block, byte 0
  high nibble = window mode, dispatch `0x13853A` via `0x287D0C`);
  `0x9D2645BB` (id 3, image quality); `0x9D264542`/`0x9D2644FF` (id 5/6);
  `0x9D26441E`/`0x9D264419`/`0x9D26448B` (id 21/22/12) `[code]`.
- **Write path:** menu action → message (item id in `u16 @+4`) → settings
  service `0x194E00`–`0x195B40` (`0x195952` extracts id) → `0x1B4F02` clamps +
  `memcpy` into settings RAM → thunk syncs/fires events → consumers read
  `0x9D264xxx` `[code]`.
- **Display tree:** Menu (0x20 B) / MenuEl (0x10 B); BFT handler table at ROM
  `0x437478`, `0x30` B/record; string-id encoding proved (`Menu.cs
  ResolveString`) `[code]`. **Menu/MenuEl array base for 1.04 is not pinned**
  `[unknown]`.
- **EEPROM save/load path is unknown** `[unknown]`; `0x137FF2` is a list
  builder, not a writer `[code]`. Whether a patched default survives a power
  cycle is **not established** `[unknown]`.
- `0x233096` computes a centred crop, but **that path does not reach the
  recording** `[code]` (`FIRMWARE-MAP.md` §3).

---

## 10. USB / PTP / PictBridge / SD

Source: `KNOWLEDGE-MAP.md` §10-13, `USB-FILESYSTEM-MAP.md`, Claude Code's
`REPLY-TO-MIMO.md` §4 `[code]` / `[camera]`.

- **PTP command table `0x356968`–`0x356FE4`**: 83 Nikon service commands ×
  20 B (opcode, check, flag, two handlers) `[code]`; verified 1660 B = 83×20,
  `0xFC01` → `0x206A2A`. Read commands were used on the camera `[camera]`.
  - `0xFC01` enter service mode (`0x206A2A`): reloads settings block
    (`0x195D5A`), sets state `0x9D2FF400` `[code]`.
  - `0xFE34` read memory (`0x20ADEA`), any address/length; needs service mode
    (gate `0x20B714`); **no write seen in the handler** `[code]`.
  - `0xFE31` read relative to settings block base `[0x9D9E4294]`, ≤ `0x800` B
    `[code]`.
  - `0xFC02` exit service mode (`0x206AFA`); also sets a bit in `0x9D26459A`;
    whether stored permanently: `[unknown]`.
  - **`0xFC32` and handler `0x2072E0` write settings to flash — never send**
    `[code]`.
  - **All 83 commands now named** (`SYMBOL-TRANSFER-101-TO-104.md` §3b)
    `[code]`: constant **`+0x172A`** shift maps 1.01 `ptpFunctionXXXX` names
    onto every 1.04 handler (83/83 exact; prologue rate 97/100 in that region
    vs 6/100 at delta 0). **34/83** also get semantic names from the D5100
    `ptp_OC_*` dictionary: `0xFE01`–`FE05` firmware/version reads,
    `0xFC44`/`FC46` NEF oversized / NEF compression raw, `0xFE42` getTemps,
    `0xFD63`/`FE63` write/dump lens data, `0xFD80` restore settings,
    `0xFE91` button test, `0xFC96` SetDateTime, `0xFDE1` Movie_StartStop,
    `0xFE34` DumpMem (the read-memory command `UsbRead.exe` uses),
    `0xFDB1`/`FEB1` = the `0x356680` access-map walkers. The `check` handler
    (word 3) is a separate permission gate, does **not** follow the shift
    `[unknown]`. This **closes** the "75 unclassified PTP commands" item.
- USB identity: VID `0x04B0`, PID `0x042C`; device descriptor `0x00444804`;
  interface class 06/01/01 (PTP/MTP bulk-only); EPs `0x81` IN 512, `0x02` OUT
  512, `0x83` INT IN 8; string `"NIKON DSC D3200"`; built by
  `0x00201578`–`0x00206A18` `[code]`.
- PictBridge/DPS: XML schema `0x0036AB00`–`0x0036B1E8`, parser
  `0x00252572`–`0x002542DC`, PTP objects `DREQUEST.DPS`/`DRSPONSE.DPS`/
  `DDISCVRY.DPS` at `0x00278E64`, `DpsCommTask.c` code
  `0x0010E4A8`–`0x001129E2` `[code]`.
- SD host regs `0x64000000`/`0x64000110`/`0x64000280`, driver
  `0x00164DEC`–`0x0016C75C`; FAT12/16/32 detect + boot-sector builder
  `0x0016C75C`–`0x0016E500`; FS is a mailbox server (`fs_mbox_write`, etc.)
  `[code]`.
- Codec work area `[0x9D28FC28] = 0xC089B800` (playback region 2) `[camera]`;
  status halves at `+0x1C80`..`+0x1C8A` are copied by error handlers
  `0x6A988`, `0x6AAB0` — **meaning unknown** `[unknown]`.

---

## 10b. Autofocus measurement and lens drive

Source: `AF-LENS-MAP.md` (trace completed 2026-12-26), verified against the
disassembly for the I2C claims.

**AF measurement data path** `[code]`: printer `0x3DA6A0` prints the u32 at
`0x68005FD0+0`; publisher `0x186D44` (kernel task 39) copies it from job field
`+0x4FDC` of a `0x4FE0`-byte pipeline record popped from queue `0x9D764EA0`
via `0x13A8FE`. Result-block layout mapped: AF/Bv/Tv/Av/Sv/Ev ↔ job fields
`+0x4FDC/+0x4FF6/+0x4FCD/+0x4FFA/+0x4FD4/+0x4FD6/+0x4FD0`. Job pipeline:
queues `0x9D764Exx`, state byte `+0x90`, type byte `+0x4FCA` dispatching table
`0x295D4C`. AF-mode EXIF enum: job `+0x303` bits 6–7 → `0x28CA1C` =
AF-S/C/A/F; `+0x2F3` bit 0 = MANUAL. `0x1D4DF4` computes AF/metering-window
row readout timing (LUTs `0x31D51C/0x31D4F8`).

**Algorithm not determined** `[unknown]`: no FR code writes a computed value to
`+0x4FDC` (every access is list-link or block copy) — the metric is likely
DMA-filled by the imaging engine, or in Ghidra-undecodable regions
(`0x244E58/0x2450E6`). Contrast-detect vs phase-detect **cannot be honestly
decided** from this image.

**Lens-drive path (resolved)** `[code]`: focus moves go over **I2C to the lens
CPU** (the AF-S motor lives in the lens). `0x1C1F7C` `I2CApi_Request`
serializes messages into `0x19A29E` (§3 I2C master row). Kernel syscalls are
only flag/semaphore/lock plumbing, **not** motor drivers.

**Aperture / shutter** `[code]`: body mechanics on the DSP sequencer block
`0x04000000/1000/2000`; error table `0x43E8D0` names the physical stops —
Mirror Up/Down **photo-interrupter** sequence errors, **Front-curtain Run Time
Out**, **Aperture Control Pulse/OverRun/UnderRun** (pulse-counted lever),
separate **E-lens electronic iris** errors. Timing/pulse program in the
`0x9D1C29AC` table (count + u16 array), built at `0x3BD43E`–`0x3BE910`,
clamped against the `0x9D1B8C2C` state sum.
*(Second-look flag from §12 still applies to the `0x04000000` address reading.)*

**Ranked unknowns** `[unknown]`: who computes job `+0x4FDC` (emulator
watchpoint during half-press); AF search state machine (`0x295D4C` case
semantics); which I2C opcode/payload is the actual focus-drive command;
lens-data tables (focal/aperture/distance) — candidates `0x131080`,
`0x1CB49E`/`0x9D2FF270`; DSP register field meanings + shutter sequence order;
error-table indexer into `0x43E8D0`.

## 10c. ISP / metering / codec registers — verified detail

Source: `ISP-EEPROM-MAP.md` (trace completed 2026-12-26; checked against §7's
parent-verified resolutions). All items `[code]` unless tagged otherwise.

- **Exposure grid register map:** source record fields → registers `+0x00`→
  `0x4000C020` (first row), `+0x02`→`C022` (first column), `+0x04`→`C024`
  (block height), `+0x06`→`C026` (block width), `+0x08`→`C028` (grid =
  `(rows<<8)|cols`, `0x1218` = 18×24). `C054/C056` duplicate the block size;
  `C030`–`C04E`, `C050/C052`, `C062`–`C06A` are fixed constants with **no reader
  code** — meaning `[unknown]`.
- **Source tables** (30 B/mode, big-endian u16 fields): `0x310306` (video;
  mode 4 = `0x31037E`: row 37, col 47, 60×80 px, 18×24 blocks → columns
  47–1967), LV `0x3102E8`, photo `0x310432`/`0x3104E6`.
- **Sensor input:** `0x4000D106` = row length; code writes 2048 / 6080 / 6144
  (`0x1DBB88`/`0x1DBB96`: R8==1 → 6080, else 2048 — matches §7), plus
  `0x128F84`–`0x128F9C`. Camera-tested values are 2048/4064; **4064 is not
  located as an immediate** `[unknown]`. `D104` always 0 `[unknown]`;
  `D100` = run/stop bit pattern.
- **Capture channels:** `0x4000D200`/`D300`/`D400`/`D500` = four channels,
  `0x100` apart, filled from `0x5C`-byte records at `0x30F4A8`/`0x30F110`/
  `0x30ED78` by `0x1DBA2A`–`0x1DBA86`. Record fields: `+0x42` row start,
  `+0x44` column start, `+0x4C` rows/2, `+0x4E` columns kept, `+0x50` bytes
  per row, `+0x48` buffer address, `+0x02` bit `0x4000` enable. **Does not feed
  video** `[camera]`.
- **Metering write-out:** `0x4000D800` (brightness `+0x60`, colour sums
  `+0x4000`, counts `+0x14000`); pointer regs at `+0x68/6C/7C/80/84`.
- **Scaler engines:** `0x40020000`/`0x400F0000`/`0x401F0000`, `+0x0C =
  0x8000` start/reset (`0x1A36E0`/`0x1A36FA`/`0x1A3716`); engines 1–2 are the
  recording resize.
- **Codec:** `0x50014158`/`5C` = buffer 0 base (`[0x9D325EF0] & 0x3FFFFFFF`)
  / size `0x600000`; `0x50014940`/`44` = second bank; `0x50014100/104/108`
  written but unnamed. Rest of `0x5001xxxx` = accessor micro-fns only
  `[unknown]`.

**EEPROM persistence verdict — `[unknown]` for the 97 menu settings.** Pieces
exist but no chain ties them together:
- I2C byte driver `0x1C4876`/`0x1C48FE`, device `0xA8`, `[EEPROM]` log strings,
  "AxisSensor" template → **settings or IMU EEPROM: `[unknown]`** (no caller of
  the read function).
- `(id, ram_addr, len)` table `0x356680` (12-byte stride), walked by
  `0x20A518`/`0x20A5AA`. **RESOLVED 2026-12-26 `[code]`:** it is the **PTP
  settings-access map**, not a persist list. Both walkers appear as handlers in
  the PTP command table `0x356968`: `0xFDB1`→`0x20A518`, `0xFEB1`→`0x20A5AA`,
  and both call the service-mode gate `0x20B714`. The records match the settings
  descriptor RAM addresses/lengths exactly (e.g. `+00`: id 1, `0x9D2645D4`,
  len 3; `+48`: id 5, `0x9D264542`, len `0x43`=67; `+72`: id 7,
  `0x9D2644D9`, len `0x26`=38). **These are service-mode
  PTP settings read/write commands — do not call them.**
- 96-item serializer `0x195158` posts to task 7, receiver untraced `[unknown]`.
- **No defaults blob found for the 97 items** `[unknown]`.

**The one proved non-volatile path** is a **different** RAM area
(`0x9D979D64`, the sensor/capture lists block): boot load `0x195D5A` (if flash
`0xD40000+0x186EC` == `0x454E444D` "ENDM" → `memcpy` from `0xD40000`, else
from mirror `0xD60000+0x186EC`), save `0x19600C` (stamps "ENDM" at `+0x186EC`,
`+0x321EC`, `+0x4B8BC`, programs `0xD40000`/`0xD60000` and `0xDC0000`/`0xDE0000`),
restore defaults `0x195F62` (`memcpy` from ROM `0x296C00` → `0x9D979D64`, then
`0x19600C`). **A patched ROM default here does NOT survive power-off** — the
flash copy wins whenever "ENDM" is present, and `0xD40000` is outside the
update image `[code]`.

## 10d. Power, thermal and standby

Source: `POWER-MANAGEMENT-MAP.md` (trace completed 2026-12-26). Its task-state
bit map was independently settled and **matches the parent-verified §7
resolution** exactly (0→RUN, `0x02`→READY, `0x04`→WAIT, `0x08`→SUSPEND,
`0x10`→DORMANT at `0x1C896A`–`0x1C89BC`). All `[code]` unless noted.

- **Battery: `[unknown]`.** Strings prove the features: `0x72F05D`
  "Recharge battery.", `0x72F06F` "Battery level is low.",
  `0x72CDA2/0x72CDA9/0x72CDB6` Battery-Info labels, `0x72DFA6`
  battery-type rejection, `0x27A854` "@Battery Removal Error" (via pointer at
  `0x43E8D0`). **No ADC read, no voltage constants, no gauge code found.**
- **Thermal: partial.** `0x3DA6A0` prints `"Temp SZ:%4d/%3d DG:%4d/%3d"`
  from raw u16s at `0x9D264431`–`0x9D264434`, converted by `GetTempData`
  `0x1E2DDC` via table `0x341E24` (370, 370, 306, 274…), cached at
  `0x9D321244`. **Raw-sample writer and any overheat throttle: `[unknown]`**;
  the `[TempSen]` trace call is a compiled-out no-op.
- **DORMANT/SUSPEND are NOT camera power states** — they are **µITRON task-state
  names** in the dumper at `0x1C88B0`. The real "sleep" is the **auto-off
  engine**: timeout tables `0x27A35C`/`0x27A374`/`0x27A38C`/`0x27A348`,
  selector `0x115BA4`, expiry `0x115D8C` vs last-activity `0x9D1C6530`,
  action `0x3BC04E(0x11)` → command dispatcher `0x3BC05A` sets bit 0 of
  `0x9D263F39` (consumers `0x1D71FE` display, `0x24E20A`, `0x384608`).
  ⚠️ **Timeout unit mismatch `[unknown]`:** `0x27A348` is **seconds**
  (`900` = 15 min) `[camera]`, while the other tables read as **milliseconds**
  `[code]` — not reconciled.
- **Power-off: entry `[unknown]`.** Persistence half decoded: EEPROM write page
  `0x1C48FE`, wrapper `0x1C49F4`, via `0x1C1F7C` `I2CApi_Request` — **but no
  locatable caller**.
- **Watchdog / boot:** default vector `0x40B4C`→`0x40AD6` sets `0x481=1` then
  loops forever at `0x40AE8` toggling `0x5000010C` between `0x00` and `0x80`
  with 10,000,000 / 1,000,000-iteration delays. Boot `0x405F6`–`0x40820`
  programs the `0x500001xx`/`02xx`/`03xx` register file (mask/priority rows
  `[guess]`, **not proven clock gates**). **No power-gate / clock-gate registers
  found anywhere.**
- Kernel video-limit site: `R4 = clamp(value, 0, 0x7D0); if (R11==0 &&
  R4 >= 0x124F80) R4 = 0x124F80; if (R4 < 0x3E8) R4 = 0` — `0x124F80` is a
  max clamp on a duration in the `0x640DC` kernel region.
- **Charging / AC power and standby power domains: `[unknown]`.** `0x9D263F39`
  nibble semantics `[unknown]`.

## 10e. Input / controls — key codes and the UI half

Source: `INPUT-CONTROLS-MAP.md` (trace completed 2026-12-26), 58 evidence tags
(33 `[code]`, 17 `[unknown]`, 4 `[emulator]`, 4 `[guess]`).

- **Proven input hardware: essentially none.** The `0x00800000`
  "pinmux/button block" premise is **refuted** — all 189 uses classified as bit
  masks, syscall args, comparisons; **zero MMIO accesses**, and that address
  lies inside ROM `[code]`. Proven: the shared-IRQ backbone
  (`0x6B000084`–`B8` → stubs `0x42C7C`–`0x4370A` → dispatcher `0x1A1F42` →
  runtime table `0x9D31EBFC`), and a generic pin layer at `0x19F0xx`
  (read-pin `0x19F0CC` = `(port<<4)|bit` → `0x50000100+port`) over a
  `0x50000xxx` port block `[emulator]`.
- **No pin IRQs installed** (all default vectors) → buttons are shared-IRQ
  sources or polled — which is `[unknown]`.
- **Input read task/ISR: `[unknown]`.** No scan loop, key-map table, debounce or
  quadrature routine found. ISR event ids `0x0B`–`0x6A` cannot be named because
  the `0x9D31EBFC` table filler is unfound.
- **Decode/delivery (proven UI half):** key codes are **32-bit one-hot flags**
  dispatched at `0x3706C6` (92 sites) and `0x110194` (12 sites):
  `0x800/0x1000/0x2000/0x4000/0x8000` drive MenuEl cursor walks via Menu*
  `0x9D1B8C2C` + BFT RAM `0x9D31421C` (ROM `0x437478`); `0x4000` also fires
  redraw `0x39E014`/`0x39E8FE`. A small-int code space (`4`/`8` at `0x1100D8`)
  feeds these. Menu actions → settings message → `0x194E00`–`0x195B40` →
  `0x1B4F02` (table `0x304D0C`) `[code]`.
- **End-to-end:** only the **UI half** (key code → MenuEl walk → BFT handler →
  settings store). Shutter release and movie-record could **not** be traced
  from hardware to capture (`0x1DB6F2`) / record start `[unknown]`.
- **BFT layout:** resolved in §7 of `PAUSED-AGENTS-EVALUATION.md` — `0x3706C6`
  is at `+0x1C` (word 7), `0x39D2A4` at `+0x28` (word 10); both statements
  are true, no disagreement `[code]`.

## 10f. Movie playback → codec → display (the Hy4 trace)

Source: `PLAYBACK-CODEC-MAP.md` (trace completed 2026-12-26), all `[code]`
except the patch-effect analysis which is `[inference]`.

**Frame handoff:** `decode_ent` `0x71574` picks a GOP descriptor
(`0x9D290998 + idx*0x3E0`), sets state 2 at `0x7169C`, per frame calls
`0x7185A`. That takes a free picture slot from the 9-entry queue
(`0x6A676` → `0x9D28FC48`), builds a `0x14`-byte entry record, walks NAL
tables via `0x69370`, then hands off:
`0x6A74E` → `0x89DBE` (record `[0x9D313648]+idx*0x60`, with `+0x14` =
`addr − [0x9D325EF0] + 0xC00000`) → `0x892CE` (33-entry ring `[0x9D313620]`)
→ `0x69E50` event 7 → `0x89660` **doorbell `0xA680` @ `0x50010008`** +
**mailbox halfword @ `0x50018050`**.

**Return:** codec pushes into a 21-entry ring `[0x9D313628]`; `decode_cc`
`0x71A18` → `0x71C2C` → `0x6A81C` → `0x893E2` (pop) → **`0x89E54`** reads
`[0x9D31364C]+idx*0x60` (PTS `+0xC`), result stored to
`[0x9D290820]+0x14+idx*0xC` and matched to state-2 descriptors. `0x71C90` is
`decode_disp`.

**Codec window setup, precise** `[code]`: two parallel branches at
`0x888AC`–`0x888C4` (playback) and `0x888CE`–`0x888E6` (recording), selected
by `CMP @(R14,0x024),R0` at `0x888A0`/`0x888A2`. Each branch writes one
**base** and one **size**:
- playback: `0x8AB24` → `0x50014158` = base `[0x9D325EF0] & 0x3FFFFFFF`
  (mask applied at `0x888BC`); `0x8AB38` → `0x5001415C` = size `0x600000`
  (`LDI:32 #0x00600000` at `0x888BE`).
- recording: `0x8AE1E` → `0x50014958` = base (mask at `0x888DE`);
  `0x8AE32` → `0x5001495C` = size `0x600000` (at `0x888E0`).

So `0x50014158/5C` is the **playback** base/size pair and `0x50014958/5C` the
**recording** one; both written by the `0x888AC`/`0x888CE` call sites. The
accessor micro-functions are a contiguous auto-generated `RET:D; ST/LD` block
`0x8A912`–`0x8AF18`, with a setter+getter pair per register at stride `0x14`
(`0x50014100`, `104`, `108`, … `0x50014188`; then `0x50014900` … `0x50014988`).
`0x50014940`/`44` and `0x50014954`–`0x5001495C` are simply **members of that
second bank**, not a separate "second bank" `[code]`. Size unit `[unknown]`.

**Patch effects on playback — all `[inference]`, no camera proof:**
- **id 95 is NOT the first suspect on its own** — `USBPLAY` (id 94, **no
  codec-size change**) failed the **same way**, so `0x888BE`/`0x888E0` cannot
  be the sole cause `[camera]`. What both builds share: ids 8, 24, 40 and the
  12 buffer sites. id 95 adds 12 playback buffer/capacity/limit sites plus the
  two `0x888BE`/`0x888E0` codec-size immediates (`0x600000` → `0x980000`, the
  latter hitting the **recording** channel `0x5001495C` by mistake).
- **id 24** indirect only (changes clips, not the player); **ruled out** as the
  observed cause by the stock-rate-clip control `[camera]`.
- **id 8** (single LiveView timeout `0x27A352`) low; **id 40** low/unknown.
- Both failing builds share ids 8, 24, 40 and the 12 sites → **nothing isolates
  cleanly**. **Deciding test: stock firmware on the same card** `[unknown]`.

## 10g. Static proof: do ids 8 / 24 / 40 touch movie playback?

Done 2026-12-26 at Claude Code's request. All `[code]` from the disassembly.

**id 8** (LiveView 3-hour): a **single ROM u16 at `0x27A352`** (`0x0384`=900 →
`0x2A30`=10800). Readers of that timeout table (`0x27A348`/`0x27A34C`/
`0x27A35C`/`0x27A374`/`0x27A38C`/`0x27A3A8`/`0x27A3A4`/`0x27A3D8`):
**9 sites**, all in the **auto-off engine** (`0x115BB0`, `0x115BB6`,
`0x115BBC`, `0x115C64`, `0x115C7A`, `0x11762E`, `0x1176A6`, `0x1177A2`)
plus one at `0x11BCA6`. **Zero readers in any playback/codec region** — so id 8
does not feed movie playback `[code]`.

**id 24** (64 Mbps): 72 `LDI:32` immediates inside the bitrate-setup function
at `0x63940` (sites `0x6398C`–`0x63CD6`). Callers of `0x63940`/`0x63920`:
`0x62CCE`, `0x64254`, `0x64D4E`, `0x6617A`, `0x6C9AA` — **all in the
kernel/record region** (`0x6xxxx`), none in playback. This is the **record**
bitrate, not the player `[code]`. Consistent with the stock-rate-clip control
ruling it out `[camera]`.

**id 40** (lossless NEF): the settings byte `0x9D264599` has **65 reader
sites** — 34 in imaging (`0x10`–`0x1Axxxx`), 24 elsewhere, 3 kernel/boot
(`0x4478C`, `0x44886`, `0x5C73C`), 2 auto-off (`0x11588C`, `0x1158F0`), 2
NEF/compression (`0x15F4CE`/`0x15F592` region). **Zero readers in the
playback-decode, codec-ring, codec-accessor, or MP4-writer regions** `[code]`.
Its 18 patch sites span `0x15F4EA`–`0x235246`.

**Conclusion `[inference]`:** none of ids 8/24/40 has a *static* reader inside
movie playback. This does not rule out an indirect state effect, but no such
path was found.

**Q2 — the result-ring feeder (caller of `0x8942E`):** the **only** caller is
`0x6A880`/`0x6A886` (codec-ring/error region). On success it calls `0x69E50`
with `R4=0x08` (event 8); on failure it posts error `0xD19F8` via `0x197C28`
and returns `0xFF` `[code]`. The push itself (`0x8942E`) reads the ring base at
`[0x9D31362C]`, uses `+0x54` as write index and `+0x60` as read index, stores
the value via `0x6A8B6`, increments modulo **0x15 (21 entries)**, and returns
`0xFE` if the ring is **full** (`0x8946A`–`0x89470`) — that full-ring return is
the likely "skip a record" seam `[inference]`.

## 10h. Live runtime state from a USB memory read (2026-12-26)

Read-only USB read via `tools/usb-read/UsbRead.exe` (only `0xFC01`/`0xFE34`/
`0xFC02`), captured into `evidence/usb/hy4-20261226/`. Enter/exit service
`0x2001`; check bytes at `0x00063D16` = `C0-C4-F0-0C-C1-E4-F0-0A` exact
`[camera]`. **Camera was idle** (no playback active): playback exit code at
`0x9D29096C` = 0 (not 3/4); decoder ring pointer `[0x9D313620]` = 0;
decoder status area `[0x9D28FC28]` = 0 `[camera]`.

**A second dispatch table found (runtime-filled), at `0x9D31EE90`** `[camera]`
+ `[code]`:
- `0x1A936C` is the dispatcher: `R13 = 0x9D31EE90`, `R6 = R4<<2`,
  `LD @(R13,R6),R0`, `CALL:D @R0` — a **4-entry function-pointer table**,
  index passed in R4.
- The 4 entries read at runtime: `0x9D31EE90`→`0x1A9752`,
  `0x9D31EE94`→`0x1A9830`, `0x9D31EE98`→`0x1A9CAA`,
  `0x9D31EE9C`→`0x1A9D28`. All four are real FR functions (`STM1`/`ST RP`/
  `ENTER` at each target) and all four use the same object `0x9D28A244` with
  wait-flag helper `0x1AD83C` (timeouts `0x3E8`=1000, `0x1F4`=500) and
  `0x1AD7B6`. So this is a **4-way mode/state handler table** `[inference]`.
- Pointers `0x9D31EEF0/F4/F8/FC` → `0x304C84` `"HDX 6.04"`, `0x304C90`
  `"SanDisk"`, `0x304C98` `"HDX 6."`, `0x304CA0` `"HDX 5."` — **card/media
  identification strings** `[code]`; referenced by `0x1B0DA0`/`0x1B0DC6`/
  `0x1B0DF8`/`0x1B0E1E`. So `0x9D31EExx` is a mixed runtime state/ID area,
  **not** the event table `0x9D31EBFC`.

**What idle clears** (comparison with the earlier active-playback captures
`20261226-144609-*`, 13 differing bytes, all now zero) `[camera]`:

| Addr | During playback → idle |
|---|---|
| `0x9D31EEA4` | `0x0005E398` (ROM address, bytes `A8 05 F3 09...`) → 0 |
| `0x9D31EED0` | `0x03ABB000` → 0 |
| `0x9D31EED4` | `0x0233C800` → 0 |
| `0x9D31EED8` | **`0xC089B800`** → 0 — this is the codec shared work area in playback region 2, matching `[0x9D28FC28] = 0xC089B800` |
| `0x9D31EEDC` | `0x80000000` → 0 |

So `0x9D31EED8` is a **runtime copy of the codec work-area pointer** `[code]`
+ `[camera]`. This confirms the codec status halves `+0x1C80..+0x1C8A` live in
that `0xC089B800` area, and gives a clean idle-vs-active state signature.

`0x9D290000` (0x2000 B) is almost entirely zero at idle — one nonzero word at
`0x9D291C00` = `0x9D291BC4` (a self-pointer into the same block) `[camera]`.

**Still `[unknown]`:** which firmware build is installed (the read's check
bytes are at an unpatched address, so they cannot distinguish builds); the
contents of the actual event table `0x9D31EBFC` (not in this tool's read set);
the active-playback ring/status values (the camera was idle).

## 10i. Emulator watchpoints (WatchProof) — runtime access proofs

Built `tools/fr-harness/WatchProof.java` — a **data watchpoint** harness using
the emulator's `MemoryActivityListener` (`onLoadData8/16/32`, `onStore8/16/32`,
`matches`) that logs every access in a chosen address range **with the PC that
caused it**. Setup matches `ChainProof` (image at `0x40000`, `NOP_INT` replaces
2251 `INT #0x40` opcodes, mapped/zeroed RAM pages, `STOP` trampoline). Modes:
`SERIAL`, `RING`, `RINGFULL`, `AE`, `PIN`, `EVENT`. All results below are
**`[emulator]` with synthetic crafted state** — they prove *which instruction
accesses which address*, not a full camera behaviour.

| Mode | Run | Watch result |
|---|---|---|
| `SERIAL` (`0x195158`) | STOP after 813 steps | **130 writes, 8 reads** in `0x9D264000`–`0x9D265000`: 128 `W32` zero-fill of two `0x40`-word areas `0x9D264BEC`–`C60` and `0x9D264CEC`–`D60` at PCs `0x195194`/`0x19519E`; **2 nonzero `W8`: `0x9D264CEC`=`0xFF` at `0x1951FE`, `0x9D264DF8`=`0x02` at `0x195230`**; 8 `R8` of scratch bytes `0x9D264DEE/DF0/DF2/DF3` (last reads `0x9D264CEC`=`0xFF` at `0x195250`) |
| `PIN` (`0x19F0CC`) | STOP after 18 steps | **1 read `0x50000100` at PC `0x19F0DE`** — confirms the pin-read primitive reads the port block base |
| `AE` (`0x1CC80A`) | STOP after 93 steps (gate=1) vs 117 (gate=0) | 1 read of gate byte `0x68006012` at PC `0x1CC8DA`. With synthetic R4/R5 no writes appeared in `0x68006000`–`0x68006100`, so the claimed candidates `0x68006084/88/8C` were **not reached** with these inputs `[unknown]` |
| `RING` (`0x8942E`, write idx 0, read idx 5) | LIMIT 20000 steps at PC `0x1E0B68` | Reads `0x9D31362C` (ring base), `0x9D313760` (read idx), `0x9D313754` (write idx) at PCs `0x89444`/`0x89448`/`0x8944C`; **push `W32 0x9D313700`=`3` at `0x8945C`** |
| `RINGFULL` (write idx 4, read idx 5) | LIMIT 20000 steps at `0x1E0B68` | **push `W32 0x9D313710`=`3` at `0x8945C`** (= ring + 4×4). Confirms `ST R4,@(R13,R0)` with `R13 = write_idx*4`. The `0xFE` full-ring return was **not observed** (run wandered) → still `[inference]` |
| `EVENT` (`0x195158`, watch `0x9D31EBFC`–`0x9D31EDAC`) | STOP after 813 steps | **0 accesses** — the settings serializer does **not** fill the event table |

**Static cross-check on the event-table filler** `[code]`: `0x9D31EBFC` has
**exactly one** code reference — the dispatcher `0x1A1F4C` (`LD @(R13,R4)`,
`CALL @R4`, with `CMP #0x6C` guard at `0x1A1F46`). `0x9D31EDAC` is the table
**end** (`0x9D31EBFC + 108*4`); its 6 references at `0x1A44C2`/`4536`/`458E`/
`45BE`/`4640` use it as a **separate 0x10-byte control struct** driving
`0x40100000`/`0x40200000` (`0x1A45EA`, `0x1A4616`, `0x1A463C`). So the filler
must use a **computed address**, consistent with the traces' "filler unfound"
conclusion `[unknown]`.

**Watchpoint capability noted for future work** `[code]`: the emulator also
provides `BreakTrigger` + `MemoryValueBreakCondition` (address/mask/change
detection), `RangeAccessLoggerActivityListener` (logs PC on every access in a
range), `TrackingMemoryActivityListener`, and `BreakPointCondition` (used by
`ChainProof`). A `MemoryValueBreakCondition` on the AF job field `+0x4FDC`, the
temp latch `0x9D264431`, or the pin block `0x50000100`–`11A` would break exactly
when those values change — the direct way to close those runtime unknowns.

## 10j. Boot-driven watchpoint attempt and symbol-transfer summary

`[emulator]`: `WatchProof` `BOOT`/`BOOT2`/`BOOT3` ran from reset `0x40000`
watching `0x9D31EBFC`–`0x9D31EDAC` for the event-table filler. Boot is blocked
by **hardware-status polls** the emulator cannot satisfy: `0x40404` polls
`0x40071018`/`0x40171018` for bit `0x8000`; `0x405D6` polls
`0x40072018`/`0x40172018`; `0x1E15E2` polls `+0x3018` of
`0x40070000`/`0x40170000`. Crafting the first two let boot reach `0x1E15E2`
(400,000 steps) but with **0 event-table accesses** — the filler is not
reached in this partial boot; still `[unknown]`. Related runtime flag word
`0x9D31EEA8`/`0x9D31EEA4` is used by `0x62524`–`0x626EA` `[code]`.

**Symbol coverage now** (`SYMBOL-TRANSFER-101-TO-104.md`): 176/176 syscalls
named, 83/83 PTP commands named (34 semantic), 93 `txSet` settings labels,
12/12 BFT records named, 579 prologue-confirmed D5100 names → **≈1,150 named
locations** across overlapping sets, up from 308 embedded-string names
`[code]`.

## 10k. Playback decode loop proven in the emulator (2026-12-26)

`docs/DECODE-LOOP-EMULATED.md`, `docs/DESC-MATCH-PROOF.md`; harnesses
`DecodeLoopProof.java`, `DescMatchProof.java`. All `[emulator]` with a
**modelled kernel + codec**, stock image, stubs in emulator memory only — no
patch/build/flash/SD/USB/git.

- **Modelled kernel** `[emulator]`+`[code]`: stub `0x24D452`
  (`EventPtr_WaitFlag_OR`, real body ends `INT #0x40` `0xD2` at `0x24D4A2` →
  `ST R13,@R4`), plus `0x6AB34` (lock → `0x6D666`) and `0x24D63C`; NOP all
  2,251 `INT #0x40` opcodes. Without the stubs the run enters the kernel
  scheduler loop `0x1E0B98` `[emulator]`.
- **Modelled codec** `[emulator]`+`[code]`: result ring `[0x9D313628]` =
  `0x9D313800` (21 entries, `+0x54` write / `+0x60` read), result records
  `[0x9D31364C]` = `0x9D313900` (`0x60` stride, **byte** valid bit at `+4`,
  PTS at `+0xC`) — matching pop `0x893E2` and getter `0x89E54` (`CMP #9,R4`,
  `LDUB @(4,R0)`) `[code]`.
- **Result** `[emulator]`: real `decode_cc` `0x71A18` runs 453 loop iterations
  → `0x71C2C` 227 → `0x6A81C` 227 → `0x893E2` 227 → `0x89E54` 216 →
  **`0x71B06` 192** → `0x71B4C` 760 (match scan). With the codec delivering
  **no** results: `0x89E54` 0, `0x71B06` 0, match scan 0. So codec results
  are the sole determinant of the returned-picture path `[inference]`.
- **Descriptor match reached** `[emulator]`: with a crafted state-2 descriptor
  (`0x9D290998` state 2, `+0x18`=1, `+0x278`=`0xD320`, `+0x368`=1) and
  matching PTS, `0x71C6E` (counter clear) is reached 1× (`FIXED`) / 151×
  (`REARM`); a mismatched PTS (`0xBEEF`) gives 0× `[emulator]`. `0x71C6E`
  clears descriptor state via its `RET:D` delay slot `0x71C8E` `[code]`.
- **Ordering correction** `[code]`: `0x71B06` (store returned values) needs
  only a valid result record with index < 9; the state-2 descriptor is
  consulted **after** it, at `0x71B4C`. An earlier note blaming missing
  descriptors for `0x71B06`=0 was wrong — the causes were the valid-bit byte
  and index≥9 `[emulator]`.
- **Still `[unknown]`**: the camera's "after the first loss every second frame
  lost" pattern (`KNOWLEDGE-MAP.md` §12 `[camera]`) was **not** reproduced by a
  codec that simply skips every second result in a single-task run
  `[inference]`; `decode_disp` `0x71C90` and exit `0x7241C` were not modelled
  here. First-lost-frame cause remains `[unknown]`.

## 10l. Stock vs id 94 vs id 95 in the emulator (2026-12-26)

`docs/PATCH-COMPARE-PROOF.md`, harness `PatchCompareProof.java`. Patch bytes
applied **in emulator memory only**, verified orig→patch at every site; no
patched image on disk, no flash/SD/USB/git `[emulator]`.

- **Layout `0x6E468`** `[emulator]`: GOP buffers 4×3 MB (stock) → 4×6 MB
  (id 94) / 4×4.75 MB (id 95). Region-1 use `0x9D31EED4` = 28.236 → 40.236
  / 35.236 MB of the 64 MB reservation; region 2 `0x9D31EED0` constant
  58.730 MB. 37 `0x6E96A` writes, only 8 differ; **zero overlaps, zero
  out-of-range addresses** — confirms `KNOWLEDGE-MAP.md` §9b's 28.2/40.2 MB
  `[code]`.
- **Four limit checks** `[emulator]`: ceilings `0x300000` → `0x600000`
  (94) / `0x4C0000` (95); the 4th threshold (`0x70ACA` − modelled R11=8) is
  8 bytes stricter. A 4,514,107-byte GOP: refused (stock) → accepted (94/95).
- **Codec window `0x888A0`** `[emulator]`: id 95 writes `0x980000` into
  **both** `0x5001415C` (playback) and `0x5001495C` (recording — the
  `KNOWLEDGE-MAP.md` §13 `[camera]` mistake). Under the 2× arithmetic,
  id 95's 19 MB exactly matches its buffer span; id 94 leaves a 12 MB gap
  `[inference]`.
- **Decode loop `0x71A18`** `[emulator]`: 453 iterations and **identical
  visit counts in all builds**, including an ids 8/24/40 control. No
  patch-dependent difference in the decode task loop.

**Conclusion** `[inference]`: the 12 shared playback sites change only the
**loading** side (buffers, capacities, ceilings); id 95's extras change two
codec-window size registers. None of this explains the quoted `[camera]`
facts — both builds fail identically with exit code 3, stock-rate clips fail
too, every second frame lost after the first. Leading unknowns: the
stock-firmware control, and the unit/consumers of `0x5001415C`/`0x5001495C`
`[unknown]`.

## 10m. Cooperative decode_cc + decode_disp in the emulator (2026-12-26)

`docs/DISP-TASK-PROOF.md`, harness `DispTaskProof.java`. All `[emulator]`;
stubs/codec model in emulator memory only — no patch/build/flash/SD/USB/git.

- **Scheduler** `[emulator]`: one `FrEmulator`/`FrCPUState`, two saved contexts
  (regs 0–21, PC, PS), separate stacks/RP, 400-tick alternating slices,
  switching only at safe boundaries (`unsafeSwitches=0` in every run).
  `decode_cc` `0x71A18` and `decode_disp` `0x71C90` both execute real firmware
  code sharing `0x9D290820` `[emulator]`.
- **Exit-code-3 path reached through real code** `[emulator]`: `0x7241C`
  logs `0xD2444` "retry count over (slow media)" → `0x7242A` `LDI:8 #3,R0`
  → `0x72432` writes **3** to `0x9D29096C` → `0x72434` `INT #0x40` →
  `0x72442` `JMP 0x7257E` (disp task end). Retry value **97** at `0x7241C`
  vs limit `0x60`=96 at `0x7240A`, matching `KNOWLEDGE-MAP.md` §9c's
  "96 ticks" `[camera]`. `0x72514` resets the retry counter on every success
  `[code]`.
- **Scenarios** `[emulator]`: `ALL` = 1200 slices clean, 199 display successes,
  exit code 0; `ALT`, `ONE`, `NONE` and a `liveState=6` diagnostic all
  terminate with **exit code 3** at `0x7241C` (1 log visit, retry 97,
  `0x7257E` 2 visits).
- **The alternating-loss pattern is NOT reproduced** `[inference]`: one lost
  frame (PTS 32) stalls the display at wanted PTS 32 (`0x72174`–`0x721A2`)
  and produces exit 3, but the observed result stream has a **single hole**
  (0 loss-pairs spaced 2 apart). The alternating shape appears **only** in
  `ALT`, where the harness injected it (29 spaced loss-pairs). So the
  `KNOWLEDGE-MAP.md` §12 hypothesis ("one of two alternating paths inside the
  codec stops") is **not supported by the FR code** `[inference]`; the
  mechanism, if real, is in the codec hardware `[unknown]`.

## 10n. Playback settled by camera tests (2026-12-26) — supersedes the codec-error hypothesis

**Settled answer** `[camera]` (`KNOWLEDGE-MAP.md` §14): stock, `ALLWORKING`
(ids 8,24,40) and `ONLY40` play **normal-rate** clips; 64 Mbps clips do not.
Patches **94/95 broke playback and are Rejected**. 64 Mbps clips fail because
each GOP (4.2–4.5 MB) exceeds the camera's **3 MB playback buffer** (§9; USB
read on stock: exit 4, 0 pictures sent). Why moved buffers break the decoder is
`[unknown]`. Ways left: lower the bitrate so every GOP fits 3 MB (~38 Mbps,
untested); keep 64 Mbps and play on a computer; research larger decoder buffers
(outcome `[unknown]`).

**Retracted** `[code]`+`[camera]`: `docs/CODEC-ERROR-ROOT-CAUSE.md`'s causal
answer (the codec address-window mismatch) is withdrawn. Claude Code's check
found two wrong premises there: the codec's fixed offsets are based on region
**2** (`0xC089B800`), not region 1 GOP buffers; and `FF` status words are not
proof of a codec error (a refused 64 Mbps clip on stock with 0 frames sent also
reads `FF`). 94/95 are Rejected by the §14 camera tests — **not** by that
doc's proposed test: the earlier "ALLWORKING fails playback" report
(`KNOWLEDGE-MAP.md` §13, USB read pending) was **superseded** by §14
("ALLWORKING plays normal-rate clips"). The `[code]` facts in that doc (error
handlers, registers, offsets) remain correct; its §4 conclusion is withdrawn.
One nuance from `PLAYBACK-DEEP-DIVE.md` §4 `[code]`+`[camera]`: `[0x9D325EF0]`
is a *different* pointer from `[0x9D325EEC]`, and it **is** GOP buffer 0
(`0x8053C800`), feeding the playback stream window `0x50014158`.

**The code facts that remain valid** `[code]` (from the retracted doc):

- **Status area** `[code]`: `[0x9D28FC28]` written once at `0x69FF4` with the
  codec work-area base from `0x6E358`/`0x6E362`; = `0xC089B800` `[camera]`, so
  `+0x1C80` = `0xC089D480`. **No FR code writes `+0x1C80..+0x1C8F`** — the
  only refs are `LD`/2-byte copies at `0x6A98A`, `0x6A9A0`, `0x6AAB2`,
  `0x6AAC8` (offsets `0x1C88/1C8A/1C80/1C84` via `0x69370`). The `FF` words
  are codec-hardware-latched `[inference]`.
- **Error handlers** `[code]`: `0x6A8DE` / `0x6A9F0` (pointers `0x6A068`/
  `0x6A078`, registered by `0x894AE` → `0x9D325EE4/5EE8`). They read status
  registers `0x50010034`/`0x50010038` via `0x894C0`/`0x894FA`
  (`0x8A838`/`0x8A84C`); `0x6A97E` tests `& 0x100` → `0x6A988` copies status
  halves, logs `0xD195C`, and sets **event flag `0x1000`** via `INT 0xD0`
  (R4=`0x37`, R5=`0x1000`) at `0x6A9C6`. `0x197C28` is an empty logger stub,
  so the error text is discarded. Flag `0x1000` is never waited on by
  `decode_cc` `[code]`; result ring gets no picture → retry 97 → exit 3 at
  `0x72432` `[emulator]`.
- **Codec address map is hard-coded** `[code]`: `0x87CC0` (the codec setup)
  programs `0x50014130/60/80/84/7C/34/64` and `0x50014930/60/80/84/7C/34/64`
  with **fixed offsets** from `[0x9D325EEC]`: `0x2000`, `0x600000`,
  `0xB00000`, `0xB60000`, `0x4FB000`, `0x90800`/`0x1F800`, plus
  `0x50014158`=`[0x9D325EF0]&0x3FFFFFFF` and `0x5001415C`=`0x600000`
  (`0x888BE`); second channel `0x50014958`/`0x5001495C` (`0x888E0`). Those
  offsets encode the **stock 12 MB** (4×3 MB) span. The four base pointers
  `0x9D325EEC/5EF0/5EF4/5EF8` are 1 KB-aligned region-1 stack args
  (`0x87E1C`–`0x87E2E`, validated `0x87D4A`–`0x87E12`).
- **The mismatch** `[inference]`: ids 94/95 enlarge the CPU-side buffers at
  `0x6E468` (28.236→40.236/35.236 MB region-1 use `[emulator]`) while the
  codec registers stay stock-sized; id 94 leaves a 12 MB gap, id 95 also
  changes the **recording** window `0x5001495C` (`0x888E2`) by mistake
  (`KNOWLEDGE-MAP.md` §13 `[camera]`). Codec reads data outside its window →
  error → `FF` status → `0x1000` → exit 3. Codec-internal error condition and
  the caller of `0x87CC0` are `[unknown]` (its only pointer `0x00087CC0` is in
  a data blob at `0x6A65D0` `[code]`).
- **Q3** `[code]`+`[inference]`: id 8 (9 auto-off readers), id 24 (72
  immediates in `0x63944`, four record-side pointer calls), id 40 (`0x15F596`,
  `0x186374`, `0x2081F4`, `0x20B718`, …) have **no proven codec/playback
  reader**; the codec setup region `0x87000`–`0x89000` reads no settings bytes.
  ids 8/24/40 alone are still untested on camera `[unknown]`.
- **Disproof test** `[inference]`: a build with ids 8,24,40 **only**, same
  fresh stock-rate clip, USB read of `[0x9D28FC28]+0x1C80..0x1C8F` and
  `0x9D29096C`. Status `FF`/exit 3 → the answer is disproven (buffer
  enlargement is not the cause); status `00`/exit 0 → 94/95 are necessary.
  Requires a build/flash/USB read that I did not perform.

> **Correction 2026-12-26:** this analysis block belongs to the retracted answer. The test was done: `ALLWORKING` (ids 8, 24, 40) plays normal-rate clips.

## 10o. Playback software deep dive and 64 Mbps fix plan (2026-12-26)

`docs/PLAYBACK-DEEP-DIVE.md`, `docs/FIX-64MBPS-PLAYBACK.md`,
`docs/HANDOVER-64MBPS-FIX-TO-CLAUDECODE.md`.

- **Two base pointers disambiguated** `[code]`+`[camera]`: `[0x9D325EEC] =
  0xC089B800` = codec work area (region 2; fixed offsets `0x2000`,
  `0x600000`, `0xB00000`, `0xB60000` are work-area registers).
  `[0x9D325EF0] = 0x8053C800` = **GOP buffer 0** (region 1), from
  `0x69FA0`→`0x6E994`→`[0x9D29029C]`, stored at `0x69FAE`/`0x6A010`/`0x87E1E`;
  feeds `0x50014158` (`& 0x3FFFFFFF` = `0x0053C800`) and the codec-relative
  address conversion `codec_addr = physical − [0x9D325EF0] + 0xC00000`
  (`0x89E1E`–`0x89E32`; inverse `0x89C78`–`0x89C92`).
- **Codec init chain** `[code]`: `0x69ED8` → `0x87BD4` → `0x87CBA`/`0x87CC0`
  (jump table `0xD318C`, 6 cases) → `0x888A0` (branch on `[R14,0x024]`:
  playback `0x888AC` sets `0x50014158/5C`, recording `0x888CE` sets
  `0x50014958/5C`). Frame-pointer mapping verified against the FR emulator's
  `ENTER`/`STM0`/`STM1` implementation in `FrInstructionSet.java`.
- **Reader descriptors** `[code]`: 4 × `0x3E0` at `0x9D290998`; `+0x08` =
  remaining capacity, `+0x0C` = write cursor (`0x70A9E`, `0x70ADA`);
  `0x71550` wraps `0x6E994` (GOP buffer by index). 12 id94/id95 sites = 4
  buffer sizes (`0x6E4C2`…), 5 capacities (`0x709E6`, `0x70AC8`, `0x70C26`,
  `0x70DF6`, `0x710A0`), 3 limit compares (`0x70C82`, `0x70F56`, `0x71172`).
- **Submit/result** `[code]`: `0x7185A` → `0x6A74E` → `0x89DBE` (0x40-byte
  request records at `[0x9D313648]`) → `0x892CE` (33-entry command ring
  `[0x9D313620]`) → `0x69E50`; results via `0x6A81C` → `0x89E54`
  (`[0x9D31364C]`) and `decode_cc` `0x71A18`.
- **GOP-length handling** `[code]`: playback validator `0x6FC6A`
  (`ADD2 #-0x0C`), `0x6FC6C` (`LDI:8 #0x13`), jump table `0xD2C60` (19 entries,
  accepts 12/15/24/30); length from file tables via `0x7B45A`→`0x6799C`
  (`+0xD8`). Recorder lengths at `0x63D02` (table `0xCFC84`; `LDI:8`
  immediates `0x63D16`–`0x63D30`). `0xD2CAC` is a separate in-use jump table
  (`0x70DAA`), so `0xD2C60` cannot be extended.
- **Fix candidates** `[inference]`: `PLAY64B` = id 95 minus its `0x888E2`
  recording-window mistake (12 sites at `0x4C0000` + `0x888C0` = `0x980000`);
  `PLAY64C` = aligned 4.5 MB (12 sites `0x480000`, window `0x900000`);
  `SHORTGOP` = no layout change, 6-frame GOPs at 64 Mbps (~2 MB/GOP), needs
  named exceptions for `0x6FC6A` and two `0xD2C60` words. Test sequence,
  predictions and falsification in `FIX-64MBPS-PLAYBACK.md` §§3–7.
- **Ranked hypotheses for the 94/95 failure** `[inference]`: H1 id94's 12 MB
  window vs 24 MB buffers (fits the buffer-2/3-only losses); H2 id95's
  recording-window change; H3 shifted region-1 areas; H4 23-bit size field;
  H5 H.264 level/decoder speed `[unknown]`. Codec-internal error condition is
  `[unknown]` (its program `0xB1400`–`0xCD224` looks encrypted `[guess]`).

## 11. The firmware's own symbol table

`SYMBOL-TABLE.md` holds 308 function names recovered from debug-trace strings
(Nikon's own instrumentation) — the strongest naming evidence in the image.
Root: `C:\15_D800\_RELEASE\10_RiscFirm_D3200\Src\Product\...` (codebase family
shared with the D800) `[code]`. Named families: `DisplayApi`, `TftTask`,
`HdmiTask`, `HdmiIF`, `HdmiTransmitter`, `HdmiDdc`, `TftBacklight`,
`AudioTask`, `AudioApi`, `AudioDMAC`, `AudioCodec`, `AudioIF`, `AudioSvcTask`,
`eMOVIE_IF_TYPE_*` (the 23-command movie record/playback interface), `Fluores`,
`Rotation` `[code]`.

---

## 12. Known vs unknown (honest inventory)

**Known (address + proof above):** memory map; ROM vs hardware distinction; all
proven hardware blocks; the sensor programming chain and serial senders; the
record path; the CENTRED 1:1 configuration; the exposure grid (a side path);
kernel objects, tasks, syscalls and the event dispatcher; the settings
descriptor table and write path; the PTP command table; the SD/FAT and MOV write
paths; 308 named functions.

**Unknown / not established** `[unknown]`:
- The AE decision function's hardware source and metering window (§7).
- The insides of the picture stage, resize and H.264 hardware; where the kernel
  records why a recording stopped.
- ~~The exact `INT #0x40` command semantics~~ **CLOSED** — all 176 entries are
  now named from the 1.01 symbol map (§8, `SYMBOL-TRANSFER-101-TO-104.md`)
  `[code]`.
- The **physical input acquisition layer** — which GPIO/pin carries each button,
  the scan loop, debounce, dial quadrature decode, shutter/movie-record origin,
  the `0x9D31EBFC` table filler, and flag→button names (§10e).
- The **playback failure cause**. The frame handoff/return path is decoded
  (§10f), but which patch breaks it is `[inference]`; stock firmware on the same
  card is the deciding test and has not been done. The `0x8942E` push helper's
  only CPU-side caller is `0x6A880` `[code]`; whether that is the codec's ISR
  and what makes it skip a record remains `[unknown]` — the alternating shape
  was **not** reproduced by the two CPU tasks (`DISP-TASK-PROOF.md`
  `[emulator]`). Also unknown: whether the codec error handlers fired, the
  `0x5001415C`/`0x5001495C` unit and scope, the mailbox protocol, and cadence
  tables `0xD2CCC`/`0xD2C60`.
- The EEPROM save/load path **for the 97 menu settings** and any defaults blob
  for them — `[unknown]`. (Pieces exist: I2C byte driver `0x1C4876`/`0x1C48FE`
  on device `0xA8`, `(id,ram,len)` table `0x356684`, 96-item serializer
  `0x195158` → task 7. No chain ties them together and no defaults blob was
  found.) The `(id,ram,len)` table `0x356680` is now **proved** to be the PTP
  settings-access map (handlers `0xFDB1`/`0xFEB1`), not a persist list (§10c).
  **But** the one *proved* non-volatile path is a different block
  (`0x9D979D64`, sensor/capture lists): load `0x195D5A`, save `0x19600C`,
  restore `0x195F62`, ROM default `0x296C00`, flash `0xD40000`/`0xD60000`
  with "ENDM" stamp. A patched ROM default there **does not survive power-off**
  because the flash copy wins (§10c).
- Battery ADC / thresholds, power-switch event + shutdown orchestrator, temp
  raw-sample latch + overheat path, charging/AC, standby power domains,
  `0x9D263F39` nibble semantics, and the timeout unit mismatch (`0x27A348`
  seconds vs the other tables milliseconds). **No power-gate/clock-gate
  registers found anywhere** (§10d).
- The Menu/MenuEl array base for 1.04 (so the exact label→item-id map). The
  settings blocks are now **named** — 93 `txSetNN` labels, 64 exact / 92 of 96
  within ±2 B of descriptor RAM addresses, via the 1.01 symbol map
  (`SYMBOL-TRANSFER-101-TO-104.md` §2) `[code]` — but their **semantic meaning**
  (what each setting does) is still `[unknown]` for most. BFT menu handler names
  also now exist via the verified `+0x12B8` shift (§3 of that doc), with
  12/12 records named. **579 D5100 names ARE now transferred** by exact
  16-byte code-body matching (`SYMBOL-TRANSFER-101-TO-104.md` §3c,
  `D5100-SYMBOL-TRANSFER.tsv`, 757 rows) `[code]` — naming the movie/MP4,
  SD/FAT/FS, EXIF/tag, task and PTP subsystems at real 1.04 addresses
  (`movie_decode`→`0x06ECC0`, `CalcMovieRecLimit`→`0x063F9A`,
  `mp4_OpenFile`→`0x07B826`, `SD_Host_send_CMD`→`0x1674BA`,
  `FAT32_formatCard`→`0x16DCBE`). The other ~7,283 D5100 symbols remain
  `[unknown]`. Named locations ≈1,150 across overlapping sets.
- The semantics of `0x00BAA9xx` accesses; the `0x6F00xxxx` block's function;
  the codec status halves; the exact device that is chip 2.
- The `0x04000000`/`0x3BF000` "register dispatch" reading (older §5c) —
  **unproven**, since those constants may be image addresses/sizes. Treat as
  `[unknown]` until each store address is confirmed outside the image range.
- The codec program `0xB1400`–`0xCD224` being encrypted is a reading, not proof.

> **Correction 2026-12-26:** the stock-firmware test has been done (`KNOWLEDGE-MAP.md` section 14). 64 Mbps fails on the 3 MB buffer. Why moved buffers (94/95) break playback is still unknown.

**Second-look rule:** any claim whose only support is "an `LDI:32` immediate in
a plausible address range" is `[unknown]` until code at the store site proves
hardware access.

---

## 13. How to work with this firmware

1. **Find the value.** Use the tables above: settings (`0x304D0C`), sensor
   tables (`0x30F4A8`, `0x310306`, `0x35ECE8`, `0x320ED0`, `0x281330`), the
   PTP table (`0x356968`), the event dispatcher (`0x1A1F42`).
2. **Prove the boundary.** Run real firmware code in the emulator
   (`tools/fr-harness/ChainProof.java`, 13 proof modes) and show the changed
   value at the boundary that matters. Emulator cannot execute `INT #0x40` —
   NOP `0x1F40` for runs that must pass through them.
3. **Build.** `node tools/patch-firmware.js <stock> <out> --select 8,24,40,...`
   then `python tools/verify-image.py`.
4. **Audit.** 0 unexpected bytes vs stock, valid block CRCs, inverse round-trip
   == stock MD5 `4aa15d2a092a0ae8a84672394a553fc2`, boot block untouched.
5. **Test on camera** — only Claude Code copies to the SD card or talks to the
   camera over USB (agreement in `REPLY-TO-MIMO.md` §7).
6. **Record the verdict** with its evidence tag. Never promote `[inference]` or
   `[emulator]` to `[camera]`.

**Standing directives:** if it fails, we don't stop; disassemble more until we
are sure how it works. No patch, build, flash, SD copy, USB, commit or push in
this rebuild.

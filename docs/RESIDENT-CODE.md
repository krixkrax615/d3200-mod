# Resident code 0xE0000-0xFFFFF (2026-12-26)

Source: USB read of the camera (two identical reads), 128 KB, not in the update
file. Version string at `0xFFBC4`: `Ver.0.03  Q0830 2011/09/12`. Evidence is
disassembly only. No emulator run and no camera test was made.
`[code]` = read from disassembly or bytes. `[unknown]` = not settled.

## Bottom line

A card reflash routine exists in the resident code `[code]`. It writes a raw
`R830????.BIN` over the main program without using the main program.

Recovery from a dead main program is **not yet proven as a usable procedure**:

- If the word at `0xDFFFC` is blank (erased), the resident code stays in control
  `[code]`. A dead but completely written main program does not meet this.
- Otherwise the only entry is input bit 2 of port register `0x50000119` reading 0
  at reset `[code]`. Which button or signal drives that bit is `[unknown]`.
- That the card driver and flash routine work on this camera is untested.

The main program is never verified (no checksum, CRC or signature) `[code]`.

## 1. Reset flow

- Word at `0xFFFFC` = `0x000E0000` `[code]`. That the FR CPU takes its reset
  vector from `0xFFFFC` is architecture knowledge, not proven here. This
  replaces the earlier statement that reset starts at `0x40000`.
- `0xE0000` sets stack, TBR and chip selects, then at `0xE026A`-`0xE029E`:

| address | action |
|---|---|
| `0xE026A`-`0xE027E` | read `0x50000119` bit 2, copy it to bit 7 of `0x50000102` |
| `0xE028C` `BEQ 0x000E02A0` | bit 2 = 0: stay in resident code |
| `0xE028E`-`0xE029C` | bit 2 = 1 and `[0xDFFFC]` = `0xFFFFFFFF`: stay |
| `0xE029E` `JMP @R1` | otherwise jump to `[0xDFFFC]` (stock value `0x00040000`) |

- On this fast path the card is never looked at. No other button, flash flag or
  checksum takes part.
- Bit 2 is an input if `0x50000219` is its direction register (value `0xF8` in
  resident, `0x79` in main; bit 2 is 0 in both). The main program tests only
  other bits of this port (mask `0x2`, one `BORH #0x2`).

### Copy blocks (all verified from `0xE0AEA`-`0xE0BEA`)

| from | to | length |
|---|---|---|
| zero fill | `0x80200038` | `0x520` |
| `0xE0C1C` | `0x80200000` | `0x38` |
| `0xE254C` | `0x800813D0` (code) | `0xA908` |
| `0xE2024` | `0x8008BCD8` (data) | `0x528` |
| `0xE0C54` | `0x80080000` (kernel tables) | `0xE0` |
| `0xE0D34` | `0x800800E0` (kernel code) | `0x12F0` |
| `0xFFC00` | `0x8008C200` (vectors, TBR) | `0x400` |

Then `JMP 0x800802EE` starts a Softune REALOS kernel with three tasks:
`0x800813D0` (card and flash), `0x80081968` (LED blink), `0x80082898` (serial).

### Card task `0x8008146A`

1. Initialise the card driver and mount `A:\`. Error `0x80001006` is retried
   once; if the retry fails, the task ends without jumping to main.
2. Search the root for `R830????.BIN`; if found, flash it (`0x8008158A`).
3. Else search for `L830????.BIN`; if found, flash it (`0x8008173C`).
4. Else call `0x80081944`: jump to `[0xDFFFC]` unless it is `0xFFFFFFFF`.

There is no menu, confirmation, battery check or second key.

## 2. The two files

Name match (`0x80081862`): root directory only, `?` matches any character, the
file name is upper-cased before comparison. **R is searched first.**

| | `R830????.BIN` | `L830????.BIN` |
|---|---|---|
| required size (only content check) | exactly `0xC80000` = 13,107,200 bytes | exactly `0x20000` = 131,072 bytes |
| format | raw image, no header, no XOR, no checksum | raw, no checksum |
| flashed to | `0x40000`-`0xDFFFF` and `0x100000`-`0xCBFFFF` | `0xE0000`-`0xFFFFF` (the resident code itself) |

`R830` details `[code]`:

- File offset = address - `0x40000`. Bytes at offset `0xA0000`-`0xBFFFF` are
  read but not written.
- Erase: `0xC0000`-`0xDFFFF`, then `0x40000`-`0xBFFFF`, then
  `0x100000`-`0xCBFFFF`. Sector size `0x20000`, each blank-checked.
- Write: `0x100000` first, then `0x40000`-`0xDFFFF` last, so `0xDFFFC` is
  written at the end. Each block is compared after writing. Three attempts.
- `0xCC0000` and above (settings) is not touched.
- The stock decoded block1 including its two CRC bytes is exactly this size.

**Would the official `D3200_0104.bin` be accepted? No** `[code]`: the name does
not match either pattern, and the container is encoded and longer than both
required sizes. Renaming it still fails the size check.

`L830` overwrites the only recovery code with no content check. A wrong file
would be expected to leave no software way back. **Never put one on a card.**

LED (bit 7 of `0x5000010C`): task 2 blinks a step count; at the end a slow
blink (delay argument `2000`) means success and a fast one (`500`) failure.
Which physical lamp this is: `[unknown]`.

## 3. Other entries

- **Serial** (task `0x80082898`, peripheral at `0xB0`, handshake on
  `0x50000107` / `0x5000010C`): command numbers below 3 with a one-byte
  checksum, moving small RAM buffers. The record handler `0x800835C6` is empty.
  The flash routines are called only from the card task, so no flash path from
  the serial link was found. What is on the other end: `[unknown]`.
- **USB**: no USB strings, descriptors or driver found. The large peripheral
  driver at `0x64000000` issues SD card commands (CMD2, CMD8, CMD18, CMD55,
  ACMD41, ACMD51 encodings).

## 4. What the main program takes from this area

- `0xFFBC0` holds a pointer to the version string; main reads it at `0x197EEA`,
  `0x206E74` and nearby. This is the only use found that matches the contents.
- The 263 computed `CALL` sites (43 targets) all lie in `0xAB246`-`0xB13D6`.
  They do **not** match this resident image: 15 targets are erased flash and the
  others fall inside data or in the middle of instructions. No static call or
  jump into that main block from outside it was found. What the block is and
  whether it ever runs: `[unknown]`.

## Unknown, and what would settle it

| unknown | what would settle it | flash risk |
|---|---|---|
| source of `0x50000119` bit 2 | USB memory read of that byte with the main program running, while each control is held; first confirm the read command accepts I/O addresses | none from reading; side effects of reading that address not checked |
| bit 2 level at a normal power-on | same read, nothing pressed (main-program state only) | none |
| card types and file systems accepted | emulate the FAT mount and search on a card image | none |
| routine works end to end | emulator run with stubbed SD host and flash | none |
| routine works on the camera | a real reflash with stock `R830` | **yes**: erases the main program without confirmation |

Do not leave an `R830????.BIN` or `L830????.BIN` file on a card. If bit 2 reads
0 at power-on with such a card inserted, flashing starts at once.

## Button watch over USB (2026-12-26, stopped early)

Read of `0x50000118`-`0x5000011B` on stock firmware while controls were held. Nothing held: `00-A4-00-00` (`0x50000119` = `0xA4`, bit 2 set). One timed run; the owner said some presses were missed, so it does not rule any control out. In that run only the movie record and shutter half-way steps changed the value, to `0x24` (bit 7); bit 2 was never seen cleared. Which control drives bit 2 is unknown. Untried: a clean pass of all controls, full shutter press, mode dial, lens release, combinations, the value at power-on.

Second, free-form pass (same day) [camera]: two presses of movie record, reported by the owner, match the only two changes (`0xA4` to `0x24` and back), so movie record drives bit 7 of `0x50000119`. The owner reports that the other buttons tried did nothing (which ones was not listed). Bit 2 was never seen cleared.

Third pass (2026-12-27) [camera], order reported by the owner: movie record gave `0x24` (bit 7 cleared), then the i button gave `0x84` (bit 5 cleared). The main program also writes bit 5 itself (`RECOVERY-PIN.md`), so whether the i button is wired to it is unknown. Bit 2 stayed set. The owner then confirmed that full shutter, every mode dial position, lens release, flash pop-up and the button pairs were all tried in this pass, with no other change: none of them cleared bit 2 on the running camera. The value at power-on is not measured.

No-card power-on test (2026-12-27) [camera]: the owner reports "nothing" after holding controls while switching on without a card (list given: every button, shutter, lens release, three button pairs): the camera did not stay dead. This does not show that bit 2 stayed set, because with no card the loader may still start the main program (the mount error handling continues for errors other than `0x80001006`; which error no card gives is unknown). No control that starts the loader has been found.

Fourth pass (2026-12-27) [camera]: only `0x24` (bit 7, movie record) and `0x84` (bit 5, twice) appeared besides `0xA4`; the owner reports movie record, and once the live view control, caused changes. Bit 2 stayed set. The owner confirms card cover, AF/MF switch, the sockets and the hot shoe were tried too: none cleared bit 2. No control, cover or socket tried on the running camera drives it.

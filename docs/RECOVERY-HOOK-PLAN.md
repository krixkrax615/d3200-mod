# Plan: our own way into the hidden loader

Agreed with the owner 2026-12-27. Nothing designed, built or flashed yet. The idea is not proven.

## Idea

A few added instructions at the very start of the main program: if the movie record button is held, jump into the resident loader, which can flash a stock image from a card (`R8300000.BIN`, [RESIDENT-CODE.md](RESIDENT-CODE.md)). Movie record drives bit 7 of `0x50000119` [camera, running camera only].

## Steps (safest first)

1. Design and prove in the emulator. No camera.
2. Flash only the addition. **Dangerous step:** if it is wrong, the camera may be permanently dead.
3. Hold movie record at power-on with a wrong-sized `R8300000.BIN` on the card: expected to stay dead (loader entered, file rejected before any erase, per code and emulator); normal start after removing the file and battery.
4. Restore stock once through the loader, to prove the rescue on the camera. This erases and writes the main program.
5. Only then change other code.

## Not covered

- A wrong addition is not rescued.
- A later bug that breaks the addition, or runs before it, is not rescued.
- A stock update removes the addition.

## Open for step 1

- Whether a jump from the main program into the loader works (which entry, what CPU and port state it expects).
- Whether movie record can be read that early (port direction at reset: `0x50000219` is `0xF8` in the loader, `0x79` in the main program).
- Where the instructions can go, and how the start of the program is redirected.
- What the added code does on every other power-on (must be identical to stock).

## Standing rule for later code

New code runs only on a user action, never at power-on, in the menu, card handling or the updater. The addition itself is the one exception, and needs the owner's explicit acceptance before step 2.

## Results [camera]

- 2026-12-27: step 2 done. `D3200_0104_mod-HOOK.bin` (patch 100 only, MD5 `e4b523ecd1e3019588911e312a0886bc`) flashed; the owner reports the camera starts. Owner accepted the loss risk beforehand. Button test not yet run.
- 2026-12-27: step 3 passed. With a 1-byte `R8300000.BIN` on the card and movie record held, the screen stayed dark and the card light blinked (also after the card was removed, until the battery was taken out). Afterwards the camera started normally, so the main program was not erased. First proof on the camera that the hook enters the resident loader.
- Every later build must include patch 100, or flashing it removes the hook.
- 2026-12-27: **step 4 passed: full restore through the loader works.** Image: the main program of `MAIN24_HOOK` as `R8300000.BIN` (13,107,200 bytes, MD5 `a16c0fcc6224b3322467eaaaa1429702`). Observed: groups of 3 blinks for a long time; on the first try the owner removed the battery mid-write, the camera then stayed dark, and with the card back in the loader started over and finished (slow blink, about 2 s; camera starts afterwards). So an interrupted restore was also recovered from.
- Unexplained: the owner reports the first restore started on card insertion without holding movie record. Never leave an `R830????.BIN` on a card in use.
- 2026-12-27: button reliability, on `PLAY6B`, 1-byte file: 4 of 4 entries reported by the owner (off then on; battery out a minute; button held before battery insertion; after some hours off).
- **Correction, 2026-12-27:** the owner reports the button is not needed: with an `R830` file on the card, the loader acts as soon as the card is put in (also seen at the first restore). The 4-of-4 button test had no run without the button, so it shows nothing about the button. Why the loader runs without it is not known.

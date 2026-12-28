# Playback software: deep dive (2026-12-26)

**Purpose:** full, address-level understanding of how firmware 1.04 plays a MOV
clip, so the 64 Mbps playback failure can be fixed without guessing.

**Rules honoured for this document:** no patch, no build, no flash, no SD change,
no commit, no push, no new USB read. All camera numbers here come from the
*local* files in `evidence/usb/` (recorded earlier by Claude Code); no camera was
connected for this work. Sources: `d3200-b1-full.asm` (100% disassembly),
decoded image `b830104a.bin`, `docs/KNOWLEDGE-MAP.md` §§9–14,
`docs/PATCH-COMPARE-PROOF.md`, `docs/PLAYBACK-CHAIN-TRACED.md`,
`docs/DISP-TASK-PROOF.md`, `tools/fr-harness/PatchCompareProof.java`,
`tools/d3200-0104-patches.json`.

**Tags:** `[code]` = read in disassembly/decoded image; `[camera]` = observed on
the camera (here: quoted from a local USB snapshot); `[emulator]` = emulator
harness result; `[inference]` = reasoning; `[unknown]` = not established;
`[guess]` = D5100-derived name not body-confirmed. Never promote
`[emulator]`/`[inference]` to `[camera]`.

**Address convention:** `ghidra_addr = mem + 0x4FFC0000`; decoded-image offset =
`mem - 0x40000` = patch `file_offset`. ROM data big-endian; emulator FR
big-endian.

---

## 1. Memory architecture (camera-confirmed)

Two 64 MB regions are reserved by the memory manager `0x6DDD0` and stored in
`0x9D31EEDC` / `0x9D31EED8` `[code]`:

| | region 1 | region 2 |
|---|---|---|
| base | `0x80000000` | `0xC089B800` |
| size | `0x04000000` (64 MB) | `0x04000000` (64 MB) |
| usage recorded | `[0x9D31EED4]` `0x01C3C800` (28.236 MB) | `[0x9D31EED0]` `0x03ABB000` (58.730 MB) |

Camera snapshot `...-174937-9D31EE00.bin` (stock firmware, successful playback)
reads exactly these four words `[camera]`.

The **slot table** `S = 0x9D290288` holds absolute addresses, built by
`0x6E468` `[code]`; camera snapshot `...-174937-9D290000.bin` `[camera]`:

| slot | address | size-to-next (`0x6E96A` R7) |
|---|---|---|
| `S+0x00` file buffer | `0x80000000` | 0 |
| `S+0x04` work | `0x80000000` | `0x0000A410` |
| `S+0x08` | `0x8000A410` | `0x000323F0` |
| `S+0x0C` | `0x8003C800` | `0x00400000` (4 MB) |
| `S+0x10` | `0x8043C800` | `0x00100000` (1 MB) |
| **`S+0x14` GOP buffer 0** | `0x8053C800` | `0x00300000` (3 MB) |
| **`S+0x18` GOP buffer 1** | `0x8083C800` | `0x00300000` |
| **`S+0x1C` GOP buffer 2** | `0x80B3C800` | `0x00300000` |
| **`S+0x20` GOP buffer 3** | `0x80E3C800` | `0x00300000` |
| `S+0x24` end of four buffers | `0x8113C800` | `0x00100000` (1 MB) |
| `S+0x28` | `0x8123C800` | `0x00800000` (8 MB) |
| `S+0x2C` region-1 end | `0x81C3C800` | — |
| `S+0x30` region-2 base | `0xC089B800` | 0 |
| `S+0x34` codec work area | `0xC089B800` | `0x00C00000` (12 MB) |
| `S+0x38`–`0x5C` nine display pictures | `0xC0C9B800`… | `0x0002F000` each |
| `S+0x104` region-1 area | `0x81A3C800` | `0x00200000` (2 MB) |

`0x9D2902BC` (= `S+0x34` duplicate) = `0xC089B800` `[camera]`;
`0x9D2901A8` = `0xC089B800`, `0x9D290200` = `0xC2184000`,
`0x9D290204` = `0xC2984000` `[camera]` (pool-descriptor pointers managed by
`0x6DDD0`).

Ring pointers from camera snapshot `...-174937-9D313600.bin` `[camera]`:

| global | value | meaning |
|---|---|---|
| `0x9D313620` | `0xC089C000` | 33-entry command ring = codec work base `+0x800` |
| `0x9D313624` | `0xC089C0C0` | companion = `+0x8C0` |
| `0x9D313628` | `0xC089CB80` | 21-entry result ring = `+0x1380` |
| `0x9D31362C` | `0xC089CC00` | companion = `+0x1400` |
| `0x9D313648` | `0xC089B800` | 9×0x40 request-record ring = `+0` |
| `0x9D31364C` | `0xC089C400` | 9×0x60 result-record ring = `+0xC00` |

`0x89322` computes the first two as `[0x9D325EEC]+0x800` / `+0x8C0`, which
fixes `[0x9D325EEC] = 0xC089B800` `[code]`+`[camera]` — **this is the codec work
area in region 2**, exactly as Claude Code's correction of my
`CODEC-ERROR-ROOT-CAUSE.md` said `[code]`.

---

## 2. Layout builder and getters `[code]`

- `0x6E464`/`0x6E468` (`ENTER #0x008`) is the layout builder. It calls
  `0x6E96A` **37 times**. `0x6E96A`: if `R6==1`, rounds `R4` up to 0x400; then
  `ST R4,@R5` (slot) and `ADD R7,R4` (advance cursor).
- Four GOP-buffer sizes are `LDI:32 #0x00300000,R7` at `0x6E4C2`, `0x6E4D2`,
  `0x6E4E0`, `0x6E4EE` (patch immediate bytes at `+2`: `0x6E4C4` etc.).
- Following region-1 slots are laid out with **unchanged** sizes
  (`0x00100000` at `0x6E4FA`, `0x00800000` at `0x6E508`, `0x00200000` at
  `0x6E51A`), so enlarging the four buffers **shifts** `S+0x18`, `0x1C`,
  `0x20`, `0x24`, `0x28`, `0x2C`, `0x104` and leaves buffer 0 fixed.
  Confirmed by the local camera snapshot diff stock vs `USBPLAY2`
  (`...-144402-9D290000.bin`) `[camera]`:

  | slot | stock | id 95 |
  |---|---|---|
  | `S+0x18` | `0x8083C800` | `0x809FC800` |
  | `S+0x1C` | `0x80B3C800` | `0x80EBC800` |
  | `S+0x20` | `0x80E3C800` | `0x8137C800` |
  | `S+0x24` | `0x8113C800` | `0x8183C800` |
  | `S+0x28` | `0x8123C800` | `0x8193C800` |
  | `S+0x2C` | `0x81C3C800` | `0x8233C800` |
  | `S+0x104` (`0x9D29038C`) | `0x81A3C800` | `0x8213C800` |

- Getters (all tiny `LDI:32`/`LD`/`RET:D` stubs): `0x6E994` returns
  `[0x9D29029C + R4*4]` = **GOP buffer address by index 0..3**;
  `0x6E9EC` returns `[0x9D2902C0 + R4*4]` (region-2 slots); `0x6E9A2` returns
  `[S+0x64|0x88|0xAC + R4*4]` by group `R5`; `0x6E98A` returns
  `[0x9D2902BC]`; `0x6E9FA`–`0x6EA5C` return individual slots (`S+0x04`,
  `0x08`, `0x0C`, `0x10`, `0xFC`, `0x28`, `0x104`, `0x110`, `0x114`, `0x118`,
  `0x9D290284` etc.). `0x71550` wraps `0x6E994`; `0x71562` wraps `0x6E9EC`.
- Consumers of the shifted slots use **fixed sizes** matching the layout:
  `0x6F14E`/`0x7260C` `LDI:32 #0x00800000` (8 MB) for `S+0x28`;
  `0x7262C`/`0x726C2`/`0x726FE` `LDI:32 #0x00200000` (2 MB) for `S+0x104`.
  So on the CPU side nothing overruns `[emulator]` (`PATCH-COMPARE-PROOF.md`).

---

## 3. Reader task and the four GOP descriptors `[code]`

Four descriptors of `0x3E0` bytes each live at `0x9D290998` (accessed as
`MULU #0x3E0,idx` in `0x70994`, `0x70A42`, `0x71894`, `0x70DE6`, `0x71090`).
Relevant fields:

| offset | role | evidence |
|---|---|---|
| `+0x00` | busy/state | `0x709A0`, `0x70A44` count busy entries (`CMP #0x4`) |
| `+0x04` | something copied from `[0x9D291AC4]` | `0x70AC6` |
| `+0x08` | **remaining capacity / collected stream size** | `0x709E6` sets `0x300000` into a local; `0x70C2E` sets descriptor `+0x08` = `0x300000`; `0x70C80` reads it for the limit compare |
| `+0x0C` | **write cursor = GOP buffer address + bytes used** | `0x70A9E` (`buffer_addr + R11`), `0x70ADA` |

`0x70A36` computes `R11 = [0x9D291B70] + [0x9D291B78] + 8` (bytes already
collected), calls `0x71550` for the free descriptor's GOP buffer, and stores
`buffer_addr + R11` at descriptor `+0x0C`. `0x70AC8` computes
`0x300000 - R11` → descriptor `+0x08` (remaining capacity).

Reader functions holding the 12 id94/id95 patch sites, each calling `0x71550`:

| function | call to `0x71550` | patch site(s) |
|---|---|---|
| `0x70986` (normal-play start) | `0x709F4` | `0x709E6` capacity into `0x67B58` |
| `0x70A36` (frame acceptance) | `0x70A94` | `0x70ACA` 4th-check capacity |
| `0x70BD8` (size check) | `0x70C36` | `0x70C26` capacity, `0x70C82` limit compare |
| `0x70CFE` (trick play A) | `0x70D56` | `0x70DF6` capacity, `0x70F56` limit compare |
| `0x70FDA` (trick play B) | `0x71006` | `0x710A0` capacity, `0x71172` limit compare |

The three limit compares are `LD @(0x08,desc),R0; LDI:32 #0x00300000,R1;
CMP R1,R0; BLS pass` — above the threshold they log
`0xD2790`/`0xD2768`/`0xD2740` ("decode_read: stream size over"), set
`0x9D29096C = 4`, and raise event flag `0x200` (`INT #0x40`, R4=`0x37`) `[code]`.
`0x70C82`/`0x70F56`/`0x71172` are the three immediates the user explicitly
allowed as a rule exception `[camera]`.
The fourth check `0x70B2A` uses `[0x70ACA] - 8` as threshold (`0x002FFFF8`
stock) `[emulator]`.

> **Correction 2026-12-26:** `[camera]` is the wrong tag: a user approval is not a camera observation.

The loader called from these functions is `0x67B58` (calls `0x7A662` with the
descriptor struct), plus `0x67BFA`/`0x67D12` for the other branches. It reads
from the card into the region-1 GOP buffer at descriptor `+0x0C` `[code]`.

---

## 4. Codec init and its two base pointers `[code]` (new, important)

`0x69ED8` (`ENTER #0x03C`) is the codec/playback init. For the playback branch
(entered when `[R14,+0x018] != 0`, `0x69F6C`):

1. `0x69F94` calls `0x6E98A` → `[0x9D2902BC]` = `0xC089B800` → `R10`.
2. `0x69FA0` calls `0x6E994` with index 0 (`C004 LDI:8 #0,R4` is the
   `CALL:D` delay slot) → returns `[0x9D29029C]` = **`0x8053C800` (GOP buffer 0)**.
3. `0x69FAE` stores that return value at `[R14,-0x020]`.
4. `0x69FF4` writes `[0x9D28FC28] = R10 = 0xC089B800` (matches camera `[camera]`).
5. `0x69FFC` calls `0x87BD4` (register pokes), then `0x6A026` calls
   `0x87CBA` with six stack args: `[R15+0]`=`[R14,-0x018]`=0 (playback
   selector), `[R15+4]`=**`0x8053C800`**, `[R15+8]`=1, `[R15+0xC]`=a
   display-slot address from `0x6E9A2`, `[R15+0x10]`=1, `[R15+0x14]`=status of
   `0x87BD4`.

Frame-pointer arithmetic (checked against the FR emulator's `ENTER`
implementation in `FrInstructionSet.java`: `ENTER` stores R14 at `[R15-4]`,
sets `R14=R15-4`, then `R15 -= imm*4`): with `STM0 (R4,R6,R7)`,
`STM1 (R8,R9,R10,R11)`, `ST RP,@-R15`, `ENTER #4`, R14 = call-SP − `0x24`; so
`[R14+0x024]` is stack arg 0, `[R14+0x028]` arg 1, etc. `[R14+0x020]` is the
saved R7 (register arg 4) = `0xC089B800`.

`0x87CBA`/`0x87CC0` (the big codec setup, jump table `0xD318C`, 6 cases) validates
that `[R14+0x020]`, `[R14+0x028]`, `[R14+0x030]`, `[R14+0x038]` all have
`0x80000000` set and low 10 bits clear (`0x87D4A`–`0x87E12`), then stores
(`0x87E14`–`0x87E2E`):

| global | source | value on playback `[camera]`+`[code]` | used for |
|---|---|---|---|
| `0x9D325EEC` | `[R14+0x020]` = R7 | `0xC089B800` | 145 refs: codec work-area address registers |
| **`0x9D325EF0`** | `[R14+0x028]` = stack arg 1 | **`0x8053C800` (GOP buffer 0)** | **14 refs: stream-window base + all codec-relative↔physical conversions** |
| `0x9D325EF4` | `[R14+0x030]` | display-slot address (region 2) | 18 refs |
| `0x9D325EF8` | `[R14+0x038]` | display-slot address (region 2) | 10 refs |
| `0x9D325F00` | `[R14+0x01C]` | 1 | mode |
| `0x9D325F04` | `[R14+0x024]` | 0 (playback) / 1 (recording) | branch selector |

**This resolves the earlier disagreement** `[code]`: Claude Code was right that
`[0x9D325EEC]` is the region-2 codec work area (so my retracted doc's claim that
fixed offsets `0x600000`/`0xB00000`/`0xB60000` from that base cover the GOP
buffers was wrong). But `[0x9D325EF0]` is a **different pointer**, and it is
GOP buffer 0 in region 1. `PATCH-COMPARE-PROOF.java` was right to model
`[0x9D325EF0] = [S+0x14]`; it is no longer a synthetic guess but
`[code]`+`[camera]`-supported.

### Codec work-area address registers (from `[0x9D325EEC]`, fixed offsets)

`0x87E6C`–`0x888E6` program two channels through 69 getter/setter pairs in
`0x8A500`–`0x8B000` (138 `LDI:32 #0x50014xxx,R12` accessors, 4 refs per
register). Channel 0 / channel 1 examples `[code]`:

| register | value | accessor |
|---|---|---|
| `0x50014130` / `0x50014930` | `[0x9D325EEC]+0x2000` | `0x8AA5C` / `0x8AD56` |
| `0x50014160` / `0x50014960` | `+0x600000` | `0x8AB4C` / `0x8AE46` |
| `0x50014180` / `0x50014980` | `+0xB00000` | `0x8ABEC` / `0x8AEE6` |
| `0x50014184` / `0x50014984` | `+0xB60000` | `0x8AC00` / `0x8AEFA` |
| `0x5001417C` / `0x5001497C` | arg `& 0x7FFFFFFF` | `0x8ABD8` / `0x8AED2` |
| `0x50014134` / `0x50014934` | `0x90800` or `0x1F800` (size) | `0x8AA70` / `0x8AD6A` |
| `0x50014164` / `0x50014964` | `0x4FB000` (size) | `0x8AB60` / `0x8AE5A` |
| `0x50014104`/`0x50014108` and `0x50014904`/`0x50014908` | picture sizes `0x2FD000`/`0x1FE000`, `0x154000`/`0xE1000`, `0x70800`/`0x4B000`, `0x280`/`0x4B000` | `0x8A94C`/`0x8A960`, `0x8AC46`/`0x8AC5A` |

`0x888A0` chooses the channel by `[R14,0x024]` (= playback 0 / recording 1):

- playback path `0x888AC`–`0x888C4`: `0x50014158 = [0x9D325EF0] & 0x3FFFFFFF`
  (`= 0x0053C800`), `0x5001415C = 0x600000` (immediate at `0x888BE`, patch byte
  `0x888C0`).
- recording path `0x888CE`–`0x888E6`: `0x50014958 = [0x9D325EF0] & 0x3FFFFFFF`,
  `0x5001495C = 0x600000` (immediate at `0x888E0`, patch byte `0x888E2`).

`KNOWLEDGE-MAP.md` §13 `[camera]`: the first is the playback stream window, the
second the recording one; **id 95 changed the recording one by mistake**.
Unit of the size value: `[unknown]` (the `2×` arithmetic below is an
`[emulator]` observation, not a hardware claim).

---

## 5. Submit and result path `[code]`

**Submit (frame → codec):**
1. `0x7185A` builds a local submit record from descriptor fields (`+0x278`,
   `+0x10C`, `+0x1C`, `+0x2F0`) with `0x69370` (memcpy), incrementing
   `[0x9D290960]` (submitted-frame counter).
2. `0x71984` calls `0x6A74E` (wrapper) with `R4`=index, `R5`=record pointer
   (`MOV R10,R5` is the `CALL:D` delay slot).
3. `0x6A75A` calls `0x89DBE`, which writes a 0x40-byte request record into
   `[0x9D313648] + idx*0x40`: `+0x00`, `+0x0C`, `+0x10`, `+0x18` from the
   submit record, `+0x04` valid-bit, and at **`+0x14`**:

   ```
   0x89E1E  LD @(0x10,R5),R0        ; physical address of the frame data
   0x89E20  LD @R12,R1              ; [0x9D325EF0] = 0x8053C800
   0x89E24  SUB R1,R0
   0x89E26  LDI:32 #0x00C00000,R1
   0x89E2C  ADD R1,R0
   0x89E32  ST R0,@(0x14,request)
   ```
   i.e. **`codec_addr = physical_addr − [0x9D325EF0] + 0xC00000`**. The exact
   inverse is at `0x89C78`–`0x89C92`:
   `physical = codec_addr − 0xC00000 + [0x9D325EF0]`. So the codec's own
   address space maps region-1 GOP buffer 0 at **codec address `0xC00000`**.
4. `0x6A77C` calls `0x892CE`, which pushes the request index into the 33-entry
   command ring `[0x9D313620]` (`+0x84` write index, `+0xA0` read index,
   wrap at 0x21).
5. `0x6A79E` calls `0x69E50` (codec event dispatcher, jump table `0xD1D64`,
   9 cases).

**Result (codec → firmware):**
- `0x6A81C` (wrapper) → `0x89E54` copies result records
  `[0x9D31364C] + idx*0x60` (PTS at `+0xC`); `0x6A820`'s caller checks the
  result ring via `0x893E2`.
- `decode_cc` (`0x71A18`) takes an index from `[0x9D313628]` (21 entries,
  write `+0x54`, read `+0x60`), matches by PTS only against state-2 buffers
  (`KNOWLEDGE-MAP.md` §12 `[code]`). Silent drops: index >= 9 (`0x89E5A`
  `CMP #9,R4`), valid bit clear (`0x89E7A` `LDUB @(4,R0)`).
- `0x7241C`/`0x72432` write exit code 3 after retry 97 (`DISP-TASK-PROOF.md`
  `[emulator]`).

**Codec error handlers** `[code]`: `0x6A8DE`/`0x6A9F0` (pointers at `0x6A068`/
`0x6A078`, registered by `0x894AE` → `0x9D325EE4/5EE8`) read status registers
`0x50010034`/`0x50010038` via `0x894C0`/`0x894FA`; `0x6A97E` `& 0x100` →
`0x6A988` copies `[0x9D28FC28]+0x1C88/0x1C8A`, logs `0xD195C`
"ERROR## ribery: Interrupt Error info=0x%x factor=0x%x" (logger `0x197C28` is
an empty stub), and sets event flag `0x1000` via `INT 0xD0` (R4=`0x37`) at
`0x6A9C6`. Flag `0x1000` is **never waited on by `decode_cc`** `[code]`.
`FF` at `+0x1C88..0x1C8F` is **not** proof of a codec error: the stock run
`174756` (64 Mbps clip refused, 0 frames sent) also reads `FF`
(`KNOWLEDGE-MAP.md` §13 `[camera]`).

---

## 6. What the camera evidence says `[camera]`

| build | clips | result |
|---|---|---|
| stock, `ALLWORKING` (8,24,40), `ONLY40` | normal-rate | **play** (exit 0, 142 frames for a 5.0 s 1080p30 clip) |
| stock | 64 Mbps | exit 4, 0 frames sent; last GOP 3,953,857 B in buffer 0 refused by the 3 MB limit |
| `USBPLAY` (8,24,40,94) | all | exit 3; 38 frames sent; losses only in buffers 2 and 3 |
| `USBPLAY2` (8,24,40,95) | all, incl. 1.25 MB-GOP stock-rate clip | exit 3; 23 frames sent; GOP 2 (buffer 1) lost frames 5,7,9,10 |
| `PLAY64` (CENTRED+94) | 64 Mbps | plays ~2 s, glitches, sound continues |

Measured GOP sizes: stock 1080p30 1.52 MB, stock-rate 720p 1.45 MB,
64 Mbps builds 4.18–4.51 MB (every GOP over 3 MB) `[camera]`.
After the first lost picture every second submitted frame returns nothing
(deterministic per build, 7 snapshots) `[camera]`+`[code]`.

---

## 7. Why the buffer enlargements break playback — ranked, with numbers

All numbers below are `[code]`/`[emulator]` arithmetic; the hardware
interpretation is `[inference]`.

**The codec's stream address space is anchored to buffer 0 and to `0xC00000`**
`[code]`: `codec_addr = physical − 0x8053C800 + 0xC00000`. Stock's four 3 MB
buffers therefore span codec addresses `0xC00000`–`0x1800000` (12 MB), and
`0x5001415C = 0x600000` (×2 = 12 MB) matches that span exactly
(`PATCH-COMPARE-PROOF.md` §4 `[emulator]`).

| build | 4-buffer span | `2 × [0x888C0]` | last buffer's last codec address | observed losses |
|---|---|---|---|---|
| stock | 12 MB | 12 MB | `0x17FFFFF` | none |
| id 94 | 24 MB | **12 MB (unchanged)** | `0x23FFFFF` | buffers 2 and 3 (start `0x1800000`, `0x1E00000`) |
| id 95 | 19 MB | 19 MB (`0x980000`) | `0x1EFFFFF` | buffer 1 (start `0x10C0000`) |

**H1 — window too small (id 94) `[inference]`, strongest fit.** id 94 leaves the
playback stream window at 12 MB but maps 24 MB of buffers. Losses were exactly
in buffers 2 and 3 — the two beyond the 12 MB boundary. `0x2000000` (32 MB)
was the **figure** Claude Code used for the id-95 design (`KNOWLEDGE-MAP.md`
§13); `0x72598` uses the same value as an **event flag**, so a hardware codec
address ceiling is `[unknown]`, not a proven limit (`SAFETY-HEADROOM-AUDIT.md`
§F `[code]`). id 94's last buffer would reach `0x23FFFFF` (above that figure),
id 95's `0x1EFFFFF` (below it).

**H2 — id 95's recording-window change (`0x888E2`) `[inference]`.** §13 calls
this a mistake `[camera]`. Both channels' base registers (`0x50014158` and
`0x50014958`) are set from the **same** `[0x9D325EF0] & 0x3FFFFFFF`
(`0x0053C800`), so id 95 leaves the two channels claiming the same base with
different sizes (`0x600000` vs `0x980000`). If the codec's address decoder is
shared, that mismatch could break playback. **This is directly testable** by
building id 95 with `0x888E2` left stock.

**H3 — shifted region-1 areas `[inference]`.** Both patches shift `S+0x24`,
`S+0x28`, `S+0x104`, `S+0x2C`. Their CPU-side consumers use fixed sizes
(8 MB, 2 MB) and dynamic addresses (getters), so no CPU overlap
`[emulator]`. Whether any hardware block is programmed with a fixed address
for those areas is `[unknown]`.

**H4 — size-register field width `[inference]`.** If `0x5001415C` has a 23-bit
usable field, `0x980000` would be truncated to `0x180000` (3 MB byte window),
which would explain id 95 losing pictures from buffer 1 onward (buffer 1 starts
4.75 MB from base). Note this would also make **any** four-buffer enlargement
beyond 16 MB impossible.

**H5 — H.264 level 4.1 / decoder speed `[unknown]`.** 64 Mbps clips carry level
4.1 instead of 4.0; whether playback checks it is unknown. It cannot explain
normal-rate clips failing on 94/95.

**Conclusion** `[inference]`: id 94's failure is well explained by H1; id 95's
is not explained by H1 and most plausibly by H2 (the identified mistake), H3 or
H4. The codec's own program (`0xB1400`–`0xCD224`, looks encrypted `[guess]`)
means the exact hardware address check is `[unknown]` and cannot be read from
FR code.

---

## 8. Complete list of things still unknown

1. The unit and field width of `0x5001415C` / `0x5001495C` (`0x600000`).
2. Whether the codec hardware has a hard `0x2000000` address ceiling.
3. Why a single lost frame makes every second subsequent submission fail
   (§12 `[inference]`: one of two alternating codec paths stops).
4. Whether H.264 level 4.1 is checked during playback.
5. Whether a faster-than-64 Mbps decoder throughput exists; no measurement.
6. The caller of `0x87CC0` via the pointer blob at `0x6A65D0` (no direct
   refs, no `LDI:32` pointing at that blob) `[code]`.
7. Whether the encoder accepts GOP lengths below 12 (`0x63D02` returns
   12/15/24/30; playback validates 12/15/24/30 via `0xD2C60`).

---

## 9. Consistency checks already done

- `FrInstructionSet.java` `ENTER`/`STM0`/`STM1`/`CALL:D` semantics used to map
  `0x87CBA` stack args; the mapping predicts `[R14+0x024]` = 0 (playback) for
  the branch that sets `[0x9D28FC28] = 0xC089B800`, matching
  `PatchCompareProof.java`'s synthetic branch selector and the camera snapshot.
- `[0x9D325EEC] = 0xC089B800` derived three independent ways:
  `0x89322` → `[0x9D313620] = +0x800`; `0x69F94`→`0x6E98A`→`[0x9D2902BC]`;
  camera `0x9D31EED8`.
- `[0x9D325EF0] = 0x8053C800` derived from `0x69FA0`→`0x6E994`→`[0x9D29029C]`
  + `0x69FAE` + `0x6A010` + `0x87E1E`, and consistent with the validation at
  `0x87D7A` (requires `0x80000000` set, low 10 bits clear) and with
  `0x50014158 = 0x0053C800` in `PatchCompareProof` `[emulator]`.

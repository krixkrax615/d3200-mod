# D3200 Firmware Mod — NEF lossless

**Goal:** lossless NEF without any control-flow change (the hard rule in
[BRICK-SAFETY.md](BRICK-SAFETY.md)).
**Status:** mechanism fully identified; data-only route still open.

> **Correction 2026-12-26:** lossless works on the camera with patch 40 (sections 15-17). Earlier sections are kept as history and are superseded where they say: the handler is the only writer of the bit (the capture copy also writes it, section 12); exactly two conditions or two readers (sections 10 and 15 differ: three); no constant can force it; a build "awaits camera test". Whether patch 40 fits the values-only rule is still not decided (`PATCHES.md`, id 40).

## 1. The mechanism — proven from the real disassembly

The compression mode is a field at `param_1 + 0x0C`. The handler is at raw
**`0x2081F0`** (`FUN_501c81f2` in the Ghidra decompilation — note Ghidra's header is
two bytes late at `0x2081F2`, so its prologue is mis-split):

```
00208210  C0CD  LDI:8 #0x0C,R13
00208212  0084  LD @(R13,R8),R4        ; R4 = *(obj + 0x0C)   <- the mode
00208214  A834  CMP #0x3,R4
00208216  E42D  BC  0x00208272         ; mode < 3 -> below
00208272  A814  CMP #0x1,R4
00208274  E203  BEQ 0x0020827C         ; mode 1 -> bit4
00208276  A824  CMP #0x2,R4
00208278  E207  BEQ 0x00208288         ; mode 2 -> LOSSLESS
0020827A  E00C  BRA 0x00208294         ; mode 0 -> both clear
00208288  9F80 9D26 4599 LDI:32 #0x9D264599,R0
0020828E  81E0  BANDH #0xE,@R0
00208290  9080  BORL  #0x8,@R0         ; SETS bit 3 of 0x9D264599
```

**So: `mode == 2` → `0x9D264599` bit 3 = lossless.** That bit's only writer anywhere in
the image is this handler — every other site clears it. This is why the blocked id 9
trampoline works: its whole payload is "set bit 3 of `0x9D264599`", done directly at
runtime, then it returns to `0x1B2076` after replaying the 14 bytes it displaced.

`0x9D264599` is one byte of a camera capability/feature word
(`0x9D264598..0x9D26459C`); other bits gate frame-size and capture behaviour.

## 2. What is still open

The mode value at `obj + 0x0C` originates in the **staging buffer** at `0x9D2FECF0`
(field `+0x0C` = `0x9D2FECFC`). `0x228FEA(0x9D2FF9B4, staging)` copies the whole object
across, and `FUN_501c81f2` then reads `+0x0C` off the copy.

**`0x228FEA` is a field-by-field byte-order converter**, not a memcpy. It reads each
field big-endian from the staging message and stores it little-endian into the object:

| offset | width | operation |
|---|---|---|
| `+0x00` | 4 | bswap32 |
| `+0x04` | 2 | bswap16 |
| `+0x06` | 2 | bswap16 |
| `+0x08` | 4 | bswap32 |
| **`+0x0C`** | **4** | **bswap32 — the compression mode** |
| `+0x10` … `+0x1C` | 4 each | bswap32 |

So **`0x9D2FF9C0 = bswap32(0x9D2FECFC)`**. The mode is a big-endian u32 arriving in a
message. `0x228FEA` has exactly **one** caller — `0x22A7E6` inside `FUN_501ea710`
(raw `0x22A70E`), which is the routine that publishes the message into the NEF object
and then dispatches per-flag callbacks (`0x22AB22`, `0x22AB66`, …) using a state object.

**The accessors bound to the staging field are thin `INT #0x40` stubs**, but their
semantics are now resolved and they are **not** value get/set:
```
0022BA9A  LDI:8 #0x27,R4        ; resource id 0x27
0022BA9C  LDI:8 #0x10,R5        ; field bit 0x10
0022BA9E  LDI:8 #0xD0,R12       ; syscall 0xD0
0022BAA2  INT  #0x40
```
**INT 0x40 dispatch (resolved from the emulator's `Syscall.java` convention plus the
real code at `0x40CBC`):**
`handler = 0x40CB4 + (int8)R12*2`, the entry being a **signed 16-bit offset** read with
`LDUH`/`EXTSH`. `EXTSB` before the `INT` means the syscall numbers are **signed 8-bit**:
`0xD0` = −48, `0xD1` = −47, `0xE2` = −30, `0xE3` = −29. So:

| R12 | table slot | offset | handler |
|---|---|---|---|
| `0xD0` (−48) | `0x40C54` | `+0x13E8` | **`0x4209C`** |
| `0xD1` (−47) | `0x40C56` | `+0x1482` | `0x42136` |
| `0xE2` (−30) | `0x40C78` | `+0x0FDE` | `0x41C92` |
| `0xE3` (−29) | `0x40C7A` | `+0x1000` | `0x41CB4` |

**What `0x4209C` actually does** — it is a *field-flag* routine, not a value store:
```
0004209E  LDI:32 #0x000D42C8,R14
000420A4  CALL   0x00041E94          ; resolve/create the registry node
000420AA  LD     @R14,R4             ; R4 = node
000420B0  LD     @(R14,0x008),R7     ; R7 = node->flags
000420B2  OR     R7,R5               ; R5 = fieldMask | flags
000420B4  ST     R5,@(R14,0x008)     ; node->flags = R5    <- OR in the mask
...
000420CC  LD     @(R14,0x014),R7
000420CE  LDUH   @(R14,0x0E),R6
000420FC  ST     R5,@(R14,0x014)     ; and into a second slot
00042102  ST     R5,@(R14,0x048)     ; and a third
```
So `R5 = 0x10/0x20/0x40/0x80/0x100` is a **field-interest bitmask** OR-ed into the
registry node for resource `0x27`; the node chain is reached through a registry pointer
at `0xD42C8`. **The compression-mode *value* is not stored by this syscall.** Earlier
notes describing `0x22BA9A`/`0x22BAA6` as GET/SET were wrong — they register which fields
the caller cares about.

Consequence: the mode value is delivered by the **event/property system** (the record the
binder `0x203DBE` installs at `0x9D2FED70` pointing at staging `+0x0C`), and the syscall
only marks field interest. The value's producer is therefore upstream of the staging
buffer — in whatever subsystem posts event `0x2299`.

### The menu does not exist
A full string scan of the decrypted image found **zero** occurrences of `Lossless`,
`lossless`, `LOSSLESS`, `Uncompressed`. `Compressed` occurs once, in a JPEG help string.
The only NEF strings are image-quality items (`NEF (RAW)`, `NEF (RAW) + JPEG Fine`, …).
**The D3200 has no NEF compression-mode menu**, which is consistent with the mode always
arriving as 0 (lossy). A data-only patch therefore cannot be "expose a hidden menu
option" — there is no such string or menu entry to unhide.

## 3. Patch attempts so far

| id | what it does | result |
|---|---|---|
| 9 | JMP trampoline at `0x1B2068` -> `0x29DE72`; sets `0x9D264599` bit 3 | **Works** (4078/4096 distinct) but Class C — forbidden by the hard rule |
| 28 | set mem `0x356B90` to 2 (item-record field next to a handler pointer) | 741 values — lossy. Not the mode source |
| 32 | compare-immediate `0x208276` `CMP #0x2` -> `CMP #0x0` | 769 values — lossy, and blocked (changes branch selection) |

The `0x356B00` region is a **property descriptor table**: 20-byte records of
`{handler, property-id, …}`. `0x356B94` holds the pointer to `0x2081F0` (the mode
handler). id 28 patched the field immediately before that pointer — the wrong record.

## 4. The setter path — an indirect framework dispatch

Values reach `obj+0x0C` through a generic property setter. `0x20C5C0(obj, tag, value)` is a
thin wrapper that hard-codes offset `0x0C` and calls `0x2150D4`:
```
0020C5C6  MOV    R6,R8          ; save value
0020C5C8  LDI:8  #0x01,R0       ; arg4 = 1
0020C5CA  LDI:8  #0x0C,R6       ; arg3 = offset 0x0C  (hard-coded)
0020C5CC  LDI:8  #0x00,R7
0020C5D0  LDI:32 #0x002150D4,R12
0020C5D6  CALL:D @R12           ; 0x2150D4(obj, tag, 0x0C, 0, 1, value)
```
and `0x2150D4` itself dispatches **indirectly**:
```
002150DA  LD     @(R14,0x010),R9   ; the value
002150DC  LD     @(R14,0x014),R8   ; a per-object table
002150DE  CALL   0x00202D68        ; lock/validate
002150E6  ST     R9,@(R15,0x00)
002150E8  LDI:8  #0x04,R13
002150EA  LD     @(R13,R8),R0      ; R0 = *(table + 0x04)
002150EC  CALL   @R0               ; <- the actual writer
```
So the write is performed by a **per-object setter reached through a function pointer**,
not by inline code. The mode value therefore arrives from whatever calls `0x20C5C0`; the
one site found so far passes `0xFFFFFFE8` (−24) with tag `0x2007`, which is not a
0/1/2 mode — so that call is a different semantic and the mode write is elsewhere.

`FUN_501ea710` (the publisher) is itself registered at **`0x445330`** in an array of six
sibling handlers (`0x22A60C`, `0x22A6A2`, `0x22A70E`, `0x22A8E8`, `0x22AA32`, `0x22AACA`)
— one per message type in the NEF block. No literal `0/1/2` store into the staging buffer
was found in any of the three `0x202C28` callers.

## 5. The lossless decision chain — fully traced

The mode is not a message constant; it is **computed in firmware**. The chain:

**a) The gate.** `0x229466()` returns a shared cell `0x9D322088`:
```
00229466  LDI:32 #0x9D322088,R12
0022946C  RET:D
0022946E  LD     @R12,R4          ; return *(0x9D322088)
00229470  CMP2   #-0x02,R4
00229472  BLS    0x229476
00229474  LDI:8  #0x01,R4         ; clamp to 1 when out of range
00229476  RET
```
The setter `0x22945C` stores `R4` there; the companion `0x22948E` clears it to 0.

**b) The gate is mirrored from a config object field.** At `0x20CA5A`:
```
0020C9FA  LDI:8  #0x0C,R13
0020C9FC  LD     @(R13,R8),R0     ; R0 = *(config_obj + 0x0C)
0020C9FE  CMP    #0x0,R0
0020CA00  BNE    0x20CA5A         ; nonzero -> propagate it
0020CA5A  LDI:8  #0x0C,R13
0020CA5C  LDI:32 #0x0022945C,R12
0020CA62  CALL:D @R12            ; 0x22945C(value)
0020CA64  LD     @(R13,R8),R4     ; delay slot: value = *(config_obj + 0x0C)
```
So **`0x9D322088 = *(config_obj+0x0C)`** when that field is non-zero; `0x22948E` resets it to 0.

**c) The mode decision** in `0x20C3F4`:
```
0020C3FE  LDUH   @(R13=0x06,R9),R8   ; R8 = type = *(obj+0x06)  (bswap16 from the message)
0020C418  LDI:20 #0x01001,R0
0020C41E  BEQ    0x20C468            ; type == 0x1001 -> other path
0020C420  LDI:20 #0x01002,R0
0020C426  BEQ    0x20C468            ; type == 0x1002 -> other path
0020C428  LDI:20 #0x090F0,R0
0020C42E  BEQ    0x20C468            ; type == 0x90F0 -> other path
0020C436  CALL   0x00229466          ; the gate
0020C438  CMP    #0x0,R4
0020C43A  BNE    0x20C468            ; gate != 0 -> other path
0020C444  LDI:20 #0x02003,R5         ; tag 0x2003
0020C448  LDI:8  #0x02,R0            ; *** MODE = 2 (LOSSLESS) ***
0020C44C  LDI:8  #0x0C,R6            ; offset 0x0C
0020C458  ST     R0,@(R15,0x00)      ; value 2 passed to the setter
0020C45E  CALL   *(R10+0x04)         ; write 2 to obj+0x0C
```
The alternative branch at `0x20C4DA` passes **1** the same way (tag `0x2004`).

**So lossless requires exactly two conditions:**
1. `*(obj+0x06)` (the type field) **not** in `{0x1001, 0x1002, 0x90F0}`
2. `0x9D322088 == 0`

Both are runtime state, but the *literals* 2 and 1 are firmware-resident, which is why id 9 can bypass the whole decision by setting the resulting flag directly.

Everything reachable in this image has been traced to the point where the value becomes
**runtime/external state**:

- **the mode is computed in firmware** — the literals 2 (lossless) and 1 sit at
  `0x20C448` and `0x20C4DA`;
- no menu string or menu entry exposes it (string scan = 0 hits);
- the literal that raises the lossless bit is `0x2081F0`'s `BORL #0x8`, and it only
  fires when the mode already equals 2;
- the two remaining predicates are runtime state: the type field `*(obj+0x06)` and the
  gate `0x9D322088` (mirrored from `*(config_obj+0x0C)`).

A data-only patch therefore requires flipping one of the two runtime predicates — either
make the type field avoid `{0x1001, 0x1002, 0x90F0}`, or keep `0x9D322088` at 0. The gate
is the more tractable of the two because it is a single shared cell with a known writer
(`0x20CA5A`, copying `*(config_obj+0x0C)`) and a known clearer (`0x22948E`). The next step
is to find who writes `*(config_obj+0x0C)`. If that is also runtime/external state, then
the only demonstrated way to reach lossless is the Class C trampoline (id 9) — which the
hard rule forbids.

## 6. The type dispatch table — decoded

`0x357580` holds a 20-byte record array that maps object type → handler. The type field
of an object is `record[0] >> 16`:

| type | `+0x08` flag | handler | notes |
|---|---|---|---|
| `0x1001` | 1 | `0x20C6F4` | → mode 1 branch |
| **`0x1002`** | **0** | **`0x20C91A`** | → mode 1 branch; **this handler is the gate-cycle routine** |
| `0x1003` | 0 | `0x20CB00` | |
| `0x1004` | 1 | `0x20CCB2` | |
| `0x1005` | 1 | `0x20CE04` | |
| `0x1006` | 0 | `0x20D18C` | |
| `0x1007` | 1 | `0x20D7DE` | |
| `0x1008` | … | `0x20E0B6` | |

So `0x20C3F4`'s type test is exactly "is this object one of the non-lossless record
types", and the `0x1002` record's handler is the very routine that raises the gate.
The two predicates are therefore linked: an object of type `0x1002` both selects the
mode-1 branch directly *and* drives the gate through `0x20C91A`.

**The gate reset sites** (`0x22948C`, which stores 0 into `0x9D322088` and `0x9D322084`)
are reached from four places: `0x20CB72`, `0x22A3F6` (NEF block), `0x22AB46` (NEF block)
and `0x22B318`. In the NEF-block cases the reset is immediately followed by a call to
`0x20C5AA`, so the gate is cleared as part of a NEF teardown/restart sequence.

**Where this leaves the patch question.** The mode decision is now completely specified,
and both remaining predicates are object *type* driven: the type comes from the message
(`bswap16(staging+0x06)`), and the gate is a derived state flag. There is still no
firmware constant that can be edited to force mode 2 — the literals 2 and 1 are already
in the image and reachable; what is missing is a way to make the type test take the
lossless branch. That is either a message-source change or, at runtime, id 9's direct
flag write.

## 7. Tooling

`tools/fr-harness/NefHarness.java` runs a single FR80 function from
`decoded-d3200/b830104a.bin` with synthetic arguments using the
`tools/nikon-firmware-tools` emulator. It loads the image at `0x40000`, supplies a page
of `RET`s for `INT #0x40` syscalls, self-tests the flag page, and reports `0x9D264599`.

```
javac -cp <emulator-jar>;<libs> -d tools/fr-harness tools/fr-harness/NefHarness.java
java  -cp tools/fr-harness;<emulator-jar>;<libs> NefHarness 0x2081F0 2
```

Current state: the harness reaches `FUN_501c81f2` and its gate call `SUB_0020B714`
(also a property helper at `0x20B714`), but faults inside the property dispatcher
`SUB_002150D4` at `0x2150EA` because the synthetic object lacks the fields that
dispatcher dereferences. The mode-to-flag instructions are never reached in that
configuration. Making the dispatcher happy — or feeding it a real object — is the
next emulator step.

## 8. The mode-value rewrite patch (id 33) — Class B data-only

The mode is not a mystery message field — the decision function `0x20C3F4` **loads it
as a literal** and passes it to the setter:

```
0020C4E2  LDI:20  #0x02004,R5     ; tag 0x2004
0020C4E6  LDI:8   #0x01,R0        ; *** MODE = 1 (LOSSY) ***
0020C4E8  MOV     R9,R4
0020C4EA  LDI:8   #0x0C,R6        ; offset 0x0C
0020C4EC  LDI:8   #0x00,R7
0020C4EE  LDI:32  #0x00202D68,R12
0020C4F4  CALL:D  @R12            ; setter helper -> indirect setter
```

The lossless branch at `0x20C448` loads `LDI:8 #0x02,R0` (mode 2) with tag `0x2003`.
The bit-setter `0x2081F0` reads `obj+0x0C` and executes `BORL #0x8` (sets
`0x9D264599` bit 3) when the value equals 2.

**Patch id 33** rewrites three LDI immediates so the lossy path writes mode 2:

| mem | file off (block 1) | orig | patch | meaning |
|---|---|---|---|---|
| `0x20C4E6` | `0x1CC4E6` | `C0 10` | `C0 20` | `LDI:8 #0x01` -> `#0x02` (value) |
| `0x20C4E2` | `0x1CC4E2` | `9B 05 20 04` | `9B 05 20 03` | tag `0x2004` -> `0x2003` |
| `0x20C5C8` | `0x1CC5C8` | `C0 10` | `C0 20` | `LDI:8 #0x01` -> `#0x02` (2nd write) |

All three are **load-immediate** value changes — no compare-immediate, no opcode,
no register, no control-flow change. Same class (B) as the bitrate patch's 72
`LDI:32` immediates.

Build verified: `D3200_0104_mod-LV64-NEF33.bin` MD5 `ece30da5203189b0a339e67c6d93f5d9`,
all 76 patch sites verified, 0 unexpected bytes, block CRCs `CF15`/`CCD4` correct,
inverse round-trip == stock `4aa15d2a...`.

**Not yet camera-tested.** Expected result: 4078/4096 distinct 12-bit values in the
NEF (the id 9 lossless reference). If the camera still shows ~769 values, the mode
write at `0x20C4E6` is not the value `0x2081F0` reads (the object identity between
the decision function's write and the bit-setter's read is inferred, not proven).

## 9. ROOT CAUSE FOUND — `DAT_9d25d213` is the lossy switch

Patch id 33 failed the camera test (DSC_1509.NEF = 666 distinct values = lossy). The
Ghidra C decompilation then proved why and exposed the real mechanism.

**a) The bit-setter `FUN_501c81f2` (mem `0x2081F2`) — proven from C:**
```c
iVar1 = FUN_501cb714(1, param_1, param_2);        // gate
if (iVar1 == 0) {
  uVar3 = *(uint *)(param_1 + 0xc);               // the MODE
  if (uVar3 < 3) {
    if (uVar3 == 1)      DAT_9d264599 = DAT_9d264599 & 0xf7 | 0x10;  // lossy
    else if (uVar3 == 2) DAT_9d264599 = DAT_9d264599 & 0xef | 8;     // *** LOSSLESS ***
    else                 DAT_9d264599 = DAT_9d264599 & 0xe7;
    ...
```
`uVar3 == 2` sets bit 3 of `0x9D264599` — the exact bit id 9 sets.

**b) The mode is computed by one repeated expression (in the gate `FUN_501cb714`
and every vtable handler):**
```c
value = (DAT_9d25d213 == 2 && (SUB_00193be0()==3 || ==2 || ==6)) ? 1 : 2;  // 1=lossy 2=lossless
SUB_002150d4(obj, tag, 0x0c, 0);   // writes value to obj+0x0C
```
**`DAT_9d25d213 == 2` is the sole lossy discriminator.** If it is not 2, mode is
always 2 → the bit-setter fires.

**c) `DAT_9d25d213` has exactly two writers:**
- `FUN_5014f4d4` (boot init, mem `0x18F574`) sets it to **0** — harmless
- `0x2351FE` (mem `0x23525C` `STB R0,@(0x38F,0x9D25CE84)`) sets it to 2 or 1.
  The value **2** comes from `LDI:8 #0x02,R0` at **mem `0x235246`** (delay slot of
  `BRA:D 0x235258`), taken when type == 0x1002 and the type cell == 0x90F0.

**d) A second, independent consumer — the codec writer `FUN_50349676` (mem `0x389676`):**
```
00389684  LDUB   @0x9D25D213,R0
0038968C  CMP    #0x2,R0
0038968E  BEQ    0x3896B2          ; DAT==2 -> LOSSY branch
003896A8  LDI:8  #0x02,R1          ; LOSSLESS literal
003896AA  STH    R1,@R0            ; *(*(0x9D1B8C2C+0x18)) = 2  (codec = lossless)
...
003896B2  ...                      ; LOSSY branch
003896BE  LDI:8  #0x01,R1          ; LOSSY literal
003896C0  STH    R1,@R0            ; *(*(0x9D1B8C2C+0x18)) = 1  (codec = lossy)
```

**Patch id 34** — two `LDI:8` load-immediate changes, root cause, Class B:

| mem | file off (block 1) | orig | patch | effect |
|---|---|---|---|---|
| `0x235246` | `0x1F5246` | `C0 20` | `C0 30` | `LDI:8 #0x02`→`#0x03` — `DAT_9d25d213` never 2 → mode always 2 → bit-setter fires |
| `0x3896BE` | `0x3496BE` | `C0 11` | `C0 21` | `LDI:8 #0x01`→`#0x02` — codec compression parameter always 2 (lossless) |

Value **3** chosen for `DAT_9d25d213` (not 1 or 0) because a scan of all 223 reader
sites shows 210 test `== 2`; 3 preserves the `!= 1` and `== 0` reader semantics and
only flips the 3 `!= 2` sites (one of which is the codec writer above, which is
desirable; the other two are a poll-timeout and a state check already reachable
in stock).

Build `D3200_0104_mod-LV64-NEF34.bin` MD5 `f0f2987c361365763eaa4b600255c2d9`:
all 75 sites verified, 0 unexpected bytes, CRCs `CF15`/`2C2F`, inverse round-trip
== stock `4aa15d2a…`. On the SD card. **Awaiting camera test.**

## 10. ROOT CAUSE v3 — emulator-proven gate (patch id 37)

The emulator (`tools/fr-harness/NefHarness3`) settled what static analysis could not.
It runs the real FR80 code from `decoded-d3200/b830104a.bin` and varies both gate
conditions. Result — `FUN_501c81f2` sets `0x9D264599` bit 3 **only** when all three hold:

| condition | source |
|---|---|
| `obj+0x0C == 2` | the mode (computed from `DAT_9d25d213`) |
| `obj+0x00 == 0x18` | the object's first field |
| `*(0x9D321598) == 1` | gate state (`SUB_00202fba` return) |

Stock firmware loses in **every** combination, including mode=2. That is why patches
33/34/35/36 all failed: they fixed the mode but never opened the gate.

**The gate `FUN_501cb714` (mem `0x20B714`)** returns its verdict through `LDI:8`
immediates — pure data:

```
0020B7E2  C014  LDI:8 #0x01,R4   ; return 1 (CLOSED)   <- path A
0020B842  C014  LDI:8 #0x01,R4   ; return 1 (CLOSED)   <- path B
0020B844  C004  LDI:8 #0x00,R4   ; return 0 (OPEN)     <- the only open path
```

**Patch id 37** changes the two CLOSED returns to OPEN, so the gate always admits
`FUN_501c81f2` to its bit-setting code. 7 changes, all `LDI:8` / bit-mask immediates
(Class B):

| mem | file off | orig → patch | effect |
|---|---|---|---|
| `0x20B7E2` | `0x1CB7E2` | `C014`→`C004` | gate path A returns OPEN |
| `0x20B842` | `0x1CB842` | `C014`→`C004` | gate path B returns OPEN |
| `0x208284` | `0x1C8284` | `8070`→`80F0` | mode-1 branch preserves bit 3 |
| `0x20829A` | `0x1C829A` | `8070`→`80F0` | else branch preserves bit 3 |
| `0x2082A8` | `0x1C82A8` | `C000`→`C020` | mode sticky at 2 |
| `0x235246` | `0x1F5246` | `C020`→`C030` | `DAT_9d25d213` never 2 → mode 2 |
| `0x3896BE` | `0x3496BE` | `C011`→`C021` | codec compression param = 2 |

**Pre-flash proof** (emulator on the patched image, gate conditions that block stock):

| image | mode | obj+0x00 | gate | result |
|---|---|---|---|---|
| STOCK | 2 | 0x1002 | 0 | bit3 clear |
| STOCK | 2 | 0x0 | 1 | bit3 clear |
| **PATCH37** | **2** | 0x1002 | 0 | **bit3 SET** |
| **PATCH37** | **2** | 0x0 | 1 | **bit3 SET** |
| **PATCH37** | **2** | 0x1002 | 1 | **bit3 SET** |

Build `D3200_0104_mod-LV64-NEF37.bin` MD5 `f1057c48328c3f12c78ff8e559ed8a68`:
80 sites verified, 0 unexpected bytes, CRCs `CF15`/`306D`, inverse round-trip == stock.
On the SD card.

## 11. Bottom line (superseded by section 14)

- **Proven:** lossless is `0x9D264599` bit 3, written only by `0x2081F0` when
  `obj+0x0C == 2`.
- **Proven:** id 9 works because it sets exactly that bit.
- **Proven:** the mode value is loaded as a literal (`LDI:8 #0x01` / `#x02`) in the
  decision function `0x20C3F4` and written to `obj+0x0C` via the indirect setter.
- **Patch id 33** (Class B data-only) rewrites that literal to 2 so the bit-setter
  fires. Build is clean; camera test later showed 741 distinct values (lossy).
  Ids 33-37 all camera-tested lossy. See section 14 for the route that works.

## 12. The capture-path copy (id 38, superseded)

`WipeHarness` proved the capture thunk `0x1B20FA` copies `0x1B` bytes
`0x9D2645A0 -> 0x9D264585`; `0x9D264599` sits at dest+0x14 and is therefore
overwritten from `0x9D2645B4`. If that source byte has bit 3 clear, any earlier
set of the bit is erased; if set, the copy propagates it.

The copy is run-once guarded (`BTSTH #0x8` on `0x9D2928A9` at `0x1B2100`, set at
`0x1B2126`). Because id 9 sets the bit at `0x1B2068` **before** this copy in the
thunk chain and id 9 still works on camera, the copy must already be skipped at
that point in practice. Id 38 (copy length `0x1B` -> `0x14` at mem `0x1B2110`)
was built and proven in `LosslessProof`, but it attacks a mechanism that is not
the active one.

`0x9D2645B4` has no direct ROM writer. The block `0x9D2645A0` (len `0x1B`) is
filled by the settings copier `0x20A518`, which walks the table at `0x356680`
(12-byte records `[id u32][addr u32][len u32]`) and `memcpy`s from a runtime
template pointer (`*(0x9D2FECE0)`, set via `0x202C42`). The template is RAM, not
a ROM default, so there is no one ROM byte to flip there.

## 13. The two actual consumers of the lossless bit (new)

Exhaustive scan of the firmware for bit tests (`BTSTL`/`BTSTH` #0x8 over 667
literal addresses + 659 computed ones) shows the low-byte bit 3 of
`0x9D264599` is read in exactly **two** places. (The `LSL2`/`LSR2` extraction
sites on this byte read bit 5 or bit 4, not bit 3; the byte is never copied
by code — no `LDUB`-then-`STB` — so no hidden copies are tested.)

| site | mem | what it does with the bit |
|---|---|---|
| 1 | `0x15F4CE` | writes codec **compression-type** halfword at stream+8: **3** if set (`LDI:8 #0x03`), **4** if clear (`LDI:8 #0x04`); writes 0 for non-NEF (`obj+0x374 != 3`) |
| 2 | `0x15F592` | copies the codec **config block** to the blob cursor: **0x2E** bytes from ROM `0x294DFE`/`0x294DD0` (lossless, mode word `0x4630`) if set; **0x270** bytes from ROM `0x294B60`/`0x2948F0` (lossy, mode word `0x4420`) if clear; then advances the cursor by `align4(len)` |

The four ROM tables tile `0x2948F0..0x294E2C` exactly (0x270 + 0x270 + 0x2E +
0x2E). The lossy blocks are JPEG-style (16-bit ramp values, 624 bytes); the
lossless blocks are a 46-byte codec config. Both sites live in the codec-descriptor
cluster (same function family as `FUN_5011f1f0`, the blob builder) and are
dispatched as object methods from the record table at `0x28AB10` (16-byte
records `[tag u32][param u32][0][code u32]`; site 1 is tag `0x930003`, site 2
tag `0x960007`). The method slots (`obj+0x0AB1C/0x0AB20/0x0AB24`) are invoked
from the image-pipeline module at `0x40DE00-0x416E80` (22 dispatch sites plus the
descriptor builder `0x416D98`), which is the module that drives the image engine
(its initializers install per-format method triples; site 1 additionally gates on
`obj+0x374 == 3` = NEF).

## 14. Patch id 39 - make the flag-clear path emit lossless (current)

Since the bit's only two consumers are these sites, patching the **values the
flag-clear branches emit** configures the codec lossless regardless of whether
the flag is ever set. This is the same consumer effect id 9 achieves by setting
the bit - id 9 is camera-proven 4078/4096 - so it predicts the same camera result.

6 changes, all value immediates (Class B):

| mem | file_off | change | effect |
|---|---|---|---|
| `0x15F4EA` | `0x11F4EA` | `C040`->`C030` | compression-type 4 -> 3 |
| `0x15F600` | `0x11F600` | LDI:32 imm `0x294B60`->`0x294DFE` | lossy->lossless table (bit2 clear) |
| `0x15F606` | `0x11F606` | LDI:20 imm `0x270`->`0x2E` | copy length (bit2 clear) |
| `0x15F614` | `0x11F614` | LDI:32 imm `0x2948F0`->`0x294DD0` | lossy->lossless table (bit2 set) |
| `0x15F61A` | `0x11F61A` | LDI:20 imm `0x270`->`0x2E` | copy length (bit2 set) |
| `0x15F636` | `0x11F636` | LDI:20 imm `0x270`->`0x2E` | committed size R9 |

No opcode, register, compare-immediate, branch or boot byte is touched: the
flag-clear branches are still taken, only the data they emit changes.

**Emulator equivalence proof** (`CodecHarness`, on the patched image with the
flag CLEAR vs stock with the flag SET):

- site 1: compression-type `3` in both; non-NEF (`obj+0x374=2`) writes `0` in both.
- site 2: byte-identical 0x2E block (`46 30 02 00 ...`), identical cursor
  advance `0x30`, both bit2 variants.
- **One documented delta:** the flag-clear path additionally stores
  `*(param+0x84)` at cursor+0x232 (mem `0x15F632`). That halfword is outside
  the committed 0x2E block, so nothing bounded by `R9=0x2E` can see it.

**Builds** (independent `verify-image.py`: CRCs OK, 0 unexpected bytes,
inverse-patch round-trip == stock `4aa15d2a...`):

- `D3200_0104_mod-LOSSLESS39.bin` (id 39 only) md5 `b2a11fa836bcec9f80101e0542f50104`
- `D3200_0104_mod-BITRATE64-LOSSLESS39.bin` (ids 24+39) md5 `8a360b3f1e9e5608e630f6081e86978d`

**Residual assumption:** the giant param blob (`FUN_5011f1f0`) embeds the
`0x1B` settings block including the flag byte at +0x14. If the image engine
hardware read bit 3 of that embedded byte, the flag itself would still need to
be set. Evidence against: the hardware config is selected by the compression-type
field and the config block (both self-describing, mode words `0x4630`/`0x4420`),
which are exactly what the two software consumers build.


## 15. Patch 39 camera failure and the THIRD consumer

Patch 39 was camera-tested (DSC_1516/1517): the JPEG thumbnails are fine but the
raw payload is corrupt (LibRaw "data corrupted"), raw-family `0xFC` heads. So
forcing only the two known consumers to lossless while the bit stayed clear made
the encoder inconsistent.

The missing consumer is in the encode-path function at mem `0x186370`: it reads
the bit through a **computed** address - `R8 = 0x9D264585` then `ADD #0x14` then
`BTSTL #0x8` at mem `0x1863EA` and `0x186412` - which the literal-address scan
had missed. The 0/1 result selects the encoder parameter tables at ROM
`0x295A80`/`0x295AD0` (multipliers 0x28 / 0xF0). So the bit has **three**
consumers, and all three must agree:

| # | mem | what it does with the bit |
|---|---|---|
| 1 | `0x15F4CE` | compression-type halfword 3 (set) / 4 (clear) |
| 2 | `0x15F592` | codec config block 0x2E lossless (set) / 0x270 lossy (clear) |
| 3 | `0x186370` | encoder parameter tables 0x295A80-family (set) / 0x295AA8-family (clear) |

## 16. Patch 40 - force all three consumers AND set the bit (current)

18 Class-B value immediates, no opcode/compare/branch/boot bytes:

- **(g)** mem `0x15F4EA` `C040`->`C030` and **(h)** mem `0x15F600/0x15F606/0x15F614/0x15F61A/0x15F636`
  (the lossless config block): consumers 1 and 2 emit lossless regardless of the bit.
- **(i)** mem `0x1863F0`/`0x186418` `C014`->`C004`: consumer 3 always takes the
  bit-SET table selection (the `BTSTL` yields R4=0 when set; forcing the
  clear-path's `LDI:8 #0x01` to `#0x00` makes both paths yield 0).
- **(a)-(f)** additionally set the bit itself: the gate always writes mode 2
  (`0x20B770/0x20B7C6/0x20B826` `C018`->`C028`), the gate returns OPEN so the
  handler proceeds (`0x20B7E2/0x20B842` `C014`->`C004`), a mode 0/1 run preserves
  bit 3 (`0x208284/0x20829A` `BANDL #0x7`->`#0xF`), the handler leaves mode 2
  (`0x2082A8` `C000`->`C020`), the capture copy stops before the flag byte
  (`0x1B2110` `C1BD`->`C14D`), and `DAT_9d25d213` is never 2 (`0x235246`).

**Emulator proof on the patched image (flag CLEAR = worst case):**
site 2 writes the lossless block byte-identical to stock-with-bit-set
(`46 30 02 00 ...`, len 0x20, cursor +0x30), the selector at `0x186776` picks
the LOSSLESS init `0x18679E`, and the init completes with return 1. The only
difference from stock-with-bit-set is one halfword at block+0x232 (the lossy
tail's `STH`), outside the committed 0x2E block.

**Emulator proof of the bit itself:** the handler sets `0x9D264599` bit 3 in all
tested configurations (3 of 4 on the first invocation; the 4th - gate already
open, no mode write - on the second, because the tail leaves mode 2 behind),
and the shortened capture copy never erases it.

Prediction: the encoder receives byte-identical configuration to camera-proven
id 9 -> lossless NEF (~4078/4096 distinct 12-bit values).

Build `D3200_0104_mod-LOSSLESS40.bin` md5 `dda96657ca30e651cd77677b1a7c5afd`:
18 sites verified, 0 unexpected bytes, inverse-patch round-trip == stock.

## 17. Camera result - LOSSLESS ACHIEVED

`DSC_1518.NEF` taken on the patch 40 build (2026-12-24 10:54):

| metric | DSC_1518 (patch 40) | lossless refs | lossy refs |
|---|---|---|---|
| decodes | yes | yes | yes |
| distinct 12-bit values | **3360** | 4078 / 4096 | 769 (ceiling) |
| value range | 0..3424 | 0..4077 / 0..4095 | 0..4095 (sparse) |
| consecutive gaps == 1 | **99%** | 100% | 15% |
| median gap | **1** | 1 | 5 |
| file size | 25.7 MB | 20.6-22.7 MB | 16.6-21.8 MB |

The lower distinct count vs the refs is scene range, not precision: the shot tops
out at 3424 (no highlights near saturation) while the refs reached 4077/4095.
With 3360 values filling 0..3424 at 99% gap==1 the capture is full 12-bit
precision - the lossless signature. The lossy signature is a 769-value ceiling
with regular 5-11 gaps (quantization), completely absent here.

**Verdict: lossless NEF achieved with a data-only patch (id 40).**

### Follow-up shots (same build)

| file | distinct | max | gaps==1 | verdict |
|---|---|---|---|---|
| DSC_1521.NEF | 4004 | 4003 | 100% | lossless |
| DSC_1522.NEF | **4096** | 4095 | **100%** | lossless - every 12-bit code present |

DSC_1522 reaches the theoretical maximum (4096/4096 values, unbroken) - the same
signature as the best lossless reference (DSC_1478). Confirms the earlier 3360
count was scene range only.


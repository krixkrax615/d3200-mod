# Parent's independent codec pitch-mask proof (2026-12-27)

Supplementary to the five agent studies for `docs/WIDER-STUDY.md`. Harness:
`%USERPROFILE%\AppData\Local\Temp\opencode\wider-study\parent\PitchProof.java`.

STRICT RULE: `[code]` = disassembly/bytes, `[emulator]` = harness run,
`[camera]` = quoted camera observation, `[doc claim]` = quoted project note,
`[unknown]` with a settling trace otherwise. No guesses, assumptions or
predictions as answers. No firmware build, SD, flash, USB, commit or push.

## 1. The mask is in software `[code]`

`[code]` `0x8A974` setter in `d3200-b1-full.asm`:

```
0008A974  9F80 5001 410C LDI:32  #0x5001410C,R0
0008A97A  0501           LDUH    @R0,R1          ; 0x5001410C
0008A97C  9F82 FFFF F800 LDI:32  #0xFFFFF800,R2
0008A982  8221           AND     R2,R1           ; clear low 11 bits
0008A984  9B02 07FF      LDI:20  #0x007FF,R2
0008A988  8224           AND     R2,R4           ; mask the argument
0008A98A  9241           OR      R4,R1
0008A98C  9F20           RET:D
0008A98E  1501           STH     R1,@R0          ; 0x5001410C
```

`[code]` `0x8A990` getter:

```
0008A990  9F8C 5001 410C LDI:32  #0x5001410C,R12
0008A996  05C4           LDUH    @R12,R4
0008A998  9B00 07FF      LDI:20  #0x007FF,R0
0008A99C  9F20           RET:D
0008A99E  8204           AND     R0,R4
```

`[code]` Mask immediate byte offsets (mem − `0x40000` = file offset):
`0x8A97E`–`0x8A981` = `FF FF F8 00` (`LDI:32 #0xFFFFF800,R2`),
`0x8A986`–`0x8A987` = `07 FF`, `0x8A99A`–`0x8A99B` = `07 FF`.
`[code]` These are `LDI:32`/`LDI:20` **instruction immediates** (Class B by
the project's convention): opcode, register nibbles and control flow unchanged.
`[code]` Whether the **hardware** field at `0x5001410C` is only 11 bits is
`[unknown]`: no SoC/codec register manual is available; settle with that manual
or a camera register read (ask before any USB read; not performed).

## 2. Callers and other masked pitch/stride paths `[code]`

`[code]` 19 `LDI:32 #0x0008A974,R12` + `CALL @R12` sites in
`0x88340`–`0x88BFE`; the `R4` immediates immediately before them are `0x780`
(1920), `0x500` (1280), `0x280` (640) — the stock video widths. `[code]` So the
largest value the firmware ever writes through this setter is `0x780` = 1920,
and the software field can hold `0x7FF` = 2047.

`[code]` There are **six** setter/getter pairs with the same
`0xFFFFF800`/`0x7FF` masking pattern in the codec accessor area:

| setter | register | getter | clear-mask / arg-mask / getter-mask immediates (mem) |
|---|---|---|---|
| `0x8A974` | `0x5001410C` | `0x8A990` | `0x8A97E`, `0x8A986`, `0x8A99A` |
| `0x8A9DC` | `0x5001411C` | `0x8A9F8` | `0x8A9E6`, `0x8A9EE`, `0x8AA02` |
| `0x8AA30` | `0x50014128` | `0x8AA4C` | `0x8AA3A`, `0x8AA42`, `0x8AA56` |
| `0x8AC6E` | `0x5001490C` | `0x8AC8A` | `0x8AC78`, `0x8AC80`, `0x8AC94` |
| `0x8ACD6` | `0x5001491C` | `0x8ACF2` | `0x8ACE0`, `0x8ACE8`, `0x8ACFC` |
| `0x8AD2A` | `0x50014928` | `0x8AD46` | `0x8AD34`, `0x8AD3C`, `0x8AD50` |

`[code]` Census of `0x7FF` `LDI:20` immediates in `0x88000`–`0x8B000`:
`0x8A984`, `0x8A998`, `0x8A9EC`, `0x8AA00`, `0x8AA40`, `0x8AA54`, `0x8AC7E`,
`0x8AC92`, `0x8ACE6`, `0x8ACFA`, `0x8AD3A`, `0x8AD4E` (12 getter/setter mask
sites), plus the six `0xFFFFF800`-style clear masks. `[code]` So there ARE
other 11-bit masked stride/pitch fields; a 12-bit widening would need all
relevant pairs changed, not just `0x8A974`. Which of these actually bound the
recorded width is `[unknown]` — settle with a consumer census of all six
registers and emulator/camera tests. `0x8A990`'s getter has 0 static
`LDI:32 #0x0008A990` immediate references (computed call not excluded).

## 3. Emulator proof `[emulator]` (stock control first)

`PitchProof.java`: `DebuggableMemory(false)`, image loaded at `0x40000`,
synthetic `REG=0x5001410C` halfword, `SP=0x9D390000`, `RP=STOP=0x9D380020`,
`R4` = pitch argument, `PC=0x8A974` (setter) or `0x8A990` (getter),
`BreakPointCondition(STOP)`, 100-tick limit. No kernel, DMA, external
interrupts, real flash/SD, codec hardware, I/O-port model or camera. Runs on
the decoded stock image AND the `PLAY6B-main-program.bin` base (patches
100/101/102).

| argument | stock setter result `reg` (initial `0x1234`) | PLAY6B | widened-mask variant (12-bit) |
|---|---|---|---|
| `0x780` (1920) | `0x1780` | `0x1780` | `0x1780` |
| `0x7C0` (1984) | `0x17C0` | `0x17C0` | — |
| `0x800` (2048) | `0x1000` (wraps to 0) | `0x1000` | `0x1800` |
| `0x8C0` (2240) | `0x10C0` (`0xC0`) | `0x10C0` | `0x18C0` |
| `0xA00` (2560) | `0x1200` (`0x200`) | `0x1200` | `0x1A00` |
| `0xFFF` (4095) | `0x17FF` (`0x7FF`) | `0x17FF` | `0x1FFF` |

`[emulator]` Getter with initial `0x1ABC`: stock and PLAY6B return `R4=0x2BC`;
widened-mask variant returns `0xABC`. All runs stop at `STOP` (no exception or
tick limit). `[emulator]` Stock and PLAY6B bytes behave identically, so patches
100/101/102 do not change this accessor.

`[emulator]` The widening was done **in emulator RAM only** by replacing three
immediates: `0x8A97E` = `0xFFFFF000`, `0x8A986` = `0x0FFF`, `0x8A99A` =
`0x0FFF` (`LDI:32 #0xFFFFF000,R2`, `LDI:20 #0x0FFF,R2`,
`LDI:20 #0x0FFF,R0`). No firmware file was written.

## 4. Conclusion and `[unknown]`s

`[code]`+`[emulator]` The "2048 or more cannot be set" limit is a **software**
limit at `0x8A974` (and five sibling accessors), removable by widening the
`LDI` immediates; it is not proven to be the hardware field width. `[unknown]`
whether the codec hardware accepts ≥2048 pitch, whether the sibling registers
must also be widened, and whether the rest of the pipeline (`0x35C700` output
table, encoder `0xAD332`, MOV writer, frame buffers, in-camera playback) has
its own width limits — settle with the SoC/codec manual, a full consumer
census, and camera tests (flash risk; not performed). `[emulator]` results are
facts about bytes under synthetic state, NOT camera behaviour.

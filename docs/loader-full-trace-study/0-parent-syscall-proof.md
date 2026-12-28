# Parent's independent kernel syscall-dispatcher proof (2026-12-27)

Supplementary to the six agent studies; produced by the parent at Claude Code's
request ("have me also run a kernel-code syscall dispatcher emulator harness
independently"). Strict rule: prove by disassembly or emulator, else `[unknown]`
plus what would settle it. Computed calls are not proof of absence. No USB, SD
card, build, flash, commit or push; harness only in
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\parent-syscall\`
(`SyscallDispatchProof.java`, `kernel.asm`, `kernel.dfr.txt`, `.class`).

## 0. What was loaded and stubbed

`[code]` `resident.bin` (131,072 B, `file_offset = mem - 0xE0000`) contains the
kernel-code copy block at file `0xD34`–`0x2024` (0x12F0 B), copied by the resident
loader to run address `0x800800E0` (`0xE0BA4`–`0xE0BC6` in `resident.asm`); the
vector table at `0x1FC00` (`0xFFC00`–`0xFFFFF`, 0x400 B) copied to `0x8008C200`;
and the 0x38-byte pointer table at `0xC1C` (`0xE0C1C`–`0xE0C54`) copied to
`0x80200000`. A run-address disassembly was produced with the project's `Dfr`
(`-i 0x800800E0-0x800813D0=0xD34`, `-m ...=CODE`, `-waddress`, `-whexcode`) →
`kernel.asm` (2,295 lines) in the same temp folder.

`[emulator]` Harness state: `DebuggableMemory(false)` = plain RAM; 64 KB-aligned
pages mapped at `0x80070000` (0x40000), `0x80200000`, `0x9D380000`,
`0x9D390000`, `0x00000000`; the three real byte blocks copied in; a **synthetic**
`INT #0x40` (`1F 40`) placed at `0x9D380100`, `BRA self` at `0x9D380102`;
`SP=SSP=0x9D390000`, `RP=STOP=0x9D380020`, `TBR=0x8008C200`, `R12` seeded with
the syscall value. `FrCPUState`, `Platform`, `MasterClock`, `FrEmulator`,
`FrInterruptController` from the project's emulator. No kernel implementation, no
tasks, no DMA, no external interrupts, no I/O-port model, no real flash/SD, no
camera. Nothing outside the copied bytes and those synthetic words/seeds was
provided. `INT #0x40` was executed by the emulator's own
`FrInterruptController.processInterrupt` (`TBR + 0x3FC - imm*4`).

## 1. The dispatcher, proven from our bytes `[code]`

`[code]` Vector word for INT #0x40 at ROM `0x1FEFC` (= run `0x8008C4FC`) is
`0x80080264` (decoded from `resident.bin`; matches `AgentC_VectorFetch`'s
`INT#64 → 0x80080264`). The dispatcher at `0x80080264`–`0x800802DE`:

```
0x80080264  ST R14,@-R15 ; 0x80080266 ST RP,@-R15
0x80080268  LDI:32 #0x800800E0,R14 ; 0x8008026E CALL @R14   (RET stub)
0x80080270-0x80080284  stack/PS manipulation, STILM #0x1E, LSL/LSR #1,R12
0x80080286  ORCCR #0x10 ; 0x80080288-0x80080290 save MDH/MDL/RP/R8-R14/R0-R7
0x80080292  LDI:20 #0x00440,R14 ; 0x80080296 LDI:8 #0x1E,R13
0x80080298  STB R13,@(R14,0x2F)      ; writes 0x1E to 0x0046F
0x800802A0  LSL #1,R12                ; R12 = 2 * signed syscall number
0x800802A2  LDI:32 #0x8008025C,R13    ; table base
0x800802A8  LDUH @(R13,R12),R12       ; u16 offset from base
0x800802AA  EXTSH R12 ; 0x800802AC ADD R13,R12 ; 0x800802AE CALL @R12
0x800802B2  LDI:32 #0x800800E4,R11 ; 0x800802B8 CALL @R11 (RET stub)
0x800802BA  EXTSB R12 ; restore registers
0x800802C6-0x800802D4  conditional write 0x10 to 0x0046F
0x800802DE  RETI
```

`[code]` So: `handler = 0x8008025C + sign_extend16(*(u16)(0x8008025C + 2*R12))`,
where `R12` is the signed syscall number. For `R12` = −176…−1 the halfwords come
from the table at `0x800800FC`–`0x8008025B` (176 × u16 = 0x160 B), which the
D5100 hint file marks `-m 0x800800FC-0x8008025B=DATA:W`. Decoding our bytes gives
**27 distinct targets**: two `RET:D` stubs (`0x8008025C` ×91 entries,
`0x80080260` ×60) and **25 real handlers**, each used by exactly one entry:
`0x800809CC, 0x800809EA, 0x80080A08, 0x80080AAC, 0x80080AE2, 0x80080B66,
0x80080BDC, 0x80080C5A, 0x80080CB4, 0x80080D52, 0x80080DC6, 0x80080DE6,
0x80080EBA, 0x80080EFC, 0x80080F3E, 0x80080F72, 0x80080FF8, 0x80081042,
0x800810DC, 0x80081104, 0x8008118C, 0x800811E4, 0x80081350, 0x80081364,
0x80081394`. Each is a real function boundary in `kernel.asm` (`ST RP,@-R15` or
similar). `[code]` Stub bodies: `0x8008025C RET:D` + `0x8008025E LDI:8 #0xEF,R12`;
`0x80080260 RET:D` + `0x80080262 LDI:8 #0xEC,R12`.

`[code]` Kernel startup at `0x800802EE` (the `JMP @R0` target of `0xE0BFA`) sets
`[0x8009577C]=0`, calls 12 setup routines `0x800803DA, 0x80080462, 0x80080470,
0x8008048A, 0x800804A8, 0x800804F0, 0x80080516, 0x8008053C, 0x80080562,
0x800805AE, 0x800805F4, 0x8008061A`, sets `[0x8009577C]=1`, then
`0x80080322 LDI:32 #0x000E0BFC,R12` / `0x80080328 CALL @R12` — a **call back into
resident ROM** `0xE0BFC`, which (`resident.asm 0xE0BFC-0xE0C1A`) writes `0x12`
to `0x00448`, does two `DMOVH` (`0x0493E`→`@0x048`, `0x1B`→`@0x04E`) and calls
`0x800819BA`, then sets `[0x8009577C]=2` at `0x8008032A`-`0x80080336` and branches
to `0x800803A6`. `[code]` The 0x38-byte table copied to `0x80200000` is 14
big-endian longwords: `0x8008BD28, 0x8008219A, 0x80082290, 0x80082332,
0x80082374, 0x8008245C` and eight zeros.

## 2. Syscall numbers actually used by the loader ramcode `[code]`

Census of all **89 `INT #0x40` sites** in `ramcode.asm`, using the immediate in
the preceding instructions (not a stale register value):

| syscall number | sites | R12 | table addr / raw | handler | D5100 hint name (hint only) |
|---|---|---|---|---|---|
| `0xD1` | 23 | −47 | `0x800801FE` / `0x0E80` | `0x800810DC` | `sys_clr_flg` |
| `0xD0` | 20 | −48 | `0x800801FC` / `0x0DE6` | `0x80081042` | `sys_set_flg` |
| `0xAB` | 16 | −85 | `0x800801B2` / `0x07AC` | `0x80080A08` | `sys_dly_tsk` |
| `0xD2` | 5 | −46 | `0x80080200` / `0x0EA8` | `0x80081104` | `sys_wai_flg` |
| `0xE7` | 4 | −25 | `0x8008022A` / `0x0A58` | `0x80080CB4` | `sys_ter_tsk` |
| `0xE9` | 3 | −23 | `0x8008022E` / `0x0980` | `0x80080BDC` | `sys_sta_tsk` |
| `0xCB` | 3 | −53 | `0x800801F2` / `0x0CA0` | `0x80080EFC` | `sys_wai_sem` |
| `0xC9` | 3 | −55 | `0x800801EE` / `0x0C5E` | `0x80080EBA` | `sys_sig_sem` |
| `0xAD` | 1 | −83 | `0x800801B6` / `0x0770` | `0x800809CC` | `sys_set_tim` |
| `0xFFFFFF56` via `LDI:32` | 11 | −170 | `0x80080108` / `0x0F88` | `0x800811E4` | `sys_twai_flg` |

`[code]` 78 sites use `LDI:8 #num,R12; EXTSB R12; INT #0x40`; the other 11 use
`LDI:32 #0xFFFFFF56,R12; INT #0x40` directly (e.g. `0x80082B5C`/`0x80082B62`),
no `EXTSB`. **Correction to my own earlier census:** tracking "the last
`LDI:8 ...,R12` before each INT" produced two false syscall numbers `0x2C` and
`0x34`; those are SD-host register offsets (`LDI:8 #0x2C,R12; ADD R12,R4` etc.,
e.g. `0x80083780`, `0x8008492E`), not syscall numbers. `0x56` as an `LDI:8`
immediate is +86 (positive), not −170; only the `LDI:32 #0xFFFFFF56` form is the
real syscall. `[code]` These three values (`0x2C`, `0x34`, `0x56` as `LDI:8`)
resolve to non-function addresses (`0x80078264`, `0x8008096A`, `0x8007D362`),
which is consistent with them not being real syscalls; `[unknown]` whether any
such site is reachable as an INT (would settle with control-flow reconstruction
of those exact sites).

## 3. Emulator results `[emulator]`

Harness `SyscallDispatchProof` (recompiled and re-run; `java`/`javac` on PATH,
classpath = temp dir + `batch_build/classes` + `NikonEmulator.jar` +
`commons-io-2.1.jar` + `commons-lang3-3.1.jar`). For each case the synthetic
`INT #0x40` at `0x9D380100` set PC to `0x80080264`; the real dispatcher ran
through `0x800802A0, 0x800802A2, 0x800802A8, 0x800802AA, 0x800802AC,
0x800802AE` and stopped with `STOP_BEFORE_HANDLER` at the handler's first
instruction, i.e. **no syscall handler was executed**. Results:

| case | final PC / stop reason | R12 at stop | SP |
|---|---|---|---|
| all 10 used syscall numbers above | their handler address / `STOP_BEFORE_HANDLER` | handler address | `0x9D38FFB0` |
| `0x90` (unsupported) | `RETI_RETURNED` at `0x9D380102` | `0xFFFFFFEF` | `0x9D390000` |
| `0xFE`, `0xFF` (reserved) | `RETI_RETURNED` | `0xFFFFFFEC` | `0x9D390000` |
| `0x50` (positive, out of table) | `STOP_BEFORE_HANDLER 0x8007D2CA` | `0x8007D2CA` | `0x9D38FFB0` |

`[emulator]` Executed PC traces include the real `CALL @R14` to `0x800800E0` and
`CALL @R11` to `0x800800E4` (both `RET` stubs), the write to `0x0046F`, and the
`RETI` at `0x800802DE`; for the stub cases the traces show the delay-slot
`0x8008025E`/`0x80080262` and the post-handler path `0x800802B0`–`0x800802DE`.
`[emulator]` These are facts about the stock bytes under synthetic state, not
camera behaviour. The emulator has no kernel (µITRON tasks/events), no DMA, no
external interrupts, no real flash/SD, no I/O-port model and no kernel boot; the
`INT` was a synthetic instruction placed in RAM.

## 4. Relevance and limits

- `[code]`+`[emulator]` The loader kernel uses the same syscall-table layout as
  the main firmware's INT #0x40 API (`docs/KERNEL-MAP.md` §2), but with its own
  base `0x8008025C` and table `0x800800FC`–`0x8008025B`; 25 real handlers.
- `[code]` The 25 handler addresses resolved from our bytes coincide with the
  D5100 symbol addresses in `bootflashD5100.dfr.txt` (e.g. `0x800810DC=sys_clr_flg`,
  `0x80080CB4=sys_ter_tsk`, `0x80080EBA=sys_sig_sem`). `[unknown]` Whether the
  kernel-code bytes are **byte-identical** to the D5100 boot-flash kernel: no
  D5100 boot-flash image is present in the repo (only
  `firmware/extracted-d5100/D5100Update/D5100_0102.bin`, an official update
  container); settling it requires that image or a decoded copy.
- `[code]` None of the 27 dispatch-table targets is a flash routine
  (`0x80081C04`, `0x80081C5E`, `0x80081D46`, `0x80081D96`, `0x80081E46`,
  `0x80081E60`), a card-task routine (`0x8008158A`, `0x8008173C`), `0xE0000`,
  `0x8008C200` or `0x800813D0`. `[code]` The 89 `INT #0x40` sites in ramcode use
  only the 10 syscall numbers in §2, whose names in the D5100 hint list
  (hint only) are task/flag/semaphore/timer operations. `[unknown]` Whether a
  computed call inside any of the 25 handlers reaches the loader's flash
  routines or jump-to-main trampoline; what would settle it: a full
  kernel-capable emulator run with watchpoints on `CALL @Rn`/`JMP @Rn`, or
  control-flow reconstruction of the 25 handlers.
- `[unknown]` The physical meaning of the `0x0046F`/`0x00448`/`0x048`/`0x04E`
  writes and the `0x8009577C` state word (0→1→2); settle with the SoC register
  manual, a D3200 peripheral model, or runtime observation.
- `[unknown]` Whether `0xE0BFC` (kernel startup's call back into resident ROM)
  constitutes an additional entry into resident code; its body is proven above,
  but whether any path calls it other than `0x80080328` was not established here
  (computed calls not excluded); settle with a static call-graph census of
  `0xE0BFC` plus a kernel-capable emulator run.

# Closing the REALOS scheduler gap (2026-12-27)

Follow-up to `docs/RECOVERY-HOOK-DESIGN.md`: the one `[unknown]` in the
button-low chain was the switch from the idle task `0x800803D8` to the autorun
task `0x800813D0`. This note proves that switch with the project's own FR
emulator using REAL kernel code, and extends the chain to the card task and the
first erase call.

STRICT RULE: prove by disassembly (`[code]`) or emulator (`[emulator]`),
otherwise `[unknown]` plus what would settle it. No firmware build, SD card,
flash, USB, commit or push. Harness only at
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\parent-hook\SchedulerGapProof.java`.

## 1. The dispatch mechanism, from our bytes `[code]`

- `[code]` Vector word for INT#63 at `TBR+0x3FC-63*4 = 0x8008C500` is
  `0x80080820` (copied from ROM `0xFFC00` vector table; confirmed by
  `AgentC_VectorFetch` and by reading `resident.bin`). `0x80080820` is the
  kernel dispatcher (software-interrupt handler), body
  `0x80080820`–`0x800809A4`.
- `[code]` Dispatch request sites: `0x80080E56` (ready-queue insert) ends with
  `0x80080E7E LDI:8 #1,R13`, `0x80080E80 DMOVB R13,@0x44`,
  `0x80080E82 DMOVB @0x44,R13`, `0x80080E84 RET:D`. All seven `DMOVB R13,@0x44`
  (`1A44`) sites in the kernel-code copy block: `0x8008099A` (R13=0, clear),
  `0x800809BE` (R13=0, clear), `0x80080C1E`, `0x80080C70`, `0x80080CFC`,
  `0x80080E80`, `0x80080EB2`.
- `[code]` Pending flag `[0x80095650]`: set by `0x8008109E BORH #0x1,@R8`
  (`0x80081098 LDI:32 #0x80095650,R8`) and `0x80080C6C STH R5,@R4`
  (`0x80080C62 LDI:32 #0x80095650,R4`); cleared/consumed by `0x8008082E
  XCHB @R12,R13` (R13=0), with `0x80080832 BEQ 0x80080906` jumping straight
  to the common ready-task tail when pending = 0.
- `[code]` Dispatcher tail: `0x80080906 LDI:32 #0x80095524,R12` (ready bitmap),
  `0x8008090E SRCH1 R13`, `0x80080914 LD @(R13,R12),R13` → next TCB;
  `0x8008093E`–`0x8008094E` save the current context;
  `0x80080954 ST R15,@(R14,0x18)` (save SP into current TCB);
  `0x80080964 MOV R13,R14`; `0x80080966 LD @(R14,0x18),R15` (restore next
  task's SP); `0x8008098E ST R13,@R12` (pCurrentTCB =
  `[0x80095520]`); `0x800809A4 RETI`.
- `[code]` Task table (kernel tables copied to `0x80080000`): autorun task
  `0x800813D0` / stack `0x80202508` / TCB `0x8009565C`; idle task `0x800803D8` /
  TCB `0x800956E0`. `[emulator]` Agent E's `kernelstart` harness dumped
  `0x80202508` initialized with PC `0x800813D0`, PS `0x001F0030`,
  RP `0x800800F4`; ready bitmap `[0x80095524] = 0x20000000`.

`[unknown]` The **hardware mapping** of `DMOVB R13,@0x44` to an interrupt
number: the FR built-in register at direct address `0x44` is unmodelled by the
emulator, and no SoC manual is available. What would settle it: the FR/Expeed
interrupt-controller register manual, or hardware observation. The model below
uses INT#63 because its vector word is proven to point at the real dispatcher
`0x80080820`; **no claim is made that hardware maps 0x44 to INT#63**.

## 2. The synthetic model (exactly what is added)

`[emulator]` `SchedulerGapProof.java` loads real `resident.bin` at `0xE0000`,
real decoded-image first `0x10000` bytes at `0x40000`, the 44 proposed hook
bytes at `0xD5C00`, `[0xDFFFC] = 0xD5C00`, port `0x50000119 = 0x24` (button
held), `0x50000219 = 0xF8`, `0x50000102 = 0`, and the 12 hardware-status poll
registers seeded `0x8000` (same as `RecoveryHookProof`). CPU: `SP=SSP=
0x80095B80`, `RP=0x9D380020`, `TBR=0xFFC00`, `PC=0xE0000`. Plain
`DebuggableMemory(false)`, no kernel implementation, no DMA, no external
interrupts, no real flash/SD, no I/O-port model, no camera.

**The only interrupt model:** once `StartTaskScheduling` (`0x800803A6`) has been
reached and the CPU is at the idle loop `0x800803D8`, call the project's own
`FrInterruptController.processInterrupt(63, pc, ctx)` **once**. That pushes PS
and the idle PC onto SSP and sets PC from the REAL vector word
`0x8008C500 = 0x80080820`. Everything after that is real kernel/ramcode bytes.

**Phase 2 (card-task continuation)** `[emulator]`, installed when PC reaches
`0x8008146A`: agent A's 13 documented stubs (`LDI:32 #0,R4` + `RET` at
`0x80081E7C, 0x80082026, 0x800895C0, 0x8008B3AA, 0x8008B48C, 0x8008963A,
0x800820A4, 0x80089198, 0x800893E4, 0x8008955C, 0x800889F4, 0x80088AFE,
0x80088BAA`); synthetic FAT state `"R8301234.BIN\0"` at `0x8020003C`, file size
`0xC80000` at `0x80200050`; `0x80088AFE` stub also writes `bytesRead=0xC80000`
to `[R7]`; INT#64 vector word `0x8008C4FC` redirected to a `RETI` stub at
`0x8008C700` (the INT#63 vector at `0x8008C500` is left intact). Stop-before:
`0x80081C04` (first erase-range call).

## 3. Result `[emulator]`

```
IDLE inject at tick 53239: pending[0x80095650]=0x00 pCurrentTCB=0x800956E0
                           bitmap=0x20000000 SSP=0x80095B80 SP=0x80095BE0
reason=REACHED_CARD_TASK 0x8008146A (phase2 started)
phase2: STOP_BEFORE_FIRST_ERASE 0x80081C04 startedAtTick=54418
```

Full milestone chain (tick):

| PC | tick | meaning |
|---|---|---|
| `0xD5C00` | 340 | hook entered (button bit 7 low) |
| `0xE02A0` | 360 | resident "stay" path |
| `0xE0BFA` | 46894 | copy blocks done, `JMP @R0` |
| `0x800802EE` | 46897 | kernel startup |
| `0x800803A6` | 53199 | `StartTaskScheduling` |
| `0x800803D8` | 53239 | idle loop; **synthetic INT#63 injected** |
| `0x80080820` | 53240 | real dispatcher entry |
| `0x800813D0` | 53376 | **autorun task entered** |
| `0x8008146A` | 54418 | **card task reached** |
| `0x80081C04` | — | stopped before first erase call (no erase/write executed) |

`[emulator]` Key dispatcher PCs with registers (proof that the switch is done
by real kernel code, not by the harness):

| PC | tick | R13 | R14 | R15 | what it is |
|---|---|---|---|---|---|
| `0x80080820` | 53240 | 0 | 0 | 80095B78 | dispatcher entry (`processInterrupt` pushed context) |
| `0x80080906` | 53257 | 0 | 0 | 80095BD4 | common tail (pending flag = 0 → BEQ taken) |
| `0x8008090E` | 53262 | 20000000 | 0 | 80095BD4 | `SRCH1` on ready bitmap |
| `0x80080916` | 53266 | 8009565C | 0 | 80095BD4 | next TCB = autorun task |
| `0x80080954` | 53314 | 8009565C | 800956E0 | 80095B90 | save idle SP into idle TCB |
| `0x80080966` | 53326 | 8009565C | 8009565C | 80095B90 | restore autorun SP |
| `0x8008098E` | 53357 | 8009565C | 8009565C | 8020254C | pCurrentTCB switched |
| `0x800809A4` | 53375 | 0 | 0 | 80095B78 | `RETI` |
| `0x800813D0` | 53376 | 0 | 0 | 80202558 | autorun task, on its own stack |
| `0x8008146A` | 54418 | 4 | 8020254C | 8020254C | card task |

`[emulator]` 80 distinct PCs were executed in the dispatcher window
(53239–53376). Final state: kernel phase `[0x8009577C] = 2`, pCurrentTCB
`[0x80095520] = 0x8009565C`, ready bitmap `[0x80095524] = 0x80000000`,
INT#63 vector `0x8008C500 = 0x80080820` (real, untouched).

## 4. Control runs (why the model is the way it is) `[emulator]`

- **No injection** (`RecoveryHookProof` mode `HOOK button-low`): chain reaches
  `0x800803A6` (53199) and then stays in the idle loop `0x800803D8` → LIMIT.
  The emulator has no external/software interrupts, so nothing starts the
  autorun task.
- **INT#24 (timer) injected at idle** (same harness): ISR `0x80087D68` →
  `UpdateClock_ms` `0x80080640` → `RETI`, returns to idle loop; no switch.
- **INT#63 injected at every `DMOVB @0x44` during kernel init** (first version
  of `SchedulerGapProof`): an injection at tick 52423 (from `0x80080E80`)
  enters the dispatcher *before* scheduling is live, and the emulator ends with
  an unmapped-PC exception `0x1F0000`. `[emulator]` This is why the model
  restricts the synthetic interrupt to "after `StartTaskScheduling`".

## 5. What this settles and what remains `[unknown]`

**Settled** `[emulator]`: the button-low chain reaches the loader card task
through the **real** kernel dispatcher (`0x80080820`) and the real task table,
with only the interrupt request being synthetic; with the 13 documented card
stubs it stops before the first erase call. This closes the gap listed in
`docs/RECOVERY-HOOK-DESIGN.md` §1.1/§3/§5 and `docs/LOADER-FULL-TRACE.md` §10.
`[code]`+`[emulator]` The switch uses `SRCH1` on `[0x80095524]`, TCB
`0x8009565C`, save/restore via `TCB+0x18`, and `RETI` — no harness shortcut.

`[unknown]` with settling traces:
- The hardware mapping of `DMOVB R13,@0x44` → interrupt number, and the exact
  moment the real hardware fires the dispatch interrupt (SoC manual, interrupt
  model, or camera observation — none performed).
- Whether the REALOS scheduler would choose the same task on real hardware at
  that moment; the emulator run models only one dispatch request. Settle with a
  kernel-capable emulator including the interrupt controller/timer and a camera
  test (flash risk; not performed).
- Everything else in `docs/LOADER-FULL-TRACE.md` §10 (port semantics, real
  flash/SD, runtime data) remains unchanged.

`[emulator]` All results are facts about stock bytes plus the proposed hook
bytes under synthetic RAM, NOT camera behaviour. No firmware file was built,
and no erase/write routine was executed.

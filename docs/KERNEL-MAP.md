# D3200 Kernel Map — INT 0x40 API, Task Table, Video Limit
Extracted 2026-12-22 from D3200 firmware C 1.04 (`b830104a.bin`). All facts below are from
direct decoding of the binary/disassembly. Items marked [unverified] are inferences.

---

## 1. Instruction encodings (validated against Dfr's own disassembly)

| Mnemonic | Encoding | Example |
|---|---|---|
| `LDI:8 #imm8,Rn` | `0xC000 \| (imm8<<4) \| n` (16-bit BE) | `CD 0C` = `#0xD0,R12` |
| `LDI:20 #imm20,Rn` | `9B n h lo16` where imm = `h<<16 \| lo16`, n = reg | `9B 0D 08 02` = `#0x802,R13` |
| `LDI:32 #imm32,Rn` | `9F 8n` + imm32 BE | `9F 8C 00 04 0C B4` = `#0x40CB4,R12` |
| `INT #0x40` | `1F 40` | syscall gate |
| `EXTSB Rn` | `97 8n` | sign-extends R12 before INT |

## 2. INT 0x40 syscall architecture

- **Vector:** INT #0x40 → `0x00040CBC` (vector table at `0xDFC00`, entry `0xDFEFC`)
- **Dispatch:**
  ```
  R12 = sign_extend(imm8)        ; caller: LDI:8 #num,R12 ; EXTSB R12 ; INT #0x40
  R13 = 0x00040CB4
  entry = *(u16)(R13 + R12*2)    ; signed 16-bit offset
  handler = R13 + entry
  CALL handler
  ```
- **Syscall table:** `0x00040B54`–`0x00040CB3`, 176 × u16 signed offsets from base `0x40CB4`.
  Index = syscall_number − 176 (syscall numbers are **signed 8-bit: 0x50..0xFF = −176..−1**).
- **Stub entries** (return immediately with a status code in R12):
  - entry 0 → `0x40CB4`: `RET:D; LDI:8 #0xEF,R12` (status 0xEF)
  - entry 4 → `0x40CB8`: `RET:D; LDI:8 #0xEC,R12` (status 0xEC)
- **58 unique handlers** in the real set, clustered at `0x41532`–`0x42C58` (kernel service layer).

### Confirmed syscall semantics

| # | Handler | Calls | Semantics | Evidence |
|---|---|---|---|---|
| `0xD0` | `0x4209C` | 800 | **set_flg(id, pattern)** — `*(CB+8) \|= pattern`, then walks waiter list (TCB), tests `0x02` = ITRON `TWF_ANDW` | handler disassembly + arg shape `R4=flagID, R5=pattern` |
| `0xD1` | `0x42136` | 726 | **clr_flg(id, clr_mask)** — `*(CB+8) &= mask`; callers pass inverted masks (`0xFFEFFFFF` etc.) | handler disassembly |

### Hot syscalls, args observed (semantics [unverified] except 0xD0/0xD1)

| # | Calls | Handler | Typical args | Notes |
|---|---|---|---|---|
| `0xC9` | 210 | `0x41F14` | R4=IDs 0x33/0x1D/0x53 | candidate `wai_flg`/`pol_flg` |
| `0xE5` | 105 | `0x41CD0` | R4=0xA common | |
| `0xEC` | 66 | `0x41E40` | R5=0x43/0x44 | |
| `0xE9` | 78 | `0x41B1C` | R4=ID, R5=bitmask | flag-family |
| `0xE8` | 49 | `0x41E20` | R5=bitmask | flag-family |
| `0x96` | 90 | `0x421E6` | R6/R7/R8 incl. RAM ptrs | memory/object service |
| `0xEB` | 29 | `0x41B9A` | R4=0x3A, R5=0x20000000 | |
| `0xE2`/`0xE3` | 28/26 | `0x41C92`/`0x41CB4` | R0=0x5000010C (hw reg) | peripheral ops |

> **Correction 2026-12-26:** `0xC9` is not a flag wait: its handler `0x41F14` looks up the table at `0xD3CF4`, which is the semaphore table. Which semaphore operation it is was not checked here.

~2350 INT #0x40 call sites in total.

## 3. Kernel object tables (ITRON) — all decoded

Table format: `u16 max_id, u16 record_size`, then `max_id` records, IDs **1-based**.
Lookup fn at `0x41E94`: `rec = table+4 + (id−1)*record_size`.

| Table @ | max_id | rec_size | RAM CB base | Object type |
|---|---|---|---|---|
| `0x000D3468` | 77 | 28 | `0x68000A4C`+ | **Tasks (TCB templates)** |
| `0x000D3CF4` | 93 | 16 | `0x680017B4`+ | Semaphores [id] |
| `0x000D42C8` | 84 | 16 | `0x68001D84`+ | **Event flags** (confirmed via set_flg/clr_flg) |
| `0x000D480C` | 26 | 12 | `0x680022C4`+ | Mailboxes [id] |
| `0x000D4968` | 8 | 24 | `0x680024E0`+ | Mutexes [id] (record has prio-ceiling field `0x1C`, `0x24`) |

Event-flag CB (inferred layout): `+0` wait-queue head (TCB ptr), `+8` flag pattern (u32),
`+0x0E` on TCB = wait-type (u16, `0x02` = AND-wait), `+0x14` on TCB = wait pattern.

## 4. Task table — 77 tasks (the Lantern hook point)

Record layout (28 B): `[0] TCB RAM ptr  [1] (id<<16)|priority  [3] attrs (0x40000000)  [4] ENTRY PC  [5] stack base  [6] 0`

Full list (id, priority, entry):

| id | prio | entry | zone | id | prio | entry | zone |
|---|---|---|---|---|---|---|---|
| 1 | 28 | `0x15221E` | app | 40 | 13 | `0x240ECE` | app |
| 2 | 28 | `0x18ECEE` | app | 41 | 12 | `0x240F0E` | app |
| 3 | 20 | `0x25239A` | app | 42 | 16 | `0x23F196` | app |
| 4 | 14 | `0x1A4CAA` | app | 43 | 14 | `0x18795C` | app |
| 5 | 19 | `0x1A0676` | app | 44 | 14 | `0x188102` | app |
| 6 | 18 | `0x1BB858` | app | 45 | 16 | `0x1B8DCC` | app |
| 7 | 22 | `0x1BCB62` | app | 46 | 16 | `0x1C2B68` | app (**RET dummy**) |
| 8 | 22 | `0x1BD0C2` | app | 47 | 18 | `0x242466` | app |
| 9 | 22 | `0x2431E8` | app | 48 | 16 | `0x1BD482` | app |
| 10 | 14 | `0x1A9E18` | app | 49 | 18 | `0x2427EA` | app |
| 11 | 14 | `0x1ABE74` | app | 50 | 20 | `0x112D52` | app |
| 12 | 14 | `0x1A77DA` | app | 51 | 20 | `0x116BDC` | app |
| 13 | 14 | `0x1A7184` | app | 52 | 20 | `0x10E334` | app |
| 14 | 14 | `0x1A51EA` | app | 53 | 20 | `0x18F5C4` | app |
| 15 | 14 | `0x1AC5A8` | app | 54 | 22 | `0x14EE08` | app |
| 16 | 14 | `0x1ACB30` | app | 55 | 24 | `0x3BA518` | app-2 |
| 17 | 14 | `0x1AD0B8` | app | 56 | 24 | `0x3F9BAA` | app-2 |
| 18 | 14 | `0x2359F6` | app | 57 | 24 | `0x18FC5C` | app |
| 19 | 14 | `0x235CAC` | app | 58 | 26 | `0x141208` | app |
| 20 | 14 | `0x1A3836` | app | 59 | 15 | `0x1B1E46` | app |
| 21 | 14 | `0x1A410E` | app | 60 | 30 | `0x14D1A8` | app |
| 22 | 31 | `0x17095E` | app | 61 | 30 | `0x14D208` | app |
| 23 | 18 | `0x18E72C` | app | 62 | 31 | `0x22F92C` | app |
| 24 | 11 | `0x13428A` | app | 63 | 18 | `0x632C0` | kernel |
| 25 | 11 | `0x1C73C8` | app | 64 | 18 | `0x6251E` | kernel |
| 26 | 10 | `0x131E52` | app | 65 | 16 | `0x692D8` | kernel |
| 27 | **1** | `0x100108` | app (highest prio) | 66 | 14 | `0x69320` | kernel |
| 28 | 4 | `0x1230A2` | app | 67 | 14 | `0x69290` | kernel |
| 29 | 6 | `0x126E5A` | app | 68 | 28 | `0x6D982` | kernel |
| 30 | 10 | `0x232716` | app | 69 | 20 | `0x5FB7C` | kernel |
| 31 | 18 | `0x23202A` | app | 70 | 20 | `0x5E5EC` | kernel |
| 32 | 8 | `0x194D7C` | app | 71 | 16 | `0x5B9D2` | kernel |
| 33 | 10 | `0x127B9C` | app | 72 | 12 | `0x1B2064` | app (**RET dummy**) |
| 34 | 9 | `0x244006` | app | 73 | 10 | `0x1B2062` | app (**RET dummy**) |
| 35 | 8 | `0x1D48D0` | app | 74 | 16 | `0x22999C` | app |
| 36 | 12 | `0x22CA34` | app | 75 | 18 | `0x24D040` | app |
| 37 | 14 | `0x22B89E` | app | 76 | 13 | `0x24E19E` | app |
| 38 | 14 | `0x43824` | kernel-boot | 77 | 16 | `0x250086` | app |
| 39 | 14 | `0x186D44` | app | | | | |

Stack bases `0x9DA90B84`–`0x9DAF4F84` (0x400–0x2000 per task). Tasks 46/72/73 have `RET`
entries (dummy/placeholder tasks). **Task 72/73 entries sit 2–4 bytes before the NEF-setup
hook function at `0x1B2068`** (our lossless patch's hook point).

The NEF-setup function `0x1B2068` is called from exactly one place: wrapper at **`0x1B4812`**.

## 5. Video recording time limit — decoded

**Limit constant: `0x00124F80` = 1,200,000 ms = 20 minutes.**

Loaded at 5 sites (all in kernel region):
`0x640DC`, `0x640E6`, `0x6427C`, `0x6428C`, `0x653B4`.

The community's **disabled** D3200 1.01 patch "unlimited recording" (commented out in
`D3200.cs`) has 3 sites — **all three opcodes exist at the same addresses in 1.04**
(kernel region unchanged between 1.01 and 1.04):

| Site (mem) | Opcode | D5100 equivalent | Patch (from source) |
|---|---|---|---|
| `0x640E4` | `E4 03` (BC) | yes (`0xB4AD4`) | `E0 03` (BRA) |
| `0x64288` | `F4 05` (BN) | — | `F0 05` (BRA) |
| `0x6500A` | `E2 0B` (BEQ) | yes (`0xB55A8`) | `E0 0B` (BRA) |

Code at `0x640DC`: `LDI:32 #0x124F80,R0 ; CMP R0,R4 ; BC +3 ; LDI:32 #0x124F80,R4` —
a clamp against the 20-minute value; the branch tweaks force-skip the clamping paths.

**Caveat [verified fact]:** this patch is **commented out** in the community source for
D3200 (never released), while the D5100's 2-site version is "Released". The reason for
disabling is not documented in the source. Alternative design: extend the 5 immediates
of `0x124F80` to a larger limit instead of touching branches.

**Practical note:** at 64 Mbps (our bitrate patch) a FAT32 card hits the 4 GB file limit
at ≈ 8.5 minutes — before the 20-minute time limit binds. The time limit only matters at
lower bitrates (stock ~24 Mbps ≈ 22 min/4 GB).

**Draft build (2026-12-22):** `firmware/D3200_0104_mod-DRAFT-video-nolimit.bin`
(md5 `c284bf21dade252287d257f2cc90aab3`) — all 5 patch sets including the 3 branch
tweaks. Verified: 24/24 orig-byte sites, block CRCs valid, inverse round-trip reproduces
the stock MD5. **Status: EXPERIMENTAL — the 1.01 patch is disabled upstream for D3200
with no documented reason.** Not flashed; the working v2 build remains the installed
firmware. Also note: only 2 of the 3 sites are the ones the D5100 ships (site 2 has no
D5100 counterpart).

Also decoded earlier: **patch 8 (LiveView 15 min → 3 h)** = one constant at `0x27A352`:
`03 84` (900 s) → `2A 30` (10,800 s).

## 6. Event-flag usage map (set_flg/clr_flg per 64 KB region)

Notable flag IDs (full table in session logs):
- `0x1D` — global, used by nearly every region (51 sets in `0x130000`)
- `0x19`, `0x25`, `0x3E`, `0x2`, `0x45` — **`0x1B0000` region (NEF-setup, incl. our hook)**
- `0x3A/0x38/0x39` — kernel-internal (`0x50000`–`0x60000`)
- `0x45` — `0x210000` region (23 clears)
- `0x48/0x46/0x5C` — `0x230000` region
- `0xA` — `0x240000` region
- `0x25` — `0x370000`–`0x3D0000`

## 7. Syscall → kernel-object classification (from handler prologues)

Each handler's `LDI:32 #table,R14` reveals which object type it operates on:

| Table | Object | Syscalls | Evidence in prologue |
|---|---|---|---|
| `0xD3468` | **Tasks** | `0xE1`, `0xE7`, `0xE9` | `LDI:32 #0xD3468; CALL 0x41E94` (id lookup) |
| `0xD3CF4` | **Semaphores** | `0x95`, `0xC9`, `0xCC` | lookup + `LDUH @(R14,0x0E)` (count) |
| `0xD42C8` | **Event flags** | `0xD0`, `0xD1` | lookup + `OR/AND` at CB+8 |
| `0xD480C` | **Mailboxes** | `0xC1`, `0xC4` | lookup |
| `0xD4968` | **Mutexes** | `0x98`, `0x99`, `0xB1`, `0xB4` | lookup + `0xD4948` |
| `0xD4A2C` | (unknown obj) | `0xA4` | lookup |
| `0x68000910/20/40` | scheduler globals | `0xAC`, `0xEB`, `0xEC` | ready-bitmap ops, `0x7FFF` mask |

**TCB field layout (evidence from handlers):**
- `+0x02` u16 — task ID
- `+0x04` — queue links (circular: `LD @R14,R14` walk)
- `+0x0E` — semaphore count / wait-type (u16)
- `+0x14` — wait pattern
- `+0x4D` — **task state byte** (values seen: `0x0E`, `0x10`, `0x1F`)
- `+0x4F` — task flags (bit `0x20` tested by `0xA2/A6/A7/E2/E3/E5/E8/F8/F9` family)

**Task-state syscalls:** `0xF8` writes `0x10` to `TCB+0x4D`, `0xF9` writes `0x1F` — state
transitions (ITRON `act_tsk`/`ter_tsk`-family). `0xE1` touches the scheduler bitmap
`0x68000A42`. Semaphore/mailbox/mutex ops follow the standard ITRON wait/notify pattern
(state checks at `TCB+0x4D == 0x1F` = "running" appear in `0xAB/0xB3/0xC3/0xCB/0xEB`).

ITRON service names per syscall are [unverified] — the table/object/field evidence above is
direct; the name mapping (e.g. `0xE9` = `wup_tsk`) is inference.

## 8. JPEG-quality patch (D5100) — NOT directly portable

D5100 site: `BORH #0x2 / MOV R8,R0 / ADD #0x1 / BANDH #0xB / MOV / ADD #0x2 / BORH #0x2` —
a 3-byte JPEG-encoder config field. Patch changes `BANDH #0xB` (clear bits 0,3) into
`BORH #0x4` (set bit 2). The D3200 has **0 hits** for this 14-byte signature — the code
was compiled differently. Porting needs the D3200's JPEG config struct located first
(quant-table/encoder-init code). No candidate site identified.

## 10. Settings descriptor table — the camera parameter API (menu system)

**Location:** `0x00304D18` onward — **93 records** (16 bytes each):

```
u32 handler_thunk    ; e.g. 0x1B4810 (thunk chain, see below)
u32 settings_field   ; RAM byte/word in 0x9D263xxx–0x9D292xxx (the settings block)
u16 value_max        ; [unverified naming] valid range upper
u16 value_min        ; valid range lower
u32 type             ; 0, 1, or 2
```

Selected records (full list in session logs):

| field | range | handler target | note |
|---|---|---|---|
| `0x9D2645BB` | 11–16 | `0x1B2066` | **image-quality mode byte** (our lossless analysis) |
| `0x9D2645A0` | 26–27 | **`0x1B2068`** | **our NEF-setup hook function** (the lossless patch's hook!) |
| `0x9D2645D4` | 3–3 | `0x1B2066` | |
| `0x9D264542` / `0x9D2644FF` | 40–67 | `0x1B20FA` / `0x1B212A` | paired fields (exposure?) |
| `0x9D26445B` / `0x9D26443E` | 18–29 | `0x1B304A` / `0x1B3054` | paired |
| `0x9D263A51` | 160–232 | `0x1B479E` | exposure-comp-like range |
| `0x9D263CFE` | 256–256 | `0x1B46F2` | |
| `0x9D2928B8` | 4–4 | `0x1B2B44` | the settings struct pair near our hook |

> **Correction 2026-12-26:** the columns above are shifted by one record. Bytes at `0x304D0C`, 16 B records `[RAM, u16, u16, type, thunk]`: `0x9D2645BB` has thunk `0x1B4810` (to `0x1B2068`); `0x9D2645A0` has thunk `0x1B489C`. So `0x9D2645A0` does **not** commit through `0x1B2068`. The "range" numbers are byte lengths. The layout in `FIRMWARE-FULL-MAP.md` is the right one.

**Thunk chain at `0x1B4800`–`0x1B4C42`** (~68 thunks): each is
`ST RP,@-R15 ; LDI:32 #fn,R12 ; CALL @R12 ; LD @R15+,RP ; RET` — 14-byte
wrappers to real handlers. Thunk→function map extracted (e.g. `0x1B4810` → `0x1B2068`
= the NEF-setup function our lossless trampoline hooks).

**Implication:** new user-visible parameters can be added by adding records here +
a handler thunk; the table is the settings/menu API. The lossless flag `0x9D264599`
is *not* in the table (internal, not a user setting) — consistent with our runtime-hook
approach.

> **Correction 2026-12-26:** that new parameters can be added by adding records is **not proven** (never built or run; the record count limit and stored-setting space were not examined).

### Settings block layout (verified from handler code)

The fields are not isolated scalars — handler `0x1B20FA` copies a **27-byte block** from
`0x9D2645A0` to `0x9D264585` (length `0x1B` matches record 4's `u16a=27`):

```
0x9D264599  flag byte (bit3 = lossless — our patch)   ← 7 bytes before the block
0x9D2645A0  27-byte shooting-settings block           ← commit handler = 0x1B2068 (our hook!)
0x9D2645BB  image-quality mode byte (11–16)           ← right after the block
```

So `u16a` = **block length in bytes** (verified on the 27-byte case; other records'
`u16a/u16b` semantics not fully verified). Handler types observed:
- `0x1B20FA`: block copy + `set_flg 0x19, 0x400`
- `0x1B2B44`: `set_flg 0x25, 0x2000` (pure notification)
- `0x1B304A`: `BORH #1` on `0x9D1BBCB8` (dirty-flag)
- `0x1B479E`: `RET` (no-op handler)
- `0x1B212A`: cross-field bit extraction/validation

## 11. Task behavioral fingerprints (first 512 B of entry code)

| Finding | Evidence |
|---|---|
| **Worker pool**: tasks 10–21 (all prio 14) each wait on exactly one flag `0x0A`–`0x15` via `0xE5` | 12 tasks, 12 sequential flags |
| **Dispatcher**: task 27 (prio 1 = highest) signals flags `0x0E`–`0x15` via `0xE9` — wakes the pool | 13× `0xE9` in entry window |
| `0xE5` = flag-wait (wai_flg-like) | worker pattern |
| `0xE9` = flag-wake (sig_flg/set-like) | dispatcher pattern |
| Task 32: `0xF8`/`0xF9` (task-state writes) × 5, flag `0x07` | task lifecycle manager |
| Kernel tasks 69/70/71 manage flags `0x38`/`0x39`/`0x3A` | kernel housekeeping |
| Tasks 46/72/73 = dummy `RET` entries | placeholder tasks |

> **Correction 2026-12-26:** `0xE9`'s handler `0x41B1C` looks up the **task** table `0xD3468`, so it acts on a task, not a flag. The meaning of `0xE5` is **not proven** (`SYMBOL-TRANSFER-101-TO-104.md` names it `chg_pri`). Would prove it: disassemble each handler fully.

## 12. Implications for code injection (Phase 3)

1. Injected FR80 code can call `INT #0x40` syscalls (set_flg/clr_flg/…) — the API is open.
2. New tasks could be registered by adding entries to the `0xD3468` table (records are
   templates copied to RAM TCBs at boot — a firmware patch can extend max_id + records).
3. The padding we already use for the lossless trampoline (`0x29DE72`, 11.5 KB of zeros)
   is in range of every app code region.

> **Correction 2026-12-26:** points 1-3 are **not proven** (no injected call was ever run; no task was added). Point 3 is wrong as "padding": `0x29DE72` is inside the default settings block that starts at `0x296C00` (offset `0x7272`, block at least `0x186EC` bytes). Do not use it (`switch-study/3-code-space-risk.md`).

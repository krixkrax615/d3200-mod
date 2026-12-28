# 3 — Hardware port/register reads, inputs, hidden commands and magic values (agent C)

Read-only census for `docs/LOADER-FULL-TRACE.md`. Tags: `[code]` = proven from the
listed disassembly or from bytes; `[emulator]` = emulator source, emulator-produced
annotation, or a read-only emulator run; `[camera]` = quoted camera observation;
`[doc claim]` = taken from existing docs; `[unknown]` = not settled, with what
would settle it. **No guess, no assumption, no inferred cause or predicted outcome
is used as an answer.** "No static reference found" never excludes computed
`CALL`/`JMP`, hardware vector fetches, DMA or unmodelled peripherals.

Read first (not restated here): `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`,
`docs/RECOVERY-DEEP.md` (§1.5, §2.3 especially),
`docs/recovery-pin-study/1-main-port-access.md` …
`4-output-and-semantics.md`. `docs/loader-full-trace-study/0-parent-syscall-proof.md`
holds the independent kernel syscall-dispatcher proof; §C below only cross-checks its
syscall-number census.

## A.0 Method and image map `[code]` / `[emulator]`

Parsed every instruction line of `resident.asm` (60,684 lines, header "Disassembly
of 0x000E0000-0x000FFFFF (file 0x00000000) as CODE:16"), `ramcode.asm` (17,733
lines, `0x800813D0-0x8008BCD7`) and the kernel-code copy block disassembled at its
**run** address with `Dfr` (`-i 0x800800E0-0x800813D0=0xD34`, `-m …=CODE`; the
generated `kernel.dfr.txt` / `kcode-wa.asm` / `kernel.asm` are in the approved temp
dir; 2,122 instruction lines). Sections (a)–(f) below use those three images plus
`resident.bin`, `ramcode.bin`, `ramdata.bin` and the emulator classes.

`[code]` Image map, verified byte-for-byte against `resident.bin`
(`file_offset = ROM_addr − 0xE0000`):

| resident file offset | ROM addr | copy destination | length | delta |
|---|---|---|---|---|
| `0x0C1C` | `0xE0C1C` | `0x80200000` (14-word pointer table) | `0x38` | `0x8011F3E4` |
| `0x0C54` | `0xE0C54` | `0x80080000` (kernel tables) | `0xE0` | `0x7FF9F3AC` |
| `0x0D34` | `0xE0D34` | `0x800800E0` (kernel code) | `0x12F0` | `0x7FF9F3AC` |
| `0x2024` | `0xE2024` | `0x8008BCD8` (ramdata) | `0x528` | `0x7FFA9CB4` |
| `0x254C` | `0xE254C` | `0x800813D0` (ramcode) | `0xA908` | `0x7FF9EE84` |
| `0x1FC00` | `0xFFC00` | `0x8008C200` (vector table, TBR) | `0x400` | `0x7FF8C600` |

`[code]` `ramcode.bin` is exactly `resident.bin[0x254C:0x254C+0xA908]`;
`ramdata.bin` is exactly `resident.bin[0x2024:0x2024+0x528]`. Consequently the
same instructions appear twice in the census: once at their resident-image address
and once at their run address. resident.asm's kernel-code region
`0xE0D34`–`0xE20C4` is the same 0x12F0 bytes as `0x800800E0`–`0x800813D0`.

`[emulator]` `; 0x........` annotations in the disassemblies are vdev constant-
propagation results; they are used as corroboration of effective addresses, not as
proof of hardware behaviour. Width comes from the mnemonic (`LDUB/STB/BORH/BANDH/
BTSTH/BTSTL/EORB` = byte, `LDUH/STH` = halfword, `LD/ST` = word). "RMW" means the
byte is read and written back by a bit operation; "R(test)" means a bit test that
sets condition codes. Value/mask column: the exact immediate of the bit operation,
or the nearest preceding instruction that writes the store's source register.

**Caveat `[code]`**: resident.asm decodes the entire `0xE0000`–`0xFFFFF` as
`CODE:16`, so copy blocks and the vector table are also decoded as instructions.
Every row below is what those bytes say, not a claim that the access reaches
hardware at run time. `CALL @Rn` annotations are a disassembler pairing heuristic.

### A.1 `0x5000....` port block — complete census `[code]` + `[emulator]`

`[code]` In `resident.asm`: **86 distinct** port-block byte addresses, **128**
`LDI` sites loading them, **117** resolved (annotated) accesses: 69 `STB`, 27
`STH`, 7 `BORH`, 7 `BANDH`, 2 `LDUB`, 1 `BTSTL`, 1 `BANDL`, 1 `BTSTH`, 1 `LDUH`,
1 `EORB`. In `ramcode.asm`: **5 distinct** addresses, **33** `LDI` sites, **21**
annotated accesses. In the kernel image: **0** port-block `LDI` constants and **0**
port-block annotations. `docs/recovery-pin-study/2-resident-port-access.md` §(b)
tabulates the 117 resident accesses and `3-ramcode-port-access.md` §a2 tabulates
56 ramcode accesses resolved by constant propagation (55 + 1 annotation-only);
the table below is grouped by register and adds LDI sites, widths, values and
branches, and is not a restatement of those tables.

`[emulator]` FR bit-op semantics (given in the task and re-proved here by decoding
the exact opcodes with `FrInstructionSet.instructionMap` in `jshell`): `BTSTL #u4`
is a low-nibble mask `byte & imm`; `BORH/BANDH/BANDL/BORL/BTSTH` operate on a
nibble; `ADD Rj,Ri` and `SUB Rj,Ri` have dest `Ri`. Exact decodes obtained:
`0x8810 BTSTL #u,@i;Iu`, `0x80E0 BANDL`, `0x9180 BORH`, `0x8170 BANDH`,
`0x8910 BTSTH`, `0x9110 BORH`, `0x81E0 BANDH`, `0x9030 BORL`, `0x8840/0x8880
BTSTL`, `0xA610 ADD j,i`, `0xAC1C SUB j,i`, `0xB440 LSL #d,i`, `0xC041 LDI:8
#u,i`, `0x8210 AND j,i`, `0x1F40 INT #u`, `0x971C CALL @i;Iu` (all format C/A/B/D/E
as printed by the emulator).

`[emulator]` Port model limits: `ExpeedPinIoListener.PORT_VALUE_ADDRESS =
0x5000_0100`, `PORT_CONFIG_ADDRESS = 0x5000_0200`, `NUM_PORT = 14`, comment
"Range of I/O Ports. D5100 specific"; `FrIoPort.setFunctionRegister` sets a pin to
output for bit=1, input for bit=0. Index `0x19` is outside `NUM_PORT=14`, so byte
`0x50000119` is **unmodelled**; `0x500003xx` has no listener; 16/32-bit port
loads/stores are "not implemented".

#### resident.asm (86 registers; columns: byte | LDI:32 load sites (dest reg) | accesses)

| byte | LDI sites | access sites: instruction [R/W / width], immediate/value ← setter, branch |
|---|---|---|

| `0x50000000` | `0xe0000`(R0), `0xe88f4`(R4) | `0xe0008` STH R1,@R0 [W/16] ← `0xe0006` LDI:8 #0x01,R1 ; straight-line |
| `0x50000001` | `0xe022c`(R0) | `0xe0232` BTSTL #0x1,@R0 [R(test)/8test] 0x1 → `0xe0234` BEQ 0x000E0238<br>`0xe0236` BANDL #0xE,@R0 [RMW/8rmw] 0xE ; straight-line |
| `0x50000004` | `0xe0108`(R0), `0xe8774`(R12) | `0xe0112` STH R1,@R0 [W/16] ← `0xe010e` LDI:20 #0x00301,R1 ; straight-line<br>`0xe877a` LDUH @R12,R0 [R/16]  ; straight-line |
| `0x50000006` | `0xe0114`(R0) | `0xe011c` STH R1,@R0 [W/16] ← `0xe011a` LDI:8 #0x70,R1 ; straight-line |
| `0x50000008` | `0xe011e`(R0) | `0xe0126` STH R1,@R0 [W/16] ← `0xe0124` LDI:8 #0x00,R1 ; straight-line |
| `0x5000000a` | `0xe0128`(R0) | `0xe0130` STH R1,@R0 [W/16] ← `0xe012e` LDI:8 #0x00,R1 ; straight-line |
| `0x5000000c` | `0xe0132`(R0) | `0xe013a` STH R1,@R0 [W/16] ← `0xe0138` LDI:8 #0x00,R1 ; straight-line |
| `0x5000000e` | `0xe013c`(R0) | `0xe0144` STH R1,@R0 [W/16] ← `0xe0142` LDI:8 #0x00,R1 ; straight-line |
| `0x50000010` | `0xe0146`(R0) | `0xe014e` STH R1,@R0 [W/16] ← `0xe014c` LDI:8 #0x00,R1 ; straight-line |
| `0x50000014` | `0xe0150`(R0) | `0xe015a` STH R1,@R0 [W/16] ← `0xe0156` LDI:20 #0x054B0,R1 ; straight-line |
| `0x50000016` | `0xe015c`(R0) | `0xe0166` STH R1,@R0 [W/16] ← `0xe0162` LDI:20 #0x077FF,R1 ; straight-line |
| `0x50000018` | `0xe0168`(R0) | `0xe0172` STH R1,@R0 [W/16] ← `0xe016e` LDI:20 #0x03371,R1 ; straight-line |
| `0x5000001a` | `0xe0174`(R0) | `0xe017e` STH R1,@R0 [W/16] ← `0xe017a` LDI:20 #0x0CFFF,R1 ; straight-line |
| `0x5000001c` | `0xe0180`(R0) | `0xe018a` STH R1,@R0 [W/16] ← `0xe0186` LDI:20 #0x07F00,R1 ; straight-line |
| `0x5000001e` | `0xe018c`(R0) | `0xe0196` STH R1,@R0 [W/16] ← `0xe0192` LDI:20 #0x0FF77,R1 ; straight-line |
| `0x50000020` | `0xe0198`(R0) | `0xe01a2` STH R1,@R0 [W/16] ← `0xe019e` LDI:20 #0x00777,R1 ; straight-line |
| `0x50000022` | `0xe01a4`(R0) | `0xe01ae` STH R1,@R0 [W/16] ← `0xe01aa` LDI:20 #0x07707,R1 ; straight-line |
| `0x50000024` | `0xe01b0`(R0) | `0xe01ba` STH R1,@R0 [W/16] ← `0xe01b6` LDI:20 #0x0F777,R1 ; straight-line |
| `0x50000026` | `0xe01bc`(R0) | `0xe01c6` STH R1,@R0 [W/16] ← `0xe01c2` LDI:20 #0x07607,R1 ; straight-line |
| `0x50000028` | `0xe01c8`(R0) | `0xe01d2` STH R1,@R0 [W/16] ← `0xe01ce` LDI:20 #0x077F3,R1 ; straight-line |
| `0x5000002c` | `0xe01d4`(R0) | `0xe01dc` STH R1,@R0 [W/16] ← `0xe01da` LDI:8 #0x00,R1 ; straight-line |
| `0x50000100` | `0xe0880`(R0), `0xe2552`(R8), `0xe25f2`(R9), `0xe2714`(R9), `0xe28c6`(R9), `0xe2ae8`(R5), `0xe3a7a`(R10), `0xe3c00`(R11), `0xe4182`(R11), `0xe463a`(R4), `0xe56b2`(R8), `0xe89b8`(R8), `0xe8efa`(R0) | `0xe0888` STB R1,@R0 [W/8] ← `0xe0886` LDI:8 #0x00,R1 ; straight-line<br>`0xe8f02` EORB R1,@R0 [RMW/8rmw]  ; straight-line |
| `0x50000101` | `0xe0894`(R0) | `0xe089c` STB R1,@R0 [W/8] ← `0xe089a` LDI:8 #0x02,R1 ; straight-line |
| `0x50000102` | `0xe024c`(R0), `0xe0278`(R1), `0xe08b2`(R0) | `0xe0254` STB R1,@R0 [W/8] ← `0xe0252` LDI:8 #0x00,R1 ; straight-line<br>`0xe027e` STB R0,@R1 [W/8] ← `0xe0276` LSL #5,R0 ; straight-line<br>`0xe08ba` STB R1,@R0 [W/8] ← `0xe08b8` LDI:8 #0x00,R1 ; straight-line |
| `0x50000103` | `0xe08d0`(R0) | `0xe08d8` STB R1,@R0 [W/8] ← `0xe08d6` LDI:8 #0x00,R1 ; straight-line |
| `0x50000104` | `0xe08ee`(R0) | `0xe08f6` STB R1,@R0 [W/8] ← `0xe08f4` LDI:8 #0x00,R1 ; straight-line |
| `0x50000105` | `0xe090c`(R0) | `0xe0914` STB R1,@R0 [W/8] ← `0xe0912` LDI:8 #0x00,R1 ; straight-line |
| `0x50000106` | `0xe092a`(R0) | `0xe0932` STB R1,@R0 [W/8] ← `0xe0930` LDI:8 #0x00,R1 ; straight-line |
| `0x50000107` | `0xe0948`(R0), `0xe46a2`(R0) | `0xe0950` STB R1,@R0 [W/8] ← `0xe094e` LDI:8 #0x00,R1 ; straight-line<br>`0xe46a8` BTSTH #0x1,@R0 [R(test)/8test] 0x1 → `0xe46aa` BEQ 0x000E46BA |
| `0x50000108` | `0xe095c`(R0) | `0xe0964` STB R1,@R0 [W/8] ← `0xe0962` LDI:8 #0x40,R1 ; straight-line |
| `0x50000109` | `0xe0970`(R0) | `0xe0978` STB R1,@R0 [W/8] ← `0xe0976` LDI:8 #0x00,R1 ; straight-line |
| `0x5000010a` | `0xe098e`(R0) | `0xe0996` STB R1,@R0 [W/8] ← `0xe0994` LDI:8 #0x00,R1 ; straight-line |
| `0x5000010b` | `0xe09ac`(R0) | `0xe09b4` STB R1,@R0 [W/8] ← `0xe09b2` LDI:8 #0x00,R1 ; straight-line |
| `0x5000010c` | `0xe09ca`(R0), `0xe39f0`(R0), `0xe3f3a`(R0), `0xe4044`(R0), `0xe4106`(R0), `0xe44e0`(R0), `0xe4532`(R0), `0xe4562`(R0), `0xe467a`(R0), `0xe471e`(R0), `0xe5610`(R0), `0xe5646`(R0), `0xe5672`(R0), `0xe569e`(R0), `0xe5c40`(R0), `0xe8f20`(R0), `0xe8f34`(R0), `0xe8f48`(R0), `0xe8f5a`(R0) | `0xe09d2` STB R1,@R0 [W/8] ← `0xe09d0` LDI:8 #0x00,R1 ; straight-line<br>`0xe39f6` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe3f40` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0xe404a` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0xe410c` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0xe44e6` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe4538` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe4568` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe4680` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe4724` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0xe5616` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0xe564c` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0xe5678` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0xe56a4` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0xe5c46` BORH #0x8,@R0 [RMW/8rmw] 0x8 ; straight-line<br>`0xe8f28` STB R1,@R0 [W/8] ← `0xe8f26` LDI:8 #0x00,R1 → `0xe8f32` BNE 0x000E8F30<br>`0xe8f3c` STB R1,@R0 [W/8] ← `0xe8f3a` LDI:8 #0x40,R1 → `0xe8f46` BNE 0x000E8F44<br>`0xe8f50` STB R1,@R0 [W/8] ← `0xe8f4e` LDI:8 #0x00,R1 → `0xe8f58` BNE 0x000E8F56<br>`0xe8f62` STB R1,@R0 [W/8] ← `0xe8f60` LDI:8 #0x80,R1 → `0xe8f6a` BNE 0x000E8F68 |
| `0x5000010d` | `0xe09e8`(R0) | `0xe09f0` STB R1,@R0 [W/8] ← `0xe09ee` LDI:8 #0x00,R1 ; straight-line |
| `0x50000113` | `0xe0a10`(R0) | `0xe0a18` STB R1,@R0 [W/8] ← `0xe0a16` LDI:8 #0x00,R1 ; straight-line |
| `0x50000115` | `0xe0a24`(R0) | `0xe0a2c` STB R1,@R0 [W/8] ← `0xe0a2a` LDI:8 #0x00,R1 ; straight-line |
| `0x50000116` | `0xe0a38`(R0) | `0xe0a40` STB R1,@R0 [W/8] ← `0xe0a3e` LDI:8 #0x00,R1 ; straight-line |
| `0x50000117` | `0xe0a56`(R0) | `0xe0a5e` STB R1,@R0 [W/8] ← `0xe0a5c` LDI:8 #0x00,R1 ; straight-line |
| `0x50000118` | `0xe0a74`(R0) | `0xe0a7c` STB R1,@R0 [W/8] ← `0xe0a7a` LDI:8 #0x00,R1 ; straight-line |
| `0x50000119` | `0xe026a`(R1), `0xe0280`(R1), `0xe0a92`(R0) | `0xe0270` LDUB @R1,R0 [R/8]  ; straight-line<br>`0xe0286` LDUB @R1,R0 [R/8]  → `0xe028c` BEQ 0x000E02A0<br>`0xe0a9a` STB R1,@R0 [W/8] ← `0xe0a98` LDI:8 #0x00,R1 ; straight-line |
| `0x5000011a` | `0xe0ab0`(R0) | `0xe0ab8` STB R1,@R0 [W/8] ← `0xe0ab6` LDI:8 #0x00,R1 ; straight-line |
| `0x50000200` | `0xe088a`(R0) | `0xe0892` STB R1,@R0 [W/8] ← `0xe0890` LDI:8 #0x7F,R1 ; straight-line |
| `0x50000201` | `0xe089e`(R0) | `0xe08a6` STB R1,@R0 [W/8] ← `0xe08a4` LDI:8 #0x03,R1 ; straight-line |
| `0x50000202` | `0xe0256`(R0), `0xe08bc`(R0) | `0xe025e` STB R1,@R0 [W/8] ← `0xe025c` LDI:8 #0xC0,R1 ; straight-line<br>`0xe08c4` STB R1,@R0 [W/8] ← `0xe08c2` LDI:8 #0xFC,R1 ; straight-line |
| `0x50000203` | `0xe08da`(R0) | `0xe08e2` STB R1,@R0 [W/8] ← `0xe08e0` LDI:8 #0xCF,R1 ; straight-line |
| `0x50000204` | `0xe08f8`(R0) | `0xe0900` STB R1,@R0 [W/8] ← `0xe08fe` LDI:8 #0x30,R1 ; straight-line |
| `0x50000205` | `0xe0916`(R0) | `0xe091e` STB R1,@R0 [W/8] ← `0xe091c` LDI:8 #0x5F,R1 ; straight-line |
| `0x50000206` | `0xe0934`(R0) | `0xe093c` STB R1,@R0 [W/8] ← `0xe093a` LDI:8 #0x1B,R1 ; straight-line |
| `0x50000207` | `0xe0952`(R0) | `0xe095a` STB R1,@R0 [W/8] ← `0xe0958` LDI:8 #0x00,R1 ; straight-line |
| `0x50000208` | `0xe0966`(R0) | `0xe096e` STB R1,@R0 [W/8] ← `0xe096c` LDI:8 #0x59,R1 ; straight-line |
| `0x50000209` | `0xe097a`(R0) | `0xe0982` STB R1,@R0 [W/8] ← `0xe0980` LDI:8 #0x7F,R1 ; straight-line |
| `0x5000020a` | `0xe0998`(R0) | `0xe09a0` STB R1,@R0 [W/8] ← `0xe099e` LDI:8 #0x22,R1 ; straight-line |
| `0x5000020b` | `0xe09b6`(R0) | `0xe09be` STB R1,@R0 [W/8] ← `0xe09bc` LDI:8 #0x03,R1 ; straight-line |
| `0x5000020c` | `0xe09d4`(R0) | `0xe09dc` STB R1,@R0 [W/8] ← `0xe09da` LDI:8 #0xFF,R1 ; straight-line |
| `0x5000020d` | `0xe09f2`(R0) | `0xe09fa` STB R1,@R0 [W/8] ← `0xe09f8` LDI:8 #0x0F,R1 ; straight-line |
| `0x50000216` | `0xe0a42`(R0) | `0xe0a4a` STB R1,@R0 [W/8] ← `0xe0a48` LDI:8 #0x0F,R1 ; straight-line |
| `0x50000217` | `0xe0a60`(R0) | `0xe0a68` STB R1,@R0 [W/8] ← `0xe0a66` LDI:8 #0xFF,R1 ; straight-line |
| `0x50000218` | `0xe0a7e`(R0) | `0xe0a86` STB R1,@R0 [W/8] ← `0xe0a84` LDI:8 #0x3F,R1 ; straight-line |
| `0x50000219` | `0xe0238`(R0), `0xe0a9c`(R0) | `0xe0240` STB R1,@R0 [W/8] ← `0xe023e` LDI:8 #0xF8,R1 ; straight-line<br>`0xe0aa4` STB R1,@R0 [W/8] ← `0xe0aa2` LDI:8 #0x79,R1 ; straight-line |
| `0x5000021a` | `0xe0aba`(R0) | `0xe0ac2` STB R1,@R0 [W/8] ← `0xe0ac0` LDI:8 #0x0F,R1 ; straight-line |
| `0x50000301` | `0xe08a8`(R0) | `0xe08b0` STB R1,@R0 [W/8] ← `0xe08ae` LDI:8 #0xFE,R1 ; straight-line |
| `0x50000302` | `0xe0260`(R0), `0xe08c6`(R0) | `0xe0268` STB R1,@R0 [W/8] ← `0xe0266` LDI:8 #0x03,R1 ; straight-line<br>`0xe08ce` STB R1,@R0 [W/8] ← `0xe08cc` LDI:8 #0xC3,R1 ; straight-line |
| `0x50000303` | `0xe08e4`(R0) | `0xe08ec` STB R1,@R0 [W/8] ← `0xe08ea` LDI:8 #0x00,R1 ; straight-line |
| `0x50000304` | `0xe0902`(R0) | `0xe090a` STB R1,@R0 [W/8] ← `0xe0908` LDI:8 #0x3F,R1 ; straight-line |
| `0x50000305` | `0xe0920`(R0) | `0xe0928` STB R1,@R0 [W/8] ← `0xe0926` LDI:8 #0x66,R1 ; straight-line |
| `0x50000306` | `0xe093e`(R0) | `0xe0946` STB R1,@R0 [W/8] ← `0xe0944` LDI:8 #0x00,R1 ; straight-line |
| `0x50000309` | `0xe0984`(R0) | `0xe098c` STB R1,@R0 [W/8] ← `0xe098a` LDI:8 #0x67,R1 ; straight-line |
| `0x5000030a` | `0xe09a2`(R0) | `0xe09aa` STB R1,@R0 [W/8] ← `0xe09a8` LDI:8 #0x3F,R1 ; straight-line |
| `0x5000030b` | `0xe09c0`(R0) | `0xe09c8` STB R1,@R0 [W/8] ← `0xe09c6` LDI:8 #0x78,R1 ; straight-line |
| `0x5000030c` | `0xe09de`(R0) | `0xe09e6` STB R1,@R0 [W/8] ← `0xe09e4` LDI:8 #0x05,R1 ; straight-line |
| `0x5000030d` | `0xe09fc`(R0) | `0xe0a04` STB R1,@R0 [W/8] ← `0xe0a02` LDI:8 #0x00,R1 ; straight-line |
| `0x5000030e` | `0xe0a06`(R0) | `0xe0a0e` STB R1,@R0 [W/8] ← `0xe0a0c` LDI:8 #0x01,R1 ; straight-line |
| `0x50000313` | `0xe0a1a`(R0), `0xe0a2e`(R0) | `0xe0a22` STB R1,@R0 [W/8] ← `0xe0a20` LDI:8 #0x00,R1 ; straight-line<br>`0xe0a36` STB R1,@R0 [W/8] ← `0xe0a34` LDI:8 #0x00,R1 ; straight-line |
| `0x50000316` | `0xe0a4c`(R0) | `0xe0a54` STB R1,@R0 [W/8] ← `0xe0a52` LDI:8 #0x0F,R1 ; straight-line |
| `0x50000317` | `0xe0a6a`(R0) | `0xe0a72` STB R1,@R0 [W/8] ← `0xe0a70` LDI:8 #0xFF,R1 ; straight-line |
| `0x50000318` | `0xe0a88`(R0) | `0xe0a90` STB R1,@R0 [W/8] ← `0xe0a8e` LDI:8 #0x3F,R1 ; straight-line |
| `0x50000319` | `0xe0242`(R0), `0xe0aa6`(R0) | `0xe024a` STB R1,@R0 [W/8] ← `0xe0248` LDI:8 #0x00,R1 ; straight-line<br>`0xe0aae` STB R1,@R0 [W/8] ← `0xe0aac` LDI:8 #0x00,R1 ; straight-line |
| `0x5000031a` | `0xe0ac4`(R0) | `0xe0acc` STB R1,@R0 [W/8] ← `0xe0aca` LDI:8 #0x00,R1 ; straight-line |
| `0x50000500` | `0xe01de`(R0) | `0xe01e6` STH R1,@R0 [W/16] ← `0xe01e4` LDI:8 #0x00,R1 ; straight-line |
| `0x50000502` | `0xe01e8`(R0) | `0xe01f0` STH R1,@R0 [W/16] ← `0xe01ee` LDI:8 #0x00,R1 ; straight-line |
| `0x50000504` | `0xe01f2`(R0) | `0xe01fa` STH R1,@R0 [W/16] ← `0xe01f8` LDI:8 #0x00,R1 ; straight-line |
| `0x50000506` | `0xe01fc`(R0) | `0xe0206` STH R1,@R0 [W/16] ← `0xe0202` LDI:20 #0x08000,R1 ; straight-line |
| `0x50000508` | `0xe0208`(R0) | `0xe0212` STH R1,@R0 [W/16] ← `0xe020e` LDI:20 #0x02100,R1 ; straight-line |
| `0x5000050a` | `0xe0214`(R0) | `0xe021e` STH R1,@R0 [W/16] ← `0xe021a` LDI:20 #0x06363,R1 ; straight-line |
| `0x5000050c` | `0xe0220`(R0) | `0xe022a` STH R1,@R0 [W/16] ← `0xe0226` LDI:20 #0x0140C,R1 → `0xe0234` BEQ 0x000E0238 |


#### ramcode.asm (5 registers)

| byte | LDI sites | access sites |
|---|---|---|

| `0x50000000` | `0x80087778`(R4) | — (address load only) |
| `0x50000004` | `0x800875f8`(R12) | `0x800875fe` LDUH @R12,R0 [R/16]  ; straight-line |
| `0x50000100` | `0x800813d6`(R8), `0x80081476`(R9), `0x80081598`(R9), `0x8008174a`(R9), `0x8008196c`(R5), `0x800828fe`(R10), `0x80082a84`(R11), `0x80083006`(R11), `0x800834be`(R4), `0x80084536`(R8), `0x8008783c`(R8), `0x80087d7e`(R0) | `0x80087d86` EORB R1,@R0 [RMW/8rmw]  ; straight-line |
| `0x50000107` | `0x80083526`(R0) | `0x8008352c` BTSTH #0x1,@R0 [R(test)/8test] 0x1 → `0x8008352e` BEQ 0x8008353E |
| `0x5000010c` | `0x80082874`(R0), `0x80082dbe`(R0), `0x80082ec8`(R0), `0x80082f8a`(R0), `0x80083364`(R0), `0x800833b6`(R0), `0x800833e6`(R0), `0x800834fe`(R0), `0x800835a2`(R0), `0x80084494`(R0), `0x800844ca`(R0), `0x800844f6`(R0), `0x80084522`(R0), `0x80084ac4`(R0), `0x80087da4`(R0), `0x80087db8`(R0), `0x80087dcc`(R0), `0x80087dde`(R0) | `0x8008287a` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x80082dc4` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0x80082ece` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0x80082f90` BANDH #0xE,@R0 [RMW/8rmw] 0xE ; straight-line<br>`0x8008336a` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x800833bc` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x800833ec` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x80083504` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x800835a8` BORH #0x1,@R0 [RMW/8rmw] 0x1 ; straight-line<br>`0x8008449a` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0x800844d0` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0x800844fc` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0x80084528` BANDH #0x7,@R0 [RMW/8rmw] 0x7 ; straight-line<br>`0x80084aca` BORH #0x8,@R0 [RMW/8rmw] 0x8 ; straight-line<br>`0x80087dac` STB R1,@R0 [W/8] ← `0x80087daa` LDI:8 #0x00,R1 → `0x80087db6` BNE 0x80087DB4<br>`0x80087dc0` STB R1,@R0 [W/8] ← `0x80087dbe` LDI:8 #0x40,R1 → `0x80087dca` BNE 0x80087DC8<br>`0x80087dd4` STB R1,@R0 [W/8] ← `0x80087dd2` LDI:8 #0x00,R1 → `0x80087ddc` BNE 0x80087DDA<br>`0x80087de6` STB R1,@R0 [W/8] ← `0x80087de4` LDI:8 #0x80,R1 → `0x80087dee` BNE 0x80087DEC |

`[code]` The only hardware-read sites in this block with a proven branch are
listed in §B.1. All the `STB/STH` port writes above are straight-line chip
setup; none of them is preceded by a conditional branch on its own value.
`[unknown]` What each `0x50000xxx` byte other than `0x50000119` bit 2 and
`0x50000107`/`0x5000010C` bit 4/bit 7 physically is: SoC datasheet, a D3200
port/reset model, or a runtime read (none performed).

### A.2 `0x6400....` SD-host register block `[code]`

`[code]` Five distinct `LDI` constants in `ramcode.asm` (177 sites), identically
present in resident.asm:


| constant | n | sites (ramcode run addr; resident = site − 0x7FF9EE84) |
|---|---|---|
| `0x64000000` | 167 | `0x8008360e`, `0x8008362c`, `0x8008365a`, `0x80083678`, `0x800836c0`, `0x800836de`, `0x80083706`, `0x80083728`, `0x80083758`, `0x8008377a`, `0x8008379a`, `0x800837b0`, `0x800837da`, `0x800837fc`, `0x80083814`, `0x8008382a`, `0x80083854`, `0x80083876`, `0x8008388e`, `0x800838a4`, `0x800838ba`, `0x800838e4`, `0x80083906`, `0x8008391e`, `0x80083934`, `0x8008395e`, `0x80083980`, `0x80083998`, `0x800839ae`, `0x800839d8`, `0x800839fc`, `0x80083a14`, `0x80083a2c`, `0x80083a58`, `0x80083a7c`, `0x80083a94`, `0x80083aac`, `0x80083ad8`, `0x80083afc`, `0x80083b14`, `0x80083b2c`, `0x80083b58`, `0x80083b7c`, `0x80083b94`, `0x80083bc0`, `0x80083be4`, `0x80083bfc`, `0x80083c14`, `0x80083c40`, `0x80083c64`, `0x80083c7c`, `0x80083ca8`, `0x80083ccc`, `0x80083ce4`, `0x80083d10`, `0x80083d34`, `0x80083d4c`, `0x80083d78`, `0x80083d9c`, `0x80083db4`, `0x80083eb4`, `0x80083ec8`, `0x80083ee8`, `0x80083f06`, `0x80083f24`, `0x80083f42`, `0x8008453c`, `0x8008478a`, `0x800847ac`, `0x800848d6`, `0x80084928`, `0x80084948`, `0x800849ac`, `0x80084a8c`, `0x80084c56`, `0x80084cf8`, `0x80084e00`, `0x80084ea2`, `0x80084ffa`, `0x8008505c`, `0x80085086`, `0x800850ae`, `0x800850ec`, `0x80085114`, `0x8008545c`, `0x800855c6`, `0x80085652`, `0x80085718`, `0x800857de`, `0x800857f0`, `0x800858e6`, `0x8008590a`, `0x80085988`, `0x80085a72`, `0x80085b6a`, `0x80085c30`, `0x80085cf0`, `0x80085da8`, `0x80085e90`, `0x80085f2c`, `0x80085f88`, `0x80085f9e`, `0x8008603a`, `0x8008607a`, `0x80086182`, `0x800861c2`, `0x800862b0`, `0x80086362`, `0x800863f4`, `0x800864b0`, `0x800864cc`, `0x8008653e`, `0x800865f4`, `0x800866cc`, `0x80086782`, `0x8008679e`, `0x8008680a`, `0x8008687c`, `0x800868bc`, `0x8008691c`, `0x8008693c`, `0x80086950`, `0x80086978`, `0x80086992`, `0x80086af2`, `0x80086b04`, `0x80086ba0`, `0x80086c24`, `0x80086e1e`, `0x80086e3c`, `0x80086e68`, `0x80086eae`, `0x80086ef4`, `0x80086f3a`, `0x80086f88`, `0x80086fce`, `0x80087014`, `0x8008705a`, `0x800870b4`, `0x800870de`, `0x8008710a`, `0x8008713a`, `0x80087168`, `0x8008719a`, `0x800871c8`, `0x8008755e`, `0x8008756e`, `0x800875ca`, `0x800875e0`, `0x800876ca`, `0x800876e0`, `0x80087700`, `0x8008771e`, `0x80087730`, `0x8008775a`, `0x800877ca`, `0x800877f4`, `0x8008781e`, `0x80087870`, `0x8008789e`, `0x800878b0`, `0x800878e6`, `0x800878f6`, `0x80087924`, `0x8008793a`, `0x80087984`, `0x80087a92` |
| `0x64000004` | 1 | `0x80086a98` |
| `0x64000006` | 1 | `0x80086ab0` |
| `0x64000020` | 2 | `0x80084066`, `0x8008416c` |
| `0x64000024` | 6 | `0x800825b8`, `0x80084894`, `0x80084b68`, `0x80084ccc`, `0x80084e76`, `0x8008788a` |

`[code]` The 167 `LDI:32 #0x64000000,R4` sites are **not** direct accesses: the
next instructions compute `R4 = 0x64000000 + offset` (`LDI:8/20 #off,R12; ADD
R12,R4`) and then call one of four helpers, proven verbatim:
`0x80087486` `ST R0,@R1` (write word), `0x8008749A` `LD @R0,R0; AND R1,R0; ST
R0,@R1` (AND word), `0x800874B4` `LD @R0,R0; OR R1,R0; ST R0,@R1` (OR word),
`0x80087470` `LD @(R14,8),R0; LD @R0,R0` (read word). `[code]` Derived offsets
seen: `0x04`, `0x06`, `0x08`, `0x0C`, `0x10`, `0x14`, `0x18`, `0x1C`, `0x20`,
`0x24`, `0x28`, `0x2C`, `0x30`, `0x34`, `0x38`, `0x40`, `0x100`, `0x104`; the
`0x30`/`0x38` sites are the densest; R5 values include
`0x01`, `0x02`, `0x04`, `0x10`, `0x20`, `0xDF`, `0xEF`, `0xFB`, `0xFD`, `0xFE`,
`0x00700020`, `0xF0001`, `0x10000`…`0x80000000`, `0xFFF…` masks, `0x7FFFFFFF`,
`0xBFFFFFFF`, `0xF1FF01FF`, `0x0CDB0000`).

`[code]` Eight annotated (fully resolved) SD-host accesses:


| site (ramcode) | instruction | R/W, width | value / mask | following branch |
|---|---|---|---|---|
| `0x800825be` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x800825c0` LSL #15,R0 |
| `0x8008489a` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x8008489c` LSL #15,R0 |
| `0x80084b6e` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x80084b70` LSL #15,R0 |
| `0x80084cd2` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x80084cd4` LSL #15,R0 |
| `0x80084e7c` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x80084e7e` LSL #15,R0 |
| `0x80086a9e` | `STH R0,@R12` @ `0x64000004` | W/16 | R0 (see 0x64000004/0x64000006 writers) |  |
| `0x80086ab6` | `STH R0,@R12` @ `0x64000006` | W/16 | R0 (see 0x64000004/0x64000006 writers) |  |
| `0x80087890` | `LD @R12,R0` @ `0x64000024` | R/32 | — | `0x80087892` LSL #15,R0 |

`[code]` Bit 16 extraction `0x800825B4`: `0x800825B8 LDI:32 #0x64000024,R12`,
`0x800825BE LD @R12,R0`, `0x800825C0 LSL #15,R0`, `0x800825C2 LSR2 #15,R0`,
`0x800825C4 CMP #0x1,R0`, `0x800825C6 BEQ:D 0x800825CC` with `R4=1` in the delay
slot (`0x800825C8`) and `R4=0` at `0x800825CA`. `[code]` Bit 18 at `0x80084A9C`:
`0x80084A92 LDI:8 #0x24,R12`, `0x80084A94 ADD R12,R4`, `0x80084A96 LDI:32
#0x80087470,R12`, `0x80084A9C CALL @R12`, then `0x80084A9E LDI:20 #0x40000,R0`,
`0x80084AA2 AND R4,R0`, `0x80084AA4 BNE 0x80084AC4`. `[emulator]` Earlier
`RECOVERY-DEEP.md` §2.3 ran the bit-16 extraction on synthetic values
(`0x00010000` → 1; `0`/`0x00040000` → 0). `[unknown]` Polarity/meaning of
bits 16/18 on real hardware; settle with the SD-host datasheet or a runtime read.

`[doc claim]`/`[code]` SD commands CMD2, CMD8, CMD18, CMD55, ACMD41, ACMD51 are
encoded in this `0x64000000` driver (`RECOVERY-DEEP.md` §2.3); I did not
independently map each command number to a `0x64000030/0x38` R5 value.
`[unknown]` Which R5/offset pair is which SD command: an SD-host-capable emulator
run with the command trace, or the SD-host datasheet.

### A.3 `0x4007xxxx` / `0x4017xxxx` chip-setup register pairs `[code]`

`[code]` Block `0xE02A0`–`0xE0880` after the stay-in-resident decision contains
**132 annotated `STH` halfword writes to 130 distinct addresses** = 65 mirrored
pairs (`0x4007xxxx` and `0x4017xxxx`, low 16 bits identical). All are
straight-line writes with no intervening conditional branch; the value is loaded
into `R1` by the immediately preceding `LDI:8`/`LDI:20`. No reads of these
addresses were found. Full census:


| low (0x4007xxxx) | high (0x4017xxxx) | value written (LDI:20/8 into R1) |
|---|---|---|
| `0x40070040` `0xe02aa` STH (0x08000) | `0x40170040` `0xe02b6` STH (0x08000) | 0x08000 |
| `0x40071000` `0xe02c0` STH (0x00) | `0x40171000` `0xe02ca` STH (0x00) | 0x00 |
| `0x40071002` `0xe0406` STH (0x04000) | `0x40171002` `0xe0412` STH (0x04000) | 0x04000 |
| `0x40071018` `0xe041a` LDUH (?) | `0x40171018` `0xe042a` LDUH (?) | ? |
| `0x40071100` `0xe02d4` STH (0x05) | `0x40171100` `0xe02de` STH (0x05) | 0x05 |
| `0x40071120` `0xe02ea` STH (0x00604) | `0x40171120` `0xe02f6` STH (0x00604) | 0x00604 |
| `0x40071140` `0xe0300` STH (0x02) | `0x40171140` `0xe030a` STH (0x02) | 0x02 |
| `0x40071180` `0xe0314` STH (0x05) | `0x40171180` `0xe0328` STH (0x05) | 0x05 |
| `0x40071186` `0xe033c` STH (0x10) | `0x40171186` `0xe0350` STH (0x10) | 0x10 |
| `0x40071190` `0xe0364` STH (0x0C) | `0x40171190` `0xe0378` STH (0x0C) | 0x0C |
| `0x40071192` `0xe038c` STH (0x1A) | `0x40171192` `0xe03a0` STH (0x1A) | 0x1A |
| `0x40071194` `0xe03b4` STH (0x18) | `0x40171194` `0xe03c8` STH (0x18) | 0x18 |
| `0x40071196` `0xe03dc` STH (0x0E) | `0x40171196` `0xe03f0` STH (0x0E) | 0x0E |
| `0x400711A0` `0xe031e` STH (0x05) | `0x401711A0` `0xe0332` STH (0x05) | 0x05 |
| `0x400711A6` `0xe0346` STH (0x10) | `0x401711A6` `0xe035a` STH (0x10) | 0x10 |
| `0x400711B0` `0xe036e` STH (0x0C) | `0x401711B0` `0xe0382` STH (0x0C) | 0x0C |
| `0x400711B2` `0xe0396` STH (0x1A) | `0x401711B2` `0xe03aa` STH (0x1A) | 0x1A |
| `0x400711B4` `0xe03be` STH (0x18) | `0x401711B4` `0xe03d2` STH (0x18) | 0x18 |
| `0x400711B6` `0xe03e6` STH (0x0D) | `0x401711B6` `0xe03fa` STH (0x0D) | 0x0D |
| `0x40072000` `0xe043c` STH (0x00) | `0x40172000` `0xe0446` STH (0x00) | 0x00 |
| `0x40072002` `0xe05d6` STH (0x04000) | `0x40172002` `0xe05e2` STH (0x04000) | 0x04000 |
| `0x40072018` `0xe05ea` LDUH (?) | `0x40172018` `0xe05fa` LDUH (?) | ? |
| `0x40072040` `0xe0452` STH (0x01630) | `0x40172040` `0xe045e` STH (0x01630) | 0x01630 |
| `0x40072042` `0xe0468` STH (0x40) | `0x40172042` `0xe0472` STH (0x40) | 0x40 |
| `0x40072044` `0xe047c` STH (0x08) | `0x40172044` `0xe0486` STH (0x08) | 0x08 |
| `0x40072046` `0xe0490` STH (0x00) | `0x40172046` `0xe049a` STH (0x00) | 0x00 |
| `0x40072050` `0xe04a6` STH (0x06880) | `0x40172050` `0xe04b2` STH (0x04880) | 0x04880, 0x06880 |
| `0x40072080` `0xe04be` STH (0x01505) | `0x40172080` `0xe04ca` STH (0x01505) | 0x01505 |
| `0x40072082` `0xe04d6` STH (0x00308) | `0x40172082` `0xe04e2` STH (0x00308) | 0x00308 |
| `0x40072084` `0xe04ee` STH (0x00300) | `0x40172084` `0xe04fa` STH (0x00300) | 0x00300 |
| `0x40072086` `0xe0506` STH (0x00608) | `0x40172086` `0xe0512` STH (0x00608) | 0x00608 |
| `0x40072088` `0xe051e` STH (0x00501) | `0x40172088` `0xe052a` STH (0x00501) | 0x00501 |
| `0x4007208A` `0xe0534` STH (0x05) | `0x4017208A` `0xe053e` STH (0x05) | 0x05 |
| `0x4007208C` `0xe054a` STH (0x02403) | `0x4017208C` `0xe0556` STH (0x01811) | 0x01811, 0x02403 |
| `0x4007208E` `0xe0562` STH (0x00101) | `0x4017208E` `0xe056e` STH (0x00101) | 0x00101 |
| `0x40072094` `0xe0578` STH (0x26) | `0x40172094` `0xe0582` STH (0x26) | 0x26 |
| `0x400720B0` `0xe058c` STH (0x04) | `0x401720B0` `0xe0596` STH (0x04) | 0x04 |
| `0x400720C0` `0xe05a2` STH (0x006DB) | `0x401720C0` `0xe05ae` STH (0x006DB) | 0x006DB |
| `0x400720E0` `0xe05bc` ST (0x01B77400) | `0x401720E0` `0xe05ca` ST (0x01B77400) | 0x01B77400 |
| `0x40073000` `0xe060c` STH (0x00) | `0x40173000` `0xe0616` STH (0x00) | 0x00 |
| `0x40073002` `0xe0676` STH (0x04000) | `0x40173002` `0xe0682` STH (0x04000) | 0x04000 |
| `0x40073018` `0xe068a` LDUH (?) | `0x40173018` `0xe069a` LDUH (?) | ? |
| `0x40073040` `0xe0622` STH (0x08000) | `0x40173040` `0xe062e` STH (0x08000) | 0x08000 |
| `0x40073042` `0xe0638` STH (0x00) | `0x40173042` `0xe0642` STH (0x00) | 0x00 |
| `0x40073044` `0xe064c` STH (0x00) | `0x40173044` `0xe0656` STH (0x00) | 0x00 |
| `0x40073046` `0xe0660` STH (0x00) | `0x40173046` `0xe066a` STH (0x00) | 0x00 |
| `0x40076000` `0xe06c4` STH (0x00) | `0x40176000` `0xe06ce` STH (0x00) | 0x00 |
| `0x40076002` `0xe070a` STH (0x04000) | `0x40176002` `0xe0716` STH (0x04000) | 0x04000 |
| `0x40076008` `0xe06ae` STH (0x08000) | `0x40176008` `0xe06ba` STH (0x08000) | 0x08000 |
| `0x40076018` `0xe071e` LDUH (?) | `0x40176018` `0xe072e` LDUH (?) | ? |
| `0x40076040` `0xe06da` STH (0x08000) | `0x40176040` `0xe06e6` STH (0x08000) | 0x08000 |
| `0x40076050` `0xe06f2` STH (0x08000) | `0x40176050` `0xe06fe` STH (0x08000) | 0x08000 |
| `0x40077000` `0xe0742` STH (0x08000); `0xe0758` STH (0x00) | `0x40177000` `0xe074e` STH (0x08000); `0xe0762` STH (0x00) | 0x00, 0x08000 |
| `0x40077002` `0xe076e` STH (0x04000) | `0x40177002` `0xe077a` STH (0x04000) | 0x04000 |
| `0x40077018` `0xe0782` LDUH (?) | `0x40177018` `0xe0792` LDUH (?) | ? |
| `0x40078000` `0xe07bc` STH (0x00) | `0x40178000` `0xe07c6` STH (0x00) | 0x00 |
| `0x40078002` `0xe0852` STH (0x04000) | `0x40178002` `0xe085e` STH (0x04000) | 0x04000 |
| `0x40078008` `0xe07a6` STH (0x08000) | `0x40178008` `0xe07b2` STH (0x08000) | 0x08000 |
| `0x40078018` `0xe0866` LDUH (?) | `0x40178018` `0xe0876` LDUH (?) | ? |
| `0x400780A2` `0xe07d2` STH (0x08000) | `0x401780A2` `0xe07de` STH (0x08000) | 0x08000 |
| `0x400780A4` `0xe07e8` ST (0x40) | `0x401780A4` `0xe07f2` ST (0x40) | 0x40 |
| `0x400780C2` `0xe07fe` STH (0x08000) | `0x401780C2` `0xe080a` STH (0x08000) | 0x08000 |
| `0x400780C4` `0xe0814` ST (0x40) | `0x401780C4` `0xe081e` ST (0x40) | 0x40 |
| `0x400780C8` `0xe0828` STH (0x00) | `0x401780C8` `0xe0832` STH (0x00) | 0x00 |
| `0x400780CA` `0xe083c` STH (0x00) | `0x401780CA` `0xe0846` STH (0x00) | 0x00 |

`[unknown]` What these two mirrored register banks control (clock generator,
bus/chip-select controller, or other), and why each value is written: SoC hardware
manual or a D3200 peripheral model; would also settle with runtime reads of those
addresses (not performed). `[code]` No branch in this block depends on a value
read back from these addresses.

### A.4 Flash command addresses, `0x40000`, `0xDFFFC`, vector table `[code]`

`[code]` `0x40AAA` and `0x40554` are halfword command addresses in the flash
routines (6 and 3 `LDI:20` sites in ramcode.asm; 6 and 3 in resident.asm):
`0x80081D4C/5C/64` and `0x80081DB0/C0/E3E` → `0x40AAA`;
`0x80081D54/6C/B2` → `0x40554`. Full `0x80081D46`–`0x80081E44` instruction
sequence:


| site | instruction | resolved address |
|---|---|---|
| `0x80081d4c` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081d50` | `LDI:8 #0xAA,R1` | — |
| `0x80081d52` | `STH R1,@R0` | `0x00040AAA` |
| `0x80081d54` | `LDI:20 #0x40554,R0` | — |
| `0x80081d58` | `LDI:8 #0x55,R1` | — |
| `0x80081d5a` | `STH R1,@R0` | `0x00040554` |
| `0x80081d5c` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081d60` | `LDI:8 #0x80,R1` | — |
| `0x80081d62` | `STH R1,@R0` | `0x00040AAA` |
| `0x80081d64` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081d68` | `LDI:8 #0xAA,R1` | — |
| `0x80081d6a` | `STH R1,@R0` | `0x00040AAA` |
| `0x80081d6c` | `LDI:20 #0x40554,R0` | — |
| `0x80081d70` | `LDI:8 #0x55,R1` | — |
| `0x80081d72` | `STH R1,@R0` | `0x00040554` |
| `0x80081d76` | `LDI:8 #0x30,R1` | — |
| `0x80081d78` | `STH R1,@R0` | — |
| `0x80081d7c` | `LDI:20 #0x0FFFF,R5` | — |
| `0x80081d80` | `CALL 0x80081DE2` | — |
| `0x80081d86` | `CMP #0x0,R0` | — |
| `0x80081d88` | `BNE 0x80081D8C` | — |
| `0x80081d8a` | `CALL 0x80081E34` | — |
| `0x80081d9c` | `LDUH @(R14,0x0E),R0` | — |
| `0x80081d9e` | `LDI:20 #0x0FFFF,R1` | — |
| `0x80081da2` | `CMP R1,R0` | — |
| `0x80081da4` | `BNE 0x80081DAA` | — |
| `0x80081da6` | `LDI:8 #0x01,R4` | — |
| `0x80081da8` | `BRA 0x80081DDA` | — |
| `0x80081daa` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081dae` | `LDI:8 #0xAA,R1` | — |
| `0x80081db0` | `STH R1,@R0` | `0x00040AAA` |
| `0x80081db2` | `LDI:20 #0x40554,R0` | — |
| `0x80081db6` | `LDI:8 #0x55,R1` | — |
| `0x80081db8` | `STH R1,@R0` | `0x00040554` |
| `0x80081dba` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081dbe` | `LDI:8 #0xA0,R1` | — |
| `0x80081dc0` | `STH R1,@R0` | `0x00040AAA` |
| `0x80081dc2` | `LDUH @(R14,0x0E),R0` | — |
| `0x80081dc6` | `STH R0,@R1` | — |
| `0x80081dca` | `LDUH @(R14,0x0E),R5` | — |
| `0x80081dcc` | `CALL 0x80081DE2` | — |
| `0x80081dd2` | `CMP #0x0,R0` | — |
| `0x80081dd4` | `BNE 0x80081DD8` | — |
| `0x80081dd6` | `CALL 0x80081E34` | — |
| `0x80081de8` | `BRA 0x80081E2A` | — |
| `0x80081dec` | `LDUH @R0,R0` | — |
| `0x80081dee` | `STH R0,@(R14,-0x002)` | — |
| `0x80081df0` | `LDUH @(R14,-0x002),R0` | — |
| `0x80081df2` | `LDUH @(R14,0x0E),R1` | — |
| `0x80081df4` | `LDI:8 #0x80,R2` | — |
| `0x80081df6` | `AND R2,R0` | — |
| `0x80081df8` | `LDI:8 #0x80,R2` | — |
| `0x80081dfa` | `AND R2,R1` | — |
| `0x80081dfc` | `CMP R1,R0` | — |
| `0x80081dfe` | `BNE 0x80081E04` | — |
| `0x80081e00` | `LDI:8 #0x01,R4` | — |
| `0x80081e02` | `BRA 0x80081E2C` | — |
| `0x80081e04` | `LDUH @(R14,-0x002),R0` | — |
| `0x80081e06` | `LDI:8 #0x20,R1` | — |
| `0x80081e08` | `AND R1,R0` | — |
| `0x80081e0a` | `BEQ 0x80081E2A` | — |
| `0x80081e0e` | `LDUH @R0,R0` | — |
| `0x80081e10` | `STH R0,@(R14,-0x002)` | — |
| `0x80081e12` | `LDUH @(R14,-0x002),R0` | — |
| `0x80081e14` | `LDUH @(R14,0x0E),R1` | — |
| `0x80081e16` | `LDI:8 #0x80,R2` | — |
| `0x80081e18` | `AND R2,R0` | — |
| `0x80081e1a` | `LDI:8 #0x80,R2` | — |
| `0x80081e1c` | `AND R2,R1` | — |
| `0x80081e1e` | `CMP R1,R0` | — |
| `0x80081e20` | `BNE 0x80081E26` | — |
| `0x80081e22` | `LDI:8 #0x01,R4` | — |
| `0x80081e24` | `BRA 0x80081E2C` | — |
| `0x80081e26` | `LDI:8 #0x00,R4` | — |
| `0x80081e28` | `BRA 0x80081E2C` | — |
| `0x80081e2a` | `BRA 0x80081DEA` | — |
| `0x80081e38` | `LDI:20 #0x40AAA,R0` | — |
| `0x80081e3c` | `LDI:8 #0xF0,R1` | — |
| `0x80081e3e` | `STH R1,@R0` | `0x00040AAA` |

`[code]` Role proven from the bytes: `0x80081D46` sector-erase command
(`0xAA`→`0x40AAA`, `0x55`→`0x40554`, `0x80`→`0x40AAA`, `0xAA`/`0x55` again,
`0x30`→sector address, `CALL 0x80081DE2` poll, `R5=0xFFFF`); `0x80081D96`
halfword program (`0xAA`, `0x55`, `0xA0`→`0x40AAA`, `0x80081DC6 STH R0,@R1`,
`CALL 0x80081DE2`, and a fast exit `R4=1` when the halfword is already `0xFFFF`
at `0x80081D9C`–`0x80081DA8`); `0x80081DE2` status poll (`AND #0x80`, `AND
#0x20`, second read, `CMP`, `BNE`, `BRA` loop, `R4=1`/`0`);
`0x80081E34` read-mode reset (`0x80081E3C LDI:8 #0xF0,R1`,
`0x80081E3E STH R1,@0x40AAA`). `0x80081E46` / `0x80081E60` are the L830
erase/write wrappers (`R4=0xE0000`, `R5=0x20000`). `[code]`
`0x80081D02` blank check uses halfword `0xFFFF`; `0x80081CC0` is the post-write
verify; `0x80081C04` erase-range loop; `0x80081C5E` write/program-range routine
(cross-checked with `RECOVERY-DEEP.md` §1.4/§5, not restated).

`[code]` Other flash/absolute constants: `LDI:20 #0x40000` at 9 ramcode sites
(`0x80081660`, `0x80081686`, `0x800816D2`, `0x800816F0`, `0x800838FE`,
`0x80083928`, `0x8008393E`, `0x80083DF8`, `0x80084A9E`),
`LDI:32 #0x00100000` (erase/write ranges), `LDI:32 #0x00C80000` (R830 size),
`LDI:20 #0x20000` (sector size and L830 size), `LDI:20 #0xE0000` (`0x800817FC`,
`0x80081816`), `LDI:20 #0xDFFFC` at `0xE028E`, `0x80081948` (word read at
`0xE0292`, `0x8008194C`, `0xE2AC8`), `LDI:32 #0x0000FFC00` at `0xE0BD2`
(vector copy source), `0x000E0000` as the word stored at `0xFFFFC` (§D).

### A.5 `0xB0` peripheral and other small absolute addresses `[code]`

`[code]` `0xB0` appears as `LDI:8 #0xB0,R4` four times in resident.asm
(`0xE2734`, `0xE2758`, `0xE28DE`, `0xE2902`) and four in ramcode.asm
(`0x800815B8`, `0x800815DC`, `0x80081762`, `0x80081786`) — these four are
`EXTSB R4; ADD R14,R4`, i.e. **stack-frame offsets, not I/O**. The actual `0xB0`
peripheral accesses are `DMOVB R13,@0xB0` at `0x80082868`/`0x800828A6`
(resident `0xE39E4`/`0xE3A22`), plus byte bit-ops/STB resolving to `0x000000B0`.
`[code]` `0x8008283E` sets bit 4 (`BORH #0x1`), `0x8008284E` clears it (`BANDH
#0xE`); `0x8008285E` clears bit 4 then `DMOVB R13(=0x40),@0xB0`;
`0x80082898` serial loop issues `DMOVB R13(=0x43),@0xB0`; `0x800828F0`
initialises `0xB0` (STB 0, STB 0x0C to `0xB0+0x0D`, `BORH #0x8`, STB 0x45 to
`0xB0+1`, STB 0 to `0xB0+3`); `0x80082836` `DMOVB R13(=0x0F),@0xBD`.
`[code]` `0x80082B2C`/`0x80082B34`, `0x80082D5A`/`0x80082D62`,
`0x80082E54`/`0x80082E5C`, `0x80082F4E`/`0x80082F56` use
`BANDL #0xD` / `BORL #0x2` on `0xB0` (clear/set low-nibble bit 1).

`[code]` All distinct *resolved* small absolute addresses (`; 0x00......`
annotations), with sites in both images:


| address | sites (ramcode) | mnemonics | sites (resident) |
|---|---|---|---|
| `0x000000` | `0x80087b7a`, `0x80087b80`, `0x80087ef0`, `0x80089170`, `0x8008b5fe`, `0x8008b60c`, `0x8008b618`, `0x8008b622`, `0x8008b62c`, `0x8008b636`, `0x8008b640`, `0x8008b64a`, `0x8008b714`, `0x8008b72a`, `0x8008b734`, `0x8008b73e`, `0x8008b748`, `0x8008b752`, `0x8008b772`, `0x8008b7f8`, `0x8008b814`, `0x8008b836` | LDUB, STB | `0xe8cf6`, `0xe8cfc`, `0xe906c`, `0xea2ec`, `0xec77a`, `0xec788`, `0xec794`, `0xec79e`, `0xec7a8`, `0xec7b2`, `0xec7bc`, `0xec7c6`, `0xec890`, `0xec8a6`, `0xec8b0`, `0xec8ba`, `0xec8c4`, `0xec8ce`, `0xec8ee`, `0xec974`, `0xec990`, `0xec9b2` |
| `0x000001` | `0x8008193a`, `0x8008b6ee`, `0x8008b6fe`, `0x8008b7c8`, `0x8008b7d4`, `0x8008ba30` | JMP, LDUB | `0xe2ab6`, `0xec86a`, `0xec87a`, `0xec944`, `0xec950`, `0xecbac` |
| `0x00001A` | `0x80087da2` | BORH | `0xe8f1e` |
| `0x000040` | `0x80082910`, `0x8008296e`, `0x800829ba`, `0x80082aa8`, `0x80082b94`, `0x80083058`, `0x80083584` | BANDH | `0xe3a8c`, `0xe3aea`, `0xe3b36`, `0xe3c24`, `0xe3d10`, `0xe41d4`, `0xe4700` |
| `0x000041` | `0x800819fa`, `0x80081b9c`, `0x8008295c`, `0x8008297e`, `0x8008299c`, `0x800829ca`, `0x80082a92`, `0x80082ab8`, `0x80082b7e`, `0x80082ba4`, `0x80083036`, `0x8008306c` | BANDH, BORH, STB | `0xe2b76`, `0xe2d18`, `0xe3ad8`, `0xe3afa`, `0xe3b18`, `0xe3b46`, `0xe3c0e`, `0xe3c34`, `0xe3cfa`, `0xe3d20`, `0xe41b2`, `0xe41e8` |
| `0x000042` | `0x80081a66`, `0x80081a72`, `0x80081a7a`, `0x80081a86`, `0x8008296c`, `0x800829ac`, `0x800829b8`, `0x80082aa2`, `0x80082b8e`, `0x80083046`, `0x80083052` | BORL, LDUB, STB | `0xe2be2`, `0xe2bee`, `0xe2bf6`, `0xe2c02`, `0xe3ae8`, `0xe3b28`, `0xe3b34`, `0xe3c1e`, `0xe3d0a`, `0xe41c2`, `0xe41ce` |
| `0x0000B0` | `0x80082846`, `0x80082856`, `0x8008291a`, `0x80082922`, `0x80082b2c`, `0x80082b34`, `0x80082d5a`, `0x80082d62`, `0x80082e54`, `0x80082e5c`, `0x80082f4e`, `0x80082f56`, `0x800830be`, `0x80083168`, `0x80083170` | BANDH, BANDL, BORH, BORL, STB | `0xe39c2`, `0xe39d2`, `0xe3a96`, `0xe3a9e`, `0xe3ca8`, `0xe3cb0`, `0xe3ed6`, `0xe3ede`, `0xe3fd0`, `0xe3fd8`, `0xe40ca`, `0xe40d2`, `0xe423a`, `0xe42e4`, `0xe42ec` |
| `0x0000F1` | `0x800819fe`, `0x80081ba4` | STB | `0xe2b7a`, `0xe2d20` |
| `0x000100` | `0x8008293e`, `0x80082b2a`, `0x80082db6`, `0x80082eb4`, `0x80082f82`, `0x800830f6`, `0x80083132`, `0x8008313a`, `0x800831a4` | ST | `0xe3aba`, `0xe3ca6`, `0xe3f32`, `0xe4030`, `0xe40fe`, `0xe4272`, `0xe42ae`, `0xe42b6`, `0xe4320` |
| `0x00010E` | `0x80082948`, `0x80082bb4`, `0x80082dd2`, `0x80082edc`, `0x80082f9e`, `0x80083084`, `0x80083088`, `0x8008308c`, `0x80083108`, `0x80083124`, `0x80083128`, `0x8008312c`, `0x8008314c`, `0x8008319e`, `0x80083374`, `0x800833c6`, `0x800833f6`, `0x8008347a`, `0x800834fc`, `0x800835a0` | STH | `0xe3ac4`, `0xe3d30`, `0xe3f4e`, `0xe4058`, `0xe411a`, `0xe4200`, `0xe4204`, `0xe4208`, `0xe4284`, `0xe42a0`, `0xe42a4`, `0xe42a8`, `0xe42c8`, `0xe431a`, `0xe44f0`, `0xe4542`, `0xe4572`, `0xe45f6`, `0xe4678`, `0xe471c` |
| `0x0003E0` |  | ST | `0xe0ad8` |
| `0x0003E3` |  | STB | `0xe0ae8` |
| `0x0003E7` |  | STB | `0xe0ae0` |
| `0x000440` | `0x80081a02` | STB | `0xe2b7e` |
| `0x000481` |  | STB | `0xe00e6` |
| `0x000482` |  | STB | `0xe00ee` |
| `0x000488` |  | STB | `0xe00f6` |
| `0x000489` |  | STB | `0xe00fe` |
| `0x00048A` |  | STB | `0xe0106` |
| `0x000600` |  | ST | `0xe0022` |
| `0x000604` |  | ST | `0xe0042` |
| `0x000608` |  | ST | `0xe0062` |
| `0x00060C` |  | ST | `0xe0082` |
| `0x000610` |  | ST | `0xe00a2` |
| `0x000614` |  | ST | `0xe00c2` |
| `0x000640` |  | ST | `0xe002a` |
| `0x000644` |  | ST | `0xe004a` |
| `0x000648` |  | ST | `0xe006a` |
| `0x00064C` |  | ST | `0xe008a` |
| `0x000650` |  | ST | `0xe00aa` |
| `0x000654` |  | ST | `0xe00ca` |
| `0x000680` |  | ST | `0xe0036` |
| `0x000684` |  | ST | `0xe0056` |
| `0x000688` |  | ST | `0xe0076` |
| `0x00068C` |  | ST | `0xe0096` |
| `0x000690` |  | ST | `0xe00b6` |
| `0x000694` |  | ST | `0xe00d6` |
| `0x0006F8` |  | ST | `0xe00de` |
| `0x0007EF` | `0x80081bb8` | STB | `0xe2d34` |
| `0x040554` | `0x80081d5a`, `0x80081d72`, `0x80081db8` | STH | `0xe2ed6`, `0xe2eee`, `0xe2f34` |
| `0x040AAA` | `0x80081d52`, `0x80081d62`, `0x80081d6a`, `0x80081db0`, `0x80081dc0`, `0x80081e3e` | STH | `0xe2ece`, `0xe2ede`, `0xe2ee6`, `0xe2f2c`, `0xe2f3c`, `0xe2fba` |
| `0x0DFFFC` | `0x8008194c` | LD | `0xe0292`, `0xe2ac8` |
| `0x0E0BFC` |  | CALL | `0xe0f7c` |

`[code]` Values written there include `0x1F` to `0x440` (`0x80081A02`),
`0x00` to `0x41`/`0xF1` (`0x800819FA`/`0x800819FE`), `0x10` to `0x7EF`
(`0x80081BB8`), `0x12` to `0x448` (`0xE0BFC`–`0xE0C04` per
`0-parent-syscall-proof.md`), `0x249EF` to `0x00000100` (`0x80082934`–`0x8008293E`,
`0x80082B20`–`0x80082B2A`), `0x0B`/`0x00`/`0x20`… to `0x0000010E` (20 `STH` sites).
`[code]` `0x6B000000` appears as `LDI:32` in `0x800819EA` and as `AND R0,@R6 ;
0x6B000000` at `0x80081AA6`/`0x80081AAE` (resident `0xE2C22`/`0xE2C2A`).

`[unknown]` The device behind `0xB0`, `0xBD`, `0x40`, `0x41`, `0x42`, `0x100`,
`0x10E`, `0x440`, `0x7EF`, `0x6B000000`, `0x0046F`, `0x00448`, `0x048`, `0x04E`:
SoC register manual or a D3200 peripheral model; runtime reads (not performed).
`[unknown]` Whether the `; 0x00000000` / `; 0x00000001` annotations represent real
address-0 traffic or zero-valued registers in vdev propagation: settle by tracing
the actual register state in an emulator run.

### A.6 `0x8000....` codes, `0x8008....` / `0x8009....` RAM `[code]`

`[code]` Complete census of the 28 distinct `LDI:32 #0x8000xxxx` constants in
ramcode.asm (96 sites; identical 28/96 in resident.asm). These are 32-bit
driver/FS return codes loaded into `R4` (or `R0`/`R1`/`R5`/`R8`) before a
`BRA`/`JMP`/`RET` or a `CMP`; the µITRON `ErrorCode` enum in the emulator
(`com.nikonhacker.itron.ErrorCode`) uses small negative values (`0xffffffdf`,
`0xffffffc1`, …), i.e. **these are not that enum**. Only `0x80001006` is directly
compared by the card task (`0x80081516`–`0x8008151E`, see §B.3).


| code | n | sites (ramcode) |
|---|---|---|
| `0x80000000` | 6 | `0x80083d92`, `0x80083da6`, `0x80083dbe`, `0x80083e94`, `0x800851b4`, `0x800852ea` |
| `0x80000002` | 1 | `0x8008a174` |
| `0x80000010` | 9 | `0x80088e28`, `0x80089894`, `0x80089974`, `0x80089a36`, `0x80089b58`, `0x80089c02`, `0x80089d8c`, `0x80089f50`, `0x8008a0c2` |
| `0x80000030` | 3 | `0x800894c8`, `0x8008a1d0`, `0x8008a278` |
| `0x80000061` | 1 | `0x8008aa72` |
| `0x80000111` | 2 | `0x80088e0e`, `0x80088e32` |
| `0x80000900` | 1 | `0x8008b146` |
| `0x80000901` | 2 | `0x80087f68`, `0x80087fe8` |
| `0x80000903` | 2 | `0x80089218`, `0x80089390` |
| `0x80000904` | 1 | `0x8008996c` |
| `0x80001000` | 1 | `0x80089dfc` |
| `0x80001001` | 4 | `0x80089e50`, `0x8008a0a0`, `0x8008a122`, `0x8008b5e2` |
| `0x80001003` | 2 | `0x8008b568`, `0x8008b5a4` |
| `0x80001004` | 1 | `0x800895d8` |
| `0x80001005` | 4 | `0x8008964c`, `0x8008b3c2`, `0x8008b4ac`, `0x8008b53a` |
| `0x80001006` | 11 | `0x80081516`, `0x8008abfa`, `0x8008ac46`, `0x8008adbe`, `0x8008adf6`, `0x8008b32a`, `0x8008b33e`, `0x8008b34e`, `0x8008b35e`, `0x8008b36e`, `0x8008b37e` |
| `0x80002000` | 4 | `0x80087e22`, `0x80087e4c`, `0x800890d2`, `0x800890f2` |
| `0x80002001` | 2 | `0x80087e0a`, `0x800890ba` |
| `0x80002010` | 20 | `0x800881ec`, `0x80088440`, `0x800884e6`, `0x80088a56`, `0x80088a64`, `0x80088a7c`, `0x80088a8c`, `0x80088a98`, `0x80088ba2`, `0x80088d22`, `0x80088d88`, `0x80088d90`, `0x80088d98`, `0x80088da0`, `0x80088e62`, `0x80088f68`, `0x80089300`, `0x8008b0e4`, `0x8008b0fc`, `0x8008b112` |
| `0x80002011` | 5 | `0x8008b20a`, `0x8008b21e`, `0x8008b236`, `0x8008b248`, `0x8008b2ee` |
| `0x80005000` | 2 | `0x80088b3c`, `0x80089660` |
| `0x80005001` | 6 | `0x800898fc`, `0x80089942`, `0x80089a9e`, `0x80089ae4`, `0x80089c88`, `0x80089cfe` |
| `0x80005010` | 1 | `0x8008baf8` |
| `0x80005011` | 1 | `0x8008bab4` |
| `0x80005012` | 1 | `0x8008bb2c` |
| `0x80005013` | 1 | `0x80088b4e` |
| `0x80005014` | 1 | `0x8008b288` |
| `0x80006100` | 1 | `0x8008b29e` |

`[code]` `0x8008....` constants are code/data pointers inside the copied image
(e.g. `0x80081C04`, `0x80081C5E`, `0x80081D46`, `0x80081E7C`, `0x80082882`,
`0x800832D8`, `0x80087486`, `0x8008BDAC`, `0x8008C0FC`); `0x8009....` constants
are kernel/RAM state words (`0x80095500`, `0x80095504`, `0x80095508`,
`0x8009551B`, `0x8009551F`, `0x80095520`, `0x80095630`…`0x80095654`,
`0x8009577C`, `0x80095780`, `0x80095B80`, `0x80095BE0`). `[code]` Highest
reference counts: `0x8009551F` (84 annotated accesses, 16 LDI sites),
`0x80095500` (69, 47), `0x80087486` (48), `0x800874B4` (35), `0x80095504` (33,
25), `0x8009551B` (32, 10), `0x80095444` (28).

`[code]` `LDI:32` class census (distinct constants / sites) across the three
images:


| class (value >> 24) | resident distinct/sites | ramcode distinct/sites | kernel distinct/sites |
|---|---|---|---|
| `0x00` | 47/127 | 27/105 | 7/9 |
| `0x01` | 11/25 | 8/21 | 0/0 |
| `0x02` | 4/8 | 2/6 | 0/0 |
| `0x03` | 2/3 | 1/2 | 0/0 |
| `0x04` | 1/3 | 1/3 | 0/0 |
| `0x06` | 3/8 | 3/8 | 0/0 |
| `0x07` | 3/8 | 3/8 | 0/0 |
| `0x08` | 1/2 | 1/2 | 0/0 |
| `0x09` | 2/3 | 1/2 | 0/0 |
| `0x0A` | 1/2 | 1/2 | 0/0 |
| `0x0C` | 1/3 | 1/3 | 0/0 |
| `0x0D` | 2/6 | 2/6 | 0/0 |
| `0x10` | 4/14 | 4/14 | 0/0 |
| `0x12` | 2/2 | 2/2 | 0/0 |
| `0x13` | 1/1 | 1/1 | 0/0 |
| `0x19` | 2/2 | 2/2 | 0/0 |
| `0x20` | 2/6 | 2/6 | 0/0 |
| `0x21` | 1/1 | 1/1 | 0/0 |
| `0x23` | 1/1 | 1/1 | 0/0 |
| `0x26` | 1/1 | 1/1 | 0/0 |
| `0x29` | 1/2 | 1/2 | 0/0 |
| `0x2A` | 1/2 | 1/2 | 0/0 |
| `0x30` | 1/2 | 1/2 | 0/0 |
| `0x33` | 1/2 | 1/2 | 0/0 |
| `0x37` | 1/2 | 1/2 | 0/0 |
| `0x3F` | 1/1 | 1/1 | 0/0 |
| `0x40` | 132/139 | 1/6 | 0/0 |
| `0x50` | 86/128 | 5/33 | 0/0 |
| `0x64` | 5/177 | 5/177 | 0/0 |
| `0x6B` | 1/1 | 1/1 | 0/0 |
| `0x70` | 1/1 | 0/0 | 0/0 |
| `0x71` | 1/1 | 0/0 | 0/0 |
| `0x7F` | 3/3 | 1/1 | 0/0 |
| `0x80` | 376/1379 | 326/1235 | 45/131 |
| `0x88` | 5/8 | 5/8 | 0/0 |
| `0x9B` | 2/2 | 2/2 | 0/0 |
| `0xBF` | 1/1 | 1/1 | 0/0 |
| `0xC7` | 3/4 | 2/3 | 0/0 |
| `0xCD` | 1/2 | 1/2 | 0/0 |
| `0xCF` | 2/7 | 1/6 | 1/1 |
| `0xDF` | 1/2 | 1/2 | 0/0 |
| `0xEF` | 1/2 | 1/2 | 0/0 |
| `0xF1` | 2/5 | 2/5 | 0/0 |
| `0xFE` | 1/1 | 1/1 | 0/0 |
| `0xFF` | 60/118 | 57/115 | 2/2 |

`[code]` No `0x9Dxxxxxxxx` constant occurs in any of the three images
(0 distinct LDI constants, 0 annotated addresses in the 0x9D class). `0x9D380020`
is a **harness** sentinel: `tools/fr-harness/PlayProof.java:16`,
`DecodeLoopProof.java:27`, `ChainProof.java:31` etc. define `STOP = 0x9D380020`,
`TRAMP = 0x9D380000`, `SP0 = 0x9D390000`; it is not a loader hardware address.
`[emulator]` `0x9D380020` appeared as `BREAKCONDITION pc=…` in earlier harness
runs (`RECOVERY-DEEP.md` §1.4). `[unknown]` Any `0x9D...` RAM use is in the main
firmware, outside these three images; settle with main-image analysis (not this
census).

### A.7 `0x80200000` and `0x80800000` RAM areas `[code]`

`[code]` `0x80800000` occurs 5 times in ramcode.asm (`0x80081608`, `0x800816C4`,
`0x800816F4`, `0x800817AC`, `0x8008181A`) and 5 times in resident.asm
(`0xE2784`, `0xE2840`, `0xE2870`, `0xE2928`, `0xE2996`): it is the `R5`/`R6`
source buffer for the read/program-verify calls (`0x80088AFE`, `0x80081C5E`).
`[code]` Full `0x8020....` census (42 distinct LDI constants, 195 sites; 28
distinct annotated addresses):


| address | LDI:32 sites | resolved accesses (mnemonic counts) |
|---|---|---|
| `0x80200000` | 2: `0x80081e80`, `0x80081f0a` | — |
| `0x80200030` | 3: `0x80089654`, `0x8008b448`, `0x8008b4a0` | LD×3, ST×2 |
| `0x80200034` | 5: `0x800895c6`, `0x80089640`, `0x8008b3b2`, `0x8008b498`, `0x8008b52c` | LD×5, ST×1 |
| `0x80200038` | 3: `0x80081592`, `0x80081744`, `0x80081974` | LD×1, ST×7 |
| `0x8020003c` | 1: `0x80081482` | — |
| `0x80200054` | 1: `0x8008147c` | LD×2 |
| `0x80200058` | 1: `0x80081470` | LD×3 |
| `0x8020005c` | 1: `0x80081f34` | — |
| `0x8020007c` | 2: `0x80081ec0`, `0x8008210a` | LDUH×2, STH×1 |
| `0x80200084` | 1: `0x80082240` | — |
| `0x802000b4` | 3: `0x800821a2`, `0x800821f4`, `0x8008254a` | LDUH×3, STH×2 |
| `0x802000c0` | 2: `0x8008230a`, `0x800846a4` | BANDH×1, BTSTH×1 |
| `0x802000cc` | 3: `0x800831c4`, `0x80083216`, `0x80083304` | — |
| `0x802000d4` | 3: `0x800831d2`, `0x8008328c`, `0x800832e6` | — |
| `0x802000f8` | 3: `0x80082af0`, `0x80082af8`, `0x800832c2` | LD×2, ST×1 |
| `0x802000fc` | 3: `0x80082c38`, `0x80082fca`, `0x80083270` | LD×2, ST×1 |
| `0x80200100` | 1: `0x8008355c` | LDUB×1, STB×1 |
| `0x80200101` | 1: `0x800829f8` | LDUB×1 |
| `0x80200102` | 1: `0x800829f2` | LDUB×1, STB×1 |
| `0x80200103` | 2: `0x80082c74`, `0x80082f02` | — |
| `0x80200203` | 1: `0x80082c68` | — |
| `0x80200303` | 2: `0x80082b18`, `0x80082c6e` | LDUB×2, STB×2 |
| `0x80200304` | 2: `0x80082c0a`, `0x80082ef6` | LDUB×2, STB×2 |
| `0x80200305` | 4: `0x80082c4e`, `0x80082d20`, `0x80082d32`, `0x80082d44` | LDUB×3, STB×1 |
| `0x80200306` | 3: `0x80082bf2`, `0x80082efc`, `0x8008338e` | LDUB×7, STB×2 |
| `0x80200307` | 6: `0x80082a7e`, `0x80082bfe`, `0x80082cc4`, `0x80082ce0`, `0x80082cfe`, `0x80082d0c` | LDUB×8, STB×2 |
| `0x80200308` | 4: `0x80082a6e`, `0x80082cb8`, `0x8008325e`, `0x8008340e` | LDUB×7, STB×2 |
| `0x80200309` | 3: `0x80082bf8`, `0x80082f0c`, `0x80083264` | LDUB×4, STB×2 |
| `0x8020030a` | 2: `0x80082bec`, `0x8008337e` | LDUB×4, STB×1 |
| `0x8020030b` | 2: `0x800829ec`, `0x80082a78` | LDUB×4, STB×3 |
| `0x8020030c` | 8: `0x80082960`, `0x800829a0`, `0x80082a96`, `0x80082b72`, `0x80082b82`, `0x80083016`, `0x8008303a`, `0x8008356c` | LDUB×2, STB×6 |
| `0x8020030d` | 10: `0x80082b0a`, `0x80082d52`, `0x80082f46`, `0x800830a8`, `0x80083398`, `0x800833fa`, `0x80083440`, `0x8008348e`, `0x80083508`, `0x800835ac` | LDUB×1, STB×9 |
| `0x80200310` | 1: `0x800835d4` | ST×1 |
| `0x80200334` | 2: `0x80087eac`, `0x8008a3f6` | LD×1, ST×1 |
| `0x80200338` | 4: `0x800890da`, `0x80089118`, `0x8008917e`, `0x8008b1ac` | — |
| `0x80200340` | 5: `0x80087e34`, `0x80087e74`, `0x800889d2`, `0x800897ee`, `0x8008b194` | — |
| `0x802003d0` | 4: `0x800896d8`, `0x8008af3c`, `0x8008af5c`, `0x8008afb8` | — |
| `0x80200498` | 4: `0x80089784`, `0x8008aec4`, `0x8008aee2`, `0x8008b02a` | — |
| `0x802004a8` | 7: `0x8008a550`, `0x8008a5c6`, `0x8008a6d4`, `0x8008a74a`, `0x8008a92a`, `0x8008aa4c`, `0x8008ae2c` | — |
| `0x802004f0` | 5: `0x8008a3e2`, `0x8008ae1a`, `0x8008aeb2`, `0x8008af22`, `0x8008af74` | LD×4, ST×1 |
| `0x802004f4` | 68: `0x80087f34`, `0x80087fb4`, `0x80088018`, `0x800880c8`, `0x80088124`, `0x80088176`, `0x800881aa`, `0x8008820a`, `0x800882c6`, `0x80088354`, `0x800884fc`, `0x80088560`, `0x80088612`, `0x80088622`, `0x80088680`, `0x8008868e`, `0x800887e6`, `0x800889fe`, `0x80088b5a`, `0x80088bb0`, `0x80088c82`, `0x80088d56`, `0x80088db0`, `0x80088e72`, `0x80088f76`, `0x80089006`, `0x800891ea`, `0x80089316`, `0x80089418`, `0x80089452`, `0x80089590`, `0x800895ce`, `0x8008966a`, `0x800896ba`, `0x800896ec`, `0x80089846`, `0x800899ba`, `0x80089b00`, `0x80089ba2`, `0x80089cb8`, `0x80089d30`, `0x80089e60`, `0x80089f78`, `0x8008a044`, `0x8008a1b0`, `0x8008a22c`, `0x8008a2ea`, `0x8008a412`, `0x8008a4f8`, `0x8008a67c`, `0x8008a7fa`, `0x8008a892`, `0x8008a8ea`, `0x8008aa60`, `0x8008aafa`, `0x8008ac9c`, `0x8008ae26`, `0x8008b01a`, `0x8008b094`, `0x8008b170`, `0x8008b1c6`, `0x8008b45a`, `0x8008b4ec`, `0x8008b546`, `0x8008b57e`, `0x8008ba98`, `0x8008bacc`, `0x8008bb10` | — |
| `0x80200554` | 6: `0x8008961e`, `0x80089686`, `0x8008b3ca`, `0x8008b404`, `0x8008b470`, `0x8008b492` | LD×7 |

`[code]` `0x80200038` is a step/blink counter (§B.4); `0x80200058`/`0x80200054`
are the R8/R10 pointer slots of the card task (`0x80081470`, `0x8008147C`); `0x80200300`–`0x8020030D` are serial
protocol bytes; `0x802004F4` is a 0x60-stride table base (68 references); the
area `0x80200038`–`0x80200558` is zero-filled by the resident copy loops
(`RESIDENT-CODE.md` §2, not restated).

### A.8 Kernel-code copy block (`0xE0D34`–`0xE20C4` at run `0x800800E0`) `[code]`

`[code]` 82 distinct `LDI` constants / 321 sites; **no** `0x5000....`,
`0x6400....`, `0x40......`, `0x8020....`, `0x9D......` or `0x8000xxxx` error-code
constants. All large constants are kernel tables/state/code pointers:
`0x80080000`, `0x8008000C` (6 sites), `0x80080080`, `0x800800A4`, `0x800800C8`…
`0x80081380`, `0x80087DA2`, `0x80095520` (22), `0x80095652` (10),
`0x80095780` (7), `0x80095B80`. `[code]` One call out of the kernel into resident
ROM: `0x80080322 LDI:32 #0x000E0BFC,R12`, `0x80080328 CALL @R12`.
`[code]` 33 `DMOV*` sites in the kernel disassembly (mostly
`DMOVB R13,@0x44` and `DMOVB @0x44,R13`, 7 each), plus `DMOVB @R13+,@0x0E` at
`0x80081386`, `DMOVH @0x022,R13` at `0x80081390`. `[code]` 15 `BTST*` sites in
the kernel (e.g. `0x80080278 BTSTL #0xF,@R14` → `BNE 0x80080282`;
`0x800804CE BTSTH #0x4,@R8` → `BEQ 0x800804DA`; `0x80080776 BTSTH #0x1,@R0`
annotated `0x80095652` → `BEQ 0x80080758`), all on RAM state, none on a
`0x5000....` port byte. `[emulator]`/ `[code]` The `INT #0x40` dispatcher
`0x80080264`–`0x800802DE` and its 176-entry halfword table at
`0x800800FC`–`0x8008025B` (base `0x8008025C`) are proven independently in
`docs/loader-full-trace-study/0-parent-syscall-proof.md`; §C below only confirms
the syscall-immediate census.

## B. EVERY input that changes behaviour

### B.1 Port bits tested (exact test and branch sites) `[code]` + `[emulator]`

| input | exact test | branch | proven effect |
|---|---|---|---|
| `0x50000119` bit 2 (reset gate) | `0xE026A LDI:32 #0x50000119,R1`; `0xE0270 LDUB @R1,R0`; `0xE0272 LDI:8 #0x04,R1`; `0xE0274 AND R1,R0`; second read `0xE0286 LDUB @R1,R0`, `0xE0288 LDI:8 #0x04,R1`, `0xE028A AND R1,R0` | `0xE028C BEQ 0x000E02A0` | bit 2 = 0 → stay in resident; bit 2 = 1 → `0xE028E LDI:20 #0xDFFFC,R0`, `0xE0292 LD @R0,R1` and the blank-vector test |
| `[0xDFFFC]` word | `0xE0294 LDI:32 #0xFFFFFFFF,R0`; `0xE029A CMP R0,R1`; also `0x8008194C LD @R0,R0`, `0x80081952 CMP2 #-0x01,R0` | `0xE029C BEQ 0x000E02A0`; `0xE029E JMP @R1`; `0x80081954 BNE 0x80081958` | blank (`0xFFFFFFFF`) → stay; otherwise jump to the word's value; `0x80081944` no-ops when blank, else `ANDCCR #0xEF`, `CALL 0x8008192E` → `0x8008193A JMP @R4` with PS=0 |
| `0x50000119` bit 2 copy output | `0xE0276 LSL #5,R0`; `0xE0278 LDI:32 #0x50000102,R1`; `0xE027E STB R0,@R1` | none (straight-line) | `[emulator]` §E.1: 0xA4/0xFF → `0x50000102=0x80`; 0xA0/0x00 → `0x00` |
| `0x50000001` low-nibble bit 0 | `0xE0232 BTSTL #0x1,@R0 ; 0x50000001` | `0xE0234 BEQ 0x000E0238` | bit clear → skip `0xE0236 BANDL #0xE,@R0`; bit set → clear that bit before the `0x50000219=0xF8` write |
| `0x50000107` bit 4 (basis of the serial handshake `[doc claim]`, base+0x07) | `0x80082958`, `0x80082984`, `0x800829CE`, `0x80082A8E`, `0x80082BA8`, `0x8008352C` `BTSTH #0x1,@Rn`; literal `0x80083526 LDI:32 #0x50000107,R0` | `0x8008295A BEQ 0x8008299C`; `0x80082986 BEQ 0x8008299C`; `0x800829D0 BEQ 0x800829DE`; `0x80082A90 BEQ 0x80082ABC`; `0x80082BAA BEQ 0x80082BB6`; `0x8008352E BEQ 0x8008353E` | e.g. `0x80083530`–`0x80083538` `INT #0x40` service `0xD0` with `R4=1,R5=1` vs `0x80083540`–`0x80083546` `R5=2`; `0x80082BAC` writes `0x0B` to `0x0000010E`; `0x80082A92` clears `0x41` bit4 and stores `2` to `0x8020030C` |
| `0x802000C0` bit 4 (status byte) | `0x800846AA BTSTH #0x1,@R0 ; 0x802000C0` | `0x800846AC BEQ 0x800846B6` | bit set → `0x800846AE LDI:32 #0xFFF20004,R4`, `0x800846B4 BRA 0x8008472A` |
| `0x64000024` bits 16/18 | §A.2 (`0x800825B4`, `0x80084A9C`) | `0x800825C6 BEQ:D`, `0x80084AA4 BNE 0x80084AC4` | selects SD-status branches; `[doc claim]` RECOVERY-DEEP 2.3 calls them card-detect bits; `[unknown]` polarity/meaning |

`[code]` No software reads back `0x50000102` or its bit 7 in these three images
(only `STB` writes at `0xE0254`, `0xE027E`, `0xE08BA`; `0x50000202` written
`0xC0` at `0xE025E` and `0xFC` at `0xE08C4`). `[unknown]` Physical source of
`0x50000119` bit 2 and of bit 7 of `0x50000102`: SoC datasheet, D3200 port model,
runtime read or a camera USB read of the main-program port state (none performed).
`[camera]`/`[doc claim]` Quoted observation (`RESIDENT-CODE.md` §"Button watch"):
`0x50000118`–`0x5000011B` read `00-A4-00-00` with nothing held; movie record /
shutter half-way changed it to `0x24`; bit 2 was never seen cleared. No control
is code-proven to drive bit 2.

### B.2 Error / return values compared `[code]`

- `0x80081516 LDI:32 #0x80001006,R1`; `0x8008151C CMP R1,R0`; `0x8008151E BNE
  0x80081552`: the mount result decides the retry chain (`RECOVERY-DEEP.md` §2.2
  classifies zero / `0x80001006` / any other nonzero; not restated here).
- `0x800814A4 CMP #0x0,R4` / `0x800814A6 BEQ 0x800814B2`: nonzero driver-open
  result → LED off, `CALL 0x80081944`.
- `0x800814D6 CMP #0x0,R0` / `0x800814D8 BEQ 0x80081552`; `0x80081546 CMP #0x0,R0`
  / `0x80081548 BEQ 0x80081552`; `0x80081560/0x80081574 CMP #0x0,R4` /
  `BEQ 0x8008156A` / `BEQ 0x8008157E`: file-search results.
- `0x800813E8 CMP #0x1,R4` / `0x800813EA BEQ 0x80081414`: card-task return value
  selects the fast (delay `0x1F4`) vs slow (delay `0x7D0`) terminal blink loop.
- `0x8008167C`, `0x80081696`, `0x800816B4`, `0x800816E6`, `0x80081706`,
  `0x800817D6`, `0x8008180C`, `0x8008182E`, `0x8008179C`, `0x800817D2` are the
  `CMP #0x0/#0x1,R4` / `BNE`/`BEQ` / `BGE` gates and return-value loads on
  erase, program, verify and read results inside the R830/L830 chains.
- `0x80081D86 CMP #0x0,R0` / `0x80081D88 BNE 0x80081D8C`; `0x80081DD2 CMP #0x0,R0`
  / `0x80081DD4 BNE 0x80081DD8`: flash poll result decides the read-mode reset
  `CALL 0x80081E34`; `0x80081DFC CMP R1,R0`/`BNE` and `0x80081E1E CMP R1,R0`/`BNE`
  are the `AND #0x80` status comparisons in the poll loop.
- `[code]` Driver-level negative constants `0xFFFFFCD1`, `0xFFFFFCCF`,
  `0xFFFFFCCE`, `0xFFFFFCC2`, `0xFFFFFC18`, `0xFFFFFC7B` (8 sites),
  `0xFFFFFCDF` (7), `0xFFF20001/0002/0003/0004/0009/000A/000B…`, and the 28
  `0x8000xxxx` codes are returned in `R4`; `RECOVERY-DEEP.md` §2.2 records the
  FS-wrapper mapping (not restated). `[code]` `0x80005014` is returned at
  `0x8008B288` for the invalid case of the 30-entry command table (§C).

### B.3 File sizes, name matches and checksums `[code]`

| input | exact site(s) | branch / effect |
|---|---|---|
| R830 size `[handle+0x14]` | `0x8008159E LD @(R14,0x010),R0`; `0x800815A0 LDI:8 #0x14,R13`; `0x800815A2 LD @(R13,R0),R0`; `0x800815A4 LDI:32 #0x00C80000,R1`; `0x800815AA CMP R1,R0` | `0x800815AC BEQ 0x800815B8`; else `0x800815AE LDI:8 #0,R4`, `0x800815B0 JMP 0x80081732` |
| L830 size `[handle+0x14]` | `0x80081750`/`0x80081752`/`0x80081754`, `0x80081756 LDI:20 #0x20000,R1`, `0x8008175A CMP R1,R0` | `0x8008175C BEQ 0x80081762`; else `R4=0`, `BRA 0x80081858` |
| bytes-read out-param | `0x8008163A LD @(R14,-0x004),R0`; `0x8008163C LDI:32 #0x00C80000,R1`; `0x80081642 CMP R1,R0`; `0x800817D8`/`0x800817DA`/`0x800817DE` (L830, `0x20000`) | `0x80081644 BEQ 0x8008164A`; `0x800817E0 BEQ 0x800817E6` |
| filename pattern | `0x80081862` name match; `0x80081556 LDI:32 #0x8008BCF4,R4` (`R830????.BIN`); `0x8008156A LDI:32 #0x8008BCE4,R4` (`L830????.BIN`); `0x800818CC LDI:8 #0x3F,R1` (`?` wildcard); `0x800818E6 LDI:32 #0x8008C0FC,R13`; `0x800818EE AND #0x40,R0`; `0x800818F8 SUB #0x61,R4`; `0x800818FE ADD #0x41,R4`; `0x80081906 CMP R4,R5` | `0x80081908 BEQ 0x8008190C`; mismatch `0x8008190A BRA 0x80081924`; end-of-string success `0x8008191E LDI:8 #1,R4`; R searched first (`0x80081560 BEQ 0x8008156A`) |
| `0x55AA` MBR signature | `0x80082668 LDI:20 #0x001FE,R12`; `0x8008266E LDUB @R0,R0`; `0x80082670 LDI:8 #0x55,R1`; `0x80082672 CMP R1,R0`; `0x8008267E LDI:8 #1,R13`; `0x80082680 LDUB @(R13,R0),R0`; `0x80082682 LDI:8 #0xAA,R1`; `0x80082684 CMP R1,R0` | `0x80082674 BNE 0x80082688` (fail: `0xFFFFFCC2` at `0x80082690`); `0x80082686 BEQ 0x8008269E` (pass); earlier fail `0xFFFFFCCE` at `0x80082658` |
| one-byte serial checksum | `0x80082CF0`–`0x80082CF6` accumulates a sum into `0x80200303`; `0x80082D16 LDI:8 #0xFF,R2`; `0x80082D18 MOV R2,R12`; `0x80082D1A SUB R1,R12`; `0x80082D1C MOV R12,R1`; `0x80082D1E STB R1,@(R13,R9)` | `0x80082D08 CMP R0,R1` / `0x80082D0A BC 0x80082CEE` loops over the record length; the stored byte is `0xFF − sum` |
| FAT/volume validation | ten `0x80001006` producers (`0x8008ABFA`, `0x8008AC46`, `0x8008ADBE`, `0x8008ADF6`, `0x8008B32A`, `0x8008B33E`, `0x8008B34E`, `0x8008B35E`, `0x8008B36E`, `0x8008B37E`) | `[doc claim]` `RECOVERY-DEEP.md` §2.2/§2.3; the eleventh occurrence `0x80081516` is the compare constant |

`[code]` No CRC/signature check of the `R830`/`L830` image content was found in
these disassembly ranges; the only content checks proven are the size compares,
the post-write flash verify `0x80081CC0` and the blank check `0x80081D02`.

### B.4 RAM flags, state and counters `[code]`

- `0x8009551F` (84 annotated accesses): `0x8008437A` `AND #0x01; CMP #1;
  BNE 0x8008438C`; `0x8008438C` `AND #0x40; CMP #0x40`; `0x800845D8`,
  `0x80084694`, `0x80084BDC`, `0x80084D86` `AND #0x40; BNE …`;
  `0x80084D28`, `0x80084ED2`, `0x8008549E` `AND #0x01; BNE/CMP #1; BNE`;
  bit sets via `OR #0x03` (`0x800849E4`, `0x80084A4A`, `0x80084AB0`,
  `0x80084BE4`, `0x80084C0E`, `0x80084C88`, `0x80084CA2`, `0x80084DB8`,
  `0x80084E32`, `0x80084E4C`), `OR #0x01`, `OR #0x09`, `OR #0x05`, `OR #0x40`;
  clears via `AND #0xBF` (`0x80083792`, `0x80087856`) and `AND #0xF0`
  (`0x80084BFA`, `0x80084DA4`). `[unknown]` Physical meaning of bits 0/6 of this
  status byte; settle with an SD-host/kernel-capable emulator run or a runtime read.
- `0x80200038` (step counter; 3 `LDI:32` sites `0x80081592`, `0x80081744`,
  `0x80081974`; 7 `ST`, 1 `LD` annotated): written
  with `6` (`0x8008164A`), `5` (`0x80081682`), `4` (`0x8008169C`), `3`
  (`0x800816BA`, `0x800817E6`), `2` (`0x800816EC`, `0x80081812`), and `3` again
  at `0x800817F6`; read at `0x8008197A LD @R12,R0` by LED task `0x80081968`,
  which uses it as the blink-repeat count (`0x800819A6 CMP #0x0,R0`,
  `0x800819AA BGT 0x80081980`, `ADD2 #-1`), with delay `0x64` (`0x80081986`,
  `0x80081996`) and a `0x3E8` pause (`0x800819AC`).
- `0x8020030B` command number, `0x8020030C` state (`CMP #0x2` at `0x80082B7A`),
  `0x80200303` checksum accumulator, `0x80200305` length (`0x80082D28 LDI:8
  #0x80,R1`, `0x80082D2A CMP R1,R0`), `0x80200307` max length, `0x80200308` command index,
  `0x8020030D` busy flag: complete annotated access counts in §A.7.
- `0x8009577C` kernel state word (0→1→2) written by kernel startup at
  `0x80080320` (`=1`), `0x80080336` (`=2`) and set to 0 before the 12 setup calls;
  `[unknown]` its semantics (kernel-phase marker is not proven): kernel-capable
  emulator run or runtime read.
- `0x802000F8` / `0x802000FC` hold pointers into the 16-byte record table
  (`0x80082AF6`, `0x80082C3E`), and `0x800832C2`/`0x800832C8`/`0x800832CE`
  perform the computed `CALL @R0` through `[0x802000F8]+0x0C` — **computed calls
  are not proof of absence** of other code paths.

## C. Hidden commands, magic values, key values, service/test modes

### C.1 Flash unlock / command sequence `[code]`

| value | exact sites | code-proven role |
|---|---|---|
| `0xAA` | `0x80081D50`, `0x80081D68`, `0x80081DAE` (`LDI:8 #0xAA,R1` → `STH`) | first/second unlock halfword to `0x40AAA` |
| `0x55` | `0x80081D58`, `0x80081D70`, `0x80081DB6` | unlock halfword to `0x40554` |
| `0x80` | `0x80081D60` (unlock), `0x80081DF4`/`0x80081DF8`, `0x80081E16`/`0x80081E1C`, `0x80081A52`, `0x80082D28` | third unlock halfword / status-poll `AND #0x80` mask / status byte compare |
| `0xA0` | `0x80081DBE` | program command to `0x40AAA` |
| `0x30` | `0x80081D76` | sector-erase command (`STH R1,@R0` where R0 = sector address from `@(R14,8)`) |
| `0xF0` | `0x80081E3C` | flash read-mode reset to `0x40AAA` |
| `0xFFFF` | `0x80081D9E LDI:20 #0x0FFFF,R1` / `0x80081DA2 CMP R1,R0` / `0x80081DA4 BNE`; `0x80081D7C LDI:20 #0x0FFFF,R5`; `0x80081D1E` blank-check | already-blank fast exit at `0x80081DA6`, poll argument, blank-check halfword |
| `0x20` | `0x80081E06`, `0x80081E08` | `AND #0x20` error-bit test in the status poll |
| `0x55`/`0xAA` MBR | `0x80082670`, `0x80082682` | boot-sector signature bytes at +`0x1FE`/+`0x1FF` (§B.3) |

Resident-image duplicates: `0xE2ECC`, `0xE2EE4`, `0xE2F2A`, `0xE2F3A` … (`0xAA`);
`0xE2ED4`, `0xE2EEC`, `0xE2F32`, `0xE37EC` (`0x55`); `0xE2ED8`, `0xE2EE0`,
`0xE2F26`, `0xE2F3C` (`0x40AAA`); `0xE2ED0`, `0xE2EE8`, `0xE2F2E` (`0x40554`);
`0xE2FBA` (`0xF0` reset mirror).

### C.2 `INT`/syscall immediates `[code]` + `[emulator]`

`[code]` `ramcode.asm` has exactly 89 `INT #0x40` sites, `resident.asm` 90
(89 + one extra `INT #0x40` at `0xE0D46`, the kernel-code copy), `kernel` 1
(`0x800800F2`). `[code]` One `INT #0xA0` decodes at `0xE2182` in resident.asm;
that address lies inside the ramdata copy block `0xE2024`–`0xE254C`
(ramdata `+0x15E`, run `0x8008BE36`), so it is a data byte decoded as `CODE:16`
and is **not** proven to be an executed interrupt. The syscall
number is the sign-extended immediate in `R12` (`LDI:8 #n,R12; EXTSB R12; INT
#0x40`, or `LDI:32 #0xFFFFFF56,R12; INT #0x40`). Complete census of the 89
ramcode sites (cross-checks `0-parent-syscall-proof.md` §2, equal 10 numbers):


| R12 form | n | INT #0x40 sites | µITRON name from `realos-systemcalls.properties` |
|---|---|---|---|
| `0xd1` (LDI:8) | 23 | `0x8008297a`, `0x800829c6`, `0x80082a34`, `0x80082ab4`, `0x80082ac6`, `0x80082ba0`, `0x80082c94`, `0x80082e50`, `0x80082f1c`, `0x80083064`, `0x800830a2`, `0x80083102`, `0x80083146`, `0x80083198`, `0x800831c0`, `0x8008486e`, `0x8008499c`, `0x80084bd8`, `0x80084cba`, `0x80084ce8`, `0x80084d82`, `0x80084e64`, `0x80084e92` | sys_clr_flg |
| `0xd0` (LDI:8) | 20 | `0x800829da`, `0x8008307e`, `0x80083206`, `0x80083320`, `0x80083352`, `0x800833a8`, `0x800833d8`, `0x80083422`, `0x80083430`, `0x80083450`, `0x80083488`, `0x800834d4`, `0x800834e6`, `0x80083518`, `0x80083538`, `0x80083546`, `0x800835bc`, `0x800836a8`, `0x80083fd8`, `0x800842ae` | sys_set_flg |
| `0xab` (LDI:8) | 16 | `0x800813fc`, `0x8008140e`, `0x8008142a`, `0x8008143c`, `0x8008198c`, `0x8008199c`, `0x800819b4`, `0x80082950`, `0x80084554`, `0x80084570`, `0x80084584`, `0x80084ae0`, `0x80084b04`, `0x80084b42`, `0x80084b80`, `0x80084fe6` | sys_dly_tsk |
| `0xffffff56` (LDI:32) | 11 | `0x80082b62`, `0x80082bc8`, `0x80082dee`, `0x80082fb2`, `0x800830d2`, `0x8008311c`, `0x80083160`, `0x80084856`, `0x80084984`, `0x80084c3c`, `0x80084de6` | sys_twai_flg (0xFFFFFF56) |
| `0xd2` (LDI:8) | 5 | `0x80081454`, `0x80082996`, `0x80082a22`, `0x80082a52`, `0x8008302c` | sys_wai_flg |
| `0xe7` (LDI:8) | 4 | `0x80081712`, `0x8008172c`, `0x80081838`, `0x80081852` | sys_ter_tsk |
| `0xe9` (LDI:8) | 3 | `0x80081656`, `0x800817f2`, `0x8008288e` | sys_sta_tsk |
| `0xcb` (LDI:8) | 3 | `0x80083222`, `0x8008329c`, `0x800832f6` | sys_wai_sem |
| `0xc9` (LDI:8) | 3 | `0x8008324a`, `0x800832be`, `0x80083332` | sys_sig_sem |
| `0xad` (LDI:8) | 1 | `0x800819d2` | sys_set_tim |

`[emulator]` Names come from
`com/nikonhacker/disassembly/fr/realos-systemcalls.properties` (e.g.
`0xffffffd1=sys_clr_flg`, `0xffffffab=sys_dly_tsk`, `0xffffff56=sys_twai_flg`);
`ErrorCode.java` defines `E_OK=0`, `E_NOSPT=0xffffffef`, `E_PAR=0xffffffdf`,
`E_OBJ=0xffffffc1`, `E_NOEXS=0xffffffcc`, `E_TMOUT=0xffffffab`,
`E_EMULATOR=0xffffffff`. `[code]` `0xF5` at `0x800800EE`/`0x800800F2` (kernel;
resident copy `0xE0D42`/`0xE0D46`) → `0xFFFFFFF5` is **not** in the properties
table: `[unknown]` what this service does; settle with the REALOS/FR kernel
manual or a kernel-capable emulator run. `[code]` `0x8008288E` `sys_sta_tsk`
with `R4=3` starts task 3 (`0x80082882`); `0x80081656`/`0x800817F2` start task 2;
`0x80081712`, `0x80081838`, `0x80081852`, `0x8008172C` are `sys_ter_tsk` exits.
`[unknown]` Whether `0xE2182` (`INT #0xA0` bytes inside the ramdata copy) is ever
executed: it is a data-region decode; settle with a runtime trace or a DFR of the
ramdata block as DATA.

### C.3 Hidden commands / command numbers in the serial task `[code]`

`[code]` The serial task `0x80082898` takes a command byte from `R4` returned by
`0x80082A38 CALL 0x80083210` and stores it with `0x80082A3A MOV R4,R0`,
`0x80082A3C STB R0,@R8 ; 0x8020030B` (the byte inside `0x80083210` comes from
`0x80083240 LDUB @(R13,R0),R0`), and restricts it: `0x80082ACC CMP #0x3,R0`,
`0x80082ACE BGE 0x80082AD6`, `0x80082AD2 CMP #0x0,R0`, `0x80082AD4 BNE
0x80082AE0`: commands `1` and `2` index the **16-byte record table**
`0x8008BDAC` via `0x80082AE6 LSL #4,R0`, `0x80082AE8 LDI:32 #0x8008BDAC,R12`,
`0x80082AEE ADD R12,R0`. Table decode from `ramdata.bin` (`+0xD4`, 16-byte
stride), indexed by `cmd << 4`:


| cmd | addr | +0 (buffer ptr) | +4 (max len) | +8 | +0xC (record handler) |
|---|---|---|---|---|---|
| 0 | `0x8008BDAC` | `0x00000000` | `0x00000000` | `0x00000002` | `0x800835C6` |
| 1 | `0x8008BDBC` | `0x8008BE00` | `0x00000003` | `0x00000001` | `0x800835C6` |
| 2 | `0x8008BDCC` | `0x802000C0` | `0x00000008` | `0x00000001` | `0x800835C6` |

`[code]` +0 = destination buffer, +4 = maximum length (`EXTUH` at `0x80082B04`
→ `0x80200307`), +0xC = `0x800835C6`, the **empty** record handler (verbatim
`ST RP`, `ENTER #0x004`, `LEAVE`, `LD @R15+,RP`, `RET` at `0x800835C6`–
`0x800835CE`). Writes of ≤3 bytes to `0x8008BE00` and ≤8 bytes to `0x802000C0`
are proven by `0x80082CCE LDI:32 #0x8008BE00,R5` and `0x80082D12 LDUB @R12,R13`
/`0x80082D1E STB R1,@(R13,R9)`. `[code]` A second field `0x8020030A` is
validated the same way at `0x80082C14 CMP #0x3,R0` / `0x80082C16 BGE` /
`0x80082C1A CMP #0x0,R0` / `0x80082C1C BNE`, and indexes the same table through
`0x802000FC`. `[code]` `0x80082D2A CMP R1,R0` / `0x80082D2C BLT 0x80082D44`
uses the length field; `0x80082B7A CMP #0x2,R0` / `0x80082B7C BEQ` tests the
`0x8020030C` state byte.

`[code]` There is also a **30-entry command dispatch table** at `0x8008BF0C`
(ramdata `+0x234`), reached by `0x8008B25C LDUB @(R14,-0x01),R0`,
`0x8008B260 ADD2 #-0x01,R0`, `0x8008B262 LDI:8 #0x1E,R12`, `0x8008B264 CMP
R12,R0`, `0x8008B266 BNC:D 0x8008B28E`, `0x8008B26A LDI:32 #0x8008BF0C,R12`,
`0x8008B270 LSL #2,R13`, `0x8008B272 LD @(R13,R12),R12`, `0x8008B274 JMP @R12`.
Full decode (indexed by `0x8008B274 JMP @R12`, so the table words are code
targets):


| cmd (R0) | table addr | target |
|---|---|---|
| 1 | `0x8008BF0C` | `0x8008b288` |
| 2 | `0x8008BF10` | `0x8008b28e` |
| 3 | `0x8008BF14` | `0x8008b28e` |
| 4 | `0x8008BF18` | `0x8008b276` |
| 5 | `0x8008BF1C` | `0x8008b28e` |
| 6 | `0x8008BF20` | `0x8008b276` |
| 7 | `0x8008BF24` | `0x8008b28e` |
| 8 | `0x8008BF28` | `0x8008b28e` |
| 9 | `0x8008BF2C` | `0x8008b28e` |
| 10 | `0x8008BF30` | `0x8008b28e` |
| 11 | `0x8008BF34` | `0x8008b280` |
| 12 | `0x8008BF38` | `0x8008b280` |
| 13 | `0x8008BF3C` | `0x8008b28e` |
| 14 | `0x8008BF40` | `0x8008b276` |
| 15 | `0x8008BF44` | `0x8008b28e` |
| 16 | `0x8008BF48` | `0x8008b28e` |
| 17 | `0x8008BF4C` | `0x8008b28e` |
| 18 | `0x8008BF50` | `0x8008b28e` |
| 19 | `0x8008BF54` | `0x8008b28e` |
| 20 | `0x8008BF58` | `0x8008b28e` |
| 21 | `0x8008BF5C` | `0x8008b28e` |
| 22 | `0x8008BF60` | `0x8008b28e` |
| 23 | `0x8008BF64` | `0x8008b28e` |
| 24 | `0x8008BF68` | `0x8008b28e` |
| 25 | `0x8008BF6C` | `0x8008b28e` |
| 26 | `0x8008BF70` | `0x8008b28e` |
| 27 | `0x8008BF74` | `0x8008b280` |
| 28 | `0x8008BF78` | `0x8008b280` |
| 29 | `0x8008BF7C` | `0x8008b28e` |
| 30 | `0x8008BF80` | `0x8008b276` |

`[code]` Only four distinct targets: `0x8008B288` (sets `R9=0x80005014`),
`0x8008B28E` (validate `R9`, `[R8+0x48]` → `0x80006100`), `0x8008B276`
(`CALL:D 0x8008AACC`) and `0x8008B280` (`CALL:D 0x8008AC6E`). `[unknown]` The
meaning of command numbers 1–30 (FS ioctls? service calls?) and whether any is a
test/service entry: no string or symbol names them; settle with the FS API/SDK
documentation or a runtime trace of `0x8008B25C` with known command bytes.

`[code]` Other numeric "hidden command" candidates: `0x0B` stored to
`[handle+0x0C]` at `0x8008152A`/`0x8008152C`/`0x8008152E` (`LDI:8 #0x0B,R1`,
`LDI:8 #0x0C,R13`, `STB R1,@(R13,R0)` where `R0=[0x80200058]`); `0x0B` written
to `0x0000010E` at `0x80082BAC`–`0x80082BB4`; `0x43` to `@0xB0` at
`0x800828A2`/`0x800828A6`; `0x0F` to `@0xBD` at `0x80082832`/`0x80082836`;
`0x3`/`0x2`/`0x1` to `0x8020030C` at `0x8008295E`, `0x80082A94`, `0x8008299E`.
`[unknown]` What `0x0B` means to the FS handle and what `0x43`/`0x0F` mean to the
peripheral: driver documentation, runtime trace (not performed).

### C.4 Other unusual constants `[code]`

| value / key | site(s) | code-proven role |
|---|---|---|
| `0xFFFFFFFF` | `0xE0294 LDI:32`, `0xE029A CMP R0,R1`, `0xE029C BEQ` | blank-vector test (§B.1); `0x80081952 CMP2 #-0x01,R0` |
| `0x000E0000` | word at `0xFFFFC` (vector word 255), `0xE0BF4 LDI:32 #0x800802EE,R0` / `0xE0BFA JMP @R0`, `0xE0BEC LDI:32 #0x8008C200,R0` / `MOV R0,TBR` | reset-vector value and kernel entry |
| `0x249EF` | `0x80082934`, `0x80082B20`, `0x8008312E`, `0x800831A0`; `0x80082B2A ST R0,@R12` → `0x00000100` | 32-bit value written to `0x00000100` before serial waits |
| `0x00700020` | `0x80085988`, `0x8008653E`, `0x8008680A` (11 LDI sites overall) | argument to `0x64000038`-offset SD register writer |
| `0xCDB0000` | `0x80086AF2`, `0x80086B04` | SD-host register argument |
| `0x0F0001` | `0x800855BA` (`LDI:20 #0xF0001,R4`) | argument to `0x80086934` |
| `0x011F4000` | `0x80084436` (`0xE55B2` in the resident copy), `0x800848FC`, `0x80085E46` | compared against `[0x80095504]` at `0x8008443C` (`0xE55B8`–`0xE55BA` resident copy) |
| `0x10000008` | `0x80088DEC` | argument to `CALL:D 0x80088932` with `R4=0x8008BF08` ("VOL") |
| 3-attempt counters | `0x8008165A LDI:8 #0x03,R0` → `[R14-8]`, `0x8008171C ADD2 #-1`, `0x80081720 CMP #0x0,R0`, `0x80081724 BGT 0x80081660`; `0x800817F6 LDI:8 #0x03,R0`, `0x80081842 ADD2 #-1`, `0x80081846 CMP #0x0,R0`, `0x8008184A BGT 0x800817FC`; `0x800831E0/0x800831FA CMP #0x3,R0` | R830 erase/write retry loop, L830 erase/write retry loop, 3-iteration kernel loop |
| `0x1F4` / `0x7D0` / `0x64` / `0x3E8` | `0x800813F4`, `0x80081406` (500); `0x80081422`, `0x80081434` (2000); `0x80081986`, `0x80081996` (100); `0x800819AC` (1000) | `sys_dly_tsk` (`0xAB`) delay arguments for fast/slow failure/success blinks and LED task |
| `0xE9/0xE7/0xD1/0xD0/0xD2/0xC9/0xCB/0xAB/0xAD/0xFFFFFF56` | §C.2 | signed syscall numbers |
| `0xAD8B` | **no** `0xAD8B` immediate in the three images; raw bytes `AD 8B` occur once at ramcode file `0x5D45` (`0x80087115`, straddling `D1AD CALL 0x80087470` and `8B9D MOV R9,R13`) and once at resident file `0x8291` | `[doc claim]` `docs/SAFETY-HEADROOM-AUDIT.md:139` identifies `AD8B` as block1's CRC-16 in the official firmware container — not a loader magic value |
| `0xFFF2000A`, `0xFFF20001`…`0xFFF20004` | `0xE55A0`, `0x800845E0`, `0x8008469C`, `0x800846AE`, `0x8008B288` (`0x80005014`) | driver/FS error returns (§B.2) |

`[code]` Service/test-mode evidence: the "Softune REALOS/FR" banner and version
string (§D), the three task entries `0x800813D0` / `0x80081968` / `0x80082898`,
the kernel's 25 syscall handlers and two `RET:D` stubs
(`0-parent-syscall-proof.md`), the empty record handler `0x800835C6`, the
30-entry command table and the serial command numbers 1/2 are the complete set of
code-proven service-like structures in these three images. `[unknown]` Whether a
service/test entry exists via an unmodelled peripheral, a computed call, a USB
command or a hardware strap: main-image/PTP analysis, a kernel-capable emulator
run, or camera runtime observation (none performed). No USB descriptor/string and
no "service"/"test"/"debug" command string occurs in `resident.bin`,
`ramcode.bin` or `ramdata.bin` (§D).

## D. Strings, devices, filenames, service/test entries

`[code]` All ASCII runs ≥3 bytes in the three binaries, with offsets and the
`LDI:32` references found in `ramcode.asm`:


| image | file offset | run/ROM address | bytes | string | references found in ramcode.asm |
|---|---|---|---|---|---|
| resident.bin | `0x00F8D` | `0xe0f8d` | 108 | `6Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999` | — |
| resident.bin | `0x010E2` | `0xe10e2` | 3 | `V80` | — |
| resident.bin | `0x010F9` | `0xe10f9` | 3 | ` 0M` | — |
| resident.bin | `0x01157` | `0xe1157` | 3 | `.@c` | — |
| resident.bin | `0x01160` | `0xe1160` | 4 | `PC02` | — |
| resident.bin | `0x0117D` | `0xe117d` | 3 | `. 3` | — |
| resident.bin | `0x01186` | `0xe1186` | 4 | `0#02` | — |
| resident.bin | `0x011C9` | `0xe11c9` | 9 | `. 3 D U f` | — |
| resident.bin | `0x011D8` | `0xe11d8` | 6 | `0%050B` | — |
| resident.bin | `0x011EA` | `0xe11ea` | 4 | `0'03` | — |
| resident.bin | `0x01215` | `0xe1215` | 7 | `. 3 D U` | — |
| resident.bin | `0x01222` | `0xe1222` | 4 | `0C0R` | — |
| resident.bin | `0x01264` | `0xe1264` | 4 | `0C0b` | — |
| resident.bin | `0x0128A` | `0xe128a` | 4 | `0C0b` | — |
| resident.bin | `0x012CD` | `0xe12cd` | 4 | `(0V ` | — |
| resident.bin | `0x012D7` | `0xe12d7` | 3 | `g &` | — |
| resident.bin | `0x01337` | `0xe1337` | 3 | `@ &` | — |
| resident.bin | `0x0133D` | `0xe133d` | 4 | `)0& ` | — |
| resident.bin | `0x01347` | `0xe1347` | 5 | `g >@E` | — |
| resident.bin | `0x013DC` | `0xe13dc` | 3 | `V8 ` | — |
| resident.bin | `0x01450` | `0xe1450` | 3 | `VH ` | — |
| resident.bin | `0x0149D` | `0xe149d` | 3 | `~ $` | — |
| resident.bin | `0x014B8` | `0xe14b8` | 3 | `V8 ` | — |
| resident.bin | `0x01632` | `0xe1632` | 3 | `V00` | — |
| resident.bin | `0x01644` | `0xe1644` | 3 | `V0 ` | — |
| resident.bin | `0x0167A` | `0xe167a` | 3 | `0XQ` | — |
| resident.bin | `0x01699` | `0xe1699` | 3 | `^0Q` | — |
| resident.bin | `0x01720` | `0xe1720` | 3 | `0WQ` | — |
| resident.bin | `0x01764` | `0xe1764` | 3 | `0XQ` | — |
| resident.bin | `0x0177D` | `0xe177d` | 3 | `^0Q` | — |
| resident.bin | `0x01796` | `0xe1796` | 3 | `0TQ` | — |
| resident.bin | `0x017A0` | `0xe17a0` | 3 | `0'P` | — |
| resident.bin | `0x0183F` | `0xe183f` | 5 | `\ F W` | — |
| resident.bin | `0x018CF` | `0xe18cf` | 9 | `.@3 e F W` | — |
| resident.bin | `0x018E0` | `0xe18e0` | 4 | `0(Pc` | — |
| resident.bin | `0x018F0` | `0xe18f0` | 4 | `0X0x` | — |
| resident.bin | `0x019CB` | `0xe19cb` | 3 | `!@6` | — |
| resident.bin | `0x019F7` | `0xe19f7` | 3 | `YPe` | — |
| resident.bin | `0x01A42` | `0xe1a42` | 3 | `U d` | — |
| resident.bin | `0x01A6B` | `0xe1a6b` | 3 | `Z@h` | — |
| resident.bin | `0x01B1B` | `0xe1b1b` | 3 | `L@u` | — |
| resident.bin | `0x01C03` | `0xe1c03` | 3 | `T@G` | — |
| resident.bin | `0x01CA9` | `0xe1ca9` | 3 | `N '` | — |
| resident.bin | `0x01CAD` | `0xe1cad` | 3 | `u0%` | — |
| resident.bin | `0x01CBD` | `0xe1cbd` | 3 | `N %` | — |
| resident.bin | `0x01CC5` | `0xe1cc5` | 5 | `0 W@v` | — |
| resident.bin | `0x01CFA` | `0xe1cfa` | 4 | ` n1%` | — |
| resident.bin | `0x01D23` | `0xe1d23` | 3 | `N0%` | — |
| resident.bin | `0x01D4B` | `0xe1d4b` | 3 | `u0%` | — |
| resident.bin | `0x01D7F` | `0xe1d7f` | 3 | `) (` | — |
| resident.bin | `0x01DA2` | `0xe1da2` | 4 | `0VPw` | — |
| resident.bin | `0x01E05` | `0xe1e05` | 3 | `) (` | — |
| resident.bin | `0x01EA6` | `0xe1ea6` | 4 | `0VPw` | — |
| resident.bin | `0x01F48` | `0xe1f48` | 3 | `0(0` | — |
| resident.bin | `0x01FF2` | `0xe1ff2` | 6 | `@(@9@J` | — |
| resident.bin | `0x01FFE` | `0xe1ffe` | 6 | `P(P9PJ` | — |
| resident.bin | `0x0200A` | `0xe200a` | 7 | `@V@g@x@` | — |
| resident.bin | `0x02015` | `0xe2015` | 8 | `NPVPgPxP` | — |
| resident.bin | `0x02024` | `0xe2024` | 3 | `A:\` | — |
| resident.bin | `0x02028` | `0xe2028` | 3 | `A:\` | — |
| resident.bin | `0x0202C` | `0xe202c` | 3 | `A:\` | — |
| resident.bin | `0x02030` | `0xe2030` | 12 | `L830????.BIN` | — |
| resident.bin | `0x02040` | `0xe2040` | 12 | `R830????.BIN` | — |
| resident.bin | `0x02054` | `0xe2054` | 4 | `ATAM` | — |
| resident.bin | `0x0205C` | `0xe205c` | 4 | `ATAM` | — |
| resident.bin | `0x0206C` | `0xe206c` | 4 | `ATAM` | — |
| resident.bin | `0x02074` | `0xe2074` | 4 | `ATAM` | — |
| resident.bin | `0x02252` | `0xe2252` | 5 | `tJVOL` | — |
| resident.bin | `0x02479` | `0xe2479` | 10 | `          ` | — |
| resident.bin | `0x024AA` | `0xe24aa` | 26 | `PPPPPP@@@@@@@@@@@@@@@@@@@@` | — |
| resident.bin | `0x02A1D` | `0xe2a1d` | 4 | `B  ?` | — |
| resident.bin | `0x02A22` | `0xe2a22` | 3 | ` 0?` | — |
| resident.bin | `0x02D86` | `0xe2d86` | 3 | `  ?` | — |
| resident.bin | `0x02DE6` | `0xe2de6` | 3 | `0@?` | — |
| resident.bin | `0x02DEA` | `0xe2dea` | 3 | `  ?` | — |
| resident.bin | `0x02DEE` | `0xe2dee` | 3 | ` 0?` | — |
| resident.bin | `0x02E20` | `0xe2e20` | 6 | ` $ 5 F` | — |
| resident.bin | `0x02E4C` | `0xe2e4c` | 4 | `   !` | — |
| resident.bin | `0x02E51` | `0xe2e51` | 3 | `!0!` | — |
| resident.bin | `0x02E56` | `0xe2e56` | 4 | ` 1 2` | — |
| resident.bin | `0x02E5B` | `0xe2e5b` | 3 | `"02` | — |
| resident.bin | `0x02E6C` | `0xe2e6c` | 4 | `0@ @` | — |
| resident.bin | `0x02E84` | `0xe2e84` | 3 | `  ?` | — |
| resident.bin | `0x02E8E` | `0xe2e8e` | 4 | `00 0` | — |
| resident.bin | `0x02EB0` | `0xe2eb0` | 4 | `00 0` | — |
| resident.bin | `0x02F3E` | `0xe2f3e` | 4 | `@p !` | — |
| resident.bin | `0x02F44` | `0xe2f44` | 4 | ` $@u` | — |
| resident.bin | `0x02F65` | `0xe2f65` | 3 | `   ` | — |
| resident.bin | `0x02FC8` | `0xe2fc8` | 4 | ` $ 5` | — |
| resident.bin | `0x02FE2` | `0xe2fe2` | 6 | ` $ 5 F` | — |
| resident.bin | `0x03041` | `0xe3041` | 3 | `\| P` | — |
| resident.bin | `0x03099` | `0xe3099` | 4 | `X T/` | — |
| resident.bin | `0x031C1` | `0xe31c1` | 3 | `+ $` | — |
| resident.bin | `0x031D7` | `0xe31d7` | 3 | `  $` | — |
| resident.bin | `0x031EC` | `0xe31ec` | 3 | `@t/` | — |
| resident.bin | `0x03233` | `0xe3233` | 3 | `! $` | — |
| resident.bin | `0x0325E` | `0xe325e` | 3 | `@t/` | — |
| resident.bin | `0x0328B` | `0xe328b` | 3 | `\| 0` | — |
| resident.bin | `0x0329F` | `0xe329f` | 3 | `6 4` | — |
| resident.bin | `0x032D0` | `0xe32d0` | 3 | ` 4/` | — |
| resident.bin | `0x03383` | `0xe3383` | 3 | `?@t` | — |
| resident.bin | `0x033D4` | `0xe33d4` | 3 | `@p/` | — |
| resident.bin | `0x03425` | `0xe3425` | 3 | `@@T` | — |
| resident.bin | `0x034CE` | `0xe34ce` | 3 | `  ?` | — |
| resident.bin | `0x034F6` | `0xe34f6` | 3 | ` @?` | — |
| resident.bin | `0x034FA` | `0xe34fa` | 3 | ` 0?` | — |
| resident.bin | `0x034FE` | `0xe34fe` | 3 | ` P?` | — |
| resident.bin | `0x0351B` | `0xe351b` | 4 | `Z  ?` | — |
| resident.bin | `0x03574` | `0xe3574` | 4 | `?t/p` | — |
| resident.bin | `0x035DE` | `0xe35de` | 3 | ` @?` | — |
| resident.bin | `0x035E2` | `0xe35e2` | 3 | ` 0?` | — |
| resident.bin | `0x035E6` | `0xe35e6` | 3 | ` P?` | — |
| resident.bin | `0x03603` | `0xe3603` | 4 | `Z  ?` | — |
| resident.bin | `0x0365C` | `0xe365c` | 4 | `?t/p` | — |
| resident.bin | `0x0376F` | `0xe376f` | 3 | `0 0` | — |
| resident.bin | `0x03784` | `0xe3784` | 3 | ` 0?` | — |
| resident.bin | `0x04F63` | `0xe4f63` | 3 | `\  ` | — |
| resident.bin | `0x04F71` | `0xe4f71` | 3 | `U  ` | — |
| resident.bin | `0x04F7F` | `0xe4f7f` | 3 | `N  ` | — |
| resident.bin | `0x04F8D` | `0xe4f8d` | 3 | `G  ` | — |
| resident.bin | `0x04F9D` | `0xe4f9d` | 3 | `?  ` | — |
| resident.bin | `0x04FAD` | `0xe4fad` | 3 | `7  ` | — |
| resident.bin | `0x04FBD` | `0xe4fbd` | 3 | `/  ` | — |
| resident.bin | `0x04FCD` | `0xe4fcd` | 3 | `'  ` | — |
| resident.bin | `0x05734` | `0xe5734` | 4 | ` 0 A` | — |
| resident.bin | `0x05763` | `0xe5763` | 3 | `: @` | — |
| resident.bin | `0x057F0` | `0xe57f0` | 4 | ` 0 A` | — |
| resident.bin | `0x05831` | `0xe5831` | 3 | `: @` | — |
| resident.bin | `0x07A13` | `0xe7a13` | 3 | `!  ` | — |
| resident.bin | `0x07A92` | `0xe7a92` | 3 | `  ?` | — |
| resident.bin | `0x07DEF` | `0xe7def` | 3 | `@  ` | — |
| resident.bin | `0x0833E` | `0xe833e` | 3 | `TTO` | — |
| resident.bin | `0x084CD` | `0xe84cd` | 3 | `/  ` | — |
| resident.bin | `0x084D5` | `0xe84d5` | 3 | `+  ` | — |
| resident.bin | `0x084DD` | `0xe84dd` | 3 | `'  ` | — |
| resident.bin | `0x084E5` | `0xe84e5` | 3 | `#  ` | — |
| resident.bin | `0x0852F` | `0xe852f` | 3 | `@ A` | — |
| resident.bin | `0x08577` | `0xe8577` | 3 | `/ 0` | — |
| resident.bin | `0x0857F` | `0xe857f` | 3 | `+ 0` | — |
| resident.bin | `0x08587` | `0xe8587` | 3 | `' 0` | — |
| resident.bin | `0x0858F` | `0xe858f` | 3 | `# 0` | — |
| resident.bin | `0x085D9` | `0xe85d9` | 3 | `@ Q` | — |
| resident.bin | `0x08608` | `0xe8608` | 4 | ` 0 !` | — |
| resident.bin | `0x08650` | `0xe8650` | 3 | `@P_` | — |
| resident.bin | `0x08682` | `0xe8682` | 3 | `  ?` | — |
| resident.bin | `0x08708` | `0xe8708` | 3 | `<h?` | — |
| resident.bin | `0x087A6` | `0xe87a6` | 3 | `  ?` | — |
| resident.bin | `0x08DF0` | `0xe8df0` | 4 | `   !` | — |
| resident.bin | `0x08DF6` | `0xe8df6` | 4 | `   !` | — |
| resident.bin | `0x08E2A` | `0xe8e2a` | 4 | `   1` | — |
| resident.bin | `0x08E3A` | `0xe8e3a` | 4 | ` 0 !` | — |
| resident.bin | `0x08E58` | `0xe8e58` | 4 | `   1` | — |
| resident.bin | `0x08E6A` | `0xe8e6a` | 4 | ` 0 !` | — |
| resident.bin | `0x0907B` | `0xe907b` | 3 | `X {` | — |
| resident.bin | `0x09269` | `0xe9269` | 3 | `u 6` | — |
| resident.bin | `0x0931B` | `0xe931b` | 3 | `P I` | — |
| resident.bin | `0x093CB` | `0xe93cb` | 4 | `\ w?` | — |
| resident.bin | `0x0955D` | `0xe955d` | 3 | `o d` | — |
| resident.bin | `0x09681` | `0xe9681` | 3 | `X z` | — |
| resident.bin | `0x09836` | `0xe9836` | 3 | ` `/` | — |
| resident.bin | `0x098B6` | `0xe98b6` | 3 | ` `/` | — |
| resident.bin | `0x09958` | `0xe9958` | 3 | `0p?` | — |
| resident.bin | `0x09982` | `0xe9982` | 4 | ` p d` | — |
| resident.bin | `0x099EF` | `0xe99ef` | 3 | `Z d` | — |
| resident.bin | `0x0A4F7` | `0xea4f7` | 3 | `(n0` | — |
| resident.bin | `0x0A64B` | `0xea64b` | 3 | `Bnp` | — |
| resident.bin | `0x0AAAD` | `0xeaaad` | 3 | `% t` | — |
| resident.bin | `0x0AC0E` | `0xeac0e` | 3 | ` e/` | — |
| resident.bin | `0x0AC42` | `0xeac42` | 3 | ` e/` | — |
| resident.bin | `0x0AC4F` | `0xeac4f` | 3 | `F t` | — |
| resident.bin | `0x0AE69` | `0xeae69` | 3 | `S d` | — |
| resident.bin | `0x0B17A` | `0xeb17a` | 3 | ` e ` | — |
| resident.bin | `0x0B27E` | `0xeb27e` | 3 | ` e ` | — |
| resident.bin | `0x0B492` | `0xeb492` | 3 | ` `/` | — |
| resident.bin | `0x0B538` | `0xeb538` | 3 | ` `/` | — |
| resident.bin | `0x0B6B0` | `0xeb6b0` | 3 | ` p?` | — |
| resident.bin | `0x0B834` | `0xeb834` | 3 | ` p?` | — |
| resident.bin | `0x0B9EF` | `0xeb9ef` | 3 | `  y` | — |
| resident.bin | `0x0BAE1` | `0xebae1` | 7 | `# y d u` | — |
| resident.bin | `0x0BB2B` | `0xebb2b` | 3 | `0 y` | — |
| resident.bin | `0x0BB34` | `0xebb34` | 4 | ` p d` | — |
| resident.bin | `0x0BB92` | `0xebb92` | 3 | ` z ` | — |
| resident.bin | `0x0BB9D` | `0xebb9d` | 3 | `G d` | — |
| resident.bin | `0x0C283` | `0xec283` | 3 | `E p` | — |
| resident.bin | `0x0C577` | `0xec577` | 3 | `G v` | — |
| resident.bin | `0x1FBC4` | `0xffbc4` | 26 | `Ver.0.03  Q0830 2011/09/12` | — |
| ramdata.bin | `0x00000` | `0x8008bcd8` | 3 | `A:\` | `0x80081868` |
| ramdata.bin | `0x00004` | `0x8008bcdc` | 3 | `A:\` | `0x80081768` |
| ramdata.bin | `0x00008` | `0x8008bce0` | 3 | `A:\` | `0x800815be` |
| ramdata.bin | `0x0000C` | `0x8008bce4` | 12 | `L830????.BIN` | `0x8008156a` |
| ramdata.bin | `0x0001C` | `0x8008bcf4` | 12 | `R830????.BIN` | `0x80081556` |
| ramdata.bin | `0x00030` | `0x8008bd08` | 4 | `ATAM` | `0x80081500` |
| ramdata.bin | `0x00038` | `0x8008bd10` | 4 | `ATAM` | `0x800814f0` |
| ramdata.bin | `0x00048` | `0x8008bd20` | 4 | `ATAM` | `0x80081490` |
| ramdata.bin | `0x00050` | `0x8008bd28` | 4 | `ATAM` | — |
| ramdata.bin | `0x0022E` | `0x8008bf06` | 5 | `tJVOL` | — |
| ramdata.bin | `0x00455` | `0x8008c12d` | 10 | `          ` | — |
| ramdata.bin | `0x00486` | `0x8008c15e` | 26 | `PPPPPP@@@@@@@@@@@@@@@@@@@@` | — |
| ramcode.bin | `0x004D1` | `0x800818a1` | 4 | `B  ?` | — |
| ramcode.bin | `0x004D6` | `0x800818a6` | 3 | ` 0?` | — |
| ramcode.bin | `0x0083A` | `0x80081c0a` | 3 | `  ?` | — |
| ramcode.bin | `0x0089A` | `0x80081c6a` | 3 | `0@?` | — |
| ramcode.bin | `0x0089E` | `0x80081c6e` | 3 | `  ?` | — |
| ramcode.bin | `0x008A2` | `0x80081c72` | 3 | ` 0?` | — |
| ramcode.bin | `0x008D4` | `0x80081ca4` | 6 | ` $ 5 F` | — |
| ramcode.bin | `0x00900` | `0x80081cd0` | 4 | `   !` | — |
| ramcode.bin | `0x00905` | `0x80081cd5` | 3 | `!0!` | — |
| ramcode.bin | `0x0090A` | `0x80081cda` | 4 | ` 1 2` | — |
| ramcode.bin | `0x0090F` | `0x80081cdf` | 3 | `"02` | — |
| ramcode.bin | `0x00920` | `0x80081cf0` | 4 | `0@ @` | — |
| ramcode.bin | `0x00938` | `0x80081d08` | 3 | `  ?` | — |
| ramcode.bin | `0x00942` | `0x80081d12` | 4 | `00 0` | — |
| ramcode.bin | `0x00964` | `0x80081d34` | 4 | `00 0` | — |
| ramcode.bin | `0x009F2` | `0x80081dc2` | 4 | `@p !` | — |
| ramcode.bin | `0x009F8` | `0x80081dc8` | 4 | ` $@u` | — |
| ramcode.bin | `0x00A19` | `0x80081de9` | 3 | `   ` | — |
| ramcode.bin | `0x00A7C` | `0x80081e4c` | 4 | ` $ 5` | — |
| ramcode.bin | `0x00A96` | `0x80081e66` | 6 | ` $ 5 F` | — |
| ramcode.bin | `0x00AF5` | `0x80081ec5` | 3 | `\| P` | — |
| ramcode.bin | `0x00B4D` | `0x80081f1d` | 4 | `X T/` | — |
| ramcode.bin | `0x00C75` | `0x80082045` | 3 | `+ $` | — |
| ramcode.bin | `0x00C8B` | `0x8008205b` | 3 | `  $` | — |
| ramcode.bin | `0x00CA0` | `0x80082070` | 3 | `@t/` | — |
| ramcode.bin | `0x00CE7` | `0x800820b7` | 3 | `! $` | — |
| ramcode.bin | `0x00D12` | `0x800820e2` | 3 | `@t/` | — |
| ramcode.bin | `0x00D3F` | `0x8008210f` | 3 | `\| 0` | — |
| ramcode.bin | `0x00D53` | `0x80082123` | 3 | `6 4` | — |
| ramcode.bin | `0x00D84` | `0x80082154` | 3 | ` 4/` | — |
| ramcode.bin | `0x00E37` | `0x80082207` | 3 | `?@t` | — |
| ramcode.bin | `0x00E88` | `0x80082258` | 3 | `@p/` | — |
| ramcode.bin | `0x00ED9` | `0x800822a9` | 3 | `@@T` | — |
| ramcode.bin | `0x00F82` | `0x80082352` | 3 | `  ?` | — |
| ramcode.bin | `0x00FAA` | `0x8008237a` | 3 | ` @?` | — |
| ramcode.bin | `0x00FAE` | `0x8008237e` | 3 | ` 0?` | — |
| ramcode.bin | `0x00FB2` | `0x80082382` | 3 | ` P?` | — |
| ramcode.bin | `0x00FCF` | `0x8008239f` | 4 | `Z  ?` | — |
| ramcode.bin | `0x01028` | `0x800823f8` | 4 | `?t/p` | — |
| ramcode.bin | `0x01092` | `0x80082462` | 3 | ` @?` | — |
| ramcode.bin | `0x01096` | `0x80082466` | 3 | ` 0?` | — |
| ramcode.bin | `0x0109A` | `0x8008246a` | 3 | ` P?` | — |
| ramcode.bin | `0x010B7` | `0x80082487` | 4 | `Z  ?` | — |
| ramcode.bin | `0x01110` | `0x800824e0` | 4 | `?t/p` | — |
| ramcode.bin | `0x01223` | `0x800825f3` | 3 | `0 0` | — |
| ramcode.bin | `0x01238` | `0x80082608` | 3 | ` 0?` | — |
| ramcode.bin | `0x02A17` | `0x80083de7` | 3 | `\  ` | — |
| ramcode.bin | `0x02A25` | `0x80083df5` | 3 | `U  ` | — |
| ramcode.bin | `0x02A33` | `0x80083e03` | 3 | `N  ` | — |
| ramcode.bin | `0x02A41` | `0x80083e11` | 3 | `G  ` | — |
| ramcode.bin | `0x02A51` | `0x80083e21` | 3 | `?  ` | — |
| ramcode.bin | `0x02A61` | `0x80083e31` | 3 | `7  ` | — |
| ramcode.bin | `0x02A71` | `0x80083e41` | 3 | `/  ` | — |
| ramcode.bin | `0x02A81` | `0x80083e51` | 3 | `'  ` | — |
| ramcode.bin | `0x031E8` | `0x800845b8` | 4 | ` 0 A` | — |
| ramcode.bin | `0x03217` | `0x800845e7` | 3 | `: @` | — |
| ramcode.bin | `0x032A4` | `0x80084674` | 4 | ` 0 A` | — |
| ramcode.bin | `0x032E5` | `0x800846b5` | 3 | `: @` | — |
| ramcode.bin | `0x054C7` | `0x80086897` | 3 | `!  ` | — |
| ramcode.bin | `0x05546` | `0x80086916` | 3 | `  ?` | — |
| ramcode.bin | `0x058A3` | `0x80086c73` | 3 | `@  ` | — |
| ramcode.bin | `0x05DF2` | `0x800871c2` | 3 | `TTO` | — |
| ramcode.bin | `0x05F81` | `0x80087351` | 3 | `/  ` | — |
| ramcode.bin | `0x05F89` | `0x80087359` | 3 | `+  ` | — |
| ramcode.bin | `0x05F91` | `0x80087361` | 3 | `'  ` | — |
| ramcode.bin | `0x05F99` | `0x80087369` | 3 | `#  ` | — |
| ramcode.bin | `0x05FE3` | `0x800873b3` | 3 | `@ A` | — |
| ramcode.bin | `0x0602B` | `0x800873fb` | 3 | `/ 0` | — |
| ramcode.bin | `0x06033` | `0x80087403` | 3 | `+ 0` | — |
| ramcode.bin | `0x0603B` | `0x8008740b` | 3 | `' 0` | — |
| ramcode.bin | `0x06043` | `0x80087413` | 3 | `# 0` | — |
| ramcode.bin | `0x0608D` | `0x8008745d` | 3 | `@ Q` | — |
| ramcode.bin | `0x060BC` | `0x8008748c` | 4 | ` 0 !` | — |
| ramcode.bin | `0x06104` | `0x800874d4` | 3 | `@P_` | — |
| ramcode.bin | `0x06136` | `0x80087506` | 3 | `  ?` | — |
| ramcode.bin | `0x061BC` | `0x8008758c` | 3 | `<h?` | — |
| ramcode.bin | `0x0625A` | `0x8008762a` | 3 | `  ?` | — |
| ramcode.bin | `0x068A4` | `0x80087c74` | 4 | `   !` | — |
| ramcode.bin | `0x068AA` | `0x80087c7a` | 4 | `   !` | — |
| ramcode.bin | `0x068DE` | `0x80087cae` | 4 | `   1` | — |
| ramcode.bin | `0x068EE` | `0x80087cbe` | 4 | ` 0 !` | — |
| ramcode.bin | `0x0690C` | `0x80087cdc` | 4 | `   1` | — |
| ramcode.bin | `0x0691E` | `0x80087cee` | 4 | ` 0 !` | — |
| ramcode.bin | `0x06B2F` | `0x80087eff` | 3 | `X {` | — |
| ramcode.bin | `0x06D1D` | `0x800880ed` | 3 | `u 6` | — |
| ramcode.bin | `0x06DCF` | `0x8008819f` | 3 | `P I` | — |
| ramcode.bin | `0x06E7F` | `0x8008824f` | 4 | `\ w?` | — |
| ramcode.bin | `0x07011` | `0x800883e1` | 3 | `o d` | — |
| ramcode.bin | `0x07135` | `0x80088505` | 3 | `X z` | — |
| ramcode.bin | `0x072EA` | `0x800886ba` | 3 | ` `/` | — |
| ramcode.bin | `0x0736A` | `0x8008873a` | 3 | ` `/` | — |
| ramcode.bin | `0x0740C` | `0x800887dc` | 3 | `0p?` | — |
| ramcode.bin | `0x07436` | `0x80088806` | 4 | ` p d` | — |
| ramcode.bin | `0x074A3` | `0x80088873` | 3 | `Z d` | — |
| ramcode.bin | `0x07FAB` | `0x8008937b` | 3 | `(n0` | — |
| ramcode.bin | `0x080FF` | `0x800894cf` | 3 | `Bnp` | — |
| ramcode.bin | `0x08561` | `0x80089931` | 3 | `% t` | — |
| ramcode.bin | `0x086C2` | `0x80089a92` | 3 | ` e/` | — |
| ramcode.bin | `0x086F6` | `0x80089ac6` | 3 | ` e/` | — |
| ramcode.bin | `0x08703` | `0x80089ad3` | 3 | `F t` | — |
| ramcode.bin | `0x0891D` | `0x80089ced` | 3 | `S d` | — |
| ramcode.bin | `0x08C2E` | `0x80089ffe` | 3 | ` e ` | — |
| ramcode.bin | `0x08D32` | `0x8008a102` | 3 | ` e ` | — |
| ramcode.bin | `0x08F46` | `0x8008a316` | 3 | ` `/` | — |
| ramcode.bin | `0x08FEC` | `0x8008a3bc` | 3 | ` `/` | — |
| ramcode.bin | `0x09164` | `0x8008a534` | 3 | ` p?` | — |
| ramcode.bin | `0x092E8` | `0x8008a6b8` | 3 | ` p?` | — |
| ramcode.bin | `0x094A3` | `0x8008a873` | 3 | `  y` | — |
| ramcode.bin | `0x09595` | `0x8008a965` | 7 | `# y d u` | — |
| ramcode.bin | `0x095DF` | `0x8008a9af` | 3 | `0 y` | — |
| ramcode.bin | `0x095E8` | `0x8008a9b8` | 4 | ` p d` | — |
| ramcode.bin | `0x09646` | `0x8008aa16` | 3 | ` z ` | — |
| ramcode.bin | `0x09651` | `0x8008aa21` | 3 | `G d` | — |
| ramcode.bin | `0x09D37` | `0x8008b107` | 3 | `E p` | — |
| ramcode.bin | `0x0A02B` | `0x8008b3fb` | 3 | `G v` | — |

`[code]` Device/driver names and paths (runs <3 bytes, from the first `0x60`
bytes of `ramdata.bin` = resident file `0x2024`): `A:\` at `0x8008BCD8`,
`0x8008BCDC`, `0x8008BCE0` (resident `0xE2024`, `0xE2028`, `0xE202C`); `A:` at
`0x8008BD04`, `0x8008BD18`, `0x8008BD1C` (resident `0xE2050`, `0xE2064`,
`0xE2068`); `ATAM` at `0x8008BD08`, `0x8008BD10`, `0x8008BD20`, `0x8008BD28`
(resident `0xE2054`, `0xE205C`, `0xE206C`, `0xE2074`). `ATAM` is referenced at
`0x80081500` (`0x8008BD08`), `0x800814F0` (`0x8008BD10`), `0x80081490`
(`0x8008BD20`); `0x8008BD28` is not referenced as an `LDI:32` in ramcode but is
the first word of the 14-word table copied to `0x80200000`
(`0-parent-syscall-proof.md`). `A:` is referenced at `0x80081534`
(`0x8008BD04`), `0x800814DA` (`0x8008BD18`), `0x800814C4` (`0x8008BD1C`);
`A:\` at `0x80081868` (`0x8008BCD8`), `0x80081768` (`0x8008BCDC`),
`0x800815BE` (`0x8008BCE0`). `[unknown]` Whether "ATAM" is a driver name, a
device tag or an initialisation pattern; settle with the FS driver
documentation/symbols or a runtime trace of the call sites.

`[code]` Volume-label string `VOL` at `0x8008BF08` is passed as `R4` at
`0x80088DE6` with `R7=0x10000008` to `CALL:D 0x80088932`; `0x8008BF0C` is the
30-entry jump table (§C.3). `[code]` `0x8008C0FC` is a 256-byte character-class
table used at `0x800818EC` (`LDUB @(R13,R0)` where `R13 = char+1`), whose `0x40`
bit at `0x800818F0` selects the `a`→`A` conversion in the filename matcher.
`[code]` `0x8008C12D` holds 10 spaces and `0x8008C15E` the pattern
`PPPPPP@@@@@@@@@@@@@@@@@@@@` (data, no static `LDI:32` reference found).

`[code]` Version string `Ver.0.03  Q0830 2011/09/12` at `0xFFBC4` (resident file
`0x1FBC4`); `[doc claim]` `RESIDENT-CODE.md` §4 says main reads a pointer to it
from `0xFFBC0` at `0x197EEA`/`0x206E74`. `[code]` Banner
`6Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON
COPYRIGHT(C) FUJITSU LIMITED 1994-1999` at resident `0xE0F8D` (file `0xF8D`).
`[code]` No filename pattern beyond `R830????.BIN` and `L830????.BIN` occurs as
an ASCII string in these images; no "A:\NIKON", ".BIN" third pattern, "TEST",
"SERVICE", "DEBUG", "CMD" or USB descriptor string occurs.

`[code]` Vector table `0xFFC00`–`0xFFFFF` (copied to `0x8008C200`, TBR): 244 of
the 256 big-endian words are `0x800800F4` (default INT trampoline); the 12 other
words are:


| word idx | ROM addr | run addr (TBR=0x8008C200) | value |
|---|---|---|---|
| 191 | `0x0FFEFC` | `0x8008C4FC` | `0x80080264` |
| 192 | `0x0FFF00` | `0x8008C500` | `0x80080820` |
| 195 | `0x0FFF0C` | `0x8008C50C` | `0x8008427E` |
| 209 | `0x0FFF44` | `0x8008C544` | `0x80081BE2` |
| 210 | `0x0FFF48` | `0x8008C548` | `0x80081BC0` |
| 228 | `0x0FFF90` | `0x8008C590` | `0x8008345A` |
| 231 | `0x0FFF9C` | `0x8008C59C` | `0x80087D68` |
| 235 | `0x0FFFAC` | `0x8008C5AC` | `0x80083550` |
| 241 | `0x0FFFC4` | `0x8008C5C4` | `0x800802E2` |
| 247 | `0x0FFFDC` | `0x8008C5DC` | `0x800802E2` |
| 248 | `0x0FFFE0` | `0x8008C5E0` | `0x800802E2` |
| 255 | `0x0FFFFC` | `0x8008C5FC` | `0x000E0000` |

`[code]` Word 255 (`0xFFFFC`) = `0x000E0000`; `[doc claim]` that the FR CPU takes
its reset vector from `0xFFFFC` is architecture knowledge
(`RESIDENT-CODE.md` §1). `[emulator]` `0-parent-syscall-proof.md` §0/§3 shows
`INT #0x40` → `0x80080264` via `TBR + 0x3FC − imm*4`; vector word 191 at run
`0x8008C4FC` = `0x80080264`. `[unknown]` What the other ten vector numbers are
(interrupt sources): FR/Expeed interrupt manual or a runtime trace.

`[code]` No code-proven service/test entry other than the kernel boot
(`0xE0BFA JMP @R0` → `0x800802EE`) and the three tasks was found; [unknown] for
PTP/USB service commands, key combinations and hardware straps — settle with a
camera-side runtime observation, a USB command trace or main-firmware analysis
(none performed). `[camera]` Quoted only, `RECOVERY-DEEP.md` §2.3: a no-card
power-on with all listed controls held "did not leave the camera dead"; no error
code or mode is inferred from that.

## E. Emulator proofs and limits

### E.1 `GateProof.java` (real `resident.bin` bytes, synthetic port page) `[emulator]`

Harness (in `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace`):
`DebuggableMemory(false)`, `loadFile(resident.bin, 0xE0000, false)`,
`mem.map(0x50000000, 0x1000, true,true,true)` zeroed and `mem.store8(0x50000119,
pin)`, `mem.map(0x80200000, 0x10000…)`, `FrCPUState(0xE026A)`, `SP=0x80208000`,
`Platform(MasterClock)`, `FrEmulator.setContext(mem,cpu,new FrInterruptController(p))`,
then 12 `onClockTick()` steps from `0xE026A`. **Results (verbatim)**:

| injected `[0x50000119]` | `R0` after `LSL #5` | `[0x50000102]` | final PC |
|---|---|---|---|
| `0xA4` | `0x80` | `0x80` | `0xE0286` |
| `0xA0` | `0x00` | `0x00` | `0xE0286` |
| `0x00` | `0x00` | `0x00` | `0xE0286` |
| `0xFF` | `0x80` | `0x80` | `0xE0286` |

`[emulator]` So `0xE0270 LDUB`, `AND #0x04`, `LSL #5` and `0xE027E STB` move bit
2 of `0x50000119` to bit 7 of `0x50000102` on the real bytes. This proves the
instruction sequence and synthetic memory effect, **not** any hardware connection.
Stubbed: the port page and stack are plain RAM; no `ExpeedPinIoListener`, no I/O
ports, no REALOS kernel/tasks, no DMA, no external interrupts, no real flash/SD,
no USB, no camera. `CALL @Rn` annotations not used.

### E.2 `VectorProof.java` (reset decision on real bytes) `[emulator]`

Same stubs, plus `mem.store32(0xDFFFC, vec)` and `PC=0xE0280`, stepping to the
first PC outside `0xE0280`–`0xE02A0`. `[emulator]` Results:

| `[0xDFFFC]` | `[0x50000119]` | first PC after the block |
|---|---|---|
| `0xFFFFFFFF` | `0xA4` | `0x0E02A6` (stay-in-resident path) |
| `0x00040000` | `0xA4` | `0x00040000` (main) |
| `0x00000000` | `0xA4` | `0x00000000` |

`[emulator]` Trace shows `0xE028C BEQ` not taken for `0xA4`, `0xE029A CMP
R0,R1`, `0xE029C BEQ` taken only for `0xFFFFFFFF`, otherwise `0xE029E JMP @R1`.
`[unknown]` The value `[0xDFFFC]` on the real camera in each recovery case; settle
by a camera USB read of `0xDFFFC` (not performed).

### E.3 `jshell` opcode decode `[emulator]`

`FrInstructionSet.instructionMap` decoded the exact loader opcodes listed in §A.1
(classpath `tools/nikon-firmware-tools/Java/Emulator/batch_build/classes`, JDK 21
jshell). This proves the FR operand formats (`#u,@i;Iu`, `j,i`, `#d,i`), i.e. that
`ADD`/`SUB` write `Ri` and that bit-op immediates are nibble masks. No instruction
was executed in this step.

### E.4 `decode.jsh`, `GateProof.java`, `VectorProof.java`, `census.py`,
`gen_tables.py`, `assemble.py` and the `parts/` tables are the generated
artifacts of this census; all are under
`%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace`. `[emulator]` Limits of
the emulator used throughout: no kernel (µITRON/REALOS tasks and events), no DMA,
no external interrupts, no real flash/SD, no I/O-port model (the D5100-specific
14-port `ExpeedPinIoListener` is not attached), no kernel boot, no camera. All
results are facts about the stock bytes under synthetic state.

## F. Explicit `[unknown]` list (by address), and what would settle it

| address / item | unknown | what would settle it (none performed) |
|---|---|---|
| `0x50000119` bit 2 (`0xE0270`, `0xE0286`) | which button/signal physically drives the reset gate; its level at normal power-on | SoC datasheet / D3200 port+reset model; runtime read of that byte with controls held; camera USB read (`RESIDENT-CODE.md` §"Button watch") |
| `0x50000102` bit 7 (`0xE027E`) | what it drives and who consumes it | hardware register manual/schematic, board-level logic-analyser trace, runtime read, camera USB read |
| `0x50000001` bit 0 (`0xE0232`), `0x50000219`/`0x50000319`/`0x50000202` init bytes | physical meaning of each config byte beyond 1=output/0=input `[emulator]` | SoC datasheet, D3200 port model, runtime reads |
| `0x50000107` bit 4 / `0x5000010C` bits 4 and 7 | which peripheral line each is (handshake, LED, watchdog kick?) | SoC datasheet, runtime read, camera observation |
| `0x64000024` bits 16/18 (`0x800825B4`, `0x80084A9C`) | polarity/meaning of card-detect/status bits | SD-host datasheet, SD-host-capable emulator with measured values, runtime read |
| `0x64000000` offsets `0x30`/`0x38` R5 values | which value is CMD2/CMD8/CMD18/CMD55/ACMD41/ACMD51 | SD-host datasheet, SD-command trace in an emulator |
| `0x4007xxxx`/`0x4017xxxx` (65 pairs, `0xE02A0`–`0xE0880`) | function of the mirrored register banks | SoC hardware manual, D3200 peripheral model, runtime reads |
| `0xB0`, `0xBD`, `0x40`, `0x41`, `0x42`, `0x100`, `0x10E`, `0x440`, `0x7EF`, `0x6B000000`, `0x0046F`, `0x00448`, `0x048`, `0x04E` | device/register identity and the meaning of written values | SoC register manual, D3200 peripheral model, runtime reads |
| `0x8009551F` bits 0/6 | status-bit semantics | kernel/FS-capable emulator run or runtime read |
| `0x8009577C` (0→1→2), `0x80200038` step counter semantics | kernel phase / blink count interpretation on hardware | kernel-capable emulator run, camera LED observation |
| `0xDFFFC` at runtime (`0xE0292`, `0x8008194C`) | whether blank in the no-card power-on case | camera USB read, flash model emulator |
| `0xFFFFFFF5` syscall (`0x800800F2`, `0xE0D46`), `INT #0xA0` bytes at `0xE2182` inside the ramdata copy | unmodelled syscall service; whether that byte is ever executed | REALOS/FR kernel manual, kernel vector decode, kernel-capable emulator run, a DFR of `0xE2024`-`0xE254C` as DATA |
| `0x8008BD08/10/20/28` "ATAM" | driver name, device tag or pattern | FS driver docs/symbols, runtime trace of `0x80081490`/`0x800814F0`/`0x80081500` |
| `0x8008BF0C` command numbers 1–30 | meaning of each command; any test/service entry | FS API docs, runtime trace of `0x8008B25C` |
| `[handle+0x0C]` `0x0B` (`0x8008152E`), `0x43`/`0x0F` to `0xB0`/`0xBD` | driver/peripheral command semantics | driver docs, runtime trace |
| other vector entries (words 191–255) | which interrupt sources they serve | FR/Expeed interrupt manual, runtime trace |
| `0x9D380020` and other `0x9D...` addresses | harness sentinels vs main-firmware RAM | `tools/fr-harness/*.java` (settled: harness), main-image analysis |
| `0xAD8B` | not a loader constant; CRC-16 of official block1 | `docs/SAFETY-HEADROOM-AUDIT.md` (settled as `[doc claim]`) |
| `; 0x00000000` / `; 0x00000001` annotations | real address-0 traffic or zero-register propagation | emulator trace of register state at those sites |
| USB/PTP service commands, key combinations, hardware straps | any other entry into the loader | camera USB read (ask first), main-firmware analysis, kernel-capable emulator |
| `0x800832CE CALL @R0`, 25 kernel handlers, `0xE0BFC` | whether computed calls reach flash routines, jump-to-main or extra resident entries | full kernel-capable emulator run with watchpoints on `CALL @Rn`/`JMP @Rn`, control-flow reconstruction |

## G. Tagged summary (≤300 words)

`[code]` Complete census of the three loader images (60,684 + 17,733 + 2,122
instructions): 86 resident + 5 ramcode distinct `0x5000....` bytes, 128 + 33 LDI
sites, 117 + 21 resolved accesses, 0 kernel port accesses; 5 `0x6400....`
constants / 177 sites with 8 resolved reads/writes and four proven SD-host
helpers; 130 chip-setup addresses (65 mirrored `0x4007xxxx`/`0x4017xxxx` pairs)
with 132 halfword writes; `0x40AAA`/`0x40554` unlock sequence (`0xAA/0x55/0x80/
0xA0/0x30/0xF0`); 28 `0x8000xxxx` return codes / 96 sites; 42 `0x8020....`
constants / 195 sites and 5 `0x80800000` sites; no `0x9Dxxxxxxxx` constant in any
image (`0x9D380020` is a harness sentinel). `[code]` Inputs proven to change
behaviour: `0x50000119` bit 2 and `[0xDFFFC]` (`0xE028C`/`0xE029C`/`0xE029E`),
`0x50000001` bit 0, `0x50000107` bit 4 (six `BTSTH` + `BEQ` sites),
`0x64000024` bits 16/18, `0x55AA` MBR signature at `0x8008266E`/`0x80082680`,
`0x55`/`0xAA` compares, `0xFF − sum` serial checksum, R830 `0xC80000` and L830
`0x20000` size checks, `0x80001006` mount code, `0x8009551F` bits 0/6,
`0x80200038` blink counter, 3-attempt retry loops. `[code]` Hidden structures:
serial commands 1/2 with a 16-byte record table at `0x8008BDAC` and empty handler
`0x800835C6`, a 30-entry command table at `0x8008BF0C`, 89 `INT #0x40` sites with
exactly 10 syscall numbers, 256-word vector table with 12 non-default entries,
`0xFFFFFFF5` unmodelled. `[code]` Strings: `A:\`, `A:`, `ATAM`, `VOL`,
`R830????.BIN`, `L830????.BIN`, version and REALOS banner; no service/test/USB
string. `[emulator]` Gate/vector runs prove the bit-2→bit-7 copy and the three
reset outcomes on real bytes with synthetic RAM; opcode decode proves FR formats;
limits: no kernel, DMA, external interrupts, real flash/SD, I/O ports, camera.
`[unknown]` All physical bit/register meanings, `0xDFFFC` runtime value, command
semantics, other service entries; settle with SoC datasheet, D3200 port model,
runtime/USB reads or kernel-capable emulator (none performed).


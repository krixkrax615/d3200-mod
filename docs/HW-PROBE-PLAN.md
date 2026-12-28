# Hardware-level codec probe builds (2026-12-28)

Goal: since USB FC01 reads of codec registers/windows return zeros and the codec program is
encrypted, use small FR firmware probes (recovery hook `R8300000.BIN` as back-out) to test what the
FR CPU can read/write on the codec side and to look for a codec memory readback channel.

## HWPROBE1 (patch id 123, on PLAY6B base)

- Build MD5 `3880a636c1135230665bdd2295aef3da`; `verify-image.py` focused run OK; `preflash.py` OK;
  recovery `firmware/recovery/HWPROBE1-main-program.bin` MD5 `85c76dea2dbe832ecbba5125c74703bc`.
- Hook: `0x6AB34` is called once after codec firmware download + event flag at `0x6A0AE`. Its call
  `LDI:32 #0x6D666,R12; CALL @R12` at `0x6AB36` is replaced by `LDI:32 #0x557480,R12; CALL @R12`.
- Cave `0x557480` (476 B, all-FF run after the id-120/121/122 caves): `ST RP,@-R15`;
  `LDI:32 #0x6D666,R12; CALL @R12` (original callee); then 28 reads (32-bit `LD` or 16-bit `LDUH`)
  stored as dwords at work base `+0x1700` (`0xC089CF00..`, FF gap in every work dump):
  - `0x50010100`, `0x50010120`, `0x50010130`, `0x50010134`, `0x50010008`, `0x50018050` (LD)
  - `0x50014100` (LDUH), `0x50014104`, `0x50014108` (LD), `0x5001410C` (LDUH)
  - `0x50014900` (LDUH), `0x50014904`, `0x50014908` (LD), `0x5001490C` (LDUH)
  - `0x50014114`, `0x50014118`, `0x5001411C`, `0x50014124`, `0x50014128`, `0x50014158`, `0x5001415C` (LD)
  - `0x67020000`, `0x67020010`, `0x67020014` (LD)
  - `0x67030000`, `0x67030004`, `0x67030008`, `0x6703000C` (LD)
  - marker `0x50524F42` ("PROB") stored at `0xC089CF70` (work `+0x1770`).
- `LD @R15+,RP; RET` restores return. All encodings copied from existing instruction patterns in the
  image (`9F8C` LDI:32 R12, `9F8D` LDI:32 R13, `04C4`/`05C4` LD/LDUH @R12,R4, `14D4` ST R4,@R13,
  `1781`/`0781` RP push/pop, `971C` CALL @R12, `9720` RET).
- Test: flash, power on to shooting mode (no recording needed), connect USB, dump `0xC089B800` len
  `0x2000` and read work `+0x1700..+0x1774`; marker confirms the probe ran; then interpret values.
- If the camera does not boot or behaves badly: recovery card with `R8300000.BIN`
  (`firmware/recovery/PLAY6B-main-program.bin`) / flash `PLAY6B`.

## Next probes (after HWPROBE1 result)

- HWPROBE2: after download, write a target address to `0x67020010` and read `0x67030000..` /
  scan windows to test for a codec memory readback path.
- HWPROBE3: register/bus scan of other candidate windows if HWPROBE1 shows non-zero readable codec regs.

## HWPROBE1 camera result (2026-12-28 11:04-11:05)

- `[camera]` Build bytes present (`0x557480` cave, `0x6AB36` hook). At idle boot and after a 1080p24 attempt:
  probe values at work+0x1700 stayed FF (marker not written); `[0x9D325EEC]`/`[0x9D28FC28]` = 0 before recording,
  = 0xC089B800 after. Recording stopped after ~0.5 s (same as codec-boot failure): the probe cave clobbered
  R13/R4 (callee-saved in FR ABI) across 0x6AB34's caller; codec boot task is on the record-init path.
- Fix: **HWPROBE1B** (id 124, MD5 `546dbb09b3bc64128aa471541d52c99f`, verify OK, preflash OK, recovery
  `firmware/recovery/HWPROBE1B-main-program.bin` MD5 `213297024e959c66bebd3cb1800a2a5e`): same hook, new cave
  at `0x557700` using only caller-saved R0/R1/R2 (R1=addr, R0=data, R2=dest) for the 28 reads.

## USB service commands classified (agent K, `[code]`)

- 83 commands at `0x356968..0x356FE4` classified in `bigger-file/agents/K-usbcmds.md` (temp report).
- `0xFE34` = arbitrary FR memory read (only generic read primitive). `0xFD34` write-memory counterpart is a stub
  that always fails.
- **`0xFD31`/`0xFDC1`** (`0x20715C`/`0x2074CC`): `memcpy(*[0x9D9E4294 or 0x9D9E42B0] + P1, host, P2<=0x800)` with
  **P1 unchecked -> de-facto arbitrary write**; `0xFE31`/`0xFEC1` are the matching reads. Gate `0x20B714`
  requires state (`[0x9D321598]==code`, `[ctx+0]==0x18`); FC01/FC02 set state 0, **FCB3(1)** arms state 1.
- Flash-write surfaces: FD63/FE63 = 0xDA0000 (128 KiB R/W); FC31/FC32 = D40000/D60000/DC0000/DE0000/E00000/E20000;
  FCC1/FC94 = 0xD80000 SYSTEMFIXADJUST; FD80 erase D00000/D20000; FC82/FC73 magic verify/settings restore.
- FDB1/FEB1 = 61-item RAM settings R/W; FDB2/FEB2 <0x100-byte path; FD1C/FE1C bit-banged serial R/W; FCA*/FC9x
  display/I2C/backlight regs.
- No handler directly touches codec addresses (0x6702/6703xxxx, 0x50014xxx, 0x014D2/4Exxx).

## HWPROBE1C camera result (2026-12-28 11:17) `[camera]`

- Build bytes confirmed: hook `0x6AB36 = 9F8C00557900 971C`, cave at `0x557900`. Work `+0x1770 = 50524F42` -> probe ran.
- FR-side reads succeeded (values big-endian dwords stored at work `+0x1700`):
  - `0x50014104 = 0x00000000`, `0x50014108 = 0x001FE000`, `0x5001410C = 0x00000780`
  - `0x50014904 = 0x00000000`, `0x50014908 = 0x000FF000`, `0x5001490C = 0x00000780`
  - `0x67020000 = 0x80010001`
- `[camera]` This proves FR `LD/LDUH` can read the codec geometry/status registers (the USB FC01 zeros are only the USB read path; the registers are NOT write-only). Values are stock 1920x1088 (build is PLAY6B + probe only).
- `[camera]` User reports recording still stopped after ~0.5 s with HWPROBE1C, so one of the reads (likely `0x67020000`, a status/ack register with possible read side effects) or the extra hook/cave timing broke codec boot. Isolation build **HWPROBE1D** (id 126, MD5 `ee02ec61725cb4b6f98eeeadb6caed1c`, verify/preflash OK, recovery `firmware/recovery/HWPROBE1D-main-program.bin` MD5 `5aa7aaf43fd869b19cb93d685a76c329`): hook+cave structure only, writes marker `PROB` and does NO hardware reads.

## HWPROBE1D result and cause of record failures (2026-12-28 11:27) `[camera]`/`[code]`

- HWPROBE1D (id 126) flashed: hook/cave present (`0x6AB36 -> 0x557A00`). Recording started, then stopped by itself after
  a few seconds; event 0x37 = `0x00331107` (force-stop bit 0x1000), work counters partially filled. Marker at
  work+0x1770 was gone (FF).
- Cause: codec-control block `0xAB840` registers work windows via `0xF4E70`: window `0x0F` base `0x82001700` (work+0x1700),
  descriptor `0x17C4`/`0x17E0` — **work+0x1700 is a queue window, not free space**. Writing markers/results there
  corrupted codec init/queue state (HWPROBE1/1B/1D: 0.5 s or few-second force-stop; HWPROBE1C's queue write happened
  before read so values were still read out, but the same corruption stopped recording).
- Safe scratch: work **+0x1BA0..+0x1C7F** (0xE0 bytes) is all-zero in every good/failed work dump (no writes by FR/codec).
- **HWPROBE2** (id 127, MD5 `12008f36c9d1677fd4f87c18168cb1ea`, verify OK, preflash OK, recovery
  `firmware/recovery/HWPROBE2-main-program.bin` MD5 `203575fd0c2b19e95874c3cd2ba8e80a`): hook `0x6AB36->0x557C00`,
  marker `PROB` at work+0x1BA0, progress index at +0x1BA4 before every read, 28 results (BE dwords) at +0x1BB0:
  geometry regs, aux regs, boot/control regs, 0x67020010/14, 0x67030000..0C, and `0x67020000` last.

## HWPROBE2 camera result (2026-12-28 11:34) `[camera]`

- Recording normal with probe active (user: "recording seemed fine"); build bytes confirmed (`0x6AB36 -> 0x557C00`),
  marker `50524F42` at work+0x1BA0, progress `0xFFFFFFFF` (all 28 reads done, no fault).
- Values (BE dwords at work+0x1BB0..):
  - `0x50014104 = 0`, `0x50014108 = 0x001FE000`, `0x5001410C = 0x00000780`
  - `0x50014904 = 0`, `0x50014908 = 0x000FF000`, `0x5001490C = 0x00000780`
  - `0x50014100 = 0x00EF`, `0x50014900 = 0x02B8` (LDUH)
  - `0x50014114/18/1C/24/28/58/5C = 0` (read zero)
  - `0x50010100/20/30/34 = 0`, `0x50010008 = 0xA6800000`, `0x50018050 = 0`
  - `0x67020010 = 0x0108BC00` (last codec-download target, record 8 target of variant B!), `0x67020014 = 0`
  - `0x67030000/04/08/0C = 0` (staging window reads zero), `0x67020000 = 0x80010001`
- So FR can read codec registers including the download target register; the staging window is not readable (zeros).
- **HWPROBE3** (id 128, MD5 `173360d650b08cfb221f5c621b4f013f`, verify OK, preflash OK, recovery
  `firmware/recovery/HWPROBE3-main-program.bin` MD5 `593633dfb7915c1e2351ce7d6b445bc7`): tests write
  `0x67020010=0x01490000` then read `0x67020010` + `0x67030000..0C`, restore, sweep `0x50014000..0x140A0`,
  and write test `0x50524F43` to `0x9D1A0000`; progress marker before every step.

## HWPROBE3 camera result (2026-12-28 11:41) `[camera]`

- Marker `PROB` at work+0x1BA0, progress 52 (all steps done); recording normal.
- `0x67020010`: init `0x0108BC00`; writing `0x01490000` reads back `0x01490000` -> register is R/W; restoring
  `0x0108BC00` reads back correctly.
- Reading `0x67030000/04/08/0C` after setting target = `0x01490000`: all `0x00000000` -> the staging window is
  write-only, not a codec memory readback path.
- Sweep `0x50014000..0x500140A0` step 4: all zero.
- Write test: `0x9D1A0000 = 0x50524F43` persisted and USB reads it back -> `0x9D1A0000` region is writable RAM
  (available as larger probe scratch).

## HWPROBE4 (id 129): merged next-step probe - recording-start register sweep (2026-12-28)

- Build MD5 `0cb80f025e63b530b828f7cab10ce906`; verify OK; preflash OK; recovery `firmware/recovery/HWPROBE4-main-program.bin`
  MD5 `281d5f9c434d3ea650accdf9798310e5`.
- Hook: `0x64D32` (`LDI:32 #0x6A2DE,R12; CALL @R12`, inside record start 0x64D08, after the mode config call
  0x69ED2 -> 0x87CBA) replaced by `LDI:32 #0x558400,R12; CALL @R12`.
- Cave 0x558400 (11562 B): pushes RP, writes marker 0x50524F42 at `0x9D1A0FF4`, then 384 `LDUH` reads with
  progress index at `0x9D1A0FF0` before each read: `0x50014000..0x500141FE` step 2 (256) and
  `0x50014900..0x50014A00` step 2 (128); values stored as BE dwords at `0x9D1A0000..0x9D1A05FF`; then progress
  0xFFFFFFFF, calls original 0x6A2DE, returns. Uses R0/R1/R2/R12 only; preserves R8/R9.
- Test: flash; record 1080p24 clip; USB dump `0x9D1A0000` len `0x1000`; record 720p60 clip; USB dump again;
  diff the two sweeps -> any mode-dependent register beyond the known 0x14104/08/0C and 0x14904/08/0C.

## HWPROBE4 camera result (2026-12-28 11:50/11:52) `[camera]`

- 1080p24 recording: sweep complete (progress FFFFFFFF, marker PROB), 50 non-zero words. Values include
  `0x50014100=0x00EF`, `0x50014108/0A=0x1FE000`, `0x5001410C=0x780`, `0x50014900=0x02B8...`,
  `0x50014908/0A=0x000FF000`, `0x5001490C=0x780`, and a previously unknown set of readable words in the
  mirror bank `0x50014910..0x5001498A` (e.g. `0x50014914=0x00044000`, `0x50014918=0x00066000`,
  `0x5001491C=0x200`, `0x50014926=0x4800`).
- 720p60 recording (work `+180A=0205`, `+1B88=0501`): sweep complete. Diff 1080p -> 720p (non-zero words):
  - `0x14108/0A`: `0x1FE000 -> 0x000E1000`; `0x1410C`: `0x780 -> 0x500`
  - `0x14908/0A`: `0x000FF000 -> 0x00073000`; `0x1490C`: `0x780 -> 0x500`
  - `0x14914`: `0x44000 -> 0xF000`; `0x14918`: `0x66000 -> 0x16800`; `0x1491C`: `0x200 -> 0x140`;
    `0x14926`: `0x4800 -> 0x1800`
  - all other mirror-bank words equal in both modes; nothing else in `0x50014000..0x500141FF` differs.
- Conclusion: in the two codec register banks the only mode-dependent registers are already-known geometry/pitch
  (`14104/08/0C`, `14904/08/0C`) and the auxiliary regs (`14914/18/1C/26`) that BF1A/UV/UV-MB builds did not
  patch (their semantics unknown; 0x87FEA-0x880A6 write values `0x44000/0x66000/0x200/0x4800`). No hidden
  coded-size register found in these banks.


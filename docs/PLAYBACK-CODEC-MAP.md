# Playback → codec frame handoff and return (2026-12-26, code reading only)

New trace on the corrected model. Sources: `d3200-b1-full.asm` (49.8 MB disassembly) and
`decoded-d3200/b830104a.bin` (mem = file offset + `0x40000`, big-endian). Nothing was patched, built,
flashed, copied or read from the camera in this session. Every claim below carries the address, what was
read there, and one of `[camera] [emulator] [code] [guess] [unknown]`; `[inference]` is used only for the
patch-causality reasoning requested by Claude Code and is never upgraded to `[camera]`.

## 0. Ground rules carried in

| Address / fact | What was read | Tag |
|---|---|---|
| Firmware image occupies `0x40000`-`0xCBFFFD`; constants in that range are addresses or SIZES | `REPLY-TO-MIMO.md`, §§3,5 | `[code]` |
| `0x04000000` = 64 MB (playback regions, `0x6E446`), `0x00600000` = 6 MB, `0x00800000` = 8 MB | `REPLY-TO-MIMO.md` §3 | `[code]` |
| Codec registers `0x50014xxx`; playback stream base/size `0x50014158`/`0x5001415C` written `0x888AC`-`0x888C4`; 2nd channel `0x50014958`/`0x5001495C` at `0x888CE`-`0x888E6` (recording side) | `REPLY-TO-MIMO.md` §5; confirmed below from code | `[camera]` for `[0x9D28FC28]` value, `[code]` for the rest |
| `[0x9D28FC28]` = `0xC089B800` (codec shared work area, playback region 2) | `REPLY-TO-MIMO.md` §5 | `[camera]` |
| `0xFC32` / handler `0x2072E0` write flash — never call | `REPLY-TO-MIMO.md` §4 | `[code]` |
| Patches are Class A (ROM data) / Class B (instruction immediates) only | `REPLY-TO-MIMO.md` §7 | `[code]` |
| Playback fails on builds with ids 94 and 95, 720p included; stock firmware not re-tested; ~2 s load then exit; "slow media" after 96 ticks (~4 s) | `KNOWLEDGE-MAP.md` §§9c, 11, 13 | `[camera]` |
| Exit code `0x9D29096C` = 3 ("gave up waiting for a picture"); 4 = read/size/decoder request error | `KNOWLEDGE-MAP.md` §10, §11 | `[camera]` |

> **Correction 2026-12-26:** stock firmware was tested later (`KNOWLEDGE-MAP.md` section 14). The same applies to sections 5 and 6 below.

## 1. The three tasks and who starts them

| Address | What was read | Tag |
|---|---|---|
| `0x69290` | task bootstrap: logs string at `0xD18C4` (`movie_ctl: cc task start`); arg R8==0 → `0x64E30` (encode_cc), else → `0x71A18` (**decode_cc**); ends `INT #0x40` with R12=`0xEB` | `[code]` |
| `0x692D8` | logs `0xD1890` (`movie_ctl: ent task start`); arg==0 → `0x654EC` (encode_ent), else → `0x71574` (**decode_ent**) | `[code]` |
| `0x69320` | logs `0xD185C`; arg!=0 → `0x71C90` (**decode_disp**) | `[code]` |
| `0xD1840`-`0xD18DC` | ROM strings `movie_ctl: disp task end`, `... disp task start`, `... ent task end`, `... ent task start`, `... cc task end`, `... cc task start` | `[code]` |
| `0x71574` | decode_ent entry: logs `0xD26F8` (`decode_ent: ent task start`), `INT #0x40` R12=`0xD0`, R4=`0x37`, R5=`0x100000` | `[code]` |
| `0x71A18` | decode_cc entry: logs `0xD2628` (`decode_cc: cc task start`), `INT #0x40` R12=`0xD0`, R4=`0x37`, R5=`0x10000` | `[code]` |
| `0x71C90` | decode_disp body, `ENTER #0x040`, reads `[0x9D290924+0x14]` as a state | `[code]` |
| `0x197C28` | logger target of every `ERROR##` call in this area; empty stub per `KNOWLEDGE-MAP.md` §10, so named errors are discarded | `[code]` |

## 2. Sending a frame: decode_ent → `0x7185A`

| Address | What was read | Tag |
|---|---|---|
| `0x715C6`, `0x716C4` | decode_ent waits: `INT #0x40` with R12=`0x96`, R4=&flagword (`R14-0xC`), R5=`0x37`, R6=`0x400A00`, R7=2; returned bit pattern stored at `[R14-0xC]` (`0x715E6`, `0x716DA`) | `[code]` |
| `0x715EE`-`0x7165E` | tests bits `0x800`, `0x200`, `0x400000` of the flag word; `0x800` → logs `0xD26CC`, sets `0x9D29096C`=4 (`0x7160E`), jumps `0x717A2`; `0x200` → logs `0xD26AC`, exits; `0x400000` → `INT #0x40` R12=`0xD0`, R5=`0x800000`, then loops | `[code]` |
| `0x7165E`-`0x7167C` | reads `[0x9D290964]` (mode), calls `0x717DA` with R4=&local, R5=0 or 1 (mode 3 selects the "max" variant) | `[code]` |
| `0x717DA`-`0x71856` | buffer selector: walks 4 descriptors `0x9D290998 + i*0x3E0`, accepts state==1 (`0x717FC`), reads `[desc+0x10C]` (`0x71804`) and returns the smallest (R5=0) or largest (R5=1) index through `@R4` | `[code]` |
| `0x7169C` | `ST R1(=2),@(R13,R0)` → selected descriptor state 1 → 2 | `[code]` |
| `0x716AE` | R6 = 4 if mode 2/3, else 8 (flag passed to `0x7185A`) | `[code]` |
| `0x716B6`-`0x7179A` | inner loop over frames R9=0..`[desc+0x18]` (`0x71794`); each iteration calls `0x7185A` at `0x7173A` with R4=buffer index (`[R14-8]`), R5=frame index (R9), R6=4/8, R7=&`[R14-4]`; failure → `0x9D29096C`=4 and `INT #0x40` R12=`0xD0` R5=`0x200` (`0x71744`-`0x71758`) | `[code]` |

### `0x7185A` — per-frame NAL/entry submit

| Address | What was read | Tag |
|---|---|---|
| `0x71864` | R11 = `&0x9D290960` (submit counter) | `[code]` |
| `0x7186A`-`0x7187E` | copies 4 bytes of a ROM table (`0xD2C4C`+1..4) to `R14-0x20`+1..4. ROM bytes at `0xD2C4C`: `00 00 00 01 00 06 F0 AA ...`; the 4 copied bytes are `00 00 01 00` | `[code]` |
| `0xD2C4C` | the exact role of this 4-byte table (Annex-B start-code-like prefix?) | `[guess]` |
| `0x71880` | bounds check `CMP #0x4,R4` → buffer index must be < 4, else -1 | `[code]` |
| `0x71894`-`0x718A2` | `MULU #0x3E0,R4`, R8 = `0x9D290998 + idx*0x3E0` (GOP descriptor, 0x3E0 bytes each) | `[code]` |
| `0x718A6`-`0x718AC` | compares `@(R14,0x018)` (a stack argument used as frame index below) with `[R8+0x18]`; exact ABI relation to the caller's R5 (frame index) | `[unknown]` |
| `0x718B8`-`0x718C2` | compares R6 with `[0x9D290820]` (global count/limit) | `[code]` |
| `0x718CC`-`0x718DA` | calls `0x6A676` with R4=`R14-8` → obtains a free picture-slot index from the 9-entry queue; require return 0 | `[code]` |
| `0x718E4`-`0x718F6` | R10=`R14-0x20`; `0x6935E` (memset wrapper, calls `0x26C1D2`) with R5=0, R6=`0x14` → zeroes a 0x14-byte local entry record | `[code]` |
| `0x718F8`-`0x71924` | fills the record from descriptor arrays indexed by `@(R14,0x018)<<2`: `[0x9D290960]` → `-0x1C`; `[desc+0x278]` → `-0x18`; `[desc+0x10C]` → `-0x14`; `[desc+0x1C]` → `-0x10`; `[desc+0x2F0]` → `-0x0C` (R8, used as a pointer) | `[code]` |
| `0x71926`-`0x7192A` | increments `[0x9D290960]` (submit counter) | `[code]` |
| `0x7192C`-`0x7197A` | loop: `0x69370` (memcpy, byte/word copy) copies 4 bytes from `[R8]` into `R14-4`, then 4 bytes from the local record into `[R8]`; R8 advances by `[R14-4]+4`; bound `[R14-0xC]+[R14-0x10]`; overflow logs `0xD2670` (`ERROR## decode_ent: nal size`) at `0x7195C` and returns -1 | `[code]` |
| `0x7197C`-`0x71984` | calls `0x6A74E` with R4=`[R14-8]` (free picture-slot index) and R5=R10 (`R14-0x20`, the 0x14-byte record) — **this is the actual handoff** | `[code]` |
| `0x71996`-`0x719A2` | increments `[0x9D290820]` on success | `[code]` |
| `0x719A6` | `ST R0,@R9` → returns result (0 / -1) to decode_ent's `[R14-4]` | `[code]` |

### The submit chain under `0x6A74E`

| Address | What was read | Tag |
|---|---|---|
| `0x6A74E` | calls `0x89DBE` (record setter) → `0x892CE` (ring push) → `0x69E50` with R4=7 (event/kick) | `[code]` |
| `0x89DBE`-`0x89E52` | writes a 0x14-byte record into `[0x9D313648] + idx*0x60`: `+0` = `[R5+0]`, `+4` valid bit (`BORL #1`), `+0xC` = `[R5+4]`, `+0x10` = `[R5+8]`, `+0x18` = `[R5+0xC]`, `+0x14` = `([R5+0x10] - [0x9D325EF0]) + 0xC00000`, plus `BORL #1/#2` on `+5`; index >= 9 → -1, already valid → -2 (`0xFE`) | `[code]` |
| `0x89E1E`-`0x89E32` | the `+0x14` field is a codec-relative address: caller's picture address minus `[0x9D325EF0]` plus `0xC00000` | `[guess]` |
| `0x89D8A` | matching release: clears valid bit with `BANDL #0xE` at `+4` | `[code]` |
| `0x892CE` | pushes idx (<9) into a **33-entry** ring at `[0x9D313620]` (`+0x84` write, `+0xA0` read, wraps at `0x21`), calls `0x6A8B6` (lock wrapper around `0x6AB34` → `0x6D666`), returns `0xFE` if full | `[code]` |
| `0x8935C` | pops from the companion ring `[0x9D313624]` (`+0x84` write, `+0xA0` read, 33 entries) | `[code]` |
| `0x89322` | init: `[0x9D313620]` = `[0x9D325EEC]+0x800`, `[0x9D313624]` = `[0x9D325EEC]+0x8C0`, zeroed with `0x26C1D2` (R6=`0xA4`) | `[code]` |
| `0x69E50` | event dispatcher, jump table `0xD1D64`, 9 cases (`0x69E72`-`0x69EA2`) mapping index → flag pattern `0x100/0x200/0x400/0x1000/0x2000`; calls `0x89660`; on failure logs `0xD1D44`; ends `0x24D63C` R4=2 | `[code]` |
| `0x89660` | **kick the codec**: validates R4 ∈ {`0x100`,`0x200`,`0x400`,`0x1000`,`0x2000`}, calls `0x6A8B2`, `STH #0xA680,@0x50010008`, then `0x8A8F6` with R4=flag, R5=`0x28` | `[code]` |
| `0x8A8F6` | `LDI:32 #0x50018000,R0`; `LSL #1,R5`; `STH R4,@(R13,R0)` → writes a 16-bit value at `0x50018000 + R5*2`; with R5=`0x28` the target is `0x50018050` | `[code]` |
| `0x89096`, `0x890DE` | other codec command sequences: write `0xA680` through `0x8A7B8`, then mailbox writes with R4=`0x1F`/`0x07` and indices 0/2; their purpose and whether they are start/stop commands | `[unknown]` |

> **Correction 2026-12-26:** the stride is `0x40`, not `0x60` (`0x89DDA`: `LSL #6,R4`). Also in the paragraph below.

## 3. Getting the frame back: decode_cc (`0x71A18`) and `0x89E54`

| Address | What was read | Tag |
|---|---|---|
| `0x71A40`-`0x71A50` | main wait loop: `0x24D452` with R4=`R14-8`, R5=`0x37`, R6=`0xA28`, R7=2; result flag word at `[R14-8]` | `[code]` |
| `0x71A54`-`0x71A92` | bit `0x800` → logs `0xD25FC`, jumps `0x71C0A`; bit `0x200` → logs `0xD25DC`, jumps `0x71C0A` | `[code]` |
| `0x71A94`-`0x71AC2` | bit `0x8` → `INT #0x40` R12=`0xD1` R4=`0x37` R5=`0xDF`, again R5=`0xF7`, then R12=`0xD0` R5=`0x40000`, loop | `[code]` |
| `0x71AC4`-`0x71AD4` | `INT #0x40` R12=`0xD1`; then `CALL:D 0x71C2C` with R4=`R14-4` (index out), R5=`R14-0x1C` (0x14-byte record out) | `[code]` |
| `0x71C2C` | checks R4/R5 nonzero, calls `0x6A81C`; if `[R4]` >= `0x14` logs `0xD2570` (`ERROR## decode_cc: vdpb get index over`) at `0x71C56`; returns R9 | `[code]` |
| `0x6A81C` | stores -1 to `@R9`, calls `0x893E2` (pop result ring) → then `0x89E54` with R4=popped index, R5=caller's record buffer; returns 0/1 | `[code]` |
| `0x893E2` | pops a **21-entry** ring at `[0x9D313628]` (`+0x54` write, `+0x60` read, wraps at `0x15`); returns 1 if the new read index equals the write index | `[code]` |
| `0x8942E` | pushes idx (<9) into companion ring `[0x9D31362C]` (`+0x54` write, `+0x60` read, 21 entries) | `[code]` |
| `0x893A8` | init: `[0x9D313628]` = `[0x9D325EEC]+0x1380`, `[0x9D31362C]` = `[0x9D325EEC]+0x1400`, zeroed via `0x26C1D2` (R6=`0x64`) | `[code]` |
| `0x89E54` | **the returned-picture getter**: index >= 9 → -1; R5==0 → -1; reads `[0x9D31364C] + idx*0x60`; valid bit at `+4` bit0 else -2 (`0xFE`); copies `+0`→dest+0, `+0x40`→dest+4, `+0xC`→dest+8 (PTS), `+0x10`→dest+0xC, `LDUH +0x44`→dest+0x10 | `[code]` |
| `0x9D313648` vs `0x9D31364C` | two different RAM pointers: submit-side records (`0x89DBE`) and result-side records (`0x89E54`) | `[code]` |
| `0x71B06`-`0x71B42` | decode_cc stores the returned values into `[0x9D290820]+0x14 + idx*0xC`: `+0`=1, `+4`=`[R14-0x10]`, `+8`=`[R14-0x14]`; also `[0x9D290820+4]`=1 | `[code]` |
| `0x71B4C`-`0x71BFC` | scans the 4 descriptors `0x9D290998 + i*0x3E0` for state==2, matches `[R14-0x14]` against `[desc+0x278 + j*4]` and clears `[desc+0x368 + j*4]`; when no pending entries remain calls `0x71C6E` (clears `[desc+4,+8,+0xC]`) and loops to `0x71A40` | `[code]` |
| `0x71C0A`-`0x71C28` | exit path: logs `0xD2598`, `INT #0x40` R12=`0xD0` R4=`0x37` R5=`0x20000` | `[code]` |
| `0x71C6E` | clears descriptor counters `+4`, `+8`, `+0xC` | `[code]` |
| `0x71C90`-`0x71D4C` | decode_disp: state from `[0x9D290924+0x14]` indexes jump table `0xD2CCC` (8 entries; ROM dump `0xD2CC0`-`0xD2CE3`); cases set four locals to `(6,0,9,0x60)`, `(0xF,0,0x18,0xF0)`, `(8,2,0xC,0x78)`, `(4,4,6,0x3C)`, `(0xC,0,0x14,0xC8)`, `(6,0,0xA,0x64)`; then `0x725EA` at `0x71D4C`. Whether these are GOP/frame-rate cadences | `[unknown]` |
| `0x6A8DE`, `0x6A9F0` | codec error handlers: `0x894C0`/`0x894FA` read codec status halfwords, set `INT #0x40` R12=`0xD0` event flags, and copy status halves from `[0x9D28FC28]+0x1C80..+0x1C8A` (`0x6AAB0`, `0x6A988` per `REPLY-TO-MIMO.md` §5); meaning of the halves | `[unknown]` |
| `KNOWLEDGE-MAP.md` §12 | matching is by PTS only against buffers in state 2; silent drops on index>=9, invalid bit, codec errors (flag `0x1000`) never waited on | `[code]` |
| `KNOWLEDGE-MAP.md` §12 | after the first loss, every other submitted frame gets no result (7 USB snapshots) | `[camera]` |

**Short answer to the question:** decode_ent (`0x71574`) picks a GOP descriptor and, per frame, calls
`0x7185A`, which obtains a free picture slot from the 9-entry queue (`0x6A676` → `0x9D28FC48`), builds a
0x14-byte record, walks the descriptor's NAL tables, then hands off through `0x6A74E` → `0x89DBE`
(picture record `[0x9D313648]+idx*0x60`), `0x892CE` (33-entry command ring `[0x9D313620]`), `0x69E50`
(event 7) → `0x89660` (doorbell `0xA680` at `0x50010008`, mailbox halfword at `0x50018050`). The codec
pushes the completed index into the 21-entry result ring `[0x9D313628]`; decode_cc (`0x71A18`) pops it via
`0x71C2C` → `0x6A81C` → `0x893E2` and reads the result record with **`0x89E54`**
(`[0x9D31364C]+idx*0x60`, PTS at `+0xC`), then writes it into `[0x9D290820]+0x14+idx*0xC` and matches it
to a state-2 GOP descriptor. All of the preceding steps `[code]`; that the codec is the producer of the
result ring is `[guess]` (the only CPU-side caller of `0x8942E` traced later is
`0x6A880` `[code]`; whether it is the codec's ISR is still `[unknown]`).

## 4. Codec register / mailbox map (this trace)

| Address | What was read | Tag |
|---|---|---|
| `0x8A8F6` | halfword write `0x50018000 + R5*2`; `0x8A910`/`0x8A904` is the halfword reader | `[code]` |
| `0x896AA`-`0x896B4` | `STH #0xA680,@0x50010008` (doorbell) before the mailbox write | `[code]` |
| `0x8A912`-`0x8A92A` | `0x50014000` bit 15 set/cleared by `LSL2 #15,R4` + `AND #0xFFFF7FFF`; `0x8A932` reads it back | `[code]` |
| `0x8A938`-`0x8AB24` | a long chain of tiny accessors for `0x50014100`, `4104`, `4108`, `410C`, `4110` … `4158`; `0x8AB24` writes `0x50014158`, reads it back | `[code]` |
| `0x8AB38` | writes `0x5001415C`; `0x8AB42` reads it back | `[code]` |
| `0x8AE1E`, `0x8AE32` | same pair for the second channel: `0x50014958`, `0x5001495C` | `[code]` |
| `0x8A82E`-`0x8A8E0` | accessors for `0x50010034`, `38`, `44`, `48`, `50`, `54`, `0x50010100`, `10120`, `10130`, `10134`, `0x50010F0C` | `[code]` |
| `0x894C0`, `0x894FA`, `0x89534`, `0x89562` | status/acknowledge helpers around `0x8A838`/`0x8A84C`/`0x8A82E`/`0x8A842` with lock `0x6A8B2` | `[code]` |
| `0x888A0`-`0x888CC` | `LD @(R14,0x024),R0` selects branch; playback path: `[0x9D325EF0]` → `0x8AB24` (base), result `AND #0x3FFFFFFF`, then `LDI:32 #0x00600000,R4` at `0x888BE` → `0x8AB38` (size) | `[code]` |
| `0x888CE`-`0x888EC` | other branch: `0x8AE1E` (base), `AND #0x3FFFFFFF`, `LDI:32 #0x00600000,R4` at `0x888E0` → `0x8AE32`; `KNOWLEDGE-MAP.md` §13 identifies this as the recording stream window | `[code]` |
| `0x88892`, `0x88916`-`0x8892E` | neighbouring setup: `0x8AE5A` with `0x4FB000`, `0x8A960` with `0x2FD000`, `0x8A94C` with `0x1FE000` | `[code]` |
| `0x5001415C` / `0x5001495C` | the unit of the `0x600000` size value (bytes? words? two banks?) | `[unknown]` |
| `0xB1400`-`0xCD224` | codec's own program looks encrypted; a reading, not proof | `[guess]` |

## 5. Which value patches could plausibly affect playback

Patch data read from `tools/d3200-0104-patches.json` (read-only): mem = `file_offset + 0x40000`, all `file_idx`=1.

| id | Sites (mem) | Values | Relevance |
|---|---|---|---|
| 8 | `0x27A352` (1 change, 2 B) | `0x384` → `0x2A30` (900 → 10800 s, 15 min → 3 h LiveView timeout) `[code]` | `[inference]` Low: a single LiveView timer constant; no reference from `0x71xxx`/`0x888xx`/`0x89Dxx` playback code was established, and no xref study was done `[unknown]`. |
| 24 | `0x6398C`-`0x63CD6` (72 LDI:32 immediates, Class B) | all → `0x3D09000` (64,000,000 bps) in the video bitrate setup at `0x63940` `[code]` | `[inference]` Indirect only: recording-side encoder target, so it changes the *clips*, not the player. It creates GOPs above the `0x300000` playback checks (`0x70C82`, `0x70F56`, `0x71172`), but `KNOWLEDGE-MAP.md` §11 records that **stock-rate clips fail too** on USBPLAY2, so bitrate/GOP size is not the cause of this failure `[camera]`. Whether playback checks H.264 level 4.1: `[unknown]`. |
| 40 | 18 sites: `0x20B770`, `0x20B7C6`, `0x20B7E2`, `0x20B826`, `0x20B842`, `0x208284`, `0x20829A`, `0x2082A8`, `0x1B2110`, `0x235246`, `0x15F4EA`, `0x15F600`, `0x15F606`, `0x15F614`, `0x15F61A`, `0x15F636`, `0x1863F0`, `0x186418` | mixed Class A/B values; notes say it sets the lossless flag in `0x9D264599` bit3, read by three consumers (`0x15F4CE` "codec compression-type 3/4", `0x15F592` "codec config block 0x2E/0x270", `0x186370` encoder tables `0x295A80`/`0x295AD0`) `[code]` (notes read; the three consumer sites were **not** read in this trace `[unknown]`) | `[inference]` Low-to-unknown: all 18 sites are in the still/raw-compression area; whether the "codec" named in those notes is the video codec at `0x50014xxx` is `[unknown]`. If it is a shared codec configuration, id 40 is the only member of {8,24,40} that could reach playback hardware state `[inference]`; no evidence either way `[unknown]`. |
| 95 | 14 sites: same 12 as id 94 (`0x6E4C4`, `0x6E4D4`, `0x6E4E2`, `0x6E4F0` buffer sizes; `0x709E8`, `0x70ACA`, `0x70C28`, `0x70DF8`, `0x710A2` capacities; `0x70C84`, `0x70F58`, `0x71174` limit checks) `0x300000`→`0x4C0000`; plus `0x888C0` and `0x888E2` (immediates of `0x888BE`/`0x888E0`) `0x600000`→`0x980000` | `[code]` | `[inference]` Highest: these sites are directly in the playback stream loading path and the codec stream-window setup. `KNOWLEDGE-MAP.md` §13 says `0x888E0` sets the **recording** window (`0x5001495C`) and was changed by mistake. |
| 94 | the same 12 sites, `0x300000`→`0x600000` | `[code]` | `[camera]` PLAY64/USBPLAY (ids 8,24,40,94) fails; `[camera]` USBPLAY2 (ids 8,24,40,95) fails too, including 720p and stock-rate clips. |

**Build-comparison reasoning (`[inference]`, no camera proof for any individual patch):** the two failing
builds share ids 8, 24, 40 and the 12 playback sites (94 vs 95 differ only in the 12 site values and the
two extra codec-size edits). Therefore no single one of {8, 24, 40, 94/95} can be isolated from existing
builds; the common failure could come from any shared patch, from the interaction of the 12 playback
sites with the codec, or from the camera/player failing regardless of firmware. The stock-rate control
`[camera]` rules out bitrate and GOP size (`KNOWLEDGE-MAP.md` §11). The loss is *single frames* in the
result ring, not a whole-file read failure: `KNOWLEDGE-MAP.md` §11 reports GOP 3 losing decode-order
frames 8 and 10 while the others returned `[camera]`, and §12 reports alternating losses `[camera]`.
That shape is consistent with a codec/stream-window misconfiguration `[inference]` but the mechanism is
`[unknown]`. The only decisive control is stock firmware on the same card `[unknown]` (not re-tested).

## 6. Ranked unknowns

1. **Does stock firmware play these exact clips?** `[unknown]` — not re-tested; decides whether any patch is to blame at all. (Only Claude Code can run this.)
2. ~~**Who feeds the result ring**~~ **PARTIALLY CLOSED (2026-12-26)** `[code]`: the only caller of the push helper `0x8942E` is `0x6A880`/`0x6A886` (codec-ring/error region); on success it posts event 8 via `0x69E50`, on failure it logs `0xD19F8` and returns `0xFF`. The push uses ring base `[0x9D31362C]`, `+0x54` write / `+0x60` read index, wraps at 21, returns `0xFE` on full. **Still `[unknown]`:** whether `0x6A880` is the codec's ISR or a CPU-side feeder, and what makes it skip a record (the alternating-loss mechanism). Later emulator work (`DISP-TASK-PROOF.md`) shows the alternating shape is **not** produced by the two CPU tasks' code `[inference]`. Suggested read: `[0x9D313628]`-`[0x9D313660]` and `[0x9D313620]`-`0x800` after a failure (§12).
3. **Do the codec error handlers fire?** `[unknown]` — status halves at `[0x9D28FC28]+0x1C80..+0x1C8A` copied by `0x6A988`/`0x6AAB0`; `0x9D28FC28`=`0xC089B800` `[camera]`; §11 read `00...00 FF...FF`, "possibly the no-error default" `[camera]`, meaning `[unknown]`. Codec error flag `0x1000` is never waited on (`KNOWLEDGE-MAP.md` §12) `[code]`.
4. **Unit and scope of `0x5001415C` / `0x5001495C` (`0x600000`).** `[unknown]` — id 95 sets both to `0x980000`; whether changing the recording-side window can disturb playback is `[unknown]`.
5. **Whether ids 8 / 40 touch any playback-shared state.** `[unknown]` — no xref or consumer-site study was done; id 40's "codec config" at `0x15F4CE`/`0x15F592` was not read.
6. **Codec mailbox protocol.** `[unknown]` — `0x50018000 + R5*2`, doorbell `0xA680` at `0x50010008`, flag patterns `0x100/0x200/0x400/0x1000/0x2000`, codec program `0xB1400`-`0xCD224` looks encrypted `[guess]`.
7. **Playback cadence tables.** `[unknown]` — jump table `0xD2CCC` and the `0xD2C60` GOP-length table from `KNOWLEDGE-MAP.md` §9b were not mapped to their consumers here.
8. **Exact ABI of `@(R14,0x018)` in `0x7185A`** (frame index source) and of the 0x14-byte record fields. `[unknown]`

## 7. Limits of this file

- No camera, USB, SD, build, flash, commit or push was performed; no file other than this one was written.
- `[emulator]` is used nowhere in this trace: everything derived from the disassembly/decoded image here is `[code]`.
- `[camera]` markings are quoted from `KNOWLEDGE-MAP.md` §§9c, 11, 13 and `REPLY-TO-MIMO.md` §5, not new observations.
- The patch inventory (`tools/d3200-0104-patches.json`) was read for ids 8, 24, 40, 94, 95 only; id 40's notes were partially cut off, so its Class A/B breakdown and three consumer sites are marked `[unknown]` rather than guessed.

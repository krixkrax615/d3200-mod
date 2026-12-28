# USB / PTP-MTP / File-System Map — Nikon D3200 (Fujitsu FR)

**Date:** 2026-12-26
**Sources:** `d3200-b1-full.asm` (full FR disassembly, 49.8 MB) and `decoded-d3200/b830104a.bin`
(13.5 MB decoded image; **mem address = file offset + 0x40000**). All addresses below are
**memory** addresses. Confidence marks: **[D]** direct evidence in image/disassembly,
**[I]** inference from code shape, **[?]** not determined.

All findings are read-only analysis. Per project constraints, only data/values may ever be
patched; nothing in this document proposes code changes.

---

## 0. Method

1. Extracted 119,940 ASCII strings with mem addresses (`strings-d3200.txt`), plus UTF-16LE
   strings (USB descriptors).
2. Mapped every `LDI:32`/`LDI:20` immediate in the disassembly to code→data and
   code→hardware references; clustered by code window.
3. Scanned the image for USB descriptors (`12 01` device descriptors), PTP opcode arrays
   (packed u16/u32, BE and LE, any alignment), function-pointer tables, and the FR
   interrupt vector table.
4. Traced call graphs out of the candidate modules into kernel/FS.

**Correction of two premises given in the task** (both disproved by direct evidence):

* `0x02000000` is **not** a USB register block. All 158 references use it as a *constant*
  — 100 of them `CMP Rx,R0` against a pointer (a memory-region dispatch at `0x0011B4AC`
  that switches on `0x02000000 / 0x00100000 / 0x00800000 / 0x04000000 / 0x10000000 /
  0x80000000`), and a few `AND` bit-tests of a cause bitmask in ISR stubs. No `LD`/`ST`
  against `0x020000xx` offsets exists. The 23 immediates previously bucketed into
  "USB/comm 0x02000000–0x02FA0080" (e.g. `0x02FA0080`, `0x02EE3200`) are RAM/region
  constants, not registers. **[D]**
* File-system code is **not** at `0x090000–0x0C0000`. That range is mostly a data gap
  (the `mov:`/`h264snd:`/`mp4f` error-string pool lives at `0x000CD623–0x000D27E0`).
  The real SD/FAT code is at `0x00152000–0x0017D000`, and the MP4 writer is at
  `0x00062500–0x00084000`. See §7–§8. **[D]**

---

## 1. USB device identity and descriptors **[D]**

USB descriptors are stored in two data blobs:

| Data | Contents |
|---|---|
| `0x0035638C–0x00356636` | Config/interface/endpoint descriptors (3 variants: HS 512-byte bulk, FS 64-byte bulk), device-qualifier (`0A 06`), string descriptors `20 03 "NIKON DSC D3200"` and `0C 03 "NIKON"`, plus a 15-entry jump table at `0x0035656C` and a 192x32 baseline JPEG (`FF D8 FF E0 ... JFIF`) at `0x00356158–0x0035638B` |
| `0x00444804–0x004448B0` | **Device descriptor**, 6 identical copies: `12 01 00 02 00 00 00 40 B0 04 2C 04 00 01 01 02 03 01` |

Decoded identity:

* **VID `0x04B0` (Nikon), PID `0x042C` (D3200)**, bcdUSB 2.00, bcdDevice 0x0100,
  bMaxPacketSize0 = 64, iManufacturer=1, iProduct=2, iSerial=3, 1 configuration.
* Interface: **class `06` (Still Image) / subclass `01` (SCSI) / protocol `01` (Bulk-Only)**
  — the standard PTP/MTP transport. Endpoints (HS variant at `0x003563C6`):
  `07 05 81 02 00 02 00` = **EP1 IN bulk 512**, `07 05 02 02 00 02 00` = **EP2 OUT bulk 512**,
  `07 05 83 03 08 00` = **EP3 IN interrupt, 8 bytes** (PTP event endpoint).
  FS variant uses 64-byte bulk packets. Config total length 0x27, attributes `0xC0`
  (self-powered).
* Serial string at `0x00444D60` (UTF-16): `20120101T000000` (date-stamp serial form).

---

## 2. USB driver code and register block **[D]**

| Item | Address | Evidence |
|---|---|---|
| Register block | `0x00BAA900–0x00BAA920` (12 addresses) | 654 accesses, **only** from code `0x001FCC4A–0x0020100E` |
| Register offsets used | `+0x00`(32b, 154x), `+0x04`(32b, 43x), `+0x08`(32b, 47x), `+0x0C`(32b, 45x), `+0x10`(32b, 45x), `+0x12`(16b, 88x), `+0x14/+0x16/+0x18/+0x1A`(16b, 9/9/10/12x), `+0x20`(32b, 192x) | unique offset counts |
| Register driver code | `0x001FCC4A–0x0020100E` (~17 KB) | all 0x00BAA9xx refs |
| Descriptor builder | `0x00201578–0x00206A18` (loads 8 pointers into `0x00356494–0x00356543` at `0x00203B1E–0x00203B68`) | 20 refs to `0x00356xxx` |
| Higher USB/DPS layer | `0x0020A48A–0x0021D0A8` (works with `0x00356680`, `0x00356968`, `0x003570A4–0x00357A20` — `MISC\AUTPRINT.MRK` and icon/char tables) | refs listed in §5 |

The register-file usage is per-channel: base in R13, channel index added (`ST R1,@(R13,R0)`),
16-bit fields at `+0x14..+0x1A` written with values rounded/aligned (`+0x1F & 0xE0`, `+7 & ~7`) —
consistent with per-endpoint FIFO/max-packet/buffer registers **[I]**. Exact field semantics
are not decoded.

Related function-pointer tables (jump tables in the USB data zone):

| Table at | Entries | Targets | Used by |
|---|---|---|---|
| `0x0035656C` | 15 | `0x00205814–0x00205CEE` | field extractor switch at `0x002057F8` (indexed by struct field) |
| `0x003587A4` | 19 | `0x002039A8–0x0022B7C2` | returned as a vtable by `0x0022B756` |
| `0x00345E08` | 38 | `0x001F1414–0x001F1876` | switch at `0x001F13FA` |
| `0x003462BC` | 20 | `0x001F3BF8–0x001F56D6` | switch at `0x001F3BE4` |
| `0x0034B2C4` / `0x0034B48C` / `0x0034CC30` / `0x0034F2A8` | 6/4/4/6 | `0x001F63E2–0x001FC09C` | small state switches |

---

## 3. Interrupt path **[D]** (USB slot **[?]**) 

* **Vector table: `0x000DFC00–0x000DFFFC`** — 256 big-endian handler pointers.
  Default handler `0x00040B4C` fills vectors 0–190 and 193/240/242-246/249-254.
  Non-default: vec 191 → `0x00040CBC`, vec 192 → `0x00041386`, vec 194–239 →
  `0x00042C7C–0x0004370A` (kernel ISR stubs), vec 241/247/248 → `0x00040D3A`,
  vec 255 → `0x00040000` (reset).
* **ISR stub shape** (`0x0004364C` is representative): `STM0/STM1` register save, call
  **`0x001A1F42`** with an **event ID in R4** (observed IDs `0x4C–0x53`, `0x63–0x67`, `0x6A`),
  restore, `RETI`. Some stubs first read a cause register (e.g. `0x6B0000B8` at
  `0x00043716`) and test bitmask flags (`0x02000000`, `0x04000000`, … `0x80000000`),
  dispatching one event per set bit.
* **Dispatcher `0x001A1F42`**:
  `if (id < 0x6C) { fn = RAM_table[0x9D31EBFC + id*4]; if (fn) fn(); }`
  — a 108-entry runtime handler table in RAM at **`0x9D31EBFC`**.
* Therefore the USB path is: *USB IRQ vector → stub `0x0004xxxx` → `0x001A1F42(id)` →
  registered handler inside `0x001FCC4A–0x0020100E`*. **Which vector/ID belongs to USB is
  not determined** — registration writes the RAM table through computed addresses, and no
  literal `0x9D31EBFC` store exists outside the dispatcher. **[?]**
* Kernel style: the movie layer's own strings (`0x000CF088–0x000CF258`) call
  `snd_msg()/rcv_msg()/get_blf()/rel_blf()` with `mboxid`/`mpfid` — a **T-Kernel/µITRON-style
  RTOS** (message boxes + fixed-size memory pools). **[D]**

---

## 4. PTP/MTP protocol surface

There are almost no literal "PTP"/"MTP" strings (only the Windows sync-partner string
below); the surface is proven by data tables:

| Item | Address | Evidence |
|---|---|---|
| **Standard PTP DevicePropDesc table** | `0x00444DE8–0x00445010` | records `{u16 LE code, u16 LE datatype, u8 get/set, default, current, form…}`. Codes seen: `0x5004` CompressionSetting, `0x5005` WhiteBalance, `0x5007` FNumber, `0x5008` FocalLength, `0x500A` FocusMode, `0x500B` ExposureMeteringMode, `0x500C` FlashMode, `0x500D` ExposureTime, `0x500E` ExposureProgramMode, `0x500F` ExposureIndex (enum of 100/200/400/800/1600/3200/6400/12800/25600 at `0x00444DF8`) |
| **Nikon vendor DevicePropDesc table** | `0x004450F0–0x00445170` | `{u16 LE code, u8 datatype}` records for **`0xD100, 0xD10B, 0xD14E, 0xD161, 0xD163, 0xD16A, 0xD1A2, 0xD1A4, 0xD1AC`** (Nikon 0xD1xx property family) |
| **MTP object-property records** | `0x00444C14–0x00444D50` | `DC 04` (ObjectSize), `DC 06` (AssociationDesc) style codes |
| **MTP sync-partner string** | `0x00444C54` and `0x00444CB5` (UTF-16) | `Windows/6.0.5330.0 MTPClassDriver/6.0.5330.0` — a stored host-side property value, proof of an MTP property store |
| Serial / date strings | `0x00444D60–0x00444DA0` | `20120101T000000` (x2 encodings) |

So a PC talking MTP/PTP to the camera sees the standard 0x50xx device properties plus the
Nikon 0xD1xx vendor property family, and the camera stores per-host sync-partner data.

---

## 5. Vendor command surface a PC can reach

### 5a. PictBridge / DPS over PTP **[D]**

Firmware contains a full **CIPA DC-001 PictBridge (DPS)** stack:

* **DPS XML schema strings** at `0x0036AB00–0x0036B1E8`:
  `<?xml version="1.0"?><dps xmlns="http://www.cipa.jp/dps/schema/">`, `<configurePrintService>`,
  `<dpsVersions>`, `<printInfo>`, `fileNamePrints`, `datePrints`, `dpsPrintServiceStatus`,
  `imagesPrinted`, … XML composer/parser code: **`0x00252572–0x002542DC`** (130+ string refs).
* **DPS PTP-object filenames** at `0x00278E64–0x00278EB4`:
  `DDISCVRY.DPS`, `HDISCVRY.DPS`, `DREQUEST.DPS`, `DRSPONSE.DPS`, `REQUEST.DPS`, `HRSPONSE.DPS`
  — the classic PictBridge pair exchanged as PTP objects. Client code near `0x0010FF88`.
* **DpsCommTask** assert strings `...\Src\Product\GUI\PictBridge\DpsCommTask.c` at
  `0x00278B90/0x00278C44/0x00278D00`, referenced from code `0x0010E4A8–0x001129E2` and `0x003BDE8A`.
* This is the practical "vendor command" surface: a PC/printer host sends **DPS XML requests
  as PTP objects** (`DREQUEST.DPS`) and reads `DRSPONSE.DPS`; supported verbs are the
  `configurePrintService / startJob / getStatus / continueJob / abortJob / getCapability /
  notifyJobStatus / notifyDeviceStatus` family (element names present in the XML table).

### 5b. DPOF print order **[D]**

`A:\MISC\AUTPRINT.MRK` at `0x002883F0` (used by still-image code `0x0013F15E–0x00140FDE`)
and `MISC\AUTPRINT.MRK` at `0x003570B4` (used by `0x002157EE`). DPOF print orders are
written to the card and read by the PictBridge/USB layer.

### 5c. Nikon vendor properties

The `0xD1xx` DevicePropDesc table (§4) is the value-level vendor surface a PC can read/set
through MTP. The **operation-code** surface (0x90xx Nikon ops) is *not* located — see §6.

---

## 6. PTP/MTP operation table — NOT FOUND **[?]**

I could not find a PTP **opcode→handler** table. Searches performed and their results:

| Search | Result |
|---|---|
| Packed runs of u16 ops `0x1001–0x1030`/`0x9000–0x92FF` (BE and LE, any alignment, run ≥ 4) | only false positives (fill patterns `0x1010`, `0x9090`) |
| Count-prefixed arrays (u32 count + packed u16 ops) | none |
| Table records `(u16 op, u16 pad, u32 handler)` and `(u32 op, u32 handler)` and `(u16 op, u32 handler)`, handlers in code | **none** |
| 16-bit opcode immediates in code (`#0x1001`, `#0x1002`, …) | none — every `#0x10xx`/`#0x90xx` immediate is a 32-bit address/constant, not an opcode |
| 4-op seed `1001 1002 1003 1004` at any alignment | none |

Conclusion: the dispatch table is **not stored in ROM in any recognizable array form**.
Likely explanations, in order: (1) dispatch is a compiler-generated comparison chain that
derives opcode values without 16-bit immediates (e.g. via a struct field and computed
compare), (2) the supported-op list is built at runtime in RAM (RAM structures at
`0x9D26xxxx`/`0x9D32xxxx` are referenced all over the USB module), (3) the DeviceInfo
`operationsSupported` AUINT16 is synthesized in RAM. **This is the top open question.**

> **Correction 2026-12-26:** an operation table for the vendor commands **is** in ROM: at `0x356968`, entries `fc01` (handler `0x206A2A`), `fc02` (handler `0x206AFA`) and following. Whether a standard PTP opcode table exists is still unknown.

The only near-miss: a 19-entry pointer table at `0x003587A4` (handlers
`0x002039A8–0x0022B7C2`) returned by `0x0022B756` — more likely the DPS/print-service vtable
than a PTP op table.

---

## 7. File system layer

### 7a. SD card host driver **[D]**

* **Register block `0x64000000` (+ `0x64000110`, `0x64000280`)** — 253 accesses, exclusively
  from code **`0x00164DEC–0x0016C75C`** (~31 KB). This is the SD/MMC host controller driver.
* Card-mount / FAT-type detection immediately after: **`0x0016C75C–0x0016E500`** compares the
  boot-sector FS-type field against `"FAT32   "` (`0x0028CD94`), `"FAT16   "` (`0x0028CDB8`),
  `"FAT12   "` (`0x0028CDC4`) and writes a boot sector in the format function at
  `0x0016E240` (copies the FS-type string to BPB offset `0x52`, writes the `55 AA` signature
  at offset `0x1FE`, via `memcpy` helper `0x0026C1A0`). So FAT12/16/32 all supported,
  sector size 0x200 implied by the boot-signature offset.
* Fat path/name construction (DCIM, DSC_) at `0x00152462–0x00161ED6`:
  `A:\DCIM\100D3200\` (`0x0028BFA4`), `DSC_` (`0x0028BE34`), `DSC_1234` (`0x0028BF94`),
  `:\DCIM\` (`0x0028BDBC`), `.TMP` (`0x0028C3FA`, used at `0x001545EE`/`0x001551BA` — files
  are written as `.TMP` then renamed), `.NEF` (`0x0028C404`), `.MOV` (`0x0028C49A`).
* Picture Control files: `A:\NIKON\CUSTOMPC\PICCON%02d.NCP` (`0x0028D79C`, `0x0028D7D0`,
  `0x0028D7F4`, `0x0028D844`, `0x0028D888`), `A:\NIKON\CUSTOMPC\%s%02d.NCP` (`0x0028D8BC`),
  `A:\NIKON\%s` (`0x0028D7C0`), plus `MONOCHROME` (`0x0028D8DC`). Code:
  `0x0016C9E6–0x0017E072` (13 refs to `0x0028D780`, 12 refs to `0x0028D6BC`).

### 7b. File API

* The FS layer is a **message-box server**: error strings at `0x000D1340–0x000D1478`
  (`ERROR## movie ctl: fs_lseek (fs return)`, `fs_mbox_lseek (retry time out)`,
  `(wait get queue)`, `fs_mbox_write`) show clients post open/seek/write requests to an
  mbox and the FS task performs FAT work. The movie-side wrappers are at
  `0x0006985A–0x00069982` (string refs). **[D]**
* `mp4f_openfile` (MP4 layer open, with handle-null / not-support-file checks) at
  `0x000D0EE0–0x000D12B0`, called from `0x00066FAC–0x00066FCA`. **[D]**
* Generic file calls made by the USB/DPS/PictBridge code converge on a hot cluster
  **`0x00175E3E`–`0x0017AD22`** (e.g. `0x001798B8` x40, `0x0017AD22` x31, `0x0017AB0C` x12,
  `0x00177E34` x26) — the file open/read/write/seek/close entry points **[I]**; exact
  signatures not yet decoded.

### 7c. What is *not* where

* `0x000AB046–0x000B1444` is the only code inside `0x090000–0x0C0000`; its first ~0xFB0
  bytes are zero-fill decoded as `LD` instructions, and the real code (`0x000AC000+`) uses
  data tables at `0x000C727C–0x000C7AAC` and `0xFF`-fill regions `0x000E2C34`/`0x000E58C4`.
  Function not identified (candidate: format-layer/table-driven codec helper). **[?]**
* Gaps `0x8C646–0xAB045`, `0xB1445–0xFFFFF`, `0x26DEE6–0x36DCD1`, `0x436C65–0x455A65`,
  `0x456C65–0x5665BB` are pure data (RET-instruction density ≈ 0 vs 3–4/KB in code), so
  the disassembly really does cover all code and no PTP stack is hidden in a gap.

---

## 8. MOV (MP4) write path **[D]**

Task/message layer (µITRON-style) and container writer, all error/status strings at
`0x000CD623–0x000D27E0`:

| Stage | Code | Evidence (string → site) |
|---|---|---|
| `h264snd` audio-mux task | `0x0005BF28–0x0005DFC0` | `ERROR## h264snd: init get stream` (`0x000CD64C`) etc. |
| movie decode/encode controller tasks + handler table (initialize/finalize/start/stop/pause/ff/rew/koma_okuri/…) | `0x0006252A–0x00063378` | `movie: movie decode controller task start` (`0x000CE848`), `movie: handler *` (`0x000CE63C–0x000CE7F0`) |
| `movie_if` kernel shim | `0x0006369A–0x00063902` | `rel_blf()/snd_msg()/rcv_msg()/get_blf()` + `mboxid/mpfid` |
| **`encode_cc`** capture-control task | `0x00064E64–0x0006508C` | `ERROR## encode_cc: ribery encode request` — "ribery" is the codec block |
| **`encode_ent`** entry task (the writer) | `0x00064828–0x00066426` | `ERROR## encode: file create`, `add video sample`, `add audio sample`, `end video chunk`, `set udta atom`, `set edit list`, `encode_ent: file close ok` (`0x000CF2C4` at `0x00066426`) |
| `encode_ttr` (trailer rewrite) | `0x000644D4–0x00064620` | `encode_ttr: file close ok` |
| MP4 box writer | `0x00075618–0x00083976` | box-type immediates: `ftyp`(0x66747970) `moov` `mdat` `mvhd` `trak` `udta` `minf` `stbl` `stts` `stsz` `stco` `avc1` `avcC` — e.g. `ftyp` at `0x00076114`, `moov` at `0x000761BE`, `mdat` at `0x00076286`, `avcC` at `0x00081346` |
| MP4 playback/parse + "not nikon file" | `0x0006ECF4–0x00073A00` | `ERROR## decode: not nikon file` (`0x000D2AC8` at `0x0006F9A4`), `mov: ref not support sound/quality/frame rate` |
| File I/O | fs_mbox wrappers `0x0006985A–0x00069982` → `fs_mbox_write/fs_mbox_lseek` → SD driver `0x00164DEC+` | §7b |

Write sequence **[I]** from the strings: `encode: file create` (creates `MVI_*.MOV` via the
DCIM name builder with `.TMP` first) → per-sample `add video sample`/`add audio sample` →
`end video/audio chunk` → `set udta atom`/`set edit list` → `mov write end` →
`file close ok` (and `encode_ttr` patches the trailer). Media-full / max-time /
slow-media paths are explicit (`movie: media full end` at `0x000CE610`).

## 9. Still (NEF/JPEG) write path **[D]**

* File naming: DCIM builder `0x00152462–0x00155D62` (`DSC_%04d`, `.TMP` → rename to
  `.NEF`/`.MOV`), directory `A:\DCIM\100D3200\`.
* Metadata writer: `0x00161C92–0x00161ED6` references `Exif` (`0x0028C554`) and the XMP
  namespace `http://ns.adobe.com/xap/1.0/` (`0x0028C560`) — JPEG/NEF Exif+XMP stamping.
* Maker-note / image-comment templates at `0x00288408–0x00289050` (`GEN CRT="NIKON D3200"`,
  `GEN REV=01.10`, scene-mode names) used by `0x0013F15E–0x001534CA` — the still-image
  (NEF/JPEG) finalize path.
* DPOF update `A:\MISC\AUTPRINT.MRK` from `0x0013F15E–0x00140FDE`.
* The NEF container is validated by the MP4-style "not nikon file" checks only for movies;
  NEF-specific header checks were not isolated. **[?]**

---

## 10. Ranked open questions

1. **PTP/MTP operation-code dispatch table (0x1001…0x1013 standard + Nikon 0x90xx vendor
   ops) — not found in ROM.** Next step: trace the bulk-EP receive path out of
   `0x001FCC4A–0x0020100E` into `0x00201578+` and follow the container-header parse
   (u32 length, u16 type, u16 opcode, u32 transaction) by hand in the disassembly.
2. **Which interrupt vector/event ID serves USB.** Follow handler registration: find code
   that stores into the dispatcher table through computed addresses (base `0x9D31EBFC`).
3. **Exact semantics of the `0x00BAA900` register block** (which offsets are EP FIFO,
   max-packet, status/IRQ). Decoding the 16-bit fields at `+0x12..+0x1A` and the 192 uses of
   `+0x20` is the next concrete step.
4. **Vendor ops surface beyond DPS**: Nikon camera-control ops (0x90C0-ish, "device ready",
   "SetDevicePropValue" side effects) — only the 0xD1xx *property* list is proven.
5. **FS entry-point signatures** (`0x00175E3E–0x0017AD22` cluster) and the FS task's own
   code region; also the cluster-chain/sector-cache internals (no FAT cluster-count strings
   or BPB field constants were isolated beyond the FS-type compare at `0x0016C75C–0x0016E500`).
6. **Function of code `0x000AC000–0x000B1444`** (table-driven, data at `0x000C727C–0x000C7AAC`).
7. **NEF container validation** details and the exact code that selects `.NEF` vs `.MOV`
   vs `.NCP` extensions (strings at `0x0028C404`/`0x0028C49A` are referenced only
   indirectly).

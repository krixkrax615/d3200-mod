# Live View & UI/Menu — verified mechanism

Reverse-engineering map of the D3200 1.04 Live View and menu subsystem.
`mem = block1_file_offset + 0x40000`. ROM data is **big-endian**.

**Safety:** every target below is a **data value or instruction immediate** (Class A/B).
Nothing here changes branching.

> **Correction 2026-12-26:** "data value or immediate" is not by itself a safety guarantee. Data read by the menu or at start-up can leave the camera unrecoverable (`BRICK-SAFETY.md`, correction at the end).

---

## 1. Display architecture

A 3-layer VRAM compositor driven by message-passing tasks (module names come from
embedded debug source-path strings at mem `0x278187` / `0x27B3DF`):

- **`DisplayApi_*`** — `GetVram`, `Update`, `On/Off/Ready/Standby`, `SetAvout`,
  `SetAvoutOsd`, `SetHdmiout`, `SetHdmiOutputFormat`, `StartVramCapture`
- **`TftTask_*`** — LCD driver, per layer: `InitVram_Layer1/2/3`, `OnMessage_Update_Layer1/2/3`
- **`HdmiTask_*`** — HDMI out, same 3 layers, plus `VideoStart_Phase1..4`
- **`Video_*` / `VideoIF_*`** — sensor feed → Layer 1
- **`DisplayCom_MakeBitmap_Layer2/Layer3`, `GraphLib.c`** — OSD/overlay drawing → Layers 2–3

Flow: `LiveViewCtl` → `DisplayApi_Update` → `TftTask_OnMessage_Update_Layer1/2/3`.
LV control module: `Src\Product\GUI\Menu\LiveViewCtl_Main.c`.
ITRON task table: mem `0xD3468`, 77 records × 28 B, RAM CBs `0x68000A4C+`.

LV resolution/refresh are per-layer VRAM geometry (`GetCurrentVramInfo_Layer1/2/3`),
hardware-driven — not isolated scalar constants.

---

## 2. ⚠️ Negative finding — focus aids do not exist

An exhaustive string scan of the whole block finds **no focus peaking, no zebra /
exposure highlight, no electronic level/horizon, no framing grid**:

- "grid" only matches a playback-thumbnail help string
- "highlight(s)" only appear in image-quality / D-Lighting help text

**These features are not implemented in the D3200 firmware.** There is no gating flag to
flip because the render/analysis code is absent. Do **not** plan work on enabling them —
it would be new code (forbidden), not a data change.

> **Correction 2026-12-26:** "not implemented" is **not proven**. The basis is a string search, which shows no such label, not that no code exists.

What *does* exist as focus aids: **LV magnification/zoom** and the **AF-point / AF-area
overlay**.

---

## 3. UI / menu definition — two tables

### (a) Display tree (what is drawn)
Format documented in `tools/nikon-firmware-tools/.../Menu.cs` (model-independent):

| Struct | Size | Key fields |
|---|---|---|
| `Menu` | 0x20 B | `+0x0A u16` total-element count, `+0x12 u16` handler-table (BFT) id, `+0x1C u32` element-array ptr |
| `MenuEl` | 0x10 B | `+0x02 u16` string id, `+0x0C u32` sub-menu ptr |
| `BFT` entry | 0x30 B | `+0x04..+0x28` handler fn pointers + flag words |

RAM-copied data block: **ROM `0x436A8C` → RAM `0x9D313830`, size `0x127B8`**.
⚠️ The exact 1.04 `Menu`/`MenuEl` array base is **not yet pinned** (candidate
`0x437470` / RAM `0x9D314214` overlaps a runtime control block). Reordering items
through the tree is therefore **unverified**.

### (b) Settings descriptor table — `0x304D18` (file `0x2C4D18`)
~103 records × 16 B. This is the concrete "parameter ↔ RAM byte ↔ range ↔ handler" map:

| offset | field | example (rec2) |
|---|---|---|
| `+0x00` u32 | handler thunk (chain `0x1B4800–0x1B4C42`) | `0x1B4802` |
| `+0x04` u32 | settings field = RAM byte | `0x9D2645BB` (image-quality) |
| `+0x08` u16 | value_max | 16 |
| `+0x0A` u16 | value_min | 11 |
| `+0x0C` u32 | type | 1 |

**This is the most promising lead for data-only lossless:** if the NEF-compression
parameter's record here allows only the lossy values, widening `value_min`/`value_max`
to admit mode `2` is a pure data change.

> **Correction 2026-12-26:** these two fields are **byte lengths**, not value limits (`MENU-SETTINGS-MAP.md`, field table; `memcpy` length into RAM). Widening them would not "admit mode 2" and could overwrite the next setting. The first column is shifted too: see `KERNEL-MAP.md` section 10. This also applies to opportunity 5 below.

### (c) String tables (multi-language)
Strings are indexed by a big-endian `u32` pointer table; the top bits of the 16-bit
string id select the table (`0x0000`→Menu, `0x2000`→Dial, `0x4000`→Help, `0x6000/0x8000`→Table).

**English set (verified):**

| table | mem | file | entries | strings (mem) |
|---|---|---|---|---|
| **MenuText** | `0x71DB68` | `0x6DDB68` | 1632 | `0x71F4E8–0x723C79` |
| HelpText | `0x71DAC8` | `0x6DDAC8` | 40 | `0x723C79–0x723E6F` |
| DialText | `0x71D724` | `0x6DD724` | 233 | `0x723E6F–0x72C616` |
| TableText | `0x71CB0C` | `0x6DCB0C` | 774 | `0x72C616–0x731F32` |

Each `u32` entry = string start; length = `next_entry − this_entry`. Other language
groups (same 4-table shape) at mem `0x6EAFB4/0x7057B4/0x731F34/0x74B710/0x762E98/0x77E3F4`
and others.

### (d) Menu visibility gate — `0x357710` (file `0x317710`)
A 4×9 `u16` matrix (rows = UI slot 0..3). **Sentinel `0x2001` = visible; any other value
= restricted.** Read by gate function `FUN_501d2ec8` @ `0x1D2EC8` (conditional on RAM
flags `0x9D26448C&0x40`, `0x9D264420==0xE1`, `0x9D26441E==3 && 0x9D264419&2`, …).
⚠️ The identity of those 4 slots is **uncertain** — confirm before relying on it.

---

## 4. Data-only improvement opportunities

| # | Opportunity | Where | Change |
|---|---|---|---|
| 1 | LV auto-off 15 min → 3 h | `0x27A352` (`0x23A352`) | `03 84` (900 s) → `2A 30` (10800 s) — **id 8, done** |
| 2 | Rename menu labels | English blob `0x71F4E8–0x723C79` | same-length byte swaps |
| 3 | Relabel a menu item | MenuText index `0x71DB68` | repoint one `u32` at another existing string |
| 4 | Hide / show a UI slot | gate table `0x357710` | `0x2001` = show, else restrict |
| 5 | Widen a setting's range | settings table `0x304D18` | edit `value_min`/`value_max` |
| 6 | Video time limit (20 min) | `LDI:32` at `0x640DC/0x640E6/0x6427C/0x6428C/0x653B4` | constant `0x124F80` = 1,200,000 ms. ⚠️ the community method uses forbidden branch edits; enlarging the constant alone is untested |

**Not data-only (do not attempt under the rule):** clean HDMI / full overlay removal —
overlays are composited in Layers 2–3 via `GraphLib.c`; disabling them is control flow.

---

## 5. Gating RAM flags seen on the LV/UI path

`0x9D26441E` (mode byte), `0x9D264419`, `0x9D264420`, `0x9D26448B`, `0x9D26448C`,
`0x9D2641BF`, `0x9D2641AD`, `0x9D2640C5`, `0x9D263913`, `0x9D26440E`, `0x9D26449E`,
`0x9D26442B`, `0x9D264438`, `0x9D264564/65`, `0x680060C7`, `0x68005FE4/5FF4/5FF5/5FFC/5FFE`.
(Parallel to the known `0x9D264599` lossless flag.)

---

## 6. Confidence

**Verified directly:** display architecture and module names (debug strings), English
string index tables + blob (byte-scanned), settings table `0x304D18` (dumped), LV timeout
`0x27A352` (dumped), visibility gate `0x357710` + gate fn `0x1D2EC8` (decompiled), RAM copy
block `0x436A8C→0x9D313830`, absence of focus aids (exhaustive string search).

**Uncertain:** exact 1.04 `Menu`/`MenuEl` and BFT base; identity of the 4 gate-table
slots; which ITRON task IDs run `TftTask`/`LiveViewCtl`; LV resolution/refresh constants.

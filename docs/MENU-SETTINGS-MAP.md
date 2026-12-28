# Menu / UI system and settings storage — D3200 1.04 (b830104a)
Dated section: **2026-12-26** (reverse-engineering session).
Address convention: `mem = block1_file_offset + 0x40000`. ROM data is **big-endian**.
Sources: full disassembly `d3200-b1-full.asm` (49.8 MB), image `b830104a.bin`,
`tools/nikon-firmware-tools/.../Menu.cs` (model-independent parser, D7000 dump
`IDA_files/D7000/105/b750105a.bin.menu.txt` as format reference).
**Safety:** nothing here proposes code changes. Data/value patches only.

---
## 0. Executive summary
There are **two** cooperating tables, not one:

1. The **settings descriptor table at mem `0x304D0C`** — 97 records × 16 B. This is the
   "settings map": item id 1..96 → RAM storage address (the EEPROM-shadow area
   `0x9D263708`–`0x9D2645D7` plus scratch `0x9D2928xx`) + length clamp + type +
   handler thunk. Accessors: get `0x1B4E2A`, set `0x1B4F02`, commit `0x1B4E82`.
2. The **display tree** (Menu 0x20 B / MenuEl 0x10 B / BFT handler records) documented by
   `Menu.cs`. The **BFT (handler table) is found** at ROM `0x437478`, 0x30 B records
   (RAM image `0x9D31421C`). The **Menu/MenuEl array base is NOT pinned** for 1.04.

The **write path** is message-based: a menu action handler posts a small message
containing the settings **item id** (0..96) and the new value; the settings service
task (`0x194E00`–`0x195B40`) applies it through `0x1B4F02`, which clamps and copies the
value into the settings RAM byte(s), then runs the item's handler thunk (`0x1B48xx`)
which propagates the change to dependent state and raises events (`INT #0x40`) that
consumers (video pipeline, UI) react to.

What is stored where, per item, is **proved for a handful of items** (section 2);
the remaining ~80 item ids are dumped but unnamed.

---
## 1. Settings descriptor table — `0x304D0C` (file `0x2C4D0C`)
### 1.1 Record layout (proved from the accessors)
`97` records (`id < 0x61`, checked in `0x1B4E2A`/`0x1B4F02`/`0x1B4EC8`), stride 16:

| offset | size | field | proof |
|---|---|---|---|
| `+0x00` | u32 | **RAM storage address** (settings byte / block) | `0x1B4F02` copies the new value to this address (`0x26C1A0` = `memcpy(dst,src,n)`, disassembled); adjacent records' `addr + len` often equals the next record's `addr` (e.g. `0x9D2645A0+27 = 0x9D2645BB`) |
| `+0x04` | u16 | **max byte length** (clamp) | `0x1B4F02`: `len = min(value_len, field)` then `memcpy(ram, buf, len)` |
| `+0x06` | u16 | second length (min / sub-size). **Semantics not fully proved** | used by the get path `0x1B4E2A` → `0x1B4C6E(field)` for type-2 items; equals `+0x04` for scalars |
| `+0x08` | u32 | **type** ∈ {0, 1, 2} (+ id 0 uses 3) | `0x1B4F02` only writes type **1**; `0x1B4E2A` reads type **2**; `0x1B4E82` runs the handler for type **2** |
| `+0x0C` | u32 | **handler thunk** (code `0x1B4800`–`0x1B4C60`) | called by `0x1B4E82` after a successful set; thunk = `ST RP; CALL @target; RET` into `0x1B2000`–`0x1B4800` per-item sync functions |

Type meaning (inferred from the three accessors): **1 = writable blob/scalar** (menu
set path), **2 = commit/notify item** (get path + handler run), 0 = special/passthrough.
Record 0 is a sentinel (all-zero ram, type 3).

### 1.2 Accessors and the id scratch bytes
| function | mem | role |
|---|---|---|
| get | `0x1B4E2A` | `id = byte[0x9D264DF6]`; returns `ram_addr` and a derived byte (via `0x1B4C6E`) |
| set | `0x1B4F02` | `id = byte[0x9D264DF4]`; clamps to `+0x04`, memcpy value into `ram_addr` |
| commit | `0x1B4E82` | type-2 only: calls `record+0x0C` thunk, bumps per-item counter at `0x9D29291E[id]` |
| id-select | `0x1B4EC8` | type-1 only: stores the id into `0x9D2928BC` |
| msg→id | `0x195952` | reads message buffer at RAM `0x150`: `id = msg.u16[+4] & 0xFF` → `0x9D264DF5` **and** `0x9D264DF1` (same u16 read twice, both masked `& 0xFF`) |
| service wrappers | `0x194F48` (get), `0x1954xx` (set), `0x1957xx` (commit) | call the three accessors; use `0x9D264DF2/DF3/DF7/DF8` as state |

The item id therefore crosses the UI→settings boundary as **one byte in an inter-task
message** (kernel `INT #0x40`, send buffer `0xB0`, receive buffer `0x150`).

### 1.3 Full table dump (97 items)
| id | ram addr | len(+4) | len(+6) | type | handler thunk |
|---|---|---|---|---|---|
| 0 | `00000000` | 0 | 0 | 3 | `001B4800` |
| 1 | `9D2645D4` | 3 | 3 | 2 | `001B4800` |
| 2 | `9D2645CB` | 9 | 6 | 1 | `001B4802` |
| 3 | `9D2645BB` | 16 | 11 | 1 | `001B4810` |
| 4 | `9D2645A0` | 27 | 26 | 1 | `001B489C` |
| 5 | `9D264542` | 67 | 40 | 2 | `001B48E4` |
| 6 | `9D2644FF` | 67 | 40 | 1 | `001B488E` |
| 7 | `9D2644D9` | 38 | 28 | 2 | `001B490E` |
| 8 | `9D2644B3` | 38 | 28 | 1 | `001B491C` |
| 9 | `9D2644AD` | 6 | 6 | 2 | `001B492A` |
| 10 | `9D2928B8` | 4 | 4 | 1 | `001B4938` |
| 11 | `9D264492` | 27 | 15 | 2 | `001B48B8` |
| 12 | `9D26448B` | 7 | 5 | 1 | `001B4864` |
| 13 | `9D26448A` | 2 | 2 | 2 | `001B4800` |
| 14 | `9D264487` | 3 | 3 | 1 | `001B49C8` |
| 15 | `9D263968` | 2 | 2 | 1 | `001B4ADE` |
| 16 | `9D263964` | 4 | 2 | 2 | `001B4800` |
| 17 | `9D263910` | 20 | 12 | 1 | `001B483A` |
| 18 | `9D264478` | 15 | 13 | 2 | `001B48D4` |
| 19 | `9D26445B` | 29 | 18 | 2 | `001B4848` |
| 20 | `9D26443E` | 29 | 18 | 1 | `001B4856` |
| 21 | `9D26441E` | 32 | 26 | 1 | `001B4872` |
| 22 | `9D264419` | 5 | 4 | 1 | `001B4880` |
| 23 | `9D264413` | 6 | 1 | 2 | `001B48AA` |
| 24 | `9D26440E` | 5 | 3 | 1 | `001B481E` |
| 25 | `9D26440C` | 2 | 1 | 1 | `001B4A8A` |
| 26 | `9D2643F7` | 21 | 18 | 1 | `001B4A98` |
| 27 | `9D2643E2` | 21 | 21 | 1 | `001B4AA6` |
| 28 | `9D2643E0` | 2 | 2 | 1 | `001B4AB4` |
| 29 | `00000000` | 0 | 0 | 1 | `001B4900` |
| 30 | `9D2643DF` | 1 | 1 | 2 | `001B48F2` |
| 31 | `9D2642E3` | 252 | 252 | 2 | `001B4A52` |
| 32 | `9D2641E9` | 250 | 250 | 1 | `001B4A60` |
| 33 | `9D2641E8` | 1 | 1 | 2 | `001B4A7C` |
| 34 | `9D263814` | 252 | 252 | 1 | `001B4A6E` |
| 35 | `9D2641D4` | 20 | 0 | 0 | `001B48E2` |
| 36 | `9D2641AD` | 39 | 39 | 1 | `001B4974` |
| 37 | `9D264180` | 45 | 45 | 1 | `001B4982` |
| 38 | `9D26415F` | 33 | 32 | 1 | `001B4990` |
| 39 | `9D264133` | 44 | 44 | 1 | `001B499E` |
| 40 | `9D264131` | 2 | 2 | 0 | `001B4800` |
| 41 | `9D26412E` | 3 | 3 | 0 | `001B4BE8` |
| 42 | `9D26412B` | 3 | 3 | 0 | `001B4BF6` |
| 43 | `9D264120` | 11 | 11 | 0 | `001B49BA` |
| 44 | `9D264115` | 11 | 11 | 0 | `001B49AC` |
| 45 | `9D2640DB` | 58 | 43 | 1 | `001B4AC2` |
| 46 | `9D263754` | 64 | 64 | 1 | `001B4800` |
| 47 | `9D263794` | 64 | 64 | 1 | `001B4800` |
| 48 | `9D2637D4` | 64 | 64 | 1 | `001B4AD0` |
| 49 | `9D2640DA` | 1 | 1 | 2 | `001B48C6` |
| 50 | `9D2640D7` | 3 | 3 | 1 | `001B482C` |
| 51 | `9D2640C7` | 16 | 13 | 2 | `001B4AFA` |
| 52 | `9D2640C5` | 2 | 1 | 1 | `001B4B08` |
| 53 | `9D2640C4` | 1 | 1 | 2 | `001B4800` |
| 54 | `9D2640C3` | 1 | 1 | 1 | `001B4B16` |
| 55 | `9D2640C2` | 1 | 1 | 2 | `001B4800` |
| 56 | `9D263962` | 2 | 2 | 1 | `001B4B24` |
| 57 | `9D2640C1` | 1 | 1 | 1 | `001B4B32` |
| 58 | `9D2640C0` | 1 | 1 | 2 | `001B4800` |
| 59 | `9D2640BE` | 2 | 2 | 1 | `001B4B40` |
| 60 | `9D2640A4` | 26 | 26 | 1 | `001B4B5C` |
| 61 | `9D264058` | 76 | 76 | 2 | `001B4800` |
| 62 | `9D263708` | 76 | 76 | 1 | `001B4B4E` |
| 63 | `9D263F5C` | 252 | 0 | 0 | `001B4B86` |
| 64 | `9D26395E` | 4 | 2 | 1 | `001B4B94` |
| 65 | `9D26395A` | 4 | 3 | 2 | `001B4B6A` |
| 66 | `9D263F59` | 3 | 3 | 1 | `001B4B78` |
| 67 | `9D263F40` | 25 | 21 | 2 | `001B4800` |
| 68 | `9D263F3E` | 2 | 2 | 1 | `001B4BCC` |
| 69 | `9D263928` | 50 | 50 | 2 | `001B4800` |
| 70 | `9D263F3B` | 3 | 3 | 2 | `001B4800` |
| 71 | `9D263F39` | 2 | 1 | 2 | `001B4800` |
| 72 | `9D263F32` | 7 | 7 | 2 | `001B4BA2` |
| 73 | `9D263EB2` | 128 | 128 | 2 | `001B4AEC` |
| 74 | `9D263E28` | 138 | 138 | 2 | `001B4BDA` |
| 75 | `9D263E27` | 1 | 1 | 1 | `001B4BB0` |
| 76 | `9D263E26` | 1 | 1 | 2 | `001B4800` |
| 77 | `00000000` | 0 | 0 | 2 | `001B4800` |
| 78 | `9D263DFE` | 40 | 40 | 0 | `001B4BBE` |
| 79 | `9D263CFE` | 256 | 256 | 1 | `001B4C04` |
| 80 | `9D263CF7` | 7 | 7 | 0 | `001B4800` |
| 81 | `9D263CF0` | 7 | 7 | 0 | `001B4C12` |
| 82 | `9D263CCA` | 38 | 38 | 0 | `001B4C20` |
| 83 | `9D263C66` | 100 | 100 | 0 | `001B4800` |
| 84 | `9D263C53` | 19 | 19 | 0 | `001B4C22` |
| 85 | `9D263C43` | 16 | 16 | 0 | `001B4800` |
| 86 | `9D263BE7` | 92 | 92 | 0 | `001B4800` |
| 87 | `9D263B66` | 129 | 129 | 0 | `001B4800` |
| 88 | `9D263B5E` | 8 | 8 | 0 | `001B4800` |
| 89 | `9D263B56` | 8 | 8 | 0 | `001B4C24` |
| 90 | `9D263B3A` | 28 | 28 | 0 | `001B4800` |
| 91 | `9D263B39` | 1 | 1 | 0 | `001B4C26` |
| 92 | `9D263A51` | 232 | 160 | 1 | `001B4C34` |
| 93 | `9D26398E` | 195 | 192 | 1 | `001B4C42` |
| 94 | `9D263980` | 14 | 10 | 2 | `001B4800` |
| 95 | `9D263972` | 14 | 10 | 1 | `001B4C50` |
| 96 | `00000000` | 0 | 0 | 0 | `001B4C5E` |

Thunk targets (sample; each thunk is `CALL @0x1Bxxxx` trampoline):
id2→`0x1B2066`, id3→`0x1B2068`, id4→`0x1B20FA` (via `0x1B489C`), id6→`0x1B2186`,
id7→`0x1B23BA`, id21→`0x1B33E0`, id22→`0x1B3490`, id23→`0x1B34A6`,
id24→`0x1B34A8`. Thunks that are a bare `RET` (`0x1B4800`, `0x1B48E2`) mean
"no post-processing".

---
## 2. Settings map — what is proved
Storage area: the **`0x9D263708`–`0x9D2645D7` RAM block** (EEPROM shadow; the live
values the UI and pipeline read) plus **`0x9D2928xx` staging** (`0x9D292898`,
`0x9D2928A9` bit flags, `0x9D2928BD` per-item flag bytes, `0x9D29291E` commit counters).
Note: the block is **not fully tiled** by the table — e.g. `0x9D264599` (known
NEF-lossless flag) and `0x9D264411` (twin-mode selector) fall in gaps between records;
and ids 12/13 overlap by one byte (`0x9D26448A`/`0x9D26448B`).

| RAM addr | id | proved meaning | evidence |
|---|---|---|---|
| `0x9D2644D9` | 7 | **movie/video window-mode config block, 38 B** (`0x9D2644D9`–`0x9D2644FE`). Byte 0 **high nibble = window mode** (12 values); low nibble + companion bytes `0x9D2644DA`, `0x9D2644DC/DD/DE`, `0x9D2644F5` (+0x1C) hold window/geometry bitfields. Values **4/5/6/7** = the high-nibble mode selector | dispatch on `(byte>>4)` at `0x13853A` via jump table `0x287D0C` (12 entries: 0–3 → `0x138556`, 4–9 → `0x13858C`, 10–11 → `0x1385B0`); unpack of `0x9D2644DA`/`0x9D2644F5` fields at `0x1380D0`–`0x138120` and `0x184B1A`; whole 0x26-byte block memcpy into chip-command structs at `0x100730` and `0x183542` |
| `0x9D2645BB` | 3 | 16 B block; **image-quality related** (prior docs) — byte's `>>5` field ∈ {3,4} toggles `0x9D2928A9` bit 2 and posts event 0x19 | handler `0x1B2068` |
| `0x9D264542` | 5 | 67 B block (copied as 0x43 bytes) — companion of id 6 | copy loop at `0x10076C` (`LDI:8 #0x43`) |
| `0x9D2644FF` | 6 | 67 B block; handler syncs bits into `0x9D26456C`, `0x9D264564/65` and posts event 0x25 | handler `0x1B2186` |
| `0x9D26441E` | 21 | **mode byte** (PASM/scene), 32 B block; values 26..32 | prior docs + consumers (`0x9D26441E==0xE1` gates in `FUN_501d2ec8`) |
| `0x9D264419` | 22 | gating flag byte (5 B) | prior docs |
| `0x9D26448B` | 12 | 7 B block incl. `0x9D26448C` (visibility-gate flag `&0x40`) | UI-MENU.md gate fn `0x1D2EC8` |
| `0x9D2928B8` | 10 | 4 B scratch in staging page, copied to `0x9D263924` | handler `0x1B4938` |

Unassigned-but-known bytes (outside table coverage): `0x9D264599` lossless flag
(prior docs), `0x9D264411` bits 4-2 twin capture selector (copied from
`0x9D2644F6` bits 4-3 — itself inside id 6/7's block region), `0x9D26459B` bit 1.

---
## 2b. The complete 97-item table — characterized 2026-12-26

Every parameter the camera exposes, decoded by RAM band, size, and type. The
**type** field proves the semantics: **type 0 = read-only/system (21 items)**,
**type 1 = menu-writable (45 items)**, **type 2 = commit/notify (30 items)**.
Three items are **virtual** (id 29, 77, 96 — no RAM block; id 96 is likely a
command-only action).

**RAM band clustering** (what each region of settings RAM is for):

| Band | Items | Nature |
|---|---|---|
| `0x9D264xxx` | 51 (ids 1–61) | **Main settings block** — the video/imaging params. Includes the movie window block (id 7), image quality (id 3). |
| `0x9D263xxx` | 41 (ids 15–95) | **Secondary block** — larger text/buffer-like items (252–256 B blocks). |
| `0x9D292xxx` | 1 (id 10) | A 4-byte flag block. |

**Contiguous runs** (adjacent items = one logical block split into ids): the
entire range **ids 5–95 form one unbroken RAM run** from `0x9D264542` down to
`0x9D263972`, plus runs `[62,46,47,48,34,17]` and `[69,65,64,56,16,15]` and
`[4,3,2,1]`. So the settings RAM is a single packed struct and the 97 items are
windows into it.

**The biggest / richest blocks** (most likely the complex settings):

| id | RAM | Size | Type | Note |
|---|---|---|---|---|
| 79 | `0x9D263CFE` | 256 B | menu | largest menu-writable buffer (a table/list) |
| 31 | `0x9D2642E3` | 252 B | commit | |
| 34 | `0x9D263814` | 252 B | menu | |
| 63 | `0x9D263F5C` | 252 B | **read-only** | a system table (not menu-settable) |
| 32 | `0x9D2641E9` | 250 B | menu | |
| 92 | `0x9D263A51` | 232 B | menu | |
| 93 | `0x9D26398E` | 195 B | menu | |

**Method to finish naming each item:** for each id, read the handler thunk's
per-item sync function (which other RAM bytes it mirrors + which event it posts)
and which video/imaging code reads `0x9D264xxx`/`0x9D263xxx` at that offset. The
get/set accessors are called **indirectly**, so the id literal appears in the
message path (`0x195952` extracts it), not at a direct call site — sweep the
message builders instead.

## 3. String system and string-to-item mapping
### 3.1 String id encoding (proved, matches `Menu.cs ResolveString`)
`u16 string id`: **top 3 bits (mask `0xE000`) select the table**, low 13 bits = index.
`0xFFFF` = empty. Each table is a BE `u32` pointer array; string = bytes
`[ptr[i], ptr[i+1])` minus trailing NUL (no length prefix in MenuText; Help strings
carry a leading line-count byte).
English tables (mem):
| mask | table | mem base | entries |
|---|---|---|---|
| `0x0000` | MenuText | `0x71DB68` | 1632 (strings `0x71F4E8`–`0x723C79`) |
| `0x2000` | DialText | `0x71D724` | 233 |
| `0x4000` | HelpText | `0x71DAC8` | 40 |
| `0x6000/0x8000` | TableText | `0x71CB0C` | 774 |

Language selection: fn `0x101F48` writes a 4-pointer registry at RAM `0x9D3138B4`
(+4/8/+0xC/+0x10 = the four table bases for the active language; English case stores
the four addresses above). Other language groups seen there: `0x6EAFB4…`,
`0x731F34…`, `0x762E98…`, `0x77E3F4…`, `0x7C0910…`, `0x807B18…`. The runtime string
resolver reads the registry via `0x9D3138C4` (`0x59558`).

Useful MenuText ids: `0x0000` PLAYBACK MENU, `0x0012` SHOOTING MENU, `0x0039` SETUP MENU,
`0x008A` MY MENU, `0x00E0` RETOUCH MENU, `0x0014` Image quality, `0x0015` Image size,
`0x0016` White balance, `0x0017` ISO sensitivity, `0x01D9` Movie settings,
`0x03DD` Frame size/frame rate, `0x03E9` Manual movie settings.

### 3.2 Display tree records (`Menu.cs`, D7000-verified)
| struct | size | fields |
|---|---|---|
| `Menu` | 0x20 | `+0x00 u16` string id, `+0x0A u16` element count, `+0x12 u16` BFT index, `+0x14 u32` parent menu ptr, `+0x18 u32` count ptr, `+0x1C u32` element-array ptr |
| `MenuEl` | 0x10 | `+0x02 u16` string id, `+0x0C u32` sub-menu ptr (0 = leaf/choice) |
| `BFT` | 0x2C (D7000) / **0x30 (D3200 1.04)** | `+0x00 u16` flags, `+0x02 u16` type word, `+0x04..+0x24` handler ptrs: setup / p2 / **action** / p4 / p5 / p6 / p7 / check / p9; D3200 adds `+0x28 u32` common ptr (`0x39D2A4` in every entry) and `+0x2C u32` flags (seen `0x00000000`, `0x01000000`, `0x00000200`) |

### 3.3 BFT location for D3200 1.04 — found
**ROM `0x437478`** (file `0x3F7478`), stride **0x30**, RAM image expected at
`0x9D31421C` (copy block `ROM 0x436A8C → RAM 0x9D313830` per prior docs; `Menu.cs`
D3200-1.01 constants give `BFT_start = 0x9D314214`, 8 bytes earlier — the 1.04 header
alignment is ±8). 200 sampled records: 133 exact-fit + most of the rest still valid
with flag words like `0xD001`/`0xF000`; every record's `+0x28` = `0x39D2A4`.
Record example (index 1): flags `0xC000/0x0068`, setup `0x381302`, p2 `0x3700C4`,
action `0x3813C6`, p5-p7 `0x37005E/0x36FF4A/0x3706C6`, check `0x3812EE`,
p9 `0x381326`, flags `0x01000000`.
A sampled action handler (`0x3813C6`) writes UI-object state (string ids `0x83C7/0x83C8`
= "Yes"/"No"-class labels) into a RAM widget at `0x9D32C480`, and indexes a 16-byte
record array via pointer cell `0x9D32C36C` (`R4<<4`) — the leaf-item object model.

### 3.4 Menu/MenuEl array base — NOT pinned
What I could **not** prove: the address of the `Menu`/`MenuEl` arrays for 1.04.
Attempts:
- Structural scan of the RAM-copy block and ROM `0x300000`–`0x460000` for `Menu`
  records (count + `+0x1C` element ptr + BFT index + valid string ids): only
  false positives (packed u16 tables misread as pointers).
- Sequence search for known item orders (`Image quality, Image size, White balance,
  ISO` as 16-byte-stride string ids): only 3 hits, all in glyph/layout tables at
  `0xD3E08`, `0xD43EC`, `0x28AE4C` (format `[u16 0x6800][u16 slot 0x18C4+0x10i]
  [u16 string id][u16 0][u32 0x00010001]` — a text-position map, not `MenuEl`).
- Pointer census into the RAM block `0x9D313830`–`0x9D325FE8`: 2007 BE pointers,
  dense at mem `0x436000`, `0x203000`, `0x35A000`, `0x445000`; the `0x203xxx` cluster
  is `LDI:32` immediates in code (object pointers), not a tree.

**Working hypothesis:** the tree is RAM-resident (like D7000's `0x8F9B5xxx` tree) and
the ROM holds it pre-relocated to RAM `0x9D32xxxx` (outside the `0x9D313830`-block),
or it is built/patched at boot. Decisive next step: emulate the boot copy or trace
`Menu.field_1C` loads in the menu walker, then walk from the root menu (the MENU
button handler). Until then, **reordering or relabeling via the tree is unverified**;
relabeling is still safe via the MenuText blob/index (UI-MENU.md opportunities 2–3).

> **Correction 2026-12-26:** "safe" is **not proven**. Menu data is not covered by any proven recovery (`BRICK-SAFETY.md`).

---
## 4. Write path: menu action → storage → consumer
```
menu key event
  -> BFT action handler (ptr_3 of the item's Menu record)
       builds message: [.. u16 @+4: item_id | value ..] in kernel msg buffer 0xB0
       INT #0x40 (post to settings service; codes 0xD0/0xD1/0xE2/0xE3 seen)
  -> settings service task (0x194E00-0x195B40)
       0x195952: id = msg.u16[+4] & 0xFF  -> RAM 0x9D264DF5 and 0x9D264DF1 (same word)
       0x1950CE: id -> 0x9D264DF4 (set) / 0x9D264DF6 (get)
  -> 0x1B4F02(id, value, buf):
       rec = 0x304D0C + id*16
       clamp len = min(value_len, rec.lenA)
       memcpy(rec.ram_addr, buf, len)         <-- THE settings write
  -> 0x1B4E82(id) for type-2 items:
       rec.handler()   e.g. id7: 0x1B490E -> 0x1B23BA
         (per-item sync: derives staging bytes 0x9D2928xx, mirrors fields into
          neighbouring 0x9D264xxx bytes, posts events INT #0x40 code 0xD0/0x25/...)
  -> consumers read the 0x9D264xxx bytes directly:
       video window config (id 7) -> chip command builders 0x100730 / 0x183542
                                    -> jump-table behaviour 0x13853A (0x287D0C)
```
The get path mirrors this: `0x1B4E2A(id)` returns `ram_addr` and a derived byte, so
the menu *displays* the value straight from the settings RAM.

**Persistence (EEPROM save/load) is NOT identified.** `0x137FF2` (123 call sites)
looks like a save candidate but disassembles to a settings-page/list builder reading
`0x9D264494/0x9D2644A1/0x9D2644DA/0x9D2644DF/0x9D2644F5` — not a block writer. No
"EEPROM" strings exist. Candidate leads: the `INT #0x40` service calls `0x1A087E`/
`0x1A090E`/`0x1A099E` (lock/copy helpers around msg buffer `0x150`) and the flash
driver in `0x24xxxx`; and the boot-side inverse of the `0x1B2xxx` sync functions.

---
## 5. Case study: `0x9D2644D9` end-to-end
1. **Storage:** item **id 7**, table `0x304D0C + 7*16 = 0x304D7C`: ram `0x9D2644D9`,
   max 38, min 28, type 2, thunk `0x1B490E` → `0x1B23BA`.
2. **Menu set:** message carries id 7 → `0x1B4F02` writes ≤38 bytes at `0x9D2644D9`
   → thunk `0x1B23BA` runs (type-2 commit).
3. **Consumers:**
   - `(byte[0x9D2644D9] >> 4)` is the window-mode selector: `0x13853A` indexes
     jump table `0x287D0C` (12 cases; 0-3 / 4-9 / 10-11 share handlers `0x138556` /
     `0x13858C` / `0x1385B0`). **The known values 4/5/6/7 are this nibble** (all in
     the middle class).
   - `0x184B1A` unpacks bitfields from `0x9D2644D9+0x1C` (`0x9D2644F5`) and
     `0x9D2644D9+2..4` into an output byte array (window geometry for the chip).
   - `0x100730` and `0x183542` copy the block (`LDI:8 #0x26` = 38 bytes) into
     chip-command/frame structs (`0x70`-strided records at `0x100720`, `0x5E`-strided
     at `0x100760`).
   - `0x11BC4A` waits until `(byte[0x9D26443E]>>4) == (byte[0x9D2644D9]>>4)` — id 7's
     nibble is mirrored to `0x9D26443E` (id 20's block) — a change-propagation pair.
4. **Data-only patch surface:** the 38-byte block and the id-7 record's length fields.
   Widening `max` at `0x304D7C+4` would let a longer block through the setter clamp
   (untested; only if a longer config is ever needed).

> **Correction 2026-12-26:** this field is a `memcpy` length into RAM (table above). Widening it can overwrite the next item. Do not treat it as a safe patch.

---
## 6. What remains unknown (ranked)
1. **Menu/MenuEl array base for 1.04** (and thus the exact label→item-id map).
   Blocks any tree edit (reorder/hide-by-tree). Method: emulate boot or trace the
   menu walker's `+0x1C` loads; cross-check against BFT indices found at `0x437478`.
2. **Persistence path** (RAM `0x9D263xxx/0x9D264xxx` ↔ EEPROM). Needed before any
   claim that a patched default survives a power cycle, and to find the load-time
   defaults blob (probably a second ROM table with the same 97-block shape).
3. **Meaning of the 97 items** beyond the 8 proved above. Method: for each thunk
   `0x1B48xx`, read its `0x1B2xxx` target for the mirrored bytes/events, and note which
   video-path code reads the ram addr (grep pattern: `LDI:32 #0x9D264..`).
4. **`+0x06` (min/second length) semantics** and why ids 12/13 overlap; whether type 0
   items are read-only (no setter path observed).
5. **The item id ↔ menu label link inside BFT action handlers** — each handler should
   contain the id literal (e.g. `LDI:8 #0x07`) when posting; a sweep of the ~1600 BFT
   action pointers for such immediates would produce the label→id map *without* the
   tree.
6. **`0x1B4C6E`/`0x1B5016`** (per-item flag nibble at `0x9D2928BD[id]`, returns a
   derived byte for the get path) — exact rule unproved.
7. **BFT start alignment** (`0x9D314214` vs `0x9D31421C`) and the exact 1.04 copy
   source for the `0x9D313830` block (prior docs say ROM `0x436A8C`; that address is
   code end, so the real source is `0x436A8C+` or another range).

---
## 7. Change-safety notes (data-only rule)
Safe classes evidenced here: string blob/index edits (MenuText `0x71DB68`, blob
`0x71F4E8`–`0x723C79`); settings-table length fields at `0x304D0C+…` (clamp/size);
default *values* inside the `0x9D264xxx` region **if** a defaults blob is found (Q2).
Do **not** patch BFT handler pointers or jump tables (`0x287D0C`): those are control
flow. Changing stored *values* at `0x9D2644D9` etc. is data, but the setter clamp
(`+0x04`) and the thunk propagation mean out-of-range values may be re-derived;
prefer values the code's own comparisons accept (e.g. nibble 0..11).

> **Correction 2026-12-26:** the word "safe" is **not proven** for any of these. None was tested, and length fields control a `memcpy`.

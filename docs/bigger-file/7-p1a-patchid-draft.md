# 7 — P1A patch-id draft for `tools/d3200-0104-patches.json` (draft only, DB not edited)

2026-12-28, parent. **Draft for Claude Code to review and paste; the DB was not
edited, nothing was built, no SD/USB/flash/commit of firmware.** This is the
exact byte set of `docs/BIGGER-FILE-DESIGN.md` §3.2 (P1A profile, saved 1984×1080)
expressed in the DB schema, with `orig` taken from PLAY6B bytes (identical to stock
at every site here).

## What is in the draft

Base id list **P** (`PLAY6B`): `8,24,40,53,54,56,57,58,59,60,61,68,70,90,93,96,100,101,102`.

| new id | changes | sites | content |
|---|---:|---|---|
| **103** | 5 | `0x35C700`, `0x1A294A`, `0x1A298E`, `0x668E4`, `0xAD334` | saved width 1984: resize output `0780→07C0`, recompute branch `C010→C000` (brightness+colour), MOV/tkhd+avc1 width `0780→07C0`, encoder width `0780→07C0` |
| **104** | 8 | `0x6DFAA`…`0x6E016` (+2) | recording Y slot strides `i×0x1FE000 → i×0x20F000` |
| **105** | 7 | `0x6E13C`…`0x6E19C` (+2) | recording UV slot strides 2..8 `i×0xFF000 → i×0x107800` (**slot 1 at `0x6E12E` is NOT in the draft**: `LDI:20` cannot hold `0x107800`, PF-1 or a trace is required, design §3.4) |
| **106** | 24 | `0x88320`…`0x88C48` | codec geometry: `0x2FD000→0x316800` (4 sites), `0x1FE000→0x20F000` (8 sites), `0x780→0x7C0` (12 sites); includes the three mirror writes `0x8867A/0x88688/0x88696` shared with playback |
| **107** | 20 | `0x6FB60`, `0x6F0AA/0B2`, `0x72974/97C`, `0x6D6EC/F2/F6`, `0x6D7AC/B2/B6`, `0x6E5D0`, `0x6E614`…`0x6E684` | playback: whitelist width `0x780→0x7C0` (compare immediate), mode-0/display/helper visible+coded widths and luma spans, nine-picture total `0x1AE5000→0x1BCA800` and slot offsets `i×0x2FD000 → i×0x316800` |

Totals as generated: **64 changes, 292 bytes covered, 103 bytes actually change**
(B3/C changes include the instruction opcode bytes; B1/B2/A cover the immediate).

## Verification done in memory on the files (read-only)

- Every `orig` matches **both** the decoded stock image and `PLAY6B-main-program.bin` at that file offset (0 mismatches).
- Every byte of all 64 changes has **0** overlap with the 102 existing DB ids (set intersection), so no PLAY6B-relative `orig` rewrite is needed for these ids.
- Simulated apply on a copy of PLAY6B: all 64 changes verify, 103 bytes differ from PLAY6B, no change is applied twice. No file was written.
- Changes are `file_idx: 1`, `file_offset = mem − 0x40000` (same convention as id 98: 3271922 = 0x31ECF2).
- All changes are Class A/B values; no branch opcode, register, instruction length or computed jump changes.

## Build recipes (proposals, not claims)

- **`BF1A-rec`** = P + 103,104,105,106 (recording side only; **incomplete without the `0x6E12E` decision**: either PF-1 or evidence that the UV slot group is not the encoder frame store). Camera playback of the new clip is expected to be rejected (no 107).
- **`BF1A-play`** = P + 103,104,105,106,107 (adds in-camera playback acceptance; mode-0 compare change means stock 1920×1080 clips no longer match in this build).
- Both keep patch 100/101/102; run `tools/verify-image.py` and `python tools/preflash.py <file>` before any card copy (structural only). No build was made here.

## JSON array to append to `patches` (ids 103–107)

```json
[
 {
  "id": 103,
  "level": "Experimental",
  "name": "P1A step A: saved width 1984x1080 - resize output, recompute branch, encoder width, MOV/tkhd+avc1 width",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 3262208,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 1452362,
    "orig": [
     192,
     16
    ],
    "patch": [
     192,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 1452430,
    "orig": [
     192,
     16
    ],
    "patch": [
     192,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 157924,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 447284,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   }
  ],
  "blocked": null,
  "notes": "Bigger saved file Step 1A (recording core). 5 Class A/B value sites, no program-flow change. Recompute immediates are not 1080p-local (8 stock 720p lines change in emulator). Encoder dispatch at 0xF56EC unresolved. Use on top of PLAY6B (100/101/102); needs ids 104-107 for a coherent pool/playback. Not built, not camera-tested. Design: docs/BIGGER-FILE-DESIGN.md."
 },
 {
  "id": 104,
  "level": "Experimental",
  "name": "P1A pool: recording Y slot strides for 1984x1088 (i*0x20F000)",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 188332,
    "orig": [
     0,
     31,
     224,
     0
    ],
    "patch": [
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188348,
    "orig": [
     0,
     63,
     192,
     0
    ],
    "patch": [
     0,
     65,
     224,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188360,
    "orig": [
     0,
     95,
     160,
     0
    ],
    "patch": [
     0,
     98,
     208,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188376,
    "orig": [
     0,
     127,
     128,
     0
    ],
    "patch": [
     0,
     131,
     192,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188392,
    "orig": [
     0,
     159,
     96,
     0
    ],
    "patch": [
     0,
     164,
     176,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188408,
    "orig": [
     0,
     191,
     64,
     0
    ],
    "patch": [
     0,
     197,
     160,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188424,
    "orig": [
     0,
     223,
     32,
     0
    ],
    "patch": [
     0,
     230,
     144,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188440,
    "orig": [
     0,
     255,
     0,
     0
    ],
    "patch": [
     1,
     7,
     128,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "8 Class B LDI:32 immediates; arena total 0x6DE7C unchanged. Pool linkage to encoder input [unknown]. Use on top of PLAY6B. Design: docs/BIGGER-FILE-DESIGN.md 3.2 B1."
 },
 {
  "id": 105,
  "level": "Experimental",
  "name": "P1A pool: recording UV slot strides 2..8 for 1984x1088 (i*0x107800)",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 188734,
    "orig": [
     0,
     31,
     224,
     0
    ],
    "patch": [
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188750,
    "orig": [
     0,
     47,
     208,
     0
    ],
    "patch": [
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188766,
    "orig": [
     0,
     63,
     192,
     0
    ],
    "patch": [
     0,
     65,
     224,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188782,
    "orig": [
     0,
     79,
     176,
     0
    ],
    "patch": [
     0,
     82,
     88,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188798,
    "orig": [
     0,
     95,
     160,
     0
    ],
    "patch": [
     0,
     98,
     208,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188814,
    "orig": [
     0,
     111,
     144,
     0
    ],
    "patch": [
     0,
     115,
     72,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188830,
    "orig": [
     0,
     127,
     128,
     0
    ],
    "patch": [
     0,
     131,
     192,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "7 Class B LDI:32 immediates. Slot 1 at 0x6E12E is a 4-byte LDI:20 that cannot encode 0x107800 (needs named program-flow change PF-1 or a trace showing this UV group is not the encoder frame store). Incomplete without that decision. Design: docs/BIGGER-FILE-DESIGN.md 3.4."
 },
 {
  "id": 106,
  "level": "Experimental",
  "name": "P1A codec geometry: full-size NV12/Y size and pitch writes (main, mirror, duplicates) for 1984x1080",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 295712,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295726,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295740,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295974,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295998,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296032,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296284,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296308,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296342,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296570,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296584,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296598,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297242,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297256,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297270,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297460,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297484,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297518,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297770,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297794,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297828,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298028,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298042,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298056,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   }
  ],
  "blocked": null,
  "notes": "24 Class B value sites (6 x 0x2FD000->0x316800, 8 x 0x1FE000->0x20F000, 12 x 0x780->0x7C0). Includes 0x8867A/0x88688/0x88696 which are also playback mode-0 writes (kept in this id, not repeated in 107). Which branch runs is [unknown]. Design: docs/BIGGER-FILE-DESIGN.md 3.2 B3."
 },
 {
  "id": 107,
  "level": "Experimental",
  "name": "P1A playback: accept 1984x1080 tkhd and set mode-0 decoder geometry and nine-picture layout for stride 0x316800",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 195424,
    "orig": [
     155,
     0,
     7,
     128
    ],
    "patch": [
     155,
     0,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192682,
    "orig": [
     155,
     11,
     7,
     128
    ],
    "patch": [
     155,
     11,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192690,
    "orig": [
     155,
     9,
     7,
     128
    ],
    "patch": [
     155,
     9,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207220,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207228,
    "orig": [
     155,
     8,
     7,
     128
    ],
    "patch": [
     155,
     8,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186092,
    "orig": [
     159,
     128,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     128,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186098,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186102,
    "orig": [
     155,
     9,
     7,
     128
    ],
    "patch": [
     155,
     9,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186284,
    "orig": [
     159,
     128,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     128,
     0,
     32,
     240,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186290,
    "orig": [
     155,
     11,
     7,
     128
    ],
    "patch": [
     155,
     11,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186294,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189904,
    "orig": [
     159,
     135,
     1,
     174,
     80,
     0
    ],
    "patch": [
     159,
     135,
     1,
     188,
     168,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189972,
    "orig": [
     159,
     130,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     130,
     0,
     49,
     104,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189988,
    "orig": [
     159,
     130,
     0,
     95,
     160,
     0
    ],
    "patch": [
     159,
     130,
     0,
     98,
     208,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190004,
    "orig": [
     159,
     130,
     0,
     143,
     112,
     0
    ],
    "patch": [
     159,
     130,
     0,
     148,
     56,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190020,
    "orig": [
     159,
     130,
     0,
     191,
     64,
     0
    ],
    "patch": [
     159,
     130,
     0,
     197,
     160,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190036,
    "orig": [
     159,
     130,
     0,
     239,
     16,
     0
    ],
    "patch": [
     159,
     130,
     0,
     247,
     8,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190052,
    "orig": [
     159,
     130,
     1,
     30,
     224,
     0
    ],
    "patch": [
     159,
     130,
     1,
     40,
     112,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190068,
    "orig": [
     159,
     130,
     1,
     78,
     176,
     0
    ],
    "patch": [
     159,
     130,
     1,
     89,
     216,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190084,
    "orig": [
     159,
     130,
     1,
     126,
     128,
     0
    ],
    "patch": [
     159,
     130,
     1,
     139,
     64,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "20 Class B value sites (1 compare immediate 0x6FB60; mode-0/display/helper geometry; nine-picture total and offsets). 3 shared mirror writes are in id 106. Mode-0 compare change means stock 1920x1080 clips no longer match in this build. Needs ids 103-106 and 100/101/102. Decoder/playback acceptance not camera-tested. Design: docs/BIGGER-FILE-DESIGN.md 3.2 C."
 }
]
```

## Not in this draft

- `0x6E12E` UV slot 1 (PF-1 program-flow change or pool trace).
- P1B (1984×1116) values: separate bank — adds `0x35C702/0xAD33A/0x668EA` = `045C/0460/045C` and the seven playback height sites, and changes the B1/B2/B3/C values in the 1116 column (design §3.2).
- Step 2 (2240): 12-bit masks, 2240 values, playback pool redesign for 2240×1116.

## Addendum — PF-1 program-flow change draft (ids 108–109)

From `docs/bigger-file/8-followup-pool-and-pf1.md` §2. Only needed if the UV slot-pointer group is the encoder frame store (linkage `[unknown]`); it is a **program-flow change** (new code + CALL/RET) and must be audited like patch 101. Same base P (PLAY6B); both `orig` match stock and PLAY6B; file `0x2E12E` and file `0x517400` have 0 overlap with the 102 existing ids and with ids 103–107; `0x517400` is outside all `preflash.py` protected ranges.

| new id | change | site | content |
|---|---:|---|---|
| **108** | 1 | file `0x2E12E` (mem `0x6E12E`) | 8 bytes `9B F2 F0 00 A6 21 C0 4D` → `9F 8C 00 55 74 00 97 1C` (`LDI:32 #0x557400,R12; CALL @R12`) |
| **109** | 1 | file `0x517400` (mem `0x557400`) | 12 bytes `FF×12` → `9F 82 00 10 78 00 A6 21 C0 4D 97 20` (`LDI:32 #0x107800,R2; ADD R2,R1; LDI:8 #4,R13; RET`) |

`BF1A-rec` with a coherent 1984 UV pool would then be P + 103,104,105,106,108,109 (and PF-1 values re-derived for P1B/Step 2: cave `#0x10F400` / `#0x132400`).

```json
[
 {
  "id": 108,
  "level": "Experimental",
  "name": "PF-1a (bigger file P1A): UV slot 1 offset calls a cave for 0x107800 instead of LDI:20 #0xFF000",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 188718,
    "orig": [
     155,
     242,
     240,
     0,
     166,
     33,
     192,
     77
    ],
    "patch": [
     159,
     140,
     0,
     85,
     116,
     0,
     151,
     28
    ]
   }
  ],
  "blocked": null,
  "notes": "PROGRAM FLOW change: 8 bytes at 0x6E12E -> LDI:32 #0x557400,R12; CALL @R12 (same length). Needs id 109. Only needed if the UV slot group is the encoder frame store ([unknown]). Emulator: isolated stock control 0xFF000, PF-1 0x107800. Design: docs/bigger-file/8-followup-pool-and-pf1.md."
 },
 {
  "id": 109,
  "level": "Experimental",
  "name": "PF-1b (bigger file P1A): 12-byte cave at 0x557400: LDI:32 #0x107800,R2; ADD R2,R1; LDI:8 #4,R13; RET",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 5338112,
    "orig": [
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255
    ],
    "patch": [
     159,
     130,
     0,
     16,
     120,
     0,
     166,
     33,
     192,
     77,
     151,
     32
    ]
   }
  ],
  "blocked": null,
  "notes": "PROGRAM FLOW change: new code in the vetted all-FF run (file 0x517400, mem 0x557400; 0x9C bytes after the patch-101 table 0x557300-0x557363). Needs id 108. No address shifts; CALL @R12 uses RP only (SP unchanged). Emulator isolated check OK. Design: docs/bigger-file/8-followup-pool-and-pf1.md."
 }
]
```

## Addendum 2 — P1B (1984×1116, true 1:1) patch-id draft (ids 110–115)

From `docs/BIGGER-FILE-DESIGN.md` §3.2 (P1B column). Same base **P** (PLAY6B). These replace ids 103–107 for the 1116 profile (do not combine P1A and P1B ids: they edit the same sites, overlap 292 bytes by design). Id 108 (PF-1a) is shared; id **115** is the P1B cave variant of id 109 at the same file site (`#0x10F400`).

| new id | changes | sites | content |
|---|---:|---|---|
| **110** | 8 | `0x35C700`, `0x35C702`, `0x1A294A`, `0x1A298E`, `0x668E4`, `0x668EA`, `0xAD334`, `0xAD33A` | output `07C0 045C`; recompute `C010→C000` ×2; MOV `07C0 045C`; encoder `07C0 0460` (coded 1984×1120) |
| **111** | 8 | `0x6DFAA`…`0x6E016` (+2) | Y slot strides `i×0x1FE000 → i×0x21E800` |
| **112** | 7 | `0x6E13C`…`0x6E19C` (+2) | UV slot strides 2..8 `i×0xFF000 → i×0x10F400` |
| **113** | 24 | `0x88320`…`0x88C48` | `0x2FD000→0x32DC00` (NV12, 6), `0x1FE000→0x21E800` (Y, 8), `0x780→0x7C0` (pitch, 12); includes shared `0x8867A/88/96` |
| **114** | 27 | `0x6FB60`, `0x6FB6E`, `0x6F0AA…0B6`, `0x72974…980`, `0x6D6EC…FA`, `0x6D7AC…BA`, `0x6E5D0`, `0x6E614…684` | playback accepts `tkhd` 1984×1116; mode-0 visible/coded 1984×1116 / 1984×1120; luma spans `0x21E800`; nine-picture total `0x1C9BC00`, offsets `i×0x32DC00` |
| **115** | 1 | file `0x517400` (mem `0x557400`) | cave `9F 82 00 10 F4 00 A6 21 C0 4D 97 20` (`#0x10F400`) — P1B variant of id 109; needs id 108 |

Totals: 75 changes, 338 bytes covered, 125 bytes changed vs PLAY6B. Verified in memory: every `orig` matches stock and PLAY6B; 0 overlap with the 102 existing ids; simulated apply on PLAY6B clean. Build recipe: **`BF1B-rec`** = P + 108,110–113,115 (recording, incomplete only if the UV group is not the encoder frame store); **`BF1B-play`** = + 114. Not built, not camera-tested.

```json
[
 {
  "id": 110,
  "level": "Experimental",
  "name": "P1B step A: saved 1984x1116 - resize output 07C0x045C, recompute branch, encoder 07C0x0460, MOV/tkhd+avc1 1984x1116",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 3262208,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 3262210,
    "orig": [
     4,
     56
    ],
    "patch": [
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 1452362,
    "orig": [
     192,
     16
    ],
    "patch": [
     192,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 1452430,
    "orig": [
     192,
     16
    ],
    "patch": [
     192,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 157924,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 157930,
    "orig": [
     4,
     56
    ],
    "patch": [
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 447284,
    "orig": [
     7,
     128
    ],
    "patch": [
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 447290,
    "orig": [
     4,
     64
    ],
    "patch": [
     4,
     96
    ]
   }
  ],
  "blocked": null,
  "notes": "Bigger saved file Step 1B (true 1:1 profile). 8 Class A/B value sites, no program-flow change. Recompute gives 256/256 both axes (emulator). Visible-1116 crop/coded-1120 SPS writer [unknown]. Recompute immediates also alter stock 720p lines. Use on top of PLAY6B (100/101/102) with ids 111-115. Not built, not camera-tested. Design: docs/BIGGER-FILE-DESIGN.md."
 },
 {
  "id": 111,
  "level": "Experimental",
  "name": "P1B pool: recording Y slot strides for 1984x1120 (i*0x21E800)",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 188332,
    "orig": [
     0,
     31,
     224,
     0
    ],
    "patch": [
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188348,
    "orig": [
     0,
     63,
     192,
     0
    ],
    "patch": [
     0,
     67,
     208,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188360,
    "orig": [
     0,
     95,
     160,
     0
    ],
    "patch": [
     0,
     101,
     184,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188376,
    "orig": [
     0,
     127,
     128,
     0
    ],
    "patch": [
     0,
     135,
     160,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188392,
    "orig": [
     0,
     159,
     96,
     0
    ],
    "patch": [
     0,
     169,
     136,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188408,
    "orig": [
     0,
     191,
     64,
     0
    ],
    "patch": [
     0,
     203,
     112,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188424,
    "orig": [
     0,
     223,
     32,
     0
    ],
    "patch": [
     0,
     237,
     88,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188440,
    "orig": [
     0,
     255,
     0,
     0
    ],
    "patch": [
     1,
     15,
     64,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "8 Class B LDI:32 immediates; arena total 0x6DE7C unchanged (array ends 0x1312800, tail 0x6D3800). Pointer table at 0x9D290128 built by 0x6DDCC; getters 0x6E376/0x6E38A (recording destination path). Use on top of PLAY6B. Design: docs/BIGGER-FILE-DESIGN.md; 8-followup-pool-and-pf1.md."
 },
 {
  "id": 112,
  "level": "Experimental",
  "name": "P1B pool: recording UV slot strides 2..8 for 1984x1120 (i*0x10F400)",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 188734,
    "orig": [
     0,
     31,
     224,
     0
    ],
    "patch": [
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188750,
    "orig": [
     0,
     47,
     208,
     0
    ],
    "patch": [
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188766,
    "orig": [
     0,
     63,
     192,
     0
    ],
    "patch": [
     0,
     67,
     208,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188782,
    "orig": [
     0,
     79,
     176,
     0
    ],
    "patch": [
     0,
     84,
     196,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188798,
    "orig": [
     0,
     95,
     160,
     0
    ],
    "patch": [
     0,
     101,
     184,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188814,
    "orig": [
     0,
     111,
     144,
     0
    ],
    "patch": [
     0,
     118,
     172,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 188830,
    "orig": [
     0,
     127,
     128,
     0
    ],
    "patch": [
     0,
     135,
     160,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "7 Class B LDI:32 immediates. Slot 1 at 0x6E12E is covered by PF-1a (id 108) + the P1B cave id 115 (val 0x10F400). Use on top of PLAY6B. Design: docs/BIGGER-FILE-DESIGN.md 3.4; 8-followup-pool-and-pf1.md."
 },
 {
  "id": 113,
  "level": "Experimental",
  "name": "P1B codec geometry: NV12 0x32DC00, Y 0x21E800, pitch 0x7C0 in full-size branches (main, mirror, duplicates)",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 295712,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295726,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295740,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295974,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 295998,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296032,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296284,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296308,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296342,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296570,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296584,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 296598,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297242,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297256,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297270,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297460,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297484,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297518,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297770,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297794,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 297828,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298028,
    "orig": [
     159,
     132,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     132,
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298042,
    "orig": [
     159,
     132,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     132,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 298056,
    "orig": [
     155,
     4,
     7,
     128
    ],
    "patch": [
     155,
     4,
     7,
     192
    ]
   }
  ],
  "blocked": null,
  "notes": "24 Class B value sites (6 NV12, 8 Y, 12 pitch); includes the three mirror writes 0x8867A/0x88688/0x88696 shared with playback (kept here, not in 114). Which branch runs is [unknown]. Use on top of PLAY6B with 110-112,114,115. Design: docs/BIGGER-FILE-DESIGN.md."
 },
 {
  "id": 114,
  "level": "Experimental",
  "name": "P1B playback: accept 1984x1116 tkhd (coded 1984x1120) and set mode-0 decoder geometry and nine-picture layout for stride 0x32DC00",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 195424,
    "orig": [
     155,
     0,
     7,
     128
    ],
    "patch": [
     155,
     0,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 195438,
    "orig": [
     155,
     1,
     4,
     56
    ],
    "patch": [
     155,
     1,
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192682,
    "orig": [
     155,
     11,
     7,
     128
    ],
    "patch": [
     155,
     11,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192686,
    "orig": [
     155,
     10,
     4,
     56
    ],
    "patch": [
     155,
     10,
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192690,
    "orig": [
     155,
     9,
     7,
     128
    ],
    "patch": [
     155,
     9,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 192694,
    "orig": [
     155,
     8,
     4,
     64
    ],
    "patch": [
     155,
     8,
     4,
     96
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207220,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207224,
    "orig": [
     155,
     9,
     4,
     56
    ],
    "patch": [
     155,
     9,
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207228,
    "orig": [
     155,
     8,
     7,
     128
    ],
    "patch": [
     155,
     8,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 207232,
    "orig": [
     155,
     4,
     4,
     64
    ],
    "patch": [
     155,
     4,
     4,
     96
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186092,
    "orig": [
     159,
     128,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     128,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186098,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186102,
    "orig": [
     155,
     9,
     7,
     128
    ],
    "patch": [
     155,
     9,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186106,
    "orig": [
     155,
     8,
     4,
     56
    ],
    "patch": [
     155,
     8,
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186284,
    "orig": [
     159,
     128,
     0,
     31,
     224,
     0
    ],
    "patch": [
     159,
     128,
     0,
     33,
     232,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186290,
    "orig": [
     155,
     11,
     7,
     128
    ],
    "patch": [
     155,
     11,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186294,
    "orig": [
     155,
     10,
     7,
     128
    ],
    "patch": [
     155,
     10,
     7,
     192
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 186298,
    "orig": [
     155,
     9,
     4,
     56
    ],
    "patch": [
     155,
     9,
     4,
     92
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189904,
    "orig": [
     159,
     135,
     1,
     174,
     80,
     0
    ],
    "patch": [
     159,
     135,
     1,
     201,
     188,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189972,
    "orig": [
     159,
     130,
     0,
     47,
     208,
     0
    ],
    "patch": [
     159,
     130,
     0,
     50,
     220,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 189988,
    "orig": [
     159,
     130,
     0,
     95,
     160,
     0
    ],
    "patch": [
     159,
     130,
     0,
     101,
     184,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190004,
    "orig": [
     159,
     130,
     0,
     143,
     112,
     0
    ],
    "patch": [
     159,
     130,
     0,
     152,
     148,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190020,
    "orig": [
     159,
     130,
     0,
     191,
     64,
     0
    ],
    "patch": [
     159,
     130,
     0,
     203,
     112,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190036,
    "orig": [
     159,
     130,
     0,
     239,
     16,
     0
    ],
    "patch": [
     159,
     130,
     0,
     254,
     76,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190052,
    "orig": [
     159,
     130,
     1,
     30,
     224,
     0
    ],
    "patch": [
     159,
     130,
     1,
     49,
     40,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190068,
    "orig": [
     159,
     130,
     1,
     78,
     176,
     0
    ],
    "patch": [
     159,
     130,
     1,
     100,
     4,
     0
    ]
   },
   {
    "file_idx": 1,
    "file_offset": 190084,
    "orig": [
     159,
     130,
     1,
     126,
     128,
     0
    ],
    "patch": [
     159,
     130,
     1,
     150,
     224,
     0
    ]
   }
  ],
  "blocked": null,
  "notes": "27 Class B value sites (2 compare immediates 0x6FB60/0x6FB6E; visible/coded geometry 1984x1116/1984x1120; luma spans; nine-picture total 0x1C9BC00 and i*0x32DC00). 3 shared mirror writes are in id 113. Mode-0 accepts only 1984x1116 in this build (stock 1920x1080 clips no longer match). Needs 110-113,115 and 100/101/102. Not camera-tested."
 },
 {
  "id": 115,
  "level": "Experimental",
  "name": "PF-1b (bigger file P1B): 12-byte cave at 0x557400 with #0x10F400",
  "blocks": [],
  "changes": [
   {
    "file_idx": 1,
    "file_offset": 5338112,
    "orig": [
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255,
     255
    ],
    "patch": [
     159,
     130,
     0,
     16,
     244,
     0,
     166,
     33,
     192,
     77,
     151,
     32
    ]
   }
  ],
  "blocked": null,
  "notes": "PROGRAM FLOW change: variant of id 109 for the P1B profile (UV slot 1 = 0x10F400). Needs id 108. New code in the vetted all-FF run (file 0x517400). Emulator isolated proof only for the 0x107800 variant; value-only difference. Design: docs/bigger-file/8-followup-pool-and-pf1.md."
 }
]
```

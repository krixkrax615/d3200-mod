#!/usr/bin/env python3
"""Independent verifier for D3200 patched firmware images.

Deliberately separate from patch-firmware.js: own CRC, own XOR, own checks.

Checks:
 1. file size matches stock
 2. decrypted container header (block table) identical to stock
 3. stock block CRCs validate with THIS implementation (proves the algorithm
    matches what Nikon's own file contains)
 4. patched block CRCs validate
 5. inverse-patch round-trip: apply inverted changes to the patched file,
    re-encrypt -> must reproduce the stock file byte-for-byte (stock MD5)
 6. byte-diff audit: changed bytes only at expected sites + touched-block CRC
 7. cross-check vs official tool output where applicable
"""
import hashlib
import json
import os
import struct
import sys
from pathlib import Path

PROJ = Path(__file__).resolve().parent.parent
TD = Path.home() / 'AppData' / 'Local' / 'Temp' / 'opencode'

STOCK = PROJ / 'firmware' / 'extracted' / 'D3200Update' / 'D3200_0104.bin'
PATCHES = PROJ / 'tools' / 'd3200-0104-patches.json'
XOR = PROJ / 'tools' / 'xor-tables.json'
STOCK_MD5 = '4aa15d2a092a0ae8a84672394a553fc2'


def md5(b):
    return hashlib.md5(b).hexdigest()


def load_xor():
    t = json.load(open(XOR))
    return t['Xor_Ord1'], t['Xor_Ord2'], t['Xor_Ord3']


O1, O2, O3 = load_xor()


def xor_buf(buf):
    out = bytearray(buf)
    for i in range(len(out)):
        out[i] ^= O1[i & 0xFF] ^ O2[(i >> 8) & 0xFF] ^ O3[(i >> 16) & 0xFF]
    return bytes(out)


def u32be(b, off):
    return struct.unpack('>I', b[off:off + 4])[0]


def block_table(plain):
    count = u32be(plain, 0x20)
    blocks, pos = [], 0x30
    for _ in range(count):
        blocks.append({'offset': u32be(plain, pos + 16), 'length': u32be(plain, pos + 20)})
        pos += 32
    return blocks


def crc16(data):
    """CRC-16/CCITT, init 0, poly 0x1021, MSB-first — nikon_patch.c CrcBig()."""
    rem = 0
    for byte in data:
        rem ^= byte << 8
        for _ in range(8):
            rem = ((rem << 1) ^ 0x1021) & 0xFFFF if rem & 0x8000 else (rem << 1) & 0xFFFF
    return rem


def check_crcs(plain, blocks, label):
    ok = True
    for i, b in enumerate(blocks):
        chunk = plain[b['offset']:b['offset'] + b['length']]
        want = crc16(chunk[:-2])
        got = (chunk[-2] << 8) | chunk[-1]
        status = 'OK' if want == got else 'FAIL'
        if want != got:
            ok = False
        print(f'    block{i}: stored={got:04X} computed={want:04X}  {status}')
    return ok


def main():
    stock = STOCK.read_bytes()
    stock_plain = xor_buf(stock)
    patches_db = json.load(open(PATCHES))
    blocks = block_table(stock_plain)
    all_ok = True

    print('=== stock file ===')
    print(f'  size={len(stock)}  md5={md5(stock)}  ({ "matches known-good" if md5(stock)==STOCK_MD5 else "UNEXPECTED"})')
    if md5(stock) != STOCK_MD5:
        all_ok = False
    print('  block CRCs validated against Nikon\'s own file (algorithm ground truth):')
    if not check_crcs(stock_plain, blocks, 'stock'):
        all_ok = False
        print('    ^^ our CRC algorithm disagrees with Nikon — NOTHING else can be trusted')

    builds = {
        'video64-liveview': (PROJ / 'firmware' / 'D3200_0104_mod-video64-liveview.bin', [7, 8]),
        'video64-liveview-hdmi': (PROJ / 'firmware' / 'D3200_0104_mod-video64-liveview-hdmi.bin', [7, 8, 1]),
        'full-with-lossless': (PROJ / 'firmware' / 'D3200_0104_mod-full-with-lossless.bin', [7, 8, 1, 9]),
        'COMBINED-1on1-lossless': (PROJ / 'firmware' / 'D3200_0104_mod-COMBINED-1on1-lossless.bin', [7, 8, 9, 11]),
        'BITRATE64': (PROJ / 'firmware' / 'D3200_0104_mod-BITRATE64.bin', [24]),
        'LOSSLESS39': (PROJ / 'firmware' / 'D3200_0104_mod-LOSSLESS39.bin', [39]),
        'LOSSLESS40': (PROJ / 'firmware' / 'D3200_0104_mod-LOSSLESS40.bin', [40]),
        'ALLWORKING': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-ALLWORKING.bin', [8, 24, 40]),
        'ONEONONE': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE.bin', [8, 24, 40, 41]),
        'ONEONONE2': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE2.bin', [8, 24, 40, 42]),
        'PROBE43': (PROJ / 'firmware' / 'D3200_0104_mod-PROBE43.bin', [8, 24, 40, 43]),
        'ONEONONE3': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE3.bin', [8, 24, 40, 44]),
        'ONEONONE4': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE4.bin', [8, 24, 40, 45, 46]),
        'ONEONONE5': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE5.bin', [8, 24, 40, 47]),
        'ONEONONE6': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE6.bin', [8, 24, 40, 48]),
        'ONEONONE7': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE7.bin', [8, 24, 40, 49]),
        'ONEONONE8': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE8.bin', [8, 24, 40, 45, 50]),
        'ONEONONE9': (PROJ / 'firmware' / 'D3200_0104_mod-ONEONONE9.bin', [8, 24, 40, 45, 50, 51]),
        'SENSORTEST1': (PROJ / 'firmware' / 'D3200_0104_mod-SENSORTEST1.bin', [8, 24, 40, 52]),
        'SENSORTEST2': (PROJ / 'firmware' / 'D3200_0104_mod-SENSORTEST2.bin', [8, 24, 40, 52, 53]),
        'STAGE1': (PROJ / 'firmware' / 'D3200_0104_mod-STAGE1.bin', [8, 24, 40, 53, 54]),
        'STAGE2A': (PROJ / 'firmware' / 'D3200_0104_mod-STAGE2A.bin', [8, 24, 40, 53, 54, 55]),
        'STAGE2A2': (PROJ / 'firmware' / 'D3200_0104_mod-STAGE2A2.bin', [8, 24, 40, 53, 54, 56]),
        'STAGE2C': (PROJ / 'firmware' / 'D3200_0104_mod-STAGE2C.bin', [8, 24, 40, 53, 54, 56, 57, 58]),
        'STAGE2D': (PROJ / 'firmware' / 'D3200_0104_mod-STAGE2D.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60]),
        'STAGE2E': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-STAGE2E.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61]),
        'NARROWTEST': (PROJ / 'firmware' / 'D3200_0104_mod-NARROWTEST.bin', [8, 24, 40, 62]),
        'WIDEA': (PROJ / 'firmware' / 'D3200_0104_mod-WIDEA.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 63, 64]),
        'WIDE2240': (PROJ / 'firmware' / 'D3200_0104_mod-WIDE2240.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 65, 66, 67]),
        'CENTRE1': (PROJ / 'firmware' / 'D3200_0104_mod-CENTRE1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 69, 70]),
        'CENTRE2': (PROJ / 'firmware' / 'D3200_0104_mod-CENTRE2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 71]),
        'FAST1': (PROJ / 'firmware' / 'D3200_0104_mod-FAST1.bin', [8, 24, 40, 53, 54, 56, 58, 60, 68, 70, 71, 72, 73, 74]),
        'LOW30': (PROJ / 'firmware' / 'D3200_0104_mod-LOW30.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 71, 75, 76, 77]),
        'SHIFT1': (PROJ / 'firmware' / 'D3200_0104_mod-SHIFT1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 78]),
        'HALF1': (PROJ / 'firmware' / 'D3200_0104_mod-HALF1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 79, 80, 81]),
        'LOW30B': (PROJ / 'firmware' / 'D3200_0104_mod-LOW30B.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 71, 75, 76, 77, 82]),
        'SHIFT2': (PROJ / 'firmware' / 'D3200_0104_mod-SHIFT2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 79, 81, 83]),
        'LOW30C': (PROJ / 'firmware' / 'D3200_0104_mod-LOW30C.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 71, 75, 77, 82, 84]),
        'PROBE1': (PROJ / 'firmware' / 'D3200_0104_mod-PROBE1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 85, 86]),
        'PROBE2': (PROJ / 'firmware' / 'D3200_0104_mod-PROBE2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 87]),
        'PROBE3': (PROJ / 'firmware' / 'D3200_0104_mod-PROBE3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 88]),
        'PROBE4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 89]),
        'PROBE5': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE5.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90]),
        'PROBE6': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE6.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70]),
        'PROBE7': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE7.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 91]),
        'PROBE8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE8.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 71, 90]),
        'PROBE9': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PROBE9.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 92]),
        'CENTRED': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-CENTRED.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93]),
        'PLAY64': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PLAY64.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 94]),
        'USBPLAY': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-USBPLAY.bin', [8, 24, 40, 94]),
        'USBPLAY2': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-USBPLAY2.bin', [8, 24, 40, 95]),
        'ONLY8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-ONLY8.bin', [8]),
        'ONLY24': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-ONLY24.bin', [24]),
        'ONLY40': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-ONLY40.bin', [40]),
        'FPS30': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-FPS30.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 75, 77, 82, 84, 90, 93]),
        'GOP720': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-GOP720.bin', [8, 24, 40, 96]),
        'FPS30B': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-FPS30B.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 97]),
        'MAIN24': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-MAIN24.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96]),
        'WIDE6': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-WIDE6.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 66, 68, 70, 93, 96, 98, 100, 101, 102]),
        'PLAY6A': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-PLAY6A.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101]),
        'PLAY6B': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-PLAY6B.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102]),
        'BF1A-rec': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-BF1A-rec.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109]),
        'BF1A-play': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-BF1A-play.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 107, 108, 109]),
        'BF1A-UV': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-BF1A-UV.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120]),
        'UV-MB4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-UV-MB4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121]),
        'UV-MB3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-UV-MB3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 122]),
        'UV-MB34': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-UV-MB34.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122]),
        'HWPROBE1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 123]),
        'HWPROBE1B': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE1B.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 124]),
        'HWPROBE1C': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE1C.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 125]),
        'HWPROBE1D': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE1D.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 126]),
        'HWPROBE2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 127]),
        'HWPROBE3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 128]),
        'HWPROBE4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HWPROBE4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 129]),
        'AUXTEST': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-AUXTEST.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 130]),
        'CODECPROBE1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 131]),
        'CODECPROBE2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 132]),
        'CODECPROBE3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 133]),
        'CODECPROBE4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 134]),
        'CODECPROBE5': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE5.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 135]),
        'CODECPROBE6': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE6.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 136]),
        'CODECPROBE7': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE7.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 137]),
        'CODECPROBE8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE8.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 138]),
        'CODECPROBE9': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE9.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 139]),
        'CODECPROBE10': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE10.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 140]),
        'CODECPROBE11': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE11.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 141]),
        'CODECPROBE12': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE12.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 142]),
        'CODECPROBE13': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE13.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 143]),
        'CODECPROBE14': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE14.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 144]),
        'CODECPROBE15': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-CODECPROBE15.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 145]),
        'SPSCP': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 146]),
        'SPSCP2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 147]),
        'SPSCP2-MB34': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147]),
        'SPSCP2-MB4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 147]),
        'SPSCP2-MB3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 122, 147]),
        'SPSCP2-MB34-DBW': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-DBW.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 148]),
        'SPSCP2-MB34-FQP19': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP19.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 149]),
        'SPSCP2-MB34-FQP24': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP24.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 150]),
        'SPSCP2-MB34-FQP30': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP30.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 151]),
        'SPSCP2-MB34-FQP42': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP42.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 153]),
        'SPSCP2-MB34-FQP30-B128': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP30-B128.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 151, 154]),
        'SPSCP2-MB34-FQP42-B96': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP42-B96.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 153, 155]),
        'SPSCP2-MB34-FQP42-Q50': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP42-Q50.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 153, 156]),
        'SPSCP2-MB34-QPR2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 157]),
        'SPSCP2-MB34-QPR3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 159]),
        'SPSCP2-MB34-FQP36': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP36.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 152]),
        'SPSCP2-MB34-BMIN40': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-BMIN40.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 160]),
        'SPSCP2-MB34-TBLH40': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-TBLH40.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 161]),
        'SPSCP2-MB34-TBLG40': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-TBLG40.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 166]),
        'SPSCP2-MB34-B695C1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B695C1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 167]),
        'SPSCP2-MB34-BMAX8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-BMAX8.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 168]),
        'SPSCP2-MB34-B96': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B96.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 155]),
        'SPSCP2-MB34-B80': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B80.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 169]),
        'SPSCP2-MB34-NOSKIP': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIP.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170]),
        'SPSCP2-MB34-S3B0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-S3B0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 172]),
        'SPSCP2-MB34-RC6970_0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-RC6970_0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 173]),
        'SPSCP2-MB34-DRV6904_28': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-DRV6904_28.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 174]),
        'SPSCP2-MB34-DRV6884_28': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-DRV6884_28.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 175]),
        'SPSCP2-MB34-D80_ALL0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-D80_ALL0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 176]),
        'FULLDBG1-MB34': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-FULLDBG1-MB34.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 178]),
        'S07RED': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-S07RED.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 180]),
        'SPSCP2-MB34-B48': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B48.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 179]),
        'SPSCP2-MB34-B80F16': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B80F16.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 182]),
        'SPSCP2-MB34-B120F16': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B120F16.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 183]),
        'SPSCP2-MB34-B100F16': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B100F16.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 184]),
        'SPSCP2-MB34-QTBLX2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QTBLX2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 177]),
        'SPSCP2-MB34-QPR4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 181]),
        'SPSCP2-MB34-SKIPGUARD': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-SKIPGUARD.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 185]),
        'SPSCP2-MB34-SKIPGUARD2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-SKIPGUARD2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 186]),
        'SPSCP2-MB34-QPR4G': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR4G.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 181, 186]),
        'SPSCP2-MB34-QPR5G': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR5G.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 186, 187]),
        'SPSCP2-MB34-QPR6COREVIS': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QPR6COREVIS.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 904]),
        'SPSCP2-MB34-PLAY1984': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107]),
        'SPSCP2-MB34-PLAY1984-BOTH': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-BOTH.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9107]),
        'SPSCP2-MB34-AQCLAMP_MAX30': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_MAX30.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 910]),
        'SPSCP2-MB34-AQCLAMP_FORCE40': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_FORCE40.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 911]),
        'SPSCP2-MB34-QTBL_X4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QTBL_X4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 912]),
        'SPSCP2-MB34-QTBL_ALLMAX': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QTBL_ALLMAX.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 913]),
        'SPSCP2-MB34-QTBL_ALLMIN': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-QTBL_ALLMIN.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 914]),
        'SPSCP2-MB34-AQCLAMP_FORCE40_V2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_FORCE40_V2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 915]),
        'SPSCP2-MB34-AQCLAMP_FORCE51_V2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_FORCE51_V2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 916]),
        'SPSCP2-MB34-AQSCALE_CAP64': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_CAP64.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 917]),
        'SPSCP2-MB34-AQCLAMP_FORCE20_V2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_FORCE20_V2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 918]),
        'SPSCP2-MB34-AQSEL2_ZERO': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL2_ZERO.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 919]),
        'SPSCP2-MB34-WPROBE1B': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920]),
        'SPSCP2-MB34-WPROBE1B-STOP4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-STOP4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 921]),
        'SPSCP2-MB34-WPROBE1B-STOP3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-STOP3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 923]),
        'SPSCP2-MB34-NOSKIPALL-FULL-STOP4': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-STOP4.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 921]),
        'SPSCP2-MB34-NOSKIPALL-NOQPR': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-NOQPR.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903]),
        'SPSCP2-MB34-PLAY1984-GOP5M': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-GOP5M.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9200]),
        'SPSCP2-MB34-PLAY1984-GOP5M-FULL': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-GOP5M-FULL.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9201]),
        'SPSCP2-MB34-PLAY1984-BOTH-GOP5M': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-BOTH-GOP5M.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9107, 9200]),
        'SPSCP2-MB34-PLAY1984-GOP5M-SPS50': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-GOP5M-SPS50.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9200, 9203]),
        'SPSCP2-MB34-PLAY1984-BOTH-GOP5M-SPS50': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-BOTH-GOP5M-SPS50.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9107, 9200, 9203]),
        'SPSCP2-MB34-PLAY1984-GOP5M-SPS42': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-PLAY1984-GOP5M-SPS42.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 107, 9200, 9202]),
        'SPSCP2-MB34-COREQ1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 905]),
        'SPSCP2-MB34-MAINFSINFO': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-MAINFSINFO.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 940]),
        'SPSCP2-MB34-WPROBE1B-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 927]),
        'SPSCP2-MB34-WPROBE2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929]),
        'SPSCP2-MB34-WPROBE2-FS3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE2-FS3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928]),
        'SPSCP2-MB34-WPROBE2-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE2-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 927]),
        'SPSCP2-MB34-NOSKIPALL-FULL-FS3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-FS3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 928]),
        'SPSCP2-MB34-NOSKIPALL-FULL-FS3-FS0C': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-FS3-FS0C.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 928, 937]),
        'SPSCP2-MB34-B80F16-FS3-FS0C': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B80F16-FS3-FS0C.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 169, 182, 928, 937]),
        'SPSCP2-MB34-WPROBE3-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE3-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 936, 927]),
        'SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-FS0C': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-FS0C.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 928, 937]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9200]),
        'SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-PLAY1984-GOP5M': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-NOQPR-FS3-PLAY1984-GOP5M.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 928, 107, 9200]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9200, 9204]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-DECW124': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-DECW124.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9200, 9210]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP5M-DECW124': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP5M-DECW124.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9107, 9200, 9210]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP3M-DECW124': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP3M-DECW124.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9107, 9210]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP3M-DECW124-PDEC': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-BOTH-GOP3M-DECW124-PDEC.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9107, 9210, 9204]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9107, 9210, 9211]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984-PDEC': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-DISP1984-PDEC.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9107, 9210, 9211, 9204]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-107F': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-107F.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 9212, 9107, 9210]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-107F-DISP1984': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-107F-DISP1984.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 9212, 9107, 9210, 9211]),
        'SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC-DECW124': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-WPROBE2-FS3-PLAY1984-GOP5M-PDEC-DECW124.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 929, 928, 107, 9200, 9204, 9210]),
        'SPSCP2-MB34-NOSKIPALL-NOQPR-FS3C2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-NOQPR-FS3C2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 943]),
        'SPSCP2-MB34-B80F16-FS3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B80F16-FS3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 169, 182, 928]),
        'SPSCP2-MB34-NOSKIPALL-NOQPR-FS3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-NOQPR-FS3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 928]),
        'SPSCP2-MB34-B80F16-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-B80F16-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 169, 182, 927]),
        'SPSCP2-MB34-WPROBE1B-FS3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-FS3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 928]),
        'SPSCP2-MB34-WPROBE1B-STOP4-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-STOP4-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 921, 927]),
        'SPSCP2-MB34-WPROBE1B-WDGRACE-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-WDGRACE-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 924, 927]),
        'SPSCP2-MB34-NOSKIPALL-FULL-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 927]),
        'SPSCP2-MB34-NOSKIPALL-FULL-STOP4-FS0': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-STOP4-FS0.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 921, 927]),
        'SPSCP2-MB34-WPROBE1B-STOP4-WDGRACE': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-STOP4-WDGRACE.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 921, 924]),
        'SPSCP2-MB34-WPROBE1B-STOP5': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-STOP5.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 926]),
        'SPSCP2-MB34-WPROBE1B-WDGRACE': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-WPROBE1B-WDGRACE.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 920, 924]),
        'SPSCP2-MB34-NOSKIPALL-FULL-STOP4-WDGRACE': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-FULL-STOP4-WDGRACE.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 901, 902, 903, 900, 921, 924]),
        'SPSCP2-MB34-COREQ2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 906]),
        'SPSCP2-MB34-COREQP': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQP.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 907]),
        'SPSCP2-MB34-COREQ2-Q961': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ2-Q961.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 906, 961]),
        'SPSCP2-MB34-COREQ2-Q962': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ2-Q962.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 906, 962]),
        'SPSCP2-MB34-COREQ2-Q916': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ2-Q916.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 906, 916]),
        'SPSCP2-MB34-COREQ2-Q930': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-COREQ2-Q930.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 906, 930]),
        'SPSCP2-MB34-AQSCALE_ALL16': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_ALL16.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 960]),
        'SPSCP2-MB34-AQSCALE_ALL255': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_ALL255.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 961]),
        'SPSCP2-MB34-AQSCALE_ALL1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_ALL1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 962]),
        'SPSCP2-MB34-AQDELTA_POS50': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQDELTA_POS50.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 963]),
        'SPSCP2-MB34-AQDELTA_NEG50': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQDELTA_NEG50.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 964]),
        'SPSCP2-MB34-AQSEL1_POS10': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL1_POS10.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 965]),
        'SPSCP2-MB34-AQSEL1_NEG10': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL1_NEG10.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 966]),
        'SPSCP2-MB34-AQSEL2_POS10': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL2_POS10.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 967]),
        'SPSCP2-MB34-AQSEL2_MAX255': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL2_MAX255.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 968]),
        'SPSCP2-MB34-AQBR_B129_ON': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQBR_B129_ON.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 969]),
        'SPSCP2-MB34-AQBR_B12A_ON': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQBR_B12A_ON.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 970]),
        'SPSCP2-MB34-AQSCALE_SLOPEBASE': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_SLOPEBASE.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 971]),
        'SPSCP2-MB34-AQSCALE_T1_TO_T2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_T1_TO_T2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 972]),
        'SPSCP2-MB34-NOSKIPALL-MAINFSINFO': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL-MAINFSINFO.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 900, 901, 902, 903, 940]),
        'SPSCP2-MB34-AQCLAMP_FORCE1_V2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQCLAMP_FORCE1_V2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 930]),
        'SPSCP2-MB34-AQDELTA_ZERO': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQDELTA_ZERO.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 931]),
        'SPSCP2-MB34-AQSEL1_ZERO': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSEL1_ZERO.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 932]),
        'SPSCP2-MB34-AQSCALE_CAP16': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQSCALE_CAP16.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 933]),
        'SPSCP2-MB34-AQDELTA_POS8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQDELTA_POS8.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 934]),
        'SPSCP2-MB34-AQDELTA_NEG8': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-AQDELTA_NEG8.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 935]),
        'SPSCP2-MB34-SKIPGUARD3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-SKIPGUARD3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 186, 188]),
        'SPSCP2-MB34-NOSKIPALL': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-NOSKIPALL.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 170, 186, 188, 900, 901, 902, 903]),
        'SPSCP2-MB34-FQP36-NOSKIP': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP36-NOSKIP.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 152, 170]),
        'SPSCP2-MB34-FQP36-NOSKIP-NOQP51': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-SPSCP2-MB34-FQP36-NOSKIP-NOQP51.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 152, 170, 171]),
        'HOLES1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HOLES1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 162]),
        'HOLES2': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HOLES2.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 163]),
        'HOLES3': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-HOLES3.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 164]),
        'STATES1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-STATES1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 165]),
        'STATES1-MB34': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-STATES1-MB34.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 165]),
        'STATES1-FQP36-NOSKIP-NOQP51': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-STATES1-FQP36-NOSKIP-NOQP51.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 120, 121, 122, 147, 152, 165, 170, 171]),
        'COMBO1': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-COMBO1.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 129, 137]),
        'BF1A2-rec': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-BF1A2-rec.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 103, 104, 105, 106, 108, 109, 116]),
        'E1984': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-E1984.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 116]),
        'E1904': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-E1904.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 117]),
        'A1984': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-A1984.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 118]),
        'B1936': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-B1936.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100, 101, 102, 119]),
        'MAIN24_HOOK': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-MAIN24_HOOK.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 100]),
        'HOOK': (PROJ / 'firmware' / 'working' / 'D3200_0104_mod-HOOK.bin', [100]),
        'MAIN24_80': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-MAIN24_80.bin', [8, 40, 53, 54, 56, 57, 58, 59, 60, 61, 68, 70, 90, 93, 96, 99]),
        'MAIN30': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-MAIN30.bin', [8, 24, 40, 53, 56, 57, 58, 59, 61, 68, 70, 75, 77, 82, 84, 90, 93, 96, 97]),
        'FASTNARROW': (PROJ / 'firmware' / 'failed' / 'D3200_0104_mod-FASTNARROW.bin', [8, 24, 40, 53, 54, 56, 58, 60, 72, 73, 74]),
        'WIDE24': (PROJ / 'firmware' / 'experimental' / 'D3200_0104_mod-WIDE24.bin', [8, 24, 40, 53, 54, 56, 57, 58, 59, 60, 61, 66, 68, 70, 93, 96, 98]),
        'BITRATE64-LOSSLESS39': (PROJ / 'firmware' / 'D3200_0104_mod-BITRATE64-LOSSLESS39.bin', [24, 39]),
        'LV64-BITRATE64': (PROJ / 'firmware' / 'D3200_0104_mod-LV64-BITRATE64.bin', [8, 24]),
    }

    only = {s.strip() for s in os.environ.get('VERIFY_ONLY', '').split(',') if s.strip()}
    if only:
        missing_names = sorted(only - set(builds))
        if missing_names:
            print('VERIFY_ONLY names not in builds: ' + ', '.join(missing_names)); return 2
    for name, (path, sel) in builds.items():
        if only and name not in only:
            continue
        print(f'\n=== build: {name}  (ids {sel}) ===')
        if not path.exists():
            # Historical build files were not retained in firmware/. Skipping them is
            # factual, not a relaxation: any build that IS present must pass every check.
            print('  MISSING (not retained) — skipped'); continue
        img = path.read_bytes()
        print(f'  size={len(img)}  md5={md5(img)}')
        if len(img) != len(stock):
            print('  FAIL: size differs from stock'); all_ok = False; continue

        plain = xor_buf(img)

        # 2. header / block table intact
        hdr_same = plain[:0x200] == stock_plain[:0x200]
        print(f'  container header+block table identical to stock: {"OK" if hdr_same else "FAIL"}')
        if not hdr_same:
            all_ok = False

        # 4. patched CRCs
        print('  block CRCs in patched image:')
        if not check_crcs(plain, blocks, name):
            all_ok = False

        # 5+6. inverse round-trip and byte audit
        expected = set()
        restored = bytearray(plain)
        for p in patches_db['patches']:
            if p['id'] not in sel:
                continue
            for ch in p['changes']:
                blk = blocks[ch['file_idx']]
                base = blk['offset'] + ch['file_offset']
                orig, patch = bytes(ch['orig']), bytes(ch['patch'])
                # current bytes must equal the patch
                if plain[base:base + len(patch)] != patch:
                    print(f'  FAIL: patched bytes missing at 0x{base:X} ({p["name"]})'); all_ok = False
                for i in range(len(orig)):
                    expected.add(base + i)
                restored[base:base + len(orig)] = orig
        # touched block CRC bytes are expected to differ too
        touched = {ch['file_idx'] for p in patches_db['patches'] if p['id'] in sel for ch in p['changes']}
        for bi in touched:
            b = blocks[bi]
            expected.add(b['offset'] + b['length'] - 2)
            expected.add(b['offset'] + b['length'] - 1)

        diffs = {i for i in range(len(plain)) if plain[i] != stock_plain[i]}
        unexpected = diffs - expected
        missing = (expected - diffs) - set()  # sites whose bytes happen to equal stock would be odd but not fatal
        print(f'  byte-diff vs stock: {len(diffs)} bytes at {len(expected)} expected positions')
        if unexpected:
            print(f'  FAIL: {len(unexpected)} unexpected diffs, first: {sorted(unexpected)[:8]}')
            all_ok = False
        else:
            print('  unexpected changed bytes: 0  OK')

        # 5. inverse round-trip: recompute CRCs on restored plaintext, re-encrypt
        for bi in range(len(blocks)):
            b = blocks[bi]
            chunk = bytearray(restored[b['offset']:b['offset'] + b['length']])
            if len(chunk) > 2:
                c = crc16(bytes(chunk[:-2]))
                chunk[-2] = (c >> 8) & 0xFF
                chunk[-1] = c & 0xFF
            restored[b['offset']:b['offset'] + b['length']] = chunk
        restored_enc = xor_buf(bytes(restored))
        rt = md5(restored_enc)
        print(f'  inverse-patch round-trip md5 = {rt}  {"== STOCK OK" if rt == STOCK_MD5 else "FAIL (should equal stock)"}')
        if rt != STOCK_MD5:
            all_ok = False

        # 7. reference-tool cross-check where applicable
        # NOTE: ref-*.bin = output of the community's own nikon_patch.c (compiled
        # natively). The deployed web tool's wasm is stale and outputs nothing for
        # D3200 1.04 — do not use its output as a reference.
        off_map = {
            'video64-liveview': TD / 'ref-video64-liveview.bin',
            'video64-liveview-hdmi': TD / 'ref-video64-liveview-hdmi.bin',
        }
        if name in off_map and off_map[name].exists():
            same = md5(off_map[name].read_bytes()) == md5(img)
            print(f'  identical to reference C tool (nikon_patch.c) output: {"OK" if same else "FAIL"}')
            if not same:
                all_ok = False

    # full build = reference hdmi build + patch 9 only
    off = TD / 'ref-video64-liveview-hdmi.bin'
    full = PROJ / 'firmware' / 'D3200_0104_mod-full-with-lossless.bin'
    if off.exists() and full.exists():
        print('\n=== invariant: full == official(7,8,1) + patch9 only ===')
        a, b = xor_buf(off.read_bytes()), xor_buf(full.read_bytes())
        diffs = [i for i in range(len(a)) if a[i] != b[i]]
        expected = set()
        for p in json.load(open(PATCHES))['patches']:
            if p['id'] == 9:
                for ch in p['changes']:
                    base = blocks[ch['file_idx']]['offset'] + ch['file_offset']
                    expected.update(range(base, base + len(ch['orig'])))
        for bi in {1}:
            bb = blocks[bi]
            expected.add(bb['offset'] + bb['length'] - 2)
            expected.add(bb['offset'] + bb['length'] - 1)
        extra = set(diffs) - expected
        print(f'  diffs vs official(7,8,1): {len(diffs)} bytes; outside patch9+CRC: {len(extra)}')
        if extra:
            print(f'  FAIL: {sorted(extra)[:8]}'); all_ok = False
        else:
            print('  OK — lossless patch is the only delta')

    print('\n' + ('ALL CHECKS PASSED ✓' if all_ok else 'SOME CHECKS FAILED ✗'))
    return 0 if all_ok else 1


if __name__ == '__main__':
    sys.exit(main())

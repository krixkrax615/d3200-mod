"""Check a built update file before it goes on a card, and write its recovery image.

usage: python tools/preflash.py firmware/experimental/D3200_0104_mod-NAME.bin (or working/, failed/)

Refuses unless the recovery hook (patch 100) is intact, the block checksum is right and
the start-up areas outside the hook are stock. It does not prove that a build works.
"""
import binascii
import hashlib
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
STOCK = ROOT / 'firmware' / 'extracted' / 'D3200Update' / 'D3200_0104.bin'
BLOCK1, LENGTH, BASE = 0xC0072, 0xC80000, 0x40000
HOOK_AT, VECTOR_AT = 0xD5C00 - BASE, 0xDFFFC - BASE
# offsets in the main program that must stay stock (memory addresses, end exclusive)
PROTECTED = [(0x40000, 0x40E00, 'start-up code'),
             (0xD4A38, 0xD5C00, 'space below the hook'),
             (0xD5C2C, 0xDFFFC, 'space above the hook and the vector table')]


def decode(path):
    tables = json.loads((ROOT / 'tools' / 'xor-tables.json').read_text())
    a, b, c = (tables[k] for k in ('Xor_Ord1', 'Xor_Ord2', 'Xor_Ord3'))
    return bytes(v ^ a[i & 255] ^ b[(i >> 8) & 255] ^ c[(i >> 16) & 255]
                 for i, v in enumerate(path.read_bytes()))


def main(argv):
    if len(argv) != 2:
        print(__doc__)
        return 2
    build = pathlib.Path(argv[1])
    stock, new = decode(STOCK), decode(build)
    patches = json.loads((ROOT / 'tools' / 'd3200-0104-patches.json').read_text(encoding='utf-8'))['patches']
    hook = bytes(next(p for p in patches if p['id'] == 100)['changes'][0]['patch'])
    problems = []
    if len(new) != len(stock):
        problems.append('wrong file size')
    else:
        if new[:BLOCK1] != stock[:BLOCK1]:
            problems.append('header or block0 differs from stock')
        block, old = new[BLOCK1:BLOCK1 + LENGTH], stock[BLOCK1:BLOCK1 + LENGTH]
        if binascii.crc_hqx(block[:-2], 0) != int.from_bytes(block[-2:], 'big'):
            problems.append('main program checksum is wrong')
        if block[HOOK_AT:HOOK_AT + len(hook)] != hook:
            problems.append('recovery hook missing or changed (add patch 100)')
        if block[VECTOR_AT:VECTOR_AT + 4] != (0xD5C00).to_bytes(4, 'big'):
            problems.append('start address does not point at the hook')
        for start, end, name in PROTECTED:
            if block[start - BASE:end - BASE] != old[start - BASE:end - BASE]:
                problems.append(f'changes in protected area: {name} (0x{start:X}-0x{end - 1:X})')
    if problems:
        print('DO NOT PUT THIS ON A CARD:')
        for p in problems:
            print('  -', p)
        return 1
    out = ROOT / 'firmware' / 'recovery' / (build.stem.replace('D3200_0104_mod-', '') + '-main-program.bin')
    out.parent.mkdir(exist_ok=True)
    out.write_bytes(block)
    print('OK: hook intact, checksum right, protected areas stock')
    print('update file  ', hashlib.md5(build.read_bytes()).hexdigest())
    print('recovery image', out.relative_to(ROOT), hashlib.md5(block).hexdigest())
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))

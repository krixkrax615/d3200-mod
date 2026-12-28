#!/usr/bin/env node
/*
 * Nikon D3200 firmware patcher — reimplementation of nikon_patch.c
 * (simeonpilgrim/nikon-firmware-tools, Nikon-Patch-JS/src/nikon_patch)
 *
 * Pipeline (identical to patch_firmare() in nikon_patch.c):
 *   1. MD5-identify the official firmware file
 *   2. XOR-decrypt the whole container (patch_type 0 = "modern file")
 *   3. Parse the block table at 0x20 (big-endian u32s)
 *   4. Verify original bytes at every selected patch site (abort on mismatch)
 *   5. Apply patched bytes
 *   6. Recompute CRC-16/CCITT of each block, stored big-endian at len-2..len-1
 *   7. XOR-encrypt again
 *
 * Usage:
 *   node patch-firmware.js <input.bin> <output.bin> --select 7,8,1
 *   node patch-firmware.js --list
 */
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const TOOLS = __dirname;
const xorTables = JSON.parse(fs.readFileSync(path.join(TOOLS, 'xor-tables.json'), 'utf8'));
const patchDb = JSON.parse(fs.readFileSync(path.join(TOOLS, 'd3200-0104-patches.json'), 'utf8'));

const EXPECTED_MD5 = patchDb.md5 || '4aa15d2a092a0ae8a84672394a553fc2';
const MAX_BLOCKS = 10;

const { Xor_Ord1, Xor_Ord2, Xor_Ord3 } = xorTables;

function xorBuffer(buf) {
  for (let i = 0; i < buf.length; i++) {
    buf[i] ^= Xor_Ord1[i & 0xff] ^ Xor_Ord2[(i >> 8) & 0xff] ^ Xor_Ord3[(i >> 16) & 0xff];
  }
}

function readU32BE(buf, off) {
  return (buf[off] << 24) >>> 0 | (buf[off + 1] << 16) | (buf[off + 2] << 8) | buf[off + 3];
}

function loadBlocksOffsets(buf) {
  const blocks = [];
  const count = readU32BE(buf, 0x20);
  if (count > MAX_BLOCKS) throw new Error('block count ' + count + ' exceeds MAX_BLOCKS');
  let pos = 0x30;
  if (buf.length <= count * 32 + pos) throw new Error('file too small for block table');
  for (let c = 0; c < count; c++) {
    blocks.push({ offset: readU32BE(buf, pos + 16), length: readU32BE(buf, pos + 20) });
    pos += 32;
  }
  return blocks;
}

function crcBig(data, len) {
  let rem = 0x0000;
  for (let i = 0; i < len; i++) {
    rem = (rem ^ (data[i] << 8)) & 0xffff;
    for (let j = 0; j < 8; j++) {
      rem = (rem & 0x8000) !== 0 ? ((rem << 1) ^ 0x1021) & 0xffff : (rem << 1) & 0xffff;
    }
  }
  return rem;
}

function correctCrcs(buf, blocks) {
  const fixed = [];
  for (const b of blocks) {
    if (b.length > 2) {
      const sum = crcBig(buf.subarray(b.offset, b.offset + b.length), b.length - 2);
      buf[b.offset + b.length - 2] = (sum >> 8) & 0xff;
      buf[b.offset + b.length - 1] = sum & 0xff;
      fixed.push({ offset: b.offset, length: b.length, crc: sum.toString(16).padStart(4, '0') });
    }
  }
  return fixed;
}

function hex(bytes) {
  return bytes.map((b) => b.toString(16).padStart(2, '0')).join(' ');
}

function siteRange(blocks, ch) {
  const base = blocks[ch.file_idx].offset + ch.file_offset;
  return [base, base + ch.orig.length];
}

function main() {
  const args = process.argv.slice(2);
  if (args.includes('--list') || args.length === 0) {
    console.log('D3200 firmware ' + patchDb.version + ' — available patches:');
    for (const p of patchDb.patches) {
      console.log('  id=' + p.id + '  [' + p.level + ']  ' + p.name + '  (' + p.changes.length + ' changes)');
    }
    console.log('\nOnly ONE of ids 3-7 (bitrate) may be selected at a time.');
    process.exit(0);
  }

  const inputPath = args[0];
  const outputPath = args[1];
  const selArg = args.indexOf('--select');
  if (!outputPath || selArg < 0) {
    console.error('usage: node patch-firmware.js <input.bin> <output.bin> --select 7,8[,1]');
    process.exit(2);
  }
  const selected = args[selArg + 1].split(',').map((s) => parseInt(s.trim(), 10));
  const bitrateIds = [3, 4, 5, 6, 7];
  const chosenBitrates = selected.filter((id) => bitrateIds.includes(id));
  if (chosenBitrates.length > 1) {
    console.error('ERROR: select at most one bitrate patch (ids 3-7), got: ' + chosenBitrates.join(','));
    process.exit(2);
  }

  console.log('=== Nikon D3200 firmware patcher ===');
  console.log('input:  ' + inputPath);
  console.log('output: ' + outputPath);
  console.log('select: ' + selected.join(', ') + '  (' + selected.length + ' patch sets)');

  const input = fs.readFileSync(inputPath);
  const md5 = crypto.createHash('md5').update(input).digest('hex');
  console.log('input size: ' + input.length + '  md5: ' + md5);
  if (md5 !== EXPECTED_MD5) {
    console.error('ERROR: MD5 mismatch — expected ' + EXPECTED_MD5);
    console.error('This does not look like the official D3200 1.04 firmware file. Aborting.');
    process.exit(1);
  }
  console.log('MD5 matches known-good official D3200 1.04 firmware ✓');

  // --- pipeline identical to patch_firmare() ---
  const out = Buffer.from(input); // memcpy
  xorBuffer(out); // decrypt
  const blocks = loadBlocksOffsets(out);
  console.log('blocks: ' + blocks.map((b) => 'off=0x' + b.offset.toString(16) + ' len=' + b.length).join('  '));

  const chosen = patchDb.patches.filter((p) => selected.includes(p.id));
  if (chosen.length !== selected.length) {
    console.error('ERROR: unknown patch id in selection');
    process.exit(1);
  }
  const blocked = chosen.filter((p) => p.blocked === true);
  if (blocked.length) {
    console.error('ERROR: blocked patch id(s): ' + blocked.map((p) => p.id).join(', '));
    for (const p of blocked) console.error('  ' + p.name);
    console.error('These patches violate the mandatory brick-safety rules and cannot be built.');
    process.exit(2);
  }

  // CheckPatches — verify original bytes before touching anything
  console.log('\n--- verifying original bytes at all patch sites ---');
  for (const p of chosen) {
    for (const ch of p.changes) {
      const [start] = siteRange(blocks, ch);
      for (let b = 0; b < ch.orig.length; b++) {
        if (out[start + b] !== ch.orig[b]) {
          console.error('MISMATCH at 0x' + (start + b).toString(16) + ' (patch "' + p.name + '")');
          console.error('  expected: ' + hex(ch.orig));
          console.error('  found:    ' + hex([...out.subarray(start, start + ch.orig.length)]));
          console.error('ABORT: this firmware file is not the expected build. No changes written.');
          process.exit(1);
        }
      }
    }
    console.log('  ✓ ' + p.name + ' (' + p.changes.length + ' sites verified)');
  }
  console.log('all ' + chosen.reduce((n, p) => n + p.changes.length, 0) + ' patch sites verified ✓');

  // ApplyPatches
  console.log('\n--- applying patches ---');
  let totalBytes = 0;
  for (const p of chosen) {
    for (const ch of p.changes) {
      const [start] = siteRange(blocks, ch);
      for (let b = 0; b < ch.patch.length; b++) {
        out[start + b] = ch.patch[b];
        totalBytes++;
      }
    }
    console.log('  ✓ ' + p.name);
  }
  console.log('patched ' + totalBytes + ' bytes');

  // CorrectCrcs
  const fixed = correctCrcs(out, blocks);
  console.log('CRCs recomputed for ' + fixed.length + ' blocks: ' + fixed.map((f) => f.crc).join(' '));

  xorBuffer(out); // re-encrypt

  // --- independent verification of the output ---
  console.log('\n--- verifying output file ---');
  const check = Buffer.from(out);
  xorBuffer(check); // decrypt copy
  let ok = true;
  for (const p of chosen) {
    for (const ch of p.changes) {
      const [start] = siteRange(blocks, ch);
      for (let b = 0; b < ch.patch.length; b++) {
        if (check[start + b] !== ch.patch[b]) {
          console.error('  ✗ patched bytes not present for "' + p.name + '" at 0x' + (start + b).toString(16));
          ok = false;
        }
      }
    }
  }
  for (const b of blocks) {
    const sum = crcBig(check.subarray(b.offset, b.offset + b.length), b.length - 2);
    const stored = (check[b.offset + b.length - 2] << 8) | check[b.offset + b.length - 1];
    if (sum !== stored) {
      console.error('  ✗ CRC mismatch in block at 0x' + b.offset.toString(16));
      ok = false;
    }
  }
  // byte-diff vs original plaintext
  const origPlain = Buffer.from(input);
  xorBuffer(origPlain);
  const diffs = [];
  for (let i = 0; i < check.length; i++) {
    if (check[i] !== origPlain[i]) diffs.push(i);
  }
  const expected = [];
  for (const p of chosen) {
    for (const ch of p.changes) {
      const [s, e] = siteRange(blocks, ch);
      for (let i = s; i < e; i++) expected.push(i);
      // CRC bytes of the block this change touches
      const blk = blocks[ch.file_idx];
      expected.push(blk.offset + blk.length - 2, blk.offset + blk.length - 1);
    }
  }
  const unexpected = diffs.filter((i) => !expected.includes(i));
  console.log('  changed bytes vs stock: ' + diffs.length);
  console.log('  unexpected changed bytes: ' + unexpected.length + (unexpected.length === 0 ? ' ✓' : ' ✗'));
  if (unexpected.length) {
    console.error('  unexpected offsets: ' + unexpected.slice(0, 10).map((i) => '0x' + i.toString(16)).join(' '));
    ok = false;
  }

  if (!ok) {
    console.error('\nVERIFICATION FAILED — output file NOT written.');
    process.exit(1);
  }

  // --- recovery hook guard: the same rules as tools/preflash.py ---
  if (args.includes('--no-hook')) {
    console.log('\nWARNING: --no-hook. A file built this way REMOVES the recovery route. Do not flash it.');
  } else {
    const main = blocks[1];
    const at = (mem) => main.offset + mem - 0x40000;
    const hook = patchDb.patches.find((p) => p.id === 100).changes[0].patch;
    const problems = [];
    if (!hook.every((v, i) => check[at(0xd5c00) + i] === v)) problems.push('recovery hook missing or changed (add patch 100)');
    if (readU32BE(check, at(0xdfffc)) !== 0xd5c00) problems.push('start address does not point at the hook');
    for (const [s, e, name] of [[0x40000, 0x40e00, 'start-up code'], [0xd4a38, 0xd5c00, 'space below the hook'],
      [0xd5c2c, 0xdfffc, 'space above the hook and vector table'], [0xe0000, 0x100000, 'resident loader area']]) {
      if (!check.subarray(at(s), at(e)).equals(origPlain.subarray(at(s), at(e)))) problems.push('changes in protected area: ' + name);
    }
    if (problems.length) {
      console.error('\nREFUSED, output file NOT written:');
      for (const p of problems) console.error('  - ' + p);
      process.exit(1);
    }
    console.log('  recovery hook intact, protected areas stock ✓');
  }

  fs.writeFileSync(outputPath, out);
  const outMd5 = crypto.createHash('md5').update(out).digest('hex');
  console.log('\nVERIFICATION PASSED ✓');
  console.log('wrote: ' + outputPath);
  console.log('size:  ' + out.length + '  md5: ' + outMd5);
  console.log('\nPatches applied:');
  for (const p of chosen) console.log('  - [' + p.level + '] ' + p.name);
  console.log('\nNext: copy this file to the SD card as "D3200_0104.bin" (root folder),');
  console.log('formatted in the camera. Then: Menu → Setup → Firmware version → Update.');
}

main();

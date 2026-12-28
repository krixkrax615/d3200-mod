import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * PatchCompareProof: STOCK vs patch id 94 vs patch id 95 (plus an optional
 * ids 8/24/40 control build) in the emulator. Patch bytes are taken from the
 * read-only patch DB and applied IN MEMORY ONLY, after loadFile(). No patched
 * image is ever written, nothing is flashed, no USB/SD/git.
 *
 *   java PatchCompareProof <image> [patchDb]
 *
 * Runs, for each build:
 *   1. the real memory-layout routine 0x6E464/0x6E468 (slot table 0x9D290288,
 *      built by 0x6E96A), with a dynamic record of every 0x6E96A write;
 *   2. the three limit compares 0x70C82, 0x70F56, 0x71172 and the fourth
 *      0x70B2A, with a synthetic collected-stream size (PlayProof pattern);
 *   3. the codec window setup 0x888A0, both branches, dumping
 *      0x50014158/5C and 0x50014958/5C;
 *   4. a DecodeLoopProof-style decode_cc 0x71A18 run with a modelled kernel
 *      and modelled codec (fresh emulator instance, same in-memory build).
 */
public class PatchCompareProof {
    static final int BASE = 0x40000, SP0 = 0x9D390000, STOP = 0x9D380020;
    static final int S = 0x9D290288;             // slot table
    static final int R1 = 0x84000000, R2 = 0x88000000;  // modelled region bases (PlayProof)
    static final int REGION = 0x4000000;         // 64 MB reservation (0x6E446 / 0x743D0)
    static final int SLOT_END = 0x130;
    static final int OBJ = 0x9D381000;           // synthetic reader object
    static final int FRAME = 0x9D382800;         // synthetic stack frame for 0x888A0
    static final int FRAME4 = 0x9D382C00;        // synthetic stack frame for 0x70B20
    static final int RING_PTR = 0x9D313628, REC_PTR = 0x9D31364C;
    static final int RING = 0x9D313800, REC = 0x9D313900, DESC = 0x9D290998;
    static final int WAIT_HELPER = 0x24D452;

    static DebuggableMemory mem;
    static FrCPUState cpu;
    static FrEmulator emu;
    static String image, dbPath;
    static Map<Integer, List<Site>> db = new HashMap<>();
    static int threshold4 = -1, r11At4 = -1;

    /** One patch-DB change: mem address = file_offset + 0x40000 (file_idx 1). */
    static class Site {
        int id, fileIdx, off, mem;
        byte[] orig, patch;
    }

    static class Build {
        String name;
        int[] ids;
        Build(String n, int... i) { name = n; ids = i; }
    }

    /** One entry into the firmware's real slot filler 0x6E96A. */
    static class SW {
        int r5, r4, r7, r6, stored;
    }
    static List<SW> writes = new ArrayList<>();

    public static void main(String[] a) throws Exception {
        image = a.length > 0 ? a[0] : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        dbPath = a.length > 1 ? a[1] : System.getProperty("user.home")+"/Projects/d3200-mod/tools/d3200-0104-patches.json";
        loadDb(dbPath);
        System.out.println("[INPUT] image=" + image);
        System.out.println("[INPUT] patchDb=" + dbPath + " (read-only)");
        System.out.println("[INPUT] mem = file offset + 0x40000, big-endian, file_idx=1");
        for (int id : new int[]{8, 24, 40, 94, 95})
            System.out.printf("[DB] id %d : %d changes%n", id, db.get(id).size());

        Build[] builds = {
            new Build("STOCK"),
            new Build("ID94", 94),
            new Build("ID95", 95),
            new Build("ID95+CTRL", 95, 8, 24, 40)
        };
        for (Build b : builds) {
            System.out.println();
            System.out.println("######## BUILD " + b.name + " ########");
            setup(b, false);
            runLayout(b.name);
            runChecks(b.name);
            runCodecWindow(b.name);
            runDecodeLoop(b.name, b);
        }
        System.out.println();
        System.out.println("[END] all patch application was in DebuggableMemory after loadFile; no file written");
    }

    // ---------------------------------------------------------------- patch DB

    static void loadDb(String path) throws Exception {
        String txt = new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
        for (int id : new int[]{8, 24, 40, 94, 95}) {
            Matcher m = Pattern.compile("\"id\"\\s*:\\s*" + id + "\\s*,").matcher(txt);
            if (!m.find()) throw new RuntimeException("patch id " + id + " not found in DB");
            int cs = txt.indexOf("\"changes\"", m.end());
            if (cs < 0) throw new RuntimeException("no changes for id " + id);
            int lb = txt.indexOf('[', cs);
            int depth = 0, rb = -1;
            for (int i = lb; i < txt.length(); i++) {
                char c = txt.charAt(i);
                if (c == '[') depth++;
                else if (c == ']' && --depth == 0) { rb = i; break; }
            }
            if (rb < 0) throw new RuntimeException("unterminated changes for id " + id);
            String arr = txt.substring(lb + 1, rb);
            Pattern pc = Pattern.compile(
                "\\{\\s*\"file_idx\"\\s*:\\s*(\\d+)\\s*,\\s*\"file_offset\"\\s*:\\s*(\\d+)\\s*," +
                "\\s*\"orig\"\\s*:\\s*\\[([^\\]]*)\\]\\s*,\\s*\"patch\"\\s*:\\s*\\[([^\\]]*)\\]\\s*\\}");
            Matcher cm = pc.matcher(arr);
            List<Site> sites = new ArrayList<>();
            while (cm.find()) {
                Site s = new Site();
                s.id = id;
                s.fileIdx = Integer.parseInt(cm.group(1));
                s.off = Integer.parseInt(cm.group(2));
                s.orig = parseBytes(cm.group(3));
                s.patch = parseBytes(cm.group(4));
                if (s.fileIdx != 1 || s.orig.length != s.patch.length)
                    throw new RuntimeException("unexpected change shape at id " + id + " off " + s.off);
                s.mem = s.off + BASE;
                sites.add(s);
            }
            db.put(id, sites);
        }
    }

    static byte[] parseBytes(String list) {
        String[] p = list.trim().split(",");
        byte[] b = new byte[p.length];
        for (int i = 0; i < p.length; i++) b[i] = (byte) Integer.parseInt(p[i].trim());
        return b;
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02X", x & 0xFF));
        return sb.toString();
    }

    static int word(byte[] b) {
        int v = 0;
        for (byte x : b) v = (v << 8) | (x & 0xFF);
        return v;
    }

    /** Apply patch bytes in emulator memory only; verify orig before, patch after. */
    static int applySites(Build b) {
        int n = 0;
        for (int id : b.ids) {
            for (Site s : db.get(id)) {
                int before, after;
                if (s.patch.length == 4) {
                    before = mem.load32(s.mem);
                    if (before != word(s.orig))
                        throw new RuntimeException(String.format("orig mismatch id %d mem %06X: %08X != %08X",
                            id, s.mem, before, word(s.orig)));
                    mem.store32(s.mem, word(s.patch));
                    after = mem.load32(s.mem);
                    if (after != word(s.patch))
                        throw new RuntimeException(String.format("patch verify failed id %d mem %06X", id, s.mem));
                } else if (s.patch.length == 2) {
                    before = mem.loadUnsigned16(s.mem);
                    if (before != word(s.orig))
                        throw new RuntimeException(String.format("orig mismatch id %d mem %06X: %04X != %04X",
                            id, s.mem, before, word(s.orig)));
                    mem.store16(s.mem, word(s.patch));
                    after = mem.loadUnsigned16(s.mem);
                    if (after != word(s.patch))
                        throw new RuntimeException(String.format("patch verify failed id %d mem %06X", id, s.mem));
                } else throw new RuntimeException("unhandled length " + s.patch.length);
                System.out.printf("[PATCH] %-9s id=%-2d mem=0x%06X off=0x%06X len=%d orig=%s patched=%s before=%s after=%s verified=OK%n",
                    b.name, id, s.mem, s.off, s.patch.length, hex(s.orig), hex(s.patch),
                    s.patch.length == 4 ? String.format("%08X", before) : String.format("%04X", before),
                    s.patch.length == 4 ? String.format("%08X", after) : String.format("%04X", after));
                n++;
            }
        }
        System.out.printf("[PATCH] %s : %d sites applied in memory and verified (no file written)%n", b.name, n);
        if (n == 0) System.out.println("[PATCH] " + b.name + " : STOCK image, no patch sites applied");
        return n;
    }

    // ------------------------------------------------------------------- setup

    static void setup(Build b, boolean forDecode) throws Exception {
        mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), BASE, false);
        cpu = new FrCPUState(STOP);
        Platform plat = new Platform(new MasterClock());
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        // union of PlayProof and DecodeLoopProof mappings
        int[][] maps = {
            {0x9D1E0000, 0x10000}, {0x9D240000, 0x10000}, {0x9D260000, 0x10000},
            {0x9D280000, 0x10000}, {0x9D290000, 0x10000}, {0x9D2F0000, 0x10000},
            {0x9D310000, 0x10000}, {0x9D320000, 0x10000}, {0x9D380000, 0x20000},
            {0x9D970000, 0x80000}, {0x68000000, 0x10000}, {0x00D40000, 0x40000},
            {0x50000000, 0x10000}, {0x50010000, 0x10000}
        };
        for (int[] r : maps) mem.map(r[0], r[1], true, true, true);
        for (int i = 0; i < 0x40000; i += 4) mem.store32(0xD40000 + i, 0xFFFFFFFF);

        if (forDecode) {
            int[] zero = {0x9D240000, 0x9D260000, 0x9D280000, 0x9D290000,
                          0x9D2F0000, 0x9D310000, 0x9D320000};
            for (int bb : zero)
                for (int i = 0; i < 0x10000; i += 4) mem.store32(bb + i, 0);
        }

        // modelled region bases, as in PlayProof
        mem.store32(0x9D31EEDC, R1);
        mem.store32(0x9D31EED8, R2);

        applySites(b);
    }

    static void breaks(int... addrs) {
        emu.clearBreakConditions();
        for (int a : addrs) emu.addBreakCondition(new BreakPointCondition(a, null));
    }

    static boolean runTo(String what, int pc, int stop, int limit) {
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        cpu.setPc(pc);
        breaks(stop);
        try {
            for (int i = 0; i < limit; i++) if (emu.onClockTick() != null) return cpu.getPc() == stop;
        } catch (Throwable t) {
            throw new RuntimeException(what + " " + t + String.format(" pc=%X", cpu.getPc()), t);
        }
        throw new RuntimeException(what + String.format(": no stop, pc=%X", cpu.getPc()));
    }

    // --------------------------------------------- 1. layout 0x6E464 / 0x6E96A

    static void runLayout(String build) {
        writes.clear();
        System.out.println();
        System.out.println("[SECTION] 1 LAYOUT 0x6E464/0x6E468 build=" + build);
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        cpu.setPc(0x6E464);
        breaks(STOP);
        boolean stopped = false;
        try {
            for (int i = 0; i < 3000000; i++) {
                if (cpu.getPc() == 0x6E96A) {
                    SW w = new SW();
                    w.r5 = cpu.getReg(5);
                    w.r4 = cpu.getReg(4);
                    w.r7 = cpu.getReg(7);
                    w.r6 = cpu.getReg(6);
                    writes.add(w);
                }
                if (emu.onClockTick() != null) { stopped = true; break; }
            }
        } catch (Throwable t) {
            throw new RuntimeException("layout " + t + String.format(" pc=%X", cpu.getPc()), t);
        }
        if (!stopped) throw new RuntimeException("layout: no STOP, pc=" + Integer.toHexString(cpu.getPc()));

        String[] names = {"file buffer", "work", "area 0x08", "area 0x0C", "area 0x10",
            "group buffer 0", "group buffer 1", "group buffer 2", "group buffer 3",
            "area 0x24", "area 0x28"};
        System.out.println("[SLOTS] off  name                 absolute  R1-relative  R2-relative  size-from-next  (relative columns are two's-complement hex)");
        for (int off = 0; off <= SLOT_END; off += 4) {
            int v = mem.load32(S + off);
            int next = mem.load32(S + off + 4);
            String nm = (off / 4 < names.length) ? names[off / 4] : "";
            System.out.printf("[SLOTS] %03X  %-20s %08X  %08X     %08X     %08X%n",
                off, nm, v, v - R1, v - R2, next - v);
        }
        System.out.printf("[LAYOUT] region1 used [9D31EED4] = %08X = %.3f MB of %.1f MB%n",
            mem.load32(0x9D31EED4), mem.load32(0x9D31EED4) / 1048576.0, REGION / 1048576.0);
        System.out.printf("[LAYOUT] region2 used [9D31EED0] = %08X = %.3f MB of %.1f MB%n",
            mem.load32(0x9D31EED0), mem.load32(0x9D31EED0) / 1048576.0, REGION / 1048576.0);
        System.out.printf("[LAYOUT] [9D290280]=%08X [9D290284]=%08X [9D2902BC]=%08X%n",
            mem.load32(0x9D290280), mem.load32(0x9D290284), mem.load32(0x9D2902BC));
        System.out.printf("[LAYOUT] display check [S+124]-[S+10C] = %08X (limit 0xE00000)%n",
            mem.load32(S + 0x124) - mem.load32(S + 0x10C));
        System.out.printf("[LAYOUT] region1 check 0x6E902: %b  region2 check 0x6E922: %b  display check 0x6E93C: %b%n",
            mem.load32(0x9D31EED4) <= REGION, mem.load32(0x9D31EED0) <= REGION,
            mem.load32(S + 0x124) - mem.load32(S + 0x10C) <= 0xE00000);

        int alignChanges = 0, overlaps = 0, outOfRange = 0, badStore = 0;
        for (SW w : writes) {
            w.stored = mem.load32(w.r5);
            int aligned = w.r4;
            if (w.r6 == 1 && (w.r4 & 0x3FF) != 0) aligned = (w.r4 & ~0x3FF) + 0x400;
            if (w.stored != aligned) badStore++;
            if (aligned != w.r4) alignChanges++;
            long base = ((long) ((w.r4 >= R2) ? R2 : R1)) & 0xFFFFFFFFL;
            long end = (w.stored & 0xFFFFFFFFL) + (w.r7 & 0xFFFFFFFFL);
            if (end > base + REGION) outOfRange++;
        }
        for (int i = 0; i + 1 < writes.size(); i++) {
            SW a = writes.get(i), b = writes.get(i + 1);
            if ((a.r4 >= R2) != (b.r4 >= R2)) continue;   // region base switch
            if (a.r7 == 0) continue;                       // zero-size marker, reserves nothing
            long end = (a.stored & 0xFFFFFFFFL) + (a.r7 & 0xFFFFFFFFL);
            if ((b.stored & 0xFFFFFFFFL) < end) overlaps++;
        }
        System.out.printf("[6E96A] calls=%d stored=aligned(%d bad) alignment_roundups=%d consecutive_overlaps=%d cursor_regions_out_of_64MB=%d%n",
            writes.size(), badStore, alignChanges, overlaps, outOfRange);
        System.out.println("[6E96A] call# slot-off  entry_R4   size_R7   align_R6  stored(=slot value)");
        for (int i = 0; i < writes.size(); i++) {
            SW w = writes.get(i);
            System.out.printf("[6E96A] %3d     %03X      %08X  %08X  %d         %08X%n",
                i, w.r5 - S, w.r4, w.r7, w.r6, w.stored);
        }
        // Derived display picture slots are sub-allocations of the block at [S+0x60].
        int blk = mem.load32(S + 0x60);
        int[][] groups = {{0x64, 0x84, 0x2FD000}, {0x88, 0xA8, 0x154000}, {0xAC, 0xF8, 0x70800}};
        for (int[] g : groups) {
            int last = mem.load32(S + g[1]);
            long end = (last & 0xFFFFFFFFL) + g[2];
            long blkEnd = (blk & 0xFFFFFFFFL) + 0x1AE5000L;
            System.out.printf("[LAYOUT] derived group S+%03X..S+%03X stride=%08X last=%08X last+stride=%08X inside [S+60]+0x1AE5000 (%08X): %b%n",
                g[0], g[1], g[2], last, end, blkEnd, end <= blkEnd);
        }
        // all slot addresses must be inside one of the two 64 MB regions
        int slotOutOfRange = 0;
        for (int off = 0; off <= SLOT_END; off += 4) {
            int v = mem.load32(S + off);
            if (v != 0 && !(v >= R1 && v < R1 + REGION) && !(v >= R2 && v < R2 + REGION)) slotOutOfRange++;
        }
        System.out.printf("[LAYOUT] slot addresses outside both 64 MB regions: %d%n", slotOutOfRange);
    }

    // -------------------------------------------------------------- 2. checks

    /** PlayProof ok(): synthetic collected stream size in [obj+8]. */
    static boolean ok(int pc, int reg, int size, int pass, int fail) {
        mem.store32(OBJ + 8, size);
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(reg, OBJ);
        cpu.setPc(pc);
        breaks(pass, fail);
        try {
            for (int i = 0; i < 100; i++) if (emu.onClockTick() != null) return cpu.getPc() == pass;
        } catch (Throwable t) { throw new RuntimeException(t); }
        throw new RuntimeException("no stop in ok()");
    }

    /** Run the real 0x70A30 prologue up to 0x70AD6 to obtain the 4th check's threshold. */
    static void runThreshold4() {
        for (int i = 0; i < 4; i++) mem.store32(DESC + i * 0x3E0, 0);
        mem.store32(0x9D291B70, 0);
        mem.store32(0x9D291B78, 0);
        mem.store32(0x9D2902BC, 0);
        for (int a = SP0 - 0x40; a <= SP0 + 0x40; a += 4) mem.store32(a, 0);
        runTo("check4 prologue", 0x70A30, 0x70AD6, 100000);
        int fp = cpu.getReg(14);
        threshold4 = mem.load32(fp - 0xC);
        r11At4 = cpu.getReg(11);
    }

    /** 4th check at 0x70B20 (error site 0x70B2A), threshold from real prologue. */
    static boolean ok4(int size) {
        mem.store32(OBJ + 8, size);
        mem.store32(FRAME4 - 0xC, threshold4);
        cpu.setReg(14, FRAME4);
        cpu.setReg(9, OBJ);
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setPc(0x70B20);
        breaks(0x70B52, 0x70B2A);
        try {
            for (int i = 0; i < 100; i++) if (emu.onClockTick() != null) return cpu.getPc() == 0x70B52;
        } catch (Throwable t) { throw new RuntimeException(t); }
        throw new RuntimeException("no stop in ok4()");
    }

    static void runChecks(String build) {
        System.out.println();
        System.out.println("[SECTION] 2 LIMIT CHECKS build=" + build);
        runThreshold4();
        System.out.printf("[CHECK4] real prologue 0x70A30->0x70AD6: capacity immediate [0x70ACA]=%08X  R11=%d  threshold [R14-0xC]=%08X (%d)%n",
            mem.load32(0x70ACA), r11At4, threshold4, threshold4);
        System.out.printf("[LIMITS] patched compares: [0x70C84]=%08X [0x70F58]=%08X [0x71174]=%08X%n",
            mem.load32(0x70C84), mem.load32(0x70F58), mem.load32(0x71174));
        System.out.println("[CHECKS] size       0x70C82  0x70F56  0x71172  0x70B2A (T=pass,F=fail)");
        int[] sizes = {1519088, 0x300000, 4514107, 0x4C0000, 0x4C0001,
                       0x600000, 0x600001, 0x980000, 0x980001};
        for (int z : sizes) {
            boolean c1 = ok(0x70C7E, 9, z, 0x70CB4, 0x70C8C);
            boolean c2 = ok(0x70F52, 8, z, 0x70F88, 0x70F60);
            boolean c3 = ok(0x7116E, 8, z, 0x711A4, 0x7117C);
            boolean c4 = ok4(z);
            System.out.printf("[CHECKS] %-10d %-8s %-8s %-8s %-8s%n",
                z, tf(c1), tf(c2), tf(c3), tf(c4));
        }
        // getter 0x71550 returns the four group buffers from the slot table
        boolean getter = true;
        for (int i = 0; i < 4; i++) {
            cpu.setReg(4, i);
            runTo("getter", 0x71550, STOP, 100000);
            if (cpu.getReg(4) != mem.load32(S + 0x14 + 4 * i)) getter = false;
        }
        System.out.println("[GETTER] 0x71550 returns the four group buffers: " + getter);
    }

    static String tf(boolean b) { return b ? "T" : "F"; }

    // -------------------------------------------------- 3. codec window 0x888A0

    static void runCodecWindow(String build) {
        System.out.println();
        System.out.println("[SECTION] 3 CODEC WINDOW 0x888A0 build=" + build);
        int base = mem.load32(S + 0x14);   // group buffer 0, the modelled stream base
        mem.store32(0x9D325EF0, base);
        System.out.printf("[WINDOW] modelled base [0x9D325EF0] = [S+0x14] = %08X ; mask 0x3FFFFFFF -> %08X%n",
            base, base & 0x3FFFFFFF);
        System.out.printf("[WINDOW] immediates [0x888C0]=%08X [0x888E2]=%08X%n",
            mem.load32(0x888C0), mem.load32(0x888E2));
        long span = (mem.load32(S + 0x24) & 0xFFFFFFFFL) - (mem.load32(S + 0x14) & 0xFFFFFFFFL);
        long twice = 2L * (mem.load32(0x888C0) & 0xFFFFFFFFL);
        System.out.printf("[WINDOW] arithmetic only (unit of size register UNKNOWN): 4-buffer span [S+24]-[S+14]=%08X ; 2x size register=%08X ; span - 2x size = %+d%n",
            span, twice, span - twice);
        System.out.printf("[WINDOW] buffer2 [S+1C]-base=%08X buffer3 [S+20]-base=%08X buffer-end [S+24]-base=%08X%n",
            mem.load32(S + 0x1C) - base, mem.load32(S + 0x20) - base, mem.load32(S + 0x24) - base);
        int[] regs = {0x50014158, 0x5001415C, 0x50014958, 0x5001495C};
        for (int sel = 0; sel <= 1; sel++) {
            for (int r : regs) mem.store32(r, 0);
            mem.store32(FRAME + 0x24, sel);
            cpu.setReg(14, FRAME);
            cpu.setReg(FrCPUState.SP, SP0);
            cpu.setReg(FrCPUState.RP, STOP);
            cpu.setPc(0x888A0);
            breaks(0x888EE);
            boolean stopped = false;
            try {
                for (int i = 0; i < 100000; i++) if (emu.onClockTick() != null) { stopped = true; break; }
            } catch (Throwable t) {
                throw new RuntimeException("window " + t + " pc=" + Integer.toHexString(cpu.getPc()), t);
            }
            if (!stopped) { System.out.println("[WINDOW] sel=" + sel + " NO STOP pc=" + Integer.toHexString(cpu.getPc())); continue; }
            System.out.printf("[WINDOW] sel=[R14+0x24]=%d branch=%s 50014158=%08X 5001415C=%08X 50014958=%08X 5001495C=%08X%n",
                sel, sel == 0 ? "0x888AC playback" : "0x888CE recording",
                mem.load32(0x50014158), mem.load32(0x5001415C),
                mem.load32(0x50014958), mem.load32(0x5001495C));
        }
    }

    // ------------------------------------------------------- 4. decode_cc loop

    static int writeIdx, submitted, returned, drops;

    static void codecTick() {
        submitted++;
        int idx = writeIdx % 21;
        mem.store32(RING + idx * 4, idx);
        mem.store8(REC + idx * 0x60 + 4, 1);          // byte valid bit (LDUB at 0x89E7A)
        mem.store32(REC + idx * 0x60 + 0xC, submitted);
        writeIdx++;
        mem.store32(RING + 0x54, writeIdx % 21);
        returned++;
    }

    static void runDecodeLoop(String name, Build b) throws Exception {
        System.out.println();
        System.out.println("[SECTION] 4 DECODE LOOP build=" + name + " (fresh emulator, same in-memory build)");
        setup(b, true);
        int nops = 0;
        for (int a = BASE; a < BASE + 0x220000; a += 2)
            if ((mem.loadUnsigned16(a) & 0xFFFF) == 0x1F40) { mem.store16(a, 0x9FA0); nops++; }
        int[] stub = {0x9F80, 0x0000, 0x0000, 0x1440, 0xC004, 0x9720};
        for (int i = 0; i < stub.length; i++) mem.store16(WAIT_HELPER + i * 2, stub[i]);
        for (int f : new int[]{0x6AB34, 0x24D63C}) {
            mem.store16(f, 0xC004);
            mem.store16(f + 2, 0x9720);
        }
        mem.store32(RING_PTR, RING);
        mem.store32(REC_PTR, REC);
        mem.store32(RING + 0x54, 0);
        mem.store32(RING + 0x60, 0);
        for (int i = 0; i < 4; i++) mem.store32(DESC + i * 0x3E0, 0);
        writeIdx = submitted = returned = drops = 0;

        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);
        cpu.setPc(0x71A18);
        breaks(STOP);
        int steps = 60000;
        int[] watch = {0x71A40, 0x71AC4, 0x71AD6, 0x71ADA, 0x71AF2, 0x71AF6, 0x71B06,
                       0x71C2C, 0x6A81C, 0x893E2, 0x89E54, 0x71C0A, 0x7241C, 0x71C6E,
                       0x71B4C, 0x71BFC};
        Map<Integer, Integer> visits = new HashMap<>();
        String result = "";
        try {
            for (int i = 0; i < steps; i++) {
                int pc = cpu.getPc();
                if (pc == 0x71A40) codecTick();
                Object bc = emu.onClockTick();
                for (int w : watch) if (cpu.getPc() == w) visits.merge(w, 1, Integer::sum);
                if (bc != null) { result = String.format("STOP pc=0x%06X after %d", cpu.getPc(), i + 1); break; }
            }
            if (result.isEmpty()) result = String.format("LIMIT %d steps pc=0x%06X", steps, cpu.getPc());
        } catch (Throwable t) {
            result = String.format("EXC %s pc=0x%06X", t.getClass().getSimpleName(), cpu.getPc());
        }
        System.out.println("[NOP_INT] " + nops);
        System.out.println("[RUN] " + result);
        System.out.printf("[CODEC] mode=ALL loop-iterations=%d delivered=%d dropped=%d writeIdx=%d%n",
            submitted, returned, drops, writeIdx);
        System.out.print("[LOOP] visits:");
        for (int w : watch) System.out.printf(" 0x%06X=%d", w, visits.getOrDefault(w, 0));
        System.out.println();
        System.out.printf("[RING] readIdx=%d writeIdx=%d%n", mem.load32(RING + 0x60), mem.load32(RING + 0x54));
    }
}

import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;
import java.util.*;

/**
 * WideProof: runs the firmware's video picture chain for each video path (2..7).
 *   1. 0x52BD2 + 0x52EB8 set up the raw conversion (full picture + preview). Prints the engine registers.
 *   2. 0x2413A8 builds the recording resize job from that same picture object, for each recording size.
 *      Prints both jobs (brightness, colour) as handed to 0x1ACB48.
 *   3. 0x1A2258 turns each job into the resize hardware's registers (unit 0x400F0000). Prints ratios and output size.
 * Limits: locks, waits and kernel calls are skipped; the hardware is not emulated. The path number
 * and the recording size (0 = 1080p, 1 = 720p, 2 = 640x424) are seeded.
 *
 *   java WideProof <image>
 */
public class WideProof {
    static final int BASE = 0x40000, SP0 = 0x9D390000, STOP = 0x9D380020, OBJ = 0x9D3A0000, PIC = 0x8D000000;
    static final int[] SKIP = {0x1A087E, 0x1A090E, 0x1AD7B6, 0x1AD80C, 0x1AD874, 0x1B5068, 0x24D522, 0x24D452, 0x1ACB48, 0x1AD0D0,
            0x1A20E0, 0x1A3732, 0x1A2168, 0x1A364C, 0x1A366C, 0x1A368C, 0x1A36D4, 0x1A36AC};
    static final int RZ = 0x400F0000, JOB = 0x9D3B0000;
    static final int[] INTS = {0x52EAC, 0x241530, 0x24153C};
    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;

    static void run(int pc, StringBuilder jobs) throws Exception {
        cpu.setReg(FrCPUState.SP, SP0); cpu.setReg(FrCPUState.RP, STOP); cpu.setPc(pc);
        while (true) {
            emu.clearBreakConditions();
            for (int b : SKIP) emu.addBreakCondition(new BreakPointCondition(b, null));
            for (int b : INTS) emu.addBreakCondition(new BreakPointCondition(b, null));
            emu.addBreakCondition(new BreakPointCondition(STOP, null));
            int n = 0;
            while (emu.onClockTick() == null) if (++n > 500000) throw new RuntimeException(String.format("no stop pc=%X", cpu.getPc()));
            int at = cpu.getPc();
            if (at == STOP) return;
            boolean isInt = false;
            for (int b : INTS) if (b == at) isInt = true;
            if (isInt) { cpu.setPc(at + 2); continue; }
            if (at == 0x1ACB48 && jobs != null) {
                int fp = cpu.getReg(4) + 0x104;             // frame of 0x2413A8
                for (int o : new int[]{0xC0, 0x70}) for (int i = 0; i < 0x50; i += 4) mem.store32(JOB + (0xC0 - o) * 2 + i, mem.load32(fp - o - 4 + i));
                for (int o : new int[]{0xC0, 0x70}) jobs.append(String.format("%n    %s: source pitch %d, %d x %d at %08X -> pitch %d, %d x %d at %08X",
                    o == 0xC0 ? "brightness" : "colour    ", h(fp - o), h(fp - o + 2), h(fp - o + 4), mem.load32(fp - o + 8),
                    h(fp - o + 12), h(fp - o + 14), h(fp - o + 16), mem.load32(fp - o + 20)));
            }
            cpu.setPc(cpu.getReg(FrCPUState.RP));
        }
    }

    static int h(int a) { return mem.loadUnsigned16(a); }

    public static void main(String[] a) throws Exception {
        mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(a[0]), BASE, false);
        cpu = new FrCPUState(STOP);
        Platform plat = new Platform(new MasterClock());
        plat.setCpuState(cpu); plat.setMemory(mem);
        emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));
        for (int[] r : new int[][]{{0x9D1B0000, 0x10000}, {0x9D260000, 0x10000}, {0x9D300000, 0x30000}, {0x9D380000, 0x40000},
                {0x9DA00000, 0x10000}, {0x68000000, 0x10000}, {0x40010000, 0x10000}, {0x400E0000, 0x20000}})
            mem.map(r[0], r[1], true, true, true);
        for (int path = 2; path <= 7; path++) {
            for (int i = 0; i < 0x5100; i += 4) mem.store32(OBJ + i, 0);
            for (int i = 0; i < 0x200; i += 4) mem.store32(0x40010000 + i, 0);
            for (int i = 0; i < 0x80; i += 4) mem.store32(0x4001FF00 + i, 0);
            mem.store32(OBJ + 0x18, PIC);
            cpu.setReg(4, path); run(0x52BD2, null);
            cpu.setReg(4, path); cpu.setReg(5, OBJ); run(0x52EB8, null);
            System.out.printf("path %d: raw in %d x %d (start %d,%d of %d x %d), preview %d x %d, ratios %d/%d %d/%d%n", path,
                h(0x40010010), h(0x40010012), h(0x40010016), h(0x40010018), h(0x40010048), h(0x4001004A), h(0x40010024), h(0x40010026),
                h(0x4001014A), h(0x4001014C), h(0x4001014E), h(0x40010150));
            int w = h(OBJ + 0x2C), ht = h(OBJ + 0x2E), p = h(OBJ + 0x28);
            int c = mem.load32(OBJ + 0x20), end = c + p * ((h(0x40010012) + 1) / 2);
            System.out.printf("    picture %d x %d, line %d, engine line %d, colour at +%X, end +%d of %d %s%n", w, ht, p, h(0x4001FF1E), c, end, mem.load32(0x13A3BA), end <= mem.load32(0x13A3BA) ? "ok" : "TOO BIG");
            for (int size = 0; size < 3; size++) {
                StringBuilder sb = new StringBuilder("    recording size " + size + ":");
                mem.store32(0x9D305098, size);
                cpu.setReg(4, OBJ); cpu.setReg(5, 0x8E000000); cpu.setReg(6, 0x8E1FE000); cpu.setReg(7, 0);
                run(0x2413A8, sb);
                for (int k = 0; k < 2; k++) {
                    for (int i = 0; i < 0x80; i += 4) mem.store32(RZ + i, 0);
                    int job = JOB + k * 0xA0;
                    cpu.setReg(4, 1); cpu.setReg(5, job); run(0x1A2258, null);
                    int rx = h(RZ + 0x14), ry = h(RZ + 0x16), dw = h(RZ + 0x18), dh = h(RZ + 0x1A), sw = h(job + 6), sh = h(job + 8);
                    sb.append(String.format("%n    hardware %s: ratio %d/256 across, %d/256 down, out %d x %d, lines %d/%d, reads about %d x %d of %d x %d %s",
                        k == 0 ? "brightness" : "colour    ", rx, ry, dw, dh, h(RZ + 0x20), h(RZ + 0x22), dw * rx / 256, dh * ry / 256, sw, sh,
                        dw * rx / 256 <= sw && dh * ry / 256 <= sh ? "ok" : "READS TOO FAR"));
                }
                System.out.println(sb);
            }
            StringBuilder r = new StringBuilder("    regs");
            for (int i = 0; i < 0x200; i += 2) if (h(0x40010000 + i) != 0) r.append(String.format(" %X=%X", i, h(0x40010000 + i)));
            for (int i = 0; i < 0x80; i += 2) if (h(0x4001FF00 + i) != 0) r.append(String.format(" FF%02X=%X", i, h(0x4001FF00 + i)));
            System.out.println(r);
        }
    }
}

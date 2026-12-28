import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * SensorProof: runs the firmware's own code from the settings load to the sensor register list.
 *   1. 0x195D5A loads the settings block (flash 0xD40000/0xD60000 blank -> default copy;
 *      or flash holding a copy of the block -> stored copy). Stopped at 0x195E28.
 *   2. 0x1DACA2 turns the capture mode into a readout state; 0x124AE6 turns that into a code.
 *   3. 0x1259E2 builds the chip-1 page-1 list. Stopped at 0x125A32, just before the serial send.
 * Exposure codes with their own table: 0x70, 0x78, 0x88, 0x90, 0xA0, 0xA8.
 * Limits: 0x195D5A is a twin of the start-up loader 0x1977F8, which uses a copy queue the emulator
 * cannot run. The capture mode and frame-rate inputs are seeded. The serial port is not emulated.
 *
 *   java SensorProof <image> <default|stored> [stored-image]
 *   java SensorProof <image> <default|stored> <stored-image> sends    every message to both chips
 *     from 0x1259E2 (start), 0x125C32 and 0x126206 (mode change) and 0x1260C0 (update)
 */
public class SensorProof {
    static final int BASE = 0x40000, SP0 = 0x9D390000, STOP = 0x9D380020, BUF = 0x9D1E5808;
    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;

    static int u8(int a) { return mem.loadUnsigned8(a) & 0xFF; }
    static int rev(int b) { return Integer.reverse(b) >>> 24; }

    static void run(String what, int pc, int stop) {
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        cpu.setPc(pc);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(stop, null));
        try {
            for (int i = 0; i < 3000000; i++) if (emu.onClockTick() != null) return;
        } catch (Throwable t) { throw new RuntimeException(what + " " + t + String.format(" pc=%X", cpu.getPc()), t); }
        throw new RuntimeException(what + String.format(": no stop, pc=%X", cpu.getPc()));
    }

    static void sends() {
        int[][] codeOf = {{0, 6}, {4, 8}, {5, 9}};
        for (int fn : new int[]{0x1259E2, 0x125C32, 0x126206, 0x1260C0}) for (int list = 0; list < 3; list++) for (int[] m : codeOf) for (int rate = 0; rate < 5; rate++) {
            mem.store8(0x9D1E53E8, 0x80 | list << 1);
            mem.store8(0x9D1E53D1, m[1]);
            mem.store8(0x680060C8, rate);
            mem.store8(0x9D1E5400, m[1]);                // no defect-list upload
            mem.store16(0x68006048, Integer.getInteger("tv", 0xC0));   // exposure code, -Dtv=...
            mem.store8(0x680060CB, 0); mem.store8(0x680060CC, 1); mem.store16(0x68006046, 1);  // chip 2 update due
            for (int i = 0; i < 0x200; i += 4) mem.store32(BUF + i, 0);
            cpu.setReg(FrCPUState.SP, SP0); cpu.setReg(FrCPUState.RP, STOP); cpu.setPc(fn);
            StringBuilder sb = new StringBuilder(String.format("SEND fn=%X list=%d mode=%d rate=%d", fn, list, m[0], rate));
            while (true) {
                emu.clearBreakConditions();
                emu.addBreakCondition(new BreakPointCondition(0x19F326, null));
                for (int b : new int[]{0x126C7C, 0x19F498, 0x19F3E0}) emu.addBreakCondition(new BreakPointCondition(b, null));
                emu.addBreakCondition(new BreakPointCondition(STOP, null));
                int n = 0;
                try { while (emu.onClockTick() == null) if (++n > 300000) throw new RuntimeException("no stop"); }
                catch (Throwable t) { throw new RuntimeException(sb + String.format(" pc=%X", cpu.getPc()), t); }
                int pc = cpu.getPc();
                if (pc == STOP) break;
                if (pc == 0x19F326) {
                    sb.append(String.format(" | %02X:", cpu.getReg(4) & 0xFF));
                    for (int i = 0; i < cpu.getReg(6); i++) sb.append(String.format("%02X", u8(cpu.getReg(5) + i)));
                }
                if (pc == 0x19F498) {
                    sb.append(" | C2:");
                    for (int i = 0; i < cpu.getReg(5); i++) sb.append(String.format("%08X", mem.load32(cpu.getReg(4) + 4 * i)));
                }
                if (pc == 0x19F3E0) sb.append(String.format(" | C2:%08X", cpu.getReg(4)));
                cpu.setPc(cpu.getReg(FrCPUState.RP));       // skip the serial send / the trace call
            }
            System.out.println(sb);
        }
    }

    public static void main(String[] a) throws Exception {
        mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(a[0]), BASE, false);
        cpu = new FrCPUState(STOP);
        Platform plat = new Platform(new MasterClock());
        plat.setCpuState(cpu); plat.setMemory(mem);
        emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));
        for (int[] r : new int[][]{{0x9D1E0000, 0x10000}, {0x9D260000, 0x10000}, {0x9D310000, 0x10000}, {0x9D380000, 0x20000},
                {0x9D970000, 0x80000}, {0x68000000, 0x10000}, {0x00D40000, 0x40000}})
            mem.map(r[0], r[1], true, true, true);
        for (int i = 0; i < 0x40000; i += 4) mem.store32(0xD40000 + i, 0xFFFFFFFF);
        if (a[1].equals("stored")) {
            byte[] s = java.nio.file.Files.readAllBytes(new File(a[2]).toPath());
            for (int i = 0; i < 0x186F0; i++) mem.store8(0xD40000 + i, s[0x296C00 - BASE + i] & 0xFF);
        }
        run("load", 0x195D5A, 0x195E28);
        String src = "?";
        int block = mem.load32(0x9D9E4294);
        boolean same = true;
        for (int i = 0; i < 0x186F0; i += 2)
            if (mem.loadUnsigned16(block + i) != mem.loadUnsigned16(0x296C00 + i)) same = false;
        System.out.printf("%s flash=%s: block at %08X, equal to this image's default copy: %b%n", new File(a[0]).getName(), a[1], block, same);
        if (a.length > 3 && a[3].equals("sends")) { sends(); return; }
        for (int mode : new int[]{0, 4, 5, 6}) {
            cpu.setReg(4, mode);
            run("state", 0x1DACA2, 0x1DACD6);
            int state = cpu.getReg(4);
            mem.store8(0x68006012, state << 4);
            mem.store8(0x9D1E53E8, 0x82);              // live-view flag, settings list 1
            run("code", 0x124AE6, STOP);
            int code = cpu.getReg(4);
            mem.store8(0x9D1E53D1, code);
            run("list", 0x1259E2, 0x125A32);
            int len = cpu.getReg(6);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < len; i++) sb.append(String.format("%02X", u8(BUF + i)));
            // stream = first register address, then registers 1.. in order, all bit-reversed
            int r16 = rev(u8(BUF + 0x16)), r17 = rev(u8(BUF + 0x17)), r18 = rev(u8(BUF + 0x18));
            System.out.printf("  capture mode %d -> state %d -> code %d: first address %02X, %d bytes, row step %d, rows %d..%d%n    %s%n",
                    mode, state, code, rev(u8(BUF)), len, rev(u8(BUF + 0x10)), r16 | (r17 & 15) << 8, r17 >> 4 | r18 << 4, sb);
        }
    }
}

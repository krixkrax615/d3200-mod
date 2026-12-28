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
 * CaptureProof: runs the live capture setup 0x1DB6F2 for a readout state and capture mode, and prints the
 * capture block registers (0x4000D200 even rows, 0x4000D300 odd rows) and the incoming row length 0x4000D106.
 * States: 2 = 1080p, 3 = 720p, 4 = live view, 1 = unused full-width state.
 * Limits: the state, the capture mode and the raw frame address are seeded; focus and metering setup is skipped.
 *
 *   java CaptureProof <image>
 */
public class CaptureProof {
    static final int BASE = 0x40000, SP0 = 0x9D390000, STOP = 0x9D380020, OBJ = 0x9D3A0000, RAW = 0x80000000;
    static final int SLOT = 0x2E86A00;      // raw slot spacing, table 0x287B34
    static final int[] SKIP = {0x1C4438, 0x1B5068, 0x1DBF1E, 0x18F4A4, 0x1DC3DC, 0x1DC6C8, 0x1DB40A, 0x1D8E68};
    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;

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
        for (int[] r : new int[][]{{0x9D1B0000, 0x10000}, {0x9D260000, 0x40000}, {0x9D310000, 0x20000}, {0x9D380000, 0x40000},
                {0x68000000, 0x10000}, {0x40000000, 0x10000}})
            mem.map(r[0], r[1], true, true, true);
        for (int[] c : new int[][]{{2, 4}, {3, 5}, {4, 6}, {1, 4}}) {
            for (int i = 0; i < 0x5100; i += 4) mem.store32(OBJ + i, 0);
            for (int i = 0; i < 0x10000; i += 4) mem.store32(0x40000000 + i, 0);
            mem.store8(0x68006012, c[0] << 4 | c[0]); mem.store8(0x68006013, 0xF0);
            mem.store8(0x6800600F, 0); mem.store32(0x9D264598, 0);
            mem.store32(OBJ + 0x54, RAW);
            cpu.setReg(4, OBJ); cpu.setReg(FrCPUState.SP, SP0); cpu.setReg(FrCPUState.RP, STOP); cpu.setPc(0x1DB6F2);
            while (true) {
                emu.clearBreakConditions();
                for (int b : SKIP) emu.addBreakCondition(new BreakPointCondition(b, null));
                emu.addBreakCondition(new BreakPointCondition(STOP, null));
                int n = 0;
                while (emu.onClockTick() == null) if (++n > 500000) throw new RuntimeException(String.format("no stop pc=%X", cpu.getPc()));
                int at = cpu.getPc();
                if (at == STOP) break;
                if (at == 0x1C4438) cpu.setReg(4, c[1]);
                if (at == 0x1DB40A) cpu.setReg(4, 1);
                cpu.setPc(cpu.getReg(FrCPUState.RP));
            }
            System.out.printf("state %d, capture mode %d: incoming row length %d%n", c[0], c[1], h(0x4000D106));
            long end = 0;
            for (int ch = 0; ch < 2; ch++) {
                int r = 0x4000D200 + ch * 0x100, pairs = h(r + 0x4C), cols = h(r + 0x4E), bytes = h(r + 0x50), jump = mem.load32(r + 0x74);
                long off = (mem.load32(r + 0x48) & 0xFFFFFFFFL) - (RAW & 0xFFFFFFFFL);
                long step = bytes + jump - 256;             // the stock jump is one row plus 256
                end = Math.max(end, off + step * (pairs - 1) + bytes);
                System.out.printf("    rows %s: start row %d, start column %d, %d rows of %d columns, %d bytes, at +%d, jump %d%s%n", ch == 0 ? "even" : "odd ",
                    h(r + 0x42), h(r + 0x44), pairs, cols, bytes, off, jump, cols * 3 / 2 == bytes ? "" : "  BYTES DO NOT MATCH");
            }
            System.out.printf("    raw frame ends at %d of %d %s%n", end, SLOT, end <= SLOT ? "ok" : "TOO BIG");
        }
    }
}

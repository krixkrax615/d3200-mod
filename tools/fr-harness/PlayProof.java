import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * PlayProof: movie playback memory. Runs the firmware's own layout routine 0x6E464 and its three stream size checks.
 *   java PlayProof <image>
 */
public class PlayProof {
    static final int BASE = 0x40000, SP0 = 0x9D390000, STOP = 0x9D380020;
    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;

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

    static boolean ok(int pc, int reg, int size, int pass, int fail) {
        int obj = 0x9D381000;
        mem.store32(obj + 8, size);
        cpu.setReg(FrCPUState.SP, SP0); cpu.setReg(reg, obj); cpu.setPc(pc);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(pass, null)); emu.addBreakCondition(new BreakPointCondition(fail, null));
        try { for (int i = 0; i < 100; i++) if (emu.onClockTick() != null) return cpu.getPc() == pass; }
        catch (Throwable t) { throw new RuntimeException(t); }
        throw new RuntimeException("no stop");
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
        
        int r1 = 0x84000000, r2 = 0x88000000;
        mem.store32(0x9D31EEDC, r1); mem.store32(0x9D31EED8, r2);
        run("layout", 0x6E464, STOP);
        int s = 0x9D290288;
        String[] n = {"file buffer", "work", "area 0x08", "area 0x0C", "area 0x10", "group buffer 0", "group buffer 1", "group buffer 2", "group buffer 3", "area 0x24", "area 0x28"};
        for (int i = 0; i < n.length; i++) System.out.printf("%-15s at region + %8X%n", n[i], mem.load32(s + 4 * i) - r1);
        System.out.printf("area 0x104      at region + %8X%n", mem.load32(s + 0x104) - r1);
        int end = mem.load32(s + 0x2C) - r1;
        System.out.printf("region 1 used %X of 4000000 (%.1f MB of 64.0), fits: %b%n", end, end / 1048576.0, end <= 0x4000000);
        System.out.printf("region 2 used %.1f MB%n", mem.load32(0x9D31EED0) / 1048576.0);
        for (int i = 0; i < 4; i++) {
            cpu.setReg(4, i); run("getter", 0x71550, STOP);
            if (cpu.getReg(4) != mem.load32(s + 0x14 + 4 * i)) throw new RuntimeException("getter " + i);
        }
        System.out.println("0x71550 returns the four group buffers: true");
        for (int z : new int[]{1519088, 0x300000, 4514107, 0x4C0000, 0x4C0001, 0x600000})
            System.out.printf("group of %7d bytes accepted: %b %b %b%n", z, ok(0x70C7E, 9, z, 0x70CB4, 0x70C8C), ok(0x70F52, 8, z, 0x70F88, 0x70F60), ok(0x7116E, 8, z, 0x711A4, 0x7117C));
    }
}

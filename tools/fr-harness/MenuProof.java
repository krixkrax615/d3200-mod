import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.*;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;
import java.io.File;

/** MenuProof: runs the two movie-menu handlers (0x39B0E6 and its twin at 0x429942) from each choice's first
 *  setter call to its end, then the capture-mode, state and rate functions with the stored choice.
 *  java MenuProof <image> */
public class MenuProof {
    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;
    static void run(int pc, int stop, int skip) {
        cpu.setReg(FrCPUState.SP, 0x9D390000); cpu.setReg(FrCPUState.RP, 0x9D380020); cpu.setPc(pc);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(stop, null)); emu.addBreakCondition(new BreakPointCondition(skip, null));
        for (int i = 0; i < 200000; i++) { try { if (emu.onClockTick() != null) { if (cpu.getPc() == stop) return; cpu.setPc(cpu.getReg(FrCPUState.RP)); if (cpu.getPc() == stop) return; } } catch (Exception e) { throw new RuntimeException(String.format("pc=%X", cpu.getPc()), e); } }
        throw new RuntimeException(String.format("no stop pc=%X", cpu.getPc()));
    }
    public static void main(String[] a) throws Exception {
        mem = new DebuggableMemory(false); mem.setLogMemoryMessages(false); mem.loadFile(new File(a[0]), 0x40000, false);
        cpu = new FrCPUState(0x9D380020); Platform p = new Platform(new MasterClock()); p.setCpuState(cpu); p.setMemory(mem);
        emu = new FrEmulator(p); emu.setContext(mem, cpu, new FrInterruptController(p));
        for (int[] r : new int[][]{{0x9D1B0000, 0x10000}, {0x9D380000, 0x20000}, {0x68000000, 0x10000}, {0x9D260000, 0x10000}}) mem.map(r[0], r[1], true, true, true);
        String[] n = {"NTSC 1080p30", "NTSC 1080p24", "NTSC 720p60", "NTSC small", "PAL 1080p25", "PAL 1080p24", "PAL 720p50", "PAL small"};
        int[][] s = {{0x39B130, 0x39B180, 0x39B1D0, 0x39B228, 0x39B272, 0x39B2BC, 0x39B306, 0x39B350}, {0x429942, 0x429992, 0x4299E2, 0x429A3A, 0x429A84, 0x429ACE, 0x429B18, 0x429B62}};
        int[] end = {0x39B36E, 0x429B80};
        for (int m = 0; m < 2; m++) for (int i = 0; i < 8; i++) {
            run(s[m][i], end[m], 0x41C36E);
            run(0x11D0A6, 0x9D380020, 1); int fps = cpu.getReg(4);
            run(0x11D054, 0x9D380020, 1); int size = cpu.getReg(4);
            mem.store8(0x68006010, 0x10);                         // the movie bit both functions test
            run(0x1DABF6, 0x9D380020, 1); int slot = cpu.getReg(4);
            System.out.printf("menu %d %-13s -> size %d, %d fps, timing slot %d%n", m + 1, n[i], size, fps, slot);
        }
    }
}

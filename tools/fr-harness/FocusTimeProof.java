import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.*;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;
import java.io.File;

/** FocusTimeProof: runs the focus timing calculation 0x1D4DF4..0x1D4EB0 and prints start and end time
 *  (ms after frame time) for a focus area row, rate index and exposure entry. java FocusTimeProof <image> */
public class FocusTimeProof {
    public static void main(String[] a) throws Exception {
        DebuggableMemory mem = new DebuggableMemory(false); mem.setLogMemoryMessages(false); mem.loadFile(new File(a[0]), 0x40000, false);
        FrCPUState cpu = new FrCPUState(0x9D380020); Platform p = new Platform(new MasterClock()); p.setCpuState(cpu); p.setMemory(mem);
        FrEmulator emu = new FrEmulator(p); emu.setContext(mem, cpu, new FrInterruptController(p));
        for (int[] r : new int[][]{{0x9D260000, 0x10000}, {0x9D290000, 0x10000}, {0x9D380000, 0x20000}, {0x68000000, 0x10000}}) mem.map(r[0], r[1], true, true, true);
        mem.store8(0x680065F3, 4); mem.store16(0x680065E2, 168);
        for (int rate : new int[]{3, 5}) for (int e : new int[]{0, 120, 136, 160, 192, 240, 312}) {
            int base = 0x9D290000; mem.store16(base + 0x4FE4, e);
            mem.store32(0x680065D4, 225 * 10000); mem.store32(0x680065E4, 0);    // frame time = 100000 ticks
            cpu.setReg(4, 474); cpu.setReg(9, base); cpu.setReg(11, rate); cpu.setReg(FrCPUState.SP, 0x9D390000); cpu.setPc(0x1D4DF4);
            int start = 0, end = 0;
            emu.clearBreakConditions();
            for (int b : new int[]{0x41FE1C, 0x41FE70, 0x1D4F00}) emu.addBreakCondition(new BreakPointCondition(b, null));
            for (int i = 0; i < 100000; i++) if (emu.onClockTick() != null) {
                if (cpu.getPc() == 0x41FE1C) { start = cpu.getReg(4); cpu.setPc(cpu.getReg(FrCPUState.RP)); }
                else { end = cpu.getPc() == 0x41FE70 ? cpu.getReg(4) : -1; break; }
            }
            System.out.printf("rate %d exposure entry %3d: start %7.2f ms, end %7.2f ms%n", rate, e, (start - 100000) / 1250.0, (end - 100000) / 1250.0);
        }
    }
}

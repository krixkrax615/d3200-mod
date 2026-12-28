import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * FR80 reachability harness.
 *
 * Starts execution at a chosen capture-path thunk and reports whether the
 * bit-setter (or any probe) is reached.  This is the dynamic test of whether
 * FUN_501c81f2 sits in the NEF capture path at all.
 *
 *   java ReachHarness <startAddr> <probeAddr> [maxInstrs]
 */
public class ReachHarness {

    static final String IMAGE = System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int ARG_OBJ    = 0x9D390400;
    static final int TRAMP      = 0x9D380000;
    static final int SENTINEL   = 0x9D38FFF0;

    public static void main(String[] args) throws Exception {
        int start = args.length > 0 ? Integer.decode(args[0]) : 0x1B2068;
        int probe = args.length > 1 ? Integer.decode(args[1]) : 0x2081F0;
        int maxI  = args.length > 2 ? Integer.decode(args[2]) : 200000;

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(IMAGE), IMAGE_BASE, false);

        FrCPUState cpu = new FrCPUState(TRAMP);   // enter via trampoline, not directly at `start`
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        // zeroed object + RAM the code may touch
        for (int i = 0; i < 0x80; i += 4) mem.store32(ARG_OBJ + i, 0);
        mem.store32(ARG_OBJ + 0x00, 0x18);
        mem.store32(ARG_OBJ + 0x0C, 2);
        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D320000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D320000 + i, 0);
        mem.map(0x9D1B0000, 0x20000, true, true, true);
        mem.map(0x9D250000, 0x10000, true, true, true);
        mem.map(0x9D290000, 0x10000, true, true, true);

        // plumbing stubs: any CALL into these just returns
        int[] stubs = {0x002150D4,0x00215050,0x00202D68,0x00202C38,0x00202D60,
                       0x0026C186,0x0026C1A0,0x0026C1B0,0x0026C1D2,0x0026C186};
        for (int s : stubs) mem.store16(s, 0x9720);   // RET

        // INT 0x40 vector page -> RET
        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720);

        // trampoline: run `start`, then spin at SENTINEL
        mem.store16(TRAMP + 0x00, 0x9F84); mem.store32(TRAMP + 0x02, ARG_OBJ);
        mem.store16(TRAMP + 0x06, 0x9F85); mem.store32(TRAMP + 0x08, 0x00000001);
        mem.store16(TRAMP + 0x0C, 0x9F8C); mem.store32(TRAMP + 0x0E, start);
        mem.store16(TRAMP + 0x12, 0x971C);
        mem.store16(TRAMP + 0x14, 0xE0FE);   // BRA self at SENTINEL-ish
        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, SENTINEL);
        mem.store16(SENTINEL, 0xE0FE);       // BRA self -> clean "ran to completion"

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(probe, null));
        emu.addBreakCondition(new BreakPointCondition(SENTINEL, null));

        int steps = 0;
        boolean hitProbe = false, done = false, fault = false;
        String note = "";
        try {
            emu.play();
            int pc = cpu.getPc();
            if (pc == probe)      { hitProbe = true; }
            else if (pc == SENTINEL) { done = true; }
            else { note = "  (stopped elsewhere, not a known end)"; }
        } catch (Throwable t) {
            fault = true;
            note = "  (" + t.getClass().getSimpleName() + ")";
        }
        System.out.printf("start=0x%06X  probe=0x%06X  ->  %s%s  (pc=0x%06X)%n",
                start, probe,
                hitProbe ? "REACHED PROBE" : (done ? "completed, probe NOT reached" :
                        (fault ? "faulted, probe NOT reached" : "stopped, probe NOT reached")),
                note, cpu.getPc());
    }
}

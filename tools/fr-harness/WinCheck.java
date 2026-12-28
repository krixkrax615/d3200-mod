import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Tests the window whitelist validator at mem 0x14C1FA.
 *
 *   is_valid_window(w, h)  ->  R4 = 0 (accepted) / 1 (rejected)
 *
 * This is the gate that explains why the earlier 1:1 attempts (id 22: window
 * table 6016x3384 -> 1920x1080) showed no FOV change: if 1920x1080 is not on
 * the whitelist, the window is rejected and the camera falls back to stock.
 *
 *   java WinCheck <image> <w> <h>
 */
public class WinCheck {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int FN         = 0x0014C1FA;
    static final int STOP       = 0x9D38FFF0;

    public static void main(String[] args) throws Exception {
        String image = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int w = args.length > 1 ? Integer.decode(args[1]) : 6016;
        int h = args.length > 2 ? Integer.decode(args[2]) : 3384;

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), IMAGE_BASE, false);

        FrCPUState cpu = new FrCPUState(FN);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);            // BRA self = return sentinel
        cpu.setReg(4, w);
        cpu.setReg(5, h);

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));
        try { emu.play(); } catch (Throwable t) { }

        int ret = cpu.getReg(4);
        System.out.printf("%-22s is_valid_window(%d x %d) -> %d  (%s)%n",
                new File(image).getName(), w, h, ret,
                ret == 0 ? "ACCEPTED" : "REJECTED");
    }
}

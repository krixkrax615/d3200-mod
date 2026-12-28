import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Proves the settings-template -> window-table link.
 *
 * Handler mem 0x209306 (registered in the handler table at 0x356CF4) does:
 *   gate(0x20B714) must return 0 (open), else it skips
 *   template = *(0x9D2FECE0)          [via 0x202C38]
 *   w  = template[+0x46]  -> RAM window table 0x9D24ABC8
 *   w2 = template[+0x48]  -> 0x9D24ABCA
 *   h  = template[+0x4E]  -> 0x9D24ABFA   (base + 0x32)
 *   h2 = template[+0x50]  -> 0x9D24ABFC
 *
 * We craft a template holding (1920,1920,1080,1080) and check those four
 * RAM slots afterwards. This is the exact mapping the 1:1 patch must target.
 *
 *   java HandlerWin <image> <w> <h>
 */
public class HandlerWin {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;
    static final int STOP       = 0x9D380020;

    static final int HANDLER    = 0x00209306;
    static final int GATE       = 0x0020B714;
    static final int GETTPL     = 0x00202C38;   // returns *(0x9D2FECE0)
    static final int STUB1      = 0x00252298;

    static final int TPL        = 0x9D3A0000;   // crafted template
    static final int WIN        = 0x9D24ABC8;   // RAM window table

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }
    static int u16(DebuggableMemory m, int a) { return m.loadUnsigned16(a) & 0xFFFF; }

    static String runLimited(FrEmulator emu, FrCPUState cpu, int maxSteps) {
        try {
            for (int i = 0; i < maxSteps; i++) {
                Object bc = emu.onClockTick();
                if (bc != null) return String.format("STOP pc=0x%06X after %d steps", cpu.getPc(), i + 1);
            }
            return String.format("LIMIT after %d steps pc=0x%06X", maxSteps, cpu.getPc());
        } catch (Throwable t) {
            return String.format("EXC %s pc=0x%06X", t.getClass().getSimpleName(), cpu.getPc());
        }
    }

    public static void main(String[] args) throws Exception {
        String image = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int w = args.length > 1 ? Integer.decode(args[1]) : 1920;
        int h = args.length > 2 ? Integer.decode(args[2]) : 1080;

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), IMAGE_BASE, false);

        FrCPUState cpu = new FrCPUState(TRAMP);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        mem.map(0x9D240000, 0x10000, true, true, true);
        mem.map(0x9D260000, 0x10000, true, true, true);
        mem.map(0x9D290000, 0x10000, true, true, true);
        mem.map(0x9D2F0000, 0x10000, true, true, true);
        mem.map(0x9D390000, 0x10000, true, true, true);
        mem.map(0x9D3A0000, 0x10000, true, true, true);
        for (int b : new int[]{0x9D240000,0x9D260000,0x9D290000,0x9D2F0000,0x9D390000,0x9D3A0000})
            for (int i = 0; i < 0x10000; i += 4) mem.store32(b + i, 0);

        // crafted template: (w,w2,h,h2) at +0x46/+0x48/+0x4E/+0x50
        mem.store16(TPL + 0x46, w);
        mem.store16(TPL + 0x48, w);
        mem.store16(TPL + 0x4E, h);
        mem.store16(TPL + 0x50, h);
        mem.store32(0x9D2FECE0, TPL);          // template pointer

        // stub the gate: return 0 (open)
        mem.store16(GATE + 0, 0xC004);   // LDI:8 #0x00,R4
        mem.store16(GATE + 2, 0x9720);   // RET
        // stub 0x252298 and 0x202C38's helper
        mem.store16(STUB1 + 0, 0xC004);
        mem.store16(STUB1 + 2, 0x9720);

        // trampoline: call the handler with R4=obj, R5=?, R6=?
        int p = TRAMP;
        mem.store16(p, 0x9F84); mem.store32(p + 2, 0x9D390400); p += 6;   // R4 = obj
        mem.store16(p, 0x9F85); mem.store32(p + 2, 0x9D390400); p += 6;   // R5
        mem.store16(p, 0x9F86); mem.store32(p + 2, 0x9D390400); p += 6;   // R6
        mem.store16(p, 0x9F8C); mem.store32(p + 2, HANDLER);    p += 6;
        mem.store16(p, 0x971C); p += 2;
        mem.store16(p, 0xE0FE);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);
        cpu.setPc(TRAMP);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));
        String res = runLimited(emu, cpu, 400000);

        System.out.printf("%-22s template(w=%d,h=%d) -> handler: %s%n", new File(image).getName(), w, h, res);
        System.out.printf("   RAM window table 0x9D24ABC8: w=%d w2=%d  h@+0x32=%d h2@+0x34=%d%n",
                u16(mem, WIN), u16(mem, WIN + 2), u16(mem, WIN + 0x32), u16(mem, WIN + 0x34));
    }
}

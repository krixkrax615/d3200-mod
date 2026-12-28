import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Verifies consumer 3's table selector in isolation.
 *
 * The code at 0x1863E6..0x1863F2 reads 0x9D264585+0x14 (the lossless bit) and
 * produces R4 = 0 when the bit is SET, R4 = 1 when clear. R4 then selects the
 * encoder parameter tables (0x295A80-family vs 0x295AA8-family).
 *
 * Run just those instructions with R8 = 0x9D264585 and observe R4:
 *   stock + bit set   -> R4 = 0   (the camera-proven lossless result)
 *   stock + bit clear -> R4 = 1
 *   patched + bit clear -> R4 = 0 (must match "bit set")
 *
 *   java TableSel <image> <flagByte>
 */
public class TableSel {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int FLAG_WORD  = 0x9D264599;
    static final int BLOCK      = 0x9D264585;
    static final int START      = 0x001863E6;
    static final int STOP       = 0x001863F2;

    public static void main(String[] args) throws Exception {
        String image   = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int flagByte   = args.length > 1 ? Integer.decode(args[1]) : 0x08;

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), IMAGE_BASE, false);

        FrCPUState cpu = new FrCPUState(START);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.store8(FLAG_WORD, (byte) flagByte);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(8, BLOCK);            // R8 = 0x9D264585
        cpu.setReg(4, 0x0BADF00D);       // poison R4 so the result is unambiguous

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));
        try { emu.play(); } catch (Throwable t) { }

        System.out.printf("%-22s flag=0x%02X -> R4=%d   (0 = lossless tables, 1 = lossy tables)  pc=0x%06X%n",
                new File(image).getName(), flagByte, cpu.getReg(4), cpu.getPc());
    }
}

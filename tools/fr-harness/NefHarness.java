import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Targeted FR80 harness for the D3200 1.04 NEF lossless investigation.
 *
 * Runs one function in isolation with synthetic arguments and reports what it
 * did to the lossless feature flag at 0x9D264599.  No camera peripherals are
 * required: the functions under test touch only RAM.
 *
 *   javac -cp <emulator-jar>;<libs> NefHarness.java
 *   java  -cp .;<emulator-jar>;<libs> NefHarness [funcAddr] [modeValue]
 */
public class NefHarness {

    static final String IMAGE = System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
    static final int IMAGE_BASE = 0x00040000;

    static final int STACK_TOP = 0x9D390000;
    static final int ARG_OBJ   = 0x9D390400;
    static final int TRAMP     = 0x9D380000;

    static final int FLAG_WORD = 0x9D264599;   // lossless flag lives at bit 3

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    public static void main(String[] args) throws Exception {
        int funcAddr = args.length > 0 ? Integer.decode(args[0]) : 0x2081F0;
        int modeVal  = args.length > 1 ? Integer.decode(args[1]) : 2;

        System.out.println("=== D3200 1.04 NEF harness ===");
        System.out.println("function        = 0x" + Integer.toHexString(funcAddr));
        System.out.println("param_1+0x0C    = " + modeVal + "  (mode: 0=lossy 1=alt 2=lossless)");

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(IMAGE), IMAGE_BASE, false);

        FrCPUState cpu = new FrCPUState(TRAMP);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu);
        plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        // object the function reads: param_1+0x0C is the compression mode
        for (int i = 0; i < 0x40; i += 4) mem.store32(ARG_OBJ + i, 0);
        mem.store32(ARG_OBJ + 0x0C, modeVal);

        // make sure the feature-flag page exists so reads/writes are well defined
        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);

        // trampoline:  LDI:32 #ARG_OBJ,R4 / LDI:32 #1,R5 / LDI:32 #func,R12 / CALL @R12 / BRA self
        mem.store16(TRAMP + 0x00, 0x9F84); mem.store32(TRAMP + 0x02, ARG_OBJ);
        mem.store16(TRAMP + 0x06, 0x9F85); mem.store32(TRAMP + 0x08, 0x00000001);
        mem.store16(TRAMP + 0x0C, 0x9F8C); mem.store32(TRAMP + 0x0E, funcAddr);
        mem.store16(TRAMP + 0x12, 0x971C);
        mem.store16(TRAMP + 0x14, 0xE0FE);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, TRAMP + 0x14);

        // INT 0x40 syscalls vector through unmapped memory; give them a page
        // of RETs so the function can run to completion in isolation.
        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720); // RET

        emu.clearBreakConditions();
        // stop at the lossless flag write (0x208288 = mode==2 arm) to see if it is reached
        int probe = args.length > 2 ? Integer.decode(args[2]) : (TRAMP + 0x14);
        emu.addBreakCondition(new BreakPointCondition(probe, null));

        // self-test the flag page round-trip
        mem.store8(FLAG_WORD, 0xFF);
        int rt = u8(mem, FLAG_WORD);
        mem.store8(FLAG_WORD, 0x00);
        System.out.println("flag page self-test: store 0xFF -> read 0x" + Integer.toHexString(rt)
                + (rt == 0xFF ? "  OK" : "  BROKEN READ"));

        int before = u8(mem, FLAG_WORD);
        System.out.println("flag before     = 0x" + Integer.toHexString(before)
                + "  bit3=" + (((before >> 3) & 1) == 1 ? "SET" : "clear"));
        System.out.println("running ...");
        try {
            emu.play();
            System.out.println("stopped at pc   = 0x" + Integer.toHexString(cpu.getPc()));
        } catch (Throwable t) {
            System.out.println("stopped on fault at pc=0x" + Integer.toHexString(cpu.getPc())
                    + "  (" + t.getClass().getSimpleName() + ")");
        }
        int after = u8(mem, FLAG_WORD);
        System.out.println("flag after      = 0x" + Integer.toHexString(after)
                + "  bit3=" + (((after >> 3) & 1) == 1 ? "SET (lossless)" : "clear (lossy)"));
        System.out.println("mode field      = " + mem.load32(ARG_OBJ + 0x0C));
        System.out.println("R4=0x" + Integer.toHexString(cpu.getReg(4))
                + "  R5=0x" + Integer.toHexString(cpu.getReg(5))
                + "  R0=0x" + Integer.toHexString(cpu.getReg(0)));
    }
}

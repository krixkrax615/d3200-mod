import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * FR80 harness v3 — maps the FUN_501cb714 gate exactly.
 *
 * Gate semantics (Ghidra C):
 *   iVar1 = SUB_00202fba();            // returns *(0x9D321598)
 *   if (iVar1 == 1 && *obj == 0x18) return 0;   // OPEN -> bit-set code runs
 *   else { write 1|2 to obj+0x0C; return 1; }    // CLOSED
 *
 * This build leaves SUB_00202fba REAL (reads 0x9D321598) and varies both
 * gate conditions to map which combination sets bit 3.
 *
 *   java NefHarness3 [modeVal] [objType] [gateState]
 */
public class NefHarness3 {

    static String IMAGE = System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
    static final int IMAGE_BASE = 0x00040000;

    static final int STACK_TOP = 0x9D390000;
    static final int ARG_OBJ   = 0x9D390400;
    static final int TRAMP     = 0x9D380000;

    static final int FLAG_WORD   = 0x9D264599;
    static final int GATE_STATE  = 0x9D321598;   // read by SUB_00202fba

    static final int SETTER_2150D4 = 0x002150D4;
    static final int HELPER_215050 = 0x00215050;
    static final int HELPER_202D68 = 0x00202D68;
    static final int HELPER_202C38 = 0x00202C38;
    static final int HELPER_193BE0 = 0x00193BE0;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    public static void main(String[] args) throws Exception {
        int modeVal   = args.length > 0 ? Integer.decode(args[0]) : 2;
        int objType   = args.length > 1 ? Integer.decode(args[1]) : 0x18;
        int gateState = args.length > 2 ? Integer.decode(args[2]) : 1;
        if (args.length > 3) IMAGE = args[3];

        System.out.println("=== D3200 NEF harness v3 (real gate) ===");
        System.out.println("mode  obj+0x0C = " + modeVal);
        System.out.println("obj+0x00      = 0x" + Integer.toHexString(objType));
        System.out.println("0x9D321598    = " + gateState + "   (gate needs 1)");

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

        for (int i = 0; i < 0x40; i += 4) mem.store32(ARG_OBJ + i, 0);
        mem.store32(ARG_OBJ + 0x00, objType);
        mem.store32(ARG_OBJ + 0x0C, modeVal);

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.store32(GATE_STATE, gateState);

        // stub only the plumbing the gate/handler need; leave SUB_00202fba REAL
        mem.store16(SETTER_2150D4, 0x9720);
        mem.store16(HELPER_215050, 0x9720);
        mem.store16(HELPER_202D68, 0x9720);
        mem.store16(HELPER_202C38, 0x9720);
        // SUB_00193be0 -> return 0 (so the "lossy" test branch is not taken)
        mem.store16(HELPER_193BE0, 0xC004);   // LDI:8 #0x00,R4
        mem.store16(HELPER_193BE0 + 2, 0x9720);

        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720);

        mem.store16(TRAMP + 0x00, 0x9F84); mem.store32(TRAMP + 0x02, ARG_OBJ);
        mem.store16(TRAMP + 0x06, 0x9F85); mem.store32(TRAMP + 0x08, 0x00000001);
        mem.store16(TRAMP + 0x0C, 0x9F8C); mem.store32(TRAMP + 0x0E, 0x2081F0);
        mem.store16(TRAMP + 0x12, 0x971C);
        mem.store16(TRAMP + 0x14, 0xE0FE);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, TRAMP + 0x14);

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(TRAMP + 0x14, null));

        try { emu.play(); } catch (Throwable t) {
            System.out.println("  (stopped pc=0x" + Integer.toHexString(cpu.getPc()) + ")");
        }
        int after = u8(mem, FLAG_WORD);
        boolean lossless = ((after >> 3) & 1) == 1;
        System.out.println("  -> flag=0x" + Integer.toHexString(after)
                + "  bit3=" + (lossless ? "SET (LOSSLESS)" : "clear (lossy)"));
    }
}

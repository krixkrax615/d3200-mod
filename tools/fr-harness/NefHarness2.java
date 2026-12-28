import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * FR80 harness v2 — passes the FUN_501cb714 gate so FUN_501c81f2's
 * bit-setting code is actually reached.
 *
 * Gate semantics (from Ghidra C of FUN_501cb714):
 *   iVar1 = SUB_00202fba();
 *   if (iVar1 == param_1 && *param_2 == 0x18) return 0;   // allow
 *   else { compute mode and write it; return 1; }          // block
 *
 * FUN_501c81f2 calls it as gate(1, obj, param_2), so we must have
 * SUB_00202fba() == 1 and *(obj+0x00) == 0x18.
 *
 *   javac -cp <emulator-jar>;<libs> NefHarness2.java
 *   java  -cp .;<emulator-jar>;<libs> NefHarness2 [funcAddr] [modeValue] [objType]
 */
public class NefHarness2 {

    static final String IMAGE = System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
    static final int IMAGE_BASE = 0x00040000;

    static final int STACK_TOP = 0x9D390000;
    static final int ARG_OBJ   = 0x9D390400;
    static final int TRAMP     = 0x9D380000;

    static final int FLAG_WORD = 0x9D264599;   // lossless flag lives at bit 3

    // addresses we stub in RAM (never written back to the image on disk)
    static final int SUB_202FBA = 0x00202FBA;  // gate predicate -> force return 1
    static final int SETTER_2150D4 = 0x002150D4;
    static final int HELPER_215050 = 0x00215050;
    static final int HELPER_202D68 = 0x00202D68;
    static final int SUB_202C38 = 0x00202C38;   // value getter used by builder

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    /** Patch a 2-byte RET (0x9720) at addr, optionally preceded by LDI:8 #imm,R4. */
    static void stubRet(DebuggableMemory m, int addr) { m.store16(addr, 0x9720); }

    /** Stub that returns 1 in R4:  LDI:8 #0x01,R4 ; RET */
    static void stubRet1(DebuggableMemory m, int addr) {
        m.store16(addr, 0xC014);      // LDI:8 #0x01,R4
        m.store16(addr + 2, 0x9720);  // RET
    }

    public static void main(String[] args) throws Exception {
        int funcAddr = args.length > 0 ? Integer.decode(args[0]) : 0x2081F0;
        int modeVal  = args.length > 1 ? Integer.decode(args[1]) : 2;
        int objType  = args.length > 2 ? Integer.decode(args[2]) : 0x18;

        System.out.println("=== D3200 0104 NEF harness v2 (gate-passing) ===");
        System.out.println("function        = 0x" + Integer.toHexString(funcAddr));
        System.out.println("param_1+0x0C    = " + modeVal + "  (mode: 0/1/2)");
        System.out.println("param_1+0x00    = 0x" + Integer.toHexString(objType) + "  (gate needs 0x18)");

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

        // ---- object under test ----------------------------------------
        for (int i = 0; i < 0x40; i += 4) mem.store32(ARG_OBJ + i, 0);
        mem.store32(ARG_OBJ + 0x00, objType);   // gate-pass condition
        mem.store32(ARG_OBJ + 0x0C, modeVal);   // compression mode

        // ---- flag page -------------------------------------------------
        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);

        // ---- stub the callees the gate/handler need --------------------
        stubRet1(mem, SUB_202FBA);      // gate predicate -> returns 1 (matches param_1=1)
        stubRet(mem, SETTER_2150D4);    // setter: no-op
        stubRet(mem, HELPER_215050);    // helper: no-op
        stubRet(mem, HELPER_202D68);    // helper: no-op
        stubRet(mem, SUB_202C38);       // value getter -> returns 0

        // ---- INT 0x40 vector: page of RETs -----------------------------
        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720);

        // ---- trampoline -----------------------------------------------
        //   LDI:32 #ARG_OBJ,R4
        //   LDI:32 #1,R5
        //   LDI:32 #func,R12
        //   CALL @R12
        //   BRA self
        mem.store16(TRAMP + 0x00, 0x9F84); mem.store32(TRAMP + 0x02, ARG_OBJ);
        mem.store16(TRAMP + 0x06, 0x9F85); mem.store32(TRAMP + 0x08, 0x00000001);
        mem.store16(TRAMP + 0x0C, 0x9F8C); mem.store32(TRAMP + 0x0E, funcAddr);
        mem.store16(TRAMP + 0x12, 0x971C);
        mem.store16(TRAMP + 0x14, 0xE0FE);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, TRAMP + 0x14);

        emu.clearBreakConditions();
        // run to completion (trampoline return). To trace reachability of the
        // mode-2 arm, pass a 4th arg = probe address instead.
        int probe = args.length > 3 ? Integer.decode(args[3]) : (TRAMP + 0x14);
        emu.addBreakCondition(new BreakPointCondition(probe, null));

        // self-test flag page
        mem.store8(FLAG_WORD, 0xFF);
        int rt = u8(mem, FLAG_WORD);
        mem.store8(FLAG_WORD, 0x00);
        System.out.println("flag page self-test: 0x" + Integer.toHexString(rt)
                + (rt == 0xFF ? "  OK" : "  BROKEN"));

        int before = u8(mem, FLAG_WORD);
        System.out.println("flag before     = 0x" + Integer.toHexString(before)
                + "  bit3=" + (((before >> 3) & 1) == 1 ? "SET" : "clear"));
        System.out.println("running ...");
        try {
            emu.play();
            System.out.println("stopped at pc   = 0x" + Integer.toHexString(cpu.getPc())
                    + (cpu.getPc() == 0x208288 ? "   <-- REACHED mode-2 bit-set arm" : ""));
        } catch (Throwable t) {
            System.out.println("stopped on fault at pc=0x" + Integer.toHexString(cpu.getPc())
                    + "  (" + t.getClass().getSimpleName() + ")");
        }
        int after = u8(mem, FLAG_WORD);
        System.out.println("flag after      = 0x" + Integer.toHexString(after)
                + "  bit3=" + (((after >> 3) & 1) == 1 ? "SET (lossless)" : "clear (lossy)"));
        System.out.println("obj+0x0C after  = " + mem.load32(ARG_OBJ + 0x0C));
    }
}

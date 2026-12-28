import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * FR80 harness v4 — models the setter instead of stubbing it away.
 *
 * NefHarness3 stubbed SUB_002150d4 to RET, so the gate's write of the mode
 * into obj+0x0C never happened and the harness hand-set the mode instead.
 * That invalidated the "pre-flash proof".  This build gives the setter a real
 * trampoline that stores the value into obj+0x0C, and leaves the mode
 * uninitialized so we observe what the gate actually writes.
 *
 *   java NefHarness4 <image> <objType> <gateState> <modeInit>
 */
public class NefHarness4 {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int ARG_OBJ    = 0x9D390400;
    static final int TRAMP      = 0x9D380000;
    static final int SENTINEL   = 0x9D38FFF0;

    static final int FLAG_WORD  = 0x9D264599;
    static final int GATE_STATE = 0x9D321598;

    // the setter we now MODEL rather than stub
    static final int SETTER     = 0x002150D4;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    public static void main(String[] args) throws Exception {
        String image    = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int objType     = args.length > 1 ? Integer.decode(args[1]) : 0x18;
        int gateState   = args.length > 2 ? Integer.decode(args[2]) : 1;
        int modeInit    = args.length > 3 ? Integer.decode(args[3]) : -1; // -1 = leave 0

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

        for (int i = 0; i < 0x80; i += 4) mem.store32(ARG_OBJ + i, 0);
        mem.store32(ARG_OBJ + 0x00, objType);
        if (modeInit >= 0) mem.store32(ARG_OBJ + 0x0C, modeInit);

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D320000, 0x10000, true, true, true);
        mem.store32(GATE_STATE, gateState);

        // ---- MODELED SETTER -------------------------------------------------
        // SUB_002150d4(obj, tag, offset, 0, value)  ->  *(obj+offset) = value
        // We only need the obj+0x0C write, so the trampoline stores the stack
        // value into ARG_OBJ+0x0C and returns.
        //   LDI:32 #ARG_OBJ+0x0C,R0
        //   LD     @(R14,0x010),R1   ; 5th arg = value
        //   ST     R1,@R0
        //   RET
        int s = SETTER;
        mem.store16(s + 0, 0x9F80); mem.store32(s + 2, ARG_OBJ + 0x0C); // LDI:32 #addr,R0
        mem.store16(s + 6, 0x2041);                                     // LD @(R14,0x10),R1
        mem.store16(s + 8, 0x1401);                                     // ST R1,@R0
        mem.store16(s + 10, 0x9720);                                    // RET

        // other plumbing: plain RET
        int[] stubs = {0x00215050,0x00202D68,0x00202C38,0x00202D60,
                       0x0026C186,0x0026C1A0,0x0026C1B0,0x0026C1D2};
        for (int x : stubs) mem.store16(x, 0x9720);
        // SUB_00193be0 -> return 0 so the lossy-test branch is not taken
        mem.store16(0x00193BE0, 0xC004);      // LDI:8 #0,R4
        mem.store16(0x00193BE0 + 2, 0x9720);  // RET

        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720);

        mem.store16(TRAMP + 0x00, 0x9F84); mem.store32(TRAMP + 0x02, ARG_OBJ);
        mem.store16(TRAMP + 0x06, 0x9F85); mem.store32(TRAMP + 0x08, 0x00000001);
        mem.store16(TRAMP + 0x0C, 0x9F8C); mem.store32(TRAMP + 0x0E, 0x2081F0);
        mem.store16(TRAMP + 0x12, 0x971C);
        mem.store16(TRAMP + 0x14, 0xE0FE);

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, SENTINEL);
        mem.store16(SENTINEL, 0xE0FE);

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(SENTINEL, null));
        try { emu.play(); } catch (Throwable t) { /* fault noted below */ }

        int flag = u8(mem, FLAG_WORD);
        int mode = mem.load32(ARG_OBJ + 0x0C);
        System.out.printf("img=%s obj=0x%X gate=%d modeInit=%s -> flag=0x%02X bit3=%s  obj+0x0C=%d%s%n",
                new File(image).getName(), objType, gateState,
                modeInit < 0 ? "none" : String.valueOf(modeInit),
                flag, (((flag >> 3) & 1) == 1 ? "SET(LOSSLESS)" : "clear"),
                mode, (((flag >> 3) & 1) == 1 ? "" : ""));
    }
}

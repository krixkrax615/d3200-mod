import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * FR80 harness v5 — trace the REAL data flow instead of assuming it.
 *
 * Two things v4 got wrong:
 *   1. the setter trampoline read the wrong stack slot, so obj+0x0C was
 *      never written and the "gate writes the mode" path was untested.
 *   2. it hand-set the mode, so it proved nothing about the real flow.
 *
 * This build:
 *   - gives SUB_002150d4 a trampoline that writes R8 into obj+0x0C
 *     (R8 holds the mode at every gate call site; R4 holds the object)
 *   - does NOT pre-set the mode, so we see what the gate actually writes
 *   - prints the three state vars so we can compare against the bit result
 *
 *   java NefHarness5 <image> <objType> <gateState> [probeAddr]
 */
public class NefHarness5 {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int ARG_OBJ    = 0x9D390400;
    static final int TRAMP      = 0x9D380000;
    static final int SENTINEL   = 0x9D38FFF0;

    static final int FLAG_WORD   = 0x9D264599;
    static final int GATE_STATE  = 0x9D321598;
    static final int SETTER      = 0x002150D4;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    public static void main(String[] args) throws Exception {
        String image  = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int objType   = args.length > 1 ? Integer.decode(args[1]) : 0x18;
        int gateState = args.length > 2 ? Integer.decode(args[2]) : 1;
        int probe     = args.length > 3 ? Integer.decode(args[3]) : SENTINEL;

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
        mem.store32(ARG_OBJ + 0x00, objType);   // obj+0x00 left as the gate condition
        // obj+0x0C deliberately NOT set -> we want to see what gets written

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D320000, 0x10000, true, true, true);
        mem.store32(GATE_STATE, gateState);

        // ---- MODELED SETTER ---------------------------------------------
        // At every call site the object is in R4 and the mode value in R8:
        //   gate 0x20B774  MOV R11,R4 / 0x20B77E ST R8,@(R15,0)
        //   gate 0x20B82A  MOV R11,R4 / 0x20B834 ST R8,@(R15,0)
        // So:  LDI:8 #0x0C,R13 ; ST R8,@(R13,R4) ; RET
        mem.store16(SETTER + 0, 0xC0CD);   // LDI:8 #0x0C,R13
        mem.store16(SETTER + 2, 0x1048);   // ST  R8,@(R13,R4)
        mem.store16(SETTER + 4, 0x9720);   // RET

        int[] stubs = {0x00215050,0x00202D68,0x00202C38,0x00202D60,
                       0x0026C186,0x0026C1A0,0x0026C1B0,0x0026C1D2};
        for (int x : stubs) mem.store16(x, 0x9720);
        mem.store16(0x00193BE0, 0xC004);
        mem.store16(0x00193BE0 + 2, 0x9720);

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
        emu.addBreakCondition(new BreakPointCondition(probe, null));
        try { emu.play(); } catch (Throwable t) { }

        int flag = u8(mem, FLAG_WORD);
        int mode = mem.load32(ARG_OBJ + 0x0C);
        System.out.printf("%-10s obj=0x%X gate=%d -> flag=0x%02X bit3=%-14s obj+0x0C=%d  pc=0x%06X%n",
                new File(image).getName(), objType, gateState,
                flag, (((flag >> 3) & 1) == 1 ? "SET(LOSSLESS)" : "clear"),
                mode, cpu.getPc());
    }
}

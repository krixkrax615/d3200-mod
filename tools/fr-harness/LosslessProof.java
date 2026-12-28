import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * End-to-end proof for patch 38 (NEF lossless, data-only).
 *
 * One run does both phases in the same memory state:
 *   phase 1 (optional): run the REAL handler 0x2081F0 with the modeled setter
 *                       (R8 -> obj+0x0C), obj+0x00 = objType, gate = gateState.
 *   phase 2:            run the REAL capture copy 0x1B20FA (0x9D2645A0 ->
 *                       0x9D264585), source byte 0x9D2645B4 = srcByte.
 *
 * Report the lossless bit 0x9D264599 bit3 after each phase.
 *
 *   java LosslessProof <image> <objType> <gateState> <srcByte> <runHandler 0|1> <preSetBit 0|1>
 */
public class LosslessProof {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int ARG_OBJ    = 0x9D390400;
    static final int TRAMP      = 0x9D380000;
    static final int TRAMP2     = 0x9D380100;
    static final int STOP1      = 0x9D380020;
    static final int STOP2      = 0x9D380120;

    static final int FLAG_WORD   = 0x9D264599;
    static final int BLOCK_DEST  = 0x9D264585;
    static final int BLOCK_SRC   = 0x9D2645A0;
    static final int GATE_STATE  = 0x9D321598;
    static final int SETTER      = 0x002150D4;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    static String bit(int v) { return (((v >> 3) & 1) == 1) ? "SET(LOSSLESS)" : "clear"; }

    public static void main(String[] args) throws Exception {
        String image     = args.length > 0 ? args[0] : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int objType      = args.length > 1 ? Integer.decode(args[1]) : 0x18;
        int gateState    = args.length > 2 ? Integer.decode(args[2]) : 1;
        int srcByte      = args.length > 3 ? Integer.decode(args[3]) : 0x00;
        boolean runHdl   = args.length > 4 ? Integer.decode(args[4]) != 0 : true;
        boolean preSet   = args.length > 5 ? Integer.decode(args[5]) != 0 : false;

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

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D290000, 0x10000, true, true, true);   // run-once guard region: zeroed -> copy allowed
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D290000 + i, 0);
        mem.map(0x9D320000, 0x10000, true, true, true);
        mem.store32(GATE_STATE, gateState);

        // source block for the copy: 0x1B bytes, byte +0x14 lands on 0x9D264599
        for (int i = 0; i < 0x1B; i++) mem.store8(BLOCK_SRC + i, 0x00);
        mem.store8(BLOCK_SRC + 0x14, srcByte);

        if (preSet) mem.store8(FLAG_WORD, (byte) (u8(mem, FLAG_WORD) | 0x08));

        // modeled setter: replicate the real 0x2150D4 prologue so the value is
        // read from the first stack arg exactly as the firmware does, then
        // write it to obj+0x0C (R6 = 0x0C at every call site; R4 = the object).
        int s = SETTER;
        mem.store16(s, 0x8FC0); s += 2;   // STM1 (R8,R9)
        mem.store16(s, 0x1781); s += 2;   // ST   RP,@-R15
        mem.store16(s, 0x0F02); s += 2;   // ENTER #0x008
        mem.store16(s, 0x2049); s += 2;   // LD   @(R14,0x010),R9   <- value
        mem.store16(s, 0x8B48); s += 2;   // MOV  R4,R8            <- object
        mem.store16(s, 0xC0CD); s += 2;   // LDI:8 #0x0C,R13
        mem.store16(s, 0x1089); s += 2;   // ST   R9,@(R13,R8)     -> obj+0x0C
        mem.store16(s, 0x9F90); s += 2;   // LEAVE
        mem.store16(s, 0x0781); s += 2;   // LD   @R15+,RP
        mem.store16(s, 0x8D03); s += 2;   // LDM1 (R8,R9)
        mem.store16(s, 0x9720); s += 2;   // RET

        int[] stubs = {0x00215050,0x00202D68,0x00202C38,0x00202D60,
                       0x0026C186,0x0026C1A0,0x0026C1B0,0x0026C1D2};
        for (int x : stubs) mem.store16(x, 0x9720);
        mem.store16(0x00193BE0, 0xC004);
        mem.store16(0x00193BE0 + 2, 0x9720);

        mem.map(0x00010000, 0x1000, true, true, true);
        for (int i = 0; i < 0x1000; i += 2) mem.store16(0x00010000 + i, 0x9720);

        // trampoline 1: call the real handler 0x2081F0, then stop
        int p = TRAMP;
        mem.store16(p, 0x9F84); mem.store32(p + 2, ARG_OBJ); p += 6;   // LDI:32 #obj,R4
        mem.store16(p, 0x9F85); mem.store32(p + 2, 0x00000001); p += 6; // LDI:32 #1,R5
        mem.store16(p, 0x9F8C); mem.store32(p + 2, 0x2081F0); p += 6;  // LDI:32 #handler,R12
        mem.store16(p, 0x971C); p += 2;                                 // CALL @R12
        mem.store16(p, 0xE0FE);                                         // BRA self (stop point)

        // trampoline 2: call the real capture copy 0x1B20FA, then stop
        p = TRAMP2;
        mem.store16(p, 0x9F8C); mem.store32(p + 2, 0x001B20FA); p += 6; // LDI:32 #copy,R12
        mem.store16(p, 0x971C); p += 2;                                 // CALL @R12
        mem.store16(p, 0xE0FE);                                         // BRA self (stop point)

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, STOP1);
        mem.store16(STOP1, 0xE0FE);
        mem.store16(STOP2, 0xE0FE);

        int afterPhase1 = u8(mem, FLAG_WORD);
        if (runHdl) {
            int runs = args.length > 6 ? Integer.decode(args[6]) : 1;
            for (int r = 0; r < runs; r++) {
                cpu.setPc(TRAMP);
                cpu.setReg(FrCPUState.SP, STACK_TOP);
                emu.clearBreakConditions();
                emu.addBreakCondition(new BreakPointCondition(TRAMP + 0x14, null));
                try { emu.play(); } catch (Throwable t) { }
                afterPhase1 = u8(mem, FLAG_WORD);
                int mode = mem.load32(ARG_OBJ + 0x0C);
                System.out.printf("    run %d: flag=%s  obj+0x0C=%d%n", r + 1, bit(afterPhase1), mode);
            }
        }

        // phase 2: run the capture copy over whatever phase 1 left behind
        cpu.setPc(TRAMP2);
        cpu.setReg(FrCPUState.SP, STACK_TOP);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(TRAMP2 + 0x08, null));
        try { emu.play(); } catch (Throwable t) { }

        int afterCopy = u8(mem, FLAG_WORD);
        System.out.printf("%-22s obj=0x%02X gate=%d src=0x%02X hdl=%-5s pre=%-5s | after handler: %-13s | after copy: %s%n",
                new File(image).getName(), objType, gateState, srcByte,
                runHdl, preSet, bit(afterPhase1), bit(afterCopy));
    }
}

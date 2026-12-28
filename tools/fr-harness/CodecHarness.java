import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Proves patch 39 (codec-consumer values) makes the flag-CLEAR path produce
 * exactly what stock produces with the lossless flag SET.
 *
 * The lossless bit 0x9D264599 bit3 has exactly two consumers in the firmware:
 *   site 1 @ 0x15F4CE: writes compression-type halfword 3 (lossless) or 4 (lossy)
 *   site 2 @ 0x15F592: copies codec config block: 0x2E bytes (lossless, mode 0x4630)
 *                      or 0x270 bytes (lossy, mode 0x4420) into the blob cursor
 *
 * Runs one site per invocation and prints canonical outputs so runs can be
 * diffed:
 *   stock + flag=0x08            -> reference (lossless behaviour)
 *   stock + flag=0x00            -> lossy behaviour
 *   patched + flag=0x00          -> must match the reference
 *
 *   java CodecHarness <image> <flagByte> <site 1|2> <objType> <bit2 0|1>
 */
public class CodecHarness {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;
    static final int STOP       = 0x9D380020;

    static final int FLAG_WORD   = 0x9D264599;

    // scratch objects (RAM)
    static final int OBJ         = 0x9D390400;   // codec object (R5)
    static final int STREAM      = 0x9D390800;   // stream/param_1 (R4)
    static final int PARAM       = 0x9D393000;   // obj+0x314 -> big param struct
    static final int CURSOR      = 0x9D392000;   // obj+0x08 -> blob cursor

    static final int SITE1       = 0x0015F4CE;
    static final int SITE2       = 0x0015F592;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }
    static int u16(DebuggableMemory m, int a) { return m.loadUnsigned16(a) & 0xFFFF; }

    public static void main(String[] args) throws Exception {
        String image   = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int flagByte   = args.length > 1 ? Integer.decode(args[1]) : 0x08;
        int site       = args.length > 2 ? Integer.decode(args[2]) : 2;
        int objType    = args.length > 3 ? Integer.decode(args[3]) : 3;
        int bit2       = args.length > 4 ? Integer.decode(args[4]) : 0;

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

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D390000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D390000 + i, 0);

        mem.store8(FLAG_WORD, (byte) flagByte);

        // codec object
        mem.store32(OBJ + 0x04, 0x1000);        // obj+4  = start
        mem.store32(OBJ + 0x08, CURSOR);        // obj+8  = blob cursor
        mem.store32(OBJ + 0x314, PARAM);        // obj+0x314 -> param struct
        mem.store16(OBJ + 0x374, objType);      // obj+0x374 = format (3 = NEF)

        // param struct: known pattern so deltas are visible
        for (int i = 0; i < 0x800; i += 2) mem.store16(PARAM + i, (0xA000 + i) & 0xFFFF);
        mem.store16(PARAM + 0x84, 0x5A5A);                 // value the STH stores
        mem.store16(PARAM + 0x106, (bit2 != 0) ? 0x0004 : 0x0000);  // BTSTH #0x2 selects table

        // blob cursor region: known fill
        for (int i = 0; i < 0x300; i++) mem.store8(CURSOR + i, 0xCC);

        // stream helper stub
        mem.store16(0x0015BA1E, 0x9720);   // RET
        mem.store16(0x0015BA32, 0x9720);   // RET

        // trampoline: call site with R4=STREAM, R5=OBJ
        int p = TRAMP;
        mem.store16(p, 0x9F84); mem.store32(p + 2, STREAM); p += 6;   // LDI:32 #STREAM,R4
        mem.store16(p, 0x9F85); mem.store32(p + 2, OBJ);    p += 6;   // LDI:32 #OBJ,R5
        mem.store16(p, 0x9F8C); mem.store32(p + 2, site == 1 ? SITE1 : SITE2); p += 6;
        mem.store16(p, 0x971C); p += 2;                                 // CALL @R12
        mem.store16(p, 0xE0FE);                                         // BRA self

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(TRAMP + 0x14, null));
        try { emu.play(); } catch (Throwable t) { }

        String name = new File(image).getName();
        if (site == 1) {
            int v = u16(mem, STREAM + 8);
            System.out.printf("%-22s flag=0x%02X site1 obj=%d -> compression=%d  (stream+8=0x%04X)%n",
                    name, flagByte, objType, v, v);
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 0x30; i++) sb.append(String.format("%02x", u8(mem, CURSOR + i)));
            int cursorAfter = mem.load32(OBJ + 0x08);
            int sth = u16(mem, CURSOR + 0x232);
            System.out.printf("%-22s flag=0x%02X site2 obj=%d bit2=%d -> mode=0x%02X%02X cursor=0x%X sth@+0x232=0x%04X%n",
                    name, flagByte, objType, bit2,
                    u8(mem, CURSOR), u8(mem, CURSOR + 1), cursorAfter, sth);
            System.out.printf("    block[0:0x30]: %s%n", sb);
        }
    }
}

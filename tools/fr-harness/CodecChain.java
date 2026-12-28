import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * What does the ENCODER receive? Runs the real code, with a step watchdog so
 * nothing can hang:
 *   phase 1: site 2 @ 0x15F592 writes the codec config block at the cursor
 *   phase 2: selector @ 0x186776 reads block[0] -> lossless init 0x18679E
 *            or lossy init 0x1867EC
 *
 *   java CodecChain <image> <flagByte> <bit2 0|1>
 */
public class CodecChain {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;

    static final int FLAG_WORD  = 0x9D264599;

    static final int OBJ        = 0x9D390400;
    static final int STREAM     = 0x9D390800;
    static final int STATE      = 0x9D390C00;
    static final int PARAM      = 0x9D393000;
    static final int CURSOR     = 0x9D392000;
    static final int HUF1       = 0x9D394000;
    static final int HUF2       = 0x9D394100;

    static final int SITE2      = 0x0015F592;
    static final int SELECTOR   = 0x00186776;
    static final int INIT_LOSS  = 0x0018679E;
    static final int INIT_LOSY  = 0x001867EC;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }
    static int u16(DebuggableMemory m, int a) { return m.loadUnsigned16(a) & 0xFFFF; }

    static String runLimited(FrEmulator emu, FrCPUState cpu, int maxSteps) {
        int[] recent = new int[8];
        try {
            for (int i = 0; i < maxSteps; i++) {
                recent[i & 7] = cpu.getPc();
                Object bc = emu.onClockTick();
                if (bc != null) return String.format("STOP at pc=0x%06X after %d steps (%s)",
                        cpu.getPc(), i + 1, bc.getClass().getSimpleName());
            }
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < 8; k++) sb.append(String.format("0x%06X ", recent[(k + 1) & 7]));
            return String.format("LIMIT after %d steps, pc=0x%06X, tail: %s", maxSteps, cpu.getPc(), sb);
        } catch (Throwable t) {
            return String.format("EXC %s at pc=0x%06X", t.getClass().getSimpleName(), cpu.getPc());
        }
    }

    public static void main(String[] args) throws Exception {
        String image   = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        int flagByte   = args.length > 1 ? Integer.decode(args[1]) : 0x08;
        int bit2       = args.length > 2 ? Integer.decode(args[2]) : 0;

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

        mem.store32(OBJ + 0x04, 0x1000);
        mem.store32(OBJ + 0x08, CURSOR);
        mem.store32(OBJ + 0x314, PARAM);
        mem.store16(OBJ + 0x374, 3);

        for (int i = 0; i < 0x800; i += 2) mem.store16(PARAM + i, (0xA000 + i) & 0xFFFF);
        mem.store16(PARAM + 0x84, 0x5A5A);
        mem.store16(PARAM + 0x106, (bit2 != 0) ? 0x0004 : 0x0000);

        for (int i = 0; i < 0x400; i++) mem.store8(CURSOR + i, 0xCC);

        for (int i = 0; i < 0x40; i += 4) mem.store32(STATE + i, 0);
        mem.store32(STATE + 0x18, HUF1);
        mem.store32(STATE + 0x1C, HUF2);
        mem.store32(STATE + 0x30, HUF1);
        mem.store32(STATE + 0x34, HUF2);
        mem.store32(STATE + 0x38, HUF1);
        mem.store32(STATE + 0x3C, HUF2);

        String name = new File(image).getName();

        // ---- phase 1: site 2 ----
        int pc = TRAMP;
        mem.store16(pc, 0x9F84); mem.store32(pc + 2, STREAM); pc += 6;
        mem.store16(pc, 0x9F85); mem.store32(pc + 2, OBJ);    pc += 6;
        mem.store16(pc, 0x9F8C); mem.store32(pc + 2, SITE2);  pc += 6;
        mem.store16(pc, 0x971C); pc += 2;
        mem.store16(pc, 0xE0FE);
        int stop1 = pc;

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, stop1);
        mem.store16(stop1, 0xE0FE);
        cpu.setPc(TRAMP);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(stop1, null));
        String s1 = runLimited(emu, cpu, 400000);

        int modeWord = u16(mem, CURSOR);
        int lenField = u16(mem, CURSOR + 0x0A);
        StringBuilder blk = new StringBuilder();
        for (int i = 0; i < 0x10; i++) blk.append(String.format("%02x", u8(mem, CURSOR + i)));
        System.out.printf("%-22s flag=0x%02X bit2=%d | block[0]=0x%04X len@+0x0A=0x%04X cursor=0x%X sth@+0x232=0x%04X%n",
                name, flagByte, bit2, modeWord, lenField, mem.load32(OBJ + 0x08), u16(mem, CURSOR + 0x232));
        System.out.printf("    block[0:0x10]=%s%n    site2: %s%n", blk, s1);
        System.out.flush();

        // ---- phase 2: selector ----
        int p2 = TRAMP + 0x40;
        mem.store16(p2, 0x9F84); mem.store32(p2 + 2, STATE); p2 += 6;
        mem.store16(p2, 0x9F85); mem.store32(p2 + 2, CURSOR); p2 += 6;
        mem.store16(p2, 0x9F86); mem.store32(p2 + 2, OBJ + 0x90); p2 += 6;
        mem.store16(p2, 0x9F8C); mem.store32(p2 + 2, SELECTOR); p2 += 6;
        mem.store16(p2, 0x971C); p2 += 2;
        mem.store16(p2, 0xE0FE);
        int stop2 = p2;

        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, stop2);
        mem.store16(stop2, 0xE0FE);
        cpu.setPc(TRAMP + 0x40);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(INIT_LOSS, null));
        emu.addBreakCondition(new BreakPointCondition(INIT_LOSY, null));
        emu.addBreakCondition(new BreakPointCondition(stop2, null));
        String s2 = runLimited(emu, cpu, 400000);
        String which = (cpu.getPc() == INIT_LOSS) ? "LOSSLESS-INIT"
                     : (cpu.getPc() == INIT_LOSY)  ? "LOSSY-INIT"
                     : (cpu.getPc() == stop2)      ? "returned-direct"
                     : "unknown";
        System.out.printf("    selector: %s  -> %s%n", s2, which);

        if (which.startsWith("LOSS")) {
            cpu.setPc(cpu.getPc());           // stay on the init entry
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(stop2, null));
            String s3 = runLimited(emu, cpu, 400000);
            System.out.printf("    init run: %s   return R4=%d   state+0x10=0x%04X%n",
                    s3, cpu.getReg(4), u16(mem, STATE + 0x10));
        }
        System.out.flush();
    }
}

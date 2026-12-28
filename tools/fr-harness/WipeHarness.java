import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * Does the capture-path copy at 0x1B20FA wipe the lossless bit?
 *
 * That thunk copies 0x1B bytes from 0x9D2645A0 to 0x9D264585. The lossless
 * byte 0x9D264599 sits at dest+0x14, sourced from 0x9D2645B4. So if this runs
 * after the bit is set, and 0x9D2645B4 bit3 is clear, the bit is destroyed.
 *
 * Test: set bit 3, then run the copy, then report.
 *
 *   java WipeHarness <srcByteValue> <runCopy 0|1> <bitSet 0|1>
 */
public class WipeHarness {

    static final String IMAGE = System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;
    static final int SENTINEL   = 0x9D38FFF0;

    static final int FLAG_WORD   = 0x9D264599;
    static final int BLOCK_DEST  = 0x9D264585;
    static final int BLOCK_SRC   = 0x9D2645A0;

    static int u8(DebuggableMemory m, int a) { return m.loadUnsigned8(a) & 0xFF; }

    public static void main(String[] args) throws Exception {
        int srcByte  = args.length > 0 ? Integer.decode(args[0]) : 0x00;
        boolean runCopy = args.length > 1 ? Integer.decode(args[1]) != 0 : true;
        boolean setBit  = args.length > 2 ? Integer.decode(args[2]) != 0 : true;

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

        mem.map(0x9D260000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D260000 + i, 0);
        mem.map(0x9D290000, 0x10000, true, true, true);
        for (int i = 0; i < 0x10000; i += 4) mem.store32(0x9D290000 + i, 0);

        // source block: 0x1B bytes, byte at +0x14 is the one that lands on 0x9D264599
        for (int i = 0; i < 0x1B; i++) mem.store8(BLOCK_SRC + i, 0x00);
        mem.store8(BLOCK_SRC + 0x14, srcByte);

        if (setBit) mem.store8(FLAG_WORD, (byte) (u8(mem, FLAG_WORD) | 0x08));

        // trampoline: optionally call 0x1B20FA (the copy thunk body), then sentinel
        int pc = TRAMP;
        if (runCopy) {
            mem.store16(pc, 0x9F8C); mem.store32(pc + 2, 0x001B20FA); pc += 6; // LDI:32 #copy,R12
            mem.store16(pc, 0x971C); pc += 2;                                  // CALL @R12
        }
        mem.store16(pc, 0xE0FE);                                                // BRA self
        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, SENTINEL);
        mem.store16(SENTINEL, 0xE0FE);

        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(SENTINEL, null));
        try { emu.play(); } catch (Throwable t) { }

        int flag = u8(mem, FLAG_WORD);
        System.out.printf("srcByte=0x%02X copy=%s setBit=%s -> flag=0x%02X bit3=%s  (pc=0x%06X)%n",
                srcByte, runCopy, setBit, flag,
                (((flag >> 3) & 1) == 1 ? "SET(LOSSLESS)" : "clear"), cpu.getPc());
    }
}

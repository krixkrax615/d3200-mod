import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;
import java.util.*;

/**
 * DecodeLoopProof: run the REAL decode_cc task loop (0x71A18) with a
 * MODELLED KERNEL (stub of the wait-flag helper 0x24D452) and a MODELLED CODEC
 * (pushes completed picture indices into the result ring 0x9D313628,
 * optionally dropping every second one to mimic the camera behaviour).
 *
 * Purpose: answer "can the emulator run the decode task loop with a modelled
 * codec?" and see whether the alternating-loss shape is reproducible in
 * firmware code alone. Read-only: no firmware image is written, nothing is
 * flashed, no USB/SD/git.
 *
 *   java DecodeLoopProof <image> <ALL|ALT|NONE>
 *     ALL = codec returns every frame; ALT = returns every second; NONE = none
 */
public class DecodeLoopProof {
    static final int BASE = 0x40000, STOP = 0x9D380020, SP0 = 0x9D390000;
    static final int WAIT_HELPER = 0x24D452;      // EventPtr_WaitFlag_OR, stubbed
    static final int RING_PTR = 0x9D313628;        // pointer to 21-entry result ring
    static final int REC_PTR  = 0x9D31364C;        // pointer to result records (0x60 stride)
    static final int RING = 0x9D313800;            // modelled ring memory
    static final int REC  = 0x9D313900;            // modelled record memory
    static final int DESC = 0x9D290998;            // 4 GOP descriptors, 0x3E0 stride

    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;
    static int writeIdx = 0, submitted = 0, returned = 0, drops = 0;
    static String codecMode = "ALL";

    /** Model the codec: at each decode_cc loop top, optionally deliver one result. */
    static void codecTick() {
        submitted++;
        boolean deliver = codecMode.equals("ALL") ||
                         (codecMode.equals("ALT") && (submitted % 2 == 0));
        if (!deliver) { drops++; return; }
        int idx = writeIdx % 21;
        mem.store32(RING + idx*4, idx);            // ring entry = picture index
        mem.store8(REC + idx*0x60 + 4, 1);         // valid bit at +4 (BYTE - 0x89E54 uses LDUB @(4,R0))
        mem.store32(REC + idx*0x60 + 0xC, submitted); // PTS at +0xC
        writeIdx++;
        mem.store32(RING + 0x54, writeIdx % 21);  // write index
        returned++;
    }

    public static void main(String[] args) throws Exception {
        String image = args.length>0 ? args[0]
            : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        codecMode = args.length>1 ? args[1] : "ALL";

        mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), BASE, false);
        cpu = new FrCPUState(0x9D380000);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu); plat.setMemory(mem);
        emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        for (int b : new int[]{0x9D240000,0x9D260000,0x9D280000,0x9D290000,
                              0x9D2F0000,0x9D310000,0x9D320000,0x9D380000,
                              0x9D390000,0x68000000,0x50000000,0x50010000})
            mem.map(b, 0x10000, true, true, true);
        for (int b : new int[]{0x9D240000,0x9D260000,0x9D280000,0x9D290000,
                              0x9D2F0000,0x9D310000,0x9D320000,0x9D380000,
                              0x9D390000,0x68000000})
            for (int i=0;i<0x10000;i+=4) mem.store32(b+i,0);

        // NOP all INT #0x40 (the harness cannot service the real kernel's task switch)
        int nops=0;
        for (int a=BASE;a<BASE+0x220000;a+=2)
            if ((mem.loadUnsigned16(a)&0xFFFF)==0x1F40) { mem.store16(a,0x9FA0); nops++; }
        System.out.println("[NOP_INT] "+nops);

        // MODELLED KERNEL: stub 0x24D452 to write flag word 0 to [R4] and return 0.
        // FR bytes: 9F80 00000000 (LDI:32 #0,R0); 1440 (ST R0,@R4); C004 (LDI:8 #0,R4); 9720 (RET)
        int[] stub = {0x9F80,0x0000,0x0000,0x1440,0xC004,0x9720};
        for (int i=0;i<stub.length;i++) mem.store16(WAIT_HELPER+i*2,stub[i]);
        System.out.println("[KERNEL] stubbed wait helper 0x"+Integer.toHexString(WAIT_HELPER));
        // Other kernel/RTOS helpers that would enter the task scheduler (0x1E0B62 loop):
        // 0x6AB34 lock helper, 0x24D63C post-success flag helper, 0x197C28 logger (already a stub).
        for (int f : new int[]{0x6AB34, 0x24D63C}) {
            mem.store16(f, 0xC004);   // LDI:8 #0,R4  (return 0)
            mem.store16(f+2, 0x9720);// RET
        }
        System.out.println("[KERNEL] stubbed lock/flag helpers 0x6AB34, 0x24D63C");

        // MODELLED CODEC state: ring + records
        mem.store32(RING_PTR, RING);
        mem.store32(REC_PTR, REC);
        mem.store32(RING+0x54, 0);   // write index
        mem.store32(RING+0x60, 0);   // read index
        // no state-2 GOP descriptors -> PTS match will fail, loop continues
        for (int i=0;i<4;i++) mem.store32(DESC+i*0x3E0, 0);

        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);
        cpu.setPc(0x71A18);          // decode_cc entry
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));

        int steps = 60000;
        int[] watch = {0x71A40,0x71AC4,0x71AD6,0x71ADA,0x71AF2,0x71AF6,0x71B06,
                       0x71C2C,0x6A81C,0x893E2,0x89E54,0x71C0A,0x7241C,0x71C6E,
                       0x71B4C,0x71BFC};
        Map<Integer,Integer> visits = new HashMap<>();
        Map<Integer,Integer> r4at = new HashMap<>();
        String result="";
        try {
            for (int i=0;i<steps;i++) {
                int pc = cpu.getPc();
                if (pc == 0x71A40) codecTick();
                if (pc == 0x71AD6) r4at.merge(cpu.getReg(4),1,Integer::sum);
                Object bc = emu.onClockTick();
                for (int w : watch) if (cpu.getPc()==w) visits.merge(w,1,Integer::sum);
                if (bc!=null) { result=String.format("STOP pc=0x%06X after %d",cpu.getPc(),i+1); break; }
            }
            if (result.isEmpty()) result=String.format("LIMIT %d steps pc=0x%06X",steps,cpu.getPc());
        } catch (Throwable t) {
            result=String.format("EXC %s pc=0x%06X",t.getClass().getSimpleName(),cpu.getPc());
        }
        System.out.println("[RUN] "+result);
        System.out.printf("[CODEC] mode=%s loop-iterations=%d delivered=%d dropped=%d writeIdx=%d%n",
            codecMode,submitted,returned,drops,writeIdx);
        System.out.println("[LOOP] visits:");
        for (int w : watch) System.out.printf("   0x%06X : %d%n",w,visits.getOrDefault(w,0));
        System.out.println("[RING] readIdx="+mem.load32(RING+0x60)+" writeIdx="+mem.load32(RING+0x54));
        System.out.println("[DIAG] R4 value histogram at 0x71AD6:");
        r4at.entrySet().stream().sorted((a,b)->b.getValue()-a.getValue()).limit(12)
            .forEach(e->System.out.printf("   R4=0x%08X : %d%n",e.getKey(),e.getValue()));
    }
}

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
 * DescMatchProof: run the REAL decode_cc task loop (0x71A18) with a modelled
 * kernel + codec, and craft a state-2 GOP descriptor with a matching PTS so the
 * returned-picture store (0x71B06), descriptor scan (0x71B4C-0x71BFC) and
 * cleanup (0x71C6E) are actually reached by firmware code.
 *
 * Setup is copied from DecodeLoopProof.java (READ-ONLY reference). All stubs
 * are in emulator memory only: no firmware image is written, no patch/build,
 * no flash, no SD/USB, no commit/push.
 *
 *   java DescMatchProof <image> [mode]
 *     mode omitted = run all modes in one report.
 *   DIAG     : original DecodeLoopProof model (valid "bit" written as a 32-bit
 *              BE word at rec+4, ring value = ring position, no descriptors).
 *   BYTE     : DIAG but valid bit written as a BYTE at rec+4 (0x89E54 LDUB).
 *   FIXED    : 0..8 picture indices, byte valid bit, constant PTS, one
 *              state-2 descriptor with a matching PTS table entry.
 *   MISMATCH : FIXED but descriptor PTS != delivered PTS (control).
 *   REARM    : FIXED but descriptor re-armed at each loop top (shows repeated
 *              cleanup; models the submit side re-issuing the GOP).
 */
public class DescMatchProof {
    static final int BASE = 0x40000, STOP = 0x9D380020, SP0 = 0x9D390000;
    static final int WAIT_HELPER = 0x24D452;      // EventPtr_WaitFlag_OR, stubbed
    static final int RING_PTR = 0x9D313628;       // pointer to 21-entry result ring
    static final int REC_PTR  = 0x9D31364C;       // pointer to result records (0x60 stride)
    static final int RING = 0x9D313800;           // modelled ring memory
    static final int REC  = 0x9D313900;           // modelled record memory
    static final int DESC = 0x9D290998;           // 4 GOP descriptors, 0x3E0 stride
    static final int OUTBUF = 0x9D290820;         // returned-picture store base
    static final int STRIDE = 0x3E0;
    static final int PTS    = 0x0000D320;         // crafted PTS, matches [DESC+0x278]
    static final int BADPTS = 0x0000BEEF;         // control: deliberately mismatching PTS

    static DebuggableMemory mem; static FrCPUState cpu; static FrEmulator emu;
    static int writeIdx = 0, submitted = 0, returned = 0;
    static String mode = "DIAG";
    static Map<Integer,Integer> visits, execVisits, r4at, popRet, getterRet, getterIdx;
    static List<String> clears;
    static Map<Integer,Integer> cmpPts, cmpDescPts;
    static List<String> cleanupEvents;

    /** Model the codec: deliver one completed picture at each decode_cc loop top. */
    static void codecTick() {
        submitted++;
        int slot = writeIdx % 21;             // ring position (21 entries, +0x54/+0x60)
        int idx;
        if (mode.equals("DIAG") || mode.equals("BYTE"))
            idx = slot;                       // original harness: value == ring position (0..20)
        else
            idx = returned % 9;               // real getter 0x89E54 requires idx < 9
        mem.store32(RING + slot*4, idx);      // ring entry = picture index
        if (mode.equals("DIAG"))
            mem.store32(REC + idx*0x60 + 4, 1);  // BUG: 32-bit BE word -> byte at +4 is 0
        else
            mem.store8(REC + idx*0x60 + 4, 1);   // valid bit: LDUB @(4,R0) & 1
        int pts = (mode.equals("DIAG") || mode.equals("BYTE")) ? submitted : PTS;
        mem.store32(REC + idx*0x60 + 0xC, pts);  // PTS at rec+0xC
        writeIdx++;
        mem.store32(RING + 0x54, writeIdx % 21); // write index
        returned++;
        if (mode.equals("REARM")) armDescriptor(PTS);
    }

    /** Craft GOP descriptor 0: state=2, one frame, PTS table, one pending entry. */
    static void armDescriptor(int pts) {
        mem.store32(DESC, 2);                 // +0x000 state = 2
        mem.store32(DESC + 0x18, 1);          // +0x018 frame count
        mem.store32(DESC + 0x278, pts);       // +0x278 + j*4 PTS table (j=0)
        mem.store32(DESC + 0x368, 1);         // +0x368 + j*4 pending flag (j=0)
    }

    static void hist(Map<Integer,Integer> m, int v) { m.merge(v, 1, Integer::sum); }
    static String histStr(Map<Integer,Integer> m) {
        StringBuilder sb = new StringBuilder();
        m.entrySet().stream().sorted((a,b)->b.getValue()-a.getValue()).limit(12)
            .forEach(e->sb.append(String.format("0x%08X:%d ",e.getKey(),e.getValue())));
        return sb.toString().trim();
    }

    static void setup(String image) throws Exception {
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

        // NOP all INT #0x40 in emulator memory only (kernel task switch not modelled)
        int nops=0;
        for (int a=BASE;a<BASE+0x220000;a+=2)
            if ((mem.loadUnsigned16(a)&0xFFFF)==0x1F40) { mem.store16(a,0x9FA0); nops++; }

        // MODELLED KERNEL: 0x24D452 writes flag word 0 to [R4] and returns 0.
        int[] stub = {0x9F80,0x0000,0x0000,0x1440,0xC004,0x9720};
        for (int i=0;i<stub.length;i++) mem.store16(WAIT_HELPER+i*2,stub[i]);
        for (int f : new int[]{0x6AB34, 0x24D63C}) {
            mem.store16(f, 0xC004);   // LDI:8 #0,R4 (return 0)
            mem.store16(f+2, 0x9720);// RET
        }

        // MODELLED CODEC: ring + records
        mem.store32(RING_PTR, RING);
        mem.store32(REC_PTR, REC);
        mem.store32(RING+0x54, 0);   // write index
        mem.store32(RING+0x60, 0);   // read index
        for (int i=0;i<4;i++) mem.store32(DESC+i*STRIDE, 0);  // state 0

        if (mode.equals("FIXED") || mode.equals("REARM")) armDescriptor(PTS);
        if (mode.equals("MISMATCH")) armDescriptor(BADPTS);

        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);
        cpu.setPc(0x71A18);          // decode_cc entry
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));
    }

    static void run(String image, String m) throws Exception {
        mode = m;
        writeIdx = submitted = returned = 0;
        visits = new HashMap<>(); execVisits = new HashMap<>();
        r4at = new HashMap<>(); popRet = new HashMap<>();
        getterRet = new HashMap<>(); getterIdx = new HashMap<>();
        clears = new ArrayList<>(); cmpPts = new HashMap<>(); cmpDescPts = new HashMap<>();
        cleanupEvents = new ArrayList<>();
        setup(image);

        int steps = 60000;
        int[] watch = {0x71A40,0x71AC4,0x71AD6,0x71ADA,0x71AF2,0x71AF6,0x71B06,
                       0x71B4C,0x71B88,0x71BFC,0x71BEE,0x71BE2,0x71C6E,0x71C8E,
                       0x71C2C,0x71C56,0x6A81C,0x893E2,0x89E54,0x71C0A,0x7241C};
        String result="";
        try {
            for (int i=0;i<steps;i++) {
                int pc = cpu.getPc();
                if (pc == 0x71A40) codecTick();
                // DIAGNOSTIC: value returned by 0x71C2C (get-result wrapper)
                if (pc == 0x71AD6) hist(r4at, cpu.getReg(4));
                // Which value did 0x893E2 (pop) return into 0x6A81C's R8?
                if (pc == 0x6A836) hist(popRet, cpu.getReg(4));
                // Which value did 0x89E54 (getter) return?
                if (pc == 0x6A84C) hist(getterRet, cpu.getReg(4));
                // Which picture index was passed to 0x89E54?
                if (pc == 0x89E5A) hist(getterIdx, cpu.getReg(4));
                // Record the descriptor pending-flag clear at 0x71B8A: ST R0,@(R13,R8)
                if (pc == 0x71B8A) {
                    int a = cpu.getReg(8) + cpu.getReg(13);
                    if (clears.size()<6) clears.add(String.format("0x%08X old=%d",a,mem.load32(a)));
                }
                // Values compared at 0x71B7A (CMP R1,R0): R0=[R14-0x14] returned PTS,
                // R1=[desc+0x278+j*4] crafted PTS table entry.
                if (pc == 0x71B7A) { hist(cmpPts, cpu.getReg(0)); hist(cmpDescPts, cpu.getReg(1)); }
                // Cleanup call 0x71C6E argument (descriptor index in R4), and the
                // RET:D delay slot at 0x71C8E that stores 0 to [desc+0].
                if (pc == 0x71C6E && cleanupEvents.size()<6)
                    cleanupEvents.add(String.format("0x71C6E R4=%d",cpu.getReg(4)));
                if (pc == 0x71C8E && cleanupEvents.size()<6)
                    cleanupEvents.add(String.format("0x71C8E R0=0x%08X",cpu.getReg(0)));
                Object bc = emu.onClockTick();
                for (int w : watch) if (cpu.getPc()==w) visits.merge(w,1,Integer::sum);
                // Only count an arrival when an instruction actually executed this
                // tick (multi-cycle instructions make onClockTick() skip ticks).
                if (cpu.getPc()!=pc)
                    for (int w : watch) if (cpu.getPc()==w) execVisits.merge(w,1,Integer::sum);
                if (bc!=null) { result=String.format("STOP pc=0x%06X after %d",cpu.getPc(),i+1); break; }
            }
            if (result.isEmpty()) result=String.format("LIMIT %d steps pc=0x%06X",steps,cpu.getPc());
        } catch (Throwable t) {
            result=String.format("EXC %s pc=0x%06X",t.getClass().getSimpleName(),cpu.getPc());
        }

        System.out.println("========== MODE "+m+" ==========");
        System.out.println("[RUN] "+result);
        System.out.printf("[CODEC] loop-tops=%d delivered=%d writeIdx=%d%n",submitted,returned,writeIdx);
        System.out.println("[LOOP] visits:");
        for (int w : watch) System.out.printf("   0x%06X : %d%n",w,visits.getOrDefault(w,0));
        System.out.println("[EXEC] visits (instruction actually executed, no skipped-cycle ticks):");
        int[] req = {0x71A40,0x71C2C,0x893E2,0x89E54,0x71B06,0x71B4C,0x71BFC,0x71C6E};
        for (int w : req) System.out.printf("   0x%06X : %d%n",w,execVisits.getOrDefault(w,0));
        System.out.println("[DIAG] R4 @0x71AD6 (= 0x71C2C return): "+histStr(r4at));
        System.out.println("[DIAG] pop 0x893E2 return @0x6A836: "+histStr(popRet));
        System.out.println("[DIAG] getter 0x89E54 return @0x6A84C: "+histStr(getterRet));
        System.out.println("[DIAG] getter 0x89E54 index @0x89E5A: "+histStr(getterIdx));
        System.out.println("[DIAG] pending-flag clear events (first 6): "+clears);
        System.out.println("[DIAG] compared returned-PTS values: "+histStr(cmpPts));
        System.out.println("[DIAG] compared descriptor-PTS values: "+histStr(cmpDescPts));
        System.out.println("[DIAG] cleanup events (first 6): "+cleanupEvents);
        System.out.printf("[STATE] ring read=%d write=%d%n",mem.load32(RING+0x60),mem.load32(RING+0x54));
        System.out.printf("[STATE] desc0 state=%d +4=%d +8=%d +0xC=%d count(+0x18)=%d%n",
            mem.load32(DESC),mem.load32(DESC+4),mem.load32(DESC+8),mem.load32(DESC+0xC),
            mem.load32(DESC+0x18));
        System.out.printf("[STATE] desc0 +0x278=0x%08X +0x368=%d%n",
            mem.load32(DESC+0x278),mem.load32(DESC+0x368));
        System.out.printf("[STATE] [0x9D290820+4]=%d  store[0]=%d store[4]=0x%08X store[8]=0x%08X%n",
            mem.load32(OUTBUF+4),mem.load32(OUTBUF+0x14),mem.load32(OUTBUF+0x18),
            mem.load32(OUTBUF+0x1C));
    }

    public static void main(String[] args) throws Exception {
        String image = args.length>0 ? args[0]
            : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        String[] modes = args.length>1 ? new String[]{args[1]}
            : new String[]{"DIAG","BYTE","FIXED","MISMATCH","REARM"};
        for (String m : modes) run(image, m);
    }
}

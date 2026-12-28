import com.nikonhacker.disassembly.StatementContext;
import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.Emulator;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;
import java.lang.reflect.Field;
import java.util.*;

/**
 * DispTaskProof: cooperative two-task run of the REAL decode_cc (0x71A18) and
 * the REAL decode_disp (0x71C90) on ONE FrEmulator / FrCPUState, sharing one
 * DebuggableMemory.
 *
 * Read-only analysis tooling: nothing is written to the firmware image on disk,
 * no build/flash/SD/USB/git. Stubs live in emulator memory only.
 *
 *   java DispTaskProof <image> <ALL|ALT|ONE|NONE> [sliceTicks] [maxSlices]
 *
 *   ALL  = codec returns every submitted frame
 *   ALT  = codec returns every second submitted frame
 *   ONE  = codec drops exactly one frame (PTS 32), then returns all
 *   NONE = codec returns nothing
 *
 * This is item 2 of the 4-item emulator experiment: reach the exit-code-3 path
 * 0x7241C ("WARNING## decode_disp: retry count over (slow media)") with the
 * display task scheduled alongside decode_cc, then check whether a single lost
 * frame provokes the camera's "every other submitted frame lost" pattern.
 */
public class DispTaskProof {
    // ---- harness / image -------------------------------------------------
    static final int BASE = 0x40000;
    static final int STOP_CC = 0x9D380020, STOP_DISP = 0x9D380024;
    static final int SP_CC = 0x9D390000, SP_DISP = 0x9D388000;
    static final int WAIT_HELPER = 0x24D452;

    // ---- code addresses (verified in d3200-b1-full.asm) ------------------
    static final int CC_ENTRY = 0x71A18, CC_LOOP = 0x71A40, CC_STORE = 0x71B06;
    static final int DISP_ENTRY = 0x71C90, DISP_LOOP = 0x71DCA;
    static final int RETRY_SITE = 0x72402, RETRY_LOG = 0x7241C, RETRY_STORE = 0x7241A;
    static final int EXIT3_STORE = 0x72432, DISP_END = 0x7257E;
    static final int SUCCESS_PATH = 0x7244A, SUCCESS_STORE_PTS = 0x724B2;
    static final int SCAN20 = 0x723C6, DISP_71E62 = 0x71E62, DISP_7272C = 0x7272C;
    static final int EXIT4_DECODE = 0x71EB8, EXIT4_RANGE = 0x71F1A, EXIT4_DRAW = 0x7248E;

    // ---- modelled codec (same memory model as DecodeLoopProof) -----------
    static final int RING_PTR = 0x9D313628, REC_PTR = 0x9D31364C;
    static final int RING = 0x9D313800, REC = 0x9D313900;

    // ---- shared playback state ------------------------------------------
    static final int DISP_TABLE = 0x9D290820;   // 20 entries at +0x14, stride 0xC
    static final int STATE_INIT = 0x9D290938;   // [0x9D290924+0x14] -> jump table 0xD2CCC
    static final int STATE_LIVE = 0x9D290964;   // read at 0x71E64 -> [R14-0x038]
    static final int WANTED_PTS = 0x9D291BBC;   // exact next timestamp wanted
    static final int PLAY_LO = 0x9D290970, PLAY_HI = 0x9D290974;
    static final int EXIT_CODE = 0x9D29096C;

    static DebuggableMemory mem;
    static FrCPUState cpu;
    static FrEmulator emu;
    static StatementContext ctx;

    // two saved contexts: registers 0..21 (NUM_STD_REGISTERS), PC, PS
    static final int NREG = FrCPUState.NUM_STD_REGISTERS; // 22
    static final int[][] savedRegs = new int[2][NREG];
    static final int[] savedPc = new int[2], savedPS = new int[2];

    static String mode = "ALL";
    static int sliceTicks = 400, maxSlices = 6000, submitEvery = 3, liveState = 0;
    static boolean debug = false;
    static int submitted = 0, delivered = 0, dropped = 0, writeIdx = 0, ccSlices = 0;
    static int expectedPts = 1, lostAt = 32, firstLoss = -1;
    static int exitCode = 0, maxRetry = 0, lastRetry = 0, retryAddr = -1;
    static int retryAtGiveUp = -1, retryAtLastScan = -1;
    static int slices = 0, ticksCC = 0, ticksDISP = 0, unsafeSwitches = 0;
    static int nops = 0, breakHits = 0;
    static boolean done = false;
    static String stopReason = "";
    static int dbgGet = 0, dbgRet = 0, dbgScan = 0, exitTail = 0;
    static final int EXIT_TAIL_TICKS = 240;

    static final Map<Integer,Integer> visits = new HashMap<>();
    static final Map<Integer,Integer> visitsCC = new HashMap<>();
    static final Map<Integer,Integer> visitsDISP = new HashMap<>();
    static final List<Integer> deliveredPts = new ArrayList<>();
    static final List<Integer> droppedPts = new ArrayList<>();
    static final List<Integer> observedPts = new ArrayList<>(); // PTS seen by decode_cc at 0x71B06
    static final List<Integer> displayPts = new ArrayList<>();  // PTS consumed by decode_disp

    static final int[] WATCH = {
        CC_LOOP, 0x71AC4, 0x71AD6, 0x71C2C, 0x6A81C, 0x893E2, 0x89E54,
        CC_STORE, 0x71B4C, 0x71C6E, 0x71C0A,
        DISP_ENTRY, DISP_LOOP, DISP_71E62, 0x71E78, 0x71E96, 0x71EA2,
        EXIT4_DECODE, 0x71EE8, 0x71F04, EXIT4_RANGE,
        SCAN20, RETRY_SITE, RETRY_STORE, RETRY_LOG, EXIT3_STORE,
        SUCCESS_PATH, 0x72470, 0x72478, EXIT4_DRAW, 0x724A0, SUCCESS_STORE_PTS,
        0x72514, DISP_7272C, 0x7286A, DISP_END
    };

    public static void main(String[] args) throws Exception {
        String image = args.length > 0 ? args[0]
            : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        if (args.length > 1) mode = args[1].toUpperCase();
        if (args.length > 2) sliceTicks = Integer.parseInt(args[2]);
        if (args.length > 3) maxSlices = Integer.parseInt(args[3]);
        if (args.length > 4) debug = Boolean.parseBoolean(args[4]);
        if (args.length > 5) liveState = Integer.parseInt(args[5]);
        System.out.printf("[CFG] mode=%s sliceTicks=%d maxSlices=%d submitEvery=%d lostAtPts=%d liveState=%d%n",
            mode, sliceTicks, maxSlices, submitEvery, lostAt, liveState);

        setup(image);
        run();
        report();
    }

    // ---------------------------------------------------------------- setup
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

        // Existing-harness convention: NOP all INT #0x40 in EMULATOR MEMORY ONLY.
        for (int a=BASE; a<BASE+0x220000; a+=2)
            if ((mem.loadUnsigned16(a)&0xFFFF)==0x1F40) { mem.store16(a,0x9FA0); nops++; }
        System.out.println("[KERNEL] NOPed INT #0x40 opcodes in emulator memory: "+nops);

        // Stub 0x24D452 (EventPtr_WaitFlag_OR): [R4]=0, return 0.
        int[] stub = {0x9F80,0x0000,0x0000,0x1440,0xC004,0x9720};
        for (int i=0;i<stub.length;i++) mem.store16(WAIT_HELPER+i*2,stub[i]);
        for (int f : new int[]{0x6AB34, 0x24D63C, 0x725EA, 0x7265C}) {
            mem.store16(f, 0xC004);   // LDI:8 #0,R4  (return 0)
            mem.store16(f+2, 0x9720);// RET
        }
        System.out.println("[KERNEL] stubbed 0x24D452, 0x6AB34, 0x24D63C (modelled kernel)");
        System.out.println("[DISPLAY] stubbed 0x725EA (disp init) and 0x7265C (disp draw helper) to return 0");

        // Landing pads for the two tasks' return addresses (0xE0FE = tight BRA).
        mem.store16(STOP_CC, 0xE0FE); mem.store16(STOP_DISP, 0xE0FE);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP_CC, null));
        emu.addBreakCondition(new BreakPointCondition(STOP_DISP, null));

        // Reflection on FrEmulator.context: used ONLY to detect safe switch
        // points (no pending delayed PC / no leftover multi-cycle instruction).
        Field f = Emulator.class.getDeclaredField("context");
        f.setAccessible(true);
        ctx = (StatementContext) f.get(emu);

        // Modelled codec result ring / records.
        mem.store32(RING_PTR, RING);
        mem.store32(REC_PTR, REC);
        mem.store32(RING+0x54, 0);   // write index
        mem.store32(RING+0x60, 0);   // read index

        // ---- crafted shared state ---------------------------------------
        mem.store32(STATE_INIT, 0);          // jump table 0xD2CCC case 0 -> limit 0x60 (96)
        mem.store32(STATE_LIVE, liveState); // 0xD2D20 case -> select scan (0: 0x72136, 6: 0x723C6)
        mem.store32(0x9D29092C, 1);        // [0x9D290924+8] frame step used at 0x7219A
        mem.store32(WANTED_PTS, 0);        // unused by state 0 (state 6's exact-PTS word)
        mem.store32(DISP_TABLE+4, 1);       // 0x71E92: no "decode count over" path
        mem.store32(DISP_TABLE+0x10, 0);    // current display timestamp
        mem.store32(PLAY_LO, 0);
        mem.store32(PLAY_HI, 0xFFFFFFFF);   // 0x71EE8-0x71F02 play range check passes
        mem.store32(0x9D291BB4, 0);
        mem.store32(0x9D291BB8, 0);
        mem.store32(0x9D291BC0, 0);
        mem.store32(0x9D290948, 0);         // 0x7281E / 0x728F0 / 0x7286A early-return
        mem.store32(EXIT_CODE, 0);
        for (int i=0;i<4;i++) mem.store32(0x9D290998 + i*0x3E0, 0); // no state-2 descriptors
        for (int i=0;i<20;i++) {            // 20 display entries cleared
            mem.store32(DISP_TABLE+0x14+i*0xC, 0);
            mem.store32(DISP_TABLE+0x14+i*0xC+4, 0);
            mem.store32(DISP_TABLE+0x14+i*0xC+8, 0);
        }
        // Diagnostic: byte order of store32 in this memory model.
        mem.store32(0x9D380100, 1);
        System.out.println("[MEM] store32(1) byte0="+mem.loadUnsigned8(0x9D380100)
            +" (0 = big-endian store32)");
        mem.store32(0x9D380100, 0);

        // ---- initial task contexts --------------------------------------
        int initialPS = cpu.getPS();
        for (int t=0;t<2;t++) {
            int sp = (t==0) ? SP_CC : SP_DISP;
            int rp = (t==0) ? STOP_CC : STOP_DISP;
            for (int i=0;i<NREG;i++) savedRegs[t][i]=0;
            savedRegs[t][FrCPUState.TBR] = 0xDFC00;
            savedRegs[t][FrCPUState.RP]  = rp;
            savedRegs[t][FrCPUState.SP]  = sp;
            savedRegs[t][FrCPUState.SSP] = sp;
            savedRegs[t][FrCPUState.USP] = sp;
            savedPc[t] = (t==0) ? CC_ENTRY : DISP_ENTRY;
            savedPS[t] = initialPS;
        }
        System.out.printf("[TASKS] cc pc=0x%06X sp=0x%08X rp=0x%08X | disp pc=0x%06X sp=0x%08X rp=0x%08X%n",
            savedPc[0], SP_CC, STOP_CC, savedPc[1], SP_DISP, STOP_DISP);
        System.out.printf("[STATE] initState=%d (retry limit 0x60) liveState=%d wantedPTS=%d exitCode=%d%n",
            mem.load32(STATE_INIT), mem.load32(STATE_LIVE), mem.load32(WANTED_PTS), mem.load32(EXIT_CODE));
    }

    // ------------------------------------------------------- context switch
    static void save(int t) {
        for (int i=0;i<NREG;i++) savedRegs[t][i] = cpu.getReg(i);
        savedPc[t] = cpu.getPc();
        savedPS[t] = cpu.getPS();
    }
    static void restore(int t) {
        cpu.setPS(savedPS[t], false);       // CCR (incl. S -> SP alias), SCR, ILM
        for (int i=0;i<NREG;i++) cpu.setReg(i, savedRegs[t][i]);
        cpu.setPc(savedPc[t]);
    }
    /** Only switch when no delayed PC and no leftover cycle increment. */
    static boolean safe() {
        return ctx.nextPc == null && ctx.cycleIncrement <= 1
            && ctx.nextReturnAddress == null && ctx.nextReturnAddressTargetRegister == null;
    }

    // -------------------------------------------------------------- codec
    /** Drive the modelled codec BETWEEN slices: one submission per cc slice. */
    static void codecTick(int justRanTask) {
        if (justRanTask != 0) return;         // submissions tied to decode_cc slices
        if (++ccSlices % submitEvery != 0) return; // pace the modelled reader
        submitted++;
        int pts = submitted - 1;           // PTS 0,1,2,... (display starts at current PTS 0)
        boolean deliver;
        switch (mode) {
            case "ALT":  deliver = (submitted % 2 == 0); break;
            case "ONE":  deliver = (pts != lostAt);       break;
            case "NONE": deliver = false;                 break;
            default:     deliver = true;                  break; // ALL
        }
        if (!deliver) {
            dropped++;
            droppedPts.add(pts);
            if (firstLoss < 0) firstLoss = pts;
            return;
        }
        int pic = delivered % 9;              // 0x89E54 requires index < 9
        int slot = writeIdx % 21;
        mem.store32(RING + slot*4, pic);      // ring entry = picture index
        mem.store32(REC + pic*0x60 + 4, 1);  // valid word
        mem.store8 (REC + pic*0x60 + 4, 1);  // valid BYTE read by LDUB @+4 at 0x89E7A
        mem.store32(REC + pic*0x60 + 0xC, pts);  // PTS -> getter dest+8
        mem.store32(REC + pic*0x60 + 0x40, pts); // getter dest+4 -> display entry+4
        writeIdx++;
        mem.store32(RING+0x54, writeIdx % 21);
        delivered++;
        deliveredPts.add(pts);
    }

    // --------------------------------------------------------------- run
    static void run() {
        for (int s=0; s<maxSlices && !done; s++) {
            int t = s & 1;
            restore(t);
            int ticks = 0;
            while (true) {
                int pcBefore = cpu.getPc();
                // pre-tick instrumentation
                if (t==0 && pcBefore==CC_STORE) {
                    int pts = mem.load32(cpu.getReg(FrCPUState.FP) - 0x14); // [R14-0x014] = getter PTS
                    observedPts.add(pts);
                }
                if (debug && t==0 && pcBefore==0x89E7A && dbgGet<8) {
                    int eff = cpu.getReg(0)+cpu.getReg(13);
                    System.out.printf("[DBG/LDUB] eff=0x%08X rawByte=%d recPtr=0x%08X idx=%d%n",
                        eff, mem.loadUnsigned8(eff), mem.load32(REC_PTR), cpu.getReg(4));
                    dbgGet++;
                }
                if (debug && t==0 && pcBefore==0x6A84C && dbgRet<8) {
                    System.out.printf("[DBG/GETTER] R4=0x%08X%n", cpu.getReg(4));
                    dbgRet++;
                }
                if (t==1 && pcBefore==0x724B4) {
                    displayPts.add(mem.load32(DISP_TABLE+0x10)); // new current PTS
                }
                if (t==1 && pcBefore==RETRY_SITE) {
                    retryAtLastScan = mem.load32(cpu.getReg(FrCPUState.FP) - 0x030);
                }
                if (t==1 && pcBefore==RETRY_LOG) {
                    retryAtGiveUp = mem.load32(cpu.getReg(FrCPUState.FP) - 0x030);
                }
                if (debug && t==1 && pcBefore==RETRY_SITE && dbgScan<20) {
                    StringBuilder sb=new StringBuilder();
                    for (int i=0;i<9;i++) sb.append(String.format("[%d]=%d/%d ", i,
                        mem.load32(DISP_TABLE+0x14+i*0xC), mem.load32(DISP_TABLE+0x14+i*0xC+8)));
                    System.out.printf("[DBG/SCAN] slice=%d R11=%d cur=%d wants=%d %s%n",
                        slices, cpu.getReg(11), mem.load32(DISP_TABLE+0x10),
                        mem.load32(DISP_TABLE+0x10)+mem.load32(0x9D29092C), sb);
                    dbgScan++;
                }
                Object bc = null;
                try { bc = emu.onClockTick(); }
                catch (Throwable ex) {
                    stopReason = String.format("EXC %s task=%d pcBefore=0x%06X msg=%s",
                        ex.getClass().getSimpleName(), t, pcBefore, ex.getMessage());
                    done = true; break;
                }
                ticks++;
                if (t==0) ticksCC++; else ticksDISP++;
                int pcAfter = cpu.getPc();
                visit(t, pcAfter);

                if (t==1) {
                    int adr = cpu.getReg(FrCPUState.FP) - 0x030;
                    int v = mem.load32(adr);
                    retryAddr = adr; lastRetry = v;
                    if (v > maxRetry) maxRetry = v;
                }
                int ec = mem.load32(EXIT_CODE);
                if (ec != 0 && exitCode == 0) {
                    exitCode = ec;
                    stopReason = String.format("[EMULATOR] exit code %d written at slice %d, task %d, pc=0x%06X",
                        ec, s, t, pcAfter);
                }
                if (exitCode != 0 && ++exitTail > EXIT_TAIL_TICKS) { done = true; break; }
                if (bc != null) {
                    breakHits++;
                    stopReason = String.format("[EMULATOR] BreakPointCondition at slice %d, task %d, pc=0x%06X",
                        s, t, pcAfter);
                    done = true; break;
                }
                if (ticks >= sliceTicks && safe()) break;
                if (ticks >= sliceTicks+32) { unsafeSwitches++; break; }
            }
            save(t);
            slices = s+1;
            if (done) break;
            codecTick(t);
        }
        if (stopReason.isEmpty())
            stopReason = String.format("[EMULATOR] slice limit %d reached (no exit code)", maxSlices);
    }

    static void visit(int t, int pc) {
        visits.merge(pc, 1, Integer::sum);
        if (t==0) visitsCC.merge(pc, 1, Integer::sum); else visitsDISP.merge(pc, 1, Integer::sum);
    }

    // ------------------------------------------------------------- report
    static void report() {
        System.out.println("[RUN] "+stopReason);
        System.out.printf("[SCHED] slices=%d ticksCC=%d ticksDISP=%d unsafeSwitches=%d breakHits=%d%n",
            slices, ticksCC, ticksDISP, unsafeSwitches, breakHits);
        System.out.printf("[CODEC] mode=%s submitted=%d delivered=%d dropped=%d firstLoss=%s writeIdx=%d%n",
            mode, submitted, delivered, dropped,
            firstLoss<0 ? "none" : String.valueOf(firstLoss), writeIdx);
        System.out.printf("[RESULT] exitCode(0x9D29096C)=%d retryAtLastScan=%d retryAtGiveUp=%d maxRetry(anyFrame)=%d curPTS=%d wantsPTS=%d%n",
            mem.load32(EXIT_CODE), retryAtLastScan, retryAtGiveUp, maxRetry,
            mem.load32(DISP_TABLE+0x10), mem.load32(DISP_TABLE+0x10)+mem.load32(0x9D29092C));
        System.out.println("[VISITS] (address : all / cc / disp)");
        for (int w : WATCH)
            System.out.printf("   0x%06X : %5d / %5d / %5d%n", w,
                visits.getOrDefault(w,0), visitsCC.getOrDefault(w,0), visitsDISP.getOrDefault(w,0));
        System.out.println("[RING] read="+mem.load32(RING+0x60)+" write="+mem.load32(RING+0x54));
        System.out.println("[LOSS] dropped PTS (first 40): "+head(droppedPts,40));
        System.out.println("[OBS ] PTS seen by decode_cc at 0x71B06 (first 40): "+head(observedPts,40));
        System.out.println("[DISP] PTS wanted on display success (first 40): "+head(displayPts,40));
        // Alternating-loss measurement on the OBSERVED result stream: for each
        // submitted PTS, did decode_cc see a result for it?
        Set<Integer> obs = new HashSet<>(observedPts);
        StringBuilder pattern = new StringBuilder();
        int firstObservedLoss = -1, altAfterFirst = 0, lossesAfterFirst = 0, subsAfterFirst = 0;
        int lastLoss = -1, alternating = 0, lossesTotal = 0;
        for (int pts=1; pts<=submitted; pts++) {
            boolean got = obs.contains(pts);
            if (!got) {
                lossesTotal++;
                if (firstObservedLoss<0) firstObservedLoss=pts;
                if (lastLoss>0) { if (pts-lastLoss==2) alternating++; }
                lastLoss=pts;
            }
            if (firstObservedLoss>0 && pts>firstObservedLoss) {
                subsAfterFirst++;
                if (!got) { lossesAfterFirst++; if ((pts-firstObservedLoss)%2==0) altAfterFirst++; }
            }
            if (pts<=64) pattern.append(got ? 'R' : '.');
        }
        System.out.println("[PATTERN] submitted PTS 1..64 (R=result seen by decode_cc, .=no result): "+pattern);
        System.out.printf("[PATTERN] firstObservedLoss=%s lossesTotal=%d lossesAfterFirst=%d subsAfterFirst=%d every-second-after-first=%d consecutive-loss-pairs-spacing-2=%d%n",
            firstObservedLoss<0 ? "none" : String.valueOf(firstObservedLoss),
            lossesTotal, lossesAfterFirst, subsAfterFirst, altAfterFirst, alternating);
        System.out.println("[STOPS] "+stopReason);
    }
    static String head(List<Integer> l, int n) {
        StringBuilder sb=new StringBuilder();
        for (int i=0;i<Math.min(n,l.size());i++) sb.append(l.get(i)).append(i+1<Math.min(n,l.size())?",":"");
        if (l.size()>n) sb.append(" ... (").append(l.size()).append(" total)");
        return sb.toString();
    }
}

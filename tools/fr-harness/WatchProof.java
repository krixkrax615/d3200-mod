import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.memory.listener.MemoryActivityListener;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * WatchProof: a generic WATCHPOINT harness for the FR emulator.
 *
 * Runs real firmware code from a chosen PC with a crafted state, and installs a
 * MemoryActivityListener that logs every read/write inside a chosen address
 * range together with the PC that caused it. This is a true data watchpoint:
 * it answers "which instruction accesses this address, and with what value".
 *
 * Usage:
 *   java WatchProof <image> <mode>
 *
 * Modes (all read-only, no patching of the firmware image on disk):
 *   SERIAL   run 0x195158 (96-item settings serializer), watch 0x9D264000-0x9D265000
 *   RING     run 0x8942E  (codec result-ring push),      watch 0x9D313600-0x9D313800
 *   AE       run 0x1CC80A (LVAE AE decision),            watch 0x68006000-0x68006100
 *   PIN      run 0x19F0CC (pin-read primitive),          watch 0x50000000-0x50000400
 *   EVENT    run 0x195158 with the event table watched,  watch 0x9D31EBFC-0x9D31EDAC
 */
public class WatchProof {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;
    static final int STOP       = 0x9D380020;

    /** A read-only data watchpoint over [lo,hi], logging PC + value. */
    static class Watch implements MemoryActivityListener {
        final int lo, hi;
        final FrCPUState cpu;
        int reads = 0, writes = 0, instr = 0;
        final StringBuilder log = new StringBuilder();

        Watch(int lo, int hi, FrCPUState cpu) { this.lo = lo; this.hi = hi; this.cpu = cpu; }

        public boolean matches(int address) { return Integer.compareUnsigned(address, lo) >= 0 && Integer.compareUnsigned(address, hi) <= 0; }
        public boolean isReadOnly() { return true; }

        private void rec(String kind, int address, long value) {
            String s = String.format("  %-6s @0x%08X = 0x%08X   pc=0x%06X", kind, address, value, cpu.getPc());
            log.append(s).append("\n");
            if (log.length() > 200000) { /* keep bounded */ }
        }
        public Byte  onLoadData8(byte[] p, int a, byte v, DebuggableMemory.AccessSource s) { reads++; rec("R8",a,v & 0xFF); return null; }
        public Integer onLoadData16(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { reads++; rec("R16",a,v & 0xFFFF); return null; }
        public Integer onLoadData32(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { reads++; rec("R32",a,v); return null; }
        public void onLoadInstruction8(byte[] p, int a, byte v, DebuggableMemory.AccessSource s) { instr++; }
        public void onLoadInstruction16(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { instr++; }
        public void onLoadInstruction32(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { instr++; }
        public void onStore8(byte[] p, int a, byte v, DebuggableMemory.AccessSource s) { writes++; rec("W8",a,v & 0xFF); }
        public void onStore16(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { writes++; rec("W16",a,v & 0xFFFF); }
        public void onStore32(byte[] p, int a, int v, DebuggableMemory.AccessSource s) { writes++; rec("W32",a,v); }
    }

    static String runLimited(FrEmulator emu, FrCPUState cpu, int maxSteps) {
        try {
            for (int i = 0; i < maxSteps; i++) {
                Object bc = emu.onClockTick();
                if (bc != null) return String.format("STOP pc=0x%06X after %d steps", cpu.getPc(), i + 1);
            }
            return String.format("LIMIT after %d steps pc=0x%06X", maxSteps, cpu.getPc());
        } catch (Throwable t) {
            return String.format("EXC %s pc=0x%06X", t.getClass().getSimpleName(), cpu.getPc());
        }
    }

    public static void main(String[] args) throws Exception {
        String image = args.length > 0 ? args[0] : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        String mode  = args.length > 1 ? args[1] : "SERIAL";

        int start = 0x195158, wlo = 0x9D264000, whi = 0x9D265000, steps = 20000;
        int[] regs = {};
        switch (mode) {
            case "RING":     start = 0x8942E;  wlo = 0x9D313600; whi = 0x9D313800; steps = 20000; break;
            case "RINGFULL": start = 0x8942E;  wlo = 0x9D313600; whi = 0x9D313800; steps = 20000; break;
            case "AE":       start = 0x1CC80A; wlo = 0x68006000; whi = 0x68006100; steps = 20000; break;
            case "PIN":    start = 0x19F0CC; wlo = 0x50000000; whi = 0x50000400; steps = 20000; break;
            case "EVENT":  start = 0x195158; wlo = 0x9D31EBFC; whi = 0x9D31EDAC; steps = 20000; break;
            case "BOOT":   start = 0x40000;  wlo = 0x9D31EBFC; whi = 0x9D31EDAC; steps = 400000; break;
            case "BOOT2":  start = 0x40000;  wlo = 0x9D31EBFC; whi = 0x9D31EDAC; steps = 400000; break;
            case "BOOT3":  start = 0x40000;  wlo = 0x9D31EBFC; whi = 0x9D31EDAC; steps = 400000; break;
            default: break; // SERIAL
        }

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

        // map the RAM pages the firmware expects
        java.util.LinkedHashSet<Integer> pages = new java.util.LinkedHashSet<>();
        for (int b : new int[]{0x9D240000, 0x9D260000, 0x9D290000, 0x9D2F0000,
                              0x9D310000, 0x9D380000, 0x9D390000,
                              0x68000000, 0x50000000,
                              0x9D9E0000, 0x9D760000, 0x9D320000}) pages.add(b);
        for (int b : pages) mem.map(b, 0x10000, true, true, true);
        // zero the mapped pages (except the loaded ROM image)
        for (int b : new int[]{0x9D240000, 0x9D260000, 0x9D290000, 0x9D2F0000,
                              0x9D310000, 0x9D380000, 0x9D390000,
                              0x68000000, 0x50000000, 0x9D9E0000, 0x9D760000, 0x9D320000})
            for (int i = 0; i < 0x10000; i += 4) mem.store32(b + i, 0);

        // NOP_INT: the emulator cannot execute INT #0x40
        int nops = 0;
        for (int a = IMAGE_BASE; a < IMAGE_BASE + 0x220000; a += 2) {
            if ((mem.loadUnsigned16(a) & 0xFFFF) == 0x1F40) { mem.store16(a, 0x9FA0); nops++; }
        }
        System.out.println("[NOP_INT] replaced " + nops + " INT instructions");

        // install the watchpoint
        Watch w = new Watch(wlo, whi, cpu);
        mem.addActivityListener(w);
        System.out.printf("[WATCH] mode=%s start=0x%06X range=0x%08X-0x%08X%n", mode, start, wlo, whi);

        // standard frame: SP / RP / stop trampoline
        cpu.setReg(FrCPUState.SP, STACK_TOP);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);
        cpu.setPc(start);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));

        // mode-specific crafted state (before the run)
        if (mode.equals("RING") || mode.equals("RINGFULL")) {
            // 0x8942E expects [0x9D31362C] = ring base; +0x54 write idx, +0x60 read idx
            int ring = 0x9D313700;
            mem.store32(0x9D31362C, ring);
            // full-ring case: write idx 4, read idx 5 -> (4+1)==5 triggers 0xFE
            mem.store32(ring + 0x54, mode.equals("RINGFULL") ? 4 : 0);
            mem.store32(ring + 0x60, mode.equals("RINGFULL") ? 5 : 5);
            cpu.setReg(4, 3);                  // value to push (must be <= 9)
        } else if (mode.equals("BOOT2") || mode.equals("BOOT3")) {
            // map + satisfy hardware-status polls that otherwise spin forever
            mem.map(0x40070000, 0x10000, true, true, true);
            mem.map(0x40170000, 0x10000, true, true, true);
            mem.store16(0x40071018, 0x8000);
            mem.store16(0x40171018, 0x8000);
            if (mode.equals("BOOT3")) {
                mem.store16(0x40072018, 0x8000);
                mem.store16(0x40172018, 0x8000);
            }
        } else if (mode.equals("AE")) {
            // FR is big-endian: a byte at 0x68006012 needs the TOP byte of the word
            mem.store32(0x68006010, 0x00000100); // BE -> byte @0x68006012 = 0x01
            cpu.setReg(4, 100);                // 'new' brightness
            cpu.setReg(5, 40);                 // 'prev'
        }

        String result = runLimited(emu, cpu, steps);
        System.out.println("[RUN] " + result);
        System.out.printf("[WATCH] reads=%d writes=%d instruction-fetches=%d%n", w.reads, w.writes, w.instr);
        System.out.println("[LOG] accesses:");
        System.out.print(w.log.toString());
    }
}

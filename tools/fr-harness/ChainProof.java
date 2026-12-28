import com.nikonhacker.disassembly.fr.FrCPUState;
import com.nikonhacker.emu.FrEmulator;
import com.nikonhacker.emu.MasterClock;
import com.nikonhacker.emu.Platform;
import com.nikonhacker.emu.peripherials.interruptController.fr.FrInterruptController;
import com.nikonhacker.emu.memory.DebuggableMemory;
import com.nikonhacker.emu.trigger.condition.BreakPointCondition;

import java.io.File;

/**
 * ChainProof: proves the 1:1 window-forcing path at the hardware boundary.
 *
 * Part A: run the video-encoder window-table write (0x1892D4-0x189326) with a
 *         crafted video-session object and dump the RAM window table slot.
 *         Stock image reads session+0xBC6/0xBC8 -> (6016,3384).
 *         Patch 45 retargets the reads to session+0x2C/+0x2E -> (1920,1080).
 *
 * Part B: run the ISP command wrapper 0x17910C -> FUN_501398fc and stop at the
 *         INT #0x40 kernel call (0x17997E). Dump the register args (input
 *         window) and the descriptor halfwords (output window) that reach the
 *         image-processing hardware.
 *
 *   java ChainProof <image> <A|B>
 */
public class ChainProof {

    static final int IMAGE_BASE = 0x00040000;
    static final int STACK_TOP  = 0x9D390000;
    static final int TRAMP      = 0x9D380000;
    static final int STOP       = 0x9D380020;

    static final int SESSION    = 0x9D260000;
    static final int TABLE      = 0x9D24ABC8;

    static final int ENC_WRITE  = 0x001892D4;   // window-table write block
    static final int ENC_END    = 0x00189326;   // just before its CALL
    static final int ISP_WRAP   = 0x0017910C;   // ISP command wrapper
    static final int ISP_INT    = 0x0017997C;   // just before INT #0x40 (emulator cannot run INT)

    static int u16(DebuggableMemory m, int a) { return m.loadUnsigned16(a) & 0xFFFF; }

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

    static void craftSession(DebuggableMemory mem) {
        for (int i = 0; i < 0x8000; i += 4) mem.store32(SESSION + i, 0);
        // output-size struct (written by 0x187478 for 1080p)
        mem.store16(SESSION + 0x28, 1920);
        mem.store16(SESSION + 0x2A, 960);
        mem.store16(SESSION + 0x2C, 1920);
        mem.store16(SESSION + 0x2E, 1080);
        mem.store16(SESSION + 0x30, 960);
        mem.store16(SESSION + 0x32, 1080);
        // input-window rect hypothesis (obj+0x34 view: +0x10/+0x14/+0x16)
        mem.store16(SESSION + 0x44, 0);
        mem.store16(SESSION + 0x46, 0);
        mem.store16(SESSION + 0x48, 6016);   // settings rect w (stock readout)
        mem.store16(SESSION + 0x4A, 3384);   // settings rect h
        // stock window pair (encoder-init source fields)
        mem.store16(SESSION + 0xBC6, 6016);
        mem.store16(SESSION + 0xBC8, 3384);
        // selector/index bytes
        mem.store8(SESSION + 0x101, 0);
        mem.store8(SESSION + 0xEC, 0x80);
    }

    public static void main(String[] args) throws Exception {
        String image = args.length > 0 ? args[0]
                : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        String mode = args.length > 1 ? args[1] : "A";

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

        mem.map(0x9D240000, 0x10000, true, true, true);
        mem.map(0x9D260000, 0x10000, true, true, true);
        mem.map(0x9D290000, 0x10000, true, true, true);
        mem.map(0x9D2F0000, 0x10000, true, true, true);
        mem.map(0x9D390000, 0x10000, true, true, true);
        mem.map(0x9D380000, 0x10000, true, true, true);
        for (int b : new int[]{0x9D240000, 0x9D260000, 0x9D290000, 0x9D2F0000})
            for (int i = 0; i < 0x10000; i += 4) mem.store32(b + i, 0);


        // stub callees that issue INT (the emulator cannot run INT)
        for (int fn : new int[]{0x001A087E, 0x001A1060, 0x001A015A}) {
            mem.store16(fn + 0, 0xC004);   // LDI:8 #0x00,R4
            mem.store16(fn + 2, 0x9720);   // RET
        }

        // NOP_INT: replace every INT (#imm) opcode 0x1F40 with NOP 0x9FA0 so no syscall fires
        int nops = 0;
        for (int a = IMAGE_BASE; a < IMAGE_BASE + 0x220000; a += 2) {
            if ((mem.loadUnsigned16(a) & 0xFFFF) == 0x1F40) { mem.store16(a, 0x9FA0); nops++; }
        }
        System.out.println("[NOP_INT] replaced " + nops + " INT instructions");

        craftSession(mem);

        String label = new File(image).getName();
        if (mode.equals("M")) {
            // ---- the ISP window-RECT registers 0x40050050/052 (the real FOV control) ----
            mem.map(0x40050000, 0x1000, true, true, true);
            for (int i = 0; i < 0x80; i += 4) mem.store32(0x40050000 + i, 0);
            for (int i = 0; i < 0x60; i += 4) mem.store32(0x9D9E589E + i, 0);
            mem.store16(0x9D9E589E, 6016); mem.store16(0x9D9E58A0, 3384); // the stock record
            for (int i = 0; i < 0x40; i += 4) mem.store32(TABLE + i, 0);
            mem.store16(TABLE + 0, 1920); mem.store16(TABLE + 2, 1080); // the forced table
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(9, 0);            // the mode index
            cpu.setReg(8, 0x40050000);   // the ISP register block
            cpu.setPc(0x001C5E22);       // the record read + rect write
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(0x001C5E42, null));
            String res = runLimited(emu, cpu, 20000);
            System.out.printf("[%s M] window-rect regs 0x50/52 = %d x %d   (%s)%n",
                    label, u16(mem, 0x40050050), u16(mem, 0x40050052), res);
        } else if (mode.equals("L")) {
            // ---- watch the I2C register writes: run the sensor I2C write (0x1297B2) ----
            mem.map(0x6F000000, 0x10000, true, true, true);
            for (int i = 0; i < 0x100; i += 4) mem.store32(0x6F008000 + i, 0);
            int obj = 0x9D3B0000;
            for (int i = 0; i < 0x400; i += 4) mem.store32(obj + i, 0);
            mem.store8(obj + 0x1A9, 0);   // the mode index
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(4, obj);
            cpu.setPc(0x001297B2);        // the I2C write
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(STOP, null));
            String res = runLimited(emu, cpu, 200000);
            System.out.printf("[%s L] i2c-write: %s%n", label, res);
            System.out.printf("[%s L] I2C regs: 801C=%08X 8020=%08X 8024=%08X 8080=%08X%n",
                    label, mem.load32(0x6F00801C), mem.load32(0x6F008020),
                    mem.load32(0x6F008024), mem.load32(0x6F008080));
        } else if (mode.equals("K")) {
            // ---- the ISP readout-window registers 0x40050100/02 ----
            // stock: read from the mode records (0x9D9E585C). p50: from the window table (0x9D24ABC8).
            mem.map(0x40050000, 0x1000, true, true, true);
            for (int i = 0; i < 0x40; i += 4) mem.store32(0x40050000 + i, 0);
            // the runtime-built mode record (the stock source): (6016,3384)
            for (int i = 0; i < 0x60; i += 4) mem.store32(0x9D9E585C + i, 0);
            mem.store16(0x9D9E585C, 6016); mem.store16(0x9D9E585E, 3384); // the stock record
            // the forced window table (patch 45's target): (1920,1080) as LE halfwords
            for (int i = 0; i < 0x40; i += 4) mem.store32(TABLE + i, 0);
            mem.store16(TABLE + 0, 1920); mem.store16(TABLE + 2, 1080); // the forced table
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(4, 0);            // the mode index
            cpu.setReg(8, 0x40050000);   // the ISP register block
            cpu.setPc(0x001C5D22);       // the record read + register write
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(0x001C5D42, null));
            String res = runLimited(emu, cpu, 20000);
            System.out.printf("[%s K] window regs 0x40050100/02 = %d x %d   (%s)%n",
                    label, u16(mem, 0x40050100), u16(mem, 0x40050102), res);
        } else if (mode.equals("J")) {
            // ---- the crop gate: which path does the firmware take? ----
            int obj = 0x9D3B0000;
            for (int i = 0; i < 0x6000; i += 4) mem.store32(obj + i, 0);
            mem.store8(obj + 0x4FCA, 4);   // the video mode byte (stock: 4 or 7 -> path A)
            mem.store8(obj + 0x5004, 4); mem.store8(obj + 0x5005, 0); mem.store8(obj + 0x5006, 0); mem.store8(obj + 0x5007, 0); // mode word = 4 (LE)
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(9, obj);
            System.out.println("[GATEDEBUG] +0x4FC9=" + (mem.loadUnsigned8(obj+0x4FC9)&0xFF)
                + " +0x4FCA=" + (mem.loadUnsigned8(obj+0x4FCA)&0xFF)
                + " +0x5004=" + (mem.loadUnsigned8(obj+0x5004)&0xFF)
                + " +0x5005=" + (mem.loadUnsigned8(obj+0x5005)&0xFF));
            cpu.setPc(0x00232C86);          // the gate
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(0x00232CA4, null)); // path A (no crop)
            emu.addBreakCondition(new BreakPointCondition(0x00232CBA, null)); // path B (the crop)
            String res = runLimited(emu, cpu, 2000);
            int pc = cpu.getPc();
            String path = (pc == 0x232CA4) ? "PATH A (no crop - stock behaviour)"
                    : (pc == 0x232CBA) ? "PATH B (the 1:1 centre-crop!)" : "unknown pc=0x" + Integer.toHexString(pc);
            System.out.printf("[%s J] gate with +0x4FCA=4 -> %s   (%s)%n", label, path, res);
        } else if (mode.equals("I")) {
            // ---- run the real pipeline-setup 0x232780: crop path to the scaler syscall ----
            // fixed objects the function loads from ROM constants:
            //   0x9D2FFB30 = crop source (+4/+6 = the window), 0x9D2FFB38, hw regs 0x68006008/6012
            mem.map(0x68000000, 0x10000, true, true, true);
            for (int i = 0; i < 0x40; i += 4) mem.store32(0x9D2FFB30 + i, 0);
            mem.store16(0x9D2FFB30 + 4, 6016);   // crop source w
            mem.store16(0x9D2FFB30 + 6, 3384);   // crop source h
            mem.store32(0x68006008, 0);
            mem.store32(0x68006012, 0);
            // the video object: +0x4FCA = gate byte. 5 = not 4/7 -> crop path (path B)
            int obj = 0x9D3B0000;
            for (int i = 0; i < 0x6000; i += 4) mem.store32(obj + i, 0);
            mem.store8(obj + 0x4FCA, 5);
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(4, obj);
            cpu.setReg(5, 0);
            cpu.setReg(6, 1080);
            cpu.setReg(7, 0);
            cpu.setPc(0x00232780);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(0x00232E48, null)); // instruction before INT #0x40
            String res = runLimited(emu, cpu, 500000);
            int fp = cpu.getReg(14);
            System.out.printf("[%s I] pipeline-setup: %s%n", label, res);
            System.out.printf("[%s I] crop buffer @R14-0x60/-0x5E: %d x %d%n",
                    label, u16(mem, fp - 0x60), u16(mem, fp - 0x5E));
            System.out.printf("[%s I] R4=0x%02X R12=0x%02X (syscall cmd)  stack-0x74: %d %d %d %d%n",
                    label, cpu.getReg(4) & 0xFF, cpu.getReg(12) & 0xFF,
                    u16(mem, fp - 0x74), u16(mem, fp - 0x72), u16(mem, fp - 0x70), u16(mem, fp - 0x6E));
        } else if (mode.equals("H")) {
            // ---- the firmware's own centre-crop function 0x233096 ----
            // R5=obj with +0x14/+0x16 = source window, R6=format height, R7=quality
            int buf = 0x9D3B0000;
            for (int i = 0; i < 0x40; i += 4) mem.store32(buf + i, 0);
            mem.store16(buf + 0x14, 6016);
            mem.store16(buf + 0x16, 3384);
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(5, buf);
            cpu.setReg(6, 1080);
            cpu.setReg(7, 0);
            cpu.setPc(0x00233096);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(STOP, null));
            String res = runLimited(emu, cpu, 200000);
            System.out.printf("[%s H] crop fn: %s%n", label, res);
            System.out.printf("[%s H] obj+0x14/+0x16 after crop: %d x %d   (x-off=0x%04X y-off=0x%04X)%n",
                    label, u16(mem, buf + 0x14), u16(mem, buf + 0x16),
                    u16(mem, buf + 0x04), u16(mem, buf + 0x08));
        } else if (mode.equals("G")) {
            // ---- REAL proof: run the patched call-site instruction itself ----
            // 0x1FC352: R4=obj+0x18; R5=obj+[0x34 stock | 0x18 patched]; CALL 0x17910C -> descriptor
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(8, SESSION);            // the video object
            cpu.setPc(0x001FC352);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ISP_INT, null));
            String r3 = runLimited(emu, cpu, 400000);
            int fp = cpu.getReg(14);
            int objB = cpu.getReg(5) & 0xFFFFFFFF;
            System.out.printf("[%s G] call-site R5 (objB) = 0x%08X (session+0x%X)  %s%n",
                    label, objB, objB - SESSION, r3);
            System.out.printf("[%s G] DESCRIPTOR output: %d %d %d | READOUT: %d %d %d%n",
                    label,
                    u16(mem, fp - 0x54), u16(mem, fp - 0x52), u16(mem, fp - 0x50),
                    u16(mem, fp - 0x48), u16(mem, fp - 0x46), u16(mem, fp - 0x44));
        } else if (mode.equals("F")) {
            // ---- Patch-47 design: record call site passes objB = obj+0x18 (output-struct view) ----
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(4, SESSION + 0x18);   // objA (output struct view) - unchanged
            cpu.setReg(5, SESSION + 0x18);   // objB (patch 47: #0x34 -> #0x18)
            cpu.setReg(6, 0);
            cpu.setPc(ISP_WRAP);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ISP_INT, null));
            String r3 = runLimited(emu, cpu, 400000);
            int fp = cpu.getReg(14);
            System.out.printf("[%s F] isp: %s%n", label, r3);
            System.out.printf("[%s F] DESCRIPTOR output: %d %d %d | READOUT: %d %d %d%n",
                    label,
                    u16(mem, fp - 0x54), u16(mem, fp - 0x52), u16(mem, fp - 0x50),
                    u16(mem, fp - 0x48), u16(mem, fp - 0x46), u16(mem, fp - 0x44));
        } else if (mode.equals("E")) {
            // ---- Full chain: encoder-init write -> table copy -> ISP descriptor ----
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            // step 1: encoder window-table write (0x1892D4)
            cpu.setReg(8, 0);
            cpu.setReg(9, SESSION);
            cpu.setPc(ENC_WRITE);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ENC_END, null));
            String r1 = runLimited(emu, cpu, 200000);
            int tw = u16(mem, TABLE), th = u16(mem, TABLE + 2);
            // step 2: the 0x3BCC02 copy (real memcpy: dst=objB+0x36, src=table, len=0x32)
            int objB = SESSION + 0x34;
            cpu.setReg(4, objB + 0x36);
            cpu.setReg(5, TABLE);
            cpu.setReg(6, 0x32);
            cpu.setReg(FrCPUState.RP, STOP);
            cpu.setPc(0x0026C1A0);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(STOP, null));
            String r2 = runLimited(emu, cpu, 200000);
            int cw = u16(mem, objB + 0x36), ch = u16(mem, objB + 0x38);
            // step 3: ISP wrapper -> descriptor
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            cpu.setReg(4, SESSION + 0x18);
            cpu.setReg(5, objB);
            cpu.setReg(6, 0);
            cpu.setPc(ISP_WRAP);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ISP_INT, null));
            String r3 = runLimited(emu, cpu, 400000);
            int fp = cpu.getReg(14);
            System.out.printf("[%s E] step1 enc-write: %s  table=(%d,%d)%n", label, r1, tw, th);
            System.out.printf("[%s E] step2 table-copy: %s  objB+0x36=(%d,%d)%n", label, r2, cw, ch);
            System.out.printf("[%s E] step3 isp: %s%n", label, r3);
            System.out.printf("[%s E] DESCRIPTOR output: %d %d %d | READOUT: %d %d %d%n",
                    label,
                    u16(mem, fp - 0x54), u16(mem, fp - 0x52), u16(mem, fp - 0x50),
                    u16(mem, fp - 0x48), u16(mem, fp - 0x46), u16(mem, fp - 0x44));
        } else if (mode.equals("A")) {
            // ---- Part A: encoder window-table write ----
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(8, 0);          // slot index
            cpu.setReg(9, SESSION);    // video session object
            cpu.setPc(ENC_WRITE);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ENC_END, null));
            String res = runLimited(emu, cpu, 200000);
            System.out.printf("[%s A] enc-write: %s%n", label, res);
            System.out.printf("[%s A] window table slot0: w=%d h=%d  scale=%d/%d%n",
                    label, u16(mem, TABLE), u16(mem, TABLE + 2),
                    u16(mem, TABLE + 4), u16(mem, TABLE + 6));
        } else {
            // ---- Part B: ISP command -> INT #0x40 ----
            cpu.setReg(FrCPUState.SP, STACK_TOP);
            cpu.setReg(FrCPUState.RP, STOP);
            mem.store16(STOP, 0xE0FE);
            cpu.setReg(4, SESSION + 0x18);   // output-window view
            cpu.setReg(5, SESSION + 0x34);   // input-window view
            cpu.setReg(6, 0);
            cpu.setPc(ISP_WRAP);
            emu.clearBreakConditions();
            emu.addBreakCondition(new BreakPointCondition(ISP_INT, null));
            String res = runLimited(emu, cpu, 400000);
            System.out.printf("[%s B] isp-wrap: %s%n", label, res);
            System.out.printf("[%s B] reg args (input window): R4=%d R5=%d R6=%d R7=%d%n",
                    label, cpu.getReg(4) & 0xFFFF, cpu.getReg(5) & 0xFFFF,
                    cpu.getReg(6) & 0xFFFF, cpu.getReg(7) & 0xFFFF);
            int fp = cpu.getReg(14);
            System.out.printf("[%s B] descriptor @R14-0x54..-0x44: %d %d %d | %d %d %d%n",
                    label,
                    u16(mem, fp - 0x54), u16(mem, fp - 0x52), u16(mem, fp - 0x50),
                    u16(mem, fp - 0x48), u16(mem, fp - 0x46), u16(mem, fp - 0x44));
            System.out.printf("[%s B] stack args (output window): %d %d %d %d%n",
                    label,
                    u16(mem, cpu.getReg(15) + 0x00), u16(mem, cpu.getReg(15) + 0x04),
                    u16(mem, cpu.getReg(15) + 0x08), u16(mem, cpu.getReg(15) + 0x0C));
        }
    }
}

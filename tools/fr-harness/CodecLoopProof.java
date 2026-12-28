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
 * CodecLoopProof: CAN the emulator run a movie decode task loop with a modelled codec?
 *
 * Two questions:
 *  A) Do INT #0x40 syscalls execute (TBR vector table + SSP stack), or must they be NOPed?
 *  B) If a codec is modelled (mailbox/doorbell listener pushing into the result ring),
 *     does decode_cc turn its loop and consume a returned picture?
 *
 * Usage: java CodecLoopProof <image> <INT|NOP> <CC|ENT>
 */
public class CodecLoopProof {
    static final int BASE = 0x40000, STOP = 0x9D380020, SP0 = 0x9D390000;
    static final int TBR = 0xDFC00;             // interrupt vector table
    static final int DOORBELL = 0x50010008;     // 0xA680 kick
    static final int MAILBOX = 0x50018050;      // 0x50018000 + 0x28*2

    static class Codec implements MemoryActivityListener {
        final FrCPUState cpu; int kicks = 0, mailboxWrites = 0;
        Codec(FrCPUState c) { cpu = c; }
        public boolean matches(int a) { return a == DOORBELL || a == MAILBOX; }
        public boolean isReadOnly() { return true; }
        public Byte onLoadData8(byte[] p,int a,byte v,DebuggableMemory.AccessSource s){return null;}
        public Integer onLoadData16(byte[] p,int a,int v,DebuggableMemory.AccessSource s){return null;}
        public Integer onLoadData32(byte[] p,int a,int v,DebuggableMemory.AccessSource s){return null;}
        public void onLoadInstruction8(byte[] p,int a,byte v,DebuggableMemory.AccessSource s){}
        public void onLoadInstruction16(byte[] p,int a,int v,DebuggableMemory.AccessSource s){}
        public void onLoadInstruction32(byte[] p,int a,int v,DebuggableMemory.AccessSource s){}
        public void onStore8(byte[] p,int a,byte v,DebuggableMemory.AccessSource s){
            if (a==DOORBELL && (v & 0xFF)==0x80) kicks++;
        }
        public void onStore16(byte[] p,int a,int v,DebuggableMemory.AccessSource s){
            if (a==DOORBELL && v==0xA680) kicks++;
            if (a==MAILBOX) mailboxWrites++;
        }
        public void onStore32(byte[] p,int a,int v,DebuggableMemory.AccessSource s){}
    }

    public static void main(String[] args) throws Exception {
        String image = args.length>0 ? args[0]
            : System.getProperty("user.home")+"/AppData/Local/Temp/opencode/decoded-d3200/b830104a.bin";
        String intMode = args.length>1 ? args[1] : "INT";   // INT = enabled, NOP = replace
        String task = args.length>2 ? args[2] : "CC";       // CC = 0x71A18, ENT = 0x71574
        int start = task.equals("ENT") ? 0x71574 : 0x71A18;
        int steps = 20000;

        DebuggableMemory mem = new DebuggableMemory(false);
        mem.setLogMemoryMessages(false);
        mem.loadFile(new File(image), BASE, false);
        FrCPUState cpu = new FrCPUState(0x9D380000);
        MasterClock clk = new MasterClock();
        Platform plat = new Platform(clk);
        plat.setCpuState(cpu); plat.setMemory(mem);
        FrEmulator emu = new FrEmulator(plat);
        emu.setContext(mem, cpu, new FrInterruptController(plat));

        for (int b : new int[]{0x9D240000,0x9D260000,0x9D290000,0x9D2F0000,
                              0x9D310000,0x9D380000,0x9D390000,0x68000000,
                              0x50000000,0x50010000,0x9D320000,
                              0x9D9E0000,0x9D280000})
            mem.map(b, 0x10000, true, true, true);
        for (int b : new int[]{0x9D240000,0x9D260000,0x9D290000,0x9D2F0000,
                              0x9D310000,0x9D380000,0x9D390000,0x68000000,
                              0x9D9E0000,0x9D280000,0x9D320000})
            for (int i=0;i<0x10000;i+=4) mem.store32(b+i,0);

        int nops=0;
        if (intMode.equals("NOP")) {
            for (int a=BASE;a<BASE+0x220000;a+=2)
                if ((mem.loadUnsigned16(a)&0xFFFF)==0x1F40) { mem.store16(a,0x9FA0); nops++; }
        }
        System.out.println("[INT] mode="+intMode+" nops="+nops+" TBR=0x"+Integer.toHexString(TBR));

        // INT #0x40 needs TBR -> vector table and SSP -> a valid stack
        cpu.setReg(FrCPUState.TBR, TBR);
        cpu.setReg(FrCPUState.SSP, SP0);
        cpu.setReg(FrCPUState.SP, SP0);
        cpu.setReg(FrCPUState.RP, STOP);
        mem.store16(STOP, 0xE0FE);

        Codec codec = new Codec(cpu);
        mem.addActivityListener(codec);

        // craft minimal state: flag word 0x37 is a kernel object; let the syscall handler decide
        cpu.setPc(start);
        emu.clearBreakConditions();
        emu.addBreakCondition(new BreakPointCondition(STOP, null));

        java.util.LinkedHashSet<Integer> pcs = new java.util.LinkedHashSet<>();
        java.util.Map<Integer,Integer> visits = new java.util.HashMap<>();
        int[] watch = {0x71A40,0x71AC4,0x71C2C,0x89E54,0x40CBC,0x4209C,0x715C6,0x7185A,0x7241C,0x6A74E};
        String result="";
        try {
            for (int i=0;i<steps;i++) {
                Object bc = emu.onClockTick();
                if (pcs.size()<40) pcs.add(cpu.getPc());
                for (int w : watch) if (cpu.getPc()==w) visits.merge(w,1,Integer::sum);
                if (bc!=null) { result=String.format("STOP pc=0x%06X after %d",cpu.getPc(),i+1); break; }
            }
            if (result.isEmpty()) result=String.format("LIMIT %d steps pc=0x%06X",steps,cpu.getPc());
        } catch (Throwable t) {
            result=String.format("EXC %s pc=0x%06X : %s",t.getClass().getSimpleName(),cpu.getPc(),
                String.valueOf(t.getMessage()).substring(0,Math.min(120,String.valueOf(t.getMessage()).length())));
        }
        System.out.println("[RUN] "+result);
        System.out.println("[CODEC] doorbell kicks="+codec.kicks+" mailbox writes="+codec.mailboxWrites);
        System.out.println("[LOOP] visits to key PCs:");
        for (int w : watch) System.out.printf("   0x%06X : %d%n",w,visits.getOrDefault(w,0));
        System.out.println("[PC] first distinct PCs: ");
        int n=0;
        for (int p : pcs) { System.out.printf("   0x%06X%n",p); if(++n>=24) break; }
    }
}

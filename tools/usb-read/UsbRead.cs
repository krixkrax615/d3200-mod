// Read-only peek into Nikon D3200 memory over USB, through Windows Portable Devices (no driver change).
// It can send exactly three vendor commands: 0xFC01 enter service mode, 0xFE34 read memory,
// 0xFC02 exit service mode. Nothing else is sent; see docs/KNOWLEDGE-MAP.md section 10.
// Owner decision 2026-12-28: read-only memory reads are allowed on any build with this tool only (never flash-writing commands).
//
//         UsbRead.exe watch           reads port 0x50000118 while controls are held until Enter, stock only\n// Build:  C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /nologo /platform:x64 /out:UsbRead.exe UsbRead.cs
// Run:    UsbRead.exe list            only lists portable devices, sends nothing
//         UsbRead.exe read <folder>   reads the playback state and saves it
//         UsbRead.exe dump <folder> <hexAddress> <hexLength>
//                                     saves a memory range, 0x1000 bytes at a time; stock firmware only
using System;
using System.IO;
using System.Runtime.InteropServices;

[StructLayout(LayoutKind.Sequential, Pack = 4)]
struct PropertyKey { public Guid fmtid; public uint pid; public PropertyKey(Guid g, uint p) { fmtid = g; pid = p; } }

[StructLayout(LayoutKind.Explicit, Size = 24)]
struct PropVariant { [FieldOffset(0)] public ushort vt; [FieldOffset(8)] public uint ul; }

[ComImport, Guid("a1567595-4c2f-4574-a6fa-ecef917b9a40"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IDeviceManager
{
    [PreserveSig] int GetDevices([In, Out, MarshalAs(UnmanagedType.LPArray)] IntPtr[] ids, ref uint count);
    [PreserveSig] int RefreshDeviceList();
    [PreserveSig] int GetDeviceFriendlyName([MarshalAs(UnmanagedType.LPWStr)] string id, [In, Out, MarshalAs(UnmanagedType.LPArray, ArraySubType = UnmanagedType.U2)] char[] name, ref uint length);
}

[ComImport, Guid("625e2df8-6392-4cf0-9ad1-3cfa5f17775c"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IDevice
{
    void Open([MarshalAs(UnmanagedType.LPWStr)] string id, IValues clientInfo);
    void SendCommand(uint flags, IValues parameters, out IValues results);
    void Content(out IntPtr content);
    void Capabilities(out IntPtr capabilities);
    void Cancel();
    void Close();
}

[ComImport, Guid("6848f6f2-3155-4f86-b6f5-263eeeab3143"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IValues
{
    void GetCount(out uint count);
    void GetAt(uint index, out PropertyKey key, out PropVariant value);
    void SetValue(ref PropertyKey key, ref PropVariant value);
    void GetValue(ref PropertyKey key, out PropVariant value);
    void SetStringValue(ref PropertyKey key, [MarshalAs(UnmanagedType.LPWStr)] string value);
    void GetStringValue(ref PropertyKey key, [MarshalAs(UnmanagedType.LPWStr)] out string value);
    void SetUnsignedIntegerValue(ref PropertyKey key, uint value);
    void GetUnsignedIntegerValue(ref PropertyKey key, out uint value);
    void SetSignedIntegerValue(ref PropertyKey key, int value);
    void GetSignedIntegerValue(ref PropertyKey key, out int value);
    void SetUnsignedLargeIntegerValue(ref PropertyKey key, ulong value);
    void GetUnsignedLargeIntegerValue(ref PropertyKey key, out ulong value);
    void SetSignedLargeIntegerValue(ref PropertyKey key, long value);
    void GetSignedLargeIntegerValue(ref PropertyKey key, out long value);
    void SetFloatValue(ref PropertyKey key, float value);
    void GetFloatValue(ref PropertyKey key, out float value);
    void SetErrorValue(ref PropertyKey key, int value);
    [PreserveSig] int GetErrorValue(ref PropertyKey key, out int value);
    void SetKeyValue(ref PropertyKey key, ref PropertyKey value);
    void GetKeyValue(ref PropertyKey key, out PropertyKey value);
    void SetBoolValue(ref PropertyKey key, int value);
    void GetBoolValue(ref PropertyKey key, out int value);
    void SetIUnknownValue(ref PropertyKey key, IntPtr value);
    void GetIUnknownValue(ref PropertyKey key, out IntPtr value);
    void SetGuidValue(ref PropertyKey key, ref Guid value);
    void GetGuidValue(ref PropertyKey key, out Guid value);
    void SetBufferValue(ref PropertyKey key, [In, MarshalAs(UnmanagedType.LPArray)] byte[] value, uint size);
    void GetBufferValue(ref PropertyKey key, out IntPtr value, out uint size);
    void SetValuesValue(ref PropertyKey key, IValues value);
    void GetValuesValue(ref PropertyKey key, out IValues value);
    void SetPropVariantCollectionValue(ref PropertyKey key, ICollectionPv value);
}

[ComImport, Guid("89b2e422-4f1b-4316-bcef-a44afea83eb3"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ICollectionPv
{
    void GetCount(ref uint count);
    void GetAt(uint index, out PropVariant value);
    void Add(ref PropVariant value);
}

static class UsbRead
{
    static readonly Guid Mtp = new Guid("4d545058-1a2e-4106-a357-771e0819fc56");
    static readonly Guid Common = new Guid("f0422a9c-5dc8-4440-b5bd-5df28835658a");
    static readonly Guid Client = new Guid("204d9f0c-2292-4080-9f42-40664e70f859");
    const uint CmdNoData = 12, CmdRead = 13, CmdReadData = 15, CmdEnd = 17;
    const ushort EnterService = 0xFC01, ExitService = 0xFC02, ReadMemory = 0xFE34;
    static IDevice device;

    static T Create<T>(string clsid) { return (T)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(clsid))); }
    static IValues NewValues() { return Create<IValues>("0c15d503-d017-47ce-9016-7b3f978721cc"); }
    static PropertyKey M(uint pid) { return new PropertyKey(Mtp, pid); }

    static IValues Command(uint id, Action<IValues> fill)
    {
        IValues p = NewValues(), r;
        var cat = new PropertyKey(Common, 1001); Guid g = Mtp; p.SetGuidValue(ref cat, ref g);
        var cid = new PropertyKey(Common, 1002); p.SetUnsignedIntegerValue(ref cid, id);
        fill(p);
        device.SendCommand(0, p, out r);
        var hr = new PropertyKey(Common, 1003); int status; r.GetErrorValue(ref hr, out status);
        if (status < 0) throw new Exception("Windows refused the command: 0x" + status.ToString("X8"));
        return r;
    }

    static void SetOperation(IValues p, ushort code, uint a, uint b)
    {
        if (code != EnterService && code != ExitService && code != ReadMemory) throw new Exception("command not allowed");
        var k = M(1001); p.SetUnsignedIntegerValue(ref k, code);
        var list = Create<ICollectionPv>("08a99e2f-6d6d-4b80-af5a-baf2bcbe4cb9");
        uint[] args = code == ReadMemory ? new uint[] { a, b, 0 } : new uint[] { 0, 0, 0 };
        foreach (uint v in args) { var pv = new PropVariant(); pv.vt = 19; pv.ul = v; list.Add(ref pv); }
        var pk = M(1002); p.SetPropVariantCollectionValue(ref pk, list);
    }

    static uint Response(IValues r) { var k = M(1003); uint code; r.GetUnsignedIntegerValue(ref k, out code); return code; }

    static uint NoData(ushort code) { return Response(Command(CmdNoData, p => SetOperation(p, code, 0, 0))); }

    static byte[] Read(uint address, uint length)
    {
        var start = Command(CmdRead, p => SetOperation(p, ReadMemory, address, length));
        var ctxKey = M(1006); string context; start.GetStringValue(ref ctxKey, out context);
        var totalKey = M(1007); uint total; start.GetUnsignedIntegerValue(ref totalKey, out total);
        var data = new MemoryStream();
        while (data.Length < total)
        {
            uint want = (uint)Math.Min(total - data.Length, 0x10000);
            var part = Command(CmdReadData, p =>
            {
                var k = M(1006); p.SetStringValue(ref k, context);
                var n = M(1008); p.SetUnsignedIntegerValue(ref n, want);
                var b = M(1012); p.SetBufferValue(ref b, new byte[want], want);
            });
            var dk = M(1012); IntPtr buf; uint size; part.GetBufferValue(ref dk, out buf, out size);
            var rk = M(1009); uint got; part.GetUnsignedIntegerValue(ref rk, out got);
            var chunk = new byte[got]; Marshal.Copy(buf, chunk, 0, (int)got); Marshal.FreeCoTaskMem(buf);
            if (got == 0) break;
            data.Write(chunk, 0, (int)got);
        }
        uint rc = Response(Command(CmdEnd, p => { var k = M(1006); p.SetStringValue(ref k, context); }));
        if (rc != 0x2001) throw new Exception("read at 0x" + address.ToString("X8") + " refused by camera: 0x" + rc.ToString("X4"));
        return data.ToArray();
    }

    static string FindCamera(bool print)
    {
        var manager = Create<IDeviceManager>("0af10cec-2ecd-4b92-9581-34f6ae0637f3");
        uint count = 0; manager.GetDevices(null, ref count);
        var ids = new IntPtr[count];
        if (count > 0) manager.GetDevices(ids, ref count);
        string camera = null;
        for (int i = 0; i < count; i++)
        {
            string id = Marshal.PtrToStringUni(ids[i]); Marshal.FreeCoTaskMem(ids[i]);
            var name = new char[256]; uint length = 256;
            string text = manager.GetDeviceFriendlyName(id, name, ref length) == 0 ? new string(name).TrimEnd('\0') : "(no name)";
            if (print) Console.WriteLine("portable device: " + text);
            if (text.IndexOf("D3200", StringComparison.OrdinalIgnoreCase) >= 0) camera = id;
        }
        if (print && count == 0) Console.WriteLine("no portable devices found");
        return camera;
    }

    // stock values from the update file; any patched build of ids 24 or 53 differs
    static bool IsStock()
    {
        return Big(Read(0x6398C, 4), 0) == 0x016E3600 && Big(Read(0x6E4C4, 4), 0) == 0x300000
            && Read(0x1259F8, 1)[0] == 0x9F && Read(0x1259F9, 1)[0] == 0x88 && Read(0x1259FA, 1)[0] == 0x9D && Read(0x1259FB, 1)[0] == 0x9E && Read(0x1259FC, 1)[0] == 0x42 && Read(0x1259FD, 1)[0] == 0x94 && Read(0x125C50, 1)[0] == 0x9F && Read(0x125C51, 1)[0] == 0x88 && Read(0x125C52, 1)[0] == 0x9D && Read(0x125C53, 1)[0] == 0x9E && Read(0x125C54, 1)[0] == 0x42 && Read(0x125C55, 1)[0] == 0x94;
    }

    static void Dump(string folder, uint address, uint length)
    {
        Directory.CreateDirectory(folder);
        string path = Path.Combine(folder, DateTime.Now.ToString("yyyyMMdd-HHmmss") + "-" + address.ToString("X8") + "-" + length.ToString("X") + ".bin");
        using (var file = new FileStream(path, FileMode.CreateNew))
            for (uint done = 0; done < length; )
            {
                uint want = Math.Min(length - done, 0x1000);
                byte[] piece = Read(address + done, want);
                file.Write(piece, 0, piece.Length); file.Flush();
                if (piece.Length != want) throw new Exception("short read at 0x" + (address + done).ToString("X8") + ": " + piece.Length + " bytes");
                done += want;
            }
        Console.WriteLine("saved " + path);
    }

    // prints and beeps only when the port value changes, until a key is pressed
    static void Watch()
    {
        Console.WriteLine("Press any camera control. A beep and a new line mean the value changed. Press Enter here to stop.");
        string last = null;
        while (!Console.KeyAvailable)
        {
            string now = BitConverter.ToString(Read(0x50000118, 4));
            if (now != last)
            {
                Console.WriteLine(DateTime.Now.ToString("HH:mm:ss") + "  " + now);
                if (last != null) Console.Beep(1200, 200);
                last = now;
            }
            System.Threading.Thread.Sleep(100);
        }
    }

    static uint Big(byte[] b, int at) { return (uint)(b[at] << 24 | b[at + 1] << 16 | b[at + 2] << 8 | b[at + 3]); }

    [MTAThread]
    static int Main(string[] args)
    {
        try
        {
            bool read = args.Length == 2 && args[0] == "read";
            bool dump = args.Length == 4 && args[0] == "dump";
            bool watch = args.Length == 1 && args[0] == "watch";
            if (!read && !dump && !watch && !(args.Length == 1 && args[0] == "list")) { Console.WriteLine("usage: UsbRead list | UsbRead read <folder> | UsbRead dump <folder> <hexAddress> <hexLength>"); return 2; }
            uint from = dump ? Convert.ToUInt32(args[2], 16) : 0, count = dump ? Convert.ToUInt32(args[3], 16) : 0;
            string camera = FindCamera(!read && !dump && !watch);
            if (!read && !dump && !watch) { Console.WriteLine(camera == null ? "D3200 not found" : "D3200 found"); return 0; }
            if (camera == null) { Console.WriteLine("D3200 not found. Connect it, switch it on and try again."); return 1; }

            var info = NewValues();
            var n = new PropertyKey(Client, 2); info.SetStringValue(ref n, "d3200-usbread");
            var major = new PropertyKey(Client, 3); info.SetUnsignedIntegerValue(ref major, 1);
            var minor = new PropertyKey(Client, 4); info.SetUnsignedIntegerValue(ref minor, 0);
            var rev = new PropertyKey(Client, 5); info.SetUnsignedIntegerValue(ref rev, 0);
            device = Create<IDevice>("f7c0039a-4762-488a-b4b3-760ef9a1ba9b");
            device.Open(camera, info);
            uint entered = NoData(EnterService);
            Console.WriteLine("enter service mode: 0x" + entered.ToString("X4"));
            if (entered != 0x2001 && entered != 0x201E) { device.Close(); return 1; }
            try
            {
                if (watch)
                {
                    Console.WriteLine("firmware stock check: " + (IsStock() ? "stock" : "NOT stock (read-only still allowed by owner decision 2026-12-28)"));
                    Watch();
                    return 0;
                }
                if (dump)
                {
                    Console.WriteLine("firmware stock check: " + (IsStock() ? "stock" : "NOT stock (read-only still allowed by owner decision 2026-12-28)"));
                    Dump(args[1], from, count);
                    return 0;
                }
                Directory.CreateDirectory(args[1]);
                // proof that reading works: these firmware bytes are known from the update file
                Console.WriteLine("check bytes at 0x00063D16: " + BitConverter.ToString(Read(0x00063D16, 8)) + "  (expected C0-C4-F0-0C-C1-E4-F0-0A)");
                Console.WriteLine("installed: playback buffer size 0x" + Big(Read(0x6E4C4, 4), 0).ToString("X") + " (stock 0x300000), bitrate value 0x" + Big(Read(0x6398C, 4), 0).ToString("X"));
                byte[] code = Read(0x9D29096C, 4);
                Console.WriteLine("playback exit code: " + Big(code, 0) + "   (3 = gave up waiting for a picture, 4 = read or decoder error)");
                string stamp = DateTime.Now.ToString("yyyyMMdd-HHmmss");
                File.WriteAllBytes(Path.Combine(args[1], stamp + "-9D290000.bin"), Read(0x9D290000, 0x2000));
                File.WriteAllBytes(Path.Combine(args[1], stamp + "-9D31EE00.bin"), Read(0x9D31EE00, 0x100));
                Console.WriteLine("saved playback state to " + args[1]);
                // decoder status: the error handlers (0x6A988, 0x6AAB0) copy 16-bit values from [0x9D28FC28] + 0x1C80..0x1C8A
                // decoder rings: pointers at 0x9D313620..0x9D31364F, shared area from [0x9D313620]-0x800 (docs/KNOWLEDGE-MAP.md 12)
                byte[] ptrs = Read(0x9D313600, 0x60);
                File.WriteAllBytes(Path.Combine(args[1], stamp + "-9D313600.bin"), ptrs);
                uint ring = Big(ptrs, 0x20);
                Console.WriteLine("decoder ring pointer: 0x" + ring.ToString("X8"));
                if (ring >= 0x80000000 && ring < 0xD0000000)
                    File.WriteAllBytes(Path.Combine(args[1], stamp + "-ring-" + (ring - 0x800).ToString("X8") + ".bin"), Read(ring - 0x800, 0x1C00));
                uint codec = Big(Read(0x9D28FC28, 4), 0);
                Console.WriteLine("decoder status area: 0x" + codec.ToString("X8"));
                if ((codec >= 0x80000000 && codec < 0xA0000000) || (codec >= 0x50000000 && codec < 0x50100000) || (codec >= 0xC0000000 && codec < 0xD0000000))
                {
                    byte[] status = Read(codec + 0x1C00, 0x100);
                    Console.WriteLine("values at +1C80..+1C8F: " + BitConverter.ToString(status, 0x80, 16));
                    File.WriteAllBytes(Path.Combine(args[1], stamp + "-codec1C00.bin"), status);
                }
            }
            finally
            {
                Console.WriteLine("exit service mode: 0x" + NoData(ExitService).ToString("X4"));
                device.Close();
            }
            return 0;
        }
        catch (Exception e) { Console.WriteLine("error: " + e.Message); return 1; }
    }
}

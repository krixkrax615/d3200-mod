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
    void GetPropVariantCollectionValue(ref PropertyKey key, out ICollectionPv value);
}

[ComImport, Guid("89b2e422-4f1b-4316-bcef-a44afea83eb3"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ICollectionPv
{
    void GetCount(ref uint count);
    void GetAt(uint index, out PropVariant value);
    void Add(ref PropVariant value);
}

static class UsbMem
{
    static readonly Guid Mtp = new Guid("4d545058-1a2e-4106-a357-771e0819fc56");
    static readonly Guid Common = new Guid("f0422a9c-5dc8-4440-b5bd-5df28835658a");
    static readonly Guid Client = new Guid("204d9f0c-2292-4080-9f42-40664e70f859");
    const uint CmdNoData = 12, CmdRead = 13, CmdWrite = 14, CmdReadData = 15, CmdWriteData = 16, CmdEnd = 17;
    const ushort EnterService = 0xFC01, ExitService = 0xFC02, ReadMemory = 0xFE34, Arm = 0xFCB3, WriteA = 0xFD31, ReadA = 0xFE31, WriteB = 0xFDC1, ReadB = 0xFEC1;
    static IDevice device;
    static T Create<T>(string clsid) { return (T)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(clsid))); }
    static IValues NewValues() { return Create<IValues>("0c15d503-d017-47ce-9016-7b3f978721cc"); }
    static PropertyKey M(uint pid) { return new PropertyKey(Mtp, pid); }
    static uint Big(byte[] b, int at) { return (uint)(b[at] << 24 | b[at + 1] << 16 | b[at + 2] << 8 | b[at + 3]); }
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
    static void SetOperation(IValues p, ushort code, params uint[] args)
    {
        var k = M(1001); p.SetUnsignedIntegerValue(ref k, code);
        var list = Create<ICollectionPv>("08a99e2f-6d6d-4b80-af5a-baf2bcbe4cb9");
        for (int i = 0; i < 3; i++) { uint v = i < args.Length ? args[i] : 0; var pv = new PropVariant(); pv.vt = 19; pv.ul = v; list.Add(ref pv); }
        var pk = M(1002); p.SetPropVariantCollectionValue(ref pk, list);
    }
    static uint Response(IValues r) { var k = M(1003); uint code; r.GetUnsignedIntegerValue(ref k, out code); return code; }
    static uint NoData(ushort code, params uint[] args) { return Response(Command(CmdNoData, p => SetOperation(p, code, args))); }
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
    static uint WriteData(ushort code, uint p1, byte[] data, bool setTotal)
    {
        Console.WriteLine("WriteData enter code=" + code.ToString("X4") + " p1=" + p1.ToString("X8") + " len=" + data.Length);
        IValues start = null;
        for (int attempt = 0; attempt < 3 && start == null; attempt++)
        {
            Console.WriteLine("attempt " + attempt);
            try { start = Command(CmdWrite, p => {
                SetOperation(p, code, p1, (uint)data.Length, 0);
                var t = M(1007); p.SetUnsignedLargeIntegerValue(ref t, (ulong)data.Length);
            }); }
            catch (Exception ex) { Console.WriteLine("write start attempt " + attempt + " EX " + ex.GetType().Name + ": " + ex.Message); System.Threading.Thread.Sleep(500); }
        }
        if (start == null) return 0xFFFFFFFF;
        uint sc = Response(start);
        Console.WriteLine("write start " + code.ToString("X4") + " response 0x" + sc.ToString("X4"));
        if (sc != 0x2001) return sc;
        var ctxKey = M(1006); string context = null;
        try { start.GetStringValue(ref ctxKey, out context); } catch { }
        int off = 0;
        while (off < data.Length)
        {
            int chunk = Math.Min(data.Length - off, 0x800);
            byte[] buf = new byte[chunk]; Array.Copy(data, off, buf, 0, chunk);
            var part = Command(CmdWriteData, p => {
                var k = M(1006); p.SetStringValue(ref k, context);
                var n = M(1010); p.SetUnsignedLargeIntegerValue(ref n, (ulong)chunk);
                var b = M(1012); p.SetBufferValue(ref b, buf, (uint)chunk);
            });
            off += chunk;
        }
        uint rc = Response(Command(CmdEnd, p => { var k = M(1006); p.SetStringValue(ref k, context); }));
        Console.WriteLine("write end response 0x" + rc.ToString("X4"));
        return rc;
    }
    static string FindCamera()
    {
        var manager = Create<IDeviceManager>("0af10cec-2ecd-4b92-9581-34f6ae0637f3");
        uint count = 0; manager.GetDevices(null, ref count);
        var ids = new IntPtr[count]; if (count > 0) manager.GetDevices(ids, ref count);
        string camera = null;
        for (int i = 0; i < count; i++)
        {
            string id = Marshal.PtrToStringUni(ids[i]); Marshal.FreeCoTaskMem(ids[i]);
            var name = new char[256]; uint length = 256;
            string text = manager.GetDeviceFriendlyName(id, name, ref length) == 0 ? new string(name).TrimEnd('\0') : "(no name)";
            Console.WriteLine("portable device: " + text);
            if (text.IndexOf("D3200", StringComparison.OrdinalIgnoreCase) >= 0) camera = id;
        }
        return camera;
    }
    static byte[] ParseHex(string s) { s = s.Replace(" ", "").Replace("-", ""); byte[] b = new byte[s.Length / 2]; for (int i = 0; i < b.Length; i++) b[i] = Convert.ToByte(s.Substring(2 * i, 2), 16); return b; }
    static string Hex(byte[] b) { return BitConverter.ToString(b).Replace("-", " "); }
    [MTAThread]
    static int Main(string[] args)
    {
        AppDomain.CurrentDomain.FirstChanceException += (s, ce) => Console.WriteLine("FCE: " + ce.Exception.GetType().Name + ": " + ce.Exception.Message);
        try
        {
            if (args.Length == 1 && args[0] == "list") { string c = FindCamera(); Console.WriteLine(c == null ? "D3200 not found" : "D3200 found"); return 0; }
            if (args.Length < 1) { Console.WriteLine("usage: UsbMem list | read <addr> <len> | armtest | writetest | write <addr> <hexbytes>"); return 1; }
            string camera = FindCamera(); if (camera == null) { Console.WriteLine("D3200 not found"); return 1; }
            var info = NewValues(); var n = new PropertyKey(Client, 2); info.SetStringValue(ref n, "d3200-usbmem");
            var major = new PropertyKey(Client, 3); info.SetUnsignedIntegerValue(ref major, 1);
            var minor = new PropertyKey(Client, 4); info.SetUnsignedIntegerValue(ref minor, 0);
            var rev = new PropertyKey(Client, 5); info.SetUnsignedIntegerValue(ref rev, 0);
            device = Create<IDevice>("f7c0039a-4762-488a-b4b3-760ef9a1ba9b"); device.Open(camera, info);
            uint entered = NoData(EnterService);
            Console.WriteLine("enter service: 0x" + entered.ToString("X4"));
            try
            {
                if (args[0] == "read")
                {
                    byte[] b = Read(Convert.ToUInt32(args[1], 16), Convert.ToUInt32(args[2], 16));
                    Console.WriteLine(Hex(b));
                }
                else if (args[0] == "armtest")
                {
                    uint rc = NoData(Arm, 1, 0, 0); Console.WriteLine("FCB3(1) response 0x" + rc.ToString("X4"));
                }
                else if (args[0] == "writetest")
                {
                    uint target = 0x9D1A0000;
                    byte[] ptr = Read(0x9D9E4294, 4); uint basePtr = Big(ptr, 0);
                    Console.WriteLine("base [0x9D9E4294] = 0x" + basePtr.ToString("X8"));
                    Console.WriteLine("before: " + Hex(Read(target, 8)));
                    uint rcArm = NoData(Arm, 1, 0, 0); Console.WriteLine("FCB3(1) response 0x" + rcArm.ToString("X4"));
                    System.Threading.Thread.Sleep(500);
                    byte[] val = ParseHex("50524F44");
                    uint p1 = unchecked(target - basePtr);
                    Console.WriteLine("FD31 P1=0x" + p1.ToString("X8") + " len=" + val.Length);
                    uint rc = WriteData(WriteA, p1, val, false);
                    if (rc != 0x2001) { Console.WriteLine("retry with total-size key"); rc = WriteData(WriteA, p1, val, true); }
                    Console.WriteLine("after: " + Hex(Read(target, 8)));
                }
                else if (args[0] == "opcodes")
                {
                    IValues res = Command(11, p => { });
                    var k = M(1005); ICollectionPv coll; res.GetPropVariantCollectionValue(ref k, out coll);
                    uint cnt = 0; coll.GetCount(ref cnt); Console.WriteLine("supported vendor opcodes: " + cnt);
                    for (uint i = 0; i < cnt; i++) { PropVariant pv; coll.GetAt(i, out pv); Console.WriteLine("  op 0x" + pv.ul.ToString("X4")); }
                }
                else if (args[0] == "writetest3")
                {
                    uint target = 0x9D1A0000; uint basePtr = 0x9D979D64;
                    uint rcArm = NoData(Arm, 1, 0, 0); Console.WriteLine("FCB3(1) response 0x" + rcArm.ToString("X4"));
                    System.Threading.Thread.Sleep(500);
                    byte[] val = ParseHex("50524F44");
                    uint p1 = unchecked(target - basePtr);
                    Console.WriteLine("write-first FD31 P1=0x" + p1.ToString("X8"));
                    uint rc = WriteData(WriteA, p1, val, false);
                    Console.WriteLine("write returned 0x" + rc.ToString("X8"));
                    System.Threading.Thread.Sleep(300);
                    Console.WriteLine("after: " + Hex(Read(target, 8)));
                }
                else if (args[0] == "write")
                {
                    uint target = Convert.ToUInt32(args[1], 16); byte[] val = ParseHex(args[2]);
                    byte[] ptr = Read(0x9D9E4294, 4); uint basePtr = Big(ptr, 0);
                    uint rcArm = NoData(Arm, 1, 0, 0); Console.WriteLine("FCB3(1) response 0x" + rcArm.ToString("X4"));
                    System.Threading.Thread.Sleep(500);
                    uint p1 = unchecked(target - basePtr);
                    uint rc = WriteData(WriteA, p1, val, false);
                    if (rc != 0x2001) rc = WriteData(WriteA, p1, val, true);
                    Console.WriteLine("after: " + Hex(Read(target, (uint)val.Length)));
                }
            }
            finally { Console.WriteLine("exit service: 0x" + NoData(ExitService).ToString("X4")); device.Close(); }
            return 0;
        }
        catch (Exception e) { Console.WriteLine("error: " + e.Message); return 1; }
    }
}

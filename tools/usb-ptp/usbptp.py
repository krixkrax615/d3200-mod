#!/usr/bin/env python3
"""Raw PTP-over-USB client for Nikon D3200 using pyusb + libusb-package (WinUSB driver bound).
Commands: OpenSession, FC01 enter service, FC02 exit, FE34 read memory, FCB3 arm, FD31 write RAM.
Usage: python usbptp.py list | ptp | write <hexAddr> <hexBytes>
"""
import sys, struct, time
import usb.core, libusb_package

VID = 0x04b0
backend = libusb_package.get_libusb1_backend()

def find_cam():
    return list(usb.core.find(find_all=True, idVendor=VID, backend=backend))

def fmt_dev(d):
    return "%04x:%04x bus %s addr %s" % (d.idVendor, d.idProduct, getattr(d,'bus',None), getattr(d,'address',None))

def open_cam():
    devs = find_cam()
    if not devs: raise SystemExit("no Nikon USB device visible to libusb (is WinUSB driver bound?)")
    for d in devs:
        try:
            d.set_configuration()
        except Exception:
            pass
        try:
            cfg = d.get_active_configuration()
            for intf in cfg:
                eps = list(intf)
                ep_in = None; ep_out = None
                for ep in eps:
                    if (ep.bmAttributes & 3) == 2:
                        if ep.bEndpointAddress & 0x80: ep_in = ep
                        else: ep_out = ep
                if ep_in is not None and ep_out is not None:
                    try:
                        usb.util.claim_interface(d, intf.bInterfaceNumber)
                    except Exception:
                        continue
                    return d, ep_in, ep_out, intf.bInterfaceNumber
        except Exception:
            continue
    raise SystemExit("could not open/claim a PTP interface on Nikon device")

class Ptp:
    def __init__(self, dev, ep_in, ep_out):
        self.d=dev; self.ein=ep_in; self.eout=ep_out; self.tid=0
    def next_tid(self):
        self.tid=(self.tid+1)&0xFFFFFFFF; return self.tid
    def read_exact(self, n, timeout=2000):
        buf=bytearray()
        while len(buf)<n:
            chunk=self.ein.read(min(0x10000, n-len(buf)), timeout=timeout)
            if not chunk: break
            buf.extend(bytes(chunk))
        return bytes(buf)
    def read_container(self, timeout=2000):
        hdr=self.read_exact(12, timeout)
        if len(hdr)<12: raise RuntimeError("short header %d bytes: %s" % (len(hdr), hdr.hex()))
        length, typ, code, tid = struct.unpack('<IHHI', hdr)
        rest=b''
        if length>12:
            rest=self.read_exact(length-12, timeout)
            if len(rest)<length-12: raise RuntimeError("short container body: got %d of %d" % (len(rest), length-12))
        params=list(struct.unpack('<%dI'%(len(rest)//4), rest[:len(rest)//4*4])) if rest else []
        return length, typ, code, tid, rest, params
    def command(self, code, params=(), data_out=None, data_in=0, timeout=3000):
        tid=self.next_tid()
        cmd=struct.pack('<IHHI', 12+4*len(params), 1, code, tid)+b''.join(struct.pack('<I',x&0xFFFFFFFF) for x in params)
        self.eout.write(cmd, timeout=timeout)
        if data_out is not None:
            dc=struct.pack('<IHHI', 12+len(data_out), 2, code, tid)+data_out
            self.eout.write(dc, timeout=timeout)
        data=None
        if data_in:
            l,t,c,ti,body,params_r=self.read_container(timeout)
            if t!=2: raise RuntimeError("expected data container, got type %d code %04x"%(t,c))
            data=body
        l,t,c,ti,body,params_r=self.read_container(timeout)
        if t!=3: raise RuntimeError("expected response container, got type %d code %04x"%(t,c))
        return c, params_r, data

def session_open(p):
    rc,pr,_=p.command(0x1002,(1,)); print("OpenSession -> 0x%04X"%rc); return rc

def main():
    if len(sys.argv)<2: print(__doc__); return
    if sys.argv[1]=="list":
        for d in find_cam(): print(fmt_dev(d))
        return
    dev,ein,eout,ifn=open_cam()
    print("opened %s intf %s ep_in %02x ep_out %02x"%(fmt_dev(dev),ifn,ein.bEndpointAddress,eout.bEndpointAddress))
    p=Ptp(dev,ein,eout)
    try:
        if session_open(p)!=0x2001: return
        rc,pr,_=p.command(0xFC01,(0,0,0))
        print("FC01 -> 0x%04X params=%s"%(rc,pr))
        if sys.argv[1]=="ptp":
            rc,pr,data=p.command(0xFE34, (0x00063D16, 8, 0), data_in=1)
            print("FE34 0x63D16 -> resp 0x%04X data=%s"%(rc, data.hex() if data else None))
        elif sys.argv[1]=="write":
            addr=int(sys.argv[2],16); val=bytes.fromhex(sys.argv[3].replace(' ','').replace('-',''))
            rc,pr,data=p.command(0xFE34,(0x9D9E4294,4,0),data_in=1)
            base=struct.unpack('>I',data[:4])[0]
            print("base=0x%08X"%base)
            rc,pr,data=p.command(0xFE34,(addr,8,0),data_in=1); print("before:",data.hex())
            rc,pr,_=p.command(0xFCB3,(1,0,0)); print("FCB3(1) -> 0x%04X"%rc)
            p1=(addr-base)&0xFFFFFFFF
            rc,pr,_=p.command(0xFD31,(p1,len(val),0),data_out=val)
            print("FD31 write -> 0x%04X"%rc)
            time.sleep(0.2)
            rc,pr,data=p.command(0xFE34,(addr,8,0),data_in=1); print("after:",data.hex())
    finally:
        try:
            rc,pr,_=p.command(0xFC02,(0,0,0)); print("FC02 -> 0x%04X"%rc)
        except Exception as e: print("FC02 err",e)
        try:
            rc,pr,_=p.command(0x1003,()); print("CloseSession -> 0x%04X"%rc)
        except Exception as e: print("CloseSession err",e)

if __name__=="__main__":
    main()

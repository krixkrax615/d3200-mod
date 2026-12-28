# USB RAM-write: WinUSB + raw PTP (works) — 2026-12-28

Tools:
- `tools/usb-read/UsbMem.cs` / `UsbMem.exe` (WPD attempt; see below, failed FD31 data-out)
- `tools/usb-ptp/usbptp.py` (pyusb + libusb-package raw PTP client; **works** once camera bound to WinUSB)

## WinUSB bind
- Camera bound to WinUSB with Zadig 2.9 (target WinUSB, device "Nikon DSC D3200", USB ID `04b0:042c`).
- While bound to WinUSB, Windows' WPD/MTP view of the camera disappears (`UsbRead.exe` cannot see it).
  Revert: Device Manager -> uninstall the device -> scan for hardware changes (Windows reinstalls Nikon driver),
  or use Zadig to replace driver back (needs original driver package).

## Raw PTP protocol notes
- Endpoints: interface 0, `ep_in=0x81`, `ep_out=0x02`.
- Before vendor commands: MTP `OpenSession` (0x1002, param 1) -> 0x2001. After: `CloseSession` (0x1003).
- Vendor command params must be padded to 3 parameters (`FC01 (0,0,0)`, `FCB3 (1,0,0)`, `FE34 (addr,len,0)`,
  `FD31 (p1,len,0)`). Command with zero params gave PTP 0x2006.
- Data-in (FE34): send command container, read data container (type 2), then response container (type 3).
- Data-out (FD31): send command container, send data container (type 2), then read response.

## Camera results `[camera]`
- `python usbptp.py ptp`: OpenSession 0x2001, FC01 0x2001, FE34 0x63D16 -> `c0 64 f0 0c c0 f4 f0 0a`
  (matches hook build bytes), FC02 0x2001, CloseSession 0x2001.
- `python usbptp.py write 9D1A0000 50524F44`: base `[0x9D9E4294] = 0x9D979D64`; before `0000000000000000`;
  FCB3(1) 0x2001; **FD31 write -> 0x2001**; after `50524f4400000000`; FC02/CloseSession 0x2001.
- **Arbitrary FR-RAM write over USB works** via WinUSB raw PTP (`FD31` offset relative to base pointer,
  length <= 0x800; `FDC1` alternative with base `[0x9D9E42B0]`); reads via `FE34` any address.

## Failed WPD path (kept for reference)
- WPD `portable device` path: FC01/FCB3 arm accepted, FE34 reads work, but FD31 data-out failed with
  Windows `0x800700AA` (ERROR_BUSY) even write-first; WPD reported 0 supported vendor opcodes. Failed writes
  stuck the WPD PTP session (`0x8007001F`) until USB replug. See `tools/usb-read/UsbMem.cs`.

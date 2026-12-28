# D3200 firmware 1.04 — recovered symbol table

Written 2026-12-26. These function names are **embedded in the firmware itself**
as debug-trace strings (Nikon's own instrumentation). They are not inferences —
each name is a literal string in the image, and the address given is where that
string lives (the trace/log site inside or next to the named function). This is
the firmware's own self-description.

Source tree root: `C:\15_D800\_RELEASE\10_RiscFirm_D3200\Src\Product\...`
The D3200 RISC firmware shares its codebase family with the D800 (`15_D800`).
Kernel: **Softune REALOS/FR** — a µITRON RTOS for the Fujitsu FR CPU.

**308 named functions, 32 families.** Address convention: `mem = file + 0x40000`.

---

## Display subsystem (the largest named surface)

### `DisplayApi_*` — the display service API (28 funcs, 0x305320–0x306EEC)
The top-level display call surface. Everything draws through this.
`SetHdmiout`, `SetAvout`, `SetAvoutOsd`, `SetBlackback`, `DirectGetVramForVideo`,
`HdmiAudioStart/Stop/Standby`, `SetHdmiOutputRange`, `GetHdmiOutputFormat`,
`SetHdmiOutputFormat`, `GetHdmiSupportFormat`, `SetIllumiLevel`, `SetIlluminance`,
`SetTfrExrCtrl`, `StartVramCapture`, `StopVramCapture`, `GetCurrentVramInfo`,
`Update`, `On`, `Off`, `Ready`, `Standby`, `GetVram`, `ReleaseVram`,
`GetQueueingVramNum`, `OnNotifyCompletion_Hdmi`, `OnNotifyCompletion_Tft`.

### `TftTask_*` — LCD panel driver (49 funcs, 0x3074B8–0x308238+)
3-layer VRAM compositor for the rear LCD. Per-layer `InitVram_Layer1/2/3`,
`OnMessage_Update/GetVram/ReleaseVram/On/Off/Ready/Standby/GetCurrentVramInfo/
GetQueueingVramNum/IntErr/StartCaptureVram/StopCaptureVram/NotifyCompletion_CaptureVram`.
Plus `SetAvout`, `SetAvoutOsd`, `SetIllumiLevel`, `SetIlluminance`, `SetTfrExrCntl`,
`OnReadyProcess`, `Memset_byXch`, `OnNotifyCompletion_BacklightStandby`,
`OnMessage_TftBlStandbyNotify`.
Companion: `TftSubTask_*` (0x35D2AC) + `TftSubTaskApi_CaptureVram`.

### `TftBacklight_*` (4 funcs, 0x30B95C–0x30BAEC)
`On`, `Off`, `Standby`, `SetIllumiLevel` — the LCD backlight.

### `HdmiTask_*` — HDMI output (73 funcs, 0x309184–0x30A58C)
The full HDMI state machine. `Initialize`, `OnMessage_*` (the whole VRAM layer
set), `VideoStart_Phase1–4`, `VideoStop_Phase1–3`, `VideoStart_PostSequence`,
`AudioStart_Phase1/2`, `AudioStop_Phase1/2`, `OutputRestart_Sequence`,
`OutputStop_Sequence`, `RangeChange_Sequence`, `FormatChange_Sequence`,
`GetHdmiFormatSupportInfo`, `SourceClock_ChangeProcess`, `SourceClock_Select`,
`ExtClockOsc_Start/Stop`, `OnHdmiDetection`, `OnHpdDetection`, `OnRsenDetection`,
`HdmiConnection_Interrupt`, `HdmiConnection_FirstDetect`, `SetBlackback`,
`SetTfrExrCntl`, `Memset_byXch`, `InitVram_Layer1/2/3`.
Companions: `HdmiSubTask_*` (0x35D4B4), `HdmiSubTaskApi_CaptureVram`.

### `HdmiIF_*` / `HdmiTransmitter_*` / `HdmiDdc_*` / `HdmiTmds_*` / `HdmiCecTimer_*` (22 funcs)
The HDMI chip drivers: `HdmiIF_SetGainOffset/SetInputColorSpace/Standby`
(0x30DE4C); `HdmiTransmitter_AnalyzeEdid/AnalyzeOutputPossibleFormat/
StartIDCKClock/StopIDCKClock/SoftwareReset/Pre/Post` (0x313A48); `HdmiDdc_
ReadEdidBlock/EdidEnhancedDdcRead/EdidSequentialRead` (0x31341C — the EDID
read over DDC/I2C); `HdmiTmds_Audio_Ready`; `HdmiCecTimer_*` (0x308FC8).

### `DisplayCom_*` / `Video_*` / `VideoIF_*` (12 funcs)
`DisplayCom_MakeBitmap_Layer2/3`, `Bitmap_MakeLayer1`, `Memory_Allocate/Release`
(0x30BB84); `Video_GetVram/InitVram_Layer1/3`, `Memset_byXch` (0x30B718);
`VideoIF_VVch_BlackBack`, `VideoIF_OCch_BlackBack` (0x30B868).

---

## Audio subsystem (fully named)

### `AudioTask_*` (25 funcs, 0x2866B4–0x286F58)
The audio control task. `Initialize`, `OnMessage_TimerEvent/SetHpReturn/
SetHdmiPlay/GetVolumeLevel/SetBuffer/GetBuffer/OutputLine/OutputLevel[_FlgSet]/
InputLine[_FlgSet]/InputLevel[_FlgSet]/PlayEnd/PlayStart/PlayStandby/
RecEnd/RecPause/RecStart/RecStandby`, `SetAdjustMode`, `SetInputLevel`,
`CountAudioSample`, `SeekVolumePeakProcess`.

### `AudioApi_*` (17 funcs, 0x2871D0–0x2875A8)
The audio call surface: `RecStart/Stop/Pause/Standby`, `PlayStart/Stop/Standby`,
`SetOutputChannel/Level/Line`, `SetInputLine/Level`, `GetVolumeLevel`,
`GetOutputLine`, `SetHpReturn`, `SetHdmiPlay`, `OnNotifyCompletion`.

### `AudioDMAC_*` / `AudioDmaTask_*` / `AudioDmaApi_*` (25 funcs, 0x2837CC–0x283A84)
The audio DMA engine. Channels **1, 4, 5**. `Init_Ch1/4/5`, `Start_Ch1/4/5`,
`StopPlay_Ch1/4/5`, `StopRecord_Ch1/4/5`. `AudioDmaTask_OnMessage_*` handles
`Dma1_TransferComplete`, `StartRec/StopRec/PauseRec`, `StartPlay/StopPlay`,
`InitPlay/InitRec`, `StartHdmiFollowUpPlay/StopHdmiFollowUpPlay`, `TimerEvent`,
`CopyAudioData`.

### `AudioCodec_*` (9 funcs, 0x2822BC–0x282DA4)
The audio codec chip: `Initialize`, `PowerOn_First`, `PowerOn_Latter`,
`StartPlay/StopPlay`, `StartRecord/StopRecord`, `SetInputLevel`, `SetOutputLevel`.

### `AudioIF_*` / `AudioBuf_*` (9 funcs, 0x284398–0x287140)
`AudioIF_0ch_*` (record+play), `AudioIF_1ch_*` (play) — the per-channel audio
interface. `AudioBuf_Init`.

### `AudioSvcTask_*` / `AudioSvc_*` (10 funcs, 0x31263E–0x313054)
The audio service task (movie/audio coordination): `SetMovieRecStatus`,
`OnMessage_LineOutConnect/HeadPhoneConnect/HdmiConnect/SetMovieRecStatus`,
`Memory_Allocate/Release`, `Mailbox_SendMessage/MakeMessage`.
Related: `PlayFile_open`, `PlayFile_read` (0x312CA8) — playback file I/O.

---

## Movie engine

### `eMOVIE_IF_TYPE_*` — the movie record/playback command interface (23 commands)
At 0x0CE87C–0x0CF050. This is the **command set** the rest of the camera uses to
drive the movie engine — the boundary every movie patch reaches through.

**Playback commands** (`eMOVIE_IF_TYPE_PLAY_*`):
`INITIALIZE`, `FINALIZE`, `START`, `STOP`, `PAUSE`, `AUTO_PAUSE_ACK`, `RESUME`,
`FF` (fast-forward), `REW` (rewind), `KOMA_OKURI` (frame step forward),
`KOMA_MODOSHI` (frame step back), `JUMP_FRAME`, `SINGLE_TRIM`, `TTR_EXECUTE`,
`TTR_CANCEL`, `TTR_PAUSE`, `TTR_RESUME`.
*(KOMA_OKURI / KOMA_MODOSHI are Japanese: "frame advance" / "frame return".)*

**Record commands** (`eMOVIE_IF_TYPE_RECORD_*`):
`INITIALIZE`, `FINALIZE`, `START`, `STOP`, `PAUSE`, `RESUME`.

---

## GUI / menu (source files recovered)

`LiveViewCtl_Main` (0x27BA23), `PlayCtl_Thumnail` (0x27EFEC),
`Gui_CaptModeShootSetProc` (0x280340). Source files (from embedded paths):
`LiveViewCtl_Main.c`, `MenuConvertModeSet.c`, `MenuGuideDataControl.c`,
`MenuGuideShoot.c`, `PlayCtl_Thumnail.c`, `VideoMenuIEdit.c`, `VideoMenuSetup.c`,
`VideoMenuShoot.c`, `VideoMenuSub.c`, `VideoMenuTask.c`, `VideoMyMenu.c`,
`GraphLib.c` (the OSD drawing library), `DpsCommTask.c` (PictBridge/USB print).

---

## Imaging tables (named data)

- `Fluores_0` … `Fluores_6` (0x296890–0x296928) — fluorescent white-balance presets.
- `Rotation_0/1/2` (0x296374) — image rotation matrices/modes.

---

## Kernel syscalls (µITRON names — confirmed)

From the trace strings: `dly_tsk`, `get_mpf`, `get_mpl`, `rcv_msg`, `slp_tsk`,
`wai_flg`, `wai_sem`. The D3200 kernel is **Softune REALOS/FR**, a µITRON 3.0
RTOS. This confirms the syscall name mapping that `KERNEL-MAP.md` had marked
`[unverified]`.

---

## How to extend this table

The names above come from trace strings. Many more functions are **not** named
(they have no trace site). To name those, correlate: (1) the dispatch tables in
`KERNEL-MAP.md`, (2) the callers of named functions, (3) the hardware registers
each touches (`FIRMWARE-FULL-MAP.md` §2). A function that calls `AudioApi_RecStart`
and writes the audio DMA registers is part of the audio record path even without
its own string.

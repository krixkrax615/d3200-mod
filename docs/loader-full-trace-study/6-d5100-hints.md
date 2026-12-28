# 6 — D5100 hint files vs. D3200 boot-loader bytes (READ-ONLY comparison)

Agent F of 6. **Scope:** the two NikonHacker hint sets — `tools/nikon-firmware-tools/Java/Emulator/conf/bootflashD5100.dfr.txt` and the bootloader section of `tools/nikon-firmware-tools/Java/Emulator/conf/b640101b.dfr.txt`, plus the D5100 `.idc` notes in `tools/nikon-firmware-tools/IDA_files/D5100/` — used **as hints only**. Every transferred name/claim below is checked against our own bytes or marked `[unknown]` / `[guess]`.

**Tags:** `[code]` = proven by our disassembly/bytes; `[emulator]` = proven by executing our bytes in the NikonEmulator FR core; `[camera]` = camera observation (from earlier docs, not repeated here); `[doc claim]` = the hint file's own assertion; `[guess]` = D5100-derived name until the D3200 body is confirmed. "Computed calls are not proof of absence" applies to every negative below.

**Only proof (our bytes):**
- `resident.bin` 131,072 B at `0xE0000` (`file_offset = addr - 0xE0000`), `resident.asm` `0xE0000–0xFFFFF`
- `ramcode.bin` 43,272 B (`0xA908`) at `0x800813D0`, `ramcode.asm` `0x800813D0–0x8008BCD7`
- `ramdata.bin` 1,320 B (`0x528`) at `0x8008BCD8`
- main disassembly `%USERPROFILE%\AppData\Local\Temp\opencode\d3200-b1-full.asm`
- run-address kernel disassembly regenerated for this agent with the verified Dfr command into `loader-trace/agent6/kcode-wa.asm` (`-i 0x800800E0-0x800813D0=0xD34`, `-m …=CODE`).

Helper scripts/artifacts (none modify the repo): `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent6\` — `hints.py`, `maps.py`, `dump.py`, `survey.py` + `survey.txt`, `fnstarts.py` + `.txt`, `view.py` + `view1.txt`/`view2.txt`, `strings.py` + `.txt`, `inventory.py` + `.txt`, `kcode.dfr.txt`, `kcode.asm`, `kcode-wa.asm`, `HintRunProof.java`, `HintRunProof.out.txt`.

**Our six copy blocks, proven verbatim at `0xE0B14–0xE0BFA` in `resident.asm`** (`LDI:32 #len,R13` / `LDI:32 #src,R1` / `LDI:32 #dst,R0` / copy loop):

| len | ROM src | RAM dst |
|---|---|---|
| `0x38` | `0xE0C1C` | `0x80200000` |
| `0xE0` | `0xE0C54` | `0x80080000` |
| `0x12F0` | `0xE0D34` | `0x800800E0` |
| `0xA908` | `0xE254C` | `0x800813D0` |
| `0x528` | `0xE2024` | `0x8008BCD8` |
| `0x400` | `0xFFC00` | `0x8008C200` |

then `0x80200038` zero-filled for `0x520` bytes (`0xE0AEA–0xE0B00`), `0xE0BEC LDI:32 #0x8008C200,R0`, `0xE0BF2 MOV R0,TBR`, `0xE0BFA JMP @R0` to `0x800802EE`. `[code]`

---

## (a) Full inventory of the D5100 hints

**All lines below are `[doc claim]` / hints.** `Lnnn` = line number in the named hint file. Commented-out `#`/`##` lines are included because they are part of the bootloader section's mapping notes.

### bootflashD5100.dfr.txt — all `-i` / `-m` / `-t` / `-j` / `-s` lines

**`-i` mappings**
`L6`  `-i 0x000E0000-0x000FFFFF=0x00000000`
`L10`  `-i 0x80200000-0x8020003B=0x00000630`
`L18`  `-i 0x800813D0-0x8008C8A1=0x00001FA8`
`L21`  `-i 0x8008C8A4-0x8008CE0D=0x00001A3C`
`L24`  `-i 0x80080000-0x800800DF=0x0000066C`
`L28`  `-i 0x800800E0-0x800813CF=0x0000074C`
`L39`  `-i 0x8008CE10-0x8008D20F=0x0001FC00`
_(7 lines)_

**`-m` ranges**
`L11`  `-m 0x80200000-0x8020003B=DATA:L`
`L19`  `-m 0x800813D0-0x8008C8A1=CODE`
`L22`  `-m 0x8008C8A4-0x8008CE0D=DATA:W`
`L25`  `-m 0x80080000-0x800800DF=DATA:L`
`L29`  `-m 0x800800E0-0x800800FB=CODE`
`L30`  `-m 0x800800FC-0x8008025B=DATA:W`
`L31`  `-m 0x8008025C-0x80080339=CODE`
`L32`  `-m 0x8008033A-0x800803A6=DATA:W`
`L33`  `-m 0x800803A6-0x8008137F=CODE`
`L35`  `-m 0x80081380-0x80081393=DATA:L`
`L36`  `-m 0x80081394-0x800813CF=CODE`
`L40`  `-m 0x8008CE10-0x8008D20F=DATA:L`
`L44`  `-m 0x000E0000-0x000E062D=CODE`
`L47`  `-m 0x00ffbc0-0x000ffbdf=DATA:L`
_(14 lines)_

**`-t` table bases**
`L49`  `-t 0x000ffc00`

**`-j` computed jumps**
`L195`  `-j 0x80083900=@(0x8008C9A8+4*4)`
`L196`  `-j 0x80083870=@(0x8008C9B8+5*4)`
`L199`  `-j 0x80082446=0x8008265A`
`L201`  `-j 0x800824B4=0x80082564`
_(4 lines)_

**`-s` symbols 51–107 (kernel + loader top)** — *hint address and name*
`L51`  `-s 0xE060E=SetupHardware()`
`L53`  `-s 0x8008025C=sys_unsupported_function (R12 [OUT err_code])`
`L54`  `-s 0x80080260=sys_reserved_function (R12 [OUT err_code])`
`L55`  `-s 0x80080640=UpdateClock_ms()`
`L56`  `-s 0x800809CC=sys_set_tim(R4 [IN ptr_to_pk_tim], R12 [OUT err_code] /* Set System Clock */)`
`L57`  `-s 0x800809EA=sys_get_tim(R4 [IN ptr_to_pk_tim], R12 [OUT err_code] /* Get System Clock */)`
`L58`  `-s 0x80080A08=sys_dly_tsk(R4 [IN dly_tim], R12 [OUT err_code] /* Delay Task */)`
`L59`  `-s 0x80080AAC=sys_slp_tsk(R12 [OUT err_code] /* Sleep Task */)`
`L60`  `-s 0x80080AE2=sys_tslp_tsk(R4 [IN timeout], R12 [OUT err_code] /* Sleep Task with Timeout */)`
`L61`  `-s 0x80080B66=sys_wup_tsk(R4 [IN tsk_id], R12 [OUT err_code] /* Wakeup Other Task */)`
`L62`  `-s 0x80080BDC=sys_sta_tsk(R4 [IN tsk_id], R5 [IN tsk_param], R12 [OUT err_code] /* Start Task */)`
`L63`  `-s 0x80080C5A=sys_ext_tsk(R12 [OUT err_code] /* Exit Issuing Task */)`
`L64`  `-s 0x80080CB4=sys_ter_tsk(R4 [IN tsk_id], R12 [OUT err_code] /* Terminate Other Task */)`
`L65`  `-s 0x80080D52=sys_chg_pri(R4 [IN tsk_id], R5 [IN tsk_prio], R12 [OUT err_code] /* Change Task Priority */)`
`L66`  `-s 0x80080DC6=sys_get_tid(R12 [OUT err_code], R13 [OUT tsk_id] /* Get Task Identifier */)`
`L67`  `-s 0x80080DE6=sys_ref_tsk(R4 [IN ptr_to_pk_rtsk], R5 [IN tsk_id], R12 [OUT err_code] /* Get Task Status */)`
`L68`  `-s 0x80080E3A=krnl_TableGetRecord(R14 [IN ptr_table; OUT ptr_record], R4 [IN index_1_based])`
`L69`  `-s 0x80080EBA=sys_sig_sem(R4 [IN sem_id], R12 [OUT err_code] /* Signal Semaphore */)`
`L70`  `-s 0x80080EFC=sys_wai_sem(R4 [IN sem_id], R12 [OUT err_code] /* Wait on Semaphore */)`
`L71`  `-s 0x80080F3E=sys_preq_sem(R4 [IN sem_id], R12 [OUT err_code] /* Poll and request Semaphore */)`
`L72`  `-s 0x80080F72=sys_twai_sem(R4 [IN sem_id], R5 [IN timeout], R12 [OUT err_code] /* Wait on Semaphore with Timeout */)`
`L73`  `-s 0x80080FF8=sys_ref_sem(R4 [IN ptr_to_pk_rsem], R5 [IN sem_id], R12 [OUT err_code] /* Get Semaphore Status */)`
`L74`  `-s 0x80081042=sys_set_flg(R4 [IN flag_id], R5 [IN set_pattern], R12 [OUT err_code] /* Set Eventflag */)`
`L75`  `-s 0x800810DC=sys_clr_flg(R4 [IN flag_id], R5 [IN clr_pattern], R12 [OUT err_code] /* Clear Eventflag */)`
`L76`  `-s 0x80081104=sys_wai_flg(R5 [IN flag_id], R6 [IN wai_pattern], R7 [IN wait_flag_mode], R12 [OUT err_code], R13 [OUT flag_pattern] /* Wait for Eventflag */)`
`L77`  `-s 0x8008118C=sys_pol_flg(R5 [IN flag_id], R6 [IN wai_pattern], R7 [IN wait_flag_mode], R12 [OUT err_code], R13 [OUT flag_pattern] /* Wait for Eventflag, polling */)`
`L78`  `-s 0x800811E4=sys_twai_flg(R5 [IN flag_id], R6 [IN wai_pattern], R7 [IN wait_flag_mode], R12 [OUT err_code], R13 [IN timeout; OUT flag_pattern] /* Wait for Eventflag, with Timeout */)`
`L79`  `-s 0x80081350=sys_loc_cpu(R12 [OUT err_code] /* Lock CPU */)`
`L80`  `-s 0x80081364=sys_unl_cpu(R12 [OUT err_code] /* Unlock CPU */)`
`L81`  `-s 0x80081394=sys_get_ver(R4 [IN ptr_to_pk_ver], R12 [OUT err_code] /* Get Version Information */)`
`L83`  `-s 0x800804A8=SetupTCB`
`L84`  `-s 0x800813D0=task_0x01( /* Autorun */)`
`L85`  `-s 0x800819A0=task_0x02`
`L86`  `-s 0x80082C96=task_0x03`
`L87`  `-s 0x800803A6=StartTaskScheduling`
`L89`  `-s 0x8008197c=TryStartFirmwareEntry()`
`L90`  `-s 0x80082C80=startTask_0x03()`
`L91`  `-s 0x80081966=clearFlagsJumpToAddress(R4 [IN addr])`
`L92`  `-s 0x8008C0EA=return0(R4 [OUT 0])`
`L93`  `-s 0x8008C0EE=return0_8008c0ee(R4 [OUT 0])`
`L94`  `-s 0x8008C0F2=return0_8008c0f2(R4 [OUT 0])`
`L95`  `-s 0x8008C0F6=trap`
`L96`  `-s 0x800835C8=setupDlistItems()`
`L97`  `-s 0x800836D8=safeInsertDlist(R4 [IN item_index])`
`L98`  `-s 0x80083618=getDlistEntryIndex(R4 [OUT index_or_0])`
`L99`  `-s 0x80081430=insertDlistItem1()`
`L100`  `-s 0x80081586=loadFlashRFile(R4 [IN name])`
`L101`  `-s 0x80081760=loadFlashLFile(R4 [IN name])`
`L102`  `-s 0x8008222A=call_flashProgram(R4 [IN dstAddr], R5 [IN srcAddr], R6 [IN size])`
`L103`  `-s 0x80082210=call_flashErase(R4 [IN addr; OUT bool_ok],R5 [IN size])`
`L104`  `-s 0x80083916=ReloadTimer_InterruptHandler()`
`L105`  `-s 0x80081E9A=set80200060_00()`
`L106`  `-s 0x8008189A=FindFile(R4 [IN namemask;OUT found], R5 [IN ptr_foundname])`
`L107`  `-s 0x80082C38=getTimeMs(R4 [OUT time_in_ms])`
_(54 lines)_

**`-s` symbols 109–128 (flash / crt libraries)**
`L110`  `-s 0x80082192=flashWaitStatusArea(R4 [IN ptr; OUT bool_ok], R5 [IN halfword_count])`
`L111`  `-s 0x800821F2=flashExternChipReset()`
`L112`  `-s 0x80081FF0=flashEraseSectors(R4 [IN ptr; OUT bool_ok], R5 [IN size])`
`L113`  `-s 0x80081FAC=flashCheckErasedArea(R4 [IN ptr; OUT bool_ok],R5 [IN count])`
`L114`  `-s 0x800820EC=flashProgramHalfword(R4 [IN addr],R5 [IN hword])`
`L115`  `-s 0x80081F08=flashProgram(R4 [IN dstAddr], R5 [IN srcAddr], R6 [IN size])`
`L116`  `-s 0x80081EAE=flashErase(R4 [IN addr; OUT bool_ok],R5 [IN size])`
`L119`  `-s 0x8008C706=DIV_int(R4 [IN dividend; OUT quotient], R5 [IN divisor])`
`L120`  `-s 0x8008C754=MOD_int(R4 [IN dividend; OUT remainder], R5 [IN divisor])`
`L121`  `-s 0x8008C7A2=DIV_uint(R4 [IN dividend; OUT quotient], R5 [IN divisor])`
`L122`  `-s 0x8008C7EA=MOD_uint(R4 [IN dividend; OUT remainder], R5 [IN divisor])`
`L123`  `-s 0x8008C832=memcpy(R4 [IN dest], R5 [IN source], R6 [IN count])`
`L124`  `-s 0x8008C842=memset(R4 [IN dest], R5 [IN val], R6 [IN count])`
`L125`  `-s 0x8008C850=strcmp(R4 [IN str1; OUT int], R5 [IN str2])`
`L126`  `-s 0x8008c864=strcpy(R4 [IN dstAddr], R5 [IN srcAddr])`
`L127`  `-s 0x8008c872=strlen(R4 [IN addr])`
`L128`  `-s 0x8008C882=strncpy(R4 [IN dstString], R5 [IN srcString], R6 [IN len])`
_(17 lines)_

**`-s` symbols 130–155 (dlist / ATAM SD library)**
`L131`  `-s 0x800888E2=dlist_is_empty(R4 [IN ptr_to_element; OUT is_empty])`
`L132`  `-s 0x800888C6=dlist_init(R4 [IN ptr_to_list])`
`L133`  `-s 0x80088900=dlist_insert_before(R4 [IN ptr_to_element], R5 [IN ptr_to_new_element])`
`L134`  `-s 0x8008892E=dlist_insert_after(R4 [IN ptr_to_element], R5 [IN ptr_to_new_element])`
`L135`  `-s 0x80088960=dlist_remove(R4 [IN ptr_to_element])`
`L136`  `-s 0x80088988=dlist_remove_previous(R4 [IN ptr_to_element])`
`L137`  `-s 0x800889A2=dlist_remove_next(R4 [IN ptr_to_element])`
`L140`  `-s 0x800829CA=SDDriver_readMbr`
`L141`  `-s 0x80082564=SDDriver_dettach(R4 [IN half;OUT err])`
`L142`  `-s 0x8008265A=SDDriver_attach(R4 [IN half;OUT err], R5 [IN ptr_ptrDevInfo])`
`L143`  `-s 0x80082716=SDDriver_getSectorSizeOs(R4 [IN pDevInfo], R5 [IN ptr_bytePartitionType], R5 [IN ptr_SectorSize])`
`L144`  `-s 0x80082758=SDDriver_bread(R4 [IN ptr_ptrDevInfo; OUT err], R5 [IN startBlock], R6 [IN count], R7 [IN buf])`
`L145`  `-s 0x80082840=SDDriver_bwrite(R4 [IN ptr_ptrDevInfo; OUT err], R5 [IN startBlock], R6 [IN count], R7 [IN buf])`
`L146`  `-s 0x8008422C=SDDriver_interruptHandler()`
`L147`  `-s 0x800848C8=SDDriver_breadAbs(R4 [IN startBlock; OUT err], R5 [IN count], R6 [IN buf], R7 [IN ptr] /*, IN ptr_byte*/)`
`L148`  `-s 0x80084984=SDDriver_bwriteAbs(R4 [IN startBlock; OUT err], R5 [IN count], R6 [IN buf], R7 [IN ptr] /*, IN ptr_byte*/)`
`L149`  `-s 0x80084A52=SDDriver_getTimeMs(R4 [OUT time_in_ms])`
`L150`  `-s 0x80084A64=SDDriver_checkTimeout(R4 [IN halfIntervalMs; OUT expired],R5 [IN startTimeMs], R6 [IN numRetrys])`
`L151`  `-s 0x800878CE=SDHost_readWord(R4 [IN ptr;OUT word])`
`L152`  `-s 0x800878E4=SDHost_writeWord(R4 [IN ptr], R5 [IN word])`
`L153`  `-s 0x800878F8=SDHost_AndWord(R4 [IN ptr], R5 [IN ANDword])`
`L154`  `-s 0x80087912=SDHost_OrWord(R4 [IN ptr], R5 [IN ORword])`
`L155`  `-s 0x80087C3E=SDHost_DisableClock()`
_(23 lines)_

**`-s` symbols 156–188 (FAT / FS / MDF libraries)**
`L157`  `-s 0x8008B698=FAT16_IO_struct_setup`
`L158`  `-s 0x8008B83A=FAT32_IO_struct_setup`
`L159`  `-s 0x80082246=FSMedia_CreateDevices()`
`L160`  `-s 0x80082282=_FSMedia_CreateDeviceStructure(R4 [IN ptrDeviceStruct])`
`L161`  `-s 0x800824CC=FSMedia_GetDeviceStructure(R4 [IN devicename; OUT err], R5 [IN ptr_ptrDevice])`
`L162`  `-s 0x800823F0=FSMedia_Attach(R4 [IN devicename; OUT err], R5 [IN ptr_ptrFuncnames], R6 [IN ptr_ptrDevInfo])`
`L163`  `-s 0x8008246E=FSMedia_Dettach(R4 [IN devicename; OUT err], R5 [IN param2])`
`L166`  `-s 0x8008A18C=FS_startMDF()`
`L167`  `-s 0x8008A206=FS_endMDF()`
`L168`  `-s 0x8008BF76=FS_initDrv(R4 [IN drivename; OUT err], R5 [IN ptrFuncnames], R6 [IN ptrDevInfo])`
`L169`  `-s 0x8008C058=FS_endDrv(R4 [IN drivename; OUT err])`
`L170`  `-s 0x8008C182=_FS_DriveName(R4 [IN path; OUT err], R5 [IN for_drivename], R6 [IN ptr_ptr_rest_path])`
`L171`  `-s 0x8008C13E=_FS_getDriveIdx(R4 [IN drivename; OUT positiveIdx])`
`L173`  `-s 0x80089c6e=_FS_getDirCBPtr(R4 [IN dirnumHI; OUT err], R5 [IN dirnumLO], R6 [IN ptr_dirPtr])`
`L175`  `-s 0x800889BE=_FS_getFileCBPtr(R4 [IN filenumHI; OUT err], R5 [IN filenumLO], R6 [IN ptr_filePtr])`
`L177`  `-s 0x80089D64=FS_opendir(R4 [IN path; OUT err], R5 [IN ptr_dirnum])`
`L178`  `-s 0x80089FB0=FS_readdir(R4 [IN dirnum; OUT err], R5 [IN ptr_fsdirent])`
`L179`  `-s 0x8008A128=FS_closedir(R4 [IN dirnum; OUT err])`
`L180`  `-s 0x800895C0=FS_open(R4 [IN name;OUT filenum], R5 [IN mode], R6 [IN amode])`
`L181`  `-s 0x800896CA=FS_read(R4 [IN filenum;OUT err], R5 [IN buf], R6 [IN count], R7 [IN ptr_gotCount])`
`L182`  `-s 0x80089776=FS_close(R4 [IN filenum; OUT err])`
`L183`  `-s 0x80089818=FS_lseek(R4 [IN filenum; OUT pos], R5 [In offset], R6 [IN 0_set_1_current_2_end])`
`L184`  `-s 0x80089B3C=FS_mkdir(R4 [IN dirname;OUT err])`
`L185`  `-s 0x80089974=FAT_getVolLabel(R4 [IN drivename;OUT err], R5 [IN labelString12byte])`
`L186`  `-s 0x80089B3C=FS_getAttribute(R4 [IN filename;OUT err_or_byteAmode])`
`L187`  `-s 0x80089BC6=FS_getFreeSpace(R4 [IN drivename;OUT err], R5 [IN ptrClusterSize], R6 [IN ptrTotalClusters], R7 [IN ptrFreeClusters])`
_(26 lines; `L184` and `L186` share the same address `0x80089B3C` in the hint file)_

**`-s` symbols 189–203 (globals, misc)**
`L190`  `-s 0x8008000C=tblTaskData`
`L191`  `-s 0x80096330=pCurrentTCB`
`L193`  `-s 0x80800000=firmwareImage`
`L203`  `-s 0x80012345=_F(R4 [IN filenum; OUT pos], R5 [In offset])`
_(4 lines)_

### b640101b.dfr.txt — bootloader section

**Top-level `-i` / `-t`**
`L12`  `-i 0x00040000-0x00BFFFFF=0x00000000`
`L319`  `-t 0x000dfc00` (active; main-firmware vector table)
`L384`  `#-t 0x000FFC00` (commented; "Interrupt vector table BL")

**Bootloader-area `-m` / `-t` (lines 323–386, incl. commented)**
`L326`  `#-m 0x000E0000-0x000E064B=CODE`
`L327`  `##-m 0x000E064C-0x000E08C7=DATA:L`
`L328`  `#-m 0x000E08C8-0x000E09A5=CODE`
`L330`  `##-m 0x000E09A6-0x000E0A11=DATA:L` ("Copyright message")
`L331`  `#-m 0x000E0A12-0x000E1A3B=CODE`
`L332`  `##-m 0x000E1A3C-0x000E1BC7=DATA:L`
`L333`  `#-m 0x000E1BC8-0x000E1C0B=CODE`
`L334`  `##-m 0x000E1C0C-0x000E1FA7=DATA:L`
`L335`  `#-m 0x000E1FA8-0x000E2767=CODE`
`L337`  `#-m 0x000E2768-0x000ED479=CODE` ("probably not code")
`L339`  `##-m 0x000ED47A-0x000FFBBF=DATA:L` (`0xFF`)
`L342`  `##-m 0x000F528C-0x000F52A3=DATA:L` (table for jump at 008849EE)
`L344`  `##-m 0x000F52A4-0x000F52CF=DATA:L` (00884A56)
`L346`  `##-m 0x000F52D0-0x000F5383=DATA:L` (00884A8C)
`L348`  `##-m 0x000F5384-0x000F53B3=DATA:L` (00884AD4)
`L350`  `##-m 0x000F53B4-0x000F5467=DATA:L` (00884AEC)
`L352`  `##-m 0x000F5468-0x000F5497=DATA:L` (00884DE0)
`L354`  `##-m 0x000F5498-0x000F54C7=DATA:L` (00884EAA)
`L356`  `##-m 0x000F54C8-0x000F54DF=DATA:L` (008855C2)
`L358`  `##-m 0x000F54E0-0x000F54F7=DATA:L` (00885698)
`L361`  `##-m 0x000F5508-0x000F5537=DATA:L` (00885A28)
`L364`  `##-m 0x000F5C54-0x000F5C83=DATA:L` (00887206)
`L367`  `##-m 0x000F5600-0x000F562F=DATA:L` (008865BE)
`L370`  `##-m 0x000F5C84-0x000F5CAF=DATA:L` (0088759A)
`L372`  `##-m 0x000F5CB0-0x000F5CDB=DATA:L` (00887788)
`L374`  `##-m 0x000F5CDC-0x000F5CF3=DATA:L` (00887FAE)
`L376`  `##-m 0x000F5CF4-0x000F5D0B=DATA:L` (00888DD0)
`L379`  `##-m 0x000F5FF4-0x000F6023=DATA:L` (008898F6)
`L382`  `##-m 0x000FFBC0-0x000FFBF0=DATA:L` ("version number etc.")
_(30 `-m`/`-t` lines; `L324` header "ROM Bootloader Area 0x000e0000-0x000fffff - filled with 0xFF in normal FW", `L336` "probably not code", `L338` "0xFF", `L383` "Interrupt vector table BL.")_

**Copy-of-bootloader-to-RAM `-m` / `-t` (lines 1213–1225, incl. commented)**
`L1214`  `## Copy of Bootloader Area to RAM`
`L1216`  `##-m 0x80080000-0x800800DF=DATA:L`
`L1217`  `#-m 0x800800E0-0x800800FB=CODE`
`L1218`  `##-m 0x800800FC-0x8008025B=DATA:L`
`L1219`  `#-m 0x8008025C-0x8008C8A3=CODE`
`L1220`  `##-m 0x8008C8A4-0x8008CE0D=DATA:L`
`L1222`  `## Interrupt vector table copied from ROM`
`L1223`  `#-t 0x8008CE10`
_(10 lines incl. section separators)_

**Bootloader-area `-s` symbols (lines 2168–2192)**
`L2168`  `-s 0x000E0000=core_sub_E0000`
`L2169`  `-s 0x000E1FA8=boot_sub_E1FA8`
`L2170`  `-s 0x000E2008=boot_sub_E2008`
`L2171`  `-s 0x000E2030=boot_sub_E2030`
`L2172`  `-s 0x000E215E=boot_sub_E215E`
`L2173`  `-s 0x000E2338=boot_sub_E2338`
`L2174`  `-s 0x000E2472=boot_sub_E2472`
`L2175`  `-s 0x000E253E=boot_sub_E253E`
`L2176`  `-s 0x000E2554=boot_sub_E2554`
`L2177`  `-s 0x000E2578=boot_sub_E2578`
`L2178`  `-s 0x000E2D6A=core_Flash_Poll_DQ3`
`L2179`  `-s 0x000E8816=core_sub_E8816`
`L2180`  `-s 0x000E886A=core_sub_E886A`
`L2181`  `-s 0x000E88AA=core_sub_E88AA`
`L2182`  `-s 0x000ED2DE=_divi`
`L2183`  `-s 0x000ED32C=_modi`
`L2184`  `-s 0x000ED37A=_udivi`
`L2185`  `-s 0x000ED3C2=_umodi`
`L2186`  `-s 0x000ED40A=memcpy_0`
`L2187`  `-s 0x000ED41A=memset_0`
`L2188`  `-s 0x000ED428=strcmp_0`
`L2189`  `-s 0x000ED43C=strcpy_0`
`L2190`  `-s 0x000ED44A=strlen_0`
`L2191`  `-s 0x000ED45A=strncpy_0`
`L2192`  `-s 0x00100000=toggle_5000010B_x02`
_(25 lines)_

**Hint-to-hint consistency `[doc claim]`.** With `run = 0x800813D0 + (rom - 0xE1FA8)` (derived from `L18`/`L335`), every b640101b boot-area symbol from `0xE1FA8` onward maps exactly onto a bootflashD5100 `-s` address with a matching role, e.g. `L2169 boot_sub_E1FA8` → `0x800813D0 task_0x01`; `L2172 boot_sub_E215E` → `0x80081586 loadFlashRFile`; `L2173 boot_sub_E2338` → `0x80081760 loadFlashLFile`; `L2174 boot_sub_E2472` → `0x8008189A FindFile`; `L2175 boot_sub_E253E` → `0x80081966 clearFlagsJumpToAddress`; `L2176 boot_sub_E2554` → `0x8008197c TryStartFirmwareEntry`; `L2177 boot_sub_E2578` → `0x800819A0 task_0x02`; `L2182 _divi` → `0x8008C706 DIV_int`; `L2186 memcpy_0` → `0x8008C832 memcpy`. `tools/nikon-firmware-tools/IDA_files/D5100/D5100_CORE_setup.idc` and `D5100_Load_E_F_ROM.idc` independently list the same six D5100 copy blocks (`0xE0630→0x80200000 0x3C`, `0xE1FA8→0x800813D0 0xB4D2`, `0xE1A3C→0x8008C8A4 0x56A`, `0xE066C→0x80080000 0xE0`, `0xE074C→0x800800E0 0x12F0`, `0xFFC00→0x8008CE10 0x400`). This only shows the **hints agree with each other**; it is not proof about D3200 bytes.

---

## (b) Verification table

How to read: "our bytes" are verbatim from `resident.bin`/`ramcode.bin`/`ramdata.bin` at the *same* address (or the noted mapped source). `CONFIRMED` = our bytes at that address are consistent with the hint's role; `DIFFERS` = our bytes there are something else (role/attribution cannot be transferred); `[unknown]` = not decidable from our bytes. D5100-derived names remain `[guess]` until the body is confirmed.

### B.1 Prioritised hint symbols

| Hint (`[doc claim]`) | Our address | Our bytes / first instructions at that address (`[code]`) | Verdict | Evidence |
|---|---|---|---|---|
| `0x8008197c=TryStartFirmwareEntry()` `L89` | `0x8008197C` (ramcode off `0x5AC`) | `3F F0 E0 13 8B 50 A4 C0 …` → `8008197C 3FF0 ST R0,@(R14,-0x004)`; `8008197E E013 BRA 0x800819A6`; `80081980 8B50 MOV R5,R0` … i.e. the local-variable save in our LED blink task that begins at `0x80081968` | **DIFFERS** (name `[guess]`) | Our "read `[0xDFFFC]` and jump unless blank" body is at `0x80081944` (`1781 ST RP,@-R15; 0F02 ENTER #0x008; 9BD0 FFFC LDI:20 #0xDFFFC,R0; 0400 LD @R0,R0; A9F0 CMP2 #-1,R0; E301 BNE 0x80081958; …; 80081960 D7E6 CALL 0x8008192E`), i.e. `0x38` earlier. `[emulator]` running our bytes from `0x8008197C` gives `0x8008197C → 0x8008197E → 0x800819A6 → 0x800819A8 → 0x800819AA → 0x800819AC → 0x800819B0`, no `[0xDFFFC]` access. |
| `0x80081966=clearFlagsJumpToAddress(R4 [IN addr])` `L91` | `0x80081966` (off `0x596`) | `97 20 17 81 0F 02 …` → `80081966 9720 RET`; `80081968 1781 ST RP,@-R15` | **DIFFERS** at this address; D3200 analogue is at `0x8008192E` (`1704 ST R4,@-R15; 1781 ST RP,@-R15; 0F01 ENTER #0x004; C000 LDI:8 #0,R0; 14F0 ST R0,@R15; 0790 LD @R15+,PS; 9704 JMP @R4`), which is `CALL`ed from `0x80081960`; name `[guess]` | `[emulator]` from `0x80081966` → `0x80081966 (RET) → stub RP`. Our `0x8008192E` body restores PS and jumps to `R4`, matching the *shape* of the D5100 name, but that is a body-shape inference, `[guess]`. |
| `0x800813D0=task_0x01 (Autorun)` `L84` | `0x800813D0` (off `0x0`) | `17 08 17 81 0F 01 9F 88 50 00 01 00 …` → `ST R8,@-R15; ST RP,@-R15; ENTER #0x004; LDI:32 #0x50000100,R8; LDI:32 #0x80082882,R12; CALL @R12; CALL 0x80081442; CALL 0x8008146A` | **CONFIRMED** as a function-start/autorun task; name `[guess]` | Canonical prologue; our task table `0x8008000C` (below) lists entry `0x800813D0` as task id 1. `[emulator]` `0x800813D0 → 0x800813D2 → 0x800813D4 → 0x800813D6`. |
| `0x800819A0=task_0x02` `L85` | `0x800819A0` (off `0x5D0`) | `2F F0 A5 F0 3F F0 2F F0 …` → `LD @(R14,-0x004),R0; ADD2 #-1,R0; ST R0,@(R14,-0x004); LD @(R14,-0x004),R0` (LED-loop counter decrement) | **DIFFERS**; our task id 2 entry is `0x80081968` (`1781 ST RP,@-R15; 0F02 ENTER #0x008; 9F85 5000 0100 LDI:32 #0x50000100,R5`), `−0x38` | Task table word `0x8008003C = 0x80081968`; `[emulator]` from `0x800819A0` → `0x800819A2 → 0x800819A4 → 0x800819A6 → …`. |
| `0x80082C96=task_0x03` `L86` | `0x80082C96` (off `0x18C6`) | `9F A0 8B 94 C0 05 9B 06 01 00 …` → `80082C96 9FA0 NOP` (delay slot after `80082C94 1F40 INT #0x40`); `80082C98 8B94 MOV R9,R4`; `80082CA0 9F8C 8008 BC76 LDI:32 #0x8008BC76,R12` | **DIFFERS**; no task entry there. Our task id 3 entry is `0x80082898` (`1781 ST RP,@-R15; 0F01 ENTER #0x004; D029 CALL 0x800828F0`) | Task table `0x80080058 = 0x80082898`; `0x80082C96` is inside the serial-command function starting `0x80082C5E` (`8FF0 STM1 (R8,R9,R10,R11); 1781 …; 0F04 ENTER #0x010`), itself `CALL`ed at `0x800828C4`. `[emulator]` `0x80082C96 → 0x80082C98 → 0x80082C9A → 0x80082C9C → 0x80082CA0`. |
| `0x80082C80=startTask_0x03()` `L90` | `0x80082C80` (off `0x18B0`) | `7F D0 C0 00 7F E0 C0 00 7F F0 …` → `STB R0,@(R14,-0x03); LDI:8 #0,R0; STB R0,@(R14,-0x02); …` (local byte-zeroing in the `0x80082C5E` function) | **DIFFERS** | Our `sys_sta_tsk` start of task 3 is at `0x80082882` (`1781 ST RP,@-R15; 0F01 ENTER #0x004; C034 LDI:8 #3,R4; C005 LDI:8 #0,R5; CE9C LDI:8 #0xE9,R12; 978C EXTSB R12; 1F40 INT #0x40`), `CALL`ed from `0x800813E2`. `0xE9` → `0x80080BDC` in our own syscall table (B.2). |
| `0x80081586=loadFlashRFile(R4 [IN name])` `L100` | `0x80081586` (off `0x1B6`) | `8D 0F 97 20 17 04 8F C0 17 81 0F 15 …` → `LDM1 (R8,R9,R10,R11); RET` (epilogue of the card task `0x8008146A`); `8008158A 1704 ST R4,@-R15; 8FC0 STM1 (R8,R9); 1781 ST RP,@-R15; 0F15 ENTER #0x054` | **DIFFERS** by `+4`; our R-file loader starts `0x8008158A` | `0x80081566 D011 CALL 0x8008158A` after `L830`/`R830` search; body checks `0xC80000` at `0x800815A4 9F81 00C8 0000 LDI:32 #0x00C80000,R1`. Name `[guess]`. |
| `0x80081760=loadFlashLFile(R4 [IN name])` `L101` | `0x80081760` (off `0x390`) | `E0 7B CB 04 97 84 A6 E4 …` → `BRA 0x80081858` inside our L-file loader | **DIFFERS**; our L-file loader starts `0x8008173C` (`1704 ST R4,@-R15; 8FC0 STM1 (R8,R9); 1781 …; 0F15 ENTER #0x054`), `−0x24` | `0x8008157A D0E0 CALL 0x8008173C`; body checks `0x20000` at `0x80081756 9B21 0000 LDI:20 #0x20000,R1`. Name `[guess]`. |
| `0x8008222A=call_flashProgram` `L102` | `0x8008222A` (off `0xE5A`) | `4F FD 8B 81 A4 41 B4 2D 00 10 …` → `LDUH @(R14,-0x002),R13; MOV R8,R1; ADD #4,R1; LSL #2,R13` (mid-function) | **DIFFERS** | Nearest function start in our code `0x800821F0`; no prologue at `0x8008222A`. |
| `0x80082210=call_flashErase` `L103` | `0x80082210` (off `0xE40`) | `3F D4 2F D0 A8 00 E3 04 …` → `ST R4,@(R14,-0x00C); LD @(R14,-0x00C),R0; CMP #0,R0; BNE 0x80082220` | **DIFFERS** | Mid-function; `0x8008220E D19A CALL 0x80082544` precedes it. |
| `0x80081EAE=flashErase` `L116` | `0x80081EAE` (off `0xADE`) | `E3 F0 C0 04 9F 90 07 81 …` → `BNE 0x80081E90; LDI:8 #0,R4; LEAVE; LD @R15+,RP` | **DIFFERS** | Epilogue of `0x80081E90`-ish function; next prologue `0x80081EB8` (`17 04 8F E0 17 81 0F 04`). |
| `0x80081F08=flashProgram` `L115` | `0x80081F08` (off `0xB38`) | `97 0C 9F 80 80 20 00 00 …` → `JMP @R12 ; 0x8008201C`, then `80081F0A 9F80 8020 0000 LDI:32 #0x80200000,R0` | **DIFFERS** | Tail-jump instruction, not a function entry; our next prologue is `0x80081F0A`. |
| `0x800895C0=FS_open` `L180` | `0x800895C0` (off `0x81F0`) | `8F C0 17 81 0F 02 9F 84 80 20 00 34 …` → `STM1 (R8,R9); ST RP,@-R15; ENTER #0x008; LDI:32 #0x80200034,R4; LD @R4,R0` | **CONFIRMED** as a function start with the FS-open call shape; name `[guess]` | `0x800814B8 9F8C 8008 95C0 LDI:32 #0x800895C0,R12; 971C CALL @R12` and again `0x80081520 9F8C 8008 95C0` after the retry; the argument setup at `0x80081490 9F84 8008 BD20 LDI:32 #0x8008BD20,R4` precedes a different call (`0x8008149C → 0x80082026`), so the exact `R4` value at the `0x800895C0` call is `[unknown]` here. Body uses `0x80200034` file-state word. |
| `0x800896CA=FS_read` `L181` | `0x800896CA` (off `0x82FA`) | `97 20 17 06 8F F0 17 81 0F 02 …` → `RET`, then `800896CC 1706 ST R6,@-R15` | **DIFFERS** by `+2` | Our next function `0x800896CC` has a file-record multiply (`CC80 LDI:8 #0xC8,R0; AF04 MUL R0,R4`); our card task calls `0x8008963A` at `0x800814EE`, a different address. Name `[guess]`. |
| `0x80082564=SDDriver_dettach` `L141` | `0x80082564` (off `0x1194`) | `C0 00 5F F0 4F F0 A8 20 …` → `LDI:8 #0,R0; STH R0,@(R14,-0x002); LDUH @(R14,-0x002),R0; CMP #2,R0` | **DIFFERS** | Our function starting `0x80082544` (`8E0C STM0 (R4,R5); 1781 ST RP,@-R15; 0F02 ENTER #0x008`) contains this loop; `0x80082564` is its branch target from `0x8008255A E304 BNE 0x80082564`. |
| `0x8008265A=SDDriver_attach` `L142` | `0x8008265A` (off `0x128A`) | `FF FF FC CE 9F 8C 80 08 28 24 97 0C …` | **DIFFERS** | No instruction boundary: `0xFFFFFCCE` is the immediate of `80082658 9F84 FFFF FCCE LDI:32 #0xFFFFFCCE,R4`; next instruction `8008265E LDI:32 #0x80082824,R12; 80082664 JMP @R12`. |
| `0x80082758=SDDriver_bread` `L144` | `0x80082758` (off `0x1388`) | `2F C0 C0 11 C1 4D 12 01 …` → `LD @(R14,-0x010),R0; LDI:8 #1,R1; LDI:8 #0x14,R13; STB R1,@(R13,R0)` | **DIFFERS** | Mid-function; our `0x80082840` ISR-adjacent prologue `0F01 ENTER #0x004` is the only hint-range prologue nearby. |
| `0x8008422C=SDDriver_interruptHandler` `L146` | `0x8008422C` (off `0x2E5C`) | `A6 40 CC 0C A6 C0 C0 01 …` → `ADD R4,R0; LDI:8 #0xC0,R12; ADD R12,R0; LDI:8 #0,R1` | **DIFFERS** by `+0x52` | Our INT#60 handler entry from our vector table is `0x8008427E` (`8ECE STM0 (R0,R1,R4,R5,R6); 8F0C STM1 (R12,R13); 1781 ST RP,@-R15; 0F01 ENTER #0x004`); `[emulator]` `INT#60 → 0x8008427E` is documented in `docs/RECOVERY-DEEP.md`. |
| `0x80082C38=getTimeMs` `L107` | `0x80082C38` (off `0x1868`) | `9F 8C 80 20 00 FC 14 C0 …` → `LDI:32 #0x802000FC,R12; ST R0,@R12` | **DIFFERS** (role) | It stores a computed table pointer into `0x802000FC` inside `0x80082BE8`; not a millisecond getter. `0x80082C36 A6C0 ADD R12,R0` with `R12=0x8008BDAC`. |
| `0x8008C0EA`–`0x8008C0F6` `return0`/`trap` `L92–95` | same addresses, inside **our ramdata** (`0x8008BCD8–0x8008C200`) | `0x8008C0EA`: `B7 6E 80 08 B7 86 80 08 B7 6E 80 08 B7 86 80 08`; `0x8008C0EE`: `B7 86 80 08 B7 6E 80 08 B7 86 80 08 B7 86 00 08`; `0x8008C0F2`: `B7 6E 80 08 B7 86 80 08 B7 86 00 08 08 08 08 08`; `0x8008C0F6`: `B7 86 80 08 B7 86 00 08 08 08 …` | **DIFFERS** | These are DATA bytes in our copied ramdata, not `RET`/`LDI:8 #0` stubs; the addresses are not instruction boundaries in our `ramcode.asm`. |
| `memcpy` `0x8008C832` / `strcmp` `0x8008C850` / `0x8008C842`–`0x8008C882` `L123–128` | same run addresses | **no bytes in our images**: our six copies end at `0x8008C600` (`0x8008C200+0x400`); `0x8008C600` upward is not copied by our resident code | **DIFFERS (region absent from our copied images)**; runtime contents `[unknown]` | `[code]` the copy loops at `0xE0B14–0xE0BEA` are the only ROM→RAM transfers; D5100 `-m 0x800813D0-0x8008C8A1=CODE` covers these addresses, ours ends `0x8008BCD7`. |
| `tblTaskData` `0x8008000C` `L190` | `0x8008000C` (source `resident.bin 0xE0C60`) | Word `0x0003001C`, then `0x80080010 = 0x8009565C`, `0x80080014 = 0x00010003`, `0x80080020 = 0x800813D0`, `0x8008003C = 0x80081968`, `0x80080058 = 0x80082898` | **CONFIRMED** as a 3-entry, 28-byte-record task table; name `[guess]` | Three entries `(id,prio,entry)` = `(1,3,0x800813D0)`, `(2,2,0x80081968)`, `(3,1,0x80082898)` with stack bases `0x80202508`/`0x80202908`/`0x80202D08`. |
| `firmwareImage` `0x80800000` `L193` | no image mapped at `0x80800000` | — (label only) | role **CONFIRMED** as a destination/buffer pointer used by our R/L loaders; contents `[unknown]` | `[code]` `80081608 9F85 8080 0000 LDI:32 #0x80800000,R5`, `800816F4`, `800817AC` and `800816C4 9F85 8080 0000` with `0x00100000` adds. |
| `SetupHardware()` `0xE060E` `L51` | `0xE060E` (resident off `0x60E`) | `9F 80 40 17 30 00 C0 01 15 01 9F 80 40 07 30 40 …` → `LDI:32 #0x40173000,R0; LDI:8 #0,R1; STH R1,@R0; LDI:32 #0x40073040,R0` | **DIFFERS** (no function boundary; mid chip-select init) | Our power-on code runs `0xE0000–0xE0BFA` (`0xE0BFA JMP @R0`), with a ROM-resident callback at `0xE0BFC`. `0xE060E` is one of a series of `0x4007xxxx`/`0x4017xxxx` writes (`0xE0604`, `0xE060E`, `0xE0618`, `0xE0624`, `0xE0630`, …). Name `[guess]`. |
| `sys_*` `0x8008025C–0x800813CF` `L53–81` | same addresses | see B.2 | **CONFIRMED** as syscall handler entries; names `[guess]` | Our own u16 syscall offset table at `0x800800FC–0x8008025B` (176 entries, base `0x8008025C`) points to exactly the 27 handler addresses named in the hints. |

### B.2 Our kernel syscall table (independent `[code]` check of the `sys_*` hints)

`800802A0 B41C LSL #1,R12`; `800802A2 9F8D 8008 025C LDI:32 #0x8008025C,R13`; `800802A8 01CC LDUH @(R13,R12),R12`; `800802AA 97AC EXTSH R12`; `800802AC A6DC ADD R13,R12`; `800802AE 971C CALL @R12` `[code]`. With `R12` = sign-extended 8-bit syscall number, the 176 halfwords at `0x800800FC–0x8008025B` resolve to **27 distinct handlers, all of which are `-s` addresses in bootflashD5100.dfr.txt**, with none extra/missing:

| our handler | syscall # (hex) | hint name (`[guess]`) |
|---|---|---|
| `0x8008025C` | `0x50,0x51,0x52,0x53,0x54,0x58,0x59,0x62…` (91 syscall numbers) | `sys_unsupported_function` — our bytes `9F20 RET:D; CEFC LDI:8 #0xEF,R12` |
| `0x80080260` | `0x57,0x5A,0x5B,0x5C,0x5D,0x5E,0x5F,0x60…` (60 syscall numbers) | `sys_reserved_function` — our bytes `9F20 RET:D; CECC LDI:8 #0xEC,R12` |
| `0x800809CC` | `0xAD` | `sys_set_tim` |
| `0x800809EA` | `0xAC` | `sys_get_tim` |
| `0x80080A08` | `0xAB` | `sys_dly_tsk` |
| `0x80080AAC` | `0xDA` | `sys_slp_tsk` |
| `0x80080AE2` | `0xDB` | `sys_tslp_tsk` |
| `0x80080B66` | `0xD9` | `sys_wup_tsk` |
| `0x80080BDC` | `0xE9` | `sys_sta_tsk` |
| `0x80080C5A` | `0xEB` | `sys_ext_tsk` |
| `0x80080CB4` | `0xE7` | `sys_ter_tsk` |
| `0x80080D52` | `0xE5` | `sys_chg_pri` |
| `0x80080DC6` | `0xE8` | `sys_get_tid` |
| `0x80080DE6` | `0xEC` | `sys_ref_tsk` |
| `0x80080EBA` | `0xC9` | `sys_sig_sem` |
| `0x80080EFC` | `0xCB` | `sys_wai_sem` |
| `0x80080F3E` | `0x95` | `sys_preq_sem` |
| `0x80080F72` | `0x55` | `sys_twai_sem` |
| `0x80080FF8` | `0xCC` | `sys_ref_sem` |
| `0x80081042` | `0xD0` | `sys_set_flg` |
| `0x800810DC` | `0xD1` | `sys_clr_flg` |
| `0x80081104` | `0xD2` | `sys_wai_flg` |
| `0x8008118C` | `0x96` | `sys_pol_flg` |
| `0x800811E4` | `0x56` | `sys_twai_flg` |
| `0x80081350` | `0xF8` | `sys_loc_cpu` |
| `0x80081364` | `0xF9` | `sys_unl_cpu` |
| `0x80081394` | `0xF0` | `sys_get_ver` |

`[code]` all 32 kernel-region `-s` addresses are instruction boundaries in our `kcode-wa.asm`; e.g. `0x8008025C 9F20 RET:D`, `0x80080640 1781 ST RP,@-R15`, `0x800809CC 8B4E MOV R4,R14` (leaf prologue after `9730 RETI; 9FA0 NOP`), `0x80081394 9F8E 8008 1380 LDI:32 #0x80081380,R14`. Our kernel's `-m` boundaries also match the D5100 hints: `0x8008033A–0x800803A4` is ASCII `"Softune REALOS/FR is Realtime OS for FR Family, based on micro-ITRON COPYRIGHT(C) FUJITSU LIMITED 1994-1999"` (hint `L32 DATA:W`), `0x80081380` sys-ver data (hint `L35 DATA:L`), and `0x80080264` begins the INT#40 dispatcher (hint `L31 CODE`). A body-level cross-check: our LED task uses `0xAB` (`sys_dly_tsk`) at `0x8008198A`/`0x800819B0` and `0xAD` (`sys_set_tim`) at `0x800819CE`, consistent with the hint names. **The names themselves remain `[guess]`/`[doc claim]`; only the "syscall handler at this number" role is proven by our bytes.**

### B.3 Ranges, tables, `-t`, `-j`

| Hint | Our bytes (`[code]`) | Verdict |
|---|---|---|
| `L49 -t 0x000ffc00` vs our vector source | `0xFFC00`: `80 08 00 F4 80 08 00 F4 …`; 256 BE words, 11 distinct values: `0x800800F4` ×244, `0x800802E2` ×3, `0x80080264`, `0x80080820`, `0x8008427E`, `0x80081BE2`, `0x80081BC0`, `0x8008345A`, `0x80087D68`, `0x80083550`, `0x000E0000` (last word at `0xFFFFC`) | **CONFIRMED** — ROM vector-table base `0xFFC00` is the same as the hint (`L49`, `L384`); `0xFFFFC = 0x000E0000`. |
| `L39 -i 0x8008CE10-0x8008D20F=0x0001FC00` / `L1223 #-t 0x8008CE10` vs our TBR | `0xE0BD2 9F81 000F FC00 LDI:32 #0x000FFC00,R1`, `0xE0BD8 9F80 8008 C200 LDI:32 #0x8008C200,R0`, `0xE0BEC 9F80 8008 C200`, `0xE0BF2 B300 MOV R0,TBR` | **DIFFERS** — our RAM vector base/TBR `0x8008C200`, D5100 `0x8008CE10` (`−0xC10`); the ROM source `0xFFC00` is common. `[emulator]` with `TBR=0x8008C200`: INT#0 → `0xE0000`, INT#1/100/255 → `0x800800F4`, INT#20 → `0x80083550`, INT#63 → `0x80080820`, INT#64 (`INT #0x40`) → `0x80080264` (offset `TBR+0x3FC-imm*4`). |
| `L19 -m 0x800813D0-0x8008C8A1=CODE` vs ours | ours `0x800813D0-0x8008BCD7` (`0xA908`, `ram.dfr.txt`); first bytes `17 08 17 81 0F 01 9F 88 50 00 01 00 …` | **DIFFERS** in size (`−0xBCA`); same start. |
| `L22 -m 0x8008C8A4-0x8008CE0D=DATA:W` vs our ramdata | ours `0x8008BCD8-0x8008C200` (`0x528`); first words `0x413A5C00` ×3 ("A:\\"), then `0x8008BCE4 "L830????.BIN"`, `0x8008BCF4 "R830????.BIN"` | **DIFFERS** in base (`−0xBCC`) and size (`−0x42`). |
| `L10 -i 0x80200000-0x8020003B=0x630` vs our `0x80200000` block | ours `0x38` bytes from `0xE0C1C`: `80 08 BD 28 80 08 21 9A 80 08 22 90 …`; zero-fill `0x80200038` for `0x520` | **DIFFERS** in size (`0x38` vs `0x3C`) and source. |
| `L47 -m 0x00ffbc0-0x000ffbdf=DATA:L` | our `0xFFBC0`: `00 0F FB C4 56 65 72 2E 30 2E 30 33 20 20 51 30` = `\0\x0f\xfb\xc4Ver.0.03  Q0830 2011/09/12\0\0` | **CONFIRMED** as a version/version-block region; our string differs from any D5100 value (`[unknown]`, no D5100 bytes). |
| `L195–196 -j` computed jumps | `0x80083900`: `00 00 92 10 14 80 9F 84 …` (no instruction boundary, inside `800838FE 9B41 0000 LDI:20 #0x40000,R1`); `0x80083870`: same 16-byte pattern `00 00 92 10 14 80 9F 84 …`. Their table bases `0x8008C9A8`/`0x8008C9B8` are above our last copy (`0x8008C600`) → no image mapped | **DIFFERS** / `[unknown]` runtime contents. |
| `L199/L201 -j 0x80082446=0x8008265A`, `0x800824B4=0x80082564` | `0x80082446`: `78 34 97 1C 9F 84 FF FF FC CE …` (immediate tail of `80082442 9F8C 8008 7834`); `0x800824B4`: `04 00 3F C0 E0 02 2F B0 …` (immediate tail of `800824AA 9B01 0400`). Neither is an instruction boundary in our `ramcode.asm` | **DIFFERS**. |
| b640101b ROM symbols vs our `resident.bin` at same ROM addresses | `0xE1FA8`: `82 56 E2 10 C1 04 74 D4 CF F7 73 07 9F 20 …` (our `task_0x01` bytes are at `0xE254C`: `17 08 17 81 0F 01 …`); `0xE2030`: `4C 38 33 30 3F 3F 3F 3F 2E 42 49 4E` = `"L830????.BIN"`; `0xE215E`: `00 10 00 00 00 20 00 00 …` (data); `0xED2DE`, `0xED40A`, `0xED428`, `0xED45A`, `0xED47A`: all `FF FF FF …` | **DIFFERS**: those ROM addresses hold different data/0xFF in our image; our code ends `0xECE54` and `0xECE54–0xFFBBF` is all `0xFF` (77,164 bytes, 0 non-`FF`). |

### B.4 Other `-s` hints (compact `[code]` survey)

Boundary = the address is an instruction boundary in our `ramcode.asm` (`ins.json`, 17,733 instructions). "mid" = an instruction boundary but not a function start. Full raw bytes for every hint address are in `loader-trace/agent6/survey.txt`.

| Hint addr / name | Our bytes at that address | Boundary | Verdict |
|---|---|---|---|
| `0x800835C8 setupDlistItems` | `0F 01 9F 90 07 81 97 20 …` `ENTER #0x004` | `ENTER` (prologue) | **CONFIRMED** (function start); name `[guess]` |
| `0x800821F2 flashExternChipReset` | `0F 04 9F 88 80 20 00 B4 …` `ENTER #0x010` at `0x800821F2` (nearest prologue `0x800821F0`) | `ENTER` | **CONFIRMED** (function start); +2 epilogue alignment |
| `0x80082840 SDDriver_bwrite` | `0F 01 9B 00 00 B0 91 10 …` `ENTER #0x004` | `ENTER` | **CONFIRMED** (function start) |
| `0x800878E4 SDHost_writeWord` | `0F 01 9F 84 64 00 00 00 …` `ENTER #0x004` | `ENTER` | **CONFIRMED** (function start) |
| `0x800836D8 safeInsertDlist`, `0x80083618 getDlistEntryIndex`, `0x80081430 insertDlistItem1`, `0x80083916 ReloadTimer_InterruptHandler`, `0x80081E9A set80200060_00`, `0x80082192 flashWaitStatusArea`, `0x80081FF0 flashEraseSectors`, `0x80081FAC flashCheckErasedArea`, `0x800820EC flashProgramHalfword`, `0x800829CA SDDriver_readMbr`, `0x80082716 SDDriver_getSectorSizeOs`, `0x8008422C` (see B.1), `0x800848C8`, `0x80084984`, `0x80084A52`, `0x800878CE`, `0x80087912`, `0x80087C3E`, `0x8008B698`, `0x8008B83A`, `0x80082246`, `0x80082282`, `0x800824CC`, `0x800823F0`, `0x8008246E`, `0x8008A18C`, `0x8008A206`, `0x80089C6E`, `0x800889BE`, `0x80089D64`, `0x80089FB0`, `0x8008A128`, `0x800895C0` (B.1), `0x80089776`, `0x80089818`, `0x80089B3C`, `0x80089974`, `0x80089BC6`, `0x800888E2`, `0x800888C6`, `0x80088900`, `0x8008892E`, `0x80088960`, `0x80088988`, `0x800889A2` | e.g. `0x800836D8 C041 LDI:8 #4,R1`; `0x80082192 0781 LD @R15+,RP`; `0x80083916 9F8C 8008 74B4 LDI:32 #0x800874B4,R12`; `0x8008A128 E038 BRA 0x8008A19A`; `0x80089D64 3089 ST R9,@(R14,0x020)` | most are **mid** | **DIFFERS** at those exact addresses (no prologue); nearest function starts are listed in `fnstarts.txt`. Names `[guess]`. |
| `0x8008189A FindFile`, `0x8008265A`, `0x80084A64`, `0x800878F8`, `0x8008BF76`, `0x8008C058`, `0x8008C13E`, `0x8008C182` | `0x8008189A 95 5C 97 1C C0 04 …` (no boundary); `0x80084A64 48 FC 97 0C …` (no boundary); `0x8008BF76 B2 80 80 08 B2 80 80 08 …` (ramdata words); `0x8008C182 00 00 …` (ramdata zeros); `0x8008C13E 90 90 90 90 90 90 80 80 …` | no boundary / data | **DIFFERS**; `[code]` our name-mask file search is at `0x80081862` (`CALL`ed at `0x8008155E` and `0x80081572`), `−0x38`; calling it "FindFile" is `[guess]`. |
| `0x80096330 pCurrentTCB`, `0x80012345 _F`, `0x8008C706`–`0x8008C882` crt library | no bytes in our copied images | — | `[unknown]` / **DIFFERS** (region absent); see (f). |

---

## (c) Differences (each proved by our bytes unless noted)

1. **ROM copy-source offsets** `[code]`: D5100 hints `0xE0630(0x3C), 0xE066C(0xE0), 0xE074C(0x12F0), 0xE1A3C(0x56A), 0xE1FA8(0xB4D2), 0xFFC00(0x400)`; ours `0xE0C1C(0x38), 0xE0C54(0xE0), 0xE0D34(0x12F0), 0xE2024(0x528), 0xE254C(0xA908), 0xFFC00(0x400)`. Shifts: `+0x5EC`, then a consistent `+0x5E8` for three blocks (our init-data block is 4 B shorter), then `+0x5A4`. Our `resident.bin` bytes at the D5100 source offsets are not the corresponding bodies: `0xE074C = 80 00 15 01 9F 80…` (chip-select writes) vs our kernel start `0xE0D34 = 97 20 97 20 …`; `0xE1FA8 = 82 56 E2 10 …` vs our autorun task `0xE254C = 17 08 17 81 0F 01 …`.
2. **Sizes** `[code]`: ramcode `0xA908` vs `0xB4D2` (`−0xBCA`); data `0x528` vs `0x56A` (`−0x42`); init-data `0x38` vs `0x3C`. Code ends ours `0xECE54`, D5100 hint `0xED47A`; our `0xECE54–0xFFBBF` is 77,164 bytes of `0xFF`, i.e. D5100's crt library ROM addresses `0xED2DE–0xED45A` (`_divi`/`memcpy_0`/`strcmp_0`/…) are **0xFF = absent** in our image. Our `0x8008C706–0x8008C882` (D5100 `DIV_int`…`strncpy`) lies above our last copied byte `0x8008C600`.
3. **Vector table base / TBR** `[code]`+`[emulator]`: ROM source `0xFFC00` common; RAM destination/TBR ours `0x8008C200` vs hint `0x8008CE10` (`−0xC10`). Our table: 244×`0x800800F4`, 3×`0x800802E2`, 11 distinct values, `0xFFFFC = 0x000E0000`. `[emulator]` INT#64 → `0x80080264` (the `INT #0x40` dispatcher).
4. **Task set** `[code]`: our `tblTaskData` word `0x0003001C` and 3 records → entries `0x800813D0`, `0x80081968`, `0x80082898`. D5100 hints `task_0x01 0x800813D0`, `task_0x02 0x800819A0`, `task_0x03 0x80082C96`. Same task count (3), different entries for ids 2/3 (`−0x38`, `−0x3FE`); `0x80082C96` in ours is a `NOP` inside serial-command function `0x80082C5E`. **No fourth task** is present in our table.
5. **Loader function layout** `[code]`: consistent `−0x38` shift in the `0x80081862–0x800819BA` region (hint `FindFile 0x8008189A` → ours `0x80081862`; hint `TryStartFirmwareEntry 0x8008197c` → ours `0x80081944`; hint `task_0x02 0x800819A0` → ours `0x80081968`; hint `clearFlagsJumpToAddress 0x80081966` → ours `0x8008192E`), but not globally: hint `loadFlashRFile 0x80081586` → ours `0x8008158A` (`+4`), hint `loadFlashLFile 0x80081760` → ours `0x8008173C` (`−0x24`). So the code is **structurally different**, not a constant rebase.
6. **Filename patterns** `[code]`: our only `.BIN` strings in `resident.bin`/`ramcode.bin`/`ramdata.bin` (ASCII ≥5) are `"R830????.BIN"` (`0xE2040`, `0x8008BCF4`) and `"L830????.BIN"` (`0xE2030`, `0x8008BCE4`); the hint files contain **no filename string or `-s` name with `.BIN`**, only `loadFlashRFile`/`loadFlashLFile`. Our version string at `0xFFBC0` is `Ver.0.03  Q0830 2011/09/12`. D5100's filename pattern is `[unknown]`.
7. **Other devices / service or test modes** `[code]`: no service/test-mode strings in our loader bytes; only `"A:\"` ×3, `"R/L830????.BIN"`, `"tJVOL"`, `"Softune REALOS/FR …"` and the version string. The hint files' `-s` list contains no service/test-mode symbol in the bootloader section; b640101b's `service_*`/`StartUSBService`/`ribery_boot` symbols are in the **main firmware** (`0x100000`+), outside the boot area.
8. **Port constants** `[code]`: our `ramcode.bin` (loader code) contains only `0x50000000`, `0x50000004`, `0x50000100` (×12), `0x50000107`, `0x5000010C` (×18) as `LDI:32` immediates; our `resident.bin` additionally uses `0x50000119` (3 refs: `0xE026A`, `0xE0280`, `0xE0A92`), `0x50000102` (3), `0x50000219` (2), and many `0x5000xxxx` port-init writes. The hint files' bootloader section has **no port-input constant** other than b640101b `L2192 -s 0x00100000=toggle_5000010B_x02` (main firmware) and `L51 -s 0xE060E=SetupHardware()`. So no port constant can be transferred; D5100's port constants `[unknown]`.
9. **`-j` computed-jump targets** `[code]`: D5100's `-j` addresses (`0x80083900`, `0x80083870`, `0x80082446`, `0x800824B4`) are inside immediates or mid-function in our ramcode; their D5100 tables at `0x8008C9A8`/`0x8008C9B8` are not in our copied images. **Computed calls are not proof of absence** of an equivalent mechanism.
10. **Kernel block is the exception — it matches** `[code]`: our kernel copy `0x800800E0–0x800813D0` (`0x12F0`, same size as the hint's `L28`) has the same internal `-m` boundaries (DATA:W syscall table `0x800800FC–0x8008025B`, dispatcher CODE `0x8008025C–0x80080339`, `"Softune REALOS/FR"` string `0x8008033A–0x800803A4`, sys-ver DATA:L `0x80081380–0x80081393`) and all 27 of our resolved syscall handlers are named at the identical addresses in the hints. Only the **ROM source offset** differs (`+0x5E8`). Byte-for-byte identity of the D5100 bodies `[unknown]` (no D5100 boot-flash bytes).

---

## (d) Entry-condition relevance (the user's question)

The D3200 entry condition, proven in `docs/RESIDENT-CODE.md`, `docs/RECOVERY-PIN.md`, `docs/RECOVERY-DEEP.md`: at `0xE026A–0xE029E` the resident code reads bit 2 (`0x04`) of `0x50000119` (`0xE0270 LDUB @R1,R0`, `0xE0274 AND R1,R0` with `R1=0x04`, `0xE028C BEQ 0xE02A0`) and `[0xDFFFC]` (`0xE028E LDI:20 #0xDFFFC,R0`, `0xE029C BEQ 0xE02A0`, `0xE029E JMP @R1`); `0xE027E` copies the bit to bit 7 of `0x50000102`. **Card task only runs after `0xE02A0` → `JMP 0x800802EE`.** `[code]` `[emulator]` (four branch combinations, agent D).

For each hint candidate: **our code address (if any), what it does, whether it can change bit 2 / blank `[0xDFFFC]` / reach the loader**, and proof status.

| Candidate | Our address / what our bytes do | Can change bit 2 / `[0xDFFFC]` / reach loader? | Status |
|---|---|---|---|
| **Other port inputs** (hint files have none in the bootloader section; b640101b `L2192 toggle_5000010B_x02` is main firmware `0x100000`) | Our loader `ramcode.bin` never forms `0x50000119` as an immediate; only `0x50000100`, `0x50000107`, `0x5000010C`, `0x50000000`, `0x50000004`. Our resident has exactly 3 refs to `0x50000119`: two reads in the reset block (`0xE026A`, `0xE0280`) and one `STB R1(=0),@0x50000119` at `0xE0A9A`, which lies **after** the `0xE02A0` branch (stay-resident path). `0xE0A9C` sets `0x50000219=0x79` (direction). | **No static reference found** in loader code to `0x50000119` (computed call not excluded). The `0xE0A9A` write can only be reached after the decision, so it cannot change the bit that `0xE0274` already consumed; `[code]` for instruction order, `[emulator]` not run for this specific path. | `[code]` negative + `[unknown]` for any hardware/other-port cause. **No button/pin is inferred from D5100 notes.** |
| **`task_0x03` (`0x80082C96`) / `startTask_0x03` (`0x80082C80`)** | Our bytes there are `9FA0 NOP` / `7FD0 STB R0,@(R14,-0x03)` inside `0x80082C5E` (serial-command checksum/buffer function, `CALL`ed from task 3 at `0x800828C4`). Our task table has exactly 3 tasks, id 3 = `0x80082898`; `0x80082882` calls `sys_sta_tsk(3)` via `INT #0x40` / `0xE9`. | **Not relevant**: these addresses are not task entries or task-start logic in our bytes; no task-0x03-specific branch into the reset block. No static reference to `0x50000119`, `0x50000102` or `0xDFFFC` in that region (computed call not excluded). | `[code]` DIFFERS; `[guess]` about any alternate D5100 "task_0x03" role. |
| **Other filenames / devices** | Only `"R830????.BIN"` (`0x8008BCF4`, source `0xE2040`) and `"L830????.BIN"` (`0x8008BCE4`, source `0xE2030`); searched by `0x80081862` (`CALL`ed at `0x8008155E`/`0x80081572`) **after** the `0xE02A0` copy/jump. Hint files name no `.BIN` file. `[code]` our ramdata starts with three `"A:\"` words (`0x413A5C00` at `0x8008BCD8`/`0x8008BCDC`/`0x8008BCE0`); no USB/service/test string appears anywhere in our loader bytes. | **Not relevant** to the reset decision: `0xE026A–0xE029E` contains no card access and no reference to those strings; `[code]`, `[emulator]` reset-branch runs use no card. Card/flash loaders can only blank `[0xDFFFC]` *after* the loader is already running (`0x80081660` erase chain), which is a different, already-documented path. | `[code]` + `[unknown]` for D5100's filenames. |
| **Service / test modes** | No service/test-mode string or symbol in our loader bytes; b640101b's service symbols are main-firmware (`0x12AED8 StartUSBService`, etc.), i.e. in the program reached via `0xE029E JMP @R1`. | **Not relevant** to reaching the loader: they execute only in the main-program branch, not the resident branch. No static reference found from them to `0x50000119`/`0xDFFFC` in our loader bytes (computed call not excluded). | `[code]` negative; `[unknown]` for runtime main-firmware behaviour. |
| **`SetupHardware` (`0xE060E`)** | Our `0xE060E` is a `9F80 4017 3000 LDI:32 #0x40173000,R0; C001 LDI:8 #0,R1; 1501 STH R1,@R0` chip-select write inside the `0xE0000–0xE0BFA` power-on sequence. `0xE060E > 0xE02A0`, so it is reached only on the stay-resident path **after** the `0xE028C`/`0xE029C` decision. Our own pre-decision setup at `0xE0000–0xE029E` sets stack/TBR/chip-selects and reads the port. | **Not relevant** to the gate value: no static reference to `0x50000119` at `0xE060E`; `[code]` no branch back into `0xE026A–0xE029E` from that region (computed call not excluded). | `[code]` negative; name `[guess]`. |
| **Try-start-firmware logic** (`TryStartFirmwareEntry 0x8008197c`, `clearFlagsJumpToAddress 0x80081966`) | Our analogue chain is `0x80081944` (reads `[0xDFFFC]`, `CMP2 #-1`, `BNE 0x80081958`, `CALL 0x8008192E` which restores PS and `JMP @R4`), reached from the card task when no R830/L830 name matched (`0x8008157E`) and from the driver-open failure (`0x800814AC`). | **Cannot change bit 2**; it *reads* `[0xDFFFC]` and jumps to it unless blank. It is a **consequence** of already being in the loader, not an entry path into it. `[code]` call graph; `[emulator]` four-branch reset proof in `docs/RECOVERY-DEEP.md`. No static reference to `0x50000119` in the chain. | `[code]` / `[emulator]` (existing docs); names `[guess]`. |
| **Interrupt vectors** (`-t 0x000ffc00`, `-t 0x8008CE10`) | Our vector table at `0xFFC00` copied to `0x8008C200`, `TBR=0x8008C200`; `0xFFFFC = 0x000E0000` (INT#0 → `0xE0000`). `[emulator]` fetches with our table reproduced. | **Not a loader entry path from the reset block**: `0xE0000` is the reset vector target (INT#0), reached at power-on; no vector word lands in `0xE0000–0xFFFFF` other than `0xFFFFC` itself. The loader is entered by the `0xE028C`/`0xE029C` branches, not by an INT. `[code]` + `[emulator]`. | `[code]` / `[emulator]`; D5100's TBR behaviour `[unknown]` (no D5100 bytes). |
| **`sys_*`, `FS_*`, `SDDriver_*`, `flash*`, crt library, `-j` tables** | See B.2–B.4: kernel syscalls at identical addresses (shared ITRON kernel), FS/SD/flash library symbols mostly at different addresses or mid-function; no `0x50000119` immediate in `ramcode.bin` anywhere. | **No static reference found** to bit 2, `0x50000102` bit 7 or `[0xDFFFC]` outside the already-documented `0x80081944` chain (computed call not excluded). | `[code]` negative; semantics of each name `[guess]`. |

**Answer to the user's question:** nothing in the hint set — no other port input, no `task_0x03`, no other filename/device, no service/test mode, no `SetupHardware`, no try-start-firmware body, no interrupt vector — adds a proven D3200 entry path or a proven way to change bit 2 of `0x50000119` / blank `[0xDFFFC]` before the decision. The only overlapping concepts are the try-start-firmware/vector mechanisms, which our bytes show operate **after** the decision. This is a **no static reference found (computed call not excluded)** result, not a proof of absence. No button/pin is inferred from the D5100 notes.

---

## (e) Emulator proof (`[emulator]`)

**Harness:** `%USERPROFILE%\AppData\Local\Temp\opencode\loader-trace\agent6\HintRunProof.java` (compiled class and output `HintRunProof.out.txt` in the same temp folder). It uses the project's own `FrEmulator`/`FrCPUState`/`DebuggableMemory`/`FrInterruptController`, loads `resident.bin` at `0xE0000`, reconstructs our six RAM copy blocks from our own bytes exactly as `resident.asm 0xE0B14–0xE0BFA` does, then single-steps **our real bytes** from hint addresses; finally calls `FrInterruptController.processInterrupt` for a vector fetch with `TBR=0x8008C200`.

**Results (verbatim PC traces, real bytes):**
```
TryStartFirmwareEntry hint     start=0x8008197C : 0x8008197C 0x8008197E 0x800819A6 0x800819A6 0x800819A8 0x800819AA 0x800819AC 0x800819B0
clearFlagsJumpToAddress hint   start=0x80081966 : 0x80081966 0x8008197C 0x8008197C 0x8008197E
task_0x02 hint                 start=0x800819A0 : 0x800819A0 0x800819A0 0x800819A2 0x800819A4 0x800819A6 0x800819A8 0x800819AA 0x800819AC
task_0x03 hint                 start=0x80082C96 : 0x80082C96 0x80082C96 0x80082C98 0x80082C9A 0x80082C9C 0x80082CA0
startTask_0x03 hint            start=0x80082C80 : 0x80082C80 0x80082C82 0x80082C84 0x80082C86 0x80082C88 0x80082C8A
loadFlashRFile hint            start=0x80081586 : 0x80081586 0x80081588 0x80081588 0x80081588
task_0x01 hint                 start=0x800813D0 : 0x800813D0 0x800813D0 0x800813D2 0x800813D4 0x800813D6 0x800813D6
our try-start-firmware         start=0x80081944 : 0x80081944 0x80081944 0x80081944 0x80081946 0x80081948 0x80081948 0x8008194C 0x8008194C 0x8008194E 0x80081950
vectorFetch INT#0 -> pc=0x000E0000
vectorFetch INT#1 -> pc=0x800800F4
vectorFetch INT#20 -> pc=0x80083550
vectorFetch INT#63 -> pc=0x80080820
vectorFetch INT#64 -> pc=0x80080264
vectorFetch INT#100 -> pc=0x800800F4
vectorFetch INT#255 -> pc=0x800800F4
```
The `INT#64 → 0x80080264` fetch is the `INT #0x40` dispatcher that uses `0x8008025C` as its u16-offset base (B.2). The vector results match the independently documented `[emulator]` vector fetch in `docs/RECOVERY-DEEP.md` §3.1.

**Stubs / limits:** ports `0x50000000–0x5000FFFF`, `0x80200000–0x8020FFFF`, and RAM pages are zeroed anonymous `DebuggableMemory`; no SD card, no flash model, no real I/O, no peripheral interrupts beyond the attached controller. Registers are zeroed except `SP=0x80207FFC`, `RP=0x8008197C` (safe `RET` stub), `R14=0x80209000`, `TBR=0x8008C200`; each run is ≤10 clock ticks (PC repeats come from the FR pipeline/delay slots). This proves only **instruction flow at those addresses**, not hardware state, and does not model the camera's port inputs.

---

## (f) Explicit `[unknown]` list (address + what would settle it)

| Address / item | `[unknown]` | What would settle it (not performed) |
|---|---|---|
| `0x8008C706–0x8008C882` (D5100 `DIV_int`…`strncpy`), `0x8008C8A4–0x8008CE0D`, `0x8008CE10–0x8008D20F`, `0x8008C9A8`/`0x8008C9B8` `-j` tables, `0x80096330 pCurrentTCB`, `0x80012345 _F`, `0x80800000 firmwareImage` contents, `0x80080000`-region runtime values | Runtime contents of RAM above our last copied byte `0x8008C600`; whether our kernel/ramcode bodies are byte-identical to the D5100 symbol bodies; whether equivalent crt/FS routines exist at other run addresses | **D5100 boot-flash image** (`mem_0_0e0000.bin`/`mem_0_0f0000.bin` named in `D5100_Load_E_F_ROM.idc`) for byte comparison — verified absent: `decoded-d5100/b640101b.bin` and `a640m010201.bin` are all `0xFF` at ROM `0xE0000–0xFFFFF`, and the `.idc` path `C:\Users\spilgrim\...` does not exist. |
| `0x50000119` bit 2 physical source; any other port input that could clear the bit | What drives the gate at power-on | **SoC/port manual** or **runtime read** (`[camera]` clean USB read of `0x50000118–0x5000011B` while each control is held), not performed here (no USB). |
| `0xE060E SetupHardware` role; `0xE1FA8`/`0xE2030`/`0xED2DE` D5100 boot-area symbols | What those ROM addresses do in the D5100 boot flash | D5100 boot-flash image + disassembly; our bytes there are different/0xFF. |
| `[0xDFFFC]` value on a real camera; whether it can be left blank at power-on | runtime flash state | **camera USB read** / flash model with power-cut emulation (no USB, no flash here). |
| D5100 filenames for `loadFlashRFile`/`loadFlashLFile`; any D5100 service/test mode or other port inputs relevant to its entry | D5100's own entry condition | D5100 boot-flash image + its disassembly; no such hints exist in the two `.dfr.txt` files or `.idc` notes. |
| semantics of every transferred `sys_*`/`FS_*`/`SDDriver_*`/`flash*` name in our build | whether the D5100 name is correct for the D3200 body | full body disassembly/call-graph of each; only "syscall handler at this number" is proven here. |

### Tagged summary (≤300 words)

`[doc claim]` The two hint files describe the **same** D5100 boot flash: `run = 0x800813D0 + (rom - 0xE1FA8)` maps every b640101b boot-area symbol onto a bootflashD5100 `-s` address with a matching role, and `D5100_CORE_setup.idc`/`D5100_Load_E_F_ROM.idc` list the same six copy blocks. `[code]` Our kernel block is the one strong match: same `0x12F0` size, same internal CODE/DATA boundaries, and our own 176-entry u16 syscall offset table (`0x800800FC–0x8008025B`, base `0x8008025C`) resolves to exactly the 27 handler addresses named in the hints — so `sys_*` roles transfer, names stay `[guess]`. `[code]` Everywhere else the D3200 loader differs: ROM copy sources shift `+0x5E8`/`+0x5A4`, ramcode is `0xA908` vs `0xB4D2`, ramdata `0x528` vs `0x56A`, vector RAM base/TBR `0x8008C200` vs `0x8008CE10`, D5100 crt-library ROM addresses are `0xFF` in our image. `[code]`/`[emulator]` `TryStartFirmwareEntry 0x8008197c`, `clearFlagsJumpToAddress 0x80081966`, `task_0x02 0x800819A0`, `task_0x03 0x80082C96`, `startTask_0x03 0x80082C80`, `loadFlashRFile 0x80081586`, `loadFlashLFile 0x80081760`, `FS_read 0x800896CA` and most flash/SD/FS symbols land mid-function or mid-instruction in our bytes; our analogues are at `0x80081944`, `0x8008192E`, `0x80081968`, `0x80082898`, `0x80082882`, `0x8008158A`, `0x8008173C`, `0x800896CC`. `[code]` Our task table has 3 tasks; only two filename patterns (`R/L830????.BIN`); no `0x50000119` immediate in loader code. `[code]`/`[emulator]` Nothing in the hints adds a proven entry path or changes bit 2 / `[0xDFFFC]` before `0xE028C`: **no static reference found (computed call not excluded)**. No button/pin inferred. `[unknown]` D5100 byte comparison needs the absent boot-flash image; runtime RAM/flash state needs a camera USB read; port semantics need the SoC manual.

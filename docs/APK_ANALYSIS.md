# 参考 APK 与 GhostSam 逆向分析（2027-01-01）

## 1. 三个参考 APK

| 文件 | 内部标识 | 载荷资产 | 说明 |
|---|---|---|---|
| `CVE-2026.apk` | Kotlin/Compose，引用 `me.weishu.kernelsu` 与 Shizuku | `assets/s9380_poc`(482184) `kernelsu.bin`(343952) `kernelsu_legacy.bin`(337336) `ksud`(6441784) `postroot.sh`(5112) | 较新的 S938x 通用打包；流程与下者一致 |
| `CVE-99491-S9380-HK.apk` | 同上（仅 `s9380_poc` 为 481864，HK 固件变体） | 同上 | 部署到 `/data/local/tmp/{s9380_poc,ksud,kernelsu.bin,kernelsu_legacy.bin,postroot.sh}` 后执行 PoC；PoC 从 `/proc/kallsyms` 进程内 patch ko 符号并 `insmod allow_shell=1` + late-load。成功后可 `ksud late-load --soft-reboot`，`postroot.sh` 负责修复 LSPosed service.sh、切换 ksud 版本、重开管理器。要求内核模块 32687（S2.2）以支持 `do_report_event` 4 号事件 |
| `CVE-2026-143204.apk` | 原生 `com.uar.exploit2`（`MainActivity` / `AboutActivity`），版本串 `2.46-s25-6.6.127-v50-s22ksu-quietspray`，目标 `Samsung Galaxy S25 Ultra (SM-S9380)` | `lib/arm64-v8a/{libuar.so,libksulaunch.so,libuarmonitor.so,libkeeper.so,libksud_s22.so}`；`libuar.so` 导出 JNI `Java_com_uar_exploit2_MainActivity_{runExploit,handoffFdToRootKeeper,prepareKeeperChannel}` | UAR S25 控制台：JNI 直接跑 UAR 竞争，成功后由 `libksulaunch` 启动 ksud late-load（KernelSU S2.2 32687），`libkeeper` 保持 root 通道；支持管理器包：`me.weishu.kernelsu`、`com.kowx712.kernelsu`、`com.rifsxd.ksunext`、`com.sukisu.ultra`、`com.resukisu.resukisu`、`com.dark.ksu.manager`、`com.derq31.kernelsu`、`com.king.kernelsu` |

### 关键共性

- 三个工具都把“提权链”和“KSU late-load”解耦：先拿内核写/root 通道，再部署并 `insmod/late-load` 一个带三星适配的 `kernelsu.ko`（KDP-compatible），最后 `ksud late-load` / soft-reboot 拉起管理器。
- 99491 系 PoC 的 README 明确要求用户自备 “KDP-compatible kernelsu.ko”，原版 ko 不能直接用于 KDP/RKP/DEFEX 内核。
- `postroot.sh` 揭示了版本耦合：ko 必须是带 `do_report_event` 事件 4（services 标志清零）的 32687/S2.2 构建，否则 LSPosed 二次软重启失效 —— 这正是 diabl0w fork（以及基于它的 S2.2）存在的理由之一。

## 2. GhostSam App 结构（UI 参考）

- 模块：`GhostSam/app/app`（Kotlin 2.x、AGP 9.3.2、Compose BOM 2026.08.00、Miuix + Material3）。
- 设计语言：深色底 + 单一青色强调；`ui/theme/Colors.kt` 的 `StatusColors` 以 `(container, content)` 配对管理成功/警告/错误状态；`ui/component/FloatingBottomBar.kt` 是圆角浮岛导航；卡片 20dp 圆角、细描边、无 elevation。
- 业务分层：`data/channel`（Shizuku/ADB/SuDaemon 通道、SELinux 控制、StallGuard）、`data/device`（DeviceMatcher、KernelWindow、SeriesTable、payload 方案）、`data/exploit`（ExploitViewModel、ExploitPack、PayloadScheme、PreflightResolver、RootVerifier）、`data/prefs`（ExploitPrefs、KsudVariant、PayloadProfile）。
- GhostSam 支持的 KSU 变体：`payloads/ksud/ksud`（snothin/KernelSU `kdp-s26`）与 `ksud-next`（snothin/KernelSU-Next `samsung-lateload`）。
- RootMySam 的适配：保留其配色/卡片/浮岛导航/日志观感，但去掉 ADB-无线配对等重型依赖，改为 Shizuku 优先的轻量 Runner（RootMySam 早期 UI 设计只保留 Home/Logs/About 三页，后扩展为首页/日志/设置/主题/系统工具/终端）。

## 3. snothin fork vs diabl0w compat（结论）

| 维度 | diabl0w | snothin `kdp-s26` / Next `samsung-lateload` |
|---|---|---|
| KDP | `compat/kdp.c`，运行时 static key 探测，无 CONFIG 依赖 | `compat/samsung_kdp.c`，CONFIG 开关（`CONFIG_KSU_SAMSUNG_KDP`），worker 内校验 `euid==0` |
| DEFEX | 分支打桩 `task_defex_enforce` 恒返回 0（全局关 DEFEX） | kprobe 仅放行 trusted task / KSU uid0，并 `get_task_creds/set_task_creds` 同步，全局豁免取消 |
| RKP | 自建 arm64 分支打桩（KCFI hash stub、BTI/PAC 处理）改内核 text | 完全改用 kprobe / kretprobe 重定向（selinux_hide、sucompat 的 execve/stat/faccessat），**零 text 写入** |
| 管理器 | 自签 manager，改 `KSU_EXPECTED_SIZE/HASH` 与更新源 | KernelSU `kdp-s26` 钉 uapi=2 配官方 v3.3.0；KernelSU-Next 分支 uapi=4 |

## 4. uapi 7 三星适配路线（本次落地范围）

已落在 `KernelSU-tiann` 分支 `rootmysam-uapi7`（patch：`ksu/patches/kernelsu-uapi7-samsung-compat.patch`）：

1. `compat/samsung_kdp.{c,h}`：RO cred 安装 + `ksu_put_cred`；
2. `compat/samsung_defex.{c,h}`：kprobe 绕过；
3. `init.c`：在 `ksu_init_symbol_resolver()` 之后、`ksu_selinux_inode_init()` 之前初始化 compat，退出时清理；`put_cred(ksu_cred)` → `ksu_put_cred`；
4. 4 处 `commit_creds`（`app_profile.c`×2、`selinux.c`、`selinux_hide.c`）全部走 `ksu_samsung_kdp_commit_creds`；`tp_marker.c` 的 `put_cred` → `ksu_put_cred`；
5. `syscall_hook_manager.c` 使用 tracepoint 传入的 `regs`（A065 修复）。

**已落地（提交 `11501f6`）**：

- `compat/samsung_rkp.{c,h}`：`rkp_started` 运行时探测 + arm64 分支打桩（KCFI hash stub、
  BTI/PAC 处理），`ksu_patch_text` 对指针槽补丁自动转走该路径；
- `selinux_hide.c` 全部原函数调用（context_write/access_write/sel_read_sidtab_hash_stats/
  sel_open_handle_status/setprocattr/inode_setxattr）改为 `callthru_*`，RKP 下走 `ksu_rkp_get_stub()`；
- `ksu_selinux_inode_init()` 失败降级为告警；`sucompat`/syscall hook 复用 RKP 分支打桩。

**待后续处理**：`__nocfi` 与 stub 在三星 CFI/BTI/PAC 下的行为需进一步确认；`sucompat` 若需 kprobe 版
（`SAMSUNG_SUCOMPAT_BYPASS_NR`）可参考 snothin `kdp-s26`；DDK `android15-6.6` 已用于构建补丁 ko（见 `ksu/README.md`）。

## 5. BakaSU 考察

- `Baka-SU/BakaSU`（曾名 ReSukiSU，SukiSU Ultra 延续分支），主线 **uapi 7**，最新 release
  **v1.0.0 · 35341**（2026-12-19），产物 `BakaSU_v1.0.0_35341-{arm64-v8a,universal,...}-release.apk`。
- `kernel/manager/manager_sign.h` 同时内嵌三家管理器指纹（tiann 官方 `0x033b/c371…`、BakaSU
  `0x377/d346…`、KowSU `0x375/484f…`），配合 `CONFIG_KSU_MULTI_MANAGER_SUPPORT` → **官方
  BakaSU 管理器可直接管理打补丁后的 BakaSU 内核**。因此 RootMySam 默认给出“BakaSU 官方管理器可用”，
  **BakaSamSu 分支暂不需要**；只有改动管理器（包名/签名/更新源/主题）时才需要 fork 并重算
  `KSU_EXPECTED_SIZE/HASH`。
- BakaSU 主线无三星适配（无 samsung/kdp/rkp/defex 文件），应用同一补丁即可；需注意 BakaSU 内核
  目录结构与主线略有差异（`kernel/compat` 已存在 apatch/backport 文件，不影响新增文件）。

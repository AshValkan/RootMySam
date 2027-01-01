# RootMySam

> 面向三星 One UI 9 / Android 15+ 的临时 late-load root 工作台（研究用途）
> 作者：**Ash Valkan** · fpsfuxi@icloud.com

RootMySam 把三条漏洞链（**CVE-2026-99491 / CVE-2026-143204 / CVE-2026-143466**）和两种
KernelSU 实现（**weishu 官方 KernelSU v3.3.2 · 32767** / **BakaSU v1.0.0 · 35341**，均 uapi 7）
收进同一个 Material 3 App，界面与交互严格复刻 **GhostSam**（含主题二级页、系统工具/终端页、
浮岛底栏与预测性返回），并可在应用内直接安装随包的官方 KernelSU / BakaSU 管理器 APK。

```
RootMySam/
├── app/                                 Android 应用（Kotlin · Compose Material 3）
│   └── src/main/
│       ├── java/com/ashvalkan/rootmysam/
│       │   ├── AppLang.kt               运行时中英切换（tr(zh,en)）+ GhostSam 16 色强调色表
│       │   ├── MainActivity.kt          主题（主题模式 / Monet / 强调色）+ 状态栏明暗
│       │   ├── RootMySamViewModel.kt    UDF 状态机（设置、子页、管理器、运行）
│       │   ├── data/DeviceInfo.kt       机型/内核/SELinux/管理器探测
│       │   ├── data/SystemTools.kt      GhostSam 系统工具清单（三星隐藏菜单 / 更多工具）
│       │   ├── exploit/ExploitModels.kt 三个 CVE + 两种 KSU 实现
│       │   ├── exploit/ExploitEngine.kt 驱动就绪 → 暂存 → 漏洞链 → ksud late-load
│       │   ├── exploit/ManagerHelper.kt 内置管理器 APK 安装 / 打开管理器
│       │   ├── exploit/ShellChannel.kt  Shizuku / su / 本地 shell 通道
│       │   └── ui/                      theme · component · screen（Home/Logs/Settings/
│       │                                ThemeSettings/SystemTools/Terminal）
│       └── assets/payloads/             漏洞载荷 + 官方/BakaSU 管理器和驱动
├── ksu/
│   ├── README.md                        驱动构建与投放说明（weishu / BakaSU）
│   ├── patches/*.patch                  tiann 主线（uapi 7）+ 三星 KDP/RKP/DEFEX 兼容补丁
│   ├── apply-to-bakasu.sh               把补丁打到 BakaSU v1.0.0 源码
│   └── device/sm9370-s9370zcucdzl4/     目标机符号表（110,978 符号）与 profile
├── exploit/poc99491-sm9370/             CVE-2026-99491 针对 SM-S9370 重导常量的源码与产物
├── tools/{build-apk.sh,fix16k.py}       构建管线（16 KB 页对齐 + 重签）与 ELF 重打包
└── docs/APK_ANALYSIS.md                 三个参考 APK 与 GhostSam 逆向结论
```

## 1. UI / UX（对照 GhostSam）

| 位置 | 内容 |
|---|---|
| 首页 | 大标题 `RootMySam`（滚动收起）· 105dp 状态卡（就绪/执行中/**KernelSU 已启用**/需要管理器/未连接/失败，右侧 130dp 装饰图标，底部 `Shizuku · 已连接` 或 `su · u:r:ksu:s0 · 管理器 vX`）· 设备信息卡（型号/代号/系列/One UI/基带/内核/指纹/ABI）· SELinux 卡（点击 → 确认弹窗 → `setenforce`）· 系统工具卡（`三星隐藏菜单 · Shell · 终端`） |
| 日志 | 实时日志入口卡 + 历史列表（✓/✗、时间、耗时、CVE、KSU 实现），详情页等宽日志按语义着色 |
| 设置 | 主题（主题与语言 → 二级页）· 提权（漏洞链 / KernelSU 实现 / 管理器安装·打开）· 实现详情 · 关于（Ash Valkan · fpsfuxi@icloud.com） |
| 主题与语言（二级页） | 语言（跟随系统/简体中文/English，实时生效）· 颜色风格（跟随系统/浅色/深色）· **Monet 颜色**（动态取色）· **强调色**（16 色，Monet 开启时出现）· **悬浮底栏**开关（悬浮胶囊 ↔ 贴底栏）· **界面缩放**（80%–110% 滑杆） |
| 系统工具（二级页） | 终端（真实交互式 shell：su → Shizuku sh → 本地 sh）· Shell 身份（`id && uname -a`，Snackbar）· 频段选择 · 服务模式 · 预配置菜单 · USB 设置 · IMS 设置 · 秘码解析器 · 侧载菜单；**更多工具**：频段优先级 · 全局隐藏菜单 · 场测模式 · 调试菜单 · 设备管理模式 · 区域模式。逐项 `pm path` / `cmd package resolve-activity` 可用性探测（不可用置灰并加「（当前固件不可用）」） |
| 通用 | 浮岛底栏（64dp 胶囊 + 4dp 内边距 + 56dp 高亮片，指示片滑动动画）· 预测性返回（`PredictiveBackHandler`：对话框/子页/详情/非首页 Tab 逐级返回）· Material 3 组件全量换肤（`Rm` 主题色令牌 + GhostSam `StatusColors` 配对色） |

## 2. 载荷与 KSU 实现

| KSU 实现 | 包/版本 | 管理器 | 驱动载荷 |
|---|---|---|---|
| `weishu`（默认） | me.weishu.kernelsu v3.3.2 · 32767（uapi 7） | 随包 `manager.apk`（官方签名，应用内安装） | 随包官方 `ksud`（内嵌各 KMI 的 kernelsu.ko）+ `kernelsu.ko`（android15-6.6） |
| `bakasu` | com.resukisu.resukisu v1.0.0 · 35341（uapi 7） | 随包 `{kernelsu.ko,ksud,manager.apk}`（三星补丁版 ko，DDK android15-6.6 构建） | BakaSU 官方 APK（内置） |

- 每个实现独占 `/data/local/tmp/rootmysam/ksu/<key>/`；缺少驱动时本次运行**直接中止**，不会回退到别的实现。
- 运行前 `ExploitEngine.stageDriver()` 把该实现的 `ksud` / `kernelsu.ko` 同时暂存为
  `/data/local/tmp/ksud`、`/data/local/tmp/kernelsu.bin`、`/data/local/tmp/ksu_boot.ko`
  ——99491 探针 endgame 会按本次 boot 的 kallsyms 回填 `kernelsu.bin` 后写 `ksu_boot.ko`，
  再 `ksud insmod ksu_boot.ko allow_shell=1`。随后应用再执行 `ksud late-load` 收尾（经 su）。
- 管理器官网/签名冲突：`ManagerHelper` 显式调用系统 `PackageInstallerActivity`；若同包名不同签名
  无法覆盖，对话框会提示先卸载旧管理器。
- 漏洞链：`CVE-2026-99491`（SM-S9370 重导常量的 `s9370_poc`，已实测）·`CVE-2026-143204`
  （`libuar.so` JNI 优先，回退 `pwn_stage`）·`CVE-2026-143466`（`pwn_stage_143466`）。
- 已删除仅适用于 Ghostlock/DirtyFrag 的选项（使用本地 payload、页缓存写入检查、执行参数）。

## 3. 内核驱动：三星 KDP/RKP/DEFEX

目标机 SM-S9370 / `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k` 同时启用
KDP（`prepare_ro_creds` 等）、RKP（`rkp_started`）、DEFEX（`task_defex_enforce`）。
在三星原厂内核上直接加载**未打补丁**的官方/BakaSU ko 会失败或触发内核 panic：

- 实测（2027-01-01，S25 Edge）：weishu 官方 v3.3.2 管理器可由 App 一键安装（v3.3.2 / 32767），
  99491 探针可正常提权到 root cred 并把官方 ko 交给 `ksud insmod`；但官方原版 ko 在该三星内核上
  加载后设备**重启（内核 panic）**——与 RKP/KDP 未适配一致。
- 因此要在这台机器上跑通，需用 `ksu/patches/kernelsu-uapi7-samsung-full.patch`
  （tiann `0225fe2` + 三星兼容层：KDP RO-cred、RKP 分支打桩、DEFEX kprobe、selinux_hide
  callthru）或 `ksu/apply-to-bakasu.sh` 给 BakaSU 打补丁后，用 DDK `android15-6.6` 编译
  `kernelsu.ko`；`weishu` 与 `bakasu` 的补丁版 ko 现均已随包内置（BakaSU 版见
  `assets/payloads/ksu_bakasu_100/`），构建流程保留在 `AshValkan/KernelSU` 与 `AshValkan/BakaSU`。
  构建步骤见 `ksu/README.md`。本机无 DDK/Docker，**未产出补丁版 ko**。

## 4. 目标内核与设备 profile

- 内核 `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k`（2026-12-14 编译，KMI `android15-6.6`），
  boot v4、内核位于 `@0x1000`（39,115,264 B），由 `boot_b.img` 提取。
- `vmlinux-to-elf` 由 kallsyms 重建 110,978 符号的 ELF（`_ref/s25edge/vmlinux_s25edge.elf`）；
  profile 与符号表在 `ksu/device/sm9370-s9370zcucdzl4/`，App 首页自动匹配 `SM-S9370 · 内置包`。
- CVE-2026-99491 相对 S936 目标只有 3 个地址需重导（`SITE_SLIDE_INPUT`、`site_ro`、defex
  features），已改好并在真机跑通（`exploit/poc99491-sm9370/`，`DERIVATION.md` 记录推导）。

## 5. 构建

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="C:/Users/Zeyu/AppData/Local/Android/Sdk"
bash tools/build-apk.sh        # assembleDebug → zipalign -P 16 → apksigner → dist/RootMySam-<ver>-debug.apk
```

16 KB 页：`tools/fix16k.py` 已把 `libuar/libkeeper/libksulaunch/libuarmonitor/libksud_s22/
libandroidx.graphics.path.so` 重打包为 16 KB 段对齐；`zipalign -c -P 16` 全条目通过。

## 6. 真机验证记录（SM-S9370 / One UI 9.0 / 2027-01-01）

- **界面**：首页 / 日志 / 设置 / 主题与语言（语言中英、颜色风格深浅、Monet、16 色强调色、悬浮底栏、
  缩放滑杆）/ 系统工具（可用性探测、Shell 身份、终端执行 `id`/`pwd`）均在真机截图核对。
- **管理器**：卸载旧 samsung-v2.2 管理器后，点首页状态卡 → 弹窗 → 安装，系统安装器完成
  `me.weishu.kernelsu v3.3.2 (32767)` 安装；设置页随即显示「已安装 v3.3.2」。
- **漏洞链**：CVE-2026-99491 探针可完成 root cred 获取（`uid=0`、`u:r:ksu:s0`，刷新 SELinux
  Permissive）；使用 diabl0w 旧版 ko 时整条链可 su；换用 weishu 官方 ko 后 `ksud insmod` 触发内核
  panic（设备重启），与 RKP/KDP 未适配一致。
- 设备重启后 Shizuku 需重启：应用请求权限时会拉起 Shizuku 自带启动器（无线调试端口方式）恢复连接。

- **2027-01-01 21:45 关键进展 — 补丁版 uapi 7 ko 真机成功**：
  - 通过 GitHub Actions（fork `AshValkan/KernelSU`，`rootmysam-uapi7`，工作流 `build-samsung.yml` 调 `ddk-lkm.yml`，KMI `android15-6.6`）编出 `android15-6.6_kernelsu.ko`
    （424,712 B，sha256 `ba0215ff…2e8b82e5`，vermagic `6.6.127-4k-g46a034eca005-dirty`），已内置进 `payloads/ksu_official_v332/kernelsu.ko`（APK 0.3.1）。
  - 修复两处构建问题：① LKM 无 KSU Kconfig → `CONFIG_ARM64` 时强制定义 `CONFIG_KSU_SAMSUNG_KDP/DEFEX`，KDP 加 `kdp_available` 运行时回退；② `selinux_hide.c` 的 `callthru_inode_setxattr` 声明前置。
  - 真机（SM-S9370，6.6.127-android15-8-pf6bcb69-…S9370ZCUCDZL4-4k）：**CVE-2026-99491 + weishu v3.3.2 uapi 7 补丁 ko** 提权成功，`kernelsu 217088 1 - Live`，`su -c id` = `uid=0(root) context=u:r:ksu:s0`，SELinux 保持 Enforcing，未 panic。
    dmesg 依次出现 `Samsung KDP task-scoped credential and native PGD path enabled`、`Samsung DEFEX credential synchronization and KSU-task bypass enabled`、`Samsung RKP detected`。
  - 官方 KernelSU 管理器 v3.3.2 显示「工作中 [越狱模式] / 版本 32792-7 / LKM / 强制 SELinux」；本 App 首页显示「KernelSU 已启用 · su · u:r:ksu:s0 · 管理器 v3.3.2」。
  - 产物副本：`ksu/build/android15-6.6_kernelsu.ko`。
- **BakaSU v1.0.0 补丁版 ko 构建并真机验证通过（同一晚）**：
  - fork `AshValkan/BakaSU`，新增 `kernel/compat/samsung_{kdp,defex,rkp}.*`、`build-samsung.yml`（DDK android15-6.6 / arm64），
    Kbuild 增加 `CONFIG_ARM64` 时强制 `KSU_SAMSUNG_KDP/DEFEX`，`selinux_hide_auto.c` 改用 `ksu_samsung_callthru()` 走 stub、
    `commit_creds`→`ksu_samsung_kdp_commit_creds`；syscall hook 采用 tracepoint 的 `regs`。
  - 构建产物 `ksu/build/bakasu/android15-6.6_kernelsu.ko`（474,408 B，sha256 `df215e9d…a187ff2`，vermagic `6.6.127-4k-g46a034eca005-dirty`）；
    `ksud` 取自 BakaSU 管理器内 `lib/arm64-v8a/libksud.so`。
  - 真机（重启后重新用 99491 探针以 shell 身份运行）：`kernelsu 241664 0 - Live`，`su -c id` = `uid=0 … u:r:ksu:s0`，
    SELinux Enforcing；dmesg 显示 KDP/DEFEX/RKP 三项启用，BakaSU 内核版本 `35368 v1.0.0-182631f2@BakaSU`；
    BakaSU 内核识别管理器 `com.resukisu.resukisu`（is_manager: 1、Crowning manager，signature_index=0）与 `me.weishu.kernelsu`。
  - 远端仓库：`https://github.com/AshValkan/RootMySam`（AGPL-3.0）、`AshValkan/KernelSU`（`rootmysam-uapi7`）、`AshValkan/BakaSU`（`main`）。
## 7. 已知限制

- 三星内核必须用补丁版 ko（见上）；官方原版 / 未打补丁的 BakaSU ko 不可用（实测 panic）。
- 143204 / 143466 载荷来自其他机型实验版（`libuar.so` 面向 SM-S9380 6.6.127），在 S25 Edge
  上未确认可提权；99491 已实测可提权到 root cred。
- 仅研究用途；临时 root，重启失效。测试中失败的运行可能让 SELinux 停留 Permissive，重启恢复。

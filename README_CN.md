# RootMySam

<img src="docs/logo.png" width="128" alt="RootMySam logo">

> 面向三星 One UI 9 / Android 15+ 的临时 late-load root 工作台（研究用途） · [English](README.md)
>
> A multi exploit tool for ksu late-load on Galaxy S25 Edge running OneUI 9.0.

RootMySam 把三条漏洞链（**CVE-2026-99491 / CVE-2026-143204 / CVE-2026-143466**）和两种
KernelSU 实现（**weishu 官方 KernelSU v3.3.2 · 32767** / **BakaSU v1.0.0 · 35341**，均为 uapi 7）
收进同一个 Material 3 App；界面参考 **GhostSam**（主题二级页、系统工具 / 终端页、底部导航与预测性返回），
管理器 APK 不再随应用分发：点击安装并在二次确认后跳转浏览器打开对应管理器的 GitHub Releases 页面下载。

```
RootMySam/
├── app/                                 Android 应用（Kotlin · Compose Material 3）
│   └── src/main/
│       ├── java/com/ashvalkan/rootmysam/
│       │   ├── AppLang.kt               运行时中英切换（tr(zh,en)）+ 强调色表
│       │   ├── MainActivity.kt          主题（主题模式 / Monet / 强调色）+ 状态栏明暗
│       │   ├── RootMySamViewModel.kt    UDF 状态机（设置、子页、管理器、运行）
│       │   ├── data/DeviceInfo.kt       机型/内核/SELinux/管理器探测
│       │   ├── data/SystemTools.kt      系统工具清单（三星隐藏菜单 / 更多工具）
│       │   ├── exploit/ExploitModels.kt 三个 CVE + 两种 KSU 实现
│       │   ├── exploit/ExploitEngine.kt 驱动就绪 → 暂存 → 漏洞链 → ksud late-load
│       │   ├── exploit/ManagerHelper.kt 打开管理器 / 跳转 GitHub Releases 下载页
│       │   ├── exploit/ShellChannel.kt  Shizuku / su / 本地 shell 通道
│       │   └── ui/                      theme · component · screen（Home/Logs/Settings/
│       │                                ThemeSettings/SystemTools/Terminal）
│       └── assets/payloads/             漏洞载荷 + KernelSU / BakaSU 驱动（不含管理器 APK）
├── ksu/
│   ├── README.md                        驱动格式、构建与投放说明（weishu / BakaSU）
│   ├── patches/*.patch                  tiann 主线（uapi 7）+ 三星 KDP/RKP/DEFEX 兼容补丁
│   ├── apply-to-bakasu.sh               把补丁打到 BakaSU v1.0.0 源码的辅助脚本
│   └── device/sm9370-s9370zcucdzl4/     目标机符号表（110,978 符号）与 profile
├── exploit/poc99491-sm9370/             CVE-2026-99491 针对 SM-S9370 重导常量的源码与产物
├── tools/{build-apk.sh,fix16k.py}       APK 构建管线（16 KB 页对齐 + 签名）与 ELF 重打包
└── docs/{APK_ANALYSIS.md,logo.png}       参考 APK / GhostSam 结构分析与项目 logo
```

## 1. 载荷与 KSU 实现

| 实现 | 包 / 版本 | 管理器 | 驱动载荷 |
|---|---|---|---|
| `weishu`（默认） | me.weishu.kernelsu v3.3.2 · 32767（uapi 7） | 不内置；确认对话框后跳转浏览器打开 `tiann/KernelSU` GitHub Releases | 随包 `ksud`（内嵌各 KMI 的 kernelsu.ko）+ `kernelsu.ko`（android15-6.6，含三星兼容层） |
| `bakasu` | com.resukisu.resukisu v1.0.0 · 35341（uapi 7） | 不内置；确认对话框后跳转浏览器打开 `Baka-SU/BakaSU` GitHub Releases | 随包 `kernelsu.ko`（android15-6.6，含三星兼容层）+ `ksud`（取自 BakaSU 管理器 APK） |

- 每个实现独占 `/data/local/tmp/rootmysam/ksu/<key>/`；缺少驱动时本次运行**直接中止**，不会回退到别的实现。
- 运行前 `ExploitEngine.stageDriver()` 把该实现的 `ksud` / `kernelsu.ko` 同时暂存为
  `/data/local/tmp/ksud`、`/data/local/tmp/kernelsu.bin`、`/data/local/tmp/ksu_boot.ko`
  ——99491 探针 endgame 会按本次 boot 的 kallsyms 回填 `kernelsu.bin` 后写 `ksu_boot.ko`，
  再 `ksud insmod ksu_boot.ko allow_shell=1`。随后应用再执行 `ksud late-load` 收尾（经 su）。
- 管理器：`ManagerHelper` 显式调用系统 `PackageInstallerActivity`；同包名不同签名无法覆盖时，
  对话框会提示先卸载旧管理器。
- 漏洞链：`CVE-2026-99491`（SM-S9370 重导常量的 `s9370_poc`）·`CVE-2026-143204`
  （`libuar.so` JNI 优先，回退 `pwn_stage`）·`CVE-2026-143466`（`pwn_stage_143466`）。

## 2. 内核驱动：三星 KDP/RKP/DEFEX

目标机 SM-S9370 / `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k` 同时启用
KDP（`prepare_ro_creds` 等）、RKP（`rkp_started`）、DEFEX（`task_defex_enforce`）。
未打补丁的官方 / BakaSU ko 缺少对应适配，在此类内核上无法正常工作（可能触发内核 panic）。
兼容层实现位于 `compat/samsung_kdp.*`、`compat/samsung_defex.*`、`compat/samsung_rkp.*`：

- **KDP**：cred 为只读对象。通过 `prepare_ro_creds(KDP_COPY_CREDS)` 生成只读 cred，
  `rcu_assign_pointer` 同时替换 `cred`/`real_cred`，再 `kdp_assign_pgd()` 重建页表；
  配套 `ksu_put_cred()` 走 `kdp_usecount_dec_and_test()`。
- **RKP**：拦截对内核 text / 只读指针槽的写入。`ksu_patch_text()` 在 RKP 开启且补丁长度为指针时
  改为 arm64 指令级分支打桩：跳过函数入口的 BTI/PAC 前导，在 `fn+preamble` 写 `B 新函数`，
  并在执行页放置 16 字节 stub（KCFI hash、landing pad、被替换指令、回跳），支持回滚；
  `selinux_hide` 的回调调用改走 `ksu_rkp_get_stub()` 返回的 stub，避免重新进入被钩住的函数入口。
- **DEFEX**：以 kprobe 挂 `task_defex_enforce`，仅放行 KSU 受信任务与 uid 0 的 KSU 域任务，
  并同步 `get_task_creds` / `set_task_creds`；不改写内核 text。
- `syscall_hook_manager.c` 使用 tracepoint 回调传入的 `regs`（A065 修复）。

补丁与来源：

- 补丁：`ksu/patches/kernelsu-uapi7-samsung-full.patch`（tiann `0225fe2` 基线）及 `…-compat.patch`、`…-rkp.patch`；
- KernelSU：`https://github.com/AshValkan/KernelSU`（分支 `rootmysam-uapi7`）；
- BakaSU：`https://github.com/AshValkan/BakaSU`（`main`，包含 `kernel/compat/samsung_*` 与 `build-samsung.yml`）；
- 两个实现的补丁版 `kernelsu.ko` 均已随包内置（见上表），构建步骤见 `ksu/README.md`。

## 3. 目标内核与设备 profile

- 内核 `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k`（2026-12-14 编译，KMI `android15-6.6`），
  boot v4、内核位于 `@0x1000`（39,115,264 B），由 `boot_b.img` 提取。
- 使用 `vmlinux-to-elf` 由镜像内 kallsyms 重建 110,978 个符号；profile 与符号表在
  `ksu/device/sm9370-s9370zcucdzl4/`，App 首页自动匹配 `SM-S9370 · 内置包`。
- CVE-2026-99491 相对 S936 目标只有 3 个地址需按该镜像重建的 ELF 重导（`SITE_SLIDE_INPUT`、`site_ro`、
  defex features），源码与推导记录在 `exploit/poc99491-sm9370/`（`DERIVATION.md`）。

## 4. 已知限制

- 三星内核必须使用带 KDP/RKP/DEFEX 兼容层的 ko；官方原版 ko 与未打补丁的 BakaSU ko 不适用。
- 143204 / 143466 载荷来自其他机型构建（`libuar.so` 面向 SM-S9380 6.6.127），尚未针对
  SM-S9370 适配；99491 使用按 SM-S9370 重导常量的 `s9370_poc`。
- 仅研究用途；临时 root，重启失效。运行失败可能使 SELinux 停留 Permissive，重启恢复。

## 5. 许可

项目以 **AGPL-3.0** 发布，全文见 `LICENSE`；随包第三方二进制与组件的许可见 `NOTICE`
及各上游仓库（KernelSU、BakaSU、GhostSam、Shizuku 等）。

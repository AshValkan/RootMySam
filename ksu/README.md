# RootMySam · KernelSU 驱动构建与投放

RootMySam 的每个 **KernelSU 实现**（设置 → 提权 → KernelSU 实现）都有独立的载荷目录：

```
/data/local/tmp/rootmysam/ksu/<flavor-key>/
├── ksud            # 该实现的 userspace CLI（必须可执行）
└── kernelsu.ko     # 该实现的内核模块（三星 S2.2 旧命名 kernelsu.bin 也识别）
```

选中某个实现后，App 会在 **运行漏洞链之前** 把它的 `ksud` / `kernelsu.ko` 额外暂存到
`/data/local/tmp/ksud`、`/data/local/tmp/ksu_boot.ko`（CVE-2026-99491 探针 root 时执行的
`ksud insmod /data/local/tmp/ksu_boot.ko allow_shell=1` 就读这两个固定路径）。
驱动缺失时本次运行会**直接中止并报错**，绝不会回退到别的实现。

| flavor-key | 实现 | 载荷 | 管理器 |
|---|---|---|---|
| `weishu` | KernelSU（weishu 官方）v3.3.2 · 32767（uapi 7） | 内置：`assets/payloads/ksu_official_v332/{ksud,kernelsu.ko,manager.apk}`；三星补丁版 ko 可覆盖投放 | 官方 v3.3.2 APK（内置） |
| `bakasu` | BakaSU v1.0.0 · 35341（uapi 7） | 需自行编译投放（`/data/local/tmp/rootmysam/ksu/bakasu/`） | BakaSU APK（内置） |

> `weishu` 的 `ksud` 内嵌了各 KMI 的 `kernelsu.ko`（`ksud late-load` 从内嵌资产取
> `android15-6.6_kernelsu.ko`）；随包的 `kernelsu.ko` 是同一份 `lkm-aarch64-android15-6.6_kernelsu.ko`，
> 供探针 `insmod` 路径使用。

## 1. weishu 官方 KernelSU 的三星补丁 ko（uapi 7）

源码：`C:\Users\Zeyu\LocalRepo\KernelSU-tiann` 的 `rootmysam-uapi7` 分支（tiann `0225fe2` + 两个提交），
等价补丁：`ksu/patches/kernelsu-uapi7-samsung-full.patch`。

### A. Docker / DDK（与 KernelSU 官方 CI 一致）

```bash
# 1) 拉取 DDK 镜像（KMI = android15-6.6）
docker run -it --privileged --rm \
  -v "$PWD/KernelSU-tiann:/src" -w /src/kernel \
  ghcr.io/ylarod/ddk-min:android15-6.6-20261202 bash

# 2) 镜像内构建（对照 .github/workflows/ddk-lkm.yml）
CONFIG_KSU=m CC=clang make
ls -l kernelsu.ko
```

默认 `KSU_EXPECTED_SIZE/HASH` 保持 tiann 官方管理器签名，因此产出的 ko 可直接配官方
v3.3.2 管理器 APK；若你重签了管理器，需要按新签名重算这两个值再编译。

### B. 没有 Docker：用 GitHub Actions 产

把 `rootmysam-uapi7` 推到自己的 fork，跑仓库里的 `Build KernelSU Kernel Module (ddk-lkm)`
工作流（`kmi=android15-6.6`），下载 artifact `aarch64-android15-6.6-lkm` 里的 `kernelsu.ko`。

### C. 投放

```bash
adb push kernelsu.ko /data/local/tmp/rootmysam/ksu/weishu/kernelsu.ko
adb push ksud        /data/local/tmp/rootmysam/ksu/weishu/ksud
adb shell chmod 755 /data/local/tmp/rootmysam/ksu/weishu/ksud
```

`ksud` 直接取官方 v3.3.2 的 `ksud-aarch64-linux-android`（App 每次都会用
`assets/payloads/ksu_official_v332/ksud` 覆盖到该目录以外的暂存路径，本地目录里保留一份即可）。

## 2. BakaSU v1.0.0 · 35341（uapi 7）

BakaSU 官方 Release 只发布管理器 APK（已内置于 `assets/payloads/ksu_bakasu_100/manager.apk`），
没有提供预编译 `kernelsu.ko`。构建：

```bash
git clone https://github.com/Baka-SU/BakaSU /path/to/BakaSU
bash ksu/apply-to-bakasu.sh /path/to/BakaSU        # 打 RootMySam 三星补丁（3way）
# 之后按 BakaSU 的 ddk-lkm 工作流（KMI android15-6.6）编 kernelsu.ko + ksud
adb push kernelsu.ko /data/local/tmp/rootmysam/ksu/bakasu/kernelsu.ko
adb push ksud        /data/local/tmp/rootmysam/ksu/bakasu/ksud
```

BakaSU 内核的 `kernel/manager/manager_sign.h` 同时接受 BakaSU / tiann 官方 / KowSU 管理器指纹，
所以管理器既可以用内置的 BakaSU APK（`com.resukisu.resukisu`），也可以用官方 KernelSU APK，
无需另建 BakaSamSu 分支。

## 3. 设备 profile

`device/sm9370-s9370zcucdzl4/` 是目标机（SM-S9370 / S9370ZCUCDZL4 / 6.6.127-android15-8）的符号表与
偏移：110,978 个符号来自 `boot_b.img` 内 kallsyms，`profile.json` 记录 KDP/RKP/DEFEX 符号与
CVE-2026-99491 重导常量。

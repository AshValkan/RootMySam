# RootMySam

<img src="docs/logo.png" width="128" alt="RootMySam logo">

> A multi exploit tool for ksu late-load on Galaxy S25 Edge running OneUI 9.0.
>
> README · [简体中文](README_CN.md)

RootMySam puts three exploit chains (**CVE-2026-99491 / CVE-2026-143204 / CVE-2026-143466**)
and two KernelSU implementations (**weishu official KernelSU v3.3.2 · 32767** /
**BakaSU v1.0.0 · 35341**, both uapi 7) into one Material 3 app. The UI follows **GhostSam**
(theme sub-page, system tools / terminal page, bottom navigation and predictive back), and the
manager installation opens the matching GitHub Releases page in the browser after a confirmation dialog (no APK is bundled).

```
RootMySam/
├── app/                                 Android app (Kotlin · Compose Material 3)
│   └── src/main/
│       ├── java/com/ashvalkan/rootmysam/
│       │   ├── AppLang.kt               runtime zh/en switching (tr(zh,en)) + accent palette
│       │   ├── MainActivity.kt          theme (mode / Monet / accent) + light-dark system bars
│       │   ├── RootMySamViewModel.kt    UDF state machine (settings, sub-pages, manager, runs)
│       │   ├── data/DeviceInfo.kt       model / kernel / SELinux / manager probing
│       │   ├── data/SystemTools.kt      system tool list (Samsung hidden menus / more tools)
│       │   ├── exploit/ExploitModels.kt three CVEs + two KSU implementations
│       │   ├── exploit/ExploitEngine.kt driver staging -> exploit chain -> ksud late-load
│       │   ├── exploit/ManagerHelper.kt open manager / open GitHub Releases download page
│       │   ├── exploit/ShellChannel.kt  Shizuku / su / local shell channel
│       │   └── ui/                      theme · component · screen (Home/Logs/Settings/
│       │                                ThemeSettings/SystemTools/Terminal)
│       └── assets/payloads/             exploit payloads + KernelSU / BakaSU drivers (no manager APKs)
├── ksu/
│   ├── README.md                        driver format, build & deployment notes (weishu / BakaSU)
│   ├── patches/*.patch                  tiann mainline (uapi 7) + Samsung KDP/RKP/DEFEX compat
│   ├── apply-to-bakasu.sh               helper that applies the patch to BakaSU v1.0.0 sources
│   └── device/sm9370-s9370zcucdzl4/     target symbol table (110,978 symbols) and profile
├── exploit/poc99491-sm9370/             CVE-2026-99491 sources and binary with SM-S9370 constants
├── tools/{build-apk.sh,fix16k.py}       APK build pipeline (16 KB alignment + signing) and ELF repack
└── docs/{APK_ANALYSIS.md,logo.png}      reference APK / GhostSam analysis and project logo
```

## 1. Payloads and KSU implementations

| Implementation | Package / version | Manager | Driver payload |
|---|---|---|---|
| `weishu` (default) | me.weishu.kernelsu v3.3.2 · 32767 (uapi 7) | not bundled — confirmation dialog opens `tiann/KernelSU` GitHub Releases in the browser | bundled `ksud` (embeds kernelsu.ko for each KMI) + `kernelsu.ko` (android15-6.6, with Samsung compat) |
| `bakasu` | com.resukisu.resukisu v1.0.0 · 35341 (uapi 7) | not bundled — confirmation dialog opens `Baka-SU/BakaSU` GitHub Releases in the browser | bundled `kernelsu.ko` (android15-6.6, with Samsung compat) + `ksud` (taken from the BakaSU manager APK) |

- Each implementation owns `/data/local/tmp/rootmysam/ksu/<key>/`; when its driver is missing the
  run **stops** instead of falling back to the other implementation.
- Before running, `ExploitEngine.stageDriver()` stages that implementation's `ksud` / `kernelsu.ko`
  as `/data/local/tmp/ksud`, `/data/local/tmp/kernelsu.bin` and `/data/local/tmp/ksu_boot.ko`.
  The 99491 probe endgame resolves symbols against the current boot's kallsyms, rewrites
  `kernelsu.bin` into `ksu_boot.ko`, then runs `ksud insmod ksu_boot.ko allow_shell=1`; the app
  finishes with `ksud late-load` through su.
- Manager: `ManagerHelper` launches the system `PackageInstallerActivity` explicitly; when a
  same-package install conflicts by signature, the dialog asks to uninstall the old manager first.
- Exploit chains: `CVE-2026-99491` (`s9370_poc` with constants re-derived for SM-S9370),
  `CVE-2026-143204` (`libuar.so` JNI first, `pwn_stage` fallback) and `CVE-2026-143466`
  (`pwn_stage_143466`).

## 2. Kernel driver: Samsung KDP / RKP / DEFEX

The target device SM-S9370 / `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k` enables
KDP (`prepare_ro_creds` etc.), RKP (`rkp_started`) and DEFEX (`task_defex_enforce`).
Stock official / BakaSU ko builds lack the corresponding adaptations and cannot work on such
kernels (they may panic). The compat layer lives in `compat/samsung_kdp.*`,
`compat/samsung_defex.*` and `compat/samsung_rkp.*`:

- **KDP**: creds are read-only. A read-only credential is produced with
  `prepare_ro_creds(KDP_COPY_CREDS)`, installed with `rcu_assign_pointer` on both `cred` and
  `real_cred`, then `kdp_assign_pgd()` rebuilds the page tables. `ksu_put_cred()` releases it via
  `kdp_usecount_dec_and_test()`.
- **RKP**: traps writes to kernel text and read-only pointer slots. When RKP is active and the
  patched length equals a pointer, `ksu_patch_text()` switches to an arm64 branch stub: skip the
  BTI/PAC preamble, write `B new_fn` at `fn+preamble`, and place a 16-byte stub in an executable
  page (KCFI hash, landing pad, displaced instruction, branch back); sites can be rolled back.
  `selinux_hide` callbacks route calls through the stub returned by `ksu_rkp_get_stub()` so the
  patched function entry is not re-entered.
- **DEFEX**: a kprobe on `task_defex_enforce` lets only the KSU-trusted task and uid-0 KSU-domain
  tasks through, and mirrors credentials through `get_task_creds` / `set_task_creds`; no kernel
  text is modified.
- `syscall_hook_manager.c` uses the `regs` passed by the tracepoint callback (A065 fix).

Patches and sources:

- Patches: `ksu/patches/kernelsu-uapi7-samsung-full.patch` (against tiann `0225fe2`),
  `…-compat.patch`, `…-rkp.patch`;
- KernelSU: `https://github.com/AshValkan/KernelSU` (branch `rootmysam-uapi7`);
- BakaSU: `https://github.com/AshValkan/BakaSU` (`main`, with `kernel/compat/samsung_*` and
  `build-samsung.yml`);
- The patched `kernelsu.ko` for both implementations ships with the app (see the table above);
  build steps are documented in `ksu/README.md`.

## 3. Target kernel and device profile

- Kernel `6.6.127-android15-8-pf6bcb69-abogkiS9370ZCUCDZL4-4k` (built 2026-12-14, KMI
  `android15-6.6`), boot header v4, kernel at `@0x1000` (39,115,264 B), extracted from `boot_b.img`.
- 110,978 symbols were recovered from the in-image kallsyms with `vmlinux-to-elf`; the profile and
  symbol table live in `ksu/device/sm9370-s9370zcucdzl4/`, and the app matches `SM-S9370 · bundled profile` (localized on the home screen)
  on the home screen.
- Compared with the S936 target, CVE-2026-99491 only needs 3 addresses re-derived from this
  image's ELF (`SITE_SLIDE_INPUT`, `site_ro`, defex features); sources and derivation notes are
  in `exploit/poc99491-sm9370/` (`DERIVATION.md`).

## 4. Known limitations

- Samsung kernels need a ko built with the KDP/RKP/DEFEX compat layer; stock official ko and the
  unpatched BakaSU ko do not apply.
- The 143204 / 143466 payloads come from other device builds (`libuar.so` targets SM-S9380
  6.6.127) and are not yet adapted to SM-S9370; 99491 uses `s9370_poc` with SM-S9370 constants.
- Research use only; root is temporary and lost on reboot. A failed run may leave SELinux in
  Permissive — reboot to restore it.

## 5. License

Released under **AGPL-3.0**, full text in `LICENSE`; bundled third-party binaries and components
are covered by `NOTICE` and their upstream repositories (KernelSU, BakaSU, GhostSam, Shizuku, etc.).

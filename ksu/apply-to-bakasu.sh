#!/usr/bin/env bash
# Apply RootMySam's Samsung compatibility patch onto BakaSU v1.0.0 (35341).
# Usage: ./apply-to-bakasu.sh /path/to/BakaSU
set -euo pipefail
TARGET="${1:?usage: $0 /path/to/BakaSU}"
HERE="$(cd "$(dirname "$0")" && pwd)"
PATCH="$HERE/patches/kernelsu-uapi7-samsung-compat.patch"

if [ ! -d "$TARGET/kernel/compat" ]; then
  echo "!! $TARGET does not look like a BakaSU/KernelSU kernel tree" >&2
  exit 1
fi
if [ -f "$TARGET/kernel/compat/samsung_kdp.c" ]; then
  echo "?? samsung_kdp.c already present; aborting" >&2
  exit 1
fi

cd "$TARGET"
git apply --3way --stat "$PATCH" || true
git apply --3way "$PATCH" || {
  echo
  echo "Patch did not apply cleanly. Resolve conflicts, typically in:"
  echo "  kernel/core/init.c        (init/exit ordering, BakaSU adds its own hooks)"
  echo "  kernel/policy/app_profile.c"
  echo "  kernel/selinux/selinux.c"
  echo "  kernel/feature/selinux_hide.c"
  echo "  kernel/hook/tp_marker.c"
  echo "All new files (kernel/compat/samsung_*) can be copied verbatim."
  exit 2
}

echo "OK: patch applied."
echo "Next: enable CONFIG_KSU_SAMSUNG_KDP=y and CONFIG_KSU_SAMSUNG_DEFEX=y in your"
echo "kernel defconfig (or Kbuild), then build the LKM for the target KMI:"
echo "  make -C \$KDIR M=\$(pwd)/kernel modules CONFIG_KSU=m \\"
echo "       CONFIG_KSU_SAMSUNG_KDP=y CONFIG_KSU_SAMSUNG_DEFEX=y"
echo
echo "Manager: the official BakaSU v1.0.0 (35341) APK works as-is, because"
echo "kernel/manager/manager_sign.h already accepts the BakaSU signature fingerprint"
echo "(and tiann/KowSU ones). No BakaSamSu manager fork is required unless you"
echo "change the manager package/signing key."

#!/bin/sh
# Builds target/PhonePaste-Setup.exe, the Windows installer. Windows does not
# know who made it; scripts/release/sign-windows.sh signs it for our own updates.
#
#     build-windows-installer.sh 1.2.3    # on Windows, in Git's shell, with Inno Setup 6
set -eu

version=$1
export PHONEPASTE_VERSION="$version"
# Without it the app needs a Microsoft library that not every computer has.
export RUSTFLAGS="-C target-feature=+crt-static"

cargo build --release --locked

# Git's shell would take an option that starts with a slash for a path.
MSYS2_ARG_CONV_EXCL='*' "${ISCC:-/c/Program Files (x86)/Inno Setup 6/ISCC.exe}" \
    /Q "/DVersion=$version" 'packaging\windows\PhonePaste.iss'
echo "Built target/PhonePaste-Setup.exe"

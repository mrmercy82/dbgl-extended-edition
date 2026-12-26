#!/bin/sh
# alpha 59: signs the SHA256SUMS.txt of a release, so that the one-click update can tell that it is from the maintainer.
#
#   sh tools/sign-release.sh <folder with the files of the release> [key]
#
# In the folder: the files of the workflow "Release packages" (artifact release-packages). The key is the private one, by
# default ~/.ssh/dbgl-release; its .pub is a line in src/resources/release-keys.txt. It never leaves this computer: it is not
# in the repository, not on GitHub, and nobody else needs it. Made once with
#
#   ssh-keygen -t ed25519 -f ~/.ssh/dbgl-release -C dbgl-release
#
# Result: SHA256SUMS.txt.sig, attached to the release next to SHA256SUMS.txt.
set -eu
dir=${1:?"which folder? sh tools/sign-release.sh <folder> [key]"}
key=${2:-$HOME/.ssh/dbgl-release}
keys=$(cd "$(dirname "$0")/.." && pwd)/src/resources/release-keys.txt
[ -f "$key" ] && [ -f "$key.pub" ] || { echo "no key: $key and $key.pub"; exit 1; }
public=$(cut -d' ' -f1,2 "$key.pub")
grep -qF "$public" "$keys" || { echo "the key is not in $keys - DBGL would refuse the signature. Its line:"; cat "$key.pub"; exit 1; }
cd "$dir"
echo "Are the files the ones in SHA256SUMS.txt?"
sha256sum --strict -c SHA256SUMS.txt
rm -f SHA256SUMS.txt.sig
ssh-keygen -Y sign -n dbgl-release -f "$key" SHA256SUMS.txt
ssh-keygen -Y check-novalidate -n dbgl-release -s SHA256SUMS.txt.sig < SHA256SUMS.txt
echo "Attach to the release: SHA256SUMS.txt.sig (with the unchanged SHA256SUMS.txt)"

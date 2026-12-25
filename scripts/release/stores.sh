#!/bin/sh
# Says which stores a version goes to, as the outputs of a workflow step: the
# ones it has a What's New text for. A release that changes nothing on the
# phone has none, and asks nobody for a review.
#
#     stores.sh 1.2.3
set -eu

version=$1

# store, the text, and how many characters the store allows
look() {
    if [ ! -f "$2" ]; then
        echo "::notice::$version does not go to $1: there is no $2" >&2
        return 1
    fi
    length=$(python3 -c 'import sys; print(len(open(sys.argv[1], encoding="utf-8").read().strip()))' "$2")
    if [ "$length" -eq 0 ] || [ "$length" -gt "$3" ]; then
        echo "::error::$2 has $length characters; $1 takes 1 to $3" >&2
        exit 1
    fi
}

if look "Google Play" "android/play/whats-new/$version.txt" 500; then echo "play=true"; fi
if look "the App Store" "ios/appstore/whats-new/$version.txt" 4000; then echo "app-store=true"; fi

#!/bin/sh
# SPDX-License-Identifier: MIT
set -u
HERE=$(CDPATH= cd -P "$(dirname "$0")" && pwd -P) || exit 1
case "${MSYSTEM:-}" in
    MINGW*|MSYS*) py=python ;;
    *) py=python3 ;;
esac
if ! command -v "$py" >/dev/null 2>&1; then
    printf '%s\n' "Get Python 3.9 or later at https://www.python.org/downloads/"
    result=1
else
    "$py" -I -B -X utf8 -u "$HERE/get_suishen.py" --menu
    result=$?
fi
if [ -t 0 ]; then
    printf '%s' "按回车退出 / Press Enter to close  "
    read -r ignored
fi
exit "$result"

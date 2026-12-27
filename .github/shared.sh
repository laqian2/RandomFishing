#!/usr/bin/env bash
# 四個插件共用的程式在 src/main/java/me/qian2/shared，以 RandomEvents 那份為準。
# The code shared by all four plugins lives in src/main/java/me/qian2/shared. RandomEvents holds the master copy.
#   bash .github/shared.sh         拿最新的來換上｜take the newest
#   bash .github/shared.sh check   只看有沒有一樣，GitHub 會自動跑｜only compare, run by GitHub
set -euo pipefail
cd "$(dirname "$0")/../src/main/java/me/qian2/shared"
from=${SHARED_FROM:-https://raw.githubusercontent.com/laqian2/RandomEvents/main/src/main/java/me/qian2/shared}
bad=0
for f in *.java; do
  new=$(curl -fsSL --retry 8 --retry-delay 5 --retry-all-errors "$from/$f")
  if [ "$new" = "$(cat "$f")" ]; then continue; fi
  if [ "${1:-}" = check ]; then echo "::error::$f 跟共用的那份不一樣，先跑 bash .github/shared.sh｜$f differs from the shared copy"; bad=1
  else printf '%s\n' "$new" > "$f"; echo "$f"; fi
done
exit $bad

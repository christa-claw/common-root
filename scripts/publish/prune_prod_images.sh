#!/usr/bin/env bash
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
set -euo pipefail
#
# prune_prod_images.sh — after an app deploy, remove the app images prod no
# longer needs, so releases stop filling its disk. Run from the Mac:
#
#   scripts/publish/prune_prod_images.sh            # remove, then report disk
#   scripts/publish/prune_prod_images.sh --dry-run  # only say what it would do
#
# WHY: every release pulls a ~1.2 GB app image and nothing removed the old ones.
# On 2026-12-07 prod's 81 GB disk reached 100% (25 old app images, ~30 GB) during
# the 1.2.7 deploy, with MySQL and BaseX on the same disk.
#
# KEEPS: the release in /opt/common-root/.env (APP_TAG), the release before it
# (the rollback), any release NEWER than APP_TAG (a rolled-back deploy keeps the
# one it rolled back from), and every image a container uses.
# REMOVES: older app releases, and dangling (untagged, unused) images, such as a
# BaseX image replaced by a newer :latest.
# NEVER TOUCHES volumes: the dangling ones include old BaseX data volumes and the
# named reindex-state volume, which are a separate decision.
# Rollback to a removed release still works: it is a pull from GHCR, not a rebuild.

DRY=0
[ "${1:-}" = "--dry-run" ] && DRY=1

ssh -o ConnectTimeout=15 -i ~/.ssh/commonroot_deploy root@172.236.205.46 DRY="$DRY" bash -s <<'REMOTE'
set -euo pipefail
REPO=ghcr.io/christa-claw/religious-texts/app
cur=$(grep '^APP_TAG=' /opt/common-root/.env | cut -d= -f2)
case "$cur" in
  [0-9]*.[0-9]*.[0-9]*) ;;
  *) echo "REFUSING: APP_TAG='$cur' is not a release version"; exit 1 ;;
esac

# Releases older than APP_TAG, oldest first; the last of them is the rollback.
older=$(docker images --format '{{.Tag}}' "$REPO" | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' \
        | { cat; echo "$cur"; } | sort -uV | sed "/^${cur//./\\.}\$/,\$d")
rollback=$(printf '%s\n' "$older" | tail -n 1)
remove=$(printf '%s\n' "$older" | sed '$d')

echo "APP_TAG: $cur   rollback kept: ${rollback:-none}"
if [ -z "$remove" ]; then
  echo "No older app releases to remove."
else
  echo "Old app releases: $(echo $remove)"
  [ "$DRY" = 1 ] || printf "$REPO:%s\n" $remove | xargs docker rmi | grep -c Untagged | sed "s/^/Untagged: /" || true
fi

echo "Dangling images: $(docker images -qf dangling=true | wc -l) (those a container uses are kept)"
[ "$DRY" = 1 ] || docker image prune -f | tail -n 1

used=$(df --output=pcent / | tail -n 1 | tr -dc 0-9)
df -h / | tail -n 1
if [ "$used" -ge 85 ]; then
  echo "WARNING: / is ${used}% full — look at 'docker system df -v' and the dangling volumes."
fi
[ "$DRY" = 1 ] && echo "(dry run: nothing removed)"
exit 0
REMOTE

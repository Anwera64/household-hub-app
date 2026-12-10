#!/usr/bin/env bash
# Usage: version-sync.sh <version> < tags
#
# Whether master still carries the latest released version. <version> is master's app.version; the
# repository's tags come on stdin, one per line: bare names, or `git ls-remote --tags` lines. Fails
# when a vX.Y.Z tag is higher than v<version>: a release from release/x.y never came back to master,
# so its sync pull request was forgotten. Versions compare by number (0.10.0 is above 0.9.0), as in
# release-facts.sh. Tags that are not vX.Y.Z are ignored.
set -euo pipefail

version="${1:?usage: version-sync.sh <version> < tags}"
tag="v$version"
pattern='^v[0-9]+\.[0-9]+\.[0-9]+$'
if ! [[ "$tag" =~ $pattern ]]; then
  echo "version-sync.sh: $version is not an X.Y.Z version" >&2
  exit 2
fi

# The highest of the version tags and master's own.
highest="$(
  { awk '{ sub(/^refs\/tags\//, "", $NF); print $NF }'; echo "$tag"; } \
    | grep -E "$pattern" \
    | sort -u \
    | sort -t . -k1.2,1n -k2,2n -k3,3n \
    | tail -n 1
)"

if [ "$highest" != "$tag" ]; then
  echo "::error::Master's app.version is $version, but $highest is released. Open the sync pull request that sets app.version in gradle.properties and the version in iosApp/project.yml to ${highest#v}, labelled chore and shipped-in-patch (AGENTS.md, Branches and releases)."
  exit 1
fi
echo "Master carries $tag, the latest release."

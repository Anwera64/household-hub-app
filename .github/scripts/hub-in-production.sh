#!/usr/bin/env bash
# Usage: hub-in-production.sh < tags
#
# The hub version an app release is checked against: the highest vX.Y.Z among household-hub-contract's
# release tags, read on stdin one per line. The hub publishes one per release, so this is the highest
# released hub; Hub prod deploys it before the app releases. Versions compare by number (0.10.0 is
# above 0.9.0). Other tags, such as the rolling latest (the hub's master), are ignored.
set -euo pipefail

version='^v[0-9]+\.[0-9]+\.[0-9]+$'
hub="$(grep -E "$version" | sort -u | sort -t . -k1.2,1n -k2,2n -k3,3n | tail -n 1 || true)"

if [ -z "$hub" ]; then
  echo "No hub version has a contract in household-hub-contract, so there is nothing to check this release against. The hub's release publishes one (its contract-release job); publish the version in production by hand if it predates that." >&2
  exit 1
fi
echo "$hub"

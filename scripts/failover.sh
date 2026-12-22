#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
run="test-$(date +%s)"
probe() { docker compose run --rm --no-deps lab python scripts/probe.py "$1" "$run"; }
wait_status() {
  count=0
  until docker compose exec -T cass1 nodetool status monitoring | awk -v expected="$1" '$1=="UN"{n++} END{exit(n!=expected)}'; do
    count=$((count+1))
    if [ "$count" -ge 60 ]; then echo "Timed out waiting for $1 nodes"; exit 1; fi
    sleep 4
  done
  docker compose exec -T cass1 nodetool status monitoring
}
wait_status 3
probe before
trap 'docker compose start cass3' EXIT
docker compose stop cass3
wait_status 2
sleep 5
probe down
docker compose start cass3
trap - EXIT
wait_status 3
sleep 10
probe after

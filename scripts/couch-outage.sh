#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
read_node() {
    docker compose exec -T "$1" sh -c 'curl -fsS -u "$COUCHDB_USER:$COUCHDB_PASSWORD" "http://localhost:5984/$1"' sh "$2"
}
read_node couch1 _membership
trap 'docker compose start couch3' EXIT
docker compose stop couch3
sleep 8
read_node couch1 _membership
read_node couch1 configs/sensor:101
docker compose start couch3
trap - EXIT
sleep 15
read_node couch1 _membership
read_node couch3 configs/sensor:101

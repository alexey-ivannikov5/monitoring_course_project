# Из корня учебного проекта в Bash: source practice-ui/stand.sh monitor_ui_01
# При подключении файла не выполняются обращения к Docker и изменения данных.
if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then
    echo "Используй source practice-ui/stand.sh monitor_ui_01" >&2
    exit 2
fi
if [[ ! -f compose.yaml || ! -f practice-ui/compose.ui.yaml || ! -f scripts/probe.py ]]; then
    echo "Перейди в каталог проекта, где находится compose.yaml." >&2
    return 2
fi
if [[ ! "${1:-}" =~ ^[a-z0-9][a-z0-9_-]*$ ]]; then
    echo "Укажи имя проекта, например source practice-ui/stand.sh monitor_ui_01" >&2
    return 2
fi
export COMPOSE_PROJECT_NAME="$1"
set -o pipefail
monitor_status() { docker compose exec -T cass1 nodetool status monitoring; }
monitor_lab() { docker compose run --rm --no-deps -T lab python "$@"; }
monitor_cql() {
    docker compose exec -T cass1 sh -c 'exec cqlsh "$(hostname -i | cut -d" " -f1)"' < practice-ui/history.cql
}
monitor_pgcheck() {
    docker compose exec -T postgres psql -X -U monitor -d monitoring -v ON_ERROR_STOP=1 -P pager=off -f /sql/checks.sql
}
printf 'Проект %s\nФайлы %s\n' "$COMPOSE_PROJECT_NAME" "$COMPOSE_FILE"

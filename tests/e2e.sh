#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:?Usage: $0 <base-url> [report-file]}"
REPORT="${2:-e2e-report.txt}"

for tool in curl jq; do
    command -v "$tool" >/dev/null 2>&1 || {
        echo "FAIL: required tool '$tool' is not installed" | tee -a "$REPORT"
        exit 1
    }
done

: > "$REPORT"
TASK_ID=""

pass() {
    echo "PASS: $*" | tee -a "$REPORT"
}

fail() {
    echo "FAIL: $*" | tee -a "$REPORT"
    exit 1
}

cleanup() {
    if [[ -n "$TASK_ID" ]]; then
        curl -sS -o /dev/null -X DELETE "$BASE_URL/api/tasks/$TASK_ID" || true
    fi
}
trap cleanup EXIT

echo "E2E target: $BASE_URL" | tee -a "$REPORT"

health_ok=false
for _ in $(seq 1 30); do
    if curl -fsS "$BASE_URL/actuator/health" 2>/dev/null | jq -e '.status == "UP"' >/dev/null 2>&1; then
        health_ok=true
        break
    fi
    sleep 2
done
[[ "$health_ok" == "true" ]] || fail "application health endpoint did not become UP"
pass "health endpoint reports UP"

TITLE="e2e-task-$(date +%s)-$RANDOM"
CREATE_RESPONSE="$(curl -fsS -X POST "$BASE_URL/api/tasks" \
    -H 'Content-Type: application/json' \
    -d "{\"title\":\"$TITLE\"}")" || fail "task creation request failed"

TASK_ID="$(jq -er '.id | numbers' <<<"$CREATE_RESPONSE")" || fail "created task has no numeric id"
[[ "$(jq -r '.title' <<<"$CREATE_RESPONSE")" == "$TITLE" ]] || fail "created task title does not match"
[[ "$(jq -r '.completed' <<<"$CREATE_RESPONSE")" == "false" ]] || fail "new task must not be completed"
pass "created task id=$TASK_ID"

GET_RESPONSE="$(curl -fsS "$BASE_URL/api/tasks/$TASK_ID")" || fail "task lookup failed"
[[ "$(jq -r '.id' <<<"$GET_RESPONSE")" == "$TASK_ID" ]] || fail "lookup returned another task"
pass "fetched task by id"

LIST_RESPONSE="$(curl -fsS "$BASE_URL/api/tasks")" || fail "task list request failed"
jq -e --argjson id "$TASK_ID" 'any(.[]; .id == $id)' <<<"$LIST_RESPONSE" >/dev/null \
    || fail "created task is missing from the list"
pass "created task is visible in the list"

UPDATED_RESPONSE="$(curl -fsS -X PATCH "$BASE_URL/api/tasks/$TASK_ID" \
    -H 'Content-Type: application/json' \
    -d '{"completed":true}')" || fail "task update request failed"
[[ "$(jq -r '.completed' <<<"$UPDATED_RESPONSE")" == "true" ]] || fail "task was not marked completed"
pass "marked task as completed"

DELETE_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -X DELETE "$BASE_URL/api/tasks/$TASK_ID")"
[[ "$DELETE_CODE" == "204" ]] || fail "delete returned HTTP $DELETE_CODE instead of 204"
TASK_ID=""
pass "deleted task"

NOT_FOUND_CODE="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE_URL/api/tasks/999999999")"
[[ "$NOT_FOUND_CODE" == "404" ]] || fail "unknown task returned HTTP $NOT_FOUND_CODE instead of 404"
pass "unknown task returns 404"

VALIDATION_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$BASE_URL/api/tasks" \
    -H 'Content-Type: application/json' \
    -d '{"title":"   "}')"
[[ "$VALIDATION_CODE" == "400" ]] || fail "blank title returned HTTP $VALIDATION_CODE instead of 400"
pass "blank title is rejected with 400"

pass "all E2E scenarios passed"

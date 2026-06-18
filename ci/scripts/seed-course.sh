#!/usr/bin/env bash
# ============================================================================
# seed-course.sh — wait for the backend, then make sure at least one course
# exists so a professor can register.
# ----------------------------------------------------------------------------
# Shared by the full pipeline AND the standalone Selenium/JMeter jobs, so the
# "wait for backend + seed a course" logic lives in exactly one place.
#
# Idempotent: if courses already exist (the app auto-seeds a few on first boot)
# this just finds them and exits 0.
#
# Reads from the environment (the Jenkinsfile exports these):
#   BACKEND         e.g. http://backend:8080
#   ADMIN_EMAIL     e.g. admin@ibmec.br
#   ADMIN_PASSWORD  e.g. admin123
# ============================================================================
set -eu

: "${BACKEND:?BACKEND env var is required}"
: "${ADMIN_EMAIL:?ADMIN_EMAIL env var is required}"
: "${ADMIN_PASSWORD:?ADMIN_PASSWORD env var is required}"

echo "Waiting for the backend to answer..."
for _ in $(seq 1 60); do
  if curl -fs "$BACKEND/api/v1/courses" >/dev/null 2>&1; then
    echo "Backend is up."
    break
  fi
  sleep 3
done

echo "Logging in as admin to get a JWT..."
TOKEN=$(curl -fs -X POST "$BACKEND/api/v1/auth/login" \
  -H 'Content-Type: application/json' \
  -d "$(jq -nc --arg e "$ADMIN_EMAIL" --arg p "$ADMIN_PASSWORD" '{email:$e,password:$p}')" \
  | jq -r '.token')

COUNT=$(curl -fs "$BACKEND/api/v1/courses" | jq 'length')
echo "Existing courses: $COUNT"

if [ "$COUNT" -eq 0 ]; then
  echo "No courses found -> creating one."
  curl -fs -X POST "$BACKEND/api/v1/courses" \
    -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' \
    -d '{"name":"CI Course","code":"CI"}' >/dev/null
fi

# Record the first course id for reference / debugging.
curl -fs "$BACKEND/api/v1/courses" | jq -r '.[0].id' > course_id.txt
echo "Using courseId=$(cat course_id.txt)"

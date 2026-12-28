#!/usr/bin/env bash
# Rehearse the server on this machine (D-73): the four Dokploy stacks from their own production
# compose files, the images GitHub published, Traefik in front, a stand-in for R2. Nothing here
# is built from source: what runs is what the server will pull (unless PULL=never).
#
#   deploy/rehearsal/rehearse.sh up      # start everything, migrate, create the main admin
#   deploy/rehearsal/rehearse.sh up api  # the same without the three apps: enough for the drill
#   deploy/rehearsal/rehearse.sh check   # the checks of the server's first deploy, by curl
#   TARGET=dns deploy/rehearsal/rehearse.sh check   # the same checks against the real server
#   deploy/rehearsal/rehearse.sh drill   # a backup, restored into an empty stack, and compared (P1.12)
#   deploy/rehearsal/rehearse.sh down    # stop everything, keep the data
#   deploy/rehearsal/rehearse.sh wipe    # stop everything and delete the data
#
# Settings, all optional:
#   TAG=test               the tag of every image (test = main, production = the production branch)
#   PULL=never             use images built on this machine under these names (default always: the published ones)
#   APP_ENV=preview        the API's mode (preview keeps the stand-ins; production refuses them)
#   MAIN_ADMIN_EMAIL       the main admin to create (default owner@rehearsal.test)
#   MAIN_ADMIN_PASSWORD    its password, at least 12 characters; left out, no admin is created
#   FRONTEND_DIR           where the three frontend repos are (default ../../frontend from this repo)
#   TARGET                 for check: 127.0.0.1 (default, this rehearsal, any certificate accepted),
#                          an IP (a server before the DNS points at it), or dns (the real addresses);
#                          away from 127.0.0.1 the certificates must be valid
#
# Needs: Docker, ports 80 and 443 free on 127.0.0.1, and Mongo's port 27018 (not the dev
# stack's 27017, so both can run). The drill also takes 27019 and 18080.
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
API_REPO=$(cd "$HERE/../.." && pwd)
FRONTEND_DIR=${FRONTEND_DIR:-$API_REPO/../../frontend}
WORK=$HERE/.work
TAG=${TAG:-test}
MODE=${APP_ENV:-preview}
OWNER=kalynux
PULL=${PULL:-always}
HSTS=86400 # one day, as on a preview (P5.1)

# Each stack the way Dokploy lays it out: <app>/code/docker-compose.yml, the Environment tab in
# <app>/code/.env (read for ${...} in the compose file), File Mounts in <app>/files/. That is
# what makes the API's `../files/api/.env` path resolve as on the server.
stack() { # name, compose file
  mkdir -p "$WORK/$1/code" "$WORK/$1/files"
  cp "$2" "$WORK/$1/code/docker-compose.yml"
}
compose() { # name, args...
  local name=$1; shift
  local files=(-f "$WORK/$name/code/docker-compose.yml")
  if [ -f "$WORK/$name/code/override.yml" ]; then files+=(-f "$WORK/$name/code/override.yml"); fi
  docker compose -p "ms-$name" --project-directory "$WORK/$name/code" \
    "${files[@]}" --env-file "$WORK/$name/code/.env" "$@"
}
random() { od -An -N48 -tx1 /dev/urandom | tr -d ' \n'; }

up() {
  docker network inspect dokploy-network >/dev/null 2>&1 || docker network create dokploy-network >/dev/null
  docker compose -f "$HERE/host.yml" up -d

  stack api "$API_REPO/deploy/docker-compose.prod.yml"
  cat > "$WORK/api/code/.env" <<ENV
GHCR_OWNER=$OWNER
API_TAG=$TAG
API_HOST=api.marocsphere.com
BIND_ADDR=127.0.0.1
MONGO_HOST_PORT=27018
APP_ENV=$MODE
BACKUP_TAG=$TAG
PULL=$PULL
HSTS_SECONDS=$HSTS
ENV
  cp "$HERE/laptop.yml" "$WORK/api/code/override.yml"
  mkdir -p "$WORK/api/files/api"
  if [ ! -f "$WORK/api/files/api/.env" ]; then
    # The File Mount: the API's settings, as deploy/README.md lists them for a preview. The JWT
    # secret is new for every rehearsal; the R2 keys are the stand-in's (it checks none).
    cat > "$WORK/api/files/api/.env" <<ENV
JWT_SECRET=$(random)
JWT_TTL=24h
JWT_ISSUER=marocsphere-api
CORS_ALLOWED_ORIGINS=https://www.marocsphere.com,https://partner.marocsphere.com,https://admin.marocsphere.com
AUTH_COOKIE_DOMAIN=.marocsphere.com
AUTH_COOKIE_SECURE=true
PLATFORM_COMMISSION_PERCENT=5
STORAGE_PROVIDER=r2
STORAGE_PUBLIC_BASE_URL=https://images.marocsphere.com/marocsphere-preview
R2_ENDPOINT=http://r2:9090
R2_ACCESS_KEY_ID=rehearsal
R2_SECRET_ACCESS_KEY=rehearsal
R2_BUCKET=marocsphere-preview
PAYMENT_PROVIDER=fake
FAKE_PAYMENT_RESULT=succeeded
SHIPPING_CARRIER=fake
FAKE_SHIPPING_RESULT=delivered
FAKE_SHIPPING_STEP_MINUTES=30
FX_PROVIDER=fake
AI_PROVIDER=fake
EMAIL_PROVIDER=fake
EMAIL_FROM_ADDRESS=hello@example.com
SITE_URL=https://www.marocsphere.com
PARTNER_URL=https://partner.marocsphere.com
ADMIN_URL=https://admin.marocsphere.com
JOBS_ENABLED=true
ENV
  fi
  # Apart, so a rehearsal prepared before P1.11 gets one too; kept, or its RIBs could not be read.
  grep -q '^DATA_ENCRYPTION_KEY=' "$WORK/api/files/api/.env" \
    || echo "DATA_ENCRYPTION_KEY=$(openssl rand -base64 32)" >> "$WORK/api/files/api/.env"
  # The backup's File Mount. On a server the private key is never there: here it waits beside, for the drill.
  if [ ! -f "$WORK/api/files/backup/.env" ]; then
    mkdir -p "$WORK/api/files/backup"
    (umask 077; compose api run --rm --no-deps -T backup new-key > "$WORK/api/backup-keys.txt")
    cat > "$WORK/api/files/backup/.env" <<ENV
BACKUP_PUBLIC_KEY=$(grep -o 'age1.*' "$WORK/api/backup-keys.txt")
BACKUP_R2_ENDPOINT=http://r2:9090
BACKUP_R2_BUCKET=marocsphere-preview-backups
BACKUP_R2_ACCESS_KEY_ID=rehearsal
BACKUP_R2_SECRET_ACCESS_KEY=rehearsal
BACKUP_AT=02:30
ENV
  fi
  compose api up -d --wait mongo
  compose api run --rm api migrate up
  compose api up -d --wait
  if [ -n "${MAIN_ADMIN_PASSWORD:-}" ]; then
    compose api run --rm -e MAIN_ADMIN_PASSWORD api admin create-main \
      --email "${MAIN_ADMIN_EMAIL:-owner@rehearsal.test}"
  else
    echo "MAIN_ADMIN_PASSWORD not set: no main admin created (set it and run 'up' again)."
  fi

  if [ "${1:-}" = api ]; then
    echo "The API is up, without the three apps."
    return
  fi
  stack landing "$FRONTEND_DIR/landing/deploy/docker-compose.prod.yml"
  printf 'GHCR_OWNER=%s\nLANDING_TAG=%s\nSITE_INDEXING=off\nHSTS_SECONDS=%s\n' "$OWNER" "$TAG" "$HSTS" > "$WORK/landing/code/.env"
  stack partner-dash "$FRONTEND_DIR/partner-dash/deploy/docker-compose.prod.yml"
  printf 'GHCR_OWNER=%s\nPARTNER_DASH_TAG=%s\nHSTS_SECONDS=%s\n' "$OWNER" "$TAG" "$HSTS" > "$WORK/partner-dash/code/.env"
  stack admin-dash "$FRONTEND_DIR/admin-dash/deploy/docker-compose.prod.yml"
  printf 'GHCR_OWNER=%s\nADMIN_DASH_TAG=%s\nHSTS_SECONDS=%s\n' "$OWNER" "$TAG" "$HSTS" > "$WORK/admin-dash/code/.env"
  for app in landing partner-dash admin-dash; do compose "$app" up -d --wait; done

  echo
  echo "Up. Run '$0 check', then browse (README.md: Chrome with its own profile)."
}

# The first-deploy checks of each repo's deploy/README.md, with the real names.
check() {
  local fails=0 target=${TARGET:-127.0.0.1}
  local opts=(-s --max-time 20)
  if [ "$target" = 127.0.0.1 ]; then opts+=(-k); fi
  if [ "$target" != dns ]; then
    opts+=(--resolve "marocsphere.com:80:$target" --resolve "marocsphere.com:443:$target")
    for h in www api partner admin images; do
      opts+=(--resolve "$h.marocsphere.com:80:$target" --resolve "$h.marocsphere.com:443:$target")
    done
  fi
  c() { curl "${opts[@]}" "$@"; }
  expect() { # label, wanted, got
    if [[ "$3" == *"$2"* ]]; then echo "ok    $1"; else echo "FAIL  $1: wanted '$2', got '${3:0:200}'"; fails=$((fails + 1)); fi
  }

  expect "api live" '"status":"UP"' "$(c https://api.marocsphere.com/api/health/live)"
  expect "api ready, mongo up" '"mongo":"UP"' "$(c https://api.marocsphere.com/api/health/ready)"
  expect "api http -> https" "301 https://api.marocsphere.com/api/health/live" \
    "$(c -o /dev/null -w '%{http_code} %{redirect_url}' http://api.marocsphere.com/api/health/live)"
  expect "platform: $MODE, stand-ins listed" "\"environment\":\"$MODE\"" "$(c https://api.marocsphere.com/api/public/platform)"
  expect "platform: payments simulated" '"PAYMENTS"' "$(c https://api.marocsphere.com/api/public/platform)"

  local preflight
  preflight=$(c -o /dev/null -D - -X OPTIONS https://api.marocsphere.com/api/auth/login \
    -H 'Origin: https://admin.marocsphere.com' -H 'Access-Control-Request-Method: POST' \
    -H 'Access-Control-Request-Headers: content-type')
  expect "CORS allows admin, with credentials" "access-control-allow-credentials: true" "${preflight,,}"
  expect "CORS names the origin" "access-control-allow-origin: https://admin.marocsphere.com" "${preflight,,}"
  preflight=$(c -o /dev/null -D - -X OPTIONS https://api.marocsphere.com/api/auth/login \
    -H 'Origin: https://evil.example' -H 'Access-Control-Request-Method: POST')
  if [[ "${preflight,,}" == *"access-control-allow-origin"* ]]; then
    echo "FAIL  CORS refuses another origin"; fails=$((fails + 1))
  else echo "ok    CORS refuses another origin"; fi

  # What each name tells the browser (P5.1, D-95). An app without it yet waits on a preview, and fails in production,
  # where the policy must also be enforced and no longer only reported.
  # A name that does not answer gives no header, and the checks go on to say which one it is.
  headers() { { c -o /dev/null -D - "$1" || true; } | tr -d '\r' | tr '[:upper:]' '[:lower:]'; }
  local api waits=0
  api=$(headers https://api.marocsphere.com/api/health/live)
  expect "api: https only (HSTS)" "strict-transport-security: max-age=" "$api"
  expect "api: its answers may load nothing" "content-security-policy: default-src 'none'" "$api"
  expect "api: an error too" "content-security-policy: default-src 'none'" "$(headers https://api.marocsphere.com/api/client/profile)"
  local host got header wanted
  for host in api.marocsphere.com www.marocsphere.com marocsphere.com partner.marocsphere.com admin.marocsphere.com; do
    got=$(headers "https://$host/")
    if grep -q '^strict-transport-security:.*includesubdomains' <<< "$got"; then
      echo "FAIL  $host: HSTS must bind this name only"; fails=$((fails + 1))
    fi
    case $host in
      api.*) continue ;;                                  # checked above
      marocsphere.com) wanted=strict-transport-security: ;; # it only redirects
      *) wanted='strict-transport-security: content-security-policy: permissions-policy:' ;;
    esac
    for header in $wanted; do
      if grep -q "^$header" <<< "$got"; then echo "ok    $host sends $header"
      elif [ "$header" = content-security-policy: ] && [ "$MODE" != production ] && grep -q '^content-security-policy-report-only:' <<< "$got"; then
        echo "ok    $host sends $header (reported, not enforced yet)"
      elif [ "$MODE" = production ]; then echo "FAIL  $host does not send $header"; fails=$((fails + 1))
      else echo "wait  $host does not send $header yet (its own repo, P5.1)"; waits=$((waits + 1)); fi
    done
  done

  expect "landing live" "ok" "$(c https://www.marocsphere.com/healthz)"
  expect "landing http -> https" "301 https://www.marocsphere.com/" \
    "$(c -o /dev/null -w '%{http_code} %{redirect_url}' http://www.marocsphere.com/)"
  expect "bare domain -> www, path kept" "301 https://www.marocsphere.com/blogs/x" \
    "$(c -o /dev/null -w '%{http_code} %{redirect_url}' https://marocsphere.com/blogs/x)"
  expect "bare http -> www in one hop" "301 https://www.marocsphere.com/marketplace" \
    "$(c -o /dev/null -w '%{http_code} %{redirect_url}' http://marocsphere.com/marketplace)"
  expect "marketplace rendered on the server" "<app-root" "$(c https://www.marocsphere.com/marketplace)"
  expect "unknown page answers 404" "404" "$(c -o /dev/null -w '%{http_code}' https://www.marocsphere.com/no-such-page)"
  local robots
  robots=$(c -o /dev/null -D - https://www.marocsphere.com/)
  if [ "$MODE" = preview ]; then
    expect "preview: noindex on the site" "x-robots-tag: noindex, nofollow" "${robots,,}"
  fi

  for app in partner admin; do
    expect "$app live" "ok" "$(c https://$app.marocsphere.com/healthz)"
    expect "$app http -> https" "301" "$(c -o /dev/null -w '%{http_code}' http://$app.marocsphere.com/)"
    expect "$app deep link served by the app" "<app-root" "$(c https://$app.marocsphere.com/some/deep/link)"
    expect "$app noindex" "noindex" "$(c https://$app.marocsphere.com/)"
  done

  # The R2 stand-in only: a real bucket's public address lists nothing. There, upload a photo.
  if [ "$target" = 127.0.0.1 ]; then
    expect "images host reaches the bucket" "200" \
      "$(c -o /dev/null -w '%{http_code}' 'https://images.marocsphere.com/marocsphere-preview?list-type=2')"
  fi

  echo
  if [ "$waits" -gt 0 ]; then echo "$waits header(s) still to come from the apps (P5.1): needed before production."; fi
  if [ "$fails" -eq 0 ] && [ "$waits" -gt 0 ]; then echo "All other checks passed."
  elif [ "$fails" -eq 0 ]; then echo "All checks passed."; else echo "$fails check(s) failed."; return 1; fi
}

# The restore drill (P1.12, D-87): a backup of the running API stack, then "Restoring a backup" (deploy/README.md) as for a new
# server, on a second stack. MongoDB's own checksum of every collection must match, and the two APIs must give the
# same answers. The first stack keeps its data and is only stopped while the copy is made, so that nothing changes meanwhile.
drill() {
  local fails=0 before after path name listed
  sums() { # stack: one line per collection. The record of the backup itself changes once the copy is made.
    compose "$1" exec -T mongo mongosh --quiet marocsphere --eval \
      'Object.entries(db.runCommand({ dbHash: 1 }).collections).filter(([c]) => c !== "job_runs").sort().forEach(([c, h]) => print(c, db.getCollection(c).countDocuments(), h))'
  }
  timeless() { sed -E 's/"generatedAt":"[^"]*",?//'; } # the statistics say when they were counted
  same() { # label, one, other
    if [ -n "$2" ] && [ "$2" = "$3" ]; then echo "ok    $1"; else echo "FAIL  $1"; diff <(echo "$2") <(echo "$3") | head -10; fails=$((fails + 1)); fi
  }
  trap 'compose drill down -v >/dev/null 2>&1; compose api start api backup >/dev/null 2>&1' EXIT

  rm -rf "$WORK/drill"
  mkdir -p "$WORK/drill/answers"
  cp -r "$WORK/api/code" "$WORK/api/files" "$WORK/drill/"
  cp "$HERE/drill.yml" "$WORK/drill/code/override.yml"
  sed -i 's/^MONGO_HOST_PORT=.*/MONGO_HOST_PORT=27019/' "$WORK/drill/code/.env"

  echo "— the first stack: its answers, then a backup"
  local paths=(/api/public/products /api/public/artisans /api/public/guides /api/public/experiences /api/public/landmarks) auth=()
  local one=(curl -sk --max-time 20 --resolve api.marocsphere.com:443:127.0.0.1)
  if [ -n "${MAIN_ADMIN_PASSWORD:-}" ]; then
    # Signed in on the first one only: the session comes back with the data.
    paths+=(/api/account/me /api/admin/clients /api/admin/artisans /api/admin/orders /api/admin/staff /api/admin/stats)
    auth=(-H "Authorization: Bearer $("${one[@]}" -X POST https://api.marocsphere.com/api/auth/login -H 'Content-Type: application/json' \
      -d "{\"email\":\"${MAIN_ADMIN_EMAIL:-owner@rehearsal.test}\",\"password\":\"$MAIN_ADMIN_PASSWORD\"}" -o /dev/null -D - \
      | tr -d '\r' | sed -n 's/^[Ss]et-[Cc]ookie: ms_session=\([^;]*\).*/\1/p')")
  else
    echo "MAIN_ADMIN_PASSWORD not set: only the public answers are compared."
  fi
  for path in "${paths[@]}"; do
    "${one[@]}" ${auth[@]+"${auth[@]}"} "https://api.marocsphere.com$path" > "$WORK/drill/answers/${path//\//_}"
  done
  compose api stop api backup
  before=$(sums api)
  compose api run --rm -T backup now
  compose api start api backup

  echo "— a new server: deployed empty, stopped, restored"
  compose drill down -v
  compose drill up -d --wait
  compose drill stop api backup
  listed=$(compose drill run --rm -T backup list)
  name=$(grep '^daily/' <<< "$listed" | tail -1)
  BACKUP_PRIVATE_KEY=$(grep -o 'AGE-SECRET-KEY-.*' "$WORK/api/backup-keys.txt") \
    compose drill run --rm -T -e BACKUP_PRIVATE_KEY backup restore "$name"
  after=$(sums drill)
  echo "$after" | awk '{ n += $2 } END { print NR " collections, " n " documents" }'
  same "every collection has the same checksum" "$before" "$after"
  compose drill run --rm -T api payouts encrypt-ribs --dry-run | tail -1

  echo "— its API gives the same answers"
  compose drill up -d --wait api
  for path in "${paths[@]}"; do
    before=$(timeless < "$WORK/drill/answers/${path//\//_}")
    after=$(curl -s --max-time 20 ${auth[@]+"${auth[@]}"} "http://127.0.0.1:18080$path" | timeless)
    if [[ $before == '{"success":true'* ]]; then
      same "$path (${#before} characters)" "$before" "$after"
    else
      echo "FAIL  $path did not answer: ${before:0:200}"
      fails=$((fails + 1))
    fi
  done
  rm -rf "$WORK/drill/answers"

  echo
  if [ "$fails" -eq 0 ]; then echo "The restored stack answers the same."; else echo "$fails check(s) failed."; return 1; fi
}

down() { # extra args for `compose down`, e.g. -v
  for app in admin-dash partner-dash landing api; do
    [ -f "$WORK/$app/code/docker-compose.yml" ] && compose "$app" down "$@"
  done
  docker compose -f "$HERE/host.yml" down "$@"
}

case "${1:-}" in
  up) up "${2:-}" ;;
  check) check ;;
  drill) drill ;;
  down) down ;;
  wipe) down -v; rm -rf "$WORK" ;;
  *) sed -n '2,29p' "$0"; exit 2 ;;
esac

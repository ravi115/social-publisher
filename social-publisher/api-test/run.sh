#!/bin/bash
# Runs the API test suite against the social-publisher image in the QA environment (docs/test.md, "How a QA run goes").
#
#   api-test/run.sh [h2|postgres|mysql] [--replicas N] [--no-localstack]      (from social-publisher/, image built first)
#
#   h2           the replica uses in-memory H2 (one replica only: H2 cannot be shared)
#   postgres     database sp_qa on the existing container local-postgres, dropped afterwards
#   mysql        database sp_qa on local-mysql (started here if missing), dropped afterwards
#   --replicas N start sp-qa-1 .. sp-qa-N on one database (default 1); needs postgres or mysql when N > 1
#   --no-localstack  run without LocalStack (no S3 test files)
#
# Environment: FEATURES (a comma list such as classpath:features/linkedin, default all), SP_IMAGE (default social-publisher:local),
#              S3_ENDPOINT (the S3 address the replicas use; default http://local-localstack:4566), MOCK_PORT (default 9099),
#              RUN_ID (a short name for a parallel run: containers sp-qa-<id>-N, database sp_qa_<id>, test files under <id>/ in the bucket;
#              give each parallel run its own MOCK_PORT and FIRST_PORT),
#              BIG_FILE (a path: that file is streamed to the bucket as the test file "big" and removed after; needs LocalStack),
#              INSTAGRAM_MAX_MB (the reel size limit the mock enforces; default 300),
#              CHUNK_MB (the replicas' app.uploads.chunk-mb; default the qa profile's 1),
#              TRANSFER_TIMEOUT_SECONDS (the replicas' app.uploads.transfer-timeout-seconds; default 1200).
#
# Groups in Docker Desktop (label com.docker.compose.project): resources in local-ai-stack, replicas in social-publisher.
# Cleanup removes only this run's containers (sp-qa-*, or sp-qa-<RUN_ID>-*) and its database (sp_qa, or sp_qa_<RUN_ID>). The shared resources keep running.
set -eu
set -o pipefail

cd "$(dirname "$0")/.."

STACK=local-ai-stack
GROUP=social-publisher
NET=${STACK}_default
IMAGE=${SP_IMAGE:-social-publisher:local}
S3_ENDPOINT=${S3_ENDPOINT:-http://local-localstack:4566}
BUCKET=sp-test-files
MOCK_PORT=${MOCK_PORT:-9099}
API_KEY=api-test-key
# RUN_ID lets several runs share one machine: its own container names, database, replica ports and mock port.
RUN_ID=${RUN_ID:-}
PFX=sp-qa${RUN_ID:+-$RUN_ID}
DB_NAME=sp_qa${RUN_ID:+_$RUN_ID}
FIRST_PORT=${FIRST_PORT:-8081}

db=h2
replicas=1
use_localstack=1
while [ $# -gt 0 ]; do
  case $1 in
    h2|postgres|mysql) db=$1 ;;
    --replicas) [ $# -ge 2 ] || { echo "--replicas needs a number" >&2; exit 2; }; shift; replicas=$1 ;;
    --replicas=*) replicas=${1#--replicas=} ;;
    --no-localstack) use_localstack=0 ;;
    -h|--help) sed -n '2,21p' "$0"; exit 0 ;;
    *) echo "unknown argument: $1 (see --help)" >&2; exit 2 ;;
  esac
  shift
done
case $replicas in ''|*[!0-9]*|0) echo "--replicas needs a number of 1 or more" >&2; exit 2 ;; esac
BIG_FILE=${BIG_FILE:-}
CHUNK_MB=${CHUNK_MB:-}
TRANSFER_TIMEOUT_SECONDS=${TRANSFER_TIMEOUT_SECONDS:-}
if [ -n "$BIG_FILE" ]; then
  [ -f "$BIG_FILE" ] && [ -r "$BIG_FILE" ] || { echo "BIG_FILE $BIG_FILE is not a readable file" >&2; exit 2; }
  [ "$use_localstack" = 1 ] || { echo "BIG_FILE needs LocalStack (drop --no-localstack)" >&2; exit 2; }
fi
case $CHUNK_MB in ''|[1-9]|[1-9][0-9]|[1-9][0-9][0-9]) ;; *) echo "CHUNK_MB must be a number from 1 to 999" >&2; exit 2 ;; esac
case $TRANSFER_TIMEOUT_SECONDS in *[!0-9]*|0*) echo "TRANSFER_TIMEOUT_SECONDS must be a number of seconds" >&2; exit 2 ;; esac
if [ "$db" = h2 ] && [ "$replicas" -gt 1 ]; then
  echo "H2 is in memory and cannot be shared by $replicas replicas: use postgres or mysql" >&2; exit 2
fi
docker image inspect "$IMAGE" >/dev/null 2>&1 || { echo "image $IMAGE not found: build it first (or set SP_IMAGE)" >&2; exit 2; }
if (exec 3<>"/dev/tcp/127.0.0.1/$MOCK_PORT") 2>/dev/null; then
  echo "port $MOCK_PORT is in use: the mock cannot start (set MOCK_PORT, or stop what holds it)" >&2; exit 2
fi

work=$(mktemp -d)
chmod 700 "$work"
envfile=$work/replica.env
started_db=0
big_key=""
say() { echo "[qa] $*"; }

# ---- database helpers (the passwords stay inside the containers' own environment) ---------------------------------------
pg_sql() { docker exec local-postgres sh -c 'PGPASSWORD="$POSTGRES_PASSWORD" psql -h 127.0.0.1 -U "$POSTGRES_USER" -d postgres -v ON_ERROR_STOP=1 -q -c "$0"' "$1"; }
my_sql() { docker exec local-mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "$0"' "$1"; }

drop_db() {
  [ "$started_db" = 1 ] || return 0
  case $db in
    postgres) pg_sql "DROP DATABASE IF EXISTS $DB_NAME WITH (FORCE)" >/dev/null 2>&1 || true ;;
    mysql) my_sql "DROP DATABASE IF EXISTS $DB_NAME" >/dev/null 2>&1 || true ;;
  esac
}

remove_replicas() {
  local n
  for n in $(docker ps -a --filter "name=^$PFX-" --format '{{.Names}}'); do
    case ${n#"$PFX-"} in ''|*[!0-9]*) ;; *) docker rm -f "$n" >/dev/null 2>&1 || true ;; esac
  done
}

cleanup() {
  local rc=$?
  trap - EXIT
  if [ $rc -ne 0 ]; then
    # Keep what the replicas logged: the app never logs a token or a signed link.
    mkdir -p api-test/build/qa-logs
    for c in $(docker ps -a --filter "name=^$PFX-" --format '{{.Names}}'); do
      docker logs "$c" > "api-test/build/qa-logs/$c.log" 2>&1 || true
    done
  fi
  say "cleaning up: the $PFX-* containers and the database $DB_NAME (the shared resources stay)"
  remove_replicas
  drop_db
  if [ -n "$big_key" ]; then
    docker exec -e AWS_ACCESS_KEY_ID=test -e AWS_SECRET_ACCESS_KEY=test -e AWS_DEFAULT_REGION=us-east-1 local-localstack \
      awslocal s3 rm "s3://$BUCKET/$big_key" --only-show-errors >/dev/null 2>&1 || true
  fi
  rm -rf "$work"
  exit $rc
}
trap cleanup EXIT
trap 'exit 130' INT TERM

# ---- 1. the resources, each in the local-ai-stack group, started only if not running ------------------------------------
docker network inspect "$NET" >/dev/null 2>&1 || { echo "network $NET not found: start the local-ai-stack first" >&2; exit 1; }

container_state() { docker inspect -f '{{.State.Running}}' "$1" 2>/dev/null || echo missing; }

ensure_running() { # name; starts an existing stopped container
  case $(container_state "$1") in
    true) ;;
    false) say "starting $1"; docker start "$1" >/dev/null ;;
    *) return 1 ;;
  esac
}

if [ "$db" = postgres ]; then
  ensure_running local-postgres || { echo "container local-postgres not found (part of the local-ai-stack)" >&2; exit 1; }
  until docker exec local-postgres sh -c 'pg_isready -h 127.0.0.1 -q'; do sleep 1; done
fi

if [ "$db" = mysql ]; then
  if ! ensure_running local-mysql; then
    say "creating local-mysql (mysql:8) in $STACK"
    # The root password is the stack's own: LOCAL_MYSQL_ROOT_PASSWORD if you set it, else a random one that lives only in the container.
    pw=${LOCAL_MYSQL_ROOT_PASSWORD:-$(openssl rand -hex 16)}
    printf 'MYSQL_ROOT_PASSWORD=%s\n' "$pw" > "$work/mysql.env"
    docker run -d --name local-mysql --restart unless-stopped \
      --label "com.docker.compose.project=$STACK" --label "com.docker.compose.service=mysql" \
      --network "$NET" --env-file "$work/mysql.env" mysql:8 >/dev/null
    rm -f "$work/mysql.env"; unset pw
  fi
  until docker exec local-mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqladmin ping -h 127.0.0.1 --silent' >/dev/null 2>&1; do sleep 2; done
fi

if [ "$use_localstack" = 1 ]; then
  if ! ensure_running local-localstack; then
    say "creating local-localstack in $STACK"
    # 4.14.0 is the last image that starts without an account or token.
    docker run -d --name local-localstack --restart unless-stopped \
      --label "com.docker.compose.project=$STACK" --label "com.docker.compose.service=localstack" \
      --network "$NET" -p 127.0.0.1:4566:4566 \
      -e SERVICES=s3 -e S3_SKIP_SIGNATURE_VALIDATION=0 \
      localstack/localstack:4.14.0 >/dev/null
  elif ! docker inspect -f '{{range .Config.Env}}{{println .}}{{end}}' local-localstack | grep -qx 'S3_SKIP_SIGNATURE_VALIDATION=0'; then
    say "WARNING: local-localstack was created without S3_SKIP_SIGNATURE_VALIDATION=0, so a wrong link would pass. Recreate it."
  fi
  i=0
  until docker exec local-localstack curl -fs http://localhost:4566/_localstack/health 2>/dev/null | grep -Eq '"s3": "(available|running)"'; do
    i=$((i+1)); [ $i -lt 90 ] || { echo "LocalStack did not become ready" >&2; docker logs --tail 30 local-localstack >&2; exit 1; }
    sleep 2
  done
fi

# ---- 2. a fresh database --------------------------------------------------------------------------------------------------
db_env=()
case $db in
  postgres)
    started_db=1
    pg_sql "DROP DATABASE IF EXISTS $DB_NAME WITH (FORCE)" >/dev/null
    pg_sql "CREATE DATABASE $DB_NAME" >/dev/null
    { printf 'DB_URL=jdbc:postgresql://local-postgres:5432/%s\n' "$DB_NAME"
      printf 'DB_USER=%s\n' "$(docker exec local-postgres printenv POSTGRES_USER)"
      printf 'DB_PASSWORD=%s\n' "$(docker exec local-postgres printenv POSTGRES_PASSWORD)"; } > "$work/db.env" ;;
  mysql)
    started_db=1
    my_sql "DROP DATABASE IF EXISTS $DB_NAME" >/dev/null
    my_sql "CREATE DATABASE $DB_NAME" >/dev/null
    { printf 'DB_URL=jdbc:mysql://local-mysql:3306/%s\n' "$DB_NAME"
      printf 'DB_USER=root\n'
      printf 'DB_PASSWORD=%s\n' "$(docker exec local-mysql printenv MYSQL_ROOT_PASSWORD)"; } > "$work/db.env" ;;
  *) : > "$work/db.env" ;;   # H2: no DB_URL, so the qa profile uses jdbc:h2:mem:qa
esac

# ---- 3. the replicas ------------------------------------------------------------------------------------------------------
remove_replicas
mock=http://host.docker.internal:$MOCK_PORT
{
  cat "$work/db.env"
  printf 'SPRING_PROFILES_ACTIVE=qa\n'
  printf 'APP_API_KEY=%s\n' "$API_KEY"
  printf 'APP_ENCRYPTION_KEY=%s\n' "$(openssl rand -base64 32)"        # throwaway, new each run
  printf 'OAUTH_REDIRECT_BASE=https://test.invalid/social-publisher\n'
  [ -z "$CHUNK_MB" ] || printf 'APP_UPLOADS_CHUNKMB=%s\n' "$CHUNK_MB"
  [ -z "$TRANSFER_TIMEOUT_SECONDS" ] || printf 'APP_UPLOADS_TRANSFERTIMEOUTSECONDS=%s\n' "$TRANSFER_TIMEOUT_SECONDS"
  for p in YOUTUBE LINKEDIN INSTAGRAM; do
    for u in AUTHORIZE TOKEN API; do printf 'APP_%s_%s_URL=%s\n' "$p" "$u" "$mock"; done
  done
} > "$envfile"

urls=""
names=""
n=1
while [ "$n" -le "$replicas" ]; do
  port=$((FIRST_PORT + n - 1))
  say "starting $PFX-$n from $IMAGE on 127.0.0.1:$port ($db, profile qa)"
  docker run -d --name "$PFX-$n" \
    --label "com.docker.compose.project=$GROUP" --label "com.docker.compose.service=$PFX-$n" \
    --network "$NET" --add-host host.docker.internal:host-gateway \
    -p "127.0.0.1:$port:8080" --env-file "$envfile" "$IMAGE" >/dev/null
  urls="$urls${urls:+,}http://localhost:$port/social-publisher"
  names="$names${names:+,}$PFX-$n"
  n=$((n+1))
done
rm -f "$envfile" "$work/db.env"

# ---- 4. wait for every replica --------------------------------------------------------------------------------------------
n=1
while [ "$n" -le "$replicas" ]; do
  port=$((FIRST_PORT + n - 1))
  i=0
  until curl -fs "http://localhost:$port/social-publisher/actuator/health" >/dev/null 2>&1; do
    i=$((i+1))
    if [ $i -ge 90 ]; then echo "$PFX-$n did not become healthy; last log lines:" >&2; docker logs --tail 40 "$PFX-$n" >&2; exit 1; fi
    sleep 2
  done
  say "$PFX-$n is healthy"
  n=$((n+1))
done

# ---- 5. the test files on LocalStack, and their links ---------------------------------------------------------------------
files_json=$work/files.json
if [ "$use_localstack" = 1 ]; then
  aws_in() { docker exec -e AWS_ACCESS_KEY_ID=test -e AWS_SECRET_ACCESS_KEY=test -e AWS_DEFAULT_REGION=us-east-1 local-localstack "$@"; }
  sha256_of() { if command -v sha256sum >/dev/null 2>&1; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi; }
  aws_in sh -c "aws configure set default.s3.signature_version s3v4"
  aws_in awslocal s3 mb "s3://$BUCKET" >/dev/null 2>&1 || true
  entries=""
  for spec in 1kb:1024:1kb.bin 5mb:5242880:5mb.jpg 40mb:41943040:40mb.mp4 100mb:104857600:100mb.mp4; do
    label=${spec%%:*}; rest=${spec#*:}; size=${rest%%:*}; name=${rest#*:}
    say "making $name ($size bytes) in s3://$BUCKET"
    head -c "$size" /dev/urandom > "$work/$name"
    sum=$(sha256_of "$work/$name")
    # Each parallel run has its own keys, so one run never overwrites another's file.
    key=${RUN_ID:+$RUN_ID/}$name
    docker cp "$work/$name" "local-localstack:/tmp/$PFX-$name" >/dev/null
    aws_in awslocal s3 cp "/tmp/$PFX-$name" "s3://$BUCKET/$key" --only-show-errors
    docker exec local-localstack rm -f "/tmp/$PFX-$name"
    rm -f "$work/$name"
    # Signed for the host the replicas use (local-localstack:4566). Signing needs no network. GET only, like a real pre-signed link.
    url=$(aws_in sh -c "aws configure set default.s3.signature_version s3v4 && aws --endpoint-url '$S3_ENDPOINT' s3 presign 's3://$BUCKET/$key' --expires-in 86400")
    entries="$entries${entries:+,}\"$label\":{\"name\":\"$name\",\"size\":$size,\"sha256\":\"$sum\",\"url\":\"$url\"}"
  done
  if [ -n "$BIG_FILE" ]; then
    # Streamed through stdin: no copy is kept on the host or in the container. The object is removed at cleanup.
    name=$(basename "$BIG_FILE")
    big_key="big${RUN_ID:+-$RUN_ID}/$name"
    size=$(wc -c < "$BIG_FILE" | tr -d ' ')
    case $(printf '%s' "$name" | tr '[:upper:]' '[:lower:]') in
      *.mp4) type=video/mp4 ;; *.mov) type=video/quicktime ;; *.jpg|*.jpeg) type=image/jpeg ;; *.pdf) type=application/pdf ;;
      *) type=application/octet-stream ;;
    esac
    say "streaming $name ($size bytes) to s3://$BUCKET/$big_key"
    sum=$(sha256_of "$BIG_FILE")
    docker exec -i -e AWS_ACCESS_KEY_ID=test -e AWS_SECRET_ACCESS_KEY=test -e AWS_DEFAULT_REGION=us-east-1 local-localstack \
      awslocal s3 cp - "s3://$BUCKET/$big_key" --content-type "$type" --only-show-errors < "$BIG_FILE"
    url=$(aws_in sh -c "aws configure set default.s3.signature_version s3v4 && aws --endpoint-url '$S3_ENDPOINT' s3 presign 's3://$BUCKET/$big_key' --expires-in 86400")
    entries="$entries${entries:+,}\"big\":{\"name\":\"$name\",\"size\":$size,\"sha256\":\"$sum\",\"type\":\"$type\",\"url\":\"$url\"}"
  fi
  # host_endpoint: the same S3 as the test runner (and the mock acting as Instagram) reach it, for the links signed for S3_ENDPOINT.
  printf '{"localstack":true,"s3_endpoint":"%s","host_endpoint":"http://127.0.0.1:4566","bucket":"%s","chunk_mb":%s,"transfer_timeout_seconds":%s,"files":{%s}}\n' \
    "$S3_ENDPOINT" "$BUCKET" "${CHUNK_MB:-1}" "${TRANSFER_TIMEOUT_SECONDS:-1200}" "$entries" > "$files_json"
else
  printf '{"localstack":false,"chunk_mb":%s,"transfer_timeout_seconds":%s,"files":{}}\n' "${CHUNK_MB:-1}" "${TRANSFER_TIMEOUT_SECONDS:-1200}" > "$files_json"
fi

# ---- 6. the suite (the mock starts inside it, on port $MOCK_PORT) ---------------------------------------------------------
say "running the suite: $db, $replicas replica(s), mock on $MOCK_PORT"
set +e
gradle :api-test:test \
  "-PbaseUrl=${urls%%,*}" "-PreplicaUrls=$urls" "-Preplicas=$replicas" "-PreplicaContainers=$names" \
  "-PtestFiles=$files_json" "-PmockPort=$MOCK_PORT" "-PapiKey=$API_KEY" "-Pfeatures=${FEATURES:-classpath:features}"
rc=$?
set -e
exit $rc

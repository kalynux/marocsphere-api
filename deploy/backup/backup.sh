#!/usr/bin/env bash
# The copy of the database, away from the server, and its restore (launch plan P1.12, D-87).
#
#   backup daily                      wait for BACKUP_AT each day and make a backup (what the container runs)
#   backup now                        make one at once
#   backup list                       the backups that can be restored
#   backup check <name|latest>        opens one with the private key, to its end; changes nothing
#   backup restore <name>             into an empty database; asks for the private key
#   backup restore --replace <name>   the same, and first deletes what the database holds
#   backup new-key                    a new pair of keys (needs no setting)
#
# Settings: .env.example beside this file. How to restore: ../README.md, "Restoring a backup".
set -euo pipefail

export JOB=database-backup # its name in job_runs: Job.DATABASE_BACKUP in the API
export DATABASE=${DATABASE:-marocsphere}
MONGO_URI=${MONGO_URI:-mongodb://mongo:27017/?replicaSet=rs0}
RETRY_SECONDS=1800
WORK=/work
export HOME=$WORK

log() { printf '%s %s\n' "$(date -u +%FT%TZ)" "$*"; }
die() { log "ERROR $*" >&2; exit 1; }
mongo() { mongosh "$MONGO_URI" --quiet --norc --eval "const d = db.getSiblingDB(process.env.DATABASE); $1"; }

# How the last run went, where the API reads it as for every job (D-85) and warns the owner.
record() { # lastStartedAt | lastSuccessAt | lastFailureAt
  FIELD=$1 mongo 'const now = new Date();
    d.job_runs.updateOne({ _id: process.env.JOB },
      { $set: { [process.env.FIELD]: now }, $setOnInsert: { watchedSince: now } }, { upsert: true });' > /dev/null
}

# How many documents people's work left. What the API writes by itself in a new, empty database does not count:
# such a database is never saved (its copy would become the newest one), and a backup may be restored over it.
data() {
  mongo 'const own = ["schema_migrations", "job_runs", "shedlock", "fx_rates", "rate_limits", "login_attempts", "token_blacklist", "interest_groups"];
    print(d.getCollectionNames().filter(c => !own.includes(c)).reduce((sum, c) => sum + d.getCollection(c).countDocuments(), 0))'
}

need_bucket() {
  local name
  for name in BACKUP_R2_ENDPOINT BACKUP_R2_BUCKET BACKUP_R2_ACCESS_KEY_ID BACKUP_R2_SECRET_ACCESS_KEY; do
    [ -n "${!name:-}" ] || die "$name is not set (File Mount backup/.env)"
  done
  # `store:` for rclone. Its key may only touch objects: rclone must not try to look at or make the bucket.
  export RCLONE_CONFIG=/dev/null RCLONE_CONFIG_STORE_TYPE=s3 RCLONE_CONFIG_STORE_PROVIDER=Cloudflare \
    RCLONE_CONFIG_STORE_NO_CHECK_BUCKET=true RCLONE_CONFIG_STORE_ENDPOINT="$BACKUP_R2_ENDPOINT" \
    RCLONE_CONFIG_STORE_ACCESS_KEY_ID="$BACKUP_R2_ACCESS_KEY_ID" \
    RCLONE_CONFIG_STORE_SECRET_ACCESS_KEY="$BACKUP_R2_SECRET_ACCESS_KEY"
  BUCKET=store:$BACKUP_R2_BUCKET
}

names() { rclone lsf --files-only "$BUCKET/$1/" | sort; } # daily | monthly

ended() {
  local code=$?
  rm -f "$WORK"/*.age
  if [ "$code" -ne 0 ]; then
    log "ERROR the backup failed" >&2
    record lastFailureAt || log "ERROR the failure could not be written in the database" >&2
  fi
}

now() {
  [ "$(data)" != 0 ] || die "the database is empty: there is nothing to save"
  trap ended EXIT
  record lastStartedAt
  need_bucket
  case ${BACKUP_PUBLIC_KEY:-} in
    age1*) ;;
    AGE-SECRET-KEY-*) die "BACKUP_PUBLIC_KEY holds the PRIVATE key: take it off this server and make a new pair" ;;
    *) die "BACKUP_PUBLIC_KEY is not set, or is not a public key (age1...)" ;;
  esac

  local name file months
  name=$(date -u +%Y-%m-%dT%H-%M-%SZ).archive.gz.age
  file=$WORK/$name
  # The whole server with the writes made meanwhile (--oplog): one moment in time. Never readable on the disk.
  # Sent only once complete: a dump that stops half-way must not look like a backup.
  mongodump --uri="$MONGO_URI" --oplog --archive --gzip 2> "$WORK/tool.log" | age -r "$BACKUP_PUBLIC_KEY" > "$file" || {
    tail -5 "$WORK/tool.log" >&2
    die "the copy stopped half-way"
  }
  # rclone checks the copy that arrived: its size and its checksum.
  rclone copyto "$file" "$BUCKET/daily/$name"
  months=$(names monthly)
  if ! grep -q "^${name:0:7}" <<< "$months"; then
    rclone copyto "$file" "$BUCKET/monthly/$name"
    log "kept as the backup of the month too"
  fi
  record lastSuccessAt
  log "backup made: daily/$name, $(stat -c %s "$file") bytes"
}

daily() {
  local at=${BACKUP_AT:-02:30} offset slot last wait empty=
  [[ $at =~ ^([01][0-9]|2[0-3]):[0-5][0-9]$ ]] || die "BACKUP_AT must be a time such as 02:30 (UTC)"
  offset=$((10#${at%:*} * 3600 + 10#${at#*:} * 60))
  trap 'exit 0' TERM INT
  log "one backup a day at $at UTC"
  while true; do
    # The last time a backup was due. One missed while this container was away is made at once.
    slot=$((($(date +%s) - offset) / 86400 * 86400 + offset))
    last=$(mongo 'const run = d.job_runs.findOne({ _id: process.env.JOB });
      print(run && run.lastSuccessAt ? Math.floor(run.lastSuccessAt / 1000) : 0)') || last=
    if [ -z "$last" ]; then
      log "the database does not answer"
      wait=60
    elif [ "$last" -ge "$slot" ]; then
      wait=$((slot + 86400 - $(date +%s)))
    elif [ "$(data)" = 0 ]; then
      [ -n "$empty" ] || log "the database is empty: waiting for something to save"
      empty=told
      wait=60
    elif "$0" now; then
      continue
    else
      log "trying again in $RETRY_SECONDS seconds"
      wait=$RETRY_SECONDS
    fi
    sleep "$((wait > 0 ? wait : 1))" & # in the background, or a stop would wait for it
    wait $!
  done
}

# Brings one backup here, still encrypted, and opens it once to its end.
fetch() { # name, or latest; leaves NAME and the function `open`
  NAME=$1
  if [ "$NAME" = latest ]; then
    NAME=daily/$(names daily | tail -1)
  fi
  [[ $NAME == */*.age ]] || die "no such backup: $NAME"
  if [ -z "${BACKUP_PRIVATE_KEY:-}" ]; then
    [ -t 0 ] || die "BACKUP_PRIVATE_KEY is not set, and nobody is there to type it"
    read -rsp "Private key (AGE-SECRET-KEY-...): " BACKUP_PRIVATE_KEY
    echo
  fi
  trap 'rm -f "$WORK"/*.age' EXIT
  open() { age -d -i <(printf '%s\n' "$BACKUP_PRIVATE_KEY") "$WORK/restore.age"; }
  log "fetching $NAME"
  rclone copyto "$BUCKET/$NAME" "$WORK/restore.age"
  open | gzip -t || die "this key does not open $NAME, or the copy is damaged: nothing was changed"
}

check() {
  [ -n "${1:-}" ] || die "which backup? 'latest', or a name of 'backup list'"
  need_bucket
  fetch "$1"
  log "this key opens $NAME, and it is whole"
}

restore() {
  local replace=no
  if [ "${1:-}" = --replace ]; then
    replace=yes
    shift
  fi
  # Never 'latest': it may be the copy of the damaged data, made a minute ago.
  [[ ${1:-} == */*.age ]] || die "which backup? Give the exact name, from 'backup list'"
  need_bucket
  local documents
  documents=$(data)
  if [ "$documents" != 0 ] && [ $replace = no ]; then
    die "the database holds $documents documents: nothing was changed. To delete them first: restore --replace"
  fi

  # Before anything is deleted: a wrong key or a damaged copy stops here.
  fetch "$1"
  [ "$documents" = 0 ] || log "deleting the $documents documents of the database"
  mongo 'd.dropDatabase()' > /dev/null
  open | mongorestore --uri="$MONGO_URI" --archive --gzip --oplogReplay --stopOnError 2> "$WORK/tool.log" || {
    tail -5 "$WORK/tool.log" >&2
    die "the restore stopped half-way: the database is NOT complete. Run it again with --replace"
  }
  log "restored $NAME: $(data) documents"
}

case "${1:-}" in
  daily) daily ;;
  now) now ;;
  list)
    need_bucket
    names daily | sed 's|^|daily/|'
    names monthly | sed 's|^|monthly/|'
    ;;
  check) check "${2:-}" ;;
  restore)
    shift
    restore "$@"
    ;;
  new-key) age-keygen 2> /dev/null ;;
  *)
    sed -n '2,12p' "$0"
    exit 2
    ;;
esac

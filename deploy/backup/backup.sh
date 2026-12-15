#!/usr/bin/env bash
# Tägliche Datensicherung (pg_dump, Custom-Format, enthält auch alle Dokumente) mit Aufbewahrungsfrist.
#   backup.sh once      – sofort sichern
#   backup.sh loop      – täglich um $BACKUP_AT (Container-Modus)
#   backup.sh restore F – Sicherung F in eine LEERE Datenbank einspielen
set -euo pipefail
DIR=/backups
KEEP=${BACKUP_KEEP_DAYS:-14}

once() {
  local f="$DIR/energieportal-$(date +%Y%m%d-%H%M%S).dump"
  pg_dump --format=custom --compress=9 --no-owner --file="$f.tmp"
  pg_restore --list "$f.tmp" > /dev/null          # Sicherung lesbar?
  mv "$f.tmp" "$f"
  sha256sum "$f" > "$f.sha256"
  find "$DIR" -name 'energieportal-*.dump*' -mtime +"$KEEP" -delete
  echo "$(date -Is) Sicherung OK: $f ($(du -h "$f" | cut -f1))"
}

case "${1:-once}" in
  once) once ;;
  loop)
    while true; do
      now=$(date +%s); at=$(date -d "today ${BACKUP_AT:-02:30}" +%s)
      [ "$at" -le "$now" ] && at=$(date -d "tomorrow ${BACKUP_AT:-02:30}" +%s)
      sleep $((at - now))
      once || echo "$(date -Is) Sicherung FEHLGESCHLAGEN" >&2
    done ;;
  restore)
    f=${2:?Datei angeben}
    sha256sum -c "$f.sha256"
    pg_restore --no-owner --exit-on-error --dbname="$PGDATABASE" "$f"
    echo "Wiederherstellung abgeschlossen." ;;
  *) echo "Unbekannter Befehl" >&2; exit 2 ;;
esac

#!/bin/sh
set -eu

: "${PGHOST:?Informe PGHOST}"
: "${PGUSER:?Informe PGUSER}"
: "${PGPASSWORD:?Informe PGPASSWORD}"
: "${PGDATABASE:?Informe PGDATABASE}"
: "${S3_ENDPOINT:?Informe S3_ENDPOINT}"
: "${BACKUP_BUCKET:?Informe BACKUP_BUCKET}"
: "${AWS_ACCESS_KEY_ID:?Informe AWS_ACCESS_KEY_ID}"
: "${AWS_SECRET_ACCESS_KEY:?Informe AWS_SECRET_ACCESS_KEY}"

export AWS_DEFAULT_REGION="${AWS_DEFAULT_REGION:-auto}"
KEEP_DAYS="${BACKUP_KEEP_DAYS:-30}"
PREFIX="${BACKUP_PREFIX:-postgres/}"
NAME="questiverso-$(date -u +%Y-%m-%dT%H-%M-%SZ).dump"
FILE="/tmp/$NAME"

pg_dump --format=custom --compress=9 --no-owner --no-privileges --file="$FILE"
pg_restore --list "$FILE" > /dev/null
aws s3 cp "$FILE" "s3://$BACKUP_BUCKET/$PREFIX$NAME" --endpoint-url "$S3_ENDPOINT" --only-show-errors
SIZE=$(wc -c < "$FILE")
rm -f "$FILE"
echo "Backup enviado: $PREFIX$NAME ($SIZE bytes)"

LIMIT=$(date -u -d "@$(( $(date -u +%s) - KEEP_DAYS * 86400 ))" +%Y-%m-%dT%H-%M-%SZ)
aws s3 ls "s3://$BACKUP_BUCKET/$PREFIX" --endpoint-url "$S3_ENDPOINT" | awk '{print $4}' | while read -r OLD; do
  STAMP=$(echo "$OLD" | sed -n 's/^questiverso-\(.*\)\.dump$/\1/p')
  if [ -n "$STAMP" ] && [ "$OLD" != "$NAME" ] && [ "$STAMP" \< "$LIMIT" ]; then
    aws s3 rm "s3://$BACKUP_BUCKET/$PREFIX$OLD" --endpoint-url "$S3_ENDPOINT" --only-show-errors
    echo "Backup antigo apagado: $OLD"
  fi
done

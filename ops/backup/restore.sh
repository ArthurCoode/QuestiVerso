#!/bin/sh
set -eu

: "${PGHOST:?Informe PGHOST do banco que vai RECEBER a cópia}"
: "${PGUSER:?Informe PGUSER}"
: "${PGPASSWORD:?Informe PGPASSWORD}"
: "${PGDATABASE:?Informe PGDATABASE}"
: "${S3_ENDPOINT:?Informe S3_ENDPOINT}"
: "${BACKUP_BUCKET:?Informe BACKUP_BUCKET}"

export AWS_DEFAULT_REGION="${AWS_DEFAULT_REGION:-auto}"
PREFIX="${BACKUP_PREFIX:-postgres/}"
NAME="${1:-}"

if [ -z "$NAME" ]; then
  NAME=$(aws s3 ls "s3://$BACKUP_BUCKET/$PREFIX" --endpoint-url "$S3_ENDPOINT" | awk '{print $4}' | grep '^questiverso-.*\.dump$' | sort | tail -n 1)
fi
if [ -z "$NAME" ]; then
  echo "Nenhum backup encontrado em $PREFIX" >&2
  exit 1
fi

if [ "${CONFIRM_RESTORE:-}" != "$PGDATABASE" ]; then
  echo "A restauração apaga e recria as tabelas de $PGDATABASE em $PGHOST." >&2
  echo "Para confirmar, rode de novo com CONFIRM_RESTORE=$PGDATABASE" >&2
  exit 1
fi

FILE="/tmp/$NAME"
aws s3 cp "s3://$BACKUP_BUCKET/$PREFIX$NAME" "$FILE" --endpoint-url "$S3_ENDPOINT" --only-show-errors
pg_restore --clean --if-exists --no-owner --no-privileges --exit-on-error --dbname="$PGDATABASE" "$FILE"
rm -f "$FILE"
echo "Banco $PGDATABASE restaurado a partir de $NAME"

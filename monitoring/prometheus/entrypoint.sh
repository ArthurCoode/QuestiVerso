#!/bin/sh
set -eu

: "${METRICS_TOKEN:?Defina METRICS_TOKEN, o mesmo valor configurado no backend}"
: "${BACKEND_METRICS_TARGET:?Defina BACKEND_METRICS_TARGET, ex.: host.docker.internal:8080}"
: "${SITE_HEALTH_URL:?Defina SITE_HEALTH_URL, ex.: https://questi-verso.vercel.app/api/system/health}"

printf '%s' "$METRICS_TOKEN" > /tmp/metrics-token
sed \
  -e "s|__ENVIRONMENT__|${MONITORING_ENVIRONMENT:-local}|" \
  -e "s|__BACKEND_SCHEME__|${BACKEND_METRICS_SCHEME:-http}|" \
  -e "s|__BACKEND_TARGET__|${BACKEND_METRICS_TARGET}|" \
  -e "s|__SITE_HEALTH_URL__|${SITE_HEALTH_URL}|" \
  -e "s|__BLACKBOX_TARGET__|${BLACKBOX_TARGET:-blackbox:9115}|" \
  /etc/prometheus/prometheus.yml.template > /tmp/prometheus.yml

exec /bin/prometheus \
  --config.file=/tmp/prometheus.yml \
  --storage.tsdb.path=/prometheus \
  --storage.tsdb.retention.time="${PROMETHEUS_RETENTION:-30d}" \
  --web.listen-address=":${PORT:-9090}"

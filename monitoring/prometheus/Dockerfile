FROM prom/prometheus:v3.17.0
COPY prometheus.yml.template entrypoint.sh /etc/prometheus/
ENTRYPOINT ["/bin/sh", "/etc/prometheus/entrypoint.sh"]

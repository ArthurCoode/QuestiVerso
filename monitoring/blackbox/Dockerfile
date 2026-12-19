FROM prom/blackbox-exporter:v0.30.0
COPY blackbox.yml /etc/blackbox_exporter/config.yml
CMD ["--config.file=/etc/blackbox_exporter/config.yml", "--web.listen-address=:9115"]

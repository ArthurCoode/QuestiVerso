FROM grafana/grafana:13.4.0
COPY provisioning /etc/grafana/provisioning
COPY dashboards /etc/grafana/dashboards
ENV GF_USERS_ALLOW_SIGN_UP=false \
    GF_AUTH_ANONYMOUS_ENABLED=false \
    GF_ANALYTICS_REPORTING_ENABLED=false \
    GF_ANALYTICS_CHECK_FOR_UPDATES=false \
    GF_NEWS_NEWS_FEED_ENABLED=false \
    GF_PLUGINS_PREINSTALL_DISABLED=true \
    GF_DATE_FORMATS_DEFAULT_TIMEZONE=America/Sao_Paulo \
    GF_USERS_DEFAULT_LANGUAGE=pt-BR \
    GF_DASHBOARDS_DEFAULT_HOME_DASHBOARD_PATH=/etc/grafana/dashboards/questiverso.json \
    GF_SMTP_ENABLED=true \
    GF_SMTP_HOST=smtp.resend.com:587 \
    GF_SMTP_USER=resend \
    GF_SMTP_STARTTLS_POLICY=MandatoryStartTLS \
    GF_SMTP_FROM_NAME="Monitor do QuestiVerso"

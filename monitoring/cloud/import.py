import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

try:
    import yaml
except ImportError:
    sys.exit("Instale o PyYAML antes: python -m pip install pyyaml")

HERE = Path(__file__).resolve().parent
GRAFANA = HERE.parent / "grafana"
FOLDER_UID = "questiverso"
FOLDER_TITLE = "QuestiVerso"
GROUP = "QuestiVerso"
LOCAL_DATASOURCE = "prometheus"
BACKEND_UP = 'max(up{job="questiverso-backend"})'
BACKEND_SEEN = 'clamp_max(count(process_uptime_seconds{job="questiverso-backend"}), 1)'


def setting(name):
    value = os.environ.get(name, "").strip()
    if not value:
        sys.exit(f"Defina {name} antes de rodar (veja docs/operacao.md, seção Grafana Cloud).")
    return value


URL = setting("GRAFANA_URL").rstrip("/")
TOKEN = setting("GRAFANA_TOKEN")
ALERT_EMAIL = setting("ALERT_EMAIL")


def call(method, path, body=None, allow=()):
    data = None if body is None else json.dumps(body).encode("utf-8")
    request = urllib.request.Request(URL + path, data=data, method=method)
    request.add_header("Authorization", "Bearer " + TOKEN)
    request.add_header("Content-Type", "application/json")
    request.add_header("Accept", "application/json")
    request.add_header("X-Disable-Provenance", "true")
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            text = response.read().decode("utf-8")
            return response.status, json.loads(text) if text else None
    except urllib.error.HTTPError as error:
        text = error.read().decode("utf-8", "replace")
        if error.code in allow:
            return error.code, text
        sys.exit(f"{method} {path} falhou com {error.code}: {text}")


def cloud_datasource():
    _, sources = call("GET", "/api/datasources")
    prometheus = [source for source in sources if source.get("type") == "prometheus"]
    hosted = [source for source in prometheus if source.get("name", "").endswith("-prom")]
    chosen = (hosted or prometheus or [None])[0]
    if chosen is None:
        sys.exit("Nenhuma fonte de dados Prometheus encontrada no Grafana.")
    print(f"Fonte de dados: {chosen['name']} ({chosen['uid']})")
    return chosen["uid"]


def swap_datasource(node, uid):
    if isinstance(node, dict):
        return {key: (uid if key in ("uid", "datasourceUid") and value == LOCAL_DATASOURCE else swap_datasource(value, uid))
                for key, value in node.items()}
    if isinstance(node, list):
        return [swap_datasource(item, uid) for item in node]
    return node


def ensure_folder():
    status, _ = call("GET", f"/api/folders/{FOLDER_UID}", allow=(404,))
    if status == 404:
        call("POST", "/api/folders", {"uid": FOLDER_UID, "title": FOLDER_TITLE})
        print("Pasta QuestiVerso criada")


def import_dashboard(uid):
    dashboard = json.loads((GRAFANA / "dashboards" / "questiverso.json").read_text(encoding="utf-8"))
    dashboard = swap_datasource(dashboard, uid)
    dashboard["id"] = None
    call("POST", "/api/dashboards/db", {"dashboard": dashboard, "folderUid": FOLDER_UID, "overwrite": True})
    print("Painel QuestiVerso importado")


def import_contact_point():
    provisioned = yaml.safe_load((GRAFANA / "provisioning" / "alerting" / "contact-points.yaml").read_text(encoding="utf-8"))
    point = provisioned["contactPoints"][0]
    receiver = point["receivers"][0]
    body = {
        "uid": receiver["uid"],
        "name": point["name"],
        "type": receiver["type"],
        "settings": {**receiver["settings"], "addresses": ALERT_EMAIL},
        "disableResolveMessage": receiver.get("disableResolveMessage", False),
    }
    status, _ = call("POST", "/api/v1/provisioning/contact-points", body, allow=(400, 409, 500))
    if status != 202 and status != 200:
        call("PUT", f"/api/v1/provisioning/contact-points/{receiver['uid']}", body)
    policy = provisioned["policies"][0]
    routes = [{"receiver": route["receiver"], "object_matchers": route["object_matchers"],
               "repeat_interval": route.get("repeat_interval")} for route in policy.get("routes", [])]
    call("PUT", "/api/v1/provisioning/policies", {
        "receiver": policy["receiver"],
        "group_by": policy["group_by"],
        "group_wait": policy["group_wait"],
        "group_interval": policy["group_interval"],
        "repeat_interval": policy["repeat_interval"],
        "routes": routes,
    })
    print(f"Alertas vão para {ALERT_EMAIL}")


def cloud_rule(rule, uid):
    rule = swap_datasource(rule, uid)
    for query in rule["data"]:
        model = query.get("model", {})
        if model.get("expr") == BACKEND_UP:
            model["expr"] = BACKEND_SEEN
    body = {key: value for key, value in rule.items() if key != "orgId"}
    body["folderUID"] = FOLDER_UID
    body["ruleGroup"] = GROUP
    return body


def import_rules(uid):
    provisioned = yaml.safe_load((GRAFANA / "provisioning" / "alerting" / "rules.yaml").read_text(encoding="utf-8"))
    group = provisioned["groups"][0]
    for rule in group["rules"]:
        body = cloud_rule(rule, uid)
        status, _ = call("POST", "/api/v1/provisioning/alert-rules", body, allow=(400, 409))
        if status not in (200, 201):
            call("PUT", f"/api/v1/provisioning/alert-rules/{body['uid']}", body)
    seconds = int(str(group.get("interval", "1m")).rstrip("m")) * 60
    call("PUT", f"/api/v1/provisioning/folder/{FOLDER_UID}/rule-groups/{GROUP}", {
        "title": GROUP, "folderUid": FOLDER_UID, "interval": seconds,
        "rules": [cloud_rule(rule, uid) for rule in group["rules"]],
    })
    print(f"{len(group['rules'])} alertas importados")


def main():
    uid = cloud_datasource()
    ensure_folder()
    import_dashboard(uid)
    import_contact_point()
    import_rules(uid)
    print("Pronto. Abra Dashboards > QuestiVerso e Alerting > Alert rules no Grafana Cloud.")


if __name__ == "__main__":
    main()

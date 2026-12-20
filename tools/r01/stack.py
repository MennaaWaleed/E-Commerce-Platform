"""Generate a disposable Compose project. Never attach to a running store."""
import json
import secrets
import subprocess
from pathlib import Path
from urllib.request import ProxyHandler, build_opener, Request

ROOT = Path(__file__).resolve().parents[2]
HTTP = build_opener(ProxyHandler({}))


def health(command):
    return {"test": ["CMD-SHELL", command], "interval": "3s", "timeout": "5s", "retries": 50}


def service_graph():
    password = secrets.token_hex(18)
    files = {"faults": ("tools/r01/proxy.py", "/proxy.py")}
    services = {
        "rabbitmq": {
            "image": "rabbitmq:3.13-management-alpine",
            "environment": {"RABBITMQ_DEFAULT_USER": "r01", "RABBITMQ_DEFAULT_PASS": password,
                            "RABBITMQ_SERVER_ADDITIONAL_ERL_ARGS": "+S 2:2"},
            "healthcheck": health("rabbitmq-diagnostics -q ping"),
        },
        "mailpit": {"image": "axllent/mailpit:v1.21"},
        "faults": {
            "image": "python:3.12-alpine", "command": ["python", "-B", "/proxy.py"],
            "ports": ["127.0.0.1::8080"],
        },
    }
    urls = {name.upper() + "_SERVICE_URL": f"http://{name}-service:{port}"
            for port, name in enumerate(["user", "product", "inventory", "order"], 8081)}
    for port, name in enumerate(["gateway", "user", "product", "inventory", "order", "email"], 8080):
        gateway = name == "gateway"
        module = "api-gateway" if gateway else name + "-service"
        jars = list((ROOT / "services" / module / "target").glob("*.jar"))
        if len(jars) != 1:
            raise RuntimeError(f"Package {module} with Maven first. Expected one jar.")
        env = {"SERVER_PORT": str(port), "JWT_JWK_SET_URI": urls["USER_SERVICE_URL"] + "/.well-known/jwks.json"}
        deps = []
        if not gateway:
            db = name + "-db"
            credentials = {"NAME": name + "_db", "USER": "r01", "PASSWORD": password}
            services[db] = {
                "image": "postgres:16-alpine",
                "environment": {"POSTGRES_DB": credentials["NAME"], "POSTGRES_USER": "r01",
                                "POSTGRES_PASSWORD": password},
                "healthcheck": health(f"pg_isready -U r01 -d {name}_db"),
                "command": ["postgres", "-c", "shared_buffers=16MB"],
            }
            env.update({name.upper() + "_DB_" + k: v for k, v in
                        dict(credentials, HOST=db, PORT="5432").items()})
            deps.append(db)
        if name in ("user", "inventory", "order", "email"):
            env.update(RABBITMQ_HOST="rabbitmq", RABBITMQ_USER="r01", RABBITMQ_PASSWORD=password)
            deps.append("rabbitmq")
        if name == "product":
            env.update(INVENTORY_SERVICE_URL=urls["INVENTORY_SERVICE_URL"])
        if name == "email":
            env.update(MAIL_HOST="mailpit", MAIL_PORT="1025")
        if name == "order":
            env.update(PRODUCT_SERVICE_URL=urls["PRODUCT_SERVICE_URL"], INVENTORY_SERVICE_URL="http://faults:8080")
        if gateway:
            env.update(urls)
            deps.extend(["user-service", "inventory-service", "order-service", "product-service"])
        files[module] = (jars[0].relative_to(ROOT).as_posix(), "/app.jar")
        services[module] = {
            "image": "eclipse-temurin:17-jre-alpine",
            "command": ["java", "-XX:ActiveProcessorCount=2", "-XX:TieredStopAtLevel=1",
                        "-Xmx128m", "-jar", "/app.jar", "--spring.datasource.hikari.maximum-pool-size=4"],
            "environment": env,
            "depends_on": {s: {"condition": "service_healthy"} for s in deps},
            "healthcheck": health(f"wget -qO- http://127.0.0.1:{port}/actuator/health | grep -q UP"),
        }
        if gateway:
            services[module]["ports"] = ["127.0.0.1::8080"]
    return services, files


class Stack:
    def __init__(self):
        self.project = "kinetic-r01-" + secrets.token_hex(6)
        services, self.files = service_graph()
        self.config = json.dumps({"services": services})

    def compose(self, *args, quiet=True):
        result = subprocess.run(
            ["docker", "compose", "--progress", "quiet", "-p", self.project, "-f", "-", *args],
            cwd=ROOT, input=self.config, text=True, encoding="utf8",
            stdout=subprocess.PIPE if quiet else None, check=True,
        )
        return result.stdout.strip() if quiet else None

    def __enter__(self):
        print("Starting", self.project, flush=True)
        try:
            self.compose("create")
            for service, (source, dest) in self.files.items():
                self.compose("cp", source, f"{service}:{dest}")
            self.compose("up", "-d", "--no-recreate", "--wait", "--wait-timeout", "240")
            self.gateway = self.endpoint("api-gateway")
            self.proxy = self.endpoint("faults")
            return self
        except BaseException:
            self.close()
            raise

    def endpoint(self, service):
        addr = self.compose("port", service, "8080")
        if not addr.startswith("127.0.0.1:"):
            raise RuntimeError("Expected a loopback-only port")
        return "http://" + addr

    def sql(self, service, query):
        return self.compose("exec", "-T", service, "psql", "-XAtq", "-v", "ON_ERROR_STOP=1",
                            "-U", "r01", "-d", service.split("-")[0] + "_db", "-c", query)

    def fault(self, mode=None):
        request = Request(self.proxy + ("/mode/" + mode if mode else "/stats"),
                          method="POST" if mode else "GET")
        with HTTP.open(request, timeout=5) as response:
            if not mode:
                return json.load(response)

    def close(self):
        self.compose("down", "-v", "--timeout", "4")
        print("Removed", self.project, flush=True)

    def __exit__(self, *exc):
        self.close()

"""Inventory fault injector for the isolated R01 Compose network only."""

import json
from http.client import HTTPConnection, HTTPException
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import Lock


class Scenario:
    def __init__(self, mode):
        self.mode = mode
        self.counts = dict(reserved=0, dropped=0, blocked=0, released=0)


lock = Lock()
scenario = Scenario("normal")
routes = {f"/internal/inventory/{op}": op for op in ("availability", "reserve", "release")}


class Handler(BaseHTTPRequestHandler):
    timeout = 10

    def reply(self, status, data, content_type="application/json"):
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path != "/stats":
            return self.send_error(404)
        with lock:
            data = json.dumps(scenario.counts).encode()
        self.reply(200, data)

    def body(self):
        # Spring's streaming RestClient can send JSON without Content-Length.
        if self.headers.get("Transfer-Encoding", "").lower() != "chunked":
            return self.rfile.read(int(self.headers.get("Content-Length", 0)))
        data = bytearray()
        while True:
            size = int(self.rfile.readline(256).split(b";", 1)[0], 16)
            if size == 0:
                self.rfile.readline()
                return bytes(data)
            data.extend(self.rfile.read(size))
            if self.rfile.read(2) != b"\r\n":
                raise ValueError("Invalid chunk")

    def do_POST(self):
        global scenario
        if self.path in ("/mode/normal", "/mode/drop", "/mode/release"):
            with lock:
                scenario = Scenario(self.path.split("/")[-1])
            return self.reply(200, b"{}")

        op = routes.get(self.path)
        if not op:
            return self.send_error(404)
        try:
            payload = self.body()
        except ValueError:
            return self.send_error(400)

        # In-flight requests retain the scenario they started in, even after a reset.
        with lock:
            current = scenario
            blocked = op == "release" and current.mode == "release"
            if blocked:
                current.counts["blocked"] += 1
        if blocked:
            return self.reply(503, b'{"code":"R01_RELEASE_BLOCKED"}')

        upstream = HTTPConnection("inventory-service", 8083, timeout=5)
        try:
            upstream.request("POST", self.path, payload, {"Content-Type": "application/json"})
            response = upstream.getresponse()
            data = response.read()
        except (OSError, HTTPException):
            return self.reply(502, b'{"code":"R01_UPSTREAM_ERROR"}')
        finally:
            upstream.close()

        # Lose only a successful reply after Inventory has finished processing.
        if 200 <= response.status < 300:
            with lock:
                if op == "reserve":
                    current.counts["reserved"] += 1
                    if current.mode == "drop":
                        current.counts["dropped"] += 1
                        self.close_connection = True
                        return
                elif op == "release":
                    current.counts["released"] += 1
        self.reply(response.status, data, response.getheader("Content-Type", "application/json"))


if __name__ == "__main__":
    with ThreadingHTTPServer(("0.0.0.0", 8080), Handler) as server:
        server.serve_forever()

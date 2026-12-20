"""Synthetic data and gateway calls for the disposable R01 stack."""

import json
import secrets
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import ProxyHandler, Request, build_opener
from uuid import UUID, uuid4


class Shop:
    def __init__(self, base, sql):
        url = urlsplit(base)
        if url.scheme != "http" or url.hostname not in {"127.0.0.1", "localhost"}:
            raise ValueError("R01 requires a loopback gateway")
        self.base = base.rstrip("/").removesuffix("/api/v1") + "/api/v1"
        self.sql = sql
        self.users = {}

    def _post(self, path, payload, token=None, key=None, expected=None):
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        if key:
            headers["Idempotency-Key"] = key
        request = Request(self.base + path, json.dumps(payload).encode(), headers)
        try:
            response = build_opener(ProxyHandler({})).open(request, timeout=20)
        except HTTPError as error:
            response = error
        with response:
            status = response.status
            try:
                data = json.load(response)
            except json.JSONDecodeError:
                data = {}
        if expected is not None and status != expected:
            raise RuntimeError(f"Fixture {path} returned HTTP {status} instead of {expected}")
        return status, data

    def customer(self) -> str:
        email = f"r01-{uuid4().hex}@example.test"
        credentials = {"email": email, "password": secrets.token_hex(16) + "Aa1!"}
        self._post("/auth/register", {
            **credentials, "fullName": "Test Customer", "phone": "00000000000"
        }, expected=201)
        # Skip mailbox delivery, then authenticate again for the verified claim.
        self.sql("user-db", f"""
            UPDATE users SET email_verified = TRUE, email_verified_at = NOW()
            WHERE email = '{email}' AND role = 'CUSTOMER';
        """)
        _, session = self._post("/auth/login", credentials, expected=200)
        if not session["user"]["emailVerified"]:
            raise RuntimeError("Fixture customer is unverified")
        token = session["accessToken"]
        self.users[token] = UUID(session["user"]["id"])
        return token

    def product(self, stock: int) -> str:
        if type(stock) is not int or stock < 0:
            raise ValueError("Expected a nonnegative integer stock quantity")
        category, product = uuid4(), uuid4()
        self.sql("product-db", f"""
            INSERT INTO categories (id, name, slug)
            VALUES ('{category}', 'Test category', 'r01-{category}');
            INSERT INTO products (id, category_id, sku, name, slug, price_amount)
            VALUES ('{product}', '{category}', 'R01-{product}', 'Test item', 'r01-{product}', 100);
        """)
        self.sql("inventory-db", f"""
            INSERT INTO stock_items (product_id, available_qty) VALUES ('{product}', {stock});
        """)
        return str(product)

    def add(self, token, product_id):
        self._post("/cart/items", {"productId": product_id, "quantity": 1}, token, expected=200)

    def checkout(self, token, key) -> tuple[int, dict]:
        address = {
            "fullName": "Test Customer", "phone": "00000000000",
            "street": "1 Test Street", "city": "Alexandria",
        }
        return self._post("/orders/checkout", {"shippingAddress": address}, token, key)

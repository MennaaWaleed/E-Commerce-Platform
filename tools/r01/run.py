"""R01 baseline. A nonzero exit means a broken invariant or a failed test setup."""
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier
from time import monotonic, sleep
from uuid import uuid4

from fixtures import Shop
from stack import Stack


def race(shop, attempts):
    barrier = Barrier(len(attempts), timeout=10)

    def submit(attempt):
        barrier.wait()
        return shop.checkout(*attempt)

    with ThreadPoolExecutor(max_workers=len(attempts)) as pool:
        return list(pool.map(submit, attempts))


def snapshot(stack, product, users):
    owners = ", ".join(f"'{user}'" for user in users)
    orders, carts = stack.sql("order-db", f"""
        SELECT (SELECT count(*) FROM orders WHERE user_id IN ({owners})),
               (SELECT count(*) FROM cart_items WHERE product_id = '{product}')
    """).split("|")
    qty, deducted, released = stack.sql("inventory-db", f"""
        SELECT s.available_qty, count(*) FILTER (WHERE r.status='DEDUCTED'),
               count(*) FILTER (WHERE r.status='RELEASED')
        FROM stock_items s LEFT JOIN stock_reservation_items i ON i.product_id=s.product_id
        LEFT JOIN stock_reservations r ON r.id=i.reservation_id
        WHERE s.product_id='{product}' GROUP BY s.available_qty
    """).split("|")
    return tuple(map(int, (orders, carts, qty, deducted, released)))


def concurrent(stack, shop, duplicate):
    stock = 2 if duplicate else 1
    product = shop.product(stock)
    first = (shop.customer(), str(uuid4()))
    second = first if duplicate else (shop.customer(), str(uuid4()))
    shop.add(first[0], product)
    if not duplicate:
        shop.add(second[0], product)
    stack.fault("normal")
    replies = race(shop, [first, second])
    codes = sorted(code for code, _ in replies)
    successes = [body for code, body in replies if code == 201]
    conflicts = [body.get("code") for code, body in replies if code == 409]
    if duplicate:
        replay = shop.checkout(*first)
        valid = (codes in ([201, 201], [201, 409]) and conflicts in ([], ["CHECKOUT_IN_PROGRESS"])
                 and replay[0] == 201 and replay[1].get("id")
                 and all(body == replay[1] for body in successes))
        print(" replay", replay[0], "same response", bool(valid), flush=True)
    else:
        valid = codes == [201, 409] and conflicts == ["OUT_OF_STOCK"]
    users = [shop.users[first[0]], shop.users[second[0]]]
    state = snapshot(stack, product, users)
    persisted = stack.sql("order-db", f"""
        SELECT o.id, o.user_id, o.status, i.quantity FROM orders o
        JOIN order_items i ON i.order_id = o.id WHERE i.product_id = '{product}'
    """)
    remaining = stack.sql("order-db", f"""
        SELECT c.user_id, i.quantity FROM carts c
        JOIN cart_items i ON i.cart_id = c.id WHERE i.product_id = '{product}'
    """)
    for user, (code, body) in zip(users, replies):
        if code == 201:
            valid = valid and persisted == f"{body.get('id')}|{user}|CONFIRMED|1"
        elif not duplicate:
            valid = valid and remaining == f"{user}|1"
    print(" HTTP", codes, conflicts, "state", state, flush=True)
    return (valid and all(body.get("status") == "CONFIRMED" for body in successes)
            and state == (1, 0 if duplicate else 1, stock - 1, 1, 0)
            and stack.fault()["reserved"] == 1)


def recovery(stack, shop, mode):
    product = shop.product(1)
    token = shop.customer()
    shop.add(token, product)
    lost = mode == "drop"
    offline = mode == "offline"
    block = mode in ("release", "offline")
    stack.fault("release" if block else mode)
    if not lost:
        # Reject only this test product after Inventory commits. The order and
        # cart transaction must roll back while the reservation is still remote.
        stack.sql("order-db", f"""ALTER TABLE order_items ADD CONSTRAINT r01_reject
                  CHECK (product_id <> '{product}')""")
    try:
        if offline:
            stack.compose("stop", "-t", "8", "rabbitmq")
        code, body = shop.checkout(token, str(uuid4()))
        stats = stack.fault()
    finally:
        if mode != "release":
            stack.fault("normal")
        if not lost:
            stack.sql("order-db", "ALTER TABLE order_items DROP CONSTRAINT r01_reject")
        if offline:
            stack.compose("start", "--wait", "--wait-timeout", "120", "rabbitmq")
    # A timeout is a bounded observation, not proof that no recovery is possible.
    deadline = monotonic() + 15
    expected = (0, 1, 1, 0, 1)
    users = [shop.users[token]]
    state = snapshot(stack, product, users)
    while state != expected and monotonic() < deadline:
        sleep(1)
        state = snapshot(stack, product, users)
    if mode == "release":
        stats = stack.fault()
        stack.fault("normal")
    print(" HTTP", code, body.get("code"), "proxy", stats, "state", state, flush=True)
    injected = (stats["reserved"] == 1 and stats["dropped"] == int(lost)
                and stats["blocked"] == int(block) and stats["released"] == int(not lost and not block))
    expected_error = (503, "INVENTORY_SERVICE_UNAVAILABLE") if lost else (409, "DATA_CONFLICT")
    if not injected:
        raise RuntimeError("Proxy did not observe the expected fault path")
    # A gateway timeout during a broker outage is an observed API failure.
    # Report it alongside the database state and finish the matrix.
    return (code, body.get("code")) == expected_error and state == expected


def main():
    failures = []
    cases = {
        "last unit": (concurrent, False),
        "same key": (concurrent, True),
        "lost reserve reply": (recovery, "drop"),
        "HTTP compensation": (recovery, "normal"),
        "RabbitMQ compensation": (recovery, "release"),
        "both paths down": (recovery, "offline"),
    }
    with Stack() as stack:
        shop = Shop(stack.gateway, stack.sql)
        print("State = orders, remaining cart lines, available, deducted, released")
        for name, (test, argument) in cases.items():
            print(name, flush=True)
            passed = test(stack, shop, argument)
            print(" PASS" if passed else " FAIL", flush=True)
            if not passed:
                failures.append(name)
    print("Failed:", ", ".join(failures) or "none")
    return int(bool(failures))


if __name__ == "__main__":
    raise SystemExit(main())

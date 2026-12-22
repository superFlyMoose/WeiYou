#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成 JMeter 压测 CSV：每行一个 (token, idem) 组合，同一用户的 N 个令牌连续排列。"""
import http.client, json, os, threading, queue, time

HOST, PORT = "localhost", 28020
BASE = "/api"
USERS = int(os.environ.get("BENCH_USERS", "3000"))
PER_USER = int(os.environ.get("BENCH_REPEAT", "5"))
WORKERS = int(os.environ.get("WORKERS", "200"))
OUT = os.environ.get("OUT", os.path.join(os.path.dirname(os.path.abspath(__file__)), "seckill.csv"))

_local = threading.local()


def conn():
    if not hasattr(_local, "c"):
        _local.c = http.client.HTTPConnection(HOST, PORT, timeout=30)
    return _local.c


def req(method, path, params=None, headers=None):
    h = dict(headers or {})
    body = None
    url = path
    if params:
        if method == "GET":
            url += "?" + "&".join("%s=%s" % (k, v) for k, v in params.items())
        else:
            import urllib.parse
            body = urllib.parse.urlencode(params)
            h["Content-Type"] = "application/x-www-form-urlencoded"
    c = conn()
    c.request(method, url, body, h)
    r = c.getresponse()
    raw = r.read()
    try:
        return r.status, json.loads(raw.decode())
    except Exception:
        return r.status, {"raw": raw[:120]}


def jget(d, *ks):
    for k in ks:
        if not isinstance(d, dict):
            return None
        d = d.get(k)
    return d


tasks = queue.Queue()
for i in range(USERS):
    tasks.put(i)
rows = [None] * USERS
lock = threading.Lock()


def work():
    while True:
        try:
            i = tasks.get_nowait()
        except queue.Empty:
            return
        name = "seckill_bench_%d" % i
        req("POST", BASE + "/c/user/register", {"loginName": name, "password": "Bench@123456", "nickName": name})
        _, j = req("POST", BASE + "/c/user/login", {"loginName": name, "password": "Bench@123456"})
        tok = jget(j, "data", "accessToken")
        if not tok:
            with lock:
                rows[i] = []
            continue
        lst = []
        for _ in range(PER_USER):
            _, t = req("GET", BASE + "/c/idempotent/token", headers={"token": tok})
            x = jget(t, "data", "token")
            if x:
                lst.append((tok, x))
        with lock:
            rows[i] = lst


t0 = time.time()
ths = [threading.Thread(target=work) for _ in range(WORKERS)]
[t.start() for t in ths]
[t.join() for t in ths]
n = 0
with open(OUT, "w", encoding="utf-8", newline="") as f:
    f.write("token,idem\n")
    for r in rows:
        for tok, it in r or []:
            f.write("%s,%s\n" % (tok, it))
            n += 1
print("rows=%d users=%d elapsed=%.1fs out=%s" % (n, USERS, time.time() - t0, OUT))

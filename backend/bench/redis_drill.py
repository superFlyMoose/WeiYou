# -*- coding: utf-8 -*-
"""Redis 降级演练脚本。

用法：
  python drill.py prepare <prefix> <n> <csv> [activityId]   登录 n 个用户并各领 1 个幂等令牌，写 token,idem
  python drill.py prepare_same <user> <n> <csv> [activityId] 同一用户领 n 个幂等令牌
  python drill.py fire <csv> [activityId]                  并发提交 CSV 中的每一行
  python drill.py same <csv> [activityId]                  同一用户多请求并发提交
  python drill.py login <user>
  python drill.py one <token> [activityId]
"""
import http.client, json, sys, urllib.parse, concurrent.futures

HOST, PORT = "localhost", 28020
BASE = "/api"
TIMEOUT = 120


def req(method, path, params=None, headers=None):
    h = dict(headers or {})
    body = None
    url = path
    if params:
        if method == "GET":
            url += "?" + urllib.parse.urlencode(params)
        else:
            body = urllib.parse.urlencode(params)
            h["Content-Type"] = "application/x-www-form-urlencoded"
    c = http.client.HTTPConnection(HOST, PORT, timeout=TIMEOUT)
    try:
        c.request(method, url, body, h)
        r = c.getresponse()
        raw = r.read()
        try:
            return r.status, json.loads(raw.decode())
        except Exception:
            return r.status, {"raw": raw.decode()[:200]}
    except Exception as e:
        return -1, {"raw": str(e)}
    finally:
        c.close()


def login(name, pw="Drill@123"):
    req("POST", BASE + "/c/user/register", {"loginName": name, "password": pw, "nickName": name})
    _, j = req("POST", BASE + "/c/user/login", {"loginName": name, "password": pw})
    return j.get("data", {}).get("accessToken")


def idem(token):
    _, j = req("GET", BASE + "/c/idempotent/token", headers={"token": token})
    return j.get("data", {}).get("token")


def seckill(token, idem_token, activity):
    h = {"token": token}
    if idem_token:
        h["Idempotent-Token"] = idem_token
    return req("POST", BASE + "/c/seckill/%s" % activity, headers=h)


def summarize(res):
    codes = {}
    for st, j in res:
        k = (st, j.get("code"), j.get("msg"))
        codes[k] = codes.get(k, 0) + 1
    for k, v in sorted(codes.items(), key=lambda x: -x[1]):
        print("%s %s %s -> %d" % (k[0], k[1], k[2], v))


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "login":
        print(login(sys.argv[2]) or "")
    elif cmd == "one":
        act = sys.argv[3] if len(sys.argv) > 3 else "99005"
        t = sys.argv[2]
        st, j = seckill(t, idem(t), act)
        print(st, json.dumps(j, ensure_ascii=False))
    elif cmd == "prepare":
        prefix, n, out = sys.argv[2], int(sys.argv[3]), sys.argv[4]
        act = sys.argv[5] if len(sys.argv) > 5 else "99005"
        users = ["%s_%d" % (prefix, i) for i in range(n)]
        with concurrent.futures.ThreadPoolExecutor(max_workers=20) as ex:
            tokens = [t for t in ex.map(login, users) if t]
        rows = []
        for t in tokens:
            it = idem(t)
            if it:
                rows.append((t, it))
        with open(out, "w", encoding="utf-8") as f:
            for t, it in rows:
                f.write("%s,%s\n" % (t, it))
        print("prepared %d/%d -> %s" % (len(rows), n, out))
    elif cmd == "prepare_same":
        user, n, out = sys.argv[2], int(sys.argv[3]), sys.argv[4]
        t = login(user)
        rows = []
        for _ in range(n):
            it = idem(t)
            if it:
                rows.append((t, it))
        with open(out, "w", encoding="utf-8") as f:
            for t, it in rows:
                f.write("%s,%s\n" % (t, it))
        print("same user %s prepared %d tokens" % (user, len(rows)))
    elif cmd in ("fire", "same"):
        path = sys.argv[2]
        act = sys.argv[3] if len(sys.argv) > 3 else "99005"
        rows = [line.strip().split(",", 1) for line in open(path, encoding="utf-8") if line.strip()]
        with concurrent.futures.ThreadPoolExecutor(max_workers=50) as ex:
            res = list(ex.map(lambda r: seckill(r[0], r[1], act), rows))
        summarize(res)

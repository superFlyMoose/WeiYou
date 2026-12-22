#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
秒杀压测（多进程 + 延迟分位版）：关闭限流后测真实吞吐门限。

与 seckill_bench.py 的区别：
  1. 抢购阶段用 NPROC 个进程 × WORKERS_PER_PROC 线程，避免单进程 GIL/CPU 争抢把客户端压成瓶颈；
  2. 记录每个请求的端到端延迟，输出 P50/P95/P99；
  3. 吞吐按"墙钟时间"计算，不含注册/令牌阶段。

用法：NPROC=4 WORKERS=50 BENCH_USERS=3000 BENCH_REPEAT=34 python seckill_bench_mp.py
"""
import http.client, urllib.parse, json, concurrent.futures, time, subprocess, sys, os, threading
import multiprocessing as mp

HOST, PORT = "localhost", 28020
BASE = "/api"
ACTIVITY_ID = 99005
USER_COUNT = int(os.environ.get("BENCH_USERS", "3000"))
REPEAT = int(os.environ.get("BENCH_REPEAT", "34"))
STOCK = 200
NPROC = int(os.environ.get("NPROC", "4"))
WORKERS = int(os.environ.get("WORKERS", "50"))
MYSQL = os.environ.get("MYSQL_BIN", r"D:/Dev/Applications/MySQL/MySQL Server 8.0/bin/mysql.exe")
DB_HOST, DB_PORT, PW = "127.0.0.1", "3307", "Root1234"
REDIS_CLI = os.environ.get("REDIS_CLI", r"D:/Dev/Applications/Redis/redis-cli.exe")

_local = threading.local()


def get_conn():
    if not hasattr(_local, "conn") or getattr(_local, "broken", False):
        _local.conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
        _local.broken = False
    return _local.conn


def req(method, path, params=None, headers=None):
    h = dict(headers or {})
    h.setdefault("Connection", "keep-alive")
    url = path
    body = None
    if params:
        if method == "GET":
            url += "?" + urllib.parse.urlencode(params, doseq=True)
        else:
            body = urllib.parse.urlencode(params).encode()
            h.setdefault("Content-Type", "application/x-www-form-urlencoded")
    conn = get_conn()
    try:
        conn.request(method, url, body, h)
        resp = conn.getresponse()
        raw = resp.read()
        status = resp.status
        if (resp.getheader("Connection") or "").lower() == "close":
            _local.broken = True
        try:
            return status, json.loads(raw.decode())
        except Exception:
            return status, {"raw": raw.decode()[:200]}
    except Exception as e:
        _local.broken = True
        return -1, {"raw": str(e)}


def jget(d, *ks):
    for k in ks:
        if not isinstance(d, dict):
            return None
        d = d.get(k)
    return d


def mysql_val(sql):
    out = subprocess.run([MYSQL, "-N", "-B", "-h", DB_HOST, "-P", DB_PORT,
                          "-u", "root", "-p" + PW, "weiyou_mall", "-e", sql],
                         capture_output=True, text=True)
    for line in out.stdout.splitlines():
        line = line.strip()
        if line:
            return line
    return ""


def redis_val(key):
    out = subprocess.run([REDIS_CLI, "-p", "6381", "GET", key], capture_output=True, text=True)
    return out.stdout.strip()


def pct(sorted_vals, p):
    if not sorted_vals:
        return 0.0
    k = int(round((len(sorted_vals) - 1) * p))
    return sorted_vals[k]


# ---------------- 抢购 worker ----------------
def worker(proc_id, items, barrier, outdir):
    lats = []
    codes = {}
    wins = []

    def run_slice(slice_items):
        for token, it in slice_items:
            h = {"token": token}
            if it:
                h["Idempotent-Token"] = it
            t = time.perf_counter()
            c, j = req("POST", BASE + "/c/seckill/%d" % ACTIVITY_ID, headers=h)
            dt = (time.perf_counter() - t) * 1000.0
            lats.append(dt)
            key = (c, jget(j, "code"))
            codes[key] = codes.get(key, 0) + 1
            no = jget(j, "data", "orderNo")
            if c == 200 and no:
                wins.append((token, no, time.time()))

    barrier.wait()
    t0 = time.time()
    threads = []
    chunk = max(1, (len(items) + WORKERS - 1) // WORKERS)
    for w in range(WORKERS):
        sub = items[w * chunk:(w + 1) * chunk]
        if not sub:
            break
        th = threading.Thread(target=run_slice, args=(sub,))
        th.start()
        threads.append(th)
    for th in threads:
        th.join()
    t1 = time.time()
    # 结果写文件：单进程 2.5 万条延迟经 mp.Queue 会撑满管道导致父子互锁
    with open(os.path.join(outdir, "worker_%d.json" % proc_id), "w", encoding="utf-8") as f:
        json.dump({"t0": t0, "t1": t1, "lats": lats,
                   "codes": [[k[0], k[1], v] for k, v in codes.items()],
                   "wins": wins}, f)


def main():
    ex = concurrent.futures.ThreadPoolExecutor(max_workers=200)

    # ---------- 阶段1：注册 + 登录 ----------
    def reg_login(i):
        name = "seckill_bench_%d" % i
        pw = "Bench@123456"
        req("POST", BASE + "/c/user/register", params={"loginName": name, "password": pw, "nickName": name})
        c, j = req("POST", BASE + "/c/user/login", params={"loginName": name, "password": pw})
        return jget(j, "data", "accessToken")

    print("=== 阶段1：注册并登录 %d 个用户 ===" % USER_COUNT, flush=True)
    t = time.time()
    tokens = [x for x in ex.map(reg_login, range(USER_COUNT)) if x]
    print("有效 token: %d / %d，耗时 %.1fs" % (len(tokens), USER_COUNT, time.time() - t), flush=True)

    # ---------- 阶段2：幂等令牌 ----------
    def get_idems(token):
        lst = []
        for _ in range(REPEAT):
            c, j = req("GET", BASE + "/c/idempotent/token", headers={"token": token})
            x = jget(j, "data", "token")
            if x:
                lst.append(x)
        return lst

    print("=== 阶段2：每用户领取 %d 个幂等令牌 ===" % REPEAT, flush=True)
    t = time.time()
    idem_lists = list(ex.map(get_idems, tokens))
    print("令牌领取耗时 %.1fs" % (time.time() - t), flush=True)
    ex.shutdown(wait=False)

    items = []
    for u, tk in enumerate(tokens):
        lst = idem_lists[u]
        for k in range(REPEAT):
            items.append((tk, lst[k % len(lst)] if lst else None))

    print("=== 阶段3：并发抢购 %d 请求 / %d 进程 × %d 线程 / 库存 %d ===" % (
        len(items), NPROC, WORKERS, STOCK), flush=True)

    barrier = mp.Barrier(NPROC + 1)
    outdir = os.environ.get("BENCH_OUT", os.path.join(os.getcwd(), "_bench_out"))
    os.makedirs(outdir, exist_ok=True)
    for f in os.listdir(outdir):
        if f.startswith("worker_") and f.endswith(".json"):
            os.remove(os.path.join(outdir, f))
    chunk = (len(items) + NPROC - 1) // NPROC
    procs = []
    for p in range(NPROC):
        part = items[p * chunk:(p + 1) * chunk]
        pr = mp.Process(target=worker, args=(p, part, barrier, outdir))
        pr.start()
        procs.append(pr)

    t0 = time.time()
    barrier.wait()
    for pr in procs:
        pr.join()
    dt = time.time() - t0

    lats, codes, wins = [], {}, []
    for p in range(NPROC):
        with open(os.path.join(outdir, "worker_%d.json" % p), encoding="utf-8") as f:
            r = json.load(f)
        lats.extend(r["lats"])
        wins.extend(r["wins"])
        for hc, code, v in r["codes"]:
            codes[(hc, code)] = codes.get((hc, code), 0) + v

    lats.sort()
    total = len(lats)
    print("--- 抢购结果 ---", flush=True)
    for k, v in sorted(codes.items()):
        print("  HTTP=%s code=%s : %d 次" % (k[0], k[1], v), flush=True)
    print("HTTP 吞吐: %.0f req/s（%d 请求 / %.2fs）" % (total / max(dt, 0.001), total, dt), flush=True)
    print("延迟 ms: P50=%.1f  P95=%.1f  P99=%.1f  max=%.1f" % (
        pct(lats, 0.50), pct(lats, 0.95), pct(lats, 0.99), lats[-1] if lats else 0), flush=True)
    stamps = sorted(w[2] for w in wins)
    print("即时抢中: %d%s" % (len(wins), "" if not stamps else "，售罄耗时 %.2fs" % (stamps[-1] - stamps[0])), flush=True)

    # ---------- 阶段4：等 MQ 落库 ----------
    print("=== 阶段4：等待 MQ 异步落库 8s ===", flush=True)
    time.sleep(8)

    # ---------- 阶段5：一致性 ----------
    cnt = mysql_val("SELECT COUNT(*) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID)
    du = mysql_val("SELECT COUNT(DISTINCT user_id) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID)
    cnt = int(cnt.split("\t")[0]) if cnt else -1
    du = int(du.split("\t")[0]) if du else -1
    remain = redis_val("weiyou:c:seckill:stock:%d" % ACTIVITY_ID)
    print("=== 阶段5：一致性校验 ===", flush=True)
    print("  库存(预期)=%d  即时抢中=%d  DB订单=%d  DB去重用户=%d  Redis剩余=%s" % (
        STOCK, len(wins), cnt, du, remain), flush=True)
    print("  [防超卖] %s" % ("PASS" if cnt <= STOCK else "FAIL"), flush=True)
    print("  [最终一致] %s" % ("PASS" if cnt == len(wins) else "FAIL"), flush=True)
    print("  [防重复] %s" % ("PASS" if du == cnt and cnt > 0 else "FAIL"), flush=True)

    # ---------- 阶段6：支付幂等 ----------
    if wins:
        token, order_no = wins[0]

        def pay(_):
            c, j = req("POST", BASE + "/c/seckill/order/pay", params={"orderNo": order_no}, headers={"token": token})
            return c, jget(j, "code")

        with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pe:
            pres = list(pe.map(pay, range(10)))
        paid = sum(1 for r in pres if r[1] == 200)
        print("=== 阶段6：支付幂等（订单 %s 并发 10 次）成功 %d 次 ===" % (order_no, paid), flush=True)
        print("  [支付幂等] %s" % ("PASS" if paid == 1 else "FAIL"), flush=True)


if __name__ == "__main__":
    mp.freeze_support()
    main()

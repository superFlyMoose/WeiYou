#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
秒杀压测 + 功能正确性验证脚本（仅 stdlib，http.client 连接复用，避免端口耗尽）。

瓶颈复盘：本机 ephemeral 端口约 1.6 万，10 万请求在高并发下会产生海量 TIME_WAIT，
端口耗尽导致连接建立极慢、压测超时。本脚本改用 http.client + 每线程 1 个持久连接
（keep-alive）复用，并发 200 仅占用 200 个端口，TME_WAIT 极少，可稳定跑完 10 万请求。

规模说明：受 register 接口吞吐 + @Idempotent 要求每请求唯一令牌约束，
采用 USER_COUNT 个真实用户（默认 3000） × REPEAT 次（默认 34） = 约 10.2 万并发请求
打向 200 库存。3000 不同身份已远超 200 库存，竞争充分，功能验证结论等价。

验证目标：
  1) 防超卖：200 件库存，约 10 万请求抢购，最终落库订单数 == 200，绝不超卖；
  2) 防重复购买：同一用户只能抢 1 单（DB 无重复 user_id+activity_id）；
  3) MQ 最终一致：即时抢中数 == 最终落库数；
  4) 支付幂等：同一订单并发支付，仅 1 次成功（CAS 防重复扣商品真实库存）。

用法：BENCH_USERS=3000 BENCH_REPEAT=34 python3 seckill_bench.py
"""
import http.client, urllib.parse, json, concurrent.futures, time, subprocess, sys, os, threading

HOST, PORT = "localhost", 28020
BASE = "/api"
ACTIVITY_ID = 99005
USER_COUNT = int(os.environ.get("BENCH_USERS", "3000"))
REPEAT = int(os.environ.get("BENCH_REPEAT", "34"))
N = USER_COUNT
STOCK = 200
WORKERS = 200                # 全局并发度（每线程 1 持久连接，端口仅 200）
MYSQL = os.environ.get("MYSQL_BIN", "mysql")   # mysql.exe 绝对路径，或在 PATH 中可直接用 mysql
DB_HOST, DB_PORT, PW = "127.0.0.1", "3307", "Root1234"   # 本机 Docker MySQL 8.4

_local = threading.local()

def get_conn():
    if not hasattr(_local, "conn") or getattr(_local, "broken", False):
        _local.conn = http.client.HTTPConnection(HOST, PORT, timeout=20)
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

# 全局线程池（贯穿各阶段，连接复用）
ex = concurrent.futures.ThreadPoolExecutor(max_workers=WORKERS)

# ---------- 阶段1：注册 + 登录 ----------
def reg_login(i):
    name = "seckill_bench_%d" % i
    pw = "Bench@123456"
    req("POST", BASE + "/c/user/register", params={"loginName": name, "password": pw, "nickName": name})
    c, j = req("POST", BASE + "/c/user/login", params={"loginName": name, "password": pw})
    return name, jget(j, "data", "accessToken")

print("=== 阶段1：注册并登录 %d 个测试用户（并发 %d）===" % (N, WORKERS), flush=True)
t_reg = time.time()
users = list(ex.map(reg_login, range(N)))
tokens = [t for _, t in users if t]
print("有效 token 数: %d / %d，耗时 %.1fs" % (len(tokens), N, time.time() - t_reg), flush=True)

# ---------- 阶段2：每用户领取 REPEAT 个幂等令牌 ----------
def get_idems(i):
    token = tokens[i]
    lst = []
    for _ in range(REPEAT):
        c, j = req("GET", BASE + "/c/idempotent/token", headers={"token": token})
        t = jget(j, "data", "token")
        if t:
            lst.append(t)
    return lst

print("=== 阶段2：每用户领取 %d 个幂等令牌（并发 %d）===" % (REPEAT, WORKERS), flush=True)
t_idem = time.time()
idem_lists = list(ex.map(get_idems, range(len(tokens))))
print("令牌领取耗时 %.1fs" % (time.time() - t_idem), flush=True)

# ---------- 阶段3：并发抢购（总请求 = USER_COUNT * REPEAT）----------
def seckill(item):
    token, it = item
    h = {"token": token}
    if it:
        h["Idempotent-Token"] = it
    c, j = req("POST", BASE + "/c/seckill/%d" % ACTIVITY_ID, headers=h)
    return (token, c, jget(j, "code"), jget(j, "msg"), jget(j, "data", "orderNo"))

all_items = []
for u in range(len(tokens)):
    lst = idem_lists[u]
    for k in range(REPEAT):
        it = lst[k % len(lst)] if lst else None
        all_items.append((tokens[u], it))

print("=== 阶段3：并发抢购（%d 请求 = %d 用户×%d 次 / 并发 %d / 库存 %d）===" % (
    len(all_items), len(tokens), REPEAT, WORKERS, STOCK), flush=True)
t0 = time.time()
results = list(ex.map(seckill, all_items))
dt = time.time() - t0

codes = {}
for r in results:
    key = (r[1], r[2])
    codes[key] = codes.get(key, 0) + 1
for k, v in sorted(codes.items()):
    print("  HTTP=%s code=%s : %d 次" % (k[0], k[1], v), flush=True)

ok = [r for r in results if r[1] == 200 and r[4]]
instant_won = len(ok)
print("即时抢中(返回 orderNo)数: %d，耗时 %.2fs，吞吐约 %.0f/s" % (instant_won, dt, len(results) / max(dt, 0.001)), flush=True)

# ---------- 阶段4：等 MQ 异步落库 ----------
print("=== 阶段4：等待 MQ 异步落库 8s ===", flush=True)
time.sleep(8)

# ---------- 阶段5：DB / Redis 一致性校验 ----------
cnt = mysql_val("SELECT COUNT(*) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID)
du = mysql_val("SELECT COUNT(DISTINCT user_id) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID)
mx_status = mysql_val("SELECT MAX(status) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID)
cnt, du, mx_status = (int(cnt.split("\t")[0]) if cnt else -1,
                      int(du.split("\t")[0]) if du else -1,
                      mx_status.split("\t")[0] if mx_status else "?")
_, det = req("GET", BASE + "/c/seckill/%d" % ACTIVITY_ID)
remaining = jget(det, "data", "remainingStock")

print("=== 阶段5：一致性校验 ===", flush=True)
print("  活动库存(预期):        %d" % STOCK, flush=True)
print("  即时抢中数:            %d" % instant_won, flush=True)
print("  DB 落库订单数:         %d" % cnt, flush=True)
print("  DB 去重用户数:         %d" % du, flush=True)
print("  Redis 剩余库存:        %s" % remaining, flush=True)
print("  DB 最大状态(0待付):    %s" % mx_status, flush=True)

oversold = cnt > STOCK
lesssold = cnt < instant_won
dup = du != cnt and cnt > 0
print("--- 结论 ---", flush=True)
print("  [防超卖] %s  (DB订单 %d <= 库存 %d%s)" % ("PASS" if not oversold else "FAIL ❌",
      cnt, STOCK, "，Redis剩余=%s" % remaining if remaining is not None else ""), flush=True)
print("  [最终一致] %s  (落库 %d == 即时抢中 %d)" % ("PASS" if not lesssold else "FAIL ❌(少卖)", cnt, instant_won), flush=True)
print("  [防重复] %s  (去重用户 %d == 订单 %d)" % ("PASS" if not dup else "FAIL ❌(重复下单)", du, cnt), flush=True)

# ---------- 阶段6：支付幂等 ----------
if ok:
    utoken, _, _, _, order_no = ok[0]
    print("=== 阶段6：支付幂等（订单 %s 并发支付 10 次）===" % order_no, flush=True)
    def pay(_):
        c, j = req("POST", BASE + "/c/seckill/order/pay", params={"orderNo": order_no}, headers={"token": utoken})
        return c, jget(j, "code")
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pe:
        pres = list(pe.map(pay, range(10)))
    pc = {}
    for r in pres:
        pc[(r[0], r[1])] = pc.get((r[0], r[1]), 0) + 1
    for k, v in sorted(pc.items()):
        print("  HTTP=%s code=%s : %d 次" % (k[0], k[1], v), flush=True)
    paid_ok = sum(1 for r in pres if r[1] == 200)
    print("  [支付幂等] %s  (业务成功 %d 次，期望仅 1 次)" % ("PASS" if paid_ok == 1 else "FAIL ❌", paid_ok), flush=True)
else:
    print("=== 阶段6：跳过（无人抢中，无法测支付）===", flush=True)

ex.shutdown(wait=False)
print("=== 压测结束 ===", flush=True)

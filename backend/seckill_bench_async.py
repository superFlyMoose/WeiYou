#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
秒杀压测（asyncio 版）：单事件循环 + 200 条 keep-alive 连接。
线程版在多进程 200 线程下受 GIL  convoy 影响，客户端自身成为瓶颈（服务端线程全空闲），
本版用协程把连接复用与读写解耦，避免该问题。
"""
import asyncio, json, os, sys, time, urllib.parse, subprocess

HOST, PORT = "localhost", 28020
BASE = "/api"
ACTIVITY_ID = 99005
USER_COUNT = int(os.environ.get("BENCH_USERS", "3000"))
REPEAT = int(os.environ.get("BENCH_REPEAT", "5"))
STOCK = 200
CONC = int(os.environ.get("BENCH_CONC", "200"))
MYSQL = os.environ.get("MYSQL_BIN", r"D:/Dev/Applications/MySQL/MySQL Server 8.0/bin/mysql.exe")
REDIS_CLI = os.environ.get("REDIS_CLI", r"D:/Dev/Applications/Redis/redis-cli.exe")


class Conn:
    def __init__(self, reader, writer):
        self.reader, self.writer = reader, writer
        self.broken = False

    async def close(self):
        try:
            self.writer.close()
        except Exception:
            pass

    async def request(self, method, path, headers=None, params=None):
        h = dict(headers or {})
        h.setdefault("Host", "%s:%d" % (HOST, PORT))
        h.setdefault("Connection", "keep-alive")
        body = b""
        url = path
        if params:
            if method == "GET":
                url += "?" + urllib.parse.urlencode(params)
            else:
                body = urllib.parse.urlencode(params).encode()
                h.setdefault("Content-Type", "application/x-www-form-urlencoded")
        head = "%s %s HTTP/1.1\r\n" % (method, url)
        for k, v in h.items():
            head += "%s: %s\r\n" % (k, v)
        head += "Content-Length: %d\r\n\r\n" % len(body)
        self.writer.write(head.encode() + body)
        await self.writer.drain()
        line = await self.reader.readline()
        if not line:
            raise ConnectionResetError("empty status line")
        status = int(line.split(b" ", 2)[1])
        rl = {}
        while True:
            ln = await self.reader.readline()
            if ln in (b"\r\n", b"\n", b""):
                break
            k, _, v = ln.decode("latin1").partition(":")
            rl[k.strip().lower()] = v.strip()
        if "content-length" in rl:
            raw = await self.reader.readexactly(int(rl["content-length"]))
        else:
            raw = await self.reader.read()
            self.broken = True
        if (rl.get("connection") or "").lower() == "close":
            self.broken = True
        try:
            return status, json.loads(raw.decode())
        except Exception:
            return status, {"raw": raw[:120].decode("utf-8", "replace")}

    @classmethod
    async def open(cls):
        r, w = await asyncio.open_connection(HOST, PORT)
        return cls(r, w)


async def call(conn, method, path, headers=None, params=None):
    """复用连接；连接被服务端关闭时重建一次。"""
    for attempt in (0, 1):
        try:
            return await conn.request(method, path, headers, params)
        except Exception as e:
            await conn.close()
            if attempt:
                return -1, {"raw": str(e)}
            try:
                nc = await Conn.open()
                conn.reader, conn.writer, conn.broken = nc.reader, nc.writer, False
            except Exception as e2:
                return -1, {"raw": str(e2)}


async def run_pool(items, fn, conc):
    queue = asyncio.Queue()
    for it in items:
        queue.put_nowait(it)
    out = []

    async def worker():
        conn = await Conn.open()
        while True:
            try:
                it = queue.get_nowait()
            except asyncio.QueueEmpty:
                break
            out.append(await fn(conn, it))
        await conn.close()

    await asyncio.gather(*[worker() for _ in range(min(conc, len(items)))])
    return out


def jget(d, *ks):
    for k in ks:
        if not isinstance(d, dict):
            return None
        d = d.get(k)
    return d


def mysql_val(sql):
    r = subprocess.run([MYSQL, "-N", "-B", "-h", "127.0.0.1", "-P", "3307",
                        "-u", "root", "-pRoot1234", "weiyou_mall", "-e", sql],
                       capture_output=True, text=True)
    return (r.stdout.strip().splitlines() or [""])[0]


def pct(v, p):
    return v[int(round((len(v) - 1) * p))] if v else 0.0


async def main():
    # 阶段1：登录（用户已注册时 register 会失败，login 成功即可）
    async def reg_login(conn, i):
        name = "seckill_bench_%d" % i
        await call(conn, "POST", BASE + "/c/user/register",
                   params={"loginName": name, "password": "Bench@123456", "nickName": name})
        c, j = await call(conn, "POST", BASE + "/c/user/login",
                          params={"loginName": name, "password": "Bench@123456"})
        return jget(j, "data", "accessToken")

    print("=== 阶段1：登录 %d 用户（并发 %d）===" % (USER_COUNT, CONC), flush=True)
    t = time.time()
    toks = [x for x in await run_pool(range(USER_COUNT), reg_login, CONC) if x]
    print("有效 token: %d/%d，耗时 %.1fs" % (len(toks), USER_COUNT, time.time() - t), flush=True)

    # 阶段2：幂等令牌
    async def get_idem(conn, token):
        lst = []
        for _ in range(REPEAT):
            c, j = await call(conn, "GET", BASE + "/c/idempotent/token", headers={"token": token})
            x = jget(j, "data", "token")
            if x:
                lst.append(x)
        return lst

    print("=== 阶段2：领取幂等令牌 %d 个 ===" % (len(toks) * REPEAT), flush=True)
    t = time.time()
    idems = await run_pool(toks, get_idem, CONC)
    print("令牌领取耗时 %.1fs" % (time.time() - t), flush=True)

    items = []
    for tk, lst in zip(toks, idems):
        if not lst:
            continue
        for k in range(REPEAT):
            items.append((tk, lst[k % len(lst)]))

    # 阶段3：抢购
    async def seckill(conn, item):
        token, it = item
        t0 = time.perf_counter()
        c, j = await call(conn, "POST", BASE + "/c/seckill/%d" % ACTIVITY_ID,
                          headers={"token": token, "Idempotent-Token": it})
        ms = (time.perf_counter() - t0) * 1000.0
        return (c, jget(j, "code"), jget(j, "data", "orderNo"), ms)

    print("=== 阶段3：抢购 %d 请求 / 并发 %d / 库存 %d ===" % (len(items), CONC, STOCK), flush=True)
    t0 = time.time()
    res = await run_pool(items, seckill, CONC)
    dt = time.time() - t0

    codes = {}
    lats = []
    wins = []
    for c, code, no, ms in res:
        codes[(c, code)] = codes.get((c, code), 0) + 1
        lats.append(ms)
        if c == 200 and no:
            wins.append(no)
    lats.sort()
    print("--- 抢购结果 ---", flush=True)
    for k, v in sorted(codes.items()):
        print("  HTTP=%s code=%s : %d" % (k[0], k[1], v), flush=True)
    print("HTTP 吞吐: %.0f req/s（%d 请求 / %.2fs）" % (len(res) / max(dt, 0.001), len(res), dt), flush=True)
    print("延迟 ms: P50=%.1f P95=%.1f P99=%.1f max=%.1f" % (
        pct(lats, .5), pct(lats, .95), pct(lats, .99), lats[-1] if lats else 0), flush=True)
    print("即时抢中: %d" % len(wins), flush=True)

    # 阶段4/5：一致性
    print("=== 等待 MQ 落库 8s ===", flush=True)
    await asyncio.sleep(8)
    cnt = int(mysql_val("SELECT COUNT(*) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID) or -1)
    du = int(mysql_val("SELECT COUNT(DISTINCT user_id) FROM weiyou_seckill_order WHERE activity_id=%d" % ACTIVITY_ID) or -1)
    remain = subprocess.run([REDIS_CLI, "-p", "6381", "GET", "weiyou:c:seckill:stock:%d" % ACTIVITY_ID],
                            capture_output=True, text=True).stdout.strip()
    print("库存=%d 即时抢中=%d DB订单=%d DB去重用户=%d Redis剩余=%s" % (STOCK, len(wins), cnt, du, remain), flush=True)
    print("[防超卖] %s" % ("PASS" if cnt <= STOCK else "FAIL"), flush=True)
    print("[最终一致] %s" % ("PASS" if cnt == len(wins) else "FAIL"), flush=True)
    print("[防重复] %s" % ("PASS" if du == cnt and cnt > 0 else "FAIL"), flush=True)


if __name__ == "__main__":
    asyncio.run(main())

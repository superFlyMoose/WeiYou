# 安全与健壮性修复清单（SECURITY CHANGELOG）

> 本清单记录 weiyou-mall 在**安全收口专项**中累计修复的缺陷，作为简历「自主排查修复 22 处安全缺陷」的仓库佐证。
> 合计 **19 次专项提交（前端 9 + 后端 10），覆盖 22 项细化修复点**，全部已推送 Gitee。
> 分类口径：**越权 / IDOR**、**敏感信息泄露**、**参数校验**、**并发与一致性**、**降级与可用性**、**健壮性与异常处理**。

---

## 一、越权 / IDOR（最严重，5 项）

| # | 类型 | 文件 / 位置 | 风险 | 修复方式 | 提交 |
| --- | --- | --- | --- | --- | --- |
| 1 | **B 端后台越权（P0 权限提升）** | `SecurityConfig` + `AdminController` 等 B 端 Controller | C 端普通账号可调全部 `/api/b/**` 后台接口（改商品/发货/看全站用户/建秒杀） | `/api/b/**` 前置 `access()` 校验 `LoginPrincipal.type==admin`；`/api/b/admin/login` 上方 permitAll 按顺序匹配不受影响 | `f671041` |
| 2 | **购物车 IDOR 越权** | `CartController` / `CartService` | 用户可改/删他人购物车项 | `update/delete` 绑定 `@RequestAttribute("userId")`，Service 加归属校验（`PERMISSION_DENIED 1006`） | `8e324f0` |
| 3 | **订单详情敏感字段泄露** | `OrderController.detail` → 出参 `OrderVO` | 订单出参含 `userId` 等归属字段 | 出参收口为 `OrderVO`，剔除 `userId` | `5c57fcd` |
| 4 | **首页推荐敏感字段泄露** | `IndexController.recommend` → 出参 `GoodsVO` | 推荐出参未收口，字段风格与详情不一致 | 出参统一收口为 `GoodsVO`（字段与实体一致，前端零改动） | `621a68e` |
| 5 | **退出残留管理员昵称** | 前端 `Layout.vue` 退出逻辑 | 退出后 `localStorage` 残留 `weiyou_admin_nick` | 退出时一并清除 `weiyou_admin_nick` | `e03071e` |

---

## 二、并发与一致性（4 项）

| # | 类型 | 文件 / 位置 | 风险 | 修复方式 | 提交 |
| --- | --- | --- | --- | --- | --- |
| 6 | **订单并发重复支付 / 重复扣库存** | `OrderService.pay` | 并发支付重复扣商品库存 | `pay` 改为先 `updateStatusCas(0→1)` 再扣库存，CAS 返回 0 即拒绝；同步修复 `payStatus` 不更新 | `5c57fcd` |
| 7 | **秒杀并发重复扣 / 库存泄漏** | `SeckillService` | 并发抢购超卖 / MQ 失败库存永久泄漏 | `pay` 改 CAS(0→1) 后扣真实库存（失败回滚）；MQ 投递失败 `releaseStock` 回补 Redis；`preheat` 按商品真实库存封顶 `Math.min(stock, goods.stockNum)`，前置校验在售且 `stock>0` | `a6063e7` |
| 8 | **支付后商品缓存脏读** | `OrderService.pay` / `SeckillService.pay` | 扣真实库存后商品详情缓存未失效，前端仍展示旧库存（"有货却没货"） | 两处 `pay` 扣库存成功后调 `cacheService.delayDoubleDelete(goodsDetail)`；`SeckillService` 注入 `CacheService` | `117e7e7` |
| 9 | **秒杀参与接口 NPE** | `SeckillController.seckill` | 裸强转 `(Long)request.getAttribute("userId")` 在缺属性时 NPE | 改用 `@RequestAttribute("userId") Long userId`，与项目其余接口风格一致 | `394405b` |

---

## 三、参数校验（5 项）

| # | 类型 | 文件 / 位置 | 风险 | 修复方式 | 提交 |
| --- | --- | --- | --- | --- | --- |
| 10 | 加购数量负数 | `CartController.add` | 负数数量入库 | `count<=0 → PARAM_ERROR(400)` | `8e324f0` |
| 11 | 空订单提交 | 前端 `OrderConfirm.vue` | 未选商品直接建空订单 | 提交前校验 `cartItemIds` 非空 | `f9b9d7f` |
| 12 | 收货地址必填缺失 | 前端 `AddressEdit.vue` | 收货人/手机号/省市/详细地址为空入库 | 增加必填校验 | `979bd1a` |
| 13 | 商品编辑必填 / 负值 | 前端 `GoodsEdit.vue` | 售价/库存为负或为空 | 必填校验 + 售价库存非负 | `925711d` |
| 14 | **参数绑定异常误报 500** | 全局异常处理器 | `MissingServletRequestParameterException` 等掉进 `Exception` 兜底返回 500「系统繁忙」，把"传参写错"误判成后端崩溃 | 新增 handler 返回 `400 + PARAM_ERROR`（缺参 / 类型不匹配 / 请求体不可读） | `efb18ee` |

---

## 四、降级与可用性（3 项）

| # | 类型 | 文件 / 位置 | 风险 | 修复方式 | 提交 |
| --- | --- | --- | --- | --- | --- |
| 15 | **AI 层无降级致商品上架失败** | `GoodsAiService` | 向量库不可用 → 商品增删改抛异常 → 上架失败 | `semanticSearch` 异常返回空列表；`recallContext` try-catch 兜底使 RAG 仍能作答；`indexGoods/removeFromIndex/rebuildIndex` 失败仅告警不抛 | `6b665b2` |
| 16 | **幂等令牌失败未归还 → 无法重试** | `IdempotentAspect` / `IdempotentService` | 令牌在 `proceed()` 前消费，业务因库存不足/地址错误失败后，用户修正重试被判"重复提交"永远下不了单 | 新增 `restore(token)` 按原 TTL 写回；切面 `catch Throwable` 时归还令牌再抛；日志去掉令牌 | `581114f` |
| 17 | **B 端登录令牌字段错误** | 前端 B 端登录 | `data.token` 取不到（后端只返回 `accessToken`）→ 登录后令牌 `undefined` | `data.token → data.accessToken` | `b7832cd` |

---

## 五、健壮性与前端逻辑（7 项）

| # | 类型 | 文件 / 位置 | 风险 | 修复方式 | 提交 |
| --- | --- | --- | --- | --- | --- |
| 18 | 搜索结果对象当数组遍历 | 前端 `Search.vue` | 后端返回 `GoodsSearchResult{items,...}` 对象，前端当数组遍历 → 搜索页空白 | `data.items \|\| []` | `a2cc368` |
| 19 | 401 跨端误清令牌 | 前端 `request.js` | 401 时统一清 C 端令牌，B 端 401 误清 C 端登录态 | 按 `config.url.startsWith('/b/')` 区分 C/B 端，清对应 token、跳对应登录页 | `0ee2fe0` |
| 20 | 未登录购物车计数误弹 | 前端 `cart.js` | `TabBar` 挂载即查购物车数，未登录触发 401 误弹"登录过期" | 未登录直接置 0 不请求 | `4a85fa8` |
| 21 | 登录路由死循环 | 前端 `router/index.js` + `Login.vue` | 受保护页 → 登录页（push）→ back 回受保护页 → 再踢回，无限循环且无法返回首页 | 守卫改 `replace:true`；`back` 区分 `redirect` 存在时 `router.replace(home)`；新增「先去逛逛」入口 | `c558780` |
| 22 | 确认收货闭环缺失 | `OrderController` / `OrderService` | 订单无"已完成"状态流转 | 新增 `confirm`(2→3) + `/api/c/order/confirm` 端点 | `5c57fcd` |

> 说明：第 17、18、19、20、21、22 虽偏前端健壮性与业务逻辑，但同属「安全收口专项」扫描发现并修复，与越权/泄露/校验共同构成简历所述 22 处缺陷的整体。

---

## 复现方式

所有修复均已在 `main` 分支，可 `git log --oneline` 按上述 commit 检索；相关接口均被 `src/test` 下单元测试与压测脚本 `seckill_bench.py` 覆盖（见 `docs/stress-test.md`）。

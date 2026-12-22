# 唯优 (weiyou-mall) 高并发电商交易系统（前端）

基于 Vue 3 + Vite 4 的 B2C 电商前端：C 端为 **Vant 4 移动端 H5**，覆盖搜索、加购、下单、秒杀、支付与 AI 导购；B 端为 **Element Plus 运营后台**，支撑商品 / 订单 / 分类 / 评价 / 风控管理与数据看板。后端聚焦高并发与高可用，前后端路由前缀、鉴权、缓存命名空间保持一致（C 端 `/api/c/**`、B 端 `/api/b/**`）。

> 技术栈：Vue 3（Composition API） · Vite 4 · Vant 4（C 端移动端） · Element Plus（B 端按需） · Pinia · Vue Router 4 · Axios · ECharts

---

## 一、项目简介

搭建 B2C 电商前端（移动端 H5 + 运营后台）：以 C 端消费者的浏览、搜索、加购、下单、秒杀、支付为核心交互链路；B 端配套商品与订单的运营管理页面与数据看板。通过 Vite 代理（开发） / Nginx 反代（生产）统一转发 `/api` 到后端，前后端鉴权与路由约定完全一致。

## 二、功能概览

| 模块 | 主要功能（页面） |
| --- | --- |
| 首页（C） | 轮播图、分类入口、商品推荐卡片 |
| 商品（C） | 分类浏览、关键词搜索（ES 中文分词）、商品详情、库存展示 |
| 购物车（C） | 加入购物车、改数量、勾选结算 |
| 订单（C） | 下单、支付（模拟 / 对接）、订单列表与详情、收货地址管理 |
| 秒杀（C） | 活动列表、倒计时、立即抢购 |
| 用户中心（C） | 登录 / 注册（JWT 双令牌）、个人信息、地址管理 |
| AI 导购（C） | 语义搜索（向量召回）、RAG 智能导购（SSE 流式 + 多轮记忆） |
| 运营后台（B） | 商品 / 订单 / 分类 / 轮播管理、评价审核、敏感词规则、运营看板（ECharts） |

## 三、技术架构

| 分类 | 技术 |
| --- | --- |
| 框架 | Vue 3（Composition API + `<script setup>`） |
| 构建 | Vite 4（dev 5173 / build 产物 `dist/`） |
| C 端 UI | Vant 4（移动端组件库，全局注册） |
| B 端 UI | Element Plus（按 `ElementPlusResolver` 自动按需引入，单独 chunk 隔离体积） |
| 状态 | Pinia + `pinia-plugin-persistedstate`（购物车 / 用户态持久化） |
| 路由 | Vue Router 4（C 端 / B 端路由分包，history 模式） |
| 请求 | Axios（统一封装，Bearer JWT + 静默续期拦截器） |
| 图表 | ECharts（B 端运营看板） |
| 工程化 | `unplugin-auto-import` / `unplugin-vue-components` 自动按需引入 |
| 部署 | `npm run build` → `dist/` 由后端 `docker-compose.yml` 内 nginx 服务反代后端并提供静态资源 |

## 四、目录结构

```
weiyou-mall-frontend/
├── src/
│   ├── api/
│   │   ├── c/index.js        # C 端接口封装（商品 / 购物车 / 订单 / 用户 / AI）
│   │   └── b/index.js        # B 端接口封装（运营 / 看板 / 评价 / 风控 / 上传）
│   ├── components/
│   │   ├── GoodsCard.vue     # 商品卡片（C 端复用）
│   │   └── TabBar.vue        # C 端底部导航
│   ├── router/index.js       # 路由（C 端 / B 端分包，history 模式）
│   ├── store/modules/        # Pinia：cart.js（购物车）、user.js（用户态）
│   ├── utils/
│   │   ├── auth.js           # token 存取（access / refresh，C 端与 B 端隔离）
│   │   └── request.js        # Axios 封装：JWT 续期 / 401 重放 / SSE 鉴权
│   ├── views/
│   │   ├── c/                # C 端页面：Home / Search / ProductDetail / Cart /
│   │   │                    #   OrderConfirm / OrderList / User / Ai / Category ……
│   │   └── b/                # B 端页面：Login / Layout / GoodsList / OrderList /
│   │                       #   Dashboard / CommentList / SensitiveWord ……
│   ├── App.vue
│   ├── main.js
│   └── style.css
├── public/goods/             # 商品静态图（引用 .webp，不参与构建）
├── index.html
├── package.json
├── vite.config.js            # 代理 / Element Plus 按需 / element-plus 单独分包
├── .env                      # 本地配置 VITE_API_BASE=/api（不入库，见 .gitignore）
└── README.md
```

## 五、环境要求与运行

```bash
# 1. 安装依赖（Node 18+）
npm install

# 2. 配置接口前缀（默认已写入 .env，开发经 Vite proxy 转发）
# VITE_API_BASE=/api

# 3. 启动开发服务器（需后端已起在 28020）
npm run dev
# 默认 http://localhost:5173

# 4. 构建生产包
npm run build        # 产物在 dist/，交由后端 docker-compose 的 nginx 托管
```

> 开发环境 Vite 将 `/api` 与 `/files` 代理到 `http://localhost:28020`；生产环境由 `docker-compose.yml` 中的 `frontend`（nginx）反代 `backend:28020` 并做 history 路由兜底，前后端同源部署。

## 六、核心设计亮点

- **JWT 双令牌与静默续期**：访问令牌（Access）过期后，拦截器用刷新令牌调 `/auth/refresh` 换取新令牌并**原样重放**原始请求；刷新令牌主通道为后端下发的 **httpOnly Cookie**（刷新请求 `withCredentials` 自动携带，避免明文暴露在 URL / 日志 / 历史中），本地仅冗余存储。`refreshClient` 独立实例 + 刷新队列，杜绝「401 → 续期 → 再 401」死循环。
- **SSE 鉴权**：智能导购走 `EventSource`（`/api/c/ai/guide/stream`），浏览器 `EventSource` 无法自定义请求头，故令牌走 `?token=` 查询参数，与后端令牌过滤器的「Header / Query / Cookie 三路解析」一致。
- **AI 导购多轮记忆**：`Ai.vue` 每次进入携带前端生成的 `convId`（存 `localStorage`），后端据此关联多轮上下文，连续追问能接住前文；`onMounted` 从 `localStorage` 恢复历史消息（刷新后仍可见），「清空」按钮生成新会话清零。导购回答以 SSE 流式渲染（打字机光标），并并行拉取语义召回商品卡作为「为你推荐」。
- **语义搜索 + 智能导购双 Tab**：`Ai.vue` 以 `van-tabs` 聚合两大 AI 能力——「智能导购」SSE 流式对话、「语义搜索」向量召回（支持热门问法 chips 一键搜），二者共用语义召回接口。
- **搜索交互优化**：C 端 `Search.vue` 用 `van-search` 的 `#action` 插槽自定义可点击「搜索」按钮触发 `onSearch()`，避免默认取消按钮误导；后端关键词搜索默认按相关性 `_score` 排序（`match` + `match_phrase` 短语连续命中加权），最相关结果自然置顶。
- **B/C 端隔离**：路由前缀 `/api/c/**`、`/api/b/**` 分离；请求拦截按 URL 前缀区分取 C 端 / B 端令牌；C 端全局注册 Vant，B 端用 `ElementPlusResolver` 按需引入并单独打 `element-plus` chunk，互不污染、不拖累 C 端首屏。
- **401 跨端清理防死循环**：响应 401 时按请求归属清理**对应端** token（C 端清 `auth.clearToken()`、B 端清 `auth.clearAdminToken()`），再跳登录；并发 401 由 `redirecting` 标志合并提示，避免重复跳转。

## 七、AI 能力前端交互

| 能力 | 前端入口 | 后端接口 |
| --- | --- | --- |
| 语义搜索 | `Ai.vue` → 语义搜索 Tab（向量召回，topK 可配） | `GET /api/c/ai/search?q=&topK=` |
| 智能导购 | `Ai.vue` → 智能导购 Tab（SSE 流式 + 多轮记忆） | `GET /api/c/ai/guide/stream?q=&convId=&token=` |

> 后端 AI 能力基于 Spring AI 1.1.8，模型经 SiliconFlow 云端 OpenAI 兼容协议调用（对话 DeepSeek-V3 + 向量 BGE-M3），向量库 Redis Stack。未配置大模型 Key / 未起 Redis Stack 时，前端调用会收到 `code=2001` 结构化降级提示，不影响其余功能。

## 八、部署说明

前端不单独部署：在后端仓库 `docker-compose.yml` 中以 `frontend` 服务（nginx 镜像）编排，`Dockerfile` / nginx 配置由后端统一管理——`npm run build` 产物 `dist/` 被拷入镜像，由 nginx 反代 `backend:28020` 并兜底 history 路由（解决刷新 404）。本地演示直接 `docker compose up -d` 即可同时起前端与后端。

## 九、相关仓库

- 后端仓库：[weiyou-mall-backend](https://gitee.com/X_Xiang_05/yoyo-mall-backend)（原 yoyo-mall-backend 二次开发，品牌已更名唯优）

## 十、重要截图

> 用于简历与仓库展示。图片统一放在 `docs/screenshots/`，README 通过相对路径引用；建议文件名见下表。截图获取与上传步骤由作者按下方指引操作（不自动生成）。

| 页面 | 说明 | 建议文件 |
| --- | --- | --- |
| C 端首页 | 轮播 / 分类入口 / 商品推荐 | `docs/screenshots/home.png` |
| 商品搜索 | 关键词搜索 + 相关性排序结果 | `docs/screenshots/search.png` |
| 商品详情 | 库存展示 / 加入购物车 | `docs/screenshots/detail.png` |
| 购物车 | 勾选结算 | `docs/screenshots/cart.png` |
| 订单确认 | 收货地址 / 提交订单 | `docs/screenshots/order-confirm.png` |
| 限时秒杀 | 活动列表 / 倒计时 | `docs/screenshots/seckill.png` |
| AI 智能导购 | 多轮对话 + 推荐卡片 | `docs/screenshots/ai-guide.png` |
| 语义搜索 | 向量召回结果 | `docs/screenshots/ai-semantic.png` |
| 运营后台登录 | B 端登录页 | `docs/screenshots/admin-login.png` |
| 商品管理 | B 端商品列表 / 编辑 | `docs/screenshots/admin-goods.png` |
| 订单管理 | B 端订单列表 | `docs/screenshots/admin-order.png` |
| 运营看板 | ECharts 销售额 / 占比 | `docs/screenshots/admin-dashboard.png` |
| 评价 / 风控 | 评价审核 / 敏感词规则 | `docs/screenshots/admin-review.png` |

> 截图指引（逐步）：① 启动项目（本地 `npm run dev` 或线上部署地址）；② 按上表逐页操作并截图（建议浏览器 375×812 移动视图截 C 端、桌面视截 B 端）；③ 把图片命名为上表「建议文件」列的文件名，存入仓库 `docs/screenshots/` 目录；④ 提交时随代码一并推送，README 即可正常显示。

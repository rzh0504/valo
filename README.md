# 无畏契约赛程（VALORANT Schedule）

基于号角（haojiao.cc）无畏契约分区 API 的赛程应用：浏览赛程与比赛详情，附桌面小组件。
Kotlin + Jetpack Compose + [Glasmio](https://github.com/NEORUAA/Glasmio)（iOS 液态玻璃设计语言组件库），纯 Android 单平台。

> 仅本地展示，无登录、无上传、无服务端；数据版权归号角所有，仅供学习交流使用，请控制请求频率。

## 平台

| 模块             | 说明                                                   |
| ---------------- | ------------------------------------------------------ |
| `androidApp`     | 应用入口（`MainActivity`）与 Glance 桌面小组件          |
| `shared`         | 数据层 + 全部 UI（Android 库）                          |
| `baselineprofile`| Macrobenchmark 启动 profile 生成                       |

## 功能

- **今天**：当日赛程按状态分组（进行中 / 未开始 / 已结束）。
- **赛程**：按天分组的完整赛程，周平移与自定义日期区间，一键回到今天。
- **详情**：赛事信息与大比分；已开赛展示每图小局比分、攻防半场、逐回合时间轴与选手数据。
- **战队**：基础信息、战队数据、地图胜率、赛事名次、完整赛程（按对手搜索 + 时间范围筛选）。
- **选手**：基础资料、职业生涯、所属战队、生涯数据（S 级赛事）、特工数据（近三个月）与赛事成绩（可回到比赛详情）。
- **赛事**：筛选、阶段筛选、分组积分榜、赛事赛程。
- **设置**：主题模式（跟随系统 / 浅色 / 深色）、赛程过滤（赛区 / 级别 / 系列赛）、检查更新。
- **小组件**（Android）：展示近期 4 场未结束比赛（全部结束时回退最近完赛），点击直达详情，每小时后台刷新一次。

## 截图

|                     今天                      |                       赛程                        |                       比赛详情                       |
| :-------------------------------------------: | :-----------------------------------------------: | :--------------------------------------------------: |
| <img src="screenshot/home.webp" width="270" /> | <img src="screenshot/schedule.webp" width="270" /> | <img src="screenshot/matchdetail.webp" width="270" /> |

## 构建

JDK 21 与 Android SDK（compileSdk 37，minSdk 31），或 Android Studio 直接打开。

```bash
# Debug 包
./gradlew :androidApp:assembleDebug
# 产物：androidApp/build/outputs/apk/debug/androidApp-debug.apk

# Release 包（签名读根目录 keystore.properties，不入库）
./gradlew :androidApp:assembleRelease

# 单元测试
./gradlew :shared:testDebugUnitTest
```

## 技术栈

- Kotlin 2.4 + Jetpack Compose（BOM 2026.09.00）+ AGP 9.4
- UI：[Glasmio](https://github.com/NEORUAA/Glasmio) 0.1.6（液态玻璃视觉、Navigation3 导航骨架、SF 符号图标）；图标由应用自带矢量覆盖、打包时排除符号资产分片
- 网络：Ktor 3（OkHttp 引擎），请求签名与 AES 解密
- 存储：DataStore Preferences + okio 文件快照；图片 Coil 3
- 日期：kotlinx-datetime，展示统一 Asia/Shanghai
- Android 特性：Glance 小组件 + WorkManager、Startup baseline profile

## API

数据来自 `https://api.haojiao.cc`，实现见 `shared/.../data/HaojiaoApi.kt`：

| 接口                                         | 用途                                 |
| -------------------------------------------- | ------------------------------------ |
| `POST /wiki/api/v1/match/list_visitor`       | 比赛列表，按时间窗过滤               |
| `GET /wiki/api/v1/match/battle_detail`       | 比赛总览                             |
| `GET /wiki/api/v1/match/get_valorant_round`  | 逐回合明细与选手数据（未开赛返回空） |
| `GET /wiki/api/v1/foresight/fight_big_match` | 历史交手（前瞻）                     |
| `GET /wiki/api/v1/foresight/valorant_map`    | 地图胜率（前瞻）                     |
| `GET /wiki/api/v1/team/*`                    | 战队信息 / 名单 / 数据 / 名次        |
| `GET /wiki/api/v1/tournament/*`              | 赛事阶段与积分榜                     |

- 请求头签名：`x-hj-sign = SHA1(SALT + nonce + timestamp)`。
- `text/plain` 响应为 AES-192-CBC 加密的 Base64，客户端统一解密（`javax.crypto`）。
- 比赛状态：`1 未开始 · 2 进行中 · 3 已结束`；未开赛时对阵双方可能为 null（待定）。
- 图片相对路径拼接在 `https://files.haojiao.cc` 下。

## 请求频率

- 列表 / 详情均有内存缓存（TTL 5 / 15 分钟）+ 按 key 单飞，下拉刷新才强制联网。
- 小组件：WorkManager 每小时刷新一次并落磁盘快照；系统触发的重绘只读快照。
- 图片走 Coil 磁盘缓存；无轮询、无常驻后台。

## 目录

```
shared/src/main/kotlin/com/rzh/valo/
├── data/    # Ktor API 客户端、模型、缓存仓库、快照与设置存储、加密
├── ui/      # 主题、导航骨架、home / schedule / detail / team / player / tournament / settings
└── util/
androidApp/src/main/java/com/rzh/valo/  # MainActivity、Application、Glance 小组件与刷新任务
baselineprofile/                        # StartupBenchmark（Macrobenchmark）
```

## 鸣谢

- [Glasmio](https://github.com/NEORUAA/Glasmio)（组件库与设计语言）、[miuix](https://github.com/compose-miuix-ui/miuix)（Glasmio 脚手架的导航展示层依赖）、[Capsule](https://github.com/Kyant0/Capsule)（连续圆角）等开源项目
- [号角](https://haojiao.cc) 提供的赛程及其相关信息 API
- [MiaoPu](https://github.com/KiritoXDone/Miaopu) 设计参考

## 开源协议

本项目代码基于 [GNU GPL-3.0](LICENSE)（GNU General Public License v3.0）协议开源，Copyright (C) 2026 rzh0504。
你可以在该协议约束下自由使用、修改与分发本项目；任何二次分发需保留同一协议并公开源码。

应用包含以下 Apache-2.0 许可的第三方组件：Glasmio、miuix（经 glasmio-scaffold 传递依赖）、Capsule；相应版权与许可文本归各项目所有。

应用展示的全部赛程数据均来自号角（haojiao.cc）接口，数据版权归号角所有，不属于本项目的 GPL 授权范围；仅用于学习交流，请勿商用，并控制请求频率。

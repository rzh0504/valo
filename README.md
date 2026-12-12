# Valo

基于号角（haojiao.cc）无畏契约分区 API 的赛程应用（Android + iOS）：浏览 VCT 赛程与比赛详情

## 截图

|                      今天                      |                       比赛详情                        |
| :--------------------------------------------: | :---------------------------------------------------: |
| <img src="screenshot/home.webp" width="270" /> | <img src="screenshot/matchdetail.webp" width="270" /> |

## 构建

### Android

JDK 21 与 Android SDK（compileSdk 37，minSdk 31），或 Android Studio 直接打开。

```bash
# Debug 包
./gradlew :androidApp:assembleDebug
# 产物：androidApp/build/outputs/apk/debug/androidApp-debug.apk

# Release 包
./gradlew :androidApp:assembleRelease

# 单元测试
./gradlew :shared:testDebugUnitTest
```

### iOS

Xcode 26+（deployment target iOS 26.0）与 [XcodeGen](https://github.com/yonaskolb/XcodeGen)，工程描述位于 `ios/project.yml`。

```bash
# 生成 Xcode 工程并打开
cd ios && xcodegen generate && open Valo.xcodeproj

# 模拟器运行单元测试
xcodebuild test -project ios/Valo.xcodeproj -scheme Valo \
  -destination "platform=iOS Simulator,name=iPhone 16" CODE_SIGNING_ALLOWED=NO
```

## API

数据来自 `https://api.haojiao.cc`，实现见 `shared/.../data/HaojiaoApi.kt`：

| 接口                                         | 用途                          |
| -------------------------------------------- | ----------------------------- |
| `POST /wiki/api/v1/match/list_visitor`       | 比赛列表                      |
| `GET /wiki/api/v1/match/battle_detail`       | 比赛总览                      |
| `GET /wiki/api/v1/match/get_valorant_round`  | 逐回合明细与选手数据          |
| `GET /wiki/api/v1/foresight/fight_big_match` | 历史交手（前瞻）              |
| `GET /wiki/api/v1/foresight/valorant_map`    | 地图胜率（前瞻）              |
| `GET /wiki/api/v1/team/*`                    | 战队信息 / 名单 / 数据 / 名次 |
| `GET /wiki/api/v1/tournament/*`              | 赛事阶段与积分榜              |

- 请求头签名：`x-hj-sign = SHA1(SALT + nonce + timestamp)`。
- `text/plain` 响应为 AES-192-CBC 加密的 Base64，客户端统一解密（`javax.crypto`）。
- 比赛状态：`1 未开始 · 2 进行中 · 3 已结束`；未开赛时对阵双方可能为 null（待定）。
- 图片相对路径拼接在 `https://files.haojiao.cc` 下。

## 开源协议

本项目代码基于 [GNU GPL-3.0](LICENSE)（GNU General Public License v3.0）协议开源，Copyright (C) 2026 rzh0504。

应用包含以下 Apache-2.0 许可的第三方组件：Glasmio、miuix（经 glasmio-scaffold 传递依赖）、Capsule；相应版权与许可文本归各项目所有。

应用展示的全部赛程数据均来自号角（haojiao.cc）接口，数据版权归号角所有，不属于本项目的 GPL 授权范围；仅用于学习交流，请勿商用，并控制请求频率。

# Glasmio 迁移后续工作

分支 `glasmio`，`main` 保留 miuix + KMP 不动。
所有代码以 Maven Central 已发布的 Glasmio **0.1.6** API 为准；本地 `E:\Code\Native\Glasmio-main` 源码比 0.1.6 新，API 不一致时以 AAR 反编译（`javap`）结果为准。

## 当前状态

- 已提交（`9d25c3d`）：移除 KMP 与 iOS，`shared` 改为纯 Android 库，CI/Release 工作流同步调整。
- 工作区（本次大批量提交）：框架接入 + 全部页面迁移完成。
  - 框架接入：`App.kt`（导航骨架）、`PageEntry.kt`、`Route.kt`、`theme/Theme.kt`、`icons/ValoSymbolResolver.kt`
  - 已迁移页面：今天、赛程、比赛详情、赛事列表、赛事详情、设置、赛程过滤、关于、战队详情、战队赛程、战队赛事名次、选手详情
  - 已迁移组件：`StatsTable.kt`、`SectionCard.kt`、`MatchUi.kt`、`Squircle.kt`、`DateRangePickerDialog.kt`（Glasmio 底部弹层）
  - 删除：`ui/Navigator.kt`、`ui/MainNavigationBar.kt`；`ValoIcons` 仅保留仍在用的 6 个图标
  - 构建：`shared/build.gradle.kts` 已删除 4 个 miuix 直接依赖，仅剩 `glasmio-scaffold`
  - 设置项：`NavBarStyle`（导航栏样式）已随 `SettingsStore` / `SettingsViewModel` / 设置页 UI 一并删除
- 已通过：`:shared:testDebugUnitTest`（51 项）、`:androidApp:assembleDebug`（90MB，已排除图标资产分片）。
- 未验证：真机/模拟器上的人工全流程验收（P6），按用户要求不做自动化 UI / 截图测试。

## P5 体积、baseline profile、文档

- 图标资产：已按「排除资产 + 自带矢量图标」落地。`androidApp` 以 `androidResources.ignoreAssetsPattern = "*.sfc"` 排除 glasmio-icons 的全量符号分片（`packaging.resources.excludes` 对 AAR assets 无效），`ValoSymbolResolver` 覆盖界面与 Glasmio 组件用到的全部符号名（页签、返回、筛选、日历、奖杯、勾选、搜索、chevron 等）。debug APK 由 167MB 降至 90MB；release 仍需实测。
- baseline profile：已用 `:androidApp:generateBaselineProfile` 在模拟器重新生成（用例改为点底栏切换页签），`startup-prof.txt` / `baseline-prof.txt` 已更新并含 Glasmio 与新 `AppKt` 路径。
- 截图：`screenshot/*.webp` 仍是旧界面，待重拍（今天 / 赛程 / 比赛详情）。
- README：已改为纯 Android + Glasmio，补充 Glasmio / miuix（传递依赖）/ Capsule 的 Apache-2.0 说明。
- 版本号：`androidApp/build.gradle.kts` 的 `versionCode` / `versionName`（当前 15 / 1.0.14），发版时同步。

## P6 验收

- API 33+ 与 API 31/32 模拟器各跑一遍；浅色 / 深色；系统「减少透明度」。
- 手测全流程：4 个页签、列表滚动折叠、推入/弹出、侧滑返回、返回箭头、下拉刷新、空态与错误态。
- 真机 release 构建（签名用本地 `keystore.properties`，不入库）。

## 约束

- `main` 分支不动；`glasmio` 分支小步中文提交。
- 不推送，除非明确要求。
- 不提交 `keystore.properties`、`*.jks`。

## 0.1.6 API 备忘

- `GlasmioProgressIndicator` 在 `io.github.neoruaa.glasmio.scaffold`，不在 `ui`。
- `GlasmioNavigationBar` 无 `style` 参数，也没有 `glasmioNavigationBarStyle` / `glasmioNavigationBarBottomMargin`。
- 无 `GlasmioNavigationBackMenu`；返回用 `GlasmioHeaderAction` + `SfIcon(SfSymbol.ChevronBack, mirrored = true)`。
- `GlasmioHeaderAction` 无 `onLongClick`。
- `GlasmioBackdropHost(sampledColor = ...)` 只有一个尾随 lambda。
- `NavEntry.key` 在字节码中私有，Glasmio 以 `contentKey` 识别条目；`contentKey` 必须可存入 Bundle，因此 `Route` 与 `EntryKey` 都实现 `java.io.Serializable`。
- `compileSdk` 需写成 `release(37) { minorApiLevel = 1 }`，否则 `checkDebugAarMetadata` 失败。
- `glasmio-scaffold` 传递 miuix 0.9.3；不要加 exclude，不要删除 Apache-2.0 归属声明。
- `GlasmioBottomSheet` / `GlasmioAlertDialog` 基于 DialogWindow，不需要放在 Scaffold 子树内。
- 设置/过滤类页面用 `GlasmioSectionTitle` + `GlasmioGroupedList`（`framed` 默认带组底板）+ `GlasmioListRow`；说明文字用 `GlasmioGroupedTableFooter`。
- 二级页面长列表用 `ValoLazyDetailPage`（`PageEntry.kt`），短内容用 `ValoDetailPage`。

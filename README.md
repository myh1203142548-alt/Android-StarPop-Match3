# 星糖消消乐 · StarPopMatch3

一款原生 Android 离线单机消消乐应用，使用 Kotlin + Jetpack Compose 构建。无广告、零网络权限，支持闯关模式、无尽模式、特效组合连锁、程序合成音效以及离线存档导出/导入。

**[下载 Android 安装包（APK，约 15.8 MB）](https://github.com/myh1203142548-alt/Android-StarPop-Match3/releases/download/v1.1.0/StarPopMatch3-1.1.0.apk)**

支持 Android 7.0 及以上设备，无需联网即可直接安装畅玩。

## 功能

### 核心玩法与特效组合
- **6 种定制糖果**：草莓心、柠檬星、青苹果、蓝宝石、葡萄晶、焦糖熊（全部通过 Compose `Canvas` 矢量绘制）
- **双操作模式**：支持手指滑动交换与点选相邻交换，内置交换、爆裂粒子、光线冲击波与重力下落动画
- **障碍与版型**：支持单层/双层冰块以及切角、凹槽、中心镂空、柱阵等异形棋盘（竖直管道绕过空洞下落）
- **智能辅助**：6 秒无操作自动提示，死局自动检测并无损重排

### 闯关模式
共 **15 个递进关卡**（7×7 与 8×8 版型），从「初遇星糖」「薄冰融化」到「星糖大师赛」，目标涵盖得分挑战、破冰与单/多色收集，按得分评定 1–3 星并奖励剩余步数加分。

### 无尽模式
8×8 六色棋盘，初始 30 步；每达成当前波次目标得分自动晋级下一波并奖励 `+10` 步，本地持久化记录无尽最高分与最高波次。

### 免费道具与离线音效
- 每局附赠无限次 **提示**、2 次 **小木锤**（敲碎单格，不消耗步数）与 2 次 **重排**
- 内置 `AudioTrack` 内存实时合成五声音阶连消音效、爆炸声效与通关和弦，并支持音效与震动反馈开关

### 本地离线存档备份与恢复
- **文件备份（防卸载/换机丢失）**：通过 Android 系统文件选择器（SAF）导出/导入 `星糖消消乐_存档.json`，无需申请存储权限
- **离线存档码**：生成可复制粘贴到备忘录的 `XXLS1-...` 文本存档码（附带 `CRC32` 校验和防截断/损坏校验）


### 残局续玩（中途退出不丢进度）
- **自动保存残局**：闯关与无尽模式每次落子结算或棋盘重排后自动快照当前局面（棋盘、冰块层数、特效糖、剩余步数、道具次数、已收集数量与无尽波次），仅在已有进度时保存；通关或步数耗尽后自动清除，不会残留旧残局
- **首页续玩提示**：再次打开应用会提示「发现闯关残局」或「发现无尽模式残局」，显示所在关卡与剩余冰块数，可一键继续残局，或放弃并开启新局 / 重新开始（有二次确认）
- **关卡页残局标记**：关卡选择页为存在残局的关卡显示「残局·剩 N 步」并支持继续残局或重新挑战
- **存档校验**：残局快照以 `SG1` 格式编码并附带 `CRC32` 校验，数据截断或损坏时会被安全忽略

## 特效与引擎

三消核心引擎位于 `app/src/main/java/com/xiaoxiaole/game/engine/`，存档编解码位于 `app/src/main/java/com/xiaoxiaole/game/data/`，与 UI 层完全解耦：

| 合成方式 / 互换组合 | 产生特效 / 消除效果 |
| --- | --- |
| 4 颗同色直线消除 | 生成 **条纹糖**（`STRIPED_H` / `STRIPED_V`），引爆清除整行或整列 |
| L / T 型 5 颗消除 | 生成 **包裹爆炸糖**（`WRAPPED`），引爆震碎周围 3×3 区域 |
| 5 颗同色直线消除 | 生成 **彩虹星**（`RAINBOW`），与任意糖果交换清除全屏同色 |
| 条纹 + 条纹 | 十字光束清除整行 + 整列 |
| 条纹 + 爆炸 | 巨型十字清除三行 + 三列 |
| 爆炸 + 爆炸 | 5×5 大范围爆破 |
| 彩虹 + 条纹 / 爆炸 | 将全屏同色糖果全部转化为对应特效并连锁引爆 |
| 彩虹 + 彩虹 | 全屏糖果清空 |

## 技术栈

| 项 | 版本 |
| --- | --- |
| Kotlin | 2.0.21 |
| Jetpack Compose | BOM 2025.03.01 (Material 3) |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.11.1 |
| JDK | 17 |
| minSdk / targetSdk | 24 (Android 7.0) / 35 (Android 15) |

架构上采用单 Activity + Compose 界面路由，状态集中在 `GameViewModel`，本地进度、残局快照与离线备份分别由 `ProgressRepository`、`SavedGameCodec`（`SG1` 格式）与纯 Kotlin 的 `ProgressBackupCodec` 负责。

## 构建

需要 Android SDK（`compileSdk 35`）与 JDK 17。

```bash
# 指定 SDK 路径：写入 local.properties 的 sdk.dir，或设置 ANDROID_HOME 环境变量
./gradlew assembleDebug      # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # 未配置签名，产物为未签名包
./gradlew testDebugUnitTest  # 运行单元测试
```

单元测试共 20 项（`Match3EngineTest` 12 项 + `ProgressBackupCodecTest` 4 项 + `SavedGameCodecTest` 4 项），覆盖 15 关与无尽模式初始化、三连/四连/五连/T 型合成、特效组合与连锁引爆、冰块削减、镂空重力下落、死局自动重排、JSON/存档码往返编解码与 CRC32 校验拦截，以及闯关 / 无尽残局快照的往返编解码、非法局面拒绝与篡改校验。

## 安装

点击 [下载星糖消消乐.apk](https://github.com/myh1203142548-alt/Android-StarPop-Match3/releases/download/v1.1.0/StarPopMatch3-1.1.0.apk)，在 Android 7.0 及以上设备直接安装，下载过程无需登录 GitHub。也可以前往 [v1.1.0 Release 发布页](https://github.com/myh1203142548-alt/Android-StarPop-Match3/releases/tag/v1.1.0) 下载，或通过 ADB 安装：

```bash
adb install -r 星糖消消乐.apk
```

应用未申请 `INTERNET` 权限，全程纯离线运行；卸载或换手机前可在首页点击 **「本地存档（导出 / 导入）」** 备份进度。

## 目录结构

```
app/src/main/java/com/xiaoxiaole/game/
├── MainActivity.kt      应用入口、路由切换与 SAF 文件导出/导入
├── model/               棋盘、糖果、关卡目标与动画事件模型
├── engine/              Match3Engine 核心引擎与 15 关/无尽配置
├── data/                SharedPreferences 本地存储、残局快照与离线存档编解码
├── audio/               AudioTrack 程序合成离线音效引擎
├── viewmodel/           GameViewModel 状态管理与异步连锁流程
└── ui/                  Compose 主题、Canvas 棋盘绘制与各界面
```

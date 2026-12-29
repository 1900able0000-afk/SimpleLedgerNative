# 简易账本 SimpleLedgerNative

![Build Android APK](https://github.com/1900able0000-afk/SimpleLedgerNative/actions/workflows/build-apk.yml/badge.svg)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=android&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-24%20%28Android%207.0%29-3DDC84?logo=android&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)
![Release](https://img.shields.io/github/v/release/1900able0000-afk/SimpleLedgerNative?display_name=tag)

> 一款纯本地、不联网的 Android 原生记账应用。使用 Kotlin + Jetpack Compose 开发，账本数据只保存在手机本地，不上传云端、不收集个人信息。

> **最新版本**：[下载 APK](https://github.com/1900able0000-afk/SimpleLedgerNative/releases/latest) · 免费无广告 · 直接覆盖安装即可保留账本 · [更新日志](CHANGELOG.md)

![界面概览](docs/overview.png)

## 目录

- [功能特性](#功能特性)
- [隐私与安全](#隐私与安全)
- [常见问题](#常见问题)
- [技术栈](#技术栈)
- [构建运行](#构建运行)
- [升级与数据备份](#升级与数据备份)
- [更新与贡献规范](#更新与贡献规范)
- [目录结构](#目录结构)
- [致谢](#致谢)
- [许可证](#许可证)

## 功能特性

**记账与导入导出**

- **手动记账**：快速记录收入与支出，按类目与商家归集
- **账单批量导入与导出**：支持微信 `.xlsx` 与支付宝 `.csv`（UTF-8 / GB18030 自动识别），支持原生 `.xlsx` / `.csv` 导出
- **AA / 垫付回款冲抵**：收入编辑或识图时可关联近期支出，统计/预算/饼图自动按净额计算
- **明细管理**：按日分组展示、滑动删除、异步落盘不卡顿
- **备份与恢复**：支持应用内导出/恢复账本数据，方便换机与长期留档

**统计、预算与月历**

- **月历净收支 & 撕孔进度票**：点击月份打开月历净收支视图；预算票卡撕孔进度连至凹陷，满 `100%` 自动上下撕开分离
- **统计与预算**：月度收支汇总、分类/商家聚合、月度与阶段预算

**识别与自动化**

- **小票 OCR 识别**：基于 ML Kit 中文文本识别，本地离线解析
- **自动学习规则**：根据历史记账自动学习商家与分类的对应关系
- **每日提醒**：可自定义任意时分的记账提醒

**外观与体验**

- **主题与外观**：7 款莫兰迪主题色 + 深浅色模式，配套桌面图标与开屏同步切换
- **自定义分类与图标**：支持自定义分类与手绘图标，18 个图标池与内置分类完全去重
- **迎新引导**：首次使用的必要设置 + 跨页聚光灯式功能指引

## 隐私与安全

- 账本数据仅存储于应用私有目录 `filesDir/ledger_state.json`，**不联网、不上传**
- `AndroidManifest.xml` 仅声明 `POST_NOTIFICATIONS`（每日提醒）权限，**无 INTERNET 权限**，且已关闭系统云备份（`allowBackup="false"`）
- 账本保存失败会实时提醒，读取异常时先自动备份损坏文件再提示，严防丢账
- OCR 使用设备端离线模型，不发送图片到任何服务器
- 本仓库**不包含任何签名密钥或密码文件**，请勿将个人 `.jks` 与 `keystore.properties` 提交到仓库

## 常见问题

**Q：更新新版会丢账本吗？**
不会。直接覆盖安装、不要先卸载；只要包名与签名不变，账本数据会原样保留。详见[升级与数据备份](#升级与数据备份)。

**Q：需要联网或注册账号吗？**
都不需要。应用无 `INTERNET` 权限、无账号体系，OCR 也在设备端离线完成。

**Q：换手机怎么迁移账本？**
在旧机「设置」里用应用内备份导出账本数据，新机安装后用恢复功能导入即可。

**Q：可以自己编译吗？**
可以，见[构建运行](#构建运行)。注意 Debug 版与 Release 版签名不同，两者之间无法直接覆盖安装。

## 技术栈

| 项目 | 版本 |
|---|---|
| 语言 | Kotlin |
| UI | Jetpack Compose + Material 3 |
| OCR | ML Kit Text Recognition (Chinese) |
| JDK | 17 |
| Gradle | 8.7 |
| compileSdk / targetSdk | 34 |
| minSdk | 24 (Android 7.0) |

## 构建运行

直接用 Android Studio 打开项目根目录，或命令行构建 Debug APK：

```bash
gradle assembleDebug --no-daemon
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。GitHub Actions 会在每次 push 到 `main` 时自动执行单元测试与构建：配置签名 Secrets 时产出同签名 Release APK（`SimpleLedger-Release-APK`），并自动创建/更新同名 GitHub Release、上传 `SimpleLedger-v<版本号>.apk`；未配置 Secrets 时产出 Debug APK（`SimpleLedger-Debug-APK`）。

### 构建正式签名 Release APK

正式版签名信息不随仓库分发，需要你本地自行配置：

1. 准备你自己的 `.jks` 签名文件，放到项目根目录
2. 复制 `keystore.properties.example` 为 `keystore.properties`，填入文件名、别名与密码
3. 执行 `gradle assembleRelease --no-daemon`

`keystore.properties` 与 `*.jks` 已在 `.gitignore` 中排除，不会被提交。

> 注意：只要包名与签名密钥保持不变，用户覆盖安装即可保留账本数据；一旦更换签名密钥，已安装旧版的手机需要卸载重装。请务必长期保留并备份 CI 中使用的签名 Secrets。

## 升级与数据备份

账本数据保存在应用本地 `filesDir/ledger_state.json`，并通过内置备份功能导出/恢复。升级时请注意：

- **请直接覆盖安装新版 APK，不要先卸载旧版**：只要包名（`com.beestudent.ledger.nativeapp`）与签名不变，覆盖安装不会清除应用私有数据，账本原样保留。
- CI 使用固定签名密钥构建 Release APK，与历史版本同签名，可直接覆盖安装并保留全部数据；正式分发版本请从 [Releases](https://github.com/1900able0000-afk/SimpleLedgerNative/releases/latest) 获取。
- **不要混用 Debug APK**：Debug 版使用 Android 默认签名，与 Release 版签名不同，两者之间无法直接覆盖安装。
- 换机、清理应用数据或长期留档前，先用应用内备份功能导出数据，再在新环境恢复。
- 若自行修改代码并更换签名密钥，老用户需先备份再重装；请勿随意删除或轮换 CI 中的签名 Secrets。

## 更新与贡献规范

用 AI 辅助或直接修改代码时，请遵守以下约束，确保老用户可以无缝覆盖升级、不丢账本：

- 仓库是标准 Android 工程根目录（`app/build.gradle.kts`、`app/src/main/java/com/beestudent/ledger/`、`app/src/main/res/`、`AndroidManifest.xml`），不要把项目打包成 zip 提交，也不要再套一层项目文件夹。
- 不提交任何 `.jks`、`keystore.properties` 或明文密码；正式签名由 CI 从 Repository Secrets 读取。
- 不修改 `app/build.gradle.kts` 中从 `keystore.properties` 读取签名的逻辑，不硬编码密码。
- 不修改 `applicationId`（`com.beestudent.ledger.nativeapp`）与 `namespace`（`com.beestudent.ledger`）。
- 每次发版递增 `versionCode`（当前 26，以 `app/build.gradle.kts` 为准）并同步更新 `versionName`，同时在 `CHANGELOG.md` 记录改动。
- 若改动 `LedgerState` 的 JSON 结构，必须兼容旧版 `ledger_state.json`，避免老用户升级后账本丢失。
- 分发时只提供 CI 产出并发布在 Releases 中的同签名 Release APK，不与 Debug 包混用。

## 目录结构

```
.
├── app/
│   ├── build.gradle.kts                        # 模块构建配置：签名从本地 keystore.properties 读取
│   ├── proguard-rules.pro                      # Release 混淆保留规则
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml             # 权限与组件声明：仅 POST_NOTIFICATIONS，无 INTERNET
│       │   ├── java/com/beestudent/ledger/
│       │   │   ├── MainActivity.kt            # 应用入口与 Compose 界面装配
│       │   │   ├── Components.kt              # 可复用 Compose 组件、票卡与弹窗
│       │   │   ├── Models.kt                  # 账本数据模型、分类与统计逻辑
│       │   │   ├── LedgerStore.kt             # ledger_state.json 读写、损坏备份与恢复
│       │   │   ├── OcrParser.kt               # 小票 OCR 文本解析
│       │   │   ├── ReminderScheduler.kt       # 每日提醒的定时与通知
│       │   │   └── Theme.kt                   # 7 款莫兰迪主题色与深浅色外观
│       │   └── res/
│       │       ├── drawable-nodpi/            # 主题图标与开屏图资源
│       │       ├── drawable/                  # 开屏透明占位矢量图
│       │       ├── mipmap-*/                  # 各密度桌面图标（7 色）
│       │       ├── mipmap-anydpi-v26/         # 自适应图标 XML
│       │       ├── values/                    # 字符串、图标色与主题定义
│       │       ├── values-night/              # 深色模式主题
│       │       ├── values-v31/                # Android 12+ 主题变体
│       │       └── values-night-v31/          # Android 12+ 深色主题变体
│       └── test/java/com/beestudent/ledger/
│           └── CoreLogicTest.kt                # 核心逻辑单元测试（CI 自动执行）
├── .github/workflows/build-apk.yml             # CI：单元测试、签名构建、自动发布 Release
├── docs/overview.png                           # 界面概览图
├── .gitignore                                  # 排除密钥、本地签名配置与打包产物
├── build.gradle.kts                            # Gradle 根工程配置
├── settings.gradle.kts                         # 仓库与模块设置
├── gradle.properties                           # Gradle 全局参数
├── keystore.properties.example                 # 本地签名配置模板（不含真实密码）
├── CHANGELOG.md                                # 版本更新日志
├── README.md                                   # 项目说明（本文件）
└── LICENSE                                     # MIT 许可证
```

## 致谢

本项目由作者主导设计与测试；开发过程中使用 Gemini 与 WorkBuddy（腾讯混元 Hy）辅助编写代码、排查问题与整理开源配置。

## 许可证

[MIT](LICENSE) —— 可自由使用、修改与分发，请保留版权声明。

## 更新日志

详见 [CHANGELOG.md](CHANGELOG.md)。

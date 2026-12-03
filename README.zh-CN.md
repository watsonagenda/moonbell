# 晚钟 · Moonbell

[![Android CI](https://github.com/watsonagenda/moonbell/actions/workflows/android.yml/badge.svg)](https://github.com/watsonagenda/moonbell/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-8B7CF6.svg)](LICENSE)
[![minSdk 26](https://img.shields.io/badge/minSdk-26-5EEAD4.svg)](app/build.gradle.kts)

**在睡前几小时就开始带你降速的睡眠提醒 App —— 而且不接受“再看一个视频”。**

晚钟是一款免费、开源的安卓应用。你告诉它想在几点入睡，它就从那一刻倒推出整套有科学依据的睡前流程，逐级提醒；到了熄灯时间，它会变得非常倔，直到你确认自己真的上床了。

[English](README.md) | 简体中文

---

## 截图

| 今晚（中文） | Tonight（English） | 使用感知 |
|---|---|---|
| ![今晚](docs/screenshots/tonight-zh.jpg) | ![Tonight](docs/screenshots/tonight-en.jpg) | ![使用感知](docs/screenshots/usage-zh.jpg) |

| 使用感知 · 额度与回顾 | 仪式 | 设置 |
|---|---|---|
| ![额度与回顾](docs/screenshots/usage-more-zh.jpg) | ![仪式](docs/screenshots/ritual-zh.jpg) | ![设置](docs/screenshots/settings-zh.jpg) |

| 设置 · 诊断日志 | 睡前全屏页 | |
|---|---|---|
| ![诊断日志](docs/screenshots/settings-more-zh.jpg) | ![睡前](docs/screenshots/bedtime-zh.jpg) | |

## 为什么会有晚钟

熬夜刷手机不是意志力问题，而是设计问题。等到“该睡觉了”的闹钟响起时，败局早已注定：你已经在床上，手机在手，下一个视频就是凌晨一点。

研究给出的结论很一致：

- 睡前 **6 小时**摄入咖啡因，仍会偷走约一小时的睡眠（[Drake et al., 2013](https://doi.org/10.5664/jcsm.3170)）；
- 夜间强光会抑制褪黑素、推迟生物钟（[Chang et al., 2015](https://doi.org/10.1073/pnas.1418490112)）；
- 睡前花 5 分钟写下待办清单，能让你更快入睡（[Scullin et al., 2018](https://doi.org/10.1037/xge0000374)）；
- 睡前 1–2 小时洗个热水澡，有助于缩短入睡时间（[Haghayegh et al., 2019](https://doi.org/10.1016/j.smrv.2019.04.008)）；
- 酒精让你更快入睡，却会把后半夜撕成碎片（[Ebrahim et al., 2013](https://doi.org/10.1111/acer.12006)）。

所以晚钟不只响一次。它把整个夜晚编排成流程：睡前两小时开始一条温柔的、有科学依据的提示链；熄灯之后，升级成不依不饶的全屏就寝闹钟，直到你真正上床。

这个方向的开源世界几乎是空白的：最接近的前作 [GotoSleep](https://github.com/CorvetteCole/GotoSleep) 已于 2020 年归档下架；商业 App 大多只有一条“该睡了”的普通通知。把「分阶段科学流程 + 不可忽视的升级提醒 + 真正好看的夜空界面」合在一起的项目，目前没有。

## 功能

- **分阶段的睡前仪式** —— 从下午的咖啡因截断到熄灯，共 12 个有依据的步骤，全部从你的就寝时间倒推。
- **升级式就寝闹钟** —— 熄灯后在第 10、20、30 分钟逐级提醒，之后每 5 分钟一次直到第 45 分钟；语气从温柔到“立刻去睡”。你确认上床的那一刻，一切立刻停止。
- **使用感知（v0.2）** —— 授予使用情况访问后，晚钟能识别你正在用的 App，在晚间窗口按 10–60 分钟的间隔弹出“结束这个，不要玩了”，并提供四个一键状态：看视频 / 在聊天 / 在工作 / 马上放下。
- **点名式升级** —— 熄灯时如果还在刷被监视的 App，升级提醒会直接点名它。
- **借时额度（v0.3）** —— “借 5 分钟”从每晚（默认 15 分钟）与每周（默认 60 分钟）额度里扣；额度用完只剩“马上放下”。可开启借用前的算术题。
- **每周回顾（v0.3）** —— 回执次数、借出分钟数、最常被点名的 App 与高峰时段；随时可清空。
- **可调仪式（v0.3）** —— 每个步骤都能以 15 分钟为单位前后移动，并可恢复证据默认值；闹钟会跟着调整。
- **本地诊断日志（v0.3）** —— 默认关闭；日志写进你选择的文件夹，只有你主动分享时才会离开手机。没有遥测、没有上传。
- **晨间光照锚点（v0.4）** —— 起床时间提醒你接触晨光，这是校准生物钟最有效的一步。
- **实时活动仪式胶囊（v0.4）** —— 熄灯前两小时出现一张静默的实时活动卡片：逐步进度、熄灯倒计时；ColorOS 16+/MagicOS 10+（以及社区实测的 HyperOS 3.1+）可以在灵动岛/胶囊中显示。
- **手环友好通知（v0.4）** —— 步骤通知保持短、可清除，方便手环镜像。
- **Wear OS 伴侣（v0.5）** —— 独立的表端 APK 显示熄灯倒计时与下一项仪式；点一下“我上床了”就通过附近节点的蓝牙消息让手机停止升级提醒。仅支持带 Google Play 服务的全球版 Wear OS 手表；手机端仍然没有网络权限。
- **严格模式** —— 全屏、可穿透锁屏的就寝界面；只能长按月亮确认“我上床了”，其他操作都停不下来。
- **精确且自愈的调度** —— AlarmManager 闹钟级闹钟，开机、改时区、应用升级后自动重排；不用常驻前台服务，不耗电。
- **穿透勿扰模式** —— 就寝通知走闹钟声道，系统“允许闹钟”打开时即可响铃。
- **诚实的证据** —— 每个步骤都标注证据等级与文献；完整引用在 [docs/SCIENCE.md](docs/SCIENCE.md)。
- **双语** —— 默认简体中文，可在设置中切换 English 或跟随系统。
- **隐私优先** —— 无账号、无统计、无广告、无网络权限。

## 默认流程

以 21:00 熄灯为例（所有步骤都随就寝时间平移）：

| 时间 | 步骤 | 依据 |
|---|---|---|
| 13:00 | 最后一杯咖啡 | 睡前 6 小时摄入咖啡因约损失 1 小时睡眠 |
| 17:00 | 今晚的最后一杯酒 | 酒精能催眠，却会把后半夜撕碎 |
| 18:00 | 晚餐收尾 | 带着太饱的胃上床，反酸和不适会拖累睡眠 |
| 18:30 | 高强度运动收工 | 舒适规则——对大多数人傍晚运动不伤睡眠 |
| 19:00 | 灯光调暗，屏幕转暖 | 强光抑制褪黑素 |
| 19:30 | 工作下线 | 在工作和入睡之间划出清晰边界 |
| 19:45 | 泡个热水澡 | 睡前 1–1.5 小时被动加热有助入睡 |
| 20:00 | 手机去客厅充电 | 对抗熬夜刷手机最有效的一步 |
| 20:15 | 卧室进入睡眠模式 | 凉爽、黑暗、安静，每晚同样的短序列 |
| 20:30 | 写下明天的事 | 5 分钟待办清单能加快入睡 |
| 20:45 | 上床读纸质书 | 只在困了时上床——不刷信息流、不看短视频 |
| 21:00 | 熄灯 | 开始升级提醒，直到你确认上床 |

## 安装

1. 从 [Releases](../../releases) 下载手机端 `moonbell-v0.5.0.apk`；
2. Android 提示时允许“安装未知来源应用”；
3. 打开晚钟，选好就寝与起床时间，授予通知和精确闹钟权限。

**Wear OS 手表（可选）：** 在手表上安装 `moonbell-wear-v0.5.0.apk`，手机端 APK 保持安装。两者使用同一包名与签名，Wear Data Layer 才能配对。手表需开启开发者选项，通过 ADB（蓝牙或 Wi-Fi 调试）侧载。表端只通过已配对的附近连接与手机通信，不会打开网络套接字。仅支持带 Google Play 服务的全球版 Wear OS 手表。

从 v0.5.0 起，Release APK 使用晚钟的稳定发布密钥（`CN=Moonbell`）签名，手机与手表 APK 共用同一签名（CI 会校验）。如果你装过 v0.4.0 或更早的 debug 签名版本，需要先卸载一次——Android 不接受签名变更——再安装 v0.5.0；之后的版本可以原地升级。F-Droid 会用其自己的密钥重新签名。

**鸿蒙：** APK 可以在 HarmonyOS 4.x 及更早（安卓内核）设备上运行；HarmonyOS 5/6/7（NEXT）无法安装 APK，所以同一仓库新增了原生 ArkTS/ArkUI 版（[`harmony/`](harmony/README.md)）。目前是实验性的 0.1.0 alpha（提醒版）：GitHub Actions 已能编译，并在 [HarmonyOS 预览 Release](https://github.com/watsonagenda/moonbell/releases/tag/harmony-v0.1.0-alpha1) 提供**未签名** HAP 供开发者自签测试；完成华为签名、真机测试与 AppGallery 审核后才会成为普通用户渠道。

## 国产生态适配

哪些国产系统/手环/手表能做什么、不能做什么，都记在 [docs/DOMESTIC.md](docs/DOMESTIC.md)。一句话：公开可行的是 Android 实时活动（ColorOS 16+、MagicOS 10+、海外 OriginOS 6，以及社区实测的 HyperOS 3.1+）；小米私有的焦点通知/超级岛需要企业认证与商店签名，FOSS 构建不使用；国产手环和大多数手表只能镜像通知，原生伴侣已对 Wear OS 手表提供（v0.5，仅全球版 GMS 机型）。

## 权限与原因

| 权限 | 用途 |
|---|---|
| 通知 | 所有提醒的基础 |
| 精确闹钟（`USE_EXACT_ALARM`） | 20:30 准点响，而不是 20:47 |
| 全屏 Intent | 严格模式在锁屏上弹出就寝闹钟 |
| 电池优化豁免 | 避免被厂商省电策略杀掉 |
| 开机启动 | 重启后重排闹钟窗口 |
| 振动 | 轻柔触感 |
| 使用情况访问（v0.2，可选） | 识别前台 App 并按间隔提醒；数据只在本机使用 |
| 实时活动（Android 16+） | 允许系统在锁屏与灵动岛上展示睡前仪式倒计时 |

没有网络、定位，也没有账号。

## 诊断日志（仅本地）

设置 → 诊断日志。采集**默认关闭**，并且完全留在这台手机上：打开开关后可选用系统文件夹选择器指定保存位置，晚钟会把 `moonbell-log.txt` 追加到那里（未指定时写入应用私有目录）。日志不会上传，App 也没有网络权限。想反馈时，点“分享日志…”走你自己的分享面板即可。

## 路线图

完整的产品形态与每个版本的样子见 [docs/ROADMAP.md](docs/ROADMAP.md)。

| 版本 | 主题 | 一句话 |
|---|---|---|
| v0.1 ✅ | 地基 | 分阶段仪式、精确闹钟、夜空玻璃界面 |
| v0.2 ✅ | 感知 | 使用感知、间隔提醒与一键状态、默认简体中文与语言切换 |
| v0.3 ✅ | 摩擦 | 借时额度、可选算术题、每周回顾、可调步骤时间、本地诊断日志 |
| v0.4 ✅ | 仪式与国产界面 | 晨间光照锚点、实时活动胶囊、手环友好通知 |
| v0.5 ✅ | 穿戴 | Wear OS 伴侣（表端倒计时、下一项、附近蓝牙“我上床了”）；小组件与本地声音顺延到 v0.5.x |
| v0.6 🧪 alpha | 鸿蒙 | 同仓库 `harmony/` 原生 ArkTS 版（0.1.0 alpha 已云端出包；未签名 HAP 预览；AppGallery 后续） |
| v1.0 | 稳定 | 上架 F-Droid、可复现构建、国产 ROM 引导 |
| v1.x / v2.0 | 环境 / 洞察 | 环境化界面、本地习惯报告 |

## 从源码构建

晚钟采用 **云端优先** 开发：每次推送都由 GitHub Actions 编译并跑单元测试——你不需要本地 Android SDK，推个分支看日志即可。

本地构建（可选）：

```bash
./gradlew :app:assembleDebug
```

需要 JDK 17+ 与 API 36 的 Android SDK；首次构建会自动下载依赖。

## 技术栈

Kotlin 2.4 · Jetpack Compose（BOM 2026.11）· Material 3 · 自绘液态玻璃（Haze 折射玻璃藏在调试开关后）· DataStore · AlarmManager · minSdk 26 · targetSdk 36。

## 参与贡献

欢迎 Issue 与 PR。请守住产品哲学：安静的设计、诚实的科学、没有暗黑模式、不联网。

## 许可

[MIT](LICENSE) © 2026 Moonbell contributors。

字体：[Instrument Serif](https://github.com/google/fonts/tree/main/ofl/instrumentserif) 与 [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope)，SIL Open Font License 1.1（许可证见 `licenses/`）。图标：Material Icons，Apache 2.0。[Haze](https://github.com/chrisbanes/haze)，Apache 2.0。
